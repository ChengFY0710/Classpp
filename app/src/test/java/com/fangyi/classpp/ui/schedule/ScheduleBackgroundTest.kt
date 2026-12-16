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
    fun `defaultBrightnessSitsInsideSliderRange`() {
        // 默认值必须落在滑条范围内：吸附默认值的标记球按范围定位
        assertTrue(
            ScheduleBackgroundSettings.BrightnessDefault >=
                ScheduleBackgroundSettings.BrightnessMin &&
                ScheduleBackgroundSettings.BrightnessDefault <=
                ScheduleBackgroundSettings.BrightnessMax,
        )
        assertEquals(
            ScheduleBackgroundSettings.BrightnessDefault,
            ScheduleBackgroundSettings().brightness,
            0f,
        )
        // 默认轻度压暗（-20%，与旧「压暗 20%」观感一致）
        assertEquals(-0.2f, ScheduleBackgroundSettings().brightness, 0f)
    }

    @Test
    fun `brightnessScaleFactorScalesRgbProportionally`() {
        // 乘性亮度：RGB 按比例缩放，基于图片自身明暗而不是叠黑白纱
        assertEquals(1f, brightnessScaleFactor(0f), 0f)
        assertEquals(0.8f, brightnessScaleFactor(-0.2f), 0.0001f)
        assertEquals(1.3f, brightnessScaleFactor(0.3f), 0.0001f)
    }

    @Test
    fun `brightnessScaleFactorClampsToValidRange`() {
        // 越界钳入 0–2；滑条两端映射到 0.4x / 1.6x
        assertEquals(0f, brightnessScaleFactor(-3f), 0f)
        assertEquals(2f, brightnessScaleFactor(3f), 0f)
        assertEquals(
            0.4f,
            brightnessScaleFactor(ScheduleBackgroundSettings.BrightnessMin),
            0.0001f,
        )
        assertEquals(
            1.6f,
            brightnessScaleFactor(ScheduleBackgroundSettings.BrightnessMax),
            0.0001f,
        )
    }

    @Test
    fun `frostLocalBoostScalesBrightnessMultiplicatively`() {
        // 卡面亮度档在背景亮度之上再乘一档：浅色 +45% → ×1.45、深色 −45% → ×0.55
        assertEquals(1.45f, brightnessScaleFactor(0f, 0.45f), 0.0001f)
        assertEquals(0.55f, brightnessScaleFactor(0f, -0.45f), 0.0001f)
        assertEquals(0.8f * 1.45f, brightnessScaleFactor(-0.2f, 0.45f), 0.0001f)
        assertEquals(0.8f * 0.55f, brightnessScaleFactor(-0.2f, -0.45f), 0.0001f)
        // 默认局部档 0 与旧行为一致
        assertEquals(0.8f, brightnessScaleFactor(-0.2f, 0f), 0.0001f)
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
    fun `topBarBlurStyleDefaultsToGradientAndRoundTrips`() {
        assertEquals(
            ScheduleTopBarBlurStyle.Gradient,
            ScheduleBackgroundSettings().topBarBlurStyle,
        )
        assertEquals(
            ScheduleTopBarBlurStyle.Gradient,
            scheduleTopBarBlurStyleFromStorage(null),
        )
        assertEquals(
            ScheduleTopBarBlurStyle.Gradient,
            scheduleTopBarBlurStyleFromStorage("Unknown"),
        )
        ScheduleTopBarBlurStyle.entries.forEach { style ->
            assertEquals(style, scheduleTopBarBlurStyleFromStorage(style.name))
        }
        val labelResIds = ScheduleTopBarBlurStyle.entries.map { it.labelRes }
        assertEquals(labelResIds.size, labelResIds.distinct().size)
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
