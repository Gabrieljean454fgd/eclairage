package app.lumisite.android.ui

import android.Manifest
import androidx.compose.foundation.background
import androidx.compose.ui.platform.testTag
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaRecorder
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import app.lumisite.android.SessionController
import app.lumisite.core.geo.Enu
import app.lumisite.core.model.ReferencePoint
import app.lumisite.core.model.ShapeEvent
import app.lumisite.core.model.ShapeStyle
import app.lumisite.core.survey.Details
import app.lumisite.core.survey.Shapes
import app.lumisite.core.survey.Sketch
import java.io.File
import kotlin.math.hypot

/**
 * Annotation toolbar (fiche F). Material icons (Apache-2.0) + French word; no Xodo/PDFTron resource is used.
 * v176f F1: creation tools only (the map pans with two fingers, « Se déplacer » was removed); the edit
 * actions are in the horizontal bar shown when an object is selected. [tag] is the testTag of the button.
 */
enum class Tool(val icon: ImageVector, val label: String, val tag: String) {
    PLACE(Icons.Default.Place, "Poser un symbole", "session_annoter_poser_symbole"),
    SHAPE(ToolIcons.Rectangle, "Forme", "session_annoter_shape"),
    LINE(ToolIcons.Line, "Ligne", "session_annoter_line"),
    POLYGON(ToolIcons.Polygon, "Polygone", "session_annoter_polygon"),
    ANNOTATION(Icons.Default.Warning, "Annotation", "session_annoter_annotation"),
    COMMENT(ToolIcons.Comment, "Commentaire", "session_annoter_comment"),
    SELECT(ToolIcons.Select, "Sélection", "session_annoter_select"),
}

val NAMED_COLORS = linkedMapOf(
    "noir" to 0xFF000000.toInt(), "rouge" to 0xFFD32F2F.toInt(), "orange" to 0xFFF57C00.toInt(),
    "jaune" to 0xFFFBC02D.toInt(), "vert" to 0xFF388E3C.toInt(), "bleu" to 0xFF1976D2.toInt(),
)

private data class Preset(val name: String, val stroke: String, val fill: String?, val width: Float, val opacity: Float = 1f)
private val PRESETS = listOf(Preset("Défaut", "rouge", null, 3f), Preset("Câble", "orange", null, 2f), Preset("Zone", "bleu", "bleu", 2f, 0.4f))

/** Single active state: the current tool and the points of the shape being drawn. */
class DrawState {
    /** Sub-panel under the edit bar for the selected object (« Modifier » / « Déplacer »). */
    enum class EditPanel { EDIT, MOVE }

    var tool by mutableStateOf(Tool.SELECT)
    val pts = mutableStateListOf<Enu>()

    /** Polygon guidance, shown over the map (the tool panel below may be scrolled out of view in portrait). */
    fun polygonHint(): String? = if (tool != Tool.POLYGON) null
        else if (polyPreset != null) (if (pts.isEmpty()) "Touchez le centre de la forme." else "Touchez le bord pour la taille (ou le centre à nouveau : taille choisie).")
        else if (pts.size < 3) "${pts.size} sommet(s). Un doigt pose un sommet (l'aperçu suit le doigt), deux doigts déplacent la carte."
        else "${pts.size} sommets. Touchez « Fin » (ou à nouveau le dernier sommet) pour fermer."
    var shapeKind by mutableStateOf("rectangle")
    /** Annotation qui vient d'être posée : sa saisie de texte s'ouvre. */
    var askText by mutableStateOf<String?>(null)
    var arrow by mutableStateOf(false)
    var freehand by mutableStateOf(false)
    var zone by mutableStateOf(false)
    /** Forme toute prête du polygone (triangle, carre, losange, hexagone, etoile) ; null = polygone libre sommet par sommet. */
    var polyPreset by mutableStateOf<String?>(null)
    var presetSizeM by mutableStateOf(2.0)
    var annotationType by mutableStateOf(Details.ANNOTATIONS[0])
    var label by mutableStateOf("")
    var comment by mutableStateOf("")
    var stroke by mutableStateOf("rouge")
    var fill by mutableStateOf<String?>(null)
    var width by mutableStateOf(3f)
    var opacity by mutableStateOf(1f)
    var recent by mutableStateOf<String?>(null)
    var family by mutableStateOf<String?>(null)
    var selected by mutableStateOf<String?>(null)
    /** Sub-panel opened from the edit bar (null = the bar alone is shown). */
    var editPanel by mutableStateOf<EditPanel?>(null)
    var pendingSwitch by mutableStateOf<Tool?>(null)
    /** Relevé qui vient d'être posé (outil Poser) : proposition de photo si « Photo après pose » est actif. */
    var photoFor by mutableStateOf<String?>(null)
    /** Finger position while drawing (elastic preview), null when no finger is down. */
    var hover by mutableStateOf<Enu?>(null)
    /** Touch tolerance in metres at the current zoom (Sketch.toleranceM). */
    var tolM = 0.5

    /** Selecting (or clearing) an object closes the edit sub-panel: the bar alone is shown first. */
    fun select(id: String?) { selected = id; editPanel = null }

