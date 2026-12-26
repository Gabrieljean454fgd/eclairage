import Foundation

/// Saisie texte de la fiche objet → `SurveyDetails`, avec les mêmes contrôles et messages que `Details.validate` / `Details.build` d'Android.
public enum DetailsForm {
    /// Clés de la fiche (mêmes noms que `Details.FIELDS`).
    public static let fields = ["niveau", "piece", "quantite", "etat", "status", "sous_type", "technologie", "culot",
                                "puissance_W", "temp_couleur_K", "ref_etiquette", "numero_point"]

    private static func number(_ raw: String) -> Double? { Double(raw.trimmingCharacters(in: .whitespaces).replacingOccurrences(of: ",", with: ".")) }

    /// Message d'erreur en français, ou nil si la valeur est valide (vide = valide).
    public static func validate(_ field: String, _ raw: String) -> String? {
        let v = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if v.isEmpty { return nil }
        switch field {
        case "puissance_W":
            if let n = number(v), n > 0, n <= 5000 { return nil }
            return "Puissance invalide (1 à 5000 W)"
        case "temp_couleur_K":
            if let n = number(v), n >= 1000, n <= 10000 { return nil }
            return "Température de couleur invalide (1000 à 10000 K)"
        case "status":
            return StatutProposes.all.contains(v) ? nil : "Statut inconnu"
        case "quantite":
            if let n = Int(v), n >= 1 { return nil }
            return "Quantité invalide (entier, 1 ou plus)"
        default:
            return nil
        }
    }

    /// Construit les détails depuis le formulaire (valeurs vides ignorées) ; lève un message en français si une valeur est invalide.
    public static func build(_ values: [String: String]) throws -> SurveyDetails? {
        for (k, v) in values { if let m = validate(k, v) { throw FormError(message: m) } }
        func t(_ k: String) -> String? { values[k] }
        func whole(_ k: String) -> Int? {
            let v = (values[k] ?? "").trimmingCharacters(in: .whitespaces)
            return v.isEmpty ? nil : Int(v)
        }
        func real(_ k: String) -> Double? {
            let v = (values[k] ?? "").trimmingCharacters(in: .whitespaces)
            return v.isEmpty ? nil : number(v)
        }
        let d = try SurveyDetails(
            niveau: t("niveau"), piece: t("piece"), quantite: whole("quantite"), etat: t("etat"),
            status: t("status"), sousType: t("sous_type"), technologie: t("technologie"), culot: t("culot"),
            puissanceW: real("puissance_W"), tempCouleurK: real("temp_couleur_K"), refEtiquette: t("ref_etiquette"), numeroPoint: t("numero_point"))
        return d.isEmpty ? nil : d
    }

    /// Valeurs du formulaire d'après des détails existants (modification d'un objet).
    public static func values(_ d: SurveyDetails?) -> [String: String] {
        guard let d else { return [:] }
        func num(_ x: Double?) -> String? { x.map { $0 == $0.rounded() ? String(Int($0)) : String($0) } }
        var m: [String: String] = [:]
        if let v = d.niveau { m["niveau"] = v }
        if let v = d.piece { m["piece"] = v }
        if let v = d.quantite { m["quantite"] = String(v) }
        if let v = d.etat { m["etat"] = v }
        if let v = d.status { m["status"] = v }
        if let v = d.sousType { m["sous_type"] = v }
        if let v = d.technologie { m["technologie"] = v }
        if let v = d.culot { m["culot"] = v }
        if let v = num(d.puissanceW) { m["puissance_W"] = v }
        if let v = num(d.tempCouleurK) { m["temp_couleur_K"] = v }
        if let v = d.refEtiquette { m["ref_etiquette"] = v }
        if let v = d.numeroPoint { m["numero_point"] = v }
        return m
    }

    public struct FormError: Error, Equatable, LocalizedError {
        public let message: String
        public var errorDescription: String? { message }
    }
}
