import Foundation

/// Textes de l'écran « Pose en série » : copie exacte de `SerialTexts.kt` (Android, commit 11e0316, maquette validée le 31/12). Pur, testé.
public enum SerialTexts {
    private static func fr(_ v: Double, _ decimals: Int) -> String {
        String(format: "%.\(decimals)f", v).replacingOccurrences(of: ".", with: ",")
    }

    public static func refusal(_ r: SerialPlacement.Reason) -> String {
        switch r {
        case .distance: return "A et B sont trop proches (0,3 m minimum). Choisissez deux points plus éloignés."
        case .count: return "Nombre d'objets : de 2 à 200."
        case .spacing: return "Écart trop petit : 0,3 m minimum entre deux objets."
        case .coord: return "Point hors du plan : touchez de nouveau la carte."
        }
    }

    public static func summaryByCount(_ n: Int, distM: Double) -> (title: String, detail: String) {
        ("\(n) objets, de A à B : \(fr(distM, 1)) m", "A et B comptent parmi les \(n). Écart régulier de \(fr(distM / Double(n - 1), 2)) m.")
    }

    public static func summaryBySpacing(_ n: Int, distM: Double, spacingM: Double) -> (title: String, detail: String) {
        let title = "\(n) objets, de A à B : \(fr(distM, 1)) m"
        let last = Double(n - 1) * spacingM
        let rest = distM - last
        let detail = rest < 1e-6 * max(1.0, distM) ? "B est atteint. Écart de \(fr(spacingM, 2)) m." : "Dernier objet à \(fr(last, 1)) m, à \(fr(rest, 1)) m de B."
        return (title, detail)
    }

    public static func postButton(_ n: Int) -> String { "Poser les \(n) objets" }
    public static func undoTitle(_ n: Int) -> String { "Retirer les \(n) objets de la série ?" }
    public static func doneMessage(done: Int, total: Int) -> String {
        done == total ? "\(done) objets posés. Annuler les retire tous." : "Série interrompue : \(done) objets posés sur \(total). Annuler les retire tous."
    }
}
