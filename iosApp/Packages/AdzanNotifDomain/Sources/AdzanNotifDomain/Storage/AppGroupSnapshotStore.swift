import Foundation

public protocol KeyValueStore {
    func string(forKey defaultName: String) -> String?
    func set(_ value: String?, forKey defaultName: String)
}

public final class UserDefaultsKeyValueStore: KeyValueStore {
    private let defaults: UserDefaults

    public init(suiteName: String = AppGroupSnapshotStore.appGroupIdentifier) {
        self.defaults = UserDefaults(suiteName: suiteName) ?? .standard
    }

    public func string(forKey defaultName: String) -> String? {
        defaults.string(forKey: defaultName)
    }

    public func set(_ value: String?, forKey defaultName: String) {
        if let value {
            defaults.set(value, forKey: defaultName)
        } else {
            defaults.removeObject(forKey: defaultName)
        }
    }
}

public final class InMemoryKeyValueStore: KeyValueStore {
    private var storage: [String: String] = [:]

    public init() {}

    public func string(forKey defaultName: String) -> String? {
        storage[defaultName]
    }

    public func set(_ value: String?, forKey defaultName: String) {
        storage[defaultName] = value
    }
}

public enum SnapshotAvailability: String, Codable, Sendable {
    case available = "AVAILABLE"
    case unavailable = "UNAVAILABLE"
}

public struct WidgetPrayerEntryItem: Codable, Equatable, Identifiable, Sendable {
    public var id: String { prayerId }
    public let prayerId: String
    public let label: String
    public let formattedTime: String
    public let epochMillis: Int64
    public let isFard: Bool

    public init(prayerId: String, label: String, formattedTime: String, epochMillis: Int64, isFard: Bool) {
        self.prayerId = prayerId
        self.label = label
        self.formattedTime = formattedTime
        self.epochMillis = epochMillis
        self.isFard = isFard
    }
}

public struct PrayerSnapshot: Codable, Equatable, Sendable {
    public let nextPrayerId: String?
    public let nextPrayerName: String?
    public let targetEpochMillis: Int64?
    public let targetTimeFormatted: String?
    public let locationName: String?
    public let hijriDateLabel: String?
    public let calculationMethodLabel: String?
    public let dailyPrayers: [WidgetPrayerEntryItem]
    public let upcomingPrayers: [WidgetPrayerEntryItem]
    public let sunSummary: String?
    public let moonSummary: String?
    public let availability: SnapshotAvailability

    public init(
        nextPrayerId: String? = nil,
        nextPrayerName: String? = nil,
        targetEpochMillis: Int64? = nil,
        targetTimeFormatted: String? = nil,
        locationName: String? = nil,
        hijriDateLabel: String? = nil,
        calculationMethodLabel: String? = nil,
        dailyPrayers: [WidgetPrayerEntryItem] = [],
        upcomingPrayers: [WidgetPrayerEntryItem] = [],
        sunSummary: String? = nil,
        moonSummary: String? = nil,
        availability: SnapshotAvailability = .unavailable
    ) {
        self.nextPrayerId = nextPrayerId
        self.nextPrayerName = nextPrayerName
        self.targetEpochMillis = targetEpochMillis
        self.targetTimeFormatted = targetTimeFormatted
        self.locationName = locationName
        self.hijriDateLabel = hijriDateLabel
        self.calculationMethodLabel = calculationMethodLabel
        self.dailyPrayers = dailyPrayers
        self.upcomingPrayers = upcomingPrayers
        self.sunSummary = sunSummary
        self.moonSummary = moonSummary
        self.availability = availability
    }

    public func activeNextPrayer(at date: Date = Date()) -> WidgetPrayerEntryItem? {
        let nowMs = Int64(date.timeIntervalSince1970 * 1000.0)
        return upcomingPrayers.first(where: { $0.epochMillis > nowMs })
    }
}

