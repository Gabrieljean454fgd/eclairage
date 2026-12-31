package app.lumisite.core

import app.lumisite.core.survey.SerialPlacement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SerialPlacementDetailsTest {
    @Test fun quantityIsDroppedFromSeriesDetails() {
        val d = buildJsonObject { put("quantite", JsonPrimitive(3)); put("etat", JsonPrimitive("en service")) }
        val out = SerialPlacement.detailsForSeries(d)!!
        assertNull(out["quantite"]); assertEquals("en service", (out["etat"] as JsonPrimitive).content)
    }
    @Test fun pointNumberIsNeverCopiedToTheWholeSeries() {
        val d = buildJsonObject { put("numero_point", JsonPrimitive("P7")); put("etat", JsonPrimitive("en service")) }
        assertNull(SerialPlacement.detailsForSeries(d)!!["numero_point"])
        val drafts = SerialPlacement.drafts(listOf(0.0 to 0.0, 1.0 to 0.0), d, null)
        assertEquals(listOf(null, null), drafts.map { it.details!!["numero_point"] })
    }
    @Test fun onlyQuantityGivesNull() {
        assertNull(SerialPlacement.detailsForSeries(buildJsonObject { put("quantite", JsonPrimitive(2)) }))
        assertNull(SerialPlacement.detailsForSeries(null))
    }
}

class SerialPlacementLoopTest {
    private fun events(drafts: List<SerialPlacement.Draft>) = drafts.mapIndexed { i, d ->
        app.lumisite.core.model.SurveyEvent(id = "s$i", t = Fixtures.stamp(1), kind = "spot", tracking = app.lumisite.core.model.TrackingState.TRACKING,
            positionSource = "MANUAL_MAP", payload = buildJsonObject { d.details?.let { put("details", it) } })
    }

    @Test fun seriesOfFiveCountsFiveEvenWhenTheFormHadAQuantity() {
        val pts = (SerialPlacement.byCount(0.0 to 0.0, 10.0 to 0.0, 5) as SerialPlacement.Result.Ok).points
        val details = buildJsonObject { put("quantite", JsonPrimitive(4)); put("niveau", JsonPrimitive("RDC")) }
        val drafts = SerialPlacement.drafts(pts, details)
        assertEquals(5, drafts.size)
        assertEquals(5, app.lumisite.core.survey.Counts.total(events(drafts)))
        assertEquals(pts, drafts.map { it.e to it.n })
    }

    @Test fun autoNumbersFollowTheExistingOnes() {
        val drafts = SerialPlacement.drafts(listOf(0.0 to 0.0, 1.0 to 0.0, 2.0 to 0.0), null, listOf("P07", "P08"))
        assertEquals(listOf("P09", "P10", "P11"), drafts.map { (it.details!!["numero_point"] as JsonPrimitive).content })
    }
}
