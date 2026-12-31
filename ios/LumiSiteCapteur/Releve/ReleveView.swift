import LumiSiteCore
import SwiftUI
import UniformTypeIdentifiers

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
                    if store.serie.ids.count > 0 && m.hasSuffix("Annuler les retire tous.") {
                        Button("↩ Annuler") { store.askUndoSerie() }.font(.footnote.bold()).accessibilityIdentifier("session_message_annuler")
                    }
                    if !store.serie.removed.isEmpty && m.hasSuffix("objets retirés.") {
                        Button("Refaire") { store.redoSerie() }.font(.footnote.bold()).accessibilityIdentifier("session_message_refaire")
                    }
                    Button { store.message = nil } label: { Image(systemName: "xmark") }
                }
                .padding(10)
                .background(.thickMaterial, in: RoundedRectangle(cornerRadius: 10))
                .padding(.bottom, 12)
                .transition(.opacity)
            }
        }
        .alert(SerialTexts.undoTitle(store.serie.undoAsk), isPresented: Binding(get: { store.serie.undoAsk > 0 }, set: { if !$0 { store.cancelUndoSerie() } })) {
            Button("Garder", role: .cancel) { store.cancelUndoSerie() }
            Button("Retirer les \(store.serie.undoAsk)", role: .destructive) { store.undoSerie() }
        } message: { Text("Ils seront supprimés du relevé. Vous pourrez les rétablir avec « Refaire ».") }
        .task(id: store.message) {
            guard let m = store.message else { return }
            // Série posée ou retirée : le bandeau reste jusqu au geste Annuler / Refaire ou à la croix.
            if m.hasSuffix("Annuler les retire tous.") || m.hasSuffix("objets retirés.") { return }
            try? await Task.sleep(nanoseconds: 6_000_000_000)
            if !Task.isCancelled { store.message = nil }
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
            SerieSection()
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
                    Button { store.delete(e.id) } label: { Text("🗑") }.buttonStyle(OutlinedStyle()).accessibilityLabel("Supprimer")
                }
            }
        }
    }
}
