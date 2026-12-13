import Foundation

/// Outils texte du catalogue (même règles que `LsText` côté Android).
public enum LsText {
    /// Minuscules, sans accents, ponctuation légère → espace, espaces compactés.
    public static func normalize(_ s: String) -> String {
        let lowered = s.lowercased().replacingOccurrences(of: "œ", with: "oe").replacingOccurrences(of: "æ", with: "ae")
        let stripped = lowered.folding(options: .diacriticInsensitive, locale: nil)
        let separators = CharacterSet(charactersIn: " \t\n\r-'’.,/")
        return stripped.components(separatedBy: separators).filter { !$0.isEmpty }.joined(separator: " ")
    }

    public static func isOtherLabel(_ s: String) -> Bool { ["autre", "autres"].contains(normalize(s)) }

    private static let skip: Set<String> = ["au", "aux", "de", "des", "du", "la", "le", "les", "un", "une", "et", "a"]
    private static let abbr: [String: String] = [
        "encastre": "enc.", "encastres": "enc.", "plafond": "plaf.", "plafonds": "plaf.",
        "eclairage": "Écl.", "eclairages": "Écl.", "apparent": "app.", "apparents": "app.",
        "suspendu": "susp.", "suspendus": "susp.", "applique": "appl.", "appliques": "appl.",
        "lineaire": "lin.", "lineaires": "lin.", "projecteur": "proj.", "projecteurs": "proj.",
        "detecteur": "détect.", "detection": "détect.", "interrupteur": "int.", "interrupteurs": "int.",
        "boitier": "boît.", "boitiers": "boît.", "encastrement": "enc.", "mural": "mur", "muraux": "mur",
        "exterieur": "ext.", "interieur": "int.", "etanche": "ét.", "etancheite": "ét.",
        "downlight": "downlight", "spot": "spot", "spots": "spots", "reglette": "régl.", "reglettes": "régl.",
        "plafonnier": "plafonnier", "luminaire": "lum.", "luminaires": "lum.", "light": "Écl.",
    ]

    /// Libellé court des listes de relevé : « Encastré au plafond » → « Écl. enc. plaf. » pour l'éclairage.
    public static func shortLabel(_ label: String, famille: String? = nil) -> String {
        let words = normalize(label).split(separator: " ").map(String.init).filter { !skip.contains($0) }
        let body = words.map { abbr[$0] ?? $0 }.joined(separator: " ")
        let fam = famille.map { normalize($0) } ?? ""
        let prefix = (fam.hasPrefix("eclair") || fam == "eclairage") ? "Écl. " : ""
        let out = (prefix + body).split(separator: " ").joined(separator: " ")
        return out.isEmpty ? label : out
    }
}

/// Récents : opération pure sur une liste de codes (persistance côté application).
public enum LsRecents {
    public static let max = 12
    /// Place `code` en tête, sans doublon, tronque à `limit`.
    public static func push(_ recents: [String], _ code: String, limit: Int = max) -> [String] {
        Array(([code] + recents.filter { $0 != code }).prefix(limit))
    }
}

public extension CatalogReader.Catalog {
    /// Libellés d'affichage des familles (ids ASCII → français), identiques à `LsCatalog.FAMILY_LABELS`.
    static let familyLabels = [
        "ECLAIRAGE": "Éclairage", "ELEC": "Électricité", "SECOURS": "Secours", "SECURITE": "Sécurité",
        "INCENDIE": "Incendie", "CAMERA": "Caméra et sûreté", "SON": "Sonorisation", "AUTRE": "Autre",
    ]
    static func familyLabel(_ famille: String) -> String { familyLabels[famille] ?? famille }

    func byCode(_ code: String) -> CatalogItem? { items.first { $0.code == code } }
    func byLegacyName(_ name: String) -> CatalogItem? { legacy[LsText.normalize(name)] }
    /// Code LS_* direct, sinon ancien nom résolu.
    func byCodeOrLegacy(_ id: String) -> CatalogItem? { byCode(id) ?? byLegacyName(id) }

    /// Familles uniques dans l'ordre du catalogue, « Autre » toujours en dernier.
    func families() -> [String] {
        var seen = Set<String>(); var out: [String] = []
        for i in items where !seen.contains(i.famille) { seen.insert(i.famille); out.append(i.famille) }
        return out.filter { !isOtherFamily($0) } + out.filter { isOtherFamily($0) }
    }

    func isOtherFamily(_ famille: String) -> Bool {
        if LsText.isOtherLabel(famille) { return true }
        let inFamily = items.filter { $0.famille == famille }
        return !inFamily.isEmpty && inFamily.allSatisfy { $0.code.hasPrefix("LS_AUTRE_") }
    }

    func types(_ famille: String) -> [CatalogItem] { items.filter { $0.famille == famille } }

    /// Recherche insensible à la casse et aux accents (code, libellé, famille, type, synonymes, alias) ; plusieurs mots = ET.
    func search(_ query: String) -> [CatalogItem] {
        let tokens = LsText.normalize(query).split(separator: " ").map(String.init)
        if tokens.isEmpty { return items }
        return items.filter { item in
            var hay = [item.code, item.code.replacingOccurrences(of: "_", with: " "), item.label, item.type, item.famille,
                       Self.familyLabel(item.famille)]
            hay += item.synonyms
            hay += item.aliases
            let h = hay.map { LsText.normalize($0) }
            return tokens.allSatisfy { t in h.contains { $0.contains(t) } }
        }
    }

    /// « Éclairage › Downlight encastré au plafond ».
    func breadcrumb(_ item: CatalogItem) -> String { Self.familyLabel(item.famille) + " › " + item.type }
}
