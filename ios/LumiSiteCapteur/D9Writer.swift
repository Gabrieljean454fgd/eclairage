import Foundation

/// Horloge monotone de l'appareil, en ns (CLOCK_UPTIME_RAW = base des horodatages CoreMotion / AVAudio).
enum MonoClock {
    static func nowNs() -> Int64 { Int64(clock_gettime_nsec_np(CLOCK_UPTIME_RAW)) }
    /// Secondes CoreMotion (`CMLogItem.timestamp`, depuis le démarrage, même base) → ns.
    static func fromUptime(_ s: TimeInterval) -> Int64 { Int64(s * 1_000_000_000) }
    /// Identifiant de la base de temps : change à chaque redémarrage de l'appareil.
    static func bootSessionId() -> String {
        var size = 0
        guard sysctlbyname("kern.bootsessionuuid", nil, &size, nil, 0) == 0, size > 0 else { return "ios-unknown" }
        var buf = [CChar](repeating: 0, count: size)
        guard sysctlbyname("kern.bootsessionuuid", &buf, &size, nil, 0) == 0 else { return "ios-unknown" }
        return "ios-" + String(cString: buf)
    }
}

/// Écrit les trames D9 (docs/FORMAT_ECHANGE_CAPTATION.md) : une trame JSON par ligne, `seq` sans trou,
/// segments `captation/<device_id>.<n6>.jsonl` de 20 Mo au plus, fsync chaque seconde.
final class D9Writer {
    let deviceId: String
    let timeBase: String
    let dir: URL
    private let queue = DispatchQueue(label: "lumisite.d9.writer")
    private var handle: FileHandle?
    private var segment = 0
    private var segmentBytes = 0
    private var lastSync = Date()
    private(set) var seq: Int64 = 0
    private static let maxSegmentBytes = 20 * 1024 * 1024

    init(dir: URL, deviceId: String, timeBase: String) throws {
        self.dir = dir; self.deviceId = deviceId; self.timeBase = timeBase
        try FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        try openNextSegment()
    }

    private func openNextSegment() throws {
        try? handle?.synchronize(); try? handle?.close()
        segment += 1; segmentBytes = 0
        let url = dir.appendingPathComponent(String(format: "%@.%06d.jsonl", deviceId, segment))
        FileManager.default.createFile(atPath: url.path, contents: nil)
        handle = try FileHandle(forWritingTo: url)
    }

    /// `v` ne contient que des types JSON (String, nombres, Bool, tableaux, dictionnaires, NSNull).
    func write(type: String, tMonoNs: Int64, v: [String: Any]) {
        queue.async { [weak self] in
            guard let self else { return }
            self.seq += 1
            let frame: [String: Any] = [
                "t_mono_ns": tMonoNs, "clock_offset_ns": NSNull(), "seq": self.seq,
                "device_id": self.deviceId, "time_base": self.timeBase, "type": type, "v": v,
            ]
            guard var data = try? JSONSerialization.data(withJSONObject: frame, options: [.withoutEscapingSlashes]) else { return }
            data.append(0x0A)
            do {
                if self.segmentBytes + data.count > D9Writer.maxSegmentBytes { try self.openNextSegment() }
                try self.handle?.write(contentsOf: data)
                self.segmentBytes += data.count
                if Date().timeIntervalSince(self.lastSync) >= 1 { try? self.handle?.synchronize(); self.lastSync = Date() }
            } catch { /* disque plein : la trame est perdue, le trou de seq le signale à la consolidation */ }
        }
    }

    func close() {
        queue.sync { try? handle?.synchronize(); try? handle?.close(); handle = nil }
    }
}
