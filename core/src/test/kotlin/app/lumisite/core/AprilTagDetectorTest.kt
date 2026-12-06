package app.lumisite.core

import app.lumisite.core.compute.AprilTagDetector
import app.lumisite.core.compute.PlanarPose
import app.lumisite.core.compute.Tag36h11
import app.lumisite.core.compute.V3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Lecture des cibles AprilTag (06/12) sur des images de synthèse : une feuille A4 (cadre noir de 144 mm, cases de 18 mm) posée
 * devant une caméra de téléphone, avec grain, flou et éclairage inégal. On connaît la vraie position : on mesure l'écart.
 */
class AprilTagDetectorTest {
    private val side = 0.144
    private val cell = side / Tag36h11.BORDER_CELLS

    private fun rotX(a: Double, v: V3) = V3(v.x, cos(a) * v.y - sin(a) * v.z, sin(a) * v.y + cos(a) * v.z)
    private fun rotY(a: Double, v: V3) = V3(cos(a) * v.x + sin(a) * v.z, v.y, -sin(a) * v.x + cos(a) * v.z)
    private fun rotZ(a: Double, v: V3) = V3(cos(a) * v.x - sin(a) * v.y, sin(a) * v.x + cos(a) * v.y, v.z)

    /** Une feuille dans la scène : cible [id], centre [t] (m, repère image), tournée de [roll] dans son plan puis penchée ([pitch], [yaw]). */
    private class Sheet(val id: Int, val t: V3, val x: V3, val y: V3) { val n: V3 = x cross y }

    private fun sheet(id: Int, t: V3, roll: Double = 0.0, pitch: Double = 0.0, yaw: Double = 0.0): Sheet {
        fun r(v: V3) = rotY(yaw, rotX(pitch, rotZ(roll, v)))
        return Sheet(id, t, r(V3(1.0, 0.0, 0.0)), r(V3(0.0, 1.0, 0.0)))
    }

    /** Teinte (0 à 255) d'un point de la feuille, en cases depuis le centre ; null hors de la feuille (anneau blanc de 1,3 case). */
    private fun shade(id: Int, u: Double, v: Double): Double? {
        val half = Tag36h11.BORDER_CELLS / 2.0
        if (abs(u) > half + 1.3 || abs(v) > half + 1.3) return null
        if (abs(u) > half || abs(v) > half) return 235.0
        return if (Tag36h11.white(id, floor(u + half).toInt().coerceIn(0, 7), floor(v + half).toInt().coerceIn(0, 7))) 235.0 else 25.0
    }

    /** Image de la scène : 3 × 3 rayons par pixel, fond gris, éclairage qui varie de [light] d'un bord à l'autre, [blur] passes de flou, grain. */
    private fun render(k: PlanarPose.Intrinsics, w: Int, h: Int, sheets: List<Sheet>, noise: Double = 3.0, blur: Int = 1, light: Double = 0.25, seed: Int = 1): AprilTagDetector.Gray {
        var img = DoubleArray(w * h)
        for (py in 0 until h) for (px in 0 until w) {
            var sum = 0.0
            for (sj in 0 until 3) for (si in 0 until 3) {
                val d = V3((px + (si + 0.5) / 3 - 0.5 - k.cx) / k.fx, (py + (sj + 0.5) / 3 - 0.5 - k.cy) / k.fy, 1.0)
                var c = 110.0
                for (s in sheets) {
                    val den = d dot s.n
                    if (abs(den) < 1e-9) continue
                    val lam = (s.t dot s.n) / den
                    if (lam <= 0) continue
                    val p = d * lam - s.t
                    shade(s.id, (p dot s.x) / cell, (p dot s.y) / cell)?.let { c = it }
                }
                sum += c
            }
            img[py * w + px] = sum / 9 * (1 - light / 2 + light * px / w)
        }
        repeat(blur) {
            val out = DoubleArray(w * h)
            for (y in 0 until h) for (x in 0 until w) {
                var s = 0.0; var n = 0
                for (j in -1..1) for (i in -1..1) { val xx = x + i; val yy = y + j; if (xx in 0 until w && yy in 0 until h) { s += img[yy * w + xx]; n++ } }
                out[y * w + x] = s / n
            }
            img = out
        }
        val rnd = java.util.Random(seed.toLong())
        return AprilTagDetector.Gray(w, h, ByteArray(w * h) { (img[it] + rnd.nextGaussian() * noise).coerceIn(0.0, 255.0).toInt().toByte() })
    }

