package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.adzannotif.core.prayer.Prayer
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedVisibleStar
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

@Composable
fun StarMapScreen(
    state: DesktopUiState,
    nowMillis: Long,
    controller: DesktopAppController,
) {
    val starData = state.starMapData ?: return
    val loc = state.preferences.userSettings.selectedLocation ?: return
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = loc.timeZoneId

    var showConstellations by remember { mutableStateOf(true) }
    var showStarNames by remember { mutableStateOf(true) }
    var azimuthOffsetDeg by remember { mutableStateOf(0f) }
    var zoomScale by remember { mutableStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    var selectedStar by remember { mutableStateOf<SharedVisibleStar?>(null) }

    val textMeasurer = rememberTextMeasurer()

    Row(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        ObservatorySurfaceCard(
            modifier = Modifier.weight(1.55f).fillMaxHeight(),
            containerColor = Color(0xFF030712),
            contentPadding = PaddingValues(16.dp),
        ) {
            Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = if (isId) "Proyeksi Polar Zenith • Zoom %.1fx".format(zoomScale)
                        else "Zenith Polar Projection • Zoom %.1fx".format(zoomScale),
                        style = MaterialTheme.typography.labelLarge,
                        color = DesktopColors.AstroMuted,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { zoomScale = (zoomScale - 0.35f).coerceIn(1f, 4f) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", tint = DesktopColors.AstroStarWhite)
                        }
                        IconButton(
                            onClick = { zoomScale = (zoomScale + 0.35f).coerceIn(1f, 4f) },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Zoom in", tint = DesktopColors.AstroStarWhite)
                        }
                        IconButton(
                            onClick = {
                                zoomScale = 1f
                                panOffset = Offset.Zero
                            },
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Reset zoom and pan", tint = DesktopColors.AstroMoonGold)
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth().clipToBounds(), contentAlignment = Alignment.Center) {
                    PolarSkyMapCanvas(
                        stars = starData.visibleStars,
                        constellations = starData.constellations,
                        sunAzimuth = starData.sunAzimuth,
                        sunAltitude = starData.sunAltitude,
                        moonAzimuth = starData.moonAzimuth,
                        moonAltitude = starData.moonAltitude,
                        showConstellations = showConstellations,
                        showStarNames = showStarNames,
                        rotationOffsetDeg = azimuthOffsetDeg,
                        zoomScale = zoomScale,
                        panOffset = panOffset,
                        selectedHipId = selectedStar?.hipId,
                        textMeasurer = textMeasurer,
                        onZoomDelta = { delta -> zoomScale = (zoomScale + delta).coerceIn(1f, 4f) },
                        onPanDelta = { delta ->
                            val maxPan = 220f * zoomScale
                            panOffset = Offset(
                                (panOffset.x + delta.x).coerceIn(-maxPan, maxPan),
                                (panOffset.y + delta.y).coerceIn(-maxPan, maxPan),
                            )
                        },
                        onSelectStar = { selectedStar = it },
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }

        Column(
            modifier = Modifier.weight(0.95f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeading(
                    title = if (isId) "Kontrol Peta Langit" else "Sky Chart Controls",
                    color = DesktopColors.AstroStarWhite,
                    subtitle = "${UiFormatters.formatClockHm(starData.epochMillis, tz)} • ${starData.visibleStars.size} stars • ${starData.constellations.size} constellations",
                    subtitleColor = DesktopColors.AstroMuted,
                )

                Text(
                    text = if (isId) "Simulasi Waktu: %+.1f jam".format(state.starMapOffsetHours)
                    else "Time Simulation: %+.1f hours".format(state.starMapOffsetHours),
                    style = MaterialTheme.typography.bodyMedium,
                    color = DesktopColors.AstroGoldenHour,
                )
                Slider(
                    value = state.starMapOffsetHours,
                    onValueChange = { controller.setStarMapOffsetHours((it * 2f).roundToInt() / 2f) },
                    valueRange = -12f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = DesktopColors.AstroGoldenHour,
                        activeTrackColor = DesktopColors.AstroGoldenHour,
                    ),
                )

                Text(
                    text = if (isId) "Putar Arah Pandang: ${azimuthOffsetDeg.roundToInt()}°"
                    else "Compass Rotation: ${azimuthOffsetDeg.roundToInt()}°",
                    style = MaterialTheme.typography.bodyMedium,
                    color = DesktopColors.AstroStarWhite,
                )
                Slider(
                    value = azimuthOffsetDeg,
                    onValueChange = { azimuthOffsetDeg = it },
                    valueRange = 0f..360f,
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isId) "Garis & Nama Rasi Bintang" else "Constellation Lines & Labels", color = DesktopColors.AstroStarWhite)
                    Checkbox(checked = showConstellations, onCheckedChange = { showConstellations = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isId) "Label Bintang Terang" else "Bright Star Labels", color = DesktopColors.AstroStarWhite)
                    Checkbox(checked = showStarNames, onCheckedChange = { showStarNames = it })
                }

                TextButton(onClick = {
                    controller.setStarMapOffsetHours(0f)
                    azimuthOffsetDeg = 0f
                    zoomScale = 1f
                    panOffset = Offset.Zero
                }) {
                    Text(if (isId) "Reset ke Langit Saat Ini" else "Reset to Live Sky", color = DesktopColors.AstroMoonGold)
                }
            }

            ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeading(
                    title = if (isId) "Inspektur Bintang" else "Star Inspector",
                    color = DesktopColors.AstroStarWhite,
                    subtitle = if (isId) "Gulir untuk zoom, seret untuk geser, klik bintang untuk rincian"
                    else "Scroll to zoom, drag to pan, click any star to inspect",
                    subtitleColor = DesktopColors.AstroMuted,
                )
                val star = selectedStar
                if (star == null) {
                    val brightest = starData.visibleStars.filter { !it.name.isNullOrBlank() && it.altitude > 0.0 }
                        .minByOrNull { it.magnitude }
                    Text(
                        text = brightest?.let {
                            if (isId) "Bintang paling terang sekarang: ${it.name} (mag ${"%.2f".format(it.magnitude)})"
                            else "Brightest visible now: ${it.name} (mag ${"%.2f".format(it.magnitude)})"
                        } ?: "",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DesktopColors.AstroMuted,
                    )
                } else {
                    Text(star.name ?: "HIP ${star.hipId}", style = MaterialTheme.typography.titleLarge, color = DesktopColors.AstroMoonGold)
                    Text("Catalog ID: HIP ${star.hipId}", style = MaterialTheme.typography.bodyMedium, color = DesktopColors.AstroMuted)
                    Text("Azimuth: %.1f° (%s)".format(star.azimuth, UiFormatters.cardinalDirection(star.azimuth)), style = MaterialTheme.typography.bodyMedium, color = DesktopColors.AstroStarWhite)
                    Text("Altitude: %.1f° above horizon".format(star.altitude), style = MaterialTheme.typography.bodyMedium, color = DesktopColors.AstroStarWhite)
                    Text("Magnitude: %.2f".format(star.magnitude), style = MaterialTheme.typography.bodyMedium, color = DesktopColors.AstroStarWhite)
                }
            }
        }
    }
}

