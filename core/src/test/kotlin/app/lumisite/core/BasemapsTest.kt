package app.lumisite.core

import app.lumisite.core.geo.LatLon
import app.lumisite.core.map.Basemap
import app.lumisite.core.map.TileCachePolicy
import app.lumisite.core.map.TileMath
import app.lumisite.core.map.ZoneDownload
import app.lumisite.core.model.BBox
import app.lumisite.core.model.Site
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BasemapsTest {
    @Test fun ignWmtsUrl() {
        assertEquals(
            "https://data.geopf.fr/wmts?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2&STYLE=normal" +
                "&TILEMATRIXSET=PM_0_19&TILEMATRIX=18&TILEROW=90195&TILECOL=132877&FORMAT=image/png",
            Basemap.ignTileUrl(Basemap.IGN_PLAN, 18, 132877, 90195),
        )
        assertTrue("LAYER=ORTHOIMAGERY.ORTHOPHOTOS" in Basemap.ignTileUrl(Basemap.IGN_ORTHO, 1, 0, 0))
        assertTrue("FORMAT=image/jpeg" in Basemap.ignTileUrl(Basemap.IGN_ORTHO, 1, 0, 0))
    }

    @Test fun esriIsNeverCachedOrDownloaded() {
        assertFalse(Basemap.ESRI.cacheAllowed); assertFalse(Basemap.ESRI.bulkAllowed)
        assertFalse(Basemap.OSM.bulkAllowed) // OSM tile policy: no bulk download
        Basemap.entries.forEach { assertTrue(it.nativeMaxZoom <= 19) }
    }

    /** 03/12, « Serrabone Mas » : site créé sans contours OSM → aucune zone, donc aucun fond de carte gardé pour le hors-réseau. */
    @Test fun siteWithoutRectangleGetsADefaultZone() {
        val origin = LatLon(42.60140, 2.59547)
        val zone = ZoneDownload.around(origin)
        assertEquals(500.0, (zone.north - zone.south) * 111_320.0, 0.01)
        assertEquals(500.0, TileMath.widthM(origin.lat, zone.east - zone.west), 0.01)
        val site = Site(id = "s", name = "Serrabone Mas", origin = origin, originSource = "coordonnées", createdUtcMs = 0, crs = emptyList())
        assertEquals(zone, ZoneDownload.siteZone(site))
        val own = BBox(42.60, 2.59, 42.61, 2.60)
        assertEquals(own, ZoneDownload.siteZone(site.copy(bbox = own)))
    }

    @Test fun tilesKeptForAPlaceWithoutNetwork() {
        val origin = LatLon(42.60140, 2.59547)
        val zone = ZoneDownload.around(origin)
        val plan = ZoneDownload.tiles(Basemap.IGN_PLAN, zone)
        val ortho = ZoneDownload.tiles(Basemap.IGN_ORTHO, zone)
        for (z in 12..19) assertTrue(Triple(z, TileMath.x(origin.lon, z), TileMath.y(origin.lat, z)) in plan, "plan, zoom $z")
        assertEquals((16..19).toList(), ortho.map { it.first }.distinct())      // satellite : jamais sous le zoom 16
        assertTrue(Triple(19, TileMath.x(origin.lon, 19), TileMath.y(origin.lat, 19)) in ortho)
        assertTrue(plan.size in 100..200 && ortho.size in 100..200, "plan ${plan.size}, ortho ${ortho.size}")
        assertEquals(plan.size, plan.toSet().size)
        // Tout ce qui est téléchargé doit être accepté par la règle de cache, sinon rien ne serait gardé.
        plan.forEach { (z, x, y) -> assertTrue(TileCachePolicy.shouldStore(Basemap.IGN_PLAN, zone, z, x, y), "plan $z/$x/$y") }
        ortho.forEach { (z, x, y) -> assertTrue(TileCachePolicy.shouldStore(Basemap.IGN_ORTHO, zone, z, x, y), "ortho $z/$x/$y") }
        assertTrue(ZoneDownload.tiles(Basemap.OSM, zone).isEmpty())            // règles OSM : pas de téléchargement d'une zone
        assertTrue(ZoneDownload.tiles(Basemap.ESRI, zone).isEmpty())
        assertTrue(ZoneDownload.tiles(Basemap.IGN_PLAN, BBox(48.0, 2.0, 49.0, 3.0)).isEmpty())   // zone trop grande
    }

    @Test fun tileCountAndCap() {
        // (2.3376 + 180) / 360 × 2^18 = 132 774.6
        assertEquals(132_774, TileMath.x(2.3376, 18))
        val site = BBox(48.8600, 2.3350, 48.8620, 2.3390)
        val n16 = TileMath.count(site, 16, 16)
        assertTrue(n16 in 1..4)
        assertTrue(TileMath.count(site, 16, 19) > TileMath.count(site, 16, 18))
        val z = TileMath.maxZoomUnder(site, 16, 19, 600)!!
        assertTrue(TileMath.count(site, 16, z) <= 600)
        assertNull(TileMath.maxZoomUnder(BBox(48.0, 2.0, 49.0, 3.0), 16, 19, 600))
    }

    @Test fun visibleWidth() {
        assertEquals(111_320.0, TileMath.widthM(0.0, 1.0), 1e-6)
        assertEquals(4.0, TileMath.widthM(48.86, 4.0 / (111_320.0 * kotlin.math.cos(Math.toRadians(48.86)))), 1e-9)
    }

    @Test fun onlySatelliteIsLimitedToTheSite() {
        val site = app.lumisite.core.model.BBox(48.85, 2.35, 48.851, 2.351)
        val z = 18
        val inX = app.lumisite.core.map.TileMath.x(2.3505, z); val inY = app.lumisite.core.map.TileMath.y(48.8505, z)
        val far = app.lumisite.core.map.TileMath.x(5.0, z)
        val p = app.lumisite.core.map.TileCachePolicy
        for (b in listOf(Basemap.OSM, Basemap.IGN_PLAN)) {
            kotlin.test.assertTrue(p.shouldStore(b, null, z, far, inY), "$b sans emprise")
            kotlin.test.assertTrue(p.shouldStore(b, site, z, far, inY), "$b hors emprise")
            kotlin.test.assertTrue(p.shouldStore(b, null, 5, 1, 1), "$b petit zoom")
        }
        kotlin.test.assertTrue(p.shouldStore(Basemap.IGN_ORTHO, site, z, inX, inY))
        kotlin.test.assertFalse(p.shouldStore(Basemap.IGN_ORTHO, site, z, far, inY))
        kotlin.test.assertFalse(p.shouldStore(Basemap.IGN_ORTHO, null, z, inX, inY))
        kotlin.test.assertFalse(p.shouldStore(Basemap.ESRI, site, z, inX, inY))
        kotlin.test.assertFalse(p.shouldStore(Basemap.OSM, null, 20, 1, 1)) // above native zoom: never downloaded
        kotlin.test.assertEquals(1..8, p.approximationLevels(26))
        kotlin.test.assertEquals(1..3, p.approximationLevels(3))
    }

    @Test
    fun cadastreUrlUsesGeoplateformeWithoutKey() {
        val u = Basemap.cadastreTileUrl(17, 66061, 47744)
        kotlin.test.assertTrue(u.startsWith("https://data.geopf.fr/wmts?"))
        kotlin.test.assertTrue("LAYER=CADASTRALPARCELS.PARCELLAIRE_EXPRESS" in u && "TILEMATRIX=17&TILEROW=47744&TILECOL=66061" in u && "FORMAT=image/png" in u)
        kotlin.test.assertFalse("apikey" in u.lowercase())
    }
}
