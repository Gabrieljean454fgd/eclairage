package app.lumisite.core.export

import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.compute.TrajectoryCorrector
import app.lumisite.core.geo.Enu
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.journal.LumiJson
import app.lumisite.core.journal.Ndjson
import app.lumisite.core.journal.ReadResult
import app.lumisite.core.journal.SessionReader
import app.lumisite.core.journal.Streams
import app.lumisite.core.model.CalibrationEvent
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.ControlPointRemoved
import app.lumisite.core.model.RelocalizationEvent
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.model.SessionStopped
import app.lumisite.core.model.ShapeEvent
import app.lumisite.core.survey.Zones
import app.lumisite.core.model.ZoneEvent
import app.lumisite.core.model.Site
import app.lumisite.core.model.SurveyEvent
import app.lumisite.core.model.SyncEvent
import app.lumisite.core.survey.Shapes
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.FileOutputStream
import java.time.Instant
import java.util.zip.CRC32
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.math.round

/** GeoJSON exchange format with the office tool (fiche E, docs/GEOJSON_EXPORT.md). No DXF is written by the app. */
object GeoJsonFeatures {
    const val FRAME_ID = "site"
    const val DEFAULT_STATUS = "existant"

    private fun r(v: Double, d: Int) = round(v * Math.pow(10.0, d.toDouble())) / Math.pow(10.0, d.toDouble())

    /** One equipment Feature (RFC 7946: lon/lat, no crs member; geometry null if the absolute position is unknown). */
    fun feature(
        s: SurveyEvent, site: Enu?, ltp: LocalTangentPlane, featureId: String, rev: Int,
        deviceId: String, sessionId: String, operator: String? = null, clock: ClockRef.Ref? = null, sigmaXyM: Double? = null,
    ): JsonObject {
        val op = when { s.deleted == true -> "delete"; s.supersedes != null -> "update"; else -> "create" }
        val payload = s.payload
        val catalogVersion = payload?.get("catalog_version")?.jsonPrimitive?.contentOrNull
        return buildJsonObject {
            put("type", "Feature")
            put("id", featureId)
            put("geometry", if (site == null || op == "delete") JsonNull else ltp.toLatLon(site.copy(u = 0.0)).let { ll ->
                buildJsonObject { put("type", "Point"); put("coordinates", buildJsonArray { add(JsonPrimitive(r(ll.lon, 8))); add(JsonPrimitive(r(ll.lat, 8))) }) }
            })
            put("properties", buildJsonObject {
                put("rev", rev); put("op", op); put("kind", "equipment")
                // v176f F2: flat properties read directly by JOSM / QGIS labels.
                put("name", payload?.get("label")?.jsonPrimitive?.contentOrNull ?: s.kind)
                put("lumisite:kind", "equipment"); put("lumisite:code", payload?.get("code")?.jsonPrimitive?.contentOrNull ?: s.kind)
                put("block_name", s.dxf?.blockName ?: s.kind)
                payload?.get("code")?.let { put("code", it) }
                payload?.get("famille")?.let { put("famille", it) }
                payload?.get("label")?.let { put("label", it) }
                payload?.get("a_classer_au_bureau")?.let { put("a_classer_au_bureau", it) }
                put("catalog_version", catalogVersion)
                put("layer", s.dxf?.layer ?: "RES - Elec")
                put("status", (payload?.get("status") ?: (payload?.get("details") as? JsonObject)?.get("status"))?.jsonPrimitive?.contentOrNull ?: DEFAULT_STATUS)
                put("local", if (site == null) JsonNull else buildJsonObject {
                    put("frame_id", FRAME_ID); put("x", r(site.e, 3)); put("y", r(site.n, 3)); put("z", r(site.u, 3))
                })
                put("accuracy", buildJsonObject { put("sigma_xy_m", sigmaXyM?.let { JsonPrimitive(r(it, 3)) } ?: JsonNull); put("sigma_z_m", JsonNull); put("method", s.positionSource) })
                put("sigma_xy_m", sigmaXyM?.let { JsonPrimitive(r(it, 3)) } ?: JsonNull)
                put("quality", sigmaXyM?.let { JsonPrimitive(quality(it)) } ?: JsonNull)
                put("time", buildJsonObject {
                    put("captured_utc", Instant.ofEpochMilli(s.t.utcEpochMs).toString())
                    put("device_monotonic_ns", s.t.monotonicNs)
                    // From the synchro top (ClockRef); null without top, never an invented 0.
                    put("clock_offset_ms", clock?.let { JsonPrimitive(r(it.offsetMs, 3)) } ?: JsonNull)
                    put("clock_sigma_ms", clock?.sigmaMs?.let { JsonPrimitive(r(it, 3)) } ?: JsonNull)
                    put("sync_ref", clock?.let { JsonPrimitive(it.syncRef) } ?: JsonNull)
                })
                put("device_id", deviceId); put("session_id", sessionId); put("operator", operator)
                put("event_id", s.id)
                s.note?.let { put("note", it) }
                payload?.get("details")?.let { put("details", it) }
                s.supersedes?.let { put("supersedes", it) }
                val photos = s.attachments.filter { it.mediaType.startsWith("image/") }
                if (photos.isNotEmpty()) put("photos", buildJsonArray { photos.forEach { a -> add(buildJsonObject {
                    val name = a.file.substringAfterLast('/')
                    put("photo_id", name.substringBeforeLast('.')); put("path", "photos/$deviceId/$sessionId/$name")
                    put("sha256", a.sha256); put("role", a.role)
                }) } })
                val voice = s.attachments.filter { it.mediaType.startsWith("audio/") }
                if (voice.isNotEmpty()) put("voice_notes", buildJsonArray { voice.forEach { a -> add(buildJsonObject {
                    val name = a.file.substringAfterLast('/')
                    put("path", "audio/$deviceId/$sessionId/$name"); put("sha256", a.sha256)
                    put("start_utc", a.startUtcMs?.let { Instant.ofEpochMilli(it).toString() }); put("device_monotonic_ns", a.monotonicNs)
                }) } })
            })
        }
    }

