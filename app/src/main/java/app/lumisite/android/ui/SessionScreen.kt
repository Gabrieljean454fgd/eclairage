@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package app.lumisite.android.ui

import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.layout.findRootCoordinates
import androidx.compose.ui.semantics.contentDescription

import app.lumisite.core.position.CalibrationQuality
import app.lumisite.core.export.ResumableExport
import app.lumisite.android.ExportWorker

import app.lumisite.android.ControlRow
import app.lumisite.android.DebugFlags
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.clickable
import app.lumisite.core.survey.Details
import app.lumisite.core.survey.Shapes
import androidx.compose.runtime.mutableStateMapOf
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.opengl.GLSurfaceView
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.animation.core.VectorConverter
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import app.lumisite.core.export.SessionExporter
import app.lumisite.core.ui.SessionLayout
import app.lumisite.android.data.DiagLog
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import app.lumisite.android.SessionController
import app.lumisite.core.compute.SurveyPositions
import app.lumisite.android.capture.ArTracker
import app.lumisite.android.capture.AudioSync
import app.lumisite.android.data.Repository
import app.lumisite.core.export.SessionImporter
import app.lumisite.core.model.SyncEvent
import app.lumisite.core.geo.Enu
import app.lumisite.core.geo.LatLon
import app.lumisite.core.model.ReferencePoint
import app.lumisite.core.model.RelocalizationEvent
import app.lumisite.core.model.SurveyEvent
import app.lumisite.core.model.SyncRole
import androidx.compose.material3.TextButton
import app.lumisite.core.model.TrackingState
import app.lumisite.core.osm.OsmSelection
import app.lumisite.core.sync.DeviceSyncLog
import app.lumisite.core.sync.SyncEstimator
import app.lumisite.core.sync.SyncRole2
import app.lumisite.android.sync.NearbyMesh
import com.google.ar.core.ArCoreApk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private enum class Mode { NONE, SYNC, CALIBRATE, SURVEY, DRAW, RELOCALIZE, EXPORT }

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionScreen(activity: Activity, repo: Repository, c: SessionController, onClosed: () -> Unit) {
    val st by c.state.collectAsState()
    val scope = rememberCoroutineScope()
    val sessionMesh by NearbyMesh.state.collectAsState()
    LaunchedEffect(c.sessionId, sessionMesh.running, sessionMesh.role) {
        if (sessionMesh.running && sessionMesh.role == SyncRole2.SAISIE_MAITRE) {
            NearbyMesh.bindToVisit(c.site.id, c.sessionId, c.site.name, c::shareMessages)
        }
    }
    var mode by remember { mutableStateOf(Mode.SYNC) }
    var picked by remember { mutableStateOf<LatLon?>(null) }
    // v321 (terrain 14/12) : le point carte choisi est consommé par un point accepté (calibrage, recalage, y compris forcé) ; sinon le
    // suivant reprenait le même point et était refusé (« Point carte déjà utilisé »). Les recalages automatiques sur cible ne comptent pas.
    val acceptedPoints = st.events.count { it is app.lumisite.core.model.ControlPointEvent && it.forcedCause?.startsWith("cible ") != true }
    var seenAccepted by remember { mutableStateOf(acceptedPoints) }
    LaunchedEffect(acceptedPoints) { if (acceptedPoints > seenAccepted) picked = null; seenAccepted = acceptedPoints }
    var mapCenter by remember { mutableStateOf<LatLon?>(c.site.origin) }
    // 04/12 : le cadrage de la carte est gardé par site ; une session rouverte revient où l'on travaillait (s'il est encore dans le site).
    val savedCam = remember(c.site.id) {
        val b = app.lumisite.core.map.ZoneDownload.siteZone(c.site)
        MapCameraStore.load(activity, c.site.id)?.takeIf { b == null || (it.lat in b.south..b.north && it.lon in b.west..b.east) }
    }
    var mapZoom by rememberSaveable(c.sessionId) { mutableStateOf(savedCam?.zoom ?: 19.0) }
    var mapLat by rememberSaveable(c.sessionId) { mutableStateOf(savedCam?.lat ?: c.site.origin.lat) }
    var mapLon by rememberSaveable(c.sessionId) { mutableStateOf(savedCam?.lon ?: c.site.origin.lon) }
    var mapCameraSaved by rememberSaveable(c.sessionId) { mutableStateOf(savedCam != null) }
    fun saveCam() { if (mapCameraSaved) MapCameraStore.save(activity, c.site.id, MapCameraStore.Cam(mapLat, mapLon, mapZoom)) }
    DisposableEffect(c.sessionId) { onDispose { saveCam() } }
    val workBounds = remember(c.site) { OsmSelection.workBounds(c.site) }
    val footprints = remember(c.site) { OsmSelection.footprints(c.site, c.ltp) }
    var measureArmed by remember { mutableStateOf(false) }
    var measureReset by remember { mutableStateOf(0) }
    var arReady by remember { mutableStateOf(false) }
    var arAvail by remember { mutableStateOf<ArCoreApk.Availability?>(null) }
    var perms by remember { mutableStateOf(false) }
    var glView by remember { mutableStateOf<GLSurfaceView?>(null) }
    var selectedSurvey by remember { mutableStateOf<String?>(null) }
    // Session > Annoter > objet > « Déplacer » : one finger drags the symbol (the map does not move), then Valider / Annuler.
    var movingId by remember { mutableStateOf<String?>(null) }
    var moveGrab by remember { mutableStateOf<Enu?>(null) }
    var moveTarget by remember { mutableStateOf<Enu?>(null) }
    // 08/12 : objet sélectionné glissé directement (sans « Déplacer » ni « Valider »).
    var dragId by remember { mutableStateOf<String?>(null) }
    // build 199 : « Carte plein écran » masque la caméra et replie le panneau ; « Replier le panneau » replie le panneau seul.
    var mapFull by rememberSaveable { mutableStateOf(false) }
    var panelCollapsed by rememberSaveable { mutableStateOf(false) }
    val draw = remember { DrawState() }
    var follow by remember { mutableStateOf(false) }
    // 04/12 : mini-menus de la carte — annotation en cours de déplacement au doigt (décalage provisoire), point d'un appui long,
    // annotation dont on édite le texte ("new" = annotation « Texte » à créer au point de l'appui long), échelle de la carte.
    var movingShape by remember { mutableStateOf<String?>(null) }
    var shapeGrab by remember { mutableStateOf<Enu?>(null) }
    var shapeDelta by remember { mutableStateOf<Enu?>(null) }
    var quickAt by remember { mutableStateOf<LatLon?>(null) }
    var textFor by remember { mutableStateOf<String?>(null) }
    var mapMpd by remember { mutableStateOf(0.05) }
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    // v176f F3: « Recaler sur 2 repères » armé, et nombre de repères déjà visés (2 premiers = calcul, suivants = contrôle).
    var recal2 by remember { mutableStateOf(false) }
    var recal2Done by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(1_000); now = System.currentTimeMillis() } }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { perms = true }
    fun granted(p: String) = ContextCompat.checkSelfPermission(activity, p) == PackageManager.PERMISSION_GRANTED

    LaunchedEffect(Unit) {
        val needed = buildList {
            if (!granted(Manifest.permission.CAMERA)) add(Manifest.permission.CAMERA)
            if (!granted(Manifest.permission.RECORD_AUDIO)) add(Manifest.permission.RECORD_AUDIO)
            if (!app.lumisite.android.data.SitePosition.granted(activity)) addAll(app.lumisite.android.data.SitePosition.permissions)
        }
        if (needed.isEmpty()) perms = true else permLauncher.launch(needed.toTypedArray())
    }
    LaunchedEffect(perms) {
        if (!perms) return@LaunchedEffect
        c.startCapture(granted(Manifest.permission.ACCESS_FINE_LOCATION) || granted(Manifest.permission.ACCESS_COARSE_LOCATION))
        var a = ArTracker.availability(activity)
        repeat(10) { if (a.isTransient) { delay(300); a = ArTracker.availability(activity) } }
        arAvail = a
        if (a == ArCoreApk.Availability.SUPPORTED_INSTALLED && granted(Manifest.permission.CAMERA)) {
            arReady = c.ar.create()
            if (arReady) { c.ar.resume(); c.setArStatus("ARCore actif") } else c.setArStatus("ARCore n'a pas démarré (${c.ar.lastError}) : positions manuelles (carte) uniquement.")
        } else c.setArStatus(when {
            !granted(Manifest.permission.CAMERA) -> "Caméra refusée : suivi AR impossible, mode manuel (carte)."
            a == ArCoreApk.Availability.UNSUPPORTED_DEVICE_NOT_CAPABLE -> "ARCore non supporté sur cet appareil : mode manuel (carte)."
            else -> "ARCore : $a"
        })
        if (!arReady) c.markArUnavailable("AR_NOT_RUNNING")
        if (app.lumisite.android.DebugFlags.simulatedPoses) c.startSimulatedPoses()
    }
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e ->
            when (e) {
                Lifecycle.Event.ON_RESUME -> {
                    if (c.closed) return@LifecycleEventObserver
                    if (arReady) c.ar.resume() else if (arAvail != null) c.markArUnavailable("AR_NOT_RUNNING")
                    glView?.onResume(); if (perms) c.startCapture(app.lumisite.android.data.SitePosition.granted(activity))
                }
                Lifecycle.Event.ON_PAUSE -> { saveCam(); glView?.onPause(); c.pauseCapture() }
                else -> {}
            }
        }
        owner.lifecycle.addObserver(obs); onDispose { owner.lifecycle.removeObserver(obs) }
    }

    var closing by remember { mutableStateOf(false) }
    // Same sequence for "Terminer", the top back button and the system back gesture:
    // stop GL drawing, pause the GLSurfaceView (blocks until the GL thread is idle), close ARCore, write session_stopped, then navigate.
    var confirmExport by remember { mutableStateOf<Int?>(null) }
    var confirmEnd by remember { mutableStateOf(false) }
    fun finish(confirmed: Boolean = false) {
        if (closing) return
        // D14: during an export, Terminer asks for a confirmation (double appui) and never stops the export (WorkManager).
        val running = ExportWorker.live[c.sessionId]
        if (running != null && !confirmed) { confirmExport = running; return }
        // 04/12 (essai du 03/12, Xiaomi) : la session se fermait d'un appui involontaire — geste « Retour » sur le bord de l'écran
        // ou bouton Terminer — au moment où l'on posait le téléphone : caméra AR arrêtée, calage perdu, alors que l'AR
        // fonctionnait jusqu'à la dernière seconde. Terminer se confirme désormais toujours.
        if (!confirmed) {
            confirmEnd = true
            app.lumisite.android.data.DiagLog.i("SESSION", "Terminer demandé : confirmation affichée")
            return
        }
        closing = true
        NearbyMesh.finishVisit(c.sessionId)
        val t0 = android.os.SystemClock.elapsedRealtime()
        running?.let { pct -> android.widget.Toast.makeText(activity, "Export en cours ($pct %), il continue en arrière-plan", android.widget.Toast.LENGTH_LONG).show() }
        c.ar.rendering = false
        runCatching { glView?.onPause() }
        // v176b: journal fsync, ARCore close and copy to Documents continue on a background thread; « Reprendre » waits for it.
        runCatching { c.closeInBackground("user") }
        onClosed()
        app.lumisite.android.data.DiagLog.i("SESSION", "Terminer : main rendue en ${android.os.SystemClock.elapsedRealtime() - t0} ms")
    }
    BackHandler {
        when {
            textFor != null -> textFor = null
            quickAt != null -> quickAt = null
            movingId != null -> { movingId = null; moveGrab = null; moveTarget = null }
            movingShape != null -> { movingShape = null; shapeGrab = null; shapeDelta = null }
            measureArmed -> { measureArmed = false; measureReset++ }
            mode != Mode.NONE -> mode = Mode.NONE
            else -> finish()
        }
    }
    if (confirmEnd) {
        val stay = { confirmEnd = false; app.lumisite.android.data.DiagLog.i("SESSION", "Terminer annulé : session conservée") }
        androidx.compose.material3.AlertDialog(onDismissRequest = stay,
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = { Text("Terminer la session ?") },
            text = { Text("La caméra AR s'arrête. À la reprise, il faudra remontrer une cible pour recaler la position.") },
            confirmButton = { Button({ confirmEnd = false; finish(confirmed = true) }, Modifier.testTag("session_terminer_confirmer")) { Text("Terminer") } },
            dismissButton = { OutlinedButton(stay, Modifier.testTag("session_terminer_rester")) { Text("Rester") } })
    }
    // Pose en série : « Annuler » retire la série entière, après confirmation (maquette validée le 31/12).
    val seriesAsk = c.seriesUndoAsk.collectAsState().value
    if (seriesAsk > 0) {
        androidx.compose.material3.AlertDialog(onDismissRequest = { c.cancelSeriesUndo() },
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = { Text(app.lumisite.core.survey.SerialTexts.undoTitle(seriesAsk)) },
            text = { Text("Ils seront supprimés du relevé. Vous pourrez les rétablir avec « Refaire ».") },
            confirmButton = { Button({ c.undo(confirmed = true) }, Modifier.testTag("session_serie_retirer")) { Text("Retirer les $seriesAsk") } },
            dismissButton = { OutlinedButton({ c.cancelSeriesUndo() }, Modifier.testTag("session_serie_garder")) { Text("Garder") } })
    }
    // 04/12 : stockage plein = écritures bloquées = AR qui saccade (Pixel 7 à 0 octet libre le 03/12).
    androidx.compose.runtime.LaunchedEffect(Unit) {
        val freeMb = activity.filesDir.usableSpace shr 20
        if (freeMb < 2048) {
            app.lumisite.android.data.DiagLog.i("SESSION", "Stockage presque plein : $freeMb Mo libres")
            c.notify("Stockage presque plein ($freeMb Mo libres) : l'AR va saccader. Libérez de la place depuis l'Accueil.")
        }
    }
    confirmExport?.let { pct ->
        androidx.compose.material3.AlertDialog(onDismissRequest = { confirmExport = null },
            // Dialogs are separate windows: re-enable testTag → resource-id for Maestro.
            modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = { Text("Export en cours ($pct %)") },
            text = { Text("L'export continue en arrière-plan après la fin de la session. Android peut le différer : il reprendra où il s'est arrêté, sans refaire ce qui est vérifié. Terminer la session ?") },
            confirmButton = { Button({ confirmExport = null; finish(confirmed = true) }, Modifier.testTag("session_terminer_confirmer")) { Text("Terminer quand même") } },
            dismissButton = { OutlinedButton({ confirmExport = null }, Modifier.testTag("session_terminer_rester")) { Text("Rester") } })
    }

    fun refPoint(label: String): ReferencePoint? {
        val p = picked ?: run { c.notify("Touchez d'abord la carte pour choisir le point."); return null }
        return ReferencePoint(label, c.ltp.toEnu(p).let { Enu(it.e, it.n, 0.0) }, p, "MAP_TAP", uncertaintyM = null)
    }

    val events = st.events
    val relocLines = events.filterIsInstance<RelocalizationEvent>().map {
        MapLine(c.ltp.toLatLon(it.estimatedBefore), c.ltp.toLatLon(it.correctedAfter), android.graphics.Color.RED, "Recalage %.2f m".format(it.deltaM))
    }
    val surveys = SurveyPositions.resolveAll(events)
    val cat = c.lsCatalog.collectAsState().value
    val surveyPts = surveys.mapNotNull { r ->
        (if (r.event.id == movingId || r.event.id == dragId) moveTarget ?: r.site else r.site)?.let {
            val item = cat.byCodeOrLegacy(r.event.kind)
            MapPoint(c.ltp.toLatLon(it.copy(u = 0.0)), "${item?.let { i -> app.lumisite.core.catalog.LsText.shortLabel(i.label, i.famille) } ?: r.event.kind} ${r.event.note ?: ""}",
                if (r.event.id == selectedSurvey) android.graphics.Color.rgb(255, 140, 0)
                else item?.let { it2 -> app.lumisite.core.catalog.LsSymbols.familyColor(it2.famille).toInt() } ?: android.graphics.Color.MAGENTA,
                r.event.id, symbol = item?.let { i -> app.lumisite.core.catalog.LsSymbols.symbolOf(i) })
        }
    }
    val shapes = Shapes.current(events)
    // L'annotation en cours de déplacement est dessinée à sa place provisoire ; rien n'est enregistré avant « Valider ».
    val shapesShown = shapeDelta?.let { d -> shapes.map { if (it.id == movingShape || it.id == dragId) Shapes.translate(it, d.e, d.n) else it } } ?: shapes
    LaunchedEffect(draw.selected) { if (movingShape != null && movingShape != draw.selected) { movingShape = null; shapeGrab = null; shapeDelta = null } }
    val currentLl = st.currentSite?.let { c.ltp.toLatLon(it.copy(u = 0.0)) }
    val heading = c.currentHeadingDeg()
    val sector = if (st.currentSite != null && heading != null) {
        val o = st.currentSite!!
        fun at(deg: Double, r: Double) = Math.toRadians(deg).let { c.ltp.toLatLon(Enu(o.e + r * kotlin.math.sin(it), o.n + r * kotlin.math.cos(it), 0.0)) }
        listOf(c.ltp.toLatLon(o.copy(u = 0.0)), at(heading - 25, 3.0), at(heading, 3.5), at(heading + 25, 3.0))
    } else emptyList()

    val posStatus = app.lumisite.core.compute.PositionStatus.of(now, c.isCalibrated(), st.tracking, st.lastArValidMs, st.lastGps?.t?.utcEpochMs, picked != null)
    // A site can span indoors and outdoors. An unexpected exit qualifies the estimate without moving the measured point.
    val outsideAfterInside = st.lastArSite?.let { current ->
        val tail = st.trajectory.lastOrNull().orEmpty()
        !posStatus.lost && footprints.isNotEmpty() && footprints.none { it.contains(current) } &&
            tail.asReversed().take(120).filterIndexed { i, _ -> i % 10 == 0 }.any { p -> footprints.any { it.contains(p.site) } }
    } == true
    // D8: the displayed AR position glides to its new value in ~0.5 s (display only; recorded data are never smoothed).
    val glide = remember { androidx.compose.animation.core.Animatable(androidx.compose.ui.geometry.Offset.Zero, androidx.compose.ui.geometry.Offset.VectorConverter) }
    var glideInit by remember { mutableStateOf(false) }
    LaunchedEffect(st.lastArSite) {
        st.lastArSite?.let {
            val o = androidx.compose.ui.geometry.Offset(it.e.toFloat(), it.n.toFloat())
            if (!glideInit || (glide.value - o).getDistance() > 200f) { glide.snapTo(o); glideInit = true }
            else glide.animateTo(o, androidx.compose.animation.core.tween(500))
        }
    }
    val arrows = buildList {
        when (posStatus.source) {
            app.lumisite.core.compute.PositionStatus.Source.AR -> st.lastArSite?.let {
                add(MapArrow(c.ltp.toLatLon(app.lumisite.core.geo.Enu(glide.value.x.toDouble(), glide.value.y.toDouble(), 0.0)), st.lastHeadingDeg,
                    if (posStatus.lost || outsideAfterInside) android.graphics.Color.GRAY else android.graphics.Color.rgb(0, 120, 255),
                    when { posStatus.lost -> "Dernière position AR valide (suivi perdu)"; outsideAfterInside -> "Sortie d’emprise : vérifiez le recalage"; else -> "Position et orientation (AR)" }))
            }
            // D1: the GNSS position is only indicative; grey when D7 says it is unusable.
            app.lumisite.core.compute.PositionStatus.Source.GPS -> st.lastGps?.let { add(MapArrow(LatLon(it.lat, it.lon), null, if (st.gnssQuality == app.lumisite.core.position.GnssQuality.INUTILISABLE) android.graphics.Color.GRAY else android.graphics.Color.rgb(0, 150, 136), "Position GPS (${st.gnssQuality.label})")) }
            else -> {}
        }
        st.calibMark?.let { add(MapArrow(c.ltp.toLatLon(it.site.copy(u = 0.0)), it.headingDeg, android.graphics.Color.rgb(255, 140, 0), "${it.label} : position du téléphone et direction de la caméra")) }
    }
    val relocTarget = if (mode == Mode.RELOCALIZE) picked?.let { c.ltp.toEnu(it).copy(u = 0.0) } else null
    val relocPreview = if (relocTarget != null && st.currentSite != null)
        listOf(MapLine(c.ltp.toLatLon(st.currentSite!!.copy(u = 0.0)), picked!!, android.graphics.Color.rgb(255, 140, 0), "Décalage à corriger")) else emptyList()
    val controlPts = (c.controlRows("CALIBRATION").map { it to "Calibrage" } + c.controlRows("RELOCALIZATION").map { it to "Recalage" }).map { (r, k) ->
        MapPoint(c.ltp.toLatLon(r.e.observation.reference.site.copy(u = 0.0)), "$k ${r.n} (${r.status})", if (k == "Calibrage") android.graphics.Color.rgb(255, 140, 0) else android.graphics.Color.rgb(128, 0, 200), "cp:" + r.e.id)
    }
    // v176f F3 (reprise) : les repères des sessions précédentes restent visibles, « à confirmer » (pointillés bleus).
    val prevReperes = c.previousControlRows()
    val prevReperePts = prevReperes.map { r ->
        MapPoint(c.ltp.toLatLon(r.e.observation.reference.site.copy(u = 0.0)), "Repère ${r.n} — à confirmer (session précédente)", android.graphics.Color.rgb(30, 90, 200), "prev:" + r.e.id, dashed = true)
    }
    // Ordre de visée indiqué : la paire la plus écartée d'abord, puis les autres en contrôle (TwoMarkerRecal, core).
    val recal2Order = remember(prevReperes.map { it.e.id }) {
        app.lumisite.core.position.TwoMarkerRecal.suggestedOrder(prevReperes.map { app.lumisite.core.geo.Vec2(it.e.observation.reference.site.e, it.e.observation.reference.site.n) })
    }
    val selSurvey = surveys.firstOrNull { it.event.id == selectedSurvey }
    // Annoter avec un outil de tracé actif : pas de menu sur la forme qu'on vient de tracer (il gênerait le tracé suivant).
    val selShape = shapesShown.firstOrNull { it.id == draw.selected }?.takeIf { mode != Mode.DRAW || draw.tool == Tool.SELECT }
    val qa = quickAt
    val mapMenu: MapAnchored? = when {
        qa != null -> MapAnchored(qa) {
            val p = c.ltp.toEnu(qa).copy(u = 0.0)
            val fam = draw.family
            QuickAddMenu(
                symbolLabel = fam?.let { f -> c.lsItem(f)?.let { i -> app.lumisite.core.catalog.LsText.shortLabel(i.label, i.famille) } ?: f },
                onSymbol = {
                    if (fam != null && c.survey(fam, null, ReferencePoint("Relevé", p, qa, "MAP_TAP", uncertaintyM = null))) {
                        LsQuickStore.push(activity, c.lsItem(fam)?.code ?: fam)
                        selectedSurvey = c.lastSurveyId; draw.select(null)
                    }
                    quickAt = null
                },
                onAnnotation = { type ->
                    if (type == "Texte") textFor = "new"
                    else {
                        val id = c.addShape("annotation", "point", listOf(p), annotationType = type, style = draw.style())
                        if (id.isNotEmpty()) { draw.select(id); selectedSurvey = null; textFor = id }
                        quickAt = null
                    }
                },
                onClose = { quickAt = null })
        }
        selSurvey?.site != null -> {
            val id = selSurvey.event.id
            val site = selSurvey.site!!
            val moving = movingId == id
            MapAnchored(c.ltp.toLatLon((if (moving) moveTarget ?: site else site).copy(u = 0.0))) {
                ObjectMapMenu(id, moving,
                    onMove = { movingId = id; moveGrab = null; moveTarget = null },
                    onDuplicate = {
                        // La copie est posée à ~40 dp en bas à droite de l'original, déjà en déplacement : on la glisse à sa place.
                        c.duplicateSurvey(id, Enu(site.e + 40 * mapMpd, site.n - 40 * mapMpd, site.u))?.let { n -> selectedSurvey = n; movingId = n; moveGrab = null; moveTarget = null }
                    },
                    onText = null,
                    onDelete = { c.editSurvey(id, delete = true); selectedSurvey = null; movingId = null },
                    onClose = { selectedSurvey = null; movingId = null },
                    onValidate = { moveTarget?.let { c.editSurvey(id, moveTo = it) }?.let { n -> selectedSurvey = n }; movingId = null; moveGrab = null; moveTarget = null },
                    onCancel = { movingId = null; moveGrab = null; moveTarget = null })
            }
        }
        selShape != null -> {
            val id = selShape.id
            MapAnchored(c.ltp.toLatLon(Shapes.centroid(selShape))) {
                ObjectMapMenu(id, movingShape == id,
                    onMove = { movingShape = id; shapeGrab = null; shapeDelta = null },
                    onDuplicate = { c.duplicateShape(id)?.let { n -> draw.selected = n; movingShape = n; shapeGrab = null; shapeDelta = null } },
                    onText = { textFor = id },
                    onDelete = { c.editShape(id, delete = true); draw.select(null) },
                    onClose = { draw.select(null) },
                    onValidate = {
                        shapeDelta?.let { d -> c.editShape(id) { Shapes.translate(it, d.e, d.n) } }?.let { n -> draw.selected = n }
                        movingShape = null; shapeGrab = null; shapeDelta = null
                    },
                    onCancel = { movingShape = null; shapeGrab = null; shapeDelta = null })
            }
        }
        else -> null
    }
    draw.askText?.let { textFor = it; draw.askText = null }
    textFor?.let { tf ->
        val s = shapes.firstOrNull { it.id == tf }
        if (tf != "new" && s == null) textFor = null
        else ShapeTextDialog(if (s == null) "Texte à poser sur la carte" else "Texte de l'annotation", s?.label ?: "", s?.comment ?: "",
            onSave = { label, comment ->
                if (s != null) c.editShape(s.id) { it.copy(label = label.ifBlank { null }, comment = comment.ifBlank { null }) }?.let { n -> draw.selected = n }
                else quickAt?.let { ll ->
                    val id = c.addShape("annotation", "point", listOf(c.ltp.toEnu(ll).copy(u = 0.0)), label = label.ifBlank { null }, comment = comment.ifBlank { null }, annotationType = "Texte", style = draw.style())
                    if (id.isNotEmpty()) { draw.select(id); selectedSurvey = null }
                }
                textFor = null; quickAt = null
            },
            onDismiss = { textFor = null })
    }
    val map: @Composable (Modifier) -> Unit = { m ->
        Box(m.testTag("session_carte")) {
            OsmMap(
                Modifier.fillMaxSize(), LatLon(mapLat, mapLon), mapZoom,
                MapContent(
                    origin = c.site.origin, features = c.site.osm?.features.orEmpty(), selectedFeatureRef = c.site.selectedBuildingOsmRef,
                    trajectory = st.trajectory, uncorrected = emptyList(),
                    lines = relocLines + relocPreview + shapeLines(c, shapesShown, draw.selected), points = surveyPts + shapePoints(c, shapesShown, draw) + controlPts + prevReperePts, picked = picked,
                    follow = if (follow) currentLl else null,
                    selectedFeatureRefs = c.site.selectedBuildingOsmRefs.toSet(),
                    preview = draw.preview().map { c.ltp.toLatLon(it) }, arrows = arrows,
                ),
                fitBox = workBounds.takeUnless { mapCameraSaved },
                // In Annoter the tap also feeds the active draw tool; picked stays up to date for
                // « Déplacer au point touché » in the object panel. AutoPhoto (menu bloc) applies after a pose.
                onTap = {
                    picked = it; quickAt = null
                    if (mode == Mode.DRAW && draw.consumesTap()) {
                        draw.onTap(c, c.ltp.toEnu(it).copy(u = 0.0), AutoPhoto.enabled(activity)) { code -> LsQuickStore.push(activity, code) }
                    }
                    // Hors onglet (carte seule, plein écran compris) : toucher une annotation tracée la sélectionne, son mini-menu s'ouvre.
                    else if (mode == Mode.NONE) Shapes.nearest(shapes, c.ltp.toEnu(it).copy(u = 0.0), draw.tolM)?.let { s -> draw.select(s.id); selectedSurvey = null }
                },
                onLongPress = if (mode == Mode.CALIBRATE || mode == Mode.RELOCALIZE || recal2) null else { ll -> quickAt = ll; selectedSurvey = null; draw.select(null) },
                anchored = mapMenu,
                onGrab = if (movingId != null || movingShape != null || quickAt != null || mode == Mode.CALIBRATE || mode == Mode.RELOCALIZE || recal2 ||
                    (selSurvey?.site == null && selShape == null)) null else { phase, ll ->
                    val p = c.ltp.toEnu(ll).copy(u = 0.0)
                    val site = selSurvey?.site
                    when (phase) {
                        FingerPhase.DOWN -> {
                            val hit = if (site != null) kotlin.math.hypot(p.e - site.e, p.n - site.n) <= draw.tolM
                                else selShape != null && Shapes.nearest(listOf(selShape), p, draw.tolM) != null
                            if (hit) { moveGrab = p; moveTarget = null; shapeDelta = null }
                            hit
                        }
                        FingerPhase.MOVE -> {
                            moveGrab?.let { g ->
                                if (site != null) { dragId = selectedSurvey; moveTarget = app.lumisite.core.survey.DragMove.target(site, g, p) }
                                else { dragId = draw.selected; shapeDelta = Enu(p.e - g.e, p.n - g.n, 0.0) }
                            }
                            true
                        }
                        FingerPhase.UP -> {
                            val id = dragId
                            if (id != null && site != null) moveTarget?.let { c.editSurvey(id, moveTo = it) }?.let { n -> selectedSurvey = n }
                            else if (id != null) shapeDelta?.let { d -> c.editShape(id) { Shapes.translate(it, d.e, d.n) } }?.let { n -> draw.selected = n }
                            dragId = null; moveGrab = null; moveTarget = null; shapeDelta = null
                            true
                        }
                        FingerPhase.CANCEL -> { dragId = null; moveGrab = null; moveTarget = null; shapeDelta = null; true }
                    }
                },
                onPointTap = { id ->
                    // « Recaler sur 2 repères » armé : toucher un repère « à confirmer » enregistre la visée (réticule sur la marque réelle).
                    if (recal2 && id.startsWith("prev:")) prevReperes.firstOrNull { "prev:" + it.e.id == id }?.let { r ->
                        if (if (recal2Done < 2) c.recal2Aim(r) else c.recal2Control(r) != null) recal2Done++
                    }
                    // 08/12 : en calage, toucher un ancien repère reprend sa position exacte (pas celle du doigt).
                    else if (id.startsWith("cp:") || id.startsWith("prev:")) {
                        if (mode == Mode.CALIBRATE || mode == Mode.RELOCALIZE)
                            (c.controlRows("CALIBRATION") + c.controlRows("RELOCALIZATION") + prevReperes).firstOrNull { id.substringAfter(':') == it.e.id }
                                ?.let { picked = c.ltp.toLatLon(it.e.observation.reference.site.copy(u = 0.0)) }
                    }
                    else if (id.startsWith("shape:")) { draw.select(id.removePrefix("shape:")); selectedSurvey = null; quickAt = null }
                    else { selectedSurvey = if (selectedSurvey == id) null else id; draw.select(null); quickAt = null }
                },
                siteBbox = app.lumisite.core.map.ZoneDownload.siteZone(c.site), reticle = mode == Mode.CALIBRATE || mode == Mode.RELOCALIZE,
                onViewport = { ctr, _ -> mapCenter = ctr },
                onCamera = { ctr, z -> mapCenter = ctr; mapLat = ctr.lat; mapLon = ctr.lon; mapZoom = z; mapCameraSaved = true },
                onCameraGesture = { follow = false },
                onScale = { mpd -> mapMpd = mpd; draw.tolM = mpd * app.lumisite.core.survey.Sketch.TOUCH_DP },
                onFinger = if (movingId != null) { phase, ll ->
                    val p = c.ltp.toEnu(ll)
                    val start = surveys.firstOrNull { it.event.id == movingId }?.site
                    when (phase) {
                        // A second drag continues from the current target.
                        FingerPhase.DOWN -> { val t = moveTarget; moveGrab = if (t != null && start != null) Enu(p.e - (t.e - start.e), p.n - (t.n - start.n), 0.0) else p }
                        FingerPhase.MOVE, FingerPhase.UP -> if (start != null) moveGrab?.let { g -> moveTarget = app.lumisite.core.survey.DragMove.target(start, g, p) }
                        FingerPhase.CANCEL -> Unit
                    }
                } else if (movingShape != null) { phase, ll ->
                    val p = c.ltp.toEnu(ll)
                    when (phase) {
                        // Un second glissé repart du décalage déjà donné.
                        FingerPhase.DOWN -> shapeGrab = (shapeDelta ?: Enu(0.0, 0.0, 0.0)).let { d -> Enu(p.e - d.e, p.n - d.n, 0.0) }
                        FingerPhase.MOVE, FingerPhase.UP -> shapeGrab?.let { g -> shapeDelta = Enu(p.e - g.e, p.n - g.n, 0.0) }
                        FingerPhase.CANCEL -> Unit
                    }
                } else if (mode == Mode.DRAW && draw.capturesFinger()) { phase, ll ->
                    val p = c.ltp.toEnu(ll).copy(u = 0.0)
                    if (draw.drawsFreehand()) draw.trace(c, phase, p) else when (phase) {
                        FingerPhase.DOWN, FingerPhase.MOVE -> draw.hover = p
                        FingerPhase.UP -> {
                            draw.hover = null
                            draw.onTap(c, p, AutoPhoto.enabled(activity)) { code -> LsQuickStore.push(activity, code) }
                        }
                        FingerPhase.CANCEL -> draw.hover = null
                    }
                } else null,
            )
            // Right column, bottom up, no overlap: the scale (« largeur visible ») stays bottom-left, the legend top-left under half
            // the width so it never covers Session > carte > « Fond ». Touch targets ≥ 48 dp.
            Column(Modifier.align(Alignment.BottomEnd).padding(end = 8.dp, bottom = 24.dp), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                // 08/12 : le point se valide depuis la carte, sans faire défiler le panneau.
                if ((mode == Mode.CALIBRATE && !recal2) || mode == Mode.RELOCALIZE) {
                    val reloc = mode == Mode.RELOCALIZE
                    val next = c.controlRows(if (reloc) "RELOCALIZATION" else "CALIBRATION").size + 1
                    Button(onClick = {
                        (c.lockedTargetReference() ?: refPoint(if (reloc) "Recalage $next" else "Calibrage $next"))
                            ?.let { c.addControlPoint(if (reloc) "RELOCALIZATION" else "CALIBRATION", it) }
                    }, modifier = Modifier.heightIn(min = 48.dp).testTag("session_carte_valider_point")) { Text(if (reloc) "✓ Je vise ce point" else "✓ Point $next") }
                }
                // 07/12 : une seule rangée ; empilés, ces boutons se recouvraient quand la carte était petite.
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    if (mode == Mode.CALIBRATE || mode == Mode.RELOCALIZE) OutlinedButton(onClick = { picked = mapCenter }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp), modifier = Modifier.heightIn(min = 44.dp).background(Color(0xCCFFFFFF)).testTag("session_point_a_la_croix")) {
                        Text("✛ Point ici")
                    }
                    OutlinedButton(onClick = { follow = !follow }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 44.dp).background(Color(0xCCFFFFFF)).testTag("session_trajectoire_estimee_vert_non_gar")) {
                        Text(if (follow) "⌖ Suivi ✓" else "⌖ Suivre")
                    }
                    OutlinedButton(onClick = { mapFull = !mapFull }, contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp),
                        modifier = Modifier.heightIn(min = 44.dp).background(Color(0xCCFFFFFF)).testTag("session_carte_plein_ecran")) {
                        Text(if (mapFull) "⛶ Réduire" else "⛶ Plein")
                    }
                }
            }
            Column(Modifier.align(Alignment.TopStart).fillMaxWidth(0.5f)) {
                Text(posStatus.text() + " · GNSS " + st.gnssQuality.label, Modifier.background(if (posStatus.lost) Color(0xE6B00020) else Color(0xE6FFFFFF)).padding(6.dp).testTag("session_carte_source"),
                    color = if (posStatus.lost) Color.White else Color.Black, style = MaterialTheme.typography.labelMedium)
                if (outsideAfterInside) Text("Sortie d’emprise · vérifiez le recalage", Modifier.background(Color(0xE6FFF3C4)).padding(6.dp).testTag("session_carte_hors_emprise"),
                    color = Color.Black, style = MaterialTheme.typography.labelMedium)
                Text("Vert : estimé · rouge : corrigé",
                    Modifier.background(Color(0xCCFFFFFF)).padding(4.dp), color = Color.Black, style = MaterialTheme.typography.labelSmall)
                if (prevReperePts.isNotEmpty()) Text("${prevReperePts.size} repère(s) de la session précédente : à confirmer (pointillés bleus)",
                    Modifier.background(Color(0xE6FFF3C4)).padding(4.dp).testTag("session_reperes_a_confirmer"), color = Color.Black, style = MaterialTheme.typography.labelSmall)
                if (mode == Mode.DRAW) draw.polygonHint()?.let {
                    Text(it, Modifier.background(Color(0xE6FFF3C4)).padding(6.dp).testTag("session_annoter_polygone_aide"),
                        color = Color.Black, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
    // Compact status line at the very top (prompt v4 2.1): « AR ● » and « TRK » pills (tap: details), recording indicators, theme.
    val statusRow: @Composable () -> Unit = {
        var showTrk by remember { mutableStateOf(false) }
        var showAr by remember { mutableStateOf(false) }
        val playback by c.ar.playback.collectAsState()
        val recording by c.ar.recording.collectAsState()
        val (trkBg, trkLabel) = trackingLabel(st.tracking)
        Column(Modifier.fillMaxWidth().testTag("session_etat")) {
            androidx.compose.foundation.layout.FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.Center) {
                Pill(if (arReady) "AR ●" else "AR ○", if (arReady) Color(0xFF1B8A4B) else Color(0xFF555555), "session_etat_ar") { showAr = !showAr }
                Pill("TRK", trkBg, "session_etat_trk") { showTrk = !showTrk }
                if (playback) Pill("PLAYBACK", Color(0xFFB00020), "session_ar_playback")
                if (recording) Pill("● REC ARCore", Color(0xFFB00020), "session_ar_enregistrement")
                ThemeToggle(activity)
            }
            if (showTrk) Text(trkLabel + (st.trackingReason?.let { " ($it)" } ?: ""), style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("session_etat_trk_detail"))
            if (showAr) Text(st.arStatus + if (arReady) " · Caméra active pour le suivi AR, aucune image ni vidéo enregistrée." else "", style = MaterialTheme.typography.labelSmall)
        }
    }
    // Camera block: preview (always shown when ARCore runs) with its aim / torch / measure controls beside it. Nothing drawn over it.
    val simulatedArHeader = remember {
        app.lumisite.android.BuildConfig.DEBUG && android.provider.Settings.Global.getString(activity.contentResolver, "lumisite_simuler_entete_ar") == "1"
    }
    val header: @Composable () -> Unit = {
        // v176c (decision 3): camera on the whole width of the screen (4:3), aim / plans / torch / measure below it.
        // build 199 (point 5): the camera block keeps the same height between Aucun / Calibrer / Relevé / Synchro —
        // no 4:3 → 2:1 crop, and the controls row below stays in place whatever the open tab.
        val camAspect = 4f / 3f
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            if (!arReady && simulatedArHeader) {
                // Debug/CI only (settings put global lumisite_simuler_entete_ar 1): same footprint as the real camera block.
                CameraFrame(camAspect, Modifier.background(Color.DarkGray).testTag("session_ar_simule")) { Text("AR simulé", color = Color.White, modifier = Modifier.align(Alignment.Center)) }
                ArControls(c, measureReset = measureReset, onMeasureArmed = { measureArmed = it })
            }
            if (arReady) {
                CameraFrame(camAspect, Modifier.testTag("session_ar_camera")) {
                    AndroidView(factory = { ctx ->
                        GLSurfaceView(ctx).apply {
                            preserveEGLContextOnPause = true; setEGLContextClientVersion(2)
                            setRenderer(c.ar); renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                            glView = this
                        }
                    }, modifier = Modifier.fillMaxSize())
                    ArReticle(c); ArLabels(c)
                }
                ArControls(c, measureReset = measureReset, onMeasureArmed = { measureArmed = it })
            }
            if (!arReady && !simulatedArHeader) Text("Caméra AR indisponible : ${st.arStatus}", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(horizontal = 8.dp))
        }
    }
    // Last message (confirmation / refusal) fixed above the action bar, so it stays visible whatever the panel scroll.
    val messageBar: @Composable () -> Unit = {
        st.message?.let { msg ->
            Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(msg, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodySmall, maxLines = 2,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(vertical = 2.dp).testTag("session_message"))
                if (msg in UNDOABLE_MESSAGES || msg.endsWith("Annuler les retire tous.")) TextButton({ selectedSurvey = null; draw.select(null); c.undo() },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("session_message_annuler")) { Text("↩ Annuler") }
            }
        }
    }
    // D13: persistent banner while a resumed session is not tied to the new AR frame (or only by one point).
    val resumeBanner: @Composable () -> Unit = {
        val reposition = c.needsReposition()
        if (reposition || c.approximateReposition()) Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.tertiaryContainer).padding(horizontal = 8.dp, vertical = 2.dp).testTag("session_reprise_bandeau")) {
            Text(if (reposition) "Position du téléphone perdue à la fermeture. Touchez 2 points déjà calibrés pour reprendre."
                else "Repositionnement approximatif (1 point : translation et cap seulement). Ajoutez un 2e point.",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("${SurveyPositions.current(st.events).size} relevé(s), ${c.previousControlRows().size} point(s) de calibrage de la session précédente",
                    Modifier.weight(1f).testTag("session_reprise_nb"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onTertiaryContainer)
                TextButton({ mode = Mode.CALIBRATE }, modifier = Modifier.heightIn(min = 40.dp).testTag("session_reprise_positionner")) { Text("Calibrer") }
                if (prevReperes.size >= 2) TextButton({ mode = Mode.CALIBRATE; recal2 = true; recal2Done = 0; c.recal2Reset() },
                    modifier = Modifier.heightIn(min = 48.dp).testTag("session_recaler_2_reperes")) { Text("Recaler sur 2 repères") }
            }
        }
    }
    val actionBar: @Composable () -> Unit = {
        // 7 equal cells (icon + short label, ≥ 56 dp high), one line, fixed at the bottom: never scrolled, never over the camera.
        Row(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant).testTag("session_barre_actions")) {
            listOf(Mode.SYNC to ("🔊" to "Synchro"), Mode.CALIBRATE to ("🎯" to "Calibrer"), Mode.SURVEY to ("📍" to "Relevé"), Mode.DRAW to ("✏️" to "Annoter"),
                Mode.RELOCALIZE to ("🧭" to "Recaler"), Mode.EXPORT to ("📤" to "Export")).forEach { (m, il) ->
                val tag = "session_" + when (m) { Mode.CALIBRATE -> "calibrer"; Mode.RELOCALIZE -> "recaler"; Mode.SURVEY -> "releve"; Mode.DRAW -> "annoter"; Mode.SYNC -> "synchro"; Mode.EXPORT -> "export"; else -> "aucun" }
                ActionCell(il.first, il.second, mode == m, tag, Modifier.weight(1f)) {
                    // A7: opening Annoter closes the open record.
                    if (m == Mode.DRAW && mode != Mode.DRAW) { selectedSurvey = null; movingId = null }
                    val next = if (mode == m) Mode.NONE else m
                    // Opening a tab leaves « Carte plein écran » and unfolds the panel so its controls are reachable.
                    if (next != mode) { panelCollapsed = false; if (next != Mode.NONE) mapFull = false }
                    mode = next; c.clearMessage()
                    if (mode != Mode.CALIBRATE && recal2) { recal2 = false; c.recal2Reset() }
                }
            }
            ActionCell("⏹", "Terminer", false, "session_terminer_la_session", Modifier.weight(1f), enabled = !closing) { finish() }
        }
    }
    val panel: @Composable (Modifier) -> Unit = { m ->
        // Back to the top when the mode or the selected object changes: the object panel and the mode controls come first.
        val panelScroll = rememberScrollState()
        // An edit (offset, photo) supersedes the record under a new id: keep the panel where it is.
        var keepScroll by remember { mutableStateOf(false) }
        LaunchedEffect(mode, selectedSurvey) { if (keepScroll) keepScroll = false else panelScroll.scrollTo(0) }
        Column(m.verticalScroll(panelScroll), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (mode != Mode.NONE) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton({ mode = Mode.NONE }, modifier = Modifier.heightIn(min = 40.dp).testTag("session_retour")) { Text("← Retour") }
                androidx.compose.foundation.layout.Spacer(Modifier.weight(1f))
                // Verrouillage vertical proposé à la saisie : la rotation ne dérange plus la visée.
                var portraitLock by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
                TextButton({
                    portraitLock = !portraitLock
                    activity.requestedOrientation = if (portraitLock) android.content.pm.ActivityInfo.SCREEN_ORIENTATION_PORTRAIT else android.content.pm.ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                }, modifier = Modifier.heightIn(min = 40.dp).testTag("session_verrou_vertical")) { Text(if (portraitLock) "🔒 Vertical" else "🔓 Vertical") }
                TextButton({ panelCollapsed = true }, modifier = Modifier.heightIn(min = 40.dp).testTag("session_panneau_replier")) { Text("Replier") }
            }
            if (arAvail == ArCoreApk.Availability.SUPPORTED_NOT_INSTALLED || arAvail == ArCoreApk.Availability.SUPPORTED_APK_TOO_OLD) {
                Button(onClick = { ArTracker.ensureInstalled(activity, true); perms = false; perms = true }, modifier = Modifier.testTag("session_installer_mettre_a_jour_arcore")) { Text("Installer / mettre à jour ARCore") }
            }
            surveys.firstOrNull { it.event.id == selectedSurvey }?.let { r ->
                SelectedSurveyPanel(c, r, picked, moving = movingId == r.event.id, moveTarget = moveTarget,
                    onMove = { start -> movingId = if (start) r.event.id else null; moveGrab = null; moveTarget = null },
                    onReselect = { keepScroll = true; selectedSurvey = it },
                    onDone = { selectedSurvey = null; movingId = null })
            }
            val pickedTxt = picked?.let { val e = c.ltp.toEnu(it); "Point choisi : E %.2f, N %.2f m".format(e.e, e.n) } ?: "Touchez la carte pour choisir le point de référence."
            // 04/12 : cible verrouillée du réseau du site en vue → sa place sur le plan est connue, rien à toucher sur la carte
            // (Calibrer et Recaler seulement : un relevé en position manuelle garde le point touché).
            val controlRef: (String) -> ReferencePoint? = { label -> c.lockedTargetReference() ?: refPoint(label) }
            when (mode) {
                Mode.CALIBRATE -> {
                    if (recal2) Recal2Panel(c, prevReperes, recal2Order, recal2Done) { recal2 = false; c.recal2Reset() }
                    else {
                        CalibratePanel(c, pickedTxt, controlRef)
                        st.calibMark?.let { k -> Text("Repère posé sur le plan (orange) — ${k.label} : téléphone en E %.2f, N %.2f m".format(k.site.e, k.site.n) +
                            (k.headingDeg?.let { " ; caméra vers %.0f° (depuis le nord)".format(it) } ?: ""), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_calibrer_repere")) }
                    }
                }
                Mode.RELOCALIZE -> {
                    val est = st.currentSite
                    RelocPanel(c, pickedTxt, controlRef) { Text(when {
                        relocTarget == null -> "Touchez la carte au point où vous êtes : le décalage s'affichera avant de valider."
                        est == null -> "Décalage inconnu : suivi AR ou calibration manquant."
                        else -> "Décalage à corriger (orange) : %.2f m (E %+.2f m, N %+.2f m)".format(kotlin.math.hypot(relocTarget.e - est.e, relocTarget.n - est.n), relocTarget.e - est.e, relocTarget.n - est.n)
                    }, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("session_recaler_decalage")) }
                }
                Mode.SURVEY -> SurveyPanel(c, st.tracking, picked != null, ::refPoint, c.needsReposition(), picked?.let { p -> c.ltp.toEnu(p) }, selectedSurvey) { selectedSurvey = it }
                Mode.DRAW -> DrawPanel(c, draw, mapCenter?.let { c.ltp.toEnu(it).copy(u = 0.0) }, selectedSurvey) { selectedSurvey = it }
                Mode.SYNC -> SyncPanel(activity, c)
                Mode.EXPORT -> ExportPanel(activity, repo, c)
                Mode.NONE -> {}
            }
            // Generic status after the mode panel, so the controls of the active mode stay at the top of the small panel.
            val gps = st.lastGps
            Text(
                "Poses : ${st.poseCount} · IMU : ${st.imuCount} · GPS : " +
                    (gps?.let { "%.6f, %.6f ±%s m (%s)".format(it.lat, it.lon, it.horizontalAccuracyM?.let { a -> "%.0f".format(a) } ?: "?", it.provider) } ?: "aucun fix") +
                    " · statut ${st.gpsStatus}",
                style = MaterialTheme.typography.bodySmall,
            )
            Text(
                st.currentSite?.let { "Position du téléphone (repère site) E %.2f m, N %.2f m".format(it.e, it.n) } ?: "Position du téléphone : non calibrée",
                style = MaterialTheme.typography.bodySmall,
            )
            st.distanceSinceFixM?.let { Text("Distance parcourue depuis la dernière calibration/recalage : %.1f m (la dérive augmente avec la distance)".format(it), style = MaterialTheme.typography.bodySmall) }
            HorizontalDivider()
            Text("Journal : ${events.size} événements (calibrations ${events.count { it is app.lumisite.core.model.CalibrationEvent }}, recalages ${events.count { it is RelocalizationEvent }}, relevés ${events.count { it is SurveyEvent }})", style = MaterialTheme.typography.labelSmall)
        }
    }

    // Layout: status line on top, camera block, large map, panel, action bar fixed at the bottom.
    // build 199: SessionLayout picks the shares — in Annoter/Export the camera folds to a ~96 dp band
    // (session_camera_repliee); « Carte plein écran » clips it to nothing and folds an open panel to a strip.
    // The GLSurfaceView stays composed in every case (the AR session is never torn down).
    BoxWithConstraints(Modifier.fillMaxSize()) {
        // Portrait with a short height (keyboard open with adjustResize): while typing, the camera block is clipped to
        // nothing (still composed) and the map yields room to the input panel.
        val short = maxHeight < 480.dp && maxWidth <= maxHeight
        val topMax = if (short) 0.dp else if (maxWidth > maxHeight) maxHeight * 0.6f else maxHeight * 0.55f
        val split = SessionLayout.resolve(SessionLayout.Tab.valueOf(mode.name), mapFull, panelCollapsed)
        val cam = if (short) SessionLayout.Camera.HIDDEN else split.camera
        // One structure for every camera state: the camera content (and its GLSurfaceView) keeps its place in the
        // composition — only the outer height/clip/tag changes. BAND/HIDDEN let the block measure its natural height.
        val cameraBlock: @Composable () -> Unit = {
            Box(Modifier.fillMaxWidth().then(when (cam) {
                SessionLayout.Camera.FULL -> Modifier
                SessionLayout.Camera.BAND -> Modifier.height(SessionLayout.CAMERA_BAND_DP.dp).clipToBounds().testTag("session_camera_repliee")
                SessionLayout.Camera.HIDDEN -> Modifier.height(0.dp).clipToBounds()
            })) {
                Column(Modifier.wrapContentHeight(unbounded = true).heightIn(max = topMax).verticalScroll(rememberScrollState())
                    .then(if (cam == SessionLayout.Camera.HIDDEN) Modifier else Modifier.testTag("session_bloc_ar"))) { header() }
            }
        }
        val tabLabel = when (mode) { Mode.SYNC -> "Synchro"; Mode.CALIBRATE -> "Calibrer"; Mode.SURVEY -> "Relevé"; Mode.DRAW -> "Annoter"; Mode.RELOCALIZE -> "Recaler"; Mode.EXPORT -> "Export"; Mode.NONE -> "Session" }
        // Folded panel: a ≥ 48 dp strip that reopens it (and leaves « Carte plein écran ») on tap.
        val panelStrip: @Composable () -> Unit = {
            Row(Modifier.fillMaxWidth().heightIn(min = SessionLayout.PANEL_STRIP_DP.dp).background(MaterialTheme.colorScheme.surfaceVariant)
                .clickable { mapFull = false; panelCollapsed = false }.testTag("session_panneau_replie").padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text("Panneau replié : $tabLabel — toucher pour rouvrir", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            }
        }
        // 06/12 (correctif A) : UNE seule structure pour le portrait et le paysage. Avant, deux arbres distincts (Row en paysage,
        // Column en portrait) : chaque rotation détruisait puis recréait la vue AR (GLSurfaceView) et la carte — « update: null »,
        // sauts de pose, carte qui repart ailleurs. Ici les six blocs gardent leur place dans la composition ; seule leur
        // disposition (mesure et placement) change avec l'orientation.
        val land = maxWidth > maxHeight
        val hasPanel = !split.panelStrip && split.panel > 0f
        // 07/12 : poignée entre carte et panneau (portrait). La taille choisie est gardée, sans passer par les boutons.
        val sizePrefs = remember { activity.getSharedPreferences("lumisite_session", android.content.Context.MODE_PRIVATE) }
        var userShare by remember { mutableStateOf(sizePrefs.getFloat("part_carte", -1f)) }
        val shared = remember { intArrayOf(1) }
        val autoShare = if (hasPanel) split.map / (split.map + split.panel) else 1f
        val mapShare = when { land -> SessionLayout.landscapeMapWeight(mapFull); !hasPanel -> 1f; short -> 0.25f; userShare >= 0f -> userShare; else -> autoShare }
        androidx.compose.ui.layout.Layout(modifier = Modifier.fillMaxSize(), content = {
            Box(Modifier.layoutId("map")) { map(Modifier.fillMaxSize()) }
            Column(Modifier.layoutId("status").padding(horizontal = 8.dp, vertical = if (land) 4.dp else 2.dp)) { statusRow() }
            Box(Modifier.layoutId("camera").then(if (land) Modifier.padding(start = 8.dp, end = 8.dp, bottom = 4.dp) else Modifier)) { cameraBlock() }
            Box(Modifier.layoutId("divider")) { if (land) HorizontalDivider() }
            Box(Modifier.layoutId("panel")) {
                if (split.panelStrip) panelStrip()
                else if (hasPanel) panel(Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = if (land) 0.dp else 4.dp))
            }
            Column(Modifier.layoutId("bottom")) { resumeBanner(); messageBar(); actionBar() }
            Box(Modifier.layoutId("handle")) {
                if (!land && hasPanel && !short) Box(Modifier.size(72.dp, 24.dp).testTag("session_poignee_carte")
                    .pointerInput(Unit) {
                        detectVerticalDragGestures(onDragEnd = { sizePrefs.edit().putFloat("part_carte", userShare).apply() }) { change, dy ->
                            change.consume()
                            val from = if (userShare >= 0f) userShare else 0.45f
                            userShare = (from + dy / shared[0]).coerceIn(0.25f, 0.85f)
                        }
                    }, contentAlignment = Alignment.Center) {
                    Box(Modifier.size(56.dp, 10.dp).background(MaterialTheme.colorScheme.primary, androidx.compose.foundation.shape.RoundedCornerShape(5.dp)))
                }
            }
        }) { measurables, constraints ->
            val w = constraints.maxWidth; val h = constraints.maxHeight
            fun of(id: String) = measurables.first { it.layoutId == id }
            fun wrap(id: String, width: Int, left: Int) = of(id).measure(androidx.compose.ui.unit.Constraints(minWidth = width, maxWidth = width, minHeight = 0, maxHeight = left.coerceAtLeast(0)))
            fun exact(id: String, width: Int, height: Int) = of(id).measure(androidx.compose.ui.unit.Constraints.fixed(width.coerceAtLeast(0), height.coerceAtLeast(0)))
            if (land) {
                // Carte à gauche sur toute la hauteur ; à droite : état, caméra, trait, panneau (le reste), bandeaux et barre d'actions.
                val mapW = (w * mapShare).toInt(); val sideW = w - mapW
                val mapP = exact("map", mapW, h)
                val status = wrap("status", sideW, h)
                val camera = wrap("camera", sideW, h - status.height)
                val divider = wrap("divider", sideW, h)
                val bottom = wrap("bottom", sideW, h - status.height - camera.height - divider.height)
                val left = h - status.height - camera.height - divider.height - bottom.height
                val panelP = if (hasPanel) exact("panel", sideW, left) else wrap("panel", sideW, left)
                layout(w, h) {
                    mapP.place(0, 0)
                    var y = 0
                    status.place(mapW, y); y += status.height
                    camera.place(mapW, y); y += camera.height
                    divider.place(mapW, y); y += divider.height
                    panelP.place(mapW, y)
                    // Panneau replié : la suite vient juste dessous ; sinon elle est en bas (le panneau ou un vide prend le reste).
                    bottom.place(mapW, if (split.panelStrip) y + panelP.height else h - bottom.height)
                }
            } else {
                // De haut en bas : état, caméra, carte et panneau (qui se partagent le reste), bandeaux et barre d'actions.
                val status = wrap("status", w, h)
                val camera = wrap("camera", w, h - status.height)
                val divider = exact("divider", w, 0)
                val bottom = wrap("bottom", w, h - status.height - camera.height)
                val strip = if (split.panelStrip) wrap("panel", w, h - status.height - camera.height - bottom.height) else null
                val left = (h - status.height - camera.height - bottom.height - (strip?.height ?: 0)).coerceAtLeast(0)
                // 07/12 : jamais sous 125 dp (bouton « Fond » + rangée du bas sans recouvrement), en laissant 40 % au panneau.
                val mapH = if (hasPanel) (left * mapShare).toInt().coerceAtLeast(minOf(125.dp.roundToPx(), left * 6 / 10)) else left
                val mapP = exact("map", w, mapH)
                val panelP = strip ?: exact("panel", w, left - mapH)
                shared[0] = left.coerceAtLeast(1)
                val handle = of("handle").measure(androidx.compose.ui.unit.Constraints())
                layout(w, h) {
                    var y = 0
                    status.place(0, y); y += status.height
                    camera.place(0, y); y += camera.height
                    divider.place(0, y)
                    mapP.place(0, y); y += mapH
                    panelP.place(0, y); y += panelP.height
                    bottom.place(0, y)
                    // À gauche du centre : les balayages au milieu de l'écran continuent de faire défiler le panneau.
                    handle.place((w * 0.28f).toInt() - handle.width / 2, status.height + camera.height + mapH - handle.height / 2)
                }
            }
        }
    }
}

