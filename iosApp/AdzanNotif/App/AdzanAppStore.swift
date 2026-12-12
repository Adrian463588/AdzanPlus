import Foundation
import SwiftUI
import AdzanNotifDomain

public enum AppTab: String, CaseIterable, Identifiable {
    case today
    case schedule
    case qibla
    case observatory
    case hijri
    case settings

    public var id: String { rawValue }

    public static let iPhoneTabs: [AppTab] = [.today, .schedule, .qibla, .observatory, .settings]
    public static let iPadSidebarTabs: [AppTab] = [.today, .schedule, .qibla, .observatory, .hijri, .settings]

    public func title(strings: AdzanStrings) -> String {
        switch self {
        case .today: return strings.tabToday
        case .schedule: return strings.tabSchedule
        case .qibla: return strings.tabQibla
        case .observatory: return strings.tabObservatory
        case .hijri: return strings.tabHijri
        case .settings: return strings.tabSettings
        }
    }

    public var systemImage: String {
        switch self {
        case .today: return "sun.and.horizon.fill"
        case .schedule: return "calendar"
        case .qibla: return "safari.fill"
        case .observatory: return "sparkles"
        case .hijri: return "moon.stars.fill"
        case .settings: return "gearshape.fill"
        }
    }
}

public enum ObservatorySection: String, CaseIterable, Identifiable {
    case dashboard
    case sun
    case moon
    case starMap
    case hijri

    public var id: String { rawValue }

    public func label(strings: AdzanStrings) -> String {
        switch self {
        case .dashboard: return strings.language == .indonesian ? "Ringkasan" : "Overview"
        case .sun: return strings.solarArcTitle
        case .moon: return strings.moonDetailTitle
        case .starMap: return strings.starMapTitle
        case .hijri: return strings.hijriCalendarTitle
        }
    }
}

@MainActor
public final class AdzanAppStore: ObservableObject {
    @Published public var selectedTab: AppTab = .today
    @Published public var observatorySection: ObservatorySection = .dashboard
    @Published public var isLocationPickerPresented: Bool = false

    @Published public private(set) var settings: UserSettings
    @Published public private(set) var alarms: AllAlarmSettings
    @Published public private(set) var todaySchedule: PrayerTimes?
    @Published public private(set) var tomorrowSchedule: PrayerTimes?
    @Published public private(set) var qibla: Qibla?
    @Published public private(set) var hijriToday: HijriDate?
    @Published public private(set) var sunInfo: SunInfo?
    @Published public private(set) var moonInfo: MoonInfo?
    @Published public private(set) var sunArcSamples: [SunArcSample] = []
    @Published public private(set) var moonCycle: [MoonCycleDay] = []
    @Published public private(set) var starMapData: StarMapData?
    @Published public private(set) var starMapHourOffset: Double = 0.0

    @Published public var scheduleMonthOffset: Int = 0
    @Published public private(set) var monthSchedule: [PrayerTimes] = []
    @Published public var hijriMonthOffset: Int = 0
    @Published public private(set) var monthCalendarDays: [CalendarDay] = []

    @Published public private(set) var statusBannerMessage: String?

    public let snapshotStore: AppGroupSnapshotStore
    public let astronomyCalculator: AstronomyCalculator
    public let locationService: LocationService
    public let notificationScheduler: NotificationScheduler
    public let audioService: AdhanAudioService

    public init(
        snapshotStore: AppGroupSnapshotStore = AppGroupSnapshotStore(),
        astronomyCalculator: AstronomyCalculator = AstronomyCalculator(),
        locationService: LocationService? = nil,
        notificationScheduler: NotificationScheduler? = nil,
        audioService: AdhanAudioService? = nil
    ) {
        self.snapshotStore = snapshotStore
        self.astronomyCalculator = astronomyCalculator
        self.locationService = locationService ?? LocationService()
        self.notificationScheduler = notificationScheduler ?? NotificationScheduler()
        self.audioService = audioService ?? AdhanAudioService()
        self.settings = snapshotStore.loadUserSettings()
        self.alarms = snapshotStore.loadAlarmSettings()

        configureNotificationCallbacks()
        recalculateAll(now: Date(), syncNotifications: false)
    }

    public var strings: AdzanStrings { AdzanStrings(settings.language) }

