import Foundation

/// Pose en série A → B : positions plan régulièrement réparties. Port de `SerialPlacement.kt` (Android, docs/SPEC_GAINS_TERRAIN.md § 1),
/// rejoué sur `fixtures/serie_ab.json`. Pur : aucune dépendance à l'interface.
public enum SerialPlacement {
    public static let minCount = 2
    public static let maxCount = 200
    public static let minDistanceM = 0.3
    public static let minSpacingM = 0.3
    public static let maxCoordM = 100_000.0

    public enum Reason: String, Equatable { case coord = "COORD", count = "COUNT", distance = "DISTANCE", spacing = "SPACING" }

    public struct Point: Equatable {
        public var e: Double, n: Double
        public init(_ e: Double, _ n: Double) { self.e = e; self.n = n }
    }

    public enum Result: Equatable {
        case ok([Point])
        case refused(Reason)
    }

    /// Détails communs d'une série : sans `quantite` (sinon `Counting` compterait n × q) ni `numero_point` (jamais le même numéro pour tous). nil si rien d'autre n'est renseigné.
    public static func detailsForSeries(_ d: SurveyDetails?) -> SurveyDetails? {
        guard let d, let out = try? SurveyDetails(niveau: d.niveau, piece: d.piece, quantite: nil, etat: d.etat, status: d.status, sousType: d.sousType,
                                                  technologie: d.technologie, culot: d.culot, puissanceW: d.puissanceW, tempCouleurK: d.tempCouleurK,
                                                  refEtiquette: d.refEtiquette, numeroPoint: nil), !out.isEmpty else { return nil }
        return out
    }

    private static func badCoord(_ p: Point) -> Bool {
        !p.e.isFinite || !p.n.isFinite || abs(p.e) > maxCoordM || abs(p.n) > maxCoordM
    }

    private static func lerp(_ a: Point, _ b: Point, _ t: Double) -> Point { Point(a.e + (b.e - a.e) * t, a.n + (b.n - a.n) * t) }

    public static func byCount(_ a: Point, _ b: Point, _ n: Int) -> Result {
        if badCoord(a) || badCoord(b) { return .refused(.coord) }
        if n < minCount || n > maxCount { return .refused(.count) }
        let d = hypot(b.e - a.e, b.n - a.n)
        if d < minDistanceM { return .refused(.distance) }
        if d / Double(n - 1) < minSpacingM { return .refused(.spacing) }
        // Extrémités exactes : pas d'erreur d'arrondi sur A et B.
        var pts: [Point] = []
        for i in 0..<n {
            if i == 0 { pts.append(a) } else if i == n - 1 { pts.append(b) } else { pts.append(lerp(a, b, Double(i) / Double(n - 1))) }
        }
        return .ok(pts)
    }

    /// Nombre d'objets pour un pas donné (B inclus seulement si d est un multiple du pas) ; nil si le pas est invalide.
    public static func countForSpacing(distanceM: Double, spacingM: Double) -> Int? {
        guard distanceM.isFinite, spacingM.isFinite, spacingM > 0 else { return nil }
        return Int((distanceM / spacingM + 1e-9).rounded(.down)) + 1
    }

    public static func bySpacing(_ a: Point, _ b: Point, _ spacingM: Double) -> Result {
        if badCoord(a) || badCoord(b) { return .refused(.coord) }
        let d = hypot(b.e - a.e, b.n - a.n)
        if d < minDistanceM { return .refused(.distance) }
        if !spacingM.isFinite || spacingM < minSpacingM { return .refused(.spacing) }
        guard let n = countForSpacing(distanceM: d, spacingM: spacingM) else { return .refused(.spacing) }
        if n > maxCount { return .refused(.count) }
        var pts: [Point] = []
        for i in 0..<n { let t: Double = Double(i) * spacingM / d; pts.append(lerp(a, b, t)) }
        return .ok(pts)
    }

    /// Un relevé à créer : position plan et détails (sans `quantite`, avec `numero_point` si la numérotation automatique est demandée).
    public struct Draft: Equatable {
        public var e: Double, n: Double
        public var details: SurveyDetails?
    }

    /// Les n relevés d'une série, créés un par un par le chemin « point carte ». `existingNumbers` non nul : chaque relevé reçoit
    /// `numero_point` = suite des numéros existants (les n numéros se suivent). Port de `SerialPlacement.drafts` d'Android (commit 50056d5).
    public static func drafts(_ points: [Point], details: SurveyDetails?, existingNumbers: [String?]? = nil) -> [Draft] {
        let base = detailsForSeries(details)
        var numbers: [String?] = existingNumbers ?? []
        var out: [Draft] = []
        for p in points {
            var d: SurveyDetails? = base
            if existingNumbers != nil {
                let num = PointNumbers.next(numbers)
                numbers.append(num)
                d = try? SurveyDetails(niveau: base?.niveau, piece: base?.piece, quantite: nil, etat: base?.etat, status: base?.status,
                                       sousType: base?.sousType, technologie: base?.technologie, culot: base?.culot,
                                       puissanceW: base?.puissanceW, tempCouleurK: base?.tempCouleurK, refEtiquette: base?.refEtiquette,
                                       numeroPoint: num)
            }
            out.append(Draft(e: p.e, n: p.n, details: d))
        }
        return out
    }
}
