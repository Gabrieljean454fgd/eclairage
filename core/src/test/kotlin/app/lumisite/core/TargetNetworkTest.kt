package app.lumisite.core

import app.lumisite.core.geo.Similarity2D
import app.lumisite.core.geo.Vec2
import app.lumisite.core.position.CalibrationSolver
import app.lumisite.core.position.ControlPoint
import app.lumisite.core.position.SiteTarget
import app.lumisite.core.position.TargetNetwork
import app.lumisite.core.position.TargetNetworks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/** Réseau de cibles du site (04/12) : formats de fichier, règles de mise à jour, import, contrôle de cohérence de deux cibles. */
class TargetNetworkTest {
    private val now = 1_796_000_000_000L
    private fun net(vararg t: SiteTarget) = TargetNetwork(siteId = "site-1", targets = t.toList())
    private val c01 = SiteTarget("C01", -18.49, 3.98, yawMapRad = 0.40, rmsM = 0.01)
    private val c06 = SiteTarget("C06", -16.22, 4.43)

    // ---- fichiers ----

    @Test fun currentFormatRoundTrip() {
        val n = net(c01, c06.copy(source = TargetNetworks.SOURCE_MEASURED, locked = true, note = "1,42 m de l'angle nord-est")).copy(updatedUtcMs = now, origin = "import")
        assertEquals(n, TargetNetworks.decode(TargetNetworks.encode(n)))
    }

    @Test fun legacySessionFileIsReadAsUnlockedTaps() {
        val n = TargetNetworks.decode("""{"C01":{"e":-18.49,"n":3.98,"yawMapRad":0.4,"rmsM":0.01},"C06":{"e":-16.22,"n":4.43}}""")
        assertEquals(listOf("C01", "C06"), n.targets.map { it.id })
        assertEquals(0.4, n["C01"]!!.yawMapRad); assertEquals(0.01, n["C01"]!!.rmsM)
        assertNull(n["C06"]!!.yawMapRad)
        assertTrue(n.targets.all { it.source == TargetNetworks.SOURCE_TAP && !it.locked })
    }

    @Test fun legacyCopyKeepsPositionAndOrientation() {
        val back = TargetNetworks.decode(TargetNetworks.encodeLegacy(net(c01, c06.copy(locked = true, source = TargetNetworks.SOURCE_ADJUSTED))))
        assertEquals(c01.copy(source = TargetNetworks.SOURCE_TAP), back["C01"])
        assertEquals(-16.22, back["C06"]!!.e); assertEquals(4.43, back["C06"]!!.n)
    }

    @Test fun unknownFieldsOfANewerFileAreIgnored() {
        val n = TargetNetworks.decode("""{"version":2,"siteId":"s","futur":true,"targets":[{"id":"C03","e":1.0,"n":2.0,"hauteurM":1.5}]}""")
        assertEquals(SiteTarget("C03", 1.0, 2.0), n["C03"])
    }

    @Test fun emptyFilesGiveAnEmptyNetwork() {
        assertTrue(TargetNetworks.decode("{}").targets.isEmpty())
        assertTrue(TargetNetworks.decode("""{"version":1,"targets":[]}""").targets.isEmpty())
    }

    // ---- point touché ----

    @Test fun tapAddsAnUnknownTarget() {
        val n = TargetNetworks.withTap(net(), "C01", 1.0, 2.0, now, "ses-1")
        assertEquals(SiteTarget("C01", 1.0, 2.0, source = TargetNetworks.SOURCE_TAP, updatedUtcMs = now, sessionId = "ses-1"), n["C01"])
        assertEquals(now, n.updatedUtcMs)
    }

    @Test fun tapAtTheSamePlaceKeepsTheLearnedOrientation() {
        val n = TargetNetworks.withTap(net(c01), "C01", c01.e + 0.2, c01.n, now, "ses-2")
        assertEquals(0.40, n["C01"]!!.yawMapRad); assertEquals(0.01, n["C01"]!!.rmsM)
        assertEquals(c01.e + 0.2, n["C01"]!!.e)
    }

