import Foundation

/// Version affichée : « 0.2.0 (build 12) · a1b2c3d » — build = numéro de run CI, commit = 7 premiers caractères.
enum AppVersion {
    static let marketing = Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String ?? "?"
    static let build = Bundle.main.object(forInfoDictionaryKey: "CFBundleVersion") as? String ?? "?"
    static let commit = Bundle.main.object(forInfoDictionaryKey: "LumiSiteCommit") as? String ?? "?"
    static var text: String { "\(marketing) (build \(build)) · \(commit)" }
}
