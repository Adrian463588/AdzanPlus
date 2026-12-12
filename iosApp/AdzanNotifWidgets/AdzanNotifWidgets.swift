import SwiftUI
import WidgetKit
import AdzanNotifDomain

private enum WidgetSnapshotResolver {
    static func loadFreshSnapshots(at date: Date = Date()) -> (prayer: PrayerSnapshot, moon: CelestialSnapshot, sun: CelestialSnapshot) {
        let store = AppGroupSnapshotStore()
        let settings = store.loadUserSettings()

        if let prayer = store.loadPrayerSnapshot(),
           let moon = store.loadMoonSnapshot(),
           let sun = store.loadSunSnapshot(),
           prayer.availability == .available,
           prayer.activeNextPrayer(at: date) != nil {
            return (prayer, moon, sun)
        }

        // Recompute directly in the widget extension using pure AdzanNotifDomain if day rolled over or cache is empty
        return store.rebuildAndPersistSnapshots(now: date, settings: settings)
    }
}

private struct PrayerEntry: TimelineEntry {
    let date: Date
    let snapshot: PrayerSnapshot
}

private struct CelestialEntry: TimelineEntry {
    let date: Date
    let snapshot: CelestialSnapshot
}

private struct PrayerProvider: TimelineProvider {
    func placeholder(in context: Context) -> PrayerEntry {
        PrayerEntry(date: Date(), snapshot: WidgetSnapshotResolver.loadFreshSnapshots().prayer)
    }

    func getSnapshot(in context: Context, completion: @escaping (PrayerEntry) -> Void) {
        let now = Date()
        completion(PrayerEntry(date: now, snapshot: WidgetSnapshotResolver.loadFreshSnapshots(at: now).prayer))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<PrayerEntry>) -> Void) {
        let now = Date()
        let snap = WidgetSnapshotResolver.loadFreshSnapshots(at: now).prayer
        var entries: [PrayerEntry] = [PrayerEntry(date: now, snapshot: snap)]

        // Pre-populate timeline transitions for each upcoming prayer today/tomorrow
        for item in snap.upcomingPrayers where item.epochMillis > Int64(now.timeIntervalSince1970 * 1000.0) {
            let transitionDate = Date(timeIntervalSince1970: Double(item.epochMillis) / 1000.0).addingTimeInterval(1)
            let refreshed = WidgetSnapshotResolver.loadFreshSnapshots(at: transitionDate).prayer
            entries.append(PrayerEntry(date: transitionDate, snapshot: refreshed))
            if entries.count >= 6 { break }
        }

        let refreshDate = entries.last?.date.addingTimeInterval(3_600) ?? now.addingTimeInterval(3_600)
        completion(Timeline(entries: entries, policy: .after(refreshDate)))
    }
}

private struct MoonProvider: TimelineProvider {
    func placeholder(in context: Context) -> CelestialEntry {
        CelestialEntry(date: Date(), snapshot: WidgetSnapshotResolver.loadFreshSnapshots().moon)
    }

    func getSnapshot(in context: Context, completion: @escaping (CelestialEntry) -> Void) {
        let now = Date()
        completion(CelestialEntry(date: now, snapshot: WidgetSnapshotResolver.loadFreshSnapshots(at: now).moon))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<CelestialEntry>) -> Void) {
        let now = Date()
        let snap = WidgetSnapshotResolver.loadFreshSnapshots(at: now).moon
        let nextRefresh = snap.nextEventEpochMillis
            .map { Date(timeIntervalSince1970: Double($0) / 1000.0).addingTimeInterval(60) }
            .flatMap { $0 > now ? $0 : nil }
            ?? now.addingTimeInterval(3_600)
        completion(Timeline(entries: [CelestialEntry(date: now, snapshot: snap)], policy: .after(nextRefresh)))
    }
}

private struct SunProvider: TimelineProvider {
    func placeholder(in context: Context) -> CelestialEntry {
        CelestialEntry(date: Date(), snapshot: WidgetSnapshotResolver.loadFreshSnapshots().sun)
    }

