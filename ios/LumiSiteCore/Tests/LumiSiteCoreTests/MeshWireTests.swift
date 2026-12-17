import XCTest
@testable import LumiSiteCore

final class MeshWireTests: XCTestCase {
    func testHelloPorteProto2() throws {
        let d = MeshWire.hello(deviceId: "abc", name: "iPad", timeBaseId: "tb1")
        XCTAssertEqual(String(decoding: d, as: UTF8.self),
                       #"{"type":"hello","deviceId":"abc","name":"iPad","role":"CAPTATION_ESCLAVE","timeBaseId":"tb1","proto":2}"#)
        let m = try XCTUnwrap(MeshWire.decode(d))
        XCTAssertEqual(m.type, "hello")
        XCTAssertEqual((m.fields["proto"] as? NSNumber)?.intValue, 2)
    }

    func testHelloDuMaitreAvecChampInconnuEstAccepte() throws {
        let json = #"{"type":"hello","deviceId":"m1","name":"Pixel","role":"CAPTATION_MAITRE","timeBaseId":"x","proto":2,"futur":{"a":1}}"#
        let m = try XCTUnwrap(MeshWire.decode(Data(json.utf8)))
        XCTAssertEqual(m.type, "hello")
        XCTAssertEqual(m.fields["name"] as? String, "Pixel")
        XCTAssertNil(MeshWire.decode(Data("{}".utf8)))
    }
}
