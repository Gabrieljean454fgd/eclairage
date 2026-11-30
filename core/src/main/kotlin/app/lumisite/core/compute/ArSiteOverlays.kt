package app.lumisite.core.compute

import app.lumisite.core.catalog.LsCatalog
import app.lumisite.core.model.BBox
import app.lumisite.core.geo.LatLon
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.geo.Similarity2D
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.model.Site
import app.lumisite.core.osm.OsmSelection
import app.lumisite.core.session.ControlPointPolicy
import app.lumisite.core.survey.Zones
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.util.Locale

/** Ancres AR (drapeaux, luminaires) et contours du lieu, tous recalés par la calibration, toutes visites confondues. */
object ArSiteOverlays {
    enum class Kind { FLAG, LUMINAIRE }
    enum class ContourKind { BUILDING, WORK_AREA, SURVEY_ZONE }
    data class Contour(val kind: ContourKind, val points: List<V3>)

    data class VisitEvents(val visitId: String, val events: List<SessionEvent>)

    data class Anchor(
        val id: String,
        val visitId: String,
        val kind: Kind,
        val session: V3,
        val lsCode: String? = null,
        val symbolId: String? = null,
        val shortLabel: String? = null,
    )

    /**
     * Drapeaux des repères de calibrage et luminaires de toutes les visites, dans le repère de session courant.
     * Les drapeaux sont plantés au niveau du sol [floorY]. Les relevés supprimés ou remplacés sont ignorés.
     */
    fun anchors(visits: List<VisitEvents>, transform: Similarity2D, floorY: Double, catalog: LsCatalog): List<Anchor> {
        val out = ArrayList<Anchor>()
        for (v in visits) {
            ControlPointPolicy.active(v.events).forEach { e: ControlPointEvent ->
                val at = Aim.toSession(e.observation.reference.site, transform).copy(y = floorY)
                out += Anchor(e.id, v.visitId, Kind.FLAG, at)
            }
            SurveyPositions.resolveAll(v.events).forEach { r ->
                val site = r.site ?: return@forEach
                val ev = r.event
                val ls = ev.payload?.get("ls_code")?.jsonPrimitive?.contentOrNull
                val label = ev.payload?.get("ls_label")?.jsonPrimitive?.contentOrNull
                val legacy = ev.payload?.get("block_name")?.jsonPrimitive?.contentOrNull ?: ev.dxf?.blockName
                out += Anchor(
                    id = ev.id, visitId = v.visitId, kind = Kind.LUMINAIRE,
                    session = Aim.toSession(site, transform),
                    lsCode = ls,
                    symbolId = ArSymbols.symbolId(catalog, ls, legacy),
                    shortLabel = ArSymbols.shortLabel(catalog, ls, legacy, label),
                )
            }
        }
        return out
    }

    /**
     * Contours dans le plan horizontal de la session. Le rendu applique le niveau de sol mesuré à chaque image,
     * indépendamment de la date du dernier calibrage. Chaque polyligne est fermée.
     */
    fun siteContours(
        site: Site, transform: Similarity2D, ltp: LocalTangentPlane,
        visits: List<VisitEvents> = emptyList(),
    ): List<Contour> = buildList {
        for (feature in OsmSelection.selectedBuildings(site)) {
            for (polygon in OsmSelection.polygons(feature)) {
                add(Contour(ContourKind.BUILDING, ring(polygon.outer, ltp, transform)))
                polygon.holes.forEach { add(Contour(ContourKind.BUILDING, ring(it, ltp, transform))) }
            }
        }
        site.rects.ifEmpty { listOfNotNull(site.bbox) }.forEach { add(Contour(ContourKind.WORK_AREA, box(it, ltp, transform))) }
        for (v in visits) {
            Zones.current(v.events).forEach { z ->
                if (z.points.size >= 3) add(Contour(ContourKind.SURVEY_ZONE, enuRing(z.points, transform)))
                z.holes.orEmpty().filter { it.size >= 3 }.forEach { add(Contour(ContourKind.SURVEY_ZONE, enuRing(it, transform))) }
            }
        }
    }

    /** Maximum horizontal change at the actual drawn contours, in metres in the site frame. */
    fun contourShift(contours: List<Contour>, before: Similarity2D, after: Similarity2D): Double =
        contours.asSequence().flatMap { it.points.asSequence() }.maxOfOrNull { p ->
            val local = app.lumisite.core.geo.Vec2(p.x, -p.z)
            (after.apply(local) - before.apply(local)).norm()
        } ?: 0.0

    private fun ring(latLon: List<LatLon>, ltp: LocalTangentPlane, tr: Similarity2D): List<V3> =
        enuRing(latLon.map(ltp::toEnu), tr)

    private fun enuRing(points: List<app.lumisite.core.geo.Enu>, tr: Similarity2D): List<V3> =
        closed(points.map { Aim.toSession(it.copy(u = 0.0), tr) })

    private fun box(b: BBox, ltp: LocalTangentPlane, tr: Similarity2D): List<V3> = ring(
        listOf(LatLon(b.south, b.west), LatLon(b.south, b.east), LatLon(b.north, b.east), LatLon(b.north, b.west)),
        ltp, tr,
    )

    private fun closed(pts: List<V3>): List<V3> =
        if (pts.size >= 2 && pts.first().distanceTo(pts.last()) > 1e-6) pts + pts.first() else pts
}

/** Mesure A–B : une vraie ligne 3D entre les deux ancres, plus un libellé au milieu. */
object ArMeasure {
    fun line(a: V3, b: V3, tickM: Double = 0.05): List<Pair<V3, V3>> {
        val ab = b - a
        val len = ab.norm()
        if (len < 1e-9) return emptyList()
        val dir = ab.unit()
        var tick = V3(0.0, 1.0, 0.0) cross dir
        if (tick.norm() < 1e-6) tick = V3(1.0, 0.0, 0.0) else tick = tick.unit()
        tick *= tickM
        return listOf(a to b, a + tick to a - tick, b + tick to b - tick)
    }

    fun label(a: V3, b: V3, liftM: Double = 0.08): Pair<V3, String> {
        val mid = (a + b) * 0.5 + V3(0.0, liftM, 0.0)
        return mid to String.format(Locale.FRANCE, "%.2f m", a.distanceTo(b))
    }
}
