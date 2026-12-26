package com.fangyi.freshui.motion

import androidx.compose.animation.core.AnimationVector
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.FloatAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.TwoWayConverter
import androidx.compose.animation.core.VectorizedFiniteAnimationSpec
import androidx.compose.animation.core.VectorizedFloatAnimationSpec
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import com.fangyi.freshui.effect.HazeGlassOutline
import com.fangyi.freshui.effect.HazeGlassSurface
import com.fangyi.freshui.effect.activeMaterialMode
import com.fangyi.freshui.effect.hazeFrostedCardStyle
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.theme.MaterialMode
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.GlassStyle

/**
 * 退场尾段整卡淡出兜底覆盖的 scale 区间长度：scale 走完最后这段时整卡淡到全透明。
 * 正常退场的可见淡出由 [Motion.PopupCardFadeMillis] 尾窗承担，这里是与其取 min 的
 * 兜底下限——保证收起的任何一帧（含被竞态/残留拖住的末帧，无论动画值是否卡住）
 * 都不会显形成白卡。
 */
private const val PopupExitTailFadeScaleSpan = 0.05f

/**
 * 果冻回弹的峰值缩放（≈1.05）：进场 spring 的过冲量由 [popupEnterJelly] 的阻尼比决定，
 * 本常量只服务毛玻璃快照的扩采边距（[BlurSnapshotOverscan]）——与液态形变软端上限
 * [Motion.LiquidSoftMaxScale] 的乘积决定合成峰值，调 spring 参数或形变上限时同步检查
 * 扩采覆盖（1 + 2 × [BlurSnapshotOverscan]）。
 */
private const val PopupJellyPeakScale = 1.05f

/**
 * 毛玻璃快照四周的扩采边距（占卡面尺寸的比例）：扩出卡面的部分平时由卡壳 clip 裁掉，
 * 缩放 >1（果冻回弹 / 液态拖拽形变）时快照以卡面中心对齐，可见卡面超出静止位置的部分
 * 由扩采段补上——「按峰值静态扩采、动画中动态显形」，无需逐帧改布局。
 * 每边按 (峰值 − 1) × [BlurSnapshotOverscanFactor] 扩采（默认 10%）：快照共覆盖
 * 1 + 2 × 0.1 = 1.2 倍卡面，足够容纳进场果冻峰值 × 液态形变软端上限
 * （[PopupJellyPeakScale] × [Motion.LiquidSoftMaxScale] = 1.1445）；缩放 ≤1 段仍按
 * blurOrigin 对齐，扩采也负责锚点在卡面外（如周数弹窗锚在胶囊上方）时的溢出。
 */
private const val BlurSnapshotOverscanFactor = 2f

/** 见 [BlurSnapshotOverscanFactor]：每边扩采边距 = (峰值 − 1) × 该系数。 */
private val BlurSnapshotOverscan = (PopupJellyPeakScale - 1f) * BlurSnapshotOverscanFactor

/**
 * 毛玻璃快照覆盖的最大卡面缩放（两侧扩采合计 `1 + 2 × [BlurSnapshotOverscan]`）：
 * 快照在缩放 >1 段以卡面中心对齐，只需 `(s − 1)/2` 的扩采余量。与
 * [PopupCompensationPeakScale] 的不变量由 `PopupEnterCurveTest` 锁住。
 */
internal val BlurSnapshotCoverageScale: Float = 1f + 2f * BlurSnapshotOverscan

/**
 * 弹层卡采样补偿的最大合成缩放：进场果冻峰值 [PopupJellyPeakScale] × 液态形变软端上限
 * [Motion.LiquidSoftMaxScale]（两者可叠加）。必须不超过 [BlurSnapshotCoverageScale]，
 * 否则磨砂快照在拖拽 + 回弹同帧时会从卡缘露出白底。
 */
internal val PopupCompensationPeakScale: Float =
    PopupJellyPeakScale * Motion.LiquidSoftMaxScale

/** 进场上升段的阻尼比：0.64 → 过冲约 7% 步长（峰值 ≈1.05，与 [PopupJellyPeakScale] 对齐） */
internal const val PopupEnterDampingRatio = 0.64f

/**
 * 进场果冻曲线的时间轴（[popupEnterJelly] 的两段）：先按欠阻尼 spring 冲到 [peakMillis]
 * 处的峰值（≈1.05），再从峰值用 [returnMillis] 落回 1.0。
 *
 * 两段时长**互相独立**：峰值时刻只由上升段决定，回程时长单独给。这样拉长回程不会推迟
 * 峰值、也不会改变过冲幅度——峰值是「长出来」的读感锚点，回程只是收尾的余韵，两者不必
 * 共享同一个时间常数。若把总时长当成唯一参数再反推刚度（旧做法），改总时长会连带推迟
 * 峰值，无法只动回程。
 */
@Immutable
data class PopupEnterTiming(
    /** 进场上升段的峰值时刻（ms）：曲线在此刻到达最大值，之后转入回程 */
    val peakMillis: Int,
    /** 回程时长（ms）：从峰值落回 1.0 的时间 */
    val returnMillis: Int,
) {
    /** 进场总时长 = 上升段峰值时刻 + 回程时长，也是 keyframes 的总时长 */
    val totalMillis: Int get() = peakMillis + returnMillis
}

