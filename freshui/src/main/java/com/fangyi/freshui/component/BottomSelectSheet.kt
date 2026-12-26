package com.fangyi.freshui.component

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
import com.fangyi.freshui.component.rememberImeVisible
import com.fangyi.freshui.effect.HazeMotionPerformanceScope
import com.fangyi.freshui.effect.glassCardEdgeLight
import com.fangyi.freshui.effect.hazeCardStyle
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.theme.BottomSelectSheetShape
import com.fangyi.freshui.effect.activeMaterialMode
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.TopBarRowHorizontalPadding
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import com.fangyi.freshui.component.SheetPillButton
import com.fangyi.freshui.component.TopBarPillHeight

/** 卡片距屏幕左右/底缘的边距：私有值，不随全局页边距走（卡片悬浮感与内容节奏解耦） */
private val CardEdgeMargin: Dp = 10.dp

/** 顶栏按钮行距卡片顶缘：与按钮行横向边距同一节奏 */
private val TopBarTopPadding: Dp = 15.dp

/** 内容距顶栏按钮底缘的距离 */
private val ContentTopSpacing: Dp = 15.dp

/** 内容距卡片底缘的距离 */
private val ContentBottomPadding: Dp = 20.dp

/**
 * 卡片投影的 elevation：只负责撑开柔影的模糊半径，浓淡由 BottomSelectSheet 的
 * shadowAlpha 参数调（同 [SheetPillButton] 的大柔影做法：高 elevation + 低透明度阴影色）。
 */
private val CardShadowElevation: Dp = 32.dp

/**
 * 卡片磨砂的模糊半径：
 */
private val CardBlurRadius: Dp = 20.dp

