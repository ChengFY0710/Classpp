package com.fangyi.freshui.web

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.BottomNavBar
import com.fangyi.freshui.component.GradientOverhang
import com.fangyi.freshui.component.NavBarTransitionHeadroom
import com.fangyi.freshui.component.NavReserve
import com.fangyi.freshui.component.NavTabItem
import com.fangyi.freshui.effect.TopBarBlurFadeDistance
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.topBarBlurOverhang
import com.fangyi.freshui.effect.topBarBlurProgress
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.SettingsSectionSpacing
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.kyant.shapes.RoundedRectangle
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource

/** 顶栏高度（同应用 `CenterAlignedTopAppBar` 64dp）。 */
internal val GalleryTopBarHeight = 64.dp

/** 顶栏与内容首项的间距（同应用设置页 `TopBarContentGap` 18dp）：滚动超过它内容才进入顶栏下方。 */
internal val GalleryTopBarContentGap = 18.dp

/** 品牌标记：主题色圆角方块 + 白色 Compose 图标，尺寸随调用处变化。 */
@Composable
internal fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedRectangle(size * 0.28f))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = FreshIcons.Compose,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.54f),
        )
    }
}

/**
 * 页面骨架（同应用设置页：内容铺满并滚到顶栏下方 + 顶栏叠在其上）：
 * - 内容滚动列挂 `hazeSource(hazeState)`（底色画进源内侧），既是顶栏渐进模糊的采样源，
 *   也是紧凑屏底栏材质的采样源；内容首项从「顶栏高度 + [GalleryTopBarContentGap]」开始；
 * - 内容视口铺满整页、直接滚到紧凑屏底栏胶囊下方（同 App 页面世界）：底栏渐变遮罩与材质
 *   直接压在内容之上，不做底部内缩裁剪；[bottomInset] 只加在滚动内容的尾部余量上，
 *   让末项能滚出底栏区域；
 * - 顶栏叠在内容之上，不在采样节点内（材质不会照见自己）。
 */
@Composable
internal fun GalleryPageScaffold(
    title: String,
    scrollState: ScrollState,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    bottomInset: Dp = 0.dp,
    onBack: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier)
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(scrollState)
                .padding(horizontal = PageHorizontalSpacing)
                .padding(top = GalleryTopBarHeight + GalleryTopBarContentGap, bottom = bottomInset + 24.dp),
            verticalArrangement = Arrangement.spacedBy(SettingsSectionSpacing),
            content = content,
        )
        GalleryTopBar(
            title = title,
            scrollState = scrollState,
            hazeState = hazeState,
            onBack = onBack,
            modifier = Modifier.align(Alignment.TopStart),
        )
    }
}

/**
 * 顶部应用栏（同应用 `SettingsTopBar`）：居中标题（`topBarTitle`）+ 详情页左侧玻璃返回圆钮，
 * 内容滚入顶栏下方时做**渐进模糊**——静止在顶部不挂 Haze（零开销、整条顶栏透明，背后就是
 * 页面底色），进度按 [topBarBlurProgress]（[TopBarBlurFadeDistance] 渐显距离）经
 * `hazeTopBarStyle(opacity)` 驱动；只画模糊、不叠任何实色或渐变遮罩，不受材质模式门控；
 * 模糊绘制层向下多画 [topBarBlurOverhang]（不占布局）。[hazeState] 为 null 时退化为同色底。
 */
@Composable
internal fun GalleryTopBar(
    title: String,
    scrollState: ScrollState,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    onBack: (() -> Unit)? = null,
) {
    val density = LocalDensity.current
    val gapPx = with(density) { GalleryTopBarContentGap.toPx() }
    val fadePx = with(density) { TopBarBlurFadeDistance.toPx() }
    // 进度在绘制期由 Style 内的 State 读取；跨过 0 才重组一次（决定挂不挂 hazeBlur）
    val blurProgress = remember(scrollState, gapPx, fadePx) {
        derivedStateOf { topBarBlurProgress(scrollState.value - gapPx, fadePx) }
    }
    val hazeActive by remember(blurProgress) {
        derivedStateOf { blurProgress.value > 0f }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(GalleryTopBarHeight),
    ) {
        // 背景层：纯渐变模糊（不叠同色实底遮罩）；无采样源时维持同色不透明底
        Box(
            modifier = Modifier
                .matchParentSize()
                .then(if (hazeState != null) Modifier.topBarBlurOverhang() else Modifier)
                .then(
                    if (hazeState != null) {
                        if (hazeActive) {
                            Modifier.hazeBlur(
                                input = hazeSources(hazeState),
                                style = hazeTopBarStyle(opacity = blurProgress),
                                performanceMode = HazePerformanceMode.Balanced,
                            )
                        } else {
                            Modifier
                        }
                    } else {
                        Modifier.background(MaterialTheme.colorScheme.background)
                    },
                ),
        )
        Text(
            text = title,
            style = MaterialTheme.freshTextStyles.topBarTitle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.Center)
                .padding(horizontal = 72.dp),
        )
        if (onBack != null) {
            GalleryTopCircleButton(
                icon = FreshIcons.ArrowLeft,
                contentDescription = tr("返回", "Back"),
                hazeState = hazeState,
                onClick = onBack,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp),
            )
        }
    }
}

