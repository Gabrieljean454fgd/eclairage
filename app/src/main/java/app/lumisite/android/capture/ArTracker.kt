package app.lumisite.android.capture

import android.app.Activity
import android.content.Context
import android.opengl.GLES11Ext
import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.os.SystemClock
import android.view.Surface
import android.view.WindowManager
import app.lumisite.android.data.DiagLog
import app.lumisite.core.model.PoseSample
import app.lumisite.core.model.TrackingState
import app.lumisite.core.time.StampFactory
import com.google.ar.core.ArCoreApk
import com.google.ar.core.Config
import com.google.ar.core.CameraConfig
import com.google.ar.core.CameraConfigFilter
import com.google.ar.core.LightEstimate
import com.google.ar.core.Plane
import com.google.ar.core.Pose
import app.lumisite.core.compute.Aim
import app.lumisite.core.compute.AimResult
import app.lumisite.core.compute.ArGeometry
import app.lumisite.core.compute.ArMeasure
import app.lumisite.core.compute.ArSymbols
import app.lumisite.core.catalog.LsCatalog
import app.lumisite.core.compute.ArPlaneDiagnose
import app.lumisite.core.compute.PlaneFilter
import app.lumisite.core.compute.SupportFromTilt
import app.lumisite.core.compute.V3
import kotlinx.coroutines.flow.MutableStateFlow
import java.util.EnumSet
import com.google.ar.core.Coordinates2d
import com.google.ar.core.Frame
import com.google.ar.core.Session
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10

/**
 * Pose tracking with ARCore (visual-inertial odometry). The camera feed is only used by ARCore and drawn on
 * screen; no image is stored. Emits camera poses in the ARCore session frame.
 *
 * State mapping (documented in docs/SESSION_FORMAT.md):
 *  TRACKING -> TRACKING; PAUSED before first TRACKING -> INITIALIZING;
 *  PAUSED for < [degradedWindowMs] after tracking -> DEGRADED; longer -> LOST; STOPPED -> STOPPED.
 */
