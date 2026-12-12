# AdzanNotif for iOS & iPadOS

Native SwiftUI and WidgetKit edition of AdzanNotif targeting **iOS 16.0+** and **iPadOS 16.0+** with mathematical parity to the KMP `:core-prayer`, `:core-astronomy`, and `:shared` engines.

## Prerequisites

- **macOS** with **Xcode 15 or Xcode 16+** and iOS 16+ / 17+ / 18+ Simulator runtimes installed.
- Optional lint tooling: `swiftlint` and `xcbeautify` (via Homebrew).
- Windows/Linux hosts can still execute the pure-Swift domain test suite (`AdzanNotifDomain`) whenever Swift 5.9+ is installed.

## Signing & Capabilities Setup

1. Open [AdzanNotif.xcodeproj](AdzanNotif.xcodeproj) in Xcode.
2. In both **AdzanNotif** (`com.adzannotif.app`) and **AdzanNotifWidgets** (`com.adzannotif.app.widgets`) targets under **Signing & Capabilities**:
   - Select your Apple Developer **Team** (update the bundle identifier prefix if your team requires a unique reverse-DNS prefix, keeping the same suffix `.widgets`).
   - Confirm **App Groups** includes `group.com.adzannotif.app` (defined in `AdzanNotif/AdzanNotif.entitlements` and `AdzanNotifWidgets/AdzanNotifWidgets.entitlements`).
   - Confirm **Time Sensitive Notifications** (`com.apple.developer.usernotifications.time-sensitive`) is enabled on the **AdzanNotif** target.
   - Note: Free/personal provisioning profiles support Simulator runs with `CODE_SIGNING_ALLOWED=NO`; testing **Time Sensitive Notifications** and **magnetometer Qibla (`CLHeading`)** on physical hardware requires an Apple Developer Team capable of signing those entitlements.
3. Declared permissions & background identifiers in `AdzanNotif/Info.plist`:
   - `NSLocationWhenInUseUsageDescription` (CoreLocation GPS + Qibla compass).
   - `UIBackgroundModes`: `audio`, `fetch`.
   - `BGTaskSchedulerPermittedIdentifiers`: `com.adzannotif.app.refresh`.

## Running in Xcode & iOS Simulator

1. Select the **AdzanNotif** scheme and an iPhone or iPad Simulator (for example, iPhone 16).
2. Press **Run** (`Cmd+R`).
3. To test offline behavior, enable Airplane Mode or disable Wi-Fi on macOS—prayer times, Qibla bearings, 98 offline cities, manual coordinates, and all Astronomy Observatory charts continue operating locally.
4. To add widgets on the Simulator Home Screen or Lock Screen:
   - Long-press the Home Screen -> tap **Edit** -> **Add Widget** -> search **AdzanNotif**.
   - Available widgets: **Prayer** (Small, Medium, Large + Lock Screen Circular/Rectangular/Inline), **Moon Phase** (Small, Medium), and **Solar Observatory** (Small, Medium).

## Verification Steps

Run the domain-only SwiftPM tests on any OS with Swift installed:

```bash
swift test --package-path iosApp/Packages/AdzanNotifDomain
```

Run the full verification script on macOS (domain isolation check, CAF duration & star catalog validation, SwiftPM XCTests, optional SwiftLint, and `xcodebuild test` across `AdzanNotif`, `AdzanNotifWidgets`, and `AdzanNotifTests`):

```bash
chmod +x scripts/verify-ios.sh
./scripts/verify-ios.sh
```
