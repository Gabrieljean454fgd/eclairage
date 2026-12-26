import LumiSiteCore
import SwiftUI

/// Accueil (même structure qu'Android) : titre, version, trois boutons « Nouveau relevé / Réglages / Sync », état de la synchro,
/// puis la liste des relevés avec « ⇪ Exporter » sur chaque ligne (l'export est visible dès l'accueil).
struct AccueilView: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var nav: AppNav
    @EnvironmentObject var sync: NearbySlave
    @EnvironmentObject var master: NearbyMaster
    @State private var toDelete: ReleveVisit?

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                Text("LumiSite : diagnostic éclairage").font(.title2)
                Text("Version \(AppVersion.text)").font(.caption).accessibilityIdentifier("accueil_version")
                Text("Toutes les données restent sur l'appareil jusqu'à l'export.").font(.caption)
                HStack(spacing: 8) {
                    Button { nav.screen = .nouveauSite } label: { Text("Nouveau relevé").lineLimit(1) }
                        .buttonStyle(.borderedProminent).accessibilityIdentifier("accueil_nouveau_releve")
                    Button { nav.screen = .reglages } label: { Text("Réglages").lineLimit(1) }
                        .buttonStyle(OutlinedStyle()).accessibilityIdentifier("accueil_reglages")
                    Button { nav.screen = .synchro } label: { Text("Sync").lineLimit(1) }
                        .buttonStyle(OutlinedStyle()).accessibilityIdentifier("accueil_synchro")
                }
                .buttonBorderShape(.capsule).controlSize(.large)
                if master.active {
                    Text("Sync maître active · " + master.summary.text)
                        .font(.caption).accessibilityIdentifier("accueil_synchro_maitre_active")
                } else if sync.active {
                    Text("Sync esclave active · " + (sync.masterName ?? "recherche du maître"))
                        .font(.caption).accessibilityIdentifier("accueil_synchro_active")
                }
                if let info = store.exportInfo { Text(info).font(.caption).foregroundStyle(.tint).accessibilityIdentifier("accueil_export_info") }
                if let e = store.catalogError { Text(e).foregroundColor(.red) }
                Text("Relevés").font(.headline).padding(.top, 6)
                if store.visits.isEmpty {
                    Text("Aucun relevé. Touchez « Nouveau relevé » pour créer un site, puis poser des objets sur son plan.")
                        .font(.footnote).accessibilityIdentifier("accueil_vide")
                }
                ForEach(store.visits) { v in visitCard(v) }
                Text("Catalogue \(store.catalog?.version ?? "—") · \(store.catalog?.items.count ?? 0) types")
                    .font(.caption.monospaced()).foregroundStyle(.secondary).padding(.top, 8)
            }
            .padding(16)
            .frame(maxWidth: 720, alignment: .leading)
            .frame(maxWidth: .infinity)
        }
        .onAppear { store.refreshVisits() }
        .confirmationDialog("Supprimer ce relevé de l'appareil ?", isPresented: Binding(get: { toDelete != nil }, set: { if !$0 { toDelete = nil } }),
                            titleVisibility: .visible) {
            Button("Supprimer le relevé", role: .destructive) { if let v = toDelete { store.deleteVisit(v) }; toDelete = nil }
            Button("Annuler", role: .cancel) { toDelete = nil }
        } message: { Text("Les photos et le journal sont effacés ; exportez-le d'abord si besoin. Action irréversible.") }
    }

    private func visitCard(_ v: ReleveVisit) -> some View {
        let exporting = store.exportingId == v.url
        return VStack(alignment: .leading, spacing: 6) {
            Button { store.open(v) } label: {
                VStack(alignment: .leading, spacing: 2) {
                    Text(v.siteName.isEmpty ? v.name : v.siteName).font(.headline).foregroundColor(.primary)
                    Text("\(v.name) · \(v.dateText)").font(.footnote).foregroundStyle(.secondary)
                }
                .frame(maxWidth: .infinity, alignment: .leading)
            }
            .buttonStyle(.plain).accessibilityIdentifier("accueil_releve_ouvrir")
            HStack {
                Button { store.open(v) } label: { Text("Ouvrir") }.buttonStyle(.borderedProminent)
                Button { store.export(v) } label: { Text(exporting ? "Export…" : "⇪ Exporter") }
                    .buttonStyle(OutlinedStyle()).disabled(store.busy).accessibilityIdentifier("accueil_site_exporter")
                Spacer()
                Button(role: .destructive) { toDelete = v } label: { Text("🗑") }.buttonStyle(OutlinedStyle()).accessibilityLabel("Supprimer")
            }
            .buttonBorderShape(.capsule)
            if exporting { ProgressView().frame(maxWidth: .infinity, alignment: .leading) }
        }
        .padding(12)
        .background(RoundedRectangle(cornerRadius: 12).fill(Color.secondary.opacity(0.12)))
    }
}

