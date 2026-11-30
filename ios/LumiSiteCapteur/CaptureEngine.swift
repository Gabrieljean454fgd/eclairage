import AVFoundation
import CoreLocation
import CoreMotion
import Foundation
import UIKit

/// Captation esclave : IMU (100 Hz), attitude, GNSS et audio WAV 48 kHz en continu, écrits au format D9.
/// Les horloges sont recalées au bureau par les chirps (le WAV est toujours gardé, `audio.file`).
@MainActor
final class CaptureEngine: NSObject, ObservableObject, CLLocationManagerDelegate {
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

    override init() {
        super.init()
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
        location.requestWhenInUseAuthorization()
        location.allowsBackgroundLocationUpdates = true
        location.startUpdatingLocation()
        UIApplication.shared.isIdleTimerDisabled = true
        running = true; startedAt = Date(); frames = 0; chirps = 0
        timer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.frames = self?.writer?.seq ?? 0 }
        }
    }

    func stop() {
        guard running else { return }
        motion.stopDeviceMotionUpdates(); motion.stopAccelerometerUpdates(); motion.stopGyroUpdates(); motion.stopMagnetometerUpdates()
        location.stopUpdatingLocation()
        recorder?.stop(); recorder = nil
        timer?.invalidate(); timer = nil
        writer?.close(); frames = writer?.seq ?? frames; writer = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        UIApplication.shared.isIdleTimerDisabled = false
        running = false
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

    /// Joue le chirp LumiSite (2 → 6 kHz, 60 ms, fenêtre de Hann : même gabarit que `Chirp.generate` Android).
    func emitChirp() {
        guard running else { return }
        do {
            let p = try AVAudioPlayer(data: Self.chirpWav)
            p.volume = 1.0
            p.prepareToPlay()
            chirpCounter += 1
            let t = MonoClock.nowNs()
            guard p.play() else { return }
            player = p
            writer?.write(type: "audio.chirp_emit", tMonoNs: t, v: [
                "chirp_id": "\(deviceId)-\(chirpCounter)", "counter": chirpCounter, "f0_hz": 2000, "f1_hz": 6000,
                "duration_ms": 60, "write_t_mono_ns": t,
            ])
            chirps = chirpCounter
        } catch { lastError = "Top de synchro impossible : \(error.localizedDescription)" }
    }

    static let chirpWav: Data = {
        let rate = 48_000.0, f0 = 2_000.0, f1 = 6_000.0
        let n = Int(rate * 0.060)
        let dur = Double(n) / rate, k = (f1 - f0) / dur
        var pcm = Data(capacity: n * 2)
        for i in 0..<n {
            let t = Double(i) / rate
            let win = 0.5 - 0.5 * cos(2 * Double.pi * Double(i) / Double(n - 1))
            let s = Int16(max(-1, min(1, win * sin(2 * Double.pi * (f0 * t + 0.5 * k * t * t)))) * 32_000)
            withUnsafeBytes(of: s.littleEndian) { pcm.append(contentsOf: $0) }
        }
        func le32(_ v: UInt32) -> Data { withUnsafeBytes(of: v.littleEndian) { Data($0) } }
        func le16(_ v: UInt16) -> Data { withUnsafeBytes(of: v.littleEndian) { Data($0) } }
        var wav = Data("RIFF".utf8); wav += le32(UInt32(36 + pcm.count)); wav += Data("WAVEfmt ".utf8)
        wav += le32(16); wav += le16(1); wav += le16(1); wav += le32(48_000); wav += le32(96_000); wav += le16(2); wav += le16(16)
        wav += Data("data".utf8); wav += le32(UInt32(pcm.count)); wav += pcm
        return wav
    }()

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
