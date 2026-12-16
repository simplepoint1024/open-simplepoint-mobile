import SwiftUI

/// Visual presets aligned 1:1 with SimplePoint Dashboard Web (`classic` and `google` Material 3).
enum SimplePointPreset: String, CaseIterable, Codable, Sendable {
    case classic
    case google

    var displayName: String {
        switch self {
        case .classic: return "经典企业蓝"
        case .google: return "Google Material 3"
        }
    }
}

enum SimplePointThemeMode: String, CaseIterable, Codable, Sendable {
    case light
    case dark
    case system

    var displayName: String {
        switch self {
        case .light: return "浅色"
        case .dark: return "深色"
        case .system: return "跟随系统"
        }
    }
}

enum SimplePointSemanticTone: String, Codable, Sendable {
    case neutral = "DEFAULT"
    case primary = "PRIMARY"
    case success = "SUCCESS"
    case warning = "WARNING"
    case danger = "DANGER"
    case info = "INFO"

    /// Domain status mapping; unknown or terminal statuses NEVER default to running/primary.
    static func fromStatus(_ raw: String?) -> SimplePointSemanticTone {
        switch raw?.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() {
        case "COMPLETED", "APPROVED", "DONE", "ACTIVE", "PUBLISHED", "SENT", "DELIVERED":
            return .success
        case "RUNNING", "IN_PROGRESS", "PENDING", "WAITING_ACTION":
            return .primary
        case "HIGH", "URGENT", "RETRY", "WARNING", "OVERDUE":
            return .warning
        case "REJECTED", "FAILED", "DEAD", "ERROR", "DANGER":
            return .danger
        case "INFO":
            return .info
        default:
            return .neutral
        }
    }
}

struct ToneColors {
    let foreground: Color
    let container: Color
    let border: Color
}

/// Exact palette mirrored from SimplePoint Web `palette.ts` and KMP `SimplePointDesignSystem`.
struct SimplePointPalette {
    let primary: Color
    let onPrimary: Color
    let selected: Color
    let onSelected: Color
    let workspace: Color
    let surface: Color
    let surfaceContainer: Color
    let surfaceContainerHigh: Color
    let onSurface: Color
    let onSurfaceVariant: Color
    let outline: Color
    let outlineVariant: Color
    let error: Color
    let tones: [SimplePointSemanticTone: ToneColors]

    func toneColors(for tone: SimplePointSemanticTone) -> ToneColors {
        tones[tone] ?? tones[.neutral]!
    }
}

struct SimplePointShapeMetrics {
    let cardRadius: CGFloat
    let inputRadius: CGFloat
    let buttonRadius: CGFloat
    let tagRadius: CGFloat
    let modalRadius: CGFloat
}

struct SimplePointThemeValues {
    let preset: SimplePointPreset
    let isDark: Bool
    let palette: SimplePointPalette
    let shapes: SimplePointShapeMetrics

