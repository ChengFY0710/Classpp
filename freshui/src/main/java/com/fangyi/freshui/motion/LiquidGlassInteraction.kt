package com.fangyi.freshui.motion

import androidx.compose.animation.core.AnimationSpec
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.tanh

/** 未提供宿主偏好时的默认软硬状态（标准手感）：静态单例，避免无 Provider 场景每次新建。 */
private val DefaultLiquidSoftnessState: State<Float> = mutableStateOf(Motion.LiquidSoftnessDefault)

/**
 * 液态拖拽与回弹的软硬程度（0 = 最硬、1 = 最软，默认 [Motion.LiquidSoftnessDefault] = 0.5
 * 即标准手感）：宿主在组合根部提供一个稳定的 `State<Float>`，组件只在绘制 / 手势阶段读
 * `.value`——滑杆连续拖动不会触发组件重组，下一次按下 / 拖动 / 回弹即按新档位生效。
 *
 * 软硬值同时驱动按压鼓起、拖动拉伸、位移渐近上限与松手回弹弹簧（映射见 [liquidTuning]，
 * 标准档 = 本文件上方的面板档 token 与 [Motion.LiquidDragSettleFloat]）；菜单卡
 * （PopupMenuPopup）与周数选择弹窗（WeekPickerCardShell）的液态形变、回弹与玻璃采样补偿
 * 都经 [rememberLiquidGlassState] 读取同一个值。三材质共用，不按材质门控；未提供
 * （预览、Web 画廊等）时为标准手感。
 */
public val LocalLiquidSoftness: ProvidableCompositionLocal<State<Float>> =
    staticCompositionLocalOf { DefaultLiquidSoftnessState }

/**
 * 玻璃面一次「按住 → 拖动 → 松手」周期的状态机：按压进度、相对按下点的位移、指尖位置、
 * 变形锚点四组量都在这里；形变数学在 [liquidDeform]（纯函数、可单测）。
 *
 * 设计口径：
 * - **只在绘制阶段被读**（`graphicsLayer` / `drawWithContent`），不触发重组。宿主只持有
 *   实例、不读写字段，驱动的入口是内部的 press / move / release / reset；
 * - **门控收在 [rememberLiquidGlassState]**（enabled + 系统「减少动态效果」）：关闭时
 *   四组量立即归零，且后续 press / move 一律忽略；三材质共用，不按材质模式门控；
 * - **软硬程度**（[LocalLiquidSoftness]）：形变参数（[liquidTuning]）与松手回弹弹簧都在
 *   读取时按当前软硬值解析，不缓存；标准档即面板档 token；
 * - **拖动期不重设变形锚点**：锚点在按下那一次写成手势节点坐标系下的 px 点
 *   （[deformOrigin]），由 [liquidGlassLayer] 叠上内容偏移再除以图层尺寸换算成
 *   `transformOrigin`——锚点存 px 而不是比例，是因为手势节点（内容区）与变形图层
 *   （内容 + 投影留白）不是同一个坐标系，比例点会被留白稀释；
 * - **指尖位置严格跟手、松手不动**（[light]）：熄灭靠按压进度衰减与光斑扩散，
 *   指尖本身不做回弹，否则光斑会在抬手的瞬间往回窜。
 *
 * 位移拆两截（[dragOffset] = 跟随 + 残余）：按下或拖动被滚动接管时都不硬清零，而是把
 * 当前值并进残余、交给 [Motion.LiquidResidualResponse] 的短弹簧平滑收掉。
 *
 * 位移与放大都有渐近上限（[Motion.LiquidMaxScale] / [Motion.LiquidMaxTranslationDp]），
 * 在 [liquidDeform] 里按 tanh 渐近曲线平滑趋近而非硬钳：变形层外面还有左右上 64dp、
 * 下 96dp 的投影留白，超出就会被宿主窗口切边。
 */