class ArTracker(
    private val ctx: Context,
    private val stamps: () -> StampFactory?,
    private val onFrame: (pose: PoseSample?, state: TrackingState, reason: String?) -> Boolean,
) : GLSurfaceView.Renderer {
    @Volatile var session: Session? = null; private set
    @Volatile var lastError: String? = null; private set
    private fun setError(msg: String) { lastError = msg; DiagLog.e("ARCORE", msg) }

    /** Debug ARCore recording / playback (task 2): set from launch extras, see [ArDebug]. */
    val playback = MutableStateFlow(false)
    val recording = MutableStateFlow(false)
    @Volatile private var datasetApplied = false
    private val degradedWindowMs = 3_000L
    private var everTracked = false
    private var pausedSinceMs: Long? = null
    private var viewportW = 0; private var viewportH = 0; private var viewportChanged = false
    private val bg = BackgroundRenderer()

    /** Aim from the camera centre, recomputed every frame on the GL thread (lot 10). */
    val aim = MutableStateFlow<AimResult?>(null)
    val planeCount = MutableStateFlow(0)
    val torchOn = MutableStateFlow(false)
    /** Height (session frame) of the last object placed by aiming: second level of the aim fallback chain. */
    @Volatile var lastObjectY: Double? = null
    /** 2f: hauteur sous plafond du site (Session > Calibrer); virtual ceiling of the PLAFOND aim when ARCore sees none. */
    @Volatile var ceilingHeightM: Double? = null
    /** 2f: lowest detected floor plane (session frame y), refreshed by [updateAim]; null when no floor plane is known. */
    @Volatile var floorY: Double? = null; private set
    @Volatile var configNote: String = ""; private set
    private var autoTorchChecked = false

    private val main = android.os.Handler(android.os.Looper.getMainLooper())
    private val lineRenderer = LineRenderer()
    private var planes: List<Plane> = emptyList()
    private var subsumedCount = 0
    private var frameNo = 0L

    /** D6: ARCore anchors (control points, object groups), created / detached on the GL thread, poses reported at most once per second. */
    /** v176c: what is drawn at an anchor: calibration flag, luminaire symbol, nothing (object groups). */
    enum class AnchorKind { FLAG, LUMINAIRE, GROUP }
    data class Mark(val id: String, val kind: AnchorKind, val at: V3, val live: Boolean)
    private val anchorAdds = java.util.concurrent.ConcurrentLinkedQueue<Triple<String, PoseSample, AnchorKind>>()
    private val anchorDrops = java.util.concurrent.ConcurrentLinkedQueue<String>()
    private val anchors = HashMap<String, com.google.ar.core.Anchor>()
    private val anchorKinds = HashMap<String, AnchorKind>()
    /** v176c « Contours » switch (stripped AR lines), plane counters (sol, murs, plafond). build 199 (point 6): the aimed
     *  surface (SOL / MUR / PLAFOND) is derived from the camera tilt, no selector — the flow only feeds the display line. */
    /** Contours du site / bâtiment / zones du relevé, recalés par la calibration. Affichés par défaut. */
    val contoursOn = MutableStateFlow(true)
    /** Arêtes des plans ARCore (option, désactivée par défaut — retour 22/11). */
    val arCoreEdgesOn = MutableStateFlow(false)
    /** build 199 (point 2d) : polygones ARCore bruts en blanc, Réglages > Diagnostic. */
    val rawPolygonsOn = MutableStateFlow(false)
    @Volatile var catalog: LsCatalog? = null
    @Volatile var siteContours: List<List<V3>> = emptyList()
    private val luminaireMeta = java.util.concurrent.ConcurrentHashMap<String, Pair<String?, String?>>()
    fun setLuminaireMeta(id: String, symbolId: String?, shortLabel: String?) { luminaireMeta[id] = symbolId to shortLabel }
    val measureA = MutableStateFlow<V3?>(null)
    val measureB = MutableStateFlow<V3?>(null)
    fun setMeasure(a: V3, b: V3) { measureA.value = a; measureB.value = b }
    fun clearMeasure() { measureA.value = null; measureB.value = null }
    data class ScreenLabel(val xPx: Float, val yPx: Float, val text: String)
    val screenLabels = MutableStateFlow<List<ScreenLabel>>(emptyList())
    val planeCounts = MutableStateFlow(Triple(0, 0, 0))
    /** Build 248 : diagnostic snapshot (rate-limited to 500 ms) publiant état tracking, depth, plans et polygones. */
    data class ArPlaneStats(
        val trackingState: String,
        val failureReason: String?,
        val depthSupported: Boolean,
        val depthActive: String,
        val totalPlanes: Int,
        val trackingPlanes: Int,
        val subsumedPlanes: Int,
        val byType: Map<String, Int>,
        val byState: Map<String, Int>,
        val validPolygons: Int,
        val invalidPolygons: Int,
        val minAreaM2: Double,
        val maxAreaM2: Double,
        val avgAreaM2: Double,
        val rendererGotPolygons: Boolean,
        val cameraYM: Double,
        val floorYM: Double?,
    )
    val planeStats = MutableStateFlow<ArPlaneStats?>(null)
    val aimSurface = MutableStateFlow<String?>("MUR")
    /** build 199 (point 5): plane counters published at most every 500 ms so the line under the camera stays stable. */
    private var lastCountsMs = 0L
    private var lastStatsMs = 0L
    private var lastStatsLogMs = 0L
    @Volatile private var depthSupported = false
    /** Depth mode is fixed at configure() time; cached so publishStats() never calls Session.getConfig() per frame. */
    @Volatile private var depthModeName = "UNKNOWN"
    /** Last classified support (GL thread), for the tilt hysteresis. */
    private var lastSupport: SupportFromTilt.Support? = null
    /** Tilt fallback when the AR pose is unavailable (sensor rotation vector), set by the session controller. */
    var sensorTiltDeg: (() -> Double?)? = null
    private var lastAnchorReportMs = 0L
    @Volatile var onAnchors: ((Map<String, Pair<List<Double>, List<Double>>>) -> Unit)? = null
    /** Appelé (fil GL ou fil principal) quand la surface ou la session est interrompue : échec de update(), onSurfaceCreated, pause. */
    @Volatile var onSurfaceInterrupt: (() -> Unit)? = null
    /** Heure de l'image et orientation Frame.androidSensorPose (appareil → monde ARCore), fil GL, suivi actif seulement. */
    var onSensorPose: ((Long, DoubleArray) -> Unit)? = null
    private fun signalSurfaceInterrupt() { onSurfaceInterrupt?.invoke() }
    fun requestAnchor(id: String, pose: PoseSample, kind: AnchorKind = AnchorKind.GROUP) { anchorAdds += Triple(id, pose, kind) }
    fun dropAnchor(id: String) { anchorDrops += id }

    private fun updateAnchors(s: Session, nowMs: Long) {
        while (true) {
            val (id, p, kind) = anchorAdds.poll() ?: break
            runCatching {
                anchors.remove(id)?.let { old -> runCatching { old.detach() } }
                anchors[id] = s.createAnchor(Pose(p.p.map { it.toFloat() }.toFloatArray(), p.q.map { it.toFloat() }.toFloatArray()))
                anchorKinds[id] = kind
            }.onFailure { setError("ancre $id : ${it.message}") }
        }
        while (true) { val id = anchorDrops.poll() ?: break; anchorKinds.remove(id); anchors.remove(id)?.let { a -> runCatching { a.detach() } } }
        if (anchors.isEmpty() || nowMs - lastAnchorReportMs < 1_000) return
        lastAnchorReportMs = nowMs
        val out = anchors.filterValues { it.trackingState == com.google.ar.core.TrackingState.TRACKING }.mapValues { (_, a) ->
            val q = a.pose
            listOf(q.tx().toDouble(), q.ty().toDouble(), q.tz().toDouble()) to listOf(q.qx().toDouble(), q.qy().toDouble(), q.qz().toDouble(), q.qw().toDouble())
        }
        if (out.isNotEmpty()) onAnchors?.invoke(out)
    }

    /** Torch on/off, applied from the caller thread (never session.configure() inside onDrawFrame). Off on pause. */
    fun setTorch(on: Boolean) {
        val s = session ?: return
        runCatching { applyTorchInternal(s, on); torchOn.value = on }.onFailure { setError("torche : ${it.message}") }
    }

    companion object {
        /** Un seul fil pour la lecture des cibles, commun à toutes les vues AR (la vue est recréée à chaque rotation d'écran). */
        private val tagExecutor = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "lumisite-cibles").apply { isDaemon = true; priority = Thread.MIN_PRIORITY + 1 } }
        fun availability(ctx: Context): ArCoreApk.Availability = ArCoreApk.getInstance().checkAvailability(ctx)

        /** Returns true when ARCore is installed and ready; may launch the Play Store install flow. */
        fun ensureInstalled(activity: Activity, userRequested: Boolean): Boolean = try {
            ArCoreApk.getInstance().requestInstall(activity, userRequested) == ArCoreApk.InstallStatus.INSTALLED
        } catch (e: Exception) { false }
    }

    fun create(): Boolean {
        if (session != null) return true
        return try {
            val s = Session(ctx)
            // Pixel 7 (et autres compatibles) : active la Depth API en mode AUTOMATIC sans exiger de capteur ToF.
            // 30 fps, no depth sensor required, largest image size first.
            runCatching {
                val filter = CameraConfigFilter(s)
                    .setTargetFps(EnumSet.of(CameraConfig.TargetFps.TARGET_FPS_30))
                    .setDepthSensorUsage(EnumSet.of(CameraConfig.DepthSensorUsage.DO_NOT_USE))
                s.getSupportedCameraConfigs(filter).maxByOrNull { it.imageSize.width * it.imageSize.height }?.let { s.cameraConfig = it }
            }
            // Le support de la profondeur dépend de la configuration caméra sélectionnée.
            depthSupported = runCatching { s.isDepthModeSupported(Config.DepthMode.AUTOMATIC) }.getOrDefault(false)
            val cfg = Config(s).apply {
                updateMode = Config.UpdateMode.LATEST_CAMERA_IMAGE
                // 08/12 : mise au point fixe pour le suivi (recommandation ARCore) ; automatique le temps d'une photo d'étiquette (requestStill).
                focusMode = Config.FocusMode.FIXED
                planeFindingMode = Config.PlaneFindingMode.HORIZONTAL_AND_VERTICAL
                lightEstimationMode = Config.LightEstimationMode.ENVIRONMENTAL_HDR
                depthMode = if (depthSupported) Config.DepthMode.AUTOMATIC else Config.DepthMode.DISABLED
            }
            s.configure(cfg)
            depthModeName = s.config.depthMode.name
            configNote = "caméra ${s.cameraConfig.imageSize.width}×${s.cameraConfig.imageSize.height}, profondeur $depthModeName (depthSupported=$depthSupported), mise au point ${s.config.focusMode}"
            DiagLog.i("ARCORE", "Session créée : $configNote")
            session = s; lastError = null; true
        } catch (e: Exception) {
            setError("${e.javaClass.simpleName}: ${e.message}"); false
        }
    }

    /** Set to false before tearing down: the GL thread then stops calling into the ARCore session. */
    @Volatile var rendering = true

    fun resume() {
        if (!rendering) return
        val s = session ?: return
        if (!datasetApplied) {
            datasetApplied = true
            // Playback must be set while the session is paused, before resume(); recording uses setMp4DatasetUri.
            ArDebug.playbackPath?.let { path ->
                try {
                    s.setPlaybackDatasetUri(android.net.Uri.fromFile(java.io.File(path)))
                    playback.value = true
                    DiagLog.i("ARCORE", "PLAYBACK du jeu de données $path")
                } catch (e: Exception) { setError("playback $path : ${e.javaClass.simpleName} ${e.message}") }
            }
            if (!playback.value) ArDebug.recordPath?.let { path ->
                try {
                    java.io.File(path).parentFile?.mkdirs()
                    s.startRecording(com.google.ar.core.RecordingConfig(s).setMp4DatasetUri(android.net.Uri.fromFile(java.io.File(path))).setAutoStopOnPause(false))
                    recording.value = true
                    DiagLog.i("ARCORE", "Enregistrement ARCore vers $path")
                } catch (e: Exception) { setError("enregistrement $path : ${e.javaClass.simpleName} ${e.message}") }
            }
        }
        try { s.resume() } catch (e: Exception) { setError("resume: ${e.javaClass.simpleName}: ${e.message}") }
    }

    fun pause() {
        invalidateTargetGeometry()
        // Flash back to OFF in the config too, otherwise ARCore relights it on resume while the UI says "off".
        session?.let { s -> runCatching { applyTorchInternal(s, false) } }
        torchOn.value = false
        if (focusAutoSinceMs != 0L) setAutoFocus(false)
        try { session?.pause() } catch (e: Exception) { setError("pause: ${e.javaClass.simpleName}: ${e.message}") }
        signalSurfaceInterrupt()
    }

    /** Call only once the GLSurfaceView is paused (no concurrent onDrawFrame). Never throws. */
    fun close() {
        rendering = false
        val s = session ?: return
        session = null
        if (recording.value) { runCatching { s.stopRecording() }; recording.value = false }
        try { s.pause() } catch (_: Exception) {}
        try { s.close() } catch (e: Exception) { setError("close: ${e.message}") }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        GLES20.glClearColor(0.1f, 0.1f, 0.1f, 1f)
        bg.create()
        lineRenderer.create()
        session?.setCameraTextureName(bg.textureId)
        // Nouvelle surface EGL (rotation, AndroidView recréée) : le repère précédent ne doit plus servir de référence à POSE_JUMP.
        signalSurfaceInterrupt()
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        GLES20.glViewport(0, 0, width, height)
        viewportW = width; viewportH = height; viewportChanged = true
    }


    private fun updateAim(s: Session, frame: Frame, state: TrackingState, reason: String?) {
        val cam = frame.camera
        if (!autoTorchChecked && state == TrackingState.TRACKING) { autoTorchChecked = true; if (lowLight(frame)) main.post { setTorch(true) } }
        if (state != TrackingState.TRACKING) {
            floorY = null
            aim.value = AimResult.NoTarget
            updateCounters(state, Triple(0, 0, 0))
            publishStats(state, reason, emptyList(), 0, ArPlaneDiagnose.stats(emptyList()), cameraY = 0.0, floorY = null)
            return
        }
        // Plane list sampled every 10 frames (getAllTrackables is costly); tracking state re-checked every frame.
        if (frameNo++ % 10 == 0L) {
            val all = s.getAllTrackables(Plane::class.java)
            planes = all.filter { it.subsumedBy == null }
            subsumedCount = all.count { it.subsumedBy != null }
        }
        val trackingPlanes = planes.filter { it.trackingState == com.google.ar.core.TrackingState.TRACKING }
        val p = cam.pose
        val cameraY = p.ty().toDouble()
        val descs = trackingPlanes.map { pl ->
            val c = pl.centerPose
            val src = when (pl.type) { Plane.Type.VERTICAL -> "AR_WALL"; Plane.Type.HORIZONTAL_DOWNWARD_FACING -> "AR_CEILING"; else -> "AR_PLANE" }
            val area = runCatching {
                val poly = pl.polygon
                if (poly == null) 0.0 else { poly.rewind(); ArGeometry.polygonAreaM2((0 until poly.limit()).map { poly.get(it).toDouble() }) }
            }.getOrDefault(0.0)
            PlaneFilter.Desc(V3(c.tx().toDouble(), c.ty().toDouble(), c.tz().toDouble()), src, area, pl)
        }
        // Sol = plan le plus bas dans la bande 1,2–1,6 m sous l'appareil ; une table plus haute n'est pas le sol.
        val detectedFloor = PlaneFilter.detectedFloorLevel(descs, cameraY)
        floorY = detectedFloor
        val nFloor = descs.count { PlaneFilter.roleOf(it, detectedFloor, cameraY) == PlaneFilter.Role.FLOOR }
        val counts = Triple(nFloor, trackingPlanes.count { it.type == Plane.Type.VERTICAL },
            trackingPlanes.count { it.type == Plane.Type.HORIZONTAL_DOWNWARD_FACING })
        updateCounters(state, counts)
        val diagnoseDescs = planes.map { pl ->
            val poly = pl.polygon
            val area = runCatching {
                if (poly == null) 0.0 else { poly.rewind(); ArGeometry.polygonAreaM2((0 until poly.limit()).map { poly.get(it).toDouble() }) }
            }.getOrDefault(0.0)
            ArPlaneDiagnose.PlaneDesc(pl.type.name, pl.trackingState.name, area, if (poly == null) 0 else poly.limit() / 2)
        }
        val diagnoseStats = ArPlaneDiagnose.stats(diagnoseDescs)
        publishStats(state, reason, planes, subsumedCount, diagnoseStats, cameraY, detectedFloor)
        val q = listOf(p.qx().toDouble(), p.qy().toDouble(), p.qz().toDouble(), p.qw().toDouble())
        // build 199 (point 6): aimed support from the camera elevation — ARCore pose quaternion (Tilt.fromArQuaternion,
        // same convention as SupportFromTilt.elevationFromForward), sensor rotation matrix as fallback. Hysteresis inside classify.
        val origin = V3(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble())
        val dir = Aim.forward(q)
        val elev = SupportFromTilt.elevationFromForward(dir) ?: sensorTiltDeg?.invoke()
        val tiltSupport = elev?.let { SupportFromTilt.classify(it, lastSupport) } ?: lastSupport ?: SupportFromTilt.Support.MUR
        // build 199 (point 2e): PlaneFilter drops detection dust (< 0,25 m²) and furniture (horizontal planes
        // 0,3–2,0 m above the lowest one = the floor) so a table no longer beats the floor in SOL aim.
        val candidates = PlaneFilter.forAim(descs, cameraY).map { d ->
            val pl = d.payload; val n = pl.centerPose.yAxis
            Aim.Plane(d.point, V3(n[0].toDouble(), n[1].toDouble(), n[2].toDouble()), d.source) { p ->
                pl.isPoseInPolygon(Pose.makeTranslation(p.x.toFloat(), p.y.toFloat(), p.z.toFloat()))
            }
        }
        // Near a wall/ceiling corner, the ray can already hit a ceiling while its angle still qualifies as a wall.
        val cornerHit = if (tiltSupport == SupportFromTilt.Support.MUR && elev != null && elev >= 15.0)
            Aim.resolve(origin, dir, candidates.filter { it.source in listOf("AR_WALL", "AR_CEILING") }, null, true, fallbacks = false) as? AimResult.Hit
        else null
        val support = if (cornerHit?.source == "AR_CEILING") SupportFromTilt.Support.PLAFOND else tiltSupport
        lastSupport = support
        if (aimSurface.value != support.name) aimSurface.value = support.name
        val ap = candidates.filter { it.source == SupportFromTilt.planeSource(support) }
        // 2f: visée PLAFOND — plafond virtuel à « sol + hauteur sous plafond » quand la hauteur est connue
        // (sol détecté, sinon l'estimation 1,4 m sous l'appareil ; la source du point reste AR_CEILING_ESTIMATED).
        // Build 262 : sol / plafond appris par la profondeur (moyenne glissante) avant les valeurs supposées 1,4 m / 2,5 m.
        val floorLevel = detectedFloor ?: depthFloorY ?: (origin.y - Aim.DEFAULT_CAMERA_HEIGHT_M)
        val virtualCeilingY = if (support == SupportFromTilt.Support.PLAFOND)
            (ceilingHeightM?.let { floorLevel + it } ?: depthCeilingY) else null
        // Retour terrain 22/11 : si ARCore n'a pas de plan mur/plafond, estimation d'après l'inclinaison
        // (source explicite AR_WALL_ESTIMATE / AR_CEILING_ESTIMATED), au lieu de « position à compléter ».
        val extras = when (support) {
            SupportFromTilt.Support.MUR -> listOf(Aim.wallEstimate(origin, dir))
            SupportFromTilt.Support.PLAFOND ->
                if (virtualCeilingY == null) listOf(Aim.ceilingEstimate(origin, floorLevel)) else emptyList()
            // SOL sans plan de sol détecté : le sol appris par la profondeur remplace « 1,4 m sous l'appareil » (reste une estimation).
            else -> if (detectedFloor == null) listOfNotNull(depthFloorY?.let { Aim.Plane(V3(origin.x, it, origin.z), Aim.UP, "AR_FLOOR_ESTIMATE") }) else emptyList()
        }
        var result = Aim.resolve(origin, dir, ap, lastObjectY, true,
            fallbacks = support == SupportFromTilt.Support.SOL, virtualCeilingY = virtualCeilingY, extraPlanes = extras)
        // Build 259 (retour terrain 24/11) : ARCore met longtemps à trouver le sol et ne détecte jamais le plafond ; tant qu'aucun plan
        // ne répond (visée = simple estimation), on mesure la distance au réticule avec la Depth API au lieu de supposer 1,4 m / 2,5 m.
        val needDepth = result == AimResult.ToComplete || (result is AimResult.Hit && Aim.isEstimate(result.source))
        if (needDepth) depthAimPoint(frame, origin, dir)?.takeIf { p ->
            support != SupportFromTilt.Support.PLAFOND || Aim.plausibleCeilingDepth(p.y, cameraY, floorLevel, ceilingHeightM)
        }?.let { p ->
            result = AimResult.Hit(p, Aim.SRC_DEPTH)
            when (support) {
                SupportFromTilt.Support.SOL -> depthFloorY = smoothY(depthFloorY, p.y)
                SupportFromTilt.Support.PLAFOND -> depthCeilingY = smoothY(depthCeilingY, p.y)
                else -> {}
            }
        }
        aim.value = result
    }

    // ---- Cibles imprimées (QR « LUMISITE-CIBLE:C07 »), demande terrain du 30/11 ----

    /** Dernière détection stable d'une cible : centre et axe x du QR dans le repère de session ARCore. */
    data class TargetSeen(val id: String, val center: V3, val xAxis: V3, val sizeM: Double, val seenMs: Long)

    /** Un QR peut être lu avant qu'ARCore puisse le situer en 3D. */
    enum class TargetPhase { WAITING_FOR_TRACKING, WAITING_FOR_GEOMETRY, STABILIZING, LOCALIZED }
    data class TargetRead(val id: String, val phase: TargetPhase, val seen: TargetSeen? = null)
    val targetRead = MutableStateFlow<TargetRead?>(null)
    @Volatile var targetsEnabled = true
    private val targetGeometryLock = Any()
    @Volatile private var targetFrameGeneration = 0L
    private var sightingsGeneration = 0L
    private var hadTargetTracking = false
    private var lastTargetScanMs = 0L
    private var lastTargetFrameNs = 0L
    private var lastTargetLogMs = 0L
    private val targetSightings = app.lumisite.core.compute.Targets.Sightings()
    private val qrReader = com.google.zxing.qrcode.QRCodeReader()

    /** Invalide aussi les lectures AprilTag encore en calcul sur une image de l'ancien repère. */
    fun invalidateTargetGeometry() = synchronized(targetGeometryLock) {
        targetFrameGeneration++
        targetRead.value = null
    }

    private fun publishTarget(generation: Long, read: TargetRead?) = synchronized(targetGeometryLock) {
        if (generation == targetFrameGeneration) targetRead.value = read
    }

    // ---- Cibles lues par leur AprilTag (06/12) : 4 à 5 fois plus loin que le QR, sans dépendre des surfaces vues par ARCore ----
    /** Cible située par le calcul, dans le repère de session ; [ms] : durée de la lecture. */
    private class TagSeen(val id: String, val center: V3, val xAxis: V3, val sizeM: Double, val distanceM: Double, val reprojectionPx: Double,
                          val ambiguous: Boolean, val atMs: Long, val ms: Long, val generation: Long)
    private val tagBusy = java.util.concurrent.atomic.AtomicBoolean(false)
    @Volatile private var tagSeen: TagSeen? = null
    private val tagPrefs by lazy { ctx.getSharedPreferences("cibles", Context.MODE_PRIVATE) }
    /**
     * La lecture par le calcul ne sert au calage qu'une fois vérifiée sur ce téléphone : trois fois de suite, elle doit tomber à moins
     * de 10 cm de la position que donne la lecture d'origine (QR projeté sur les surfaces d'ARCore). Mémorisé : c'est une propriété de
     * l'appareil (sens des axes de sa caméra), pas de la session. Avant cela, elle est seulement écrite au journal.
     */
    @Volatile private var tagTrusted: Boolean? = null
    private var tagAgreements = 0
    private var lastTagLogMs = 0L
    private fun tagIsTrusted(): Boolean = tagTrusted ?: tagPrefs.getBoolean("calcul_valide", false).also { tagTrusted = it }

    /** Image entière → fil d'arrière-plan : lecture des tags, position de la cible la plus grande à l'image. Une lecture à la fois. */
    private fun submitTagScan(y: ByteArray, w: Int, h: Int, frame: Frame, nowMs: Long, generation: Long) {
        val cam = frame.camera
        val pose = cam.pose
        val f = cam.imageIntrinsics.focalLength; val c = cam.imageIntrinsics.principalPoint
        val k = app.lumisite.core.compute.PlanarPose.Intrinsics(f[0].toDouble(), f[1].toDouble(), c[0].toDouble(), c[1].toDouble())
        // Verticale du monde vue par la caméra, dans le repère image (x à droite, y bas, z avant).
        val upCam = pose.inverse().rotateVector(floatArrayOf(0f, 1f, 0f))
        val up = V3(upCam[0].toDouble(), -upCam[1].toDouble(), -upCam[2].toDouble())
        tagExecutor.execute {
            try {
                val t0 = SystemClock.elapsedRealtime()
                val reading = app.lumisite.core.compute.AprilTagDetector.detect(app.lumisite.core.compute.AprilTagDetector.Gray(w, h, y))
                    .sortedByDescending { it.sidePx }.firstNotNullOfOrNull { app.lumisite.core.compute.TagTargets.read(it, k, up) }
                tagSeen = reading?.let { r ->
                    val p = app.lumisite.core.compute.PlanarPose.toArCamera(r.reference)
                    val x = app.lumisite.core.compute.PlanarPose.toArCamera(r.xAxis)
                    val wp = pose.transformPoint(floatArrayOf(p.x.toFloat(), p.y.toFloat(), p.z.toFloat()))
                    val wx = pose.rotateVector(floatArrayOf(x.x.toFloat(), x.y.toFloat(), x.z.toFloat()))
                    TagSeen(r.targetId, V3(wp[0].toDouble(), wp[1].toDouble(), wp[2].toDouble()), V3(wx[0].toDouble(), wx[1].toDouble(), wx[2].toDouble()),
                        app.lumisite.core.compute.TagTargets.sideM(r.tagId), r.distanceM, r.reprojectionPx, r.ambiguous,
                        nowMs, SystemClock.elapsedRealtime() - t0, generation)
                }
            } catch (e: Throwable) { DiagLog.e("CIBLE", "lecture AprilTag", e) } finally { tagBusy.set(false) }
        }
    }

    /** Compare la lecture par le calcul à la position d'origine de la même cible ; trois accords de suite l'autorisent pour le calage. */
    private fun currentTag(generation: Long, nowMs: Long, maxAgeMs: Long): TagSeen? =
        tagSeen?.takeIf { it.generation == generation && generation == targetFrameGeneration && nowMs - it.atMs <= maxAgeMs }

    private fun checkTagAgainst(id: String, center: V3, nowMs: Long, generation: Long) {
        val t = currentTag(generation, nowMs, 1_000)?.takeIf { it.id == id } ?: return
        val gap = t.center.distanceTo(center)
        if (tagIsTrusted()) {
            if (nowMs - lastTagLogMs > 3_000) { lastTagLogMs = nowMs
                DiagLog.i("CIBLE", "cible $id par son AprilTag : à %.2f m, écart à la lecture d'origine %.2f m, lecture %.1f px, %d ms".format(java.util.Locale.ROOT, t.distanceM, gap, t.reprojectionPx, t.ms)) }
            return
        }
        tagAgreements = if (gap < 0.10) tagAgreements + 1 else 0
        DiagLog.i("CIBLE", "cible $id par son AprilTag : à %.2f m, écart à la lecture d'origine %.2f m (%d accord(s) sur 3), lecture %.1f px, %d ms"
            .format(java.util.Locale.ROOT, t.distanceM, gap, tagAgreements, t.reprojectionPx, t.ms))
        if (tagAgreements >= 3) {
            tagTrusted = true; tagPrefs.edit().putBoolean("calcul_valide", true).apply()
            DiagLog.i("CIBLE", "Lecture des cibles par le calcul VALIDÉE sur ce téléphone : elle sert désormais au calage quand le QR est trop loin")
        }
    }

    /**
     * Le QR n'est pas lu ou pas situé (trop loin, pas de surface vue par ARCore) : la cible lue par son AprilTag prend le relais,
     * si cette lecture a été validée sur ce téléphone. Sinon, simple ligne au journal. Vrai si une cible a été publiée.
     */
    private fun tagFallback(nowMs: Long, tracking: Boolean, generation: Long): Boolean {
        if (!tracking) return false
        val t = currentTag(generation, nowMs, 700) ?: return false
        if (!tagIsTrusted()) {
            if (nowMs - lastTagLogMs > 3_000) { lastTagLogMs = nowMs
                DiagLog.i("CIBLE", "cible ${t.id} lue par son AprilTag à %.2f m (lecture %.1f px, %d ms) : observation seulement, lecture par le calcul pas encore validée sur ce téléphone (lire une fois une cible à moins de 1,5 m)"
                    .format(java.util.Locale.ROOT, t.distanceM, t.reprojectionPx, t.ms)) }
            return false
        }
        val center = targetSightings.add(t.id, t.center, nowMs)
        publishTarget(generation, if (center == null) TargetRead(t.id, TargetPhase.STABILIZING)
            else TargetRead(t.id, TargetPhase.LOCALIZED, TargetSeen(t.id, center, t.xAxis, t.sizeM, nowMs)))
        if (center != null && nowMs - lastTagLogMs > 3_000) { lastTagLogMs = nowMs
            DiagLog.i("CIBLE", "cible ${t.id} située par son AprilTag à %.2f m : centre (%.2f, %.2f, %.2f), lecture %.1f px%s, %d ms"
                .format(java.util.Locale.ROOT, t.distanceM, center.x, center.y, center.z, t.reprojectionPx, if (t.ambiguous) ", orientation incertaine" else "", t.ms)) }
        return true
    }
    private val qrHints = mapOf(com.google.zxing.DecodeHintType.TRY_HARDER to true)

    /**
     * Terrain 02/12 : la photo après chaque relevé ouvrait l'appareil photo système → application en pause → ARCore en pause,
     * puis reprise avec un saut de 0,1 à 0,7 m et une hauteur qui monte (1,0 → 3,9 m sur le bureau). La photo est désormais prise
     * dans l'image caméra d'ARCore, sans jamais quitter l'AR. [cb] reçoit le JPEG (ou null) sur un fil d'arrière-plan.
     */
    @Volatile private var stillRequest: ((ByteArray?) -> Unit)? = null
    /** [sharp] : texte à lire de près (étiquette), mise au point automatique le temps de la photo. Appelé hors du fil de rendu. */
    fun requestStill(sharp: Boolean = false, cb: (ByteArray?) -> Unit) {
        if (sharp) setAutoFocus(true)
        stillRequest = cb
    }

    @Volatile private var lastImageAtMs = 0L
    /** Vrai si ARCore a servi une image il y a moins d'une seconde : sinon [requestStill] ne répondrait jamais. */
    fun deliversImages(): Boolean = lastImageAtMs != 0L && android.os.SystemClock.elapsedRealtime() - lastImageAtMs < 1000

    @Volatile private var focusAutoSinceMs = 0L
    private val focusHandler = android.os.Handler(android.os.Looper.getMainLooper())

    /** Retour à la mise au point fixe depuis le fil principal : jamais session.configure() dans onDrawFrame. */
    private fun restoreFocus() {
        focusAutoSinceMs = 0L
        focusHandler.post { if (focusAutoSinceMs == 0L) setAutoFocus(false) }
    }

    private fun setAutoFocus(auto: Boolean) {
        val s = session ?: return
        runCatching {
            val c = s.config
            c.focusMode = if (auto) Config.FocusMode.AUTO else Config.FocusMode.FIXED
            s.configure(c)
        }.onSuccess { DiagLog.i("ARCORE", if (auto) "mise au point automatique (étiquette)" else "mise au point fixe") }
            .onFailure { DiagLog.e("ARCORE", "mise au point", it) }
        focusAutoSinceMs = if (auto) android.os.SystemClock.elapsedRealtime() else 0L
    }

    private fun serveStill(frame: Frame) {
        val cb = stillRequest ?: return
        // La mise au point automatique a besoin d'un instant avant que l'image soit nette.
        val since = focusAutoSinceMs
        if (since != 0L && android.os.SystemClock.elapsedRealtime() - since < STILL_FOCUS_MS) return
        val img = runCatching { frame.acquireCameraImage() }.getOrNull() ?: return
        stillRequest = null
        if (since != 0L) restoreFocus()
        val w = img.width; val h = img.height
        val nv21 = runCatching { toNv21(img) }.getOrNull()
        runCatching { img.close() }
        Thread {
            val jpeg = nv21?.let { data ->
                runCatching {
                    val out = java.io.ByteArrayOutputStream()
                    android.graphics.YuvImage(data, android.graphics.ImageFormat.NV21, w, h, null).compressToJpeg(android.graphics.Rect(0, 0, w, h), 92, out)
                    // image capteur en paysage ; l'appli est en portrait : rotation de 90°
                    val src = android.graphics.BitmapFactory.decodeByteArray(out.toByteArray(), 0, out.size())
                    val rot = android.graphics.Bitmap.createBitmap(src, 0, 0, src.width, src.height, android.graphics.Matrix().apply { postRotate(90f) }, true)
                    java.io.ByteArrayOutputStream().also { rot.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, it) }.toByteArray()
                }.getOrNull()
            }
            cb(jpeg)
        }.start()
    }

    private fun toNv21(img: android.media.Image): ByteArray {
        val w = img.width; val h = img.height
        val out = ByteArray(w * h * 3 / 2)
        val y = img.planes[0]; val yb = y.buffer
        var o = 0
        for (r in 0 until h) {
            val base = r * y.rowStride
            for (c in 0 until w) out[o++] = yb.get(base + c * y.pixelStride)
        }
        val u = img.planes[1]; val v = img.planes[2]; val ub = u.buffer; val vb = v.buffer
        for (r in 0 until h / 2) {
            for (c in 0 until w / 2) {
                out[o++] = vb.get(r * v.rowStride + c * v.pixelStride)
                out[o++] = ub.get(r * u.rowStride + c * u.pixelStride)
            }
        }
        return out
    }

    /** Dernière cible visible et située dans le repère AR courant. */
    fun visibleTarget(maxAgeMs: Long = 1_500): TargetSeen? = synchronized(targetGeometryLock) {
        val now = SystemClock.elapsedRealtime()
        targetRead.value?.seen?.takeIf { now - it.seenMs <= maxAgeMs }
    }

    /** ≈ 2,5 Hz : QR lu dans l'image CPU (luminance, demi-résolution), ses 3 motifs de repérage projetés sur les plans / la profondeur. */
    private fun detectTargets(frame: Frame, nowMs: Long, state: TrackingState, generation: Long) {
        if (generation != targetFrameGeneration) return
        val tracking = state == TrackingState.TRACKING
        if (sightingsGeneration != generation) {
            sightingsGeneration = generation
            targetSightings.clear()
            tagAgreements = 0
        }
        if (!targetsEnabled || state == TrackingState.STOPPED) {
            publishTarget(generation, null)
            return
        }
        val frameNs = frame.timestamp
        if (nowMs - lastTargetScanMs < 400 || frameNs == 0L || frameNs == lastTargetFrameNs) return
        lastTargetScanMs = nowMs
        val img = runCatching { frame.acquireCameraImage() }.getOrNull() ?: return
        lastTargetFrameNs = frameNs
        val step = 2
        val result = try {
            val pl = img.planes[0]; val buf = pl.buffer; val rs = pl.rowStride; val ps = pl.pixelStride
            val dw = img.width / step; val dh = img.height / step
            val y = ByteArray(dw * dh)
            for (j in 0 until dh) { val row = j * step * rs; for (i in 0 until dw) y[j * dw + i] = buf.get(row + i * step * ps) }
            if (tracking && tagBusy.compareAndSet(false, true)) {
                val ok = runCatching {
                    val fw = img.width; val fh = img.height
                    val full = ByteArray(fw * fh)
                    if (ps == 1) for (j in 0 until fh) { buf.position(j * rs); buf.get(full, j * fw, fw) }
                    else for (j in 0 until fh) { val row = j * rs; for (i in 0 until fw) full[j * fw + i] = buf.get(row + i * ps) }
                    submitTagScan(full, fw, fh, frame, nowMs, generation)
                }.isSuccess
                if (!ok) tagBusy.set(false)
            }
            val src = com.google.zxing.PlanarYUVLuminanceSource(y, dw, dh, 0, 0, dw, dh, false)
            runCatching { qrReader.decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(src)), qrHints) }.getOrNull()
        } finally { runCatching { img.close() } }
        qrReader.reset()
        val id = app.lumisite.core.compute.Targets.parse(result?.text)
        if (id == null) {
            if (!tagFallback(nowMs, tracking, generation)) publishTarget(generation, null)
            return
        }
        if (!tracking) {
            if (targetRead.value?.phase != TargetPhase.WAITING_FOR_TRACKING || targetRead.value?.id != id)
                DiagLog.i("CIBLE", "QR $id lu, suivi AR indisponible")
            publishTarget(generation, TargetRead(id, TargetPhase.WAITING_FOR_TRACKING))
            return
        }
        val world = result?.resultPoints.orEmpty().take(3).mapNotNull { p -> hitAtImagePixel(frame, p.x * step, p.y * step) }
        val pose = if (world.size == 3) app.lumisite.core.compute.Targets.pose(world[0], world[1], world[2]) else null
        // 04/12 : position de la cible par le calcul (PlanarPose), en OBSERVATION seulement — journalisée à côté de celle que donne
        // hitTest, pour être validée sur le terrain avant de servir au calage. Elle ne dépend pas des surfaces détectées par ARCore.
        val computed = runCatching { computedTarget(frame, result?.resultPoints.orEmpty(), step) }.getOrNull()
        if (pose == null) {
            if (targetRead.value?.phase != TargetPhase.WAITING_FOR_GEOMETRY || targetRead.value?.id != id) {
                DiagLog.i("CIBLE", "QR $id lu, géométrie 3D indisponible")
                computed?.let { c -> DiagLog.i("CIBLE", "cible $id par le calcul (sans géométrie ARCore) : centre (%.2f, %.2f, %.2f) à %.2f m de la caméra, lecture %.1f px"
                    .format(java.util.Locale.ROOT, c.center.x, c.center.y, c.center.z, c.distanceM, c.reprojectionPx)) }
            }
            if (!tagFallback(nowMs, tracking, generation)) publishTarget(generation, TargetRead(id, TargetPhase.WAITING_FOR_GEOMETRY))
            return
        }
        val center = targetSightings.add(id, pose.center, nowMs)
        publishTarget(generation, if (center == null) TargetRead(id, TargetPhase.STABILIZING)
            else TargetRead(id, TargetPhase.LOCALIZED, TargetSeen(id, center, pose.xAxis, pose.sizeM, nowMs)))
        if (center == null) return
        checkTagAgainst(id, center, nowMs, generation)
        if (nowMs - lastTargetLogMs > 3_000) {
            lastTargetLogMs = nowMs
            DiagLog.i("CIBLE", "cible $id vue : centre (%.2f, %.2f, %.2f) côté %.2f m".format(java.util.Locale.ROOT, center.x, center.y, center.z, pose.sizeM))
            computed?.let { c -> DiagLog.i("CIBLE", "cible $id par le calcul : centre (%.2f, %.2f, %.2f) à %.2f m de la caméra, écart au point projeté %.2f m, lecture %.1f px"
                .format(java.util.Locale.ROOT, c.center.x, c.center.y, c.center.z, c.distanceM, c.center.distanceTo(center), c.reprojectionPx)) }
        }
    }

    /** Centre de la cible dans le repère de session, calculé depuis l'image ; distance à la caméra et écart de lecture en pixels. */
    private class ComputedTarget(val center: V3, val distanceM: Double, val reprojectionPx: Double)

    /**
     * Les quatre points du QR rendus par ZXing (bas-gauche, haut-gauche, haut-droite, motif d'alignement), en pixels de l'image CPU
     * une fois multipliés par [step], les intrinsèques de cette image et la pose physique de la caméra donnent le centre du QR
     * dans le repère de session. Null sans motif d'alignement (QR trop petit ou trop incliné) ou si le calcul échoue.
     */
    private fun computedTarget(frame: Frame, points: Array<out com.google.zxing.ResultPoint>, step: Int): ComputedTarget? {
        if (points.size < 4) return null
        val cam = frame.camera
        val intr = cam.imageIntrinsics
        val f = intr.focalLength; val c = intr.principalPoint
        val k = app.lumisite.core.compute.PlanarPose.Intrinsics(f[0].toDouble(), f[1].toDouble(), c[0].toDouble(), c[1].toDouble())
        val img = points.take(4).map { (it.x * step).toDouble() to (it.y * step).toDouble() }
        val p = app.lumisite.core.compute.PlanarPose.solve(app.lumisite.core.compute.PlanarPose.Sheet.qrPoints, img, k) ?: return null
        val local = app.lumisite.core.compute.PlanarPose.toArCamera(p.center)
        val w = cam.pose.transformPoint(floatArrayOf(local.x.toFloat(), local.y.toFloat(), local.z.toFloat()))
        return ComputedTarget(V3(w[0].toDouble(), w[1].toDouble(), w[2].toDouble()), p.distanceM, p.reprojectionPx)
    }

    /** Pixel de l'image CPU → vue → hitTest ARCore (plan ou point de profondeur) ; null si rien n'est touché. */
    private fun hitAtImagePixel(frame: Frame, x: Float, y: Float): V3? {
        val out = FloatArray(2)
        frame.transformCoordinates2d(Coordinates2d.IMAGE_PIXELS, floatArrayOf(x, y), Coordinates2d.VIEW, out)
        val hit = frame.hitTest(out[0], out[1]).firstOrNull { h ->
            val t = h.trackable
            (t is Plane && t.isPoseInPolygon(h.hitPose)) || t is com.google.ar.core.DepthPoint
        } ?: return null
        val p = hit.hitPose
        return V3(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble())
    }

    /** Sol / plafond mesurés par la profondeur (repère de session ARCore), lissés ; null tant qu'aucune mesure. */
    @Volatile private var depthFloorY: Double? = null
    @Volatile private var depthCeilingY: Double? = null

    /** Moyenne glissante (20 % de la nouvelle mesure) ; un saut > 0,6 m est ignoré (meuble, personne dans le champ). */
    private fun smoothY(old: Double?, y: Double): Double = when {
        old == null -> y
        kotlin.math.abs(y - old) > 0.6 -> old
        else -> old * 0.8 + y * 0.2
    }

    /** Depth API distance at the image centre (median of a 5×5 window, 0,2–12 m) along the camera axis, or null when unavailable. */
    private fun depthAimPoint(frame: Frame, origin: V3, dir: V3): V3? {
        if (!depthSupported) return null
        val img = runCatching { frame.acquireDepthImage16Bits() }.getOrNull() ?: return null
        try {
            val plane = img.planes[0]
            val buf = plane.buffer.order(ByteOrder.nativeOrder())
            val cx = img.width / 2; val cy = img.height / 2
            val mm = ArrayList<Int>(25)
            for (dy in -2..2) for (dx in -2..2) {
                val x = (cx + dx).coerceIn(0, img.width - 1); val y = (cy + dy).coerceIn(0, img.height - 1)
                val v = buf.getShort(y * plane.rowStride + x * plane.pixelStride).toInt() and 0xFFFF
                if (v in 200..12_000) mm.add(v)
            }
            if (mm.size < 8) return null
            mm.sort()
            val d = mm[mm.size / 2] / 1000.0
            return origin + dir.unit() * d
        } catch (_: Exception) { return null } finally { runCatching { img.close() } }
    }

    private fun updateCounters(state: TrackingState, counts: Triple<Int, Int, Int>) {
        val effective = if (state == TrackingState.TRACKING) counts else Triple(0, 0, 0)
        val countsNowMs = SystemClock.elapsedRealtime()
        if (countsNowMs - lastCountsMs >= 500L) {
            lastCountsMs = countsNowMs
            if (planeCounts.value != effective) planeCounts.value = effective
            if (planeCount.value != effective.first) planeCount.value = effective.first
        }
    }

    private fun publishStats(state: TrackingState, reason: String?, allPlanes: List<Plane>, subsumed: Int, st: ArPlaneDiagnose.Stats, cameraY: Double, floorY: Double?) {
        // Rate-limit before building the snapshot: avoid allocating maps/formatted strings on every GL frame.
        val nowMs = SystemClock.elapsedRealtime()
        val publish = nowMs - lastStatsMs >= 500L
        val log = nowMs - lastStatsLogMs >= 2_000L
        if (!publish && !log) return
        if (publish) lastStatsMs = nowMs
        if (log) lastStatsLogMs = nowMs
        val snapshot = ArPlaneStats(
            trackingState = state.name,
            failureReason = reason,
            depthSupported = depthSupported,
            depthActive = depthModeName,
            totalPlanes = allPlanes.size,
            trackingPlanes = st.trackingPlanes,
            subsumedPlanes = subsumed,
            byType = st.byType,
            byState = st.byState,
            validPolygons = st.validPolygons,
            invalidPolygons = st.invalidPolygons,
            minAreaM2 = st.minAreaM2,
            maxAreaM2 = st.maxAreaM2,
            avgAreaM2 = st.avgAreaM2,
            rendererGotPolygons = st.rendererGotPolygons,
            cameraYM = cameraY,
            floorYM = floorY,
        )
        if (publish) planeStats.value = snapshot
        if (log) DiagLog.i("ARCORE_DIAG", "tracking=${snapshot.trackingState}${snapshot.failureReason?.let { " reason=$it" } ?: ""} " +
                "depth=${snapshot.depthActive} supported=${snapshot.depthSupported} " +
                "planes=${snapshot.totalPlanes} tracking=${snapshot.trackingPlanes} subsumed=${snapshot.subsumedPlanes} " +
                "type=${snapshot.byType} state=${snapshot.byState} " +
                "polyValid=${snapshot.validPolygons} polyInvalid=${snapshot.invalidPolygons} " +
                "area=${"%.2f".format(snapshot.minAreaM2)}..${"%.2f".format(snapshot.maxAreaM2)} avg=${"%.2f".format(snapshot.avgAreaM2)} " +
                "cameraY=${"%.2f".format(snapshot.cameraYM)} floorY=${snapshot.floorYM?.let { "%.2f".format(it) } ?: "null"} " +
                "depthFloorY=${depthFloorY?.let { "%.2f".format(it) } ?: "null"} depthCeilingY=${depthCeilingY?.let { "%.2f".format(it) } ?: "null"} " +
                "aim=${(aim.value as? AimResult.Hit)?.source ?: aim.value?.javaClass?.simpleName} " +
                "rendererGotPolygons=${snapshot.rendererGotPolygons}")
    }

    @Suppress("DEPRECATION")
    private fun displayRotation(): Int =
        (ctx.getSystemService(Context.WINDOW_SERVICE) as WindowManager).defaultDisplay?.rotation ?: Surface.ROTATION_0

    override fun onDrawFrame(gl: GL10?) {
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        if (!rendering) return
        val s = session ?: return
        if (viewportChanged) { s.setDisplayGeometry(displayRotation(), viewportW, viewportH); viewportChanged = false }
        s.setCameraTextureName(bg.textureId)
        val generation = targetFrameGeneration
        val frame: Frame = try { s.update() } catch (e: Exception) {
            invalidateTargetGeometry()
            signalSurfaceInterrupt()
            setError("update: ${e.javaClass.simpleName}: ${e.message}")
            return
        }
        bg.draw(frame)
        val cam = frame.camera
        val nowMs = SystemClock.elapsedRealtime()
        val reason = cam.trackingFailureReason.name.takeIf { it != "NONE" }
        val state = when (cam.trackingState) {
            com.google.ar.core.TrackingState.TRACKING -> { everTracked = true; pausedSinceMs = null; TrackingState.TRACKING }
            com.google.ar.core.TrackingState.PAUSED -> {
                if (!everTracked) TrackingState.INITIALIZING else {
                    val since = pausedSinceMs ?: nowMs.also { pausedSinceMs = it }
                    if (nowMs - since < degradedWindowMs) TrackingState.DEGRADED else TrackingState.LOST
                }
            }
            else -> TrackingState.STOPPED
        }
        val f = stamps()
        val pose = if (state == TrackingState.TRACKING && f != null) {
            val p = cam.pose
            PoseSample(
                f.now(sensorNs = frame.timestamp),
                listOf(p.tx().toDouble(), p.ty().toDouble(), p.tz().toDouble()),
                listOf(p.qx().toDouble(), p.qy().toDouble(), p.qz().toDouble(), p.qw().toDouble()),
                state, null,
            )
        } else null
        if (state == TrackingState.TRACKING) runCatching {
            val a = frame.androidSensorPose
            onSensorPose?.invoke(frame.timestamp, doubleArrayOf(a.qx().toDouble(), a.qy().toDouble(), a.qz().toDouble(), a.qw().toDouble()))
        }
        val targetTracking = state == TrackingState.TRACKING && targetsEnabled
        val targetTrackingInterrupted = hadTargetTracking && !targetTracking
        hadTargetTracking = targetTracking
        if (targetTrackingInterrupted) invalidateTargetGeometry()
        runCatching { updateAim(s, frame, state, reason) }.onFailure { aim.value = AimResult.NoTarget }
        // Le contrôleur vérifie les sauts avant la publication des cibles de cette image.
        if (onFrame(pose, state, reason)) {
            val scanGeneration = if (targetTrackingInterrupted) targetFrameGeneration else generation
            runCatching { detectTargets(frame, nowMs, state, scanGeneration) }.onFailure { publishTarget(scanGeneration, null) }
        }
        if (frame.timestamp != 0L) lastImageAtMs = android.os.SystemClock.elapsedRealtime()
        runCatching { serveStill(frame) }.onFailure { stillRequest = null; if (focusAutoSinceMs != 0L) restoreFocus() }
        runCatching { updateAnchors(s, nowMs) }
        // 2c: anchors (calibration flags, luminaires) stay drawn — grey, at their last known pose — while the tracking is
        // PAUSED/degraded; only STOPPED removes them. Plane outlines are only drawn while TRACKING (they would freeze too).
        if (state == TrackingState.STOPPED) {
            if (screenLabels.value.isNotEmpty()) screenLabels.value = emptyList()
        } else runCatching {
            val live = state == TrackingState.TRACKING
            val za = cam.pose.zAxis
            val forward = V3(-za[0].toDouble(), -za[1].toDouble(), -za[2].toDouble())
            val labels = lineRenderer.draw(
                cam, viewportW, viewportH,
                if (arCoreEdgesOn.value && live) planes.filter { it.trackingState == com.google.ar.core.TrackingState.TRACKING } else emptyList(),
                anchors.filter { (id, a) -> a.trackingState != com.google.ar.core.TrackingState.STOPPED && anchorKinds[id] != AnchorKind.GROUP }
                    .map { (id, a) -> Mark(id, anchorKinds.getValue(id), V3(a.pose.tx().toDouble(), a.pose.ty().toDouble(), a.pose.tz().toDouble()),
                        live && a.trackingState == com.google.ar.core.TrackingState.TRACKING) },
                rawPolygonsOn.value,
                if (contoursOn.value && live) siteContours else emptyList(),
                measureA.value, measureB.value,
                catalog, luminaireMeta, forward,
            )
            if (screenLabels.value != labels) screenLabels.value = labels
        }
    }
}

