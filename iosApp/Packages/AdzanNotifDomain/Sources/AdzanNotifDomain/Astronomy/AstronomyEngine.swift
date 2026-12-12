import Foundation

public final class AstronomyEngine: @unchecked Sendable {
    private let stars: [Star]
    private let constellations: [Constellation]

    public init(bundle: Bundle? = nil) {
        let resolvedBundle = bundle ?? Self.defaultResourceBundle()
        self.stars = Self.loadJSON([Star].self, name: "star_catalog", bundle: resolvedBundle) ?? []
        self.constellations = Self.loadJSON([Constellation].self, name: "constellation_lines", bundle: resolvedBundle) ?? []
    }

    private static func defaultResourceBundle() -> Bundle {
        #if SWIFT_PACKAGE
        return Bundle.module
        #else
        return Bundle.main
        #endif
    }

    private static func loadJSON<T: Decodable>(_ type: T.Type, name: String, bundle: Bundle) -> T? {
        let candidates: [URL?] = [
            bundle.url(forResource: name, withExtension: "json"),
            bundle.url(forResource: name, withExtension: "json", subdirectory: "Resources"),
            Bundle.main.url(forResource: name, withExtension: "json"),
            Bundle.main.url(forResource: name, withExtension: "json", subdirectory: "Resources"),
        ]
        for candidate in candidates.compactMap({ $0 }) {
            if let data = try? Data(contentsOf: candidate),
               let decoded = try? JSONDecoder().decode(T.self, from: data) {
                return decoded
            }
        }
        return nil
    }

    public func getSunState(location: ObserverLocation, epochMillis: Int64) -> SunState {
        let lat = location.latitude
        let lon = location.longitude
        let el = location.elevationMeters
        let tz = TimeZone(identifier: location.timeZoneId) ?? TimeZone(secondsFromGMT: 0)!
        let pos = SunMath.computeSunPosition(observerLat: lat, observerLon: lon, elevationM: el, epochMillis: epochMillis)
        let riseMs = SunMath.computeSunRise(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz)
        let setMs = SunMath.computeSunSet(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz)

        return SunState(
            position: pos,
            riseMillis: riseMs,
            setMillis: setMs,
            noonMillis: SunMath.computeSolarNoon(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz),
            azimuthAtRise: riseMs.map { SunMath.computeSunPosition(observerLat: lat, observerLon: lon, elevationM: el, epochMillis: $0).azimuth },
            azimuthAtSet: setMs.map { SunMath.computeSunPosition(observerLat: lat, observerLon: lon, elevationM: el, epochMillis: $0).azimuth },
            twilight: SunMath.computeTwilightTimes(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz),
            goldenBlueHour: PhotoPhasePolicy.computeGoldenBlueHour(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz),
            currentPhase: PhotoPhasePolicy.classifySolarPhase(altitudeDeg: pos.altitude)
        )
    }

    public func getMoonState(location: ObserverLocation, epochMillis: Int64) -> MoonState {
        let lat = location.latitude
        let lon = location.longitude
        let el = location.elevationMeters
        let tz = TimeZone(identifier: location.timeZoneId) ?? TimeZone(secondsFromGMT: 0)!
        let riseMs = MoonMath.computeNextMoonRise(lat: lat, lon: lon, fromMillis: epochMillis, timeZone: tz)
        let setMs = MoonMath.computeMoonSet(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz)
        let dist = MoonMath.computeMoonDistanceKm(epochMillis: epochMillis)

        return MoonState(
            position: MoonMath.computeMoonPosition(lat: lat, lon: lon, elevationM: el, epochMillis: epochMillis),
            riseMillis: riseMs,
            setMillis: setMs,
            transitMillis: MoonMath.computeMoonTransit(lat: lat, lon: lon, dateMillis: epochMillis, timeZone: tz),
            azimuthAtRise: riseMs.map { MoonMath.computeMoonPosition(lat: lat, lon: lon, elevationM: el, epochMillis: $0).azimuth },
            phase: MoonMath.computeMoonPhase(epochMillis: epochMillis),
            illuminationFraction: MoonMath.computeMoonIllumination(epochMillis: epochMillis),
            ageInDays: MoonMath.computeMoonAgeInDays(epochMillis: epochMillis),
            distanceKm: dist,
            isApogee: dist > 404_000.0,
            isPerigee: dist < 365_000.0,
            azimuthAtSet: setMs.map { MoonMath.computeMoonPosition(lat: lat, lon: lon, elevationM: el, epochMillis: $0).azimuth }
        )
    }

