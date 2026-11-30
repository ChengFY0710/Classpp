package com.fangyi.classpp.ui.theme

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.sp
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.text.FontFamily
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
 * - 文字：组件专用字号与字重——顶部标题与「今日 X 节」计数 14sp Medium（计数用次级
 *   灰）、课程名 14sp Medium、时间·地点 12sp Medium、当前节倒计时「XX 分钟后」14sp
 *   Medium（primary）、空态提示 14sp Medium（字号取 [ClassppTextTokens.emptyHint]）；
 *   层级只靠字号与颜色区分。
 *
 * 平台限制（Glance 1.2.0 + 小米字体映射，已登记到 docs/字体使用规范.md 第 14 节）：
 * 1. `androidx.glance.text.FontWeight` 只有 Normal / Medium / Bold，**没有 SemiBold(600)**，
 *    且其 Medium 底层 TextAppearance 实为 `textStyle=bold`：字重一律经系统字体族
 *    （FontFamily → TypefaceSpan）表达。
 * 2. 组件全部文字用 Medium(500) 档：`sans-serif-medium` 族 + Normal，小米映射到
 *    MiSansVF `wght=380`，其他设备取族内真 500。族名由系统字体解析，OEM / 主题字体
 *    缺少对应族时会回退。
 * 3. 小米的 sans-serif 族把 weight 600 / 700 映射到 `wght=450`（DemiBold），MIUI 别名
 *    `mipro-semibold`（weight 800）映射到 `wght=520`（SemiBold）；两档分别偏细 / 偏重，
 *    组件未采用 SemiBold。
 * 4. `TextStyle` 没有 lineHeight / fontFeatureSettings：单行短文本按系统行高渲染，
 *    时间数字不做 tnum——组件内文字不会原地换值，没有抖动问题。
 */
internal data class WidgetColors(
    val dark: Boolean,
    /** 组件整体底：与课表页页面底同源（background），课程行在其上作 surface 行卡。 */
    val background: Color,
    /** 课程行底：正在上课也不换底，当前节只靠 2dp primary 描边 + 行尾倒计时区分。 */
    val surface: Color,
    val onSurface: Color,
    val secondaryText: Color,
    /** 强调色：当前节描边、竖条、倒计时文字。 */
    val primary: Color,
) {
    /** 非当前课程的竖条：课程 18 色与课表 / 日程同源（浅深映射由 barColor 统一给出）。 */
    fun courseBar(color: CourseColor): Color =
        UiCourseColor.valueOf(color.name).barColor(dark)
}

/** widget 用到的全部文字样式：标题 / 课程名 / 时间·地点 / 倒计时为组件专用字号，空态沿用 App token。 */
internal data class WidgetTextStyles(
    /** 顶部「第 N 周 · 周X」：14sp Medium（sans-serif-medium），主文字色。 */
    val headerTitle: GlanceTextStyle,
    /** 顶部「今日 N 节」：14sp Medium（与标题同字号字重），次级灰。 */
    val headerMeta: GlanceTextStyle,
    /** 课程名：14sp Medium（与标题同档），主文字色。 */
    val courseTitle: GlanceTextStyle,
    /** 时间 · 地点：12sp Medium（sans-serif-medium 真 500），次级灰。 */
    val courseMeta: GlanceTextStyle,
    /** 当前节行尾倒计时「XX 分钟后」：14sp Medium，primary 与描边同色。 */
    val courseCountdown: GlanceTextStyle,
    /** 空态提示：emptyHint 字号 14sp + Medium（sans-serif-medium 真 500），次级灰。 */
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
private val WidgetCourseCountdownFontSize = 14.sp
// 组件全部文字 Medium(500)：FontWeight.Medium 底层实为 bold，改走系统字体族 sans-serif-medium
private val WidgetMediumFamily = FontFamily("sans-serif-medium")

internal fun widgetTextStyles(colors: WidgetColors): WidgetTextStyles = WidgetTextStyles(
    headerTitle = widgetStyle(
        WidgetHeaderFontSize,
        GlanceFontWeight.Normal,
        colors.onSurface,
        fontFamily = WidgetMediumFamily,
    ),
    headerMeta = widgetStyle(
        WidgetHeaderFontSize,
        GlanceFontWeight.Normal,
        colors.secondaryText,
        fontFamily = WidgetMediumFamily,
    ),
    courseTitle = widgetStyle(
        WidgetCourseTitleFontSize,
        GlanceFontWeight.Normal,
        colors.onSurface,
        fontFamily = WidgetMediumFamily,
    ),
    courseMeta = widgetStyle(
        WidgetCourseMetaFontSize,
        GlanceFontWeight.Normal,
        colors.secondaryText,
        fontFamily = WidgetMediumFamily,
    ),
    courseCountdown = widgetStyle(
        WidgetCourseCountdownFontSize,
        GlanceFontWeight.Normal,
        colors.primary,
        fontFamily = WidgetMediumFamily,
    ),
    empty = ClassppTextTokens.emptyHint.toWidgetStyle(
        colors.secondaryText,
        GlanceFontWeight.Normal,
        fontFamily = WidgetMediumFamily,
    ),
)

/**
 * 固定色 provider：走官方的 day/night 工厂（两端同色即固定色）。
 * 不能自己实现 [ColorProvider] 接口——Glance 的文本翻译器只识别官方几种实现
 * （固定色 / 资源色 / day-night），自定义实现会被跳过、文字退回 Launcher 默认色。
 * 也不用单色工厂 `ColorProvider(Color)`——部分 lint 版本会把它误判为同文件里
 * `@RestrictTo(LIBRARY_GROUP)` 的 `@ColorRes` 重载。
 */
internal fun fixedColorProvider(color: Color): ColorProvider =
    DayNightColorProvider(color, color)

private fun widgetStyle(
    fontSize: TextUnit,
    fontWeight: GlanceFontWeight,
    color: Color,
    fontFamily: FontFamily? = null,
): GlanceTextStyle = GlanceTextStyle(
    color = fixedColorProvider(color),
    fontSize = fontSize,
    fontWeight = fontWeight,
    fontFamily = fontFamily,
)

private fun ComposeTextStyle.toWidgetStyle(
    color: Color,
    fontWeight: GlanceFontWeight,
    fontFamily: FontFamily? = null,
): GlanceTextStyle = GlanceTextStyle(
    color = fixedColorProvider(color),
    fontSize = fontSize,
    fontWeight = fontWeight,
    fontFamily = fontFamily,
)
