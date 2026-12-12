import Foundation

public enum SunMath {
    private static let searchStepMillis: Int64 = 10 * 60 * 1000

    public static func julianDay(epochMillis: Int64) -> Double {
        Double(epochMillis) / 86_400_000.0 + 2_440_587.5
    }

    private static func julianCentury(_ julianDay: Double) -> Double {
        (julianDay - 2_451_545.0) / 36_525.0
    }

    public static func computeSunPosition(
        observerLat: Double,
        observerLon: Double,
        elevationM: Double,
        epochMillis: Int64
    ) -> CelestialPosition {
        let jd = julianDay(epochMillis: epochMillis)
        let t = julianCentury(jd)

        let l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).unwindAngle()
        let m = (357.52911 + t * (35999.05029 - 0.0001537 * t)).unwindAngle()

        let mRad = m.toRadians()
        let c = (1.914602 - t * (0.004817 + 0.000014 * t)) * sin(mRad)
            + (0.019993 - 0.000101 * t) * sin(2.0 * mRad)
            + 0.000289 * sin(3.0 * mRad)

        let trueLong = (l0 + c).unwindAngle()
        let omega = 125.04 - 1934.136 * t
        let lambda = trueLong - 0.00569 - 0.00474 * sin(omega.toRadians())

        let meanObliq = 23.439291 - t * (0.0130042 + t * (0.00000016 - t * 0.000000504))
        let trueObliq = meanObliq + 0.00256 * cos(omega.toRadians())

        let lambdaRad = lambda.toRadians()
        let obliqRad = trueObliq.toRadians()

        let raRad = atan2(cos(obliqRad) * sin(lambdaRad), cos(lambdaRad))
        let decRad = asin(sin(obliqRad) * sin(lambdaRad))

        let gmst0 = 280.46061837 + 360.98564736629 * (jd - 2_451_545.0)
            + t * t * 0.000387933 - (t * t * t) / 38_710_000.0
        let gmst = gmst0.unwindAngle()

        let lst = (gmst + observerLon).unwindAngle().toRadians()
        let ha = lst - raRad

        let latRad = observerLat.toRadians()
        let sinLat = sin(latRad)
        let cosLat = cos(latRad)
        let sinDec = sin(decRad)
        let cosDec = cos(decRad)

        let altitudeRad = asin(max(-1.0, min(1.0, sinLat * sinDec + cosLat * cosDec * cos(ha))))
        let tanDecTerm = (sinDec / cosDec) * cosLat
        let azimuthRad = atan2(sin(ha), cos(ha) * sinLat - tanDecTerm) + .pi