/**
 * 底部弹出选择卡：内容高度不固定的白卡片弹窗，各种选择器的宿主容器（选择日期、
 * 选择时间、选择周数、每节课时间、选择总节数……）。只负责骨架——顶栏 + 内容槽；
 * 具体选择器作为 [content] 塞进来。
 *
 * 结构：全屏遮罩（点按关闭）→ 底部居中的卡片（左右/底部边距统一为私有常量 10dp
 * [CardEdgeMargin]，底部再让开导航栏；[BottomSelectSheetShape] 四角 36dp 平滑圆角，
 * 与浮层顶部圆角一致）→
 * 顶栏（取消胶囊 + 居中标题 + 确认胶囊，按钮同 OverlaySheet 顶栏的 [SheetPillButton]，
 * 确认在右、取消在左，图标落各自外侧）→ 内容槽（距按钮底缘 [ContentTopSpacing]、
 * 距卡片底缘 [ContentBottomPadding]，两个间距都收在文件顶部的常量里，改一处全局生效）。
 *
 * 进出场由组件自己完成，与 OverlaySheet 同一套两段式关闭：
 * - 挂载即入场：从屏幕底部滑入（ui.motion 的 [Motion.Overlay]，与浮层同一条非线性
 *   曲线；时长用选择卡自己的 [Motion.BottomSheetEnterMillis] /
 *   [Motion.BottomSheetExitMillis]，与浮层 token 分开维护），遮罩同步压暗；
 * - [onDismiss]（遮罩点击 / 返回键 / 取消 / 确认）只表示**请求关闭**，调用方收到后清掉自己的状态使
 *   [visible] 变 false，组件随即向下滑出（[Motion.Overlay]，退场不带回弹）、遮罩同步变淡，
 *   **播完后才回调 [onDismissed]**，调用方在这一刻把弹窗移出组合；
 * - 不做拖拽关闭（卡片矮、内容少，点遮罩/按钮足够）。
 *
 * 遮罩随进度压暗不变；卡片本体在玻璃 / 磨砂材质（含 API 31+ 门控）且 [hazeState] 非空时
 * 是一块**磨砂卡**：在 bottomSheetColor 底色之上叠加背景模糊（hazeBlur 画在底色之上、内容
 * 之下，同 [PopupMenuCard] / WeekPickerCardShell 的磨砂卡配方：CardBlurRadius + hazeTint
 * 60%），背后的 hazeSource 内容透出磨砂质感；普通材质（或 [hazeState] 为 null）= 纯
 * bottomSheetColor 平底卡，不挂采样源。宿主把页面 / 浮层内容挂 hazeSource 后将同一状态传进来。
 *
 * 卡片四周另叠一圈边光（[glassCardEdgeLight]）：左上主光 + 右下微回亮，1dp 亮线 + 柔光晕，
 * 光色随卡面底色向白混合、强度按卡面加色余量自适应；边光仅玻璃 / 磨砂绘制（普通不画），
 * 挂成卡片最后一张子层（空内容、无指针输入，不参与命中测试）。
 *
 * 顶栏两颗胶囊按有效材质三态渲染（[SheetPillButton] 内置）：玻璃 = Haze Glass 底；
 * 磨砂 = 普通高斯模糊 + 同款染色；普通 = 实心底；指尖光斑 / Q弹按压 / 液态拖拽形变回弹
 * 三材质共用、边光仅玻璃 / 磨砂（两颗胶囊传 `liquidDeform = true`，与 OverlaySheet 顶栏同款）。
 *
 * 卡片磨砂与两颗胶囊都不显式指定性能档，继承 [dev.chrisbanes.haze.LocalHazePerformanceMode]：
 * 入场 / 收场滑动动画期间经 [HazeMotionPerformanceScope] 降到 Performance（采样更省），
 * 动画结束恢复 Balanced，静止画面与既有观感逐像素一致。
 *
 * **胶囊的采样源是卡面自己，不是宿主 hazeState**：卡片底色（bottomSheetColor）不透明，
 * 胶囊又贴在卡面上，吃宿主状态等于把玻璃采成一块穿过卡面照见底层页面的「透视窗」——
 * 卡面上冒出与卡面无关的内容色块。故卡面单独成一层（底色 + 磨砂）并标记 hazeSource，
 * 胶囊采样它就得到「贴在不透明卡面上的玻璃」：采样 α 恒满、色与卡面同源，只在
 * 染色 / 高光 / 形变上读出玻璃感。这一层同时也把胶囊与宿主内容列解耦（宿主内容重写
 * 不再牵动胶囊的采样图）。
 *
 * [cancelLabel] / [confirmLabel] 由宿主传入（库内不持有站内文案，便于换语言/换措辞）；确认按钮的点击回调
 * [onConfirm] 只在非收场状态下放行（防双击重复提交），[confirmEnabled] = false 时点击与
 * 按压反馈一并失效、胶囊按项目置灰语义着色（输入类弹卡的实时校验用）。
 * 卡片投影是一层大柔影：模糊半径由 CardShadowElevation 撑开、浓度由 [shadowAlpha] 调
 * （0 = 无影），同 [SheetPillButton] 的投影做法。
 *
 * **键盘让位**：卡片底部除导航栏外还让开键盘（只补 ime 超出导航栏的差值）——键盘弹起时
 * 整卡抬到键盘上方不被遮住，弹起当帧就位、收起后与 IME 动画同量级缓回（同 OverlaySheet
 * 尾部余量的机制）；出场滑出量程同步计入让位量。
 *
 * **打开时收键盘**：滚轮/日期/数字/颜色卡族由框架统一 `keyboard.hide()`（[dismissImeOnShow]），
 * 不再依赖各调用点自觉——键盘占掉半屏后较高的滚轮卡可能被抬出屏幕顶部。只收 IME、
 * 不清 Compose 焦点（保留 TagChoosingCard 一类「失焦才提交」的草稿语义）。输入弹卡
 * （`BottomTextFieldCard`）传 false：它挂载后要主动聚焦并弹键盘，不能被框架覆盖。
 */