@Stable
class LiquidGlassState internal constructor(
    private val scope: CoroutineScope,
    /** 宿主软硬偏好（绘制 / 手势期读 `.value`，组合期不读：滑杆拖动不触发重组）。 */
    private val softness: State<Float>,
) {

    /**
     * 按压进度与位移都只是「绘制期读的状态」，不是布局量：写在这里只让读它的
     * `graphicsLayer` / `drawWithContent` 失效，不引发重组。用状态 + [animate]
     * 而不是 `Animatable`：手势协程是受限挂起域，逐帧写必须是普通赋值。
     * 两轴位移拆成浮点状态（[mutableFloatStateOf] 不装箱）：拖动 / 回弹逐帧改写
     * 不再每次都分配一个装箱的 Offset。
     */
    private var press by mutableFloatStateOf(0f)

    /** 指尖相对按下点的位移（px，分轴存储）：拖动期逐帧跟手，滚动接管后不再增长。 */
    private var followX by mutableFloatStateOf(0f)
    private var followY by mutableFloatStateOf(0f)

    /**
     * 正在弹簧收零的残余位移（px，分轴存储）：与 [followX] / [followY] 相加才是真正
     * 写进图层的位移。
     *
     * 拆分的原因：按下（打断上一轮回弹）与「拖动被滚动接管」都会让位移失去来源，
     * 硬清零会让卡片在一帧内跳回原点。改为把当前值并进残余、交给
     * [Motion.LiquidResidualResponse] 的短弹簧平滑收掉，接力点连续。
     */
    private var residualX by mutableFloatStateOf(0f)
    private var residualY by mutableFloatStateOf(0f)

    /** 本轮按下的指尖起点（px）：拖动位移一律相对它算，抬起后保留到下一轮按下。 */
    private var pressPoint = Offset.Zero

    /** 本轮是否还在跟踪（按下 → 抬起 / 取消）之间：位移的有效性靠它判断。 */
    private var tracking = false

    /**
     * 材质 / 减少动态效果门控（见 [rememberLiquidGlassState]）：关闭时 press / move 直接
     * 忽略、四组量归零。普通字段而不是状态——它只在事件入口读，不需要触发失效。
     */
    private var motionEnabled = true

    private var pressJob: Job? = null
    private var settleJob: Job? = null
    private var residualJob: Job? = null

    /** 指尖在卡面局部坐标系的位置（px，分轴存储，同位移不装箱）。 */
    private var lightX by mutableFloatStateOf(0f)
    private var lightY by mutableFloatStateOf(0f)

    /**
     * 按压进度 0..1：按下快起（[Motion.LiquidPressInResponse]）、抬起慢灭
     * （[Motion.LiquidPressOutResponse]），临界阻尼、无过冲。
     */
    val pressProgress: Float get() = press

    /** 相对按下点的位移（px）：拖动期逐帧跟手，松手按当前软硬档的回弹弹簧过冲弹回零。 */
    val dragOffset: Offset get() = Offset(followX + residualX, followY + residualY)

    /** 指尖在卡面局部坐标系的位置（px）：严格跟手，松手原地不动。 */
    val light: Offset get() = Offset(lightX, lightY)

    /**
     * 变形锚点：按下点在手势节点（内容区）坐标系下的 px 位置。存 px 而不是比例，
     * 由 [liquidGlassLayer] 叠上内容偏移后除以图层尺寸换算成 `transformOrigin`
     * ——两个坐标系不同（手势节点 = 内容区，图层 = 内容 + 投影留白），比例无法跨层复用。
     */
    val deformOrigin: Offset get() = pressPoint

    /**
     * 是否还有未归零的量（跟踪中 / 按压未灭 / 位移未回零）：变形层据此早退，
     * 静止时零成本空转。绘制阶段读，不触发重组。
     */
    val active: Boolean
        get() = tracking || press > 0f || followX != 0f || followY != 0f ||
            residualX != 0f || residualY != 0f

    /** 抬起那一刻的按压进度：扩散进度以它为起点，抬手瞬间不会突然跳大一圈。 */
    private var releasePress = 0f

    /**
     * 液态变形层最近一次绘制的尺寸与密度（[liquidGlassLayer] 绘制期记录）：玻璃采样补偿
     * （[PopupGlassCard] 的形状跟卡补偿）据此用同一份纯函数复算形变缩放。普通字段而非状态
     * ——形变期间层尺寸不变，布局期读到上一帧的值也是同一尺寸；只有层尺寸本身变化（窗口
     * 尺寸 / 菜单内容改高）时才晚一帧，而那种帧不会有正在进行的拖拽缩放。
     */
    private var deformLayerSize: Size = Size.Zero
    private var deformLayerDensity: Float = 1f

    /**
     * 松手后的光斑扩散进度 0..1：按住期间恒 0（光斑只随强度长大，按下瞬间不会由大缩
     * 到小），抬起后从 0 平滑走到 1（按抬起时的进度归一），绘制层据此把半径扩到约
     * 2.2 倍——抬手的余光散开，而不是原地收缩熄灭。
     */
    val spotSpread: Float
        get() = when {
            tracking || releasePress <= 0f -> 0f
            else -> ((releasePress - press) / releasePress).coerceIn(0f, 1f)
        }

    /**
     * 按下：记下指尖与锚点、按压进度按进档弹簧鼓满。
     *
     * 全部量都是直接赋值（手势协程逐帧写，不起协程、不堆 launch）；弹簧另起协程跑，
     * 本函数立即返回，手势循环继续收事件。上一轮若还在播回弹，这里直接打断、从当前值
     * 接着走——快速连点不会把按压拖成两拍。
     *
     * 位移**不清零**：上一轮残余原样保留、交给短弹簧继续收，[followX] / [followY] 归零，于是按下那
     * 一帧的总位移恰好等于残余（连续），卡片不会被拽回原点再重新拉。
     */
    internal fun press(point: Offset) {
        if (!motionEnabled) return
        pressJob?.cancel()
        settleJob?.cancel()
        tracking = true
        releasePress = 0f
        pressPoint = point
        lightX = point.x
        lightY = point.y
        followX = 0f
        followY = 0f
        decayResidual()
        pressJob = scope.launch {
            animate(
                initialValue = press,
                targetValue = 1f,
                animationSpec = Motion.liquidPressSpring(Motion.LiquidPressInResponse),
            ) { value, _ ->
                press = value
            }
        }
    }

    /**
     * 拖动：指尖位置逐帧跟手（不滞后、不插值），位移换算成「相对按下点」写进 [followX] / [followY]。
     * 非跟踪态忽略——手势层不必自己记状态。
     *
     * **[deform] 只用来关掉位移**（按钮 / 胶囊传 false：它们没有形变，只取指尖位置）。
     * 可形变的宿主（菜单卡）**整个按住期间都跟手**，哪怕内容列在滚、哪怕指尖已经滑出
     * 卡面——「手指还在，就一直被扯着」，绝不中途收回；只有真正抬起（[release]）才回弹。
     */
    internal fun move(point: Offset, deform: Boolean = true) {
        if (!motionEnabled || !tracking) return
        lightX = point.x
        lightY = point.y
        if (deform) {
            followX = point.x - pressPoint.x
            followY = point.y - pressPoint.y
        }
    }

    /**
     * 抬起与取消同一条收束：按压进度按灭档弹簧淡出、位移按回弹弹簧过冲弹回零。
     * 指尖位置不动——光斑靠按压进度熄灭，抬手瞬间原地散开。
     */
    internal fun release() {
        if (!tracking) return
        tracking = false
        releasePress = press
        pressJob?.cancel()
        pressJob = scope.launch {
            animate(
                initialValue = press,
                targetValue = 0f,
                animationSpec = Motion.liquidPressSpring(Motion.LiquidPressOutResponse),
            ) { value, _ ->
                press = value
            }
        }
        // 残余与跟随位移并成一截，交给同一条过冲弹簧收零（中途被再次按下则改由
        // [decayResidual] 的无过冲短弹簧接力，接力点连续）
        residualJob?.cancel()
        val fromX = residualX + followX
        val fromY = residualY + followY
        residualX = fromX
        residualY = fromY
        followX = 0f
        followY = 0f
        settleJob?.cancel()
        if (fromX == 0f && fromY == 0f) return
        settleJob = scope.launch {
            // 用进度弹簧（ζ < 1 的欠阻尼档）驱动位移：进度越过 1 时位移越过零轴反向、再荡
            // 回来，过冲幅度与直接对位移做弹簧一致，且不必为「位移」单独建一个动画对象；
            // 弹簧规格按当前软硬程度解析（标准档 = Motion.LiquidDragSettleFloat）
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tuning().settleSpec,
            ) { progress, _ ->
                val factor = 1f - progress
                residualX = fromX * factor
                residualY = fromY * factor
            }
            residualX = 0f
            residualY = 0f
        }
    }

    /**
     * 残余位移的短弹簧收零（无过冲）：按下打断回弹、或拖动被滚动接管时接力。从当前值
     * 起步，因此接力点连续；已归零则直接早退。
     */
    private fun decayResidual() {
        if (residualX == 0f && residualY == 0f) return
        residualJob?.cancel()
        val fromX = residualX
        val fromY = residualY
        residualJob = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = Motion.liquidPressSpring(Motion.LiquidResidualResponse),
            ) { progress, _ ->
                val factor = 1f - progress
                residualX = fromX * factor
                residualY = fromY * factor
            }
            residualX = 0f
            residualY = 0f
        }
    }

    /** 记录液态变形层的绘制尺寸与密度（[liquidGlassLayer] 绘制期调用，供 [currentDeform] 复算）。 */
    internal fun recordDeformLayer(size: Size, density: Float) {
        deformLayerSize = size
        deformLayerDensity = density
    }

    // 软硬档解析缓存与形变结果缓存：形变逐帧进行时同一帧内多处调用 currentDeform()
    // （变形层 + 玻璃采样补偿 + 圆角缩放），输入相同时复用同一结果，避免每处调用都
    // 重新解析 LiquidTuning（LiquidDeform / LiquidTuning 都是 data class 分配）
    private var cachedTuningKey = Float.NaN
    private var cachedTuning: LiquidTuning = LiquidTuning.Standard
    private var cachedDeformPress = Float.NaN
    private var cachedDeformDragX = Float.NaN
    private var cachedDeformDragY = Float.NaN
    private var cachedDeformWidth = Float.NaN
    private var cachedDeformHeight = Float.NaN
    private var cachedDeformDensity = Float.NaN
    private var cachedDeformSoftness = Float.NaN
    private var cachedDeformResult: LiquidDeform = LiquidDeform.Identity

    /** 当前软硬档解析出的手感参数：同一档位只解析一次，不逐帧分配 [LiquidTuning]。 */
    private fun tuning(): LiquidTuning {
        val raw = softness.value
        val key = if (raw.isNaN()) Motion.LiquidSoftnessDefault else raw.coerceIn(0f, 1f)
        if (key != cachedTuningKey) {
            cachedTuningKey = key
            cachedTuning = liquidTuning(key)
        }
        return cachedTuning
    }

    /**
     * 当前液态形变（布局 / 绘制期读，不重组）：按 [liquidGlassLayer] 最近记录的层尺寸与密度，
     * 用与外侧变形层同一份纯函数（[liquidDeform]）复算——两边同帧同值。未按下、已归零时
     * 直接返回 [LiquidDeform.Identity]。玻璃采样补偿据此反向抵消形变缩放，拖拽全程玻璃与
     * 真实背景 1:1（不被外层每帧缩放重采样，模糊不呼吸、不闪烁）。
     */
    internal fun currentDeform(): LiquidDeform {
        if (!active) return LiquidDeform.Identity
        val pressValue = press
        val dragX = followX + residualX
        val dragY = followY + residualY
        val rawSoftness = softness.value
        val softnessKey = if (rawSoftness.isNaN()) {
            Motion.LiquidSoftnessDefault
        } else {
            rawSoftness.coerceIn(0f, 1f)
        }
        val width = deformLayerSize.width
        val height = deformLayerSize.height
        if (cachedDeformPress == pressValue &&
            cachedDeformDragX == dragX &&
            cachedDeformDragY == dragY &&
            cachedDeformWidth == width &&
            cachedDeformHeight == height &&
            cachedDeformDensity == deformLayerDensity &&
            cachedDeformSoftness == softnessKey
        ) {
            return cachedDeformResult
        }
        val result = liquidDeform(
            size = deformLayerSize,
            pressProgress = pressValue,
            drag = Offset(dragX, dragY),
            density = Density(deformLayerDensity),
            tuning = tuning(),
        )
        cachedDeformPress = pressValue
        cachedDeformDragX = dragX
        cachedDeformDragY = dragY
        cachedDeformWidth = width
        cachedDeformHeight = height
        cachedDeformDensity = deformLayerDensity
        cachedDeformSoftness = softnessKey
        cachedDeformResult = result
        return result
    }

    /**
     * 按压 / 拖动 / 减少动态效果的总门控（见 [rememberLiquidGlassState]）。翻转时立即
     * 清零：关闭后再跑一帧效果会与进出场动画叠在同一画面上，出现「边退边歪」。
     */
    internal fun setMotionEnabled(enabled: Boolean) {
        if (motionEnabled == enabled) return
        motionEnabled = enabled
        if (!enabled) reset()
    }

    /**
     * 立即清零（门控翻转：弹层退场、玻璃开关关闭 / 系统关动画）：四组量直接归到无效果值，
     * 不播收尾动画。纯赋值、非挂起，翻的那一帧就生效。
     */
    internal fun reset() {
        pressJob?.cancel()
        settleJob?.cancel()
        residualJob?.cancel()
        tracking = false
        releasePress = 0f
        pressPoint = Offset.Zero
        press = 0f
        followX = 0f
        followY = 0f
        residualX = 0f
        residualY = 0f
        lightX = 0f
        lightY = 0f
    }
}

