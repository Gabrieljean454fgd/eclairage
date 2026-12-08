import ARKit
import CoreImage
import ImageIO
import SceneKit
import SwiftUI

/// « Mode mesure » : une image de la caméra par seconde avec sa pose et son optique (trame `image`), pour retrouver les cibles
/// au bureau (ios/outils/comparer_suivi.py), et un aperçu à l'écran pour viser. Rien n'est écrit hors de ce mode.
final class MeasureTap: @unchecked Sendable {
    var enabled = false
    var writer: D9Writer?
    var dir: URL?
    private var lastNs: Int64 = 0
    private let free = DispatchSemaphore(value: 1)
    private let queue = DispatchQueue(label: "lumisite.mesure.images")
    private let context = CIContext()

    /// Appelé à chaque image ARKit. L'ARFrame n'est pas retenue ; si l'encodage précédent dure encore, on saute.
    func take(_ frame: ARFrame, t: Int64, tracking: String, p: [Double], q: [Double]) {
        guard enabled, let writer, let dir, t - lastNs >= 1_000_000_000 else { return }
        guard free.wait(timeout: .now()) == .success else { return }
        lastNs = t
        let buffer = frame.capturedImage
        let k = frame.camera.intrinsics
        let intrinsics = [Double(k[0][0]), Double(k[1][1]), Double(k[2][0]), Double(k[2][1])]
        queue.async { [self] in
            defer { free.signal() }
            let image = CIImage(cvPixelBuffer: buffer)
            let quality = CIImageRepresentationOption(rawValue: kCGImageDestinationLossyCompressionQuality as String)
            guard let space = CGColorSpace(name: CGColorSpace.sRGB),
                  let jpeg = context.jpegRepresentation(of: image, colorSpace: space, options: [quality: 0.75]) else { return }
            let folder = dir.appendingPathComponent("images", isDirectory: true)
            try? FileManager.default.createDirectory(at: folder, withIntermediateDirectories: true)
            let name = "img_\(t).jpg"
            guard (try? jpeg.write(to: folder.appendingPathComponent(name))) != nil else { return }
            writer.write(type: "image", tMonoNs: t, v: [
                "path": "images/\(name)", "width": Int(image.extent.width), "height": Int(image.extent.height),
                "intrinsics": intrinsics, "p": p, "q": q, "tracking": tracking, "source": "ARKIT_CAPTURED_IMAGE",
            ])
        }
    }
}

/// Aperçu branché sur la session ARKit déjà ouverte par la captation (pas de seconde session).
struct ARPreview: UIViewRepresentable {
    let session: ARSession
    func makeUIView(context: Context) -> ARSCNView {
        let view = ARSCNView()
        view.session = session
        return view
    }
    func updateUIView(_ view: ARSCNView, context: Context) {
        if view.session !== session { view.session = session }
    }
}
