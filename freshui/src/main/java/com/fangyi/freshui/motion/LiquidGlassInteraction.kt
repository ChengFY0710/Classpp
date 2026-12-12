package com.fangyi.freshui.motion

import androidx.compose.animation.core.animate
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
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

/**
 * 玻璃面一次「按住 → 拖动 → 松手」周期的状态机：按压进度、相对按下点的位移、指尖位置、
 * 变形锚点四组量都在这里；形变数学在 [liquidDeform]（纯函数、可单测）。
 *
 * 设计口径：
 * - **只在绘制阶段被读**（`graphicsLayer` / `drawWithContent`），不触发重组。宿主只持有
 *   实例、不读写字段，驱动的入口是内部的 press / move / release / reset；
 * - **门控收在 [rememberLiquidGlassState]**：关闭时四组量立即归零、不做优雅收尾，
 *   调用点不必各自分支；
 * - **拖动期不重设变形锚点**：锚点只在按下那一次写成卡面比例点（[deformOrigin]），
 *   卡面尺寸变化时物理点自动跟着走——逐帧重置会让变形每帧绕新点抖一下；
 * - **指尖位置严格跟手、松手不动**（[light]）：熄灭靠按压进度衰减与光斑扩散，
 *   指尖本身不做回弹，否则光斑会在抬手的瞬间往回窜。
 *
 * 位移与放大都有硬上限（[Motion.LiquidMaxScale] / [Motion.LiquidMaxTranslationDp]），
 * 钳在 [liquidDeform] 里：变形层外面还有左右上 16dp、下 48dp 的投影留白，超出就会被
 * 宿主窗口切边。
 */
@Stable
class LiquidGlassState internal constructor(private val scope: CoroutineScope) {

    /**
     * 按压进度与位移都只是「绘制期读的状态」，不是布局量：写在这里只让读它的
     * `graphicsLayer` / `drawWithContent` 失效，不引发重组。用状态 + [animate]
     * 而不是 `Animatable`：手势协程是受限挂起域，逐帧写必须是普通赋值。
     */
    private var press by mutableStateOf(0f)
    private var drag by mutableStateOf(Offset.Zero)

    /** 本轮按下的指尖起点（px）：拖动位移一律相对它算，抬起后保留到下一轮按下。 */
    private var pressPoint = Offset.Zero

    /** 本轮是否还在跟踪（按下 → 抬起 / 取消）之间：位移的有效性靠它判断。 */
    private var tracking = false

    private var pressJob: Job? = null
    private var settleJob: Job? = null

    private var lightPoint by mutableStateOf(Offset.Zero)
    private var originFraction by mutableStateOf(Offset.Zero)

    /**
     * 按压进度 0..1：按下快起（[Motion.LiquidPressInResponse]）、抬起慢灭
     * （[Motion.LiquidPressOutResponse]），临界阻尼、无过冲。
     */
    val pressProgress: Float get() = press

    /** 相对按下点的位移（px）：拖动期逐帧跟手，松手按 [Motion.LiquidDragSettleFloat] 过冲弹回零。 */
    val dragOffset: Offset get() = drag

    /** 指尖在卡面局部坐标系的位置（px）：严格跟手，松手原地不动。 */
    val light: Offset get() = lightPoint

    /**
     * 变形锚点的卡面比例点（0..1）：按下点。用比例而不是像素，卡面尺寸变化时锚点
     * 仍钉在同一个物理位置。
     */
    val deformOrigin: Offset get() = originFraction

    /**
     * 是否还有未归零的量（跟踪中 / 按压未灭 / 位移未回零）：变形层据此早退，
     * 静止时零成本空转。绘制阶段读，不触发重组。
     */
    val active: Boolean
        get() = tracking || press > 0f || drag != Offset.Zero

