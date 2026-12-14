import LumiSiteCore
import SwiftUI

/// Accueil (même structure qu'Android) : titre, version, trois boutons « Nouveau relevé / Réglages / Sync », état de la synchro,
/// puis la liste des relevés avec « ⇪ Exporter » sur chaque ligne (l'export est visible dès l'accueil).
struct AccueilView: View {
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var nav: AppNav
    @EnvironmentObject var sync: NearbySlave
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
                        .buttonStyle(.bordered).accessibilityIdentifier("accueil_reglages")
                    Button { nav.screen = .synchro } label: { Text("Sync").lineLimit(1) }
                        .buttonStyle(.bordered).accessibilityIdentifier("accueil_synchro")
                }
                .buttonBorderShape(.capsule).controlSize(.large)
                if sync.active {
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
                    .buttonStyle(.bordered).disabled(store.busy).accessibilityIdentifier("accueil_site_exporter")
                Spacer()
                Button(role: .destructive) { toDelete = v } label: { Text("🗑") }.buttonStyle(.bordered).accessibilityLabel("Supprimer")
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
    @EnvironmentObject var store: ReleveStore
    @EnvironmentObject var nav: AppNav
    @Environment(\.horizontalSizeClass) private var sizeClass
    @State private var name = ""
    @State private var nameTouched = false
    @State private var query = ""
    @State private var results: [GeoPlace] = []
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
        Task { if let c = await Nominatim.city(lat: p.lat, lon: p.lon), !nameTouched { name = c } }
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
            let r = await Nominatim.search(query)
            searching = false
            if let r { results = r; hint = r.isEmpty ? "Aucun résultat : précisez l'adresse ou saisissez les coordonnées." : nil }
            else { hint = "Recherche impossible (réseau ?) : saisissez les coordonnées ou touchez la carte." }
        }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Button("← Retour") { nav.screen = .accueil }.buttonStyle(.bordered).buttonBorderShape(.capsule)
                        .accessibilityIdentifier("nouveau_site_retour")
                    Text("Nouveau site").font(.title2)
                }
                SiteMap(ref: $ref, origin: $origin, rect: $rect, drawing: drawing, focusTick: focusTick, wideView: wide) { p in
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
                    Button(searching ? "…" : "Rechercher") { search() }.buttonStyle(.bordered).buttonBorderShape(.capsule)
                        .accessibilityIdentifier("nouveau_site_rechercher")
                }
                ForEach(results) { r in
                    Button { setOrigin(CLCoord.make(r.lat, r.lon), "ADDRESS_SEARCH", city: r.city); results = [] } label: {
                        Text(r.label).font(.footnote).multilineTextAlignment(.leading).frame(maxWidth: .infinity, alignment: .leading).padding(6)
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
                    .buttonStyle(.bordered).buttonBorderShape(.capsule).accessibilityIdentifier("nouveau_site_utiliser_ces_coordonnees")
                    Button("Ma position") {
                        let loc = OneShotLocation(); location = loc
                        loc.request { p in if let p { setOrigin(p, "DEVICE_GNSS") } else { hint = "Position de l'appareil indisponible." } }
                    }
                    .buttonStyle(.bordered).buttonBorderShape(.capsule).accessibilityIdentifier("nouveau_site_ma_position")
                }
                if let o = origin {
                    Text(String(format: "Origine : %.7f, %.7f (%@)", o.lat, o.lon, originSource)).font(.footnote)
                        .accessibilityIdentifier("nouveau_site_origine")
                } else {
                    Text("Il manque l'origine du site : recherchez une adresse, saisissez latitude et longitude puis « Utiliser ces coordonnées », ou touchez la carte.")
                        .font(.footnote).foregroundColor(.red).accessibilityIdentifier("nouveau_site_manque")
                }

                Text("2. Rectangle du site (facultatif)").font(.subheadline.weight(.semibold))
                HStack {
                    Button { drawing.toggle() } label: { Text(drawing ? "Tracer rectangle : actif" : "Tracer rectangle") }
                        .buttonStyle(.bordered).tint(drawing ? Color.pink : Color.accentColor).buttonBorderShape(.capsule)
                        .accessibilityIdentifier("nouveau_site_tracer_le_rectangle")
                    TextField("Demi-côté (m)", text: $halfSide).keyboardType(.numberPad).textFieldStyle(.roundedBorder).frame(width: 110)
                    Button("Autour de l'origine") {
                        rect = around(min(500, max(10, Double(halfSide) ?? 80)))
                    }
                    .buttonStyle(.bordered).buttonBorderShape(.capsule).disabled(origin == nil)
                    .accessibilityIdentifier("nouveau_site_autour_de_l_origine")
                }
                if drawing {
                    Text("Glissez un doigt pour tracer un rectangle ; touchez ensuite un coin ou un côté pour l'étirer, l'intérieur pour le déplacer. Désactivez le tracé pour déplacer la carte.")
                        .font(.caption).accessibilityIdentifier("nouveau_site_aide_rectangle")
                }
                if let b = rect {
                    HStack {
                        Text("Rectangle : environ \(sizeText(b))").font(.footnote).accessibilityIdentifier("nouveau_site_rectangles")
                        Button("Supprimer") { rect = nil }.buttonStyle(.bordered).buttonBorderShape(.capsule)
                            .accessibilityIdentifier("nouveau_site_supprimer_rectangle")
                    }
                }
                Text("Les contours OSM du rectangle ne sont pas encore récupérés sur Apple : le site est créé « sans contours OSM ».")
                    .font(.caption).foregroundStyle(.secondary)

                HStack {
                    Button("Créer le site sans contours OSM") {
                        guard let o = origin else { return }
                        store.createVisit(siteName: name, visitName: "", origin: o, originSource: originSource, zone: rect)
                        nav.screen = .accueil
                    }
                    .buttonStyle(.borderedProminent).buttonBorderShape(.capsule).controlSize(.large)
                    .disabled(origin == nil || name.trimmingCharacters(in: .whitespaces).isEmpty)
                    .accessibilityIdentifier("nouveau_site_creer")
                    Button("Annuler") { nav.screen = .accueil }.buttonStyle(.bordered).buttonBorderShape(.capsule).controlSize(.large)
                        .accessibilityIdentifier("nouveau_site_annuler")
                }
            }
            .padding(16).frame(maxWidth: 760, alignment: .leading).frame(maxWidth: .infinity)
        }
        .onAppear {
            guard origin == nil, !UITestMode.on else { return }
            // Centre la carte sur la position de l'appareil si elle est connue (sans choisir l'origine à sa place).
            let loc = OneShotLocation(); location = loc
            loc.request { p in if let p, origin == nil { ref = p; wide = false; focusTick += 1 } }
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
                    Button("← Accueil") { nav.screen = .accueil }.buttonStyle(.bordered).buttonBorderShape(.capsule)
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
                Button("Captation et capteurs…") { nav.showCapteur = true }.buttonStyle(.bordered).buttonBorderShape(.capsule)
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
                    Button("← Retour") { nav.screen = .accueil }.buttonStyle(.bordered).buttonBorderShape(.capsule)
                        .accessibilityIdentifier("synchro_retour")
                    Text("Sync").font(.title2)
                }
                SyncPanel()
            }
            .padding(16).frame(maxWidth: 720, alignment: .leading).frame(maxWidth: .infinity)
        }
    }
}
