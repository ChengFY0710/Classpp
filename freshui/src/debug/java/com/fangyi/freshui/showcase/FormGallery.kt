package com.fangyi.freshui.showcase

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.fangyi.freshui.component.ActionRowCard
import com.fangyi.freshui.component.Chevron
import com.fangyi.freshui.component.GroupCard
import com.fangyi.freshui.component.GroupCardItem
import com.fangyi.freshui.component.NoteCardSectionHeader
import com.fangyi.freshui.component.RowChoiceCard
import com.fangyi.freshui.component.SelectCard
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SettingsCardwithIcon
import com.fangyi.freshui.component.SettingsCardwithIconItem
import com.fangyi.freshui.component.SettingsInfoHeaderCard
import com.fangyi.freshui.component.SettingsRowText
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetSearchField
import com.fangyi.freshui.component.SheetTextArea
import com.fangyi.freshui.component.SheetTextField
import com.fangyi.freshui.component.SheetTextFieldGroup
import com.fangyi.freshui.component.SheetTextFieldItem
import com.fangyi.freshui.component.TagChoosingCard
import com.fangyi.freshui.component.TagItem
import com.fangyi.freshui.component.WebAddressBar
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import kotlin.math.roundToInt

/**
 * 表单陈列：输入框、搜索、地址栏、单选/多选、设置卡、分组卡、标签选择、分组标题。
 *
 * 组件全部自带卡壳，直接铺在页面背景上按 [com.fangyi.freshui.component.CardSection] 的
 * 卡间距排列；状态都提在调用方（[remember] 放在这里，不在组件内），与正式用法一致。
 */
