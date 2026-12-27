package com.fangyi.freshui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.fangyi.freshui.icon.FreshIcons
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import com.fangyi.freshui.component.clearFocusOnTap
import com.fangyi.freshui.component.rememberImeVisible
import com.fangyi.freshui.effect.HazeMotionPerformanceScope
import com.fangyi.freshui.effect.TopBarBlurFadeDistance
import com.fangyi.freshui.effect.TopBarBlurOverhang
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.topBarBlurProgress
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.ProvideOverscroll
import com.fangyi.freshui.motion.RubberBandLazyColumn
import com.fangyi.freshui.motion.rememberOffsetOverscrollEffect
import com.fangyi.freshui.motion.rubberBandVerticalScroll
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.LocalStatusBarHeight
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.SheetShape
import com.fangyi.freshui.theme.TopBarRowHorizontalPadding
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.effect.glassTopEdgeLight
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.currentMaterialMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.rememberHazeState
import dev.chrisbanes.haze.hazeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 内容末尾的额外滚动余量（对应设置页 `BottomScrollSlack = 120.dp`）：
 * 拉大可滑动范围，末尾的卡片能滑得更高、离底边更远。想调滑动上限改这一个值。
 */
val SheetBottomSlack: Dp = 120.dp

/** 拖拽关闭的位移阈值：下拉超过浮层自身高度的这么多比例即关闭 */
private const val DragDismissFraction = 0.25f

/** 拖拽关闭的速度阈值：松手时下滑速度超过它（快速一甩）也直接关闭 */
private val DragDismissVelocity: Dp = 800.dp

/**
 * 半屏展开（[halfScreenEnabled]）的位移阈值：相对**展开行程**（全屏高 − 半屏高）。
 * 半屏态上滑超过它吸附全屏、不足弹回半屏；全屏态下拉超过它回落半屏。速度阈值复用
 * [DragDismissVelocity]（上滑取负方向）。与关闭轴的 [DragDismissFraction] 保持同一手感。
 */
private const val DragExpandFraction = 0.25f

/**
 * 拖拽跟手 snap 任务的持有槽（普通可变字段，不参与组合）：拖拽期间同一时刻至多保留
 * 一个跟手协程按最新目标落地，不再每个拖拽事件都 launch 一个。
 */
private class DragSnapSlot {
    var job: Job? = null
}

/** 顶栏总高（拖拽条 + 按钮行），滚动内容顶部为它留位。 */
/**
 * 顶栏高度：内容列顶部预留的占位。需要把卡片背景层（[OverlaySheet] 的 [backgroundContent]）
 * 对齐到内容区时使用（背景层本身铺满整卡，不吃这一高度）。
 */
val TopBarHeight = 78.dp

/**
 * 顶栏胶囊固定高度 = 默认图标 30dp + 上下 padding 各 8dp（[SheetPillButton] 的自然高）。
 * 锚死后图标单独调小（如待办详情「编辑」26dp）两颗胶囊仍等高——余量由行内垂直居中消化；
 * 图标不要调到 30dp 以上，否则会顶破固定高。
 * BottomSelectSheet（底部弹出选择卡）顶栏与浮层顶栏同款按钮，共用此高度。
 */
val TopBarPillHeight: Dp = 46.dp

/**
 * 顶栏标题与两侧胶囊之间的最小间距：标题可用宽度 = 行宽 − 两侧胶囊宽 − 两侧间距。
 * 默认字号放不下时标题按 [FreshTextTokens.sheetTitleAutoSizeStep] 逐档缩到
 * [FreshTextTokens.sheetTitleMinFontSize]，仍放不下才省略号截断（长英文标题不压住胶囊）。
 */
private val TopBarTitleButtonGap: Dp = 8.dp

/**
 * 被上层盖住时本层卡片的缩放系数（分层 sheet 后退动效）：以**底边中心**为锚等比缩放——
 * 底边不离屏（弹窗叠浮层时底部不露缝），顶边随之后退（≈ 卡高 × 6%）、左右等比内收，
 * 上层滑入/滑出同帧反向播放（见 OverlaySheet 的 coveredFraction）。
 */
private const val CoveredCardScale = 0.92f

/**
 * 键盘与浮层的关系（未来不同浮层可选不同行为）：
 * - [ContentScroll]：浮层本体不动，**滚动内容末尾**按键盘高度追加 Spacer 让位，并让正在
 *   编辑的输入框随内容滚到键盘上方、收起键盘再滚回原位（添加/编辑课程面板、新建待办浮层
 *   等表单用这个；距顶固定、不随键盘改变位置和高度）；
 * - [IgnoreIme]：完全不理会键盘，键盘盖住哪里算哪里（也自动不参与输入框让位）。
 */
enum class SheetImeBehavior { ContentScroll, IgnoreIme }

/** 顶栏右侧动作（取消 / 删除…），样式由调用方给出以复用同一颗胶囊按钮。 */
data class SheetTopAction(
    val label: String,
    val icon: ImageVector,
    val containerColor: Color,
    val contentColor: Color,
    val onClick: () -> Unit,
    // 玻璃模式下的内容色：默认同 [contentColor]（白色玻璃内容不变）；
    // primary/error 染色玻璃由调用方传 FreshColors.onPrimaryGlass
    val contentColorGlass: Color = contentColor,
)

/**
 * 钉底槽（[OverlaySheet] 的 [bottomContent]）可用的 Haze 采样状态：与浮层内容列采样
 * 同源，恒为浮层当前使用的 hazeState。槽内的玻璃按钮（输入栏 / 发送球 / 地址栏）把它
 * 传给 `glassSurface` 出玻璃底，槽内的弹出菜单（PopupMenuCard）把它传给
 * PopupMenuPopup / PopupMenuCard，即可跨 Popup 窗口采样浮层内容，得到菜单磨砂底；
 * 不传则退化为实心材质与不透明白卡。
 */
val LocalOverlayBottomHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * 卡片级 Haze 采样状态（[OverlaySheet] 的 [contentOverlay] 与 [backgroundContent] 可用）：
 * 与顶栏胶囊、钉底槽同源（同一个 hazeState，主采样节点 = 滚动内容列），由浮层按当前
 * 有效材质统一下发：玻璃与磨砂（含 API 31+ 门控）都需要采样，普通材质不下发。背景层里的
 * 装饰（如 AI 思考光场）把它挂成第二个 hazeSource，玻璃 / 磨砂就能同时透出装饰与内容。
 * 普通材质 / API < 31 时为 null；槽内组件把 null 传给 `glassSurface` 即回退原实心材质
 * （指尖光斑 / 按压放大三材质共用，边光仅玻璃 / 磨砂，不受影响）。
 *
 * 覆盖槽画在滚动容器之外、顶栏之下（采样节点内没有它）：槽内玻璃组件可直接采样滚动
 * 内容——钉顶条折射从它下方滚过的行，不会出现读写同一层的 GPU 反馈环。
 */
val LocalOverlayContentHazeState = staticCompositionLocalOf<HazeState?> { null }

