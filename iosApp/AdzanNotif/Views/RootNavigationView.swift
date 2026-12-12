import SwiftUI
import AdzanNotifDomain

public struct RootNavigationView: View {
    @ObservedObject public var store: AdzanAppStore
    @Environment(\.horizontalSizeClass) private var sizeClass
    @Environment(\.colorScheme) private var colorScheme

    public init(store: AdzanAppStore) {
        self.store = store
    }

    public var body: some View {
        Group {
            if sizeClass == .regular {
                iPadLayout
            } else {
                iPhoneLayout
            }
        }
        .sheet(isPresented: $store.isLocationPickerPresented) {
            LocationPickerSheet(store: store)
        }
    }

    private var iPhoneLayout: some View {
        VStack(spacing: 0) {
            activeAudioBanner
            TabView(selection: $store.selectedTab) {
                HomeView(store: store)
                    .tabItem {
                        Label(store.strings.tabToday, systemImage: AppTab.today.systemImage)
                    }
                    .tag(AppTab.today)

                ScheduleView(store: store)
                    .tabItem {
                        Label(store.strings.tabSchedule, systemImage: AppTab.schedule.systemImage)
                    }
                    .tag(AppTab.schedule)

                QiblaCompassView(store: store)
                    .tabItem {
                        Label(store.strings.tabQibla, systemImage: AppTab.qibla.systemImage)
                    }
                    .tag(AppTab.qibla)

                ObservatoryHubView(store: store)
                    .tabItem {
                        Label(store.strings.tabObservatory, systemImage: AppTab.observatory.systemImage)
                    }
                    .tag(AppTab.observatory)

                SettingsView(store: store)
                    .tabItem {
                        Label(store.strings.tabSettings, systemImage: AppTab.settings.systemImage)
                    }
                    .tag(AppTab.settings)
            }
            .tint(store.selectedTab == .observatory ? AdzanTheme.astroMoonGold : AdzanTheme.primary(colorScheme))
        }
    }

    private var iPadLayout: some View {
        NavigationSplitView {
            List(AppTab.iPadSidebarTabs, selection: Binding(
                get: { store.selectedTab },
                set: { if let tab = $0 { store.selectedTab = tab } }
            )) { tab in
                Label(tab.title(strings: store.strings), systemImage: tab.systemImage)
                    .tag(tab)
            }
            .navigationTitle("AdzanNotif")
            .safeAreaInset(edge: .bottom) {
                if let loc = store.settings.selectedLocation {
                    Button {
                        store.isLocationPickerPresented = true
                    } label: {
                        VStack(alignment: .leading, spacing: 3) {
                            Text(loc.name)
                                .font(.footnote.weight(.semibold))
                                .foregroundStyle(AdzanTheme.text(colorScheme))
                                .lineLimit(1)
                            Text("\(store.settings.calculationMethod.shortName) • \(store.notificationScheduler.pendingRequestCount)/64 alerts")
                                .font(.caption2)
                                .foregroundStyle(AdzanTheme.muted(colorScheme))
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(12)
                        .background(AdzanTheme.surfaceVariant(colorScheme), in: RoundedRectangle(cornerRadius: 12))
                    }
                    .buttonStyle(.plain)
                    .padding(12)
                }
            }
        } detail: {
            VStack(spacing: 0) {
                activeAudioBanner
                switch store.selectedTab {
                case .today:
                    HomeView(store: store)
                case .schedule:
                    ScheduleView(store: store)
                case .qibla:
                    QiblaCompassView(store: store)
                case .observatory:
                    ObservatoryHubView(store: store)
                case .hijri:
                    NavigationStack {
                        HijriCalendarView(store: store)
                    }
                case .settings:
                    SettingsView(store: store)
                }
            }
        }
    }

    @ViewBuilder
    private var activeAudioBanner: some View {
        if store.audioService.isPlaying {
            HStack(spacing: 12) {
                Image(systemName: "speaker.wave.2.fill")
                    .foregroundStyle(.white)
                VStack(alignment: .leading, spacing: 2) {
                    Text(store.audioService.playingLabel ?? "Adhan")
                        .font(.subheadline.weight(.semibold))
                        .foregroundStyle(.white)
                        .lineLimit(1)
                    Text(store.settings.selectedLocation?.name ?? "")
                        .font(.caption)
                        .foregroundStyle(.white.opacity(0.85))
                }
                Spacer()
                Button(store.strings.snooze5m) {
                    store.audioService.stop()
                    Task {
                        let nextName = store.nextPrayerInfo()?.prayer.localizedName(language: store.settings.language) ?? "Prayer"
                        await store.notificationScheduler.scheduleSnooze(
                            prayerName: nextName,
                            voice: store.alarms.maghrib.adhanVoice,
                            minutes: 5
                        )
                    }
                }
                .font(.caption.weight(.semibold))
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(.white.opacity(0.18), in: Capsule())
                .foregroundStyle(.white)

                Button(store.strings.stopAdhan) {
                    store.audioService.stop()
                }
                .font(.caption.weight(.bold))
                .padding(.horizontal, 12)
                .padding(.vertical, 6)
                .background(.white, in: Capsule())
                .foregroundStyle(AdzanTheme.lightPrimary)
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(AdzanTheme.lightPrimary)
        }
    }
}
