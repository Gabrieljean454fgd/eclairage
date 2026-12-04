package app.lumisite.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.drawable.Drawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Toast
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.lumisite.core.map.Basemap
import app.lumisite.android.data.DiagLog
import app.lumisite.core.map.TileCachePolicy
import app.lumisite.core.map.ZoneDownload
import app.lumisite.core.model.BBox
import org.osmdroid.config.Configuration
import org.osmdroid.tileprovider.MapTileProviderBasic
import org.osmdroid.tileprovider.modules.IFilesystemCache
import org.osmdroid.tileprovider.modules.MapTileApproximater
import org.osmdroid.tileprovider.modules.MapTileFileStorageProviderBase
import org.osmdroid.tileprovider.modules.SqlTileWriter
import org.osmdroid.tileprovider.tilesource.ITileSource
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.tileprovider.tilesource.TileSourceFactory
import org.osmdroid.tileprovider.tilesource.TileSourcePolicy
import org.osmdroid.util.MapTileIndex
import java.io.ByteArrayInputStream
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.concurrent.thread

/** Base map choice, kept between launches. */
object MapPrefs {
    var basemap by mutableStateOf(Basemap.OSM)
    /** Esri World Imagery is offered only when the project accepts Esri's terms. */
    var esriAccepted by mutableStateOf(false)
    /** IGN cadastre drawn over the base map (D12). */
    var cadastre by mutableStateOf(false)

    fun load(ctx: Context) {
        val p = ctx.getSharedPreferences("map", Context.MODE_PRIVATE)
        esriAccepted = p.getBoolean("esri", false)
        cadastre = p.getBoolean("cadastre", false)
        basemap = runCatching { Basemap.valueOf(p.getString("basemap", "OSM")!!) }.getOrDefault(Basemap.OSM)
        if (basemap == Basemap.ESRI && !esriAccepted) basemap = Basemap.OSM
    }

    fun save(ctx: Context) {
        ctx.getSharedPreferences("map", Context.MODE_PRIVATE).edit().putBoolean("esri", esriAccepted).putBoolean("cadastre", cadastre).putString("basemap", basemap.name).apply()
    }
}

/** 04/12 : dernier cadrage de la carte de session, par site — rouvrir une session revient où l'on travaillait, pas sur le site entier. */
object MapCameraStore {
    data class Cam(val lat: Double, val lon: Double, val zoom: Double)

    fun load(ctx: Context, siteId: String): Cam? =
        ctx.getSharedPreferences("map_camera", Context.MODE_PRIVATE).getString(siteId, null)?.split(',')?.mapNotNull { it.toDoubleOrNull() }
            ?.takeIf { it.size == 3 && it[0] in -90.0..90.0 && it[1] in -180.0..180.0 && it[2] in 3.0..Basemap.MAX_ZOOM }?.let { Cam(it[0], it[1], it[2]) }

    fun save(ctx: Context, siteId: String, cam: Cam) {
        ctx.getSharedPreferences("map_camera", Context.MODE_PRIVATE).edit()
            .putString(siteId, "%.7f,%.7f,%.2f".format(Locale.ROOT, cam.lat, cam.lon, cam.zoom)).apply()
    }
}

private val today get() = SimpleDateFormat("yyyy-MM-dd", Locale.ROOT).format(Date())

fun tileSourceFor(b: Basemap): ITileSource = when (b) {
    Basemap.OSM -> TileSourceFactory.MAPNIK
    Basemap.IGN_PLAN, Basemap.IGN_ORTHO -> {
        val (_, _, ext) = Basemap.ignLayer(b)
        object : OnlineTileSourceBase("IGN-${b.name}", 0, b.nativeMaxZoom, 256, ".$ext", arrayOf(Basemap.IGN_WMTS), "${b.attribution}, $today") {
            override fun getTileURLString(idx: Long) = Basemap.ignTileUrl(b, MapTileIndex.getZoom(idx), MapTileIndex.getX(idx), MapTileIndex.getY(idx))
        }
    }
    Basemap.ESRI -> object : OnlineTileSourceBase("Esri-WorldImagery", 0, b.nativeMaxZoom, 256, ".jpg", arrayOf(Basemap.ESRI_URL), b.attribution,
        TileSourcePolicy(2, TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE)) {
        override fun getTileURLString(idx: Long) = Basemap.esriTileUrl(MapTileIndex.getZoom(idx), MapTileIndex.getX(idx), MapTileIndex.getY(idx))
    }
}

/** Tile cache following [TileCachePolicy] (satellite limited to the site, plan layers cached normally). */
class SiteTileCache(private val basemap: Basemap, @Volatile var bbox: BBox?) : IFilesystemCache {
    private val sql = if (basemap.cacheAllowed) SqlTileWriter() else null

