import ARKit
import AVFoundation
import CoreLocation
import CoreMotion
import Foundation
import UIKit

/// Captation esclave : IMU (100 Hz), attitude, GNSS et audio WAV 48 kHz en continu, écrits au format D9.
/// Les horloges sont recalées au bureau par les chirps (le WAV est toujours gardé, `audio.file`).
@MainActor
final class CaptureEngine: NSObject, ObservableObject, CLLocationManagerDelegate, ARSessionDelegate {
    @Published var running = false
    @Published var frames: Int64 = 0
    @Published var startedAt: Date?
    @Published var gnssText = "GNSS : —"
    @Published var chirps = 0
    @Published var lastError: String?
    @Published var sessions: [URL] = []

    private let motion = CMMotionManager()
    private let location = CLLocationManager()
    private let motionQueue = OperationQueue()
    private var recorder: AVAudioRecorder?
    private var player: AVAudioPlayer?
    private var writer: D9Writer?
    private var sessionDir: URL?
    private var timer: Timer?
    private var chirpCounter = 0

    let deviceId: String = {
        let vendor = UIDevice.current.identifierForVendor?.uuidString.prefix(8).lowercased() ?? "inconnu"
        let model = UIDevice.current.model.lowercased().replacingOccurrences(of: " ", with: "")
        return "\(model)-\(vendor)"
    }()

    /// Lien Nearby avec le maître Android (même protocole que l'esclave Pixel).
    private(set) var nearby: NearbySlave!

    override init() {
        super.init()
        nearby = NearbySlave(deviceId: deviceId, name: "iOS · " + UIDevice.current.name, timeBaseId: MonoClock.bootSessionId())
        nearby.engine = self
        motionQueue.maxConcurrentOperationCount = 1
        location.delegate = self
        location.desiredAccuracy = kCLLocationAccuracyBest
        refreshSessions()
    }

