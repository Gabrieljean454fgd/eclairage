import LumiSiteCore
import SwiftUI
import UIKit

/// Couleur de famille du catalogue (mêmes valeurs que `LsSymbols.familyColor` côté Android).
func familyColor(_ famille: String) -> Color {
    switch famille {
    case "ECLAIRAGE": return Color(red: 0xF9 / 255, green: 0xA8 / 255, blue: 0x25 / 255)
    case "ELEC": return Color(red: 0x19 / 255, green: 0x76 / 255, blue: 0xD2 / 255)
    case "SECOURS": return Color(red: 0x2E / 255, green: 0x7D / 255, blue: 0x32 / 255)
    case "SECURITE": return Color(red: 0x00 / 255, green: 0x89 / 255, blue: 0x7B / 255)
    case "INCENDIE": return Color(red: 0xC6 / 255, green: 0x28 / 255, blue: 0x28 / 255)
    case "CAMERA": return Color(red: 0x6A / 255, green: 0x1B / 255, blue: 0x9A / 255)
    case "SON": return Color(red: 0xEF / 255, green: 0x6C / 255, blue: 0x00 / 255)
    default: return Color(red: 0x61 / 255, green: 0x61 / 255, blue: 0x61 / 255)
    }
}

/// Plan (image à l'échelle) ou grille en mètres : on y touche un point pour poser, on y sélectionne et on y déplace les objets.
/// Un doigt : toucher ou faire glisser ; pincer : zoom. En mode « Déplacer », un doigt fait glisser le symbole sélectionné.
struct PlanView: View {
    @ObservedObject var store: ReleveStore
    var moving: Bool
    @Binding var moveTarget: Enu?
    /// Non nil = réglage de l'échelle : points touchés (pixels de l'image du plan).
    @Binding var calibration: [CGPoint]?
    /// Mini-menu de la carte : « Déplacer » (ou la copie après « Dupliquer ») ; `onFinishMove(true)` valide, `false` annule.
    var onStartMove: () -> Void = {}
    var onFinishMove: (Bool) -> Void = { _ in }

    @State private var scale: CGFloat = 20          // points par mètre
    @State private var cx: Double = 0               // mètres au centre de la vue
    @State private var cy: Double = 0
    @State private var pinchStart: CGFloat?
    @State private var dragStart: (cx: Double, cy: Double)?
    @State private var grab: (world: Enu, object: Enu)?
    @State private var viewSize: CGSize = .zero
    @State private var image: UIImage?
    @State private var fitted: String?
    @ObservedObject private var tiles = OSMTiles.shared
    /// Mini-menu : confirmation de suppression, saisie du texte, déplacement d'une forme, appui long « Ajouter ici ».
    @State private var confirmDelete = false
    @State private var textEdit: (label: String, comment: String)?
    @State private var shapeMove: (dE: Double, dN: Double)?
    @State private var quickAt: Enu?
    @State private var longWork: DispatchWorkItem?
    @State private var longFired = false
    @EnvironmentObject private var theme: ThemeModel

    private var effMpp: Double { store.plan?.metresPerPixel ?? 0.01 }

    private func toScreen(_ e: Double, _ n: Double) -> CGPoint {
        CGPoint(x: viewSize.width / 2 + CGFloat(e - cx) * scale, y: viewSize.height / 2 - CGFloat(n - cy) * scale)
    }

    private func toWorld(_ p: CGPoint) -> Enu {
        Enu(e: cx + Double((p.x - viewSize.width / 2) / scale), n: cy - Double((p.y - viewSize.height / 2) / scale))
    }

    private func fit() {
        guard viewSize.width > 10, viewSize.height > 10 else { return }
        if let p = store.plan {
            let w = Double(p.widthPx) * effMpp, h = Double(p.heightPx) * effMpp
            scale = CGFloat(min(Double(viewSize.width) / w, Double(viewSize.height) / h) * 0.95)
            cx = w / 2; cy = h / 2
        } else if store.showOSM {
            // Carte OSM : environ 110 m de large autour de l'origine du site (échelle ≈ 20 m sur la barre d'échelle).
            scale = viewSize.width / 110; cx = 0; cy = 0
        } else {
            scale = 30; cx = 5; cy = 5
        }
        fitted = store.planId ?? (store.showOSM ? "osm" : "grille")
    }

