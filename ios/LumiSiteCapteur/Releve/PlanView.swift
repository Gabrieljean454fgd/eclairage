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
                .background(Color(white: 0.96))
                .contentShape(Rectangle())
                .gesture(
                    DragGesture(minimumDistance: 0)
                        .onChanged { v in
                            let dist = hypot(v.translation.width, v.translation.height)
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
                            if !moving && dist <= 8 { tap(at: v.location) }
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
                if UITestMode.on { Text("dbg \(Int(viewSize.width))x\(Int(viewSize.height)) s=\(scale) osm=\(store.showOSM ? 1 : 0) fr=\(store.osmFrame != nil ? 1 : 0) tick=\(tiles.tick) fit=\(fitted ?? "-")").font(.system(size: 9)).foregroundColor(.red).frame(maxWidth: .infinity, maxHeight: .infinity, alignment: .bottomLeading).allowsHitTesting(false) }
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
            .onChange(of: store.plan?.metresPerPixel) { _ in fit() }
        }
        .clipped()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("plan_vue")
    }

    // MARK: Mini-menu flottant (objet sélectionné) : Déplacer, Dupliquer, Supprimer, Fermer — comme MapMenus.kt d'Android

    private func duplicateSelected() {
        guard let e = store.selected, let p = e.manualSite else { return }
        let d = Double(34 / scale)
        store.duplicate(e.id, at: Enu(e: p.e + d, n: p.n - d, u: p.u))
        store.message = "Relevé dupliqué : glissez la copie à sa place."
        DispatchQueue.main.async { onStartMove() }
    }

    @ViewBuilder private var miniMenu: some View {
        if calibration == nil, let e = store.selected, let s = e.manualSite {
            let p = toScreen(s.e, s.n)
            let width: CGFloat = moving ? 230 : 4 * 66
            let x = min(max(p.x, width / 2 + 6), max(width / 2 + 6, viewSize.width - width / 2 - 6))
            let y = p.y > 100 ? p.y - 56 : p.y + 64
            Group {
                if moving {
                    HStack(spacing: 8) {
                        Button { onFinishMove(true) } label: { Text("Valider").font(.footnote.bold()).padding(.horizontal, 12).padding(.vertical, 10) }
                            .buttonStyle(.borderedProminent).disabled(moveTarget == nil).accessibilityIdentifier("carte_menu_valider")
                        Button { onFinishMove(false) } label: { Text("Annuler").font(.footnote).padding(.horizontal, 8).padding(.vertical, 10) }
                            .buttonStyle(.bordered).accessibilityIdentifier("carte_menu_annuler")
                    }
                } else {
                    HStack(spacing: 0) {
                        menuItem("⤧", "Déplacer", "carte_menu_deplacer") { onStartMove() }
                        menuItem("⧉", "Dupliquer", "carte_menu_dupliquer") { duplicateSelected() }
                        menuItem("🗑", "Supprimer", "carte_menu_supprimer") { store.delete(e.id) }
                        menuItem("✕", "Fermer", "carte_menu_fermer") { store.select(nil) }
                    }
                }
            }
            .padding(4)
            .background(RoundedRectangle(cornerRadius: 12).fill(.regularMaterial).shadow(radius: 4))
            .position(x: x, y: y)
            .accessibilityElement(children: .contain).accessibilityIdentifier("carte_mini_menu")
        }
    }

    private func menuItem(_ icon: String, _ label: String, _ id: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) {
            VStack(spacing: 1) {
                Text(icon).font(.system(size: 20))
                Text(label).font(.system(size: 10)).lineLimit(1).minimumScaleFactor(0.7)
            }
            .frame(width: 62, height: 46).contentShape(Rectangle())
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
            ctx.draw(Image(uiImage: img), in: CGRect(x: a.x, y: a.y, width: b.x - a.x, height: b.y - a.y))
        } else if store.showOSM, let frame = store.osmFrame {
            _ = tiles.tick
            tiles.draw(&ctx, size: size, frame: frame, scale: Double(scale), toWorld: { toWorld($0) }, toScreen: { toScreen($0, $1) })
            ctx.draw(Text("© OpenStreetMap contributors").font(.system(size: 10)).foregroundColor(.black),
                     at: CGPoint(x: size.width - 80, y: size.height - 10))
        } else {
            drawGrid(&ctx, size)
        }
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
                ctx.draw(Text(store.label(of: e)).font(.caption.bold()).foregroundColor(.black), at: CGPoint(x: p.x, y: p.y - 26))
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
        ctx.stroke(bar, with: .color(.black), lineWidth: 3)
        let label = step >= 1 ? "\(Int(step)) m" : String(format: "%.1f m", step)
        ctx.draw(Text(label).font(.caption).foregroundColor(.black), at: CGPoint(x: 12 + len / 2, y: size.height - 26))
    }

    private static let namedColors: [String: Color] = [
        "noir": .black, "rouge": Color(red: 0.83, green: 0.18, blue: 0.18), "orange": Color(red: 0.96, green: 0.49, blue: 0),
        "jaune": Color(red: 0.98, green: 0.75, blue: 0.18), "vert": Color(red: 0.22, green: 0.56, blue: 0.24), "bleu": Color(red: 0.1, green: 0.46, blue: 0.82),
    ]

    /// Formes et notes de l'onglet Annoter (la sélectionnée en magenta, comme Android), puis le tracé en cours.
    private func drawShapes(_ ctx: inout GraphicsContext) {
        for s in store.shapes {
            let color = s.id == store.selectedShapeId ? Color(red: 1, green: 0, blue: 1) : (Self.namedColors[s.style.stroke] ?? .red)
            let pts = s.points.map { toScreen($0.e, $0.n) }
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