    @Test fun tapElsewhereForgetsTheOrientation() {
        val n = TargetNetworks.withTap(net(c01), "C01", c01.e + 0.5, c01.n, now, "ses-2")
        assertNull(n["C01"]!!.yawMapRad); assertNull(n["C01"]!!.rmsM)
    }

    @Test fun tapNeverMovesALockedTarget() {
        val locked = net(c01.copy(locked = true, source = TargetNetworks.SOURCE_MEASURED), c06)
        assertSame(locked, TargetNetworks.withTap(locked, "C01", 0.0, 0.0, now, "ses-2"))
        // les autres cibles restent modifiables
        assertEquals(0.0, TargetNetworks.withTap(locked, "C06", 0.0, 0.0, now, "ses-2")["C06"]!!.e)
    }

    // ---- orientation apprise ----

    @Test fun orientationIsLearnedThenOnlyReplacedByABetterOne() {
        val first = TargetNetworks.withYaw(net(c06), "C06", 1.0, 0.20, now)
        assertEquals(1.0, first["C06"]!!.yawMapRad); assertEquals(0.20, first["C06"]!!.rmsM)
        assertSame(first, TargetNetworks.withYaw(first, "C06", 2.0, 0.30, now + 1))
        assertEquals(2.0, TargetNetworks.withYaw(first, "C06", 2.0, 0.05, now + 1)["C06"]!!.yawMapRad)
    }

    @Test fun orientationOfAnUnknownTargetIsIgnored() {
        val n = net(c01)
        assertSame(n, TargetNetworks.withYaw(n, "C09", 1.0, 0.01, now))
    }

    @Test fun lockedTargetStillLearnsItsOrientation() {
        val n = TargetNetworks.withYaw(net(c06.copy(locked = true)), "C06", 1.0, 0.02, now)
        assertEquals(1.0, n["C06"]!!.yawMapRad); assertTrue(n["C06"]!!.locked)
    }

    // ---- import ----

    @Test fun importReplacesSameNumbersAndKeepsTheOthers() {
        val imported = net(SiteTarget("C01", -18.28, 4.17, source = TargetNetworks.SOURCE_ADJUSTED, locked = true),
            SiteTarget("C03", -17.39, -4.34, source = TargetNetworks.SOURCE_ADJUSTED, locked = true))
        val m = TargetNetworks.merge(net(c01, c06), imported, now, "import reseau.json")
        assertEquals(listOf("C03"), m.added); assertEquals(listOf("C01"), m.replaced); assertEquals(listOf("C06"), m.kept)
        assertEquals(listOf("C01", "C03", "C06"), m.network.targets.map { it.id })
        assertEquals(2, m.network.lockedCount)
        assertEquals("import reseau.json", m.network.origin); assertEquals(now, m.network.updatedUtcMs)
        assertEquals(c06, m.network["C06"])
    }

    @Test fun importKeepsALearnedOrientationWhenTheTargetDidNotMove() {
        // position corrigée de 0,28 m par l'ajustement : même feuille au même endroit, l'orientation apprise reste valable
        val m = TargetNetworks.merge(net(c01), net(SiteTarget("C01", -18.28, 4.17, locked = true)), now, null)
        assertEquals(0.40, m.network["C01"]!!.yawMapRad); assertEquals(0.01, m.network["C01"]!!.rmsM)
        assertEquals(now, m.network["C01"]!!.updatedUtcMs)
    }

    @Test fun importDropsTheOrientationOfATargetThatChangedPlace() {
        val m = TargetNetworks.merge(net(c01), net(SiteTarget("C01", 10.0, 10.0, locked = true)), now, null)
        assertNull(m.network["C01"]!!.yawMapRad)
    }

    @Test fun importedOrientationWins() {
        val m = TargetNetworks.merge(net(c01), net(SiteTarget("C01", -18.28, 4.17, yawMapRad = 1.5, rmsM = 0.0)), now, null)
        assertEquals(1.5, m.network["C01"]!!.yawMapRad)
    }

