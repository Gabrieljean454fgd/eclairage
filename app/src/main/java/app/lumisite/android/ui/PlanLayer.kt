@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package app.lumisite.android.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Point
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.testTagsAsResourceId
import androidx.compose.ui.unit.dp
import app.lumisite.android.data.DiagLog
import app.lumisite.core.geo.LatLon
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.map.PlanPlacement
import org.json.JSONObject
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import app.lumisite.core.geo.Enu
import app.lumisite.core.map.PlanTwoPointCalibration
import android.view.MotionEvent
import java.io.File
import java.util.Locale

/**
 * Plan PDF importé (géomètre / architecte) posé sur la carte, en métres, à la place du fond OSM (demande du 02/12).
 * Un plan par site (clé = origine du site) : `files/plans/<lat>_<lon>/plan.pdf` + `plan.json` (échelle, position, rotation).
 * Le PDF est rendu par PdfRenderer (vectoriel → image 4 000 px de large) ; les touchers sur la carte, donc les calibrages,
 * se font alors dans le repère du plan.
 */
class PlanLayer(private val dir: File, private val origin: LatLon? = null) {
    /** Dernier import : plan posé à son emplacement réel (calage fourni) / calage fourni mais site trop éloigné. */
    var lastImportGeoref = false; private set
    var lastImportFar = false; private set
    var placement by mutableStateOf<PlanPlacement?>(null); private set
    var opacity by mutableStateOf(1f); private set
    var visible by mutableStateOf(true); private set
    var name by mutableStateOf(""); private set
    /** Calage sur 2 points en cours : affichage forcé (true) ou masqué (false) du plan, non enregistré ; null = [visible]. */
    var calibShow by mutableStateOf<Boolean?>(null)
    /** Incrémenté à chaque changement : la carte reconstruit le calque. */
    var version by mutableIntStateOf(0); private set
    @Volatile var bitmap: Bitmap? = null; private set

    private val pdf get() = File(dir, "plan.pdf")
    private val meta get() = File(dir, "plan.json")

    fun load() {
        if (!pdf.isFile) return
        runCatching {
            val j = if (meta.isFile) JSONObject(meta.readText()) else JSONObject()
            val (w, h) = pageSizeMm(pdf)
            placement = PlanPlacement(w, h, j.optDouble("scaleN", 100.0), j.optDouble("centerE", 0.0), j.optDouble("centerN", 0.0), j.optDouble("rotationDeg", 0.0))
            opacity = j.optDouble("opacity", 1.0).toFloat(); visible = j.optBoolean("visible", true); name = j.optString("name", "plan.pdf")
            bitmap = render(pdf)
            version++
        }.onFailure { DiagLog.e("PLAN", "Lecture du plan impossible", it) }
    }

    /** true si le dernier import a conservé échelle, position, rotation et opacité du plan précédent (même format de page). */
    var lastImportKept = false; private set

    /** Copie le PDF choisi dans le dossier du site, le rend, le pose au centre du site à l'échelle 1/100 par défaut. */
    fun import(ctx: Context, uri: Uri, displayName: String?): String? =
        importFrom(displayName ?: "plan.pdf") { o -> ctx.contentResolver.openInputStream(uri)!!.use { i -> i.copyTo(o) } }

    /** Importe un PDF local (« plans fournis ») par copie directe, sans sélecteur de fichiers. */
    fun importFile(file: File): String? {
        // 03/12 : « le plan n'est pas recalé sur le site de Serrabone » → calage fourni à côté du PDF (<plan>.pdf.json).
        val geo = runCatching {
            File(file.parentFile, file.name + ".json").takeIf { it.isFile }?.let { JSONObject(it.readText()) }
        }.getOrNull()
        return importFrom(file.name, geo) { o -> file.inputStream().use { i -> i.copyTo(o) } }
    }

