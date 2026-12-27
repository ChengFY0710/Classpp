package com.fangyi.classpp.ui.note

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.calendar.CalendarEventPlanner
import com.fangyi.classpp.data.model.Todo
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.topBarBlurOverhang
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.EditActionBarHeight
import com.fangyi.freshui.theme.EditActionIconSize
import com.fangyi.freshui.theme.EditActionInnerPadding
import com.fangyi.freshui.theme.EditActionLabelGap
import com.fangyi.freshui.theme.EditActionShape
import com.fangyi.freshui.theme.EditBarTopPadding
import com.fangyi.freshui.theme.LocalStatusBarInsets
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * 编辑顶栏在内容坐标系里的占位高（状态栏之上另算）：顶部留白 [EditBarTopPadding] +
 * 动作行高 [EditActionBarHeight]。比常规顶栏（TodoTopBar 的 TopBarRowSpace）高出的
 * 部分由宿主随进/退编辑动画补差让位——公开 internal 同 TopBarRowSpace 约定，宿主
 * 直接引用、不做手工镜像常量。
 */
internal val EditBarRowSpace = EditBarTopPadding + EditActionBarHeight

/**
 * 待办编辑顶栏：删除 / 移动 / 同步 / 置顶或取消 / 确认，取代常规的 [TodoTopBar]。
 *
 * 五个动作块等距一行（各占一等份），每块为"图标在上、文字在下"的纵向组合，
 * 几何规格（图标、标签间距、内距、行高）与课表编辑顶栏（ScheduleEditBar）共用
 * ui/theme 的 Spacing.kt；14sp Medium 标签、1.10 按压放大、10dp 圆角按压形状也同款。
 * 背景与 [TodoTopBar] 同一套 Haze 渐变模糊（不叠同色实底遮罩）——
 * 列表滚动到顶栏之下时渐变模糊渐显。
 *
 * 动作即时落库（见 TodoScreen 的 onDeleteSelected / onPinSelected / onUnpinSelected /
 * onMovePick），[onConfirm] 只负责退出编辑——不设「取消」，系统返回同语义。「移动」经
 * [onMove] 唤起选择分组浮层（复用 GroupPickSheet，点选即整批移动）；「同步」经
 * [onSync] 把所选待办整批写入系统日历（流程见 CalendarAddFlow：权限、账户选择与写入
 * 全在其中编排，所有待办都可写入——没有待办日期时按截止日期、再退到当天）。
 * [moveEnabled] 为 false（未选中任何待办）时「移动」置灰（icon 与文字转
 * [freshColors.negative]、点击无效）；[syncEnabled] 为 false（没有选中的待办，口径见
 * [todoSyncCandidates]）时「同步」同样置灰。置顶块随 [pinAction]
 * 三态切换：只选中已置顶待办时显示「取消」+ ic_pin_off、点击 [onUnpin] 取消置顶；只
 * 选中未置顶或混合选择（既有已置顶又有未置顶）时显示「置顶」+ ic_pin、点击 [onPin]
 * 整批置顶；未选中任何待办时置灰不可点。
 */
