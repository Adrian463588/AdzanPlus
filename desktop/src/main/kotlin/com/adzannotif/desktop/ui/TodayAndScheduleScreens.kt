package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Print
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.data.DesktopPreferencesStore
import com.adzannotif.desktop.data.ScheduleExporter
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedAdhanSoundType
import java.awt.Desktop
import java.awt.FileDialog
import java.awt.Frame
import java.nio.file.Files
import java.nio.file.Paths
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val DAILY_PRAYER_ROWS = listOf(
    Prayer.IMSAK,
    Prayer.FAJR,
    Prayer.SUNRISE,
    Prayer.DHUHA,
    Prayer.DHUHR,
    Prayer.ASR,
    Prayer.MAGHRIB,
    Prayer.ISHA,
)

@Composable
fun TodayScreen(
    state: DesktopUiState,
    nowMillis: Long,
    controller: DesktopAppController,
) {
    val location = state.preferences.userSettings.selectedLocation ?: return
    val schedule = state.todaySchedule ?: return
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = location.timeZoneId
    val remainingSeconds = ((state.nextPrayerInstant?.toEpochMilliseconds() ?: nowMillis) - nowMillis)
        .div(1000L)
        .coerceAtLeast(0L)

    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1.45f),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            NextPrayerHeroCard(
                locationName = "${location.name}, ${location.country}",
                methodLabel = DesktopStrings.methodLabel(state.preferences.userSettings.calculationMethod, lang),
                hijriLabel = state.hijriToday?.let { "${it.day} ${it.monthName} ${it.year} AH" } ?: "",
                gregorianLabel = UiFormatters.formatDateLong(nowMillis, tz, lang),
                nextPrayerName = state.nextPrayer?.let { DesktopStrings.prayerName(it, lang) } ?: "--",
                nextPrayerTime = UiFormatters.formatInstantHm(state.nextPrayerInstant, tz),
                countdown = DesktopStrings.formatCountdown(remainingSeconds),
                alertsPaused = state.preferences.alarmSettings.alertsPaused,
                isId = isId,
                onTogglePause = controller::togglePauseAlerts,
                onChangeLocation = { controller.openLocationDialog(true) },
            )

            DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeading(
                        title = if (isId) "Jadwal Sholat Hari Ini" else "Today's Prayer Times",
                        subtitle = UiFormatters.formatCoord(location.latitude, location.longitude),
                    )
                    TextButton(onClick = { controller.selectTab(DesktopTab.SCHEDULE) }) {
                        Text(if (isId) "Lihat Sebulan" else "Monthly View")
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                DAILY_PRAYER_ROWS.forEach { prayer ->
                    val instant = schedule.getInstantForPrayer(prayer)
                    val isNext = state.nextPrayer == prayer
                    val isConfigurable = prayer != Prayer.IMSAK
                    val alarmCfg = if (isConfigurable) state.preferences.alarmSettings.getConfigForPrayer(prayer) else null
                    val soundActive = alarmCfg?.isEnabled == true &&
                        alarmCfg.soundType != SharedAdhanSoundType.SILENT &&
                        !state.preferences.alarmSettings.alertsPaused

                    val rowBg = if (isNext) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                    } else {
                        Color.Transparent
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(rowBg)
                            .padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isNext) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                                ),
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = DesktopStrings.prayerName(prayer, lang),
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                color = if (isNext) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                            )
                            if (alarmCfg != null && alarmCfg.preReminderMinutes > 0 && alarmCfg.isEnabled) {
                                Text(
                                    text = if (isId) "Pengingat ${alarmCfg.preReminderMinutes}m sebelumnya"
                                    else "${alarmCfg.preReminderMinutes}m pre-reminder on",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        if (isNext) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.primary,
                            ) {
                                Text(
                                    text = if (isId) "Berikutnya" else "Next",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(Modifier.width(12.dp))
                        }

                        Text(
                            text = UiFormatters.formatInstantHm(instant, tz),
                            style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = if (isNext) FontWeight.Bold else FontWeight.SemiBold,
                            color = if (isNext) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.width(10.dp))

                        if (isConfigurable) {
                            IconButton(
                                onClick = { controller.togglePrayerEnabled(prayer) },
                                modifier = Modifier.size(32.dp),
                            ) {
                                Icon(
                                    imageVector = if (soundActive) Icons.AutoMirrored.Rounded.VolumeUp else Icons.AutoMirrored.Rounded.VolumeOff,
                                    contentDescription = if (soundActive) "Disable alert" else "Enable alert",
                                    tint = if (soundActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        } else {
                            Spacer(Modifier.size(32.dp))
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "${DesktopStrings.prayerName(Prayer.MIDNIGHT, lang)}: ${UiFormatters.formatInstantHm(schedule.midnight, tz)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "${DesktopStrings.prayerName(Prayer.TAHAJJUD, lang)}: ${UiFormatters.formatInstantHm(schedule.lastThirdOfTheNight, tz)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // Right companion column
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            state.qibla?.let { qibla ->
                DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeading(
                            title = if (isId) "Arah Kiblat" else "Qibla Direction",
                            subtitle = if (isId) "%.1f° dari Utara Sejati".format(qibla.direction)
                            else "%.1f° from True North".format(qibla.direction),
                        )
                        TextButton(onClick = { controller.selectTab(DesktopTab.QIBLA) }) {
                            Text(if (isId) "Kompas" else "Compass")
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        QiblaCompassCanvas(
                            bearingDegrees = qibla.direction,
                            modifier = Modifier.size(92.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "%.1f° %s".format(qibla.direction, UiFormatters.cardinalDirection(qibla.direction)),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = if (isId) "${"%,.0f".format(qibla.distanceKm)} km ke Ka'bah"
                                else "${"%,.0f".format(qibla.distanceKm)} km to Makkah",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            DesktopSurfaceCard(
                modifier = Modifier.fillMaxWidth(),
                containerColor = DesktopColors.AstroBackgroundMid,
                borderColor = DesktopColors.AstroBorder,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeading(
                        title = if (isId) "Langit & Astronomi" else "Sky & Observatory",
                        color = DesktopColors.AstroStarWhite,
                        subtitle = state.sunInfo?.let { DesktopStrings.solarPhaseLabel(it.currentPhase, lang) } ?: "",
                        subtitleColor = DesktopColors.AstroMoonGold,
                    )
                    TextButton(onClick = { controller.selectObservatorySubTab(ObservatorySubTab.OVERVIEW) }) {
                        Text(if (isId) "Buka" else "Open", color = DesktopColors.AstroGoldenHour)
                    }
                }

                state.sunInfo?.let { sun ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(if (isId) "Terbit / Terbenam" else "Sunrise / Sunset", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
                            Text(
                                "${UiFormatters.formatClockHm(sun.riseMillis, tz)} — ${UiFormatters.formatClockHm(sun.setMillis, tz)}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = DesktopColors.AstroStarWhite,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Golden Hour", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
                            Text(
                                "${UiFormatters.formatClockHm(sun.eveningGoldenHourStartMillis, tz)}",
                                style = MaterialTheme.typography.bodyLarge,
                                color = DesktopColors.AstroGoldenHour,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }

                state.moonInfo?.let { moon ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            MoonPhaseCanvas(
                                phaseOrdinal = moon.phaseOrdinal,
                                illuminationFraction = moon.illuminationPercent / 100.0,
                                modifier = Modifier.size(34.dp),
                            )
                            Column {
                                Text(
                                    DesktopStrings.moonPhaseLabel(moon.phaseName, lang),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = DesktopColors.AstroStarWhite,
                                    fontWeight = FontWeight.Medium,
                                )
                                Text(
                                    "${moon.illuminationPercent.toInt()}% • Rise ${UiFormatters.formatClockHm(moon.nextRiseMillis ?: moon.riseMillis, tz)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = DesktopColors.AstroMuted,
                                )
                            }
                        }
                    }
                }
            }

            DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeading(
                    title = if (isId) "Widget Desktop & Notifikasi" else "Desktop Widgets & Alerts",
                    subtitle = if (isId) "Jendela mengambang yang selalu di atas layar" else "Glanceable desktop windows & live alert check",
                )
                WidgetToggleRow(
                    label = if (isId) "Widget Jadwal Sholat" else "Prayer Schedule Widget",
                    checked = state.preferences.prayerWidget.visible,
                    onToggle = { controller.togglePrayerWidget() },
                )
                WidgetToggleRow(
                    label = if (isId) "Widget Fase Bulan" else "Moon Phase Widget",
                    checked = state.preferences.moonWidget.visible,
                    onToggle = { controller.toggleMoonWidget() },
                )
                WidgetToggleRow(
                    label = if (isId) "Widget Matahari" else "Solar Tracker Widget",
                    checked = state.preferences.sunWidget.visible,
                    onToggle = { controller.toggleSunWidget() },
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedButton(
                        onClick = controller::togglePrayerWidgetCompact,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.Widgets, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (state.preferences.prayerWidget.compactMode) (if (isId) "Detail" else "Detailed")
                            else (if (isId) "Ringkas" else "Compact"),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = controller::sendTestNotification,
                        modifier = Modifier.weight(1f),
                    ) {
                        Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isId) "Uji Notif" else "Test Alert", maxLines = 1)
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetToggleRow(
    label: String,
    checked: Boolean,
    onToggle: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = { onToggle() })
    }
}

@Composable
private fun NextPrayerHeroCard(
    locationName: String,
    methodLabel: String,
    hijriLabel: String,
    gregorianLabel: String,
    nextPrayerName: String,
    nextPrayerTime: String,
    countdown: String,
    alertsPaused: Boolean,
    isId: Boolean,
    onTogglePause: () -> Unit,
    onChangeLocation: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = DesktopColors.LightPrimary,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(Color(0xFF005A3F), Color(0xFF007B56)),
                    ),
                )
                .padding(18.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(
                    modifier = Modifier.weight(1.3f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = Color.White.copy(alpha = 0.16f),
                            onClick = onChangeLocation,
                        ) {
                            Text(
                                text = locationName,
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        if (hijriLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xFFFFE089).copy(alpha = 0.22f),
                            ) {
                                Text(
                                    text = hijriLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color(0xFFFFE089),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }

                    Text(
                        text = if (isId) "Berikutnya: $nextPrayerName • $nextPrayerTime"
                        else "Up next: $nextPrayerName at $nextPrayerTime",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "$gregorianLabel • $methodLabel",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.85f),
                    )
                }

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = countdown,
                        style = MaterialTheme.typography.displayLarge.copy(fontFamily = FontFamily.Monospace),
                        color = Color.White,
                    )
                    Button(
                        onClick = onTogglePause,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (alertsPaused) Color(0xFFFFE089) else Color.White.copy(alpha = 0.18f),
                            contentColor = if (alertsPaused) Color(0xFF261900) else Color.White,
                        ),
                    ) {
                        Icon(
                            imageVector = if (alertsPaused) Icons.Rounded.NotificationsOff else Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (alertsPaused) (if (isId) "Notif Dijeda (Lanjutkan)" else "Alerts Paused (Resume)")
                            else (if (isId) "Notif Aktif" else "Alerts Active"),
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MonthlyScheduleScreen(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val location = state.preferences.userSettings.selectedLocation ?: return
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = location.timeZoneId

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = UiFormatters.formatMonthYear(state.scheduleYear, state.scheduleMonth, lang),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "${location.name} • ${DesktopStrings.methodLabel(state.preferences.userSettings.calculationMethod, lang)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(onClick = {
                        val methodLabel = DesktopStrings.methodLabel(state.preferences.userSettings.calculationMethod, lang)
                        val csv = ScheduleExporter.toCsv(
                            location = location,
                            methodLabel = methodLabel,
                            year = state.scheduleYear,
                            month = state.scheduleMonth,
                            records = state.monthlySchedule,
                            lang = lang,
                        )
                        val saved = saveScheduleTextFile(
                            defaultName = "adzanotif-schedule-${state.scheduleYear}-%02d.csv".format(state.scheduleMonth),
                            content = csv,
                        )
                        if (saved != null) {
                            controller.showStatusNotice(if (isId) "Jadwal CSV disimpan ke $saved" else "Saved CSV schedule to $saved")
                        }
                    }) {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("CSV")
                    }
                    OutlinedButton(onClick = {
                        val methodLabel = DesktopStrings.methodLabel(state.preferences.userSettings.calculationMethod, lang)
                        val html = ScheduleExporter.toPrintableHtml(
                            location = location,
                            methodLabel = methodLabel,
                            year = state.scheduleYear,
                            month = state.scheduleMonth,
                            records = state.monthlySchedule,
                            lang = lang,
                        )
                        val outDir = DesktopPreferencesStore.defaultDataDir()
                        val htmlPath = outDir.resolve("schedule-${state.scheduleYear}-%02d.html".format(state.scheduleMonth))
                        runCatching {
                            Files.createDirectories(outDir)
                            Files.writeString(htmlPath, html)
                            val opened = runCatching {
                                if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.BROWSE)) {
                                    Desktop.getDesktop().browse(htmlPath.toUri())
                                    true
                                } else {
                                    val opener = when (com.adzannotif.desktop.platform.DesktopOs.detect()) {
                                        com.adzannotif.desktop.platform.DesktopOs.MACOS -> "open"
                                        com.adzannotif.desktop.platform.DesktopOs.LINUX -> "xdg-open"
                                        com.adzannotif.desktop.platform.DesktopOs.WINDOWS -> "cmd"
                                    }
                                    val cmd = if (opener == "cmd") {
                                        listOf("cmd", "/c", "start", "", htmlPath.toAbsolutePath().toString())
                                    } else {
                                        listOf(opener, htmlPath.toAbsolutePath().toString())
                                    }
                                    ProcessBuilder(cmd).start()
                                    true
                                }
                            }.getOrElse {
                                runCatching {
                                    if (com.adzannotif.desktop.platform.DesktopOs.detect() == com.adzannotif.desktop.platform.DesktopOs.MACOS) {
                                        ProcessBuilder("open", htmlPath.toAbsolutePath().toString()).start()
                                        true
                                    } else {
                                        ProcessBuilder("xdg-open", htmlPath.toAbsolutePath().toString()).start()
                                        true
                                    }
                                }.getOrDefault(false)
                            }
                            val msg = if (opened) {
                                if (isId) "Membuka tampilan cetak jadwal: $htmlPath" else "Opened printable timetable: $htmlPath"
                            } else {
                                if (isId) "Jadwal HTML disimpan di $htmlPath" else "Saved printable timetable at $htmlPath"
                            }
                            controller.showStatusNotice(msg)
                        }
                    }) {
                        Icon(Icons.Rounded.Print, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (isId) "Cetak" else "Print")
                    }
                    OutlinedButton(onClick = { controller.changeScheduleMonth(-1) }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                    }
                    OutlinedButton(onClick = { controller.changeScheduleMonth(1) }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                    }
                }
            }
        }

        DesktopSurfaceCard(
            modifier = Modifier.fillMaxWidth().weight(1f),
            contentPadding = PaddingValues(0.dp),
        ) {
            // Header row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                ScheduleHeaderCell(if (isId) "Tgl" else "Day", Modifier.weight(0.6f))
                ScheduleHeaderCell("Imsak", Modifier.weight(1f))
                ScheduleHeaderCell(if (isId) "Subuh" else "Fajr", Modifier.weight(1f))
                ScheduleHeaderCell(if (isId) "Terbit" else "Sunrise", Modifier.weight(1f))
                ScheduleHeaderCell("Dhuha", Modifier.weight(1f))
                ScheduleHeaderCell(if (isId) "Dzuhur" else "Dhuhr", Modifier.weight(1f))
                ScheduleHeaderCell(if (isId) "Ashar" else "Asr", Modifier.weight(1f))
                ScheduleHeaderCell("Maghrib", Modifier.weight(1f))
                ScheduleHeaderCell(if (isId) "Isya" else "Isha", Modifier.weight(1f))
            }

            LazyColumn(modifier = Modifier.fillMaxSize()) {
                items(state.monthlySchedule) { rec ->
                    val isToday = rec.date == state.todaySchedule?.date
                    val bg = if (isToday) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f) else Color.Transparent
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(bg)
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "%02d".format(rec.date.dayOfMonth),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isToday) FontWeight.Bold else FontWeight.Medium,
                            color = if (isToday) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(0.6f),
                        )
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.imsak, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.fajr, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.sunrise, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.dhuha, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.dhuhr, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.asr, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.maghrib, tz), Modifier.weight(1f), isToday)
                        ScheduleTimeCell(UiFormatters.formatInstantHm(rec.isha, tz), Modifier.weight(1f), isToday)
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                }
            }
        }
    }
}

