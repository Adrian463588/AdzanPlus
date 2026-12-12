import SwiftUI
import UniformTypeIdentifiers
import AdzanNotifDomain

public struct SettingsView: View {
    @ObservedObject public var store: AdzanAppStore
    @State private var isDocumentPickerPresented = false
    @State private var customAudioStatus: String?

    public init(store: AdzanAppStore) {
        self.store = store
    }

    private var isId: Bool { store.settings.language == .indonesian }

    public var body: some View {
        NavigationStack {
            Form {
                locationAndCalculationSection
                adjustmentsSection
                notificationsAndAudioSection
                celestialAlertsSection
                displayAndWidgetsSection
            }
            .navigationTitle(store.strings.settingsTitle)
            .sheet(isPresented: $isDocumentPickerPresented) {
                AudioDocumentPicker { url in
                    switch store.audioService.importCustomAudio(from: url) {
                    case .success(let savedPath):
                        store.updateAlarms { all in
                            for prayer in Prayer.fardPrayers {
                                var cfg = all.config(for: prayer)
                                cfg.customAudioPath = savedPath
                                all.update(cfg)
                            }
                        }
                        customAudioStatus = isId
                            ? "Audio khusus tersimpan: \(url.lastPathComponent)"
                            : "Saved custom audio: \(url.lastPathComponent)"
                    case .failure(let error):
                        customAudioStatus = error.localizedDescription
                    }
                }
            }
        }
    }

    private var locationAndCalculationSection: some View {
        Section(isId ? "Lokasi & Hisab" : "Location & Calculation") {
            Button {
                store.isLocationPickerPresented = true
            } label: {
                HStack {
                    Text(isId ? "Lokasi Aktif" : "Location")
                    Spacer()
                    Text(store.settings.selectedLocation?.name ?? store.strings.chooseLocationTitle)
                        .foregroundStyle(.secondary)
                        .lineLimit(1)
                }
            }

            Picker(isId ? "Metode Hisab" : "Calculation Method", selection: Binding(
                get: { store.settings.calculationMethod },
                set: { store.updateCalculationMethod($0) }
            )) {
                ForEach(CalculationMethod.allCases) { method in
                    Text(method.organizationName).tag(method)
                }
            }

            if store.settings.calculationMethod == .custom {
                Stepper(
                    "Fajr Angle: \(String(format: "%.1f°", store.settings.customFajrAngle))",
                    value: Binding(
                        get: { store.settings.customFajrAngle },
                        set: { val in store.updateSettings { $0.customFajrAngle = val } }
                    ),
                    in: 10.0...22.0,
                    step: 0.5
                )
                Stepper(
                    "Isha Angle: \(String(format: "%.1f°", store.settings.customIshaAngle))",
                    value: Binding(
                        get: { store.settings.customIshaAngle },
                        set: { val in store.updateSettings { $0.customIshaAngle = val } }
                    ),
                    in: 10.0...22.0,
                    step: 0.5
                )
                Stepper(
                    "Isha Interval: \(store.settings.customIshaInterval) min",
                    value: Binding(
                        get: { store.settings.customIshaInterval },
                        set: { val in store.updateSettings { $0.customIshaInterval = val } }
                    ),
                    in: 0...150,
                    step: 5
                )
            }

            Picker("Madhab (Asr)", selection: Binding(
                get: { store.settings.madhab },
                set: { val in store.updateSettings { $0.madhab = val } }
            )) {
                ForEach(Madhab.allCases) { m in
                    Text(m.displayName).tag(m)
                }
            }

            Picker(isId ? "Aturan Lintang Tinggi" : "High Latitude Rule", selection: Binding(
                get: { store.settings.highLatitudeRule },
                set: { val in store.updateSettings { $0.highLatitudeRule = val } }
            )) {
                ForEach(HighLatitudeRule.allCases) { r in
                    Text(r.displayName).tag(r)
                }
            }
        }
    }

