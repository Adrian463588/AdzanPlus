import SwiftUI
import UIKit
import AdzanNotifDomain

final class AdzanAppDelegate: NSObject, UIApplicationDelegate {
    weak var store: AdzanAppStore?

    func application(
        _ application: UIApplication,
        didFinishLaunchingWithOptions launchOptions: [UIApplication.LaunchOptionsKey: Any]? = nil
    ) -> Bool {
        BackgroundRefreshService.register { [weak self] in
            guard let store = await MainActor.run(body: { self?.store }) else { return true }
            return await store.performBackgroundRefresh()
        }
        return true
    }
}

@main
struct AdzanNotifApp: App {
    @UIApplicationDelegateAdaptor(AdzanAppDelegate.self) private var appDelegate
    @StateObject private var store = AdzanAppStore()
    @Environment(\.scenePhase) private var scenePhase

    var body: some Scene {
        WindowGroup {
            RootNavigationView(store: store)
                .preferredColorScheme(store.preferredColorScheme)
                .onAppear {
                    appDelegate.store = store
                    store.onAppLaunchOrForeground()
                }
                .onChange(of: scenePhase) { newPhase in
                    if newPhase == .active {
                        store.onAppLaunchOrForeground()
                    }
                }
                .onReceive(NotificationCenter.default.publisher(for: .NSSystemTimeZoneDidChange)) { _ in
                    store.handleSystemTimeOrTimezoneChange()
                }
                .onReceive(NotificationCenter.default.publisher(for: UIApplication.significantTimeChangeNotification)) { _ in
                    store.handleSystemTimeOrTimezoneChange()
                }
        }
    }
}
