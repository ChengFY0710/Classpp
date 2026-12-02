package com.fangyi.classpp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatRule
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.TodoUrgency
import com.fangyi.freshui.component.BottomDateSelectCard
import com.fangyi.freshui.component.RowChoiceCard
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.theme.FreshTheme

/** 预览卡的紧凑内距：与 RowChoiceCard 内同款 6dp，提为常量供两张对照卡共用 */
private val PreviewCardPadding = PaddingValues(6.dp)

/**
 * 业务卡片（C 档）预览：只留 `ui/components/` 里留在宿主侧的 3 个业务组件——
 * 时间范围滑块、紧急程度旗标、日期选择卡（附交互演示用的日期滚轮弹窗）。
 *
 * 组件库通用组件的预览在 `:freshui` 的 `src/debug`（`com.fangyi.freshui.showcase.FreshShowcase`）：
 * 库内不再引用宿主的数据模型与文案，而这里能用的 [IsoDate] / [RepeatRule] / [TodoUrgency]
 * 正是它们留在 app 的原因。
 */
@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun TimeRangeChoicePreview() = FreshTheme {
    // 「无 / 全天 / 时段」整卡可交互：选「时段」展开滑块（RowChoiceCard 展开插槽的实际用法）；
    // 下方两张静态卡对照设计稿：常规间距 8:00–18:00、贴靠态 17:59–18:00
    var choice by remember { mutableStateOf(2) }
    var range by remember { mutableStateOf(780 to 1260) } // 13:00–21:00
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RowChoiceCard(
            options = listOf("无", "全天", "时段"),
            selectedIndex = choice,
            onSelect = { choice = it },
            expandContent = if (choice == 2) {
                {
                    TimeRangeSlider(
                        startMinutes = range.first,
                        endMinutes = range.second,
                        onRangeChange = { start, end -> range = start to end },
                    )
                }
            } else {
                null
            },
        )
        SheetCard(modifier = Modifier.fillMaxWidth(), contentPadding = PreviewCardPadding) {
            TimeRangeSlider(
                startMinutes = 480,
                endMinutes = 1080,
                onRangeChange = { _, _ -> },
                modifier = Modifier.weight(1f),
            )
        }
        SheetCard(modifier = Modifier.fillMaxWidth(), contentPadding = PreviewCardPadding) {
            TimeRangeSlider(
                startMinutes = 1079,
                endMinutes = 1080,
                onRangeChange = { _, _ -> },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun UrgentFlagCardPreview() = FreshTheme {
    // 设计稿五态：每张卡固定一个当前档位，右侧展示其余四档旗标
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TodoUrgency.entries.forEach { urgency ->
            UrgentFlagCard(selected = urgency, onSelect = {})
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 640)
@Composable
private fun DateSelectionCardPreview() = FreshTheme {
    // 设计稿四态：无（值模式）/ 快捷选项（选项模式）/ 自定义+每周（静态）/ 自定义+每天（全交互，
    // 自定义日期行接真实的滚轮日期弹窗托管，代码同 NewTodoSheet）
    var interactiveValue by remember {
        mutableStateOf<DateSelection>(
            DateSelection.Custom(IsoDate.of(2026, 10, 3), RepeatRule(type = RepeatType.Daily)),
        )
    }
    var interactiveExpanded by remember { mutableStateOf(false) }
    var dateMounted by remember { mutableStateOf(false) }
    var dateVisible by remember { mutableStateOf(false) }
    var dateInitial by remember { mutableStateOf(IsoDate.today()) }
    var dateCallback by remember { mutableStateOf<((IsoDate) -> Unit)?>(null) }
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DateSelectionCard(
                value = DateSelection.None,
                expanded = false,
                onValueChange = {},
                onExpandedChange = {},
                // 静态展示卡：不接弹窗
                onCustomDatePickRequest = { _, _ -> },
                onRepeatEditRequest = { _, _, _ -> },
            )
            DateSelectionCard(
                value = DateSelection.None,
                expanded = true,
                onValueChange = {},
                onExpandedChange = {},
                onCustomDatePickRequest = { _, _ -> },
                onRepeatEditRequest = { _, _, _ -> },
            )
            DateSelectionCard(
                value = DateSelection.Custom(IsoDate.of(2026, 10, 3), RepeatRule(type = RepeatType.Weekly)),
                expanded = false,
                onValueChange = {},
                onExpandedChange = {},
                onCustomDatePickRequest = { _, _ -> },
                onRepeatEditRequest = { _, _, _ -> },
            )
            DateSelectionCard(
                value = interactiveValue,
                expanded = interactiveExpanded,
                onValueChange = { interactiveValue = it },
                onExpandedChange = { interactiveExpanded = it },
                onCustomDatePickRequest = { initialDate, onPicked ->
                    dateInitial = initialDate
                    dateCallback = onPicked
                    dateMounted = true
                    dateVisible = true
                },
                onRepeatEditRequest = { _, _, _ -> },
            )
        }
        if (dateMounted) {
            val (initYear, initMonth, initDay) = dateInitial.yearMonthDay()
            BottomDateSelectCard(
                visible = dateVisible,
                onDismiss = { dateVisible = false },
                onDismissed = {
                    dateMounted = false
                    dateCallback = null
                },
                cancelLabel = stringResource(R.string.settings_cancel),
                confirmLabel = stringResource(R.string.edit_confirm),
                initialYear = initYear,
                initialMonth = initMonth,
                initialDay = initDay,
                onConfirm = { year, month, day ->
                    dateVisible = false
                    dateCallback?.invoke(IsoDate.of(year, month, day))
                    dateCallback = null
                },
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 500)
@Composable
private fun BottomDateSelectCardPreview() = FreshTheme {
    // 日期选择弹窗：日轮天数随年月联动（滚到 4 月看 30 天），确认回调年/月/日
    BottomDateSelectCard(
        visible = true,
        onDismiss = {},
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        initialYear = 2026,
        initialMonth = 8,
        initialDay = 27,
        onConfirm = { _, _, _ -> },
    )
}