/**
 * 全部玻璃弹层的进场时间轴（两族共用一套：普通弹层菜单与周数弹窗等模态弹层同节奏）：
 * 峰值 200ms、回程 240ms（总 440ms）。
 *
 * 上升段定的是「长出来」的读感，菜单这类高频弹层收得快一拍，模态弹层跟着同一拍即可——
 * 弹层的分量由过冲幅度（1.051）和锚点表达，不再靠拉长进场时长区分。回程在这套基准上
 * 又比原值（136ms）拉长约 1.8 倍，峰值时刻与过冲幅度都不受影响，只是尾部收得更缓。
 */
val PopupEnterDefaultTiming = PopupEnterTiming(peakMillis = 200, returnMillis = 240)

/** 采样间隔：60Hz 下约 2 帧一个点、120Hz 下约 1 帧一个点，折线误差在 1e-4 量级 */
private const val PopupEnterSampleIntervalMillis = 8

/**
 * 进场果冻曲线（两段解析曲线按 [PopupEnterSampleIntervalMillis] 采样成 keyframes）：
 *
 * - 上升段：欠阻尼 spring 的自然响应（[PopupEnterDampingRatio] + 由 [PopupEnterTiming.peakMillis]
 *   反推的刚度），先穿过目标 1.0、到达峰值 ≈1.05，峰值精确落在 [PopupEnterTiming.peakMillis]
 *   （默认 200ms），峰值处速度为零；
 * - 回程段：同刚度的临界阻尼衰减（从峰值位移平滑衰减到 0），时长取
 *   [PopupEnterTiming.returnMillis]（默认 240ms），并用 smoothstep 修正让
 *   终点值与速度精确归零；
 * - 两段在峰值处的速度都为零、加速度都约为 -ω² × 峰值位移（实测差 <1%），所以没有分段
 *   easing 的加速度断点；回程单调下降、无二次下冲，落点零速。
 *
 * 锚点为生长角：整条曲线绕同一锚点，果冻回弹朝锚点反方向撑开，与「贴着锚点长出来」同构。
 *
 * @param timing 进场时间轴（峰值时刻 + 回程时长）；不传时用 [PopupEnterDefaultTiming]，
 *   全部玻璃弹层（菜单、周数弹窗等模态弹层）共用这一套
 */
internal fun popupEnterJelly(startScale: Float, timing: PopupEnterTiming): FiniteAnimationSpec<Float> {
    val samples = popupEnterJellySamples(startScale, timing)
    return keyframes {
        durationMillis = samples.last().first
        samples.forEach { (millis, value) ->
            value at millis using LinearEasing
        }
    }
}

/**
 * [popupEnterJelly] 的采样表（internal 供单测守卫）：上升段 = 欠阻尼 spring 自然响应，
 * 回程段 = 临界阻尼衰减 + smoothstep 终点修正。起点 [startScale]、终点精确为 1f。
 * [timing] 的两段时长各管一段时轴：峰值时刻定上升段刚度（ωd = π / peak），回程时长定
 * 回程段的长度，互不牵连。
 */
internal fun popupEnterJellySamples(
    startScale: Float,
    timing: PopupEnterTiming,
): List<Pair<Int, Float>> {
    val zeta = PopupEnterDampingRatio.toDouble()
    val oscillation = sqrt(1.0 - zeta * zeta)
    // 峰值时刻反推上升段刚度：ωd = π / peakSeconds，ω = ωd / √(1−ζ²)。
    // 这样 cos(ωd·peak) = cos(π) = -1、sin(ωd·peak) = 0，峰值恰好落在 peakMillis 上，
    // 不再受采样量化影响；过冲幅度只由 ζ 决定，与时刻无关
    val peakSeconds = (timing.peakMillis / 1000.0).coerceAtLeast(0.001)
    val dampedOmega = PI / peakSeconds
    val omega = dampedOmega / oscillation
    val decay = zeta * omega
    val step = 1.0 - startScale
    val peakValue = 1.0 + step * exp(-PI * zeta / oscillation)
    val returnDeviation = peakValue - 1.0
    val returnSeconds = (timing.returnMillis / 1000.0).coerceAtLeast(0.001)
    val returnEndDecay = (1.0 + omega * returnSeconds) * exp(-omega * returnSeconds)

    fun rise(seconds: Double): Double =
        1.0 - step * exp(-decay * seconds) *
            (cos(dampedOmega * seconds) + (decay / dampedOmega) * sin(dampedOmega * seconds))

    fun settle(seconds: Double): Double {
        val x = omega * seconds
        val decayed = (1.0 + x) * exp(-x)
        val progress = (seconds / returnSeconds).coerceIn(0.0, 1.0)
        val endCorrection =
            returnEndDecay * (3.0 * progress * progress - 2.0 * progress * progress * progress)
        return 1.0 + returnDeviation * (decayed - endCorrection)
    }

    val total = timing.totalMillis.toLong()
    val samples = ArrayList<Pair<Int, Float>>((total / PopupEnterSampleIntervalMillis).toInt() + 2)
    var millis = 0L
    while (millis <= total) {
        val seconds = millis / 1000.0
        val value = if (seconds <= peakSeconds) rise(seconds) else settle(seconds - peakSeconds)
        samples += millis.toInt() to value.toFloat()
        millis += PopupEnterSampleIntervalMillis
    }
    if (samples.last().first.toLong() == total) {
        samples[samples.lastIndex] = total.toInt() to 1f
    } else {
        samples += total.toInt() to 1f
    }
    return samples
}

