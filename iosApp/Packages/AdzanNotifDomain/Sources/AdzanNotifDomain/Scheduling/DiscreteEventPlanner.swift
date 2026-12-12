import Foundation

public enum PlannedEventKind: String, Codable, Sendable {
    case preAdhan = "PRE_ADHAN"
    case adhan = "ADHAN"
    case celestial = "CELESTIAL"
}

public struct PlannedAlertEvent: Codable, Equatable, Identifiable, Sendable {
    public var id: String { idempotencyKey }
    public let idempotencyKey: String
    public let fireAtEpochMillis: Int64
    public let eventEpochMillis: Int64
    public let kind: PlannedEventKind
    public let prayer: Prayer?
    public let celestialType: SkyEventType?
    public let title: String
    public let body: String
    public let soundType: AdhanSoundType
    public let adhanVoice: AdhanVoice
    public let customAudioPath: String?
    public let leadMinutes: Int
    public let isTimeSensitive: Bool
}

public enum DiscreteEventPlanner {
    public static func buildCandidateEvents(
        now: Date,
        location: LocationInfo,
        settings: UserSettings,
        alarms: AllAlarmSettings,
        horizonDays: Int = 7,
        astronomyCalculator: AstronomyCalculator = AstronomyCalculator()
    ) -> [PlannedAlertEvent] {
        guard !alarms.alertsPaused else { return [] }

        let tz = location.timeZone
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = tz
        let nowMillis = Int64(now.timeIntervalSince1970 * 1000.0)
        let today = DateComponentsInput.from(date: now, in: tz)
        let language = settings.language
        let rev = settings.profileRevision

        var candidates: [PlannedAlertEvent] = []

        for dayOffset in 0..<max(1, horizonDays) {
            let dateComp = today.addingDays(dayOffset)
            let dateStamp = String(format: "%04d-%02d-%02d", dateComp.year, dateComp.month, dateComp.day)
            guard let record = PrayerScheduleCalculator.calculateDay(date: dateComp, location: location, settings: settings) else {
                continue
            }

            for prayer in Prayer.alertablePrayers {
                let config = alarms.config(for: prayer)
                guard config.isEnabled else { continue }
                let targetDate = record.time(for: prayer)
                let targetMillis = Int64(targetDate.timeIntervalSince1970 * 1000.0)
                let formattedTime = formatTime(targetDate, timeZone: tz)
                let prayerName = prayer.localizedName(language: language)

                if config.preReminderMinutes > 0 {
                    let fireAt = targetMillis - Int64(config.preReminderMinutes) * 60_000
                    if fireAt > nowMillis {
                        let key = "\(dateStamp)_\(PlannedEventKind.preAdhan.rawValue)_\(prayer.rawValue)_m\(config.preReminderMinutes)_r\(rev)"
                        let copy = formatPreAdhanCopy(
                            prayerName: prayerName,
                            minutesBefore: config.preReminderMinutes,
                            formattedTime: formattedTime,
                            locationName: location.name,
                            language: language
                        )
                        candidates.append(
                            PlannedAlertEvent(
                                idempotencyKey: key,
                                fireAtEpochMillis: fireAt,
                                eventEpochMillis: targetMillis,
                                kind: .preAdhan,
                                prayer: prayer,
                                celestialType: nil,
                                title: copy.title,
                                body: copy.body,
                                soundType: .beepNotification,
                                adhanVoice: .systemDefault,
                                customAudioPath: nil,
                                leadMinutes: config.preReminderMinutes,
                                isTimeSensitive: false
                            )
                        )
                    }
                }

                if targetMillis > nowMillis {
                    let key = "\(dateStamp)_\(PlannedEventKind.adhan.rawValue)_\(prayer.rawValue)_r\(rev)"
                    let copy = formatAdhanCopy(
                        prayerName: prayerName,
                        formattedTime: formattedTime,
                        locationName: location.name,
                        voice: config.adhanVoice,
                        soundType: config.soundType,
                        language: language
                    )
                    candidates.append(
                        PlannedAlertEvent(
                            idempotencyKey: key,
                            fireAtEpochMillis: targetMillis,
                            eventEpochMillis: targetMillis,
                            kind: .adhan,
                            prayer: prayer,
                            celestialType: nil,
                            title: copy.title,
                            body: copy.body,
                            soundType: config.soundType,
                            adhanVoice: config.adhanVoice,
                            customAudioPath: config.customAudioPath,
                            leadMinutes: 0,
                            isTimeSensitive: alarms.timeSensitiveEnabled && prayer.isFardPrayer
                        )
                    )
                }
            }
        }

        let skyEvents = astronomyCalculator.getUpcomingEvents(
            location: location,
            fromMillis: nowMillis - 3_600_000,
            days: horizonDays + 1
        )
        for sky in skyEvents {
            guard alarms.celestialAlerts.isEnabled(sky.type) else { continue }
            let lead = min(max(alarms.celestialAlerts.minutesBefore, 0), 60)
            let fireAt = sky.epochMillis - Int64(lead) * 60_000
            guard fireAt > nowMillis else { continue }

            let eventDate = Date(timeIntervalSince1970: Double(sky.epochMillis) / 1000.0)
            let dc = DateComponentsInput.from(date: eventDate, in: tz)
            let dateStamp = String(format: "%04d-%02d-%02d", dc.year, dc.month, dc.day)
            let formattedTime = formatTime(eventDate, timeZone: tz)
            let key = "\(dateStamp)_\(PlannedEventKind.celestial.rawValue)_\(sky.type.rawValue)_m\(lead)_r\(rev)"
            let copy = formatCelestialCopy(
                type: sky.type,
                leadMinutes: lead,
                formattedTime: formattedTime,
                locationName: location.name,
                language: language
            )
            candidates.append(
                PlannedAlertEvent(
                    idempotencyKey: key,
                    fireAtEpochMillis: fireAt,
                    eventEpochMillis: sky.epochMillis,
                    kind: .celestial,
                    prayer: nil,
                    celestialType: sky.type,
                    title: copy.title,
                    body: copy.body,
                    soundType: .beepNotification,
                    adhanVoice: .systemDefault,
                    customAudioPath: nil,
                    leadMinutes: lead,
                    isTimeSensitive: false
                )
            )
        }

        var seen = Set<String>()
        return candidates
            .sorted { $0.fireAtEpochMillis < $1.fireAtEpochMillis }
            .filter { seen.insert($0.idempotencyKey).inserted }
    }

