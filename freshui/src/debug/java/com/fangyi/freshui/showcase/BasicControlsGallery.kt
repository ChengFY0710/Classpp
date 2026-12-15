package com.fangyi.freshui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.CardSectionTitle
import com.fangyi.freshui.component.ColorSwatchCard
import com.fangyi.freshui.component.DialogPillButton
import com.fangyi.freshui.component.EmptyState
import com.fangyi.freshui.component.EmptyStateActionButton
import com.fangyi.freshui.component.HorizontalNumberWheel
import com.fangyi.freshui.component.LoadingCard
import com.fangyi.freshui.component.NumberWheel
import com.fangyi.freshui.component.SelectionGrid
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetInfoPillRow
import com.fangyi.freshui.component.SheetPill
import com.fangyi.freshui.component.SheetPillButton
import com.fangyi.freshui.component.SheetPillRow
import com.fangyi.freshui.component.TimeProperty
import com.fangyi.freshui.component.WheelState
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.CardSectionTitleSpacing
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import kotlin.math.roundToInt

/**
 * 基础控件陈列：开关、滑杆、滚动选择、色板、空态、胶囊、滚轮、信息气味条。
 *
 * 开关与滑杆按 App 真实用法放进 [SettingsCard] 的 Toggle / Slider 行展示，
 * 其余自带卡壳的组件直接摆在页面背景上，不再套统一展示卡。
 *
 * 行为型 API（[com.fangyi.freshui.component.clearFocusOnTap]、[com.fangyi.freshui.component.fieldTapHotZone]、
 * [com.fangyi.freshui.component.menuOutsideTapDismiss]、[com.fangyi.freshui.component.BackHandlerHidesKeyboard]、
 * [com.fangyi.freshui.component.groupInAlphabetOrder]）本身不产生视觉，无预览；契约写在各自 KDoc。
 */
