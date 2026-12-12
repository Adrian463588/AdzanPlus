import AppKit
import CoreLocation
import Foundation
import ServiceManagement
import UserNotifications

// MARK: - Protocol DTOs

struct MenuSnapshotPayload: Codable {
    let statusBarTitle: String
    let summaryText: String
    let scheduleLines: [String]
    let prayerWidgetVisible: Bool
    let compactMode: Bool
    let moonWidgetVisible: Bool
    let sunWidgetVisible: Bool
    let audioMuted: Bool
    let isPlayingAudio: Bool
    let alertsPaused: Bool
}

struct CommandEnvelope: Codable {
    let type: String
    let snapshot: MenuSnapshotPayload?
    let id: String?
    let title: String?
    let body: String?
    let isAlarm: Bool?
    let snoozeMinutes: Int?
    let timeoutSeconds: Int?
}

func emitEvent(_ payload: [String: Any]) {
    guard let data = try? JSONSerialization.data(withJSONObject: payload, options: []),
          let line = String(data: data, encoding: .utf8) else {
        return
    }
    FileHandle.standardOutput.write(Data((line + "\n").utf8))
}

// MARK: - Notification Delegate

final class NotificationBridge: NSObject, UNUserNotificationCenterDelegate {
    static let categoryId = "ADZAN_REMINDER_CATEGORY"
    static let actionStop = "stop_audio"
    static let actionSnooze = "snooze_5"
    static let actionDismiss = "dismiss"

    func registerCategories() {
        let center = UNUserNotificationCenter.current()
        center.delegate = self
        let snooze = UNNotificationAction(identifier: Self.actionSnooze, title: "Snooze 5 min", options: [])
        let stop = UNNotificationAction(identifier: Self.actionStop, title: "Stop Adhan", options: [])
        let dismiss = UNNotificationAction(identifier: Self.actionDismiss, title: "Dismiss", options: [])
        let cat = UNNotificationCategory(
            identifier: Self.categoryId,
            actions: [stop, snooze, dismiss],
            intentIdentifiers: [],
            options: [.customDismissAction]
        )
        center.setNotificationCategories([cat])
    }

    func queryStatus() {
        UNUserNotificationCenter.current().getNotificationSettings { settings in
            let label: String
            switch settings.authorizationStatus {
            case .authorized, .provisional, .ephemeral:
                label = "GRANTED"
            case .denied:
                label = "DENIED"
            case .notDetermined:
                label = "NOT_DETERMINED"
            @unknown default:
                label = "UNAVAILABLE"
            }
            emitEvent(["type": "notification_auth", "status": label])
        }
    }

    func requestAuthorization() {
        UNUserNotificationCenter.current().requestAuthorization(options: [.alert, .sound, .badge]) { granted, _ in
            emitEvent([
                "type": "notification_auth",
                "status": granted ? "GRANTED" : "DENIED"
            ])
        }
    }

    func deliver(id: String, title: String, body: String, isAlarm: Bool) {
        let content = UNMutableNotificationContent()
        content.title = title
        content.body = body
        content.sound = isAlarm ? nil : .default
        content.categoryIdentifier = Self.categoryId
        if #available(macOS 12.0, *), isAlarm {
            content.interruptionLevel = .timeSensitive
        }
        let req = UNNotificationRequest(identifier: id, content: content, trigger: nil)
        UNUserNotificationCenter.current().add(req, withCompletionHandler: nil)
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        willPresent notification: UNNotification,
        withCompletionHandler completionHandler: @escaping (UNNotificationPresentationOptions) -> Void
    ) {
        completionHandler([.banner, .list, .sound])
    }

    func userNotificationCenter(
        _ center: UNUserNotificationCenter,
        didReceive response: UNNotificationResponse,
        withCompletionHandler completionHandler: @escaping () -> Void
    ) {
        let actionId = response.actionIdentifier
        if actionId == UNNotificationDefaultActionIdentifier {
            emitEvent(["type": "notification_action", "action": "open_dashboard"])
        } else if actionId != UNNotificationDismissActionIdentifier {
            emitEvent(["type": "notification_action", "action": actionId])
        }
        completionHandler()
    }
}

// MARK: - CoreLocation Bridge

final class LocationBridge: NSObject, CLLocationManagerDelegate {
    private let manager = CLLocationManager()
    private var timer: Timer?
    private var active = false

    override init() {
        super.init()
        manager.delegate = self
        manager.desiredAccuracy = kCLLocationAccuracyHundredMeters
    }

