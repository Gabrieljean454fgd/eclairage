import LumiSiteCore
import SwiftUI
import UIKit

/// Fiche objet : « Détails (facultatif) » d'Android (sous-type, statut, technologie, culot, puissance, température, référence, état)
/// plus les champs communs niveau, pièce, quantité du contrat Android/Apple. Rien ne bloque : un champ vide reste absent.
struct DetailsFormView: View {
    @ObservedObject var store: ReleveStore
    let code: String?
    @Binding var values: [String: String]
    @State private var open = true

    private func text(_ label: String, _ key: String, decimal: Bool = false, number: Bool = false) -> some View {
        let b = Binding(get: { values[key] ?? "" }, set: { values[key] = $0 })
        let err = DetailsForm.validate(key, values[key] ?? "")
        return VStack(alignment: .leading, spacing: 2) {
            TextField(label, text: b)
                .textFieldStyle(.roundedBorder)
                .keyboardType(decimal ? .decimalPad : (number ? .numberPad : .default))
                .overlay(RoundedRectangle(cornerRadius: 6).stroke(err == nil ? Color.clear : Color.red, lineWidth: 1))
            if let err { Text(err).font(.caption).foregroundColor(.red) }
        }
    }

    private func toggleChip(_ key: String, _ value: String) -> some View {
        Chip(title: value, selected: values[key] == value) { values[key] = values[key] == value ? "" : value }
    }

    private var levels: [String] {
        var out = store.counts.compactMap { $0.niveau }
        for p in store.plans where !out.contains(p.name) { out.append(p.name) }
        return out
    }

    private var rooms: [String] {
        let n = (values["niveau"] ?? "").trimmingCharacters(in: .whitespaces)
        return store.counts.filter { ($0.niveau ?? "") == n }.flatMap { $0.rooms.compactMap { $0.piece } }
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            Button(open ? "Masquer les détails" : "Détails (facultatif)") { open.toggle() }
            if open {
                text("Niveau", "niveau")
                if !levels.isEmpty {
                    FlowLayout { ForEach(levels, id: \.self) { l in Chip(title: l, selected: values["niveau"] == l) { values["niveau"] = l } } }
                }
                text("Pièce", "piece")
                if !rooms.isEmpty {
                    FlowLayout { ForEach(rooms, id: \.self) { r in Chip(title: r, selected: values["piece"] == r) { values["piece"] = r } } }
                }
                text("Quantité (1 si vide)", "quantite", number: true)
                let subs: [String]? = code.flatMap { SousTypeProposes.codesAvecSousType.contains($0) ? SousTypeProposes.spots : nil }
                if let subs {
                    Text("Sous-type :").font(.footnote.weight(.medium))
                    FlowLayout { ForEach(subs, id: \.self) { toggleChip("sous_type", $0) } }
                }
                Text("Statut :").font(.footnote.weight(.medium))
                FlowLayout { ForEach(StatutProposes.all, id: \.self) { toggleChip("status", $0) } }
                Text("État :").font(.footnote.weight(.medium))
                FlowLayout { ForEach(EtatProposes.all, id: \.self) { toggleChip("etat", $0) } }
                text("État (texte libre)", "etat")
                if subs == nil { text("Sous-type", "sous_type") }
                text("Technologie", "technologie")
                text("Culot", "culot")
                text("Puissance (W)", "puissance_W", decimal: true)
                text("Température de couleur (K)", "temp_couleur_K", decimal: true)
                text("Référence étiquette", "ref_etiquette")
            }
        }
    }
}

/// Ajuster la position (10 cm / 50 cm) : ↑ = +N, → = +E.
struct NudgeCross: View {
    let site: Enu
    let onMove: (Enu) -> Void
    @State private var step = 0.1

