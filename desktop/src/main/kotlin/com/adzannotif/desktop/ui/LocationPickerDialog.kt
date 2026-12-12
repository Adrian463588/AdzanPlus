@file:OptIn(ExperimentalComposeUiApi::class)

package com.adzannotif.desktop.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.adzannotif.desktop.data.GeocodeOutcome
import com.adzannotif.desktop.data.NominatimGeocoder
import com.adzannotif.desktop.data.OfflineTimezoneResolver
import com.adzannotif.desktop.data.OsmTileRepository
import com.adzannotif.desktop.data.ResolvedPlace
import com.adzannotif.desktop.data.SlippyMapMath
import com.adzannotif.desktop.data.TileLoadResult
import com.adzannotif.desktop.platform.DesktopGeolocationResult
import com.adzannotif.desktop.platform.DesktopOs
import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import com.adzannotif.shared.domain.SharedLocationInfo
import com.adzannotif.shared.domain.SharedThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.roundToInt

private enum class LocationPickerMode {
    MAP_GPS,
    OFFLINE_CITIES,
    MANUAL,
}

private sealed interface GpsBannerState {
    data class PermissionDenied(val guidance: String) : GpsBannerState
    data object TimedOut : GpsBannerState
    data class Unavailable(val reason: String) : GpsBannerState
}

@Composable
fun LocationPickerDialog(
    currentLocation: SharedLocationInfo?,
    language: AppLanguage,
    themeMode: SharedThemeMode,
    geocoder: NominatimGeocoder,
    tileRepository: OsmTileRepository,
    onDetectGps: suspend () -> DesktopGeolocationResult,
    onOpenOsLocationSettings: () -> Boolean,
    onDismiss: () -> Unit,
    onSelectCity: (SharedLocationInfo) -> Unit,
    onSaveMapLocation: (
        name: String,
        country: String,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        timeZoneId: String,
        isAutoDetected: Boolean,
    ) -> Unit,
    os: DesktopOs = DesktopOs.detect(),
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        LocationPickerContent(
            currentLocation = currentLocation,
            language = language,
            themeMode = themeMode,
            geocoder = geocoder,
            tileRepository = tileRepository,
            onDetectGps = onDetectGps,
            onOpenOsLocationSettings = onOpenOsLocationSettings,
            onDismiss = onDismiss,
            onSelectCity = onSelectCity,
            onSaveMapLocation = onSaveMapLocation,
            os = os,
        )
    }
}

