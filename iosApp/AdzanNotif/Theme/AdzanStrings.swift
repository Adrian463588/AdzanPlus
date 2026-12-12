import Foundation
import AdzanNotifDomain

public struct AdzanStrings: Sendable {
    public let language: AppLanguage

    public init(_ language: AppLanguage) {
        self.language = language
    }

    private var isId: Bool { language == .indonesian }

    public var tabToday: String { isId ? "Hari Ini" : "Today" }
    public var tabSchedule: String { isId ? "Jadwal" : "Schedule" }
    public var tabQibla: String { isId ? "Kiblat" : "Qibla" }
    public var tabObservatory: String { isId ? "Observatorium" : "Observatory" }
    public var tabHijri: String { isId ? "Kalender Hijriah" : "Hijri Calendar" }
    public var tabSettings: String { isId ? "Pengaturan" : "Settings" }

    public var nextPrayerLabel: String { isId ? "SHOLAT BERIKUTNYA" : "NEXT PRAYER" }
    public var remainingLabel: String { isId ? "tersisa" : "remaining" }
    public var chooseLocationTitle: String { isId ? "Pilih Lokasi" : "Choose Location" }
    public var chooseLocationPrompt: String {
        isId
            ? "Gunakan GPS, pilih titik di peta, atau telusuri 98 kota offline. Semua jadwal dihitung di perangkat."
            : "Use GPS, pick a neighborhood on the map, or choose from 98 offline cities. Calculations run locally on your device."
    }
    public var useMyLocation: String { isId ? "Gunakan Lokasi Saya" : "Use My Location" }
    public var useThisLocation: String { isId ? "Pakai Lokasi Ini" : "Use This Location" }
    public var refreshGps: String { isId ? "Perbarui GPS" : "Refresh GPS" }
    public var testNotificationAudio: String { isId ? "Uji Notifikasi & Adzan" : "Test Notification & Audio" }
    public var stopAdhan: String { isId ? "Hentikan Adzan" : "Stop Adhan" }
    public var snooze5m: String { isId ? "Tunda 5 Menit" : "Snooze 5 min" }
    public var scheduleTitle: String { isId ? "Jadwal 30 Hari" : "30-Day Schedule" }
    public var qiblaTitle: String { isId ? "Kompas Kiblat" : "Qibla Compass" }
    public var settingsTitle: String { isId ? "Pengaturan" : "Settings" }

    public var locationAccessDeniedTitle: String { isId ? "Akses lokasi dimatikan" : "Location access is turned off" }
    public var locationAccessDeniedBody: String {
        isId
            ? "Aktifkan izin lokasi di Pengaturan iOS atau pilih kota secara manual di bawah."
            : "Allow location access in iOS Settings, or pick a city offline."
    }
    public var notificationsOffTitle: String { isId ? "Notifikasi belum aktif" : "Notifications are turned off" }
    public var notificationsOffBody: String {
        isId
            ? "Izinkan notifikasi agar pengingat sholat dan suara adzan muncul tepat waktu."
            : "Turn on notifications in iOS Settings so prayer reminders and Adhan alerts appear on time."
    }
    public var openIosSettings: String { isId ? "Buka Pengaturan iOS" : "Open Settings" }
    public var allowNotifications: String { isId ? "Izinkan Notifikasi" : "Allow Notifications" }
    public var offlineCitiesTab: String { isId ? "Kota Offline" : "Offline Cities" }
    public var mapGpsTab: String { isId ? "Peta & GPS" : "Map & GPS" }
    public var manualTab: String { isId ? "Manual" : "Manual" }

    public var observatorySubtitle: String { isId ? "Efemeris Matahari, Bulan & Bintang" : "Sun, Moon & Star Ephemeris" }
    public var solarArcTitle: String { isId ? "Busur & Senja Surya" : "Sun & Twilight" }
    public var moonDetailTitle: String { isId ? "Fase & Orbit Bulan" : "Moon & Orbit" }
    public var starMapTitle: String { isId ? "Peta Bintang 2D" : "2D Star Map" }
    public var hijriCalendarTitle: String { isId ? "Kalender Hijriah" : "Hijri Calendar" }
}
