package com.adzannotif.desktop.data

import com.adzannotif.desktop.ui.DesktopStrings
import com.adzannotif.desktop.ui.UiFormatters
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedLocationInfo
import com.adzannotif.shared.domain.SharedPrayerTimeRecord

/**
 * Pure offline CSV and printable HTML schedule exporter for the 30-day timetable.
 */
object ScheduleExporter {
    fun toCsv(
        location: SharedLocationInfo,
        methodLabel: String,
        year: Int,
        month: Int,
        records: List<SharedPrayerTimeRecord>,
        lang: AppLanguage,
    ): String {
        val tz = location.timeZoneId
        val sb = StringBuilder()
        sb.appendLine("# AdzanNotif Monthly Prayer Schedule (${UiFormatters.formatMonthYear(year, month, lang)})")
        sb.appendLine("# Location: ${location.name}, ${location.country} (${tz}) | Method: $methodLabel")
        sb.appendLine("Date,Imsak,Fajr,Sunrise,Dhuha,Dhuhr,Asr,Maghrib,Isha")
        for (rec in records) {
            sb.appendLine(
                listOf(
                    rec.date.toString(),
                    UiFormatters.formatInstantHm(rec.imsak, tz),
                    UiFormatters.formatInstantHm(rec.fajr, tz),
                    UiFormatters.formatInstantHm(rec.sunrise, tz),
                    UiFormatters.formatInstantHm(rec.dhuha, tz),
                    UiFormatters.formatInstantHm(rec.dhuhr, tz),
                    UiFormatters.formatInstantHm(rec.asr, tz),
                    UiFormatters.formatInstantHm(rec.maghrib, tz),
                    UiFormatters.formatInstantHm(rec.isha, tz),
                ).joinToString(","),
            )
        }
        return sb.toString()
    }

    fun toPrintableHtml(
        location: SharedLocationInfo,
        methodLabel: String,
        year: Int,
        month: Int,
        records: List<SharedPrayerTimeRecord>,
        lang: AppLanguage,
    ): String {
        val tz = location.timeZoneId
        val isId = lang == AppLanguage.INDONESIAN
        val title = UiFormatters.formatMonthYear(year, month, lang)
        val headers = if (isId) {
            listOf("Tanggal", "Imsak", "Subuh", "Terbit", "Dhuha", "Dzuhur", "Ashar", "Maghrib", "Isya")
        } else {
            listOf("Date", "Imsak", "Fajr", "Sunrise", "Dhuha", "Dhuhr", "Asr", "Maghrib", "Isha")
        }
        val rows = records.joinToString("\n") { rec ->
            val cols = listOf(
                rec.date.toString(),
                UiFormatters.formatInstantHm(rec.imsak, tz),
                UiFormatters.formatInstantHm(rec.fajr, tz),
                UiFormatters.formatInstantHm(rec.sunrise, tz),
                UiFormatters.formatInstantHm(rec.dhuha, tz),
                UiFormatters.formatInstantHm(rec.dhuhr, tz),
                UiFormatters.formatInstantHm(rec.asr, tz),
                UiFormatters.formatInstantHm(rec.maghrib, tz),
                UiFormatters.formatInstantHm(rec.isha, tz),
            )
            "<tr>${cols.joinToString("") { "<td>${escapeHtml(it)}</td>" }}</tr>"
        }
        return """
            <!DOCTYPE html>
            <html lang="${if (isId) "id" else "en"}">
            <head>
              <meta charset="utf-8" />
              <title>AdzanNotif — ${escapeHtml(title)}</title>
              <style>
                body { font-family: Ubuntu, "Plus Jakarta Sans", sans-serif; color: #191C1B; margin: 28px; }
                h1 { font-size: 20px; color: #006C4C; margin: 0 0 4px; }
                p { margin: 0 0 16px; color: #3F4945; font-size: 13px; }
                table { width: 100%; border-collapse: collapse; font-size: 13px; }
                th, td { border: 1px solid #C0C9C3; padding: 6px 8px; text-align: center; }
                th { background: #E4ECE7; font-weight: 600; }
                tr:nth-child(even) { background: #F6F9F7; }
                @media print { body { margin: 12px; } }
              </style>
            </head>
            <body>
              <h1>AdzanNotif — ${escapeHtml(title)}</h1>
              <p>${escapeHtml(location.name)}, ${escapeHtml(location.country)} (${escapeHtml(tz)}) • ${escapeHtml(methodLabel)}</p>
              <table>
                <thead><tr>${headers.joinToString("") { "<th>${escapeHtml(it)}</th>" }}</tr></thead>
                <tbody>$rows</tbody>
              </table>
              <script>window.addEventListener('load', function () { window.print(); });</script>
            </body>
            </html>
        """.trimIndent()
    }

    private fun escapeHtml(raw: String): String = raw
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
}