/** v176c: 4:3 camera frame on the full available width; its description states the share of the screen width (checked by Maestro). */
@Composable
private fun CameraFrame(aspect: Float, modifier: Modifier, content: @Composable androidx.compose.foundation.layout.BoxScope.() -> Unit) {
    var ratio by remember { mutableStateOf(0f) }
    androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().aspectRatio(aspect)
        .onGloballyPositioned { ratio = it.size.width.toFloat() / maxOf(1, it.findRootCoordinates().size.width) }
        .semantics { contentDescription = if (ratio >= 0.98f) "Caméra pleine largeur" else "Caméra ${(ratio * 100).toInt()} % de la largeur" }
        .then(modifier), content = content)
}

/** TRK pill colour (green = tracking, orange = limited, red = lost, grey = off) and the full label shown on tap. */
private fun trackingLabel(s: TrackingState): Pair<Color, String> = when (s) {
    TrackingState.TRACKING -> Color(0xFF1B8A4B) to "Suivi : initialisé (TRACKING)"
    TrackingState.INITIALIZING -> Color(0xFFD08000) to "Suivi : initialisation… bougez lentement l'appareil"
    TrackingState.DEGRADED -> Color(0xFFD08000) to "Suivi : dégradé (pause temporaire)"
    TrackingState.LOST -> Color(0xFFB00020) to "Suivi : perdu"
    TrackingState.STOPPED -> Color(0xFF555555) to "Suivi : arrêté"
    TrackingState.UNAVAILABLE -> Color(0xFF555555) to "Suivi AR indisponible : positions manuelles uniquement"
}

