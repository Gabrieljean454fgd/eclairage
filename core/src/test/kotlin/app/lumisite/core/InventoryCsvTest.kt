package app.lumisite.core

import app.lumisite.core.export.InventoryCsv
import app.lumisite.core.model.Attachment
import app.lumisite.core.model.SurveyEvent
import app.lumisite.core.model.TrackingState
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.long
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class InventoryCsvTest {
    private val fx = Json.parseToJsonElement(listOf("fixtures/inventaire_csv.json", "../fixtures/inventaire_csv.json").map(::File).first { it.isFile }.readText()).jsonObject
    private fun prim(e: kotlinx.serialization.json.JsonElement?) = (e as? JsonPrimitive)?.takeIf { it !is JsonNull }
    private fun num(e: kotlinx.serialization.json.JsonElement?) = prim(e)?.double

    private fun row(o: JsonObject) = InventoryCsv.Row(
        o["id"]!!.jsonPrimitive.content, o["kind"]!!.jsonPrimitive.content, prim(o["note"])?.content,
        o["details"]!!.jsonObject.mapValues { (_, v) -> prim(v)?.content },
        num(o["x"]), num(o["y"]), num(o["z"]), o["positionSource"]!!.jsonPrimitive.content, prim(o["capturedUtcMs"])?.long, num(o["precisionGpsM"]),
        photos = o["photos"]!!.jsonArray.map { it.jsonObject }.map { InventoryCsv.Photo(it["path"]!!.jsonPrimitive.content, prim(it["role"])?.content) },
    )

    @Test fun headerMatchesFixture() {
        assertEquals(fx["header"]!!.jsonPrimitive.content, InventoryCsv.COLUMNS.joinToString(";"))
    }

    @Test fun fixtureCases() {
        val header = fx["header"]!!.jsonPrimitive.content
        for (c in fx["cases"]!!.jsonArray.map { it.jsonObject }) {
            val got = InventoryCsv.format(c["rows"]!!.jsonArray.map { row(it.jsonObject) })
            assertEquals(header + "\r\n" + c["csv"]!!.jsonPrimitive.content + "\r\n", got, c["name"]!!.jsonPrimitive.content)
        }
    }

    @Test fun decimalSeparatorIsAParameter() {
        val rows = fx["cases"]!!.jsonArray.first().jsonObject["rows"]!!.jsonArray.map { row(it.jsonObject) }
        val comma = InventoryCsv.format(rows)
        val dot = InventoryCsv.format(rows, '.')
        assertTrue(comma.contains(";18,5;") && comma.contains(";12,500;-3,250;2,800;"), comma)
        assertTrue(dot.contains(";18.5;") && dot.contains(";12.500;-3.250;2.800;"), dot)
        assertEquals(comma.replace(',', '.'), dot, "seul le séparateur décimal change")
        assertEquals(listOf(0xEF, 0xBB, 0xBF), InventoryCsv.bytes(rows, '.').take(3).map { it.toInt() and 0xFF })
    }

    @Test fun emptyInventoryKeepsTheHeader() {
        assertEquals(fx["header"]!!.jsonPrimitive.content + "\r\n", InventoryCsv.format(emptyList()))
    }

    @Test fun bytesStartWithUtf8Bom() {
        val b = InventoryCsv.bytes(emptyList())
        assertEquals(listOf(0xEF, 0xBB, 0xBF), b.take(3).map { it.toInt() and 0xFF })
        assertTrue(String(b, 3, b.size - 3, Charsets.UTF_8).startsWith("id;kind;"))
    }

    private fun srv(id: String, supersedes: String? = null, deleted: Boolean? = null, puissance: Double? = null, photos: List<Attachment> = emptyList()) = SurveyEvent(
        id = id, t = Fixtures.stamp(1), kind = "spot", tracking = TrackingState.TRACKING, positionSource = "MANUAL_MAP",
        manualSite = app.lumisite.core.geo.Enu(1.0, 2.0, 3.0), note = "n-$id",
        payload = buildJsonObject { put("details", buildJsonObject { puissance?.let { put("puissance_W", it) }; put("numero_point", "P1") }) },
        attachments = photos, supersedes = supersedes, deleted = deleted,
    )

    @Test fun gpsAccuracyIsTheLastColumnAndComesFromTheFix() {
        assertEquals("precision_gps_m", InventoryCsv.COLUMNS.last())
        val gps = app.lumisite.core.model.GpsFix(Fixtures.stamp(1), "fused", 48.0, 2.0, horizontalAccuracyM = 8.5f)
        val ev = listOf(srv("a").copy(lastGps = gps), srv("b"))
        val rows = InventoryCsv.rows(ev)
        assertEquals(8.5, rows[0].precisionGpsM); assertEquals(null, rows[1].precisionGpsM)
        val lines = InventoryCsv.format(rows).trimEnd().split("\r\n")
        assertTrue(lines[1].endsWith(";8,5"), lines[1]); assertTrue(lines[2].endsWith(";"), lines[2])
    }

    @Test fun rowsFollowCurrentVersionsAndPhotosAndExcludeDeleted() {
        val ev = listOf(
            srv("a", photos = listOf(Attachment("photos/a-1.jpg", "image/jpeg", role = "etiquette"), Attachment("voix/a.wav", "audio/wav", role = "voix"))),
            srv("b"), srv("b2", supersedes = "b", puissance = 36.0),
            srv("c"), srv("c2", supersedes = "c", deleted = true),
        )
        val rows = InventoryCsv.rows(ev)
        assertEquals(listOf("a", "b2"), rows.map { it.id })
        assertEquals(listOf(InventoryCsv.Photo("photos/a-1.jpg", "etiquette")), rows[0].photos, "les notes vocales ne sont pas des photos")
        assertEquals("P1", rows[0].details["numero_point"])
        assertEquals("36.0", rows[1].details["puissance_W"])
        assertEquals(1.0, rows[0].x); assertEquals(3.0, rows[0].z)
        val csv = InventoryCsv.format(rows)
        assertTrue(csv.contains(";36;"), csv)
    }
}
