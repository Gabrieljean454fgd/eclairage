package app.lumisite.android.ui

import androidx.compose.foundation.layout.fillMaxWidth

import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.background
import androidx.compose.ui.platform.testTag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.lumisite.android.SessionController
import app.lumisite.core.compute.AimResult
import app.lumisite.core.compute.V3
import app.lumisite.core.model.TrackingState

private fun aimState(tracking: TrackingState, aim: AimResult?): Pair<Color, String> = when {
    tracking == TrackingState.INITIALIZING -> Color(0xFFFFC107) to "Initialisation : bougez lentement"
    tracking != TrackingState.TRACKING -> Color(0xFFD50000) to "Suivi perdu"
    aim == AimResult.Grazing -> Color(0xFFD50000) to "Orientez l'appareil vers le sol"
    // Each source has its own colour; only a detected plane is shown as a real target (green).
    aim == AimResult.ToComplete -> Color(0xFFFF9800) to "Position à compléter : aucun plan visé"
    aim is AimResult.Hit && aim.source == "AR_PLANE" -> Color(0xFF00C853) to "Sol détecté"
    aim is AimResult.Hit && aim.source == "AR_WALL" -> Color(0xFF00C853) to "Mur détecté"
    aim is AimResult.Hit && aim.source == "AR_CEILING" -> Color(0xFF00C853) to "Plafond détecté"
    aim is AimResult.Hit && aim.source == "AR_LAST_PLANE" -> Color(0xFF00B0FF) to "Pas de plan : hauteur du dernier objet"
    aim is AimResult.Hit -> Color(0xFFFFEB3B) to "Pas de plan : sol estimé 1,4 m sous l'appareil"
    else -> Color(0xFFD50000) to "Point visé : pas de cible"
}

/** Drawn over the camera view (inside its Box): only the reticle, coloured by tracking/aim state (v176c: no text in the image). */
@Composable
fun androidx.compose.foundation.layout.BoxScope.ArReticle(c: SessionController) {
    val st by c.state.collectAsState()
    val aim by c.ar.aim.collectAsState()
    val (color, _) = aimState(st.tracking, aim)
    Text("+", Modifier.align(Alignment.Center), fontSize = 36.sp, color = color, style = TextStyle(shadow = Shadow(Color.Black, blurRadius = 4f)))
}

