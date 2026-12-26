import LumiSiteCore
import SwiftUI

/// Carte OpenStreetMap de la création de site : déplacer (un doigt), zoomer (pincer), toucher pour choisir l'origine ;
/// en mode « Tracer rectangle », tracer le rectangle du site à l'élastique puis étirer un coin ou un côté, ou le déplacer.
struct SiteMap: View {
    @Binding var ref: LatLon
    @Binding var origin: LatLon?
    @Binding var rect: BBox?
    var drawing: Bool
    /// Incrémenté par l'écran pour recentrer la carte sur `ref` (échelle ≈ 110 m de large).
    var focusTick: Int
    /// `wideView` : vue d'ensemble de départ (aucune position connue).
    var wideView: Bool
    /// Contours OSM du rectangle (bâtiments, lampadaires…) et références retenues ; toucher un bâtiment le retient ou le retire.
    var features: [OsmFeature] = []
    var selectedRefs: [String] = []
    var onToggle: (String) -> Void = { _ in }
    var onPick: (LatLon) -> Void

    private struct R { var w: Double, e: Double, s: Double, n: Double }
    private enum Mode { case pan, new(e: Double, n: Double), corner(e: Double, n: Double), left, right, top, bottom, move(e: Double, n: Double, start: R) }

    @State private var cx = 0.0
    @State private var cy = 0.0
    @State private var scale: CGFloat = 0.001
    @State private var viewSize: CGSize = .zero
    @State private var pinchStart: CGFloat?
    @State private var panStart: (Double, Double)?
    @State private var mode: Mode?
    @ObservedObject private var tiles = OSMTiles.shared

    private var frame: GeoFrame { GeoFrame(ref) }
    private func screen(_ e: Double, _ n: Double) -> CGPoint { CGPoint(x: viewSize.width / 2 + CGFloat(e - cx) * scale, y: viewSize.height / 2 - CGFloat(n - cy) * scale) }
    private func world(_ p: CGPoint) -> Enu { Enu(e: cx + Double((p.x - viewSize.width / 2) / scale), n: cy - Double((p.y - viewSize.height / 2) / scale)) }

    private struct FocusKey: Equatable { var tick: Int; var wide: Bool }

    private func focus() { focus(wide: wideView) }

    private func focus(wide: Bool) {
        guard viewSize.width > 10 else { return }
        cx = 0; cy = 0
        // Vue d'ensemble, ou 6 px par mètre : la barre d'échelle indique 20 m quel que soit l'écran (comme Android après une recherche d'adresse, « A1 »).
        scale = wide ? viewSize.width / 1_100_000 : 6
    }

    private func rectENU() -> R? {
        guard let r = rect else { return nil }
        let a = frame.enu(LatLon(lat: r.south, lon: r.west)), b = frame.enu(LatLon(lat: r.north, lon: r.east))
        return R(w: a.e, e: b.e, s: a.n, n: b.n)
    }

    private func setRect(_ e1: Double, _ e2: Double, _ n1: Double, _ n2: Double) {
        let f = frame
        let sw = f.latLon(e: min(e1, e2), n: min(n1, n2)), ne = f.latLon(e: max(e1, e2), n: max(n1, n2))
        rect = BBox(south: sw.lat, west: sw.lon, north: ne.lat, east: ne.lon)
    }

    private func decide(_ p: CGPoint) -> Mode {
        let w0 = world(p)
        guard drawing else { return .pan }
        guard let r = rectENU() else { return .new(e: w0.e, n: w0.n) }
        let tl = screen(r.w, r.n), tr = screen(r.e, r.n), bl = screen(r.w, r.s), br = screen(r.e, r.s)
        func near(_ a: CGPoint) -> Bool { hypot(a.x - p.x, a.y - p.y) < 30 }
        if near(tl) { return .corner(e: r.e, n: r.s) }
        if near(tr) { return .corner(e: r.w, n: r.s) }
        if near(bl) { return .corner(e: r.e, n: r.n) }
        if near(br) { return .corner(e: r.w, n: r.n) }
        let inX = p.x > tl.x - 22 && p.x < tr.x + 22, inY = p.y > tl.y - 22 && p.y < bl.y + 22
        if inY && abs(p.x - tl.x) < 22 { return .left }
        if inY && abs(p.x - tr.x) < 22 { return .right }
        if inX && abs(p.y - tl.y) < 22 { return .top }
        if inX && abs(p.y - bl.y) < 22 { return .bottom }
        if p.x > tl.x && p.x < tr.x && p.y > tl.y && p.y < bl.y { return .move(e: w0.e, n: w0.n, start: r) }
        return .new(e: w0.e, n: w0.n)
    }