    fun style() = ShapeStyle(stroke, fill, width, opacity)
    fun consumesTap() = tool in setOf(Tool.PLACE, Tool.SHAPE, Tool.LINE, Tool.POLYGON, Tool.ANNOTATION, Tool.SELECT)
    /** Drawing tools: one finger draws, two fingers move the map (stage 2.1). SELECT keeps taps on map objects. */
    fun capturesFinger() = tool in setOf(Tool.PLACE, Tool.SHAPE, Tool.LINE, Tool.POLYGON, Tool.ANNOTATION)

    fun drawsFreehand() = tool == Tool.LINE && freehand

    fun trace(c: SessionController, phase: FingerPhase, p: Enu) {
        when (phase) {
            FingerPhase.DOWN -> { pts.clear(); pts.add(p) }
            FingerPhase.MOVE -> if (pts.size < 599 && pts.lastOrNull()?.let { Sketch.dist(it, p) >= (tolM / 8).coerceIn(0.02, 0.5) } == true) pts.add(p)
            FingerPhase.UP -> {
                val last = pts.lastOrNull() ?: return
                if (Sketch.dist(last, p) >= 0.02) pts.add(p)
                if (pts.size >= 2) commit(c, "shape", "polyline", pts.toList())
                pts.clear()
            }
            FingerPhase.CANCEL -> pts.clear()
        }
    }

    fun preview(): List<Enu> = when (tool) {
        Tool.POLYGON -> Sketch.polygonPreview(pts, hover)
        Tool.LINE -> Sketch.linePreview(pts, hover)
        Tool.SHAPE -> if (shapeKind == "rectangle") Sketch.rectanglePreview(pts.firstOrNull(), hover) else Sketch.linePreview(pts, hover)
        else -> emptyList()
    }

    /** Changing tool ends the current drawing, with confirmation if points are placed. */
    fun request(t: Tool) { if (pts.isNotEmpty() && t != tool) pendingSwitch = t else { tool = t; pts.clear() } }

    fun commit(c: SessionController, kind: String, type: String, points: List<Enu>, radius: Double? = null, annotation: String? = null) {
        val id = c.addShape(kind, type, points, radius, label.ifBlank { null }, comment.ifBlank { null }, annotation, style())
        if (id.isEmpty()) return // refused (e.g. self-intersecting zone): keep the drawing so it can be fixed
        select(id)
        if (annotation != null) askText = id
        recent = stroke; pts.clear(); label = ""; comment = ""
    }

    fun onTap(c: SessionController, p: Enu, photoAfter: Boolean = false, onObjectPlaced: (String) -> Unit = {}) {
        when (tool) {
            Tool.PLACE -> family?.let { f ->
                if (c.survey(f, null, ReferencePoint("Relevé", p, c.ltp.toLatLon(p), "MAP_TAP", uncertaintyM = null))) {
                    onObjectPlaced(c.lsItem(f)?.code ?: f)
                    if (photoAfter) photoFor = c.lastSurveyId
                }
            } ?: c.notify("Choisissez d'abord une famille.")
            Tool.SHAPE -> {
                pts.add(p)
                if (pts.size == 2) {
                    if (shapeKind == "rectangle") commit(c, "shape", "rectangle", pts.toList())
                    else commit(c, "shape", "circle", listOf(pts[0]), hypot(pts[1].e - pts[0].e, pts[1].n - pts[0].n))
                }
            }
            Tool.LINE -> pts.add(p)
            // Terrain 08/12 : 1er appui = centre, 2e = taille ; deux appuis au même endroit = taille choisie dans la liste.
            Tool.POLYGON -> if (polyPreset != null) {
                val center = pts.firstOrNull()
                if (center == null) pts.add(p) else {
                    val d = hypot(p.e - center.e, p.n - center.n)
                    commit(c, if (zone) "zone" else "shape", "polygon", Shapes.preset(polyPreset!!, center, if (d <= tolM) presetSizeM else 2 * d))
                }
            }
            else when (Sketch.polygonTap(pts, p, tolM)) {
                Sketch.PolygonTap.ADD -> pts.add(p)
                Sketch.PolygonTap.CLOSE -> commit(c, if (zone) "zone" else "shape", "polygon", pts.toList())
                Sketch.PolygonTap.IGNORE -> c.notify("Il faut au moins 3 sommets pour fermer le polygone.")
            }
            Tool.ANNOTATION -> commit(c, "annotation", "point", listOf(p), annotation = annotationType)
            Tool.SELECT -> select(Shapes.nearest(c.currentShapes(), p)?.id)
            else -> {}
        }
    }

    fun commitDefault(c: SessionController) {
        val p = pts.firstOrNull() ?: return
        if (shapeKind == "rectangle") commit(c, "shape", "rectangle", listOf(Enu(p.e - 1, p.n - 1, 0.0), Enu(p.e + 1, p.n + 1, 0.0)))
        else commit(c, "shape", "circle", listOf(p), 1.0)
    }
}

fun shapeLines(c: SessionController, shapes: List<ShapeEvent>, selected: String?): List<MapLine> = shapes.flatMap { s ->
    val color = if (s.id == selected) android.graphics.Color.rgb(255, 0, 255) else NAMED_COLORS[s.style.stroke] ?: android.graphics.Color.RED
    Shapes.outline(s).takeIf { it.size > 1 }?.zipWithNext()?.mapIndexed { i, (a, b) ->
        MapLine(c.ltp.toLatLon(a), c.ltp.toLatLon(b), color, if (i == 0) listOfNotNull(s.label, s.comment).joinToString(" · ").ifBlank { null } else null)
    }.orEmpty()
}

