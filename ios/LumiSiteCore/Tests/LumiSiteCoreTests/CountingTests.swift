import XCTest
@testable import LumiSiteCore

/// Règle des versions dans `Counting.count`, appliquée au journal brut (`events`), pas à `current`. Données fictives.
final class CountingTests: XCTestCase {
    private func newVisit() throws -> VisitFolder {
        let site = Site(id: Ids.new("site"), name: "Essai iPad", origin: LatLon(lat: 45.0, lon: 3.0),
                        originSource: "COORDINATES", createdUtcMs: Clock.utcMs())
        return try VisitFolder(parent: URL(fileURLWithPath: NSTemporaryDirectory() + UUID().uuidString, isDirectory: true),
                               site: site, name: "Visite fictive",
                               device: Device(id: Ids.new("dev"), model: "iPad", osVersion: "17", appVersion: "test"))
    }
    private let item = CatalogItem(version: "lumisite-catalog-2.0", code: "LS_ECLAIRAGE_DOWNLIGHT",
                                   label: "Downlight encastré au plafond", famille: "ECLAIRAGE")

    func testEditionQuiChangeDePiece() throws {
        let v = try newVisit()
        let a = try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall", quantite: 2))
        try v.setDetails(a.id, try SurveyDetails(niveau: "RDC", piece: "Bureau", quantite: 2))
        XCTAssertEqual(v.events.count, 2)
        XCTAssertEqual(Counting.count(v.events), [
            LevelCount(niveau: "RDC", total: 2, rooms: [RoomCount(piece: "Bureau", total: 2)]),
        ])
        XCTAssertEqual(Counting.count(v.events), v.counts())
    }

    func testSuppressionRetireLObjet() throws {
        let v = try newVisit()
        let a = try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall"))
        try v.place(item, at: Enu(e: 1, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall"))
        try v.delete(a.id)
        XCTAssertEqual(Counting.count(v.events), [
            LevelCount(niveau: "RDC", total: 1, rooms: [RoomCount(piece: "Hall", total: 1)]),
        ])
    }

    func testChaineDeTroisVersions() throws {
        let v = try newVisit()
        let a = try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "N-1", piece: "Local"))
        let a2 = try XCTUnwrap(try v.move(a.id, to: Enu(e: 1, n: 1)))
        try v.setDetails(a2.id, try SurveyDetails(niveau: "R+1", piece: "Palier", quantite: 3))
        let expected = [LevelCount(niveau: "R+1", total: 3, rooms: [RoomCount(piece: "Palier", total: 3)])]
        XCTAssertEqual(Counting.count(v.events), expected)
        // L'ordre du journal ne change rien.
        XCTAssertEqual(Counting.count(Array(v.events.reversed())), expected)
    }

    func testSuppressionPuisAnnulation() throws {
        let v = try newVisit()
        let a = try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall", quantite: 4))
        let del = try XCTUnwrap(try v.delete(a.id))
        XCTAssertEqual(Counting.count(v.events), [])
        try v.undelete(del.id)
        XCTAssertEqual(Counting.count(v.events), [
            LevelCount(niveau: "RDC", total: 4, rooms: [RoomCount(piece: "Hall", total: 4)]),
        ])
    }

    func testPieceVideEgaleNonRenseigne() throws {
        let line = #"{"catalog_version":"v","ls_code":"c","ls_label":"l","ls_famille":"f","block_name":"b","details":{"niveau":"RDC","piece":"%@"}}"#
        func event(_ piece: String) throws -> SurveyEvent {
            let payload = try JSONDecoder().decode(SurveyPayload.self, from: Data(line.replacingOccurrences(of: "%@", with: piece).utf8))
            return SurveyEvent(id: Ids.new("srv"), t: Stamp(utcEpochMs: 0, monotonicNs: 0, timeBaseId: "tb"), kind: "c",
                               positionSource: "MANUAL_MAP", payload: payload)
        }
        let v = try newVisit()
        try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Accueil"))
        try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC"))
        let events = v.events + [try event(""), try event("   ")]
        XCTAssertEqual(Counting.count(events), [
            LevelCount(niveau: "RDC", total: 4, rooms: [RoomCount(piece: "Accueil", total: 1), RoomCount(piece: nil, total: 3)]),
        ])
    }
}
