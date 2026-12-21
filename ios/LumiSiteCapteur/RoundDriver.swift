import AVFoundation
import Foundation
import LumiSiteCore

/// Enregistrement d'un tour de synchro : échantillons mono, débit réel, instant (ns, horloge monotone de l'appareil) du premier échantillon.
struct RoundRecording: Sendable {
    var samples: [Float]
    var rate: Int
    var startNs: Int64
}

struct RoundError: Error, LocalizedError {
    let text: String
    var errorDescription: String? { text }
}

/// Un tour de synchro côté esclave : écouter `windowMs`, émettre son chirp à `emitAfterMs`, rendre l'enregistrement.
@MainActor
protocol RoundDriver {
    func run(roundId: String, windowMs: Int, emitAfterMs: Int, counter: Int) async throws -> RoundRecording
}

/// Tampon rempli par la prise d'entrée audio (fil temps réel) : les instants viennent de l'horloge matérielle des tampons,
/// jamais du moment où le code s'exécute (une erreur ici passe telle quelle dans le décalage mesuré par BeepBeep).
final class RoundBuffer: @unchecked Sendable {
    private let lock = NSLock()
    private(set) var samples: [Float] = []
    private(set) var startNs: Int64?

    func append(_ b: AVAudioPCMBuffer, _ when: AVAudioTime) {
        guard let ch = b.floatChannelData?[0] else { return }
        let n = Int(b.frameLength)
        lock.lock(); defer { lock.unlock() }
        if startNs == nil {
            let seconds: Double? = when.isHostTimeValid ? AVAudioTime.seconds(forHostTime: when.hostTime) : nil
            startNs = seconds.map { Int64($0 * 1_000_000_000) } ?? MonoClock.nowNs() - Int64(Double(n) / b.format.sampleRate * 1e9)
        }
        samples.append(contentsOf: UnsafeBufferPointer(start: ch, count: n))
    }

    func snapshot() -> ([Float], Int64?) { lock.lock(); defer { lock.unlock() }; return (samples, startNs) }
}

/// Vrai micro (AVAudioEngine) : la captation continue (`AVAudioRecorder`, WAV gardé) n'est pas touchée ; ce tour ouvre sa propre prise.
/// Non vérifié sur appareil réel à ce jour (la CI n'a pas de micro) : en cas d'échec, l'erreur part dans `sync_result`.
@MainActor
final class MicRoundDriver: RoundDriver {
    unowned let engine: CaptureEngine
    init(engine: CaptureEngine) { self.engine = engine }

    func run(roundId: String, windowMs: Int, emitAfterMs: Int, counter: Int) async throws -> RoundRecording {
        try engine.beginRoundSession()
        defer { engine.endRoundSession() }
        let ae = AVAudioEngine()
        let input = ae.inputNode
        let fmt = input.outputFormat(forBus: 0)
        // Un format à 0 Hz ou sans canal lève une exception Objective-C à l'installation de la prise : on le refuse avant.
        guard fmt.sampleRate >= 8_000, fmt.channelCount > 0 else { throw RoundError(text: "micro indisponible (format d'entrée vide)") }
        let buf = RoundBuffer()
        input.installTap(onBus: 0, bufferSize: 4096, format: fmt) { b, when in buf.append(b, when) }
        ae.prepare()
        do { try ae.start() } catch {
            input.removeTap(onBus: 0)
            throw RoundError(text: "micro indisponible (\(error.localizedDescription))")
        }
        let eng = engine
        let emit = Task { @MainActor () -> Bool in
            try? await Task.sleep(nanoseconds: UInt64(emitAfterMs) * 1_000_000)
            return eng.emitChirp(counter: counter, roundId: roundId)
        }
        try? await Task.sleep(nanoseconds: UInt64(windowMs) * 1_000_000)
        input.removeTap(onBus: 0)
        ae.stop()
        _ = await emit.value
        let (samples, start) = buf.snapshot()
        guard let start, samples.count > Int(fmt.sampleRate) else { throw RoundError(text: "micro : aucun échantillon reçu") }
        return RoundRecording(samples: samples, rate: Int(fmt.sampleRate), startNs: start)
    }
}

/// Mode `-uitest` : aucun matériel audio. Le tour est synthétisé (chirp du maître fictif BEEF à 4 s, chirp de l'appareil à l'instant d'émission)
/// et passe par la même détection que le vrai micro.
@MainActor
final class SyntheticRoundDriver: RoundDriver {
    let ownId: Int
    /// Autres émetteurs fictifs : (identifiant acoustique, instant d'émission en ms dans la fenêtre). Par défaut le maître fictif BEEF à 4 s.
    let others: [(id: Int, atMs: Int)]
    init(ownId: Int, others: [(id: Int, atMs: Int)] = [(0xBEEF, 4_000)]) { self.ownId = ownId; self.others = others }

    func run(roundId: String, windowMs: Int, emitAfterMs: Int, counter: Int) async throws -> RoundRecording {
        let rate = 48_000
        var x = [Float](repeating: 0, count: rate * windowMs / 1000)
        func put(_ sig: [Float], atMs ms: Int) {
            let at = rate * ms / 1000
            for i in 0..<sig.count where at + i < x.count { x[at + i] += sig[i] * 0.8 }
        }
        put(IdFrame.signal(id: ownId, counter: counter, rate: rate), atMs: emitAfterMs)
        for o in others { put(IdFrame.signal(id: o.id, counter: counter, rate: rate), atMs: o.atMs) }
        return RoundRecording(samples: x, rate: rate, startNs: MonoClock.nowNs())
    }
}
