import LumiSiteCore
import SwiftUI

/// Synchro (comme l'écran Sync d'Android) : choix du rôle (« Saisie (maître) » ou « Captation-synchro (esclave) »), puis les quatre
/// états séparés (connexion, alignement temporel, capture, repère spatial), le bandeau de connexion, les tops, les médias et le journal.
/// Utilisé par l'onglet Synchro d'un relevé et par l'écran Sync de l'accueil.
struct SyncPanel: View {
    @EnvironmentObject var sync: NearbySlave
    @EnvironmentObject var master: NearbyMaster
    @EnvironmentObject var nav: AppNav
    @EnvironmentObject var theme: ThemeModel

    private static let vert = Color(red: 0.18, green: 0.49, blue: 0.20)
    private static let orange = Color(red: 0.94, green: 0.42, blue: 0.0)
    private static let rouge = Color(red: 0.69, green: 0.0, blue: 0.13)

    private func color(_ l: SyncDisplay.Level) -> Color { l == .ok ? Self.vert : l == .wait ? Self.orange : Self.rouge }

    var body: some View {
        let slaveConnected = sync.stateText.contains("connecté au maître")
        VStack(alignment: .leading, spacing: 8) {
            Text("Réseau local (Nearby, sans cloud). Cet appareil peut être maître (il dirige le relevé) ou esclave (il envoie horodatages et médias).")
                .font(.footnote)
            roleChoice(slaveConnected: slaveConnected)
            if master.active { masterSection } else { slaveSection(connected: slaveConnected) }
            Button("Captation et capteurs…") { nav.showCapteur = true }.buttonStyle(OutlinedStyle())
                .accessibilityIdentifier("synchro_captation")
        }
    }

    // MARK: - Choix du rôle

    @ViewBuilder private func roleChoice(slaveConnected: Bool) -> some View {
        let waiting = sync.active && !slaveConnected
        if !master.active && (!sync.active || waiting) {
            if waiting {
                Text("En attente d'un maître : cet appareil devient esclave dès qu'un maître démarre. Pour diriger le relevé depuis cet appareil, touchez « Saisie (maître) ».")
                    .font(.footnote).foregroundStyle(.secondary).accessibilityIdentifier("synchro_attente_maitre")
            }
            HStack(spacing: 8) {
                Button { master.start() } label: { Text("Saisie (maître)").frame(maxWidth: .infinity) }
                    .buttonStyle(.borderedProminent).tint(theme.accent).controlSize(.large)
                    .accessibilityIdentifier("synchro_mode_maitre")
                if !sync.active {
                    Button { sync.start() } label: { Text("Captation-synchro (esclave)").frame(maxWidth: .infinity) }
                        .buttonStyle(OutlinedStyle()).accessibilityIdentifier("synchro_mode_esclave")
                }
            }
        }
    }

    private func banner(_ b: SyncDisplay.Banner) -> some View {
        Text(b.text)
            .font(.subheadline.weight(.semibold))
            .padding(10).frame(maxWidth: .infinity, alignment: .leading)
            .background(RoundedRectangle(cornerRadius: 10).fill(color(b.level).opacity(0.14)))
            .foregroundColor(color(b.level))
            .accessibilityIdentifier("synchro_bandeau_connexion")
    }

    // MARK: - Esclave

