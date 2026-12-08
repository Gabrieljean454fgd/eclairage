package app.lumisite.android.data

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import app.lumisite.android.BuildConfig
import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.model.BBox
import app.lumisite.core.osm.AddressHistory
import app.lumisite.core.osm.Bboxes
import app.lumisite.core.osm.SavedAddress
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.position.TargetNetworks
import app.lumisite.core.export.ExportPackage
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import app.lumisite.core.journal.SessionReader
import app.lumisite.core.export.SessionExporter
import app.lumisite.core.sync.SynchroArchive
import app.lumisite.core.export.SessionImporter
import app.lumisite.core.export.ResumableExport
import app.lumisite.core.export.ResumableManifest
import app.lumisite.android.ExportWorker
import app.lumisite.core.export.SessionManifest
import app.lumisite.core.journal.LumiJson
import app.lumisite.core.journal.Segments
import app.lumisite.core.journal.Streams
import app.lumisite.core.model.SessionHeader
import app.lumisite.core.model.Site
import app.lumisite.core.geo.LatLon
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Local-only storage: everything lives under the app private files dir, no network needed. */
/** Âge minimal d'un ZIP d'export privé avant son nettoyage automatique (le partage qui suit l'export en a besoin). */
const val EXPORT_KEEP_MS = 3_600_000L

class Repository(private val ctx: Context) {
    private val root = ctx.filesDir
    // Re-created on every access: the private dir can be wiped while the app runs (pm clear / « Effacer les données », as
    // Maestro clearState does on a real phone); a directory created once at start-up would then be missing at the first write.
    private val sitesDir get() = File(root, "sites").apply { mkdirs() }
    private val sessionsDir get() = File(root, "sessions").apply { mkdirs() }
    val exportsDir get() = File(root, "exports").apply { mkdirs() }

    /** Atomic, fsynced write, re-read before returning: throws [java.io.IOException] with the reason instead of failing silently. */
    fun saveSite(site: Site) {
        val dir = sitesDir
        val f = File(dir, "${site.id}.json")
        val tmp = File(dir, "${site.id}.json.tmp")
        java.io.FileOutputStream(tmp).use { out -> out.write(LumiJson.encodeToString(Site.serializer(), site).toByteArray()); out.fd.sync() }
        if (!tmp.renameTo(f)) throw java.io.IOException("renommage impossible : ${tmp.path} -> ${f.name}")
        if (site(site.id) == null) throw java.io.IOException("site ${site.id} écrit mais illisible (${f.length()} octets)")
    }

    fun sites(): List<Site> = sitesDir.listFiles { f -> f.name.endsWith(".json") }.orEmpty()
        .mapNotNull { runCatching { LumiJson.decodeFromString(Site.serializer(), it.readText()) }.getOrNull() }
        .sortedByDescending { it.createdUtcMs }

    fun site(id: String): Site? = sites().firstOrNull { it.id == id }

    /**
     * Accueil (05/12) : le relevé sur lequel on a travaillé en dernier est en haut, sans date affichée. La date retenue est celle
     * de la dernière écriture du journal d'une de ses sessions ; un relevé sans session garde sa date de création.
     */
    fun sitesByLastWork(): List<Site> {
        val last = HashMap<String, Long>()
        sessionsDir.listFiles().orEmpty().forEach { d ->
            val h = File(d, Streams.HEADER).takeIf { it.exists() }
                ?.let { runCatching { LumiJson.decodeFromString(SessionHeader.serializer(), it.readText()) }.getOrNull() } ?: return@forEach
            val written = (File(d, Segments.DIR).listFiles { f -> f.name.startsWith("events.") }.orEmpty().toList() + File(d, Streams.EVENTS))
                .maxOfOrNull { it.lastModified() } ?: 0L
            last.merge(h.siteId, maxOf(h.createdUtcMs, written), ::maxOf)
        }
        return sites().sortedByDescending { maxOf(it.createdUtcMs, last[it.id] ?: 0L) }
    }

    fun sessionDir(sessionId: String) = File(sessionsDir, sessionId)

    // ---- Réseau de cibles du site (04/12) : positions de référence des cibles imprimées, gardées avec le SITE ----

    private fun siteTargetsFile(siteId: String) = File(File(sitesDir, siteId).apply { mkdirs() }, TargetNetworks.FILE)