/**
 * 通用展开果冻动画（任意 T，按 initial → target 的差值缩放）：与 [popupEnterJelly] 同款
 * 两段解析曲线（上升 200ms 欠阻尼 spring 到峰值 → 回程 240ms 临界阻尼落回），回程长于上升；
 * 归一化到 0→1（startScale = 0 口径，峰值过冲约 7%），任意类型经向量化后逐分量按同一曲线
 * 插值，中途反向从当前值接着播、无跳帧。供 [Motion.expandSpring] 使用。
 */
internal class ExpandJellySpec<T>(
    private val timing: PopupEnterTiming = PopupEnterDefaultTiming,
) : FiniteAnimationSpec<T> {
    override fun <V : AnimationVector> vectorize(
        converter: TwoWayConverter<T, V>,
    ): VectorizedFiniteAnimationSpec<V> = VectorizedFloatAnimationSpec(ExpandJellyFloatSpec(timing))
}

/** [ExpandJellySpec] 的标量曲线：逐分量按归一化果冻曲线在 initial 与 target 之间插值 */
private class ExpandJellyFloatSpec(
    timing: PopupEnterTiming,
) : FloatAnimationSpec {
    private val samples = popupEnterJellySamples(startScale = 0f, timing)
    private val durationNanos = timing.totalMillis * 1_000_000L

    /** 播放时刻对应的归一化进度（0→峰值→1），在采样点之间线性插值 */
    private fun curveAt(playTimeNanos: Long): Float {
        if (playTimeNanos <= 0L) return samples.first().second
        if (playTimeNanos >= durationNanos) return 1f
        val millis = playTimeNanos / 1_000_000f
        val index = (millis / PopupEnterSampleIntervalMillis).toInt()
            .coerceIn(0, samples.lastIndex - 1)
        val (t0, v0) = samples[index]
        val (t1, v1) = samples[index + 1]
        val fraction = if (t1 > t0) ((millis - t0) / (t1 - t0)).coerceIn(0f, 1f) else 0f
        return v0 + (v1 - v0) * fraction
    }

    override fun getValueFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        val progress = curveAt(playTimeNanos)
        return initialValue + (targetValue - initialValue) * progress
    }

    override fun getVelocityFromNanos(
        playTimeNanos: Long,
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float {
        // 1ms 中心差分求归一化曲线的变化率（每秒），再按差值缩放
        val deltaNanos = 1_000_000L
        val slope = (curveAt(playTimeNanos + deltaNanos) - curveAt(playTimeNanos - deltaNanos)) /
            (2f * deltaNanos / 1_000_000_000f)
        return (targetValue - initialValue) * slope
    }

    override fun getDurationNanos(
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Long = durationNanos

    override fun getEndVelocity(
        initialValue: Float,
        targetValue: Float,
        initialVelocity: Float,
    ): Float = 0f
}

/**
 * 弹层进出场动画的状态句柄（[rememberPopupMotion] 返回）：生长缩放 + 整卡首尾淡入淡出 +
 * 分层淡入 + 投影/毛玻璃联动进度，供宿主 graphicsLayer 与玻璃卡壳在 **draw 阶段** 消费
 * （零重组）。[shown] 是组合条件——宿主 `if (motion.shown) { Popup { … } }`。
 */
@Stable
class PopupMotionState internal constructor(
    private val animateExit: Boolean,
    /** 进场起始缩放（退场缩回同值），尾淡区间与投影渐入都按它推算 */
    val enterStartScale: Float,
    private val visibleState: MutableTransitionState<Boolean>,
    val scale: State<Float>,
    val contentAlpha: State<Float>,
    /** 整卡（含柔影留白）透明度：进场开头淡入、退场尾窗淡出，中段恒满强度（draw 阶段读取） */
    val cardAlpha: State<Float>,
) {
    /**
     * 是否应组合弹层：expanded（开）或退场动画未完（仅 [rememberPopupMotion] 的
     * [animateExit] = true 时）。收起即卸载（animateExit = false）时不为退场续命。
     */
    val shown: Boolean
        get() = visibleState.targetState || (animateExit && visibleState.currentState)

    /**
     * 当前是否处于收起方向（退场尾段淡出只在该方向生效），draw 阶段读取
     * （[popupMotionScale] 的尾淡兜底）。
     */
    internal val exiting: Boolean
        get() = !visibleState.targetState

    /** 毛玻璃子层反向缩放用的缩放值（与 [scale] 同源，draw 阶段调用） */
    fun blurScale(): Float = scale.value

    /** 投影渐入进度：scale 未到 1 前按进度渐入，越过 1（果冻回弹段）恒满强度，投影不随回缩呼吸 */
    fun blurProgress(): Float {
        val s = scale.value
        return if (s >= 1f) {
            1f
        } else {
            ((s - enterStartScale) / (1f - enterStartScale)).coerceIn(0f, 1f)
        }
    }
}

/**
 * 弹层进出场动画的共享实现（PopupMenuPopup / WeekPicker 等玻璃弹层共用）：
 * 进场 scale 走 [popupEnterJelly] 的两段解析曲线（欠阻尼上升 → 峰值 → 临界阻尼回程）+
 * 整卡开头淡入（[Motion.PopupCardFadeMillis]）+ 内容淡入（[Motion.PopupFadeMillis]），
 * 退场 scale 与内容淡出共用 [Motion.PopupExitMillis] + Accelerate 同步收尾、尾窗整卡淡出；
 * [animateExit] = false 时收起不播退场、立即卸载。
 *
 * [enterStartScale] 是进场起始缩放（默认 [Motion.PopupEnterStartScale]）：锚点离卡片很近
 * 的弹层用默认值即可；锚点要表达「从某个宿主控件里长出来」（如周数卡从胶囊中心涌出）时
 * 调小它（如 0.5f），起始卡面越小、从锚点涌现的读感越强。
 * [enterTiming] 是进场时间轴（默认 [PopupEnterDefaultTiming]：峰值 200ms + 回程 240ms）。
 * 菜单与模态弹层共用同一套节奏，只有起始缩放按锚点远近区分；峰值时刻与回程时长各自独立，
 * 拉长回程不会推迟峰值。
 *
 * 退场播完经 [onExitFinished] 回调一次（宿主借机清理「仅退场期保留」的锚点状态；
 * 仅退场动画存在时才会触发）。transition 恒常驻组合——若随「是否显示」条件一起
 * 组装卸载，动画完成回调与自身卸载存在竞态，极端时序下 currentState 停在 true、
 * 弹层（毛玻璃壳）会卡在屏幕上。
 *
 * 卡壳侧的分层契约（白底 + 毛玻璃/玻璃不淡入、只淡内容、模糊反向缩放对位）见
 * [PopupGlassCard]；宿主侧的缩放/尾淡/锚点用 [popupMotionScale] 挂到弹层内容上。
 */
@Composable
fun rememberPopupMotion(
    expanded: Boolean,
    animateExit: Boolean = true,
    onExitFinished: () -> Unit = {},
    enterStartScale: Float = Motion.PopupEnterStartScale,
    enterTiming: PopupEnterTiming = PopupEnterDefaultTiming,
): PopupMotionState {
    val visibleState = remember { MutableTransitionState(false) }
    visibleState.targetState = expanded

    // 退场播完回调：曾进场且当前收起、动画静止时回调一次。独立于 shown 存活——
    // 退场结束后 shown 翻假、弹层已不组合，回调逻辑必须在它之外
    var hasOpened by remember { mutableStateOf(false) }
    LaunchedEffect(expanded) {
        if (expanded) hasOpened = true
    }
    LaunchedEffect(visibleState.currentState) {
        if (hasOpened && !expanded && visibleState.isIdle && !visibleState.currentState) {
            hasOpened = false
            onExitFinished()
        }
    }

    val transition = rememberTransition(visibleState, label = "PopupMotion")
    val scaleState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                popupEnterJelly(enterStartScale, enterTiming)
            } else {
                tween(Motion.PopupExitMillis, easing = Motion.Accelerate)
            }
        },
        label = "PopupMotionScale",
    ) { visible -> if (visible) 1f else enterStartScale }
    val contentAlphaState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                tween(Motion.PopupFadeMillis, easing = Motion.Decelerate)
            } else {
                tween(Motion.PopupExitMillis, easing = Motion.Accelerate)
            }
        },
        label = "PopupMotionContentAlpha",
    ) { visible -> if (visible) 1f else 0f }
    // 整卡首尾淡入淡出（进场开头淡入 / 退场尾窗淡出，中段恒满强度，不给模糊
    // 「由弱变强」伪影留可见窗口；时长见 Motion.PopupCardFadeMillis）
    val cardAlphaState = transition.animateFloat(
        transitionSpec = {
            if (targetState) {
                // 进场开头整卡淡入，之后果冻回弹段恒满强度
                tween(Motion.PopupCardFadeMillis, easing = Motion.Decelerate)
            } else {
                // 退场先满强度走完前段收缩，尾窗整卡淡出收尾；不写 at-0 关键帧——
                // 进场中被反向收起时从当前 alpha 平滑出发，不闪跳
                keyframes {
                    durationMillis = Motion.PopupExitMillis
                    1f at (Motion.PopupExitMillis - Motion.PopupCardFadeMillis).coerceAtLeast(0) using Motion.Decelerate
                    0f at Motion.PopupExitMillis using Motion.Accelerate
                }
            }
        },
        label = "PopupMotionCardAlpha",
    ) { visible -> if (visible) 1f else 0f }

    return remember(
        visibleState,
        scaleState,
        contentAlphaState,
        cardAlphaState,
        animateExit,
        enterStartScale,
        enterTiming,
    ) {
        PopupMotionState(
            animateExit,
            enterStartScale,
            visibleState,
            scaleState,
            contentAlphaState,
            cardAlphaState,
        )
    }
}

