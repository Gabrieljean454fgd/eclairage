package app.lumisite.core.position

import app.lumisite.core.geo.Angles
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.atan2
import kotlin.math.sqrt

/**
 * Terrain (08/12) : après une perte de suivi de quelques secondes à quelques minutes, ARCore reprend avec son repère tourné
 * de 20 à 110° autour de la verticale ; un recalage sur un seul point ne corrigeait que la translation. Le « game rotation
 * vector » d'Android (gyroscope + accéléromètre, sans magnétomètre) garde son lacet pendant la perte : il mesure la
 * rotation du repère à quelques degrés près. Fonctions pures, testées en JVM.
 */
object FrameYaw {
    /** Inclinaison résiduelle au-delà de laquelle la mesure est rejetée (axes ou horodatages incohérents). */
    const val MAX_TILT_RAD = 5.0 * Math.PI / 180.0

    data class Sample(val thetaRad: Double, val tiltRad: Double)

    /**
     * Lacet du monde « capteurs » vers le plan de la session AR (x, -z).
     * [arSensorQ] : Frame.androidSensorPose (x, y, z, w), repère appareil → monde ARCore (y vers le haut).
     * [gameQ] : TYPE_GAME_ROTATION_VECTOR (x, y, z, w), repère appareil → monde capteurs (z vers le haut).
     */
    fun measure(arSensorQ: DoubleArray, gameQ: DoubleArray): Sample {
        val a = matrix(arSensorQ)
        val g = matrix(gameQ)
        // Monde ARCore (y haut) ramené en z haut : (x, y, z) → (x, -z, y), le plan (x, -z) utilisé partout dans l'app.
        val p = arrayOf(a[0], DoubleArray(3) { -a[2][it] }, a[1])
        fun m(i: Int, j: Int) = (0..2).sumOf { k -> p[i][k] * g[j][k] }
        val theta = atan2(m(1, 0) - m(0, 1), m(0, 0) + m(1, 1))
        return Sample(theta, acos(m(2, 2).coerceIn(-1.0, 1.0)))
    }

    private fun matrix(q: DoubleArray): Array<DoubleArray> {
        val n = sqrt(q.sumOf { it * it })
        val x = q[0] / n; val y = q[1] / n; val z = q[2] / n; val w = q[3] / n
        return arrayOf(
            doubleArrayOf(1 - 2 * (y * y + z * z), 2 * (x * y - z * w), 2 * (x * z + y * w)),
            doubleArrayOf(2 * (x * y + z * w), 1 - 2 * (x * x + z * z), 2 * (y * z - x * w)),
            doubleArrayOf(2 * (x * z - y * w), 2 * (y * z + x * w), 1 - 2 * (x * x + y * y)),
        )
    }
}

/** Mesure stable de theta : médiane sur [windowNs], refusée tant que les valeurs bougent (reprise ARCore pas encore posée). */
class FrameYawWindow(private val windowNs: Long = 2_000_000_000L, private val maxSpreadRad: Double = Math.toRadians(5.0)) {
    private val samples = ArrayDeque<Pair<Long, Double>>()

    @Synchronized fun clear() = samples.clear()

    @Synchronized fun add(tNs: Long, s: FrameYaw.Sample) {
        if (s.tiltRad > FrameYaw.MAX_TILT_RAD) return
        samples.addLast(tNs to s.thetaRad)
        while (samples.isNotEmpty() && tNs - samples.first().first > windowNs) samples.removeFirst()
    }

    @Synchronized fun stable(nowNs: Long): Double? {
        val recent = samples.filter { nowNs - it.first <= windowNs }
        if (recent.size < 10 || recent.last().first - recent.first().first < windowNs * 3 / 4) return null
        val ref = recent.last().second
        val d = recent.map { Angles.wrapPi(it.second - ref) }.sorted()
        if (d.last() - d.first() > maxSpreadRad) return null
        return Angles.wrapPi(ref + d[d.size / 2])
    }
}

/**
 * Orientation du plan par rapport au monde « capteurs » (psi = rotation du calage + theta), rafraîchie tant que le calage
 * est sûr. Elle ne dépend pas du repère ARCore : après une perte, rotation = psi − theta. La dérive du gyroscope ne
 * s'accumule que depuis le dernier rafraîchissement ; au-delà de [maxAgeNs], ou capteurs coupés, elle est oubliée.
 */
class GyroHeading(private val maxAgeNs: Long = 5L * 60 * 1_000_000_000) {
    private var psi: Double? = null
    private var atNs = 0L
    private var segmentId: String? = null

    @Synchronized fun invalidate() { psi = null; segmentId = null }

    /**
     * Calage sûr [segmentId] de rotation [rotationRad], theta stable [thetaRad]. Renvoie l'écart (rad) quand le même calage
     * voit le repère ARCore tourné de plus de [JUMP_RAD] sans perte déclarée : psi n'est alors pas rafraîchie.
     */
    @Synchronized fun observe(segmentId: String, rotationRad: Double, thetaRad: Double, nowNs: Long): Double? {
        val old = psi
        if (old != null && segmentId == this.segmentId) {
            val gap = Angles.wrapPi(thetaRad - (old - rotationRad))
            if (abs(gap) > JUMP_RAD) return gap
        }
        psi = Angles.wrapPi(rotationRad + thetaRad); atNs = nowNs; this.segmentId = segmentId
        return null
    }

    /** Rotation du calage pour le repère ARCore actuel (theta stable [thetaRad]), ou null si la référence est trop vieille. */
    @Synchronized fun rotationFor(thetaRad: Double, nowNs: Long): Double? =
        psi?.takeIf { nowNs - atNs in 0..maxAgeNs }?.let { Angles.wrapPi(it - thetaRad) }

    companion object { val JUMP_RAD = Math.toRadians(10.0) }
}

object Orientation {
    /**
     * Après une perte de suivi : les points repris ne donnent pas la rotation (aucun cap, aucune orientation connue, et
     * trop proches les uns des autres sur le plan). Avant, deux points à moins de 2 m effaçaient l'alerte à tort.
     */
    fun unknown(points: List<ControlPoint>, minSpreadM: Double = SolverSettings().minSpreadForRotationM): Boolean =
        points.isNotEmpty() && points.none { it.rotationRad != null } &&
            points.maxOf { a -> points.maxOf { b -> (a.target - b.target).norm() } } < minSpreadM
}
