import LumiSiteCore
import SwiftUI
import UniformTypeIdentifiers

/// Onglet « Relevé » : liste des visites, puis la visite ouverte (plan à gauche et panneau à droite sur iPad ; plan au-dessus sur iPhone).
struct ReleveView: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var engine: CaptureEngine

    var body: some View {
        NavigationStack {
            Group {
                if store.visit == nil { VisitListView() } else { VisitScreen() }
            }
            .navigationTitle(store.visit.map { $0.header.name } ?? "Relevé")
            .navigationBarTitleDisplayMode(.inline)
            .overlay(alignment: .bottom) { MessageBanner() }
        }
    }
}

/// Bandeau d'information (équivalent des messages d'Android) ; « Annuler » rétablit la dernière suppression.
struct MessageBanner: View {
    @EnvironmentObject var store: ReleveStore

    var body: some View {
        Group {
            if let m = store.message {
                HStack {
                    Text(m).font(.footnote)
                    if store.undoDeleteId != nil && m.hasPrefix("Relevé supprimé") {
                        Button("Annuler") { store.undoDelete() }.font(.footnote.bold())
                    }
                    Button { store.message = nil } label: { Image(systemName: "xmark") }
                }
                .padding(10)
                .background(.thickMaterial, in: RoundedRectangle(cornerRadius: 10))
                .padding(.bottom, 12)
                .transition(.opacity)
            }
        }
        .task(id: store.message) {
            guard store.message != nil else { return }
            try? await Task.sleep(nanoseconds: 6_000_000_000)
            if !Task.isCancelled { store.message = nil }
        }
    }
}

struct VisitListView: View {
    @EnvironmentObject var store: ReleveStore
    @State private var siteName = ""
    @State private var visitName = ""
    @State private var locating = false
    @State private var location = OneShotLocation()
    @State private var toDelete: ReleveVisit?

    var body: some View {
        List {
            Section("Nouvelle visite") {
                TextField("Nom du site", text: $siteName)
                TextField("Nom de la visite (facultatif)", text: $visitName)
                Button(locating ? "Position de l'appareil…" : "Créer la visite") {
                    locating = true
                    let loc = OneShotLocation()
                    location = loc
                    loc.request { origin in
                        locating = false
                        store.createVisit(siteName: siteName, visitName: visitName, origin: origin)
                        siteName = ""; visitName = ""
                    }
                }
                .buttonStyle(.borderedProminent)
                .disabled(locating || siteName.trimmingCharacters(in: .whitespaces).isEmpty)
                Text("L'origine du site est la position de l'appareil à la création (facultative : sans position, les objets restent en mètres sur le plan).")
                    .font(.caption).foregroundStyle(.secondary)
            }
            Section("Visites de relevé") {
                if store.visits.isEmpty { Text("Aucune").foregroundStyle(.secondary) }
                ForEach(store.visits) { v in
                    Button { store.open(v) } label: {
                        VStack(alignment: .leading) {
                            Text(v.name).foregroundColor(.primary)
                            Text("\(v.siteName) · \(v.dateText)").font(.footnote).foregroundStyle(.secondary)
                        }
                    }
                    .swipeActions { Button("Supprimer", role: .destructive) { toDelete = v } }
                }
            }
            if let e = store.catalogError { Section { Text(e).foregroundColor(.red) } }
            Section {
                Text("Catalogue \(store.catalog?.version ?? "—") · \(store.catalog?.items.count ?? 0) types · version \(AppVersion.text)")
                    .font(.footnote.monospaced()).foregroundStyle(.secondary)
            }
        }
        .confirmationDialog("Supprimer cette visite de l'appareil ?", isPresented: Binding(get: { toDelete != nil }, set: { if !$0 { toDelete = nil } }),
                            titleVisibility: .visible) {
            Button("Supprimer la visite", role: .destructive) { if let v = toDelete { store.deleteVisit(v) }; toDelete = nil }
            Button("Annuler", role: .cancel) { toDelete = nil }
        } message: { Text("Les photos et le journal de la visite sont effacés ; partagez-la d'abord si besoin. Action irréversible.") }
        .onAppear { store.refreshVisits() }
    }
}

