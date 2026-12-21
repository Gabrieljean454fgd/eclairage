import Foundation

// Maître de synchro (niveau A) : port Swift de `SyncMesh.kt` / `SyncDisplay.kt` (Android), côté maître.
// Pur : aucun accès réseau ni audio. L'application (NearbyMaster) exécute les envois ; ce fichier décide et décrit l'état.

/// Messages du maître vers les esclaves (`MeshMsg` d'Android). Entiers et ordre des champs identiques à ceux de Kotlin.
public extension MeshWire {
    static func masterHello(deviceId: String, name: String, timeBaseId: String) -> Data {
        encode(["type": "hello", "deviceId": deviceId, "name": name, "role": "SAISIE_MAITRE", "timeBaseId": timeBaseId, "proto": proto],
               order: helloOrder)
    }
    static func ping(seq: Int64, tMasterTxNs: Int64) -> Data {
        encode(["type": "ping", "seq": seq, "tMasterTxNs": tMasterTxNs], order: ["type", "seq", "tMasterTxNs"])
    }
    static func start(captureId: String, tMasterNs: Int64) -> Data {
        encode(["type": "start", "captureId": captureId, "tMasterNs": tMasterNs], order: ["type", "captureId", "tMasterNs"])
    }
    static func stop(captureId: String, tMasterNs: Int64) -> Data {
        encode(["type": "stop", "captureId": captureId, "tMasterNs": tMasterNs], order: ["type", "captureId", "tMasterNs"])
    }
    static func syncRound(roundId: String, tMasterNs: Int64, windowMs: Int, counter: Int) -> Data {
        encode(["type": "sync_round", "roundId": roundId, "tMasterNs": tMasterNs, "windowMs": windowMs, "counter": counter],
               order: ["type", "roundId", "tMasterNs", "windowMs", "counter"])
    }
    static func visitBind(siteId: String, visitId: String, siteName: String? = nil) -> Data {
        var f: [String: Any] = ["type": "visit_bind", "siteId": siteId, "visitId": visitId]
        var order = ["type", "siteId", "visitId"]
        if let siteName { f["siteName"] = siteName; order.append("siteName") }
        return encode(f, order: order)
    }
    static func visitEnd(_ visitId: String) -> Data { encode(["type": "visit_end", "visitId": visitId], order: ["type", "visitId"]) }
    static func clockInfo(offsetNs: Int64, uncertaintyNs: Int64, timeBaseId: String?) -> Data {
        var f: [String: Any] = ["type": "clock_info", "offsetNs": offsetNs, "uncertaintyNs": uncertaintyNs]
        var order = ["type", "offsetNs", "uncertaintyNs"]
        if let timeBaseId { f["timeBaseId"] = timeBaseId; order.append("timeBaseId") }
        return encode(f, order: order)
    }
}

public enum PeerLink: String {
    case connecting, connected, lost
    public var label: String { switch self { case .connecting: return "connexion…"; case .connected: return "connecté"; case .lost: return "perdu" } }
}

public enum ClockState: String {
    case notAligned, aligning, aligned
    public var label: String { switch self { case .notAligned: return "non aligné"; case .aligning: return "alignement…"; case .aligned: return "aligné" } }
}

public enum CaptureState: String {
    case idle = "IDLE", capturing = "CAPTURING", stopped = "STOPPED"
    public var label: String { switch self { case .idle: return "en attente"; case .capturing: return "en capture"; case .stopped: return "arrêtée" } }
}

public struct SensorState: Equatable {
    public var kind: String, label: String
    public var present: Bool, active: Bool
    public var detail: String?
    public init(kind: String, label: String, present: Bool, active: Bool, detail: String? = nil) {
        self.kind = kind; self.label = label; self.present = present; self.active = active; self.detail = detail
    }
    public var text: String { "\(label) : " + (!present ? "absent" : active ? "actif" : "présent, inactif") + (detail.map { " (\($0))" } ?? "") }
}

/// Résultat d'un top pour un esclave, vu du maître.
public struct AudioOffset: Equatable {
    public var roundId: String
    public var masterHeardSlave: Bool, slaveHeardMaster: Bool
    public var offsetNs: Int64?, uncertaintyNs: Int64?
    public var error: String?

    public func text(_ name: String) -> String {
        if let error { return "\(name) : échec (\(error))" }
        if let off = offsetNs { return "\(name) : entendu, décalage \(fr1(Double(off) / 1e6)) ms ± \(fr1(Double(uncertaintyNs ?? 0) / 1e6))" }
        if !masterHeardSlave && !slaveHeardMaster { return "\(name) : non entendu (ni par le maître, ni l'inverse)" }
        if !masterHeardSlave { return "\(name) : a entendu le maître, mais le maître ne l'a pas entendu" }
        return "\(name) : entendu par le maître, mais n'a pas entendu le maître"
    }
}

