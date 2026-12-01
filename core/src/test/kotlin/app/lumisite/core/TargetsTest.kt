package app.lumisite.core

import app.lumisite.core.compute.Targets
import app.lumisite.core.compute.V3
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class TargetsTest {
    @Test fun parsesLumisiteTargetsOnly() {
        assertEquals("C07", Targets.parse("LUMISITE-CIBLE:C07"))
        assertEquals("C07", Targets.parse(" lumisite-cible:c07 "))
        assertNull(Targets.parse("https://example.com"))
        assertNull(Targets.parse("LUMISITE-CIBLE:"))
        assertNull(Targets.parse("LUMISITE-CIBLE:C 7"))
        assertEquals("C12", Targets.idOfAimSource(Targets.aimSource("C12")))
        assertNull(Targets.idOfAimSource("AR_PLANE"))
    }

    @Test fun poseIsTheCentreOfA20cmQrOnTheFloor() {
        // QR de 20 cm posé au sol (y = -1,4), centres des motifs de repérage à 3,5 modules (25 modules) des coins.
        val c = 0.2 * 3.5 / 25
        val tl = V3(0.0 + c, -1.4, -2.0 + c); val tr = V3(0.2 - c, -1.4, -2.0 + c); val bl = V3(0.0 + c, -1.4, -1.8 - c)
        val p = assertNotNull(Targets.pose(bl, tl, tr))
        assertEquals(0.1, p.center.x, 1e-9); assertEquals(-1.9, p.center.z, 1e-9)
        assertEquals(1.0, p.xAxis.x, 1e-9)
    }

    @Test fun rejectsAProjectionThatIsNotSquare() {
        assertNull(Targets.pose(V3(0.0, 0.0, 1.0), V3(0.0, 0.0, 0.0), V3(0.2, 0.0, 0.0)))
    }

    @Test fun stableNeedsThreeCloseSightings() {
        assertNull(Targets.stable(listOf(V3(0.0, 0.0, 0.0), V3(0.01, 0.0, 0.0))))
        assertNotNull(Targets.stable(listOf(V3(0.0, 0.0, 0.0), V3(0.01, 0.0, 0.0), V3(0.0, 0.0, 0.02))))
        assertNull(Targets.stable(listOf(V3(0.0, 0.0, 0.0), V3(0.3, 0.0, 0.0), V3(0.0, 0.0, 0.02))))
    }

    @Test fun trackingLossDiscardsSightingsInTheOldFrame() {
        val sightings = Targets.Sightings()
        val before = V3(0.0, 0.0, 0.0)
        val after = V3(3.0, 0.0, 0.0)
        repeat(3) { sightings.add("C03", before, it * 400L) }
        sightings.clear()
        assertNull(sightings.add("C03", after, 1_200))
        assertNull(sightings.add("C03", after, 1_600))
        assertEquals(after, sightings.add("C03", after, 2_000))
    }

    @Test fun staleSightingsDoNotCompleteANewDetection() {
        val sightings = Targets.Sightings()
        val center = V3(1.0, 0.0, -1.0)
        sightings.add("C01", center, 0)
        sightings.add("C01", center, 400)
        assertNull(sightings.add("C01", center, 2_000))
        assertNull(sightings.add("C01", center, 2_400))
        assertEquals(center, sightings.add("C01", center, 2_800))
        assertNull(sightings.add("C02", center, 3_200))
    }
}