    private fun trueCorners(k: PlanarPose.Intrinsics, s: Sheet): List<Pair<Double, Double>> =
        AprilTagDetector.sheetCorners(side).map { (a, b) -> val p = s.t + s.x * a + s.y * b; k.fx * p.x / p.z + k.cx to k.fy * p.y / p.z + k.cy }

    private val vga = PlanarPose.Intrinsics(500.0, 500.0, 320.0, 240.0)
    private val hd = PlanarPose.Intrinsics(1450.0, 1450.0, 960.0, 540.0)

    @Test fun readsATagSeenFromTheFrontToAThirdOfAPixel() {
        val s = sheet(7, V3(0.02, -0.01, 0.8))
        val d = AprilTagDetector.detect(render(vga, 640, 480, listOf(s))).single()
        assertEquals(7, d.id); assertEquals(0, d.hamming)
        val rms = AprilTagDetector.cornerRms(d.corners, trueCorners(vga, s))
        assertTrue(rms < 0.35, "coins à $rms px")
    }

    @Test fun cornersFollowTheTagWhateverItsRotation() {
        for ((i, roll) in listOf(0.0, PI / 2, PI, -PI / 2, 0.6).withIndex()) {
            val s = sheet(20 + i, V3(-0.05, 0.03, 1.0), roll = roll, pitch = 0.3, yaw = -0.4)
            val d = AprilTagDetector.detect(render(vga, 640, 480, listOf(s))).single()
            assertEquals(20 + i, d.id, "rotation $roll")
            val rms = AprilTagDetector.cornerRms(d.corners, trueCorners(vga, s))
            assertTrue(rms < 0.4, "rotation $roll : coins à $rms px (ordre des coins ?)")
        }
    }

    @Test fun readsAnObliqueTagAtThreeMetresAndLocatesItWithinTwoCentimetres() {
        val s = sheet(42, V3(0.6, -0.3, 3.0), roll = 0.2, pitch = -0.5, yaw = 0.7)
        val d = AprilTagDetector.detect(render(hd, 1920, 1080, listOf(s))).single()
        assertEquals(42, d.id)
        val pose = assertNotNull(PlanarPose.choose(PlanarPose.solveBoth(AprilTagDetector.sheetCorners(side), d.corners, hd), null)).pose
        assertTrue(pose.center.distanceTo(s.t) < 0.02, "centre à ${pose.center.distanceTo(s.t)} m")
        assertTrue((pose.normal dot s.n) > 0.98, "normale à ${Math.toDegrees(kotlin.math.acos((pose.normal dot s.n).coerceIn(-1.0, 1.0)))}°")
    }

    @Test fun readsAnA4TagAtSixMetres() {
        // À 6 m, une case de 18 mm fait 4,3 pixels : hors de portée du QR (case de 4 mm = 1 pixel).
        val s = sheet(3, V3(-1.0, 0.4, 6.0), yaw = 0.35)
        val d = AprilTagDetector.detect(render(hd, 1920, 1080, listOf(s), noise = 4.0)).single()
        assertEquals(3, d.id)
        assertTrue(AprilTagDetector.cornerRms(d.corners, trueCorners(hd, s)) < 0.6)
    }

    @Test fun readsSeveralTagsInOneImage() {
        val sheets = listOf(sheet(1, V3(-0.5, 0.0, 2.0), yaw = 0.3), sheet(2, V3(0.5, 0.1, 2.5), roll = 1.0), sheet(99, V3(0.0, -0.4, 1.8), pitch = 0.4))
        val ids = AprilTagDetector.detect(render(hd, 1920, 1080, sheets)).map { it.id }.sorted()
        assertEquals(listOf(1, 2, 99), ids)
    }

