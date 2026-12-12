import SwiftUI
import AdzanNotifDomain

public struct HomeView: View {
    @ObservedObject public var store: AdzanAppStore
    @Environment(\.colorScheme) private var colorScheme
    @State private var selectedPrayerForAlertSheet: Prayer?

    public init(store: AdzanAppStore) {
        self.store = store
    }

    public var body: some View {
        NavigationStack {
            ScrollView {
                VStack(spacing: 16) {
                    headerSection
                    notificationWarningBanner
                    if let location = store.settings.selectedLocation, let schedule = store.todaySchedule {
                        nextPrayerHeroCard(location: location, schedule: schedule)
                        telemetryStrip(location: location)
                        prayerListCard(location: location, schedule: schedule)
                    } else {
                        missingLocationCard
                    }
                }
                .padding(.horizontal, 16)
                .padding(.vertical, 12)
            }
            .background(AdzanTheme.background(colorScheme).ignoresSafeArea())
            .navigationTitle(store.strings.tabToday)
            .navigationBarTitleDisplayMode(.large)
            .toolbar {
                ToolbarItemGroup(placement: .topBarTrailing) {
                    locationPillButton
                    actionsMenu
                }
            }
            .sheet(item: $selectedPrayerForAlertSheet) { prayer in
                PrayerAlertSheet(store: store, prayer: prayer)
            }
        }
    }