    /** 抬起那一刻的按压进度：扩散进度以它为起点，抬手瞬间不会突然跳大一圈。 */
    private var releasePress = 0f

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
     * 按下：记下指尖与锚点、位移清零、按压进度按进档弹簧鼓满。
     *
     * 全部量都是直接赋值（手势协程逐帧写，不起协程、不堆 launch）；弹簧另起协程跑，
     * 本函数立即返回，手势循环继续收事件。上一轮若还在播回弹，这里直接打断、从当前值
     * 接着走——快速连点不会把按压拖成两拍。
     */
    internal fun press(point: Offset, layoutSize: IntSize) {
        pressJob?.cancel()
        settleJob?.cancel()
        tracking = true
        releasePress = 0f
        pressPoint = point
        lightPoint = point
        if (layoutSize.width > 0 && layoutSize.height > 0) {
            originFraction = Offset(
                x = (point.x / layoutSize.width).coerceIn(0f, 1f),
                y = (point.y / layoutSize.height).coerceIn(0f, 1f),
            )
        }
        drag = Offset.Zero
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
     * 拖动：指尖位置逐帧跟手（不滞后再不插值），位移换算成「相对按下点」写进状态。
     * 非跟踪态忽略——手势层不必自己记状态。
     *
     * [deform] 传 false 表示这一帧的位移被内部滚动吃掉了：不拉伸，并把已有位移立刻收回
     * 零轴（指尖照样跟手）——否则长菜单滚动时会出现「内容在滚、卡在拉」的双重运动。
     */
    internal fun move(point: Offset, deform: Boolean = true) {
        if (!tracking) return
        lightPoint = point
        when {
            deform -> drag = point - pressPoint
            // 被滚动接管：只在还留着形变时收一次，滚动期间不逐帧空写
            drag != Offset.Zero -> drag = Offset.Zero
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
        val from = drag
        settleJob?.cancel()
        if (from == Offset.Zero) return
        settleJob = scope.launch {
            // 用进度弹簧（ζ = 0.5）驱动位移：进度越过 1 时位移越过零轴反向、再荡回来，
            // 过冲幅度与直接对位移做弹簧一致，且不必为「位移」单独建一个动画对象
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = Motion.LiquidDragSettleFloat,
            ) { progress, _ ->
                drag = from * (1f - progress)
            }
            drag = Offset.Zero
        }
    }

    /**
     * 立即清零（门控翻转：弹层退场、玻璃开关关闭）：四组量直接归到无效果值，不播收尾
     * 动画——退场期再跑变形会与进出场的缩放叠在同一画面上，出现「边退边歪」。
     * 纯赋值、非挂起，翻的那一帧就生效。
     */
    internal fun reset() {
        pressJob?.cancel()
        settleJob?.cancel()
        tracking = false
        releasePress = 0f
        pressPoint = Offset.Zero
        press = 0f
        drag = Offset.Zero
        lightPoint = Offset.Zero
        originFraction = Offset.Zero
    }
}

/**
 * 持有一次液态拖拽周期的状态。默认开启；[enabled] 传 false 时把已有形变立即清零
 * （门控口径见 [LiquidGlassState.reset]）。
 *
 * 只在 [enabled] 时挂手势的接线由宿主完成：关闭时全部量恒为无效果值，调用点不必分支。
 */
@Composable
fun rememberLiquidGlassState(enabled: Boolean = true): LiquidGlassState {
    val scope = rememberCoroutineScope()
    val state = remember(scope) { LiquidGlassState(scope) }
    LaunchedEffect(state, enabled) {
        if (!enabled) state.reset()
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
 * [deform] 传 false 时只保留指尖光斑、不做形变（内部可滚的宿主静态声明用；运行期
 * 被滚动吃掉的位移另由手势层逐帧判掉，见 [liquidGlassGesture]）。
 *
 * 全部量在绘制阶段读，不触发重组；两端点与幅度上限见 [liquidDeform]。
 */
fun Modifier.liquidGlassLayer(
    state: LiquidGlassState,
    enabled: Boolean = true,
    deform: Boolean = enabled,
): Modifier = graphicsLayer {
    val result = if (enabled && deform && state.active) {
        liquidDeform(
            size = size,
            pressProgress = state.pressProgress,
            drag = state.dragOffset,
            density = this,
        )
    } else {
        LiquidDeform.Identity
    }
    scaleX = result.scaleX
    scaleY = result.scaleY
    translationX = result.translationX
    translationY = result.translationY
    // 绕指尖变形：锚点是按下点的图层比例位置；未按下时退化为左上（缩放为 1，无影响）
    transformOrigin = TransformOrigin(state.deformOrigin.x, state.deformOrigin.y)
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
 * [deform] 传 false 时只跟手、不记位移（按钮 / 胶囊用：它们配 [glassPressFeedback]
 * 只显示边光与光斑，不做形变）。内部滚动吃掉位移时同样只跟手——长菜单滚动期间不会
 * 出现「内容在滚、卡在拉」的双重运动。
 */
internal fun Modifier.liquidGlassGesture(
    state: LiquidGlassState?,
    enabled: Boolean = true,
    deform: Boolean = true,
): Modifier {
    if (state == null || !enabled) return this
    return pointerInput(state, deform) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            try {
                state.press(down.position, size)
                while (true) {
                    val change = awaitPointerEvent(PointerEventPass.Final)
                        .changes
                        .firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) break
                    state.move(change.position, deform = deform && !change.isConsumed)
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

/**
 * 液态形变：按压鼓起 + 沿拖动方向各向异性拉伸 + `tanh` 阻尼位移。纯函数、无 Compose
 * 组合依赖，便于单测；[size] 传变形层尺寸（含投影留白），返回值直接写图层。
 *
 * 三段的量级都是「刚好能察觉」：
 * - **鼓起**：`pressLiftDp / 参考高度 × 按压进度`，参考高度是把卡高夹到
 *   [Motion.LiquidPressReferenceMin]～[Motion.LiquidPressReferenceMax]——200dp 高的卡
 *   约 +1%（读作被按凹，而不是变大），45dp 的胶囊约 +2.5%（明显但不到按钮按压的 1.15）；
 * - **拉伸**：`[Motion.LiquidStretchRatio] × 轴向位移 / 短边 × 长宽比惩罚`，拖满一个
 *   短边才 1.2%；`cos` / `sin` 取的是拖动方向上的投影，所以只有被拖的那一轴会胀；
 * - **位移**：`短边 × tanh([Motion.LiquidTranslationDamping] × 轴向位移 / 短边)`，渐近
 *   而非线性——拖再远也只在短边的 3%～10% 区间里收敛，卡片不会被真的拖走。
 *
 * 两项修正：
 * - **纵向参考长度随拖拽比例收缩到短边的 60%**（`1 − 0.4 × 拖拽比例`）：纵向拖起来
 *   时纵向拉伸比横向更明显，读作「被指尖往下拽」；
 * - **长宽比惩罚**：某轴方向与卡面短边方向偏差越大，该轴的拉伸被压得越狠（上限 0.97），
 *   天生细长的控件（胶囊）不会一拉就变成柱子；[aspectPenalty] 传 1f 直接关掉惩罚。
 *
 * 最后统一钳位：放大不超过 [Motion.LiquidMaxScale]、位移不超过
 * [Motion.LiquidMaxTranslationDp]（投影留白约束，见 [LiquidGlassState] 的说明）。
 *
 * @param size 变形层尺寸（含投影留白）
 * @param pressProgress 按压进度 0..1（超出按 0..1 处理）
 * @param drag 相对按下点的指针位移（px）
 * @param pressLiftDp 鼓起量（dp）；分母取夹过的参考高度，不直接取卡高
 * @param aspectPenalty 纵向惩罚的下限，长条控件传 1f 关闭；null = 用默认上限
 */
internal fun liquidDeform(
    size: Size,
    pressProgress: Float,
    drag: Offset,
    density: Density,
    pressLiftDp: Float = Motion.LiquidPressLiftDp,
    stretchRatio: Float = Motion.LiquidStretchRatio,
    translationDamping: Float = Motion.LiquidTranslationDamping,
    aspectPenalty: Float? = null,
): LiquidDeform {
    val shortSide = min(size.width, size.height)
    if (shortSide <= 0f) return LiquidDeform.Identity

    val maxTranslation = with(density) { Motion.LiquidMaxTranslationDp.dp.toPx() }
    val pressReference = with(density) {
        size.height.coerceIn(
            Motion.LiquidPressReferenceMin.toPx(),
            Motion.LiquidPressReferenceMax.toPx(),
        )
    }
    val lift = with(density) { pressLiftDp.dp.toPx() }
    val pressScale = 1f + lift / pressReference * pressProgress.coerceIn(0f, 1f)

    // 长宽比惩罚：横向按 w/h、纵向按 h/w，都封顶在 0.97；aspectPenalty 抬高纵向下限
    val aspectRatio = size.width / size.height
    val penaltyX = min(aspectRatio, LiquidAspectPenaltyCap)
    val penaltyY = max(min(1f / aspectRatio, LiquidAspectPenaltyCap), aspectPenalty ?: 0f)

    // 拉伸取拖动方向在两轴上的投影（cos / sin），未被拖的那一轴几乎不动
    val angle = atan2(drag.y, drag.x)
    val draggedRatio = (drag.getDistance() / shortSide).coerceIn(0f, 1f)
    val verticalReference = shortSide * (1f - LiquidVerticalRefShrink * draggedRatio)
    val scaleX = pressScale + stretchRatio * abs(cos(angle) * drag.x) / shortSide * penaltyX
    val scaleY = pressScale + stretchRatio * abs(sin(angle) * drag.y) / verticalReference * penaltyY

    val translationX = shortSide * tanh(translationDamping * drag.x / shortSide)
    val translationY = shortSide * tanh(translationDamping * drag.y / shortSide)

    return LiquidDeform(
        scaleX = min(scaleX, Motion.LiquidMaxScale),
        scaleY = min(scaleY, Motion.LiquidMaxScale),
        translationX = translationX.coerceIn(-maxTranslation, maxTranslation),
        translationY = translationY.coerceIn(-maxTranslation, maxTranslation),
    )
}

/** 长宽比惩罚的上限：任意一轴的惩罚都不高于 0.97（近似等比时只压 3%）。 */
private const val LiquidAspectPenaltyCap = 0.97f

/** 纵向参考长度的收缩幅度：拖满短边时参考长度收到短边的 60%，纵向拉伸更明显。 */
private const val LiquidVerticalRefShrink = 0.4f
