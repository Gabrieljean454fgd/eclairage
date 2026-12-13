import XCTest
@testable import LumiSiteCore

/// Navigation du sélecteur sur le vrai catalogue du dépôt (jamais copié).
final class CatalogNavTests: XCTestCase {
    private func catalog() throws -> CatalogReader.Catalog {
        var url = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { url.deleteLastPathComponent() }
        return try CatalogReader.read(at: url.appendingPathComponent("catalog/lumisite_catalog_2.json"))
    }

    func testFamillesEtTypes() throws {
        let cat = try catalog()
        XCTAssertEqual(cat.items.count, 99)
        let f = cat.families()
        XCTAssertEqual(f.first, "ECLAIRAGE")
        XCTAssertEqual(f.last, "AUTRE", "« Autre » toujours en dernier")
        XCTAssertEqual(Set(f).count, f.count)
        XCTAssertEqual(f.flatMap { cat.types($0) }.count, 99)
        XCTAssertEqual(CatalogReader.Catalog.familyLabel("CAMERA"), "Caméra et sûreté")
        XCTAssertEqual(CatalogReader.Catalog.familyLabel("INCONNUE"), "INCONNUE")
    }

    func testRechercheInsensibleAuxAccents() throws {
        let cat = try catalog()
        XCTAssertTrue(cat.search("downlight").contains { $0.code == "LS_ECLAIRAGE_DOWNLIGHT" })
        XCTAssertTrue(cat.search("ÉCLAIRAGE downlight").contains { $0.code == "LS_ECLAIRAGE_DOWNLIGHT" })
        XCTAssertEqual(cat.search("").count, 99)
        XCTAssertEqual(cat.search("zzzzqqq").count, 0)
        XCTAssertEqual(cat.search("secours").map(\.code), cat.search("SECOURS").map(\.code))
        // Ancien nom (catalogue 1.0) : « spot » désigne le downlight d'origine.
        XCTAssertEqual(cat.byCodeOrLegacy("spot")?.code, "LS_ECLAIRAGE_DOWNLIGHT")
        XCTAssertEqual(cat.byCodeOrLegacy("LS_ECLAIRAGE_DOWNLIGHT")?.code, "LS_ECLAIRAGE_DOWNLIGHT")
        XCTAssertNil(cat.byCodeOrLegacy("n'existe pas"))
    }

    func testLibelleCourtEtRecents() {
        XCTAssertEqual(LsText.shortLabel("Encastré au plafond", famille: "ECLAIRAGE"), "Écl. enc. plaf.")
        XCTAssertEqual(LsText.shortLabel("Downlight encastré au plafond", famille: "ECLAIRAGE"), "Écl. downlight enc. plaf.")
        XCTAssertEqual(LsText.normalize("  Éclairage d'Été – 3.5 "), "eclairage d ete – 3 5")
        XCTAssertEqual(LsRecents.push(["a", "b", "c"], "c", limit: 3), ["c", "a", "b"])
        XCTAssertEqual(LsRecents.push(["a", "b", "c"], "d", limit: 3), ["d", "a", "b"])
    }
}
