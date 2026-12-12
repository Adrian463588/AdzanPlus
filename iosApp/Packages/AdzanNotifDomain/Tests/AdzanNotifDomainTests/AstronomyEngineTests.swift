import XCTest
@testable import AdzanNotifDomain

final class AstronomyEngineTests: XCTestCase {
    private let yogyakarta = OfflineCityCatalog.allCities.first { $0.id == "id_yogyakarta" }!
    private let calculator = AstronomyCalculator()

    func testSunMatchesNoaaReferenceWithinTwoMinutes() {
        // 2026-12-12T05:00:00Z (~12:00 WIB)
        let epochMs: Int64 = 1_797_051_600_000
        let sun = calculator.getSunInfo(location: yogyakarta, epochMillis: epochMs)
        let wib = TimeZone(identifier: "Asia/Jakarta")!
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = wib

        guard let riseMs = sun.riseMillis, let noonMs = sun.noonMillis, let setMs = sun.setMillis else {
            XCTFail("Expected rise, noon, and set")
            return
        }

        let riseDate = Date(timeIntervalSince1970: Double(riseMs) / 1000.0)
        let noonDate = Date(timeIntervalSince1970: Double(noonMs) / 1000.0)
        let setDate = Date(timeIntervalSince1970: Double(setMs) / 1000.0)

        let riseMin = cal.component(.hour, from: riseDate) * 60 + cal.component(.minute, from: riseDate)
        let noonMin = cal.component(.hour, from: noonDate) * 60 + cal.component(.minute, from: noonDate)
        let setMin = cal.component(.hour, from: setDate) * 60 + cal.component(.minute, from: setDate)

        // NOAA reference for Yogyakarta (-7.7956, 110.3695) on 2026-12-12: rise ~05:15, noon ~11:32, set ~17:49 WIB
        XCTAssertLessThanOrEqual(abs(riseMin - (5 * 60 + 15)), 2)
        XCTAssertLessThanOrEqual(abs(noonMin - (11 * 60 + 32)), 2)
        XCTAssertLessThanOrEqual(abs(setMin - (17 * 60 + 49)), 2)

        XCTAssertNotNil(sun.morningGoldenHourStartMillis)
        XCTAssertNotNil(sun.eveningGoldenHourStartMillis)
        XCTAssertNotNil(sun.morningBlueHourStartMillis)
        XCTAssertNotNil(sun.eveningBlueHourStartMillis)
    }

    func testPhotoPhaseClassificationAndPolarSunUnavailable() {
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: 20.0), .day)
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: 3.0), .goldenHour)
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: -2.0), .civilTwilight)
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: -5.0), .blueHour)
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: -10.0), .nauticalTwilight)
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: -15.0), .astronomicalTwilight)
        XCTAssertEqual(PhotoPhasePolicy.classifySolarPhase(altitudeDeg: -20.0), .night)

        let tromso = ObserverLocation(latitude: 69.6492, longitude: 18.9553, elevationMeters: 0.0, timeZoneId: "Europe/Oslo")
        let solsticeMs: Int64 = 1_782_043_200_000 // 2026-06-21T12:00:00Z
        let state = calculator.engine.getSunState(location: tromso, epochMillis: solsticeMs)
        XCTAssertNil(state.riseMillis)
        XCTAssertNil(state.setMillis)
        XCTAssertNil(state.goldenBlueHour.morningGoldenHour)
    }

    func testMoonPhasesDistanceAndCycle() {
        // Real 2026 New Moon (Dec 9 01:00Z) and Full Moon (Dec 24 01:30Z)
        let newMoonEpoch: Int64 = 1_796_778_000_000 // 2026-12-09T01:00:00Z
        let fullMoonEpoch: Int64 = 1_798_075_800_000 // 2026-12-24T01:30:00Z

        let newMoon = calculator.getMoonInfo(location: yogyakarta, epochMillis: newMoonEpoch)
        let fullMoon = calculator.getMoonInfo(location: yogyakarta, epochMillis: fullMoonEpoch)

        XCTAssertEqual(newMoon.phase, .newMoon)
        XCTAssertEqual(fullMoon.phase, .fullMoon)
        XCTAssertTrue((350_000.0...410_000.0).contains(newMoon.distanceKm))

        let cycle = calculator.getMoonCycle(location: yogyakarta, startEpochMillis: newMoonEpoch, days: 30)
        XCTAssertEqual(cycle.count, 30)
        let phases = Set(cycle.map { $0.phase })
        XCTAssertTrue(phases.contains(.newMoon))
        XCTAssertTrue(phases.contains(.firstQuarter))
        XCTAssertTrue(phases.contains(.fullMoon))
        XCTAssertTrue(phases.contains(.lastQuarter))
    }

    func testUmmAlQuraHijriDatesAndTimezoneBoundary() {
        // 17 Aug 2026 UTC -> 4 Rabi'ul Awwal 1448 AH
        let aug17UtcMs: Int64 = 1_786_924_800_000
        let hijriUtc = HijriCalendar.toHijri(gregorianEpochMillis: aug17UtcMs, timeZone: TimeZone(secondsFromGMT: 0)!)
        XCTAssertEqual(hijriUtc.year, 1448)
        XCTAssertEqual(hijriUtc.month, 3)
        XCTAssertEqual(hijriUtc.day, 4)

        // 2026-08-17 00:30 WIB == 2026-08-16 17:30 UTC
        let localMidnightWibMs: Int64 = 1_786_901_400_000
        let hijriAsUtc = HijriCalendar.toHijri(gregorianEpochMillis: localMidnightWibMs, timeZone: TimeZone(secondsFromGMT: 0)!)
        let hijriAsWib = HijriCalendar.toHijri(gregorianEpochMillis: localMidnightWibMs, timeZone: TimeZone(identifier: "Asia/Jakarta")!)
        XCTAssertEqual(hijriAsUtc.day, 3)
        XCTAssertEqual(hijriAsWib.day, 4)
    }

    func testBundledStarCatalogAndHorizontalProjection() {
        XCTAssertEqual(calculator.engine.getCatalogCount(), 500)
        XCTAssertEqual(calculator.engine.getConstellations().count, 40)

        let epochMs: Int64 = 1_797_051_600_000
        let mapData = calculator.getStarMapData(location: yogyakarta, epochMillis: epochMs)
        XCTAssertGreaterThan(mapData.visibleStars.count, 100)
        XCTAssertTrue(mapData.visibleStars.allSatisfy { $0.altitude > -5.0 && (0.0...360.0).contains($0.azimuth) })

        let curve = calculator.getSunDayCurve(location: yogyakarta, dateEpochMillis: epochMs, stepMinutes: 30)
        XCTAssertGreaterThanOrEqual(curve.count, 48)
    }
}
