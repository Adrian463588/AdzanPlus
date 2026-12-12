package com.adzannotif.shared

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PrayerScheduleCalculator
import com.adzannotif.shared.domain.SharedUserSettings
import kotlinx.datetime.LocalDate
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class SharedCalculatorsTest {
    private val yogyakarta = OfflineCityCatalog.allCities.first { it.id == "id_yogyakarta" }

    @Test
    fun prayerScheduleCalculatorComputesKemenagDailyAndMonthlySchedules() {
        val settings = SharedUserSettings(calculationMethod = CalculationMethod.KEMENAG_RI)
        val day = PrayerScheduleCalculator.calculateDay(LocalDate(2026, 12, 12), yogyakarta, settings)
        assertNotNull(day)
        assertTrue(day.imsak < day.fajr)
        assertTrue(day.fajr < day.sunrise)
        assertTrue(day.sunrise < day.dhuha)
        assertTrue(day.dhuha < day.dhuhr)
        assertTrue(day.dhuhr < day.asr)
        assertTrue(day.asr < day.maghrib)
        assertTrue(day.maghrib < day.isha)

        val month = PrayerScheduleCalculator.calculateMonth(2026, 12, yogyakarta, settings)
        assertEquals(31, month.size)

        val qibla = PrayerScheduleCalculator.calculateQibla(yogyakarta)
        assertTrue(qibla.direction in 294.0..296.0)
        assertTrue(qibla.distanceKm > 8000.0)
    }

    @Test
    fun astronomyCalculatorComputesSunMoonAndMonthCalendarOffline() {
        val calculator = AstronomyCalculator(AstronomyEngine())
        val epoch = 1797051600000L // 2026-12-12T05:00:00Z (~12:00 WIB)
        val sun = calculator.getSunInfo(yogyakarta, epoch)
        assertNotNull(sun.riseMillis)
        assertNotNull(sun.setMillis)
        assertNotNull(sun.morningGoldenHourStartMillis)
        assertNotNull(sun.eveningGoldenHourStartMillis)

        val moon = calculator.getMoonInfo(yogyakarta, epoch)
        assertTrue(moon.illuminationPercent in 0.0..100.0)
        assertTrue(moon.distanceKm in 350_000.0..410_000.0)

        val calendar = calculator.getMonthCalendar(
            location = yogyakarta,
            year = 2026,
            month = 12,
            settings = SharedUserSettings(),
            today = LocalDate(2026, 12, 12),
        )
        assertEquals(31, calendar.size)
        assertEquals(1, calendar.count { it.isToday })
        assertNotNull(calendar.first().prayerTimes)
        assertTrue(calendar.first().hijriYear >= 1448)

        val curve = calculator.getSunDayCurve(yogyakarta, epoch, stepMinutes = 30)
        assertTrue(curve.size >= 48)
        assertTrue(curve.maxOf { it.altitude } > 30.0)
        assertTrue(curve.minOf { it.altitude } < -20.0)

        val moonCycle = calculator.getMoonCycle(yogyakarta, epoch, days = 30)
        assertEquals(30, moonCycle.size)
        assertTrue(moonCycle.all { it.illuminationPercent in 0.0..100.0 })
    }
}
