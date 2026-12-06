package app.lumisite.core

import app.lumisite.core.compute.PoseJump
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Bornes du seuil de saut de pose AR (correctif B, etape-3-grokbot-ar-suivi).
 * Ne pas relâcher les assertions : 0,50 m n'est pas un saut, 0,51 m si peut l'être, un trou > 0,5 s ne l'est jamais.
 */
class PoseJumpTest {
    private val maxDt = PoseJump.MAX_DT_NS
    private val jumpM = PoseJump.FRAME_JUMP_M
    private val minSpeed = PoseJump.MIN_SPEED_M_S

    @Test fun halfMetreExactlyIsNotAJump() {
        // 0,50 m, même à 30 images/s (vitesse >> 5 m/s) : le seuil est strictement supérieur à 0,50 m.
        assertFalse(PoseJump.isPoseJump(33_000_000L, 0.50))
        assertFalse(PoseJump.isPoseJump(33_000_000L, jumpM))
    }

    @Test fun fiftyOneCentimetresAtHighFrameRateIsAJump() {
        // 0,51 m en 33 ms ≈ 15,5 m/s.
        assertTrue(PoseJump.isPoseJump(33_000_000L, 0.51))
    }

    @Test fun fiftyOneCentimetresSlowerThanFiveMetresPerSecondIsNotAJump() {
        // 0,51 m en 200 ms = 2,55 m/s.
        assertFalse(PoseJump.isPoseJump(200_000_000L, 0.51))
    }

    @Test fun speedBoundaryIsStrictlyGreaterThanFiveMetresPerSecond() {
        val distance = 1.0
        val dtAtFive = (distance / minSpeed * 1e9).toLong() // 200_000_000 ns
        assertFalse(PoseJump.isPoseJump(dtAtFive, distance))
        assertTrue(PoseJump.isPoseJump(dtAtFive - 1, distance))
    }

    @Test fun gapLongerThanHalfASecondIsNeverAJump() {
        assertFalse(PoseJump.isPoseJump(maxDt + 1, 10.0))
        assertFalse(PoseJump.isPoseJump(1_000_000_000L, 10.0))
    }

    @Test fun halfSecondExactlyCanBeAJumpIfFastEnough() {
        // À dt = 0,5 s il faudrait plus de 2,5 m pour dépasser 5 m/s, et plus de 0,50 m.
        assertFalse(PoseJump.isPoseJump(maxDt, 2.50))
        assertTrue(PoseJump.isPoseJump(maxDt, 2.51))
    }

    @Test fun zeroOrNegativeDtIsNotAJump() {
        assertFalse(PoseJump.isPoseJump(0L, 1.0))
        assertFalse(PoseJump.isPoseJump(-1L, 1.0))
    }
}
