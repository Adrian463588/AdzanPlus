import SwiftUI
import AdzanNotifDomain

public struct QiblaCompassView: View {
    @ObservedObject public var store: AdzanAppStore
    @ObservedObject private var locationService: LocationService
    @Environment(\.colorScheme) private var colorScheme
    @Environment(\.accessibilityReduceMotion) private var reduceMotion
    @State private var wasAligned: Bool = false

    public init(store: AdzanAppStore) {
        self.store = store
        self._locationService = ObservedObject(wrappedValue: store.locationService)
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 18) {
                    if let loc = store.settings.selectedLocation, let qibla = store.qibla {
                        bearingCard(location: loc, qibla: qibla)
                        coordinatesCard(location: loc)
                    } else {
                        Text(store.strings.chooseLocationPrompt)
                            .font(.subheadline)
                            .foregroundStyle(AdzanTheme.muted(colorScheme))
                            .padding()
                    }
                }
                .padding(16)
            }
            .background(AdzanTheme.background(colorScheme).ignoresSafeArea())
            .navigationTitle(store.strings.qiblaTitle)
            .onAppear {
                locationService.startCompass()
            }
            .onDisappear {
                locationService.stopCompass()
            }
        }
    }

    private func bearingCard(location: LocationInfo, qibla: Qibla) -> some View {
        let heading = locationService.headingDegrees ?? 0.0
        let relativeBearing = ((qibla.direction - heading).truncatingRemainder(dividingBy: 360.0) + 360.0).truncatingRemainder(dividingBy: 360.0)
        let angularDelta = min(relativeBearing, 360.0 - relativeBearing)
        let isAligned = locationService.headingDegrees != nil && angularDelta <= 3.0

        return VStack(spacing: 14) {
            HStack {
                Text(location.shortLabel)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(AdzanTheme.muted(colorScheme))
                Spacer()
                Text(calibrationLabel)
                    .font(.caption2.weight(.semibold))
                    .padding(.horizontal, 9)
                    .padding(.vertical, 4)
                    .background(isAligned ? AdzanTheme.primaryContainer(colorScheme) : AdzanTheme.surfaceVariant(colorScheme), in: Capsule())
                    .foregroundStyle(isAligned ? AdzanTheme.primary(colorScheme) : AdzanTheme.muted(colorScheme))
            }

            Text("\(String(format: "%.1f", qibla.direction))° \(qibla.compassPoint)")
                .font(.system(size: 36, weight: .bold, design: .rounded).monospacedDigit())
                .foregroundStyle(AdzanTheme.primary(colorScheme))

            Text(
                store.settings.language == .indonesian
                    ? "\(Int(qibla.distanceKm.rounded())) km menuju Ka'bah di Makkah"
                    : "\(Int(qibla.distanceKm.rounded())) km to the Kaaba in Makkah"
            )
            .font(.subheadline)
            .foregroundStyle(AdzanTheme.muted(colorScheme))

            compassDial(qiblaBearing: qibla.direction, deviceHeading: heading, isAligned: isAligned)
                .frame(width: 260, height: 260)
                .padding(.vertical, 6)
                .onChange(of: isAligned) { aligned in
                    if aligned && !wasAligned {
                        AdzanHaptics.alignedQibla()
                    }
                    wasAligned = aligned
                }

            if locationService.headingAvailable {
                Text(
                    isAligned
                        ? (store.settings.language == .indonesian ? "Terarah tepat ke Kiblat" : "Aligned with Qibla")
                        : (store.settings.language == .indonesian ? "Pegang ponsel mendatar untuk memutar kompas" : "Hold device flat to align with the golden Kaaba needle")
                )
                .font(.caption.weight(.medium))
                .foregroundStyle(isAligned ? AdzanTheme.primary(colorScheme) : AdzanTheme.muted(colorScheme))
            } else {
                Text(
                    store.settings.language == .indonesian
                        ? "Sensor kompas magnetik tidak tersedia di perangkat ini. Sudut diukur searah jarum jam dari Utara Sejati."
                        : "Magnetometer unavailable on this device. Bearing shown clockwise from True North."
                )
                .font(.caption)
                .foregroundStyle(AdzanTheme.muted(colorScheme))
                .multilineTextAlignment(.center)
            }
        }
        .padding(18)
        .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 20))
        .overlay(
            RoundedRectangle(cornerRadius: 20)
                .stroke(isAligned ? AdzanTheme.primary(colorScheme) : AdzanTheme.border(colorScheme), lineWidth: isAligned ? 2 : 1)
        )
    }

    private func compassDial(qiblaBearing: Double, deviceHeading: Double, isAligned: Bool) -> some View {
        let roseRotation = locationService.headingDegrees != nil ? -deviceHeading : 0.0
        let primaryColor = AdzanTheme.primary(colorScheme)
        let goldColor = AdzanTheme.secondary(colorScheme)
        let ringColor = AdzanTheme.border(colorScheme)
        let textColor = AdzanTheme.text(colorScheme)

        return ZStack {
            Canvas { ctx, size in
                let center = CGPoint(x: size.width / 2, y: size.height / 2)
                let radius = min(size.width, size.height) / 2 - 12

                // Outer ring
                let outerRect = CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)
                ctx.stroke(Path(ellipseIn: outerRect), with: .color(isAligned ? primaryColor : ringColor), lineWidth: isAligned ? 3 : 2)

                // Degree ticks rotated by -deviceHeading
                for deg in stride(from: 0, to: 360, by: 15) {
                    let angle = (Double(deg) + roseRotation - 90.0) * .pi / 180.0
                    let isMajor = deg % 90 == 0
                    let inner = radius - (isMajor ? 14 : 7)
                    let p1 = CGPoint(x: center.x + CGFloat(cos(angle)) * inner, y: center.y + CGFloat(sin(angle)) * inner)
                    let p2 = CGPoint(x: center.x + CGFloat(cos(angle)) * radius, y: center.y + CGFloat(sin(angle)) * radius)
                    var tick = Path()
                    tick.move(to: p1)
                    tick.addLine(to: p2)
                    ctx.stroke(tick, with: .color(isMajor ? primaryColor : ringColor), lineWidth: isMajor ? 2.5 : 1)
                }

                // Qibla needle
                let qiblaAngle = (qiblaBearing + roseRotation - 90.0) * .pi / 180.0
                let tip = CGPoint(x: center.x + CGFloat(cos(qiblaAngle)) * (radius - 22), y: center.y + CGFloat(sin(qiblaAngle)) * (radius - 22))
                let tail = CGPoint(x: center.x - CGFloat(cos(qiblaAngle)) * 28, y: center.y - CGFloat(sin(qiblaAngle)) * 28)
                var needle = Path()
                needle.move(to: tail)
                needle.addLine(to: tip)
                ctx.stroke(needle, with: .color(goldColor), style: StrokeStyle(lineWidth: 4, lineCap: .round))

                let tipDot = CGRect(x: tip.x - 7, y: tip.y - 7, width: 14, height: 14)
                ctx.fill(Path(ellipseIn: tipDot), with: .color(primaryColor))

                let centerDot = CGRect(x: center.x - 6, y: center.y - 6, width: 12, height: 12)
                ctx.fill(Path(ellipseIn: centerDot), with: .color(textColor))
            }
            .animation(reduceMotion ? nil : .easeOut(duration: 0.2), value: roseRotation)

            ForEach(["N", "E", "S", "W"], id: \.self) { cardinal in
                let baseAngle: Double = {
                    switch cardinal {
                    case "N": return 0
                    case "E": return 90
                    case "S": return 180
                    default: return 270
                    }
                }()
                let rad = (baseAngle + roseRotation - 90.0) * .pi / 180.0
                Text(cardinal)
                    .font(.caption.weight(.bold))
                    .foregroundStyle(cardinal == "N" ? goldColor : textColor)
                    .offset(x: CGFloat(cos(rad)) * 96, y: CGFloat(sin(rad)) * 96)
            }
        }
    }

    private func coordinatesCard(location: LocationInfo) -> some View {
        VStack(alignment: .leading, spacing: 6) {
            Text(store.settings.language == .indonesian ? "Koordinat Referensi" : "Target Coordinates")
                .font(.subheadline.weight(.semibold))
                .foregroundStyle(AdzanTheme.text(colorScheme))
            Text("Kaaba: 21.4225° N, 39.8262° E")
                .font(.caption.monospacedDigit())
                .foregroundStyle(AdzanTheme.muted(colorScheme))
            Text("Observer: \(String(format: "%.4f°, %.4f°", location.latitude, location.longitude)) (\(location.timeZoneId))")
                .font(.caption.monospacedDigit())
                .foregroundStyle(AdzanTheme.muted(colorScheme))
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.border(colorScheme), lineWidth: 1))
    }

    private var calibrationLabel: String {
        if !locationService.headingAvailable {
            return store.settings.language == .indonesian ? "Statis" : "Static North"
        }
        if locationService.headingAccuracy < 0 || locationService.headingAccuracy > 25 {
            return store.settings.language == .indonesian ? "Perlu Kalibrasi" : "Needs Calibration"
        }
        return store.settings.language == .indonesian ? "Terkalibrasi" : "Calibrated"
    }
}