    @ViewBuilder private func slaveSection(connected: Bool) -> some View {
        if sync.active { Text("Mode : Captation-synchro (esclave)").font(.headline).accessibilityIdentifier("synchro_mode") }
        if sync.active {
            TimelineView(.periodic(from: .now, by: 1)) { _ in
                let age: Int64? = sync.lastPingNs > 0 ? max(0, (MonoClock.nowNs() - sync.lastPingNs) / 1_000_000_000) : nil
                banner(SyncDisplay.slaveBanner(masterName: connected ? sync.masterName : nil, lastPingAgeS: age))
            }
            Text(sync.stateText).font(.caption).foregroundStyle(.secondary).accessibilityIdentifier("synchro_etat")
        } else {
            Text("Synchro arrêtée").font(.subheadline.weight(.medium)).foregroundColor(Self.orange).accessibilityIdentifier("synchro_etat")
        }
        Text("Connexion : " + (sync.masterName ?? "aucun maître")).accessibilityIdentifier("synchro_esclave_connexion")
        Text("Alignement temporel : calculé par le maître (pings reçus)" + (sync.lastPingNs > 0 ? "" : " · aucun ping reçu"))
            .accessibilityIdentifier("synchro_esclave_alignement")
        Text("Capture : " + sync.captureLabel).font(.headline).accessibilityIdentifier("synchro_esclave_capture")
        Text("Repère spatial : non partagé (horodatage seul)").font(.footnote).accessibilityIdentifier("synchro_esclave_repere")
        if sync.active {
            Button { sync.stop() } label: { Text("Arrêter la synchro").frame(maxWidth: .infinity) }
                .buttonStyle(OutlinedStyle()).accessibilityIdentifier("synchro_arreter")
        }
        Text("Même réseau Wi-Fi que le maître (ou son partage de connexion), Bluetooth et localisation activés. Les tops de synchro sont lancés depuis le maître ; cet appareil répond par son chirp.")
            .font(.caption).foregroundStyle(.secondary)
        Text("Tops et médias").font(.subheadline.weight(.semibold)).padding(.top, 4)
        Text(sync.roundText).font(.footnote).accessibilityIdentifier("synchro_dernier_top")
        Text(sync.mediaText).font(.footnote).accessibilityIdentifier("synchro_media")
        Text(sync.archiveText).font(.footnote).accessibilityIdentifier("synchro_archive")
        if UITestMode.on {
            // Maître scripté de la CI : rejoue une séance complète sans réseau ni micro (voir ScriptedMaster).
            Button("Simuler un maître (test)") { Task { await ScriptedMaster.run(sync) } }
                .buttonStyle(OutlinedStyle()).accessibilityIdentifier("synchro_simuler_maitre")
            if !sync.sentTypes.isEmpty {
                Text("Envoyé au maître : " + sync.sentTypes.reduce(into: [String]()) { if !$0.contains($1) { $0.append($1) } }.joined(separator: ", "))
                    .font(.caption).accessibilityIdentifier("synchro_messages_envoyes")
            }
        }
        Text("Capteurs de ce téléphone").font(.subheadline.weight(.semibold)).padding(.top, 4).accessibilityIdentifier("synchro_capteurs")
        if sync.sensors.isEmpty { Text("Disponibles quand la synchro est active.").font(.footnote).foregroundStyle(.secondary) }
        ForEach(Array(sync.sensors.enumerated()), id: \.offset) { _, s in
            let present = s["present"] as? Bool ?? false, active = s["active"] as? Bool ?? false
            HStack {
                Text(s["label"] as? String ?? "?")
                Spacer()
                Text(!present ? "absent" : active ? "actif" : "présent").foregroundStyle(active ? .green : .secondary)
            }
            .font(.footnote)
        }
        journalView(sync.journal, id: "synchro_journal")
    }

    // MARK: - Maître

    @ViewBuilder private var masterSection: some View {
        let s = master.summary
        Text("Mode : Saisie (maître)").font(.headline).accessibilityIdentifier("synchro_mode_actif")
        TimelineView(.periodic(from: .now, by: 1)) { _ in banner(SyncDisplay.masterBanner(master.peers)) }
        if master.radio.localizedCaseInsensitiveContains("impossible") || master.radio.localizedCaseInsensitiveContains("refusée") {
            Text(master.radio).font(.footnote).foregroundColor(Self.rouge).accessibilityIdentifier("synchro_radio")
        }
        Text(s.text).font(.title3.weight(.semibold)).foregroundColor(s.allSynced ? Self.vert : Self.rouge).accessibilityIdentifier("synchro_resume")
        Text(s.allSynced ? "synchronisé" : "non synchronisé").foregroundColor(s.allSynced ? Self.vert : Self.rouge).accessibilityIdentifier("synchro_etat_global")
        Button { Task { await master.masterRound() } } label: { Text("Lancer un top de synchro (tous les téléphones émettent)").frame(maxWidth: .infinity) }
            .buttonStyle(.borderedProminent).tint(theme.accent).controlSize(.large)
            .disabled(master.roundBusy || s.connected == 0).accessibilityIdentifier("synchro_top")
        Text(s.connected == 0
             ? "Aucun esclave connecté : le top attend au moins un appareil en « Captation-synchro (esclave) »."
             : (master.roundText ?? "Chaque appareil écoute \(NearbyMaster.windowMs / 1000) s et émet son chirp ; le décalage s'affiche par appareil."))
            .font(.footnote).accessibilityIdentifier("synchro_top_etat")
        sceneActive
        if master.capturing {
            Button { master.stopCapture() } label: { Text("Arrêter la capture").frame(maxWidth: .infinity) }
                .buttonStyle(OutlinedStyle()).accessibilityIdentifier("synchro_arreter_captures")
        } else {
            Button { master.startCapture() } label: { Text("Reprendre la capture").frame(maxWidth: .infinity) }
                .buttonStyle(.borderedProminent).tint(theme.accent).accessibilityIdentifier("synchro_demarrer_captures")
        }
        TimelineView(.periodic(from: .now, by: 1)) { _ in
            VStack(alignment: .leading, spacing: 8) {
                ForEach(Array(master.peers.enumerated()), id: \.offset) { i, p in peerCard(p, i, nowNs: MonoClock.nowNs()) }
            }
        }
        Text("Médias reçus").font(.subheadline.weight(.semibold)).padding(.top, 4)
        if master.mediaLines.isEmpty { Text("Aucun média reçu").font(.footnote).foregroundStyle(.secondary).accessibilityIdentifier("synchro_medias_recus") }
        ForEach(Array(master.mediaLines.enumerated()), id: \.offset) { _, l in Text(l).font(.footnote).accessibilityIdentifier("synchro_medias_recus") }
        Text(master.archiveText).font(.footnote).accessibilityIdentifier("synchro_archive_maitre")
        if UITestMode.on, !master.sentTypes.isEmpty {
            Text("Envoyé aux esclaves : " + master.sentTypes.reduce(into: [String]()) { if !$0.contains($1) { $0.append($1) } }.joined(separator: ", "))
                .font(.caption).accessibilityIdentifier("synchro_messages_envoyes_maitre")
        }
        Button { master.stop() } label: { Text("Arrêter la synchro").frame(maxWidth: .infinity) }
            .buttonStyle(OutlinedStyle()).accessibilityIdentifier("synchro_arreter")
        journalView(master.journal, id: "synchro_journal_maitre")
    }

