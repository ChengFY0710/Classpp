package com.fangyi.freshui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
import com.fangyi.freshui.component.AiChatInputBar
import com.fangyi.freshui.component.ChecklistCard
import com.fangyi.freshui.component.ChecklistItem
import com.fangyi.freshui.component.NoteCardSwipeLayer
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetInfoBanner
import com.fangyi.freshui.component.SheetInfoCard
import com.fangyi.freshui.component.SheetInfoEntry
import com.fangyi.freshui.theme.ClassppTextTokens
import com.fangyi.freshui.theme.classppColors
import com.fangyi.freshui.theme.classppTextStyles

/**
 * 卡片陈列：信息卡、校验横幅、待办清单卡、可滑卡壳、AI 输入条、通用行卡。
 *
 * [NoteCardSwipeLayer] 只在有 [com.fangyi.freshui.component.NoteCardSwipe] 时暴露左滑动作；
 * 静态预览传 null，展示的就是无手势的纯卡壳。
 */
@Composable
internal fun CardGallery() {
    ShowcaseSection("SheetInfoCard 信息卡") {
        ShowcaseCard {
            ShowcaseField {
                SheetInfoCard(
                    entries = listOf(
                        SheetInfoEntry(label = "课程", value = "高等数学"),
                        SheetInfoEntry(label = "时间", value = "周一 3-4 节"),
                        SheetInfoEntry(
                            label = "地点",
                            value = "A301",
                            valueColor = MaterialTheme.classppColors.secondaryText,
                        ),
                    ),
                )
            }
        }
    }

    ShowcaseSection("SheetInfoBanner 校验横幅") {
        ShowcaseCard {
            ShowcaseField {
                SheetInfoBanner(text = "同一时间已有课程，请调整节次")
                SheetInfoBanner(text = "校验通过：时间未冲突", isError = false)
            }
        }
    }

    ShowcaseSection("ChecklistCard 待办清单卡") {
        var checked by remember { mutableStateOf(setOf("hw")) }
        ShowcaseCard {
            ShowcaseField {
                ChecklistCard(
                    title = "收集箱",
                    items = listOf(
                        ChecklistItem(
                            id = "hw",
                            title = "交实验报告",
                            time = "今天 22:00",
                            tags = listOf("重点"),
                            completed = "hw" in checked,
                            repeat = "每周",
                        ),
                        ChecklistItem(
                            id = "read",
                            title = "预习第 5 章",
                            time = "明天 08:00",
                            deadline = "已逾期 1 天",
                            deadlineColor = MaterialTheme.colorScheme.error,
                            overdue = true,
                            completed = "read" in checked,
                        ),
                    ),
                    onTodoClick = {},
                    iconRes = R.drawable.ic_pin,
                    headerColor = MaterialTheme.colorScheme.primary,
                    onItemCheckedChange = { item, isChecked ->
                        checked = if (isChecked) checked + item.id else checked - item.id
                    },
                )
            }
        }
    }

    ShowcaseSection("ChecklistCard 紧凑形态（收集箱瀑布流）") {
        ShowcaseCard {
            ShowcaseField {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    ChecklistCard(
                        title = "今天",
                        items = listOf(
                            ChecklistItem(id = "a", title = "交实验报告", time = "22:00"),
                            ChecklistItem(id = "b", title = "预习第 5 章", completed = true),
                        ),
                        onTodoClick = {},
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                    ChecklistCard(
                        title = "明天",
                        items = listOf(
                            ChecklistItem(id = "c", title = "小组讨论", time = "10:00", tags = listOf("重点")),
                        ),
                        onTodoClick = {},
                        modifier = Modifier.weight(1f),
                        compact = true,
                    )
                }
            }
        }
    }

    ShowcaseSection("NoteCardSwipeLayer 可滑卡壳") {
        ShowcaseCard {
            ShowcaseField {
                NoteCardSwipeLayer(swipe = null) {
                    SheetCard {
                        Text(
                            text = "滑动手势由调用方创建 NoteCardSwipe 后接入，此处是无手势形态",
                            style = MaterialTheme.classppTextStyles.fieldValue,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    ShowcaseSection("AiChatInputBar AI 输入条") {
        var text by remember { mutableStateOf("") }
        var sendingText by remember { mutableStateOf("") }
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            AiChatInputBar(
                value = text,
                onValueChange = { text = it },
                placeholder = "点击输入和 AI 对话",
            )
            AiChatInputBar(
                value = sendingText,
                onValueChange = { sendingText = it },
                placeholder = "点击输入和 AI 对话",
                sendingPlaceholder = "AI 正在回答",
                sending = true,
            )
        }
    }

    ShowcaseSection("SheetCard 通用行卡") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "左槽：图标或标题",
                        style = MaterialTheme.classppTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "右槽",
                        style = ClassppTextTokens.settingsDescription,
                        color = MaterialTheme.classppColors.secondaryText,
                    )
                }
            }
            SheetCard(onClick = {}) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(24.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "可点击形态（onClick 非空）",
                        style = MaterialTheme.classppTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
}
