import Foundation

public struct Coordinates: Codable, Equatable, Hashable, Sendable {
    public let latitude: Double
    public let longitude: Double

    public init(latitude: Double, longitude: Double) {
        self.latitude = latitude
        self.longitude = longitude
    }

    public var isValid: Bool {
        latitude.isFinite && longitude.isFinite && (-90.0...90.0).contains(latitude) && (-180.0...180.0).contains(longitude)
    }
}

public struct DateComponentsInput: Codable, Equatable, Hashable, Sendable {
    public let year: Int
    public let month: Int
    public let day: Int

    public init(year: Int, month: Int, day: Int) {
        self.year = year
        self.month = month
        self.day = day
    }

    public var isValid: Bool {
        guard (1...12).contains(month), (1...31).contains(day) else { return false }
        var comps = DateComponents()
        comps.calendar = Calendar(identifier: .gregorian)
        comps.timeZone = TimeZone(secondsFromGMT: 0)
        comps.year = year
        comps.month = month
        comps.day = day
        return comps.isValidDate
    }

    public func addingDays(_ days: Int) -> DateComponentsInput {
        guard let date = utcMidnightDate() else { return self }
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!
        guard let next = cal.date(byAdding: .day, value: days, to: date) else { return self }
        let comps = cal.dateComponents([.year, .month, .day], from: next)
        return DateComponentsInput(
            year: comps.year ?? year,
            month: comps.month ?? month,
            day: comps.day ?? day
        )
    }

    public func utcMidnightDate() -> Date? {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!
        var comps = DateComponents()
        comps.year = year
        comps.month = month
        comps.day = day
        comps.hour = 0
        comps.minute = 0
        comps.second = 0
        return cal.date(from: comps)
    }

    public static func from(date: Date, in timeZone: TimeZone) -> DateComponentsInput {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        let comps = cal.dateComponents([.year, .month, .day], from: date)
        return DateComponentsInput(
            year: comps.year ?? 1970,
            month: comps.month ?? 1,
            day: comps.day ?? 1
        )
    }
}

public enum Madhab: String, Codable, CaseIterable, Identifiable, Sendable {
    case shafi = "SHAFI"
    case hanafi = "HANAFI"

    public var id: String { rawValue }

    public var shadowFactor: Double {
        switch self {
        case .shafi: return 1.0
        case .hanafi: return 2.0
        }
    }

    public var displayName: String {
        switch self {
        case .shafi: return "Shafi'i / Maliki / Hanbali"
        case .hanafi: return "Hanafi"
        }
    }
}

public enum HighLatitudeRule: String, Codable, CaseIterable, Identifiable, Sendable {
    case middleOfTheNight = "MIDDLE_OF_THE_NIGHT"
    case seventhOfTheNight = "SEVENTH_OF_THE_NIGHT"
    case twilightAngle = "TWILIGHT_ANGLE"

    public var id: String { rawValue }

    public var displayName: String {
        switch self {
        case .middleOfTheNight: return "Middle of the Night"
        case .seventhOfTheNight: return "1/7th of the Night"
        case .twilightAngle: return "Twilight Angle (Angle-Based)"
        }
    }
}

public enum RoundingType: String, Codable, CaseIterable, Sendable {
    case nearest = "NEAREST"
    case up = "UP"
    case down = "DOWN"
    case none = "NONE"
}

public struct PrayerAdjustments: Codable, Equatable, Hashable, Sendable {
    public var imsak: Int
    public var fajr: Int
    public var sunrise: Int
    public var dhuhr: Int
    public var asr: Int
    public var maghrib: Int
    public var isha: Int

    public init(
        imsak: Int = 0,
        fajr: Int = 0,
        sunrise: Int = 0,
        dhuhr: Int = 0,
        asr: Int = 0,
        maghrib: Int = 0,
        isha: Int = 0
    ) {
        self.imsak = imsak
        self.fajr = fajr
        self.sunrise = sunrise
        self.dhuhr = dhuhr
        self.asr = asr
        self.maghrib = maghrib
        self.isha = isha
    }

