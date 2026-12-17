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
    /// Comme Android : « Plein » = carte seule ; « Replier » = panneau réduit à sa barre ; ouvrir un onglet déplie tout.
    @State private var mapFull = false
    @State private var collapsed = false

    private var tabBinding: Binding<VisitTab> {
        Binding(get: { tab }, set: { tab = $0; collapsed = false; mapFull = false })
    }

    private var panelHeader: some View {
        HStack {
            Text(tab.title).font(.footnote.weight(.semibold)).foregroundStyle(.secondary)
            Spacer()
            Button(collapsed ? "Déplier" : "Replier") { collapsed.toggle() }
                .buttonStyle(OutlinedStyle()).font(.footnote)
                .accessibilityIdentifier("session_replier")
        }
        .padding(.horizontal, 8).padding(.vertical, 4)
    }

    private var fullPanel: some View {
        VStack(spacing: 0) {
            panelHeader
            if !collapsed { Divider(); panel }
        }
    }

    var body: some View {
        VStack(spacing: 0) {
            GeometryReader { geo in
                if sizeClass == .regular {
                    HStack(spacing: 0) {
                        planArea
                        if !mapFull {
                            Divider()
                            // Panneau proportionnel : au plus 45 % de la largeur, 430 pt au plus.
                            fullPanel.frame(width: collapsed ? 130 : min(430, geo.size.width * 0.45))
                        }
                    }
                } else {
                    VStack(spacing: 0) {
                        planArea.frame(height: mapFull ? nil : (collapsed ? max(250, geo.size.height - 44) : max(250, geo.size.height * 0.44)))
                        if !mapFull { Divider(); fullPanel }
                    }
                }
            }
            ActionBar(tab: tabBinding) { store.close(); nav.screen = .accueil }
        }
        .fileImporter(isPresented: $importing, allowedContentTypes: [.pdf, .image]) { result in
            if case .success(let url) = result { store.importPlan(from: url, name: "") }
        }
        .onChange(of: store.selectedId) { _ in moving = false; moveTarget = nil }
        .onChange(of: tab) { t in if t != .annoter { store.setTool(.select) } }
        .onChange(of: store.planId) { _ in planName = store.plan?.name ?? ""; calibration = nil }
    }

    // MARK: Plan

    private var planArea: some View {
        VStack(spacing: 0) {
            planBar
            ZStack(alignment: .top) {
                PlanView(store: store, moving: moving, moveTarget: $moveTarget, calibration: $calibration,
                         onStartMove: { moveTarget = nil; moving = true },
                         onFinishMove: { ok in
                             if ok, let t = moveTarget, let id = store.selectedId { store.move(id, to: t) }
                             moving = false; moveTarget = nil
                         })
                if let p = store.plan, p.metresPerPixel == nil, calibration == nil { scaleBanner }
                HStack {
                    Spacer()
                    Button(mapFull ? "Réduire" : "Plein") { mapFull.toggle() }
                        .buttonStyle(OutlinedStyle()).font(.footnote)
                        .background(.thinMaterial, in: Capsule())
                        .accessibilityIdentifier("session_plein")
                }
                .padding(.top, 6).padding(.trailing, 56)
                // Message au bas de la carte (au-dessus de l'échelle) : ne masque ni les puces « Fond » ni les champs du panneau.
                VStack { Spacer(); MessageBanner().padding(.bottom, 44) }.allowsHitTesting(true)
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
                    .buttonStyle(OutlinedStyle()).font(.footnote)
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
                        Button("Échelle") { calibration = [] }.buttonStyle(OutlinedStyle())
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
                    Button("Reprendre") { calibration = [] }.buttonStyle(OutlinedStyle())
                }
                Button("Annuler") { calibration = nil; distance = "" }.buttonStyle(OutlinedStyle())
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
                Button("Partager le dernier export") { store.shareURL = last }.buttonStyle(OutlinedStyle())
                    .accessibilityIdentifier("export_partager_dernier")
            }
            Text("La feuille de partage propose « Enregistrer dans Fichiers », AirDrop, Mail… Les visites sont aussi visibles dans l'app Fichiers > LumiSite Capteur.")
                .font(.caption).foregroundStyle(.secondary)
        }
    }
}