/**
 * 弹层内容的缩放图层（[rememberPopupMotion] 的宿主侧消费端）：生长缩放 + 整卡首尾
 * 淡入淡出（退场尾段另取兜底下限）+ 生长锚点，全部在 draw 阶段读值、零重组。垫在
 * 投影留白 padding **之外**——整卡（含柔影）一起变换，锚点由 [origin] 按图层实测尺寸
 * （含留白）反推，未提供（首帧 size 未量出等）时沿用上一帧锚点。
 */
fun Modifier.popupMotionScale(
    motion: PopupMotionState,
    origin: (Size) -> TransformOrigin? = { null },
): Modifier = graphicsLayer {
    val scale = motion.scale.value
    scaleX = scale
    scaleY = scale
    // 整卡首尾淡入淡出（进场开头淡入 / 退场尾窗淡出，中段恒满强度）；退场再与尾段
    // 兜底取 min——scale 掉进尾区间时强制趋零，收起的任何一帧（含被竞态/残留拖住的
    // 末帧，无论卡在组合层、Popup 窗口还是 Haze 效果层）都不再可能显形
    alpha = if (!motion.exiting) {
        motion.cardAlpha.value
    } else {
        minOf(
            motion.cardAlpha.value,
            ((scale - motion.enterStartScale) / PopupExitTailFadeScaleSpan).coerceIn(0f, 1f),
        )
    }
    origin(size)?.let { transformOrigin = it }
}

