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
        let legacy: [String: CatalogItem]

        public init(version: String, items: [CatalogItem]) {
            self.version = version
            self.items = items
            // Anciens noms (catalogue 1.0) : alias d'abord, puis nom de bloc ; la première entrée gagne (comme Android).
            var m: [String: CatalogItem] = [:]
            for i in items { for n in i.aliases { let k = LsText.normalize(n); if m[k] == nil { m[k] = i } } }
            for i in items { if let b = i.blocDwg { let k = LsText.normalize(b); if m[k] == nil { m[k] = i } } }
            self.legacy = m
        }
    }

    private struct Raw: Decodable {
        struct Entry: Decodable {
            var code: String?
            var label: String?
            var famille: String?
            var calque: String?
            var bloc_dwg: String?
            var is_block: Bool?
            var type: String?
            var synonyms: [String]?
            var aliases: [String]?
            var symbole: String?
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
                                     calque: e.calque, blocDwg: e.bloc_dwg, isBlock: e.is_block ?? true,
                                     type: e.type, synonyms: e.synonyms ?? [], aliases: e.aliases ?? [], symbole: e.symbole))
        }
        return Catalog(version: version, items: items)
    }
}
