import SwiftUI
import AdzanNotifDomain

public struct SunDetailView: View {
    @ObservedObject public var store: AdzanAppStore

    public init(store: AdzanAppStore) {
        self.store = store
    }

    private var isId: Bool { store.settings.language == .indonesian }

    public var body: some View {
        ScrollView {
            VStack(spacing: 16) {
                if let loc = store.settings.selectedLocation, let sun = store.sunInfo {
                    arcCard(location: loc, sun: sun)
                    twilightScheduleCard(location: loc, sun: sun)
                }
            }
            .padding(16)
        }
        .background(AdzanTheme.astroBgDeep)
    }

    private func arcCard(location: LocationInfo, sun: SunInfo) -> some View {
        let tz = location.timeZone
        let samples = store.sunArcSamples
        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(isId ? "Kurva Ketinggian Matahari" : "Solar Elevation Arc")
                    .font(.headline.weight(.bold))
                    .foregroundStyle(AdzanTheme.astroSunAmber)
                Spacer()
                SolarPhaseBadge(phase: sun.currentPhase, language: store.settings.language)
            }

            Canvas { ctx, size in
                guard samples.count >= 2 else { return }
                let padX: CGFloat = 12
                let padY: CGFloat = 16
                let plotW = size.width - padX * 2
                let plotH = size.height - padY * 2

                func yFor(alt: Double) -> CGFloat {
                    let clamped = min(max(alt, -30.0), 90.0)
                    let norm = (clamped + 30.0) / 120.0
                    return padY + plotH * (1.0 - CGFloat(norm))
                }

                // Twilight horizontal bands
                let blueBand = CGRect(x: padX, y: yFor(alt: -4.0), width: plotW, height: max(2, yFor(alt: -6.0) - yFor(alt: -4.0)))
                ctx.fill(Path(blueBand), with: .color(AdzanTheme.astroBlueHour.opacity(0.32)))

                let goldBand = CGRect(x: padX, y: yFor(alt: 6.0), width: plotW, height: max(2, yFor(alt: 0.0) - yFor(alt: 6.0)))
                ctx.fill(Path(goldBand), with: .color(AdzanTheme.astroGoldenHour.opacity(0.28)))

                // Horizon line (0 deg)
                let horizonY = yFor(alt: 0.0)
                var horizonPath = Path()
                horizonPath.move(to: CGPoint(x: padX, y: horizonY))
                horizonPath.addLine(to: CGPoint(x: padX + plotW, y: horizonY))
                ctx.stroke(horizonPath, with: .color(AdzanTheme.astroHorizon), style: StrokeStyle(lineWidth: 1.5, dash: [4, 4]))

                // Solar arc
                var arcPath = Path()
                for (i, sample) in samples.enumerated() {
                    let x = padX + (CGFloat(sample.minuteOfDay) / 1440.0) * plotW
                    let y = yFor(alt: sample.altitude)
                    if i == 0 {
                        arcPath.move(to: CGPoint(x: x, y: y))
                    } else {
                        arcPath.addLine(to: CGPoint(x: x, y: y))
                    }
                }
                ctx.stroke(
                    arcPath,
                    with: .linearGradient(
                        Gradient(colors: [AdzanTheme.astroBlueHour, AdzanTheme.astroGoldenHour, Color(hex: 0xFFF8E1), AdzanTheme.astroSunAmber]),
                        startPoint: CGPoint(x: padX, y: horizonY),
                        endPoint: CGPoint(x: padX + plotW, y: horizonY)
                    ),
                    style: StrokeStyle(lineWidth: 3, lineCap: .round, lineJoin: .round)
                )

                // Current Sun position dot + drop line
                var cal = Calendar(identifier: .gregorian)
                cal.timeZone = tz
                let comps = cal.dateComponents([.hour, .minute], from: Date(timeIntervalSince1970: Double(sun.calculationEpochMillis) / 1000.0))
                let minuteNow = Double((comps.hour ?? 12) * 60 + (comps.minute ?? 0))
                let curX = padX + CGFloat(minuteNow / 1440.0) * plotW
                let curY = yFor(alt: sun.altitude)

                var drop = Path()
                drop.move(to: CGPoint(x: curX, y: curY))
                drop.addLine(to: CGPoint(x: curX, y: horizonY))
                ctx.stroke(drop, with: .color(AdzanTheme.astroSunAmber.opacity(0.6)), style: StrokeStyle(lineWidth: 1, dash: [3, 3]))

                let dotRect = CGRect(x: curX - 6, y: curY - 6, width: 12, height: 12)
                ctx.fill(Path(ellipseIn: dotRect), with: .color(AdzanTheme.astroSunAmber))
            }
            .frame(height: 190)
            .background(AdzanTheme.astroBgMid, in: RoundedRectangle(cornerRadius: 12))