func fr1(_ v: Double) -> String { String(format: "%.1f", locale: Locale(identifier: "fr_FR"), v) }

/// BeepBeep (Peng et al., 2007) : décalage(B − A) = ((tB(A) + tB(B)) − (tA(A) + tA(B))) / 2 ; le délai de propagation s'annule.
public enum SyncRoundCalc {
    public static let uncertaintyNs: Int64 = 1_000_000

    public static func offset(roundId: String, counter: Int, masterHex: String, masterHeard: [HeardChirp], slaveHex: String,
                              heard: [HeardChirp], error: String?) -> AudioOffset {
        if let error { return AudioOffset(roundId: roundId, masterHeardSlave: false, slaveHeardMaster: false, offsetNs: nil, uncertaintyNs: nil, error: error) }
        func of(_ l: [HeardChirp], _ hex: String) -> Int64? {
            l.first { $0.emitterHex.caseInsensitiveCompare(hex) == .orderedSame && $0.counter == counter }?.tNs
                ?? l.first { $0.emitterHex.caseInsensitiveCompare(hex) == .orderedSame }?.tNs
        }
        let aa = of(masterHeard, masterHex), ab = of(masterHeard, slaveHex), ba = of(heard, masterHex), bb = of(heard, slaveHex)
        var off: Int64?
        if let aa, let ab, let ba, let bb { off = ((ba + bb) - (aa + ab)) / 2 }
        return AudioOffset(roundId: roundId, masterHeardSlave: ab != nil, slaveHeardMaster: ba != nil, offsetNs: off,
                           uncertaintyNs: off == nil ? nil : uncertaintyNs, error: nil)
    }
}

public struct ClockSample: Equatable {
    public var tMasterNs: Int64, offsetNs: Int64, rttNs: Int64
}

public enum ClockAlign {
    public static let minSamples = 3
    /// Demi-aller-retour maximal accepté pour « aligné » (Nearby : quelques dizaines de ms ; les chirps restent le repère fin).
    public static let maxUncertaintyNs: Int64 = 50_000_000
    public static let window = 20

    public static func sample(seq: Int64 = 0, tMasterTxNs: Int64, tSlaveRxNs: Int64, tSlaveTxNs: Int64, tMasterRxNs: Int64) -> ClockSample? {
        let rtt = (tMasterRxNs - tMasterTxNs) - (tSlaveTxNs - tSlaveRxNs)
        if rtt < 0 { return nil }
        return ClockSample(tMasterNs: tMasterTxNs, offsetNs: ((tSlaveRxNs - tMasterTxNs) + (tSlaveTxNs - tMasterRxNs)) / 2, rttNs: rtt)
    }

    /// Meilleure estimation = l'échantillon au plus petit aller-retour de la fenêtre ; son incertitude vaut rtt / 2.
    public static func best(_ s: [ClockSample]) -> ClockSample? { s.suffix(window).min { $0.rttNs < $1.rttNs } }

    public static func state(_ s: [ClockSample]) -> ClockState {
        guard let b = best(s) else { return .notAligned }
        return s.count >= minSamples && b.rttNs / 2 <= maxUncertaintyNs ? .aligned : .aligning
    }
}

public struct Peer {
    public var endpointId: String
    public var name: String
    public var link: PeerLink = .connecting
    public var samples: [ClockSample] = []
    public var capture: CaptureState = .idle
    public var lastHeardNs: Int64 = 0
    public var deviceId: String?
    public var timeBaseId: String?
    public var media = 0
    /// Lien Nearby ouvert (indépendant de `link`, qui passe à « perdu » après un silence) : les pings continuent pour qu'il revienne.
    public var transport = false
    public var sensors: [SensorState] = []
    public var audio: AudioOffset?
    public var proto = 0

    public init(endpointId: String, name: String) { self.endpointId = endpointId; self.name = name }

    public var clock: ClockState { link == .connected ? ClockAlign.state(samples) : .notAligned }
    public var offsetNs: Int64? { ClockAlign.best(samples)?.offsetNs }
    public var uncertaintyNs: Int64? { ClockAlign.best(samples).map { $0.rttNs / 2 } }
    /// « synchronisé » = connecté ET horloge alignée ; capture et repère spatial sont rapportés à part.
    public var synced: Bool { link == .connected && clock == .aligned }
    public var frameLabel: String { "repère non partagé (horodatage seul)" }
}

