import XCTest
@testable import LumiSiteCore

/// Données entièrement fictives. Avec LUMISITE_VISITE_SORTIE, `images.jsonl` est gardé pour être relu par le code Android.
final class ImageFrameTests: XCTestCase {
    private func base(cap: Double? = nil, inc: Double? = nil, prec: Int? = nil, obj: String? = nil) -> ImageFrame {
        ImageFrame(path: "images/img_1.jpg", width: 1920, height: 1440, intrinsics: [1500, 1500, 960, 720],
                   p: [0, 1, 0], q: [0, 0, 0, 1], tracking: "TRACKING",
                   capDeg: cap, inclinaisonDeg: inc, precisionBoussole: prec, objetLie: obj)
    }

    func testAllerRetourAvecChamps() throws {
        let f = base(cap: 123.5, inc: -30.25, prec: 12, obj: "obj-fictif-1")
        let v = f.toV()
        XCTAssertEqual(v["cap_deg"] as? Double, 123.5)
        XCTAssertEqual(v["inclinaison_deg"] as? Double, -30.25)
        XCTAssertEqual(v["precision_boussole"] as? Int, 12)
        XCTAssertEqual(v["objet_lie"] as? String, "obj-fictif-1")
        XCTAssertEqual(ImageFrame.from(v: v), f)
    }

    func testChampsAbsentsOmis() {
        let v = base().toV()
        for k in ["cap_deg", "inclinaison_deg", "precision_boussole", "objet_lie"] { XCTAssertNil(v[k], k) }
        XCTAssertEqual(v["path"] as? String, "images/img_1.jpg")
        XCTAssertEqual(ImageFrame.from(v: v), base())
    }

    func testAncienFichierRestelisible() throws {
        let old = #"{"t_mono_ns":5,"seq":1,"device_id":"d","time_base":"t","type":"image","v":{"path":"images/a.jpg","width":10,"height":20,"intrinsics":[1,2,3,4],"p":[0,0,0],"q":[0,0,0,1],"tracking":"TRACKING","source":"ARKIT_CAPTURED_IMAGE"}}"#
        let f = try XCTUnwrap(ImageFrame.from(line: old))
        XCTAssertNil(f.capDeg); XCTAssertNil(f.inclinaisonDeg); XCTAssertNil(f.precisionBoussole); XCTAssertNil(f.objetLie)
        XCTAssertEqual(f.width, 10)
        XCTAssertNil(ImageFrame.from(line: #"{"type":"pose","v":{}}"#))
    }

    func testNormalisation() {
        XCTAssertEqual(base(cap: -90).capDeg, 270)
        XCTAssertEqual(base(cap: 360).capDeg, 0)
        XCTAssertNil(base(cap: .nan).capDeg)
        XCTAssertNil(base(prec: -1).precisionBoussole)
        XCTAssertNil(base(obj: "  ").objetLie)
    }

    func testInclinaisonDepuisPose() throws {
        // Identité : la caméra regarde −Z, à l'horizontale.
        XCTAssertEqual(try XCTUnwrap(ImageFrame.inclinaisonDeg(q: [0, 0, 0, 1])), 0, accuracy: 1e-9)
        // Rotation de −45° autour de X : l'axe −Z bascule vers le bas.
        let a = -45.0 * .pi / 180
        let down = try XCTUnwrap(ImageFrame.inclinaisonDeg(q: [sin(a / 2), 0, 0, cos(a / 2)]))
        XCTAssertEqual(down, -45, accuracy: 1e-6)
        let up = try XCTUnwrap(ImageFrame.inclinaisonDeg(q: [sin(-a / 2), 0, 0, cos(-a / 2)]))
        XCTAssertEqual(up, 45, accuracy: 1e-6)
        XCTAssertNil(ImageFrame.inclinaisonDeg(q: [0, 0, 0]))
        XCTAssertNil(ImageFrame.inclinaisonDeg(q: [0, 0, 0, 0]))
    }

    func testEcritureDeTramesPourAndroid() throws {
        let lignes = [
            base(cap: 10.5, inc: -12.0, prec: 15, obj: "obj-fictif-2"),
            base(),
        ].enumerated().map { (i, f) -> String in
            let frame: [String: Any] = ["t_mono_ns": 1000 + i, "clock_offset_ns": NSNull(), "seq": i + 1, "device_id": "ios-fictif",
                                        "time_base": "ios-fictif", "type": "image", "v": f.toV()]
            let d = try! JSONSerialization.data(withJSONObject: frame, options: [.withoutEscapingSlashes])
            return String(decoding: d, as: UTF8.self)
        }
        for l in lignes { XCTAssertNotNil(ImageFrame.from(line: l)) }
        if let dir = ProcessInfo.processInfo.environment["LUMISITE_VISITE_SORTIE"] {
            try FileManager.default.createDirectory(atPath: dir, withIntermediateDirectories: true)
            try (lignes.joined(separator: "\n") + "\n").write(toFile: dir + "/images.jsonl", atomically: true, encoding: .utf8)
        }
    }
}