    public static func formatTime(_ date: Date, timeZone: TimeZone) -> String {
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = timeZone
        let comps = cal.dateComponents([.hour, .minute], from: date)
        return String(format: "%02d:%02d", comps.hour ?? 0, comps.minute ?? 0)
    }

    private static func formatPreAdhanCopy(
        prayerName: String,
        minutesBefore: Int,
        formattedTime: String,
        locationName: String,
        language: AppLanguage
    ) -> (title: String, body: String) {
        switch language {
        case .english:
            let unit = minutesBefore == 1 ? "minute" : "minutes"
            return (
                "\(minutesBefore) \(unit) until \(prayerName)",
                "\(prayerName) starts at \(formattedTime) in \(locationName)."
            )
        case .indonesian:
            return (
                "\(minutesBefore) menit menuju \(prayerName)",
                "Waktu \(prayerName) pukul \(formattedTime) di \(locationName)."
            )
        }
    }

    private static func formatAdhanCopy(
        prayerName: String,
        formattedTime: String,
        locationName: String,
        voice: AdhanVoice,
        soundType: AdhanSoundType,
        language: AppLanguage
    ) -> (title: String, body: String) {
        switch language {
        case .english:
            let detail: String
            switch soundType {
            case .fullAdhan, .shortTakbeer: detail = "\(locationName) • \(voice.localizedTitle(language: .english))"
            case .beepNotification: detail = "\(locationName) • Notification chime"
            case .silent: detail = "\(locationName) • Silent reminder"
            }
            return ("\(prayerName) — \(formattedTime)", detail)
        case .indonesian:
            let detail: String
            switch soundType {
            case .fullAdhan, .shortTakbeer: detail = "\(locationName) • \(voice.localizedTitle(language: .indonesian))"
            case .beepNotification: detail = "\(locationName) • Nada notifikasi"
            case .silent: detail = "\(locationName) • Pengingat senyap"
            }
            return ("Waktu \(prayerName) — \(formattedTime)", detail)
        }
    }

    private static func formatCelestialCopy(
        type: SkyEventType,
        leadMinutes: Int,
        formattedTime: String,
        locationName: String,
        language: AppLanguage
    ) -> (title: String, body: String) {
        let label: String
        switch language {
        case .english:
            switch type {
            case .goldenHourMorningStart: label = "Morning Golden Hour"
            case .goldenHourEveningStart: label = "Evening Golden Hour"
            case .blueHourMorningStart: label = "Morning Blue Hour"
            case .blueHourEveningStart: label = "Evening Blue Hour"
            case .moonrise: label = "Moonrise"
            case .moonset: label = "Moonset"
            case .fullMoon: label = "Full Moon"
            case .newMoon: label = "New Moon"
            default: label = type.rawValue
            }
            let title = leadMinutes > 0 ? "\(label) in \(leadMinutes) min" : "\(label) at \(formattedTime)"
            return (title, "\(locationName) • Sky event at \(formattedTime)")
        case .indonesian:
            switch type {
            case .goldenHourMorningStart: label = "Golden Hour Pagi"
            case .goldenHourEveningStart: label = "Golden Hour Sore"
            case .blueHourMorningStart: label = "Blue Hour Pagi"
            case .blueHourEveningStart: label = "Blue Hour Sore"
            case .moonrise: label = "Bulan Terbit"
            case .moonset: label = "Bulan Terbenam"
            case .fullMoon: label = "Bulan Purnama"
            case .newMoon: label = "Bulan Baru"
            default: label = type.rawValue
            }
            let title = leadMinutes > 0 ? "\(label) dalam \(leadMinutes) menit" : "\(label) pukul \(formattedTime)"
            return (title, "\(locationName) • Peristiwa langit pukul \(formattedTime)")
        }
    }
}