    public static let zero = PrayerAdjustments()
    public static let kemenagDefaultIhtiyath = PrayerAdjustments(
        imsak: 2,
        fajr: 2,
        sunrise: -2,
        dhuhr: 2,
        asr: 2,
        maghrib: 2,
        isha: 2
    )

    public func adjustment(for prayer: Prayer) -> Int {
        switch prayer {
        case .imsak: return imsak
        case .fajr: return fajr
        case .sunrise: return sunrise
        case .dhuhr: return dhuhr
        case .asr: return asr
        case .maghrib: return maghrib
        case .isha: return isha
        case .dhuha, .midnight, .tahajjud: return 0
        }
    }
}

public enum CalculationMethod: String, Codable, CaseIterable, Identifiable, Sendable {
    case kemenagRI = "KEMENAG_RI"
    case muslimWorldLeague = "MUSLIM_WORLD_LEAGUE"
    case egyptian = "EGYPTIAN"
    case ummAlQura = "UMM_AL_QURA"
    case gulf = "GULF"
    case kuwait = "KUWAIT"
    case qatar = "QATAR"
    case singaporeMUIS = "SINGAPORE_MUIS"
    case karachi = "KARACHI"
    case tehran = "TEHRAN"
    case northAmerica = "NORTH_AMERICA"
    case custom = "CUSTOM"

    public var id: String { rawValue }

    public var organizationName: String {
        switch self {
        case .kemenagRI: return "Kementerian Agama RI (Indonesia)"
        case .muslimWorldLeague: return "Muslim World League (MWL)"
        case .egyptian: return "Egyptian General Authority of Survey"
        case .ummAlQura: return "Umm Al-Qura University, Makkah"
        case .gulf: return "Gulf Region Standard"
        case .kuwait: return "Ministry of Awqaf, Kuwait"
        case .qatar: return "Ministry of Awqaf, Qatar"
        case .singaporeMUIS: return "Majlis Ugama Islam Singapura (MUIS)"
        case .karachi: return "University of Islamic Sciences, Karachi"
        case .tehran: return "Institute of Geophysics, Tehran"
        case .northAmerica: return "Islamic Society of North America (ISNA)"
        case .custom: return "Custom Angles & Intervals"
        }
    }

    public var shortName: String {
        switch self {
        case .kemenagRI: return "Kemenag RI"
        case .muslimWorldLeague: return "MWL"
        case .egyptian: return "Egyptian"
        case .ummAlQura: return "Umm Al-Qura"
        case .gulf: return "Gulf"
        case .kuwait: return "Kuwait"
        case .qatar: return "Qatar"
        case .singaporeMUIS: return "MUIS"
        case .karachi: return "Karachi"
        case .tehran: return "Tehran"
        case .northAmerica: return "ISNA"
        case .custom: return "Custom"
        }
    }

    public var region: String {
        switch self {
        case .kemenagRI: return "Indonesia"
        case .muslimWorldLeague: return "Europe, Far East, Global"
        case .egyptian: return "Egypt, Africa, Middle East"
        case .ummAlQura: return "Saudi Arabia, Arabian Peninsula"
        case .gulf: return "UAE, Bahrain, Oman"
        case .kuwait: return "Kuwait"
        case .qatar: return "Qatar"
        case .singaporeMUIS: return "Singapore, Southeast Asia"
        case .karachi: return "Pakistan, India, Bangladesh"
        case .tehran: return "Iran"
        case .northAmerica: return "USA, Canada"
        case .custom: return "Custom"
        }
    }

    public var fajrAngle: Double {
        switch self {
        case .kemenagRI: return 20.0
        case .muslimWorldLeague: return 18.0
        case .egyptian: return 19.5
        case .ummAlQura: return 18.5
        case .gulf: return 19.5
        case .kuwait: return 18.0
        case .qatar: return 18.0
        case .singaporeMUIS: return 20.0
        case .karachi: return 18.0
        case .tehran: return 17.7
        case .northAmerica: return 15.0
        case .custom: return 18.0
        }
    }

    public var ishaAngle: Double {
        switch self {
        case .kemenagRI: return 18.0
        case .muslimWorldLeague: return 17.0
        case .egyptian: return 17.5
        case .ummAlQura: return 0.0
        case .gulf: return 0.0
        case .kuwait: return 17.5
        case .qatar: return 0.0
        case .singaporeMUIS: return 18.0
        case .karachi: return 18.0
        case .tehran: return 14.0
        case .northAmerica: return 15.0
        case .custom: return 18.0
        }
    }