    var body: some View {
        GeometryReader { geo in
            ZStack {
                Canvas { ctx, size in draw(&ctx, size) }
                    .background(Color(white: 0.9))
                    .contentShape(Rectangle())
                    .gesture(
                        DragGesture(minimumDistance: 0)
                            .onChanged { v in
                                let dist = hypot(v.translation.width, v.translation.height)
                                if mode == nil { mode = decide(v.startLocation) }
                                guard let m = mode else { return }
                                let w = world(v.location)
                                switch m {
                                case .pan:
                                    if dist > 6 {
                                        if panStart == nil { panStart = (cx, cy) }
                                        if let s = panStart { cx = s.0 - Double(v.translation.width / scale); cy = s.1 + Double(v.translation.height / scale) }
                                    }
                                case .new(let e, let n): if dist > 6 { setRect(e, w.e, n, w.n) }
                                case .corner(let e, let n): setRect(e, w.e, n, w.n)
                                case .left: if let r = rectENU() { setRect(w.e, r.e, r.s, r.n) }
                                case .right: if let r = rectENU() { setRect(r.w, w.e, r.s, r.n) }
                                case .top: if let r = rectENU() { setRect(r.w, r.e, r.s, w.n) }
                                case .bottom: if let r = rectENU() { setRect(r.w, r.e, w.n, r.n) }
                                case .move(let e0, let n0, let r0):
                                    let de = w.e - e0, dn = w.n - n0
                                    setRect(r0.w + de, r0.e + de, r0.s + dn, r0.n + dn)
                                }
                            }
                            .onEnded { v in
                                let dist = hypot(v.translation.width, v.translation.height)
                                if let m = mode {
                                    switch m {
                                    case .pan:
                                        if !drawing && dist <= 6 {
                                            let w = world(v.location)
                                            if let ref = buildingRef(at: w) { onToggle(ref) }
                                            else { onPick(frame.latLon(e: w.e, n: w.n)) }
                                        }
                                    case .new: if let r = rectENU(), r.e - r.w < 3 || r.n - r.s < 3 { rect = nil }
                                    default: break
                                    }
                                }
                                mode = nil; panStart = nil
                            }
                    )
                    .simultaneousGesture(
                        MagnificationGesture()
                            .onChanged { m in
                                if pinchStart == nil { pinchStart = scale }
                                scale = min(200, max(0.0000005, (pinchStart ?? scale) * m))
                            }
                            .onEnded { _ in pinchStart = nil }
                    )
                VStack {
                    HStack {
                        Spacer()
                        Text("Fond : OSM standard").font(.footnote).padding(.horizontal, 10).padding(.vertical, 6)
                            .background(.thinMaterial, in: Capsule()).foregroundColor(.primary)
                    }
                    Spacer()
                    HStack(alignment: .bottom) {
                        Spacer()
                        VStack(spacing: 6) {
                            zoomButton("plus.magnifyingglass") { scale = min(200, scale * 1.6) }
                            zoomButton("minus.magnifyingglass") { scale = max(0.0000005, scale / 1.6) }
                        }
                    }
                }
                .padding(8)
            }
            .onAppear { viewSize = geo.size; focus() }
            .onChange(of: geo.size) { s in let first = viewSize.width < 10; viewSize = s; if first { focus() } }
            .onChange(of: FocusKey(tick: focusTick, wide: wideView)) { k in focus(wide: k.wide) }
        }
        .clipped()
        .accessibilityElement(children: .contain)
        .accessibilityIdentifier("nouveau_site_carte")
        .accessibilityValue(visibleWidthText())
    }

    /// Bâtiment OSM sous le point touché (le plus petit si plusieurs se recouvrent).
    private func buildingRef(at w: Enu) -> String? {
        let f = frame
        func ring(_ r: [LatLon]) -> [Enu] { r.map { let q = f.enu($0); return Enu(e: q.e, n: q.n) } }
        var best: (String, Double)?
        for ft in features where ft.category == "building" && ft.geometry.count >= 3 {
            let outers = ([ft.geometry] + ft.outers).map(ring)
            let fp = OsmSelection.Footprint(outers: outers, holes: ft.holes.map(ring))
            guard fp.contains(w) else { continue }
            let pts = outers[0]
            var twice = 0.0
            for i in 0..<pts.count {
                let a = pts[i], b = pts[(i + 1) % pts.count]
                twice += a.e * b.n - b.e * a.n
            }
            let area = abs(twice) / 2
            if best == nil || area < best!.1 { best = (ft.ref, area) }
        }
        return best?.0
    }

    private func zoomButton(_ symbol: String, _ action: @escaping () -> Void) -> some View {
        Button(action: action) { Image(systemName: symbol).font(.title3).frame(width: 40, height: 40).background(.thinMaterial, in: RoundedRectangle(cornerRadius: 8)) }
            .foregroundColor(.primary)
    }

