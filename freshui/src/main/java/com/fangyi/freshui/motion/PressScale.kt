package com.fangyi.freshui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch

/**
 * Q弹按压放大 + 按压提亮（仿官方 Kyant0/AndroidLiquidGlass 的按压手感）：
 * 按下果冻式鼓到 [pressedScale]、沿轮廓加色白提亮，松手弹回原位。X/Y 两轴
 * 弹簧稍异阻尼，鼓起与回弹的过冲不同步——形状会先歪一下再弹正，像果冻一样颤，
 * 这就是「Q弹」的来源；单轴等比缩放出不来这个效果。
 *
 * 弹簧规格在官方 DampedDragAnimation 按压段（X spring(0.6, 250)、Y spring(0.7, 250)）
 * 基础上往 Q 调了一档：X 轴 spring(0.5, 250)（弹，过冲约 16%）、Y 轴 spring(0.65, 250)
 * （稍稳，过冲约 7%）。官方玻璃指示器的按压幅度是 78/56 ≈ 1.39，槽位里的组件
 * 建议 1.15 上下防压邻。
 *
 * 提亮层沿用 pressFeedback 的做法：加色白（BlendMode.Plus）沿组件轮廓叠加，
 * 全程不建合成层——子树向轮廓外溢出的投影不被裁断（rationale 见 pressFeedback
 * KDoc）；进度与 X 轴缩放共用同一颗弹簧，提亮跟着果冻节奏一起脉动。
 * [shade] 可切 [PressShade.Darken]（低透明度黑压暗）——白色底浅色模式下
 * 提亮物理上无感的替代方向。
 *
 * 与 [pressFeedback] 的关系：同一套「缩放 + 提亮」，只有缩放手感不同——
 * pressFeedback 是硬节奏（tween 上行 + Settle 回位），本效果是官方软弹簧
 * 果冻感。直接互相替换即可，不再需要叠加。
 *
 * 事件语义与 pressFeedback 基本一致：逐事件驱动（快速点按不丢按压，对标官方
 * RippleNode）。松手不等上行收敛——轮询到缩放鼓过目标值的瞬间，就把残余上行
 * 速度全部移交给回弹弹簧：弹簧过目标后的渐近微摆肉眼不可见，等它收敛再回弹，
 * 峰与回弹之间必然隔出空档（收尾还伴随吸附目标值、清零速度的一次停拍）；速度
 * 移交则峰照样鼓满、衔接处无接缝无回跳，快速点按也能看到完整的鼓起+回弹。
 *
 * **滑出边界不算松手**（仅 [holdOutsideBounds] 开启时生效）：clickable 在指尖
 * 移出组件边界的那一刻就发 `Cancel`，可手指还在屏上——照 Cancel 立刻回弹会读作
 * 「按着按着按钮自己缩了」。开启时另挂一条只观察、不消费的指针探针（[PressScaleDriver]），
 * 手指仍在屏上（含已滑出边界）期间按压保持鼓满；只有真正抬起、或位移被外层消费
 * （拖动被滚动抢走）才回弹，后者不等上行、列表起手不闪。
 *
 * 默认关闭：`Cancel` 一律立即回弹，行为与 [pressFeedback] 等价的「原语义」，也不挂
 * 探针（零额外指针开销）。这是刻意的门控口径——材质按钮统一经 [glassPressFeedback]
 * 传 true（三材质共用），直接调用 [pressScale] 的调用点保持原语义。
 *
 * [liquid]（可选）：把指尖高光的状态机交给**同一条指针探针**驱动——按下 / 逐帧位置 /
 * 抬起（含 stolen）都从这一份采样喂给 [LiquidGlassState]，不再另挂一条
 * `liquidGlassGesture`。两条探针并存时各跑一遍 `awaitEachGesture`，指针开销翻倍；
 * 更要紧的是「被滚动抢走」的判定会出现分歧（放大收了、光斑还在跟手）。材质按钮通过
 * [glassPressFeedback] 传它，禁用态传 null（否则禁用按钮也会亮一颗光斑）。
 *
 * [liquidDeform]（可选，仅 [liquid] 非空时生效）：为 true 时拖动位移写进液态形变
 * （整颗控件随指尖鼓起 / 拉伸 / 偏移 / 回弹，宿主须另挂 `liquidGlassLayer` 并留出溢出
 * 余量）；默认 false 只跟手不做形变（小按钮 / 胶囊不压邻的默认口径）。
 *
 * [claimDrag]（可选）：为 true 时本探针在拖过触摸阈值后接管（consume）位移，外层
 * `draggable`（如浮层顶栏下拉关闭）看到已消费的 move 即取消起手，整层不会被拖走；
 * 过阈值前不消费，点按 / 长按照常。默认 false：不消费，滚动父容器照常抢走（走 stolen
 * 立即回弹）。
 *
 * 用法：接在调用方自己的 modifier 链上，惯例位置与 pressFeedback 相同——
 * 带 clip 的图层之前（放大会被 clip 裁掉）：
 * ```
 * val press = remember { MutableInteractionSource() }
 * Box(
 *     Modifier
 *         .pressScale(press, PillShape, pressedScale = 1.2f)
 *         .background(…, PillShape)
 *         .clickable(interactionSource = press, indication = null, onClick = …),
 * )
 * ```
 */
