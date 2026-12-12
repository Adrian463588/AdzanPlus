package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.adzannotif.desktop.application.DesktopAppController
import com.adzannotif.desktop.application.DesktopUiState
import com.adzannotif.desktop.application.ObservatorySubTab
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.SharedMoonInfo
import com.adzannotif.shared.domain.SharedSunInfo
import com.adzannotif.shared.domain.SunArcSample
import kotlinx.datetime.Instant
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun ObservatoryScreen(
    state: DesktopUiState,
    nowMillis: Long,
    controller: DesktopAppController,
) {
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(DesktopColors.AstroBackgroundDeep, DesktopColors.AstroBackgroundMid),
                ),
            ),
    ) {
        // Observatory Sub-Navigation Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = if (isId) "Observatorium Langit" else "Sky Observatory",
                    style = MaterialTheme.typography.headlineMedium,
                    color = DesktopColors.AstroStarWhite,
                )
                state.preferences.userSettings.selectedLocation?.let { loc ->
                    Text(
                        text = "${loc.name} • ${UiFormatters.formatCoord(loc.latitude, loc.longitude)} • ${if (isId) "Kalkulasi Lokal" else "Local Engine"}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = DesktopColors.AstroMuted,
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val tabs = listOf(
                    ObservatorySubTab.OVERVIEW to (if (isId) "Ringkasan" else "Overview"),
                    ObservatorySubTab.SUN_DETAIL to (if (isId) "Matahari" else "Sun & Twilight"),
                    ObservatorySubTab.MOON_DETAIL to (if (isId) "Fase Bulan" else "Moon Phase"),
                    ObservatorySubTab.STAR_MAP to (if (isId) "Peta Bintang" else "Star Map"),
                )
                tabs.forEach { (tab, label) ->
                    val active = state.observatorySubTab == tab
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (active) DesktopColors.AstroGoldenHour else DesktopColors.AstroSurface,
                        border = BorderStroke(1.dp, if (active) DesktopColors.AstroGoldenHour else DesktopColors.AstroBorder),
                        onClick = { controller.selectObservatorySubTab(tab) },
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = if (active) Color(0xFF1F1400) else DesktopColors.AstroStarWhite,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        )
                    }
                }
            }
        }

        HorizontalDivider(color = DesktopColors.AstroBorder)

        when (state.observatorySubTab) {
            ObservatorySubTab.OVERVIEW -> ObservatoryOverviewContent(state, nowMillis, controller)
            ObservatorySubTab.SUN_DETAIL -> SunDetailContent(state, nowMillis, controller)
            ObservatorySubTab.MOON_DETAIL -> MoonDetailContent(state)
            ObservatorySubTab.STAR_MAP -> StarMapScreen(state, nowMillis, controller)
            ObservatorySubTab.HIJRI_CALENDAR -> HijriCalendarScreen(state, controller)
        }
    }
}