/**
 * 玻璃弹层卡壳的共享配方（PopupMenuCard / WeekPicker 卡壳同款）：形状 clip + 投影
 * （[shadowElevation] × [blurProgress] 渐入）+ 不透明白底 + 白底之上叠 Haze 毛玻璃。
 *
 * 分层契约（弹出动画的前提）：
 * - 卡壳（白底 + 毛玻璃 + 投影）在本组件内不做任何透明度动画——整卡长时间半透明会把
 *   锐利背景混进毛玻璃，模糊看起来「由弱变强」。整卡只在进出场**首尾短窗**
 *   （[Motion.PopupCardFadeMillis]，中段恒满强度）由宿主缩放层（[popupMotionScale]）
 *   统一淡入淡出；组件内只淡 [contentAlpha]（内容）与 [blurProgress]（投影），
 *   均在 draw 阶段读值、零重组；
 * - 毛玻璃是独立子层，按「外层弹层缩放 × 液态形变两轴」的合成缩放
 *   （[glassCompensationScale]，与玻璃分支同口径）**反向缩放**——外层缩放 / 拖拽形变会把
 *   按最终位置画好的采样内容一起变换，动画中除锚点外处处与真实背景错位；反向缩放后
 *   两层相乘为恒等，毛玻璃全程 1:1 钉在真实背景上（模糊半径也不被放大），卡形状/白底/
 *   投影/内容照常随缩放生长，超出卡面的部分由壳 clip 兜住。快照的布局范围另按
 *   [BlurSnapshotOverscan] 四周扩采（[blurSnapshotOverscan]）：反向缩放后快照窗口尺寸
 *   不变，缩放 ≤1 时以 [blurOrigin] 对齐（快照落在卡面静止位置，卡片向内缩进），
 *   缩放 >1（果冻过冲 / 液态拖拽形变）改以卡面中心对齐——伸出量只剩 (s − 1)/2，
 *   扩采的 1.2 倍足以覆盖合成峰值（1.05 × 1.09 = 1.1445），卡底色不从边缘漏出。
 *
 * [blurOrigin] 是缩放 ≤1 段（进场生长 / 退场收缩）反向缩放的锚点，**卡面坐标**下的比例点
 * （卡面 = 本子层扣除四周扩采边距；本组件内部完成到扩采层坐标的换算）；锚点可在卡面外
 * （负值/大于 1，如「从宿主胶囊中心长出」）。恒等变换要求它与宿主缩放图层
 * （[popupMotionScale] 的 origin，图层坐标 = 卡面 + 四周留白）指向同一个物理点：两边锚点
 * 相差一圈 padding 平移；缩放 >1 段改用卡面中心（见上）。
 *
 * 材质按 `activeMaterialMode(hazeState)` 三态解析（[glassStyle] 只在 `Glass` 下使用）：
 * - `Glass` 且 [glassStyle] 非空：走玻璃分支（下述采样补偿）；玻璃缺配方时退化为
 *   白卡模糊；
 * - `Frosted`：走白卡模糊分支（与玻璃分支同口径的反向缩放 + 扩采，含液态形变两轴），
 *   默认 [hazeFrostedCardStyle]（卡玻璃模糊半径 + `glassTint` 同染色）；
 * - `Plain`（含 API < 31 / 无采样状态）：不挂任何 Haze 节点，[glassStyle] 与 [hazeState]
 *   都被忽略，只留不透明白卡。
 * 指尖光斑三材质共用（边光仅 Glass / Frosted 绘制，普通关闭）：无论哪一态都挂
 * [HazeGlassOutline]（玻璃分支的材质子层只负责底材，描边也由它画）。
 *
 * 玻璃分支（[glassStyle] 与 [hazeState] 均非空）：复用 `effect/HazeGlass.kt` 的
 * [com.fangyi.freshui.effect.HazeGlassSurface] 作为卡面子层（白底之上、内容之下），
 * 并做**形状跟卡的采样补偿**（[glassMotionCompensation]）：布局尺寸随缩放取
 * 「弹层缩放 × 液态形变缩放」× 卡面 + 逐轴 1/s 反向缩放，两层相乘恒等——采样与真实
 * 背景全程 1:1（模糊不随缩放呼吸，拖拽变形时也不被外层 graphicsLayer 每帧重采样而
 * 闪烁），同时子层轮廓恰好铺满缩放 / 变形后的卡面，rim / 折射边随卡缘走；静止 s = 1
 * 与不补偿完全一致。液态形变的位移不做补偿：均匀平移下局部像素与屏幕像素仍 1:1。
 * 形状圆角由 [com.fangyi.freshui.effect.hazeGlassStyle] 的 cornerScale 逐帧取
 * cornerRadius × s（宿主用 [rememberGlassCornerScale] 组合弹层缩放与液态形变两轴均值）；
 * 自绘高光描边移出补偿层（[com.fangyi.freshui.effect.HazeGlassOutline]），随卡壳缩放、
 * 与卡缘始终重合。历史：早期「生长段反向缩放、回弹段不补偿」在 s = 1 的半程切换点让
 * 背景由钉住转为随卡滑动（02ee068d 回退），现方案全程恒等、无切换点；代价是动画期间
 * 玻璃子层逐帧重测量、Haze 效果随尺寸逐帧重解析。边光（rim / specular / ambient）常亮。
 * 玻璃子层固定 `HazePerformanceMode.Quality`：Balanced 的 0.79x 输入采样与降采样模糊
 * 副本在几何逐帧变化时采样相位每帧漂移，文字等高频背景会在动画里闪（见 [HazeGlassSurface]）。
 * 磨砂子层（`Frosted` / 玻璃缺配方回退）同样固定 `HazePerformanceMode.Quality`。
 *
 * [propagateMinConstraints]：卡被外部 modifier 撑宽时内容至少跟着撑满（Surface 同款
 * 行为），玻璃模式菜单卡依赖它，换壳时不能丢。
 * [blurStyle] 磨砂卡模糊样式（默认 [hazeFrostedCardStyle]，组合期构建，tint 读主题），
 * 调用方单独覆盖半径 / 染色时不影响其他卡；只在磨砂（或玻璃缺配方回退）分支使用。
 *
 * 指尖（液态）参数三材质共用，且**只挂在 [HazeGlassOutline] 上**——卡面子层的
 * 边光是 `Color.Transparent`，两边都画会叠出两份描边：`lightOrigin` 指尖位置
 * （卡面 px）、`spotStrength` 光斑强度 0..1、`spotSpread` 松手扩散进度 0..1。
 * 三者默认 null，静止态与既有观感一致。
 *
 * [liquid] 传与宿主 `liquidGlassLayer` 同一个 [LiquidGlassState]：玻璃与磨砂两个采样补偿
 * 分支都据此复算液态形变缩放并按轴反向抵消（静止 / 非交互期传 null，与外侧变形层的
 * `enabled` 同门控）；玻璃分支还必须与 `hazeGlassStyle` 的 `cornerScale`
 * （[rememberGlassCornerScale]）同源同门控。
 */
