package app.lumisite.core

import app.lumisite.core.geo.Angles
import app.lumisite.core.geo.Vec2
import app.lumisite.core.position.ControlPoint
import app.lumisite.core.position.FrameYaw
import app.lumisite.core.position.FrameYawWindow
import app.lumisite.core.position.GyroHeading
import app.lumisite.core.position.Orientation
import kotlin.math.cos
import kotlin.math.sin
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class FrameYawTest {
    private fun q(axis: Int, deg: Double): DoubleArray {
        val h = Math.toRadians(deg) / 2
        return DoubleArray(4).also { it[axis] = sin(h); it[3] = cos(h) }
    }

    private fun mul(a: DoubleArray, b: DoubleArray) = doubleArrayOf(
        a[3] * b[0] + a[0] * b[3] + a[1] * b[2] - a[2] * b[1],
        a[3] * b[1] - a[0] * b[2] + a[1] * b[3] + a[2] * b[0],
        a[3] * b[2] + a[0] * b[1] - a[1] * b[0] + a[2] * b[3],
        a[3] * b[3] - a[0] * b[0] - a[1] * b[1] - a[2] * b[2],
    )

    /** Appareil tourné de [deviceDeg] et incliné ; ARCore a un monde tourné de [frameDeg] par rapport aux capteurs. */
    private fun sample(frameDeg: Double, deviceDeg: Double, pitchDeg: Double): FrameYaw.Sample {
        val game = mul(q(2, deviceDeg), q(0, pitchDeg))
        // monde capteurs (z haut) → plan AR (rotation frameDeg autour de la verticale) → monde ARCore (y haut)
        val ar = mul(q(0, -90.0), mul(q(2, frameDeg), game))
        return FrameYaw.measure(ar, game)
    }

    @Test fun thetaIsTheFrameRotationWhateverTheDeviceAttitude() {
        for (frame in listOf(-147.0, -35.0, 0.0, 52.0, 111.0))
            for (device in listOf(0.0, 90.0, -170.0))
                for (pitch in listOf(5.0, 80.0, 170.0)) {
                    val s = sample(frame, device, pitch)
                    assertEquals(0.0, Math.toDegrees(Angles.wrapPi(s.thetaRad - Math.toRadians(frame))), 1e-6)
                    assertEquals(0.0, Math.toDegrees(s.tiltRad), 1e-3)
                }
    }

    private fun fill(w: FrameYawWindow, fromNs: Long, deg: (Int) -> Double): Long {
        var t = fromNs
        for (i in 0 until 30) { t = fromNs + i * 66_000_000L; w.add(t, FrameYaw.Sample(Math.toRadians(deg(i)), 0.0)) }
        return t
    }

    @Test fun aStableWindowGivesTheMedianAndAMovingOneNothing() {
        val w = FrameYawWindow()
        val end = fill(w, 0L) { 179.5 + (it % 3) * 0.5 }
        assertEquals(180.0, Math.abs(Math.toDegrees(assertNotNull(w.stable(end)))), 0.01)
        w.clear()
        assertNull(w.stable(fill(w, 0L) { it * 1.0 }))
    }

    @Test fun tooFewOrTooOldSamplesGiveNothing() {
        val w = FrameYawWindow()
        w.add(0L, FrameYaw.Sample(0.0, 0.0))
        assertNull(w.stable(0L))
        val end = fill(w, 1_000_000_000L) { 0.0 }
        assertNull(w.stable(end + 10_000_000_000L))
    }

    @Test fun aTiltedMeasureIsIgnored() {
        val w = FrameYawWindow()
        for (i in 0 until 30) w.add(i * 66_000_000L, FrameYaw.Sample(1.0, Math.toRadians(20.0)))
        assertNull(w.stable(29 * 66_000_000L))
    }

    @Test fun afterALossTheRotationFollowsTheFrame() {
        val g = GyroHeading()
        assertNull(g.observe("cal-1", Math.toRadians(115.0), Math.toRadians(-30.0), 0L))
        // ARCore revient avec son repère tourné de -88° : le calage doit tourner de +88°.
        val r = assertNotNull(g.rotationFor(Math.toRadians(-118.0), 60_000_000_000L))
        assertEquals(-157.0, Math.toDegrees(r), 1e-6)
    }

    @Test fun theReferenceExpiresAndIsForgottenWhenSensorsStop() {
        val g = GyroHeading()
        g.observe("cal-1", 0.0, 0.0, 0L)
        assertNull(g.rotationFor(0.0, 6L * 60 * 1_000_000_000))
        g.observe("cal-1", 0.0, 0.0, 0L)
        g.invalidate()
        assertNull(g.rotationFor(0.0, 1L))
    }

    @Test fun slowDriftIsFollowedButASuddenRotationIsReported() {
        val g = GyroHeading()
        g.observe("cal-1", 0.0, 0.0, 0L)
        for (i in 1..30) assertNull(g.observe("cal-1", 0.0, Math.toRadians(i * 0.5), i * 1_000_000_000L))
        val gap = assertNotNull(g.observe("cal-1", 0.0, Math.toRadians(-23.0), 31_000_000_000L))
        assertEquals(-38.0, Math.toDegrees(gap), 1e-6)
        // psi n'a pas absorbé le saut ; un nouveau calage la remplace sans alerte.
        assertEquals(-15.0 + 30.0, Math.toDegrees(assertNotNull(g.rotationFor(0.0, 31_000_000_000L))), 1e-6)
        assertNull(g.observe("rel-2", Math.toRadians(38.0), Math.toRadians(-23.0), 32_000_000_000L))
    }

    private fun point(e: Double, rot: Double? = null) = ControlPoint("p$e", 0L, Vec2(e, 0.0), Vec2(e, 0.0), true, rot)

    @Test fun twoClosePointsDoNotGiveTheOrientation() {
        assertTrue(Orientation.unknown(listOf(point(0.0))))
        assertTrue(Orientation.unknown(listOf(point(0.0), point(1.5))))
        assertFalse(Orientation.unknown(listOf(point(0.0), point(2.5))))
        assertFalse(Orientation.unknown(listOf(point(0.0, 0.3))))
        assertFalse(Orientation.unknown(emptyList()))
    }
}
