import XCTest
@testable import LumiSiteCore

/// Pose en série A → B, contrôle avant de partir, numéro de point : mêmes fixtures que le core Android (`fixtures/*.json`, tolérance 1e-6 m).
final class GainsTerrainFixturesTests: XCTestCase {
    private func cases(_ name: String) throws -> [[String: Any]] {
        var u = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { u.deleteLastPathComponent() }
        let d = try Data(contentsOf: u.appendingPathComponent("fixtures/\(name).json"))
        let o = try XCTUnwrap(JSONSerialization.jsonObject(with: d) as? [String: Any])
        return try XCTUnwrap(o["cases"] as? [[String: Any]])
    }
    private func num(_ v: Any?) -> Double? { (v as? NSNumber)?.doubleValue }
    private func pt(_ v: Any?) throws -> SerialPlacement.Point {
        let a = try XCTUnwrap(v as? [NSNumber])
        return SerialPlacement.Point(a[0].doubleValue, a[1].doubleValue)
    }

    func testPoseEnSerie() throws {
        let all = try cases("serie_ab")
        XCTAssertGreaterThanOrEqual(all.count, 11)
        for c in all {
            let name = c["name"] as! String
            let a = try pt(c["a"]), b = try pt(c["b"])
            let r = (c["mode"] as! String) == "count"
                ? SerialPlacement.byCount(a, b, (c["n"] as! NSNumber).intValue)
                : SerialPlacement.bySpacing(a, b, num(c["spacingM"])!)
            let exp = c["expected"] as! [String: Any]
            if exp["ok"] as! Bool {
                guard case let .ok(pts) = r else { XCTFail("\(name) : refusé \(r)"); continue }
                let want = try (exp["points"] as! [Any]).map(pt)
                XCTAssertEqual(pts.count, want.count, name)
                for (p, w) in zip(pts, want) { XCTAssertEqual(p.e, w.e, accuracy: 1e-6, name); XCTAssertEqual(p.n, w.n, accuracy: 1e-6, name) }
            } else {
                XCTAssertEqual(r, .refused(SerialPlacement.Reason(rawValue: exp["reason"] as! String)!), name)
            }
        }
    }

    func testNombreDObjetsPourUnPas() {
        XCTAssertEqual(SerialPlacement.countForSpacing(distanceM: 10, spacingM: 4), 3)
        XCTAssertEqual(SerialPlacement.countForSpacing(distanceM: 10, spacingM: 2.5), 5)
        XCTAssertNil(SerialPlacement.countForSpacing(distanceM: 10, spacingM: 0))
        XCTAssertNil(SerialPlacement.countForSpacing(distanceM: .nan, spacingM: 1))
    }

    func testLaSerieNePorteJamaisDeQuantite() throws {
        let d = try SurveyDetails(niveau: "RDC", quantite: 3, etat: "en service")
        let out = try XCTUnwrap(SerialPlacement.detailsForSeries(d))
        XCTAssertNil(out.quantite)
        XCTAssertEqual(out.etat, "en service"); XCTAssertEqual(out.niveau, "RDC")
        XCTAssertNil(SerialPlacement.detailsForSeries(try SurveyDetails(quantite: 2)))
        XCTAssertNil(SerialPlacement.detailsForSeries(nil))
    }

