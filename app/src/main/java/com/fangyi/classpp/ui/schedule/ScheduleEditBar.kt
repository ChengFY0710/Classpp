package com.fangyi.classpp.ui.schedule

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.theme.EditActionBarHeight
import com.fangyi.freshui.theme.EditActionIconSize
import com.fangyi.freshui.theme.EditActionInnerPadding
import com.fangyi.freshui.theme.EditActionLabelGap
import com.fangyi.freshui.theme.EditActionShape
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme

/**
 * 编辑态三动作行：导入 / 切换 / 设置，嵌入 [ScheduleHeader] 的日期行与星期行之间。
 *
 * 三个动作块等宽一行，每块沿用原编辑栏「图标在上、文案在下」的纵向组合与共享几何 token；
 * 行高固定 [EditActionBarHeight]，展开 / 收拢的高度裁剪与淡入淡出由 [ScheduleHeader] 外层控制。
 */
@Composable
fun ScheduleEditBar(
    onImport: () -> Unit,
    onSwitchSchedule: () -> Unit,
    onScheduleSettings: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(EditActionBarHeight),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        EditAction(
            text = stringResource(R.string.edit_import),
            icon = FreshIcons.CalendarArrowDown,
            color = MaterialTheme.colorScheme.onSurface,
            onClick = onImport,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .wrapContentWidth(Alignment.CenterHorizontally),
        )
        EditAction(
            text = stringResource(R.string.edit_switch_schedule),
            icon = FreshIcons.CalendarMultiple,
            color = MaterialTheme.colorScheme.onSurface,
            onClick = onSwitchSchedule,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .wrapContentWidth(Alignment.CenterHorizontally),
        )
        EditAction(
            text = stringResource(R.string.edit_schedule_settings),
            icon = FreshIcons.CalendarSettings,
            color = MaterialTheme.colorScheme.onSurface,
            onClick = onScheduleSettings,
            enabled = enabled,
            modifier = Modifier
                .weight(1f)
                .wrapContentWidth(Alignment.CenterHorizontally),
        )
    }
}

/** 编辑栏的纵向动作块：图标在上、14sp Medium 标签在下，两者水平居中对齐，整块可点 */
@Composable
private fun EditAction(
    text: String,
    icon: ImageVector,
    color: Color,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    val base = modifier
        .clip(EditActionShape)
        .padding(horizontal = EditActionInnerPadding, vertical = 4.dp)
    Column(
        modifier = if (enabled) {
            // 按压反馈（自带按压源 + 点击，涟漪由其取代）放在 clip 之前：
            // 缩放/提亮作用于整块动作区，EditActionShape 圆角裁剪在其内侧；
            // 放大倍率与课表顶栏图标钮同规格单独调大到 1.10（不随全局默认）。
            // 禁用态不挂点击节点，避免退场淡出期间仍拦截下层点击
            modifier
                .pressClickable(EditActionShape, scale = 1.10f, onClick = onClick)
                .clip(EditActionShape)
                .padding(horizontal = EditActionInnerPadding, vertical = 4.dp)
        } else {
            base
        },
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

@Preview(showBackground = true, name = "编辑动作行")
@Composable
private fun ScheduleEditBarPreview() {
    FreshTheme {
        ScheduleEditBar(
            onImport = {},
            onSwitchSchedule = {},
            onScheduleSettings = {},
        )
    }
}
