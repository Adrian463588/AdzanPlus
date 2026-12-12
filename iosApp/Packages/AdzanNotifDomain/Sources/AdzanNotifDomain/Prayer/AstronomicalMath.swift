import Foundation

extension Double {
    func toRadians() -> Double { self * (.pi / 180.0) }
    func toDegrees() -> Double { self * (180.0 / .pi) }

    func unwindAngle() -> Double {
        let value = truncatingRemainder(dividingBy: 360.0)
        return value < 0.0 ? value + 360.0 : value
    }

    func unwindHours() -> Double {
        let value = truncatingRemainder(dividingBy: 24.0)
        return value < 0.0 ? value + 24.0 : value
    }
}

enum AstronomicalMath {
    static func julianDay(year: Int, month: Int, day: Int, hours: Double = 0.0) -> Double {
        var y = year
        var m = month
        if m <= 2 {
            y -= 1
            m += 12
        }
        let a = y / 100
        let b = 2 - a + (a / 4)
        let i1 = Int(365.25 * Double(y + 4716))
        let i2 = Int(30.6001 * Double(m + 1))
        return Double(i1 + i2 + day + b) - 1524.5 + (hours / 24.0)
    }

    static func julianCentury(_ julianDay: Double) -> Double {
        (julianDay - 2451545.0) / 36525.0
    }

    static func meanSolarLongitude(_ t: Double) -> Double {
        (280.4664567 + 36000.76982779 * t + 0.0003032028 * t * t).unwindAngle()
    }

    static func meanSolarAnomaly(_ t: Double) -> Double {
        (357.5291092 + 35999.0502909 * t - 0.0001536 * t * t + 0.000000038 * t * t * t).unwindAngle()
    }

    static func sunEquationOfCenter(t: Double, meanAnomaly: Double) -> Double {
        let mRad = meanAnomaly.toRadians()
        return (1.914602 - 0.004817 * t - 0.000014 * t * t) * sin(mRad)
            + (0.019993 - 0.000101 * t) * sin(2.0 * mRad)
            + 0.000289 * sin(3.0 * mRad)
    }

    static func sunTrueLongitude(meanLongitude: Double, equationOfCenter: Double) -> Double {
        (meanLongitude + equationOfCenter).unwindAngle()
    }

    static func meanObliquityOfTheEcliptic(_ t: Double) -> Double {
        23.439291 - 0.0130042 * t - 0.00000016 * t * t + 0.000000504 * t * t * t
    }

    static func apparentObliquityOfTheEcliptic(t: Double, meanObliquity: Double) -> Double {
        let omega = (125.04 - 1934.136 * t).toRadians()
        return meanObliquity + 0.00256 * cos(omega)
    }

    static func rightAscension(apparentLongitude: Double, apparentObliquity: Double) -> Double {
        let lRad = apparentLongitude.toRadians()
        let oRad = apparentObliquity.toRadians()
        return atan2(cos(oRad) * sin(lRad), cos(lRad)).toDegrees().unwindAngle()
    }

    static func declination(apparentLongitude: Double, apparentObliquity: Double) -> Double {
        let lRad = apparentLongitude.toRadians()
        let oRad = apparentObliquity.toRadians()
        return asin(sin(oRad) * sin(lRad)).toDegrees()
    }

    static func greenwichMeanSiderealTime(_ julianDay: Double) -> Double {
        let t = julianCentury(julianDay)
        let gmst0 = 280.46061837 + 360.98564736629 * (julianDay - 2451545.0)
            + 0.000387933 * t * t - (t * t * t) / 38710000.0
        return gmst0.unwindAngle()
    }

    static func asrAltitude(shadowFactor: Double, latitude: Double, declination: Double) -> Double {
        let latRad = latitude.toRadians()
        let decRad = declination.toRadians()
        let noonShadowLength = abs(tan(latRad - decRad))
        return atan2(1.0, shadowFactor + noonShadowLength).toDegrees()
    }

    static func hourAngle(altitudeAngle: Double, latitude: Double, declination: Double) -> Double? {
        let altRad = altitudeAngle.toRadians()
        let latRad = latitude.toRadians()
        let decRad = declination.toRadians()
        let cosHourAngle = (sin(altRad) - sin(latRad) * sin(decRad)) / (cos(latRad) * cos(decRad))
        if cosHourAngle < -1.0 || cosHourAngle > 1.0 {
            return nil
        }
        return acos(cosHourAngle).toDegrees()
    }
}