/**
 * 持有一次液态拖拽周期的状态。默认开启；[enabled] 传 false、或系统关闭动画
 * （开发者选项「动画程序时长缩放」归零、无障碍「移除动画」）时把已有形变立即清零、
 * 并让后续手势忽略（门控口径见 [LiquidGlassState.setMotionEnabled]）。
 *
 * 为什么还要看系统动画开关：Compose 的弹簧会随动画时长缩放一起被压成瞬时，但**位移
 * 幅度**不会因此消失——鼓起 / 拉伸 / 光斑扩散读作一帧跳变。装饰性位移必须自己门控，
 * 判定统一从 [rememberSystemAnimationsEnabled] 取（全 app 同一口径，见 SystemMotion）。
 *
 * 只在 [enabled] 时挂手势的接线由宿主完成：关闭时全部量恒为无效果值，调用点不必分支。
 */
@Composable
fun rememberLiquidGlassState(enabled: Boolean = true): LiquidGlassState {
    val scope = rememberCoroutineScope()
    // 只取稳定的 State 实例、不在组合期读 .value：软硬滑杆逐帧变化不会重组组件树
    val softness = LocalLiquidSoftness.current
    val state = remember(scope, softness) { LiquidGlassState(scope, softness) }
    val animationsEnabled = rememberSystemAnimationsEnabled()
    LaunchedEffect(state, enabled, animationsEnabled) {
        state.setMotionEnabled(enabled && animationsEnabled)
    }
    return state
}

