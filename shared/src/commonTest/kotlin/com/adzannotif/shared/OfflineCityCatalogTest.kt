package com.adzannotif.shared

import com.adzannotif.shared.domain.OfflineCityCatalog
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class OfflineCityCatalogTest {
    @Test
    fun containsIndonesianAndGlobalCitiesOffline() {
        val all = OfflineCityCatalog.allCities
        assertTrue(all.size >= 80)
        assertTrue(all.any { it.id == "id_yogyakarta" && it.timeZoneId == "Asia/Jakarta" })
        assertTrue(all.any { it.id == "id_jakarta" && it.timeZoneId == "Asia/Jakarta" })
        assertTrue(all.any { it.id == "intl_makkah" && it.timeZoneId == "Asia/Riyadh" })
    }

    @Test
    fun searchFiltersByCityOrCountryCaseInsensitively() {
        val yogya = OfflineCityCatalog.search("yogya")
        assertEquals(listOf("id_yogyakarta"), yogya.map { it.id })

        val indonesia = OfflineCityCatalog.search("INDONESIA")
        assertTrue(indonesia.size > 50)
    }

    @Test
    fun closestCityMatchesNearestCoordinates() {
        val closest = OfflineCityCatalog.findClosest(-7.78, 110.37)
        assertEquals("id_yogyakarta", closest.id)
    }
}
