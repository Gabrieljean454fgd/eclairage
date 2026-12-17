import LumiSiteCore
import SwiftUI

/// Retour à la ligne automatique des puces (équivalent du FlowRow d'Android).
struct FlowLayout: Layout {
    var spacing: CGFloat = 4

    func sizeThatFits(proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) -> CGSize {
        let maxW = proposal.width ?? 600
        var x: CGFloat = 0, y: CGFloat = 0, rowH: CGFloat = 0, width: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > 0, x + s.width > maxW { y += rowH + spacing; x = 0; rowH = 0 }
            x += s.width + spacing; rowH = max(rowH, s.height); width = max(width, x - spacing)
        }
        return CGSize(width: min(width, maxW), height: y + rowH)
    }

    func placeSubviews(in bounds: CGRect, proposal: ProposedViewSize, subviews: Subviews, cache: inout ()) {
        var x = bounds.minX, y = bounds.minY, rowH: CGFloat = 0
        for v in subviews {
            let s = v.sizeThatFits(.unspecified)
            if x > bounds.minX, x + s.width > bounds.maxX { y += rowH + spacing; x = bounds.minX; rowH = 0 }
            v.place(at: CGPoint(x: x, y: y), proposal: ProposedViewSize(s))
            x += s.width + spacing; rowH = max(rowH, s.height)
        }
    }
}

/// Puce du sélecteur : pastille de la couleur de famille + libellé ; pleine quand elle est choisie.
struct Chip: View {
    let title: String
    var dot: Color?
    var selected = false
    var action: () -> Void
    @EnvironmentObject private var theme: ThemeModel
    var body: some View {
        Button(action: action) {
            HStack(spacing: 6) {
                if let dot { Circle().fill(dot).frame(width: 14, height: 14) }
                Text(title).font(.footnote).lineLimit(1)
            }
            .padding(.horizontal, 10).padding(.vertical, 8)
            .background(selected ? theme.selected : Color(.secondarySystemBackground), in: Capsule())
            .overlay(Capsule().stroke(selected ? theme.accent : Color.gray.opacity(0.4), lineWidth: 1))
        }
        .buttonStyle(.plain)
        .foregroundColor(.primary)
    }
}

/// Sélecteur du catalogue commun (Session > Relevé d'Android) : recherche, récents, favoris, familles, puis types de la famille.
struct CatalogPicker: View {
    @ObservedObject var store: ReleveStore
    let selected: String?
    let onPick: (String) -> Void
    @State private var famille: String?
    @State private var query = ""

    private func typeChip(_ it: CatalogItem) -> some View {
        Chip(title: LsText.shortLabel(it.label, famille: it.famille), dot: familyColor(it.famille), selected: selected == it.code) { onPick(it.code) }
    }

    var body: some View {
        if let cat = store.catalog {
            VStack(alignment: .leading, spacing: 6) {
                HStack {
                    TextField("Rechercher une famille ou un type", text: $query)
                        .textFieldStyle(.roundedBorder).textInputAutocapitalization(.never).autocorrectionDisabled()
                    if !query.isEmpty {
                        Button { query = "" } label: { Image(systemName: "xmark.circle.fill") }.accessibilityLabel("Effacer la recherche")
                    }
                }
                if !query.trimmingCharacters(in: .whitespaces).isEmpty {
                    let found = cat.search(query)
                    if found.isEmpty { Text("Aucun type pour « \(query) ».").font(.caption) }
                    else { FlowLayout { ForEach(found, id: \.code) { typeChip($0) } } }
                } else if famille == nil {
                    if !store.recentItems.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 4) {
                                Text("Récents :").font(.footnote.weight(.medium))
                                ForEach(store.recentItems, id: \.code) { typeChip($0) }
                            }
                        }
                    }
                    if !store.pinnedItems.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 4) {
                                Text("Favoris :").font(.footnote.weight(.medium))
                                ForEach(store.pinnedItems, id: \.code) { typeChip($0) }
                            }
                        }
                    }
                    FlowLayout {
                        ForEach(cat.families(), id: \.self) { f in
                            Chip(title: CatalogReader.Catalog.familyLabel(f), dot: familyColor(f)) { famille = f; query = "" }
                        }
                    }
                } else if let f = famille {
                    HStack {
                        Button("‹ Familles") { famille = nil }
                        let sel = cat.byCode(selected ?? "").flatMap { $0.famille == f ? $0 : nil }
                        Text(sel.map { cat.breadcrumb($0) } ?? CatalogReader.Catalog.familyLabel(f)).font(.subheadline.weight(.medium))
                    }
                    FlowLayout { ForEach(cat.types(f), id: \.code) { typeChip($0) } }
                }
                if let sel = store.item(selected) {
                    Button(store.pins.contains(sel.code) ? "Désépingler \(sel.label)" : "Épingler \(sel.label)") { store.togglePin(sel.code) }
                        .font(.footnote)
                }
            }
        } else {
            Text(store.catalogError ?? "Catalogue en cours de lecture…").foregroundColor(.red).font(.footnote)
        }
    }
}
