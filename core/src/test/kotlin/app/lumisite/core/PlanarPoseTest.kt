package app.lumisite.core

import app.lumisite.core.compute.PlanarPose
import app.lumisite.core.compute.V3
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Position d'une cible par le calcul (04/12) : exactitude sans bruit, précision attendue avec une lecture à ±0,5 et ±1 pixel. */
class PlanarPoseTest {
    /** Caméra 1920 × 1080 d'un téléphone (focale ≈ 1450 px). */
    private val k = PlanarPose.Intrinsics(1450.0, 1450.0, 960.0, 540.0)
    private val sheet = PlanarPose.Sheet.qrPoints

    private fun rotX(a: Double, v: V3) = V3(v.x, cos(a) * v.y - sin(a) * v.z, sin(a) * v.y + cos(a) * v.z)
    private fun rotY(a: Double, v: V3) = V3(cos(a) * v.x + sin(a) * v.z, v.y, -sin(a) * v.x + cos(a) * v.z)
    private fun rotZ(a: Double, v: V3) = V3(cos(a) * v.x - sin(a) * v.y, sin(a) * v.x + cos(a) * v.y, v.z)
    /** Axes de la feuille devant la caméra : lacet, tangage, roulis (radians). */
    private fun axes(yaw: Double, pitch: Double, roll: Double): Pair<V3, V3> {
        fun r(v: V3) = rotY(yaw, rotX(pitch, rotZ(roll, v)))
        return r(V3(1.0, 0.0, 0.0)) to r(V3(0.0, 1.0, 0.0))
    }

    private fun project(center: V3, ax: Pair<V3, V3>, noisePx: Double = 0.0, rnd: Random? = null): List<Pair<Double, Double>> = sheet.map { (x, y) ->
        val p = center + ax.first * x + ax.second * y
        val du = if (rnd != null) (rnd.nextDouble() * 2 - 1) * noisePx else 0.0
        val dv = if (rnd != null) (rnd.nextDouble() * 2 - 1) * noisePx else 0.0
        (k.fx * p.x / p.z + k.cx + du) to (k.fy * p.y / p.z + k.cy + dv)
    }

    @Test fun sheetPointsAreTheFinderAndAlignmentCentres() {
        // QR de 100 mm, 25 modules de 4 mm : motifs de repérage à 36 mm du centre, motif d'alignement à 24 mm
        fun near(a: Pair<Double, Double>, x: Double, y: Double) = assertTrue(kotlin.math.abs(a.first - x) < 1e-12 && kotlin.math.abs(a.second - y) < 1e-12, "$a")
        near(sheet[0], -0.036, 0.036)    // bas-gauche
        near(sheet[1], -0.036, -0.036)   // haut-gauche
        near(sheet[2], 0.036, -0.036)    // haut-droite
        near(sheet[3], 0.024, 0.024)     // alignement
    }

    @Test fun exactPoseIsRecovered() {
        val center = V3(0.20, -0.10, 1.50)
        val ax = axes(Math.toRadians(25.0), Math.toRadians(-15.0), Math.toRadians(5.0))
        val p = assertNotNull(PlanarPose.solve(sheet, project(center, ax), k))
        assertTrue(p.center.distanceTo(center) < 1e-6, "centre ${p.center}")
        assertTrue(p.xAxis.distanceTo(ax.first) < 1e-6 && p.yAxis.distanceTo(ax.second) < 1e-6)
        assertTrue(p.reprojectionPx < 1e-6)
        assertEquals(center.norm(), p.distanceM, 1e-6)
    }

    @Test fun frontalTargetFromOneToThreeMetres() {
        for (d in listOf(1.0, 2.0, 3.0)) {
            val center = V3(0.0, 0.0, d)
            val p = assertNotNull(PlanarPose.solve(sheet, project(center, axes(0.0, 0.0, 0.0)), k))
            assertTrue(p.center.distanceTo(center) < 1e-6, "à $d m : ${p.center}")
            assertTrue(p.normal.distanceTo(V3(0.0, 0.0, 1.0)) < 1e-6)
        }
    }

    /** Écart moyen (m) du centre calculé, sur 300 lectures bruitées de la cible vue de trois quarts à [d] mètres. */
    private fun meanError(d: Double, noisePx: Double): Double {
        val rnd = Random(20261204)
        val center = V3(0.15, 0.05, d)
        val ax = axes(Math.toRadians(20.0), Math.toRadians(10.0), Math.toRadians(3.0))
        var sum = 0.0; var n = 0
        repeat(300) {
            PlanarPose.solve(sheet, project(center, ax, noisePx, rnd), k)?.let { sum += it.center.distanceTo(center); n++ }
        }
        assertEquals(300, n)
        return sum / n
    }

    @Test fun expectedAccuracyWithHalfAPixelOfNoise() {
        // Lecture des centres à ±0,5 px en pleine résolution : le centimètre à 1 m, quelques centimètres à 2 et 3 m.
        val e1 = meanError(1.0, 0.5); val e2 = meanError(2.0, 0.5); val e3 = meanError(3.0, 0.5)
        assertTrue(e1 < 0.015, "1 m : $e1"); assertTrue(e2 < 0.05, "2 m : $e2"); assertTrue(e3 < 0.10, "3 m : $e3")
        assertTrue(e1 < e2 && e2 < e3)
    }

    @Test fun expectedAccuracyWithOnePixelOfNoise() {
        // QR lu en demi-résolution (±1 px en pleine résolution) : encore sous 3 cm à 1 m et sous 10 cm à 2 m.
        val e1 = meanError(1.0, 1.0); val e2 = meanError(2.0, 1.0)
        assertTrue(e1 < 0.03, "1 m : $e1"); assertTrue(e2 < 0.10, "2 m : $e2")
    }

    @Test fun impossibleCasesGiveNull() {
        val img = project(V3(0.0, 0.0, 1.0), axes(0.0, 0.0, 0.0))
        assertNull(PlanarPose.solve(sheet.take(3), img.take(3), k))                       // moins de quatre points
        assertNull(PlanarPose.solve(sheet, img.take(3), k))                               // listes de tailles différentes
        val line = listOf(-0.03 to 0.0, -0.01 to 0.0, 0.01 to 0.0, 0.03 to 0.0)           // points alignés
        assertNull(PlanarPose.solve(line, line.map { (x, _) -> (k.fx * x + k.cx) to k.cy }, k))
        assertNull(PlanarPose.solve(List(4) { 0.0 to 0.0 }, img, k))                      // points confondus
    }

    @Test fun imageFrameToArCameraFrame() {
        // image : y vers le bas, z vers l'avant ; caméra ARCore : y vers le haut, regard vers −z
        assertEquals(V3(0.2, 0.1, -1.5), PlanarPose.toArCamera(V3(0.2, -0.1, 1.5)))
    }
}
