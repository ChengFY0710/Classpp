package com.fangyi.freshui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 自定义主题色守卫：浅色主色精确采用种子、深色主色按感知亮度提亮、
 * primary/onPrimary 全色相扫色满足 WCAG AA、灰种子保持中性、持久化编解码回退。
 */
class CustomAccentTest {

    @Test
    fun seedIsUsedVerbatimAsLightPrimary() {
        val seed = Color(0xFF3366CC)
        assertEquals(seed, AccentSpec.Custom(seed).primary(false))
    }

    @Test
    fun darkPrimaryIsLiftedToTargetLuminanceAcrossHues() {
        val target = 0.40f
        for (hue in 0 until 360 step 30) {
            for (saturation in listOf(0.3f, 0.7f, 1f)) {
                val seed = Color.hsv(hue.toFloat(), saturation, 0.45f)
                val darkPrimary = AccentSpec.Custom(seed).primary(true)
                assertEquals(
                    "hue=$hue saturation=$saturation 深色主色未落在感知亮度目标附近",
                    target,
                    darkPrimary.luminance(),
                    0.03f,
                )
            }
        }
    }

    @Test
    fun alreadyBrightSeedStaysUnchangedInDarkTheme() {
        val brightSeed = Color(0xFFFFF59D)
        assertEquals(brightSeed, AccentSpec.Custom(brightSeed).primary(true))
    }

    @Test
    fun everyCustomSeedMeetsAaContrastBetweenPrimaryAndOnPrimary() {
        for (hue in 0 until 360 step 15) {
            for (saturation in listOf(0.15f, 0.5f, 1f)) {
                for (value in listOf(0.35f, 0.6f, 0.85f)) {
                    val accent = AccentSpec.Custom(Color.hsv(hue.toFloat(), saturation, value))
                    assertTrue(
                        "hue=$hue s=$saturation v=$value 浅色 primary/onPrimary 对比度不足 4.5:1",
                        contrastRatio(accent.primary(false), accent.onPrimary(false)) >= 4.5,
                    )
                    assertTrue(
                        "hue=$hue s=$saturation v=$value 深色 primary/onPrimary 对比度不足 4.5:1",
                        contrastRatio(accent.primary(true), accent.onPrimary(true)) >= 4.5,
                    )
                }
            }
        }
    }

    @Test
    fun graySeedKeepsDerivedNeutralsAchromatic() {
        val accent = AccentSpec.Custom(Color(0xFF808080))
        val neutrals = listOf(
            accent.background(false),
            accent.background(true),
            accent.surface(true),
            accent.secondaryText(false),
            accent.secondaryText(true),
            accent.secondaryGrey(false),
            accent.secondaryGrey(true),
            accent.onSurfaceCard(false),
            accent.onSurfaceCard(true),
            accent.outline(false),
            accent.outline(true),
            accent.scrim(false),
            accent.scrim(true),
        )
        // Color.hsl 输出按 8 位量化：明度恰落在半档中点时各通道可差 1 个色阶，属正常量化噪声
        val quantizationTolerance = 1.01f / 255f
        neutrals.forEach { color ->
            assertEquals(
                "灰主题派生色不应带色相偏置（红/绿）",
                color.red,
                color.green,
                quantizationTolerance,
            )
            assertEquals(
                "灰主题派生色不应带色相偏置（绿/蓝）",
                color.green,
                color.blue,
                quantizationTolerance,
            )
        }
    }

    @Test
    fun customScrimKeepsFixedAlpha() {
        val accent = AccentSpec.Custom(Color(0xFF007C8C))
        assertEquals(0x33 / 255f, accent.scrim(false).alpha, 1e-6f)
        assertEquals(0xBF / 255f, accent.scrim(true).alpha, 1e-6f)
    }

    @Test
    fun lightContainerSolidIsOpaqueSeedTint() {
        val solid = AccentSpec.Custom(Color(0xFF006FEF)).containerSolid(false)
        assertEquals(1f, solid.alpha, 0f)
        assertTrue("浅色选中底应是主色的浅色调", solid.luminance() > 0.8f)
    }

    @Test
    fun accentPersistenceRoundTrips() {
        assertEquals("Green", encodeAccent(AccentSpec.Preset(ThemeAccent.Green)))

        val custom = AccentSpec.Custom(Color(0xFF3366CC))
        assertEquals("custom:FF3366CC", encodeAccent(custom))
        assertEquals(custom, decodeAccent("custom:FF3366CC"))
        assertEquals(AccentSpec.Custom(Color(0xFF3366CC)), decodeAccent("custom:3366CC"))

        assertEquals(AccentSpec.Preset(ThemeAccent.SduRed), decodeAccent("SduRed"))
        assertEquals(DefaultAccentSpec, decodeAccent("custom:oops"))
        assertEquals(DefaultAccentSpec, decodeAccent("Nope"))
    }

    private fun contrastRatio(first: Color, second: Color): Double {
        val firstLuminance = first.luminance().toDouble()
        val secondLuminance = second.luminance().toDouble()
        return (maxOf(firstLuminance, secondLuminance) + 0.05) /
            (minOf(firstLuminance, secondLuminance) + 0.05)
    }
}