    @Test fun findsNothingWithoutATag() {
        val rnd = Random(5)
        val noiseOnly = AprilTagDetector.Gray(640, 480, ByteArray(640 * 480) { rnd.nextInt(256).toByte() })
        assertTrue(AprilTagDetector.detect(noiseOnly).isEmpty())
        // Un carré noir sans code (cadre de tableau, prise) n'est pas une cible.
        val square = ByteArray(640 * 480) { val x = it % 640; val y = it / 640; (if (x in 200..360 && y in 150..310) 20 else 220).toByte() }
        assertTrue(AprilTagDetector.detect(AprilTagDetector.Gray(640, 480, square)).isEmpty())
        assertTrue(AprilTagDetector.detect(AprilTagDetector.Gray(640, 480, ByteArray(640 * 480) { 128.toByte() })).isEmpty())
    }

    @Test fun readsATagInPoorLight() {
        // Faible contraste (noir 25 → blanc 235 ramenés à un tiers), fort grain, éclairage très inégal.
        val s = sheet(11, V3(0.1, 0.0, 1.5), pitch = 0.3, yaw = -0.3)
        val g = render(vga, 640, 480, listOf(s), noise = 0.0, light = 0.6)
        val rnd = java.util.Random(9)
        val dim = AprilTagDetector.Gray(640, 480, ByteArray(640 * 480) { ((g.at(it % 640, it / 640)) / 3.0 + 20 + rnd.nextGaussian() * 3).coerceIn(0.0, 255.0).toInt().toByte() })
        assertEquals(listOf(11), AprilTagDetector.detect(dim).map { it.id })
    }

    private class Ambiguity(val rightWithUp: Int, val rightWithout: Int, val lateral: List<Double>, val range: List<Double>)

    /** Cible sur un mur entre [near] et [far] m, coins lus à ±0,3 px (précision mesurée plus haut), caméra levée de [lift] radians vers la cible. */
    private fun ambiguity(lift: Double, near: Double, far: Double, runs: Int = 200): Ambiguity {
        val k = hd
        val obj = AprilTagDetector.sheetCorners(side)
        val up = rotX(lift, V3(0.0, -1.0, 0.0))   // repère image : y vers le bas
        val rnd = Random(3)
        var rightWithUp = 0; var rightWithout = 0
        val lateral = ArrayList<Double>(); val range = ArrayList<Double>()
        repeat(runs) {
            val yaw = rnd.nextDouble(0.2, 0.5) * (if (rnd.nextBoolean()) 1 else -1)
            val s = Sheet(0, V3(rnd.nextDouble(-1.0, 1.0), rnd.nextDouble(-0.5, 0.5), rnd.nextDouble(near, far)), rotX(lift, rotY(yaw, V3(1.0, 0.0, 0.0))), rotX(lift, V3(0.0, 1.0, 0.0)))
            val img = trueCorners(k, s).map { (u, v) -> u + rnd.nextDouble(-0.3, 0.3) to v + rnd.nextDouble(-0.3, 0.3) }
            val poses = PlanarPose.solveBoth(obj, img, k)
            fun right(p: PlanarPose.Pose) = (p.normal dot s.n) > 0.94
            val chosen = PlanarPose.choose(poses, up)!!.pose
            if (right(chosen)) rightWithUp++
            if (right(PlanarPose.choose(poses, null)!!.pose)) rightWithout++
            val ray = s.t.unit(); val d = chosen.center - s.t
            range.add(abs(d dot ray)); lateral.add((d - ray * (d dot ray)).norm())
        }
        return Ambiguity(rightWithUp, rightWithout, lateral.sorted(), range.sorted())
    }

