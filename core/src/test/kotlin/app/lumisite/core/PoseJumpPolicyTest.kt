package app.lumisite.core

import app.lumisite.core.compute.PoseJumpPolicy
import app.lumisite.core.compute.PoseJumpPolicy.Action
import app.lumisite.core.geo.Similarity2D
import app.lumisite.core.geo.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals

/** Fixtures SYNTHÉTIQUES (ordres de grandeur mesurés le 14/12, aucune coordonnée de chantier). */
class PoseJumpPolicyTest {
    private val s = 1_000_000_000L

    @Test fun bigNetIsolatedJumpsAreCarried() {
        assertEquals(Action.CARRY, PoseJumpPolicy.decide(5.4, null, calibrated = true, afterInterrupt = false))
        assertEquals(Action.CARRY, PoseJumpPolicy.decide(6.2, 40 * s, calibrated = true, afterInterrupt = false))
    }

    @Test fun smallAmbiguousJumpsKeepTheOldTreatment() {
        for (d in listOf(0.51, 0.94, 1.09, 1.72, 2.9))
            assertEquals(Action.FLAG_ONLY, PoseJumpPolicy.decide(d, null, calibrated = true, afterInterrupt = false), "d=$d")
    }

    @Test fun nothingIsCarriedWhenNotIsolatedUncalibratedOrAfterAnInterruption() {
        assertEquals(Action.FLAG_ONLY, PoseJumpPolicy.decide(5.4, 3 * s, calibrated = true, afterInterrupt = false))
        assertEquals(Action.FLAG_ONLY, PoseJumpPolicy.decide(5.4, null, calibrated = false, afterInterrupt = false))
        assertEquals(Action.FLAG_ONLY, PoseJumpPolicy.decide(5.4, null, calibrated = true, afterInterrupt = true))
    }

    @Test fun carriedTransformKeepsThePhoneAtTheSameSitePoint() {
        val cur = Similarity2D(1.0, Math.toRadians(35.0), 12.0, -4.0)
        val before = Vec2(1.0, 2.0); val after = Vec2(1.0 + 4.0, 2.0 - 3.0) // saut de 5 m
        val tr = PoseJumpPolicy.carried(cur, before, after)
        val want = cur.apply(before); val got = tr.apply(after)
        assertEquals(want.x, got.x, 1e-9); assertEquals(want.y, got.y, 1e-9)
        assertEquals(cur.rotationRad, tr.rotationRad, 1e-12)
        assertEquals(1.0, tr.scale, 1e-12)
    }
}
