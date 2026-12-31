package app.lumisite.android

import app.lumisite.core.model.ControlPointRemoved
import app.lumisite.core.model.ControlPointEvent
import app.lumisite.core.model.CalibrationMethod
import app.lumisite.core.geo.Similarity2D
import app.lumisite.core.geo.Angles
import app.lumisite.core.geo.Vec2
import app.lumisite.core.position.SolverSettings
import app.lumisite.core.position.Solution
import app.lumisite.core.position.GnssQuality
import app.lumisite.core.position.GnssObservation
import app.lumisite.core.position.GnssClassifier
import app.lumisite.core.position.ControlPoint
import app.lumisite.core.position.CalibrationSolver
import app.lumisite.core.position.CalibrationQuality
import app.lumisite.core.position.ControlPointCheck
import app.lumisite.core.position.TwoMarkerRecal
import app.lumisite.core.position.FrameYaw
import app.lumisite.core.position.FrameYawWindow
import app.lumisite.core.position.GyroHeading
import app.lumisite.core.position.Orientation
import app.lumisite.core.position.SiteTarget
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.position.TargetNetworks
import android.content.Context
import android.util.AtomicFile
import app.lumisite.android.capture.ArTracker
import app.lumisite.android.capture.GpsRecorder
import app.lumisite.android.capture.SensorRecorder
import app.lumisite.android.data.AndroidClock
import app.lumisite.android.data.CatalogStore
import app.lumisite.core.catalog.CatalogEntry
import app.lumisite.core.catalog.EquipmentCatalog
import app.lumisite.core.catalog.LsCatalog
import app.lumisite.core.catalog.LsItem
import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.compute.PoseJump
import app.lumisite.core.compute.PoseJumpPolicy
import app.lumisite.core.compute.ArSiteOverlays
import app.lumisite.core.compute.ArSymbols
import app.lumisite.core.compute.Aim
import app.lumisite.core.compute.AimResult
import app.lumisite.core.compute.Triangulation
import app.lumisite.core.compute.V3
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.jsonPrimitive
import app.lumisite.android.data.DeviceInfo
import app.lumisite.android.data.Ids
import app.lumisite.android.data.Repository
import app.lumisite.core.compute.Calibrator
import app.lumisite.core.compute.CorrectedPoint
import app.lumisite.core.compute.PoseGeometry
import app.lumisite.core.compute.Relocalizer
import app.lumisite.core.compute.TrajectoryCorrector
import app.lumisite.core.geo.CrsInfo
import app.lumisite.core.geo.Enu
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.journal.SessionJournal
import app.lumisite.core.model.StreamStateEvent
import app.lumisite.android.data.DiagLog
import app.lumisite.android.data.BootInfo
import app.lumisite.core.export.sha256
import app.lumisite.core.session.ControlPointPolicy
import app.lumisite.core.session.UndoPolicy
import app.lumisite.core.survey.Shapes
import app.lumisite.core.model.Attachment
import app.lumisite.core.model.ShapeStyle
import app.lumisite.core.model.ShapeEvent
import app.lumisite.core.export.GeoJsonSeqWriter
import java.io.File
import app.lumisite.core.journal.SessionReader
import app.lumisite.core.model.AudioDetection
import app.lumisite.core.model.CalibrationEvent
import app.lumisite.core.model.DxfHint
import app.lumisite.core.model.GpsFix
import app.lumisite.core.model.GpsStatusSample
import app.lumisite.core.model.LocalObservation
import app.lumisite.core.model.PoseSample
import app.lumisite.core.model.ReferencePoint
import app.lumisite.core.model.RelocalizationEvent
import app.lumisite.core.model.SessionEvent
import app.lumisite.core.model.SessionHeader
import app.lumisite.core.model.SessionStarted
import app.lumisite.core.model.SessionStopped
import app.lumisite.core.model.Site
import app.lumisite.core.model.SurveyEvent
import app.lumisite.core.model.SyncEvent
import app.lumisite.core.model.SyncMethod
import app.lumisite.core.model.SyncRole
import app.lumisite.core.model.TimeBaseAdded
import app.lumisite.core.model.TrackingState
import app.lumisite.core.model.TrackingStateChanged
import app.lumisite.core.time.StampFactory
import app.lumisite.core.time.TimeBase
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** Snapshot of the live session for the UI. */
data class LiveState(
    val tracking: TrackingState = TrackingState.UNAVAILABLE,
    val trackingReason: String? = null,
    val arStatus: String = "",
    val lastPose: PoseSample? = null,
    val lastGps: GpsFix? = null,
    val gpsStatus: Map<String, String> = emptyMap(),
    val poseCount: Int = 0,
    val imuCount: Long = 0,
    val events: List<SessionEvent> = emptyList(),
    /** Derived trajectory (with calibration + relocalizations) split into continuous TRACKING segments. */
    val trajectory: List<List<CorrectedPoint>> = emptyList(),
    /** Same raw poses with the first calibration only (no relocalization), for comparison. */
    val uncorrected: List<List<CorrectedPoint>> = emptyList(),
    val currentSite: Enu? = null,
    val distanceSinceFixM: Double? = null,
    val pendingCalibrationA: LocalObservation? = null,
    val message: String? = null,
    /** Last valid AR position (TRACKING + calibrated), its wall time and the camera heading then (stage 2.8). */
    val lastArSite: Enu? = null,
    val lastArValidMs: Long? = null,
    val lastHeadingDeg: Double? = null,
    /** Marker left on the plan by Calibrer / Capturer A (stage 2.9). */
    val calibMark: CalibMark? = null,
    /** D7 classification of the GNSS and why (shown, journaled; never injected into the AR position). */
    val gnssQuality: GnssQuality = GnssQuality.INUTILISABLE,
    val gnssReasons: List<String> = emptyList(),
    /** D3–D5: last solution of the calibration / relocalization tables (residual and status of every row). */
    val controlSolution: Solution? = null,
    /** Décision A: last contradictory point refused, that the user may force (« Recaler quand même »). */
    val forcible: ForcibleControlPoint? = null,
    /** 2f: hauteur sous plafond du site (saisie/mesure dans Session > Calibrer), affichée et utilisée par la visée PLAFOND. */
    val ceilingHeightM: Double? = null,
    val aimCue: AimCue? = null,
)

data class AimCue(val text: String, val complete: Boolean = false)

/** A point refused as contradictory, kept until the user forces it, adds another point or clears the table. */
data class ForcibleControlPoint(val kind: String, val ref: ReferencePoint, val headingDeg: Double?, val headingSource: String?,
                                val headingCorrectionDeg: Double?, val note: String?, val refusal: ControlPointCheck.Refusal,
                                /** Phone pose when the user confirmed the point (forcing later must not use a newer pose). */
                                val pose: PoseSample,
                                /** v176c: point aimed at with the reticle when the user confirmed the point (null = phone pose). */
                                val aimed: PoseSample? = null, val aimSource: String? = null)

/** One row of Session > Calibrer / Recaler > tableau. */
data class ControlRow(val n: Int, val e: ControlPointEvent, val residualM: Double?, val status: String)

/** Debug/CI only: synthetic AR poses (Maestro launchApp argument simuler_pose_ar = true; the emulator has no ARCore). */
object DebugFlags { @Volatile var simulatedPoses = false }

/** Phone position (site frame) and camera direction at the moment of a calibration. */
data class CalibMark(val site: Enu, val headingDeg: Double?, val label: String)

/**
 * Orchestrates capture for one field session: journal (append-only, local), AR poses, IMU, GPS, and the
 * user events (calibration, relocalization, survey, sync). Business rules live in :core.
 */
const val NO_POSITION = "Suivi ou calibration manquant : touchez la carte ou cochez la position manuelle."

/** Payload des relevés du catalogue 2.0 (codes LS_*) : ls_code, ls_label, ls_famille, calque, bloc_dwg. */
const val LS_PAYLOAD_SCHEMA = "lumisite-equipment/2"

class SessionController(private val ctx: Context, private val repo: Repository, site: Site, val sessionId: String, resume: Boolean) {
    /** Site record; updated when a per-site setting (hauteur sous plafond, 2f) is saved during the session. */
    var site = site; private set
    val ltp = LocalTangentPlane(site.origin)
    private val _state = MutableStateFlow(LiveState())
    val state: StateFlow<LiveState> = _state.asStateFlow()

    val header: SessionHeader
    private val journal: SessionJournal
    private val stamps: StampFactory
    private val poses = ArrayList<PoseSample>()
    private var lastPoseMono = 0L
    /** Latest ARCore pose (every frame) for calibration/survey; the UI state gets it at ≤ 10 Hz only (v176b). */
    @Volatile private var latestPose: PoseSample? = null
    private var lastTracking: TrackingState? = null
    private var imuCount = 0L

    val sensors = SensorRecorder(ctx, { stamps }) { s ->
        if (closed) return@SensorRecorder
        journal.imu(s); imuCount++
        if (imuCount % 50 == 0L) _state.update { it.copy(imuCount = imuCount) }
    }
    private val gps = GpsRecorder(ctx, { stamps }, ::onGps, ::onGpsStatus)
    /** 09/12 : sauvegarde continue du micro du maître (voix), segments dans <session>/voix/. */
    private val voice = app.lumisite.android.capture.VoiceRecorder(java.io.File(repo.sessionDir(sessionId), "voix")) { DiagLog.i("VOIX", it) }
    val ar = ArTracker(ctx, { stamps }, ::onArFrame).also {
        it.onAnchors = { m -> onAnchors(m) }; it.sensorTiltDeg = { sensors.cameraTiltDeg }; it.ceilingHeightM = site.ceilingHeightM
        it.rawPolygonsOn.value = app.lumisite.android.capture.ArDiagnose.rawPolygons(ctx)
        it.catalog = CatalogStore.getLs(ctx)
        it.onSurfaceInterrupt = { noteSurfaceInterrupt() }
        sensors.onGameGap = { gyroHeading.invalidate(); frameYaw.clear() }
        it.onSensorPose = { ns, q ->
            val m = sensors.gameAt(ns)?.let { g -> FrameYaw.measure(q, g) }
            lastYawSample = m
            m?.let { v -> frameYaw.add(AndroidClock.monotonicNs(), v) }
        }
    }
    // 08/12 : rotation du repère ARCore suivie par le gyroscope (voir core/position/FrameYaw).
    private val frameYaw = FrameYawWindow()
    private val gyroHeading = GyroHeading()
    @Volatile private var lastYawSample: FrameYaw.Sample? = null
    private var lastYawLogMs = 0L
    /** Rotation de calage donnée par le gyroscope aux points repris après une perte (id du point → rad). */
    private val gyroRotation = java.util.concurrent.ConcurrentHashMap<String, Double>()
    val gnss = GnssClassifier()
    val solverSettings = SolverSettings()
    private var lastGnssFix: GpsFix? = null
    private var lastPosLogMs = 0L
    private val tick = android.os.Handler(android.os.Looper.getMainLooper())
    private val gnssTick = object : Runnable { override fun run() { if (closed) return; updateGnss(); tick.postDelayed(this, 1000L) } }
    /** Stage 1.2: finished segments and attachments are copied to Documents/LumiSite/<site>/<session>/ as they come. */
    private val mirror = repo.mirror(site, sessionId) { msg, e -> DiagLog.e("COPIE", msg, e) }
    val mirrorDir get() = mirror.displayDir

    init {
        val tbRef = TimeBase(Ids.new("tb"), DeviceInfo.deviceId(ctx), TimeBase.ANDROID_ELAPSED_REALTIME, AndroidClock.utcEpochMs(), AndroidClock.monotonicNs(),
            notes = "SystemClock.elapsedRealtimeNanos(); UTC from System.currentTimeMillis() captured at the same instant",
            bootId = BootInfo.bootId(), bootCount = BootInfo.bootCount(ctx))
        stamps = StampFactory(AndroidClock, tbRef)
        _state.update { it.copy(ceilingHeightM = site.ceilingHeightM) }
        val dir = repo.sessionDir(sessionId)
        if (!resume) {
            val arSupport = runCatching { ArTracker.availability(ctx).name }.getOrDefault("UNKNOWN")
            header = SessionHeader(
                id = sessionId, siteId = site.id, name = "Session ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.ROOT).format(java.util.Date())}",
                createdUtcMs = AndroidClock.utcEpochMs(), device = DeviceInfo.describe(ctx, arSupport), timeBases = listOf(tbRef),
                localFrame = CrsInfo("AR_SESSION", "ARCORE_WORLD", "ARCore session world frame: right-handed, +Y up (gravity), metres; origin = device pose at AR session start. Horizontal plane mapping: (x, -z)."),
            )
            journal = SessionJournal(dir, header, onSegmentClosed = { mirror.enqueue(it) })
            val started = SessionStarted(Ids.new("ev"), stamps.now())
            journal.event(started)
            _state.update { it.copy(events = listOf(started)) }
        } else {
            val data = SessionReader.read(dir, includeImu = false)
            header = data.header
            poses += data.poses
            journal = SessionJournal(dir, onSegmentClosed = { mirror.enqueue(it) })
            val previousBoot = (data.header.timeBases + data.events.filterIsInstance<TimeBaseAdded>().map { it.timeBase }).lastOrNull()?.bootId
            val rebooted = previousBoot != null && tbRef.bootId != null && previousBoot != tbRef.bootId
            val resumed = TimeBaseAdded(Ids.new("ev"), stamps.now(), tbRef, if (rebooted) "session resumed after PHONE_REBOOT" else "session resumed")
            journal.event(resumed)
            DiagLog.i("SESSION", "Reprise de $sessionId" + if (rebooted) " après redémarrage du téléphone (nouvelle base de temps)" else "")
            // The AR session frame of a resumed session is new: previous transforms do not apply to it.
            _state.update { it.copy(events = data.events + resumed, poseCount = data.poses.size, message = null) }
            recompute()
        }
        // Reserve R2: segments left open by an abrupt stop were closed by SessionJournal; say so in the session journal.
        journal.repaired.forEach { r ->
            val e = StreamStateEvent(Ids.new("ev"), stamps.now(), r.stream.removeSuffix(".ndjson"), "REPAIRED", "ABRUPT_STOP",
                "${r.file.name} fermé à la reprise (${r.bytes} octets${if (r.truncatedTail) ", dernière ligne tronquée conservée et signalée" else ""})")
            journal.event(e); _state.update { it.copy(events = it.events + e) }
            DiagLog.i("FLUX", "Segment réparé après arrêt brutal : ${r.file.name}")
        }
        mirror.syncAll()
        DiagLog.i("GNSS", "Seuils D7 : ${gnss.thresholds} ; solveur D3-D5 : $solverSettings")
    }

    private var paused = false

    private fun streamState(streams: List<String>, state: String, reason: String) {
        if (closed) return
        val evs = streams.map { StreamStateEvent(Ids.new("ev"), stamps.now(), it, state, reason) }
        evs.forEach(journal::event)
        _state.update { it.copy(events = it.events + evs) }
        DiagLog.i("FLUX", "${streams.joinToString()} : $state ($reason)")
    }

    /** Closes the open segments and copies everything final to Documents/LumiSite (export, pause, end of session). */
    fun mirrorNow() { if (!closed) runCatching { journal.rotateAll() }; mirror.syncAll(); mirror.drain(); DiagLog.mirrorNow() }

    // ------------------------------------------------------------------ capture lifecycle