public struct CelestialSnapshot: Codable, Equatable, Sendable {
    public let kind: String
    public let phaseName: String?
    public let phaseOrdinal: Int?
    public let illuminationPercent: Double?
    public let distanceKm: Double?
    public let nextEventTitle: String?
    public let nextEventTimeFormatted: String?
    public let nextEventEpochMillis: Int64?
    public let secondaryLine: String?
    public let locationName: String?
    public let availability: SnapshotAvailability

    public init(
        kind: String,
        phaseName: String? = nil,
        phaseOrdinal: Int? = nil,
        illuminationPercent: Double? = nil,
        distanceKm: Double? = nil,
        nextEventTitle: String? = nil,
        nextEventTimeFormatted: String? = nil,
        nextEventEpochMillis: Int64? = nil,
        secondaryLine: String? = nil,
        locationName: String? = nil,
        availability: SnapshotAvailability = .unavailable
    ) {
        self.kind = kind
        self.phaseName = phaseName
        self.phaseOrdinal = phaseOrdinal
        self.illuminationPercent = illuminationPercent
        self.distanceKm = distanceKm
        self.nextEventTitle = nextEventTitle
        self.nextEventTimeFormatted = nextEventTimeFormatted
        self.nextEventEpochMillis = nextEventEpochMillis
        self.secondaryLine = secondaryLine
        self.locationName = locationName
        self.availability = availability
    }
}

public final class AppGroupSnapshotStore {
    public static let appGroupIdentifier = "group.com.adzannotif.app"

    private enum Keys {
        static let prayerSnapshot = "prayer_snapshot"
        static let moonSnapshot = "moon_snapshot"
        static let sunSnapshot = "sun_snapshot"
        static let userSettings = "user_settings_v2"
        static let alarmSettings = "alarm_settings_v2"
    }

    private let store: KeyValueStore
    private let encoder = JSONEncoder()
    private let decoder = JSONDecoder()

    public init(store: KeyValueStore = UserDefaultsKeyValueStore()) {
        self.store = store
    }

    public func saveUserSettings(_ settings: UserSettings) {
        save(settings, forKey: Keys.userSettings)
    }

    public func loadUserSettings() -> UserSettings {
        load(UserSettings.self, forKey: Keys.userSettings) ?? UserSettings()
    }

    public func saveAlarmSettings(_ alarms: AllAlarmSettings) {
        save(alarms, forKey: Keys.alarmSettings)
    }

    public func loadAlarmSettings() -> AllAlarmSettings {
        load(AllAlarmSettings.self, forKey: Keys.alarmSettings) ?? AllAlarmSettings()
    }

    public func savePrayerSnapshot(_ snapshot: PrayerSnapshot) {
        save(snapshot, forKey: Keys.prayerSnapshot)
    }

    public func loadPrayerSnapshot() -> PrayerSnapshot? {
        load(PrayerSnapshot.self, forKey: Keys.prayerSnapshot)
    }

    public func saveMoonSnapshot(_ snapshot: CelestialSnapshot) {
        save(snapshot, forKey: Keys.moonSnapshot)
    }

    public func loadMoonSnapshot() -> CelestialSnapshot? {
        load(CelestialSnapshot.self, forKey: Keys.moonSnapshot)
    }

    public func saveSunSnapshot(_ snapshot: CelestialSnapshot) {
        save(snapshot, forKey: Keys.sunSnapshot)
    }

    public func loadSunSnapshot() -> CelestialSnapshot? {
        load(CelestialSnapshot.self, forKey: Keys.sunSnapshot)
    }

