import XCTest
@testable import LumiSiteCore

/// Lit le vrai catalogue du dépôt (jamais copié) : tous les codes LS_* doivent se lire.
final class CatalogReaderTests: XCTestCase {
    private var catalogURL: URL {
        // .../ios/LumiSiteCore/Tests/LumiSiteCoreTests/<ce fichier> → racine du dépôt = 5 niveaux au-dessus.
        var url = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { url.deleteLastPathComponent() }
        return url.appendingPathComponent("catalog/lumisite_catalog_2.json")
    }

    func testTousLesCodesSeLisent() throws {
        let cat = try CatalogReader.read(at: catalogURL)
        // Comptage indépendant du lecteur : le nombre d'entrées du JSON brut.
        let raw = try JSONSerialization.jsonObject(with: Data(contentsOf: catalogURL)) as! [String: Any]
        let rawItems = raw["items"] as! [[String: Any]]
        XCTAssertFalse(rawItems.isEmpty)
        XCTAssertEqual(cat.items.count, rawItems.count)
        XCTAssertEqual(cat.items.map(\.code), rawItems.map { $0["code"] as! String })
        XCTAssertEqual(cat.version, "lumisite-catalog-2.0")
        XCTAssertTrue(cat.items.allSatisfy { $0.code.hasPrefix("LS_") && !$0.label.isEmpty && !$0.famille.isEmpty })
        XCTAssertEqual(Set(cat.items.map(\.code)).count, cat.items.count, "codes en double")
        XCTAssertTrue(cat.items.contains { $0.code == "LS_ECLAIRAGE_DOWNLIGHT" })
    }

    func testEntreeInvalide() {
        XCTAssertThrowsError(try CatalogReader.read(data: Data(#"{"version":"v","items":[{"label":"x","famille":"f"}]}"#.utf8))) {
            XCTAssertEqual($0 as? CatalogError, .entreeInvalide(index: 0))
        }
        XCTAssertThrowsError(try CatalogReader.read(data: Data("pas du json".utf8)))
    }
}
