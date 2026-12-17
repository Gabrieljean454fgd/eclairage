package app.lumisite.core

import app.lumisite.core.geo.Vec2
import app.lumisite.core.position.CalibrationTexts
import app.lumisite.core.position.ControlPoint
import app.lumisite.core.position.ControlPointCheck
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Textes v324 (version par défaut, à ajuster) ; coordonnées SYNTHÉTIQUES. */
class CalibrationTextsTest {
    private fun p(id: String, local: Double, map: Double) = ControlPoint(id, 0L, Vec2(local, 0.0), Vec2(map, 0.0))
    private val label: (ControlPoint) -> String = { "1 (calibrage)" }

    @Test fun orientationTexts() {
        assertEquals("Position recalée, orientation inconnue : montrez ou touchez un 2e point à plus de 2 m.", CalibrationTexts.ORIENTATION_UNKNOWN_MESSAGE)
        assertEquals("Orientation inconnue · 2e point", CalibrationTexts.ORIENTATION_UNKNOWN_CUE)
    }

    @Test fun aTapFarBeyondThePhoneMovementIsExplainedAsTooFar() {
        val r = assertNotNull(ControlPointCheck.refusal(listOf(p("a", 0.0, 0.0)), p("b", 10.6, 38.2), label))
        assertEquals("Point carte à 38,2 m du point 1 (calibrage), alors que le téléphone n'a bougé que de 10,6 m : le point touché est sans doute trop loin. " +
            "Touchez-le plus près de l'endroit où vous êtes.", r.message)
        assertTrue(r.overridable, "le critère de refus ne change pas : toujours forçable")
    }

    @Test fun otherContradictionsKeepTheUsualMessage() {
        // 12 m mesurés contre 18 m sur la carte : contradictoire (écart > 3 m et > 30 %) mais pas « très loin » (6 m < 10 m).
        val r = assertNotNull(ControlPointCheck.refusal(listOf(p("a", 0.0, 0.0)), p("b", 12.0, 18.0), label))
        assertTrue(r.message.startsWith("Correspondance contradictoire avec le point 1 (calibrage)"), r.message)
    }

    @Test fun refusalCriteriaAreUnchanged() {
        assertNull(ControlPointCheck.refusal(listOf(p("a", 0.0, 0.0)), p("b", 10.0, 11.0), label))
        assertNotNull(ControlPointCheck.refusal(listOf(p("a", 0.0, 0.0)), p("b", 10.0, 15.0), label))
    }
}
