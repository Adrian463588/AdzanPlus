import Foundation

public enum MoonMath {
    private static let searchStepMillis: Int64 = 10 * 60 * 1000

    private static func julianDay(_ epochMillis: Int64) -> Double {
        Double(epochMillis) / 86_400_000.0 + 2_440_587.5
    }

    private static func julianCentury(_ julianDay: Double) -> Double {
        (julianDay - 2_451_545.0) / 36_525.0
    }

    public static func computeMoonPosition(
        lat: Double,
        lon: Double,
        elevationM: Double,
        epochMillis: Int64
    ) -> CelestialPosition {
        let jd = julianDay(epochMillis)
        let t = julianCentury(jd)

        let lPrime = (218.3164477 + 481267.88123421 * t - 0.0015786 * t * t).unwindAngle()
        let d = (297.8501921 + 445267.1114034 * t - 0.0018819 * t * t).unwindAngle()
        let m = (357.5291092 + 35999.0502909 * t - 0.0001536 * t * t).unwindAngle()
        let mPrime = (134.9633964 + 477198.8675055 * t + 0.0087414 * t * t).unwindAngle()
        let f = (93.2720950 + 483202.0175233 * t - 0.0036539 * t * t).unwindAngle()

        let dRad = d.toRadians()
        let mRad = m.toRadians()
        let mPrimeRad = mPrime.toRadians()
        let fRad = f.toRadians()

        let sumL = 22640.0 * sin(mPrimeRad) - 4586.0 * sin(mPrimeRad - 2.0 * dRad)
            + 2370.0 * sin(2.0 * dRad) + 192.0 * sin(mPrimeRad + 2.0 * dRad)
            - 110.0 * sin(mPrimeRad + mRad) - 148.0 * sin(mPrimeRad - mRad)
            - 206.0 * sin(mPrimeRad + mRad - 2.0 * dRad)
            - 125.0 * sin(dRad) - 212.0 * sin(2.0 * mPrimeRad - 2.0 * dRad)
            - 412.0 * sin(2.0 * mPrimeRad) - 55.0 * sin(2.0 * fRad - 2.0 * dRad)

        let lambda = lPrime + sumL / 1_000_000.0

        let sumB = 5128.0 * sin(fRad) + 280.0 * sin(mPrimeRad + fRad) + 277.0 * sin(mPrimeRad - fRad)
            + 173.0 * sin(fRad - 2.0 * dRad) + 55.0 * sin(mPrimeRad + fRad - 2.0 * dRad)
            + 46.0 * sin(mPrimeRad - fRad + 2.0 * dRad) + 32.0 * sin(fRad + 2.0 * dRad)
            + 15.0 * sin(mPrimeRad + fRad + 2.0 * dRad)
        let beta = sumB / 1_000_000.0

        let distanceKm = computeMoonDistanceKm(epochMillis: epochMillis)

        let lambdaRad = lambda.toRadians()
        let betaRad = beta.toRadians()
        let obliqRad = (23.439291 - 0.0130042 * t).toRadians()

        let raRad = atan2(sin(lambdaRad) * cos(obliqRad) - tan(betaRad) * sin(obliqRad), cos(lambdaRad))
        let decRad = asin(max(-1.0, min(1.0, sin(betaRad) * cos(obliqRad) + cos(betaRad) * sin(obliqRad) * sin(lambdaRad))))

        let gmst0 = 280.46061837 + 360.98564736629 * (jd - 2_451_545.0)
            + t * t * 0.000387933 - (t * t * t) / 38_710_000.0
        let lst = (gmst0.unwindAngle() + lon).unwindAngle().toRadians()

        let ha = lst - raRad
        let latRad = lat.toRadians()
        let altitudeRad = asin(max(-1.0, min(1.0, sin(latRad) * sin(decRad) + cos(latRad) * cos(decRad) * cos(ha))))
        let azimuthRad = atan2(sin(ha), cos(ha) * sin(latRad) - tan(decRad) * cos(latRad)) + .pi

        return CelestialPosition(
            azimuth: azimuthRad.toDegrees().unwindAngle(),
            altitude: altitudeRad.toDegrees(),
            distanceKm: distanceKm
        )
    }

    public static func computeMoonPhase(epochMillis: Int64) -> MoonPhase {
        let d = computeMeanElongation(epochMillis: epochMillis)
        let fraction = d / 360.0
        if fraction < 1.0 / 16.0 || fraction >= 15.0 / 16.0 { return .newMoon }
        if fraction < 3.0 / 16.0 { return .waxingCrescent }
        if fraction < 5.0 / 16.0 { return .firstQuarter }
        if fraction < 7.0 / 16.0 { return .waxingGibbous }
        if fraction < 9.0 / 16.0 { return .fullMoon }
        if fraction < 11.0 / 16.0 { return .waningGibbous }
        if fraction < 13.0 / 16.0 { return .lastQuarter }
        return .waningCrescent
    }

