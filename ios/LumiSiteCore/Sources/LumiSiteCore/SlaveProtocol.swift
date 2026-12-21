import Foundation

/// Messages de l'esclave vers le maître (`MeshMsg` d'Android). Les entiers restent des entiers : un type inattendu
/// (Double au lieu de Long) ferait rejeter tout le message par `MeshMsg.decode` côté Android.
public extension MeshWire {
    static func pong(seq: Int64, tMasterTxNs: Int64, tSlaveRxNs: Int64, tSlaveTxNs: Int64) -> Data {
        encode(["type": "pong", "seq": seq, "tMasterTxNs": tMasterTxNs, "tSlaveRxNs": tSlaveRxNs, "tSlaveTxNs": tSlaveTxNs],
               order: ["type", "seq", "tMasterTxNs", "tSlaveRxNs", "tSlaveTxNs"])
    }

    /// `capture` : IDLE, CAPTURING ou STOPPED.
    static func status(capture: String, tSlaveNs: Int64, timeBaseId: String, gap: String? = nil) -> Data {
        var f: [String: Any] = ["type": "status", "capture": capture, "tSlaveNs": tSlaveNs, "timeBaseId": timeBaseId]
        var order = ["type", "capture", "tSlaveNs", "timeBaseId"]
        if let gap { f["gap"] = gap; order.append("gap") }
        return encode(f, order: order)
    }

    static func visitEnded(_ visitId: String) -> Data { encode(["type": "visit_ended", "visitId": visitId], order: ["type", "visitId"]) }

    /// Résultat d'un top : chirps entendus (horloge de l'esclave), `error` si le tour a échoué.
    static func syncResult(roundId: String, emitterHex: String, heard: [HeardChirp], timeBaseId: String, error: String? = nil) -> Data {
        let list: [[String: Any]] = heard.map { ["emitterHex": $0.emitterHex, "counter": $0.counter, "tNs": $0.tNs] }
        var f: [String: Any] = ["type": "sync_result", "roundId": roundId, "emitterHex": emitterHex, "heard": list, "timeBaseId": timeBaseId]
        var order = ["type", "roundId", "emitterHex", "heard", "timeBaseId"]
        if let error { f["error"] = error; order.append("error") }
        return encode(f, order: order)
    }

    /// Annonce d'un fichier (charge utile Nearby de type FILE) : `payloadId` est l'identifiant Nearby, les instants sont en ns de l'esclave.
    static func media(payloadId: Int64, name: String, tStartNs: Int64, tEndNs: Int64, bytes: Int64, sha256: String, timeBaseId: String) -> Data {
        encode(["type": "media", "payloadId": payloadId, "name": name, "tStartNs": tStartNs, "tEndNs": tEndNs, "bytes": bytes,
                "sha256": sha256, "timeBaseId": timeBaseId],
               order: ["type", "payloadId", "name", "tStartNs", "tEndNs", "bytes", "sha256", "timeBaseId"])
    }
}

/// Effets demandés par l'automate de l'esclave ; l'application les exécute (Nearby, captation, archive, audio).
public enum SlaveEffect: Equatable {
    case send(Data)
    case journal(String)
    case startCapture(captureId: String)
    case stopCapture
    case bind(siteId: String, visitId: String, siteName: String?)
    case endVisit(visitId: String)
    case round(roundId: String, windowMs: Int, counter: Int)
    case clockInfo(offsetNs: Int64, uncertaintyNs: Int64, timeBaseId: String?)
}

/// Côté esclave de `SlaveMesh` (Kotlin) : répond aux pings avec sa propre horloge monotone et suit les ordres du maître.
/// Pur (aucun accès réseau ni audio) : testable sans Nearby.
public struct SlaveProtocol {
    public let deviceId: String
    public let name: String
    public var timeBaseId: String
    /// IDLE, CAPTURING ou STOPPED (valeurs de `Capture` côté Android).
    public private(set) var capture = "IDLE"
    public private(set) var captureId: String?
    public private(set) var boundVisitId: String?
    public private(set) var masterProto = 1

