import XCTest
@testable import LumiSiteCore

/// Données entièrement fictives.
final class DetailsTests: XCTestCase {
    private func newVisit() throws -> VisitFolder {
        let site = Site(id: Ids.new("site"), name: "Essai iPad", origin: LatLon(lat: 45.0, lon: 3.0),
                        originSource: "COORDINATES", createdUtcMs: Clock.utcMs())
        return try VisitFolder(parent: URL(fileURLWithPath: NSTemporaryDirectory() + UUID().uuidString, isDirectory: true),
                               site: site, name: "Visite fictive",
                               device: Device(id: Ids.new("dev"), model: "iPad", osVersion: "17", appVersion: "test"))
    }
    private let item = CatalogItem(version: "lumisite-catalog-2.0", code: "LS_ECLAIRAGE_DOWNLIGHT",
                                   label: "Downlight encastré au plafond", famille: "ECLAIRAGE")

    func testValidation() throws {
        XCTAssertThrowsError(try SurveyDetails(quantite: 0)) { XCTAssertEqual($0 as? DetailsError, .quantiteInvalide(0)) }
        XCTAssertThrowsError(try SurveyDetails(quantite: -3))
        let d = try SurveyDetails(niveau: "  N-1 ", piece: "   ", quantite: 3, etat: " éteint")
        XCTAssertEqual(d.niveau, "N-1")
        XCTAssertNil(d.piece)
        XCTAssertEqual(d.etat, "éteint")
        XCTAssertEqual(try SurveyDetails().quantiteEffective, 1)
        XCTAssertTrue(try SurveyDetails(niveau: " ").isEmpty)
        XCTAssertEqual(EtatProposes.all, ["en service", "éteint", "hors service"])
    }

    func testEcritureEtAnciennesVisites() throws {
        let v = try newVisit()
        let plain = try v.place(item, at: Enu(e: 0, n: 0))
        XCTAssertNil(plain.payload?.details)
        let empty = try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: " "))
        XCTAssertNil(empty.payload?.details)
        let line = String(decoding: try JSONEncoder().encode(plain.payload), as: UTF8.self)
        XCTAssertFalse(line.contains("details"))
        // Ancienne visite : payload sans details, ou details étranger avec quantite 0.
        let old = Data(#"{"catalog_version":"v","ls_code":"c","ls_label":"l","ls_famille":"f","block_name":"b"}"#.utf8)
        XCTAssertNil(try JSONDecoder().decode(SurveyPayload.self, from: old).details)
        let odd = Data(#"{"niveau":"RDC","quantite":0,"puissance_W":12.5}"#.utf8)
        let d = try JSONDecoder().decode(SurveyDetails.self, from: odd)
        XCTAssertEqual(d.niveau, "RDC")
        XCTAssertNil(d.quantite)
    }

    func testConservationDeplacementDuplicationAnnulation() throws {
        let v = try newVisit()
        let d = try SurveyDetails(niveau: "N-1", piece: "Local technique", quantite: 4, etat: EtatProposes.horsService)
        let e = try v.place(item, at: Enu(e: 1, n: 1), details: d)
        let moved = try XCTUnwrap(try v.move(e.id, to: Enu(e: 2, n: 2)))
        XCTAssertEqual(moved.payload?.details, d)
        let copy = try XCTUnwrap(try v.duplicate(moved.id, at: Enu(e: 3, n: 3)))
        XCTAssertEqual(copy.payload?.details, d)
        XCTAssertNotEqual(copy.id, moved.id)
        XCTAssertNil(copy.supersedes)
        let del = try XCTUnwrap(try v.delete(copy.id))
        XCTAssertEqual(v.current.count, 1)
        let back = try XCTUnwrap(try v.undelete(del.id))
        XCTAssertEqual(back.payload?.details, d)
        XCTAssertNil(back.deleted)
        XCTAssertEqual(v.current.count, 2)
        XCTAssertNil(try v.undelete(e.id)) // pas supprimé : rien à annuler
        let changed = try XCTUnwrap(try v.setDetails(moved.id, try SurveyDetails(niveau: "N-1", quantite: 2)))
        XCTAssertNil(changed.payload?.details?.piece)
        XCTAssertEqual(changed.payload?.details?.quantite, 2)
    }

    func testComptage() throws {
        let v = try newVisit()
        try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall", quantite: 3))
        try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall"))
        try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Bureau", quantite: 2))
        try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "N-1", piece: "Local"))
        try v.place(item, at: Enu(e: 0, n: 0)) // sans niveau ni pièce
        let gone = try v.place(item, at: Enu(e: 0, n: 0), details: try SurveyDetails(niveau: "RDC", piece: "Hall", quantite: 10))
        try v.delete(gone.id)
        let c = v.counts()
        XCTAssertEqual(c, [
            LevelCount(niveau: "N-1", total: 1, rooms: [RoomCount(piece: "Local", total: 1)]),
            LevelCount(niveau: "RDC", total: 6, rooms: [RoomCount(piece: "Bureau", total: 2), RoomCount(piece: "Hall", total: 4)]),
            LevelCount(niveau: nil, total: 1, rooms: [RoomCount(piece: nil, total: 1)]),
        ])
    }

    func testChampsDeLaFicheObjet() throws {
        XCTAssertThrowsError(try SurveyDetails(puissanceW: 0)) { XCTAssertEqual($0 as? DetailsError, .puissanceInvalide) }
        XCTAssertThrowsError(try SurveyDetails(puissanceW: 5001))
        XCTAssertThrowsError(try SurveyDetails(tempCouleurK: 999)) { XCTAssertEqual($0 as? DetailsError, .temperatureInvalide) }
        XCTAssertThrowsError(try SurveyDetails(status: "inconnu")) { XCTAssertEqual($0 as? DetailsError, .statutInconnu("inconnu")) }
        XCTAssertEqual(StatutProposes.all, ["existant", "projeté", "à déposer", "en défaut"])
        let d = try SurveyDetails(niveau: "RDC", status: "à déposer", sousType: "PAR20", technologie: " LED ", culot: "GU10",
                                  puissanceW: 12.5, tempCouleurK: 2700, refEtiquette: "ref-1")
        XCTAssertEqual(d.technologie, "LED")
        // Mêmes clés que la fiche Android.
        let json = String(decoding: try JSONEncoder().encode(d), as: UTF8.self)
        for k in ["\"niveau\"", "\"status\"", "\"sous_type\"", "\"technologie\"", "\"culot\"", "\"puissance_W\"", "\"temp_couleur_K\"", "\"ref_etiquette\""] {
            XCTAssertTrue(json.contains(k), k)
        }
        XCTAssertFalse(json.contains("\"piece\""))
        XCTAssertEqual(try JSONDecoder().decode(SurveyDetails.self, from: Data(json.utf8)), d)
        // Valeurs étrangères invalides : ignorées à la relecture.
        let odd = try JSONDecoder().decode(SurveyDetails.self, from: Data(#"{"puissance_W":-4,"temp_couleur_K":50000}"#.utf8))
        XCTAssertNil(odd.puissanceW)
        XCTAssertNil(odd.tempCouleurK)
        XCTAssertTrue(odd.isEmpty)
    }
}