    static func resolve(preset: SimplePointPreset, mode: SimplePointThemeMode, systemScheme: ColorScheme) -> SimplePointThemeValues {
        let dark: Bool = {
            switch mode {
            case .light: return false
            case .dark: return true
            case .system: return systemScheme == .dark
            }
        }()

        let lightTones: [SimplePointSemanticTone: ToneColors] = [
            .neutral: ToneColors(foreground: Color(hex: 0x475569), container: Color(hex: 0xF1F5F9), border: Color(hex: 0xCBD5E1)),
            .primary: ToneColors(foreground: Color(hex: 0x1677FF), container: Color(hex: 0xEFF6FF), border: Color(hex: 0x93C5FD)),
            .success: ToneColors(foreground: Color(hex: 0x15803D), container: Color(hex: 0xF0FDF4), border: Color(hex: 0x86EFAC)),
            .warning: ToneColors(foreground: Color(hex: 0xB45309), container: Color(hex: 0xFFFBEB), border: Color(hex: 0xFCD34D)),
            .danger: ToneColors(foreground: Color(hex: 0xB91C1C), container: Color(hex: 0xFEF2F2), border: Color(hex: 0xFCA5A5)),
            .info: ToneColors(foreground: Color(hex: 0x0369A1), container: Color(hex: 0xF0F9FF), border: Color(hex: 0x7DD3FC))
        ]
        let darkTones: [SimplePointSemanticTone: ToneColors] = [
            .neutral: ToneColors(foreground: Color(hex: 0xCBD5E1), container: Color(hex: 0x1E293B), border: Color(hex: 0x334155)),
            .primary: ToneColors(foreground: Color(hex: 0x93C5FD), container: Color(hex: 0x172554), border: Color(hex: 0x1D4ED8)),
            .success: ToneColors(foreground: Color(hex: 0x86EFAC), container: Color(hex: 0x052E16), border: Color(hex: 0x166534)),
            .warning: ToneColors(foreground: Color(hex: 0xFDE68A), container: Color(hex: 0x451A03), border: Color(hex: 0xB45309)),
            .danger: ToneColors(foreground: Color(hex: 0xFCA5A5), container: Color(hex: 0x450A0A), border: Color(hex: 0x991B1B)),
            .info: ToneColors(foreground: Color(hex: 0x7DD3FC), container: Color(hex: 0x082F49), border: Color(hex: 0x0369A1))
        ]

        let palette: SimplePointPalette
        let shapes: SimplePointShapeMetrics

        switch (preset, dark) {
        case (.classic, false):
            palette = SimplePointPalette(
                primary: Color(hex: 0x1677FF),
                onPrimary: .white,
                selected: Color(hex: 0xEFF6FF),
                onSelected: Color(hex: 0x1677FF),
                workspace: Color(hex: 0xF4F6F9),
                surface: .white,
                surfaceContainer: Color(hex: 0xF8FAFC),
                surfaceContainerHigh: Color(hex: 0xF1F5F9),
                onSurface: Color(hex: 0x0F172A),
                onSurfaceVariant: Color(hex: 0x475569),
                outline: Color(hex: 0xCBD5E1),
                outlineVariant: Color(hex: 0xE2E8F0),
                error: Color(hex: 0xDC2626),
                tones: lightTones
            )
            shapes = SimplePointShapeMetrics(cardRadius: 10, inputRadius: 6, buttonRadius: 6, tagRadius: 6, modalRadius: 12)

        case (.classic, true):
            palette = SimplePointPalette(
                primary: Color(hex: 0x3B82F6),
                onPrimary: .white,
                selected: Color(hex: 0x172554),
                onSelected: Color(hex: 0x60A5FA),
                workspace: Color(hex: 0x0B0F17),
                surface: Color(hex: 0x111827),
                surfaceContainer: Color(hex: 0x162032),
                surfaceContainerHigh: Color(hex: 0x1E293B),
                onSurface: Color(hex: 0xF1F5F9),
                onSurfaceVariant: Color(hex: 0x94A3B8),
                outline: Color(hex: 0x334155),
                outlineVariant: Color(hex: 0x1E293B),
                error: Color(hex: 0xF87171),
                tones: darkTones
            )
            shapes = SimplePointShapeMetrics(cardRadius: 10, inputRadius: 6, buttonRadius: 6, tagRadius: 6, modalRadius: 12)

        case (.google, false):
            var googleLightTones = lightTones
            googleLightTones[.primary] = ToneColors(foreground: Color(hex: 0x0B57D0), container: Color(hex: 0xD3E3FD), border: Color(hex: 0xA8C7FA))
            palette = SimplePointPalette(
                primary: Color(hex: 0x0B57D0),
                onPrimary: .white,
                selected: Color(hex: 0xD3E3FD),
                onSelected: Color(hex: 0x041E49),
                workspace: Color(hex: 0xF0F4F9),
                surface: .white,
                surfaceContainer: Color(hex: 0xE9EEF6),
                surfaceContainerHigh: Color(hex: 0xDDE3EA),
                onSurface: Color(hex: 0x1F1F1F),
                onSurfaceVariant: Color(hex: 0x444746),
                outline: Color(hex: 0x747775),
                outlineVariant: Color(hex: 0xE0E2E0),
                error: Color(hex: 0xB3261E),
                tones: googleLightTones
            )
            shapes = SimplePointShapeMetrics(cardRadius: 16, inputRadius: 8, buttonRadius: 100, tagRadius: 8, modalRadius: 28)

        case (.google, true):
            var googleDarkTones = darkTones
            googleDarkTones[.primary] = ToneColors(foreground: Color(hex: 0xC2E7FF), container: Color(hex: 0x004A77), border: Color(hex: 0x0B57D0))
            palette = SimplePointPalette(
                primary: Color(hex: 0xA8C7FA),
                onPrimary: Color(hex: 0x062E6F),
                selected: Color(hex: 0x004A77),
                onSelected: Color(hex: 0xC2E7FF),
                workspace: Color(hex: 0x131314),
                surface: Color(hex: 0x1B1B1F),
                surfaceContainer: Color(hex: 0x282A2C),
                surfaceContainerHigh: Color(hex: 0x333537),
                onSurface: Color(hex: 0xE3E3E3),
                onSurfaceVariant: Color(hex: 0xC4C7C5),
                outline: Color(hex: 0x8E918F),
                outlineVariant: Color(hex: 0x3C4043),
                error: Color(hex: 0xFFB4AB),
                tones: googleDarkTones
            )
            shapes = SimplePointShapeMetrics(cardRadius: 16, inputRadius: 8, buttonRadius: 100, tagRadius: 8, modalRadius: 28)
        }

        return SimplePointThemeValues(preset: preset, isDark: dark, palette: palette, shapes: shapes)
    }
}

