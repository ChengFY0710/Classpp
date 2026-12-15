package com.fangyi.freshui.showcase

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.component.BottomColorSelectCard
import com.fangyi.freshui.component.BottomDateSelectCard
import com.fangyi.freshui.component.BottomNumberSelectCard
import com.fangyi.freshui.component.BottomSelectCard
import com.fangyi.freshui.component.BottomSelectSheet
import com.fangyi.freshui.component.BottomTextFieldCard
import com.fangyi.freshui.component.BottomTimeSelectCard
import com.fangyi.freshui.component.ConfirmDialogCard
import com.fangyi.freshui.component.DialogPillButton
import com.fangyi.freshui.component.FadeOverlayDialog
import com.fangyi.freshui.component.LoadingOverlay
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.PinnedSheetSearchField
import com.fangyi.freshui.component.PopupMenuCard
import com.fangyi.freshui.component.PopupMenuContent
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetInfoCard
import com.fangyi.freshui.component.SheetInfoEntry
import com.fangyi.freshui.component.SheetPillButton
import com.fangyi.freshui.component.SheetSearchFieldDefaultHeight
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles

/**
 * 浮层陈列（容器）：[OverlaySheet] 的全屏卡（含钉顶搜索条的真实接法）、底部选择卡、淡入浮层、确认框。
 *
 * 浮层都填满父容器，所以每个演示各自装在一个固定高度的 [Box] 里——预览里看到的「卡片高度」
 * 就是宿主给浮层的可用高度。
 */
@Composable
internal fun OverlaySheetGallery() {
    ShowcaseSection("OverlaySheet 主浮层（含 PinnedSheetSearchField）") {
        val listState = rememberLazyListState()
        val anchorRootY = remember { mutableFloatStateOf(0f) }
        var searchHeight by remember { mutableStateOf(SheetSearchFieldDefaultHeight) }
        var query by remember { mutableStateOf("") }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(460.dp),
        ) {
            OverlaySheet(
                title = "第 8 周课程",
                confirmLabel = "确认",
                onConfirm = {},
                rightAction = SheetTopAction(
                    label = "取消",
                    icon = FreshIcons.Dismiss,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    onClick = {},
                ),
                onDismiss = {},
                lazyState = listState,
                bottomContent = {
                    SheetPillButton(
                        label = "添加课程",
                        icon = FreshIcons.Add,
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        onClick = {},
                    )
                },
                contentOverlay = {
                    PinnedSheetSearchField(
                        anchorRootY = anchorRootY,
                        value = query,
                        onValueChange = { query = it },
                        placeholder = "搜索课程",
                        clearContentDescription = "清空搜索",
                        onHeightMeasured = { searchHeight = it },
                    )
                },
                lazyContent = {
                    // 占位项：搜索条跟着它的实测坐标走（见 PinnedSheetSearchField KDoc）
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(searchHeight)
                                .onGloballyPositioned { anchorRootY.floatValue = it.positionInRoot().y },
                        )
                    }
                    items(6) { index ->
                        SheetCard {
                            Text(
                                text = "第 ${index + 1} 条课程",
                                style = MaterialTheme.freshTextStyles.fieldLabel,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
            ) {}
        }
        ShowcaseNote("lazyContent 模式 + contentOverlay 槽 + imeBehavior = ContentScroll 是搜索条的完整接法。")
    }

    ShowcaseSection("BottomSelectSheet 底部选择卡") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        ) {
            BottomSelectSheet(
                title = "选择课程颜色",
                cancelLabel = "取消",
                confirmLabel = "确定",
                onDismiss = {},
                onConfirm = {},
            ) {
                BottomSelectCard {
                    Text(
                        text = "自定义内容放这里（BottomSelectCard 负责卡内行样式）",
                        style = MaterialTheme.freshTextStyles.fieldValue,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }

    ShowcaseSection("FadeOverlayDialog 淡入浮层 + ConfirmDialogCard 确认框") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp),
        ) {
            FadeOverlayDialog(
                visible = true,
                onDismiss = {},
                onDismissed = {},
            ) {
                ConfirmDialogCard(
                    title = "删除这门课程？",
                    message = "删除后课表与待办里的关联记录一并移除。",
                    buttons = {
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
                    },
                )
            }
        }
    }
}