/**
 * 液态变形图层（[LiquidGlassState] 的消费端）：把按压进度与位移换算成两轴缩放 + 两轴位移，
 * 写进**同一个** `graphicsLayer`——卡壳、柔影、内容、玻璃轮廓因此永远同步变形。
 *
 * 位置契约：
 * - 接在**投影留白之外**（`padding` 之前），整卡含柔影一起变换；
 * - 接在带 `clip` 的图层之前，放大不会被父级裁掉；
 * - 与进出场的缩放图层（如 `popupMotionScale`）**各占一层**：同层会互相覆盖，出现
 *   「边退边歪」。退场期由 [enabled] 立即归零，两层不会同时非恒等。
 *
 * [contentOffset]：手势节点（内容区）左上角在**本图层坐标系**里的偏移——即本图层之内、
 * 内容之外的那圈投影留白（菜单卡为左右上 64dp、下 96dp）。锚点是内容区 px 点，必须
 * 叠上这个偏移再除以图层尺寸才是本层的 `transformOrigin`；漏掉它，绕出来的点会比指尖
 * 偏一圈留白（底部最多 96dp），「绕指尖变形」就不是手指那个点。
 *
 * [deform] 传 false 时只保留指尖光斑、不做形变（内部可滚的宿主静态声明用；运行期
 * 被滚动吃掉的位移另由手势层逐帧判掉，见 [liquidGlassGesture]）。
 *
 * 全部量在绘制阶段读，不触发重组；两端点与幅度上限见 [liquidDeform]。绘制期同时把变形层
 * 尺寸 / 密度记入 [LiquidGlassState]：玻璃卡（[PopupGlassCard]）的形状跟卡补偿据此用同一份
 * 纯函数复算同一份形变缩放，拖拽全程玻璃采样与真实背景 1:1（不被外层缩放重采样）。
 *
 * [state] 为 null 时不挂图层（调用点不必分支，与 [liquidGlassGesture] 同口径）。
 */
