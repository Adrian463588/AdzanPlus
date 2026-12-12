import XCTest
@testable import AdzanNotifDomain

final class OfflineLocationAndHijriTests: XCTestCase {
    func testOfflineCityCatalogContains98CitiesAndFindsClosest() {
        XCTAssertEqual(OfflineCityCatalog.allCities.count, 98)
        let searchResults = OfflineCityCatalog.search(query: "Yogyakarta")
        XCTAssertEqual(searchResults.first?.id, "id_yogyakarta")

        let closestToTerban = OfflineCityCatalog.findClosest(latitude: -7.7785, longitude: 110.3765)
        XCTAssertEqual(closestToTerban.id, "id_yogyakarta")
    }

    func testOfflineTimezoneResolverHandlesIndonesianRegionsAndGlobalCoordinates() {
        XCTAssertEqual(OfflineTimezoneResolver.resolve(latitude: -7.7785, longitude: 110.3765, countryCode: "ID"), "Asia/Jakarta")
        XCTAssertEqual(OfflineTimezoneResolver.resolve(latitude: -5.1477, longitude: 119.4327, countryCode: "ID"), "Asia/Makassar")
        XCTAssertEqual(OfflineTimezoneResolver.resolve(latitude: -2.5916, longitude: 140.6690, countryCode: "ID"), "Asia/Jayapura")
        XCTAssertEqual(OfflineTimezoneResolver.resolve(latitude: 51.5074, longitude: -0.1278, countryCode: "gb"), "Europe/London")
    }
}
