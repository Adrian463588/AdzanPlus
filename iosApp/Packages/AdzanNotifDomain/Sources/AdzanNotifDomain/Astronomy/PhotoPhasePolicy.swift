import Foundation

public enum PhotoPhasePolicy {
    public static let goldenHourLowDeg: Double = -4.0
    public static let goldenHourHighDeg: Double = 6.0
    public static let blueHourLowDeg: Double = -6.0
    public static let blueHourHighDeg: Double = -4.0

    public static func classifySolarPhase(altitudeDeg: Double) -> SolarPhase {
        if altitudeDeg > goldenHourHighDeg { return .day }
        if altitudeDeg >= 0.0 { return .goldenHour }
        if altitudeDeg >= goldenHourLowDeg { return .civilTwilight }
        if altitudeDeg >= blueHourLowDeg { return .blueHour }
        if altitudeDeg > -12.0 { return .nauticalTwilight }
        if altitudeDeg > -18.0 { return .astronomicalTwilight }
        return .night
    }

    public static func computeGoldenBlueHour(
        lat: Double,
        lon: Double,
        dateMillis: Int64,
        timeZone: TimeZone = TimeZone(secondsFromGMT: 0)!
    ) -> GoldenBlueHour {
        let bounds = SunMath.dayBoundsMillis(for: dateMillis, timeZone: timeZone)
        let noon = min(max(SunMath.computeSolarNoon(lat: lat, lon: lon, dateMillis: dateMillis, timeZone: timeZone), bounds.start), bounds.end)

        let morningBlueStart = findCrossing(lat: lat, lon: lon, startMillis: bounds.start, endMillis: noon, targetDeg: blueHourLowDeg, isRising: true)
        let morningBlueEnd = findCrossing(lat: lat, lon: lon, startMillis: bounds.start, endMillis: noon, targetDeg: blueHourHighDeg, isRising: true)
        let morningGoldenStart = findCrossing(lat: lat, lon: lon, startMillis: bounds.start, endMillis: noon, targetDeg: goldenHourLowDeg, isRising: true)
        let morningGoldenEnd = findCrossing(lat: lat, lon: lon, startMillis: bounds.start, endMillis: noon, targetDeg: goldenHourHighDeg, isRising: true)

        let eveningGoldenStart = findCrossing(lat: lat, lon: lon, startMillis: noon, endMillis: bounds.end, targetDeg: goldenHourHighDeg, isRising: false)
        let eveningGoldenEnd = findCrossing(lat: lat, lon: lon, startMillis: noon, endMillis: bounds.end, targetDeg: goldenHourLowDeg, isRising: false)
        let eveningBlueStart = findCrossing(lat: lat, lon: lon, startMillis: noon, endMillis: bounds.end, targetDeg: blueHourHighDeg, isRising: false)
        let eveningBlueEnd = findCrossing(lat: lat, lon: lon, startMillis: noon, endMillis: bounds.end, targetDeg: blueHourLowDeg, isRising: false)

        return GoldenBlueHour(
            morningBlueHour: window(morningBlueStart, morningBlueEnd),
            morningGoldenHour: window(morningGoldenStart, morningGoldenEnd),
            eveningGoldenHour: window(eveningGoldenStart, eveningGoldenEnd),
            eveningBlueHour: window(eveningBlueStart, eveningBlueEnd)
        )
    }

    private static func window(_ start: Int64?, _ end: Int64?) -> GoldenBlueHourWindow? {
        guard let start, let end, start < end else { return nil }
        return GoldenBlueHourWindow(startMillis: start, endMillis: end)
    }

    private static func findCrossing(
        lat: Double,
        lon: Double,
        startMillis: Int64,
        endMillis: Int64,
        targetDeg: Double,
        isRising: Bool
    ) -> Int64? {
        guard endMillis > startMillis else { return nil }
        let step: Int64 = 10 * 60 * 1000
        var prevMs = startMillis
        var prevAlt = SunMath.computeSunPosition(observerLat: lat, observerLon: lon, elevationM: 0.0, epochMillis: prevMs).altitude
        var currMs = min(prevMs + step, endMillis)

        while true {
            let currAlt = SunMath.computeSunPosition(observerLat: lat, observerLon: lon, elevationM: 0.0, epochMillis: currMs).altitude
            let crossed = isRising
                ? (prevAlt < targetDeg && currAlt >= targetDeg)
                : (prevAlt > targetDeg && currAlt <= targetDeg)
            if crossed {
                var low = prevMs
                var high = currMs
                for _ in 0..<22 {
                    let mid = (low + high) / 2
                    let alt = SunMath.computeSunPosition(observerLat: lat, observerLon: lon, elevationM: 0.0, epochMillis: mid).altitude
                    if (isRising && alt < targetDeg) || (!isRising && alt > targetDeg) {
                        low = mid
                    } else {
                        high = mid
                    }
                }
                return (low + high) / 2
            }
            if currMs == endMillis { return nil }
            prevMs = currMs
            prevAlt = currAlt
            currMs = min(currMs + step, endMillis)
        }
    }
}