@Composable
private fun ObservatoryOverviewContent(
    state: DesktopUiState,
    nowMillis: Long,
    controller: DesktopAppController,
) {
    val loc = state.preferences.userSettings.selectedLocation ?: return
    val tz = loc.timeZoneId
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN
    val sun = state.sunInfo
    val moon = state.moonInfo

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // Hero banner
        ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SolarPhasePill(
                        phaseName = sun?.currentPhase ?: "",
                        lang = lang,
                    )
                    Text(
                        text = if (isId)
                            "Acara berikutnya: ${UiFormatters.sunEventKeyLabel(sun?.nextEventName, lang)} pukul ${UiFormatters.formatClockHm(sun?.nextEventMillis, tz)}"
                        else
                            "Next sky event: ${UiFormatters.sunEventKeyLabel(sun?.nextEventName, lang)} at ${UiFormatters.formatClockHm(sun?.nextEventMillis, tz)}",
                        style = MaterialTheme.typography.bodyLarge,
                        color = DesktopColors.AstroStarWhite,
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                    AstroStatBlock(
                        label = if (isId) "Ketinggian Matahari" else "Sun Altitude",
                        value = sun?.let { "%.1f°".format(it.altitude) } ?: "--",
                        accent = DesktopColors.AstroSunAmber,
                    )
                    AstroStatBlock(
                        label = if (isId) "Iluminasi Bulan" else "Moon Lit",
                        value = moon?.let { "${it.illuminationPercent.roundToInt()}%" } ?: "--",
                        accent = DesktopColors.AstroMoonGold,
                    )
                    AstroStatBlock(
                        label = if (isId) "Bintang Tampak" else "Visible Stars",
                        value = "${state.starMapData?.visibleStars?.size ?: 0}",
                        accent = DesktopColors.AstroTwilightCivil,
                    )
                }
            }
        }

        // 24h Twilight & Golden Hour Timeline
        if (sun != null) {
            ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    SectionHeading(
                        title = if (isId) "Linimasa Cahaya Langit 24 Jam" else "24-Hour Daylight & Twilight Band",
                        color = DesktopColors.AstroStarWhite,
                        subtitle = if (isId) "Pita Malam • Astronomis • Nautika • Blue Hour • Golden Hour • Siang"
                        else "Night • Astronomical • Nautical • Blue Hour • Golden Hour • Day",
                        subtitleColor = DesktopColors.AstroMuted,
                    )
                    TextButton(
                        onClick = { controller.selectObservatorySubTab(ObservatorySubTab.SUN_DETAIL) },
                        colors = ButtonDefaults.textButtonColors(contentColor = DesktopColors.AstroGoldenHour),
                    ) {
                        Text(if (isId) "Detail Matahari" else "Sun Arc")
                    }
                }
                TwilightTimelineBar(sun = sun, nowMillis = nowMillis, timeZoneId = tz)
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
            verticalAlignment = Alignment.Top,
        ) {
            // Sun card
            if (sun != null) {
                ObservatorySurfaceCard(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeading(
                            title = if (isId) "Ikhtisar Matahari" else "Sun Overview",
                            color = DesktopColors.AstroStarWhite,
                        )
                        TextButton(onClick = { controller.selectObservatorySubTab(ObservatorySubTab.SUN_DETAIL) }) {
                            Text(if (isId) "Buka" else "Inspect", color = DesktopColors.AstroGoldenHour)
                        }
                    }
                    AstroKeyValueRow(if (isId) "Terbit" else "Sunrise", UiFormatters.formatClockHm(sun.riseMillis, tz))
                    AstroKeyValueRow(if (isId) "Tengah Hari" else "Solar Noon", UiFormatters.formatClockHm(sun.noonMillis, tz))
                    AstroKeyValueRow(if (isId) "Terbenam" else "Sunset", UiFormatters.formatClockHm(sun.setMillis, tz))
                    AstroKeyValueRow(
                        "Golden Hour (PM)",
                        "${UiFormatters.formatClockHm(sun.eveningGoldenHourStartMillis, tz)} – ${UiFormatters.formatClockHm(sun.eveningGoldenHourEndMillis, tz)}",
                        valueColor = DesktopColors.AstroGoldenHour,
                    )
                    AstroKeyValueRow(
                        "Blue Hour (PM)",
                        "${UiFormatters.formatClockHm(sun.eveningBlueHourStartMillis, tz)} – ${UiFormatters.formatClockHm(sun.eveningBlueHourEndMillis, tz)}",
                        valueColor = DesktopColors.AstroBlueHour,
                    )
                    AstroKeyValueRow(
                        if (isId) "Azimut / Elevasi" else "Azimuth / Altitude",
                        "%.1f° (%s) / %.1f°".format(sun.azimuth, UiFormatters.cardinalDirection(sun.azimuth), sun.altitude),
                    )
                }
            }

            // Moon card
            if (moon != null) {
                ObservatorySurfaceCard(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SectionHeading(
                            title = if (isId) "Ikhtisar Bulan" else "Moon Overview",
                            color = DesktopColors.AstroStarWhite,
                        )
                        TextButton(onClick = { controller.selectObservatorySubTab(ObservatorySubTab.MOON_DETAIL) }) {
                            Text(if (isId) "Siklus 30 Hari" else "30-Day Cycle", color = DesktopColors.AstroMoonGold)
                        }
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        MoonPhaseCanvas(
                            phaseOrdinal = moon.phaseOrdinal,
                            illuminationFraction = moon.illuminationPercent / 100.0,
                            modifier = Modifier.size(72.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                DesktopStrings.moonPhaseLabel(moon.phaseName, lang),
                                style = MaterialTheme.typography.titleMedium,
                                color = DesktopColors.AstroMoonGold,
                            )
                            Text(
                                "${moon.illuminationPercent.roundToInt()}% lit • ${"%.1f".format(moon.ageInDays)}d cycle",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DesktopColors.AstroStarWhite,
                            )
                            Text(
                                "Distance ${"%,.0f".format(moon.distanceKm)} km",
                                style = MaterialTheme.typography.bodyMedium,
                                color = DesktopColors.AstroMuted,
                            )
                        }
                    }
                    AstroKeyValueRow(if (isId) "Bulan Terbit Berikutnya" else "Next Moonrise", UiFormatters.formatClockHm(moon.nextRiseMillis ?: moon.riseMillis, tz))
                    AstroKeyValueRow(if (isId) "Bulan Terbenam" else "Moonset", UiFormatters.formatClockHm(moon.setMillis, tz))
                    AstroKeyValueRow(if (isId) "Transit" else "Transit", UiFormatters.formatClockHm(moon.transitMillis, tz))
                }
            }
        }

        // Quick Navigation Tiles to Observatory Sub-Views
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val quickTiles = listOf(
                Triple(ObservatorySubTab.SUN_DETAIL, if (isId) "Kurva Matahari" else "Sun & Twilight Arc", if (isId) "Golden Hour & senja" else "24h curve & scrubber") to DesktopColors.AstroSunAmber,
                Triple(ObservatorySubTab.MOON_DETAIL, if (isId) "Fase & Orbit Bulan" else "Moon & 30-Day Cycle", if (isId) "Iluminasi, jarak & terbit" else "Terminator orb & orbit") to DesktopColors.AstroMoonGold,
                Triple(ObservatorySubTab.STAR_MAP, if (isId) "Peta Bintang 2D" else "2D Polar Star Map", if (isId) "500 bintang & 40 rasi" else "Zoom, pan & time slider") to DesktopColors.AstroStarWhite,
                Triple(ObservatorySubTab.HIJRI_CALENDAR, if (isId) "Kalender Hijriah" else "Dual Hijri Calendar", if (isId) "Umm al-Qura & jadwal" else "Prayer dots & moon phases") to DesktopColors.AstroBlueHour,
            )
            quickTiles.forEach { (triple, accent) ->
                val (subTab, tileTitle, tileSub) = triple
                Surface(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp),
                    color = DesktopColors.AstroSurface,
                    border = BorderStroke(1.dp, DesktopColors.AstroBorder),
                    onClick = { controller.selectObservatorySubTab(subTab) },
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(tileTitle, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.SemiBold)
                        Text(tileSub, style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
                    }
                }
            }
        }

        // Upcoming sky events + Star Map quick preview
        ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeading(
                    title = if (isId) "Peristiwa Langit Mendatang" else "Upcoming Sky Events",
                    color = DesktopColors.AstroStarWhite,
                )
                TextButton(onClick = { controller.selectObservatorySubTab(ObservatorySubTab.STAR_MAP) }) {
                    Text(if (isId) "Buka Peta Bintang Interaktif" else "Open Interactive Star Map", color = DesktopColors.AstroGoldenHour)
                }
            }
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.upcomingSkyEvents) { ev ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = DesktopColors.AstroBackgroundMid,
                        border = BorderStroke(1.dp, DesktopColors.AstroBorder),
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                            Text(
                                UiFormatters.skyEventLabel(ev.type, lang),
                                style = MaterialTheme.typography.labelLarge,
                                color = DesktopColors.AstroStarWhite,
                            )
                            Text(
                                "${UiFormatters.formatDateLong(ev.epochMillis, tz, lang)} • ${UiFormatters.formatClockHm(ev.epochMillis, tz)}",
                                style = MaterialTheme.typography.labelMedium,
                                color = DesktopColors.AstroMuted,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SunDetailContent(
    state: DesktopUiState,
    nowMillis: Long,
    controller: DesktopAppController,
) {
    val loc = state.preferences.userSettings.selectedLocation ?: return
    val tz = loc.timeZoneId
    val sun = state.sunInfo ?: return
    val curve = state.sunCurve
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN

    val selectedIndex = if (curve.isEmpty()) 0 else {
        val targetMillis = state.sunScrubberMillis ?: nowMillis
        curve.indices.minByOrNull { kotlin.math.abs(curve[it].epochMillis - targetMillis) } ?: 0
    }
    val inspectedSample = curve.getOrNull(selectedIndex)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SectionHeading(
                    title = if (isId) "Kurva Elevasi Matahari 24 Jam" else "24-Hour Solar Elevation Arc",
                    color = DesktopColors.AstroStarWhite,
                    subtitle = inspectedSample?.let {
                        "${UiFormatters.formatClockHm(it.epochMillis, tz)} — Alt ${"%.1f°".format(it.altitude)} / Az ${"%.1f°".format(it.azimuth)} (${DesktopStrings.solarPhaseLabel(it.solarPhase, lang)})"
                    },
                    subtitleColor = DesktopColors.AstroGoldenHour,
                )
                TextButton(onClick = { controller.setSunScrubberMillis(null) }) {
                    Text(if (isId) "Kembali ke Sekarang" else "Snap to Now", color = DesktopColors.AstroMuted)
                }
            }

            SolarArcCanvas(
                samples = curve,
                selectedIndex = selectedIndex,
                modifier = Modifier.fillMaxWidth().height(240.dp),
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = if (isId) "Azimut Terbit: ${sun.azimuthAtRise?.let { "%.0f° (%s)".format(it, UiFormatters.cardinalDirection(it)) } ?: "--"}"
                    else "Rise Azimuth: ${sun.azimuthAtRise?.let { "%.0f° (%s)".format(it, UiFormatters.cardinalDirection(it)) } ?: "--"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DesktopColors.AstroGoldenHour,
                )
                Text(
                    text = if (isId) "Tengah Hari: ${UiFormatters.formatClockHm(sun.noonMillis, tz)}"
                    else "Solar Noon: ${UiFormatters.formatClockHm(sun.noonMillis, tz)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DesktopColors.AstroStarWhite,
                )
                Text(
                    text = if (isId) "Azimut Terbenam: ${sun.azimuthAtSet?.let { "%.0f° (%s)".format(it, UiFormatters.cardinalDirection(it)) } ?: "--"}"
                    else "Set Azimuth: ${sun.azimuthAtSet?.let { "%.0f° (%s)".format(it, UiFormatters.cardinalDirection(it)) } ?: "--"}",
                    style = MaterialTheme.typography.labelMedium,
                    color = DesktopColors.AstroBlueHour,
                )
            }

            if (curve.isNotEmpty()) {
                Slider(
                    value = selectedIndex.toFloat(),
                    onValueChange = { idx ->
                        val sample = curve[idx.roundToInt().coerceIn(0, curve.lastIndex)]
                        controller.setSunScrubberMillis(sample.epochMillis)
                    },
                    valueRange = 0f..curve.lastIndex.toFloat().coerceAtLeast(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = DesktopColors.AstroGoldenHour,
                        activeTrackColor = DesktopColors.AstroGoldenHour,
                    ),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            ObservatorySurfaceCard(modifier = Modifier.weight(1f)) {
                SectionHeading(
                    title = "Golden & Blue Hour",
                    color = DesktopColors.AstroStarWhite,
                )
                AstroKeyValueRow(
                    if (isId) "Golden Hour Pagi" else "Morning Golden Hour",
                    "${UiFormatters.formatClockHm(sun.morningGoldenHourStartMillis, tz)} – ${UiFormatters.formatClockHm(sun.morningGoldenHourEndMillis, tz)}",
                    DesktopColors.AstroGoldenHour,
                )
                AstroKeyValueRow(
                    if (isId) "Blue Hour Pagi" else "Morning Blue Hour",
                    "${UiFormatters.formatClockHm(sun.morningBlueHourStartMillis, tz)} – ${UiFormatters.formatClockHm(sun.morningBlueHourEndMillis, tz)}",
                    DesktopColors.AstroBlueHour,
                )
                AstroKeyValueRow(
                    if (isId) "Golden Hour Sore" else "Evening Golden Hour",
                    "${UiFormatters.formatClockHm(sun.eveningGoldenHourStartMillis, tz)} – ${UiFormatters.formatClockHm(sun.eveningGoldenHourEndMillis, tz)}",
                    DesktopColors.AstroGoldenHour,
                )
                AstroKeyValueRow(
                    if (isId) "Blue Hour Senja" else "Evening Blue Hour",
                    "${UiFormatters.formatClockHm(sun.eveningBlueHourStartMillis, tz)} – ${UiFormatters.formatClockHm(sun.eveningBlueHourEndMillis, tz)}",
                    DesktopColors.AstroBlueHour,
                )
            }

            ObservatorySurfaceCard(modifier = Modifier.weight(1f)) {
                SectionHeading(
                    title = if (isId) "Pita Fajar & Senja" else "Twilight Phases & Bearings",
                    color = DesktopColors.AstroStarWhite,
                )
                AstroKeyValueRow(if (isId) "Fajar Astronomis" else "Astronomical Dawn", UiFormatters.formatClockHm(sun.astronomicalDawnMillis, tz))
                AstroKeyValueRow(if (isId) "Fajar Nautika" else "Nautical Dawn", UiFormatters.formatClockHm(sun.nauticalDawnMillis, tz))
                AstroKeyValueRow(if (isId) "Fajar Sipil" else "Civil Dawn", UiFormatters.formatClockHm(sun.civilDawnMillis, tz))
                AstroKeyValueRow(if (isId) "Senja Sipil" else "Civil Dusk", UiFormatters.formatClockHm(sun.civilDuskMillis, tz))
                AstroKeyValueRow(if (isId) "Senja Nautika" else "Nautical Dusk", UiFormatters.formatClockHm(sun.nauticalDuskMillis, tz))
                AstroKeyValueRow(if (isId) "Senja Astronomis" else "Astronomical Dusk", UiFormatters.formatClockHm(sun.astronomicalDuskMillis, tz))
            }
        }
    }
}

