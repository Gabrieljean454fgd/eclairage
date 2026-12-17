import Foundation

// Port de `core/.../osm/OsmApi.kt`, `Overpass.kt` (même comportement, mêmes seuils). Fonctions pures : le réseau est injecté.

public enum Bboxes {
    public static func fromCorners(_ a: LatLon, _ b: LatLon) -> BBox {
        BBox(south: min(a.lat, b.lat), west: min(a.lon, b.lon), north: max(a.lat, b.lat), east: max(a.lon, b.lon))
    }
    public static func areaDeg2(_ b: BBox) -> Double { abs(b.north - b.south) * abs(b.east - b.west) }
    public static func center(_ b: BBox) -> LatLon { LatLon(lat: (b.south + b.north) / 2, lon: (b.west + b.east) / 2) }

    /// Même centre, chaque côté multiplié par `factor`.
    public static func scaled(_ b: BBox, _ factor: Double) -> BBox {
        let c = center(b), h = (b.north - b.south) / 2 * factor, w = (b.east - b.west) / 2 * factor
        return BBox(south: c.lat - h, west: c.lon - w, north: c.lat + h, east: c.lon + w)
    }

    public static func quadrants(_ b: BBox) -> [BBox] {
        let c = center(b)
        return [BBox(south: b.south, west: b.west, north: c.lat, east: c.lon), BBox(south: b.south, west: c.lon, north: c.lat, east: b.east),
                BBox(south: c.lat, west: b.west, north: b.north, east: c.lon), BBox(south: c.lat, west: c.lon, north: b.north, east: b.east)]
    }

    /// Ordre de l'API : ouest, sud, est, nord.
    public static func apiParam(_ b: BBox) -> String {
        String(format: "%.7f,%.7f,%.7f,%.7f", b.west, b.south, b.east, b.north)
    }

    /// Rectangle de demi-côté `radiusM` autour de `c`.
    public static func around(_ c: LatLon, radiusM: Double) -> BBox {
        let dLat = radiusM / 111_320.0, dLon = radiusM / (111_320.0 * cos(c.lat * .pi / 180))
        return BBox(south: c.lat - dLat, west: c.lon - dLon, north: c.lat + dLat, east: c.lon + dLon)
    }
}

public enum OsmGuard {
    public static let maxAreaDeg2 = 0.01
    public static let tooManyNodes = "You requested too many nodes (limit is 50000). Either request a smaller area, or use planet.osm"
    public static let maxCalls = 16
    public static let maxDepth = 2

    public static func areaOk(_ b: BBox) -> Bool { Bboxes.areaDeg2(b) <= maxAreaDeg2 }

    public enum Failure { case tooManyNodes, bboxTooLarge, rateLimited, other }

    public static func classify(_ code: Int, _ body: String) -> Failure {
        if code == 400 && body.range(of: "too many nodes", options: .caseInsensitive) != nil { return .tooManyNodes }
        if code == 400 && body.range(of: "maximum bbox size", options: .caseInsensitive) != nil { return .bboxTooLarge }
        if code == 429 || code == 509 { return .rateLimited }
        return .other
    }
}

public struct OsmHttpError: Error {
    public let code: Int
    public let body: String
    public init(code: Int, body: String) { self.code = code; self.body = body }
    public var failure: OsmGuard.Failure { OsmGuard.classify(code, body) }
}

public struct CallCapReached: Error { public let calls: Int }

public struct OsmNode { public var id: Int64; public var pos: LatLon; public var tags: [String: String] }
public struct OsmWay { public var id: Int64; public var nodes: [Int64]; public var tags: [String: String] }
public struct OsmMember { public var type: String; public var ref: Int64; public var role: String }
public struct OsmRelation { public var id: Int64; public var members: [OsmMember]; public var tags: [String: String] }

/// Éléments d'un `map.json`, avec l'ordre du document (le résultat est donc stable d'un lancement à l'autre).
public struct OsmElements {
    public var nodes: [Int64: OsmNode] = [:]
    public var ways: [Int64: OsmWay] = [:]
    public var relations: [Int64: OsmRelation] = [:]
    public var nodeOrder: [Int64] = [], wayOrder: [Int64] = [], relationOrder: [Int64] = []
    public static let empty = OsmElements()
    public init() {}
    public var size: Int { nodes.count + ways.count + relations.count }