    override fun saveFile(src: ITileSource, idx: Long, stream: InputStream, expiration: Long?): Boolean =
        sql != null && TileCachePolicy.shouldStore(basemap, bbox, MapTileIndex.getZoom(idx), MapTileIndex.getX(idx), MapTileIndex.getY(idx)) &&
            sql.saveFile(src, idx, stream, expiration)
    override fun exists(src: ITileSource, idx: Long) = sql?.exists(src, idx) ?: false
    override fun onDetach() { sql?.onDetach() }
    override fun remove(src: ITileSource, idx: Long) = sql?.remove(src, idx) ?: false
    override fun getExpirationTimestamp(src: ITileSource, idx: Long): Long? = sql?.getExpirationTimestamp(src, idx)
    override fun loadTile(src: ITileSource, idx: Long): Drawable? = sql?.loadTile(src, idx)
}

/**
 * Fond de carte du site gardé sur le téléphone (03/12 : fond resté gris sur le Xiaomi dont le réseau ne répondait plus, et aucun
 * réseau garanti au prieuré). Dès qu'une carte de site s'affiche avec du réseau, les couches IGN — les seules dont les conditions
 * autorisent à télécharger une zone — sont copiées une fois, sans rien demander ; elles restent ensuite visibles sans réseau.
 * À chaque affichage la copie est revérifiée (les tuiles déjà présentes ne sont pas redemandées).
 */
object OfflineZone {
    val layers = listOf(Basemap.IGN_PLAN, Basemap.IGN_ORTHO)

    /** Change quand une zone vient d'être enregistrée ou perdue : le menu des fonds se met à jour. */
    var version by mutableStateOf(0)
        private set

    private const val RETRY_MS = 60_000L
    /** Échecs consécutifs avant d'abandonner (réseau sans réponse) : au pire 4 × 8 s d'attente, en arrière-plan. */
    private const val MAX_FAILURES = 4
    private val busy = HashSet<String>()
    private val lastTry = HashMap<String, Long>()
    private var warned = false

    private class Outcome(val fetched: Int, val failure: String?)

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("fonds_hors_reseau", Context.MODE_PRIVATE)
    private fun key(b: Basemap, z: BBox) = "%s_%.5f_%.5f_%.5f_%.5f".format(Locale.ROOT, b.name, z.south, z.west, z.north, z.east)

    /** Vrai si le fond [b] de la [zone] a été entièrement copié sur le téléphone. */
    fun stored(ctx: Context, b: Basemap, zone: BBox): Boolean = prefs(ctx).getBoolean(key(b, zone), false)

    fun setStored(ctx: Context, b: Basemap, zone: BBox, value: Boolean) {
        if (stored(ctx, b, zone) == value) return
        prefs(ctx).edit().putBoolean(key(b, zone), value).apply()
        version++
    }