@Composable
internal fun FormGallery() {
    ShowcaseSection("SheetTextField 输入框") {
        var name by remember { mutableStateOf("高等数学") }
        var error by remember { mutableStateOf("") }
        SheetTextField(
            label = "课程名",
            value = name,
            onValueChange = { name = it },
            placeholder = "请输入课程名",
        )
        SheetTextField(
            label = "错误态",
            value = error,
            onValueChange = { error = it },
            placeholder = "必填",
            isError = true,
        )
    }

    ShowcaseSection("SheetTextFieldGroup 输入框组") {
        var first by remember { mutableStateOf("") }
        var second by remember { mutableStateOf("A301") }
        SheetTextFieldGroup(
            fields = listOf(
                SheetTextFieldItem(
                    label = "教室",
                    value = first,
                    onValueChange = { first = it },
                    placeholder = "如 A301",
                ),
                SheetTextFieldItem(
                    label = "教师",
                    value = second,
                    onValueChange = { second = it },
                ),
            ),
        )
    }

    ShowcaseSection("SheetTextArea 多行文本") {
        var note by remember { mutableStateOf("") }
        SheetTextArea(
            value = note,
            onValueChange = { note = it },
            placeholder = "备注（可多行）",
        )
    }

    ShowcaseSection("SheetSearchField 搜索框") {
        var query by remember { mutableStateOf("") }
        SheetSearchField(
            value = query,
            onValueChange = { query = it },
            placeholder = "搜索课程 / 待办",
            clearContentDescription = "清空搜索",
        )
    }

    ShowcaseSection("WebAddressBar 地址栏") {
        var url by remember { mutableStateOf("https://example.com") }
        var desktop by remember { mutableStateOf(false) }
        WebAddressBar(
            value = url,
            onValueChange = { url = it },
            onOpen = {},
            placeholder = "输入网址",
            desktopMode = desktop,
            onDesktopModeChange = { desktop = it },
        )
    }

    ShowcaseSection("RowChoiceCard 单选行卡") {
        var selected by remember { mutableStateOf(1) }
        RowChoiceCard(
            options = listOf("按周重复", "按月重复", "不重复"),
            selectedIndex = selected,
            onSelect = { selected = it },
        )
        var range by remember { mutableStateOf(0) }
        RowChoiceCard(
            options = listOf("自定义范围", "不限"),
            selectedIndex = range,
            onSelect = { range = it },
            // 展开内容：选中「自定义范围」时在选项行下方展开，换选即收起
            expandContent = if (range == 0) {
                {
                    SheetCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = "展开内容：自定义范围设置（随选项展开 / 收起）",
                            style = MaterialTheme.freshTextStyles.noteProperty,
                        )
                    }
                }
            } else {
                null
            },
        )
    }

    ShowcaseSection("SelectCard 单选") {
        var picked by remember { mutableStateOf(setOf(0)) }
        SelectCard(
            options = listOf("仅一次", "每天", "每周"),
            selectedIndices = picked,
            onSelectionChange = { picked = it },
        )
    }

    ShowcaseSection("SelectCard 多选卡") {
        var picked by remember { mutableStateOf(setOf(0)) }
        SelectCard(
            options = listOf("早八", "下午", "晚课"),
            selectedIndices = picked,
            onSelectionChange = { picked = it },
            multiSelect = true,
        )
    }

    ShowcaseSection("ActionRowCard 动作行卡") {
        ActionRowCard(
            label = "添加一门课程",
            icon = FreshIcons.Add,
            enabled = true,
            onClick = {},
        )
        ActionRowCard(
            label = "不可用的动作",
            icon = FreshIcons.Delete,
            enabled = false,
            onClick = {},
        )
    }

    ShowcaseSection("SettingsCard 设置卡") {
        var toggle by remember { mutableStateOf(true) }
        var slider by remember { mutableStateOf(0.6f) }
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav(
                    label = "导航行",
                    description = "带描述与当前值",
                    value = "第 8 周",
                    onClick = {},
                ),
                SettingsCardItem.Toggle(
                    label = "开关行",
                    checked = toggle,
                    onCheckedChange = { toggle = it },
                ),
                SettingsCardItem.Select(
                    label = "选择行",
                    value = "每天",
                    items = listOf(0 to "每天", 1 to "每周", 2 to "每月"),
                    selectedId = 0,
                    onPick = {},
                ),
                SettingsCardItem.Slider(
                    label = "滑块行",
                    value = slider,
                    onValueChange = { slider = it },
                    valueText = "${(slider * 100).toInt()}%",
                    defaultValue = 0.5f,
                ),
                SettingsCardItem.Custom(
                    label = "自定义行",
                    description = "前后槽位随意组合",
                    trailing = {
                        Text(
                            text = "右槽",
                            style = MaterialTheme.freshTextStyles.fieldValue,
                        )
                    },
                    onClick = {},
                ),
            ),
        )
    }

    ShowcaseSection("SettingsCard 滑块组") {
        var first by remember { mutableFloatStateOf(0.4f) }
        var second by remember { mutableFloatStateOf(0.7f) }
        SettingsCard(
            items = listOf(
                SettingsCardItem.SliderGroup(
                    label = "滑块组",
                    description = "多行「当前值 + 滑条」，值槽与滑条按 1:3 分宽",
                    lines = listOf(
                        SettingsCardItem.SliderGroup.Line(
                            value = first,
                            onValueChange = { first = it },
                            valueText = "${(first * 100).roundToInt()}%",
                            defaultValue = 0.5f,
                        ),
                        SettingsCardItem.SliderGroup.Line(
                            value = second,
                            onValueChange = { second = it },
                            valueText = "${(second * 100).roundToInt()}%",
                            defaultValue = 0.5f,
                        ),
                    ),
                ),
            ),
        )
    }

    ShowcaseSection("SettingsCardwithIcon 带图标设置卡") {
        SettingsCardwithIcon(
            items = listOf(
                SettingsCardwithIconItem(
                    icon = FreshIcons.Globe,
                    label = "带图标行",
                    description = "行首 24dp 图标",
                    value = "开启",
                    trailingIcon = FreshIcons.ChevronRight,
                    onClick = {},
                ),
                SettingsCardwithIconItem(
                    icon = FreshIcons.Clock,
                    label = "第二行",
                    onClick = {},
                ),
            ),
        )
    }

    ShowcaseSection("SettingsInfoHeaderCard 信息头卡") {
        SettingsInfoHeaderCard(
            icon = FreshIcons.InfoRegular,
            title = "关于 FreshUI",
            description = "标题 primary 渐变图标 + 说明文字",
        )
        SettingsInfoHeaderCard(
            icon = FreshIcons.InfoRegular,
            title = "保留图标原色",
            description = "tintIcon = false 时不走渐变着色",
            tintIcon = false,
        )
    }

    ShowcaseSection("GroupCard 分组卡") {
        var selectedIds by remember { mutableStateOf(setOf("homework")) }
        val items = listOf(
            GroupCardItem(id = "homework", label = "作业", value = "12", pinned = true),
            GroupCardItem(id = "daily", label = "日常琐事", value = "5"),
            GroupCardItem(
                id = "ideas",
                label = "标签行",
                description = "行首带彩色图标",
                value = "3",
                icon = FreshIcons.Tag,
                iconTint = MaterialTheme.colorScheme.primary,
            ),
        )
        GroupCard(
            items = items,
            pinnedContentDescription = "置顶",
            onItemClick = {},
        )
        GroupCard(
            items = items,
            pinnedContentDescription = "置顶",
            editing = true,
            selectedIds = selectedIds,
            onToggleSelect = { id ->
                selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
            },
            onMove = { _, _ -> },
        )
    }

    ShowcaseSection("TagChoosingCard 标签选择") {
        var selectedNames by remember { mutableStateOf(setOf("重点")) }
        TagChoosingCard(
            userTags = listOf(
                TagItem(name = "重点", color = MaterialTheme.colorScheme.primary),
                TagItem(name = "复习", color = MaterialTheme.freshColors.urgentOrange),
            ),
            courseTags = listOf(
                TagItem(name = "高等数学", color = MaterialTheme.freshColors.urgentGreen),
            ),
            selectedNames = selectedNames,
            onSelectionChange = { selectedNames = it },
            onAddTag = { _, _ -> },
            onDeleteTag = {},
            deleteLabel = "删除",
        )
    }

    ShowcaseSection("SettingsRowText / Chevron 行内原子") {
        SheetCard(modifier = Modifier.fillMaxWidth()) {
            SettingsRowText(
                label = "带描述的行文本",
                description = "行卡里的说明文字",
                modifier = Modifier.weight(1f),
            )
            Chevron()
        }
        SheetCard(modifier = Modifier.fillMaxWidth()) {
            SettingsRowText(
                label = "fillWidth = true",
                description = "标题抢占整行宽",
                fillWidth = true,
            )
        }
    }

    ShowcaseSection("NoteCardSectionHeader 分组标题") {
        var expanded by remember { mutableStateOf(true) }
        NoteCardSectionHeader(
            title = "今天",
            expanded = expanded,
            onToggleClick = { expanded = !expanded },
        )
        NoteCardSectionHeader(
            title = "编辑态",
            expanded = true,
            onToggleClick = {},
            editMode = true,
            allSelected = false,
            onSelectAllToggle = {},
        )
    }
}
