import SwiftUI
import AdzanNotifDomain

public struct MoonDetailView: View {
    @ObservedObject public var store: AdzanAppStore

    public init(store: AdzanAppStore) {
        self.store = store
    }

    private var isId: Bool { store.settings.language == .indonesian }

    public var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                if let loc = store.settings.selectedLocation, let moon = store.moonInfo {
                    heroCard(location: loc, moon: moon)
                    thirtyDayCycleCard
                }
            }
            .padding(16)
        }
        .background(AdzanTheme.astroBgDeep)
    }

    private func heroCard(location: LocationInfo, moon: MoonInfo) -> some View {
        let tz = location.timeZone
        let orbitLabel: String = {
            if moon.isPerigee { return "Perigee" }
            if moon.isApogee { return "Apogee" }
            return isId ? "Orbit Rata-rata" : "Average Orbit"
        }()

        return VStack(spacing: 14) {
            HStack {
                Text(moon.phase.localizedName(language: store.settings.language))
                    .font(.title3.weight(.bold))
                    .foregroundStyle(AdzanTheme.astroStarWhite)
                Spacer()
                Text(orbitLabel)
                    .font(.caption.weight(.bold))
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(moon.isPerigee ? AdzanTheme.astroMoonGold : AdzanTheme.astroBgMid, in: Capsule())
                    .foregroundStyle(moon.isPerigee ? AdzanTheme.astroBgDeep : AdzanTheme.astroStarWhite)
            }

            HStack(spacing: 18) {
                MoonPhaseCanvas(phase: moon.phase, illuminationPercent: moon.illuminationPercent)
                    .frame(width: 120, height: 120)

                VStack(alignment: .leading, spacing: 6) {
                    Text("\(String(format: "%.1f", moon.illuminationPercent))% \(isId ? "terang" : "illuminated")")
                        .font(.headline.weight(.bold).monospacedDigit())
                        .foregroundStyle(AdzanTheme.astroMoonGold)
                    Text(isId ? "Usia bulan: \(String(format: "%.1f", moon.ageInDays)) hari" : "Lunar age: \(String(format: "%.1f", moon.ageInDays)) days")
                        .font(.subheadline)
                        .foregroundStyle(AdzanTheme.astroStarWhite)
                    Text("\(Int(moon.distanceKm.rounded())) km")
                        .font(.subheadline.monospacedDigit())
                        .foregroundStyle(AdzanTheme.astroMuted)
                    Text("Alt \(String(format: "%+.1f°", moon.altitude))  •  Az \(String(format: "%.1f°", moon.azimuth))")
                        .font(.caption.monospacedDigit())
                        .foregroundStyle(AdzanTheme.astroMuted)
                }
                Spacer()
            }

            Divider().overlay(AdzanTheme.astroBorder)

            HStack {
                statCol(isId ? "Terbit" : "Moonrise", fmt(moon.riseMillis, tz), az: moon.azimuthAtRise)
                Spacer()
                statCol("Transit", fmt(moon.transitMillis, tz), az: nil)
                Spacer()
                statCol(isId ? "Terbenam" : "Moonset", fmt(moon.setMillis, tz), az: moon.azimuthAtSet)
            }
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private var thirtyDayCycleCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(isId ? "Siklus Fase Bulan 30 Hari" : "30-Day Lunar Phase Cycle")
                .font(.headline.weight(.bold))
                .foregroundStyle(AdzanTheme.astroStarWhite)

            LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 8), count: 6), spacing: 10) {
                ForEach(store.moonCycle) { day in
                    let d = Date(timeIntervalSince1970: Double(day.epochMillis) / 1000.0)
                    let dayNum = Calendar.current.component(.day, from: d)
                    VStack(spacing: 4) {
                        MoonPhaseCanvas(phase: day.phase, illuminationPercent: day.illuminationPercent)
                            .frame(width: 24, height: 24)
                        Text("\(dayNum)")
                            .font(.caption2.weight(.semibold).monospacedDigit())
                            .foregroundStyle(AdzanTheme.astroStarWhite)
                        Text("\(Int(day.illuminationPercent.rounded()))%")
                            .font(.system(size: 9).monospacedDigit())
                            .foregroundStyle(AdzanTheme.astroMuted)
                    }
                    .padding(.vertical, 6)
                    .frame(maxWidth: .infinity)
                    .background(AdzanTheme.astroBgMid, in: RoundedRectangle(cornerRadius: 8))
                }
            }
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func statCol(_ title: String, _ time: String, az: Double?) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(.caption)
                .foregroundStyle(AdzanTheme.astroMuted)
            Text(time)
                .font(.subheadline.weight(.bold).monospacedDigit())
                .foregroundStyle(AdzanTheme.astroStarWhite)
            if let az {
                Text(String(format: "Az %.0f°", az))
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(AdzanTheme.astroMoonGold)
            }
        }
    }

    private func fmt(_ millis: Int64?, _ tz: TimeZone) -> String {
        guard let millis else { return "--:--" }
        return DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(millis) / 1000.0), timeZone: tz)
    }
}

