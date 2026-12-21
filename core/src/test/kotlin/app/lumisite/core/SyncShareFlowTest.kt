package app.lumisite.core

import app.lumisite.core.geo.LatLon
import app.lumisite.core.model.BBox
import app.lumisite.core.position.SiteTarget
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.sync.MasterMesh
import app.lumisite.core.sync.MeshMsg
import app.lumisite.core.sync.SlaveMesh
import app.lumisite.core.sync.SyncRole2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Envoi réel par le maître et réception côté esclave (v327), via le codec JSON comme sur Nearby. Données SYNTHÉTIQUES. */
class SyncShareFlowTest {
    private val site = MeshMsg.SiteShare("site-demo", "Site de démonstration", LatLon(45.0, 5.0), "MAP_TAP", listOf(BBox(44.999, 4.999, 45.001, 5.001)), 2.6)
    private val targets = MeshMsg.Targets("site-demo", TargetNetwork(siteId = "site-demo", targets = listOf(SiteTarget("C01", 1.0, 2.0), SiteTarget("C02", 5.0, -3.0, locked = true))))
    private fun wire(m: MeshMsg): MeshMsg = MeshMsg.decode(MeshMsg.encode(m))!!

    private fun master(vararg peers: Pair<String, Int>): MasterMesh {
        val m = MasterMesh("m1")
        for ((id, proto) in peers) {
            m.onConnecting(id, id, 0); m.onConnected(id, 1)
            m.onMessage(id, MeshMsg.Hello("d-$id", id, SyncRole2.CAPTATION_ESCLAVE, "tb-$id", proto), 2)
        }
        return m
    }

    @Test fun nothingIsSentWithoutAShare() {
        val m = master("a" to 2)
        assertTrue(m.sharesFor("a").isEmpty())
        assertTrue(m.broadcastShares().isEmpty())
    }

    @Test fun siteShareComesBeforeTargetsAndOnlyForProto2Peers() {
        val m = master("old" to 0, "new" to 2)
        m.setShare(site, targets)
        val all = m.broadcastShares()
        assertEquals(listOf("new" to "site_share", "new" to "targets"), all.map { it.first to MeshMsg.encode(it.second).decodeToString().substringAfter("\"type\":\"").substringBefore("\"") })
        assertTrue(m.sharesFor("old").isEmpty())
    }

    @Test fun aPeerThatAnnouncesProto2LaterGetsTheShareAtThatMoment() {
        val m = master("late" to 0)
        m.setShare(site, targets)
        assertTrue(m.sharesFor("late").isEmpty())
        m.onMessage("late", MeshMsg.Hello("d-late", "late", SyncRole2.CAPTATION_ESCLAVE, "tb-late", 2), 5)
        assertEquals(2, m.sharesFor("late").size)
    }

    @Test fun targetsAreOptional() {
        val m = master("a" to 2); m.setShare(site, null)
        assertEquals(listOf<MeshMsg>(site), m.sharesFor("a"))
    }

    @Test fun slaveStoresAValidShareAndReplyNothing() {
        val s = SlaveMesh("d1", "Pixel", "tb")
        assertNull(s.onMessage(wire(site), 1) { 2 })
        assertNull(s.onMessage(wire(targets), 3) { 4 })
        assertEquals(site, s.receivedSite); assertEquals(targets.network, s.receivedTargets)
        assertTrue(s.shareComplete); assertNull(s.shareProblem)
    }

    @Test fun targetsArrivingBeforeTheSiteAreKeptUntilItArrives() {
        val s = SlaveMesh("d1", "Pixel", "tb")
        s.onMessage(wire(targets), 1) { 2 }
        assertNull(s.receivedTargets); assertEquals(false, s.shareComplete)
        s.onMessage(wire(site), 3) { 4 }
        assertNotNull(s.receivedTargets); assertTrue(s.shareComplete)
    }

    @Test fun slaveRefusesAnInvalidOrForeignShareAndKeepsWhatItHad() {
        val s = SlaveMesh("d1", "Pixel", "tb")
        s.onMessage(wire(site), 1) { 2 }
        s.onMessage(wire(site.copy(origin = LatLon(95.0, 5.0))), 3) { 4 }
        assertNotNull(s.shareProblem); assertEquals(site, s.receivedSite)
        s.onMessage(wire(targets.copy(siteId = "autre", network = targets.network.copy(siteId = "autre"))), 5) { 6 }
        assertNull(s.receivedTargets)
    }

    @Test fun aNewSiteShareResetsTheOldNetwork() {
        val s = SlaveMesh("d1", "Pixel", "tb")
        s.onMessage(wire(site), 1) { 2 }; s.onMessage(wire(targets), 3) { 4 }
        s.onMessage(wire(site.copy(siteId = "site-b", name = "B")), 5) { 6 }
        assertEquals("site-b", s.receivedSite?.siteId); assertNull(s.receivedTargets)
    }
}
