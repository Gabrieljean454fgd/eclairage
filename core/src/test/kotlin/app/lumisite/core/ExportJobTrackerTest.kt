package app.lumisite.core

import app.lumisite.core.export.ExportJobTracker
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExportJobTrackerTest {
    @Test fun jobSurvivesScreenRecreationAndReattachedScreenSeesProgressAndResult() {
        val t = ExportJobTracker()
        val release = CountDownLatch(1); val started = CountDownLatch(1)
        assertTrue(t.start("site1") { progress -> progress(40); started.countDown(); release.await(5, TimeUnit.SECONDS); "Enregistré" })
        assertTrue(started.await(5, TimeUnit.SECONDS))
        // Écran A (avant le pliage) : abonné puis détruit.
        val seenByA = ArrayList<ExportJobTracker.State>()
        val unsubscribeA = t.addListener { seenByA += it }
        unsubscribeA()
        // Écran B (après recréation) : retrouve tout de suite l'export en cours et son pourcentage.
        val seenByB = ArrayList<ExportJobTracker.State>()
        t.addListener { seenByB += it }
        assertEquals("site1", seenByB.first().key); assertEquals(40, seenByB.first().pct)
        assertFalse(t.start("autre") { "x" }, "un seul export à la fois")
        release.countDown()
        val deadline = System.currentTimeMillis() + 5000
        while (t.state.key != null && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertNull(t.state.key); assertEquals("Enregistré", t.state.message); assertEquals(100, t.state.pct)
        assertEquals("Enregistré", seenByB.last().message)
    }
    @Test fun failureIsReportedNotThrownAndTrackerIsFreeAgain() {
        var now = 1_000L
        val t = ExportJobTracker()
        t.start("s", { now }) { error("disque plein") }
        val deadline = System.currentTimeMillis() + 5000
        while (t.state.key != null && System.currentTimeMillis() < deadline) Thread.sleep(10)
        assertTrue(t.state.failed); assertTrue(t.state.message!!.contains("disque plein"))
        assertEquals(t.state.message, t.recentMessage(now + 1000))
        assertNull(t.recentMessage(now + 11 * 60_000L))
        assertTrue(t.start("s2") { "ok" })
    }
}
