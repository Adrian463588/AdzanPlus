package com.adzannotif.desktop.data

import com.adzannotif.shared.domain.AppLanguage
import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class LocationGeocodingServiceTest {

    @Test
    fun slippyMapMathRoundTripsScreenCoordinatesAccurately() {
        val centerLat = -7.7785
        val centerLon = 110.3765
        val zoom = 15
        val width = 740f
        val height = 400f

        val centerPx = SlippyMapMath.latLonToScreenOffset(
            lat = centerLat,
            lon = centerLon,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            viewportWidthPx = width,
            viewportHeightPx = height,
        )
        assertTrue(abs(centerPx.first - width / 2f) < 0.01f)
        assertTrue(abs(centerPx.second - height / 2f) < 0.01f)

        val targetPxX = width * 0.72f
        val targetPxY = height * 0.28f
        val (lat, lon) = SlippyMapMath.screenOffsetToLatLon(
            screenX = targetPxX,
            screenY = targetPxY,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            viewportWidthPx = width,
            viewportHeightPx = height,
        )
        val back = SlippyMapMath.latLonToScreenOffset(
            lat = lat,
            lon = lon,
            centerLat = centerLat,
            centerLon = centerLon,
            zoom = zoom,
            viewportWidthPx = width,
            viewportHeightPx = height,
        )
        assertTrue(abs(back.first - targetPxX) < 0.5f, "Expected X ~$targetPxX, got ${back.first}")
        assertTrue(abs(back.second - targetPxY) < 0.5f, "Expected Y ~$targetPxY, got ${back.second}")
    }

    @Test
    fun offlineTimezoneResolverMapsIndonesiaAndGlobalRegionsAccurately() {
        // Terban, Yogyakarta -> WIB (Asia/Jakarta)
        assertEquals("Asia/Jakarta", OfflineTimezoneResolver.resolve(-7.7785, 110.3765, "id"))
        // Pontianak -> Asia/Pontianak
        assertEquals("Asia/Pontianak", OfflineTimezoneResolver.resolve(-0.0263, 109.3425, "id"))
        // Denpasar / Makassar -> WITA (Asia/Makassar)
        assertEquals("Asia/Makassar", OfflineTimezoneResolver.resolve(-8.6705, 115.2126, "id"))
        // Jayapura -> WIT (Asia/Jayapura)
        assertEquals("Asia/Jayapura", OfflineTimezoneResolver.resolve(-2.5916, 140.6690, "id"))
        // London -> Europe/London
        assertEquals("Europe/London", OfflineTimezoneResolver.resolve(51.5074, -0.1278, "gb"))
        // Makkah -> Asia/Riyadh
        assertEquals("Asia/Riyadh", OfflineTimezoneResolver.resolve(21.4225, 39.8262, "sa"))
    }

    @Test
    fun nominatimSearchParsesSubDistrictGranularityAndSendsUserAgent() = runTest {
        val capturedHeaders = mutableListOf<Map<String, String>>()
        val sampleJson = """
            [
              {
                "lat": "-7.778512",
                "lon": "110.376541",
                "display_name": "Terban, Gondokusuman, Yogyakarta, Daerah Istimewa Yogyakarta, 55223, Indonesia",
                "address": {
                  "village": "Terban",
                  "city_district": "Gondokusuman",
                  "city": "Yogyakarta",
                  "state": "Daerah Istimewa Yogyakarta",
                  "country": "Indonesia",
                  "country_code": "id"
                }
              }
            ]
        """.trimIndent()

        val geocoder = NominatimGeocoder(
            httpFetcher = object : TextHttpFetcher {
                override fun get(url: String, headers: Map<String, String>): HttpTextResponse {
                    capturedHeaders.add(headers)
                    assertTrue(url.contains("addressdetails=1"))
                    return HttpTextResponse(statusCode = 200, body = sampleJson)
                }
            },
            minIntervalMillis = 0L,
        )

        val outcome = geocoder.search("Terban, Yogyakarta", AppLanguage.INDONESIAN)
        val success = assertIs<GeocodeOutcome.Success<List<ResolvedPlace>>>(outcome)
        assertEquals(1, success.value.size)
        val place = success.value.first()
        assertEquals("Terban, Gondokusuman, Yogyakarta", place.shortLabel)
        assertEquals("Indonesia", place.country)
        assertEquals("Asia/Jakarta", place.suggestedTimezoneId)
        assertTrue(capturedHeaders.first()["User-Agent"]?.contains("AdzanNotif-Desktop") == true)
    }

    @Test
    fun nominatimReverseHandlesRateLimitAndOfflineGracefully() = runTest {
        val rateLimited = NominatimGeocoder(
            httpFetcher = object : TextHttpFetcher {
                override fun get(url: String, headers: Map<String, String>): HttpTextResponse =
                    HttpTextResponse(statusCode = 429, body = "Too Many Requests")
            },
            minIntervalMillis = 0L,
        )
        assertIs<GeocodeOutcome.RateLimited>(
            rateLimited.reverse(-7.7785, 110.3765, AppLanguage.ENGLISH),
        )

        val offline = NominatimGeocoder(
            httpFetcher = object : TextHttpFetcher {
                override fun get(url: String, headers: Map<String, String>): HttpTextResponse {
                    throw IOException("No route to host")
                }
            },
            minIntervalMillis = 0L,
        )
        assertIs<GeocodeOutcome.OfflineOrUnreachable>(
            offline.reverse(-7.7785, 110.3765, AppLanguage.ENGLISH),
        )
    }

    @Test
    fun tileRepositoryCachesPngToDiskAndReportsOfflineStateCleanly() = runTest {
        val tempDir = Files.createTempDirectory("adzan-tile-test")
        val pngBytes = ByteArrayOutputStream().use { baos ->
            val img = BufferedImage(4, 4, BufferedImage.TYPE_INT_ARGB)
            ImageIO.write(img, "png", baos)
            baos.toByteArray()
        }
        var fetchCount = 0
        val repo = OsmTileRepository(
            cacheRoot = tempDir,
            binaryFetcher = object : BinaryHttpFetcher {
                override fun getBytes(url: String, headers: Map<String, String>): Pair<Int, ByteArray> {
                    fetchCount += 1
                    assertTrue(headers["User-Agent"]?.contains("AdzanNotif-Desktop") == true)
                    return 200 to pngBytes
                }
            },
        )
        val first = assertIs<TileLoadResult.Loaded>(repo.loadTile(z = 15, x = 26425, y = 17118))
        assertEquals(4, first.bitmap.width)
        assertEquals(1, fetchCount)

        // New instance pointing at same disk cache reads directly from disk without network call
        val offlineRepo = OsmTileRepository(
            cacheRoot = tempDir,
            binaryFetcher = object : BinaryHttpFetcher {
                override fun getBytes(url: String, headers: Map<String, String>): Pair<Int, ByteArray> {
                    throw IOException("Offline")
                }
            },
        )
        val cached = assertIs<TileLoadResult.Loaded>(offlineRepo.loadTile(z = 15, x = 26425, y = 17118))
        assertTrue(cached.fromCache)
        assertNotNull(offlineRepo.getCachedInMemory(z = 15, x = 26425, y = 17118))

        val uncached = offlineRepo.loadTile(z = 15, x = 100, y = 100)
        assertIs<TileLoadResult.Offline>(uncached)
    }
}
