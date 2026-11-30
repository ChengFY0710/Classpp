package com.fangyi.classpp.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.font.FontWeight as ComposeFontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.glance.text.FontWeight as GlanceFontWeight
import androidx.glance.text.TextStyle as GlanceTextStyle
import androidx.glance.unit.ColorProvider
import com.fangyi.classpp.data.model.CourseColor
import com.fangyi.classpp.ui.schedule.CourseColor as UiCourseColor
import com.fangyi.classpp.ui.schedule.barColor

/**
 * 桌面小组件（Glance）的取色与文字样式：widget 侧不写色值。
 *
 * - 颜色：深浅与主题色经 [ThemePreferences] 解析后走 [buildClassppColorScheme] /
 *   [buildClassppColors]，与 App 内完全同源（主题色八档、深色 surface、次级文字灰都跟随）。
 * - 文字：组件专用字号与字重——顶部标题与「今日 X 节」计数同为 14sp Bold（设计字重
 *   DemiBold，计数用次级灰）、课程名 14sp Medium、时间·地点 12sp Normal；空态提示仍取
 *   [ClassppTextTokens.emptyHint]。
 *
 * 平台限制（Glance 1.2.0，已登记到 docs/字体使用规范.md 第 14 节）：
 * 1. `androidx.glance.text.FontWeight` 只有 Normal / Medium / Bold，**没有 DemiBold /
 *    SemiBold(600)**，600 原值会落到 Normal。且 Glance 的 Medium 与 Bold 底层
 *    TextAppearance 都是 `textStyle=bold`、视觉等同粗体：组件标题按设计 DemiBold 的
 *    强调级直接用 Bold 呈现（Compose Bold 全局禁用的唯一例外）。
 * 2. `TextStyle` 没有 lineHeight / fontFeatureSettings：单行短文本按系统行高渲染，
 *    时间数字不做 tnum——组件内文字不会原地换值，没有抖动问题。
 */
internal data class WidgetColors(
    val dark: Boolean,
    /** 组件整体底：与课表页页面底同源（background），课程行在其上作 surface 行卡。 */
    val background: Color,
    val surface: Color,
    val onSurface: Color,
    val secondaryText: Color,
    val primary: Color,
    /** 当前节行的选中底：规范里的「行选择卡选中底」不透明实色。 */
    val currentRowBackground: Color,
) {
    /** 非当前课程的竖条：课程 18 色与课表 / 日程同源（浅深映射由 barColor 统一给出）。 */
    fun courseBar(color: CourseColor): Color =
        UiCourseColor.valueOf(color.name).barColor(dark)
}

/** widget 用到的全部文字样式：前四档为组件专用字号，空态沿用 App token。 */
internal data class WidgetTextStyles(
    /** 顶部「第 N 周 · 周X」：14sp Bold（设计字重 DemiBold），主文字色。 */
    val headerTitle: GlanceTextStyle,
    /** 顶部「今日 N 节」：14sp Bold（与标题同字号字重），次级灰。 */
    val headerMeta: GlanceTextStyle,
    /** 课程名：14sp Medium，主文字色。 */
    val courseTitle: GlanceTextStyle,
    /** 时间 · 地点：12sp Normal，次级灰。 */
    val courseMeta: GlanceTextStyle,
    /** 空态提示：emptyHint（14sp Normal），次级灰。 */
    val empty: GlanceTextStyle,
)

/** 按当前 App 外观（手动深浅 / 主题色）解析 widget 取色。 */
internal fun resolveWidgetColors(context: Context): WidgetColors {
    val dark = resolveWidgetDarkTheme(context)
    val accent = ThemePreferences.loadAccent(context)
    val scheme = buildClassppColorScheme(dark, accent)
    val colors = buildClassppColors(dark, accent)
    return WidgetColors(
        dark = dark,
        background = scheme.background,
        surface = scheme.surface,
        onSurface = scheme.onSurface,
        secondaryText = colors.secondaryText,
        primary = scheme.primary,
        currentRowBackground = colors.primaryContainerSolid,
    )
}

/** 外观模式 → 当前是否深色；与 MainActivity 首帧判定同一口径（跟随系统时读当前配置）。 */
internal fun resolveWidgetDarkTheme(context: Context): Boolean =
    when (ThemePreferences.load(context)) {
        ThemeMode.System ->
            (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                Configuration.UI_MODE_NIGHT_YES
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }

// 组件专用字号（设计指定，均取自 UI 阶梯档位）
private val WidgetHeaderFontSize = 14.sp
private val WidgetCourseTitleFontSize = 14.sp
private val WidgetCourseMetaFontSize = 12.sp
// 顶部标题设计字重 DemiBold(600)：Glance 无 600，按 Bold 呈现（Glance 的 Medium 底层同为 bold）
private val WidgetHeaderWeight = GlanceFontWeight.Bold

internal fun widgetTextStyles(colors: WidgetColors): WidgetTextStyles = WidgetTextStyles(
    headerTitle = widgetStyle(WidgetHeaderFontSize, WidgetHeaderWeight, colors.onSurface),
    headerMeta = widgetStyle(WidgetHeaderFontSize, WidgetHeaderWeight, colors.secondaryText),
    courseTitle = widgetStyle(WidgetCourseTitleFontSize, GlanceFontWeight.Medium, colors.onSurface),
    courseMeta = widgetStyle(WidgetCourseMetaFontSize, GlanceFontWeight.Normal, colors.secondaryText),
    empty = ClassppTextTokens.emptyHint.toWidgetStyle(colors.secondaryText),
)

private fun widgetStyle(
    fontSize: TextUnit,
    fontWeight: GlanceFontWeight,
    color: Color,
): GlanceTextStyle = GlanceTextStyle(
    color = ColorProvider(color),
    fontSize = fontSize,
    fontWeight = fontWeight,
)

private fun ComposeTextStyle.toWidgetStyle(color: Color): GlanceTextStyle = GlanceTextStyle(
    color = ColorProvider(color),
    fontSize = fontSize,
    fontWeight = fontWeight.toWidgetWeight(),
)

/** 600+ → Bold（Glance 无 SemiBold，标题级强调按 Bold 呈现）；500 → Medium；其余 Normal。 */
private fun ComposeFontWeight?.toWidgetWeight(): GlanceFontWeight = when {
    this == null -> GlanceFontWeight.Normal
    weight >= 600 -> GlanceFontWeight.Bold
    weight >= 500 -> GlanceFontWeight.Medium
    else -> GlanceFontWeight.Normal
}
