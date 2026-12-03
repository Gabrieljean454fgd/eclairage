package app.lumisite.core.map

import app.lumisite.core.geo.LatLon
import app.lumisite.core.model.BBox
import app.lumisite.core.model.Site
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.tan

/** Base map layers (fiche D). Over-zoom beyond [nativeMaxZoom] is done by scaling tiles, never by downloading. */
enum class Basemap(
    val label: String,
    val nativeMaxZoom: Int,
    /** Tiles may be stored on the device (satellite: site bbox only, see [TileCachePolicy]). */
    val cacheAllowed: Boolean,
    /** Explicit "download the zone" allowed by the provider's policy. */
    val bulkAllowed: Boolean,
    val attribution: String,
) {
    OSM("OSM standard", 19, cacheAllowed = true, bulkAllowed = false, attribution = "© les contributeurs d'OpenStreetMap"),
    IGN_PLAN("Plan IGN", 19, cacheAllowed = true, bulkAllowed = true, attribution = "IGN – Plan IGN v2, Etalab 2.0"),
    IGN_ORTHO("Orthophoto IGN", 19, cacheAllowed = true, bulkAllowed = true, attribution = "IGN – Orthophotographies, Etalab 2.0"),
    ESRI("Esri World Imagery", 19, cacheAllowed = false, bulkAllowed = false,
        attribution = "Source : Esri, Maxar, Earthstar Geographics, and the GIS User Community"),
    ;

    /** Imagery layers: heavy tiles, stored only inside the site rectangle (D9). */
    val satellite: Boolean get() = this == IGN_ORTHO || this == ESRI

    companion object {
        const val MAX_ZOOM = 26.0
        const val IGN_WMTS = "https://data.geopf.fr/wmts"
        const val ESRI_URL = "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/"

        fun ignLayer(b: Basemap) = when (b) {
            IGN_PLAN -> Triple("GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2", "image/png", "png")
            IGN_ORTHO -> Triple("ORTHOIMAGERY.ORTHOPHOTOS", "image/jpeg", "jpg")
            else -> error("not an IGN layer: $b")
        }

        /** WMTS GetTile URL (TILEMATRIXSET=PM_0_19, STYLE=normal). */
        fun ignTileUrl(b: Basemap, z: Int, x: Int, y: Int): String {
            val (layer, format, _) = ignLayer(b)
            return "$IGN_WMTS?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=$layer&STYLE=normal&TILEMATRIXSET=PM_0_19" +
                "&TILEMATRIX=$z&TILEROW=$y&TILECOL=$x&FORMAT=$format"
        }

        fun esriTileUrl(z: Int, x: Int, y: Int) = "$ESRI_URL$z/$y/$x"

        /** Cadastre (D12): IGN Parcellaire Express, transparent PNG drawn over any base map, no key. */
        const val CADASTRE_LAYER = "CADASTRALPARCELS.PARCELLAIRE_EXPRESS"
        const val CADASTRE_ATTRIBUTION = "Cadastre : IGN – Parcellaire Express (PCI), Etalab 2.0"

        fun cadastreTileUrl(z: Int, x: Int, y: Int): String =
            "$IGN_WMTS?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&LAYER=$CADASTRE_LAYER&STYLE=normal&TILEMATRIXSET=PM_0_19" +
                "&TILEMATRIX=$z&TILEROW=$y&TILECOL=$x&FORMAT=image/png"
    }
}

/**
 * Which downloaded tiles are kept on the device (D9, review 30/10): plan layers (OSM, Plan IGN) are cached normally,
 * with or without a site rectangle; satellite layers only inside the site rectangle from [ZoneDownload.Z_MIN]; nothing
 * above the native zoom (over-zoom is scaled, never downloaded) nor for layers that forbid caching (Esri).
 */
object TileCachePolicy {
    /** Lower zooms searched to approximate a missing tile (osmdroid #1106: unbounded search at 26 with an empty cache). */
    const val MAX_APPROX_LEVELS = 8