fun Modifier.liquidGlassLayer(
    state: LiquidGlassState?,
    enabled: Boolean = true,
    deform: Boolean = enabled,
    contentOffset: DpOffset = DpOffset.Zero,
): Modifier {
    if (state == null) return this
    return graphicsLayer {
        // 记录层尺寸 / 密度：玻璃采样补偿（PopupGlassCard）按同一份纯函数复算形变缩放
        state.recordDeformLayer(size, density)
        val result = if (enabled && deform) {
            state.currentDeform()
        } else {
            LiquidDeform.Identity
        }
        scaleX = result.scaleX
        scaleY = result.scaleY
        translationX = result.translationX
        translationY = result.translationY
        // 绕指尖变形：内容区 px 点 → 叠上留白偏移 → 除以图层尺寸（未按下时缩放为 1，无影响）
        val anchor = state.deformOrigin
        transformOrigin = if (size.width > 0f && size.height > 0f) {
            TransformOrigin(
                pivotFractionX = ((contentOffset.x.toPx() + anchor.x) / size.width)
                    .coerceIn(0f, 1f),
                pivotFractionY = ((contentOffset.y.toPx() + anchor.y) / size.height)
                    .coerceIn(0f, 1f),
            )
        } else {
            TransformOrigin.Center
        }
    }
}

