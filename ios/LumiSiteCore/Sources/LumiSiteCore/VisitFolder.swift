import Foundation
import CryptoKit

/// Identifiants « préfixe-uuidv7 » en minuscules, comme Android.
public enum Ids {
    public static func new(_ prefix: String, epochMs: Int64 = Clock.utcMs()) -> String {
        var b = (0..<16).map { _ in UInt8.random(in: 0...255) }
        for i in 0..<6 { b[i] = UInt8(truncatingIfNeeded: epochMs >> (8 * (5 - i))) }
        b[6] = (b[6] & 0x0F) | 0x70
        b[8] = (b[8] & 0x3F) | 0x80
        let h = b.map { String(format: "%02x", $0) }.joined()
        let c = Array(h)
        let uuid = [c[0..<8], c[8..<12], c[12..<16], c[16..<20], c[20..<32]].map { String($0) }.joined(separator: "-")
        return "\(prefix)-\(uuid)"
    }
}

public enum Clock {
    public static func utcMs() -> Int64 { Int64(Date().timeIntervalSince1970 * 1000) }
    /// Horloge monotone qui continue pendant la veille.
    public static func monotonicNs() -> Int64 { Int64(clock_gettime_nsec_np(CLOCK_MONOTONIC_RAW)) }
}

/// Dossier de visite relu tel quel par Android (« Réglages > Stockage > Réimporter »).
/// Journal en ajout seul : déplacer ou supprimer écrit un nouvel événement qui remplace l'ancien.
public final class VisitFolder {
    public let url: URL
    public let header: SessionHeader
    public let site: Site
    public private(set) var events: [SurveyEvent] = []
    /// Formes et annotations du journal (toutes les versions ; `shapes` donne les visibles).
    public private(set) var shapeEvents: [ShapeEvent] = []
    private let journal: URL

    private static func encoder() -> JSONEncoder {
        let e = JSONEncoder()
        e.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        return e
    }

    /// Crée le dossier `<id de visite>` dans `parent`.
    public init(parent: URL, site: Site, name: String, device: Device) throws {
        let now = Clock.utcMs()
        let id = Ids.new("ses", epochMs: now)
        let base = TimeBase(id: Ids.new("tb", epochMs: now), deviceId: device.id, clock: "IOS_MONOTONIC_RAW_NANOS",
                            referenceUtcEpochMs: now, referenceMonotonicNs: Clock.monotonicNs())
        header = SessionHeader(
            id: id, siteId: site.id, name: name, createdUtcMs: now, device: device, timeBases: [base],
            localFrame: CrsInfo(id: "session-local", kind: "LOCAL", definition: "Visite sans AR : positions saisies sur le plan"))
        self.site = site
        url = parent.appendingPathComponent(id, isDirectory: true)
        let seg = url.appendingPathComponent("seg", isDirectory: true)
        try FileManager.default.createDirectory(at: seg, withIntermediateDirectories: true)
        journal = seg.appendingPathComponent("events.000001.ndjson")
        try Self.encoder().encode(header).write(to: url.appendingPathComponent("session_header.json"), options: .atomic)
        try Self.encoder().encode(site).write(to: url.appendingPathComponent("site.json"), options: .atomic)
        try Data().write(to: journal)
    }

    /// Rouvre une visite déjà écrite (l'application a pu être fermée en cours de visite) : relit l'en-tête, le site et le journal.
    /// Les lignes illisibles sont ignorées ; le journal reste en ajout seul.
    public init(reopening url: URL) throws {
        let dec = JSONDecoder()
        header = try dec.decode(SessionHeader.self, from: Data(contentsOf: url.appendingPathComponent("session_header.json")))
        site = try dec.decode(Site.self, from: Data(contentsOf: url.appendingPathComponent("site.json")))
        self.url = url
        let seg = url.appendingPathComponent("seg", isDirectory: true)
        journal = seg.appendingPathComponent("events.000001.ndjson")
        let text = (try? String(contentsOf: journal, encoding: .utf8)) ?? ""
        var read: [SurveyEvent] = []
        var readShapes: [ShapeEvent] = []
        for line in text.split(separator: "\n") {
            if let e = try? dec.decode(SurveyEvent.self, from: Data(line.utf8)), e.type == "survey" { read.append(e) }
            else if let sh = try? dec.decode(ShapeEvent.self, from: Data(line.utf8)), sh.type == "shape" { readShapes.append(sh) }
        }
        events = read
        shapeEvents = readShapes
    }

    private func stamp() -> Stamp {
        Stamp(utcEpochMs: Clock.utcMs(), monotonicNs: Clock.monotonicNs(), timeBaseId: header.timeBases[0].id)
    }

    private func append(_ event: SurveyEvent) throws {
        var line = try Self.encoder().encode(event)
        line.append(0x0A)
        let h = try FileHandle(forWritingTo: journal)
        defer { try? h.close() }
        try h.seekToEnd()
        try h.write(contentsOf: line)
        try h.synchronize()
        events.append(event)
    }