/// Nouveau site (même ordre qu'Android) : carte OSM, nom repris de la ville, recherche d'adresse ou coordonnées, rectangle du site.
struct NouveauSiteView: View {
    /// Source de l'origine en clair (la valeur brute reste celle enregistrée dans le site, comme sur Android).
    static func sourceLabel(_ s: String) -> String {
        switch s {
        case "ADDRESS_SEARCH": return "recherche d'adresse"
        case "COORDINATES": return "coordonnées saisies"
        case "DEVICE_GNSS": return "position de l'appareil"
        case "MAP_TAP": return "point touché sur la carte"
        case "BBOX_CENTER": return "centre du rectangle"
        default: return s
        }
    }
    @EnvironmentObject var theme: ThemeModel
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var nav: AppNav
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var name = ""
    @State private var nameTouched = false
    @State private var query = ""
    @State private var results: [Geocoding.Place] = []
    @State private var nearPos: LatLon?
    @State private var searching = false
    @State private var hint: String?
    @State private var latText = ""
    @State private var lonText = ""
    @State private var ref = LatLon(lat: 46.6, lon: 2.4)
    @State private var wide = true
    @State private var focusTick = 0
    @State private var origin: LatLon?
    @State private var originSource = ""
    @State private var rect: BBox?
    @State private var drawing = false
    @State private var halfSide = "80"
    @State private var location = OneShotLocation()
    // Contours OSM du rectangle (récupérés tout seuls, comme sur Android) et bâtiments retenus.
    @State private var osm: OsmSnapshot?
    @State private var selected: [String] = []
    @State private var osmState: String?
    @State private var osmStatus: String?
    @State private var osmBusy = false
    @State private var osmFailure: OsmGuard.Failure?
    @State private var tooLarge = false

    private var nameBinding: Binding<String> {
        Binding(get: { name }, set: { name = $0; nameTouched = true })
    }

    private func setOrigin(_ p: LatLon, _ source: String, city: String? = nil) {
        origin = p; originSource = source
        ref = p; wide = false; focusTick += 1
        latText = String(format: "%.7f", p.lat); lonText = String(format: "%.7f", p.lon)
        hint = nil
        guard !nameTouched else { return }
        if let c = city { name = c; return }
        Task { if let c = await OsmClient.reverse(p)?.siteName, !nameTouched { name = c } }
    }

    private func sizeText(_ b: BBox) -> String {
        let f = GeoFrame(LatLon(lat: (b.south + b.north) / 2, lon: (b.west + b.east) / 2))
        let a = f.enu(LatLon(lat: b.south, lon: b.west)), c = f.enu(LatLon(lat: b.north, lon: b.east))
        return String(format: "%.0f × %.0f m", abs(c.e - a.e), abs(c.n - a.n))
    }

    private func around(_ half: Double) -> BBox? {
        guard let o = origin else { return nil }
        let f = GeoFrame(o)
        let sw = f.latLon(e: -half, n: -half), ne = f.latLon(e: half, n: half)
        return BBox(south: sw.lat, west: sw.lon, north: ne.lat, east: ne.lon)
    }