    public func rebuildAndPersistSnapshots(
        now: Date = Date(),
        settings: UserSettings,
        astronomyCalculator: AstronomyCalculator = AstronomyCalculator()
    ) -> (prayer: PrayerSnapshot, moon: CelestialSnapshot, sun: CelestialSnapshot) {
        guard let location = settings.selectedLocation else {
            let emptyPrayer = PrayerSnapshot(availability: .unavailable)
            let emptyMoon = CelestialSnapshot(kind: "MOON", availability: .unavailable)
            let emptySun = CelestialSnapshot(kind: "SUN", availability: .unavailable)
            savePrayerSnapshot(emptyPrayer)
            saveMoonSnapshot(emptyMoon)
            saveSunSnapshot(emptySun)
            return (emptyPrayer, emptyMoon, emptySun)
        }

        let tz = location.timeZone
        let lang = settings.language
        let today = DateComponentsInput.from(date: now, in: tz)
        let tomorrow = today.addingDays(1)
        let nowMs = Int64(now.timeIntervalSince1970 * 1000.0)

        let todayTimes = PrayerScheduleCalculator.calculateDay(date: today, location: location, settings: settings)
        let tomorrowTimes = PrayerScheduleCalculator.calculateDay(date: tomorrow, location: location, settings: settings)

        let sunInfo = astronomyCalculator.getSunInfo(location: location, epochMillis: nowMs)
        let moonInfo = astronomyCalculator.getMoonInfo(location: location, epochMillis: nowMs)
        let hijri = astronomyCalculator.getHijriDate(gregorianEpochMillis: nowMs, timeZoneId: location.timeZoneId)
        let hijriLabel = "\(hijri.day) \(hijri.monthName) \(hijri.year) AH"

        var dailyItems: [WidgetPrayerEntryItem] = []
        var upcomingItems: [WidgetPrayerEntryItem] = []

        if let todayTimes {
            for prayer in Prayer.dailyDisplayOrder {
                let d = todayTimes.time(for: prayer)
                let item = WidgetPrayerEntryItem(
                    prayerId: prayer.rawValue,
                    label: prayer.shortWidgetLabel(language: lang),
                    formattedTime: DiscreteEventPlanner.formatTime(d, timeZone: tz),
                    epochMillis: Int64(d.timeIntervalSince1970 * 1000.0),
                    isFard: prayer.isFardPrayer
                )
                dailyItems.append(item)
                if prayer.isFardPrayer {
                    upcomingItems.append(item)
                }
            }
        }
        if let tomorrowTimes {
            for prayer in Prayer.fardPrayers {
                let d = tomorrowTimes.time(for: prayer)
                upcomingItems.append(
                    WidgetPrayerEntryItem(
                        prayerId: prayer.rawValue,
                        label: prayer.shortWidgetLabel(language: lang),
                        formattedTime: DiscreteEventPlanner.formatTime(d, timeZone: tz),
                        epochMillis: Int64(d.timeIntervalSince1970 * 1000.0),
                        isFard: true
                    )
                )
            }
        }

        let nextItem = upcomingItems.first(where: { $0.epochMillis > nowMs })
        let sunLabel: String = {
            if let gh = sunInfo.eveningGoldenHourStartMillis {
                return "Golden Hour \(DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(gh) / 1000.0), timeZone: tz))"
            }
            return sunInfo.currentPhase.localizedName(language: lang)
        }()
        let moonLabel = "\(moonInfo.phase.localizedName(language: lang)) \(Int(moonInfo.illuminationPercent.rounded()))%"

        let prayerSnapshot = PrayerSnapshot(
            nextPrayerId: nextItem?.prayerId,
            nextPrayerName: nextItem?.label,
            targetEpochMillis: nextItem?.epochMillis,
            targetTimeFormatted: nextItem?.formattedTime,
            locationName: location.shortLabel,
            hijriDateLabel: hijriLabel,
            calculationMethodLabel: settings.calculationMethod.shortName,
            dailyPrayers: dailyItems,
            upcomingPrayers: upcomingItems,
            sunSummary: sunLabel,
            moonSummary: moonLabel,
            availability: nextItem == nil ? .unavailable : .available
        )

        let nextMoonRiseMs = moonInfo.nextRiseMillis
        let moonRiseText = nextMoonRiseMs.map {
            DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double($0) / 1000.0), timeZone: tz)
        }
        let moonSnapshot = CelestialSnapshot(
            kind: "MOON",
            phaseName: moonInfo.phase.localizedName(language: lang),
            phaseOrdinal: moonInfo.phase.phaseOrdinal,
            illuminationPercent: moonInfo.illuminationPercent,
            distanceKm: moonInfo.distanceKm,
            nextEventTitle: lang == .indonesian ? "Bulan Terbit" : "Moonrise",
            nextEventTimeFormatted: moonRiseText,
            nextEventEpochMillis: nextMoonRiseMs,
            secondaryLine: String(format: "%.0f%% • %d km", moonInfo.illuminationPercent, Int(moonInfo.distanceKm.rounded())),
            locationName: location.name,
            availability: .available
        )

        let nextSunTimeText = sunInfo.nextEventMillis.map {
            DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double($0) / 1000.0), timeZone: tz)
        }
        let sunSnapshot = CelestialSnapshot(
            kind: "SUN",
            phaseName: sunInfo.currentPhase.localizedName(language: lang),
            phaseOrdinal: nil,
            illuminationPercent: nil,
            distanceKm: nil,
            nextEventTitle: formatSunEventTitle(sunInfo.nextEventName, language: lang),
            nextEventTimeFormatted: nextSunTimeText,
            nextEventEpochMillis: sunInfo.nextEventMillis,
            secondaryLine: sunInfo.eveningGoldenHourStartMillis.map { start in
                let end = sunInfo.eveningGoldenHourEndMillis ?? start
                let s = DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(start) / 1000.0), timeZone: tz)
                let e = DiscreteEventPlanner.formatTime(Date(timeIntervalSince1970: Double(end) / 1000.0), timeZone: tz)
                return "Golden: \(s)–\(e)"
            },
            locationName: location.name,
            availability: .available
        )

        savePrayerSnapshot(prayerSnapshot)
        saveMoonSnapshot(moonSnapshot)
        saveSunSnapshot(sunSnapshot)
        return (prayerSnapshot, moonSnapshot, sunSnapshot)
    }

    private func formatSunEventTitle(_ rawName: String?, language: AppLanguage) -> String {
        switch (language, rawName) {
        case (.english, "SUNRISE"): return "Sunrise"
        case (.english, "SUNSET"): return "Sunset"
        case (.english, "GOLDEN_HOUR_MORNING_START"), (.english, "GOLDEN_HOUR_EVENING_START"): return "Golden Hour"
        case (.english, "GOLDEN_HOUR_MORNING_END"), (.english, "GOLDEN_HOUR_EVENING_END"): return "Golden Hour Ends"
        case (.english, "BLUE_HOUR_MORNING_START"), (.english, "BLUE_HOUR_EVENING_START"): return "Blue Hour"
        case (.english, "CIVIL_TWILIGHT_DAWN"): return "Civil Dawn"
        case (.english, "CIVIL_TWILIGHT_DUSK"): return "Civil Dusk"
        case (.indonesian, "SUNRISE"): return "Matahari Terbit"
        case (.indonesian, "SUNSET"): return "Matahari Terbenam"
        case (.indonesian, "GOLDEN_HOUR_MORNING_START"), (.indonesian, "GOLDEN_HOUR_EVENING_START"): return "Golden Hour"
        case (.indonesian, "BLUE_HOUR_MORNING_START"), (.indonesian, "BLUE_HOUR_EVENING_START"): return "Blue Hour"
        case (.indonesian, "CIVIL_TWILIGHT_DAWN"): return "Fajar Sipil"
        case (.indonesian, "CIVIL_TWILIGHT_DUSK"): return "Senja Sipil"
        default: return language == .indonesian ? "Peristiwa Surya" : "Solar Event"
        }
    }

    private func save<T: Encodable>(_ value: T, forKey key: String) {
        guard let data = try? encoder.encode(value),
              let raw = String(data: data, encoding: .utf8) else { return }
        store.set(raw, forKey: key)
    }

    private func load<T: Decodable>(_ type: T.Type, forKey key: String) -> T? {
        guard let raw = store.string(forKey: key),
              let data = raw.data(using: .utf8) else { return nil }
        return try? decoder.decode(type, from: data)
    }
}
