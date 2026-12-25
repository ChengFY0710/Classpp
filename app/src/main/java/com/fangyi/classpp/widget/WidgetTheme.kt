package com.fangyi.classpp.widget

import android.content.Context
import android.content.res.Configuration
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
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
import com.fangyi.classpp.ui.schedule.ScheduleCardStyle
import com.fangyi.classpp.ui.schedule.ScheduleCardTintAlpha
import com.fangyi.classpp.ui.schedule.ScheduleCardTitleDim
import com.fangyi.classpp.ui.schedule.barColor
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.ThemeMode
import com.fangyi.freshui.theme.ThemePreferences
import com.fangyi.freshui.theme.buildFreshColorScheme
import com.fangyi.freshui.theme.buildFreshColors
import com.fangyi.freshui.theme.darkened

/**
 * 桌面小组件（Glance）的取色与文字样式：widget 侧不写色值。
 *
 * - 颜色：深浅与主题色（九档预设或自定义）经 [ThemePreferences] 解析后走
 *   [buildFreshColorScheme] / [buildFreshColors]，与 App 内完全同源（深色 surface、
 *   次级文字灰等派生槽位都跟随）。
 * - 样式：[ScheduleCardStyle] 由小部件设置页的样式偏好解析后传入（跟随课表 = 课表页当前
 *   样式）。「简约高级」= 组件底 background、课程行白卡；「明快清新」= 组件底 surface、
 *   行卡与文字配色同课表页明快清新课程卡（[courseCard] / [courseTitle] / [courseMeta]）。
 * - 文字：组件专用字号与字重——顶部标题与日历图标 14sp Medium（`onSurface`，与课程名同
 *   档实色）、「今日 X 节」计数 14sp Medium（次级灰）、课程名 14sp Medium、时间·地点 12sp
 *   Medium、当前节倒计时「XX 分钟后」14sp Medium（课程色）、空态提示 14sp Medium（字号取
 *   [FreshTextTokens.emptyHint]）；层级只靠字号与颜色区分。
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
    /** 是否「明快清新」：决定组件底、行卡混色与逐行文字取色（见 [courseCard] 等）。 */
    val brightFresh: Boolean,
    /** 组件整体底：简约高级 = 页面底 background；明快清新 = 页面底 surface。 */
    val background: Color,
    /** 简约高级课程行底：正在上课也不换底；明快清新行卡取 [courseCard] 的课程色混色。 */
    val surface: Color,
    /** 课程不足时补齐行位的空白卡底：简约高级 = surface（白卡），明快清新 = background（页面灰）。 */
    val placeholder: Color,
    val onSurface: Color,
    val secondaryText: Color,
    /** 主题强调色：随快照保留（当前节的竖条 / 倒计时已改用课程色）。 */
    val primary: Color,
) {
    /** 课程竖条：课程 18 色与课表 / 日程同源（自定义色同走 barColor 派生）。 */
    fun courseBar(color: CourseColor, customColorArgb: Long? = null): Color =
        UiCourseColor.from(color, customColorArgb).barColor(dark)

    /**
     * 课程行卡底：明快清新 = 当前板课程色 [ScheduleCardTintAlpha] 预混到页面底 surface
     * （同课表页课程卡，不透明）；简约高级 = surface 白卡。
     */
    fun courseCard(color: CourseColor, customColorArgb: Long? = null): Color =
        if (brightFresh) {
            courseBar(color, customColorArgb).copy(alpha = ScheduleCardTintAlpha)
                .compositeOver(surface)
        } else {
            surface
        }

    /**
     * 课程名：明快清新 = 反板课程色（浅色主题用深色板、深色主题用浅色板）再同比压暗一档
     * （同课表页课程卡标题）；简约高级 = onSurface。
     */
    fun courseTitle(color: CourseColor, customColorArgb: Long? = null): Color =
        if (brightFresh) {
            UiCourseColor.from(color, customColorArgb).barColor(dark = !dark)
                .darkened(ScheduleCardTitleDim)
        } else {
            onSurface
        }

    /**
     * 时间 · 地点：明快清新 = 当前板课程色（同课表页教师 / 地点 / 起止时间）；简约高级 =
     * secondaryText。
     */
    fun courseMeta(color: CourseColor, customColorArgb: Long? = null): Color =
        if (brightFresh) courseBar(color, customColorArgb) else secondaryText
}

/** widget 用到的静态文字样式：标题 / 空态沿用 App token，课程行文字逐行按课程色构造。 */
internal data class WidgetTextStyles(
    /** 顶部「第 N 周 · 周X」：14sp Medium（sans-serif-medium），与日历图标同为 `onSurface`。 */
    val headerTitle: GlanceTextStyle,
    /** 顶部「今日 N 节」：14sp Medium（与标题同字号字重），次级灰。 */
    val headerMeta: GlanceTextStyle,
    /** 空态提示：emptyHint 字号 14sp + Medium（sans-serif-medium 真 500），次级灰。 */
    val empty: GlanceTextStyle,
)

/**
 * 按当前 App 外观（手动深浅 / 主题色）与小组件样式解析 widget 取色。
 * [scheduleStyle] 由调用方经 `WidgetStyle.resolveScheduleStyle` 解析后传入。
 */
internal fun resolveWidgetColors(
    context: Context,
    scheduleStyle: ScheduleCardStyle,
): WidgetColors {
    val dark = resolveWidgetDarkTheme(context)
    val accent = ThemePreferences.loadAccent(context)
    val scheme = buildFreshColorScheme(dark, accent)
    val colors = buildFreshColors(dark, accent)
    val brightFresh = scheduleStyle == ScheduleCardStyle.BrightFresh
    return WidgetColors(
        dark = dark,
        brightFresh = brightFresh,
        // 明快清新页面底转 surface、补白卡转页面灰 background（白卡在 surface 上会隐形）
        background = if (brightFresh) scheme.surface else scheme.background,
        surface = scheme.surface,
        placeholder = if (brightFresh) scheme.background else scheme.surface,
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
    empty = FreshTextTokens.emptyHint.toWidgetStyle(
        colors.secondaryText,
        GlanceFontWeight.Normal,
        fontFamily = WidgetMediumFamily,
    ),
)

/** 课程名样式：14sp Medium（与标题同档），颜色逐行传入（简约高级 onSurface、明快清新反板压暗课程色）。 */
internal fun widgetCourseTitleStyle(color: Color): GlanceTextStyle = widgetStyle(
    WidgetCourseTitleFontSize,
    GlanceFontWeight.Normal,
    color,
    fontFamily = WidgetMediumFamily,
)

/** 时间 · 地点样式：12sp Medium（sans-serif-medium 真 500），颜色逐行传入（明快清新取当前板课程色）。 */
internal fun widgetCourseMetaStyle(color: Color): GlanceTextStyle = widgetStyle(
    WidgetCourseMetaFontSize,
    GlanceFontWeight.Normal,
    color,
    fontFamily = WidgetMediumFamily,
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

/** 当前节行尾倒计时：字号 / 字重与课程行同档，颜色取当前课程的课程色（逐行构造）。 */
internal fun widgetCountdownStyle(color: Color): GlanceTextStyle = widgetStyle(
    WidgetCourseCountdownFontSize,
    GlanceFontWeight.Normal,
    color,
    fontFamily = WidgetMediumFamily,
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
