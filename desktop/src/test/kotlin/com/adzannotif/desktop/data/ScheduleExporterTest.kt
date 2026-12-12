package com.adzannotif.desktop.data

import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.PrayerScheduleCalculator
import com.adzannotif.shared.domain.SharedUserSettings
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ScheduleExporterTest {
    @Test
    fun exportsMonthlyScheduleToCsvAndPrintableHtml() {
        val yogya = OfflineCityCatalog.allCities.first { it.id == "id_yogyakarta" }
        val settings = SharedUserSettings(
            selectedLocation = yogya,
            calculationMethod = CalculationMethod.KEMENAG_RI,
        )
        val records = PrayerScheduleCalculator.calculateMonth(2026, 12, yogya, settings)
        assertEquals(31, records.size)

        val csv = ScheduleExporter.toCsv(
            location = yogya,
            methodLabel = "Kemenag RI",
            year = 2026,
            month = 12,
            records = records,
            lang = AppLanguage.ENGLISH,
        )
        val lines = csv.trim().lines()
        assertTrue(lines.first().startsWith("# AdzanNotif"))
        assertTrue(lines.any { it.startsWith("Date,Imsak,Fajr") })
        assertTrue(lines.any { it.startsWith("2026-12-12,") })
        assertEquals(31, lines.count { it.startsWith("2026-12-") })

        val html = ScheduleExporter.toPrintableHtml(
            location = yogya,
            methodLabel = "Kemenag RI",
            year = 2026,
            month = 12,
            records = records,
            lang = AppLanguage.INDONESIAN,
        )
        assertTrue(html.contains("<table"))
        assertTrue(html.contains("Yogyakarta"))
        assertTrue(html.contains("2026-12-12"))
        assertTrue(html.contains("Subuh"))
    }
}