    public static func computePhaseEvent(
        dateMillis: Int64,
        targetPhase: MoonPhase,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64? {
        let bounds = SunMath.dayBoundsMillis(for: dateMillis, timeZone: timeZone)
        let startMillis = bounds.start
        let endMillis = bounds.end
        let targetAngle = targetPhase == .fullMoon ? 180.0 : 0.0

        var previousMillis = startMillis
        var previousAngle = computeMeanElongation(epochMillis: previousMillis)

        for step in 1...24 {
            let currentMillis = startMillis + ((endMillis - startMillis) * Int64(step)) / 24
            let currentAngle = computeMeanElongation(epochMillis: currentMillis)
            let advance = forwardAngle(from: previousAngle, to: currentAngle)
            let targetOffset = forwardAngle(from: previousAngle, to: targetAngle)

            if targetOffset > 0.0 && targetOffset <= advance {
                var low = previousMillis
                var high = currentMillis
                for _ in 0..<40 {
                    let middle = (low + high) / 2
                    let middleOffset = forwardAngle(from: previousAngle, to: computeMeanElongation(epochMillis: middle))
                    if middleOffset >= targetOffset {
                        high = middle
                    } else {
                        low = middle
                    }
                }
                return high
            }
            previousMillis = currentMillis
            previousAngle = currentAngle
        }
        return nil
    }

    public static func computeMoonIllumination(epochMillis: Int64) -> Double {
        let jd = julianDay(epochMillis)
        let t = julianCentury(jd)
        let d = (297.8501921 + 445267.1114034 * t).unwindAngle()
        return (1.0 - cos(d.toRadians())) / 2.0
    }

    public static func computeMoonAgeInDays(epochMillis: Int64) -> Double {
        let d = computeMeanElongation(epochMillis: epochMillis)
        return (d / 360.0) * 29.530588853
    }

    public static func computeMoonDistanceKm(epochMillis: Int64) -> Double {
        let jd = julianDay(epochMillis)
        let t = julianCentury(jd)
        let mPrime = (134.9633964 + 477198.8675055 * t).unwindAngle()
        let d = (297.8501921 + 445267.1114034 * t).unwindAngle()
        return 385_000.56 - 20_905.0 * cos(mPrime.toRadians()) - 3_699.0 * cos((2.0 * d - mPrime).toRadians())
    }

    public static func computeMoonRise(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64? {
        let bounds = SunMath.dayBoundsMillis(for: dateMillis, timeZone: timeZone)
        return findMoonEvent(lat: lat, lon: lon, startMillis: bounds.start, endMillis: bounds.end, isRising: true)
    }

    public static func computeNextMoonRise(
        lat: Double,
        lon: Double,
        fromMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64? {
        guard fromMillis < Int64.max else { return nil }
        let date = Date(timeIntervalSince1970: Double(fromMillis) / 1000.0)
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        let startOfDay = cal.startOfDay(for: date)
        let endOfFollowingDay = cal.date(byAdding: .day, value: 2, to: startOfDay) ?? startOfDay.addingTimeInterval(172_800)

        let startMs = max(Int64(startOfDay.timeIntervalSince1970 * 1000.0), fromMillis + 1)
        let endMs = Int64(endOfFollowingDay.timeIntervalSince1970 * 1000.0)

        if let rise = findMoonEvent(lat: lat, lon: lon, startMillis: startMs, endMillis: endMs, isRising: true), rise > fromMillis {
            return rise
        }
        return nil
    }

    public static func computeMoonSet(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64? {
        let bounds = SunMath.dayBoundsMillis(for: dateMillis, timeZone: timeZone)
        return findMoonEvent(lat: lat, lon: lon, startMillis: bounds.start, endMillis: bounds.end, isRising: false)
    }

    public static func computeMoonTransit(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> Int64 {
        let bounds = SunMath.dayBoundsMillis(for: dateMillis, timeZone: timeZone)
        let sampleCount = Int(ceil(Double(bounds.end - bounds.start) / 3_600_000.0))
        var maxAlt = -90.0
        var transitTime = bounds.start

        for i in 0...sampleCount {
            let ms = min(bounds.start + Int64(i) * 3_600_000, bounds.end)
            let alt = computeMoonPosition(lat: lat, lon: lon, elevationM: 0.0, epochMillis: ms).altitude
            if alt > maxAlt {
                maxAlt = alt
                transitTime = ms
            }
        }
        return transitTime
    }

    private static func findMoonEvent(
        lat: Double,
        lon: Double,
        startMillis: Int64,
        endMillis: Int64,
        isRising: Bool
    ) -> Int64? {
        guard endMillis > startMillis else { return nil }
        let targetAltitude = 0.0
        var previousMillis = startMillis
        var previousAltitude = computeMoonPosition(lat: lat, lon: lon, elevationM: 0.0, epochMillis: previousMillis).altitude

        while previousMillis < endMillis {
            let currentMillis = min(previousMillis + searchStepMillis, endMillis)
            let currentAltitude = computeMoonPosition(lat: lat, lon: lon, elevationM: 0.0, epochMillis: currentMillis).altitude
            let crossed = isRising
                ? (previousAltitude < targetAltitude && currentAltitude >= targetAltitude)
                : (previousAltitude > targetAltitude && currentAltitude <= targetAltitude)

            if crossed {
                var low = previousMillis
                var high = currentMillis
                for _ in 0..<24 {
                    let middle = (low + high) / 2
                    let altitude = computeMoonPosition(lat: lat, lon: lon, elevationM: 0.0, epochMillis: middle).altitude
                    if (isRising && altitude < targetAltitude) || (!isRising && altitude > targetAltitude) {
                        low = middle
                    } else {
                        high = middle
                    }
                }
                return (low + high) / 2
            }
            previousMillis = currentMillis
            previousAltitude = currentAltitude
        }
        return nil
    }

    private static func computeMeanElongation(epochMillis: Int64) -> Double {
        let jd = julianDay(epochMillis)
        let t = julianCentury(jd)
        return (297.8501921 + 445267.1114034 * t - 0.0018819 * t * t).unwindAngle()
    }

    private static func forwardAngle(from: Double, to: Double) -> Double {
        ((to - from).truncatingRemainder(dividingBy: 360.0) + 360.0).truncatingRemainder(dividingBy: 360.0)
    }
}
