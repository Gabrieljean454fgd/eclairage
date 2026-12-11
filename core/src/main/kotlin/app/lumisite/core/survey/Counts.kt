package app.lumisite.core.survey

import app.lumisite.core.compute.SurveyPositions
import app.lumisite.core.model.SessionEvent
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/**
 * Compteurs par niveau puis par pièce (retour chantier 07/12, lot A4), même règle que l'iPad (`Counting.swift`) :
 * objets dans leur dernière version, supprimés exclus ; `quantite` absente = 1 ; niveau ou pièce absents = null
 * (« non renseigné »), triés en dernier ; valeurs nommées par ordre alphabétique.
 */
object Counts {
    data class Room(val piece: String?, val total: Int)
    data class Level(val niveau: String?, val total: Int, val rooms: List<Room>)

    fun byLevelAndRoom(events: List<SessionEvent>): List<Level> {
        val table = LinkedHashMap<String?, LinkedHashMap<String?, Int>>()
        for (s in SurveyPositions.current(events)) {
            val d = s.payload?.get("details") as? JsonObject
            fun text(k: String) = runCatching { d?.get(k)?.jsonPrimitive?.contentOrNull }.getOrNull()?.trim()?.ifEmpty { null }
            val q = runCatching { d?.get("quantite")?.jsonPrimitive?.intOrNull }.getOrNull()?.takeIf { it >= 1 } ?: 1
            val rooms = table.getOrPut(text("niveau")) { LinkedHashMap() }
            val piece = text("piece")
            rooms[piece] = (rooms[piece] ?: 0) + q
        }
        val order = compareBy<String?>({ it == null }, { it ?: "" })
        return table.keys.sortedWith(order).map { n ->
            val rooms = table.getValue(n)
            Level(n, rooms.values.sum(), rooms.keys.sortedWith(order).map { Room(it, rooms.getValue(it)) })
        }
    }

    fun total(events: List<SessionEvent>): Int = byLevelAndRoom(events).sumOf { it.total }
}