@Composable
internal fun TodoEditBar(
    moveEnabled: Boolean,
    syncEnabled: Boolean,
    pinAction: PinAction,
    onDelete: () -> Unit,
    onMove: () -> Unit,
    onSync: () -> Unit,
    onPin: () -> Unit,
    onUnpin: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    // 顶栏渐进模糊进度（0..1）：列表内容滚入顶栏下方才渐显；null / 0 时不挂 hazeBlur
    blurProgress: State<Float>? = null,
) {
    // 顶栏渐进模糊：内容滚入顶栏下方（blurProgress > 0）才挂 hazeBlur，静止在顶部
    // 不产生模糊开销；跨过 0 才重组一次，进度变化由 Style 内的 State 读取、逐帧不重组
    val hazeActive by remember(blurProgress) {
        derivedStateOf { (blurProgress?.value ?: 0f) > 0f }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (hazeState == null) {
                    // 无采样源（预览等不挂顶栏模糊的场景）：维持同色不透明底
                    Modifier.background(MaterialTheme.colorScheme.background)
                } else {
                    Modifier
                },
            )
            .windowInsetsPadding(LocalStatusBarInsets.current),
    ) {
        // 背景层单独成层：纯渐变模糊、不叠同色实底遮罩——静止在顶部（不挂 Haze）时
        // 整条顶栏透明、背后就是页面底色（观感与实底一致），内容滚入后只由模糊层随
        // 进度渐显收边；绘制层向下多画 TopBarBlurOverhang（不占布局、不顶起内容）
        if (hazeState != null && hazeActive) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .topBarBlurOverhang()
                    // TodoTopBar 同款渐变模糊：18dp + 下采样档（Balanced = Fixed(0.5)）
                    .hazeBlur(
                        input = hazeSources(hazeState),
                        style = hazeTopBarStyle(opacity = blurProgress),
                        performanceMode = HazePerformanceMode.Balanced,
                    ),
            )
        }
        Column(modifier = Modifier.fillMaxWidth()) {
            Spacer(modifier = Modifier.fillMaxWidth().height(EditBarTopPadding))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(EditActionBarHeight),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                EditAction(
                    text = stringResource(R.string.todo_edit_delete),
                    icon = FreshIcons.Delete,
                    color = MaterialTheme.colorScheme.error,
                    onClick = onDelete,
                    modifier = Modifier
                        .weight(1f)
                        .wrapContentWidth(Alignment.CenterHorizontally),
                )
                EditAction(
                    // 移动：唤起选择分组浮层（GroupPickSheet），点选分组即整批移动——
                    // 未选中任何待办时置灰不可点（与置顶同款置灰语义）
                    text = stringResource(R.string.todo_edit_move),
                    icon = FreshIcons.FolderArrowRight,
                    color = if (moveEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.freshColors.negative,
                    onClick = { if (moveEnabled) onMove() },
                    modifier = Modifier
                        .weight(1f)
                        .wrapContentWidth(Alignment.CenterHorizontally),
                )
                EditAction(
                    // 同步：所选待办整批写入系统日历（所有条目都可写，候选判定见
                    // todoSyncCandidates）；没有选中待办时与「移动」同款置灰不可点
                    text = stringResource(R.string.todo_edit_sync),
                    icon = FreshIcons.CalendarRegular,
                    color = if (syncEnabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.freshColors.negative,
                    onClick = { if (syncEnabled) onSync() },
                    modifier = Modifier
                        .weight(1f)
                        .wrapContentWidth(Alignment.CenterHorizontally),
                )
                EditAction(
                    // 置顶 / 取消置顶同一块：所选全部已置顶时切「取消」+ ic_pin_off，
                    // 其余可点情形统一显示「置顶」（混合选择把未置顶的一并置顶）
                    text = stringResource(
                        if (pinAction == PinAction.Unpin) R.string.todo_edit_unpin else R.string.todo_edit_pin,
                    ),
                    icon = if (pinAction == PinAction.Unpin) FreshIcons.PinOff else FreshIcons.Pin,
                    color = if (pinAction != PinAction.Disabled) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.freshColors.negative
                    },
                    onClick = {
                        when (pinAction) {
                            PinAction.Pin -> onPin()
                            PinAction.Unpin -> onUnpin()
                            PinAction.Disabled -> Unit
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .wrapContentWidth(Alignment.CenterHorizontally),
                )
                EditAction(
                    text = stringResource(R.string.todo_edit_confirm),
                    icon = FreshIcons.CheckmarkCircleRegular,
                    color = MaterialTheme.colorScheme.primary,
                    onClick = onConfirm,
                    modifier = Modifier
                        .weight(1f)
                        .wrapContentWidth(Alignment.CenterHorizontally),
                )
            }
        }
    }
}

