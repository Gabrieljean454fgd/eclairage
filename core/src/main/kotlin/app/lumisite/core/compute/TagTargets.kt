package app.lumisite.core.compute

/**
 * Cibles LumiSite lues par leur AprilTag (06/12/2026). Le numéro du tag est celui de la cible (tag 7 = C07).
 *  - 1 à 30 : planche d'origine (docs/cibles/generer_planche.py) — tag de 64 mm en bas à gauche de la feuille ; le repère de la
 *    cible reste le centre du QR, 55 mm à droite et 130 mm au-dessus du centre du tag.
 *  - 31 à 99 : grandes cibles (docs/cibles/generer_grandes_cibles.py) — tag de 144 mm seul, repère au centre du tag.
 */
object TagTargets {
    const val SMALL_SIDE_M = 0.064
    const val LARGE_SIDE_M = 0.144
    /** Au-delà, les coins sont mal lus (flou, reflet, cible à moitié cachée) : lecture écartée. */
    const val MAX_REPROJECTION_PX = 1.5
    /** En dessous, les cases font moins de 3 pixels : lecture écartée. */
    const val MIN_SIDE_PX = 24.0

    fun known(tagId: Int): Boolean = tagId in 1..99
    fun targetId(tagId: Int): String = "C%02d".format(tagId)
    fun sideM(tagId: Int): Double = if (tagId <= 30) SMALL_SIDE_M else LARGE_SIDE_M
    /** Repère de la cible sur la feuille, depuis le centre du tag (m ; x à droite, y vers le bas). */
    fun referenceOffset(tagId: Int): Pair<Double, Double> = if (tagId <= 30) 0.055 to -0.130 else 0.0 to 0.0

    /**
     * [reference] : repère de la cible devant la caméra (m, repère image : x à droite, y bas, z avant) ; [xAxis] : axe « vers la droite »
     * de la feuille ; [distanceM] : distance du tag ; [ambiguous] : l'orientation de la feuille n'a pas pu être départagée par l'image seule.
     */
    data class Reading(val tagId: Int, val reference: V3, val xAxis: V3, val distanceM: Double, val reprojectionPx: Double, val ambiguous: Boolean) {
        val targetId: String get() = TagTargets.targetId(tagId)
    }

    /** Position d'une cible à partir de son tag ; [up] : verticale dans le repère image, si elle est connue. null si la lecture est à écarter. */
    fun read(d: AprilTagDetector.Detection, k: PlanarPose.Intrinsics, up: V3?): Reading? {
        if (!known(d.id) || d.sidePx < MIN_SIDE_PX) return null
        val poses = PlanarPose.solveBoth(AprilTagDetector.sheetCorners(sideM(d.id)), d.corners, k)
        val c = PlanarPose.choose(poses, up) ?: return null
        if (c.pose.reprojectionPx > MAX_REPROJECTION_PX) return null
        val (ox, oy) = referenceOffset(d.id)
        return Reading(d.id, c.pose.center + c.pose.xAxis * ox + c.pose.yAxis * oy, c.pose.xAxis, c.pose.distanceM, c.pose.reprojectionPx, c.ambiguous)
    }
}
