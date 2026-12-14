import XCTest

/// Parcours rejouables (équivalent des parcours Maestro d'Android) : l'appli est lancée avec `-uitest`
/// (pas de synchro ni de position réelle, plan PDF synthétique), chaque étape prend une capture d'écran.
/// Les captures sont jointes au résultat du test (.xcresult) et écrites dans /tmp/lumi_shots/<parcours>/ pour la CI.
class LumiUITestCase: XCTestCase {
    var app: XCUIApplication!
    private var step = 0

    override func setUp() {
        super.setUp()
        continueAfterFailure = true
        app = XCUIApplication()
        app.launchArguments = ["-uitest"]
        app.launch()
    }

    /// Capture d'écran numérotée dans l'ordre du parcours.
    func shot(_ name: String) {
        step += 1
        let label = String(format: "%02d_%@", step, name)
        let s = XCUIScreen.main.screenshot()
        let att = XCTAttachment(screenshot: s)
        att.name = label
        att.lifetime = .keepAlways
        add(att)
        let dir = "/tmp/lumi_shots/\(String(describing: type(of: self)))_\(self.name.split(separator: " ").last.map { String($0.dropLast()) } ?? "test")"
        try? FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
        try? s.pngRepresentation.write(to: URL(fileURLWithPath: "\(dir)/\(label).png"))
    }

    /// Élément cherché par identifiant, puis par libellé (bouton, texte, champ).
    func find(_ id: String, timeout: TimeInterval = 8) -> XCUIElement {
        let candidates: [XCUIElement] = [
            app.buttons[id].firstMatch, app.otherElements[id].firstMatch, app.textFields[id].firstMatch, app.textViews[id].firstMatch,
            app.staticTexts[id].firstMatch, app.switches[id].firstMatch, app.segmentedControls.buttons[id].firstMatch,
            app.tabBars.buttons[id].firstMatch, app.cells.containing(.staticText, identifier: id).firstMatch,
        ]
        let deadline = Date().addingTimeInterval(timeout)
        repeat {
            if let hit = candidates.first(where: { $0.exists }) { return hit }
            Thread.sleep(forTimeInterval: 0.3)
        } while Date() < deadline
        return candidates[0]
    }

    @discardableResult
    func tap(_ id: String, timeout: TimeInterval = 8) -> Bool {
        let e = find(id, timeout: timeout)
        guard e.exists else { XCTFail("Introuvable : \(id)"); return false }
        e.tap()
        return true
    }

    func type(_ id: String, _ text: String) {
        let e = find(id)
        guard e.exists else { XCTFail("Champ introuvable : \(id)"); return }
        e.tap()
        e.typeText(text)
    }

    func exists(_ id: String, timeout: TimeInterval = 3) -> Bool { find(id, timeout: timeout).exists }

    func pause(_ s: TimeInterval = 1) { Thread.sleep(forTimeInterval: s) }
}

final class ParcoursTests: LumiUITestCase {
    /// État de l'appli 0.4.0 telle qu'elle est : onglets, création d'une visite, plan, onglet Capteur.
    func testParcoursActuel() {
        pause(2)
        shot("demarrage")
        tap("Capteur"); pause(1); shot("onglet_capteur")
        tap("Relevé"); pause(1)
        type("Nom du site", "Église de test")
        shot("saisie_site")
        tap("Créer la visite"); pause(2)
        shot("visite_ouverte")
        tap("Importer un plan…"); pause(2)
        shot("plan_importe_echelle_non_reglee")
    }
}