    @Test fun originOfAnImportedNetworkIsComparedToTheSite() {
        val n = net(c01).copy(originLat = 42.6014, originLon = 2.59547)
        assertEquals(0.0, TargetNetworks.originOffsetM(n, 42.6014, 2.59547)!!, 1e-6)
        // 1e-5 degré de latitude ≈ 1,11 m ; un autre site est à des kilomètres
        assertEquals(1.11, TargetNetworks.originOffsetM(n, 42.60141, 2.59547)!!, 0.01)
        assertTrue(TargetNetworks.originOffsetM(n, 43.586898, 1.442024)!! > 100_000)
        // sans origine dans le fichier : rien à comparer
        assertNull(TargetNetworks.originOffsetM(net(c01), 42.6014, 2.59547))
        assertEquals(n, TargetNetworks.decode(TargetNetworks.encode(n)))
    }

    @Test fun networkWrittenByThePcScriptIsImportable() {
        // Sortie de reseau_cibles.py --ecrire (ajustement en bloc sur le PC) : pas de siteId, origine du site, cibles verrouillées.
        val n = TargetNetworks.decode("""{"version": 1, "updatedUtcMs": 1796367218095, "origin": "ajustement en bloc du 04/12/2026 (4 cibles, cohérence 1 cm)",
            "originLat": 43.586898, "originLon": 1.442024,
            "targets": [{"id": "C01", "e": -18.286, "n": 4.166, "source": "ADJUSTED", "locked": true, "updatedUtcMs": 1796367218095, "note": "écart AR max 0.01 m"},
                        {"id": "C06", "e": -16.23, "n": 5.05, "source": "MEASURED", "locked": true, "updatedUtcMs": 1796367218095}]}""")
        assertTrue(TargetNetworks.problems(n).isEmpty())
        assertNull(n.siteId); assertEquals(2, n.lockedCount)
        assertEquals(0.0, TargetNetworks.originOffsetM(n, 43.586898, 1.442024)!!, 1e-6)
        val m = TargetNetworks.merge(net(c01, c06), n, now, "import reseau.json")
        assertEquals(listOf("C01", "C06"), m.replaced)
        assertEquals(0.40, m.network["C01"]!!.yawMapRad)   // orientation déjà apprise gardée : la cible n'a pas changé de place
        assertEquals(TargetNetworks.SOURCE_MEASURED, m.network["C06"]!!.source)
    }

    @Test fun problemsOfAnImportedFile() {
        assertTrue(TargetNetworks.problems(net(c01, c06)).isEmpty())
        val bad = net(SiteTarget("c 1", 0.0, 0.0), SiteTarget("C02", Double.NaN, 0.0), SiteTarget("C03", 0.0, 2e6), SiteTarget("C04", 0.0, 0.0), SiteTarget("C04", 1.0, 0.0),
            SiteTarget("C05", 0.0, 0.0, yawMapRad = Double.POSITIVE_INFINITY))
        val p = TargetNetworks.problems(bad)
        assertEquals(5, p.size, p.toString())
        assertTrue(p.any { "C04 en double" in it } && p.any { "« c 1 »" in it } && p.any { "C02" in it } && p.any { "C03" in it } && p.any { "C05" in it })
    }

    // ---- calage d'une session neuve sur deux cibles du réseau (points automatiques : recalages forcés, sans cap) ----

    private val truth = Similarity2D(1.0, 0.6, -19.0, 2.0)
    private fun auto(id: String, local: Vec2, t: Long) = ControlPoint(id, t, local, truth.apply(local), relocalization = true, forced = true)

    @Test fun oneTargetWithoutHeadingDoesNotCalibrate() {
        assertNull(CalibrationSolver.solve(listOf(auto("a", Vec2(3.66, 4.78), 0)), 1))
    }

