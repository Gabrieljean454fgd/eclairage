package app.lumisite.core

import app.lumisite.core.geo.Enu
import app.lumisite.core.map.PlanPlacement
import app.lumisite.core.map.PlanTwoPointCalibration
import app.lumisite.core.map.PlanTwoPointCalibration.Outcome
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class PlanTwoPointCalibrationTest {
    private fun near(a: Double, b: Double, eps: Double = 1e-6) = assertTrue(abs(a - b) < eps, "$a ≠ $b")

    /** Plan importé au 1/100 non tourné au centre ; la vérité est au 1/50, tournée de 30°, décalée. */
    @Test fun fourTapsGiveTheTruePlacement() {
        val current = PlanPlacement(420.0, 297.0, 100.0)
        val truth = PlanPlacement(420.0, 297.0, 50.0, 8.0, -3.0, 30.0)
        val a = 60.0 to 80.0; val b = 350.0 to 240.0
        var c = PlanTwoPointCalibration()
        assertEquals(0, c.step); assertTrue(c.picksOnPlan)
        c = assertIs<Outcome.Next>(c.tap(current.pageToEnu(a.first, a.second), current)).calib
        assertEquals(1, c.step); assertTrue(!c.picksOnPlan)
        c = assertIs<Outcome.Next>(c.tap(truth.pageToEnu(a.first, a.second), current)).calib
        c = assertIs<Outcome.Next>(c.tap(current.pageToEnu(b.first, b.second), current)).calib
        assertEquals(3, c.step)
        val fit = assertIs<Outcome.Done>(c.tap(truth.pageToEnu(b.first, b.second), current)).placement
        near(fit.scaleN, 50.0); near(fit.rotationDeg, 30.0); near(fit.centerE, 8.0); near(fit.centerN, -3.0)
    }

    @Test fun rejectsTapsOutsideThePageAndTooClosePoints() {
        val current = PlanPlacement(420.0, 297.0, 100.0)
        val c0 = PlanTwoPointCalibration()
        assertIs<Outcome.Rejected>(c0.tap(Enu(30.0, 0.0), current))          // page = 42 m de large → x = 30 m est dehors
        val c2 = PlanTwoPointCalibration(pageA = 100.0 to 100.0, targetA = Enu(1.0, 1.0))
        assertIs<Outcome.Rejected>(c2.tap(current.pageToEnu(102.0, 101.0), current))
        val c3 = c2.copy(pageB = 300.0 to 200.0)
        assertIs<Outcome.Rejected>(c3.tap(Enu(1.2, 1.1), current))
        assertEquals(3, c3.step)
    }
}
