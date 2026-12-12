package com.adzannotif.shared.domain

import com.adzannotif.core.astronomy.ObserverLocation
import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.Coordinates
import com.adzannotif.core.prayer.HighLatitudeRule
import com.adzannotif.core.prayer.Madhab
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.core.prayer.PrayerAdjustments
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.serialization.Serializable

@Serializable
enum class SharedThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
}

@Serializable
enum class AppLanguage {
    ENGLISH,
    INDONESIAN,
}

@Serializable
data class SharedLocationInfo(
    val id: String,
    val name: String,
    val country: String,
    val latitude: Double,
    val longitude: Double,
    val elevation: Double = 0.0,
    val timeZoneId: String,
    val isAutoDetected: Boolean = false,
) {
    fun toCoordinates(): Coordinates = Coordinates(latitude, longitude)

    fun toObserverLocation(): ObserverLocation = ObserverLocation(
        latitude = latitude,
        longitude = longitude,
        elevationMeters = elevation,
        timeZoneId = timeZoneId,
    )
}

@Serializable
data class SharedUserSettings(
    val calculationMethod: CalculationMethod = CalculationMethod.KEMENAG_RI,
    val madhab: Madhab = Madhab.SHAFI,
    val highLatitudeRule: HighLatitudeRule = HighLatitudeRule.MIDDLE_OF_THE_NIGHT,
    val ihtiyatMinutes: Int = 2,
    val fajrAdjustment: Int = 2,
    val dhuhrAdjustment: Int = 2,
    val asrAdjustment: Int = 2,
    val maghribAdjustment: Int = 2,
    val ishaAdjustment: Int = 2,
    val themeMode: SharedThemeMode = SharedThemeMode.SYSTEM,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val useAutoLocation: Boolean = false,
    val selectedLocation: SharedLocationInfo? = null,
    val customFajrAngle: Double = 18.0,
    val customIshaAngle: Double = 18.0,
    val customIshaInterval: Int = 0,
    val customMaghribAngle: Double = 0.0,
) {
    fun toPrayerAdjustments(): PrayerAdjustments = PrayerAdjustments(
        imsak = ihtiyatMinutes,
        fajr = fajrAdjustment,
        sunrise = 0,
        dhuhr = dhuhrAdjustment,
        asr = asrAdjustment,
        maghrib = maghribAdjustment,
        isha = ishaAdjustment,
    )
}

@Serializable
enum class SharedAdhanSoundType {
    FULL_ADHAN,
    SHORT_TAKBEER,
    BEEP_NOTIFICATION,
    SILENT,
}

@Serializable
enum class SharedAdhanVoice(
    val titleEn: String,
    val titleId: String,
    val rawResName: String,
) {
    MAKKAH("Adhan Makkah (Masjid al-Haram)", "Adzan Makkah (Masjidil Haram)", "adhan_makkah"),
    MADINAH("Adhan Madinah (Al-Masjid an-Nabawi)", "Adzan Madinah (Masjid Nabawi)", "adhan_madinah"),
    AL_AQSA("Adhan Al-Aqsa (Al-Quds)", "Adzan Al-Aqsa (Al-Quds)", "adhan_alaqsa"),
    EGYPT("Adhan Egypt", "Adzan Mesir", "adhan_egypt"),
    KUWAIT("Adhan Kuwait (Misyari)", "Adzan Kuwait (Misyari)", "adhan_kuwait"),
    FAJR_SPECIAL("Adhan Fajr Special", "Adzan Subuh Khusus", "adhan_fajr"),
    SYSTEM_DEFAULT("System Notification Chime", "Nada Notifikasi Sistem", "system_default"),
}

@Serializable
data class SharedAlarmConfig(
    val prayer: Prayer,
    val isEnabled: Boolean = true,
    val soundType: SharedAdhanSoundType = SharedAdhanSoundType.FULL_ADHAN,
    val adhanVoice: SharedAdhanVoice = if (prayer == Prayer.FAJR) SharedAdhanVoice.FAJR_SPECIAL else SharedAdhanVoice.MAKKAH,
    val customAudioPath: String? = null,
    val preReminderMinutes: Int = 0,
)

@Serializable
enum class SharedCelestialAlertType {
    GOLDEN_HOUR_START,
    BLUE_HOUR_START,
    MOONRISE,
    MOONSET,
    FULL_MOON,
    NEW_MOON,
}