/**
 * 液态手势（只观察、不消费）：按下即起（无 touch slop）、逐帧报告指尖位置，抬起或取消
 * 时收束。挂在**卡片内容区**（或按钮本体），不是投影留白——留白上的按下本来就是
 * 「点外收起」，不该起液态。
 *
 * 三条硬约束（都为了不改变既有交互）：
 * - `awaitFirstDown(requireUnconsumed = false)`：行的点击已在 Main pass 消费 down，
 *   仍要能观察；
 * - 只读 `PointerEventPass.Final` 的位置，**绝不 `consume()`**：一旦消费，行点击、
 *   长按计时、点外收起、内部滚动全部失效；
 * - 只跟随第一根手指：多指时按 id 过滤，主指抬起即收束，不会跳到另一根手指上。
 *
 * **整个按住期间都不回弹**：内容列开始滚动、指尖滑出卡面和留白，都不中断这一轮——
 * 形状一直「被指尖扯着」，只有真正抬起（`!change.pressed`）才走回弹。中途收回（旧的
 * 「被滚动接管即收／硬归零」）会读作「手指还在，卡自己弹回去了」。
 * 位移与放大仍由 [liquidDeform] 的 tanh 渐近曲线收住（标准档渐近 ≤ 20dp、≤ 1.07），扯再远也不会把卡拖走。
 *
 * [deform] 传 false 时只跟手、不记位移；按钮 / 胶囊由 [pressScale] 的探针统一驱动
 * （同一条 `pointerInput`，见 [glassPressFeedback]），不必再挂本手势。
 *
 * 公开给宿主自有的大卡（如周数选择弹窗的周数网格）使用：库内只有
 * [com.fangyi.freshui.component.PopupMenuCard] 用到它；`state` 为 null 或不启用时不挂手势。
 */
fun Modifier.liquidGlassGesture(
    state: LiquidGlassState?,
    enabled: Boolean = true,
    deform: Boolean = true,
): Modifier {
    if (state == null || !enabled) return this
    return pointerInput(state, deform) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            try {
                state.press(down.position)
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final)
                        .changes
                        .firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    // 不判 isConsumed：内容列滚走不算松手，形变照常跟手（见 KDoc）
                    state.move(change.position, deform = deform)
                }
            } finally {
                // 抬起、取消、协程被取消走同一条收束（幂等）
                state.release()
            }
        }
    }
}

/**
 * 一次形变的四组图层参数：两轴缩放与两轴位移，直接写进同一个 `graphicsLayer`
 * （[androidx.compose.ui.graphics.graphicsLayer] 的 `scaleX` / `scaleY` /
 * `translationX` / `translationY`），不经过布局、不改尺寸。
 */
internal data class LiquidDeform(
    val scaleX: Float,
    val scaleY: Float,
    val translationX: Float,
    val translationY: Float,
) {
    companion object {
        /** 无变形：尺寸未量出、或各项进度都为 0 时直接用，避免调用点各写一份 1f / 0f。 */
        val Identity = LiquidDeform(scaleX = 1f, scaleY = 1f, translationX = 0f, translationY = 0f)
    }
}

/** 一次液态拖拽解析后的手感参数：形变公式与松手回弹弹簧共用同一份软硬档。 */
internal data class LiquidTuning(
    val pressLiftDp: Float,
    val stretchRatio: Float,
    val translationDamping: Float,
    val maxTranslationDp: Float,
    val maxScale: Float,
    val settleDampingRatio: Float,
    val settleStiffness: Float,
) {
    /** 松手回位进度弹簧：与 [Motion.LiquidDragSettleFloat] 同口径，阈值 0.001 让末帧吸附隐形。 */
    val settleSpec: AnimationSpec<Float>
        get() = spring(settleDampingRatio, settleStiffness, 0.001f)

    companion object {
        /** 标准手感（软硬值 [Motion.LiquidSoftnessDefault]）：面板档 token 原值。 */
        val Standard = LiquidTuning(
            pressLiftDp = Motion.LiquidPressLiftDp,
            stretchRatio = Motion.LiquidStretchRatio,
            translationDamping = Motion.LiquidTranslationDamping,
            maxTranslationDp = Motion.LiquidMaxTranslationDp,
            maxScale = Motion.LiquidMaxScale,
            settleDampingRatio = Motion.LiquidSettleDampingRatio,
            settleStiffness = Motion.LiquidSettleStiffness,
        )
    }
}

