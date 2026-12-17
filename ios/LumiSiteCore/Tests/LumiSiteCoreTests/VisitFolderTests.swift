import XCTest
@testable import LumiSiteCore

/// Données entièrement fictives. Avec LUMISITE_VISITE_SORTIE, le dossier est gardé pour être relu par le code Android.
final class VisitFolderTests: XCTestCase {
    private var catalogURL: URL {
        var url = URL(fileURLWithPath: #filePath)
        for _ in 0..<5 { url.deleteLastPathComponent() }
        return url.appendingPathComponent("catalog/lumisite_catalog_2.json")
    }

    func testVisiteFictive() throws {
        let kept = ProcessInfo.processInfo.environment["LUMISITE_VISITE_SORTIE"]
        let parent = URL(fileURLWithPath: kept ?? NSTemporaryDirectory() + UUID().uuidString, isDirectory: true)
        let cat = try CatalogReader.read(at: catalogURL)

        let zone = BBox(south: 44.9995, west: 2.9993, north: 45.0005, east: 3.0007)
        // Contours OSM fictifs : un bâtiment autour de l'origine (retenu par le rectangle) et un autre plus loin.
        let osmDoc = #"{"elements":[{"type":"node","id":1,"lat":44.9999,"lon":2.9999},{"type":"node","id":2,"lat":44.9999,"lon":3.0001},{"type":"node","id":3,"lat":45.0001,"lon":3.0001},{"type":"node","id":4,"lat":45.0001,"lon":2.9999},{"type":"node","id":5,"lat":45.01,"lon":3.01},{"type":"node","id":6,"lat":45.01,"lon":3.0102},{"type":"node","id":7,"lat":45.0102,"lon":3.0102},{"type":"way","id":10,"nodes":[1,2,3,4,1],"tags":{"building":"yes"}},{"type":"way","id":11,"nodes":[5,6,7,5],"tags":{"building":"yes"}}]}"#
        let feats = OsmMapParser.features(OsmMapParser.parse(osmDoc))
        let snap = OsmSnapshot(source: "API OSM v0.6 (OpenStreetMap)", endpoint: "https://api.openstreetmap.org/api/0.6/map.json",
                               query: "bbox fictive", retrievedUtcMs: Clock.utcMs(), bbox: zone, features: feats)
        let refs = OsmSelection.buildingsIn(zone, feats)
        XCTAssertEqual(refs, ["way/10"])
        let site = Site(id: Ids.new("site"), name: "Essai iPad", origin: LatLon(lat: 45.0, lon: 3.0),
                        originSource: "COORDINATES", createdUtcMs: Clock.utcMs(), bbox: zone, rects: [zone], osm: snap,
                        selectedBuildingOsmRefs: refs)
        let visit = try VisitFolder(parent: parent, site: site, name: "Visite fictive",
                                    device: Device(id: Ids.new("dev"), model: "iPad", osVersion: "17", appVersion: "test"))
        let item = try XCTUnwrap(cat.byCode("LS_ECLAIRAGE_DOWNLIGHT"))
        let secours = try XCTUnwrap(cat.types("SECOURS").first)

        // 1. Témoin : tous les champs de la fiche objet.
        let kept1 = try visit.place(item, at: Enu(e: 1, n: 2), note: "témoin",
                                    details: try SurveyDetails(niveau: "N-1", piece: "Local fictif", quantite: 3, etat: EtatProposes.enService,
                                                               status: "existant", sousType: "PAR20", technologie: "LED", culot: "GU10",
                                                               puissanceW: 36, tempCouleurK: 3000, refEtiquette: "ref-fictive"))
        // 2. Objet avec une photo, puis déplacé : trois versions.
        let toMove = try visit.place(item, at: Enu(e: 3, n: 4),
                                     details: try SurveyDetails(niveau: "RDC", piece: "Hall fictif", quantite: 2, etat: "état libre"))
        let jpeg = Data([0xFF, 0xD8, 0xFF, 0xE0, 0x00, 0x10, 0x4A, 0x46, 0x49, 0x46, 0x00, 0x01, 0xFF, 0xD9])
        let photo = try XCTUnwrap(try visit.attach(toMove.id, data: jpeg, role: "vue", capDeg: 370, inclinaisonDeg: -12.5, precisionBoussole: 8))
        let moved = try XCTUnwrap(try visit.move(photo.id, to: Enu(e: 7.5, n: -8.25)))
        // 3. Objet supprimé.
        let toDelete = try visit.place(item, at: Enu(e: 5, n: 6))
        try visit.delete(toDelete.id)
        // 4. Objet modifié : commentaire, autre famille, champs communs.
        let edit = try visit.place(item, at: Enu(e: 9, n: 9), note: "avant", details: try SurveyDetails(niveau: "RDC", piece: "Hall fictif"))
        let n1 = try XCTUnwrap(try visit.setNote(edit.id, "après"))
        let n2 = try XCTUnwrap(try visit.changeKind(n1.id, to: secours))
        let n3 = try XCTUnwrap(try visit.setDetails(n2.id, try SurveyDetails(niveau: "RDC", piece: "Hall fictif", quantite: 4)))
        // 5. Plan de fond : dossier propre au carnet Apple, toléré par le cœur Android.
        let plan = try visit.addPlan(name: "RDC", imageData: jpeg, widthPx: 100, heightPx: 80)
        try visit.setPlanScale(plan.id, metresPerPixel: 0.05)
        // 6. Annoter : une note de câble, une polyligne, un rectangle et un cercle supprimé (relus par Android comme ses propres formes).
        let note = try visit.addShape(kind: "annotation", geometryType: "point", points: [Enu(e: 2, n: 2)], label: "câble coupé",
                                      annotationType: "Câble à nu")
        let ligne = try visit.addShape(kind: "shape", geometryType: "polyline", points: [Enu(e: 0, n: 0), Enu(e: 4, n: 0), Enu(e: 4, n: 3)],
                                       label: "chemin de câbles", style: ShapeStyle(stroke: "bleu"))
        let rect = try visit.addShape(kind: "shape", geometryType: "rectangle", points: [Enu(e: 1, n: 1), Enu(e: 5, n: 4)], comment: "local technique")
        let rond = try visit.addShape(kind: "shape", geometryType: "circle", points: [Enu(e: 8, n: 8)], radiusM: 1.5)
        try visit.setShapeDeleted(rond.id, true)
        // Mini-menu de la carte : texte d'une forme, déplacement (même remplacement), duplication.
        let ligne2 = try XCTUnwrap(try visit.updateShape(ligne.id, points: ligne.points.map { Enu(e: $0.e + 1, n: $0.n + 2) },
                                                          text: (label: "chemin de câbles (déplacé)", comment: nil)))
        let copie = try XCTUnwrap(try visit.duplicateShape(rect.id, dE: 2, dN: -1))
        try visit.seal()

        XCTAssertEqual(visit.shapes.map(\.id), [note.id, rect.id, ligne2.id, copie.id])
        XCTAssertEqual(visit.shapes[2].label, "chemin de câbles (déplacé)")
        XCTAssertEqual(visit.shapes[2].points.first, Enu(e: 1, n: 2))
        XCTAssertEqual(visit.shapes[2].style.stroke, "bleu")
        XCTAssertEqual(visit.shapes[3].points[0], Enu(e: 3, n: 0))
        XCTAssertEqual(visit.shapes[3].comment, "local technique")
        XCTAssertEqual(ligne.style.stroke, "bleu")
        XCTAssertEqual(visit.current.map(\.id), [kept1.id, moved.id, n3.id])
        XCTAssertEqual(visit.head(of: toMove.id)?.id, moved.id)
        XCTAssertEqual(visit.head(of: edit.id)?.id, n3.id)
        XCTAssertEqual(visit.url.lastPathComponent, visit.header.id)
        XCTAssertEqual(n3.kind, secours.code)
        XCTAssertEqual(n3.note, "après")
        XCTAssertEqual(moved.attachments?.count, 1)
        XCTAssertEqual(moved.attachments?.first?.capDeg, 10)
        let photoFile = try XCTUnwrap(moved.attachments?.first?.file)
        XCTAssertTrue(FileManager.default.fileExists(atPath: visit.url.appendingPathComponent(photoFile).path))
        // Comptage : N-1 / Local fictif 3 ; RDC / Hall fictif 2 + 4.
        XCTAssertEqual(visit.counts(), [
            LevelCount(niveau: "N-1", total: 3, rooms: [RoomCount(piece: "Local fictif", total: 3)]),
            LevelCount(niveau: "RDC", total: 6, rooms: [RoomCount(piece: "Hall fictif", total: 6)]),
        ])
    }

    func testReouvertureEtScellementAvecPhoto() throws {
        let parent = URL(fileURLWithPath: NSTemporaryDirectory() + UUID().uuidString, isDirectory: true)
        let site = Site(id: Ids.new("site"), name: "Essai", origin: LatLon(lat: 45.0, lon: 3.0), originSource: "COORDINATES", createdUtcMs: Clock.utcMs())
        let v = try VisitFolder(parent: parent, site: site, name: "Visite fictive",
                                device: Device(id: Ids.new("dev"), model: "iPhone", osVersion: "17", appVersion: "test"))
        let item = CatalogItem(version: "lumisite-catalog-2.0", code: "LS_ECLAIRAGE_DOWNLIGHT", label: "Downlight", famille: "ECLAIRAGE")
        let a = try v.place(item, at: Enu(e: 1, n: 1), details: try SurveyDetails(niveau: "RDC", quantite: 2))
        let b = try XCTUnwrap(try v.attach(a.id, data: Data([1, 2, 3]), role: "etiquette"))
        try v.seal()

        // L'application est fermée puis rouverte : mêmes événements, on peut continuer à écrire.
        let again = try VisitFolder(reopening: v.url)
        XCTAssertEqual(again.events.map(\.id), v.events.map(\.id))
        XCTAssertEqual(again.site.name, "Essai")
        XCTAssertEqual(again.header.id, v.header.id)
        XCTAssertEqual(again.current.map(\.id), [b.id])
        XCTAssertEqual(again.current.first?.attachments?.first?.role, "etiquette")
        XCTAssertEqual(again.current.first?.payload?.details?.quantite, 2)
        let c = try XCTUnwrap(try again.setNote(b.id, "  suite  "))
        XCTAssertEqual(c.note, "suite")
        XCTAssertEqual(again.head(of: a.id)?.id, c.id)
        XCTAssertEqual(try VisitFolder(reopening: v.url).events.count, 3)

        // Le scellement relit les photos ; il est refait avant chaque partage.
        try again.seal()
        let index = try JSONDecoder().decode([String: String].self, from: Data(contentsOf: again.url.appendingPathComponent("copies.json")))
        XCTAssertEqual(index.count, 4)
        XCTAssertNotNil(index[try XCTUnwrap(c.attachments?.first?.file)])
    }

    func testPhotoSansObjetOuObjetInconnu() throws {
        let parent = URL(fileURLWithPath: NSTemporaryDirectory() + UUID().uuidString, isDirectory: true)
        let site = Site(id: Ids.new("site"), name: "Essai", origin: LatLon(lat: 0, lon: 0), originSource: "UNKNOWN", createdUtcMs: Clock.utcMs())
        let v = try VisitFolder(parent: parent, site: site, name: "x", device: Device(id: "d", model: "iPad", osVersion: "17", appVersion: "t"))
        XCTAssertNil(try v.attach("srv-inconnu", data: Data([1]), role: "vue"))
        XCTAssertNil(try v.setNote("srv-inconnu", "x"))
        XCTAssertNil(v.head(of: "srv-inconnu"))
    }
}
