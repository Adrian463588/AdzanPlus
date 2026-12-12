@file:OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)

package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.window.WindowDraggableArea
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.UnfoldLess
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ApplicationScope
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowScope
import androidx.compose.ui.window.rememberWindowState
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.desktop.data.WidgetGeometry
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.desktop.platform.macos.MacOsWindowIntegrator
import com.adzannotif.shared.domain.AppLanguage
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlin.math.roundToInt

/**
 * Floating draggable desktop widgets (Prayer, Moon, Sun) with multi-monitor geometry persistence,
 * right-click context menus, opacity, lock, and Wayland-safe positioning.
 */
@Composable
fun ApplicationScope.FloatingDesktopWidgetsHost(
    state: DesktopUiState,
    controller: DesktopAppController,
    onOpenMainWindow: () -> Unit,
) {
    val prefs = state.preferences
    val anyVisible = prefs.prayerWidget.visible || prefs.moonWidget.visible || prefs.sunWidget.visible
    var widgetNowMillis by remember { mutableStateOf(System.currentTimeMillis()) }

    LaunchedEffect(anyVisible) {
        if (!anyVisible) return@LaunchedEffect
        while (true) {
            widgetNowMillis = System.currentTimeMillis()
            delay(1_000L)
        }
    }

    if (prefs.prayerWidget.visible) {
        val activePlaying = state.schedulerSnapshot.activeAlert?.isPlayingAudio == true
        val baseH = if (prefs.prayerWidget.compactMode) 160 else 448
        FloatingWidgetWindow(
            title = "AdzanNotif — Prayer Widget",
            geometry = prefs.prayerWidget,
            width = if (prefs.prayerWidget.compactMode) 324.dp else 360.dp,
            height = (baseH + if (activePlaying) 44 else 0).dp,
            onGeometryChanged = { controller.updateWidgetGeometry("prayer", it) },
            onClose = { controller.togglePrayerWidget(false) },
        ) {
            AdzanDesktopTheme(state.preferences.userSettings.themeMode) {
                PrayerWidgetCard(
                    state = state,
                    nowMillis = widgetNowMillis,
                    onToggleCompact = controller::togglePrayerWidgetCompact,
                    onToggleAlwaysOnTop = { controller.toggleWidgetAlwaysOnTop("prayer") },
                    onToggleLocked = { controller.toggleWidgetLocked("prayer") },
                    onSetOpacity = { controller.setWidgetOpacity("prayer", it) },
                    onStopAdhan = controller::stopActiveAdhan,
                    onSnoozeAdhan = { controller.snoozeActiveAdhan(10) },
                    onOpenMain = onOpenMainWindow,
                    onClose = { controller.togglePrayerWidget(false) },
                    dragArea = { header ->
                        if (prefs.prayerWidget.locked) header() else WindowDraggableArea { header() }
                    },
                )
            }
        }
    }

    if (prefs.moonWidget.visible) {
        FloatingWidgetWindow(
            title = "AdzanNotif — Moon Phase",
            geometry = prefs.moonWidget,
            width = 290.dp,
            height = 188.dp,
            onGeometryChanged = { controller.updateWidgetGeometry("moon", it) },
            onClose = { controller.toggleMoonWidget(false) },
        ) {
            AdzanDesktopTheme(state.preferences.userSettings.themeMode) {
                MoonWidgetCard(
                    state = state,
                    nowMillis = widgetNowMillis,
                    onToggleAlwaysOnTop = { controller.toggleWidgetAlwaysOnTop("moon") },
                    onToggleLocked = { controller.toggleWidgetLocked("moon") },
                    onSetOpacity = { controller.setWidgetOpacity("moon", it) },
                    onOpenMoonDetail = {
                        controller.selectObservatorySubTab(ObservatorySubTab.MOON_DETAIL)
                        onOpenMainWindow()
                    },
                    onClose = { controller.toggleMoonWidget(false) },
                    dragArea = { header ->
                        if (prefs.moonWidget.locked) header() else WindowDraggableArea { header() }
                    },
                )
            }
        }
    }

    if (prefs.sunWidget.visible) {
        FloatingWidgetWindow(
            title = "AdzanNotif — Solar Tracker",
            geometry = prefs.sunWidget,
            width = 290.dp,
            height = 188.dp,
            onGeometryChanged = { controller.updateWidgetGeometry("sun", it) },
            onClose = { controller.toggleSunWidget(false) },
        ) {
            AdzanDesktopTheme(state.preferences.userSettings.themeMode) {
                SunWidgetCard(
                    state = state,
                    nowMillis = widgetNowMillis,
                    onToggleAlwaysOnTop = { controller.toggleWidgetAlwaysOnTop("sun") },
                    onToggleLocked = { controller.toggleWidgetLocked("sun") },
                    onSetOpacity = { controller.setWidgetOpacity("sun", it) },
                    onOpenSunDetail = {
                        controller.selectObservatorySubTab(ObservatorySubTab.SUN_DETAIL)
                        onOpenMainWindow()
                    },
                    onClose = { controller.toggleSunWidget(false) },
                    dragArea = { header ->
                        if (prefs.sunWidget.locked) header() else WindowDraggableArea { header() }
                    },
                )
            }
        }
    }
}

