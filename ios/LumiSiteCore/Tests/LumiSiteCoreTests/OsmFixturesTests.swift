import XCTest
@testable import LumiSiteCore

/// Mêmes réponses figées et mêmes résultats attendus que `OsmFixturesTest.kt` (cœur Android) : `fixtures/osm/`.
final class OsmFixturesTests: XCTestCase {
    private static let dir: URL = {
        var u = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { u.deleteLastPathComponent() }
        return u.appendingPathComponent("fixtures/osm")
    }()
    private func text(_ n: String) throws -> String { try String(contentsOf: Self.dir.appendingPathComponent(n), encoding: .utf8) }
    private func expected() throws -> [String: Any] {
        try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(try text("expected.json").utf8)) as? [String: Any])
    }

    func testPlanTangentLocalIdentiqueAAndroid() throws {
        let e = try expected()
        let o = e["origin"] as! [String: Double]
        let ltp = LocalTangentPlane(origin: LatLon(lat: o["lat"]!, lon: o["lon"]!))
        for p in e["enu"] as! [[String: Double]] {
            let r = ltp.toEnu(LatLon(lat: p["lat"]!, lon: p["lon"]!))
            XCTAssertEqual(r.e, p["e"]!, accuracy: 1e-6)
            XCTAssertEqual(r.n, p["n"]!, accuracy: 1e-6)
            let back = ltp.toLatLon(r)
            XCTAssertEqual(back.lat, p["lat"]!, accuracy: 1e-10)
            XCTAssertEqual(back.lon, p["lon"]!, accuracy: 1e-10)
        }
    }

    func testCourtyardEtSite() throws {
        let e = try expected()
        let c = OsmMapParser.features(OsmMapParser.parse(try text("map_courtyard.json")))
        let ce = e["courtyard"] as! [String: Any]
        XCTAssertEqual(Set(c.map(\.ref)), Set(ce["refs"] as! [String]))
        let r = try XCTUnwrap(c.first { $0.ref == "relation/200" })
        let r200 = ce["relation200"] as! [String: Any]
        XCTAssertEqual(r.geometry.count, r200["geometry"] as! Int)
        XCTAssertEqual(r.holes.count, r200["holes"] as! Int)
        XCTAssertEqual(r.holes[0].first, LatLon(lat: 0.4, lon: 0.4))

        let s = OsmMapParser.features(OsmMapParser.parse(try text("map_site.json")))
        let se = e["site"] as! [String: Any]
        XCTAssertEqual(Set(s.map(\.ref)), Set(se["refs"] as! [String]))
        for (ref, cat) in se["categories"] as! [String: String] { XCTAssertEqual(s.first { $0.ref == ref }?.category, cat) }
        let rr = se["rect"] as! [String: Double]
        let rect = BBox(south: rr["south"]!, west: rr["west"]!, north: rr["north"]!, east: rr["east"]!)
        XCTAssertEqual(OsmSelection.buildingsIn(rect, s), se["buildingsInRect"] as! [String])
        XCTAssertEqual(Set(OsmSelection.buildingsIn([rect, BBox(south: 43, west: 1, north: 44, east: 2)], s)), Set(se["buildingsInAll"] as! [String]))
    }

    func testGeocodageEtOverpass() throws {
        let e = try expected()
        let ign = Geocoding.parseIgn(try text("ign_search.json"))
        let ie = e["ign"] as! [String: Any]
        XCTAssertEqual(ign.count, ie["count"] as! Int)
        XCTAssertEqual(ign[0].source, ie["source"] as! String)
        XCTAssertEqual(ign[0].siteName, ie["siteName"] as! String)
        XCTAssertEqual(ign[0].lat, ie["lat"] as! Double)
        XCTAssertEqual(Geocoding.parseIgn(try text("ign_empty.json")), [])
        XCTAssertEqual(Geocoding.parseNominatim(try text("nominatim_search.json"))[0].ref, (e["nominatim"] as! [String: Any])["ref"] as? String)
        let rev = try XCTUnwrap(Geocoding.parseNominatimReverse(try text("nominatim_reverse.json")))
        let re = e["reverse"] as! [String: String]
        XCTAssertEqual(rev.name, re["name"]); XCTAssertEqual(rev.siteName, re["siteName"])

        let ov = Overpass.features(try text("overpass_geom.json"))
        let oe = e["overpass"] as! [String: Any]
        XCTAssertEqual(ov.count, oe["count"] as! Int)
        XCTAssertEqual(ov.features.map(\.ref), oe["refs"] as! [String])
        let rel = try XCTUnwrap(ov.features.first { $0.ref == "relation/30" })
        XCTAssertEqual(rel.tags["lumisite:geometry_note"], oe["relation30Note"] as? String)
        XCTAssertEqual(rel.geometry.count, oe["relation30Points"] as! Int)
    }

    /// site.json relu tel qu'Android l'écrit (clés facultatives absentes) puis réécrit sans perte.
    func testSiteAvecOsmRoundTrip() throws {
        let feats = OsmMapParser.features(OsmMapParser.parse(try text("map_site.json")))
        let snap = OsmSnapshot(source: "API OSM v0.6 (OpenStreetMap)", endpoint: "https://api.openstreetmap.org/api/0.6/map.json", query: "bbox",
                               retrievedUtcMs: 1_700_000_000_000, bbox: BBox(south: 43.6, west: 1.44, north: 43.61, east: 1.45), features: feats)
        let site = Site(id: "s1", name: "Site fictif", origin: LatLon(lat: 43.6045, lon: 1.444), originSource: "COORDINATES", createdUtcMs: 1,
                        osm: snap, selectedBuildingOsmRefs: ["way/10"])
        let data = try JSONEncoder().encode(site)
        let back = try JSONDecoder().decode(Site.self, from: data)
        XCTAssertEqual(back.osm, snap)
        XCTAssertEqual(back.selectedBuildingOsmRef, "way/10")
        XCTAssertEqual(OsmSelection.footprints(back).count, 1)
        // Android peut omettre holes, outers, license… : lecture tolérante.
        let minimal = #"{"osmType":"way","osmId":10,"geometry":[{"lat":1,"lon":2}],"category":"building"}"#
        XCTAssertEqual(try JSONDecoder().decode(OsmFeature.self, from: Data(minimal.utf8)).holes, [])
    }
}
