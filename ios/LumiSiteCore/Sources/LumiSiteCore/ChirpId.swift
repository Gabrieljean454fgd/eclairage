import Foundation

/// Port Swift de `core/.../sync/Sync.kt` (Chirp, IdFrame, MultiChirp) : même signal, même trame d'identifiant, même détection.
/// Le débit (`rate`) reste un paramètre partout : le matériel ne donne pas toujours 48 kHz.

/// Un chirp identifié : identifiant de l'émetteur (hexadécimal), compteur d'émission, instant de détection (ns, horloge de l'écouteur).
public struct HeardChirp: Equatable {
    public var emitterHex: String
    public var counter: Int
    public var tNs: Int64
    public init(emitterHex: String, counter: Int, tNs: Int64) { self.emitterHex = emitterHex; self.counter = counter; self.tNs = tNs }
}

public enum Chirp {
    public static let defaultRate = 48_000
    public static let defaultF0 = 2_000.0
    public static let defaultF1 = 6_000.0
    public static let defaultDurationMs = 60.0

    public static func generate(rate: Int = defaultRate, f0: Double = defaultF0, f1: Double = defaultF1, durationMs: Double = defaultDurationMs) -> [Float] {
        let n = Int(Double(rate) * durationMs / 1000.0)
        let dur = Double(n) / Double(rate)
        let k = (f1 - f0) / dur
        var out = [Float](repeating: 0, count: n)
        for i in 0..<n {
            let tt = Double(i) / Double(rate)
            let win = 0.5 - 0.5 * cos(2 * Double.pi * Double(i) / Double(n - 1))
            out[i] = Float(win * sin(2 * Double.pi * (f0 * tt + 0.5 * k * tt * tt)))
        }
        return out
    }
}

public enum IdFrame {
    public static let protocolName = "lumisite-chirp-id/1"
    public static let fZero = 7_000.0
    public static let fOne = 8_500.0
    public static let bitMs = 10.0
    public static let gapMs = 20.0
    public static let bits = 32
    public static let minRun = 3

    public struct Decoded: Equatable {
        public var emitterId: Int
        public var counter: Int
        public var ok: Bool
        public var hex: String { String(format: "%04X", emitterId) }
    }

    /// `String.hashCode` de Java (unités UTF-16, entier 32 bits) masqué sur 16 bits, comme `IdFrame.idOf` d'Android.
    public static func idOf(_ deviceId: String) -> Int {
        var h: Int32 = 0
        for u in deviceId.utf16 { h = 31 &* h &+ Int32(u) }
        return Int(h) & 0xFFFF
    }

    static func checksum(_ id: Int, _ counter: Int) -> Int { ((id >> 8) ^ (id & 0xFF) ^ (counter & 0xFF) ^ 0xA5) & 0xFF }

    /// 32 bits : identifiant (16), compteur (8), somme de contrôle (8).
    public static func bitsOf(_ id: Int, _ counter: Int) -> UInt64 {
        (UInt64(id & 0xFFFF) << 16) | (UInt64(counter & 0xFF) << 8) | UInt64(checksum(id, counter))
    }

    public static func bitSamples(_ rate: Int) -> Int { Int(Double(rate) * bitMs / 1000) }
    public static func offsetAfterChirpStart(_ rate: Int, chirpMs: Double = Chirp.defaultDurationMs) -> Int { Int(Double(rate) * (chirpMs + gapMs) / 1000) }

    public static func encode(id: Int, counter: Int, rate: Int = Chirp.defaultRate) -> [Float] {
        let b = bitSamples(rate), value = bitsOf(id, counter)
        var out = [Float](repeating: 0, count: bits * b)
        for i in 0..<(bits * b) {
            let bit = (value >> UInt64(bits - 1 - i / b)) & 1
            let k = i % b
            let win = 0.5 - 0.5 * cos(2 * Double.pi * Double(k) / Double(b - 1))
            out[i] = Float(win * sin(2 * Double.pi * (bit == 1 ? fOne : fZero) * Double(i) / Double(rate)))
        }
        return out
    }

    /// Chirp + blanc + trame, prêts à jouer.
    public static func signal(id: Int, counter: Int, rate: Int = Chirp.defaultRate) -> [Float] {
        let chirp = Chirp.generate(rate: rate), frame = encode(id: id, counter: counter, rate: rate), off = offsetAfterChirpStart(rate)
        var out = [Float](repeating: 0, count: off + frame.count)
        for i in 0..<chirp.count { out[i] = chirp[i] }
        for i in 0..<frame.count { out[off + i] = frame[i] }
        return out
    }

    static func goertzel(_ x: UnsafeBufferPointer<Float>, from: Int, n: Int, f: Double, rate: Int) -> Double {
        let w = 2 * cos(2 * Double.pi * f / Double(rate))
        var s1 = 0.0, s2 = 0.0
        for i in from..<(from + n) {
            let s0 = Double(x[i]) + w * s1 - s2
            s2 = s1; s1 = s0
        }
        return s1 * s1 + s2 * s2 - w * s1 * s2
    }

    /// Décode la trame qui suit un chirp détecté en `chirpStart` ; nil si l'enregistrement est trop court.
    public static func decode(_ x: [Float], chirpStart: Int, rate: Int = Chirp.defaultRate) -> Decoded? {
        x.withUnsafeBufferPointer { decode($0, chirpStart: chirpStart, rate: rate) }
    }

