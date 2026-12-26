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

/// Rectangle géographique (mêmes noms de champs que `BBox` du cœur Android).
public struct BBox: Codable, Equatable {
    public var south: Double
    public var west: Double
    public var north: Double
    public var east: Double
    public init(south: Double, west: Double, north: Double, east: Double) { self.south = south; self.west = west; self.north = north; self.east = east }
}

public struct Site: Codable {
    public var id: String
    public var name: String
    public var origin: LatLon
    public var originSource: String
    public var createdUtcMs: Int64
    public var crs: [CrsInfo]
    /// Rectangle du site choisi sur la carte (facultatif ; `rects` = les rectangles tracés, `bbox` = leur enveloppe), comme Android.
    public var bbox: BBox?
    public var rects: [BBox]?
    /// Contours OSM du rectangle (facultatif) et bâtiments retenus (`selectedBuildingOsmRef` = le premier), comme Android.
    public var osm: OsmSnapshot?
    public var selectedBuildingOsmRef: String?
    public var selectedBuildingOsmRefs: [String]?
    public init(id: String, name: String, origin: LatLon, originSource: String, createdUtcMs: Int64, crs: [CrsInfo] = [],
                bbox: BBox? = nil, rects: [BBox]? = nil, osm: OsmSnapshot? = nil, selectedBuildingOsmRefs: [String]? = nil) {
        self.osm = osm
        self.selectedBuildingOsmRefs = selectedBuildingOsmRefs?.isEmpty == false ? selectedBuildingOsmRefs : nil
        self.selectedBuildingOsmRef = selectedBuildingOsmRefs?.first
        self.id = id; self.name = name; self.origin = origin
        self.originSource = originSource; self.createdUtcMs = createdUtcMs; self.crs = crs
        self.bbox = bbox; self.rects = rects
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
    /// Champs de navigation du sélecteur (recherche, symbole) : lus dans le catalogue commun, jamais écrits dans la visite.
    public var type: String
    public var synonyms: [String]
    public var aliases: [String]
    public var symbole: String?
    public init(version: String, code: String, label: String, famille: String, calque: String? = nil, blocDwg: String? = nil, isBlock: Bool = true,
                type: String? = nil, synonyms: [String] = [], aliases: [String] = [], symbole: String? = nil) {
        self.version = version; self.code = code; self.label = label; self.famille = famille
        self.calque = calque; self.blocDwg = blocDwg; self.isBlock = isBlock
        self.type = type ?? label; self.synonyms = synonyms; self.aliases = aliases; self.symbole = symbole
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
    /// Photos rattachées à l'objet (même forme que `Attachment` côté Android) ; absent = aucune.
    public var attachments: [Attachment]?
}

/// Pièce jointe d'un objet relevé : le fichier est relatif au dossier de la visite (`attachments/…`).
public struct Attachment: Codable, Equatable {
    public var file: String
    public var mediaType: String
    public var sha256: String?
    /// « etiquette » | « vue » (photos).
    public var role: String?
    public var startUtcMs: Int64?
    public var monotonicNs: Int64?
    public var capDeg: Double?
    public var inclinaisonDeg: Double?
    public var precisionBoussole: Int?
    public init(file: String, mediaType: String, sha256: String? = nil, role: String? = nil, startUtcMs: Int64? = nil,
                monotonicNs: Int64? = nil, capDeg: Double? = nil, inclinaisonDeg: Double? = nil, precisionBoussole: Int? = nil) {
        self.file = file; self.mediaType = mediaType; self.sha256 = sha256; self.role = role
        self.startUtcMs = startUtcMs; self.monotonicNs = monotonicNs
        self.capDeg = capDeg; self.inclinaisonDeg = inclinaisonDeg; self.precisionBoussole = precisionBoussole
    }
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
    /// Puissance : 0 < W ≤ 5000.
    case puissanceInvalide
    /// Température de couleur : 1000 à 10000 K.
    case temperatureInvalide
    /// Statut hors de la liste fermée (existant, projeté, à déposer, en défaut).
    case statutInconnu(String)
}

/// Valeurs du statut (liste fermée d'Android, `Details.STATUS`), à côté de l'état (liste ouverte).
public enum StatutProposes {
    public static let all = ["existant", "projeté", "à déposer", "en défaut"]
}

/// Choix du sous-type proposés pour les spots (`Details.SUBTYPES` côté Android).
public enum SousTypeProposes {
    public static let spots = ["PAR20", "MR16 dichroïque", "GU10 LED", "LED basique", "autre"]
    public static let codesAvecSousType: Set<String> = ["LS_ECLAIRAGE_DOWNLIGHT", "LS_ECLAIRAGE_SPOT_SURFACE", "LS_ECLAIRAGE_POINT_LUMINEUX", "spot"]
}

/// Contrat de champs communs, dans `payload.details` de l'objet relevé (facultatifs, jamais de 0 inventé).
/// Les chaînes sont rognées ; vide = absent. `quantite` absente vaut 1.
/// Les autres clés (`status`, `sous_type`, `technologie`, `culot`, `puissance_W`, `temp_couleur_K`, `ref_etiquette`)
/// sont celles de la fiche objet Android (`Details.FIELDS`), écrites à l'identique.
public struct SurveyDetails: Codable, Equatable {
    public private(set) var niveau: String?
    public private(set) var piece: String?
    public private(set) var quantite: Int?
    public private(set) var etat: String?
    public private(set) var status: String?
    public private(set) var sousType: String?
    public private(set) var technologie: String?
    public private(set) var culot: String?
    public private(set) var puissanceW: Double?
    public private(set) var tempCouleurK: Double?
    public private(set) var refEtiquette: String?
    /// Numéro de point libre et facultatif (contrat commun Android / Apple, validé le 26/12).
    public private(set) var numeroPoint: String?

    public init(niveau: String? = nil, piece: String? = nil, quantite: Int? = nil, etat: String? = nil,
                status: String? = nil, sousType: String? = nil, technologie: String? = nil, culot: String? = nil,
                puissanceW: Double? = nil, tempCouleurK: Double? = nil, refEtiquette: String? = nil, numeroPoint: String? = nil) throws {
        if let q = quantite, q < 1 { throw DetailsError.quantiteInvalide(q) }
        if let p = puissanceW, !(p > 0 && p <= 5000) { throw DetailsError.puissanceInvalide }
        if let t = tempCouleurK, !(t >= 1000 && t <= 10000) { throw DetailsError.temperatureInvalide }
        let st = Self.clean(status)
        if let s = st, !StatutProposes.all.contains(s) { throw DetailsError.statutInconnu(s) }
        self.niveau = Self.clean(niveau)
        self.piece = Self.clean(piece)
        self.quantite = quantite
        self.etat = Self.clean(etat)
        self.status = st
        self.sousType = Self.clean(sousType)
        self.technologie = Self.clean(technologie)
        self.culot = Self.clean(culot)
        self.puissanceW = puissanceW
        self.tempCouleurK = tempCouleurK
        self.refEtiquette = Self.clean(refEtiquette)
        self.numeroPoint = Self.clean(numeroPoint)
    }

    private static func clean(_ s: String?) -> String? {
        guard let t = s?.trimmingCharacters(in: .whitespacesAndNewlines), !t.isEmpty else { return nil }
        return t
    }

    /// Relecture tolérante : une valeur invalide lue dans un fichier étranger (quantité < 1, puissance hors plage…)
    /// est ignorée plutôt que de refuser la visite.
    public init(from decoder: Decoder) throws {
        let c = try decoder.container(keyedBy: Keys.self)
        niveau = Self.clean(try c.decodeIfPresent(String.self, forKey: .niveau))
        piece = Self.clean(try c.decodeIfPresent(String.self, forKey: .piece))
        etat = Self.clean(try c.decodeIfPresent(String.self, forKey: .etat))
        let q = try c.decodeIfPresent(Int.self, forKey: .quantite)
        quantite = (q ?? 0) >= 1 ? q : nil
        status = Self.clean(try c.decodeIfPresent(String.self, forKey: .status))
        sousType = Self.clean(try c.decodeIfPresent(String.self, forKey: .sousType))
        technologie = Self.clean(try c.decodeIfPresent(String.self, forKey: .technologie))
        culot = Self.clean(try c.decodeIfPresent(String.self, forKey: .culot))
        refEtiquette = Self.clean(try c.decodeIfPresent(String.self, forKey: .refEtiquette))
        numeroPoint = Self.clean(try c.decodeIfPresent(String.self, forKey: .numeroPoint))
        let p = try? c.decodeIfPresent(Double.self, forKey: .puissanceW)
        puissanceW = (p ?? 0) > 0 && (p ?? 0) <= 5000 ? p : nil
        let t = try? c.decodeIfPresent(Double.self, forKey: .tempCouleurK)
        tempCouleurK = (t ?? 0) >= 1000 && (t ?? 0) <= 10000 ? t : nil
    }

    public func encode(to encoder: Encoder) throws {
        var c = encoder.container(keyedBy: Keys.self)
        try c.encodeIfPresent(niveau, forKey: .niveau)
        try c.encodeIfPresent(piece, forKey: .piece)
        try c.encodeIfPresent(quantite, forKey: .quantite)
        try c.encodeIfPresent(etat, forKey: .etat)
        try c.encodeIfPresent(status, forKey: .status)
        try c.encodeIfPresent(sousType, forKey: .sousType)
        try c.encodeIfPresent(technologie, forKey: .technologie)
        try c.encodeIfPresent(culot, forKey: .culot)
        try c.encodeIfPresent(puissanceW, forKey: .puissanceW)
        try c.encodeIfPresent(tempCouleurK, forKey: .tempCouleurK)
        try c.encodeIfPresent(refEtiquette, forKey: .refEtiquette)
        try c.encodeIfPresent(numeroPoint, forKey: .numeroPoint)
    }

    private enum Keys: String, CodingKey {
        case niveau, piece, quantite, etat, status, technologie, culot
        case sousType = "sous_type", puissanceW = "puissance_W", tempCouleurK = "temp_couleur_K", refEtiquette = "ref_etiquette", numeroPoint = "numero_point"
    }

    /// Aucun champ renseigné : on n'écrit pas `details`.
    public var isEmpty: Bool {
        niveau == nil && piece == nil && quantite == nil && etat == nil && status == nil && sousType == nil
            && technologie == nil && culot == nil && puissanceW == nil && tempCouleurK == nil && refEtiquette == nil && numeroPoint == nil
    }
    /// Quantité effective (absente = 1).
    public var quantiteEffective: Int { quantite ?? 1 }
}

/// Style de tracé d'une forme (mêmes champs que `ShapeStyle` d'Android : couleur nommée, épaisseur en dp).
public struct ShapeStyle: Codable, Equatable {
    public var stroke: String
    public var fill: String?
    public var widthDp: Double
    public var opacity: Double
    public init(stroke: String = "rouge", fill: String? = nil, widthDp: Double = 3, opacity: Double = 1) {
        self.stroke = stroke; self.fill = fill; self.widthDp = widthDp; self.opacity = opacity
    }
}

/// Forme, note ou annotation posée sur la carte (onglet Annoter) : événement `shape` du journal, relu tel quel par Android.
/// Géométrie en mètres dans le repère du site : rectangle = 2 coins opposés, cercle = centre + `radiusM`, ligne = 2 points,
/// polyligne = n points, annotation ponctuelle = 1 point (`kind` = "annotation", `annotationType` = « Passage de câble »…).
public struct ShapeEvent: Codable, Equatable {
    public var type = "shape"
    public var id: String
    public var t: Stamp
    /// "shape" | "annotation"
    public var kind: String
    /// "circle" | "rectangle" | "line" | "polyline" | "arrow" | "point"
    public var geometryType: String
    public var points: [Enu]
    public var radiusM: Double?
    public var label: String?
    public var comment: String?
    public var annotationType: String?
    public var style = ShapeStyle()
    public var supersedes: String?
    public var deleted: Bool?
    public var source: String? = "MANUAL_MAP"
}