@Composable
private fun FloatingWidgetWindow(
    title: String,
    geometry: WidgetGeometry,
    width: Dp,
    height: Dp,
    onGeometryChanged: (WidgetGeometry) -> Unit,
    onClose: () -> Unit,
    content: @Composable WindowScope.() -> Unit,
) {
    val windowState = rememberWindowState(
        position = WindowPosition(geometry.x.dp, geometry.y.dp),
        size = DpSize(width, height),
    )

    LaunchedEffect(width, height) {
        windowState.size = DpSize(width, height)
    }

    LaunchedEffect(windowState, geometry.locked) {
        snapshotFlow { windowState.position }
            .drop(1)
            .distinctUntilChanged()
            .collect { pos ->
                if (!geometry.locked && pos is WindowPosition.Absolute) {
                    onGeometryChanged(
                        geometry.copy(
                            x = pos.x.value.roundToInt(),
                            y = pos.y.value.roundToInt(),
                            width = width.value.roundToInt(),
                            height = height.value.roundToInt(),
                        ),
                    )
                }
            }
    }

    Window(
        onCloseRequest = onClose,
        state = windowState,
        title = title,
        undecorated = true,
        transparent = true,
        resizable = false,
        alwaysOnTop = geometry.alwaysOnTop,
        focusable = false,
    ) {
        LaunchedEffect(window, geometry.alwaysOnTop) {
            if (DesktopOs.detect() == DesktopOs.MACOS) {
                MacOsWindowIntegrator.configureWidgetWindow(window, geometry.alwaysOnTop)
            }
        }
        content()
    }
}

