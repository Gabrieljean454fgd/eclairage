import LumiSiteCore
import SwiftUI
import UniformTypeIdentifiers

/// Onglets de la barre d'actions, dans l'ordre d'Android : Synchro, Calibrer, Relevé, Annoter, Recaler, Export, puis Terminer.
enum VisitTab: String, CaseIterable {
    case synchro, calibrer, releve, annoter, recaler, export
    var emoji: String {
        switch self {
        case .synchro: return "🔊"
        case .calibrer: return "🎯"
        case .releve: return "📍"
        case .annoter: return "✏️"
        case .recaler: return "🧭"
        case .export: return "📤"
        }
    }
    var title: String {
        switch self {
        case .synchro: return "Synchro"
        case .calibrer: return "Calibrer"
        case .releve: return "Relevé"
        case .annoter: return "Annoter"
        case .recaler: return "Recaler"
        case .export: return "Export"
        }
    }
}

/// Visite ouverte : plan (ou grille) et son bandeau en haut, panneau de l'onglet courant, barre d'actions fixe en bas.
/// iPad : plan à gauche, panneau à droite ; iPhone : plan au-dessus du panneau.
struct VisitShell: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var theme: ThemeModel
    @EnvironmentObject var nav: AppNav
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var tab: VisitTab = .releve
    @State private var moving = false
    @State private var moveTarget: Enu?
    @State private var calibration: [CGPoint]?
    @State private var importing = false
    @State private var planName = ""
    @State private var distance = ""

    var body: some View {
        VStack(spacing: 0) {
            GeometryReader { geo in
                if sizeClass == .regular {
                    HStack(spacing: 0) {
                        planArea
                        Divider()
                        panel.frame(width: 430)
                    }
                } else {
                    VStack(spacing: 0) {
                        planArea.frame(height: max(250, geo.size.height * 0.44))
                        Divider()
                        panel
                    }
                }
            }
            ActionBar(tab: $tab) { store.close(); nav.screen = .accueil }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.pdf, .image]) { result in
            if case .success(let url) = result { store.importPlan(from: url, name: "") }
        }
        .onChange(of: store.selectedId) { _ in moving = false; moveTarget = nil }
        .onChange(of: store.planId) { _ in planName = store.plan?.name ?? ""; calibration = nil }
    }

    // MARK: Plan

    private var planArea: some View {
        VStack(spacing: 0) {
            planBar
            ZStack(alignment: .top) {
                PlanView(store: store, moving: moving, moveTarget: $moveTarget, calibration: $calibration)
                if let p = store.plan, p.metresPerPixel == nil, calibration == nil { scaleBanner }
            }
        }
    }

    /// Plan : importer (toujours visible), choisir le fond, régler l'échelle.
    private var planBar: some View {
        VStack(alignment: .leading, spacing: 4) {
            HStack(spacing: 6) {
                Button {
                    if UITestMode.on { store.importPlan(from: UITestMode.samplePlanURL(), name: "") } else { importing = true }
                } label: { Label("Importer un plan…", systemImage: "doc.badge.plus").lineLimit(1) }
                    .buttonStyle(.bordered).buttonBorderShape(.capsule).font(.footnote)
                    .accessibilityIdentifier("plan_importer")
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 4) {
                        Text("Fond :").font(.footnote.weight(.medium))
                        if store.osmFrame != nil { Chip(title: "OSM", selected: store.planId == nil && store.showOSM) { store.showOSMBase() } }
                        Chip(title: "Grille", selected: store.planId == nil && !store.showOSM) { store.showPlan(nil) }
                        ForEach(store.plans) { p in Chip(title: p.name, selected: store.planId == p.id) { store.showPlan(p.id) } }
                    }
                }
            }
            if let p = store.plan {
                if calibration != nil {
                    calibrationBar(p)
                } else {
                    HStack {
                        TextField("Nom du niveau", text: $planName).textFieldStyle(.roundedBorder).frame(maxWidth: 170)
                            .onSubmit { store.renamePlan(p.id, planName) }
                        Button("Échelle") { calibration = [] }.buttonStyle(.bordered).buttonBorderShape(.capsule)
                            .accessibilityIdentifier("plan_echelle")
                        Text(p.metresPerPixel.map { String(format: "1 px = %.1f cm", $0 * 100) } ?? "échelle non réglée")
                            .font(.caption).foregroundColor(p.metresPerPixel == nil ? .red : .secondary)
                    }
                    .onAppear { if planName.isEmpty { planName = p.name } }
                }
            } else {
                Text(store.showOSM ? "Fond OpenStreetMap : touchez la carte pour poser. Importez un plan PDF ou une image pour poser sur un plan à l'échelle." : "Sans plan : grille en mètres. Importez un plan PDF ou une image pour poser sur un plan à l'échelle.")
                    .font(.caption).foregroundStyle(.secondary)
            }
        }
        .padding(.horizontal, 8).padding(.vertical, 4)
    }

    /// Message clair : la pose est bloquée tant que l'échelle n'est pas réglée.
    private var scaleBanner: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("Échelle du plan non réglée : la pose est bloquée.").font(.footnote.weight(.semibold))
            Text("Touchez deux points dont vous connaissez la distance réelle (un mur, une porte), puis saisissez cette distance.").font(.caption)
            Button("Régler l'échelle") { calibration = [] }.buttonStyle(.borderedProminent).buttonBorderShape(.capsule).controlSize(.small)
                .accessibilityIdentifier("plan_regler_echelle")
        }
        .padding(8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.orange.opacity(0.92)).foregroundColor(.black)
        .accessibilityElement(children: .contain).accessibilityIdentifier("plan_echelle_bloquee")
    }

    private func calibrationBar(_ p: PlanRef) -> some View {
        let pts = calibration ?? []
        return VStack(alignment: .leading, spacing: 4) {
            Text(pts.count < 2 ? "Échelle : touchez deux points de distance connue (\(pts.count)/2)." : "Distance réelle entre les deux points :")
                .font(.footnote)
            HStack {
                if pts.count == 2 {
                    TextField("Distance (m)", text: $distance).keyboardType(.decimalPad).textFieldStyle(.roundedBorder).frame(maxWidth: 140)
                        .accessibilityIdentifier("plan_distance")
                    Button("Valider") {
                        let m = Double(distance.replacingOccurrences(of: ",", with: ".")) ?? 0
                        if let s = PlanRef.scale(from: (Double(pts[0].x), Double(pts[0].y)), to: (Double(pts[1].x), Double(pts[1].y)), metres: m) {
                            store.setScale(p.id, metresPerPixel: s)
                            calibration = nil; distance = ""
                            store.message = "Échelle réglée."
                        } else { store.message = "Distance invalide." }
                    }.buttonStyle(.borderedProminent).accessibilityIdentifier("plan_echelle_valider")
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
                switch tab {
                case .synchro: SyncPanel()
                case .calibrer: UnavailablePanel(title: "Calibrer")
                case .recaler: UnavailablePanel(title: "Recaler")
                case .export: ExportPanel()
                case .releve:
                    if let e = store.selected { SelectedPanel(store: store, event: e, moving: $moving, moveTarget: $moveTarget) }
                    SurveyPanel()
                    Divider()
                    PlacedList()
                    Divider()
                    CountersView(counts: store.counts)
                case .annoter:
                    AnnoterPanel(moving: $moving, moveTarget: $moveTarget)
                }
            }
            .padding(8)
        }
    }
}