    /**
     * Copie dans un fichier temporaire, lit et rend la page, puis remplace l'ancien plan : un PDF illisible laisse le plan en place.
     * Même format de page (±1 mm) que le plan en place → échelle, position, rotation et opacité conservées (RDC → R+1).
     */
    private fun importFrom(displayName: String, geo: JSONObject? = null, copy: (java.io.OutputStream) -> Unit): String? {
        val tmp = File(dir, "plan.pdf.tmp")
        return try {
            dir.mkdirs()
            tmp.outputStream().use(copy)
            val (w, h) = pageSizeMm(tmp)
            val bmp = render(tmp)
            val previous = placement
            val kept = previous != null && previous.sameFormat(w, h)
            // Calage fourni : appliqué au premier import (un plan déjà en place et de même format garde son placement, peut-être affiné à la main).
            val siteOrigin = origin
            val georef = if (kept || geo == null || siteOrigin == null) null else runCatching {
                val c = LocalTangentPlane(siteOrigin).toEnu(LatLon(geo.getDouble("lat"), geo.getDouble("lon")))
                PlanPlacement.georeferenced(w, h, geo.optDouble("scaleN", 100.0), geo.optDouble("rotationDeg", 0.0), app.lumisite.core.geo.Enu(c.e, c.n))
            }.getOrNull()
            lastImportGeoref = georef != null
            lastImportFar = !kept && geo != null && georef == null
            val p = georef ?: PlanPlacement.forReplacement(previous, w, h)
            if (!tmp.renameTo(pdf)) { tmp.copyTo(pdf, overwrite = true); tmp.delete() }
            placement = p
            name = displayName; visible = true
            if (!kept) opacity = 1f
            lastImportKept = kept
            bitmap = bmp
            save()
            DiagLog.i("PLAN", "Plan importé : $name, page %.0f × %.0f mm, 1/%.0f → %.1f × %.1f m%s".format(Locale.ROOT, w, h, p.scaleN, p.widthM, p.heightM,
                if (kept) " (même format : placement conservé)" else ""))
            null
        } catch (e: Exception) { tmp.delete(); DiagLog.e("PLAN", "Import du plan impossible", e); "Import impossible : ${e.message}" }
    }

    /** Message affiché après un import réussi. */
    fun importedMessage(): String = if (lastImportGeoref)
        "Plan importé : $name — posé à son emplacement réel (calé sur les bâtiments de l'IGN, à 1 m près), nord en haut"
    else if (lastImportFar)
        "Plan importé : $name — ce site est loin de l'emplacement réel du plan : il est posé au centre du site"
    else if (lastImportKept)
        "Plan importé : $name — même format que le plan précédent : échelle, position, rotation et opacité conservées"
    else "Plan importé : $name — il est posé au centre du site, à l'échelle 1/100"

    /** Demande de calage sur 2 points depuis la fiche du site : la carte (OsmMap) qui affiche ce plan la prend en charge. */
    var calibRequested by mutableStateOf(false)

    fun update(p: PlanPlacement? = placement, op: Float = opacity, vis: Boolean = visible) {
        placement = p; opacity = op; visible = vis; save()
    }

    fun remove() { pdf.delete(); meta.delete(); placement = null; bitmap = null; version++ }

    private fun save() {
        val p = placement ?: return
        runCatching {
            meta.writeText(JSONObject().put("scaleN", p.scaleN).put("centerE", p.centerE).put("centerN", p.centerN).put("rotationDeg", p.rotationDeg)
                .put("opacity", opacity.toDouble()).put("visible", visible).put("name", name).toString(2))
        }
        version++
    }

    private fun pageSizeMm(f: File): Pair<Double, Double> = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { r -> r.openPage(0).use { pg -> pg.width * 25.4 / 72.0 to pg.height * 25.4 / 72.0 } }
    }

    private fun render(f: File): Bitmap = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY).use { fd ->
        PdfRenderer(fd).use { r ->
            r.openPage(0).use { pg ->
                val k = 4000f / pg.width
                val bmp = Bitmap.createBitmap(4000, (pg.height * k).toInt().coerceAtLeast(1), Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bmp
            }
        }
    }
}

/** Plans fournis : les PDF déposés dans `files/plans_fournis`, triés par nom, proposés en un toucher (sans sélecteur de fichiers). */
fun providedPlans(ctx: Context): List<File> =
    File(ctx.filesDir, "plans_fournis").listFiles { f -> f.isFile && f.name.endsWith(".pdf", ignoreCase = true) }?.sortedBy { it.name }.orEmpty()

/** Retour terrain du 06/12 : les PDF fournis sont communs à l'appareil, donc ceux d'autres sites ; seul celui que ce site utilise déjà reste proposé. */
fun providedPlansForSite(ctx: Context, plan: PlanLayer): List<File> =
    providedPlans(ctx).filter { plan.placement != null && plan.name == it.name }

/** Nom affiché du document choisi dans le sélecteur de fichiers. */
fun pdfDisplayName(ctx: Context, uri: Uri): String? = runCatching {
    ctx.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { q -> if (q.moveToFirst()) q.getString(0) else null }
}.getOrNull()