    public var ishaInterval: Int {
        switch self {
        case .ummAlQura, .gulf, .qatar: return 90
        default: return 0
        }
    }

    public var maghribAngle: Double {
        switch self {
        case .tehran: return 4.5
        default: return 0.0
        }
    }

    public func createParameters(
        madhab: Madhab = .shafi,
        highLatitudeRule: HighLatitudeRule = .middleOfTheNight,
        prayerAdjustments: PrayerAdjustments? = nil,
        rounding: RoundingType = .nearest
    ) -> CalculationParameters {
        let resolvedAdjustments = prayerAdjustments ?? (self == .kemenagRI ? .kemenagDefaultIhtiyath : .zero)
        return CalculationParameters(
            method: self,
            fajrAngle: fajrAngle,
            ishaAngle: ishaAngle,
            ishaInterval: ishaInterval,
            maghribAngle: maghribAngle,
            madhab: madhab,
            highLatitudeRule: highLatitudeRule,
            prayerAdjustments: resolvedAdjustments,
            rounding: rounding
        )
    }
}

public struct CalculationParameters: Codable, Equatable, Hashable, Sendable {
    public var method: CalculationMethod
    public var fajrAngle: Double
    public var ishaAngle: Double
    public var ishaInterval: Int
    public var maghribAngle: Double
    public var madhab: Madhab
    public var highLatitudeRule: HighLatitudeRule
    public var prayerAdjustments: PrayerAdjustments
    public var rounding: RoundingType

    public init(
        method: CalculationMethod = .kemenagRI,
        fajrAngle: Double = 20.0,
        ishaAngle: Double = 18.0,
        ishaInterval: Int = 0,
        maghribAngle: Double = 0.0,
        madhab: Madhab = .shafi,
        highLatitudeRule: HighLatitudeRule = .middleOfTheNight,
        prayerAdjustments: PrayerAdjustments = .kemenagDefaultIhtiyath,
        rounding: RoundingType = .nearest
    ) {
        self.method = method
        self.fajrAngle = fajrAngle
        self.ishaAngle = ishaAngle
        self.ishaInterval = ishaInterval
        self.maghribAngle = maghribAngle
        self.madhab = madhab
        self.highLatitudeRule = highLatitudeRule
        self.prayerAdjustments = prayerAdjustments
        self.rounding = rounding
    }
}

public enum Prayer: String, Codable, CaseIterable, Identifiable, Sendable {
    case imsak = "IMSAK"
    case fajr = "FAJR"
    case sunrise = "SUNRISE"
    case dhuha = "DHUHA"
    case dhuhr = "DHUHR"
    case asr = "ASR"
    case maghrib = "MAGHRIB"
    case isha = "ISHA"
    case midnight = "MIDNIGHT"
    case tahajjud = "TAHAJJUD"

    public var id: String { rawValue }

    public var isFardPrayer: Bool {
        switch self {
        case .fajr, .dhuhr, .asr, .maghrib, .isha: return true
        default: return false
        }
    }

    public static let fardPrayers: [Prayer] = [.fajr, .dhuhr, .asr, .maghrib, .isha]
    public static let dailyDisplayOrder: [Prayer] = [.imsak, .fajr, .sunrise, .dhuha, .dhuhr, .asr, .maghrib, .isha]
    public static let alertablePrayers: [Prayer] = [.fajr, .sunrise, .dhuha, .dhuhr, .asr, .maghrib, .isha]

