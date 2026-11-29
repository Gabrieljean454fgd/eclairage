package app.lumisite.android.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorManager
import android.location.LocationManager
import android.location.Location
import android.location.LocationListener
import android.os.Build
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import app.lumisite.android.BuildConfig
import app.lumisite.core.geo.LatLon
import app.lumisite.core.model.Device
import app.lumisite.core.model.SensorDescriptor
import app.lumisite.core.sync.SyncDisplay
import app.lumisite.core.time.Clock
import java.util.UUID
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.callbackFlow

object AndroidClock : Clock {
    override fun utcEpochMs(): Long = System.currentTimeMillis()
    /** Monotonic, includes deep sleep, same base as SensorEvent/Location elapsedRealtimeNanos on most devices. */
    override fun monotonicNs(): Long = SystemClock.elapsedRealtimeNanos()
}

object Ids {
    fun new(prefix: String) = app.lumisite.core.ids.Ids.new(prefix)
}

object DeviceInfo {
    /** Stable per-install identifier (not a hardware identifier: no personal data). */
    fun deviceId(ctx: Context): String {
        val prefs = ctx.getSharedPreferences("lumisite", Context.MODE_PRIVATE)
        return prefs.getString("deviceId", null) ?: ("dev-" + UUID.randomUUID().toString().substring(0, 8)).also {
            prefs.edit().putString("deviceId", it).apply()
        }
    }

    fun describe(ctx: Context, arSupport: String): Device {
        val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
        val sensors = sm.getSensorList(Sensor.TYPE_ALL).map {
            SensorDescriptor(it.type, it.stringType, it.name, it.vendor, it.resolution, it.maximumRange, it.minDelay)
        }
        return Device(
            id = deviceId(ctx), manufacturer = Build.MANUFACTURER, model = Build.MODEL,
            osVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            appVersion = BuildConfig.VERSION_NAME, arSupport = arSupport, sensors = sensors,
        )
    }
}

/** Location while the site editor is visible. A stale cached fix must not bias the address search. */
object SitePosition {
    val permissions = listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)

    fun granted(ctx: Context): Boolean = permissions.any {
        ContextCompat.checkSelfPermission(ctx, it) == PackageManager.PERMISSION_GRANTED
    }

    data class Fix(val point: LatLon, val accuracyM: Float)

    @SuppressLint("MissingPermission")
    fun fixes(ctx: Context) = callbackFlow {
        val lm = ctx.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (!granted(ctx) || lm == null) { close(); return@callbackFlow }
        val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)
            .filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }
        if (providers.isEmpty()) { close(); return@callbackFlow }
        fun recentFix(location: Location): Fix? {
            val ageNs = SystemClock.elapsedRealtimeNanos() - location.elapsedRealtimeNanos
            return if (ageNs in 0L..120_000_000_000L && location.hasAccuracy() && location.accuracy <= 5_000f)
                Fix(LatLon(location.latitude, location.longitude), location.accuracy) else null
        }
        providers.mapNotNull { runCatching { lm.getLastKnownLocation(it) }.getOrNull()?.let(::recentFix) }
            .minByOrNull { it.accuracyM }?.let { trySend(it) }
        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) { recentFix(location)?.let { trySend(it) } }
            override fun onProviderEnabled(provider: String) = Unit
            override fun onProviderDisabled(provider: String) = Unit
            @Deprecated("Deprecated in Java")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
        }
        for (provider in providers) runCatching { lm.requestLocationUpdates(provider, 1_000L, 0f, listener, Looper.getMainLooper()) }
        awaitClose { runCatching { lm.removeUpdates(listener) } }
    }
}

/**
 * Nom de ce téléphone pour la synchro Nearby (build 199, point 1a) : le nom choisi dans Réglages >
 * « Nom de ce téléphone », sinon Settings.Global.DEVICE_NAME, sinon constructeur + modèle
 * (Build.MODEL vaut un code sur Xiaomi). Format final via [SyncDisplay.deviceLabel].
 */
object DeviceName {
    private const val PREFS = "lumisite_device"
    private const val KEY = "nom"

    /** Nom saisi par l'utilisateur (Réglages > Nom de ce téléphone), null si absent. */
    fun userName(ctx: Context): String? = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)

    fun set(ctx: Context, name: String) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, name.trim()).apply()
    }

    /** Nom système (Settings.Global « device_name », ex. « Pixel de Seb »), null si indisponible. */
    fun systemName(ctx: Context): String? = runCatching {
        android.provider.Settings.Global.getString(ctx.contentResolver, android.provider.Settings.Global.DEVICE_NAME)
    }.getOrNull()

    /** Nom complet « Nom (XXXX) » utilisé comme endpointName Nearby et dans Hello. */
    fun label(ctx: Context): String =
        SyncDisplay.deviceLabel(userName(ctx), systemName(ctx), Build.MANUFACTURER, Build.MODEL, DeviceInfo.deviceId(ctx))
}

/** Stage 1.7: identity of the current phone boot, so that monotonic clocks of two boots are never compared. */
object BootInfo {
    fun bootId(): String? = runCatching { java.io.File("/proc/sys/kernel/random/boot_id").readText().trim() }.getOrNull()?.takeIf { it.isNotEmpty() }
    fun bootCount(ctx: Context): Int? = runCatching {
        android.provider.Settings.Global.getInt(ctx.contentResolver, android.provider.Settings.Global.BOOT_COUNT)
    }.getOrNull()
}
