import Foundation

/// Historique d'adresses (port de `AddressHistory.kt`) : fonctions pures, le stockage est fait par l'appli.
public struct SavedAddress: Codable, Equatable {
    public var text: String
    public var lat: Double?
    public var lon: Double?
    public var lastUsedMs: Int64
    public var uses: Int
    public init(text: String, lat: Double? = nil, lon: Double? = nil, lastUsedMs: Int64 = 0, uses: Int = 1) {
        self.text = text; self.lat = lat; self.lon = lon; self.lastUsedMs = lastUsedMs; self.uses = uses
    }
}

public enum AddressHistory {
    public static let maxEntries = 200

    /// Minuscules, sans accents ni ponctuation, espaces simples.
    public static func normalize(_ s: String) -> String {
        let f = s.folding(options: [.diacriticInsensitive], locale: nil).lowercased()
        var out = "", lastSpace = true
        for ch in f.unicodeScalars {
            if (ch.value >= 97 && ch.value <= 122) || (ch.value >= 48 && ch.value <= 57) { out.unicodeScalars.append(ch); lastSpace = false }
            else if !lastSpace { out += " "; lastSpace = true }
        }
        return out.trimmingCharacters(in: .whitespaces)
    }

    public static func record(_ list: [SavedAddress], text: String, lat: Double?, lon: Double?, nowMs: Int64) -> [SavedAddress] {
        let key = normalize(text)
        if key.isEmpty { return list }
        let old = list.first { normalize($0.text) == key }
        let entry = SavedAddress(text: text.trimmingCharacters(in: .whitespacesAndNewlines), lat: lat ?? old?.lat, lon: lon ?? old?.lon,
                                 lastUsedMs: nowMs, uses: (old?.uses ?? 0) + 1)
        let merged = [entry] + list.filter { normalize($0.text) != key }
        return Array(merged.sorted { $0.lastUsedMs > $1.lastUsedMs }.prefix(maxEntries))
    }

    public static func suggest(_ list: [SavedAddress], typed: String, nearLat: Double? = nil, nearLon: Double? = nil, limit: Int = 5) -> [SavedAddress] {
        let words = normalize(typed).split(separator: " ").map(String.init)
        let hits = list.filter { a in
            let aw = normalize(a.text).split(separator: " ").map(String.init)
            return words.isEmpty || words.allSatisfy { w in aw.contains { $0.hasPrefix(w) } }
        }
        func bucket(_ a: SavedAddress) -> Int64 {
            guard let la = nearLat, let lo = nearLon, let al = a.lat, let ao = a.lon else { return Int64.max }
            return Int64(distanceM(la, lo, al, ao) / 500)
        }
        // Tri stable : tranche de distance puis récence.
        let sorted = hits.enumerated().sorted { x, y in
            let bx = bucket(x.element), by = bucket(y.element)
            if bx != by { return bx < by }
            if x.element.lastUsedMs != y.element.lastUsedMs { return x.element.lastUsedMs > y.element.lastUsedMs }
            return x.offset < y.offset
        }.map(\.element)
        return Array(sorted.prefix(limit))
    }

    public static func distanceM(_ lat1: Double, _ lon1: Double, _ lat2: Double, _ lon2: Double) -> Double {
        let r = 6_371_000.0
        let dLat = (lat2 - lat1) * .pi / 180, dLon = (lon2 - lon1) * .pi / 180
        let a = pow(sin(dLat / 2), 2) + cos(lat1 * .pi / 180) * cos(lat2 * .pi / 180) * pow(sin(dLon / 2), 2)
        return 2 * r * asin(a.squareRoot())
    }

    public static func ignProximity(lat: Double, lon: Double) -> String { String(format: "&lat=%.6f&lon=%.6f", lat, lon) }

    public static func nominatimViewbox(lat: Double, lon: Double, boxDeg: Double = 0.1) -> String {
        String(format: "&viewbox=%.6f,%.6f,%.6f,%.6f", lon - boxDeg, lat + boxDeg, lon + boxDeg, lat - boxDeg)
    }
}