    public func localizedName(language: AppLanguage) -> String {
        switch language {
        case .english:
            switch self {
            case .imsak: return "Imsak"
            case .fajr: return "Fajr (Subuh)"
            case .sunrise: return "Sunrise"
            case .dhuha: return "Dhuha"
            case .dhuhr: return "Dhuhr"
            case .asr: return "Asr"
            case .maghrib: return "Maghrib"
            case .isha: return "Isha"
            case .midnight: return "Midnight"
            case .tahajjud: return "Tahajjud"
            }
        case .indonesian:
            switch self {
            case .imsak: return "Imsak"
            case .fajr: return "Subuh"
            case .sunrise: return "Terbit (Syuruq)"
            case .dhuha: return "Dhuha"
            case .dhuhr: return "Dzuhur"
            case .asr: return "Ashar"
            case .maghrib: return "Maghrib"
            case .isha: return "Isya"
            case .midnight: return "Tengah Malam"
            case .tahajjud: return "Tahajjud"
            }
        }
    }

    public func shortWidgetLabel(language: AppLanguage) -> String {
        switch language {
        case .english:
            switch self {
            case .imsak: return "Imsak"
            case .fajr: return "Fajr"
            case .sunrise: return "Rise"
            case .dhuha: return "Dhuha"
            case .dhuhr: return "Dhuhr"
            case .asr: return "Asr"
            case .maghrib: return "Maghrib"
            case .isha: return "Isha"
            case .midnight: return "Midnight"
            case .tahajjud: return "Tahajjud"
            }
        case .indonesian:
            switch self {
            case .imsak: return "Imsak"
            case .fajr: return "Subuh"
            case .sunrise: return "Terbit"
            case .dhuha: return "Dhuha"
            case .dhuhr: return "Dzuhur"
            case .asr: return "Ashar"
            case .maghrib: return "Maghrib"
            case .isha: return "Isya"
            case .midnight: return "Malam"
            case .tahajjud: return "Tahajjud"
            }
        }
    }

    public var sfSymbolName: String {
        switch self {
        case .imsak: return "moon.haze.fill"
        case .fajr: return "sunrise.fill"
        case .sunrise: return "sun.horizon.fill"
        case .dhuha: return "sun.min.fill"
        case .dhuhr: return "sun.max.fill"
        case .asr: return "sun.dust.fill"
        case .maghrib: return "sunset.fill"
        case .isha: return "moon.stars.fill"
        case .midnight: return "moon.fill"
        case .tahajjud: return "sparkles"
        }
    }
}

public struct SunnahTimes: Codable, Equatable, Hashable, Sendable {
    public let middleOfTheNight: Date
    public let lastThirdOfTheNight: Date
    public let firstThirdOfTheNight: Date?

    public init(middleOfTheNight: Date, lastThirdOfTheNight: Date, firstThirdOfTheNight: Date?) {
        self.middleOfTheNight = middleOfTheNight
        self.lastThirdOfTheNight = lastThirdOfTheNight
        self.firstThirdOfTheNight = firstThirdOfTheNight
    }

    public static func from(maghrib: Date, nextDayFajr: Date) -> SunnahTimes {
        let duration = nextDayFajr.timeIntervalSince(maghrib)
        return SunnahTimes(
            middleOfTheNight: maghrib.addingTimeInterval(duration / 2.0),
            lastThirdOfTheNight: maghrib.addingTimeInterval((2.0 * duration) / 3.0),
            firstThirdOfTheNight: maghrib.addingTimeInterval(duration / 3.0)
        )
    }
}

public enum PrayerTimesUnavailableReason: String, Codable, Equatable, Error, Sendable {
    case invalidCoordinates = "INVALID_COORDINATES"
    case invalidDate = "INVALID_DATE"
    case sunriseNotVisible = "SUNRISE_NOT_VISIBLE"
    case sunsetNotVisible = "SUNSET_NOT_VISIBLE"
    case fajrNotComputable = "FAJR_NOT_COMPUTABLE"
    case asrNotComputable = "ASR_NOT_COMPUTABLE"
    case maghribNotComputable = "MAGHRIB_NOT_COMPUTABLE"
    case ishaNotComputable = "ISHA_NOT_COMPUTABLE"
    case nextDaySunriseNotVisible = "NEXT_DAY_SUNRISE_NOT_VISIBLE"
    case nextDaySunsetNotVisible = "NEXT_DAY_SUNSET_NOT_VISIBLE"
    case nextDayFajrNotComputable = "NEXT_DAY_FAJR_NOT_COMPUTABLE"
}

public enum PrayerTimesResult: Equatable, Sendable {
    case available(PrayerTimes)
    case unavailable(PrayerTimesUnavailableReason)