struct VisitScreen: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var engine: CaptureEngine
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var moving = false
    @State private var moveTarget: Enu?
    @State private var calibration: [CGPoint]?
    @State private var importing = false
    @State private var planName = ""
    @State private var distance = ""

    var body: some View {
        Group {
            if sizeClass == .regular {
                HStack(spacing: 0) {
                    VStack(spacing: 0) { planBar; plan }
                    Divider()
                    panel.frame(width: 430)
                }
            } else {
                VStack(spacing: 0) {
                    planBar
                    plan.frame(height: 300)
                    Divider()
                    panel
                }
            }
        }
        .toolbar {
            ToolbarItem(placement: .navigationBarLeading) { Button("Visites") { store.close() } }
            ToolbarItem(placement: .navigationBarTrailing) {
                Button(store.busy ? "Préparation…" : "Partager") { store.prepareShare() }.disabled(store.busy)
            }
        }
        .sheet(isPresented: Binding(get: { store.shareURL != nil }, set: { if !$0 { store.shareURL = nil } })) {
            if let u = store.shareURL { ActivityView(items: [u]) }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.pdf, .image]) { result in
            if case .success(let url) = result { store.importPlan(from: url, name: "") }
        }
        .onChange(of: store.selectedId) { _ in moving = false; moveTarget = nil }
        .onChange(of: store.planId) { _ in planName = store.plan?.name ?? ""; calibration = nil }
    }

    private var plan: some View {
        PlanView(store: store, moving: moving, moveTarget: $moveTarget, calibration: $calibration)
    }

    // MARK: Plans

    private var planBar: some View {
        VStack(alignment: .leading, spacing: 4) {
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 4) {
                    Text("Plan :").font(.footnote.weight(.medium))
                    Chip(title: "Grille", selected: store.planId == nil) { store.showPlan(nil) }
                    ForEach(store.plans) { p in Chip(title: p.name, selected: store.planId == p.id) { store.showPlan(p.id) } }
                    Button("Importer un plan…") { if UITestMode.on { store.importPlan(from: UITestMode.samplePlanURL(), name: "") } else { importing = true } }.buttonStyle(.bordered).font(.footnote)
                }
            }
            if let p = store.plan {
                if calibration != nil {
                    calibrationBar(p)
                } else {
                    HStack {
                        TextField("Nom du niveau", text: $planName).textFieldStyle(.roundedBorder).frame(maxWidth: 200)
                            .onSubmit { store.renamePlan(p.id, planName) }
                        Button("Échelle") { calibration = [] }.buttonStyle(.bordered)
                        Text(p.metresPerPixel.map { String(format: "1 px = %.1f cm", $0 * 100) } ?? "échelle non réglée")
                            .font(.caption).foregroundColor(p.metresPerPixel == nil ? .red : .secondary)
                    }
                    .onAppear { if planName.isEmpty { planName = p.name } }
                }
            }
        }
        .padding(.horizontal, 8).padding(.vertical, 4)
    }

    private func calibrationBar(_ p: PlanRef) -> some View {
        let pts = calibration ?? []
        return VStack(alignment: .leading, spacing: 4) {
            Text(pts.count < 2 ? "Échelle : touchez deux points de distance connue (\(pts.count)/2)." : "Distance réelle entre les deux points :")
                .font(.footnote)
            HStack {
                if pts.count == 2 {
                    TextField("Distance (m)", text: $distance).keyboardType(.decimalPad).textFieldStyle(.roundedBorder).frame(maxWidth: 140)
                    Button("Valider") {
                        let m = Double(distance.replacingOccurrences(of: ",", with: ".")) ?? 0
                        if let s = PlanRef.scale(from: (Double(pts[0].x), Double(pts[0].y)), to: (Double(pts[1].x), Double(pts[1].y)), metres: m) {
                            store.setScale(p.id, metresPerPixel: s)
                            calibration = nil; distance = ""
                            store.message = "Échelle réglée."
                        } else { store.message = "Distance invalide." }
                    }.buttonStyle(.borderedProminent)
                    Button("Reprendre") { calibration = [] }.buttonStyle(.bordered)
                }
                Button("Annuler") { calibration = nil; distance = "" }.buttonStyle(.bordered)
            }
        }
    }

    // MARK: Panneau

    private var panel: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                if let e = store.selected { SelectedPanel(store: store, event: e, moving: $moving, moveTarget: $moveTarget) }
                SurveyPanel()
                Divider()
                PlacedList()
                Divider()
                CountersView(counts: store.counts)
                if engine.running && engine.measureMode {
                    Text("Mode mesure actif : les images prises pendant qu'un objet est sélectionné portent son identifiant (objet_lie).")
                        .font(.caption).foregroundStyle(.secondary)
                }
            }
            .padding(8)
        }
    }
}