@Composable
fun BottomSelectSheet(
    title: String,
    cancelLabel: String,
    confirmLabel: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    visible: Boolean = true,
    onDismissed: () -> Unit = {},
    onConfirm: () -> Unit = {},
    // 确认胶囊可用态：false 时点击与按压反馈一并失效，胶囊按项目置灰语义着色
    // （白色底 + negative 内容色，同 EditActionRow 禁用钮先例）
    confirmEnabled: Boolean = true,
    // 卡片投影浓度：只调透明度（0 = 无影，1 = 纯黑最浓），模糊半径由 CardShadowElevation 撑
    shadowAlpha: Float = 0.3f,
    // 卡片磨砂的采样源：非空时卡片在 bottomSheetColor 底色之上叠背景模糊（见 KDoc），
    // null = 纯 bottomSheetColor 平底卡。宿主把页面/浮层内容挂 hazeSource 后将同一状态传进来
    hazeState: HazeState? = null,
    // 打开时统一收键盘（见 KDoc）；输入弹卡传 false，保留挂载聚焦与弹键盘
    dismissImeOnShow: Boolean = true,
    content: @Composable ColumnScope.() -> Unit,
) {
    // 点空白处收起（无涟漪）
    val scrimInteraction = remember { MutableInteractionSource() }
    // 吃掉落在卡片上的点击，避免穿透到遮罩把弹窗关掉（卡内控件的消费优先）
    val cardInteraction = remember { MutableInteractionSource() }

    // 顶栏两侧按钮**不吃**宿主 hazeState（那会采到卡面背后的页面内容，见 KDoc）：
    // 它们采样卡面层自己的状态 cardHazeState。有效材质为玻璃 / 磨砂（含 API 31+ 门控且
    // 宿主给了采样源）时才有材质：卡面挂源 + 模糊，胶囊采样卡面；普通模式下都不挂。
    val material = activeMaterialMode(hazeState)
    val materialEnabled = material != MaterialMode.Plain
    val cardBlurState = hazeState?.takeIf { materialEnabled }
    // 卡面层的采样状态：卡面（底色 + 模糊）挂成它的 source，顶栏胶囊消费它。
    val cardHazeState = rememberHazeState()
    // 给胶囊的状态：普通材质传 null，让 [SheetPillButton] 退回实心底（与整卡平底同源）
    val cardMaterialState = if (materialEnabled) cardHazeState else null

    // ——— 进出场共用一条进度：0 = 完全显示，1 = 完全滑出屏幕下方 ———
    // 滑动位移与遮罩透明度都从它派生
    val hiddenFraction = remember { Animatable(1f) }
    // 卡片自身内容高（不含底部让位），layout 先于 draw 测出，首帧不会闪现在最终位置
    var cardHeightPx by remember { mutableIntStateOf(0) }
    // 收场已启动：出场期间面板仍在组合里，确认/取消/遮罩的二次点击一律不放行
    var exiting by remember { mutableStateOf(false) }
    var closeRequested by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val keyboard = LocalSoftwareKeyboardController.current
    val scrimColor = MaterialTheme.colorScheme.scrim
    // 滚轮卡族打开时统一收键盘（输入弹卡由调用方传 false 自行弹键盘）：否则键盘占掉
    // 半屏后较高的卡片会被 imeLift 抬出屏幕顶部。只收 IME、不清焦点——TagChoosingCard
    // 等「失焦才提交」的草稿语义不受影响
    LaunchedEffect(visible, dismissImeOnShow) {
        if (visible && dismissImeOnShow) keyboard?.hide()
    }
    // 键盘让位：键盘弹起时整卡抬到键盘上方（只补 ime 超出导航栏的差值，不与
    // LocalNavigationBarInsets 的底部让位双计；弹起当帧就位、收起后与 IME 动画同量级缓回，
    // 复用 OverlaySheet 尾部余量的同一机制）。滚轮卡族键盘恒收起 → 让位量恒 0，渲染与动画不变。
    // 让位量必须同时计入出场滑出量程：出场滑出量程 = 卡高 + 底部让位，
    // 不含键盘高度的话带键盘收场会滑不到底、卡在半途。
    // imeInsets 对象只在组合期取一次，逐帧变化的底部高度由 state 经布局 / 绘制读取
    val imeInsets = WindowInsets.ime
    val navBottomPx = with(density) { LocalNavigationBarHeight.current.roundToPx() }
    val imeLift = rememberTailReserveState(
        target = { (imeInsets.getBottom(density) - navBottomPx).coerceAtLeast(0) },
        imeVisible = rememberImeVisible(),
    )
    // 不含键盘让位的底部让位基数（导航栏 + 卡片底边距，与旧 travel 口径一致取浮点 px）
    val bottomClearanceBasePx = navBottomPx + with(density) { CardEdgeMargin.toPx() }

    // 收场动画本体：从当前进度滑到全隐，播完才回调 onDismissed
    suspend fun runExit() {
        hiddenFraction.animateTo(1f, tween(Motion.BottomSheetExitMillis, easing = Motion.Overlay))
        onDismissed()
    }

    // 开始收场：幂等。可见性驱动的关闭（调用方清状态）最终都汇到这里
    fun beginExit() {
        if (exiting) return
        exiting = true
        closeRequested = true
        scope.launch { runExit() }
    }

    // 打开滑入（带超出回弹）/ 关闭滑出（不带回弹）；关闭入口全部汇到 beginExit，
    // 调用方只负责清状态
    LaunchedEffect(visible) {
        if (visible) {
            exiting = false
            closeRequested = false
            hiddenFraction.animateTo(
                0f,
                tween(Motion.BottomSheetEnterMillis, easing = Motion.Overlay),
            )
        } else {
            beginExit()
        }
    }

    // 返回键同遮罩点击（只请求关闭）：只在可见时注册生效，组合顺序靠后的覆盖层先收到
    // 返回键（同 FadeOverlayDialog），收场期间自动让路
    BackHandler(enabled = visible, onBack = onDismiss)

    Box(modifier = modifier.fillMaxSize()) {
        // 遮罩独立成兄弟层：透明度走 graphicsLayer 的 alpha 属性动画（同 OverlaySheet /
        // FadeOverlayDialog），hiddenFraction 逐帧变化只更新 RenderNode 属性、不重新录制
        // 遮罩绘制，绘制失效也止于本层，不再沿无 layer 的父链上溯把整页层（含 Haze 采样源）
        // 连带重录。遮罩随进度压暗：完全显示时用 scrim 色自带的透明度（强度已按深浅模式
        // 烘进色值，此处不再叠加），滑出时跟手变淡到全透明
        Box(
            modifier = Modifier
                .matchParentSize()
                .graphicsLayer { alpha = 1f - hiddenFraction.value }
                .background(scrimColor)
                .clickable(
                    interactionSource = scrimInteraction,
                    indication = null,
                    onClick = { if (!closeRequested) onDismiss() },
                ),
        )
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(LocalNavigationBarInsets.current)
                // 键盘让位（见 imeLift 声明处）：键盘在场时把卡片整体抬到键盘上方，
                // 键盘收起后缓回——输入类弹卡因此不会被键盘遮住。
                // 布局期读 TailReserveState，IME 逐帧变化不触发整卡重组
                .tailReserveBottomPadding(imeLift)
                .padding(
                    start = CardEdgeMargin,
                    end = CardEdgeMargin,
                    bottom = CardEdgeMargin,
                )
                .onSizeChanged { cardHeightPx = it.height }
                // 滑动位移只打在卡片这层：遮罩留在原地；hiddenFraction 冲过 0
                // （回弹段）即卡片越过终位再落回。滑出量程含键盘让位（绘制期读，免重组）
                .graphicsLayer {
                    val travel = cardHeightPx + bottomClearanceBasePx + imeLift.px
                    translationY = hiddenFraction.value * travel
                }
                .clickable(
                    interactionSource = cardInteraction,
                    indication = null,
                    onClick = {},
                ),
        ) {
            // 入场 / 收场滑动期间卡片磨砂与顶栏胶囊降到 Performance 档，静止恢复 Balanced：
            // 只影响动画中的采样分辨率，静止画面与既有观感逐像素一致
            HazeMotionPerformanceScope(active = { hiddenFraction.isRunning }) {
                Surface(
                    modifier = Modifier.graphicsLayer {
                        shape = BottomSelectSheetShape
                        clip = true
                        // 大柔影（同 SheetPillButton）：elevation 撑开模糊半径、阴影色 alpha 压浓淡；
                        // 只调透明度改 shadowAlpha（0 = 无影），想更散改 CardShadowElevation
                        shadowElevation = CardShadowElevation.toPx()
                        ambientShadowColor = Color.Black.copy(alpha = shadowAlpha.coerceIn(0f, 1f))
                        spotShadowColor = Color.Black.copy(alpha = shadowAlpha.coerceIn(0f, 1f))
                    },
                    shape = BottomSelectSheetShape,
                    color = MaterialTheme.freshColors.bottomSheetColor,
                ) {
                    Box {
                        // ——— 卡面层：卡底色 + 磨砂，同时是顶栏胶囊的采样源 ———
                        // 磨砂（hazeState 非空时）画在底色之上、内容之下（同 PopupMenuCard 白卡
                        // 毛玻璃配方），玻璃感由 tint 统一；本层铺满整卡、无内容。
                        // hazeSource 必须排在底色 / 磨砂**之前**：它只录自己内侧的绘制，排在后面
                        // 就录不到卡面（胶囊会采到空）。底色也画进本层，采样 α 才是 1——否则
                        // 玻璃会拿 colorScheme.background 去补缺，与卡面不是同一个颜色。
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .then(
                                    if (cardMaterialState != null) {
                                        Modifier.hazeSource(cardHazeState)
                                    } else {
                                        Modifier
                                    },
                                )
                                .background(MaterialTheme.freshColors.bottomSheetColor)
                                .then(
                                    if (cardBlurState != null) {
                                        Modifier.hazeBlur(
                                            input = hazeSources(cardBlurState),
                                            style = hazeCardStyle(radius = CardBlurRadius),
                                        )
                                    } else {
                                        Modifier
                                    },
                                ),
                        )
                        // 结构为「内容层 + 顶栏 overlay」两槽（OverlaySheet 同款）：顶栏从内容流里
                        // 提出来浮在上层，内容列顶部才留得出顶栏区。
                        // 内容列顶部让位 = 顶栏内距 + 按钮高 + 内容顶距，卡片总高与原平铺结构一致
                        // 内容槽：距顶栏按钮底缘 [ContentTopSpacing]、距卡片
                        // 底缘 [ContentBottomPadding]，卡片高度随内容自适应
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    top = TopBarTopPadding + TopBarPillHeight + ContentTopSpacing,
                                    bottom = ContentBottomPadding,
                                ),
                        ) {
                            content()
                        }
                        // 顶栏 overlay：取消胶囊 + 居中标题 + 确认胶囊（同 OverlaySheet 顶栏的
                        // 按钮行，长标题在胶囊之间自动缩小字号，见 SheetTopBarTitleRow）
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(
                                    start = TopBarRowHorizontalPadding,
                                    end = TopBarRowHorizontalPadding,
                                    top = TopBarTopPadding,
                                ),
                        ) {
                            // 两侧胶囊 + 居中标题：长标题（尤其英文）在胶囊之间放不下时自动缩小字号
                            SheetTopBarTitleRow(
                                title = title,
                                modifier = Modifier.fillMaxWidth(),
                                leading = {
                                    SheetPillButton(
                                        label = cancelLabel,
                                        icon = FreshIcons.DismissCircle,
                                        containerColor = MaterialTheme.colorScheme.surface,
                                        contentColor = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.height(TopBarPillHeight),
                                        // 采样卡面层（不是宿主 hazeState，见 KDoc）
                                        hazeState = cardMaterialState,
                                        onClick = { if (!closeRequested) onDismiss() },
                                        // 顶栏胶囊：液态拖拽形变（与 OverlaySheet 顶栏同款）
                                        liquidDeform = true,
                                    )
                                },
                                trailing = {
                                    SheetPillButton(
                                        label = confirmLabel,
                                        icon = FreshIcons.CheckmarkCircle,
                                        // 禁用态用项目置灰语义（白底 + negative 内容色，同 EditActionRow）
                                        containerColor = if (confirmEnabled) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        },
                                        contentColor = when {
                                            !confirmEnabled -> MaterialTheme.freshColors.negative
                                            // primary 底经玻璃 / 磨砂染色后偏暗，深色下换材质前景色
                                            materialEnabled -> MaterialTheme.freshColors.onPrimaryGlass
                                            else -> MaterialTheme.colorScheme.onPrimary
                                        },
                                        modifier = Modifier.height(TopBarPillHeight),
                                        iconAtEnd = true,
                                        enabled = confirmEnabled,
                                        hazeState = cardMaterialState,
                                        onClick = { if (!closeRequested && confirmEnabled) onConfirm() },
                                        // 顶栏胶囊：液态拖拽形变（禁用态自动不挂载 / 不接管）
                                        liquidDeform = true,
                                    )
                                },
                            )
                        }
                        // 卡片四周边光：玻璃边光的全周长定向版（左上主光 + 右下微回亮），
                        // 与 OverlaySheet 顶缘光束同口径的加色余量自适应、常亮；必须是卡片
                        // 最后一张子层，空内容、无指针输入，不挡顶栏按钮与内容手势
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .glassCardEdgeLight(
                                    shape = BottomSelectSheetShape,
                                    background = MaterialTheme.freshColors.bottomSheetColor,
                                ),
                        )
                    }
                }
            }
        }
    }
}
