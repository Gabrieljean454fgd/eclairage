import LumiSiteCore
import SwiftUI
import UIKit

/// Repère local d'un site : mètres est / nord autour d'une origine (latitude, longitude), tirés de la projection Web Mercator
/// (échelle corrigée par cos(latitude de l'origine)). Les tuiles OSM, la carte de création et les objets posés partagent ce repère.
struct GeoFrame {
    static let R = 6378137.0
    let origin: LatLon
    fileprivate let mx0: Double, my0: Double, k: Double

    init(_ o: LatLon) {
        origin = o
        mx0 = Self.R * o.lon * .pi / 180
        my0 = Self.R * log(tan(.pi / 4 + o.lat * .pi / 360))
        k = cos(o.lat * .pi / 180)
    }

    func enu(_ p: LatLon) -> (e: Double, n: Double) {
        ((Self.R * p.lon * .pi / 180 - mx0) * k, (Self.R * log(tan(.pi / 4 + p.lat * .pi / 360)) - my0) * k)
    }

    func latLon(e: Double, n: Double) -> LatLon {
        let mx = mx0 + e / k, my = my0 + n / k
        return LatLon(lat: (2 * atan(exp(my / Self.R)) - .pi / 2) * 180 / .pi, lon: mx / Self.R * 180 / .pi)
    }

    /// Mètres Web Mercator d'un point du repère.
    fileprivate func merc(e: Double, n: Double) -> (x: Double, y: Double) { (mx0 + e / k, my0 + n / k) }
    fileprivate func fromMerc(x: Double, y: Double) -> (e: Double, n: Double) { ((x - mx0) * k, (y - my0) * k) }
    /// Niveau de zoom des tuiles dont la taille à l'écran est proche de 256 points (au plus 19 : au-delà, la tuile est agrandie).
    func zoom(forScale pointsPerMetre: Double) -> Int {
        let z = log2(2 * Double.pi * Self.R * k * pointsPerMetre / 256)
        return min(19, max(2, Int(z.rounded())))
    }
}

/// Tuiles OpenStreetMap (https://tile.openstreetmap.org). Respect de la politique d'usage : User-Agent propre à l'application,
/// cache disque (les tuiles déjà vues ne sont pas redemandées), peu de requêtes simultanées, attribution « © OpenStreetMap contributors »
/// affichée par les écrans qui montrent la carte.
@MainActor
final class OSMTiles: ObservableObject {
    static let shared = OSMTiles()
    /// Incrémenté à chaque tuile reçue : les vues qui l'observent se redessinent.
    @Published private(set) var tick = 0
    private let memory = NSCache<NSString, UIImage>()
    private var inflight = Set<String>()
    private var failedAt: [String: Date] = [:]
    private let session: URLSession
    static let userAgent = "LumiSite-iOS/\(AppVersion.marketing) (releve d'eclairage; https://github.com/Gabrieljean454fgd/eclairage)"

    private init() {
        let c = URLSessionConfiguration.default
        let dir = FileManager.default.urls(for: .cachesDirectory, in: .userDomainMask)[0].appendingPathComponent("osm-tiles", isDirectory: true)
        c.urlCache = URLCache(memoryCapacity: 20 << 20, diskCapacity: 300 << 20, directory: dir)
        c.requestCachePolicy = .returnCacheDataElseLoad
        c.httpMaximumConnectionsPerHost = 4  // HTTP/2 : les requêtes se multiplexent sur une connexion
        c.timeoutIntervalForRequest = 15
        session = URLSession(configuration: c)
        memory.countLimit = 300
    }

    /// Échecs par tuile : nombre d'essais et date du dernier ; `gaveUp` = erreur 4xx (hors 429), on n'insiste plus.
    private var attempts: [String: Int] = [:]
    private var gaveUp = Set<String>()