/**
 * 浮层卡片容器：贯穿整个 app 的浮层设计元素。
 *
 * 结构：全屏遮罩（点按关闭）→ 距顶 [topInset] 定位 → 上圆角 [SheetShape] 卡片撑到屏幕底。
 * 顶栏（拖拽条 + 居中标题 + 确认/动作双胶囊，[confirmAtEnd] 可对调左右）叠在滚动内容之上，
 * 收边与页面顶栏同一套纯渐变模糊：只画 hazeBlur、不叠任何实色 / 渐变遮罩（与设置页顶栏
 * 同规格），内容滚入顶栏下方后随进度渐显、静止在顶部时不挂 Haze、整条顶栏透明（背后就是
 * 卡片底色）。滚动内容从顶栏下滚过时柔和模糊，由 Surface 的 shape clip 收敛在圆角内，
 * 不溢出卡片。
 *
 * 卡片顶边还叠一层「顶缘光束」（[com.fangyi.freshui.effect.glassTopEdgeLight]）：复用
 * 玻璃边光的加色描边（窄亮线 + 宽软晕、光色同玻璃染纱向白混合），中心最亮、整条顶边都有
 * 光、两端沿 36dp 圆角散尽，读作一束光打在浮层顶边上。它是卡片里**最后**一张子层
 * （顶栏顶段不透明，画在顶栏之下会被盖掉），空内容、无指针输入，不影响顶栏按钮的
 * 点击与下拉手势。
 *
 * 进出场与拖拽关闭由组件自己完成：
 * - 挂载即入场：从屏幕底部滑入（起步即快、长尾缓收，ui.motion 的 Motion.Overlay），
 *   遮罩同步压暗；
 * - 关闭是「两段式」——[onDismiss]（遮罩点击 / 确认 / 顶栏动作 / 下拉松手超过阈值；返回键由
 *   宿主经 `BackHandlerHidesKeyboard` 接线）
 *   只表示**请求关闭**，调用方收到后清掉自己的状态使 [visible] 变 false，组件随即向下滑出
 *   （与入场同一条曲线，只是时长更短）、遮罩同步变淡，**播完后才回调 [onDismissed]**，调用方在这一刻把浮层移出组合，
 *   收场期间内容保持原样不闪空；
 * - 顶栏整条可垂直拖拽、浮层跟手下移，遮罩跟着变淡；松手超过位移/速度阈值走关闭，否则弹回
 *   （回弹先落地松手位置、再顺松手速度收尾，起点与甩势都连续，无跳变）。
 * - [halfScreenEnabled] = true 时为「半屏展开」三档形态：打开时浮层只占可用区域下半
 *   （高度 = 全屏的一半，底边仍贴屏幕底，[bottomContent] 照常贴底），上滑顶栏跟手展开、
 *   超过展开行程的位移/速度阈值吸附全屏、不足弹回半屏；全屏态下拉超过阈值回落半屏；
 *   半屏态下拉关闭（阈值与关闭轴同一手感）。展开手势只受本开关控制，不受
 *   [dragDismissEnabled] 影响（后者只管「关闭」）。默认 false，既有调用零变化。
 * - 被上层盖住（[covered]）：本层卡片以底边为锚缩小后退（[CoveredCardScale]），与上层滑入/
 *   滑出**同帧启动、同一条 [Motion.Overlay] 曲线**（进 400ms / 出 340ms），两层像一个整体在动；
 *   上层的遮罩本就压在本层之上，无需再叠压暗。无叠层场景恒不触发，现有浮层零变化。
 *
 * [confirmIcon] / [confirmIconSize] 配置左胶囊图标与尺寸（默认对勾、30dp，可按浮层单独调）；
 * [confirmLabel] 传 null 时**不渲染**左侧确认
 * 胶囊（纯展示浮层用，如课程详情），[onConfirm] 随之闲置；[bottomContent] 可选钉底槽位——
 * 画在导航栏上方、带自底向上渐变兜底，滚动内容从其下淡出（如待办分组浮层底部常驻的操作栏）；
 * [bottomScrim] = false 关掉钉底容器的整套内置规格（渐变/导航栏留白/内距），退化为纯钉底定位——
 * 槽内容自带进出场动画时由调用方把这三样包进动画层，规格才不脱离动画（见 TodoGroupsSheet 编辑态底栏）。
 * 空白点击清焦（[clearFocusOnTap]）也属于这套规格：只有 bottomScrim = true 时容器才替槽挂上，
 * 自绘槽（如 AI 对话的输入栏 + 光场 headroom）不挂——槽盖在滚动列之上，整块挂 clickable 会把
 * 槽矩形内起手的手势全部截走，消息列从槽区滑不动；自绘槽的空白点击清焦由背后内容列兜住。
 * [dragDismissEnabled] = false 关掉下拉关闭（超阈值松手回弹归位）：编辑态把下拉拦成
 * 「退出编辑」的场景必须用它——只拦 [onDismiss] 不拦手势会把浮层卡在半拖出位置。
 * [backgroundContent] 可选卡片背景层：铺满整张卡片（含顶栏盖住的区域，不吃滚动内容列的
 * 横向页边距），画在滚动内容与顶栏之下、随 SheetShape 裁剪；本层不裁剪内容，装饰背景可
 * 越过上下边界淡出到内容背后（如 AI 识别导入浮层图片背后的光场，用 [TopBarHeight] 与
 * 内容区对齐）。
 * [shadowAlpha] 调卡片投影的透明度（0f~1f，默认 1f 与原样纯黑投影一致）：Surface 的
 * shadowElevation 不暴露投影颜色，投影改由卡片 graphicsLayer 的 spot/ambientShadowColor
 * 绘制（同 SheetPillButton 的做法），强度才可按浮层单独调。
 *
 * [imeBehavior] 决定键盘与滚动内容的关系（见 [SheetImeBehavior]）：[SheetImeBehavior.ContentScroll]
 * 下键盘弹起时正在编辑的输入框会随内容滚到键盘上方、键盘收起再滚回原位（能力做在
 * [ImeScrollTracker] 里，参与方式是给输入控件挂 [Modifier.imeFieldTracking]——
 * [SheetTextField] / [SheetTextArea] / [TagChoosingCard] 已内置）。
 *
 * haze 的采样源挂在浮层内部的滚动列上：顶栏磨砂（开关开启时）、叠层弹窗与钉底槽
 * 弹出菜单都从这里采样。容器默认自建 hazeState（调用方无需传任何模糊状态）；宿主若要给
 * 叠在本浮层**之上**的弹层（BottomSelectSheet 一族）做背景模糊，可传入共享 [hazeState]——
 * 滚动内容仍是它的采样源，顶栏磨砂与上层弹窗/钉底槽菜单的背景模糊同源。
 *
 * 浮层内 Haze 效果（顶栏磨砂、顶栏胶囊、内容 / 钉底槽里的玻璃）都不显式指定性能档，继承
 * [dev.chrisbanes.haze.LocalHazePerformanceMode]：入场、收场、叠放后退与拖拽期间经
 * [HazeMotionPerformanceScope] 降到 Performance，动画结束恢复 Balanced，静止观感不变。
 * 无卡片背景层时卡片底色并入滚动采样源（见卡片内注释），少一张全卡源与一次回放。
 *
 * [lazyContent] 非 null 时进入 lazy 内容模式：卡片内的滚动容器由 `Column` +
 * `rubberBandVerticalScroll` 换成 [RubberBandLazyColumn]（同一张卡片、同一套顶栏/钉底槽/
 * 采样节点），内容由调用方以 `LazyListScope` 声明。此时：
 * - 顶部留白、尾部余量改由 `contentPadding` 承担（`top = TopBarHeight`、
 *   `bottom = 导航栏 + SheetBottomSlack + 键盘尾部余量`），滚动范围与列模式逐像素一致；
 * - `hazeSource` / `viewportTop` 量取 / 菜单滚动信号仍挂在列表节点上，
 *   Haze 的采样源身份不变；列表项增删发生在该节点内部，属正常列表改写；
 * - [imeBehavior] = [SheetImeBehavior.ContentScroll] 时由 [LazyImeScrollHost] 接管键盘让位
 *   （按视觉位移的 delta 滚动，规则与列模式一致）；
 * - [onScrollStateReady] 只在列模式回调（lazy 模式没有 `ScrollState`）；
 * - 本模式在单个浮层实例内固定：不得在运行时把 lazyContent 在 null / 非 null 间切换，
 *   否则滚动容器与采样源节点会被重建，违反 Haze 2 的采样源结构不重写约束。
 * 需要读列表状态（例如让 stickyHeader 精确钉在顶栏下缘）的调用方自行创建
 * [LazyListState] 并传入 [lazyState]。
 */
