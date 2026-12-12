import XCTest
@testable import AdzanNotif
@testable import AdzanNotifDomain

@MainActor
final class AdzanNotifIntegrationTests: XCTestCase {
    func testUpdatingLocationToTerbanYogyakartaRecalculatesAndSyncsAppGroup() {
        let memoryStore = InMemoryKeyValueStore()
        let snapshotStore = AppGroupSnapshotStore(store: memoryStore)
        let appStore = AdzanAppStore(snapshotStore: snapshotStore)

        let terban = LocationInfo(
            id: "terban_yogya",
            name: "Terban, Yogyakarta",
            country: "Indonesia",
            latitude: -7.7785,
            longitude: 110.3765,
            elevation: 113.0,
            timeZoneId: "Asia/Jakarta",
            isAutoDetected: false,
            source: .mapPin
        )
        appStore.updateLocation(terban)

        XCTAssertNotNil(appStore.todaySchedule)
        XCTAssertNotNil(appStore.qibla)
        XCTAssertNotNil(appStore.sunInfo)
        XCTAssertNotNil(appStore.moonInfo)
        XCTAssertNotNil(appStore.starMapData)
        XCTAssertGreaterThan(appStore.monthSchedule.count, 27)
        XCTAssertGreaterThan(appStore.monthCalendarDays.count, 27)

        let persistedPrayer = snapshotStore.loadPrayerSnapshot()
        XCTAssertEqual(persistedPrayer?.availability, .available)
        XCTAssertTrue(persistedPrayer?.locationName?.contains("Terban") == true)
    }

    func testOfflineCitySearchAndMethodChangePreserveValidSchedule() {
        let memoryStore = InMemoryKeyValueStore()
        let snapshotStore = AppGroupSnapshotStore(store: memoryStore)
        let appStore = AdzanAppStore(snapshotStore: snapshotStore)

        let jakarta = OfflineCityCatalog.allCities.first { $0.id == "id_jakarta" }!
        appStore.updateLocation(jakarta)
        appStore.updateCalculationMethod(.muslimWorldLeague)

        guard let schedule = appStore.todaySchedule else {
            XCTFail("Expected schedule in offline mode")
            return
        }
        XCTAssertLessThan(schedule.fajr, schedule.dhuhr)
        XCTAssertLessThan(schedule.dhuhr, schedule.maghrib)
        XCTAssertLessThan(schedule.maghrib, schedule.isha)
    }
}