    func getSnapshot(in context: Context, completion: @escaping (CelestialEntry) -> Void) {
        let now = Date()
        completion(CelestialEntry(date: now, snapshot: WidgetSnapshotResolver.loadFreshSnapshots(at: now).sun))
    }

    func getTimeline(in context: Context, completion: @escaping (Timeline<CelestialEntry>) -> Void) {
        let now = Date()
        let snap = WidgetSnapshotResolver.loadFreshSnapshots(at: now).sun
        let nextRefresh = snap.nextEventEpochMillis
            .map { Date(timeIntervalSince1970: Double($0) / 1000.0).addingTimeInterval(5) }
            .flatMap { $0 > now ? $0 : nil }
            ?? now.addingTimeInterval(1_800)
        completion(Timeline(entries: [CelestialEntry(date: now, snapshot: snap)], policy: .after(nextRefresh)))
    }
}

private struct PrayerWidgetView: View {
    let entry: PrayerEntry
    @Environment(\.widgetFamily) private var family
    @Environment(\.colorScheme) private var colorScheme

    private var accentColor: Color {
        colorScheme == .dark ? Color(red: 0.53, green: 0.84, blue: 0.72) : Color(red: 0.0, green: 0.42, blue: 0.30)
    }

    private var activeNext: WidgetPrayerEntryItem? {
        entry.snapshot.activeNextPrayer(at: entry.date)
    }

    private var targetDate: Date? {
        guard let ms = activeNext?.epochMillis ?? entry.snapshot.targetEpochMillis else { return nil }
        return Date(timeIntervalSince1970: Double(ms) / 1000.0)
    }

    var body: some View {
        Group {
            switch family {
            case .systemSmall:
                smallView
            case .systemMedium:
                mediumView
            case .systemLarge:
                largeView
            case .accessoryCircular:
                accessoryCircularView
            case .accessoryRectangular:
                accessoryRectangularView
            case .accessoryInline:
                accessoryInlineView
            default:
                smallView
            }
        }
        .widgetCardBackground(colorScheme == .dark ? Color(red: 0.06, green: 0.08, blue: 0.07) : Color(red: 0.96, green: 0.98, blue: 0.97))
    }

    private var smallView: some View {
        VStack(alignment: .leading, spacing: 4) {
            if entry.snapshot.availability == .available, let next = activeNext ?? entry.snapshot.dailyPrayers.first {
                HStack(spacing: 4) {
                    Image(systemName: "sun.and.horizon.fill")
                        .font(.caption2)
                    Text(next.label.uppercased())
                        .font(.caption2.weight(.bold))
                }
                .foregroundStyle(accentColor)

                Spacer(minLength: 2)

                Text(next.formattedTime)
                    .font(.system(.title, design: .rounded).weight(.bold).monospacedDigit())
                    .minimumScaleFactor(0.8)

                if let target = targetDate, target > entry.date {
                    Text(target, style: .timer)
                        .font(.subheadline.weight(.semibold).monospacedDigit())
                        .foregroundStyle(accentColor)
                }

                Spacer(minLength: 2)

                Text(entry.snapshot.locationName ?? "")
                    .font(.caption2)
                    .foregroundStyle(.secondary)
                    .lineLimit(1)
            } else {
                unavailableView
            }
        }
        .padding(14)
    }

    private var mediumView: some View {
        VStack(alignment: .leading, spacing: 8) {
            if entry.snapshot.availability == .available, let next = activeNext ?? entry.snapshot.dailyPrayers.first {
                HStack {
                    Text(entry.snapshot.locationName ?? "")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(accentColor)
                        .lineLimit(1)
                    Spacer()
                    Text(entry.snapshot.hijriDateLabel ?? "")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }

                HStack(alignment: .center) {
                    Text("\(next.label) \(next.formattedTime)")
                        .font(.title3.weight(.bold).monospacedDigit())
                    Spacer()
                    if let target = targetDate, target > entry.date {
                        Text(target, style: .timer)
                            .font(.headline.weight(.bold).monospacedDigit())
                            .foregroundStyle(accentColor)
                    }
                }

                HStack(spacing: 6) {
                    ForEach(entry.snapshot.dailyPrayers.filter(\.isFard)) { item in
                        let isNext = item.prayerId == next.prayerId
                        VStack(spacing: 2) {
                            Text(item.label)
                                .font(.system(size: 10, weight: isNext ? .bold : .medium))
                                .foregroundStyle(isNext ? accentColor : .secondary)
                            Text(item.formattedTime)
                                .font(.system(size: 11, weight: isNext ? .bold : .semibold).monospacedDigit())
                                .foregroundStyle(isNext ? accentColor : .primary)
                        }
                        .frame(maxWidth: .infinity)
                    }
                }
            } else {
                unavailableView
            }
        }
        .padding(14)
    }

