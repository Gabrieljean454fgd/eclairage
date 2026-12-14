package app.lumisite.core

import app.lumisite.core.compute.TargetRefix
import app.lumisite.core.geo.Enu
import app.lumisite.core.geo.Vec2
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.ControlPointRemoved
import app.lumisite.core.model.LocalObservation
import app.lumisite.core.model.ReferencePoint
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.session.ControlPointPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Coordonnées SYNTHÉTIQUES uniquement. */
class TargetRefixTest {
    private val seen = Vec2(2.0, -3.0)

    @Test fun pointJustValidatedOnTheTargetIsNotReplacedEvenWithBigDeviation() {
        // Terrain 14/12 : écart de 0,5 à 1,3 m entre l'ancien calage et la cible, mais le point vient d'être pris SUR la cible.
        for (dev in listOf(0.5, 0.9, 1.3))
            assertFalse(TargetRefix.shouldReplace(listOf(Vec2(2.05, -3.02)), seen, dev, forced = false), "dev=$dev")
    }

    @Test fun frameThatMovedIsReplaced() {
        // Repère AR bougé : le point enregistré est à 1,4 m du centre vu.
        assertTrue(TargetRefix.shouldReplace(listOf(Vec2(3.4, -3.0)), seen, 1.4, forced = false))
    }

    @Test fun justOverTheToleranceIsReplacedJustUnderIsKept() {
        assertFalse(TargetRefix.shouldReplace(listOf(Vec2(2.24, -3.0)), seen, 0.6, forced = false))
        assertTrue(TargetRefix.shouldReplace(listOf(Vec2(2.26, -3.0)), seen, 0.6, forced = false))
    }

    @Test fun afterALossTheTargetIsAuthoritative() {
        assertTrue(TargetRefix.shouldReplace(listOf(Vec2(2.0, -3.0)), seen, 0.6, forced = true))
    }

    @Test fun noExistingPointOfTheTargetMeansReplace() {
        assertTrue(TargetRefix.shouldReplace(emptyList(), seen, 0.6, forced = false))
    }

    @Test fun anyActivePointCloseEnoughKeepsIt() {
        assertFalse(TargetRefix.shouldReplace(listOf(Vec2(9.0, 9.0), Vec2(2.1, -3.1)), seen, 0.8, forced = false))
    }

    @Test fun fourValidationsOnFourTargetsGiveFourCalibrationsWithoutRemoval() {
        // Simule SessionController : validation d'un point sur une cible, puis revue de cette cible avec un écart > 0,25 m.
        var seq = 0
        val journal = ArrayList<SessionEvent>()
        val centres = listOf(Vec2(0.0, 0.0), Vec2(4.0, 0.5), Vec2(8.0, 1.0), Vec2(12.0, -0.5))
        centres.forEachIndexed { i, c ->
            val id = "cp-$i"
            journal += ControlPointEvent(id, Fixtures.stamp(++seq * 1_000_000_000L), "CALIBRATION",
                LocalObservation(null, ReferencePoint("cible $i", Enu(c.x, c.y), source = "TARGET")), aimSource = "TARGET:C0$i")
            val existing = ControlPointPolicy.active(journal).filter { it.aimSource == "TARGET:C0$i" }.map { c }
            if (TargetRefix.shouldReplace(existing, Vec2(c.x + 0.02, c.y), devM = 0.5 + i * 0.3, forced = false))
                journal += ControlPointRemoved("rm-$i", Fixtures.stamp(++seq * 1_000_000_000L), id)
        }
        assertEquals(4, ControlPointPolicy.active(journal).count { it.kind == "CALIBRATION" })
        assertTrue(journal.none { it is ControlPointRemoved })
    }
}