    /**
     * Réseau de cibles du site. Terrain du 03/12 : le calage des cibles n'était gardé que dans la session, il fallait le redonner au
     * doigt à chaque nouvelle session. Au premier appel sur un site sans réseau, il est repris de la session la plus récente qui a
     * calé des cibles (son `cibles.json`) : le calage d'une visite sert aux suivantes.
     */
    /**
     * Réseau du site, rechargé et amélioré tout seul (08/12, « je ne veux pas avoir à recharger le JSON ») : tant qu'une cible
     * n'est pas verrouillée, il est recalculé à partir des mesures AR des sessions du site.
     */
    fun siteTargets(site: Site): TargetNetwork {
        val stored = storedSiteTargets(site)
        if (stored.targets.isEmpty() || stored.targets.all { it.locked }) return stored
        return runCatching {
            val past = sessions(site.id).sortedBy { it.createdUtcMs }.map { h ->
                app.lumisite.core.journal.Ndjson.readAll(app.lumisite.core.journal.Segments.files(sessionDir(h.id), Streams.EVENTS), app.lumisite.core.model.SessionEvent.serializer())
            }.map { it.items }
            val r = app.lumisite.core.position.TargetAdjust.adjust(stored, past, System.currentTimeMillis()) ?: return stored
            saveSiteTargets(site, r.network)
            DiagLog.i("CIBLE", "Réseau de cibles calculé automatiquement : ${r.locked.size} cible(s) verrouillée(s), cohérence ${(r.rmsM * 100).toInt()} cm")
            r.network
        }.getOrElse { DiagLog.e("CIBLE", "Calcul automatique du réseau de cibles impossible", it); stored }
    }

    private fun storedSiteTargets(site: Site): TargetNetwork {
        val siteId = site.id
        val f = siteTargetsFile(siteId)
        if (f.isFile) {
            runCatching { TargetNetworks.decode(f.readText()) }.onSuccess { return it.copy(siteId = siteId) }.onFailure {
                // Fichier illisible : mis de côté (jamais supprimé), puis reprise depuis les sessions comme pour un site sans réseau.
                DiagLog.e("CIBLE", "Réseau de cibles du site illisible, mis de côté (${f.name}.illisible)", it)
                f.renameTo(File(f.parentFile, f.name + ".illisible"))
            }
        }
        val seed = sessions(siteId).firstNotNullOfOrNull { h ->
            File(sessionDir(h.id), TargetNetworks.FILE).takeIf { it.isFile }
                ?.let { s -> runCatching { TargetNetworks.decode(s.readText()) }.getOrNull() }
                ?.takeIf { it.targets.isNotEmpty() }?.let { h to it }
        } ?: return TargetNetwork(siteId = siteId)
        val (h, n) = seed
        val net = n.copy(siteId = siteId, updatedUtcMs = h.createdUtcMs, origin = "session ${h.id}",
            targets = n.targets.map { it.copy(sessionId = h.id, updatedUtcMs = h.createdUtcMs) })
        runCatching { saveSiteTargets(site, net) }.onFailure { DiagLog.e("CIBLE", "Réseau de cibles du site non enregistré", it) }
        DiagLog.i("CIBLE", "Réseau de cibles du site repris de la session ${h.id} : ${net.targets.size} cible(s) posée(s) au doigt")
        return net
    }

    /** Écriture atomique (fichier temporaire synchronisé, puis renommage) ; le réseau porte l'origine du site (repère de ses positions). */
    fun saveSiteTargets(site: Site, n: TargetNetwork) {
        val f = siteTargetsFile(site.id)
        val tmp = File(f.parentFile, f.name + ".tmp")
        val doc = n.copy(siteId = site.id, originLat = site.origin.lat, originLon = site.origin.lon)
        java.io.FileOutputStream(tmp).use { out -> out.write(TargetNetworks.encode(doc).toByteArray()); out.fd.sync() }
        if (!tmp.renameTo(f)) throw java.io.IOException("renommage impossible : ${tmp.path} -> ${f.name}")
    }

