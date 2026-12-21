package app.lumisite.core

import app.lumisite.core.geo.LatLon
import app.lumisite.core.model.BBox
import app.lumisite.core.model.Site
import app.lumisite.core.position.SiteTarget
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.sync.ShareBuild
import app.lumisite.core.sync.ShareGuard
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Construction du partage depuis un site (v328) et interrupteur ; données SYNTHÉTIQUES. */
class ShareBuildTest {
    private val site = Site("site-demo", "Site de démonstration", LatLon(45.0, 5.0), "MAP_TAP", 0L, emptyList(),
        rects = listOf(BBox(44.999, 4.999, 45.001, 5.001)), ceilingHeightM = 2.6)

    @Test fun switchIsOffUnlessExplicitlyOne() {
        assertFalse(ShareBuild.enabled(null)); assertFalse(ShareBuild.enabled("")); assertFalse(ShareBuild.enabled("0"))
        assertFalse(ShareBuild.enabled("true")); assertTrue(ShareBuild.enabled("1")); assertTrue(ShareBuild.enabled(" 1 "))
    }

    @Test fun siteShareCarriesTheSiteFields() {
        val (s, t) = ShareBuild.from(site, null)
        assertEquals("site-demo", s.siteId); assertEquals(LatLon(45.0, 5.0), s.origin); assertEquals(site.rects, s.rects); assertEquals(2.6, s.ceilingHeightM)
        assertNull(t); assertNull(ShareGuard.problem(s))
    }

    @Test fun anEmptyNetworkIsNotSent() {
        assertNull(ShareBuild.from(site, TargetNetwork()).second)
    }

    @Test fun networkIsSentWithTheSiteIdOfTheSharedSiteWhateverItsOwnId() {
        val net = TargetNetwork(siteId = "ancien-id", targets = listOf(SiteTarget("C01", 1.0, 2.0)))
        val t = assertNotNull(ShareBuild.from(site, net).second)
        assertEquals("site-demo", t.siteId); assertEquals("site-demo", t.network.siteId)
        assertNull(ShareGuard.problem(t))
    }

    @Test fun anUnusableNetworkIsNotSent() {
        val net = TargetNetwork(targets = listOf(SiteTarget("C01", 1e9, 0.0)))
        assertNull(ShareBuild.from(site, net).second)
    }
}