@Composable
private fun ScheduleHeaderCell(label: String, modifier: Modifier) {
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
    )
}

@Composable
private fun ScheduleTimeCell(value: String, modifier: Modifier, highlight: Boolean) {
    Text(
        text = value,
        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
        fontWeight = if (highlight) FontWeight.Bold else FontWeight.Normal,
        color = if (highlight) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
        modifier = modifier,
    )
}

@Composable
fun QiblaScreen(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val location = state.preferences.userSettings.selectedLocation ?: return
    val qibla = state.qibla ?: return
    val isId = state.preferences.userSettings.language == AppLanguage.INDONESIAN

    Row(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        DesktopSurfaceCard(
            modifier = Modifier.weight(1.2f),
            contentPadding = PaddingValues(32.dp),
        ) {
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                QiblaCompassCanvas(
                    bearingDegrees = qibla.direction,
                    modifier = Modifier.size(340.dp),
                    showDegreeTicks = true,
                )
            }
        }

        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(Icons.Rounded.Explore, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isId) "Kompas Kiblat Desktop" else "Desktop Qibla Bearing",
                        style = MaterialTheme.typography.headlineMedium,
                    )
                }

                Text(
                    text = "%.2f° %s".format(qibla.direction, UiFormatters.cardinalDirection(qibla.direction)),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = if (isId) "Jarak lingkaran besar ke Ka'bah (Makkah): ${"%,.1f".format(qibla.distanceKm)} km"
                    else "Great-circle distance to the Kaaba (Makkah): ${"%,.1f".format(qibla.distanceKm)} km",
                    style = MaterialTheme.typography.bodyLarge,
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                Text(
                    text = "${location.name} (${UiFormatters.formatCoord(location.latitude, location.longitude)})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (isId)
                        "Catatan perangkat desktop: Kompas ditampilkan mengacu ke Utara Sejati (0°) karena PC/laptop umumnya tidak memiliki sensor magnetometer internal."
                    else
                        "Desktop reference note: Displayed relative to True North (0°) since desktop PCs generally do not include a live compass sensor.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                OutlinedButton(onClick = { controller.openLocationDialog(true) }) {
                    Text(if (isId) "Ubah Lokasi" else "Change Location")
                }
            }
        }
    }
}

