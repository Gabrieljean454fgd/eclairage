import ARKit
import CoreMotion
import Foundation
import NearbyConnections
import UIKit

/// Esclave « Captation-synchro » sur Nearby Connections, même protocole que l'esclave Android
/// (`core/.../sync/SyncMesh.kt`, `MeshMsg` en JSON avec le discriminant `type`, service `app.lumisite.synchro`, P2P_STAR).
/// Le maître Android voit l'iPhone / l'iPad dans sa liste d'appareils, avec ses capteurs, sa batterie et l'horloge alignée (ping / pong).
/// Entre Android et iOS, Nearby exige que les appareils soient sur le même réseau Wi-Fi (ou le partage de connexion du maître).
@MainActor
final class NearbySlave: NSObject, ObservableObject, DiscovererDelegate, ConnectionManagerDelegate {
    static let serviceId = "app.lumisite.synchro"

    @Published var stateText = "Synchro : arrêtée"
    @Published var masterName: String?
    @Published var journal: [String] = []
    @Published var sensors: [[String: Any]] = []
    @Published var active = false

    let deviceId: String
    let name: String
    var timeBaseId: String
    weak var engine: CaptureEngine?  // accès sur le fil principal uniquement

    private var manager: ConnectionManager?
    private var discoverer: Discoverer?
    private var master: EndpointID?
    /// Maîtres visibles (identifiant Nearby → nom). Terrain 03/12 : l'iPhone voyait le maître mais ne s'y connectait pas,
    /// et rien ne relançait la demande. On redemande la connexion toutes les 5 s tant qu'un maître est visible.
    private var visible: [EndpointID: String] = [:]
    private var lastRequestAt = Date.distantPast
    private var attempts = 0
    private var ticks = 0
    private var capture = "IDLE"
    private var captureId: String?
    private var visitId: String?
    private var timer: Timer?

    init(deviceId: String, name: String, timeBaseId: String) {
        self.deviceId = deviceId; self.name = name; self.timeBaseId = timeBaseId
        super.init()
        UIDevice.current.isBatteryMonitoringEnabled = true
        sensors = Self.sensorList(capturing: false)
    }

    // MARK: - Démarrage

    func start() {
        guard manager == nil else { return }
        let m = ConnectionManager(serviceID: Self.serviceId, strategy: .star)
        m.delegate = self
        let d = Discoverer(connectionManager: m)
        d.delegate = self
        manager = m; discoverer = d
        d.startDiscovery()
        active = true
        setState("Synchro : recherche du maître…")
        log("rôle : Captation-synchro (esclave iOS), recherche du maître (service \(Self.serviceId))")
        timer = Timer.scheduledTimer(withTimeInterval: 5, repeats: true) { [weak self] _ in Task { @MainActor in self?.tick() } }
    }

    /// Toutes les 5 s : sans maître, on (re)demande la connexion ; avec maître, batterie et capteurs toutes les 15 s.
    private func tick() {
        ticks += 1
        if master == nil { connectIfNeeded() } else if ticks % 3 == 0 { periodic() }
    }

    private func connectIfNeeded() {
        guard master == nil, let d = discoverer, let target = visible.first else { return }
        guard Date().timeIntervalSince(lastRequestAt) >= 5 else { return }
        if attempts >= 4 {
            // 4 demandes sans réponse : on repart de zéro (nouvelle recherche Nearby).
            log("connexion sans réponse après \(attempts) essais : redémarrage de la recherche")
            attempts = 0; visible.removeAll()
            d.stopDiscovery(); d.startDiscovery()
            setState("Synchro : recherche du maître…")
            return
        }
        lastRequestAt = Date(); attempts += 1
        masterName = target.value
        d.requestConnection(to: target.key, using: name.data(using: .utf8) ?? Data())
        setState("Synchro : connexion à \(target.value)… (essai \(attempts))")
        if attempts > 1 { log("nouvelle demande de connexion (essai \(attempts)) à \(target.value)") }
    }

    func stop() {
        timer?.invalidate(); timer = nil
        discoverer?.stopDiscovery()
        discoverer = nil; manager = nil; master = nil; visible.removeAll(); attempts = 0
        active = false; masterName = nil
        setState("Synchro : arrêtée")
        log("synchro arrêtée")
    }

    /// Batterie et capteurs renvoyés régulièrement au maître.
    private func periodic() {
        guard master != nil else { return }
        sendSensors()
        send(["type": "status", "capture": capture, "tSlaveNs": MonoClock.nowNs(), "timeBaseId": timeBaseId], order: ["type", "capture", "tSlaveNs", "timeBaseId"])
    }

    /// Appelé par l'interface quand la captation locale démarre ou s'arrête.
    func captureChanged(running: Bool) {
        capture = running ? "CAPTURING" : (capture == "IDLE" ? "IDLE" : "STOPPED")
        sensors = Self.sensorList(capturing: running)
        if master != nil { periodic() }
    }

    // MARK: - DiscovererDelegate

    nonisolated func discoverer(_ discoverer: Discoverer, didFind endpointID: EndpointID, with context: Data) {
        Task { @MainActor in self.found(endpointID, context) }
    }