    private var largeView: some View {
        VStack(alignment: .leading, spacing: 10) {
            if entry.snapshot.availability == .available, let next = activeNext ?? entry.snapshot.dailyPrayers.first {
                HStack {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(entry.snapshot.locationName ?? "")
                            .font(.caption.weight(.bold))
                            .foregroundStyle(accentColor)
                            .lineLimit(1)
                        Text(entry.snapshot.hijriDateLabel ?? "")
                            .font(.caption2)
                            .foregroundStyle(.secondary)
                    }
                    Spacer()
                    if let method = entry.snapshot.calculationMethodLabel {
                        Text(method)
                            .font(.caption2.weight(.semibold))
                            .padding(.horizontal, 8)
                            .padding(.vertical, 3)
                            .background(accentColor.opacity(0.14), in: Capsule())
                            .foregroundStyle(accentColor)
                    }
                }

                HStack {
                    Text("\(next.label) • \(next.formattedTime)")
                        .font(.title3.weight(.bold).monospacedDigit())
                    Spacer()
                    if let target = targetDate, target > entry.date {
                        Text(target, style: .timer)
                            .font(.title3.weight(.bold).monospacedDigit())
                            .foregroundStyle(accentColor)
                    }
                }
                .padding(10)
                .background(accentColor.opacity(0.12), in: RoundedRectangle(cornerRadius: 12))

                VStack(spacing: 5) {
                    ForEach(entry.snapshot.dailyPrayers) { item in
                        let isNext = item.prayerId == next.prayerId
                        HStack {
                            Text(item.label)
                                .font(.caption.weight(isNext ? .bold : .medium))
                                .foregroundStyle(isNext ? accentColor : .primary)
                            Spacer()
                            Text(item.formattedTime)
                                .font(.caption.weight(isNext ? .bold : .semibold).monospacedDigit())
                                .foregroundStyle(isNext ? accentColor : .primary)
                        }
                    }
                }

                Spacer(minLength: 2)

                if let sunSum = entry.snapshot.sunSummary, let moonSum = entry.snapshot.moonSummary {
                    Text("\(sunSum)  •  \(moonSum)")
                        .font(.caption2)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            } else {
                unavailableView
            }
        }
        .padding(16)
    }

    private var accessoryCircularView: some View {
        ZStack {
            if let next = activeNext {
                VStack(spacing: 1) {
                    Text(next.label.prefix(3).uppercased())
                        .font(.system(size: 9, weight: .bold))
                    Text(next.formattedTime)
                        .font(.system(size: 13, weight: .bold).monospacedDigit())
                }
            } else {
                Image(systemName: "moon.stars")
            }
        }
    }

    private var accessoryRectangularView: some View {
        VStack(alignment: .leading, spacing: 2) {
            if let next = activeNext {
                Text("NEXT • \(next.label.uppercased())")
                    .font(.caption2.weight(.bold))
                HStack(spacing: 4) {
                    Text(next.formattedTime)
                        .font(.headline.monospacedDigit())
                    if let target = targetDate, target > entry.date {
                        Text(target, style: .timer)
                            .font(.caption.monospacedDigit())
                    }
                }
                Text(entry.snapshot.locationName ?? "")
                    .font(.caption2)
                    .lineLimit(1)
            } else {
                Text("Open AdzanNotif")
                    .font(.caption)
            }
        }
    }