    public func getHijriDate(gregorianEpochMillis: Int64, timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!) -> HijriDate {
        HijriCalendar.toHijri(gregorianEpochMillis: gregorianEpochMillis, timeZone: timeZone)
    }

    public func getVisibleStars(location: ObserverLocation, epochMillis: Int64) -> [StarPosition] {
        stars
            .map { StarMath.computeStarPosition(star: $0, lat: location.latitude, lon: location.longitude, epochMillis: epochMillis) }
            .filter { $0.altitude > -5.0 }
    }

    public func getCatalogCount() -> Int { stars.count }
    public func getConstellations() -> [Constellation] { constellations }

    public func getDayEvents(location: ObserverLocation, dateEpochMillis: Int64) -> [SkyEvent] {
        var events: [SkyEvent] = []
        let tz = TimeZone(identifier: location.timeZoneId) ?? TimeZone(secondsFromGMT: 0)!
        let sun = getSunState(location: location, epochMillis: dateEpochMillis)
        let moon = getMoonState(location: location, epochMillis: dateEpochMillis)
        let moonriseForDay = MoonMath.computeMoonRise(lat: location.latitude, lon: location.longitude, dateMillis: dateEpochMillis, timeZone: tz)

        if let rise = sun.riseMillis {
            events.append(SkyEvent(type: .sunrise, epochMillis: rise, label: SkyEventType.sunrise.rawValue))
        }
        if let set = sun.setMillis {
            events.append(SkyEvent(type: .sunset, epochMillis: set, label: SkyEventType.sunset.rawValue))
        }
        if let mRise = moonriseForDay {
            events.append(SkyEvent(type: .moonrise, epochMillis: mRise, label: SkyEventType.moonrise.rawValue))
        }
        if let mSet = moon.setMillis {
            events.append(SkyEvent(type: .moonset, epochMillis: mSet, label: SkyEventType.moonset.rawValue))
        }
        if let mgStart = sun.goldenBlueHour.morningGoldenHour?.startMillis {
            events.append(SkyEvent(type: .goldenHourMorningStart, epochMillis: mgStart, label: SkyEventType.goldenHourMorningStart.rawValue))
        }
        if let mgEnd = sun.goldenBlueHour.morningGoldenHour?.endMillis {
            events.append(SkyEvent(type: .goldenHourMorningEnd, epochMillis: mgEnd, label: SkyEventType.goldenHourMorningEnd.rawValue))
        }
        if let egStart = sun.goldenBlueHour.eveningGoldenHour?.startMillis {
            events.append(SkyEvent(type: .goldenHourEveningStart, epochMillis: egStart, label: SkyEventType.goldenHourEveningStart.rawValue))
        }
        if let egEnd = sun.goldenBlueHour.eveningGoldenHour?.endMillis {
            events.append(SkyEvent(type: .goldenHourEveningEnd, epochMillis: egEnd, label: SkyEventType.goldenHourEveningEnd.rawValue))
        }
        if let mbStart = sun.goldenBlueHour.morningBlueHour?.startMillis {
            events.append(SkyEvent(type: .blueHourMorningStart, epochMillis: mbStart, label: SkyEventType.blueHourMorningStart.rawValue))
        }
        if let mbEnd = sun.goldenBlueHour.morningBlueHour?.endMillis {
            events.append(SkyEvent(type: .blueHourMorningEnd, epochMillis: mbEnd, label: SkyEventType.blueHourMorningEnd.rawValue))
        }
        if let ebStart = sun.goldenBlueHour.eveningBlueHour?.startMillis {
            events.append(SkyEvent(type: .blueHourEveningStart, epochMillis: ebStart, label: SkyEventType.blueHourEveningStart.rawValue))
        }
        if let ebEnd = sun.goldenBlueHour.eveningBlueHour?.endMillis {
            events.append(SkyEvent(type: .blueHourEveningEnd, epochMillis: ebEnd, label: SkyEventType.blueHourEveningEnd.rawValue))
        }
        if let fullMoon = MoonMath.computePhaseEvent(dateMillis: dateEpochMillis, targetPhase: .fullMoon, timeZone: tz) {
            events.append(SkyEvent(type: .fullMoon, epochMillis: fullMoon, label: SkyEventType.fullMoon.rawValue))
        }
        if let newMoon = MoonMath.computePhaseEvent(dateMillis: dateEpochMillis, targetPhase: .newMoon, timeZone: tz) {
            events.append(SkyEvent(type: .newMoon, epochMillis: newMoon, label: SkyEventType.newMoon.rawValue))
        }
        return events.sorted { $0.epochMillis < $1.epochMillis }
    }
}