@Composable
fun OverlaySheet(
    title: String,
    rightAction: SheetTopAction,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    confirmLabel: String? = null,
    onConfirm: () -> Unit = {},
    // 确认胶囊可用态：false 时按钮按项目置灰语义着色、点击与按压反馈一并失效
    //（同 BottomSelectSheet 的 confirmEnabled）；默认 true，既有调用点行为不变
    confirmEnabled: Boolean = true,
    visible: Boolean = true,
    // 被上层浮层/弹窗盖住：本层卡片缩小后退（分层动效），与上层进出场同帧同曲线反向播放
    covered: Boolean = false,
    // false = 下拉超过阈值也不触发关闭（松手原路弹回，不置闸门）：编辑态等需要把下拉
    // 拦成「退出编辑而非关浮层」的场景传——拦了 onDismiss 却不复位闸门会让浮层卡在半拖出位置
    dragDismissEnabled: Boolean = true,
    // 半屏展开（可选，默认关）：true = 打开时浮层只占可用区域下半（高度 = 全屏的一半、
    // 底边仍贴屏幕底，钉底槽/bottomContent 照常贴底），顶栏上滑跟手展开、超过展开行程的
    // 位移/速度阈值吸附全屏，全屏态下拉超过阈值回落半屏，半屏态下拉关闭（三档闭环）。
    // false = 现状全屏形态，布局与手势路径完全不变；参数应静态传入（单个浮层实例内不切换）
    halfScreenEnabled: Boolean = false,
    onDismissed: () -> Unit = {},
    confirmIcon: ImageVector = FreshIcons.CheckmarkCircle,
    // 左胶囊图标尺寸（默认同 SheetPillButton 的 30dp）；只影响确认胶囊，单独调某浮层时传值
    confirmIconSize: Dp = 30.dp,
    // 确认胶囊配色覆盖（可选，需成对传）：null = 现有 primary 底 / onPrimary 字
    //（玻璃模式字色走 onPrimaryGlass）。传值 = 整颗胶囊改用调用方配色，如 AI 对话的
    //「对话」胶囊与右侧「关闭」动作胶囊同款（surface 底 / onSurface 字）；置灰态仍按
    // 项目语义覆盖为白底 negative，不受本覆盖影响
    confirmContainerColor: Color? = null,
    confirmContentColor: Color? = null,
    // 卡片投影透明度（0f~1f）：投影不走 Surface 的 shadowElevation（不带颜色参数），改由
    // 卡片 graphicsLayer 的 spot/ambientShadowColor 画，透明度才可调；默认 = 原样纯黑
    shadowAlpha: Float = 0.6f,
    // true = 确认胶囊到右侧、动作胶囊（取消/删除）到左侧，两颗胶囊的图标排布随位置镜像
    // （左颗图标在前、右颗文字在前，图标始终落在胶囊外侧）
    confirmAtEnd: Boolean = false,
    // 距屏幕顶端：默认 = 全 app 统一的稳定状态栏高度（LocalStatusBarHeight，见
    // ui.theme/StableWindowInsets.kt）；要钉成固定值时显式传 Dp
    topInset: Dp = Dp.Unspecified,
    imeBehavior: SheetImeBehavior = SheetImeBehavior.ContentScroll,
    // 共享 hazeState（可选）：给叠在本浮层之上的弹层做背景模糊时由宿主传入，见 KDoc；
    // null = 自建，供顶栏磨砂（开关开启时）与钉底槽弹出菜单
    hazeState: HazeState? = null,
    // 钉底槽的渐变兜底：false = 槽内不画（内容随 AnimatedVisibility 进出场时由调用方自绘，
    // 渐变才能跟着一起滑入滑出，而不是在非编辑态常驻一条底部薄纱）
    bottomScrim: Boolean = true,
    bottomContent: (@Composable () -> Unit)? = null,
    // 可选：把内部滚动列的 ScrollState 交给宿主（AI 对话浮层用它做「新消息自动滚到
    // 底部」）。null = 不需要；只在挂载后回调一次，既有调用零变化
    onScrollStateReady: ((ScrollState) -> Unit)? = null,
    // 卡片背景层（可选）：铺满整张卡片（含顶栏盖住的区域），画在 Surface 之上、滚动内容
    // 与顶栏之下，随 SheetShape 裁剪。本层自身不裁剪——内容可越过它的边界绘制。需要与
    // 内容列对齐时用 [TopBarHeight] 自行偏移（顶栏最后组合，仍盖在其上）。
    // null = 无背景层（现状）
    backgroundContent: (@Composable BoxScope.() -> Unit)? = null,
    // 内容覆盖槽（可选，lazy 内容模式专用）：渲染在滚动容器之后、顶栏之下——同 Box 内
    // 且在 LazyImeScrollHost 追踪作用域内，外置输入条（拾光搜索框）既可安全接
    // [LocalOverlayContentHazeState] 玻璃采样，又经 imeFieldTracking 参与键盘让位
    // 与收起回滚（钉顶条位置随列表滚动变化，tracker 的换算对它同样成立）。
    // 槽内容自行 align / offset 定位、不随内容滚动；需要与顶栏底缘轻微叠压时，由槽内容
    // 自行用 `zIndex` 抬到顶栏之上（默认层序仍是滚动容器之后、顶栏之下）。null = 无覆盖层（现状）
    contentOverlay: (@Composable BoxScope.() -> Unit)? = null,
    // lazy 内容模式（可选，见 KDoc）：非 null 时整张卡片的滚动内容改为 LazyColumn，
    // content 不再参与组合；调用方在该模式内自行声明 item / stickyHeader。
    // 模式在单个浮层实例内固定，禁止运行时在 Column 与 LazyColumn 之间切换
    //（切换即重写 Haze 采样源结构，见 KDoc 的 Haze 约束）
    lazyContent: (LazyListScope.() -> Unit)? = null,
    // lazy 模式使用的列表状态：调用方需要读 layoutInfo（如 sticky 搜索条的钉住偏移）时
    // 自行创建并传入；null = 容器内部 rememberLazyListState()。非 lazy 模式忽略
    lazyState: LazyListState? = null,
    // 内容列的作用域由卡片内的 SheetScrollHost 显式转交（那里不在 Column 的接收者作用域里）。
    // lazy 模式下不使用（有默认空实现，只用于让 lazy 调用点省略尾随 lambda）
    content: @Composable ColumnScope.() -> Unit = {},
) {
    // 采样源状态：调用方传入共享 hazeState 则复用（叠层弹窗同源采样），否则自建
    val sheetHazeState = hazeState ?: rememberHazeState()
    // 顶栏两侧按钮的材质：当前材质为玻璃 / 磨砂（含 API 31+ 门控）时下发采样状态——
    // 玻璃与磨砂都由 glassSurface 按有效材质出底，普通材质回退实心底
    // （指尖光斑 / Q弹按压三材质共用，边光仅玻璃 / 磨砂，不随采样状态关闭）。采样源 = 滚动内容列（hazeSource 与顶栏磨砂同源，
    // 同一份采样只录一次）；按钮在顶栏层、不在采样节点内，材质不会照见自己。
    val materialButtonsEnabled = currentMaterialMode() != MaterialMode.Plain
    val glassButtonHazeState = if (materialButtonsEnabled) sheetHazeState else null
    val scrollState = rememberScrollState()
    // 显式过滚动实例：顶栏渐进模糊要把过滚动（内容不足一屏时整块橡皮筋上推）也算进
    // 内容进入顶栏下方的有效位移，再交给内容列的 rubberBandVerticalScroll / RubberBandLazyColumn
    val overscrollEffect = rememberOffsetOverscrollEffect()
    // B5：内容列用户滚动信号——打开中的弹层菜单（非 focusable 不消费外部触摸）据此收起，
    // 避免锚点行滚走后菜单停在冻结的窗口坐标上
    val menuScrollSignal = remember { MenuScrollSignal() }
    // 滚动列的 ScrollState 交给宿主（对话浮层自动滚底等）；一次性回调，重组不重发。
    // lazy 内容模式没有 ScrollState，不回调（调用方改传 lazyState 自行持有列表状态）。
    // key 用布尔而不是 lambda 实例：lazyContent 每次重组都是新 lambda，不能反复触发回调；
    // 回调本体走 rememberUpdatedState，收到最新实例但不作为 key
    val isLazyMode = lazyContent != null
    val currentOnScrollStateReady by rememberUpdatedState(onScrollStateReady)
    LaunchedEffect(isLazyMode) {
        if (!isLazyMode) currentOnScrollStateReady?.invoke(scrollState)
    }
    val density = LocalDensity.current
    // lazy 内容模式的列表状态上提到容器层：顶栏渐进模糊要读它的滚动进度。
    // 模式在单个浮层实例内固定（见 KDoc），条件 remember 的结构稳定
    val resolvedLazyState = if (isLazyMode) lazyState ?: rememberLazyListState() else null
    // 顶栏渐进模糊进度（0..1）：内容滚入顶栏下方才渐显，静止在顶部不挂 Haze。
    // 非 lazy 模式内容列首项是 TopBarHeight 占位、lazy 模式由 contentPadding 留出同样
    // 高度，滚动量本身就是「已进入顶栏下方」的有效位移，无需再扣空隙；内容不足一屏时
    // 列表滚不动，向上拉动走橡皮筋过滚动（currentOffset.y 为负）把整块内容拉进顶栏下方，
    // 用「滚动量 − 过滚动偏移」并入口径（向下过滚动为正会抵消，不会误触发）。
    // 派生 State 在 Style 块 / 绘制期读取，滚动不触发重组
    val topBarBlurFadePx = with(density) { TopBarBlurFadeDistance.toPx() }
    val topBarBlurProgressState = remember(
        scrollState,
        resolvedLazyState,
        overscrollEffect,
        topBarBlurFadePx,
    ) {
        derivedStateOf {
            val overscrollPx = overscrollEffect.currentOffset.y
            val lazyList = resolvedLazyState
            if (lazyList != null) {
                if (lazyList.firstVisibleItemIndex == 0) {
                    topBarBlurProgress(
                        lazyList.firstVisibleItemScrollOffset - overscrollPx,
                        topBarBlurFadePx,
                    )
                } else {
                    1f
                }
            } else {
                topBarBlurProgress(
                    scrollState.value - overscrollPx,
                    topBarBlurFadePx,
                )
            }
        }
    }
    // 距屏幕顶端 = 全 app 统一的稳定状态栏高度（见 ui.theme 的 ProvideStableWindowInsets：
    // 跨应用转场 / 小窗期间不跟随系统栏高度瞬变，避免浮层上下跳）；调用方显式传 topInset
    // 时用传入值。键盘弹起仍不改变浮层位置——让位只发生在滚动内容末尾
    val resolvedTopInset = if (topInset != Dp.Unspecified) topInset else LocalStatusBarHeight.current
    // 内容让位键盘：尾部余量取 IME **超出导航栏**的高度（导航区由下面的底部留白承担，
    // 不双计）。让位挂在滚动内容末尾而非容器上——容器的位置与高度因此不随键盘变化。
    // 键盘收起时余量按 TailReserveMillis 缩回（rememberTailReserveState）：它只降低滚动上限，
    // 停在底部的滚动值随之回落；「滚回弹起前的位置」是 ImeScrollTracker 另一条同拍动画。
    // imeInsets 对象只在组合期取一次，逐帧变化的底部高度由 rememberTailReserveState 在
    // snapshotFlow 里读取——IME 动画期间不触发本组件重组
    val imeInsets = WindowInsets.ime
    // 键盘终值高度（动画期间不变）：只给「把输入框滚到键盘上方」的自动滚动当换算输入
    val imeTargetBottomPx = rememberImeTargetInsetPx()
    val navBottomPx = with(density) { LocalNavigationBarHeight.current.roundToPx() }
    val imeVisible = when (imeBehavior) {
        SheetImeBehavior.ContentScroll -> rememberImeVisible()
        SheetImeBehavior.IgnoreIme -> false
    }
    // 键盘超出导航栏的高度：内容尾部要额外撑出来的余量（滚动范围不够时靠下的输入框滚不上来）
    val tailReserve = rememberTailReserveState(
        target = { (imeInsets.getBottom(density) - navBottomPx).coerceAtLeast(0) },
        imeVisible = imeVisible,
        // 菜单弹层在场（含退场）期间暂缓回落：回落尾段内容从「可滚」翻回「不可滚」——
        // rubberBandVerticalScroll 的修饰符链现已恒定（不再随可滚性翻转增删节点，
        // 见 Overscroll.kt），保留暂缓是为了菜单打开期间内容不滚回、锚点不漂移
        //（原崩溃史 2026-11-12 AI 服务商菜单 RenderThread SIGSEGV 见该文件 KDoc）
        holdCollapse = menuScrollSignal.menuShown,
    )
    // 底部留白只放导航栏：键盘让位由下方 TailReserveSpacer（动画值）承担，**只出现一次**。
    // 这里若再算一次 tailReservePx，键盘在场时尾部空白会多出整整一个 IME 高度——
    // 滚动范围过大，AI 对话滚到底会看到大片空白，末条还会被顶到顶栏后面。
    val bottomInsetDp = with(density) { navBottomPx.toDp() }
    // 滚动视口尺寸与位置：键盘让位与「输入框滚到键盘上方」的换算依据（滚动列被
    // fillMaxSize 撑满卡片，量它与量视口等价）。位置取滚动列自身在根坐标系里的 y——
    // 滚动列自己的放置位置不随其内容滚动而变，是内容坐标系的稳定原点。
    // 收进 State 对象：只在布局阶段写，宿主只在副作用 / 布局回调里读，不进组合
    val viewport = remember { SheetViewportState() }

    // 点空白处收起（无涟漪）
    val scrimInteraction = remember { MutableInteractionSource() }
    // 吃掉落在卡片上的点击，避免穿透到遮罩把浮层关掉（卡内控件的消费优先）
    val cardInteraction = remember { MutableInteractionSource() }

    // ——— 进出场与拖拽共用一条进度：0 = 完全显示，1 = 完全滑出屏幕下方 ———
    // 拖拽直接改写它（跟手），浮层位移与遮罩透明度都从它派生，各段动画之间天然连续
    val hiddenFraction = remember { Animatable(1f) }
    // 拖拽的权威目标值：增量在事件线程上同步累加（不走协程），snapTo 只负责把它画出来。
    // 松手时以它为准——Animatable 的值可能落后（末帧 snapTo 还在排队），拿它判断阈值、
    // 回弹前先落地，回弹起点才与松手时的视觉位置严格一致
    var dragTargetFraction by remember { mutableFloatStateOf(0f) }
    // ——— 半屏展开轴（halfScreenEnabled 才参与手势与布局）：0 = 半屏，1 = 全屏 ———
    // 与 hiddenFraction 同款模式：拖拽跟手 snapTo，吸附/回落动画共用一条进度，两档间
    // （含松手吸附途中）再次拖拽都从当前值接续。inset 插值只在布局阶段读它（不进重组）
    val expandFraction = remember { Animatable(0f) }
    // 展开轴的权威目标值：语义与 dragTargetFraction 相同（事件线程累加、松手以它判阈值）
    var expandTargetFraction by remember { mutableFloatStateOf(0f) }
    // 拖拽起手时展开轴的值：松手判定「净位移是否过阈值」「回哪一档」的基准
    //（起手在半屏侧看上滑量、全屏侧看下拉量——阈值只对想去的方向有意义）
    var gestureStartExpandFraction by remember { mutableFloatStateOf(0f) }
    // 可用高度 = 父约束总高 − 状态栏，由定位 Box 的 layout 修饰符在布局阶段写入（写同值
    // 不触发任何重组/重布局），只被手势回调（事件线程）读取换算展开行程，不进组合
    var usableHeightPx by remember { mutableIntStateOf(0) }
    // 展开行程（px）= 可用高度一半 = 半屏 ↔ 全屏的顶边位移差；未量到布局前钳 1 防除零
    fun expandTravelPx(): Float = (usableHeightPx / 2).coerceAtLeast(1).toFloat()
    // 滑动全程 = 浮层自身高度；layout 先于 draw 测出，首帧不会闪现在最终位置
    var travelPx by remember { mutableIntStateOf(0) }
    // 已决定关闭（收场动画可能被中途拖拽打断，打断后松手要能续播而不是卡死在半路）
    var exiting by remember { mutableStateOf(false) }
    // 关闭已受理：出场期间面板仍在组合里，确认/顶栏动作/遮罩的二次点击一律不放行
    //（防双击「确认」把新建课程存两次）；表单校验失败不会置位，修正后还能再点确认
    var closeRequested by remember { mutableStateOf(false) }
    // 拖拽进行中（起手 → 松手后的吸附 / 收场动画接管前）：动画期 Haze 降档的判据之一。
    // 松手后不立即清零——吸附分支在 animateTo 返回后清、收场分支由 runExit 开头清，
    // 避免松手与动画之间闪一帧 Balanced 触发多余的材质重解析
    var dragging by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val scrimColor = MaterialTheme.colorScheme.scrim
    val dismissVelocityPx = with(density) { DragDismissVelocity.toPx() }
    // 全屏态浮层顶边 inset（px，= resolvedTopInset）：半屏态顶边 inset = 它 + 可用高度一半，
    // 浮层恰占下半屏；展开行程 = 两档 inset 之差 = 可用高度一半，见布局分叉与手势换算
    val statusBarPx = with(density) { resolvedTopInset.roundToPx() }

    // 收场动画本体：从当前进度继续滑到全隐（拖拽中断后重入，也是从当前位置接着走）。
    // 半屏浮层轻快来去：出场用独立的 HalfScreenExitMillis，比全屏浮层短一拍
    suspend fun runExit() {
        // 拖拽关闭时 dragging 保持到这一刻：先清拖拽态再起收场动画（animateTo 同步置
        // isRunning），动画期 Haze 降档不中断
        dragging = false
        val exitMillis = if (halfScreenEnabled) Motion.HalfScreenExitMillis else Motion.SheetExitMillis
        hiddenFraction.animateTo(1f, tween(exitMillis, easing = Motion.Overlay))
        onDismissed()
    }

    // 开始收场：幂等。可见性驱动的关闭（调用方清状态）与拖拽关闭最终都汇到这里
    fun beginExit() {
        if (exiting) return
        exiting = true
        closeRequested = true
        keyboard?.hide()
        scope.launch { runExit() }
    }

    // 打开滑入 / 关闭滑出；关闭入口全部汇到 beginExit，调用方只负责清状态。
    // 半屏浮层轻快来去：进场用独立的 HalfScreenEnterMillis，比全屏浮层短一档
    LaunchedEffect(visible) {
        if (visible) {
            exiting = false
            closeRequested = false
            // 半屏展开轴同步归零：半屏起步进场，也清掉上次在场期间遗留的展开态（snapTo
            // 无动画，进场本身已经是一条完整滑入曲线，复位不该再叠一段）
            expandFraction.snapTo(0f)
            expandTargetFraction = 0f
            val enterMillis = if (halfScreenEnabled) Motion.HalfScreenEnterMillis else Motion.SheetEnterMillis
            hiddenFraction.animateTo(0f, tween(enterMillis, easing = Motion.Overlay))
        } else {
            beginExit()
        }
    }

    // 被覆盖后退：0 = 正常位，1 = 后退到位。调用方在同一帧翻转上层的 visible 与本层的
    // covered → 两层同帧启动同曲线：上层滑入 ↔ 本层后退（400ms）、上层滑出 ↔ 本层回位（340ms）
    val coveredFraction = remember { Animatable(0f) }
    LaunchedEffect(covered) {
        coveredFraction.animateTo(
            if (covered) 1f else 0f,
            tween(
                if (covered) Motion.SheetEnterMillis else Motion.SheetExitMillis,
                easing = Motion.Overlay,
            ),
        )
    }

    // 顶栏整条可拖拽：跟手改写进度；松手超过位移/速度阈值 → 分派目标档位（关闭/半屏/全屏）。
    // 拖拽与顶栏按钮点击互不干扰（点击不产生滑动位移）
    //
    // snapTo 瞄向绝对目标值而非「当前值 + 增量」：每个 snapTo 在 Animatable 的互斥锁上
    // 会等帧落地、也可能被下一个动画抢占，增量式写法一旦被抢占，那截位移就永久丢失；
    // 绝对目标值自愈——无论前面丢了多少帧，后面的 snapTo 一律补齐到最新目标
    //
    // 半屏启用时是三档连续模型：一次手势内的位移沿「当前可达轴」顺序消耗——上滑先把
    // hidden 轴跟手归零（入场/回弹途中起手也连续接续），归零后的剩余量推进展开轴；下拉
    // 先回收展开轴（全屏 → 半屏），触底后的剩余量才进 hidden 轴。两轴行程不同（hidden 轴
    // = 浮层自身高度，展开轴 = 可用高度一半），逐帧残差按各自行程折算回 px 再进下一轴
    val dragSnap = remember { DragSnapSlot() }
    val dragState = rememberDraggableState { delta ->
        if (halfScreenEnabled && !exiting) {
            var remaining = delta
            if (remaining < 0) {
                // 上滑：hidden 轴先跟手归零，把已消耗的量换回 px
                if (dragTargetFraction > 0f) {
                    val travel = travelPx.coerceAtLeast(1).toFloat()
                    val consumed = minOf(dragTargetFraction, -remaining / travel)
                    dragTargetFraction -= consumed
                    remaining += consumed * travel
                }
                // 已在显示位（hidden = 0）：剩余上滑推进展开轴（半屏 → 全屏，钳在 1）
                if (remaining < 0f) {
                    expandTargetFraction =
                        (expandTargetFraction - remaining / expandTravelPx()).coerceIn(0f, 1f)
                }
            } else {
                // 下拉：展开轴先回收（全屏/途中 → 半屏），触底后的剩余量进 hidden 轴
                if (expandTargetFraction > 0f) {
                    val consumed = minOf(expandTargetFraction, remaining / expandTravelPx())
                    expandTargetFraction -= consumed
                    remaining -= consumed * expandTravelPx()
                }
                if (remaining > 0f) {
                    dragTargetFraction =
                        (dragTargetFraction + remaining / travelPx.coerceAtLeast(1)).coerceIn(0f, 1f)
                }
            }
        } else {
            // 单轴路径（未启用半屏 / 收场途中）：既有行为，保持原样
            dragTargetFraction = (dragTargetFraction + delta / travelPx.coerceAtLeast(1)).coerceIn(0f, 1f)
        }
        // 跟手 snapTo 合并：事件线程只改写权威目标值，同一个协程循环把最新目标落地。
        // 动画进行中（互斥锁被占）时事件仍会连续到达——原来每个事件都 launch 一个协程
        // 排队，合并后同一时刻至多一个协程，且永远只落最新目标（绝对目标值自愈）
        if (dragSnap.job?.isActive != true) {
            dragSnap.job = scope.launch {
                while (true) {
                    val hiddenTarget = dragTargetFraction
                    val expandTarget = expandTargetFraction
                    val dualAxis = halfScreenEnabled && !exiting
                    hiddenFraction.snapTo(hiddenTarget)
                    if (dualAxis) expandFraction.snapTo(expandTarget)
                    if (hiddenTarget == dragTargetFraction &&
                        (!dualAxis || expandTarget == expandTargetFraction)
                    ) {
                        break
                    }
                }
            }
        }
    }
    val topBarDragModifier = Modifier.draggable(
        orientation = Orientation.Vertical,
        state = dragState,
        // 每次拖拽起步都把目标值重新对齐到当前真实进度：上次回弹/回落动画可能还没播完就
        // 再次拖拽、或入场动画进行中就开拖，从这里接续才不会跳；展开轴同样对齐，并记录
        // 起手档位（松手判定「净位移是否过阈值」与「回哪一档」的基准）
        onDragStarted = {
            dragTargetFraction = hiddenFraction.value
            gestureStartExpandFraction = expandFraction.value
            expandTargetFraction = expandFraction.value
            dragging = true
        },
        onDragStopped = { velocity ->
            scope.launch {
                // 先把松手位置精确落地再分派：拖拽期间的末帧 snapTo 可能还在等帧排队，
                // 直接启动后续动画会把它抢占掉——回弹/收场就会从落后一截的旧位置起跳
                hiddenFraction.snapTo(dragTargetFraction)
                expandFraction.snapTo(expandTargetFraction)
                when {
                    // 收场途中被拖拽打断：从当前位置续播收场
                    exiting -> runExit()
                    // 展开轴在场（半屏启用、松手时轴值非 0）：甩势优先定档，位移阈值兜底
                    // 慢松手——起手在半屏侧看上滑量、全屏侧看下拉量（阈值只对想去的方向
                    // 有意义，与关闭轴同一手感）。吸附/回落与 hidden 回弹同一颗 Motion.settle
                    // 弹簧；展开轴的 fraction 正方向 = 浮层上移 = 上滑，与 velocity（上滑为
                    // 负）符号相反，换算初速要取反才能顺甩势收
                    halfScreenEnabled && expandTargetFraction > 0f -> {
                        val fromHalf = gestureStartExpandFraction < 0.5f
                        val expandTo = when {
                            velocity <= -dismissVelocityPx -> 1f
                            velocity >= dismissVelocityPx -> 0f
                            fromHalf &&
                                expandTargetFraction >= gestureStartExpandFraction + DragExpandFraction -> 1f
                            !fromHalf &&
                                expandTargetFraction <= gestureStartExpandFraction - DragExpandFraction -> 0f
                            else -> if (fromHalf) 0f else 1f
                        }
                        expandFraction.animateTo(
                            expandTo,
                            Motion.settle(1f / expandTravelPx()),
                            initialVelocity = -velocity / expandTravelPx(),
                        )
                        dragging = false
                    }
                    // 下拉关闭被禁用（编辑态拦成「退出编辑」的场景）：超阈值也走回弹，
                    // 不置 closeRequested、不回调——否则闸门落下却没人真的关浮层，整层卡死
                    dragDismissEnabled &&
                        (dragTargetFraction >= DragDismissFraction || velocity >= dismissVelocityPx) -> {
                        // 请求关闭后 dragging 保持为 true，由收场动画的 runExit 开头清零：
                        // 松手到收场动画起跑之间不闪一帧 Balanced（材质不重复重解析）
                        if (!closeRequested) {
                            closeRequested = true
                            onDismiss()
                        }
                    }
                    else -> {
                        // 松手回弹归位：无过冲弹簧（ui.motion 的 Motion.settle）。
                        // 带上松手速度（px/s → 比例/s）让弹簧顺着甩势收，而不是瞬间停住再反向；
                        // 进度不为负，向上甩出的负速度钳成 0（回弹起点在 0 时保持原位不动）。
                        // 可见阈值取「不足一像素」的比例值：阈值决定末帧吸附幅度（≈1.4×阈值），
                        // 默认 0.01 在「浮层高度比例」单位下 ≈ 30px，回弹尾段会肉眼可见地窜一下
                        hiddenFraction.animateTo(
                            0f,
                            Motion.settle(1f / travelPx.coerceAtLeast(1)),
                            initialVelocity = velocity.coerceAtLeast(0f) / travelPx.coerceAtLeast(1),
                        )
                        dragging = false
                    }
                }
            }
        },
    )

    // 出场期间面板还在组合里：顶栏动作与确认按钮都过一遍闸门，防二次触发
    val guardedRightAction = rightAction.copy(
        onClick = { if (!closeRequested) rightAction.onClick() },
    )

    Box(modifier = modifier.fillMaxSize()) {
        // 遮罩独立成兄弟层：透明度走 graphicsLayer 的 alpha 属性动画（同 FadeOverlayDialog），
        // hiddenFraction 逐帧变化只更新 RenderNode 属性、不重新录制遮罩绘制，绘制失效也
        // 止于本层，不再沿无 layer 的父链上溯把整页层（含 Haze 采样源）连带重录。
        // 遮罩随进度压暗：完全显示时用 scrim 色自带的透明度（强度已按深浅模式烘进
        // 色值，此处不再叠加），拖拽下拉/滑出时跟手变淡到全透明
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
        // 浮层定位 Box：距顶 inset 随展开轴在「状态栏 ↔ 可用高度中点」之间插值（半屏启用时）。
        // 插值在布局阶段读取（Modifier.layout 的 lambda 里读 State 只触发重布局，不重组），
        // 拖拽/吸附动画期间零重组；测量约束随 inset 同步收缩——浮层高度真正变化，滚动内容
        // 与钉底槽随高度正确重排，下面 onSizeChanged 量得的 travelPx（= 浮层自身高度）自动
        // 跟随，拖拽/退场的滑出距离在两档下都正确。未启用半屏时走原 padding 路径，inset
        // 恒定，行为与既有浮层完全一致
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (halfScreenEnabled) {
                        Modifier.layout { measurable, constraints ->
                            // 可用高度 = 父约束总高 − 状态栏：半屏 = 可用区域下半，
                            // 顶边钉在「状态栏下方可用区中点」，浮层恰为全屏高的一半；
                            // 展开行程 = 可用高度一半，与手势换算共用同一基准
                            usableHeightPx = constraints.maxHeight - statusBarPx
                            val inset = lerp(
                                statusBarPx + usableHeightPx / 2f,
                                statusBarPx.toFloat(),
                                expandFraction.value,
                            ).roundToInt()
                            // 语义同 padding(top)：max/min 都减 inset（min 钳 0、max 钳到
                            // ≥ min），约束保持合法；自身尺寸回报不变（全屏高），graphicsLayer
                            // 的滑出位移坐标系不受影响，遮罩也留在原地
                            val childMinHeight = (constraints.minHeight - inset).coerceAtLeast(0)
                            val childMaxHeight = (constraints.maxHeight - inset)
                                .coerceAtLeast(childMinHeight)
                            val placeable = measurable.measure(
                                constraints.copy(minHeight = childMinHeight, maxHeight = childMaxHeight),
                            )
                            layout(constraints.maxWidth, constraints.maxHeight) {
                                placeable.placeRelative(0, inset)
                            }
                        }
                    } else {
                        Modifier.padding(top = resolvedTopInset)
                    },
                )
                .onSizeChanged { travelPx = it.height }
                // 滑动位移只打在浮层这层：遮罩留在原地，卡片连阴影带顶栏遮罩一起动
                .graphicsLayer {
                    translationY = hiddenFraction.value * travelPx
                    // 被上层盖住时后退：等比缩小、底边中心为锚（底边不离屏，顶边随之后退）；
                    // scale = 1 时 transformOrigin 无效果，未叠层场景恒等、零变化
                    val scale = 1f - (1f - CoveredCardScale) * coveredFraction.value
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 1f)
                },
        ) {
            // 浮层位移 / 缩放（入场、收场、叠放后退、拖拽）期间 Haze 效果降到 Performance 档，
            // 静止恢复 Balanced：只影响动画中的采样分辨率，静止画面与既有观感逐像素一致
            HazeMotionPerformanceScope(
                active = {
                    dragging ||
                        hiddenFraction.isRunning ||
                        coveredFraction.isRunning ||
                        expandFraction.isRunning
                },
            ) {
                Surface(
                    modifier = Modifier
                        .fillMaxSize()
                        // 投影画在 graphicsLayer 上而非 Surface 的 shadowElevation——后者不暴露
                        // 投影颜色；32dp 撑开模糊半径，spot/ambientShadowColor 统一按 shadowAlpha
                        // 压透明度（同 SheetPillButton 的大柔影做法）
                        .graphicsLayer {
                            shape = SheetShape
                            clip = true
                            shadowElevation = 32.dp.toPx()
                            spotShadowColor = Color.Black.copy(alpha = shadowAlpha)
                            ambientShadowColor = Color.Black.copy(alpha = shadowAlpha)
                        }
                        .clickable(
                            interactionSource = cardInteraction,
                            indication = null,
                            onClick = {},
                        ),
                    shape = SheetShape,
                    color = MaterialTheme.colorScheme.background,
                ) {
                    // 卡内滚动内容启用 iOS 式橡皮筋 overscroll（ui.motion 的 ProvideOverscroll）：
                    // 滚到顶/底后继续拖动，内容整块被拉出边缘、越拉越硬，松手无过冲弹回；在边缘
                    // 直接甩动时拉出量与速度成正比。平移露出的是 Surface 同色底（background），
                    // 且被 SheetShape 圆角裁剪收敛在卡内，边缘处看不出破绽。顶栏下拉关闭走的是
                    // draggable 手势、不属于本作用域的滚动容器，与 overscroll 互不干扰
                    val cardBackground = MaterialTheme.colorScheme.background
                    ProvideOverscroll {
                        Box {
                            // 卡片底色采样源：底色画在采样源内侧（Haze 只录节点内侧内容），否则
                            // 卡片间隙在滚动源里是透明像素——弹层玻璃卡（输出 α 跟随采样 α）在
                            // 那里整块透明、露出卡壳的 surface 灰底。只有存在卡片背景层（光场夹在
                            // 底色与内容之间）时才单独成源垫在最下层，合成序与真实层序
                            //（底色 → 光场 → 内容）一致；无背景层时底色并入滚动源（见
                            // scrollSourceModifier），合成结果逐像素一致，还少一张全卡源与一次回放
                            if (backgroundContent != null) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .hazeSource(sheetHazeState)
                                        .background(cardBackground),
                                )
                            }
                            // 卡片背景层：铺满整张卡片（含顶栏盖住的区域），本层不裁剪；
                            // 顶栏最后组合仍盖在其上，内容列的 12dp 页边距不作用于本层。
                            // 同时下发卡片采样状态：背景层里的光场等装饰可挂同一 hazeSource，
                            // 与滚动内容一起被玻璃 / 磨砂采到（AiChatOverlay 的思考光场）
                            backgroundContent?.let { background ->
                                CompositionLocalProvider(
                                    LocalOverlayContentHazeState provides glassButtonHazeState,
                                ) {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        background()
                                    }
                                }
                            }
                            // 采样源 / 视口量取 / 菜单滚动信号在两种滚动容器上完全同款：
                            // 挂的是同一个节点身份（Haze 源不随列表实现变化），只有滚动实现不同。
                            // hazeSource 喂顶栏磨砂（开关开启时）、上层弹窗背景模糊、钉底槽
                            // 弹出菜单磨砂，以及顶栏两颗玻璃按钮——全 app 玻璃同一套采样输入。
                            // 视口尺寸与位置在布局阶段量取（滚动列被 fillMaxSize 撑满卡片，
                            // 量它与量视口等价），收进 SheetViewportState 供键盘让位换算读取。
                            // 菜单滚动信号挂在滚动节点外侧：用户滚动内容列 → 打开中的弹层菜单收起（B5）
                            val scrollSourceModifier = Modifier
                                .fillMaxSize()
                                .hazeSource(sheetHazeState)
                                // 无卡片背景层时把底色画进滚动源内侧（hazeSource 之后、滚动修饰符
                                // 之前：底色不随内容滚动、不吃 overscroll 位移，只随卡面被采进同一
                                // 张快照层）：卡片间隙采样 α 恒为 1，与「独立底色源 + 滚动内容源」
                                // 的合成结果逐像素一致，每次重绘少回放一张全卡源
                                .then(
                                    if (backgroundContent == null) {
                                        Modifier.background(cardBackground)
                                    } else {
                                        Modifier
                                    },
                                )
                                .onGloballyPositioned { coordinates ->
                                    viewport.topInRootPx = coordinates.positionInRoot().y.toInt()
                                    viewport.heightPx = coordinates.size.height
                                }
                                .menuScrollDismiss(menuScrollSignal)

                            if (lazyContent != null) {
                                // lazy 内容模式：整张卡片内只有这一个 LazyColumn 滚动容器
                                //（不再叠任何 verticalScroll）。顶部留白/尾部余量折算成
                                // contentPadding，滚动范围与列模式逐像素一致
                                val lazyListState = requireNotNull(resolvedLazyState)
                                // 键盘余量在 LazyColumn 测量期经 calculateBottomPadding 读取：
                                // 内距实例保持不变，逐帧余量变化只触发列表重测量、不重组浮层
                                val contentPadding = remember(bottomInsetDp, density, tailReserve) {
                                    object : PaddingValues {
                                        override fun calculateLeftPadding(
                                            layoutDirection: LayoutDirection,
                                        ): Dp = PageHorizontalSpacing

                                        override fun calculateRightPadding(
                                            layoutDirection: LayoutDirection,
                                        ): Dp = PageHorizontalSpacing

                                        override fun calculateTopPadding(): Dp = TopBarHeight

                                        override fun calculateBottomPadding(): Dp =
                                            bottomInsetDp + SheetBottomSlack +
                                                with(density) { tailReserve.px.toDp() }
                                    }
                                }
                                LazyImeScrollHost(
                                    enabled = imeBehavior == SheetImeBehavior.ContentScroll,
                                    state = lazyListState,
                                    viewport = viewport,
                                    // 终值而不是逐帧值：自动滚动的 effect 才不会每帧重启
                                    imeTargetInsetPx = imeTargetBottomPx,
                                    imeVisible = imeVisible,
                                    // 列表顶部被顶栏盖住的高度：可见区从顶栏下缘开始
                                    topInsetPx = with(density) { TopBarHeight.roundToPx() },
                                ) {
                                    CompositionLocalProvider(
                                        LocalMenuScrollSignal provides menuScrollSignal,
                                    ) {
                                        RubberBandLazyColumn(
                                            modifier = scrollSourceModifier
                                                // 点空白（卡片间隙/留白/尾部余量）取消聚焦收起键盘
                                                .clearFocusOnTap(),
                                            state = lazyListState,
                                            contentPadding = contentPadding,
                                            overscrollEffect = overscrollEffect,
                                            content = lazyContent,
                                        )
                                        // 内容覆盖槽：滚动容器之后、顶栏之前（同 Box 内），
                                        // 且在 LazyImeScrollHost 的追踪作用域内——外置输入条
                                        // 的 imeFieldTracking 由此接回键盘让位与收起回滚
                                        //（钉顶条的位移随列表滚动变化，tracker 对它同样成立）
                                        contentOverlay?.let { overlay ->
                                            CompositionLocalProvider(
                                                LocalOverlayContentHazeState provides glassButtonHazeState,
                                            ) {
                                                overlay()
                                            }
                                        }
                                    }
                                }
                            } else {
                                Column(
                                    modifier = scrollSourceModifier
                                        // 橡皮筋增强版 verticalScroll：内容不足一屏（如课程详情等
                                        // 短浮层）时也能拉出橡皮筋（ui.motion 的 rubberBandVerticalScroll）
                                        .rubberBandVerticalScroll(scrollState, overscrollEffect)
                                        // 点空白（卡片间隙/留白/尾部余量）取消聚焦收起键盘：
                                        // SheetTextField / SheetTextArea 一族的通用宿主行为
                                        .clearFocusOnTap()
                                        // 横向边距 = 设置页同款页边距（PageHorizontalSpacing），卡片宽度与设置页一致
                                        .padding(horizontal = PageHorizontalSpacing),
                                ) {
                                    // 为叠在上方的顶栏留位；滚动后内容进入顶栏区域，被遮罩淡出或磨砂模糊
                                    Spacer(Modifier.height(TopBarHeight))
                                    // 键盘弹起时把正在编辑的输入框滚到键盘上方、收起后把内容滚回原位。
                                    // 不理会键盘的浮层（IgnoreIme）不接线：字段照旧只渲染
                                    // 同时下发菜单滚动信号：内容里的弹层菜单在用户滚动时收起（B5）
                                    CompositionLocalProvider(
                                        LocalMenuScrollSignal provides menuScrollSignal,
                                    ) {
                                        SheetScrollHost(
                                            enabled = imeBehavior == SheetImeBehavior.ContentScroll,
                                            scrollState = scrollState,
                                            viewport = viewport,
                                            // 终值而不是逐帧值：自动滚动的 effect 才不会每帧重启
                                            imeTargetInsetPx = imeTargetBottomPx,
                                            imeVisible = imeVisible,
                                            // 滚动列顶部被顶栏盖住的高度：可见区从顶栏下缘开始，
                                            // 高输入框的上缘对齐必须让开这一截（P3-1）
                                            topInsetPx = with(density) { TopBarHeight.roundToPx() },
                                            // 滚动列本体的接收者：这里正处在 Column 的接收者作用域里
                                            scope = this,
                                            content = content,
                                        )
                                    }
                                    // 尾部余量 = 导航栏 + 可调滚动余量；键盘让位不在这里
                                    Spacer(Modifier.height(bottomInsetDp + SheetBottomSlack))
                                    // 键盘弹起时额外撑出的那一截（收起键盘按 TailReserveMillis
                                    // 缩回）：在本浮层内容列内这是**唯一**一处键盘让位（AI 钉底槽
                                    // 用 imePadding，BottomSelectSheet 自己算整卡抬升）。
                                    // 缩回只减小滚动上限：停在底部的列表随之回落；其他滚动位置
                                    // 由 ImeScrollTracker 的「滚回原位」同拍动画负责，不是不动
                                    TailReserveSpacer(tailReserve)
                                }
                            }
                            OverlaySheetTopBar(
                                title = title,
                                confirmLabel = confirmLabel,
                                confirmEnabled = confirmEnabled,
                                confirmIcon = confirmIcon,
                                confirmIconSize = confirmIconSize,
                                confirmContainerColor = confirmContainerColor,
                                confirmContentColor = confirmContentColor,
                                onConfirm = { if (!closeRequested && confirmEnabled) onConfirm() },
                                rightAction = guardedRightAction,
                                confirmAtEnd = confirmAtEnd,
                                hazeState = sheetHazeState,
                                buttonHazeState = glassButtonHazeState,
                                blurProgress = topBarBlurProgressState,
                                dragModifier = topBarDragModifier,
                                // 顶栏空白/标题也属于「卡片留白」：点击清焦收键盘
                                //（与内容列的 clearFocusOnTap 一致；拖拽越过触摸阈值时
                                // 点击检测自动取消，不影响下拉关闭）；清焦/手势只盖顶栏
                                // 本体（TopBarHeight），不随模糊下探多盖一截挡住下方内容点击
                                modifier = Modifier.align(Alignment.TopCenter),
                            )
                            // 钉底内容槽（可选）：渐变兜底让滚动内容从其下淡出，导航栏留白由 inset 吃掉。
                            // bottomScrim = false 时容器退化为纯钉底定位：渐变/导航栏留白/12-24 内距
                            // 整体由槽内容自理——钉底规格要随进出场动画整体移动时（编辑态底栏），
                            // 调用方把这三样包进自己的动画层里，渐变才不会在动画之外常驻或断层
                            // 钉底渐变笔刷随主题底色 remember：原实现每次重组都新建一笔 Brush
                            val bottomScrimColor = MaterialTheme.colorScheme.background
                            val bottomScrimBrush = remember(bottomScrimColor) {
                                Brush.verticalGradient(
                                    listOf(
                                        bottomScrimColor.copy(alpha = 0f),
                                        bottomScrimColor.copy(alpha = 0.92f),
                                    ),
                                )
                            }
                            bottomContent?.let { slot ->
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .fillMaxWidth()
                                        // 钉底槽空白点击清焦只跟「容器自绘规格」走（bottomScrim）：
                                        // bottomScrim = false 时槽的整块外部规格（含 AI 光场 headroom
                                        // 这类透明留白）由调用方自持，这里不能再整块挂 clickable——
                                        // 槽在 z 序上盖住滚动列，Compose 命中测试对重叠兄弟默认只把
                                        // 事件派给最上层命中节点（不共享），从槽矩形内起手的手势到不了
                                        // 消息列的 verticalScroll，表现为「上下滑动有时失效」。
                                        // 空白点击清焦由背后内容列内置的 clearFocusOnTap 兜住。
                                        .then(
                                            if (bottomScrim) {
                                                Modifier
                                                    .clearFocusOnTap()
                                                    .background(bottomScrimBrush)
                                                    .windowInsetsPadding(LocalNavigationBarInsets.current)
                                                    .padding(top = 12.dp, bottom = 24.dp)
                                            } else {
                                                Modifier
                                            },
                                        ),
                                ) {
                                    // 钉底槽与顶栏共用同一采样源：槽内玻璃按钮（输入栏 / 发送球 /
                                    // 地址栏）与槽内弹出菜单都读这一个状态，玻璃 / 磨砂各自门控
                                    CompositionLocalProvider(
                                        LocalOverlayBottomHazeState provides sheetHazeState,
                                        // 钉底槽里的弹层菜单（AI 附件菜单）同样接滚动即收起（B5）
                                        LocalMenuScrollSignal provides menuScrollSignal,
                                    ) {
                                        slot()
                                    }
                                }
                            }
                            // 顶缘光束：把玻璃边光的观感搬到卡片顶边（见 effect 的
                            // glassTopEdgeLight）——加色、光色由玻璃染纱向白混合、窄亮线 + 宽软晕，
                            // 中心最亮、整条顶边都有光，两端沿 36dp 圆角的弧线散尽，读作「一束光
                            // 打在浮层顶边上」。必须是本层最后一张卡片子层：顶栏顶段不透明
                            // （渐变遮罩；磨砂路径为满强度模糊的顶段），画在顶栏之下会被盖掉。空内容、
                            // 无指针输入，不参与命中测试，压在顶栏胶囊之外的那一截也不挡点击。
                            Box(
                                modifier = Modifier
                                    .matchParentSize()
                                    .glassTopEdgeLight(shape = SheetShape),
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 顶栏标题行：两侧胶囊 + 居中标题（[OverlaySheet] 与 [BottomSelectSheet] 共用）。
 *
 * 标题在两侧胶囊之间的可用宽度内自动缩小字号：默认取 `MaterialTheme.freshTextStyles.topBarTitle`
 * 的字号（20sp），放不下时按 [FreshTextTokens.sheetTitleAutoSizeStep] 逐档缩到
 * [FreshTextTokens.sheetTitleMinFontSize]，仍放不下再省略号截断——长英文标题不会压住两侧胶囊。
 * 位置优先保持整行居中（短标题与既有布局一致），只有居中会碰到胶囊时才在两侧胶囊之间的
 * 可用区间内让位。
 */
@Composable
internal fun SheetTopBarTitleRow(
    title: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val titleStyle = MaterialTheme.freshTextStyles.topBarTitle
    val titleAutoSize = remember(titleStyle.fontSize) {
        TextAutoSize.StepBased(
            minFontSize = FreshTextTokens.sheetTitleMinFontSize,
            maxFontSize = titleStyle.fontSize,
            stepSize = FreshTextTokens.sheetTitleAutoSizeStep,
        )
    }
    Layout(
        modifier = modifier,
        content = {
            if (leading != null) leading() else Spacer(Modifier)
            Text(
                text = title,
                style = titleStyle,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                autoSize = titleAutoSize,
            )
            if (trailing != null) trailing() else Spacer(Modifier)
        },
    ) { measurables, constraints ->
        val gapPx = TopBarTitleButtonGap.roundToPx()
        val buttonConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val leadingPlaceable = measurables[0].measure(buttonConstraints)
        val trailingPlaceable = measurables[2].measure(buttonConstraints)
        val availableTitleWidth = (
            constraints.maxWidth - leadingPlaceable.width - trailingPlaceable.width - gapPx * 2
            ).coerceAtLeast(0)
        val titlePlaceable = measurables[1].measure(
            constraints.copy(minWidth = 0, maxWidth = availableTitleWidth, minHeight = 0),
        )
        val rowHeight = maxOf(
            leadingPlaceable.height,
            titlePlaceable.height,
            trailingPlaceable.height,
        )
        layout(constraints.maxWidth, rowHeight) {
            leadingPlaceable.placeRelative(
                x = 0,
                y = (rowHeight - leadingPlaceable.height) / 2,
            )
            trailingPlaceable.placeRelative(
                x = constraints.maxWidth - trailingPlaceable.width,
                y = (rowHeight - trailingPlaceable.height) / 2,
            )
            // 标题优先整行居中；居中会碰到胶囊时在两侧胶囊之间的可用区间内让位
            val centeredX = (constraints.maxWidth - titlePlaceable.width) / 2
            val minX = leadingPlaceable.width + gapPx
            val maxX = (
                constraints.maxWidth - trailingPlaceable.width - gapPx - titlePlaceable.width
                ).coerceAtLeast(minX)
            titlePlaceable.placeRelative(
                x = centeredX.coerceIn(minX, maxX),
                y = (rowHeight - titlePlaceable.height) / 2,
            )
        }
    }
}

/**
 * 顶栏：拖拽条 + 确认胶囊 + 居中标题 + 动作胶囊（默认左确认右动作，[confirmAtEnd] 时对调）。
 * 底材是纯 Haze 渐变模糊（只画 hazeBlur、不叠任何实色 / 渐变遮罩，1→0 渐变，tint 见
 * [hazeTopBarStyle]）：只在内容滚入顶栏下方（[blurProgress] > 0）后挂载并随进度渐显，
 * 静止在顶部时不挂 Haze、整条顶栏透明（背后就是卡片底色）。模糊绘制层单独成层并向下
 * 多画 [TopBarBlurOverhang]（不占布局、不顶起卡片内容），下拉手势区仍只覆盖 [TopBarHeight] 本体。
 * 按钮与标题画在底材之上保持清晰；整层被 Surface 裁进浮层圆角。
 * 整条顶栏是下拉关闭的手势区（[dragModifier] 挂垂直拖拽），按钮点击不受影响；两侧胶囊
 * 启用 [SheetPillButton] 的 `liquidDeform`（`claimDrag`）：拖拽胶囊时形变由胶囊接管，
 * 不会触发整条顶栏的下拉关闭。
 * [buttonHazeState] 非空时两侧胶囊改玻璃底（见 [SheetPillButton]）。
 */
@Composable
private fun OverlaySheetTopBar(
    title: String,
    confirmLabel: String?,
    confirmEnabled: Boolean = true,
    confirmIcon: ImageVector,
    confirmIconSize: Dp = 30.dp,
    confirmContainerColor: Color? = null,
    confirmContentColor: Color? = null,
    onConfirm: () -> Unit,
    rightAction: SheetTopAction,
    confirmAtEnd: Boolean = false,
    // 顶栏磨砂的采样源（与浮层内容列 / 钉底槽同源）
    hazeState: HazeState,
    buttonHazeState: HazeState? = null,
    // 顶栏渐进模糊进度（0..1）：内容滚入顶栏下方才渐显；0 时不挂 hazeBlur
    blurProgress: State<Float>,
    dragModifier: Modifier = Modifier,
    modifier: Modifier = Modifier,
) {
    // 玻璃染色后底材偏暗：primary 确认胶囊换玻璃前景色；白色玻璃动作胶囊沿用原内容色。
    // 确认不可用（如选择列表未勾选）时按项目置灰语义：白底 + negative 内容色。
    // 调用方覆盖配色时优先用覆盖值（如 AI 对话「对话」胶囊与「关闭」胶囊同款）
    val resolvedConfirmContainerColor = when {
        !confirmEnabled -> MaterialTheme.colorScheme.surface
        confirmContainerColor != null -> confirmContainerColor
        else -> MaterialTheme.colorScheme.primary
    }
    val resolvedConfirmContentColor = when {
        !confirmEnabled -> MaterialTheme.freshColors.negative
        confirmContentColor != null -> confirmContentColor
        buttonHazeState != null -> MaterialTheme.freshColors.onPrimaryGlass
        else -> MaterialTheme.colorScheme.onPrimary
    }
    val actionContentColor =
        if (buttonHazeState != null) rightAction.contentColorGlass else rightAction.contentColor
    // 纯渐变模糊：只在内容滚入顶栏下方后挂 Haze，进度 0（静止在顶部）不产生模糊开销，
    // 跨过 0 才重组一次挂载；进度变化由 Style 内的 State 读取，逐帧不重组。
    // 不叠同色实底 / 渐变遮罩——静止时整条顶栏透明（背后就是卡片底色），
    // 内容滚入后只由模糊层随进度渐显收边
    val hazeActive by remember(blurProgress) {
        derivedStateOf { blurProgress.value > 0f }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            // 外框高度含模糊下探量：只多出绘制区，不顶起卡片内容；手势层仍只盖顶栏本体
            .height(TopBarHeight + TopBarBlurOverhang),
    ) {
        // 背景模糊层单独成层：纯渐变模糊、不叠任何实色 / 渐变遮罩；向下多画
        // TopBarBlurOverhang（随外框高度自然延伸），静止在顶部（进度 0）不挂 Haze；
        // 不挂手势、不参与命中
        if (hazeActive) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TopBarHeight + TopBarBlurOverhang)
                    .hazeBlur(
                        input = hazeSources(hazeState),
                        style = hazeTopBarStyle(radius = 18.dp, opacity = blurProgress),
                    ),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .height(TopBarHeight)
                // 顶栏空白/标题属于「卡片留白」：点击清焦收键盘（与内容列一致）；
                // 只盖顶栏本体高度，下探的模糊区不拦截下方内容点击
                .clearFocusOnTap()
                .then(dragModifier),
        ) {
            // 拖拽小横条：提示整条顶栏可拖拽（手势区域为整条顶栏）。半屏启用（halfScreenEnabled）
            // 的浮层上它同时提示两个方向：上滑展开至全屏、下拉回落半屏/关闭
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .offset(y = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .width(40.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        // 把手色 = onPrimaryContainer：半透明深灰把手，深浅主题各自成立
                        .background(MaterialTheme.colorScheme.onPrimaryContainer),
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = TopBarRowHorizontalPadding,
                        end = TopBarRowHorizontalPadding,
                        top = 7.dp,
                    ),
            ) {
                val confirmButton: @Composable () -> Unit = {
                    SheetPillButton(
                        label = confirmLabel.orEmpty(),
                        icon = confirmIcon,
                        containerColor = resolvedConfirmContainerColor,
                        contentColor = resolvedConfirmContentColor,
                        modifier = Modifier.height(TopBarPillHeight),
                        iconSize = confirmIconSize,
                        // 图标始终落在胶囊外侧：确认在右时图标在后
                        iconAtEnd = confirmAtEnd,
                        enabled = confirmEnabled,
                        hazeState = buttonHazeState,
                        onClick = onConfirm,
                        // 顶栏胶囊：液态拖拽形变 + 拖拽时接管手势（不触发整层下拉）
                        liquidDeform = true,
                    )
                }
                val actionButton: @Composable () -> Unit = {
                    SheetPillButton(
                        label = rightAction.label,
                        icon = rightAction.icon,
                        containerColor = rightAction.containerColor,
                        contentColor = actionContentColor,
                        modifier = Modifier.height(TopBarPillHeight),
                        // 图标始终落在胶囊外侧：动作在右时图标在后、confirmAtEnd 在左时图标在前
                        iconAtEnd = confirmLabel == null || !confirmAtEnd,
                        hazeState = buttonHazeState,
                        onClick = rightAction.onClick,
                        // 顶栏胶囊：液态拖拽形变 + 拖拽时接管手势（不触发整层下拉）
                        liquidDeform = true,
                    )
                }
                // 两侧胶囊 + 居中标题：长标题（尤其英文）在胶囊之间放不下时自动缩小字号
                SheetTopBarTitleRow(
                    title = title,
                    modifier = Modifier.fillMaxWidth(),
                    leading = when {
                        // 仅动作胶囊：保持右位、文字在前图标在后
                        confirmLabel == null -> null
                        // 确认在右、动作（取消/删除）在左：图标排布随位置镜像
                        confirmAtEnd -> actionButton
                        else -> confirmButton
                    },
                    trailing = when {
                        confirmLabel == null -> actionButton
                        confirmAtEnd -> confirmButton
                        else -> actionButton
                    },
                )
            }
        }
    }
}