    private var accessoryInlineView: some View {
        Group {
            if let next = activeNext, let target = targetDate, target > entry.date {
                Text("\(next.label) \(next.formattedTime) • \(target, style: .timer)")
            } else {
                Text("AdzanNotif")
            }
        }
    }

    private var unavailableView: some View {
        VStack(alignment: .leading, spacing: 4) {
            Text("AdzanNotif")
                .font(.headline)
            Text("Open app to choose your location.")
                .font(.caption)
                .foregroundStyle(.secondary)
        }
    }
}

private struct MoonWidgetView: View {
    let entry: CelestialEntry
    @Environment(\.widgetFamily) private var family

    var body: some View {
        let nightBg = Color(red: 0.04, green: 0.08, blue: 0.14)
        let gold = Color(red: 0.98, green: 0.76, blue: 0.28)
        let ordinal = entry.snapshot.phaseOrdinal ?? 1
        let illum = entry.snapshot.illuminationPercent ?? 20.0

        Group {
            if entry.snapshot.availability == .available {
                HStack(spacing: 12) {
                    if family == .systemMedium {
                        WidgetMoonOrbView(phaseOrdinal: ordinal, illuminationPercent: illum)
                            .frame(width: 56, height: 56)
                    }
                    VStack(alignment: .leading, spacing: 4) {
                        HStack {
                            Text(entry.snapshot.phaseName ?? "Moon")
                                .font(.subheadline.weight(.bold))
                                .foregroundStyle(.white)
                                .lineLimit(1)
                            Spacer()
                            WidgetMoonOrbView(phaseOrdinal: ordinal, illuminationPercent: illum)
                                .frame(width: 22, height: 22)
                                .opacity(family == .systemMedium ? 0 : 1)
                        }
                        if let sec = entry.snapshot.secondaryLine {
                            Text(sec)
                                .font(.caption2.monospacedDigit())
                                .foregroundStyle(Color.white.opacity(0.72))
                        }
                        Spacer(minLength: 2)
                        Text("\(entry.snapshot.nextEventTitle ?? "Moonrise") \(entry.snapshot.nextEventTimeFormatted ?? "--:--")")
                            .font(.caption.weight(.medium).monospacedDigit())
                            .foregroundStyle(.white)
                        if let ms = entry.snapshot.nextEventEpochMillis {
                            let target = Date(timeIntervalSince1970: Double(ms) / 1000.0)
                            if target > entry.date {
                                Text(target, style: .timer)
                                    .font(.headline.weight(.bold).monospacedDigit())
                                    .foregroundStyle(gold)
                            }
                        }
                    }
                }
            } else {
                Text("Open app for Moon data.")
                    .font(.caption)
                    .foregroundStyle(.white)
            }
        }
        .padding(14)
        .widgetCardBackground(nightBg)
    }
}

private struct SunWidgetView: View {
    let entry: CelestialEntry

    var body: some View {
        let nightBg = Color(red: 0.04, green: 0.08, blue: 0.14)
        let golden = Color(red: 1.0, green: 0.70, blue: 0.28)

        VStack(alignment: .leading, spacing: 6) {
            if entry.snapshot.availability == .available {
                Text(entry.snapshot.phaseName ?? "Daylight")
                    .font(.caption2.weight(.bold))
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(golden, in: Capsule())
                    .foregroundStyle(nightBg)

                Spacer(minLength: 2)

                Text("\(entry.snapshot.nextEventTitle ?? "Sunset") \(entry.snapshot.nextEventTimeFormatted ?? "--:--")")
                    .font(.subheadline.weight(.bold).monospacedDigit())
                    .foregroundStyle(.white)
                    .lineLimit(1)

                if let ms = entry.snapshot.nextEventEpochMillis {
                    let target = Date(timeIntervalSince1970: Double(ms) / 1000.0)
                    if target > entry.date {
                        Text(target, style: .timer)
                            .font(.headline.weight(.bold).monospacedDigit())
                            .foregroundStyle(golden)
                    }
                }

                Spacer(minLength: 2)

                if let sec = entry.snapshot.secondaryLine {
                    Text(sec)
                        .font(.caption2.monospacedDigit())
                        .foregroundStyle(Color.white.opacity(0.75))
                        .lineLimit(1)
                }
            } else {
                Text("Open app for Sun data.")
                    .font(.caption)
                    .foregroundStyle(.white)
            }
        }
        .padding(14)
        .widgetCardBackground(nightBg)
    }
}

