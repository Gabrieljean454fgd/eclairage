package app.lumisite.core.survey

import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.model.SessionEvent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonPrimitive

/** Contrôle avant de partir : relevés sans photo, puissance ou état, par zone (niveau, pièce). Spécification : docs/SPEC_GAINS_TERRAIN.md § 2. */
object PreDepartureCheck {
    data class Item(val id: String, val niveau: String?, val piece: String?, val hasPhoto: Boolean, val puissanceW: Double?, val etat: String?)
    data class Row(val niveau: String?, val piece: String?, val total: Int, val sansPhoto: Int, val sansPuissance: Int, val sansEtat: Int, val incomplets: Int, val ids: List<String>)
    data class Report(val rows: List<Row>) { val allComplete: Boolean get() = rows.isEmpty() }

    private fun noPower(p: Double?) = p == null || !p.isFinite() || p <= 0.0

    fun check(items: List<Item>): Report {
        val order = compareBy<String?>({ it == null }, { it ?: "" })
        val zones = items.groupBy { it.niveau?.trim()?.ifEmpty { null } to it.piece?.trim()?.ifEmpty { null } }
        val rows = zones.entries
            .sortedWith(compareBy<Map.Entry<Pair<String?, String?>, List<Item>>, String?>(order) { it.key.first }.thenBy(order) { it.key.second })
            .mapNotNull { (key, list) ->
                val bad = list.filter { !it.hasPhoto || noPower(it.puissanceW) || it.etat.isNullOrBlank() }
                if (bad.isEmpty()) null
                else Row(key.first, key.second, list.size, list.count { !it.hasPhoto }, list.count { noPower(it.puissanceW) },
                    list.count { it.etat.isNullOrBlank() }, bad.size, bad.map { it.id })
            }
        return Report(rows)
    }

    /** Éléments depuis le journal : relevés courants, dans l'ordre de création. */
    fun items(events: List<SessionEvent>): List<Item> = SurveyPositions.current(events).map { s ->
        val d = s.payload?.get("details") as? JsonObject
        fun text(k: String) = runCatching { d?.get(k)?.jsonPrimitive?.contentOrNull }.getOrNull()?.trim()?.ifEmpty { null }
        Item(s.id, text("niveau"), text("piece"), s.attachments.any { it.mediaType.startsWith("image/") },
            runCatching { d?.get("puissance_W")?.jsonPrimitive?.doubleOrNull }.getOrNull(), text("etat"))
    }
}
