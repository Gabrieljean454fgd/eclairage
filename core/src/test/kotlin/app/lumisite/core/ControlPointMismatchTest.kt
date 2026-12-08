package app.lumisite.core

import app.lumisite.core.geo.Vec2
import app.lumisite.core.position.ControlPoint
import app.lumisite.core.position.ControlPointCheck
import kotlin.test.Test
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class ControlPointMismatchTest {
    private fun p(x: Double, mapX: Double, reloc: Boolean = false) = ControlPoint("p", 0L, Vec2(x, 0.0), Vec2(mapX, 0.0), reloc)

    @Test fun recalageNonSignale() = assertNull(ControlPointCheck.mismatch(p(0.0, 0.0), p(3.57, 4.91, reloc = true)))

    @Test fun ecartNetSignale() = assertNotNull(ControlPointCheck.mismatch(p(0.0, 0.0), p(3.57, 4.91)))
    @Test fun petitEcartTolere() = assertNull(ControlPointCheck.mismatch(p(0.0, 0.0), p(4.5, 4.9)))
    @Test fun pointsProchesToleres() = assertNull(ControlPointCheck.mismatch(p(0.0, 0.0), p(1.0, 1.45)))
}
