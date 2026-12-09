import XCTest
@testable import LumiSiteCore

/// Données entièrement fictives. Avec LUMISITE_VISITE_SORTIE, le dossier est gardé pour être relu par le code Android.
final class VisitFolderTests: XCTestCase {
    func testVisiteFictive() throws {
        let kept = ProcessInfo.processInfo.environment["LUMISITE_VISITE_SORTIE"]
        let parent = URL(fileURLWithPath: kept ?? NSTemporaryDirectory() + UUID().uuidString, isDirectory: true)

        let site = Site(id: Ids.new("site"), name: "Essai iPad", origin: LatLon(lat: 45.0, lon: 3.0),
                        originSource: "COORDINATES", createdUtcMs: Clock.utcMs())
        let visit = try VisitFolder(parent: parent, site: site, name: "Visite fictive",
                                    device: Device(id: Ids.new("dev"), model: "iPad", osVersion: "17", appVersion: "test"))
        let item = CatalogItem(version: "lumisite-catalog-2.0", code: "LS_ECLAIRAGE_DOWNLIGHT",
                               label: "Downlight encastré au plafond", famille: "ECLAIRAGE")

        let kept1 = try visit.place(item, at: Enu(e: 1, n: 2), note: "témoin",
                                    details: try SurveyDetails(niveau: "N-1", piece: "Local fictif", quantite: 3, etat: EtatProposes.enService))
        let toMove = try visit.place(item, at: Enu(e: 3, n: 4),
                                     details: try SurveyDetails(niveau: "RDC", piece: "Hall fictif", quantite: 2, etat: "état libre"))
        let toDelete = try visit.place(item, at: Enu(e: 5, n: 6))
        try visit.move(toMove.id, to: Enu(e: 7.5, n: -8.25))
        try visit.delete(toDelete.id)
        try visit.seal()

        XCTAssertEqual(visit.current.count, 2)
        XCTAssertEqual(visit.current.first?.id, kept1.id)
        XCTAssertEqual(visit.url.lastPathComponent, visit.header.id)
    }
}
