package com.fangyi.freshui.web

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import androidx.compose.ui.zIndex
import com.fangyi.freshui.component.NavReserve
import com.fangyi.freshui.motion.CrossPages
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PageOverlayTransition
import com.fangyi.freshui.motion.rememberPageOverlayTransitionState
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalMaterialMode
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.ThemeAccent
import com.fangyi.freshui.theme.currentMaterialMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.browser.document
import kotlinx.coroutines.delay

/** 画廊内容列最大宽度：贴近 App 手机页宽（402dp 设计稿 + 页边距），桌面端两侧留白居中。 */
private val GalleryContentMaxWidth = 430.dp

/** 宽屏断点：左侧导航栏（96dp）+ 手机宽内容列能完整容纳的最小窗口宽度（同 miuix 示例的 rail 断点）。 */
private val WideLayoutBreakpoint = 800.dp

/**
 * 浏览器入口：把 Compose 画布挂到 body，首帧画完后撤掉 index.html 的加载占位。
 *
 * 默认字体 MiSans（Regular / Medium / Semibold 子集）随站点资源自托管在 `resources/fonts/misans/`，
 * 中文缺字仍走同源 Noto Sans SC 回退分片（`fontFallbackUrl = "fonts/"`，生成脚本见
 * `tools/fetch_fallback_fonts.py` 与 `tools/gen_misans_fonts.py`）。
 */
@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    // 画布挂到独立的 #freshui-app（ComposeViewport 会清空自己的挂载点，不能挂在 body 上，
    // 否则 index.html 的加载占位会被一并清掉，首帧与字体到达前露出空白画布）
    val container = document.getElementById("freshui-app") ?: document.body!!
    ComposeViewport(
        viewportContainer = container,
        configure = {
            fontFallbackUrl = "fonts/"
        },
    ) {
        GalleryApp()
    }
}

/**
 * 展示画廊根组件：先在首帧前取回 MiSans 字体字节（FreshUI 的 FreshSans 显式指向它），
 * 再持有主题模式、主题色与三态材质三个页面级状态，交给 [FreshTheme] 与
 * [LocalMaterialMode] 驱动全部 FreshUI 组件。
 * 语言状态在 [WebResources] 里（中英切换会让页面与库内 `stringResource` 文案一起重组）。
 */
@Composable
fun GalleryApp() {
    var themeMode by remember { mutableStateOf(GalleryThemeMode.Light) }
    var accent by remember { mutableStateOf<AccentSpec>(AccentSpec.Preset(ThemeAccent.Blue)) }
    // 三态材质（普通 / 磨砂 / 玻璃）：默认磨砂，与宿主 App 默认一致；主题页可切换
    var materialMode by remember { mutableStateOf(MaterialMode.Frosted) }
    var fontsReady by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        // 首帧绘制文字前必须取回 MiSans 子集：FreshSans 的 LoadedFont 在首次解析时同步读取
        runCatching { GalleryFont.preload() }
        fontsReady = true
        // 等首帧（含首屏滚动归位）落定后再撤加载占位
        repeat(3) { withFrameNanos { } }
        delay(250)
        document.getElementById("freshui-loading")?.remove()
    }
    if (!fontsReady) return
    val darkTheme = when (themeMode) {
        GalleryThemeMode.System -> isSystemInDarkTheme()
        GalleryThemeMode.Light -> false
        GalleryThemeMode.Dark -> true
    }
    FreshTheme(darkTheme = darkTheme, accent = accent) {
        CompositionLocalProvider(LocalMaterialMode provides materialMode) {
            GalleryScaffold(
                darkTheme = darkTheme,
                themeMode = themeMode,
                onThemeModeChange = { themeMode = it },
                accent = accent,
                onAccentChange = { accent = it },
                materialMode = materialMode,
                onMaterialModeChange = { materialMode = it },
            )
        }
    }
}

