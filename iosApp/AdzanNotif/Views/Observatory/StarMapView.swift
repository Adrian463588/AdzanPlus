import SwiftUI
import AdzanNotifDomain

public struct StarMapView: View {
    @ObservedObject public var store: AdzanAppStore
    @State private var zoomScale: CGFloat = 1.0
    @State private var committedZoom: CGFloat = 1.0
    @State private var panOffset: CGSize = .zero
    @State private var committedPan: CGSize = .zero
    @State private var selectedStar: VisibleStarItem?

    public init(store: AdzanAppStore) {
        self.store = store
    }

    private var isId: Bool { store.settings.language == .indonesian }

    public var body: some View {
        VStack(spacing: 12) {
            if let data = store.starMapData {
                starCanvas(data: data)
                controlsPanel(data: data)
            } else {
                Spacer()
                Text(store.strings.chooseLocationPrompt)
                    .font(.subheadline)
                    .foregroundStyle(AdzanTheme.astroMuted)
                Spacer()
            }
        }
        .padding(16)
        .background(AdzanTheme.astroBgDeep)
    }

    private func starCanvas(data: StarMapData) -> some View {
        GeometryReader { geo in
            let size = geo.size
            let baseRadius = min(size.width, size.height) * 0.43
            let radius = baseRadius * zoomScale
            let center = CGPoint(x: size.width / 2 + panOffset.width, y: size.height / 2 + panOffset.height)
            let byHip = Dictionary(uniqueKeysWithValues: data.visibleStars.map { ($0.hipId, $0) })

            ZStack {
                Canvas { ctx, _ in
                    // Horizon ring
                    let ringRect = CGRect(x: center.x - radius, y: center.y - radius, width: radius * 2, height: radius * 2)
                    ctx.stroke(
                        Path(ellipseIn: ringRect),
                        with: .color(AdzanTheme.astroHorizon.opacity(0.65)),
                        style: StrokeStyle(lineWidth: 1.5, dash: [6, 5])
                    )

                    // Constellation lines
                    for constellation in data.constellations {
                        var sumX: CGFloat = 0
                        var sumY: CGFloat = 0
                        var count = 0

                        for line in constellation.lines {
                            guard let a = byHip[line.fromHipId], let b = byHip[line.toHipId],
                                  a.altitude > 0, b.altitude > 0 else { continue }
                            let p1 = project(az: a.azimuth, alt: a.altitude, center: center, radius: radius)
                            let p2 = project(az: b.azimuth, alt: b.altitude, center: center, radius: radius)
                            var p = Path()
                            p.move(to: p1)
                            p.addLine(to: p2)
                            ctx.stroke(p, with: .color(AdzanTheme.astroConstellationLine.opacity(0.6)), lineWidth: 1.4)
                            sumX += p1.x + p2.x
                            sumY += p1.y + p2.y
                            count += 2
                        }

                        if count >= 2 {
                            let labelPt = CGPoint(x: sumX / CGFloat(count), y: sumY / CGFloat(count))
                            ctx.draw(
                                Text(constellation.name)
                                    .font(.system(size: 10, weight: .medium))
                                    .foregroundColor(AdzanTheme.astroStarWhite.opacity(0.65)),
                                at: labelPt
                            )
                        }
                    }

                    // Stars (~500 Hipparcos subset, scaled by magnitude)
                    for star in data.visibleStars where star.altitude >= 0.0 {
                        let pt = project(az: star.azimuth, alt: star.altitude, center: center, radius: radius)
                        let (dotR, opacity) = starStyle(magnitude: star.magnitude)
                        let rect = CGRect(x: pt.x - dotR, y: pt.y - dotR, width: dotR * 2, height: dotR * 2)
                        ctx.fill(Path(ellipseIn: rect), with: .color(AdzanTheme.astroStarWhite.opacity(opacity)))

                        if selectedStar?.hipId == star.hipId {
                            let selRect = CGRect(x: pt.x - 8, y: pt.y - 8, width: 16, height: 16)
                            ctx.stroke(Path(ellipseIn: selRect), with: .color(AdzanTheme.astroMoonGold), lineWidth: 1.5)
                        }
                    }

                    // Sun marker if above horizon
                    if data.sunAltitude > -5.0 {
                        let sunPt = project(az: data.sunAzimuth, alt: max(0, data.sunAltitude), center: center, radius: radius)
                        let sunRect = CGRect(x: sunPt.x - 7, y: sunPt.y - 7, width: 14, height: 14)
                        ctx.fill(Path(ellipseIn: sunRect), with: .color(AdzanTheme.astroSunAmber))
                    }

                    // Moon marker if above horizon
                    if data.moonAltitude > -5.0 {
                        let moonPt = project(az: data.moonAzimuth, alt: max(0, data.moonAltitude), center: center, radius: radius)
                        let moonRect = CGRect(x: moonPt.x - 6, y: moonPt.y - 6, width: 12, height: 12)
                        ctx.fill(Path(ellipseIn: moonRect), with: .color(AdzanTheme.astroMoonGold))
                    }

                    // Cardinal labels N / E / S / W
                    let cardinals: [(String, Double)] = [("N", 0), ("E", 90), ("S", 180), ("W", 270)]
                    for (label, az) in cardinals {
                        let cPt = project(az: az, alt: -6.0, center: center, radius: radius)
                        ctx.draw(
                            Text(label)
                                .font(.caption.weight(.bold))
                                .foregroundColor(label == "N" ? AdzanTheme.astroMoonGold : AdzanTheme.astroStarWhite),
                            at: cPt
                        )
                    }
                }
                .gesture(
                    MagnificationGesture()
                        .onChanged { val in
                            zoomScale = min(max(committedZoom * val, 0.8), 3.2)
                        }
                        .onEnded { _ in
                            committedZoom = zoomScale
                        }
                )
                .simultaneousGesture(
                    DragGesture()
                        .onChanged { value in
                            panOffset = CGSize(
                                width: committedPan.width + value.translation.width,
                                height: committedPan.height + value.translation.height
                            )
                        }
                        .onEnded { _ in
                            committedPan = panOffset
                        }
                )
                .onTapGesture { location in
                    selectedStar = nearestStar(to: location, stars: data.visibleStars, center: center, radius: radius)
                }
            }
            .background(AdzanTheme.astroBgDeep, in: RoundedRectangle(cornerRadius: 18))
            .overlay(RoundedRectangle(cornerRadius: 18).stroke(AdzanTheme.astroBorder, lineWidth: 1))
            .clipShape(RoundedRectangle(cornerRadius: 18))
        }
    }

