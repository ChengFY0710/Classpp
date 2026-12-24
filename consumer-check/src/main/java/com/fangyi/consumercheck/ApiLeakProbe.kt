package com.fangyi.consumercheck

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.BottomSelectSheet
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.effect.activeMaterialMode
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.PopupGlassCard
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.theme.LocalMaterialMode
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.MenuShape
import com.fangyi.freshui.theme.SheetShape
import com.fangyi.freshui.theme.currentMaterialMode

/**
 * 独立 consumer 编译探针：本模块只 `implementation` 依赖 :freshui，不含 haze / kyant
 * 任何直接声明。下面每个引用都刻意触达 :freshui 公开签名里出现的第三方类型——解析
 * 通过即证明这些类型随 `api` 传递；任何一处降回 `implementation` 都会让
 * `:consumer-check:compileDebugKotlin` 编译失败。
 *
 * 覆盖清单：
 * - dev.chrisbanes.haze.HazeState / HazeInput.Sources（haze-core）：
 *   [hazeSources] 的参数与返回值，[probeGlass] 的参数类型，
 *   [probeOverlaySheet] / [probeBottomSelectSheet] / [probePopupMenu] / [probePopupGlassCard]
 *   的采样状态参数
 * - dev.chrisbanes.haze.blur.HazeBlurStyle（haze-blur）：[probeGlass] / [probePopupGlassCard]
 *   的参数类型
 * - dev.chrisbanes.haze.glass.GlassStyle（haze-glass）：[probePopupGlassCard] 的玻璃
 *   样式参数（motion 层公开签名）
 * - androidx.compose.ui.graphics.Shape：[glassSurface] 与 [PopupGlassCard] 的 shape 参数只
 *   暴露 Compose `Shape`，不再要求 Haze 自家形状类型；kyant shapes 的 [MenuShape] /
 *   [SheetShape] 直接传入即可编译（[probeGlass] / [probePopupGlassCard]）
 * - com.kyant.shapes.RoundedRectangle / UnevenRoundedRectangle：库公开形状常量
 *   [MenuShape] / [SheetShape] 的实际类型
 */
@Suppress("unused")
@Composable
private fun probeGlass(
    state: dev.chrisbanes.haze.HazeState,
    blurStyle: dev.chrisbanes.haze.blur.HazeBlurStyle,
    glassShape: Shape,
): Pair<dev.chrisbanes.haze.HazeInput.Sources, Modifier> =
    Pair(
        hazeSources(state),
        Modifier.glassSurface(
            state = state,
            containerColor = Color.White,
            tint = null,
            shape = glassShape,
        ),
    )

@Suppress("unused")
@Composable
private fun probeMaterialMode(state: dev.chrisbanes.haze.HazeState) {
    CompositionLocalProvider(LocalMaterialMode provides MaterialMode.Plain) {
        val current: MaterialMode = currentMaterialMode()
        val active: MaterialMode = activeMaterialMode(state)
        if (current != active) return@CompositionLocalProvider
    }
}

@Suppress("unused")
@Composable
private fun probeGlassPress(): Modifier =
    Modifier.glassPressFeedback(
        interactionSource = MutableInteractionSource(),
        shape = SheetShape,
    )

@Suppress("unused")
@Composable
private fun probePopupGlassCard(
    state: dev.chrisbanes.haze.HazeState,
    glassStyle: dev.chrisbanes.haze.glass.GlassStyle,
    blurStyle: dev.chrisbanes.haze.blur.HazeBlurStyle,
) {
    PopupGlassCard(
        shape = SheetShape,
        shadowElevation = 0.dp,
        spotShadowColor = Color.Black,
        hazeState = state,
        glassStyle = glassStyle,
        blurStyle = blurStyle,
    ) {}
}

@Suppress("unused")
@Composable
private fun probeOverlaySheet(state: dev.chrisbanes.haze.HazeState) {
    OverlaySheet(
        title = "probe",
        rightAction = SheetTopAction(
            label = "close",
            icon = FreshIcons.CheckmarkCircle,
            containerColor = Color.Transparent,
            contentColor = Color.Black,
            onClick = {},
        ),
        onDismiss = {},
        hazeState = state,
    ) {}
}

@Suppress("unused")
@Composable
private fun probeBottomSelectSheet(state: dev.chrisbanes.haze.HazeState) {
    BottomSelectSheet(
        title = "probe",
        cancelLabel = "cancel",
        confirmLabel = "confirm",
        onDismiss = {},
        hazeState = state,
    ) {}
}

@Suppress("unused")
@Composable
private fun probePopupMenu(state: dev.chrisbanes.haze.HazeState) {
    PopupMenuPopup(
        expanded = false,
        onDismiss = {},
        sections = emptyList(),
        hazeState = state,
    )
}

@Suppress("unused")
private fun probeShapes(): Pair<com.kyant.shapes.RoundedRectangle, com.kyant.shapes.UnevenRoundedRectangle> =
    Pair(MenuShape, SheetShape)

/** [glassSurface] 与 [PopupGlassCard] 以 kyant 形状直接作 `shape: Shape` 实参编译通过（不再有 Haze 形状专用类型）。 */
@Suppress("unused")
@Composable
private fun probeKyantShapesAsGlassShape(state: dev.chrisbanes.haze.HazeState) {
    Modifier.glassSurface(
        state = state,
        containerColor = Color.White,
        shape = MenuShape,
    )
    PopupGlassCard(
        shape = SheetShape,
        shadowElevation = 0.dp,
        spotShadowColor = Color.Black,
        hazeState = state,
    ) {}
}
