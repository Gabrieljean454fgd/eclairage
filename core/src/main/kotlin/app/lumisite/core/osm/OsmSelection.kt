package app.lumisite.core.osm

import app.lumisite.core.geo.Enu
import app.lumisite.core.geo.LatLon
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.model.BBox
import app.lumisite.core.model.OsmFeature
import app.lumisite.core.model.Site
import app.lumisite.core.survey.Zones

/** Accueil > Nouveau relevé > Sélection OSM (stage 2.7): the drawn rectangle already selects the buildings it covers. */
object OsmSelection {
    data class Polygon(val outer: List<LatLon>, val holes: List<List<LatLon>>)

    /** OSM stores the first outer in geometry for legacy readers. Render every outer exactly once. */
    fun polygons(feature: OsmFeature): List<Polygon> {
        val holes = feature.holes.filter { it.size >= 3 }
        return feature.outers.ifEmpty { listOf(feature.geometry) }.filter { it.size >= 3 }.distinct().map { outer ->
            val ring = outer.map { Enu(it.lon, it.lat) }
            Polygon(outer, holes.filter { hole -> Zones.inRing(ring, Enu(hole.first().lon, hole.first().lat)) })
        }
    }

    data class Footprint(val outers: List<List<Enu>>, val holes: List<List<Enu>>) {
        fun contains(point: Enu) = outers.any { Zones.inRing(it, point) } && holes.none { Zones.inRing(it, point) }
    }

    fun selectedBuildings(site: Site): List<OsmFeature> {
        val selected = site.selectedBuildingOsmRefs.toSet() + listOfNotNull(site.selectedBuildingOsmRef)
        return site.osm?.features.orEmpty().filter { it.ref in selected && it.category == "building" }
    }

    fun footprints(site: Site, frame: LocalTangentPlane): List<Footprint> = selectedBuildings(site).flatMap(::polygons).map { polygon ->
        Footprint(listOf(polygon.outer.map(frame::toEnu)), polygon.holes.map { it.map(frame::toEnu) })
    }

    /** Buildings whose outline centroid lies inside the rectangle, in feature order. */
    fun buildingsIn(rect: BBox, features: List<OsmFeature>): List<String> = features.filter { f ->
        f.category == "building" && f.geometry.isNotEmpty() && run {
            val lat = f.geometry.sumOf { it.lat } / f.geometry.size
            val lon = f.geometry.sumOf { it.lon } / f.geometry.size
            lat in rect.south..rect.north && lon in rect.west..rect.east
        }
    }.map { it.ref }

    /** v176a-bis: buildings selected by any of the site rectangles (their union), in feature order, without duplicates. */
    fun buildingsIn(rects: List<BBox>, features: List<OsmFeature>): List<String> =
        rects.flatMap { buildingsIn(it, features) }.toSet().let { s -> features.map { it.ref }.filter { it in s }.distinct() }

    /** Emprise d'ouverture de la carte : bâtiments choisis, sinon zone définie pour le site. */
    fun workBounds(site: Site): BBox? {
        val points = selectedBuildings(site).flatMap(::polygons).flatMap { it.outer }
        if (points.isNotEmpty()) {
            val box = BBox(points.minOf { it.lat }, points.minOf { it.lon }, points.maxOf { it.lat }, points.maxOf { it.lon })
            if (box.south < box.north && box.west < box.east) return box
        }
        return SiteRects.envelope(site.rects) ?: site.bbox ?: site.osm?.bbox
    }

    /** A tap adds the building if absent, removes it otherwise. */
    fun toggle(selected: List<String>, ref: String): List<String> = if (ref in selected) selected - ref else selected + ref
}
