import SwiftUI

/// Thèmes d'Android (jour, nuit, nuit rouge) : même ordre de bascule, mêmes pictogrammes (☀ ☾ ●), choix mémorisé.
enum ThemeMode: String, CaseIterable {
    case day, night, nightRed
    var label: String {
        switch self {
        case .day: return "Thème : jour"
        case .night: return "Thème : nuit"
        case .nightRed: return "Thème : nuit rouge"
        }
    }
    var glyph: String {
        switch self {
        case .day: return "☀"
        case .night: return "☾"
        case .nightRed: return "●"
        }
    }
    var next: ThemeMode { let all = Self.allCases; return all[(all.firstIndex(of: self)! + 1) % all.count] }
}

@MainActor
final class ThemeModel: ObservableObject {
    @Published var mode: ThemeMode {
        didSet { UserDefaults.standard.set(mode.rawValue, forKey: "theme.mode") }
    }

    init() {
        if let s = UserDefaults.standard.string(forKey: "theme.mode"), let m = ThemeMode(rawValue: s) { mode = m } else { mode = .day }
        // Parcours de test : le thème peut être imposé (`-theme night`), sans toucher au réglage de l'utilisateur.
        let a = ProcessInfo.processInfo.arguments
        if UITestMode.on, let i = a.firstIndex(of: "-theme"), i + 1 < a.count, let m = ThemeMode(rawValue: a[i + 1]) { mode = m }
    }

    var scheme: ColorScheme { mode == .day ? .light : .dark }
    var background: Color {
        switch mode {
        case .day: return Color(red: 0xFF / 255, green: 0xFB / 255, blue: 0xFE / 255)
        case .night: return Color(red: 0x1C / 255, green: 0x1B / 255, blue: 0x1F / 255)
        case .nightRed: return .black
        }
    }
    /// Surface des barres et panneaux (surfaceVariant d'Android).
    var surface: Color {
        switch mode {
        case .day: return Color(red: 0xE7 / 255, green: 0xE0 / 255, blue: 0xEC / 255)
        case .night: return Color(red: 0x49 / 255, green: 0x45 / 255, blue: 0x4F / 255)
        case .nightRed: return Color(red: 0.10, green: 0, blue: 0)
        }
    }
    var accent: Color {
        switch mode {
        case .day: return Color(red: 0x65 / 255, green: 0x55 / 255, blue: 0xA4 / 255)
        case .night: return Color(red: 0xD0 / 255, green: 0xBC / 255, blue: 0xFF / 255)
        case .nightRed: return Color(red: 1, green: 0.32, blue: 0.32)
        }
    }
    /// Sélection (primaryContainer d'Android).
    var selected: Color {
        switch mode {
        case .day: return Color(red: 0xEA / 255, green: 0xDD / 255, blue: 0xFF / 255)
        case .night: return Color(red: 0x4F / 255, green: 0x37 / 255, blue: 0x78 / 255)
        case .nightRed: return Color(red: 0.23, green: 0, blue: 0)
        }
    }
    func cycle() { mode = mode.next }
}

/// Bouton de thème en haut à droite (testTag `theme_iconbutton` d'Android).
struct ThemeToggle: View {
    @EnvironmentObject var theme: ThemeModel
    var body: some View {
        Button { theme.cycle() } label: {
            Text(theme.mode.glyph).font(.system(size: 24)).frame(width: 48, height: 44)
        }
        .accessibilityLabel(theme.mode.label)
        .accessibilityIdentifier("theme_iconbutton")
    }
}

/// Habillage commun : fond du thème, schéma clair/sombre, teinte ; la nuit rouge multiplie tout le rendu par du rouge.
struct ThemedRoot<Content: View>: View {
    @EnvironmentObject var theme: ThemeModel
    @ViewBuilder var content: Content
    var body: some View {
        content
            .tint(theme.accent)
            .background(theme.background.ignoresSafeArea())
            .environment(\.colorScheme, theme.scheme)
            .preferredColorScheme(theme.scheme)
            .colorMultiply(theme.mode == .nightRed ? Color(red: 1, green: 0.25, blue: 0.25) : .white)
    }
}

/// Bouton secondaire « contour » d'Android (OutlinedButton) : fond transparent, trait et texte de la couleur du thème. Les actions
/// principales gardent le bouton plein (`.borderedProminent`).
struct OutlinedStyle: ButtonStyle {
    var color: Color?
    func makeBody(configuration: Configuration) -> some View { OutlinedBody(configuration: configuration, color: color) }

    private struct OutlinedBody: View {
        let configuration: ButtonStyleConfiguration
        let color: Color?
        @EnvironmentObject private var theme: ThemeModel
        @Environment(\.isEnabled) private var enabled
        var body: some View {
            let c = color ?? theme.accent
            configuration.label
                .padding(.horizontal, 14).padding(.vertical, 8)
                .foregroundColor(c)
                .background(Capsule().fill(c.opacity(configuration.isPressed ? 0.15 : 0)))
                .overlay(Capsule().strokeBorder(c.opacity(0.7), lineWidth: 1.5))
                .opacity(enabled ? 1 : 0.4)
                .contentShape(Capsule())
        }
    }
}

/// En-tête fixe (bouton de retour + titre) placé hors du `ScrollView` : il reste entier quand la page défile (clavier, long contenu),
/// comme la barre du haut d'Android.
struct FixedHeader: View {
    @EnvironmentObject var theme: ThemeModel
    let backTitle: String
    let backId: String
    let title: String
    var maxWidth: CGFloat = 720
    let action: () -> Void
    var body: some View {
        HStack {
            Button(backTitle, action: action).buttonStyle(OutlinedStyle()).accessibilityIdentifier(backId)
            Text(title).font(.title2)
            Spacer(minLength: 0)
        }
        .padding(.horizontal, 16).padding(.top, 16).padding(.bottom, 10)
        .frame(maxWidth: maxWidth, alignment: .leading).frame(maxWidth: .infinity)
        .background(theme.background)
    }
}
