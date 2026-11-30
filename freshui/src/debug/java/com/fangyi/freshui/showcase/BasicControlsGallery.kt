package com.fangyi.freshui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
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
import com.fangyi.freshui.R
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.CardSectionTitle
import com.fangyi.freshui.component.ClassppSlider
import com.fangyi.freshui.component.ClassppSwitch
import com.fangyi.freshui.component.ColorSwatchCard
import com.fangyi.freshui.component.DialogPillButton
import com.fangyi.freshui.component.EmptyState
import com.fangyi.freshui.component.EmptyStateActionButton
import com.fangyi.freshui.component.HorizontalNumberWheel
import com.fangyi.freshui.component.LoadingCard
import com.fangyi.freshui.component.NumberWheel
import com.fangyi.freshui.component.SelectionGrid
import com.fangyi.freshui.component.SheetInfoPillRow
import com.fangyi.freshui.component.SheetPill
import com.fangyi.freshui.component.SheetPillButton
import com.fangyi.freshui.component.SheetPillRow
import com.fangyi.freshui.component.TimeProperty
import com.fangyi.freshui.component.WheelState
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.classppColors
import com.fangyi.freshui.theme.classppTextStyles

/**
 * 基础控件陈列：开关、滑杆、滚动选择、色板、空态、胶囊、滚轮、信息气味条。
 *
 * 行为型 API（[com.fangyi.freshui.component.clearFocusOnTap]、[com.fangyi.freshui.component.fieldTapHotZone]、
 * [com.fangyi.freshui.component.menuOutsideTapDismiss]、[com.fangyi.freshui.component.BackHandlerHidesKeyboard]、
 * [com.fangyi.freshui.component.groupInAlphabetOrder]）本身不产生视觉，无预览；契约写在各自 KDoc。
 */
@Composable
internal fun BasicControlsGallery() {
    ShowcaseSection("ClassppSwitch 开关") {
        ShowcaseCard {
            ShowcaseRow("已开启", trailing = {
                ClassppSwitch(checked = true, onCheckedChange = {})
            })
            ShowcaseRow("已关闭", trailing = {
                ClassppSwitch(checked = false, onCheckedChange = {})
            })
            ShowcaseRow("不可用（on）", description = "onCheckedChange = null", trailing = {
                ClassppSwitch(checked = true, onCheckedChange = null, enabled = false)
            })
            ShowcaseRow("不可用（off）", trailing = {
                ClassppSwitch(checked = false, onCheckedChange = null, enabled = false)
            })
        }
    }

    ShowcaseSection("ClassppSlider 滑杆") {
        var value by remember { mutableFloatStateOf(0.35f) }
        var second by remember { mutableFloatStateOf(0.8f) }
        ShowcaseCard {
            ShowcaseField("默认值 50%（灰色标记球未越过）") {
                ClassppSlider(
                    value = value,
                    onValueChange = { value = it },
                    defaultValue = 0.5f,
                )
            }
            ShowcaseField("默认值 50%（已越过，标记反白）") {
                ClassppSlider(
                    value = second,
                    onValueChange = { second = it },
                    defaultValue = 0.5f,
                )
            }
        }
    }

    ShowcaseSection("SelectionGrid 选择方格") {
        var selected by remember { mutableStateOf(setOf(2, 3)) }
        ShowcaseCard {
            ShowcaseField("星期多选（3 与 6 置灰不可选）") {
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
        }
    }

    ShowcaseSection("ColorSwatchCard 色板") {
        var index by remember { mutableIntStateOf(1) }
        val swatches = listOf(
            MaterialTheme.colorScheme.primary,
            MaterialTheme.classppColors.urgentOrange,
            MaterialTheme.classppColors.urgentGreen,
            MaterialTheme.classppColors.urgentYellow,
        )
        ShowcaseCard {
            ShowcaseField("四色单选") {
                ColorSwatchCard(
                    colors = swatches,
                    selectedIndex = index,
                    onSelect = { index = it },
                )
            }
        }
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
        ShowcaseCard {
            ShowcaseField("竖向滚轮（时 / 分）") {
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
            }
            ShowcaseField("横向滚轮（周数）") {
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
        ShowcaseCard {
            EmptyState(
                icon = R.drawable.ic_search,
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
    }

    ShowcaseSection("LoadingCard 加载卡") {
        ShowcaseCard {
            LoadingCard(message = "正在同步…")
        }
    }

    ShowcaseSection("SheetInfoPillRow / SheetPillRow 信息胶囊行") {
        ShowcaseCard {
            ShowcaseField("纯文本胶囊（自动均分宽度）") {
                SheetInfoPillRow(values = listOf("周一", "第 3-4 节", "教学楼 A301"))
            }
            ShowcaseField("自定义胶囊（颜色由调用方给）") {
                SheetPillRow {
                    SheetPill(
                        text = "必修",
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    SheetPill(
                        text = "3 学分",
                        containerColor = MaterialTheme.classppColors.secondaryGrey,
                        contentColor = MaterialTheme.colorScheme.surface,
                    )
                }
            }
        }
    }

    ShowcaseSection("TimeProperty 图标文本行") {
        ShowcaseCard {
            ShowcaseField {
                TimeProperty(
                    icon = R.drawable.ic_clock,
                    text = "08:40 - 10:15",
                    tint = MaterialTheme.classppColors.secondaryText,
                )
                TimeProperty(
                    icon = R.drawable.ic_clock_alarm,
                    text = "截止还剩 2 小时",
                    tint = MaterialTheme.colorScheme.error,
                )
                TimeProperty(
                    icon = null,
                    text = "无图标时只剩文本（null 是合法入参）",
                    tint = MaterialTheme.classppColors.secondaryText,
                )
            }
        }
    }

    ShowcaseSection("DialogPillButton / SheetPillButton 胶囊按钮") {
        ShowcaseCard {
            ShowcaseField {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    DialogPillButton(
                        label = "取消",
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = {},
                    )
                    DialogPillButton(
                        label = "删除",
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                        onClick = {},
                    )
                    DialogPillButton(
                        label = "不可用",
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.classppColors.negative,
                        onClick = {},
                        enabled = false,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    SheetPillButton(
                        label = "取消",
                        icon = R.drawable.ic_dismiss,
                        containerColor = MaterialTheme.colorScheme.surface,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        onClick = {},
                    )
                    SheetPillButton(
                        label = "确认",
                        icon = R.drawable.ic_checkmark,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = {},
                        iconAtEnd = false,
                    )
                }
            }
        }
    }

    ShowcaseSection("CardSection 卡片分组") {
        CardSection(title = "分组标题由 CardSection 统一给间距") {
            ShowcaseCard { ShowcaseRow("第一张卡", trailing = { Text("v1", style = MaterialTheme.classppTextStyles.fieldValue) }) }
            ShowcaseCard { ShowcaseRow("第二张卡", trailing = { Text("v2", style = MaterialTheme.classppTextStyles.fieldValue) }) }
        }
        Column(
            modifier = Modifier.padding(top = CardSectionSpacing),
            verticalArrangement = Arrangement.spacedBy(CardSectionSpacing),
        ) {
            CardSectionTitle("sectionTitle 单独使用")
            ShowcaseCard { ShowcaseRow("无分组包裹的卡", trailing = {}) }
        }
    }
}