    /**
     * Site > « Importer le réseau de cibles… » : réseau calculé ailleurs (cotes mesurées, ajustement en bloc), au format de
     * [TargetNetworks]. Les cibles importées remplacent celles de même numéro. [IllegalArgumentException] si le fichier ne convient pas.
     */
    fun importSiteTargets(site: Site, text: String, origin: String): TargetNetworks.Merge {
        val imported = runCatching { TargetNetworks.decode(text) }.getOrElse { throw IllegalArgumentException("ce fichier n'est pas un réseau de cibles LumiSite") }
        if (imported.targets.isEmpty()) throw IllegalArgumentException("ce fichier ne contient aucune cible")
        TargetNetworks.problems(imported).let { p -> if (p.isNotEmpty()) throw IllegalArgumentException(p.take(3).joinToString(" ; ")) }
        // Chaque téléphone a son identifiant de site : ce qui compte est l'origine du site, qui fixe le repère des positions.
        TargetNetworks.originOffsetM(imported, site.origin.lat, site.origin.lon)?.let { d ->
            if (d > TargetNetworks.ORIGIN_TOLERANCE_M) throw IllegalArgumentException("ce réseau est calculé pour une autre origine de site (à %.0f m de celle-ci)".format(d))
        }
        val m = TargetNetworks.merge(siteTargets(site), imported, System.currentTimeMillis(), origin)
        saveSiteTargets(site, m.network)
        DiagLog.i("CIBLE", "Réseau de cibles importé ($origin) : ${m.added.size} ajoutée(s), ${m.replaced.size} remplacée(s), ${m.kept.size} gardée(s), ${m.network.lockedCount} verrouillée(s)")
        return m
    }

    fun sessions(siteId: String): List<SessionHeader> = sessionsDir.listFiles().orEmpty()
        .mapNotNull { d -> File(d, Streams.HEADER).takeIf { it.exists() } }
        .mapNotNull { runCatching { LumiJson.decodeFromString(SessionHeader.serializer(), it.readText()) }.getOrNull() }
        .filter { it.siteId == siteId }
        .sortedByDescending { it.createdUtcMs }

    val publicStore = PublicStore(ctx)

    /**
     * Stage 1.6 result: [zip] is the local copy (sharing), [publicPath] the visible copy in
     * Documents/LumiSite/<site>/<session>/exports/ ([publicUri] to open it), [problems] the streaming re-read.
     */
    data class ExportResult(val zip: File, val manifest: SessionManifest, val problems: List<String>, val publicPath: String?, val publicUri: Uri?)

    /**
     * D14: resumable export (exports/<export-id>/manifest.json). Entries already written and synced are never rewritten;
     * the zip is verified (sizes + SHA-256) before its copy to Documents/LumiSite. Interruptible at any progress call.
     */
    fun export(site: Site, sessionId: String, progress: (ResumableExport.Progress) -> Unit = {}): ExportResult {
        val parts = listOf(PublicStore.siteFolder(site), sessionId, "exports")
        var copied: PublicStore.Copied? = null
        stageSynchroInto(site.id, sessionId)
        val r = ResumableExport.run(site, sessionDir(sessionId), exportsDir, "LumiSite Android ${BuildConfig.VERSION_NAME}", System.currentTimeMillis(), progress) { zip ->
            runCatching { publicStore.copy(zip, parts, zip.name) }
                .onFailure { DiagLog.e("EXPORT", "Copie de ${zip.name} vers ${PublicStore.displayPath(parts)}", it) }
                .getOrNull()?.also { copied = it }?.displayPath
        }
        return ExportResult(r.zip, r.sessionManifest, r.problems, copied?.displayPath ?: r.manifest.copiedTo, copied?.uri)
    }

    /** Export state of a session for the cards (Accueil, Site): running (live %), finished, or started and waiting. */
    fun exportState(sessionId: String): String? {
        ExportWorker.live[sessionId]?.let { return "Export en cours $it %" }
        val states = exportsDir.listFiles().orEmpty().filter { it.isDirectory && it.name.startsWith("$sessionId-") }
            .mapNotNull { File(it, ResumableExport.MANIFEST).takeIf(File::isFile)?.let { f -> runCatching { LumiJson.decodeFromString(ResumableManifest.serializer(), f.readText()) }.getOrNull() } }
            .sortedBy { it.createdUtcMs }
        val last = states.lastOrNull() ?: return null
        return if (last.state == ResumableExport.Step.TERMINE.name) "Exportée" else "Export en attente"
    }

    fun mirror(site: Site, sessionId: String, onEvent: (String, Throwable?) -> Unit) = publicStore.SessionMirror(site, sessionDir(sessionId), onEvent)

    data class ReimportResult(val sessionId: String, val path: String, val problems: List<String>, val skipped: String? = null)