/** Minimal external-OES camera background renderer (adapted from the ARCore samples, Apache-2.0). */
private fun ArTracker.lowLight(frame: Frame): Boolean {
    val le = frame.lightEstimate
    if (le.state != LightEstimate.State.VALID) return false
    // pixelIntensity is 0 (black) … 1 (saturated). HDR main-light units were far too low in a bright
    // office, so the torch came on by default (retour terrain 22/11, build 230).
    @Suppress("DEPRECATION")
    return le.pixelIntensity < 0.12f
}

private const val STILL_FOCUS_MS = 900L

private fun ArTracker.applyTorchInternal(s: Session, on: Boolean) {
    val c = s.config
    c.flashMode = if (on) Config.FlashMode.TORCH else Config.FlashMode.OFF
    s.configure(c)
}

private class BackgroundRenderer {
    var textureId = -1; private set
    private var program = 0
    private var posAttr = 0; private var texAttr = 0
    private val quad: FloatBuffer = floatBuffer(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f))
    private val tex: FloatBuffer = floatBuffer(FloatArray(8))

    fun create() {
        val t = IntArray(1); GLES20.glGenTextures(1, t, 0); textureId = t[0]
        val target = GLES11Ext.GL_TEXTURE_EXTERNAL_OES
        GLES20.glBindTexture(target, textureId)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(target, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        val vs = """attribute vec4 a_Position; attribute vec2 a_TexCoord; varying vec2 v_TexCoord;
            void main() { gl_Position = a_Position; v_TexCoord = a_TexCoord; }"""
        val fs = """#extension GL_OES_EGL_image_external : require
            precision mediump float; varying vec2 v_TexCoord; uniform samplerExternalOES sTexture;
            void main() { gl_FragColor = texture2D(sTexture, v_TexCoord); }"""
        program = GLES20.glCreateProgram()
        GLES20.glAttachShader(program, shader(GLES20.GL_VERTEX_SHADER, vs))
        GLES20.glAttachShader(program, shader(GLES20.GL_FRAGMENT_SHADER, fs))
        GLES20.glLinkProgram(program)
        posAttr = GLES20.glGetAttribLocation(program, "a_Position")
        texAttr = GLES20.glGetAttribLocation(program, "a_TexCoord")
    }

    fun draw(frame: Frame) {
        if (frame.hasDisplayGeometryChanged()) {
            quad.position(0); tex.position(0)
            frame.transformCoordinates2d(Coordinates2d.OPENGL_NORMALIZED_DEVICE_COORDINATES, quad, Coordinates2d.TEXTURE_NORMALIZED, tex)
        }
        if (frame.timestamp == 0L) return
        quad.position(0); tex.position(0)
        GLES20.glDisable(GLES20.GL_DEPTH_TEST); GLES20.glDepthMask(false)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES11Ext.GL_TEXTURE_EXTERNAL_OES, textureId)
        GLES20.glVertexAttribPointer(posAttr, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glVertexAttribPointer(texAttr, 2, GLES20.GL_FLOAT, false, 0, tex)
        GLES20.glEnableVertexAttribArray(posAttr); GLES20.glEnableVertexAttribArray(texAttr)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        GLES20.glDisableVertexAttribArray(posAttr); GLES20.glDisableVertexAttribArray(texAttr)
        GLES20.glDepthMask(true); GLES20.glEnable(GLES20.GL_DEPTH_TEST)
    }

    private fun shader(type: Int, src: String): Int = GLES20.glCreateShader(type).also {
        GLES20.glShaderSource(it, src); GLES20.glCompileShader(it)
    }

    private fun floatBuffer(a: FloatArray): FloatBuffer =
        ByteBuffer.allocateDirect(a.size * 4).order(ByteOrder.nativeOrder()).asFloatBuffer().apply { put(a); position(0) }
}