@Composable
private fun Pill(text: String, bg: Color, tag: String, onClick: (() -> Unit)? = null) {
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(50)
    Text(text, Modifier.background(bg, shape).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(horizontal = 10.dp, vertical = 4.dp).testTag(tag), color = Color.White, style = MaterialTheme.typography.labelMedium)
}

@Composable
private fun ActionCell(icon: String, label: String, selected: Boolean, tag: String, modifier: Modifier, enabled: Boolean = true, onClick: () -> Unit) {
    Column(modifier.heightIn(min = 48.dp).background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
        .clickable(enabled = enabled, role = androidx.compose.ui.semantics.Role.Button, onClick = onClick).testTag(tag).padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(icon, fontSize = 18.sp)
        Text(label, fontSize = 10.sp, maxLines = 1, softWrap = false, color = if (enabled) Color.Unspecified else Color.Gray)
    }
}

@Composable
private fun TiltText(c: SessionController) {
    val st by c.state.collectAsState()
    val pose = st.lastPose?.takeIf { st.tracking == TrackingState.TRACKING }
    val tilt = pose?.let { app.lumisite.core.position.Tilt.fromArQuaternion(it.q.toDoubleArray()) } ?: c.sensors.cameraTiltDeg
    Text(tilt?.let { "Inclinaison de visée (calculée, " + (if (pose != null) "pose ARCore" else "capteur de rotation") + ") : " + "%+.0f°".format(it) } ?: "Inclinaison de visée : capteurs indisponibles",
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_inclinaison"))
}

/** Session > Calibrer / Recaler > tableau: one row per point (n°, time, plan coordinates, residual, status, « Supprimer »). */
@Composable
private fun ControlTable(c: SessionController, rows: List<ControlRow>, prefix: String, previous: List<ControlRow> = emptyList()) {
    val fmt = remember { java.text.SimpleDateFormat("HH:mm:ss", java.util.Locale.ROOT) }
    Column(Modifier.fillMaxWidth().background(Color(0x11000000)).padding(4.dp).testTag(prefix + "_tableau")) {
        Text(if (rows.isEmpty() && previous.isEmpty()) "Aucun point." else "N° · heure · E / N (m) · résidu · statut", style = MaterialTheme.typography.labelSmall)
        rows.forEach { r ->
            val site = r.e.observation.reference.site
            Row(Modifier.fillMaxWidth().testTag(prefix + "_ligne_" + r.n), verticalAlignment = Alignment.CenterVertically) {
                Text("${r.n} · ${fmt.format(java.util.Date(r.e.t.utcEpochMs))} · " + "%.1f / %.1f".format(site.e, site.n) + " · " + (r.residualM?.let { "%.2f m".format(it) } ?: "—") + " · " + r.status,
                    Modifier.weight(1f), style = MaterialTheme.typography.bodySmall, color = if (r.status == "rejeté") Color(0xFFB00020) else Color.Unspecified)
                TextButton({ c.removeControlPoint(r.e.id) }, modifier = Modifier.heightIn(min = 48.dp).testTag(prefix + "_supprimer_" + r.n)) { Text("Supprimer") }
            }
        }
        // D13: points of the earlier AR frame, kept for the record (not used by the live solve, not deletable here).
        previous.forEach { r ->
            val site = r.e.observation.reference.site
            Text("${r.n} · ${fmt.format(java.util.Date(r.e.t.utcEpochMs))} · " + "%.1f / %.1f".format(site.e, site.n) + " · " + r.status,
                Modifier.fillMaxWidth().heightIn(min = 32.dp).testTag(prefix + "_precedente_" + r.n), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * v176f F3 — Session > Calibrer > « Recaler sur 2 repères » (reprise) : visée guidée des repères « à confirmer » dans
 * l'ordre indiqué (la paire la plus écartée d'abord). Les 2 premières visées calculent la transformation (core
 * TwoMarkerRecal) ; chaque repère suivant est un contrôle hors calcul. Le GPS ne sert pas au recalage intérieur.
 */
@Composable
private fun Recal2Panel(c: SessionController, prev: List<ControlRow>, order: List<Int>, done: Int, onQuit: () -> Unit) {
    c.state.collectAsState().value
    Text("Recalage sur 2 repères : visez au réticule la marque réelle du repère, puis touchez son pointillé sur la carte. Le GPS n'est pas utilisé (extérieur seulement).",
        style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("session_recal2_panneau"))
    order.getOrNull(done)?.let { i ->
        val r = prev.getOrNull(i) ?: return@let
        Text(if (done < 2) "Étape ${done + 1}/2 : repère n°${r.n} — visez-le au réticule, puis touchez son pointillé bleu."
            else "Contrôle : repère n°${r.n} — même visée ; l'écart est mesuré, hors calcul.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary, modifier = Modifier.testTag("session_recal2_consigne"))
    } ?: Text("Tous les repères de la session précédente sont confirmés.", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("session_recal2_consigne"))
    OutlinedButton(onQuit, modifier = Modifier.heightIn(min = 48.dp).testTag("session_recal2_quitter")) { Text("Quitter le recalage sur 2 repères") }
}

/** Messages après lesquels « ↩ Annuler » est proposé (suppression, déplacement). */
private val UNDOABLE_MESSAGES = setOf("Relevé supprimé.", "Forme supprimée.", "Relevé déplacé.", "Forme modifiée.")

@Composable
private fun CalibratePanel(c: SessionController, pickedTxt: String, ref: (String) -> ReferencePoint?) {
    var heading by remember { mutableStateOf("") }
    val st = c.state.collectAsState().value
    val rows = c.controlRows("CALIBRATION")
    val compass = c.sensors.cameraHeadingDeg
    Button(onClick = {
        val r = ref("Calibrage ${rows.size + 1}") ?: return@Button
        val h = if (rows.isEmpty()) heading.replace(',', '.').toDoubleOrNull() else null
        c.addControlPoint("CALIBRATION", r, h, h?.let { if (compass != null && "%.1f".format(java.util.Locale.ROOT, compass) == heading) "COMPASS_ROTATION_VECTOR" else "MANUAL" })
    }, modifier = Modifier.fillMaxWidth().testTag("session_calibrer_valider_la_calibration")) { Text("Valider le point ${rows.size + 1}") }
    Text("Calibrage multi-points : touchez sur la carte le point où vous êtes, validez ; 1er point avec le cap de visée, puis 2e, 3e… point.", style = MaterialTheme.typography.labelLarge)
    Text(pickedTxt, style = MaterialTheme.typography.bodySmall)
    // 04/12 : rappel du réseau de cibles du site (seulement si le site a des cibles connues : la mise en page ne change pas sinon).
    c.targetNetwork().takeIf { it.targets.isNotEmpty() }?.let { n ->
        Text("Réseau de cibles du site : ${n.targets.size} cible(s), ${n.lockedCount} verrouillée(s). Montrez une cible connue : le calage se fait seul, sans toucher la carte.",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_calibrer_reseau_cibles"))
    }
    TiltText(c)
    if (rows.isEmpty()) {
        OutlinedTextField(heading, { heading = it }, label = { Text("Cap de visée du 1er point (°)") }, modifier = Modifier.testTag("session_calibrer_cap_de_visee"))
        OutlinedButton(enabled = compass != null, onClick = { heading = "%.1f".format(java.util.Locale.ROOT, compass ?: 0.0) }, modifier = Modifier.testTag("session_calibrer_boussole_0f_prec")) { Text(compass?.let { "Boussole %.0f° (préc. ${c.sensors.headingAccuracy})".format(it) } ?: "Boussole indisponible") }
    }
    ForceOverride(c, "CALIBRATION", "session_calibrer")
    if (rows.size >= 2) OutlinedButton({ ref("Contrôle")?.let { c.controlCheck(it) } }, modifier = Modifier.testTag("session_calibrer_controler_ici")) { Text("Contrôler ici (hors calcul)") }
    ControlTable(c, rows, "session_calibrer", c.previousControlRows())
    Text("Conseil : au moins 3 points, idéalement 4 à 6 aux extrémités du bâtiment, jamais alignés, + 1 point de contrôle.",
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_calibrer_conseil"))
    c.calibrationGrade()?.let { g ->
        val col = when (g.level) { CalibrationQuality.Level.BON -> Color(0xFF2E7D32); CalibrationQuality.Level.MOYEN -> Color(0xFFEF6C00); else -> Color(0xFFC62828) }
        Text("Qualité : ${g.level.label}" + (if (g.reasons.isEmpty()) "" else " (" + g.reasons.joinToString(", ") + ")"),
            color = col, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("session_calibrer_qualite"))
    }
    // 2f : « Hauteur sous plafond » du site — saisie une fois, ou mesurée en visant l'angle mur/plafond. Elle alimente
    // le plafond virtuel de la visée PLAFOND (point « estimé », jamais de repli silencieux).
    var hauteur by remember { mutableStateOf("") }
    Text("Hauteur sous plafond : " + (st.ceilingHeightM?.let { "%.2f m".format(java.util.Locale.FRANCE, it) } ?: "non saisie (plafonds lisses : visée « position à compléter »)"),
        style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_calibrer_hauteur_valeur"))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(hauteur, { hauteur = it }, label = { Text("Hauteur (m)") }, singleLine = true,
            modifier = Modifier.width(130.dp).testTag("session_calibrer_hauteur_plafond"))
        OutlinedButton({ c.measureCeilingHeight() }, modifier = Modifier.heightIn(min = 48.dp).testTag("session_calibrer_hauteur_mesurer")) { Text("Mesurer en visant l'angle mur/plafond") }
    }
    OutlinedButton(enabled = hauteur.replace(',', '.').toDoubleOrNull() != null,
        onClick = { hauteur.replace(',', '.').toDoubleOrNull()?.let { if (c.setCeilingHeight(it, "saisie manuelle")) hauteur = "" } },
        modifier = Modifier.testTag("session_calibrer_hauteur_enregistrer")) { Text("Enregistrer la hauteur") }
    OutlinedButton({ c.clearControlPoints(relocalizationsOnly = false) }, modifier = Modifier.testTag("session_calibrer_nouveau_calibrage")) { Text("Nouveau calibrage") }
}

/**
 * Décision A (09/11): after a point refused as contradictory, « Recaler quand même » records it anyway, with a cause chosen
 * by the user (journaled with the overridden refusal). Older points are kept: the user removes them from the table.
 */
@Composable
private fun ForceOverride(c: SessionController, kind: String, prefix: String) {
    val f = c.state.collectAsState().value.forcible?.takeIf { it.kind == kind } ?: return
    var ask by remember { mutableStateOf(false) }
    OutlinedButton({ ask = true }, modifier = Modifier.testTag(prefix + "_recaler_quand_meme")) { Text("Recaler quand même") }
    if (ask) {
        val loss = c.lastTrackingLoss()
        androidx.compose.material3.AlertDialog(onDismissRequest = { ask = false }, modifier = Modifier.semantics { testTagsAsResourceId = true },
            title = { Text("Recaler quand même ?") },
            text = {
                Text(f.refusal.message + "\n\nLe point sera enregistré à la position actuelle du téléphone, avec la cause choisie. Les points précédents sont conservés." +
                    (loss?.let { "\nDernière perte de suivi ARCore : $it." } ?: "\nAucune perte de suivi ARCore journalisée dans cette session."),
                    modifier = Modifier.testTag("session_forcer_explication"))
            },
            confirmButton = {
                Column {
                    TextButton({ ask = false; c.forceControlPoint("perte de suivi ARCore" + (loss?.let { " ($it)" } ?: "")) },
                        modifier = Modifier.testTag("session_forcer_cause_perte_suivi")) { Text("Cause : perte de suivi ARCore") }
                    TextButton({ ask = false; c.forceControlPoint("point carte vérifié sur place") },
                        modifier = Modifier.testTag("session_forcer_cause_point_verifie")) { Text("Cause : point carte vérifié sur place") }
                }
            },
            dismissButton = { TextButton({ ask = false }, modifier = Modifier.testTag("session_forcer_annuler")) { Text("Annuler") } })
    }
}

@Composable
private fun RelocPanel(c: SessionController, pickedTxt: String, ref: (String) -> ReferencePoint?, result: @Composable () -> Unit) {
    var headingCorr by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    c.state.collectAsState().value
    val rows = c.controlRows("RELOCALIZATION")
    // Demande terrain : le bouton de recalage reste tout en haut du panneau, son message juste dessous.
    Button(onClick = { ref("Recalage ${rows.size + 1}")?.let { c.addControlPoint("RELOCALIZATION", it, headingCorrectionDeg = headingCorr.replace(',', '.').toDoubleOrNull(), note = note.ifBlank { null }) } }, modifier = Modifier.testTag("session_recaler_je_suis_ici_recaler")) { Text("Je suis ici : recaler") }
    ForceOverride(c, "RELOCALIZATION", "session_recaler")
    result()
    // Terrain 08/12 : dire simplement « je suis là », sans viser le sol (position du téléphone).
    OutlinedButton(onClick = { ref("Recalage ${rows.size + 1}")?.let { c.addControlPoint("RELOCALIZATION", it, headingCorrectionDeg = headingCorr.replace(',', '.').toDoubleOrNull(), note = note.ifBlank { null }, atPhone = true) } },
        modifier = Modifier.testTag("session_recaler_debout_ici")) { Text("Je suis debout sur ce point (sans viser)") }
    Text("Recalage : placez-vous sur un point connu, touchez-le sur la carte et confirmez. Chaque recalage s'ajoute aux calibrages (les plus récents pèsent plus) ; la trajectoire antérieure est conservée.", style = MaterialTheme.typography.labelLarge)
    Text(pickedTxt, style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(headingCorr, { headingCorr = it }, label = { Text("Correction de cap (°, optionnel, + = horaire)") }, modifier = Modifier.testTag("session_recaler_correction_de_cap_optionnel_hora"))
    OutlinedTextField(note, { note = it }, label = { Text("Note") }, modifier = Modifier.testTag("session_recaler_note"))
    ControlTable(c, rows, "session_recaler")
    OutlinedButton({ c.clearControlPoints(relocalizationsOnly = true) }, modifier = Modifier.testTag("session_recaler_nouveau_recalage")) { Text("Nouveau recalage") }
}

@Composable
private fun SurveyPanel(c: SessionController, tracking: TrackingState, hasPick: Boolean, ref: (String) -> ReferencePoint?, arBlocked: Boolean = false,
                        pickedSite: Enu? = null, selectedPlaced: String? = null, onSelectPlaced: (String?) -> Unit = {}) {
    var family by remember { mutableStateOf<String?>(null) }
    var note by remember { mutableStateOf("") }
    var useMap by remember { mutableStateOf(tracking != TrackingState.TRACKING || arBlocked) }
    LaunchedEffect(arBlocked) { if (arBlocked) useMap = true }
    val ctx = androidx.compose.ui.platform.LocalContext.current
    // Survives the activity being recreated while the camera app is in front.
    var photoFor by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf<String?>(null) }
    // While the photo is proposed the panel shows only that (short, so it is on screen without scrolling).
    photoFor?.let { id -> key(id) { PhotoPrompt(c, id) { photoFor = null } }; return }
    val catVersion = c.lsCatalog.collectAsState().value.version
    val details = remember { mutableStateMapOf<String, String>() }
    var firstSight by remember(c, family, useMap, arBlocked) { mutableStateOf<SessionController.SurveySight?>(null) }
    // 03/12 : « sous l'objet » — position du téléphone, sans viser le plafond (le suivi AR se perd sur un plafond uni).
    var underObject by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    fun saveSurvey(first: SessionController.SurveySight? = null) {
        val selected = family ?: return
        val manual = if (useMap) ref("Relevé") ?: return else null
        val d = try { Details.build(details) } catch (e: IllegalArgumentException) { c.notify(e.message ?: "Détail invalide"); return }
        if (c.survey(selected, note, manual, d, first, atPhone = underObject && !useMap && first == null)) {
            firstSight = null
            note = ""
            LastDetails.byFamily[selected] = details.toMap()
            LsQuickStore.push(ctx, c.lsItem(selected)?.code ?: selected)
            if (AutoPhoto.enabled(ctx)) photoFor = c.lastSurveyId
        }
    }
    Button(enabled = family != null && firstSight == null && (!useMap || hasPick), onClick = {
        saveSurvey()
    }, modifier = Modifier.fillMaxWidth().testTag("session_releve_enregistrer_le_releve")) { Text(if (underObject && !useMap) "Enregistrer ici (je suis sous l'objet)" else "Enregistrer le relevé") }
    if (!useMap && !arBlocked) Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(underObject, { underObject = it; if (it && firstSight != null) { firstSight = null; c.clearAimCue() } }, modifier = Modifier.testTag("session_releve_sous_objet"))
        Text("Sous l'objet : je me place dessous, téléphone tenu normalement (ne pas viser le plafond)", style = MaterialTheme.typography.bodySmall)
    }
    if (family != null && !useMap && !underObject && !arBlocked && c.isCalibrated() && !DebugFlags.simulatedPoses) {
        if (firstSight != null) Text("Décalez-vous sur le côté, puis visez le même point au réticule.", style = MaterialTheme.typography.bodySmall)
        OutlinedButton(enabled = tracking == TrackingState.TRACKING, onClick = {
            val first = firstSight
            if (first == null) firstSight = c.startSurveySight() else saveSurvey(first)
        }, modifier = Modifier.fillMaxWidth().testTag("session_releve_deux_visees")) {
            Text(if (firstSight == null) "Prendre une première visée" else "Enregistrer avec la seconde visée")
        }
        if (firstSight != null) TextButton(onClick = { firstSight = null; c.clearAimCue() }) { Text("Annuler la première visée") }
    }
    SerialSection(c, family, details, pickedSite) { if (AutoPhoto.enabled(ctx)) photoFor = c.lastSurveyId }
    Text("Relevé : type du catalogue $catVersion, position AR calibrée ou point touché sur la carte.", style = MaterialTheme.typography.labelLarge)
    LsCatalogPicker(c, family) { if (firstSight != null) c.clearAimCue(); family = it }
    // Déjà implanté : liste sous les familles (toucher une ligne sélectionne l'objet sur la carte, la corbeille le supprime — « Annuler » le rétablit).
    val placed = SurveyPositions.current(c.state.collectAsState().value.events)
    Text("Déjà implanté (${placed.size})", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("session_releve_implantes"))
    if (placed.isEmpty()) Text("Rien d'implanté sur ce relevé", style = MaterialTheme.typography.bodySmall)
    placed.asReversed().forEachIndexed { i, sv ->
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("• ${c.lsItem(sv.kind)?.label ?: sv.kind}${sv.note?.let { " · $it" } ?: ""}",
                Modifier.weight(1f).clickable { onSelectPlaced(sv.id) }.padding(vertical = 8.dp).testTag("session_releve_implante_" + (i + 1)),
                color = if (sv.id == selectedPlaced) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
            TextButton({ c.editSurvey(sv.id, delete = true); if (selectedPlaced == sv.id) onSelectPlaced(null) }, modifier = Modifier.heightIn(min = 48.dp)) { Text("🗑") }
        }
    }
    DetailsForm(family, details)
    OutlinedTextField(note, { note = it }, label = { Text("Commentaire (facultatif)") }, modifier = Modifier.testTag("session_releve_commentaire_facultatif"))
    Row(verticalAlignment = Alignment.CenterVertically) { Checkbox(useMap, { if (!arBlocked) { if (firstSight != null) c.clearAimCue(); useMap = it } }, enabled = !arBlocked, modifier = Modifier.testTag("session_releve_checkbox")); Text("Position manuelle (point touché sur la carte)", style = MaterialTheme.typography.bodySmall) }
    if (arBlocked) Text("Position du téléphone perdue à la fermeture : relevé par point visé AR impossible. Touchez la carte, ou Calibrer (2 points).",
        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.testTag("session_releve_pose_ar_desactivee"))
}

/** Pose en série A → B (lot A8) : n objets identiques répartis entre deux points touchés sur la carte. Replié par défaut. */
@Composable
private fun SerialSection(c: SessionController, family: String?, details: Map<String, String>, pickedSite: Enu?, onPosed: () -> Unit) {
    var open by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    var a by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var b by remember { mutableStateOf<Pair<Double, Double>?>(null) }
    var byCount by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(true) }
    var countText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("5") }
    var spacingText by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("5") }
    var autoNumber by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(false) }
    // Deux appuis sur la carte : le premier devient A, le second B ; le point déjà touché à l'ouverture de la section est ignoré.
    val baseline = remember(open) { pickedSite }
    androidx.compose.runtime.LaunchedEffect(pickedSite, open) {
        val p = pickedSite ?: return@LaunchedEffect
        if (!open || p == baseline) return@LaunchedEffect
        val xy = p.e to p.n
        if (a == null) a = xy else if (b == null && xy != a) b = xy
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).clickable { open = !open }.testTag("session_serie_entete"), verticalAlignment = Alignment.CenterVertically) {
        Text("Pose en série, de A à B", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
        Text(if (open) "▴" else "▾")
    }
    if (!open) return
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Plusieurs objets identiques répartis sur une ligne : une rue, une file.", style = MaterialTheme.typography.bodySmall)
        Text(if (family == null) "Choisissez d'abord un type dans la liste du catalogue." else "Type : ${c.lsItem(family)?.label ?: family}",
            style = MaterialTheme.typography.bodySmall, color = if (family == null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.testTag("session_serie_type"))
        for (which in listOf("A", "B")) {
            val cur = if (which == "A") a else b
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.heightIn(min = 48.dp)) {
                Text(if (cur != null) "Point $which posé" else if (which == "A") "Touchez le point A sur la carte" else "Puis le point B", Modifier.weight(1f).testTag("session_serie_point_" + which.lowercase()))
                if (cur != null) OutlinedButton({ if (which == "A") a = null else b = null }, modifier = Modifier.heightIn(min = 48.dp).testTag("session_serie_refaire_" + which.lowercase())) { Text("Refaire $which") }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (byCount) Button({}, Modifier.weight(1f).heightIn(min = 48.dp).testTag("session_serie_mode_nombre")) { Text("Nombre d'objets") }
            else OutlinedButton({ byCount = true }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("session_serie_mode_nombre")) { Text("Nombre d'objets") }
            if (!byCount) Button({}, Modifier.weight(1f).heightIn(min = 48.dp).testTag("session_serie_mode_ecart")) { Text("Écart entre objets") }
            else OutlinedButton({ byCount = false }, Modifier.weight(1f).heightIn(min = 48.dp).testTag("session_serie_mode_ecart")) { Text("Écart entre objets") }
        }
        if (byCount) OutlinedTextField(countText, { countText = it.filter(Char::isDigit).take(4) }, label = { Text("Nombre d'objets (2 à 200)") },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Number),
            modifier = Modifier.fillMaxWidth().testTag("session_serie_nombre"), singleLine = true)
        else OutlinedTextField(spacingText, { spacingText = it.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }.take(7) }, label = { Text("Écart entre objets (m, 0,3 minimum)") },
            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("session_serie_ecart"), singleLine = true)
        val pa = a; val pb = b
        val result = if (pa != null && pb != null) {
            if (byCount) app.lumisite.core.survey.SerialPlacement.byCount(pa, pb, countText.toIntOrNull() ?: 0)
            else app.lumisite.core.survey.SerialPlacement.bySpacing(pa, pb, spacingText.replace(',', '.').toDoubleOrNull() ?: Double.NaN)
        } else null
        val points = (result as? app.lumisite.core.survey.SerialPlacement.Result.Ok)?.points
        if (result is app.lumisite.core.survey.SerialPlacement.Result.Refused)
            Text(app.lumisite.core.survey.SerialTexts.refusal(result.reason), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.testTag("session_serie_refus"))
        if (points != null && pa != null && pb != null) {
            val dist = kotlin.math.hypot(pb.first - pa.first, pb.second - pa.second)
            val (title, detail) = if (byCount) app.lumisite.core.survey.SerialTexts.summaryByCount(points.size, dist)
                else app.lumisite.core.survey.SerialTexts.summaryBySpacing(points.size, dist, spacingText.replace(',', '.').toDouble())
            val prim = MaterialTheme.colorScheme.primary
            androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(56.dp).testTag("session_serie_trace")) {
                val y = size.height / 2; val x0 = 18.dp.toPx(); val x1 = size.width - 18.dp.toPx()
                drawLine(Color.Gray, androidx.compose.ui.geometry.Offset(x0, y), androidx.compose.ui.geometry.Offset(x1, y), 3f)
                points.forEachIndexed { i, q ->
                    val t = if (dist > 0.0) (kotlin.math.hypot(q.first - pa.first, q.second - pa.second) / dist).toFloat().coerceIn(0f, 1f) else 0f
                    val end = i == 0 || (i == points.lastIndex && kotlin.math.abs(t - 1f) < 1e-3f)
                    drawCircle(if (end) Color(0xFFE8A400) else prim, if (end) 9.dp.toPx() else 6.dp.toPx(), androidx.compose.ui.geometry.Offset(x0 + (x1 - x0) * t, y))
                }
            }
            Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(8.dp).testTag("session_serie_apercu")) {
                Text(title, style = MaterialTheme.typography.labelLarge); Text(detail, style = MaterialTheme.typography.bodySmall)
            }
        }
        val preview = app.lumisite.core.survey.PointNumbers.next(c.existingPointNumbers()).let { first ->
            val l = mutableListOf(first); repeat(2) { l += app.lumisite.core.survey.PointNumbers.next(c.existingPointNumbers() + l) }; l.joinToString(", ") + "…"
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(autoNumber, { autoNumber = it }, modifier = Modifier.testTag("session_serie_numeroter"))
            Text("Numéroter automatiquement ($preview)", style = MaterialTheme.typography.bodySmall)
        }
        Button(enabled = family != null && points != null, onClick = {
            val fam = family ?: return@Button
            val pts = points ?: return@Button
            val det = try { Details.build(details) } catch (e: IllegalArgumentException) { c.notify(e.message ?: "Détail invalide"); return@Button }
            val drafts = app.lumisite.core.survey.SerialPlacement.drafts(pts, det, if (autoNumber) c.existingPointNumbers() else null)
            if (c.surveySeries(fam, drafts)) { a = null; b = null; onPosed() }
        }, modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("session_serie_poser")) {
            Text(app.lumisite.core.survey.SerialTexts.postButton(points?.size ?: 0).let { if (points == null) "Poser les objets" else it })
        }
        Text("Une seule demande de photo, après le dernier objet.", style = MaterialTheme.typography.bodySmall)
    }
}

