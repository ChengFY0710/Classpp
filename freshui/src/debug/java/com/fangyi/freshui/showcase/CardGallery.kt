package com.fangyi.freshui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.component.AiChatInputBar
import com.fangyi.freshui.component.BottomNavBar
import com.fangyi.freshui.component.ChecklistCard
import com.fangyi.freshui.component.ChecklistItem
import com.fangyi.freshui.component.NavTabItem
import com.fangyi.freshui.component.NoteCard
import com.fangyi.freshui.component.NoteCardSwipeLayer
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetInfoBanner
import com.fangyi.freshui.component.SheetInfoCard
import com.fangyi.freshui.component.SheetInfoEntry
import com.fangyi.freshui.motion.BlurReveal
import com.fangyi.freshui.motion.BlurText
import com.fangyi.freshui.motion.RevealExpandable
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles

/**
 * 卡片陈列：信息卡、校验横幅、待办清单卡、可滑卡壳、待办卡片、AI 输入条、通用行卡、
 * 底部导航，以及动效原语的演示：BlurReveal（模糊浮现 / 消失）、BlurText（文字交叉模糊）
 * 与 RevealExpandable（先让位、再模糊浮现的两段式展开）。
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
                            valueColor = MaterialTheme.freshColors.secondaryText,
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
                    icon = FreshIcons.Pin,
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
                            style = MaterialTheme.freshTextStyles.fieldValue,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    ShowcaseSection("NoteCard 待办卡片") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 基础与换行标题
            NoteCard(title = "户口乔迁材料报送", time = "12:30", onCheckedChange = {})
            NoteCard(title = "待办标题待办标题待办标题待办标题待办标题待办标题待办标题待办标题", time = "12:30", onCheckedChange = {})
            // 标签配色（「复习」不在配色表里 → 回落主题 Primary）与多标签
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("高等数学", "实验报告", "复习"),
                tagColors = mapOf("实验报告" to Color(0xFFE5645C)),
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = List(5) { "待办标签" },
                onCheckedChange = {},
            )
            // 紧急旗标四档色（调用方按业务档位映射，null 不画旗）
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                flagColor = MaterialTheme.colorScheme.error,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                flagColor = MaterialTheme.freshColors.urgentOrange,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                flagColor = MaterialTheme.freshColors.urgentYellow,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                flagColor = MaterialTheme.freshColors.urgentGreen,
                onCheckedChange = {},
            )
            // 完成态与逾期态
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                completed = true,
                onCheckedChange = {},
            )
            NoteCard(title = "户口乔迁材料报送", time = "6/18 14:30", overdue = true, onCheckedChange = {})
            // 截止时间各色（调用方按剩余天数映射）
            NoteCard(
                title = "户口乔迁材料报送",
                deadline = "后天 8:00",
                deadlineColor = MaterialTheme.freshColors.urgentYellow,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                deadline = "明天 8:00",
                deadlineColor = MaterialTheme.freshColors.urgentOrange,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                deadline = "今天 8:00",
                deadlineColor = MaterialTheme.colorScheme.error,
                onCheckedChange = {},
            )
            // 重复规则 + 来源徽标
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                repeat = "每天",
                sourceLabel = "高等数学",
                tags = listOf("待办标签"),
                onCheckedChange = {},
            )
            // 已删除 / 已归档样式（右侧撤回/取消归档按钮）
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                deleted = true,
                onRestore = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                tags = listOf("待办标签"),
                archived = true,
                onUnarchive = {},
            )
            // 编辑选中形态：选中（2dp Primary 蓝框）与未选中对照
            NoteCard(title = "户口乔迁材料报送", time = "12:30", onCheckedChange = {}, selected = true)
            NoteCard(title = "户口乔迁材料报送", time = "12:30", onCheckedChange = {}, selected = false)
            // 打卡进度：左区「XX%」+ 卡底 6dp 进度条（与完成态无关，收口即 100%）
            NoteCard(
                title = "户口乔迁材料报送",
                time = "全天",
                repeat = "打卡",
                checkInPercent = 45,
                deadline = "明天 8:00",
                deadlineColor = MaterialTheme.freshColors.urgentOrange,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "全天",
                repeat = "打卡",
                checkInPercent = 100,
                completed = true,
                onCheckedChange = {},
            )
        }
    }

    // 倒计时形态：取色与右侧截止时间同源；完成态退场（countdownDays 有值也不渲染）
    ShowcaseSection("NoteCard 倒计时形态") {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                deadline = "3/12 6:00",
                deadlineColor = MaterialTheme.colorScheme.primary,
                countdownDays = 25,
                tags = listOf("待办标签"),
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                deadline = "3/12 6:00",
                deadlineColor = MaterialTheme.colorScheme.error,
                countdownDays = -25,
                tags = listOf("待办标签"),
                overdue = true,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                deadline = "明天 8:00",
                deadlineColor = MaterialTheme.freshColors.urgentOrange,
                countdownDays = 1,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                deadline = "今天 8:00",
                deadlineColor = MaterialTheme.colorScheme.error,
                countdownDays = 0,
                onCheckedChange = {},
            )
            NoteCard(
                title = "户口乔迁材料报送",
                time = "12:30",
                deadline = "3/12 6:00",
                deadlineColor = MaterialTheme.colorScheme.primary,
                countdownDays = 25,
                tags = listOf("待办标签"),
                completed = true,
                onCheckedChange = {},
            )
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
                        style = MaterialTheme.freshTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = "右槽",
                        style = FreshTextTokens.settingsDescription,
                        color = MaterialTheme.freshColors.secondaryText,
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
                        style = MaterialTheme.freshTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    ShowcaseSection("BlurReveal 模糊浮现 / 消失") {
        ShowcaseCard {
            ShowcaseField {
                var shown by remember { mutableStateOf(true) }
                BlurReveal(visible = shown) {
                    SheetCard(onClick = { shown = false }) {
                        Text(
                            text = "点我消失：淡出变糊后移除节点，再点下方卡片重新浮现",
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                BlurReveal(visible = !shown) {
                    SheetCard(onClick = { shown = true }) {
                        Text(
                            text = "点我浮现：从模糊中上浮聚焦",
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }
        }
    }

    ShowcaseSection("RevealExpandable 让位后模糊浮现") {
        ShowcaseCard {
            ShowcaseField {
                var shown by remember { mutableStateOf(false) }
                SheetCard(onClick = { shown = !shown }) {
                    Text(
                        text = if (shown) "点我收起：卡先谢幕，槽位再收拢" else "点我展开：邻卡先让位，卡再浮现",
                        style = MaterialTheme.freshTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                RevealExpandable(expanded = shown) {
                    SheetCard(onClick = {}) {
                        Text(
                            text = "让位到约 97% 后，内容才开始模糊浮现",
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
                SheetCard(onClick = {}) {
                    Text(
                        text = "邻居卡：让位 / 收拢时逐帧移动",
                        style = MaterialTheme.freshTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    ShowcaseSection("BlurText 文字交叉模糊") {
        ShowcaseCard {
            ShowcaseField {
                var index by remember { mutableIntStateOf(0) }
                val words = listOf("高等数学", "大学物理", "线性代数与解析几何")
                SheetCard(onClick = { index = (index + 1) % words.size }) {
                    BlurText(
                        text = words[index],
                        modifier = Modifier.fillMaxWidth(),
                        textAlign = TextAlign.Center,
                    ) { value, textModifier ->
                        Text(
                            text = value,
                            modifier = textModifier,
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }

    ShowcaseSection("BottomNavBar 底部导航") {
        var selectedTab by remember { mutableIntStateOf(1) }
        ShowcaseCard {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                BottomNavBar(
                    tabs = listOf(
                        NavTabItem(icon = FreshIcons.Day, label = "日程"),
                        NavTabItem(icon = FreshIcons.Calendar, label = "课表"),
                        NavTabItem(
                            icon = FreshIcons.Notes,
                            label = "待办",
                            selectedIcon = FreshIcons.NoteAdd,
                            selectedLabel = "新建",
                        ),
                    ),
                    selectedIndex = selectedTab,
                    onTabSelected = { selectedTab = it },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
            }
        }
        ShowcaseNote("胶囊数量与内容由 tabs 提供，点击 / 长按回调把下标抛回宿主，选中项可换装图标与文案。")
    }
}