    static func decode(_ x: UnsafeBufferPointer<Float>, chirpStart: Int, rate: Int) -> Decoded? {
        let b = bitSamples(rate), start = chirpStart + offsetAfterChirpStart(rate)
        if start < 0 || start + bits * b > x.count { return nil }
        var value: UInt64 = 0
        for i in 0..<bits {
            let one = goertzel(x, from: start + i * b, n: b, f: fOne, rate: rate) > goertzel(x, from: start + i * b, n: b, f: fZero, rate: rate)
            value = (value << 1) | (one ? 1 : 0)
        }
        let id = Int((value >> 16) & 0xFFFF), ctr = Int((value >> 8) & 0xFF)
        return Decoded(emitterId: id, counter: ctr, ok: Int(value & 0xFF) == checksum(id, ctr))
    }

    /// Décodage tolérant au retard de la trame (terrain 01/12) : décalages de −6 à +40 ms, on retient une plage d'au moins
    /// `minRun` décalages consécutifs qui donnent le même (id, compteur) avec somme de contrôle valide. Repli : décodage nominal.
    public static func decodeRobust(_ x: [Float], chirpStart: Int, rate: Int = Chirp.defaultRate) -> Decoded? {
        x.withUnsafeBufferPointer { decodeRobust($0, chirpStart: chirpStart, rate: rate) }
    }

    static func decodeRobust(_ x: UnsafeBufferPointer<Float>, chirpStart: Int, rate: Int) -> Decoded? {
        let nominal = decode(x, chirpStart: chirpStart, rate: rate)
        if nominal?.ok == true { return nominal }
        let step = max(rate / 1000, 1)
        var bestRun = 0, run = 0
        var bestDec: Decoded?, runDec: Decoded?
        for ms in -6...40 {
            let d = decode(x, chirpStart: chirpStart + ms * step, rate: rate)
            if let d, d.ok, let r = runDec, d.emitterId == r.emitterId, d.counter == r.counter { run += 1 }
            else if let d, d.ok { run = 1; runDec = d }
            else { run = 0; runDec = nil }
            if run > bestRun { bestRun = run; bestDec = runDec }
        }
        return bestRun >= minRun ? bestDec : nominal
    }
}

public enum MultiChirp {
    public static let minScore = 0.3
    public static let minSnr = 8.0

    public struct Heard: Equatable {
        public var index: Int
        public var score: Double
        public var noiseFloor: Double
        public var frame: IdFrame.Decoded?
    }

    /// Balayage grossier (pas `coarse`) puis affinage à l'échantillon autour de chaque pic.
    public static func detectAll(_ signal: [Float], template: [Float], rate: Int = Chirp.defaultRate, minGapMs: Double = 150, coarse: Int = 4) -> [Heard] {
        let m = template.count
        if signal.count < m { return [] }
        return signal.withUnsafeBufferPointer { sig in
            template.withUnsafeBufferPointer { tpl in
                var tNormSq = 0.0
                for v in tpl { tNormSq += Double(v) * Double(v) }
                let tNorm = tNormSq.squareRoot()
                var e = [Double](repeating: 0, count: sig.count + 1)
                for i in 0..<sig.count { e[i + 1] = e[i] + Double(sig[i]) * Double(sig[i]) }
                func score(_ s: Int) -> Double {
                    var acc = 0.0
                    for k in 0..<m { acc += Double(sig[s + k]) * Double(tpl[k]) }
                    let wn = (e[s + m] - e[s]).squareRoot()
                    return wn > 1e-9 ? abs(acc) / (wn * tNorm) : 0
                }
                let count = (sig.count - m) / coarse + 1
                var sc = [Double](repeating: 0, count: count)
                for j in 0..<count { sc[j] = score(j * coarse) }
                let median = max(sc.sorted()[count / 2], 1e-9)
                let gap = Int(Double(rate) * minGapMs / 1000 / Double(coarse))
                let peaks = sc.indices.filter { sc[$0] >= minScore && sc[$0] / median >= minSnr }.sorted { sc[$0] > sc[$1] }
                var kept: [Int] = []
                for j in peaks where !kept.contains(where: { abs($0 - j) < gap }) { kept.append(j) }
                var out: [Heard] = []
                for j in kept {
                    let c = j * coarse
                    var best = max(0, c - coarse), bestScore = -1.0
                    for s in max(0, c - coarse)...min(sig.count - m, c + coarse) {
                        let v = score(s)
                        if v > bestScore { bestScore = v; best = s }
                    }
                    out.append(Heard(index: best, score: bestScore, noiseFloor: median, frame: IdFrame.decodeRobust(sig, chirpStart: best, rate: rate)))
                }
                return out.sorted { $0.index < $1.index }
            }
        }
    }
}

/// Chirps identifiés (somme de contrôle valide) d'un tour, convertis en instants de l'horloge de l'écouteur :
/// `startNs` = instant du premier échantillon, `rate` = débit réel de l'enregistrement.
public func heardChirps(from detections: [MultiChirp.Heard], startNs: Int64, rate: Int) -> [HeardChirp] {
    detections.compactMap { h in
        guard let f = h.frame, f.ok else { return nil }
        return HeardChirp(emitterHex: f.hex, counter: f.counter, tNs: startNs + Int64(h.index) * 1_000_000_000 / Int64(rate))
    }
}
