package app.lumisite.core

import app.lumisite.core.geo.LatLon
import app.lumisite.core.model.BBox
import app.lumisite.core.position.SiteTarget
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.sync.MasterMesh
import app.lumisite.core.sync.MeshMsg
import app.lumisite.core.sync.ShareGuard
import app.lumisite.core.sync.SlaveMesh
import app.lumisite.core.sync.SyncRole2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Protocole v2, niveau B (v326) : `site_share` et `targets`. Données SYNTHÉTIQUES (aucun site réel). */
class SyncShareTest {
    private val site = MeshMsg.SiteShare("site-demo", "Site de démonstration", LatLon(45.0, 5.0), "MAP_TAP",
        listOf(BBox(44.9990, 4.9990, 45.0010, 5.0010)), 2.6)
    private val net = TargetNetwork(siteId = "site-demo", targets = listOf(SiteTarget("C01", 1.0, 2.0), SiteTarget("C02", 5.5, -3.0, yawMapRad = 0.5, locked = true)),
        originLat = 45.0, originLon = 5.0)
    private val targets = MeshMsg.Targets("site-demo", net)

    private fun enc(m: MeshMsg) = MeshMsg.encode(m).decodeToString()

    @Test fun bothMessagesRoundTripAndUseTheAnnouncedDiscriminants() {
        assertTrue(enc(site).startsWith("""{"type":"site_share""""), enc(site))
        assertTrue(enc(targets).startsWith("""{"type":"targets""""), enc(targets))
        assertEquals(site, MeshMsg.decode(MeshMsg.encode(site)))
        assertEquals(targets, MeshMsg.decode(MeshMsg.encode(targets)))
    }

    @Test fun bothRequireProto2() {
        assertEquals(2, MeshMsg.minProto(site)); assertEquals(2, MeshMsg.minProto(targets))
        assertEquals(0, MeshMsg.minProto(MeshMsg.Ping(1, 1)))
    }

    @Test fun masterSendsNewMessagesOnlyToPeersThatAnnouncedProto2() {
        val m = MasterMesh("m1")
        for (id in listOf("old", "new", "silent")) { m.onConnecting(id, id, 0); m.onConnected(id, 1) }
        m.onMessage("old", MeshMsg.Hello("d-old", "old", SyncRole2.CAPTATION_ESCLAVE, "tb-1"), 2)
        m.onMessage("new", SlaveMesh("d-new", "new", "tb-2").hello(), 2)
        assertEquals(listOf("new"), m.broadcastShare(site).map { it.first })
        assertEquals(listOf("new"), m.broadcastShare(targets).map { it.first })
        // Un message ancien continue d'aller à tous les pairs.
        assertEquals(setOf("old", "new", "silent"), m.broadcastShare(MeshMsg.VisitEnd("v")).map { it.first }.toSet())
    }

    @Test fun existingMessagesKeepTheirFormat() {
        assertEquals("""{"type":"visit_end","visitId":"v1"}""", enc(MeshMsg.VisitEnd("v1")))
        assertEquals("""{"type":"ping","seq":3,"tMasterTxNs":42}""", enc(MeshMsg.Ping(3, 42)))
    }

    @Test fun guardAcceptsAValidShareAndNetwork() {
        assertNull(ShareGuard.problem(site)); assertNull(ShareGuard.problem(targets))
    }

    @Test fun guardRefusesOutOfRangeOrAbsurdContent() {
        assertNotNull(ShareGuard.problem(site.copy(origin = LatLon(95.0, 5.0))))
        assertNotNull(ShareGuard.problem(site.copy(origin = LatLon(45.0, Double.NaN))))
        assertNotNull(ShareGuard.problem(site.copy(rects = listOf(BBox(45.1, 5.0, 45.0, 5.1)))))
        assertNotNull(ShareGuard.problem(site.copy(name = "x".repeat(300))))
        assertNotNull(ShareGuard.problem(site.copy(ceilingHeightM = 80.0)))
        assertNotNull(ShareGuard.problem(site.copy(siteId = "")))
        assertNotNull(ShareGuard.problem(targets.copy(network = net.copy(targets = listOf(SiteTarget("C01", 1e9, 0.0))))))
        assertNotNull(ShareGuard.problem(targets.copy(network = net.copy(targets = net.targets + SiteTarget("C01", 0.0, 0.0)))))
        assertNotNull(ShareGuard.problem(targets.copy(network = net.copy(targets = List(600) { SiteTarget("C$it", 0.0, 0.0) }))))
    }

    @Test fun guardRefusesATargetNetworkOfAnotherSite() {
        assertNotNull(ShareGuard.problem(targets.copy(siteId = "autre-site")))
    }

    @Test fun otherMessagesAreNotJudgedByTheGuard() {
        assertFalse(ShareGuard.problem(MeshMsg.Ping(1, 1)) != null)
    }
}