@Composable
private fun MoonDetailContent(state: DesktopUiState) {
    val loc = state.preferences.userSettings.selectedLocation ?: return
    val tz = loc.timeZoneId
    val moon = state.moonInfo ?: return
    val lang = state.preferences.userSettings.language
    val isId = lang == AppLanguage.INDONESIAN

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                MoonPhaseCanvas(
                    phaseOrdinal = moon.phaseOrdinal,
                    illuminationFraction = moon.illuminationPercent / 100.0,
                    modifier = Modifier.size(160.dp),
                )

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        DesktopStrings.moonPhaseLabel(moon.phaseName, lang),
                        style = MaterialTheme.typography.headlineMedium,
                        color = DesktopColors.AstroMoonGold,
                    )
                    Text(
                        if (isId)
                            "Iluminasi ${"%.1f".format(moon.illuminationPercent)}% • Umur Bulan ${"%.1f".format(moon.ageInDays)} hari"
                        else
                            "${"%.1f".format(moon.illuminationPercent)}% illuminated • Lunar age ${"%.1f".format(moon.ageInDays)} days",
                        style = MaterialTheme.typography.bodyLarge,
                        color = DesktopColors.AstroStarWhite,
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        AstroStatBlock(
                            if (isId) "Terbit Berikutnya" else "Next Rise",
                            "${UiFormatters.formatClockHm(moon.nextRiseMillis ?: moon.riseMillis, tz)}" +
                                (moon.azimuthAtRise?.let { " (%.0f°)".format(it) } ?: ""),
                            DesktopColors.AstroMoonGold,
                        )
                        AstroStatBlock(
                            if (isId) "Terbenam" else "Moonset",
                            "${UiFormatters.formatClockHm(moon.setMillis, tz)}" +
                                (moon.azimuthAtSet?.let { " (%.0f°)".format(it) } ?: ""),
                            DesktopColors.AstroStarWhite,
                        )
                        AstroStatBlock("Transit", UiFormatters.formatClockHm(moon.transitMillis, tz), DesktopColors.AstroStarWhite)
                        AstroStatBlock(if (isId) "Jarak" else "Distance", "${"%,.0f".format(moon.distanceKm)} km", DesktopColors.AstroMuted)
                    }
                    if (moon.isApogee || moon.isPerigee) {
                        Text(
                            text = if (moon.isPerigee) "Perigee (Closest orbital approach)" else "Apogee (Farthest orbital point)",
                            style = MaterialTheme.typography.labelLarge,
                            color = DesktopColors.AstroGoldenHour,
                        )
                    }
                }
            }
        }

        ObservatorySurfaceCard(modifier = Modifier.fillMaxWidth()) {
            SectionHeading(
                title = if (isId) "Siklus Fase Bulan 30 Hari" else "30-Day Lunar Cycle",
                color = DesktopColors.AstroStarWhite,
                subtitle = if (isId) "Dihitung secara lokal dari algoritma orbit Bulan" else "Computed locally from orbital lunar math",
                subtitleColor = DesktopColors.AstroMuted,
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(state.moonCycle) { day ->
                    val dt = Instant.fromEpochMilliseconds(day.epochMillis).toLocalDateTime(TimeZone.of(tz))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = DesktopColors.AstroBackgroundMid,
                        border = BorderStroke(1.dp, DesktopColors.AstroBorder),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp).width(90.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                "${dt.dayOfMonth} ${UiFormatters.monthShortName(dt.monthNumber, lang)}",
                                style = MaterialTheme.typography.labelLarge,
                                color = DesktopColors.AstroStarWhite,
                            )
                            MoonPhaseCanvas(
                                phaseOrdinal = day.phaseOrdinal,
                                illuminationFraction = day.illuminationPercent / 100.0,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                "${day.illuminationPercent.roundToInt()}%",
                                style = MaterialTheme.typography.labelLarge,
                                color = DesktopColors.AstroMoonGold,
                            )
                            Text(
                                DesktopStrings.moonPhaseLabel(day.phaseName, lang),
                                style = MaterialTheme.typography.labelMedium,
                                color = DesktopColors.AstroMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TwilightTimelineBar(
    sun: SharedSunInfo,
    nowMillis: Long,
    timeZoneId: String,
) {
    val tz = TimeZone.of(timeZoneId)
    val nowDt = Instant.fromEpochMilliseconds(nowMillis).toLocalDateTime(tz)
    val nowFrac = ((nowDt.hour * 60 + nowDt.minute) / 1440f).coerceIn(0f, 1f)

    fun fracOf(millis: Long?): Float? {
        if (millis == null) return null
        val dt = Instant.fromEpochMilliseconds(millis).toLocalDateTime(tz)
        return ((dt.hour * 60 + dt.minute) / 1440f).coerceIn(0f, 1f)
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            drawRect(color = Color(0xFF0A1224))
            val astroDawn = fracOf(sun.astronomicalDawnMillis) ?: 0.2f
            val astroDusk = fracOf(sun.astronomicalDuskMillis) ?: 0.8f
            drawRect(
                color = DesktopColors.AstroTwilightAstro,
                topLeft = Offset(astroDawn * size.width, 0f),
                size = Size(((astroDusk - astroDawn) * size.width).coerceAtLeast(0f), size.height),
            )
            val nautDawn = fracOf(sun.nauticalDawnMillis) ?: 0.22f
            val nautDusk = fracOf(sun.nauticalDuskMillis) ?: 0.78f
            drawRect(
                color = DesktopColors.AstroTwilightNautical,
                topLeft = Offset(nautDawn * size.width, 0f),
                size = Size(((nautDusk - nautDawn) * size.width).coerceAtLeast(0f), size.height),
            )
            val civilDawn = fracOf(sun.civilDawnMillis) ?: 0.24f
            val civilDusk = fracOf(sun.civilDuskMillis) ?: 0.76f
            drawRect(
                color = DesktopColors.AstroBlueHour,
                topLeft = Offset(civilDawn * size.width, 0f),
                size = Size(((civilDusk - civilDawn) * size.width).coerceAtLeast(0f), size.height),
            )
            val rise = fracOf(sun.riseMillis) ?: 0.25f
            val set = fracOf(sun.setMillis) ?: 0.75f
            drawRect(
                color = DesktopColors.AstroGoldenHour,
                topLeft = Offset((rise - 0.02f).coerceAtLeast(0f) * size.width, 0f),
                size = Size(((set - rise + 0.04f) * size.width).coerceAtLeast(0f), size.height),
            )
            drawRect(
                color = Color(0xFFF6C868),
                topLeft = Offset((rise + 0.025f) * size.width, 0f),
                size = Size(((set - rise - 0.05f) * size.width).coerceAtLeast(0f), size.height),
            )
            // Current time cursor
            val curX = nowFrac * size.width
            drawLine(
                color = Color.White,
                start = Offset(curX, 0f),
                end = Offset(curX, size.height),
                strokeWidth = 3f,
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("00:00", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
            Text("06:00", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
            Text("12:00", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
            Text("18:00", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
            Text("24:00", style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
        }
    }
}

@Composable
fun SolarArcCanvas(
    samples: List<SunArcSample>,
    selectedIndex: Int,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val horizonY = h * 0.56f

        // Layered twilight/Golden/Blue Hour band background beneath horizon
        drawRect(
            color = DesktopColors.AstroBackgroundDeep,
            topLeft = Offset(0f, horizonY),
            size = Size(w, h - horizonY),
        )
        if (samples.size >= 2) {
            val stepW = w / samples.size.toFloat()
            samples.forEachIndexed { idx, sample ->
                val bandColor = when {
                    sample.altitude >= 6.0 -> Color(0xFF17273D)
                    sample.altitude >= -4.0 -> DesktopColors.AstroGoldenHour.copy(alpha = 0.28f)
                    sample.altitude >= -6.0 -> DesktopColors.AstroBlueHour.copy(alpha = 0.30f)
                    sample.altitude >= -12.0 -> DesktopColors.AstroTwilightNautical.copy(alpha = 0.35f)
                    sample.altitude >= -18.0 -> DesktopColors.AstroTwilightAstro.copy(alpha = 0.45f)
                    else -> Color.Transparent
                }
                if (bandColor != Color.Transparent) {
                    drawRect(
                        color = bandColor,
                        topLeft = Offset(idx * stepW, horizonY),
                        size = Size(stepW + 1f, h - horizonY),
                    )
                }
            }
        }
        // Horizon line (0 deg)
        drawLine(
            color = DesktopColors.AstroHorizon,
            start = Offset(0f, horizonY),
            end = Offset(w, horizonY),
            strokeWidth = 2f,
        )
        // Golden hour +6 deg and Blue hour -4/-6 deg guides
        val goldenY = horizonY - (6f / 90f) * (h * 0.48f)
        val blueY = horizonY - (-4f / 90f) * (h * 0.48f)
        drawLine(
            color = DesktopColors.AstroGoldenHour.copy(alpha = 0.45f),
            start = Offset(0f, goldenY),
            end = Offset(w, goldenY),
            strokeWidth = 1.2f,
        )
        drawLine(
            color = DesktopColors.AstroBlueHour.copy(alpha = 0.4f),
            start = Offset(0f, blueY),
            end = Offset(w, blueY),
            strokeWidth = 1.1f,
        )

        if (samples.size < 2) return@Canvas

        fun mapPoint(index: Int, altDeg: Double): Offset {
            val x = (index.toFloat() / samples.lastIndex.toFloat()) * w
            val normAlt = (altDeg.toFloat().coerceIn(-75f, 90f)) / 90f
            val y = horizonY - normAlt * (h * 0.48f)
            return Offset(x, y)
        }

        val path = Path()
        samples.forEachIndexed { idx, sample ->
            val p = mapPoint(idx, sample.altitude)
            if (idx == 0) path.moveTo(p.x, p.y) else path.lineTo(p.x, p.y)
        }
        drawPath(
            path = path,
            color = DesktopColors.AstroSunAmber,
            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
        )

        val currentSample = samples.getOrNull(selectedIndex.coerceIn(0, samples.lastIndex)) ?: return@Canvas
        val dot = mapPoint(selectedIndex.coerceIn(0, samples.lastIndex), currentSample.altitude)
        drawLine(
            color = DesktopColors.AstroStarWhite.copy(alpha = 0.35f),
            start = Offset(dot.x, 0f),
            end = Offset(dot.x, h),
            strokeWidth = 1.5f,
        )
        drawCircle(color = DesktopColors.AstroGoldenHour.copy(alpha = 0.28f), radius = 14f, center = dot)
        drawCircle(color = DesktopColors.AstroSunAmber, radius = 7f, center = dot)
    }
}

@Composable
fun MoonPhaseCanvas(
    phaseOrdinal: Int,
    illuminationFraction: Double,
    modifier: Modifier = Modifier,
) {
    val litFraction = illuminationFraction.coerceIn(0.0, 1.0).toFloat()
    val isWaning = phaseOrdinal >= 4

    Canvas(modifier = modifier) {
        val radius = size.minDimension / 2f * 0.88f
        val center = Offset(size.width / 2f, size.height / 2f)

        // Unlit base disc
        drawCircle(color = Color(0xFF1A2538), radius = radius, center = center)
        drawCircle(color = DesktopColors.AstroBorder, radius = radius, center = center, style = Stroke(width = 1.5f))

        if (litFraction <= 0.02f) return@Canvas
        if (litFraction >= 0.98f) {
            drawCircle(color = DesktopColors.AstroMoonGold, radius = radius * 0.97f, center = center)
            return@Canvas
        }

        // Parametric crescent / gibbous silhouette across horizontal slices for clean anti-aliased rendering
        val k = 1f - 2f * litFraction // +1 near new moon, 0 at quarter, -1 near full
        val steps = 36
        for (i in -steps until steps) {
            val yNorm = i.toFloat() / steps.toFloat()
            val y = center.y + yNorm * radius * 0.96f
            val xCircle = kotlin.math.sqrt((1f - yNorm * yNorm).coerceAtLeast(0f)) * radius * 0.96f
            val xTerminator = xCircle * kotlin.math.abs(k)
            val leftX: Float
            val rightX: Float
            if (!isWaning) {
                rightX = center.x + xCircle
                leftX = if (k >= 0f) center.x + xTerminator else center.x - xTerminator
            } else {
                leftX = center.x - xCircle
                rightX = if (k >= 0f) center.x - xTerminator else center.x + xTerminator
            }
            if (rightX > leftX) {
                drawLine(
                    color = DesktopColors.AstroMoonGold,
                    start = Offset(leftX, y),
                    end = Offset(rightX, y),
                    strokeWidth = (radius * 2f / steps) + 1f,
                )
            }
        }
    }
}

@Composable
fun SolarPhasePill(
    phaseName: String,
    lang: AppLanguage,
) {
    val (bg, fg) = when (phaseName) {
        "Golden Hour" -> DesktopColors.AstroGoldenHour to Color(0xFF1F1400)
        "Blue Hour" -> DesktopColors.AstroBlueHour to Color.White
        "Day" -> Color(0xFFFFFDE7) to Color(0xFF1F1C14)
        "Civil Twilight" -> DesktopColors.AstroTwilightCivil to Color(0xFF0A1424)
        "Nautical Twilight" -> DesktopColors.AstroTwilightNautical to Color.White
        "Astronomical Twilight" -> DesktopColors.AstroTwilightAstro to Color.White
        else -> DesktopColors.AstroBackgroundMid to DesktopColors.AstroStarWhite
    }
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = bg,
        border = BorderStroke(1.dp, DesktopColors.AstroBorder),
    ) {
        Text(
            text = DesktopStrings.solarPhaseLabel(phaseName, lang),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = fg,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun AstroStatBlock(label: String, value: String, accent: Color) {
    Column(horizontalAlignment = Alignment.End) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = DesktopColors.AstroMuted)
        Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFamily = FontFamily.Monospace), color = accent)
    }
}

@Composable
private fun AstroKeyValueRow(
    label: String,
    value: String,
    valueColor: Color = DesktopColors.AstroStarWhite,
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = DesktopColors.AstroMuted)
        Text(
            value,
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = FontFamily.Monospace),
            color = valueColor,
            fontWeight = FontWeight.Medium,
        )
    }
}