    public var value: PrayerTimes? {
        if case .available(let times) = self { return times }
        return nil
    }
}

public struct PrayerTimes: Codable, Equatable, Sendable {
    public let coordinates: Coordinates
    public let dateComponents: DateComponentsInput
    public let calculationParameters: CalculationParameters
    public let fajr: Date
    public let sunrise: Date
    public let dhuha: Date
    public let dhuhr: Date
    public let asr: Date
    public let maghrib: Date
    public let isha: Date
    public let imsak: Date
    public let sunnahTimes: SunnahTimes

    public func time(for prayer: Prayer) -> Date {
        switch prayer {
        case .imsak: return imsak
        case .fajr: return fajr
        case .sunrise: return sunrise
        case .dhuha: return dhuha
        case .dhuhr: return dhuhr
        case .asr: return asr
        case .maghrib: return maghrib
        case .isha: return isha
        case .midnight: return sunnahTimes.middleOfTheNight
        case .tahajjud: return sunnahTimes.lastThirdOfTheNight
        }
    }

    public func currentPrayer(at now: Date) -> Prayer? {
        if now >= isha { return .isha }
        if now >= maghrib { return .maghrib }
        if now >= asr { return .asr }
        if now >= dhuhr { return .dhuhr }
        if now >= dhuha { return .dhuha }
        if now >= sunrise { return .sunrise }
        if now >= fajr { return .fajr }
        if now >= imsak { return .imsak }
        return nil
    }

    public func nextPrayer(at now: Date) -> (Prayer, Date)? {
        let schedule: [(Prayer, Date)] = [
            (.fajr, fajr),
            (.sunrise, sunrise),
            (.dhuha, dhuha),
            (.dhuhr, dhuhr),
            (.asr, asr),
            (.maghrib, maghrib),
            (.isha, isha),
        ]
        return schedule.first(where: { $0.1 > now })
    }

    public func nextFardPrayer(at now: Date) -> (Prayer, Date)? {
        Prayer.fardPrayers.map { ($0, time(for: $0)) }.first(where: { $0.1 > now })
    }

