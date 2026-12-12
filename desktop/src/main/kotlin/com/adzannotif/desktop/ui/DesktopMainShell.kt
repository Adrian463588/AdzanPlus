package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Snooze
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopTab
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.shared.domain.AppLanguage
import kotlinx.coroutines.delay
import kotlinx.datetime.Clock

@Composable
fun DesktopMainShell(
    state: DesktopUiState,
    os: DesktopOs,
    controller: DesktopAppController,
    clock: Clock = Clock.System,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN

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
        Row(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight().width(88.dp),
                containerColor = MaterialTheme.colorScheme.surface,
            ) {
                Spacer(Modifier.height(14.dp))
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
                        selected = state.activeTab == tab,
                        onClick = { controller.selectTab(tab) },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    )
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                // Top desktop utility bar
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
                                text = "AdzanNotif",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                                onClick = { controller.openLocationDialog(true) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = state.preferences.userSettings.selectedLocation?.name
                                            ?: (if (isId) "Pilih Lokasi" else "Select Location"),
                                        style = MaterialTheme.typography.labelLarge,
                                    )
                                }
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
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

                            val tz = state.preferences.userSettings.selectedLocation?.timeZoneId
                            if (tz != null) {
                                Text(
                                    text = UiFormatters.formatClockHms(nowMillis, tz),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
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

        if (state.isLocationDialogOpen) {
            OfflineLocationDialog(
                language = lang,
                onDismiss = { controller.openLocationDialog(false) },
                onSelectCity = controller::selectLocation,
                onSaveCustom = controller::saveCustomCoordinates,
            )
        }
    }
}

@Composable
private fun NoLocationSelectedEmptyState(
    isId: Boolean,
    onChooseLocation: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        DesktopSurfaceCard(modifier = Modifier.width(520.dp)) {
            Text(
                if (isId) "Lokasi Sholat Belum Dipilih" else "Choose an Offline City or Coordinates",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                if (isId)
                    "AdzanNotif menghitung seluruh jadwal sholat, arah kiblat, dan data astronomi langsung di perangkat Anda tanpa internet."
                else
                    "AdzanNotif computes prayer times, Qibla bearing, and celestial charts locally on your machine with no network connection required.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onChooseLocation) {
                    Text(if (isId) "Pilih dari 96 Kota" else "Browse 96 Offline Cities")
                }
                OutlinedButton(onClick = onOpenSettings) {
                    Text(if (isId) "Buka Pengaturan" else "Open Settings")
                }
            }
        }
    }
}
