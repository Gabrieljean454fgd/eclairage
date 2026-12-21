import XCTest
@testable import LumiSiteCore

/// Mêmes fixtures que `SyncFixturesTest.kt` (cœur Android) : `fixtures/sync/`.
final class SyncFixturesTests: XCTestCase {
    private static let dir: URL = {
        var u = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { u.deleteLastPathComponent() }
        return u.appendingPathComponent("fixtures/sync")
    }()
    private func file(_ n: String) -> URL { Self.dir.appendingPathComponent(n) }
    private func json(_ n: String) throws -> Any { try JSONSerialization.jsonObject(with: Data(contentsOf: file(n))) }
    private func parsed(_ d: Data) throws -> NSDictionary { NSDictionary(dictionary: try XCTUnwrap(JSONSerialization.jsonObject(with: d) as? [String: Any])) }

    private func tmp() throws -> URL {
        let u = FileManager.default.temporaryDirectory.appendingPathComponent("synchro-test-" + UUID().uuidString)
        try FileManager.default.createDirectory(at: u, withIntermediateDirectories: true)
        return u
    }

    // MARK: - Identifiant acoustique et signal

    func testIdentifiantAcoustiqueIdentiqueAAndroid() throws {
        for o in try XCTUnwrap(json("ids.json") as? [[String: Any]]) {
            XCTAssertEqual(IdFrame.idOf(o["deviceId"] as! String), (o["id"] as! NSNumber).intValue, "\(o)")
        }
    }

    func testSignalPuisDecodageAllerRetour() {
        let s = IdFrame.signal(id: 0x1234, counter: 7)
        XCTAssertEqual(s.count, IdFrame.offsetAfterChirpStart(48_000) + 32 * IdFrame.bitSamples(48_000))
        let d = IdFrame.decode(s, chirpStart: 0)
        XCTAssertEqual(d, IdFrame.Decoded(emitterId: 0x1234, counter: 7, ok: true))
        XCTAssertEqual(d?.hex, "1234")
        // Trame d'identifiant retardée de 14 ms (terrain 01/12) : le décodage nominal échoue, le décodage tolérant la retrouve.
        let off = IdFrame.offsetAfterChirpStart(48_000)
        let late = Array(s[0..<off]) + [Float](repeating: 0, count: 672) + Array(s[off...])
        XCTAssertNotEqual(IdFrame.decode(late, chirpStart: 0)?.ok, true)
        XCTAssertEqual(IdFrame.decodeRobust(late, chirpStart: 0), IdFrame.Decoded(emitterId: 0x1234, counter: 7, ok: true))
    }

    func testDebitDifferentDe48kHz() {
        let rate = 44_100
        let s = IdFrame.signal(id: 0xBEEF, counter: 200, rate: rate)
        let d = IdFrame.decode(s, chirpStart: 0, rate: rate)
        XCTAssertEqual(d, IdFrame.Decoded(emitterId: 0xBEEF, counter: 200, ok: true))
    }

    // MARK: - WAV produit par Kotlin

    private func wavSamples() throws -> [Float] {
        let d = try Data(contentsOf: file("round_two_chirps.wav"))
        XCTAssertEqual(String(decoding: d.prefix(4), as: UTF8.self), "RIFF")
        let n = (d.count - 44) / 2
        return (0..<n).map { i in
            let lo = UInt16(d[44 + 2 * i]), hi = UInt16(d[45 + 2 * i])
            return Float(Int16(bitPattern: lo | (hi << 8))) / 32768
        }
    }

    func testDetectionDansUnWavKotlin() throws {
        let heard = MultiChirp.detectAll(try wavSamples(), template: Chirp.generate())
        XCTAssertEqual(heard.map { $0.index }, [24_000, 81_600])
        XCTAssertEqual(heard.map { $0.frame?.hex }, ["1234", "BEEF"])
        XCTAssertTrue(heard.allSatisfy { $0.frame?.ok == true && $0.frame?.counter == 7 })
    }

    func testChirpsEntendusEnNanosecondes() throws {
        let heard = MultiChirp.detectAll(try wavSamples(), template: Chirp.generate())
        let h = heardChirps(from: heard, startNs: 5_000_000_000, rate: 48_000)
        XCTAssertEqual(h, [HeardChirp(emitterHex: "1234", counter: 7, tNs: 5_500_000_000),
                           HeardChirp(emitterHex: "BEEF", counter: 7, tNs: 5_000_000_000 + 81_600 * 1_000_000_000 / 48_000)])
    }

