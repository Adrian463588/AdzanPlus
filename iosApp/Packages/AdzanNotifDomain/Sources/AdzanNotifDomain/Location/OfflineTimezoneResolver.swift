import Foundation

public enum OfflineTimezoneResolver {
    private static let countrySingleZone: [String: String] = [
        "sa": "Asia/Riyadh",
        "my": "Asia/Kuala_Lumpur",
        "sg": "Asia/Singapore",
        "bn": "Asia/Brunei",
        "gb": "Europe/London",
        "uk": "Europe/London",
        "jp": "Asia/Tokyo",
        "eg": "Africa/Cairo",
        "tr": "Europe/Istanbul",
        "ae": "Asia/Dubai",
        "qa": "Asia/Qatar",
        "jo": "Asia/Amman",
        "ps": "Asia/Jerusalem",
        "fr": "Europe/Paris",
        "de": "Europe/Berlin",
        "kr": "Asia/Seoul",
        "kw": "Asia/Kuwait",
        "om": "Asia/Muscat",
        "bh": "Asia/Bahrain",
        "pk": "Asia/Karachi",
        "bd": "Asia/Dhaka",
        "in": "Asia/Kolkata",
        "lk": "Asia/Colombo",
        "th": "Asia/Bangkok",
        "vn": "Asia/Ho_Chi_Minh",
        "ph": "Asia/Manila",
        "nl": "Europe/Amsterdam",
    ]

    public static func resolve(latitude: Double, longitude: Double, countryCode: String? = nil) -> String {
        let code = countryCode?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if code == "id" || (code == nil && (-11.2...6.2).contains(latitude) && (94.8...141.2).contains(longitude)) {
            return resolveIndonesiaTimezone(latitude: latitude, longitude: longitude)
        }
        if let code, let zone = countrySingleZone[code], TimeZone(identifier: zone) != nil {
            return zone
        }

        let closest = OfflineCityCatalog.findClosest(latitude: latitude, longitude: longitude)
        let distKm = OfflineCityCatalog.haversineKm(lat1: latitude, lon1: longitude, lat2: closest.latitude, lon2: closest.longitude)
        if distKm <= 1_400.0, TimeZone(identifier: closest.timeZoneId) != nil {
            return closest.timeZoneId
        }

        let offsetHours = min(max(Int((longitude / 15.0).rounded()), -12), 14)
        let candidate: String
        if offsetHours == 0 {
            candidate = "UTC"
        } else if offsetHours > 0 {
            candidate = "Etc/GMT-\(offsetHours)"
        } else {
            candidate = "Etc/GMT+\(-offsetHours)"
        }
        if TimeZone(identifier: candidate) != nil {
            return candidate
        }
        return TimeZone.current.identifier
    }

    private static func resolveIndonesiaTimezone(latitude: Double, longitude: Double) -> String {
        let indonesiaCities = OfflineCityCatalog.allCities.filter { $0.country == "Indonesia" }
        if let closestId = indonesiaCities.min(by: {
            OfflineCityCatalog.haversineKm(lat1: latitude, lon1: longitude, lat2: $0.latitude, lon2: $0.longitude)
                < OfflineCityCatalog.haversineKm(lat1: latitude, lon1: longitude, lat2: $1.latitude, lon2: $1.longitude)
        }) {
            return closestId.timeZoneId
        }
        if longitude >= 125.0 { return "Asia/Jayapura" }
        if longitude >= 114.5 { return "Asia/Makassar" }
        return "Asia/Jakarta"
    }
}
