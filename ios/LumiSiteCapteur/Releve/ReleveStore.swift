import CoreLocation
import Foundation
import LumiSiteCore
import PDFKit
import SwiftUI
import UIKit

/// Une visite de relevé trouvée sur l'appareil (dossier `Documents/LumiSiteReleve/ses-…`).
struct ReleveVisit: Identifiable {
    let url: URL
    let name: String
    let siteName: String
    let createdUtcMs: Int64
    var id: URL { url }
    var dateText: String {
        let f = DateFormatter(); f.locale = Locale(identifier: "fr_FR"); f.dateFormat = "dd/MM HH:mm"
        return f.string(from: Date(timeIntervalSince1970: Double(createdUtcMs) / 1000))
    }
}

/// Outils de l'onglet Annoter (comme Android : poser une note, tracer une ligne, une forme, ou sélectionner).
enum DrawTool: String { case select, note, line, shape }

/// Saisie en cours (formulaire de la fiche objet, avant « Enregistrer le relevé »).
struct Draft {
    var code: String?
    var note = ""
    var values: [String: String] = [:]
}

/// Position d'un objet, résolue pour l'affichage sur le plan.
struct PlacedObject: Identifiable {
    let event: SurveyEvent
    var id: String { event.id }
    var position: Enu? { event.manualSite }
}

