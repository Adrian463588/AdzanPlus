package com.adzannotif.desktop.data

import com.adzannotif.shared.domain.AppLanguage
import com.adzannotif.shared.domain.OfflineCityCatalog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.IOException
import java.net.URI
import java.net.URLEncoder
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.time.Duration
import java.time.ZoneId
import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sinh
import kotlin.math.sqrt
import kotlin.math.tan

data class HttpTextResponse(
    val statusCode: Int,
    val body: String,
)

interface TextHttpFetcher {
    @Throws(IOException::class)
    fun get(url: String, headers: Map<String, String>): HttpTextResponse
}

class JdkTextHttpFetcher(
    connectTimeoutMillis: Long = 5_000L,
    private val readTimeoutMillis: Long = 7_000L,
) : TextHttpFetcher {
    private val client: HttpClient = HttpClient.newBuilder()
        .connectTimeout(Duration.ofMillis(connectTimeoutMillis))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build()

    override fun get(url: String, headers: Map<String, String>): HttpTextResponse {
        val builder = HttpRequest.newBuilder()
            .uri(URI.create(url))
            .timeout(Duration.ofMillis(readTimeoutMillis))
            .GET()
        headers.forEach { (k, v) -> builder.header(k, v) }
        val resp = try {
            client.send(builder.build(), HttpResponse.BodyHandlers.ofString(Charsets.UTF_8))
        } catch (ex: InterruptedException) {
            Thread.currentThread().interrupt()
            throw IOException("HTTP request interrupted", ex)
        }
        return HttpTextResponse(resp.statusCode(), resp.body().orEmpty())
    }
}

@Serializable
data class ResolvedPlace(
    val displayName: String,
    val shortLabel: String,
    val subDistrict: String?,
    val district: String?,
    val city: String?,
    val country: String?,
    val countryCode: String?,
    val latitude: Double,
    val longitude: Double,
    val suggestedTimezoneId: String,
)

sealed interface GeocodeOutcome<out T> {
    data class Success<T>(val value: T) : GeocodeOutcome<T>
    data object RateLimited : GeocodeOutcome<Nothing>
    data class OfflineOrUnreachable(val reason: String) : GeocodeOutcome<Nothing>
    data class Error(val reason: String) : GeocodeOutcome<Nothing>
}

data class TileCoord(
    val z: Int,
    val x: Int,
    val y: Int,
    val drawLeftPx: Float,
    val drawTopPx: Float,
)

object SlippyMapMath {
    const val TILE_SIZE = 256.0
    const val MIN_ZOOM = 3
    const val MAX_ZOOM = 18
    private const val MAX_MERCATOR_LAT = 85.05112878

    fun clampLat(lat: Double): Double = lat.coerceIn(-MAX_MERCATOR_LAT, MAX_MERCATOR_LAT)

    fun wrapLon(lon: Double): Double {
        if (!lon.isFinite()) return 0.0
        var wrapped = (lon + 180.0) % 360.0
        if (wrapped < 0.0) wrapped += 360.0
        val out = wrapped - 180.0
        return if (out == -180.0 && lon > 0.0) 180.0 else out
    }

