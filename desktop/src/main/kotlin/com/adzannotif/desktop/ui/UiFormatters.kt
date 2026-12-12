package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedSkyEventType
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.roundToInt

/**
 * Shared formatting helpers and reusable card containers across desktop screens.
 */
object UiFormatters {
    fun formatClockHm(epochMillis: Long?, timeZoneId: String): String {
        if (epochMillis == null) return "--:--"
        val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.of(timeZoneId))
        return "%02d:%02d".format(dt.hour, dt.minute)
    }

    fun formatInstantHm(instant: Instant?, timeZoneId: String): String {
        if (instant == null) return "--:--"
        val dt = instant.toLocalDateTime(TimeZone.of(timeZoneId))
        return "%02d:%02d".format(dt.hour, dt.minute)
    }

    fun formatClockHms(epochMillis: Long, timeZoneId: String): String {
        val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.of(timeZoneId))
        return "%02d:%02d:%02d".format(dt.hour, dt.minute, dt.second)
    }

    fun formatDateLong(epochMillis: Long, timeZoneId: String, lang: AppLanguage): String {
        val dt = Instant.fromEpochMilliseconds(epochMillis).toLocalDateTime(TimeZone.of(timeZoneId))
        val monthName = monthShortName(dt.monthNumber, lang)
        val dayName = dayShortName(dt.dayOfWeek.ordinal, lang)
        return "$dayName, ${dt.dayOfMonth} $monthName ${dt.year}"
    }

    fun formatMonthYear(year: Int, month: Int, lang: AppLanguage): String =
        "${monthFullName(month, lang)} $year"

    fun monthFullName(month: Int, lang: AppLanguage): String {
        val en = listOf(
            "January", "February", "March", "April", "May", "June",
            "July", "August", "September", "October", "November", "December",
        )
        val id = listOf(
            "Januari", "Februari", "Maret", "April", "Mei", "Juni",
            "Juli", "Agustus", "September", "Oktober", "November", "Desember",
        )
        val idx = (month - 1).coerceIn(0, 11)
        return if (lang == AppLanguage.INDONESIAN) id[idx] else en[idx]
    }

    fun monthShortName(month: Int, lang: AppLanguage): String =
        monthFullName(month, lang).take(3)

    private fun dayShortName(ordinal: Int, lang: AppLanguage): String {
        val en = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        val id = listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
        val idx = ordinal.coerceIn(0, 6)
        return if (lang == AppLanguage.INDONESIAN) id[idx] else en[idx]
    }

    fun formatCoord(lat: Double, lon: Double): String {
        val latDir = if (lat >= 0) "N" else "S"
        val lonDir = if (lon >= 0) "E" else "W"
        return "%.3f° %s, %.3f° %s".format(kotlin.math.abs(lat), latDir, kotlin.math.abs(lon), lonDir)
    }

    fun cardinalDirection(azimuthDeg: Double): String {
        val dirs = arrayOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val norm = ((azimuthDeg % 360.0) + 360.0) % 360.0
        val idx = ((norm + 11.25) / 22.5).roundToInt() % 16
        return dirs[idx]
    }

    fun skyEventLabel(type: SharedSkyEventType, lang: AppLanguage): String = when (lang) {
        AppLanguage.ENGLISH -> when (type) {
            SharedSkyEventType.SUNRISE -> "Sunrise"
            SharedSkyEventType.SUNSET -> "Sunset"
            SharedSkyEventType.MOONRISE -> "Moonrise"
            SharedSkyEventType.MOONSET -> "Moonset"
            SharedSkyEventType.GOLDEN_HOUR_MORNING_START -> "Morning Golden Hour"
            SharedSkyEventType.GOLDEN_HOUR_MORNING_END -> "Morning Golden Hour Ends"
            SharedSkyEventType.GOLDEN_HOUR_EVENING_START -> "Evening Golden Hour"
            SharedSkyEventType.GOLDEN_HOUR_EVENING_END -> "Evening Golden Hour Ends"
            SharedSkyEventType.BLUE_HOUR_MORNING_START -> "Morning Blue Hour"
            SharedSkyEventType.BLUE_HOUR_MORNING_END -> "Morning Blue Hour Ends"
            SharedSkyEventType.BLUE_HOUR_EVENING_START -> "Evening Blue Hour"
            SharedSkyEventType.BLUE_HOUR_EVENING_END -> "Evening Blue Hour Ends"
            SharedSkyEventType.FULL_MOON -> "Full Moon Peak"
            SharedSkyEventType.NEW_MOON -> "New Moon Peak"
        }
        AppLanguage.INDONESIAN -> when (type) {
            SharedSkyEventType.SUNRISE -> "Matahari Terbit"
            SharedSkyEventType.SUNSET -> "Matahari Terbenam"
            SharedSkyEventType.MOONRISE -> "Bulan Terbit"
            SharedSkyEventType.MOONSET -> "Bulan Terbenam"
            SharedSkyEventType.GOLDEN_HOUR_MORNING_START -> "Golden Hour Pagi"
            SharedSkyEventType.GOLDEN_HOUR_MORNING_END -> "Akhir Golden Hour Pagi"
            SharedSkyEventType.GOLDEN_HOUR_EVENING_START -> "Golden Hour Sore"
            SharedSkyEventType.GOLDEN_HOUR_EVENING_END -> "Akhir Golden Hour Sore"
            SharedSkyEventType.BLUE_HOUR_MORNING_START -> "Blue Hour Pagi"
            SharedSkyEventType.BLUE_HOUR_MORNING_END -> "Akhir Blue Hour Pagi"
            SharedSkyEventType.BLUE_HOUR_EVENING_START -> "Blue Hour Senja"
            SharedSkyEventType.BLUE_HOUR_EVENING_END -> "Akhir Blue Hour Senja"
            SharedSkyEventType.FULL_MOON -> "Puncak Purnama"
            SharedSkyEventType.NEW_MOON -> "Puncak Bulan Baru"
        }
    }

    fun sunEventKeyLabel(key: String?, lang: AppLanguage): String {
        if (key == null) return "--"
        if (key == "CIVIL_TWILIGHT_DAWN") return if (lang == AppLanguage.INDONESIAN) "Fajar Sipil" else "Civil Dawn"
        if (key == "CIVIL_TWILIGHT_DUSK") return if (lang == AppLanguage.INDONESIAN) "Senja Sipil" else "Civil Dusk"
        val parsed = SharedSkyEventType.entries.firstOrNull { it.name == key }
        return if (parsed != null) skyEventLabel(parsed, lang) else key
    }
}

@Composable
fun DesktopSurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surface,
    borderColor: Color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = BorderStroke(1.dp, borderColor),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content,
        )
    }
}

@Composable
fun ObservatorySurfaceCard(
    modifier: Modifier = Modifier,
    containerColor: Color = DesktopColors.AstroSurface,
    borderColor: Color = DesktopColors.AstroBorder,
    contentPadding: PaddingValues = PaddingValues(18.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    DesktopSurfaceCard(
        modifier = modifier,
        containerColor = containerColor,
        borderColor = borderColor,
        contentPadding = contentPadding,
        content = content,
    )
}

@Composable
fun SectionHeading(
    title: String,
    color: Color = MaterialTheme.colorScheme.onSurface,
    subtitle: String? = null,
    subtitleColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = color)
        if (!subtitle.isNullOrBlank()) {
            Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = subtitleColor)
        }
    }
}
