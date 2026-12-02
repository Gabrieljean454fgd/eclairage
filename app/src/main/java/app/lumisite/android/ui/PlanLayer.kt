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
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import app.lumisite.android.data.DiagLog
import app.lumisite.core.geo.LatLon
import app.lumisite.core.geo.LocalTangentPlane
import app.lumisite.core.map.PlanPlacement
import org.json.JSONObject
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.Overlay
import java.io.File
import java.util.Locale

/**
 * Plan PDF importé (géomètre / architecte) posé sur la carte, en métres, à la place du fond OSM (demande du 02/12).
 * Un plan par site (clé = origine du site) : `files/plans/<lat>_<lon>/plan.pdf` + `plan.json` (échelle, position, rotation).
 * Le PDF est rendu par PdfRenderer (vectoriel → image 4 000 px de large) ; les touchers sur la carte, donc les calibrages,
 * se font alors dans le repère du plan.
 */
class PlanLayer(private val dir: File) {
    var placement by mutableStateOf<PlanPlacement?>(null); private set
    var opacity by mutableStateOf(1f); private set
    var visible by mutableStateOf(true); private set
    var name by mutableStateOf(""); private set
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

    /** Copie le PDF choisi dans le dossier du site, le rend, le pose au centre du site à l'échelle 1/100 par défaut. */
    fun import(ctx: Context, uri: Uri, displayName: String?): String? = try {
        dir.mkdirs()
        ctx.contentResolver.openInputStream(uri)!!.use { i -> pdf.outputStream().use { o -> i.copyTo(o) } }
        val (w, h) = pageSizeMm(pdf)
        placement = PlanPlacement(w, h, 100.0, 0.0, 0.0, 0.0)
        name = displayName ?: "plan.pdf"; opacity = 1f; visible = true
        bitmap = render(pdf)
        save()
        DiagLog.i("PLAN", "Plan importé : $name, page %.0f × %.0f mm, 1/100 → %.1f × %.1f m".format(Locale.ROOT, w, h, placement!!.widthM, placement!!.heightM))
        null
    } catch (e: Exception) { DiagLog.e("PLAN", "Import du plan impossible", e); "Import impossible : ${e.message}" }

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

object PlanStore {
    private val layers = HashMap<String, PlanLayer>()
    fun of(ctx: Context, origin: LatLon): PlanLayer = layers.getOrPut("%.6f_%.6f".format(Locale.ROOT, origin.lat, origin.lon)) {
        PlanLayer(File(ctx.filesDir, "plans/%.6f_%.6f".format(Locale.ROOT, origin.lat, origin.lon))).also { it.load() }
    }
}

/** Dessine la page du plan sur la carte : les 4 coins sont projetés puis l'image est déformée sur eux (rotation, zoom). */
class PlanOverlay(private val layer: PlanLayer, private val ltp: LocalTangentPlane) : Overlay() {
    private val paint = Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG)
    private val matrix = Matrix()
    override fun draw(c: Canvas, mv: MapView, shadow: Boolean) {
        if (shadow || !layer.visible) return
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

/** Réglages du plan : échelle 1/N, position du centre, rotation, opacité, masquage, suppression. */
@Composable
fun PlanSettingsDialog(layer: PlanLayer, onClose: () -> Unit) {
    val p = layer.placement ?: run { onClose(); return }
    var scaleText by remember { mutableStateOf("%.0f".format(Locale.ROOT, p.scaleN)) }
    AlertDialog(
        onDismissRequest = onClose,
        confirmButton = { TextButton(onClose, modifier = Modifier.testTag("plan_fermer")) { Text("Fermer") } },
        dismissButton = { TextButton({ layer.remove(); onClose() }, modifier = Modifier.testTag("plan_retirer")) { Text("Retirer le plan") } },
        title = { Text("Plan : ${layer.name}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Page %.0f × %.0f mm → %.1f × %.1f m à l'échelle 1/%.0f".format(Locale.FRANCE, p.widthMm, p.heightMm, p.widthM, p.heightM, p.scaleN),
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall)
                OutlinedTextField(scaleText, { v -> scaleText = v.filter { it.isDigit() }.take(5); scaleText.toDoubleOrNull()?.takeIf { it >= 1 }?.let { layer.update(p.copy(scaleN = it)) } },
                    label = { Text("Échelle du plan : 1 /") }, singleLine = true, modifier = Modifier.fillMaxWidth().testTag("plan_echelle"))
                Text("Position (centre) E %.2f m · N %.2f m".format(Locale.FRANCE, p.centerE, p.centerN), style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ layer.update(p.moved(0.0, 1.0)) }) { Text("↑ 1 m") }
                    OutlinedButton({ layer.update(p.moved(0.0, 0.1)) }) { Text("↑ 10 cm") }
                    OutlinedButton({ layer.update(p.moved(0.0, -0.1)) }) { Text("↓ 10 cm") }
                    OutlinedButton({ layer.update(p.moved(0.0, -1.0)) }) { Text("↓ 1 m") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ layer.update(p.moved(-1.0, 0.0)) }) { Text("← 1 m") }
                    OutlinedButton({ layer.update(p.moved(-0.1, 0.0)) }) { Text("← 10 cm") }
                    OutlinedButton({ layer.update(p.moved(0.1, 0.0)) }) { Text("→ 10 cm") }
                    OutlinedButton({ layer.update(p.moved(1.0, 0.0)) }) { Text("→ 1 m") }
                }
                Text("Rotation %.1f° (0 = le haut du plan est le nord)".format(Locale.FRANCE, p.rotationDeg), style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    OutlinedButton({ layer.update(p.rotated(-5.0)) }) { Text("−5°") }
                    OutlinedButton({ layer.update(p.rotated(-0.5)) }) { Text("−0,5°") }
                    OutlinedButton({ layer.update(p.rotated(0.5)) }) { Text("+0,5°") }
                    OutlinedButton({ layer.update(p.rotated(5.0)) }) { Text("+5°") }
                }
                Text("Opacité du plan", style = androidx.compose.material3.MaterialTheme.typography.labelLarge)
                Slider(layer.opacity, { layer.update(op = it) }, valueRange = 0.2f..1f)
                Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    Checkbox(layer.visible, { layer.update(vis = it) }); Text("Afficher le plan")
                }
            }
        },
    )
}
