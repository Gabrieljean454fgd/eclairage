import XCTest
@testable import LumiSiteCore

/// Maître de synchro (niveau A) : mêmes règles que `MasterMesh` / `ClockAlign` / `SyncRoundCalc` d'Android, testées sans réseau.
final class MasterMeshTests: XCTestCase {
    private func fixture() throws -> [String: Any] {
        var u = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { u.deleteLastPathComponent() }
        let d = try Data(contentsOf: u.appendingPathComponent("fixtures/sync/master_messages.json"))
        return try XCTUnwrap(JSONSerialization.jsonObject(with: d) as? [String: Any])
    }
    private func parsed(_ d: Data) throws -> NSDictionary { NSDictionary(dictionary: try XCTUnwrap(JSONSerialization.jsonObject(with: d) as? [String: Any])) }
    private func fx(_ f: [String: Any], _ k: String) throws -> NSDictionary { NSDictionary(dictionary: try XCTUnwrap(f[k] as? [String: Any])) }

    // MARK: - Messages du maître = fixtures lues par Kotlin

    func testMessagesDuMaitreIdentiquesAuxFixtures() throws {
        let f = try fixture()
        XCTAssertEqual(try parsed(MeshWire.masterHello(deviceId: "ipad-maitre-01", name: "iPad maître fictif", timeBaseId: "tb-maitre")), try fx(f, "hello"))
        XCTAssertEqual(try parsed(MeshWire.ping(seq: 7, tMasterTxNs: 1_000_000_000)), try fx(f, "ping"))
        XCTAssertEqual(try parsed(MeshWire.start(captureId: "cap-test", tMasterNs: 5)), try fx(f, "start"))
        XCTAssertEqual(try parsed(MeshWire.stop(captureId: "cap-test", tMasterNs: 9)), try fx(f, "stop"))
        XCTAssertEqual(try parsed(MeshWire.syncRound(roundId: "top-1", tMasterNs: 42, windowMs: 15000, counter: 3)), try fx(f, "sync_round"))
        XCTAssertEqual(try parsed(MeshWire.visitBind(siteId: "site-test", visitId: "visite-test", siteName: "Site fictif")), try fx(f, "visit_bind"))
        XCTAssertEqual(try parsed(MeshWire.visitEnd("visite-test")), try fx(f, "visit_end"))
        XCTAssertEqual(try parsed(MeshWire.clockInfo(offsetNs: -1_500_000, uncertaintyNs: 2_500_000, timeBaseId: "tb-esclave")), try fx(f, "clock_info"))
    }

    func testLesEntiersDuMaitreRestentDesEntiers() {
        let s = String(decoding: MeshWire.ping(seq: 1, tMasterTxNs: 9_007_199_254_740_993), as: UTF8.self)
        XCTAssertTrue(s.contains("\"tMasterTxNs\":9007199254740993"), s)
        XCTAssertFalse(s.contains("."), s)
        let r = String(decoding: MeshWire.syncRound(roundId: "t", tMasterNs: 1_700_000_000_000_000_000, windowMs: 15000, counter: 3), as: UTF8.self)
        XCTAssertTrue(r.contains("\"windowMs\":15000") && r.contains("\"counter\":3"), r)
    }

    // MARK: - Horloge

    func testEchantillonEtAlignement() throws {
        // Maître : envoi à 1000, réception à 1300. Esclave (horloge + 10 000) : reçoit à 11 100, répond à 11 200.
        let s = try XCTUnwrap(ClockAlign.sample(tMasterTxNs: 1000, tSlaveRxNs: 11_100, tSlaveTxNs: 11_200, tMasterRxNs: 1300))
        XCTAssertEqual(s.rttNs, 200)
        XCTAssertEqual(s.offsetNs, 10_000)
        XCTAssertNil(ClockAlign.sample(tMasterTxNs: 1000, tSlaveRxNs: 11_100, tSlaveTxNs: 11_200, tMasterRxNs: 1050)) // aller-retour négatif
        XCTAssertEqual(ClockAlign.state([]), .notAligned)
        XCTAssertEqual(ClockAlign.state([s, s]), .aligning)
        XCTAssertEqual(ClockAlign.state([s, s, s]), .aligned)
        let slow = ClockSample(tMasterNs: 0, offsetNs: 0, rttNs: 200_000_000)
        XCTAssertEqual(ClockAlign.state([slow, slow, slow]), .aligning)
        XCTAssertEqual(ClockAlign.best([slow, s])?.rttNs, 200)
    }

