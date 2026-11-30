package app.lumisite.core
import app.lumisite.core.sync.ClockSample
import app.lumisite.core.sync.Link
import app.lumisite.core.sync.Peer
import app.lumisite.core.sync.SyncDisplay
import app.lumisite.core.sync.SyncDisplay.Tone
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SyncPrecisionTest {
    @Test
    fun precisionLine() {
        assertEquals("Précision horloge : aucun esclave connecté", SyncDisplay.precisionText(emptyList()))
        assertEquals("Précision horloge : 2 esclave(s), pas encore aligné(s), décalage inconnu", SyncDisplay.precisionText(listOf(null, null)))
        assertEquals("Précision horloge : 1/2 esclave(s) aligné(s), incertitude max ± 3,5 ms", SyncDisplay.precisionText(listOf(3_500_000L, null)))
    }
}