@Composable
private fun PolarSkyMapCanvas(
    stars: List<SharedVisibleStar>,
    constellations: List<com.adzannotif.shared.domain.SharedConstellationData>,
    sunAzimuth: Double,
    sunAltitude: Double,
    moonAzimuth: Double,
    moonAltitude: Double,
    showConstellations: Boolean,
    showStarNames: Boolean,
    rotationOffsetDeg: Float,
    zoomScale: Float,
    panOffset: Offset,
    selectedHipId: Int?,
    textMeasurer: TextMeasurer,
    onZoomDelta: (Float) -> Unit,
    onPanDelta: (Offset) -> Unit,
    onSelectStar: (SharedVisibleStar) -> Unit,
    modifier: Modifier = Modifier,
) {
    val starByHip = remember(stars) { stars.associateBy { it.hipId } }
    val projectedPoints = remember { mutableListOf<Pair<SharedVisibleStar, Offset>>() }

    fun projectPoint(center: Offset, radius: Float, azimuthDeg: Double, altitudeDeg: Double): Offset {
        val rFrac = ((90.0 - altitudeDeg).coerceIn(0.0, 95.0) / 90.0).toFloat()
        val angleRad = ((azimuthDeg - rotationOffsetDeg) - 90.0) * PI / 180.0
        val x = center.x + (cos(angleRad) * rFrac * radius).toFloat()
        val y = center.y + (sin(angleRad) * rFrac * radius).toFloat()
        return Offset(x, y)
    }

    Canvas(
        modifier = modifier
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        if (event.type == PointerEventType.Scroll) {
                            val scrollY = event.changes.firstOrNull()?.scrollDelta?.y ?: 0f
                            if (scrollY != 0f) {
                                onZoomDelta(if (scrollY < 0f) 0.25f else -0.25f)
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onPanDelta(dragAmount)
                }
            }
            .pointerInput(stars, rotationOffsetDeg, zoomScale, panOffset) {
                detectTapGestures { tap ->
                    val hit = projectedPoints.minByOrNull { (_, pt) ->
                        val dx = pt.x - tap.x
                        val dy = pt.y - tap.y
                        sqrt(dx * dx + dy * dy)
                    }
                    if (hit != null) {
                        val dx = hit.second.x - tap.x
                        val dy = hit.second.y - tap.y
                        if (sqrt(dx * dx + dy * dy) <= 18f) {
                            onSelectStar(hit.first)
                        }
                    }
                }
            },
    ) {
        val radius = (size.minDimension / 2f) * 0.88f * zoomScale
        val center = Offset(size.width / 2f + panOffset.x, size.height / 2f + panOffset.y)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0A1428), Color(0xFF030712)),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )

        // Altitude rings: Horizon (0 deg), 30 deg, 60 deg
        drawCircle(color = DesktopColors.AstroHorizon.copy(alpha = 0.7f), radius = radius, center = center, style = Stroke(2f))
        drawCircle(color = DesktopColors.AstroBorder.copy(alpha = 0.45f), radius = radius * (2f / 3f), center = center, style = Stroke(1f))
        drawCircle(color = DesktopColors.AstroBorder.copy(alpha = 0.45f), radius = radius * (1f / 3f), center = center, style = Stroke(1f))
        drawLine(DesktopColors.AstroBorder.copy(alpha = 0.4f), Offset(center.x - 10f, center.y), Offset(center.x + 10f, center.y))
        drawLine(DesktopColors.AstroBorder.copy(alpha = 0.4f), Offset(center.x, center.y - 10f), Offset(center.x, center.y + 10f))

        // Cardinal compass labels
        val labelStyle = TextStyle(color = DesktopColors.AstroStarWhite, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        listOf(0.0 to "N", 90.0 to "E", 180.0 to "S", 270.0 to "W").forEach { (az, dir) ->
            val p = projectPoint(center, radius + 16f, az, 0.0)
            drawText(textMeasurer, dir, topLeft = Offset(p.x - 5f, p.y - 7f), style = labelStyle)
        }

        // Constellation lines & labels
        val constLabelStyle = TextStyle(color = DesktopColors.AstroStarWhite.copy(alpha = 0.65f), fontSize = 10.sp, fontWeight = FontWeight.Medium)
        if (showConstellations) {
            constellations.forEach { c ->
                var sumX = 0f
                var sumY = 0f
                var count = 0
                c.lines.forEach { (hipA, hipB) ->
                    val starA = starByHip[hipA]
                    val starB = starByHip[hipB]
                    if (starA != null && starB != null && starA.altitude > 0.0 && starB.altitude > 0.0) {
                        val pA = projectPoint(center, radius, starA.azimuth, starA.altitude)
                        val pB = projectPoint(center, radius, starB.azimuth, starB.altitude)
                        drawLine(
                            color = DesktopColors.AstroConstellationLine.copy(alpha = 0.6f),
                            start = pA,
                            end = pB,
                            strokeWidth = 1.4f,
                        )
                        sumX += pA.x + pB.x
                        sumY += pA.y + pB.y
                        count += 2
                    }
                }
                if (count >= 4) {
                    val cx = sumX / count
                    val cy = sumY / count
                    if (cx in 12f..(size.width - 60f) && cy in 12f..(size.height - 16f)) {
                        drawText(textMeasurer, c.abbreviation, topLeft = Offset(cx, cy), style = constLabelStyle)
                    }
                }
            }
        }

        val pts = ArrayList<Pair<SharedVisibleStar, Offset>>(stars.size)
        val starLabelStyle = TextStyle(color = DesktopColors.AstroStarWhite.copy(alpha = 0.82f), fontSize = 10.sp)

        stars.forEach { star ->
            if (star.altitude < 0.0) return@forEach
            val p = projectPoint(center, radius, star.azimuth, star.altitude)
            pts.add(star to p)
            val dotRadius = (3.8f - star.magnitude.toFloat() * 0.55f).coerceIn(1.2f, 4.4f)
            val isSelected = selectedHipId == star.hipId
            if (isSelected) {
                drawCircle(color = DesktopColors.AstroGoldenHour, radius = dotRadius + 5f, center = p, style = Stroke(2f))
            }
            drawCircle(
                color = DesktopColors.AstroStarWhite,
                radius = dotRadius,
                center = p,
            )
            if (showStarNames && !star.name.isNullOrBlank() && star.magnitude <= (if (zoomScale > 1.8f) 2.6 else 1.8) && star.altitude > 4.0) {
                drawText(textMeasurer, star.name!!, topLeft = Offset(p.x + 5f, p.y - 5f), style = starLabelStyle)
            }
        }
        projectedPoints.clear()
        projectedPoints.addAll(pts)

        if (moonAltitude > -4.0) {
            val mp = projectPoint(center, radius, moonAzimuth, moonAltitude)
            drawCircle(color = DesktopColors.AstroMoonGold, radius = 8f, center = mp)
            drawText(textMeasurer, "Moon", topLeft = Offset(mp.x + 10f, mp.y - 6f), style = TextStyle(color = DesktopColors.AstroMoonGold, fontSize = 11.sp))
        }
        if (sunAltitude > -4.0) {
            val sp = projectPoint(center, radius, sunAzimuth, sunAltitude)
            drawCircle(color = DesktopColors.AstroSunAmber, radius = 9f, center = sp)
            drawText(textMeasurer, "Sun", topLeft = Offset(sp.x + 11f, sp.y - 6f), style = TextStyle(color = DesktopColors.AstroSunAmber, fontSize = 11.sp))
        }
    }
}