    public var preferredColorScheme: ColorScheme? {
        switch settings.themeMode {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }

    public func onAppLaunchOrForeground() {
        notificationScheduler.configureCategories()
        Task {
            await notificationScheduler.refreshAuthorizationStatus()
            recalculateAll(now: Date(), syncNotifications: true)
        }
    }

    public func handleSystemTimeOrTimezoneChange() {
        recalculateAll(now: Date(), syncNotifications: true)
    }

    public func performBackgroundRefresh() async -> Bool {
        recalculateAll(now: Date(), syncNotifications: false)
        _ = await notificationScheduler.syncRollingSchedule(
            now: Date(),
            location: settings.selectedLocation,
            settings: settings,
            alarms: alarms,
            astronomyCalculator: astronomyCalculator
        )
        BackgroundRefreshService.scheduleNextRefresh(targetDate: notificationScheduler.lastScheduledRefreshDate)
        BackgroundRefreshService.reloadWidgets()
        return true
    }

    public func updateLocation(_ location: LocationInfo) {
        settings.selectedLocation = location
        settings.profileRevision += 1
        persistAndRefresh()
        statusBannerMessage = nil
    }

    public func clearLocation() {
        settings.selectedLocation = nil
        settings.profileRevision += 1
        persistAndRefresh()
    }

    public func detectGpsLocation() async {
        if let loc = await locationService.requestCurrentLocation() {
            updateLocation(loc)
            AdzanHaptics.success()
        }
    }

    public func updateSettings(_ mutate: (inout UserSettings) -> Void) {
        mutate(&settings)
        settings.profileRevision += 1
        persistAndRefresh()
    }

    public func updateCalculationMethod(_ method: CalculationMethod) {
        updateSettings { s in
            s.calculationMethod = method
            if method == .kemenagRI {
                s.ihtiyatMinutes = 2
                s.fajrAdjustment = 2
                s.dhuhrAdjustment = 2
                s.asrAdjustment = 2
                s.maghribAdjustment = 2
                s.ishaAdjustment = 2
            } else if method != .custom {
                s.ihtiyatMinutes = 0
                s.fajrAdjustment = 0
                s.dhuhrAdjustment = 0
                s.asrAdjustment = 0
                s.maghribAdjustment = 0
                s.ishaAdjustment = 0
            }
        }
    }

    public func updateAlarms(_ mutate: (inout AllAlarmSettings) -> Void) {
        mutate(&alarms)
        settings.profileRevision += 1
        snapshotStore.saveUserSettings(settings)
        snapshotStore.saveAlarmSettings(alarms)
        syncScheduleAndWidgets()
    }

    public func togglePrayerNotification(_ prayer: Prayer) {
        updateAlarms { all in
            var cfg = all.config(for: prayer)
            cfg.isEnabled.toggle()
            all.update(cfg)
        }
        AdzanHaptics.tap()
    }

    public func updateStarMapOffset(_ hours: Double) {
        starMapHourOffset = hours
        guard let location = settings.selectedLocation else { return }
        let targetMs = Int64((Date().timeIntervalSince1970 + hours * 3600.0) * 1000.0)
        starMapData = astronomyCalculator.getStarMapData(location: location, epochMillis: targetMs)
    }

    public func shiftScheduleMonth(by delta: Int) {
        scheduleMonthOffset += delta
        recalculateMonthSchedules(now: Date())
    }

    public func shiftHijriMonth(by delta: Int) {
        hijriMonthOffset += delta
        recalculateMonthSchedules(now: Date())
    }

    public func triggerTestNotificationAndAudio() async {
        let locName = settings.selectedLocation?.name ?? "AdzanNotif"
        let voice = alarms.maghrib.adhanVoice
        let scheduled = await notificationScheduler.scheduleTestNotification(
            locationName: locName,
            voice: voice,
            language: settings.language
        )
        audioService.play(
            voice: voice,
            customAudioPath: alarms.maghrib.customAudioPath,
            title: voice.localizedTitle(language: settings.language)
        )
        if !scheduled {
            statusBannerMessage = strings.notificationsOffBody
        } else {
            statusBannerMessage = settings.language == .indonesian
                ? "Notifikasi uji dijadwalkan dalam 2 detik."
                : "Test notification scheduled in 2 seconds."
        }
    }

    public func nextPrayerInfo(at now: Date = Date()) -> (prayer: Prayer, date: Date)? {
        if let todayNext = todaySchedule?.nextFardPrayer(at: now) {
            return todayNext
        }
        if let tomorrowNext = tomorrowSchedule?.nextFardPrayer(at: now) {
            return tomorrowNext
        }
        return nil
    }

    public func formattedMonthYear(offset: Int) -> String {
        guard let location = settings.selectedLocation else { return "" }
        let (year, month) = yearMonth(for: Date(), offset: offset, timeZone: location.timeZone)
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = location.timeZone
        var comps = DateComponents()
        comps.year = year
        comps.month = month
        comps.day = 1
        let d = cal.date(from: comps) ?? Date()
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: settings.language == .indonesian ? "id_ID" : "en_US")
        formatter.timeZone = location.timeZone
        formatter.dateFormat = "MMMM yyyy"
        return formatter.string(from: d)
    }