public final class AstronomyCalculator: @unchecked Sendable {
    public let engine: AstronomyEngine

    public init(engine: AstronomyEngine = AstronomyEngine()) {
        self.engine = engine
    }

    public func getSunInfo(location: LocationInfo, epochMillis: Int64) -> SunInfo {
        let obs = location.toObserverLocation()
        let state = engine.getSunState(location: obs, epochMillis: epochMillis)
        let nextEv = nextSunEvent(observer: obs, fromMillis: epochMillis)

        return SunInfo(
            calculationEpochMillis: epochMillis,
            riseMillis: state.riseMillis,
            setMillis: state.setMillis,
            noonMillis: state.noonMillis,
            azimuth: state.position.azimuth,
            altitude: state.position.altitude,
            azimuthAtRise: state.azimuthAtRise,
            azimuthAtSet: state.azimuthAtSet,
            currentPhase: state.currentPhase,
            civilDawnMillis: state.twilight.civilDawn,
            civilDuskMillis: state.twilight.civilDusk,
            nauticalDawnMillis: state.twilight.nauticalDawn,
            nauticalDuskMillis: state.twilight.nauticalDusk,
            astronomicalDawnMillis: state.twilight.astronomicalDawn,
            astronomicalDuskMillis: state.twilight.astronomicalDusk,
            morningGoldenHourStartMillis: state.goldenBlueHour.morningGoldenHour?.startMillis,
            morningGoldenHourEndMillis: state.goldenBlueHour.morningGoldenHour?.endMillis,
            eveningGoldenHourStartMillis: state.goldenBlueHour.eveningGoldenHour?.startMillis,
            eveningGoldenHourEndMillis: state.goldenBlueHour.eveningGoldenHour?.endMillis,
            morningBlueHourStartMillis: state.goldenBlueHour.morningBlueHour?.startMillis,
            morningBlueHourEndMillis: state.goldenBlueHour.morningBlueHour?.endMillis,
            eveningBlueHourStartMillis: state.goldenBlueHour.eveningBlueHour?.startMillis,
            eveningBlueHourEndMillis: state.goldenBlueHour.eveningBlueHour?.endMillis,
            nextEventMillis: nextEv?.0,
            nextEventName: nextEv?.1
        )
    }

    public func getMoonInfo(location: LocationInfo, epochMillis: Int64) -> MoonInfo {
        let obs = location.toObserverLocation()
        let state = engine.getMoonState(location: obs, epochMillis: epochMillis)
        let nextRise = nextMoonrise(observer: obs, fromMillis: epochMillis, todayRiseMillis: state.riseMillis)
        return MoonInfo(
            riseMillis: nextRise,
            setMillis: state.setMillis,
            transitMillis: state.transitMillis,
            azimuth: state.position.azimuth,
            altitude: state.position.altitude,
            azimuthAtRise: state.azimuthAtRise,
            azimuthAtSet: state.azimuthAtSet,
            phase: state.phase,
            illuminationPercent: state.illuminationFraction * 100.0,
            ageInDays: state.ageInDays,
            distanceKm: state.distanceKm,
            isApogee: state.isApogee,
            isPerigee: state.isPerigee,
            nextRiseMillis: nextRise
        )
    }