/**
 * 浮层陈列（弹卡与菜单）：四种底部弹卡、磨砂菜单卡、加载层。
 *
 * [com.fangyi.freshui.component.PopupMenuPopup] 是带锚点定位的 `Popup` 窗口，静态预览不渲染窗口
 * 内容（与既有预览一致），这里用同源的 [PopupMenuContent] 展示视觉；定位、外点收起、返回键
 * 与磨砂采样的接线契约写在它的 KDoc。
 */
@Composable
internal fun OverlayMenuGallery() {
    val menuSections = listOf(
        PopupMenuSection(
            items = listOf(
                PopupMenuItem(label = "编辑", icon = FreshIcons.Add),
                PopupMenuItem(label = "置顶", icon = FreshIcons.Pin, checked = true),
            ),
        ),
        PopupMenuSection(
            showDivider = true,
            items = listOf(
                PopupMenuItem(label = "删除", icon = FreshIcons.Delete, destructive = true),
            ),
        ),
    )

    ShowcaseSection("PopupMenuCard / PopupMenuContent 菜单卡") {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            // 菜单内容自带 verticalScroll，陈列页外层也是纵向滚动容器：给一个有限的最大高度，
            // 避免滚动列在无界高度约束下被测量（Android Studio 预览与网页画廊同理）
            PopupMenuCard(
                sections = menuSections,
                modifier = Modifier.fillMaxWidth(),
                maxHeight = 320.dp,
            )
            PopupMenuContent(
                sections = menuSections,
                modifier = Modifier.fillMaxWidth(),
                maxHeight = 320.dp,
            )
        }
    }

    ShowcaseSection("BottomTextFieldCard 底部输入卡") {
        var text by remember { mutableStateOf("高等数学") }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        ) {
            BottomTextFieldCard(
                visible = true,
                onDismiss = {},
                title = "重命名课程",
                value = text,
                onValueChange = { text = it },
                onConfirm = {},
                cancelLabel = "取消",
                confirmLabel = "确定",
            )
        }
    }

    ShowcaseSection("BottomNumberSelectCard 数字选择卡") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        ) {
            BottomNumberSelectCard(
                visible = true,
                onDismiss = {},
                title = "选择周数",
                cancelLabel = "取消",
                confirmLabel = "确定",
                valueRange = 1..30,
                initialValue = 8,
                unit = "周",
                onConfirm = {},
            )
        }
    }

    ShowcaseSection("BottomTimeSelectCard 时间选择卡") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        ) {
            BottomTimeSelectCard(
                visible = true,
                onDismiss = {},
                cancelLabel = "取消",
                confirmLabel = "确定",
                onConfirm = { _, _ -> },
            )
        }
    }

    ShowcaseSection("BottomDateSelectCard 日期选择卡") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(460.dp),
        ) {
            BottomDateSelectCard(
                visible = true,
                onDismiss = {},
                cancelLabel = "取消",
                confirmLabel = "确定",
                initialYear = 2026,
                initialMonth = 8,
                initialDay = 27,
                onConfirm = { _, _, _ -> },
            )
        }
    }

    ShowcaseSection("BottomColorSelectCard 颜色选择卡") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp),
        ) {
            BottomColorSelectCard(
                visible = true,
                onDismiss = {},
                cancelLabel = "取消",
                confirmLabel = "确定",
                colors = listOf(
                    MaterialTheme.colorScheme.primary,
                    MaterialTheme.freshColors.urgentOrange,
                    MaterialTheme.freshColors.urgentGreen,
                    MaterialTheme.freshColors.urgentYellow,
                ),
                onConfirm = {},
            )
        }
    }

    ShowcaseSection("LoadingOverlay 加载层") {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(200.dp),
        ) {
            LoadingOverlay(visible = true, message = "正在同步…")
        }
    }

    ShowcaseSection("SheetInfoCard 在浮层内的形态") {
        SheetInfoCard(
            entries = listOf(
                SheetInfoEntry(label = "浮层内信息卡", value = "与设置卡同宽同圆角"),
            ),
        )
    }
}
