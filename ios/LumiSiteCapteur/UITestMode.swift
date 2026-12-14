import Foundation
import UIKit

/// Mode « parcours de test » (argument de lancement `-uitest`, utilisé seulement par les tests d'interface en CI) :
/// pas de synchro Nearby ni de demande de position réelle (aucune alerte système ne masque l'écran),
/// et un plan PDF synthétique généré ici (le sélecteur de fichiers du système n'est pas pilotable). Aucune donnée de chantier.
enum UITestMode {
    static let on = ProcessInfo.processInfo.arguments.contains("-uitest")
    /// Position fixe utilisée à la place du GNSS (Toulouse, comme les parcours Maestro d'Android).
    static let fixedLat = 43.6045, fixedLon = 1.444

    /// PDF d'un petit plan de salle, généré à la demande dans le dossier temporaire.
    static func samplePlanURL() -> URL {
        let url = FileManager.default.temporaryDirectory.appendingPathComponent("Plan de test.pdf")
        let page = CGRect(x: 0, y: 0, width: 595, height: 842)
        let r = UIGraphicsPDFRenderer(bounds: page)
        try? r.writePDF(to: url) { ctx in
            ctx.beginPage()
            let g = ctx.cgContext
            g.setStrokeColor(UIColor.black.cgColor); g.setLineWidth(4)
            g.stroke(CGRect(x: 60, y: 120, width: 475, height: 600))
            g.setLineWidth(2)
            g.stroke(CGRect(x: 60, y: 120, width: 200, height: 300))
            g.stroke(CGRect(x: 260, y: 120, width: 275, height: 300))
            g.stroke(CGRect(x: 60, y: 420, width: 475, height: 300))
            let a: [NSAttributedString.Key: Any] = [.font: UIFont.boldSystemFont(ofSize: 18)]
            "PLAN DE TEST (généré)".draw(at: CGPoint(x: 60, y: 70), withAttributes: a)
            "Sacristie".draw(at: CGPoint(x: 110, y: 250), withAttributes: a)
            "Chœur".draw(at: CGPoint(x: 360, y: 250), withAttributes: a)
            "Nef".draw(at: CGPoint(x: 270, y: 560), withAttributes: a)
        }
        return url
    }
}