struct SolarCoordinates {
    let declination: Double
    let rightAscension: Double
    let apparentSiderealTime: Double

    static func from(julianDay: Double) -> SolarCoordinates {
        let t = AstronomicalMath.julianCentury(julianDay)
        let l0 = AstronomicalMath.meanSolarLongitude(t)
        let m = AstronomicalMath.meanSolarAnomaly(t)
        let c = AstronomicalMath.sunEquationOfCenter(t: t, meanAnomaly: m)
        let trueLongitude = AstronomicalMath.sunTrueLongitude(meanLongitude: l0, equationOfCenter: c)
        let meanObliquity = AstronomicalMath.meanObliquityOfTheEcliptic(t)
        let apparentObliquity = AstronomicalMath.apparentObliquityOfTheEcliptic(t: t, meanObliquity: meanObliquity)

        let omega = (125.04 - 1934.136 * t).toRadians()
        let lambda = trueLongitude - 0.00569 - 0.00478 * sin(omega)

        return SolarCoordinates(
            declination: AstronomicalMath.declination(apparentLongitude: lambda, apparentObliquity: apparentObliquity),
            rightAscension: AstronomicalMath.rightAscension(apparentLongitude: lambda, apparentObliquity: apparentObliquity),
            apparentSiderealTime: AstronomicalMath.greenwichMeanSiderealTime(julianDay)
        )
    }
}

struct SolarTime {
    let coordinates: Coordinates
    let dateComponents: DateComponentsInput
    let transit: Double
    let sunrise: Double?
    let sunset: Double?
    private let solar: SolarCoordinates

    init(coordinates: Coordinates, dateComponents: DateComponentsInput) {
        self.coordinates = coordinates
        self.dateComponents = dateComponents

        let jd = AstronomicalMath.julianDay(
            year: dateComponents.year,
            month: dateComponents.month,
            day: dateComponents.day,
            hours: 0.0
        )
        self.solar = SolarCoordinates.from(julianDay: jd)

        let m0 = (solar.rightAscension - coordinates.longitude - solar.apparentSiderealTime).unwindAngle() / 360.0
        let transitHours = (m0 * 24.0).unwindHours()
        self.transit = transitHours

        let standardAltitude = -50.0 / 60.0
        if let ha = AstronomicalMath.hourAngle(altitudeAngle: standardAltitude, latitude: coordinates.latitude, declination: solar.declination) {
            let deltaHours = ha / 15.0
            self.sunrise = (transitHours - deltaHours).unwindHours()
            self.sunset = (transitHours + deltaHours).unwindHours()
        } else {
            self.sunrise = nil
            self.sunset = nil
        }
    }

    func hourAngleForTwilight(angleDegrees: Double, isAfterTransit: Bool) -> Double? {
        let targetAltitude = -angleDegrees
        guard let ha = AstronomicalMath.hourAngle(altitudeAngle: targetAltitude, latitude: coordinates.latitude, declination: solar.declination) else {
            return nil
        }
        let deltaHours = ha / 15.0
        return isAfterTransit ? (transit + deltaHours).unwindHours() : (transit - deltaHours).unwindHours()
    }

    func timeForAltitude(altitudeDegrees: Double, isAfterTransit: Bool) -> Double? {
        guard let ha = AstronomicalMath.hourAngle(altitudeAngle: altitudeDegrees, latitude: coordinates.latitude, declination: solar.declination) else {
            return nil
        }
        let deltaHours = ha / 15.0
        return isAfterTransit ? (transit + deltaHours).unwindHours() : (transit - deltaHours).unwindHours()
    }

    func timeForAsr(shadowFactor: Double) -> Double? {
        let altitude = AstronomicalMath.asrAltitude(shadowFactor: shadowFactor, latitude: coordinates.latitude, declination: solar.declination)
        guard let ha = AstronomicalMath.hourAngle(altitudeAngle: altitude, latitude: coordinates.latitude, declination: solar.declination) else {
            return nil
        }
        return (transit + (ha / 15.0)).unwindHours()
    }
}
