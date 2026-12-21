import ARKit
import CoreMotion
import CryptoKit
import Foundation
import LumiSiteCore
import NearbyConnections
import UIKit

/// Esclave « Captation-synchro » sur Nearby Connections, même protocole que l'esclave Android
/// (`core/.../sync/SyncMesh.kt`, `MeshMsg` en JSON avec le discriminant `type`, service `app.lumisite.synchro`, P2P_STAR).
/// Le maître Android voit l'iPhone / l'iPad dans sa liste d'appareils, avec ses capteurs, sa batterie et l'horloge alignée (ping / pong).
/// Entre Android et iOS, Nearby exige que les appareils soient sur le même réseau Wi-Fi (ou le partage de connexion du maître).
///
/// Les décisions du protocole (quoi répondre, quoi faire) sont dans `SlaveProtocol` (Core, testé sans réseau) ;
/// cette classe exécute les effets : Nearby, captation, tour acoustique, envoi du WAV, archive `Synchro/`.
@MainActor
final class NearbySlave: NSObject, ObservableObject, DiscovererDelegate, ConnectionManagerDelegate {
    static let serviceId = "app.lumisite.synchro"

    @Published var stateText = "Synchro : arrêtée"
    @Published var masterName: String?
    @Published var journal: [String] = []
    @Published var sensors: [[String: Any]] = []
    @Published var active = false
    /// Dernier top de synchro (chirps entendus), média envoyé au maître, archive sur disque : lignes de l'écran Synchro.
    @Published var roundText = "Aucun top reçu"
    @Published var mediaText = "Aucun média envoyé"
    @Published var archiveText = "Archive : aucune"
    @Published var roundBusy = false
    /// État de capture vu du maître (IDLE / CAPTURING / STOPPED, en clair) et instant (ns, horloge monotone) du dernier ping reçu : lignes de l'écran Synchro.
    @Published private(set) var captureLabel = CaptureState.idle.label
    @Published private(set) var lastPingNs: Int64 = 0

    let deviceId: String
    let name: String
    var timeBaseId: String { proto.timeBaseId }
    weak var engine: CaptureEngine?  // accès sur le fil principal uniquement

    private var proto: SlaveProtocol
    private var manager: ConnectionManager?
    private var discoverer: Discoverer?
    private var master: EndpointID?
    /// Maîtres visibles (identifiant Nearby → nom). Terrain 03/12 : l'iPhone voyait le maître mais ne s'y connectait pas,
    /// et rien ne relançait la demande. On redemande la connexion toutes les 5 s tant qu'un maître est visible.
    private var visible: [EndpointID: String] = [:]
    private var lastRequestAt = Date.distantPast
    private var attempts = 0
    private var ticks = 0
    private var timer: Timer?

    private var archive: SynchroArchive?
    private var archiveLines = 0
    /// Capture demandée par le maître : seul son WAV est envoyé (une captation lancée à la main reste sur l'appareil).
    private var masterCapture = false
    private var preparing = 0
    private var outgoing: Set<PayloadID> = []
    private var visitEnding: String?

    /// Mode `-uitest` : un maître scripté (`ScriptedMaster`) joue le rôle du maître ; les messages sortants sont gardés ici.
    private(set) var simulated = false
    private(set) var sentLog: [Data] = []
    @Published private(set) var sentTypes: [String] = []

    init(deviceId: String, name: String, timeBaseId: String) {
        self.deviceId = deviceId; self.name = name
        proto = SlaveProtocol(deviceId: deviceId, name: name, timeBaseId: timeBaseId)
        super.init()
        UIDevice.current.isBatteryMonitoringEnabled = true
        sensors = Self.sensorList(capturing: false)
    }

