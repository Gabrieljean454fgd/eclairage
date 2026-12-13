package app.lumisite.android.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.ui.Alignment
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import app.lumisite.android.data.Ids
import app.lumisite.android.data.SitePosition
import app.lumisite.android.data.OsmClient
import app.lumisite.android.data.Repository
import app.lumisite.android.data.RecentZone
import app.lumisite.android.sync.NearbyMesh
import app.lumisite.core.sync.Link
import app.lumisite.core.sync.SyncRole2
import app.lumisite.core.model.BBox
import app.lumisite.core.osm.AddressHistory
import app.lumisite.core.osm.Bboxes
import app.lumisite.core.osm.CallCapReached
import app.lumisite.core.osm.Geocoding
import app.lumisite.core.osm.OsmGuard
import app.lumisite.core.osm.OsmHttpException
import app.lumisite.core.osm.Overpass
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AssistChip
import androidx.compose.material3.TextButton
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.ImeAction
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withTimeoutOrNull
import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.geo.LatLon
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.model.OsmSnapshot
import app.lumisite.core.model.SessionHeader
import app.lumisite.core.model.Site
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** En dessous, l'Accueil alerte : avec un stockage plein, chaque écriture bloque l'AR. */
private const val LOW_STORAGE_MB = 3072L
/** Nettoyage demandé depuis l'Accueil : seul un export des dix dernières minutes (en cours ou en partage) est gardé. */
private const val MANUAL_PRUNE_AGE_MS = 600_000L
private fun storageLabel(mb: Long): String = if (mb >= 1024) "%.1f Go".format(Locale.FRANCE, mb / 1024.0) else "$mb Mo"

fun fmtTime(ms: Long): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(Date(ms))

/** Nom de lieu court à partir d'un libellé IGN/Nominatim (ville ou lieu, comme le dictaphone d'Apple). */
internal fun placeName(full: String): String {
    val parts = full.split(',').map { it.trim() }.filter { it.isNotEmpty() }
    if (parts.isEmpty()) return full.trim()
    if (parts.size == 1) return parts[0]
    val last = parts.last()
    val firstIsNumbered = parts.first().firstOrNull()?.isDigit() == true
    return if (firstIsNumbered && last.any { it.isLetter() }) last else parts.first()
}