/**
 * 页面骨架（库一贯做法，同 App 的页面世界 + 设置页覆盖层）：
 * - 页签切换走 [CrossPages]（层级交叉：旧页原位沉退、新页延迟后浮入，[Motion.PageJumpCross]）；
 * - 分组详情走 [PageOverlayTransition]（覆盖页右缘滑入 + 底层视差让位 + 压暗遮罩 + 左缘圆角），
 *   覆盖层盖住底栏，底栏留在下层页面世界里不卸载；
 * - 宽屏（≥ 800dp）：左侧常驻 [GalleryRail] + 居中的手机宽内容列；
 * - 紧凑屏：底部 [GalleryBottomChrome]（渐变遮罩 + `BottomNavBar` 五胶囊，材质随全局设置）；
 * - 页面内容列作为采样源（`hazeSource`）：顶栏渐进模糊（不受材质模式门控）与底栏材质共用。
 */
@Composable
private fun GalleryScaffold(
    darkTheme: Boolean,
    themeMode: GalleryThemeMode,
    onThemeModeChange: (GalleryThemeMode) -> Unit,
    accent: AccentSpec,
    onAccentChange: (AccentSpec) -> Unit,
    materialMode: MaterialMode,
    onMaterialModeChange: (MaterialMode) -> Unit,
) {
    val groups = remember { galleryGroups() }
    var selectedTab by remember { mutableStateOf(GalleryTab.Home) }
    val detailStack = remember { mutableStateListOf<String>() }
    // 每个页签各自持有滚动位：切页签返回后停在原位置（CrossPages 的状态保活 + 外部滚动位）
    val tabScrollStates = remember { GalleryTab.entries.associateWith { ScrollState(0) } }
    val currentGroup = detailStack.lastOrNull()?.let { id -> groups.firstOrNull { it.id == id } }
    // 覆盖层退场动画期间仍要渲染内容：记住最近一次打开的分组
    var lastGroup by remember { mutableStateOf<GalleryGroup?>(null) }
    if (currentGroup != null) lastGroup = currentGroup
    // 页面采样源：顶栏渐进模糊始终可用（不受材质模式门控），底栏材质按有效材质门控
    val pageHazeState = rememberHazeState()
    val useMaterial = currentMaterialMode() != MaterialMode.Plain
    val overlayState = rememberPageOverlayTransitionState()
    val selectTab: (GalleryTab) -> Unit = { tab ->
        detailStack.clear()
        selectedTab = tab
    }
    val openGroup: (GalleryGroup) -> Unit = { group -> detailStack.add(group.id) }
    val popDetail: () -> Unit = { detailStack.removeLastOrNull() }

    // 陈列里的底部输入卡（BottomTextFieldCard）等组件在首次组合时会主动请求焦点，
    // Compose 会把获得焦点的节点滚进视口——浏览器端外层滚动容器因此被带离顶部。
    // 等首轮聚焦与滚动动画落定后把各页签滚动位归位到顶部（只做一次）。
    LaunchedEffect(Unit) {
        repeat(4) { withFrameNanos { } }
        tabScrollStates.values.forEach { it.scrollTo(0) }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val wide = maxWidth >= WideLayoutBreakpoint
        PageOverlayTransition(
            visible = currentGroup != null,
            state = overlayState,
            modifier = Modifier.fillMaxSize(),
            behind = {
                if (wide) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        GalleryRail(
                            tabs = GalleryTab.entries,
                            selectedTab = selectedTab,
                            onSelect = selectTab,
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight(),
                            contentAlignment = Alignment.TopCenter,
                        ) {
                            GalleryTabHost(
                                selectedTab = selectedTab,
                                tabScrollStates = tabScrollStates,
                                darkTheme = darkTheme,
                                themeMode = themeMode,
                                onThemeModeChange = onThemeModeChange,
                                accent = accent,
                                onAccentChange = onAccentChange,
                                materialMode = materialMode,
                                onMaterialModeChange = onMaterialModeChange,
                                pageHazeState = pageHazeState,
                                bottomInset = 0.dp,
                                onOpenGroup = openGroup,
                                modifier = Modifier
                                    .widthIn(max = GalleryContentMaxWidth)
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        // 页面内容视口铺满整屏、直接滚到底栏胶囊下方（同 App 页面世界）：
                        // 不在宿主上做底部内缩，底部余量由各页滚动列尾部（bottomInset）承担
                        GalleryTabHost(
                            selectedTab = selectedTab,
                            tabScrollStates = tabScrollStates,
                            darkTheme = darkTheme,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            accent = accent,
                            onAccentChange = onAccentChange,
                            materialMode = materialMode,
                            onMaterialModeChange = onMaterialModeChange,
                            pageHazeState = pageHazeState,
                            bottomInset = NavReserve,
                            onOpenGroup = openGroup,
                            modifier = Modifier
                                .widthIn(max = GalleryContentMaxWidth)
                                .fillMaxWidth()
                                .fillMaxHeight(),
                        )
                        // 底栏压在页面之上（zIndex 最大）：详情覆盖层滑入时连它一起盖住
                        GalleryBottomChrome(
                            selectedTab = selectedTab,
                            onSelect = selectTab,
                            hazeState = if (useMaterial) pageHazeState else null,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .zIndex(Float.MAX_VALUE),
                        )
                    }
                }
            },
            overlay = {
                val group = lastGroup
                if (group != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        key(group.id) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = GalleryContentMaxWidth)
                                    .fillMaxWidth()
                                    .fillMaxHeight(),
                            ) {
                                GroupDetailPage(
                                    group = group,
                                    hazeState = pageHazeState,
                                    onBack = popDetail,
                                )
                            }
                        }
                    }
                }
            },
        )
    }
}

