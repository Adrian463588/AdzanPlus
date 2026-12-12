import BackgroundTasks
import Foundation
import WidgetKit
import AdzanNotifDomain

public enum BackgroundRefreshService {
    public static let refreshTaskIdentifier = "com.adzannotif.app.refresh"

    public static func register(onRefresh: @escaping @Sendable () async -> Bool) {
        BGTaskScheduler.shared.register(forTaskWithIdentifier: refreshTaskIdentifier, using: nil) { task in
            guard let refreshTask = task as? BGAppRefreshTask else {
                task.setTaskCompleted(success: false)
                return
            }
            let work = Task {
                let success = await onRefresh()
                refreshTask.setTaskCompleted(success: success)
            }
            refreshTask.expirationHandler = {
                work.cancel()
            }
        }
    }

    public static func scheduleNextRefresh(targetDate: Date?) {
        let request = BGAppRefreshTaskRequest(identifier: refreshTaskIdentifier)
        let fallback = Date().addingTimeInterval(12 * 3600)
        request.earliestBeginDate = max(targetDate ?? fallback, Date().addingTimeInterval(3600))
        try? BGTaskScheduler.shared.submit(request)
    }

    public static func reloadWidgets() {
        WidgetCenter.shared.reloadAllTimelines()
    }
}