/// Carnet de relevé (iPad / iPhone) : une visite ouverte, ses objets, la saisie en cours et les actions de la fiche.
/// Toute la logique de données est dans LumiSiteCore (testée) ; ce type ne fait que relier l'écran.
@MainActor
final class ReleveStore: ObservableObject {
    static let rootDir: URL = {
        let d = FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0].appendingPathComponent("LumiSiteReleve", isDirectory: true)
        try? FileManager.default.createDirectory(at: d, withIntermediateDirectories: true)
        return d
    }()

    @Published private(set) var catalog: CatalogReader.Catalog?
    @Published private(set) var catalogError: String?
    @Published private(set) var visits: [ReleveVisit] = []
    @Published private(set) var visit: VisitFolder?
    @Published private(set) var current: [SurveyEvent] = []
    @Published private(set) var counts: [LevelCount] = []
    @Published private(set) var plans: [PlanRef] = []
    /// Annoter : formes et notes visibles, outil courant et tracé en cours (points touchés).
    @Published private(set) var shapes: [ShapeEvent] = []
    @Published var drawTool: DrawTool = .select
    @Published var annotationType = "Passage de câble"
    @Published var shapeKind = "rectangle"
    @Published var drawPts: [Enu] = []
    @Published var drawLabel = ""
    @Published var drawComment = ""
    @Published var selectedShapeId: String?
    static let annotationTypes = ["Passage de câble", "Câble à nu", "En default", "Capteur", "Cablette de terre", "Niveau", "Texte"]
    @Published var planId: String?
    /// Fond OpenStreetMap (sans plan) : disponible quand le site a une origine géographique.
    @Published var showOSM = false
    @Published private(set) var selectedId: String?
    /// Point touché sur le plan (mètres du repère du plan, ou de la grille sans plan).
    @Published var picked: Enu? { didSet { serieTapIfOpen() } }
    /// Pose en série A → B (écran « Pose en série, de A à B ») : état de la section et de la dernière série posée.
    @Published var serie = SerieState()
    @Published var draft = Draft()
    @Published var message: String?
    /// Identifiant de la dernière suppression : « Annuler » la rétablit.
    @Published private(set) var undoDeleteId: String?
    @Published var shareURL: URL?
    /// Dernier zip exporté (le bouton « Partager le dernier export » le rouvre sans refaire le zip).
    @Published private(set) var lastExport: URL?
    @Published var busy = false
    @Published private(set) var recents: [String] = []
    @Published private(set) var pins: Set<String> = []

    /// Branché sur `CaptureEngine.linkImages(toObject:)` : les images du mode mesure portent l'objet sélectionné.
    var onSelectionChanged: (@MainActor (String?) -> Void)?

    private let defaults = UserDefaults.standard

    init() {
        loadCatalog()
        recents = (defaults.string(forKey: "releve.recents") ?? "").split(separator: "|").map(String.init)
        pins = Set((defaults.string(forKey: "releve.pins") ?? "").split(separator: "|").map(String.init))
        refreshVisits()
    }

    // MARK: - Catalogue

    private func loadCatalog() {
        guard let url = Bundle.main.url(forResource: "lumisite_catalog_2", withExtension: "json") else {
            catalogError = "Catalogue absent de l'application."
            return
        }
        do { catalog = try CatalogReader.read(at: url) } catch { catalogError = "Catalogue illisible : \(error)" }
    }

    func item(_ code: String?) -> CatalogItem? { code.flatMap { catalog?.byCodeOrLegacy($0) } }

    func label(of e: SurveyEvent) -> String {
        if let i = item(e.kind) { return LsText.shortLabel(i.label, famille: i.famille) }
        return e.payload?.ls_label ?? e.kind
    }

    var recentItems: [CatalogItem] {
        let fromEvents = current.reversed().compactMap { item($0.kind) }
        var seen = Set<String>(); var out: [CatalogItem] = []
        for i in recents.compactMap({ item($0) }) + fromEvents where !seen.contains(i.code) { seen.insert(i.code); out.append(i) }
        return Array(out.prefix(6))
    }

    var pinnedItems: [CatalogItem] {
        pins.compactMap { item($0) }.sorted { $0.label < $1.label }
    }

    func togglePin(_ code: String) {
        if pins.contains(code) { pins.remove(code) } else { pins.insert(code) }
        defaults.set(pins.sorted().joined(separator: "|"), forKey: "releve.pins")
    }

    // MARK: - Visites

    func refreshVisits() {
        let urls = (try? FileManager.default.contentsOfDirectory(at: Self.rootDir, includingPropertiesForKeys: nil)) ?? []
        let dec = JSONDecoder()
        visits = urls.filter { $0.hasDirectoryPath && $0.lastPathComponent.hasPrefix("ses-") }.compactMap { url -> ReleveVisit? in
            guard let h = try? dec.decode(SessionHeader.self, from: Data(contentsOf: url.appendingPathComponent("session_header.json"))) else { return nil }
            let site = (try? dec.decode(Site.self, from: Data(contentsOf: url.appendingPathComponent("site.json"))))?.name ?? ""
            return ReleveVisit(url: url, name: h.name, siteName: site, createdUtcMs: h.createdUtcMs)
        }.sorted { $0.createdUtcMs > $1.createdUtcMs }
    }

    private var deviceId: String {
        if let d = defaults.string(forKey: "releve.deviceId") { return d }
        let d = Ids.new("dev"); defaults.set(d, forKey: "releve.deviceId"); return d
    }

    private var device: Device {
        Device(id: deviceId, model: UIDevice.current.model, osVersion: UIDevice.current.systemVersion, appVersion: AppVersion.text)
    }

    /// Crée une visite. `origin` = origine géographique du site (sinon 0, 0 et source « UNKNOWN » : pas de carte, positions en mètres).
    func createVisit(siteName: String, visitName: String, origin: LatLon?, originSource: String = "DEVICE_GNSS", zone: BBox? = nil,
                     osm: OsmSnapshot? = nil, selectedBuildings: [String] = []) {
        let s = siteName.trimmingCharacters(in: .whitespacesAndNewlines)
        let site = Site(id: Ids.new("site"), name: s.isEmpty ? "Site" : s, origin: origin ?? LatLon(lat: 0, lon: 0),
                        originSource: origin == nil ? "UNKNOWN" : originSource, createdUtcMs: Clock.utcMs(),
                        bbox: zone ?? osm?.bbox, rects: zone.map { [$0] }, osm: osm, selectedBuildingOsmRefs: selectedBuildings)
        let v = visitName.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            let f = try VisitFolder(parent: Self.rootDir, site: site, name: v.isEmpty ? "Visite" : v, device: device)
            openFolder(f)
        } catch { message = "Visite non créée : \(error.localizedDescription)" }
        refreshVisits()
    }

    func open(_ v: ReleveVisit) {
        do { openFolder(try VisitFolder(reopening: v.url)) } catch { message = "Visite illisible : \(error.localizedDescription)" }
    }

    private func openFolder(_ f: VisitFolder) {
        visit = f
        selectedId = nil; picked = nil; undoDeleteId = nil; serie = SerieState()
        drawTool = .select; drawPts = []; selectedShapeId = nil
        draft = Draft()
        refresh()
        planId = plans.first?.id
        showOSM = planId == nil && osmFrame != nil
        if let p = plans.first(where: { $0.id == planId }) { draft.values["niveau"] = p.name }
        onSelectionChanged?(nil)
    }

    func close() {
        try? visit?.seal()
        visit = nil; current = []; counts = []; plans = []; shapes = []; selectedId = nil; picked = nil; serie = SerieState()
        drawTool = .select; drawPts = []; selectedShapeId = nil
        onSelectionChanged?(nil)
        refreshVisits()
    }

    func deleteVisit(_ v: ReleveVisit) {
        try? FileManager.default.removeItem(at: v.url)
        refreshVisits()
    }

    private func refresh() {
        guard let v = visit else { return }
        current = v.current
        counts = v.counts()
        plans = v.plans()
        shapes = v.shapes
    }

    // MARK: - Annoter

    func setTool(_ t: DrawTool) { drawTool = t; drawPts = []; selectedShapeId = nil; if t != .select { select(nil) } }

    /// Toucher la carte avec un outil de tracé actif : vrai si le toucher a servi au tracé.
    func tapDraw(_ p: Enu) -> Bool {
        switch drawTool {
        case .select: return false
        case .note: commitShape(kind: "annotation", geometry: "point", points: [p], annotation: annotationType)
        case .line: drawPts.append(p)
        case .shape:
            drawPts.append(p)
            if drawPts.count == 2 {
                if shapeKind == "rectangle" { commitShape(kind: "shape", geometry: "rectangle", points: drawPts) }
                else { commitShape(kind: "shape", geometry: "circle", points: [drawPts[0]], radius: hypot(drawPts[1].e - drawPts[0].e, drawPts[1].n - drawPts[0].n)) }
            }
        }
        return true
    }

    func finishLine() {
        guard drawPts.count >= 2 else { return }
        commitShape(kind: "shape", geometry: drawPts.count == 2 ? "line" : "polyline", points: drawPts)
    }

    private func commitShape(kind: String, geometry: String, points: [Enu], radius: Double? = nil, annotation: String? = nil) {
        guard let v = visit else { return }
        do {
            let sh = try v.addShape(kind: kind, geometryType: geometry, points: points, radiusM: radius, label: drawLabel, comment: drawComment,
                                    annotationType: annotation)
            shapes = v.shapes; selectedShapeId = sh.id; drawPts = []; drawLabel = ""; drawComment = ""
            message = kind == "annotation" ? "Note enregistrée." : "Forme enregistrée."
        } catch { message = "Forme non enregistrée : \(error.localizedDescription)" }
    }

    func deleteShape(_ id: String) {
        guard let v = visit else { return }
        do { _ = try v.setShapeDeleted(id, true); shapes = v.shapes; if selectedShapeId == id { selectedShapeId = nil }; message = "Forme supprimée." }
        catch { message = error.localizedDescription }
    }

    /// Texte d'une forme ou note (libellé + commentaire), depuis le mini-menu de la carte.
    func setShapeText(_ id: String, label: String, comment: String) {
        guard let v = visit else { return }
        do {
            if let e = try v.updateShape(id, text: (label: label, comment: comment)) { shapes = v.shapes; if selectedShapeId == id { selectedShapeId = e.id } }
            message = "Texte enregistré."
        } catch { message = error.localizedDescription }
    }

    /// Déplace une forme (ses points suivent) ; la forme déplacée reste sélectionnée.
    func moveShape(_ id: String, dE: Double, dN: Double) {
        guard let v = visit, let sh = shapes.first(where: { $0.id == id }) else { return }
        do {
            if let e = try v.updateShape(id, points: sh.points.map { Enu(e: $0.e + dE, n: $0.n + dN, u: $0.u) }) {
                shapes = v.shapes; if selectedShapeId == id { selectedShapeId = e.id }
            }
        } catch { message = error.localizedDescription }
    }

    func duplicateShape(_ id: String, dE: Double, dN: Double) {
        guard let v = visit else { return }
        do {
            if let e = try v.duplicateShape(id, dE: dE, dN: dN) { shapes = v.shapes; selectedShapeId = e.id; message = "Forme dupliquée." }
        } catch { message = error.localizedDescription }
    }

    /// Appui long sur la carte : pose une note du type choisi à cet endroit, en un appui.
    func quickAnnotation(_ type: String, at p: Enu) {
        let (l, c) = (drawLabel, drawComment)
        drawLabel = ""; drawComment = ""
        let tool = drawTool
        drawTool = .note
        annotationType = type
        _ = tapDraw(p)
        drawTool = tool == .select ? .select : tool
        drawLabel = l; drawComment = c
    }

    /// « Annuler » : abandonne le tracé en cours, sinon supprime la dernière forme posée.
    func undoDraw() {
        if !drawPts.isEmpty { drawPts = []; return }
        if let last = shapes.last { deleteShape(last.id) }
    }

    func selectShape(_ id: String?) { selectedShapeId = id; if id != nil { select(nil) } }

    // MARK: - Pose et fiche

    var selected: SurveyEvent? { current.first { $0.id == selectedId } }
    var siteTitle: String { visit?.site.name ?? "" }

    func select(_ id: String?) {
        if id != nil { selectedShapeId = nil }
        selectedId = id
        onSelectionChanged?(id)
    }

    /// Plan affiché (nil = grille en mètres).
    var plan: PlanRef? { plans.first { $0.id == planId } }

    func choose(_ code: String) {
        if draft.code != code {
            draft.code = code
            // Comme Android : le sous-type ne suit pas d'une famille à l'autre.
            draft.values["sous_type"] = nil
        }
    }

    var canSave: Bool { draft.code != nil && picked != nil }

    /// « Enregistrer le relevé » : pose l'objet choisi au point touché, avec la fiche saisie.
    func saveSurvey() {
        guard let v = visit, let code = draft.code, let it = item(code), let at = picked else { return }
        do {
            let d = try DetailsForm.build(draft.values)
            let n = draft.note.trimmingCharacters(in: .whitespacesAndNewlines)
            let e = try v.place(it, at: at, note: n.isEmpty ? nil : n, details: d)
            draft.note = ""
            picked = nil
            recents = LsRecents.push(recents, it.code, limit: 6)
            defaults.set(recents.joined(separator: "|"), forKey: "releve.recents")
            refresh()
            select(e.id)
            message = "Relevé enregistré."
        } catch { message = error.localizedDescription }
    }

    func edit(_ id: String, _ action: (VisitFolder, String) throws -> SurveyEvent?) {
        guard let v = visit else { return }
        do {
            if let e = try action(v, id) { if selectedId == id { select(e.id) } }
            refresh()
        } catch { message = "Modification non enregistrée : \(error.localizedDescription)" }
    }

    func move(_ id: String, to p: Enu) { edit(id) { try $0.move($1, to: p) } }
    func setNote(_ id: String, _ note: String) { edit(id) { try $0.setNote($1, note) } }
    func changeKind(_ id: String, to item: CatalogItem) { edit(id) { try $0.changeKind($1, to: item) } }

    func setDetails(_ id: String, values: [String: String]) {
        do {
            let d = try DetailsForm.build(values)
            edit(id) { try $0.setDetails($1, d) }
        } catch { message = error.localizedDescription }
    }

    func duplicate(_ id: String, at p: Enu) {
        guard let v = visit else { return }
        do { if let e = try v.duplicate(id, at: p) { refresh(); select(e.id) } } catch { message = error.localizedDescription }
    }

    func delete(_ id: String) {
        guard let v = visit else { return }
        do {
            if let e = try v.delete(id) {
                undoDeleteId = e.id
                if selectedId == id { select(nil) }
                refresh()
                message = "Relevé supprimé."
            }
        } catch { message = error.localizedDescription }
    }

    func undoDelete() {
        guard let v = visit, let id = undoDeleteId else { return }
        do {
            if let e = try v.undelete(id) { select(e.id); message = "Relevé rétabli." }
            undoDeleteId = nil
            refresh()
        } catch { message = error.localizedDescription }
    }

    func attachPhoto(_ jpeg: Data, role: String) {
        guard let id = selectedId else { return }
        edit(id) { try $0.attach($1, data: jpeg, role: role) }
        message = "Photo rattachée à l'objet."
    }

    func photoCount(_ e: SurveyEvent, role: String) -> Int { (e.attachments ?? []).filter { $0.role == role }.count }

    // MARK: - Pose en série A → B

    /// Deux appuis sur la carte quand la section est ouverte : le premier devient A, le second B (le point est consommé).
    func serieTapIfOpen() {
        guard serie.open, let p = picked else { return }
        if serie.a == nil { serie.a = p; picked = nil }
        else if serie.b == nil, p.e != serie.a?.e || p.n != serie.a?.n { serie.b = p; picked = nil }
    }

    /// Numéros de point des relevés courants, dans l'ordre de création.
    var existingPointNumbers: [String?] { current.map { $0.payload?.details?.numeroPoint } }

    /// « Poser les n objets » : n relevés indépendants (même chemin que « Enregistrer le relevé »), un seul geste « Annuler ».
    func poserSerie(_ points: [SerialPlacement.Point]) {
        guard let v = visit, let code = draft.code, let it = item(code) else { return }
        let details: SurveyDetails?
        do { details = try DetailsForm.build(draft.values) } catch { message = error.localizedDescription; return }
        let drafts = SerialPlacement.drafts(points, details: details, existingNumbers: serie.autoNumber ? existingPointNumbers : nil)
        var ids: [String] = []
        for d in drafts {
            do { ids.append(try v.place(it, at: Enu(e: d.e, n: d.n, u: 0), details: d.details).id) } catch { break }
        }
        if ids.isEmpty { message = "Série non enregistrée."; return }
        recents = LsRecents.push(recents, it.code, limit: 6)
        defaults.set(recents.joined(separator: "|"), forKey: "releve.recents")
        serie.ids = ids; serie.removed = []; serie.a = nil; serie.b = nil
        refresh()
        // Une seule demande de photo, après le dernier objet : on le sélectionne, sa fiche propose « Photo étiquette / vue ».
        select(ids.last)
        message = SerialTexts.doneMessage(done: ids.count, total: drafts.count)
    }

    /// « Annuler » après une série : demande confirmation (boîte « Retirer les n objets de la série ? »).
    func askUndoSerie() { if serie.ids.count > 1 { serie.undoAsk = serie.ids.count } else if let id = serie.ids.first { serie.ids = []; delete(id) } }

    func cancelUndoSerie() { serie.undoAsk = 0 }

    func undoSerie() {
        guard let v = visit else { return }
        let n = serie.ids.count
        serie.undoAsk = 0
        var removed: [String] = []
        for id in serie.ids.reversed() { if let e = try? v.delete(id) { removed.append(e.id) } }
        serie.ids = []; serie.removed = removed.reversed()
        select(nil)
        refresh()
        message = "\(n) objets retirés."
    }

    /// « Refaire » : rétablit la série retirée (les objets reviennent dans le même ordre).
    func redoSerie() {
        guard let v = visit else { return }
        var back: [String] = []
        for id in serie.removed { if let e = try? v.undelete(id) { back.append(e.id) } }
        serie.removed = []; serie.ids = back
        refresh()
        message = "\(back.count) objets rétablis. Annuler les retire tous."
    }

    // MARK: - Plans

    /// Importe un plan (PDF : première page ; image : telle quelle), réduit à 4096 px au plus, nommé d'après le niveau.
    func importPlan(from url: URL, name: String) {
        guard let v = visit else { return }
        let access = url.startAccessingSecurityScopedResource()
        defer { if access { url.stopAccessingSecurityScopedResource() } }
        guard let image = Self.render(url), let png = image.pngData() else { message = "Plan illisible."; return }
        do {
            let ref = try v.addPlan(name: name.isEmpty ? url.deletingPathExtension().lastPathComponent : name, imageData: png,
                                    widthPx: Int(image.size.width * image.scale), heightPx: Int(image.size.height * image.scale))
            refresh()
            showPlan(ref.id)
            message = "Plan importé : réglez maintenant son échelle."
        } catch { message = "Plan non importé : \(error.localizedDescription)" }
    }

    nonisolated static func render(_ url: URL) -> UIImage? {
        let maxSide: CGFloat = 4096
        if url.pathExtension.lowercased() == "pdf" {
            guard let doc = PDFDocument(url: url), let page = doc.page(at: 0) else { return nil }
            let box = page.bounds(for: .mediaBox)
            guard box.width > 0, box.height > 0 else { return nil }
            let k = maxSide / max(box.width, box.height)
            let size = CGSize(width: (box.width * k).rounded(), height: (box.height * k).rounded())
            let format = UIGraphicsImageRendererFormat.default(); format.scale = 1; format.opaque = true
            return UIGraphicsImageRenderer(size: size, format: format).image { ctx in
                UIColor.white.setFill(); ctx.fill(CGRect(origin: .zero, size: size))
                ctx.cgContext.translateBy(x: 0, y: size.height); ctx.cgContext.scaleBy(x: k, y: -k)
                page.draw(with: .mediaBox, to: ctx.cgContext)
            }
        }
        guard let data = try? Data(contentsOf: url), let img = UIImage(data: data) else { return nil }
        let k = min(1, maxSide / max(img.size.width * img.scale, img.size.height * img.scale))
        if k >= 1 { return img }
        let size = CGSize(width: (img.size.width * img.scale * k).rounded(), height: (img.size.height * img.scale * k).rounded())
        let format = UIGraphicsImageRendererFormat.default(); format.scale = 1
        return UIGraphicsImageRenderer(size: size, format: format).image { _ in img.draw(in: CGRect(origin: .zero, size: size)) }
    }

    func planImage(_ p: PlanRef) -> UIImage? {
        guard let v = visit else { return nil }
        return UIImage(contentsOfFile: v.url.appendingPathComponent(p.file).path)
    }

    /// Emprises des bâtiments OSM retenus à la création du site (en mètres du site), dessinées sur le fond OSM de la visite.
    var siteFootprints: [OsmSelection.Footprint] {
        guard let site = visit?.site, site.osm != nil else { return [] }
        return OsmSelection.footprints(site)
    }

    /// Repère géographique du site (nil quand la visite n'a pas d'origine connue : pas de carte).
    var osmFrame: GeoFrame? {
        guard let o = visit?.site.origin, !(o.lat == 0 && o.lon == 0) else { return nil }
        return GeoFrame(o, exact: true)
    }

    func showOSMBase() { planId = nil; picked = nil; showOSM = true }

    func showPlan(_ id: String?) {
        planId = id
        showOSM = false
        picked = nil
        // Le plan d'un niveau propose son nom comme niveau de la saisie.
        if let p = plans.first(where: { $0.id == id }) { draft.values["niveau"] = p.name }
    }

    func setScale(_ id: String, metresPerPixel: Double) {
        guard let v = visit else { return }
        do { _ = try v.setPlanScale(id, metresPerPixel: metresPerPixel); refresh() } catch { message = error.localizedDescription }
    }

    func renamePlan(_ id: String, _ name: String) {
        try? visit?.renamePlan(id, to: name)
        refresh()
    }

    // MARK: - Export (zip de la visite)

    /// Visite en cours d'export (accueil : la ligne correspondante affiche « Export… »).
    @Published private(set) var exportingId: URL?
    /// Dernier export prêt : « Visite … : 3,2 Mo » (affiché dans l'onglet Export et à l'accueil).
    @Published var exportInfo: String?

    /// Scelle puis compresse le dossier de visite (le journal est en ajout seul : on re-scelle avant chaque export).
    /// Fonctionne pour la visite ouverte comme pour une visite de la liste d'accueil.
    func export(_ v: ReleveVisit) { exportFolder(at: v.url, name: v.name, open: nil) }

    /// Export de la visite ouverte (onglet Export).
    func prepareShare() {
        guard let v = visit else { return }
        exportFolder(at: v.url, name: v.header.name, open: v)
    }

    private func exportFolder(at dir: URL, name: String, open: VisitFolder?) {
        guard !busy else { return }
        busy = true; exportingId = dir; exportInfo = nil
        do { try (open ?? VisitFolder(reopening: dir)).seal() } catch {
            message = "Scellement impossible : \(error.localizedDescription)"; busy = false; exportingId = nil; return
        }
        Task.detached(priority: .userInitiated) {
            var out: URL?
            var err: NSError?
            NSFileCoordinator().coordinate(readingItemAt: dir, options: .forUploading, error: &err) { zipped in
                let dest = FileManager.default.temporaryDirectory.appendingPathComponent("LumiSite_Releve_\(dir.lastPathComponent)_build\(AppVersion.build).zip")
                try? FileManager.default.removeItem(at: dest)
                if (try? FileManager.default.copyItem(at: zipped, to: dest)) != nil { out = dest }
            }
            let result = out
            await MainActor.run {
                self.busy = false; self.exportingId = nil
                if let result {
                    let size = (try? FileManager.default.attributesOfItem(atPath: result.path)[.size] as? Int64) ?? 0
                    self.exportInfo = "Export prêt : \(name) · \(ByteCountFormatter.string(fromByteCount: size, countStyle: .file)) (\(result.lastPathComponent))"
                    self.shareURL = result; self.lastExport = result
                } else { self.message = "Export impossible (espace disque ?)" }
            }
        }
    }
}

/// Position de l'appareil, demandée une fois à la création d'une visite (origine du site ; facultative).
final class OneShotLocation: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var done: ((LatLon?) -> Void)?
    private var finished = false

    func request(_ completion: @escaping (LatLon?) -> Void) {
        done = completion
        if UITestMode.on { DispatchQueue.main.async { self.finish(LatLon(lat: UITestMode.fixedLat, lon: UITestMode.fixedLon)) }; return }
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyBest
        if manager.authorizationStatus == .notDetermined { manager.requestWhenInUseAuthorization() }
        manager.requestLocation()
        DispatchQueue.main.asyncAfter(deadline: .now() + 6) { [weak self] in self?.finish(nil) }
    }

    private func finish(_ p: LatLon?) {
        guard !finished else { return }
        finished = true
        done?(p)
        done = nil
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        if let l = locations.last { finish(LatLon(lat: l.coordinate.latitude, lon: l.coordinate.longitude)) }
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) { finish(nil) }
}