    private fun withProperty(f: JsonObject, k: String, v: String) =
        JsonObject(f + ("properties" to JsonObject((f["properties"] as JsonObject) + (k to JsonPrimitive(v)))))

    /** RFC 7946 §3.1.6: closed linear ring, exterior counter-clockwise, holes clockwise. */
    private fun closedRing(pts: List<Enu>, ccw: Boolean): List<Enu> {
        val open = if (pts.size > 1 && pts.first() == pts.last()) pts.dropLast(1) else pts
        val o = if ((Zones.signedArea(open) > 0) == ccw) open else open.reversed()
        return o + o.first()
    }

    /** All lines of a session in journal order: an edit keeps the same id with rev+1. */
    fun lines(events: List<SessionEvent>, ltp: LocalTangentPlane, deviceId: String, sessionId: String): List<JsonObject> {
        val timeline = TrajectoryCorrector.timeline(events)
        val zones = Zones.current(events)
        val root = HashMap<String, String>(); val rev = HashMap<String, Int>()
        val tops = ClockRef.tops(events)
        val residuals = ControlResiduals.of(events, timeline)
        return events.mapNotNull { e ->
            // v176f F2: repères (calibration / relocalization points) as control_point Features; removal = delete.
            if (e is ControlPointEvent) { val n = (rev[e.id] ?: 0) + 1; rev[e.id] = n; return@mapNotNull controlPoint(e, ltp, n, "create", deviceId, sessionId, residuals[e.id]) }
            if (e is ControlPointRemoved) {
                val c = events.firstOrNull { it is ControlPointEvent && it.id == e.pointId } as? ControlPointEvent ?: return@mapNotNull null
                val n = (rev[c.id] ?: 0) + 1; rev[c.id] = n
                return@mapNotNull controlPoint(c, ltp, n, "delete", deviceId, sessionId, null)
            }
            val (eid, sup) = when (e) { is SurveyEvent -> e.id to e.supersedes; is ShapeEvent -> e.id to e.supersedes; is ZoneEvent -> e.id to e.supersedes; else -> return@mapNotNull null }
            val id = sup?.let { root[it] ?: it } ?: eid
            root[eid] = id
            val n = (rev[id] ?: 0) + 1; rev[id] = n
            when (e) {
                is SurveyEvent -> SurveyPositions.resolve(e, timeline).site.let { site ->
                    val sigma = site?.let { TrajectoryCorrector.activeAt(timeline, e.poseT ?: e.t)?.eventId?.let { sid -> residuals.segmentMax[sid] } }
                    val f = feature(e, site, ltp, id, n, deviceId, sessionId, clock = ClockRef.of(e.t, tops), sigmaXyM = sigma)
                    site?.let { Zones.zoneOf(it, zones) }?.let { z -> withProperty(f, "zone_id", z.id) } ?: f
                }
                is ShapeEvent -> shape(e, ltp, id, n, deviceId, sessionId, e.parentZoneId?.let { root[it] ?: it })
                is ZoneEvent -> shape(e.asShape(), ltp, id, n, deviceId, sessionId, e.parentZoneId?.let { root[it] ?: it })
                else -> null
            }
        }
    }

