package com.fangyi.classpp.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.unit.sp
import androidx.glance.text.FontWeight
import com.fangyi.classpp.data.model.CourseColor
import com.fangyi.classpp.ui.schedule.ScheduleCardTintAlpha
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 小组件字重守卫：全部文字统一 Medium 档——走 sans-serif-medium 系统字体族拿真 500，
 * 不能再叠加 `FontWeight.Medium`（Glance 的 Medium 底层是 textStyle=bold，会变回粗体）。
 * 同时覆盖两种小组件样式的课程行取色分支。
 */
class WidgetThemeTest {

    private val colors = WidgetColors(
        dark = false,
        brightFresh = false,
        background = Color.White,
        surface = Color.White,
        placeholder = Color.LightGray,
        onSurface = Color.Black,
        secondaryText = Color.Gray,
        primary = Color.Blue,
    )

    private val brightFreshColors = colors.copy(brightFresh = true)

    @Test
    fun allWidgetTextUsesRealMediumFamily() {
        val styles = widgetTextStyles(colors)
        listOf(
            styles.headerTitle,
            styles.headerMeta,
            widgetCourseTitleStyle(Color.Black),
            widgetCourseMetaStyle(Color.Gray),
            widgetCountdownStyle(Color.Black),
            styles.empty,
        ).forEach { style ->
            assertEquals("sans-serif-medium", style.fontFamily?.family)
            assertEquals(FontWeight.Normal, style.fontWeight)
        }
        assertEquals(14.sp, styles.empty.fontSize)
    }

    @Test
    fun countdownIsFourteenSpCourseColor() {
        // 倒计时样式逐行按课程色构造：字号 14sp，颜色原样透传
        val style = widgetCountdownStyle(Color.Blue)
        assertEquals(14.sp, style.fontSize)
        assertEquals(fixedColorProvider(Color.Blue), style.color)
    }

    @Test
    fun headerTitleUsesSecondaryText() {
        // 顶部标题与「今日 N 节」同为次级灰；日历图标 tint 在 Content 里取同一份 secondaryText
        val styles = widgetTextStyles(colors)
        assertEquals(fixedColorProvider(Color.Gray), styles.headerTitle.color)
        assertEquals(fixedColorProvider(Color.Gray), styles.headerMeta.color)
    }

    @Test
    fun simpleStyleKeepsSurfaceCardAndDefaultTextColors() {
        // 简约高级：白卡 + onSurface 标题 + secondaryText 描述
        assertEquals(colors.surface, colors.courseCard(CourseColor.Purple))
        assertEquals(colors.onSurface, colors.courseTitle(CourseColor.Purple))
        assertEquals(colors.secondaryText, colors.courseMeta(CourseColor.Purple))
    }

    @Test
    fun brightFreshTintsCardAndUsesCourseColorText() {
        val bar = brightFreshColors.courseBar(CourseColor.Purple)
        // 行卡底 = 课程色 15% 预混到 surface（同课表页明快清新）
        assertEquals(
            bar.copy(alpha = ScheduleCardTintAlpha).compositeOver(brightFreshColors.surface),
            brightFreshColors.courseCard(CourseColor.Purple),
        )
        // 标题不再用 onSurface：取反板课程色压暗，必然与当前板竖条色不同
        assertNotEquals(brightFreshColors.onSurface, brightFreshColors.courseTitle(CourseColor.Purple))
        assertNotEquals(bar, brightFreshColors.courseTitle(CourseColor.Purple))
        // 描述 = 当前板课程色（与竖条同色）
        assertEquals(bar, brightFreshColors.courseMeta(CourseColor.Purple))
    }

    @Test
    fun brightFreshTitleUsesOppositePalette() {
        val darkMode = brightFreshColors.copy(dark = true)
        // 深色主题的反板 = 浅色板：标题应比深色板竖条更亮（通道和更大）
        val title = darkMode.courseTitle(CourseColor.Purple)
        val bar = darkMode.courseBar(CourseColor.Purple)
        val titleSum = title.red + title.green + title.blue
        val barSum = bar.red + bar.green + bar.blue
        assertTrue("反板标题应比当前板竖条更亮", titleSum > barSum)
    }
}
