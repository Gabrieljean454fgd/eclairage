package app.lumisite.core.compute

import app.lumisite.core.geo.Similarity2D
import app.lumisite.core.geo.Vec2

/**
 * Que faire d'un saut de pose AR déjà reconnu par [PoseJump] (v323). Mesure du 14/12 : les gros sauts nets (5 à 6 m en ~200 ms,
 * isolés) persistent ; les petits (0,5 à 1,7 m) sont ambigus, certains reviennent seuls : ils gardent le traitement d'avant
 * (« position à recaler »).
 */
object PoseJumpPolicy {
    enum class Action { FLAG_ONLY, CARRY }

    /** Distance (m) à partir de laquelle un saut est « net ». Entre 1,72 m (revenu seul) et 5,37 m (resté) mesurés. */
    const val BIG_JUMP_M = 3.0
    /** Aucun autre saut ni perte de suivi dans ce délai avant le saut pour qu'il soit « isolé ». */
    const val ISOLATION_NS = 10_000_000_000L

    /**
     * [sinceOtherNs] : temps écoulé depuis le dernier saut ou la dernière perte de suivi (null = aucun) ; [calibrated] : un calage
     * actif existe ; [afterInterrupt] : la pose de référence date d'une interruption de l'écran (comparaison non fiable).
     */
    fun decide(distanceM: Double, sinceOtherNs: Long?, calibrated: Boolean, afterInterrupt: Boolean): Action =
        if (calibrated && !afterInterrupt && distanceM >= BIG_JUMP_M && (sinceOtherNs == null || sinceOtherNs >= ISOLATION_NS)) Action.CARRY
        else Action.FLAG_ONLY

    /** Transformation qui laisse le téléphone au même point du site : [after] (pose AR après le saut) donne la position de [before]. */
    fun carried(current: Similarity2D, before: Vec2, after: Vec2): Similarity2D =
        Similarity2D.fromPointAndRotation(after, current.apply(before), current.rotationRad, current.scale)
}
