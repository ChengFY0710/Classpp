package com.fangyi.classpp.ui.settings

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SettingsInfoHeaderCard
import com.fangyi.freshui.component.SheetBottomSlack
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.LocalPageOverlayActive
import com.fangyi.freshui.motion.LocalPageOverlayPrewarm
import com.fangyi.freshui.motion.rememberOffsetOverscrollEffect
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.isDarkTheme
import com.fangyi.freshui.theme.themeAccent
import com.fangyi.classpp.widget.WidgetLayoutMode
import com.fangyi.classpp.widget.WidgetLayoutPreferences
import com.fangyi.classpp.widget.WidgetStyle
import com.fangyi.classpp.widget.WidgetStylePreferences
import com.fangyi.classpp.widget.refreshTodayCoursesWidget
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

/**
 * 小部件子页（设置 → 小部件）：由 [SettingsScreen] 以整页覆盖转场组合在根页之上
 * （与通知子页同源，ui.motion 的 PageOverlayTransition），返回按钮/返回键经 [onBack]
 * 回到设置根页。
 *
 * 正文为一组「桌面小部件」信息头卡 + 两张选型卡：
 * - 样式（[WidgetStyle]）三选一：「跟随课表」默认，按课表页当前样式（含「明快清新」）绘制；
 *   另可固定为「简约高级」或「明快清新」；
 * - 适应布局（[WidgetLayoutMode]）：首页 4×2「今日课程」组件在不同桌面网格（HyperOS 的
 *   4×6 / 4×7、图标无字模式）下会被分到不同实际高度，选型后组件按档位在卡片上下内缩
 *   （[WidgetLayoutMode] 的 insets 表），换网格时卡片视觉高度保持一致；小米系未手动选择时
 *   默认 4×6，其余机型标准档。
 * 选中即落盘（[WidgetStylePreferences] / [WidgetLayoutPreferences]）并刷新组件快照，
 * 桌面无需重加组件。
 */
