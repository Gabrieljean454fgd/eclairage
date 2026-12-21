import CryptoKit
import Foundation
import LumiSiteCore
import NearbyConnections
import UIKit

/// Maître « Saisie » de la synchro (niveau A) sur Nearby Connections : même protocole que le maître Android
/// (`MasterMesh` du Core, service `app.lumisite.synchro`, P2P_STAR). L'appareil annonce le service, accepte les esclaves
/// (Pixel, Xiaomi, autre iPhone / iPad), les ping toutes les 5 s pour aligner les horloges, pilote la capture et les tops de synchro,
/// et range les médias reçus dans l'archive `Documents/Synchro/<horodatage>-<appareil>/media/`.
///
/// Non fait à ce niveau : le partage du site et des cibles (niveau B), le lien avec la visite ouverte du relevé (`visit_bind` / `visit_end`),
/// l'enregistrement audio continu du maître lui-même (seul le micro des tops est utilisé).
/// Mode `-uitest` : un esclave simulé (« Esclave simulé (CI) ») remplace le réseau ; il répond par le même chemin que Nearby (`receive`).
@MainActor
final class NearbyMaster: NSObject, ObservableObject, AdvertiserDelegate, ConnectionManagerDelegate {
    /// Fenêtre d'écoute d'un top (AudioSync.WINDOW_MS d'Android).
    static let windowMs = 12_000

    @Published private(set) var active = false
    @Published private(set) var peers: [Peer] = []
    @Published private(set) var summary = MasterMesh.Summary(connected: 0, synced: 0, capturing: 0, lost: 0)
    @Published private(set) var journal: [String] = []
    @Published private(set) var radio = ""
    @Published private(set) var roundText: String?
    @Published private(set) var roundBusy = false
    @Published private(set) var capturing = false
    @Published private(set) var archiveText = "Archive : aucune"
    /// Médias reçus (un texte par fichier) et messages envoyés (mode test seulement).
    @Published private(set) var mediaLines: [String] = []
    @Published private(set) var sentTypes: [String] = []

    let deviceId: String
    let name: String
    weak var engine: CaptureEngine?
    private let slave: NearbySlave

    private var mesh: MasterMesh?
    private var manager: ConnectionManager?
    private var advertiser: Advertiser?
    private var timer: Timer?
    private var timeBaseId = ""
    private var clockSent: [String: Int64] = [:]
    private var archive: SynchroArchive?
    private var archiveLines = 0
    private var restoreSlave = false
    private(set) var simulated = false

    private struct Announced { var name: String; var bytes: Int64; var sha: String; var tStart: Int64; var tEnd: Int64; var timeBase: String }
    private var announced: [Int64: Announced] = [:]
    private var receiving: [PayloadID: (url: URL, name: String, endpoint: String)] = [:]
    private var lastOwnHeard: [HeardChirp] = []

    init(deviceId: String, name: String, slave: NearbySlave) {
        self.deviceId = deviceId; self.name = name; self.slave = slave
        super.init()
    }

    private var hex: String { String(format: "%04X", IdFrame.idOf(deviceId)) }

    // MARK: - Démarrage et arrêt

    func start() {
        guard !active else { return }
        simulated = UITestMode.on
        restoreSlave = slave.active && !slave.simulated
        if slave.active { slave.stop() }   // une seule connexion Nearby à la fois : l'esclave attend le maître
        mesh = MasterMesh(deviceId: deviceId)
        timeBaseId = "tb-" + UUID().uuidString.prefix(8).lowercased()
        clockSent = [:]; announced = [:]; receiving = [:]; mediaLines = []; sentTypes = []; roundText = nil; journal = []
        active = true
        openArchive()
        log("local", "rôle : Saisie (maître)")
        if simulated {
            radio = "Esclave simulé (mode test)"
            injectSimulatedSlave()
        } else {
            let m = ConnectionManager(serviceID: NearbySlave.serviceId, strategy: .star)
            m.delegate = self
            let a = Advertiser(connectionManager: m)
            a.delegate = self
            manager = m; advertiser = a
            radio = "Démarrage…"
            a.startAdvertising(using: name.data(using: .utf8) ?? Data()) { [weak self] error in
                Task { @MainActor in
                    guard let self else { return }
                    self.radio = error.map { "Annonce impossible : \($0.localizedDescription)" } ?? "Recherche d'esclaves (annonce active)"
                    self.log("local", "radio : " + self.radio)
                }
            }
        }
        timer = Timer.scheduledTimer(withTimeInterval: Double(MasterMesh.pingPeriodNs) / 1e9, repeats: true) { [weak self] _ in
            Task { @MainActor in self?.tick() }
        }
        // Comme Android (retour terrain 22/11) : la capture démarre par défaut dès que le maître tourne ; elle peut être arrêtée.
        startCapture()
        publish()
    }