    /// « Scène active » : les esclaves avec leur capture, leurs médias reçus et leurs capteurs actifs.
    @ViewBuilder private var sceneActive: some View {
        let live = master.peers.filter { $0.link != .lost }
        Text("Scène active").font(.subheadline.weight(.semibold))
        if live.isEmpty {
            Text("Scène active : aucun esclave. Lancez « Captation-synchro (esclave) » sur l'autre appareil, à quelques mètres, localisation activée.")
                .font(.footnote).foregroundColor(Self.rouge).accessibilityIdentifier("synchro_scene_active")
        } else {
            VStack(alignment: .leading, spacing: 2) {
                ForEach(Array(live.enumerated()), id: \.offset) { _, p in
                    let actifs = p.sensors.filter(\.active).map(\.label).joined(separator: ", ")
                    Text("\(p.name) · esclave (captation) · capture \(p.capture.label) · \(p.media) média(s) reçu(s) · capteurs : \(actifs.isEmpty ? "non reçus" : actifs)")
                        .font(.caption)
                }
            }
            .accessibilityElement(children: .combine).accessibilityIdentifier("synchro_scene_active")
        }
    }

    /// Carte d'un esclave : nom, puis ses quatre états (connexion, alignement temporel, capture, repère spatial), ping et dernier message.
    private func peerCard(_ p: Peer, _ i: Int, nowNs: Int64) -> some View {
        let age: Int64? = p.lastHeardNs > 0 ? max(0, (nowNs - p.lastHeardNs) / 1_000_000_000) : nil
        return VStack(alignment: .leading, spacing: 3) {
            Text(p.name).font(.subheadline.weight(.semibold)).accessibilityIdentifier("synchro_esclave_\(i + 1)")
            Text("Connexion : \(p.link.label)").foregroundColor(p.link == .lost ? Self.rouge : .primary)
                .accessibilityIdentifier("synchro_esclave_\(i + 1)_connexion")
            Text("Alignement temporel : " + (p.clock == .aligned ? SyncDisplay.alignmentText(offsetNs: p.offsetNs, uncertaintyNs: p.uncertaintyNs) : p.clock.label))
                .accessibilityIdentifier("synchro_esclave_\(i + 1)_alignement")
            Text("Capture : " + (p.link == .lost ? "inconnue (perdu)" : p.capture.label) + (p.media > 0 ? " · \(p.media) média(s)" : ""))
                .accessibilityIdentifier("synchro_esclave_\(i + 1)_capture")
            Text("Repère spatial : \(p.frameLabel)").font(.footnote).accessibilityIdentifier("synchro_esclave_\(i + 1)_repere")
            Text("Ping : " + (age.map { "\($0) s" } ?? "aucun")).font(.footnote.weight(.semibold)).accessibilityIdentifier("synchro_esclave_\(i + 1)_ping")
            Text("Dernier message : " + (age.map { "il y a \($0) s" } ?? "aucun reçu")
                 + " (ping toutes les \(MasterMesh.pingPeriodNs / 1_000_000_000) s, perdu après \(MasterMesh.lostAfterNs / 1_000_000_000) s)")
                .font(.caption).accessibilityIdentifier("synchro_esclave_\(i + 1)_dernier")
            if let a = p.audio {
                Text("Top : " + a.text(p.name)).foregroundColor(a.offsetNs != nil ? Self.vert : Self.rouge)
                    .accessibilityIdentifier("synchro_esclave_\(i + 1)_top")
            }
            if !p.sensors.isEmpty {
                let actifs = p.sensors.filter(\.active).map(\.label).joined(separator: ", ")
                Text("Capteurs : " + (actifs.isEmpty ? "aucun actif" : actifs)).font(.footnote)
            }
        }
        .padding(10).frame(maxWidth: .infinity, alignment: .leading)
        .background(RoundedRectangle(cornerRadius: 10).fill(Color.gray.opacity(0.12)))
    }

    @ViewBuilder private func journalView(_ lines: [String], id: String) -> some View {
        Text("Journal de la synchro (le plus récent en haut)").font(.subheadline.weight(.semibold)).padding(.top, 4)
        if lines.isEmpty { Text("—").foregroundStyle(.secondary) }
        VStack(alignment: .leading, spacing: 2) {
            ForEach(Array(lines.prefix(master.active ? 8 : 5).enumerated()), id: \.offset) { _, l in Text(l).font(.caption.monospaced()) }
        }
        .accessibilityIdentifier(id)
    }
}