    fun startCapture(hasLocation: Boolean) {
        if (paused) { paused = false; streamState(listOf("imu", "gps", "arcore"), "RESUMED", "APP_RESUMED") }
        sensors.start()
        if (androidx.core.content.ContextCompat.checkSelfPermission(ctx, android.Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) { voiceWanted = true; voice.start() }
        else DiagLog.i("VOIX", "voix : permission micro refusée, pas de sauvegarde audio")
        tick.removeCallbacks(gnssTick); tick.post(gnssTick)
        if (hasLocation) gps.start() else onGpsStatus(GpsStatusSample(stamps.now(), "gps", "NO_PERMISSION"))
    }

    /** Vrai tant que la capture est active et que le micro est autorisé : la voix continue du maître doit tourner. */
    @Volatile private var voiceWanted = false
    /**
     * v320 (A5) : un seul utilisateur du micro à la fois. La note vocale (MediaRecorder) ne pouvait pas démarrer pendant la
     * sauvegarde continue (AudioRecord, v317) : celle-ci cède le micro à la note puis reprend (nouveau segment, jamais fusionné).
     */
    fun pauseVoiceForNote() { if (voiceWanted) { voice.stop(); DiagLog.i("VOIX", "voix : micro cédé à la note vocale") } }
    fun resumeVoiceAfterNote() { if (voiceWanted && !closed && !closing && !paused) { voice.start(); DiagLog.i("VOIX", "voix : sauvegarde continue reprise après la note") } }

    @Volatile var closed = false; private set
    /** Set as soon as « Terminer » starts the background close: a later pause must not touch the session any more. */
    @Volatile private var closing = false

    /** v176b: fsync, segment rotation and copy to Documents run here, never on the main thread. */
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "lumisite-session-io").apply { isDaemon = true } }

    fun pauseCapture() {
        if (closed || closing) return
        stopCapture()
        runCatching { io.execute { persistPaused() } }
    }

    private fun stopCapture() {
        runCatching { sensors.stop() }; runCatching { gps.stop() }; voiceWanted = false; runCatching { voice.stop() }; ar.pause()
        if (activeSegment() != null && simThread == null) checkAfterPause = true
        // Capteurs coupés : le lacet « game » n'est plus garanti continu.
        gyroHeading.invalidate(); frameYaw.clear()
        tick.removeCallbacks(gnssTick)
        logTracking(TrackingState.STOPPED, "APP_PAUSED")
        if (!paused) { paused = true; streamState(listOf("imu", "gps", "arcore"), "STOPPED", "APP_PAUSED") }
    }

    private fun persistPaused() {
        if (closed) return
        val t0 = AndroidClock.monotonicNs()
        journal.flushAll()
        runCatching { journal.rotateAll() }
        mirror.syncAll()
        DiagLog.memory("pause de session"); DiagLog.mirrorNow()
        DiagLog.i("SESSION", "Pause : écriture et rotation des segments en ${(AndroidClock.monotonicNs() - t0) / 1_000_000} ms (hors fil principal)")
    }

    /**
     * « Terminer » (v176b): the session is closed on a background thread and the screen is given back at once. « Reprendre »
     * waits for [closingThreads] so that two writers never share a session. The caller has paused the GLSurfaceView first.
     */
    fun closeInBackground(reason: String = "user") {
        if (closed || closing) return
        closing = true
        ar.rendering = false
        val t0 = AndroidClock.monotonicNs()
        closingThreads[sessionId] = Thread({
            try { close(reason) } finally {
                DiagLog.i("SESSION", "Terminer : session fermée en arrière-plan en ${(AndroidClock.monotonicNs() - t0) / 1_000_000} ms")
                closingThreads.remove(sessionId)
            }
        }, "lumisite-close-session").also { it.start() }
    }

    companion object {
        /** Saut de position (m) entre deux images consécutives au-delà duquel le repère AR est considéré comme changé. */
        const val FRAME_JUMP_M = PoseJump.FRAME_JUMP_M
        /** Après une perte : cible retrouvée à moins de cette distance (m) de sa place = repère AR inchangé, calage conservé. */
        const val FRAME_KEPT_M = 0.35
        /** Sessions being closed off the main thread, by session id (process-wide: survives the screen and the activity). */
        val closingThreads = java.util.concurrent.ConcurrentHashMap<String, Thread>()
    }

    /**
     * End of session. The caller must have paused the GLSurfaceView first ([ArTracker.rendering] is cleared here
     * too), so ARCore is closed while no frame is being drawn. Idempotent and never throws.
     */
    fun close(reason: String = "user") {
        if (closed) return
        ar.rendering = false
        tick.removeCallbacks(gnssTick)
        closing = true
        runCatching { stopCapture() }
        // Pending pause writes first (same order as before), then the final fsync/rotation.
        io.shutdown(); runCatching { io.awaitTermination(30, java.util.concurrent.TimeUnit.SECONDS) }
        runCatching { journal.flushAll() }; runCatching { journal.rotateAll() }
        closed = true
        ar.close()
        runCatching { journal.event(SessionStopped(Ids.new("ev"), stamps.now(), reason)) }
        runCatching { journal.close() }
        runCatching { featuresWriter?.close() }
        mirror.close()
        DiagLog.i("SESSION", "Fin de la session $sessionId ($reason), copie dans ${mirror.displayDir}")
        DiagLog.mirrorNow()
    }

    fun setArStatus(text: String) = _state.update { it.copy(arStatus = text) }

    fun notify(msg: String) = fail(msg)

    fun markArUnavailable(reason: String) = logTracking(TrackingState.UNAVAILABLE, reason)

    private fun onArFrame(pose: PoseSample?, state: TrackingState, reason: String?): Boolean {
        if (closed) return false
        // Debug/CI (simuler_pose_ar): synthetic poses replace the real ARCore frames, also when ARCore runs without tracking.
        if (simThread != null && pose?.source != "SIMULATED_DEBUG") return true
        // 08/12 : après presque chaque pause, ARCore reprenait avec un repère faux sans que rien ne le dise.
        if (checkAfterPause && pose != null && state == TrackingState.TRACKING) {
            checkAfterPause = false
            consumeSurfaceInterrupt(); jumpRef = null; frameYaw.clear()
            ar.invalidateTargetGeometry()
            logTracking(TrackingState.LOST, "REPRISE_APRES_PAUSE")
            DiagLog.i("POSITION", "Reprise après pause : position à recaler")
            _state.update { it.copy(message = "Reprise après pause : recalez sur un point du plan (puis un 2e pour l'orientation), ou montrez une cible.") }
            return false
        }
        // Terrain 03/12 : ARCore a recalé son repère de 6,5 m SANS passer par « suivi perdu » ; l'app a gardé l'ancien calage et
        // a cru les cibles « déplacées ». Un saut de position > 0,5 m entre deux images (< 0,5 s) est traité comme une perte de suivi :
        // position à recaler, et la prochaine cible vue recale tout (fenêtre de calibrage remise à zéro).
        if (simThread == null && pose != null && state == TrackingState.TRACKING) {
            // Codex + GrokBot (07/12) : après une interruption on compare à la dernière pose connue ; un saut impose de recaler
            // (l'ancien calage n'est pas gardé), seule la raison au journal change.
            val (afterInterrupt, prevInterrupt) = consumeSurfaceInterrupt()
            val ref = if (afterInterrupt) prevInterrupt else jumpRef
            jumpRef = pose
            // Après une interruption, l'ancienne fenêtre ne vaut plus.
            if (afterInterrupt) jumpWatch.clear()
            jumpWatch.add(pose.t.monotonicNs, pose.p)?.let {
                DiagLog.i("POSITION", "Saut suspect (observation seule) : %.2f m en %d ms".format(it.distanceM, it.dtNs / 1_000_000))
            }
            if (ref != null) {
                val dt = pose.t.monotonicNs - ref.t.monotonicNs
                val d = kotlin.math.sqrt((0..2).sumOf { i -> (pose.p[i] - ref.p[i]) * (pose.p[i] - ref.p[i]) })
                if (PoseJump.isPoseJump(dt, d)) {
                    val dtMs = dt / 1_000_000
                    // v323 : un gros saut net et isolé (5 à 6 m en ~200 ms le 14/12) est reporté sur le calage ; les autres gardent
                    // « position à recaler » (les sauts de 0,5 à 1,7 m sont ambigus, certains reviennent seuls).
                    val seg = activeSegment()
                    val others = listOfNotNull(
                        _state.value.events.asReversed().takeWhile { it !is TimeBaseAdded }
                            .firstOrNull { it is TrackingStateChanged && it.state == TrackingState.LOST }?.t?.monotonicNs, lastCarryNs.takeIf { it != 0L }).maxOrNull()
                    val carry = seg != null && ref != null &&
                        PoseJumpPolicy.decide(d, others?.let { pose.t.monotonicNs - it }, true, afterInterrupt) == PoseJumpPolicy.Action.CARRY
                    if (!(carry && carryFrameJump(ref!!, pose, seg!!, d, dtMs)))
                        markFrameJump(if (afterInterrupt) "RELOC_APRES_INTERRUPTION" else "POSE_JUMP", d, dtMs)
                    return false
                }
            }
        } else { jumpRef = null; jumpWatch.clear(); frameYaw.clear() }
        logTracking(state, reason)
        if (pose != null) {
            latestPose = pose
            // 10 Hz pose recording is enough for walking trajectories; every frame is still used by ARCore.
            // v176b: the screen (and the map) is refreshed at the same 10 Hz, not at every camera frame.
            if (pose.t.monotonicNs - lastPoseMono >= 100_000_000L) {
                lastPoseMono = pose.t.monotonicNs
                journal.pose(pose)
                synchronized(poses) { poses += pose }
                appendLive(pose)
                _state.update { it.copy(lastPose = pose) }
            }
        }
        return true
    }

    @Volatile private var checkAfterPause = false
    private var jumpRef: PoseSample? = null
    private val jumpWatch = app.lumisite.core.compute.JumpWatch()
    private var interruptRef: PoseSample? = null
    @Volatile private var afterSurfaceInterrupt = false
    private val jumpLock = Any()

    /** Echec de update(), nouvelle surface EGL, ou pause : ne plus comparer au jumpRef courant. */
    private fun noteSurfaceInterrupt() {
        synchronized(jumpLock) {
            afterSurfaceInterrupt = true
            if (jumpRef != null) interruptRef = jumpRef
            jumpRef = null
        }
    }

    private fun consumeSurfaceInterrupt(): Pair<Boolean, PoseSample?> = synchronized(jumpLock) {
        val flag = afterSurfaceInterrupt
        val prev = if (flag) interruptRef else null
        if (flag) { afterSurfaceInterrupt = false; interruptRef = null }
        flag to prev
    }

    /** Le repère AR a changé sans perte de suivi déclarée : journalisé comme une perte (raison explicite), le suivi reprend à l'image suivante. */
    /** Instant (horloge monotone) du dernier saut reporté sur le calage, 0 = aucun ; [carryPendingNs] : report pas encore confirmé par une cible. */
    @Volatile private var lastCarryNs = 0L
    @Volatile private var carryPendingNs = 0L

    /**
     * v323 : le repère AR a sauté de [d] m en [dtMs] ms, net et isolé : la transformation est décalée du même saut (le téléphone reste
     * au même point du site, [PoseJumpPolicy.carried]) et rien n'est déclaré perdu. Le report reste « à confirmer » : la prochaine
     * cible vue fait foi (comme après une perte), si elle est à sa place le calage est conservé, sinon elle recale.
     */
    private fun carryFrameJump(before: PoseSample, after: PoseSample, seg: TrajectoryCorrector.Segment, d: Double, dtMs: Long): Boolean {
        val site = seg.transform.apply(PoseGeometry.plane(before))
        val ref = ReferencePoint("Saut du repère AR reporté", Enu(site.x, site.y, 0.0), source = "POSE_JUMP")
        val note = "POSE_JUMP reporté sur le calage : %.2f m en %d ms".format(java.util.Locale.ROOT, d, dtMs)
        // Relocalizer applique la même règle que PoseJumpPolicy.carried (même point du site, même rotation).
        val e = Relocalizer.relocalize(Ids.new("rel"), stamps.now(), after, ref, seg.transform, null, note)
        ar.invalidateTargetGeometry()
        frameYaw.clear()
        record(e, null)
        lastCarryNs = e.t.monotonicNs; carryPendingNs = e.t.monotonicNs
        DiagLog.i("POSITION", "Repère AR décalé de %.2f m en %d ms (POSE_JUMP) : décalage reporté sur le calage, à confirmer sur une cible".format(java.util.Locale.ROOT, d, dtMs))
        _state.update { it.copy(message = "Repère AR décalé de %.1f m : décalage reporté, à confirmer en montrant une cible.".format(java.util.Locale.FRANCE, d)) }
        return true
    }

    /** Drapeaux des points encore actifs retirés de l'écran après un saut du repère AR non reporté (v325), à remettre si une cible confirme le repère. */
    private val flagsHidden = HashSet<String>()

    /** Un drapeau ne doit pas rester décalé à l'écran après un saut : masqué dès le saut (le point reste au journal et dans le calcul). */
    private fun hideActiveFlags() {
        activeControlEvents().forEach { if (flagsHidden.add(it.id)) ar.dropAnchor(it.id) }
    }

    /** Cible retrouvée à sa place : le repère AR n'a pas bougé, les drapeaux masqués par un saut reviennent à leur dernière pose connue. */
    private fun showHiddenFlags() {
        if (flagsHidden.isEmpty()) return
        activeControlEvents().filter { it.id in flagsHidden }.forEach { e ->
            val base = anchorPoses[e.id] ?: e.observation.pose?.let { p -> e.aimSession?.let { a -> p.copy(p = a) } ?: p } ?: return@forEach
            ar.requestAnchor(e.id, base, app.lumisite.android.capture.ArTracker.AnchorKind.FLAG)
        }
        flagsHidden.clear()
    }

    private fun markFrameJump(reason: String, distanceM: Double, dtMs: Long? = null) {
        ar.invalidateTargetGeometry()
        frameYaw.clear()
        carryPendingNs = 0L
        hideActiveFlags()
        DiagLog.i("POSITION", "Repère AR décalé de %.2f m".format(java.util.Locale.ROOT, distanceM) + (dtMs?.let { " en $it ms" } ?: "") + " ($reason) : position à recaler")
        logTracking(TrackingState.LOST, reason)
        _state.update { it.copy(message = "Repère AR décalé de %.1f m : recalez sur un point du plan, ou montrez une cible.".format(java.util.Locale.FRANCE, distanceM)) }
    }

    /** ARCore a tourné son repère sans perte déclarée ni déplacement visible : traité comme un saut. */
    private fun markFrameRotation(gapRad: Double) {
        ar.invalidateTargetGeometry()
        frameYaw.clear()
        DiagLog.i("POSITION", "Repère AR tourné de %.0f° (ROTATION_REPERE) : position à recaler".format(java.util.Locale.ROOT, Math.toDegrees(gapRad)))
        logTracking(TrackingState.LOST, "ROTATION_REPERE")
        _state.update { it.copy(message = "Repère AR tourné de %.0f° : recalez sur un point du plan, ou montrez une cible.".format(java.util.Locale.FRANCE, Math.abs(Math.toDegrees(gapRad)))) }
    }

    /** Une fois par seconde tant que le calage est sûr : mémorise son orientation par rapport au gyroscope. */
    private fun followFrameYaw() {
        if (_state.value.tracking != TrackingState.TRACKING) return
        // Journal toutes les 30 s : la correction par gyroscope ne doit pas être inactive sans qu'on le sache.
        val ms = System.currentTimeMillis()
        if (ms - lastYawLogMs >= 30_000L) {
            lastYawLogMs = ms
            DiagLog.i("POSITION", lastYawSample?.let { m -> "gyroscope : theta=%.1f° inclinaison=%.1f° stable=%s".format(java.util.Locale.ROOT,
                Math.toDegrees(m.thetaRad), Math.toDegrees(m.tiltRad), frameYaw.stable(AndroidClock.monotonicNs()) != null) }
                ?: "gyroscope : aucune orientation synchronisée avec l'image (correction de rotation inactive)")
        }
        val seg = activeSegment() ?: return
        if (positionUncertain()) return
        val now = AndroidClock.monotonicNs()
        val theta = frameYaw.stable(now) ?: return
        gyroHeading.observe(seg.eventId, seg.transform.rotationRad, theta, now)?.let(::markFrameRotation)
    }

    /** Perte (ou saut) non encore levée par une cible retrouvée à sa place : les points d'avant ne se comparent plus. */
    private fun unresolvedLossNs(): Long? = _state.value.events.asReversed().takeWhile { it !is TimeBaseAdded }
        .firstOrNull { it is TrackingStateChanged && it.state == TrackingState.LOST }?.t?.monotonicNs?.takeIf { it > frameConfirmedNs }

    /** Rotation pour un point repris après une perte, quand aucune référence géométrique ne la donne. */
    private fun gyroRotationNow(): Double? {
        val now = AndroidClock.monotonicNs()
        return frameYaw.stable(now)?.let { gyroHeading.rotationFor(it, now) }
    }

    // Called from the main thread (pause, AR unavailable) and from the AR/simulation threads: serialized so a state change is never lost.
    @Synchronized
    private fun logTracking(state: TrackingState, reason: String?) {
        if (state != lastTracking) {
            lastTracking = state
            val ev = TrackingStateChanged(Ids.new("ev"), stamps.now(), state, reason)
            journal.event(ev)
            if (state != TrackingState.TRACKING) {
                // explicit raw marker in the pose stream too (no pose values are valid while not tracking)
                latestPose?.let { journal.pose(it.copy(t = stamps.now(), tracking = state, failureReason = reason)) }
            }
            _state.update { it.copy(tracking = state, trackingReason = reason, events = it.events + ev,
                aimCue = it.aimCue.takeIf { state == TrackingState.TRACKING }) }
        } else if (reason != _state.value.trackingReason) {
            _state.update { it.copy(trackingReason = reason) }
        }
    }

    private fun onGps(f: GpsFix) { if (closed) return; journal.gps(f); if (f.provider == "gps") lastGnssFix = f; _state.update { it.copy(lastGps = f) } }

    /** D7, once per second: satellites used, C/N0 of the 4 best, accuracy, age of the last GNSS fix; changes are journaled. */
    private fun updateGnss() {
        val f = lastGnssFix
        val age = f?.let { (AndroidClock.monotonicNs() - (it.t.sensorNs ?: it.t.monotonicNs)) / 1_000_000 }
        val obs = GnssObservation(gps.satUsed, gps.cn0Used, f?.horizontalAccuracyM?.toDouble(), age)
        if (gnss.update(System.currentTimeMillis(), obs)) {
            val why = gnss.reasons.joinToString().ifEmpty { "critères D7 respectés" }
            DiagLog.i("GNSS", "GNSS ${gnss.quality.label} ($why) ; satellites=${obs.satellitesUsed} C/N0=${obs.cn0UsedDbHz.sortedDescending().take(4)} précision=${obs.accuracyM} âge=${obs.fixAgeMs} ms")
            val ev = StreamStateEvent(Ids.new("ev"), stamps.now(), "gnss", gnss.quality.name, why)
            journal.event(ev); _state.update { it.copy(events = it.events + ev) }
        }
        _state.update { it.copy(gnssQuality = gnss.quality, gnssReasons = gnss.reasons) }
    }
    private fun onGpsStatus(s: GpsStatusSample) { if (closed) return; journal.gpsStatus(s); _state.update { it.copy(gpsStatus = it.gpsStatus + (s.provider to s.status)) } }

    // ------------------------------------------------------------------ derived display

    private fun activeSegment() = TrajectoryCorrector.current(_state.value.events)

    /** D13: resumed session whose earlier AR frame was tied to the site, while the new AR frame is not yet (Positionner). */
    fun needsReposition(): Boolean { val ev = _state.value.events; return ev.any { it is TimeBaseAdded } && activeSegment() == null && TrajectoryCorrector.timeline(ev).isNotEmpty() }

    /**
     * Terrain 01/12 : après une perte de suivi ARCore non suivie d'un recalage, le repère AR a pu sauter de plusieurs mètres
     * (sol -1,55 m → -0,82 m → -0,30 m le même soir) : les positions calculées avec l'ancien calibrage sont alors fausses,
     * sans que rien ne le dise. Vrai tant qu'aucun point de contrôle (cible revue, recalage) n'a été pris depuis la dernière perte.
     */
    fun positionUncertain(): Boolean {
        val ev = _state.value.events
        if (activeSegment() == null) return false
        val lastLoss = ev.lastOrNull { it is TrackingStateChanged && it.state == TrackingState.LOST }?.t?.monotonicNs ?: return false
        if (ev.any { it is TimeBaseAdded && it.t.monotonicNs > lastLoss }) return false
        if (lastLoss > maxOf(activeControlEvents().maxOfOrNull { it.t.monotonicNs } ?: 0L, frameConfirmedNs)) return true
        return orientationPending()
    }

    /** D13: a single repositioning point after a resume gives an approximate transform (translation + heading). */
    fun approximateReposition(): Boolean = _state.value.events.any { it is TimeBaseAdded } && activeSegment() != null && activeControlEvents().size == 1 &&
        TrajectoryCorrector.timeline(_state.value.events).any { it.epoch < TrajectoryCorrector.currentEpoch(_state.value.events) }

    private fun appendLive(p: PoseSample) {
        val seg = activeSegment()
        val cur = seg?.transform?.apply(PoseGeometry.plane(p))?.let { Enu(it.x, it.y, PoseGeometry.height(p)) }
        val nowMs = System.currentTimeMillis()
        if (nowMs - lastPosLogMs >= 1000L) {
            // D2: source, active transform and segment number, once per second (ARCore plane = (x, -z) in metres, rotation in degrees).
            lastPosLogMs = nowMs
            mainHandler.post { if (!closed) runCatching { followFrameYaw() } }
            val tl = TrajectoryCorrector.timeline(_state.value.events)
            val src = when { seg == null -> "non calibrée (GNSS ${gnss.quality.label}, indicatif)"; p.tracking == TrackingState.TRACKING -> "AR+calibrage"; else -> "AR figée (${p.tracking})" }
            DiagLog.i("POSITION", "source=$src segment=${seg?.let { s -> tl.indexOfLast { it.eventId == s.eventId } + 1 } ?: 0}/${tl.size} evt=${seg?.eventId} " +
                (seg?.transform?.let { t -> "rot=" + "%.2f".format(java.util.Locale.ROOT, Math.toDegrees(t.rotationRad)) + "° t=(" + "%.2f, %.2f".format(java.util.Locale.ROOT, t.tx, t.ty) + ") m " } ?: "") +
                "plan_ar=(" + "%.2f, %.2f".format(java.util.Locale.ROOT, p.p[0], -p.p[2]) + ") m" + (cur?.let { " site=(" + "%.2f, %.2f".format(java.util.Locale.ROOT, it.e, it.n) + ") m" } ?: ""))
            mainHandler.post { runCatching { autoTargetFix() }.onFailure { DiagLog.e("CIBLE", "recalage automatique impossible", it) } }
        }
        _state.update { st ->
            var traj = st.trajectory
            if (cur != null) {
                val pt = CorrectedPoint(p.t.monotonicNs, p.t.utcEpochMs, p.t.timeBaseId, cur, ltp.toLatLon(cur.copy(u = 0.0)), p.tracking, seg.eventId)
                val last = traj.lastOrNull()?.lastOrNull()
                val gap = last == null || p.t.monotonicNs - last.monotonicNs > 1_000_000_000L
                traj = if (gap) traj + listOf(listOf(pt)) else traj.dropLast(1) + listOf(traj.last() + pt)
            }
            val valid = cur != null && p.tracking == TrackingState.TRACKING
            st.copy(poseCount = st.poseCount + 1, imuCount = imuCount, currentSite = cur, distanceSinceFixM = distanceSinceFix(traj, seg?.fromNs),
                lastArSite = if (valid) cur else st.lastArSite, lastArValidMs = if (valid) System.currentTimeMillis() else st.lastArValidMs,
                lastHeadingDeg = if (cur != null && p.tracking == TrackingState.TRACKING) headingOf(p, seg) else st.lastHeadingDeg)
        }
    }

    private fun headingOf(p: PoseSample, seg: TrajectoryCorrector.Segment): Double {
        val enuRad = PoseGeometry.forwardPlaneAngle(p) + seg.transform.rotationRad
        return ((90.0 - Math.toDegrees(enuRad)) % 360.0 + 360.0) % 360.0
    }

    fun isCalibrated() = activeSegment() != null

    /** After a calibration: where the phone is on the plan and where the camera looks (from the new transform). */
    private fun markCalibration(pose: PoseSample, label: String) {
        val seg = activeSegment() ?: return
        val xy = seg.transform.apply(PoseGeometry.plane(pose))
        val site = Enu(xy.x, xy.y, 0.0)
        _state.update { it.copy(calibMark = CalibMark(site, headingOf(pose, seg), label), lastArSite = site, lastArValidMs = System.currentTimeMillis(), lastHeadingDeg = headingOf(pose, seg)) }
    }

    private fun distanceSinceFix(traj: List<List<CorrectedPoint>>, fromNs: Long?): Double? {
        fromNs ?: return null
        return traj.sumOf { s -> TrajectoryCorrector.pathLengthM(s.filter { it.monotonicNs >= fromNs }) }
    }

    private fun split(points: List<CorrectedPoint>): List<List<CorrectedPoint>> {
        val out = ArrayList<MutableList<CorrectedPoint>>()
        for (p in points) {
            val last = out.lastOrNull()?.lastOrNull()
            if (last == null || p.monotonicNs - last.monotonicNs > 1_000_000_000L) out += mutableListOf(p) else out.last() += p
        }
        return out
    }

    /** Full recomputation from raw poses + events (after a calibration/relocalization). */
    private fun recompute() {
        val snapshot = synchronized(poses) { ArrayList(poses) }
        val events = _state.value.events
        val traj = TrajectoryCorrector.correct(snapshot, events, ltp)
        val firstCal = events.filterIsInstance<CalibrationEvent>().lastOrNull()
        val uncorrected = if (firstCal != null) TrajectoryCorrector.correct(snapshot, listOf(firstCal), ltp) else emptyList()
        val seg = activeSegment()
        val splitTraj = split(traj)
        _state.update { it.copy(trajectory = splitTraj, uncorrected = split(uncorrected), currentSite = traj.lastOrNull()?.site, distanceSinceFixM = distanceSinceFix(splitTraj, seg?.fromNs)) }
    }

    // Opened on the first record only: closing a session must never create an empty features.geojsonl.
    private var featuresWriter: GeoJsonSeqWriter? = null
    private val features: GeoJsonSeqWriter
        get() = featuresWriter ?: GeoJsonSeqWriter(File(repo.sessionDir(sessionId), GeoJsonSeqWriter.FILE), ltp, header.device.id, sessionId).also { featuresWriter = it }

    private fun record(e0: SessionEvent, msg: String? = null) {
        // Format 0.2: zones are written as ZoneEvent, also when edited from the generic shape tools.
        val e = if (e0 is ShapeEvent && e0.kind == "zone") app.lumisite.core.model.ZoneEvent.of(e0) else e0
        if (closed) return
        journal.event(e)
        // GeoJSONSeq written live (fsync per object) so the exchange file survives an abrupt stop.
        if (e is SurveyEvent || e is ShapeEvent || e is app.lumisite.core.model.ZoneEvent) runCatching {
            if (e is SurveyEvent) features.append(e, SurveyPositions.resolve(e, TrajectoryCorrector.timeline(_state.value.events + e)).site)
            if (e is ShapeEvent) features.appendShape(e)
            if (e is app.lumisite.core.model.ZoneEvent) features.appendShape(e.asShape())
        }.onFailure { _state.update { s -> s.copy(message = "Écriture GeoJSON impossible : ${it.message}") } }
        _state.update { it.copy(events = it.events + e, message = msg, aimCue = null) }
        val calibrationChanged = e is CalibrationEvent || e is RelocalizationEvent
        if (calibrationChanged) recompute()
        if (calibrationChanged || e is app.lumisite.core.model.ZoneEvent) refreshSiteContours()
    }

    fun clearMessage() = _state.update { it.copy(message = null, aimCue = null) }
    fun clearAimCue() = _state.update { it.copy(aimCue = null) }
    private fun fail(msg: String) = _state.update { it.copy(message = msg) }

    private fun guideAim(short: String, detail: String = short) =
        _state.update { it.copy(aimCue = AimCue(short), message = detail) }

    private fun poseUnavailable(what: String): String {
        val st = _state.value
        return "$what impossible : pose AR indisponible (${st.tracking}${st.trackingReason?.let { " : $it" } ?: ""}) : éclairez la scène ou bougez lentement."
    }

    private fun trackedPose(): PoseSample? = latestPose?.takeIf { _state.value.tracking == TrackingState.TRACKING }

    // ------------------------------------------------------------------ user actions

    fun calibrateOnePoint(ref: ReferencePoint, headingDeg: Double, headingSource: String, uncertaintyDeg: Double?) {
        val pose = trackedPose() ?: return fail("Calibration impossible : suivi AR non actif.")
        val e = Calibrator.onePointHeading(Ids.new("cal"), stamps.now(), LocalObservation(pose, ref), headingDeg, headingSource, uncertaintyDeg)
        record(e, "Calibration enregistrée (1 point + cap %.0f°).".format(headingDeg))
        markCalibration(pose, "Calibration (1 point + cap)")
    }

    fun captureCalibrationA(ref: ReferencePoint) {
        val pose = trackedPose() ?: return fail("Point A impossible : suivi AR non actif.")
        _state.update { it.copy(pendingCalibrationA = LocalObservation(pose, ref), message = "Point A capturé. Marchez jusqu'au point B.", calibMark = CalibMark(ref.site, null, "Calibration : point A")) }
    }

    fun calibrateTwoPoints(refB: ReferencePoint, fixScale: Boolean, knownDistanceM: Double?) {
        val a = _state.value.pendingCalibrationA ?: return fail("Capturez d'abord le point A.")
        val pose = trackedPose() ?: return fail("Point B impossible : suivi AR non actif.")
        try {
            val e = Calibrator.twoPoints(Ids.new("cal"), stamps.now(), a, LocalObservation(pose, refB), fixScale, knownDistanceM)
            _state.update { it.copy(pendingCalibrationA = null) }
            record(e, "Calibration 2 points : échelle carte/AR mesurée %.3f, résidu %.2f m.".format(e.measuredScale, e.residualM))
            markCalibration(pose, "Calibration (2 points), point B")
        } catch (ex: IllegalArgumentException) { fail(ex.message ?: "Erreur") }
    }

    // ------------------------------------------------------------------ hauteur sous plafond (2f)

    /**
     * 2f: « Hauteur sous plafond » of the site — typed once in Session > Calibrer or measured by aiming at the
     * wall/ceiling corner ([measureCeilingHeight]). Persisted on the Site, journaled, feeds the virtual ceiling
     * (AR_CEILING_ESTIMATED) of the PLAFOND aim.
     */
    fun setCeilingHeight(m: Double, source: String): Boolean {
        if (!m.isFinite() || m < 0.5 || m > 20.0) { fail("Hauteur sous plafond refusée : hors limites 0,5–20 m."); return false }
        val newSite = site.copy(ceilingHeightM = m)
        runCatching { repo.saveSite(newSite) }.onFailure { fail("Hauteur sous plafond : écriture du site impossible (${it.message})"); return false }
        site = newSite
        ar.ceilingHeightM = m
        streamState(listOf("site"), "CEILING_HEIGHT_M", "$source : %.2f m".format(java.util.Locale.FRANCE, m))
        _state.update { it.copy(ceilingHeightM = m, message = "Hauteur sous plafond : %.2f m — %s.".format(java.util.Locale.FRANCE, m, source)) }
        DiagLog.i("POSITION", "Hauteur sous plafond enregistrée pour le site ${site.id} : $m m ($source)")
        return true
    }

    /** Session > Calibrer > « Mesurer en visant l'angle mur/plafond » : H = hauteur du point visé − niveau du sol. */
    fun measureCeilingHeight(): Boolean {
        if (trackedPose() == null) { fail(poseUnavailable("Mesure de la hauteur")); return false }
        val hit = (ar.aim.value as? app.lumisite.core.compute.AimResult.Hit)?.takeIf { it.source == "AR_WALL" || it.source == "AR_CEILING" }
        if (hit == null) { fail("Mesure de la hauteur : visez l'angle mur/plafond (mur ou plafond détecté)."); return false }
        val fy = ar.floorY ?: run {
            fail("Mesure de la hauteur : visez d'abord le sol pour le détecter, ou saisissez la hauteur mesurée au mètre.")
            return false
        }
        return setCeilingHeight(hit.point.y - fy, "mesurée en visant l'angle mur/plafond")
    }

    /**
     * 2c: on a resumed session the AR frame is new and the previous anchors are gone. As soon as the calibration is
     * restored (first transform of the new frame, from Calibrer or Recaler), one anchor is recreated per active repère
     * and per luminaire at its map-projected position (Aim.toSession); ARCore then tracks them normally. Repères are
     * map points (u = 0): their flag is planted at the detected floor level.
     */
    private val pastVisits by lazy {
        repo.sessions(site.id).filter { it.id != sessionId }.map { h ->
            val evs = runCatching { SessionReader.read(repo.sessionDir(h.id), includeImu = false).events }.getOrDefault(emptyList())
            ArSiteOverlays.VisitEvents(h.id, evs)
        }
    }

    private fun visitEvents(): List<ArSiteOverlays.VisitEvents> =
        pastVisits + ArSiteOverlays.VisitEvents(sessionId, _state.value.events)

    private fun overlayFloorY() = ar.floorY ?: latestPose?.p?.get(1)?.minus(app.lumisite.core.compute.Aim.DEFAULT_CAMERA_HEIGHT_M) ?: 0.0

    private fun refreshSiteContours() {
        val seg = activeSegment()
        if (seg == null) {
            ar.siteContours = emptyList()
        } else runCatching {
            ar.siteContours = ArSiteOverlays.siteContours(site, seg.transform, overlayFloorY(), ltp, visitEvents())
        }.onFailure { DiagLog.e("ARCORE", "Projection des contours du site", it) }
    }

    private fun restoreAnchors(seg: TrajectoryCorrector.Segment) {
        val tr = seg.transform
        val floorY = overlayFloorY()
        val now = stamps.now()
        fun anchorPose(at: app.lumisite.core.compute.V3) = PoseSample(now, listOf(at.x, at.y, at.z), listOf(0.0, 0.0, 0.0, 1.0), TrackingState.TRACKING)
        val cat = _lsCatalog.value
        ar.catalog = cat
        val visits = visitEvents()
        val loaded = ArSiteOverlays.anchors(visits, tr, floorY, cat)
        loaded.forEach { a ->
            val kind = if (a.kind == ArSiteOverlays.Kind.FLAG) ArTracker.AnchorKind.FLAG else ArTracker.AnchorKind.LUMINAIRE
            ar.requestAnchor(a.id, anchorPose(a.session), kind)
            if (a.kind == ArSiteOverlays.Kind.LUMINAIRE) ar.setLuminaireMeta(a.id, a.symbolId, a.shortLabel)
        }
        DiagLog.i("ANCRES", "Calibrage rétabli : ancres recréées depuis toutes les visites du site " +
            "(${loaded.count { it.kind == ArSiteOverlays.Kind.FLAG }} repère(s) au sol y=%.2f, ${loaded.count { it.kind == ArSiteOverlays.Kind.LUMINAIRE }} luminaire(s), ${visits.size} visite(s))".format(floorY))
    }

    // ------------------------------------------------------------------ calibration / relocalization tables (D3–D5)

    private fun activeControlEvents(): List<ControlPointEvent> = ControlPointPolicy.active(_state.value.events)

    /** v176c: the 5th calibration point is an independent control, never used in the solve. */
    @Suppress("UNUSED_PARAMETER")
    private fun isControlEvent(e: ControlPointEvent, active: List<ControlPointEvent> = emptyList()): Boolean = e.independentControl

    /** The point about to be recorded is the control when it is the 5th active calibration point and there is no control yet. */
    private fun nextIsControl(kind: String, active: List<ControlPointEvent>): Boolean =
        kind == "CALIBRATION" && active.none { it.independentControl } && CalibrationQuality.isControl(active.count { it.kind == "CALIBRATION" })

    private fun solveEvents(): List<ControlPointEvent> = activeControlEvents().let { a -> a.filter { !isControlEvent(it, a) } }

    private fun controlEvent(): ControlPointEvent? = activeControlEvents().let { a -> a.firstOrNull { isControlEvent(it, a) } }

    fun controlResidualM(): Double? = controlEvent()?.let(::toControlPoint)?.let { CalibrationQuality.controlResidual(_state.value.controlSolution, it) }

    /** D6: current pose of each control point's ARCore anchor (falls back to the pose recorded at validation). */
    private val anchorPoses = java.util.concurrent.ConcurrentHashMap<String, PoseSample>()
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private val objectGroups = mutableListOf<app.lumisite.core.position.AnchorGroups.Group>()

    private fun observationNow(e: ControlPointEvent): LocalObservation = e.observation.copy(pose = anchorPoses[e.id] ?: e.observation.pose)

    /** GL thread, at most once per second: anchor poses moved by ARCore → transform solved again if the live position moves > 10 cm. */
    private fun onAnchors(m: Map<String, Pair<List<Double>, List<Double>>>) = mainHandler.post {
        if (closed) return@post
        var moved = false
        for ((id, v) in m) {
            if (objectGroups.any { it.id == id }) continue
            val old = anchorPoses[id] ?: activeControlEvents().firstOrNull { it.id == id }?.observation?.pose ?: continue
            val upd = old.copy(p = v.first, q = v.second)
            if (PoseGeometry.plane(upd).let { (it - PoseGeometry.plane(old)).norm() } > 0.02) moved = true
            anchorPoses[id] = upd
        }
        if (!moved) return@post
        val seg = activeSegment() ?: return@post
        val pts = solveEvents().mapNotNull(::toControlPoint)
        val sol = CalibrationSolver.solve(pts, stamps.now().monotonicNs, seg.transform.rotationRad, solverSettings) ?: return@post
        val here = trackedPose()?.let { PoseGeometry.plane(it) } ?: return@post
        val shift = (sol.transform.apply(here) - seg.transform.apply(here)).norm()
        DiagLog.i("POSITION", "Ancres ARCore mises à jour : décalage de la position courante " + "%.2f".format(java.util.Locale.ROOT, shift) + " m")
        if (shift > 0.10) resolve(null, seg, note = "ancres ARCore")
    }

    private fun toControlPoint(e: ControlPointEvent): ControlPoint? {
        val pose = observationNow(e).pose ?: return null
        val site = e.observation.reference.site
        // v176c: AR side = the point aimed at with the reticle (its anchor once ARCore reports it), else the phone pose.
        val local = anchorPoses[e.id]?.let { PoseGeometry.plane(it) } ?: e.aimSession?.let { Vec2(it[0], -it[2]) } ?: PoseGeometry.plane(pose)
        // Points automatiques d'un début de session (startPairIds) : le cap vient de la ligne de base entre deux cibles, jamais de
        // l'orientation mémorisée d'une seule.
        val targetRot = if (e.id in startPairIds) null else app.lumisite.core.compute.Targets.idOfAimSource(e.aimSource)?.let { id -> savedTargets()[id]?.yawMapRad }
            ?.let { ym -> targetAxisYaw[e.id]?.let { yl -> Angles.wrapPi(ym - yl) } }
        return ControlPoint(e.id, e.t.monotonicNs, local, Vec2(site.e, site.n), e.kind == "RELOCALIZATION",
            e.headingDeg?.let { Angles.wrapPi(Angles.headingDegToEnuRad(it) - PoseGeometry.forwardPlaneAngle(pose)) } ?: targetRot ?: gyroRotation[e.id], forced = e.forcedCause != null)
    }

    fun controlRows(kind: String): List<ControlRow> {
        val sol = _state.value.controlSolution
        val active = activeControlEvents()
        return active.filter { it.kind == kind }.mapIndexed { i, e ->
            if (isControlEvent(e, active)) return@mapIndexed ControlRow(i + 1, e, controlResidualM(), "contrôle (hors calcul)")
            ControlRow(i + 1, e, sol?.residualsM?.get(e.id), when { sol == null -> "en attente"; e.id in sol.rejected -> "rejeté"; e.id == sol.anchorId -> "ancre"; else -> "retenu" } + if (e.forcedCause != null) " · forcé" else "")
        }
    }

    /** D13: control points of the earlier AR frames (shown as « session précédente », not used by the live solve). */
    fun previousControlRows(): List<ControlRow> = ControlPointPolicy.previous(_state.value.events).mapIndexed { i, e ->
        ControlRow(i + 1, e, null, if (e.kind == "RELOCALIZATION") "session précédente (recalage)" else "session précédente")
    }

    /** Session > Calibrer > « Valider le point » and Session > Recaler > « Je suis ici : recaler »: one more row, transform solved again. */
    fun addControlPoint(kind: String, tapped: ReferencePoint, headingDeg: Double? = null, headingSource: String? = null, headingCorrectionDeg: Double? = null, note: String? = null,
                        atPhone: Boolean = false) {
        // [atPhone] (terrain 08/12) : « je suis debout sur ce point » — position du téléphone, sans visée ni cible.
        // 04/12 : cible verrouillée du réseau du site en vue → sa position de référence fait foi, jamais le point touché au doigt.
        val ref = (if (simThread == null && !atPhone) ar.visibleTarget() else null)?.let { t -> targetNetwork()[t.id]?.takeIf { it.locked } }
            ?.let { tapped.copy(site = Enu(it.e, it.n), latLon = null, source = "TARGET", uncertaintyM = null) } ?: tapped
        val reloc = kind == "RELOCALIZATION"
        val st = _state.value
        val pose = trackedPose() ?: return fail(poseUnavailable(if (reloc) "Recalage" else "Calibrage"))
        val before = activeSegment()
        if (reloc && before == null) return fail("Recalage impossible : aucun calibrage actif.")
        // v176c: the AR side of the point is where the reticle hits the floor, not the phone (1 m away on 15/11). Simulated poses
        // (debug/CI, no camera) keep the phone pose.
        val aimNow = if (atPhone) null else ar.aim.value
        // 30/11 : cible imprimée visible → le point AR est le centre du QR (centimétrique), et la cible est enregistrée.
        val target = if (simThread == null && !atPhone) ar.visibleTarget() else null
        // Build 259 : un repère visé sur une ESTIMATION (sol supposé 1,4 m sous l'appareil) fausse l'échelle de 15–20 % (retour terrain
        // 24/11 : écart de 3–4,6 m sur 22 × 13 m) → seuls un plan de sol détecté ou une distance mesurée (profondeur, visée au sol) sont admis.
        val floorHit = (aimNow as? app.lumisite.core.compute.AimResult.Hit)?.takeIf { floorAimOk(it.source) }
        if (target == null && simThread == null && aimNow != null && floorHit == null)
            return fail(if ((aimNow as? app.lumisite.core.compute.AimResult.Hit)?.source?.let { app.lumisite.core.compute.Aim.isEstimate(it) } == true)
                "${if (reloc) "Recalage" else "Calibrage"} : sol pas encore mesuré (estimation). Visez le sol et attendez que le réticule devienne vert ou bleu « profondeur »."
            else "${if (reloc) "Recalage" else "Calibrage"} : visez au sol, avec le réticule, le point touché sur la carte.")
        // Anchor at the aimed point with the camera rotation: the one-point heading (toControlPoint) reads the anchor's yaw.
        val aimed = target?.let { pose.copy(p = listOf(it.center.x, it.center.y, it.center.z)) }
            ?: floorHit?.point?.let { pose.copy(p = listOf(it.x, it.y, it.z)) }
        val aimSrc = target?.let { app.lumisite.core.compute.Targets.aimSource(it.id) } ?: floorHit?.source
        // 30/11 : le repère porte le numéro de la cible (« Cible C07 ») dans le tableau de calibrage et le journal.
        val refUsed = target?.let { ref.copy(label = "Cible ${it.id}") } ?: ref
        if (target != null) DiagLog.i("CIBLE", "point $kind pris sur la cible ${target.id} (centre du QR) → plan (%.2f, %.2f)".format(java.util.Locale.ROOT, ref.site.e, ref.site.n))
        // Terrain 01/12 : « Recaler » touché 4 fois au même point de carte → 4 points identiques. Un recalage au même point
        // (< 0,3 m sur le plan) remplace le précédent.
        if (reloc) activeControlEvents().filter { it.kind == "RELOCALIZATION" && it.forcedCause == null &&
                kotlin.math.hypot(it.observation.reference.site.e - ref.site.e, it.observation.reference.site.n - ref.site.n) < 0.3 }
            .forEach { old -> record(ControlPointRemoved(Ids.new("ev"), stamps.now(), old.id)); ar.dropAnchor(old.id); anchorPoses.remove(old.id) }
        if (target != null) removeTargetPoints(target.id)
        // Paquet v6: same map point reused, or contradictory pair (phone ~still, map points far apart), refused before recording.
        // 08/12 : après une perte, seuls les points repris depuis se comparent (sinon refus « contradictoire » à tort).
        val lossNs = unresolvedLossNs()
        val active = activeControlEvents().filter { lossNs == null || it.t.monotonicNs > lossNs }
        val gyroRot = if (lossNs != null && active.isEmpty() && headingDeg == null) gyroRotationNow() else null
        val cand = ControlPoint("nouveau", stamps.now().monotonicNs, PoseGeometry.plane(aimed ?: pose), Vec2(ref.site.e, ref.site.n), reloc)
        val label: (ControlPoint) -> String = { p ->
            val e = active.first { it.id == p.id }
            "${active.filter { it.kind == e.kind }.indexOf(e) + 1} (${if (e.kind == "RELOCALIZATION") "recalage" else "calibrage"})"
        }
        ControlPointCheck.refusal(active.mapNotNull(::toControlPoint), cand, label)?.let { r ->
            DiagLog.i("POSITION", "Point refusé : ${r.message}")
            _state.update { it.copy(forcible = if (r.overridable) ForcibleControlPoint(kind, refUsed, headingDeg, headingSource, headingCorrectionDeg, note, r, pose, aimed, aimSrc) else null) }
            return fail(if (r.overridable) r.message + " Après une perte de suivi ARCore, « Recaler quand même » est possible." else r.message)
        }
        _state.update { it.copy(forcible = null) }
        val e = ControlPointEvent(Ids.new("cp"), stamps.now(), kind, LocalObservation(pose, refUsed), headingDeg, headingSource,
            aimSession = aimed?.p, aimSource = aimSrc, independentControl = target == null && nextIsControl(kind, active))
        gyroRot?.let { gyroRotation[e.id] = it }
        record(e)
        if (atPhone) DiagLog.i("POSITION", "point $kind pris à la position du téléphone (sans viser)")
        if (target != null) { axisYaw(target.xAxis)?.let { targetAxisYaw[e.id] = it }; registerTarget(target.id, ref.site) }
        ar.requestAnchor(e.id, aimed ?: pose, app.lumisite.android.capture.ArTracker.AnchorKind.FLAG)
        resolve(e, before, headingCorrectionDeg, listOfNotNull(note, target?.let { "cible ${it.id}" }, gyroRot?.let { "orientation par gyroscope" }).joinToString(" · ").ifBlank { null })
        if (lossNs != null) explainOrientation(gyroRot != null)
        active.filter { it.kind == "CALIBRATION" }.mapNotNull(::toControlPoint).maxByOrNull { it.tNs }?.let { ControlPointCheck.mismatch(it, cand) }?.let { w ->
            DiagLog.i("POSITION", w)
            _state.update { it.copy(message = w) }
        }
    }

    /** Après un recalage qui suit une perte : dit d'où vient l'orientation, ou ce qu'il reste à faire. */
    private fun explainOrientation(byGyro: Boolean) {
        val say = when {
            orientationPending() -> app.lumisite.core.position.CalibrationTexts.ORIENTATION_UNKNOWN_MESSAGE
            byGyro -> "Recalé, orientation reprise du gyroscope."
            else -> return
        }
        DiagLog.i("POSITION", say)
        _state.update { it.copy(message = say) }
    }

    // ---- Cibles imprimées : enregistrement et recalage automatique (retour terrain du 30/11) ----

    private val targetFixNs = HashMap<String, Long>()

    /** Orientation (rad, repère plan local AR (x, -z)) de l'axe x du QR au moment de chaque point pris sur une cible. */
    private val targetAxisYaw = HashMap<String, Double>()
    /** Points de contrôle automatiques pris sur une cible du réseau au début d'une session neuve (calage sur deux cibles). */
    private val startPairIds = HashSet<String>()

    /**
     * Terrain 01/12 : « il faut sauvegarder le calage des cibles ». 04/12 : il est gardé avec le SITE (réseau de cibles : position plan
     * + orientation plan de l'axe x du QR), plus avec la session — il fallait le redonner au doigt à chaque nouvelle session et sur
     * chaque téléphone. Le dossier de la session en reçoit une copie au format d'origine (exports, versions antérieures).
     */
    private var targetNetworkCache: TargetNetwork? = null

    /** v328 : site et réseau de cibles à partager par le maître (si l'interrupteur de partage est allumé). */
    fun shareMessages() = app.lumisite.core.sync.ShareBuild.from(site, targetNetwork())

    fun targetNetwork(): TargetNetwork = targetNetworkCache ?: repo.siteTargets(site).also { n ->
        targetNetworkCache = n
        if (n.targets.isEmpty()) return@also
        DiagLog.i("CIBLE", "Réseau de cibles du site : ${n.targets.size} cible(s), ${n.lockedCount} verrouillée(s)" + (n.origin?.let { " — $it" } ?: ""))
        // La session garde la copie du réseau dont elle est partie (exports) ; une copie déjà présente n'est pas écrasée ici.
        runCatching { java.io.File(sessionDir(), TargetNetworks.FILE).takeIf { !it.exists() }?.writeText(TargetNetworks.encodeLegacy(n)) }
    }

    fun savedTargets(): Map<String, SiteTarget> = targetNetwork().byId()

    /** Enregistre le réseau modifié ([n] différent du réseau courant) ; faux s'il n'a pas changé ou si l'écriture a échoué. */
    private fun saveNetwork(n: TargetNetwork, what: String): Boolean {
        if (n === targetNetwork()) return false
        return try {
            repo.saveSiteTargets(site, n)
            targetNetworkCache = n
            runCatching { java.io.File(sessionDir(), TargetNetworks.FILE).writeText(TargetNetworks.encodeLegacy(n)) }
                .onFailure { DiagLog.e("CIBLE", "Copie du calage des cibles dans la session impossible", it) }
            true
        } catch (e: Exception) {
            DiagLog.e("CIBLE", "Impossible de sauvegarder $what", e)
            false
        }
    }

    /**
     * Une cible posée sur le plan (calibrage ou recalage manuel) : position enregistrée ; orientation gardée si elle n'a pas bougé.
     * Une cible verrouillée du réseau (cotée, ou issue d'un ajustement) garde sa position de référence.
     */
    private fun registerTarget(id: String, site: Enu) {
        saveNetwork(TargetNetworks.withTap(targetNetwork(), id, site.e, site.n, System.currentTimeMillis(), sessionId), "le calage de $id")
    }

    /**
     * Cible visible dont la position est verrouillée dans le réseau du site : sa place sur le plan est connue, aucun point n'est à
     * toucher sur la carte pour s'y caler (Session > Calibrer / Recaler).
     */
    fun lockedTargetReference(): ReferencePoint? {
        if (simThread != null) return null
        val t = ar.visibleTarget() ?: return null
        val s = targetNetwork()[t.id]?.takeIf { it.locked } ?: return null
        return ReferencePoint("Cible ${t.id}", Enu(s.e, s.n), source = "TARGET")
    }

    private fun axisYaw(a: app.lumisite.core.compute.V3): Double? =
        if (kotlin.math.hypot(a.x, a.z) < 0.3) null else kotlin.math.atan2(-a.z, a.x)

    /** Après un calcul fiable (>= 2 points, résidu <= 0,5 m), l'orientation plan de chaque cible du calcul est sauvegardée. */
    private fun learnTargetYaws(sol: app.lumisite.core.position.Solution, tr: Similarity2D, evs: List<ControlPointEvent>) {
        if (evs.size < 2 || sol.rmsM > 0.5) return
        evs.forEach { e ->
            val id = app.lumisite.core.compute.Targets.idOfAimSource(e.aimSource) ?: return@forEach
            val yl = targetAxisYaw[e.id] ?: return@forEach
            if ((sol.residualsM[e.id] ?: 9.0) > 0.5 || e.id in sol.rejected) return@forEach
            // Gardée seulement si elle est meilleure que celle déjà connue (TargetNetworks.withYaw), et si la cible est dans le réseau.
            if (saveNetwork(TargetNetworks.withYaw(targetNetwork(), id, Angles.wrapPi(tr.rotationRad + yl), sol.rmsM, System.currentTimeMillis()), "l'orientation de $id")) {
                DiagLog.i("CIBLE", "orientation de la cible $id sauvegardée (résidu %.2f m)".format(java.util.Locale.ROOT, sol.rmsM))
            }
        }
    }
    private val movedLogNs = HashMap<String, Long>()

    /** Cibles enregistrées : points de calibrage pris sur une cible (aimSource « TARGET:Cxx ») → position plan (le plus récent). */
    fun registeredTargets(): Map<String, Enu> {
        val ev = _state.value.events
        val removed = ev.filterIsInstance<ControlPointRemoved>().mapTo(HashSet()) { it.pointId }
        val out = LinkedHashMap<String, Enu>()
        ev.filterIsInstance<ControlPointEvent>().filter { (it.kind == "CALIBRATION" || it.forcedCause == null) && it.id !in removed }
            .forEach { e -> app.lumisite.core.compute.Targets.idOfAimSource(e.aimSource)?.let { out[it] = e.observation.reference.site } }
        savedTargets().values.forEach { out[it.id] = Enu(it.e, it.n) }
        return out
    }

    /**
     * Une cible enregistrée revue (stable) recale tout seul : après une perte de suivi, ou si sa position prédite s'écarte de plus de
     * 25 cm de sa position plan. Un seul point automatique par cible dans la fenêtre courante (l'ancien est retiré), 15 s au moins
     * entre deux recalages sur la même cible. Le point n'est pas soumis aux contrôles de contradiction : la cible fait foi.
     */
    /** Retire (journal + drapeau AR) tous les points de contrôle actifs pris sur la cible [id] : un seul point par cible. */
    private fun removeTargetPoints(id: String) {
        activeControlEvents().filter { app.lumisite.core.compute.Targets.idOfAimSource(it.aimSource) == id }
            .forEach { old -> record(ControlPointRemoved(Ids.new("ev"), stamps.now(), old.id)); ar.dropAnchor(old.id); anchorPoses.remove(old.id) }
    }

    /**
     * Calage sur deux cibles (début de session, reprise) : la cible [t] en vue et la dernière cible déjà prise dans le repère AR
     * courant doivent être à la même distance l'une de l'autre dans l'AR et dans le réseau du site. Sinon l'une a été déplacée, ou
     * mal placée sur le plan : message à afficher, et pas de calage automatique. Null si tout concorde (ou s'il n'y a rien à comparer).
     */
    private fun startPairProblem(t: app.lumisite.android.capture.ArTracker.TargetSeen, active: List<ControlPointEvent>): String? {
        val net = targetNetwork()
        val b = net[t.id] ?: return null
        // Seulement une cible prise dans le MÊME repère AR : après une perte de suivi ou un saut, les positions AR d'avant ne se
        // comparent plus à celles d'après (le nouveau point rouvre alors la fenêtre de calibrage, ControlPointPolicy).
        val lastLoss = _state.value.events.asReversed().takeWhile { it !is TimeBaseAdded }
            .firstOrNull { it is TrackingStateChanged && it.state == TrackingState.LOST }?.t?.monotonicNs ?: Long.MIN_VALUE
        val other = active.lastOrNull { e ->
            e.t.monotonicNs > lastLoss && e.aimSession != null &&
                app.lumisite.core.compute.Targets.idOfAimSource(e.aimSource)?.let { it != t.id && net[it] != null } == true
        } ?: return null
        val a = net[app.lumisite.core.compute.Targets.idOfAimSource(other.aimSource)!!]!!
        val localA = anchorPoses[other.id]?.let { PoseGeometry.plane(it) } ?: other.aimSession!!.let { Vec2(it[0], -it[2]) }
        val localB = Vec2(t.center.x, -t.center.z)
        if (TargetNetworks.pairMismatchM(a, localA, b, localB) <= TargetNetworks.pairToleranceM(a, b)) return null
        return "Cibles ${a.id} et ${b.id} : %.2f m mesurés, %.2f m dans le réseau du site. L'une a été déplacée ou mal placée : pas de calage automatique (Calibrer pour la replacer)."
            .format(java.util.Locale.FRANCE, (localA - localB).norm(), (a.plan - b.plan).norm())
    }

    /**
     * Contrôle en direct de la précision : écart (m) entre la place connue d'une cible en vue et l'endroit où le calage courant la
     * voit. Null tant que la session n'est pas calée ou que la cible est inconnue.
     */
    fun targetDeviationM(t: app.lumisite.android.capture.ArTracker.TargetSeen): Double? {
        val seg = activeSegment() ?: return null
        val site = registeredTargets()[t.id] ?: return null
        val p = Aim.toSite(t.center, seg.transform)
        return kotlin.math.hypot(p.e - site.e, p.n - site.n)
    }

    private fun autoTargetFix() {
        val st = _state.value
        if (st.tracking != TrackingState.TRACKING || simThread != null) return
        val seg = activeSegment()
        val reopened = seg == null && needsReposition()
        val t = ar.visibleTarget(800) ?: return
        val site = registeredTargets()[t.id] ?: return
        // 04/12 : session pas encore calée et cible connue (réseau du site) → calage automatique, comme à une reprise : plus rien à
        // toucher sur la carte en début de session.
        val fresh = seg == null && !reopened
        // Une session neuve ne se cale seule que sur DEUX cibles du réseau (contrôle de leur distance, cap donné par leur ligne de base) :
        // une feuille déplacée depuis la dernière visite ne peut pas la tromper. Un réseau d'une seule cible ne déclenche rien.
        if (fresh && targetNetwork().targets.size < 2) return
        val starting = reopened || fresh
        val pred = seg?.let { Aim.toSite(t.center, it.transform) }
        val dev = pred?.let { kotlin.math.hypot(it.e - site.e, it.n - site.n) } ?: 0.0
        val now = stamps.now().monotonicNs
        val lastFix = targetFixNs[t.id]
        // Perte de suivi (ou saut du repère AR) depuis le dernier calage, non encore levée par une cible retrouvée à sa place.
        val since = seg?.let { maxOf(it.fromNs, frameConfirmedNs) } ?: 0L
        val lostSince = seg != null && st.events.asReversed().takeWhile { it !is TimeBaseAdded }.any {
            it is TrackingStateChanged && it.state == TrackingState.LOST && it.t.monotonicNs > since
        }
        // v323 : un saut du repère AR reporté sur le calage reste à confirmer : la cible fait foi, comme après une perte.
        val carried = seg != null && carryPendingNs != 0L
        val recovering = starting || lostSince || carried
        val localYaw = axisYaw(t.xAxis)
        val yawKnown = !fresh && savedTargets()[t.id]?.yawMapRad != null && localYaw != null
        // Terrain 03/12 : après une perte, si la cible est retrouvée à sa place avec l'ancien calage, le repère AR n'a pas bougé :
        // on garde le calage à plusieurs points (plus précis qu'un recalage sur une seule cible).
        if ((lostSince || carried) && dev < FRAME_KEPT_M) {
            carryPendingNs = 0L
            showHiddenFlags()
            frameConfirmedNs = now
            movedIds.clear()
            DiagLog.i("CIBLE", "cible ${t.id} retrouvée à %.2f m de sa place après une perte de suivi : repère AR inchangé, calage conservé".format(java.util.Locale.ROOT, dev))
            _state.update { it.copy(message = "Cible ${t.id} retrouvée à sa place : calage conservé.", aimCue = AimCue("Cible ${t.id} · calage confirmé", complete = true)) }
            return
        }
        // Reprise : une cible dont l'orientation est connue suffit. Session neuve, ou orientation inconnue : deux cibles différentes
        // du site donnent le calage (04/12 ; avant, il fallait passer par « Recaler sur deux repères »).
        if (starting) {
            val active = activeControlEvents()
            val waiting = "Cible ${t.id} reconnue · montrez une 2e cible du site, à plus de 2 m, pour finir le calage."
            if (!yawKnown && active.any { app.lumisite.core.compute.Targets.idOfAimSource(it.aimSource) == t.id }) {
                // Déjà prise : on attend une AUTRE cible. Le message n'est affiché que si le réseau du site en connaît une autre.
                if (st.message != waiting && targetNetwork().targets.any { it.id != t.id })
                    _state.update { it.copy(message = waiting, aimCue = AimCue("Cible ${t.id} · montrez une 2e cible", complete = false)) }
                return
            }
            startPairProblem(t, active)?.let { problem ->
                if (now - (movedLogNs[t.id] ?: 0L) > 10_000_000_000L) {
                    movedLogNs[t.id] = now
                    DiagLog.i("CIBLE", "pas de calage automatique : $problem")
                    _state.update { it.copy(message = problem) }
                }
                return
            }
        }
        // Après une perte : un seul point repris sans orientation connue → la 2e cible vue (différente) donne l'orientation, quel que soit l'écart.
        val pending = seg != null && orientationPending() &&
            activeControlEvents().none { app.lumisite.core.compute.Targets.idOfAimSource(it.aimSource) == t.id }
        val forced = recovering || pending
        if (!forced && lastFix != null && now - lastFix < 15_000_000_000L) return
        if (!forced && dev > app.lumisite.core.compute.Targets.MOVED_THRESHOLD_M) {
            // Terrain 03/12 : C02, C03 et C04 vues à 5-6 m de leur place après un changement de repère ARCore non signalé.
            // Deux cibles différentes « déplacées » = c'est le repère AR qui a bougé : traité comme une perte, la cible vue recale au passage suivant.
            movedIds += t.id
            if (movedIds.size >= 2) {
                movedIds.clear()
                markFrameJump("CIBLES_DECALEES", dev)
                return
            }
            // Une seule cible loin de sa place : réutilisée ailleurs ? On ne recale pas dessus ; la recalibrer l'enregistre à sa nouvelle place.
            if (now - (movedLogNs[t.id] ?: 0L) > 10_000_000_000L) {
                movedLogNs[t.id] = now
                DiagLog.i("CIBLE", "cible ${t.id} à %.1f m de sa place enregistrée : déplacée ? pas de recalage automatique".format(java.util.Locale.FRANCE, dev))
                _state.update { it.copy(message = "Cible ${t.id} déplacée ? (%.1f m de sa place enregistrée) : montrez une autre cible, ou Calibrer pour l'enregistrer ici.".format(java.util.Locale.FRANCE, dev)) }
            }
            return
        }
        // 04/12 : une cible verrouillée du réseau (place sûre) recale dès 10 cm d'écart ; un point touché, à partir de 25 cm.
        if (!forced && dev < TargetNetworks.recalThresholdM(targetNetwork()[t.id], app.lumisite.core.compute.Targets.RECAL_THRESHOLD_M)) return
        // v321 (terrain 14/12) : un point validé sur cette cible, encore à sa place dans le repère AR, n'est jamais remplacé par un
        // recalage « (auto) » : l'écart prédit venait du calage d'avant ce point, pas d'un repère qui aurait bougé.
        val onTarget = activeControlEvents().filter { app.lumisite.core.compute.Targets.idOfAimSource(it.aimSource) == t.id }.mapNotNull { e ->
            anchorPoses[e.id]?.let { PoseGeometry.plane(it) } ?: e.aimSession?.let { Vec2(it[0], -it[2]) }
        }
        if (!app.lumisite.core.compute.TargetRefix.shouldReplace(onTarget, Vec2(t.center.x, -t.center.z), dev, forced)) return
        val pose = trackedPose() ?: return
        // Terrain 02/12 : un seul point (et un seul drapeau) par cible : le nouveau remplace tous les anciens de cette cible.
        removeTargetPoints(t.id)
        val aimed = pose.copy(p = listOf(t.center.x, t.center.y, t.center.z))
        val ref = ReferencePoint("Cible ${t.id} (auto)", site, source = "TARGET")
        val e = ControlPointEvent(Ids.new("cp"), stamps.now(), "RELOCALIZATION", LocalObservation(pose, ref), null, null,
            forcedCause = "cible ${t.id} revue", aimSession = aimed.p, aimSource = app.lumisite.core.compute.Targets.aimSource(t.id), independentControl = false)
        val why = when {
            fresh -> "au début de la session"
            reopened -> "à la reprise de la visite"
            lostSince -> "après une perte de suivi"
            carried -> "après un saut du repère AR"
            pending -> "2e cible, orientation confirmée"
            else -> "écart %.2f m".format(java.util.Locale.FRANCE, dev)
        }
        if (lostSince) gyroRotationNow()?.let { gyroRotation[e.id] = it }
        record(e)
        localYaw?.let { targetAxisYaw[e.id] = it }
        if (fresh) startPairIds += e.id
        ar.requestAnchor(e.id, aimed, app.lumisite.android.capture.ArTracker.AnchorKind.FLAG)
        resolve(e, seg, null, "recalage automatique sur la cible ${t.id}")
        val resolved = activeSegment() ?: run {
            // 1re cible d'un début de session ou d'une reprise, sans orientation connue : en attente de la 2e.
            if (starting) {
                DiagLog.i("CIBLE", "cible ${t.id} prise ($why), en attente d'une 2e cible pour le calage")
                _state.update { it.copy(message = "Cible ${t.id} reconnue · montrez une 2e cible du site, à plus de 2 m, pour finir le calage.",
                    aimCue = AimCue("Cible ${t.id} · montrez une 2e cible", complete = false)) }
            }
            return
        }
        if (resolved.eventId == seg?.eventId) return
        targetFixNs[t.id] = now
        carryPendingNs = 0L
        movedIds.clear()
        val orientationOk = !orientationPending()
        DiagLog.i("CIBLE", "recalage automatique sur la cible ${t.id} ($why)" + if (orientationOk) "" else " · orientation à confirmer par une 2e cible")
        _state.update { it.copy(
            message = if (orientationOk) "Recalage automatique sur la cible ${t.id} ($why)." else "Cible ${t.id} recalée · montrez une 2e cible pour confirmer l'orientation.",
            aimCue = AimCue(if (orientationOk) "Cible ${t.id} · Recalage effectué" else "Cible ${t.id} · montrez une 2e cible", complete = orientationOk)) }
    }

    private val movedIds = HashSet<String>()
    /** Instant (horloge monotone) où une cible a été retrouvée à sa place après une perte : le repère AR n'avait pas bougé. */
    @Volatile private var frameConfirmedNs = 0L

    /**
     * Après une perte de suivi : un seul point repris et sans orientation connue (ni cap, ni orientation de cible sauvegardée).
     * L'orientation utilisée est celle d'avant la perte : à confirmer par un 2e point (la position reste « à recaler » d'ici là).
     */
    fun orientationPending(): Boolean {
        val ev = _state.value.events
        val lastLoss = ev.lastOrNull { it is TrackingStateChanged && it.state == TrackingState.LOST }?.t?.monotonicNs ?: return false
        val pts = solveEvents()
        if (pts.isEmpty() || pts.any { it.t.monotonicNs < lastLoss }) return false
        return Orientation.unknown(pts.mapNotNull(::toControlPoint))
    }

    /**
     * Décision A (09/11), Session > Calibrer / Recaler > « Recaler quand même »: records the refused contradictory point at
     * the current phone position, with the user's [cause] and the overridden refusal. Older points are kept (the user
     * removes them from the table if needed); a reused map point stays refused.
     */
    fun forceControlPoint(cause: String) {
        val f = _state.value.forcible ?: return
        trackedPose() ?: return fail(poseUnavailable("Recalage forcé"))
        val pose = f.pose
        val before = activeSegment()
        val active = activeControlEvents()
        val cand = ControlPoint("nouveau", stamps.now().monotonicNs, PoseGeometry.plane(f.aimed ?: pose), Vec2(f.ref.site.e, f.ref.site.n), f.kind == "RELOCALIZATION")
        ControlPointCheck.sameMapPoint(active.mapNotNull(::toControlPoint), cand)?.let { _state.update { s -> s.copy(forcible = null) }; return fail(it.message) }
        _state.update { it.copy(forcible = null) }
        val e = ControlPointEvent(Ids.new("cp"), stamps.now(), f.kind, LocalObservation(pose, f.ref), f.headingDeg, f.headingSource,
            forcedCause = cause, forcedRefusal = f.refusal.message, forcedAgainst = f.refusal.conflictId, aimSession = f.aimed?.p, aimSource = f.aimSource, independentControl = nextIsControl(f.kind, active))
        DiagLog.i("POSITION", "Point forcé par l'utilisateur (${f.kind}) : cause « $cause » ; refus ignoré : ${f.refusal.message}")
        record(e)
        ar.requestAnchor(e.id, f.aimed ?: pose, app.lumisite.android.capture.ArTracker.AnchorKind.FLAG)
        resolve(e, before, f.headingCorrectionDeg, listOfNotNull(f.note, "forcé : $cause").joinToString(" · "))
        _state.update { it.copy(message = "Point forcé enregistré (cause : $cause). Les points précédents sont conservés : supprimez-les dans le tableau s'ils sont faux. " + (it.message ?: "")) }
    }

    /** Last loss of ARCore tracking journaled in this session (« 18:23:34, INSUFFICIENT_FEATURES »), shown before forcing. */
    fun lastTrackingLoss(): String? = _state.value.events.filterIsInstance<TrackingStateChanged>()
        .let { ev -> ev.drop(ev.indexOfFirst { it.state == TrackingState.TRACKING } + 1).takeIf { ev.any { it.state == TrackingState.TRACKING } }.orEmpty() }
        .lastOrNull { it.state != TrackingState.TRACKING }?.let {
        java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.FRANCE).format(java.util.Date(it.t.utcEpochMs)) + (it.reason?.let { r -> ", $r" } ?: "")
    }

    /** Session > Calibrer: quality of the live calibration (bon / moyen / insuffisant), null before the first point. */
    fun calibrationGrade(): CalibrationQuality.Grade? {
        val pts = solveEvents().mapNotNull(::toControlPoint)
        return if (pts.isEmpty()) null else CalibrationQuality.grade(pts, _state.value.controlSolution, controlResidualM())
    }

    /** Session > Calibrer > « Contrôler ici »: distance between the phone position and a known map point, not used in the solve. */
    fun controlCheck(ref: ReferencePoint): Double? {
        val pose = trackedPose() ?: run { fail(poseUnavailable("Contrôle")); return null }
        val seg = activeSegment() ?: run { fail("Contrôle impossible : aucun calibrage actif."); return null }
        val p = seg.transform.apply(PoseGeometry.plane(pose))
        val d = (p - Vec2(ref.site.e, ref.site.n)).norm()
        DiagLog.i("POSITION", "Point de contrôle (hors calcul) ${ref.label} : écart " + "%.2f".format(java.util.Locale.ROOT, d) + " m")
        _state.update { it.copy(message = "Point de contrôle (non utilisé dans le calcul) : écart " + "%.2f".format(java.util.Locale.FRANCE, d) + " m" + if (d > 1.0) " : calibrage imprécis." else ".") }
        return d
    }

    // ------------------------------------------------------------------ recalage sur 2 repères (v176f F3, reprise)

    /** Première visée « Recaler sur 2 repères » figée en attente du 2e repère (côté AR conservé : pas de pose plus récente). */
    private class PendingRepere(val event: ControlPointEvent, val local: Vec2, val target: Vec2, val pose: PoseSample)
    private var pendingRepere: PendingRepere? = null

    /** Session > Calibrer > « Recaler sur 2 repères » : arme (ou ré-arme) la séquence, sans toucher aux points déjà pris. */
    fun recal2Reset() { pendingRepere = null }

    /** Visée admise pour un repère de calibrage/recalage : plan de sol détecté, ou point mesuré par profondeur quand l'appareil vise le sol. */
    private fun floorAimOk(source: String): Boolean =
        source == "AR_PLANE" || (source == app.lumisite.core.compute.Aim.SRC_DEPTH && ar.aimSurface.value == "SOL")

    /** Côté AR de la visée : le point visé au réticule (comme Session > Calibrer), ou la pose du téléphone en poses simulées. */
    private fun aimedOrNull(pose: PoseSample): Pair<PoseSample?, app.lumisite.core.compute.AimResult.Hit?> {
        val hit = (ar.aim.value as? app.lumisite.core.compute.AimResult.Hit)?.takeIf { floorAimOk(it.source) }
        return (hit?.point?.let { pose.copy(p = listOf(it.x, it.y, it.z)) }) to hit
    }

    /**
     * Repère « à confirmer » de la session précédente visé au réticule puis touché sur la carte (dans l'ordre indiqué).
     * 1re visée : enregistrée, en attente ; 2e : la transformation est estimée ([TwoMarkerRecal]) et journalisée en
     * [CalibrationEvent]. Retourne vrai quand la visée est enregistrée (même si la paire reste à compléter).
     */
    fun recal2Aim(row: ControlRow): Boolean {
        val pose = trackedPose() ?: run { fail(poseUnavailable("Recalage sur 2 repères")); return false }
        val (aimed, hit) = aimedOrNull(pose)
        if (simThread == null && ar.aim.value != null && hit == null) {
            fail("Recalage sur 2 repères : visez le repère au réticule (marque réelle, sur un plan détecté).")
            return false
        }
        val ref = row.e.observation.reference
        val local = aimed?.let { Vec2(it.p[0], -it.p[2]) } ?: PoseGeometry.plane(pose)
        val target = Vec2(ref.site.e, ref.site.n)
        pendingRepere?.let { first ->
            // Paire refusée avant le calcul : même repère, ou correspondance contradictoire (mêmes règles que le tableau).
            if ((first.target - target).norm() < ControlPointCheck.MIN_MAP_SEPARATION_M) {
                fail("Même repère (à %.1f m du 1er) : visez le repère indiqué, à plus de %.0f m."
                    .format(java.util.Locale.FRANCE, (first.target - target).norm(), ControlPointCheck.MIN_MAP_SEPARATION_M))
                return false
            }
            val a = ControlPoint(first.event.id, first.event.t.monotonicNs, first.local, first.target, false)
            ControlPointCheck.contradiction(a, ControlPoint("nouveau", stamps.now().monotonicNs, local, target, false))?.let {
                fail("Repères contradictoires : déplacement AR de %.1f m entre les visées, repères à %.1f m sur le plan. Revisez la visée."
                    .format(java.util.Locale.FRANCE, (first.local - local).norm(), (first.target - target).norm()))
                return false
            }
        }
        val e = ControlPointEvent(Ids.new("cp"), stamps.now(), "CALIBRATION", LocalObservation(pose, ref),
            aimSession = aimed?.p, aimSource = hit?.source)
        record(e)
        ar.requestAnchor(e.id, aimed ?: pose, app.lumisite.android.capture.ArTracker.AnchorKind.FLAG)
        val first = pendingRepere
        if (first == null) {
            pendingRepere = PendingRepere(e, local, target, pose)
            _state.update { it.copy(message = "Repère ${row.n} visé. Visez le repère suivant au réticule, puis touchez-le sur la carte.") }
            return true
        }
        val est = TwoMarkerRecal.estimate(TwoMarkerRecal.Observation(first.local, first.target), TwoMarkerRecal.Observation(local, target))
        if (est == null) {
            // La visée reste au tableau : elle devient le 1er point d'une autre paire, ou sert au calibrage avec cap.
            pendingRepere = PendingRepere(e, local, target, pose)
            fail("Repères trop proches (moins de %.1f m) : la rotation ne peut pas être estimée. Visez un repère plus éloigné, ou complétez avec le cap (Calibrer)."
                .format(java.util.Locale.FRANCE, TwoMarkerRecal.MIN_SEPARATION_M))
            return true
        }
        pendingRepere = null
        _state.update {
            it.copy(controlSolution = Solution(est.transform, mapOf(first.event.id to est.residualsM[0], e.id to est.residualsM[1]),
                emptySet(), mapOf(first.event.id to 1.0, e.id to 1.0), est.rmsM, "TWO_MARKERS", null))
        }
        val summary = "2 repères, résidu RMS " + "%.2f".format(java.util.Locale.FRANCE, est.rmsM) + " m (TWO_MARKERS)"
        DiagLog.i("POSITION", "Recalage sur 2 repères : $summary rot=" + "%.2f".format(java.util.Locale.ROOT, Math.toDegrees(est.transform.rotationRad)) + "°")
        record(CalibrationEvent(Ids.new("cal"), stamps.now(), CalibrationMethod.MULTI_POINT, listOf(first.event.observation, e.observation),
            transform = est.transform, scaleFixed = true, residualM = est.rmsM,
            notes = "recalage sur 2 repères de la session précédente (visées au réticule)"), "Recalage sur 2 repères : $summary")
        markCalibration(pose, "Recalage sur 2 repères, repère ${row.n}")
        return true
    }

    /**
     * 3e repère (ou suivant) visé après le recalage : écart mesuré et journalisé comme point de contrôle indépendant
     * (hors calcul). Null quand la visée n'a pas pu être prise (message affiché).
     */
    fun recal2Control(row: ControlRow): Double? {
        val pose = trackedPose() ?: run { fail(poseUnavailable("Contrôle")); return null }
        val seg = activeSegment() ?: run { fail("Contrôle impossible : aucun calibrage actif (visez d'abord 2 repères)."); return null }
        val (aimed, hit) = aimedOrNull(pose)
        if (simThread == null && ar.aim.value != null && hit == null) {
            fail("Contrôle : visez le repère au réticule.")
            return null
        }
        val ref = row.e.observation.reference
        val local = aimed?.let { Vec2(it.p[0], -it.p[2]) } ?: PoseGeometry.plane(pose)
        val d = TwoMarkerRecal.controlResidualM(seg.transform, TwoMarkerRecal.Observation(local, Vec2(ref.site.e, ref.site.n)))
        val e = ControlPointEvent(Ids.new("cp"), stamps.now(), "CALIBRATION", LocalObservation(pose, ref),
            aimSession = aimed?.p, aimSource = hit?.source, independentControl = true)
        record(e)
        ar.requestAnchor(e.id, aimed ?: pose, app.lumisite.android.capture.ArTracker.AnchorKind.FLAG)
        DiagLog.i("POSITION", "Repère de contrôle ${row.n} (recalage 2 repères, hors calcul) : écart %.2f m".format(java.util.Locale.ROOT, d))
        _state.update {
            it.copy(message = "Repère ${row.n} contrôlé : écart " + "%.2f".format(java.util.Locale.FRANCE, d) + " m" +
                if (d > CalibrationQuality.ALERT_M) " : au-delà de 0,5 m, recalage à vérifier." else ".")
        }
        return d
    }

    fun removeControlPoint(id: String) {
        val before = activeSegment()
        _state.update { it.copy(forcible = null) }
        record(ControlPointRemoved(Ids.new("ev"), stamps.now(), id))
        ar.dropAnchor(id); anchorPoses.remove(id)
        resolve(null, before)
    }

    /** « Nouveau calibrage » empties both tables, « Nouveau recalage » only the relocalizations. */
    fun clearControlPoints(relocalizationsOnly: Boolean) {
        val before = activeSegment()
        pendingRepere = null
        _state.update { it.copy(forcible = null) }
        ControlPointPolicy.idsToClear(_state.value.events, relocalizationsOnly).forEach { record(ControlPointRemoved(Ids.new("ev"), stamps.now(), it)); ar.dropAnchor(it); anchorPoses.remove(it) }
        resolve(null, before)
    }

    /** Drapeaux déjà retirés de l'écran à la fermeture d'une fenêtre de calibrage (perte de suivi suivie d'un point repris). */
    private val closedFlagsDropped = HashSet<String>()

    /**
     * v321 (terrain 14/12) : quand une perte de suivi ferme la fenêtre de calibrage, les drapeaux de ses points restaient à l'écran,
     * décalés dans le nouveau repère AR (et en dehors des cibles). Ils sont retirés dès qu'un point repris ouvre la fenêtre suivante ;
     * les points restent au journal et dans « session précédente ».
     */
    private fun dropClosedWindowFlags() {
        ControlPointPolicy.closedByLoss(_state.value.events).forEach { old ->
            if (closedFlagsDropped.add(old.id)) { ar.dropAnchor(old.id); anchorPoses.remove(old.id) }
        }
    }

    private fun resolve(trigger: ControlPointEvent?, before: TrajectoryCorrector.Segment?, headingCorrectionDeg: Double? = null, note: String? = null) {
        dropClosedWindowFlags()
        if (trigger != null && isControlEvent(trigger)) {
            val d = controlResidualM()
            val msg = "Point de contrôle (5e point, hors calcul) : écart " + (d?.let { "%.2f m".format(java.util.Locale.FRANCE, it) } ?: "non calculé") +
                if (d != null && d > CalibrationQuality.ALERT_M) " : au-delà de 0,5 m, calibrage à vérifier." else "."
            DiagLog.i("POSITION", msg)
            _state.update { it.copy(message = msg) }
            return
        }
        val evs = solveEvents()
        val pts = evs.mapNotNull(::toControlPoint)
        val now = stamps.now()
        if (pts.isEmpty()) {
            _state.update { it.copy(controlSolution = null, message = if (before != null) "Tableau vide : la transformation précédente reste active jusqu'au prochain point." else null) }
            return
        }
        val sol = CalibrationSolver.solve(pts, now.monotonicNs, before?.transform?.rotationRad, solverSettings)
        if (sol == null) {
            _state.update { it.copy(controlSolution = null, message = "Point enregistré. Ajoutez un 2e point à plus de 2 m, ou saisissez le cap de visée du 1er point, pour calibrer.") }
            return
        }
        var tr = sol.transform
        val anchor = pts.firstOrNull { it.id == sol.anchorId }
        if (headingCorrectionDeg != null && anchor != null) tr = Similarity2D.fromPointAndRotation(anchor.local, anchor.target, tr.rotationRad - Math.toRadians(headingCorrectionDeg))
        val worst = sol.residualsM.filterKeys { it !in sol.rejected }.maxByOrNull { it.value }
        val alert = if (worst != null && worst.value > CalibrationQuality.ALERT_M)
            " Attention : point ${evs.indexOfFirst { it.id == worst.key } + 1} à " + "%.2f".format(java.util.Locale.FRANCE, worst.value) + " m (> 0,5 m), excluez-le ou revisez-le." else ""
        val summary = "${pts.size} point(s), ${sol.rejected.size} rejeté(s), résidu RMS " + "%.2f".format(sol.rmsM) + " m (${sol.method})" + alert
        _state.update { it.copy(controlSolution = sol) }
        runCatching { learnTargetYaws(sol, tr, evs.filter { it.id !in sol.rejected }) }
        if (trigger?.kind == "RELOCALIZATION" && before != null) {
            val local = PoseGeometry.plane(observationNow(trigger).pose!!); val b = before.transform.apply(local); val a = tr.apply(local)
            record(RelocalizationEvent(Ids.new("rel"), now, trigger.observation, Enu(b.x, b.y), Enu(a.x, a.y), (a - b).norm(), before.transform, tr,
                "MULTI_POINT_WEIGHTED", headingCorrectionDeg, notes = listOfNotNull(note, summary).joinToString(" · ")), "Recalage : position déplacée de " + "%.2f".format((a - b).norm()) + " m. $summary")
        } else {
            record(CalibrationEvent(Ids.new("cal"), now, CalibrationMethod.MULTI_POINT, evs.filter { it.id !in sol.rejected }.map(::observationNow),
                headingDeg = evs.firstNotNullOfOrNull { it.headingDeg }, headingSource = evs.firstNotNullOfOrNull { it.headingSource },
                transform = tr, scaleFixed = true, residualM = sol.rmsM, notes = "points=${pts.map { it.id }} rejetés=${sol.rejected}"), "Calibrage : $summary")
            trigger?.observation?.pose?.let { markCalibration(it, "Calibrage, point ${evs.count { e -> e.kind == "CALIBRATION" }}") }
        }
        DiagLog.i("POSITION", "Transformation recalculée : $summary rot=" + "%.2f".format(java.util.Locale.ROOT, Math.toDegrees(tr.rotationRad)) + "° t=(" + "%.2f, %.2f".format(java.util.Locale.ROOT, tr.tx, tr.ty) + ")")
        // 2c: reprise de session — le calibrage vient d'être rétabli sur un repère AR tout neuf : recréer les ancres.
        if (before == null && _state.value.events.any { it is TimeBaseAdded }) activeSegment()?.let { runCatching { restoreAnchors(it) } }
    }

    private var simThread: Thread? = null

    /** Debug/CI only ([DebugFlags.simulatedPoses]): TRACKING poses walking a 6 m circle at 0.6 m/s, source SIMULATED_DEBUG in the journal. */
    fun startSimulatedPoses() {
        if (simThread != null || !app.lumisite.android.BuildConfig.DEBUG) return
        DiagLog.i("SESSION", "Poses AR SIMULÉES (débogage) : aucune mesure réelle")
        simThread = Thread({
            val t0 = AndroidClock.monotonicNs()
            while (!closed) {
                val a = (AndroidClock.monotonicNs() - t0) / 1e9 * 0.1
                onArFrame(PoseSample(stamps.now(), listOf(6 * kotlin.math.cos(a) - 6, 0.0, -6 * kotlin.math.sin(a)), listOf(0.0, kotlin.math.sin(a / 2), 0.0, kotlin.math.cos(a / 2)),
                    TrackingState.TRACKING, source = "SIMULATED_DEBUG"), TrackingState.TRACKING, null)
                Thread.sleep(100)
            }
        }, "lumisite-poses-simulees").apply { isDaemon = true; start() }
    }

    fun relocalize(ref: ReferencePoint, headingCorrectionDeg: Double?, note: String?) {
        val pose = trackedPose() ?: return fail(poseUnavailable("Recalage"))
        val seg = activeSegment() ?: return fail("Recalage impossible : aucune calibration initiale.")
        val e = Relocalizer.relocalize(Ids.new("rel"), stamps.now(), pose, ref, seg.transform, headingCorrectionDeg, note)
        record(e, "Recalage : écart estimé/recalé = %.2f m.".format(e.deltaM))
    }

    val catalog: EquipmentCatalog = CatalogStore.get(ctx)

    /** Catalogue 2.0 (codes LS_* + types LS_PERSO_* locaux) : sélecteur Relevé / Annoter > Poser. */
    private val _lsCatalog = MutableStateFlow(CatalogStore.getLs(ctx))
    val lsCatalog: StateFlow<LsCatalog> = _lsCatalog.asStateFlow()

    /** Item du catalogue 2.0 pour un code LS_* ou un ancien nom de bloc (relecture des relevés 1.0). */
    fun lsItem(id: String): LsItem? = _lsCatalog.value.byCodeOrLegacy(id)

    /** « Ajouter un type… » : crée un LS_PERSO_<n> dans [famille], persistant et exporté avec son libellé. */
    fun addPersonalType(famille: String, label: String): LsItem? {
        val name = label.trim()
        if (name.isEmpty()) { fail("Nom de type vide."); return null }
        val code = LsCatalog.nextPersonalCode(_lsCatalog.value.items)
        val item = LsItem(code = code, label = name, famille = famille, type = name, isBlock = false, symbole = "autre")
        runCatching { CatalogStore.appendPersonal(ctx, item) }
            .onFailure { fail("Type non enregistré : ${it.message}"); return null }
        _lsCatalog.value = CatalogStore.getLs(ctx)
        return item
    }

    /** Famille résolue pour [survey]/[editSurvey] : code LS_*, ancien nom via les alias, sinon catalogue 1.0. */
    private class ResolvedFamily(val kind: String, val label: String, val schema: String?, val dxf: DxfHint?, val payload: (JsonObject?) -> JsonObject)

    private fun resolveFamily(familyId: String): ResolvedFamily? {
        lsItem(familyId)?.let { it ->
            return ResolvedFamily(it.code, it.label, LS_PAYLOAD_SCHEMA,
                if (it.isBlock) DxfHint(layer = it.calque ?: "RES - Elec", blockName = it.blocDwg ?: it.code) else null) { d -> lsPayload(it, d) }
        }
        val fam = catalog.find(familyId) ?: return null
        return ResolvedFamily(fam.blockName, fam.label, EquipmentCatalog.PAYLOAD_SCHEMA,
            if (fam.isBlock) DxfHint(layer = fam.defaultLayer, blockName = fam.blockName) else null) { d -> equipmentPayload(fam, d) }
    }

    private fun equipmentPayload(fam: CatalogEntry, details: JsonObject?) = buildJsonObject {
        put("catalog_version", catalog.version)
        put("block_name", fam.blockName)
        if (details != null) put("details", details)
    }

    /** Payload d'un relevé du catalogue 2.0 : le code, le libellé et la correspondance bureau voyagent avec l'objet. */
    private fun lsPayload(item: LsItem, details: JsonObject?) = buildJsonObject {
        put("catalog_version", _lsCatalog.value.version)
        put("ls_code", item.code)
        put("ls_label", item.label)
        put("ls_famille", item.famille)
        item.calque?.let { put("calque", it) }
        item.blocDwg?.let { put("bloc_dwg", it) }
        put("block_name", item.blocDwg ?: item.code)
        if (details != null) put("details", details)
    }

    /** Records an equipment of the catalog. Returns false (and explains why) when no position can be computed. */
    /** Id of the last record created by [survey] (used to propose the photo right after the placement). */
    var lastSurveyId: String? = null
        private set

    data class SurveySight(val pose: PoseSample, val calibrationId: String, val trackingId: String?) {
        val origin: V3 get() = V3(pose.p[0], pose.p[1], pose.p[2])
        val direction: V3 get() = Aim.forward(pose.q)
    }

    fun startSurveySight(): SurveySight? = captureSurveySight()?.also {
        guideAim("Visée 1/2 · Décalez-vous", "Décalez-vous sur le côté, puis visez le même point au réticule.")
    }

    private fun captureSurveySight(): SurveySight? {
        val seg = activeSegment() ?: run { guideAim("Calibrez le site"); return null }
        val st = _state.value
        val trackingEvent = st.events.lastOrNull { it is TrackingStateChanged } as? TrackingStateChanged
        val pose = trackedPose()?.takeIf {
            AndroidClock.monotonicNs() - it.t.monotonicNs in 0..500_000_000L &&
                (trackingEvent == null || it.t.monotonicNs >= trackingEvent.t.monotonicNs)
        } ?: run { guideAim("Suivi indisponible · Stabilisez", poseUnavailable("Visée")); return null }
        return SurveySight(pose, seg.eventId, trackingEvent?.id)
    }

    private var uncertainRefusalNs = 0L

    /**
     * [atPhone] (03/12) : « sous l'objet ». Le suivi ARCore se dégrade dès que la caméra ne voit qu'un plafond uni (5 pertes le 03/12,
     * toutes en visant un luminaire). On se place sous le luminaire, téléphone tenu normalement (la caméra voit le sol et les murs),
     * et la position enregistrée est celle du téléphone.
     */
    fun survey(familyId: String, note: String?, manual: ReferencePoint?, details: JsonObject? = null, firstSight: SurveySight? = null, atPhone: Boolean = false): Boolean {
        val fam = resolveFamily(familyId) ?: return fail("Famille inconnue du catalogue : « $familyId »").let { false }
        val st = _state.value
        // Terrain 02/12 : 12 relevés pris après une perte de suivi sans recalage, à 14 m du bâtiment. On refuse le 1er essai ;
        // un 2e essai dans les 12 s l'accepte (« relever quand même »), noté « à vérifier ».
        if (manual == null && positionUncertain()) {
            val now = stamps.now().monotonicNs
            if (uncertainRefusalNs == 0L || now - uncertainRefusalNs > 12_000_000_000L) {
                uncertainRefusalNs = now
                DiagLog.i("POSITION", "Relevé refusé une fois : position à recaler (perte de suivi sans recalage)")
                if (orientationPending()) guideAim(app.lumisite.core.position.CalibrationTexts.ORIENTATION_UNKNOWN_CUE, "Position recalée mais orientation inconnue : prenez un 2e point à plus de 2 m (ou une cible), puis relevez. Pour relever quand même, touchez Relever une 2e fois.")
                else guideAim("Position à recaler · Recaler ou cible", "Le suivi a été perdu : la position est peut-être fausse. Recalez sur un point du plan (ou montrez une cible), puis relevez. Pour relever quand même, touchez Relever une 2e fois.")
                return false
            }
        }
        val secondSight = if (firstSight != null && manual == null) captureSurveySight() ?: return false else null
        val pose = secondSight?.pose ?: trackedPose()
        val seg = activeSegment()
        if (manual == null && needsReposition()) { fail("Position du téléphone perdue à la fermeture : pas de point visé AR. Touchez le point sur la carte, ou touchez 2 points déjà calibrés (Calibrer, 2 points)."); return false }
        val triangulated = if (firstSight != null && secondSight != null) {
            if (firstSight.calibrationId != seg?.eventId || firstSight.calibrationId != secondSight.calibrationId ||
                firstSight.trackingId != secondSight.trackingId) {
                guideAim("Suivi changé · Recommencez", "Le suivi ou le calibrage a changé. Annulez la première visée et reprenez les deux depuis le même repère.")
                return false
            }
            when (val result = Triangulation.intersect(firstSight.origin, firstSight.direction, secondSight.origin, secondSight.direction)) {
                is Triangulation.Result.Point -> result
                is Triangulation.Result.Refused -> {
                    when (result) {
                        Triangulation.Result.Refused.BASELINE, Triangulation.Result.Refused.ANGLE ->
                            guideAim("Visée 1/2 · Écartez-vous", "Visées trop proches : décalez-vous sur le côté et visez à nouveau le même point.")
                        Triangulation.Result.Refused.OUT_OF_RANGE, Triangulation.Result.Refused.RAY_GAP ->
                            guideAim("Visée 1/2 · Revisez", "Les visées ne se recoupent pas assez. Visez exactement le même point ou recommencez les deux visées.")
                    }
                    return false
                }
            }
        } else null
        val aim = if (atPhone && manual == null) null
            else if (triangulated != null) AimResult.Hit(triangulated.position, Triangulation.SOURCE)
            else if (pose != null && seg != null) ar.aim.value else null
        if (manual == null && aim == AimResult.Grazing) {
            guideAim("Visée rasante · Inclinez", "Visée rasante : inclinez le téléphone et visez de nouveau.")
            return false
        }
        if (manual == null && aim == AimResult.ToComplete) {
            guideAim("Visée incomplète · Revisez", "Visez un plan détecté, prenez deux visées ou touchez le point sur la carte.")
            return false
        }
        val hit = aim as? app.lumisite.core.compute.AimResult.Hit
        val est = if (pose != null && seg != null) hit?.let { app.lumisite.core.compute.Aim.toSite(it.point, seg.transform) }
            ?: seg.transform.apply(PoseGeometry.plane(pose)).let { Enu(it.x, it.y, PoseGeometry.height(pose)) } else null
        if (manual == null && est == null) { fail(NO_POSITION); return false }
        val source = if (manual != null) "MANUAL_MAP" else hit?.source ?: "AR_POSE"
        // La hauteur réutilisée pour la visée au sol provient d'un plan de sol détecté.
        if (manual == null && hit?.source == "AR_PLANE") ar.lastObjectY = hit.point.y
        if (manual == null && hit?.source == app.lumisite.core.compute.Aim.SRC_CEILING_ESTIMATED)
            DiagLog.i("POSITION", "Relevé : plafond estimé (aucun plan plafond détecté, hauteur sous plafond ${site.ceilingHeightM} m)")
        val equipment = fam.payload(details)
        // Terrain 01/12 : relevé pris après une perte de suivi non recalée → signalé dans la note (et dans le journal) pour revue au bureau.
        val uncertain = manual == null && positionUncertain()
        if (uncertain) DiagLog.i("POSITION", "Relevé « ${fam.label} » pris après une perte de suivi sans recalage : position à vérifier")
        val noteOut = if (uncertain) listOfNotNull("⚠ position à vérifier (perte de suivi non recalée)", note?.ifBlank { null }).joinToString(" · ") else note?.ifBlank { null }
        val e = SurveyEvent(
            id = Ids.new("srv"), t = stamps.now(), kind = fam.kind, note = noteOut, pose = pose ?: latestPose,
            tracking = st.tracking, estimatedSite = est, positionSource = source, manualSite = manual?.site, lastGps = st.lastGps,
            payloadSchema = fam.schema, payload = buildJsonObject {
                equipment.forEach { (key, value) -> put(key, value) }
                if (triangulated != null) put("ar_triangulation", buildJsonObject {
                    put("angle_deg", triangulated.angleDeg)
                    put("ray_gap_m", triangulated.rayGapM)
                })
                // 09/12 (retour chantier § 7.2) : conditions de la visée, pour le traitement au bureau.
                viseeOf(pose ?: latestPose, hit?.point?.let { listOf(it.x, it.y, it.z) })?.let { put("visee", it) }
            },
            dxf = fam.dxf,
            poseT = secondSight?.pose?.t,
            aimSession = if (manual == null) hit?.point?.let { listOf(it.x, it.y, it.z) } else null,
        )
        pushUndo(e.id)
        lastSurveyId = e.id
        val positionLabel = when {
            manual != null -> "position manuelle"
            triangulated != null -> "deux visées · écart %.0f cm".format(java.util.Locale.FRANCE, triangulated.rayGapM * 100)
            atPhone -> "sous l'objet : position du téléphone"
            Aim.isEstimate(source) || source == "AR_POSE" -> "position AR estimée"
            else -> "position AR"
        }
        record(e, "Relevé « ${fam.label} » enregistré ($positionLabel).")
        if (manual == null) _state.update { state -> state.copy(aimCue = when {
            uncertain -> AimCue("Relevé à vérifier · recalez sur une cible")
            atPhone -> AimCue("Relevé enregistré sous l'objet", complete = true)
            Aim.isEstimate(source) || source == "AR_POSE" -> AimCue("Relevé à vérifier")
            else -> AimCue("Relevé enregistré", complete = true)
        }) }
        if (manual == null && hit != null && pose != null) {
            ar.requestAnchor(e.id, pose.copy(p = listOf(hit.point.x, hit.point.y, hit.point.z), q = listOf(0.0, 0.0, 0.0, 1.0)), app.lumisite.android.capture.ArTracker.AnchorKind.LUMINAIRE)
            val item = lsItem(familyId)
            val code = item?.code ?: e.payload?.get("ls_code")?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
            if (code != null) ar.setLuminaireMeta(e.id, ArSymbols.symbolId(_lsCatalog.value, code), ArSymbols.shortLabel(_lsCatalog.value, code))
        }
        if (manual == null && pose != null) {
            val at = hit?.point?.let { listOf(it.x, it.y, it.z) } ?: pose.p
            val c = Vec2(at[0], -at[2])
            val g = app.lumisite.core.position.AnchorGroups.assign(objectGroups, c)
                ?: app.lumisite.core.position.AnchorGroups.Group(Ids.new("grp"), c).also {
                    objectGroups += it
                    ar.requestAnchor(it.id, pose.copy(p = at, q = listOf(0.0, 0.0, 0.0, 1.0)))
                }
            DiagLog.i("ANCRES", "Relevé ${e.id} rattaché à l'ancre de groupe ${g.id} (${objectGroups.size} groupe(s), 8 m max)")
        }
        return true
    }

    /**
     * Edits a record by appending a new survey event that supersedes it (journal stays append-only).
     * [moveTo] sets a manual position; [familyId]/[note] change the family/comment; [delete] removes it.
     */
    /** Returns the id of the superseding record (null when nothing was recorded). */
    fun editSurvey(id: String, moveTo: Enu? = null, familyId: String? = null, note: String? = null, delete: Boolean = false, attach: Attachment? = null, replacePath: String? = null): String? {
        val events = _state.value.events
        val old = SurveyPositions.current(events).firstOrNull { it.id == id } ?: return null.also { fail("Relevé introuvable.") }
        val fam = familyId?.let { resolveFamily(it) ?: return null.also { fail("Famille inconnue du catalogue : « $familyId »") } }
        val pos = moveTo ?: SurveyPositions.resolveAll(events).first { it.event.id == id }.site
        val moved = moveTo != null
        val e = old.copy(
            id = Ids.new("srv"), t = stamps.now(), poseT = old.poseT ?: old.t, supersedes = old.id, deleted = if (delete) true else null,
            note = app.lumisite.core.survey.SurveyEdits.note(old.note, note),
            positionSource = if (moved) "MANUAL_EDIT" else old.positionSource,
            manualSite = if (moved) pos else old.manualSite,
            kind = fam?.kind ?: old.kind,
            payloadSchema = fam?.schema ?: old.payloadSchema,
            payload = if (fam != null) fam.payload(old.payload?.get("details") as? JsonObject) else old.payload,
            dxf = if (fam != null) fam.dxf else old.dxf,
            attachments = if (attach != null) old.attachments.filterNot { it.file == replacePath } + attach else old.attachments,
        )
        record(e, when { attach != null -> "Pièce jointe ajoutée."; delete -> "Relevé supprimé."; moved -> "Relevé déplacé."; else -> "Relevé modifié." })
        pushUndo(e.id)
        return e.id
    }

    /** Mini-menu de la carte : copie du relevé [id] posée en [at] (nouvel objet, sans les pièces jointes). Rend son identifiant. */
    fun duplicateSurvey(id: String, at: Enu): String? {
        val old = SurveyPositions.current(_state.value.events).firstOrNull { it.id == id } ?: return null.also { fail("Relevé introuvable.") }
        val e = app.lumisite.core.survey.SurveyEdits.duplicate(old, Ids.new("srv"), stamps.now(), at)
        record(e, "Relevé dupliqué : glissez la copie à sa place.")
        pushUndo(e.id)
        return e.id
    }

    private val undoStacks = app.lumisite.core.session.UndoStacks()

    /** true tant qu'une action annulée peut être rétablie (« Refaire »); toute nouvelle action la vide. */
    val canRedo = kotlinx.coroutines.flow.MutableStateFlow(false)

    private fun pushUndo(id: String) { undoStacks.push(id); canRedo.value = false }

    fun currentShapes(): List<ShapeEvent> = Shapes.current(_state.value.events)

    fun addShape(kind: String, geometryType: String, points: List<Enu>, radiusM: Double? = null, label: String? = null,
                 comment: String? = null, annotationType: String? = null, style: ShapeStyle = ShapeStyle()): String {
        val bad = if (kind == "zone") app.lumisite.core.survey.Zones.problem(points) else null
        if (bad != null) {
            _state.update { it.copy(message = "Zone refusée : $bad. Le tracé est conservé : corrigez-le.") }
            return ""
        }
        val e = ShapeEvent(Ids.new("shp"), stamps.now(), kind, geometryType, points, radiusM, label, comment, annotationType, style,
            zoneKind = if (kind == "zone") "ARCHITECTURAL" else null, source = if (kind == "zone") "MANUAL_MAP" else null)
        record(e, "${if (kind == "annotation") annotationType ?: "Annotation" else "Forme"} enregistrée."); pushUndo(e.id)
        return e.id
    }

    /** Appends a new version of a shape (append-only). Returns the id of the new version. */
    fun editShape(id: String, delete: Boolean = false, change: (ShapeEvent) -> ShapeEvent = { it }): String? {
        val old = currentShapes().firstOrNull { it.id == id } ?: run { fail("Forme introuvable."); return null }
        val e = change(old).copy(id = Ids.new("shp"), t = stamps.now(), supersedes = old.id, deleted = if (delete) true else null)
        val bad = if (e.kind == "zone" && !delete) app.lumisite.core.survey.Zones.problem(e.points, e.holes.orEmpty()) else null
        if (bad != null) { fail("Modification refusée : $bad."); return null }
        record(e, if (delete) "Forme supprimée." else "Forme modifiée."); pushUndo(e.id)
        return e.id
    }

    fun duplicateShape(id: String): String? {
        val old = currentShapes().firstOrNull { it.id == id } ?: return null
        val e = Shapes.translate(old, 0.5, -0.5).copy(id = Ids.new("shp"), t = stamps.now(), supersedes = null, deleted = null)
        record(e, "Forme dupliquée."); pushUndo(e.id)
        return e.id
    }

    /** > 0 : « Annuler » attend la confirmation de retirer une série de ce nombre d'objets (boîte de dialogue de l'écran Session). */
    val seriesUndoAsk = kotlinx.coroutines.flow.MutableStateFlow(0)

    fun cancelSeriesUndo() { seriesUndoAsk.value = 0 }

    /**
     * Pose en série (lot A8) : n relevés indépendants créés par le chemin « point carte » de [survey], un seul geste « Annuler ».
     * [drafts] vient de [app.lumisite.core.survey.SerialPlacement.drafts] (détails sans `quantite`).
     */
    fun surveySeries(familyId: String, drafts: List<app.lumisite.core.survey.SerialPlacement.Draft>): Boolean {
        var done = 0
        for ((i, d) in drafts.withIndex()) {
            val site = Enu(d.e, d.n, 0.0)
            val ref = ReferencePoint("Série ${i + 1}/${drafts.size}", site, ltp.toLatLon(site), "MAP_TAP")
            if (!survey(familyId, null, ref, d.details)) break
            done++
        }
        if (done == 0) return false
        undoStacks.markGroup(done)
        DiagLog.i("RELEVE", "Pose en série : $done objet(s) sur ${drafts.size} posés d'un geste (annulation groupée)")
        _state.update { it.copy(message = if (done == drafts.size) "$done objets posés. Annuler les retire tous." else "Série interrompue : $done objets posés sur ${drafts.size}. Annuler les retire tous.") }
        return done == drafts.size
    }

    /** Numéros de point (`numero_point`) des relevés courants, dans l'ordre de création. */
    fun existingPointNumbers(): List<String?> = SurveyPositions.current(_state.value.events).map { s ->
        runCatching { ((s.payload?.get("details") as? kotlinx.serialization.json.JsonObject)?.get("numero_point") as? kotlinx.serialization.json.JsonPrimitive)?.content }.getOrNull()
    }

    /** Undoes the last creation or edit of this session by appending the previous state (nothing is erased). Une série se retire d'un geste, après confirmation. */
    fun undo(confirmed: Boolean = false) {
        val n = undoStacks.nextUndoSize()
        if (n == 0) return fail("Rien à annuler.")
        if (n > 1 && !confirmed) { seriesUndoAsk.value = n; return }
        seriesUndoAsk.value = 0
        val done = ArrayList<String>()
        for (id in undoStacks.takeUndo()) {
            val ev = _state.value.events
            val e = UndoPolicy.undo(ev, id, Ids.new(UndoPolicy.idPrefix(ev, id)), stamps.now()) ?: continue
            record(e, if (n > 1) "$n objets retirés." else "Annulé.")
            done += id
        }
        if (done.isEmpty()) return fail("Rien à annuler.")
        undoStacks.recordUndone(done); canRedo.value = true
    }

    /** Re-applies the last undone change, append-only like undo (« Refaire »). */
    fun redo() {
        if (undoStacks.nextRedoSize() == 0) return fail("Rien à refaire.")
        val made = ArrayList<String>()
        for (id in undoStacks.takeRedo()) {
            val ev = _state.value.events
            val e = UndoPolicy.redo(ev, id, Ids.new(UndoPolicy.idPrefix(ev, id)), stamps.now()) ?: continue
            record(e, "Rétabli.")
            made += e.id
        }
        if (made.isEmpty()) return fail("Rien à refaire.")
        undoStacks.recordRedone(made); canRedo.value = undoStacks.canRedo
    }

    fun attachmentFile(prefix: String, ext: String): File {
        val d = File(repo.sessionDir(sessionId), "attachments").apply { mkdirs() }
        return File(d, "${prefix}_${(d.list()?.count { it.startsWith(prefix + "_") } ?: 0) + 1}.$ext")
    }

    fun stampNow() = stamps.now()

    /** Returns the id of the superseding record. [replacePath] drops that attachment from the record (its file stays on disk). */
    fun attach(surveyId: String, file: File, mediaType: String, role: String?, startUtcMs: Long? = null, monotonicNs: Long? = null, replacePath: String? = null): String? {
        val rel = file.relativeTo(repo.sessionDir(sessionId)).invariantSeparatorsPath
        val photo = mediaType.startsWith("image/")
        val tilt = if (!photo) null else latestPose?.let { app.lumisite.core.position.Tilt.fromArQuaternion(it.q.toDoubleArray()) } ?: sensors.cameraTiltDeg
        val cap = if (photo) sensors.cameraHeadingDeg else null
        return editSurvey(surveyId, attach = Attachment(rel, mediaType, sha256(file), role, startUtcMs ?: if (photo) System.currentTimeMillis() else null,
            monotonicNs ?: if (photo) AndroidClock.monotonicNs() else null,
            capDeg = cap?.let { Math.round(it * 10) / 10.0 }, inclinaisonDeg = tilt?.let { Math.round(it * 10) / 10.0 },
            precisionBoussole = if (cap != null) sensors.headingAccuracy else null), replacePath = replacePath)
    }

    fun sessionRelPath(file: File): String = file.relativeTo(repo.sessionDir(sessionId)).invariantSeparatorsPath

    /** Current heading of the camera in the site frame (degrees from north, clockwise), when tracked and calibrated. */
    fun currentHeadingDeg(): Double? {
        val pose = trackedPose() ?: return null
        val seg = activeSegment() ?: return null
        val enuRad = PoseGeometry.forwardPlaneAngle(pose) + seg.transform.rotationRad
        return ((90.0 - Math.toDegrees(enuRad)) % 360.0 + 360.0) % 360.0
    }

    fun syncManual(code: String) {
        val now = stamps.now()
        record(SyncEvent(Ids.new("syn"), now, code, SyncMethod.MANUAL_TAP, SyncRole.PARTICIPANT, now.monotonicNs, notes = "Button press time; includes human reaction time"),
            "Top synchro '$code' enregistré.")
    }

    fun ownSyncId() = app.lumisite.core.sync.IdFrame.idOf(header.device.id)

    /**
     * Records one SyncEvent per identified chirp of the round. syncCode = "AC-<emitter hex>-<counter>" is the same on
     * every device that heard that chirp, so SyncEstimator pairs devices without any typed code (BeepBeep principle).
     * Returns N = number of distinct emitters recognised (own included); N counts only if the own chirp was heard.
     */
    fun syncRound(label: String, round: app.lumisite.android.capture.AudioSync.Round, counter: Int): Int {
        val own = "%04X".format(ownSyncId())
        val ok = round.heard.filter { it.frameOk && it.emitterHex != null }
        val ids = ok.map { it.emitterHex!! }.distinct()
        val localIdx = ok.indexOfFirst { it.emitterHex == own }.takeIf { it >= 0 }
        val peers = ok.indices.filter { it != localIdx }
        val now = stamps.now()
        ok.forEach { h ->
            (SyncEvent(Ids.new("syn"), now, "AC-${h.emitterHex}-${h.counter}", SyncMethod.AUDIO_CHIRP,
                if (h.emitterHex == own) SyncRole.EMITTER else SyncRole.RECEIVER, h.eventMonotonicNs, h.detection,
                notes = "experimental; propagation and input latency not compensated",
                protocol = app.lumisite.core.sync.IdFrame.PROTOCOL, heardIds = ids, localChirpIndex = localIdx,
                peerChirpIndices = peers, emitCounter = counter, label = label.ifBlank { null }).let { record(it, "Synchro acoustique : ${ids.size} identifiant(s)") })
        }
        journal.flushAll()
        return if (localIdx != null) ids.size else 0
    }

    /** Calibration label shown on the camera image: residual (m) and measured scale of the last calibration. */
    fun calibrationLabel(): String {
        val cal = _state.value.events.filterIsInstance<CalibrationEvent>().lastOrNull() ?: return "Non calibré"
        return "Calibré · résidu %.2f m%s".format(cal.residualM ?: 0.0, cal.measuredScale?.let { " · échelle %.3f".format(it) } ?: "")
    }

    private val adoptedRounds = mutableSetOf<String>()

    /** Marque un top déjà enregistré dans cette visite (lancé depuis Saisie > Synchro). */
    fun markRoundAdopted(id: String?) { if (id != null) synchronized(adoptedRounds) { adoptedRounds.add(id) } }

    /**
     * Terrain 01/12 : un top lancé depuis l'Accueil (avant d'ouvrir la saisie) n'était pas écrit dans la visite.
     * On reprend le dernier top du maître s'il date de moins de [maxAgeMin] min : même horloge monotone (elapsedRealtimeNanos),
     * donc les instants des chirps restent valables dans la base de temps de la visite. Retourne le nombre d'identifiants, ou null.
     */
    fun adoptMeshRound(maxAgeMin: Int = 20): Pair<Int, Long>? {
        val lr = app.lumisite.android.sync.NearbyMesh.lastRound ?: return null
        val ageNs = app.lumisite.android.data.AndroidClock.monotonicNs() - lr.atMonoNs
        if (ageNs < 0 || ageNs > maxAgeMin * 60_000_000_000L) return null
        synchronized(adoptedRounds) { if (!adoptedRounds.add(lr.id)) return null }
        if (syncEvents().any { it.emitCounter == lr.counter && it.label == "ACCUEIL" }) return null
        lr.wav?.takeIf { it.isFile }?.let { w -> runCatching { w.copyTo(java.io.File(sessionDir(), "sync_ACCUEIL_${w.name}"), overwrite = true) } }
        return syncRound("ACCUEIL", lr.round, lr.counter) to ageNs / 60_000_000_000L
    }

    fun syncEvents() = _state.value.events.filterIsInstance<SyncEvent>()
    fun deviceId() = header.device.id
    fun timeBaseId() = stamps.timeBase.id
    /** Cap (boussole), inclinaison, précision de boussole, distance visée, hauteur de la caméra et instant de la pose, ou null sans aucune mesure. */
    private fun viseeOf(pose: PoseSample?, aim: List<Double>?): JsonObject? {
        val tilt = pose?.let { app.lumisite.core.position.Tilt.fromArQuaternion(it.q.toDoubleArray()) } ?: sensors.cameraTiltDeg
        val heading = sensors.cameraHeadingDeg
        val dist = if (pose != null && aim != null && pose.p.size >= 3 && aim.size >= 3)
            Math.sqrt((0..2).sumOf { (pose.p[it] - aim[it]).let { d -> d * d } }) else null
        if (tilt == null && heading == null && dist == null) return null
        return buildJsonObject {
            heading?.let { put("cap_deg", Math.round(it * 10) / 10.0) }
            tilt?.let { put("inclinaison_deg", Math.round(it * 10) / 10.0) }
            sensors.headingAccuracy?.takeIf { heading != null }?.let { put("precision_boussole", it) }
            dist?.let { put("distance_visee_m", Math.round(it * 1000) / 1000.0) }
            pose?.let { put("hauteur_camera_m", Math.round(PoseGeometry.height(it) * 1000) / 1000.0); put("pose_t_ns", it.t.monotonicNs) }
        }
    }

    fun sessionDir() = repo.sessionDir(sessionId)
    fun flush() = journal.flushAll()
}