/// Événement à journaliser. `what` va tel quel dans `synchro.ndjson` ; `screen`, s'il existe, est la variante lisible de l'écran.
public struct MeshLog: Equatable {
    public var tNs: Int64
    public var endpointId: String
    public var what: String
    public var screen: String?
    public init(_ tNs: Int64, _ endpointId: String, _ what: String, screen: String? = nil) {
        self.tNs = tNs; self.endpointId = endpointId; self.what = what; self.screen = screen
    }
}

public enum SyncDisplay {
    public enum Level { case ok, wait, error }
    public struct Banner: Equatable { public var text: String; public var level: Level }

    /// Le décalage brut entre horloges monotones vaut souvent des jours : l'écran montre l'incertitude, le brut reste dans le journal.
    public static func alignmentText(offsetNs: Int64?, uncertaintyNs: Int64?) -> String {
        guard offsetNs != nil else { return "non aligné" }
        guard let u = uncertaintyNs else { return "aligné" }
        return "aligné à ± \(fr1(Double(u) / 1e6)) ms"
    }

    /// Bandeau du maître : vert dès qu'un esclave est connecté (même si l'horloge n'est pas alignée), orange en recherche, rouge si tous perdus.
    public static func masterBanner(_ peers: [Peer]) -> Banner {
        let connected = peers.filter { $0.link == .connected }
        let lost = peers.filter { $0.link == .lost }
        if !connected.isEmpty {
            return Banner(text: "Connecté : " + connected.map(\.name).joined(separator: ", ")
                + (connected.contains { !$0.synced } ? " · alignement en cours" : " · synchronisé") + (lost.isEmpty ? "" : " · \(lost.count) perdu(s)"), level: .ok)
        }
        let connecting = peers.filter { $0.link == .connecting }
        if !connecting.isEmpty { return Banner(text: "Connexion en cours : " + connecting.map(\.name).joined(separator: ", "), level: .wait) }
        if !lost.isEmpty { return Banner(text: "Esclave perdu : " + lost.map(\.name).joined(separator: ", ") + " · reconnexion automatique", level: .error) }
        return Banner(text: "Recherche d'esclaves…", level: .wait)
    }

    /// Bandeau de l'esclave : nom du maître et âge du dernier ping (vert < 10 s, orange au-delà, rouge sans maître).
    public static func slaveBanner(masterName: String?, lastPingAgeS: Int64?) -> Banner {
        guard let masterName else { return Banner(text: "Recherche du maître…", level: .wait) }
        guard let age = lastPingAgeS else { return Banner(text: "Connecté à \(masterName) · en attente du premier ping", level: .wait) }
        if age < 10 { return Banner(text: "Connecté à \(masterName) · dernier ping il y a \(age) s", level: .ok) }
        return Banner(text: "Connecté à \(masterName) · aucun ping depuis \(age) s", level: .error)
    }
}

/// Machine à états du maître. Chaque transition renvoie des `MeshLog` à journaliser (ajout seul).
/// Un esclave silencieux depuis plus de `lostAfterNs` est « perdu » : jamais affiché comme encore synchronisé.
public final class MasterMesh {
    public static let pingPeriodNs: Int64 = 5_000_000_000
    public static let lostAfterNs: Int64 = 15_000_000_000

    public let deviceId: String
    public private(set) var peers: [String: Peer] = [:]
    private var order: [String] = []
    public private(set) var captureId: String?
    private var seq: Int64 = 0

    public init(deviceId: String) { self.deviceId = deviceId }

    /// Esclaves dans l'ordre d'arrivée (affichage stable).
    public var peerList: [Peer] { order.compactMap { peers[$0] } }

    private func put(_ p: Peer) {
        if peers[p.endpointId] == nil { order.append(p.endpointId) }
        peers[p.endpointId] = p
    }

    private func change(_ old: Peer?, _ new: Peer, _ tNs: Int64) -> [MeshLog] {
        put(new)
        var l: [MeshLog] = []
        if old?.link != new.link { l.append(MeshLog(tNs, new.endpointId, "connexion : \(new.link.label)")) }
        if old?.clock != new.clock {
            let off = new.clock == .aligned ? new.offsetNs : nil
            l.append(MeshLog(tNs, new.endpointId, "alignement : \(new.clock.label)"
                + (off.map { " (décalage \(fr1(Double($0) / 1e6)) ms ± \(fr1(Double(new.uncertaintyNs ?? 0) / 1e6)) ms)" } ?? ""),
                screen: off.map { _ in "alignement : " + SyncDisplay.alignmentText(offsetNs: off, uncertaintyNs: new.uncertaintyNs) }))
        }
        if old?.capture != new.capture { l.append(MeshLog(tNs, new.endpointId, "capture : \(new.capture.label)")) }
        return l
    }