    @Test fun aFarTagGivesItsDirectionPreciselyButItsDistanceRoughly() {
        // Ce que vaut une lecture, selon la distance (feuille A4, image 1920 × 1080) : la direction de la cible est toujours bonne
        // au centimètre ; la distance se dégrade comme le carré de l'éloignement. Le calage doit donc peser chaque lecture selon
        // sa distance, et ne pas se fier à la distance d'une cible lue à 5 m.
        val far = ambiguity(0.0, 4.0, 6.0)
        assertTrue(far.lateral.last() < 0.02, "en travers, au pire ${far.lateral.last()} m entre 4 et 6 m")
        assertTrue(far.range[far.range.size / 2] < 0.08, "en distance, médiane ${far.range[far.range.size / 2]} m entre 4 et 6 m")
        val near = ambiguity(0.0, 1.5, 3.0)
        assertTrue(near.lateral.last() < 0.01, "en travers, au pire ${near.lateral.last()} m entre 1,5 et 3 m")
        assertTrue(near.range[near.range.size * 9 / 10] < 0.03, "en distance, 9 fois sur 10 sous ${near.range[near.range.size * 9 / 10]} m entre 1,5 et 3 m")
        println("AprilTag A4 — 4-6 m : travers max %.3f m, distance médiane %.3f m, 90 %% %.3f m | 1,5-3 m : travers max %.3f m, distance médiane %.3f m, 90 %% %.3f m".format(
            far.lateral.last(), far.range[100], far.range[180], near.lateral.last(), near.range[100], near.range[180]))
    }

    @Test fun theVerticalSettlesTheOrientationWhenTheCameraLooksUpAtTheTag() {
        val r = ambiguity(0.5, 4.0, 6.0)
        assertTrue(r.rightWithUp >= r.rightWithout, "avec la verticale ${r.rightWithUp}, sans ${r.rightWithout}")
        assertTrue(r.rightWithUp > 180, "bonne orientation ${r.rightWithUp} fois sur 200 avec la verticale (sans : ${r.rightWithout})")
    }

    @Test fun anOriginalSheetIsLocatedAtTheCentreOfItsQrFromItsSmallTag() {
        // Planche d'origine : tag de 64 mm en bas à gauche, repère de la cible au centre du QR (55 mm à droite, 130 mm au-dessus).
        val small = app.lumisite.core.compute.TagTargets.SMALL_SIDE_M
        val x = rotY(0.3, V3(1.0, 0.0, 0.0)); val y = V3(0.0, 1.0, 0.0); val t = V3(0.2, 0.1, 1.5)
        val corners = AprilTagDetector.sheetCorners(small).map { (a, b) -> val p = t + x * a + y * b; hd.fx * p.x / p.z + hd.cx to hd.fy * p.y / p.z + hd.cy }
        val r = assertNotNull(app.lumisite.core.compute.TagTargets.read(AprilTagDetector.Detection(7, 0, corners, 200.0), hd, V3(0.0, -1.0, 0.0)))
        assertEquals("C07", r.targetId)
        assertTrue(r.reference.distanceTo(t + x * 0.055 + y * -0.130) < 0.005, "repère à ${r.reference.distanceTo(t + x * 0.055 + y * -0.130)} m")
        // Grande cible : repère au centre du tag ; numéro inconnu ou tag trop petit à l'image : rien.
        val big = AprilTagDetector.sheetCorners(side).map { (a, b) -> val p = t + x * a + y * b; hd.fx * p.x / p.z + hd.cx to hd.fy * p.y / p.z + hd.cy }
        assertTrue(assertNotNull(app.lumisite.core.compute.TagTargets.read(AprilTagDetector.Detection(40, 0, big, 200.0), hd, null)).reference.distanceTo(t) < 0.005)
        assertEquals(null, app.lumisite.core.compute.TagTargets.read(AprilTagDetector.Detection(0, 0, big, 200.0), hd, null))
        assertEquals(null, app.lumisite.core.compute.TagTargets.read(AprilTagDetector.Detection(40, 0, big.map { (u, v) -> u / 20 to v / 20 }, 200.0), hd, null))
    }
}
