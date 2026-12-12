import CoreLocation
import Foundation
import MapKit
import AdzanNotifDomain

public struct MapSearchSuggestion: Identifiable, Equatable {
    public let id = UUID()
    public let title: String
    public let subtitle: String
    public let latitude: Double
    public let longitude: Double
    public let country: String
    public let timeZoneId: String
}

public enum GpsLookupState: Equatable {
    case idle
    case locating
    case permissionDenied
    case failed(String)
    case resolved(LocationInfo)
}

@MainActor
public final class LocationService: NSObject, ObservableObject {
    @Published public private(set) var gpsState: GpsLookupState = .idle
    @Published public private(set) var headingDegrees: Double?
    @Published public private(set) var headingAccuracy: CLLocationDirection = -1
    @Published public private(set) var headingAvailable: Bool = CLLocationManager.headingAvailable()
    @Published public private(set) var searchResults: [MapSearchSuggestion] = []
    @Published public private(set) var isSearching: Bool = false
    @Published public private(set) var searchErrorMessage: String?

    private let manager = CLLocationManager()
    private let geocoder = CLGeocoder()
    private var gpsContinuation: CheckedContinuation<LocationInfo?, Never>?
    private var activeSearch: MKLocalSearch?

    public override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
        manager.headingFilter = 1.0
    }

    public func startCompass() {
        headingAvailable = CLLocationManager.headingAvailable()
        guard headingAvailable else { return }
        manager.startUpdatingHeading()
    }

    public func stopCompass() {
        manager.stopUpdatingHeading()
    }

    public func requestCurrentLocation() async -> LocationInfo? {
        let status = manager.authorizationStatus
        if status == .denied || status == .restricted {
            gpsState = .permissionDenied
            return nil
        }

        gpsState = .locating
        if status == .notDetermined {
            manager.requestWhenInUseAuthorization()
        }

        return await withCheckedContinuation { continuation in
            self.gpsContinuation?.resume(returning: nil)
            self.gpsContinuation = continuation
            self.manager.requestLocation()
        }
    }

    public func reverseGeocode(coordinate: CLLocationCoordinate2D, source: LocationSource = .mapPin) async -> LocationInfo {
        let fallbackTz = OfflineTimezoneResolver.resolve(latitude: coordinate.latitude, longitude: coordinate.longitude)
        let location = CLLocation(latitude: coordinate.latitude, longitude: coordinate.longitude)

        do {
            let placemarks = try await geocoder.reverseGeocodeLocation(location)
            if let place = placemarks.first {
                let parts = [
                    place.subLocality,
                    place.locality,
                    place.subAdministrativeArea,
                    place.administrativeArea,
                ]
                    .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
                    .filter { !$0.isEmpty }
                let uniqueParts = parts.reduce(into: [String]()) { acc, item in
                    if !acc.contains(where: { $0.caseInsensitiveCompare(item) == .orderedSame }) {
                        acc.append(item)
                    }
                }
                let label = uniqueParts.prefix(2).joined(separator: ", ")
                let resolvedName = label.isEmpty ? String(format: "%.4f, %.4f", coordinate.latitude, coordinate.longitude) : label
                let country = place.country ?? ""
                let tzId = place.timeZone?.identifier
                    ?? OfflineTimezoneResolver.resolve(latitude: coordinate.latitude, longitude: coordinate.longitude, countryCode: place.isoCountryCode)

                return LocationInfo(
                    id: "\(source.rawValue.lowercased())_\(Int(coordinate.latitude * 10_000))_\(Int(coordinate.longitude * 10_000))",
                    name: resolvedName,
                    country: country,
                    latitude: coordinate.latitude,
                    longitude: coordinate.longitude,
                    elevation: 0.0,
                    timeZoneId: tzId,
                    isAutoDetected: source == .gps,
                    source: source
                )
            }
        } catch {
            // Fall through to offline coordinate + timezone resolution when offline.
        }

        let closest = OfflineCityCatalog.findClosest(latitude: coordinate.latitude, longitude: coordinate.longitude)
        let coordsLabel = String(format: "%.4f, %.4f", coordinate.latitude, coordinate.longitude)
        return LocationInfo(
            id: "\(source.rawValue.lowercased())_\(Int(coordinate.latitude * 10_000))_\(Int(coordinate.longitude * 10_000))",
            name: "\(closest.name) (\(coordsLabel))",
            country: closest.country,
            latitude: coordinate.latitude,
            longitude: coordinate.longitude,
            elevation: closest.elevation,
            timeZoneId: fallbackTz,
            isAutoDetected: source == .gps,
            source: source
        )
    }

    public func searchPlaces(query: String) async {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        activeSearch?.cancel()
        searchErrorMessage = nil

        guard trimmed.count >= 2 else {
            searchResults = []
            isSearching = false
            return
        }

        isSearching = true
        let request = MKLocalSearch.Request()
        request.naturalLanguageQuery = trimmed
        let search = MKLocalSearch(request: request)
        activeSearch = search

        do {
            let response = try await search.start()
            searchResults = response.mapItems.prefix(8).compactMap { item in
                let coord = item.placemark.coordinate
                guard (-90.0...90.0).contains(coord.latitude), (-180.0...180.0).contains(coord.longitude) else {
                    return nil
                }
                let place = item.placemark
                let primary = place.subLocality ?? place.name ?? place.locality ?? trimmed
                let secondary = [place.locality, place.administrativeArea, place.country]
                    .compactMap { $0 }
                    .filter { $0.caseInsensitiveCompare(primary) != .orderedSame }
                    .joined(separator: ", ")
                let tz = place.timeZone?.identifier
                    ?? OfflineTimezoneResolver.resolve(latitude: coord.latitude, longitude: coord.longitude, countryCode: place.isoCountryCode)

                return MapSearchSuggestion(
                    title: primary,
                    subtitle: secondary,
                    latitude: coord.latitude,
                    longitude: coord.longitude,
                    country: place.country ?? "",
                    timeZoneId: tz
                )
            }
            isSearching = false
        } catch {
            isSearching = false
            searchErrorMessage = "Map search unavailable offline. Use Offline Cities or drop a pin."
            searchResults = []
        }
    }
}

