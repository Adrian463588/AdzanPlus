import XCTest
@testable import AdzanNotifDomain

final class RollingSchedulerAndStoreTests: XCTestCase {
    private let terban = LocationInfo(
        id: "custom_terban",
        name: "Terban, Yogyakarta",
        country: "Indonesia",
        latitude: -7.7785,
        longitude: 110.3765,
        elevation: 113.0,
        timeZoneId: "Asia/Jakarta",
        isAutoDetected: false,
        source: .mapPin
    )

    func testRollingPlannerStrictlyEnforces64PendingNotificationCap() {
        let now = Date(timeIntervalSince1970: 1_797_015_600) // 2026-12-11T19:00:00Z (~2026-12-12 02:00 WIB)
        let settings = UserSettings(selectedLocation: terban)
        var alarms = AllAlarmSettings()
        alarms.sunrise.isEnabled = true
        alarms.sunrise.preReminderMinutes = 10
        alarms.dhuha.isEnabled = true
        alarms.dhuha.preReminderMinutes = 10
        alarms.celestialAlerts = CelestialAlertSettings(
            goldenHourStart: true,
            blueHourStart: true,
            moonrise: true,
            moonset: true,
            fullMoon: true,
            newMoon: true,
            minutesBefore: 5
        )

        let plan = RollingNotificationPlanner.plan(
            now: now,
            location: terban,
            settings: settings,
            alarms: alarms,
            horizonDays: 7
        )

        XCTAssertEqual(plan.queuedEvents.count, 64)
        XCTAssertLessThanOrEqual(plan.queuedEvents.count, RollingNotificationPlanner.iosPendingLimit)
        XCTAssertGreaterThan(plan.overflowDroppedCount, 0)
        XCTAssertNotNil(plan.nextRefreshDate)

        // Ensure chronological order and pre-Adhan before Adhan copy
        for i in 1..<plan.queuedEvents.count {
            XCTAssertLessThanOrEqual(plan.queuedEvents[i - 1].fireAtEpochMillis, plan.queuedEvents[i].fireAtEpochMillis)
        }
        let fajrPre = plan.queuedEvents.first { $0.kind == .preAdhan && $0.prayer == .fajr }
        let fajrAdhan = plan.queuedEvents.first { $0.kind == .adhan && $0.prayer == .fajr }
        XCTAssertNotNil(fajrPre)
        XCTAssertNotNil(fajrAdhan)
        XCTAssertTrue(fajrPre!.title.contains("10 minutes until Fajr"))
        XCTAssertTrue(fajrAdhan!.isTimeSensitive)
        XCTAssertEqual(fajrAdhan!.fireAtEpochMillis - fajrPre!.fireAtEpochMillis, 10 * 60_000)
    }

    func testAppGroupStorePersistsLocationAndRebuildsOfflineSnapshots() {
        let memoryStore = InMemoryKeyValueStore()
        let snapshotStore = AppGroupSnapshotStore(store: memoryStore)
        let now = Date(timeIntervalSince1970: 1_797_051_600) // 2026-12-12T05:00:00Z (12:00 WIB)

        var settings = UserSettings(selectedLocation: terban)
        snapshotStore.saveUserSettings(settings)
        let result = snapshotStore.rebuildAndPersistSnapshots(now: now, settings: settings)

        XCTAssertEqual(result.prayer.availability, .available)
        XCTAssertEqual(result.prayer.locationName, "Terban, Yogyakarta, Indonesia")
        XCTAssertEqual(result.prayer.dailyPrayers.count, 8)
        XCTAssertEqual(result.moon.availability, .available)
        XCTAssertEqual(result.sun.availability, .available)

        let reloadedPrayer = snapshotStore.loadPrayerSnapshot()
        XCTAssertEqual(reloadedPrayer, result.prayer)
        XCTAssertNotNil(reloadedPrayer?.activeNextPrayer(at: now))

        // Clearing location marks snapshots explicitly unavailable (never fake fallback)
        settings.selectedLocation = nil
        let cleared = snapshotStore.rebuildAndPersistSnapshots(now: now, settings: settings)
        XCTAssertEqual(cleared.prayer.availability, .unavailable)
        XCTAssertEqual(cleared.moon.availability, .unavailable)
        XCTAssertEqual(cleared.sun.availability, .unavailable)
    }
}
