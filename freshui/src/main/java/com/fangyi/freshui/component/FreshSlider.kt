package com.fangyi.freshui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.detectHorizontalSwipeGestures
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/** 轨道高度与滑块尺寸同 [FreshSwitch]：32 胶囊、24 圆球、4 内边距（行程 = 轨道宽 − 32） */
private val TrackHeight = 32.dp
private val ThumbSize = 24.dp
private val ThumbInset = 4.dp

/** 默认值标记小球直径：明显小于滑块、又能在 32dp 轨道上读得清 */
private val MarkerSize = 8.dp

/** 默认值标记小球的黑色透明度：浅 10% / 深 36%（深浅分档，仅本组件私有，不进 theme） */
private const val MarkerAlphaLight = 0.1f
private const val MarkerAlphaDark = 0.36f

/** 当前值越过默认值后标记小球的颜色：#FFFFFF 40%（仅本组件私有，不进 theme） */
private val MarkerPassedColor = Color(0x66FFFFFF)

/** 未填充轨道不透明度：80%，叠卡片底形成更轻的轨道（仅本组件私有，不进 theme） */
private const val TrackAlpha = 0.8f

/**
 * 滑动选择条：胶囊轨道 + 与 [FreshSwitch] 同尺寸的白色圆球，宽度由调用方 modifier
 * 决定（需给定宽度，推荐 `Modifier.fillMaxWidth()`）。两种交互：
 * - **拖动**：整条轨道任意位置按住拖动，圆球连续跟手（[valueRange] 内任意 Float，无档位）；
 * - **点击跳转**：点轨道任意位置，圆球以 Motion.FastMillis 节奏动画滑到点击处；
 *   落进默认值吸附半径则吸附到默认值，动画到位补一次震动。
 *
 * 拖动期间圆球与填充由组件内部的连续跟手值驱动，不直接跟随受控 [value]：调用方若在
 * [onValueChange] 里把值取整 / 按最小步进分档，受控值只按档位跳变，圆球仍全程连续
 * 跟手移动，松手后落回受控 [value]（即调用方分档后的值）。[onValueChange] 仍按连续
 * Float 回吐，是否分档由调用方决定。
 *
 * 颜色主要取自 theme：已填充轨道 = [MaterialTheme.colorScheme.primary]，未填充轨道 =
 * [MaterialTheme.freshColors.onSurfaceCard] 按 [TrackAlpha]（80%）降不透明度叠卡片底，
 * 默认值标记小球未越过默认值时 = Color.Black 按浅 10% / 深 36% 取透明度
 * （组件私有 [MarkerAlphaLight] / [MarkerAlphaDark]），当前值越过默认值后 =
 * 白色 40%（组件私有 [MarkerPassedColor]）；圆球与开关一致，任何模式恒白。
 *
 * 形状与全局胶囊同源：轨道走 [PillShape] 连续曲率圆角，圆球与标记小球为纯圆（CircleShape）。
 *
 * 吸附与震动：[defaultValue] 处有灰色小球标记，圆球中心拖入 [snapThreshold] 半径即吸附到
 * 默认值并触发一次震动（HapticFeedback，无需权限），圆球与填充同时沿 Motion.FastMillis /
 * Decelerate 补间滑到默认值（不瞬跳）；已吸附需拖出 1.5 倍半径才脱离（迟滞防抖，边界不
 * 来回跳），脱离时从当前可见位置继续跟手；点击落在吸附区同样走这段连续补间，松手时若
 * 吸附 / 归位补间尚未播完会继续播完再交还受控值。
 *
 * 受控组件：[onValueChange] 只回吐新值，[value] 状态由调用方持有。
 */
