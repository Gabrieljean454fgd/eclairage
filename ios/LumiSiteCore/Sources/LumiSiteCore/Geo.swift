import Foundation

/// WGS84 et plan tangent local (ENU) : même calcul exact par coordonnées ECEF que `Wgs84` / `LocalTangentPlane` du cœur Android.
public enum Wgs84 {
    public static let a = 6378137.0
    public static let f = 1 / 298.257223563
    public static let e2 = f * (2 - f)

    public struct Ecef { public var x: Double, y: Double, z: Double }

    public static func toEcef(_ p: LatLon, h: Double = 0) -> Ecef {
        let lat = p.lat * .pi / 180, lon = p.lon * .pi / 180
        let n = a / (1 - e2 * sin(lat) * sin(lat)).squareRoot()
        return Ecef(x: (n + h) * cos(lat) * cos(lon), y: (n + h) * cos(lat) * sin(lon), z: (n * (1 - e2) + h) * sin(lat))
    }

    public static func fromEcef(_ e: Ecef) -> LatLon {
        let lon = atan2(e.y, e.x)
        let p = hypot(e.x, e.y)
        var lat = atan2(e.z, p * (1 - e2))
        for _ in 0..<6 {
            let n = a / (1 - e2 * sin(lat) * sin(lat)).squareRoot()
            let h = p / cos(lat) - n
            lat = atan2(e.z, p * (1 - e2 * n / (n + h)))
        }
        return LatLon(lat: lat * 180 / .pi, lon: lon * 180 / .pi)
    }
}

public struct LocalTangentPlane {
    public let origin: LatLon
    private let o: Wgs84.Ecef
    private let sLat: Double, cLat: Double, sLon: Double, cLon: Double

    public init(origin: LatLon) {
        self.origin = origin
        o = Wgs84.toEcef(origin)
        let lat = origin.lat * .pi / 180, lon = origin.lon * .pi / 180
        sLat = sin(lat); cLat = cos(lat); sLon = sin(lon); cLon = cos(lon)
    }

    public func toEnu(_ p: LatLon) -> Enu {
        let e = Wgs84.toEcef(p)
        let dx = e.x - o.x, dy = e.y - o.y, dz = e.z - o.z
        return Enu(e: -sLon * dx + cLon * dy,
                   n: -sLat * cLon * dx - sLat * sLon * dy + cLat * dz,
                   u: cLat * cLon * dx + cLat * sLon * dy + sLat * dz)
    }

    public func toLatLon(_ p: Enu) -> LatLon {
        let dx = -sLon * p.e - sLat * cLon * p.n + cLat * cLon * p.u
        let dy = cLon * p.e - sLat * sLon * p.n + cLat * sLon * p.u
        let dz = cLat * p.n + sLat * p.u
        return Wgs84.fromEcef(Wgs84.Ecef(x: o.x + dx, y: o.y + dy, z: o.z + dz))
    }
}