    func stop() {
        guard active else { return }
        timer?.invalidate(); timer = nil
        if let m = manager { for p in mesh?.peerList ?? [] where p.transport { m.disconnect(from: p.endpointId) } }
        advertiser?.stopAdvertising(); advertiser = nil; manager = nil
        log("local", "synchro arrêtée")
        archive?.markStopped(); archive?.close(); archive = nil
        archiveText = archiveText.replacingOccurrences(of: "ouverte", with: "fermée")
        mesh = nil; active = false; capturing = false; roundBusy = false
        peers = []; summary = MasterMesh.Summary(connected: 0, synced: 0, capturing: 0, lost: 0)
        radio = ""
        simulated = false
        // Sans choix contraire, l'appareil redevient esclave en attente d'un maître (comme au lancement de l'application).
        if restoreSlave && !UITestMode.on { slave.start() }
        restoreSlave = false
    }

    private func now() -> Int64 { MonoClock.nowNs() }

    /// Toutes les 5 s : pings, pairs silencieux marqués perdus, horloge communiquée aux esclaves, archive vidée sur disque.
    private func tick() {
        guard let mesh else { return }
        let t = now()
        for (id, d) in mesh.pings(tNs: t) { send(id, d) }
        logs(mesh.tick(t))
        for p in mesh.peerList {
            guard let off = p.offsetNs, clockSent[p.endpointId] != off else { continue }
            send(p.endpointId, MeshWire.clockInfo(offsetNs: off, uncertaintyNs: p.uncertaintyNs ?? 0, timeBaseId: p.timeBaseId))
            clockSent[p.endpointId] = off
        }
        archive?.flush()
        publish()
    }

    private func publish() {
        guard let mesh else { return }
        peers = mesh.peerList
        summary = mesh.summary()
        capturing = mesh.captureId != nil
    }

    // MARK: - Capture et top de synchro

    func startCapture() {
        guard let mesh, mesh.captureId == nil else { return }
        let id = "cap-" + UUID().uuidString.prefix(8).lowercased()
        let sends = mesh.start(captureId: id, tNs: now())
        for (to, d) in sends { send(to, d) }
        log("local", "capture \(id) démarrée sur \(sends.count) esclave(s)")
        publish()
    }

    func stopCapture() {
        guard let mesh else { return }
        let sends = mesh.stop(tNs: now())
        for (to, d) in sends { send(to, d) }
        log("local", "capture arrêtée sur \(sends.count) esclave(s)")
        publish()
    }

    private var counter: Int {
        get { UserDefaults.standard.integer(forKey: "lumisite_sync_counter") }
        set { UserDefaults.standard.set(newValue, forKey: "lumisite_sync_counter") }
    }

