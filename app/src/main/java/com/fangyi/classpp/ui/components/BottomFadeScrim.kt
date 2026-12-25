package com.fangyi.classpp.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.component.GradientOverhang
import com.fangyi.freshui.component.NavReserve
import com.fangyi.freshui.theme.LocalNavigationBarHeight

/** 遮罩总高：系统 inset + 导航胶囊区 + 上沿延伸（几何与 BottomNavBar 同源，见其常量） */
@Composable
private fun scrimHeight(): Dp =
    LocalNavigationBarHeight.current + NavReserve + GradientOverhang

/** 渐变本体：底部 [fadeColor]、向上渐隐到透明（两种显隐模式共用同一材质）。 */
@Composable
private fun scrimBrush(fadeColor: Color): Brush =
    Brush.verticalGradient(
        0f to Color.Transparent,
        1f to fadeColor,
    )

/**
 * 底部渐变遮罩：全宽垂直渐变（底部 [fadeColor] → 向上透明），盖住滚进导航栏区域的
 * 页面内容。原为 BottomNavBar 内置层，现下沉为各页面自绘——切 tab 转场中遮罩随页面
 * 一起滑动，页面也因此能自带不同的遮罩。[fadeColor] 默认页面底色 background；
 * 页面底换色的样式（如课表「明快清新」页面底为 surface）由调用方传入同色，
 * 遮罩终点才能与页面底对齐。调用方负责对齐
 * （如 Modifier.align(Alignment.BottomCenter)）与压在滚动内容之上、页面浮层之下的层序。
 *
 * 两种显隐模式：
 * - [progress] 为 null（默认）：[visible] 驱动 AnimatedVisibility 补间滑入/滑出，与
 *   MainActivity 的导航栏共用 [Motion.EditMillis] + [Motion.Overlay] 规格，同一状态
 *   翻转同帧启动、同一条曲线（编辑态/全屏浮层在场时随导航栏一同下移出屏）。
 * - [progress] 非 null：转场跟手模式，常驻挂载、不用补间——translationY =
 *   (1 - progress) × 自身高度，progress 0→1 恰好从屏幕底外一比一升入落位，反向
 *   一比一沉出。位移在 graphicsLayer 内逐帧读取，调用方拖拽/吸附改进度不触发重组；
 *   在场与否由调用方的挂载条件决定（[visible] 不参与）。手势驱动转场的页面用这个
 *   模式让遮罩与转场同一进度源跟手（日程页 01↔02，见 DayScreen）。
 *
 * [enterDelayMillis] 仅作用于补间显隐模式的入场：需要与同位置浮层（如编辑态底部
 * [com.fangyi.freshui.component.ActionRow]）一起、等导航栏退场后再升入时使用；
 * 退场不延迟，保持与浮层同帧滑出。
 */
@Composable
fun BottomFadeScrim(
    visible: Boolean = true,
    modifier: Modifier = Modifier,
    progress: (() -> Float)? = null,
    fadeColor: Color = MaterialTheme.colorScheme.background,
    enterDelayMillis: Int = 0,
) {
    if (progress != null) {
        Box(
            modifier
                .fillMaxWidth()
                .height(scrimHeight())
                .graphicsLayer {
                    translationY = (1f - progress().coerceIn(0f, 1f)) * size.height
                }
                .background(scrimBrush(fadeColor)),
        )
    } else {
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(
                animationSpec = tween(
                    durationMillis = Motion.EditMillis,
                    delayMillis = enterDelayMillis,
                    easing = Motion.Overlay,
                ),
            ) { it } + fadeIn(
                tween(
                    durationMillis = Motion.EditMillis,
                    delayMillis = enterDelayMillis,
                    easing = Motion.Overlay,
                ),
            ),
            exit = slideOutVertically(
                animationSpec = tween(Motion.EditMillis, easing = Motion.Overlay),
            ) { it } + fadeOut(tween(Motion.EditMillis, easing = Motion.Overlay)),
            modifier = modifier,
        ) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(scrimHeight())
                    .background(scrimBrush(fadeColor)),
            )
        }
    }
}
