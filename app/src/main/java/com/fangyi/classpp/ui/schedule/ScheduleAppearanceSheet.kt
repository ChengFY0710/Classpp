package com.fangyi.classpp.ui.schedule

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.fangyi.classpp.R
import com.fangyi.classpp.ui.settings.ScheduleSection
import com.fangyi.freshui.component.BackHandlerHidesKeyboard
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SheetImeBehavior
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.icon.FreshIcons
import dev.chrisbanes.haze.rememberHazeState

/**
 * 「课表外观」浮层（课表页顶栏「更多」菜单打开）：个性化子页「课表」分组整体迁入——
 * 课程卡片高度 / 圆角 / 字号滑条、「显示教师」「显示课程备注」「显示网格线」开关、
 * 课表样式选择行与课表背景图
 * （背景模式 / 换图 / 颜色模式 / 顶栏模糊样式 / 模糊 / 亮度）。个性化子页保留同一份设置（两处共用
 * [ScheduleSection]，接线与文案零分叉）；改动即改即生效，无确认/取消语义。
 *
 * 容器为 [OverlaySheet]，[halfScreenEnabled] = true：打开时只占可用区域下半、上滑可
 * 展开至全屏（浮层自带三档吸附手势）。无确认胶囊，右上只留「关闭」；返回键收起
 * （[BackHandlerHidesKeyboard]，本浮层无输入框，等价于普通返回关闭）。
 *
 * 状态纪律与个性化页一致：滑条与课表网格同读一份实时状态（[cardHeights] /
 * [cardCornerRadius] / [cardTextScale]）——浮层半屏时课表就在眼前，滑杆滑到哪课表就实时呈现到哪；
 * 每一档变化都经回调即时写回并落盘（开关/选择行/背景设置同样即改即存）。浮层的
 * haze 采样源挂在自身内容列上：顶栏磨砂（开关开启时）与卡内选择行的弹出菜单都从
 * 它采样，不跨到课表页取源。
 */
@Composable
internal fun ScheduleAppearanceSheet(
    daysPerWeek: Int,
    referenceDurationMinutes: Int,
    cardHeights: State<CardHeightScales>,
    onCardHeightsChange: (CardHeightScales) -> Unit,
    cardCornerRadius: State<Float>,
    onCardCornerRadiusChange: (Float) -> Unit,
    cardTextScale: State<Float>,
    onCardTextScaleChange: (Float) -> Unit,
    showTeacher: State<Boolean>,
    onShowTeacherChange: (Boolean) -> Unit,
    showCourseNote: State<Boolean>,
    onShowCourseNoteChange: (Boolean) -> Unit,
    showGridLines: State<Boolean>,
    onShowGridLinesChange: (Boolean) -> Unit,
    scheduleCardStyle: State<ScheduleCardStyle>,
    onScheduleCardStyleChange: (ScheduleCardStyle) -> Unit,
    scheduleBackground: State<ScheduleBackgroundSettings>,
    onScheduleBackgroundChange: (ScheduleBackgroundSettings) -> Unit,
    scheduleColorMode: State<ScheduleColorMode>,
    onScheduleColorModeChange: (ScheduleColorMode) -> Unit,
    visible: Boolean,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 返回键收起（本浮层无输入框，无需先收键盘；与课表设置浮层同一接线）
    BackHandlerHidesKeyboard(onBack = onDismiss)

    // 浮层内容列的 haze 采样源：顶栏磨砂与卡内选择行的弹出菜单同源采样
    val sheetHazeState = rememberHazeState()

    OverlaySheet(
        title = stringResource(R.string.schedule_appearance),
        confirmLabel = null,
        // 无确认语义：右上只留「关闭」（浮层规范：纯展示/即时生效浮层的唯一动作胶囊）
        rightAction = SheetTopAction(
            label = stringResource(R.string.detail_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        onDismiss = onDismiss,
        visible = visible,
        onDismissed = onDismissed,
        // 默认半屏展开：打开只占下半屏，上滑可展开至全屏（三档吸附由浮层实现）
        halfScreenEnabled = true,
        // 浮层内没有输入框：键盘让位整条链不接线
        imeBehavior = SheetImeBehavior.IgnoreIme,
        hazeState = sheetHazeState,
        modifier = modifier,
    ) {
        // 与个性化子页「课表」分组同一组件；浮层顶栏已有标题，不再显示分组标题
        ScheduleSection(
            daysPerWeek = daysPerWeek,
            referenceDurationMinutes = referenceDurationMinutes,
            title = null,
            cardHeights = cardHeights,
            onCardHeightsChange = onCardHeightsChange,
            cardCornerRadius = cardCornerRadius,
            onCardCornerRadiusChange = onCardCornerRadiusChange,
            cardTextScale = cardTextScale,
            onCardTextScaleChange = onCardTextScaleChange,
            showTeacher = showTeacher,
            onShowTeacherChange = onShowTeacherChange,
            showCourseNote = showCourseNote,
            onShowCourseNoteChange = onShowCourseNoteChange,
            showGridLines = showGridLines,
            onShowGridLinesChange = onShowGridLinesChange,
            scheduleCardStyle = scheduleCardStyle,
            onScheduleCardStyleChange = onScheduleCardStyleChange,
            scheduleBackground = scheduleBackground,
            onScheduleBackgroundChange = onScheduleBackgroundChange,
            scheduleColorMode = scheduleColorMode,
            onScheduleColorModeChange = onScheduleColorModeChange,
            hazeState = sheetHazeState,
        )
    }
}
