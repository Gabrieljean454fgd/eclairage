import Foundation

/// Archive durable d'une captation de synchro (esclave ou maître), même disposition que `core/.../sync/SynchroArchive.kt` :
///   synchro_header.json (site, visite, nom du maître, décalage d'horloge), synchro.ndjson (journal), capteurs.csv.
/// Les noms de clés du en-tête sont ceux de Kotlin (camelCase) : Android relit tel quel une archive écrite par l'iPhone.
public struct SynchroHeader: Codable, Equatable {
    public static let formatName = "lumisite.synchro/1"
    public static let roleEsclave = "esclave"
    public static let roleMaitre = "maitre"
    public static let roleMaitre = "maitre"

    public var format: String = SynchroHeader.formatName
    public var role: String
    public var startedUtcMs: Int64
    public var deviceName: String
    public var deviceId: String
    public var masterName: String?
    public var siteId: String?
    public var visitId: String?
    public var clockOffsetNs: Int64?
    public var clockUncertaintyNs: Int64?
    public var timeBaseId: String?

    public init(role: String, startedUtcMs: Int64, deviceName: String, deviceId: String, masterName: String? = nil, siteId: String? = nil,
                visitId: String? = nil, clockOffsetNs: Int64? = nil, clockUncertaintyNs: Int64? = nil, timeBaseId: String? = nil) {
        self.role = role; self.startedUtcMs = startedUtcMs; self.deviceName = deviceName; self.deviceId = deviceId
        self.masterName = masterName; self.siteId = siteId; self.visitId = visitId
        self.clockOffsetNs = clockOffsetNs; self.clockUncertaintyNs = clockUncertaintyNs; self.timeBaseId = timeBaseId
    }
}

public final class SynchroArchive {
    public static let headerName = "synchro_header.json"
    public static let journalName = "synchro.ndjson"
    public static let sensorsName = "capteurs.csv"
    public static let sensorsColumns = "t_mono_ns,capteur,x,y,z"
    public static let stopped = "synchro arrêtée"

    public let dir: URL
    public private(set) var header: SynchroHeader
    private let lock = NSLock()
    private var journalOut: FileHandle?
    private var sensorsOut: FileHandle?
    private var sensorWrites = 0

    private init(dir: URL, header: SynchroHeader) throws {
        self.dir = dir; self.header = header
        try SynchroArchive.ensureFiles(dir)
        journalOut = try FileHandle(forWritingTo: dir.appendingPathComponent(Self.journalName))
        sensorsOut = try FileHandle(forWritingTo: dir.appendingPathComponent(Self.sensorsName))
        _ = try? journalOut?.seekToEnd()
        _ = try? sensorsOut?.seekToEnd()
    }

    private static func ensureFiles(_ dir: URL) throws {
        let fm = FileManager.default
        try fm.createDirectory(at: dir, withIntermediateDirectories: true)
        let sensors = dir.appendingPathComponent(sensorsName)
        if ((try? fm.attributesOfItem(atPath: sensors.path)[.size] as? NSNumber)?.intValue ?? 0) == 0 {
            try Data((sensorsColumns + "\n").utf8).write(to: sensors)
        }
        let journal = dir.appendingPathComponent(journalName)
        if !fm.fileExists(atPath: journal.path) { fm.createFile(atPath: journal.path, contents: nil) }
    }

    /// Crée le dossier et écrit l'en-tête, un journal vide et capteurs.csv avec sa ligne de colonnes.
    public static func create(dir: URL, header: SynchroHeader) throws -> SynchroArchive {
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        try writeHeader(dir, header)
        return try SynchroArchive(dir: dir, header: header)
    }

    /// Rouvre une archive existante (après veille ou redémarrage) ; nil sans en-tête lisible.
    public static func open(dir: URL) -> SynchroArchive? {
        guard let h = readHeader(dir) else { return nil }
        return try? SynchroArchive(dir: dir, header: h)
    }

    public static func readHeader(_ dir: URL) -> SynchroHeader? {
        guard let d = try? Data(contentsOf: dir.appendingPathComponent(headerName)) else { return nil }
        return try? JSONDecoder().decode(SynchroHeader.self, from: d)
    }

    static func writeHeader(_ dir: URL, _ header: SynchroHeader) throws {
        let enc = JSONEncoder()
        enc.outputFormatting = [.sortedKeys, .withoutEscapingSlashes]
        let data = try enc.encode(header)
        let target = dir.appendingPathComponent(headerName), tmp = dir.appendingPathComponent(headerName + ".tmp")
        try data.write(to: tmp)
        if FileManager.default.fileExists(atPath: target.path) { try FileManager.default.removeItem(at: target) }
        try FileManager.default.moveItem(at: tmp, to: target)
    }

