package app.lumisite.core

import app.lumisite.core.survey.PointNumbers
import app.lumisite.core.survey.PreDepartureCheck
import app.lumisite.core.survey.SerialPlacement
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.boolean
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Rejeu des fixtures JSON communes (`fixtures/`, SYNTHÉTIQUES) que l'agent Apple rejoue en Swift. */
class GainsTerrainFixturesTest {
    private fun fixture(name: String): JsonArray {
        val f = listOf("fixtures/$name", "../fixtures/$name").map(::File).first { it.isFile }
        return Json.parseToJsonElement(f.readText()).jsonObject["cases"]!!.jsonArray
    }
    private fun pt(e: JsonElement) = e.jsonArray.let { it[0].jsonPrimitive.double to it[1].jsonPrimitive.double }
    private fun str(e: JsonElement?) = (e as? JsonPrimitive)?.takeIf { it !is JsonNull }?.contentOrNull

    @Test fun serialPlacementFixtures() {
        for (c in fixture("serie_ab.json").map { it.jsonObject }) {
            val name = c["name"]!!.jsonPrimitive.content
            val a = pt(c["a"]!!); val b = pt(c["b"]!!)
            val r = if (c["mode"]!!.jsonPrimitive.content == "count") SerialPlacement.byCount(a, b, c["n"]!!.jsonPrimitive.int)
                else SerialPlacement.bySpacing(a, b, c["spacingM"]!!.jsonPrimitive.double)
            val exp = c["expected"]!!.jsonObject
            if (exp["ok"]!!.jsonPrimitive.boolean) {
                val got = (r as? SerialPlacement.Result.Ok)?.points ?: error("$name : refusé ($r)")
                val want = exp["points"]!!.jsonArray.map(::pt)
                assertEquals(want.size, got.size, name)
                want.zip(got).forEachIndexed { i, (w, g) ->
                    assertEquals(w.first, g.first, 1e-6, "$name #$i E"); assertEquals(w.second, g.second, 1e-6, "$name #$i N")
                }
            } else {
                assertEquals(SerialPlacement.Reason.valueOf(exp["reason"]!!.jsonPrimitive.content), (r as? SerialPlacement.Result.Refused)?.reason, name)
            }
        }
    }

    @Test fun preDepartureCheckFixtures() {
        for (c in fixture("controle_depart.json").map { it.jsonObject }) {
            val name = c["name"]!!.jsonPrimitive.content
            val items = c["items"]!!.jsonArray.map { it.jsonObject }.map {
                PreDepartureCheck.Item(it["id"]!!.jsonPrimitive.content, str(it["niveau"]), str(it["piece"]), it["hasPhoto"]!!.jsonPrimitive.boolean,
                    (it["puissanceW"] as? JsonPrimitive)?.takeIf { p -> p !is JsonNull }?.double, str(it["etat"]),
                    it["exemptPower"]?.jsonPrimitive?.boolean ?: false, it["exemptEtat"]?.jsonPrimitive?.boolean ?: false)
            }
            val rep = PreDepartureCheck.check(items)
            val exp = c["expected"]!!.jsonObject
            assertEquals(exp["allComplete"]!!.jsonPrimitive.boolean, rep.allComplete, name)
            val want = exp["rows"]!!.jsonArray.map { it.jsonObject }.map {
                PreDepartureCheck.Row(str(it["niveau"]), str(it["piece"]), it["total"]!!.jsonPrimitive.int, it["sansPhoto"]!!.jsonPrimitive.int,
                    it["sansPuissance"]!!.jsonPrimitive.int, it["sansEtat"]!!.jsonPrimitive.int, it["incomplets"]!!.jsonPrimitive.int,
                    it["ids"]!!.jsonArray.map { i -> i.jsonPrimitive.content })
            }
            assertEquals(want, rep.rows, name)
        }
    }

    @Test fun pointNumberFixtures() {
        for (c in fixture("numero_point.json").map { it.jsonObject }) {
            val existing = c["existing"]!!.jsonArray.map { str(it) }
            val prefix = str(c["defaultPrefix"]) ?: ""
            assertEquals(c["expected"]!!.jsonPrimitive.content, PointNumbers.next(existing, prefix), c["name"]!!.jsonPrimitive.content)
        }
    }

    @Test fun fixturesHoldNoRealSiteData() {
        for (n in listOf("serie_ab.json", "controle_depart.json", "numero_point.json")) {
            val f = listOf("fixtures/$n", "../fixtures/$n").map(::File).first { it.isFile }
            assertTrue(f.readText().contains("SYNTHETIQUES"), n)
        }
    }
}
