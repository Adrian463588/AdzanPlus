package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.application.SettingsSectionTab
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedThemeMode
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock

@Composable
fun DesktopMainShell(
    state: DesktopUiState,
    os: DesktopOs,
    controller: DesktopAppController,
    clock: Clock = Clock.System,
    titleDragArea: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val isMac = os == DesktopOs.MACOS
    var showHelpDialog by remember { mutableStateOf(false) }

    // Visible-window ticker: only runs while main window is visible so background CPU stays idle.
    var nowMillis by remember(clock) { mutableStateOf(clock.now().toEpochMilliseconds()) }
    LaunchedEffect(state.isMainWindowVisible, clock) {
        if (!state.isMainWindowVisible) return@LaunchedEffect
        while (true) {
            nowMillis = clock.now().toEpochMilliseconds()
            delay(1_000L)
        }
    }

    AdzanDesktopTheme(themeMode = state.preferences.userSettings.themeMode) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            if (isMac) {
                titleDragArea {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .background(MaterialTheme.colorScheme.surface)
                            .padding(horizontal = 82.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = state.preferences.userSettings.selectedLocation?.let { "AdzanNotif — ${it.name}" } ?: "AdzanNotif",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            } else {
                DesktopTopMenuBar(
                    state = state,
                    os = os,
                    isId = isId,
                    controller = controller,
                    onOpenHelp = { showHelpDialog = true },
                )
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val expandedSidebar = maxWidth >= 1020.dp
                Row(modifier = Modifier.fillMaxSize()) {
                    if (expandedSidebar) {
                        ExpandedDesktopSidebar(
                            state = state,
                            os = os,
                            lang = lang,
                            controller = controller,
                        )
                    } else {
                        CompactDesktopRail(
                            activeTab = state.activeTab,
                            lang = lang,
                            onSelectTab = controller::selectTab,
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        DesktopUtilityHeader(
                            state = state,
                            nowMillis = nowMillis,
                            isId = isId,
                            lang = lang,
                            controller = controller,
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))

                        state.statusNotice?.let { notice ->
                            Surface(color = MaterialTheme.colorScheme.primaryContainer) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(notice, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                                    TextButton(onClick = controller::clearStatusNotice) {
                                        Text(if (isId) "Tutup" else "Dismiss")
                                    }
                                }
                            }
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            val hasLocation = state.preferences.userSettings.selectedLocation != null
                            if (!hasLocation && state.activeTab != DesktopTab.SETTINGS) {
                                NoLocationSelectedEmptyState(
                                    isId = isId,
                                    os = os,
                                    onChooseLocation = { controller.openLocationDialog(true) },
                                    onOpenSettings = { controller.selectTab(DesktopTab.SETTINGS) },
                                )
                            } else {
                                when (state.activeTab) {
                                    DesktopTab.TODAY -> TodayScreen(state, nowMillis, controller)
                                    DesktopTab.SCHEDULE -> MonthlyScheduleScreen(state, controller)
                                    DesktopTab.QIBLA -> QiblaScreen(state, controller)
                                    DesktopTab.OBSERVATORY -> ObservatoryScreen(state, nowMillis, controller)
                                    DesktopTab.HIJRI_CALENDAR -> HijriCalendarScreen(state, controller)
                                    DesktopTab.SETTINGS -> SettingsScreen(state, os, controller)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (state.isLocationDialogOpen) {
            LocationPickerDialog(
                currentLocation = state.preferences.userSettings.selectedLocation,
                language = lang,
                themeMode = state.preferences.userSettings.themeMode,
                os = os,
                geocoder = controller.geocoder,
                tileRepository = controller.tileRepository,
                onDetectGps = controller::detectCurrentLocation,
                onOpenOsLocationSettings = controller::openOsLocationSettings,
                onDismiss = { controller.openLocationDialog(false) },
                onSelectCity = controller::selectLocation,
                onSaveMapLocation = controller::saveMapLocation,
            )
        }

        if (showHelpDialog) {
            DesktopHelpDialog(
                isId = isId,
                os = os,
                onDismiss = { showHelpDialog = false },
            )
        }
    }
}

@Composable
private fun DesktopTopMenuBar(
    state: DesktopUiState,
    os: DesktopOs,
    isId: Boolean,
    controller: DesktopAppController,
    onOpenHelp: () -> Unit,
) {
    var openMenu by remember { mutableStateOf<String?>(null) }

    Surface(color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                MenuStripButton(
                    label = if (isId) "Jadwal" else "Prayer",
                    expanded = openMenu == "prayer",
                    onToggle = { openMenu = if (openMenu == "prayer") null else "prayer" },
                    onDismiss = { openMenu = null },
                ) {
                    DropdownMenuItem(
                        text = { Text("${DesktopStrings.navTitle(DesktopTab.TODAY, state.preferences.userSettings.language)}  (Ctrl+1)") },
                        onClick = { openMenu = null; controller.selectTab(DesktopTab.TODAY) },
                    )
                    DropdownMenuItem(
                        text = { Text("${DesktopStrings.navTitle(DesktopTab.SCHEDULE, state.preferences.userSettings.language)}  (Ctrl+2)") },
                        onClick = { openMenu = null; controller.selectTab(DesktopTab.SCHEDULE) },
                    )
                    DropdownMenuItem(
                        text = { Text("${DesktopStrings.navTitle(DesktopTab.QIBLA, state.preferences.userSettings.language)}  (Ctrl+3)") },
                        onClick = { openMenu = null; controller.selectTab(DesktopTab.QIBLA) },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text(if (isId) "Pilih Peta / Lokasi..." else "Choose Location / Map...") },
                        onClick = { openMenu = null; controller.openLocationDialog(true) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Perkecil ke Tray  (Ctrl+W)" else "Hide to Tray  (Ctrl+W)") },
                        onClick = { openMenu = null; controller.setMainWindowVisible(false) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Keluar  (Ctrl+Q)" else "Quit AdzanNotif  (Ctrl+Q)") },
                        onClick = { openMenu = null; controller.quitApplication() },
                    )
                }

                MenuStripButton(
                    label = if (isId) "Observatorium" else "Observatory",
                    expanded = openMenu == "observatory",
                    onToggle = { openMenu = if (openMenu == "observatory") null else "observatory" },
                    onDismiss = { openMenu = null },
                ) {
                    DropdownMenuItem(
                        text = { Text("${if (isId) "Ringkasan Langit" else "Sky Overview"}  (Ctrl+4)") },
                        onClick = { openMenu = null; controller.selectObservatorySubTab(ObservatorySubTab.OVERVIEW) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Matahari & Senja" else "Sun & Twilight Arc") },
                        onClick = { openMenu = null; controller.selectObservatorySubTab(ObservatorySubTab.SUN_DETAIL) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Fase Bulan & Siklus" else "Moon & 30-Day Cycle") },
                        onClick = { openMenu = null; controller.selectObservatorySubTab(ObservatorySubTab.MOON_DETAIL) },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Peta Bintang (500)" else "2D Polar Star Map") },
                        onClick = { openMenu = null; controller.selectObservatorySubTab(ObservatorySubTab.STAR_MAP) },
                    )
                    DropdownMenuItem(
                        text = { Text("${if (isId) "Kalender Hijriah" else "Hijri Calendar"}  (Ctrl+5)") },
                        onClick = { openMenu = null; controller.selectTab(DesktopTab.HIJRI_CALENDAR) },
                    )
                }

                MenuStripButton(
                    label = "Widgets",
                    expanded = openMenu == "widgets",
                    onToggle = { openMenu = if (openMenu == "widgets") null else "widgets" },
                    onDismiss = { openMenu = null },
                ) {
                    val pOn = state.preferences.prayerWidget.visible
                    val cOn = state.preferences.prayerWidget.compactMode
                    val mOn = state.preferences.moonWidget.visible
                    val sOn = state.preferences.sunWidget.visible
                    DropdownMenuItem(
                        text = { Text((if (pOn) "✓ " else "") + (if (isId) "Widget Jadwal Sholat" else "Prayer Schedule Widget")) },
                        onClick = { openMenu = null; controller.togglePrayerWidget() },
                    )
                    DropdownMenuItem(
                        text = { Text((if (cOn) "✓ " else "") + (if (isId) "Mode Widget Ringkas" else "Compact Prayer Mode")) },
                        onClick = { openMenu = null; controller.togglePrayerWidgetCompact() },
                    )
                    DropdownMenuItem(
                        text = { Text((if (mOn) "✓ " else "") + (if (isId) "Widget Fase Bulan" else "Moon Phase Widget")) },
                        onClick = { openMenu = null; controller.toggleMoonWidget() },
                    )
                    DropdownMenuItem(
                        text = { Text((if (sOn) "✓ " else "") + (if (isId) "Widget Matahari" else "Solar Tracker Widget")) },
                        onClick = { openMenu = null; controller.toggleSunWidget() },
                    )
                }

                MenuStripButton(
                    label = "Audio",
                    expanded = openMenu == "audio",
                    onToggle = { openMenu = if (openMenu == "audio") null else "audio" },
                    onDismiss = { openMenu = null },
                ) {
                    val muted = state.preferences.audioMuted
                    DropdownMenuItem(
                        text = { Text(if (muted) (if (isId) "Aktifkan Suara Adzan" else "Unmute Adhan Audio") else (if (isId) "Bisukan Suara Adzan" else "Mute Adhan Audio")) },
                        onClick = { openMenu = null; controller.toggleAudioMuted() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Hentikan Suara Aktif  (Esc)" else "Stop Active Audio  (Esc)") },
                        onClick = { openMenu = null; controller.stopActiveAdhan() },
                    )
                    DropdownMenuItem(
                        text = { Text(if (isId) "Kirim Uji Notifikasi" else "Send Test Notification") },
                        onClick = { openMenu = null; controller.sendTestNotification() },
                    )
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("${if (isId) "Pengaturan Audio & Pengingat" else "Audio & Alert Settings"}  (Ctrl+,)") },
                        onClick = {
                            openMenu = null
                            controller.selectTab(DesktopTab.SETTINGS)
                            controller.selectSettingsTab(SettingsSectionTab.ADHAN_AUDIO)
                        },
                    )
                }

                MenuStripButton(
                    label = if (isId) "Bantuan" else "Help",
                    expanded = openMenu == "help",
                    onToggle = { openMenu = if (openMenu == "help") null else "help" },
                    onDismiss = { openMenu = null },
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isId) "Pintasan Keyboard & Tentang" else "Keyboard Shortcuts & About") },
                        onClick = { openMenu = null; onOpenHelp() },
                    )
                }
            }

            val osTag = when (os) {
                DesktopOs.LINUX -> "Ubuntu"
                DesktopOs.WINDOWS -> "Windows"
                DesktopOs.MACOS -> "macOS"
            }
            Text(
                text = if (isId) "$osTag • Lokal • Ctrl+, Pengaturan" else "$osTag • Local Engine • Ctrl+, Settings",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun MenuStripButton(
    label: String,
    expanded: Boolean,
    onToggle: () -> Unit,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit,
) {
    Box {
        TextButton(
            onClick = onToggle,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
            content()
        }
    }
}

@Composable
private fun ExpandedDesktopSidebar(
    state: DesktopUiState,
    os: DesktopOs,
    lang: AppLanguage,
    controller: DesktopAppController,
) {
    val isId = lang == AppLanguage.INDONESIAN
    val osSubtitle = when (os) {
        DesktopOs.LINUX -> if (isId) "Ubuntu Desktop • Mesin Lokal" else "Ubuntu Desktop • Local Engine"
        DesktopOs.WINDOWS -> if (isId) "Windows Desktop • Mesin Lokal" else "Windows Desktop • Local Engine"
        DesktopOs.MACOS -> if (isId) "macOS Desktop • Mesin Lokal" else "macOS Desktop • Local Engine"
    }
    val cmd = if (os == DesktopOs.MACOS) "⌘" else "Ctrl+"
    val navItems = listOf(
        Triple(DesktopTab.TODAY, Icons.Rounded.Home, "${cmd}1"),
        Triple(DesktopTab.SCHEDULE, Icons.Rounded.TableChart, "${cmd}2"),
        Triple(DesktopTab.QIBLA, Icons.Rounded.Explore, "${cmd}3"),
        Triple(DesktopTab.OBSERVATORY, Icons.Rounded.NightsStay, "${cmd}4"),
        Triple(DesktopTab.HIJRI_CALENDAR, Icons.Rounded.CalendarMonth, "${cmd}5"),
        Triple(DesktopTab.SETTINGS, Icons.Rounded.Settings, "${cmd}6"),
    )

    Surface(
        modifier = Modifier.width(236.dp).fillMaxHeight(),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(16.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Column(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = "AdzanNotif",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = osSubtitle,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    navItems.forEach { (tab, icon, shortcut) ->
                        val active = state.activeTab == tab
                        val title = DesktopStrings.navTitle(tab, lang)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp),
                            color = if (active) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                            onClick = { controller.selectTab(tab) },
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        icon,
                                        contentDescription = title,
                                        modifier = Modifier.size(18.dp),
                                        tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = shortcut,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                                )
                            }
                        }
                    }
                }
            }

            // Bottom Location & Alert Status Card
            val loc = state.preferences.userSettings.selectedLocation
            val paused = state.preferences.alarmSettings.alertsPaused
            val muted = state.preferences.audioMuted
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                onClick = { controller.openLocationDialog(true) },
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = loc?.let { "${it.name}, ${it.country}" } ?: (if (isId) "Lokasi belum dipilih" else "No city selected"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = DesktopStrings.methodLabel(state.preferences.userSettings.calculationMethod, lang),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = when {
                            paused -> MaterialTheme.colorScheme.secondaryContainer
                            muted -> MaterialTheme.colorScheme.surfaceVariant
                            else -> MaterialTheme.colorScheme.primary
                        },
                    ) {
                        Text(
                            text = when {
                                paused -> if (isId) "Notif Dijeda" else "Alerts Paused"
                                muted -> if (isId) "Audio Dibisukan" else "Audio Muted"
                                else -> if (isId) "Notif Aktif" else "Alerts Active"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = when {
                                paused -> MaterialTheme.colorScheme.onSecondaryContainer
                                muted -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> MaterialTheme.colorScheme.onPrimary
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactDesktopRail(
    activeTab: DesktopTab,
    lang: AppLanguage,
    onSelectTab: (DesktopTab) -> Unit,
) {
    NavigationRail(
        modifier = Modifier.fillMaxHeight().width(80.dp),
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Spacer(Modifier.height(12.dp))
        val navItems = listOf(
            Triple(DesktopTab.TODAY, Icons.Rounded.Home, DesktopStrings.navTitle(DesktopTab.TODAY, lang)),
            Triple(DesktopTab.SCHEDULE, Icons.Rounded.TableChart, DesktopStrings.navTitle(DesktopTab.SCHEDULE, lang)),
            Triple(DesktopTab.QIBLA, Icons.Rounded.Explore, DesktopStrings.navTitle(DesktopTab.QIBLA, lang)),
            Triple(DesktopTab.OBSERVATORY, Icons.Rounded.NightsStay, DesktopStrings.navTitle(DesktopTab.OBSERVATORY, lang)),
            Triple(DesktopTab.HIJRI_CALENDAR, Icons.Rounded.CalendarMonth, DesktopStrings.navTitle(DesktopTab.HIJRI_CALENDAR, lang)),
            Triple(DesktopTab.SETTINGS, Icons.Rounded.Settings, DesktopStrings.navTitle(DesktopTab.SETTINGS, lang)),
        )
        navItems.forEach { (tab, icon, label) ->
            NavigationRailItem(
                selected = activeTab == tab,
                onClick = { onSelectTab(tab) },
                icon = { Icon(icon, contentDescription = label) },
                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            )
        }
    }
}

@Composable
private fun DesktopUtilityHeader(
    state: DesktopUiState,
    nowMillis: Long,
    isId: Boolean,
    lang: AppLanguage,
    controller: DesktopAppController,
) {
    Surface(color = MaterialTheme.colorScheme.surface) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = DesktopStrings.navTitle(state.activeTab, lang),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                    onClick = { controller.openLocationDialog(true) },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = state.preferences.userSettings.selectedLocation?.name
                                ?: (if (isId) "Pilih Lokasi" else "Select Location"),
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 260.dp),
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                val active = state.schedulerSnapshot.activeAlert
                if (active != null && active.isPlayingAudio) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text(active.title, style = MaterialTheme.typography.labelLarge)
                            TextButton(onClick = { controller.snoozeActiveAdhan(10) }) {
                                Icon(Icons.Rounded.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isId) "Tunda 10m" else "Snooze 10m")
                            }
                            Button(
                                onClick = controller::stopActiveAdhan,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(if (isId) "Matikan" else "Stop")
                            }
                        }
                    }
                }

                QuickChip(
                    label = if (isId) "Widget Sholat" else "Prayer Widget",
                    icon = Icons.Rounded.Widgets,
                    active = state.preferences.prayerWidget.visible,
                    onClick = { controller.togglePrayerWidget() },
                )
                QuickChip(
                    label = if (state.preferences.audioMuted) (if (isId) "Bisukan" else "Muted") else "Audio",
                    icon = if (state.preferences.audioMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                    active = !state.preferences.audioMuted,
                    onClick = { controller.toggleAudioMuted() },
                )
                QuickChip(
                    label = if (lang == AppLanguage.INDONESIAN) "ID" else "EN",
                    icon = null,
                    active = false,
                    onClick = {
                        controller.setLanguage(if (lang == AppLanguage.INDONESIAN) AppLanguage.ENGLISH else AppLanguage.INDONESIAN)
                    },
                )
                val themeMode = state.preferences.userSettings.themeMode
                QuickChip(
                    label = DesktopStrings.themeLabel(themeMode, lang),
                    icon = when (themeMode) {
                        SharedThemeMode.LIGHT -> Icons.Rounded.LightMode
                        SharedThemeMode.DARK -> Icons.Rounded.DarkMode
                        SharedThemeMode.SYSTEM -> Icons.Rounded.WbSunny
                    },
                    active = false,
                    onClick = {
                        val next = when (themeMode) {
                            SharedThemeMode.SYSTEM -> SharedThemeMode.LIGHT
                            SharedThemeMode.LIGHT -> SharedThemeMode.DARK
                            SharedThemeMode.DARK -> SharedThemeMode.SYSTEM
                        }
                        controller.setThemeMode(next)
                    },
                )

                val tz = state.preferences.userSettings.selectedLocation?.timeZoneId
                if (tz != null) {
                    Text(
                        text = UiFormatters.formatClockHms(nowMillis, tz),
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = FontFamily.Monospace),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickChip(
    label: String,
    icon: ImageVector?,
    active: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = if (active) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        border = BorderStroke(
            1.dp,
            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f),
        ),
        onClick = onClick,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (icon != null) {
                Icon(
                    icon,
                    contentDescription = label,
                    modifier = Modifier.size(15.dp),
                    tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
private fun DesktopHelpDialog(
    isId: Boolean,
    os: DesktopOs,
    onDismiss: () -> Unit,
) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.width(500.dp),
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        if (isId) "Pintasan & Informasi Aplikasi" else "Keyboard Shortcuts & About",
                        style = MaterialTheme.typography.titleLarge,
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close")
                    }
                }
                Text(
                    if (isId)
                        "AdzanNotif Desktop menghitung seluruh jadwal sholat, kiblat, kalender Hijriah, matahari, bulan, dan peta 500 bintang secara offline di perangkat Anda."
                    else
                        "AdzanNotif Desktop computes all prayer times, Qibla bearings, Umm al-Qura Hijri dates, Sun/Moon ephemeris, and 500-star charts locally without network access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                val cmd = if (os == DesktopOs.MACOS) "⌘" else "Ctrl+"
                val hideDesc = if (os == DesktopOs.MACOS) {
                    if (isId) "Perkecil ke Menu Bar" else "Close window to Menu Bar"
                } else {
                    if (isId) "Perkecil ke baki sistem" else "Hide main window to system tray"
                }
                val shortcuts = buildList {
                    add("${cmd}1 .. ${cmd}6" to (if (isId) "Pindah tab navigasi utama" else "Switch main navigation tabs"))
                    add("${cmd}," to (if (isId) "Buka Pengaturan" else "Open Settings"))
                    if (os == DesktopOs.MACOS) {
                        add("⌘M" to (if (isId) "Perkecil jendela" else "Minimize window"))
                    }
                    add("${cmd}W" to hideDesc)
                    add("${cmd}Q" to (if (isId) "Keluar dari aplikasi" else "Quit AdzanNotif"))
                    add("Esc" to (if (isId) "Tutup dialog atau hentikan audio" else "Close dialog or stop active audio"))
                }
                shortcuts.forEach { (key, desc) ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(key, style = MaterialTheme.typography.labelLarge.copy(fontFamily = FontFamily.Monospace), color = MaterialTheme.colorScheme.primary)
                        Text(desc, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (os == DesktopOs.LINUX) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Text(
                        if (isId)
                            "Catatan Ubuntu: Pengaturan tersimpan di ~/.config/adzannotif/config.json dan notifikasi dikirim melalui D-Bus org.freedesktop.Notifications."
                        else
                            "Ubuntu integration: Preferences live in ~/.config/adzannotif/config.json and alerts dispatch via D-Bus org.freedesktop.Notifications.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (os == DesktopOs.MACOS) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Text(
                        if (isId)
                            "Catatan macOS: Pengaturan tersimpan di ~/Library/Application Support/AdzanNotif/config.json, cache di ~/Library/Caches/AdzanNotif/, dan pengingat terhubung ke Notification Center."
                        else
                            "macOS integration: Preferences live in ~/Library/Application Support/AdzanNotif/config.json, caches in ~/Library/Caches/AdzanNotif/, and alerts use macOS Notification Center.",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(onClick = onDismiss) {
                        Text(if (isId) "Tutup" else "Close")
                    }
                }
            }
        }
    }
}

@Composable
private fun NoLocationSelectedEmptyState(
    isId: Boolean,
    os: DesktopOs,
    onChooseLocation: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val osName = when (os) {
        DesktopOs.LINUX -> "Ubuntu"
        DesktopOs.MACOS -> "macOS"
        DesktopOs.WINDOWS -> "Windows"
    }
    val cityCount = com.adzannotif.shared.domain.OfflineCityCatalog.allCities.size
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        DesktopSurfaceCard(modifier = Modifier.width(520.dp)) {
            Text(
                if (isId) "Pilih Lokasi Anda" else "Choose Your Location",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (isId)
                    "Pilih titik di peta, gunakan lokasi $osName, atau pilih dari $cityCount kota offline. Seluruh jadwal sholat, kiblat, dan astronomi dihitung lokal di perangkat Anda."
                else
                    "Pick your neighborhood on the map, use $osName location, or choose from $cityCount offline cities. Prayer times, Qibla, and sky charts run locally on your machine.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onChooseLocation) {
                    Text(if (isId) "Buka Peta & Pilih Lokasi" else "Open Map & Location Picker")
                }
                OutlinedButton(onClick = onOpenSettings) {
                    Text(if (isId) "Buka Pengaturan" else "Open Settings")
                }
            }
        }
    }
}
