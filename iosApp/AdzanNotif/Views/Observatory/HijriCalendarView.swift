import SwiftUI
import AdzanNotifDomain

public struct HijriCalendarView: View {
    @ObservedObject public var store: AdzanAppStore
    @State private var selectedDay: CalendarDay?

    public init(store: AdzanAppStore) {
        self.store = store
    }

    private var isId: Bool { store.settings.language == .indonesian }

    public var body: some View {
        ScrollView {
            VStack(spacing: 12) {
                headerBar
                weekdayHeader
                calendarGrid
                if let first = store.monthCalendarDays.first(where: { $0.isToday }) ?? store.monthCalendarDays.first {
                    selectedDaySummary(day: first)
                }
            }
            .padding(16)
        }
        .background(AdzanTheme.astroBgDeep)
        .sheet(item: $selectedDay) { day in
            CalendarDayDetailSheet(store: store, day: day)
        }
    }

    private var headerBar: some View {
        let hijriHeader = store.monthCalendarDays.first.map { "\($0.hijriMonthName) \($0.hijriYear) AH" } ?? ""
        return HStack {
            Button {
                AdzanHaptics.tap()
                store.shiftHijriMonth(by: -1)
            } label: {
                Image(systemName: "chevron.left")
                    .font(.body.weight(.bold))
                    .foregroundStyle(AdzanTheme.astroMoonGold)
                    .frame(width: 44, height: 36)
            }

            Spacer()

            VStack(spacing: 2) {
                Text(store.formattedMonthYear(offset: store.hijriMonthOffset))
                    .font(.headline.weight(.bold))
                    .foregroundStyle(AdzanTheme.astroStarWhite)
                Text(hijriHeader)
                    .font(.caption.weight(.medium))
                    .foregroundStyle(AdzanTheme.astroMoonGold)
            }

            Spacer()

            Button {
                AdzanHaptics.tap()
                store.shiftHijriMonth(by: 1)
            } label: {
                Image(systemName: "chevron.right")
                    .font(.body.weight(.bold))
                    .foregroundStyle(AdzanTheme.astroMoonGold)
                    .frame(width: 44, height: 36)
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 8)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private var weekdayHeader: some View {
        let symbols = ["Sun", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat"]
        return HStack(spacing: 6) {
            ForEach(symbols, id: \.self) { s in
                Text(s)
                    .font(.caption2.weight(.semibold))
                    .foregroundStyle(AdzanTheme.astroMuted)
                    .frame(maxWidth: .infinity)
            }
        }
    }

    private var calendarGrid: some View {
        let leadingBlanks = leadingEmptySlots()
        let totalItems = leadingBlanks + store.monthCalendarDays.count

        return LazyVGrid(columns: Array(repeating: GridItem(.flexible(), spacing: 6), count: 7), spacing: 6) {
            ForEach(0..<totalItems, id: \.self) { idx in
                if idx < leadingBlanks {
                    Color.clear.frame(height: 58)
                } else {
                    let day = store.monthCalendarDays[idx - leadingBlanks]
                    dayCell(day)
                }
            }
        }
    }

    private func dayCell(_ day: CalendarDay) -> some View {
        let showMoonIcon = day.isFullMoon || day.isNewMoon || day.moonPhase == .firstQuarter || day.moonPhase == .lastQuarter
        return Button {
            AdzanHaptics.tap()
            selectedDay = day
        } label: {
            VStack(spacing: 3) {
                HStack(spacing: 2) {
                    Text("\(day.gregorianDay)")
                        .font(.subheadline.weight(day.isToday ? .bold : .semibold).monospacedDigit())
                        .foregroundStyle(day.isToday ? .white : AdzanTheme.astroStarWhite)
                    if showMoonIcon {
                        Circle()
                            .fill(day.isNewMoon ? AdzanTheme.astroMuted : AdzanTheme.astroMoonGold)
                            .frame(width: 6, height: 6)
                    }
                }
                Text("\(day.hijriDay)")
                    .font(.caption2.monospacedDigit())
                    .foregroundStyle(day.isToday ? AdzanTheme.astroMoonGold : AdzanTheme.astroMuted)

                HStack(spacing: 2) {
                    prayerDot(store.alarms.fajr.isEnabled, AdzanTheme.darkPrimary)
                    prayerDot(store.alarms.dhuhr.isEnabled, AdzanTheme.astroMoonGold)
                    prayerDot(store.alarms.asr.isEnabled, AdzanTheme.astroTwilightCivil)
                    prayerDot(store.alarms.maghrib.isEnabled, AdzanTheme.astroSunAmber)
                    prayerDot(store.alarms.isha.isEnabled, AdzanTheme.astroMuted)
                }
            }
            .frame(maxWidth: .infinity)
            .frame(height: 58)
            .background(day.isToday ? AdzanTheme.darkPrimaryContainer : AdzanTheme.astroBgMid, in: RoundedRectangle(cornerRadius: 10))
            .overlay(alignment: .top) {
                if day.goldenHourMorningStartMillis != nil {
                    Rectangle()
                        .fill(AdzanTheme.astroGoldenHour.opacity(0.85))
                        .frame(height: 2)
                        .clipShape(RoundedRectangle(cornerRadius: 2))
                }
            }
            .overlay(
                RoundedRectangle(cornerRadius: 10)
                    .stroke(day.isToday ? AdzanTheme.darkPrimary : AdzanTheme.astroBorder, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
    }

    private func prayerDot(_ enabled: Bool, _ color: Color) -> some View {
        Circle()
            .fill(enabled ? color : color.opacity(0.2))
            .frame(width: 3.5, height: 3.5)
    }

    private func selectedDaySummary(day: CalendarDay) -> some View {
        let tz = store.settings.selectedLocation?.timeZone ?? .current
        return VStack(alignment: .leading, spacing: 6) {
            Text("\(day.gregorianDay) • \(day.hijriDay) \(day.hijriMonthName) \(day.hijriYear) AH")
                .font(.subheadline.weight(.bold))
                .foregroundStyle(AdzanTheme.astroMoonGold)
            if let p = day.prayerTimes {
                Text(
                    "Fajr \(DiscreteEventPlanner.formatTime(p.fajr, timeZone: tz)) • Dhuhr \(DiscreteEventPlanner.formatTime(p.dhuhr, timeZone: tz)) • Asr \(DiscreteEventPlanner.formatTime(p.asr, timeZone: tz))"
                )
                .font(.caption.monospacedDigit())
                .foregroundStyle(AdzanTheme.astroStarWhite)
                Text(
                    "Maghrib \(DiscreteEventPlanner.formatTime(p.maghrib, timeZone: tz)) • Isha \(DiscreteEventPlanner.formatTime(p.isha, timeZone: tz))"
                )
                .font(.caption.monospacedDigit())
                .foregroundStyle(AdzanTheme.darkPrimary)
            }
            Text("\(day.moonPhase.localizedName(language: store.settings.language)) (\(Int(day.moonIlluminationPercent.rounded()))%)")
                .font(.caption)
                .foregroundStyle(AdzanTheme.astroGoldenHour)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(14)
        .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 14))
        .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.astroBorder, lineWidth: 1))
    }

    private func leadingEmptySlots() -> Int {
        guard let first = store.monthCalendarDays.first,
              let tz = store.settings.selectedLocation?.timeZone else { return 0 }
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz
        let d = Date(timeIntervalSince1970: Double(first.gregorianEpochMillis) / 1000.0)
        return max(0, cal.component(.weekday, from: d) - 1)
    }
}

private struct CalendarDayDetailSheet: View {
    @ObservedObject var store: AdzanAppStore
    let day: CalendarDay
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let tz = store.settings.selectedLocation?.timeZone ?? .current
        NavigationStack {
            List {
                Section("\(day.hijriDay) \(day.hijriMonthName) \(day.hijriYear) AH") {
                    if let p = day.prayerTimes {
                        ForEach(Prayer.dailyDisplayOrder) { prayer in
                            HStack {
                                Text(prayer.localizedName(language: store.settings.language))
                                Spacer()
                                Text(DiscreteEventPlanner.formatTime(p.time(for: prayer), timeZone: tz))
                                    .monospacedDigit()
                            }
                        }
                    }
                }
                Section("Sky Events") {
                    if let sunrise = day.sunriseMillis {
                        HStack {
                            Text("Sunrise")
                            Spacer()
                            Text(DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(sunrise) / 1000.0), timeZone: tz))
                                .monospacedDigit()
                        }
                    }
                    if let sunset = day.sunsetMillis {
                        HStack {
                            Text("Sunset")
                            Spacer()
                            Text(DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(sunset) / 1000.0), timeZone: tz))
                                .monospacedDigit()
                        }
                    }
                    HStack {
                        Text("Moon Phase")
                        Spacer()
                        Text("\(day.moonPhase.localizedName(language: store.settings.language)) (\(Int(day.moonIlluminationPercent.rounded()))%)")
                    }
                }
            }
            .navigationTitle("\(day.gregorianDay)/\(day.gregorianMonth)/\(day.gregorianYear)")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium, .large])
    }
}
