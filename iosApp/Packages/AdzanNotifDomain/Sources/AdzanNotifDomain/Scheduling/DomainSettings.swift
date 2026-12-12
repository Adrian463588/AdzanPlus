import Foundation

public enum AppThemeMode: String, Codable, CaseIterable, Identifiable, Sendable {
    case system = "SYSTEM"
    case light = "LIGHT"
    case dark = "DARK"

    public var id: String { rawValue }

    public func localizedName(language: AppLanguage) -> String {
        switch (language, self) {
        case (.english, .system): return "System"
        case (.english, .light): return "Light"
        case (.english, .dark): return "Dark"
        case (.indonesian, .system): return "Ikuti Sistem"
        case (.indonesian, .light): return "Terang"
        case (.indonesian, .dark): return "Gelap"
        }
    }
}

public enum AppLanguage: String, Codable, CaseIterable, Identifiable, Sendable {
    case english = "ENGLISH"
    case indonesian = "INDONESIAN"

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .english: return "English"
        case .indonesian: return "Bahasa Indonesia"
        }
    }
}

public enum LocationSource: String, Codable, Equatable, Sendable {
    case gps = "GPS"
    case mapPin = "MAP_PIN"
    case offlineCatalog = "OFFLINE_CATALOG"
    case manual = "MANUAL"
}

public struct LocationInfo: Codable, Equatable, Hashable, Identifiable, Sendable {
    public var id: String
    public var name: String
    public var country: String
    public var latitude: Double
    public var longitude: Double
    public var elevation: Double
    public var timeZoneId: String
    public var isAutoDetected: Bool
    public var source: LocationSource

    public init(
        id: String,
        name: String,
        country: String,
        latitude: Double,
        longitude: Double,
        elevation: Double = 0.0,
        timeZoneId: String,
        isAutoDetected: Bool = false,
        source: LocationSource = .offlineCatalog
    ) {
        self.id = id
        self.name = name
        self.country = country
        self.latitude = latitude
        self.longitude = longitude
        self.elevation = elevation
        self.timeZoneId = timeZoneId
        self.isAutoDetected = isAutoDetected
        self.source = source
    }

    public var coordinates: Coordinates {
        Coordinates(latitude: latitude, longitude: longitude)
    }

    public var timeZone: TimeZone {
        TimeZone(identifier: timeZoneId) ?? .current
    }

    public var shortLabel: String {
        country.isEmpty ? name : "\(name), \(country)"
    }

    public func toObserverLocation() -> ObserverLocation {
        ObserverLocation(
            latitude: latitude,
            longitude: longitude,
            elevationMeters: elevation,
            timeZoneId: timeZoneId
        )
    }
}

public enum AdhanSoundType: String, Codable, CaseIterable, Identifiable, Sendable {
    case fullAdhan = "FULL_ADHAN"
    case shortTakbeer = "SHORT_TAKBEER"
    case beepNotification = "BEEP_NOTIFICATION"
    case silent = "SILENT"

    public var id: String { rawValue }

    public func localizedName(language: AppLanguage) -> String {
        switch (language, self) {
        case (.english, .fullAdhan): return "Full Adhan Sound"
        case (.english, .shortTakbeer): return "Short Adhan Clip"
        case (.english, .beepNotification): return "Short Chime"
        case (.english, .silent): return "Silent Notification"
        case (.indonesian, .fullAdhan): return "Adzan Penuh"
        case (.indonesian, .shortTakbeer): return "Klip Adzan Singkat"
        case (.indonesian, .beepNotification): return "Nada Singkat"
        case (.indonesian, .silent): return "Tanpa Suara"
        }
    }
}

public enum AdhanVoice: String, Codable, CaseIterable, Identifiable, Sendable {
    case makkah = "MAKKAH"
    case madinah = "MADINAH"
    case alAqsa = "AL_AQSA"
    case egypt = "EGYPT"
    case kuwait = "KUWAIT"
    case fajrSpecial = "FAJR_SPECIAL"
    case systemDefault = "SYSTEM_DEFAULT"

    public var id: String { rawValue }

    public var rawResName: String {
        switch self {
        case .makkah: return "adhan_makkah"
        case .madinah: return "adhan_madinah"
        case .alAqsa: return "adhan_alaqsa"
        case .egypt: return "adhan_egypt"
        case .kuwait: return "adhan_kuwait"
        case .fajrSpecial: return "adhan_fajr"
        case .systemDefault: return "chime_notif"
        }
    }

    public var notificationClipFileName: String {
        switch self {
        case .makkah: return "adhan_makkah_notif.caf"
        case .madinah: return "adhan_madinah_notif.caf"
        case .alAqsa: return "adhan_alaqsa_notif.caf"
        case .egypt: return "adhan_egypt_notif.caf"
        case .kuwait: return "adhan_kuwait_notif.caf"
        case .fajrSpecial: return "adhan_fajr_notif.caf"
        case .systemDefault: return "chime_notif.caf"
        }
    }

