import Foundation

public enum CatalogError: Error, Equatable {
    case illisible(String)
    case entreeInvalide(index: Int)
}

/// Lecteur du catalogue commun `catalog/lumisite_catalog_2.json` (source de vérité unique, jamais copiée côté Apple).
public enum CatalogReader {
    public struct Catalog {
        public let version: String
        public let items: [CatalogItem]
    }

    private struct Raw: Decodable {
        struct Entry: Decodable {
            var code: String?
            var label: String?
            var famille: String?
            var calque: String?
            var bloc_dwg: String?
            var is_block: Bool?
        }
        var version: String?
        var items: [Entry]?
    }

    public static func read(at url: URL) throws -> Catalog {
        let data: Data
        do { data = try Data(contentsOf: url) } catch { throw CatalogError.illisible("\(error)") }
        return try read(data: data)
    }

    public static func read(data: Data) throws -> Catalog {
        let raw: Raw
        do { raw = try JSONDecoder().decode(Raw.self, from: data) } catch { throw CatalogError.illisible("\(error)") }
        guard let version = raw.version, let entries = raw.items else { throw CatalogError.illisible("version ou items absents") }
        var items: [CatalogItem] = []
        for (i, e) in entries.enumerated() {
            guard let code = e.code, !code.isEmpty, let label = e.label, let famille = e.famille else {
                throw CatalogError.entreeInvalide(index: i)
            }
            items.append(CatalogItem(version: version, code: code, label: label, famille: famille,
                                     calque: e.calque, blocDwg: e.bloc_dwg, isBlock: e.is_block ?? true))
        }
        return Catalog(version: version, items: items)
    }
}