    private var adjustmentsSection: some View {
        Section(isId ? "Koreksi Menit (Ihtiyath)" : "Minute Offsets") {
            offsetStepper(isId ? "Subuh" : "Fajr", value: store.settings.fajrAdjustment) { val in
                store.updateSettings { $0.fajrAdjustment = val }
            }
            offsetStepper(isId ? "Dzuhur" : "Dhuhr", value: store.settings.dhuhrAdjustment) { val in
                store.updateSettings { $0.dhuhrAdjustment = val }
            }
            offsetStepper(isId ? "Ashar" : "Asr", value: store.settings.asrAdjustment) { val in
                store.updateSettings { $0.asrAdjustment = val }
            }
            offsetStepper("Maghrib", value: store.settings.maghribAdjustment) { val in
                store.updateSettings { $0.maghribAdjustment = val }
            }
            offsetStepper(isId ? "Isya" : "Isha", value: store.settings.ishaAdjustment) { val in
                store.updateSettings { $0.ishaAdjustment = val }
            }
        }
    }

    private var notificationsAndAudioSection: some View {
        Section(isId ? "Notifikasi & Suara Adzan" : "Notifications & Adhan Audio") {
            Toggle(isId ? "Jeda Semua Pengingat" : "Pause All Alerts", isOn: Binding(
                get: { store.alarms.alertsPaused },
                set: { val in store.updateAlarms { $0.alertsPaused = val } }
            ))

            Toggle(isId ? "Peringatan Mendesak (Time Sensitive)" : "Time Sensitive Adhan Alerts", isOn: Binding(
                get: { store.alarms.timeSensitiveEnabled },
                set: { val in store.updateAlarms { $0.timeSensitiveEnabled = val } }
            ))

            Picker(isId ? "Pengingat Pra-Adzan (Fardhu)" : "Pre-Adhan Reminder (Fard)", selection: Binding(
                get: { store.alarms.maghrib.preReminderMinutes },
                set: { mins in
                    store.updateAlarms { all in
                        for prayer in Prayer.fardPrayers {
                            var cfg = all.config(for: prayer)
                            cfg.preReminderMinutes = mins
                            all.update(cfg)
                        }
                    }
                }
            )) {
                Text(isId ? "Mati" : "Off").tag(0)
                Text("5 min").tag(5)
                Text("10 min").tag(10)
                Text("15 min").tag(15)
                Text("30 min").tag(30)
            }

            Picker(isId ? "Muadzin Utama" : "Primary Adhan Voice", selection: Binding(
                get: { store.alarms.maghrib.adhanVoice },
                set: { voice in
                    store.updateAlarms { all in
                        for prayer in [Prayer.dhuhr, .asr, .maghrib, .isha] {
                            var cfg = all.config(for: prayer)
                            cfg.adhanVoice = voice
                            all.update(cfg)
                        }
                    }
                }
            )) {
                ForEach(AdhanVoice.allCases) { v in
                    Text(v.localizedTitle(language: store.settings.language)).tag(v)
                }
            }

            Button(isId ? "Pilih File Audio Lokal…" : "Import Custom Audio File…") {
                isDocumentPickerPresented = true
            }

            if let customAudioStatus {
                Text(customAudioStatus)
                    .font(.caption)
                    .foregroundStyle(.secondary)
            } else if let existingCustom = store.alarms.maghrib.customAudioPath, !existingCustom.isEmpty {
                HStack {
                    Text(URL(fileURLWithPath: existingCustom).lastPathComponent)
                        .font(.caption)
                        .foregroundStyle(.secondary)
                    Spacer()
                    Button(isId ? "Hapus" : "Clear", role: .destructive) {
                        store.updateAlarms { all in
                            for prayer in Prayer.fardPrayers {
                                var cfg = all.config(for: prayer)
                                cfg.customAudioPath = nil
                                all.update(cfg)
                            }
                        }
                    }
                    .font(.caption)
                }
            }

            Button(store.strings.testNotificationAudio) {
                Task { await store.triggerTestNotificationAndAudio() }
            }

            if store.audioService.isPlaying {
                Button(store.strings.stopAdhan, role: .destructive) {
                    store.audioService.stop()
                }
            }

            HStack {
                Text(isId ? "Antrean Terjadwal iOS" : "Queued iOS Alerts")
                Spacer()
                Text("\(store.notificationScheduler.pendingRequestCount) / 64")
                    .font(.subheadline.monospacedDigit())
                    .foregroundStyle(.secondary)
            }
        }
    }