    public func localizedTitle(language: AppLanguage) -> String {
        switch (language, self) {
        case (.english, .makkah): return "Adhan Makkah (Masjid al-Haram)"
        case (.english, .madinah): return "Adhan Madinah (Al-Masjid an-Nabawi)"
        case (.english, .alAqsa): return "Adhan Al-Aqsa (Al-Quds)"
        case (.english, .egypt): return "Adhan Egypt"
        case (.english, .kuwait): return "Adhan Kuwait (Mishary)"
        case (.english, .fajrSpecial): return "Adhan Fajr Special"
        case (.english, .systemDefault): return "Gentle Notification Chime"
        case (.indonesian, .makkah): return "Adzan Makkah (Masjidil Haram)"
        case (.indonesian, .madinah): return "Adzan Madinah (Masjid Nabawi)"
        case (.indonesian, .alAqsa): return "Adzan Al-Aqsa (Al-Quds)"
        case (.indonesian, .egypt): return "Adzan Mesir"
        case (.indonesian, .kuwait): return "Adzan Kuwait (Misyari)"
        case (.indonesian, .fajrSpecial): return "Adzan Subuh Khusus"
        case (.indonesian, .systemDefault): return "Nada Notifikasi Lembut"
        }
    }
}

public struct AlarmConfig: Codable, Equatable, Hashable, Sendable {
    public var prayer: Prayer
    public var isEnabled: Bool
    public var soundType: AdhanSoundType
    public var adhanVoice: AdhanVoice
    public var customAudioPath: String?
    public var preReminderMinutes: Int

    public init(
        prayer: Prayer,
        isEnabled: Bool = true,
        soundType: AdhanSoundType = .fullAdhan,
        adhanVoice: AdhanVoice? = nil,
        customAudioPath: String? = nil,
        preReminderMinutes: Int = 10
    ) {
        self.prayer = prayer
        self.isEnabled = isEnabled
        self.soundType = soundType
        self.adhanVoice = adhanVoice ?? (prayer == .fajr ? .fajrSpecial : .makkah)
        self.customAudioPath = customAudioPath
        self.preReminderMinutes = preReminderMinutes
    }
}

public struct CelestialAlertSettings: Codable, Equatable, Hashable, Sendable {
    public var goldenHourStart: Bool
    public var blueHourStart: Bool
    public var moonrise: Bool
    public var moonset: Bool
    public var fullMoon: Bool
    public var newMoon: Bool
    public var minutesBefore: Int

    public init(
        goldenHourStart: Bool = false,
        blueHourStart: Bool = false,
        moonrise: Bool = false,
        moonset: Bool = false,
        fullMoon: Bool = false,
        newMoon: Bool = false,
        minutesBefore: Int = 0
    ) {
        self.goldenHourStart = goldenHourStart
        self.blueHourStart = blueHourStart
        self.moonrise = moonrise
        self.moonset = moonset
        self.fullMoon = fullMoon
        self.newMoon = newMoon
        self.minutesBefore = minutesBefore
    }

    public func isEnabled(_ eventType: SkyEventType) -> Bool {
        switch eventType {
        case .goldenHourMorningStart, .goldenHourEveningStart: return goldenHourStart
        case .blueHourMorningStart, .blueHourEveningStart: return blueHourStart
        case .moonrise: return moonrise
        case .moonset: return moonset
        case .fullMoon: return fullMoon
        case .newMoon: return newMoon
        default: return false
        }
    }
}

public struct AllAlarmSettings: Codable, Equatable, Hashable, Sendable {
    public var fajr: AlarmConfig
    public var sunrise: AlarmConfig
    public var dhuha: AlarmConfig
    public var dhuhr: AlarmConfig
    public var asr: AlarmConfig
    public var maghrib: AlarmConfig
    public var isha: AlarmConfig
    public var alertsPaused: Bool
    public var timeSensitiveEnabled: Bool
    public var celestialAlerts: CelestialAlertSettings

