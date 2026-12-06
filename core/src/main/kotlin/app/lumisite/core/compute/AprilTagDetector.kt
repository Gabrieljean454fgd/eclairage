package app.lumisite.core.compute

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sqrt

/**
 * Lecture de cibles AprilTag « tag36h11 » dans une image en niveaux de gris (06/12/2026), en Kotlin pur.
 *
 * Pourquoi : le QR de 100 mm (cases de 4 mm) ne se lit qu'à 1-2 m et sa position vient de quatre centres de motifs estimés. Une
 * cible AprilTag a de grosses cases (18 mm sur une feuille A4) lisibles 4 à 5 fois plus loin, et ses quatre coins sont ceux d'un
 * cadre noir dont les bords se mesurent au dixième de pixel.
 *
 * Étapes : seuil local par pavés → taches noires connexes → enveloppe convexe → quadrilatère → bords affinés sur l'image entière →
 * lecture des 36 cases → comparaison aux codes de la famille (quatre orientations, [maxHamming] cases fausses tolérées).
 * Principe repris de la bibliothèque AprilTag (Université du Michigan, licence BSD) ; aucun code n'en est copié, hors la table des codes.
 */
object AprilTagDetector {
    /** Image en niveaux de gris, ligne par ligne, un octet par pixel. */
    class Gray(val w: Int, val h: Int, val px: ByteArray) {
        init { require(px.size >= w * h) { "image ${w}×$h : ${px.size} octets" } }
        fun at(x: Int, y: Int): Int = px[y * w + x].toInt() and 0xFF
        /** Valeur interpolée entre les quatre pixels voisins ; les bords de l'image sont prolongés. */
        fun sample(x: Double, y: Double): Double {
            val cx = x.coerceIn(0.0, (w - 1).toDouble()); val cy = y.coerceIn(0.0, (h - 1).toDouble())
            val x0 = min(cx.toInt(), w - 2).coerceAtLeast(0); val y0 = min(cy.toInt(), h - 2).coerceAtLeast(0)
            val x1 = min(x0 + 1, w - 1); val y1 = min(y0 + 1, h - 1)
            val fx = cx - x0; val fy = cy - y0
            return (at(x0, y0) * (1 - fx) + at(x1, y0) * fx) * (1 - fy) + (at(x0, y1) * (1 - fx) + at(x1, y1) * fx) * fy
        }
    }

    /**
     * [corners] : coins du cadre noir en pixels, dans l'ordre de la cible vue à l'endroit — haut-gauche, haut-droite, bas-droite,
     * bas-gauche. [hamming] : cases fausses corrigées. [contrast] : écart blanc − noir mesuré (0 à 255). [sidePx] : côté moyen.
     */
    data class Detection(val id: Int, val hamming: Int, val corners: List<Pair<Double, Double>>, val contrast: Double) {
        val sidePx: Double get() = (0 until 4).sumOf { i -> hypot(corners[(i + 1) % 4].first - corners[i].first, corners[(i + 1) % 4].second - corners[i].second) } / 4
        val center: Pair<Double, Double> get() = corners.sumOf { it.first } / 4 to corners.sumOf { it.second } / 4
    }

    private const val TILE = 8
    private const val MIN_TILE_CONTRAST = 24
    private const val MIN_SIDE_PX = 10.0
    private const val MIN_TAG_CONTRAST = 20.0

    /**
     * @param decimate 1 = recherche sur l'image entière ; 2 = recherche sur l'image réduite de moitié (4 fois plus rapide), les bords
     *   et la lecture restant faits sur l'image entière ; 0 = automatique (2 au-delà de 1000 pixels de large).
     */
    fun detect(img: Gray, maxHamming: Int = 2, decimate: Int = 0): List<Detection> {
        val dec = if (decimate > 0) decimate else if (max(img.w, img.h) > 1000) 2 else 1
        val work = if (dec == 1) img else shrink(img, dec)
        if (work.w < 4 * TILE || work.h < 4 * TILE) return emptyList()
        val black = threshold(work) ?: return emptyList()
        val out = ArrayList<Detection>()
        for (quad in quads(work.w, work.h, black)) {
            // Pixels de l'image réduite → pixels de l'image entière (centre du pavé de dec × dec pixels).
            val full = quad.map { (x, y) -> (x + 0.5) * dec - 0.5 to (y + 0.5) * dec - 0.5 }
            val refined = refine(img, full, max(2.5, dec * 2.5))?.let { refine(img, it, 2.0) } ?: continue
            decode(img, refined, maxHamming)?.let(out::add)
        }
        // Une même cible trouvée deux fois (taches voisines) : la meilleure lecture reste.
        return out.sortedWith(compareBy({ it.hamming }, { -it.sidePx })).fold(ArrayList()) { kept, d ->
            if (kept.none { k -> k.id == d.id && hypot(k.center.first - d.center.first, k.center.second - d.center.second) < k.sidePx }) kept.add(d)
            kept
        }
    }

