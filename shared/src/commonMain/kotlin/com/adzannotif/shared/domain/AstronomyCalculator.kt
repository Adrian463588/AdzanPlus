package com.adzannotif.shared.domain

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.astronomy.AstronomyEvent
import com.adzannotif.core.astronomy.HijriDate
import com.adzannotif.core.astronomy.MoonPhase
import com.adzannotif.core.astronomy.ObserverLocation
import kotlinx.datetime.DatePeriod
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atTime
import kotlinx.datetime.plus
import kotlinx.datetime.toInstant
import kotlinx.datetime.toLocalDateTime

/**
 * Platform-neutral astronomy orchestration wrapping `:core-astronomy`'s [AstronomyEngine].
 */
class AstronomyCalculator(
    private val engine: AstronomyEngine,
) {
    fun getSunInfo(locationInfo: SharedLocationInfo, epochMillis: Long): SharedSunInfo {
        val location = locationInfo.toObserverLocation()
        val state = engine.getSunState(location, epochMillis)
        val nextEvent = nextSunEvent(location, epochMillis)
        return SharedSunInfo(
            calculationEpochMillis = epochMillis,
            riseMillis = state.riseMillis,
            setMillis = state.setMillis,
            noonMillis = state.noonMillis,
            azimuth = state.position.azimuth,
            altitude = state.position.altitude,
            azimuthAtRise = state.azimuthAtRise,
            azimuthAtSet = state.azimuthAtSet,
            currentPhase = state.currentPhase.displayName,
            civilDawnMillis = state.twilight.civilDawn,
            civilDuskMillis = state.twilight.civilDusk,
            nauticalDawnMillis = state.twilight.nauticalDawn,
            nauticalDuskMillis = state.twilight.nauticalDusk,
            astronomicalDawnMillis = state.twilight.astronomicalDawn,
            astronomicalDuskMillis = state.twilight.astronomicalDusk,
            morningGoldenHourStartMillis = state.goldenBlueHour.morningGoldenHour?.startMillis,
            morningGoldenHourEndMillis = state.goldenBlueHour.morningGoldenHour?.endMillis,
            eveningGoldenHourStartMillis = state.goldenBlueHour.eveningGoldenHour?.startMillis,
            eveningGoldenHourEndMillis = state.goldenBlueHour.eveningGoldenHour?.endMillis,
            morningBlueHourStartMillis = state.goldenBlueHour.morningBlueHour?.startMillis,
            morningBlueHourEndMillis = state.goldenBlueHour.morningBlueHour?.endMillis,
            eveningBlueHourStartMillis = state.goldenBlueHour.eveningBlueHour?.startMillis,
            eveningBlueHourEndMillis = state.goldenBlueHour.eveningBlueHour?.endMillis,
            nextEventMillis = nextEvent?.first,
            nextEventName = nextEvent?.second,
        )
    }

    fun getMoonInfo(locationInfo: SharedLocationInfo, epochMillis: Long): SharedMoonInfo {
        val location = locationInfo.toObserverLocation()
        val state = engine.getMoonState(location, epochMillis)
        val nextRise = nextMoonrise(location, epochMillis, state.riseMillis)
        return SharedMoonInfo(
            riseMillis = nextRise,
            nextRiseMillis = nextRise,
            setMillis = state.setMillis,
            transitMillis = state.transitMillis,
            azimuth = state.position.azimuth,
            altitude = state.position.altitude,
            azimuthAtRise = state.azimuthAtRise,
            phaseName = state.phase.displayName,
            phaseOrdinal = state.phase.ordinal,
            illuminationPercent = state.illuminationFraction * 100.0,
            ageInDays = state.ageInDays,
            distanceKm = state.distanceKm,
            isApogee = state.isApogee,
            isPerigee = state.isPerigee,
            azimuthAtSet = state.azimuthAtSet,
        )
    }

    fun getStarMapData(locationInfo: SharedLocationInfo, epochMillis: Long): SharedStarMapData {
        val location = locationInfo.toObserverLocation()
        val stars = engine.getVisibleStars(location, epochMillis).map { sp ->
            SharedVisibleStar(
                hipId = sp.star.hipId,
                name = sp.star.name,
                azimuth = sp.azimuth,
                altitude = sp.altitude,
                magnitude = sp.star.magnitude,
            )
        }
        val constellations = engine.getConstellations().map { c ->
            SharedConstellationData(
                name = c.name,
                abbreviation = c.abbreviation,
                lines = c.lines.map { it.fromHipId to it.toHipId },
            )
        }
        val sunPos = engine.getSunState(location, epochMillis).position
        val moonPos = engine.getMoonState(location, epochMillis).position
        return SharedStarMapData(
            visibleStars = stars,
            constellations = constellations,
            sunAzimuth = sunPos.azimuth,
            sunAltitude = sunPos.altitude,
            moonAzimuth = moonPos.azimuth,
            moonAltitude = moonPos.altitude,
            observerLatitude = locationInfo.latitude,
            observerLongitude = locationInfo.longitude,
            epochMillis = epochMillis,
        )
    }

    fun getHijriDate(gregorianEpochMillis: Long, timeZoneId: String): HijriDate =
        engine.getHijriDate(gregorianEpochMillis, TimeZone.of(timeZoneId))

    fun getMonthCalendar(
        location: SharedLocationInfo,
        year: Int,
        month: Int,
        settings: SharedUserSettings,
        today: LocalDate,
    ): List<SharedCalendarDay> {
        val tz = TimeZone.of(location.timeZoneId)
        val obs = location.toObserverLocation()
        val daysInMonth = PrayerScheduleCalculator.daysInMonth(year, month)

        return (1..daysInMonth).map { day ->
            val date = LocalDate(year, month, day)
            val noonMillis = date.atTime(12, 0).toInstant(tz).toEpochMilliseconds()
            val sunState = engine.getSunState(obs, noonMillis)
            val moonState = engine.getMoonState(obs, noonMillis)
            val hijri = runCatching { engine.getHijriDate(noonMillis, tz) }
                .getOrElse { HijriDate(0, 0, 0, "") }
            val prayers = PrayerScheduleCalculator.calculateDay(date, location, settings)

            SharedCalendarDay(
                gregorianEpochMillis = noonMillis,
                gregorianDay = day,
                gregorianMonth = month,
                gregorianYear = year,
                hijriDay = hijri.day,
                hijriMonth = hijri.month,
                hijriYear = hijri.year,
                hijriMonthName = hijri.monthName,
                prayerTimes = prayers,
                moonPhaseName = moonState.phase.displayName,
                moonPhaseOrdinal = moonState.phase.ordinal,
                moonIlluminationPercent = moonState.illuminationFraction * 100.0,
                isNewMoon = moonState.phase == MoonPhase.NEW_MOON,
                isFullMoon = moonState.phase == MoonPhase.FULL_MOON,
                goldenHourMorningStartMillis = sunState.goldenBlueHour.morningGoldenHour?.startMillis,
                sunriseMillis = sunState.riseMillis,
                sunsetMillis = sunState.setMillis,
                isToday = date == today,
            )
        }
    }

    fun getUpcomingEvents(
        locationInfo: SharedLocationInfo,
        fromMillis: Long,
        days: Int,
    ): List<SharedSkyEvent> {
        val obs = locationInfo.toObserverLocation()
        val tz = TimeZone.of(locationInfo.timeZoneId)
        val startDate = Instant.fromEpochMilliseconds(fromMillis).toLocalDateTime(tz).date
        val events = mutableListOf<SharedSkyEvent>()

        for (offset in 0 until days) {
            val dayDate = startDate.plus(DatePeriod(days = offset))
            val dayMillis = dayDate.atTime(12, 0).toInstant(tz).toEpochMilliseconds()
            engine.getDayEvents(obs, dayMillis).forEach { astroEvent ->
                val type = astroEvent.toSkyEventType()
                events.add(SharedSkyEvent(type = type, epochMillis = astroEvent.epochMillis, label = type.name))
            }
        }
        return events.sortedBy { it.epochMillis }
    }

    /**
     * Samples the solar trajectory across a local civil day for the Sun Detail arc visualization.
     */
    fun getSunDayCurve(
        locationInfo: SharedLocationInfo,
        dateEpochMillis: Long,
        stepMinutes: Int = 20,
    ): List<SunArcSample> {
        val tz = TimeZone.of(locationInfo.timeZoneId)
        val obs = locationInfo.toObserverLocation()
        val localDate = Instant.fromEpochMilliseconds(dateEpochMillis).toLocalDateTime(tz).date
        val dayStart = localDate.atTime(0, 0).toInstant(tz).toEpochMilliseconds()
        val safeStep = stepMinutes.coerceIn(5, 60)
        val samples = mutableListOf<SunArcSample>()
        var minute = 0
        while (minute <= 24 * 60) {
            val sampleMillis = dayStart + minute * 60_000L
            val state = engine.getSunState(obs, sampleMillis)
            samples.add(
                SunArcSample(
                    epochMillis = sampleMillis,
                    minuteOfDay = minute,
                    altitude = state.position.altitude,
                    azimuth = state.position.azimuth,
                    solarPhase = state.currentPhase.displayName,
                ),
            )
            minute += safeStep
        }
        return samples
    }

    /**
     * Computes a 30-day lunar phase sequence starting from [startEpochMillis] for Moon Detail parity.
     */
    fun getMoonCycle(
        locationInfo: SharedLocationInfo,
        startEpochMillis: Long,
        days: Int = 30,
    ): List<MoonCycleDay> {
        val tz = TimeZone.of(locationInfo.timeZoneId)
        val obs = locationInfo.toObserverLocation()
        val baseDate = Instant.fromEpochMilliseconds(startEpochMillis).toLocalDateTime(tz).date
        return (0 until days.coerceIn(1, 35)).map { offset ->
            val targetDate = baseDate.plus(DatePeriod(days = offset))
            val noonMillis = targetDate.atTime(12, 0).toInstant(tz).toEpochMilliseconds()
            val moon = engine.getMoonState(obs, noonMillis)
            MoonCycleDay(
                epochMillis = noonMillis,
                dayOfMonthOffset = offset,
                phaseName = moon.phase.displayName,
                phaseOrdinal = moon.phase.ordinal,
                illuminationPercent = moon.illuminationFraction * 100.0,
                ageInDays = moon.ageInDays,
            )
        }
    }

    private fun nextMoonrise(
        location: ObserverLocation,
        epochMillis: Long,
        todayRiseMillis: Long?,
    ): Long? {
        if (todayRiseMillis != null && todayRiseMillis > epochMillis) return todayRiseMillis
        val tz = TimeZone.of(location.timeZoneId)
        val baseDate = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(tz).date
        for (offset in 1..3) {
            val dayMillis = baseDate.plus(DatePeriod(days = offset)).atTime(12, 0).toInstant(tz).toEpochMilliseconds()
            val rise = engine.getMoonState(location, dayMillis).riseMillis
            if (rise != null && rise > epochMillis) return rise
        }
        return null
    }

    private fun nextSunEvent(
        location: ObserverLocation,
        fromMillis: Long,
    ): Pair<Long, String>? {
        val tz = TimeZone.of(location.timeZoneId)
        val baseDate = Instant.fromEpochMilliseconds(fromMillis).toLocalDateTime(tz).date
        val candidates = mutableListOf<Pair<Long, String>>()
        for (offset in 0..1) {
            val dayMillis = baseDate.plus(DatePeriod(days = offset)).atTime(12, 0).toInstant(tz).toEpochMilliseconds()
            val sun = engine.getSunState(location, dayMillis)
            sun.twilight.civilDawn?.takeIf { it > fromMillis }?.let { candidates.add(it to "CIVIL_TWILIGHT_DAWN") }
            sun.twilight.civilDusk?.takeIf { it > fromMillis }?.let { candidates.add(it to "CIVIL_TWILIGHT_DUSK") }
            engine.getDayEvents(location, dayMillis).forEach { event ->
                val key = event.sunEventKeyOrNull() ?: return@forEach
                if (event.epochMillis > fromMillis) candidates.add(event.epochMillis to key)
            }
        }
        return candidates.minByOrNull { it.first }
    }

    private fun AstronomyEvent.sunEventKeyOrNull(): String? = when (this) {
        is AstronomyEvent.Sunrise -> SharedSkyEventType.SUNRISE.name
        is AstronomyEvent.Sunset -> SharedSkyEventType.SUNSET.name
        is AstronomyEvent.GoldenHourStart -> if (isMorning) SharedSkyEventType.GOLDEN_HOUR_MORNING_START.name else SharedSkyEventType.GOLDEN_HOUR_EVENING_START.name
        is AstronomyEvent.GoldenHourEnd -> if (isMorning) SharedSkyEventType.GOLDEN_HOUR_MORNING_END.name else SharedSkyEventType.GOLDEN_HOUR_EVENING_END.name
        is AstronomyEvent.BlueHourStart -> if (isMorning) SharedSkyEventType.BLUE_HOUR_MORNING_START.name else SharedSkyEventType.BLUE_HOUR_EVENING_START.name
        is AstronomyEvent.BlueHourEnd -> if (isMorning) SharedSkyEventType.BLUE_HOUR_MORNING_END.name else SharedSkyEventType.BLUE_HOUR_EVENING_END.name
        is AstronomyEvent.Moonrise,
        is AstronomyEvent.Moonset,
        is AstronomyEvent.FullMoon,
        is AstronomyEvent.NewMoon -> null
    }

    private fun AstronomyEvent.toSkyEventType(): SharedSkyEventType = when (this) {
        is AstronomyEvent.Sunrise -> SharedSkyEventType.SUNRISE
        is AstronomyEvent.Sunset -> SharedSkyEventType.SUNSET
        is AstronomyEvent.Moonrise -> SharedSkyEventType.MOONRISE
        is AstronomyEvent.Moonset -> SharedSkyEventType.MOONSET
        is AstronomyEvent.GoldenHourStart -> if (isMorning) SharedSkyEventType.GOLDEN_HOUR_MORNING_START else SharedSkyEventType.GOLDEN_HOUR_EVENING_START
        is AstronomyEvent.GoldenHourEnd -> if (isMorning) SharedSkyEventType.GOLDEN_HOUR_MORNING_END else SharedSkyEventType.GOLDEN_HOUR_EVENING_END
        is AstronomyEvent.BlueHourStart -> if (isMorning) SharedSkyEventType.BLUE_HOUR_MORNING_START else SharedSkyEventType.BLUE_HOUR_EVENING_START
        is AstronomyEvent.BlueHourEnd -> if (isMorning) SharedSkyEventType.BLUE_HOUR_MORNING_END else SharedSkyEventType.BLUE_HOUR_EVENING_END
        is AstronomyEvent.FullMoon -> SharedSkyEventType.FULL_MOON
        is AstronomyEvent.NewMoon -> SharedSkyEventType.NEW_MOON
    }
}