/// Saisie d'un nouveau relevé (SurveyPanel d'Android) : « Enregistrer le relevé », sélecteur du catalogue, détails, commentaire.
struct SurveyPanel: View {
    @EnvironmentObject var store: ReleveStore

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Button { store.saveSurvey() } label: { Text("Enregistrer le relevé").frame(maxWidth: .infinity) }
                .buttonStyle(.borderedProminent).disabled(!store.canSave)
            if !store.canSave {
                Text(store.draft.code == nil ? "Choisissez un type du catalogue." : "Touchez le plan à l'endroit de l'objet.")
                    .font(.caption).foregroundStyle(.secondary)
            } else if let p = store.picked {
                Text(String(format: "Point touché : E %.2f, N %.2f m", p.e, p.n)).font(.caption)
            }
            Text("Relevé : type du catalogue \(store.catalog?.version ?? "—"), point touché sur le plan.").font(.footnote.weight(.medium))
            CatalogPicker(store: store, selected: store.draft.code) { store.choose($0) }
            DetailsFormView(store: store, code: store.draft.code, values: Binding(get: { store.draft.values }, set: { store.draft.values = $0 }))
            TextField("Commentaire (facultatif)", text: Binding(get: { store.draft.note }, set: { store.draft.note = $0 }))
                .textFieldStyle(.roundedBorder)
            Label("Position manuelle (point touché sur le plan)", systemImage: "checkmark.square").font(.footnote)
        }
    }
}

/// « Déjà implanté (n) » : toucher une ligne sélectionne l'objet, la corbeille le supprime (« Annuler » le rétablit).
struct PlacedList: View {
    @EnvironmentObject var store: ReleveStore

    private func subtitle(_ e: SurveyEvent) -> String {
        let d = e.payload?.details
        var parts: [String] = []
        if let n = d?.niveau { parts.append(n) }
        if let p = d?.piece { parts.append(p) }
        if let q = d?.quantite, q > 1 { parts.append("×\(q)") }
        return parts.joined(separator: " · ")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 2) {
            Text("Déjà implanté (\(store.current.count))").font(.subheadline.weight(.semibold))
            if store.current.isEmpty { Text("Rien d'implanté sur ce relevé").font(.caption) }
            ForEach(store.current.reversed(), id: \.id) { e in
                HStack {
                    Button { store.select(e.id) } label: {
                        VStack(alignment: .leading, spacing: 0) {
                            Text("• \(store.label(of: e))" + (e.note.map { " · \($0)" } ?? ""))
                                .foregroundColor(e.id == store.selectedId ? .accentColor : .primary)
                            let s = subtitle(e)
                            if !s.isEmpty { Text(s).font(.caption).foregroundStyle(.secondary) }
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(.vertical, 6)
                    }
                    .buttonStyle(.plain)
                    Button { store.delete(e.id) } label: { Text("🗑") }.buttonStyle(.bordered).accessibilityLabel("Supprimer")
                }
            }
        }
    }
}
