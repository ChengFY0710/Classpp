package com.fangyi.classpp.ui

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 壁纸明暗判定（亮像素占比口径）的纯 JVM 用例 */
class WallpaperToneTest {
    @Test
    fun `brightShareBelowHalfIsDark`() {
        assertTrue(WallpaperTone.isDark(0f))
        assertTrue(WallpaperTone.isDark(0.3f))
        assertTrue(WallpaperTone.isDark(0.49f))
    }

    @Test
    fun `brightShareAtOrAboveHalfIsLight`() {
        // 恰好 50% 泛白即判浅色（阈值含等号）
        assertFalse(WallpaperTone.isDark(WallpaperTone.BrightShareForLight))
        assertFalse(WallpaperTone.isDark(0.8f))
        assertFalse(WallpaperTone.isDark(1f))
    }

    @Test
    fun `brightLumaIsStrictlyWhiteBias`() {
        // 「很白很亮」的下限必须显著高于中灰，否则口径会退回旧的平均亮度判定
        assertTrue(WallpaperTone.BrightLuma >= 0.8f)
        assertTrue(WallpaperTone.BrightShareForLight > 0f)
        assertTrue(WallpaperTone.BrightShareForLight <= 1f)
    }
}