    public static func calculate(
        coordinates: Coordinates,
        dateComponents: DateComponentsInput,
        calculationParameters: CalculationParameters
    ) -> PrayerTimesResult {
        guard coordinates.isValid else {
            return .unavailable(.invalidCoordinates)
        }
        guard dateComponents.isValid else {
            return .unavailable(.invalidDate)
        }

        let solarTime = SolarTime(coordinates: coordinates, dateComponents: dateComponents)
        let dhuhrHours = solarTime.transit

        guard let sunriseHours = solarTime.sunrise else {
            return .unavailable(.sunriseNotVisible)
        }
        guard let sunsetHours = solarTime.sunset else {
            return .unavailable(.sunsetNotVisible)
        }
        guard let fajrHours = highLatitudeAdjustedTime(
            solarTime: solarTime,
            angle: calculationParameters.fajrAngle,
            isAfterTransit: false,
            sunriseHours: sunriseHours,
            sunsetHours: sunsetHours,
            rule: calculationParameters.highLatitudeRule
        ) else {
            return .unavailable(.fajrNotComputable)
        }
        guard let asrHours = solarTime.timeForAsr(shadowFactor: calculationParameters.madhab.shadowFactor) else {
            return .unavailable(.asrNotComputable)
        }

        let maghribHours: Double
        if calculationParameters.maghribAngle > 0.0 {
            guard let m = solarTime.hourAngleForTwilight(angleDegrees: calculationParameters.maghribAngle, isAfterTransit: true) else {
                return .unavailable(.maghribNotComputable)
            }
            maghribHours = m
        } else {
            maghribHours = sunsetHours
        }

        let ishaHours: Double
        if calculationParameters.ishaInterval > 0 {
            ishaHours = (maghribHours + (Double(calculationParameters.ishaInterval) / 60.0)).truncatingRemainder(dividingBy: 24.0)
        } else {
            guard let i = highLatitudeAdjustedTime(
                solarTime: solarTime,
                angle: calculationParameters.ishaAngle,
                isAfterTransit: true,
                sunriseHours: sunriseHours,
                sunsetHours: sunsetHours,
                rule: calculationParameters.highLatitudeRule
            ) else {
                return .unavailable(.ishaNotComputable)
            }
            ishaHours = i
        }

        let rounding = calculationParameters.rounding
        let adj = calculationParameters.prayerAdjustments

        let dhuhrDate = toDateWithAdjustments(baseDate: dateComponents, utcHours: dhuhrHours, minuteAdjustment: adj.dhuhr, rounding: rounding)
        let fajrBase = fajrHours > dhuhrHours ? dateComponents.addingDays(-1) : dateComponents
        let fajrDate = toDateWithAdjustments(baseDate: fajrBase, utcHours: fajrHours, minuteAdjustment: adj.fajr, rounding: rounding)
        let rawFajrDate = toDateWithAdjustments(baseDate: fajrBase, utcHours: fajrHours, minuteAdjustment: 0, rounding: rounding)

        let sunriseBase = sunriseHours > dhuhrHours ? dateComponents.addingDays(-1) : dateComponents
        let sunriseDate = toDateWithAdjustments(baseDate: sunriseBase, utcHours: sunriseHours, minuteAdjustment: adj.sunrise, rounding: rounding)

        let dhuhaHours = solarTime.timeForAltitude(altitudeDegrees: 4.5, isAfterTransit: false) ?? (sunriseHours + (20.0 / 60.0))
        let dhuhaBase = dhuhaHours > dhuhrHours ? dateComponents.addingDays(-1) : dateComponents
        let dhuhaDate = toDateWithAdjustments(baseDate: dhuhaBase, utcHours: dhuhaHours, minuteAdjustment: 0, rounding: rounding)

        let asrBase = asrHours < dhuhrHours ? dateComponents.addingDays(1) : dateComponents
        let asrDate = toDateWithAdjustments(baseDate: asrBase, utcHours: asrHours, minuteAdjustment: adj.asr, rounding: rounding)

        let maghribBase = maghribHours < dhuhrHours ? dateComponents.addingDays(1) : dateComponents
        let maghribDate = toDateWithAdjustments(baseDate: maghribBase, utcHours: maghribHours, minuteAdjustment: adj.maghrib, rounding: rounding)

        let ishaBase = ishaHours < dhuhrHours ? dateComponents.addingDays(1) : dateComponents
        let ishaDate = toDateWithAdjustments(baseDate: ishaBase, utcHours: ishaHours, minuteAdjustment: adj.isha, rounding: rounding)

        let imsakDate = rawFajrDate.addingTimeInterval(Double(-10 + adj.imsak) * 60.0)

        let nextDate = dateComponents.addingDays(1)
        let nextSolar = SolarTime(coordinates: coordinates, dateComponents: nextDate)
        let nextDhuhrHours = nextSolar.transit
        guard let nextSunrise = nextSolar.sunrise else {
            return .unavailable(.nextDaySunriseNotVisible)
        }
        guard let nextSunset = nextSolar.sunset else {
            return .unavailable(.nextDaySunsetNotVisible)
        }
        guard let nextFajrHours = highLatitudeAdjustedTime(
            solarTime: nextSolar,
            angle: calculationParameters.fajrAngle,
            isAfterTransit: false,
            sunriseHours: nextSunrise,
            sunsetHours: nextSunset,
            rule: calculationParameters.highLatitudeRule
        ) else {
            return .unavailable(.nextDayFajrNotComputable)
        }

        let nextFajrBase = nextFajrHours > nextDhuhrHours ? nextDate.addingDays(-1) : nextDate
        let nextFajrDate = toDateWithAdjustments(baseDate: nextFajrBase, utcHours: nextFajrHours, minuteAdjustment: adj.fajr, rounding: rounding)
        let sunnah = SunnahTimes.from(maghrib: maghribDate, nextDayFajr: nextFajrDate)

        return .available(
            PrayerTimes(
                coordinates: coordinates,
                dateComponents: dateComponents,
                calculationParameters: calculationParameters,
                fajr: fajrDate,
                sunrise: sunriseDate,
                dhuha: dhuhaDate,
                dhuhr: dhuhrDate,
                asr: asrDate,
                maghrib: maghribDate,
                isha: ishaDate,
                imsak: imsakDate,
                sunnahTimes: sunnah
            )
        )
    }