    private var headerSection: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                if let hijri = store.hijriToday, hijri.year > 0 {
                    Text("\(hijri.day) \(hijri.monthName) \(hijri.year) AH  •  \(formattedGregorianDate)")
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(AdzanTheme.muted(colorScheme))
                } else {
                    Text(formattedGregorianDate)
                        .font(.subheadline.weight(.medium))
                        .foregroundStyle(AdzanTheme.muted(colorScheme))
                }
            }
            Spacer()
        }
    }

    private var locationPillButton: some View {
        Button {
            AdzanHaptics.tap()
            store.isLocationPickerPresented = true
        } label: {
            HStack(spacing: 5) {
                Image(systemName: "location.fill")
                    .font(.caption)
                Text(store.settings.selectedLocation?.name ?? store.strings.chooseLocationTitle)
                    .font(.caption.weight(.semibold))
                    .lineLimit(1)
            }
            .padding(.horizontal, 10)
            .padding(.vertical, 6)
            .background(AdzanTheme.surfaceVariant(colorScheme), in: Capsule())
            .foregroundStyle(AdzanTheme.text(colorScheme))
        }
        .accessibilityLabel("Active location")
    }

    private var actionsMenu: some View {
        Menu {
            Button {
                store.isLocationPickerPresented = true
            } label: {
                Label(store.strings.chooseLocationTitle, systemImage: "map")
            }

            Button {
                Task { await store.detectGpsLocation() }
            } label: {
                Label(store.strings.refreshGps, systemImage: "location.circle")
            }

            Button {
                Task { await store.triggerTestNotificationAndAudio() }
            } label: {
                Label(store.strings.testNotificationAudio, systemImage: "bell.badge")
            }

            Divider()

            Menu(store.settings.language == .indonesian ? "Tema" : "Appearance") {
                ForEach(AppThemeMode.allCases) { mode in
                    Button {
                        store.updateSettings { $0.themeMode = mode }
                    } label: {
                        if store.settings.themeMode == mode {
                            Label(mode.localizedName(language: store.settings.language), systemImage: "checkmark")
                        } else {
                            Text(mode.localizedName(language: store.settings.language))
                        }
                    }
                }
            }

            Menu(store.settings.language == .indonesian ? "Bahasa" : "Language") {
                ForEach(AppLanguage.allCases) { lang in
                    Button {
                        store.updateSettings { $0.language = lang }
                    } label: {
                        if store.settings.language == lang {
                            Label(lang.displayName, systemImage: "checkmark")
                        } else {
                            Text(lang.displayName)
                        }
                    }
                }
            }
        } label: {
            Image(systemName: "ellipsis.circle")
                .font(.title3)
                .frame(minWidth: 44, minHeight: 44)
        }
        .accessibilityLabel("More actions")
    }

    @ViewBuilder
    private var notificationWarningBanner: some View {
        if store.notificationScheduler.authState == .denied {
            HStack(spacing: 12) {
                Image(systemName: "bell.slash.fill")
                    .foregroundStyle(AdzanTheme.secondary(colorScheme))
                VStack(alignment: .leading, spacing: 2) {
                    Text(store.strings.notificationsOffTitle)
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(AdzanTheme.text(colorScheme))
                    Text(store.strings.notificationsOffBody)
                        .font(.caption)
                        .foregroundStyle(AdzanTheme.muted(colorScheme))
                }
                Spacer()
                Button(store.strings.openIosSettings) {
                    if let url = URL(string: UIApplication.openSettingsURLString) {
                        UIApplication.shared.open(url)
                    }
                }
                .font(.caption.weight(.semibold))
            }
            .padding(12)
            .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 14))
            .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.border(colorScheme), lineWidth: 1))
        }
    }

    private func nextPrayerHeroCard(location: LocationInfo, schedule: PrayerTimes) -> some View {
        let next = store.nextPrayerInfo()
        let nextName = next?.prayer.localizedName(language: store.settings.language) ?? Prayer.fajr.localizedName(language: store.settings.language)
        let targetDate = next?.date ?? schedule.fajr
        let targetTime = DiscreteEventPlanner.formatTime(targetDate, timeZone: location.timeZone)
        let config = next.map { store.alarms.config(for: $0.prayer) }

        return VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(store.strings.nextPrayerLabel)
                    .font(.caption.weight(.bold))
                    .foregroundStyle(AdzanTheme.onPrimaryContainer(colorScheme).opacity(0.85))
                Spacer()
                Text(store.settings.calculationMethod.shortName)
                    .font(.caption2.weight(.semibold))
                    .padding(.horizontal, 9)
                    .padding(.vertical, 4)
                    .background(AdzanTheme.surface(colorScheme), in: Capsule())
                    .foregroundStyle(AdzanTheme.primary(colorScheme))
            }

            HStack(alignment: .center, spacing: 12) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(nextName)
                        .font(.title.weight(.bold))
                        .foregroundStyle(AdzanTheme.onPrimaryContainer(colorScheme))
                    Text(targetTime)
                        .font(.headline.monospacedDigit())
                        .foregroundStyle(AdzanTheme.onPrimaryContainer(colorScheme).opacity(0.85))
                }
                Spacer()
                VStack(alignment: .center, spacing: 2) {
                    Text(targetDate, style: .timer)
                        .font(.title2.weight(.bold).monospacedDigit())
                        .foregroundStyle(AdzanTheme.primary(colorScheme))
                        .multilineTextAlignment(.center)
                    Text(store.strings.remainingLabel)
                        .font(.caption2.weight(.medium))
                        .foregroundStyle(AdzanTheme.muted(colorScheme))
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 14))
            }

            if let config, config.isEnabled {
                let preText = config.preReminderMinutes > 0
                    ? (store.settings.language == .indonesian
                        ? "Pengingat -\(config.preReminderMinutes)m"
                        : "Pre-reminder -\(config.preReminderMinutes)m")
                    : (store.settings.language == .indonesian ? "Adzan aktif" : "Alert active")
                Text("\(preText)  •  \(config.adhanVoice.localizedTitle(language: store.settings.language))")
                    .font(.caption)
                    .foregroundStyle(AdzanTheme.onPrimaryContainer(colorScheme).opacity(0.85))
                    .lineLimit(1)
            }
        }
        .padding(18)
        .background(AdzanTheme.primaryContainer(colorScheme), in: RoundedRectangle(cornerRadius: 20))
        .overlay(
            RoundedRectangle(cornerRadius: 20)
                .stroke(AdzanTheme.primary(colorScheme).opacity(0.28), lineWidth: 1)
        )
    }

    private func telemetryStrip(location: LocationInfo) -> some View {
        HStack(spacing: 12) {
            Button {
                store.selectedTab = .qibla
            } label: {
                VStack(alignment: .leading, spacing: 3) {
                    Text(store.strings.tabQibla)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AdzanTheme.muted(colorScheme))
                    if let q = store.qibla {
                        Text("\(String(format: "%.1f", q.direction))° \(q.compassPoint)")
                            .font(.subheadline.weight(.bold).monospacedDigit())
                            .foregroundStyle(AdzanTheme.primary(colorScheme))
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.border(colorScheme), lineWidth: 1))
            }
            .buttonStyle(.plain)

            Button {
                store.selectedTab = .observatory
            } label: {
                VStack(alignment: .leading, spacing: 3) {
                    Text(store.sunInfo?.currentPhase.localizedName(language: store.settings.language) ?? store.strings.tabObservatory)
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(AdzanTheme.astroGoldenHour)
                    if let ghStart = store.sunInfo?.eveningGoldenHourStartMillis,
                       let ghEnd = store.sunInfo?.eveningGoldenHourEndMillis {
                        let s = DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(ghStart) / 1000.0), timeZone: location.timeZone)
                        let e = DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(ghEnd) / 1000.0), timeZone: location.timeZone)
                        Text("Golden \(s)–\(e)")
                            .font(.subheadline.weight(.bold).monospacedDigit())
                            .foregroundStyle(AdzanTheme.astroStarWhite)
                    } else if let moon = store.moonInfo {
                        Text("\(moon.phase.localizedName(language: store.settings.language)) \(Int(moon.illuminationPercent.rounded()))%")
                            .font(.subheadline.weight(.bold))
                            .foregroundStyle(AdzanTheme.astroStarWhite)
                    }
                }
                .frame(maxWidth: .infinity, alignment: .leading)
                .padding(12)
                .background(AdzanTheme.astroSurface, in: RoundedRectangle(cornerRadius: 14))
                .overlay(RoundedRectangle(cornerRadius: 14).stroke(AdzanTheme.astroBorder, lineWidth: 1))
            }
            .buttonStyle(.plain)
        }
    }

    private func prayerListCard(location: LocationInfo, schedule: PrayerTimes) -> some View {
        let nextPrayer = store.nextPrayerInfo()?.prayer
        return VStack(spacing: 8) {
            ForEach(Prayer.dailyDisplayOrder) { prayer in
                let time = schedule.time(for: prayer)
                let formatted = DiscreteEventPlanner.formatTime(time, timeZone: location.timeZone)
                let isNext = prayer == nextPrayer
                let isAlertable = Prayer.alertablePrayers.contains(prayer)
                let cfg = store.alarms.config(for: prayer)

                HStack(spacing: 12) {
                    Image(systemName: prayer.sfSymbolName)
                        .font(.body)
                        .foregroundStyle(isNext ? AdzanTheme.primary(colorScheme) : AdzanTheme.muted(colorScheme))
                        .frame(width: 24)

                    VStack(alignment: .leading, spacing: 2) {
                        HStack(spacing: 6) {
                            Text(prayer.localizedName(language: store.settings.language))
                                .font(.body.weight(isNext ? .semibold : .medium))
                                .foregroundStyle(AdzanTheme.text(colorScheme))
                            if isNext {
                                Text(store.settings.language == .indonesian ? "Berikutnya" : "Next")
                                    .font(.caption2.weight(.bold))
                                    .padding(.horizontal, 7)
                                    .padding(.vertical, 2)
                                    .background(AdzanTheme.primary(colorScheme), in: Capsule())
                                    .foregroundStyle(AdzanTheme.onPrimary(colorScheme))
                            }
                        }
                        if isAlertable && cfg.isEnabled {
                            let modeLabel = cfg.soundType.localizedName(language: store.settings.language)
                            let rem = cfg.preReminderMinutes > 0 ? " • -\(cfg.preReminderMinutes)m" : ""
                            Text("\(modeLabel)\(rem)")
                                .font(.caption2)
                                .foregroundStyle(AdzanTheme.muted(colorScheme))
                        }
                    }

                    Spacer()

                    Text(formatted)
                        .font(.body.weight(.semibold).monospacedDigit())
                        .foregroundStyle(AdzanTheme.text(colorScheme))

                    if isAlertable {
                        Button {
                            selectedPrayerForAlertSheet = prayer
                        } label: {
                            Image(systemName: cfg.isEnabled ? "bell.fill" : "bell.slash")
                                .font(.subheadline)
                                .foregroundStyle(cfg.isEnabled ? AdzanTheme.primary(colorScheme) : AdzanTheme.muted(colorScheme))
                                .frame(width: 44, height: 36)
                        }
                        .accessibilityLabel("\(prayer.localizedName(language: store.settings.language)) notification settings")
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 8)
                .background(
                    isNext ? AdzanTheme.primaryContainer(colorScheme).opacity(0.65) : AdzanTheme.surface(colorScheme),
                    in: RoundedRectangle(cornerRadius: 14)
                )
                .overlay(
                    RoundedRectangle(cornerRadius: 14)
                        .stroke(isNext ? AdzanTheme.primary(colorScheme) : AdzanTheme.border(colorScheme), lineWidth: 1)
                )
            }
        }
    }

    private var missingLocationCard: some View {
        VStack(alignment: .leading, spacing: 12) {
            Text(store.strings.chooseLocationTitle)
                .font(.title3.weight(.bold))
                .foregroundStyle(AdzanTheme.text(colorScheme))
            Text(store.strings.chooseLocationPrompt)
                .font(.subheadline)
                .foregroundStyle(AdzanTheme.muted(colorScheme))
            HStack(spacing: 12) {
                Button(store.strings.chooseLocationTitle) {
                    store.isLocationPickerPresented = true
                }
                .buttonStyle(.borderedProminent)
                .tint(AdzanTheme.primary(colorScheme))

                Button(store.strings.useMyLocation) {
                    Task { await store.detectGpsLocation() }
                }
                .buttonStyle(.bordered)
            }
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(AdzanTheme.surface(colorScheme), in: RoundedRectangle(cornerRadius: 18))
        .overlay(RoundedRectangle(cornerRadius: 18).stroke(AdzanTheme.border(colorScheme), lineWidth: 1))
    }

    private var formattedGregorianDate: String {
        let f = DateFormatter()
        f.locale = Locale(identifier: store.settings.language == .indonesian ? "id_ID" : "en_US")
        if let tz = store.settings.selectedLocation?.timeZone {
            f.timeZone = tz
        }
        f.dateStyle = .medium
        return f.string(from: Date())
    }
}

private struct PrayerAlertSheet: View {
    @ObservedObject var store: AdzanAppStore
    let prayer: Prayer
    @Environment(\.dismiss) private var dismiss

    var body: some View {
        let cfg = store.alarms.config(for: prayer)
        NavigationStack {
            Form {
                Section(prayer.localizedName(language: store.settings.language)) {
                    Toggle(store.settings.language == .indonesian ? "Aktifkan Pengingat" : "Enable Alert", isOn: Binding(
                        get: { cfg.isEnabled },
                        set: { enabled in
                            store.updateAlarms {
                                var next = cfg
                                next.isEnabled = enabled
                                $0.update(next)
                            }
                        }
                    ))

                    Picker(store.settings.language == .indonesian ? "Mode Suara" : "Alert Mode", selection: Binding(
                        get: { cfg.soundType },
                        set: { mode in
                            store.updateAlarms {
                                var next = cfg
                                next.soundType = mode
                                $0.update(next)
                            }
                        }
                    )) {
                        ForEach(AdhanSoundType.allCases) { type in
                            Text(type.localizedName(language: store.settings.language)).tag(type)
                        }
                    }

                    Picker(store.settings.language == .indonesian ? "Suara Adzan" : "Adhan Voice", selection: Binding(
                        get: { cfg.adhanVoice },
                        set: { voice in
                            store.updateAlarms {
                                var next = cfg
                                next.adhanVoice = voice
                                $0.update(next)
                            }
                        }
                    )) {
                        ForEach(AdhanVoice.allCases) { voice in
                            Text(voice.localizedTitle(language: store.settings.language)).tag(voice)
                        }
                    }

                    Picker(store.settings.language == .indonesian ? "Pengingat Sebelumnya" : "Pre-Adhan Reminder", selection: Binding(
                        get: { cfg.preReminderMinutes },
                        set: { mins in
                            store.updateAlarms {
                                var next = cfg
                                next.preReminderMinutes = mins
                                $0.update(next)
                            }
                        }
                    )) {
                        Text(store.settings.language == .indonesian ? "Mati" : "Off").tag(0)
                        Text("5 min").tag(5)
                        Text("10 min").tag(10)
                        Text("15 min").tag(15)
                        Text("30 min").tag(30)
                    }
                }

                Section {
                    Button(store.settings.language == .indonesian ? "Putar Pratinjau" : "Preview Sound") {
                        store.audioService.play(
                            voice: cfg.adhanVoice,
                            customAudioPath: cfg.customAudioPath,
                            title: cfg.adhanVoice.localizedTitle(language: store.settings.language)
                        )
                    }
                }
            }
            .navigationTitle(prayer.localizedName(language: store.settings.language))
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { dismiss() }
                }
            }
        }
        .presentationDetents([.medium])
    }
}
