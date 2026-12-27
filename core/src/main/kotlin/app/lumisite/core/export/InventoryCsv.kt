package app.lumisite.core.export

import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.survey.Details
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Instant
import java.util.Locale

/** Inventaire CSV côté bureau (tranche 8) : une ligne par objet. Spécification : docs/SPEC_INVENTAIRE_CSV.md. */
object InventoryCsv {
    data class Photo(val path: String, val role: String?)
    data class Row(
        val id: String, val kind: String, val note: String?, val details: Map<String, String?>,
        val x: Double?, val y: Double?, val z: Double?, val positionSource: String, val capturedUtcMs: Long?, val precisionGpsM: Double?, val photos: List<Photo>,
    )

    private val NUMERIC = setOf("puissance_W", "temp_couleur_K", "quantite")

    /** Ordre fixe ; les champs de détails suivent `Details.FIELDS` (contrat commun). */
    val COLUMNS: List<String> = listOf("id", "kind", "note") + Details.FIELDS +
        listOf("x_m", "y_m", "z_m", "position_source", "captured_utc", "photo_etiquette", "photo_vue", "photos", "precision_gps_m")

    private const val EOL = "\r\n"

    private fun number(v: Double, dec: Char): String =
        if (v == Math.floor(v) && Math.abs(v) < 1e15) v.toLong().toString() else v.toString().replace('.', dec)

    private fun metres(v: Double?, dec: Char) = v?.takeIf { it.isFinite() }?.let { String.format(Locale.ROOT, "%.3f", it).replace('.', dec) } ?: ""

    /** Texte : apostrophe devant `= + - @ tab` pour qu'un tableur ne l'exécute pas ; guillemets si nécessaire. */
    private fun text(s: String?): String {
        if (s.isNullOrEmpty()) return ""
        val safe = if (s[0] in "=+-@\t") "'$s" else s
        return quote(safe)
    }

    private fun quote(s: String) = if (s.any { it == ';' || it == '"' || it == '\n' || it == '\r' }) "\"" + s.replace("\"", "\"\"") + "\"" else s

    private fun cell(column: String, r: Row, dec: Char): String = when (column) {
        "id" -> text(r.id)
        "kind" -> text(r.kind)
        "note" -> text(r.note)
        "x_m" -> metres(r.x, dec)
        "y_m" -> metres(r.y, dec)
        "z_m" -> metres(r.z, dec)
        "position_source" -> text(r.positionSource)
        "captured_utc" -> r.capturedUtcMs?.let { Instant.ofEpochSecond(Math.floorDiv(it, 1000L)).toString() } ?: ""
        "photo_etiquette" -> text(r.photos.firstOrNull { it.role == "etiquette" }?.path)
        "photo_vue" -> text(r.photos.firstOrNull { it.role == "vue" }?.path)
        "precision_gps_m" -> r.precisionGpsM?.takeIf { it.isFinite() && it >= 0.0 }?.let { number(Math.round(it * 10) / 10.0, dec) } ?: ""
        "photos" -> text(r.photos.joinToString(" | ") { it.path }.ifEmpty { null })
        else -> {
            val v = r.details[column]?.takeIf { it.isNotBlank() }
            if (v == null) "" else if (column in NUMERIC) v.trim().replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() }?.let { number(it, dec) } ?: text(v) else text(v)
        }
    }

    /** [decimal] : virgule par défaut (Excel français), point pour les outils CAO / SIG. */
    fun format(rows: List<Row>, decimal: Char = ','): String {
        val sb = StringBuilder(COLUMNS.joinToString(";")).append(EOL)
        rows.forEach { r -> sb.append(COLUMNS.joinToString(";") { cell(it, r, decimal) }).append(EOL) }
        return sb.toString()
    }

    /** UTF-8 avec BOM, pour qu'Excel lise les accents. */
    fun bytes(rows: List<Row>, decimal: Char = ','): ByteArray = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()) + format(rows, decimal).toByteArray(Charsets.UTF_8)

    /** Un objet courant par ligne (dernière version, supprimés exclus), dans l'ordre de création ; photos = pièces jointes image seulement. */
    fun rows(events: List<SessionEvent>, photoDir: String = "photos"): List<Row> = SurveyPositions.resolveAll(events).map { res ->
        val s = res.event
        val d = s.payload?.get("details") as? JsonObject
        val details = d?.mapValues { (_, v) -> (v as? JsonPrimitive)?.contentOrNull } ?: emptyMap()
        Row(s.id, s.kind, s.note, details, res.site?.e, res.site?.n, res.site?.u, s.positionSource, s.t.utcEpochMs, s.lastGps?.horizontalAccuracyM?.toDouble(),
            s.attachments.filter { it.mediaType.startsWith("image/") }.map { Photo(photoDir + "/" + it.file.substringAfterLast('/'), it.role) })
    }
}
