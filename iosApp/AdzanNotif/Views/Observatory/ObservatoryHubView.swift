import SwiftUI
import AdzanNotifDomain

public struct ObservatoryHubView: View {
    @ObservedObject public var store: AdzanAppStore

    public init(store: AdzanAppStore) {
        self.store = store
    }

    public var body: some View {
        NavigationStack {
            VStack(spacing: 0) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(ObservatorySection.allCases) { section in
                            let selected = store.observatorySection == section
                            Button {
                                AdzanHaptics.tap()
                                store.observatorySection = section
                            } label: {
                                Text(section.label(strings: store.strings))
                                    .font(.footnote.weight(selected ? .bold : .medium))
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(
                                        selected ? AdzanTheme.astroMoonGold : AdzanTheme.astroSurface,
                                        in: Capsule()
                                    )
                                    .overlay(
                                        Capsule().stroke(selected ? AdzanTheme.astroMoonGold : AdzanTheme.astroBorder, lineWidth: 1)
                                    )
                                    .foregroundStyle(selected ? AdzanTheme.astroBgDeep : AdzanTheme.astroStarWhite)
                            }
                            .buttonStyle(.plain)
                        }
                    }
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                }
                .background(AdzanTheme.astroBgMid)

                Group {
                    switch store.observatorySection {
                    case .dashboard:
                        ObservatoryDashboardView(store: store)
                    case .sun:
                        SunDetailView(store: store)
                    case .moon:
                        MoonDetailView(store: store)
                    case .starMap:
                        StarMapView(store: store)
                    case .hijri:
                        HijriCalendarView(store: store)
                    }
                }
            }
            .background(AdzanTheme.astroBgDeep.ignoresSafeArea())
            .navigationTitle(store.strings.tabObservatory)
            .navigationBarTitleDisplayMode(.inline)
            .toolbarBackground(AdzanTheme.astroBgDeep, for: .navigationBar)
            .toolbarBackground(.visible, for: .navigationBar)
            .toolbarColorScheme(.dark, for: .navigationBar)
            .toolbar {
                ToolbarItem(placement: .topBarTrailing) {
                    Button {
                        store.isLocationPickerPresented = true
                    } label: {
                        Text(store.settings.selectedLocation?.name ?? "")
                            .font(.caption.weight(.semibold))
                            .lineLimit(1)
                            .foregroundStyle(AdzanTheme.astroMoonGold)
                    }
                }
            }
        }
        .preferredColorScheme(.dark)
    }
}
