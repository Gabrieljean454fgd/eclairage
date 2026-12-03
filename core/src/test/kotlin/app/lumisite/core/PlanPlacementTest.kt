package app.lumisite.core

import app.lumisite.core.geo.Enu
import app.lumisite.core.map.PlanPlacement
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/** Plan PDF importé : A3 (420 × 297 mm) au 1/100 = 42 × 29,7 m (plan d'intérieur du Mas, Serrabone, 02/12). */
class PlanPlacementTest {
    private val a3 = PlanPlacement(420.0, 297.0, 100.0)
    private fun near(a: Double, b: Double, eps: Double = 1e-6) = assertTrue(abs(a - b) < eps, "$a ≠ $b")

    @Test fun a3At1To100Is42By29Metres() {
        near(a3.widthM, 42.0); near(a3.heightM, 29.7)
        val c = a3.corners()
        near(c[0].e, -21.0); near(c[0].n, 14.85)   // haut gauche
        near(c[2].e, 21.0); near(c[2].n, -14.85)   // bas droit
    }

    @Test fun rotationTurnsCounterClockwise() {
        val p = a3.copy(rotationDeg = 90.0)
        val tr = p.corners()[1]                      // haut droit : (21 ; 14,85) tourné de 90° → (−14,85 ; 21)
        near(tr.e, -14.85); near(tr.n, 21.0)
    }

    @Test fun pageAndEnuRoundTrip() {
        val p = PlanPlacement(420.0, 297.0, 100.0, 12.3, -4.5, 33.0)
        val e = p.pageToEnu(100.0, 200.0)
        val (x, y) = p.enuToPage(e.e, e.n)
        near(x, 100.0, 1e-9); near(y, 200.0, 1e-9)
    }

    @Test fun twoPointsFixScaleRotationAndPosition() {
        val truth = PlanPlacement(420.0, 297.0, 100.0, 5.0, 7.0, 20.0)
        val a = 60.0 to 80.0; val b = 350.0 to 240.0
        val fit = PlanPlacement.fromTwoPoints(420.0, 297.0, a, b, truth.pageToEnu(a.first, a.second), truth.pageToEnu(b.first, b.second))
        assertNotNull(fit)
        near(fit.scaleN, 100.0, 1e-6); near(fit.rotationDeg, 20.0, 1e-6); near(fit.centerE, 5.0, 1e-6); near(fit.centerN, 7.0, 1e-6)
    }

    @Test fun twoCoincidentPointsAreRefused() {
        assertEquals(null, PlanPlacement.fromTwoPoints(420.0, 297.0, 10.0 to 10.0, 10.0 to 10.5, Enu(0.0, 0.0), Enu(1.0, 1.0)))
    }

    /** Plan du Mas (Serrabone) calé sur l'IGN : posé à sa place près du site, ignoré depuis un site éloigné (bureau à Toulouse). */
    @Test fun georeferencedPlanIsPlacedOnlyNearItsSite() {
        val near = PlanPlacement.georeferenced(420.0, 297.0, 100.0, 20.7, Enu(29.9, -18.1))
        assertNotNull(near)
        near(near.centerE, 29.9); near(near.centerN, -18.1); near(near.rotationDeg, 20.7); near(near.widthM, 42.0)
        assertEquals(null, PlanPlacement.georeferenced(420.0, 297.0, 100.0, 20.7, Enu(-95_000.0, 110_000.0)))
    }

    @Test fun movedAndRotatedStayInRange() {
        val p = a3.moved(1.0, -2.0).rotated(190.0)
        near(p.centerE, 1.0); near(p.centerN, -2.0)
        assertTrue(p.rotationDeg in -180.0..180.0, "${p.rotationDeg}")
    }

    @Test fun replacingBySameFormatKeepsPlacementOtherwiseCentredAt1To100() {
        val placed = PlanPlacement(420.0, 297.0, 87.5, 3.2, -4.1, 12.0)
        val r1 = PlanPlacement.forReplacement(placed, 420.8, 296.3)   // R+1 : même A3 à 1 mm près
        assertEquals(87.5, r1.scaleN); near(r1.centerE, 3.2); near(r1.centerN, -4.1); near(r1.rotationDeg, 12.0)
        near(r1.widthMm, 420.8); near(r1.heightMm, 296.3)
        val a4 = PlanPlacement.forReplacement(placed, 297.0, 210.0)
        assertEquals(PlanPlacement(297.0, 210.0, 100.0, 0.0, 0.0, 0.0), a4)
        assertEquals(100.0, PlanPlacement.forReplacement(placed, 421.5, 297.0).scaleN)   // 1,5 mm d'écart : autre format
        assertEquals(PlanPlacement(420.0, 297.0), PlanPlacement.forReplacement(null, 420.0, 297.0))
    }
}