private struct SimplePointThemeKey: EnvironmentKey {
    static let defaultValue = SimplePointThemeValues.resolve(preset: .classic, mode: .light, systemScheme: .light)
}

extension EnvironmentValues {
    var spTheme: SimplePointThemeValues {
        get { self[SimplePointThemeKey.self] }
        set { self[SimplePointThemeKey.self] = newValue }
    }
}

extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

// MARK: - Platform Reusable Visual Primitives

struct SimplePointCard<Content: View>: View {
    @Environment(\.spTheme) private var theme
    let content: Content

    init(@ViewBuilder content: () -> Content) {
        self.content = content()
    }

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            content
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(16)
        .background(theme.palette.surface)
        .clipShape(RoundedRectangle(cornerRadius: theme.shapes.cardRadius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: theme.shapes.cardRadius, style: .continuous)
                .stroke(theme.palette.outlineVariant, lineWidth: 1)
        )
    }
}

struct SimplePointStatusBadge: View {
    @Environment(\.spTheme) private var theme
    let label: String
    let tone: SimplePointSemanticTone

    var body: some View {
        let pair = theme.palette.toneColors(for: tone)
        Text(label)
            .font(.caption2.weight(.medium))
            .foregroundStyle(pair.foreground)
            .lineLimit(1)
            .padding(.horizontal, 8)
            .padding(.vertical, 3)
            .background(pair.container)
            .clipShape(RoundedRectangle(cornerRadius: theme.shapes.tagRadius, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: theme.shapes.tagRadius, style: .continuous)
                    .stroke(pair.border, lineWidth: 1)
            )
    }
}

struct SimplePointMetricTile: View {
    @Environment(\.spTheme) private var theme
    let label: String
    let value: String
    let tone: SimplePointSemanticTone

    var body: some View {
        let pair = theme.palette.toneColors(for: tone)
        VStack(alignment: .leading, spacing: 6) {
            Text(label)
                .font(.caption)
                .foregroundStyle(theme.palette.onSurfaceVariant)
                .lineLimit(1)
            Text(value)
                .font(.title2.bold())
                .foregroundStyle(tone == .neutral ? theme.palette.onSurface : pair.foreground)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(theme.palette.surface)
        .clipShape(RoundedRectangle(cornerRadius: theme.shapes.cardRadius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: theme.shapes.cardRadius, style: .continuous)
                .stroke(theme.palette.outlineVariant, lineWidth: 1)
        )
    }
}

struct SimplePointErrorBanner: View {
    @Environment(\.spTheme) private var theme
    let message: String

    var body: some View {
        let pair = theme.palette.toneColors(for: .danger)
        HStack(spacing: 8) {
            Image(systemName: "exclamationmark.circle")
                .foregroundStyle(pair.foreground)
            Text(message)
                .font(.footnote)
                .foregroundStyle(pair.foreground)
                .frame(maxWidth: .infinity, alignment: .leading)
        }
        .padding(12)
        .background(pair.container)
        .clipShape(RoundedRectangle(cornerRadius: theme.shapes.cardRadius, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: theme.shapes.cardRadius, style: .continuous)
                .stroke(pair.border, lineWidth: 1)
        )
    }
}

struct SimplePointEmptyState: View {
    @Environment(\.spTheme) private var theme
    let title: String
    let subtitle: String?
    let systemImage: String

    var body: some View {
        VStack(spacing: 10) {
            Image(systemName: systemImage)
                .font(.title2)
                .foregroundStyle(theme.palette.onSurfaceVariant)
                .frame(width: 48, height: 48)
                .background(theme.palette.surfaceContainerHigh)
                .clipShape(Circle())
            Text(title)
                .font(.subheadline.weight(.medium))
                .foregroundStyle(theme.palette.onSurface)
            if let subtitle, !subtitle.isEmpty {
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(theme.palette.onSurfaceVariant)
                    .multilineTextAlignment(.center)
            }
        }
        .frame(maxWidth: .infinity)
        .padding(.vertical, 32)
        .padding(.horizontal, 20)
    }
}