    /**
     * « Réglages > Stockage > Réimporter une session depuis Documents/LumiSite »: copies every session found under the
     * folder chosen by the user (ACTION_OPEN_DOCUMENT_TREE) back into the app, verifies it, and restores its site.
     * A session already present locally is not overwritten.
     */
    fun reimport(tree: Uri): List<ReimportResult> = publicStore.findSessions(tree).map { found ->
        val local = sessionDir(found.name)
        if (File(local, Streams.HEADER).exists()) return@map ReimportResult(found.name, found.path, emptyList(), "déjà présente dans l'appli")
        val staging = File(sessionsDir, ".import-${found.name}").apply { deleteRecursively() }
        val problems = runCatching { publicStore.importSession(tree, found, staging) }.getOrElse { listOf("lecture impossible : ${it.message}") }.toMutableList()
        val header = runCatching { LumiJson.decodeFromString(SessionHeader.serializer(), File(staging, Streams.HEADER).readText()) }.getOrNull()
        if (header == null) { staging.deleteRecursively(); return@map ReimportResult(found.name, found.path, problems + "en-tête illisible") }
        val siteFile = File(staging, "site.json")
        if (site(header.siteId) == null) {
            runCatching { saveSite(LumiJson.decodeFromString(Site.serializer(), siteFile.readText())) }.onFailure { problems += "site.json illisible : site non restauré" }
        }
        check(staging.renameTo(sessionDir(header.id))) { "Impossible d'installer la session ${header.id}" }
        ReimportResult(header.id, found.path, problems)
    }

    /** Project package (fiche E): every session of the site as GeoJSONSeq + frames + raw lumisite.session, ZIP "store". */
    /** Terrain 02/12 : l'export figeait l'écran sans rien afficher → pourcentage (taille copiée / taille attendue ×2 : copie puis ZIP). */
    private fun <T> withProgress(expectedBytes: Long, watch: () -> Long, onProgress: ((Int) -> Unit)?, body: () -> T): T {
        if (onProgress == null) return body()
        onProgress(0)
        val stop = java.util.concurrent.atomic.AtomicBoolean(false)
        Thread { while (!stop.get()) { onProgress((watch() * 100 / expectedBytes.coerceAtLeast(1)).toInt().coerceIn(0, 99)); Thread.sleep(400) } }
            .apply { isDaemon = true; start() }
        try { return body() } finally { stop.set(true) }
    }
    private fun dirBytes(f: File): Long = if (!f.exists()) 0L else f.walkTopDown().filter(File::isFile).sumOf { it.length() }

    /**
     * ZIP produits par [exportProject] / [exportSynchro] (et leurs dossiers de travail abandonnés) plus vieux que [minAgeMs] :
     * un export en cours d'écriture ou de partage n'est jamais concerné, ni les exports de session reprenables (dossiers ses-…).
     */
    private fun staleExports(minAgeMs: Long): List<File> {
        val before = System.currentTimeMillis() - minAgeMs
        return exportsDir.listFiles().orEmpty().filter { f ->
            f.lastModified() < before && (
                (f.isFile && app.lumisite.core.export.ExportNames.isPackageZip(f.name)) ||
                    (f.isDirectory && (f.name.startsWith("project_") || f.name.startsWith("synchro_"))))
        }
    }

    /** Octets occupés par les anciens exports privés (voir [pruneExports]). */
    fun staleExportBytes(minAgeMs: Long = EXPORT_KEEP_MS): Long = staleExports(minAgeMs).sumOf { if (it.isFile) it.length() else dirBytes(it) }

    /**
     * 04/12 : chaque export laissait son ZIP dans le dossier privé de l'application EN PLUS de la copie de Téléchargements ; six
     * « Tout exporter » de 3,8 Go ont rempli le Pixel 7 (0 octet libre) et chaque écriture bloquait alors l'AR ~0,6 s. Les anciens
     * ZIP privés — déjà copiés dans Téléchargements et reconstructibles depuis les données brutes, qui ne sont jamais touchées —
     * sont supprimés avant chaque nouvel export, ou à la demande depuis l'Accueil. Retourne les octets libérés.
     */
    fun pruneExports(minAgeMs: Long = EXPORT_KEEP_MS): Long {
        var freed = 0L
        staleExports(minAgeMs).forEach { f ->
            val size = if (f.isFile) f.length() else dirBytes(f)
            if (if (f.isFile) f.delete() else f.deleteRecursively()) freed += size
        }
        if (freed > 0) DiagLog.i("EXPORT", "Anciens exports privés supprimés : ${freed shr 20} Mo libérés (copies de Téléchargements et données brutes conservées)")
        return freed
    }

