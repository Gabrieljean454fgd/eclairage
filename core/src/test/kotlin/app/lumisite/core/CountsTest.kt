package app.lumisite.core

import app.lumisite.core.model.SurveyEvent
import app.lumisite.core.model.TrackingState
import app.lumisite.core.survey.Counts
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals

class CountsTest {
    private fun srv(id: String, niveau: String?, piece: String?, quantite: Int? = null, supersedes: String? = null, deleted: Boolean? = null) = SurveyEvent(
        id = id, t = Fixtures.stamp(1), kind = "spot", tracking = TrackingState.TRACKING, positionSource = "MANUAL_MAP",
        payload = buildJsonObject { put("details", buildJsonObject {
            niveau?.let { put("niveau", it) }; piece?.let { put("piece", it) }; quantite?.let { put("quantite", it) }
        }) }, supersedes = supersedes, deleted = deleted,
    )

    @Test fun countsPerLevelAndRoomWithQuantityEditsAndDeletions() {
        val ev = listOf(
            srv("a", "RDC", "Accueil", quantite = 13),
            srv("b", "RDC", "Accueil"),
            srv("c", "N-1", "Cave"),
            srv("d", null, null),
            srv("e", "RDC", "Bureau"), srv("e2", "RDC", "Bureau", supersedes = "e", deleted = true),
            srv("f", "RDC", "Cave"), srv("f2", "N-1", "Cave", quantite = 2, supersedes = "f"),
        )
        val c = Counts.byLevelAndRoom(ev)
        assertEquals(listOf("N-1", "RDC", null), c.map { it.niveau }, "alphabétique, non renseigné en dernier")
        assertEquals(listOf(Counts.Room("Cave", 3)), c[0].rooms)
        assertEquals(14, c[1].total)
        assertEquals(listOf(Counts.Room(null, 1)), c[2].rooms)
        assertEquals(18, Counts.total(ev))
    }
}