/**
 * v176c stripped AR (decision 3): lines only, no fill, no point cloud, no text. build 199 (point 2d): the lines are
 * the intersections of detected planes — plinthes sol∩mur, angles mur∩mur, mur∩plafond — bounded by both polygons
 * and coloured by type (sol vert, murs bleu, plafond violet), plus orange calibration flags and luminaire symbols at
 * local anchors. Raw ARCore polygon outlines only when the diagnostic setting is on. Behaviour read in ARCore's
 * hello_ar_java PlaneRenderer (Apache-2.0, see NOTICE), reimplemented with app.lumisite.core.compute.ArGeometry.
 */
private class LineRenderer {
    private var program = 0; private var aPos = 0; private var uMvp = 0; private var uColor = 0
    private val proj = FloatArray(16); private val view = FloatArray(16); private val vp = FloatArray(16)
    private val model = FloatArray(16)

    fun create() {
        fun shader(type: Int, src: String) = GLES20.glCreateShader(type).also { GLES20.glShaderSource(it, src); GLES20.glCompileShader(it) }
        program = GLES20.glCreateProgram().also {
            GLES20.glAttachShader(it, shader(GLES20.GL_VERTEX_SHADER, "uniform mat4 u_Mvp; attribute vec3 a_Pos; void main() { gl_Position = u_Mvp * vec4(a_Pos, 1.0); }"))
            GLES20.glAttachShader(it, shader(GLES20.GL_FRAGMENT_SHADER, "precision mediump float; uniform vec4 u_Color; void main() { gl_FragColor = u_Color; }"))
            GLES20.glLinkProgram(it)
        }
        aPos = GLES20.glGetAttribLocation(program, "a_Pos"); uMvp = GLES20.glGetUniformLocation(program, "u_Mvp"); uColor = GLES20.glGetUniformLocation(program, "u_Color")
    }

