import SwiftUI
import AdzanNotifDomain

public struct ScheduleView: View {
    @ObservedObject public var store: AdzanAppStore
    @Environment(\.colorScheme) private var colorScheme

    public init(store: AdzanAppStore) {
        self.store = store
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 12) {
                monthSwitcherBar
                if let location = store.settings.selectedLocation, !store.monthSchedule.isEmpty {
                    let todayComp = DateComponentsInput.from(date: Date(), in: location.timeZone)
                    ScrollView {
                        LazyVStack(spacing: 8) {
                            ForEach(store.monthSchedule, id: \.dateComponents.day) { day in
                                dayRow(day: day, location: location, isToday: day.dateComponents == todayComp)
                            }
                        }
                        .padding(.horizontal, 16)
                        .padding(.bottom, 16)
                    }
                } else {
                    Spacer()
                    Text(store.strings.chooseLocationPrompt)
                        .font(.subheadline)
                        .foregroundStyle(AdzanTheme.muted(colorScheme))
                        .multilineTextAlignment(.center)
                        .padding()
                    Spacer()
                }
            }
            .background(AdzanTheme.background(colorScheme).ignoresSafeArea())
            .navigationTitle(store.strings.scheduleTitle)
            .toolbar {
                if let exportText = buildShareText() {
                    ToolbarItem(placement: .topBarTrailing) {
                        ShareLink(item: exportText) {
                            Image(systemName: "square.and.arrow.up")
                                .frame(minWidth: 44, minHeight: 44)
                        }
                        .accessibilityLabel("Share monthly schedule")
                    }
                }
            }
        }
    }

    private var monthSwitcherBar: some View {
        HStack {
            Button {
                AdzanHaptics.tap()
                store.shiftScheduleMonth(by: -1)
            } label: {
                Image(systemName: "chevron.left")
                    .font(.body.weight(.semibold))
                    .frame(width: 44, height: 36)
            }

            Spacer()

            Button {
                if store.scheduleMonthOffset != 0 {
                    store.shiftScheduleMonth(by: -store.scheduleMonthOffset)
                }
            } label: {
                Text(store.formattedMonthYear(offset: store.scheduleMonthOffset))
                    .font(.headline)
                    .foregroundStyle(AdzanTheme.text(colorScheme))
            }

            Spacer()

            Button {
                AdzanHaptics.tap()
                store.shiftScheduleMonth(by: 1)
            } label: {
                Image(systemName: "chevron.right")
                    .font(.body.weight(.semibold))
                    .frame(width: 44, height: 36)
            }
        }
        .padding(.horizontal, 12)
        .padding(.vertical, 6)
        .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 12))
        .overlay(RoundedRectangle(cornerRadius: 12).stroke(AdzanTheme.border(colorScheme), lineWidth: 1))
        .padding(.horizontal, 16)
        .padding(.top, 8)
    }

    private func dayRow(day: PrayerTimes, location: LocationInfo, isToday: Bool) -> some View {
        let tz = location.timeZone
        let dc = day.dateComponents
        let noonMillis = Int64(((dc.utcMidnightDate()?.timeIntervalSince1970 ?? 0) + 12 * 3600) * 1000.0)
        let hijri = store.astronomyCalculator.getHijriDate(gregorianEpochMillis: noonMillis, timeZoneId: location.timeZoneId)

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                Text(String(format: "%02d %@ • %d %@", dc.day, monthShortName(dc.month), hijri.day, hijri.monthName))
                    .font(.subheadline.weight(isToday ? .bold : .semibold))
                    .foregroundStyle(isToday ? AdzanTheme.primary(colorScheme) : AdzanTheme.text(colorScheme))
                Spacer()
                if isToday {
                    Text(store.settings.language == .indonesian ? "Hari Ini" : "Today")
                        .font(.caption2.weight(.bold))
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(AdzanTheme.primary(colorScheme), in: Capsule())
                        .foregroundStyle(AdzanTheme.onPrimary(colorScheme))
                }
            }

            HStack {
                miniTime(Prayer.fajr.shortWidgetLabel(language: store.settings.language), DiscreteEventPlanner.formatTime(day.fajr, timeZone: tz))
                Spacer()
                miniTime(Prayer.dhuhr.shortWidgetLabel(language: store.settings.language), DiscreteEventPlanner.formatTime(day.dhuhr, timeZone: tz))
                Spacer()
                miniTime(Prayer.asr.shortWidgetLabel(language: store.settings.language), DiscreteEventPlanner.formatTime(day.asr, timeZone: tz))
                Spacer()
                miniTime(Prayer.maghrib.shortWidgetLabel(language: store.settings.language), DiscreteEventPlanner.formatTime(day.maghrib, timeZone: tz), highlight: isToday)
                Spacer()
                miniTime(Prayer.isha.shortWidgetLabel(language: store.settings.language), DiscreteEventPlanner.formatTime(day.isha, timeZone: tz))
            }
        }
        .padding(12)
        .background(isToday ? AdzanTheme.primaryContainer(colorScheme).opacity(0.6) : AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 14))
        .overlay(
            RoundedRectangle(cornerRadius: 14)
                .stroke(isToday ? AdzanTheme.primary(colorScheme) : AdzanTheme.border(colorScheme), lineWidth: 1)
        )
    }

    private func miniTime(_ title: String, _ value: String, highlight: Bool = false) -> some View {
        VStack(spacing: 2) {
            Text(title)
                .font(.caption2)
                .foregroundStyle(AdzanTheme.muted(colorScheme))
            Text(value)
                .font(.caption.weight(.semibold).monospacedDigit())
                .foregroundStyle(highlight ? AdzanTheme.primary(colorScheme) : AdzanTheme.text(colorScheme))
        }
    }

    private func monthShortName(_ month: Int) -> String {
        let names = ["Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"]
        return (1...12).contains(month) ? names[month - 1] : ""
    }

    private func buildShareText() -> String? {
        guard let loc = store.settings.selectedLocation, !store.monthSchedule.isEmpty else { return nil }
        let tz = loc.timeZone
        var lines = [
            "AdzanNotif — \(loc.shortLabel) (\(store.formattedMonthYear(offset: store.scheduleMonthOffset)))",
            "Method: \(store.settings.calculationMethod.organizationName)",
            "Date,Fajr,Sunrise,Dhuhr,Asr,Maghrib,Isha",
        ]
        for day in store.monthSchedule {
            let dc = day.dateComponents
            lines.append(
                String(
                    format: "%04d-%02d-%02d,%@,%@,%@,%@,%@,%@",
                    dc.year, dc.month, dc.day,
                    DiscreteEventPlanner.formatTime(day.fajr, timeZone: tz),
                    DiscreteEventPlanner.formatTime(day.sunrise, timeZone: tz),
                    DiscreteEventPlanner.formatTime(day.dhuhr, timeZone: tz),
                    DiscreteEventPlanner.formatTime(day.asr, timeZone: tz),
                    DiscreteEventPlanner.formatTime(day.maghrib, timeZone: tz),
                    DiscreteEventPlanner.formatTime(day.isha, timeZone: tz)
                )
            )
        }
        return lines.joined(separator: "\n")
    }
}
