import Foundation
import LumiSiteCore

/// Maître scripté du mode `-uitest` (CI) : rejoue, par le même chemin que Nearby (`NearbySlave.receive`), une séance de maître Android :
/// hello, ping, visite liée, début de capture, horloge, top de synchro (chirps synthétiques), arrêt, fin de visite.
/// Aucun matériel audio ni réseau : il prouve le protocole, la détection et l'envoi du média, pas la propagation du son entre téléphones.
@MainActor
enum ScriptedMaster {
    static func run(_ s: NearbySlave) async {
        guard !s.simulated else { return }
        s.beginSimulation()
        func send(_ json: String) { s.receive(Data(json.utf8), tRxNs: MonoClock.nowNs()) }
        func pause(_ seconds: Double) async { try? await Task.sleep(nanoseconds: UInt64(seconds * 1_000_000_000)) }

        send(#"{"type":"hello","deviceId":"master-ci","name":"Maître simulé (CI)","role":"SAISIE_MAITRE","timeBaseId":"tb-master","proto":2}"#)
        send("{\"type\":\"ping\",\"seq\":1,\"tMasterTxNs\":\(MonoClock.nowNs())}")
        send(#"{"type":"visit_bind","siteId":"site-ci","visitId":"visite-ci","siteName":"Site fictif"}"#)
        send(#"{"type":"start","captureId":"cap-test","tMasterNs":1}"#)
        send(#"{"type":"clock_info","offsetNs":-1500000,"uncertaintyNs":2500000,"timeBaseId":"tb-master"}"#)
        await pause(1)
        send(#"{"type":"sync_round","roundId":"top-ci","tMasterNs":1,"windowMs":5000,"counter":3}"#)
        var waited = 0.0
        while waited < 120 && (s.roundBusy || waited < 1) { await pause(0.5); waited += 0.5 }
        send("{\"type\":\"ping\",\"seq\":2,\"tMasterTxNs\":\(MonoClock.nowNs())}")
        send(#"{"type":"stop","captureId":"cap-test","tMasterNs":2}"#)
        await pause(2)
        send(#"{"type":"visit_end","visitId":"visite-ci"}"#)
        await pause(1)
    }
}