    private func appendShape(_ shape: ShapeEvent) throws {
        var line = try Self.encoder().encode(shape)
        line.append(0x0A)
        let h = try FileHandle(forWritingTo: journal)
        defer { try? h.close() }
        try h.seekToEnd()
        try h.write(contentsOf: line)
        try h.synchronize()
        shapeEvents.append(shape)
    }

    /// Ajoute une forme ou une annotation (onglet Annoter).
    @discardableResult
    public func addShape(kind: String, geometryType: String, points: [Enu], radiusM: Double? = nil, label: String? = nil, comment: String? = nil,
                         annotationType: String? = nil, style: ShapeStyle = ShapeStyle()) throws -> ShapeEvent {
        let blank: (String?) -> String? = { $0.flatMap { $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : $0 } }
        let e = ShapeEvent(id: Ids.new("shp"), t: stamp(), kind: kind, geometryType: geometryType, points: points, radiusM: radiusM,
                           label: blank(label), comment: blank(comment), annotationType: annotationType, style: style)
        try appendShape(e)
        return e
    }

    /// Supprime (nouvel événement `deleted`) ou rétablit une forme ; le journal reste en ajout seul.
    @discardableResult
    public func setShapeDeleted(_ id: String, _ deleted: Bool) throws -> ShapeEvent? {
        guard var e = shapeEvents.first(where: { $0.id == id }) else { return nil }
        e.id = Ids.new("shp"); e.t = stamp(); e.supersedes = id; e.deleted = deleted ? true : nil
        try appendShape(e)
        return e
    }

    /// Modifie une forme (déplacement de ses points, texte) : nouvel événement qui remplace l'ancien (`supersedes`), comme Android.
    @discardableResult
    public func updateShape(_ id: String, points: [Enu]? = nil, text: (label: String?, comment: String?)? = nil) throws -> ShapeEvent? {
        guard var e = shapes.first(where: { $0.id == id }) else { return nil }
        let blank: (String?) -> String? = { $0.flatMap { $0.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty ? nil : $0 } }
        e.id = Ids.new("shp"); e.t = stamp(); e.supersedes = id; e.deleted = nil
        if let points { e.points = points }
        if let text { e.label = blank(text.label); e.comment = blank(text.comment) }
        try appendShape(e)
        return e
    }

    /// Copie d'une forme, décalée de (dE, dN) mètres.
    @discardableResult
    public func duplicateShape(_ id: String, dE: Double, dN: Double) throws -> ShapeEvent? {
        guard var e = shapes.first(where: { $0.id == id }) else { return nil }
        e.id = Ids.new("shp"); e.t = stamp(); e.supersedes = nil; e.deleted = nil
        e.points = e.points.map { Enu(e: $0.e + dE, n: $0.n + dN, u: $0.u) }
        try appendShape(e)
        return e
    }

    /// Formes visibles : ni remplacées ni supprimées.
    public var shapes: [ShapeEvent] {
        let replaced = Set(shapeEvents.compactMap { $0.supersedes })
        return shapeEvents.filter { !replaced.contains($0.id) && $0.deleted != true }
    }

    /// Pose un équipement à l'endroit touché sur le plan.
    @discardableResult
    public func place(_ item: CatalogItem, at position: Enu, note: String? = nil, details: SurveyDetails? = nil) throws -> SurveyEvent {
        let block = item.blocDwg ?? item.code
        let e = SurveyEvent(
            id: Ids.new("srv"), t: stamp(), kind: item.code, note: note, positionSource: "MANUAL_MAP", manualSite: position,
            payloadSchema: "lumisite-equipment/2",
            payload: SurveyPayload(catalog_version: item.version, ls_code: item.code, ls_label: item.label,
                                   ls_famille: item.famille, calque: item.calque, bloc_dwg: item.blocDwg, block_name: block,
                                   details: details.flatMap { $0.isEmpty ? nil : $0 }),
            dxf: item.isBlock ? DxfHint(layer: item.calque ?? "RES - Elec", blockName: block) : nil)
        try append(e)
        return e
    }

    private func replacement(of id: String) -> SurveyEvent? {
        guard var e = events.first(where: { $0.id == id }) else { return nil }
        e.poseT = e.poseT ?? e.t
        e.id = Ids.new("srv")
        e.t = stamp()
        e.supersedes = id
        return e
    }

    @discardableResult
    public func move(_ id: String, to position: Enu) throws -> SurveyEvent? {
        guard var e = replacement(of: id) else { return nil }
        e.positionSource = "MANUAL_EDIT"
        e.manualSite = position
        try append(e)
        return e
    }

    @discardableResult
    public func delete(_ id: String) throws -> SurveyEvent? {
        guard var e = replacement(of: id) else { return nil }
        e.deleted = true
        try append(e)
        return e
    }

    /// Remplace les champs communs d'un objet (nouvel événement ; `nil` ou vide efface les détails).
    @discardableResult
    public func setDetails(_ id: String, _ details: SurveyDetails?) throws -> SurveyEvent? {
        guard var e = replacement(of: id) else { return nil }
        e.payload?.details = details.flatMap { $0.isEmpty ? nil : $0 }
        try append(e)
        return e
    }