    public init(deviceId: String, name: String, timeBaseId: String) {
        self.deviceId = deviceId; self.name = name; self.timeBaseId = timeBaseId
    }

    public func hello() -> Data { MeshWire.hello(deviceId: deviceId, name: name, timeBaseId: timeBaseId) }
    public func status(nowNs: Int64) -> Data { MeshWire.status(capture: capture, tSlaveNs: nowNs, timeBaseId: timeBaseId) }

    /// À appeler quand la captation locale démarre ou s'arrête réellement.
    public mutating func captureChanged(running: Bool) {
        capture = running ? "CAPTURING" : (capture == "IDLE" ? "IDLE" : "STOPPED")
        if !running { captureId = nil }
    }

    private static func i64(_ m: [String: Any], _ k: String) -> Int64 { (m[k] as? NSNumber)?.int64Value ?? 0 }

    public mutating func handle(type: String, _ m: [String: Any], tRxNs: Int64, nowNs: () -> Int64) -> [SlaveEffect] {
        switch type {
        case "ping":
            return [.send(MeshWire.pong(seq: Self.i64(m, "seq"), tMasterTxNs: Self.i64(m, "tMasterTxNs"), tSlaveRxNs: tRxNs, tSlaveTxNs: nowNs()))]
        case "start":
            guard let id = m["captureId"] as? String else { return [] }
            captureId = id; capture = "CAPTURING"
            return [.journal("maître : démarrer la capture"), .startCapture(captureId: id)]
        case "stop":
            // Un ordre d'arrêt d'une autre capture est ignoré (comme Android).
            guard let id = m["captureId"] as? String, id == captureId else { return [] }
            capture = "STOPPED"; captureId = nil
            return [.journal("maître : arrêter la capture"), .stopCapture]
        case "visit_bind":
            guard let site = m["siteId"] as? String, let visit = m["visitId"] as? String else { return [] }
            boundVisitId = visit
            let siteName = m["siteName"] as? String
            return [.journal("visite liée : \(siteName ?? site) / \(visit)"), .bind(siteId: site, visitId: visit, siteName: siteName)]
        case "visit_end":
            // Une visite liée d'un autre identifiant est ignorée (comme Android) ; sans visite liée, l'ordre est suivi (comportement iOS d'avant).
            guard let visit = m["visitId"] as? String, boundVisitId == nil || visit == boundVisitId else { return [.journal("fin de visite ignorée (visite non liée)")] }
            capture = "STOPPED"; captureId = nil
            return [.journal("maître : fin de visite"), .endVisit(visitId: visit)]
        case "sync_round":
            guard let id = m["roundId"] as? String else { return [] }
            return [.round(roundId: id, windowMs: Int(Self.i64(m, "windowMs")), counter: Int(Self.i64(m, "counter")))]
        case "hello":
            // Hello du maître (Android v322+) : `proto` absent = protocole 1 ; champs inconnus ignorés.
            masterProto = (m["proto"] as? NSNumber)?.intValue ?? 1
            return [.journal("maître : hello (proto \(masterProto))")]
        case "clock_info":
            let off = Self.i64(m, "offsetNs"), unc = Self.i64(m, "uncertaintyNs")
            return [.journal(String(format: "horloge : décalage %.1f ms ± %.1f", Double(off) / 1e6, Double(unc) / 1e6)),
                    .clockInfo(offsetNs: off, uncertaintyNs: unc, timeBaseId: m["timeBaseId"] as? String)]
        default:
            return []
        }
    }

    /// Instant d'émission du chirp dans la fenêtre : entre 1 s et min(10 s, fenêtre − 1,5 s), comme `AudioSync` d'Android.
    public static func emitDelayMs(windowMs: Int, random: Int) -> Int {
        let lo = 1_000, hi = max(lo + 1, min(10_000, windowMs - 1_500))
        return lo + abs(random) % (hi - lo)
    }
}
