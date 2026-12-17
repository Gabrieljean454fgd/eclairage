import XCTest
@testable import LumiSiteCore

/// Reprise des cas de `OsmApiTest.kt`, `SiteRectsTest.kt`, `OverpassTest.kt` (mêmes valeurs).
final class OsmApiTests: XCTestCase {
    private func node(_ id: Int, _ lat: Double, _ lon: Double, _ tags: String = "") -> String {
        #"{"type":"node","id":\#(id),"lat":\#(lat),"lon":\#(lon)\#(tags.isEmpty ? "" : ",\"tags\":{\(tags)}")}"#
    }
    private func doc(_ e: String...) -> String { #"{"version":"0.6","elements":[\#(e.joined(separator: ","))]}"# }
    private let tooMany = OsmHttpError(code: 400, body: OsmGuard.tooManyNodes)

    func testGardes() {
        XCTAssertTrue(OsmGuard.areaOk(BBox(south: 48.85, west: 2.33, north: 48.89, east: 2.38)))
        XCTAssertFalse(OsmGuard.areaOk(BBox(south: 48.8, west: 2.3, north: 48.95, east: 2.45)))
        XCTAssertEqual(Bboxes.apiParam(BBox(south: 48.85, west: 2.33, north: 48.89, east: 2.38)), "2.3300000,48.8500000,2.3800000,48.8900000")
        XCTAssertEqual(OsmGuard.classify(400, OsmGuard.tooManyNodes), .tooManyNodes)
        XCTAssertEqual(OsmGuard.classify(400, "The maximum bbox size is 0.25, and your request was too large."), .bboxTooLarge)
        XCTAssertEqual(OsmGuard.classify(509, ""), .rateLimited)
        XCTAssertEqual(OsmGuard.classify(429, ""), .rateLimited)
        XCTAssertEqual(OsmGuard.classify(500, ""), .other)
    }

    func testFusionSansDoublons() {
        let a = OsmMapParser.parse(doc(node(1, 0, 0), node(2, 0, 1), #"{"type":"way","id":10,"nodes":[1,2],"tags":{"power":"line"}}"#))
        let b = OsmMapParser.parse(doc(node(2, 0, 1), node(3, 1, 1), #"{"type":"way","id":10,"nodes":[1,2],"tags":{"power":"line"}}"#))
        let m = a + b
        XCTAssertEqual(m.nodes.count, 3); XCTAssertEqual(m.ways.count, 1)
        XCTAssertEqual(OsmMapParser.features(m).count, 1)
    }

    func testDecoupeSeulementOuC_estTropDense() async throws {
        let f = SplitFetcher { b in
            if b.north - b.south > 0.3 && b.south == 0 && b.west == 0 { throw OsmHttpError(code: 400, body: OsmGuard.tooManyNodes) }
            return self.doc(self.node(1, 0, 0, #""power":"pole""#), self.node(Int(b.south * 100 + b.west * 10) + 2, b.south, b.west, #""power":"pole""#))
        }
        let el = try await f.fetchSplit(BBox(south: 0, west: 0, north: 1, east: 1))
        XCTAssertEqual(f.calls, 8)
        XCTAssertEqual(f.responses.count, 7)
        XCTAssertNotNil(el.nodes[1])
    }

    func testPlafondEtProfondeur() async throws {
        let capped = SplitFetcher(maxCalls: 5, maxDepth: 10) { _ in throw OsmHttpError(code: 400, body: OsmGuard.tooManyNodes) }
        do { _ = try await capped.fetchSplit(BBox(south: 0, west: 0, north: 1, east: 1)); XCTFail("plafond") } catch is CallCapReached {}
        XCTAssertEqual(capped.calls, 5)

        var seen: [Int] = []
        let f = SplitFetcher(maxCalls: 100, maxDepth: 2, onCall: { seen.append($0) }) { b in
            if b.south == 0 && b.west == 0 { throw OsmHttpError(code: 400, body: OsmGuard.tooManyNodes) }
            return self.doc(self.node(Int(b.south * 100 + b.west * 10) + 2, b.south, b.west, #""power":"pole""#))
        }
        let el = try await f.fetchSplit(BBox(south: 0, west: 0, north: 1, east: 1))
        XCTAssertEqual(f.calls, 8)
        XCTAssertEqual(f.missing, [BBox(south: 0, west: 0, north: 0.25, east: 0.25)])
        XCTAssertEqual(el.nodes.count, 6)
        XCTAssertEqual(seen, Array(1...8))

        let other = SplitFetcher(maxCalls: 100, maxDepth: 2) { _ in throw OsmHttpError(code: 429, body: "") }
        do { _ = try await other.fetchSplit(BBox(south: 0, west: 0, north: 1, east: 1)); XCTFail("429") } catch is OsmHttpError {}
    }

    func testIgnPuisNominatim() async {
        let ign = #"{"type":"FeatureCollection","features":[{"type":"Feature","geometry":{"type":"Point","coordinates":[2.336,48.861]},"properties":{"label":"10 Rue de Rivoli 75004 Paris","id":"75104_8158_00010"}}]}"#
        let nom = #"[{"display_name":"Elsewhere","lat":"1.0","lon":"2.0","osm_type":"node","osm_id":5}]"#
        var called = false
        let r = await Geocoding.search(ign: { ign }, nominatim: { called = true; return nom })
        XCTAssertEqual(r?.first?.source, "IGN"); XCTAssertEqual(r?.first?.lat, 48.861); XCTAssertFalse(called)
        let empty = #"{"type":"FeatureCollection","features":[]}"#
        let r2 = await Geocoding.search(ign: { empty }, nominatim: { nom })
        XCTAssertEqual(r2?.first?.source, "NOMINATIM")
        struct Down: Error {}
        let r3 = await Geocoding.search(ign: { throw Down() }, nominatim: { nom })
        XCTAssertEqual(r3?.first?.source, "NOMINATIM")
    }

    func testAdressesVaguesResterLocales() {
        let toulouse = Geocoding.Place(name: "39 Rue des Saules Toulouse", lat: 43.59, lon: 1.44, source: "IGN", city: "Toulouse", locality: "Saint-Michel")
        let paris = Geocoding.Place(name: "39 Rue Lecourbe Paris", lat: 48.84, lon: 2.3, source: "IGN", city: "Paris")
        XCTAssertEqual(Geocoding.prioritizeLocal([paris, toulouse], query: "39 rue", nearLat: 43.6, nearLon: 1.44), [toulouse])
        XCTAssertEqual(Geocoding.prioritizeLocal([paris], query: "39 rue Lecourbe Paris", nearLat: 43.6, nearLon: 1.44), [paris])
        XCTAssertEqual(toulouse.siteName, "Toulouse – Saint-Michel")
    }

    func testHistoriqueAdresses() {
        XCTAssertEqual(AddressHistory.normalize("39 Rue D'Alsace"), "39 rue d alsace")
        var l = AddressHistory.record([], text: "39 Rue Dupont", lat: 43.6, lon: 1.44, nowMs: 1)
        l = AddressHistory.record(l, text: "12 Avenue Foch", lat: nil, lon: nil, nowMs: 2)
        l = AddressHistory.record(l, text: "39 rue dupont", lat: nil, lon: nil, nowMs: 3)
        XCTAssertEqual(l.count, 2); XCTAssertEqual(l[0].uses, 2); XCTAssertEqual(l[0].lat, 43.6)
        XCTAssertEqual(AddressHistory.suggest(l, typed: "39 rue d").map(\.text), ["39 rue dupont"])
    }

    func testRectanglesDuSite() {
        let r = BBox(south: 0, west: 0, north: 2, east: 2)
        XCTAssertEqual(SiteRects.hit([r], LatLon(lat: 2, lon: 2), tolLat: 0.1, tolLon: 0.1, selected: 0), SiteRects.Hit(index: 0, handle: .ne))
        XCTAssertEqual(SiteRects.hit([r], LatLon(lat: 1, lon: 1), tolLat: 0.1, tolLon: 0.1, selected: nil), SiteRects.Hit(index: 0, handle: .move))
        XCTAssertNil(SiteRects.hit([r], LatLon(lat: 5, lon: 5), tolLat: 0.1, tolLon: 0.1, selected: 0))
        let d = SiteRects.drag(r, .e, from: LatLon(lat: 1, lon: 2), to: LatLon(lat: 1, lon: -1))
        XCTAssertEqual(d, BBox(south: 0, west: -1, north: 2, east: 0))
        XCTAssertEqual(SiteRects.envelope([r, BBox(south: -1, west: 1, north: 1, east: 5)]), BBox(south: -1, west: 0, north: 2, east: 5))
        XCTAssertNil(SiteRects.envelope([]))
        XCTAssertEqual(SiteRects.handles(r).count, 8)
    }

    func testOverpassEtMiroirs() async throws {
        XCTAssertTrue(Overpass.query(BBox(south: 1, west: 2, north: 3, east: 4)).contains("out geom tags 500;"))
        XCTAssertTrue(Overpass.shouldFallback(OsmHttpError(code: 509, body: "")))
        XCTAssertTrue(Overpass.shouldFallback(OsmHttpError(code: 503, body: "")))
        XCTAssertFalse(Overpass.shouldFallback(OsmHttpError(code: 400, body: "")))
        XCTAssertFalse(Overpass.shouldFallback(CallCapReached(calls: 3)))
        var waits: [UInt64] = []
        var n = 0
        let mf = MirrorFetcher(mirrors: ["https://a", "https://b"], attempts: 2, sleep: { waits.append($0) }) { url, _ in
            n += 1
            if n < 4 { throw OsmHttpError(code: 503, body: "") }
            return "ok:" + url
        }
        let r = try await mf.fetch("data=x")
        XCTAssertEqual(r.mirror, "https://b"); XCTAssertEqual(mf.tried, ["https://a", "https://a", "https://b", "https://b"])
        XCTAssertEqual(waits, [1000, 2000, 4000])
    }
}