    public func hello(name: String, timeBaseId: String) -> Data { MeshWire.masterHello(deviceId: deviceId, name: name, timeBaseId: timeBaseId) }

    public func onConnecting(_ id: String, name: String, tNs: Int64) -> [MeshLog] {
        var p = peers[id] ?? Peer(endpointId: id, name: name)
        let old = peers[id]
        p.name = name; p.link = .connecting; p.lastHeardNs = tNs
        return change(old, p, tNs)
    }

    public func onConnected(_ id: String, tNs: Int64) -> [MeshLog] {
        guard var p = peers[id] else { return [] }
        let old = p
        p.link = .connected; p.lastHeardNs = tNs; p.transport = true
        return change(old, p, tNs)
    }

    public func onDisconnected(_ id: String, tNs: Int64) -> [MeshLog] {
        guard var p = peers[id] else { return [] }
        let old = p
        p.link = .lost; p.transport = false
        return change(old, p, tNs)
    }

    /// Pings à envoyer maintenant : un par lien Nearby ouvert, y compris les esclaves affichés « perdus » (ils peuvent répondre de nouveau).
    public func pings(tNs: Int64) -> [(String, Data)] {
        order.compactMap { peers[$0] }.filter(\.transport).map { (p: Peer) -> (String, Data) in
            seq += 1
            return (p.endpointId, MeshWire.ping(seq: seq, tMasterTxNs: tNs))
        }
    }

    /// Marque perdus les esclaves silencieux.
    public func tick(_ tNs: Int64) -> [MeshLog] {
        order.compactMap { peers[$0] }.filter { $0.link == .connected && tNs - $0.lastHeardNs > Self.lostAfterNs }.flatMap { p -> [MeshLog] in
            var n = p; n.link = .lost
            return change(p, n, tNs)
        }
    }

    public func start(captureId: String, tNs: Int64) -> [(String, Data)] {
        self.captureId = captureId
        return order.compactMap { peers[$0] }.filter(\.transport).map { ($0.endpointId, MeshWire.start(captureId: captureId, tMasterNs: tNs)) }
    }

    public func stop(tNs: Int64) -> [(String, Data)] {
        guard let id = captureId else { return [] }
        captureId = nil
        return order.compactMap { peers[$0] }.filter(\.transport).map { ($0.endpointId, MeshWire.stop(captureId: id, tMasterNs: tNs)) }
    }

    // Top de synchro en cours
    private var round: (id: String, counter: Int)?
    private var ownHex: String?
    private var ownHeard: [HeardChirp]?
    private var slaveResults: [String: (hex: String, heard: [HeardChirp], error: String?)] = [:]

    /// Envoie le top à chaque esclave connecté ; le maître écoute et émet de son côté pendant ce temps.
    public func syncRound(roundId: String, counter: Int, windowMs: Int, tNs: Int64) -> ([MeshLog], [(String, Data)]) {
        round = (roundId, counter); ownHeard = nil; slaveResults = [:]
        for k in order { peers[k]?.audio = nil }
        let to = order.compactMap { peers[$0] }.filter { $0.link == .connected }.map(\.endpointId)
        let msg = MeshWire.syncRound(roundId: roundId, tMasterNs: tNs, windowMs: windowMs, counter: counter)
        return ([MeshLog(tNs, "local", "top de synchro \(roundId) envoyé à \(to.count) esclave(s)")], to.map { ($0, msg) })
    }

    /// Chirps entendus par le maître pour le top courant.
    public func onOwnRound(roundId: String, masterHex: String, heard: [HeardChirp], tNs: Int64) -> [MeshLog] {
        guard round?.id == roundId else { return [] }
        ownHex = masterHex; ownHeard = heard
        return [MeshLog(tNs, "local", "maître : \(heard.count) chirp(s) identifié(s)")] + recompute(tNs)
    }

    private func recompute(_ tNs: Int64) -> [MeshLog] {
        guard let r = round, let hex = ownHex, let mine = ownHeard else { return [] }
        var logs: [MeshLog] = []
        for id in order {
            guard var p = peers[id], let res = slaveResults[id] else { continue }
            let a = SyncRoundCalc.offset(roundId: r.id, counter: r.counter, masterHex: hex, masterHeard: mine, slaveHex: res.hex, heard: res.heard, error: res.error)
            p.audio = a; peers[id] = p
            logs.append(MeshLog(tNs, id, a.text(p.name)))
        }
        return logs
    }

