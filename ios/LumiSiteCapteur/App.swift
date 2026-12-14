import SwiftUI

@main
struct LumiSiteCapteurApp: App {
    @StateObject private var engine = CaptureEngine()
    @StateObject private var releve = ReleveStore()
    var body: some Scene {
        WindowGroup {
            RootView()
                .environmentObject(engine).environmentObject(engine.nearby).environmentObject(releve)
        }
    }
}

/// Deux onglets : « Relevé » (saisie : catalogue, plan, fiche objet, compteurs, partage) et « Capteur » (captation esclave, inchangée).
struct RootView: View {
    @EnvironmentObject var engine: CaptureEngine
    @EnvironmentObject var sync: NearbySlave
    @EnvironmentObject var releve: ReleveStore

    var body: some View {
        TabView {
            ReleveView()
                .tabItem { Label("Relevé", systemImage: "doc.text") }
            ContentView()
                .tabItem { Label("Capteur", systemImage: "dot.radiowaves.left.and.right") }
        }
        .onAppear {
            // Les images du mode mesure portent l'objet sélectionné dans le relevé (objet_lie).
            releve.onSelectionChanged = { [weak engine] id in engine?.linkImages(toObject: id) }
            // La synchro (Nearby) démarre dès l'ouverture de l'application, quel que soit l'onglet affiché.
            engine.refreshSessions()
            if !sync.active && !UITestMode.on { sync.start() }
        }
    }
}

struct ShareItem: Identifiable { let id = UUID(); let url: URL }

struct ContentView: View {
    @EnvironmentObject var engine: CaptureEngine
    @EnvironmentObject var sync: NearbySlave
    @State private var share: ShareItem?

