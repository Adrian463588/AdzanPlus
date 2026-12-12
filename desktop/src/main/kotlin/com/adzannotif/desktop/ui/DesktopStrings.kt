package com.adzannotif.desktop.ui

import com.adzannotif.core.astronomy.MoonPhase
import com.adzannotif.core.astronomy.SolarPhase
import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.HighLatitudeRule
import com.adzannotif.core.prayer.Madhab
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedAdhanSoundType
import com.adzannotif.shared.domain.SharedAdhanVoice
import com.adzannotif.shared.domain.SharedCelestialAlertType
import com.adzannotif.shared.domain.SharedThemeMode

/**
 * Natural, concise desktop UI copy in English and Indonesian (Humanizer audited).
 */
object DesktopStrings {
    fun navTitle(tab: com.adzannotif.desktop.application.DesktopTab, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (tab) {
            com.adzannotif.desktop.application.DesktopTab.TODAY -> "Today"
            com.adzannotif.desktop.application.DesktopTab.SCHEDULE -> "Schedule"
            com.adzannotif.desktop.application.DesktopTab.QIBLA -> "Qibla"
            com.adzannotif.desktop.application.DesktopTab.OBSERVATORY -> "Observatory"
            com.adzannotif.desktop.application.DesktopTab.HIJRI_CALENDAR -> "Hijri Calendar"
            com.adzannotif.desktop.application.DesktopTab.SETTINGS -> "Settings"
        }
        AppLanguage.INDONESIAN -> when (tab) {
            com.adzannotif.desktop.application.DesktopTab.TODAY -> "Hari Ini"
            com.adzannotif.desktop.application.DesktopTab.SCHEDULE -> "Jadwal"
            com.adzannotif.desktop.application.DesktopTab.QIBLA -> "Kiblat"
            com.adzannotif.desktop.application.DesktopTab.OBSERVATORY -> "Observatorium"
            com.adzannotif.desktop.application.DesktopTab.HIJRI_CALENDAR -> "Kalender Hijriah"
            com.adzannotif.desktop.application.DesktopTab.SETTINGS -> "Pengaturan"
        }
    }

    fun prayerName(prayer: Prayer, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (prayer) {
            Prayer.IMSAK -> "Imsak"
            Prayer.FAJR -> "Fajr (Subuh)"
            Prayer.SUNRISE -> "Sunrise (Syuruq)"
            Prayer.DHUHA -> "Dhuha"
            Prayer.DHUHR -> "Dhuhr (Dzuhur)"
            Prayer.ASR -> "Asr (Ashar)"
            Prayer.MAGHRIB -> "Maghrib"
            Prayer.ISHA -> "Isha (Isya)"
            Prayer.MIDNIGHT -> "Midnight"
            Prayer.TAHAJJUD -> "Tahajjud"
        }
        AppLanguage.INDONESIAN -> when (prayer) {
            Prayer.IMSAK -> "Imsak"
            Prayer.FAJR -> "Subuh"
            Prayer.SUNRISE -> "Terbit"
            Prayer.DHUHA -> "Dhuha"
            Prayer.DHUHR -> "Dzuhur"
            Prayer.ASR -> "Ashar"
            Prayer.MAGHRIB -> "Maghrib"
            Prayer.ISHA -> "Isya"
            Prayer.MIDNIGHT -> "Tengah Malam"
            Prayer.TAHAJJUD -> "Tahajjud"
        }
    }

    fun methodLabel(method: CalculationMethod, lang: AppLanguage): String = when (method) {
        CalculationMethod.KEMENAG_RI -> if (lang == AppLanguage.INDONESIAN) "Kemenag RI (Standar Indonesia)" else "Kemenag RI (Indonesian Standard)"
        CalculationMethod.MUSLIM_WORLD_LEAGUE -> "Muslim World League (MWL)"
        CalculationMethod.EGYPTIAN -> "Egyptian General Authority"
        CalculationMethod.UMM_AL_QURA -> "Umm Al-Qura (Makkah)"
        CalculationMethod.GULF -> "Gulf Region Standard"
        CalculationMethod.KUWAIT -> "Kuwait Ministry of Awqaf"
        CalculationMethod.QATAR -> "Qatar Ministry of Awqaf"
        CalculationMethod.SINGAPORE_MUIS -> "MUIS (Singapore)"
        CalculationMethod.KARACHI -> "University of Islamic Sciences, Karachi"
        CalculationMethod.TEHRAN -> "University of Tehran"
        CalculationMethod.NORTH_AMERICA -> "ISNA (North America)"
        CalculationMethod.CUSTOM -> if (lang == AppLanguage.INDONESIAN) "Metode Kustom" else "Custom Method"
    }

    fun madhabLabel(madhab: Madhab, lang: AppLanguage): String = when (madhab) {
        Madhab.SHAFI -> if (lang == AppLanguage.INDONESIAN) "Syafi'i / Maliki / Hanbali" else "Shafi'i / Maliki / Hanbali"
        Madhab.HANAFI -> "Hanafi"
    }