    private fun shrink(img: Gray, f: Int): Gray {
        val w = img.w / f; val h = img.h / f
        val out = ByteArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var s = 0
            for (j in 0 until f) for (i in 0 until f) s += img.at(x * f + i, y * f + j)
            out[y * w + x] = (s / (f * f)).toByte()
        }
        return Gray(w, h, out)
    }

    /**
     * Noir / blanc par seuil local : chaque pavé de [TILE] pixels prend pour seuil le milieu entre le plus sombre et le plus clair de
     * son voisinage (3 × 3 pavés). Un pavé sans contraste (intérieur d'un cadre épais, mur uni) reprend le seuil du pavé contrasté le
     * plus proche : l'intérieur d'un grand cadre noir reste noir, sous un éclairage inégal. null si l'image n'a aucun contraste.
     */
    private fun threshold(g: Gray): BooleanArray? {
        val tw = (g.w + TILE - 1) / TILE; val th = (g.h + TILE - 1) / TILE
        val mn = IntArray(tw * th) { 255 }; val mx = IntArray(tw * th)
        for (y in 0 until g.h) { val row = (y / TILE) * tw; for (x in 0 until g.w) { val v = g.at(x, y); val t = row + x / TILE; if (v < mn[t]) mn[t] = v; if (v > mx[t]) mx[t] = v } }
        val thr = IntArray(tw * th) { -1 }
        val queue = IntArray(tw * th); var head = 0; var tail = 0
        for (ty in 0 until th) for (tx in 0 until tw) {
            var lo = 255; var hi = 0
            for (j in max(0, ty - 1)..min(th - 1, ty + 1)) for (i in max(0, tx - 1)..min(tw - 1, tx + 1)) { lo = min(lo, mn[j * tw + i]); hi = max(hi, mx[j * tw + i]) }
            if (hi - lo >= MIN_TILE_CONTRAST) { thr[ty * tw + tx] = (hi + lo) / 2; queue[tail++] = ty * tw + tx }
        }
        if (tail == 0) return null
        while (head < tail) {
            val t = queue[head++]; val tx = t % tw; val ty = t / tw
            if (tx > 0 && thr[t - 1] < 0) { thr[t - 1] = thr[t]; queue[tail++] = t - 1 }
            if (tx < tw - 1 && thr[t + 1] < 0) { thr[t + 1] = thr[t]; queue[tail++] = t + 1 }
            if (ty > 0 && thr[t - tw] < 0) { thr[t - tw] = thr[t]; queue[tail++] = t - tw }
            if (ty < th - 1 && thr[t + tw] < 0) { thr[t + tw] = thr[t]; queue[tail++] = t + tw }
        }
        val black = BooleanArray(g.w * g.h)
        for (y in 0 until g.h) { val row = (y / TILE) * tw; for (x in 0 until g.w) black[y * g.w + x] = g.at(x, y) < thr[row + x / TILE] }
        return black
    }

    /**
     * Taches noires dont l'enveloppe est un quadrilatère : le cadre noir d'une cible, entouré de blanc, forme une seule tache (les
     * cases noires de données le touchent) dont le contour extérieur est le carré du cadre, vu en perspective.
     */
    private fun quads(w: Int, h: Int, black: BooleanArray): List<List<Pair<Double, Double>>> {
        val seen = BooleanArray(w * h)
        val stack = IntArray(w * h)
        val out = ArrayList<List<Pair<Double, Double>>>()
        val rowMin = IntArray(h); val rowMax = IntArray(h)
        for (start in 0 until w * h) {
            if (!black[start] || seen[start]) continue
            var sp = 0; stack[sp++] = start; seen[start] = true
            var count = 0; var x0 = w; var x1 = -1; var y0 = h; var y1 = -1
            while (sp > 0) {
                val p = stack[--sp]; val x = p % w; val y = p / w
                count++
                if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = x + dx; val ny = y + dy
                    if (nx < 0 || ny < 0 || nx >= w || ny >= h) continue
                    val q = ny * w + nx
                    if (black[q] && !seen[q]) { seen[q] = true; stack[sp++] = q }
                }
            }
            val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
            if (bw < MIN_SIDE_PX || bh < MIN_SIDE_PX || count < 0.2 * bw * bh) continue
            if (x0 <= 0 || y0 <= 0 || x1 >= w - 1 || y1 >= h - 1) continue   // cible coupée par le bord de l'image
            // Extrémités de la tache ligne par ligne : seconde passe sur sa boîte (les pixels de la tache y sont « seen » et noirs,
            // mais d'autres taches peuvent s'y trouver : on ne retient que ce qui est relié, par un remplissage borné à la boîte).
            hullOf(w, black, start, x0, y0, x1, y1, rowMin, rowMax)?.let { hull -> quadOf(hull)?.let(out::add) }
        }
        return out
    }

    /** Enveloppe convexe de la tache qui contient [start], par ses extrémités gauche et droite sur chaque ligne de sa boîte. */
    private fun hullOf(w: Int, black: BooleanArray, start: Int, x0: Int, y0: Int, x1: Int, y1: Int, rowMin: IntArray, rowMax: IntArray): List<Pair<Double, Double>>? {
        val bw = x1 - x0 + 1; val bh = y1 - y0 + 1
        val local = BooleanArray(bw * bh)
        val stack = IntArray(bw * bh); var sp = 0
        val s = (start / w - y0) * bw + (start % w - x0)
        stack[sp++] = s; local[s] = true
        for (y in y0..y1) { rowMin[y] = Int.MAX_VALUE; rowMax[y] = -1 }
        while (sp > 0) {
            val p = stack[--sp]; val x = p % bw + x0; val y = p / bw + y0
            if (x < rowMin[y]) rowMin[y] = x; if (x > rowMax[y]) rowMax[y] = x
            for (dy in -1..1) for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = x + dx; val ny = y + dy
                if (nx < x0 || ny < y0 || nx > x1 || ny > y1) continue
                val q = (ny - y0) * bw + (nx - x0)
                if (!local[q] && black[ny * w + nx]) { local[q] = true; stack[sp++] = q }
            }
        }
        val pts = ArrayList<Pair<Double, Double>>(2 * bh)
        for (y in y0..y1) if (rowMax[y] >= 0) { pts.add(rowMin[y].toDouble() to y.toDouble()); if (rowMax[y] != rowMin[y]) pts.add(rowMax[y].toDouble() to y.toDouble()) }
        if (pts.size < 8) return null
        return convexHull(pts)
    }

    private fun cross(o: Pair<Double, Double>, a: Pair<Double, Double>, b: Pair<Double, Double>) =
        (a.first - o.first) * (b.second - o.second) - (a.second - o.second) * (b.first - o.first)

    /** Enveloppe convexe (chaîne monotone d'Andrew), sans point répété. */
    private fun convexHull(points: List<Pair<Double, Double>>): List<Pair<Double, Double>> {
        val p = points.sortedWith(compareBy({ it.first }, { it.second }))
        val hull = ArrayList<Pair<Double, Double>>()
        for (pass in 0..1) {
            val base = hull.size
            for (pt in if (pass == 0) p else p.asReversed()) {
                while (hull.size >= base + 2 && cross(hull[hull.size - 2], hull[hull.size - 1], pt) <= 0) hull.removeAt(hull.size - 1)
                hull.add(pt)
            }
            hull.removeAt(hull.size - 1)
        }
        return hull
    }

    private fun distToSegment(p: Pair<Double, Double>, a: Pair<Double, Double>, b: Pair<Double, Double>): Double {
        val dx = b.first - a.first; val dy = b.second - a.second
        val l2 = dx * dx + dy * dy
        val t = if (l2 <= 0) 0.0 else (((p.first - a.first) * dx + (p.second - a.second) * dy) / l2).coerceIn(0.0, 1.0)
        return hypot(p.first - (a.first + t * dx), p.second - (a.second + t * dy))
    }

    private fun area(poly: List<Pair<Double, Double>>): Double {
        var s = 0.0
        for (i in poly.indices) { val a = poly[i]; val b = poly[(i + 1) % poly.size]; s += a.first * b.second - b.first * a.second }
        return s / 2
    }

    /**
     * Quatre coins d'une enveloppe convexe : le point le plus loin du centre, le plus loin de celui-ci, puis de part et d'autre de
     * cette diagonale le point qui s'en écarte le plus. Refusé si l'enveloppe ne colle pas au quadrilatère (tache quelconque).
     */
    private fun quadOf(hull: List<Pair<Double, Double>>): List<Pair<Double, Double>>? {
        if (hull.size < 4) return null
        val cx = hull.sumOf { it.first } / hull.size; val cy = hull.sumOf { it.second } / hull.size
        val i0 = hull.indices.maxBy { hypot(hull[it].first - cx, hull[it].second - cy) }
        val i1 = hull.indices.maxBy { hypot(hull[it].first - hull[i0].first, hull[it].second - hull[i0].second) }
        val i2 = hull.indices.maxBy { cross(hull[i0], hull[i1], hull[it]) }
        val i3 = hull.indices.minBy { cross(hull[i0], hull[i1], hull[it]) }
        val idx = listOf(i0, i1, i2, i3).distinct().sorted()
        if (idx.size != 4) return null
        val quad = idx.map { hull[it] }
        val sides = (0 until 4).map { hypot(quad[(it + 1) % 4].first - quad[it].first, quad[(it + 1) % 4].second - quad[it].second) }
        if (sides.min() < MIN_SIDE_PX || sides.min() < 0.15 * sides.max()) return null
        val tol = max(1.5, 0.04 * sides.max())
        for (p in hull) if ((0 until 4).minOf { distToSegment(p, quad[it], quad[(it + 1) % 4]) } > tol) return null
        val aq = abs(area(quad)); val ah = abs(area(hull))
        if (aq < MIN_SIDE_PX * MIN_SIDE_PX || ah < 0.9 * aq) return null
        // Sens horaire à l'écran (y vers le bas), pour ne jamais lire une cible en miroir.
        return if (area(quad) > 0) quad else quad.asReversed()
    }

    /**
     * Bords mesurés sur l'image entière : le long de chaque côté, on cherche en travers la plus forte montée noir → blanc (au dixième
     * de pixel), puis on ajuste une droite sur ces points ; les coins sont les croisements des droites. null si un bord est illisible.
     */
    private fun refine(img: Gray, quad: List<Pair<Double, Double>>, reach: Double): List<Pair<Double, Double>>? {
        val cx = quad.sumOf { it.first } / 4; val cy = quad.sumOf { it.second } / 4
        val lines = ArrayList<DoubleArray>(4)   // droite : point (x, y) et direction (dx, dy)
        for (e in 0 until 4) {
            val a = quad[e]; val b = quad[(e + 1) % 4]
            val len = hypot(b.first - a.first, b.second - a.second)
            if (len < 6) return null
            val ux = (b.first - a.first) / len; val uy = (b.second - a.second) / len
            var nx = -uy; var ny = ux
            val mx = (a.first + b.first) / 2; val my = (a.second + b.second) / 2
            if ((mx - cx) * nx + (my - cy) * ny < 0) { nx = -nx; ny = -ny }   // normale vers l'extérieur du cadre
            val n = min(64, max(6, (len * 0.8).toInt()))
            val px = ArrayList<Double>(n); val py = ArrayList<Double>(n)
            for (i in 0 until n) {
                val t = 0.1 + 0.8 * (i + 0.5) / n
                val sx = a.first + (b.first - a.first) * t; val sy = a.second + (b.second - a.second) * t
                var best = Double.NEGATIVE_INFINITY; var bestD = 0.0
                var d = -reach
                val grads = ArrayList<Double>()
                while (d <= reach + 1e-9) {
                    val g = img.sample(sx + nx * (d + 0.75), sy + ny * (d + 0.75)) - img.sample(sx + nx * (d - 0.75), sy + ny * (d - 0.75))
                    grads.add(g); if (g > best) { best = g; bestD = d }
                    d += 0.5
                }
                if (best < 12) continue
                val k = ((bestD + reach) / 0.5 + 0.5).toInt()
                if (k > 0 && k < grads.size - 1) {
                    val den = grads[k - 1] - 2 * grads[k] + grads[k + 1]
                    if (den < -1e-9) bestD += 0.5 * (0.5 * (grads[k - 1] - grads[k + 1]) / den).coerceIn(-1.0, 1.0)
                }
                px.add(sx + nx * bestD); py.add(sy + ny * bestD)
            }
            lines.add(fitLine(px, py) ?: return null)
        }
        val out = ArrayList<Pair<Double, Double>>(4)
        for (e in 0 until 4) out.add(intersect(lines[(e + 3) % 4], lines[e]) ?: return null)
        // Un coin qui s'est éloigné de plus que la zone de recherche : bord accroché à autre chose que le cadre.
        for (e in 0 until 4) if (hypot(out[e].first - quad[e].first, out[e].second - quad[e].second) > 3 * reach + 2) return null
        return out
    }

    /** Droite des moindres carrés (distances perpendiculaires), les points les plus écartés étant retirés une fois. */
    private fun fitLine(xs: List<Double>, ys: List<Double>): DoubleArray? {
        if (xs.size < 5) return null
        fun fit(idx: List<Int>): DoubleArray {
            val mx = idx.sumOf { xs[it] } / idx.size; val my = idx.sumOf { ys[it] } / idx.size
            var sxx = 0.0; var sxy = 0.0; var syy = 0.0
            for (i in idx) { val dx = xs[i] - mx; val dy = ys[i] - my; sxx += dx * dx; sxy += dx * dy; syy += dy * dy }
            val ang = 0.5 * kotlin.math.atan2(2 * sxy, sxx - syy)
            return doubleArrayOf(mx, my, kotlin.math.cos(ang), kotlin.math.sin(ang))
        }
        val all = xs.indices.toList()
        val l = fit(all)
        val res = all.map { abs((xs[it] - l[0]) * -l[3] + (ys[it] - l[1]) * l[2]) }
        val limit = 2 * res.sorted()[res.size / 2] + 0.5
        val kept = all.filter { res[it] <= limit }
        return if (kept.size < 5) null else fit(kept)
    }

    private fun intersect(a: DoubleArray, b: DoubleArray): Pair<Double, Double>? {
        val den = a[2] * b[3] - a[3] * b[2]
        if (abs(den) < 1e-9) return null
        val t = ((b[0] - a[0]) * b[3] - (b[1] - a[1]) * b[2]) / den
        return a[0] + a[2] * t to a[1] + a[3] * t
    }

    /** Homographie carré [0, n]² → image, par ses quatre coins ; renvoie (x, y) → pixel. null si les coins sont dégénérés. */
    private fun homography(n: Double, c: List<Pair<Double, Double>>): ((Double, Double) -> Pair<Double, Double>)? {
        val src = listOf(0.0 to 0.0, n to 0.0, n to n, 0.0 to n)
        val m = Array(8) { DoubleArray(9) }
        for (i in 0 until 4) {
            val (x, y) = src[i]; val (u, v) = c[i]
            m[2 * i] = doubleArrayOf(x, y, 1.0, 0.0, 0.0, 0.0, -u * x, -u * y, u)
            m[2 * i + 1] = doubleArrayOf(0.0, 0.0, 0.0, x, y, 1.0, -v * x, -v * y, v)
        }
        for (col in 0 until 8) {
            var piv = col
            for (r in col + 1 until 8) if (abs(m[r][col]) > abs(m[piv][col])) piv = r
            if (abs(m[piv][col]) < 1e-12) return null
            val t = m[col]; m[col] = m[piv]; m[piv] = t
            for (r in 0 until 8) { if (r == col) continue; val f = m[r][col] / m[col][col]; for (k in col until 9) m[r][k] -= f * m[col][k] }
        }
        val h = DoubleArray(8) { m[it][8] / m[it][it] }
        return { x, y -> val d = h[6] * x + h[7] * y + 1.0; (h[0] * x + h[1] * y + h[2]) / d to (h[3] * x + h[4] * y + h[5]) / d }
    }

    /** Lecture des cases : niveaux noir (cadre) et blanc (anneau) mesurés sur la cible elle-même, puis code dans les quatre orientations. */
    private fun decode(img: Gray, corners: List<Pair<Double, Double>>, maxHamming: Int): Detection? {
        val n = Tag36h11.BORDER_CELLS
        val hg = homography(n.toDouble(), corners) ?: return null
        val cellPx = (0 until 4).sumOf { hypot(corners[(it + 1) % 4].first - corners[it].first, corners[(it + 1) % 4].second - corners[it].second) } / (4 * n)
        // Une case large de plusieurs pixels est moyennée sur cinq points : moins sensible au grain et aux reflets.
        val offsets = if (cellPx >= 4) listOf(0.0 to 0.0, -0.2 to -0.2, 0.2 to -0.2, -0.2 to 0.2, 0.2 to 0.2) else listOf(0.0 to 0.0)
        fun cell(col: Double, row: Double): Double = offsets.sumOf { (dx, dy) -> hg(col + 0.5 + dx, row + 0.5 + dy).let { (x, y) -> img.sample(x, y) } } / offsets.size
        var blackSum = 0.0; var whiteSum = 0.0; var nb = 0; var nw = 0
        val border = ArrayList<Double>(28)
        for (i in 0 until n) for (j in 0 until n) if (i == 0 || j == 0 || i == n - 1 || j == n - 1) { val v = cell(i.toDouble(), j.toDouble()); border.add(v); blackSum += v; nb++ }
        for (i in -1..n) for (j in -1..n) if (i == -1 || j == -1 || i == n || j == n) {
            val (x, y) = hg(i + 0.5, j + 0.5)
            if (x < 0 || y < 0 || x > img.w - 1 || y > img.h - 1) continue
            whiteSum += img.sample(x, y); nw++
        }
        if (nw < 12) return null
        val blackLevel = blackSum / nb; val whiteLevel = whiteSum / nw
        if (whiteLevel - blackLevel < MIN_TAG_CONTRAST) return null
        val thr = (whiteLevel + blackLevel) / 2
        if (border.count { it > thr } > 3) return null
        val bits = Array(n) { BooleanArray(n) }
        for (row in 1 until n - 1) for (col in 1 until n - 1) bits[row][col] = cell(col.toDouble(), row.toDouble()) > thr
        var best: Triple<Int, Int, Int>? = null   // id, erreurs, quarts de tour
        for (rot in 0 until 4) {
            var code = 0L
            for (i in 0 until Tag36h11.BITS) {
                // Case de la cible → case lue, après [rot] quarts de tour horaires (col, row) → (n − 1 − row, col).
                var c = Tag36h11.BIT_X[i]; var r = Tag36h11.BIT_Y[i]
                repeat(rot) { val t = c; c = n - 1 - r; r = t }
                code = (code shl 1) or (if (bits[r][c]) 1L else 0L)
            }
            for (id in Tag36h11.CODES.indices) {
                val e = java.lang.Long.bitCount(code xor Tag36h11.CODES[id])
                if (e <= maxHamming && (best == null || e < best.second)) best = Triple(id, e, rot)
            }
        }
        val (id, err, rot) = best ?: return null
        // Le coin haut-gauche de la cible est, à l'écran, le coin du carré lu atteint après [rot] quarts de tour.
        val ordered = (0 until 4).map { corners[(it + rot) % 4] }
        return Detection(id, err, ordered, whiteLevel - blackLevel)
    }

    /** Coins du cadre noir sur la feuille (m), dans l'ordre de [Detection.corners] ; x à droite, y vers le bas, origine au centre. */
    fun sheetCorners(borderSideM: Double): List<Pair<Double, Double>> {
        val s = borderSideM / 2
        return listOf(-s to -s, s to -s, s to s, -s to s)
    }

    /** Racine carrée de la moyenne des carrés des écarts entre deux listes de coins (pixels) ; pour les essais. */
    fun cornerRms(a: List<Pair<Double, Double>>, b: List<Pair<Double, Double>>): Double =
        sqrt(a.indices.sumOf { val dx = a[it].first - b[it].first; val dy = a[it].second - b[it].second; dx * dx + dy * dy } / a.size)
}