@Composable
private fun SelectedSurveyPanel(c: SessionController, r: SurveyPositions.Resolved, picked: LatLon?, moving: Boolean, moveTarget: Enu?, onMove: (Boolean) -> Unit, onReselect: (String) -> Unit, onDone: () -> Unit) {
    var note by remember(r.event.id) { mutableStateOf(r.event.note ?: "") }
    var changeFamily by remember(r.event.id) { mutableStateOf(false) }
    // Not keyed on the record id: each edit (offset, photo) supersedes the record and must keep the details open.
    var details by rememberSaveable { mutableStateOf(false) }
    val site = r.site
    Column(Modifier.fillMaxWidth().background(Color(0x22FF8C00)).padding(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Relevé sélectionné : ${c.lsItem(r.event.kind)?.let { app.lumisite.core.catalog.LsText.shortLabel(it.label, it.famille) } ?: r.event.kind}" + (if (r.event.attachments.isNotEmpty()) " · Photos et sons (${r.event.attachments.size})" else ""),
                Modifier.weight(1f), style = MaterialTheme.typography.labelLarge)
            OutlinedButton({ c.editSurvey(r.event.id, delete = true); onDone() }, modifier = Modifier.heightIn(min = 48.dp).testTag("session_objet_supprimer")) { Text("🗑", color = Color.Red) }
        }
        (if (moving) moveTarget ?: site else site)?.let { Text("E %.2f, N %.2f m".format(it.e, it.n), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_objet_coordonnees")) }
        if (moving) {
            Text("Glissez le symbole avec un doigt (deux doigts : déplacer la carte), puis validez.", style = MaterialTheme.typography.bodySmall)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Button(enabled = moveTarget != null, onClick = { moveTarget?.let { c.editSurvey(r.event.id, moveTo = it) }?.let(onReselect); onMove(false) }, modifier = Modifier.testTag("session_objet_valider_le_deplacement")) { Text("Valider le déplacement") }
                OutlinedButton({ onMove(false) }, modifier = Modifier.testTag("session_objet_annuler_le_deplacement")) { Text("Annuler") }
            }
            return@Column
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            if (site != null) Button({ onMove(true) }, modifier = Modifier.testTag("session_objet_deplacer")) { Text("Déplacer") }
            OutlinedButton({ details = !details }, modifier = Modifier.testTag("session_objet_details")) { Text(if (details) "Détails ▾" else "Détails ▸") }
            OutlinedButton({ onDone() }, modifier = Modifier.testTag("session_objet_fermer")) { Text("Fermer") }
        }
        if (!details) return@Column
        AttachmentButtons(c, r.event.id, r.event.attachments, onReselect)
        if (site != null) NudgeCross(site) { moved -> c.editSurvey(r.event.id, moveTo = moved)?.let(onReselect) }
        OutlinedButton(enabled = picked != null, onClick = { picked?.let { c.editSurvey(r.event.id, moveTo = c.ltp.toEnu(it).let { e -> Enu(e.e, e.n, site?.u ?: 0.0) }); onDone() } }, modifier = Modifier.testTag("session_objet_deplacer_au_point_touche_sur")) {
            Text("Déplacer au point touché sur la carte")
        }
        OutlinedTextField(note, { note = it }, label = { Text("Commentaire") }, modifier = Modifier.testTag("session_objet_commentaire"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Button({ c.editSurvey(r.event.id, note = note); onDone() }, modifier = Modifier.testTag("session_objet_enregistrer")) { Text("Enregistrer") }
            OutlinedButton({ changeFamily = !changeFamily }, modifier = Modifier.testTag("session_objet_changer_de_famille")) { Text("Changer de famille") }
        }
        Text("Famille et type actuels : " + app.lumisite.core.survey.SurveyEdits.familyPath(c.lsItem(r.event.kind), r.event.kind, c.catalog.find(r.event.kind)),
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_objet_famille_actuelle"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Corbeille déjà en tête du panneau (session_objet_supprimer).
        }
        if (changeFamily) LsCatalogPicker(c, r.event.kind) { c.editSurvey(r.event.id, familyId = it); onDone() }
    }
}

/** A4: « Ajuster la position (10 cm / 50 cm) » — ↑ = +N, → = +E, by the chosen step. */
@Composable
private fun NudgeCross(site: Enu, onMove: (Enu) -> Unit) {
    var step by remember { mutableStateOf(0.1) }
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Ajuster la position (10 cm / 50 cm)", style = MaterialTheme.typography.labelLarge)
            FilterChip(step == 0.1, { step = 0.1 }, { Text("10 cm") }, modifier = Modifier.testTag("session_objet_pas_10"))
            FilterChip(step == 0.5, { step = 0.5 }, { Text("50 cm") }, modifier = Modifier.testTag("session_objet_pas_50"))
        }
        OutlinedButton({ onMove(site.copy(n = site.n + step)) }, modifier = Modifier.testTag("session_objet_haut")) { Text("↑") }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton({ onMove(site.copy(e = site.e - step)) }, modifier = Modifier.testTag("session_objet_gauche")) { Text("←") }
            Text("E %.2f\nN %.2f".format(site.e, site.n), style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_objet_decalage_valeur"))
            OutlinedButton({ onMove(site.copy(e = site.e + step)) }, modifier = Modifier.testTag("session_objet_droite")) { Text("→") }
        }
        OutlinedButton({ onMove(site.copy(n = site.n - step)) }, modifier = Modifier.testTag("session_objet_bas")) { Text("↓") }
    }
}

