package app.lumisite.core

import app.lumisite.core.sync.MasterMesh
import app.lumisite.core.sync.MeshMsg
import app.lumisite.core.sync.SlaveMesh
import app.lumisite.core.sync.SyncRole2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Niveau de protocole (`proto`) annoncé dans `hello` : compatible avec les pairs d'avant (iPhone compris). */
class SyncProtoTest {
    private fun text(m: MeshMsg) = MeshMsg.encode(m).decodeToString()

    @Test fun helloCarriesProto2ForSlaveAndMaster() {
        assertTrue(text(SlaveMesh("s1", "Pixel", "tb-s").hello()).contains("\"proto\":2"))
        val h = MasterMesh("m1").hello("Xiaomi", "tb-m")
        assertEquals(SyncRole2.SAISIE_MAITRE, h.role)
        assertTrue(text(h).contains("\"proto\":2"))
        assertEquals(h, MeshMsg.decode(MeshMsg.encode(h)))
    }

    @Test fun helloOfAnOlderPeerWithoutProtoStillDecodesAsLevelZero() {
        val old = """{"type":"hello","deviceId":"iphone","name":"iPhone","role":"CAPTATION_ESCLAVE","timeBaseId":"tb-1"}"""
        val m = MeshMsg.decode(old.toByteArray()) as MeshMsg.Hello
        assertEquals(0, m.proto)
    }

    @Test fun existingMessagesKeepTheirExactWireFormat() {
        assertEquals("""{"type":"ping","seq":3,"tMasterTxNs":42}""", text(MeshMsg.Ping(3, 42)))
        assertEquals("""{"type":"visit_end","visitId":"v1"}""", text(MeshMsg.VisitEnd("v1")))
    }

    @Test fun masterRemembersTheProtoAnnouncedByEachPeerAndHoldsBackNewMessagesUntilThen() {
        val master = MasterMesh("m1")
        master.onConnecting("e-old", "Ancien", 0); master.onConnected("e-old", 1)
        master.onConnecting("e-new", "Nouveau", 0); master.onConnected("e-new", 1)
        master.onMessage("e-old", MeshMsg.Hello("d-old", "Ancien", SyncRole2.CAPTATION_ESCLAVE, "tb-a"), 2)
        master.onMessage("e-new", SlaveMesh("d-new", "Nouveau", "tb-b").hello(), 2)
        assertEquals(0, master.peers.getValue("e-old").proto)
        assertEquals(2, master.peers.getValue("e-new").proto)
        // Aucun message actuel n'exige plus que le niveau 0 : tout continue d'aller aux anciens pairs.
        assertTrue(master.canSend("e-old", MeshMsg.VisitEnd("v")))
        // Pair inconnu ou sans hello : niveau 0.
        assertTrue(master.canSend("inconnu", MeshMsg.Ping(1, 1)))
        // Un message de niveau 2 (à venir) ne part que vers un pair qui a annoncé proto >= 2.
        assertFalse(master.canSend("e-old", MeshMsg.VisitEnd("v"), required = 2))
        assertFalse(master.canSend("inconnu", MeshMsg.VisitEnd("v"), required = 2))
        assertTrue(master.canSend("e-new", MeshMsg.VisitEnd("v"), required = 2))
    }
}