@Composable
fun PopupGlassCard(
    shape: Shape,
    shadowElevation: Dp,
    spotShadowColor: Color,
    hazeState: HazeState?,
    modifier: Modifier = Modifier,
    glassStyle: GlassStyle? = null,
    blurOrigin: (Size) -> TransformOrigin = { TransformOrigin(0f, 0f) },
    blurStyle: HazeBlurStyle = hazeFrostedCardStyle(),
    blurScale: () -> Float = { 1f },
    contentAlpha: () -> Float = { 1f },
    blurProgress: () -> Float = { 1f },
    propagateMinConstraints: Boolean = true,
    lightOrigin: (() -> Offset)? = null,
    spotStrength: (() -> Float)? = null,
    spotSpread: (() -> Float)? = null,
    liquid: LiquidGlassState? = null,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        propagateMinConstraints = propagateMinConstraints,
        modifier = modifier
            .graphicsLayer {
                this.shape = shape
                clip = true
                this.shadowElevation = shadowElevation.toPx() * blurProgress()
                this.spotShadowColor = spotShadowColor
            }
            .background(MaterialTheme.colorScheme.surface),
    ) {
        // 有效材质解析：有采样状态时按当前材质（含 API 31+ 门控），否则普通。
        // 玻璃必须同时有 glassStyle 配方；磨砂（以及玻璃缺配方时的回退）走白卡模糊；
        // 普通模式不挂任何 Haze 节点，glassStyle 在磨砂 / 普通下被忽略。
        val material = activeMaterialMode(hazeState)
        val resolvedGlassStyle = glassStyle?.takeIf { material == MaterialMode.Glass }
        val glassOn = hazeState != null && resolvedGlassStyle != null
        if (hazeState != null && material != MaterialMode.Plain && !glassOn) {
            // 白卡毛玻璃（跨 Popup 窗口采样宿主页面 hazeSource）。独立子层 + 反向缩放
            // （理由见上方 KDoc）：合成缩放与玻璃分支同口径（外层弹层缩放 × 液态形变
            // 两轴，见 [glassCompensationScale]）——拖拽变形时模糊同样 1:1 钉住真实背景。
            // [blurSnapshotOverscan] 把快照四周扩采一圈：缩放越过 1 时可见卡面大于快照
            // 静止位置，扩采段补上差值，卡壳自己的白底不从边缘漏出
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .blurSnapshotOverscan()
                    .graphicsLayer {
                        val inv = 1f + 2f * BlurSnapshotOverscan
                        val cardSize = Size(size.width / inv, size.height / inv)
                        val s = glassCompensationScale(
                            outerScale = blurScale(),
                            deform = liquid?.currentDeform() ?: LiquidDeform.Identity,
                        )
                        scaleX = 1f / s.x
                        scaleY = 1f / s.y
                        // blurOrigin 给的是卡面坐标的比例点；本层已含四周扩边
                        // （每边占卡面 [BlurSnapshotOverscan]），换算到扩边层坐标：
                        // (f + c) / (1 + 2c)——物理锚点不变，恒等变换不被破坏。
                        // 缩放 >1（果冻过冲 / 液态拖拽形变）时改以卡面中心对齐：反向缩放后
                        // 快照窗口尺寸不变，中心对齐只需 (s − 1)/2 的扩采余量（1.2 倍覆盖
                        // 1.05 × 1.09 = 1.1445），按 blurOrigin 对齐则远端伸出 (s − 1) ×
                        // 锚点距离、拖拽与回弹时会从卡缘漏出白底
                        val origin = blurOrigin(cardSize)
                        val originX = if (s.x > 1f) 0.5f else origin.pivotFractionX
                        val originY = if (s.y > 1f) 0.5f else origin.pivotFractionY
                        transformOrigin = TransformOrigin(
                            (originX + BlurSnapshotOverscan) / inv,
                            (originY + BlurSnapshotOverscan) / inv,
                        )
                    }
                    .hazeBlur(
                        input = hazeSources(hazeState),
                        style = blurStyle,
                        // 与玻璃子层同档：磨砂卡同走反向缩放，Balanced 的 0.79x 输入采样与
                        // 降采样模糊副本在缩放动画里会让高频背景闪
                        performanceMode = HazePerformanceMode.Quality,
                    ),
            )
        }
        if (hazeState != null && resolvedGlassStyle != null) {
            // 玻璃材质子层（复用 effect/HazeGlass.kt）做形状跟卡的采样补偿：布局尺寸随
            // 缩放取 s × 卡面 + 1/s 反向缩放，两层相乘恒等——采样与真实背景全程 1:1，
            // 子层轮廓又恰好铺满缩放后的卡面（理由见上方 KDoc 玻璃段落）
            HazeGlassSurface(
                input = hazeSources(hazeState),
                shape = shape,
                style = resolvedGlassStyle,
                // 全分辨率采样 + 平台全分辨率模糊链：Balanced 的 0.79x 输入与降采样模糊副本
                // 在形状跟卡补偿逐帧改几何时采样相位每帧漂移，文字背景会闪（见 HazeGlassSurface）
                performanceMode = HazePerformanceMode.Quality,
                modifier = Modifier
                    .matchParentSize()
                    .glassMotionCompensation(blurScale, liquid),
                edgeLightColor = Color.Transparent,
            )
        }
        // 描边不能留在补偿层内（1/s 反向缩放会丢掉卡壳的缩放），挂回随卡缩放的卡壳层；
        // 指尖光斑与指向指尖的边光同样画在这一层（卡面子层的边光是透明的）。
        // 指尖光斑三材质共用；边光仅 Glass / Frosted 绘制（普通关闭边光，保留光斑）
        HazeGlassOutline(
            shape = shape,
            modifier = Modifier.matchParentSize(),
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightEnabled = material != MaterialMode.Plain,
        )
        // 只淡内容：白底 + 毛玻璃壳在本组件内恒为满 alpha（整卡首尾淡入淡出由宿主缩放层统一做）
        Box(
            propagateMinConstraints = propagateMinConstraints,
            modifier = Modifier.graphicsLayer { alpha = contentAlpha() },
            content = content,
        )
    }
}