/// Programmatic dual-ellipse terminator Moon phase illustration (DESIGN.md §6.3 — zero bitmaps).
public struct MoonPhaseCanvas: View {
    public let phase: MoonPhase
    public let illuminationPercent: Double

    public init(phase: MoonPhase, illuminationPercent: Double) {
        self.phase = phase
        self.illuminationPercent = illuminationPercent
    }

    public var body: some View {
        Canvas { ctx, size in
            let d = min(size.width, size.height)
            let cx = size.width / 2
            let cy = size.height / 2
            let r = (d / 2) - 2
            let circleRect = CGRect(x: cx - r, y: cy - r, width: r * 2, height: r * 2)

            // Dark lunar disk
            ctx.fill(Path(ellipseIn: circleRect), with: .color(AdzanTheme.astroBgDeep))

            let k = min(max(illuminationPercent / 100.0, 0.0), 1.0)
            let isWaxing = phase == .waxingCrescent || phase == .firstQuarter || phase == .waxingGibbous || phase == .fullMoon

            var litPath = Path()
            let steps = 48
            // Terminator horizontal semi-axis: +r at New Moon, 0 at Quarter, -r at Full Moon
            let termRx = r * abs(1.0 - 2.0 * k)

            if k >= 0.99 {
                litPath.addEllipse(in: circleRect)
            } else if k > 0.01 {
                for i in 0...steps {
                    let theta = -Double.pi / 2.0 + Double(i) * (.pi / Double(steps))
                    let xOuter = isWaxing ? cx + r * cos(theta) : cx - r * cos(theta)
                    let yOuter = cy + r * sin(theta)
                    if i == 0 {
                        litPath.move(to: CGPoint(x: xOuter, y: yOuter))
                    } else {
                        litPath.addLine(to: CGPoint(x: xOuter, y: yOuter))
                    }
                }
                for i in stride(from: steps, through: 0, by: -1) {
                    let theta = -Double.pi / 2.0 + Double(i) * (.pi / Double(steps))
                    let signX: Double = {
                        if k < 0.5 {
                            return isWaxing ? 1.0 : -1.0
                        } else {
                            return isWaxing ? -1.0 : 1.0
                        }
                    }()
                    let xInner = cx + signX * termRx * cos(theta)
                    let yInner = cy + r * sin(theta)
                    litPath.addLine(to: CGPoint(x: xInner, y: yInner))
                }
                litPath.closeSubpath()
            }

            ctx.fill(litPath, with: .color(AdzanTheme.astroMoonGold))
            ctx.stroke(Path(ellipseIn: circleRect), with: .color(AdzanTheme.astroMoonGold.opacity(0.45)), lineWidth: 1.5)
        }
        .accessibilityLabel("\(phase.displayName), \(Int(illuminationPercent.rounded())) percent illuminated")
    }
}
