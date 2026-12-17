package app.lumisite.core.session

import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.ControlPointRemoved
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.model.TimeBaseAdded
import app.lumisite.core.model.TrackingState
import app.lumisite.core.model.TrackingStateChanged

/**
 * Fenêtre « courante » des points de contrôle (Session > Calibrer / Recaler), règle pure sur le journal
 * append-only : le dernier [TimeBaseAdded] (session reprise sur un nouveau repère AR) ferme la fenêtre ;
 * les points des repères AR antérieurs restent affichés comme « session précédente » sans piloter le
 * calcul. Un [ControlPointRemoved] annule son point à l'intérieur de sa propre fenêtre uniquement —
 * le journal garde les deux événements.
 */
object ControlPointPolicy {
    /**
     * Début de la fenêtre courante : après le dernier [TimeBaseAdded] (reprise) et, retour terrain du 30/11, après la dernière
     * perte de suivi ARCore ([TrackingState.LOST]) suivie d'au moins [MIN_POINTS_AFTER_LOSS] points encore valides.
     * À la reprise du suivi, ARCore peut recaler son repère (≈ 40° le 30/11) : mélanger les points d'avant et d'après donnait
     * un résidu de 5,73 m. Terrain du 01/12 : avec une règle à 2 points (ancienne), une seule cible revue après la perte était mélangée
     * aux anciens points (saut de 3 m) → dès le 1er point repris ([MIN_POINTS_AFTER_LOSS] = 1), la fenêtre repart (cible = position + orientation enregistrées,
     * sinon rotation précédente conservée). Sans aucun point repris, l'ancien calibrage reste affiché.
     */
    private fun windowStart(events: List<SessionEvent>): Int {
        val resume = events.indexOfLast { it is TimeBaseAdded } + 1
        val removed = events.filterIsInstance<ControlPointRemoved>().mapTo(HashSet()) { it.pointId }
        for (i in events.indices.reversed()) {
            if (i < resume) break
            val e = events[i]
            if (e is TrackingStateChanged && e.state == TrackingState.LOST) {
                val after = events.subList(i + 1, events.size).count { it is ControlPointEvent && it.id !in removed }
                if (after >= MIN_POINTS_AFTER_LOSS) return i + 1
            }
        }
        return resume
    }

    const val MIN_POINTS_AFTER_LOSS = 1

    /** Événements du repère AR courant (voir [windowStart]). */
    fun currentWindow(events: List<SessionEvent>): List<SessionEvent> = events.subList(windowStart(events), events.size)

    /** Événements des repères AR précédents (avant reprise ou avant une perte de suivi suivie d'au moins [MIN_POINTS_AFTER_LOSS] point repris). */
    fun previousWindow(events: List<SessionEvent>): List<SessionEvent> = events.subList(0, windowStart(events))

    /** Points encore valides dans [window] : un [ControlPointRemoved] de la même fenêtre annule son point. */
    private fun retained(window: List<SessionEvent>): List<ControlPointEvent> {
        val removed = window.filterIsInstance<ControlPointRemoved>().mapTo(HashSet()) { it.pointId }
        return window.filterIsInstance<ControlPointEvent>().filter { it.id !in removed }
    }

    /** Points qui alimentent le calcul de la transformation active. */
    fun active(events: List<SessionEvent>): List<ControlPointEvent> = retained(currentWindow(events))

    /** Points des repères AR précédents (lignes « session précédente », hors calcul). */
    fun previous(events: List<SessionEvent>): List<ControlPointEvent> = retained(previousWindow(events))

    /**
     * Points d'une fenêtre fermée par une PERTE de suivi (v321) : ceux d'après la dernière reprise et d'avant le début de la fenêtre
     * courante. Leur drapeau AR ne vaut plus (repère ARCore décalé) : à retirer de l'écran. Vide tant que la perte n'a pas été
     * suivie d'un point repris ; les points d'avant une reprise ne sont pas concernés (leurs ancres n'existent plus).
     */
    fun closedByLoss(events: List<SessionEvent>): List<ControlPointEvent> {
        val resume = events.indexOfLast { it is TimeBaseAdded } + 1
        val start = windowStart(events)
        return if (start <= resume) emptyList() else retained(events.subList(resume, start))
    }

    /** Ids à marquer retirés : « Nouveau calibrage » vide tout, « Nouveau recalage » les relocalisations seules. */
    fun idsToClear(events: List<SessionEvent>, relocalizationsOnly: Boolean): List<String> =
        active(events).filter { !relocalizationsOnly || it.kind == "RELOCALIZATION" }.map { it.id }
}