fun shapePoints(c: SessionController, shapes: List<ShapeEvent>, d: DrawState): List<MapPoint> =
    shapes.filter { Shapes.outline(it).size == 1 }.map { s ->
        MapPoint(c.ltp.toLatLon(s.points[0]), "✎ " + listOfNotNull(s.annotationType, s.label, s.comment).joinToString(" · "),
            if (s.id == d.selected) android.graphics.Color.rgb(255, 0, 255) else NAMED_COLORS[s.style.stroke] ?: android.graphics.Color.RED, "shape:${s.id}", note = true)
    } + if (d.drawsFreehand()) emptyList() else d.pts.mapIndexed { i, p -> MapPoint(c.ltp.toLatLon(p), "Point ${i + 1} du tracé", android.graphics.Color.DKGRAY) }

/** Outil principal de l'onglet Annoter : icône et mot, un quart de la largeur, au moins 64 dp de haut. */
@Composable
private fun BigTool(t: Tool, word: String, selected: Boolean, modifier: Modifier, tag: String = t.tag, onClick: () -> Unit) {
    Column(modifier.testTag(tag).heightIn(min = 64.dp).clip(RoundedCornerShape(10.dp))
        .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
        .clickable(onClick = onClick).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Icon(t.icon, contentDescription = t.label, modifier = Modifier.size(26.dp))
        Text(word, style = MaterialTheme.typography.labelLarge, maxLines = 1)
    }
}

/** Outil secondaire ou action : un mot, 48 dp de haut. */
@Composable
private fun SmallTool(word: String, tag: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(selected, onClick, { Text(word) }, modifier = Modifier.heightIn(min = 48.dp).testTag(tag))
}

