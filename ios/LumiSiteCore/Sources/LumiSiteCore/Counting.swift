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
