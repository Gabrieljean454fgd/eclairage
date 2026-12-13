import Foundation

public struct RoomCount: Equatable {
    /// `nil` = pièce non renseignée (absente ou vide).
    public let piece: String?
    public let total: Int
}

public struct LevelCount: Equatable {
    /// `nil` = niveau non renseigné (absent ou vide).
    public let niveau: String?
    public let total: Int
    public let rooms: [RoomCount]
}

/// Règle de comptage commune Android / Apple (ios/CONTRAT_CHAMPS.md).
public enum Counting {
    /// Dernière version de chaque objet : un événement remplacé par un autre (`supersedes`) ne compte plus,
    /// une dernière version supprimée (`deleted`) retire l'objet. Indépendant de l'ordre des événements.
    public static func latest(_ events: [SurveyEvent]) -> [SurveyEvent] {
        let replaced = Set(events.compactMap { $0.supersedes })
        return events.filter { !replaced.contains($0.id) && $0.deleted != true }
    }

    /// Dernière version de l'objet dont `id` est une version quelconque : suit la chaîne `supersedes` vers l'avant.
    /// nil si `id` est inconnu. Une dernière version supprimée est rendue telle quelle (`deleted == true`).
    public static func head(of id: String, in events: [SurveyEvent]) -> SurveyEvent? {
        var byReplaced: [String: SurveyEvent] = [:]
        for e in events { if let s = e.supersedes { byReplaced[s] = e } }
        guard var cur = events.first(where: { $0.id == id }) else { return nil }
        var hops = 0
        while let next = byReplaced[cur.id], hops < 10_000 { cur = next; hops += 1 }
        return cur
    }

    /// Totaux par niveau puis par pièce, sur la dernière version de chaque objet ; quantité absente = 1.
    /// Tri : valeurs nommées par ordre alphabétique, « non renseigné » (absent ou vide) en dernier.
    public static func count(_ events: [SurveyEvent]) -> [LevelCount] {
        var table: [String?: [String?: Int]] = [:]
        for e in latest(events) {
            let d = e.payload?.details
            table[named(d?.niveau), default: [:]][named(d?.piece), default: 0] += d?.quantiteEffective ?? 1
        }
        func order(_ a: String?, _ b: String?) -> Bool {
            switch (a, b) {
            case let (x?, y?): return x < y
            case (_?, nil): return true
            default: return false
            }
        }
        return table.keys.sorted(by: order).map { niveau in
            let rooms = table[niveau]!
            return LevelCount(niveau: niveau, total: rooms.values.reduce(0, +),
                              rooms: rooms.keys.sorted(by: order).map { RoomCount(piece: $0, total: rooms[$0]!) })
        }
    }

    private static func named(_ s: String?) -> String? {
        guard let t = s?.trimmingCharacters(in: .whitespacesAndNewlines), !t.isEmpty else { return nil }
        return t
    }
}
