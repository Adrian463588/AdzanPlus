package com.adzannotif.shared

import com.adzannotif.core.astronomy.AstronomyEngine
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.AstronomyCalculator
import com.adzannotif.shared.domain.DiscreteEventPlanner
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PlannedEventKind
import com.adzannotif.shared.domain.SharedAlarmConfig
import com.adzannotif.shared.domain.SharedAllAlarmSettings
import com.adzannotif.shared.domain.SharedCelestialAlertSettings
import com.adzannotif.shared.domain.SharedUserSettings
import kotlinx.datetime.Instant
import kotlinx.datetime.LocalDateTime
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toInstant
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class DiscreteEventPlannerTest {
    private val yogyakarta = OfflineCityCatalog.allCities.first { it.id == "id_yogyakarta" }
    private val newYork = OfflineCityCatalog.allCities.first { it.id == "intl_new_york" }
    private val astronomyCalculator = AstronomyCalculator(AstronomyEngine())

    @Test
    fun schedulesPreAdhanAndAdhanWithDeterministicKeysAndSuppressesDuplicates() {
        val now = LocalDateTime(2026, 12, 12, 3, 0, 0)
            .toInstant(TimeZone.of(yogyakarta.timeZoneId))
        val alarms = SharedAllAlarmSettings(
            fajr = SharedAlarmConfig(Prayer.FAJR, isEnabled = true, preReminderMinutes = 10),
        )
        val settings = SharedUserSettings(selectedLocation = yogyakarta)

        val plan = DiscreteEventPlanner.reconcile(
            now = now,
            location = yogyakarta,
            settings = settings,
            alarms = alarms,
            language = AppLanguage.ENGLISH,
            profileRevision = 1L,
            deliveredKeys = emptySet(),
            astronomyCalculator = astronomyCalculator,
        )

        val fajrPre = plan.upcomingEvents.firstOrNull {
            it.kind == PlannedEventKind.PRE_ADHAN && it.prayer == Prayer.FAJR
        }
        val fajrAdhan = plan.upcomingEvents.firstOrNull {
            it.kind == PlannedEventKind.ADHAN && it.prayer == Prayer.FAJR
        }
        assertNotNull(fajrPre)
        assertNotNull(fajrAdhan)
        assertEquals(10 * 60_000L, fajrAdhan.fireAtEpochMillis - fajrPre.fireAtEpochMillis)
        assertTrue(fajrPre.title.contains("10 minutes until Fajr"))

        // Reconciling again when key is already delivered suppresses duplicate scheduling
        val secondPlan = DiscreteEventPlanner.reconcile(
            now = now,
            location = yogyakarta,
            settings = settings,
            alarms = alarms,
            language = AppLanguage.ENGLISH,
            profileRevision = 1L,
            deliveredKeys = setOf(fajrPre.idempotencyKey),
            astronomyCalculator = astronomyCalculator,
        )
        assertFalse(secondPlan.upcomingEvents.any { it.idempotencyKey == fajrPre.idempotencyKey })
    }

    @Test
    fun suppressesStaleAdhanAudioAfterLongSleepAndLogsMissedEvent() {
        val fajrCheckDay = LocalDateTime(2026, 12, 12, 7, 30, 0)
            .toInstant(TimeZone.of(yogyakarta.timeZoneId))
        val alarms = SharedAllAlarmSettings(
            fajr = SharedAlarmConfig(Prayer.FAJR, isEnabled = true, preReminderMinutes = 10),
        )
        val settings = SharedUserSettings(selectedLocation = yogyakarta)

        val plan = DiscreteEventPlanner.reconcile(
            now = fajrCheckDay,
            location = yogyakarta,
            settings = settings,
            alarms = alarms,
            language = AppLanguage.ENGLISH,
            profileRevision = 1L,
            deliveredKeys = emptySet(),
            astronomyCalculator = astronomyCalculator,
            lastCheckedEpochMillis = LocalDateTime(2026, 12, 12, 2, 0, 0)
                .toInstant(TimeZone.of(yogyakarta.timeZoneId))
                .toEpochMilliseconds(),
        )

        val missedFajr = plan.missedEvents.firstOrNull {
            it.kind == PlannedEventKind.ADHAN && it.prayer == Prayer.FAJR
        }
        assertNotNull(missedFajr)
        assertTrue(missedFajr.suppressAudioBecauseStale)
    }

    @Test
    fun handlesDstTransitionAndRevisionChangesCleanly() {
        val dstSpringForward = LocalDateTime(2026, 3, 8, 1, 30, 0)
            .toInstant(TimeZone.of(newYork.timeZoneId))
        val settings = SharedUserSettings(selectedLocation = newYork)
        val alarms = SharedAllAlarmSettings(
            celestialAlerts = SharedCelestialAlertSettings(goldenHourStart = true, minutesBefore = 5),
        )

        val planRev1 = DiscreteEventPlanner.reconcile(
            now = dstSpringForward,
            location = newYork,
            settings = settings,
            alarms = alarms,
            language = AppLanguage.ENGLISH,
            profileRevision = 1L,
            deliveredKeys = emptySet(),
            astronomyCalculator = astronomyCalculator,
        )
        val planRev2 = DiscreteEventPlanner.reconcile(
            now = dstSpringForward,
            location = newYork,
            settings = settings,
            alarms = alarms,
            language = AppLanguage.ENGLISH,
            profileRevision = 2L,
            deliveredKeys = emptySet(),
            astronomyCalculator = astronomyCalculator,
        )
        assertTrue(planRev1.upcomingEvents.any { it.kind == PlannedEventKind.CELESTIAL })
        assertTrue(planRev1.upcomingEvents.first().idempotencyKey != planRev2.upcomingEvents.first().idempotencyKey)
    }
}
