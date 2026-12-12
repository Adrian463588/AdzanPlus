import XCTest
@testable import AdzanNotifDomain

final class PrayerEngineTests: XCTestCase {
    private let yogyakarta = OfflineCityCatalog.allCities.first { $0.id == "id_yogyakarta" }!
    private let jakarta = OfflineCityCatalog.allCities.first { $0.id == "id_jakarta" }!

    func testYogyakartaAndJakartaKemenagAndMwlSchedules() {
        let date = DateComponentsInput(year: 2026, month: 12, day: 12)
        let wib = TimeZone(identifier: "Asia/Jakarta")!
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = wib

        for city in [yogyakarta, jakarta] {
            for method in [CalculationMethod.kemenagRI, CalculationMethod.muslimWorldLeague] {
                let adj = method == .kemenagRI ? 2 : 0
                let settings = UserSettings(
                    calculationMethod: method,
                    ihtiyatMinutes: adj,
                    fajrAdjustment: adj,
                    dhuhrAdjustment: adj,
                    asrAdjustment: adj,
                    maghribAdjustment: adj,
                    ishaAdjustment: adj,
                    selectedLocation: city
                )
                guard let times = PrayerScheduleCalculator.calculateDay(date: date, location: city, settings: settings) else {
                    XCTFail("Expected valid prayer times for \(city.name) \(method)")
                    return
                }
                XCTAssertLessThan(times.imsak, times.fajr)
                XCTAssertLessThan(times.fajr, times.sunrise)
                XCTAssertLessThan(times.sunrise, times.dhuha)
                XCTAssertLessThan(times.dhuha, times.dhuhr)
                XCTAssertLessThan(times.dhuhr, times.asr)
                XCTAssertLessThan(times.asr, times.maghrib)
                XCTAssertLessThan(times.maghrib, times.isha)

                let fajrHour = cal.component(.hour, from: times.fajr)
                let maghribHour = cal.component(.hour, from: times.maghrib)
                XCTAssertTrue((3...5).contains(fajrHour))
                XCTAssertTrue((17...18).contains(maghribHour))
            }
        }
    }

    private func minuteOfDay(_ date: Date, in cal: Calendar) -> Int {
        cal.component(.hour, from: date) * 60 + cal.component(.minute, from: date)
    }

    func testKemenagAndMwlExactParityWithinOneMinute() {
        // Reference outputs verified directly against JVM :core-prayer CalculationMethod.KEMENAG_RI / MUSLIM_WORLD_LEAGUE
        let wib = TimeZone(identifier: "Asia/Jakarta")!
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = wib

        struct RefCase {
            let city: LocationInfo
            let date: DateComponentsInput
            let method: CalculationMethod
            let adj: Int
            let fajr: Int
            let dhuhr: Int
            let asr: Int
            let maghrib: Int
            let isha: Int
        }

        let cases: [RefCase] = [
            // Yogyakarta 2026-12-12: KEMENAG Fajr=03:51, Dhuhr=11:34, Asr=15:01, Mag=17:51, Isha=19:08
            RefCase(city: yogyakarta, date: DateComponentsInput(year: 2026, month: 12, day: 12), method: .kemenagRI, adj: 2, fajr: 3*60+51, dhuhr: 11*60+34, asr: 15*60+1, maghrib: 17*60+51, isha: 19*60+8),
            // Yogyakarta 2026-12-12: MWL Fajr=03:58, Dhuhr=11:32, Asr=14:59, Mag=17:49, Isha=19:01
            RefCase(city: yogyakarta, date: DateComponentsInput(year: 2026, month: 12, day: 12), method: .muslimWorldLeague, adj: 0, fajr: 3*60+58, dhuhr: 11*60+32, asr: 14*60+59, maghrib: 17*60+49, isha: 19*60+1),
            // Jakarta 2026-12-12: KEMENAG Fajr=04:09, Dhuhr=11:48, Asr=15:15, Mag=18:02, Isha=19:18
            RefCase(city: jakarta, date: DateComponentsInput(year: 2026, month: 12, day: 12), method: .kemenagRI, adj: 2, fajr: 4*60+9, dhuhr: 11*60+48, asr: 15*60+15, maghrib: 18*60+2, isha: 19*60+18),
            // Jakarta 2026-08-16: KEMENAG Fajr=04:43, Dhuhr=11:59, Asr=15:20, Mag=17:56, Isha=19:07
            RefCase(city: jakarta, date: DateComponentsInput(year: 2026, month: 8, day: 16), method: .kemenagRI, adj: 2, fajr: 4*60+43, dhuhr: 11*60+59, asr: 15*60+20, maghrib: 17*60+56, isha: 19*60+7)
        ]

        for ref in cases {
            let settings = UserSettings(
                calculationMethod: ref.method,
                ihtiyatMinutes: ref.adj,
                fajrAdjustment: ref.adj,
                dhuhrAdjustment: ref.adj,
                asrAdjustment: ref.adj,
                maghribAdjustment: ref.adj,
                ishaAdjustment: ref.adj,
                selectedLocation: ref.city
            )
            guard let times = PrayerScheduleCalculator.calculateDay(date: ref.date, location: ref.city, settings: settings) else {
                XCTFail("Expected valid schedule for \(ref.city.name)")
                continue
            }
            XCTAssertLessThanOrEqual(abs(minuteOfDay(times.fajr, in: cal) - ref.fajr), 1)
            XCTAssertLessThanOrEqual(abs(minuteOfDay(times.dhuhr, in: cal) - ref.dhuhr), 1)
            XCTAssertLessThanOrEqual(abs(minuteOfDay(times.asr, in: cal) - ref.asr), 1)
            XCTAssertLessThanOrEqual(abs(minuteOfDay(times.maghrib, in: cal) - ref.maghrib), 1)
            XCTAssertLessThanOrEqual(abs(minuteOfDay(times.isha, in: cal) - ref.isha), 1)
        }
    }