@Composable
fun Modifier.pressScale(
    interactionSource: InteractionSource,
    shape: Shape,
    pressedScale: Float = DefaultPressedScale,
    shade: PressShade = PressShade.Brighten,
    holdOutsideBounds: Boolean = false,
    liquid: LiquidGlassState? = null,
    liquidDeform: Boolean = false,
    claimDrag: Boolean = false,
): Modifier {
    val scope = rememberCoroutineScope()
    val driver = remember(scope, holdOutsideBounds) {
        PressScaleDriver(scope, holdOutsideBounds)
    }
    // 事件收集协程的 key 不含 pressedScale：参数变化不重启收集，读取最新值走
    // rememberUpdatedState（否则按压放大被首次组合时的闭包冻结）
    val currentPressedScale by rememberUpdatedState(pressedScale)
    // 逐事件驱动（见 KDoc）：每个事件只做 Job 切换、不挂起——事件流（replay 0 +
    // 16 槽 DROP_OLDEST）不会积压，快速连点时最新事件立即生效
    LaunchedEffect(interactionSource, driver) {
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> driver.press(currentPressedScale)
                is PressInteraction.Release -> driver.release()
                // Cancel 不等于松手（见 KDoc）：指尖滑出边界也会发 Cancel，手指却还在
                // 屏上；是否真该收由 driver 结合指针探针判定（门控关闭时照旧立即回弹）
                is PressInteraction.Cancel -> driver.cancel()
                // Interaction 非密封（官方留的扩展点）：Hover/Focus/Drag 与按压无关
                else -> Unit
            }
        }
    }
    return this
        // 指针探针（holdOutsideBounds 或挂了液态时）：三条硬约束同 liquidGlassGesture——
        // requireUnconsumed = false（clickable 按下即消费这颗 down，仍要能观察）、
        // 只读 Final pass、绝不 consume，点击 / 长按 / 滚动照常。
        // **一条探针同时驱动两条反馈**：放大与指尖高光由同一份指针采样决定，滑出边界 /
        // 被滚动抢走的判定只有一处，不会出现「放大收了、光斑还亮着」。
        .then(
            if (holdOutsideBounds || liquid != null) {
                Modifier.pointerInput(driver, liquid, liquidDeform, claimDrag) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        driver.onPointerDown()
                        liquid?.press(down.position)
                        var stolen = false
                        var claimed = false
                        try {
                            while (true) {
                                // claimDrag：先在 Initial pass 判触摸阈值并接管（consume）位移——
                                // 消费对该事件后续所有 pass 生效：外层 draggable（如浮层顶栏
                                // 下拉关闭）在 Main pass 看到已消费的 move 即取消起手，整层不会被
                                // 拖走；本组件的 clickable 在 Main pass 同样看到已消费而取消点击。
                                // 过阈值前不消费，点按 / 长按照常
                                if (claimDrag) {
                                    val initial = awaitPointerEvent(PointerEventPass.Initial)
                                        .changes
                                        .firstOrNull { it.id == down.id } ?: break
                                    if (!initial.pressed) break
                                    if (!claimed &&
                                        (initial.position - down.position).getDistance() >
                                        viewConfiguration.touchSlop
                                    ) {
                                        claimed = true
                                    }
                                    if (claimed) initial.consume()
                                }
                                val change = awaitPointerEvent(PointerEventPass.Final)
                                    .changes
                                    .firstOrNull { it.id == down.id } ?: break
                                // 抬起（边界内外都算）＝这一轮按压真的结束了，走完整松手节奏
                                if (!change.pressed) break
                                liquid?.move(change.position, deform = liquidDeform)
                                // 位移被外层消费＝拖动被滚动抢走，按压立即收（列表起手不闪）。
                                // down 的消费不算：clickable 按下就 consume 那颗 down，
                                // 那只是「本组件接管了这次点按」；已由本探针接管（claimed）的
                                // 消费也不算
                                if (!claimed &&
                                    change.isConsumed &&
                                    change.position != change.previousPosition
                                ) {
                                    stolen = true
                                    break
                                }
                            }
                        } finally {
                            driver.onPointerGone(stolen)
                            // 光斑与放大同一收束口径：stolen（滚动抢走）与真正抬起都收
                            liquid?.release()
                        }
                    }
                }
            } else {
                Modifier
            },
        )
        .graphicsLayer {
            scaleX = driver.scaleX.value
            scaleY = driver.scaleY.value
        }
        // 明暗层画在内容之上、只落在组件轮廓内，轮廓之外（投影所在区域）不沾边：
        // Brighten = 加色白把底色和图文一起抬亮（深色/彩色底）；
        // Darken = 低透明度黑 SrcOver（视觉上即乘法压暗），白底浅色模式下的替代。
        // 画在 graphicsLayer 内侧，随缩放一起变换，始终贴合变形后的轮廓；
        // 轮廓 Path 由 pressHighlight 的 drawWithCache 缓存
        .pressHighlight(shape, shade) { driver.brighten.value }
}