    private func search() {
        guard !searching else { return }
        searching = true; results = []; hint = nil
        Task {
            let r = await OsmClient.search(query, near: nearPos)
            searching = false
            if let r { results = r; hint = r.isEmpty ? "Aucun résultat : précisez l'adresse ou saisissez les coordonnées." : nil }
            else { hint = "Recherche impossible (réseau ?) : saisissez les coordonnées ou touchez la carte." }
        }
    }

    /// Contours OSM du rectangle : API OSM v0.6, Overpass en secours ; le site reste créable sans contours.
    private func fetchOsm(split: Bool) async {
        guard let b = rect else { return }
        guard OsmGuard.areaOk(b) else {
            tooLarge = true; osmState = "ERROR"
            osmStatus = String(format: "Rectangle trop grand (%.4f degré carré, maximum %.2f) : réduisez-le.", Bboxes.areaDeg2(b), OsmGuard.maxAreaDeg2)
            return
        }
        osmBusy = true; osmFailure = nil; osmState = "LOADING"
        osmStatus = split ? "Découpage en sous-zones (au plus \(OsmGuard.maxCalls) appels)…" : "Requête API OSM…"
        let now = Clock.utcMs()
        func show(_ f: OsmClient.Fetched, via: String) {
            guard rect == b else { return }
            osm = f.snapshot; osmState = "OK"
            selected = OsmSelection.buildingsIn(b, f.snapshot.features)
            var t = "\(via) : \(f.snapshot.features.count) objets en \(f.calls) appel(s)."
            if f.capped { t += " Plafond de \(Overpass.maxElements) éléments atteint : contours incomplets, réduisez le rectangle." }
            if !f.missing.isEmpty { t += " Résultat PARTIEL : \(f.missing.count) sous-zone(s) encore trop dense(s) non récupérée(s)." }
            t += " Les contours OSM peuvent être absents ou imprécis."
            t += selected.isEmpty ? " Aucun bâtiment dans le rectangle : touchez un bâtiment pour l'ajouter (facultatif)."
                : " \(selected.count) bâtiment(s) sélectionné(s) par le rectangle : touchez un bâtiment pour l'ajouter ou le retirer, ou créez le site."
            osmStatus = t
        }
        do {
            show(split ? try await OsmClient.fetchMapSplit(b, now: now, onCall: { n in osmStatus = "Découpage : appel \(n) / \(OsmGuard.maxCalls)…" })
                       : try await OsmClient.fetchMap(b, now: now), via: "API OSM")
        } catch {
            if Overpass.shouldFallback(error) {
                osmStatus = "API OSM indisponible : bascule sur Overpass…"
                do { show(try await OsmClient.fetchOverpass(b, now: now, onCall: { n in osmStatus = "Overpass : essai \(n)…" }), via: "Overpass (secours)") }
                catch { osmStatus = "Contours indisponibles : le site est utilisable sans contours." }
            } else if let h = error as? OsmHttpError {
                osmFailure = h.failure
                switch h.failure {
                case .tooManyNodes: osmStatus = split ? "Zone encore trop dense après découpage : réduisez le rectangle."
                    : "Zone trop dense pour l'API OSM (plus de 50 000 nœuds). Réduisez le rectangle, ou découpez-le et fusionnez les résultats."
                case .bboxTooLarge: osmStatus = "L'API OSM refuse ce rectangle (taille maximale dépassée) : réduisez-le."
                default: osmStatus = "API OSM : erreur HTTP \(h.code). Le site est utilisable sans contours."
                }
            } else if let c = error as? CallCapReached {
                osmStatus = "Plafond de \(c.calls) appels atteint : réduisez le rectangle. Le site est utilisable sans contours."
            } else { osmStatus = "Contours indisponibles : le site est utilisable sans contours." }
        }
        osmBusy = false
        if osmState == "LOADING" { osmState = "ERROR" }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("← Retour") { nav.screen = .accueil }.buttonStyle(OutlinedStyle())
                        .accessibilityIdentifier("nouveau_site_retour")
                    Text("Nouveau site").font(.title2)
                }
                SiteMap(ref: $ref, origin: $origin, rect: $rect, drawing: drawing, focusTick: focusTick, wideView: wide,
                        features: osm?.features ?? [], selectedRefs: selected, onToggle: { selected = OsmSelection.toggle(selected, $0) }) { p in
                    setOrigin(p, "MAP_TAP")
                }
                .frame(height: sizeClass == .regular ? 440 : 300)
                .clipShape(RoundedRectangle(cornerRadius: 8))
                TextField("Nom du site *", text: nameBinding).textFieldStyle(.roundedBorder)
                    .accessibilityIdentifier("nouveau_site_nom_du_site")
                if name.trimmingCharacters(in: .whitespaces).isEmpty { Text("Nom de projet requis").font(.caption).foregroundColor(.red) }

