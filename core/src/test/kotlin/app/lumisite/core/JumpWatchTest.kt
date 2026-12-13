package app.lumisite.core

import app.lumisite.core.compute.JumpWatch
import app.lumisite.core.compute.PoseJump
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class JumpWatchTest {
    private val frame = 33_000_000L

    private fun run(xs: List<Double>): List<Double> {
        val w = JumpWatch()
        return xs.mapIndexedNotNull { i, x -> w.add(1_000L + i * frame, listOf(x, 0.0, 0.0))?.distanceM }
    }

    @Test
    fun `la marche normale ne declenche rien`() {
        assertEquals(emptyList(), run(List(60) { it * 0.05 })) // 1,5 m/s
    }

    @Test
    fun `un saut de 80 cm entre deux images est vu une seule fois`() {
        assertFalse(PoseJump.isPoseJump(frame, 0.45))
        assertEquals(1, run(List(20) { 0.0 } + List(20) { 0.8 }).size)
    }

    @Test
    fun `un petit ajustement de 30 cm reste ignore`() {
        assertEquals(emptyList(), run(List(20) { 0.0 } + List(20) { 0.3 }))
    }
}