    fun latLonToWorldPx(lat: Double, lon: Double, zoom: Int): Pair<Double, Double> {
        val z = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val scale = TILE_SIZE * 2.0.pow(z)
        val cLat = clampLat(lat)
        val wLon = wrapLon(lon)
        val x = ((wLon + 180.0) / 360.0) * scale
        val latRad = Math.toRadians(cLat)
        val y = ((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0) * scale
        return x to y
    }

    fun worldPxToLatLon(worldX: Double, worldY: Double, zoom: Int): Pair<Double, Double> {
        val z = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val scale = TILE_SIZE * 2.0.pow(z)
        val clampedY = worldY.coerceIn(0.0, scale)
        val lon = wrapLon((worldX / scale) * 360.0 - 180.0)
        val yNorm = clampedY / scale
        val latRad = atan(sinh(PI * (1.0 - 2.0 * yNorm)))
        val lat = clampLat(Math.toDegrees(latRad))
        return lat to lon
    }

    fun latLonToScreenOffset(
        lat: Double,
        lon: Double,
        centerLat: Double,
        centerLon: Double,
        zoom: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
    ): Pair<Float, Float> {
        val (cx, cy) = latLonToWorldPx(centerLat, centerLon, zoom)
        val (px, py) = latLonToWorldPx(lat, lon, zoom)
        val scale = TILE_SIZE * 2.0.pow(zoom.coerceIn(MIN_ZOOM, MAX_ZOOM))
        var dx = px - cx
        if (dx > scale / 2.0) dx -= scale
        if (dx < -scale / 2.0) dx += scale
        val dy = py - cy
        return (viewportWidthPx / 2f + dx.toFloat()) to (viewportHeightPx / 2f + dy.toFloat())
    }

    fun screenOffsetToLatLon(
        screenX: Float,
        screenY: Float,
        centerLat: Double,
        centerLon: Double,
        zoom: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
    ): Pair<Double, Double> {
        val (cx, cy) = latLonToWorldPx(centerLat, centerLon, zoom)
        val targetX = cx + (screenX - viewportWidthPx / 2f)
        val targetY = cy + (screenY - viewportHeightPx / 2f)
        return worldPxToLatLon(targetX, targetY, zoom)
    }

    fun zoomKeepingCursorFixed(
        cursorX: Float,
        cursorY: Float,
        centerLat: Double,
        centerLon: Double,
        oldZoom: Int,
        newZoom: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
    ): Pair<Double, Double> {
        val clampedNewZoom = newZoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val (cursorLat, cursorLon) = screenOffsetToLatLon(
            screenX = cursorX,
            screenY = cursorY,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = oldZoom,
            viewportWidthPx = viewportWidthPx,
            viewportHeightPx = viewportHeightPx,
        )
        val (cursorWorldX, cursorWorldY) = latLonToWorldPx(cursorLat, cursorLon, clampedNewZoom)
        val newCenterWorldX = cursorWorldX - (cursorX - viewportWidthPx / 2f)
        val newCenterWorldY = cursorWorldY - (cursorY - viewportHeightPx / 2f)
        return worldPxToLatLon(newCenterWorldX, newCenterWorldY, clampedNewZoom)
    }

    fun pixelsPerMeter(lat: Double, zoom: Int): Double {
        val earthCircumference = 40_075_016.686
        val latRad = Math.toRadians(clampLat(lat))
        val metersPerPixel = (earthCircumference * cos(latRad)) / (TILE_SIZE * 2.0.pow(zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)))
        return if (metersPerPixel > 0.0) 1.0 / metersPerPixel else 0.0
    }

    fun tilesForViewport(
        centerLat: Double,
        centerLon: Double,
        zoom: Int,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
    ): List<TileCoord> {
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return emptyList()
        val z = zoom.coerceIn(MIN_ZOOM, MAX_ZOOM)
        val tileCount = 1 shl z
        val (cx, cy) = latLonToWorldPx(centerLat, centerLon, z)
        val leftWorld = cx - viewportWidthPx / 2.0
        val topWorld = cy - viewportHeightPx / 2.0
        val minTx = floor(leftWorld / TILE_SIZE).toInt()
        val maxTx = floor((leftWorld + viewportWidthPx) / TILE_SIZE).toInt()
        val minTy = floor(topWorld / TILE_SIZE).toInt().coerceIn(0, tileCount - 1)
        val maxTy = floor((topWorld + viewportHeightPx) / TILE_SIZE).toInt().coerceIn(0, tileCount - 1)

        val result = ArrayList<TileCoord>((maxTx - minTx + 1) * (maxTy - minTy + 1))
        for (ty in minTy..maxTy) {
            val drawTop = (ty * TILE_SIZE - topWorld).toFloat()
            for (tx in minTx..maxTx) {
                val wrappedX = ((tx % tileCount) + tileCount) % tileCount
                val drawLeft = (tx * TILE_SIZE - leftWorld).toFloat()
                result.add(TileCoord(z = z, x = wrappedX, y = ty, drawLeftPx = drawLeft, drawTopPx = drawTop))
            }
        }
        return result
    }
}

object OfflineTimezoneResolver {
    private val countrySingleZone = mapOf(
        "sa" to "Asia/Riyadh",
        "my" to "Asia/Kuala_Lumpur",
        "sg" to "Asia/Singapore",
        "bn" to "Asia/Brunei",
        "gb" to "Europe/London",
        "uk" to "Europe/London",
        "jp" to "Asia/Tokyo",
        "eg" to "Africa/Cairo",
        "tr" to "Europe/Istanbul",
        "ae" to "Asia/Dubai",
        "qa" to "Asia/Qatar",
        "jo" to "Asia/Amman",
        "ps" to "Asia/Jerusalem",
        "fr" to "Europe/Paris",
        "de" to "Europe/Berlin",
        "kr" to "Asia/Seoul",
        "kw" to "Asia/Kuwait",
        "om" to "Asia/Muscat",
        "bh" to "Asia/Bahrain",
        "pk" to "Asia/Karachi",
        "bd" to "Asia/Dhaka",
        "in" to "Asia/Kolkata",
        "lk" to "Asia/Colombo",
        "th" to "Asia/Bangkok",
        "vn" to "Asia/Ho_Chi_Minh",
        "ph" to "Asia/Manila",
        "nl" to "Europe/Amsterdam",
    )

