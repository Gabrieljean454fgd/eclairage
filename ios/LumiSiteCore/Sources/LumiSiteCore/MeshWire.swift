import Foundation

/// Trame JSON des messages de synchro (`MeshMsg` d'Android, protocole 2) : champs dans l'ordre donné, sans échappement des « / ».
public enum MeshWire {
    /// Version du protocole annoncée dans `hello` (Android v322 : entier 2). Les champs inconnus sont ignorés des deux côtés.
    public static let proto = 2

    public static func encode(_ fields: [String: Any], order: [String]) -> Data {
        var parts: [String] = []
        for k in order {
            guard let v = fields[k], let key = try? JSONSerialization.data(withJSONObject: k, options: .fragmentsAllowed),
                  let val = try? JSONSerialization.data(withJSONObject: v, options: [.fragmentsAllowed, .withoutEscapingSlashes]) else { continue }
            parts.append(String(decoding: key, as: UTF8.self) + ":" + String(decoding: val, as: UTF8.self))
        }
        return Data(("{" + parts.joined(separator: ",") + "}").utf8)
    }

    public static let helloOrder = ["type", "deviceId", "name", "role", "timeBaseId", "proto"]

    public static func hello(deviceId: String, name: String, timeBaseId: String) -> Data {
        encode(["type": "hello", "deviceId": deviceId, "name": name, "role": "CAPTATION_ESCLAVE", "timeBaseId": timeBaseId, "proto": proto],
               order: helloOrder)
    }

    /// Décodage tolérant : un message sans `type` ou illisible donne nil ; tout champ inconnu (ex. `proto`) est simplement ignoré.
    public static func decode(_ data: Data) -> (type: String, fields: [String: Any])? {
        guard let o = try? JSONSerialization.jsonObject(with: data) as? [String: Any], let t = o["type"] as? String else { return nil }
        return (t, o)
    }
}
