package com.fangyi.classpp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.sp
import androidx.glance.text.FontWeight
import androidx.glance.unit.ColorProvider
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 小组件字重守卫：全部文字统一 Medium 档——走 sans-serif-medium 系统字体族拿真 500，
 * 不能再叠加 `FontWeight.Medium`（Glance 的 Medium 底层是 textStyle=bold，会变回粗体）。
 */
class WidgetThemeTest {

    private val colors = WidgetColors(
        dark = false,
        background = Color.White,
        surface = Color.White,
        onSurface = Color.Black,
        secondaryText = Color.Gray,
        primary = Color.Blue,
    )

    @Test
    fun allWidgetTextUsesRealMediumFamily() {
        val styles = widgetTextStyles(colors)
        listOf(
            styles.headerTitle,
            styles.headerMeta,
            styles.courseTitle,
            styles.courseMeta,
            styles.courseCountdown,
            styles.empty,
        ).forEach { style ->
            assertEquals("sans-serif-medium", style.fontFamily?.family)
            assertEquals(FontWeight.Normal, style.fontWeight)
        }
        assertEquals(14.sp, styles.empty.fontSize)
    }

    @Test
    fun countdownIsFourteenSpPrimary() {
        val styles = widgetTextStyles(colors)
        assertEquals(14.sp, styles.courseCountdown.fontSize)
        assertEquals(ColorProvider(Color.Blue), styles.courseCountdown.color)
    }
}
