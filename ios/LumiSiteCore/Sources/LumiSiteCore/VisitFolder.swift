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
    public private(set) var events: [SurveyEvent] = []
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
        url = parent.appendingPathComponent(id, isDirectory: true)
        let seg = url.appendingPathComponent("seg", isDirectory: true)
        try FileManager.default.createDirectory(at: seg, withIntermediateDirectories: true)
        journal = seg.appendingPathComponent("events.000001.ndjson")
        try Self.encoder().encode(header).write(to: url.appendingPathComponent("session_header.json"), options: .atomic)
        try Self.encoder().encode(site).write(to: url.appendingPathComponent("site.json"), options: .atomic)
        try Data().write(to: journal)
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
    public var current: [SurveyEvent] {
        let replaced = Set(events.compactMap { $0.supersedes })
        return events.filter { !replaced.contains($0.id) && $0.deleted != true }
    }

    /// `copies.json` : chemin relatif → SHA-256, vérifié par Android à la réimportation.
    public func seal() throws {
        let names = ["session_header.json", "site.json", "seg/events.000001.ndjson"]
        var index: [String: String] = [:]
        for n in names {
            let data = try Data(contentsOf: url.appendingPathComponent(n))
            index[n] = SHA256.hash(data: data).map { String(format: "%02x", $0) }.joined()
        }
        try Self.encoder().encode(index).write(to: url.appendingPathComponent("copies.json"), options: .atomic)
    }
}