    public func getStarMapData(location: LocationInfo, epochMillis: Int64) -> StarMapData {
        let obs = location.toObserverLocation()
        let stars = engine.getVisibleStars(location: obs, epochMillis: epochMillis).map { sp in
            VisibleStarItem(
                hipId: sp.star.hipId,
                name: sp.star.name,
                azimuth: sp.azimuth,
                altitude: sp.altitude,
                magnitude: sp.star.magnitude
            )
        }
        let sun = engine.getSunState(location: obs, epochMillis: epochMillis).position
        let moon = engine.getMoonState(location: obs, epochMillis: epochMillis)
        return StarMapData(
            visibleStars: stars,
            constellations: engine.getConstellations(),
            sunAzimuth: sun.azimuth,
            sunAltitude: sun.altitude,
            moonAzimuth: moon.position.azimuth,
            moonAltitude: moon.position.altitude,
            moonPhase: moon.phase,
            observerLatitude: location.latitude,
            observerLongitude: location.longitude,
            epochMillis: epochMillis
        )
    }

    public func getHijriDate(gregorianEpochMillis: Int64, timeZoneId: String) -> HijriDate {
        let tz = TimeZone(identifier: timeZoneId) ?? TimeZone(secondsFromGMT: 0)!
        return engine.getHijriDate(gregorianEpochMillis: gregorianEpochMillis, timeZone: tz)
    }

    public func getMonthCalendar(
        location: LocationInfo,
        year: Int,
        month: Int,
        settings: UserSettings,
        today: DateComponentsInput
    ) -> [CalendarDay] {
        let tz = location.timeZone
        let obs = location.toObserverLocation()
        let daysCount = PrayerScheduleCalculator.daysInMonth(year: year, month: month)
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz

        return (1...daysCount).map { day in
            let dateComp = DateComponentsInput(year: year, month: month, day: day)
            var dc = DateComponents()
            dc.year = year
            dc.month = month
            dc.day = day
            dc.hour = 12
            let noonDate = cal.date(from: dc) ?? Date()
            let noonMillis = Int64(noonDate.timeIntervalSince1970 * 1000.0)

            let sunState = engine.getSunState(location: obs, epochMillis: noonMillis)
            let moonState = engine.getMoonState(location: obs, epochMillis: noonMillis)
            let hijri = engine.getHijriDate(gregorianEpochMillis: noonMillis, timeZone: tz)
            let prayers = PrayerScheduleCalculator.calculateDay(date: dateComp, location: location, settings: settings)

            return CalendarDay(
                gregorianEpochMillis: noonMillis,
                gregorianDay: day,
                gregorianMonth: month,
                gregorianYear: year,
                hijriDay: hijri.day,
                hijriMonth: hijri.month,
                hijriYear: hijri.year,
                hijriMonthName: hijri.monthName,
                prayerTimes: prayers,
                moonPhase: moonState.phase,
                moonIlluminationPercent: moonState.illuminationFraction * 100.0,
                isNewMoon: moonState.phase == .newMoon,
                isFullMoon: moonState.phase == .fullMoon,
                goldenHourMorningStartMillis: sunState.goldenBlueHour.morningGoldenHour?.startMillis,
                sunriseMillis: sunState.riseMillis,
                sunsetMillis: sunState.setMillis,
                isToday: dateComp == today
            )
        }
    }

    public func getUpcomingEvents(location: LocationInfo, fromMillis: Int64, days: Int) -> [SkyEvent] {
        let obs = location.toObserverLocation()
        let tz = location.timeZone
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz
        let startDate = Date(timeIntervalSince1970: Double(fromMillis) / 1000.0)
        var events: [SkyEvent] = []

        for offset in 0..<max(1, days) {
            let targetDate = cal.date(byAdding: .day, value: offset, to: startDate) ?? startDate
            var comps = cal.dateComponents([.year, .month, .day], from: targetDate)
            comps.hour = 12
            let noonMillis = Int64((cal.date(from: comps) ?? targetDate).timeIntervalSince1970 * 1000.0)
            events.append(contentsOf: engine.getDayEvents(location: obs, dateEpochMillis: noonMillis))
        }
        return events.sorted { $0.epochMillis < $1.epochMillis }
    }

    public func getSunDayCurve(location: LocationInfo, dateEpochMillis: Int64, stepMinutes: Int = 20) -> [SunArcSample] {
        let tz = location.timeZone
        let obs = location.toObserverLocation()
        let bounds = SunMath.dayBoundsMillis(for: dateEpochMillis, timeZone: tz)
        let safeStep = min(max(stepMinutes, 5), 60)
        var samples: [SunArcSample] = []
        var minute = 0
        while minute <= 24 * 60 {
            let sampleMs = bounds.start + Int64(minute) * 60_000
            let state = engine.getSunState(location: obs, epochMillis: sampleMs)
            samples.append(
                SunArcSample(
                    epochMillis: sampleMs,
                    minuteOfDay: minute,
                    altitude: state.position.altitude,
                    azimuth: state.position.azimuth,
                    solarPhase: state.currentPhase
                )
            )
            minute += safeStep
        }
        return samples
    }

