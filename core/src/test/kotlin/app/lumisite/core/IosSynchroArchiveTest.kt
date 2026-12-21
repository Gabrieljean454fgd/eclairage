package app.lumisite.core

import app.lumisite.core.sync.SynchroArchive
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Relit avec `SynchroArchive.open` d'Android l'archive de synchro écrite par l'esclave iOS (ios/LumiSiteCore).
 * Sans la variable LUMISITE_VISITE_IOS (CI Android ordinaire), le test ne fait rien.
 */
class IosSynchroArchiveTest {
    @Test
    fun `une archive de synchro ecrite par l'iPhone se relit`() {
        val parent = System.getenv("LUMISITE_VISITE_IOS") ?: return
        val dir = File(parent, "synchro-ios")
        val a = SynchroArchive.open(dir)
        assertNotNull(a, "synchro_header.json illisible")
        assertEquals("esclave", a.header.role)
        assertEquals("Pixel maître", a.header.masterName)
        assertEquals("visite-test", a.header.visitId)
        assertEquals(-1_500_000L, a.header.clockOffsetNs)
        assertEquals("ios-tb", a.header.timeBaseId)
        assertTrue(a.isStopped(), "la mention « synchro arrêtée » doit être relue")
        assertTrue(a.journalLines().any { it.contains("\"quoi\":\"synchro arrêtée\"") })
        assertEquals(3, a.sensorLines().size)
        assertTrue(SynchroArchive.resumableDirs(File(parent), System.currentTimeMillis()).isEmpty())
        a.close()
        File(parent, "synchro.ok").writeText("ok")
    }
}