    var body: some View {
        NavigationStack {
            List {
                Section {
                    Text("Version \(AppVersion.text)").font(.footnote.monospaced()).foregroundStyle(.secondary)
                }
                Section("Synchro (esclave)") {
                    Text(sync.stateText).font(.headline)
                        .foregroundStyle(sync.stateText.contains("connecté au maître") ? .green : .orange)
                    if let m = sync.masterName { Text("Maître : \(m)").font(.footnote) }
                    Toggle("Rejoindre le maître (Nearby)", isOn: Binding(get: { sync.active }, set: { $0 ? sync.start() : sync.stop() }))
                    Text("Même réseau Wi-Fi que le maître Android (ou son partage de connexion), Bluetooth et localisation activés.")
                        .font(.caption).foregroundStyle(.secondary)
                }
                Section {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(engine.running ? "Captation en cours" : "Prêt").font(.title2.bold())
                            .foregroundStyle(engine.running ? .green : .primary)
                        Text("Appareil : \(engine.deviceId) · id acoustique \(engine.acousticHex)").font(.footnote)
                        if let s = engine.startedAt, engine.running {
                            TimelineView(.periodic(from: .now, by: 1)) { ctx in
                                let d = Int(ctx.date.timeIntervalSince(s))
                                Text("Durée : \(d / 60) min \(d % 60) s")
                            }
                        }
                        Text("Trames : \(engine.frames) · \(engine.gnssText) · Chirps émis : \(engine.chirps)").font(.footnote)
                        Text(engine.arkitText).font(.footnote)
                        if let e = engine.lastError { Text(e).foregroundStyle(.red).font(.footnote) }
                    }
                    if engine.running {
                        if let name = engine.currentVisitName { Text(name).font(.headline) }
                    } else {
                        TextField("Nom de la visite (facultatif)", text: $engine.nextVisitName)
                    }
                    Button(engine.running ? "Arrêter la captation" : "Démarrer la captation") {
                        engine.running ? engine.stop() : engine.start()
                    }
                    .buttonStyle(.borderedProminent).tint(engine.running ? .red : .blue)
                    Toggle("Pose ARKit (caméra + LiDAR)", isOn: $engine.arkitEnabled).disabled(engine.running)
                    Toggle("Mode mesure (aperçu + 1 image/s)", isOn: $engine.measureMode).disabled(!engine.arkitEnabled)
                    if engine.measureMode && engine.running, let session = engine.previewSession {
                        ARPreview(session: session).frame(height: 360)
                        Text(engine.arkitText).font(.headline)
                        Text("Gardez l'application à l'écran. Devant chaque cible : arrêt 2 s à environ 1 m.").font(.caption)
                    }
                    if engine.lidarSupported {
                        Button(engine.lidarActive ? "Arrêter la séquence LiDAR" : "Démarrer une séquence LiDAR (sur la cible)") { engine.toggleLidarSequence() }
                            .buttonStyle(.borderedProminent).tint(engine.lidarActive ? .red : .purple)
                            .disabled(!engine.running || !engine.arkitEnabled)
                        Text(engine.lidarText + " · tournez lentement sur vous-même, portée ≈ 5 m").font(.footnote)
                    }
                    if !sync.stateText.contains("connecté au maître") {
                        Button("Top de synchro manuel (sans maître)") { engine.emitChirp() }
                            .buttonStyle(.bordered).disabled(!engine.running)
                    }
                } header: { Text("Captation") } footer: {
                    Text("Connecté au maître, les tops de synchro sont automatiques : l'iPhone émet son chirp + identifiant quand le maître lance un top. Le maître peut aussi démarrer et arrêter la captation.")
                }
                Section("Capteurs") {
                    ForEach(Array(sync.sensors.enumerated()), id: \.offset) { _, s in
                        let present = s["present"] as? Bool ?? false, active = s["active"] as? Bool ?? false
                        HStack {
                            Text(s["label"] as? String ?? "?")
                            Spacer()
                            Text(!present ? "absent" : active ? "actif" : "présent").foregroundStyle(active ? .green : .secondary)
                        }
                        .font(.footnote)
                        if let d = s["detail"] as? String { Text(d).font(.caption2).foregroundStyle(.secondary) }
                    }
                }
                Section("Journal (le plus récent en haut)") {
                    if sync.journal.isEmpty { Text("—").foregroundStyle(.secondary) }
                    ForEach(Array(sync.journal.prefix(60).enumerated()), id: \.offset) { _, l in Text(l).font(.caption.monospaced()) }
                }
                Section("Visites enregistrées") {
                    if let p = engine.exportProgress {
                        VStack(alignment: .leading) {
                            Text("Export en cours : \(Int(p * 100)) %").font(.headline)
                            ProgressView(value: p)
                        }
                    }
                    if engine.sessions.isEmpty { Text("Aucune").foregroundStyle(.secondary) }
                    ForEach(engine.sessions) { visit in
                        HStack {
                            VStack(alignment: .leading) {
                                if let name = visit.name { Text(name) }
                                Text(visit.stampText).font(.footnote.monospaced())
                                Text("iPhone · build \(AppVersion.build)").font(.caption2).foregroundStyle(.secondary)
                            }
                            Spacer()
                            if engine.exportProgress != nil && engine.exportLabel == visit.stampText {
                                Text("\(Int((engine.exportProgress ?? 0) * 100)) %").font(.footnote.monospacedDigit())
                            } else {
                                Button("Partager") { Task { if let z = await engine.exportZip(visit) { share = ShareItem(url: z) } } }
                                    .disabled(engine.running || engine.exportProgress != nil)
                            }
                        }
                    }
                }
            }
            .navigationTitle("LumiSite Capteur")
            .sheet(item: $share) { item in ActivityView(items: [item.url]) }
            .onAppear { engine.refreshSessions(); if !sync.active && !UITestMode.on { sync.start() } }
        }
    }
}

struct ActivityView: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController { UIActivityViewController(activityItems: items, applicationActivities: nil) }
    func updateUIViewController(_ vc: UIActivityViewController, context: Context) {}
}