    public func getMoonCycle(location: LocationInfo, startEpochMillis: Int64, days: Int = 30) -> [MoonCycleDay] {
        let tz = location.timeZone
        let obs = location.toObserverLocation()
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz
        let baseDate = Date(timeIntervalSince1970: Double(startEpochMillis) / 1000.0)
        let count = min(max(days, 1), 35)

        return (0..<count).map { offset in
            let targetDate = cal.date(byAdding: .day, value: offset, to: baseDate) ?? baseDate
            var comps = cal.dateComponents([.year, .month, .day], from: targetDate)
            comps.hour = 12
            let noonMillis = Int64((cal.date(from: comps) ?? targetDate).timeIntervalSince1970 * 1000.0)
            let moon = engine.getMoonState(location: obs, epochMillis: noonMillis)
            return MoonCycleDay(
                epochMillis: noonMillis,
                dayOfMonthOffset: offset,
                phase: moon.phase,
                illuminationPercent: moon.illuminationFraction * 100.0,
                ageInDays: moon.ageInDays
            )
        }
    }

    private func nextMoonrise(observer: ObserverLocation, fromMillis: Int64, todayRiseMillis: Int64?) -> Int64? {
        if let todayRiseMillis, todayRiseMillis > fromMillis {
            return todayRiseMillis
        }
        let tz = TimeZone(identifier: observer.timeZoneId) ?? TimeZone(secondsFromGMT: 0)!
        var cal = Calendar(identifier: observer.timeZoneId.isEmpty ? .gregorian : .gregorian)
        cal.timeZone = tz
        let baseDate = Date(timeIntervalSince1970: Double(fromMillis) / 1000.0)
        for offset in 1...3 {
            let target = cal.date(byAdding: .day, value: offset, to: baseDate) ?? baseDate
            var comps = cal.dateComponents([.year, .month, .day], from: target)
            comps.hour = 12
            let noonMs = Int64((cal.date(from: comps) ?? target).timeIntervalSince1970 * 1000.0)
            if let rise = engine.getMoonState(location: observer, epochMillis: noonMs).riseMillis, rise > fromMillis {
                return rise
            }
        }
        return nil
    }

    private func nextSunEvent(observer: ObserverLocation, fromMillis: Int64) -> (Int64, String)? {
        let tz = TimeZone(identifier: observer.timeZoneId) ?? TimeZone(secondsFromGMT: 0)!
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz
        let baseDate = Date(timeIntervalSince1970: Double(fromMillis) / 1000.0)
        var candidates: [(Int64, String)] = []

        for offset in 0...1 {
            let target = cal.date(byAdding: .day, value: offset, to: baseDate) ?? baseDate
            var comps = cal.dateComponents([.year, .month, .day], from: target)
            comps.hour = 12
            let noonMs = Int64((cal.date(from: comps) ?? target).timeIntervalSince1970 * 1000.0)
            let sun = engine.getSunState(location: observer, epochMillis: noonMs)
            if let dawn = sun.twilight.civilDawn, dawn > fromMillis {
                candidates.append((dawn, "CIVIL_TWILIGHT_DAWN"))
            }
            if let dusk = sun.twilight.civilDusk, dusk > fromMillis {
                candidates.append((dusk, "CIVIL_TWILIGHT_DUSK"))
            }
            for ev in engine.getDayEvents(location: observer, dateEpochMillis: noonMs) {
                switch ev.type {
                case .sunrise, .sunset,
                     .goldenHourMorningStart, .goldenHourMorningEnd,
                     .goldenHourEveningStart, .goldenHourEveningEnd,
                     .blueHourMorningStart, .blueHourMorningEnd,
                     .blueHourEveningStart, .blueHourEveningEnd:
                    if ev.epochMillis > fromMillis {
                        candidates.append((ev.epochMillis, ev.type.rawValue))
                    }
                default:
                    break
                }
            }
        }
        return candidates.min { $0.0 < $1.0 }
    }
}