/// Annoter (comme Android) : Ligne, Formes, Note, Sélection ; libellé et commentaire ; « Annuler » ; liste des formes ; objets posés.
/// Pas encore : tracé libre, formes modifiables (déplacer / dupliquer une forme), zones, photo d'une note.
struct AnnoterPanel: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var theme: ThemeModel
    @Binding var moving: Bool
    @Binding var moveTarget: Enu?

    private func tool(_ t: DrawTool, _ icon: ToolIcon, _ word: String, _ id: String) -> some View {
        Button { store.setTool(store.drawTool == t && t != .select ? .select : t) } label: {
            VStack(spacing: 2) {
                ToolIconView(icon: icon)
                Text(word).font(.subheadline.weight(.medium))
            }
            .frame(maxWidth: .infinity, minHeight: 64)
            .background(RoundedRectangle(cornerRadius: 12).fill(store.drawTool == t ? theme.selected : theme.surface))
        }
        .buttonStyle(.plain).accessibilityLabel(word).accessibilityIdentifier(id)
    }

    private func shapeTitle(_ s: ShapeEvent) -> String {
        "◇ \(s.annotationType ?? s.geometryType)" + (s.label.map { " · \($0)" } ?? "") + (s.comment.map { " · \($0)" } ?? "")
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack(spacing: 8) {
                tool(.line, .line, "Ligne", "session_annoter_ligne")
                tool(.shape, .polygon, "Formes", "session_annoter_formes")
                tool(.note, .comment, "Note", "session_annoter_note")
                tool(.select, .select, "Sélection", "session_annoter_selection")
            }
            switch store.drawTool {
            case .select:
                Text("Touchez un objet ou une forme sur le plan, ou dans la liste : son menu s'ouvre.").font(.footnote)
                    .accessibilityIdentifier("session_annoter_aide")
            case .note:
                Text("Type de note :").font(.footnote.weight(.medium))
                FlowLayout {
                    ForEach(ReleveStore.annotationTypes, id: \.self) { a in
                        Chip(title: a, selected: store.annotationType == a) { store.annotationType = a }
                    }
                }
                Text("Touchez le plan pour poser « \(store.annotationType) ».").font(.footnote).accessibilityIdentifier("session_annoter_aide")
            case .line:
                Text("\(store.drawPts.count) point(s). Touchez les points successifs, puis « Fin ».").font(.footnote)
                    .accessibilityIdentifier("session_annoter_aide")
                Button("Fin") { store.finishLine() }.buttonStyle(.borderedProminent).disabled(store.drawPts.count < 2)
                    .accessibilityIdentifier("session_annoter_fin")
            case .shape:
                HStack {
                    Chip(title: "Rectangle", selected: store.shapeKind == "rectangle") { store.shapeKind = "rectangle"; store.drawPts = [] }
                    Chip(title: "Cercle", selected: store.shapeKind == "circle") { store.shapeKind = "circle"; store.drawPts = [] }
                }
                Text(store.shapeKind == "rectangle" ? "Touchez deux coins opposés." : "Touchez le centre, puis un point du bord.").font(.footnote)
                    .accessibilityIdentifier("session_annoter_aide")
            }
            if store.drawTool != .select {
                TextField("Libellé (facultatif)", text: $store.drawLabel).textFieldStyle(.roundedBorder)
                    .accessibilityIdentifier("session_annoter_libelle_facultatif")
                TextField("Commentaire (facultatif)", text: $store.drawComment).textFieldStyle(.roundedBorder)
                    .accessibilityIdentifier("session_annoter_commentaire_facultatif")
            }
            HStack {
                Button { store.undoDraw() } label: { Text("↶ Annuler") }.buttonStyle(OutlinedStyle())
                    .disabled(store.drawPts.isEmpty && store.shapes.isEmpty).accessibilityIdentifier("session_annoter_annuler")
            }
            if let e = store.selected { SelectedPanel(store: store, event: e, moving: $moving, moveTarget: $moveTarget) }
            Text("Formes et notes (\(store.shapes.count))").font(.subheadline.weight(.semibold))
            if store.shapes.isEmpty { Text("Rien d'annoté sur ce relevé").font(.caption) }
            ForEach(store.shapes.reversed(), id: \.id) { sh in
                HStack {
                    Button { store.selectShape(sh.id) } label: {
                        Text(shapeTitle(sh)).foregroundColor(sh.id == store.selectedShapeId ? .accentColor : .primary)
                            .frame(maxWidth: .infinity, alignment: .leading).padding(.vertical, 6)
                    }
                    .buttonStyle(.plain)
                    Button { store.deleteShape(sh.id) } label: { Text("🗑") }.buttonStyle(OutlinedStyle()).accessibilityLabel("Supprimer la forme")
                }
            }
            PlacedList()
        }
    }
}