    var body: some View {
        VStack(spacing: 6) {
            HStack {
                Text("Ajuster la position (10 cm / 50 cm)").font(.subheadline.weight(.medium))
                Chip(title: "10 cm", selected: step == 0.1) { step = 0.1 }
                Chip(title: "50 cm", selected: step == 0.5) { step = 0.5 }
            }
            Button("↑") { onMove(Enu(e: site.e, n: site.n + step, u: site.u)) }.buttonStyle(OutlinedStyle())
            HStack(spacing: 8) {
                Button("←") { onMove(Enu(e: site.e - step, n: site.n, u: site.u)) }.buttonStyle(OutlinedStyle())
                Text(String(format: "E %.2f\nN %.2f", site.e, site.n)).font(.caption).multilineTextAlignment(.center)
                Button("→") { onMove(Enu(e: site.e + step, n: site.n, u: site.u)) }.buttonStyle(OutlinedStyle())
            }
            Button("↓") { onMove(Enu(e: site.e, n: site.n - step, u: site.u)) }.buttonStyle(OutlinedStyle())
        }
        .frame(maxWidth: .infinity)
    }
}

enum PhotoRole: String, Identifiable {
    case etiquette, vue
    var id: String { rawValue }
}

/// Appareil photo (ou photothèque s'il n'y a pas de caméra) ; rend les octets JPEG.
struct CameraPicker: UIViewControllerRepresentable {
    let onImage: (Data?) -> Void

    func makeUIViewController(context: Context) -> UIImagePickerController {
        let p = UIImagePickerController()
        p.sourceType = UIImagePickerController.isSourceTypeAvailable(.camera) ? .camera : .photoLibrary
        p.delegate = context.coordinator
        return p
    }
    func updateUIViewController(_ vc: UIImagePickerController, context: Context) {}
    func makeCoordinator() -> Coordinator { Coordinator(onImage) }

    final class Coordinator: NSObject, UIImagePickerControllerDelegate, UINavigationControllerDelegate {
        let onImage: (Data?) -> Void
        init(_ f: @escaping (Data?) -> Void) { onImage = f }
        func imagePickerController(_ picker: UIImagePickerController, didFinishPickingMediaWithInfo info: [UIImagePickerController.InfoKey: Any]) {
            let img = info[.originalImage] as? UIImage
            onImage(img?.jpegData(compressionQuality: 0.85))
        }
        func imagePickerControllerDidCancel(_ picker: UIImagePickerController) { onImage(nil) }
    }
}

/// Panneau « Relevé sélectionné » (fond orangé comme Android) : déplacer, détails, photos, commentaire, famille, suppression.
struct SelectedPanel: View {
    @ObservedObject var store: ReleveStore
    let event: SurveyEvent
    @Binding var moving: Bool
    @Binding var moveTarget: Enu?
    @State private var note = ""
    @State private var open = false
    @State private var changeFamily = false
    @State private var confirmDelete = false
    @State private var photoRole: PhotoRole?
    @State private var fiche: [String: String] = [:]

    private var pos: Enu? { event.manualSite }
    private var photosText: String {
        let n = event.attachments?.count ?? 0
        return n > 0 ? " · Photos et sons (\(n))" : ""
    }

    private func load() {
        note = event.note ?? ""
        fiche = DetailsForm.values(event.payload?.details)
    }

