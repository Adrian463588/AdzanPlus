import Foundation

public struct Qibla: Codable, Equatable, Sendable {
    public let direction: Double
    public let distanceKm: Double

    public static let kaabaCoordinates = Coordinates(latitude: 21.4225241, longitude: 39.8261818)
    public static let earthRadiusKm = 6371.0088

    public init(direction: Double, distanceKm: Double) {
        self.direction = direction
        self.distanceKm = distanceKm
    }

    public var compassPoint: String {
        let dirs = ["N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW"]
        let idx = Int(((direction + 11.25).truncatingRemainder(dividingBy: 360.0)) / 22.5)
        return dirs[(idx % 16 + 16) % 16]
    }

    public static func calculateBearing(from coordinates: Coordinates) -> Double {
        let lat1 = coordinates.latitude.toRadians()
        let lon1 = coordinates.longitude.toRadians()
        let lat2 = kaabaCoordinates.latitude.toRadians()
        let lon2 = kaabaCoordinates.longitude.toRadians()
        let dLon = lon2 - lon1

        let y = sin(dLon) * cos(lat2)
        let x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        return atan2(y, x).toDegrees().unwindAngle()
    }

    public static func calculateDistanceKm(from coordinates: Coordinates) -> Double {
        let lat1 = coordinates.latitude.toRadians()
        let lon1 = coordinates.longitude.toRadians()
        let lat2 = kaabaCoordinates.latitude.toRadians()
        let lon2 = kaabaCoordinates.longitude.toRadians()
        let dLat = lat2 - lat1
        let dLon = lon2 - lon1

        let sinHalfLat = sin(dLat / 2.0)
        let sinHalfLon = sin(dLon / 2.0)
        let a = sinHalfLat * sinHalfLat + cos(lat1) * cos(lat2) * sinHalfLon * sinHalfLon
        let c = 2.0 * atan2(sqrt(a), sqrt(max(0.0, 1.0 - a)))
        return earthRadiusKm * c
    }

    public static func from(coordinates: Coordinates) -> Qibla {
        Qibla(
            direction: calculateBearing(from: coordinates),
            distanceKm: calculateDistanceKm(from: coordinates)
        )
    }
}
