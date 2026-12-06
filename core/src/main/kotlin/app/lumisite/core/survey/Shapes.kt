package app.lumisite.core.survey

import app.lumisite.core.geo.Enu
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.model.ShapeEvent
import app.lumisite.core.model.ZoneEvent
import app.lumisite.core.model.SurveyEvent
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Geometry helpers for shapes drawn in the site frame (metres). */
object Shapes {
    private fun sup(e: SessionEvent) = when (e) { is ShapeEvent -> e.supersedes; is ZoneEvent -> e.supersedes; is SurveyEvent -> e.supersedes; else -> null }

    /** Latest version id of the edit chain containing [id]. */
    fun head(events: List<SessionEvent>, id: String): String {
        val next = HashMap<String, String>()
        events.forEach { e -> sup(e)?.let { next[it] = e.id } }
        var h = id
        while (true) h = next[h] ?: return h
    }

    /** Current shapes: chain heads that are not deleted. */
    fun current(all: List<SessionEvent>): List<ShapeEvent> {
        val events = all.map { (it as? ZoneEvent)?.asShape() ?: it }
        val superseded = events.mapNotNull { (it as? ShapeEvent)?.supersedes }.toSet()
        return events.filterIsInstance<ShapeEvent>().filter { it.id !in superseded && it.deleted != true }
    }

    fun outline(s: ShapeEvent): List<Enu> = when (s.geometryType) {
        "rectangle" -> if (s.points.size >= 2) { val a = s.points[0]; val b = s.points[1]; listOf(a, Enu(b.e, a.n, 0.0), b, Enu(a.e, b.n, 0.0), a) } else s.points
        "circle" -> s.points.firstOrNull()?.let { c -> val r = s.radiusM ?: 1.0; (0..32).map { i -> val t = 2 * Math.PI * i / 32; Enu(c.e + r * cos(t), c.n + r * sin(t), 0.0) } } ?: emptyList()
        "polygon" -> if (s.points.isNotEmpty()) s.points + s.points.first() else s.points
        "arrow" -> arrowWithHead(s.points)
        else -> s.points
    }

    /** Trait + pointe de flèche (deux ailes à 28° de part et d'autre du dernier tronçon), en un seul tracé. */
    fun arrowWithHead(p: List<Enu>): List<Enu> {
        if (p.size < 2) return p
        val tip = p.last(); val from = p[p.size - 2]
        val dx = tip.e - from.e; val dy = tip.n - from.n
        val len = hypot(dx, dy)
        if (len < 1e-6) return p
        val h = (len * 0.3).coerceIn(0.15, 0.8)
        val ang = Math.atan2(dy, dx) + Math.PI
        fun wing(a: Double) = Enu(tip.e + h * cos(ang + a), tip.n + h * sin(ang + a), 0.0)
        return p + listOf(wing(Math.toRadians(28.0)), tip, wing(-Math.toRadians(28.0)))
    }

    /** Formes toutes prêtes autour d'un centre : côté [size] m (triangle, carré, losange, étoile à 5 branches). */
    fun preset(kind: String, c: Enu, size: Double): List<Enu> {
        val r = size / 2
        fun ngon(n: Int, rot: Double, rad: Double) = (0 until n).map { i -> val t = rot + 2 * Math.PI * i / n; Enu(c.e + rad * cos(t), c.n + rad * sin(t), 0.0) }
        return when (kind) {
            "triangle" -> ngon(3, Math.PI / 2, r * 1.15)
            "carre" -> ngon(4, Math.PI / 4, r * 1.414)
            "losange" -> ngon(4, Math.PI / 2, r * 1.2)
            "hexagone" -> ngon(6, 0.0, r)
            "etoile" -> (0 until 10).map { i -> val t = Math.PI / 2 + 2 * Math.PI * i / 10; val rad = if (i % 2 == 0) r else r * 0.42; Enu(c.e + rad * cos(t), c.n + rad * sin(t), 0.0) }
            else -> ngon(4, Math.PI / 4, r * 1.414)
        }
    }

    fun centroid(s: ShapeEvent): Enu = Enu(s.points.map { it.e }.average(), s.points.map { it.n }.average(), 0.0)

    fun translate(s: ShapeEvent, de: Double, dn: Double): ShapeEvent {
        fun f(p: Enu) = Enu(p.e + de, p.n + dn, p.u)
        return s.copy(points = s.points.map(::f), holes = s.holes?.map { h -> h.map(::f) })
    }

    fun scale(s: ShapeEvent, k: Double): ShapeEvent {
        val c = centroid(s)
        fun f(p: Enu) = Enu(c.e + (p.e - c.e) * k, c.n + (p.n - c.n) * k, p.u)
        return s.copy(points = s.points.map(::f), holes = s.holes?.map { h -> h.map(::f) }, radiusM = s.radiusM?.times(k))
    }

    private fun segDist(p: Enu, a: Enu, b: Enu): Double {
        val dx = b.e - a.e; val dy = b.n - a.n; val l2 = dx * dx + dy * dy
        val t = if (l2 == 0.0) 0.0 else (((p.e - a.e) * dx + (p.n - a.n) * dy) / l2).coerceIn(0.0, 1.0)
        return hypot(p.e - (a.e + t * dx), p.n - (a.n + t * dy))
    }

    fun distance(s: ShapeEvent, p: Enu): Double {
        val o = outline(s)
        if (o.size == 1) return hypot(p.e - o[0].e, p.n - o[0].n)
        return o.zipWithNext().minOfOrNull { (a, b) -> segDist(p, a, b) } ?: Double.MAX_VALUE
    }

    fun nearest(shapes: List<ShapeEvent>, p: Enu, maxM: Double = 3.0): ShapeEvent? =
        shapes.map { it to distance(it, p) }.filter { it.second <= maxM }.minByOrNull { it.second }?.first
}