/**
 * Onglet Annoter (refonte du 04/12, retour terrain de Serrabone) : quatre gros outils toujours visibles (Symbole, Ligne,
 * Polygone, Note), les autres en mots sur une seconde ligne, le texte et le style repliés, le type de symbole choisi gardé
 * (un appui sur la carte pose le suivant), et une corbeille sur chaque ligne de la liste des objets.
 * Retoucher l'outil actif revient à « Sélection » (un doigt déplace alors la carte).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DrawPanel(c: SessionController, d: DrawState, center: Enu?, selectedSurvey: String?, onSelectSurvey: (String?) -> Unit) {
    // Photo juste après une pose (« Photo après pose », activé par défaut) : le panneau ne montre que ça.
    d.photoFor?.let { id -> androidx.compose.runtime.key(id) { PhotoPrompt(c, id) { d.photoFor = null } }; return }
    val events = c.state.collectAsState().value.events
    val shapes = Shapes.current(events)
    val canRedo by c.canRedo.collectAsState()
    var more by rememberSaveable { mutableStateOf(false) }
    var pickType by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    // L'outil Symbole repart avec le dernier type posé (même d'une session précédente) : un appui sur la carte suffit.
    LaunchedEffect(Unit) { if (d.family == null) d.family = LsQuickStore.last(ctx)?.takeIf { c.lsItem(it) != null } }
    // Pendant le choix d'un type, la seconde ligne d'outils s'efface : le sélecteur a besoin de la place.
    val choosingType = d.tool == Tool.PLACE && (d.family == null || pickType)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        // Annoter ne connaît pas les symboles de relevé : dessin à main levée, ligne/flèche, formes, notes.
        listOf(Triple(Tool.LINE, "Tracé libre", true), Triple(Tool.LINE, "Ligne", false), Triple(Tool.POLYGON, "Formes", false), Triple(Tool.ANNOTATION, "Note", false)).forEach { (t, w, free) ->
            val on = d.tool == t && (t != Tool.LINE || d.freehand == free)
            BigTool(t, w, on, Modifier.weight(1f), t.tag + if (t == Tool.LINE && free) "_libre" else "") {
                d.editPanel = null
                if (on) d.request(Tool.SELECT) else { if (t == Tool.LINE) { if (d.pts.isEmpty()) d.freehand = free }; d.request(t) }
            }
        }
    }
    // Edition: only when an object is selected (touched on the map or in the list below).
    shapes.firstOrNull { it.id == d.selected }?.let { SelectedShapeBar(c, d, it) }
    d.pendingSwitch?.let { t ->
        AlertDialog(
            onDismissRequest = { d.pendingSwitch = null },
            confirmButton = { TextButton({ d.pts.clear(); d.tool = t; d.pendingSwitch = null }, modifier = Modifier.testTag("session_annoter_abandonner_le_trace")) { Text("Abandonner le tracé") } },
            dismissButton = { TextButton({ d.pendingSwitch = null }, modifier = Modifier.testTag("session_annoter_continuer_le_trace")) { Text("Continuer le tracé") } },
            title = { Text("Tracé en cours") }, text = { Text("${d.pts.size} point(s) posé(s) seront perdus.") },
        )
    }
    @Composable fun labels() {
        OutlinedTextField(d.label, { d.label = it }, label = { Text("Libellé (facultatif)") }, singleLine = true, modifier = Modifier.testTag("session_annoter_libelle_facultatif"))
        OutlinedTextField(d.comment, { d.comment = it }, label = { Text("Commentaire (facultatif)") }, modifier = Modifier.testTag("session_annoter_commentaire_facultatif"))
    }
    when (d.tool) {
        Tool.PLACE -> {
            val item = d.family?.let { c.lsItem(it) }
            if (d.family != null && !pickType) Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Touchez la carte pour poser : " + (item?.let { app.lumisite.core.catalog.LsText.shortLabel(it.label, it.famille) } ?: d.family),
                    Modifier.weight(1f).testTag("session_annoter_aide"), style = MaterialTheme.typography.bodyMedium)
                OutlinedButton({ pickType = true }, modifier = Modifier.heightIn(min = 48.dp).testTag("session_annoter_changer_type")) { Text("Changer") }
            } else {
                Text("Poser : choisissez un type, puis touchez la carte.", style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("session_annoter_aide"))
                LsCatalogPicker(c, d.family) { d.family = it; pickType = false }
            }
        }
        Tool.SHAPE -> {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(d.shapeKind == "rectangle", { d.shapeKind = "rectangle"; d.pts.clear() }, { Text("Rectangle") }, modifier = Modifier.testTag("session_annoter_rectangle"))
                FilterChip(d.shapeKind == "circle", { d.shapeKind = "circle"; d.pts.clear() }, { Text("Cercle") }, modifier = Modifier.testTag("session_annoter_cercle"))
                OutlinedButton(enabled = d.pts.size == 1, onClick = { d.commitDefault(c) }, modifier = Modifier.testTag("session_annoter_taille_par_defaut_2_m")) { Text("2 m par défaut") }
            }
            Text(if (d.shapeKind == "rectangle") "Touchez deux coins opposés." else "Touchez le centre, puis un point du bord.", style = MaterialTheme.typography.bodySmall)
        }
        Tool.LINE -> {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(d.freehand, { d.freehand = !d.freehand }, { Text("Tracé libre") }, enabled = d.pts.isEmpty(), modifier = Modifier.testTag("session_annoter_trace_libre"))
                if (!d.freehand) FilterChip(d.arrow, { d.arrow = !d.arrow }, { Text("Flèche") }, modifier = Modifier.testTag("session_annoter_fleche"))
                if (!d.freehand) Button(enabled = d.pts.size >= 2, onClick = { d.commit(c, "shape", if (d.arrow) "arrow" else if (d.pts.size == 2) "line" else "polyline", d.pts.toList()) }, modifier = Modifier.testTag("session_annoter_fin")) { Text("Fin") }
            }
            Text(if (d.freehand) "Dessinez d’un doigt. Relâchez pour enregistrer." else "${d.pts.size} point(s). Touchez les points successifs, puis « Fin ».", style = MaterialTheme.typography.bodySmall)
        }
        Tool.POLYGON -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(d.polyPreset == null, { d.polyPreset = null; d.pts.clear() }, { Text("Libre") }, modifier = Modifier.testTag("session_annoter_forme_libre"))
                listOf("triangle" to "Triangle", "carre" to "Carré", "losange" to "Losange", "hexagone" to "Hexagone", "etoile" to "Étoile").forEach { (k, w) ->
                    FilterChip(d.polyPreset == k, { d.polyPreset = k; d.pts.clear() }, { Text(w) }, modifier = Modifier.testTag("session_annoter_forme_$k"))
                }
            }
            if (d.polyPreset != null) Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Taille", style = MaterialTheme.typography.bodySmall)
                listOf(1.0, 2.0, 5.0, 10.0).forEach { m -> FilterChip(d.presetSizeM == m, { d.presetSizeM = m }, { Text("${m.toInt()} m") }) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                FilterChip(d.zone, { d.zone = !d.zone }, { Text("Zone") }, modifier = Modifier.testTag("session_annoter_zone"))
                // Terrain 08/12 : rien ne permettait de voir comment terminer une forme libre.
                if (d.polyPreset == null) Button(enabled = d.pts.size >= 3, onClick = { d.commit(c, if (d.zone) "zone" else "shape", "polygon", d.pts.toList()) },
                    modifier = Modifier.testTag("session_annoter_forme_fin")) { Text("Fin") }
            }
        }
        Tool.ANNOTATION -> {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Details.ANNOTATIONS.forEach { a -> FilterChip(d.annotationType == a, { d.annotationType = a }, { Text(a) }, modifier = Modifier.testTag("session_annoter_type_" + a.lowercase().replace(Regex("[^a-z0-9]+"), "_"))) }
            }
            Text("Touchez la carte pour poser « ${d.annotationType} ».", style = MaterialTheme.typography.bodySmall)
        }
        Tool.COMMENT -> {
            Text("Commentaire attaché au relevé sélectionné sur la carte, ou à la forme sélectionnée.", style = MaterialTheme.typography.bodySmall)
            OutlinedTextField(d.comment, { d.comment = it }, label = { Text("Commentaire") }, modifier = Modifier.testTag("session_annoter_commentaire"))
            Button(enabled = d.comment.isNotBlank() && (d.selected != null || selectedSurvey != null), onClick = {
                val sel = d.selected
                if (sel != null) d.selected = c.editShape(sel) { it.copy(comment = d.comment) } else selectedSurvey?.let { c.editSurvey(it, note = d.comment) }
                d.comment = ""
            }, modifier = Modifier.testTag("session_annoter_attacher_le_commentaire")) { Text("Attacher le commentaire") }
        }
        Tool.SELECT -> {
            val s = shapes.firstOrNull { it.id == d.selected }
            if (s == null) Text("Touchez un objet sur la carte ou dans la liste : son menu s'ouvre. Appui long sur la carte : ajouter ici.", style = MaterialTheme.typography.bodySmall)
            else when (d.editPanel) {
                DrawState.EditPanel.EDIT -> SelectedShape(c, d, s)
                DrawState.EditPanel.MOVE -> ShapeMover(c, d, s, center)
                null -> {} // the bar above carries the actions
            }
        }
    }
    if (d.tool in setOf(Tool.SHAPE, Tool.LINE, Tool.POLYGON, Tool.ANNOTATION)) {
        // Une note « Texte » sans texte n'a pas de sens : ses champs sont toujours là.
        val textNote = d.tool == Tool.ANNOTATION && d.annotationType == "Texte"
        TextButton({ more = !more }, modifier = Modifier.testTag("session_annoter_texte_et_style")) { Text(if (more) "Masquer le texte et le style" else "Texte et style…") }
        if (more || textNote) labels()
        if (more) StyleSheet(d)
    }
    // Outils secondaires sous les réglages de l'outil actif : ceux-ci restent visibles sans faire défiler le panneau.
    if (!choosingType) Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        SmallTool("↶ Annuler", "session_annoter_annuler", false) { if (d.pts.isEmpty()) c.undo() else d.pts.clear() }
        if (canRedo) SmallTool("↷ Refaire", "session_annoter_refaire", false) { c.redo() }
        listOf(Tool.SHAPE to "Forme", Tool.COMMENT to "Commentaire", Tool.SELECT to "Sélection").forEach { (t, w) ->
            SmallTool(w, t.tag, d.tool == t) { d.editPanel = null; d.request(t) }
        }
    }
    // La liste d'Annoter ne répertorie que les annotations : les objets de relevé sont dans l'onglet Relevé.
    Text("Annotations (${shapes.size})", style = MaterialTheme.typography.labelLarge)
    if (shapes.isEmpty()) Text("Aucune annotation sur ce relevé", style = MaterialTheme.typography.bodySmall)
    Column {
        shapes.forEachIndexed { i, sh ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("◇ ${sh.annotationType ?: sh.geometryType}${sh.label?.let { " · $it" } ?: ""}${sh.comment?.let { " · $it" } ?: ""}",
                    Modifier.weight(1f).clickable { d.select(sh.id); d.tool = Tool.SELECT; onSelectSurvey(null) }.padding(4.dp),
                    color = if (sh.id == d.selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                TextButton({ c.editShape(sh.id, delete = true); if (d.selected == sh.id) d.select(null) }, modifier = Modifier.heightIn(min = 48.dp).testTag("session_objets_forme_supprimer_" + (i + 1))) { Text("🗑") }
            }
        }
    }
}

/** One action of the edit bar: icon + short word, ≥ 48 dp touch target. */
@Composable
private fun BarItem(icon: ImageVector, label: String, tag: String, tint: Color? = null, onClick: () -> Unit) {
    OutlinedButton(onClick, modifier = Modifier.heightIn(min = 48.dp).testTag(tag),
        colors = tint?.let { ButtonDefaults.outlinedButtonColors(contentColor = it) } ?: ButtonDefaults.outlinedButtonColors()) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(icon, contentDescription = label, modifier = Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelSmall)
        }
    }
}

