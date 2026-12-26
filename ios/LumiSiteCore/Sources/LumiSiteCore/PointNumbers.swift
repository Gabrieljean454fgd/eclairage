import Foundation

/// Numéro de point automatique : suite du dernier numéro saisi. Port de `PointNumbers.kt` (docs/SPEC_GAINS_TERRAIN.md § 3),
/// rejoué sur `fixtures/numero_point.json`. La clé `details.numero_point` reste À VALIDER : cette fonction ne dépend que d'une liste de textes.
/// Tolérance des fixtures communes : 1e-6 m.
/// Clé de payload `details.numero_point` : voir `SurveyDetails.numeroPoint`.
/// (Relancé : runners macOS indisponibles aux essais précédents.)
public enum PointNumbers {
    private static let maxDigits = 9

    private struct Parsed { var prefix: String; var digits: String }

    /// Un numéro = un préfixe quelconque (éventuellement vide) + des chiffres ASCII finaux ; plus de 9 chiffres : ignoré.
    private static func parse(_ s: String?) -> Parsed? {
        let t = (s ?? "").trimmingCharacters(in: .whitespacesAndNewlines)
        var chars = Array(t)
        var digits: [Character] = []
        while let c = chars.last, c.isASCII, c.isNumber { digits.insert(c, at: 0); chars.removeLast() }
        guard !digits.isEmpty, digits.count <= maxDigits else { return nil }
        return Parsed(prefix: String(chars), digits: String(digits))
    }

    /// `existing` : les numéros des relevés courants, dans l'ordre de création (nil ou blanc ignorés).
    public static func next(_ existing: [String?], defaultPrefix: String = "") -> String {
        let valid = existing.compactMap(parse)
        guard let last = valid.last else { return defaultPrefix + "1" }
        let biggest = valid.filter { $0.prefix == last.prefix }.compactMap { Int64($0.digits) }.max() ?? 0
        let n = String(biggest + 1)
        return last.prefix + String(repeating: "0", count: max(0, last.digits.count - n.count)) + n
    }
}
