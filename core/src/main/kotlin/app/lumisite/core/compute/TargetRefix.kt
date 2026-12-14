package app.lumisite.core.compute

import app.lumisite.core.geo.Vec2

/**
 * Règle du recalage automatique sur une cible revue (v321). Retour terrain du 14/12 : un point validé sur une cible était
 * retiré moins d'une seconde plus tard et remplacé par un recalage « (auto) » (écart supérieur à 0,25 m entre l'ancien calage et la
 * cible), si bien que le bouton retombait sur « Valider le point 3 ».
 */
object TargetRefix {
    /** Un point actif de la cible à moins de cette distance (m, en plan AR) du centre vu est déjà « sur la cible ». */
    const val SAME_SPOT_M = Targets.RECAL_THRESHOLD_M

    /**
     * Faut-il retirer les points actifs de la cible vue pour les remplacer par un recalage automatique ?
     * [existingLocal] : positions AR (plan) des points actifs de CETTE cible ; [seenLocal] : centre vu maintenant, même repère ;
     * [devM] : écart prédit/plan (déjà jugé par l'appelant, repris ici pour mémoire) ; [forced] : après une perte de suivi,
     * ou calage en attente, la cible fait foi.
     */
    @Suppress("UNUSED_PARAMETER")
    fun shouldReplace(existingLocal: List<Vec2>, seenLocal: Vec2, devM: Double, forced: Boolean): Boolean {
        if (forced) return true
        return existingLocal.none { (it - seenLocal).norm() < SAME_SPOT_M }
    }
}