    /** « bon » / « moyen » / « insuffisant » from a calibration residual (same thresholds as Session > Calibrer: > 1 m = imprécis). */
    fun quality(residualM: Double): String = when { residualM <= 0.3 -> "bon"; residualM <= 1.0 -> "moyen"; else -> "insuffisant" }

    /** A repère (calibration / relocalization point): Point on its plan position, flat name + lumisite:* properties. */
    fun controlPoint(c: ControlPointEvent, ltp: LocalTangentPlane, rev: Int, op: String, deviceId: String, sessionId: String, residualM: Double?): JsonObject {
        val ref = c.observation.reference
        return buildJsonObject {
            put("type", "Feature"); put("id", c.id)
            put("geometry", if (op == "delete") JsonNull else ltp.toLatLon(ref.site.copy(u = 0.0)).let { ll ->
                buildJsonObject { put("type", "Point"); put("coordinates", buildJsonArray { add(JsonPrimitive(r(ll.lon, 8))); add(JsonPrimitive(r(ll.lat, 8))) }) }
            })
            put("properties", buildJsonObject {
                put("rev", rev); put("op", op); put("kind", "control_point")
                put("name", ref.label)
                put("lumisite:kind", "control_point")
                put("lumisite:control_kind", c.kind)
                put("lumisite:independent_control", c.independentControl)
                put("lumisite:reference_source", ref.source)
                c.forcedCause?.let { put("lumisite:forced_cause", it) }
                put("sigma_xy_m", residualM?.let { JsonPrimitive(r(it, 3)) } ?: JsonNull)
                put("quality", residualM?.let { JsonPrimitive(quality(it)) } ?: JsonNull)
                put("local", buildJsonObject { put("frame_id", FRAME_ID); put("x", r(ref.site.e, 3)); put("y", r(ref.site.n, 3)) })
                put("time", buildJsonObject { put("captured_utc", Instant.ofEpochMilli(c.t.utcEpochMs).toString()); put("device_monotonic_ns", c.t.monotonicNs); put("time_base_id", c.t.timeBaseId) })
                put("device_id", deviceId); put("session_id", sessionId); put("event_id", c.id)
            })
        }
    }

    /** Shape / annotation / zone Feature: WGS84 geometry plus the same geometry in site metres (properties.local). */
    fun shape(s: ShapeEvent, ltp: LocalTangentPlane, featureId: String, rev: Int, deviceId: String, sessionId: String, parentZoneFeatureId: String? = s.parentZoneId): JsonObject {
        val op = when { s.deleted == true -> "delete"; s.supersedes != null -> "update"; else -> "create" }
        fun ll(p: Enu) = ltp.toLatLon(p.copy(u = 0.0)).let { buildJsonArray { add(JsonPrimitive(r(it.lon, 8))); add(JsonPrimitive(r(it.lat, 8))) } }
        val ring = Shapes.outline(s)
        val geom = when {
            op == "delete" || ring.isEmpty() -> JsonNull
            s.geometryType == "point" || ring.size == 1 -> buildJsonObject { put("type", "Point"); put("coordinates", ll(ring[0])) }
            s.geometryType in setOf("rectangle", "circle", "polygon") -> buildJsonObject { put("type", "Polygon"); put("coordinates", buildJsonArray { add(JsonArray(closedRing(ring, true).map(::ll))); s.holes.orEmpty().filter { it.size >= 3 }.forEach { h -> add(JsonArray(closedRing(h, false).map(::ll))) } }) }
            else -> buildJsonObject { put("type", "LineString"); put("coordinates", JsonArray(ring.map(::ll))) }
        }
        return buildJsonObject {
            put("type", "Feature"); put("id", featureId); put("geometry", geom)
            put("properties", buildJsonObject {
                put("rev", rev); put("op", op); put("kind", s.kind); put("shape", s.geometryType)
                s.label?.let { put("name", it) }; put("lumisite:kind", s.kind)
                put("local", buildJsonObject {
                    put("frame_id", FRAME_ID)
                    put("points", JsonArray(s.points.map { p -> buildJsonArray { add(JsonPrimitive(r(p.e, 3))); add(JsonPrimitive(r(p.n, 3))); add(JsonPrimitive(r(p.u, 3))) } }))
                    s.radiusM?.let { put("radius_m", r(it, 3)) }
                })
                s.label?.let { put("label", it) }; s.comment?.let { put("note", it) }; s.annotationType?.let { put("annotation_type", it) }
                if (s.kind == "zone") { put("zone_id", featureId); s.zoneKind?.let { put("zone_kind", it) }; parentZoneFeatureId?.let { put("parent_zone_id", it) }; s.source?.let { put("source", it) } }
                put("style", buildJsonObject { put("stroke", s.style.stroke); put("fill", s.style.fill); put("width_dp", s.style.widthDp); put("opacity", s.style.opacity) })
                s.attachedTo?.let { put("attached_to", it) }
                put("time", buildJsonObject { put("captured_utc", Instant.ofEpochMilli(s.t.utcEpochMs).toString()); put("device_monotonic_ns", s.t.monotonicNs) })
                put("device_id", deviceId); put("session_id", sessionId); put("event_id", s.id)
                s.supersedes?.let { put("supersedes", it) }
            })
        }
    }
}