extension LocationService: CLLocationManagerDelegate {
    public nonisolated func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard let loc = locations.last, loc.horizontalAccuracy >= 0 else { return }
        Task { @MainActor in
            let resolved = await self.reverseGeocode(coordinate: loc.coordinate, source: .gps)
            var withElevation = resolved
            if loc.verticalAccuracy >= 0 {
                withElevation.elevation = loc.altitude
            }
            self.gpsState = .resolved(withElevation)
            self.gpsContinuation?.resume(returning: withElevation)
            self.gpsContinuation = nil
        }
    }

    public nonisolated func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        Task { @MainActor in
            let nsErr = error as NSError
            if nsErr.domain == kCLErrorDomain && nsErr.code == CLError.denied.rawValue {
                self.gpsState = .permissionDenied
            } else {
                self.gpsState = .failed(error.localizedDescription)
            }
            self.gpsContinuation?.resume(returning: nil)
            self.gpsContinuation = nil
        }
    }

    public nonisolated func locationManagerDidChangeAuthorization(_ manager: CLLocationManager) {
        let status = manager.authorizationStatus
        Task { @MainActor in
            switch status {
            case .authorizedWhenInUse, .authorizedAlways:
                if case .locating = self.gpsState {
                    manager.requestLocation()
                }
            case .denied, .restricted:
                if case .locating = self.gpsState {
                    self.gpsState = .permissionDenied
                    self.gpsContinuation?.resume(returning: nil)
                    self.gpsContinuation = nil
                }
            default:
                break
            }
        }
    }

    public nonisolated func locationManager(_ manager: CLLocationManager, didUpdateHeading newHeading: CLHeading) {
        let heading = newHeading.trueHeading >= 0 ? newHeading.trueHeading : newHeading.magneticHeading
        let accuracy = newHeading.headingAccuracy
        Task { @MainActor in
            self.headingDegrees = heading
            self.headingAccuracy = accuracy
        }
    }

    public nonisolated func locationManagerShouldDisplayHeadingCalibration(_ manager: CLLocationManager) -> Bool {
        true
    }
}