@Composable
private fun SyncPanel(activity: Activity, c: SessionController) {
    val scope = rememberCoroutineScope()
    // build 199 point 1e: Session > Synchro reads the same NearbyMesh.state as Accueil > Sync.
    val mesh by NearbyMesh.state.collectAsState()
    val meshNow = rememberMeshNowNs()
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            result = withContext(Dispatchers.IO) {
                try {
                    val tmp = File(activity.cacheDir, "import.zip")
                    activity.contentResolver.openInputStream(uri)!!.use { i -> tmp.outputStream().use { i.copyTo(it) } }
                    val other = SessionImporter.load(tmp)
                    val est = SyncEstimator.estimate(
                        DeviceSyncLog(c.deviceId(), c.timeBaseId(), c.syncEvents()),
                        DeviceSyncLog(other.manifest.session.device.id, other.manifest.session.timeBases.first().id, other.syncEvents),
                    )
                    "Export relu : ${other.manifest.session.device.model}, ${other.poses.size} poses, problèmes : ${other.problems.ifEmpty { listOf("aucun") }}\n" +
                        (if (app.lumisite.core.sync.SyncReciprocity.mutual(c.syncEvents(), other.syncEvents)) "Calé avec cet appareil : chacun a entendu le chirp de l'autre.\n"
                         else "Non calé avec cet appareil : l'échange n'est pas réciproque (un des deux n'a pas entendu l'autre).\n") +
                        (est?.let { "Écart d'horloge monotone (cet appareil − autre) : moyenne %.1f ms, dispersion %.1f ms sur %d événement(s)%s.\n%s".format(
                            it.meanOffsetNs / 1e6, it.spreadNs / 1e6, it.sharedCodes, it.driftPpm?.let { d -> ", dérive %.1f ppm".format(d) } ?: "", it.caveats.joinToString("\n")) }
                            ?: "Aucun code de synchro commun.")
                } catch (e: Exception) { "Import impossible : ${e.message}" }
            }
        }
    }
    var label by remember { mutableStateOf("S" + java.text.SimpleDateFormat("HHmm", java.util.Locale.ROOT).format(java.util.Date())) }
    var secours by remember { mutableStateOf(false) }
    var cale by remember { mutableStateOf<Int?>(null) }
    // Terrain 01/12 : reprendre dans la visite le top lancé depuis l'Accueil juste avant (sinon il fallait le refaire).
    LaunchedEffect(mesh.master?.allSynced, mesh.roundBusy, busy) {
        if (!mesh.roundBusy && !busy) c.adoptMeshRound()?.let { (n, ageMin) ->
            cale = n
            result = "Top de l'Accueil (il y a $ageMin min) enregistré dans cette visite : ${(n - 1).coerceAtLeast(0)} autre(s) appareil(s) entendu(s)."
        }
    }
    Button(enabled = !busy, onClick = {
        if (ContextCompat.checkSelfPermission(activity, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { micLauncher.launch(Manifest.permission.RECORD_AUDIO); return@Button }
        busy = true; cale = null; result = "Écoute et émission en cours…"
        scope.launch {
            result = withContext(Dispatchers.IO) {
                try {
                    val prefs = activity.getSharedPreferences("lumisite_sync", android.content.Context.MODE_PRIVATE)
                    val counter = (prefs.getInt("counter", 0) + 1) and 0xFF
                    prefs.edit().putInt("counter", counter).apply()
                    val wav = File(c.sessionDir(), "sync_${label}_${System.currentTimeMillis()}.wav")
                    // v176d: with Accueil > Sync running as master, every slave is asked over Nearby to listen and emit too.
                    val r = if (app.lumisite.android.sync.NearbyMesh.masterActive) app.lumisite.android.sync.NearbyMesh.masterRound(activity, counter, wav)
                        .also { c.markRoundAdopted(app.lumisite.android.sync.NearbyMesh.lastRound?.id) }
                        else AudioSync.round(AudioSync.WINDOW_MS, kotlin.random.Random.nextInt(AudioSync.EMIT_MIN_MS, AudioSync.EMIT_MAX_MS),
                        c.ownSyncId(), counter, wav, AudioSync.unprocessedSupported(activity))
                    val n = c.syncRound(label, r, counter); cale = n
                    val phases = r.phasesMs.entries.joinToString(" · ") { "${it.key} ${it.value} ms" }
                    app.lumisite.android.data.DiagLog.i("SYNCHRO", "Durées : $phases")
                    "${r.heard.size} chirp(s) entendu(s), ${r.heard.count { it.frameOk }} identifié(s)." + if (n < 2) " Aucun autre appareil entendu : rapprochez les appareils, vérifiez le micro, ou utilisez le top manuel (Secours)." else " Calage confirmé seulement si l'autre appareil m'a aussi entendu : vérifiez en important son export." + "\nDurées : $phases"
                } catch (e: Exception) { "Échec audio : ${e.message}. Utilisez le top manuel (Secours)." }
            }
            busy = false
            if ((cale ?: 0) < 2) secours = true
        }
    }, modifier = Modifier.testTag("session_synchro_synchroniser")) {
        Text(if (mesh.running && mesh.role == SyncRole2.SAISIE_MAITRE) "Lancer un top de synchro (${mesh.master?.connected ?: 0} esclave(s))" else "Synchroniser")
    }
    // Locally only "heard" is known; "Calé" needs the other journal (SyncReciprocity, shown after import).
    cale?.let { n -> Text(if (n >= 2) "Entendu (${n - 1} autre(s)), à confirmer" else "Non calé", color = if (n >= 2) Color(0xFFE65100) else MaterialTheme.colorScheme.error, style = MaterialTheme.typography.titleMedium) }
    result?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
    NearbyMeshSection(activity, mesh, meshNow, c)
    Text("Synchronisation : touchez « Synchroniser » sur tous les appareils à quelques secondes d'intervalle. Chacun écoute ${AudioSync.WINDOW_MS / 1000} s et émet son chirp (2–6 kHz, 60 ms) suivi de son identifiant.", style = MaterialTheme.typography.labelLarge)
    Text("L'enregistrement audio (WAV) est toujours gardé dans le dossier de la session.", style = MaterialTheme.typography.bodySmall)
    OutlinedTextField(label, { label = it.uppercase().take(12) }, label = { Text("Code de synchro (généré, facultatif)") }, singleLine = true, modifier = Modifier.testTag("session_synchro_code_de_synchro_genere_facultati"))
    TextButton({ secours = !secours }, modifier = Modifier.testTag("session_synchro_code_du_top_manuel_meme")) { Text(if (secours) "Masquer le secours" else "Secours…") }
    if (secours) {
        OutlinedTextField(code, { code = it.uppercase().take(12) }, label = { Text("Code du top manuel (même code partout)") }, singleLine = true, modifier = Modifier.testTag("session_synchro_code_du_top_manuel_meme_2"))
        OutlinedButton(enabled = code.isNotBlank(), onClick = { c.syncManual(code) }, modifier = Modifier.testTag("session_synchro_top_manuel_appuyer_au_signal")) { Text("TOP manuel (appuyer au signal)") }
    }
    // v176d D6: « Estimer l'écart avec l'export d'un autre appareil » removed from the field screen (desktop post-processing).
    val st by c.state.collectAsState()
    Text("Événements de synchro : " + st.events.filterIsInstance<SyncEvent>().joinToString { "${it.syncCode}/${it.method}" }.ifEmpty { "aucun" }, style = MaterialTheme.typography.bodySmall)
}

/**
 * build 199 point 1e : la synchro Nearby (même état qu'Accueil > Sync) — rôle, bandeau de connexion,
 * esclaves, journal — visible depuis l'onglet Session > Synchro, avec démarrage du rôle maître ici.
 */
@Composable
private fun NearbyMeshSection(activity: Activity, mesh: NearbyMesh.UiState, nowNs: Long, c: SessionController) {
    val permsLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
        NearbyMesh.start(activity, SyncRole2.SAISIE_MAITRE, c.site.id, c.sessionId)
        NearbyMesh.bindToVisit(c.site.id, c.sessionId, c.site.name, c::shareMessages)
    }
    Text("Synchro entre téléphones (réseau local)", style = MaterialTheme.typography.titleSmall)
    // 03/12 : en attente d'un maître (esclave par défaut), ce téléphone peut devenir maître d'un toucher.
    val waiting = mesh.running && mesh.role == SyncRole2.CAPTATION_ESCLAVE && mesh.slaveMasterName == null
    if (!mesh.running || waiting) {
        Text(if (waiting) "En attente d'un maître. Pour diriger le relevé depuis ce téléphone :" else "Aucun rôle actif sur ce téléphone.", style = MaterialTheme.typography.bodySmall)
        Button(modifier = Modifier.testTag("session_synchro_demarrer_maitre"), onClick = {
            if (nearbyPermissionsGranted(activity)) {
                NearbyMesh.start(activity, SyncRole2.SAISIE_MAITRE, c.site.id, c.sessionId)
                NearbyMesh.bindToVisit(c.site.id, c.sessionId, c.site.name, c::shareMessages)
            } else permsLauncher.launch(nearbyPermissions(activity))
        }) { Text("Démarrer la synchro maître") }
        return
    }
    Text("Rôle : " + if (mesh.role == SyncRole2.SAISIE_MAITRE) "Saisie (maître)" else "Captation-synchro (esclave)",
        style = MaterialTheme.typography.titleMedium, modifier = Modifier.testTag("session_synchro_etat"))
    SynchroBanner(mesh, nowNs)
    if (mesh.role == SyncRole2.SAISIE_MAITRE) {
        val ages = mesh.peers.map { if (it.lastHeardNs > 0) ((nowNs - it.lastHeardNs) / 1_000_000_000).coerceAtLeast(0) else null }
        Text("Ping : " + if (ages.any { it != null }) ages.mapIndexed { i, a -> (mesh.peers[i].name) + " " + (a?.let { "${it}s" } ?: "—") }.joinToString(" · ") else "aucun reçu",
            style = MaterialTheme.typography.titleSmall, modifier = Modifier.testTag("session_synchro_ping"))
        mesh.peers.forEachIndexed { i, p -> SynchroPeerCard(p, i, nowNs) }
    }
    else Text("Maître : " + (mesh.slaveMasterName ?: "recherche…") + " · capture ${mesh.slaveCapture.label}", style = MaterialTheme.typography.bodySmall)
    SynchroJournal(mesh.log, "session_synchro_journal")
    if (mesh.role == SyncRole2.CAPTATION_ESCLAVE) Text("Les données de captation sont enregistrées localement sur cet appareil.", style = MaterialTheme.typography.bodySmall)
    OutlinedButton({ NearbyMesh.stop() }, modifier = Modifier.testTag("session_synchro_arreter")) { Text("Arrêter la synchro") }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun ExportPanel(activity: Activity, repo: Repository, c: SessionController) {
    val scope = rememberCoroutineScope()
    val resultView = remember { androidx.compose.foundation.relocation.BringIntoViewRequester() }
    // D14: the export runs in WorkManager (ExportWorker); this panel only shows its state, polled from WorkManager.
    var pressed by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<androidx.work.WorkInfo?>(null) }
    var err by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(c.sessionId) {
        while (true) { info = withContext(Dispatchers.IO) { ExportWorker.latest(activity, c.sessionId) }; kotlinx.coroutines.delay(300) }
    }
    val running = info?.state?.isFinished == false
    val done = info?.state == androidx.work.WorkInfo.State.SUCCEEDED
    val failed = info?.state == androidx.work.WorkInfo.State.FAILED

    fun localUri(zip: File) = FileProvider.getUriForFile(activity, activity.packageName + ".files", zip)
    fun share(zip: File) {
        activity.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("application/zip").putExtra(Intent.EXTRA_STREAM, localUri(zip)).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION), "Partager l'export"))
    }
    fun open(zip: File, publicUri: android.net.Uri?) {
        val uri = publicUri?.takeIf { it.scheme == "content" } ?: localUri(zip)
        try { activity.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/zip").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)) }
        catch (e: android.content.ActivityNotFoundException) { err = "Aucune appli ne sait ouvrir un ZIP sur ce téléphone : utilisez « Partager »."; DiagLog.e("EXPORT", "Ouvrir : aucune appli pour application/zip", e) }
    }

    Text("Export en arrière-plan (reprenable s'il est interrompu) : un seul fichier ZIP (releves.geojson avec les repères de calibrage, session.json, raw/ avec l'IMU en raw/imu.csv.gz, derived/, media/, LISEZMOI.txt), vérifié (tailles et SHA-256), puis copié dans Documents/LumiSite/<site>/<session>/exports/.", style = MaterialTheme.typography.labelLarge)
    Button(modifier = Modifier.testTag("session_export_exporter_la_session"), enabled = !running && !pressed, onClick = {
        pressed = true; err = null
        val endingSynchro = NearbyMesh.finishVisit(c.sessionId)
        DiagLog.i("EXPORT", "Début de l'export de la session ${c.sessionId}"); DiagLog.memory("avant export")
        scope.launch {
            try {
                endingSynchro?.join()
                // Closes the open segments so the snapshot contains everything recorded until now.
                withContext(Dispatchers.IO) { c.mirrorNow() }
                ExportWorker.enqueue(activity, c.site.id, c.sessionId)
            } catch (e: Throwable) {
                err = "Échec du lancement de l'export : ${e.message ?: e}. L'erreur est écrite dans Réglages > Journal."
                DiagLog.e("EXPORT", "Lancement de l'export de ${c.sessionId}", e)
            }
            // Keeps "Préparation…" until WorkManager reports the work (no gap between the press and the bar).
            while (ExportWorker.latest(activity, c.sessionId)?.state?.isFinished != false && ExportWorker.live.containsKey(c.sessionId)) kotlinx.coroutines.delay(100)
            pressed = false
        }
    }) { Text(if (running || pressed) "Export…" else "Exporter la session") }
    // The bar stays after the end (« Terminé 100 % »): a short export is never invisible.
    if (pressed || running || done) {
        val pr = info?.progress
        val rawPct = pr?.getInt(ExportWorker.KEY_PCT, 0) ?: 0
        val pct = if (done && !pressed) 100 else rawPct.coerceAtMost(99)
        val step = if (done && !pressed) ResumableExport.Step.TERMINE.label else pr?.getString(ExportWorker.KEY_STEP) ?: ResumableExport.Step.PREPARATION.label
        val detail = pr?.getString(ExportWorker.KEY_DETAIL)
        LinearProgressIndicator(progress = { pct / 100f }, modifier = Modifier.fillMaxWidth().testTag("session_export_progression"))
        Text("$step… $pct %" + (detail?.takeIf { it != step && !it.startsWith(step) }?.let { " · $it" } ?: ""), style = MaterialTheme.typography.bodySmall,
            modifier = Modifier.testTag("session_export_etape"))
        if (!done || pressed) Text("Vous pouvez terminer la session : l'export continue en arrière-plan (le système peut le différer ; il reprend où il s'est arrêté).", style = MaterialTheme.typography.bodySmall)
    }
    err?.let { Text(it, color = Color.Red, modifier = Modifier.testTag("session_export_erreur")) }
    if (failed && !pressed) Text("Échec de l'export : ${info?.outputData?.getString(ExportWorker.KEY_ERROR) ?: "voir Réglages > Journal"}. Un nouvel appui reprend où il s'est arrêté.",
        color = Color.Red, modifier = Modifier.testTag("session_export_erreur"))
    if (done && !pressed) info?.outputData?.let { o ->
        val zip = File(o.getString(ExportWorker.KEY_ZIP) ?: return@let)
        val publicPath = o.getString(ExportWorker.KEY_PUBLIC)
        val problems = o.getString(ExportWorker.KEY_PROBLEMS).orEmpty()
        LaunchedEffect(zip.path) { resultView.bringIntoView() }
        Text("Exporté dans ${publicPath ?: zip.path}", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.testTag("session_export_resultat"))
        if (publicPath == null) Text("Copie dans Documents/LumiSite impossible : le ZIP reste dans l'appli, utilisez « Partager ». Détail dans Réglages > Journal.", color = Color.Red)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.bringIntoViewRequester(resultView)) {
            Button(onClick = { open(zip, o.getString(ExportWorker.KEY_URI)?.let(android.net.Uri::parse)) }, modifier = Modifier.testTag("session_export_ouvrir")) { Text("Ouvrir") }
            OutlinedButton(onClick = { share(zip) }, modifier = Modifier.testTag("session_export_partager")) { Text("Partager") }
        }
        Text("Un seul fichier ZIP — Fichier : ${zip.name} (${zip.length() / 1024} Ko), ${o.getInt(ExportWorker.KEY_FILES, 0)} fichiers\nVérification : ${problems.ifEmpty { "OK, tailles et empreintes SHA-256 vérifiées" }}",
            style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_export_zip"))
        o.getString(ExportWorker.KEY_MEDIA)?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_export_medias")) }
    }
}