    /// Lance un top : chaque esclave écoute `windowMs` et émet son chirp ; le maître fait de même, puis le calcul BeepBeep se fait par esclave.
    func masterRound() async {
        guard let mesh, !roundBusy else { return }
        if mesh.captureId == nil {
            log("local", "top lancé sans capture : captures démarrées automatiquement")
            startCapture()
        }
        let window = simulated ? 9_000 : Self.windowMs
        let c = (counter + 1) & 0xFF
        counter = c
        let roundId = "top-" + UUID().uuidString.prefix(8).lowercased()
        let (l, sends) = mesh.syncRound(roundId: roundId, counter: c, windowMs: window, tNs: now())
        logs(l)
        for (to, d) in sends { send(to, d) }
        roundBusy = true
        roundText = "Top en cours : écoute \(window / 1000) s, chaque téléphone émet son chirp…"
        // Mode test : instants fixes (le chirp de l'esclave simulé est à 6 s), sans risque de chevauchement.
        let delay = simulated ? 2_000 : SlaveProtocol.emitDelayMs(windowMs: window, random: Int.random(in: 0..<1_000_000))
        do {
            guard let driver = roundDriver else { throw RoundError(text: "moteur de captation absent") }
            let rec = try await driver.run(roundId: roundId, windowMs: window, emitAfterMs: delay, counter: c)
            let template = Chirp.generate(rate: rec.rate)
            let heard: [HeardChirp] = await Task.detached(priority: .userInitiated) {
                heardChirps(from: MultiChirp.detectAll(rec.samples, template: template, rate: rec.rate), startNs: rec.startNs, rate: rec.rate)
            }.value
            lastOwnHeard = heard
            if let mesh = self.mesh { logs(mesh.onOwnRound(roundId: roundId, masterHex: hex, heard: heard, tNs: now())) }
            roundText = "Maître : \(heard.count) chirp(s) identifié(s). Résultat par téléphone ci-dessous."
        } catch {
            log("local", "top : échec audio du maître (\(error.localizedDescription))")
            roundText = "Échec audio : \(error.localizedDescription)"
        }
        roundBusy = false
        publish()
    }

    private var roundDriver: RoundDriver? {
        if simulated { return SyntheticRoundDriver(ownId: IdFrame.idOf(deviceId), others: [(IdFrame.idOf(Self.simDeviceId), 6_000)]) }
        return engine.map { MicRoundDriver(engine: $0) }
    }

    // MARK: - AdvertiserDelegate

    nonisolated func advertiser(_ advertiser: Advertiser, didReceiveConnectionRequestFrom endpointID: EndpointID,
                                with context: Data, connectionRequestHandler: @escaping (Bool) -> Void) {
        connectionRequestHandler(true)   // comme Android : tout esclave qui se présente est accepté
        let n = String(data: context, encoding: .utf8) ?? endpointID
        let t = MonoClock.nowNs()
        Task { @MainActor in
            guard let mesh = self.mesh else { return }
            self.logs(mesh.onConnecting(endpointID, name: n, tNs: t))
            self.publish()
        }
    }

