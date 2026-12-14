package app.lumisite.core

import app.lumisite.core.map.ScaleZoom
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScaleZoomTest {
    @Test fun pixel7ToulouseGivesTwentyMetreScaleBar() {
        val z = ScaleZoom.zoomForInch(43.587, 416f)
        assertTrue(z in 20.5..21.5, "zoom $z")
        // Un pouce d'écran = 22 m : la barre d'échelle osmdroid (≤ 1 pouce, valeurs 10/20/50) affiche 20 m.
        assertEquals(22.0, ScaleZoom.inchMetres(43.587, 416f, z), 0.01)
    }
    @Test fun oldFixedZoomsGaveAScaleBarOfHundredsOfMetres() {
        // Régression A1 : le zoom fixe 18 / 19 donnait 90 à 170 m au pouce, pas ~20 m.
        assertTrue(ScaleZoom.inchMetres(46.6, 416f, 19.0) > 80.0)
        assertTrue(ScaleZoom.inchMetres(46.6, 416f, 18.0) > 160.0)
    }
    @Test fun denserScreenNeedsHigherZoomAndIsClamped() {
        assertTrue(ScaleZoom.zoomForInch(45.0, 560f) > ScaleZoom.zoomForInch(45.0, 320f))
        assertTrue(ScaleZoom.zoomForInch(0.0, 800f, 0.001) <= 26.0)
        assertEquals(ScaleZoom.zoomForInch(45.0, 320f), ScaleZoom.zoomForInch(45.0, 0f), 1e-9)
    }
}
