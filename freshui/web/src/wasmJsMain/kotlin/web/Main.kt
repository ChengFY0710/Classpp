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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.ComposeViewport
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalGlassStyle
import com.fangyi.freshui.theme.ThemeAccent
import com.fangyi.freshui.theme.freshColors
import kotlinx.browser.document
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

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
        // 画廊示例的浮层走不透明卡面回退（与未开启「更高级的玻璃材质」开关的宿主一致）
        CompositionLocalProvider(LocalGlassStyle provides false) {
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
 * 页面骨架：宽屏（≥ 1000dp）左侧固定侧栏 + 右侧滚动内容，窄屏顶栏 + 单列滚动。
 * 两种形态共用同一套滚动状态、分组坐标表与当前分组判定。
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
    val scrollPadPx = with(density) { 16.dp.roundToPx() }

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
        if (maxWidth >= 1000.dp) {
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
                        .width(1.dp)
                        .fillMaxHeight()
                        .background(MaterialTheme.freshColors.onSurfaceCard),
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
                                .widthIn(max = 800.dp)
                                .fillMaxWidth()
                                .padding(horizontal = 36.dp),
                            topSpacer = 32.dp,
                            bottomSpacer = 48.dp,
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState),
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
                )
                var contentTopInScroll by remember { mutableIntStateOf(0) }
                GalleryContent(
                    categories = categories,
                    offsets = offsets,
                    offsetBasePx = { contentTopInScroll },
                    modifier = Modifier
                        .fillMaxWidth()
                        .onGloballyPositioned { coordinates ->
                            if (coordinates.isAttached) {
                                contentTopInScroll = coordinates.positionInParent().y.roundToInt()
                            }
                        }
                        .padding(horizontal = 16.dp),
                    topSpacer = 18.dp,
                    bottomSpacer = 36.dp,
                    compact = true,
                )
            }
        }
    }
}

/**
 * 滚动内容本体：主视觉 + 六个分组（组头 + 复用 `freshui/src/debug` 的陈列内容）+ 页脚。
 * 每个分组外层记录自己在滚动内容里的纵坐标（[offsets]），供导航点击滚动定位与当前分组高亮。
 */
@Composable
private fun GalleryContent(
    categories: List<GalleryCategory>,
    offsets: MutableMap<String, Int>,
    offsetBasePx: () -> Int,
    topSpacer: Dp,
    bottomSpacer: Dp,
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    Column(modifier = modifier) {
        Spacer(Modifier.height(topSpacer))
        GalleryHero(compact = compact)
        categories.forEach { category ->
            Spacer(Modifier.height(if (compact) 34.dp else 44.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { coordinates ->
                        if (coordinates.isAttached) {
                            offsets[category.id] =
                                coordinates.positionInParent().y.roundToInt() + offsetBasePx()
                        }
                    },
            ) {
                CategoryHeader(category)
                Spacer(Modifier.height(16.dp))
                Column(verticalArrangement = Arrangement.spacedBy(CardSectionSpacing)) {
                    category.content()
                }
            }
        }
        Spacer(Modifier.height(if (compact) 32.dp else 44.dp))
        GalleryFooter()
        Spacer(Modifier.height(bottomSpacer))
    }
}