/** Below the camera view: aim hint, plane count, torch and two-aim measurement (P2, not journaled). */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun ArControls(c: SessionController) {
    val st by c.state.collectAsState()
    val aim by c.ar.aim.collectAsState()
    val counts by c.ar.planeCounts.collectAsState()
    val contours by c.ar.contoursOn.collectAsState()
    val support by c.ar.support.collectAsState()
    val floorY by c.ar.floorY.collectAsState()
    val torch by c.ar.torchOn.collectAsState()
    var a by remember { mutableStateOf<V3?>(null) }
    var measure by remember { mutableStateOf<String?>(null) }
    val (color, hint) = aimState(st.tracking, aim)
    Column(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val calLabel = remember(st.events.size) { c.calibrationLabel() }
        Text("$hint · $calLabel", style = MaterialTheme.typography.labelSmall, color = color, modifier = Modifier.testTag("session_ar_visee"))
        // v176g § 2b: plane counters sampled at 2 Hz, fixed-width text; § 2a: surface deduced from the tilt (no chips).
        var shown by remember { mutableStateOf(counts) }
        androidx.compose.runtime.LaunchedEffect(Unit) { while (true) { shown = c.ar.planeCounts.value; kotlinx.coroutines.delay(500) } }
        val planOn by c.ar.planOn.collectAsState()
        val scene by c.ar.planScene.collectAsState()
        val planText = remember(planOn, scene, floorY, st.events.size) { app.lumisite.core.compute.ArSiteOverlay.status(scene, c.isCalibrated(), floorY != null, planOn) }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("Plans : sol %2d · murs %2d · plafond %2d".format(shown.first, shown.second, shown.third), fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace,
                style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("session_ar_plans"))
            // v176i « Plan » switch, compact (28 dp) so the line keeps the height of a text line.
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.material3.LocalMinimumInteractiveComponentSize provides 0.dp) {
                androidx.compose.material3.FilterChip(selected = planOn, onClick = { c.ar.planOn.value = !planOn },
                    label = { Text(if (planOn) "Plan : affiché" else "Plan : masqué", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.height(28.dp).testTag("session_ar_plan"))
            }
        }
        // v176g § 2f: ceiling height of the site (virtual ceiling when no ceiling plane is detected, AR_CEILING_ESTIMATED).
        // Same line as the auto aim, « Modifier » in the command row: the block stays short so the panel and the map keep their room.
        var editH by remember { mutableStateOf(false) }
        var hText by remember { mutableStateOf("") }
        val h = c.ceilingHeight()
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(app.lumisite.core.compute.SupportFromTilt.autoLine(support), style = MaterialTheme.typography.labelSmall, modifier = Modifier.testTag("session_ar_support_auto"))
            Text("Hauteur sous plafond : " + (h?.let { "%.2f m".format(java.util.Locale.FRANCE, it) } ?: "non saisie"), style = MaterialTheme.typography.labelSmall,
                maxLines = 1, modifier = Modifier.weight(1f).testTag("session_ar_hauteur_plafond"))
        }
        // v176g § 2b: the command row is always present (the camera block keeps its height whatever the tab).
        // One line in portrait; wraps in the narrow landscape side column so « Hauteur » stays reachable.
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            // « Contours » switch of the stripped AR lines (plane outlines, vertical wall edges).
            androidx.compose.material3.FilterChip(selected = contours, onClick = { c.ar.contoursOn.value = !contours },
                label = { Text(if (contours) "Contours : affichés" else "Contours : masqués") }, modifier = Modifier.testTag("session_ar_contours"))
            // Session > Torche (lamp icon) and Session > Mesure (ruler icon), 48 dp touch targets.
            val pad = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp)
            OutlinedButton({ c.ar.setTorch(!torch) }, contentPadding = pad, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = if (torch) "Torche : oui" else "Torche : non" }.testTag("session_ar_torche_oui")) {
                Text(if (torch) "🔦●" else "🔦", fontSize = 16.sp)
            }
            OutlinedButton({
                val p = (aim as? AimResult.Hit)?.takeIf { it.source != "ESTIMATED" && it.source != "AR_FLOOR_ESTIMATE" }?.point
                if (p == null) measure = "Mesure : visez une cible"
                else if (a == null) { a = p; c.ar.measureA = p; c.ar.measureB = null; measure = "Point A posé, visez B" }
                else { measure = "A–B : %.2f m".format(a!!.distanceTo(p)); c.ar.measureB = p; a = null }
            }, contentPadding = pad, modifier = Modifier.heightIn(min = 48.dp).semantics { contentDescription = if (a == null) "Mesure A" else "Mesure B" }.testTag("session_ar_mesure_a")) { Text(if (a == null) "📏 A" else "📏 B", fontSize = 16.sp) }
            androidx.compose.material3.TextButton({ editH = !editH; hText = h?.let { "%.2f".format(java.util.Locale.FRANCE, it) } ?: "" }, contentPadding = pad,
                modifier = Modifier.heightIn(min = 48.dp).testTag("session_ar_hauteur_modifier")) { Text(if (editH) "Fermer" else "Hauteur", maxLines = 1) }
        }
        if (editH) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            androidx.compose.material3.OutlinedTextField(hText, { hText = it }, singleLine = true, label = { Text("m") }, modifier = Modifier.width(96.dp).testTag("session_ar_hauteur_saisie"),
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal))
            OutlinedButton({ hText.replace(',', '.').toDoubleOrNull()?.takeIf { it in 1.8..8.0 }?.let { c.setCeilingHeight(it, "saisie"); editH = false } },
                modifier = Modifier.heightIn(min = 48.dp).testTag("session_ar_hauteur_valider")) { Text("Valider") }
            OutlinedButton({ c.measureCeilingHeight()?.let { hText = "%.2f".format(java.util.Locale.FRANCE, it) } },
                enabled = floorY != null, modifier = Modifier.heightIn(min = 48.dp).testTag("session_ar_hauteur_mesurer")) { Text("Mesurer (angle mur/plafond)") }
        }
        // v176i: plan layer from the site data (other visits' luminaires and repères, site outline) on the detected floor.
        // Status on the measure line: the AR block stays as short as in v176g (Relevé families above the action bar).
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            measure?.let { Text(it, style = MaterialTheme.typography.labelSmall, maxLines = 1, modifier = Modifier.testTag("session_ar_mesure_resultat")) }
            Text(planText, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).testTag("session_ar_plan_etat"))
        }
    }
}