    private func controlsPanel(data: StarMapData) -> some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                if let selectedStar {
                    let name = selectedStar.name ?? "HIP \(selectedStar.hipId)"
                    Text("\(name) • Mag \(String(format: "%.2f", selectedStar.magnitude))")
                        .font(.subheadline.weight(.bold))
                        .foregroundStyle(AdzanTheme.astroMoonGold)
                } else {
                    Text(
                        isId
                            ? "\(data.visibleStars.count) bintang terlihat • \(data.constellations.count) rasi"
                            : "\(data.visibleStars.count) visible stars • \(data.constellations.count) constellations"
                    )
                    .font(.subheadline.weight(.semibold))
                    .foregroundStyle(AdzanTheme.astroStarWhite)
                }
                Spacer()
                Button(isId ? "Reset" : "Reset View") {
                    zoomScale = 1.0
                    committedZoom = 1.0
                    panOffset = .zero
                    committedPan = .zero
                    store.updateStarMapOffset(0.0)
                }
                .font(.caption.weight(.semibold))
                .foregroundStyle(AdzanTheme.astroMoonGold)
            }

            HStack {
                Text(String(format: "Sky Time: %+.1fh", store.starMapHourOffset))
                    .font(.caption.monospacedDigit())
                    .foregroundStyle(AdzanTheme.astroMuted)
                Slider(
                    value: Binding(
                        get: { store.starMapHourOffset },
                        set: { store.updateStarMapOffset($0) }
                    ),
                    in: -12.0...12.0,
                    step: 0.5
                )
                .tint(AdzanTheme.astroMoonGold)
            }
        }
        .padding(14)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func project(az: Double, alt: Double, center: CGPoint, radius: CGFloat) -> CGPoint {
        let rRatio = CGFloat(max(0.0, (90.0 - alt) / 90.0))
        // Polar Zenith projection: North up (0°), East right (90° clockwise)
        let theta = (az - 90.0) * .pi / 180.0
        return CGPoint(
            x: center.x + radius * rRatio * CGFloat(cos(theta)),
            y: center.y + radius * rRatio * CGFloat(sin(theta))
        )
    }

    private func starStyle(magnitude: Double) -> (CGFloat, Double) {
        if magnitude <= 1.0 { return (3.8, 1.0) }
        if magnitude <= 2.0 { return (3.0, 0.9) }
        if magnitude <= 3.0 { return (2.2, 0.8) }
        return (1.6, 0.65)
    }

    private func nearestStar(to point: CGPoint, stars: [VisibleStarItem], center: CGPoint, radius: CGFloat) -> VisibleStarItem? {
        var best: VisibleStarItem?
        var bestDist: CGFloat = 28.0
        for star in stars where star.altitude >= 0 {
            let p = project(az: star.azimuth, alt: star.altitude, center: center, radius: radius)
            let d = hypot(p.x - point.x, p.y - point.y)
            if d < bestDist {
                bestDist = d
                best = star
            }
        }
        return best
    }
}