/// Géocodage : IGN Géoplateforme d'abord (France), Nominatim ensuite.
public enum Geocoding {
    public struct Place: Equatable {
        public var name: String, lat: Double, lon: Double, source: String
        public var ref: String?, city: String?, locality: String?
        public init(name: String, lat: Double, lon: Double, source: String, ref: String? = nil, city: String? = nil, locality: String? = nil) {
            self.name = name; self.lat = lat; self.lon = lon; self.source = source; self.ref = ref; self.city = city; self.locality = locality
        }
        public var siteName: String {
            var seen = Set<String>(), parts: [String] = []
            for p in [city, locality].compactMap({ $0 }) where !p.trimmingCharacters(in: .whitespaces).isEmpty {
                if seen.insert(AddressHistory.normalize(p)).inserted { parts.append(p) }
            }
            return parts.isEmpty ? name : parts.joined(separator: " – ")
        }
    }

    private static func obj(_ t: String) -> Any? { try? JSONSerialization.jsonObject(with: Data(t.utf8)) }

    public static func parseIgn(_ text: String) -> [Place] {
        guard let root = obj(text) as? [String: Any], let fs = root["features"] as? [[String: Any]] else { return [] }
        return fs.compactMap { f in
            guard let c = (f["geometry"] as? [String: Any])?["coordinates"] as? [NSNumber], c.count >= 2 else { return nil }
            let p = f["properties"] as? [String: Any]
            return Place(name: p?["label"] as? String ?? "?", lat: c[1].doubleValue, lon: c[0].doubleValue, source: "IGN",
                         ref: p?["id"] as? String, city: p?["city"] as? String, locality: p?["district"] as? String)
        }
    }

    public static func parseNominatim(_ text: String) -> [Place] {
        guard let arr = obj(text) as? [[String: Any]] else { return [] }
        return arr.compactMap { o in
            guard let la = (o["lat"] as? String).flatMap(Double.init), let lo = (o["lon"] as? String).flatMap(Double.init) else { return nil }
            var ref: String?
            if let t = o["osm_type"] as? String { ref = "\(t)/\((o["osm_id"] as? NSNumber)?.stringValue ?? "")" }
            return Place(name: o["display_name"] as? String ?? "?", lat: la, lon: lo, source: "NOMINATIM", ref: ref)
        }
    }

    public static func parseNominatimReverse(_ text: String) -> Place? {
        guard let o = obj(text) as? [String: Any], let la = (o["lat"] as? String).flatMap(Double.init), let lo = (o["lon"] as? String).flatMap(Double.init) else { return nil }
        let nm = (o["name"] as? String).flatMap { $0.isEmpty ? nil : $0 } ?? (o["display_name"] as? String)
        guard let name = nm else { return nil }
        let addr = o["address"] as? [String: Any]
        func first(_ keys: [String]) -> String? { keys.compactMap { (addr?[$0] as? String).flatMap { $0.trimmingCharacters(in: .whitespaces).isEmpty ? nil : $0 } }.first }
        return Place(name: name, lat: la, lon: lo, source: "NOMINATIM", city: first(["city", "town", "village", "municipality"]),
                     locality: first(["suburb", "quarter", "neighbourhood"]))
    }

    /// IGN d'abord ; Nominatim seulement si IGN échoue ou ne trouve rien.
    public static func search(ign: () async throws -> String, nominatim: () async throws -> String) async -> [Place]? {
        if let t = try? await ign() { let p = parseIgn(t); if !p.isEmpty { return p } }
        guard let t = try? await nominatim() else { return nil }
        return parseNominatim(t)
    }

    private static let incomplete = try! NSRegularExpression(pattern: #"^\d+[a-z]? (rue|avenue|boulevard|chemin|impasse|place|route|all[eé]e)( (de|des|du|d|la|le|les))?$"#)

    public static func needsStreetName(_ q: String) -> Bool {
        let n = AddressHistory.normalize(q)
        return incomplete.firstMatch(in: n, range: NSRange(n.startIndex..., in: n)) != nil
    }

    public static func prioritizeLocal(_ places: [Place], query: String, nearLat: Double, nearLon: Double) -> [Place] {
        let d = places.map { ($0, AddressHistory.distanceM(nearLat, nearLon, $0.lat, $0.lon)) }
        if needsStreetName(query) { return d.filter { $0.1 <= 30_000 }.sorted { $0.1 < $1.1 }.map(\.0) }
        return d.enumerated().sorted { a, b in
            let fa = a.element.1 > 30_000, fb = b.element.1 > 30_000
            return fa != fb ? !fa : a.offset < b.offset
        }.map(\.element.0)
    }
}