    fun shouldStore(b: Basemap, bbox: BBox?, z: Int, x: Int, y: Int): Boolean {
        if (!b.cacheAllowed || z > b.nativeMaxZoom) return false
        if (!b.satellite) return true
        val r = bbox ?: return false
        if (z < ZoneDownload.Z_MIN) return false
        return x in TileMath.x(r.west, z)..TileMath.x(r.east, z) && y in TileMath.y(r.north, z)..TileMath.y(r.south, z)
    }

    fun approximationLevels(z: Int): IntRange = 1..minOf(z, MAX_APPROX_LEVELS)
}

/** Web Mercator tile arithmetic for the "download the zone" cap. */
object TileMath {
    fun x(lon: Double, z: Int): Int = floor((lon + 180.0) / 360.0 * (1 shl z)).toInt().coerceIn(0, (1 shl z) - 1)
    fun y(lat: Double, z: Int): Int {
        val r = Math.toRadians(lat)
        return floor((1.0 - ln(tan(r) + 1.0 / cos(r)) / PI) / 2.0 * (1 shl z)).toInt().coerceIn(0, (1 shl z) - 1)
    }

    fun count(b: BBox, zMin: Int, zMax: Int): Long = (zMin..zMax).sumOf { z ->
        (x(b.east, z) - x(b.west, z) + 1).toLong() * (y(b.south, z) - y(b.north, z) + 1)
    }

    /** Highest zMax ≤ [zMax] keeping the count under [maxTiles]; null if even [zMin] exceeds it. */
    fun maxZoomUnder(b: BBox, zMin: Int, zMax: Int, maxTiles: Int): Int? =
        (zMax downTo zMin).firstOrNull { count(b, zMin, it) <= maxTiles }

    /** Width of the visible map in metres at latitude [lat] for a longitude span. */
    fun widthM(lat: Double, lonSpan: Double) = lonSpan * 111_320.0 * cos(Math.toRadians(lat))
}

object ZoneDownload {
    const val Z_MIN = 16
    const val MAX_TILES = 600

    /** Plan layers: lowest zoom kept with the zone, so the surroundings stay readable when zooming out without network. */
    const val Z_CONTEXT = 12

    /** Half-side of the zone of a site created without rectangle nor OSM extent (03/12, « Serrabone Mas »). */
    const val DEFAULT_HALF_SIDE_M = 250.0

    /** Square of ±[halfSideM] around [origin]. */
    fun around(origin: LatLon, halfSideM: Double = DEFAULT_HALF_SIDE_M): BBox {
        val dLat = halfSideM / 111_320.0
        val dLon = halfSideM / (111_320.0 * cos(Math.toRadians(origin.lat)).coerceAtLeast(0.01))
        return BBox(origin.lat - dLat, origin.lon - dLon, origin.lat + dLat, origin.lon + dLon)
    }

    /**
     * Zone whose base map is kept on the device (satellite cache, « Télécharger la zone », automatic offline copy): the site
     * rectangle, else its OSM extent, else a default square around its origin. A site created « sans contours OSM » had no
     * zone at all, hence no way to keep its base map for a place without network (03/12).
     */
    fun siteZone(site: Site): BBox = site.bbox ?: site.osm?.bbox ?: around(site.origin)

    /**
     * Tiles (zoom, x, y) kept for [b] over [zone], lowest zoom first: [Z_MIN] up to the highest zoom staying under
     * [MAX_TILES], plus [Z_CONTEXT] to [Z_MIN] - 1 for plan layers. Empty when the zone is too large or when the provider
     * forbids downloading a zone (OSM, Esri).
     */
    fun tiles(b: Basemap, zone: BBox): List<Triple<Int, Int, Int>> {
        if (!b.bulkAllowed) return emptyList()
        val zMax = TileMath.maxZoomUnder(zone, Z_MIN, b.nativeMaxZoom, MAX_TILES) ?: return emptyList()
        return ((if (b.satellite) Z_MIN else Z_CONTEXT)..zMax).flatMap { z ->
            (TileMath.x(zone.west, z)..TileMath.x(zone.east, z)).flatMap { x ->
                (TileMath.y(zone.north, z)..TileMath.y(zone.south, z)).map { y -> Triple(z, x, y) }
            }
        }
    }
}