    /// Dossiers de `root` qui ont un en-tête, ne sont pas marqués arrêtés et ont moins de `maxAgeMs` : reprise après plantage.
    public static func resumableDirs(root: URL, nowUtcMs: Int64, maxAgeMs: Int64 = 12 * 60 * 60 * 1000) -> [URL] {
        let items = (try? FileManager.default.contentsOfDirectory(at: root, includingPropertiesForKeys: [.isDirectoryKey])) ?? []
        return items.filter { (try? $0.resourceValues(forKeys: [.isDirectoryKey]).isDirectory) == true }
            .compactMap { d -> (URL, Int64)? in
                guard let h = readHeader(d), nowUtcMs - h.startedUtcMs <= maxAgeMs, !isStopped(d) else { return nil }
                return (d, h.startedUtcMs)
            }
            .sorted { $0.1 > $1.1 }.map { $0.0 }
    }

    public static func isStopped(_ dir: URL) -> Bool {
        guard let s = try? String(contentsOf: dir.appendingPathComponent(journalName), encoding: .utf8) else { return false }
        return s.split(separator: "\n").contains { $0.contains("\"quoi\":\"\(stopped)\"") || $0.contains("\"quoi\": \"\(stopped)\"") }
    }

    private static func q(_ s: String) -> String {
        "\"" + s.replacingOccurrences(of: "\\", with: "\\\\").replacingOccurrences(of: "\"", with: "\\\"")
            .replacingOccurrences(of: "\n", with: " ").replacingOccurrences(of: "\r", with: " ") + "\""
    }

    /// Ligne de journal au format Android : `{"t_mono_ns":…,"utc_ms":…,"appareil":"…","quoi":"…"}`.
    public static func journalLine(appareil: String, quoi: String, tMonoNs: Int64, utcMs: Int64) -> String {
        "{\"t_mono_ns\":\(tMonoNs),\"utc_ms\":\(utcMs),\"appareil\":\(q(appareil)),\"quoi\":\(q(quoi))}\n"
    }

    public func bind(siteId: String, visitId: String) { update { $0.siteId = siteId; $0.visitId = visitId } }
    public func setMasterName(_ name: String) { update { $0.masterName = name } }
    public func setClockOffset(offsetNs: Int64, uncertaintyNs: Int64, timeBaseId: String? = nil) {
        update { $0.clockOffsetNs = offsetNs; $0.clockUncertaintyNs = uncertaintyNs; if let timeBaseId { $0.timeBaseId = timeBaseId } }
    }

    public func appendJournal(appareil: String, quoi: String, tMonoNs: Int64, utcMs: Int64) {
        lock.lock(); defer { lock.unlock() }
        try? journalOut?.write(contentsOf: Data(Self.journalLine(appareil: appareil, quoi: quoi, tMonoNs: tMonoNs, utcMs: utcMs).utf8))
    }

    public func appendSensor(tMonoNs: Int64, capteur: String, x: Double, y: Double = 0, z: Double = 0) {
        lock.lock(); defer { lock.unlock() }
        let kind = capteur.replacingOccurrences(of: ",", with: "_").replacingOccurrences(of: "\n", with: "_").replacingOccurrences(of: "\r", with: "_")
        try? sensorsOut?.write(contentsOf: Data("\(tMonoNs),\(kind),\(x),\(y),\(z)\n".utf8))
        sensorWrites += 1
        if sensorWrites % 25 == 0 { try? sensorsOut?.synchronize() }
    }

    public func markStopped() {
        let h = header
        appendJournal(appareil: "local", quoi: Self.stopped, tMonoNs: h.startedUtcMs, utcMs: h.startedUtcMs)
        flush()
    }

    public func isStopped() -> Bool { Self.isStopped(dir) }

    public func journalLines() -> [String] {
        lock.lock(); defer { lock.unlock() }
        try? journalOut?.synchronize()
        return ((try? String(contentsOf: dir.appendingPathComponent(Self.journalName), encoding: .utf8)) ?? "")
            .split(separator: "\n").map(String.init).filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
    }

    public func sensorLines() -> [String] {
        lock.lock(); defer { lock.unlock() }
        try? sensorsOut?.synchronize()
        return ((try? String(contentsOf: dir.appendingPathComponent(Self.sensorsName), encoding: .utf8)) ?? "")
            .split(separator: "\n").map(String.init).filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
    }

    public func flush() {
        lock.lock(); defer { lock.unlock() }
        try? journalOut?.synchronize()
        try? sensorsOut?.synchronize()
    }

    public func close() {
        lock.lock(); defer { lock.unlock() }
        try? journalOut?.synchronize(); try? sensorsOut?.synchronize()
        try? journalOut?.close(); try? sensorsOut?.close()
        journalOut = nil; sensorsOut = nil
    }

    private func update(_ fn: (inout SynchroHeader) -> Void) {
        lock.lock(); defer { lock.unlock() }
        fn(&header)
        try? Self.writeHeader(dir, header)
    }
}