/** 编辑栏的纵向动作块：图标在上、14sp Medium 标签在下，两者水平居中对齐，整块可点（ScheduleEditBar 同款） */
@Composable
private fun EditAction(
    text: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            // 按压反馈（自带按压源 + 点击，涟漪由其取代）放在 clip 之前：
            // 缩放/提亮作用于整块动作区，EditActionShape 圆角裁剪在其内侧；
            // 放大倍率与课表编辑顶栏同规格单独调大到 1.10（不随全局默认）
            .pressClickable(EditActionShape, scale = 1.10f, onClick = onClick)
            .clip(EditActionShape)
            .padding(horizontal = EditActionInnerPadding, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        EditActionIcon(icon = icon, color = color)
        Spacer(Modifier.height(EditActionLabelGap))
        Text(
            text = text,
            color = color,
            style = FreshTextTokens.actionLabel,
        )
    }
}

/** 动作图标：文字已经承载语义，故 contentDescription 交给整块的文本 */
@Composable
private fun EditActionIcon(icon: ImageVector, color: Color) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = color,
        modifier = Modifier.size(EditActionIconSize),
    )
}

/**
 * 编辑顶栏置顶钮的判定（待办口径，与分组浮层的 [pinAction] 不同）：选中集为空
 * （或所选 id 已不在待办列表）→ [PinAction.Disabled]；所选待办全部已置顶 →
 * [PinAction.Unpin]（按钮显示「取消」+ ic_pin_off）；其余（全部未置顶，或已置顶与
 * 未置顶混合）→ [PinAction.Pin]——混合时点按把未置顶的一并置顶，已置顶的保持不动。
 */
internal fun todoPinAction(todos: List<Todo>, selected: Set<String>): PinAction {
    val chosen = todos.filter { it.id in selected }
    if (chosen.isEmpty()) return PinAction.Disabled
    return if (chosen.all { it.pinned }) PinAction.Unpin else PinAction.Pin
}

/**
 * 编辑顶栏「同步」的候选集：所选待办全体，顺序沿用待办列表（批量写入按此顺序产出
 * 事件）。所有待办都能写入系统日历——没有待办日期时事件落在截止日期，截止日期也没有
 * 则落在当天（见 [CalendarEventPlanner.drafts]）。没有候选即「同步」置灰（与「移动」
 * 的空选择置灰同款）。
 */
internal fun todoSyncCandidates(todos: List<Todo>, selected: Set<String>): List<Todo> =
    todos.filter { it.id in selected }

@Preview(showBackground = true, name = "待办编辑顶栏")
@Composable
private fun TodoEditBarPreview() {
    FreshTheme {
        TodoEditBar(
            moveEnabled = true,
            syncEnabled = true,
            pinAction = PinAction.Pin,
            onDelete = {},
            onMove = {},
            onSync = {},
            onPin = {},
            onUnpin = {},
            onConfirm = {},
        )
    }
}

@Preview(showBackground = true, name = "待办编辑顶栏（取消置顶）")
@Composable
private fun TodoEditBarUnpinPreview() {
    FreshTheme {
        TodoEditBar(
            moveEnabled = true,
            syncEnabled = true,
            pinAction = PinAction.Unpin,
            onDelete = {},
            onMove = {},
            onSync = {},
            onPin = {},
            onUnpin = {},
            onConfirm = {},
        )
    }
}

@Preview(showBackground = true, name = "待办编辑顶栏（置顶置灰）")
@Composable
private fun TodoEditBarPinDisabledPreview() {
    FreshTheme {
        TodoEditBar(
            moveEnabled = true,
            syncEnabled = false,
            pinAction = PinAction.Disabled,
            onDelete = {},
            onMove = {},
            onSync = {},
            onPin = {},
            onUnpin = {},
            onConfirm = {},
        )
    }
}

@Preview(showBackground = true, name = "待办编辑顶栏（移动置灰）")
@Composable
private fun TodoEditBarMoveDisabledPreview() {
    FreshTheme {
        TodoEditBar(
            moveEnabled = false,
            syncEnabled = false,
            pinAction = PinAction.Disabled,
            onDelete = {},
            onMove = {},
            onSync = {},
            onPin = {},
            onUnpin = {},
            onConfirm = {},
        )
    }
}