/**
 * 顶栏圆钮（返回）：照应用设置页 `SettingsTopCircleButton` 复刻——47dp 圆、23dp 图标、
 * 45dp 黑色 20% 柔影、Q 弹按压 + 液态拖拽形变与指尖光斑；[hazeState] 非空时按有效材质出底
 * （普通 = 实心回退，磨砂 / 玻璃 = 材质底材；边光仅磨砂 / 玻璃绘制）。
 */
@Composable
private fun GalleryTopCircleButton(
    icon: ImageVector,
    contentDescription: String,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val press = remember { MutableInteractionSource() }
    val liquid = rememberLiquidGlassState()
    Box(
        modifier = modifier
            .size(47.dp)
            .liquidGlassLayer(liquid)
            .glassPressFeedback(
                interactionSource = press,
                shape = CircleShape,
                liquid = liquid,
                liquidDeform = true,
            )
            .graphicsLayerShadow()
            .glassSurface(
                state = hazeState,
                containerColor = MaterialTheme.colorScheme.surface,
                shape = PillShape,
                lightOrigin = { liquid.light },
                spotStrength = { liquid.pressProgress },
                spotSpread = { liquid.spotSpread },
            )
            .clickable(
                interactionSource = press,
                indication = null,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(23.dp),
        )
    }
}

/** 圆钮柔影图层（形状裁剪 + 45dp 阴影 + 黑色 20% 投影色）。 */
private fun Modifier.graphicsLayerShadow(): Modifier =
    graphicsLayer {
        shape = CircleShape
        clip = true
        shadowElevation = 45.dp.toPx()
        spotShadowColor = Color.Black.copy(alpha = 0.2f)
    }

/**
 * 宽屏左侧导航栏（对应 miuix 示例的 `PersistentNavigationRail`）：96dp 宽、surface 底，
 * 顶部品牌标记，下方五个页签（图标 + 标签竖排）；选中项主题色浅底胶囊 + 主色图文。
 * 宽屏常驻（详情页也显示），点击清空详情栈回到所选页签。
 */
@Composable
internal fun GalleryRail(
    tabs: List<GalleryTab>,
    selectedTab: GalleryTab,
    onSelect: (GalleryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .width(96.dp)
            .fillMaxHeight()
            .background(MaterialTheme.colorScheme.surface)
            .padding(top = 20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        BrandMark(40.dp)
        Spacer(Modifier.height(24.dp))
        Column(
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            tabs.forEach { tab ->
                RailItem(
                    tab = tab,
                    selected = tab == selectedTab,
                    onClick = { onSelect(tab) },
                )
            }
        }
    }
}

@Composable
private fun RailItem(
    tab: GalleryTab,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val contentColor = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    val iconTint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.freshColors.secondaryText
    Column(
        modifier = Modifier
            .width(72.dp)
            .clip(RowShape)
            .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .pressClickable(shape = RowShape, scale = 1.02f, onClick = onClick)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = tab.icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = tr(tab.titleZh, tab.titleEn),
            style = FreshTextTokens.tagText,
            color = contentColor,
            maxLines = 1,
        )
    }
}

/**
 * 紧凑屏底部导航：FreshUI 自带悬浮胶囊底栏，五个页签均分。
 * [hazeState] 非空时按当前材质渲染（普通 / 磨砂 / 玻璃），null = 实心底回退；
 * 采样源由页面内容列挂 hazeSource（见 [GalleryPageScaffold]）。
 */
@Composable
internal fun GalleryBottomBar(
    selectedTab: GalleryTab,
    onSelect: (GalleryTab) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val tabs = GalleryTab.entries.map { tab ->
        NavTabItem(
            icon = tab.icon,
            label = tr(tab.titleZh, tab.titleEn),
        )
    }
    BottomNavBar(
        tabs = tabs,
        selectedIndex = selectedTab.ordinal,
        onTabSelected = { index -> onSelect(GalleryTab.entries[index]) },
        modifier = modifier,
        hazeState = hazeState,
    )
}

/**
 * 紧凑屏底部导航组合（同应用页面世界里的底栏接法）：底部渐变遮罩 + [BottomNavBar]，
 * 胶囊顶部留 [NavBarTransitionHeadroom]（按压放大与投影不被转场层裁切）。
 */
@Composable
internal fun GalleryBottomChrome(
    selectedTab: GalleryTab,
    onSelect: (GalleryTab) -> Unit,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxWidth()) {
        GalleryBottomScrim(modifier = Modifier.align(Alignment.BottomCenter))
        GalleryBottomBar(
            selectedTab = selectedTab,
            onSelect = onSelect,
            hazeState = hazeState,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(top = NavBarTransitionHeadroom),
        )
    }
}

/** 底部渐变遮罩：盖住滚进胶囊区域的页面内容（几何与 `BottomNavBar` 同源，同应用 `BottomFadeScrim`）。 */
@Composable
internal fun GalleryBottomScrim(modifier: Modifier = Modifier) {
    val height = LocalNavigationBarHeight.current + NavReserve + GradientOverhang
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .background(
                Brush.verticalGradient(
                    listOf(Color.Transparent, MaterialTheme.colorScheme.background),
                ),
            ),
    )
}