/**
 * Session > Annoter (v176f F1): touching an object opens this horizontal bar at once —
 * Supprimer, Modifier, Déplacer, Dupliquer, Fermer. Supprimer is a logical deletion: « Annuler » restores it.
 */
@Composable
private fun SelectedShapeBar(c: SessionController, d: DrawState, s: ShapeEvent) {
    Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).testTag("session_annoter_barre"),
        horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(s.annotationType ?: s.geometryType, style = MaterialTheme.typography.labelLarge)
        // request() keeps the « abandonner le tracé ? » confirmation when a drawing is in progress.
        BarItem(Icons.Default.Edit, "Modifier", "session_annoter_modifier") { d.editPanel = DrawState.EditPanel.EDIT; d.request(Tool.SELECT) }
        BarItem(ToolIcons.Move, "Déplacer", "session_annoter_deplacer") { d.editPanel = DrawState.EditPanel.MOVE; d.request(Tool.SELECT) }
        BarItem(Icons.Default.Delete, "Supprimer", "session_annoter_supprimer", MaterialTheme.colorScheme.error) {
            c.editShape(s.id, delete = true); d.select(null)
        }
        BarItem(ToolIcons.Copy, "Dupliquer", "session_annoter_dupliquer") { c.duplicateShape(s.id)?.let { d.selected = it } }
        BarItem(Icons.Default.Close, "Fermer", "session_annoter_fermer") { d.select(null) }
    }
}

