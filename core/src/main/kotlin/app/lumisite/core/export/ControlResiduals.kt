package app.lumisite.core.export

import app.lumisite.core.compute.PoseGeometry
import app.lumisite.core.compute.TrajectoryCorrector
import app.lumisite.core.geo.Vec2
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.ControlPointRemoved
import app.lumisite.core.model.SessionEvent
import kotlin.math.hypot

/**
 * v176f F2: residual of each repère against the transform finally used for its AR frame (distance in metres between the
 * plan position and the transformed AR position), and the worst residual per transform segment (sigma_xy_m of the
 * objects placed with it). Null when the point has no AR side or no transform covers it.
 */
class ControlResiduals(private val byPoint: Map<String, Double>, val segmentMax: Map<String, Double>) {
    operator fun get(id: String): Double? = byPoint[id]

    companion object {
        fun of(events: List<SessionEvent>, timeline: List<TrajectoryCorrector.Segment>): ControlResiduals {
            val removed = events.filterIsInstance<ControlPointRemoved>().map { it.pointId }.toSet()
            val byPoint = HashMap<String, Double>(); val seg = HashMap<String, Double>()
            for (c in events.filterIsInstance<ControlPointEvent>()) {
                if (c.id in removed) continue
                val local = c.aimSession?.let { Vec2(it[0], -it[2]) } ?: c.observation.pose?.let(PoseGeometry::plane) ?: continue
                val s = timeline.lastOrNull { (it.timeBaseId == null || it.timeBaseId == c.t.timeBaseId) && (it.untilNs == Long.MAX_VALUE || it.untilNs > c.t.monotonicNs) } ?: continue
                val p = s.transform.apply(local)
                val r = hypot(p.x - c.observation.reference.site.e, p.y - c.observation.reference.site.n)
                byPoint[c.id] = r
                if (!c.independentControl) seg[s.eventId] = maxOf(seg[s.eventId] ?: 0.0, r)
            }
            return ControlResiduals(byPoint, seg)
        }
    }
}