    public init(
        fajr: AlarmConfig = AlarmConfig(prayer: .fajr, isEnabled: true, soundType: .fullAdhan, adhanVoice: .fajrSpecial, preReminderMinutes: 10),
        sunrise: AlarmConfig = AlarmConfig(prayer: .sunrise, isEnabled: false, soundType: .beepNotification, adhanVoice: .systemDefault, preReminderMinutes: 0),
        dhuha: AlarmConfig = AlarmConfig(prayer: .dhuha, isEnabled: false, soundType: .beepNotification, adhanVoice: .systemDefault, preReminderMinutes: 0),
        dhuhr: AlarmConfig = AlarmConfig(prayer: .dhuhr, isEnabled: true, soundType: .fullAdhan, adhanVoice: .makkah, preReminderMinutes: 10),
        asr: AlarmConfig = AlarmConfig(prayer: .asr, isEnabled: true, soundType: .fullAdhan, adhanVoice: .makkah, preReminderMinutes: 10),
        maghrib: AlarmConfig = AlarmConfig(prayer: .maghrib, isEnabled: true, soundType: .fullAdhan, adhanVoice: .makkah, preReminderMinutes: 10),
        isha: AlarmConfig = AlarmConfig(prayer: .isha, isEnabled: true, soundType: .fullAdhan, adhanVoice: .makkah, preReminderMinutes: 10),
        alertsPaused: Bool = false,
        timeSensitiveEnabled: Bool = true,
        celestialAlerts: CelestialAlertSettings = CelestialAlertSettings()
    ) {
        self.fajr = fajr
        self.sunrise = sunrise
        self.dhuha = dhuha
        self.dhuhr = dhuhr
        self.asr = asr
        self.maghrib = maghrib
        self.isha = isha
        self.alertsPaused = alertsPaused
        self.timeSensitiveEnabled = timeSensitiveEnabled
        self.celestialAlerts = celestialAlerts
    }

    public func config(for prayer: Prayer) -> AlarmConfig {
        switch prayer {
        case .fajr: return fajr
        case .sunrise: return sunrise
        case .dhuha: return dhuha
        case .dhuhr: return dhuhr
        case .asr: return asr
        case .maghrib: return maghrib
        case .isha: return isha
        case .imsak, .midnight, .tahajjud: return fajr
        }
    }

    public mutating func update(_ config: AlarmConfig) {
        switch config.prayer {
        case .fajr: fajr = config
        case .sunrise: sunrise = config
        case .dhuha: dhuha = config
        case .dhuhr: dhuhr = config
        case .asr: asr = config
        case .maghrib: maghrib = config
        case .isha: isha = config
        case .imsak, .midnight, .tahajjud: break
        }
    }
}

public struct UserSettings: Codable, Equatable, Hashable, Sendable {
    public var calculationMethod: CalculationMethod
    public var madhab: Madhab
    public var highLatitudeRule: HighLatitudeRule
    public var ihtiyatMinutes: Int
    public var fajrAdjustment: Int
    public var dhuhrAdjustment: Int
    public var asrAdjustment: Int
    public var maghribAdjustment: Int
    public var ishaAdjustment: Int
    public var themeMode: AppThemeMode
    public var language: AppLanguage
    public var useAutoLocation: Bool
    public var selectedLocation: LocationInfo?
    public var customFajrAngle: Double
    public var customIshaAngle: Double
    public var customIshaInterval: Int
    public var customMaghribAngle: Double
    public var profileRevision: Int64

    public init(
        calculationMethod: CalculationMethod = .kemenagRI,
        madhab: Madhab = .shafi,
        highLatitudeRule: HighLatitudeRule = .middleOfTheNight,
        ihtiyatMinutes: Int = 2,
        fajrAdjustment: Int = 2,
        dhuhrAdjustment: Int = 2,
        asrAdjustment: Int = 2,
        maghribAdjustment: Int = 2,
        ishaAdjustment: Int = 2,
        themeMode: AppThemeMode = .system,
        language: AppLanguage = .english,
        useAutoLocation: Bool = false,
        selectedLocation: LocationInfo? = OfflineCityCatalog.defaultCity(),
        customFajrAngle: Double = 18.0,
        customIshaAngle: Double = 18.0,
        customIshaInterval: Int = 0,
        customMaghribAngle: Double = 0.0,
        profileRevision: Int64 = 1
    ) {
        self.calculationMethod = calculationMethod
        self.madhab = madhab
        self.highLatitudeRule = highLatitudeRule
        self.ihtiyatMinutes = ihtiyatMinutes
        self.fajrAdjustment = fajrAdjustment
        self.dhuhrAdjustment = dhuhrAdjustment
        self.asrAdjustment = asrAdjustment
        self.maghribAdjustment = maghribAdjustment
        self.ishaAdjustment = ishaAdjustment
        self.themeMode = themeMode
        self.language = language
        self.useAutoLocation = useAutoLocation
        self.selectedLocation = selectedLocation
        self.customFajrAngle = customFajrAngle
        self.customIshaAngle = customIshaAngle
        self.customIshaInterval = customIshaInterval
        self.customMaghribAngle = customMaghribAngle
        self.profileRevision = profileRevision
    }

    public var prayerAdjustments: PrayerAdjustments {
        PrayerAdjustments(
            imsak: ihtiyatMinutes,
            fajr: fajrAdjustment,
            sunrise: 0,
            dhuhr: dhuhrAdjustment,
            asr: asrAdjustment,
            maghrib: maghribAdjustment,
            isha: ishaAdjustment
        )
    }
}