    func testBeepBeepDonneLeDecalageSansLePropagation() {
        let d: Int64 = 10_000_000, p: Int64 = 2_000
        let master = [HeardChirp(emitterHex: "AAAA", counter: 3, tNs: 1_000_000), HeardChirp(emitterHex: "BBBB", counter: 3, tNs: 3_000_000 + p)]
        let slave = [HeardChirp(emitterHex: "AAAA", counter: 3, tNs: 1_000_000 + p + d), HeardChirp(emitterHex: "BBBB", counter: 3, tNs: 3_000_000 + d)]
        let a = SyncRoundCalc.offset(roundId: "r", counter: 3, masterHex: "aaaa", masterHeard: master, slaveHex: "BBBB", heard: slave, error: nil)
        XCTAssertEqual(a.offsetNs, d)
        XCTAssertEqual(a.uncertaintyNs, 1_000_000)
        XCTAssertTrue(a.masterHeardSlave && a.slaveHeardMaster)
        XCTAssertTrue(a.text("Pixel").contains("entendu, décalage 10,0 ms"), a.text("Pixel"))
        // L'esclave n'a pas entendu le maître.
        let b = SyncRoundCalc.offset(roundId: "r", counter: 3, masterHex: "AAAA", masterHeard: master, slaveHex: "BBBB", heard: [slave[1]], error: nil)
        XCTAssertNil(b.offsetNs)
        XCTAssertEqual(b.text("Pixel"), "Pixel : entendu par le maître, mais n'a pas entendu le maître")
        XCTAssertEqual(SyncRoundCalc.offset(roundId: "r", counter: 3, masterHex: "AAAA", masterHeard: [], slaveHex: "BBBB", heard: [], error: nil).text("X"),
                       "X : non entendu (ni par le maître, ni l'inverse)")
        XCTAssertEqual(SyncRoundCalc.offset(roundId: "r", counter: 3, masterHex: "AAAA", masterHeard: [], slaveHex: "BBBB", heard: [], error: "micro").text("X"), "X : échec (micro)")
        // Le compteur diffère : repli sur le premier chirp de l'émetteur.
        let c = SyncRoundCalc.offset(roundId: "r", counter: 9, masterHex: "AAAA", masterHeard: master, slaveHex: "BBBB", heard: slave, error: nil)
        XCTAssertEqual(c.offsetNs, d)
    }

    // MARK: - Machine à états

    private func pong(_ m: MasterMesh, _ id: String, _ t: Int64) -> [MeshLog] {
        // Esclave sur la même horloge, aller-retour de 200 ns.
        m.onMessage(id, type: "pong", ["tMasterTxNs": NSNumber(value: t), "tSlaveRxNs": NSNumber(value: t + 100), "tSlaveTxNs": NSNumber(value: t + 100)], tNs: t + 200).0
    }

    func testConnexionAlignementEtResume() throws {
        let m = MasterMesh(deviceId: "ipad-maitre-01")
        XCTAssertEqual(m.summary().text, "0 appareil")
        XCTAssertEqual(SyncDisplay.masterBanner(m.peerList), SyncDisplay.Banner(text: "Recherche d'esclaves…", level: .wait))
        XCTAssertEqual(m.onConnecting("ep1", name: "Pixel 7", tNs: 1).first, MeshLog(1, "ep1", "connexion : connexion…"))
        XCTAssertEqual(SyncDisplay.masterBanner(m.peerList).level, .wait)
        XCTAssertEqual(m.onConnected("ep1", tNs: 2), [MeshLog(2, "ep1", "connexion : connecté")])
        XCTAssertTrue(m.peers["ep1"]!.transport)
        _ = m.onMessage("ep1", type: "hello", ["deviceId": "pixel-1", "name": "Pixel 7 (ab12)", "role": "CAPTATION_ESCLAVE", "timeBaseId": "tb1", "proto": NSNumber(value: 2)], tNs: 3)
        XCTAssertEqual(m.peers["ep1"]?.proto, 2)
        XCTAssertEqual(m.peerList.first?.name, "Pixel 7 (ab12)")
        XCTAssertEqual(m.summary().text, "0/1 synchronisé(s) · 0 en capture")
        XCTAssertEqual(SyncDisplay.masterBanner(m.peerList), SyncDisplay.Banner(text: "Connecté : Pixel 7 (ab12) · alignement en cours", level: .ok))
        _ = pong(m, "ep1", 1000); _ = pong(m, "ep1", 2000)
        let l = pong(m, "ep1", 3000)
        XCTAssertEqual(l.count, 1)
        XCTAssertTrue(l[0].what.hasPrefix("alignement : aligné (décalage "), l[0].what)
        XCTAssertEqual(l[0].screen, "alignement : aligné à ± 0,0 ms")
        XCTAssertEqual(m.peers["ep1"]?.clock, .aligned)
        XCTAssertEqual(m.summary().text, "1/1 synchronisé(s) · 0 en capture")
        XCTAssertTrue(m.summary().allSynced)
        XCTAssertEqual(SyncDisplay.masterBanner(m.peerList).text, "Connecté : Pixel 7 (ab12) · synchronisé")
        XCTAssertEqual(SyncDisplay.alignmentText(offsetNs: 0, uncertaintyNs: 1_500_000), "aligné à ± 1,5 ms")
    }

