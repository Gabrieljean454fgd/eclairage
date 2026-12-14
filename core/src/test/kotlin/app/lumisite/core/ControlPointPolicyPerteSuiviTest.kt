package app.lumisite.core

import app.lumisite.core.geo.Enu
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.LocalObservation
import app.lumisite.core.model.ReferencePoint
import app.lumisite.core.model.TrackingState
import app.lumisite.core.model.TrackingStateChanged
import app.lumisite.core.session.ControlPointPolicy
import app.lumisite.core.sync.MeshMsg
import app.lumisite.core.sync.SlaveMesh
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Retour terrain du 30/11 : repères pris avant et après une perte de suivi ARCore mélangés (résidu 5,73 m). */
class ControlPointPolicyPerteSuiviTest {
    private var seq = 0
    private fun at() = Fixtures.stamp(++seq * 1_000_000_000L)
    private fun point(id: String) = ControlPointEvent(id, at(), "CALIBRATION",
        LocalObservation(null, ReferencePoint("repère $id", Enu(seq.toDouble(), 0.0), source = "MAP_TAP")))
    private fun lost() = TrackingStateChanged("trk-$seq", at(), TrackingState.LOST, "INSUFFICIENT_FEATURES")
    private fun degraded() = TrackingStateChanged("trk-$seq", at(), TrackingState.DEGRADED, "INSUFFICIENT_FEATURES")

    @Test fun twoPointsAfterALossReplaceThePointsBefore() {
        val journal = listOf(point("cp-1"), point("cp-2"), lost(), point("cp-3"), point("cp-4"))
        assertEquals(listOf("cp-3", "cp-4"), ControlPointPolicy.active(journal).map { it.id })
        assertEquals(listOf("cp-1", "cp-2"), ControlPointPolicy.previous(journal).map { it.id })
    }

    @Test fun oneSinglePointAfterALossIsNeverMixedWithTheOldOnes() {
        // Terrain 01/12 : C03 seule revue après la perte, mélangée aux 5 anciens points → saut de 3 m.
        val journal = listOf(point("cp-1"), point("cp-2"), lost(), point("cp-3"))
        assertEquals(listOf("cp-3"), ControlPointPolicy.active(journal).map { it.id })
        assertEquals(listOf("cp-1", "cp-2"), ControlPointPolicy.previous(journal).map { it.id })
    }

    @Test fun aLossWithoutNewPointKeepsTheOldCalibration() {
        val journal = listOf(point("cp-1"), point("cp-2"), lost())
        assertEquals(listOf("cp-1", "cp-2"), ControlPointPolicy.active(journal).map { it.id })
    }

    @Test fun aDegradedTrackingDoesNotCutTheWindow() {
        val journal = listOf(point("cp-1"), degraded(), point("cp-2"), point("cp-3"))
        assertEquals(listOf("cp-1", "cp-2", "cp-3"), ControlPointPolicy.active(journal).map { it.id })
    }

    @Test fun theLastQualifyingLossWins() {
        val journal = listOf(point("cp-1"), lost(), point("cp-2"), point("cp-3"), lost(), point("cp-4"), point("cp-5"))
        assertEquals(listOf("cp-4", "cp-5"), ControlPointPolicy.active(journal).map { it.id })
    }

    @Test fun aReconnectedSlaveIsNotImmediatelySilent() {
        val s = SlaveMesh("dev", "Pixel", "tb")
        s.onConnected()
        s.onMessage(MeshMsg.Ping(1, 0), 1_000_000_000L) { 1_000_000_001L }
        s.onDisconnected()
        s.onConnected()
        assertFalse(s.masterSilent(60_000_000_000L), "après reconnexion, pas de « maître perdu » avant le premier ping")
        s.onMessage(MeshMsg.Ping(2, 0), 61_000_000_000L) { 61_000_000_001L }
        assertTrue(s.masterSilent(200_000_000_000L))
    }

    // v321 : les drapeaux des points d'une fenêtre fermée par une perte ne doivent plus rester à l'écran.
    @Test fun closedByLossListsThePointsOfTheClosedWindowOnly() {
        val journal = listOf(point("cp-1"), point("cp-2"), lost(), point("cp-3"))
        assertEquals(listOf("cp-1", "cp-2"), ControlPointPolicy.closedByLoss(journal).map { it.id })
    }

    @Test fun closedByLossIsEmptyUntilAPointIsTakenAfterTheLoss() {
        assertTrue(ControlPointPolicy.closedByLoss(listOf(point("cp-1"), lost())).isEmpty())
        assertTrue(ControlPointPolicy.closedByLoss(listOf(point("cp-1"), point("cp-2"))).isEmpty())
    }

    @Test fun closedByLossIgnoresPointsBeforeAResumeAndRemovedOnes() {
        val resume = app.lumisite.core.model.TimeBaseAdded("tb-$seq", at(), Fixtures.timeBase, "session resumed")
        val journal = listOf(point("cp-0"), resume, point("cp-1"), point("cp-2"),
            app.lumisite.core.model.ControlPointRemoved("rm-1", at(), "cp-2"), lost(), point("cp-3"))
        assertEquals(listOf("cp-1"), ControlPointPolicy.closedByLoss(journal).map { it.id })
    }
}