/**
 * Live GeoJSONSeq (RFC 8142) writer: one Feature per line, appended and fsynced after each object during the session.
 * On resume, the last truncated line is sealed and ids/revisions are rebuilt from the complete lines.
 */
class GeoJsonSeqWriter(val file: File, private val ltp: LocalTangentPlane, private val deviceId: String, private val sessionId: String) : AutoCloseable {
    private val root = HashMap<String, String>()
    private val rev = HashMap<String, Int>()
    private val out: FileOutputStream

    init {
        file.parentFile?.mkdirs()
        if (file.exists()) {
            Ndjson.sealPartialLine(file)
            GeoJsonSeq.read(file).items.forEach { f ->
                val id = f["id"]!!.jsonPrimitive.content; val p = f["properties"]!!.jsonObject
                p["event_id"]?.jsonPrimitive?.contentOrNull?.let { root[it] = id }
                rev[id] = maxOf(rev[id] ?: 0, p["rev"]?.jsonPrimitive?.intOrNull ?: 0)
            }
        }
        out = FileOutputStream(file, true)
    }

    @Synchronized fun appendShape(s: ShapeEvent) {
        val id = s.supersedes?.let { root[it] ?: it } ?: s.id
        root[s.id] = id
        val n = (rev[id] ?: 0) + 1; rev[id] = n
        out.write((GeoJsonFeatures.shape(s, ltp, id, n, deviceId, sessionId, s.parentZoneId?.let { root[it] ?: it }).toString() + "\n").toByteArray(Charsets.UTF_8))
        out.flush(); out.fd.sync()
    }

    @Synchronized fun append(s: SurveyEvent, site: Enu?, clock: ClockRef.Ref? = null) {
        val id = s.supersedes?.let { root[it] ?: it } ?: s.id
        root[s.id] = id
        val n = (rev[id] ?: 0) + 1; rev[id] = n
        out.write((GeoJsonFeatures.feature(s, site, ltp, id, n, deviceId, sessionId, clock = clock).toString() + "\n").toByteArray(Charsets.UTF_8))
        out.flush(); out.fd.sync()
    }

    override fun close() { runCatching { out.fd.sync() }; out.close() }

    companion object { const val FILE = "features.geojsonl" }
}

object GeoJsonSeq {
    /** Reads complete lines; a truncated/invalid line (typically the last one after a crash) is skipped and reported. */
    fun read(file: File): ReadResult<JsonObject> = Ndjson.read(file, JsonObject.serializer())

    /** Current state: highest rev per id wins; deleted ids are dropped. */
    fun latest(lines: List<JsonObject>): Map<String, JsonObject> =
        lines.groupBy { it["id"]!!.jsonPrimitive.content }
            .mapValues { (_, l) -> l.maxBy { it["properties"]!!.jsonObject["rev"]!!.jsonPrimitive.intOrNull ?: 0 } }
            .filterValues { it["properties"]!!.jsonObject["op"]?.jsonPrimitive?.contentOrNull != "delete" }
}

