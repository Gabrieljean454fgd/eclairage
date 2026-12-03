package app.lumisite.core.map

import app.lumisite.core.geo.Enu
import kotlin.math.hypot

/**
 * Écran « Caler le plan sur 2 points » : quatre touchers sur la carte.
 *  0) un point reconnaissable du plan (angle de mur) → mm de page via le placement actuel ;
 *  1) la position où ce point doit être (fond OSM / IGN) ;
 *  2) et 3) pareil pour un 2e point ; puis [PlanPlacement.fromTwoPoints].
 */
data class PlanTwoPointCalibration(
    val pageA: Pair<Double, Double>? = null,
    val targetA: Enu? = null,
    val pageB: Pair<Double, Double>? = null,
    val targetB: Enu? = null,
) {
    val step: Int get() = when { pageA == null -> 0; targetA == null -> 1; pageB == null -> 2; else -> 3 }

    /** Étapes où l'on touche le plan (le plan doit être affiché). */
    val picksOnPlan: Boolean get() = step == 0 || step == 2

    val instruction: String get() = when (step) {
        0 -> "1/4 — Touchez un point reconnaissable du PLAN (angle de mur, poteau…)."
        1 -> "2/4 — Touchez sur la carte (OSM / IGN) l'endroit où ce point doit être."
        2 -> "3/4 — Touchez un 2e point reconnaissable du PLAN, loin du premier."
        else -> "4/4 — Touchez sur la carte l'endroit où ce 2e point doit être."
    }

    sealed interface Outcome {
        data class Next(val calib: PlanTwoPointCalibration) : Outcome
        data class Rejected(val message: String) : Outcome
        data class Done(val placement: PlanPlacement) : Outcome
    }

    /** Toucher en [enu] (repère du site) avec le plan actuellement posé selon [current]. */
    fun tap(enu: Enu, current: PlanPlacement): Outcome = when (step) {
        0, 2 -> {
            val page = current.enuToPage(enu.e, enu.n)
            val inside = page.first in 0.0..current.widthMm && page.second in 0.0..current.heightMm
            when {
                !inside -> Outcome.Rejected("Ce toucher est hors du plan : touchez un point de la page.")
                step == 2 && hypot(page.first - pageA!!.first, page.second - pageA.second) < MIN_PAGE_MM ->
                    Outcome.Rejected("Trop près du 1er point du plan : choisissez un point plus éloigné.")
                step == 0 -> Outcome.Next(copy(pageA = page))
                else -> Outcome.Next(copy(pageB = page))
            }
        }
        1 -> Outcome.Next(copy(targetA = enu))
        else -> if (hypot(enu.e - targetA!!.e, enu.n - targetA.n) < MIN_TARGET_M)
            Outcome.Rejected("Trop près de la 1re position : les deux positions doivent être écartées d'au moins 50 cm.")
        else PlanPlacement.fromTwoPoints(current.widthMm, current.heightMm, pageA!!, pageB!!, targetA, enu)
            ?.let { Outcome.Done(it) } ?: Outcome.Rejected("Calage impossible avec ces points.")
    }

    companion object {
        const val MIN_PAGE_MM = 5.0
        const val MIN_TARGET_M = 0.5
    }
}