    fun resolve(latitude: Double, longitude: Double, countryCode: String? = null): String {
        val code = countryCode?.trim()?.lowercase(Locale.ROOT)
        if (code == "id" || (code == null && latitude in -11.2..6.2 && longitude in 94.8..141.2)) {
            return resolveIndonesiaTimezone(latitude, longitude)
        }
        if (code != null) {
            countrySingleZone[code]?.let { zone ->
                if (runCatching { ZoneId.of(zone) }.isSuccess) return zone
            }
        }

        val closest = OfflineCityCatalog.findClosest(latitude, longitude)
        val distKm = haversineKm(latitude, longitude, closest.latitude, closest.longitude)
        if (distKm <= 1_400.0 && runCatching { ZoneId.of(closest.timeZoneId) }.isSuccess) {
            return closest.timeZoneId
        }

        val offsetHours = (longitude / 15.0).roundToInt().coerceIn(-12, 14)
        val candidate = when {
            offsetHours == 0 -> "UTC"
            offsetHours > 0 -> "Etc/GMT-$offsetHours"
            else -> "Etc/GMT+${-offsetHours}"
        }
        return runCatching { ZoneId.of(candidate).id }.getOrElse { ZoneId.systemDefault().id }
    }

    private fun resolveIndonesiaTimezone(latitude: Double, longitude: Double): String {
        val indonesiaCities = OfflineCityCatalog.allCities.filter { it.country == "Indonesia" }
        val closestId = indonesiaCities.minByOrNull { haversineKm(latitude, longitude, it.latitude, it.longitude) }
        if (closestId != null) {
            return closestId.timeZoneId
        }
        return when {
            longitude >= 125.0 -> "Asia/Jayapura"
            longitude >= 114.5 -> "Asia/Makassar"
            else -> "Asia/Jakarta"
        }
    }

    private fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6371.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2.0).pow(2) + cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2)
        return r * 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
    }
}

@Serializable
internal data class NominatimAddressDto(
    val neighbourhood: String? = null,
    val suburb: String? = null,
    val village: String? = null,
    val quarter: String? = null,
    val hamlet: String? = null,
    val residential: String? = null,
    @SerialName("city_district")
    val cityDistrict: String? = null,
    val municipality: String? = null,
    val town: String? = null,
    val city: String? = null,
    val county: String? = null,
    @SerialName("state_district")
    val stateDistrict: String? = null,
    val state: String? = null,
    val country: String? = null,
    @SerialName("country_code")
    val countryCode: String? = null,
)

@Serializable
internal data class NominatimPlaceDto(
    val lat: String? = null,
    val lon: String? = null,
    @SerialName("display_name")
    val displayName: String? = null,
    val name: String? = null,
    val address: NominatimAddressDto? = null,
)

internal object NominatimPlaceFormatter {
    fun toResolvedPlace(dto: NominatimPlaceDto): ResolvedPlace? {
        val lat = dto.lat?.toDoubleOrNull()?.takeIf { it in -90.0..90.0 } ?: return null
        val lon = dto.lon?.toDoubleOrNull()?.takeIf { it in -180.0..180.0 } ?: return null
        val addr = dto.address
        val subDistrict = firstNonBlank(
            addr?.village,
            addr?.suburb,
            addr?.neighbourhood,
            addr?.quarter,
            addr?.hamlet,
            addr?.residential,
            dto.name,
        )
        val district = firstNonBlank(
            addr?.cityDistrict,
            addr?.municipality,
        )
        val city = firstNonBlank(
            addr?.city,
            addr?.town,
            addr?.county,
            addr?.stateDistrict,
            addr?.state,
        )
        val parts = listOfNotNull(subDistrict, district, city)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase(Locale.ROOT) }
        val fallbackParts = dto.displayName
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?.take(3)
            .orEmpty()
        val shortLabel = (if (parts.isNotEmpty()) parts else fallbackParts)
            .joinToString(", ")
            .ifEmpty { String.format(Locale.US, "%.4f, %.4f", lat, lon) }
        val tz = OfflineTimezoneResolver.resolve(lat, lon, addr?.countryCode)
        return ResolvedPlace(
            displayName = dto.displayName?.takeIf { it.isNotBlank() } ?: shortLabel,
            shortLabel = shortLabel,
            subDistrict = subDistrict,
            district = district,
            city = city,
            country = addr?.country?.takeIf { it.isNotBlank() },
            countryCode = addr?.countryCode?.takeIf { it.isNotBlank() },
            latitude = lat,
            longitude = lon,
            suggestedTimezoneId = tz,
        )
    }

    private fun firstNonBlank(vararg values: String?): String? =
        values.firstOrNull { !it.isNullOrBlank() }?.trim()
}

