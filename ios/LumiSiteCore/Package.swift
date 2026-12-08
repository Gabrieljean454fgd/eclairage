// swift-tools-version:5.9
import PackageDescription

// Cœur du carnet de relevé iPad : écrit le même dossier de visite qu'Android (aucune interface ici).
let package = Package(
    name: "LumiSiteCore",
    platforms: [.iOS(.v16), .macOS(.v13)],
    products: [.library(name: "LumiSiteCore", targets: ["LumiSiteCore"])],
    targets: [
        .target(name: "LumiSiteCore"),
        .testTarget(name: "LumiSiteCoreTests", dependencies: ["LumiSiteCore"]),
    ]
)