                Text("1. Rechercher une adresse, saisir des coordonnées ou toucher la carte").font(.subheadline.weight(.semibold))
                HStack {
                    TextField("Adresse / lieu", text: $query).textFieldStyle(.roundedBorder).submitLabel(.search)
                        .onSubmit { search() }.accessibilityIdentifier("nouveau_site_adresse_lieu")
                    Button(searching ? "…" : "Rechercher") { search() }.buttonStyle(OutlinedStyle())
                        .accessibilityIdentifier("nouveau_site_rechercher")
                }
                ForEach(results) { r in
                    Button { setOrigin(CLCoord.make(r.lat, r.lon), "ADDRESS_SEARCH", city: r.siteName); results = [] } label: {
                        Text(r.name).font(.footnote).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading).padding(6)
                    }
                    .buttonStyle(.plain).accessibilityIdentifier("nouveau_site_resultat")
                }
                if let h = hint { Text(h).font(.caption).accessibilityIdentifier("nouveau_site_indice") }
                HStack {
                    TextField("Latitude (WGS84)", text: $latText).keyboardType(.numbersAndPunctuation).textFieldStyle(.roundedBorder)
                        .accessibilityIdentifier("nouveau_site_latitude_wgs84")
                    TextField("Longitude", text: $lonText).keyboardType(.numbersAndPunctuation).textFieldStyle(.roundedBorder)
                        .accessibilityIdentifier("nouveau_site_longitude")
                }
                HStack {
                    Button("Utiliser ces coordonnées") {
                        let la = Double(latText.replacingOccurrences(of: ",", with: ".")), lo = Double(lonText.replacingOccurrences(of: ",", with: "."))
                        if let la, let lo, abs(la) <= 90, abs(lo) <= 180 { setOrigin(LatLon(lat: la, lon: lo), "COORDINATES") }
                        else { hint = "Coordonnées invalides (latitude −90 à 90, longitude −180 à 180)." }
                    }
                    .buttonStyle(OutlinedStyle()).accessibilityIdentifier("nouveau_site_utiliser_ces_coordonnees")
                    Button("Ma position") {
                        let loc = OneShotLocation(); location = loc
                        loc.request { p in if let p { setOrigin(p, "DEVICE_GNSS") } else { hint = "Position de l'appareil indisponible." } }
                    }
                    .buttonStyle(OutlinedStyle()).accessibilityIdentifier("nouveau_site_ma_position")
                }
                if let o = origin {
                    Text(String(format: "Origine : %.7f, %.7f (%@)", o.lat, o.lon, Self.sourceLabel(originSource))).font(.footnote)
                        .accessibilityIdentifier("nouveau_site_origine")
                } else {
                    Text("Il manque l'origine du site : recherchez une adresse, saisissez latitude et longitude puis « Utiliser ces coordonnées », ou touchez la carte.")
                        .font(.footnote).foregroundColor(.red).accessibilityIdentifier("nouveau_site_manque")
                }

                Text("2. Rectangle du site (facultatif)").font(.subheadline.weight(.semibold))
                HStack {
                    Button { drawing.toggle() } label: { Text(drawing ? "Tracer rectangle : actif" : "Tracer rectangle") }
                        .buttonStyle(OutlinedStyle(color: drawing ? Color.pink : nil))
                        .accessibilityIdentifier("nouveau_site_tracer_le_rectangle")
                    TextField("Demi-côté (m)", text: $halfSide).keyboardType(.numberPad).textFieldStyle(.roundedBorder).frame(width: 110)
                    Button("Autour de l'origine") {
                        rect = around(min(500, max(10, Double(halfSide) ?? 80)))
                    }
                    .buttonStyle(OutlinedStyle()).disabled(origin == nil)
                    .accessibilityIdentifier("nouveau_site_autour_de_l_origine")
                }
                if drawing {
                    Text("Glissez un doigt pour tracer un rectangle ; touchez ensuite un coin ou un côté pour l'étirer, l'intérieur pour le déplacer. Désactivez le tracé pour déplacer la carte.")
                        .font(.caption).accessibilityIdentifier("nouveau_site_aide_rectangle")
                }
                if let b = rect {
                    HStack {
                        Text("Rectangle : environ \(sizeText(b))").font(.footnote).accessibilityIdentifier("nouveau_site_rectangles")
                        Button("Supprimer") { rect = nil }.buttonStyle(OutlinedStyle())
                            .accessibilityIdentifier("nouveau_site_supprimer_rectangle")
                    }
                }
                Divider()
                Text("3. (Optionnel) Contours OSM du rectangle (API OSM v0.6)").font(.subheadline.weight(.semibold))
                HStack {
                    if tooLarge || osmFailure == .tooManyNodes || osmFailure == .bboxTooLarge {
                        Button("Réduire") { rect = rect.map { Bboxes.scaled($0, 0.5) }; osmStatus = "Rectangle réduit de moitié (côtés)." }
                            .buttonStyle(OutlinedStyle()).disabled(osmBusy).accessibilityIdentifier("nouveau_site_reduire")
                    }
                    if osmFailure == .tooManyNodes {
                        Button("Découper et fusionner") { Task { await fetchOsm(split: true) } }
                            .buttonStyle(OutlinedStyle()).disabled(osmBusy).accessibilityIdentifier("nouveau_site_decouper_et_fusionner")
                    }
                }
                if !selected.isEmpty {
                    Text("Bâtiment(s) sélectionné(s) : \(selected.joined(separator: ", "))").font(.caption)
                        .accessibilityIdentifier("nouveau_site_batiments_selectionnes")
                }
                if let t = osmStatus { Text(t).font(.caption).foregroundColor(theme.accent).accessibilityIdentifier("nouveau_site_osm_statut") }
                if let st = osmState {
                    let (txt, col): (String, Color) = {
                        switch st {
                        case "LOADING": return ("Récupération des données OSM…", Color(red: 0.9, green: 0.32, blue: 0))
                        case "OK": return ("Données OSM récupérées : \(osm?.features.count ?? 0) objets", Color(red: 0.18, green: 0.49, blue: 0.2))
                        default: return ("Données OSM non récupérées : « Créer sans contours OSM » reste possible.", Color(red: 0.78, green: 0.16, blue: 0.16))
                        }
                    }()
                    Text(txt).font(.subheadline).foregroundColor(.white).padding(8).frame(maxWidth: .infinity, alignment: .leading)
                        .background(col, in: RoundedRectangle(cornerRadius: 6)).accessibilityIdentifier("nouveau_site_osm_etat")
                }

                HStack {
                    Button(osm == nil ? "Créer le site sans contours OSM" : "Créer le site") {
                        guard let o = origin else { return }
                        store.createVisit(siteName: name, visitName: "", origin: o, originSource: originSource, zone: rect, osm: osm, selectedBuildings: selected)
                        nav.screen = .accueil
                    }
                    .buttonStyle(.borderedProminent).buttonBorderShape(.capsule).controlSize(.large)
                    .disabled(origin == nil || name.trimmingCharacters(in: .whitespaces).isEmpty)
                    .accessibilityIdentifier("nouveau_site_creer")
                    Button("Annuler") { nav.screen = .accueil }.buttonStyle(OutlinedStyle()).controlSize(.large)
                        .accessibilityIdentifier("nouveau_site_annuler")
                }
            }
            .padding(16).frame(maxWidth: 760, alignment: .leading).frame(maxWidth: .infinity)
        }
        .onAppear {
            guard origin == nil, !UITestMode.on else { return }
            // Centre la carte sur la position de l'appareil si elle est connue (sans choisir l'origine à sa place).
            let loc = OneShotLocation(); location = loc
            loc.request { p in if let p { nearPos = p; if origin == nil { ref = p; wide = false; focusTick += 1 } } }
        }
        // Le rectangle posé (et plus bougé depuis 0,8 s) lance seul la récupération des contours.
        .task(id: rect) {
            osm = nil; selected = []; osmState = nil; osmFailure = nil; tooLarge = false; osmStatus = nil
            guard rect != nil else { return }
            try? await Task.sleep(nanoseconds: 800_000_000)
            if Task.isCancelled { return }
            await fetchOsm(split: false)
        }
    }
}