/**
 * 顶栏胶囊按钮。图标为「实心圆+镂空图形」，整体 tint 后即得设计稿效果（确认图标在前，
 *  取消/删除文字在前——见 [iconAtEnd]）；投影同设置页返回按钮的大柔影做法（形状为胶囊）；
 *  [iconSize] 独立控制图标大小（顶栏钮与底部常驻钮可各配各的）。
 *  按压反馈：三材质共用 Q弹按压放大 + 主体提亮（ui.motion 的 pressScale），按压放大固定
 *  1.10f（本组件统一值，顶栏与底部常驻钮一视同仁，不随全局默认）。
 *  [enabled] = false 时点击与按压反馈一并失效（点击源不派发即无反馈）；置灰颜色由调用方
 *  传 contentColor（如 theme 的 negative），组件不自动改色。
 *
 *  材质（[hazeState] 非空时按有效材质三态渲染）：玻璃 = Haze Glass 出底（采样内容裁进
 *  胶囊形状，表面叠 containerColor 染色）+ Q弹按压；磨砂 = 普通高斯模糊 + 同款染色；普通 =
 *  原实心底。指尖光斑与 Q弹按压三材质共用（边光仅玻璃 / 磨砂）。材质参数与回退统一收在 `effect/HazeGlass`
 *  （glassSurface / glassPressFeedback，全 app 同一套样式），本组件不自带材质常量。
 *  [hazeState] 由调用方下发（OverlaySheet 传浮层的采样状态），null（默认）= 原实现，
 *  底部常驻钮等调用点不受影响。
 *  [liquidDeform] 为 true 时接入液态拖拽形变回弹（独立 graphicsLayer，与按压缩放分层），
 *  并由同一条探针在拖过触摸阈值后接管位移——浮层顶栏的整条下拉关闭手势不会被触发
 *  （仅 OverlaySheet 顶栏胶囊开启；底部常驻钮默认 false）。
 */
