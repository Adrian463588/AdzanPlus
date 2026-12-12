package com.adzannotif.shared.domain

import com.adzannotif.core.prayer.CalculationParameters
import com.adzannotif.core.prayer.DateComponents
import com.adzannotif.core.prayer.PrayerTimes
import com.adzannotif.core.prayer.PrayerTimesResult
import com.adzannotif.core.prayer.Qibla
import kotlinx.datetime.LocalDate

/**
 * Pure KMP calculator delegating all Islamic prayer and Qibla math to `:core-prayer`.
 * Returns `null` when solar events cannot be solved instead of inventing fallback times.
 */
object PrayerScheduleCalculator {
    fun calculateDay(
        date: LocalDate,
        location: SharedLocationInfo,
        settings: SharedUserSettings,
    ): SharedPrayerTimeRecord? {
        val isCustom = settings.calculationMethod == com.adzannotif.core.prayer.CalculationMethod.CUSTOM
        val params = CalculationParameters(
            method = settings.calculationMethod,
            fajrAngle = if (isCustom) settings.customFajrAngle else settings.calculationMethod.fajrAngle,
            ishaAngle = if (isCustom) settings.customIshaAngle else settings.calculationMethod.ishaAngle,
            ishaInterval = if (isCustom) settings.customIshaInterval else settings.calculationMethod.ishaInterval,
            maghribAngle = if (isCustom) settings.customMaghribAngle else settings.calculationMethod.maghribAngle,
            madhab = settings.madhab,
            highLatitudeRule = settings.highLatitudeRule,
            prayerAdjustments = settings.toPrayerAdjustments(),
        )
        val result = PrayerTimes.calculate(
            coordinates = location.toCoordinates(),
            dateComponents = DateComponents(date.year, date.monthNumber, date.dayOfMonth),
            calculationParameters = params,
        )
        val times = (result as? PrayerTimesResult.Available)?.value ?: return null
        return SharedPrayerTimeRecord(
            date = date,
            coordinates = times.coordinates,
            imsak = times.imsak,
            fajr = times.fajr,
            sunrise = times.sunrise,
            dhuha = times.dhuha,
            dhuhr = times.dhuhr,
            asr = times.asr,
            maghrib = times.maghrib,
            isha = times.isha,
            midnight = times.sunnahTimes.middleOfTheNight,
            firstThirdOfTheNight = times.sunnahTimes.firstThirdOfTheNight,
            lastThirdOfTheNight = times.sunnahTimes.lastThirdOfTheNight,
        )
    }

    fun calculateMonth(
        year: Int,
        month: Int,
        location: SharedLocationInfo,
        settings: SharedUserSettings,
    ): List<SharedPrayerTimeRecord> {
        val daysInMonth = daysInMonth(year, month)
        return (1..daysInMonth).mapNotNull { day ->
            calculateDay(LocalDate(year, month, day), location, settings)
        }
    }

    fun calculateQibla(location: SharedLocationInfo): Qibla =
        Qibla.fromCoordinates(location.toCoordinates())

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        2 -> if (isLeapYear(year)) 29 else 28
        4, 6, 9, 11 -> 30
        else -> 31
    }

    private fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)
}