/**
 * 软硬值（0 最硬 … 1 最软）→ 手感参数：以 [Motion.LiquidSoftnessDefault] 为标准档分段
 * 线性插值——低于标准向硬端 [Motion.LiquidHardPressLiftDp] 等插值，高于标准向软端
 * [Motion.LiquidSoftPressLiftDp] 等插值；越界钳到 0..1，NaN 回退标准档。纯函数便于单测。
 */
internal fun liquidTuning(softness: Float): LiquidTuning {
    val s = if (softness.isNaN()) {
        Motion.LiquidSoftnessDefault
    } else {
        softness.coerceIn(0f, 1f)
    }
    return if (s <= Motion.LiquidSoftnessDefault) {
        val t = s / Motion.LiquidSoftnessDefault
        LiquidTuning(
            pressLiftDp = lerp(Motion.LiquidHardPressLiftDp, Motion.LiquidPressLiftDp, t),
            stretchRatio = lerp(Motion.LiquidHardStretchRatio, Motion.LiquidStretchRatio, t),
            translationDamping = lerp(
                Motion.LiquidHardTranslationDamping,
                Motion.LiquidTranslationDamping,
                t,
            ),
            maxTranslationDp = lerp(
                Motion.LiquidHardMaxTranslationDp,
                Motion.LiquidMaxTranslationDp,
                t,
            ),
            maxScale = lerp(Motion.LiquidHardMaxScale, Motion.LiquidMaxScale, t),
            settleDampingRatio = lerp(
                Motion.LiquidHardSettleDampingRatio,
                Motion.LiquidSettleDampingRatio,
                t,
            ),
            settleStiffness = lerp(
                Motion.LiquidHardSettleStiffness,
                Motion.LiquidSettleStiffness,
                t,
            ),
        )
    } else {
        val t = (s - Motion.LiquidSoftnessDefault) / (1f - Motion.LiquidSoftnessDefault)
        LiquidTuning(
            pressLiftDp = lerp(Motion.LiquidPressLiftDp, Motion.LiquidSoftPressLiftDp, t),
            stretchRatio = lerp(Motion.LiquidStretchRatio, Motion.LiquidSoftStretchRatio, t),
            translationDamping = lerp(
                Motion.LiquidTranslationDamping,
                Motion.LiquidSoftTranslationDamping,
                t,
            ),
            maxTranslationDp = lerp(
                Motion.LiquidMaxTranslationDp,
                Motion.LiquidSoftMaxTranslationDp,
                t,
            ),
            maxScale = lerp(Motion.LiquidMaxScale, Motion.LiquidSoftMaxScale, t),
            settleDampingRatio = lerp(
                Motion.LiquidSettleDampingRatio,
                Motion.LiquidSoftSettleDampingRatio,
                t,
            ),
            settleStiffness = lerp(
                Motion.LiquidSettleStiffness,
                Motion.LiquidSoftSettleStiffness,
                t,
            ),
        )
    }
}

private fun lerp(start: Float, stop: Float, fraction: Float): Float =
    start + (stop - start) * fraction

/**
 * 液态形变：按压鼓起 + 沿拖动方向各向异性拉伸 + `tanh` 阻尼位移 + tanh 渐近上限。纯函数、
 * 无 Compose 组合依赖，便于单测；[size] 传变形层尺寸（含投影留白），返回值直接写图层。
 *
 * 三段量级（按住 / 拖满一个短边时的典型量）：
 * - **鼓起**：`pressLiftDp / 参考高度 × 按压进度`，参考高度是把卡高夹到
 *   [Motion.LiquidPressReferenceMin]～[Motion.LiquidPressReferenceMax]——200dp 高的卡
 *   约 +1.7%，45dp 的矮控件约 +3.9%（明显但不到按钮按压的 1.15）；
 * - **拉伸**：`[Motion.LiquidStretchRatio] × 轴向位移 / 短边 × 长宽比惩罚`，拖满一个
 *   短边横向原始 +3.8%、纵向因参考长度收到 60% 更强；`cos` / `sin` 取的是拖动方向
 *   上的投影，所以只有被拖的那一轴会胀；
 * - **位移**：`[Motion.LiquidMaxTranslationDp] × tanh([Motion.LiquidTranslationDamping]
 *   × 轴向位移 / [Motion.LiquidMaxTranslationDp])`——小位移段近似线性跟手（斜率即阻尼），
 *   短边拖满约 12dp，继续拖还会缓增、渐近趋近 20dp 上限，绝不会突然停住。
 *
 * 两项修正：
 * - **纵向参考长度随拖拽比例收缩到短边的 60%**（`1 − 0.4 × 拖拽比例`）：纵向拖起来
 *   时纵向拉伸比横向更明显，读作「被指尖往下拽」；
 * - **长宽比惩罚**：某轴方向与卡面短边方向偏差越大，该轴的拉伸被压得越狠（上限 0.97），
 *   天生细长的控件（胶囊）不会一拉就变成柱子；[aspectPenalty] 传 1f 直接关掉惩罚。
 *
 * 上限走**渐近曲线**而不是硬钳位：放大增量与位移都按 `上限 × tanh(原始值 / 上限)` 收敛
 * ——小位移段与原始值同斜率，越接近上限涨得越慢但永不真正停住，没有硬钳位或软饱和
 * 拐点带来的「撞墙停顿」。上限分别取 `tuning.maxScale − 1` 与 `tuning.maxTranslationDp`
 * （默认 [LiquidTuning.Standard]，投影留白约束，见 [LiquidGlassState] 的说明）。
 *
 * @param size 变形层尺寸（含投影留白）
 * @param pressProgress 按压进度 0..1（超出按 0..1 处理）
 * @param drag 相对按下点的指针位移（px）
 * @param tuning 当前软硬档解析出的手感参数（默认标准档，见 [liquidTuning]）
 * @param aspectPenalty 纵向惩罚的下限，长条控件传 1f 关闭；null = 用默认上限
 */