/** 页签页面宿主：库一贯的层级交叉切页（[CrossPages] + [Motion.PageJumpCross]）。 */
@Composable
private fun GalleryTabHost(
    selectedTab: GalleryTab,
    tabScrollStates: Map<GalleryTab, ScrollState>,
    darkTheme: Boolean,
    themeMode: GalleryThemeMode,
    onThemeModeChange: (GalleryThemeMode) -> Unit,
    accent: AccentSpec,
    onAccentChange: (AccentSpec) -> Unit,
    materialMode: MaterialMode,
    onMaterialModeChange: (MaterialMode) -> Unit,
    pageHazeState: HazeState,
    bottomInset: Dp,
    onOpenGroup: (GalleryGroup) -> Unit,
    modifier: Modifier = Modifier,
) {
    CrossPages(
        selectedKey = selectedTab,
        spec = Motion.PageJumpCross,
        modifier = modifier,
    ) { tab ->
        when (tab) {
            GalleryTab.Home -> HomePage(
                scrollState = tabScrollStates.getValue(GalleryTab.Home),
                hazeState = pageHazeState,
                bottomInset = bottomInset,
                onOpenGroup = onOpenGroup,
            )
            GalleryTab.Icons -> IconPage(
                scrollState = tabScrollStates.getValue(GalleryTab.Icons),
                hazeState = pageHazeState,
                bottomInset = bottomInset,
            )
            GalleryTab.Theme -> ThemePage(
                darkTheme = darkTheme,
                themeMode = themeMode,
                onThemeModeChange = onThemeModeChange,
                accent = accent,
                onAccentChange = onAccentChange,
                materialMode = materialMode,
                onMaterialModeChange = onMaterialModeChange,
                scrollState = tabScrollStates.getValue(GalleryTab.Theme),
                hazeState = pageHazeState,
                bottomInset = bottomInset,
            )
            GalleryTab.Typography -> TextStylePage(
                scrollState = tabScrollStates.getValue(GalleryTab.Typography),
                hazeState = pageHazeState,
                bottomInset = bottomInset,
            )
            GalleryTab.Settings -> SettingsPage(
                scrollState = tabScrollStates.getValue(GalleryTab.Settings),
                hazeState = pageHazeState,
                bottomInset = bottomInset,
            )
        }
    }
}