    fun exportProject(site: Site, onProgress: ((Int) -> Unit)? = null): File {
        runCatching { pruneExports() }
        val stamp = app.lumisite.core.export.ExportNames.stamp(System.currentTimeMillis())
        val work = File(exportsDir, "project_${site.id}_$stamp").apply { mkdirs() }
        val catalog = runCatching { ctx.assets.open("equipment_catalog.json").bufferedReader().use { it.readText() } }.getOrNull()
        val zip = File(exportsDir, app.lumisite.core.export.ExportNames.zip(site.name, System.currentTimeMillis(), "projet"))
        val expected = (sessions(site.id).sumOf { dirBytes(sessionDir(it.id)) } + synchroArchives(site.id).sumOf { dirBytes(it) }) * 2
        return withProgress(expected, { dirBytes(work) + zip.length() }, onProgress) {
            val root = ExportPackage.build(
                site, sessions(site.id).map { ExportPackage.SessionInput(sessionDir(it.id)) }, catalog,
                File(sitesDir, "${site.id}/osm_source.json"), work, System.currentTimeMillis(), "LumiSite Android ${BuildConfig.VERSION_NAME}",
                synchroArchives = synchroArchives(site.id),
            )
            val problems = ExportPackage.verify(root)
            check(problems.isEmpty()) { "Vérification du paquet : $problems" }
            ExportPackage.zipStored(root, zip)
            work.deleteRecursively()
            zip
        }
    }