/** « Modifier » : size, style and text of the selected shape (append-only edits). */
@Composable
private fun SelectedShape(c: SessionController, d: DrawState, s: ShapeEvent) {
    var label by remember(s.id) { mutableStateOf(s.label ?: "") }
    var comment by remember(s.id) { mutableStateOf(s.comment ?: "") }
    var showStyle by remember { mutableStateOf(false) }
    fun edit(f: (ShapeEvent) -> ShapeEvent) { c.editShape(s.id, change = f)?.let { d.selected = it } }
    Text("Modifier la forme : ${s.annotationType ?: s.geometryType}", style = MaterialTheme.typography.labelLarge)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        OutlinedButton({ edit { Shapes.scale(it, 1.25) } }, modifier = Modifier.testTag("session_annoter_forme_agrandir")) { Text("Agrandir") }
        OutlinedButton({ edit { Shapes.scale(it, 0.8) } }, modifier = Modifier.testTag("session_annoter_forme_reduire")) { Text("Réduire") }
    }
    TextButton({
        if (!showStyle) { d.stroke = s.style.stroke; d.fill = s.style.fill; d.width = s.style.widthDp; d.opacity = s.style.opacity }
        showStyle = !showStyle
    }) { Text(if (showStyle) "Masquer le style" else "Modifier le style") }
    if (showStyle) {
        StyleSheet(d)
        OutlinedButton({ edit { it.copy(style = d.style()) } }, modifier = Modifier.testTag("session_annoter_forme_appliquer_le_style")) { Text("Appliquer le style") }
    }
    OutlinedTextField(label, { label = it }, label = { Text("Libellé") }, singleLine = true, modifier = Modifier.testTag("session_annoter_forme_libelle"))
    OutlinedTextField(comment, { comment = it }, label = { Text("Commentaire") }, modifier = Modifier.testTag("session_annoter_forme_commentaire"))
    OutlinedButton({ edit { it.copy(label = label.ifBlank { null }, comment = comment.ifBlank { null }) } }, modifier = Modifier.testTag("session_annoter_forme_enregistrer_le_texte")) { Text("Enregistrer le texte") }
}

