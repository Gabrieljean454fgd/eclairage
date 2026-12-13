import XCTest
@testable import LumiSiteCore

final class DetailsFormTests: XCTestCase {
    func testValidationCommeAndroid() {
        XCTAssertNil(DetailsForm.validate("quantite", ""))
        XCTAssertNil(DetailsForm.validate("quantite", " 3 "))
        XCTAssertEqual(DetailsForm.validate("quantite", "0"), "Quantité invalide (entier, 1 ou plus)")
        XCTAssertEqual(DetailsForm.validate("quantite", "2,5"), "Quantité invalide (entier, 1 ou plus)")
        XCTAssertEqual(DetailsForm.validate("puissance_W", "abc"), "Puissance invalide (1 à 5000 W)")
        XCTAssertNil(DetailsForm.validate("puissance_W", "12,5"))
        XCTAssertEqual(DetailsForm.validate("temp_couleur_K", "500"), "Température de couleur invalide (1000 à 10000 K)")
        XCTAssertEqual(DetailsForm.validate("status", "autre"), "Statut inconnu")
        XCTAssertNil(DetailsForm.validate("etat", "n'importe quoi"))
    }

    func testConstructionEtRetour() throws {
        XCTAssertNil(try DetailsForm.build([:]))
        XCTAssertNil(try DetailsForm.build(["niveau": "  ", "quantite": ""]))
        let d = try XCTUnwrap(try DetailsForm.build(["niveau": "RDC", "piece": "Hall", "quantite": "3", "etat": "éteint",
                                                      "puissance_W": "12,5", "temp_couleur_K": "2700", "status": "existant"]))
        XCTAssertEqual(d.quantite, 3)
        XCTAssertEqual(d.puissanceW, 12.5)
        XCTAssertEqual(d.tempCouleurK, 2700)
        XCTAssertThrowsError(try DetailsForm.build(["quantite": "0"])) {
            XCTAssertEqual(($0 as? DetailsForm.FormError)?.message, "Quantité invalide (entier, 1 ou plus)")
        }
        let back = DetailsForm.values(d)
        XCTAssertEqual(back["puissance_W"], "12.5")
        XCTAssertEqual(back["temp_couleur_K"], "2700")
        XCTAssertEqual(try DetailsForm.build(back), d)
        XCTAssertEqual(DetailsForm.values(nil), [:])
    }
}