    private static func highLatitudeAdjustedTime(
        solarTime: SolarTime,
        angle: Double,
        isAfterTransit: Bool,
        sunriseHours: Double,
        sunsetHours: Double,
        rule: HighLatitudeRule
    ) -> Double? {
        if let direct = solarTime.hourAngleForTwilight(angleDegrees: angle, isAfterTransit: isAfterTransit) {
            return direct
        }
        let nightLength = (24.0 + sunriseHours - sunsetHours).truncatingRemainder(dividingBy: 24.0)
        guard nightLength > 0.0 else { return nil }

        let nightPortion: Double
        switch rule {
        case .middleOfTheNight: nightPortion = 0.5
        case .seventhOfTheNight: nightPortion = 1.0 / 7.0
        case .twilightAngle: nightPortion = angle / 60.0
        }

        if isAfterTransit {
            return (sunsetHours + (nightLength * nightPortion)).truncatingRemainder(dividingBy: 24.0)
        } else {
            return (sunriseHours - (nightLength * nightPortion) + 24.0).truncatingRemainder(dividingBy: 24.0)
        }
    }

    private static func toDateWithAdjustments(
        baseDate: DateComponentsInput,
        utcHours: Double,
        minuteAdjustment: Int,
        rounding: RoundingType
    ) -> Date {
        let totalSeconds = Int64((utcHours * 3600.0).rounded())
        let baseMidnight = baseDate.utcMidnightDate() ?? Date(timeIntervalSince1970: 0)
        var date = baseMidnight.addingTimeInterval(Double(totalSeconds + Int64(minuteAdjustment) * 60))

        let epochSec = Int64(date.timeIntervalSince1970.rounded())
        let remainder = ((epochSec % 60) + 60) % 60
        switch rounding {
        case .nearest:
            let adjusted = remainder >= 30 ? epochSec + (60 - remainder) : epochSec - remainder
            date = Date(timeIntervalSince1970: Double(adjusted))
        case .up:
            let adjusted = remainder > 0 ? epochSec + (60 - remainder) : epochSec
            date = Date(timeIntervalSince1970: Double(adjusted))
        case .down:
            date = Date(timeIntervalSince1970: Double(epochSec - remainder))
        case .none:
            break
        }
        return date
    }
}

public enum PrayerScheduleCalculator {
    public static func calculateDay(
        date: DateComponentsInput,
        location: LocationInfo,
        settings: UserSettings
    ) -> PrayerTimes? {
        let isCustom = settings.calculationMethod == .custom
        let params = CalculationParameters(
            method: settings.calculationMethod,
            fajrAngle: isCustom ? settings.customFajrAngle : settings.calculationMethod.fajrAngle,
            ishaAngle: isCustom ? settings.customIshaAngle : settings.calculationMethod.ishaAngle,
            ishaInterval: isCustom ? settings.customIshaInterval : settings.calculationMethod.ishaInterval,
            maghribAngle: isCustom ? settings.customMaghribAngle : settings.calculationMethod.maghribAngle,
            madhab: settings.madhab,
            highLatitudeRule: settings.highLatitudeRule,
            prayerAdjustments: settings.prayerAdjustments,
            rounding: .nearest
        )
        return PrayerTimes.calculate(
            coordinates: location.coordinates,
            dateComponents: date,
            calculationParameters: params
        ).value
    }

    public static func calculateMonth(
        year: Int,
        month: Int,
        location: LocationInfo,
        settings: UserSettings
    ) -> [PrayerTimes] {
        let totalDays = daysInMonth(year: year, month: month)
        return (1...totalDays).compactMap { day in
            calculateDay(
                date: DateComponentsInput(year: year, month: month, day: day),
                location: location,
                settings: settings
            )
        }
    }

    public static func daysInMonth(year: Int, month: Int) -> Int {
        switch month {
        case 2:
            let isLeap = (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
            return isLeap ? 29 : 28
        case 4, 6, 9, 11:
            return 30
        default:
            return 31
        }
    }
}