    private func image(_ z: Int, _ x: Int, _ y: Int) -> UIImage? {
        let key = "\(z)/\(x)/\(y)"
        if let i = memory.object(forKey: key as NSString) { return i }
        if inflight.count >= 8 || inflight.contains(key) || gaveUp.contains(key) { return nil }
        // Reprise espacée (3 s, 6 s, 12 s … 60 s) : hors ligne, on ne martèle pas le serveur.
        if let f = failedAt[key], Date().timeIntervalSince(f) < Self.backoff(attempts[key] ?? 1) { return nil }
        inflight.insert(key)
        Task { [self] in
            var r = URLRequest(url: URL(string: "https://tile.openstreetmap.org/\(key).png")!)
            r.setValue(Self.userAgent, forHTTPHeaderField: "User-Agent")
            var status = 0
            if let (d, resp) = try? await session.data(for: r) {
                status = (resp as? HTTPURLResponse)?.statusCode ?? 0
                if status == 200, let img = UIImage(data: d) {
                    memory.setObject(img, forKey: key as NSString)
                    attempts[key] = nil; failedAt[key] = nil
                    tick += 1
                    inflight.remove(key)
                    return
                }
            }
            failedAt[key] = Date()
            let n = (attempts[key] ?? 0) + 1
            attempts[key] = n
            if (400..<500).contains(status), status != 429 { gaveUp.insert(key) }
            else if n < 6 { Task { [self] in try? await Task.sleep(nanoseconds: UInt64(Self.backoff(n) * 1_000_000_000)); tick += 1 } }
            inflight.remove(key)
        }
        return nil
    }

    private static func backoff(_ n: Int) -> Double { min(60, 3 * pow(2, Double(max(0, n - 1)))) }

    /// En attendant la tuile (z, x, y) : la tuile d'un niveau plus grossier déjà en mémoire (sans requête de plus), recadrée.
    private func parentImage(_ z: Int, _ x: Int, _ y: Int) -> (UIImage, CGRect)? {
        var k = 1
        while k <= 3, z - k >= 0 {
            let pz = z - k, px = x >> k, py = y >> k
            if let img = memory.object(forKey: "\(pz)/\(px)/\(py)" as NSString) {
                let n = CGFloat(1 << k), sw = img.size.width / n, sh = img.size.height / n
                let sx = CGFloat(x - (px << k)) * sw, sy = CGFloat(y - (py << k)) * sh
                return (img, CGRect(x: sx, y: sy, width: sw, height: sh))
            }
            k += 1
        }
        return nil
    }

    /// Dessine les tuiles qui couvrent la vue. `toWorld` : point de l'écran → (est, nord) ; `toScreen` : l'inverse.
    func draw(_ ctx: inout GraphicsContext, size: CGSize, frame f: GeoFrame, scale: Double,
              toWorld: (CGPoint) -> Enu, toScreen: (Double, Double) -> CGPoint) {
        let z = f.zoom(forScale: scale)
        let n = Double(1 << z), world = 2 * Double.pi * GeoFrame.R
        let a = toWorld(.zero), b = toWorld(CGPoint(x: size.width, y: size.height))
        let ma = f.merc(e: a.e, n: a.n), mb = f.merc(e: b.e, n: b.n)
        func tx(_ m: Double) -> Int { Int(((m + world / 2) / world * n).rounded(.down)) }
        func ty(_ m: Double) -> Int { Int(((world / 2 - m) / world * n).rounded(.down)) }
        let x0 = max(0, tx(min(ma.x, mb.x))), x1 = min(Int(n) - 1, tx(max(ma.x, mb.x)))
        let y0 = max(0, ty(max(ma.y, mb.y))), y1 = min(Int(n) - 1, ty(min(ma.y, mb.y)))
        guard x1 >= x0, y1 >= y0, (x1 - x0 + 1) * (y1 - y0 + 1) <= 80 else { return }
        for x in x0...x1 {
            for y in y0...y1 {
                let tl = f.fromMerc(x: Double(x) / n * world - world / 2, y: world / 2 - Double(y) / n * world)
                let p = toScreen(tl.e, tl.n)
                let side = CGFloat(world / n * f.k * scale)
                let rect = CGRect(x: p.x, y: p.y, width: side + 0.5, height: side + 0.5)
                if let img = image(z, x, y) { ctx.draw(Image(uiImage: img), in: rect) }
                else if let (img, crop) = parentImage(z, x, y), let cg = img.cgImage?.cropping(to: CGRect(x: crop.minX * img.scale, y: crop.minY * img.scale, width: crop.width * img.scale, height: crop.height * img.scale)) {
                    ctx.draw(Image(decorative: cg, scale: 1), in: rect)
                }
                else { ctx.fill(Path(rect), with: .color(Color(white: 0.9))) }
            }
        }
    }
}