    private func nearestObject(to p: CGPoint) -> SurveyEvent? {
        var best: (SurveyEvent, CGFloat)?
        for e in store.current {
            guard let s = e.manualSite else { continue }
            let q = toScreen(s.e, s.n)
            let d = hypot(q.x - p.x, q.y - p.y)
            if d <= 26, best == nil || d < best!.1 { best = (e, d) }
        }
        return best?.0
    }

    /// Forme ou note la plus proche du toucher (sélection pour la supprimer).
    private func nearestShape(to p: CGPoint) -> ShapeEvent? {
        func dist(_ a: CGPoint, _ b: CGPoint, _ c: CGPoint) -> CGFloat {
            let dx = c.x - b.x, dy = c.y - b.y, l2 = dx * dx + dy * dy
            let t = l2 == 0 ? 0 : max(0, min(1, ((a.x - b.x) * dx + (a.y - b.y) * dy) / l2))
            return hypot(a.x - (b.x + t * dx), a.y - (b.y + t * dy))
        }
        var best: (ShapeEvent, CGFloat)?
        for s in store.shapes {
            let pts = s.points.map { toScreen($0.e, $0.n) }
            var d: CGFloat = .infinity
            switch s.geometryType {
            case "point": d = pts.first.map { hypot($0.x - p.x, $0.y - p.y) } ?? .infinity
            case "circle": if let c = pts.first { d = abs(hypot(c.x - p.x, c.y - p.y) - CGFloat(s.radiusM ?? 0) * scale) }
            case "rectangle":
                if pts.count == 2 {
                    let a = pts[0], b = pts[1]
                    let c = [a, CGPoint(x: b.x, y: a.y), b, CGPoint(x: a.x, y: b.y), a]
                    for i in 0..<4 { d = min(d, dist(p, c[i], c[i + 1])) }
                }
            default: if pts.count >= 2 { for i in 0..<(pts.count - 1) { d = min(d, dist(p, pts[i], pts[i + 1])) } }
            }
            if d <= 18, best == nil || d < best!.1 { best = (s, d) }
        }
        return best?.0
    }

    private func tap(at p: CGPoint) {
        if calibration != nil, let plan = store.plan {
            let w = toWorld(p)
            let px = CGPoint(x: w.e / effMpp, y: Double(plan.heightPx) - w.n / effMpp)
            if px.x >= 0, px.y >= 0, px.x <= Double(plan.widthPx), px.y <= Double(plan.heightPx), (calibration?.count ?? 0) < 2 {
                calibration?.append(px)
            }
            return
        }
        if store.drawTool != .select {
            if let plan = store.plan, plan.metresPerPixel == nil { store.message = "Réglez d'abord l'échelle du plan (bouton « Échelle »)."; return }
            _ = store.tapDraw(toWorld(p)); return
        }
        if let hit = nearestObject(to: p) { store.select(hit.id); return }
        if let sh = nearestShape(to: p) { store.selectShape(sh.id); return }
        if let plan = store.plan, plan.metresPerPixel == nil {
            store.message = "Réglez d'abord l'échelle du plan (bouton « Échelle »)."
            return
        }
        store.picked = toWorld(p)
    }

    private func levelMatches(_ e: SurveyEvent) -> Bool {
        guard let plan = store.plan, let n = e.payload?.details?.niveau else { return true }
        return n == plan.name
    }