    private fun online(ctx: Context): Boolean {
        val cm = ctx.getSystemService(ConnectivityManager::class.java) ?: return false
        val caps = cm.getNetworkCapabilities(cm.activeNetwork ?: return false) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    /** À l'affichage de la carte d'un site : copie (ou complète) en arrière-plan les couches IGN de la zone, si le réseau répond. */
    fun ensure(context: Context, zone: BBox) {
        val ctx = context.applicationContext
        if (!online(ctx)) return
        val now = SystemClock.elapsedRealtime()
        val todo = synchronized(busy) {
            layers.filter { b ->
                val k = key(b, zone)
                k !in busy && now - (lastTry[k] ?: -RETRY_MS) >= RETRY_MS && ZoneDownload.tiles(b, zone).isNotEmpty()
            }.onEach { b -> busy += key(b, zone); lastTry[key(b, zone)] = now }
        }
        if (todo.isEmpty()) return
        thread(name = "fond-hors-reseau", isDaemon = true) {
            val done = ArrayList<Basemap>()
            var failed: Basemap? = null
            var failure: String? = null
            var fetched = 0
            for (b in todo) {
                val r = runCatching { fetch(b, zone) }.getOrElse { Outcome(0, reason(it)) }
                fetched += r.fetched
                if (r.failure == null) done += b else { failed = b; failure = r.failure; break }
            }
            synchronized(busy) { todo.forEach { busy -= key(it, zone) } }
            Handler(Looper.getMainLooper()).post {
                val fresh = done.filter { !stored(ctx, it, zone) }
                done.forEach { setStored(ctx, it, zone, true) }
                if (fresh.isNotEmpty()) {
                    DiagLog.i("CARTE", "Fond du site enregistré pour le hors-réseau : ${fresh.joinToString { it.label }} ($fetched tuiles téléchargées)")
                    Toast.makeText(ctx, "Fond de carte du site enregistré sur le téléphone (${fresh.joinToString(" et ") { it.label }}) : visible sans réseau", Toast.LENGTH_LONG).show()
                } else if (fetched > 0) DiagLog.i("CARTE", "Fond du site complété pour le hors-réseau : $fetched tuiles téléchargées")
                val b = failed
                if (b != null) {
                    setStored(ctx, b, zone, false)
                    DiagLog.i("CARTE", "Fond du site non enregistré pour le hors-réseau — ${b.label} : $failure")
                    if (!warned) {
                        warned = true
                        Toast.makeText(ctx, "Le téléphone annonce du réseau mais le serveur de cartes ne répond pas ($failure). Le fond du site n'est pas encore enregistré pour le hors-réseau.", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    /** Télécharge dans le cache osmdroid les tuiles de [b] qui manquent sur [zone]. */
    private fun fetch(b: Basemap, zone: BBox): Outcome {
        val src = tileSourceFor(b) as OnlineTileSourceBase
        val cache = SiteTileCache(b, zone)
        var fetched = 0; var failures = 0; var missing = 0
        var last: String? = null
        for ((z, x, y) in ZoneDownload.tiles(b, zone)) {
            val idx = MapTileIndex.getTileIndex(z, x, y)
            if (cache.exists(src, idx)) continue
            val r = runCatching { download(src, cache, idx) }
            if (r.isSuccess) { if (r.getOrDefault(false)) fetched++; failures = 0; continue }
            missing++; last = reason(r.exceptionOrNull())
            if (++failures >= MAX_FAILURES) return Outcome(fetched, last)
        }
        return Outcome(fetched, if (missing == 0) null else "$missing tuiles manquantes ($last)")
    }

    /** Vrai si la tuile a été enregistrée, faux si le serveur n'en a pas à cet endroit ; exception si le réseau échoue. */
    private fun download(src: OnlineTileSourceBase, cache: SiteTileCache, idx: Long): Boolean {
        val c = URL(src.getTileURLString(idx)).openConnection() as HttpURLConnection
        try {
            c.connectTimeout = 8_000; c.readTimeout = 12_000
            val conf = Configuration.getInstance()
            c.setRequestProperty(conf.userAgentHttpHeader, conf.userAgentValue)
            val code = c.responseCode
            if (code == 204 || code == 400 || code == 404) return false
            if (code != 200) throw IOException("réponse HTTP $code")
            val bytes = c.inputStream.use { it.readBytes() }
            if (bytes.isEmpty()) throw IOException("réponse vide")
            cache.saveFile(src, idx, ByteArrayInputStream(bytes), src.tileSourcePolicy.computeExpirationTime(c, System.currentTimeMillis()))
            // SqlTileWriter.saveFile renvoie toujours false (osmdroid 6.1.20) : seule la relecture prouve l'enregistrement.
            if (!cache.exists(src, idx)) throw IOException("tuile non enregistrée sur le téléphone")
            return true
        } finally { c.disconnect() }
    }

    private fun reason(t: Throwable?): String = when (t) {
        is java.net.UnknownHostException -> "adresse du serveur introuvable (DNS)"
        is java.net.SocketTimeoutException -> "délai dépassé"
        else -> t?.message ?: t?.javaClass?.simpleName ?: "erreur inconnue"
    }
}

/** Searches at most [TileCachePolicy.MAX_APPROX_LEVELS] lower zooms for a missing tile (osmdroid #1106). */
private class BoundedApproximater : MapTileApproximater() {
    override fun approximateTileFromLowerZoom(idx: Long): Bitmap? {
        for (d in TileCachePolicy.approximationLevels(MapTileIndex.getZoom(idx))) approximateTileFromLowerZoom(idx, d)?.let { return it }
        return null
    }
}

class SiteTileProvider(ctx: Context, src: ITileSource, cache: IFilesystemCache) : MapTileProviderBasic(ctx, src, cache) {
    override fun createApproximater(
        a: MapTileFileStorageProviderBase?, b: MapTileFileStorageProviderBase?, c: MapTileFileStorageProviderBase?,
    ): MapTileApproximater = BoundedApproximater().apply { a?.let(::addProvider); b?.let(::addProvider); c?.let(::addProvider) }
}

/** Cadastre overlay source: only the tiles looked at are cached (osmdroid default cache), never bulk-downloaded. */
fun cadastreTileSource(): ITileSource =
    object : OnlineTileSourceBase("IGN-CADASTRE", 0, 19, 256, ".png", arrayOf(Basemap.IGN_WMTS), Basemap.CADASTRE_ATTRIBUTION,
        TileSourcePolicy(2, TileSourcePolicy.FLAG_NO_BULK or TileSourcePolicy.FLAG_NO_PREVENTIVE)) {
        override fun getTileURLString(idx: Long) = Basemap.cadastreTileUrl(MapTileIndex.getZoom(idx), MapTileIndex.getX(idx), MapTileIndex.getY(idx))
    }