    static var rootDir: URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("LumiSite", isDirectory: true)
    }

    func refreshSessions() {
        let urls = (try? FileManager.default.contentsOfDirectory(at: Self.rootDir, includingPropertiesForKeys: nil)) ?? []
        sessions = urls.filter { $0.hasDirectoryPath }.sorted { $0.lastPathComponent > $1.lastPathComponent }
    }

    // MARK: - Démarrage / arrêt

    func start() {
        guard !running else { return }
        lastError = nil
        let stamp = Self.stampFormatter.string(from: Date())
        let dir = Self.rootDir.appendingPathComponent("\(stamp)-\(deviceId)", isDirectory: true)
        do {
            let timeBase = MonoClock.bootSessionId()
            let w = try D9Writer(dir: dir.appendingPathComponent("captation", isDirectory: true), deviceId: deviceId, timeBase: timeBase)
            writer = w; sessionDir = dir
            try writeHeader(dir: dir, timeBase: timeBase)
            try startAudio(dir: dir)
        } catch {
            lastError = "Démarrage impossible : \(error.localizedDescription)"
            writer?.close(); writer = nil
            return
        }
        startMotion()
        startExtraSensors()
        location.requestWhenInUseAuthorization()
        location.allowsBackgroundLocationUpdates = true
        location.startUpdatingLocation()
        UIApplication.shared.isIdleTimerDisabled = true
        running = true; startedAt = Date(); frames = 0; chirps = 0
        nearby.captureChanged(running: true)
        timer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.frames = self?.writer?.seq ?? 0 }
        }
    }

    func stop() {
        guard running else { return }
        motion.stopDeviceMotionUpdates(); motion.stopAccelerometerUpdates(); motion.stopGyroUpdates(); motion.stopMagnetometerUpdates()
        location.stopUpdatingLocation()
        stopExtraSensors()
        recorder?.stop(); recorder = nil
        timer?.invalidate(); timer = nil
        writer?.close(); frames = writer?.seq ?? frames; writer = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        UIApplication.shared.isIdleTimerDisabled = false
        running = false
        nearby.captureChanged(running: false)
        refreshSessions()
    }

    private func writeHeader(dir: URL, timeBase: String) throws {
        let d = UIDevice.current
        let header: [String: Any] = [
            "format": "LumiSite D9 captation", "role": "CAPTATION_ESCLAVE", "platform": "iOS",
            "device_id": deviceId, "model": d.model, "system": "\(d.systemName) \(d.systemVersion)", "name": d.name,
            "app_version": Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?",
            "time_base": timeBase, "clock": "CLOCK_UPTIME_RAW (base CoreMotion)", "started_utc": ISO8601DateFormatter().string(from: Date()),
            "started_t_mono_ns": MonoClock.nowNs(),
        ]
        let data = try JSONSerialization.data(withJSONObject: header, options: [.prettyPrinted, .sortedKeys])
        try data.write(to: dir.appendingPathComponent("session_header.json"))
    }

    // MARK: - IMU

    private func startMotion() {
        let hz = 1.0 / 100.0
        if motion.isAccelerometerAvailable {
            motion.accelerometerUpdateInterval = hz
            motion.startAccelerometerUpdates(to: motionQueue) { [weak self] d, _ in
                guard let d, let w = self?.writer else { return }
                let g = 9.80665
                w.write(type: "imu.accel", tMonoNs: MonoClock.fromUptime(d.timestamp),
                        v: ["x": d.acceleration.x * g, "y": d.acceleration.y * g, "z": d.acceleration.z * g, "unit": "m/s2"])
            }
        }
        if motion.isGyroAvailable {
            motion.gyroUpdateInterval = hz
            motion.startGyroUpdates(to: motionQueue) { [weak self] d, _ in
                guard let d, let w = self?.writer else { return }
                w.write(type: "imu.gyro", tMonoNs: MonoClock.fromUptime(d.timestamp),
                        v: ["x": d.rotationRate.x, "y": d.rotationRate.y, "z": d.rotationRate.z, "unit": "rad/s"])
            }
        }
        if motion.isMagnetometerAvailable {
            motion.magnetometerUpdateInterval = 1.0 / 50.0
            motion.startMagnetometerUpdates(to: motionQueue) { [weak self] d, _ in
                guard let d, let w = self?.writer else { return }
                w.write(type: "imu.mag", tMonoNs: MonoClock.fromUptime(d.timestamp),
                        v: ["x": d.magneticField.x, "y": d.magneticField.y, "z": d.magneticField.z, "unit": "uT"])
            }
        }
        if motion.isDeviceMotionAvailable {
            motion.deviceMotionUpdateInterval = hz
            motion.startDeviceMotionUpdates(using: .xMagneticNorthZVertical, to: motionQueue) { [weak self] d, _ in
                guard let d, let w = self?.writer else { return }
                let q = d.attitude.quaternion
                w.write(type: "imu.rotation", tMonoNs: MonoClock.fromUptime(d.timestamp),
                        v: ["x": q.x, "y": q.y, "z": q.z, "w": q.w, "source": "CMAttitude", "frame": "xMagneticNorthZVertical"])
            }
        }
    }

    // MARK: - GNSS

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        let now = MonoClock.nowNs()
        let wallNow = Date()
        for loc in locations {
            let ageMs = Int64(wallNow.timeIntervalSince(loc.timestamp) * 1000)
            let v: [String: Any] = [
                "lat": loc.coordinate.latitude, "lon": loc.coordinate.longitude, "alt": loc.altitude,
                "acc_m": loc.horizontalAccuracy, "vacc_m": loc.verticalAccuracy, "fix_age_ms": ageMs,
                "fix_utc_ms": Int64(loc.timestamp.timeIntervalSince1970 * 1000), "provider": "CoreLocation",
            ]
            let tFix = now - ageMs * 1_000_000
            Task { @MainActor in
                self.writer?.write(type: "gnss", tMonoNs: tFix, v: v)
                self.gnssText = String(format: "GNSS : ±%.0f m", loc.horizontalAccuracy)
            }
        }
    }

    nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in self.gnssText = "GNSS : indisponible" }
    }

    // MARK: - Audio : WAV continu + top de synchro

    private func startAudio(dir: URL) throws {
        let s = AVAudioSession.sharedInstance()
        try s.setCategory(.playAndRecord, mode: .measurement, options: [.defaultToSpeaker, .allowBluetoothA2DP])
        try s.setPreferredSampleRate(48_000)
        try s.setActive(true)
        let audioDir = dir.appendingPathComponent("audio", isDirectory: true)
        try FileManager.default.createDirectory(at: audioDir, withIntermediateDirectories: true)
        let url = audioDir.appendingPathComponent("\(deviceId).wav")
        let settings: [String: Any] = [
            AVFormatIDKey: kAudioFormatLinearPCM, AVSampleRateKey: 48_000, AVNumberOfChannelsKey: 1,
            AVLinearPCMBitDepthKey: 16, AVLinearPCMIsFloatKey: false, AVLinearPCMIsBigEndianKey: false,
        ]
        let r = try AVAudioRecorder(url: url, settings: settings)
        r.prepareToRecord()
        let t0 = MonoClock.nowNs()
        guard r.record() else { throw NSError(domain: "LumiSite", code: 1, userInfo: [NSLocalizedDescriptionKey: "micro refusé"]) }
        recorder = r
        writer?.write(type: "audio.file", tMonoNs: t0, v: [
            "path": "audio/\(url.lastPathComponent)", "rate_hz": 48_000, "start_t_mono_ns": t0,
            "note": "début approximatif (latence d'AVAudioRecorder) ; recalage fin par les chirps enregistrés",
        ])
    }

    /// Identifiant acoustique 16 bits = `IdFrame.idOf` Android (String.hashCode Java & 0xFFFF).
    nonisolated var acousticId: Int {
        var h: Int32 = 0
        for u in deviceId.utf16 { h = 31 &* h &+ Int32(u) }
        return Int(h) & 0xFFFF
    }
    nonisolated var acousticHex: String { String(format: "%04X", acousticId) }

    /// Joue le signal LumiSite « chirp + identifiant » (`IdFrame.signal` Android, protocole lumisite-chirp-id/1) :
    /// chirp 2 → 6 kHz 60 ms (Hann), 20 ms de blanc, 32 bits FSK 7 / 8,5 kHz de 10 ms (id 16 bits, compteur, somme de contrôle).
    func emitChirp(counter: Int? = nil, roundId: String? = nil) {
        do {
            let c = counter ?? (chirpCounter + 1)
            let p = try AVAudioPlayer(data: Self.wav(Self.idSignal(id: acousticId, counter: c)))
            p.volume = 1.0
            p.prepareToPlay()
            chirpCounter = c
            let t = MonoClock.nowNs()
            guard p.play() else { return }
            player = p
            var v: [String: Any] = ["chirp_id": "\(acousticHex)-\(c)", "counter": c, "f0_hz": 2000, "f1_hz": 6000, "duration_ms": 60,
                                    "write_t_mono_ns": t, "emitter_hex": acousticHex, "protocol": "lumisite-chirp-id/1"]
            if let roundId { v["round_id"] = roundId }
            writer?.write(type: "audio.chirp_emit", tMonoNs: t, v: v)
            chirps += 1
        } catch { lastError = "Top de synchro impossible : \(error.localizedDescription)" }
    }

    static func idSignal(id: Int, counter: Int, rate: Double = 48_000) -> [Float] {
        let n = Int(rate * 0.060), dur = Double(n) / rate, k = (6_000.0 - 2_000.0) / dur
        let off = Int(rate * (60 + 20) / 1000), b = Int(rate * 10 / 1000)
        let checksum = ((id >> 8) ^ (id & 0xFF) ^ (counter & 0xFF) ^ 0xA5) & 0xFF
        let bits = (UInt64(id & 0xFFFF) << 16) | (UInt64(counter & 0xFF) << 8) | UInt64(checksum)
        var out = [Float](repeating: 0, count: off + 32 * b)
        for i in 0..<n {
            let t = Double(i) / rate
            let win = 0.5 - 0.5 * cos(2 * Double.pi * Double(i) / Double(n - 1))
            out[i] = Float(win * sin(2 * Double.pi * (2_000.0 * t + 0.5 * k * t * t)))
        }
        for i in 0..<(32 * b) {
            let bit = (bits >> UInt64(31 - i / b)) & 1
            let kk = i % b
            let win = 0.5 - 0.5 * cos(2 * Double.pi * Double(kk) / Double(b - 1))
            out[off + i] = Float(win * sin(2 * Double.pi * (bit == 1 ? 8_500.0 : 7_000.0) * Double(i) / rate))
        }
        return out
    }

    static func wav(_ samples: [Float], rate: UInt32 = 48_000) -> Data {
        var pcm = Data(capacity: samples.count * 2)
        for x in samples {
            let s = Int16(max(-1, min(1, x)) * 32_000)
            withUnsafeBytes(of: s.littleEndian) { pcm.append(contentsOf: $0) }
        }
        func le32(_ v: UInt32) -> Data { withUnsafeBytes(of: v.littleEndian) { Data($0) } }
        func le16(_ v: UInt16) -> Data { withUnsafeBytes(of: v.littleEndian) { Data($0) } }
        var wav = Data("RIFF".utf8); wav += le32(UInt32(36 + pcm.count)); wav += Data("WAVEfmt ".utf8)
        wav += le32(16); wav += le16(1); wav += le16(1); wav += le32(rate); wav += le32(rate * 2); wav += le16(2); wav += le16(16)
        wav += Data("data".utf8); wav += le32(UInt32(pcm.count)); wav += pcm
        return wav
    }

    /// Journal de synchro écrit aussi dans la captation (trame `link.state`), pour la consolidation au bureau.
    nonisolated func writeSyncLog(_ s: String) {
        Task { @MainActor in self.writer?.write(type: "link.state", tMonoNs: MonoClock.nowNs(), v: ["note": s, "transport": "NEARBY"]) }
    }

    // MARK: - Baromètre et pose ARKit (caméra + LiDAR)

    private let altimeter = CMAltimeter()
    private var arSession: ARSession?
    @Published var arkitEnabled = true
    @Published var arkitText = "ARKit : —"
    private var lastPoseNs: Int64 = 0

    private func startExtraSensors() {
        if CMAltimeter.isRelativeAltitudeAvailable() {
            altimeter.startRelativeAltitudeUpdates(to: motionQueue) { [weak self] d, _ in
                guard let d, let w = self?.writer else { return }
                w.write(type: "imu.other", tMonoNs: MonoClock.fromUptime(d.timestamp), v: [
                    "sensor_type": "pressure", "values": [d.pressure.doubleValue * 10], "unit": "hPa",
                    "relative_altitude_m": d.relativeAltitude.doubleValue,
                ])
            }
        }
        guard arkitEnabled, ARWorldTrackingConfiguration.isSupported else { arkitText = "ARKit : désactivé"; return }
        let cfg = ARWorldTrackingConfiguration()
        cfg.worldAlignment = .gravity
        cfg.planeDetection = [.horizontal, .vertical]
        if ARWorldTrackingConfiguration.supportsSceneReconstruction(.mesh) { cfg.sceneReconstruction = .mesh }
        let s = ARSession()
        s.delegate = self
        s.run(cfg)
        arSession = s
        arkitText = "ARKit : démarrage…"
    }

    private func stopExtraSensors() {
        altimeter.stopRelativeAltitudeUpdates()
        arSession?.pause(); arSession = nil
    }

    nonisolated func session(_ session: ARSession, didUpdate frame: ARFrame) {
        let t = MonoClock.fromUptime(frame.timestamp)
        let m = frame.camera.transform
        let q = simd_quatf(m)
        let state: String
        var reason: String?
        switch frame.camera.trackingState {
        case .normal: state = "TRACKING"
        case .notAvailable: state = "STOPPED"
        case .limited(let r): state = "PAUSED"; reason = "\(r)"
        }
        let planes = frame.anchors.filter { $0 is ARPlaneAnchor }.count
        Task { @MainActor in
            guard t - self.lastPoseNs >= 33_000_000 else { return } // ≈ 30 Hz
            self.lastPoseNs = t
            var v: [String: Any] = ["p": [m.columns.3.x, m.columns.3.y, m.columns.3.z].map { Double($0) },
                                    "q": [q.imag.x, q.imag.y, q.imag.z, q.real].map { Double($0) },
                                    "tracking": state, "source": "ARKIT_CAMERA_TRANSFORM"]
            if let reason { v["reason"] = reason }
            self.writer?.write(type: "pose", tMonoNs: t, v: v)
            self.arkitText = "ARKit : \(state == "TRACKING" ? "suivi OK" : state.lowercased()) · \(planes) plan(s)"
        }
    }

    nonisolated func session(_ session: ARSession, didAdd anchors: [ARAnchor]) {
        let t = MonoClock.nowNs()
        let items: [[String: Any]] = anchors.compactMap { a in
            guard let p = a as? ARPlaneAnchor else { return nil }
            let c = p.transform.columns.3
            return ["id": p.identifier.uuidString, "alignment": p.alignment == .horizontal ? "HORIZONTAL" : "VERTICAL",
                    "center": [Double(c.x), Double(c.y), Double(c.z)],
                    "extent": [Double(p.planeExtent.width), Double(p.planeExtent.height)]]
        }
        guard !items.isEmpty else { return }
        Task { @MainActor in self.writer?.write(type: "scan.plane", tMonoNs: t, v: ["planes": items, "source": "ARKIT"]) }
    }

    // MARK: - Partage

    /// Zip du dossier de session (NSFileCoordinator .forUploading), copié dans tmp pour le partage.
    func zip(_ dir: URL) -> URL? {
        var out: URL?
        var err: NSError?
        NSFileCoordinator().coordinate(readingItemAt: dir, options: .forUploading, error: &err) { zipped in
            let dest = FileManager.default.temporaryDirectory.appendingPathComponent(dir.lastPathComponent + ".zip")
            try? FileManager.default.removeItem(at: dest)
            if (try? FileManager.default.copyItem(at: zipped, to: dest)) != nil { out = dest }
        }
        return out
    }

    private static let stampFormatter: DateFormatter = {
        let f = DateFormatter(); f.dateFormat = "yyyyMMdd-HHmmss"; f.locale = Locale(identifier: "en_US_POSIX"); return f
    }()
}