    func testControleAvantDePartir() throws {
        for c in try cases("controle_depart") {
            let name = c["name"] as! String
            let items = (c["items"] as! [[String: Any]]).map { o in
                PreDepartureCheck.Item(id: o["id"] as! String, niveau: o["niveau"] as? String, piece: o["piece"] as? String,
                                       hasPhoto: o["hasPhoto"] as! Bool, puissanceW: num(o["puissanceW"]), etat: o["etat"] as? String,
                                       exemptPower: (o["exemptPower"] as? Bool) ?? false, exemptEtat: (o["exemptEtat"] as? Bool) ?? false)
            }
            let exp = c["expected"] as! [String: Any]
            let rep = PreDepartureCheck.check(items)
            XCTAssertEqual(rep.allComplete, exp["allComplete"] as! Bool, name)
            let want = (exp["rows"] as! [[String: Any]]).map { r in
                PreDepartureCheck.Row(niveau: r["niveau"] as? String, piece: r["piece"] as? String, total: (r["total"] as! NSNumber).intValue,
                                      sansPhoto: (r["sansPhoto"] as! NSNumber).intValue, sansPuissance: (r["sansPuissance"] as! NSNumber).intValue,
                                      sansEtat: (r["sansEtat"] as! NSNumber).intValue, incomplets: (r["incomplets"] as! NSNumber).intValue,
                                      ids: r["ids"] as! [String])
            }
            XCTAssertEqual(rep.rows, want, name)
        }
    }

    func testNumeroDePoint() throws {
        let all = try cases("numero_point")
        XCTAssertGreaterThanOrEqual(all.count, 12)
        for c in all {
            let existing: [String?] = (c["existing"] as! [Any]).map { $0 as? String }
            XCTAssertEqual(PointNumbers.next(existing, defaultPrefix: c["defaultPrefix"] as? String ?? ""), c["expected"] as? String, c["name"] as! String)
        }
    }

    /// `details.numero_point` : texte libre facultatif, mêmes clés qu'Android (aller-retour JSON, formulaire, série).
    func testNumeroPointDansLesDetails() throws {
        XCTAssertTrue(DetailsForm.fields.contains("numero_point"))
        let d = try XCTUnwrap(try DetailsForm.build(["numero_point": "  L-12 "]))
        XCTAssertEqual(d.numeroPoint, "L-12")
        XCTAssertFalse(d.isEmpty)
        let json = String(data: try JSONEncoder().encode(d), encoding: .utf8) ?? ""
        XCTAssertTrue(json.contains("\"numero_point\":\"L-12\""), json)
        let back = try JSONDecoder().decode(SurveyDetails.self, from: Data(json.utf8))
        XCTAssertEqual(back.numeroPoint, "L-12")
        XCTAssertEqual(DetailsForm.values(back)["numero_point"], "L-12")
        XCTAssertNil(try DetailsForm.build(["numero_point": "   "]))
        XCTAssertNil(SerialPlacement.detailsForSeries(d))
        let d2 = try XCTUnwrap(try DetailsForm.build(["numero_point": "P7", "etat": "en service"]))
        XCTAssertNil(SerialPlacement.detailsForSeries(d2)?.numeroPoint)
        XCTAssertEqual(SerialPlacement.drafts([.init(0, 0), .init(1, 0)], details: d2).map { $0.details?.numeroPoint }, [nil, nil])
    }

    /// Mêmes cas que `SerialPlacementLoopTest` d'Android (commit 50056d5).
    func testBrouillonsDeSerie() throws {
        guard case let .ok(pts) = SerialPlacement.byCount(SerialPlacement.Point(0, 0), SerialPlacement.Point(10, 0), 5) else { return XCTFail("série refusée") }
        let form = try SurveyDetails(niveau: "RDC", quantite: 4)
        let drafts = SerialPlacement.drafts(pts, details: form)
        XCTAssertEqual(drafts.count, 5)
        for d in drafts { XCTAssertNil(d.details?.quantite); XCTAssertEqual(d.details?.niveau, "RDC"); XCTAssertEqual(d.details?.quantiteEffective, 1) }
        XCTAssertEqual(drafts.map { $0.e }, pts.map { $0.e })
        XCTAssertEqual(drafts.map { $0.n }, pts.map { $0.n })

        let three = [SerialPlacement.Point(0, 0), SerialPlacement.Point(1, 0), SerialPlacement.Point(2, 0)]
        let numbered = SerialPlacement.drafts(three, details: nil, existingNumbers: ["P07", "P08"])
        XCTAssertEqual(numbered.map { $0.details?.numeroPoint }, ["P09", "P10", "P11"])
        XCTAssertNil(SerialPlacement.drafts(three, details: nil)[0].details)
    }
}
