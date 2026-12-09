import Foundation

/// Corps `v` de la trame D9 `image` de l'iPhone. Les quatre derniers champs sont facultatifs (contrat A0) :
/// absents des anciens fichiers, omis à l'écriture quand ils sont inconnus.
public struct ImageFrame: Codable, Equatable {
    public var path: String
    public var width: Int
    public var height: Int
    /// [fx, fy, cx, cy]
    public var intrinsics: [Double]
    public var p: [Double]
    public var q: [Double]
    public var tracking: String
    public var source: String
    /// Degrés depuis le nord, [0, 360[.
    public var capDeg: Double?
    /// Degrés ; négatif = caméra vers le bas.
    public var inclinaisonDeg: Double?
    /// Précision de la boussole en degrés (entier).
    public var precisionBoussole: Int?
    /// Identifiant de l'objet relevé auquel l'image est liée.
    public var objetLie: String?

    enum CodingKeys: String, CodingKey {
        case path, width, height, intrinsics, p, q, tracking, source
        case capDeg = "cap_deg", inclinaisonDeg = "inclinaison_deg"
        case precisionBoussole = "precision_boussole", objetLie = "objet_lie"
    }

    public init(path: String, width: Int, height: Int, intrinsics: [Double], p: [Double], q: [Double],
                tracking: String, source: String = "ARKIT_CAPTURED_IMAGE",
                capDeg: Double? = nil, inclinaisonDeg: Double? = nil, precisionBoussole: Int? = nil, objetLie: String? = nil) {
        self.path = path; self.width = width; self.height = height; self.intrinsics = intrinsics
        self.p = p; self.q = q; self.tracking = tracking; self.source = source
        self.capDeg = capDeg.flatMap { $0.isFinite ? ImageFrame.normalizedCap($0) : nil }
        self.inclinaisonDeg = inclinaisonDeg.flatMap { $0.isFinite ? $0 : nil }
        self.precisionBoussole = precisionBoussole.flatMap { $0 >= 0 ? $0 : nil }
        let o = objetLie?.trimmingCharacters(in: .whitespacesAndNewlines)
        self.objetLie = (o?.isEmpty ?? true) ? nil : o
    }

    /// Dictionnaire JSON prêt pour `D9Writer.write(type:tMonoNs:v:)` ; les champs facultatifs inconnus sont omis.
    public func toV() -> [String: Any] {
        guard let data = try? JSONEncoder().encode(self),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else { return [:] }
        return obj
    }

    /// Relit un `v` (anciens fichiers sans les clés du contrat compris) ; nil si les champs obligatoires manquent.
    public static func from(v: [String: Any]) -> ImageFrame? {
        guard let data = try? JSONSerialization.data(withJSONObject: v) else { return nil }
        return try? JSONDecoder().decode(ImageFrame.self, from: data)
    }

    /// Relit une ligne D9 complète de type `image`.
    public static func from(line: String) -> ImageFrame? {
        guard let obj = try? JSONSerialization.jsonObject(with: Data(line.utf8)) as? [String: Any],
              obj["type"] as? String == "image", let v = obj["v"] as? [String: Any] else { return nil }
        return from(v: v)
    }

    static func normalizedCap(_ deg: Double) -> Double {
        let r = deg.truncatingRemainder(dividingBy: 360)
        return r < 0 ? r + 360 : r
    }

    /// Inclinaison de l'axe optique (−Z caméra) pour une pose `q` = [x, y, z, w] dans un repère Y vers le haut :
    /// négatif = vers le bas. nil si le quaternion est invalide.
    public static func inclinaisonDeg(q: [Double]) -> Double? {
        guard q.count == 4 else { return nil }
        let (x, y, z, w) = (q[0], q[1], q[2], q[3])
        let n = (x * x + y * y + z * z + w * w).squareRoot()
        guard n > 1e-9, n.isFinite else { return nil }
        // Composante Y de R(q)·(0, 0, −1) = −(2(yz − wx)) après normalisation.
        let fy = -2 * (y * z - w * x) / (n * n)
        return asin(max(-1, min(1, fy))) * 180 / .pi
    }
}
