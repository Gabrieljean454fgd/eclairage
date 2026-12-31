import XCTest
@testable import LumiSiteCore

/// Mêmes textes et mêmes valeurs que `SerialTextsTest.kt` (Android, commit 11e0316).
final class SerialTextsTests: XCTestCase {
    func testRefus() {
        XCTAssertEqual(SerialTexts.refusal(.distance), "A et B sont trop proches (0,3 m minimum). Choisissez deux points plus éloignés.")
        XCTAssertEqual(SerialTexts.refusal(.count), "Nombre d'objets : de 2 à 200.")
        XCTAssertEqual(SerialTexts.refusal(.spacing), "Écart trop petit : 0,3 m minimum entre deux objets.")
        XCTAssertEqual(SerialTexts.refusal(.coord), "Point hors du plan : touchez de nouveau la carte.")
    }

    func testResumes() {
        let s = SerialTexts.summaryByCount(6, distM: 21.0)
        XCTAssertEqual(s.title, "6 objets, de A à B : 21,0 m")
        XCTAssertEqual(s.detail, "A et B comptent parmi les 6. Écart régulier de 4,20 m.")
        let t = SerialTexts.summaryBySpacing(6, distM: 21.0, spacingM: 4.0)
        XCTAssertEqual(t.title, "6 objets, de A à B : 21,0 m")
        XCTAssertEqual(t.detail, "Dernier objet à 20,0 m, à 1,0 m de B.")
        let u = SerialTexts.summaryBySpacing(5, distM: 10.0, spacingM: 2.5)
        XCTAssertEqual(u.title, "5 objets, de A à B : 10,0 m")
        XCTAssertEqual(u.detail, "B est atteint. Écart de 2,50 m.")
    }

    func testBoutonEtMessages() {
        XCTAssertEqual(SerialTexts.postButton(6), "Poser les 6 objets")
        XCTAssertEqual(SerialTexts.undoTitle(6), "Retirer les 6 objets de la série ?")
        XCTAssertEqual(SerialTexts.doneMessage(done: 6, total: 6), "6 objets posés. Annuler les retire tous.")
        XCTAssertEqual(SerialTexts.doneMessage(done: 4, total: 6), "Série interrompue : 4 objets posés sur 6. Annuler les retire tous.")
    }
}