    // MARK: - ConnectionManagerDelegate

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive verificationCode: String,
                                       from endpointID: EndpointID, verificationHandler: @escaping (Bool) -> Void) {
        verificationHandler(true)
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive data: Data,
                                       withID payloadID: PayloadID, from endpointID: EndpointID) {
        let tRx = MonoClock.nowNs()
        Task { @MainActor in self.receive(endpointID, data, tRxNs: tRx) }
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceive stream: InputStream,
                                       withID payloadID: PayloadID, from endpointID: EndpointID, cancellationToken token: CancellationToken) {}

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didStartReceivingResourceWithID payloadID: PayloadID,
                                       from endpointID: EndpointID, at localURL: URL, withName name: String,
                                       cancellationToken token: CancellationToken) {
        Task { @MainActor in self.receiving[payloadID] = (localURL, name, endpointID) }
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didReceiveTransferUpdate update: TransferUpdate,
                                       from endpointID: EndpointID, forPayload payloadID: PayloadID) {
        Task { @MainActor in
            switch update {
            case .success: self.fileArrived(payloadID, ok: true)
            case .failure, .canceled: self.fileArrived(payloadID, ok: false)
            case .progress: break
            }
        }
    }

    nonisolated func connectionManager(_ connectionManager: ConnectionManager, didChangeTo state: ConnectionState, for endpointID: EndpointID) {
        let t = MonoClock.nowNs()
        Task { @MainActor in self.changed(state, endpointID, t) }
    }

    private func changed(_ state: ConnectionState, _ id: String, _ t: Int64) {
        guard let mesh else { return }
        switch state {
        case .connected:
            logs(mesh.onConnected(id, tNs: t))
            send(id, mesh.hello(name: name, timeBaseId: timeBaseId))
            for (to, d) in mesh.pings(tNs: t) where to == id { send(to, d) }   // premier ping tout de suite : l'alignement n'attend pas 5 s
        case .disconnected, .rejected:
            logs(mesh.onDisconnected(id, tNs: t))
        case .connecting:
            break
        @unknown default:
            break
        }
        publish()
    }

    // MARK: - Messages des esclaves

    /// Point d'entrée unique d'un message d'esclave (Nearby ou esclave simulé de la CI).
    func receive(_ id: String, _ data: Data, tRxNs: Int64) {
        guard let mesh, let m = MeshWire.decode(data) else { return }
        let (l, reply) = mesh.onMessage(id, type: m.type, m.fields, tNs: tRxNs)
        logs(l)
        if let r = reply { send(id, r) }
        switch m.type {
        case "media":
            if let pid = (m.fields["payloadId"] as? NSNumber)?.int64Value {
                announced[pid] = Announced(name: m.fields["name"] as? String ?? "media_\(pid)", bytes: (m.fields["bytes"] as? NSNumber)?.int64Value ?? 0,
                                           sha: m.fields["sha256"] as? String ?? "", tStart: (m.fields["tStartNs"] as? NSNumber)?.int64Value ?? 0,
                                           tEnd: (m.fields["tEndNs"] as? NSNumber)?.int64Value ?? 0, timeBase: m.fields["timeBaseId"] as? String ?? "")
            }
        case "visit_ended":
            log(id, "arrêt de la visite confirmé")
        default: break
        }
        publish()
    }

    /// Un nom fourni par un pair ne sort jamais de `media/` : ni séparateur, ni « .. ».
    nonisolated static func safeName(_ s: String) -> String {
        let t = String(s.map { $0.isASCII && ($0.isLetter || $0.isNumber || $0 == "." || $0 == "_" || $0 == "-") ? $0 : "_" })
        let u = String(t.drop { $0 == "." })
        return u.isEmpty ? "media" : u
    }

    private func fileArrived(_ pid: PayloadID, ok: Bool) {
        guard let r = receiving.removeValue(forKey: pid) else { return }
        let meta = announced.removeValue(forKey: pid)
        guard ok else { log(r.endpoint, "média non reçu (\(meta?.name ?? r.name))"); mediaLines.append("Média non reçu : \(meta?.name ?? r.name)"); return }
        store(url: r.url, endpoint: r.endpoint, fallbackName: r.name, meta: meta)
    }

    /// Copie le fichier reçu dans `media/` de l'archive, vérifie son SHA-256 et écrit l'étiquette `.json` (même format qu'Android).
    private func store(url: URL, endpoint: String, fallbackName: String, meta: Announced?) {
        guard let dir = archive?.dir.appendingPathComponent("media", isDirectory: true) else { return }
        try? FileManager.default.createDirectory(at: dir, withIntermediateDirectories: true)
        let target = dir.appendingPathComponent(Self.safeName("\(endpoint)_\(meta?.name ?? fallbackName)"))
        try? FileManager.default.removeItem(at: target)
        do { try FileManager.default.copyItem(at: url, to: target) } catch {
            log(endpoint, "média illisible : \(error.localizedDescription)")
            mediaLines.append("Média illisible : \(meta?.name ?? fallbackName)")
            return
        }
        let peer = mesh?.peers[endpoint]
        let peerName = peer?.name ?? endpoint
        Task { @MainActor [weak self] in
            let info = await Task.detached(priority: .utility) { NearbySlave.fileInfo(target) }.value
            guard let self else { return }
            let size = info?.size ?? 0
            let check = meta.map { $0.sha == info?.sha ? ", SHA-256 vérifié" : ", SHA-256 DIFFÉRENT" } ?? ""
            self.log(endpoint, "média reçu : \(target.lastPathComponent) (\(size) o\(check))")
            self.mediaLines.append("Média reçu de \(peerName) : \(target.lastPathComponent) (\(size) o\(check))")
            if let m = meta {
                let side = "{\"esclave\":\(Self.q(endpoint)),\"nom\":\(Self.q(m.name)),\"t_debut_ns_esclave\":\(m.tStart),\"t_fin_ns_esclave\":\(m.tEnd),"
                    + "\"base_de_temps\":\(Self.q(m.timeBase)),\"decalage_ns\":\(peer?.offsetNs.map(String.init) ?? "null"),"
                    + "\"incertitude_ns\":\(peer?.uncertaintyNs.map(String.init) ?? "null")}\n"
                try? Data(side.utf8).write(to: URL(fileURLWithPath: target.path + ".json"))
            }
        }
    }

    private static func q(_ s: String) -> String {
        (try? JSONSerialization.data(withJSONObject: s, options: [.fragmentsAllowed, .withoutEscapingSlashes])).map { String(decoding: $0, as: UTF8.self) } ?? "\"\""
    }

    // MARK: - Envoi et journal

    private func send(_ id: String, _ data: Data) {
        if simulated {
            if let t = MeshWire.decode(data)?.type { sentTypes.append(t) }
            simReply(id, data)
            return
        }
        _ = manager?.send(data, to: [id])
    }

    private func logs(_ l: [MeshLog]) {
        for e in l { log(e.endpointId, e.what, screen: e.screen) }
    }

    private func log(_ endpoint: String, _ what: String, screen: String? = nil) {
        let who = endpoint == "local" ? "local" : (mesh?.peers[endpoint]?.name ?? endpoint)
        journal.insert(Self.clock.string(from: Date()) + " · \(who) · " + (screen ?? what), at: 0)
        if journal.count > 200 { journal.removeLast(journal.count - 200) }
        if let a = archive {
            a.appendJournal(appareil: endpoint, quoi: what, tMonoNs: now(), utcMs: Int64(Date().timeIntervalSince1970 * 1000))
            archiveLines += 1
            archiveText = "Archive ouverte : Synchro/\(a.dir.lastPathComponent) · \(archiveLines) ligne(s) de journal"
        }
    }

    private func openArchive() {
        let stamp = Self.stampFormatter.string(from: Date())
        let dir = NearbySlave.archiveRoot.appendingPathComponent("\(simulated ? "test-" : "")\(stamp)-\(deviceId)", isDirectory: true)
        archive = try? SynchroArchive.create(dir: dir, header: SynchroHeader(
            role: SynchroHeader.roleMaitre, startedUtcMs: Int64(Date().timeIntervalSince1970 * 1000), deviceName: name, deviceId: deviceId, timeBaseId: timeBaseId))
        archiveLines = 0
        archiveText = archive.map { "Archive ouverte : Synchro/\($0.dir.lastPathComponent) · 0 ligne(s) de journal" } ?? "Archive : impossible à créer"
    }

    private static let clock: DateFormatter = { let f = DateFormatter(); f.dateFormat = "HH:mm:ss"; return f }()
    private static let stampFormatter: DateFormatter = {
        let f = DateFormatter(); f.dateFormat = "yyyyMMdd-HHmmss"; f.locale = Locale(identifier: "en_US_POSIX"); return f
    }()

    // MARK: - Esclave simulé (CI, argument -uitest)

    /// Horloge de l'esclave simulé : décalage connu (+2,5 ms), pour que le calcul BeepBeep ait une valeur attendue.
    private static let simClockOffsetNs: Int64 = 2_500_000
    static let simEndpoint = "sim-ci"
    static let simDeviceId = "dev-sim-ci"
    private static let simName = "Esclave simulé (CI)"
    private static let simTimeBase = "tb-sim-ci"
    private var simHex: String { String(format: "%04X", IdFrame.idOf(Self.simDeviceId)) }

    private func injectSimulatedSlave() {
        guard let mesh else { return }
        let t = now()
        logs(mesh.onConnecting(Self.simEndpoint, name: Self.simName, tNs: t))
        logs(mesh.onConnected(Self.simEndpoint, tNs: t))
        receive(Self.simEndpoint, MeshWire.hello(deviceId: Self.simDeviceId, name: Self.simName, timeBaseId: Self.simTimeBase), tRxNs: t)
        let sensors: [[String: Any]] = [
            ["kind": "MICRO", "label": "Micro", "present": true, "active": true, "detail": "WAV 48 kHz continu"],
            ["kind": "ACCEL", "label": "Accéléromètre", "present": true, "active": true, "detail": "CoreMotion 100 Hz"],
            ["kind": "DEPTH", "label": "Profondeur (LiDAR)", "present": false, "active": false],
        ]
        receive(Self.simEndpoint, MeshWire.encode(["type": "sensors", "list": sensors], order: ["type", "list"]), tRxNs: now())
        send(Self.simEndpoint, mesh.hello(name: name, timeBaseId: timeBaseId))   // comme à la connexion d'un vrai esclave
        log("local", "esclave simulé (test) : \(Self.simName)")
        for (to, d) in mesh.pings(tNs: now()) { send(to, d) }
        for _ in 0..<2 { for (to, d) in mesh.pings(tNs: now()) { send(to, d) } }   // 3 échantillons : « aligné » tout de suite
        publish()
    }

    /// L'esclave simulé répond sur sa propre horloge (celle de cet appareil + 2,5 ms) : les pongs et le top donnent un décalage connu.
    private func simReply(_ id: String, _ data: Data) {
        guard id == Self.simEndpoint, let m = MeshWire.decode(data) else { return }
        let t = now(), d = Self.simClockOffsetNs
        func reply(_ b: Data) { receive(id, b, tRxNs: now()) }
        func i64(_ k: String) -> Int64 { (m.fields[k] as? NSNumber)?.int64Value ?? 0 }
        switch m.type {
        case "ping":
            reply(MeshWire.pong(seq: i64("seq"), tMasterTxNs: i64("tMasterTxNs"), tSlaveRxNs: t + d, tSlaveTxNs: t + d))
        case "start":
            reply(MeshWire.status(capture: "CAPTURING", tSlaveNs: t + d, timeBaseId: Self.simTimeBase))
        case "stop":
            reply(MeshWire.status(capture: "STOPPED", tSlaveNs: t + d, timeBaseId: Self.simTimeBase))
            Task { @MainActor [weak self] in await self?.simSendMedia(id) }
        case "visit_end":
            reply(MeshWire.visitEnded(m.fields["visitId"] as? String ?? ""))
        case "sync_round":
            let roundId = m.fields["roundId"] as? String ?? "", counter = Int(i64("counter"))
            Task { @MainActor [weak self] in
                // L'esclave simulé « entend » ce que le maître a entendu, décalé de son horloge : il répond une fois le tour du maître fini.
                var waited = 0
                while self?.roundBusy == true && waited < 600 { try? await Task.sleep(nanoseconds: 100_000_000); waited += 1 }
                guard let self else { return }
                let aa = self.lastOwnHeard.first { $0.emitterHex == self.hex }?.tNs
                let ab = self.lastOwnHeard.first { $0.emitterHex == self.simHex }?.tNs
                var heard: [HeardChirp] = []
                if let aa, let ab {
                    heard = [HeardChirp(emitterHex: self.hex, counter: counter, tNs: aa + d), HeardChirp(emitterHex: self.simHex, counter: counter, tNs: ab + d)]
                }
                self.receive(id, MeshWire.syncResult(roundId: roundId, emitterHex: self.simHex, heard: heard, timeBaseId: Self.simTimeBase), tRxNs: self.now())
            }
        default: break
        }
    }

    /// Média de l'esclave simulé : annonce, puis arrivée par le même chemin de rangement que Nearby (`store`).
    private func simSendMedia(_ id: String) async {
        let tmp = FileManager.default.temporaryDirectory.appendingPathComponent("capture_sim_\(UUID().uuidString.prefix(6)).wav")
        let tone = (0..<48_000).map { Float(0.3 * sin(2 * Double.pi * 440 * Double($0) / 48_000)) }
        guard (try? CaptureEngine.wav(tone).write(to: tmp)) != nil, let info = NearbySlave.fileInfo(tmp) else { return }
        let pid: Int64 = 7_001
        let t = now()
        receive(id, MeshWire.media(payloadId: pid, name: "capture_cap-test.wav", tStartNs: t - 1_000_000_000, tEndNs: t, bytes: info.size, sha256: info.sha,
                                   timeBaseId: Self.simTimeBase), tRxNs: t)
        let meta = announced.removeValue(forKey: pid)
        store(url: tmp, endpoint: id, fallbackName: "capture_cap-test.wav", meta: meta)
    }
}
