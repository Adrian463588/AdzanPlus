import Foundation
import UserNotifications
import AdzanNotifDomain

public enum NotificationAuthState: Equatable {
    case unknown
    case authorized
    case denied
    case notDetermined
}

@MainActor
public final class NotificationScheduler: NSObject, ObservableObject {
    public static let adhanCategoryId = "ADZAN_REMINDER_CATEGORY"
    public static let celestialCategoryId = "CELESTIAL_EVENT_CATEGORY"
    public static let actionStopAdhan = "STOP_ADHAN"
    public static let actionSnooze5m = "SNOOZE_5M"
    public static let actionOpenApp = "OPEN_APP"
    private static let requestPrefix = "adzannotif_"

    @Published public private(set) var authState: NotificationAuthState = .unknown
    @Published public private(set) var pendingRequestCount: Int = 0
    @Published public private(set) var timeSensitiveSupported: Bool = false
    @Published public private(set) var lastScheduledRefreshDate: Date?

    public var onActionReceived: ((String, String?) -> Void)?

    private let center = UNUserNotificationCenter.current()

    public override init() {
        super.init()
    }

    public func configureCategories() {
        center.delegate = self
        let stop = UNNotificationAction(identifier: Self.actionStopAdhan, title: "Stop Adhan", options: [.foreground])
        let snooze = UNNotificationAction(identifier: Self.actionSnooze5m, title: "Snooze 5 min", options: [])
        let open = UNNotificationAction(identifier: Self.actionOpenApp, title: "Open App", options: [.foreground])

        let adhanCategory = UNNotificationCategory(
            identifier: Self.adhanCategoryId,
            actions: [stop, snooze, open],
            intentIdentifiers: [],
            options: [.customDismissAction]
        )
        let celestialCategory = UNNotificationCategory(
            identifier: Self.celestialCategoryId,
            actions: [open],
            intentIdentifiers: [],
            options: []
        )
        center.setNotificationCategories([adhanCategory, celestialCategory])
    }

    public func refreshAuthorizationStatus() async {
        let settings = await center.notificationSettings()
        switch settings.authorizationStatus {
        case .authorized, .provisional, .ephemeral:
            authState = .authorized
        case .denied:
            authState = .denied
        case .notDetermined:
            authState = .notDetermined
        @unknown default:
            authState = .unknown
        }
        timeSensitiveSupported = settings.timeSensitiveSetting == .enabled
        let pending = await center.pendingNotificationRequests()
        pendingRequestCount = pending.filter { $0.identifier.hasPrefix(Self.requestPrefix) }.count
    }

    @discardableResult
    public func requestAuthorization() async -> Bool {
        do {
            let granted = try await center.requestAuthorization(options: [.alert, .sound, .badge])
            await refreshAuthorizationStatus()
            return granted
        } catch {
            await refreshAuthorizationStatus()
            return false
        }
    }

    public func syncRollingSchedule(
        now: Date = Date(),
        location: LocationInfo?,
        settings: UserSettings,
        alarms: AllAlarmSettings,
        astronomyCalculator: AstronomyCalculator
    ) async -> RollingSchedulePlan? {
        await refreshAuthorizationStatus()
        guard let location else {
            await clearPendingAdzanRequests()
            return nil
        }

        let plan = RollingNotificationPlanner.plan(
            now: now,
            location: location,
            settings: settings,
            alarms: alarms,
            horizonDays: 7,
            maxPendingRequests: RollingNotificationPlanner.iosPendingLimit,
            astronomyCalculator: astronomyCalculator
        )
        lastScheduledRefreshDate = plan.nextRefreshDate

        await clearPendingAdzanRequests()
        guard authState == .authorized else {
            pendingRequestCount = 0
            return plan
        }

        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = location.timeZone

        for event in plan.queuedEvents {
            let fireDate = Date(timeIntervalSince1970: Double(event.fireAtEpochMillis) / 1000.0)
            guard fireDate > now else { continue }

            let content = UNMutableNotificationContent()
            content.title = event.title
            content.body = event.body
            content.categoryIdentifier = event.kind == .celestial ? Self.celestialCategoryId : Self.adhanCategoryId
            content.userInfo = [
                "kind": event.kind.rawValue,
                "prayer": event.prayer?.rawValue ?? "",
                "voice": event.adhanVoice.rawValue,
                "customAudioPath": event.customAudioPath ?? "",
                "soundType": event.soundType.rawValue,
            ]
            content.sound = resolveNotificationSound(for: event)
            if event.isTimeSensitive && timeSensitiveSupported {
                content.interruptionLevel = .timeSensitive
            }

            let comps = cal.dateComponents([.year, .month, .day, .hour, .minute, .second], from: fireDate)
            let trigger = UNCalendarNotificationTrigger(dateMatching: comps, repeats: false)
            let req = UNNotificationRequest(
                identifier: "\(Self.requestPrefix)\(event.idempotencyKey)",
                content: content,
                trigger: trigger
            )
            try? await center.add(req)
        }

        let pending = await center.pendingNotificationRequests()
        pendingRequestCount = pending.filter { $0.identifier.hasPrefix(Self.requestPrefix) }.count
        return plan
    }

