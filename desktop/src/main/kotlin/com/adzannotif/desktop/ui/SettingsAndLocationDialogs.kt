package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.adzannotif.core.prayer.CalculationMethod
import com.adzannotif.core.prayer.HighLatitudeRule
import com.adzannotif.core.prayer.Madhab
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.application.SettingsSectionTab
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.SharedAdhanSoundType
import com.adzannotif.shared.domain.SharedAdhanVoice
import com.adzannotif.shared.domain.SharedCelestialAlertType
import com.adzannotif.shared.domain.SharedThemeMode
import java.awt.FileDialog
import java.awt.Frame
import java.io.FilenameFilter
import java.time.ZoneId
import kotlin.math.roundToInt

private val CONFIGURABLE_PRAYERS = listOf(
    Prayer.FAJR,
    Prayer.SUNRISE,
    Prayer.DHUHA,
    Prayer.DHUHR,
    Prayer.ASR,
    Prayer.MAGHRIB,
    Prayer.ISHA,
)

private val OFFSET_PRAYERS = listOf(
    Prayer.IMSAK,
    Prayer.FAJR,
    Prayer.DHUHR,
    Prayer.ASR,
    Prayer.MAGHRIB,
    Prayer.ISHA,
)

@Composable
fun SettingsScreen(
    state: DesktopUiState,
    os: DesktopOs,
    controller: DesktopAppController,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val osName = when (os) {
        DesktopOs.WINDOWS -> "Windows"
        DesktopOs.MACOS -> "macOS"
        DesktopOs.LINUX -> "Ubuntu / Linux"
    }

    Row(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        DesktopSurfaceCard(
            modifier = Modifier.width(236.dp).fillMaxHeight(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        ) {
            val sections = listOf(
                SettingsSectionTab.LOCATION_METHOD to (if (isId) "Lokasi & Metode" else "Location & Method"),
                SettingsSectionTab.PRAYERS_REMINDERS to (if (isId) "Jadwal & Pengingat" else "Prayers & Reminders"),
                SettingsSectionTab.ADHAN_AUDIO to (if (isId) "Audio Adzan" else "Adhan Audio"),
                SettingsSectionTab.CELESTIAL_ALERTS to (if (isId) "Notifikasi Langit" else "Celestial Alerts"),
                SettingsSectionTab.WIDGETS_SYSTEM to (if (isId) "Widget & $osName" else "Widgets & $osName"),
            )
            sections.forEach { (tab, title) ->
                val active = state.settingsTab == tab
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp),
                    color = if (active) MaterialTheme.colorScheme.primaryContainer else androidx.compose.ui.graphics.Color.Transparent,
                    onClick = { controller.selectSettingsTab(tab) },
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when (state.settingsTab) {
                SettingsSectionTab.LOCATION_METHOD -> LocationAndMethodSection(state, controller)
                SettingsSectionTab.PRAYERS_REMINDERS -> PrayersAndRemindersSection(state, controller)
                SettingsSectionTab.ADHAN_AUDIO -> AdhanAudioSection(state, controller)
                SettingsSectionTab.CELESTIAL_ALERTS -> CelestialAlertsSection(state, controller)
                SettingsSectionTab.WIDGETS_SYSTEM -> WidgetsAndSystemSection(state, osName, controller)
            }
        }
    }
}

@Composable
private fun LocationAndMethodSection(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val u = state.preferences.userSettings
    val lang = u.language
    val isId = lang == AppLanguage.INDONESIAN

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val loc = u.selectedLocation
            SectionHeading(
                title = if (isId) "Lokasi Aktif (Offline)" else "Active Location (Offline)",
                subtitle = if (loc != null) "${loc.name}, ${loc.country} • ${UiFormatters.formatCoord(loc.latitude, loc.longitude)} (${loc.timeZoneId})"
                else if (isId) "Belum ada lokasi dipilih" else "No location selected",
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (loc != null) {
                    TextButton(onClick = controller::clearLocation) {
                        Text(if (isId) "Kosongkan" else "Clear")
                    }
                }
                Button(onClick = { controller.openLocationDialog(true) }) {
                    Text(if (isId) "Pilih Kota / Koordinat" else "Choose City / Coordinates")
                }
            }
        }

        if (state.preferences.savedLocations.isNotEmpty()) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
            Text(
                if (isId) "Lokasi Tersimpan" else "Saved Locations",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            state.preferences.savedLocations.forEach { saved ->
                val isCurrent = u.selectedLocation?.id == saved.id
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(onClick = { controller.selectLocation(saved) }) {
                        Text(
                            "${saved.name}, ${saved.country} (${saved.timeZoneId})" + if (isCurrent) " ✓" else "",
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                    if (!isCurrent) {
                        IconButton(onClick = { controller.deleteSavedLocation(saved.id) }) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Remove saved city", modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }
    }

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(title = if (isId) "Metode Perhitungan & Bahasa" else "Calculation Method & Language")

        val availableMethods = CalculationMethod.entries
        DropdownSettingRow(
            label = if (isId) "Metode Hisab" else "Calculation Method",
            currentLabel = DesktopStrings.methodLabel(u.calculationMethod, lang),
            options = availableMethods.map { it to DesktopStrings.methodLabel(it, lang) },
            onSelect = controller::setCalculationMethod,
        )
        if (u.calculationMethod == CalculationMethod.CUSTOM) {
            var fajrInput by remember(u.customFajrAngle) { mutableStateOf(u.customFajrAngle.toString()) }
            var ishaInput by remember(u.customIshaAngle) { mutableStateOf(u.customIshaAngle.toString()) }
            var intervalInput by remember(u.customIshaInterval) { mutableStateOf(u.customIshaInterval.toString()) }
            var maghribInput by remember(u.customMaghribAngle) { mutableStateOf(u.customMaghribAngle.toString()) }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = fajrInput,
                    onValueChange = { fajrInput = it },
                    label = { Text("Fajr (°)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = ishaInput,
                    onValueChange = { ishaInput = it },
                    label = { Text("Isha (°)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = intervalInput,
                    onValueChange = { intervalInput = it },
                    label = { Text("Isha Min") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                OutlinedTextField(
                    value = maghribInput,
                    onValueChange = { maghribInput = it },
                    label = { Text("Maghrib (°)") },
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
            }
            OutlinedButton(onClick = {
                val f = fajrInput.toDoubleOrNull() ?: u.customFajrAngle
                val i = ishaInput.toDoubleOrNull() ?: u.customIshaAngle
                val iv = intervalInput.toIntOrNull() ?: u.customIshaInterval
                val m = maghribInput.toDoubleOrNull() ?: u.customMaghribAngle
                controller.setCustomCalculationParams(f, i, iv, m)
                controller.showStatusNotice(if (isId) "Sudut hisab kustom diterapkan" else "Custom calculation parameters saved")
            }) {
                Text(if (isId) "Terapkan Sudut Kustom" else "Apply Custom Parameters")
            }
        }
        DropdownSettingRow(
            label = "Madhab (Asr)",
            currentLabel = DesktopStrings.madhabLabel(u.madhab, lang),
            options = Madhab.entries.map { it to DesktopStrings.madhabLabel(it, lang) },
            onSelect = controller::setMadhab,
        )
        DropdownSettingRow(
            label = if (isId) "Aturan Lintang Tinggi" else "High-Latitude Rule",
            currentLabel = DesktopStrings.highLatitudeLabel(u.highLatitudeRule, lang),
            options = HighLatitudeRule.entries.map { it to DesktopStrings.highLatitudeLabel(it, lang) },
            onSelect = controller::setHighLatitudeRule,
        )
        DropdownSettingRow(
            label = if (isId) "Bahasa" else "Language",
            currentLabel = if (lang == AppLanguage.INDONESIAN) "Bahasa Indonesia" else "English",
            options = listOf(AppLanguage.ENGLISH to "English", AppLanguage.INDONESIAN to "Bahasa Indonesia"),
            onSelect = controller::setLanguage,
        )
        DropdownSettingRow(
            label = if (isId) "Tema Tampilan" else "Appearance Theme",
            currentLabel = DesktopStrings.themeLabel(u.themeMode, lang),
            options = SharedThemeMode.entries.map { it to DesktopStrings.themeLabel(it, lang) },
            onSelect = controller::setThemeMode,
        )
    }

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Penyesuaian Menit (Ihtiyat)" else "Per-Prayer Minute Adjustments",
            subtitle = if (isId) "Kemenag RI menggunakan +2 menit ihtiyath secara baku" else "Kemenag RI defaults to +2 minutes safety margin",
        )
        OFFSET_PRAYERS.forEach { prayer ->
            val currentMin = when (prayer) {
                Prayer.IMSAK -> u.ihtiyatMinutes
                Prayer.FAJR -> u.fajrAdjustment
                Prayer.DHUHR -> u.dhuhrAdjustment
                Prayer.ASR -> u.asrAdjustment
                Prayer.MAGHRIB -> u.maghribAdjustment
                Prayer.ISHA -> u.ishaAdjustment
                else -> 0
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    if (prayer == Prayer.IMSAK) (if (isId) "Imsak (Ihtiyat)" else "Imsak Offset") else DesktopStrings.prayerName(prayer, lang),
                    style = MaterialTheme.typography.bodyMedium,
                )
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    IconButton(onClick = { controller.setPrayerAdjustment(prayer, currentMin - 1) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Decrease adjustment")
                    }
                    Text(
                        text = "%+d min".format(currentMin),
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                        modifier = Modifier.width(68.dp),
                    )
                    IconButton(onClick = { controller.setPrayerAdjustment(prayer, currentMin + 1) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Increase adjustment")
                    }
                }
            }
        }
    }
}

@Composable
private fun PrayersAndRemindersSection(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            SectionHeading(
                title = if (isId) "Jeda Semua Notifikasi" else "Pause All Alerts",
                subtitle = if (isId) "Menghentikan jadwal pengingat, adzan, dan notifikasi langit untuk sementara"
                else "Temporarily suspend prayer, pre-adhan, and celestial notifications",
            )
            Switch(
                checked = state.preferences.alarmSettings.alertsPaused,
                onCheckedChange = { controller.togglePauseAlerts() },
            )
        }
    }

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Pengaturan Per-Waktu Sholat" else "Per-Prayer Alerts & Pre-Adhan Reminders",
            subtitle = if (isId) "Atur pengingat sebelum waktu tiba dan suara notifikasi"
            else "Choose pre-adhan countdown reminders, sound type, voice, or a custom MP3/WAV file",
        )

        CONFIGURABLE_PRAYERS.forEach { prayer ->
            val cfg = state.preferences.alarmSettings.getConfigForPrayer(prayer)
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(DesktopStrings.prayerName(prayer, lang), style = MaterialTheme.typography.titleMedium)
                        Switch(
                            checked = cfg.isEnabled,
                            onCheckedChange = { controller.togglePrayerEnabled(prayer, it) },
                        )
                    }

                    if (cfg.isEnabled) {
                        val preOptions = listOf(0, 5, 10, 15, 20, 30)
                        DropdownSettingRow(
                            label = if (isId) "Pengingat Sebelum Adzan" else "Pre-Adhan Reminder",
                            currentLabel = if (cfg.preReminderMinutes == 0) (if (isId) "Nonaktif" else "Off") else "${cfg.preReminderMinutes} min",
                            options = preOptions.map { m -> m to (if (m == 0) (if (isId) "Nonaktif" else "Off") else "$m min") },
                            onSelect = { controller.setPrayerPreReminder(prayer, it) },
                        )

                        val soundModes = listOf(
                            SharedAdhanSoundType.FULL_ADHAN,
                            SharedAdhanSoundType.BEEP_NOTIFICATION,
                            SharedAdhanSoundType.SILENT,
                        )
                        DropdownSettingRow(
                            label = if (isId) "Jenis Suara" else "Sound Mode",
                            currentLabel = DesktopStrings.soundTypeLabel(cfg.soundType, lang),
                            options = soundModes.map { it to DesktopStrings.soundTypeLabel(it, lang) },
                            onSelect = { controller.setPrayerSoundType(prayer, it) },
                        )

                        if (cfg.soundType == SharedAdhanSoundType.FULL_ADHAN || cfg.soundType == SharedAdhanSoundType.SHORT_TAKBEER) {
                            DropdownSettingRow(
                                label = if (isId) "Muadzin / Audio Bawaan" else "Bundled Voice",
                                currentLabel = DesktopStrings.voiceLabel(cfg.adhanVoice, lang),
                                options = SharedAdhanVoice.entries.map { it to DesktopStrings.voiceLabel(it, lang) },
                                onSelect = { controller.setPrayerAdhanVoice(prayer, it) },
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = cfg.customAudioPath?.let { "Custom: ${java.io.File(it).name}" }
                                        ?: (if (isId) "File audio lokal kustom (opsional)" else "Optional local MP3/WAV override"),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!cfg.customAudioPath.isNullOrBlank()) {
                                        TextButton(onClick = { controller.setPrayerCustomAudio(prayer, null) }) {
                                            Text(if (isId) "Reset" else "Clear")
                                        }
                                    }
                                    OutlinedButton(onClick = {
                                        pickLocalAudioFile()?.let { selectedPath ->
                                            controller.setPrayerCustomAudio(prayer, selectedPath)
                                        }
                                    }) {
                                        Icon(Icons.Rounded.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (isId) "Pilih File" else "Browse")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdhanAudioSection(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        ToggleRow(
            label = if (isId) "Bisukan Semua Suara Adzan" else "Mute All Adhan Audio",
            checked = state.preferences.audioMuted,
        ) {
            controller.toggleAudioMuted(it)
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        SectionHeading(
            title = if (isId) "Volume Pemutaran Adzan" else "Adhan Playback Volume",
            subtitle = "${state.preferences.audioVolumePercent}%",
        )
        Slider(
            value = state.preferences.audioVolumePercent.toFloat(),
            onValueChange = { controller.setAudioVolume(it.roundToInt()) },
            valueRange = 0f..100f,
        )
    }

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Uji Coba Suara Muadzin (Offline)" else "Preview Bundled Adhan Voices (Offline)",
            subtitle = if (isId) "Seluruh berkas MP3 tersimpan di dalam aplikasi" else "All recordings ship locally inside the application",
        )
        SharedAdhanVoice.entries.forEach { voice ->
            val playingThis = state.previewingVoice == voice
            Row(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(DesktopStrings.voiceLabel(voice, lang), style = MaterialTheme.typography.bodyLarge)
                OutlinedButton(onClick = { controller.previewAdhanVoice(voice) }) {
                    Icon(
                        imageVector = if (playingThis) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(if (playingThis) (if (isId) "Hentikan" else "Stop") else (if (isId) "Putar" else "Preview"))
                }
            }
        }
    }
}

@Composable
private fun CelestialAlertsSection(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val cel = state.preferences.alarmSettings.celestialAlerts

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Pengingat Fenomena Langit" else "Celestial Event Notifications",
            subtitle = if (isId) "Golden Hour, Blue Hour, Bulan Terbit/Terbenam, Purnama, dan Bulan Baru"
            else "Schedule desktop alerts from the offline astronomy engine",
        )
        DropdownSettingRow(
            label = if (isId) "Pemberitahuan Lebih Awal" else "Advance Notice",
            currentLabel = if (cel.minutesBefore == 0) (if (isId) "Tepat waktu" else "At event time") else "${cel.minutesBefore} min",
            options = listOf(0, 5, 10, 15, 30).map { m -> m to (if (m == 0) (if (isId) "Tepat waktu" else "At event time") else "$m min early") },
            onSelect = controller::setCelestialOffset,
        )
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        SharedCelestialAlertType.entries.forEach { type ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(DesktopStrings.celestialAlertLabel(type, lang), style = MaterialTheme.typography.bodyLarge)
                Switch(
                    checked = cel.isEnabled(type),
                    onCheckedChange = { controller.setCelestialAlert(type, it) },
                )
            }
        }
    }
}

@Composable
private fun WidgetsAndSystemSection(
    state: DesktopUiState,
    osName: String,
    controller: DesktopAppController,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = state.preferences.userSettings.selectedLocation?.timeZoneId ?: "UTC"

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Widget Mengambang & Baki Sistem ($osName)" else "Desktop Widgets & $osName Integration",
            subtitle = "Notifier: ${state.schedulerSnapshot.lastNotificationBackend.ifBlank { "Ready" }}",
        )

        ToggleRow(if (isId) "Tampilkan Widget Sholat" else "Show Prayer Widget", state.preferences.prayerWidget.visible) {
            controller.togglePrayerWidget(it)
        }
        ToggleRow(if (isId) "Mode Widget Sholat Ringkas" else "Compact Prayer Widget Mode", state.preferences.prayerWidget.compactMode) {
            controller.togglePrayerWidgetCompact()
        }
        ToggleRow(if (isId) "Selalu di Atas Jendela Lain" else "Prayer Widget Always on Top", state.preferences.prayerWidget.alwaysOnTop) {
            controller.togglePrayerWidgetAlwaysOnTop()
        }
        ToggleRow(if (isId) "Tampilkan Widget Fase Bulan" else "Show Moon Phase Widget", state.preferences.moonWidget.visible) {
            controller.toggleMoonWidget(it)
        }
        ToggleRow(if (isId) "Tampilkan Widget Matahari" else "Show Solar Widget", state.preferences.sunWidget.visible) {
            controller.toggleSunWidget(it)
        }
        DropdownSettingRow(
            label = if (isId) "Opasitas Widget" else "Widget Opacity",
            currentLabel = "${(state.preferences.prayerWidget.opacity * 100).roundToInt()}%",
            options = listOf(1.0f to "100%", 0.85f to "85%", 0.70f to "70%"),
            onSelect = { alpha ->
                controller.setWidgetOpacity("prayer", alpha)
                controller.setWidgetOpacity("moon", alpha)
                controller.setWidgetOpacity("sun", alpha)
            },
        )
        ToggleRow(if (isId) "Kunci Posisi Widget" else "Lock Floating Widget Positions", state.preferences.prayerWidget.locked) {
            controller.toggleWidgetLocked("prayer")
            controller.toggleWidgetLocked("moon")
            controller.toggleWidgetLocked("sun")
        }
        if (osName.contains("Ubuntu")) {
            Text(
                text = if (isId)
                    "Catatan Wayland/X11: Pada sesi Wayland GNOME ketat, penempatan koordinat jendela oleh aplikasi dibatasi kompositor; gunakan seret bilah judul atau klik kanan widget."
                else
                    "Wayland/X11 note: Strict Wayland compositors manage initial window placement automatically; drag the widget header or right-click to adjust.",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
        ToggleRow(if (isId) "Perkecil ke Tray saat Ditutup" else "Minimize to System Tray on Close", state.preferences.minimizeToTrayOnClose) {
            controller.setMinimizeToTray(it)
        }
        ToggleRow(if (isId) "Jalankan Otomatis saat Login" else "Launch Automatically at Login", state.preferences.launchAtLogin) {
            controller.setLaunchAtLogin(it)
        }

        DropdownSettingRow(
            label = if (isId) "Jendela Toleransi Notif Terlewat" else "Missed Event Audio Grace Window",
            currentLabel = "${state.preferences.missedGraceMinutes} min",
            options = listOf(1, 5, 15, 30).map { it to "$it min" },
            onSelect = controller::setMissedGraceMinutes,
        )

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = controller::sendTestNotification) {
                Text(if (isId) "Kirim Uji Notifikasi $osName" else "Send Test $osName Notification")
            }
            OutlinedButton(onClick = { controller.scheduler.reconcile("manual-check") }) {
                Text(if (isId) "Segarkan Jadwal" else "Reconcile Scheduler")
            }
        }
    }

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Antrean Pengingat Terjadwal" else "Next Scheduled Discrete Alerts",
            subtitle = if (isId) "Dijadwalkan tanpa polling per detik di latar belakang"
            else "Single next-wake timer (zero idle polling)",
        )
        state.schedulerSnapshot.upcomingEvents.take(8).forEach { ev ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(ev.title, style = MaterialTheme.typography.bodyMedium)
                Text(
                    "${UiFormatters.formatDateLong(ev.fireAtEpochMillis, tz, lang)} ${UiFormatters.formatClockHm(ev.fireAtEpochMillis, tz)}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }

    DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
        SectionHeading(
            title = if (isId) "Log Diagnostik & Riwayat Terlewat" else "Diagnostics & Missed Alert History",
            subtitle = if (isId) "Jalur & koordinat disamarkan secara lokal" else "Paths and coordinates are redacted locally",
        )
        if (state.preferences.missedHistory.isEmpty()) {
            Text(
                if (isId) "Tidak ada peringatan yang terlewat karena tidur/reboot." else "No alerts missed due to sleep or downtime.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            state.preferences.missedHistory.takeLast(5).reversed().forEach { missed ->
                Text(
                    "Missed: ${missed.title} (scheduled ${UiFormatters.formatClockHm(missed.scheduledAtMillis, tz)}, audio suppressed: ${missed.audioSuppressed})",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.secondary,
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        state.preferences.diagnostics.takeLast(8).reversed().forEach { entry ->
            Text(
                "[${UiFormatters.formatClockHms(entry.epochMillis, tz)}] ${entry.category}: ${entry.message}",
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ToggleRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun <T> DropdownSettingRow(
    label: String,
    currentLabel: String,
    options: List<Pair<T, String>>,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Box {
            OutlinedButton(onClick = { expanded = true }) {
                Text(currentLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                options.forEach { (value, text) ->
                    DropdownMenuItem(
                        text = { Text(text) },
                        onClick = {
                            expanded = false
                            onSelect(value)
                        },
                    )
                }
            }
        }
    }
}

@Composable
fun OfflineLocationDialog(
    language: AppLanguage,
    onDismiss: () -> Unit,
    onSelectCity: (com.adzannotif.shared.domain.SharedLocationInfo) -> Unit,
    onSaveCustom: (String, Double, Double, Double, String) -> Unit,
) {
    val isId = language == AppLanguage.INDONESIAN
    var query by remember { mutableStateOf("") }
    var showCustom by remember { mutableStateOf(false) }
    var customName by remember { mutableStateOf("") }
    var customLat by remember { mutableStateOf("-7.7956") }
    var customLon by remember { mutableStateOf("110.3695") }
    var customEl by remember { mutableStateOf("113") }
    var customTz by remember { mutableStateOf(ZoneId.systemDefault().id) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val filtered = remember(query) { OfflineCityCatalog.search(query) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.width(580.dp).height(560.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (isId) "Pilih Lokasi Offline" else "Select Offline Location",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = { showCustom = !showCustom }) {
                            Text(
                                if (showCustom) (if (isId) "Cari Kota" else "City Catalog")
                                else (if (isId) "Koordinat Manual" else "Manual Coordinates"),
                            )
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = "Close dialog")
                        }
                    }
                }

                if (!showCustom) {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        placeholder = { Text(if (isId) "Cari kota, negara, atau zona waktu..." else "Search 96 cities, country, or timezone...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )

                    LazyColumn(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        items(filtered, key = { it.id }) { city ->
                            Surface(
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                onClick = { onSelectCity(city) },
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text("${city.name}, ${city.country}", fontWeight = FontWeight.SemiBold)
                                        Text(
                                            "${UiFormatters.formatCoord(city.latitude, city.longitude)} • ${city.timeZoneId}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text("${city.elevation.toInt()}m", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        OutlinedTextField(
                            value = customName,
                            onValueChange = { customName = it; validationError = null },
                            label = { Text(if (isId) "Nama Kota / Tempat" else "City / Place Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = customLat,
                                onValueChange = { customLat = it; validationError = null },
                                label = { Text("Latitude (-90..90)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = customLon,
                                onValueChange = { customLon = it; validationError = null },
                                label = { Text("Longitude (-180..180)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = customEl,
                                onValueChange = { customEl = it },
                                label = { Text("Elevation (m)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = customTz,
                                onValueChange = { customTz = it; validationError = null },
                                label = { Text("IANA Timezone (e.g. Asia/Jakarta)") },
                                singleLine = true,
                                modifier = Modifier.weight(1.4f),
                            )
                        }
                        validationError?.let { err ->
                            Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                        }
                        Spacer(Modifier.height(6.dp))
                        Button(onClick = {
                            val lat = customLat.toDoubleOrNull()
                            val lon = customLon.toDoubleOrNull()
                            val el = customEl.toDoubleOrNull() ?: 0.0
                            when {
                                customName.isBlank() -> validationError = "Place name is required."
                                lat == null || lat !in -90.0..90.0 -> validationError = "Enter a valid latitude (-90 to 90)."
                                lon == null || lon !in -180.0..180.0 -> validationError = "Enter a valid longitude (-180 to 180)."
                                runCatching { kotlinx.datetime.TimeZone.of(customTz.trim()) }.isFailure -> validationError = "Invalid IANA timezone ID."
                                else -> onSaveCustom(customName.trim(), lat, lon, el, customTz.trim())
                            }
                        }) {
                            Text(if (isId) "Simpan Koordinat" else "Save Coordinates")
                        }
                    }
                }
            }
        }
    }
}

private fun pickLocalAudioFile(): String? {
    val dialog = FileDialog(null as Frame?, "Select Adhan Audio File", FileDialog.LOAD).apply {
        filenameFilter = FilenameFilter { _, name ->
            val lower = name.lowercase()
            lower.endsWith(".mp3") || lower.endsWith(".wav") || lower.endsWith(".ogg") || lower.endsWith(".flac") || lower.endsWith(".au") || lower.endsWith(".aiff")
        }
        isVisible = true
    }
    val dir = dialog.directory
    val file = dialog.file
    return if (dir != null && file != null) "$dir$file" else null
}