@Composable
fun HijriCalendarScreen(
    state: DesktopUiState,
    controller: DesktopAppController,
) {
    val loc = state.preferences.userSettings.selectedLocation ?: return
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val tz = loc.timeZoneId
    val selected = state.selectedCalendarDay ?: state.calendarDays.firstOrNull()
    val alarms = state.preferences.alarmSettings
    val prayerDotSpecs = listOf(
        Prayer.FAJR to MaterialTheme.colorScheme.primary,
        Prayer.DHUHR to MaterialTheme.colorScheme.secondary,
        Prayer.ASR to DesktopColors.AstroGoldenHour,
        Prayer.MAGHRIB to MaterialTheme.colorScheme.error,
        Prayer.ISHA to MaterialTheme.colorScheme.outline,
    )

    Row(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        // Left 7-column calendar grid
        Column(
            modifier = Modifier.weight(1.45f),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val firstHijri = state.calendarDays.firstOrNull()
                    Column {
                        Text(
                            UiFormatters.formatMonthYear(state.calendarYear, state.calendarMonth, lang),
                            style = MaterialTheme.typography.headlineMedium,
                        )
                        if (firstHijri != null) {
                            Text(
                                "${firstHijri.hijriMonthName} ${firstHijri.hijriYear} AH • Umm al-Qura",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { controller.changeCalendarMonth(-1) }) {
                            Icon(Icons.Rounded.ChevronLeft, contentDescription = "Previous month")
                        }
                        OutlinedButton(onClick = { controller.changeCalendarMonth(1) }) {
                            Icon(Icons.Rounded.ChevronRight, contentDescription = "Next month")
                        }
                    }
                }
            }

            DesktopSurfaceCard(modifier = Modifier.fillMaxWidth().weight(1f)) {
                val weekdays = if (isId) listOf("Sen", "Sel", "Rab", "Kam", "Jum", "Sab", "Min")
                else listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdays.forEach { d ->
                        Text(
                            text = d,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f).padding(start = 6.dp),
                        )
                    }
                }

                val firstDay = state.calendarDays.firstOrNull()
                val leadingEmpty = firstDay?.prayerTimes?.date?.dayOfWeek?.ordinal ?: 0
                val cells = buildList<com.adzannotif.shared.domain.SharedCalendarDay?> {
                    repeat(leadingEmpty) { add(null) }
                    addAll(state.calendarDays)
                    while (size % 7 != 0) add(null)
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxSize()) {
                    cells.chunked(7).forEach { week ->
                        Row(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            week.forEach { cell ->
                                if (cell == null) {
                                    Spacer(Modifier.weight(1f).fillMaxHeight())
                                } else {
                                    val isSel = selected?.gregorianDay == cell.gregorianDay
                                    val showMoonIcon = cell.isFullMoon || cell.isNewMoon || cell.moonPhaseOrdinal == 2 || cell.moonPhaseOrdinal == 6
                                    Surface(
                                        modifier = Modifier.weight(1f).fillMaxHeight(),
                                        shape = RoundedCornerShape(10.dp),
                                        color = when {
                                            isSel -> MaterialTheme.colorScheme.primaryContainer
                                            cell.isToday -> MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f)
                                            else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                                        },
                                        border = BorderStroke(
                                            width = if (isSel || cell.isToday) 1.5.dp else 1.dp,
                                            color = if (isSel) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                                        ),
                                        onClick = { controller.selectCalendarDay(cell) },
                                    ) {
                                        Column(modifier = Modifier.fillMaxSize()) {
                                            if (cell.goldenHourMorningStartMillis != null) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(2.5.dp)
                                                        .background(DesktopColors.AstroGoldenHour),
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.SpaceBetween,
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Text(
                                                        text = "${cell.gregorianDay}",
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = if (cell.isToday || isSel) FontWeight.Bold else FontWeight.Medium,
                                                    )
                                                    if (showMoonIcon) {
                                                        MoonPhaseCanvas(
                                                            phaseOrdinal = cell.moonPhaseOrdinal,
                                                            illuminationFraction = cell.moonIlluminationPercent / 100.0,
                                                            modifier = Modifier.size(14.dp),
                                                        )
                                                    }
                                                }
                                                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                    Text(
                                                        text = "${cell.hijriDay} ${cell.hijriMonthName.take(3)}",
                                                        style = MaterialTheme.typography.labelMedium,
                                                        color = MaterialTheme.colorScheme.primary,
                                                    )
                                                    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                        prayerDotSpecs.forEach { (prayer, dotColor) ->
                                                            val enabled = !alarms.alertsPaused && alarms.getConfigForPrayer(prayer).isEnabled
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(4.dp)
                                                                    .clip(CircleShape)
                                                                    .background(if (enabled) dotColor else dotColor.copy(alpha = 0.25f)),
                                                            )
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
                }
            }
        }

        // Right Day Inspector panel
        Column(
            modifier = Modifier.weight(0.85f).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (selected != null) {
                DesktopSurfaceCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        UiFormatters.formatDateLong(selected.gregorianEpochMillis, tz, lang),
                        style = MaterialTheme.typography.titleLarge,
                    )
                    Text(
                        "${selected.hijriDay} ${selected.hijriMonthName} ${selected.hijriYear} AH",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        MoonPhaseCanvas(
                            phaseOrdinal = selected.moonPhaseOrdinal,
                            illuminationFraction = selected.moonIlluminationPercent / 100.0,
                            modifier = Modifier.size(40.dp),
                        )
                        Column {
                            Text(DesktopStrings.moonPhaseLabel(selected.moonPhaseName, lang), fontWeight = FontWeight.SemiBold)
                            Text("${selected.moonIlluminationPercent.roundToInt()}% lit", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }

                    Text(
                        "Sunrise ${UiFormatters.formatClockHm(selected.sunriseMillis, tz)} • Sunset ${UiFormatters.formatClockHm(selected.sunsetMillis, tz)}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    selected.goldenHourMorningStartMillis?.let { gh ->
                        Text(
                            "${if (isId) "Golden Hour Pagi" else "Morning Golden Hour"}: ${UiFormatters.formatClockHm(gh, tz)}",
                            style = MaterialTheme.typography.labelLarge,
                            color = DesktopColors.LightSecondary,
                        )
                    }

                    selected.prayerTimes?.let { p ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        listOf(Prayer.IMSAK, Prayer.FAJR, Prayer.SUNRISE, Prayer.DHUHA, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).forEach { pr ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(DesktopStrings.prayerName(pr, lang), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    UiFormatters.formatInstantHm(p.getInstantForPrayer(pr), tz),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
