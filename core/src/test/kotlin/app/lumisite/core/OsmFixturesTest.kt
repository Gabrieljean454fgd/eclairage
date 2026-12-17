package app.lumisite.core

import app.lumisite.core.geo.LatLon
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.model.BBox
import app.lumisite.core.osm.Geocoding
import app.lumisite.core.osm.OsmMapParser
import app.lumisite.core.osm.OsmSelection
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.double
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Réponses OSM / IGN / Nominatim figées (fictives, sans nom de site client) dans `fixtures/osm/`, lues aussi par les tests Swift
 * (`OsmFixturesTests.swift`) : les deux ports doivent donner les mêmes résultats (`expected.json`).
 */
class OsmFixturesTest {
    private val dir: File = listOf("../fixtures/osm", "fixtures/osm").map(::File).first { it.isDirectory }
    private fun text(n: String) = File(dir, n).readText()
    private val expected: JsonObject = Json.parseToJsonElement(text("expected.json")).jsonObject

    @Test fun planTangentLocal() {
        val o = expected["origin"]!!.jsonObject
        val ltp = LocalTangentPlane(LatLon(o["lat"]!!.jsonPrimitive.double, o["lon"]!!.jsonPrimitive.double))
        for (p in expected["enu"]!!.jsonArray.map { it.jsonObject }) {
            val e = ltp.toEnu(LatLon(p["lat"]!!.jsonPrimitive.double, p["lon"]!!.jsonPrimitive.double))
            assertTrue(abs(e.e - p["e"]!!.jsonPrimitive.double) < 1e-6 && abs(e.n - p["n"]!!.jsonPrimitive.double) < 1e-6, "ENU $p -> $e")
            val back = ltp.toLatLon(e)
            assertTrue(abs(back.lat - p["lat"]!!.jsonPrimitive.double) < 1e-10 && abs(back.lon - p["lon"]!!.jsonPrimitive.double) < 1e-10)
        }
    }

    @Test fun courtyardEtSite() {
        val c = OsmMapParser.features(OsmMapParser.parse(text("map_courtyard.json")))
        val ce = expected["courtyard"]!!.jsonObject
        assertEquals(ce["refs"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(), c.map { it.ref }.toSet())
        val r = c.first { it.ref == "relation/200" }
        assertEquals(ce["relation200"]!!.jsonObject["geometry"]!!.jsonPrimitive.int, r.geometry.size)
        assertEquals(ce["relation200"]!!.jsonObject["holes"]!!.jsonPrimitive.int, r.holes.size)

        val s = OsmMapParser.features(OsmMapParser.parse(text("map_site.json")))
        val se = expected["site"]!!.jsonObject
        assertEquals(se["refs"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(), s.map { it.ref }.toSet())
        for ((ref, cat) in se["categories"]!!.jsonObject) assertEquals(cat.jsonPrimitive.content, s.first { it.ref == ref }.category)
        val rr = se["rect"]!!.jsonObject
        val rect = BBox(rr["south"]!!.jsonPrimitive.double, rr["west"]!!.jsonPrimitive.double, rr["north"]!!.jsonPrimitive.double, rr["east"]!!.jsonPrimitive.double)
        assertEquals(se["buildingsInRect"]!!.jsonArray.map { it.jsonPrimitive.content }, OsmSelection.buildingsIn(rect, s))
        val all = BBox(43.0, 1.0, 44.0, 2.0)
        assertEquals(se["buildingsInAll"]!!.jsonArray.map { it.jsonPrimitive.content }.toSet(), OsmSelection.buildingsIn(listOf(rect, all), s).toSet())
    }

    @Test fun geocodage() {
        val ign = Geocoding.parseIgn(text("ign_search.json"))
        val ie = expected["ign"]!!.jsonObject
        assertEquals(ie["count"]!!.jsonPrimitive.int, ign.size)
        assertEquals(ie["source"]!!.jsonPrimitive.content, ign[0].source)
        assertEquals(ie["siteName"]!!.jsonPrimitive.content, ign[0].siteName)
        assertEquals(ie["lat"]!!.jsonPrimitive.double, ign[0].lat)
        assertEquals(emptyList(), Geocoding.parseIgn(text("ign_empty.json")))
        val nom = Geocoding.parseNominatim(text("nominatim_search.json"))
        assertEquals(expected["nominatim"]!!.jsonObject["ref"]!!.jsonPrimitive.content, nom[0].ref)
        val rev = Geocoding.parseNominatimReverse(text("nominatim_reverse.json"))!!
        assertEquals(expected["reverse"]!!.jsonObject["name"]!!.jsonPrimitive.content, rev.name)
        assertEquals(expected["reverse"]!!.jsonObject["siteName"]!!.jsonPrimitive.content, rev.siteName)
    }
}