/// Lieu trouvé par Nominatim.
struct GeoPlace: Identifiable {
    let id = UUID()
    let label: String
    let lat: Double
    let lon: Double
    let city: String?
}

/// Recherche d'adresse et nom de ville (Nominatim d'OpenStreetMap) : User-Agent propre, une requête à la fois, au plus une par seconde,
/// jamais d'envoi à chaque frappe (la recherche part sur « Rechercher »).
@MainActor
enum Nominatim {
    private static var last = Date.distantPast
    private static var cache: [String: [GeoPlace]] = [:]

    private static func get(_ url: URL) async -> Any? {
        let wait = 1.1 - Date().timeIntervalSince(last)
        if wait > 0 { try? await Task.sleep(nanoseconds: UInt64(wait * 1_000_000_000)) }
        last = Date()
        var r = URLRequest(url: url, timeoutInterval: 15)
        r.setValue(OSMTiles.userAgent, forHTTPHeaderField: "User-Agent")
        r.setValue("fr", forHTTPHeaderField: "Accept-Language")
        guard let (d, resp) = try? await URLSession.shared.data(for: r), (resp as? HTTPURLResponse)?.statusCode == 200 else { return nil }
        return try? JSONSerialization.jsonObject(with: d)
    }

    private static func city(_ address: [String: Any]?) -> String? {
        guard let a = address else { return nil }
        for k in ["city", "town", "village", "municipality", "hamlet", "suburb", "county"] { if let v = a[k] as? String, !v.isEmpty { return v } }
        return nil
    }

    /// nil = service injoignable (à dire à l'utilisateur) ; [] = aucun résultat.
    static func search(_ q: String) async -> [GeoPlace]? {
        let query = q.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !query.isEmpty else { return [] }
        if let c = cache[query.lowercased()] { return c }
        var u = URLComponents(string: "https://nominatim.openstreetmap.org/search")!
        u.queryItems = [.init(name: "q", value: query), .init(name: "format", value: "jsonv2"), .init(name: "addressdetails", value: "1"),
                        .init(name: "limit", value: "5")]
        guard let arr = await get(u.url!) as? [[String: Any]] else { return nil }
        let out = arr.compactMap { d -> GeoPlace? in
            guard let name = d["display_name"] as? String, let la = (d["lat"] as? String).flatMap(Double.init), let lo = (d["lon"] as? String).flatMap(Double.init) else { return nil }
            return GeoPlace(label: name, lat: la, lon: lo, city: city(d["address"] as? [String: Any]))
        }
        cache[query.lowercased()] = out
        return out
    }

    /// Nom de la ville au point donné (géocodage inverse), nil si indisponible.
    static func city(lat: Double, lon: Double) async -> String? {
        var u = URLComponents(string: "https://nominatim.openstreetmap.org/reverse")!
        u.queryItems = [.init(name: "lat", value: String(lat)), .init(name: "lon", value: String(lon)), .init(name: "format", value: "jsonv2"),
                        .init(name: "zoom", value: "14"), .init(name: "addressdetails", value: "1")]
        guard let d = await get(u.url!) as? [String: Any] else { return nil }
        return city(d["address"] as? [String: Any])
    }
}
