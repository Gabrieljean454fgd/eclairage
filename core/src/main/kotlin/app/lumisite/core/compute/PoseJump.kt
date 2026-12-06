package app.lumisite.core.compute

/**
 * Saut de pose AR : le repère a vraisemblablement été recalculé entre deux images.
 * Un déplacement de plus de [FRAME_JUMP_M] m en au plus [MAX_DT_NS], à plus de [MIN_SPEED_M_S] m/s,
 * n'est pas un pas de marche (seuil introduit le 03/12, `0f7e4d5`).
 */
object PoseJump {
    const val FRAME_JUMP_M = 0.5
    const val MAX_DT_NS = 500_000_000L
    const val MIN_SPEED_M_S = 5.0

    fun isPoseJump(dtNs: Long, distanceM: Double): Boolean {
        if (dtNs !in 1..MAX_DT_NS) return false
        if (distanceM <= FRAME_JUMP_M) return false
        return distanceM / (dtNs / 1e9) > MIN_SPEED_M_S
    }
}
