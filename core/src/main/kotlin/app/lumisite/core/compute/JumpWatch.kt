package app.lumisite.core.compute

import kotlin.math.sqrt

/**
 * Saut de pose sur une courte fenêtre. [PoseJump] compare deux images voisines (environ 33 ms) : il lui faut plus de 15 m/s.
 * Ici on compare à la pose d'il y a 0,2 s. OBSERVATION SEULE (08/12) : le résultat est journalisé, il n'invalide rien ;
 * les seuils restent à confirmer sur le terrain.
 */
class JumpWatch {
    data class Suspect(val distanceM: Double, val dtNs: Long)

    private val samples = ArrayDeque<Pair<Long, List<Double>>>()

    fun clear() = samples.clear()

    fun add(tNs: Long, p: List<Double>): Suspect? {
        if (samples.isNotEmpty() && tNs <= samples.last().first) return null
        samples.addLast(tNs to p)
        while (samples.size > 1 && tNs - samples[1].first >= WINDOW_NS) samples.removeFirst()
        val (t0, p0) = samples.first()
        val dt = tNs - t0
        if (dt !in WINDOW_NS..MAX_DT_NS) return null
        val d = sqrt((0..2).sumOf { (p[it] - p0[it]) * (p[it] - p0[it]) })
        if (d / (dt / 1e9) <= MIN_SPEED_M_S) return null
        // Un même saut n'est signalé qu'une fois.
        samples.clear()
        samples.addLast(tNs to p)
        return Suspect(d, dt)
    }

    companion object {
        const val WINDOW_NS = 200_000_000L
        const val MAX_DT_NS = 500_000_000L
        const val MIN_SPEED_M_S = 3.0
    }
}