/** Toast de fin d'import : message d'erreur, ou « Plan importé : … ». Rend true si l'import a réussi. */
fun planImportToast(ctx: Context, layer: PlanLayer?, err: String?): Boolean {
    val e = if (layer == null) "Choisissez d'abord l'origine du site." else err
    android.widget.Toast.makeText(ctx, e ?: layer!!.importedMessage(), android.widget.Toast.LENGTH_LONG).show()
    return e == null
}

object PlanStore {
    private val layers = HashMap<String, PlanLayer>()
    fun of(ctx: Context, origin: LatLon): PlanLayer = layers.getOrPut("%.6f_%.6f".format(Locale.ROOT, origin.lat, origin.lon)) {
        PlanLayer(File(ctx.filesDir, "plans/%.6f_%.6f".format(Locale.ROOT, origin.lat, origin.lon)), origin).also { it.load() }
    }
}

/** Dessine la page du plan sur la carte : les 4 coins sont projetés puis l'image est déformée sur eux (rotation, zoom). */
class PlanOverlay(private val layer: PlanLayer, private val ltp: LocalTangentPlane) : Overlay() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    override fun draw(c: Canvas, mv: MapView, shadow: Boolean) {
        if (shadow || !(layer.calibShow ?: layer.visible)) return
        val bmp = layer.bitmap ?: return
        val pl = layer.placement ?: return
        val pj = mv.projection
        val dst = FloatArray(8)
        pl.corners().forEachIndexed { i, e ->
            val ll = ltp.toLatLon(e)
            val pt = pj.toPixels(GeoPoint(ll.lat, ll.lon), Point())
            dst[2 * i] = pt.x.toFloat(); dst[2 * i + 1] = pt.y.toFloat()
        }
        val w = bmp.width.toFloat(); val h = bmp.height.toFloat()
        matrix.setPolyToPoly(floatArrayOf(0f, 0f, w, 0f, w, h, 0f, h), 0, dst, 0, 4)
        paint.alpha = (layer.opacity * 255).toInt().coerceIn(20, 255)
        c.drawBitmap(bmp, matrix, paint)
    }
}

@Composable
private fun NudgeRow(a: String, onA: () -> Unit, b: String, onB: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
        OutlinedButton(onA, modifier = Modifier.weight(1f)) { Text(a, maxLines = 1) }
        OutlinedButton(onB, modifier = Modifier.weight(1f)) { Text(b, maxLines = 1) }
    }
}

/** Réglages du plan : échelle 1/N, position du centre, rotation, opacité, masquage, suppression. */
@Composable
fun PlanSettingsDialog(layer: PlanLayer, onCalibrate: () -> Unit, onClose: () -> Unit) {
    val p = layer.placement ?: run { onClose(); return }
    var scaleText by remember { mutableStateOf("%.0f".format(Locale.ROOT, p.scaleN)) }
    AlertDialog(
        onDismissRequest = onClose,
        modifier = Modifier.semantics { testTagsAsResourceId = true },
        confirmButton = { TextButton(onClose, modifier = Modifier.testTag("plan_fermer")) { Text("Fermer") } },
        dismissButton = { TextButton({ layer.remove(); onClose() }, modifier = Modifier.testTag("plan_retirer")) { Text("Retirer le plan") } },
        title = { Text("Plan : ${layer.name}", style = androidx.compose.material3.MaterialTheme.typography.titleMedium) },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState()), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Page %.0f × %.0f mm → %.1f × %.1f m à l'échelle 1/%.0f".format(Locale.FRANCE, p.widthMm, p.heightMm, p.widthM, p.heightM, p.scaleN),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                OutlinedTextField(scaleText, { v -> scaleText = v.filter { it.isDigit() }.take(5); scaleText.toDoubleOrNull()?.takeIf { it >= 1 }?.let { layer.update(p.copy(scaleN = it)) } },
                    label = { Text("Échelle du plan : 1 /") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("plan_echelle"))
                OutlinedButton(onCalibrate, modifier = Modifier.fillMaxWidth().testTag("plan_caler_2_points")) { Text("Caler sur 2 points") }
                Text("Position (centre) E %.2f m · N %.2f m".format(Locale.FRANCE, p.centerE, p.centerN), style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                NudgeRow("↑ 1 m", { layer.update(p.moved(0.0, 1.0)) }, "↓ 1 m", { layer.update(p.moved(0.0, -1.0)) })
                NudgeRow("↑ 10 cm", { layer.update(p.moved(0.0, 0.1)) }, "↓ 10 cm", { layer.update(p.moved(0.0, -0.1)) })
                NudgeRow("← 1 m", { layer.update(p.moved(-1.0, 0.0)) }, "→ 1 m", { layer.update(p.moved(1.0, 0.0)) })
                NudgeRow("← 10 cm", { layer.update(p.moved(-0.1, 0.0)) }, "→ 10 cm", { layer.update(p.moved(0.1, 0.0)) })
                Text("Rotation %.1f° (0 = le haut du plan est le nord)".format(Locale.FRANCE, p.rotationDeg), style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                NudgeRow("−5°", { layer.update(p.rotated(-5.0)) }, "+5°", { layer.update(p.rotated(5.0)) })
                NudgeRow("−0,5°", { layer.update(p.rotated(-0.5)) }, "+0,5°", { layer.update(p.rotated(0.5)) })
                Text("Opacité du plan", style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                Slider(layer.opacity, { layer.update(op = it) }, valueRange = 0.2f..1f)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(layer.visible, { layer.update(vis = it) }); Text("Afficher le plan")
                }
            }
        },
    )
}