/**
 * [pressScale] + clickable 三件套的便捷封装（对齐 pressClickable）：内部自建
 * 按压源，同时交给 pressScale（观察按压）与 clickable（indication 置 null，
 * 涟漪由按压反馈体系取代）。禁用态点击不发按压事件，反馈自动消失。
 */
@Composable
internal fun Modifier.pressScaleClickable(
    shape: Shape,
    pressedScale: Float = DefaultPressedScale,
    shade: PressShade = PressShade.Brighten,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    val press = remember { MutableInteractionSource() }
    return pressScale(press, shape, pressedScale, shade).clickable(
        interactionSource = press,
        indication = null,
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

/**
 * [pressScale] 的按压状态机：两轴缩放的果冻弹簧、提亮进度、以及「按压是否还该保持」。
 *
 * 两条输入线，各管一件事：
 * - **交互源**（[press] / [release] / [cancel]）决定什么时候鼓、什么时候收——它与
 *   clickable/selectable 同源，禁用态天然不发事件；
 * - **指针探针**（[onPointerDown] / [onPointerGone]）只回答「手指还在不在屏上」。它
 *   不消费任何事件，只用来纠正 Cancel 的语义：clickable 在指尖滑出边界时就 Cancel，
 *   但那时手指仍按着，按压必须保持；反过来，边界外抬起收不到 Release，得由探针补回弹。
 *
 * 探针只在 [holdOutsideBounds] 开启时挂（材质按钮经 [glassPressFeedback] 统一开启）；
 * 关闭时两条输入线退化成原版行为——`Cancel` 立即回弹、没有探针也就没有「保持」，
 * 与 [pressFeedback] 等价。
 *
 * 状态量全部是普通字段（绘制期经 Animatable 读取），不参与组合、不触发重组。
 */
@Stable
private class PressScaleDriver(
    private val scope: CoroutineScope,
    private val holdOutsideBounds: Boolean,
) {

    // 命名避开 GraphicsLayerScope 的同名属性（lambda 内会遮蔽外层 val）
    val scaleX = Animatable(1f)
    val scaleY = Animatable(1f)

    /**
     * 提亮进度独立一档（0..1）：缩放 Animatable 的值域是 1..pressedScale，
     * 从缩放值反推进度要依赖 pressedScale ≠ 1，不划算。弹簧与 X 轴同款，
     * 提亮跟着果冻节奏脉动（过冲上限 ≈1.16，alpha = 0.15 × p ≈ 0.17 恒小于 1，无需夹紧）
     */
    val brighten = Animatable(0f)

    /** pressJob = 上行（三路弹簧并行），exitJob = 回弹。每个事件只做 Job 切换、不挂起 */
    private var pressJob: Job? = null
    private var exitJob: Job? = null

    /** 交互源已发出按下、尚未回弹：探针据此判断「抬起时还欠不欠一次回弹」 */
    private var pressed = false

    /** 探针手上还按着一根手指（滑出边界也算）：Cancel 只有它为 false（或门控关闭）时才作数 */
    private var pointerAlive = false

    /** 探针已经历过的按下轮数：为 0 说明探针没挂/没接上，此时全信交互源 */
    private var pointerRounds = 0

    /** 本次按压的目标倍率：探针收束时要回弹，但它拿不到调用点的参数，记在状态机里 */
    private var pressedScaleTarget = 1f

    /**
     * 按下：打断在播回弹与上一轮上行，从当前值接着鼓（快速连点不会拖成两拍）。
     *
     * 探针本轮已结束（可滚动容器里 clickable 的按压缩发会推迟 TapIndicationDelay，
     * 点按的 Press / Release 在抬手后才背靠背补发；或 down 被外层消费、按下事件迟到）
     * 时按压照样落地，只是立刻转入松手节奏——上行照常鼓满再回弹。这里不能 settle
     * 直接收掉：补发的 Press 到达时探针早已走完，settle 会把整段按压动画截没。
     */
    fun press(pressedScale: Float) {
        pressedScaleTarget = pressedScale
        pressed = true
        exitJob?.cancel()
        pressJob?.cancel()
        pressJob = scope.launch { animatePress(pressedScale) }
        if (holdOutsideBounds && !pointerAlive && pointerRounds > 0) release()
    }

    /**
     * 松手：不打断上行，但也不等它收敛——轮询到缩放鼓过目标值的瞬间带速度移交回弹，
     * 峰照样鼓满、衔接处无接缝（rationale 见 [pressScale] KDoc）。上行已取消/播完
     * （长按、或被 Cancel 抢走）则直接回弹。
     */
    fun release() {
        if (!pressed) return
        pressed = false
        exitJob?.cancel()
        val pressAnim = pressJob
        val pressedScale = pressedScaleTarget
        exitJob = scope.launch {
            while (pressAnim?.isActive == true && scaleX.value < pressedScale) {
                withFrameNanos { }
            }
            animateBounce()
        }
    }

    /**
     * Cancel：门控开启且手指还在屏上（只是滑出边界）就不动，等真正抬起；
     * 其余情形（含门控关闭）立即回弹，与 [pressFeedback] 的原语义一致。
     */
    fun cancel() {
        if (holdOutsideBounds && pointerAlive) return
        settle()
    }

    fun onPointerDown() {
        pointerRounds++
        pointerAlive = true
    }

    /**
     * 探针收束：交互源在边界外抬起时不会补发 Release，这里的 [release] 就是那一次
     * 迟到的松手；已收过则 release 自身幂等跳过。
     *
     * [stolen] 表示指针是被外层手势拿走（滚动），按原 Cancel 口径立即回弹——
     * 列表起手时不必先鼓满再收。
     */
    fun onPointerGone(stolen: Boolean) {
        pointerAlive = false
        if (!pressed) return
        if (stolen) settle() else release()
    }

    /** 立即回弹、不等上行（取消 / 指针提前离开）：列表起手不闪 */
    private fun settle() {
        pressed = false
        pressJob?.cancel()
        exitJob?.cancel()
        exitJob = scope.launch { animateBounce() }
    }

    private suspend fun animatePress(scale: Float) = coroutineScope {
        launch { scaleX.animateTo(scale, ScaleXSpec) }
        launch { scaleY.animateTo(scale, ScaleYSpec) }
        launch { brighten.animateTo(1f, ScaleXSpec) }
    }

    private suspend fun animateBounce() = coroutineScope {
        launch { scaleX.animateTo(1f, ScaleXSpec) }
        launch { scaleY.animateTo(1f, ScaleYSpec) }
        launch { brighten.animateTo(0f, ScaleXSpec) }
    }
}

/** 默认按压放大倍率：与胶囊原 pressFeedback 的 1.15 保持同一按压记忆 */
private const val DefaultPressedScale = 1.15f

/** 果冻弹簧：X 稍弹、Y 稍稳——异阻尼才有果冻感。阻尼比管幅度（0.5 过冲约 16%、
 *  0.65 约 7%），刚度管快慢；规格源自官方 DampedDragAnimation 按压段（0.6/0.7） */
private val ScaleXSpec = spring(0.5f, 250f, 0.001f)
private val ScaleYSpec = spring(0.65f, 250f, 0.001f)
