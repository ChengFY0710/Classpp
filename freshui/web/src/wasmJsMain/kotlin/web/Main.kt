package com.fangyi.freshui.web

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalMaterialMode
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.SettingsSectionSpacing
import com.fangyi.freshui.theme.ThemeAccent
import kotlinx.browser.document
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** 画廊内容列最大宽度：贴近 App 手机页宽（402dp 设计稿 + 页边距），桌面端两侧留白居中。 */
private val GalleryContentMaxWidth = 430.dp

/** 宽屏断点：侧栏（284dp）+ 手机宽内容列（430dp）能完整容纳的最小窗口宽度。 */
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
 * 再持有深浅主题与主题色两个页面级状态，交给 [FreshTheme] 驱动全部 FreshUI 组件。
 * 语言状态在 [WebResources] 里（中英切换会让页面与库内 `stringResource` 文案一起重组）。
 */
@Composable
fun GalleryApp() {
    var darkTheme by remember { mutableStateOf(false) }
    var accent by remember { mutableStateOf<AccentSpec>(AccentSpec.Preset(ThemeAccent.Blue)) }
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
    FreshTheme(darkTheme = darkTheme, accent = accent) {
        // 画廊示例统一走普通材质（不透明卡面回退，不挂 Haze 效果）
        CompositionLocalProvider(LocalMaterialMode provides MaterialMode.Plain) {
            GalleryScaffold(
                darkTheme = darkTheme,
                accent = accent,
                onDarkThemeChange = { darkTheme = it },
                onAccentChange = { accent = it },
            )
        }
    }
}

/**
 * 页面骨架：宽屏（≥ 800dp）左侧固定侧栏 + 右侧居中的手机宽内容列，窄屏顶栏 + 单列滚动。
 * 侧栏与页面同底色，两种形态共用同一套滚动状态、分组坐标表与当前分组判定。
 */
@Composable
private fun GalleryScaffold(
    darkTheme: Boolean,
    accent: AccentSpec,
    onDarkThemeChange: (Boolean) -> Unit,
    onAccentChange: (AccentSpec) -> Unit,
) {
    val categories = remember { galleryCategories() }
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    val offsets = remember { mutableStateMapOf<String, Int>() }
    val density = LocalDensity.current
    val probeOffsetPx = with(density) { 140.dp.roundToPx() }
    val scrollPadPx = with(density) { PageHorizontalSpacing.roundToPx() }

    val activeId by remember(categories) {
        derivedStateOf {
            val threshold = scrollState.value + probeOffsetPx
            categories.lastOrNull { (offsets[it.id] ?: Int.MAX_VALUE) <= threshold }?.id
                ?: categories.first().id
        }
    }
    val scrollToCategory: (String) -> Unit = { id ->
        val target = ((offsets[id] ?: 0) - scrollPadPx).coerceAtLeast(0)
        scope.launch { scrollState.animateScrollTo(target) }
    }
    val scrollToTop: () -> Unit = {
        scope.launch { scrollState.animateScrollTo(0) }
    }

    // 陈列里的底部输入卡（BottomTextFieldCard）等组件在首次组合时会主动请求焦点，
    // Compose 会把获得焦点的节点滚进视口——浏览器端外层滚动容器因此被带离顶部。
    // 等首轮聚焦与滚动动画落定后把页面归位到顶部（只做一次）。
    LaunchedEffect(scrollState) {
        repeat(4) { withFrameNanos { } }
        scrollState.scrollTo(0)
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        if (maxWidth >= WideLayoutBreakpoint) {
            Row(modifier = Modifier.fillMaxSize()) {
                GallerySidebar(
                    categories = categories,
                    activeId = activeId,
                    darkTheme = darkTheme,
                    accent = accent,
                    onDarkThemeChange = onDarkThemeChange,
                    onAccentChange = onAccentChange,
                    onSelectCategory = scrollToCategory,
                    onScrollTop = scrollToTop,
                    modifier = Modifier
                        .width(284.dp)
                        .fillMaxHeight(),
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(scrollState),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        GalleryContent(
                            categories = categories,
                            offsets = offsets,
                            offsetBasePx = { 0 },
                            modifier = Modifier
                                .widthIn(max = GalleryContentMaxWidth)
                                .fillMaxWidth()
                                .padding(horizontal = PageHorizontalSpacing),
                            compact = false,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                MobileHeader(
                    categories = categories,
                    activeId = activeId,
                    darkTheme = darkTheme,
                    accent = accent,
                    onDarkThemeChange = onDarkThemeChange,
                    onAccentChange = onAccentChange,
                    onSelectCategory = scrollToCategory,
                    onScrollTop = scrollToTop,
                    modifier = Modifier
                        .widthIn(max = GalleryContentMaxWidth)
                        .fillMaxWidth(),
                )
                var contentTopInScroll by remember { mutableIntStateOf(0) }
                GalleryContent(
                    categories = categories,
                    offsets = offsets,
                    offsetBasePx = { contentTopInScroll },
                    modifier = Modifier
                        .widthIn(max = GalleryContentMaxWidth)
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates ->
                            if (coordinates.isAttached) {
                                contentTopInScroll = coordinates.positionInParent().y.roundToInt()
                            }
                        }
                        .padding(horizontal = PageHorizontalSpacing),
                    compact = true,
                )
            }
        }
    }
}

/**
 * 滚动内容本体：品牌标题（窄屏省略，顶栏已有品牌）+ 六个分组（组头 + 复用 `freshui/src/debug`
 * 的陈列内容）+ 页脚。每个分组外层记录自己在滚动内容里的纵坐标（[offsets]），供导航点击
 * 滚动定位与当前分组高亮；分组内节奏走 `SettingsSectionSpacing`（18dp，同 App 组间）。
 */
@Composable
private fun GalleryContent(
    categories: List<GalleryCategory>,
    offsets: MutableMap<String, Int>,
    offsetBasePx: () -> Int,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(modifier = modifier) {
        if (!compact) {
            Spacer(Modifier.height(SettingsSectionSpacing))
            GalleryHero()
        }
        categories.forEach { category ->
            Spacer(
                Modifier.height(
                    if (compact && category === categories.first()) {
                        SettingsSectionSpacing
                    } else {
                        GalleryCategorySpacing
                    },
                ),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        if (coordinates.isAttached) {
                            offsets[category.id] =
                                coordinates.positionInParent().y.roundToInt() + offsetBasePx()
                        }
                    },
                verticalArrangement = Arrangement.spacedBy(SettingsSectionSpacing),
            ) {
                CategoryHeader(category)
                category.content()
            }
        }
        Spacer(Modifier.height(GalleryCategorySpacing))
        GalleryFooter()
        Spacer(Modifier.height(GalleryCategorySpacing))
    }
}
