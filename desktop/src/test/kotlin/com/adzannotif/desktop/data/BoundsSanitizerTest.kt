package com.adzannotif.desktop.data

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class BoundsSanitizerTest {
    @Test
    fun clampsOffScreenWidgetIntoVisibleMonitorBounds() {
        val monitor = ScreenRect(x = 0, y = 0, width = 1920, height = 1080)
        val offscreen = WidgetGeometry(
            x = 3200,
            y = 1400,
            width = 360,
            height = 430,
            visible = true,
        )
        val clamped = BoundsSanitizer.clampToScreens(offscreen, listOf(monitor))
        assertTrue(clamped.x >= monitor.x)
        assertTrue(clamped.y >= monitor.y)
        assertTrue(clamped.x + clamped.width <= monitor.x + monitor.width)
        assertTrue(clamped.y + clamped.height <= monitor.y + monitor.height)
    }

    @Test
    fun preservesValidMultiMonitorPosition() {
        val primary = ScreenRect(0, 0, 1920, 1080)
        val secondary = ScreenRect(1920, 0, 2560, 1440)
        val valid = WidgetGeometry(x = 2100, y = 120, width = 320, height = 150, visible = true)
        val result = BoundsSanitizer.clampToScreens(valid, listOf(primary, secondary))
        assertEquals(2100, result.x)
        assertEquals(120, result.y)
    }
}