    public func scheduleTestNotification(
        locationName: String,
        voice: AdhanVoice,
        language: AppLanguage
    ) async -> Bool {
        if authState == .notDetermined {
            let granted = await requestAuthorization()
            if !granted { return false }
        }
        guard authState == .authorized else { return false }

        let content = UNMutableNotificationContent()
        content.title = language == .indonesian
            ? "Uji Pengingat Adzan — \(locationName)"
            : "Adhan Notification Check — \(locationName)"
        content.body = language == .indonesian
            ? "Suara notifikasi \(voice.localizedTitle(language: .indonesian)) aktif dan siap."
            : "\(voice.localizedTitle(language: .english)) clip is bundled and ready."
        content.sound = UNNotificationSound(named: UNNotificationSoundName(rawValue: voice.notificationClipFileName))
        content.categoryIdentifier = Self.adhanCategoryId
        content.userInfo = [
            "kind": PlannedEventKind.adhan.rawValue,
            "voice": voice.rawValue,
            "soundType": AdhanSoundType.fullAdhan.rawValue,
        ]
        if timeSensitiveSupported {
            content.interruptionLevel = .timeSensitive
        }

        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: 2.0, repeats: false)
        let req = UNNotificationRequest(
            identifier: "\(Self.requestPrefix)test_\(Int(Date().timeIntervalSince1970))",
            content: content,
            trigger: trigger
        )
        do {
            try await center.add(req)
            return true
        } catch {
            return false
        }
    }

    public func scheduleSnooze(prayerName: String, voice: AdhanVoice, minutes: Int = 5) async {
        let content = UNMutableNotificationContent()
        content.title = "\(prayerName) (Snoozed)"
        content.body = "Reminder after \(minutes) minutes."
        content.sound = UNNotificationSound(named: UNNotificationSoundName(rawValue: voice.notificationClipFileName))
        content.categoryIdentifier = Self.adhanCategoryId

        let trigger = UNTimeIntervalNotificationTrigger(timeInterval: TimeInterval(minutes * 60), repeats: false)
        let req = UNNotificationRequest(
            identifier: "\(Self.requestPrefix)snooze_\(Int(Date().timeIntervalSince1970))",
            content: content,
            trigger: trigger
        )
        try? await center.add(req)
    }

    private func clearPendingAdzanRequests() async {
        let pending = await center.pendingNotificationRequests()
        let ids = pending.map(\.identifier).filter { $0.hasPrefix(Self.requestPrefix) }
        if !ids.isEmpty {
            center.removePendingNotificationRequests(withIdentifiers: ids)
        }
    }

    private func resolveNotificationSound(for event: PlannedAlertEvent) -> UNNotificationSound? {
        switch event.kind {
        case .preAdhan, .celestial:
            return UNNotificationSound(named: UNNotificationSoundName(rawValue: AdhanVoice.systemDefault.notificationClipFileName))
        case .adhan:
            switch event.soundType {
            case .silent:
                return nil
            case .beepNotification:
                return UNNotificationSound(named: UNNotificationSoundName(rawValue: AdhanVoice.systemDefault.notificationClipFileName))
            case .fullAdhan, .shortTakbeer:
                return UNNotificationSound(named: UNNotificationSoundName(rawValue: event.adhanVoice.notificationClipFileName))
            }
        }
    }
}

extension NotificationScheduler: UNUserNotificationCenterDelegate {
    public nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    public nonisolated func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let actionId = response.actionIdentifier
        let voiceRaw = response.notification.request.content.userInfo["voice"] as? String
        Task { @MainActor in
            self.onActionReceived?(actionId, voiceRaw)
            completionHandler()
        }
    }
}
