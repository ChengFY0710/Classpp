package com.fangyi.classpp.ui.schedule

import com.fangyi.classpp.ui.day.pickRandomDayImage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/** 课表页背景设置（存储名映射、跟随日程取图口径）的纯 JVM 用例 */
class ScheduleBackgroundTest {
    @Test
    fun `noRecordFallsBackToNone`() {
        assertEquals(ScheduleBackgroundMode.None, scheduleBackgroundModeFromStorage(null))
    }

    @Test
    fun `unknownNameFallsBackToNone`() {
        assertEquals(ScheduleBackgroundMode.None, scheduleBackgroundModeFromStorage("Gallery"))
        assertEquals(ScheduleBackgroundMode.None, scheduleBackgroundModeFromStorage(""))
    }

    @Test
    fun `knownNamesRoundTrip`() {
        ScheduleBackgroundMode.entries.forEach { mode ->
            assertEquals(mode, scheduleBackgroundModeFromStorage(mode.name))
        }
    }

    @Test
    fun `optionLabelResourcesAreDistinct`() {
        val labelResIds = ScheduleBackgroundMode.entries.map { it.labelRes }
        assertEquals(labelResIds.size, labelResIds.distinct().size)
    }

    @Test
    fun `defaultSettingsAreNoneWithoutImage`() {
        val settings = ScheduleBackgroundSettings()
        assertEquals(ScheduleBackgroundMode.None, settings.mode)
        assertNull(settings.image)
    }

    @Test
    fun `defaultDimSitsInsideSliderRange`() {
        // 默认值必须落在滑条范围内：吸附默认值的标记球按范围定位
        assertTrue(
            ScheduleBackgroundSettings.DimDefault >= 0f &&
                ScheduleBackgroundSettings.DimDefault <= ScheduleBackgroundSettings.DimMax,
        )
        assertEquals(
            ScheduleBackgroundSettings.DimDefault,
            ScheduleBackgroundSettings().dim,
            0f,
        )
    }

    @Test
    fun `defaultBlurSitsInsideSliderRange`() {
        // 默认值必须落在滑条范围内：吸附默认值的标记球按范围定位
        assertTrue(
            ScheduleBackgroundSettings.BlurDefault >= 0f &&
                ScheduleBackgroundSettings.BlurDefault <= ScheduleBackgroundSettings.BlurMax,
        )
        assertEquals(
            ScheduleBackgroundSettings.BlurDefault,
            ScheduleBackgroundSettings().blur,
            0f,
        )
        // 默认轻度模糊（10%）
        assertEquals(0.1f, ScheduleBackgroundSettings().blur, 0f)
    }

    @Test
    fun `randomPickStaysNullWhenRandomDisabledOrGalleryEmpty`() {
        assertNull(pickRandomDayImage(listOf("a.jpg"), randomEnabled = false, epochDay = 20_000))
        assertNull(pickRandomDayImage(emptyList(), randomEnabled = true, epochDay = 20_000))
    }

    @Test
    fun `lockedPickWinsWhenSameDayAndImageStillExists`() {
        val picked = pickRandomDayImage(
            images = listOf("a.jpg", "b.jpg", "c.jpg"),
            randomEnabled = true,
            epochDay = 20_000,
            picked = 20_000L to "b.jpg",
        )
        assertEquals("b.jpg", picked)
    }

    @Test
    fun `staleLockedPickFallsBackToSeededPick`() {
        val images = listOf("a.jpg", "b.jpg", "c.jpg")
        val epochDay = 20_000L
        val expected = images[Random(epochDay).nextInt(images.size)]
        assertEquals(
            expected,
            pickRandomDayImage(images, randomEnabled = true, epochDay = epochDay, picked = epochDay - 1 to "b.jpg"),
        )
        assertEquals(
            expected,
            pickRandomDayImage(images, randomEnabled = true, epochDay = epochDay, picked = epochDay to "deleted.jpg"),
        )
    }

    @Test
    fun `followDayUsesSelectedImageWhenRandomDisabled`() {
        assertNull(
            resolveFollowDayImage(
                images = emptyList(),
                selected = null,
                randomEnabled = false,
                randomPick = null,
                epochDay = 20_000,
            ),
        )
        assertEquals(
            "a.jpg",
            resolveFollowDayImage(
                images = listOf("a.jpg", "b.jpg"),
                selected = "a.jpg",
                randomEnabled = false,
                randomPick = 20_000L to "b.jpg",
                epochDay = 20_000,
            ),
        )
    }

    @Test
    fun `followDayUsesTodayRandomPickWhenRandomEnabled`() {
        assertEquals(
            "b.jpg",
            resolveFollowDayImage(
                images = listOf("a.jpg", "b.jpg"),
                selected = "a.jpg",
                randomEnabled = true,
                randomPick = 20_000L to "b.jpg",
                epochDay = 20_000,
            ),
        )
    }
}
