package com.fangyi.classpp.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.effect.TopBarBlurFadeDistance
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.topBarBlurOverhang
import com.fangyi.freshui.effect.topBarBlurProgress
import com.fangyi.freshui.motion.FreezeFrame
import com.fangyi.freshui.motion.OffsetOverscrollEffect
import com.fangyi.freshui.motion.blurRevealLayer
import com.fangyi.freshui.motion.transitionFreeze
import com.fangyi.classpp.ui.schedule.totalWeeks
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalStatusBarInsets
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.effect.glassSurface
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * 设置页组件：顶栏 [SettingsTopBar] 与学期设置卡 [TermDatesCard]。
 * 通用卡片已收敛到 components 的新版 SettingsCard（导航/开关/选择/自定义四种行型），
 * 旧版 SettingsCard / SettingRow 已随节次卡迁移删除。
 *
 * 配色约定：页面底 `colorScheme.background`、卡底 `Surface`、强调 `colorScheme.primary`、
 * 次级文字 `freshColors.secondaryText`。
 */

/**
 * 标题渐显窗口：内容有效位移（滚动 − 过滚动原始偏移）到 100dp 开始出现，150dp 完全
 * 显现；回滚时对称消失。只用于标题的透明度 + 模糊进度，不参与布局（顶栏高度与内容内缩不变）。
 */
private val TitleFadeStart = 100.dp
private val TitleFadeEnd = 150.dp

/**
 * 顶栏标题随内容位移的透明度（纯函数，供单测）：[scrollPx] 在 [startPx] 之前全隐，
 * 在 [endPx] 及之后全显，两者之间用 Hermite smoothstep 过渡。[scrollPx] 由宿主编成
 * 「滚动值 − 过滚动原始偏移」：内容不足一屏时滚动值恒 0，但橡皮筋仍会累积向上拖动的
 * 原始偏移，等效于多滚了这么多。
 *
 * 过滚动取原始拖动量而不是阻尼后的视觉平移：橡皮筋阻尼会把 100dp 的拖动压成几十 dp
 * 的视觉位移，直接拿视觉位移做阈值会让标题在正常手势下几乎不出现。
 *
 * Hermite smoothstep（边界导数为 0），与日程页顶栏淡入同一形态，避免起止处出现
 * 透明度折角；[endPx] ≤ [startPx] 时退化为阶跃。
 */