@Composable
fun LocationPickerContent(
    currentLocation: SharedLocationInfo?,
    language: AppLanguage,
    themeMode: SharedThemeMode,
    geocoder: NominatimGeocoder,
    tileRepository: OsmTileRepository,
    onDetectGps: suspend () -> DesktopGeolocationResult,
    onOpenOsLocationSettings: () -> Boolean,
    onDismiss: () -> Unit,
    onSelectCity: (SharedLocationInfo) -> Unit,
    onSaveMapLocation: (
        name: String,
        country: String,
        latitude: Double,
        longitude: Double,
        elevation: Double,
        timeZoneId: String,
        isAutoDetected: Boolean,
    ) -> Unit,
    os: DesktopOs = DesktopOs.detect(),
    modifier: Modifier = Modifier.width(780.dp).heightIn(min = 560.dp, max = 660.dp),
) {
    val isId = language == AppLanguage.INDONESIAN
    val systemDark = isSystemInDarkTheme()
    val isDark = when (themeMode) {
        SharedThemeMode.DARK -> true
        SharedThemeMode.LIGHT -> false
        SharedThemeMode.SYSTEM -> systemDark
    }

    val initialLat = currentLocation?.latitude ?: -7.7956
    val initialLon = currentLocation?.longitude ?: 110.3695
    val initialName = currentLocation?.name ?: "Yogyakarta"
    val initialCountry = currentLocation?.country ?: "Indonesia"
    val initialTz = currentLocation?.timeZoneId ?: OfflineTimezoneResolver.resolve(initialLat, initialLon)

    var mode by remember { mutableStateOf(LocationPickerMode.MAP_GPS) }
    var searchQuery by remember { mutableStateOf("") }
    var skipNextSearchDebounce by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf<List<ResolvedPlace>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var isReverseGeocoding by remember { mutableStateOf(false) }
    var isDetectingGps by remember { mutableStateOf(false) }

    var centerLat by remember { mutableStateOf(initialLat) }
    var centerLon by remember { mutableStateOf(initialLon) }
    var zoom by remember { mutableIntStateOf(if (currentLocation != null) 14 else 13) }
    var pinLat by remember { mutableStateOf(initialLat) }
    var pinLon by remember { mutableStateOf(initialLon) }
    var resolvedName by remember { mutableStateOf(initialName) }
    var resolvedCountry by remember { mutableStateOf(initialCountry) }
    var resolvedElevation by remember { mutableStateOf(currentLocation?.elevation ?: 0.0) }
    var resolvedTz by remember { mutableStateOf(initialTz) }
    var isAutoDetected by remember { mutableStateOf(currentLocation?.isAutoDetected ?: false) }
    var gpsAccuracyMeters by remember { mutableStateOf<Double?>(null) }
    var gpsSourceLabel by remember { mutableStateOf<String?>(null) }

    var reverseNonce by remember { mutableIntStateOf(0) }
    var isOffline by remember { mutableStateOf(false) }
    var rateLimitNotice by remember { mutableStateOf(false) }
    var gpsBanner by remember { mutableStateOf<GpsBannerState?>(null) }

    // Manual & offline filter states synced cleanly with map pin
    var offlineQuery by remember { mutableStateOf("") }
    var manualName by remember { mutableStateOf(initialName) }
    var manualCountry by remember { mutableStateOf(initialCountry) }
    var manualLat by remember { mutableStateOf(String.format(Locale.US, "%.6f", initialLat)) }
    var manualLon by remember { mutableStateOf(String.format(Locale.US, "%.6f", initialLon)) }
    var manualEl by remember { mutableStateOf(resolvedElevation.roundToInt().toString()) }
    var manualTz by remember { mutableStateOf(initialTz) }
    var manualError by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()

    fun syncManualFields(
        name: String,
        country: String,
        lat: Double,
        lon: Double,
        elev: Double,
        tz: String,
    ) {
        manualName = name
        manualCountry = country
        manualLat = String.format(Locale.US, "%.6f", lat)
        manualLon = String.format(Locale.US, "%.6f", lon)
        manualEl = elev.roundToInt().toString()
        manualTz = tz
        manualError = null
    }

    fun applyOfflineFallbackPlace(lat: Double, lon: Double) {
        val closest = OfflineCityCatalog.findClosest(lat, lon)
        val fallbackLabel = "${closest.name} (${String.format(Locale.US, "%.4f, %.4f", lat, lon)})"
        val fallbackTz = OfflineTimezoneResolver.resolve(lat, lon)
        resolvedName = fallbackLabel
        resolvedCountry = closest.country
        resolvedTz = fallbackTz
        syncManualFields(fallbackLabel, closest.country, lat, lon, resolvedElevation, fallbackTz)
    }

    // Debounced online address / neighborhood search
    LaunchedEffect(searchQuery, language) {
        val q = searchQuery.trim()
        if (skipNextSearchDebounce) {
            skipNextSearchDebounce = false
            return@LaunchedEffect
        }
        if (q.length < 2) {
            searchResults = emptyList()
            isSearching = false
            return@LaunchedEffect
        }
        isSearching = true
        delay(450L)
        when (val outcome = geocoder.search(q, language)) {
            is GeocodeOutcome.Success -> {
                isOffline = false
                rateLimitNotice = false
                searchResults = outcome.value
            }
            is GeocodeOutcome.RateLimited -> {
                rateLimitNotice = true
                searchResults = emptyList()
            }
            is GeocodeOutcome.OfflineOrUnreachable -> {
                isOffline = true
                searchResults = emptyList()
            }
            is GeocodeOutcome.Error -> {
                searchResults = emptyList()
            }
        }
        isSearching = false
    }

    // Reverse geocoding when pin is dropped, dragged, or GPS lock arrives
    LaunchedEffect(reverseNonce) {
        if (reverseNonce == 0) return@LaunchedEffect
        isReverseGeocoding = true
        val targetLat = pinLat
        val targetLon = pinLon
        when (val outcome = geocoder.reverse(targetLat, targetLon, language)) {
            is GeocodeOutcome.Success -> {
                isOffline = false
                rateLimitNotice = false
                val place = outcome.value
                resolvedName = place.shortLabel
                resolvedCountry = place.country ?: resolvedCountry
                resolvedTz = place.suggestedTimezoneId
                syncManualFields(resolvedName, resolvedCountry, targetLat, targetLon, resolvedElevation, resolvedTz)
            }
            is GeocodeOutcome.RateLimited -> {
                rateLimitNotice = true
                applyOfflineFallbackPlace(targetLat, targetLon)
            }
            is GeocodeOutcome.OfflineOrUnreachable -> {
                isOffline = true
                applyOfflineFallbackPlace(targetLat, targetLon)
            }
            is GeocodeOutcome.Error -> {
                applyOfflineFallbackPlace(targetLat, targetLon)
            }
        }
        isReverseGeocoding = false
    }

    fun triggerGpsDetection() {
        if (isDetectingGps) return
        gpsBanner = null
        isDetectingGps = true
        scope.launch {
            val result = withContext(Dispatchers.IO) { onDetectGps() }
            isDetectingGps = false
            when (result) {
                is DesktopGeolocationResult.Success -> {
                    pinLat = result.latitude
                    pinLon = result.longitude
                    centerLat = result.latitude
                    centerLon = result.longitude
                    zoom = 15
                    gpsAccuracyMeters = result.accuracyMeters
                    gpsSourceLabel = result.source
                    isAutoDetected = true
                    resolvedTz = OfflineTimezoneResolver.resolve(result.latitude, result.longitude)
                    resolvedName = String.format(Locale.US, "%.4f, %.4f", result.latitude, result.longitude)
                    syncManualFields(resolvedName, resolvedCountry, pinLat, pinLon, resolvedElevation, resolvedTz)
                    reverseNonce += 1
                }
                is DesktopGeolocationResult.PermissionDenied -> {
                    gpsBanner = GpsBannerState.PermissionDenied(result.guidance)
                }
                is DesktopGeolocationResult.TimedOut -> {
                    gpsBanner = GpsBannerState.TimedOut
                }
                is DesktopGeolocationResult.Unavailable -> {
                    gpsBanner = GpsBannerState.Unavailable(result.reason)
                }
            }
        }
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = modifier,
    ) {
            Column(
                modifier = Modifier.fillMaxSize().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Header: Title + connection badge + mode tabs + Close
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = if (isId) "Pilih Lokasi" else "Choose Location",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isOffline) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            },
                        ) {
                            Text(
                                text = when {
                                    isOffline -> if (isId) "Mode Offline" else "Offline Mode"
                                    isAutoDetected -> if (isId) "GPS Aktif" else "GPS Active"
                                    else -> if (isId) "Peta Online & GPS" else "Online Map & GPS"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isOffline) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        ) {
                            Row(
                                modifier = Modifier.padding(3.dp),
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                listOf(
                                    LocationPickerMode.MAP_GPS to (if (isId) "Peta & GPS" else "Map & GPS"),
                                    LocationPickerMode.OFFLINE_CITIES to (if (isId) "Kota Offline" else "Offline Cities"),
                                    LocationPickerMode.MANUAL to "Manual",
                                ).forEach { (tabMode, title) ->
                                    val selected = mode == tabMode
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        onClick = { mode = tabMode },
                                    ) {
                                        Text(
                                            text = title,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Rounded.Close, contentDescription = if (isId) "Tutup" else "Close")
                        }
                    }
                }

                when (mode) {
                    LocationPickerMode.MAP_GPS -> {
                        // Search bar + OS Location Services ("Use My Location")
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                                trailingIcon = {
                                    when {
                                        isSearching -> CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                        searchQuery.isNotEmpty() -> IconButton(onClick = {
                                            searchQuery = ""
                                            searchResults = emptyList()
                                        }) {
                                            Icon(Icons.Rounded.Clear, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                        }
                                    }
                                },
                                placeholder = {
                                    Text(
                                        if (isId) "Cari kelurahan, kecamatan, atau kota (mis. Terban, Yogyakarta)"
                                        else "Search neighborhood, sub-district, or city (e.g. Terban, Yogyakarta)",
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )

                            OutlinedButton(
                                onClick = { triggerGpsDetection() },
                                enabled = !isDetectingGps,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            ) {
                                if (isDetectingGps) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isId) "Mendeteksi GPS..." else "Locating...")
                                } else {
                                    Icon(Icons.Rounded.MyLocation, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(8.dp))
                                    Text(if (isId) "Gunakan Lokasi Saya" else "Use My Location")
                                }
                            }
                        }

                        // Offline / Rate-limit / OS GPS banners (only displayed when triggered)
                        gpsBanner?.let { banner ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(
                                            Icons.Rounded.WarningAmber,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                        Text(
                                            text = when (banner) {
                                                is GpsBannerState.PermissionDenied ->
                                                    if (isId) {
                                                        when (os) {
                                                            DesktopOs.LINUX -> "Layanan lokasi Ubuntu nonaktif. Aktifkan di Settings -> Privacy -> Location Services."
                                                            DesktopOs.MACOS -> "Izin lokasi macOS nonaktif. Aktifkan di System Settings -> Privacy -> Location Services."
                                                            DesktopOs.WINDOWS -> "Izin lokasi Windows nonaktif. Aktifkan di Settings -> Privacy & security -> Location."
                                                        }
                                                    } else {
                                                        banner.guidance
                                                    }
                                                GpsBannerState.TimedOut ->
                                                    if (isId) {
                                                        "Waktu deteksi lokasi habis. Coba lagi atau pilih di peta."
                                                    } else {
                                                        when (os) {
                                                            DesktopOs.LINUX -> "Ubuntu location request timed out. Retry or search on the map."
                                                            DesktopOs.MACOS -> "macOS location request timed out. Retry or search on the map."
                                                            DesktopOs.WINDOWS -> "Windows location request timed out. Retry or search on the map."
                                                        }
                                                    }
                                                is GpsBannerState.Unavailable ->
                                                    if (isId) "Sensor lokasi tidak tersedia (${banner.reason}). Gunakan peta atau daftar kota offline."
                                                    else "Location hardware unavailable (${banner.reason}). Search on the map or choose an offline city."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                        if (banner is GpsBannerState.PermissionDenied) {
                                            TextButton(onClick = { onOpenOsLocationSettings() }) {
                                                Text(if (isId) "Buka Pengaturan Lokasi" else "Open Location Settings")
                                            }
                                        } else {
                                            TextButton(onClick = { triggerGpsDetection() }) {
                                                Text(if (isId) "Coba Lagi" else "Retry")
                                            }
                                        }
                                        TextButton(onClick = { gpsBanner = null }) {
                                            Text(if (isId) "Tutup" else "Dismiss")
                                        }
                                    }
                                }
                            }
                        }

                        if (isOffline) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Icon(Icons.Rounded.CloudOff, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = if (isId) {
                                                "Koneksi peta tidak tersedia. Peta tersimpan, ${OfflineCityCatalog.allCities.size} kota offline, dan koordinat manual tetap siap digunakan."
                                            } else {
                                                "Map search is offline. Cached tiles, ${OfflineCityCatalog.allCities.size} offline cities, and manual coordinates remain ready."
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        TextButton(onClick = { mode = LocationPickerMode.OFFLINE_CITIES }) {
                                            Text(if (isId) "${OfflineCityCatalog.allCities.size} Kota Offline" else "Offline Cities")
                                        }
                                        TextButton(onClick = { mode = LocationPickerMode.MANUAL }) {
                                            Text("Manual")
                                        }
                                    }
                                }
                            }
                        } else if (rateLimitNotice) {
                            Text(
                                text = if (isId) "Permintaan alamat dibatasi sementara; koordinat tetap akurat dan dapat digunakan."
                                else "Geocoding service busy; exact map coordinates remain ready to use.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                        }

                        // Map viewport + optional search dropdown overlay
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            InteractiveSlippyMapViewport(
                                centerLat = centerLat,
                                centerLon = centerLon,
                                zoom = zoom,
                                pinLat = pinLat,
                                pinLon = pinLon,
                                pinLabel = resolvedName,
                                accuracyMeters = gpsAccuracyMeters,
                                gpsSource = gpsSourceLabel,
                                isDark = isDark,
                                isId = isId,
                                tileRepository = tileRepository,
                                onCenterChange = { lat, lon ->
                                    centerLat = lat
                                    centerLon = lon
                                },
                                onZoomChange = { newZoom, newCenterLat, newCenterLon ->
                                    zoom = newZoom
                                    centerLat = newCenterLat
                                    centerLon = newCenterLon
                                },
                                onPinMoved = { lat, lon, triggerReverse ->
                                    pinLat = lat
                                    pinLon = lon
                                    isAutoDetected = false
                                    gpsAccuracyMeters = null
                                    gpsSourceLabel = null
                                    resolvedTz = OfflineTimezoneResolver.resolve(lat, lon)
                                    syncManualFields(resolvedName, resolvedCountry, lat, lon, resolvedElevation, resolvedTz)
                                    if (triggerReverse) {
                                        reverseNonce += 1
                                    }
                                },
                                onCenterOnPin = {
                                    centerLat = pinLat
                                    centerLon = pinLon
                                },
                                onOfflineSignal = { offline ->
                                    isOffline = offline
                                },
                            )

                            // Nominatim search results panel floating cleanly below toolbar
                            if (searchResults.isNotEmpty()) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    shadowElevation = 6.dp,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(max = 210.dp)
                                        .align(Alignment.TopCenter),
                                ) {
                                    LazyColumn(
                                        modifier = Modifier.fillMaxWidth().padding(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        items(searchResults) { place ->
                                            Surface(
                                                modifier = Modifier.fillMaxWidth(),
                                                shape = RoundedCornerShape(8.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                                                onClick = {
                                                    skipNextSearchDebounce = true
                                                    searchQuery = place.shortLabel
                                                    searchResults = emptyList()
                                                    pinLat = place.latitude
                                                    pinLon = place.longitude
                                                    centerLat = place.latitude
                                                    centerLon = place.longitude
                                                    zoom = 15
                                                    resolvedName = place.shortLabel
                                                    resolvedCountry = place.country ?: resolvedCountry
                                                    resolvedTz = place.suggestedTimezoneId
                                                    isAutoDetected = false
                                                    gpsAccuracyMeters = null
                                                    gpsSourceLabel = null
                                                    syncManualFields(
                                                        resolvedName,
                                                        resolvedCountry,
                                                        pinLat,
                                                        pinLon,
                                                        resolvedElevation,
                                                        resolvedTz,
                                                    )
                                                },
                                            ) {
                                                Row(
                                                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically,
                                                ) {
                                                    Row(
                                                        modifier = Modifier.weight(1f),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                    ) {
                                                        Icon(
                                                            Icons.Rounded.LocationOn,
                                                            contentDescription = null,
                                                            tint = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.size(18.dp),
                                                        )
                                                        Column {
                                                            Text(
                                                                text = place.shortLabel,
                                                                style = MaterialTheme.typography.bodyMedium,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                            Text(
                                                                text = place.displayName,
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                            )
                                                        }
                                                    }
                                                    Spacer(Modifier.width(8.dp))
                                                    Text(
                                                        text = String.format(Locale.US, "%.4f, %.4f", place.latitude, place.longitude),
                                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Bottom resolved address + Confirm bar
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f).padding(end = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(3.dp),
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Text(
                                            text = resolvedName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        if (isReverseGeocoding) {
                                            CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                        }
                                    }
                                    val gpsTag = when (os) {
                                        DesktopOs.LINUX -> gpsSourceLabel ?: "Ubuntu GPS"
                                        DesktopOs.MACOS -> gpsSourceLabel ?: "macOS GPS"
                                        DesktopOs.WINDOWS -> "Windows GPS"
                                    }
                                    val sourceTag = when {
                                        gpsAccuracyMeters != null -> "$gpsTag ±${gpsAccuracyMeters!!.roundToInt()} m"
                                        isAutoDetected -> if (isId) "GPS Tersimpan" else "Saved GPS"
                                        isOffline -> if (isId) "Mode Offline" else "Offline fallback"
                                        else -> if (isId) "Pin peta" else "Map pin"
                                    }
                                    Text(
                                        text = "${String.format(Locale.US, "%.4f, %.4f", pinLat, pinLon)}  •  $resolvedTz  •  $sourceTag",
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = FontFamily.Monospace),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedButton(onClick = onDismiss) {
                                        Text(if (isId) "Batal" else "Cancel")
                                    }
                                    Button(
                                        onClick = {
                                            onSaveMapLocation(
                                                resolvedName,
                                                resolvedCountry,
                                                pinLat,
                                                pinLon,
                                                resolvedElevation,
                                                resolvedTz,
                                                isAutoDetected,
                                            )
                                        },
                                    ) {
                                        Text(if (isId) "Gunakan Lokasi Ini" else "Use This Location")
                                    }
                                }
                            }
                        }
                    }

                    LocationPickerMode.OFFLINE_CITIES -> {
                        val filtered = remember(offlineQuery) { OfflineCityCatalog.search(offlineQuery) }
                        OutlinedTextField(
                            value = offlineQuery,
                            onValueChange = { offlineQuery = it },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            placeholder = {
                                Text(
                                    if (isId) "Cari 98 kota, negara, atau zona waktu..."
                                    else "Search 98 offline cities, country, or timezone...",
                                )
                            },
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
                    }

                    LocationPickerMode.MANUAL -> {
                        Column(
                            modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (isId) {
                                    "Masukkan koordinat geografis persis untuk perhitungan hisab dan observatorium lokal."
                                } else {
                                    "Enter exact coordinates and IANA timezone for local prayer and observatory calculations."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = manualName,
                                    onValueChange = { manualName = it; manualError = null },
                                    label = { Text(if (isId) "Nama Lokasi / Kelurahan" else "Place / Neighborhood Name") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.4f),
                                )
                                OutlinedTextField(
                                    value = manualCountry,
                                    onValueChange = { manualCountry = it; manualError = null },
                                    label = { Text(if (isId) "Negara" else "Country") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = manualLat,
                                    onValueChange = { manualLat = it; manualError = null },
                                    label = { Text("Latitude (-90..90)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = manualLon,
                                    onValueChange = { manualLon = it; manualError = null },
                                    label = { Text("Longitude (-180..180)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = manualEl,
                                    onValueChange = { manualEl = it },
                                    label = { Text(if (isId) "Elevasi (m)" else "Elevation (m)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1f),
                                )
                                OutlinedTextField(
                                    value = manualTz,
                                    onValueChange = { manualTz = it; manualError = null },
                                    label = { Text("IANA Timezone (e.g. Asia/Jakarta)") },
                                    singleLine = true,
                                    modifier = Modifier.weight(1.5f),
                                )
                            }
                            manualError?.let { err ->
                                Text(err, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                            }
                            Spacer(Modifier.height(4.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = onDismiss) {
                                    Text(if (isId) "Batal" else "Cancel")
                                }
                                Button(
                                    onClick = {
                                        val lat = manualLat.toDoubleOrNull()
                                        val lon = manualLon.toDoubleOrNull()
                                        val el = manualEl.toDoubleOrNull() ?: 0.0
                                        when {
                                            manualName.isBlank() -> manualError =
                                                if (isId) "Nama lokasi wajib diisi." else "Place name is required."
                                            lat == null || lat !in -90.0..90.0 -> manualError =
                                                if (isId) "Latitude harus antara -90 hingga 90." else "Enter a valid latitude (-90 to 90)."
                                            lon == null || lon !in -180.0..180.0 -> manualError =
                                                if (isId) "Longitude harus antara -180 hingga 180." else "Enter a valid longitude (-180 to 180)."
                                            runCatching { kotlinx.datetime.TimeZone.of(manualTz.trim()) }.isFailure -> manualError =
                                                if (isId) "Zona waktu IANA tidak valid." else "Invalid IANA timezone ID."
                                            else -> onSaveMapLocation(
                                                manualName.trim(),
                                                manualCountry.trim().ifEmpty { "Indonesia" },
                                                lat,
                                                lon,
                                                el,
                                                manualTz.trim(),
                                                false,
                                            )
                                        }
                                    },
                                ) {
                                    Text(if (isId) "Simpan Koordinat" else "Save Coordinates")
                                }
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun InteractiveSlippyMapViewport(
    centerLat: Double,
    centerLon: Double,
    zoom: Int,
    pinLat: Double,
    pinLon: Double,
    pinLabel: String,
    accuracyMeters: Double?,
    gpsSource: String?,
    isDark: Boolean,
    isId: Boolean,
    tileRepository: OsmTileRepository,
    onCenterChange: (Double, Double) -> Unit,
    onZoomChange: (Int, Double, Double) -> Unit,
    onPinMoved: (lat: Double, lon: Double, triggerReverse: Boolean) -> Unit,
    onCenterOnPin: () -> Unit,
    onOfflineSignal: (Boolean) -> Unit,
) {
    val loadedTiles = remember { mutableStateMapOf<String, ImageBitmap>() }
    val density = LocalDensity.current
    val tileColorFilter = remember(isDark) {
        if (!isDark) {
            null
        } else {
            // Invert lightness while applying 180deg hue rotation so OSM rivers remain cool dark blue and parks dark emerald.
            val scale = -0.86f
            val r00 = (2.0f * 0.213f - 1.0f) * scale
            val r01 = (2.0f * 0.715f) * scale
            val r02 = (2.0f * 0.072f) * scale
            val r10 = (2.0f * 0.213f) * scale
            val r11 = (2.0f * 0.715f - 1.0f) * scale
            val r12 = (2.0f * 0.072f) * scale
            val r20 = (2.0f * 0.213f) * scale
            val r21 = (2.0f * 0.715f) * scale
            val r22 = (2.0f * 0.072f - 1.0f) * scale
            ColorFilter.colorMatrix(
                ColorMatrix(
                    floatArrayOf(
                        r00, r01, r02, 0f, 232f,
                        r10, r11, r12, 0f, 236f,
                        r20, r21, r22, 0f, 240f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                ),
            )
        }
    }

    val currentCenterLat by rememberUpdatedState(centerLat)
    val currentCenterLon by rememberUpdatedState(centerLon)
    val currentPinLat by rememberUpdatedState(pinLat)
    val currentPinLon by rememberUpdatedState(pinLon)
    val currentZoom by rememberUpdatedState(zoom)

    val mapBg = if (isDark) DesktopColors.AstroBackgroundMid else Color(0xFFE7EFEA)
    val gridColor = if (isDark) DesktopColors.AstroBorder.copy(alpha = 0.55f) else Color(0xFFB7C9BF).copy(alpha = 0.65f)
    val pinPrimary = if (isDark) DesktopColors.DarkPrimary else DesktopColors.LightPrimary
    val pinContrast = if (isDark) DesktopColors.DarkOnPrimary else Color.White

    Surface(
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        color = mapBg,
        modifier = Modifier.fillMaxSize(),
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(14.dp))) {
            val viewportSize = IntSize(constraints.maxWidth, constraints.maxHeight)
            val currentViewportSize by rememberUpdatedState(viewportSize)

            val visibleTiles = remember(centerLat, centerLon, zoom, viewportSize) {
                SlippyMapMath.tilesForViewport(
                    centerLat = centerLat,
                    centerLon = centerLon,
                    zoom = zoom,
                    viewportWidthPx = viewportSize.width.toFloat(),
                    viewportHeightPx = viewportSize.height.toFloat(),
                )
            }

            LaunchedEffect(visibleTiles) {
                if (visibleTiles.isEmpty()) return@LaunchedEffect
                coroutineScope {
                    visibleTiles.forEach { tile ->
                        val key = "${tile.z}_${tile.x}_${tile.y}"
                        if (loadedTiles.containsKey(key)) return@forEach
                        tileRepository.getCachedInMemory(tile.z, tile.x, tile.y)?.let { cached ->
                            loadedTiles[key] = cached
                            return@forEach
                        }
                        launch {
                            when (val res = tileRepository.loadTile(tile.z, tile.x, tile.y)) {
                                is TileLoadResult.Loaded -> {
                                    loadedTiles[key] = res.bitmap
                                    if (!res.fromCache) {
                                        onOfflineSignal(false)
                                    }
                                }
                                is TileLoadResult.Offline -> {
                                    onOfflineSignal(true)
                                }
                                is TileLoadResult.Failed -> Unit
                            }
                        }
                    }
                }
            }

            var draggingPin by remember { mutableStateOf(false) }

            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .onPointerEvent(PointerEventType.Scroll) { event ->
                        val change = event.changes.firstOrNull() ?: return@onPointerEvent
                        val deltaY = change.scrollDelta.y
                        if (abs(deltaY) > 0.01f && currentViewportSize.width > 0) {
                            val nextZoom = (if (deltaY < 0f) currentZoom + 1 else currentZoom - 1)
                                .coerceIn(SlippyMapMath.MIN_ZOOM, SlippyMapMath.MAX_ZOOM)
                            if (nextZoom != currentZoom) {
                                val (nLat, nLon) = SlippyMapMath.zoomKeepingCursorFixed(
                                    cursorX = change.position.x,
                                    cursorY = change.position.y,
                                    centerLat = currentCenterLat,
                                    centerLon = currentCenterLon,
                                    oldZoom = currentZoom,
                                    newZoom = nextZoom,
                                    viewportWidthPx = currentViewportSize.width.toFloat(),
                                    viewportHeightPx = currentViewportSize.height.toFloat(),
                                )
                                onZoomChange(nextZoom, nLat, nLon)
                            }
                            change.consume()
                        }
                    }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            if (currentViewportSize.width <= 0 || currentViewportSize.height <= 0) return@detectTapGestures
                            val (tLat, tLon) = SlippyMapMath.screenOffsetToLatLon(
                                screenX = offset.x,
                                screenY = offset.y,
                                centerLat = currentCenterLat,
                                centerLon = currentCenterLon,
                                zoom = currentZoom,
                                viewportWidthPx = currentViewportSize.width.toFloat(),
                                viewportHeightPx = currentViewportSize.height.toFloat(),
                            )
                            onPinMoved(tLat, tLon, true)
                        }
                    }
                    .pointerInput(Unit) {
                        val pinHitRadiusPx = with(density) { 28.dp.toPx() }
                        detectDragGestures(
                            onDragStart = { downPos ->
                                val (px, py) = SlippyMapMath.latLonToScreenOffset(
                                    lat = currentPinLat,
                                    lon = currentPinLon,
                                    centerLat = currentCenterLat,
                                    centerLon = currentCenterLon,
                                    zoom = currentZoom,
                                    viewportWidthPx = currentViewportSize.width.toFloat(),
                                    viewportHeightPx = currentViewportSize.height.toFloat(),
                                )
                                draggingPin = hypot(downPos.x - px, downPos.y - py) <= pinHitRadiusPx
                            },
                            onDrag = { change, dragAmount ->
                                change.consume()
                                val w = currentViewportSize.width.toFloat()
                                val h = currentViewportSize.height.toFloat()
                                if (w <= 0f || h <= 0f) return@detectDragGestures
                                if (draggingPin) {
                                    val (curX, curY) = SlippyMapMath.latLonToScreenOffset(
                                        lat = currentPinLat,
                                        lon = currentPinLon,
                                        centerLat = currentCenterLat,
                                        centerLon = currentCenterLon,
                                        zoom = currentZoom,
                                        viewportWidthPx = w,
                                        viewportHeightPx = h,
                                    )
                                    val (nLat, nLon) = SlippyMapMath.screenOffsetToLatLon(
                                        screenX = curX + dragAmount.x,
                                        screenY = curY + dragAmount.y,
                                        centerLat = currentCenterLat,
                                        centerLon = currentCenterLon,
                                        zoom = currentZoom,
                                        viewportWidthPx = w,
                                        viewportHeightPx = h,
                                    )
                                    onPinMoved(nLat, nLon, false)
                                } else {
                                    val (cx, cy) = SlippyMapMath.latLonToWorldPx(currentCenterLat, currentCenterLon, currentZoom)
                                    val (nLat, nLon) = SlippyMapMath.worldPxToLatLon(
                                        worldX = cx - dragAmount.x,
                                        worldY = cy - dragAmount.y,
                                        zoom = currentZoom,
                                    )
                                    onCenterChange(nLat, nLon)
                                }
                            },
                            onDragEnd = {
                                if (draggingPin) {
                                    draggingPin = false
                                    onPinMoved(currentPinLat, currentPinLon, true)
                                }
                            },
                            onDragCancel = {
                                draggingPin = false
                            },
                        )
                    },
            ) {
                val w = size.width
                val h = size.height
                if (w <= 0f || h <= 0f) return@Canvas

                // Background graticule (visible before tiles arrive or while offline)
                val stepPx = 64f
                var gx = (w / 2f) % stepPx
                while (gx < w) {
                    drawLine(gridColor, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                    gx += stepPx
                }
                var gy = (h / 2f) % stepPx
                while (gy < h) {
                    drawLine(gridColor, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                    gy += stepPx
                }

                // Loaded OSM map tiles (check synchronous memory cache first so cached tiles paint on frame 1)
                visibleTiles.forEach { tile ->
                    val key = "${tile.z}_${tile.x}_${tile.y}"
                    val bmp = loadedTiles[key] ?: tileRepository.getCachedInMemory(tile.z, tile.x, tile.y)
                        ?: return@forEach
                    drawImage(
                        image = bmp,
                        dstOffset = IntOffset(tile.drawLeftPx.roundToInt(), tile.drawTopPx.roundToInt()),
                        dstSize = IntSize(256, 256),
                        colorFilter = tileColorFilter,
                    )
                }

                // GPS accuracy circle when active
                val (pinX, pinY) = SlippyMapMath.latLonToScreenOffset(
                    lat = pinLat,
                    lon = pinLon,
                    centerLat = centerLat,
                    centerLon = centerLon,
                    zoom = zoom,
                    viewportWidthPx = w,
                    viewportHeightPx = h,
                )
                accuracyMeters?.let { acc ->
                    val radiusPx = (acc * SlippyMapMath.pixelsPerMeter(pinLat, zoom)).toFloat().coerceIn(14f, 160f)
                    drawCircle(
                        color = pinPrimary.copy(alpha = 0.16f),
                        radius = radiusPx,
                        center = Offset(pinX, pinY),
                    )
                    drawCircle(
                        color = pinPrimary.copy(alpha = 0.55f),
                        radius = radiusPx,
                        center = Offset(pinX, pinY),
                        style = Stroke(width = 1.5f),
                    )
                }

                // Ground shadow
                drawOval(
                    color = Color.Black.copy(alpha = 0.28f),
                    topLeft = Offset(pinX - 10f, pinY - 3f),
                    size = androidx.compose.ui.geometry.Size(20f, 7f),
                )

                // Teardrop Map Marker centered at tip (pinX, pinY)
                val headCenterY = pinY - 22f
                val headRadius = 13f
                val pointerPath = Path().apply {
                    moveTo(pinX, pinY)
                    lineTo(pinX - 10.5f, headCenterY + 5f)
                    lineTo(pinX + 10.5f, headCenterY + 5f)
                    close()
                }
                drawPath(pointerPath, color = pinPrimary)
                drawCircle(color = pinPrimary, radius = headRadius, center = Offset(pinX, headCenterY))
                drawCircle(color = pinContrast, radius = headRadius, center = Offset(pinX, headCenterY), style = Stroke(width = 2.5f))
                drawCircle(color = pinContrast, radius = 4.5f, center = Offset(pinX, headCenterY))
            }

            // Top-left interactive hint / GPS lock status pill
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.8f)),
                modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
            ) {
                val hint = when {
                    accuracyMeters != null -> {
                        val src = gpsSource ?: "GPS"
                        if (isId) "Lokasi GPS ±${accuracyMeters.roundToInt()} m ($src) • Geser pin untuk presisi"
                        else "GPS lock ±${accuracyMeters.roundToInt()} m ($src) • Drag pin to fine-tune"
                    }
                    else -> {
                        if (isId) "Klik peta atau geser pin ($pinLabel) • Gulir untuk zoom"
                        else "Click map or drag pin • Scroll to zoom"
                    }
                }
                Text(
                    text = hint,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                )
            }

            // Bottom-left OpenStreetMap attribution pill
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            ) {
                Text(
                    text = "© OpenStreetMap contributors • z$zoom",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
            }

            // Bottom-right zoom & Center Pin control bar
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f)),
                modifier = Modifier.align(Alignment.BottomEnd).padding(12.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                ) {
                    IconButton(
                        onClick = {
                            val nextZoom = (zoom - 1).coerceAtLeast(SlippyMapMath.MIN_ZOOM)
                            onZoomChange(nextZoom, centerLat, centerLon)
                        },
                        enabled = zoom > SlippyMapMath.MIN_ZOOM,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Zoom out", modifier = Modifier.size(18.dp))
                    }
                    HorizontalDivider(
                        modifier = Modifier.height(18.dp).width(1.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    )
                    IconButton(
                        onClick = {
                            val nextZoom = (zoom + 1).coerceAtMost(SlippyMapMath.MAX_ZOOM)
                            onZoomChange(nextZoom, centerLat, centerLon)
                        },
                        enabled = zoom < SlippyMapMath.MAX_ZOOM,
                        modifier = Modifier.size(32.dp),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "Zoom in", modifier = Modifier.size(18.dp))
                    }
                    HorizontalDivider(
                        modifier = Modifier.height(18.dp).width(1.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                    )
                    TextButton(
                        onClick = onCenterOnPin,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp),
                    ) {
                        Text(
                            text = if (isId) "Pusatkan Pin" else "Center Pin",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