    private fun lines(mode: Int, pts: List<V3>, r: Float, g: Float, b: Float) {
        if (pts.size < 2) return
        val buf = ByteBuffer.allocateDirect(pts.size * 12).order(ByteOrder.nativeOrder()).asFloatBuffer()
        pts.forEach { buf.put(it.x.toFloat()); buf.put(it.y.toFloat()); buf.put(it.z.toFloat()) }
        buf.position(0)
        GLES20.glUniform4f(uColor, r, g, b, 1f)
        GLES20.glVertexAttribPointer(aPos, 3, GLES20.GL_FLOAT, false, 0, buf)
        GLES20.glDrawArrays(mode, 0, pts.size)
    }

    private fun segments(s: List<Pair<V3, V3>>, r: Float, g: Float, b: Float) = lines(GLES20.GL_LINES, s.flatMap { listOf(it.first, it.second) }, r, g, b)

    /** build 199 (point 2d): edge colour by plane type — sol vert, murs bleu, plafond violet. An edge takes the
     *  colour of its higher plane (plafond > mur > sol): plinthe sol∩mur en bleu, angle mur∩mur en bleu,
     *  rencontre mur∩plafond en violet. */
    private fun rank(t: Plane.Type) = when (t) { Plane.Type.HORIZONTAL_DOWNWARD_FACING -> 2; Plane.Type.VERTICAL -> 1; else -> 0 }
    private fun color(t: Plane.Type) = when (t) {
        Plane.Type.HORIZONTAL_DOWNWARD_FACING -> Triple(0.75f, 0.4f, 1f)
        Plane.Type.VERTICAL -> Triple(0.25f, 0.55f, 1f)
        else -> Triple(0.2f, 0.9f, 0.35f)
    }