    /// Remplace le commentaire d'un objet (vide = effacé).
    @discardableResult
    public func setNote(_ id: String, _ note: String?) throws -> SurveyEvent? {
        guard var e = replacement(of: id) else { return nil }
        let n = note?.trimmingCharacters(in: .whitespacesAndNewlines)
        e.note = (n?.isEmpty ?? true) ? nil : n
        try append(e)
        return e
    }

    /// « Changer de famille » : un autre type du catalogue pour le même objet (position et champs communs conservés).
    @discardableResult
    public func changeKind(_ id: String, to item: CatalogItem) throws -> SurveyEvent? {
        guard var e = replacement(of: id), var p = e.payload else { return nil }
        let block = item.blocDwg ?? item.code
        p.catalog_version = item.version; p.ls_code = item.code; p.ls_label = item.label; p.ls_famille = item.famille
        p.calque = item.calque; p.bloc_dwg = item.blocDwg; p.block_name = block
        e.kind = item.code
        e.payload = p
        e.dxf = item.isBlock ? DxfHint(layer: item.calque ?? "RES - Elec", blockName: block) : nil
        try append(e)
        return e
    }

    /// Rattache un fichier (photo JPEG) à l'objet : copié dans `attachments/`, nouvel événement qui remplace l'ancien.
    @discardableResult
    public func attach(_ id: String, data: Data, mediaType: String = "image/jpeg", role: String, ext: String = "jpg",
                       capDeg: Double? = nil, inclinaisonDeg: Double? = nil, precisionBoussole: Int? = nil) throws -> SurveyEvent? {
        guard var e = replacement(of: id) else { return nil }
        let dir = url.appendingPathComponent("attachments", isDirectory: true)
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let now = stamp()
        let name = "ph_\(now.utcEpochMs)_\(Int.random(in: 1000...9999)).\(ext)"
        try data.write(to: dir.appendingPathComponent(name), options: .atomic)
        let sha = SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
        let a = Attachment(file: "attachments/" + name, mediaType: mediaType, sha256: sha, role: role,
                           startUtcMs: now.utcEpochMs, monotonicNs: now.monotonicNs,
                           capDeg: capDeg.flatMap { $0.isFinite ? ImageFrame.normalizedCap($0) : nil },
                           inclinaisonDeg: inclinaisonDeg.flatMap { $0.isFinite ? $0 : nil },
                           precisionBoussole: precisionBoussole.flatMap { $0 >= 0 ? $0 : nil })
        e.attachments = (e.attachments ?? []) + [a]
        try append(e)
        return e
    }

    /// Dernière version de l'objet dont `id` est une version quelconque (suit `supersedes` vers l'avant), supprimée comprise.
    /// Sert à résoudre `objet_lie` d'une image prise avant une modification de l'objet.
    public func head(of id: String) -> SurveyEvent? { Counting.head(of: id, in: events) }

    /// Copie un objet (même type, mêmes champs communs) à une autre position, sous un nouvel identifiant.
    @discardableResult
    public func duplicate(_ id: String, at position: Enu) throws -> SurveyEvent? {
        guard var e = events.first(where: { $0.id == id }) else { return nil }
        e.id = Ids.new("srv")
        e.t = stamp()
        e.poseT = nil
        e.supersedes = nil
        e.deleted = nil
        e.positionSource = "MANUAL_MAP"
        e.manualSite = position
        try append(e)
        return e
    }

    /// Annule une suppression : l'objet réapparaît tel qu'il était (détails compris).
    @discardableResult
    public func undelete(_ id: String) throws -> SurveyEvent? {
        guard let target = events.first(where: { $0.id == id }), target.deleted == true,
              var e = replacement(of: id) else { return nil }
        e.deleted = nil
        try append(e)
        return e
    }

    /// Comptage par niveau puis par pièce (quantités comprises, objets supprimés exclus).
    public func counts() -> [LevelCount] { Counting.count(current) }

    /// Objets visibles : ni remplacés ni supprimés.
    public var current: [SurveyEvent] { Counting.latest(events) }

    /// `copies.json` : chemin relatif → SHA-256, vérifié par Android à la réimportation.
    public func seal() throws {
        var names = ["session_header.json", "site.json", "seg/events.000001.ndjson"]
        // Les photos rattachées sont scellées aussi (sinon la réimportation ne pourrait pas les vérifier).
        let files = Set(events.flatMap { $0.attachments ?? [] }.map { $0.file })
        names += files.sorted().filter { FileManager.default.fileExists(atPath: url.appendingPathComponent($0).path) }
        var index: [String: String] = [:]
        for n in names {
            let data = try Data(contentsOf: url.appendingPathComponent(n))
            index[n] = SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
        }
        try Self.encoder().encode(index).write(to: url.appendingPathComponent("copies.json"), options: .atomic)
    }
}
