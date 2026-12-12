import SwiftUI
import AdzanNotifDomain

public struct ObservatoryDashboardView: View {
    @ObservedObject public var store: AdzanAppStore

    public init(store: AdzanAppStore) {
        self.store = store
    }

    private var isId: Bool { store.settings.language == .indonesian }

    public var body: some View {
        ScrollView {
            VStack(spacing: 14) {
                if let loc = store.settings.selectedLocation,
                   let sun = store.sunInfo,
                   let moon = store.moonInfo {
                    sunSummaryCard(location: loc, sun: sun)
                    moonSummaryCard(location: loc, moon: moon)
                    solarTimelineCard(location: loc)
                    navigationGrid
                } else {
                    Text(store.strings.chooseLocationPrompt)
                        .font(.subheadline)
                        .foregroundStyle(AdzanTheme.astroMuted)
                        .padding()
                }
            }
            .padding(16)
        }
        .background(AdzanTheme.astroBgDeep)
    }

    private func sunSummaryCard(location: LocationInfo, sun: SunInfo) -> some View {
        let tz = location.timeZone
        return VStack(alignment: .leading, spacing: 10) {
            HStack {
                Text(isId ? "Matahari" : "Sun")
                    .font(.headline.weight(.bold))
                    .foregroundStyle(AdzanTheme.astroSunAmber)
                Spacer()
                SolarPhaseBadge(phase: sun.currentPhase, language: store.settings.language)
            }

            HStack {
                Text("Alt \(String(format: "%+.1f°", sun.altitude))  •  Az \(String(format: "%.1f°", sun.azimuth))")
                    .font(.subheadline.monospacedDigit())
                    .foregroundStyle(AdzanTheme.astroStarWhite)
                Spacer()
            }

            HStack {
                Text("Rise \(fmt(sun.riseMillis, tz))")
                Text("•")
                Text("Noon \(fmt(sun.noonMillis, tz))")
                Text("•")
                Text("Set \(fmt(sun.setMillis, tz))")
            }
            .font(.caption.monospacedDigit())
            .foregroundStyle(AdzanTheme.astroMuted)

            if let mgS = sun.morningGoldenHourStartMillis, let mgE = sun.morningGoldenHourEndMillis,
               let egS = sun.eveningGoldenHourStartMillis, let egE = sun.eveningGoldenHourEndMillis {
                Text("Golden Hour: \(fmt(mgS, tz))–\(fmt(mgE, tz))  |  \(fmt(egS, tz))–\(fmt(egE, tz))")
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(AdzanTheme.astroGoldenHour)
            }
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func moonSummaryCard(location: LocationInfo, moon: MoonInfo) -> some View {
        let tz = location.timeZone
        return HStack(spacing: 14) {
            MoonPhaseCanvas(phase: moon.phase, illuminationPercent: moon.illuminationPercent)
                .frame(width: 60, height: 60)

            VStack(alignment: .leading, spacing: 4) {
                HStack {
                    Text(moon.phase.localizedName(language: store.settings.language))
                        .font(.headline.weight(.bold))
                        .foregroundStyle(AdzanTheme.astroStarWhite)
                    Spacer()
                    Text("\(String(format: "%.1f", moon.illuminationPercent))%")
                        .font(.subheadline.weight(.bold).monospacedDigit())
                        .foregroundStyle(AdzanTheme.astroMoonGold)
                }

                Text(
                    isId
                        ? "Usia \(String(format: "%.1f", moon.ageInDays)) hari  •  \(Int(moon.distanceKm.rounded())) km"
                        : "Age \(String(format: "%.1f", moon.ageInDays))d  •  \(Int(moon.distanceKm.rounded())) km"
                )
                .font(.caption.monospacedDigit())
                .foregroundStyle(AdzanTheme.astroMuted)

                Text("Rise \(fmt(moon.riseMillis, tz))  •  Transit \(fmt(moon.transitMillis, tz))  •  Set \(fmt(moon.setMillis, tz))")
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(AdzanTheme.astroStarWhite.opacity(0.85))
            }
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func solarTimelineCard(location: LocationInfo) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            Text(isId ? "Garis Waktu Fase Surya 24 Jam" : "24-Hour Solar & Twilight Timeline")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AdzanTheme.astroStarWhite)

            Canvas { ctx, size in
                let samples = store.sunArcSamples
                guard !samples.isEmpty else { return }
                let segWidth = size.width / CGFloat(samples.count)
                for (idx, sample) in samples.enumerated() {
                    let rect = CGRect(x: CGFloat(idx) * segWidth, y: 0, width: segWidth + 0.5, height: size.height)
                    ctx.fill(Path(rect), with: .color(phaseBarColor(sample.solarPhase)))
                }
            }
            .frame(height: 24)
            .clipShape(RoundedRectangle(cornerRadius: 8))

            HStack {
                Text("00:00")
                Spacer()
                Text("06:00")
                Spacer()
                Text("12:00")
                Spacer()
                Text("18:00")
                Spacer()
                Text("24:00")
            }
            .font(.caption2.monospacedDigit())
            .foregroundStyle(AdzanTheme.astroMuted)
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private var navigationGrid: some View {
        LazyVGrid(columns: [GridItem(.flexible(), spacing: 12), GridItem(.flexible(), spacing: 12)], spacing: 12) {
            navTile(.sun, title: store.strings.solarArcTitle, subtitle: isId ? "Busur & Golden Hour" : "Solar arc & twilight", accent: AdzanTheme.astroSunAmber)
            navTile(.moon, title: store.strings.moonDetailTitle, subtitle: isId ? "Siklus 30 hari & orbit" : "30-day cycle & orbit", accent: AdzanTheme.astroMoonGold)
            navTile(.starMap, title: store.strings.starMapTitle, subtitle: isId ? "500 bintang • 40 rasi" : "500 stars • 40 const.", accent: AdzanTheme.astroStarWhite)
            navTile(.hijri, title: store.strings.hijriCalendarTitle, subtitle: "Umm al-Qura", accent: AdzanTheme.astroTwilightCivil)
        }
    }

    private func navTile(_ target: ObservatorySection, title: String, subtitle: String, accent: Color) -> some View {
        Button {
            AdzanHaptics.tap()
            store.observatorySection = target
        } label: {
            VStack(alignment: .leading, spacing: 4) {
                Text(title)
                    .font(.subheadline.weight(.bold))
                    .foregroundStyle(accent)
                Text(subtitle)
                    .font(.caption)
                    .foregroundStyle(AdzanTheme.astroMuted)
            }
            .frame(maxWidth: .infinity, alignment: .leading)
            .padding(14)
            .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.astroBorder, lineWidth: 1))
        }
        .buttonStyle(.plain)
    }

    private func fmt(_ millis: Int64?, _ tz: TimeZone) -> String {
        guard let millis else { return "--:--" }
        return DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(millis) / 1000.0), timeZone: tz)
    }

    private func phaseBarColor(_ phase: SolarPhase) -> Color {
        switch phase {
        case .night: return AdzanTheme.astroBgDeep
        case .astronomicalTwilight: return AdzanTheme.astroTwilightAstro
        case .nauticalTwilight: return AdzanTheme.astroTwilightNautical
        case .blueHour: return AdzanTheme.astroBlueHour
        case .civilTwilight: return AdzanTheme.astroTwilightCivil
        case .goldenHour: return AdzanTheme.astroGoldenHour
        case .day: return Color(hex: 0xFFF8E1)
        }
    }
}

public struct SolarPhaseBadge: View {
    public let phase: SolarPhase
    public let language: AppLanguage

    public var body: some View {
        Text(phase.localizedName(language: language))
            .font(.caption.weight(.bold))
            .padding(.horizontal, 10)
            .padding(.vertical, 5)
            .background(bgColor, in: Capsule())
            .foregroundStyle(fgColor)
    }

    private var bgColor: Color {
        switch phase {
        case .goldenHour: return AdzanTheme.astroGoldenHour
        case .day: return Color(hex: 0xFFFDE7)
        case .civilTwilight: return AdzanTheme.astroTwilightCivil
        case .blueHour: return AdzanTheme.astroBlueHour
        default: return AdzanTheme.astroBgMid
        }
    }

    private var fgColor: Color {
        switch phase {
        case .goldenHour, .day: return AdzanTheme.astroBgDeep
        default: return AdzanTheme.astroStarWhite
        }
    }
}
