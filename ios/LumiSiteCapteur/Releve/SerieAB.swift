import LumiSiteCore
import SwiftUI

/// État de la pose en série (section repliée par défaut) et de la dernière série posée (pour « Annuler » / « Refaire »).
struct SerieState {
    var open = false
    var a: Enu?
    var b: Enu?
    var byCount = true
    var countText = "5"
    var spacingText = "5"
    var autoNumber = false
    /// Identifiants des objets de la dernière série, encore présents.
    var ids: [String] = []
    /// Identifiants (événements de suppression) de la série retirée, rétablis par « Refaire ».
    var removed: [String] = []
    /// > 0 : la boîte « Retirer les n objets de la série ? » est affichée.
    var undoAsk = 0

    var pointA: SerialPlacement.Point? { a.map { SerialPlacement.Point($0.e, $0.n) } }
    var pointB: SerialPlacement.Point? { b.map { SerialPlacement.Point($0.e, $0.n) } }
    var spacing: Double { Double(spacingText.replacingOccurrences(of: ",", with: ".")) ?? .nan }

    var result: SerialPlacement.Result? {
        guard let pa = pointA, let pb = pointB else { return nil }
        return byCount ? SerialPlacement.byCount(pa, pb, Int(countText) ?? 0) : SerialPlacement.bySpacing(pa, pb, spacing)
    }
}