    /// Union dédoublonnée par type + id (les résultats de sous-zones se recouvrent sur leurs bords).
    public static func + (a: OsmElements, b: OsmElements) -> OsmElements {
        var r = a
        for id in b.nodeOrder where r.nodes[id] == nil { r.nodeOrder.append(id) }
        for id in b.wayOrder where r.ways[id] == nil { r.wayOrder.append(id) }
        for id in b.relationOrder where r.relations[id] == nil { r.relationOrder.append(id) }
        r.nodes.merge(b.nodes) { _, n in n }; r.ways.merge(b.ways) { _, n in n }; r.relations.merge(b.relations) { _, n in n }
        return r
    }
}

public enum OsmMapParser {
    public static let excludedRelations: Set<String> = ["route", "superroute", "route_master", "boundary", "public_transport"]

    private static func tags(_ o: [String: Any]) -> [String: String] {
        var t: [String: String] = [:]
        for (k, v) in (o["tags"] as? [String: Any]) ?? [:] { t[k] = (v as? String) ?? "\(v)" }
        return t
    }

    private static func int64(_ v: Any?) -> Int64? { (v as? NSNumber)?.int64Value }

    public static func parse(_ text: String) -> OsmElements {
        var out = OsmElements()
        guard let root = (try? JSONSerialization.jsonObject(with: Data(text.utf8))) as? [String: Any],
              let elements = root["elements"] as? [[String: Any]] else { return out }
        for o in elements {
            guard let id = int64(o["id"]) else { continue }
            switch o["type"] as? String {
            case "node":
                guard let lat = (o["lat"] as? NSNumber)?.doubleValue, let lon = (o["lon"] as? NSNumber)?.doubleValue else { continue }
                if out.nodes[id] == nil { out.nodeOrder.append(id) }
                out.nodes[id] = OsmNode(id: id, pos: LatLon(lat: lat, lon: lon), tags: tags(o))
            case "way":
                if out.ways[id] == nil { out.wayOrder.append(id) }
                out.ways[id] = OsmWay(id: id, nodes: ((o["nodes"] as? [Any]) ?? []).compactMap(int64), tags: tags(o))
            case "relation":
                let members = ((o["members"] as? [[String: Any]]) ?? []).compactMap { m -> OsmMember? in
                    guard let t = m["type"] as? String, let r = int64(m["ref"]) else { return nil }
                    return OsmMember(type: t, ref: r, role: m["role"] as? String ?? "")
                }
                if out.relations[id] == nil { out.relationOrder.append(id) }
                out.relations[id] = OsmRelation(id: id, members: members, tags: tags(o))
            default: break
            }
        }
        return out
    }

    /// Filtre local : building, building:part, indoor, highway=street_lamp, entrance, man_made, power.
    public static func isUseful(_ t: [String: String]) -> Bool {
        t["building"] != nil || t["building:part"] != nil || t["indoor"] != nil || t["highway"] == "street_lamp" ||
            t["entrance"] != nil || t["man_made"] != nil || t["power"] != nil
    }

    public static func category(_ t: [String: String]) -> String {
        if t["building"] != nil || t["building:part"] != nil { return "building" }
        if t["highway"] == "street_lamp" || t["man_made"] == "street_lamp" { return "street_lamp" }
        if t["entrance"] != nil { return "entrance" }
        if t["indoor"] != nil { return "indoor" }
        if t["power"] != nil { return "power" }
        if t["man_made"] != nil { return "man_made" }
        return "other"
    }

    /// Joint bout à bout les morceaux de chemins en anneaux fermés ; les restes ouverts sont abandonnés.
    public static func assembleRings(_ pieces: [[Int64]]) -> [[Int64]] {
        var todo = pieces.filter { $0.count >= 2 }
        var rings: [[Int64]] = []
        while !todo.isEmpty {
            var cur = todo.removeFirst()
            var progress = true
            while cur.first != cur.last && progress {
                progress = false
                if let i = todo.firstIndex(where: { $0.first == cur.last || $0.last == cur.last || $0.first == cur.first || $0.last == cur.first }) {
                    let p = todo.remove(at: i)
                    if p.first == cur.last { cur += p.dropFirst() }
                    else if p.last == cur.last { cur += p.reversed().dropFirst() }
                    else if p.last == cur.first { cur = p + cur.dropFirst() }
                    else { cur = p.reversed() + cur.dropFirst() }
                    progress = true
                }
            }
            if cur.count >= 4 && cur.first == cur.last { rings.append(cur) }
        }
        return rings
    }

