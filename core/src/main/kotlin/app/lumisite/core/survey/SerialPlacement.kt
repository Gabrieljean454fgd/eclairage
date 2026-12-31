package app.lumisite.core.survey

import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.hypot

/** Pose en série A → B (lot A8) : positions plan régulièrement réparties. Spécification : docs/SPEC_GAINS_TERRAIN.md § 1. */
object SerialPlacement {
    const val MIN_COUNT = 2
    const val MAX_COUNT = 200
    const val MIN_DISTANCE_M = 0.3
    const val MIN_SPACING_M = 0.3
    const val MAX_COORD_M = 100_000.0

    enum class Reason { COORD, COUNT, DISTANCE, SPACING }

    sealed interface Result {
        data class Ok(val points: List<Pair<Double, Double>>) : Result
        data class Refused(val reason: Reason) : Result
    }

    /** Détails communs d'une série : sans `quantite` (sinon `Counts.total` compterait n × q) ni `numero_point` (jamais le même numéro pour tous). */
    fun detailsForSeries(details: kotlinx.serialization.json.JsonObject?): kotlinx.serialization.json.JsonObject? =
        details?.let { d -> kotlinx.serialization.json.JsonObject(d.filterKeys { it != "quantite" && it != "numero_point" }) }?.takeIf { it.isNotEmpty() }

    /** Un relevé à créer : position plan et détails (sans `quantite`, avec `numero_point` si la numérotation automatique est demandée). */
    data class Draft(val e: Double, val n: Double, val details: kotlinx.serialization.json.JsonObject?)

    /**
     * Les n relevés d'une série, que le contrôleur crée un par un par le chemin « point carte ». [existingNumbers] non nul :
     * chaque relevé reçoit `numero_point` = suite des numéros existants (les n numéros se suivent).
     */
    fun drafts(points: List<Pair<Double, Double>>, details: kotlinx.serialization.json.JsonObject?, existingNumbers: List<String?>? = null): List<Draft> {
        val base = detailsForSeries(details)
        val numbers = existingNumbers?.toMutableList()
        return points.map { (e, n) ->
            val d = if (numbers == null) base else {
                val num = PointNumbers.next(numbers); numbers += num
                kotlinx.serialization.json.JsonObject((base ?: kotlinx.serialization.json.JsonObject(emptyMap())) + ("numero_point" to kotlinx.serialization.json.JsonPrimitive(num)))
            }
            Draft(e, n, d)
        }
    }

    private fun refused(r: Reason): Result = Result.Refused(r)

    private fun badCoord(p: Pair<Double, Double>) =
        !p.first.isFinite() || !p.second.isFinite() || abs(p.first) > MAX_COORD_M || abs(p.second) > MAX_COORD_M

    fun byCount(a: Pair<Double, Double>, b: Pair<Double, Double>, n: Int): Result {
        if (badCoord(a) || badCoord(b)) return refused(Reason.COORD)
        if (n < MIN_COUNT || n > MAX_COUNT) return refused(Reason.COUNT)
        val d = hypot(b.first - a.first, b.second - a.second)
        if (d < MIN_DISTANCE_M) return refused(Reason.DISTANCE)
        if (d / (n - 1) < MIN_SPACING_M) return refused(Reason.SPACING)
        return Result.Ok((0 until n).map { i -> lerp(a, b, i.toDouble() / (n - 1)) }.let { fixEnds(it, a, b) })
    }

    /** Nombre d'objets pour un pas donné (B inclus seulement si d est un multiple du pas) ; null si le pas est invalide. */
    fun countForSpacing(distanceM: Double, spacingM: Double): Int? {
        if (!distanceM.isFinite() || !spacingM.isFinite() || spacingM <= 0.0) return null
        return floor(distanceM / spacingM + 1e-9).toInt() + 1
    }

    fun bySpacing(a: Pair<Double, Double>, b: Pair<Double, Double>, spacingM: Double): Result {
        if (badCoord(a) || badCoord(b)) return refused(Reason.COORD)
        val d = hypot(b.first - a.first, b.second - a.second)
        if (d < MIN_DISTANCE_M) return refused(Reason.DISTANCE)
        if (!spacingM.isFinite() || spacingM < MIN_SPACING_M) return refused(Reason.SPACING)
        val n = countForSpacing(d, spacingM) ?: return refused(Reason.SPACING)
        if (n > MAX_COUNT) return refused(Reason.COUNT)
        return Result.Ok((0 until n).map { i -> lerp(a, b, i * spacingM / d) })
    }

    private fun lerp(a: Pair<Double, Double>, b: Pair<Double, Double>, t: Double) =
        (a.first + (b.first - a.first) * t) to (a.second + (b.second - a.second) * t)

    /** Extrémités exactes (pas d'erreur d'arrondi sur A et B). */
    private fun fixEnds(l: List<Pair<Double, Double>>, a: Pair<Double, Double>, b: Pair<Double, Double>) =
        l.mapIndexed { i, p -> if (i == 0) a else if (i == l.lastIndex) b else p }
}