@Composable
fun SheetPillButton(
    label: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconAtEnd: Boolean = false,
    iconSize: Dp = 30.dp,
    topPadding: Dp = 8.dp,
    bottomPadding: Dp = 8.dp,
    startPadding: Dp = 13.dp,  // 文字加宽宽度改这里，文字所在那侧的外边距比图标侧多 5dp（8+5）：图标在左(确认)加宽右侧，图标在右(删除/取消)加宽左侧
    endPadding: Dp = 8.dp,
    enabled: Boolean = true,
    hazeState: HazeState? = null,
    liquidDeform: Boolean = false,
) {
    // 按压态的唯一来源：glassPressFeedback/pressScale 与 clickable 共用（涟漪由按压反馈取代，故 clickable 不再要 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    // 三材质共用同一胶囊形状：kyant Capsule（Glass 轮廓精确裁切 + 光学圆弧近似）
    val pillShape = PillShape
    // 液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹。三材质共用
    val liquid = rememberLiquidGlassState()
    val deformOn = enabled && liquidDeform
    Row(
        modifier = modifier
            // 液态变形层：仅启用液态形变且可点时挂载（disabled 退回恒等、不影响布局）；
            // 单独一层 graphicsLayer，不与 pressScale 的按压缩放抢同一层
            .liquidGlassLayer(liquid, enabled = deformOn)
            // 三材质共用 Q弹按压放大（官方软弹簧果冻过冲 + 沿轮廓加色提亮）；
            // 封装见 effect/HazeGlass + motion；claimDrag：拖过阈值后由本探针接管位移，
            // 外层浮层顶栏的 draggable 看到已消费的 move 即取消起手（不拖走整层）
            .glassPressFeedback(
                interactionSource = pressInteraction,
                shape = pillShape,
                liquid = liquid,
                liquidDeform = deformOn,
                claimDrag = deformOn,
                enabled = enabled,
            )
            // 大柔影：高 shadowElevation 撑开模糊半径，低透明度阴影色压住存在感
            //（同设置页返回按钮的投影做法）
            .graphicsLayer {
                shape = pillShape
                clip = true
                shadowElevation = 45.dp.toPx()
                spotShadowColor = Color.Black.copy(alpha = 0.3f)
            }
            // 玻璃 / 磨砂由 Haze 出底（采样内容裁进胶囊形状，表面叠原色染色——
            // 按钮色相不变、透出材质感）；普通实心底，指尖光斑三材质共用、边光仅玻璃 / 磨砂。
            // 缩放会让采样跟着放大（无采样补偿），blur + 染色 + 1.10 小倍率下不可感知，
            // 全 app 材质按钮同一取舍
            .glassSurface(
                containerColor = containerColor,
                state = hazeState,
                shape = pillShape,
                // 指尖光斑：与按压放大共用同一颗 pressInteraction（绘制期读，不重组）
                lightOrigin = { liquid.light },
                spotStrength = { liquid.pressProgress },
                spotSpread = { liquid.spotSpread },
            )
            .clickable(
                interactionSource = pressInteraction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(
                start = if (iconAtEnd) startPadding else endPadding,
                end = if (iconAtEnd) endPadding else startPadding,
                top = topPadding,
                bottom = bottomPadding,
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        val iconComposable: @Composable () -> Unit = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(iconSize),
            )
        }
        if (!iconAtEnd) iconComposable()
        Text(
            text = label,
            style = MaterialTheme.freshTextStyles.pillButton,
            color = contentColor,
        )
        if (iconAtEnd) iconComposable()
    }
}