    func detect(timeoutSeconds: Int) {
        DispatchQueue.main.async {
            self.timer?.invalidate()
            self.active = true
            let status = self.manager.authorizationStatus
            if status == .denied || status == .restricted {
                self.finish("ADZAN_MACOS_LOC:DENIED|Enable Location Services for AdzanNotif in System Settings -> Privacy & Security.")
                return
            }
            if status == .notDetermined {
                self.manager.requestWhenInUseAuthorization()
            }
            self.manager.requestLocation()
            self.timer = Timer.scheduledTimer(withTimeInterval: TimeInterval(max(timeoutSeconds, 3)), repeats: false) { _ in
                if self.active {
                    self.finish("ADZAN_MACOS_LOC:TIMEOUT")
                }
            }
        }
    }

    private func finish(_ line: String) {
        active = false
        timer?.invalidate()
        timer = nil
        emitEvent(["type": "location_result", "line": line])
    }

    func locationManager(_ manager: CLLocationManager, didUpdateLocations locations: [CLLocation]) {
        guard active, let loc = locations.last else { return }
        finish("ADZAN_MACOS_LOC:OK|\(loc.coordinate.latitude)|\(loc.coordinate.longitude)|\(loc.horizontalAccuracy)|CoreLocation")
    }

    func locationManager(_ manager: CLLocationManager, didFailWithError error: Error) {
        guard active else { return }
        finish("ADZAN_MACOS_LOC:ERROR|\(error.localizedDescription)")
    }
}

// MARK: - Menu Bar Extra Controller

final class HelperAppDelegate: NSObject, NSApplicationDelegate {
    let notifications = NotificationBridge()
    let location = LocationBridge()
    var statusItem: NSStatusItem?
    var latestSnapshot = MenuSnapshotPayload(
        statusBarTitle: "AdzanNotif",
        summaryText: "Prayer schedule ready",
        scheduleLines: [],
        prayerWidgetVisible: false,
        compactMode: false,
        moonWidgetVisible: false,
        sunWidgetVisible: false,
        audioMuted: false,
        isPlayingAudio: false,
        alertsPaused: false
    )

    func applicationDidFinishLaunching(_ notification: Notification) {
        notifications.registerCategories()
        setupStatusItem()
        observeWorkspaceEvents()
        listenStdin()
    }

    private func setupStatusItem() {
        let item = NSStatusBar.system.statusItem(withLength: NSStatusItem.variableLength)
        item.button?.imagePosition = .imageLeading
        if let icon = NSImage(systemSymbolName: "moon.stars.fill", accessibilityDescription: "AdzanNotif") {
            icon.isTemplate = true
            item.button?.image = icon
        }
        item.button?.title = " AdzanNotif"
        self.statusItem = item
        rebuildMenu()
    }

    private func observeWorkspaceEvents() {
        let ws = NSWorkspace.shared.notificationCenter
        ws.addObserver(forName: NSWorkspace.didWakeNotification, object: nil, queue: .main) { _ in
            emitEvent(["type": "system_event", "reason": "Mac woke from sleep (NSWorkspace.didWakeNotification)"])
        }
        NotificationCenter.default.addObserver(forName: NSNotification.Name.NSSystemClockDidChange, object: nil, queue: .main) { _ in
            emitEvent(["type": "system_event", "reason": "System clock changed"])
        }
        NotificationCenter.default.addObserver(forName: NSNotification.Name.NSSystemTimeZoneDidChange, object: nil, queue: .main) { _ in
            emitEvent(["type": "system_event", "reason": "System timezone changed (\(TimeZone.current.identifier))"])
        }
    }

    func applyMenuSnapshot(_ snapshot: MenuSnapshotPayload) {
        DispatchQueue.main.async {
            self.latestSnapshot = snapshot
            self.statusItem?.button?.title = snapshot.statusBarTitle.isEmpty ? "" : " " + snapshot.statusBarTitle
            self.rebuildMenu()
        }
    }

