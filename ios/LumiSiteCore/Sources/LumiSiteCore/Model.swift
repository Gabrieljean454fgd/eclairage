import Foundation

// Noms de champs identiques à ceux du cœur Android (core/.../model, geo, time). Un optionnel absent n'est pas écrit.

public struct LatLon: Codable, Equatable {
    public var lat: Double
    public var lon: Double
    public init(lat: Double, lon: Double) { self.lat = lat; self.lon = lon }
}

/// Mètres est / nord / haut autour de l'origine du site.
public struct Enu: Codable, Equatable {
    public var e: Double
    public var n: Double
    public var u: Double
    public init(e: Double, n: Double, u: Double = 0) { self.e = e; self.n = n; self.u = u }
}

public struct CrsInfo: Codable {
    public var id: String
    public var kind: String
    public var definition: String
    public var origin: LatLon?
    public var axes: [String]
    public var units: String
    public init(id: String, kind: String, definition: String, origin: LatLon? = nil, axes: [String] = [], units: String = "m") {
        self.id = id; self.kind = kind; self.definition = definition
        self.origin = origin; self.axes = axes; self.units = units
    }
}

public struct Site: Codable {
    public var id: String
    public var name: String
    public var origin: LatLon
    public var originSource: String
    public var createdUtcMs: Int64
    public var crs: [CrsInfo]
    public init(id: String, name: String, origin: LatLon, originSource: String, createdUtcMs: Int64, crs: [CrsInfo] = []) {
        self.id = id; self.name = name; self.origin = origin
        self.originSource = originSource; self.createdUtcMs = createdUtcMs; self.crs = crs
    }
}

public struct Device: Codable {
    public var id: String
    public var manufacturer: String
    public var model: String
    public var osVersion: String
    public var appVersion: String
    public var arSupport: String
    public init(id: String, model: String, osVersion: String, appVersion: String) {
        self.id = id; self.manufacturer = "Apple"; self.model = model
        self.osVersion = osVersion; self.appVersion = appVersion; self.arSupport = "NONE"
    }
}

public struct TimeBase: Codable {
    public var id: String
    public var deviceId: String
    public var clock: String
    public var referenceUtcEpochMs: Int64
    public var referenceMonotonicNs: Int64
}

public struct SessionHeader: Codable {
    public var id: String
    public var siteId: String
    public var name: String
    public var createdUtcMs: Int64
    public var device: Device
    public var timeBases: [TimeBase]
    public var localFrame: CrsInfo
}

public struct Stamp: Codable, Equatable {
    public var utcEpochMs: Int64
    public var monotonicNs: Int64
    public var timeBaseId: String
}

public struct DxfHint: Codable {
    public var layer: String
    public var blockName: String
    public init(layer: String, blockName: String) { self.layer = layer; self.blockName = blockName }
}

/// Article du catalogue 2.0, tel qu'il voyage dans un relevé.
public struct CatalogItem {
    public var version: String
    public var code: String
    public var label: String
    public var famille: String
    public var calque: String?
    public var blocDwg: String?
    public var isBlock: Bool
    public init(version: String, code: String, label: String, famille: String, calque: String? = nil, blocDwg: String? = nil, isBlock: Bool = true) {
        self.version = version; self.code = code; self.label = label; self.famille = famille
        self.calque = calque; self.blocDwg = blocDwg; self.isBlock = isBlock
    }
}

public struct SurveyPayload: Codable {
    public var catalog_version: String
    public var ls_code: String
    public var ls_label: String
    public var ls_famille: String
    public var calque: String?
    public var bloc_dwg: String?
    public var block_name: String
    /// Champs communs facultatifs (niveau, pièce, quantité, état) ; absent = rien de saisi.
    public var details: SurveyDetails?
}

public struct SurveyEvent: Codable {
    public var type = "survey"
    public var id: String
    public var t: Stamp
    public var kind: String
    public var note: String?
    public var tracking = "UNAVAILABLE"
    public var positionSource: String
    public var manualSite: Enu?
    public var payloadSchema: String?
    public var payload: SurveyPayload?
    public var dxf: DxfHint?
    public var poseT: Stamp?
    public var supersedes: String?
    public var deleted: Bool?
}

/// Valeurs d'état proposées. La liste reste OUVERTE : tout texte libre est accepté.
public enum EtatProposes {
    public static let enService = "en service"
    public static let eteint = "éteint"
    public static let horsService = "hors service"
    public static let all = [enService, eteint, horsService]
}

public enum DetailsError: Error, Equatable {
    /// La quantité doit être un entier ≥ 1 (jamais 0, jamais négatif).
    case quantiteInvalide(Int)
}

/// Contrat de champs communs, dans `payload.details` de l'objet relevé (facultatifs, jamais de 0 inventé).
/// Les chaînes sont rognées ; vide = absent. `quantite` absente vaut 1.
public struct SurveyDetails: Codable, Equatable {
    public private(set) var niveau: String?
    public private(set) var piece: String?
    public private(set) var quantite: Int?
    public private(set) var etat: String?

    public init(niveau: String? = nil, piece: String? = nil, quantite: Int? = nil, etat: String? = nil) throws {
        if let q = quantite, q < 1 { throw DetailsError.quantiteInvalide(q) }
        self.niveau = Self.clean(niveau)
        self.piece = Self.clean(piece)
        self.quantite = quantite
        self.etat = Self.clean(etat)
    }

    private static func clean(_ s: String?) -> String? {
        guard let t = s?.trimmingCharacters(in: .whitespacesAndNewlines), !t.isEmpty else { return nil }
        return t
    }

    /// Relecture tolérante : une quantité < 1 (fichier étranger) est ignorée plutôt que de refuser la visite.
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: Keys.self)
        niveau = Self.clean(try c.decodeIfPresent(String.self, forKey: .niveau))
        piece = Self.clean(try c.decodeIfPresent(String.self, forKey: .piece))
        etat = Self.clean(try c.decodeIfPresent(String.self, forKey: .etat))
        let q = try c.decodeIfPresent(Int.self, forKey: .quantite)
        quantite = (q ?? 0) >= 1 ? q : nil
    }

    private enum Keys: String, CodingKey { case niveau, piece, quantite, etat }

    /// Aucun champ renseigné : on n'écrit pas `details`.
    public var isEmpty: Bool { niveau == nil && piece == nil && quantite == nil && etat == nil }
    /// Quantité effective (absente = 1).
    public var quantiteEffective: Int { quantite ?? 1 }
}
