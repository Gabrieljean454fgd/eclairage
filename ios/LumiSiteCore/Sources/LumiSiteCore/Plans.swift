import Foundation

/// Plan de fond d'un niveau (image importée), avec son échelle. Écrit dans `plans/plans.json` du dossier de visite :
/// information propre au carnet Apple (le cœur Android ignore ce dossier). Les positions des objets restent en mètres
/// dans le repère du plan : est = x · m/px, nord = (hauteur − y) · m/px.
public struct PlanRef: Codable, Equatable, Identifiable {
    public var id: String
    /// Nom affiché ; sert aussi de niveau proposé.
    public var name: String
    /// Fichier image, relatif au dossier de visite (`plans/…`).
    public var file: String
    public var widthPx: Int
    public var heightPx: Int
    /// Mètres par pixel ; nil tant que l'échelle n'est pas réglée (aucune pose possible).
    public var metresPerPixel: Double?

    public init(id: String, name: String, file: String, widthPx: Int, heightPx: Int, metresPerPixel: Double? = nil) {
        self.id = id; self.name = name; self.file = file; self.widthPx = widthPx; self.heightPx = heightPx
        self.metresPerPixel = metresPerPixel
    }

    /// Pixel de l'image → mètres du repère du plan ; nil si l'échelle n'est pas réglée.
    public func enu(px x: Double, py y: Double) -> Enu? {
        guard let s = metresPerPixel else { return nil }
        return Enu(e: x * s, n: (Double(heightPx) - y) * s)
    }

    /// Mètres → pixel de l'image ; nil si l'échelle n'est pas réglée.
    public func pixel(_ p: Enu) -> (x: Double, y: Double)? {
        guard let s = metresPerPixel, s > 0 else { return nil }
        return (p.e / s, Double(heightPx) - p.n / s)
    }

    /// Échelle d'après deux points touchés (pixels de l'image) et leur distance réelle en mètres ; nil si invalide.
    public static func scale(from a: (x: Double, y: Double), to b: (x: Double, y: Double), metres: Double) -> Double? {
        let d = ((a.x - b.x) * (a.x - b.x) + (a.y - b.y) * (a.y - b.y)).squareRoot()
        guard d > 1, metres > 0, metres.isFinite else { return nil }
        return metres / d
    }
}

public extension VisitFolder {
    private var plansDir: URL { url.appendingPathComponent("plans", isDirectory: true) }
    private var plansIndex: URL { plansDir.appendingPathComponent("plans.json") }

    /// Plans de la visite (vide si aucun).
    func plans() -> [PlanRef] {
        guard let data = try? Data(contentsOf: plansIndex) else { return [] }
        return (try? JSONDecoder().decode([PlanRef].self, from: data)) ?? []
    }

    private func savePlans(_ list: [PlanRef]) throws {
        try FileManager.default.createDirectory(at: plansDir, withIntermediateDirectories: true)
        let e = JSONEncoder(); e.outputFormatting = [.sortedKeys]
        try e.encode(list).write(to: plansIndex, options: .atomic)
    }

    /// Ajoute un plan (image PNG ou JPEG déjà préparée) ; l'échelle est réglée ensuite.
    @discardableResult
    func addPlan(name: String, imageData: Data, ext: String = "png", widthPx: Int, heightPx: Int) throws -> PlanRef {
        let id = Ids.new("plan")
        try FileManager.default.createDirectory(at: plansDir, withIntermediateDirectories: true)
        let file = "plans/\(id).\(ext)"
        try imageData.write(to: url.appendingPathComponent(file), options: .atomic)
        let n = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let ref = PlanRef(id: id, name: n.isEmpty ? "Plan" : n, file: file, widthPx: widthPx, heightPx: heightPx)
        try savePlans(plans() + [ref])
        return ref
    }

    /// Règle l'échelle d'un plan (mètres par pixel).
    @discardableResult
    func setPlanScale(_ id: String, metresPerPixel: Double) throws -> PlanRef? {
        var list = plans()
        guard let i = list.firstIndex(where: { $0.id == id }), metresPerPixel > 0, metresPerPixel.isFinite else { return nil }
        list[i].metresPerPixel = metresPerPixel
        try savePlans(list)
        return list[i]
    }

    func renamePlan(_ id: String, to name: String) throws {
        var list = plans()
        let n = name.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let i = list.firstIndex(where: { $0.id == id }), !n.isEmpty else { return }
        list[i].name = n
        try savePlans(list)
    }
}