@Serializable
data class SharedCelestialAlertSettings(
    val goldenHourStart: Boolean = false,
    val blueHourStart: Boolean = false,
    val moonrise: Boolean = false,
    val moonset: Boolean = false,
    val fullMoon: Boolean = false,
    val newMoon: Boolean = false,
    val minutesBefore: Int = 0,
) {
    fun isEnabled(eventType: SharedSkyEventType): Boolean = when (eventType) {
        SharedSkyEventType.GOLDEN_HOUR_MORNING_START,
        SharedSkyEventType.GOLDEN_HOUR_EVENING_START -> goldenHourStart
        SharedSkyEventType.BLUE_HOUR_MORNING_START,
        SharedSkyEventType.BLUE_HOUR_EVENING_START -> blueHourStart
        SharedSkyEventType.MOONRISE -> moonrise
        SharedSkyEventType.MOONSET -> moonset
        SharedSkyEventType.FULL_MOON -> fullMoon
        SharedSkyEventType.NEW_MOON -> newMoon
        else -> false
    }

    fun isEnabled(alertType: SharedCelestialAlertType): Boolean = when (alertType) {
        SharedCelestialAlertType.GOLDEN_HOUR_START -> goldenHourStart
        SharedCelestialAlertType.BLUE_HOUR_START -> blueHourStart
        SharedCelestialAlertType.MOONRISE -> moonrise
        SharedCelestialAlertType.MOONSET -> moonset
        SharedCelestialAlertType.FULL_MOON -> fullMoon
        SharedCelestialAlertType.NEW_MOON -> newMoon
    }

    fun withEnabled(alertType: SharedCelestialAlertType, enabled: Boolean): SharedCelestialAlertSettings = when (alertType) {
        SharedCelestialAlertType.GOLDEN_HOUR_START -> copy(goldenHourStart = enabled)
        SharedCelestialAlertType.BLUE_HOUR_START -> copy(blueHourStart = enabled)
        SharedCelestialAlertType.MOONRISE -> copy(moonrise = enabled)
        SharedCelestialAlertType.MOONSET -> copy(moonset = enabled)
        SharedCelestialAlertType.FULL_MOON -> copy(fullMoon = enabled)
        SharedCelestialAlertType.NEW_MOON -> copy(newMoon = enabled)
    }
}

@Serializable
data class SharedAllAlarmSettings(
    val fajr: SharedAlarmConfig = SharedAlarmConfig(Prayer.FAJR, adhanVoice = SharedAdhanVoice.FAJR_SPECIAL, preReminderMinutes = 10),
    val sunrise: SharedAlarmConfig = SharedAlarmConfig(Prayer.SUNRISE, isEnabled = false, soundType = SharedAdhanSoundType.BEEP_NOTIFICATION),
    val dhuha: SharedAlarmConfig = SharedAlarmConfig(Prayer.DHUHA, isEnabled = false, soundType = SharedAdhanSoundType.BEEP_NOTIFICATION),
    val dhuhr: SharedAlarmConfig = SharedAlarmConfig(Prayer.DHUHR, preReminderMinutes = 10),
    val asr: SharedAlarmConfig = SharedAlarmConfig(Prayer.ASR, preReminderMinutes = 10),
    val maghrib: SharedAlarmConfig = SharedAlarmConfig(Prayer.MAGHRIB, preReminderMinutes = 10),
    val isha: SharedAlarmConfig = SharedAlarmConfig(Prayer.ISHA, preReminderMinutes = 10),
    val alertsPaused: Boolean = false,
    val dndAutoSilenceMinutes: Int = 15,
    val celestialAlerts: SharedCelestialAlertSettings = SharedCelestialAlertSettings(),
) {
    fun getConfigForPrayer(prayer: Prayer): SharedAlarmConfig = when (prayer) {
        Prayer.FAJR -> fajr
        Prayer.SUNRISE -> sunrise
        Prayer.DHUHA -> dhuha
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
        Prayer.IMSAK, Prayer.MIDNIGHT, Prayer.TAHAJJUD -> fajr
    }

    fun updateConfig(config: SharedAlarmConfig): SharedAllAlarmSettings = when (config.prayer) {
        Prayer.FAJR -> copy(fajr = config)
        Prayer.SUNRISE -> copy(sunrise = config)
        Prayer.DHUHA -> copy(dhuha = config)
        Prayer.DHUHR -> copy(dhuhr = config)
        Prayer.ASR -> copy(asr = config)
        Prayer.MAGHRIB -> copy(maghrib = config)
        Prayer.ISHA -> copy(isha = config)
        Prayer.IMSAK, Prayer.MIDNIGHT, Prayer.TAHAJJUD -> this
    }
}

data class SharedPrayerTimeRecord(
    val date: LocalDate,
    val coordinates: Coordinates,
    val imsak: Instant,
    val fajr: Instant,
    val sunrise: Instant,
    val dhuha: Instant,
    val dhuhr: Instant,
    val asr: Instant,
    val maghrib: Instant,
    val isha: Instant,
    val midnight: Instant,
    val firstThirdOfTheNight: Instant? = null,
    val lastThirdOfTheNight: Instant? = null,
) {
    fun getInstantForPrayer(prayer: Prayer): Instant? = when (prayer) {
        Prayer.IMSAK -> imsak
        Prayer.FAJR -> fajr
        Prayer.SUNRISE -> sunrise
        Prayer.DHUHA -> dhuha
        Prayer.DHUHR -> dhuhr
        Prayer.ASR -> asr
        Prayer.MAGHRIB -> maghrib
        Prayer.ISHA -> isha
        Prayer.MIDNIGHT -> midnight
        Prayer.TAHAJJUD -> lastThirdOfTheNight
    }

    fun findNextPrayer(now: Instant): Pair<Prayer, Instant>? {
        val schedule = listOf(
            Prayer.FAJR to fajr,
            Prayer.SUNRISE to sunrise,
            Prayer.DHUHA to dhuha,
            Prayer.DHUHR to dhuhr,
            Prayer.ASR to asr,
            Prayer.MAGHRIB to maghrib,
            Prayer.ISHA to isha,
        )
        return schedule.firstOrNull { it.second > now }
    }

    fun findCurrentPrayer(now: Instant): Prayer? = when {
        now < fajr -> null
        now < sunrise -> Prayer.FAJR
        now < dhuha -> Prayer.SUNRISE
        now < dhuhr -> Prayer.DHUHA
        now < asr -> Prayer.DHUHR
        now < maghrib -> Prayer.ASR
        now < isha -> Prayer.MAGHRIB
        else -> Prayer.ISHA
    }
}