internal fun settingsTitleAlpha(
    scrollPx: Float,
    startPx: Float,
    endPx: Float,
): Float {
    if (endPx <= startPx) return if (scrollPx < startPx) 0f else 1f
    val t = ((scrollPx - startPx) / (endPx - startPx)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * [SettingsTopBar] 标题的渐显计算：读取宿主的 [scrollState] 与页面自有的
 * [overscrollEffect]（可滚页面的边缘橡皮筋、内容不足一屏时的整页橡皮筋），返回只在
 * 绘制期求值的 lambda（`graphicsLayer` 里调用），滚动/过滚动过程零重组。
 *
 * 有效位移 = `scrollState.value − currentOffset.y`：向上过滚动（负偏移）计入，向下
 * 过滚动（正偏移）抵消；到 100dp 开始出现，150dp 完全显现，回滚对称消失。可滚页面
 * 滚到边缘后继续拖动时也会计入，因此短滚动范围可在底部过滚动里补足到完全显现；
 * 内容一屏装得下且未过滚动时标题保持隐藏。
 */
@Composable
internal fun rememberSettingsTitleAlpha(
    scrollState: ScrollState,
    overscrollEffect: OffsetOverscrollEffect? = null,
): () -> Float {
    val density = LocalDensity.current
    val startPx = with(density) { TitleFadeStart.toPx() }
    val endPx = with(density) { TitleFadeEnd.toPx() }
    return remember(scrollState, overscrollEffect, startPx, endPx) {
        {
            // 原始拖动量与滚动同口径（1:1 累计），阻尼只影响渲染位移
            val overscrollPx = overscrollEffect?.currentOffset?.y ?: 0f
            settingsTitleAlpha(
                scrollPx = scrollState.value - overscrollPx,
                startPx = startPx,
                endPx = endPx,
            )
        }
    }
}

/**
 * 设置页顶栏渐进模糊的滚动进度（0..1，绘制期读取、滚动零重组）：
 * 有效位移 = `scrollState.value − overscrollEffect.currentOffset.y`（与标题渐显同口径），
 * 再扣掉内容首项距顶栏底缘的空隙 [TopBarContentGap]——滚动还落在空隙里时顶栏背后
 * 还没有内容，进度保持 0（不挂 Haze）；内容进入顶栏底缘后按 [TopBarBlurFadeDistance]
 * 渐显到 1，回滚对称淡出。返回的 State 实例稳定（Style 只按身份比较，不逐帧重建）。
 */
@Composable
internal fun rememberSettingsTopBarBlurProgress(
    scrollState: ScrollState,
    overscrollEffect: OffsetOverscrollEffect? = null,
): State<Float> {
    val density = LocalDensity.current
    val gapPx = with(density) { TopBarContentGap.toPx() }
    val fadePx = with(density) { TopBarBlurFadeDistance.toPx() }
    return remember(scrollState, overscrollEffect, gapPx, fadePx) {
        derivedStateOf {
            val overscrollPx = overscrollEffect?.currentOffset?.y ?: 0f
            topBarBlurProgress(scrollState.value - overscrollPx - gapPx, fadePx)
        }
    }
}

/**
 * 设置页顶栏：左侧圆形返回按钮 + 居中加粗标题。
 *
 * 返回按钮叠放在 TopAppBar 之上、不进 navigationIcon 槽位：
 * [hazeState] 非空且内容已滚入顶栏下方（[blurProgress] > 0）时对顶栏背后的滚动内容做
 * 背景模糊——顶部最强、向下渐弱（渐变模糊），与 ScheduleHeader 同一套 Haze 规格。
 * 模糊路径**不叠同色实底遮罩**：静止在顶部（进度 0）时不挂 Haze、整条顶栏透明
 * （背后就是页面底色，观感与实底一致），内容滚入后只由模糊层随进度渐显收边；
 * [hazeState] 为 null（如 @Preview / 不挂顶栏模糊的网页页）时维持同色不透明底。
 *
 * 玻璃返回按钮（[buttonHazeState] 非空且玻璃材质开启）改 Haze Glass 底 + Q弹按压放大
 * （pressScale：采样内容裁进圆形，表面叠原 surface 染色——白玻璃；软弹簧果冻过冲按压）；
 * 默认与顶栏磨砂同一采样源（页面滚动内容），按钮在顶栏层、不在采样节点内，玻璃不会
 * 照见自己。null（默认，如 @Preview / 无采样源）维持原实心底 + pressFeedback。
 *
 * 冻结（[freezeKey] 非空时启用）：只把**背景层**（Haze 模糊 / 无采样源时的同色底）包进
 * [transitionFreeze]，标题与玻璃返回按钮不入冻结层——玻璃采样必须保持实时。设置页
 * 覆盖层转场时整帧重放就位帧，避免 Haze 在移动页面上逐帧重采样；[recordWhen] 由宿主
 * 用「覆盖层活跃或启动预热帧」门控，隐藏态不录制（Haze 已卸载，录到的是无模糊平底色）。
 *
 * 标题渐显（可选）：[titleAlpha] 默认恒 1（预览、设置根页与独立调用）；各子页经
 * [rememberSettingsTitleAlpha] 传入随滚动渐显的 lambda——内容进入顶栏下方后按
 * 100dp→150dp 有效位移在绘制期淡入、回滚对称淡出（过滚动计入有效位移）。出现 / 消失
 * 直接复用 :freshui 的模糊浮现图层（[blurRevealLayer] 显式进度形态，只取透明度 + 模糊
 * 一档）：渐显是「从满糊聚焦」，渐隐是「散回满糊」，与课表顶栏「回到本周」同一套观感。
 * 进度在 `graphicsLayer` 里求值，滚动过程零重组；标题始终占位，顶栏高度与内容内缩不随
 * 之变化。视觉上隐藏时仍保留语义，TalkBack 可播报页面身份。API 31 以下没有 RenderEffect，
 * 库内自动退化为纯透明度（时长与布局不变）。
 *
 * [trailingAction] 非空时在右上角画一颗与返回钮同规格的圆钮（尺寸 / 投影 / 按压反馈
 * 完全共用 [SettingsTopCircleButton]，仅底色与图标由 [SettingsTopBarAction] 指定；
 * 禁用时整颗淡到 40% 且不响应点击）。设置页自身不传，教务网页识别等全屏页用它承载
 * 确认 / 停止动作。
 */

/**
 * 设置页顶栏「已实测出高度」信号（预 warm 就绪用）：[SettingsTopBar] 每次完成有尺寸的
 * 布局时向本 State 回报；宿主在子页首次打开预 warm 时清零并等待「信号 + 帧余量」，
 * 替代固定帧数——低端机上量高/初始化慢于两帧时，不会再把 key 与打开态不一致的帧
 * 录进冻结层。只在设置页内部接线；不提供（预览/独立调用）时顶栏零额外开销。
 */
internal val LocalSettingsTopBarMeasured = compositionLocalOf<MutableState<Boolean>?> { null }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SettingsTopBar(
    title: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    trailingAction: SettingsTopBarAction? = null,
    titleAlpha: () -> Float = { 1f },
    hazeState: HazeState? = null,
    // 顶栏渐进模糊进度（0..1）：内容滚入顶栏下方才渐显；null / 0 时不挂 hazeBlur
    // （各屏传 rememberSettingsTopBarBlurProgress，静态无滚动的加载页不传）
    blurProgress: State<Float>? = null,
    // 玻璃圆钮的采样状态：默认与顶栏磨砂同源（设置各屏正文列就是采样源）；
    // WebView 一类「只录底色」的页面单独传自己的采样状态，避免顺带开顶栏磨砂
    buttonHazeState: HazeState? = hazeState,
    freezeKey: (() -> Any?)? = null,
    recordWhen: () -> Boolean = { true },
    isTransforming: () -> Boolean = { false },
) {
    // 冻结资源：顶栏常驻组合（设置页各屏都是覆盖层内容），实例随之常驻
    val freezeLayer = rememberGraphicsLayer()
    val freezeFrame = remember { FreezeFrame() }
    // 顶栏渐进模糊：内容滚入顶栏下方（blurProgress > 0）才挂 hazeBlur，静止在顶部
    // 不产生模糊开销；跨过 0 才重组一次，进度变化由 Style 内的 State 读取、逐帧不重组
    val hazeActive by remember(blurProgress) {
        derivedStateOf { (blurProgress?.value ?: 0f) > 0f }
    }
    // 预 warm 就绪信号：宿主在子页首次打开时清零等待，本顶栏完成有尺寸的布局即置真
    //（只在布局变化时回调，不逐帧写；写同值不触发失效）
    val measured = LocalSettingsTopBarMeasured.current
    // 外层只承载尺寸与调用方 modifier（align/高度回报）：背景拆成 matchParentSize 的
    // 独立兄弟节点，冻结层才能只包住背景+模糊，不包标题与玻璃按钮
    Box(
        modifier = modifier
            .fillMaxWidth()
            .onGloballyPositioned { coords ->
                if (measured != null && !measured.value && coords.size.height > 0) {
                    measured.value = true
                }
            },
    ) {
        Box(
            modifier = Modifier
                .matchParentSize()
                // 模糊路径：绘制层向下多画 TopBarBlurOverhang（不占布局、不顶起内容），
                // 冻结层包在扩展后的高度内，录到的冻结帧同样带下探；无采样源维持原高度
                .then(if (hazeState != null) Modifier.topBarBlurOverhang() else Modifier)
                .then(
                    if (freezeKey != null) {
                        Modifier.transitionFreeze(
                            layer = freezeLayer,
                            frame = freezeFrame,
                            key = freezeKey,
                            isTransforming = isTransforming,
                            recordWhen = recordWhen,
                        )
                    } else {
                        Modifier
                    },
                )
                .then(
                    if (hazeState != null) {
                        // 纯渐变模糊：不叠同色实底遮罩——静止在顶部（不挂 Haze）时整条顶栏
                        // 透明、背后就是页面底色（观感与实底一致），内容滚入后只由模糊层
                        // 随进度渐显收边，不出现实色遮罩
                        if (hazeActive) {
                            // 转场性能规格：12dp + 下采样档（Balanced = Fixed(0.5)）——整页覆盖层
                            // 转场逐帧重合成毛玻璃，模糊预算必须收紧（高半径 + 全分辨率 progressive
                            // 的 GPU 成本压不住帧预算）
                            Modifier.hazeBlur(
                                input = hazeSources(hazeState),
                                style = hazeTopBarStyle(opacity = blurProgress),
                                performanceMode = HazePerformanceMode.Balanced,
                            )
                        } else {
                            Modifier
                        }
                    } else {
                        // 无采样源（预览 / WebView 等不挂顶栏模糊的页面）：维持同色不透明底
                        Modifier.background(MaterialTheme.colorScheme.background)
                    },
                ),
        )
        CenterAlignedTopAppBar(
            title = {
                Text(
                    text = title,
                    style = MaterialTheme.freshTextStyles.topBarTitle,
                    // 网页页标题可能是较长的学校名：强制单行省略，避免顶栏高度被撑破
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    // 出现 / 消失走库里同一套模糊浮现（freshui 的 blurRevealLayer 显式进度形态）：
                    // 出现时从满糊聚焦、消失时反向散开。只取透明度 + 模糊一档（transform = false），
                    // 标题不上浮不缩放——浮动会让顶栏标题显得跳动。进度仍在绘制期求值，滚动零重组
                    modifier = Modifier.blurRevealLayer(progress = titleAlpha, transform = false),
                )
            },
            // 状态栏 inset 由顶栏自己吸收（全 app 统一的稳定高度，见 LocalStatusBarInsets）：
            // 磨砂背景一直铺到屏幕顶（沉浸式）；横向一律不避让（统一全宽出血），只带 top
            windowInsets = LocalStatusBarInsets.current,
            colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent),
        )
        // 不用 IconButton：其内部涟漪以按压点为圆心、20dp 半径封顶，偏心按压盖不满圆钮。
        // 圆钮改用按压反馈（放大 + 提亮取代涟漪）：反馈放在柔影 graphicsLayer 之前，
        // 缩放连投影一起放大；按压源与点击共用，indication 置 null
        SettingsTopCircleButton(
            icon = FreshIcons.ArrowLeft,
            contentDescription = stringResource(R.string.cd_settings_close),
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            hazeState = buttonHazeState,
            onClick = onBack,
            // 返回钮接入液态拖拽形变（鼓起 + 拉伸 / 跟手偏移 + 回弹，与弹出菜单 / 导航胶囊同源）
            liquidDeform = true,
            modifier = Modifier
                .align(Alignment.TopStart)
                //原槽位内垂直居中
                .windowInsetsPadding(LocalStatusBarInsets.current)
                .padding(start = 24.dp, top = 8.dp),  // 返回按钮位置
        )
        if (trailingAction != null) {
            SettingsTopCircleButton(
                icon = trailingAction.icon,
                contentDescription = trailingAction.contentDescription,
                containerColor = trailingAction.containerColor,
                contentColor = trailingAction.contentColor,
                enabled = trailingAction.enabled,
                hazeState = buttonHazeState,
                onClick = trailingAction.onClick,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .windowInsetsPadding(LocalStatusBarInsets.current)
                    .padding(end = 24.dp, top = 8.dp),
            )
        }
    }
}

/**
 * 设置页顶栏右侧圆钮的配置（与返回钮同规格，仅图标与配色不同）。
 *
 * @param icon 按钮图标（通常 24dp 矢量，绘制时收 23dp）
 * @param contentDescription 无障碍描述
 * @param enabled false = 整颗圆钮淡到 40%，且不响应点击 / 按压反馈
 */
@Immutable
internal data class SettingsTopBarAction(
    val icon: ImageVector,
    val contentDescription: String,
    val containerColor: Color,
    val contentColor: Color,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

/**
 * 顶栏圆钮（返回 / 右侧确认共用）：47dp 圆、23dp 图标、45dp 黑色 20% 柔影。
 *
 * 玻璃 / 磨砂经 [glassSurface] / [glassPressFeedback] 出底与按压反馈（缩放连投影一起
 * 放大）；普通为实心底。指尖光斑与 Q弹按压三材质共用（边光仅玻璃 / 磨砂）；[liquidDeform]
 * 为 true 时另带液态拖拽形变回弹（独立 graphicsLayer，与按压缩放分层）。禁用态不挂点击与按压反馈，整颗淡到 40%。
 */
@Composable
private fun SettingsTopCircleButton(
    icon: ImageVector,
    contentDescription: String,
    containerColor: Color,
    contentColor: Color,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    liquidDeform: Boolean = false,
) {
    val press = remember { MutableInteractionSource() }
    // 液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹。三材质共用
    val liquid = rememberLiquidGlassState()
    val feedbackModifier = if (enabled) {
        Modifier
            // 液态变形层：仅启用液态形变的圆钮挂载（disabled 时退回恒等、不影响布局）；
            // 单独一层 graphicsLayer，不与 pressScale 的按压缩放抢同一层
            .liquidGlassLayer(liquid, enabled = liquidDeform)
            // 按压反馈接在柔影图层之前：缩放连投影一起放大。三材质共用官方 Q弹
            // 按压放大（软弹簧果冻过冲 + 沿轮廓加色提亮，封装见 effect/HazeGlass + motion）。
            // 放大两态同取 1.10（不随全局默认）
            .glassPressFeedback(press, CircleShape, liquid = liquid, liquidDeform = liquidDeform)
            .graphicsLayer {    // 圆钮投影
                shape = CircleShape
                clip = true
                shadowElevation = 45.dp.toPx()
                spotShadowColor = Color.Black.copy(alpha = 0.2f)
            }
            // 玻璃模式改由 Haze Glass 出底（采样内容裁进圆形，表面叠染色——
            // 白玻璃 / primary 玻璃）；非玻璃实心底。kyant Capsule（PillShape）在方形上即正圆，
            // 与 CircleShape 的裁剪同心同径
            .glassSurface(
                shape = PillShape,
                containerColor = containerColor,
                state = hazeState,
                // 指尖光斑：与按压放大共用同一颗 press（绘制期读，不重组）
                lightOrigin = { liquid.light },
                spotStrength = { liquid.pressProgress },
                spotSpread = { liquid.spotSpread },
            )
            .clickable(interactionSource = press, indication = null, onClick = onClick)
    } else {
        Modifier
            .graphicsLayer {
                shape = CircleShape
                clip = true
                shadowElevation = 45.dp.toPx()
                spotShadowColor = Color.Black.copy(alpha = 0.2f)
            }
            .glassSurface(
                shape = PillShape,
                containerColor = containerColor,
                state = hazeState,
            )
    }
    Box(
        modifier = modifier
            .size(47.dp)
            // 启用态不加额外 alpha 图层，与改造前的返回钮逐层一致
            .then(if (enabled) Modifier else Modifier.alpha(DisabledTopActionAlpha))
            .then(feedbackModifier),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier.size(23.dp),
        )
    }
}

/** 顶栏圆钮禁用时的整体透明度（与底部「前往」圆钮的 0.4 同值） */
private const val DisabledTopActionAlpha = 0.4f

/** 设置页身份：冻结键的一部分，保证各屏顶栏的帧绝不互相重放 */
internal enum class SettingsPage {
    Root,
    Personalization,
    Notification,
    AiSettings,
    AccountSync,
    DataManagement,
    Widget,
    About,
}

/**
 * 设置页冻结帧的会话代际：进多任务/回桌面后窗口不可见，系统会丢弃 RenderNode 的
 * 显示列表（同 ui.motion 的 transitionFreeze 注释），而设置页隐藏期不录制，旧帧会
 * 变成空帧。宿主在离开 RESUMED 时递增本代际，页内把它并入冻结键：代际一变即拒绝
 * 重放（回退实时绘制，最坏等于不做冻结），打开落定后重录新帧。
 */
internal val LocalSettingsFreezeEpoch = compositionLocalOf { 0 }

/**
 * 设置顶栏冻结帧的内容键：主题/顶栏高度/滚动位置/页面专有视觉输入任一变化即视为
 * 过期，转场期回退实时绘制（最坏等于不做冻结，绝不重放旧画面）。
 *
 * 只在绘制期求值（`transitionFreeze` 的 key/录制元数据），不参与重组。页面专有输入
 * 必须是不可变的值快照（滚动、开关值、账号状态等），不要把可变对象本身塞进来。
 */
internal data class SettingsTopBarFreezeKey(
    val page: SettingsPage,
    val darkTheme: Boolean,
    val topBarHeight: Dp,
    val scroll: Int,
    val epoch: Int = 0,
    val inputs: Any? = null,
)

/** 日期 → `2026-9-7`（无前导零），走 [R.string.date_hyphen_format] */
@Composable
internal fun IsoDate.toSettingsDateText(): String {
    val parts = toString().split('-')
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 0
    val month = parts.getOrNull(1)?.toIntOrNull() ?: 0
    val day = parts.getOrNull(2)?.toIntOrNull() ?: 0
    return stringResource(R.string.date_hyphen_format, year, month, day)
}

/**
 * 学期起止 + 总周数三行卡，顶部带「学期」分组标签。设置页与切换课表浮层的新建表单共用：
 * [onPickStart] / [onPickEnd] / [onPickWeeks] 均为请求回调，由调用方在浮层**之后**挂各自的
 * 选择弹窗（页内覆盖层画不进卡片里——浮层内容会被 Surface 裁剪，同日期轮的挂载约定）；
 * [onSetWeeks] 收到合法周数，调用方自行联动结束日（endForTotalWeeks）。
 *
 * 卡体是 components 的新版 [com.fangyi.classpp.ui.components.SettingsCard]
 * （三枚导航行：行内建 16/14 内距与 60dp 行高、涟漪通栏满行由卡片圆角裁剪），
 * 此前「contentPadding 下沉到各行」的通栏手法不再需要。
 */
@Composable
internal fun TermDatesCard(
    start: IsoDate,
    end: IsoDate,
    onPickStart: () -> Unit,
    onPickEnd: () -> Unit,
    onPickWeeks: () -> Unit,
    onSetWeeks: (weeks: Int) -> Unit,
) {
    // 与 Schedule.totalWeeks 同式（收拢在 totalWeeks 助手）：按所在周的周一相减
    val currentWeeks = totalWeeks(start, end)

    CardSection(title = stringResource(R.string.section_term)) {
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav(
                    label = stringResource(R.string.term_start),
                    value = start.toSettingsDateText(),
                    onClick = onPickStart,
                ),
                SettingsCardItem.Nav(
                    label = stringResource(R.string.term_end),
                    value = end.toSettingsDateText(),
                    onClick = onPickEnd,
                ),
                SettingsCardItem.Nav(
                    label = stringResource(R.string.term_weeks),
                    value = stringResource(R.string.term_weeks_value, currentWeeks),
                    onClick = onPickWeeks,
                ),
            ),
        )
    }
}

/** 顶栏单独预览：底色取自 colorScheme.background（= 页面底 #F2F4F6），与实际渲染一致 */
@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, name = "设置页顶栏")
@Composable
private fun SettingsTopBarPreview() {
    FreshTheme {
        SettingsTopBar(
            title = stringResource(R.string.settings_title),
            onBack = {},
        )
    }
}

/** 学期设置卡预览：新 SettingsCard 三行导航（值 + 蓝色箭头），对照设计稿 */
@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, name = "学期设置卡")
@Composable
private fun TermDatesCardPreview() {
    FreshTheme {
        Column(modifier = Modifier.padding(16.dp)) {
            TermDatesCard(
                start = IsoDate.of(2026, 9, 7),
                end = IsoDate.of(2027, 1, 17),
                onPickStart = {},
                onPickEnd = {},
                onPickWeeks = {},
                onSetWeeks = {},
            )
        }
    }
}