    /** Android 10+ (API 29): copies the zip into the public Downloads collection via MediaStore. */
    fun publishToDownloads(zip: File): Uri {
        check(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) { "MediaStore Downloads requires Android 10+" }
        val resolver = ctx.contentResolver
        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, zip.name)
            put(MediaStore.MediaColumns.MIME_TYPE, "application/zip")
            put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_DOWNLOADS)
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: error("MediaStore a refusé la création de ${zip.name}")
        try {
            resolver.openOutputStream(uri)!!.use { out -> zip.inputStream().use { it.copyTo(out) } }
            resolver.update(uri, ContentValues().apply { put(MediaStore.MediaColumns.IS_PENDING, 0) }, null, null)
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
        return uri
    }

    /** Below Android 10: copies the zip to a document chosen by the user (ACTION_CREATE_DOCUMENT). */
    fun copyTo(zip: File, target: Uri) {
        ctx.contentResolver.openOutputStream(target)!!.use { out -> zip.inputStream().use { it.copyTo(out) } }
    }

    /** Current survey records of every session of a site, positioned with the shared position function. */
    fun siteSurveys(site: Site): List<SurveyPositions.Resolved> = sessions(site.id).flatMap { h ->
        runCatching { SurveyPositions.resolveAll(SessionReader.read(sessionDir(h.id), includeImu = false).events) }.getOrDefault(emptyList())
    }

    /**
     * Writes the raw dated OSM responses to a pending file right after the fetch (worker thread), so the bodies never
     * live in UI state. Each body is capped at [OsmClient.RAW_MAX] and flagged when truncated.
     */
    fun stageOsmSource(retrievedUtcMs: Long, endpoint: String, raw: List<Pair<BBox, String>>): File {
        val doc = buildJsonObject {
            put("retrievedUtcMs", retrievedUtcMs); put("endpoint", endpoint)
            put("license", "ODbL 1.0"); put("attribution", "© OpenStreetMap contributors")
            put("responses", buildJsonArray {
                raw.forEach { (b, body) -> add(buildJsonObject {
                    put("bbox", Bboxes.apiParam(b))
                    if (body.length > OsmClient.RAW_MAX) {
                        put("truncated", true); put("length", body.length); put("body", JsonPrimitive(body.take(OsmClient.RAW_MAX)))
                    } else put("body", runCatching { LumiJson.parseToJsonElement(body) }.getOrElse { JsonPrimitive(body) })
                }) }
            })
        }
        val dir = File(root, "pending").apply { mkdirs() }
        return File(dir, "osm_source_${System.nanoTime()}.json").apply { writeText(doc.toString()) }
    }

    /** Moves a staged osm_source file to sites/<id>/osm_source.json (call off the main thread). */
    fun saveOsmSource(siteId: String, staged: File) {
        val dir = File(sitesDir, siteId).apply { mkdirs() }
        val dst = File(dir, "osm_source.json")
        if (!staged.renameTo(dst)) { staged.copyTo(dst, overwrite = true); staged.delete() }
    }

    private val recentFile = File(root, "recent_zones.json")

    fun recentZones(): List<RecentZone> = runCatching {
        LumiJson.decodeFromString(ListSerializer(RecentZone.serializer()), recentFile.readText())
    }.getOrDefault(emptyList())

    fun addRecentZone(z: RecentZone) {
        val l = (listOf(z) + recentZones().filter { it.bbox != z.bbox }).take(10)
        recentFile.writeText(LumiJson.encodeToString(ListSerializer(RecentZone.serializer()), l))
    }

    private val recentAddressesFile = File(root, "recent_addresses.json")

    fun recentAddresses(): List<SavedAddress> = runCatching {
        LumiJson.decodeFromString(ListSerializer(SavedAddress.serializer()), recentAddressesFile.readText())
    }.getOrDefault(emptyList())

    /** Adresse validée dans « Nouveau relevé » : ajout ou rafraîchissement, 200 max, lat/lon conservées si connues. */
    fun addRecentAddress(text: String, lat: Double?, lon: Double?): List<SavedAddress> {
        val l = AddressHistory.record(recentAddresses(), text, lat, lon, System.currentTimeMillis())
        recentAddressesFile.writeText(LumiJson.encodeToString(ListSerializer(SavedAddress.serializer()), l))
        return l
    }

    /** Archives de synchro encore sur l'appareil, éventuellement filtrées par site. */
    fun synchroArchives(siteId: String? = null): List<File> {
        val root = File(ctx.filesDir, "synchro")
        return root.listFiles().orEmpty().filter { it.isDirectory && SynchroArchive.readHeader(it) != null }
            .filter { d -> siteId == null || SynchroArchive.readHeader(d)?.siteId == siteId }
            .sortedByDescending { SynchroArchive.readHeader(it)?.startedUtcMs ?: 0L }
    }

    /**
     * Export esclave (ou maître) au format du paquet site : ZIP `LumiSite_<siteId>_*.zip`
     * contenant `synchro/<appareil>/<visite>/` (en-tête, journal, capteurs, wav, médias).
     */
    fun exportSynchro(site: Site?, archives: List<File> = synchroArchives(site?.id), onProgress: ((Int) -> Unit)? = null): File {
        runCatching { pruneExports() }
        val stamp = app.lumisite.core.export.ExportNames.stamp(System.currentTimeMillis())
        val pkgSite = site ?: Site(
            id = "sans-site", name = "Captation synchro", origin = LatLon(0.0, 0.0),
            originSource = "SYNCHRO", createdUtcMs = System.currentTimeMillis(), crs = emptyList(),
        )
        val work = File(exportsDir, "synchro_${pkgSite.id}_$stamp").apply { mkdirs() }
        val catalog = runCatching { ctx.assets.open("equipment_catalog.json").bufferedReader().use { it.readText() } }.getOrNull()
        val sessions = if (site != null) sessions(site.id).map { ExportPackage.SessionInput(sessionDir(it.id)) } else emptyList()
        val zip = File(exportsDir, app.lumisite.core.export.ExportNames.zip(pkgSite.name, System.currentTimeMillis(), "captation"))
        val used = archives.ifEmpty { synchroArchives(site?.id) }
        val expected = (used.sumOf { dirBytes(it) } + sessions.sumOf { dirBytes(it.dir) }) * 2
        return withProgress(expected, { dirBytes(work) + zip.length() }, onProgress) {
            val root = ExportPackage.build(
                pkgSite, sessions, catalog,
                site?.let { File(sitesDir, "${it.id}/osm_source.json") },
                work, System.currentTimeMillis(), "LumiSite Android ${BuildConfig.VERSION_NAME}",
                synchroArchives = used,
            )
            val problems = ExportPackage.verify(root)
            check(problems.isEmpty()) { "Vérification du paquet : $problems" }
            ExportPackage.zipStored(root, zip)
            work.deleteRecursively()
            zip
        }
    }

    /** Copie le(s) dossier(s) files/synchro/<horodatage> dans la session, pour les inclure à l'export ZIP. */
    private fun stageSynchroInto(siteId: String, sessionId: String) {
        val sessionDir = sessionDir(sessionId)
        synchroArchives(siteId).filter { SynchroArchive.readHeader(it)?.visitId == sessionId }.forEach { src ->
            val dest = File(sessionDir, "synchro/${src.name}")
            runCatching { src.copyRecursively(dest, overwrite = true) }
                .onFailure { DiagLog.e("EXPORT", "Copie synchro de ${src.name} impossible", it) }
        }
    }
}


@kotlinx.serialization.Serializable
data class RecentZone(val name: String, val bbox: BBox, val zoom: Double = 17.0)