/// « Pose en série, de A à B » (maquette du 31/12, mêmes textes et mêmes identifiants que l'écran Android).
struct SerieSection: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var theme: ThemeModel
    @FocusState private var champFocus: Bool

    private var numberPreview: String {
        var all = store.existingPointNumbers
        var l: [String] = []
        for _ in 0..<3 { let n = PointNumbers.next(all); l.append(n); all.append(n) }
        return l.joined(separator: ", ") + "…"
    }

    private func modeButton(_ title: String, selected: Bool, id: String, action: @escaping () -> Void) -> some View {
        Group {
            if selected { Button(action: action) { Text(title).frame(maxWidth: .infinity) }.buttonStyle(.borderedProminent) }
            else { Button(action: action) { Text(title).frame(maxWidth: .infinity) }.buttonStyle(OutlinedStyle()) }
        }
        .accessibilityIdentifier(id)
    }

    private func pointRow(_ which: String) -> some View {
        let cur = which == "A" ? store.serie.a : store.serie.b
        let text = cur != nil ? "Point \(which) posé" : (which == "A" ? "Touchez le point A sur la carte" : "Puis le point B")
        return HStack {
            Text(text).frame(maxWidth: .infinity, alignment: .leading).accessibilityIdentifier("session_serie_point_" + which.lowercased())
            if cur != nil {
                Button("Refaire \(which)") { if which == "A" { store.serie.a = nil } else { store.serie.b = nil } }
                    .buttonStyle(OutlinedStyle()).accessibilityIdentifier("session_serie_refaire_" + which.lowercased())
            }
        }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Button { store.serie.open.toggle() } label: {
                HStack { Text("Pose en série, de A à B").font(.subheadline.weight(.semibold)); Spacer(); Text(store.serie.open ? "▴" : "▾") }
                    .frame(minHeight: 44).contentShape(Rectangle())
            }
            .buttonStyle(.plain).accessibilityIdentifier("session_serie_entete")
            if store.serie.open { content }
        }
        .toolbar {
            ToolbarItemGroup(placement: .keyboard) {
                Spacer()
                if champFocus { Button("Terminé") { champFocus = false } }
            }
        }
    }

    @ViewBuilder private var content: some View {
        let s = store.serie
        let code = store.draft.code
        VStack(alignment: .leading, spacing: 6) {
            Text("Plusieurs objets identiques répartis sur une ligne : une rue, une file.").font(.footnote)
            Text(code == nil ? "Choisissez d'abord un type dans la liste du catalogue." : "Type : \(store.item(code)?.label ?? code ?? "")")
                .font(.footnote).foregroundColor(code == nil ? .red : .primary).accessibilityIdentifier("session_serie_type")
            pointRow("A")
            pointRow("B")
            HStack(spacing: 8) {
                modeButton("Nombre d'objets", selected: s.byCount, id: "session_serie_mode_nombre") { store.serie.byCount = true }
                modeButton("Écart entre objets", selected: !s.byCount, id: "session_serie_mode_ecart") { store.serie.byCount = false }
            }
            if s.byCount {
                TextField("Nombre d'objets (2 à 200)", text: Binding(get: { store.serie.countText }, set: { store.serie.countText = String($0.filter(\.isNumber).prefix(4)) }))
                    .keyboardType(.numberPad).focused($champFocus).textFieldStyle(.roundedBorder).accessibilityIdentifier("session_serie_nombre")
            } else {
                TextField("Écart entre objets (m, 0,3 minimum)", text: Binding(get: { store.serie.spacingText },
                                                                                 set: { store.serie.spacingText = String($0.filter { $0.isNumber || $0 == "," || $0 == "." }.prefix(7)) }))
                    .keyboardType(.decimalPad).focused($champFocus).textFieldStyle(.roundedBorder).accessibilityIdentifier("session_serie_ecart")
            }
            resultViews(s)
            Toggle("Numéroter automatiquement (\(numberPreview))", isOn: Binding(get: { store.serie.autoNumber }, set: { store.serie.autoNumber = $0 }))
                .font(.footnote).accessibilityIdentifier("session_serie_numeroter")
            posterButton(s)
            Text("Une seule demande de photo, après le dernier objet.").font(.caption)
        }
        .padding(8)
        .overlay(RoundedRectangle(cornerRadius: 8).stroke(theme.accent.opacity(0.6)))
    }

    @ViewBuilder private func resultViews(_ s: SerieState) -> some View {
        if case .refused(let r)? = s.result {
            Text(SerialTexts.refusal(r)).font(.footnote).foregroundColor(.red).accessibilityIdentifier("session_serie_refus")
        }
        if case .ok(let pts)? = s.result, let pa = s.pointA, let pb = s.pointB {
            let dist = hypot(pb.e - pa.e, pb.n - pa.n)
            let sum = s.byCount ? SerialTexts.summaryByCount(pts.count, distM: dist) : SerialTexts.summaryBySpacing(pts.count, distM: dist, spacingM: s.spacing)
            SerieTrace(points: pts, a: pa, dist: dist, accent: theme.accent).frame(height: 56).accessibilityIdentifier("session_serie_trace")
            VStack(alignment: .leading, spacing: 2) {
                Text(sum.title).font(.subheadline.weight(.semibold)); Text(sum.detail).font(.footnote)
            }
            .padding(8).frame(maxWidth: .infinity, alignment: .leading)
            .background(theme.accent.opacity(0.12), in: RoundedRectangle(cornerRadius: 6))
            .accessibilityElement(children: .combine).accessibilityIdentifier("session_serie_apercu")
        }
    }

    private func posterButton(_ s: SerieState) -> some View {
        let pts: [SerialPlacement.Point]? = { if case .ok(let p)? = s.result { return p }; return nil }()
        let label = pts.map { SerialTexts.postButton($0.count) } ?? "Poser les objets"
        return Button { if let pts { store.poserSerie(pts) } } label: { Text(label).frame(maxWidth: .infinity) }
            .buttonStyle(.borderedProminent).disabled(store.draft.code == nil || pts == nil)
            .accessibilityIdentifier("session_serie_poser")
    }
}

/// Trait A–B avec les points régulièrement répartis (extrémités en orange, comme Android).
struct SerieTrace: View {
    let points: [SerialPlacement.Point]
    let a: SerialPlacement.Point
    let dist: Double
    let accent: Color

    var body: some View {
        Canvas { ctx, size in
            let y = size.height / 2, x0: CGFloat = 18, x1 = size.width - 18
            var line = Path(); line.move(to: CGPoint(x: x0, y: y)); line.addLine(to: CGPoint(x: x1, y: y))
            ctx.stroke(line, with: .color(.gray), lineWidth: 3)
            for (i, q) in points.enumerated() {
                var t = dist > 0 ? CGFloat(hypot(q.e - a.e, q.n - a.n) / dist) : 0
                t = min(1, max(0, t))
                let end = i == 0 || (i == points.count - 1 && abs(t - 1) < 1e-3)
                let r: CGFloat = end ? 9 : 6
                let c = CGPoint(x: x0 + (x1 - x0) * t, y: y)
                ctx.fill(Path(ellipseIn: CGRect(x: c.x - r, y: c.y - r, width: 2 * r, height: 2 * r)), with: .color(end ? Color(red: 0.91, green: 0.64, blue: 0) : accent))
            }
        }
    }
}