@Composable
internal fun BasicControlsGallery() {
    ShowcaseSection("开关") {
        var on by remember { mutableStateOf(true) }
        var off by remember { mutableStateOf(false) }
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle(
                    label = "已开启",
                    checked = on,
                    onCheckedChange = { on = it },
                ),
                SettingsCardItem.Toggle(
                    label = "已关闭",
                    checked = off,
                    onCheckedChange = { off = it },
                ),
                SettingsCardItem.Toggle(
                    label = "不可用（on）",
                    checked = true,
                    onCheckedChange = {},
                    enabled = false,
                ),
                SettingsCardItem.Toggle(
                    label = "不可用（off）",
                    checked = false,
                    onCheckedChange = {},
                    enabled = false,
                ),
            ),
        )
    }

    ShowcaseSection("滑杆") {
        var value by remember { mutableFloatStateOf(0.35f) }
        var second by remember { mutableFloatStateOf(0.8f) }
        SettingsCard(
            items = listOf(
                SettingsCardItem.Slider(
                    label = "未越过默认值",
                    value = value,
                    onValueChange = { value = it },
                    valueText = "${(value * 100).roundToInt()}%",
                    defaultValue = 0.5f,
                ),
                SettingsCardItem.Slider(
                    label = "已越过默认值",
                    value = second,
                    onValueChange = { second = it },
                    valueText = "${(second * 100).roundToInt()}%",
                    defaultValue = 0.5f,
                ),
            ),
        )
    }

    ShowcaseSection("SelectionGrid 选择方格") {
        var selected by remember { mutableStateOf(setOf(2, 3)) }
        SelectionGrid(
            values = (1..7).toList(),
            labels = listOf("一", "二", "三", "四", "五", "六", "日"),
            selected = selected,
            onToggle = { value ->
                selected = if (value in selected) selected - value else selected + value
            },
            blocked = setOf(3, 6),
        )
    }

    ShowcaseSection("ColorSwatchCard 色板") {
        var index by remember { mutableIntStateOf(1) }
        val swatches = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.freshColors.urgentOrange,
            MaterialTheme.freshColors.urgentGreen,
            MaterialTheme.freshColors.urgentYellow,
        )
        ColorSwatchCard(
            colors = swatches,
            selectedIndex = index,
            onSelect = { index = it },
        )
    }

    ShowcaseSection("NumberWheel / HorizontalNumberWheel 滚轮") {
        val density = LocalDensity.current
        val scope = rememberCoroutineScope()
        val hourState = remember(density) {
            WheelState(count = 24, initialIndex = 8, density = density, scope = scope)
        }
        val minuteState = remember(density) {
            WheelState(count = 60, initialIndex = 40, density = density, scope = scope)
        }
        val weekState = remember(density) {
            WheelState(count = 30, initialIndex = 12, density = density, scope = scope)
        }
        SheetCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    NumberWheel(
                        state = hourState,
                        format = { it.toString().padStart(2, '0') },
                        modifier = Modifier.weight(1f),
                        unit = "时",
                    )
                    NumberWheel(
                        state = minuteState,
                        format = { it.toString().padStart(2, '0') },
                        modifier = Modifier.weight(1f),
                        unit = "分",
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(90.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    HorizontalNumberWheel(
                        state = weekState,
                        format = { it.toString() },
                        unit = "周",
                    )
                }
            }
        }
    }

    ShowcaseSection("EmptyState 空态") {
        EmptyState(
            icon = FreshIcons.Search,
            title = "没有找到相关内容",
            description = "换个关键词，或先添加一条记录",
            action = {
                EmptyStateActionButton(
                    label = "新建",
                    onClick = {},
                )
            },
        )
    }

    ShowcaseSection("LoadingCard 加载卡") {
        LoadingCard(message = "正在同步…")
    }

    ShowcaseSection("SheetInfoPillRow / SheetPillRow 信息胶囊行") {
        SheetInfoPillRow(values = listOf("周一", "第 3-4 节", "教学楼 A301"))
        SheetPillRow {
            SheetPill(
                text = "必修",
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                contentColor = MaterialTheme.colorScheme.primary,
            )
            SheetPill(
                text = "3 学分",
                containerColor = MaterialTheme.freshColors.secondaryGrey,
                contentColor = MaterialTheme.colorScheme.surface,
            )
        }
    }

    ShowcaseSection("TimeProperty 图标文本行") {
        SheetCard(modifier = Modifier.fillMaxWidth()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TimeProperty(
                    icon = FreshIcons.Clock,
                    text = "08:40 - 10:15",
                    tint = MaterialTheme.freshColors.secondaryText,
                )
                TimeProperty(
                    icon = FreshIcons.ClockAlarm,
                    text = "截止还剩 2 小时",
                    tint = MaterialTheme.colorScheme.error,
                )
                TimeProperty(
                    icon = null,
                    text = "无图标时只剩文本",
                    tint = MaterialTheme.freshColors.secondaryText,
                )
            }
        }
    }

    ShowcaseSection("DialogPillButton / SheetPillButton 胶囊按钮") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DialogPillButton(
                label = "取消",
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
            DialogPillButton(
                label = "删除",
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DialogPillButton(
                label = "取消",
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
            DialogPillButton(
                label = "确认",
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.weight(1f),
                onClick = {},
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SheetPillButton(
                label = "取消",
                icon = FreshIcons.DismissCircle,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = {},
            )
            SheetPillButton(
                label = "确认",
                icon = FreshIcons.CheckmarkCircle,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                onClick = {},
                iconAtEnd = false,
            )
        }
    }

    ShowcaseSection("CardSection 卡片分组") {
        CardSection(title = "分组标题") {
            ShowcaseSheetText("第 1 张卡")
            ShowcaseSheetText("第 2 张卡")
        }
        Column {
            CardSectionTitle("单独标题")
            Spacer(Modifier.height(CardSectionTitleSpacing))
            ShowcaseSheetText("单张卡")
        }
    }
}

@Composable
private fun ShowcaseSheetText(text: String) {
    SheetCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = text,
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
