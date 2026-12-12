import Foundation

public struct ObserverLocation: Codable, Equatable, Sendable {
    public let latitude: Double
    public let longitude: Double
    public let elevationMeters: Double
    public let timeZoneId: String

    public init(latitude: Double, longitude: Double, elevationMeters: Double = 0.0, timeZoneId: String = "UTC") {
        self.latitude = latitude
        self.longitude = longitude
        self.elevationMeters = elevationMeters
        self.timeZoneId = timeZoneId
    }
}

public struct CelestialPosition: Codable, Equatable, Sendable {
    public let azimuth: Double
    public let altitude: Double
    public let distanceKm: Double

    public init(azimuth: Double, altitude: Double, distanceKm: Double) {
        self.azimuth = azimuth
        self.altitude = altitude
        self.distanceKm = distanceKm
    }
}

public struct TwilightTimes: Codable, Equatable, Sendable {
    public let civilDawn: Int64?
    public let nauticalDawn: Int64?
    public let astronomicalDawn: Int64?
    public let astronomicalDusk: Int64?
    public let nauticalDusk: Int64?
    public let civilDusk: Int64?

    public init(
        civilDawn: Int64?,
        nauticalDawn: Int64?,
        astronomicalDawn: Int64?,
        astronomicalDusk: Int64?,
        nauticalDusk: Int64?,
        civilDusk: Int64?
    ) {
        self.civilDawn = civilDawn
        self.nauticalDawn = nauticalDawn
        self.astronomicalDawn = astronomicalDawn
        self.astronomicalDusk = astronomicalDusk
        self.nauticalDusk = nauticalDusk
        self.civilDusk = civilDusk
    }
}

public struct GoldenBlueHourWindow: Codable, Equatable, Sendable {
    public let startMillis: Int64
    public let endMillis: Int64

    public init(startMillis: Int64, endMillis: Int64) {
        self.startMillis = startMillis
        self.endMillis = endMillis
    }
}

public struct GoldenBlueHour: Codable, Equatable, Sendable {
    public let morningBlueHour: GoldenBlueHourWindow?
    public let morningGoldenHour: GoldenBlueHourWindow?
    public let eveningGoldenHour: GoldenBlueHourWindow?
    public let eveningBlueHour: GoldenBlueHourWindow?

    public init(
        morningBlueHour: GoldenBlueHourWindow?,
        morningGoldenHour: GoldenBlueHourWindow?,
        eveningGoldenHour: GoldenBlueHourWindow?,
        eveningBlueHour: GoldenBlueHourWindow?
    ) {
        self.morningBlueHour = morningBlueHour
        self.morningGoldenHour = morningGoldenHour
        self.eveningGoldenHour = eveningGoldenHour
        self.eveningBlueHour = eveningBlueHour
    }
}

public enum SolarPhase: String, Codable, CaseIterable, Sendable {
    case night = "NIGHT"
    case astronomicalTwilight = "ASTRONOMICAL_TWILIGHT"
    case nauticalTwilight = "NAUTICAL_TWILIGHT"
    case blueHour = "BLUE_HOUR"
    case civilTwilight = "CIVIL_TWILIGHT"
    case goldenHour = "GOLDEN_HOUR"
    case day = "DAY"

    public var displayName: String {
        switch self {
        case .night: return "Night"
        case .astronomicalTwilight: return "Astronomical Twilight"
        case .nauticalTwilight: return "Nautical Twilight"
        case .blueHour: return "Blue Hour"
        case .civilTwilight: return "Civil Twilight"
        case .goldenHour: return "Golden Hour"
        case .day: return "Day"
        }
    }

    public func localizedName(language: AppLanguage) -> String {
        switch language {
        case .english:
            return self == .day ? "Daylight" : displayName
        case .indonesian:
            switch self {
            case .night: return "Malam"
            case .astronomicalTwilight: return "Senja Astronomis"
            case .nauticalTwilight: return "Senja Nautikal"
            case .blueHour: return "Blue Hour"
            case .civilTwilight: return "Senja Sipil"
            case .goldenHour: return "Golden Hour"
            case .day: return "Siang"
            }
        }
    }
}

public struct SunState: Equatable, Sendable {
    public let position: CelestialPosition
    public let riseMillis: Int64?
    public let setMillis: Int64?
    public let noonMillis: Int64?
    public let azimuthAtRise: Double?
    public let azimuthAtSet: Double?
    public let twilight: TwilightTimes
    public let goldenBlueHour: GoldenBlueHour
    public let currentPhase: SolarPhase
}