/// Barre d'actions fixe (7 cellules égales : pictogramme + libellé), identifiants `session_*` comme les testTag d'Android.
struct ActionBar: View {
    @Binding var tab: VisitTab
    var onFinish: () -> Void
    @EnvironmentObject var theme: ThemeModel

    var body: some View {
        HStack(spacing: 0) {
            ForEach(VisitTab.allCases, id: \.self) { t in
                cell(t.emoji, t.title, id: "session_" + t.rawValue, selected: tab == t) { tab = t }
            }
            cell("⏹", "Terminer", id: "session_terminer_la_session", selected: false, action: onFinish)
        }
        .background(theme.surface.ignoresSafeArea(edges: .bottom))
    }

    private func cell(_ emoji: String, _ title: String, id: String, selected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 2) {
                Text(emoji).font(.system(size: 22))
                Text(title).font(.system(size: 11)).lineLimit(1).minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity, minHeight: 56)
            .background(selected ? theme.selected : Color.clear)
            .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(title).accessibilityIdentifier(id)
    }
}

/// Calibrer / Recaler : pas encore sur Apple, dit honnêtement.
struct UnavailablePanel: View {
    let title: String
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("\(title) : pas encore disponible sur Apple").font(.headline)
            Text("Le calibrage AR et le recalage attendent la stabilisation du calibrage Android (points revalidés en boucle, drapeaux décalés, recalage très long). Ils seront portés ensuite sur iPad et iPhone.")
                .font(.footnote)
            Text("En attendant, les objets se posent à la main sur le plan (onglet Relevé) : position manuelle, sans AR. Rien n'est perdu : ces relevés se calent plus tard côté Android.")
                .font(.footnote).foregroundStyle(.secondary)
        }
        .padding(10)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.orange.opacity(0.15))
        .accessibilityIdentifier("panneau_" + title.lowercased() + "_indisponible")
    }
}

/// Export : le zip de la visite, visible et utilisable depuis le relevé.
struct ExportPanel: View {
    @EnvironmentObject var store: ReleveStore

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Export de la visite").font(.headline)
            Text("\(store.current.count) objet(s) posé(s) · \(store.plans.count) plan(s)").font(.footnote)
                .accessibilityIdentifier("export_resume")
            Text("Le zip contient le journal, le site, les plans et les photos : le même dossier que relit Android (Réglages > Stockage > Réimporter).")
                .font(.footnote)
            Button { store.prepareShare() } label: {
                Text(store.busy ? "Préparation du zip…" : "Exporter la visite (zip)").frame(maxWidth: .infinity)
            }
            .buttonStyle(.borderedProminent).controlSize(.large).disabled(store.busy)
            .accessibilityIdentifier("export_visite")
            if store.busy { ProgressView() }
            if let info = store.exportInfo {
                Text(info).font(.footnote).foregroundStyle(.tint).accessibilityIdentifier("export_info")
            }
            if let last = store.lastExport, !store.busy {
                Button("Partager le dernier export") { store.shareURL = last }.buttonStyle(.bordered)
                    .accessibilityIdentifier("export_partager_dernier")
            }
            Text("La feuille de partage propose « Enregistrer dans Fichiers », AirDrop, Mail… Les visites sont aussi visibles dans l'app Fichiers > LumiSite Capteur.")
                .font(.caption).foregroundStyle(.secondary)
        }
    }
}

/// Annoter : sélectionner, déplacer, dupliquer, supprimer les objets posés (le mini-menu de la carte et les notes arrivent ensuite).
struct AnnoterPanel: View {
    @EnvironmentObject var store: ReleveStore
    @Binding var moving: Bool
    @Binding var moveTarget: Enu?

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Touchez un objet sur le plan ou dans la liste : son menu s'ouvre.").font(.footnote)
                .accessibilityIdentifier("session_annoter_aide")
            if let e = store.selected { SelectedPanel(store: store, event: e, moving: $moving, moveTarget: $moveTarget) }
            PlacedList()
        }
    }
}
