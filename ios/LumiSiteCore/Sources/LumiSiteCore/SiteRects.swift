import Foundation

/// Port de `SiteRects.kt` : plusieurs rectangles de site, chacun déplaçable, étirable par ses coins et côtés, supprimable.
public enum SiteRects {
    public enum Handle { case move, n, s, e, w, ne, nw, se, sw }
    public struct Hit: Equatable { public var index: Int; public var handle: Handle }

    public static func tolerance(at: LatLon, toleranceM: Double) -> (lat: Double, lon: Double) {
        (toleranceM / 111_320.0, toleranceM / (111_320.0 * max(0.01, cos(at.lat * .pi / 180))))
    }

    public static func contains(_ r: BBox, _ p: LatLon) -> Bool { p.lat >= r.south && p.lat <= r.north && p.lon >= r.west && p.lon <= r.east }

    public static func hit(_ rects: [BBox], _ p: LatLon, tolLat: Double, tolLon: Double, selected: Int?) -> Hit? {
        if let s = selected, rects.indices.contains(s) {
            let r = rects[s]
            let nearN = abs(p.lat - r.north) <= tolLat, nearS = abs(p.lat - r.south) <= tolLat
            let nearE = abs(p.lon - r.east) <= tolLon, nearW = abs(p.lon - r.west) <= tolLon
            let inLat = p.lat >= r.south - tolLat && p.lat <= r.north + tolLat
            let inLon = p.lon >= r.west - tolLon && p.lon <= r.east + tolLon
            var h: Handle?
            if nearN && nearE { h = .ne } else if nearN && nearW { h = .nw }
            else if nearS && nearE { h = .se } else if nearS && nearW { h = .sw }
            else if nearN && inLon { h = .n } else if nearS && inLon { h = .s }
            else if nearE && inLat { h = .e } else if nearW && inLat { h = .w }
            if let h { return Hit(index: s, handle: h) }
        }
        for i in rects.indices.reversed() where contains(rects[i], p) { return Hit(index: i, handle: .move) }
        return nil
    }

    public static func drag(_ r: BBox, _ h: Handle, from: LatLon, to: LatLon) -> BBox {
        let dLat = to.lat - from.lat, dLon = to.lon - from.lon
        var s = r.south, n = r.north, w = r.west, e = r.east
        switch h {
        case .move: s += dLat; n += dLat; w += dLon; e += dLon
        case .n: n += dLat
        case .s: s += dLat
        case .e: e += dLon
        case .w: w += dLon
        case .ne: n += dLat; e += dLon
        case .nw: n += dLat; w += dLon
        case .se: s += dLat; e += dLon
        case .sw: s += dLat; w += dLon
        }
        return BBox(south: min(s, n), west: min(w, e), north: max(s, n), east: max(w, e))
    }

    public static func envelope(_ rects: [BBox]) -> BBox? {
        guard !rects.isEmpty else { return nil }
        return BBox(south: rects.map(\.south).min()!, west: rects.map(\.west).min()!, north: rects.map(\.north).max()!, east: rects.map(\.east).max()!)
    }

    public static func handles(_ r: BBox) -> [LatLon] {
        let mLat = (r.south + r.north) / 2, mLon = (r.west + r.east) / 2
        return [LatLon(lat: r.north, lon: r.west), LatLon(lat: r.north, lon: mLon), LatLon(lat: r.north, lon: r.east), LatLon(lat: mLat, lon: r.east),
                LatLon(lat: r.south, lon: r.east), LatLon(lat: r.south, lon: mLon), LatLon(lat: r.south, lon: r.west), LatLon(lat: mLat, lon: r.west)]
    }
}

/// Port de `OsmSelection.kt` : bâtiments choisis à partir du rectangle, bascule au toucher, emprises en mètres du site.
public enum OsmSelection {
    public struct Footprint { public var outers: [[Enu]]; public var holes: [[Enu]]
        public init(outers: [[Enu]], holes: [[Enu]]) { self.outers = outers; self.holes = holes }
        public func contains(_ p: Enu) -> Bool { outers.contains { inRing($0, p) } && !holes.contains { inRing($0, p) } }
    }

    /// Point dans un anneau (rayon vers l'est), anneau fermé implicitement.
    public static func inRing(_ ring: [Enu], _ p: Enu) -> Bool {
        var inside = false
        var j = ring.count - 1
        for i in ring.indices {
            let a = ring[i], b = ring[j]
            if (a.n > p.n) != (b.n > p.n) && p.e < (b.e - a.e) * (p.n - a.n) / (b.n - a.n) + a.e { inside.toggle() }
            j = i
        }
        return inside
    }

    private static func selectedBuildings(_ site: Site) -> [OsmFeature] {
        var refs = Set(site.selectedBuildingOsmRefs ?? [])
        if let r = site.selectedBuildingOsmRef { refs.insert(r) }
        return (site.osm?.features ?? []).filter { refs.contains($0.ref) }
    }

    public static func footprints(_ site: Site) -> [Footprint] {
        let frame = LocalTangentPlane(origin: site.origin)
        return selectedBuildings(site).compactMap { f in
            let outers = (f.outers.isEmpty ? [f.geometry] : f.outers).filter { $0.count >= 3 }.map { $0.map(frame.toEnu) }
            if outers.isEmpty { return nil }
            return Footprint(outers: outers, holes: f.holes.filter { $0.count >= 3 }.map { $0.map(frame.toEnu) })
        }
    }

    /// Bâtiments dont le centre du contour est dans le rectangle, dans l'ordre des objets.
    public static func buildingsIn(_ rect: BBox, _ features: [OsmFeature]) -> [String] {
        features.filter { f in
            guard f.category == "building", !f.geometry.isEmpty else { return false }
            let lat = f.geometry.map(\.lat).reduce(0, +) / Double(f.geometry.count)
            let lon = f.geometry.map(\.lon).reduce(0, +) / Double(f.geometry.count)
            return lat >= rect.south && lat <= rect.north && lon >= rect.west && lon <= rect.east
        }.map(\.ref)
    }

    public static func buildingsIn(_ rects: [BBox], _ features: [OsmFeature]) -> [String] {
        let s = Set(rects.flatMap { buildingsIn($0, features) })
        var seen = Set<String>()
        return features.map(\.ref).filter { s.contains($0) && seen.insert($0).inserted }
    }

    public static func toggle(_ selected: [String], _ ref: String) -> [String] {
        selected.contains(ref) ? selected.filter { $0 != ref } : selected + [ref]
    }

    public static func workBounds(_ site: Site) -> BBox? {
        let pts = selectedBuildings(site).flatMap { f in (f.outers.isEmpty ? [f.geometry] : f.outers).filter { $0.count >= 3 }.flatMap { $0 } }
        if !pts.isEmpty {
            let b = BBox(south: pts.map(\.lat).min()!, west: pts.map(\.lon).min()!, north: pts.map(\.lat).max()!, east: pts.map(\.lon).max()!)
            if b.south < b.north && b.west < b.east { return b }
        }
        return SiteRects.envelope(site.rects ?? []) ?? site.bbox ?? site.osm?.bbox
    }
}