    /// Contours OSM : bâtiments retenus en rose, les autres en gris ; lampadaires et entrées en petits points.
    private func drawOsm(_ ctx: inout GraphicsContext, _ f: GeoFrame) {
        guard !features.isEmpty else { return }
        let pink = Color(red: 0.85, green: 0, blue: 0.5)
        for ft in features {
            let pts = { (r: [LatLon]) in r.map { (l: LatLon) -> CGPoint in let q = f.enu(l); return screen(q.e, q.n) } }
            if ft.category == "building" {
                var path = Path()
                for ring in [ft.geometry] + ft.outers + ft.holes {
                    let p = pts(ring)
                    guard let f0 = p.first, p.count >= 3 else { continue }
                    path.move(to: f0); for q in p.dropFirst() { path.addLine(to: q) }; path.closeSubpath()
                }
                let on = selectedRefs.contains(ft.ref)
                ctx.fill(path, with: .color((on ? pink : Color.gray).opacity(on ? 0.30 : 0.12)), style: FillStyle(eoFill: true))
                ctx.stroke(path, with: .color(on ? pink : Color.gray), lineWidth: on ? 3 : 1.5)
            } else if let g = ft.geometry.first, ft.geometry.count == 1 {
                let q = f.enu(g), p = screen(q.e, q.n)
                ctx.fill(Path(ellipseIn: CGRect(x: p.x - 3, y: p.y - 3, width: 6, height: 6)), with: .color(.orange))
            }
        }
    }

    private func visibleWidthText() -> String {
        let w = Double(viewSize.width / scale)
        return w >= 1000 ? String(format: "%.0f km", w / 1000) : String(format: "%.0f m", w)
    }

    private func draw(_ ctx: inout GraphicsContext, _ size: CGSize) {
        guard size.width > 0 else { return }
        _ = tiles.tick
        let f = frame
        tiles.draw(&ctx, size: size, frame: f, scale: Double(scale), toWorld: { world($0) }, toScreen: { screen($0, $1) })
        drawOsm(&ctx, f)
        if let r = rectENU() {
            let a = screen(r.w, r.n), b = screen(r.e, r.s)
            let path = Path(CGRect(x: a.x, y: a.y, width: b.x - a.x, height: b.y - a.y))
            ctx.fill(path, with: .color(Color(red: 0.85, green: 0, blue: 0.5).opacity(0.12)))
            ctx.stroke(path, with: .color(Color(red: 0.85, green: 0, blue: 0.5)), style: StrokeStyle(lineWidth: 3, dash: [8, 5]))
            if drawing {
                for p in [a, CGPoint(x: b.x, y: a.y), CGPoint(x: a.x, y: b.y), b] {
                    ctx.fill(Path(ellipseIn: CGRect(x: p.x - 8, y: p.y - 8, width: 16, height: 16)), with: .color(.white))
                    ctx.stroke(Path(ellipseIn: CGRect(x: p.x - 8, y: p.y - 8, width: 16, height: 16)), with: .color(Color(red: 0.85, green: 0, blue: 0.5)), lineWidth: 3)
                }
            }
        }
        if let o = origin {
            let q = f.enu(o), p = screen(q.e, q.n)
            ctx.fill(Path(ellipseIn: CGRect(x: p.x - 9, y: p.y - 9, width: 18, height: 18)), with: .color(.red))
            ctx.stroke(Path(ellipseIn: CGRect(x: p.x - 9, y: p.y - 9, width: 18, height: 18)), with: .color(.white), lineWidth: 3)
            var cross = Path()
            cross.move(to: CGPoint(x: p.x - 18, y: p.y)); cross.addLine(to: CGPoint(x: p.x + 18, y: p.y))
            cross.move(to: CGPoint(x: p.x, y: p.y - 18)); cross.addLine(to: CGPoint(x: p.x, y: p.y + 18))
            ctx.stroke(cross, with: .color(.red), lineWidth: 2)
        }
        // Barre d'échelle et largeur visible (comme Android), puis attribution OSM obligatoire.
        let steps: [Double] = [1, 2, 5, 10, 20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000, 50000, 100000, 200000, 500000]
        let step = steps.first { CGFloat($0) * scale >= 70 } ?? 1_000_000
        let len = CGFloat(step) * scale
        var bar = Path()
        bar.move(to: CGPoint(x: 10, y: 22)); bar.addLine(to: CGPoint(x: 10 + len, y: 22))
        bar.move(to: CGPoint(x: 10, y: 16)); bar.addLine(to: CGPoint(x: 10, y: 28))
        bar.move(to: CGPoint(x: 10 + len, y: 16)); bar.addLine(to: CGPoint(x: 10 + len, y: 28))
        ctx.stroke(bar, with: .color(.black), lineWidth: 3)
        ctx.draw(Text(step >= 1000 ? "\(Int(step / 1000)) km" : "\(Int(step)) m").font(.caption.bold()).foregroundColor(.black), at: CGPoint(x: 10 + len / 2, y: 10))
        ctx.draw(Text("largeur visible : \(visibleWidthText())").font(.caption).foregroundColor(.black), at: CGPoint(x: 90, y: size.height - 26))
        ctx.draw(Text("© OpenStreetMap contributors").font(.system(size: 10)).foregroundColor(.black), at: CGPoint(x: size.width - 85, y: size.height - 8))
    }
}