            HStack {
                Text("Rise: \(fmt(sun.riseMillis, tz)) (\(sun.azimuthAtRise.map { String(format: "%.0f°", $0) } ?? "--"))")
                Spacer()
                Text("Noon: \(fmt(sun.noonMillis, tz))")
                Spacer()
                Text("Set: \(fmt(sun.setMillis, tz)) (\(sun.azimuthAtSet.map { String(format: "%.0f°", $0) } ?? "--"))")
            }
            .font(.caption.monospacedDigit())
            .foregroundStyle(AdzanTheme.astroStarWhite)
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func twilightScheduleCard(location: LocationInfo, sun: SunInfo) -> some View {
        let tz = location.timeZone
        return VStack(alignment: .leading, spacing: 10) {
            Text(isId ? "Jendela Cahaya & Senja" : "Twilight & Photography Windows")
                .font(.headline.weight(.bold))
                .foregroundStyle(AdzanTheme.astroStarWhite)

            row("Morning Blue Hour", "\(fmt(sun.morningBlueHourStartMillis, tz)) – \(fmt(sun.morningBlueHourEndMillis, tz))", AdzanTheme.astroBlueHour)
            row("Morning Golden Hour", "\(fmt(sun.morningGoldenHourStartMillis, tz)) – \(fmt(sun.morningGoldenHourEndMillis, tz))", AdzanTheme.astroGoldenHour)
            row("Evening Golden Hour", "\(fmt(sun.eveningGoldenHourStartMillis, tz)) – \(fmt(sun.eveningGoldenHourEndMillis, tz))", AdzanTheme.astroGoldenHour)
            row("Evening Blue Hour", "\(fmt(sun.eveningBlueHourStartMillis, tz)) – \(fmt(sun.eveningBlueHourEndMillis, tz))", AdzanTheme.astroBlueHour)
            Divider().overlay(AdzanTheme.astroBorder)
            row("Astronomical Dawn / Dusk", "\(fmt(sun.astronomicalDawnMillis, tz))  /  \(fmt(sun.astronomicalDuskMillis, tz))", AdzanTheme.astroMuted)
            row("Nautical Dawn / Dusk", "\(fmt(sun.nauticalDawnMillis, tz))  /  \(fmt(sun.nauticalDuskMillis, tz))", AdzanTheme.astroTwilightCivil)
            row("Civil Dawn / Dusk", "\(fmt(sun.civilDawnMillis, tz))  /  \(fmt(sun.civilDuskMillis, tz))", AdzanTheme.astroStarWhite)
        }
        .padding(16)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 16))
        .overlay(RoundedRectangle(cornerRadius: 16).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func row(_ title: String, _ value: String, _ color: Color) -> some View {
        HStack {
            Text(title)
                .font(.subheadline)
                .foregroundStyle(AdzanTheme.astroMuted)
            Spacer()
            Text(value)
                .font(.subheadline.weight(.semibold).monospacedDigit())
                .foregroundStyle(color)
        }
    }

    private func fmt(_ millis: Int64?, _ tz: TimeZone) -> String {
        guard let millis else { return "--:--" }
        return DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(millis) / 1000.0), timeZone: tz)
    }
}
