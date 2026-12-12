import SwiftUI
import UIKit

public enum AdzanTheme {
    // Modern Islamic Elegance — Light
    public static let lightPrimary = Color(hex: 0x006C4C)
    public static let lightOnPrimary = Color(hex: 0xFFFFFF)
    public static let lightPrimaryContainer = Color(hex: 0xD6F5E8)
    public static let lightOnPrimaryContainer = Color(hex: 0x002114)
    public static let lightSecondary = Color(hex: 0x7A5900)
    public static let lightSecondaryContainer = Color(hex: 0xFFE089)
    public static let lightBackground = Color(hex: 0xF6F9F7)
    public static let lightSurface = Color(hex: 0xFFFFFF)
    public static let lightSurfaceVariant = Color(hex: 0xE4ECE7)
    public static let lightText = Color(hex: 0x191C1B)
    public static let lightMuted = Color(hex: 0x3F4945)
    public static let lightBorder = Color(hex: 0xC0C9C3)

    // Modern Islamic Elegance — Dark
    public static let darkPrimary = Color(hex: 0x88D6B7)
    public static let darkOnPrimary = Color(hex: 0x003829)
    public static let darkPrimaryContainer = Color(hex: 0x00513C)
    public static let darkOnPrimaryContainer = Color(hex: 0xA4F2D2)
    public static let darkSecondary = Color(hex: 0xFAC248)
    public static let darkBackground = Color(hex: 0x0F1513)
    public static let darkSurface = Color(hex: 0x131B18)
    public static let darkSurfaceVariant = Color(hex: 0x22302A)
    public static let darkText = Color(hex: 0xE1E3DF)
    public static let darkMuted = Color(hex: 0xBFC9C3)
    public static let darkBorder = Color(hex: 0x3F4944)

    // Night Sky Observatory Palette (always dark, DESIGN.md §6.1)
    public static let astroBgDeep = Color(hex: 0x050A14)
    public static let astroBgMid = Color(hex: 0x0B1525)
    public static let astroSurface = Color(hex: 0x111D30)
    public static let astroBorder = Color(hex: 0x233754)
    public static let astroStarWhite = Color(hex: 0xF0F4FF)
    public static let astroMuted = Color(hex: 0x8EA4C8)
    public static let astroMoonGold = Color(hex: 0xFAC248)
    public static let astroSunAmber = Color(hex: 0xFF9A3C)
    public static let astroGoldenHour = Color(hex: 0xFFB347)
    public static let astroBlueHour = Color(hex: 0x5B8FD4)
    public static let astroTwilightCivil = Color(hex: 0x7CA5E0)
    public static let astroTwilightNautical = Color(hex: 0x3D6B9E)
    public static let astroTwilightAstro = Color(hex: 0x1F3A5C)
    public static let astroConstellationLine = Color(hex: 0x4E74A8)
    public static let astroHorizon = Color(hex: 0x2A4A2A)

    public static func primary(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkPrimary : lightPrimary
    }

    public static func onPrimary(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkOnPrimary : lightOnPrimary
    }

    public static func primaryContainer(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkPrimaryContainer : lightPrimaryContainer
    }

    public static func onPrimaryContainer(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkOnPrimaryContainer : lightOnPrimaryContainer
    }

    public static func secondary(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkSecondary : lightSecondary
    }

    public static func background(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkBackground : lightBackground
    }

    public static func surface(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkSurface : lightSurface
    }

    public static func surfaceVariant(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkSurfaceVariant : lightSurfaceVariant
    }

    public static func text(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkText : lightText
    }

    public static func muted(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkMuted : lightMuted
    }

    public static func border(_ scheme: ColorScheme) -> Color {
        scheme == .dark ? darkBorder : lightBorder
    }
}

public extension Color {
    init(hex: UInt32, alpha: Double = 1.0) {
        let r = Double((hex >> 16) & 0xFF) / 255.0
        let g = Double((hex >> 8) & 0xFF) / 255.0
        let b = Double(hex & 0xFF) / 255.0
        self.init(.sRGB, red: r, green: g, blue: b, opacity: alpha)
    }
}

public enum AdzanHaptics {
    public static func tap() {
        UIImpactFeedbackGenerator(style: .light).impactOccurred()
    }

    public static func success() {
        UINotificationFeedbackGenerator().notificationOccurred(.success)
    }

    public static func alignedQibla() {
        UIImpactFeedbackGenerator(style: .medium).impactOccurred()
    }
}