    private func save() {
        let id = event.id
        let newNote = note.trimmingCharacters(in: .whitespacesAndNewlines)
        let oldFiche = DetailsForm.values(event.payload?.details)
        let ficheChanged = fiche.filter { !$0.value.trimmingCharacters(in: .whitespaces).isEmpty } != oldFiche
        if ficheChanged {
            // Le contrôle est fait avant d'écrire : une valeur invalide n'écrit rien.
            do { _ = try DetailsForm.build(fiche) } catch { store.message = error.localizedDescription; return }
        }
        var current = id
        if newNote != (event.note ?? "") { store.setNote(current, newNote); if let s = store.selectedId { current = s } }
        if ficheChanged { store.setDetails(current, values: fiche) }
        store.message = "Relevé enregistré."
        open = false
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 6) {
            HStack {
                Text("Relevé sélectionné : \(store.label(of: event))\(photosText)").font(.subheadline.weight(.semibold))
                Spacer()
                Button { confirmDelete = true } label: { Text("🗑").font(.title3) }
                    .buttonStyle(OutlinedStyle()).accessibilityLabel("Supprimer le relevé")
            }
            if let p = (moving ? moveTarget : nil) ?? pos {
                Text(String(format: "E %.2f, N %.2f m", p.e, p.n)).font(.caption)
            }
            if moving {
                Text("Glissez le symbole avec un doigt, puis validez.").font(.caption)
                HStack {
                    Button("Valider le déplacement") {
                        if let t = moveTarget { store.move(event.id, to: t) }
                        moving = false; moveTarget = nil
                    }.buttonStyle(.borderedProminent).disabled(moveTarget == nil)
                    Button("Annuler") { moving = false; moveTarget = nil }.buttonStyle(OutlinedStyle())
                }
            } else {
                HStack {
                    if pos != nil { Button("Déplacer") { moveTarget = nil; moving = true }.buttonStyle(.borderedProminent) }
                    Button(open ? "Détails ▾" : "Détails ▸") { open.toggle() }.buttonStyle(OutlinedStyle())
                    Button("Fermer") { store.select(nil) }.buttonStyle(OutlinedStyle())
                }
                if open {
                    HStack {
                        Button("Photo étiquette (\(store.photoCount(event, role: "etiquette")))") { photoRole = .etiquette }.buttonStyle(OutlinedStyle())
                        Button("Photo vue (\(store.photoCount(event, role: "vue")))") { photoRole = .vue }.buttonStyle(OutlinedStyle())
                    }
                    if let p = pos { NudgeCross(site: p) { store.move(event.id, to: $0) } }
                    Button("Déplacer au point touché sur la carte") {
                        if let q = store.picked { store.move(event.id, to: Enu(e: q.e, n: q.n, u: pos?.u ?? 0)); store.picked = nil }
                    }.buttonStyle(OutlinedStyle()).disabled(store.picked == nil)
                    DetailsFormView(store: store, code: event.kind, values: $fiche)
                    TextField("Commentaire", text: $note).textFieldStyle(.roundedBorder)
                    HStack {
                        Button("Enregistrer") { save() }.buttonStyle(.borderedProminent)
                        Button("Changer de famille") { changeFamily.toggle() }.buttonStyle(OutlinedStyle())
                        Button("Dupliquer ici") {
                            if let q = store.picked { store.duplicate(event.id, at: q); store.picked = nil }
                            else { store.message = "Touchez d'abord le plan à l'endroit de la copie." }
                        }.buttonStyle(OutlinedStyle())
                    }
                    if let it = store.item(event.kind), let cat = store.catalog {
                        Text("Famille et type actuels : \(cat.breadcrumb(it))").font(.caption)
                    }
                    if changeFamily {
                        CatalogPicker(store: store, selected: event.kind) { code in
                            if let it = store.item(code) { store.changeKind(event.id, to: it) }
                            changeFamily = false
                        }
                    }
                }
            }
        }
        .padding(8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.orange.opacity(0.13))
        .onAppear { load() }
        .onChange(of: event.id) { _ in load() }
        .confirmationDialog("Supprimer ce relevé ?", isPresented: $confirmDelete, titleVisibility: .visible) {
            Button("Supprimer", role: .destructive) { moving = false; moveTarget = nil; store.delete(event.id) }
            Button("Annuler", role: .cancel) {}
        } message: { Text("Il reste dans le journal et peut être rétabli avec « Annuler ».") }
        .fullScreenCover(item: $photoRole) { role in
            CameraPicker { data in
                photoRole = nil
                if let data { store.attachPhoto(data, role: role.rawValue) }
            }.ignoresSafeArea()
        }
    }
}

/// Compteurs par niveau puis par pièce (même règle qu'Android : dernière version, supprimés exclus, quantité absente = 1).
struct CountersView: View {
    let counts: [LevelCount]

    var body: some View {
        let total = counts.reduce(0) { $0 + $1.total }
        VStack(alignment: .leading, spacing: 3) {
            Text("Compteurs (\(total))").font(.subheadline.weight(.semibold))
            if counts.isEmpty { Text("Rien d'implanté sur ce relevé").font(.caption) }
            ForEach(counts.indices, id: \.self) { i in
                let l = counts[i]
                Text("\(l.niveau ?? "Niveau non renseigné") : \(l.total)").font(.footnote.weight(.medium))
                ForEach(l.rooms.indices, id: \.self) { j in
                    Text("    \(l.rooms[j].piece ?? "Pièce non renseignée") : \(l.rooms[j].total)").font(.footnote)
                }
            }
        }
    }
}