/// Fabrique de coordonnées (évite d'écrire `LatLon(lat:lon:)` dans une expression longue).
enum CLCoord { static func make(_ la: Double, _ lo: Double) -> LatLon { LatLon(lat: la, lon: lo) } }

/// Réglages : à propos, thème, synchro, stockage, accès à l'écran Capteur.
struct ReglagesView: View {
    @EnvironmentObject var nav: AppNav
    @EnvironmentObject var theme: ThemeModel
    @EnvironmentObject var sync: NearbySlave
    @EnvironmentObject var engine: CaptureEngine
    @EnvironmentObject var store: ReleveStore

    private var freeSpace: String {
        let v = try? URL(fileURLWithPath: NSHomeDirectory()).resourceValues(forKeys: [.volumeAvailableCapacityForImportantUsageKey])
        return ByteCountFormatter.string(fromByteCount: v?.volumeAvailableCapacityForImportantUsage ?? 0, countStyle: .file)
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("← Accueil") { nav.screen = .accueil }.buttonStyle(OutlinedStyle())
                        .accessibilityIdentifier("reglages_retour")
                    Text("Réglages").font(.title2)
                }
                Text("À propos").font(.headline)
                Text("LumiSite \(AppVersion.text)").accessibilityIdentifier("reglages_a_propos_version")
                Text("Appareil : \(engine.deviceId)").font(.footnote)
                Text("Thème").font(.headline).padding(.top, 6)
                Picker("Thème", selection: $theme.mode) {
                    ForEach(ThemeMode.allCases, id: \.self) { m in Text(m.glyph + " " + m.label.replacingOccurrences(of: "Thème : ", with: "")).tag(m) }
                }
                .pickerStyle(.segmented).accessibilityIdentifier("reglages_theme")
                Text("Synchro").font(.headline).padding(.top, 6)
                Toggle("Rejoindre le maître (Nearby)", isOn: Binding(get: { sync.active }, set: { $0 ? sync.start() : sync.stop() }))
                    .accessibilityIdentifier("reglages_synchro")
                Text(sync.active ? sync.stateText : "Synchro arrêtée").font(.footnote)
                Button("Captation et capteurs…") { nav.showCapteur = true }.buttonStyle(OutlinedStyle())
                    .accessibilityIdentifier("reglages_capteur")
                Text("Stockage").font(.headline).padding(.top, 6)
                Text("Les relevés sont dans l'app Fichiers > Sur mon appareil > LumiSite Capteur > LumiSiteReleve.").font(.footnote)
                Text("Espace libre : \(freeSpace)").font(.footnote)
                Text("Catalogue \(store.catalog?.version ?? "—") · \(store.catalog?.items.count ?? 0) types").font(.footnote)
            }
            .padding(16).frame(maxWidth: 720, alignment: .leading).frame(maxWidth: .infinity)
        }
    }
}

/// Sync depuis l'accueil : même contenu que l'onglet Synchro d'un relevé.
struct SyncScreen: View {
    @EnvironmentObject var nav: AppNav
    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("← Retour") { nav.screen = .accueil }.buttonStyle(OutlinedStyle())
                        .accessibilityIdentifier("synchro_retour")
                    Text("Sync").font(.title2)
                }
                SyncPanel()
            }
            .padding(16).frame(maxWidth: 720, alignment: .leading).frame(maxWidth: .infinity)
        }
    }
}
