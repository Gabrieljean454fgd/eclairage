import SwiftUI

@main
struct LumiSiteCapteurApp: App {
    @StateObject private var engine = CaptureEngine()
    var body: some Scene {
        WindowGroup { ContentView().environmentObject(engine) }
    }
}

struct ShareItem: Identifiable { let id = UUID(); let url: URL }

struct ContentView: View {
    @EnvironmentObject var engine: CaptureEngine
    @State private var share: ShareItem?

    var body: some View {
        NavigationStack {
            List {
                Section {
                    VStack(alignment: .leading, spacing: 8) {
                        Text(engine.running ? "Captation en cours" : "Prêt").font(.title2.bold())
                            .foregroundStyle(engine.running ? .green : .primary)
                        Text("Appareil : \(engine.deviceId)").font(.footnote)
                        if let s = engine.startedAt, engine.running {
                            TimelineView(.periodic(from: .now, by: 1)) { ctx in
                                Text("Durée : \(Int(ctx.date.timeIntervalSince(s)) / 60) min \(Int(ctx.date.timeIntervalSince(s)) % 60) s")
                            }
                        }
                        Text("Trames : \(engine.frames) · \(engine.gnssText) · Tops : \(engine.chirps)").font(.footnote)
                        if let e = engine.lastError { Text(e).foregroundStyle(.red).font(.footnote) }
                    }
                    Button(engine.running ? "Arrêter la captation" : "Démarrer la captation") {
                        engine.running ? engine.stop() : engine.start()
                    }
                    .buttonStyle(.borderedProminent).tint(engine.running ? .red : .blue)
                    Button("Top de synchro (chirp)") { engine.emitChirp() }
                        .buttonStyle(.bordered).disabled(!engine.running)
                } footer: {
                    Text("Faites un top de synchro au début et à la fin de la visite, près du téléphone maître qui enregistre aussi : le recalage des horloges se fait au bureau à partir des chirps.")
                }
                Section("Visites enregistrées") {
                    if engine.sessions.isEmpty { Text("Aucune").foregroundStyle(.secondary) }
                    ForEach(engine.sessions, id: \.self) { dir in
                        HStack {
                            Text(dir.lastPathComponent).font(.footnote.monospaced())
                            Spacer()
                            Button("Partager") { if let z = engine.zip(dir) { share = ShareItem(url: z) } }
                                .disabled(engine.running)
                        }
                    }
                }
            }
            .navigationTitle("LumiSite Capteur")
            .sheet(item: $share) { item in ActivityView(items: [item.url]) }
            .onAppear { engine.refreshSessions() }
        }
    }
}

struct ActivityView: UIViewControllerRepresentable {
    let items: [Any]
    func makeUIViewController(context: Context) -> UIActivityViewController { UIActivityViewController(activityItems: items, applicationActivities: nil) }
    func updateUIViewController(_ vc: UIActivityViewController, context: Context) {}
}