    func testStatutCapturePingsEtPerdu() throws {
        let m = MasterMesh(deviceId: "d")
        _ = m.onConnecting("a", name: "A", tNs: 0); _ = m.onConnected("a", tNs: 0)
        _ = m.onConnecting("b", name: "B", tNs: 0)   // jamais connecté : pas de ping
        let p = m.pings(tNs: 5)
        XCTAssertEqual(p.map(\.0), ["a"])
        XCTAssertEqual(String(decoding: p[0].1, as: UTF8.self), #"{"type":"ping","seq":1,"tMasterTxNs":5}"#)
        XCTAssertEqual(m.pings(tNs: 6).count, 1)
        let l = m.onMessage("a", type: "status", ["capture": "CAPTURING", "tSlaveNs": NSNumber(value: 9), "timeBaseId": "tb"], tNs: 10).0
        XCTAssertEqual(l, [MeshLog(10, "a", "capture : en capture")])
        XCTAssertEqual(m.summary().capturing, 1)
        // Silence de plus de 15 s : perdu, jamais « synchronisé » ; les pings continuent tant que le lien Nearby est ouvert.
        XCTAssertEqual(m.tick(10 + MasterMesh.lostAfterNs), [])
        XCTAssertEqual(m.tick(11 + MasterMesh.lostAfterNs).map(\.what), ["connexion : perdu"])
        XCTAssertEqual(m.peers["a"]?.link, .lost)
        XCTAssertEqual(m.pings(tNs: 99).map(\.0), ["a"])
        XCTAssertEqual(m.summary().text, "0 appareil connecté · 1 perdu(s)")
        XCTAssertEqual(SyncDisplay.masterBanner(m.peerList).level, .wait) // B se connecte encore
        _ = m.onDisconnected("b", tNs: 0)
        XCTAssertEqual(SyncDisplay.masterBanner(m.peerList).level, .error)
        // Un message revenu le rend à « connecté ».
        XCTAssertTrue(m.onMessage("a", type: "status", ["capture": "STOPPED", "timeBaseId": "tb"], tNs: 20 + MasterMesh.lostAfterNs).0.contains { $0.what == "connexion : connecté" })
    }

    func testNouvelleBaseDeTempsEffaceLHorloge() throws {
        let m = MasterMesh(deviceId: "d")
        _ = m.onConnecting("a", name: "A", tNs: 0); _ = m.onConnected("a", tNs: 0)
        _ = m.onMessage("a", type: "hello", ["deviceId": "x", "name": "A", "timeBaseId": "tb1"], tNs: 1)
        _ = pong(m, "a", 100); _ = pong(m, "a", 200); _ = pong(m, "a", 300)
        XCTAssertEqual(m.peers["a"]?.clock, .aligned)
        _ = m.onMessage("a", type: "status", ["capture": "IDLE", "timeBaseId": "tb2"], tNs: 400)
        XCTAssertEqual(m.peers["a"]?.samples.count, 0)
        XCTAssertEqual(m.peers["a"]?.clock, .notAligned)
    }

    func testStartStopEtReprise() throws {
        let m = MasterMesh(deviceId: "d")
        _ = m.onConnecting("a", name: "A", tNs: 0); _ = m.onConnected("a", tNs: 0)
        XCTAssertEqual(m.start(captureId: "cap-1", tNs: 7).map { String(decoding: $0.1, as: UTF8.self) }, [#"{"type":"start","captureId":"cap-1","tMasterNs":7}"#])
        // Un esclave qui arrive (hello) pendant une capture reçoit le start.
        let r = m.onMessage("a", type: "hello", ["deviceId": "x", "name": "A", "timeBaseId": "tb"], tNs: 8).1
        XCTAssertEqual(String(decoding: try XCTUnwrap(r), as: UTF8.self), #"{"type":"start","captureId":"cap-1","tMasterNs":8}"#)
        XCTAssertEqual(m.stop(tNs: 9).map { String(decoding: $0.1, as: UTF8.self) }, [#"{"type":"stop","captureId":"cap-1","tMasterNs":9}"#])
        XCTAssertNil(m.captureId)
        XCTAssertTrue(m.stop(tNs: 10).isEmpty)
    }

    func testTopDeSynchroDeBoutEnBout() throws {
        let m = MasterMesh(deviceId: "d")
        _ = m.onConnecting("a", name: "A", tNs: 0); _ = m.onConnected("a", tNs: 0)
        _ = m.onConnecting("b", name: "B", tNs: 0)   // pas connecté : pas de top
        let (logs, sends) = m.syncRound(roundId: "top-1", counter: 3, windowMs: 15000, tNs: 5)
        XCTAssertEqual(logs, [MeshLog(5, "local", "top de synchro top-1 envoyé à 1 esclave(s)")])
        XCTAssertEqual(sends.map(\.0), ["a"])
        XCTAssertEqual(String(decoding: sends[0].1, as: UTF8.self), #"{"type":"sync_round","roundId":"top-1","tMasterNs":5,"windowMs":15000,"counter":3}"#)
        // Le résultat de l'esclave arrive avant celui du maître : le calcul attend, puis se fait.
        let d: Int64 = 4_000_000
        let heard: [[String: Any]] = [["emitterHex": "AAAA", "counter": 3, "tNs": NSNumber(value: 1_000_000 + d)], ["emitterHex": "BBBB", "counter": 3, "tNs": NSNumber(value: 3_000_000 + d)]]
        let r1 = m.onMessage("a", type: "sync_result", ["roundId": "top-1", "emitterHex": "BBBB", "heard": heard, "timeBaseId": "tb"], tNs: 20).0
        XCTAssertEqual(r1.map(\.what), ["résultat du top : 2 chirp(s)"])
        XCTAssertNil(m.peers["a"]?.audio)
        // Un résultat d'un autre top est ignoré.
        XCTAssertTrue(m.onMessage("a", type: "sync_result", ["roundId": "autre", "emitterHex": "BBBB", "heard": heard, "timeBaseId": "tb"], tNs: 21).0.allSatisfy { !$0.what.hasPrefix("résultat") })
        let own = m.onOwnRound(roundId: "top-1", masterHex: "AAAA", heard: [HeardChirp(emitterHex: "AAAA", counter: 3, tNs: 1_000_000), HeardChirp(emitterHex: "BBBB", counter: 3, tNs: 3_000_000)], tNs: 30)
        XCTAssertEqual(own.map(\.what), ["maître : 2 chirp(s) identifié(s)", "A : entendu, décalage 4,0 ms ± 1,0"])
        XCTAssertEqual(m.peers["a"]?.audio?.offsetNs, d)
        XCTAssertTrue(m.onOwnRound(roundId: "autre", masterHex: "AAAA", heard: [], tNs: 31).isEmpty)
        // Un nouveau top efface l'ancien résultat.
        _ = m.syncRound(roundId: "top-2", counter: 4, windowMs: 15000, tNs: 40)
        XCTAssertNil(m.peers["a"]?.audio)
    }

    func testCapteursEtMedias() {
        let m = MasterMesh(deviceId: "d")
        _ = m.onConnecting("a", name: "A", tNs: 0); _ = m.onConnected("a", tNs: 0)
        let l = m.onMessage("a", type: "sensors", ["list": [["kind": "MICRO", "label": "Micro", "present": true, "active": true],
                                                          ["kind": "BARO", "label": "Baromètre", "present": true, "active": false, "detail": "présent, non enregistré"],
                                                          ["kind": "DEPTH", "label": "Profondeur (LiDAR)", "present": false, "active": false]]], tNs: 5).0
        XCTAssertEqual(l.last?.what, "capteurs : Micro : actif, Baromètre : présent, inactif (présent, non enregistré), Profondeur (LiDAR) : absent")
        XCTAssertEqual(m.peers["a"]?.sensors.filter(\.active).map(\.label), ["Micro"])
        let n = m.onMessage("a", type: "media", ["payloadId": NSNumber(value: 1), "name": "capture_x.wav", "bytes": NSNumber(value: 96044)], tNs: 6).0
        XCTAssertEqual(n.last?.what, "média annoncé : capture_x.wav (96044 o)")
        XCTAssertEqual(m.peers["a"]?.media, 1)
    }

    func testBandeauEsclave() {
        XCTAssertEqual(SyncDisplay.slaveBanner(masterName: nil, lastPingAgeS: nil), SyncDisplay.Banner(text: "Recherche du maître…", level: .wait))
        XCTAssertEqual(SyncDisplay.slaveBanner(masterName: "Pixel", lastPingAgeS: nil).level, .wait)
        XCTAssertEqual(SyncDisplay.slaveBanner(masterName: "Pixel", lastPingAgeS: 3).text, "Connecté à Pixel · dernier ping il y a 3 s")
        XCTAssertEqual(SyncDisplay.slaveBanner(masterName: "Pixel", lastPingAgeS: 12).level, .error)
    }
}
