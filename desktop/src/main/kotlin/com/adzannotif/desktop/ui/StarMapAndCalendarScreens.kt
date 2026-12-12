package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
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
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                    selectedHipId = selectedStar?.hipId,
                    textMeasurer = textMeasurer,
                    onSelectStar = { selectedStar = it },
                    modifier = Modifier.fillMaxSize(),
                )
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
                    text = if (isId) "Geser Waktu: %+.1f jam".format(state.starMapOffsetHours)
                    else "Time Offset: %+.1f hours".format(state.starMapOffsetHours),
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
                    Text(if (isId) "Garis Rasi Bintang" else "Constellation Lines", color = DesktopColors.AstroStarWhite)
                    Checkbox(checked = showConstellations, onCheckedChange = { showConstellations = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (isId) "Label Nama Bintang" else "Bright Star Labels", color = DesktopColors.AstroStarWhite)
                    Checkbox(checked = showStarNames, onCheckedChange = { showStarNames = it })
                }

                TextButton(onClick = {
                    controller.setStarMapOffsetHours(0f)
                    azimuthOffsetDeg = 0f
                }) {
                    Text(if (isId) "Reset ke Langit Saat Ini" else "Reset to Live Sky", color = DesktopColors.AstroMoonGold)
                }
            }

            ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                SectionHeading(
                    title = if (isId) "Inspektur Bintang" else "Star Inspector",
                    color = DesktopColors.AstroStarWhite,
                    subtitle = if (isId) "Klik bintang di peta untuk rincian" else "Click any star on the chart to inspect",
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
    selectedHipId: Int?,
    textMeasurer: TextMeasurer,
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
        modifier = modifier.pointerInput(stars, rotationOffsetDeg) {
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
        val radius = (size.minDimension / 2f) * 0.88f
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(Color(0xFF0A1428), Color(0xFF030712)),
                center = center,
                radius = radius,
            ),
            radius = radius,
            center = center,
        )

        // Altitude rings: Horizon (0°), 30°, 60°
        drawCircle(color = DesktopColors.AstroBorder, radius = radius, center = center, style = Stroke(2f))
        drawCircle(color = DesktopColors.AstroBorder.copy(alpha = 0.5f), radius = radius * (2f / 3f), center = center, style = Stroke(1f))
        drawCircle(color = DesktopColors.AstroBorder.copy(alpha = 0.5f), radius = radius * (1f / 3f), center = center, style = Stroke(1f))
        drawLine(DesktopColors.AstroBorder.copy(alpha = 0.4f), Offset(center.x - 10f, center.y), Offset(center.x + 10f, center.y))
        drawLine(DesktopColors.AstroBorder.copy(alpha = 0.4f), Offset(center.x, center.y - 10f), Offset(center.x, center.y + 10f))

        // Cardinal compass labels
        val labelStyle = TextStyle(color = DesktopColors.AstroMuted, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        listOf(0.0 to "N", 90.0 to "E", 180.0 to "S", 270.0 to "W").forEach { (az, dir) ->
            val p = projectPoint(center, radius + 16f, az, 0.0)
            drawText(textMeasurer, dir, topLeft = Offset(p.x - 5f, p.y - 7f), style = labelStyle)
        }

        // Constellation lines (both stars above horizon)
        if (showConstellations) {
            constellations.forEach { c ->
                c.lines.forEach { (hipA, hipB) ->
                    val starA = starByHip[hipA]
                    val starB = starByHip[hipB]
                    if (starA != null && starB != null && starA.altitude > 0.0 && starB.altitude > 0.0) {
                        val pA = projectPoint(center, radius, starA.azimuth, starA.altitude)
                        val pB = projectPoint(center, radius, starB.azimuth, starB.altitude)
                        drawLine(
                            color = DesktopColors.AstroConstellationLine.copy(alpha = 0.65f),
                            start = pA,
                            end = pB,
                            strokeWidth = 1.3f,
                        )
                    }
                }
            }
        }

        val pts = ArrayList<Pair<SharedVisibleStar, Offset>>(stars.size)
        val starLabelStyle = TextStyle(color = DesktopColors.AstroStarWhite.copy(alpha = 0.78f), fontSize = 10.sp)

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
                color = if (star.altitude > 0.0) DesktopColors.AstroStarWhite else DesktopColors.AstroMuted.copy(alpha = 0.45f),
                radius = dotRadius,
                center = p,
            )
            if (showStarNames && !star.name.isNullOrBlank() && star.magnitude <= 1.8 && star.altitude > 4.0) {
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
                                        Column(
                                            modifier = Modifier.fillMaxSize().padding(8.dp),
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
                                                if (cell.isFullMoon || cell.isNewMoon) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(
                                                                if (cell.isFullMoon) DesktopColors.AstroMoonGold
                                                                else DesktopColors.AstroMuted,
                                                            ),
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "${cell.hijriDay} ${cell.hijriMonthName.take(3)}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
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

                    selected.prayerTimes?.let { p ->
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        listOf(Prayer.IMSAK, Prayer.FAJR, Prayer.DHUHR, Prayer.ASR, Prayer.MAGHRIB, Prayer.ISHA).forEach { pr ->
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
