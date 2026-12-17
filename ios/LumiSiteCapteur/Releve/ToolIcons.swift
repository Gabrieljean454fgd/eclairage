import SwiftUI

/// Pictogrammes d'Annoter : mêmes tracés que `ToolIcons.kt` d'Android (grille 24 × 24, trait 2, bouts arrondis).
enum ToolIcon {
    case line, polygon, comment, select, rectangle

    /// Chaque sous-tracé : points ; `closed` ferme la figure.
    private var strokes: [(pts: [(CGFloat, CGFloat)], closed: Bool)] {
        switch self {
        case .rectangle: return [([(4, 6), (20, 6), (20, 18), (4, 18)], true)]
        case .line: return [([(3, 19), (10, 9), (15, 14), (21, 5)], false),
                            ([(3, 18.5), (3, 19.5)], false), ([(10, 8.5), (10, 9.5)], false), ([(15, 13.5), (15, 14.5)], false)]
        case .polygon: return [([(12, 3), (21, 9.5), (17.5, 20), (6.5, 20), (3, 9.5)], true)]
        case .comment: return [([(4, 5), (20, 5), (20, 16), (10, 16), (6, 20), (6, 16), (4, 16)], true)]
        case .select: return [([(5, 3), (5, 19), (9.5, 14.5), (13, 21), (15.5, 20), (12, 13.5), (18, 13.5)], true)]
        }
    }

    func path(in rect: CGRect) -> Path {
        let k = min(rect.width, rect.height) / 24
        var p = Path()
        for s in strokes {
            for (i, q) in s.pts.enumerated() {
                let pt = CGPoint(x: rect.minX + q.0 * k, y: rect.minY + q.1 * k)
                if i == 0 { p.move(to: pt) } else { p.addLine(to: pt) }
            }
            if s.closed { p.closeSubpath() }
        }
        return p
    }
}

struct ToolIconView: View {
    let icon: ToolIcon
    var size: CGFloat = 28
    var body: some View {
        Canvas { ctx, sz in
            ctx.stroke(icon.path(in: CGRect(origin: .zero, size: sz)), with: .foreground,
                       style: StrokeStyle(lineWidth: 2 * min(sz.width, sz.height) / 24, lineCap: .round, lineJoin: .round))
        }
        .frame(width: size, height: size)
    }
}
