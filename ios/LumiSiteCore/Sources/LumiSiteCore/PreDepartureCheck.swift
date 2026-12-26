import Foundation

/// Contrôle avant de partir : relevés sans photo, puissance ou état, par zone (niveau, pièce). Port de `PreDepartureCheck.kt`
/// (docs/SPEC_GAINS_TERRAIN.md § 2), rejoué sur `fixtures/controle_depart.json`.
/// Familles sans champ puissance / état dans le catalogue (annotation, câble) : `exemptPower` / `exemptEtat` ne signalent pas ce manque.
public enum PreDepartureCheck {
    public struct Item: Equatable {
        public var id: String
        public var niveau: String?, piece: String?
        public var hasPhoto: Bool
        public var puissanceW: Double?
        public var etat: String?
        public var exemptPower: Bool, exemptEtat: Bool
        public init(id: String, niveau: String?, piece: String?, hasPhoto: Bool, puissanceW: Double?, etat: String?,
                    exemptPower: Bool = false, exemptEtat: Bool = false) {
            self.id = id; self.niveau = niveau; self.piece = piece; self.hasPhoto = hasPhoto; self.puissanceW = puissanceW; self.etat = etat
            self.exemptPower = exemptPower; self.exemptEtat = exemptEtat
        }
    }

    public struct Row: Equatable {
        public var niveau: String?, piece: String?
        public var total: Int, sansPhoto: Int, sansPuissance: Int, sansEtat: Int, incomplets: Int
        public var ids: [String]
    }

    public struct Report: Equatable {
        public var rows: [Row]
        public var allComplete: Bool { rows.isEmpty }
    }

    private static func noPower(_ p: Double?) -> Bool { p == nil || !p!.isFinite || p! <= 0 }
    private static func missingPower(_ i: Item) -> Bool { !i.exemptPower && noPower(i.puissanceW) }
    private static func missingEtat(_ i: Item) -> Bool { !i.exemptEtat && blank(i.etat) }
    private static func blank(_ s: String?) -> Bool { (s ?? "").trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
    private static func named(_ s: String?) -> String? {
        guard let t = s?.trimmingCharacters(in: .whitespacesAndNewlines), !t.isEmpty else { return nil }
        return t
    }

    /// Valeurs nommées par ordre alphabétique, « non renseigné » (nil) en dernier (même tri que `Counting`).
    private static func before(_ a: String?, _ b: String?) -> Bool {
        switch (a, b) {
        case let (x?, y?): return x < y
        case (_?, nil): return true
        default: return false
        }
    }

    public static func check(_ items: [Item]) -> Report {
        struct Zone: Hashable { var niveau: String?; var piece: String? }
        var order: [Zone] = []
        var groups: [Zone: [Item]] = [:]
        for it in items {
            let z = Zone(niveau: named(it.niveau), piece: named(it.piece))
            if groups[z] == nil { order.append(z) }
            groups[z, default: []].append(it)
        }
        let sorted = order.enumerated().sorted { l, r in
            if l.element.niveau != r.element.niveau { return before(l.element.niveau, r.element.niveau) }
            if l.element.piece != r.element.piece { return before(l.element.piece, r.element.piece) }
            return l.offset < r.offset
        }.map(\.element)
        let rows: [Row] = sorted.compactMap { z in
            let list = groups[z]!
            let bad = list.filter { !$0.hasPhoto || missingPower($0) || missingEtat($0) }
            if bad.isEmpty { return nil }
            return Row(niveau: z.niveau, piece: z.piece, total: list.count, sansPhoto: list.filter { !$0.hasPhoto }.count,
                       sansPuissance: list.filter { missingPower($0) }.count, sansEtat: list.filter { missingEtat($0) }.count,
                       incomplets: bad.count, ids: bad.map(\.id))
        }
        return Report(rows: rows)
    }

    /// Éléments depuis le journal : relevés courants (dernière version, supprimés exclus), dans l'ordre de création.
    /// `hasPhoto` = au moins une pièce jointe `image/*` (les notes vocales ne comptent pas).
    /// `exempt` : pour une famille (`kind`), (puissance exemptée, état exempté) ; par défaut aucune exemption.
    public static func items(_ events: [SurveyEvent], exempt: (String) -> (Bool, Bool) = { _ in (false, false) }) -> [Item] {
        var out: [Item] = []
        for e in Counting.latest(events) {
            let d = e.payload?.details
            let ex = exempt(e.kind)
            out.append(Item(id: e.id, niveau: d?.niveau, piece: d?.piece,
                            hasPhoto: (e.attachments ?? []).contains { $0.mediaType.hasPrefix("image/") },
                            puissanceW: d?.puissanceW, etat: d?.etat, exemptPower: ex.0, exemptEtat: ex.1))
        }
        return out
    }
}
