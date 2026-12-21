import ARKit
import AVFoundation
import CoreLocation
import CoreMotion
import Metal
import Foundation
import UIKit
import LumiSiteCore

struct RecordedVisit: Identifiable {
    let url: URL
    let name: String?
    var id: URL { url }

    /// « 12-02 16h11m04s » (mois-jour, heure h, minute m, seconde s) lu dans le nom du dossier `yyyyMMdd-HHmmss-…` (demande du 02/12).
    var stampText: String {
        let p = url.lastPathComponent.split(separator: "-")
        guard p.count >= 2, p[0].count == 8, p[1].count == 6 else { return url.lastPathComponent }
        let d = String(p[0]), t = String(p[1])
        func part(_ x: String, _ from: Int) -> String { String(x.dropFirst(from).prefix(2)) }
        let date: String = part(d, 4) + "-" + part(d, 6)
        let hour: String = part(t, 0) + "h" + part(t, 2) + "m" + part(t, 4) + "s"
        return date + " " + hour
    }
    /// Nom de fichier ZIP : `LumiSite_iPhone_12-02_16h11m04s_<nom>_build285.zip`.
    var zipName: String {
        let s = stampText.replacingOccurrences(of: " ", with: "_")
        let n = (name ?? "").trimmingCharacters(in: .whitespaces).replacingOccurrences(of: "[^A-Za-z0-9À-ÿ]+", with: "-", options: .regularExpression)
        return "LumiSite_iPhone_\(s)" + (n.isEmpty ? "" : "_\(n)") + "_build\(AppVersion.build).zip"
    }
}