/** <session_id>.frames.json: site origin and AR → site transformations, sync events. */
object Frames {
    fun of(site: Site, events: List<SessionEvent>): JsonObject = buildJsonObject {
        put("frame_id", GeoJsonFeatures.FRAME_ID)
        put("origin", buildJsonObject { put("lat", site.origin.lat); put("lon", site.origin.lon); put("crs", "EPSG:4326"); put("source", site.originSource) })
        put("axes", "X est, Y nord, Z haut, mètres, origine du site")
        put("calibrations", JsonArray(events.filterIsInstance<CalibrationEvent>().map { LumiJson.encodeToJsonElement(SessionEvent.serializer(), it) }))
        put("relocalizations", JsonArray(events.filterIsInstance<RelocalizationEvent>().map { LumiJson.encodeToJsonElement(SessionEvent.serializer(), it) }))
        put("sync", JsonArray(events.filterIsInstance<SyncEvent>().map { LumiJson.encodeToJsonElement(SessionEvent.serializer(), it) }))
    }
}

@Serializable
data class PackageFile(val path: String, val bytes: Long, val sha256: String)

@Serializable
data class PackageSession(
    @SerialName("session_id") val sessionId: String,
    @SerialName("device_id") val deviceId: String,
    @SerialName("features_file") val featuresFile: String,
    @SerialName("frames_file") val framesFile: String,
    @SerialName("feature_count") val featureCount: Int,
    val closed: Boolean,
    @SerialName("truncated_lines") val truncatedLines: List<Int> = emptyList(),
)

@Serializable
data class ExportPackageManifest(
    val schema: String = SCHEMA,
    @SerialName("schema_version") val schemaVersion: String = SCHEMA_VERSION,
    @SerialName("project_id") val projectId: String,
    @SerialName("project_name") val projectName: String,
    @SerialName("catalog_version") val catalogVersion: String?,
    @SerialName("exported_utc") val exportedUtc: String,
    val generator: String,
    val devices: List<String>,
    val sessions: List<PackageSession>,
    val files: List<PackageFile>,
) {
    companion object {
        const val SCHEMA = "lumisite-geojson-export"
        const val SCHEMA_VERSION = "1.0.0"
        const val FILE = "manifest.json"
    }
}

object ExportPackage {
    /** Inputs of one session: its journal directory and its live features file (absent for format 0.1 sessions). */
    data class SessionInput(val dir: File)

    /**
     * Builds LumiSite_<project_id>/ in [parent]: manifest, catalog, sessions/<device>/<session>.geojsonl + .frames.json,
     * photos/, raw/<device>/<session>/ (lumisite.session export, IMU in raw/imu.csv.gz), refs/osm_source.json, synchro/<run>/.
     */
    fun build(
        site: Site, sessions: List<SessionInput>, catalogJson: String?, osmSource: File?, parent: File, nowUtcMs: Long, generator: String,
        synchroRuns: List<File> = emptyList(),
    ): File {
        val root = File(parent, "LumiSite_${site.id}").apply { deleteRecursively(); mkdirs() }
        val ltp = LocalTangentPlane(site.origin)
        catalogJson?.let { File(root, "catalog/" + app.lumisite.core.catalog.EquipmentCatalog.ASSET).apply { parentFile.mkdirs() }.writeText(it) }
        osmSource?.takeIf { it.exists() }?.copyTo(File(root, "refs/osm_source.json"))
        val out = ArrayList<PackageSession>(); val devices = LinkedHashSet<String>(); var catalogVersion: String? = null
        for (si in sessions) {
            val data = SessionReader.read(si.dir, includeImu = false)
            val dev = data.header.device.id; val sid = data.header.id
            devices += dev
            val feat = File(root, "sessions/$dev/$sid.geojsonl").apply { parentFile.mkdirs() }
            // The journal is the source of truth: the live file may miss objects recorded before lot 6 (session resumed)
            // or after a write failure, so the exported Features are always regenerated from it.
            val live = File(si.dir, GeoJsonSeqWriter.FILE)
            val truncated = if (live.exists()) GeoJsonSeq.read(live).skippedLines else emptyList()
            feat.bufferedWriter().use { w -> GeoJsonFeatures.lines(data.events, ltp, dev, sid).forEach { w.write(it.toString()); w.write("\n") } }
            val lines = GeoJsonSeq.read(feat).items
            catalogVersion = catalogVersion ?: lines.firstNotNullOfOrNull { it["properties"]?.jsonObject?.get("catalog_version")?.jsonPrimitive?.contentOrNull }
            File(root, "sessions/$dev/$sid.frames.json").writeText(Frames.of(site, data.events).toString())
            data.events.filterIsInstance<SurveyEvent>().flatMap { it.attachments }.forEach { a ->
                val src = File(si.dir, a.file)
                if (src.exists()) src.copyTo(File(root, (if (a.mediaType.startsWith("audio/")) "audio" else "photos") + "/$dev/$sid/${src.name}"), overwrite = true)
            }
            val rawDir = File(parent, "raw_$sid").apply { deleteRecursively() }
            SessionExporter.exportToDir(site, si.dir, rawDir, nowUtcMs, generator)
            // v176f F2: one ZIP only — the session export is a folder raw/<device>/<session>/ (no zip inside the zip).
            File(root, "raw/$dev").mkdirs()
            rawDir.copyRecursively(File(root, "raw/$dev/$sid"), overwrite = true)
            rawDir.deleteRecursively()
            out += PackageSession(sid, dev, "sessions/$dev/$sid.geojsonl", "sessions/$dev/$sid.frames.json",
                GeoJsonSeq.latest(lines).size, data.events.any { it is SessionStopped }, truncated)
        }
        // v176h: synchro runs tied to this site (master and slaves), unchanged, under synchro/<run>/.
        app.lumisite.core.sync.SyncFolder.copyInto(synchroRuns, root)
        writeManifest(root, ExportPackageManifest(
            projectId = site.id, projectName = site.name, catalogVersion = catalogVersion,
            exportedUtc = Instant.ofEpochMilli(nowUtcMs).toString(), generator = generator,
            devices = devices.toList(), sessions = out, files = emptyList(),
        ))
        return root
    }

