package com.adzannotif.shared

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PrayerScheduleCalculator
import com.adzannotif.shared.domain.SharedUserSettings
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toLocalDateTime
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
        assertNotNull(moon.azimuthAtRise)
        assertNotNull(moon.azimuthAtSet)
        assertTrue(moon.azimuthAtRise!! in 0.0..360.0)
        assertTrue(moon.azimuthAtSet!! in 0.0..360.0)
    }

    @Test
    fun customCalculationMethodUsesCustomAnglesAndIntervals() {
        val isna = PrayerScheduleCalculator.calculateDay(
            LocalDate(2026, 12, 12),
            yogyakarta,
            SharedUserSettings(calculationMethod = CalculationMethod.NORTH_AMERICA),
        )
        val customIsna = PrayerScheduleCalculator.calculateDay(
            LocalDate(2026, 12, 12),
            yogyakarta,
            SharedUserSettings(
                calculationMethod = CalculationMethod.CUSTOM,
                customFajrAngle = 15.0,
                customIshaAngle = 15.0,
                customIshaInterval = 0,
            ),
        )
        assertNotNull(isna)
        assertNotNull(customIsna)
        assertEquals(isna.fajr, customIsna.fajr)
        assertEquals(isna.isha, customIsna.isha)

        val customInterval = PrayerScheduleCalculator.calculateDay(
            LocalDate(2026, 12, 12),
            yogyakarta,
            SharedUserSettings(
                calculationMethod = CalculationMethod.CUSTOM,
                customFajrAngle = 18.5,
                customIshaAngle = 0.0,
                customIshaInterval = 90,
                fajrAdjustment = 0,
                dhuhrAdjustment = 0,
                asrAdjustment = 0,
                maghribAdjustment = 0,
                ishaAdjustment = 0,
            ),
        )
        assertNotNull(customInterval)
        assertEquals(90L * 60_000L, customInterval.isha.toEpochMilliseconds() - customInterval.maghrib.toEpochMilliseconds())
    }

    @Test
    fun yogyakartaAndJakartaKemenagAndMwlMatchCorePrayerParity() {
        val jakarta = OfflineCityCatalog.allCities.first { it.id == "id_jakarta" }
        val date = LocalDate(2026, 12, 12)
        val coreDate = com.adzannotif.core.prayer.DateComponents(2026, 12, 12)

        listOf(yogyakarta, jakarta).forEach { city ->
            listOf(
                CalculationMethod.KEMENAG_RI,
                CalculationMethod.MUSLIM_WORLD_LEAGUE,
            ).forEach { method ->
                val settings = SharedUserSettings(
                    calculationMethod = method,
                    fajrAdjustment = if (method == CalculationMethod.KEMENAG_RI) 2 else 0,
                    dhuhrAdjustment = if (method == CalculationMethod.KEMENAG_RI) 2 else 0,
                    asrAdjustment = if (method == CalculationMethod.KEMENAG_RI) 2 else 0,
                    maghribAdjustment = if (method == CalculationMethod.KEMENAG_RI) 2 else 0,
                    ishaAdjustment = if (method == CalculationMethod.KEMENAG_RI) 2 else 0,
                )
                val sharedTimes = PrayerScheduleCalculator.calculateDay(date, city, settings)
                assertNotNull(sharedTimes)

                val params = method.createParameters(
                    prayerAdjustments = if (method == CalculationMethod.KEMENAG_RI) {
                        com.adzannotif.core.prayer.PrayerAdjustments.KEMENAG_DEFAULT_IHTIYATH
                    } else {
                        com.adzannotif.core.prayer.PrayerAdjustments()
                    },
                )
                val coreTimes = com.adzannotif.core.prayer.PrayerTimes(
                    com.adzannotif.core.prayer.Coordinates(city.latitude, city.longitude),
                    coreDate,
                    params,
                )
                assertEquals(coreTimes.fajr, sharedTimes.fajr)
                assertEquals(coreTimes.dhuhr, sharedTimes.dhuhr)
                assertEquals(coreTimes.asr, sharedTimes.asr)
                assertEquals(coreTimes.maghrib, sharedTimes.maghrib)
                assertEquals(coreTimes.isha, sharedTimes.isha)
            }
        }
    }

    @Test
    fun astronomySunMatchesNoaaReferenceAndMoonPhasesCoverFullLunation() {
        val calculator = AstronomyCalculator(AstronomyEngine())
        val yogyakartaEpoch = kotlinx.datetime.Instant.parse("2026-12-12T05:00:00Z").toEpochMilliseconds()
        val sunYogya = calculator.getSunInfo(yogyakarta, yogyakartaEpoch)
        val tzWib = kotlinx.datetime.TimeZone.of("Asia/Jakarta")

        val riseLocal = kotlinx.datetime.Instant.fromEpochMilliseconds(sunYogya.riseMillis!!).toLocalDateTime(tzWib)
        val noonLocal = kotlinx.datetime.Instant.fromEpochMilliseconds(sunYogya.noonMillis!!).toLocalDateTime(tzWib)
        val setLocal = kotlinx.datetime.Instant.fromEpochMilliseconds(sunYogya.setMillis!!).toLocalDateTime(tzWib)

        val riseMin = riseLocal.hour * 60 + riseLocal.minute
        val noonMin = noonLocal.hour * 60 + noonLocal.minute
        val setMin = setLocal.hour * 60 + setLocal.minute

        // NOAA Solar reference for Yogyakarta (-7.7956, 110.3695) on 2026-12-12: rise ~05:15, noon ~11:32, set ~17:49 WIB
        assertTrue(kotlin.math.abs(riseMin - (5 * 60 + 15)) <= 2, "Sunrise $riseLocal outside +/-2m NOAA ref (05:15)")
        assertTrue(kotlin.math.abs(noonMin - (11 * 60 + 32)) <= 2, "Solar noon $noonLocal outside +/-2m NOAA ref (11:32)")
        assertTrue(kotlin.math.abs(setMin - (17 * 60 + 49)) <= 2, "Sunset $setLocal outside +/-2m NOAA ref (17:49)")

        // NOAA reference for Greenwich (51.4779, -0.0015) on Vernal Equinox 2026-03-20: rise ~06:03 UTC, set ~18:13 UTC
        val greenwich = OfflineCityCatalog.allCities.first { it.id == "intl_london" }
        val equinoxEpoch = kotlinx.datetime.Instant.parse("2026-03-20T12:00:00Z").toEpochMilliseconds()
        val sunEquinox = calculator.getSunInfo(greenwich, equinoxEpoch)
        val eqRise = kotlinx.datetime.Instant.fromEpochMilliseconds(sunEquinox.riseMillis!!).toLocalDateTime(kotlinx.datetime.TimeZone.UTC)
        val eqSet = kotlinx.datetime.Instant.fromEpochMilliseconds(sunEquinox.setMillis!!).toLocalDateTime(kotlinx.datetime.TimeZone.UTC)
        assertTrue(kotlin.math.abs((eqRise.hour * 60 + eqRise.minute) - (6 * 60 + 3)) <= 3, "Equinox rise $eqRise")
        assertTrue(kotlin.math.abs((eqSet.hour * 60 + eqSet.minute) - (18 * 60 + 13)) <= 3, "Equinox set $eqSet")

        // Real 2026 New Moon (Dec 9) and Full Moon (Dec 24) exact phase classification
        val newMoon = calculator.getMoonInfo(
            yogyakarta,
            kotlinx.datetime.Instant.parse("2026-12-09T01:00:00Z").toEpochMilliseconds(),
        )
        assertEquals(com.adzannotif.core.astronomy.MoonPhase.NEW_MOON.displayName, newMoon.phaseName)

        val fullMoon = calculator.getMoonInfo(
            yogyakarta,
            kotlinx.datetime.Instant.parse("2026-12-24T01:30:00Z").toEpochMilliseconds(),
        )
        assertEquals(com.adzannotif.core.astronomy.MoonPhase.FULL_MOON.displayName, fullMoon.phaseName)

        val seenPhases = (0 until 30).map { offset ->
            calculator.getMoonInfo(yogyakarta, newMoonEpochPlusDays(offset)).phaseName
        }.toSet()
        assertTrue(seenPhases.contains(com.adzannotif.core.astronomy.MoonPhase.NEW_MOON.displayName))
        assertTrue(seenPhases.contains(com.adzannotif.core.astronomy.MoonPhase.FIRST_QUARTER.displayName))
        assertTrue(seenPhases.contains(com.adzannotif.core.astronomy.MoonPhase.FULL_MOON.displayName))
        assertTrue(seenPhases.contains(com.adzannotif.core.astronomy.MoonPhase.LAST_QUARTER.displayName))

        // Umm al-Qura Hijri reference parity (2026-08-17 -> 4 Rabi' al-Awwal 1448 AH)
        val hijriMonth = calculator.getMonthCalendar(yogyakarta, 2026, 8, SharedUserSettings(), LocalDate(2026, 8, 17))
        val aug17 = hijriMonth.first { it.gregorianYear == 2026 && it.gregorianMonth == 8 && it.gregorianDay == 17 }
        assertEquals(1448, aug17.hijriYear)
        assertEquals(3, aug17.hijriMonth)
        assertEquals(4, aug17.hijriDay)
    }

    private fun newMoonEpochPlusDays(days: Int): Long =
        kotlinx.datetime.Instant.parse("2026-12-09T01:00:00Z").toEpochMilliseconds() + days * 86_400_000L
}