/** « Déplacer » : 10 cm / 50 cm nudges on the site axes, or recentre on the map cross. */
@Composable
private fun ShapeMover(c: SessionController, d: DrawState, s: ShapeEvent, center: Enu?) {
    fun edit(f: (ShapeEvent) -> ShapeEvent) { c.editShape(s.id, change = f)?.let { d.selected = it } }
    Text("Déplacer la forme : par pas de 10 cm / 50 cm, ou au centre de la carte.", style = MaterialTheme.typography.bodySmall)
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf(0.1, 0.5).forEach { st ->
            OutlinedButton({ edit { Shapes.translate(it, 0.0, st) } }, modifier = Modifier.testTag("session_annoter_forme_nord_plus_$st")) { Text("N +$st") }
            OutlinedButton({ edit { Shapes.translate(it, 0.0, -st) } }, modifier = Modifier.testTag("session_annoter_forme_nord_moins_$st")) { Text("N −$st") }
            OutlinedButton({ edit { Shapes.translate(it, st, 0.0) } }, modifier = Modifier.testTag("session_annoter_forme_est_plus_$st")) { Text("E +$st") }
            OutlinedButton({ edit { Shapes.translate(it, -st, 0.0) } }, modifier = Modifier.testTag("session_annoter_forme_est_moins_$st")) { Text("E −$st") }
        }
    }
    OutlinedButton(enabled = center != null, onClick = { center?.let { ctr -> edit { val o = Shapes.centroid(it); Shapes.translate(it, ctr.e - o.e, ctr.n - o.n) } } }, modifier = Modifier.testTag("session_annoter_forme_a_la_croix")) { Text("À la croix") }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StyleSheet(d: DrawState) {
    var more by remember { mutableStateOf(false) }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Trait :", style = MaterialTheme.typography.labelMedium)
        d.recent?.let { r -> FilterChip(false, { d.stroke = r }, { Text("récent : $r") }, modifier = Modifier.testTag("session_annoter_style_recent")) }
        NAMED_COLORS.keys.forEach { k -> FilterChip(d.stroke == k, { d.stroke = k }, { Text(k) }, modifier = Modifier.testTag("session_annoter_style_trait_" + k)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Remplissage :", style = MaterialTheme.typography.labelMedium)
        FilterChip(d.fill == null, { d.fill = null }, { Text("sans remplissage") }, modifier = Modifier.testTag("session_annoter_style_sans_remplissage"))
        NAMED_COLORS.keys.forEach { k -> FilterChip(d.fill == k, { d.fill = k }, { Text(k) }, modifier = Modifier.testTag("session_annoter_style_remplissage_" + k)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Épaisseur :", style = MaterialTheme.typography.labelMedium)
        listOf(2f, 3f, 6f).forEach { w -> FilterChip(d.width == w, { d.width = w }, { Text("${w.toInt()}") }, modifier = Modifier.testTag("session_annoter_style_epaisseur_" + w.toInt())) }
        PRESETS.forEach { p -> AssistChip({ d.stroke = p.stroke; d.fill = p.fill; d.width = p.width; d.opacity = p.opacity }, { Text(p.name) }, modifier = Modifier.testTag("session_annoter_style_preset_" + p.name.lowercase().replace("é", "e"))) }
        TextButton({ more = !more }, modifier = Modifier.testTag("session_annoter_style_plus")) { Text(if (more) "Moins" else "Plus…") }
    }
    if (more) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Opacité :", style = MaterialTheme.typography.labelMedium)
        listOf(1f, 0.6f, 0.3f).forEach { o -> FilterChip(d.opacity == o, { d.opacity = o }, { Text("${(o * 100).toInt()} %") }, modifier = Modifier.testTag("session_annoter_style_opacite_" + (o * 100).toInt())) }
    }
}

/** Last details entered per family, reused for the next object of the same family (process memory). */
object LastDetails { val byFamily = HashMap<String, Map<String, String>>() }

private val DETAIL_LABELS = mapOf(
    "sous_type" to "Sous-type", "technologie" to "Technologie", "culot" to "Culot", "puissance_W" to "Puissance (W)",
    "temp_couleur_K" to "Température de couleur (K)", "ref_etiquette" to "Référence étiquette", "etat" to "État",
)

/** Optional second-level details. Empty fields never block; invalid values are refused at entry. No size/mirror field. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DetailsForm(family: String?, values: SnapshotStateMap<String, String>) {
    var open by remember { mutableStateOf(false) }
    LaunchedEffect(family) { values.clear(); family?.let { f -> LastDetails.byFamily[f]?.let { values.putAll(it) } } }
    TextButton({ open = !open }, modifier = Modifier.testTag("session_details_afficher")) { Text(if (open) "Masquer les détails" else "Détails (facultatif)") }
    if (!open) return
    val subs = Details.SUBTYPES[family]
    if (subs != null) FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Sous-type :", style = MaterialTheme.typography.labelMedium)
        subs.forEach { s -> FilterChip(values["sous_type"] == s, { values["sous_type"] = if (values["sous_type"] == s) "" else s }, { Text(s) }, modifier = Modifier.testTag("session_details_sous_type_" + s)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text("Statut :", style = MaterialTheme.typography.labelMedium)
        Details.STATUS.forEach { s -> FilterChip(values["status"] == s, { values["status"] = if (values["status"] == s) "" else s }, { Text(s) }, modifier = Modifier.testTag("session_details_statut_" + s)) }
    }
    DETAIL_LABELS.filterKeys { it != "sous_type" || subs == null }.forEach { (k, l) ->
        val v = values[k] ?: ""
        val err = Details.validate(k, v)
        OutlinedTextField(v, { values[k] = it }, label = { Text(l) }, singleLine = true, isError = err != null,
            supportingText = err?.let { e -> { Text(e) } },
            keyboardOptions = if (k == "puissance_W" || k == "temp_couleur_K") KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default, modifier = Modifier.testTag("session_details_" + k.lowercase()))
    }
}

class VoiceRec(ctx: Context, val file: File, val startUtc: Long, val mono: Long) {
    private val mr: MediaRecorder = (if (Build.VERSION.SDK_INT >= 31) MediaRecorder(ctx) else @Suppress("DEPRECATION") MediaRecorder()).apply {
        setAudioSource(MediaRecorder.AudioSource.MIC)
        setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
        setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
        setAudioSamplingRate(44_100); setAudioEncodingBitRate(96_000)
        setOutputFile(file.absolutePath)
        prepare(); start()
    }
    fun stop() { runCatching { mr.stop() }; mr.release() }
}

/** Photo (role "etiquette" or "vue") and voice note attached to a survey record, as separate files with sha256. */
@Composable
fun AttachmentButtons(c: SessionController, surveyId: String, attachments: List<app.lumisite.core.model.Attachment> = emptyList(), onReselect: (String) -> Unit = {}) {
    val counts = app.lumisite.core.survey.SurveyEdits.attachmentCounts(attachments)
    val ctx = LocalContext.current
    // Survives the activity being recreated while the camera app is in front: "path|role".
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var rec by remember { mutableStateOf<VoiceRec?>(null) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pending?.let { p ->
            val f = File(p.substringBeforeLast('|')); val role = p.substringAfterLast('|')
            if (ok && f.exists() && f.length() > 0) {
                val dest = c.attachmentFile("ph", "jpg")
                if (f.renameTo(dest) || runCatching { f.copyTo(dest); f.delete() }.isSuccess) c.attach(surveyId, dest, "image/jpeg", role)?.let(onReselect)
                else c.notify("Photo non enregistrée.")
            } else f.delete()
        }
        pending = null
    }
    // 08/12 : photo prise dans l'image AR, comme la photo automatique ; ouvrir l'appareil photo coupait le suivi.
    val main = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    fun shootAr(role: String) {
        c.ar.requestStill(sharp = role == "etiquette") { jpeg ->
            main.post {
                if (jpeg == null) c.notify("Photo AR non prise.") else {
                    val dest = c.attachmentFile("ph", "jpg")
                    if (runCatching { dest.writeBytes(jpeg) }.isSuccess) c.attach(surveyId, dest, "image/jpeg", role)?.let(onReselect)
                    else c.notify("Photo non enregistrée.")
                }
            }
        }
    }
    val perm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        c.notify(if (granted) "Micro autorisé : touchez à nouveau « Note vocale »." else "Micro refusé : note vocale impossible.")
    }
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        listOf("etiquette" to "Photo étiquette", "vue" to "Photo vue").forEach { (role, l) ->
            OutlinedButton({
                // Sans image AR (pas d'ARCore, caméra en pause), l'appareil photo système reste le seul moyen.
                if (c.ar.deliversImages()) { shootAr(role); return@OutlinedButton }
                // Only capture/ is exposed through the FileProvider; the photo is moved into the session afterwards.
                val f = File(File(ctx.filesDir, "capture").apply { mkdirs() }, "ph_${System.currentTimeMillis()}.jpg"); pending = "${f.absolutePath}|$role"
                runCatching { take.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)) }.onFailure { c.notify("Appareil photo indisponible : ${it.message}") }
            }, modifier = Modifier.testTag("session_pieces_photo_" + role)) { Text("$l (${counts[role] ?: 0})") }
        }
        OutlinedButton({
            val r = rec
            if (r == null) {
                if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) { perm.launch(Manifest.permission.RECORD_AUDIO); return@OutlinedButton }
                val f = c.attachmentFile("vn", "m4a"); val st = c.stampNow()
                c.pauseVoiceForNote()
                rec = runCatching { VoiceRec(ctx, f, st.utcEpochMs, st.monotonicNs) }.onFailure { c.notify("Enregistrement impossible : ${it.message}") }.getOrNull()
                if (rec == null) { f.delete(); c.resumeVoiceAfterNote() }
            } else { r.stop(); rec = null; c.resumeVoiceAfterNote(); c.attach(surveyId, r.file, "audio/mp4", "voix", r.startUtc, r.mono)?.let(onReselect) }
        }, modifier = Modifier.testTag("session_pieces_note_vocale")) { Text(if (rec == null) "Note vocale (${counts["voix"] ?: 0})" else "Arrêter la note") }
    }
    // Leaving the record while recording keeps the note instead of leaving an orphan file.
    DisposableEffect(surveyId) {
        onDispose {
            rec?.let { r -> r.stop(); if (r.file.length() > 0) c.attach(surveyId, r.file, "audio/mp4", "voix", r.startUtc, r.mono) else r.file.delete() }
            if (rec != null) c.resumeVoiceAfterNote()
            rec = null
        }
    }
}

