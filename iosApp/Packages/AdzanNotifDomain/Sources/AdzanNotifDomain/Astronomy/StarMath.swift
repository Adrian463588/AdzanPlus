import Foundation

public enum StarMath {
    public static func computeStarPosition(
        star: Star,
        lat: Double,
        lon: Double,
        epochMillis: Int64
    ) -> StarPosition {
        let lst = computeLST(lon: lon, epochMillis: epochMillis)
        let (alt, az) = raDecToAltAz(ra: star.ra, dec: star.dec, lat: lat, lst: lst)
        return StarPosition(star: star, azimuth: az, altitude: alt)
    }

    private static func raDecToAltAz(ra: Double, dec: Double, lat: Double, lst: Double) -> (Double, Double) {
        let ha = (lst - ra).unwindAngle().toRadians()
        let decRad = dec.toRadians()
        let latRad = lat.toRadians()

        let altRad = asin(max(-1.0, min(1.0, sin(latRad) * sin(decRad) + cos(latRad) * cos(decRad) * cos(ha))))
        let azRad = atan2(sin(ha), cos(ha) * sin(latRad) - (sin(decRad) / cos(decRad)) * cos(latRad)) + .pi
        return (altRad.toDegrees(), azRad.toDegrees().unwindAngle())
    }

    private static func computeLST(lon: Double, epochMillis: Int64) -> Double {
        let jd = Double(epochMillis) / 86_400_000.0 + 2_440_587.5
        let t = (jd - 2_451_545.0) / 36_525.0
        let gmst0 = 280.46061837 + 360.98564736629 * (jd - 2_451_545.0)
            + t * t * 0.000387933 - (t * t * t) / 38_710_000.0
        return (gmst0.unwindAngle() + lon).unwindAngle()
    }
}
