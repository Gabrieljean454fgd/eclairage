package app.lumisite.core.position

import app.lumisite.core.geo.Vec2
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.model.TimeBaseAdded
import app.lumisite.core.model.TrackingState
import app.lumisite.core.model.TrackingStateChanged
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Ajustement en bloc du réseau de cibles à partir des sessions du site (08/12). Terrain : l'AR mesure la géométrie entre cibles
 * à quelques centimètres, alors qu'un point touché au doigt s'en écarte de plus d'un mètre. La géométrie vient donc de l'AR ;
 * les points touchés ne servent qu'à accrocher l'ensemble au plan (poids faible : leurs erreurs se compensent).
 * Un repère AR = une session entre deux pertes de suivi ; il ne contraint rien s'il ne voit qu'une cible.
 */
object TargetAdjust {
    /** Cohérence exigée pour verrouiller : écart quadratique moyen du réseau, puis écart maximal de la cible (m). */
    const val MAX_RMS_M = 0.10
    const val MAX_TARGET_M = 0.20
    private const val W_TAP = 0.05
    private const val W_LOCKED = 10.0
    private const val W_MEASURED = 1000.0
    private const val TAP_OUTLIER_M = 3.0
    private const val TARGET_PREFIX = "TARGET:"

    private class Obs(val id: String, val frame: Int, val local: Vec2)
    private class Prior(val p: Vec2, val w: Double)

    data class Result(val network: TargetNetwork, val locked: List<String>, val rmsM: Double)

    /** Null : rien à verrouiller (moins de deux cibles dans un même repère, ou ensemble incohérent). */
    fun adjust(network: TargetNetwork, sessions: List<List<SessionEvent>>, nowUtcMs: Long): Result? {
        val obs = ArrayList<Obs>()
        val taps = HashMap<String, ArrayList<Vec2>>()
        var frame = 0
        for (events in sessions) {
            frame++
            for (e in events) {
                if (e is TimeBaseAdded || (e is TrackingStateChanged && e.state == TrackingState.LOST)) frame++
                if (e !is ControlPointEvent) continue
                val source = e.aimSource ?: continue
                val aim = e.aimSession ?: continue
                if (!source.startsWith(TARGET_PREFIX) || aim.size != 3) continue
                val id = source.removePrefix(TARGET_PREFIX)
                obs += Obs(id, frame, Vec2(aim[0], -aim[2]))
                val ref = e.observation.reference
                if (ref.source == "MAP_TAP") taps.getOrPut(id) { ArrayList() }.add(Vec2(ref.site.e, ref.site.n))
            }
        }

        val priors = HashMap<String, Prior>()
        for (id in obs.map { it.id }.toSortedSet()) {
            val known = network[id]
            val t = taps[id]?.let(::withoutOutliers)
            if (known != null && known.locked) priors[id] = Prior(known.plan, if (known.source == TargetNetworks.SOURCE_MEASURED) W_MEASURED else W_LOCKED)
            else if (!t.isNullOrEmpty()) priors[id] = Prior(median(t), W_TAP * t.size)
            else if (known != null) priors[id] = Prior(known.plan, W_TAP)
        }
        val usable = obs.groupBy { it.frame }.filterValues { f -> f.map { it.id }.filter { it in priors }.distinct().size >= 2 }
        if (usable.isEmpty() || priors.size < 2) return null

        var positions: Map<String, Vec2> = priors.mapValues { it.value.p }
        var transforms: Map<Int, (Vec2) -> Vec2> = emptyMap()
        for (iteration in 0 until 500) {
            transforms = usable.mapValues { (_, f) -> rigid(f.mapNotNull { o -> positions[o.id]?.let { o.local to it } }) }
            val next = HashMap<String, Vec2>()
            for ((id, prior) in priors) {
                var x = prior.p.x * prior.w
                var y = prior.p.y * prior.w
                var w = prior.w
                for ((f, list) in usable) for (o in list) if (o.id == id) {
                    val q = transforms.getValue(f)(o.local)
                    x += q.x; y += q.y; w += 1.0
                }
                next[id] = Vec2(x / w, y / w)
            }
            val move = next.maxOf { (id, p) -> (p - positions.getValue(id)).norm() }
            positions = next
            if (move < 1e-6) break
        }

        val residuals = HashMap<String, ArrayList<Double>>()
        for ((f, list) in usable) for (o in list) positions[o.id]?.let { p ->
            residuals.getOrPut(o.id) { ArrayList() }.add((transforms.getValue(f)(o.local) - p).norm())
        }
        val all = residuals.values.flatten()
        val rms = sqrt(all.sumOf { it * it } / all.size)
        if (rms > MAX_RMS_M) return null

        val locked = ArrayList<String>()
        val targets = network.targets.associateBy { it.id }.toMutableMap()
        for ((id, r) in residuals) {
            val old = targets[id]
            if (old != null && old.source == TargetNetworks.SOURCE_MEASURED && old.locked) continue
            if (r.max() > MAX_TARGET_M) continue
            val p = positions.getValue(id)
            val keepYaw = old?.yawMapRad != null && hypot(old.e - p.x, old.n - p.y) < TargetNetworks.MOVED_M
            targets[id] = SiteTarget(
                id, p.x, p.y,
                yawMapRad = if (keepYaw) old!!.yawMapRad else null,
                // Orientation apprise avec l'ancienne position : gardée, mais le prochain calage la remplacera.
                rmsM = if (keepYaw) maxOf(old!!.rmsM ?: 0.0, 0.5) else null,
                source = TargetNetworks.SOURCE_ADJUSTED, locked = true, updatedUtcMs = nowUtcMs, sessionId = old?.sessionId,
                note = "calculée par l'application",
            )
            locked += id
        }
        if (locked.isEmpty()) return null
        return Result(network.copy(targets = targets.values.sortedBy { it.id }, updatedUtcMs = nowUtcMs, origin = "calcul automatique"), locked.sorted(), rms)
    }

    private fun median(points: List<Vec2>): Vec2 {
        fun m(v: List<Double>) = v.sorted().let { (it[(it.size - 1) / 2] + it[it.size / 2]) / 2 }
        return Vec2(m(points.map { it.x }), m(points.map { it.y }))
    }

    private fun withoutOutliers(points: List<Vec2>): List<Vec2> =
        if (points.size < 3) points else median(points).let { c -> points.filter { (it - c).norm() <= TAP_OUTLIER_M } }

    /** Rotation + translation (échelle 1) amenant au mieux les points AR sur les points plan. */
    private fun rigid(pairs: List<Pair<Vec2, Vec2>>): (Vec2) -> Vec2 {
        val ca = pairs.fold(Vec2(0.0, 0.0)) { s, p -> s + p.first } * (1.0 / pairs.size)
        val cp = pairs.fold(Vec2(0.0, 0.0)) { s, p -> s + p.second } * (1.0 / pairs.size)
        var c = 0.0
        var s = 0.0
        for ((a, p) in pairs) {
            val x = a - ca
            val u = p - cp
            c += x.x * u.x + x.y * u.y
            s += x.x * u.y - x.y * u.x
        }
        val rot = atan2(s, c)
        val co = cos(rot)
        val si = sin(rot)
        return { q -> Vec2(cp.x + co * (q.x - ca.x) - si * (q.y - ca.y), cp.y + si * (q.x - ca.x) + co * (q.y - ca.y)) }
    }
}