    fun draw(
        cam: com.google.ar.core.Camera, widthPx: Int, heightPx: Int,
        planes: List<Plane>, marks: List<ArTracker.Mark>, rawPolygons: Boolean,
        siteRings: List<List<V3>>, measureA: V3?, measureB: V3?,
        catalog: LsCatalog?, luminaireMeta: Map<String, Pair<String?, String?>>, forward: V3,
    ): List<ArTracker.ScreenLabel> {
        val labels = ArrayList<ArTracker.ScreenLabel>()
        if (program == 0) return labels
        val hasMeasure = measureA != null && measureB != null
        if (planes.isEmpty() && marks.isEmpty() && siteRings.isEmpty() && !hasMeasure) return labels
        cam.getProjectionMatrix(proj, 0, 0.05f, 100f); cam.getViewMatrix(view, 0)
        android.opengl.Matrix.multiplyMM(vp, 0, proj, 0, view, 0)
        val viewProj = DoubleArray(16) { vp[it].toDouble() }
        fun project(p: V3) = ArGeometry.project(viewProj, p, widthPx, heightPx)
        GLES20.glUseProgram(program)
        GLES20.glUniformMatrix4fv(uMvp, 1, false, vp, 0)
        GLES20.glLineWidth(3f)
        GLES20.glEnableVertexAttribArray(aPos)
        val wps = planes.mapNotNull { pl ->
            val poly = pl.polygon ?: return@mapNotNull null
            poly.rewind()
            val xz = (0 until poly.limit()).map { poly.get(it).toDouble() }
            if (xz.size < 6) return@mapNotNull null
            pl.centerPose.toMatrix(model, 0)
            val c = pl.centerPose; val n = c.yAxis
            Triple(ArGeometry.PlaneEq(V3(c.tx().toDouble(), c.ty().toDouble(), c.tz().toDouble()), V3(n[0].toDouble(), n[1].toDouble(), n[2].toDouble())),
                ArGeometry.polygonToWorld(DoubleArray(16) { model[it].toDouble() }, xz), pl.type)
        }
        for (i in wps.indices) for (j in i + 1 until wps.size) {
            val (eqA, polyA, ta) = wps[i]; val (eqB, polyB, tb) = wps[j]
            val seg = ArGeometry.edgeSegment(eqA, polyA, eqB, polyB) ?: continue
            val (r, g, b) = color(if (rank(ta) >= rank(tb)) ta else tb)
            segments(listOf(seg), r, g, b)
        }
        if (rawPolygons) for ((_, world, t) in wps) {
            lines(GLES20.GL_LINE_LOOP, world, 1f, 1f, 1f)
            if (t == Plane.Type.VERTICAL) segments(ArGeometry.verticalEdges(world), 1f, 1f, 1f)
        }
        // Contours du site / bâtiment / zones, recalés (cyan).
        for (ring in siteRings) {
            if (ring.size >= 2) lines(GLES20.GL_LINE_STRIP, ring, 0.2f, 0.95f, 0.95f)
        }
        val (right, up) = ArSymbols.billboardAxes(forward)
        for (mark in marks) {
            val grey = !mark.live
            val dim = if (grey) 0.55f else 1f
            when (mark.kind) {
                ArTracker.AnchorKind.FLAG -> segments(ArGeometry.flag(mark.at), dim, if (grey) 0.55f else 0.6f, if (grey) 0.55f else 0f)
                ArTracker.AnchorKind.LUMINAIRE -> {
                    val meta = luminaireMeta[mark.id]
                    val segs = if (catalog != null && meta != null) {
                        val prims = app.lumisite.core.catalog.LsSymbols.glyph(meta.first)
                        ArSymbols.segments(prims, mark.at, right, up)
                    } else ArGeometry.luminaire(mark.at)
                    segments(segs, dim, if (grey) 0.55f else 0.85f, if (grey) 0.55f else 0f)
                    val text = meta?.second?.takeIf { it.isNotBlank() }
                    if (text != null) project(mark.at + V3(0.0, 0.18, 0.0))?.let { (x, y) ->
                        labels += ArTracker.ScreenLabel(x.toFloat(), y.toFloat(), text)
                    }
                }
                ArTracker.AnchorKind.GROUP -> {}
            }
        }
        if (measureA != null && measureB != null) {
            GLES20.glLineWidth(5f)
            segments(ArMeasure.line(measureA, measureB), 1f, 0.92f, 0.2f)
            GLES20.glLineWidth(3f)
            val (at, text) = ArMeasure.label(measureA, measureB)
            project(at)?.let { (x, y) -> labels += ArTracker.ScreenLabel(x.toFloat(), y.toFloat(), text) }
        }
        GLES20.glDisableVertexAttribArray(aPos)
        return labels
    }
}

