package app.lumisite.core.survey

/** Numéro de point automatique : suite du dernier numéro saisi. Spécification : docs/SPEC_GAINS_TERRAIN.md § 3. */
object PointNumbers {
    private const val MAX_DIGITS = 9
    private val PATTERN = Regex("^(.*\\D)?(\\d+)$")

    private data class Parsed(val prefix: String, val digits: String)

    private fun parse(s: String?): Parsed? {
        val m = PATTERN.matchEntire(s?.trim().orEmpty()) ?: return null
        val digits = m.groupValues[2]
        return if (digits.length > MAX_DIGITS) null else Parsed(m.groupValues[1], digits)
    }

    fun next(existing: List<String?>, defaultPrefix: String = ""): String {
        val valid = existing.mapNotNull(::parse)
        val last = valid.lastOrNull() ?: return defaultPrefix + "1"
        val same = valid.filter { it.prefix == last.prefix }
        val max = same.maxOf { it.digits.toLong() }
        return last.prefix + (max + 1).toString().padStart(last.digits.length, '0')
    }
}