@Composable
fun HomeScreen(repo: Repository, onOpen: (Site) -> Unit, onNew: () -> Unit, onSettings: () -> Unit = {}, onSync: () -> Unit = {}) {
    val sites = remember { repo.sitesByLastWork() }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    val scope = rememberCoroutineScope()
    // build 199 point 1e: badge showing the Nearby synchro still runs after leaving Accueil > Sync.
    val mesh by NearbyMesh.state.collectAsState()
    // 02/12 : « esclave automatique » (Pixel 7) : l'appli se met en captation-synchro à l'ouverture et attend le maître, comme l'iPhone.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        // 03/12 : plus de case à cocher. Un téléphone qui n'est pas maître attend un maître ; « Saisie (maître) » le rend maître.
        if (!NearbyMesh.state.value.running && app.lumisite.android.ui.nearbyPermissionsGranted(ctx))
            NearbyMesh.start(ctx, app.lumisite.core.sync.SyncRole2.CAPTATION_ESCLAVE, standby = true)
    }
    var exporting by remember { mutableStateOf<String?>(null) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    // 04/12 : le Pixel 7 était plein (0 octet libre, 22 Go d'anciens ZIP d'export gardés dans l'application) et chaque écriture
    // bloquait l'AR. Place libre et anciens exports privés (Mo), relus après chaque export ou nettoyage.
    var storageTick by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    var storage by remember { mutableStateOf<Pair<Long, Long>?>(null) }
    var cleaning by remember { mutableStateOf(false) }
    LaunchedEffect(storageTick, exporting) {
        storage = withContext(Dispatchers.IO) { (ctx.filesDir.usableSpace shr 20) to (repo.staleExportBytes(MANUAL_PRUNE_AGE_MS) shr 20) }
    }
    var exportPct by androidx.compose.runtime.remember { androidx.compose.runtime.mutableIntStateOf(0) }
    fun exportProject(s: Site) {
        exporting = s.id; exportMsg = null; exportPct = 0
        val endingSynchro = NearbyMesh.finishSite(s.id)
        scope.launch {
            try {
                endingSynchro?.join()
                val zip = withContext(Dispatchers.IO) { repo.exportProject(s) { exportPct = it } }
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
                    withContext(Dispatchers.IO) { repo.publishToDownloads(zip) }
                    exportMsg = "Enregistré dans Téléchargements : ${zip.name}"
                } else exportMsg = "Paquet prêt : ${zip.name} (Android < 10 : utilisez le partage)"
                val uri = androidx.core.content.FileProvider.getUriForFile(ctx, ctx.packageName + ".files", zip)
                ctx.startActivity(android.content.Intent.createChooser(android.content.Intent(android.content.Intent.ACTION_SEND).setType("application/zip")
                    .putExtra(android.content.Intent.EXTRA_STREAM, uri).addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION), "Partager le projet")
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            } catch (e: Exception) { exportMsg = "Échec de l'export du projet : ${e.message ?: e}" }
            finally { exporting = null }
        }
    }
    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Text("LumiSite : diagnostic éclairage", style = MaterialTheme.typography.headlineSmall)
        Text(accueilBuildLabel(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("accueil_version"))
        Text("Toutes les données restent sur l'appareil jusqu'à l'export.", style = MaterialTheme.typography.bodySmall)
        storage?.let { (freeMb, staleMb) ->
            val low = freeMb < LOW_STORAGE_MB
            if (low || staleMb >= 1024) Card(Modifier.fillMaxWidth().padding(top = 8.dp).testTag("accueil_stockage"),
                colors = if (low) androidx.compose.material3.CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                    else androidx.compose.material3.CardDefaults.cardColors()) {
                Column(Modifier.padding(12.dp)) {
                    Text(if (low) "Stockage presque plein : ${storageLabel(freeMb)} libres. L'AR saccade et les enregistrements peuvent échouer."
                        else "Anciens exports gardés dans l'application : ${storageLabel(staleMb)}.", style = MaterialTheme.typography.bodyMedium)
                    if (staleMb > 0) {
                        Text("Ces ZIP sont déjà copiés dans Téléchargements. Les relevés et les captations ne sont pas touchés.", style = MaterialTheme.typography.bodySmall)
                        Button(enabled = !cleaning && exporting == null, onClick = {
                            cleaning = true
                            scope.launch {
                                val freed = withContext(Dispatchers.IO) { repo.pruneExports(MANUAL_PRUNE_AGE_MS) }
                                cleaning = false; storageTick++
                                exportMsg = "${storageLabel(freed shr 20)} libérés sur le téléphone"
                            }
                        }, modifier = Modifier.testTag("accueil_stockage_liberer")) { Text(if (cleaning) "Nettoyage…" else "Libérer ${storageLabel(staleMb)}") }
                    } else Text("Supprimez d'anciens fichiers du téléphone (Téléchargements : exports LumiSite déjà transférés, vidéos).", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(onClick = onNew, modifier = Modifier.testTag("accueil_nouveau_releve")) { Text("Nouveau relevé") }
            OutlinedButton(onClick = onSettings, modifier = Modifier.testTag("accueil_reglages")) { Text("Réglages") }
            OutlinedButton(onClick = onSync, modifier = Modifier.testTag("accueil_synchro")) { Text("Sync", maxLines = 1) }
        }
        if (mesh.running) {
            val connected = mesh.peers.count { it.link == Link.CONNECTED }
            Text(if (mesh.role == SyncRole2.SAISIE_MAITRE) "Sync maître active · $connected esclave(s)" else "Sync esclave active · " + (mesh.slaveMasterName ?: "recherche du maître"),
                color = if (mesh.role == SyncRole2.SAISIE_MAITRE) Color(0xFF2E7D32) else Color(0xFFEF6C00),
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("accueil_synchro_active"))
        }
        exportMsg?.let { Text(it, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall) }
        Spacer(Modifier.height(16.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(sites) { s ->
                Card(Modifier.fillMaxWidth().clickable { onOpen(s) }) {
                    Column(Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(s.name, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                            TextButton(enabled = exporting == null, onClick = { exportProject(s) }, modifier = Modifier.testTag("accueil_site_exporter")) { Text(if (exporting == s.id) "Export… $exportPct %" else "⇪ Exporter") }
                        }
                        Text("%.6f, %.6f · %s · OSM : %s".format(s.origin.lat, s.origin.lon, s.originSource,
                            s.osm?.let { "${it.features.size} objets" } ?: "aucune donnée"), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
    }
}

private enum class TapMode { ORIGIN, RECT }

@Composable
fun SiteEditorScreen(repo: Repository, stageOsmSource: (OsmClient.Fetched) -> java.io.File, onSave: (Site, java.io.File?) -> Unit, onCancel: () -> Unit) {
    val focusManager = LocalFocusManager.current
    val ctx = LocalContext.current
    val recentZones = remember { repo.recentZones() }
    var recentAddresses by remember { mutableStateOf(repo.recentAddresses()) }
    var addressFocused by remember { mutableStateOf(false) }
    var nameTouched by remember { mutableStateOf(false) }
    var positionAllowed by remember { mutableStateOf(SitePosition.granted(ctx)) }
    val locationPermissions = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        positionAllowed = SitePosition.granted(ctx)
    }
    var fix by remember { mutableStateOf<SitePosition.Fix?>(null) }
    var lookingForPosition by remember { mutableStateOf(false) }
    val nearPos = fix?.point
    var nearbyCity by remember { mutableStateOf<String?>(null) }
    BackHandler(onBack = onCancel)
    val scope = rememberCoroutineScope()
    var name by remember { mutableStateOf("") }
    var query by remember { mutableStateOf("") }
    var explicitSearch by remember { mutableStateOf<Pair<String, Int>?>(null) }
    var chosenAddress by remember { mutableStateOf<String?>(null) }
    var addressHint by remember { mutableStateOf<String?>(null) }
    var results by remember { mutableStateOf<List<Geocoding.Place>>(emptyList()) }
    var latText by remember { mutableStateOf("") }
    var lonText by remember { mutableStateOf("") }
    var coordinatesTouched by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf<LatLon?>(null) }
    var originSource by remember { mutableStateOf("") }
    var center by remember { mutableStateOf(LatLon(46.6, 2.4)) }
    var recenter by remember { mutableStateOf(0) }
    var zoom by remember { mutableStateOf(5.5) }
    // v176a-bis: several rectangles; the site is their union (bbox = envelope).
    var rects by remember { mutableStateOf<List<BBox>>(emptyList()) }
    var selRect by remember { mutableStateOf<Int?>(null) }
    var grab by remember { mutableStateOf<app.lumisite.core.osm.SiteRects.Hit?>(null) }
    var downAt by remember { mutableStateOf<LatLon?>(null) }
    var moved by remember { mutableStateOf(false) }
    var editPreview by remember { mutableStateOf<BBox?>(null) }
    var metersPerDp by remember { mutableStateOf(1.0) }
    var cornerA by remember { mutableStateOf<LatLon?>(null) }
    var tapMode by remember { mutableStateOf(TapMode.ORIGIN) }
    // Snapshot only: the raw bodies are written to a pending file at once and never kept in UI state.
    var fetched by remember { mutableStateOf<OsmClient.Fetched?>(null) }
    var staged by remember { mutableStateOf<java.io.File?>(null) }
    var failure by remember { mutableStateOf<OsmGuard.Failure?>(null) }
    var tooLarge by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<List<String>>(emptyList()) }
    var dragRect by remember { mutableStateOf<BBox?>(null) }
    var missingOrigin by remember { mutableStateOf(false) }
    var radius by remember { mutableStateOf("80") }
    var apiUrl by remember { mutableStateOf(OsmClient.osmApiBase) }
    var showUrls by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    // A2: null = not fetched, LOADING, OK, ERROR.
    var osmState by remember { mutableStateOf<String?>(null) }
    val osm = fetched?.snapshot

    fun setOrigin(p: LatLon, src: String) { origin = p; originSource = src; center = p; recenter++; latText = "%.7f".format(Locale.ROOT, p.lat); lonText = "%.7f".format(Locale.ROOT, p.lon) }
    fun envelope() = app.lumisite.core.osm.SiteRects.envelope(rects)
    fun setRects(l: List<BBox>) {
        rects = l; selRect = selRect?.takeIf { it < l.size }; fetched = null; osmState = null; staged = null; failure = null; selected = emptyList()
        val e = app.lumisite.core.osm.SiteRects.envelope(l)
        tooLarge = e != null && !OsmGuard.areaOk(e)
        if (origin == null && e != null) setOrigin(Bboxes.center(e), "BBOX_CENTER")
    }
    fun setRect(b: BBox) { selRect = null; setRects(listOf(b)) }

    LaunchedEffect(Unit) {
        if (!positionAllowed) locationPermissions.launch(SitePosition.permissions.toTypedArray())
    }
    LaunchedEffect(positionAllowed) {
        if (!positionAllowed) return@LaunchedEffect
        lookingForPosition = true
        withTimeoutOrNull(12_000) {
            SitePosition.fixes(ctx).collect { next ->
                val previous = fix
                if (previous == null || (previous.accuracyM > 100f && next.accuracyM <= 100f)) fix = next
                if (origin == null && !coordinatesTouched && next.accuracyM <= 250f) {
                    setOrigin(next.point, "LOCALISATION APPROXIMATIVE")
                    zoom = if (next.accuracyM < 35f) 18.0 else 16.0
                    missingOrigin = false
                }
            }
        }
        lookingForPosition = false
    }

    LaunchedEffect(query, nearPos, nearbyCity, explicitSearch, chosenAddress) {
        results = emptyList()
        addressHint = null
        val q = query.trim()
        if (q.length < 3 || q == chosenAddress) return@LaunchedEffect
        val requested = explicitSearch?.first == q
        if (!requested) delay(850)
        if (nearPos == null && Geocoding.needsStreetName(q)) {
            addressHint = "Précisez le nom de la rue et la commune."
            return@LaunchedEffect
        }
        try {
            results = withContext(Dispatchers.IO) { OsmClient.search(q, nearPos, nearbyCity, allowFallback = requested) }
            if (results.isEmpty()) addressHint = if (Geocoding.needsStreetName(q)) "Précisez le nom de la rue."
                else if (requested) "Aucune adresse trouvée." else null
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) {
            addressHint = "Recherche indisponible. Saisissez les coordonnées ou touchez la carte."
        }
    }

    val unavailable = "Le serveur de contours est indisponible. Le site est utilisable sans contours."

    fun fetch(split: Boolean) {
        val b = envelope() ?: return
        val rs = rects
        if (!OsmGuard.areaOk(b)) { tooLarge = true; status = "Rectangle trop grand (%.4f degré carré, maximum %.2f) : réduisez-le.".format(Bboxes.areaDeg2(b), OsmGuard.MAX_AREA_DEG2); return }
        if (!OsmClient.isHttps(apiUrl)) { status = "L'URL de l'API OSM doit commencer par https://"; return }
        OsmClient.osmApiBase = apiUrl.trim().trimEnd('/')
        busy = true; failure = null; osmState = "LOADING"
        status = if (split) "Découpage en sous-zones (au plus ${OsmGuard.MAX_CALLS} appels)…" else "Requête API OSM…"
        scope.launch {
            val now = System.currentTimeMillis()
            val onCall = { n: Int -> scope.launch { status = "Découpage : appel $n / ${OsmGuard.MAX_CALLS}…" }; Unit }
            suspend fun fetchStaged(get: () -> OsmClient.Fetched): OsmClient.Fetched {
                val (r, file) = withContext(Dispatchers.IO) { val r = get(); r.copy(raw = emptyList()) to stageOsmSource(r) }
                staged = file; return r
            }
            fun show(f: OsmClient.Fetched, via: String) {
                fetched = f; osmState = "OK"
                val counts = f.snapshot.features.groupingBy { it.category }.eachCount()
                status = "$via : ${f.snapshot.features.size} objets $counts en ${f.calls} appel(s)." +
                    (if (f.capped) " Plafond de ${Overpass.MAX_ELEMENTS} éléments atteint : contours incomplets, réduisez le rectangle." else "") +
                    (if (f.missing.isEmpty()) "" else " Résultat PARTIEL : ${f.missing.size} sous-zone(s) encore trop dense(s) non récupérée(s).") +
                    " Les contours OSM peuvent être absents ou imprécis."
                selected = app.lumisite.core.osm.OsmSelection.buildingsIn(rs, f.snapshot.features)
                status += if (selected.isEmpty()) " Aucun bâtiment dans le rectangle : touchez un bâtiment pour l'ajouter (facultatif)."
                    else " ${selected.size} bâtiment(s) sélectionné(s) par le rectangle : touchez un bâtiment pour l'ajouter ou le retirer, ou créez le site."
            }
            try {
                show(fetchStaged { if (split) OsmClient.fetchMapSplit(b, now, onCall) else OsmClient.fetchMap(b, now) }, "API OSM")
            } catch (e: Exception) {
                if (Overpass.shouldFallback(e)) {
                    status = "API OSM indisponible (${(e as? OsmHttpException)?.let { "HTTP ${it.code}" } ?: e.javaClass.simpleName}) : bascule sur Overpass…"
                    try { show(fetchStaged { OsmClient.fetchOverpass(b, now) { n -> scope.launch { status = "Overpass : essai $n…" } } }, "Overpass (secours)") }
                    catch (e2: Exception) { status = unavailable }
                } else status = when (e) {
                    is OsmHttpException -> { failure = e.failure; when (e.failure) {
                        OsmGuard.Failure.TOO_MANY_NODES -> if (split) "Zone encore trop dense après découpage : réduisez le rectangle." else
                            "Zone trop dense pour l'API OSM (plus de 50 000 nœuds). Réduisez le rectangle, ou découpez-le et fusionnez les résultats."
                        OsmGuard.Failure.BBOX_TOO_LARGE -> "L'API OSM refuse ce rectangle (taille maximale dépassée) : réduisez-le."
                        else -> "API OSM : erreur HTTP ${e.code}. $unavailable"
                    } }
                    is CallCapReached -> "Plafond de ${e.calls} appels atteint : réduisez le rectangle. Le site est utilisable sans contours."
                    else -> "Contours indisponibles (${e.javaClass.simpleName}: ${e.message}). Le site est utilisable sans contours."
                }
            } finally { busy = false; if (osmState == "LOADING") osmState = "ERROR" }
        }
    }


    // Retour terrain 22/11 : plus de bouton « Récupérer » — les contours partent tout seuls une fois le rectangle posé.
    // (on ne retrace pas le rectangle : seul l'appel OSM est lancé, après un court délai et hors glissé.)
    LaunchedEffect(rects, grab, editPreview) {
        if (rects.isEmpty() || grab != null || editPreview != null) return@LaunchedEffect
        delay(800)
        if (!busy && fetched == null && !tooLarge) fetch(split = false)
    }

    LaunchedEffect(nearPos) {
        val p = nearPos ?: return@LaunchedEffect
        val place = withContext(Dispatchers.IO) { runCatching { OsmClient.reverse(p) }.getOrNull() } ?: return@LaunchedEffect
        nearbyCity = place.city
        if (!nameTouched && (origin == null || originSource == "LOCALISATION APPROXIMATIVE")) name = place.siteName
    }
    LaunchedEffect(origin, originSource) {
        val p = origin ?: return@LaunchedEffect
        if (nameTouched || originSource !in setOf("MAP_TAP", "COORDINATES", "BBOX_CENTER")) return@LaunchedEffect
        val place = withContext(Dispatchers.IO) { runCatching { OsmClient.reverse(p) }.getOrNull() } ?: return@LaunchedEffect
        if (origin == p && !nameTouched) name = place.siteName
    }

    val mapView: @Composable (Modifier) -> Unit = { m ->
        OsmMap(
            m, center, zoom,
            MapContent(origin = origin, features = osm?.features.orEmpty(), selectedFeatureRefs = selected.toSet(), picked = cornerA,
                rects = rects.mapIndexed { i, r -> if (i == grab?.index) editPreview ?: r else r } + listOfNotNull(dragRect), selectedRect = selRect),
            recenterKey = recenter,
            onTap = { focusManager.clearFocus(); setOrigin(it, "MAP_TAP"); missingOrigin = false },
            onFeatureTap = { f -> selected = app.lumisite.core.osm.OsmSelection.toggle(selected, f.ref) },
            // Sélection OSM (stage 2.7): press and drag one finger, the rectangle is drawn live; two fingers move the map.
            onScale = { metersPerDp = it },
            // v176a-bis « Tracer rectangle » active: one finger draws a new rectangle, or grabs a corner/side of the selected
            // one (stretch) or the inside of a rectangle (move); a tap selects/deselects. Two fingers still move the map.
            onFinger = if (tapMode == TapMode.RECT) { phase, ll ->
                val sr = app.lumisite.core.osm.SiteRects
                fun reset() { grab = null; downAt = null; cornerA = null; dragRect = null; editPreview = null; moved = false }
                fun autoFetch() { envelope()?.let { if (OsmGuard.areaOk(it)) fetch(split = false) } }
                when (phase) {
                    FingerPhase.DOWN -> {
                        reset(); downAt = ll
                        val (tLat, tLon) = sr.tolerance(ll, 24 * metersPerDp)
                        grab = sr.hit(rects, ll, tLat, tLon, selRect)
                        if (grab == null) cornerA = ll
                    }
                    FingerPhase.MOVE -> downAt?.let { a ->
                        val (tLat, tLon) = sr.tolerance(a, 6 * metersPerDp)
                        if (!moved && (kotlin.math.abs(ll.lat - a.lat) > tLat || kotlin.math.abs(ll.lon - a.lon) > tLon)) moved = true
                        if (moved) grab?.let { g -> editPreview = sr.drag(rects[g.index], g.handle, a, ll) } ?: run { dragRect = Bboxes.fromCorners(a, ll) }
                    }
                    FingerPhase.UP -> {
                        val a = downAt; val g = grab
                        if (a != null) when {
                            !moved -> selRect = g?.index
                            g != null -> { val r = sr.drag(rects[g.index], g.handle, a, ll); setRects(rects.toMutableList().also { it[g.index] = r }); selRect = g.index; autoFetch() }
                            else -> { setRects(rects + Bboxes.fromCorners(a, ll)); selRect = rects.size - 1; autoFetch() }
                        }
                        reset()
                    }
                    FingerPhase.CANCEL -> reset()
                }
            } else null,
        )
    }
    // imePadding + adjustResize: the keyboard never hides the focused field; the form scrolls (verticalScroll).
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize().imePadding()) {
    val portrait = maxHeight > maxWidth
    @Composable fun panel(m: Modifier) {
        Column(m.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("nouveau_site_retour")) { Text("← Retour") }
                Spacer(Modifier.width(8.dp))
                Text("Nouveau site", style = MaterialTheme.typography.titleLarge)
            }
            OutlinedTextField(
                name, { name = it; nameTouched = true }, label = { Text("Nom du site *") }, modifier = Modifier.testTag("nouveau_site_nom_du_site").fillMaxWidth(), singleLine = true,
                isError = name.isBlank(), supportingText = { if (name.isBlank()) Text("Nom de projet requis") },
            )
            HorizontalDivider()
            Text("1. Rechercher (IGN, puis Nominatim), saisir des coordonnées ou toucher la carte", style = MaterialTheme.typography.labelLarge)
            OutlinedTextField(
                query, { query = it; chosenAddress = null; explicitSearch = null }, label = { Text("Adresse / lieu") },
                modifier = Modifier.testTag("nouveau_site_adresse_lieu").fillMaxWidth().onFocusChanged { addressFocused = it.isFocused },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search), keyboardActions = KeyboardActions(onSearch = {
                    val q = query.trim()
                    if (q.length >= 3) recentAddresses = repo.addRecentAddress(q, null, null)
                    chosenAddress = null
                    explicitSearch = q to ((explicitSearch?.second ?: 0) + 1)
                }),
            )
            // Build 199 + retour 22/11 : récentes proposées dès le clic dans le champ (même vide), hors réseau.
            val qNorm = AddressHistory.normalize(query)
            val recentSugg = AddressHistory.suggest(recentAddresses, query, nearPos?.lat, nearPos?.lon)
                .filter { AddressHistory.normalize(it.text) != qNorm }
                .filter { a ->
                    if (!Geocoding.needsStreetName(query)) true else {
                        val p = nearPos; val la = a.lat; val lo = a.lon
                        p != null && la != null && lo != null && AddressHistory.distanceM(p.lat, p.lon, la, lo) <= 30_000
                    }
                }
            if ((addressFocused || query.isNotBlank()) && recentSugg.isNotEmpty()) {
                Text("Adresses récentes", style = MaterialTheme.typography.labelMedium)
                recentSugg.forEachIndexed { i, a ->
                    Text(a.text, Modifier.fillMaxWidth().testTag("nouveau_site_adresse_recente_${i + 1}").clickable {
                        focusManager.clearFocus() // le clavier cachait la carte zoomée
                        query = a.text
                        recentAddresses = repo.addRecentAddress(a.text, a.lat, a.lon)
                        val la = a.lat; val lo = a.lon
                        if (la != null && lo != null) {
                            setOrigin(LatLon(la, lo), "ADRESSE RECENTE"); zoom = 19.0; missingOrigin = false
                            if (!nameTouched) name = placeName(a.text)
                            chosenAddress = a.text.trim()
                            results = emptyList()
                        } else { explicitSearch = a.text.trim() to ((explicitSearch?.second ?: 0) + 1) }
                    }.padding(6.dp), style = MaterialTheme.typography.bodySmall)
                }
            }
            results.forEach { r ->
                Text("${r.name} (${r.source})", Modifier.fillMaxWidth().clickable {
                    focusManager.clearFocus()
                    setOrigin(LatLon(r.lat, r.lon), "${r.source} ${r.ref ?: ""}".trim()); zoom = 19.0; missingOrigin = false
                    recentAddresses = repo.addRecentAddress(r.name, r.lat, r.lon)
                    if (!nameTouched) name = r.siteName
                    chosenAddress = r.name.trim(); query = r.name; results = emptyList()
                }.padding(6.dp), style = MaterialTheme.typography.bodySmall)
            }
            addressHint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Row {
                OutlinedTextField(latText, { latText = it; coordinatesTouched = true }, label = { Text("Latitude (WGS84)") }, isError = missingOrigin, modifier = Modifier.testTag("nouveau_site_latitude_wgs84").weight(1f))
                Spacer(Modifier.width(8.dp))
                OutlinedTextField(lonText, { lonText = it; coordinatesTouched = true }, label = { Text("Longitude") }, isError = missingOrigin, modifier = Modifier.testTag("nouveau_site_longitude").weight(1f))
            }
            OutlinedButton(onClick = {
                focusManager.clearFocus() // otherwise the focused field is brought back into view whenever the form grows (OSM results)
                val la = latText.replace(',', '.').toDoubleOrNull(); val lo = lonText.replace(',', '.').toDoubleOrNull()
                if (la == null || lo == null || la !in -90.0..90.0 || lo !in -180.0..180.0) status = "Coordonnées invalides." else { setOrigin(LatLon(la, lo), "COORDINATES"); zoom = 18.0; missingOrigin = false }
            }, modifier = Modifier.testTag("nouveau_site_utiliser_ces_coordonnees")) { Text("Utiliser ces coordonnées") }
            Text(origin?.let { "Origine : %.7f, %.7f (%s)".format(it.lat, it.lon, originSource) } ?: when {
                lookingForPosition -> "Recherche de la position…"
                !positionAllowed -> "Localisation non autorisée · utilisez l’adresse ou la carte."
                else -> "Position indisponible · utilisez l’adresse ou la carte."
            }, style = MaterialTheme.typography.bodySmall,
                color = if (missingOrigin) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface)
            HorizontalDivider()
            Text("2. Rectangle du site (conservé même sans OSM)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val drawing = tapMode == TapMode.RECT
                OutlinedButton(
                    onClick = { focusManager.clearFocus(); tapMode = if (drawing) TapMode.ORIGIN else TapMode.RECT; cornerA = null },
                    colors = if (drawing) androidx.compose.material3.ButtonDefaults.outlinedButtonColors(containerColor = androidx.compose.ui.graphics.Color(0xFFFF9800), contentColor = androidx.compose.ui.graphics.Color.Black)
                        else androidx.compose.material3.ButtonDefaults.outlinedButtonColors(),
                    modifier = Modifier.testTag("nouveau_site_tracer_le_rectangle"),
                ) { Text(if (drawing) "Tracer rectangle : actif" else "Tracer rectangle") }
                OutlinedTextField(radius, { radius = it }, label = { Text("Demi-côté (m)") }, modifier = Modifier.testTag("nouveau_site_demi_cote_m").width(110.dp), singleLine = true)
                OutlinedButton(enabled = origin != null, onClick = { setRect(OsmClient.bboxAround(origin!!, radius.toDoubleOrNull()?.coerceIn(10.0, 500.0) ?: 80.0)) }, modifier = Modifier.testTag("nouveau_site_autour_de_l_origine")) { Text("Autour de l'origine") }
            }
            if (recentZones.isNotEmpty()) Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Zones récentes :", style = MaterialTheme.typography.bodySmall, modifier = Modifier.align(Alignment.CenterVertically))
                recentZones.forEach { z -> AssistChip({ setRect(z.bbox); center = Bboxes.center(z.bbox); zoom = z.zoom; recenter++ }, { Text(z.name) }, modifier = Modifier.testTag("nouveau_site_zone_recente_" + z.name.lowercase().replace(Regex("[^a-z0-9]+"), "_"))) }
            }
            fun sizeM(b: BBox) = "%.0f × %.0f m".format((b.east - b.west) * 111_320.0 * kotlin.math.cos(Math.toRadians((b.north + b.south) / 2)), (b.north - b.south) * 111_320.0)
            if (tapMode == TapMode.RECT) Text("Glissez un doigt pour tracer un rectangle ; touchez un rectangle pour le sélectionner, puis glissez un coin ou un côté pour l'étirer, l'intérieur pour le déplacer. Deux doigts : déplacer ou zoomer la carte.",
                style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("nouveau_site_aide_rectangle"))
            envelope()?.let { b ->
                Text((if (rects.size == 1) "Rectangle : environ ${sizeM(b)}" else "Rectangles : ${rects.size}, ensemble d'environ ${sizeM(b)}") +
                    (if (tooLarge) " — trop grand (%.4f degré carré, max %.2f)".format(Bboxes.areaDeg2(b), OsmGuard.MAX_AREA_DEG2) else ""),
                    style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("nouveau_site_rectangles"))
            }
            selRect?.let { i -> rects.getOrNull(i)?.let { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Rectangle ${i + 1} sélectionné : environ ${sizeM(r)}", Modifier.weight(1f).testTag("nouveau_site_rectangle_selection"), style = MaterialTheme.typography.bodySmall)
                    OutlinedButton(onClick = {
                        setRects(rects.filterIndexed { k, _ -> k != i }); selRect = null
                        envelope()?.let { if (OsmGuard.areaOk(it)) fetch(split = false) }
                    }, modifier = Modifier.testTag("nouveau_site_supprimer_rectangle")) { Text("Supprimer") }
                }
            } }
            HorizontalDivider()
            Text("3. (Optionnel) Contours OSM du rectangle (API OSM v0.6)", style = MaterialTheme.typography.labelLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {                if (tooLarge || failure == OsmGuard.Failure.TOO_MANY_NODES || failure == OsmGuard.Failure.BBOX_TOO_LARGE)
                    OutlinedButton(enabled = !busy, onClick = { setRects(rects.map { Bboxes.scaled(it, 0.5) }); status = "Rectangle réduit de moitié (côtés). Touchez « Récupérer »." }, modifier = Modifier.testTag("nouveau_site_reduire")) { Text("Réduire") }
                if (failure == OsmGuard.Failure.TOO_MANY_NODES)
                    OutlinedButton(enabled = !busy, onClick = { fetch(split = true) }, modifier = Modifier.testTag("nouveau_site_decouper_et_fusionner")) { Text("Découper et fusionner") }
            }
            TextButton(onClick = { showUrls = !showUrls }, modifier = Modifier.testTag("nouveau_site_api_osm_v0_6")) { Text(if (showUrls) "Masquer l'URL du service" else "URL du service OSM…") }
            if (showUrls) OutlinedTextField(apiUrl, { apiUrl = it }, label = { Text("API OSM v0.6") }, modifier = Modifier.testTag("nouveau_site_api_osm_v0_6_2").fillMaxWidth(), singleLine = true)
            if (selected.isNotEmpty()) Text("Bâtiment(s) sélectionné(s) : ${selected.joinToString()}", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("nouveau_site_batiments_selectionnes"))
            status?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary) }
            HorizontalDivider()
            osmState?.let { st ->
                val (txt, col) = when (st) {
                    "LOADING" -> "Récupération des données OSM…" to androidx.compose.ui.graphics.Color(0xFFE65100)
                    "OK" -> "Données OSM récupérées : ${osm?.features?.size ?: 0} objets" to androidx.compose.ui.graphics.Color(0xFF2E7D32)
                    else -> "Données OSM non récupérées : « Créer sans contours OSM » reste possible." to androidx.compose.ui.graphics.Color(0xFFC62828)
                }
                Text(txt, color = androidx.compose.ui.graphics.Color.White, style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth().background(col).padding(8.dp).testTag("nouveau_site_osm_etat"))
            }
            if (missingOrigin) Text("Il manque l'origine du site : recherchez une adresse, saisissez latitude et longitude puis « Utiliser ces coordonnées », ou touchez la carte.",
                color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("nouveau_site_manque"))
            Row {
                // Always enabled (stage 2.6): the check happens on press and says what is missing.
                Button(onClick = {
                    val o = origin ?: run { missingOrigin = true; return@Button }
                    val siteName = name.trim().ifEmpty { "Site " + SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT).format(Date()) }
                    envelope()?.let { repo.addRecentZone(app.lumisite.android.data.RecentZone(siteName, it, zoom)) }
                    onSave(Site(
                        id = Ids.new("site"), name = siteName, origin = o, originSource = originSource, createdUtcMs = System.currentTimeMillis(),
                        crs = listOf(
                            app.lumisite.core.geo.CrsInfo("EPSG:4326", "GEOGRAPHIC", "WGS84 lat/lon degrees", axes = listOf("lat", "lon"), units = "deg"),
                            LocalTangentPlane(o).crsInfo(),
                        ),
                        osm = osm, selectedBuildingOsmRef = selected.firstOrNull(), selectedBuildingOsmRefs = selected, bbox = envelope() ?: osm?.bbox, rects = rects,
                    ), staged)
                }, modifier = Modifier.testTag("nouveau_site_creer")) { Text(if (osm == null) "Créer sans contours OSM" else "Créer le site") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = onCancel, modifier = Modifier.testTag("nouveau_site_annuler")) { Text("Annuler") }
            }
        }
    }
    val mapShare = if (portrait) (if (rects.isEmpty()) 0.58f else 0.50f) else 0.6f
    if (portrait) Column(Modifier.fillMaxSize()) { mapView(Modifier.fillMaxWidth().weight(mapShare)); panel(Modifier.fillMaxWidth().weight(1f - mapShare)) }
    else Row(Modifier.fillMaxSize()) { mapView(Modifier.weight(0.6f).fillMaxSize()); panel(Modifier.weight(0.4f)) }
    }
}