@Composable
fun WidgetSettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    // 设置页任一覆盖层是否正在转场：顶栏据此冻结重放就位帧
    settingsTransforming: () -> Boolean = { false },
) {
    val context = LocalContext.current
    // 偏好真源：进页 load 一次，此后每次变更即时落盘并刷新组件（apply 异步，同 themeMode 模式）
    var layoutMode by remember { mutableStateOf(WidgetLayoutPreferences.load(context)) }
    var widgetStyle by remember { mutableStateOf(WidgetStylePreferences.load(context)) }
    val scope = rememberCoroutineScope()
    val setLayoutMode: (WidgetLayoutMode) -> Unit = { mode ->
        layoutMode = mode
        WidgetLayoutPreferences.save(context, mode)
        // 快照里带 insets：刷新即重绘，已存在的组件实例不需要重加
        scope.launch { refreshTodayCoursesWidget(context) }
    }
    val setWidgetStyle: (WidgetStyle) -> Unit = { style ->
        widgetStyle = style
        WidgetStylePreferences.save(context, style)
        // 快照里带行卡取色：刷新即重绘，已存在的组件实例不需要重加
        scope.launch { refreshTodayCoursesWidget(context) }
    }
    // 选项表建一次：行值文字与弹菜单条目同源（labelRes 各占一个字符串资源，天然互异）
    val layoutItems = WidgetLayoutMode.entries.map { it.labelRes to stringResource(it.labelRes) }
    val styleItems = WidgetStyle.entries.map { it.labelRes to stringResource(it.labelRes) }

    // 采样源状态提到 Scaffold 之外：选择行菜单（Popup 窗口）也要用它做卡片磨砂
    val hazeState = rememberHazeState()
    // 顶栏返回按钮的液态玻璃：采样层挂正文列（与 hazeSource 同一节点，Haze 管顶栏
    // 磨砂、Backdrop 只喂返回按钮）；null = 玻璃关闭，标记不挂载
    val glassBackdrop = rememberSettingsGlassBackdrop()
    // 滚动状态上提：冻结键要读滚动位置
    val scrollState = rememberScrollState()
    // 滚动位置不跨次留存：本页退场播完后滚回顶部，下次进入从顶部开始
    ResetScrollWhenHidden(LocalPageOverlayActive.current, scrollState)
    // 标题渐显要把过滚动算进内容位移（可滚页面读边缘橡皮筋，不足一屏读整页橡皮筋）
    val overscrollEffect = rememberOffsetOverscrollEffect()
    // 预热帧也要挂 Haze；隐藏态不录制，保留上一次活跃期的就位帧
    val hazeActive = LocalPageOverlayActive.current || LocalPageOverlayPrewarm.current
    val darkTheme = MaterialTheme.isDarkTheme
    val themeAccent = MaterialTheme.themeAccent

    Scaffold(
        modifier = modifier,
        // 统一不避让横向 inset：内容全宽出血（左右顶到屏幕边缘）；纵向由内容与顶栏自理（同设置根页）
        contentWindowInsets = WindowInsets(0),
    ) { contentPadding ->
        // contentWindowInsets = WindowInsets(0)：padding 恒为 0，显式消费以满足 Scaffold 内距约定
        // 顶栏叠在内容之上：内容整屏铺开（hazeSource），首屏经 topBarHeight 内缩到顶栏之下，
        // 上滑时从顶栏背后滚过，顶栏用 Haze 对其做自上而下的渐变背景模糊
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            var topBarHeight by remember { mutableStateOf(0.dp) }
            val density = LocalDensity.current
            val freezeEpoch = LocalSettingsFreezeEpoch.current
            // 冻结键：主题/顶栏高度/滚动位置/布局档位/样式任一变化都回退实时绘制
            val freezeKey: () -> Any = remember(
                darkTheme,
                themeAccent,
                scrollState,
                layoutMode,
                widgetStyle,
                freezeEpoch,
            ) {
                {
                    SettingsTopBarFreezeKey(
                        page = SettingsPage.Widget,
                        darkTheme = darkTheme,
                        topBarHeight = topBarHeight,
                        scroll = scrollState.value,
                        epoch = freezeEpoch,
                        inputs = listOf(themeAccent, layoutMode, widgetStyle),
                    )
                }
            }
            // 手势条（小白条）区域：内容可铺到屏幕底，末尾留出这段避免被遮挡
            val navBarPadding = LocalNavigationBarHeight.current

            // 采样源始终挂正文列：顶栏背后才有内容可采（不可省）
            SettingsScrollContent(
                scrollState = scrollState,
                overscrollEffect = overscrollEffect,
                hazeState = hazeState,
                glassBackdrop = glassBackdrop,
                topPadding = topBarHeight + TopBarContentGap,
                bottomPadding = navBarPadding + SheetBottomSlack,
                // 转场期禁滚：冻结键含滚动位置，滚动会让键失配回退实时 Haze
                scrollBlocked = settingsTransforming,
            ) {
                // 信息头卡不带分组标题：与通知页头部卡同构
                CardSection {
                    SettingsInfoHeaderCard(
                        icon = FreshIcons.AppFolder,
                        iconColor = MaterialTheme.colorScheme.primary,
                        title = stringResource(R.string.widget_header_title),
                        description = stringResource(R.string.widget_header_description),
                    )
                }
                CardSection(title = stringResource(R.string.settings_widgets)) {
                    // 样式三选一（默认跟随课表）：选项 id 用 labelRes，天然互异且随语言切换
                    SettingsCard(
                        // 选择行菜单的磨砂采样源：页面自己的 hazeState（正文列即其采样源）
                        hazeState = hazeState,
                        items = listOf(
                            SettingsCardItem.Select(
                                label = stringResource(R.string.widget_style_title),
                                description = stringResource(R.string.widget_style_description),
                                value = stringResource(widgetStyle.labelRes),
                                items = styleItems,
                                selectedId = widgetStyle.labelRes,
                                onPick = { labelRes ->
                                    WidgetStyle.entries
                                        .firstOrNull { it.labelRes == labelRes }
                                        ?.let(setWidgetStyle)
                                },
                            ),
                        ),
                    )
                    SettingsCard(
                        hazeState = hazeState,
                        items = listOf(
                            SettingsCardItem.Select(
                                label = stringResource(R.string.widget_layout_title),
                                description = stringResource(R.string.widget_layout_description),
                                value = stringResource(layoutMode.labelRes),
                                items = layoutItems,
                                selectedId = layoutMode.labelRes,
                                onPick = { labelRes ->
                                    WidgetLayoutMode.entries
                                        .firstOrNull { it.labelRes == labelRes }
                                        ?.let(setLayoutMode)
                                },
                            ),
                        ),
                    )
                }
            }

            SettingsTopBar(
                title = stringResource(R.string.settings_widgets),
                onBack = onBack,
                // 子页在覆盖层隐藏时仍常驻组合、整页停在屏外：只在活跃期挂 Haze 效果，
                // 避免对屏外页面做源捕获/模糊（Haze 2 下会触发 RenderThread 递归崩溃）
                hazeState = if (hazeActive) hazeState else null,
                buttonBackdrop = glassBackdrop,
                freezeKey = freezeKey,
                recordWhen = { hazeActive },
                isTransforming = settingsTransforming,
                titleAlpha = rememberSettingsTitleAlpha(scrollState, overscrollEffect),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .onGloballyPositioned { coords ->
                        // 顶栏实测高度 = 内容首屏内缩量（px → dp）
                        topBarHeight = with(density) { coords.size.height.toFloat().toDp() }
                    },
            )
        }
    }
}