@Composable
fun PrayerWidgetCard(
    state: DesktopUiState,
    nowMillis: Long,
    onToggleCompact: () -> Unit,
    onOpenMain: () -> Unit,
    onClose: () -> Unit,
    onToggleAlwaysOnTop: () -> Unit = {},
    onToggleLocked: () -> Unit = {},
    onSetOpacity: (Float) -> Unit = {},
    onStopAdhan: () -> Unit = {},
    onSnoozeAdhan: () -> Unit = {},
    dragArea: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
) {
    val loc = state.preferences.userSettings.selectedLocation
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = loc?.timeZoneId ?: "UTC"
    val geom = state.preferences.prayerWidget
    val nextPrayerName = state.nextPrayer?.let { DesktopStrings.prayerName(it, lang) } ?: "--"
    val nextTime = UiFormatters.formatInstantHm(state.nextPrayerInstant, tz)
    val remainingSeconds = ((state.nextPrayerInstant?.toEpochMilliseconds() ?: nowMillis) - nowMillis)
        .div(1000L)
        .coerceAtLeast(0L)
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(geom.opacity)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                            menuExpanded = true
                        }
                    }
                }
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            shadowElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                dragArea {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(DesktopColors.LightPrimary)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier.weight(1f).padding(end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            if (geom.locked) {
                                Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = Color.White, modifier = Modifier.size(13.dp))
                            }
                            Text(
                                text = loc?.name ?: "AdzanNotif",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Row {
                            IconButton(onClick = onToggleCompact, modifier = Modifier.size(24.dp)) {
                                Icon(
                                    if (geom.compactMode) Icons.Rounded.UnfoldMore else Icons.Rounded.UnfoldLess,
                                    contentDescription = "Toggle size",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Widget options", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = onOpenMain, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open app", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                            IconButton(onClick = onClose, modifier = Modifier.size(24.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hide widget", tint = Color.White, modifier = Modifier.size(16.dp))
                            }
                        }
                    }
                }

                if (state.schedulerSnapshot.activeAlert?.isPlayingAudio == true) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.secondaryContainer)
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(onClick = onSnoozeAdhan) {
                            Text(if (isId) "Tunda 10m" else "Snooze 10m", style = MaterialTheme.typography.labelLarge)
                        }
                        Button(
                            onClick = onStopAdhan,
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        ) {
                            Icon(Icons.Rounded.Stop, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (isId) "Matikan Adzan" else "Stop Adhan", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize().padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                nextPrayerName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                "${if (isId) "Pukul" else "At"} $nextTime",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Text(
                            text = DesktopStrings.formatCountdown(remainingSeconds),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace),
                            fontWeight = FontWeight.Bold,
                        )
                    }

                    if (!geom.compactMode && state.todaySchedule != null) {
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))
                        val rows = listOf(Prayer.IMSAK, Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA)
                        rows.forEach { p ->
                            val isNext = state.nextPrayer == p
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (isNext) MaterialTheme.colorScheme.primaryContainer else Color.Transparent, RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    DesktopStrings.prayerName(p, lang),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Normal,
                                )
                                Text(
                                    UiFormatters.formatInstantHm(state.todaySchedule.getInstantForPrayer(p), tz),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = if (isNext) FontWeight.Bold else FontWeight.Medium,
                                )
                            }
                        }
                        state.hijriToday?.let { hijri ->
                            Text(
                                text = "${hijri.day} ${hijri.monthName} ${hijri.year} AH",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        WidgetContextMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            isId = isId,
            showCompactOption = true,
            compactMode = geom.compactMode,
            alwaysOnTop = geom.alwaysOnTop,
            locked = geom.locked,
            onToggleCompact = onToggleCompact,
            onToggleAlwaysOnTop = onToggleAlwaysOnTop,
            onToggleLocked = onToggleLocked,
            onSetOpacity = onSetOpacity,
            onOpenMain = onOpenMain,
            onHide = onClose,
        )
    }
}

