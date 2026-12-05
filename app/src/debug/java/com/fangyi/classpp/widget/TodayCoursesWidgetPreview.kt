@file:OptIn(ExperimentalGlancePreviewApi::class)

package com.fangyi.classpp.widget

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.toArgb
import androidx.glance.preview.ExperimentalGlancePreviewApi
import androidx.glance.preview.Preview
import com.fangyi.classpp.data.model.CourseColor
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.ThemeAccent
import com.fangyi.freshui.theme.buildFreshColorScheme
import com.fangyi.freshui.theme.buildFreshColors

/**
 * 「今日课程」小组件的 IDE 预览（仅 debug 构建，release 源集不含本文件）。
 *
 * Glance 布局不能直接用 Compose 的 @Preview（布局走 GlanceApplier 而非 Compose UI 节点），
 * 这里走官方预览通道：androidx.glance.preview.Preview 注解 + debugImplementation 的
 * glance-preview / glance-appwidget-preview（Android Studio Koala Feature Drop 及以上支持）。
 * IDE 会把 [TodayCoursesWidgetContent] 经真实 Glance 管线渲染成 RemoteViews 再展示，
 * 与桌面实际效果一致；注解的 widthDp / heightDp 即 LocalSize，行数自适应
 * （maxRowsForHeight）在预览里同样生效。
 *
 * 取色固定为默认主题色（ThemeAccent.Blue），不读 ThemePreferences，保证预览稳定可复现。
 * 注解只支持 widthDp / heightDp 两个参数（无 uiMode / name），两种样式 × 深浅色各写一个
 * 预览函数（明快清新见 `previewState(brightFresh = true)`）。
 * 示例数据风格与组件选择器预览（providePreview）一致：中间一节为当前节高亮。
 */

/** 示例课表：5 节，14:30 一节为当前节，nowMinute 取 15:00。 */
private fun previewEntries(colors: WidgetColors): List<WidgetCourseRow> = listOf(
    previewRow(colors, "p1", "高等数学 A1", "学武楼 C201", CourseColor.Blue, 8 * 60, 9 * 60 + 40),
    previewRow(colors, "p2", "大学英语 II", "海韵教学楼 402", CourseColor.Teal, 10 * 60 + 10, 11 * 60 + 50),
    previewRow(
        colors, "p3", "电路原理", "学武楼 A206", CourseColor.Orange,
        14 * 60 + 30, 16 * 60 + 10, current = true,
    ),
    previewRow(colors, "p4", "数据结构", "海韵教学楼 305", CourseColor.Purple, 16 * 60 + 20, 18 * 60),
    previewRow(colors, "p5", "大学物理实验", "物理楼 114", CourseColor.Green, 19 * 60 + 10, 20 * 60 + 50),
)

private fun previewRow(
    colors: WidgetColors,
    id: String,
    name: String,
    location: String,
    color: CourseColor,
    startMinute: Int,
    endMinute: Int,
    current: Boolean = false,
) = WidgetCourseRow(
    courseId = id,
    name = name,
    location = location,
    barColor = colors.courseBar(color).toArgb(),
    cardColor = colors.courseCard(color).toArgb(),
    titleColor = colors.courseTitle(color).toArgb(),
    metaColor = colors.courseMeta(color).toArgb(),
    startMinute = startMinute,
    endMinute = endMinute,
    current = current,
)

private fun previewState(dark: Boolean, brightFresh: Boolean = false): TodayCoursesWidgetState {
    val colors = previewWidgetColors(dark, brightFresh)
    return TodayCoursesWidgetState(
        hasSchedule = true,
        weekNumber = 12,
        weekday = 4,
        nowMinute = 15 * 60,
        palette = colors.toPalette(),
        entries = previewEntries(colors),
    )
}

/** 与 resolveWidgetColors 同源（同一套 build 函数），但深浅固定、主题色固定为默认蓝。 */
private fun previewWidgetColors(dark: Boolean, brightFresh: Boolean): WidgetColors {
    val defaultAccent = AccentSpec.Preset(ThemeAccent.Blue)
    val scheme = buildFreshColorScheme(dark, defaultAccent)
    val colors = buildFreshColors(dark, defaultAccent)
    return WidgetColors(
        dark = dark,
        brightFresh = brightFresh,
        background = if (brightFresh) scheme.surface else scheme.background,
        surface = scheme.surface,
        placeholder = if (brightFresh) scheme.background else scheme.surface,
        onSurface = scheme.onSurface,
        secondaryText = colors.secondaryText,
        primary = scheme.primary,
    )
}

/** 浅色：4×2 基准 157dp（真机实测 2 格高度）、最小尺寸一档、拉高全显。 */
@Preview(widthDp = 320, heightDp = 157)
@Preview(widthDp = 250, heightDp = 110)
@Preview(widthDp = 320, heightDp = 300)
@Composable
private fun TodayCoursesWidgetPreviewLight() {
    TodayCoursesWidgetContent(previewState(dark = false))
}

/** 深色：4×2 基准 157dp。 */
@Preview(widthDp = 320, heightDp = 157)
@Composable
private fun TodayCoursesWidgetPreviewDark() {
    TodayCoursesWidgetContent(previewState(dark = true))
}

/** 明快清新（浅色）：4×2 基准 157dp，课程行取课程色浅底。 */
@Preview(widthDp = 320, heightDp = 157)
@Composable
private fun TodayCoursesWidgetPreviewBrightFreshLight() {
    TodayCoursesWidgetContent(previewState(dark = false, brightFresh = true))
}

/** 明快清新（深色）：4×2 基准 157dp。 */
@Preview(widthDp = 320, heightDp = 157)
@Composable
private fun TodayCoursesWidgetPreviewBrightFreshDark() {
    TodayCoursesWidgetContent(previewState(dark = true, brightFresh = true))
}

/** 今日全部结束、明日有课：整卡换成明日课程（标题换成明日星期 +「明日 N 节」）。 */
@Preview(widthDp = 320, heightDp = 157)
@Composable
private fun TodayCoursesWidgetPreviewTomorrow() {
    val state = previewState(dark = false)
    TodayCoursesWidgetContent(
        state.copy(
            showingTomorrow = true,
            weekday = 5,
            entries = state.entries.take(2).map { it.copy(current = false) },
        ),
    )
}

/** 浅色无课：当天没有课的空态。 */
@Preview(widthDp = 320, heightDp = 157)
@Composable
private fun TodayCoursesWidgetPreviewEmpty() {
    TodayCoursesWidgetContent(previewState(dark = false).copy(entries = emptyList()))
}

/** 浅色只剩一节：另一行用白卡占位。 */
@Preview(widthDp = 320, heightDp = 157)
@Composable
private fun TodayCoursesWidgetPreviewSingleCourse() {
    val state = previewState(dark = false)
    TodayCoursesWidgetContent(state.copy(entries = state.entries.filter { it.current }))
}