    private func rebuildMenu() {
        let menu = NSMenu()
        let header = NSMenuItem(title: latestSnapshot.summaryText, action: nil, keyEquivalent: "")
        header.isEnabled = false
        menu.addItem(header)

        if !latestSnapshot.scheduleLines.isEmpty {
            menu.addItem(.separator())
            for line in latestSnapshot.scheduleLines {
                let row = NSMenuItem(title: line, action: nil, keyEquivalent: "")
                row.isEnabled = false
                menu.addItem(row)
            }
        }

        menu.addItem(.separator())
        menu.addItem(makeActionItem("Open AdzanNotif", "open_dashboard"))
        menu.addItem(makeActionItem("Open Astronomy Observatory", "open_observatory"))
        menu.addItem(makeActionItem("Open 30-Day Schedule", "open_schedule"))

        let widgetsItem = NSMenuItem(title: "Desktop Widgets", action: nil, keyEquivalent: "")
        let widgetsSubmenu = NSMenu()
        widgetsSubmenu.addItem(makeToggleItem("Prayer Widget", "toggle_prayer_widget", latestSnapshot.prayerWidgetVisible))
        widgetsSubmenu.addItem(makeToggleItem("Compact Prayer Mode", "toggle_prayer_compact", latestSnapshot.compactMode))
        widgetsSubmenu.addItem(makeToggleItem("Moon Widget", "toggle_moon_widget", latestSnapshot.moonWidgetVisible))
        widgetsSubmenu.addItem(makeToggleItem("Sun Widget", "toggle_sun_widget", latestSnapshot.sunWidgetVisible))
        widgetsSubmenu.addItem(.separator())
        widgetsSubmenu.addItem(makeActionItem("Reset Widget Positions", "reset_widget_positions"))
        widgetsItem.submenu = widgetsSubmenu
        menu.addItem(widgetsItem)

        menu.addItem(.separator())
        menu.addItem(makeToggleItem("Mute Adhan Audio", "toggle_mute", latestSnapshot.audioMuted))
        if latestSnapshot.isPlayingAudio {
            menu.addItem(makeActionItem("Stop Playing Adhan", "stop_audio"))
        }
        menu.addItem(makeToggleItem("Pause Alerts", "toggle_pause_alerts", latestSnapshot.alertsPaused))
        menu.addItem(makeActionItem("Test Notification & Audio", "test_notification"))

        menu.addItem(.separator())
        menu.addItem(makeActionItem("Settings...", "open_settings"))
        menu.addItem(makeActionItem("Quit AdzanNotif", "quit"))

        statusItem?.menu = menu
    }

    private func makeActionItem(_ title: String, _ actionId: String) -> NSMenuItem {
        let item = NSMenuItem(title: title, action: #selector(handleMenuSelection(_:)), keyEquivalent: "")
        item.target = self
        item.representedObject = actionId
        return item
    }

    private func makeToggleItem(_ title: String, _ actionId: String, _ on: Bool) -> NSMenuItem {
        let item = makeActionItem(title, actionId)
        item.state = on ? .on : .off
        return item
    }

    @objc private func handleMenuSelection(_ sender: NSMenuItem) {
        guard let actionId = sender.representedObject as? String else { return }
        emitEvent(["type": "menu_action", "action": actionId])
    }

    private func listenStdin() {
        DispatchQueue.global(qos: .userInitiated).async {
            let decoder = JSONDecoder()
            while let line = readLine(strippingNewline: true) {
                guard let data = line.data(using: .utf8),
                      let cmd = try? decoder.decode(CommandEnvelope.self, from: data) else {
                    continue
                }
                switch cmd.type {
                case "update_menu":
                    if let snap = cmd.snapshot {
                        self.applyMenuSnapshot(snap)
                    }
                case "notify":
                    self.notifications.deliver(
                        id: cmd.id ?? UUID().uuidString,
                        title: cmd.title ?? "AdzanNotif",
                        body: cmd.body ?? "",
                        isAlarm: cmd.isAlarm ?? false
                    )
                case "query_notification_auth":
                    self.notifications.queryStatus()
                case "request_notification_auth":
                    self.notifications.requestAuthorization()
                case "open_notification_settings":
                    if let url = URL(string: "x-apple.systempreferences:com.apple.Notifications-Settings.extension") {
                        DispatchQueue.main.async { NSWorkspace.shared.open(url) }
                    }
                case "open_location_settings":
                    if let url = URL(string: "x-apple.systempreferences:com.apple.preference.security?Privacy_LocationServices") {
                        DispatchQueue.main.async { NSWorkspace.shared.open(url) }
                    }
                case "detect_location":
                    self.location.detect(timeoutSeconds: cmd.timeoutSeconds ?? 12)
                case "pick_audio_file":
                    DispatchQueue.main.async {
                        let panel = NSOpenPanel()
                        panel.title = cmd.title ?? "Choose Custom Adhan Audio"
                        panel.canChooseFiles = true
                        panel.canChooseDirectories = false
                        panel.allowsMultipleSelection = false
                        panel.allowedFileTypes = ["mp3", "m4a", "wav", "ogg", "aiff"]
                        let chosen = panel.runModal() == .OK ? panel.url?.path : nil
                        emitEvent(["type": "audio_picked", "path": chosen as Any])
                    }
                case "shutdown":
                    DispatchQueue.main.async { NSApp.terminate(nil) }
                default:
                    break
                }
            }
            DispatchQueue.main.async { NSApp.terminate(nil) }
        }
    }
}

let app = NSApplication.shared
app.setActivationPolicy(.accessory)
let delegate = HelperAppDelegate()
app.delegate = delegate
app.run()