@Composable
fun MoonWidgetCard(
    state: DesktopUiState,
    onOpenMoonDetail: () -> Unit,
    onClose: () -> Unit,
    nowMillis: Long = System.currentTimeMillis(),
    onToggleAlwaysOnTop: () -> Unit = {},
    onToggleLocked: () -> Unit = {},
    onSetOpacity: (Float) -> Unit = {},
    dragArea: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = state.preferences.userSettings.selectedLocation?.timeZoneId ?: "UTC"
    val geom = state.preferences.moonWidget
    val moon = state.moonInfo
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(geom.opacity)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                            menuExpanded = true
                        }
                    }
                }
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.AstroBackgroundMid,
            border = BorderStroke(1.dp, DesktopColors.AstroBorder),
            shadowElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                dragArea {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (isId) "Fase Bulan" else "Moon Phase",
                            style = MaterialTheme.typography.labelLarge,
                            color = DesktopColors.AstroMuted,
                        )
                        Row {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Moon widget options", tint = DesktopColors.AstroMuted, modifier = Modifier.size(14.dp))
                            }
                            IconButton(onClick = onOpenMoonDetail, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open Moon Detail", tint = DesktopColors.AstroStarWhite, modifier = Modifier.size(14.dp))
                            }
                            IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hide Moon Widget", tint = DesktopColors.AstroMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                if (moon != null) {
                    val riseMillis = moon.nextRiseMillis ?: moon.riseMillis
                    val riseCountdownSecs = riseMillis?.let { ((it - nowMillis) / 1000L).coerceAtLeast(0L) }
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MoonPhaseCanvas(
                            phaseOrdinal = moon.phaseOrdinal,
                            illuminationFraction = moon.illuminationPercent / 100.0,
                            modifier = Modifier.size(64.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                DesktopStrings.moonPhaseLabel(moon.phaseName, lang),
                                style = MaterialTheme.typography.titleMedium,
                                color = DesktopColors.AstroMoonGold,
                            )
                            Text(
                                "${moon.illuminationPercent.roundToInt()}% lit • ${"%,.0f".format(moon.distanceKm)} km",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DesktopColors.AstroStarWhite,
                            )
                            Text(
                                "Rise ${UiFormatters.formatClockHm(riseMillis, tz)}" +
                                    (riseCountdownSecs?.let { " • In ${DesktopStrings.formatShortDuration(it, lang)}" } ?: ""),
                                style = MaterialTheme.typography.labelMedium,
                                color = DesktopColors.AstroMoonGold,
                            )
                        }
                    }
                }
            }
        }

        WidgetContextMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            isId = isId,
            showCompactOption = false,
            compactMode = false,
            alwaysOnTop = geom.alwaysOnTop,
            locked = geom.locked,
            onToggleCompact = {},
            onToggleAlwaysOnTop = onToggleAlwaysOnTop,
            onToggleLocked = onToggleLocked,
            onSetOpacity = onSetOpacity,
            onOpenMain = onOpenMoonDetail,
            onHide = onClose,
        )
    }
}

@Composable
fun SunWidgetCard(
    state: DesktopUiState,
    nowMillis: Long,
    onOpenSunDetail: () -> Unit,
    onClose: () -> Unit,
    onToggleAlwaysOnTop: () -> Unit = {},
    onToggleLocked: () -> Unit = {},
    onSetOpacity: (Float) -> Unit = {},
    dragArea: @Composable (@Composable () -> Unit) -> Unit = { content -> content() },
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = state.preferences.userSettings.selectedLocation?.timeZoneId ?: "UTC"
    val geom = state.preferences.sunWidget
    val sun = state.sunInfo
    var menuExpanded by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .alpha(geom.opacity)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val ev = awaitPointerEvent()
                        if (ev.type == PointerEventType.Press && ev.buttons.isSecondaryPressed) {
                            menuExpanded = true
                        }
                    }
                }
            },
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            shape = RoundedCornerShape(16.dp),
            color = DesktopColors.AstroBackgroundMid,
            border = BorderStroke(1.dp, DesktopColors.AstroBorder),
            shadowElevation = 6.dp,
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                dragArea {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            if (isId) "Pelacak Matahari" else "Solar Tracker",
                            style = MaterialTheme.typography.labelLarge,
                            color = DesktopColors.AstroMuted,
                        )
                        Row {
                            IconButton(onClick = { menuExpanded = true }, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Rounded.MoreVert, contentDescription = "Sun widget options", tint = DesktopColors.AstroMuted, modifier = Modifier.size(14.dp))
                            }
                            IconButton(onClick = onOpenSunDetail, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.AutoMirrored.Rounded.OpenInNew, contentDescription = "Open Sun Detail", tint = DesktopColors.AstroStarWhite, modifier = Modifier.size(14.dp))
                            }
                            IconButton(onClick = onClose, modifier = Modifier.size(22.dp)) {
                                Icon(Icons.Rounded.Close, contentDescription = "Hide Sun Widget", tint = DesktopColors.AstroMuted, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                if (sun != null) {
                    val secsLeft = ((sun.nextEventMillis ?: nowMillis) - nowMillis).div(1000L).coerceAtLeast(0L)
                    Column(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        SolarPhasePill(phaseName = sun.currentPhase, lang = lang)
                        Text(
                            "${UiFormatters.sunEventKeyLabel(sun.nextEventName, lang)}: ${UiFormatters.formatClockHm(sun.nextEventMillis, tz)}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = DesktopColors.AstroStarWhite,
                        )
                        Text(
                            "In ${DesktopStrings.formatShortDuration(secsLeft, lang)} • Alt ${"%.1f°".format(sun.altitude)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DesktopColors.AstroGoldenHour,
                        )
                        Text(
                            "Rise ${UiFormatters.formatClockHm(sun.riseMillis, tz)} • Set ${UiFormatters.formatClockHm(sun.setMillis, tz)}",
                            style = MaterialTheme.typography.labelMedium,
                            color = DesktopColors.AstroMuted,
                        )
                    }
                }
            }
        }

        WidgetContextMenu(
            expanded = menuExpanded,
            onDismiss = { menuExpanded = false },
            isId = isId,
            showCompactOption = false,
            compactMode = false,
            alwaysOnTop = geom.alwaysOnTop,
            locked = geom.locked,
            onToggleCompact = {},
            onToggleAlwaysOnTop = onToggleAlwaysOnTop,
            onToggleLocked = onToggleLocked,
            onSetOpacity = onSetOpacity,
            onOpenMain = onOpenSunDetail,
            onHide = onClose,
        )
    }
}

