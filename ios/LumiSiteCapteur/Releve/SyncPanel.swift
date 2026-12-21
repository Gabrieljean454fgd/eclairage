import SwiftUI

/// Synchro (côté Apple : esclave seulement) : état de la connexion au maître Android, activer / arrêter, capteurs de l'appareil.
/// Utilisé par l'onglet Synchro d'un relevé et par l'écran Sync de l'accueil.
struct SyncPanel: View {
    @EnvironmentObject var sync: NearbySlave
    @EnvironmentObject var nav: AppNav
    @EnvironmentObject var theme: ThemeModel

    var body: some View {
        let connected = sync.stateText.contains("connecté au maître")
        VStack(alignment: .leading, spacing: 8) {
            Text("Réseau local (Nearby, sans cloud). Le maître Android fait le relevé ; cet appareil est esclave : il envoie horodatages et médias.")
                .font(.footnote)
            Text("Mode : Captation-synchro (esclave)").font(.headline).accessibilityIdentifier("synchro_mode")
            Text(sync.active ? sync.stateText : "Synchro arrêtée")
                .font(.subheadline.weight(.medium))
                .padding(10).frame(maxWidth: .infinity, alignment: .leading)
                .background(RoundedRectangle(cornerRadius: 10).fill((connected ? Color.green : Color.orange).opacity(0.2)))
                .foregroundColor(connected ? .green : .orange)
                .accessibilityIdentifier("synchro_etat")
            Text("Connexion : " + (sync.masterName ?? "aucun maître")).accessibilityIdentifier("synchro_esclave_connexion")
            Button {
                if sync.active { sync.stop() } else { sync.start() }
            } label: { Text(sync.active ? "Arrêter la synchro" : "Activer la synchro").frame(maxWidth: .infinity) }
                .buttonStyle(.borderedProminent).tint(sync.active ? Color.red : theme.accent).controlSize(.large)
                .accessibilityIdentifier(sync.active ? "synchro_arreter" : "synchro_activer")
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
            Text("Journal de la synchro (le plus récent en haut)").font(.subheadline.weight(.semibold)).padding(.top, 4)
            if sync.journal.isEmpty { Text("—").foregroundStyle(.secondary) }
            ForEach(Array(sync.journal.prefix(5).enumerated()), id: \.offset) { _, l in Text(l).font(.caption.monospaced()) }
            Button("Captation et capteurs…") { nav.showCapteur = true }.buttonStyle(OutlinedStyle())
                .accessibilityIdentifier("synchro_captation")
        }
    }
}