class NominatimGeocoder(
    private val httpFetcher: TextHttpFetcher = JdkTextHttpFetcher(),
    private val minIntervalMillis: Long = 1_100L,
    private val baseUrl: String = "https://nominatim.openstreetmap.org",
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val throttleMutex = Mutex()
    private var lastRequestAtMs: Long = 0L

    suspend fun search(query: String, language: AppLanguage): GeocodeOutcome<List<ResolvedPlace>> {
        val cleaned = query.trim()
        if (cleaned.length < 2) return GeocodeOutcome.Success(emptyList())
        val encoded = URLEncoder.encode(cleaned, Charsets.UTF_8.name())
        val url = "$baseUrl/search?format=jsonv2&addressdetails=1&limit=8&q=$encoded"
        return when (val resp = throttledGet(url, language)) {
            is GeocodeOutcome.Success -> runCatching {
                val items = json.decodeFromString<List<NominatimPlaceDto>>(resp.value)
                GeocodeOutcome.Success(items.mapNotNull { NominatimPlaceFormatter.toResolvedPlace(it) })
            }.getOrElse { ex ->
                GeocodeOutcome.Error(ex.message ?: "Failed to parse location results")
            }
            is GeocodeOutcome.RateLimited -> resp
            is GeocodeOutcome.OfflineOrUnreachable -> resp
            is GeocodeOutcome.Error -> resp
        }
    }

    suspend fun reverse(latitude: Double, longitude: Double, language: AppLanguage): GeocodeOutcome<ResolvedPlace> {
        val latStr = String.format(Locale.US, "%.6f", latitude)
        val lonStr = String.format(Locale.US, "%.6f", longitude)
        val url = "$baseUrl/reverse?format=jsonv2&addressdetails=1&zoom=18&lat=$latStr&lon=$lonStr"
        return when (val resp = throttledGet(url, language)) {
            is GeocodeOutcome.Success -> runCatching {
                val dto = json.decodeFromString<NominatimPlaceDto>(resp.value)
                val parsed = NominatimPlaceFormatter.toResolvedPlace(dto)
                    ?: ResolvedPlace(
                        displayName = "$latStr, $lonStr",
                        shortLabel = "$latStr, $lonStr",
                        subDistrict = null,
                        district = null,
                        city = null,
                        country = null,
                        countryCode = null,
                        latitude = latitude,
                        longitude = longitude,
                        suggestedTimezoneId = OfflineTimezoneResolver.resolve(latitude, longitude, null),
                    )
                GeocodeOutcome.Success(parsed)
            }.getOrElse { ex ->
                GeocodeOutcome.Error(ex.message ?: "Failed to parse address")
            }
            is GeocodeOutcome.RateLimited -> resp
            is GeocodeOutcome.OfflineOrUnreachable -> resp
            is GeocodeOutcome.Error -> resp
        }
    }

    private suspend fun throttledGet(url: String, language: AppLanguage): GeocodeOutcome<String> {
        val headers = mapOf(
            "User-Agent" to USER_AGENT,
            "Accept" to "application/json",
            "Accept-Language" to if (language == AppLanguage.INDONESIAN) "id,en;q=0.8" else "en,id;q=0.8",
        )
        return throttleMutex.withLock {
            val now = System.currentTimeMillis()
            val elapsed = now - lastRequestAtMs
            if (minIntervalMillis > 0 && elapsed in 0 until minIntervalMillis) {
                delay(minIntervalMillis - elapsed)
            }
            lastRequestAtMs = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                try {
                    val response = httpFetcher.get(url, headers)
                    when {
                        response.statusCode == 429 -> GeocodeOutcome.RateLimited
                        response.statusCode in 200..299 -> GeocodeOutcome.Success(response.body)
                        else -> GeocodeOutcome.Error("Geocoding HTTP ${response.statusCode}")
                    }
                } catch (ex: IOException) {
                    GeocodeOutcome.OfflineOrUnreachable(ex.message ?: "Network unreachable")
                }
            }
        }
    }

    companion object {
        const val USER_AGENT = "AdzanNotif-Desktop/2.3.1 (https://adzannotif.local; desktop-geocoder)"
    }
}