    private static func ringArea(_ r: [LatLon]) -> Double {
        var s = 0.0
        for i in 0..<max(0, r.count - 1) { s += r[i].lon * r[i + 1].lat - r[i + 1].lon * r[i].lat }
        return abs(s) / 2
    }

    /// Géométries des éléments filtrés ; les multipolygones gardent leurs anneaux intérieurs (cours).
    public static func features(_ el: OsmElements) -> [OsmFeature] {
        func coords(_ ids: [Int64]) -> [LatLon]? {
            let pts = ids.compactMap { el.nodes[$0]?.pos }
            return pts.count == ids.count ? pts : nil
        }
        var out: [OsmFeature] = []
        for id in el.nodeOrder { if let n = el.nodes[id], !n.tags.isEmpty, isUseful(n.tags) { out.append(OsmFeature(osmType: "node", osmId: n.id, tags: n.tags, geometry: [n.pos], category: category(n.tags))) } }
        for id in el.wayOrder {
            if let w = el.ways[id], isUseful(w.tags), let g = coords(w.nodes) { out.append(OsmFeature(osmType: "way", osmId: w.id, tags: w.tags, geometry: g, category: category(w.tags))) }
        }
        for id in el.relationOrder {
            guard let r = el.relations[id], !excludedRelations.contains(r.tags["type"] ?? ""), ["multipolygon", "building"].contains(r.tags["type"] ?? ""), isUseful(r.tags) else { continue }
            func rings(_ role: (String) -> Bool) -> [[LatLon]] {
                assembleRings(r.members.filter { $0.type == "way" && role($0.role) }.compactMap { el.ways[$0.ref]?.nodes }).compactMap(coords)
            }
            let outers = rings { $0 == "outer" || $0.isEmpty }.sorted { ringArea($0) > ringArea($1) }
            guard let first = outers.first else { continue }
            out.append(OsmFeature(osmType: "relation", osmId: r.id, tags: r.tags, geometry: first, category: category(r.tags),
                                  holes: rings { $0 == "inner" }, outers: Array(outers.dropFirst())))
        }
        return out
    }
}

/// Récupération avec garde de densité : sur « too many nodes », découpe en quadrants (récursion et nombre d'appels bornés), fusion par type + id.
public final class SplitFetcher {
    private let fetch: (BBox) async throws -> String
    public let maxCalls: Int, maxDepth: Int
    private let onCall: (Int) -> Void
    public private(set) var calls = 0
    public private(set) var responses: [(BBox, String)] = []
    public private(set) var missing: [BBox] = []

    public init(maxCalls: Int = OsmGuard.maxCalls, maxDepth: Int = OsmGuard.maxDepth, onCall: @escaping (Int) -> Void = { _ in },
                fetch: @escaping (BBox) async throws -> String) {
        self.fetch = fetch; self.maxCalls = maxCalls; self.maxDepth = maxDepth; self.onCall = onCall
    }

    public func fetchSplit(_ b: BBox) async throws -> OsmElements {
        var acc = OsmElements.empty
        for q in Bboxes.quadrants(b) { acc = acc + (try await one(q, 1)) }
        return acc
    }

    private func one(_ b: BBox, _ depth: Int) async throws -> OsmElements {
        if calls >= maxCalls { throw CallCapReached(calls: calls) }
        calls += 1
        onCall(calls)
        do {
            let body = try await fetch(b)
            responses.append((b, body))
            return OsmMapParser.parse(body)
        } catch let e as OsmHttpError {
            guard e.failure == .tooManyNodes else { throw e }
            if depth >= maxDepth { missing.append(b); return .empty }
            var acc = OsmElements.empty
            for q in Bboxes.quadrants(b) { acc = acc + (try await one(q, depth + 1)) }
            return acc
        }
    }
}

public enum Overpass {
    public static let mirrors = ["https://overpass-api.de/api/interpreter", "https://overpass.kumi.systems/api/interpreter",
                                 "https://overpass.private.coffee/api/interpreter"]
    public static let timeoutS = 25
    public static let maxElements = 500
    public static let backoffMs: [UInt64] = [1_000, 2_000, 4_000]

