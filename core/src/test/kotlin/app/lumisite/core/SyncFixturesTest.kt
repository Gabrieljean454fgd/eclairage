package app.lumisite.core

import app.lumisite.core.sync.Capture
import app.lumisite.core.sync.Chirp
import app.lumisite.core.sync.IdFrame
import app.lumisite.core.sync.MeshMsg
import app.lumisite.core.sync.MultiChirp
import app.lumisite.core.sync.SynchroArchive
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * Fixtures de synchro `fixtures/sync/` (fictives), lues aussi par les tests Swift (`SyncFixturesTests.swift`) :
 * identifiant acoustique, détection de chirps dans un WAV produit par Kotlin, archive écrite côté iOS, messages de l'esclave iOS.
 */
class SyncFixturesTest {
    private val dir: File = listOf("../fixtures/sync", "fixtures/sync").map(::File).first { it.isDirectory }

    @Test fun identifiantsAcoustiques() {
        val ids = Json.parseToJsonElement(File(dir, "ids.json").readText()).jsonArray.map { it.jsonObject }
        assertTrue(ids.isNotEmpty())
        for (o in ids) assertEquals(o["id"]!!.jsonPrimitive.int, IdFrame.idOf(o["deviceId"]!!.jsonPrimitive.content), o.toString())
    }

    @Test fun wavDeDeuxChirps() {
        val b = ByteBuffer.wrap(File(dir, "round_two_chirps.wav").readBytes()).order(ByteOrder.LITTLE_ENDIAN)
        val n = (b.capacity() - 44) / 2
        val x = FloatArray(n) { b.getShort(44 + it * 2) / 32768f }
        val heard = MultiChirp.detectAll(x, Chirp.generate(), 48_000)
        assertEquals(listOf(24_000, 81_600), heard.map { it.detection.index })
        assertEquals(listOf("1234", "BEEF"), heard.map { it.frame?.hex })
        assertTrue(heard.all { it.frame?.ok == true && it.frame?.counter == 7 })
    }

    @Test fun archiveEcriteParIos() {
        val a = SynchroArchive.open(File(dir, "archive_ios"))
        assertNotNull(a)
        assertEquals("esclave", a.header.role)
        assertEquals("ipad-0f0e0d0c", a.header.deviceId)
        assertEquals("Pixel maître", a.header.masterName)
        assertEquals("visite-test", a.header.visitId)
        assertEquals(-1_500_000L, a.header.clockOffsetNs)
        assertTrue(a.isStopped())
        assertEquals(3, a.journalLines().size)
        assertEquals(3, a.sensorLines().size)
        a.close()
    }

    @Test fun messagesDeLEsclaveIos() {
        val r = MeshMsg.decode(File(dir, "sync_result.json").readBytes()) as MeshMsg.SyncResult
        assertEquals("top-1", r.roundId); assertEquals(2, r.heard.size); assertEquals(1_234_567_890_123L, r.heard[0].tNs); assertEquals(null, r.error)
        val e = MeshMsg.decode(File(dir, "sync_result_erreur.json").readBytes()) as MeshMsg.SyncResult
        assertEquals("micro indisponible", e.error); assertTrue(e.heard.isEmpty())
        val m = MeshMsg.decode(File(dir, "media.json").readBytes()) as MeshMsg.Media
        assertEquals(123_456_789_012L, m.payloadId); assertEquals(4096L, m.bytes); assertEquals(64, m.sha256.length)
        val p = MeshMsg.decode(File(dir, "pong.json").readBytes()) as MeshMsg.Pong
        assertEquals(4L, p.seq); assertEquals(260L, p.tSlaveTxNs)
        val s = MeshMsg.decode(File(dir, "status.json").readBytes()) as MeshMsg.Status
        assertEquals(Capture.CAPTURING, s.capture)
    }
}