/**
 * Calage sur 2 points : capte les touchers simples avant tout autre calque (dernier de la liste osmdroid) et dessine les
 * points déjà choisis — points du plan en orange (ils suivent le plan), positions voulues en bleu, numérotés 1 et 2.
 */
class PlanCalibOverlay(
    private val layer: PlanLayer,
    private val ltp: LocalTangentPlane,
    private val calib: PlanTwoPointCalibration,
    private val onTapEnu: (Enu) -> Unit,
) : Overlay() {
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val edge = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; color = Color.WHITE; strokeWidth = 4f }
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE; textAlign = Paint.Align.CENTER; isFakeBoldText = true }

    override fun draw(c: Canvas, mv: MapView, shadow: Boolean) {
        if (shadow) return
        val pl = layer.placement ?: return
        val d = mv.resources.displayMetrics.density
        text.textSize = 13f * d
        fun dot(e: Enu, color: Int, label: String) {
            val ll = ltp.toLatLon(e)
            val pt = mv.projection.toPixels(GeoPoint(ll.lat, ll.lon), Point())
            fill.color = color
            c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 11f * d, fill); c.drawCircle(pt.x.toFloat(), pt.y.toFloat(), 11f * d, edge)
            c.drawText(label, pt.x.toFloat(), pt.y + 4.5f * d, text)
        }
        val orange = Color.rgb(255, 120, 0); val blue = Color.rgb(0, 110, 230)
        if (layer.calibShow != false) {
            calib.pageA?.let { dot(pl.pageToEnu(it.first, it.second), orange, "1") }
            calib.pageB?.let { dot(pl.pageToEnu(it.first, it.second), orange, "2") }
        }
        calib.targetA?.let { dot(it, blue, "1") }
        calib.targetB?.let { dot(it, blue, "2") }
    }

    override fun onSingleTapConfirmed(e: MotionEvent, mv: MapView): Boolean {
        val g = mv.projection.fromPixels(e.x.toInt(), e.y.toInt())
        onTapEnu(ltp.toEnu(LatLon(g.latitude, g.longitude)))
        return true
    }
}

/** Bandeau de consigne du calage sur 2 points (étape, refus éventuel, voir / masquer le plan, Annuler). */
@Composable
fun PlanCalibBanner(calib: PlanTwoPointCalibration, message: String?, planShown: Boolean, onTogglePlan: () -> Unit, onCancel: () -> Unit, modifier: Modifier = Modifier) {
    androidx.compose.material3.Surface(modifier.testTag("plan_calage_bandeau"), color = androidx.compose.ui.graphics.Color(0xF0FFF3E0),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(8.dp), shadowElevation = 4.dp) {
        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(calib.instruction, style = androidx.compose.material3.MaterialTheme.typography.bodyMedium, modifier = Modifier.testTag("plan_calage_consigne"))
            if (message != null) Text(message, color = androidx.compose.ui.graphics.Color(0xFFB00020),
                style = androidx.compose.material3.MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("plan_calage_message"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!calib.picksOnPlan) OutlinedButton(onTogglePlan, modifier = Modifier.testTag("plan_calage_voir_plan")) {
                    Text(if (planShown) "Masquer le plan" else "Voir le plan", maxLines = 1)
                }
                OutlinedButton(onCancel, modifier = Modifier.testTag("plan_calage_annuler")) { Text("Annuler", maxLines = 1) }
            }
        }
    }
}
