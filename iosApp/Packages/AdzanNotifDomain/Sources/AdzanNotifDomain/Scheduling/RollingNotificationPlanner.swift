import Foundation

public struct RollingSchedulePlan: Equatable, Sendable {
    public let queuedEvents: [PlannedAlertEvent]
    public let overflowDroppedCount: Int
    public let nextRefreshDate: Date?

    public var count: Int { queuedEvents.count }
}

/// Enforces iOS's strict 64-pending-local-notification budget by maintaining
/// a chronologically ordered rolling window across up to 7 days and scheduling
/// background replenishment before the window drains.
public enum RollingNotificationPlanner {
    public static let iosPendingLimit = 64

    public static func plan(
        now: Date,
        location: LocationInfo,
        settings: UserSettings,
        alarms: AllAlarmSettings,
        horizonDays: Int = 7,
        maxPendingRequests: Int = iosPendingLimit,
        astronomyCalculator: AstronomyCalculator = AstronomyCalculator()
    ) -> RollingSchedulePlan {
        let clampedLimit = min(max(1, maxPendingRequests), iosPendingLimit)
        let candidates = DiscreteEventPlanner.buildCandidateEvents(
            now: now,
            location: location,
            settings: settings,
            alarms: alarms,
            horizonDays: horizonDays,
            astronomyCalculator: astronomyCalculator
        )
        let queued = Array(candidates.prefix(clampedLimit))
        let dropped = max(0, candidates.count - queued.count)

        let refreshDate: Date?
        if let lastQueued = queued.last {
            let lastDate = Date(timeIntervalSince1970: Double(lastQueued.fireAtEpochMillis) / 1000.0)
            // Schedule BGAppRefreshTask at least 12 hours before the rolling queue exhausts.
            let target = lastDate.addingTimeInterval(-12 * 3600)
            refreshDate = target > now.addingTimeInterval(3600) ? target : now.addingTimeInterval(6 * 3600)
        } else {
            refreshDate = now.addingTimeInterval(12 * 3600)
        }

        return RollingSchedulePlan(
            queuedEvents: queued,
            overflowDroppedCount: dropped,
            nextRefreshDate: refreshDate
        )
    }
}