    private static func i64(_ m: [String: Any], _ k: String) -> Int64 { (m[k] as? NSNumber)?.int64Value ?? 0 }

    /// Message d'un esclave. Renvoie les journaux, et un `start` à renvoyer si une capture tourne et que l'esclave vient d'arriver.
    public func onMessage(_ id: String, type: String, _ m: [String: Any], tNs: Int64) -> ([MeshLog], Data?) {
        guard var p = peers[id] else { return ([], nil) }
        let old = p
        var reply: Data?
        switch type {
        case "hello":
            if let c = captureId { reply = MeshWire.start(captureId: c, tMasterNs: tNs) }
            let tb = m["timeBaseId"] as? String
            p.deviceId = m["deviceId"] as? String; p.name = (m["name"] as? String) ?? p.name
            p.proto = (m["proto"] as? NSNumber)?.intValue ?? 0
            if p.timeBaseId != nil && p.timeBaseId != tb { p.samples = [] }
            p.timeBaseId = tb
        case "pong":
            if let s = ClockAlign.sample(tMasterTxNs: Self.i64(m, "tMasterTxNs"), tSlaveRxNs: Self.i64(m, "tSlaveRxNs"),
                                         tSlaveTxNs: Self.i64(m, "tSlaveTxNs"), tMasterRxNs: tNs) {
                p.samples = Array((p.samples + [s]).suffix(ClockAlign.window))
            }
        case "status":
            let tb = m["timeBaseId"] as? String
            // Nouvelle base de temps de l'esclave (redémarrage) : les échantillons d'horloge ne valent plus, pas de continuité silencieuse.
            if p.timeBaseId != nil && p.timeBaseId != tb { p.samples = [] }
            p.capture = CaptureState(rawValue: (m["capture"] as? String) ?? "") ?? p.capture
            p.timeBaseId = tb
        case "media": p.media += 1
        case "sensors":
            p.sensors = ((m["list"] as? [[String: Any]]) ?? []).map {
                SensorState(kind: $0["kind"] as? String ?? "?", label: $0["label"] as? String ?? "?", present: $0["present"] as? Bool ?? false,
                            active: $0["active"] as? Bool ?? false, detail: $0["detail"] as? String)
            }
        default: break
        }
        p.link = .connected; p.lastHeardNs = tNs
        var logs = change(old, p, tNs)
        if type == "status", let gap = m["gap"] as? String { logs.append(MeshLog(tNs, id, "interruption : \(gap)")) }
        if type == "media" { logs.append(MeshLog(tNs, id, "média annoncé : \(m["name"] as? String ?? "?") (\(Self.i64(m, "bytes")) o)")) }
        if type == "sensors" { logs.append(MeshLog(tNs, id, "capteurs : " + p.sensors.map(\.text).joined(separator: ", "))) }
        if type == "sync_result", let r = round, (m["roundId"] as? String) == r.id {
            let heard = ((m["heard"] as? [[String: Any]]) ?? []).map {
                HeardChirp(emitterHex: $0["emitterHex"] as? String ?? "", counter: ($0["counter"] as? NSNumber)?.intValue ?? -1, tNs: Self.i64($0, "tNs"))
            }
            let err = m["error"] as? String
            slaveResults[id] = (m["emitterHex"] as? String ?? "", heard, err)
            logs.append(MeshLog(tNs, id, "résultat du top : \(heard.count) chirp(s)" + (err.map { " · \($0)" } ?? "")))
            logs += recompute(tNs)
        }
        return (logs, reply)
    }

    public struct Summary: Equatable {
        public var connected: Int, synced: Int, capturing: Int, lost: Int
        public init(connected: Int, synced: Int, capturing: Int, lost: Int) { self.connected = connected; self.synced = synced; self.capturing = capturing; self.lost = lost }
        /// « 0 appareil » sans esclave ; sinon « k/N synchronisé(s) » où N = esclaves connectés.
        public var text: String {
            if connected == 0 && lost == 0 { return "0 appareil" }
            if connected == 0 { return "0 appareil connecté · \(lost) perdu(s)" }
            return "\(synced)/\(connected) synchronisé(s) · \(capturing) en capture" + (lost > 0 ? " · \(lost) perdu(s)" : "")
        }
        public var allSynced: Bool { connected > 0 && synced == connected }
    }

    public func summary() -> Summary {
        let v = peerList
        return Summary(connected: v.filter { $0.link == .connected }.count, synced: v.filter(\.synced).count,
                       capturing: v.filter { $0.link == .connected && $0.capture == .capturing }.count, lost: v.filter { $0.link == .lost }.count)
    }
}