/**
 * Debug-only ARCore dataset recording and playback (task 2, tests on the development Pixel 7):
 *   adb shell am start -n app.lumisite.android/.MainActivity --es arcore_playback /sdcard/Android/data/app.lumisite.android/files/arcore/x.mp4
 *   adb shell am start -n app.lumisite.android/.MainActivity --es arcore_record auto   (→ files/arcore/rec-<date>.mp4)
 * Ignored in non-debug builds. Playback shows a visible « PLAYBACK » badge on the Session screen.
 */
object ArDebug {
    @Volatile var playbackPath: String? = null
    @Volatile var recordPath: String? = null

    fun fromIntent(ctx: Context, intent: android.content.Intent?, debug: Boolean) {
        if (!debug || intent == null) return
        intent.getStringExtra("arcore_playback")?.takeIf { it.isNotBlank() }?.let { playbackPath = it }
        intent.getStringExtra("arcore_record")?.takeIf { it.isNotBlank() }?.let { v ->
            recordPath = if (v == "auto") java.io.File(ctx.getExternalFilesDir("arcore"),
                "rec-${java.text.SimpleDateFormat("yyyyMMdd-HHmmss", java.util.Locale.ROOT).format(java.util.Date())}.mp4").path else v
        }
        if (playbackPath != null || recordPath != null) DiagLog.i("ARCORE", "Mode debug : playback=$playbackPath record=$recordPath")
    }
}

/** Réglages > Diagnostic : préférences persistées, relues à l'ouverture de chaque session. */
object ArDiagnose {
    private const val FILE = "lumisite_ar"
    /** « Polygones ARCore bruts » : affiche les contours de polygones en blanc sous les arêtes, pour diagnostiquer la détection. */
    fun rawPolygons(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("polygones_bruts", false)
    fun setRawPolygons(ctx: Context, on: Boolean) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("polygones_bruts", on).apply()
}