    public func recalculateAll(now: Date = Date(), syncNotifications: Bool = true) {
        guard let location = settings.selectedLocation else {
            todaySchedule = nil
            tomorrowSchedule = nil
            qibla = nil
            hijriToday = nil
            sunInfo = nil
            moonInfo = nil
            sunArcSamples = []
            moonCycle = []
            starMapData = nil
            monthSchedule = []
            monthCalendarDays = []
            _ = snapshotStore.rebuildAndPersistSnapshots(now: now, settings: settings, astronomyCalculator: astronomyCalculator)
            BackgroundRefreshService.reloadWidgets()
            return
        }

        let tz = location.timeZone
        let today = DateComponentsInput.from(date: now, in: tz)
        let tomorrow = today.addingDays(1)
        let nowMs = Int64(now.timeIntervalSince1970 * 1000.0)

        todaySchedule = PrayerScheduleCalculator.calculateDay(date: today, location: location, settings: settings)
        tomorrowSchedule = PrayerScheduleCalculator.calculateDay(date: tomorrow, location: location, settings: settings)
        qibla = Qibla.from(coordinates: location.coordinates)
        hijriToday = astronomyCalculator.getHijriDate(gregorianEpochMillis: nowMs, timeZoneId: location.timeZoneId)

        sunInfo = astronomyCalculator.getSunInfo(location: location, epochMillis: nowMs)
        moonInfo = astronomyCalculator.getMoonInfo(location: location, epochMillis: nowMs)
        sunArcSamples = astronomyCalculator.getSunDayCurve(location: location, dateEpochMillis: nowMs, stepMinutes: 20)
        moonCycle = astronomyCalculator.getMoonCycle(location: location, startEpochMillis: nowMs, days: 30)

        let starTargetMs = Int64((now.timeIntervalSince1970 + starMapHourOffset * 3600.0) * 1000.0)
        starMapData = astronomyCalculator.getStarMapData(location: location, epochMillis: starTargetMs)

        recalculateMonthSchedules(now: now)
        _ = snapshotStore.rebuildAndPersistSnapshots(now: now, settings: settings, astronomyCalculator: astronomyCalculator)

        if syncNotifications {
            syncScheduleAndWidgets()
        } else {
            BackgroundRefreshService.reloadWidgets()
        }
    }

    private func recalculateMonthSchedules(now: Date) {
        guard let location = settings.selectedLocation else {
            monthSchedule = []
            monthCalendarDays = []
            return
        }
        let tz = location.timeZone
        let today = DateComponentsInput.from(date: now, in: tz)

        let (schedYear, schedMonth) = yearMonth(for: now, offset: scheduleMonthOffset, timeZone: tz)
        monthSchedule = PrayerScheduleCalculator.calculateMonth(year: schedYear, month: schedMonth, location: location, settings: settings)

        let (calYear, calMonth) = yearMonth(for: now, offset: hijriMonthOffset, timeZone: tz)
        monthCalendarDays = astronomyCalculator.getMonthCalendar(
            location: location,
            year: calYear,
            month: calMonth,
            settings: settings,
            today: today
        )
    }

    private func yearMonth(for date: Date, offset: Int, timeZone: TimeZone) -> (Int, Int) {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        let shifted = cal.date(byAdding: .month, value: offset, to: date) ?? date
        let comps = cal.dateComponents([.year, .month], from: shifted)
        return (comps.year ?? 2026, comps.month ?? 1)
    }

    private func persistAndRefresh() {
        snapshotStore.saveUserSettings(settings)
        snapshotStore.saveAlarmSettings(alarms)
        recalculateAll(now: Date(), syncNotifications: true)
    }

    private func syncScheduleAndWidgets() {
        BackgroundRefreshService.reloadWidgets()
        Task {
            let plan = await notificationScheduler.syncRollingSchedule(
                now: Date(),
                location: settings.selectedLocation,
                settings: settings,
                alarms: alarms,
                astronomyCalculator: astronomyCalculator
            )
            BackgroundRefreshService.scheduleNextRefresh(targetDate: plan?.nextRefreshDate)
        }
    }

    private func configureNotificationCallbacks() {
        notificationScheduler.onActionReceived = { [weak self] actionId, voiceRaw in
            guard let self else { return }
            let voice = voiceRaw.flatMap(AdhanVoice.init(rawValue:)) ?? self.alarms.maghrib.adhanVoice
            switch actionId {
            case NotificationScheduler.actionStopAdhan:
                self.audioService.stop()
            case NotificationScheduler.actionSnooze5m:
                self.audioService.stop()
                Task {
                    let nextName = self.nextPrayerInfo()?.prayer.localizedName(language: self.settings.language) ?? "Prayer"
                    await self.notificationScheduler.scheduleSnooze(prayerName: nextName, voice: voice, minutes: 5)
                }
            default:
                self.selectedTab = .today
            }
        }
    }
}
