package app.lumisite.android.capture

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Handler
import android.os.HandlerThread
import app.lumisite.core.model.ImuSample
import app.lumisite.core.time.StampFactory
import kotlin.math.atan2

/**
 * Records raw inertial/magnetic sensors that exist on the device. Values are stored as delivered by
 * SensorManager; SensorEvent.timestamp is preserved in Stamp.sensorNs.
 */
class SensorRecorder(ctx: Context, private val stamps: () -> StampFactory?, private val sink: (ImuSample) -> Unit) : SensorEventListener {
    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var thread: HandlerThread? = null

    /** Latest camera heading (deg from north) from TYPE_ROTATION_VECTOR, or null if unavailable. */
    @Volatile var cameraHeadingDeg: Double? = null; private set
    /** Camera tilt above the horizon (deg, negative = looking down) from TYPE_ROTATION_VECTOR, or null. */
    @Volatile var cameraTiltDeg: Double? = null; private set
    @Volatile var headingAccuracy: Int? = null; private set

    /**
     * D15: accelerometer + gyroscope at [ImuRates.motionHz] (100 Hz by default), magnetometer and rotation vector
     * (heading) at 10 Hz, pressure/light at the normal rate. Gravity, game rotation and the uncalibrated variants are
     * no longer recorded: they are derived by Android from the same sensors (≈ 60 % of the former IMU volume).
     */
    val recordedTypes = listOf(
        Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_MAGNETIC_FIELD,
        Sensor.TYPE_ROTATION_VECTOR, Sensor.TYPE_PRESSURE, Sensor.TYPE_LIGHT,
    )
    private val motionPeriodUs = 1_000_000 / ImuRates.motionHz(ctx)

    fun available(): List<Sensor> = recordedTypes.mapNotNull { sm.getDefaultSensor(it) }

    /** Dernières orientations TYPE_GAME_ROTATION_VECTOR (heure capteur, quaternion x y z w), non journalisées. */
    private val game = ArrayDeque<Pair<Long, DoubleArray>>()

    /** Appelé quand le flux « game » a eu un trou : son lacet n'est plus garanti continu. */
    var onGameGap: (() -> Unit)? = null

    /** Orientation « game » à l'heure [ns] d'une image caméra (30 ms au plus d'écart), sinon null. */
    fun gameAt(ns: Long): DoubleArray? = synchronized(game) {
        game.minByOrNull { kotlin.math.abs(it.first - ns) }?.takeIf { kotlin.math.abs(it.first - ns) <= 30_000_000L }?.second
    }

    fun start() {
        if (thread != null) return
        val t = HandlerThread("imu").apply { start() }; thread = t
        val h = Handler(t.looper)
        available().forEach { s ->
            val rate = when (s.type) {
                Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE -> motionPeriodUs
                Sensor.TYPE_MAGNETIC_FIELD, Sensor.TYPE_ROTATION_VECTOR -> 100_000
                else -> SensorManager.SENSOR_DELAY_NORMAL
            }
            sm.registerListener(this, s, rate, h)
        }
        sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)?.let { sm.registerListener(this, it, 10_000, h) }
    }

    fun stop() {
        sm.unregisterListener(this)
        thread?.quitSafely(); thread = null
        synchronized(game) { game.clear() }
    }

    override fun onSensorChanged(e: SensorEvent) {
        if (e.sensor.type == Sensor.TYPE_GAME_ROTATION_VECTOR) {
            val x = e.values[0].toDouble(); val y = e.values[1].toDouble(); val z = e.values[2].toDouble()
            val w = if (e.values.size > 3) e.values[3].toDouble() else kotlin.math.sqrt(maxOf(0.0, 1 - x * x - y * y - z * z))
            var gap = false
            synchronized(game) {
                gap = game.isNotEmpty() && e.timestamp - game.last().first > 500_000_000L
                game.addLast(e.timestamp to doubleArrayOf(x, y, z, w))
                // 1 s de profondeur quelle que soit la cadence réelle du capteur (les images arrivent avec ~0,2 s de retard).
                while (e.timestamp - game.first().first > 1_000_000_000L) game.removeFirst()
            }
            if (gap) onGameGap?.invoke()
            return
        }
        if (e.sensor.type == Sensor.TYPE_ROTATION_VECTOR) updateHeading(e)
        val f = stamps() ?: return
        sink(ImuSample(f.now(sensorNs = e.timestamp), e.sensor.type, e.sensor.name, e.values.toList(), e.accuracy))
    }

    private val rm = FloatArray(9)
    private fun updateHeading(e: SensorEvent) {
        SensorManager.getRotationMatrixFromVector(rm, e.values)
        // Back camera looks along device -Z. World frame of rotation vector: X east, Y north, Z up.
        val east = -rm[2]; val north = -rm[5]
        cameraHeadingDeg = (Math.toDegrees(atan2(east.toDouble(), north.toDouble())) + 360.0) % 360.0
        cameraTiltDeg = app.lumisite.core.position.Tilt.fromRotationMatrix(rm)
        headingAccuracy = e.accuracy
    }

    override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
}

/** D15: rate of the motion sensors (Réglages > Capture), 100 Hz by default. */
object ImuRates {
    private const val FILE = "lumisite_capture"
    val choices = listOf(50, 100, 200)
    fun motionHz(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getInt("imu_hz", 100).takeIf { it in choices } ?: 100
    fun set(ctx: Context, hz: Int) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putInt("imu_hz", hz).apply()
}
