package app.lumisite.core.map

import app.lumisite.core.geo.Enu
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Plan importé (PDF d'architecte / de géomètre) posé sur la carte à la place du fond OSM (demande du 02/12 : « si notre plan topo
 * est meilleur qu'OSM ou Géoportail, il faut pouvoir importer un plan PDF »).
 *
 * Le PDF est en papier : 1 mm de papier = [scaleN] mm réels (1/100 → 1 mm = 10 cm). Il est posé dans le repère ENU du site :
 * son centre en ([centerE], [centerN]) mètres, tourné de [rotationDeg] (sens trigonométrique, vu de dessus ; 0 = le haut de la
 * page est le nord). Coordonnées de page : x vers la droite, y vers le bas, en mm depuis le coin haut gauche.
 */
data class PlanPlacement(
    val widthMm: Double,
    val heightMm: Double,
    val scaleN: Double = 100.0,
    val centerE: Double = 0.0,
    val centerN: Double = 0.0,
    val rotationDeg: Double = 0.0,
) {
    val widthM: Double get() = widthMm / 1000.0 * scaleN
    val heightM: Double get() = heightMm / 1000.0 * scaleN

    private fun rot(x: Double, y: Double): Pair<Double, Double> {
        val t = Math.toRadians(rotationDeg)
        return (x * cos(t) - y * sin(t)) to (x * sin(t) + y * cos(t))
    }

    /** Point de la page (mm) → ENU du site. */
    fun pageToEnu(xMm: Double, yMm: Double): Enu {
        val (re, rn) = rot((xMm - widthMm / 2) * scaleN / 1000.0, (heightMm / 2 - yMm) * scaleN / 1000.0)
        return Enu(centerE + re, centerN + rn)
    }

    /** ENU du site → point de la page (mm). */
    fun enuToPage(e: Double, n: Double): Pair<Double, Double> {
        val t = Math.toRadians(-rotationDeg)
        val dx = e - centerE; val dy = n - centerN
        val x = dx * cos(t) - dy * sin(t); val y = dx * sin(t) + dy * cos(t)
        return (widthMm / 2 + x * 1000.0 / scaleN) to (heightMm / 2 - y * 1000.0 / scaleN)
    }

    /** Coins de la page : haut gauche, haut droit, bas droit, bas gauche (ENU). */
    fun corners(): List<Enu> = listOf(pageToEnu(0.0, 0.0), pageToEnu(widthMm, 0.0), pageToEnu(widthMm, heightMm), pageToEnu(0.0, heightMm))

    fun moved(dE: Double, dN: Double) = copy(centerE = centerE + dE, centerN = centerN + dN)
    fun rotated(dDeg: Double) = copy(rotationDeg = ((rotationDeg + dDeg + 180.0) % 360.0 + 360.0) % 360.0 - 180.0)

    /** Même format de page à [tolMm] près sur la largeur et la hauteur (plans d'étages d'un même dossier : RDC → R+1). */
    fun sameFormat(wMm: Double, hMm: Double, tolMm: Double = 1.0) = abs(widthMm - wMm) <= tolMm && abs(heightMm - hMm) <= tolMm

    companion object {
        /**
         * Plan fourni avec son calage réel (fichier « <plan>.pdf.json » : latitude / longitude du centre de la page, rotation,
         * échelle) : posé à sa vraie place quand le site est à moins de [maxDistanceM] ; sinon null (plan d'un autre lieu).
         * [centerEnu] = centre de la page converti dans le repère du site.
         */
        fun georeferenced(widthMm: Double, heightMm: Double, scaleN: Double, rotationDeg: Double, centerEnu: Enu, maxDistanceM: Double = 3000.0): PlanPlacement? =
            if (hypot(centerEnu.e, centerEnu.n) > maxDistanceM) null
            else PlanPlacement(widthMm, heightMm, scaleN, centerEnu.e, centerEnu.n, rotationDeg)

        /**
         * Placement d'un plan qui remplace [previous] : même format de page → échelle, position et rotation conservées
         * (changement d'étage) ; sinon posé au centre du site au 1/100.
         */
        fun forReplacement(previous: PlanPlacement?, widthMm: Double, heightMm: Double): PlanPlacement =
            if (previous != null && previous.sameFormat(widthMm, heightMm)) previous.copy(widthMm = widthMm, heightMm = heightMm)
            else PlanPlacement(widthMm, heightMm, 100.0, 0.0, 0.0, 0.0)

        /**
         * Calage sur deux points : deux points de la page (mm) et leurs positions voulues dans le site (ENU). L'échelle est déduite
         * de la distance, la rotation de l'angle ; le plan n'est pas déformé (même échelle sur les deux axes).
         */
        fun fromTwoPoints(widthMm: Double, heightMm: Double, pageA: Pair<Double, Double>, pageB: Pair<Double, Double>, enuA: Enu, enuB: Enu): PlanPlacement? {
            val dPage = hypot(pageB.first - pageA.first, pageB.second - pageA.second)
            val dEnu = hypot(enuB.e - enuA.e, enuB.n - enuA.n)
            if (dPage < 1.0 || dEnu < 0.05) return null
            val scaleN = dEnu * 1000.0 / dPage
            // direction dans la page (y vers le haut) et dans le site
            val aPage = atan2(-(pageB.second - pageA.second), pageB.first - pageA.first)
            val aEnu = atan2(enuB.n - enuA.n, enuB.e - enuA.e)
            val rotation = Math.toDegrees(aEnu - aPage)
            val base = PlanPlacement(widthMm, heightMm, scaleN, 0.0, 0.0, rotation)
            val a0 = base.pageToEnu(pageA.first, pageA.second)
            return base.copy(centerE = enuA.e - a0.e, centerN = enuA.n - a0.n)
        }
    }
}
