package app.lumisite.core

import app.lumisite.core.survey.SerialPlacement
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SerialPlacementDetailsTest {
    @Test fun quantityIsDroppedFromSeriesDetails() {
        val d = buildJsonObject { put("quantite", JsonPrimitive(3)); put("etat", JsonPrimitive("en service")) }
        val out = SerialPlacement.detailsForSeries(d)!!
        assertNull(out["quantite"]); assertEquals("en service", (out["etat"] as JsonPrimitive).content)
    }
    @Test fun onlyQuantityGivesNull() {
        assertNull(SerialPlacement.detailsForSeries(buildJsonObject { put("quantite", JsonPrimitive(2)) }))
        assertNull(SerialPlacement.detailsForSeries(null))
    }
}