data class SharedMoonInfo(
    val riseMillis: Long?,
    val setMillis: Long?,
    val transitMillis: Long?,
    val azimuth: Double,
    val altitude: Double,
    val azimuthAtRise: Double?,
    val phaseName: String,
    val phaseOrdinal: Int,
    val illuminationPercent: Double,
    val ageInDays: Double,
    val distanceKm: Double,
    val isApogee: Boolean,
    val isPerigee: Boolean,
    val nextRiseMillis: Long? = null,
    val azimuthAtSet: Double? = null,
)

data class SharedSunInfo(
    val calculationEpochMillis: Long = 0L,
    val riseMillis: Long?,
    val setMillis: Long?,
    val noonMillis: Long?,
    val azimuth: Double,
    val altitude: Double,
    val azimuthAtRise: Double?,
    val azimuthAtSet: Double?,
    val currentPhase: String,
    val civilDawnMillis: Long?,
    val civilDuskMillis: Long?,
    val nauticalDawnMillis: Long?,
    val nauticalDuskMillis: Long?,
    val astronomicalDawnMillis: Long?,
    val astronomicalDuskMillis: Long?,
    val morningGoldenHourStartMillis: Long?,
    val morningGoldenHourEndMillis: Long?,
    val eveningGoldenHourStartMillis: Long?,
    val eveningGoldenHourEndMillis: Long?,
    val morningBlueHourStartMillis: Long?,
    val morningBlueHourEndMillis: Long?,
    val eveningBlueHourStartMillis: Long?,
    val eveningBlueHourEndMillis: Long?,
    val nextEventMillis: Long? = null,
    val nextEventName: String? = null,
)

data class SharedVisibleStar(
    val hipId: Int,
    val name: String?,
    val azimuth: Double,
    val altitude: Double,
    val magnitude: Double,
)

data class SharedConstellationData(
    val name: String,
    val abbreviation: String,
    val lines: List<Pair<Int, Int>>,
)

data class SharedStarMapData(
    val visibleStars: List<SharedVisibleStar>,
    val constellations: List<SharedConstellationData>,
    val sunAzimuth: Double,
    val sunAltitude: Double,
    val moonAzimuth: Double,
    val moonAltitude: Double,
    val observerLatitude: Double,
    val observerLongitude: Double,
    val epochMillis: Long,
)

data class SharedCalendarDay(
    val gregorianEpochMillis: Long,
    val gregorianDay: Int,
    val gregorianMonth: Int,
    val gregorianYear: Int,
    val hijriDay: Int,
    val hijriMonth: Int,
    val hijriYear: Int,
    val hijriMonthName: String,
    val prayerTimes: SharedPrayerTimeRecord? = null,
    val moonPhaseName: String,
    val moonPhaseOrdinal: Int,
    val moonIlluminationPercent: Double,
    val isNewMoon: Boolean,
    val isFullMoon: Boolean,
    val goldenHourMorningStartMillis: Long?,
    val sunriseMillis: Long?,
    val sunsetMillis: Long?,
    val isToday: Boolean = false,
)

enum class SharedSkyEventType {
    SUNRISE,
    SUNSET,
    MOONRISE,
    MOONSET,
    GOLDEN_HOUR_MORNING_START,
    GOLDEN_HOUR_MORNING_END,
    GOLDEN_HOUR_EVENING_START,
    GOLDEN_HOUR_EVENING_END,
    BLUE_HOUR_MORNING_START,
    BLUE_HOUR_MORNING_END,
    BLUE_HOUR_EVENING_START,
    BLUE_HOUR_EVENING_END,
    FULL_MOON,
    NEW_MOON,
}

data class SharedSkyEvent(
    val type: SharedSkyEventType,
    val epochMillis: Long,
    val label: String,
)

data class SunArcSample(
    val epochMillis: Long,
    val minuteOfDay: Int,
    val altitude: Double,
    val azimuth: Double,
    val solarPhase: String,
)

data class MoonCycleDay(
    val epochMillis: Long,
    val dayOfMonthOffset: Int,
    val phaseName: String,
    val phaseOrdinal: Int,
    val illuminationPercent: Double,
    val ageInDays: Double,
)