    fun highLatitudeLabel(rule: HighLatitudeRule, lang: AppLanguage): String = when (rule) {
        HighLatitudeRule.MIDDLE_OF_THE_NIGHT -> if (lang == AppLanguage.INDONESIAN) "Tengah Malam" else "Middle of the Night"
        HighLatitudeRule.SEVENTH_OF_THE_NIGHT -> if (lang == AppLanguage.INDONESIAN) "Sepertujuh Malam" else "1/7th of Night"
        HighLatitudeRule.TWILIGHT_ANGLE -> if (lang == AppLanguage.INDONESIAN) "Berdasarkan Sudut" else "Angle Based"
    }

    fun soundTypeLabel(type: SharedAdhanSoundType, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (type) {
            SharedAdhanSoundType.FULL_ADHAN, SharedAdhanSoundType.SHORT_TAKBEER -> "Adhan Voice"
            SharedAdhanSoundType.BEEP_NOTIFICATION -> "Chime"
            SharedAdhanSoundType.SILENT -> "Silent"
        }
        AppLanguage.INDONESIAN -> when (type) {
            SharedAdhanSoundType.FULL_ADHAN, SharedAdhanSoundType.SHORT_TAKBEER -> "Suara Adzan"
            SharedAdhanSoundType.BEEP_NOTIFICATION -> "Nada Singkat"
            SharedAdhanSoundType.SILENT -> "Hening"
        }
    }

    fun voiceLabel(voice: SharedAdhanVoice, lang: AppLanguage): String =
        if (lang == AppLanguage.INDONESIAN) voice.titleId else voice.titleEn

    fun celestialAlertLabel(type: SharedCelestialAlertType, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (type) {
            SharedCelestialAlertType.GOLDEN_HOUR_START -> "Golden Hour Start"
            SharedCelestialAlertType.BLUE_HOUR_START -> "Blue Hour Start"
            SharedCelestialAlertType.MOONRISE -> "Moonrise"
            SharedCelestialAlertType.MOONSET -> "Moonset"
            SharedCelestialAlertType.FULL_MOON -> "Full Moon"
            SharedCelestialAlertType.NEW_MOON -> "New Moon"
        }
        AppLanguage.INDONESIAN -> when (type) {
            SharedCelestialAlertType.GOLDEN_HOUR_START -> "Awal Golden Hour"
            SharedCelestialAlertType.BLUE_HOUR_START -> "Awal Blue Hour"
            SharedCelestialAlertType.MOONRISE -> "Bulan Terbit"
            SharedCelestialAlertType.MOONSET -> "Bulan Terbenam"
            SharedCelestialAlertType.FULL_MOON -> "Bulan Purnama"
            SharedCelestialAlertType.NEW_MOON -> "Bulan Baru"
        }
    }

    fun themeLabel(mode: SharedThemeMode, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (mode) {
            SharedThemeMode.SYSTEM -> "System"
            SharedThemeMode.LIGHT -> "Light"
            SharedThemeMode.DARK -> "Dark"
        }
        AppLanguage.INDONESIAN -> when (mode) {
            SharedThemeMode.SYSTEM -> "Sistem"
            SharedThemeMode.LIGHT -> "Terang"
            SharedThemeMode.DARK -> "Gelap"
        }
    }

    fun solarPhaseLabel(phaseName: String, lang: AppLanguage): String {
        if (lang == AppLanguage.ENGLISH) return phaseName
        return when (phaseName) {
            SolarPhase.NIGHT.displayName -> "Malam"
            SolarPhase.ASTRONOMICAL_TWILIGHT.displayName -> "Fajar/Senja Astronomis"
            SolarPhase.NAUTICAL_TWILIGHT.displayName -> "Fajar/Senja Nautika"
            SolarPhase.BLUE_HOUR.displayName -> "Blue Hour"
            SolarPhase.CIVIL_TWILIGHT.displayName -> "Fajar/Senja Sipil"
            SolarPhase.GOLDEN_HOUR.displayName -> "Golden Hour"
            SolarPhase.DAY.displayName -> "Siang"
            else -> phaseName
        }
    }

    fun moonPhaseLabel(phaseName: String, lang: AppLanguage): String {
        if (lang == AppLanguage.ENGLISH) return phaseName
        return when (phaseName) {
            MoonPhase.NEW_MOON.displayName -> "Bulan Baru"
            MoonPhase.WAXING_CRESCENT.displayName -> "Sabit Awal"
            MoonPhase.FIRST_QUARTER.displayName -> "Kuartal Pertama"
            MoonPhase.WAXING_GIBBOUS.displayName -> "Cembung Awal"
            MoonPhase.FULL_MOON.displayName -> "Bulan Purnama"
            MoonPhase.WANING_GIBBOUS.displayName -> "Cembung Akhir"
            MoonPhase.LAST_QUARTER.displayName -> "Kuartal Akhir"
            MoonPhase.WANING_CRESCENT.displayName -> "Sabit Akhir"
            else -> phaseName
        }
    }

    fun formatCountdown(secondsTotal: Long): String {
        val safe = secondsTotal.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        val secs = safe % 60L
        return "%02d:%02d:%02d".format(hours, mins, secs)
    }

    fun formatShortDuration(secondsTotal: Long, lang: AppLanguage): String {
        val safe = secondsTotal.coerceAtLeast(0L)
        val hours = safe / 3600L
        val mins = (safe % 3600L) / 60L
        return if (lang == AppLanguage.INDONESIAN) {
            if (hours > 0) "${hours}j ${mins}m" else "${mins}m"
        } else {
            if (hours > 0) "${hours}h ${mins}m" else "${mins}m"
        }
    }
}