    var body: some View {
        GeometryReader { geo in
            ZStack(alignment: .topTrailing) {
                Canvas { ctx, size in
                    draw(&ctx)
                }
                .background(theme.mode == .day ? Color(white: 0.96) : Color(white: 0.10))
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { v in
                            let dist = hypot(v.translation.width, v.translation.height)
                            if longWork == nil, !longFired, !moving, shapeMove == nil, calibration == nil, store.drawTool == .select {
                                let start = v.startLocation
                                let w = DispatchWorkItem { longFired = true; confirmDelete = false; quickAt = toWorld(start); store.select(nil); store.selectShape(nil) }
                                longWork = w
                                DispatchQueue.main.asyncAfter(deadline: .now() + 0.5, execute: w)
                            }
                            if dist > 8 { longWork?.cancel() }
                            if longFired { return }
                            if shapeMove != nil {
                                let a = toWorld(v.startLocation), b = toWorld(v.location)
                                if dist > 3 { shapeMove = (b.e - a.e, b.n - a.n) }
                                return
                            }
                            if moving, let sel = store.selected, let pos = sel.manualSite {
                                if grab == nil { grab = (toWorld(v.startLocation), pos) }
                                if let g = grab, dist > 3 {
                                    let w = toWorld(v.location)
                                    moveTarget = Enu(e: g.object.e + w.e - g.world.e, n: g.object.n + w.n - g.world.n, u: pos.u)
                                }
                                return
                            }
                            if dist > 8 {
                                if dragStart == nil { dragStart = (cx, cy) }
                                if let s = dragStart {
                                    cx = s.cx - Double(v.translation.width / scale)
                                    cy = s.cy + Double(v.translation.height / scale)
                                }
                            }
                        }
                        .onEnded { v in
                            let dist = hypot(v.translation.width, v.translation.height)
                            longWork?.cancel(); longWork = nil
                            let fired = longFired; longFired = false
                            if !fired && !moving && shapeMove == nil && dist <= 8 { quickAt = nil; confirmDelete = false; tap(at: v.location) }
                            dragStart = nil; grab = nil
                        }
                )
                .simultaneousGesture(
                    MagnificationGesture()
                        .onChanged { m in
                            if pinchStart == nil { pinchStart = scale }
                            scale = min(600, max(2, (pinchStart ?? scale) * m))
                        }
                        .onEnded { _ in pinchStart = nil }
                )
                miniMenu
                VStack(spacing: 6) {
                    controlButton("plus.magnifyingglass") { scale = min(600, scale * 1.5) }
                    controlButton("minus.magnifyingglass") { scale = max(2, scale / 1.5) }
                    controlButton("arrow.up.left.and.down.right.magnifyingglass") { fit() }
                }
                .padding(8)
            }
            .onAppear { viewSize = geo.size; image = store.plan.flatMap { store.planImage($0) }; fit() }
            .onChange(of: geo.size) { s in viewSize = s; if fitted == nil { fit() } }
            .onChange(of: store.planId) { _ in image = store.plan.flatMap { store.planImage($0) }; fit() }
            .onChange(of: store.showOSM) { _ in fit() }
            .onChange(of: store.selectedId) { _ in confirmDelete = false; textEdit = nil }
            .onChange(of: store.selectedShapeId) { _ in confirmDelete = false; textEdit = nil; shapeMove = nil }
            .onChange(of: store.plan?.metresPerPixel) { _ in fit() }
        }
        .clipped()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("plan_vue")
    }

    // MARK: Mini-menu flottant (objet ou forme sélectionnés) — comme MapMenus.kt d'Android

    private func duplicateSelected() {
        guard let e = store.selected, let p = e.manualSite else { return }
        let d = Double(34 / scale)
        store.duplicate(e.id, at: Enu(e: p.e + d, n: p.n - d, u: p.u))
        store.message = "Relevé dupliqué : glissez la copie à sa place."
        DispatchQueue.main.async { onStartMove() }
    }

    private var selectedShape: ShapeEvent? { store.shapes.first { $0.id == store.selectedShapeId } }

    /// Point d'ancrage d'une forme à l'écran (centre de ses points).
    private func anchor(of sh: ShapeEvent) -> CGPoint? {
        let pts = sh.points.map { toScreen($0.e + (shapeMove?.dE ?? 0), $0.n + (shapeMove?.dN ?? 0)) }
        guard !pts.isEmpty else { return nil }
        if sh.geometryType == "point" || sh.geometryType == "circle" { return pts[0] }
        let xs = pts.map(\.x), ys = pts.map(\.y)
        return CGPoint(x: (xs.min()! + xs.max()!) / 2, y: (ys.min()! + ys.max()!) / 2)
    }

    private var inkColor: Color { theme.mode == .day ? .black : .white }

    /// Le menu passe sous le symbole quand celui-ci est à moins de 110 pt du haut ; l'étiquette prend alors l'autre côté.
    private func menuBelow(_ p: CGPoint) -> Bool { p.y < 110 }

    /// Un menu : `p` = centre du symbole. Bord bas à 24 pt au-dessus (ou bord haut à 24 pt dessous), marges 6 pt, 56 pt à droite (zoom).
    private func placed<Content: View>(at p: CGPoint, width: CGFloat, @ViewBuilder _ content: () -> Content) -> some View {
        let h: CGFloat = 54
        let lo = (width + 8) / 2 + 16, hi = max(lo, viewSize.width - 56 - (width + 8) / 2)
        let x = min(max(p.x, lo), hi)
        let y = menuBelow(p) ? p.y + 24 + h / 2 : p.y - 24 - h / 2
        return content()
            .padding(4)
            .frame(width: width + 8, height: h)
            .background(RoundedRectangle(cornerRadius: 12).fill(.regularMaterial).shadow(radius: 4))
            .position(x: x, y: y)
    }

    @ViewBuilder private var miniMenu: some View {
        let iconsOnly = viewSize.width < 300
        let cell: CGFloat = iconsOnly ? 48 : 62
        if calibration == nil, let q = quickAt {
            quickMenu(q, iconsOnly: iconsOnly)
        } else if calibration == nil, let e = store.selected, let s = e.manualSite {
            let p = toScreen(s.e, s.n)
            Group {
                if moving {
                    placed(at: p, width: 230) {
                        HStack(spacing: 8) {
                            Button { onFinishMove(true) } label: { Text("Valider").font(.footnote.bold()).padding(.horizontal, 12).padding(.vertical, 10) }
                                .buttonStyle(.borderedProminent).disabled(moveTarget == nil).accessibilityIdentifier("carte_menu_valider")
                            Button { onFinishMove(false) } label: { Text("Annuler").font(.footnote).padding(.horizontal, 8).padding(.vertical, 10) }
                                .buttonStyle(OutlinedStyle()).accessibilityIdentifier("carte_menu_annuler")
                        }
                    }
                } else if confirmDelete {
                    placed(at: p, width: 2 * 110) { confirmRow { store.delete(e.id); confirmDelete = false } }
                } else {
                    placed(at: p, width: 5 * cell) {
                        HStack(spacing: 0) {
                            menuItem("✥", "Déplacer", "carte_menu_deplacer", cell, iconsOnly) { onStartMove() }
                            menuItem("⧉", "Dupliquer", "carte_menu_dupliquer", cell, iconsOnly) { duplicateSelected() }
                            menuItem("✎", "Texte", "carte_menu_texte", cell, iconsOnly) { textEdit = (store.label(of: e), e.note ?? "") }
                            menuItem("🗑", "Supprimer", "carte_menu_supprimer", cell, iconsOnly) { confirmDelete = true }
                            menuItem("✕", "Fermer", "carte_menu_fermer", cell, iconsOnly) { store.select(nil) }
                        }
                    }
                }
            }
            .accessibilityElement(children: .contain).accessibilityIdentifier("carte_mini_menu")
        } else if calibration == nil, let sh = selectedShape, let p = anchor(of: sh) {
            Group {
                if shapeMove != nil {
                    placed(at: p, width: 230) {
                        HStack(spacing: 8) {
                            Button {
                                if let m = shapeMove { store.moveShape(sh.id, dE: m.dE, dN: m.dN) }
                                shapeMove = nil
                            } label: { Text("Valider").font(.footnote.bold()).padding(.horizontal, 12).padding(.vertical, 10) }
                                .buttonStyle(.borderedProminent).accessibilityIdentifier("carte_menu_valider")
                            Button { shapeMove = nil } label: { Text("Annuler").font(.footnote).padding(.horizontal, 8).padding(.vertical, 10) }
                                .buttonStyle(OutlinedStyle()).accessibilityIdentifier("carte_menu_annuler")
                        }
                    }
                } else if confirmDelete {
                    placed(at: p, width: 2 * 110) { confirmRow { store.deleteShape(sh.id); confirmDelete = false } }
                } else {
                    placed(at: p, width: 5 * cell) {
                        HStack(spacing: 0) {
                            menuItem("✥", "Déplacer", "carte_menu_deplacer", cell, iconsOnly) { shapeMove = (0, 0) }
                            menuItem("⧉", "Dupliquer", "carte_menu_dupliquer", cell, iconsOnly) {
                                let d = Double(34 / scale); store.duplicateShape(sh.id, dE: d, dN: -d)
                            }
                            menuItem("✎", "Texte", "carte_menu_texte", cell, iconsOnly) { textEdit = (sh.label ?? "", sh.comment ?? "") }
                            menuItem("🗑", "Supprimer", "carte_menu_supprimer", cell, iconsOnly) { confirmDelete = true }
                            menuItem("✕", "Fermer", "carte_menu_fermer", cell, iconsOnly) { store.selectShape(nil) }
                        }
                    }
                }
            }
            .accessibilityElement(children: .contain).accessibilityIdentifier("carte_mini_menu")
        }
        if let t = textEdit { textCard(t) }
    }

    /// « 🗑 Supprimer ? » / « ✕ Garder » : remplace les actions sur place ; « ↩ Annuler » reste proposé ensuite par le bandeau.
    private func confirmRow(_ confirm: @escaping () -> Void) -> some View {
        HStack(spacing: 0) {
            Button(action: confirm) {
                VStack(spacing: 1) { Text("🗑").font(.system(size: 20)); Text("Supprimer ?").font(.system(size: 11, weight: .bold)).foregroundColor(.red) }
                    .frame(width: 110, height: 46).contentShape(Rectangle())
            }.buttonStyle(.plain).accessibilityLabel("Supprimer ?").accessibilityIdentifier("carte_menu_supprimer_confirmer")
            Button { confirmDelete = false } label: {
                VStack(spacing: 1) { Text("✕").font(.system(size: 20)); Text("Garder").font(.system(size: 11)) }
                    .frame(width: 110, height: 46).contentShape(Rectangle())
            }.buttonStyle(.plain).foregroundColor(.primary).accessibilityLabel("Garder").accessibilityIdentifier("carte_menu_garder")
        }
    }

    /// Appui long sur la carte : « Ajouter ici » avec les types d'annotation (puces), comme QuickAddMenu d'Android.
    private func quickMenu(_ q: Enu, iconsOnly: Bool) -> some View {
        let p = toScreen(q.e, q.n)
        let w = min(viewSize.width - 70, 300)
        let lo = w / 2 + 16, hi = max(lo, viewSize.width - 56 - w / 2)
        let x = min(max(p.x, lo), hi)
        let y = min(max(p.y - 20 - 90, 100), max(100, viewSize.height - 110))
        return VStack(spacing: 6) {
            HStack {
                Text("Ajouter ici").font(.footnote.bold())
                Spacer()
                Button { quickAt = nil } label: { Text("✕").padding(6) }.buttonStyle(.plain).accessibilityIdentifier("carte_menu_ajout_fermer")
            }
            FlowLayout(spacing: 6) {
                ForEach(Array(ReleveStore.annotationTypes.enumerated()), id: \.offset) { i, t in
                    Chip(title: t) {
                        store.quickAnnotation(t, at: q); quickAt = nil
                    }
                    .accessibilityIdentifier("carte_menu_ajout_\(i)")
                }
            }
        }
        .padding(10)
        .frame(width: w)
        .background(RoundedRectangle(cornerRadius: 12).fill(.regularMaterial).shadow(radius: 4))
        .position(x: x, y: y)
        .accessibilityElement(children: .contain).accessibilityIdentifier("carte_menu_ajout")
    }

    /// Libellé et commentaire d'un objet ou d'une forme (ShapeTextDialog d'Android).
    private func textCard(_ t: (label: String, comment: String)) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text("Texte").font(.headline)
            if store.selected == nil {
                TextField("Libellé", text: Binding(get: { textEdit?.label ?? "" }, set: { textEdit?.label = $0 }))
                    .textFieldStyle(.roundedBorder).accessibilityIdentifier("carte_texte_libelle")
            }
            TextField(store.selected == nil ? "Commentaire (facultatif)" : "Commentaire", text: Binding(get: { textEdit?.comment ?? "" }, set: { textEdit?.comment = $0 }))
                .textFieldStyle(.roundedBorder).accessibilityIdentifier("carte_texte_commentaire")
            HStack {
                Button("Annuler") { textEdit = nil }.buttonStyle(OutlinedStyle()).accessibilityIdentifier("carte_texte_annuler")
                Spacer()
                Button("Enregistrer") {
                    if let e = store.selected { store.setNote(e.id, textEdit?.comment ?? "") }
                    else if let sh = selectedShape { store.setShapeText(sh.id, label: textEdit?.label ?? "", comment: textEdit?.comment ?? "") }
                    textEdit = nil
                }.buttonStyle(.borderedProminent).accessibilityIdentifier("carte_texte_enregistrer")
            }
        }
        .padding(14)
        .frame(width: min(viewSize.width - 30, 360))
        .background(RoundedRectangle(cornerRadius: 14).fill(.regularMaterial).shadow(radius: 8))
        .position(x: viewSize.width / 2, y: max(110, viewSize.height / 3))
    }

    private func menuItem(_ icon: String, _ label: String, _ id: String, _ cell: CGFloat, _ iconsOnly: Bool, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 1) {
                Text(icon).font(.system(size: 20))
                if !iconsOnly { Text(label).font(.system(size: 10)).lineLimit(1).minimumScaleFactor(0.7) }
            }
            .frame(width: cell, height: 46).contentShape(Rectangle())
        }
        .buttonStyle(.plain).foregroundColor(.primary)
        .accessibilityLabel(label).accessibilityIdentifier(id)
    }

    private func controlButton(_ symbol: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Image(systemName: symbol).font(.title3).frame(width: 40, height: 40)
                .background(.thinMaterial, in: RoundedRectangle(cornerRadius: 8))
        }
    }

    private func draw(_ ctx: inout GraphicsContext) {
        let size = viewSize
        guard size.width > 0 else { return }
        if let plan = store.plan, let img = image {
            let w = Double(plan.widthPx) * effMpp, h = Double(plan.heightPx) * effMpp
            let a = toScreen(0, h), b = toScreen(w, 0)
            let r = CGRect(x: a.x, y: a.y, width: b.x - a.x, height: b.y - a.y)
            if theme.mode == .day { ctx.draw(Image(uiImage: img), in: r) }
            else { ctx.drawLayer { l in l.addFilter(.colorInvert()); l.draw(Image(uiImage: img), in: r) } }  // nuit : plan inversé, texte lisible
        } else if store.showOSM, let frame = store.osmFrame {
            _ = tiles.tick
            tiles.draw(&ctx, size: size, frame: frame, scale: Double(scale), toWorld: { toWorld($0) }, toScreen: { toScreen($0, $1) })
            for fp in store.siteFootprints {
                var path = Path()
                for ring in fp.outers + fp.holes {
                    let pts = ring.map { toScreen($0.e, $0.n) }
                    guard let f0 = pts.first else { continue }
                    path.move(to: f0); for q in pts.dropFirst() { path.addLine(to: q) }; path.closeSubpath()
                }
                ctx.fill(path, with: .color(Color(red: 0.85, green: 0, blue: 0.5).opacity(0.14)), style: FillStyle(eoFill: true))
                ctx.stroke(path, with: .color(Color(red: 0.85, green: 0, blue: 0.5)), lineWidth: 2)
            }
            ctx.draw(Text("© OpenStreetMap contributors").font(.system(size: 10)).foregroundColor(inkColor),
                     at: CGPoint(x: size.width - 80, y: size.height - 10))
        } else {
            drawGrid(&ctx, size)
        }
        // Thèmes nuit : le fond clair (plan blanc, tuiles OSM) est assombri pour ne pas éblouir.
        if theme.mode != .day, !(store.plan != nil && image != nil) { ctx.fill(Path(CGRect(origin: .zero, size: size)), with: .color(.black.opacity(0.62))) }
        // Objets (ceux d'un autre niveau que le plan affiché sont estompés).
        for e in store.current {
            guard let s = e.manualSite else { continue }
            let p = toScreen(s.e, s.n)
            guard p.x > -40, p.y > -40, p.x < size.width + 40, p.y < size.height + 40 else { continue }
            let fam = e.payload?.ls_famille ?? ""
            let alpha = levelMatches(e) ? 1.0 : 0.3
            let isSel = e.id == store.selectedId
            let r: CGFloat = 10
            ctx.fill(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r, width: 2 * r, height: 2 * r)), with: .color(familyColor(fam).opacity(alpha)))
            ctx.stroke(Path(ellipseIn: CGRect(x: p.x - r, y: p.y - r, width: 2 * r, height: 2 * r)), with: .color(.white.opacity(alpha)), lineWidth: 2)
            if isSel {
                ctx.stroke(Path(ellipseIn: CGRect(x: p.x - 16, y: p.y - 16, width: 32, height: 32)), with: .color(.orange), lineWidth: 3)
                ctx.draw(Text(store.label(of: e)).font(.caption.bold()).foregroundColor(inkColor), at: CGPoint(x: p.x, y: menuBelow(p) ? p.y - 26 : p.y + 28))
            }
        }
        drawShapes(&ctx)
        // Cible de déplacement.
        if moving, let t = moveTarget {
            let p = toScreen(t.e, t.n)
            ctx.stroke(Path(ellipseIn: CGRect(x: p.x - 14, y: p.y - 14, width: 28, height: 28)), with: .color(.orange),
                       style: StrokeStyle(lineWidth: 3, dash: [5, 3]))
        }
        // Point touché.
        if let q = store.picked {
            let p = toScreen(q.e, q.n)
            var path = Path()
            path.move(to: CGPoint(x: p.x - 14, y: p.y)); path.addLine(to: CGPoint(x: p.x + 14, y: p.y))
            path.move(to: CGPoint(x: p.x, y: p.y - 14)); path.addLine(to: CGPoint(x: p.x, y: p.y + 14))
            ctx.stroke(path, with: .color(.red), lineWidth: 3)
        }
        // Pose en série : points A et B (orange) et trait entre eux.
        if store.serie.open {
            let amber = Color(red: 0.91, green: 0.64, blue: 0)
            if let a = store.serie.a, let b = store.serie.b {
                var l = Path(); l.move(to: toScreen(a.e, a.n)); l.addLine(to: toScreen(b.e, b.n))
                ctx.stroke(l, with: .color(amber), style: StrokeStyle(lineWidth: 2, dash: [6, 4]))
            }
            for (name, q) in [("A", store.serie.a), ("B", store.serie.b)] {
                guard let q else { continue }
                let p = toScreen(q.e, q.n)
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - 12, y: p.y - 12, width: 24, height: 24)), with: .color(amber))
                ctx.draw(Text(name).font(.caption.bold()).foregroundColor(.black), at: p)
            }
        }
        // Points de réglage de l'échelle.
        if let pts = calibration, let plan = store.plan {
            let s = pts.map { toScreen(Double($0.x) * effMpp, (Double(plan.heightPx) - Double($0.y)) * effMpp) }
            if s.count == 2 {
                var line = Path(); line.move(to: s[0]); line.addLine(to: s[1])
                ctx.stroke(line, with: .color(.blue), lineWidth: 2)
            }
            for p in s {
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - 6, y: p.y - 6, width: 12, height: 12)), with: .color(.blue))
            }
        }
        // Échelle graphique.
        let step = niceStep(minPoints: 80)
        let len = CGFloat(step) * scale
        var bar = Path()
        bar.move(to: CGPoint(x: 12, y: size.height - 14)); bar.addLine(to: CGPoint(x: 12 + len, y: size.height - 14))
        ctx.stroke(bar, with: .color(inkColor), lineWidth: 3)
        let label = step >= 1 ? "\(Int(step)) m" : String(format: "%.1f m", step)
        ctx.draw(Text(label).font(.caption).foregroundColor(inkColor), at: CGPoint(x: 12 + len / 2, y: size.height - 26))
    }

    private static let namedColors: [String: Color] = [
        "noir": .black, "rouge": Color(red: 0.83, green: 0.18, blue: 0.18), "orange": Color(red: 0.96, green: 0.49, blue: 0),
        "jaune": Color(red: 0.98, green: 0.75, blue: 0.18), "vert": Color(red: 0.22, green: 0.56, blue: 0.24), "bleu": Color(red: 0.1, green: 0.46, blue: 0.82),
    ]

    /// Formes et notes de l'onglet Annoter (la sélectionnée en magenta, comme Android), puis le tracé en cours.
    private func drawShapes(_ ctx: inout GraphicsContext) {
        for s in store.shapes {
            let color = s.id == store.selectedShapeId ? Color(red: 1, green: 0, blue: 1) : (Self.namedColors[s.style.stroke] ?? .red)
            let off = s.id == store.selectedShapeId ? (shapeMove ?? (0, 0)) : (0, 0)
            let pts = s.points.map { toScreen($0.e + off.0, $0.n + off.1) }
            var path = Path()
            switch s.geometryType {
            case "point":
                guard let c = pts.first else { continue }
                path.addRect(CGRect(x: c.x - 7, y: c.y - 7, width: 14, height: 14))
                ctx.fill(path, with: .color(color.opacity(0.85)))
                ctx.stroke(path, with: .color(.white), lineWidth: 2)
                let text = ["✎", s.annotationType, s.label].compactMap { $0 }.joined(separator: " ")
                ctx.draw(Text(text).font(.caption.bold()).foregroundColor(color), at: CGPoint(x: c.x, y: c.y - 18))
                continue
            case "circle":
                guard let c = pts.first else { continue }
                let r = CGFloat(s.radiusM ?? 0) * scale
                path.addEllipse(in: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r))
            case "rectangle":
                guard pts.count == 2 else { continue }
                path.addRect(CGRect(x: min(pts[0].x, pts[1].x), y: min(pts[0].y, pts[1].y), width: abs(pts[1].x - pts[0].x), height: abs(pts[1].y - pts[0].y)))
            default:
                guard pts.count >= 2 else { continue }
                path.move(to: pts[0]); for q in pts.dropFirst() { path.addLine(to: q) }
            }
            ctx.stroke(path, with: .color(color), lineWidth: 3)
            if let l = [s.label, s.comment].compactMap({ $0 }).first, let a = pts.first {
                ctx.draw(Text(l).font(.caption).foregroundColor(color), at: CGPoint(x: a.x + 4, y: a.y - 10), anchor: .leading)
            }
        }
        // Tracé en cours.
        let cur = store.drawPts.map { toScreen($0.e, $0.n) }
        if cur.count >= 2 { var l = Path(); l.move(to: cur[0]); for q in cur.dropFirst() { l.addLine(to: q) }; ctx.stroke(l, with: .color(.gray), style: StrokeStyle(lineWidth: 2, dash: [4, 3])) }
        for q in cur { ctx.fill(Path(ellipseIn: CGRect(x: q.x - 5, y: q.y - 5, width: 10, height: 10)), with: .color(.gray)) }
    }

    private func niceStep(minPoints: CGFloat) -> Double {
        for s in [0.1, 0.2, 0.5, 1, 2, 5, 10, 20, 50, 100, 200, 500] where CGFloat(s) * scale >= minPoints { return s }
        return 1000
    }

    private func drawGrid(_ ctx: inout GraphicsContext, _ size: CGSize) {
        let step = niceStep(minPoints: 40)
        let topLeft = toWorld(.zero), bottomRight = toWorld(CGPoint(x: size.width, y: size.height))
        var path = Path()
        var e = (topLeft.e / step).rounded(.down) * step
        while e <= bottomRight.e {
            let a = toScreen(e, topLeft.n), b = toScreen(e, bottomRight.n)
            path.move(to: a); path.addLine(to: b); e += step
        }
        var n = (bottomRight.n / step).rounded(.down) * step
        while n <= topLeft.n {
            let a = toScreen(topLeft.e, n), b = toScreen(bottomRight.e, n)
            path.move(to: a); path.addLine(to: b); n += step
        }
        ctx.stroke(path, with: .color(.gray.opacity(0.35)), lineWidth: 1)
        // Axes (origine du repère).
        var axes = Path()
        let o = toScreen(0, 0)
        axes.move(to: CGPoint(x: o.x, y: 0)); axes.addLine(to: CGPoint(x: o.x, y: size.height))
        axes.move(to: CGPoint(x: 0, y: o.y)); axes.addLine(to: CGPoint(x: size.width, y: o.y))
        ctx.stroke(axes, with: .color(.gray), lineWidth: 1.5)
    }
}
