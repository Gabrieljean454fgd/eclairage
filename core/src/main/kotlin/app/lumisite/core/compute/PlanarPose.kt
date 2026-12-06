package app.lumisite.core.compute

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * Position d'une cible plane par le calcul (04/12/2026) : quatre points de la cible dont on connaît la place sur la feuille, leurs
 * pixels dans l'image et la focale de la caméra donnent la position et l'orientation de la cible devant la caméra. Rien ne dépend
 * des surfaces détectées par ARCore (« QR lu, géométrie 3D indisponible »).
 *
 * Repères : cible = plan z = 0, x à droite, y vers le bas quand on regarde la feuille à l'endroit, origine au centre du QR ;
 * caméra = repère image (x à droite, y vers le bas, z vers l'avant), dans l'orientation de l'image fournie.
 */
object PlanarPose {
    data class Intrinsics(val fx: Double, val fy: Double, val cx: Double, val cy: Double)

    /**
     * [center] : centre de la cible devant la caméra (m, repère image). [xAxis], [yAxis], [normal] : axes de la feuille dans ce repère.
     * [reprojectionPx] : écart moyen (pixels) entre les points vus et les points recalculés — grand = points mal lus, pose à rejeter.
     */
    data class Pose(val center: V3, val xAxis: V3, val yAxis: V3, val normal: V3, val reprojectionPx: Double) {
        val distanceM: Double get() = center.norm()
    }

    /** Feuille de cible LumiSite (docs/cibles/generer_planche.py) : QR version 2, 25 modules de 4 mm. */
    object Sheet {
        const val MODULE_M = 0.004
        const val MODULES = 25
        /** Centres des trois motifs de repérage et du motif d'alignement, dans l'ordre de ZXing : bas-gauche, haut-gauche, haut-droite, alignement. */
        val qrPoints: List<Pair<Double, Double>> = listOf(3.5 to 21.5, 3.5 to 3.5, 21.5 to 3.5, 18.5 to 18.5)
            .map { (col, row) -> (col - MODULES / 2.0) * MODULE_M to (row - MODULES / 2.0) * MODULE_M }
    }

    /**
     * @param obj points de la cible (m) ; @param img leurs pixels, dans le même ordre ; quatre points au moins, non alignés.
     * @return null si le calcul est impossible (points alignés ou confondus, cible derrière la caméra).
     */
    fun solve(obj: List<Pair<Double, Double>>, img: List<Pair<Double, Double>>, k: Intrinsics): Pose? {
        if (obj.size < 4 || obj.size != img.size) return null
        // Coordonnées de la cible ramenées à l'unité (conditionnement du système).
        val l = obj.maxOf { max(abs(it.first), abs(it.second)) }
        if (l <= 0.0) return null
        val o = obj.map { it.first / l to it.second / l }
        val n = img.map { (it.first - k.cx) / k.fx to (it.second - k.cy) / k.fy }
        // Homographie (h33 = 1) cible → image normalisée, par moindres carrés (équations normales 8 × 8).
        val ata = Array(8) { DoubleArray(8) }
        val atb = DoubleArray(8)
        for (i in o.indices) {
            val (x, y) = o[i]; val (u, v) = n[i]
            val rows = arrayOf(doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y) to u, doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y) to v)
            for ((row, b) in rows) for (r in 0 until 8) { atb[r] += row[r] * b; for (c in 0 until 8) ata[r][c] += row[r] * row[c] }
        }
        val h = solveLinear(ata, atb) ?: return null
        var c1 = V3(h[0], h[3], h[6]); var c2 = V3(h[1], h[4], h[7]); var c3 = V3(h[2], h[5], 1.0)
        // H = μ · [l·r1, l·r2, t] : |r1| = |r2| = 1 donne μ ; son signe met la cible devant la caméra.
        val mu0 = (c1.norm() + c2.norm()) / (2 * l)
        if (mu0 < 1e-12) return null
        val mu = if (c3.z >= 0) mu0 else -mu0
        c1 = c1 * (1 / (mu * l)); c2 = c2 * (1 / (mu * l)); c3 = c3 * (1 / mu)
        if (c3.z <= 0.0) return null
        // Axes orthonormés (la lecture des points n'est jamais exacte).
        val r1 = c1.unit()
        val r2 = (c2 - r1 * (r1 dot c2)).let { if (it.norm() < 1e-9) return null else it.unit() }
        val r3 = r1 cross r2
        return refine(obj, img, k, r1, r2, c3)
    }

    /**
     * Les deux positions possibles d'une cible plane (06/12). Vue de loin ou presque de face, une feuille penchée d'un côté ou de
     * l'autre donne presque la même image : le calcul a deux solutions, et la mauvaise peut avoir l'écart le plus faible si les
     * coins sont lus à un pixel près. La seconde est cherchée en repartant de la première, feuille basculée en miroir autour de la
     * ligne de visée (principe de la bibliothèque AprilTag). Liste triée par écart croissant ; une seule si elles se confondent.
     */
    fun solveBoth(obj: List<Pair<Double, Double>>, img: List<Pair<Double, Double>>, k: Intrinsics): List<Pose> {
        val first = solve(obj, img, k) ?: return emptyList()
        val v = first.center.unit()
        val mirrored = (v * (2 * (first.normal dot v)) - first.normal).unit()
        val axis = first.normal cross mirrored
        val sinA = axis.norm()
        if (sinA < 0.03) return listOf(first)   // feuille vue de face à moins de 1° près : une seule solution
        val w = axis * (kotlin.math.atan2(sinA, first.normal dot mirrored) / sinA)
        val second = refine(obj, img, k, rotate(w, first.xAxis), rotate(w, first.yAxis), first.center) ?: return listOf(first)
        if ((second.normal dot first.normal) > 0.9962) return listOf(first)   // moins de 5° d'écart : même solution
        return listOf(first, second).sortedBy { it.reprojectionPx }
    }

    /**
     * Choix entre les deux solutions de [solveBoth]. Si l'une recolle nettement mieux aux points lus, c'est elle. Sinon, et si la
     * verticale est connue ([up], dans le repère des poses), on garde celle dont la feuille est la plus proche d'un mur (normale
     * horizontale) ou d'un sol ou plafond (normale verticale) : une cible est collée sur une surface du bâtiment.
     * [ambiguous] dit que la verticale a servi (ou qu'elle manquait) : lecture à confirmer par d'autres.
     */
    data class Choice(val pose: Pose, val ambiguous: Boolean)

    fun choose(poses: List<Pose>, up: V3?): Choice? {
        val a = poses.getOrNull(0) ?: return null
        val b = poses.getOrNull(1) ?: return Choice(a, false)
        if (b.reprojectionPx > 2 * a.reprojectionPx + 0.3) return Choice(a, false)
        if (up == null) return Choice(a, true)
        val u = up.unit()
        fun offSurface(p: Pose): Double { val c = abs(p.normal dot u); return kotlin.math.min(c, 1 - c) }
        return Choice(if (offSurface(b) < offSurface(a)) b else a, true)
    }

    /** Écarts (pixels) entre les points vus et les points recalculés pour la pose (axes [r1], [r2], centre [t]) ; null si un point passe derrière. */
    private fun residuals(obj: List<Pair<Double, Double>>, img: List<Pair<Double, Double>>, k: Intrinsics, r1: V3, r2: V3, t: V3): DoubleArray? {
        val out = DoubleArray(obj.size * 2)
        for (i in obj.indices) {
            val p = t + r1 * obj[i].first + r2 * obj[i].second
            if (p.z <= 1e-6) return null
            out[2 * i] = k.fx * p.x / p.z + k.cx - img[i].first
            out[2 * i + 1] = k.fy * p.y / p.z + k.cy - img[i].second
        }
        return out
    }

    /** Rotation de [v] autour de l'axe [w] (vecteur rotation, radians), formule de Rodrigues. */
    private fun rotate(w: V3, v: V3): V3 {
        val a = w.norm()
        if (a < 1e-12) return v
        val u = w * (1 / a)
        return v * kotlin.math.cos(a) + (u cross v) * kotlin.math.sin(a) + u * ((u dot v) * (1 - kotlin.math.cos(a)))
    }

    /**
     * L'homographie a huit degrés de liberté, une pose rigide six : sur une petite cible lointaine elle met le bruit de lecture dans
     * la profondeur (simulation du 04/12 : 36 cm d'erreur à 2 m pour ±1 px). On ajuste donc la pose rigide elle-même sur les écarts
     * en pixels (Levenberg-Marquardt, jacobienne numérique, six paramètres), en partant de la pose donnée par l'homographie.
     */
    private fun refine(obj: List<Pair<Double, Double>>, img: List<Pair<Double, Double>>, k: Intrinsics, x0: V3, y0: V3, t0: V3): Pose? {
        var r1 = x0; var r2 = y0; var t = t0
        var res = residuals(obj, img, k, r1, r2, t) ?: return null
        var cost = res.sumOf { it * it }
        var lambda = 1e-3
        fun moved(d: DoubleArray): Triple<V3, V3, V3> {
            val w = V3(d[0], d[1], d[2])
            return Triple(rotate(w, r1), rotate(w, r2), t + V3(d[3], d[4], d[5]))
        }
        repeat(30) {
            val eps = doubleArrayOf(1e-6, 1e-6, 1e-6, 1e-6, 1e-6, 1e-6)
            val jac = Array(6) { j ->
                val d = DoubleArray(6).also { it[j] = eps[j] }
                val (a, b, c) = moved(d)
                val r = residuals(obj, img, k, a, b, c) ?: return@repeat
                DoubleArray(res.size) { i -> (r[i] - res[i]) / eps[j] }
            }
            val jtj = Array(6) { i -> DoubleArray(6) { j -> jac[i].indices.sumOf { jac[i][it] * jac[j][it] } } }
            val jtr = DoubleArray(6) { i -> -jac[i].indices.sumOf { jac[i][it] * res[it] } }
            var improved = false
            repeat(8) inner@{
                if (improved) return@inner
                val a = Array(6) { i -> jtj[i].copyOf().also { it[i] += lambda * (jtj[i][i] + 1e-12) } }
                val step = solveLinear(a, jtr)
                val cand = step?.let { moved(it) }
                val r = cand?.let { residuals(obj, img, k, it.first, it.second, it.third) }
                val c = r?.sumOf { it * it }
                if (c != null && c < cost) {
                    r1 = cand.first; r2 = cand.second; t = cand.third; res = r; cost = c
                    lambda = max(lambda / 10, 1e-9); improved = true
                } else lambda *= 10
            }
            if (!improved) return@repeat
        }
        // Les deux axes restent unitaires et perpendiculaires (rotations rigides) ; on les renormalise contre les arrondis.
        val a1 = r1.unit()
        val a2 = (r2 - a1 * (a1 dot r2)).unit()
        var err = 0.0
        for (i in obj.indices) err += hypot(res[2 * i], res[2 * i + 1])
        return Pose(t, a1, a2, a1 cross a2, err / obj.size)
    }

    /** Repère image (x à droite, y bas, z avant) → repère caméra d'ARCore (x à droite, y haut, la caméra regarde vers −z). */
    fun toArCamera(v: V3): V3 = V3(v.x, -v.y, -v.z)

    /** Élimination de Gauss avec pivot partiel ; null si le système est singulier. */
    private fun solveLinear(a: Array<DoubleArray>, b: DoubleArray): DoubleArray? {
        val n = b.size
        val m = Array(n) { i -> a[i].copyOf(n + 1).also { it[n] = b[i] } }
        for (col in 0 until n) {
            var piv = col
            for (r in col + 1 until n) if (abs(m[r][col]) > abs(m[piv][col])) piv = r
            if (abs(m[piv][col]) < 1e-14) return null
            val t = m[col]; m[col] = m[piv]; m[piv] = t
            for (r in 0 until n) {
                if (r == col) continue
                val f = m[r][col] / m[col][col]
                if (f != 0.0) for (c in col..n) m[r][c] -= f * m[col][c]
            }
        }
        return DoubleArray(n) { m[it][n] / m[it][it] }
    }
}
