import XCTest
@testable import LumiSiteCore

final class PlansTests: XCTestCase {
    func testEchelleEtConversion() throws {
        // 300 px pour 6 m : 0,02 m/px.
        let s = try XCTUnwrap(PlanRef.scale(from: (x: 100, y: 50), to: (x: 400, y: 50), metres: 6))
        XCTAssertEqual(s, 0.02, accuracy: 1e-12)
        XCTAssertNil(PlanRef.scale(from: (x: 1, y: 1), to: (x: 1, y: 1), metres: 6))
        XCTAssertNil(PlanRef.scale(from: (x: 0, y: 0), to: (x: 10, y: 0), metres: 0))
        var p = PlanRef(id: "plan-x", name: "RDC", file: "plans/x.png", widthPx: 1000, heightPx: 800)
        XCTAssertNil(p.enu(px: 10, py: 10), "sans échelle, aucune position")
        XCTAssertNil(p.pixel(Enu(e: 1, n: 1)))
        p.metresPerPixel = s
        let e = try XCTUnwrap(p.enu(px: 500, py: 700))
        XCTAssertEqual(e.e, 10, accuracy: 1e-9)
        XCTAssertEqual(e.n, 2, accuracy: 1e-9)
        let px = try XCTUnwrap(p.pixel(e))
        XCTAssertEqual(px.x, 500, accuracy: 1e-9)
        XCTAssertEqual(px.y, 700, accuracy: 1e-9)
    }

    func testPlansDeLaVisite() throws {
        let parent = URL(fileURLWithPath: NSTemporaryDirectory() + UUID().uuidString, isDirectory: true)
        let site = Site(id: Ids.new("site"), name: "Essai", origin: LatLon(lat: 0, lon: 0), originSource: "UNKNOWN", createdUtcMs: Clock.utcMs())
        let v = try VisitFolder(parent: parent, site: site, name: "x", device: Device(id: "d", model: "iPad", osVersion: "17", appVersion: "t"))
        XCTAssertEqual(v.plans(), [])
        let a = try v.addPlan(name: " RDC ", imageData: Data([1, 2, 3]), widthPx: 100, heightPx: 50)
        XCTAssertEqual(a.name, "RDC")
        XCTAssertNil(a.metresPerPixel)
        let b = try v.addPlan(name: "", imageData: Data([4]), widthPx: 10, heightPx: 10)
        XCTAssertEqual(b.name, "Plan")
        let set = try XCTUnwrap(try v.setPlanScale(a.id, metresPerPixel: 0.05))
        XCTAssertEqual(set.metresPerPixel, 0.05)
        XCTAssertNil(try v.setPlanScale(a.id, metresPerPixel: -1))
        XCTAssertNil(try v.setPlanScale("plan-inconnu", metresPerPixel: 1))
        try v.renamePlan(b.id, to: "N-1")
        let reread = try VisitFolder(reopening: v.url).plans()
        XCTAssertEqual(reread.map(\.name), ["RDC", "N-1"])
        XCTAssertEqual(reread.first?.metresPerPixel, 0.05)
        XCTAssertTrue(FileManager.default.fileExists(atPath: v.url.appendingPathComponent(a.file).path))
    }
}
