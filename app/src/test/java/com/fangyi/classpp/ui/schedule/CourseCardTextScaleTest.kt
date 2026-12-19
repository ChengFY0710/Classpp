package com.fangyi.classpp.ui.schedule

import com.fangyi.freshui.theme.FreshTextTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 课程卡片文字大小倍率：
 * - 偏好归一化钳入 80%–150%，应用默认 105%；
 * - 课程名 12sp 与地点/教师/备注 11sp 共用同一倍率，字号比例保持 12:11，行高同比缩放；
 * - 行高预算、最小行高与卡片高度区间随倍率联动，100%（1f）基准保持既有数值。
 */
class CourseCardTextScaleTest {

    @Test
    fun `normalize clamps to configured range`() {
        assertEquals(1.05f, normalizeCardTextScale(CourseCardTextScalePreferences.DefaultScale), 0.0001f)
        assertEquals(0.8f, normalizeCardTextScale(0.5f), 0.0001f)
        assertEquals(1.5f, normalizeCardTextScale(2f), 0.0001f)
        assertEquals(1.2f, normalizeCardTextScale(1.2f), 0.0001f)
    }

    @Test
    fun `app default is 105 percent`() {
        assertEquals(1.05f, CourseCardTextScalePreferences.DefaultScale, 0.0001f)
        val title = FreshTextTokens.compactCardTitleScaled(
            CourseCardTextScalePreferences.DefaultScale,
        )
        val secondary = FreshTextTokens.courseCardLocationScaled(
            CourseCardTextScalePreferences.DefaultScale,
        )
        assertEquals(12.6f, title.fontSize.value, 0.0001f)
        assertEquals(11.55f, secondary.fontSize.value, 0.0001f)
        assertEquals(16.8f, title.lineHeight.value, 0.0001f)
        assertEquals(16.8f, secondary.lineHeight.value, 0.0001f)
        assertEquals(90.4f, cardContentHeightDp(1f, true, true, true, textScale = 1.05f), 0.001f)
        assertEquals(
            63.4f,
            minCardRowHeight(showTeacher = true, fontScale = 1f, textScale = 1.05f).value,
            0.001f,
        )
    }

    @Test
    fun `scaled tokens keep 12 to 11 ratio and scale line height`() {
        val title = FreshTextTokens.compactCardTitleScaled(1.25f)
        val secondary = FreshTextTokens.courseCardLocationScaled(1.25f)
        assertEquals(15f, title.fontSize.value, 0.0001f)
        assertEquals(13.75f, secondary.fontSize.value, 0.0001f)
        assertEquals(20f, title.lineHeight.value, 0.0001f)
        assertEquals(20f, secondary.lineHeight.value, 0.0001f)
        assertEquals(
            12f / 11f,
            title.fontSize.value / secondary.fontSize.value,
            0.0001f,
        )
    }

    @Test
    fun `standard scale keeps existing content heights`() {
        assertEquals(88f, cardContentHeightDp(1f, true, true, true), 0.001f)
        assertEquals(71f, cardContentHeightDp(1f, false, true, true), 0.001f)
        assertEquals(61f, minCardRowHeight(showTeacher = true, fontScale = 1f).value, 0.001f)
        assertEquals(44f, minCardRowHeight(showTeacher = false, fontScale = 1f).value, 0.001f)
    }

    @Test
    fun `larger text scale grows content height and row floor`() {
        assertEquals(112f, cardContentHeightDp(1f, true, true, true, textScale = 1.5f), 0.001f)
        assertEquals(96f, cardContentHeightDp(1f, true, true, false, textScale = 1.5f), 0.001f)
        assertEquals(87f, cardContentHeightDp(1f, false, true, true, textScale = 1.5f), 0.001f)
        assertEquals(
            85f,
            minCardRowHeight(showTeacher = true, fontScale = 1f, textScale = 1.5f).value,
            0.001f,
        )
        assertEquals(
            60f,
            minCardRowHeight(showTeacher = false, fontScale = 1f, textScale = 1.5f).value,
            0.001f,
        )
    }

    @Test
    fun `smaller text scale shrinks content height and row floor`() {
        assertEquals(78.4f, cardContentHeightDp(1f, true, true, true, textScale = 0.8f), 0.001f)
        assertEquals(
            51.4f,
            minCardRowHeight(showTeacher = true, fontScale = 1f, textScale = 0.8f).value,
            0.001f,
        )
    }

    @Test
    fun `height bounds lift the lower limit when text grows`() {
        val normal = cardHeightBounds(100, 5, 1f, showTeacher = true)
        val large = cardHeightBounds(100, 5, 1f, showTeacher = true, textScale = 1.5f)
        assertEquals(0.41f, normal.minScale, 0.0001f)
        assertEquals(0.57f, large.minScale, 0.0001f)
        assertTrue(large.maxScale > large.minScale)
    }
}