private struct VisitHeader: Decodable {
    let visit_name: String?
}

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
    @Published private(set) var sessions: [RecordedVisit] = []
    @Published var nextVisitName = ""
    /// Export ZIP en cours : 0…1 (nil = aucun). Le ZIP est écrit hors du fil principal, par blocs.
    @Published var exportProgress: Double?
    @Published var exportLabel = ""
    @Published private(set) var currentVisitName: String?

    private let motion = CMMotionManager()
    private let location = CLLocationManager()
    private let motionQueue = OperationQueue()
    private var recorder: AVAudioRecorder?
    private var player: AVAudioPlayer?
    private var writer: D9Writer?
    private var sessionDir: URL?
    private var timer: Timer?
    private var chirpCounter = 0
    /// WAV continu de la captation en cours (envoyé au maître à l'arrêt, charge utile FILE) et son début, horloge monotone.
    private var audioURL: URL?
    private var audioStartNs: Int64 = 0

    let deviceId: String = {
        let vendor = UIDevice.current.identifierForVendor?.uuidString.prefix(8).lowercased() ?? "inconnu"
        let model = UIDevice.current.model.lowercased().replacingOccurrences(of: " ", with: "")
        return "\(model)-\(vendor)"
    }()

    /// Lien Nearby avec le maître Android (même protocole que l'esclave Pixel).
    private(set) var nearby: NearbySlave!
    /// Rôle maître de la synchro (« Saisie ») : même radio Nearby que `nearby`, jamais les deux à la fois.
    private(set) var nearbyMaster: NearbyMaster!

    override init() {
        super.init()
        nearby = NearbySlave(deviceId: deviceId, name: "iOS · " + UIDevice.current.name, timeBaseId: MonoClock.bootSessionId())
        nearby.engine = self
        nearbyMaster = NearbyMaster(deviceId: deviceId, name: "iOS · " + UIDevice.current.name, slave: nearby)
        nearbyMaster.engine = self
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
        sessions = urls.filter { $0.hasDirectoryPath }
            .sorted { $0.lastPathComponent > $1.lastPathComponent }
            .map { url in
                let header = try? Data(contentsOf: url.appendingPathComponent("session_header.json"))
                let name = header.flatMap { try? JSONDecoder().decode(VisitHeader.self, from: $0).visit_name }
                return RecordedVisit(url: url, name: name)
            }
    }

    // MARK: - Démarrage / arrêt

    func start() {
        guard !running else { return }
        lastError = nil
        let started = Date()
        let stamp = Self.stampFormatter.string(from: started)
        let trimmedName = nextVisitName.trimmingCharacters(in: .whitespacesAndNewlines)
        let name = trimmedName.isEmpty ? nil : trimmedName
        let dir = Self.rootDir.appendingPathComponent("\(stamp)-\(deviceId)-\(UUID().uuidString)", isDirectory: true)
        do {
            let timeBase = MonoClock.bootSessionId()
            let w = try D9Writer(dir: dir.appendingPathComponent("captation", isDirectory: true), deviceId: deviceId, timeBase: timeBase)
            writer = w; sessionDir = dir
            try writeHeader(dir: dir, timeBase: timeBase, visitName: name)
            try startAudio(dir: dir)
        } catch {
            lastError = "Démarrage impossible : \(error.localizedDescription)"
            writer?.close(); writer = nil
            sessionDir = nil
            try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
            try? FileManager.default.removeItem(at: dir)
            return
        }
        startMotion()
        startExtraSensors()
        location.requestWhenInUseAuthorization()
        location.allowsBackgroundLocationUpdates = true
        location.startUpdatingLocation()
        if CLLocationManager.headingAvailable() { location.startUpdatingHeading() }
        UIApplication.shared.isIdleTimerDisabled = true
        running = true; startedAt = started; frames = 0; chirps = 0
        currentVisitName = name
        nextVisitName = ""
        nearby.captureChanged(running: true)
        timer = Timer.scheduledTimer(withTimeInterval: 0.5, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.frames = self?.writer?.seq ?? 0 }
        }
    }

    func stop() {
        guard running else { return }
        motion.stopDeviceMotionUpdates(); motion.stopAccelerometerUpdates(); motion.stopGyroUpdates(); motion.stopMagnetometerUpdates()
        location.stopUpdatingLocation()
        location.stopUpdatingHeading()
        stopExtraSensors()
        recorder?.stop(); recorder = nil
        let wavDone = audioURL, wavStart = audioStartNs, wavEnd = MonoClock.nowNs()
        audioURL = nil
        timer?.invalidate(); timer = nil
        writer?.close(); frames = writer?.seq ?? frames; writer = nil
        try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation)
        UIApplication.shared.isIdleTimerDisabled = false
        running = false
        currentVisitName = nil
        nearby.captureChanged(running: false)
        if let wavDone { nearby.captureFinished(wav: wavDone, tStartNs: wavStart, tEndNs: wavEnd) }
        refreshSessions()
    }

    private func writeHeader(dir: URL, timeBase: String, visitName: String?) throws {
        let d = UIDevice.current
        var header: [String: Any] = [
            "format": "LumiSite D9 captation", "role": "CAPTATION_ESCLAVE", "platform": "iOS",
            "device_id": deviceId, "model": d.model, "system": "\(d.systemName) \(d.systemVersion)", "name": d.name,
            "app_version": AppVersion.text,
            "time_base": timeBase, "clock": "CLOCK_UPTIME_RAW (base CoreMotion)", "started_utc": ISO8601DateFormatter().string(from: Date()),
            "started_t_mono_ns": MonoClock.nowNs(),
        ]
        if let visitName { header["visit_name"] = visitName }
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

    nonisolated func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        // Vrai nord si disponible (< 0 = indisponible), sinon nord magnétique.
        let deg = newHeading.trueHeading >= 0 ? newHeading.trueHeading : newHeading.magneticHeading
        measure.setHeading(deg: deg, accuracy: newHeading.headingAccuracy)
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
        audioURL = url; audioStartNs = t0
        writer?.write(type: "audio.file", tMonoNs: t0, v: [
            "path": "audio/\(url.lastPathComponent)", "rate_hz": 48_000, "start_t_mono_ns": t0,
            "note": "début approximatif (latence d'AVAudioRecorder) ; recalage fin par les chirps enregistrés",
        ])
    }

    /// Identifiant acoustique 16 bits = `IdFrame.idOf` Android (String.hashCode Java & 0xFFFF).
    nonisolated var acousticId: Int { IdFrame.idOf(deviceId) }

    /// Session audio d'un tour de synchro : micro + haut-parleur ouverts d'un bloc (changer de catégorie en cours de tour coupe l'enregistrement).
    /// Pendant une captation, la session est déjà `playAndRecord` : on n'y touche pas.
    private(set) var roundSessionActive = false

    func beginRoundSession() throws {
        guard !running else { roundSessionActive = true; return }
        let s = AVAudioSession.sharedInstance()
        try s.setCategory(.playAndRecord, mode: .default, options: [.defaultToSpeaker, .mixWithOthers, .allowBluetoothA2DP])
        try s.setActive(true)
        roundSessionActive = true
    }

    func endRoundSession() {
        roundSessionActive = false
        if !running { try? AVAudioSession.sharedInstance().setActive(false, options: .notifyOthersOnDeactivation) }
    }
    nonisolated var acousticHex: String { String(format: "%04X", acousticId) }

    /// Joue le signal LumiSite « chirp + identifiant » (`IdFrame.signal` Android, protocole lumisite-chirp-id/1) :
    /// chirp 2 → 6 kHz 60 ms (Hann), 20 ms de blanc, 32 bits FSK 7 / 8,5 kHz de 10 ms (id 16 bits, compteur, somme de contrôle).
    @discardableResult
    func emitChirp(counter: Int? = nil, roundId: String? = nil) -> Bool {
        do {
            // Hors captation, la session audio par défaut est muette en mode silencieux et peut sortir à l'écouteur :
            // on force le haut-parleur (lecture seule, mélangée aux autres sons) pour que le maître entende le top.
            if !running && !roundSessionActive {
                let s = AVAudioSession.sharedInstance()
                try s.setCategory(.playback, mode: .default, options: [.mixWithOthers])
                try s.setActive(true)
            }
            let c = counter ?? (chirpCounter + 1)
            let p = try AVAudioPlayer(data: Self.wav(Self.idSignal(id: acousticId, counter: c)))
            p.volume = 1.0
            p.prepareToPlay()
            chirpCounter = c
            let t = MonoClock.nowNs()
            guard p.play() else { lastError = "Top de synchro : lecture audio refusée"; return false }
            player = p
            var v: [String: Any] = ["chirp_id": "\(acousticHex)-\(c)", "counter": c, "f0_hz": 2000, "f1_hz": 6000, "duration_ms": 60,
                                    "write_t_mono_ns": t, "emitter_hex": acousticHex, "protocol": "lumisite-chirp-id/1"]
            if let roundId { v["round_id"] = roundId }
            writer?.write(type: "audio.chirp_emit", tMonoNs: t, v: v)
            chirps += 1
            return true
        } catch { lastError = "Top de synchro impossible : \(error.localizedDescription)"; return false }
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
    let measure = MeasureTap()
    @Published var measureMode = false { didSet { measure.enabled = measureMode } }

    /// Point d'entrée de `objet_lie` (trame `image`) : les images du mode mesure qui suivent portent cet identifiant
    /// d'objet relevé (`SurveyEvent.id`, dernière version), `nil` = aucun. L'iPhone ne connaît aujourd'hui aucun objet
    /// (ni sélection ni relevé, et aucun message du maître ne transmet d'identifiant) : rien ne l'appelle encore.
    /// À brancher quand le maître enverra l'objet courant. Remis à nil à chaque fin de captation.
    func linkImages(toObject id: String?) { measure.setLinkedObject(id) }
    var previewSession: ARSession? { arSession }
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
        if ARWorldTrackingConfiguration.supportsFrameSemantics(.sceneDepth) { cfg.frameSemantics.insert(.sceneDepth) }
        let s = ARSession()
        s.delegate = self
        s.run(cfg)
        arSession = s
        measure.writer = writer; measure.dir = sessionDir
        arkitText = "ARKit : démarrage…"
    }

    // MARK: - Séquence LiDAR (à la demande, sur les cibles : pas de scan préalable)

    /// Drapeau lu sur le fil ARKit (hors acteur principal).
    final class LidarFlag: @unchecked Sendable { var on = false; var lastNs: Int64 = 0 }
    let lidarFlag = LidarFlag()
    let lidarSupported = ARWorldTrackingConfiguration.supportsFrameSemantics(.sceneDepth)
    @Published var lidarActive = false
    @Published var lidarText = "LiDAR : —"
    private var lidarSeq = 0
    private var lidarFrames = 0
    static let lidarMaxSeconds: Double = 120

    /// Démarre ou arrête une séquence : profondeur LiDAR 5 fois par seconde, puis export du maillage ARKit (OBJ) à l'arrêt.
    func toggleLidarSequence() {
        if lidarActive { stopLidarSequence(); return }
        guard running, lidarSupported, arSession != nil else { return }
        lidarSeq += 1; lidarFrames = 0
        let seq = lidarSeq
        lidarFlag.lastNs = 0; lidarFlag.on = true; lidarActive = true
        lidarText = "LiDAR : séquence \(seq) en cours… tournez lentement"
        writer?.write(type: "link.state", tMonoNs: MonoClock.nowNs(), v: ["note": "séquence LiDAR \(seq) : début", "transport": "LOCAL"])
        Task { @MainActor in
            try? await Task.sleep(nanoseconds: UInt64(Self.lidarMaxSeconds * 1_000_000_000))
            if self.lidarActive && self.lidarSeq == seq { self.stopLidarSequence() }
        }
    }

    func stopLidarSequence() {
        guard lidarActive else { return }
        lidarFlag.on = false
        lidarActive = false
        let mesh = exportMesh()
        lidarText = "LiDAR : séquence \(lidarSeq) · \(lidarFrames) images" + (mesh.map { " · maillage \($0)" } ?? "")
        writer?.write(type: "link.state", tMonoNs: MonoClock.nowNs(), v: ["note": "séquence LiDAR \(lidarSeq) : fin, \(lidarFrames) images", "transport": "LOCAL"])
    }

    fileprivate func saveDepth(t: Int64, w: Int, h: Int, depth: Data, conf: Data?, intr: [Double], p: [Double], q: [Double]) {
        guard let dir = sessionDir?.appendingPathComponent("lidar", isDirectory: true) else { return }
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let name = "depth_s\(lidarSeq)_\(t)"
        try? depth.write(to: dir.appendingPathComponent(name + ".f32"))
        var v: [String: Any] = ["path": "lidar/\(name).f32", "width": w, "height": h, "format": "float32 LE, row-major, metres",
                                "intrinsics": intr, "p": p, "q": q, "sequence": lidarSeq, "source": "ARKIT_SCENE_DEPTH"]
        if let conf { try? conf.write(to: dir.appendingPathComponent(name + ".conf")); v["confidence_path"] = "lidar/\(name).conf" }
        writer?.write(type: "lidar.depth", tMonoNs: t, v: v)
        lidarFrames += 1
    }

    /// Maillage ARKit (ARMeshAnchor), repère monde ARKit (y vers le haut, m) → lidar/mesh_sN.obj ; texte « n triangles ».
    private func exportMesh() -> String? {
        guard let frame = arSession?.currentFrame, let dir = sessionDir?.appendingPathComponent("lidar", isDirectory: true) else { return nil }
        let meshes = frame.anchors.compactMap { $0 as? ARMeshAnchor }
        guard !meshes.isEmpty else { return nil }
        var lines = ["# LumiSite - maillage LiDAR ARKit, repere monde de la session (y vers le haut, metres)"]
        var base = 1, tris = 0
        for a in meshes {
            let g = a.geometry, v = g.vertices, f = g.faces, T = a.transform
            let vp = v.buffer.contents()
            for i in 0..<v.count {
                let ptr = vp.advanced(by: v.offset + v.stride * i).assumingMemoryBound(to: Float.self)
                let w = T * SIMD4<Float>(ptr[0], ptr[1], ptr[2], 1)
                lines.append("v \(w.x) \(w.y) \(w.z)")
            }
            let fp = f.buffer.contents(), n = f.indexCountPerPrimitive
            for k in 0..<f.count {
                var idx: [Int] = []
                for j in 0..<n {
                    let off = (k * n + j) * f.bytesPerIndex
                    let raw = f.bytesPerIndex == 4 ? Int(fp.load(fromByteOffset: off, as: UInt32.self)) : Int(fp.load(fromByteOffset: off, as: UInt16.self))
                    idx.append(raw + base)
                }
                if idx.count >= 3 { lines.append("f \(idx[0]) \(idx[1]) \(idx[2])"); tris += 1 }
            }
            base += v.count
        }
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let name = "mesh_s\(lidarSeq).obj"
        guard (try? lines.joined(separator: "\n").write(to: dir.appendingPathComponent(name), atomically: true, encoding: .utf8)) != nil else { return nil }
        writer?.write(type: "scan.mesh", tMonoNs: MonoClock.nowNs(), v: ["path": "lidar/\(name)", "triangles": tris, "anchors": meshes.count, "sequence": lidarSeq, "source": "ARKIT"])
        return "\(tris) triangles"
    }

    private func stopExtraSensors() {
        if lidarActive { stopLidarSequence() }
        altimeter.stopRelativeAltitudeUpdates()
        arSession?.pause(); arSession = nil
        measure.writer = nil; measure.dir = nil
        measure.setLinkedObject(nil)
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
        measure.take(frame, t: t, tracking: state,
                     p: [m.columns.3.x, m.columns.3.y, m.columns.3.z].map { Double($0) },
                     q: [q.imag.x, q.imag.y, q.imag.z, q.real].map { Double($0) })
        if lidarFlag.on, t - lidarFlag.lastNs >= 200_000_000, let sd = frame.sceneDepth {
            lidarFlag.lastNs = t
            let dm = sd.depthMap
            CVPixelBufferLockBaseAddress(dm, .readOnly)
            let w = CVPixelBufferGetWidth(dm), h = CVPixelBufferGetHeight(dm), bpr = CVPixelBufferGetBytesPerRow(dm)
            var depth = Data(capacity: w * h * 4)
            if let b = CVPixelBufferGetBaseAddress(dm) { for y in 0..<h { depth.append(Data(bytes: b.advanced(by: y * bpr), count: w * 4)) } }
            CVPixelBufferUnlockBaseAddress(dm, .readOnly)
            var conf: Data?
            if let cm = sd.confidenceMap {
                CVPixelBufferLockBaseAddress(cm, .readOnly)
                let cw = CVPixelBufferGetWidth(cm), ch = CVPixelBufferGetHeight(cm), cb = CVPixelBufferGetBytesPerRow(cm)
                var c = Data(capacity: cw * ch)
                if let b = CVPixelBufferGetBaseAddress(cm) { for y in 0..<ch { c.append(Data(bytes: b.advanced(by: y * cb), count: cw)) } }
                CVPixelBufferUnlockBaseAddress(cm, .readOnly)
                conf = c
            }
            let K = frame.camera.intrinsics, res = frame.camera.imageResolution
            let sx = Double(w) / Double(res.width), sy = Double(h) / Double(res.height)
            let intr = [Double(K[0][0]) * sx, Double(K[1][1]) * sy, Double(K[2][0]) * sx, Double(K[2][1]) * sy]
            let pp = [m.columns.3.x, m.columns.3.y, m.columns.3.z].map { Double($0) }
            let qq = [q.imag.x, q.imag.y, q.imag.z, q.real].map { Double($0) }
            Task { @MainActor in self.saveDepth(t: t, w: w, h: h, depth: depth, conf: conf, intr: intr, p: pp, q: qq) }
        }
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

    /// ZIP de la visite avec pourcentage (0 % dès le début). Rend l'URL du ZIP dans le dossier temporaire, ou nil en cas d'échec.
    func exportZip(_ visit: RecordedVisit) async -> URL? {
        guard exportProgress == nil else { return nil }
        exportProgress = 0; exportLabel = visit.stampText
        let dir = visit.url
        let dest = FileManager.default.temporaryDirectory.appendingPathComponent(visit.zipName)
        let journal = Self.rootDir.appendingPathComponent("journal_synchro.txt")
        let result: URL? = await Task.detached(priority: .userInitiated) { () -> URL? in
            let fm = FileManager.default
            try? fm.removeItem(at: dest)
            guard let en = fm.enumerator(at: dir, includingPropertiesForKeys: [.isRegularFileKey, .fileSizeKey]) else { return nil }
            var files: [(String, URL, Int64)] = []
            for case let u as URL in en {
                let v = try? u.resourceValues(forKeys: [.isRegularFileKey, .fileSizeKey])
                if v?.isRegularFile == true { files.append((String(u.path.dropFirst(dir.path.count + 1)), u, Int64(v?.fileSize ?? 0))) }
            }
            files.sort { $0.0 < $1.0 }
            if let n = try? fm.attributesOfItem(atPath: journal.path)[.size] as? NSNumber {
                files.append(("journal_synchro.txt", journal, n.int64Value))
            }
            let total = max(1, files.reduce(Int64(0)) { $0 + $1.2 })
            do {
                let z = try ZipStoreWriter(url: dest)
                var done: Int64 = 0
                var lastPct = -1
                for (name, url, size) in files {
                    try z.add(name: name, file: url) { n in
                        let pct = Int((done + n) * 100 / total)
                        if pct != lastPct { lastPct = pct; Task { @MainActor in self.exportProgress = Double(pct) / 100 } }
                    }
                    done += size
                }
                try z.finish()
                return dest
            } catch { return nil }
        }.value
        exportProgress = nil
        if result == nil { lastError = "Export impossible (espace disque ?)" }
        return result
    }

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