    private var linked: Bool { master != nil || simulated }
    private var hex: String { String(format: "%04X", IdFrame.idOf(deviceId)) }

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
        openArchive()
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
        active = false; masterName = nil; lastPingNs = 0
        setState("Synchro : arrêtée")
        log("synchro arrêtée")
        archive?.markStopped(); archive?.close(); archive = nil
        updateArchiveText(closed: true)
    }

    /// Batterie et capteurs renvoyés régulièrement au maître.
    private func periodic() {
        guard linked else { return }
        sendSensors()
        sendData(proto.status(nowNs: MonoClock.nowNs()))
        let level = UIDevice.current.batteryLevel
        if level >= 0 { archive?.appendSensor(tMonoNs: MonoClock.nowNs(), capteur: "BATTERY", x: Double(level * 100)) }
    }

    /// Appelé par l'interface quand la captation locale démarre ou s'arrête.
    func captureChanged(running: Bool) {
        proto.captureChanged(running: running)
        captureLabel = (CaptureState(rawValue: proto.capture) ?? .idle).label
        sensors = Self.sensorList(capturing: running)
        if linked { periodic() }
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
        Task { @MainActor in self.receive(data, tRxNs: tRx) }
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive stream: InputStream,
                           withID payloadID: PayloadID, from endpointID: EndpointID, cancellationToken token: CancellationToken) {}

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didStartReceivingResourceWithID payloadID: PayloadID,
                           from endpointID: EndpointID, at localURL: URL, withName name: String, cancellationToken token: CancellationToken) {}

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceiveTransferUpdate update: TransferUpdate,
                           from endpointID: EndpointID, forPayload payloadID: PayloadID) {
        Task { @MainActor in
            switch update {
            case .success: self.transferDone(payloadID, ok: true)
            case .failure, .canceled: self.transferDone(payloadID, ok: false)
            case .progress(let p):
                if self.outgoing.contains(payloadID) { self.mediaText = String(format: "Média : envoi en cours, %.0f %%", p.fractionCompleted * 100) }
            }
        }
    }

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
            if let n = masterName { archive?.setMasterName(n) }
            sendData(proto.hello())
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

    /// Point d'entrée unique d'un message du maître (Nearby ou maître scripté de la CI).
    func receive(_ data: Data, tRxNs: Int64) {
        guard let m = MeshWire.decode(data) else { return }
        if m.type == "ping" { lastPingNs = tRxNs }
        let effects = proto.handle(type: m.type, m.fields, tRxNs: tRxNs, nowNs: { MonoClock.nowNs() })
        captureLabel = (CaptureState(rawValue: proto.capture) ?? .idle).label
        execute(effects)
    }

    private func execute(_ effects: [SlaveEffect]) {
        for e in effects {
            switch e {
            case .send(let d): sendData(d)
            case .journal(let s): log(s)
            case .startCapture:
                masterCapture = true
                if simulated { captureChanged(running: true) }
                else if let en = engine, !en.running { en.start(); captureChanged(running: en.running) }
            case .stopCapture:
                stopLocalCapture()
            case .bind(let site, let visit, _):
                archive?.bind(siteId: site, visitId: visit)
            case .endVisit(let visit):
                visitEnding = visit
                stopLocalCapture()
                acknowledgeFinishedVisit()
                // Garde-fou : si un envoi ne se termine jamais, le maître est tout de même prévenu (audio conservé ici).
                Task { @MainActor [weak self] in
                    try? await Task.sleep(nanoseconds: 180 * 1_000_000_000)
                    guard let self, self.visitEnding == visit else { return }
                    self.log("fin de visite : envoi non terminé après 3 min, audio conservé sur cet appareil")
                    self.preparing = 0; self.outgoing.removeAll()
                    self.acknowledgeFinishedVisit()
                }
            case .round(let id, let windowMs, let counter):
                runRound(id, windowMs, counter)
            case .clockInfo(let off, let unc, let tb):
                archive?.setClockOffset(offsetNs: off, uncertaintyNs: unc, timeBaseId: tb)
            }
        }
    }

    private func stopLocalCapture() {
        if simulated {
            captureChanged(running: false)
            if masterCapture { sendSimulatedMedia() }
        } else if let en = engine, en.running {
            en.stop()   // captureFinished(...) est appelé par le moteur avec le WAV
        } else {
            captureChanged(running: false)
        }
    }

    // MARK: - Top de synchro (tour acoustique)

    private var roundDriver: RoundDriver? {
        if simulated { return SyntheticRoundDriver(ownId: IdFrame.idOf(deviceId)) }
        return engine.map { MicRoundDriver(engine: $0) }
    }

    private func runRound(_ roundId: String, _ windowMs: Int, _ counter: Int) {
        guard !roundBusy else { log("top \(roundId) ignoré : un tour est déjà en cours"); return }
        // Sécurité (demande du 03/12) : un top reçu alors que la captation ne tourne pas la démarre automatiquement.
        if !simulated, let e = engine, !e.running {
            log("top reçu sans captation : démarrage automatique de la captation")
            masterCapture = true
            e.start()
            captureChanged(running: e.running)
        }
        let delay = SlaveProtocol.emitDelayMs(windowMs: windowMs, random: Int.random(in: 0..<1_000_000))
        roundBusy = true
        roundText = "Top reçu : écoute \(windowMs / 1000) s, chirp dans \(delay) ms…"
        log("top de synchro reçu : écoute \(windowMs / 1000) s et émission du chirp dans \(delay) ms (id \(hex))")
        let tb = timeBaseId, ownHex = hex
        Task { @MainActor [weak self] in
            guard let self else { return }
            var result: Data
            var summary: String
            do {
                guard let driver = self.roundDriver else { throw RoundError(text: "moteur de captation absent") }
                let rec = try await driver.run(roundId: roundId, windowMs: windowMs, emitAfterMs: delay, counter: counter)
                let template = Chirp.generate(rate: rec.rate)
                // La détection (corrélation sur toute la fenêtre) est lourde : hors du fil principal.
                let heard: [HeardChirp] = await Task.detached(priority: .userInitiated) {
                    heardChirps(from: MultiChirp.detectAll(rec.samples, template: template, rate: rec.rate), startNs: rec.startNs, rate: rec.rate)
                }.value
                result = MeshWire.syncResult(roundId: roundId, emitterHex: ownHex, heard: heard, timeBaseId: tb)
                summary = "\(heard.count) chirp(s) entendu(s)" + (heard.isEmpty ? "" : " (" + heard.map { "\($0.emitterHex)#\($0.counter)" }.joined(separator: ", ") + ")")
            } catch {
                result = MeshWire.syncResult(roundId: roundId, emitterHex: ownHex, heard: [], timeBaseId: tb, error: error.localizedDescription)
                summary = "échec : \(error.localizedDescription)"
            }
            self.sendData(result)
            self.roundBusy = false
            self.roundText = "Dernier top : " + summary
            self.log("top : \(summary), résultat envoyé au maître")
        }
    }

    // MARK: - Média : WAV de la captation envoyé au maître (charge utile FILE)

    /// Appelé par le moteur à l'arrêt de la captation, avec le WAV continu et ses instants (horloge monotone de l'appareil).
    func captureFinished(wav: URL, tStartNs: Int64, tEndNs: Int64) {
        guard masterCapture else { return }
        masterCapture = false
        send(file: wav, tStartNs: tStartNs, tEndNs: tEndNs)
    }

    private func send(file: URL, tStartNs: Int64, tEndNs: Int64) {
        guard linked else {
            log("audio conservé sur cet appareil : maître absent")
            mediaText = "Média : conservé sur l'appareil (maître absent)"
            acknowledgeFinishedVisit()
            return
        }
        preparing += 1
        mediaText = "Média : préparation de l'envoi…"
        Task { @MainActor [weak self] in
            // Taille et SHA-256 par blocs, hors du fil principal : un WAV de 48 kHz pèse environ 5,8 Mo par minute.
            let info = await Task.detached(priority: .utility) { Self.fileInfo(file) }.value
            self?.mediaReady(file, tStartNs, tEndNs, info)
        }
    }

    nonisolated static func fileInfo(_ url: URL) -> (size: Int64, sha: String)? {
        guard let fh = try? FileHandle(forReadingFrom: url) else { return nil }
        defer { try? fh.close() }
        var h = SHA256()
        var size: Int64 = 0
        while let chunk = try? fh.read(upToCount: 1 << 16), !chunk.isEmpty { h.update(data: chunk); size += Int64(chunk.count) }
        return (size, h.finalize().map { String(format: "%02x", $0) }.joined())
    }

    private func mediaReady(_ url: URL, _ tStart: Int64, _ tEnd: Int64, _ info: (size: Int64, sha: String)?) {
        preparing -= 1
        guard let info, info.size > 44 else {
            log("aucun audio enregistré")
            mediaText = "Média : aucun audio à envoyer"
            acknowledgeFinishedVisit()
            return
        }
        guard linked else {
            log("audio conservé sur cet appareil : maître perdu pendant la préparation")
            mediaText = "Média : conservé sur l'appareil"
            acknowledgeFinishedVisit()
            return
        }
        // Le message `media` part avant le fichier : le maître retrouve la charge utile par son identifiant.
        let id = PayloadID.unique()
        sendData(MeshWire.media(payloadId: id, name: url.lastPathComponent, tStartNs: tStart, tEndNs: tEnd, bytes: info.size, sha256: info.sha, timeBaseId: timeBaseId))
        outgoing.insert(id)
        mediaText = "Média : envoi de \(url.lastPathComponent) (\(info.size) o)…"
        log("envoi du média : \(url.lastPathComponent) (\(info.size) o)")
        pendingNames[id] = (url.lastPathComponent, info.size)
        if simulated {
            Task { @MainActor [weak self] in
                try? await Task.sleep(nanoseconds: 300_000_000)
                self?.transferDone(id, ok: true)
            }
        } else if let m = manager, let to = master {
            _ = m.sendResource(at: url, withName: url.lastPathComponent, to: [to], id: id) { [weak self] error in
                if error != nil { Task { @MainActor in self?.transferDone(id, ok: false) } }
            }
        } else {
            transferDone(id, ok: false)
        }
    }

    private var pendingNames: [PayloadID: (name: String, size: Int64)] = [:]

    private func transferDone(_ id: PayloadID, ok: Bool) {
        guard outgoing.remove(id) != nil else { return }
        let info = pendingNames.removeValue(forKey: id)
        if ok {
            mediaText = "Média envoyé : \(info?.name ?? "audio") (\(info?.size ?? 0) o)"
            log("média envoyé : \(info?.name ?? "audio")")
        } else {
            mediaText = "Média : envoi impossible, audio conservé sur l'appareil"
            log("envoi impossible : audio conservé sur cet appareil")
        }
        acknowledgeFinishedVisit()
    }

    /// `visit_ended` n'est envoyé qu'une fois la captation arrêtée et tous les fichiers envoyés (ou abandonnés).
    private func acknowledgeFinishedVisit() {
        guard let v = visitEnding, preparing == 0, outgoing.isEmpty, !(engine?.running ?? false) else { return }
        visitEnding = nil
        sendData(MeshWire.visitEnded(v))
        log("fin de visite confirmée au maître")
    }

    // MARK: - Maître scripté (CI, argument -uitest)

    /// Démarre une synchro simulée : aucun matériel, les messages du maître viennent de `ScriptedMaster`.
    func beginSimulation() {
        guard !simulated else { return }
        simulated = true
        sentLog = []; sentTypes = []
        active = true
        openArchive()
        setState("Synchro : connecté au maître « Maître simulé (CI) »")
        masterName = "Maître simulé (CI)"
        log("synchro simulée : maître scripté (mode test)")
        sendData(proto.hello())
    }

    private func sendSimulatedMedia() {
        masterCapture = false
        let dir = archive?.dir ?? FileManager.default.temporaryDirectory
        let url = dir.appendingPathComponent("capture_cap-test.wav")
        let tone = (0..<48_000).map { Float(0.3 * sin(2 * Double.pi * 440 * Double($0) / 48_000)) }
        try? CaptureEngine.wav(tone).write(to: url)
        let t = MonoClock.nowNs()
        send(file: url, tStartNs: t - 1_000_000_000, tEndNs: t)
    }

    // MARK: - Capteurs, envoi, journal

    private func sendSensors() {
        let list = Self.sensorList(capturing: proto.capture == "CAPTURING")
        sensors = list
        sendData(MeshWire.encode(["type": "sensors", "list": list], order: ["type", "list"]))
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

    /// Envoi au maître (Nearby), ou mémorisation du message en mode simulé.
    private func sendData(_ data: Data) {
        if simulated { sentLog.append(data); if let t = MeshWire.decode(data)?.type { sentTypes.append(t) }; return }
        guard let to = master, let m = manager else { return }
        _ = m.send(data, to: [to])
    }

    private func setState(_ s: String) { stateText = s }

    private func log(_ s: String) {
        let line = Self.clock.string(from: Date()) + " · " + s
        journal.insert(line, at: 0)
        if journal.count > 200 { journal.removeLast(journal.count - 200) }
        engine?.writeSyncLog(s)
        persist(line)
        if let a = archive { a.appendJournal(appareil: "local", quoi: s, tMonoNs: MonoClock.nowNs(), utcMs: Int64(Date().timeIntervalSince1970 * 1000)); archiveLines += 1 }
        updateArchiveText(closed: false)
    }

    // MARK: - Archive durable (Documents/Synchro/<horodatage>-<appareil>)

    /// Hors de `Documents/LumiSite` : ce dossier-là est la liste des visites enregistrées.
    static var archiveRoot: URL { CaptureEngine.rootDir.deletingLastPathComponent().appendingPathComponent("Synchro", isDirectory: true) }

    private func openArchive() {
        guard archive == nil else { return }
        let now = Int64(Date().timeIntervalSince1970 * 1000)
        // Reprise après plantage ou mise en veille : même dossier tant qu'il n'est pas marqué arrêté (moins de 12 h).
        if !simulated, let d = SynchroArchive.resumableDirs(root: Self.archiveRoot, nowUtcMs: now).first, let a = SynchroArchive.open(dir: d) {
            archive = a
        } else {
            let stamp = Self.stampFormatter.string(from: Date())
            let dir = Self.archiveRoot.appendingPathComponent("\(simulated ? "test-" : "")\(stamp)-\(deviceId)", isDirectory: true)
            archive = try? SynchroArchive.create(dir: dir, header: SynchroHeader(
                role: SynchroHeader.roleEsclave, startedUtcMs: now, deviceName: name, deviceId: deviceId, timeBaseId: timeBaseId))
        }
        archiveLines = archive?.journalLines().count ?? 0
        updateArchiveText(closed: false)
    }

    private func updateArchiveText(closed: Bool) {
        guard let dir = archive?.dir else { if closed { archiveText = archiveText.replacingOccurrences(of: "ouverte", with: "fermée") }; return }
        let n = archiveLines
        archiveText = "Archive ouverte : Synchro/\(dir.lastPathComponent) · \(n) ligne(s) de journal"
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

    private static let stampFormatter: DateFormatter = {
        let f = DateFormatter(); f.dateFormat = "yyyyMMdd-HHmmss"; f.locale = Locale(identifier: "en_US_POSIX"); return f
    }()
}