    private func found(_ endpointID: EndpointID, _ context: Data) {
        let n = String(data: context, encoding: .utf8) ?? endpointID
        log("maître trouvé : \(n)")
        visible[endpointID] = n
        lastRequestAt = Date.distantPast
        connectIfNeeded()
    }

    nonisolated func discoverer(_ discoverer: Discoverer, didLose endpointID: EndpointID) {
        Task { @MainActor in self.visible.removeValue(forKey: endpointID); self.log("maître hors de portée : \(endpointID)") }
    }

    // MARK: - ConnectionManagerDelegate

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive verificationCode: String,
                           from endpointID: EndpointID, verificationHandler: @escaping (Bool) -> Void) {
        verificationHandler(true) // comme l'esclave Android : acceptation automatique
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive data: Data,
                           withID payloadID: PayloadID, from endpointID: EndpointID) {
        let tRx = MonoClock.nowNs()
        Task { @MainActor in
            guard let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any], let type = obj["type"] as? String else { return }
            self.handle(type: type, obj, tRx: tRx)
        }
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive stream: InputStream,
                           withID payloadID: PayloadID, from endpointID: EndpointID, cancellationToken token: CancellationToken) {}

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didStartReceivingResourceWithID payloadID: PayloadID,
                           from endpointID: EndpointID, at localURL: URL, withName name: String, cancellationToken token: CancellationToken) {}

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceiveTransferUpdate update: TransferUpdate,
                           from endpointID: EndpointID, forPayload payloadID: PayloadID) {}

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didChangeTo state: ConnectionState, for endpointID: EndpointID) {
        Task { @MainActor in self.changed(state, endpointID) }
    }

    private func changed(_ state: ConnectionState, _ endpointID: EndpointID) {
        switch state {
        case .connected:
            master = endpointID
            attempts = 0
            discoverer?.stopDiscovery()
            setState("Synchro : connecté au maître\(masterName.map { " « \($0) »" } ?? "")")
            log("connexion : connecté")
            send(["type": "hello", "deviceId": deviceId, "name": name, "role": "CAPTATION_ESCLAVE", "timeBaseId": timeBaseId],
                 order: ["type", "deviceId", "name", "role", "timeBaseId"])
            sendSensors()
            periodic()
        case .disconnected, .rejected:
            log(state == .rejected ? "connexion refusée" : "connexion perdue")
            if master == endpointID || master == nil {
                master = nil
                setState("Synchro : maître perdu, nouvelle recherche…")
                discoverer?.startDiscovery()
                lastRequestAt = Date.distantPast
            }
        case .connecting:
            setState("Synchro : connexion…")
        @unknown default:
            break
        }
    }

    // MARK: - Messages du maître

    private func handle(type: String, _ m: [String: Any], tRx: Int64) {
        func i64(_ k: String) -> Int64 { (m[k] as? NSNumber)?.int64Value ?? 0 }
        switch type {
        case "ping":
            send(["type": "pong", "seq": i64("seq"), "tMasterTxNs": i64("tMasterTxNs"), "tSlaveRxNs": tRx, "tSlaveTxNs": MonoClock.nowNs()],
                 order: ["type", "seq", "tMasterTxNs", "tSlaveRxNs", "tSlaveTxNs"])
        case "start":
            captureId = m["captureId"] as? String
            log("maître : démarrer la capture")
            if let e = engine, !e.running { e.start() }
            captureChanged(running: engine?.running ?? false)
        case "stop":
            guard (m["captureId"] as? String) == captureId else { return }
            log("maître : arrêter la capture")
            engine?.stop(); capture = "STOPPED"; captureChanged(running: false)
        case "visit_bind":
            visitId = m["visitId"] as? String
            log("visite liée : \(m["siteName"] as? String ?? m["siteId"] as? String ?? "?") / \(visitId ?? "?")")
        case "visit_end":
            let v = m["visitId"] as? String ?? ""
            log("maître : fin de visite")
            engine?.stop(); capture = "STOPPED"; captureChanged(running: false)
            send(["type": "visit_ended", "visitId": v], order: ["type", "visitId"])
        case "sync_round":
            // Top de synchro du maître : l'iPhone enregistre en continu (WAV gardé) ; la détection en direct n'est pas encore faite sur iOS.
            // Comme l'esclave Android : émission automatique du signal chirp + identifiant à un instant aléatoire de la fenêtre.
            // L'iPhone enregistre en continu (WAV gardé) ; la détection des chirps entendus se fait au bureau.
            // Sécurité (demande du 03/12) : un top reçu alors que la captation ne tourne pas la démarre automatiquement.
            if let e = engine, !e.running {
                log("top reçu sans captation : démarrage automatique de la captation")
                e.start()
                captureChanged(running: e.running)
            }
            let roundId = m["roundId"] as? String ?? ""
            let window = Int(i64("windowMs")), counter = Int(i64("counter"))
            let delayMs = Int.random(in: 1_000...max(1_001, min(10_000, window - 1_500)))
            log("maître : top de synchro, émission du chirp dans \(delayMs) ms (id \(engine?.acousticHex ?? "?"))")
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: UInt64(delayMs) * 1_000_000)
                guard let self else { return }
                let ok = self.engine?.emitChirp(counter: counter, roundId: roundId) ?? false
                self.log(ok ? "chirp émis (montez le volume si le maître ne l'entend pas)" : "chirp NON émis : \(self.engine?.lastError ?? "moteur absent")")
                self.send(["type": "sync_result", "roundId": roundId, "emitterHex": self.engine?.acousticHex ?? "0000", "heard": [Any](),
                           "timeBaseId": self.timeBaseId], order: ["type", "roundId", "emitterHex", "heard", "timeBaseId"])
            }
        case "clock_info":
            let off = Double(i64("offsetNs")) / 1e6, unc = Double(i64("uncertaintyNs")) / 1e6
            log(String(format: "horloge : décalage %.1f ms ± %.1f", off, unc))
        default:
            break
        }
    }

    private func sendSensors() {
        let list = Self.sensorList(capturing: capture == "CAPTURING")
        sensors = list
        send(["type": "sensors", "list": list], order: ["type", "list"])
    }

    /// Mêmes catégories que `SensorInventory.KINDS` (Android), plus la batterie (le maître affiche chaque ligne).
    static func sensorList(capturing: Bool) -> [[String: Any]] {
        let mm = CMMotionManager()
        let lidar = ARWorldTrackingConfiguration.supportsSceneReconstruction(.mesh)
        let level = UIDevice.current.batteryLevel
        let battery = level < 0 ? "inconnue" : "\(Int(level * 100)) %" + (UIDevice.current.batteryState == .charging ? " (en charge)" : "")
        func s(_ kind: String, _ label: String, _ present: Bool, _ active: Bool, _ detail: String?) -> [String: Any] {
            var d: [String: Any] = ["kind": kind, "label": label, "present": present, "active": present && active]
            if let detail { d["detail"] = detail }
            return d
        }
        return [
            s("MICRO", "Micro", true, capturing, "WAV 48 kHz continu"),
            s("ACCEL", "Accéléromètre", mm.isAccelerometerAvailable, capturing, "CoreMotion 100 Hz"),
            s("GYRO", "Gyroscope", mm.isGyroAvailable, capturing, "CoreMotion 100 Hz"),
            s("MAGNETO", "Magnétomètre", mm.isMagnetometerAvailable, capturing, "CoreMotion 50 Hz"),
            s("BARO", "Baromètre", CMAltimeter.isRelativeAltitudeAvailable(), false, "présent, non enregistré"),
            s("DEPTH", "Profondeur (LiDAR)", lidar, false, lidar ? "LiDAR présent, non enregistré dans cette version" : nil),
            s("BATTERY", "Batterie", true, true, battery),
        ]
    }

    // MARK: - Envoi / journal

    /// JSON avec `type` en premier (discriminant kotlinx.serialization), les autres clés dans l'ordre donné.
    private func send(_ fields: [String: Any], order: [String]) {
        guard let to = master, let m = manager else { return }
        var parts: [String] = []
        for k in order {
            guard let v = fields[k], let key = try? JSONSerialization.data(withJSONObject: k, options: .fragmentsAllowed),
                  let val = try? JSONSerialization.data(withJSONObject: v, options: [.fragmentsAllowed, .withoutEscapingSlashes]) else { continue }
            parts.append(String(decoding: key, as: UTF8.self) + ":" + String(decoding: val, as: UTF8.self))
        }
        let data = Data(("{" + parts.joined(separator: ",") + "}").utf8)
        _ = m.send(data, to: [to])
    }

    private func setState(_ s: String) { stateText = s }

    private func log(_ s: String) {
        let line = Self.clock.string(from: Date()) + " · " + s
        journal.insert(line, at: 0)
        if journal.count > 200 { journal.removeLast(journal.count - 200) }
        engine?.writeSyncLog(s)
        persist(line)
    }

    /// Journal de synchro conservé même sans captation (Documents/LumiSite/journal_synchro.txt, joint aux exports) :
    /// le 03/12, l'échec de connexion n'avait laissé aucune trace exploitable.
    private func persist(_ line: String) {
        let dir = CaptureEngine.rootDir
        let url = dir.appendingPathComponent("journal_synchro.txt")
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let data = Data((Self.day.string(from: Date()) + " " + line + "\n").utf8)
        if let size = (try? FileManager.default.attributesOfItem(atPath: url.path)[.size] as? NSNumber)?.intValue, size > 400_000 {
            try? FileManager.default.removeItem(at: url)
        }
        if let h = try? FileHandle(forWritingTo: url) {
            _ = try? h.seekToEnd()
            try? h.write(contentsOf: data)
            try? h.close()
        } else {
            try? data.write(to: url)
        }
    }

    private static let day: DateFormatter = { let f = DateFormatter(); f.dateFormat = "yyyy-MM-dd"; return f }()

    private static let clock: DateFormatter = { let f = DateFormatter(); f.dateFormat = "HH:mm:ss"; return f }()
}