private struct WidgetMoonOrbView: View {
    let phaseOrdinal: Int
    let illuminationPercent: Double

    var body: some View {
        Canvas { ctx, size in
            let d = min(size.width, size.height)
            let cx = size.width / 2
            let cy = size.height / 2
            let r = (d / 2) - 1
            let rect = CGRect(x: cx - r, y: cy - r, width: r * 2, height: r * 2)
            let gold = Color(red: 0.98, green: 0.76, blue: 0.28)
            ctx.fill(Path(ellipseIn: rect), with: .color(Color(red: 0.02, green: 0.04, blue: 0.08)))

            let k = min(max(illuminationPercent / 100.0, 0.0), 1.0)
            let isWaxing = phaseOrdinal >= 1 && phaseOrdinal <= 4
            let termRx = r * abs(1.0 - 2.0 * k)

            var lit = Path()
            if k >= 0.99 {
                lit.addEllipse(in: rect)
            } else if k > 0.01 {
                let steps = 32
                for i in 0...steps {
                    let theta = -Double.pi / 2.0 + Double(i) * (.pi / Double(steps))
                    let x = isWaxing ? cx + r * cos(theta) : cx - r * cos(theta)
                    let y = cy + r * sin(theta)
                    if i == 0 { lit.move(to: CGPoint(x: x, y: y)) } else { lit.addLine(to: CGPoint(x: x, y: y)) }
                }
                for i in stride(from: steps, through: 0, by: -1) {
                    let theta = -Double.pi / 2.0 + Double(i) * (.pi / Double(steps))
                    let signX: Double = k < 0.5 ? (isWaxing ? 1.0 : -1.0) : (isWaxing ? -1.0 : 1.0)
                    lit.addLine(to: CGPoint(x: cx + signX * termRx * cos(theta), y: cy + r * sin(theta)))
                }
                lit.closeSubpath()
            }
            ctx.fill(lit, with: .color(gold))
            ctx.stroke(Path(ellipseIn: rect), with: .color(gold.opacity(0.45)), lineWidth: 1)
        }
    }
}

private extension View {
    @ViewBuilder
    func widgetCardBackground(_ color: Color) -> some View {
        if #available(iOSApplicationExtension 17.0, *) {
            self.containerBackground(color, for: .widget)
        } else {
            self.background(color)
        }
    }
}

struct PrayerWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "prayer_widget", provider: PrayerProvider()) { entry in
            PrayerWidgetView(entry: entry)
        }
        .configurationDisplayName("Prayer Times")
        .description("Next prayer countdown and daily timetable calculated offline.")
        .supportedFamilies([
            .systemSmall,
            .systemMedium,
            .systemLarge,
            .accessoryCircular,
            .accessoryRectangular,
            .accessoryInline,
        ])
    }
}

struct MoonWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "moon_widget", provider: MoonProvider()) { entry in
            MoonWidgetView(entry: entry)
        }
        .configurationDisplayName("Moon Phase")
        .description("Live lunar phase illustration, illumination, and moonrise countdown.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

struct SunWidget: Widget {
    var body: some WidgetConfiguration {
        StaticConfiguration(kind: "sun_widget", provider: SunProvider()) { entry in
            SunWidgetView(entry: entry)
        }
        .configurationDisplayName("Solar & Golden Hour")
        .description("Live solar phase badge and countdown to Golden Hour or Sunset.")
        .supportedFamilies([.systemSmall, .systemMedium])
    }
}

@main
struct AdzanNotifWidgets: WidgetBundle {
    var body: some Widget {
        PrayerWidget()
        MoonWidget()
        SunWidget()
    }
}