public enum MoonPhase: String, Codable, CaseIterable, Sendable {
    case newMoon = "NEW_MOON"
    case waxingCrescent = "WAXING_CRESCENT"
    case firstQuarter = "FIRST_QUARTER"
    case waxingGibbous = "WAXING_GIBBOUS"
    case fullMoon = "FULL_MOON"
    case waningGibbous = "WANING_GIBBOUS"
    case lastQuarter = "LAST_QUARTER"
    case waningCrescent = "WANING_CRESCENT"

    public var displayName: String {
        switch self {
        case .newMoon: return "New Moon"
        case .waxingCrescent: return "Waxing Crescent"
        case .firstQuarter: return "First Quarter"
        case .waxingGibbous: return "Waxing Gibbous"
        case .fullMoon: return "Full Moon"
        case .waningGibbous: return "Waning Gibbous"
        case .lastQuarter: return "Last Quarter"
        case .waningCrescent: return "Waning Crescent"
        }
    }

    public var phaseOrdinal: Int {
        switch self {
        case .newMoon: return 0
        case .waxingCrescent: return 1
        case .firstQuarter: return 2
        case .waxingGibbous: return 3
        case .fullMoon: return 4
        case .waningGibbous: return 5
        case .lastQuarter: return 6
        case .waningCrescent: return 7
        }
    }

    public func localizedName(language: AppLanguage) -> String {
        switch language {
        case .english: return displayName
        case .indonesian:
            switch self {
            case .newMoon: return "Bulan Baru"
            case .waxingCrescent: return "Sabit Muda"
            case .firstQuarter: return "Kuartir Awal"
            case .waxingGibbous: return "Cembung Awal"
            case .fullMoon: return "Bulan Purnama"
            case .waningGibbous: return "Cembung Akhir"
            case .lastQuarter: return "Kuartir Akhir"
            case .waningCrescent: return "Sabit Tua"
            }
        }
    }
}

public struct MoonState: Equatable, Sendable {
    public let position: CelestialPosition
    public let riseMillis: Int64?
    public let setMillis: Int64?
    public let transitMillis: Int64?
    public let azimuthAtRise: Double?
    public let phase: MoonPhase
    public let illuminationFraction: Double
    public let ageInDays: Double
    public let distanceKm: Double
    public let isApogee: Bool
    public let isPerigee: Bool
    public let azimuthAtSet: Double?
}

public struct HijriDate: Codable, Equatable, Hashable, Sendable {
    public let year: Int
    public let month: Int
    public let day: Int
    public let monthName: String

    public init(year: Int, month: Int, day: Int, monthName: String) {
        self.year = year
        self.month = month
        self.day = day
        self.monthName = monthName
    }

    public static let monthNames: [String] = [
        "Muharram", "Safar", "Rabi'ul Awwal", "Rabi'ul Akhir",
        "Jumadil Awwal", "Jumadil Akhir", "Rajab", "Sya'ban",
        "Ramadhan", "Syawwal", "Dzulqa'dah", "Dzulhijjah",
    ]
}

public struct Star: Codable, Equatable, Hashable, Sendable {
    public let hipId: Int
    public let name: String?
    public let ra: Double
    public let dec: Double
    public let magnitude: Double

    public init(hipId: Int, name: String? = nil, ra: Double, dec: Double, magnitude: Double) {
        self.hipId = hipId
        self.name = name
        self.ra = ra
        self.dec = dec
        self.magnitude = magnitude
    }
}

public struct StarPosition: Equatable, Hashable, Sendable {
    public let star: Star
    public let azimuth: Double
    public let altitude: Double

    public init(star: Star, azimuth: Double, altitude: Double) {
        self.star = star
        self.azimuth = azimuth
        self.altitude = altitude
    }
}

public struct ConstellationLine: Codable, Equatable, Hashable, Sendable {
    public let fromHipId: Int
    public let toHipId: Int

    public init(fromHipId: Int, toHipId: Int) {
        self.fromHipId = fromHipId
        self.toHipId = toHipId
    }
}

public struct Constellation: Codable, Equatable, Hashable, Sendable {
    public let abbreviation: String
    public let name: String
    public let lines: [ConstellationLine]

    public init(abbreviation: String, name: String, lines: [ConstellationLine]) {
        self.abbreviation = abbreviation
        self.name = name
        self.lines = lines
    }
}