    /** Hashes every file (except the manifest) and writes the manifest atomically (temporary file, then rename). */
    fun writeManifest(root: File, m: ExportPackageManifest) {
        val files = root.walkTopDown().filter { it.isFile && it.name != ExportPackageManifest.FILE && !it.name.endsWith(".tmp") }
            .sortedBy { it.relativeTo(root).invariantSeparatorsPath }
            .map { PackageFile(it.relativeTo(root).invariantSeparatorsPath, it.length(), sha256(it)) }.toList()
        val tmp = File(root, ExportPackageManifest.FILE + ".tmp")
        tmp.writeText(PrettyJson.encodeToString(ExportPackageManifest.serializer(), m.copy(files = files)))
        if (!tmp.renameTo(File(root, ExportPackageManifest.FILE))) { File(root, ExportPackageManifest.FILE).delete(); check(tmp.renameTo(File(root, ExportPackageManifest.FILE))) }
    }

    fun readManifest(root: File): ExportPackageManifest =
        LumiJson.decodeFromString(ExportPackageManifest.serializer(), File(root, ExportPackageManifest.FILE).readText())

    /** Problems found: missing files, size or sha256 mismatch. */
    fun verify(root: File): List<String> = readManifest(root).files.mapNotNull { f ->
        val file = File(root, f.path)
        when {
            !file.exists() -> "absent : ${f.path}"
            file.length() != f.bytes || sha256(file) != f.sha256 -> "modifié : ${f.path}"
            else -> null
        }
    }

    private val PRECOMPRESSED = setOf("gz", "zip", "jpg", "jpeg", "png", "webp", "heic", "mp4", "m4a", "ogg", "opus", "aac")

    /**
     * One ZIP for the whole package: files already compressed (photos, .gz) are stored as they are, text files
     * (NDJSON, GeoJSON, JSON, CSV) are deflated (v176f F2: a 30 min site export stays under 20 MB).
     */
    fun zipStored(dir: File, zip: File) {
        ZipOutputStream(FileOutputStream(zip)).use { zos ->
            dir.walkTopDown().filter { it.isFile }.sortedBy { it.relativeTo(dir).invariantSeparatorsPath }.forEach { f ->
                if (f.extension.lowercase() !in PRECOMPRESSED) {
                    zos.putNextEntry(ZipEntry("${dir.name}/${f.relativeTo(dir).invariantSeparatorsPath}").apply { method = ZipEntry.DEFLATED })
                    f.inputStream().use { it.copyTo(zos, 64 * 1024) }; zos.closeEntry()
                    return@forEach
                }
                // Two streamed passes (CRC, then copy): photos and raw zips are never loaded whole in memory.
                val crc = CRC32()
                val buf = ByteArray(64 * 1024)
                f.inputStream().use { s -> while (true) { val n = s.read(buf); if (n < 0) break; crc.update(buf, 0, n) } }
                val e = ZipEntry("${dir.name}/${f.relativeTo(dir).invariantSeparatorsPath}").apply {
                    method = ZipEntry.STORED; size = f.length(); compressedSize = size; this.crc = crc.value
                }
                zos.putNextEntry(e); f.inputStream().use { it.copyTo(zos, buf.size) }; zos.closeEntry()
            }
        }
    }
}
