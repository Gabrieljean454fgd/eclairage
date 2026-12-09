import Foundation

public struct RoomCount: Equatable {
    /// `nil` = objets sans pièce.
    public let piece: String?
    public let total: Int
}

public struct LevelCount: Equatable {
    /// `nil` = objets sans niveau.
    public let niveau: String?
    public let total: Int
    public let rooms: [RoomCount]
}

public enum Counting {
    /// Totaux par niveau puis par pièce ; quantité absente = 1 ; événements supprimés exclus.
    /// Tri : valeurs nommées par ordre alphabétique, « sans niveau / sans pièce » en dernier.
    public static func count(_ events: [SurveyEvent]) -> [LevelCount] {
        var table: [String?: [String?: Int]] = [:]
        for e in events where e.deleted != true {
            let d = e.payload?.details
            table[d?.niveau, default: [:]][d?.piece, default: 0] += d?.quantiteEffective ?? 1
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
}