@Composable
fun QiblaCompassCanvas(
    bearingDegrees: Double,
    modifier: Modifier = Modifier,
    showDegreeTicks: Boolean = false,
) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    val ringColor = MaterialTheme.colorScheme.outline
    val surfaceColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f * 0.88f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(color = surfaceColor, radius = radius, center = center)
        drawCircle(color = ringColor, radius = radius, center = center, style = Stroke(width = 2.5f))
        drawCircle(color = ringColor.copy(alpha = 0.4f), radius = radius * 0.65f, center = center, style = Stroke(width = 1.2f))

        if (showDegreeTicks) {
            for (deg in 0 until 360 step 15) {
                val rad = (deg - 90.0) * PI / 180.0
                val inner = if (deg % 45 == 0) radius * 0.86f else radius * 0.92f
                val p1 = Offset(center.x + (cos(rad) * inner).toFloat(), center.y + (sin(rad) * inner).toFloat())
                val p2 = Offset(center.x + (cos(rad) * radius).toFloat(), center.y + (sin(rad) * radius).toFloat())
                drawLine(ringColor, p1, p2, strokeWidth = if (deg % 90 == 0) 3f else 1.5f)
            }
        }

        // North marker
        val northPos = Offset(center.x, center.y - radius)
        drawCircle(color = primary.copy(alpha = 0.25f), radius = radius * 0.08f, center = northPos)

        // Bearing needle pointing toward Makkah
        val qiblaRad = (bearingDegrees - 90.0) * PI / 180.0
        val tip = Offset(
            center.x + (cos(qiblaRad) * radius * 0.84f).toFloat(),
            center.y + (sin(qiblaRad) * radius * 0.84f).toFloat(),
        )
        val tail = Offset(
            center.x - (cos(qiblaRad) * radius * 0.30f).toFloat(),
            center.y - (sin(qiblaRad) * radius * 0.30f).toFloat(),
        )
        val perpRad = qiblaRad + PI / 2.0
        val sideL = Offset(
            center.x + (cos(perpRad) * radius * 0.07f).toFloat(),
            center.y + (sin(perpRad) * radius * 0.07f).toFloat(),
        )
        val sideR = Offset(
            center.x - (cos(perpRad) * radius * 0.07f).toFloat(),
            center.y - (sin(perpRad) * radius * 0.07f).toFloat(),
        )

        val arrowPath = Path().apply {
            moveTo(tip.x, tip.y)
            lineTo(sideL.x, sideL.y)
            lineTo(tail.x, tail.y)
            lineTo(sideR.x, sideR.y)
            close()
        }
        drawPath(arrowPath, color = primary)
        drawLine(accent, center, tip, strokeWidth = 3f, cap = StrokeCap.Round)
        drawCircle(color = accent, radius = radius * 0.09f, center = tip)
        drawCircle(color = primary, radius = radius * 0.06f, center = center)
    }
}

private fun saveScheduleTextFile(defaultName: String, content: String): String? {
    val dialog = FileDialog(null as Frame?, "Export Monthly Prayer Schedule", FileDialog.SAVE).apply {
        file = defaultName
        isVisible = true
    }
    val dir = dialog.directory ?: return null
    val name = dialog.file ?: return null
    val target = Paths.get(dir, name)
    Files.writeString(target, content)
    return target.toAbsolutePath().toString()
}