/**
 * 弹层玻璃卡的形状跟卡补偿圆角缩放（[com.fangyi.freshui.effect.hazeGlassStyle] 的 `cornerScale`）：
 * 外层弹层缩放（宿主传 `motion::blurScale`）再叠液态拖拽形变的两轴均值。
 *
 * 玻璃子层的布局尺寸与反向缩放由 [PopupGlassCard] 的采样补偿逐帧取「外层缩放 × 液态形变」，
 * 形状圆角必须取同一个因子才能贴住变形后的卡缘（两轴缩放略有差异，单一半径取均值近似
 * 各向同性圆角）；静止 / 无液态时等于 `outerScale()` 原值。宿主
 * （[com.fangyi.freshui.component.PopupMenuCard] 与课表周数选择弹窗）都用它构造
 * `hazeGlassStyle` 的 `cornerScale`，并给 [PopupGlassCard] 传同一个门控过的 `liquid`。
 *
 * 返回的 lambda 只在 Haze 样式求值的绘制期求值（读弹层缩放与液态状态），不触发重组；
 * 由 [remember] 钉住实例，避免每次重组新建 lambda 让 Haze 样式重解析。
 */
@Composable
public fun rememberGlassCornerScale(
    outerScale: () -> Float,
    liquid: LiquidGlassState?,
): () -> Float = remember(outerScale, liquid) {
    {
        val deform = liquid?.currentDeform() ?: LiquidDeform.Identity
        outerScale() * liquidCornerScale(deform)
    }
}