    func testUmmAlQuraAndCustomIntervalMethods() {
        let makkah = OfflineCityCatalog.allCities.first { $0.id == "intl_makkah" }!
        let date = DateComponentsInput(year: 2026, month: 8, day: 16)
        let ummParams = CalculationMethod.ummAlQura.createParameters()
        guard let ummTimes = PrayerTimes.calculate(coordinates: makkah.coordinates, dateComponents: date, calculationParameters: ummParams).value else {
            XCTFail("Expected Umm Al-Qura times")
            return
        }
        XCTAssertEqual(ummTimes.isha.timeIntervalSince(ummTimes.maghrib), 90.0 * 60.0, accuracy: 1.0)

        let customSettings = UserSettings(
            calculationMethod: .custom,
            fajrAdjustment: 0,
            dhuhrAdjustment: 0,
            asrAdjustment: 0,
            maghribAdjustment: 0,
            ishaAdjustment: 0,
            selectedLocation: yogyakarta,
            customFajrAngle: 18.5,
            customIshaAngle: 0.0,
            customIshaInterval: 90
        )
        guard let customTimes = PrayerScheduleCalculator.calculateDay(date: DateComponentsInput(year: 2026, month: 12, day: 12), location: yogyakarta, settings: customSettings) else {
            XCTFail("Expected custom times")
            return
        }
        XCTAssertEqual(customTimes.isha.timeIntervalSince(customTimes.maghrib), 90.0 * 60.0, accuracy: 1.0)
    }

    func testShafiVsHanafiAndHighLatitudeUnavailable() {
        let date = DateComponentsInput(year: 2026, month: 8, day: 16)
        let shafi = PrayerTimes.calculate(coordinates: jakarta.coordinates, dateComponents: date, calculationParameters: CalculationMethod.karachi.createParameters(madhab: .shafi)).value!
        let hanafi = PrayerTimes.calculate(coordinates: jakarta.coordinates, dateComponents: date, calculationParameters: CalculationMethod.karachi.createParameters(madhab: .hanafi)).value!
        XCTAssertGreaterThan(hanafi.asr, shafi.asr)
        let diffMinutes = hanafi.asr.timeIntervalSince(shafi.asr) / 60.0
        XCTAssertTrue((40.0...70.0).contains(diffMinutes))

        let tromso = Coordinates(latitude: 69.6492, longitude: 18.9553)
        let solstice = DateComponentsInput(year: 2026, month: 6, day: 21)
        let polarResult = PrayerTimes.calculate(coordinates: tromso, dateComponents: solstice, calculationParameters: CalculationMethod.muslimWorldLeague.createParameters())
        XCTAssertEqual(polarResult, .unavailable(.sunriseNotVisible))
    }

    func testQiblaBearingsAndMonthlySchedule() {
        let qJakarta = Qibla.from(coordinates: jakarta.coordinates)
        XCTAssertTrue((290.0...298.0).contains(qJakarta.direction))
        XCTAssertGreaterThan(qJakarta.distanceKm, 7_500.0)

        let qLondon = Qibla.from(coordinates: OfflineCityCatalog.allCities.first { $0.id == "intl_london" }!.coordinates)
        XCTAssertTrue((115.0...122.0).contains(qLondon.direction))

        let dec = PrayerScheduleCalculator.calculateMonth(year: 2026, month: 12, location: yogyakarta, settings: UserSettings())
        XCTAssertEqual(dec.count, 31)
    }
}