        let distanceKm = 149_597_870.7 * (1.00014 - 0.01671 * cos(mRad) - 0.00014 * cos(2.0 * mRad))
        return CelestialPosition(
            azimuth: azimuthRad.toDegrees().unwindAngle(),
            altitude: altitudeRad.toDegrees(),
            distanceKm: distanceKm
        )
    }

    public static func computeSunRise(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64? {
        findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -0.833, isRising: true, timeZone: timeZone)
    }

    public static func computeSunSet(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64? {
        findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -0.833, isRising: false, timeZone: timeZone)
    }

    public static func computeSolarNoon(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64 {
        let date = Date(timeIntervalSince1970: Double(dateMillis) / 1000.0)
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        var comps = cal.dateComponents([.year, .month, .day], from: date)
        comps.hour = 12
        comps.minute = 0
        comps.second = 0
        let localNoonMillis = Int64((cal.date(from: comps) ?? date).timeIntervalSince1970 * 1000.0)

        var approx = localNoonMillis + Int64((zoneOffsetMinutes(at: localNoonMillis, timeZone: timeZone) - lon * 4.0) * 60_000.0)
        for _ in 0...2 {
            let offsetMin = zoneOffsetMinutes(at: approx, timeZone: timeZone)
            let eqTimeMin = equationOfTimeMinutes(epochMillis: approx)
            approx = localNoonMillis
                + Int64((offsetMin - lon * 4.0) * 60_000.0)
                - Int64(eqTimeMin * 60_000.0)
        }
        return approx
    }

    public static func computeTwilightTimes(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> TwilightTimes {
        TwilightTimes(
            civilDawn: findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -6.0, isRising: true, timeZone: timeZone),
            nauticalDawn: findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -12.0, isRising: true, timeZone: timeZone),
            astronomicalDawn: findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -18.0, isRising: true, timeZone: timeZone),
            astronomicalDusk: findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -18.0, isRising: false, timeZone: timeZone),
            nauticalDusk: findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -12.0, isRising: false, timeZone: timeZone),
            civilDusk: findSolarEvent(lat: lat, lon: lon, dateMillis: dateMillis, targetAlt: -6.0, isRising: false, timeZone: timeZone)
        )
    }

    static func dayBoundsMillis(for dateMillis: Int64, timeZone: TimeZone) -> (start: Int64, end: Int64) {
        let date = Date(timeIntervalSince1970: Double(dateMillis) / 1000.0)
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        let start = cal.startOfDay(for: date)
        let end = cal.date(byAdding: .day, value: 1, to: start) ?? start.addingTimeInterval(86_400)
        return (Int64(start.timeIntervalSince1970 * 1000.0), Int64(end.timeIntervalSince1970 * 1000.0))
    }

    private static func findSolarEvent(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        targetAlt: Double,
        isRising: BooleanFlag,
        timeZone: TimeZone
    ) -> Int64? {
        let bounds = dayBoundsMillis(for: dateMillis, timeZone: timeZone)
        return findAltitudeCrossing(
            lat: lat,
            lon: lon,
            startMillis: bounds.start,
            endMillis: bounds.end,
            targetAltitudeDeg: targetAlt,
            isRising: isRising
        )
    }

    typealias BooleanFlag = Bool

    private static func findAltitudeCrossing(
        lat: Double,
        lon: Double,
        startMillis: Int64,
        endMillis: Int64,
        targetAltitudeDeg: Double,
        isRising: Bool
    ) -> Int64? {
        guard endMillis > startMillis else { return nil }
        var beforeMillis = startMillis
        var beforeAltitude = computeSunPosition(observerLat: lat, observerLon: lon, elevationM: 0.0, epochMillis: beforeMillis).altitude

        while beforeMillis < endMillis {
            let afterMillis = min(beforeMillis + searchStepMillis, endMillis)
            let afterAltitude = computeSunPosition(observerLat: lat, observerLon: lon, elevationM: 0.0, epochMillis: afterMillis).altitude
            let crossed = isRising
                ? (beforeAltitude < targetAltitudeDeg && afterAltitude >= targetAltitudeDeg)
                : (beforeAltitude > targetAltitudeDeg && afterAltitude <= targetAltitudeDeg)

            if crossed {
                var low = beforeMillis
                var high = afterMillis
                for _ in 0..<24 {
                    let middle = (low + high) / 2
                    let altitude = computeSunPosition(observerLat: lat, observerLon: lon, elevationM: 0.0, epochMillis: middle).altitude
                    if (isRising && altitude < targetAltitudeDeg) || (!isRising && altitude > targetAltitudeDeg) {
                        low = middle
                    } else {
                        high = middle
                    }
                }
                return (low + high) / 2
            }
            beforeMillis = afterMillis
            beforeAltitude = afterAltitude
        }
        return nil
    }

    private static func equationOfTimeMinutes(epochMillis: Int64) -> Double {
        let jd = julianDay(epochMillis: epochMillis)
        let t = julianCentury(jd)
        let l0 = (280.46646 + t * (36000.76983 + t * 0.0003032)).unwindAngle()
        let m = (357.52911 + t * (35999.05029 - 0.0001537 * t)).unwindAngle()
        let eccentricity = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)
        let obliquity = 23.439291 - t * (0.0130042 + t * (0.00000016 - t * 0.000000504))
        let yRoot = tan((obliquity / 2.0).toRadians())
        let y = yRoot * yRoot
        let l0Rad = l0.toRadians()
        let mRad = m.toRadians()
        let eq = y * sin(2.0 * l0Rad)
            - 2.0 * eccentricity * sin(mRad)
            + 4.0 * eccentricity * y * sin(mRad) * cos(2.0 * l0Rad)
            - 0.5 * y * y * sin(4.0 * l0Rad)
            - 1.25 * eccentricity * eccentricity * sin(2.0 * mRad)
        return eq.toDegrees() * 4.0
    }

    private static func zoneOffsetMinutes(at epochMillis: Int64, timeZone: TimeZone) -> Double {
        let seconds = Double(timeZone.secondsFromGMT(for: Date(timeIntervalSince1970: Double(epochMillis) / 1000.0)))
        return seconds / 60.0
    }
}
