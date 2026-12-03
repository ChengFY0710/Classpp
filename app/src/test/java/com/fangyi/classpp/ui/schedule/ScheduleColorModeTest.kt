package com.fangyi.classpp.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** 课表颜色模式（存储名映射、深浅解析）的纯 JVM 用例 */
class ScheduleColorModeTest {
    @Test
    fun `noRecordFallsBackToFollowWallpaper`() {
        assertEquals(ScheduleColorMode.FollowWallpaper, scheduleColorModeFromStorage(null))
    }

    @Test
    fun `unknownNameFallsBackToFollowWallpaper`() {
        assertEquals(ScheduleColorMode.FollowWallpaper, scheduleColorModeFromStorage("Auto"))
        assertEquals(ScheduleColorMode.FollowWallpaper, scheduleColorModeFromStorage(""))
    }

    @Test
    fun `knownNamesRoundTrip`() {
        ScheduleColorMode.entries.forEach { mode ->
            assertEquals(mode, scheduleColorModeFromStorage(mode.name))
        }
    }

    @Test
    fun `optionLabelResourcesAreDistinct`() {
        val labelResIds = ScheduleColorMode.entries.map { it.labelRes }
        assertEquals(labelResIds.size, labelResIds.distinct().size)
    }

    @Test
    fun `followWallpaperResolvesToWallpaperTone`() {
        assertTrue(ScheduleColorMode.FollowWallpaper.resolveDark(true) == true)
        assertFalse(ScheduleColorMode.FollowWallpaper.resolveDark(false) == true)
        assertNull(ScheduleColorMode.FollowWallpaper.resolveDark(null))
    }

    @Test
    fun `manualModesIgnoreWallpaperTone`() {
        assertFalse(ScheduleColorMode.Light.resolveDark(true) == true)
        assertFalse(ScheduleColorMode.Light.resolveDark(null) == true)
        assertTrue(ScheduleColorMode.Dark.resolveDark(false) == true)
        assertTrue(ScheduleColorMode.Dark.resolveDark(null) == true)
    }
}
