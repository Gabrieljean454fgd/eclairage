import Foundation
import LumiSiteCore

/// Services publics OSM / IGN (port de `OsmClient.kt`) : appels seulement sur geste explicite de l'utilisateur, une requête par geste,
/// pas de reprise en boucle ; Nominatim au plus une requête par seconde. En parcours de test (`-uitest`), réponses figées (`UITestStubs`) :
/// la CI n'interroge jamais les services publics.
@MainActor
enum OsmClient {
    static var osmApiBase = "https://api.openstreetmap.org/api/0.6"
    static let ignGeocodeUrl = "https://data.geopf.fr/geocodage/search"
    static let nominatimUrl = "https://nominatim.openstreetmap.org/search"
    private static var lastNominatim = Date.distantPast
    private static let session: URLSession = {
        let c = URLSessionConfiguration.default
        c.timeoutIntervalForRequest = 30
        return URLSession(configuration: c)
    }()

    struct Fetched { var snapshot: OsmSnapshot; var calls: Int; var capped = false; var missing: [BBox] = [] }

    private static func encode(_ s: String) -> String {
        var allowed = CharacterSet.urlQueryAllowed
        allowed.remove(charactersIn: "&+=#")
        return s.addingPercentEncoding(withAllowedCharacters: allowed) ?? s
    }

    private static func send(_ r: URLRequest) async throws -> String {
        var r = r
        r.setValue(OSMTiles.userAgent, forHTTPHeaderField: "User-Agent")
        r.setValue("application/json", forHTTPHeaderField: "Accept")
        let (d, resp) = try await session.data(for: r)
        let code = (resp as? HTTPURLResponse)?.statusCode ?? 0
        guard (200..<300).contains(code) else { throw OsmHttpError(code: code, body: String(decoding: d.prefix(500), as: UTF8.self)) }
        return String(decoding: d, as: UTF8.self)
    }

    static func get(_ url: String) async throws -> String {
        if UITestMode.on { return try UITestStubs.response(for: url) }
        guard let u = URL(string: url) else { throw OsmHttpError(code: 0, body: "URL invalide") }
        return try await send(URLRequest(url: u))
    }

    static func post(_ url: String, form: String) async throws -> String {
        if UITestMode.on { throw OsmHttpError(code: 503, body: "Overpass non simulé") }
        var r = URLRequest(url: URL(string: url)!, timeoutInterval: 30)
        r.httpMethod = "POST"
        r.setValue("application/x-www-form-urlencoded", forHTTPHeaderField: "Content-Type")
        r.httpBody = Data(form.utf8)
        return try await send(r)
    }

    /// Nominatim : au plus une requête par seconde.
    private static func gateNominatim() async {
        let wait = 1.05 - Date().timeIntervalSince(lastNominatim)
        if wait > 0 { try? await Task.sleep(nanoseconds: UInt64(wait * 1_000_000_000)) }
        lastNominatim = Date()
    }

    /// IGN d'abord, Nominatim si IGN échoue ou ne trouve rien. nil = aucun service joignable.
    static func search(_ query: String, near: LatLon?) async -> [Geocoding.Place]? {
        let q = encode(query)
        let ignBias = near.map { AddressHistory.ignProximity(lat: $0.lat, lon: $0.lon) } ?? ""
        let nomBias = near.map { AddressHistory.nominatimViewbox(lat: $0.lat, lon: $0.lon) } ?? ""
        let places = await Geocoding.search(
            ign: { try await get("\(ignGeocodeUrl)?limit=8&q=\(q)\(ignBias)") },
            nominatim: { await gateNominatim(); return try await get("\(nominatimUrl)?format=jsonv2&limit=8&q=\(q)\(nomBias)") })
        guard let near, let places else { return places }
        return Geocoding.prioritizeLocal(places, query: query, nearLat: near.lat, nearLon: near.lon)
    }

    /// Géocodage inverse (IGN puis Nominatim) : nom du lieu pour préremplir le nom du site.
    static func reverse(_ p: LatLon) async -> Geocoding.Place? {
        if let t = try? await get(ignGeocodeUrl.replacingOccurrences(of: "/search", with: "/reverse") + "?limit=1&lat=\(p.lat)&lon=\(p.lon)"),
           let first = Geocoding.parseIgn(t).first { return first }
        await gateNominatim()
        guard let t = try? await get(nominatimUrl.replacingOccurrences(of: "/search", with: "/reverse") + "?format=jsonv2&lat=\(p.lat)&lon=\(p.lon)") else { return nil }
        return Geocoding.parseNominatimReverse(t)
    }

    private static func mapUrl(_ b: BBox) -> String { "\(osmApiBase)/map.json?bbox=\(Bboxes.apiParam(b))" }

    private static func snapshot(_ b: BBox, _ el: OsmElements, calls: Int, now: Int64, query: String) -> Fetched {
        Fetched(snapshot: OsmSnapshot(source: "API OSM v0.6 (OpenStreetMap)", endpoint: "\(osmApiBase)/map.json", query: query, retrievedUtcMs: now,
                                      bbox: b, features: OsmMapParser.features(el)), calls: calls)
    }

    /// Un appel à /map.json. Lève `OsmHttpError` (trop de nœuds, taille, 429/509…) sans reprise.
    static func fetchMap(_ b: BBox, now: Int64) async throws -> Fetched {
        let body = try await get(mapUrl(b))
        return snapshot(b, OsmMapParser.parse(body), calls: 1, now: now, query: "bbox=\(Bboxes.apiParam(b))")
    }

    /// « Découper et fusionner » : quadrants, récursion et nombre d'appels bornés, fusion par type + id.
    static func fetchMapSplit(_ b: BBox, now: Int64, onCall: @escaping (Int) -> Void) async throws -> Fetched {
        let f = SplitFetcher(onCall: onCall) { q in try await get(mapUrl(q)) }
        let el = try await f.fetchSplit(b)
        let partial = f.missing.isEmpty ? "" : ", partiel : \(f.missing.count) sous-zone(s) trop dense(s) non récupérée(s)"
        var r = snapshot(b, el, calls: f.calls, now: now, query: "bbox=\(Bboxes.apiParam(b)) découpé en \(f.responses.count) sous-zones\(partial)")
        r.missing = f.missing
        return r
    }

    /// Secours quand l'API OSM échoue (réseau, 429, 509, 5xx) : miroirs Overpass dans l'ordre, reprises espacées.
    static func fetchOverpass(_ b: BBox, now: Int64, onCall: @escaping (Int) -> Void) async throws -> Fetched {
        let q = Overpass.query(b)
        let mf = MirrorFetcher { url, form in try await post(url, form: form) }
        let form = "data=" + encode(q)
        let (mirror, body) = try await mf.fetch(form)
        onCall(mf.tried.count)
        let (features, count) = Overpass.features(body)
        return Fetched(snapshot: OsmSnapshot(source: "Overpass API (OpenStreetMap)", endpoint: mirror, query: q, retrievedUtcMs: now, bbox: b, features: features),
                       calls: mf.tried.count, capped: count >= Overpass.maxElements)
    }
}