    func testRienDansLeSilence() {
        XCTAssertTrue(MultiChirp.detectAll([Float](repeating: 0, count: 20_000), template: Chirp.generate()).isEmpty)
        XCTAssertTrue(MultiChirp.detectAll([Float](repeating: 0, count: 100), template: Chirp.generate()).isEmpty)
    }

    // MARK: - Archive de synchro

    func testArchiveDeLaFixtureRelueParSwift() throws {
        let copy = try tmp().appendingPathComponent("a")
        try FileManager.default.copyItem(at: file("archive_ios"), to: copy)
        let a = try XCTUnwrap(SynchroArchive.open(dir: copy))
        XCTAssertEqual(a.header.role, "esclave")
        XCTAssertEqual(a.header.masterName, "Pixel maître")
        XCTAssertEqual(a.header.clockOffsetNs, -1_500_000)
        XCTAssertTrue(a.isStopped())
        XCTAssertEqual(a.journalLines().count, 3)
        XCTAssertEqual(a.sensorLines().count, 3)
        a.close()
    }

    func testArchiveEcritePuisRelue() throws {
        let dir = try tmp().appendingPathComponent("s")
        let h = SynchroHeader(role: SynchroHeader.roleEsclave, startedUtcMs: 1_766_000_000_000, deviceName: "iOS · iPad", deviceId: "ipad-0f0e0d0c")
        let a = try SynchroArchive.create(dir: dir, header: h)
        XCTAssertFalse(a.isStopped())
        a.setMasterName("Pixel maître")
        a.bind(siteId: "site-test", visitId: "visite-test")
        a.setClockOffset(offsetNs: -1_500_000, uncertaintyNs: 2_500_000, timeBaseId: "ios-tb")
        a.appendJournal(appareil: "local", quoi: "citation \" et \\ barre", tMonoNs: 1000, utcMs: 1_766_000_000_100)
        a.appendSensor(tMonoNs: 1000, capteur: "AC,CEL", x: 0.1, y: 0.2, z: 9.8)
        a.markStopped()
        XCTAssertTrue(a.isStopped())
        XCTAssertEqual(a.journalLines().last, #"{"t_mono_ns":1766000000000,"utc_ms":1766000000000,"appareil":"local","quoi":"synchro arrêtée"}"#)
        XCTAssertEqual(a.sensorLines().first, "t_mono_ns,capteur,x,y,z")
        XCTAssertEqual(a.sensorLines().last, "1000,AC_CEL,0.1,0.2,9.8")
        a.close()
        // Le fichier d'en-tête porte les clés de Kotlin (camelCase) et se relit à l'identique.
        let raw = try JSONSerialization.jsonObject(with: Data(contentsOf: dir.appendingPathComponent("synchro_header.json"))) as! [String: Any]
        XCTAssertEqual(raw["format"] as? String, "lumisite.synchro/1")
        XCTAssertEqual(raw["startedUtcMs"] as? Int64, 1_766_000_000_000)
        XCTAssertEqual(raw["clockOffsetNs"] as? Int64, -1_500_000)
        XCTAssertNil(raw["gap"])
        let again = try XCTUnwrap(SynchroArchive.open(dir: dir))
        XCTAssertEqual(again.header.siteId, "site-test")
        XCTAssertEqual(again.header.timeBaseId, "ios-tb")
        XCTAssertEqual(SynchroArchive.resumableDirs(root: dir.deletingLastPathComponent(), nowUtcMs: 1_766_000_100_000), [])
        again.close()
    }

    func testReprisePossibleTantQueNonArretee() throws {
        let root = try tmp()
        let dir = root.appendingPathComponent("s1")
        let a = try SynchroArchive.create(dir: dir, header: SynchroHeader(role: "esclave", startedUtcMs: 1_000, deviceName: "x", deviceId: "d"))
        a.close()
        XCTAssertEqual(SynchroArchive.resumableDirs(root: root, nowUtcMs: 2_000).map { $0.lastPathComponent }, ["s1"])
        XCTAssertTrue(SynchroArchive.resumableDirs(root: root, nowUtcMs: 1_000 + 13 * 3_600_000).isEmpty)
    }

    func testLigneDeJournalAuFormatAndroid() {
        XCTAssertEqual(SynchroArchive.journalLine(appareil: "local", quoi: "a\nb", tMonoNs: 1, utcMs: 2),
                       "{\"t_mono_ns\":1,\"utc_ms\":2,\"appareil\":\"local\",\"quoi\":\"a b\"}\n")
    }

    // MARK: - Messages de l'esclave (lus par MeshMsg.decode côté Kotlin)

    func testMessagesIdentiquesAuxFixturesKotlin() throws {
        let heard = [HeardChirp(emitterHex: "BEEF", counter: 7, tNs: 1_234_567_890_123), HeardChirp(emitterHex: "A1B2", counter: 7, tNs: 1_234_999_999_999)]
        XCTAssertEqual(try parsed(MeshWire.syncResult(roundId: "top-1", emitterHex: "A1B2", heard: heard, timeBaseId: "ios-tb")), try parsed(Data(contentsOf: file("sync_result.json"))))
        XCTAssertEqual(try parsed(MeshWire.syncResult(roundId: "top-2", emitterHex: "A1B2", heard: [], timeBaseId: "ios-tb", error: "micro indisponible")),
                       try parsed(Data(contentsOf: file("sync_result_erreur.json"))))
        XCTAssertEqual(try parsed(MeshWire.media(payloadId: 123_456_789_012, name: "capture_x.wav", tStartNs: 1000, tEndNs: 2000, bytes: 4096,
                                                 sha256: "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855", timeBaseId: "ios-tb")),
                       try parsed(Data(contentsOf: file("media.json"))))
        XCTAssertEqual(try parsed(MeshWire.pong(seq: 4, tMasterTxNs: 100, tSlaveRxNs: 250, tSlaveTxNs: 260)), try parsed(Data(contentsOf: file("pong.json"))))
        XCTAssertEqual(try parsed(MeshWire.status(capture: "CAPTURING", tSlaveNs: 999, timeBaseId: "ios-tb")), try parsed(Data(contentsOf: file("status.json"))))
    }

    func testLesEntiersRestentDesEntiers() {
        // Un Double (« 1.0E12 ») ferait rejeter le message par Android.
        let s = String(decoding: MeshWire.media(payloadId: 9_007_199_254_740_993, name: "x.wav", tStartNs: 1_700_000_000_000_000_000, tEndNs: 1_700_000_000_000_000_001,
                                                bytes: 5_800_000, sha256: "00", timeBaseId: "t"), as: UTF8.self)
        XCTAssertTrue(s.contains("\"payloadId\":9007199254740993"), s)
        XCTAssertTrue(s.contains("\"tStartNs\":1700000000000000000"), s)
        XCTAssertFalse(s.contains("e+"), s)
        XCTAssertFalse(s.replacingOccurrences(of: "x.wav", with: "x").contains("."), s)
    }

    // MARK: - Automate de l'esclave

    private func run(_ p: inout SlaveProtocol, _ json: String, rx: Int64 = 10, now: Int64 = 20) throws -> [SlaveEffect] {
        let m = try XCTUnwrap(MeshWire.decode(Data(json.utf8)))
        return p.handle(type: m.type, m.fields, tRxNs: rx, nowNs: { now })
    }

    func testPingDonnePong() throws {
        var p = SlaveProtocol(deviceId: "d", name: "n", timeBaseId: "tb")
        let e = try run(&p, #"{"type":"ping","seq":4,"tMasterTxNs":100}"#, rx: 250, now: 260)
        XCTAssertEqual(e, [.send(MeshWire.pong(seq: 4, tMasterTxNs: 100, tSlaveRxNs: 250, tSlaveTxNs: 260))])
    }

    func testDemarrageArretEtMauvaisIdentifiant() throws {
        var p = SlaveProtocol(deviceId: "d", name: "n", timeBaseId: "tb")
        XCTAssertTrue(try run(&p, #"{"type":"start","captureId":"c1","tMasterNs":1}"#).contains(.startCapture(captureId: "c1")))
        XCTAssertEqual(p.capture, "CAPTURING")
        XCTAssertTrue(try run(&p, #"{"type":"stop","captureId":"autre","tMasterNs":1}"#).isEmpty)
        XCTAssertEqual(p.capture, "CAPTURING")
        XCTAssertTrue(try run(&p, #"{"type":"stop","captureId":"c1","tMasterNs":1}"#).contains(.stopCapture))
        XCTAssertEqual(p.capture, "STOPPED")
    }

    func testVisiteLieePuisFin() throws {
        var p = SlaveProtocol(deviceId: "d", name: "n", timeBaseId: "tb")
        XCTAssertTrue(try run(&p, #"{"type":"visit_bind","siteId":"s","visitId":"v1","siteName":"Chapelle"}"#).contains(.bind(siteId: "s", visitId: "v1", siteName: "Chapelle")))
        XCTAssertFalse(try run(&p, #"{"type":"visit_end","visitId":"v2"}"#).contains(.endVisit(visitId: "v2")))
        XCTAssertTrue(try run(&p, #"{"type":"visit_end","visitId":"v1"}"#).contains(.endVisit(visitId: "v1")))
        // Sans visite liée, l'ordre du maître est suivi (comportement d'avant).
        var q = SlaveProtocol(deviceId: "d", name: "n", timeBaseId: "tb")
        XCTAssertTrue(try run(&q, #"{"type":"visit_end","visitId":"v9"}"#).contains(.endVisit(visitId: "v9")))
    }

    func testTopDeSynchroEtHorlogeEtHelloMaitre() throws {
        var p = SlaveProtocol(deviceId: "d", name: "n", timeBaseId: "tb")
        XCTAssertEqual(try run(&p, #"{"type":"sync_round","roundId":"r1","tMasterNs":5,"windowMs":12000,"counter":3}"#), [.round(roundId: "r1", windowMs: 12_000, counter: 3)])
        XCTAssertTrue(try run(&p, #"{"type":"clock_info","offsetNs":-2500000,"uncertaintyNs":1000000,"timeBaseId":"x"}"#)
            .contains(.clockInfo(offsetNs: -2_500_000, uncertaintyNs: 1_000_000, timeBaseId: "x")))
        _ = try run(&p, #"{"type":"hello","deviceId":"m","name":"Pixel","role":"SAISIE_MAITRE","timeBaseId":"t","proto":2,"inconnu":true}"#)
        XCTAssertEqual(p.masterProto, 2)
        XCTAssertTrue(try run(&p, #"{"type":"futur_message"}"#).isEmpty)
    }

    func testDelaiDEmissionDansLaFenetre() {
        for r in [0, 1, 4_999, 123_456, Int.max / 2] {
            let d = SlaveProtocol.emitDelayMs(windowMs: 12_000, random: r)
            XCTAssertTrue(d >= 1_000 && d < 10_000, "\(d)")
        }
        let d = SlaveProtocol.emitDelayMs(windowMs: 6_000, random: 987_654)
        XCTAssertTrue(d >= 1_000 && d < 4_500, "\(d)")
        XCTAssertEqual(SlaveProtocol.emitDelayMs(windowMs: 1_000, random: 5), 1_000)
    }
}

/// Archive de synchro écrite par Swift, relue par `SynchroArchive.open` d'Android dans le job « relecture-android »
/// (variable LUMISITE_VISITE_SORTIE, comme la visite fictive).
final class SynchroArchiveSortieTests: XCTestCase {
    func testEcritureDeLArchiveRelueParAndroid() throws {
        guard let out = ProcessInfo.processInfo.environment["LUMISITE_VISITE_SORTIE"] else { return }
        let dir = URL(fileURLWithPath: out).appendingPathComponent("synchro-ios")
        try? FileManager.default.removeItem(at: dir)
        let a = try SynchroArchive.create(dir: dir, header: SynchroHeader(role: SynchroHeader.roleEsclave, startedUtcMs: 1_766_000_000_000,
                                                                         deviceName: "iOS · iPad de test", deviceId: "ipad-0f0e0d0c", timeBaseId: "ios-tb"))
        a.setMasterName("Pixel maître")
        a.bind(siteId: "site-test", visitId: "visite-test")
        a.setClockOffset(offsetNs: -1_500_000, uncertaintyNs: 2_500_000, timeBaseId: "ios-tb")
        a.appendJournal(appareil: "local", quoi: "top : 2 chirp(s) entendu(s), résultat envoyé au maître", tMonoNs: 2000, utcMs: 1_766_000_000_200)
        a.appendSensor(tMonoNs: 1000, capteur: "ACCEL", x: 0.1, y: 0.2, z: 9.8)
        a.appendSensor(tMonoNs: 2000, capteur: "GYRO", x: 0, y: 0, z: 0.01)
        a.markStopped()
        a.close()
    }
}