    private var celestialAlertsSection: some View {
        Section(isId ? "Peringatan Astronomi" : "Celestial Event Alerts") {
            Toggle("Golden Hour", isOn: Binding(
                get: { store.alarms.celestialAlerts.goldenHourStart },
                set: { val in store.updateAlarms { $0.celestialAlerts.goldenHourStart = val } }
            ))
            Toggle("Blue Hour", isOn: Binding(
                get: { store.alarms.celestialAlerts.blueHourStart },
                set: { val in store.updateAlarms { $0.celestialAlerts.blueHourStart = val } }
            ))
            Toggle(isId ? "Bulan Terbit (Moonrise)" : "Moonrise", isOn: Binding(
                get: { store.alarms.celestialAlerts.moonrise },
                set: { val in store.updateAlarms { $0.celestialAlerts.moonrise = val } }
            ))
            Toggle(isId ? "Bulan Terbenam (Moonset)" : "Moonset", isOn: Binding(
                get: { store.alarms.celestialAlerts.moonset },
                set: { val in store.updateAlarms { $0.celestialAlerts.moonset = val } }
            ))
            Toggle(isId ? "Bulan Purnama (Full Moon)" : "Full Moon", isOn: Binding(
                get: { store.alarms.celestialAlerts.fullMoon },
                set: { val in store.updateAlarms { $0.celestialAlerts.fullMoon = val } }
            ))
            Toggle(isId ? "Bulan Baru (New Moon)" : "New Moon", isOn: Binding(
                get: { store.alarms.celestialAlerts.newMoon },
                set: { val in store.updateAlarms { $0.celestialAlerts.newMoon = val } }
            ))
        }
    }

    private var displayAndWidgetsSection: some View {
        Section(isId ? "Tampilan & Widget" : "Appearance & Widgets") {
            Picker(isId ? "Tema" : "Theme", selection: Binding(
                get: { store.settings.themeMode },
                set: { mode in store.updateSettings { $0.themeMode = mode } }
            )) {
                ForEach(AppThemeMode.allCases) { m in
                    Text(m.localizedName(language: store.settings.language)).tag(m)
                }
            }

            Picker(isId ? "Bahasa" : "Language", selection: Binding(
                get: { store.settings.language },
                set: { lang in store.updateSettings { $0.language = lang } }
            )) {
                ForEach(AppLanguage.allCases) { l in
                    Text(l.displayName).tag(l)
                }
            }

            VStack(alignment: .leading, spacing: 4) {
                Text(isId ? "Widget Layar Utama & Kunci" : "Home Screen & Lock Screen Widgets")
                    .font(.subheadline.weight(.medium))
                Text(isId
                    ? "Tekan lama layar utama atau layar kunci untuk menambah widget Jadwal Sholat, Bulan, dan Matahari. Data disinkronkan offline via App Group."
                    : "Long-press your Home Screen or Lock Screen to add Prayer, Moon, and Sun widgets. Live timers sync offline via App Group.")
                    .font(.caption)
                    .foregroundStyle(.secondary)
            }
        }
    }

    private func offsetStepper(_ title: String, value: Int, onChange: @escaping (Int) -> Void) -> some View {
        Stepper(
            "\(title): \(value >= 0 ? "+\(value)" : "\(value)") min",
            value: Binding(get: { value }, set: onChange),
            in: -30...30
        )
    }
}

private struct AudioDocumentPicker: UIViewControllerRepresentable {
    let onPicked: (URL) -> Void

    func makeCoordinator() -> Coordinator {
        Coordinator(onPicked: onPicked)
    }

    func makeUIViewController(context: Context) -> UIDocumentPickerViewController {
        let contentTypes: [UTType] = [
            .audio,
            .mp3,
            .mpeg4Audio,
            .aiff,
            UTType(filenameExtension: "wav"),
            UTType(filenameExtension: "caf")
        ].compactMap { $0 }
        let picker = UIDocumentPickerViewController(forOpeningContentTypes: contentTypes)
        picker.allowsMultipleSelection = false
        picker.delegate = context.coordinator
        return picker
    }

    func updateUIViewController(_ uiViewController: UIDocumentPickerViewController, context: Context) {}

    final class Coordinator: NSObject, UIDocumentPickerDelegate {
        let onPicked: (URL) -> Void
        init(onPicked: @escaping (URL) -> Void) { self.onPicked = onPicked }

        func documentPicker(_ controller: UIDocumentPickerViewController, didPickDocumentsAt urls: [URL]) {
            if let url = urls.first {
                onPicked(url)
            }
        }
    }
}
