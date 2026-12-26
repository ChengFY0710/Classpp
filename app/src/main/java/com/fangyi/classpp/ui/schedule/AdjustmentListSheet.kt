package com.fangyi.classpp.ui.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.weekOf
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetInfoBanner
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles

/**
 * 「设置调课」列表浮层：展示当前课表的全部单次调课，按原课次周次升序。
 *
 * 每条记录一行：课程名 + 「第5周 周三 第1-2节 → 第6周 周五 第3-4节」；
 * 行点击进同一个 [AdjustCourseSheet] 编辑，行尾删除按钮直接删草稿（取消编辑可整体还原）。
 * 已过去的原课次置灰，但仍保留在列表里（用户要求展示全部）。
 *
 * 列表读的是**有效课表**（编辑态 = 课程/调课草稿），删除同样只回调草稿。
 * [covered] 供宿主在编辑浮层叠上来时让本浮层缩小后退。
 */
@Composable
internal fun AdjustmentListSheet(
    visible: Boolean,
    schedule: Schedule,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    onEdit: (CourseAdjustment) -> Unit,
    onDelete: (CourseAdjustment) -> Unit,
    covered: Boolean = false,
) {
    BackHandler(enabled = true) { onDismiss() }

    val rows = remember(schedule.adjustments, schedule.courses) {
        schedule.adjustments
            .sortedWith(compareBy({ it.fromWeek }, { it.toWeek }, { it.toDayOfWeek }))
            .mapNotNull { adjustment ->
                schedule.courses.firstOrNull { it.id == adjustment.courseId }
                    ?.let { course -> adjustment to course }
            }
    }
    val todayWeek = remember(schedule) { schedule.weekOf(IsoDate.today()) }
    // 开学前（todayWeek ≤ 0）没有任何原课次算"已过去"，全部按未过去展示
    val currentWeek = todayWeek.takeIf { it >= 1 }

    OverlaySheet(
        title = stringResource(R.string.adjust_list_title),
        confirmLabel = null,
        rightAction = SheetTopAction(
            label = stringResource(R.string.detail_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        onDismiss = onDismiss,
        visible = visible,
        covered = covered,
        onDismissed = onDismissed,
        // lazy 内容模式：每条调课一张卡一个 item（只组合视口内的行），卡间 10dp 由 item
        // 底部内距承担（末项不垫）——调课很多时不再挂载即组合全部行
        lazyContent = {
            if (rows.isEmpty()) {
                item(key = AdjustmentListEmptyKey) {
                    SheetInfoBanner(text = stringResource(R.string.adjust_list_empty))
                }
            } else {
                itemsIndexed(
                    items = rows,
                    key = { _, (adjustment, _) -> adjustment.id },
                ) { index, (adjustment, course) ->
                    AdjustmentRow(
                        adjustment = adjustment,
                        course = course,
                        past = currentWeek != null && adjustment.fromWeek < currentWeek,
                        modifier = Modifier.padding(
                            bottom = if (index == rows.lastIndex) 0.dp else CardSectionSpacing,
                        ),
                        onClick = { onEdit(adjustment) },
                        onDelete = { onDelete(adjustment) },
                    )
                }
            }
        },
    )
}

// 空态 item 的稳定 key
private const val AdjustmentListEmptyKey = "adjust_list_empty"

/** 单条调课：整卡点击编辑，行尾删除（删除按钮的点击不会冒泡到卡片） */
@Composable
private fun AdjustmentRow(
    adjustment: CourseAdjustment,
    course: CourseEntry,
    past: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val weekdayNames = stringArrayResource(R.array.weekdays)
    val alpha = if (past) 0.55f else 1f
    val source = stringResource(
        R.string.adjust_source_summary,
        adjustment.fromWeek,
        weekdayNames.getOrElse(course.dayOfWeek - 1) { "" },
        slotRangeText(course.startSlot, course.span),
    )
    val target = stringResource(
        R.string.adjust_target_summary,
        adjustment.toWeek,
        weekdayNames.getOrElse(adjustment.toDayOfWeek - 1) { "" },
        slotRangeText(adjustment.toStartSlot, adjustment.toSpan),
    )

    SheetCard(
        modifier = modifier.fillMaxWidth(),
        onClick = onClick,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = course.name,
                style = MaterialTheme.freshTextStyles.fieldLabel.copy(
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = alpha),
                ),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Spacer(Modifier.size(3.dp))
            Text(
                text = stringResource(R.string.adjust_summary_arrow, source, target),
                style = FreshTextTokens.settingsDescription.copy(
                    color = MaterialTheme.freshColors.secondaryText.copy(alpha = alpha),
                ),
                modifier = Modifier.padding(end = 10.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        // 与切换课表卡同规格：删除钮 40dp + 独立按压源（不跟宿主卡共享、不会双亮）
        val press = remember { MutableInteractionSource() }
        IconButton(
            onClick = onDelete,
            interactionSource = press,
            modifier = Modifier
                .size(40.dp)
                .pressFeedback(press, CircleShape),
        ) {
            Icon(
                imageVector = FreshIcons.Delete,
                contentDescription = stringResource(R.string.edit_delete),
                tint = MaterialTheme.colorScheme.error.copy(alpha = alpha),
            )
        }
    }
}