/** 液态形变的等效圆角缩放：两轴均值（单一半径近似两轴差异的卡面圆角）。 */
internal fun liquidCornerScale(deform: LiquidDeform): Float =
    (deform.scaleX + deform.scaleY) * 0.5f

/**
 * 玻璃材质的缩放采样补偿（[PopupGlassCard] 玻璃分支专用，**接在 matchParentSize 之后**）：
 * 布局尺寸改为「弹层缩放 × 液态形变缩放」× 卡面（两轴分开，见 [glassCompensationScale]），
 * 再以逐轴 1/s 绕左上角反向缩放。外层生长缩放 / 液态拖拽形变 × 本层缩放 = 恒等——玻璃
 * 采样与真实背景全程 1:1 对位（模糊不随缩放呼吸，拖拽变形时也不被外层 graphicsLayer
 * 逐帧重采样），同时子层在屏幕上的轮廓恰好铺满缩放 / 变形后的卡面（材质 rim / 折射边随
 * 卡缘走）。液态形变的位移不需要补偿：均匀平移下局部像素与屏幕像素仍 1:1。静止 s = 1
 * 与不做补偿完全一致。
 *
 * 与毛玻璃快照方案的区别：毛玻璃没有轮廓，反向缩放 + 扩采即可；玻璃的轮廓画在自身
 * 形状边界上，若布局尺寸固定，反向缩放会把轮廓钉死在静止位置（生长段被卡壳裁掉、
 * 回弹段子层包不住卡面）。这里让布局尺寸逐帧跟随 s——只重测量一个叶节点，尺寸在
 * 屏幕乘 1/s 后仍恒等，Haze 随尺寸逐帧重解析。形状圆角由 [hazeGlassStyle] 的
 * `cornerScale`（[rememberGlassCornerScale]）逐帧取同一个 s 保持贴合；自绘描边由宿主
 * 挂回随卡缩放的图层（[HazeGlassOutline]）。
 */
private fun Modifier.glassMotionCompensation(
    outerScale: () -> Float,
    liquid: LiquidGlassState?,
): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight || width <= 0 || height <= 0) {
        val placeable = measurable.measure(constraints)
        layout(width.coerceAtLeast(0), height.coerceAtLeast(0)) { placeable.placeRelative(0, 0) }
    } else {
        val s = glassCompensationScale(
            outerScale = outerScale(),
            deform = liquid?.currentDeform() ?: LiquidDeform.Identity,
        )
        val placeable = measurable.measure(
            Constraints.fixed(
                (width * s.x).roundToInt().coerceAtLeast(1),
                (height * s.y).roundToInt().coerceAtLeast(1),
            ),
        )
        layout(width, height) { placeable.placeRelative(0, 0) }
    }
}.graphicsLayer {
    val s = glassCompensationScale(
        outerScale = outerScale(),
        deform = liquid?.currentDeform() ?: LiquidDeform.Identity,
    )
    scaleX = 1f / s.x
    scaleY = 1f / s.y
    transformOrigin = TransformOrigin(0f, 0f)
}

/** 采样补偿的两轴合成缩放：外层弹层缩放 × 液态形变缩放，逐轴钳在 [0.1, 2]。 */
internal data class GlassCompensationScale(val x: Float, val y: Float)

/**
 * 合成缩放纯函数（便于单测）：外层弹层缩放与液态形变缩放逐轴相乘并钳位。液态形变的
 * 位移（`translationX/Y`）不参与——均匀平移不需要补偿，局部像素与屏幕像素仍 1:1。
 */
internal fun glassCompensationScale(
    outerScale: Float,
    deform: LiquidDeform,
): GlassCompensationScale = GlassCompensationScale(
    x = (outerScale * deform.scaleX).coerceIn(0.1f, 2f),
    y = (outerScale * deform.scaleY).coerceIn(0.1f, 2f),
)

/**
 * 毛玻璃快照的扩采布局（[PopupGlassCard] 模糊子层专用，**接在 matchParentSize 之后**）：
 * matchParentSize 拿到卡壳量出的精确卡面约束后，这里把内容外扩 [BlurSnapshotOverscan]
 * 一圈量测、自身仍报告卡面尺寸——不改变卡壳的实际尺寸（matchParentSize 子层本就不参与
 * 卡壳定尺寸）。外扩段平时由卡壳形状 clip 裁掉，回弹放大（卡面越过静止位置）时显形补盖。
 */
private fun Modifier.blurSnapshotOverscan(): Modifier = layout { measurable, constraints ->
    val width = constraints.maxWidth
    val height = constraints.maxHeight
    if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight || width <= 0 || height <= 0) {
        val placeable = measurable.measure(constraints)
        layout(width.coerceAtLeast(0), height.coerceAtLeast(0)) { placeable.placeRelative(0, 0) }
    } else {
        val padWidth = (width * BlurSnapshotOverscan).roundToInt()
        val padHeight = (height * BlurSnapshotOverscan).roundToInt()
        val placeable = measurable.measure(
            Constraints.fixed(width + padWidth * 2, height + padHeight * 2),
        )
        layout(width, height) { placeable.placeRelative(-padWidth, -padHeight) }
    }
}