internal fun liquidDeform(
    size: Size,
    pressProgress: Float,
    drag: Offset,
    density: Density,
    tuning: LiquidTuning = LiquidTuning.Standard,
    aspectPenalty: Float? = null,
): LiquidDeform {
    val shortSide = min(size.width, size.height)
    if (shortSide <= 0f) return LiquidDeform.Identity

    val maxTranslation = with(density) { tuning.maxTranslationDp.dp.toPx() }
    val pressReference = with(density) {
        size.height.coerceIn(
            Motion.LiquidPressReferenceMin.toPx(),
            Motion.LiquidPressReferenceMax.toPx(),
        )
    }
    val lift = with(density) { tuning.pressLiftDp.dp.toPx() }
    val pressLift = lift / pressReference * pressProgress.coerceIn(0f, 1f)

    // 长宽比惩罚：横向按 w/h、纵向按 h/w，都封顶在 0.97；aspectPenalty 抬高纵向下限
    val aspectRatio = size.width / size.height
    val penaltyX = min(aspectRatio, LiquidAspectPenaltyCap)
    val penaltyY = max(min(1f / aspectRatio, LiquidAspectPenaltyCap), aspectPenalty ?: 0f)

    // 拉伸取拖动方向在两轴上的投影（cos / sin），未被拖的那一轴几乎不动
    val angle = atan2(drag.y, drag.x)
    val draggedRatio = (drag.getDistance() / shortSide).coerceIn(0f, 1f)
    val verticalReference = shortSide * (1f - LiquidVerticalRefShrink * draggedRatio)
    val stretchRatio = tuning.stretchRatio
    val rawDeltaX = pressLift + stretchRatio * abs(cos(angle) * drag.x) / shortSide * penaltyX
    val rawDeltaY = pressLift + stretchRatio * abs(sin(angle) * drag.y) / verticalReference * penaltyY

    // 位移逐轴 tanh 渐近（局部斜率即阻尼系数），tanh 的尺度取渐近上限而非短边：
    // 小位移与参考口径一致，拖远后仍缓增、渐近趋近上限，不会在某个距离后骤然停住
    val translationDamping = tuning.translationDamping
    val translationX = maxTranslation * tanh(translationDamping * drag.x / maxTranslation)
    val translationY = maxTranslation * tanh(translationDamping * drag.y / maxTranslation)

    // 放大增量同样走 tanh 渐近：与原始增量同斜率起步，越接近渐近上限涨得越慢
    val maxScaleDelta = tuning.maxScale - 1f
    return LiquidDeform(
        scaleX = 1f + maxScaleDelta * tanh(rawDeltaX / maxScaleDelta),
        scaleY = 1f + maxScaleDelta * tanh(rawDeltaY / maxScaleDelta),
        translationX = translationX,
        translationY = translationY,
    )
}

/** 长宽比惩罚的上限：任意一轴的惩罚都不高于 0.97（近似等比时只压 3%）。 */
private const val LiquidAspectPenaltyCap = 0.97f

/** 纵向参考长度的收缩幅度：拖满短边时参考长度收到短边的 60%，纵向拉伸更明显。 */
private const val LiquidVerticalRefShrink = 0.4f