@Composable
fun SiteScreen(site: Site, sessions: List<SessionHeader>, surveys: List<SurveyPositions.Resolved>, onNewSession: () -> Unit, onResume: (SessionHeader) -> Unit, onBack: () -> Unit, exportState: (String) -> String? = { null }) {
    BackHandler(onBack = onBack)
    val ltp = remember(site.id) { LocalTangentPlane(site.origin) }
    val ctx = LocalContext.current
    val plan = remember(site.origin) { PlanStore.of(ctx, site.origin) }
    var planDialog by remember { mutableStateOf(false) }
    val planPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) planImportToast(ctx, plan, plan.import(ctx, uri, pdfDisplayName(ctx, uri) ?: "plan.pdf"))
    }
    if (planDialog) PlanSettingsDialog(plan, onCalibrate = { planDialog = false; plan.calibRequested = true }) { planDialog = false }
    // 04/12 : réseau de cibles du site (positions de référence des cibles imprimées), commun à toutes les sessions du site.
    val repo = remember { app.lumisite.android.data.Repository(ctx.applicationContext) }
    var targetsVersion by remember { mutableStateOf(0) }
    val targets = remember(site.id, targetsVersion) { repo.siteTargets(site) }
    val targetsPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val msg = runCatching {
                val text = readTextLimited(ctx, uri, 1_000_000) ?: throw IllegalArgumentException("fichier illisible, ou trop gros pour un réseau de cibles")
                val m = repo.importSiteTargets(site, text, "import " + (pdfDisplayName(ctx, uri) ?: "fichier"))
                targetsVersion++
                "Réseau de cibles importé : ${m.network.targets.size} cible(s), dont ${m.network.lockedCount} verrouillée(s)."
            }.getOrElse { "Import du réseau de cibles impossible : " + (it.message ?: it.javaClass.simpleName) }
            android.widget.Toast.makeText(ctx, msg, android.widget.Toast.LENGTH_LONG).show()
        }
    }
    // Site: phone portrait (< 600 dp) → single column (map on top, details full width); wider → map | details side by side.
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
        val narrow = maxWidth < 600.dp
        val map = @Composable { mapMod: Modifier ->
            OsmMap(mapMod, site.origin, 18.0, fitBox = app.lumisite.core.osm.OsmSelection.workBounds(site), content = MapContent(
            origin = site.origin, features = site.osm?.features.orEmpty(), selectedFeatureRef = site.selectedBuildingOsmRef, selectedFeatureRefs = site.selectedBuildingOsmRefs.toSet(),
            rect = if (site.rects.size > 1) null else site.bbox ?: site.osm?.bbox, rects = if (site.rects.size > 1) site.rects else emptyList(),
            points = surveys.mapNotNull { r -> r.site?.let { MapPoint(ltp.toLatLon(it.copy(u = 0.0)), "${r.event.kind} ${r.event.note ?: ""}", android.graphics.Color.MAGENTA) } },
        ), onTap = {}, siteBbox = app.lumisite.core.map.ZoneDownload.siteZone(site))
        }
        val details = @Composable { colMod: Modifier ->
            Column(colMod.padding(12.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = onBack, modifier = Modifier.testTag("site_retour")) { Text("← Retour") }
                Spacer(Modifier.width(8.dp))
                Text(site.name, Modifier.weight(1f).testTag("site_titre"), style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
            }
            Text("Origine %.7f, %.7f (%s)".format(site.origin.lat, site.origin.lon, site.originSource), style = MaterialTheme.typography.bodySmall)
            Text(site.osm?.let { "OSM : ${it.features.size} objets, récupérés le ${fmtTime(it.retrievedUtcMs)} (${it.license})" } ?: "Pas de données OSM (site défini manuellement)", style = MaterialTheme.typography.bodySmall)
            Text("Plan PDF : " + (plan.let { if (it.placement == null) "aucun (boutons ci-dessous ou menu Fond de la carte)" else it.name }), style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("plan_site_etat"))
            // Plans fournis : un bouton par PDF de files/plans_fournis, sans sélecteur de fichiers.
            val provided = remember(plan.version) { providedPlansForSite(ctx, plan) }
            provided.forEachIndexed { i, f ->
                val current = plan.placement != null && plan.name == f.name
                Button(onClick = { planImportToast(ctx, plan, plan.importFile(f)) }, modifier = Modifier.fillMaxWidth().testTag("plan_fourni_$i")) {
                    Text((if (current) "✓ " else "") + "Plan : ${f.name}", maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedButton(onClick = { planPicker.launch(arrayOf("application/pdf")) }, modifier = Modifier.weight(1f).testTag("plan_importer_autre")) {
                    Text("Importer un autre plan PDF…", maxLines = 2)
                }
                if (plan.placement != null) OutlinedButton(onClick = { planDialog = true }, modifier = Modifier.weight(1f).testTag("plan_reglages")) {
                    Text("Réglages du plan", maxLines = 2)
                }
                if (plan.placement != null) {
                    var sure by remember(plan.version) { mutableStateOf(false) }
                    OutlinedButton(onClick = { if (sure) { plan.remove(); sure = false } else sure = true }, modifier = Modifier.testTag("plan_supprimer")) {
                        Text(if (sure) "Supprimer ?" else "🗑", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            Text("Relevés : ${surveys.size} (${surveys.count { it.site == null }} sans position)", style = MaterialTheme.typography.bodySmall)
            Button(onClick = onNewSession, modifier = Modifier.testTag("site_nouvelle_session_terrain")) { Text("Nouvelle session terrain") }
            HorizontalDivider()
            Text("Sessions", style = MaterialTheme.typography.titleMedium)
            sessions.forEach { h ->
                Card(Modifier.fillMaxWidth().testTag("site_session_reprendre").clickable { onResume(h) }) {
                    Column(Modifier.padding(10.dp)) {
                        Text(h.name); Text("${h.id} · ${h.device.model} · reprendre / exporter", style = MaterialTheme.typography.bodySmall)
                        // D14: export state of the session, refreshed every second (manifest on disk + running worker).
                        val st by androidx.compose.runtime.produceState<String?>(null, h.id) {
                            while (true) { value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { exportState(h.id) }; kotlinx.coroutines.delay(1000) }
                        }
                        st?.let { Text(it, color = if (it.startsWith("Export en cours")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("site_session_etat")) }
                    }
                }
            }
            // En bas de la colonne : la place de « Nouvelle session terrain » et des sessions ne change pas.
            HorizontalDivider()
            Text(siteTargetsSummary(targets), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("site_reseau_cibles"))
            OutlinedButton(onClick = { targetsPicker.launch(arrayOf("application/json", "text/plain", "application/octet-stream")) },
                modifier = Modifier.testTag("site_reseau_cibles_importer")) { Text("Importer le réseau de cibles…") }
            }
        }
        if (narrow) Column(Modifier.fillMaxSize()) {
            map(Modifier.fillMaxWidth().weight(0.45f))
            details(Modifier.fillMaxWidth().weight(0.55f))
        } else Row(Modifier.fillMaxSize()) {
            map(Modifier.weight(0.6f).fillMaxSize())
            details(Modifier.weight(0.4f))
        }
    }
}

/** Site : état du réseau de cibles (04/12). Une cible verrouillée a une position de référence (cotée ou ajustée). */
fun siteTargetsSummary(n: app.lumisite.core.position.TargetNetwork): String {
    if (n.targets.isEmpty()) return "Réseau de cibles : aucune cible connue sur ce site. Elles s'enregistrent en les calant dans une session, ou par import."
    val taps = n.targets.size - n.lockedCount
    val ids = n.targets.map { it.id }.sorted().let { if (it.size <= 8) it.joinToString(", ") else it.take(8).joinToString(", ") + "…" }
    return "Réseau de cibles : ${n.targets.size} cible(s) ($ids) — ${n.lockedCount} verrouillée(s), $taps posée(s) au doigt." +
        " Une session s'y cale seule en les voyant."
}

/** Texte UTF-8 d'un document choisi, ou null s'il est illisible ou dépasse [maxBytes]. */
fun readTextLimited(ctx: android.content.Context, uri: android.net.Uri, maxBytes: Int): String? = runCatching {
    ctx.contentResolver.openInputStream(uri)?.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(8192)
        while (true) {
            val r = input.read(buf)
            if (r < 0) break
            out.write(buf, 0, r)
            if (out.size() > maxBytes) return@runCatching null
        }
        out.toByteArray().toString(Charsets.UTF_8)
    }
}.getOrNull()

/** Réglages > À propos: « v0.3.0-alpha (build <versionCode>) ». */
fun appVersionLabel(): String = "v${app.lumisite.android.BuildConfig.VERSION_NAME} (build ${app.lumisite.android.BuildConfig.VERSION_CODE})"

/** Accueil (build 199, point 0): « Build <versionCode> · <paquet> », <paquet> = branche de build (BuildConfig.PAQUET). */
fun accueilBuildLabel(): String = "Build ${app.lumisite.android.BuildConfig.VERSION_CODE} · ${app.lumisite.core.version.PaquetName.from(app.lumisite.android.BuildConfig.PAQUET)}"