/** Réglages > Photo automatique à l'implantation (on by default). */
object AutoPhoto {
    private const val FILE = "lumisite_photo"
    fun enabled(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).getBoolean("auto", true)
    fun set(ctx: Context, on: Boolean) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE).edit().putBoolean("auto", on).apply()
}

/**
 * Session > Relevé, right after a placement: opens the camera at once, then offers
 * « Prendre la photo » (another one), « Reprendre » (replaces the last one in the record) and « Passer ».
 * Each photo is attached to the object (its position) with the capture time stamp.
 */
@Composable
fun PhotoPrompt(c: SessionController, surveyId: String, onClose: () -> Unit) {
    val ctx = LocalContext.current
    var id by rememberSaveable { mutableStateOf(surveyId) }
    var last by rememberSaveable { mutableStateOf<String?>(null) }
    var count by rememberSaveable { mutableStateOf(0) }
    var pending by rememberSaveable { mutableStateOf<String?>(null) }
    var launched by rememberSaveable { mutableStateOf(false) }
    val take = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        pending?.let { p ->
            val f = File(p.substringBeforeLast('|')); val replace = p.substringAfterLast('|').ifEmpty { null }
            if (ok && f.exists() && f.length() > 0) {
                val st = c.stampNow()
                val dest = c.attachmentFile("ph", "jpg")
                if (f.renameTo(dest) || runCatching { f.copyTo(dest); f.delete() }.isSuccess) {
                    c.attach(id, dest, "image/jpeg", "vue", st.utcEpochMs, st.monotonicNs, replacePath = replace)?.let { id = it }
                    last = c.sessionRelPath(dest); if (replace == null) count++
                } else c.notify("Photo non enregistrée.")
            } else f.delete()
        }
        pending = null
    }
    // Terrain 02/12 : photo prise dans l'image ARCore (l'AR ne s'arrête jamais) ; l'appareil photo système n'est plus utilisé ici.
    val mainHandler = remember { android.os.Handler(android.os.Looper.getMainLooper()) }
    fun shootAr(replace: String?) {
        val st = c.stampNow()
        c.ar.requestStill { jpeg ->
            mainHandler.post {
                if (jpeg == null) c.notify("Photo AR non prise.") else {
                    val dest = c.attachmentFile("ph", "jpg")
                    if (runCatching { dest.writeBytes(jpeg) }.isSuccess) {
                        c.attach(id, dest, "image/jpeg", "vue", st.utcEpochMs, st.monotonicNs, replacePath = replace)?.let { id = it }
                        last = c.sessionRelPath(dest); if (replace == null) count++
                    } else c.notify("Photo non enregistrée.")
                }
            }
        }
    }
    fun shoot(replace: String?) {
        if (!app.lumisite.android.DebugFlags.simulatedPoses) { shootAr(replace); return }
        val f = File(File(ctx.filesDir, "capture").apply { mkdirs() }, "ph_${System.currentTimeMillis()}.jpg"); pending = "${f.absolutePath}|${replace ?: ""}"
        runCatching { take.launch(FileProvider.getUriForFile(ctx, ctx.packageName + ".files", f)) }.onFailure { pending = null; c.notify("Appareil photo indisponible : ${it.message}") }
    }
    LaunchedEffect(Unit) { if (!launched) { launched = true; shoot(null) } }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(6.dp).testTag("session_photo_proposee")) {
        Text(if (count == 0) "Photo de l'objet posé (facultative)" else "$count photo(s) rattachée(s) à l'objet", style = MaterialTheme.typography.labelLarge, modifier = Modifier.testTag("session_photo_etat"))
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            Button({ shoot(null) }, modifier = Modifier.testTag("session_photo_prendre")) { Text(if (count == 0) "Prendre la photo" else "Autre photo") }
            OutlinedButton({ shoot(last) }, enabled = last != null, modifier = Modifier.testTag("session_photo_reprendre")) { Text("Reprendre") }
            OutlinedButton(onClose, modifier = Modifier.testTag("session_photo_passer")) { Text(if (count == 0) "Passer" else "Terminé") }
        }
    }
}
