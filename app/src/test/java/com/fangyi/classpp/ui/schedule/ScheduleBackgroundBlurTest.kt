package com.fangyi.classpp.ui.schedule

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 背景图预模糊（纹理尺寸与半径映射）的纯 JVM 用例 */
class ScheduleBackgroundBlurTest {
    @Test
    fun `textureSizeKeepsAspectAndCapsLongSide`() {
        val size = blurTextureSize(1080, 2400)
        assertTrue(maxOf(size.width, size.height) <= BlurTextureLongSide)
        assertEquals(BlurTextureLongSide, size.height)
        // 宽高比与屏幕一致（四舍五入误差内）
        assertEquals(1080f / 2400f, size.width.toFloat() / size.height, 0.01f)
    }

    @Test
    fun `textureSizeKeepsSmallScreensUnchanged`() {
        assertEquals(IntSize(320, 480), blurTextureSize(320, 480))
    }

    @Test
    fun `textureSizeRejectsInvalidScreens`() {
        assertEquals(IntSize.Zero, blurTextureSize(0, 2400))
        assertEquals(IntSize.Zero, blurTextureSize(1080, -1))
    }

    @Test
    fun `radiusScalesWithTextureRatio`() {
        val screen = IntSize(1080, 2400)
        val texture = blurTextureSize(screen.width, screen.height)
        // 纹理相对屏幕的线性缩放：半径按同比例折算，拉伸回全屏后视觉量一致
        val scale = texture.width.toFloat() / screen.width
        val radiusPx = blurTextureRadiusPx(
            radiusDp = 30f,
            density = 3f,
            screen = screen,
            texture = texture,
        )
        assertEquals(30f * 3f * scale, radiusPx.toFloat(), 1f)
    }

    @Test
    fun `radiusIsZeroWhenBlurDisabledOrScreenInvalid`() {
        val screen = IntSize(1080, 2400)
        val texture = blurTextureSize(screen.width, screen.height)
        assertEquals(0, blurTextureRadiusPx(0f, 3f, screen, texture))
        assertEquals(0, blurTextureRadiusPx(30f, 0f, screen, texture))
        assertEquals(0, blurTextureRadiusPx(30f, 3f, IntSize.Zero, texture))
    }

    @Test
    fun `cardFrostRadiusIsEightDp`() {
        // 课程卡磨砂的固有半径（背景模糊之上的再模糊档）
        assertEquals(8f, CardFrostBlurRadius.value, 0f)
    }

    @Test
    fun `cardFrostBrightnessDeltaReplacesNeutralTint`() {
        // 卡面亮度档：原 18% 白/黑纱 + 60% 半透明卡底改为纯亮度 ±45%（浅色提亮 / 深色压暗）
        assertEquals(0.45f, CardFrostBrightnessDelta, 0f)
    }
}