@Composable
private fun WidgetContextMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    isId: Boolean,
    showCompactOption: Boolean,
    compactMode: Boolean,
    alwaysOnTop: Boolean,
    locked: Boolean,
    onToggleCompact: () -> Unit,
    onToggleAlwaysOnTop: () -> Unit,
    onToggleLocked: () -> Unit,
    onSetOpacity: (Float) -> Unit,
    onOpenMain: () -> Unit,
    onHide: () -> Unit,
) {
    DropdownMenu(expanded = expanded, onDismissRequest = onDismiss) {
        if (showCompactOption) {
            DropdownMenuItem(
                text = {
                    Text(
                        if (compactMode) (if (isId) "Mode Jadwal Lengkap" else "Switch to Detailed")
                        else (if (isId) "Mode Ringkas" else "Switch to Compact"),
                    )
                },
                onClick = { onDismiss(); onToggleCompact() },
            )
        }
        DropdownMenuItem(
            text = { Text((if (alwaysOnTop) "✓ " else "") + (if (isId) "Selalu di Atas" else "Always on Top")) },
            onClick = { onDismiss(); onToggleAlwaysOnTop() },
        )
        DropdownMenuItem(
            text = { Text((if (locked) "✓ " else "") + (if (isId) "Kunci Posisi" else "Lock Position")) },
            onClick = { onDismiss(); onToggleLocked() },
        )
        HorizontalDivider()
        listOf(1.0f to "100%", 0.85f to "85%", 0.70f to "70%").forEach { (alphaVal, label) ->
            DropdownMenuItem(
                text = { Text("${if (isId) "Opasitas" else "Opacity"} $label") },
                onClick = { onDismiss(); onSetOpacity(alphaVal) },
            )
        }
        HorizontalDivider()
        DropdownMenuItem(
            text = { Text(if (isId) "Buka Jendela Utama" else "Open Main Window") },
            onClick = { onDismiss(); onOpenMain() },
        )
        DropdownMenuItem(
            text = { Text(if (isId) "Sembunyikan Widget" else "Hide Widget") },
            onClick = { onDismiss(); onHide() },
        )
    }
}