public enum SkyEventType: String, Codable, CaseIterable, Sendable {
    case sunrise = "SUNRISE"
    case sunset = "SUNSET"
    case moonrise = "MOONRISE"
    case moonset = "MOONSET"
    case goldenHourMorningStart = "GOLDEN_HOUR_MORNING_START"
    case goldenHourMorningEnd = "GOLDEN_HOUR_MORNING_END"
    case goldenHourEveningStart = "GOLDEN_HOUR_EVENING_START"
    case goldenHourEveningEnd = "GOLDEN_HOUR_EVENING_END"
    case blueHourMorningStart = "BLUE_HOUR_MORNING_START"
    case blueHourMorningEnd = "BLUE_HOUR_MORNING_END"
    case blueHourEveningStart = "BLUE_HOUR_EVENING_START"
    case blueHourEveningEnd = "BLUE_HOUR_EVENING_END"
    case fullMoon = "FULL_MOON"
    case newMoon = "NEW_MOON"
}

public struct SkyEvent: Equatable, Sendable {
    public let type: SkyEventType
    public let epochMillis: Int64
    public let label: String
}

public struct SunInfo: Equatable, Sendable {
    public let calculationEpochMillis: Int64
    public let riseMillis: Int64?
    public let setMillis: Int64?
    public let noonMillis: Int64?
    public let azimuth: Double
    public let altitude: Double
    public let azimuthAtRise: Double?
    public let azimuthAtSet: Double?
    public let currentPhase: SolarPhase
    public let civilDawnMillis: Int64?
    public let civilDuskMillis: Int64?
    public let nauticalDawnMillis: Int64?
    public let nauticalDuskMillis: Int64?
    public let astronomicalDawnMillis: Int64?
    public let astronomicalDuskMillis: Int64?
    public let morningGoldenHourStartMillis: Int64?
    public let morningGoldenHourEndMillis: Int64?
    public let eveningGoldenHourStartMillis: Int64?
    public let eveningGoldenHourEndMillis: Int64?
    public let morningBlueHourStartMillis: Int64?
    public let morningBlueHourEndMillis: Int64?
    public let eveningBlueHourStartMillis: Int64?
    public let eveningBlueHourEndMillis: Int64?
    public let nextEventMillis: Int64?
    public let nextEventName: String?
}

public struct MoonInfo: Equatable, Sendable {
    public let riseMillis: Int64?
    public let setMillis: Int64?
    public let transitMillis: Int64?
    public let azimuth: Double
    public let altitude: Double
    public let azimuthAtRise: Double?
    public let azimuthAtSet: Double?
    public let phase: MoonPhase
    public let illuminationPercent: Double
    public let ageInDays: Double
    public let distanceKm: Double
    public let isApogee: Bool
    public let isPerigee: Bool
    public let nextRiseMillis: Int64?
}

public struct VisibleStarItem: Identifiable, Equatable, Hashable, Sendable {
    public var id: Int { hipId }
    public let hipId: Int
    public let name: String?
    public let azimuth: Double
    public let altitude: Double
    public let magnitude: Double
}

public struct StarMapData: Equatable, Sendable {
    public let visibleStars: [VisibleStarItem]
    public let constellations: [Constellation]
    public let sunAzimuth: Double
    public let sunAltitude: Double
    public let moonAzimuth: Double
    public let moonAltitude: Double
    public let moonPhase: MoonPhase
    public let observerLatitude: Double
    public let observerLongitude: Double
    public let epochMillis: Int64
}

public struct SunArcSample: Identifiable, Equatable, Sendable {
    public var id: Int { minuteOfDay }
    public let epochMillis: Int64
    public let minuteOfDay: Int
    public let altitude: Double
    public let azimuth: Double
    public let solarPhase: SolarPhase
}

public struct MoonCycleDay: Identifiable, Equatable, Sendable {
    public var id: Int { dayOfMonthOffset }
    public let epochMillis: Int64
    public let dayOfMonthOffset: Int
    public let phase: MoonPhase
    public let illuminationPercent: Double
    public let ageInDays: Double
}

public struct CalendarDay: Identifiable, Equatable, Sendable {
    public var id: Int { gregorianDay }
    public let gregorianEpochMillis: Int64
    public let gregorianDay: Int
    public let gregorianMonth: Int
    public let gregorianYear: Int
    public let hijriDay: Int
    public let hijriMonth: Int
    public let hijriYear: Int
    public let hijriMonthName: String
    public let prayerTimes: PrayerTimes?
    public let moonPhase: MoonPhase
    public let moonIlluminationPercent: Double
    public let isNewMoon: Bool
    public let isFullMoon: Bool
    public let goldenHourMorningStartMillis: Int64?
    public let sunriseMillis: Int64?
    public let sunsetMillis: Int64?
    public let isToday: Bool
}
