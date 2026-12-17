import Foundation

/// Objet OSM retenu (bâtiment, lampadaire, entrée…) : mêmes champs que `OsmFeature` du cœur Android.
public struct OsmFeature: Codable, Equatable {
    public var osmType: String
    public var osmId: Int64
    public var tags: [String: String]
    public var geometry: [LatLon]
    public var category: String
    public var holes: [[LatLon]]
    public var outers: [[LatLon]]

    public init(osmType: String, osmId: Int64, tags: [String: String], geometry: [LatLon], category: String,
                holes: [[LatLon]] = [], outers: [[LatLon]] = []) {
        self.osmType = osmType; self.osmId = osmId; self.tags = tags; self.geometry = geometry; self.category = category
        self.holes = holes; self.outers = outers
    }

    public var ref: String { "\(osmType)/\(osmId)" }

    // Android n'écrit pas toujours holes / outers : lecture tolérante.
    enum CodingKeys: String, CodingKey { case osmType, osmId, tags, geometry, category, holes, outers }
    public init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        osmType = try c.decode(String.self, forKey: .osmType)
        osmId = try c.decode(Int64.self, forKey: .osmId)
        tags = try c.decodeIfPresent([String: String].self, forKey: .tags) ?? [:]
        geometry = try c.decodeIfPresent([LatLon].self, forKey: .geometry) ?? []
        category = try c.decodeIfPresent(String.self, forKey: .category) ?? "other"
        holes = try c.decodeIfPresent([[LatLon]].self, forKey: .holes) ?? []
        outers = try c.decodeIfPresent([[LatLon]].self, forKey: .outers) ?? []
    }
}

/// Instantané OSM gardé dans `site.json` (mêmes champs que `OsmSnapshot`).
public struct OsmSnapshot: Codable, Equatable {
    public var source: String
    public var endpoint: String
    public var query: String
    public var retrievedUtcMs: Int64
    public var license: String
    public var attribution: String
    public var bbox: BBox
    public var crs: String
    public var features: [OsmFeature]
    public var rawResponse: String?

    public init(source: String, endpoint: String, query: String, retrievedUtcMs: Int64, bbox: BBox, features: [OsmFeature]) {
        self.source = source; self.endpoint = endpoint; self.query = query; self.retrievedUtcMs = retrievedUtcMs
        license = "ODbL 1.0"; attribution = "© OpenStreetMap contributors"; self.bbox = bbox; crs = "EPSG:4326"
        self.features = features; rawResponse = nil
    }

    enum CodingKeys: String, CodingKey { case source, endpoint, query, retrievedUtcMs, license, attribution, bbox, crs, features, rawResponse }
    public init(from d: Decoder) throws {
        let c = try d.container(keyedBy: CodingKeys.self)
        source = try c.decode(String.self, forKey: .source)
        endpoint = try c.decode(String.self, forKey: .endpoint)
        query = try c.decode(String.self, forKey: .query)
        retrievedUtcMs = try c.decode(Int64.self, forKey: .retrievedUtcMs)
        license = try c.decodeIfPresent(String.self, forKey: .license) ?? "ODbL 1.0"
        attribution = try c.decodeIfPresent(String.self, forKey: .attribution) ?? "© OpenStreetMap contributors"
        bbox = try c.decode(BBox.self, forKey: .bbox)
        crs = try c.decodeIfPresent(String.self, forKey: .crs) ?? "EPSG:4326"
        features = try c.decodeIfPresent([OsmFeature].self, forKey: .features) ?? []
        rawResponse = try c.decodeIfPresent(String.self, forKey: .rawResponse)
    }
}