@Composable
internal fun FreshSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    defaultValue: Float,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    snapThreshold: Dp = 10.dp,
) {
    // 未填充轨道取 onSurfaceCard 的 80% 不透明度；标记改走组件私有黑白常量，不再取 theme 扩展色
    val trackColor = MaterialTheme.freshColors.onSurfaceCard.copy(alpha = TrackAlpha)
    val fillColor = MaterialTheme.colorScheme.primary
    // 标记小球黑色透明度按深浅分档：浅 10% / 深 36%（规范 6.4 第 6 类既定场景）
    val markerAlpha = if (MaterialTheme.isDarkTheme) MarkerAlphaDark else MarkerAlphaLight
    val markerDefaultColor = Color.Black.copy(alpha = markerAlpha)
    // 拖动期间的连续显示值：null = 未在拖动（展示受控 value）；拖动中按手势连续更新，
    // 避免调用方对值取整分档时圆球只能逐档跳动
    var dragValue by remember { mutableStateOf<Float?>(null) }
    val displayValue = dragValue ?: value
    // 未越过默认值 = 分档黑色；越过之后 = 白色 40%，与开关轨道变色同一节奏
    val markerColor by animateColorAsState(
        targetValue = if (displayValue > defaultValue) MarkerPassedColor
        else markerDefaultColor,
        animationSpec = tween(Motion.FastMillis, easing = Motion.Decelerate),
        label = "freshSliderMarker",
    )
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current

    // 轨道实测宽度（px）：布局侧换算圆球行程用；手势侧直接读 pointerInput 的 size
    var trackWidthPx by remember { mutableStateOf(0) }

    // pointerInput(Unit) 的协程只在首次组合启动，闭包内一律经 rememberUpdatedState 读最新值
    val currentValue by rememberUpdatedState(value)
    val currentOnValueChange by rememberUpdatedState(onValueChange)
    val currentRange by rememberUpdatedState(valueRange)
    val currentDefault by rememberUpdatedState(defaultValue)
    val currentSnapThreshold by rememberUpdatedState(snapThreshold)
    val currentHaptics by rememberUpdatedState(haptics)

    val thumbInsetPx = with(density) { ThumbInset.toPx() }
    val thumbSizePx = with(density) { ThumbSize.toPx() }
    val markerSizePx = with(density) { MarkerSize.toPx() }
    val travelPx = (trackWidthPx - thumbInsetPx * 2 - thumbSizePx).coerceAtLeast(0f)

    // 点击跳转 / 松手归位共用的动画任务：拖动起手、再次点击都会先取消它
    var settleJob by remember { mutableStateOf<Job?>(null) }
    // 拖动中吸附 / 脱出接回（磁吸补间）的任务：再次进入吸附、手势取消时中止
    var dragAnimJob by remember { mutableStateOf<Job?>(null) }
    // 手指是否仍在拖动中：吸附 / 接回补间播完时据此决定是否交还受控 value（松手后补间继续播完）
    var dragActive by remember { mutableStateOf(false) }

    // 以下槽几何供点击与拖动两套手势共用，轨道实测宽由各自手势作用域给出：
    // 值 → 圆球中心 x（px）
    fun centerPx(trackWidth: Int, v: Float): Float {
        val r = currentRange.endInclusive - currentRange.start
        if (r <= 0f) return thumbInsetPx + thumbSizePx / 2
        val travel = (trackWidth - thumbInsetPx * 2 - thumbSizePx).coerceAtLeast(1f)
        val p = ((v - currentRange.start) / r).coerceIn(0f, 1f)
        return thumbInsetPx + p * travel + thumbSizePx / 2
    }

    // 点击 x → 目标值（圆球中心对齐点击点，两端钳制在行程内）
    fun valueAt(trackWidth: Int, x: Float): Float {
        val r = currentRange.endInclusive - currentRange.start
        if (r <= 0f) return currentRange.start
        val travel = (trackWidth - thumbInsetPx * 2 - thumbSizePx).coerceAtLeast(1f)
        val p = ((x - thumbInsetPx - thumbSizePx / 2) / travel).coerceIn(0f, 1f)
        return currentRange.start + p * r
    }

    // 圆球中心到默认值标记的中心距（px），拖动吸附与点击吸附共用
    fun distanceToDefaultPx(trackWidth: Int, v: Float): Float =
        abs(centerPx(trackWidth, v) - centerPx(trackWidth, currentDefault))

    val range = valueRange.endInclusive - valueRange.start
    val progress =
        if (range > 0f) ((displayValue - valueRange.start) / range).coerceIn(0f, 1f) else 0f
    val defaultProgress =
        if (range > 0f) ((defaultValue - valueRange.start) / range).coerceIn(0f, 1f) else 0f
    val thumbOffset: Dp = with(density) { (progress * travelPx).toDp() }
    val markerX: Dp = with(density) {
        (thumbInsetPx + defaultProgress * travelPx + thumbSizePx / 2 - markerSizePx / 2).toDp()
    }

    Box(
        modifier = modifier
            .height(TrackHeight)
            .onSizeChanged { trackWidthPx = it.width }
            .clip(PillShape)
            .background(trackColor)
            // 无障碍：暴露滑块范围与当前值，读屏可通过 setProgress 直接调整
            .semantics {
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = displayValue.coerceIn(valueRange.start, valueRange.endInclusive),
                    range = valueRange,
                )
                setProgress { targetValue ->
                    val next = targetValue.coerceIn(valueRange.start, valueRange.endInclusive)
                    if (next == value) {
                        false
                    } else {
                        onValueChange(next)
                        true
                    }
                }
            }
            // 点击跳转：点轨道任意位置，圆球以微交互节奏动画滑过去；落进默认值吸附半径则
            // 吸附到默认值、动画到位补一次震动。移动越过方向判定线时拖动检测器接管
            // （Initial pass 消费事件），本检测器随之取消（与 TimeRangeSlider 的 tap/drag
            // 双 pointerInput 同款接法）
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val r = currentRange.endInclusive - currentRange.start
                    if (r <= 0f) return@detectTapGestures
                    settleJob?.cancel()
                    settleJob = null
                    dragAnimJob?.cancel()
                    dragAnimJob = null
                    dragActive = false
                    // 从当前可见位置接管：打断上一次点击 / 吸附补间也能连续续播
                    val startVisual = dragValue ?: currentValue
                    var target = valueAt(size.width, offset.x)
                    // 落点在吸附半径内 → 吸附默认值（震动等动画到位再补，落定感更实）
                    val snap = abs(
                        centerPx(size.width, target) - centerPx(size.width, currentDefault),
                    ) <= currentSnapThreshold.toPx()
                    if (snap) target = currentDefault
                    if (target == currentValue && startVisual == currentValue) {
                        dragValue = null
                        return@detectTapGestures
                    }
                    // 落定震动按起播时的受控值判定：补间中途受控值会被逐帧改写
                    val hapticOnSettle = snap && target != currentValue
                    settleJob = scope.launch {
                        dragValue = startVisual
                        animate(
                            initialValue = startVisual,
                            targetValue = target,
                            animationSpec = tween(Motion.FastMillis, easing = Motion.Decelerate),
                        ) { v, _ ->
                            dragValue = v
                            currentOnValueChange(v)
                        }
                        currentOnValueChange(target)
                        dragValue = null
                        if (hapticOnSettle) {
                            currentHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                // 拖动手势内的持久局部：吸附态、手指位置与脱出接回进度不参与组合
                var snapped = false
                var freeValue = 0f
                var rejoining = false
                var rejoinStart = 0f
                var rejoinProgress = 1f

                detectHorizontalSwipeGestures(
                    onDragStart = {
                        settleJob?.cancel()
                        settleJob = null
                        dragAnimJob?.cancel()
                        dragAnimJob = null
                        dragActive = true
                        rejoining = false
                        rejoinProgress = 1f
                        // 从当前可见位置起拖：打断点击 / 吸附补间也能连续接管、不跳回受控值
                        freeValue = dragValue ?: currentValue
                        dragValue = freeValue
                        // 起手恰好在默认值上：视为已在吸附态，起步不再重复震动
                        snapped = freeValue == currentDefault
                    },
                    onDragEnd = {
                        dragActive = false
                        val releaseVisual = dragValue
                        val visualInFlight = (snapped || rejoining) &&
                            dragAnimJob?.isActive == true
                        val rejoinInFlight = rejoining && visualInFlight
                        rejoining = false
                        if (!visualInFlight) {
                            dragAnimJob?.cancel()
                            dragAnimJob = null
                            dragValue = null
                        }
                        // 松手仍在吸附区内（外部置值等路径的兜底）：动画归位、到位补一次震动
                        if (!snapped &&
                            !rejoinInFlight &&
                            distanceToDefaultPx(size.width, currentValue) <=
                            currentSnapThreshold.toPx() &&
                            currentValue != currentDefault
                        ) {
                            val startVisual = releaseVisual ?: currentValue
                            dragValue = startVisual
                            settleJob = scope.launch {
                                animate(
                                    initialValue = startVisual,
                                    targetValue = currentDefault,
                                    animationSpec = tween(
                                        Motion.FastMillis,
                                        easing = Motion.Decelerate,
                                    ),
                                ) { v, _ ->
                                    dragValue = v
                                    currentOnValueChange(v)
                                }
                                currentOnValueChange(currentDefault)
                                dragValue = null
                                currentHaptics.performHapticFeedback(
                                    HapticFeedbackType.LongPress,
                                )
                            }
                        }
                    },
                    onDragCancel = {
                        settleJob?.cancel()
                        settleJob = null
                        dragAnimJob?.cancel()
                        dragAnimJob = null
                        dragActive = false
                        rejoining = false
                        rejoinProgress = 1f
                        dragValue = null
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        // 消费由检测器在 Initial pass 统一完成（横向定轴后父级滚动不再介入）
                        val r = currentRange.endInclusive - currentRange.start
                        if (r <= 0f) return@detectHorizontalSwipeGestures
                        val travel = (size.width - thumbInsetPx * 2 - thumbSizePx)
                            .coerceAtLeast(1f)
                        freeValue = (freeValue + dragAmount / travel * r)
                            .coerceIn(currentRange.start, currentRange.endInclusive)
                        val snapPx = currentSnapThreshold.toPx()
                        val dist = distanceToDefaultPx(size.width, freeValue)
                        var next = freeValue
                        if (snapped) {
                            // 迟滞：拖出 1.5 倍半径才脱离，避免边界抖动反复吸附震动
                            if (dist > snapPx * 1.5f) {
                                // 脱离吸附区：保留原始手指值维持迟滞，显示从当前可见位置补间接回
                                snapped = false
                                dragAnimJob?.cancel()
                                dragAnimJob = null
                                val startVisual = dragValue ?: currentDefault
                                rejoining = true
                                rejoinStart = startVisual
                                rejoinProgress = 0f
                                next = freeValue
                                dragAnimJob = scope.launch {
                                    animate(
                                        initialValue = 0f,
                                        targetValue = 1f,
                                        animationSpec = tween(
                                            Motion.FastMillis,
                                            easing = Motion.Decelerate,
                                        ),
                                    ) { p, _ ->
                                        rejoinProgress = p
                                        dragValue = rejoinStart +
                                            (freeValue - rejoinStart) * p
                                    }
                                    rejoinProgress = 1f
                                    rejoining = false
                                    dragValue = freeValue
                                    if (!dragActive) dragValue = null
                                }
                            } else {
                                next = currentDefault
                            }
                        } else if (dist <= snapPx) {
                            snapped = true
                            rejoining = false
                            next = currentDefault
                            currentHaptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            // 磁吸：从当前可见位置沿微交互节奏滑到默认值，不单帧瞬跳
                            val startVisual = dragValue ?: freeValue
                            dragAnimJob?.cancel()
                            dragAnimJob = scope.launch {
                                animate(
                                    initialValue = startVisual,
                                    targetValue = currentDefault,
                                    animationSpec = tween(
                                        Motion.FastMillis,
                                        easing = Motion.Decelerate,
                                    ),
                                ) { v, _ -> dragValue = v }
                                dragValue = currentDefault
                                if (!dragActive) dragValue = null
                            }
                        } else {
                            // 未吸附：1:1 连续跟手；脱出吸附后的接回补间内按进度插值到手指
                            dragValue = if (rejoining) {
                                rejoinStart + (freeValue - rejoinStart) * rejoinProgress
                            } else {
                                next
                            }
                        }
                        if (next != currentValue) currentOnValueChange(next)
                    },
                )
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        // 填充层：胶囊右端的半圆帽圆心恰与圆球球心重合（右缘 = 球心 + TrackHeight/2，
        // 即比球右缘多出一个 ThumbInset），PillShape 圆帽均匀包住圆球一圈，与设计图一致
        Box(
            modifier = Modifier
                .width(thumbOffset + TrackHeight)
                .fillMaxHeight()
                .clip(PillShape)
                .background(fillColor),
        )
        // 默认值标记：压在填充层上、垫在圆球下，吸附时被圆球自然遮住
        Box(
            modifier = Modifier
                .offset(x = markerX)
                .size(MarkerSize)
                .background(markerColor, CircleShape),
        )
        // 白色圆球：与 FreshSwitch 同写法，offset 只负责水平行程，垂直由父容器居中
        Box(
            modifier = Modifier
                .padding(start = ThumbInset)
                .offset(x = thumbOffset)
                .size(ThumbSize)
                .background(Color.White, CircleShape),
        )
    }
}
