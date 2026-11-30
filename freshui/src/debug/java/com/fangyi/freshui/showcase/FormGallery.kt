package com.fangyi.freshui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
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
import com.fangyi.freshui.component.SheetSearchField
import com.fangyi.freshui.component.SheetTextArea
import com.fangyi.freshui.component.SheetTextField
import com.fangyi.freshui.component.SheetTextFieldGroup
import com.fangyi.freshui.component.SheetTextFieldItem
import com.fangyi.freshui.component.TagChoosingCard
import com.fangyi.freshui.component.TagItem
import com.fangyi.freshui.component.WebAddressBar
import com.fangyi.freshui.theme.ClassppTextTokens
import com.fangyi.freshui.theme.classppColors
import com.fangyi.freshui.theme.classppTextStyles

/**
 * 表单陈列：输入框、搜索、地址栏、单选/多选、设置卡三种行型、分组卡、标签选择、分组标题。
 *
 * 全部组件的状态都提在调用方（[remember] 放在这里，不在组件内），与正式用法一致。
 */
@Composable
internal fun FormGallery() {
    ShowcaseSection("SheetTextField 输入框") {
        var name by remember { mutableStateOf("高等数学") }
        var error by remember { mutableStateOf("") }
        ShowcaseCard {
            ShowcaseField {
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
        }
    }

    ShowcaseSection("SheetTextFieldGroup 输入框组") {
        var first by remember { mutableStateOf("") }
        var second by remember { mutableStateOf("A301") }
        ShowcaseCard {
            ShowcaseField {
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
        }
    }

    ShowcaseSection("SheetTextArea 多行文本") {
        var note by remember { mutableStateOf("") }
        ShowcaseCard {
            ShowcaseField {
                SheetTextArea(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = "备注（可多行）",
                )
            }
        }
    }

    ShowcaseSection("SheetSearchField 搜索框") {
        var query by remember { mutableStateOf("") }
        ShowcaseCard {
            ShowcaseField {
                SheetSearchField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = "搜索课程 / 待办",
                    clearContentDescription = "清空搜索",
                )
            }
        }
    }

    ShowcaseSection("WebAddressBar 地址栏") {
        var url by remember { mutableStateOf("https://example.com") }
        var desktop by remember { mutableStateOf(false) }
        ShowcaseCard {
            ShowcaseField {
                WebAddressBar(
                    value = url,
                    onValueChange = { url = it },
                    onOpen = {},
                    placeholder = "输入网址",
                    desktopMode = desktop,
                    onDesktopModeChange = { desktop = it },
                )
                ShowcaseNote("已打开的地址与输入一致时右侧换成「更多」；loading / statusText / readOnly 各有独立形态。")
            }
        }
    }

    ShowcaseSection("RowChoiceCard 单选行卡") {
        var selected by remember { mutableStateOf(1) }
        ShowcaseCard {
            ShowcaseField {
                RowChoiceCard(
                    options = listOf("按周重复", "按月重复", "不重复"),
                    selectedIndex = selected,
                    onSelect = { selected = it },
                )
            }
        }
    }

    ShowcaseSection("SelectCard 多选卡") {
        var picked by remember { mutableStateOf(setOf(0)) }
        ShowcaseCard {
            ShowcaseField {
                SelectCard(
                    options = listOf("早八", "下午", "晚课"),
                    selectedIndices = picked,
                    onSelectionChange = { picked = it },
                    multiSelect = true,
                )
            }
        }
    }

    ShowcaseSection("ActionRowCard 动作行卡") {
        ShowcaseCard {
            ShowcaseField {
                ActionRowCard(
                    label = "添加一门课程",
                    icon = R.drawable.ic_add,
                    enabled = true,
                    onClick = {},
                )
                ActionRowCard(
                    label = "不可用的动作",
                    icon = R.drawable.ic_delete,
                    enabled = false,
                    onClick = {},
                )
            }
        }
    }

    ShowcaseSection("SettingsCard 设置卡（五种行型）") {
        var toggle by remember { mutableStateOf(true) }
        var slider by remember { mutableStateOf(0.6f) }
        ShowcaseCard {
            ShowcaseField {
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
                                    style = MaterialTheme.classppTextStyles.fieldValue,
                                )
                            },
                            onClick = {},
                        ),
                    ),
                )
            }
        }
    }

    ShowcaseSection("SettingsCardwithIcon 带图标设置卡") {
        ShowcaseCard {
            ShowcaseField {
                SettingsCardwithIcon(
                    items = listOf(
                        SettingsCardwithIconItem(
                            icon = R.drawable.ic_globe,
                            label = "带图标行",
                            description = "行首 24dp 图标",
                            value = "开启",
                            trailingIcon = R.drawable.ic_chevron_right,
                            onClick = {},
                        ),
                        SettingsCardwithIconItem(
                            icon = R.drawable.ic_clock,
                            label = "第二行",
                            onClick = {},
                        ),
                    ),
                )
            }
        }
    }

    ShowcaseSection("SettingsInfoHeaderCard 信息头卡") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsInfoHeaderCard(
                icon = R.drawable.ic_info_regular,
                title = "关于 FreshUI",
                description = "标题 primary 渐变图标 + 说明文字，用于设置页顶部与关于页。",
            )
            SettingsInfoHeaderCard(
                icon = R.drawable.ic_info_regular,
                title = "保留图标原色",
                description = "tintIcon = false 时不走渐变着色（应用 Logo 等品牌资源）。",
                tintIcon = false,
            )
        }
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
                icon = R.drawable.ic_tag,
                iconTint = MaterialTheme.colorScheme.primary,
            ),
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            ShowcaseCard {
                ShowcaseField("普通态") {
                    GroupCard(
                        items = items,
                        pinnedContentDescription = "置顶",
                        onItemClick = {},
                    )
                }
            }
            ShowcaseCard {
                ShowcaseField("编辑态（置顶区锁序、勾选标记替换箭头）") {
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
                    ShowcaseNote("长按条目进入编辑态；置顶项在编辑态不可起手拖拽。")
                }
            }
        }
    }

    ShowcaseSection("TagChoosingCard 标签选择") {
        var selectedNames by remember { mutableStateOf(setOf("重点")) }
        ShowcaseCard {
            ShowcaseField {
                TagChoosingCard(
                    userTags = listOf(
                        TagItem(name = "重点", color = MaterialTheme.colorScheme.primary),
                        TagItem(name = "复习", color = MaterialTheme.classppColors.urgentOrange),
                    ),
                    courseTags = listOf(
                        TagItem(name = "高等数学", color = MaterialTheme.classppColors.urgentGreen),
                    ),
                    selectedNames = selectedNames,
                    onSelectionChange = { selectedNames = it },
                    onAddTag = { _, _ -> },
                    onDeleteTag = {},
                    deleteLabel = "删除",
                )
            }
        }
    }

    ShowcaseSection("SettingsRowText / Chevron 行内原子") {
        ShowcaseCard {
            ShowcaseRow(
                label = "带描述的行文本",
                description = "description 走 settingsDescription 角色",
                trailing = { Chevron() },
            )
            ShowcaseField {
                SettingsRowText(
                    label = "fillWidth = true 时标题抢占整行宽",
                    description = "供自定义行拼装时复用",
                    fillWidth = true,
                )
            }
        }
    }

    ShowcaseSection("NoteCardSectionHeader 分组标题") {
        var expanded by remember { mutableStateOf(true) }
        ShowcaseCard {
            ShowcaseField {
                NoteCardSectionHeader(
                    title = "今天",
                    expanded = expanded,
                    onToggleClick = { expanded = !expanded },
                )
                NoteCardSectionHeader(
                    title = "编辑态（全选 / 取消全选）",
                    expanded = true,
                    onToggleClick = {},
                    editMode = true,
                    allSelected = false,
                    onSelectAllToggle = {},
                )
                Text(
                    text = "展开态把内容插在下方，箭头与标题同排。",
                    style = ClassppTextTokens.settingsDescription,
                    color = MaterialTheme.classppColors.secondaryText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                )
            }
        }
    }
}