    @Test fun twoTargetsGiveTheTransformFromTheirBaseline() {
        val sol = assertNotNull(CalibrationSolver.solve(listOf(auto("a", Vec2(3.66, 4.78), 0), auto("b", Vec2(-0.47, -2.71), 60_000_000_000L)), 60_000_000_001L))
        assertEquals("LEAST_SQUARES", sol.method)
        assertEquals(0.6, sol.transform.rotationRad, 1e-9)
        assertTrue((sol.transform.apply(Vec2(10.0, -7.0)) - truth.apply(Vec2(10.0, -7.0))).norm() < 1e-9)
        assertTrue(sol.rejected.isEmpty()); assertEquals(0.0, sol.rmsM, 1e-9)
    }

    @Test fun twoTargetsTooCloseDoNotCalibrate() {
        // moins de 2 m entre les deux cibles : la ligne de base ne donne pas le cap
        assertNull(CalibrationSolver.solve(listOf(auto("a", Vec2(0.0, 0.0), 0), auto("b", Vec2(1.5, 0.0), 1_000_000_000L)), 1_000_000_001L))
    }

    @Test fun twoTargetsThatDisagreeKeepTheNewestExactAndShowTheResidual() {
        // réseau posé au doigt : 0,8 m d'écart entre la distance AR et la distance du plan → le calage se fait, le résidu le dit
        val a = auto("a", Vec2(0.0, 0.0), 0)
        val b = auto("b", Vec2(4.57, 0.0), 1_000_000_000L).let { it.copy(target = truth.apply(Vec2(3.77, 0.0))) }
        val sol = assertNotNull(CalibrationSolver.solve(listOf(a, b), 1_000_000_001L))
        assertEquals(0.0, sol.residualsM.getValue("b"), 1e-9)          // la plus récente est honorée exactement
        assertEquals(0.8, sol.residualsM.getValue("a"), 1e-6)
    }

    // ---- deux cibles vues dans le même repère AR ----

    @Test fun pairMismatchUsesDistancesOnly() {
        // Mesures du 03/12 (Pixel) : C01 et C06, 2,22 m par l'AR, 2,31 m sur le plan touché
        val d = TargetNetworks.pairMismatchM(c01, Vec2(3.66, 4.78), c06, Vec2(5.84, 4.33))
        assertEquals(0.09, d, 0.01)
        // le repère AR peut être tourné et décalé : seul l'écart de distance compte
        assertEquals(d, TargetNetworks.pairMismatchM(c01, Vec2(-4.78 + 7, 3.66 - 2), c06, Vec2(-4.33 + 7, 5.84 - 2)), 1e-9)
    }

    @Test fun pairToleranceIsStrictOnlyBetweenLockedTargets() {
        val a = c01.copy(locked = true); val b = c06.copy(locked = true)
        assertEquals(TargetNetworks.PAIR_TOLERANCE_LOCKED_M, TargetNetworks.pairToleranceM(a, b))
        assertEquals(TargetNetworks.PAIR_TOLERANCE_TAP_M, TargetNetworks.pairToleranceM(a, c06))
        assertEquals(TargetNetworks.PAIR_TOLERANCE_TAP_M, TargetNetworks.pairToleranceM(c01, c06))
    }

    @Test fun lockedTargetsRecalFromTenCentimetres() {
        assertEquals(0.10, TargetNetworks.recalThresholdM(c01.copy(locked = true), 0.25))
        assertEquals(0.25, TargetNetworks.recalThresholdM(c01, 0.25))
        assertEquals(0.25, TargetNetworks.recalThresholdM(null, 0.25))
    }

    @Test fun aMovedTargetIsBeyondEveryTolerance() {
        // C06 réutilisée dans une autre pièce : 9,5 m mesurés contre 2,3 m dans le réseau
        val d = TargetNetworks.pairMismatchM(c01, Vec2(0.0, 0.0), c06, Vec2(9.5, 0.0))
        assertTrue(d > TargetNetworks.PAIR_TOLERANCE_TAP_M)
    }
}