    public static func query(_ b: BBox, maxElements: Int = maxElements, timeoutS: Int = timeoutS) -> String {
        let bb = String(format: "%.7f,%.7f,%.7f,%.7f", b.south, b.west, b.north, b.east)
        return """
        [out:json][timeout:\(timeoutS)];
        (
          way["building"](\(bb));
          relation["building"](\(bb));
          way["building:part"](\(bb));
          way["indoor"](\(bb));
          node["highway"="street_lamp"](\(bb));
          node["man_made"="street_lamp"](\(bb));
          node["entrance"](\(bb));
        );
        out geom tags \(maxElements);
        """
    }

    /// L'échec de l'API OSM doit-il basculer sur Overpass ? (réseau, 429, 509, 5xx)
    public static func shouldFallback(_ e: Error) -> Bool {
        if let h = e as? OsmHttpError { return h.failure == .rateLimited || h.code >= 500 }
        if e is CallCapReached { return false }
        return true
    }

    /// Élément `out geom` → objet (relations : premier anneau extérieur seulement, signalé).
    public static func features(_ body: String) -> (features: [OsmFeature], count: Int) {
        guard let root = (try? JSONSerialization.jsonObject(with: Data(body.utf8))) as? [String: Any],
              let els = root["elements"] as? [[String: Any]] else { return ([], 0) }
        func pts(_ a: Any?) -> [LatLon] {
            ((a as? [[String: Any]]) ?? []).compactMap { g in
                guard let la = (g["lat"] as? NSNumber)?.doubleValue, let lo = (g["lon"] as? NSNumber)?.doubleValue else { return nil }
                return LatLon(lat: la, lon: lo)
            }
        }
        let out = els.compactMap { o -> OsmFeature? in
            guard let type = o["type"] as? String, let id = (o["id"] as? NSNumber)?.int64Value else { return nil }
            var tags: [String: String] = [:]
            for (k, v) in (o["tags"] as? [String: Any]) ?? [:] { tags[k] = (v as? String) ?? "\(v)" }
            var geom: [LatLon] = []
            switch type {
            case "node": if let la = (o["lat"] as? NSNumber)?.doubleValue, let lo = (o["lon"] as? NSNumber)?.doubleValue { geom = [LatLon(lat: la, lon: lo)] }
            case "way": geom = pts(o["geometry"])
            case "relation":
                if let m = ((o["members"] as? [[String: Any]]) ?? []).first(where: { ($0["role"] as? String) == "outer" }) { geom = pts(m["geometry"]) }
            default: return nil
            }
            var t2 = tags
            if type == "relation" { t2["lumisite:geometry_note"] = "first outer ring only" }
            return OsmFeature(osmType: type, osmId: id, tags: t2, geometry: geom, category: OsmMapParser.category(tags))
        }
        return (out, els.count)
    }
}

/// Miroirs Overpass dans l'ordre, `attempts` essais chacun, attente 1 s, 2 s puis 4 s entre essais (réseau et attente injectés).
public final class MirrorFetcher {
    private let poster: (String, String) async throws -> String
    private let mirrors: [String]
    private let attempts: Int
    private let backoffMs: [UInt64]
    private let sleep: (UInt64) async -> Void
    public private(set) var tried: [String] = []

    public init(mirrors: [String] = Overpass.mirrors, attempts: Int = 2, backoffMs: [UInt64] = Overpass.backoffMs,
                sleep: @escaping (UInt64) async -> Void = { try? await Task.sleep(nanoseconds: $0 * 1_000_000) },
                poster: @escaping (String, String) async throws -> String) {
        precondition(mirrors.allSatisfy { $0.hasPrefix("https://") }, "Miroirs Overpass : https:// obligatoire")
        self.poster = poster; self.mirrors = mirrors; self.attempts = attempts; self.backoffMs = backoffMs; self.sleep = sleep
    }

    public func fetch(_ form: String) async throws -> (mirror: String, body: String) {
        var last: Error?
        var waitIdx = 0
        for m in mirrors {
            for _ in 0..<attempts {
                if !tried.isEmpty { await sleep(backoffMs[min(waitIdx, backoffMs.count - 1)]); waitIdx += 1 }
                tried.append(m)
                do { return (m, try await poster(m, form)) } catch { last = error }
            }
        }
        throw MirrorsUnavailable(mirrors: mirrors.count, tries: tried.count, last: last)
    }
}

public struct MirrorsUnavailable: Error { public let mirrors: Int; public let tries: Int; public let last: Error? }
