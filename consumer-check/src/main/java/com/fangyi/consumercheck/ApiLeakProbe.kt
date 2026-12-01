package com.fangyi.consumercheck

import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.theme.MenuShape
import com.fangyi.freshui.theme.SheetShape
import com.fangyi.freshui.theme.glassSurface

/**
 * 独立 consumer 编译探针：本模块只 `implementation` 依赖 :freshui，不含 haze / kyant
 * 任何直接声明。下面每个引用都刻意触达 :freshui 公开签名里出现的第三方类型——解析
 * 通过即证明这些类型随 `api` 传递；任何一处降回 `implementation` 都会让
 * `:consumer-check:compileDebugKotlin` 编译失败。
 *
 * 覆盖清单（与 issue 逐一对应）：
 * - dev.chrisbanes.haze.HazeState / HazeInput.Sources（haze-core）：
 *   [hazeSources] 的参数与返回值，[probeHaze] 的参数类型
 * - dev.chrisbanes.haze.blur.HazeBlurStyle（haze-blur）：[probeHaze] 的参数类型
 * - com.kyant.backdrop.Backdrop / shadow.Shadow：[glassSurface] 的公开参数，
 *   透传自 com.fangyi.freshui.theme.glassSurface
 * - com.kyant.shapes.RoundedRectangle / UnevenRoundedRectangle：库公开形状常量
 *   [MenuShape] / [SheetShape] 的实际类型
 */
@Suppress("unused")
private fun probeHaze(
    state: dev.chrisbanes.haze.HazeState,
    blurStyle: dev.chrisbanes.haze.blur.HazeBlurStyle,
    backdrop: com.kyant.backdrop.Backdrop?,
    shadow: com.kyant.backdrop.shadow.Shadow?,
    shape: Shape,
): Pair<dev.chrisbanes.haze.HazeInput.Sources, Modifier> =
    Pair(hazeSources(state), Modifier.glassSurface(
        shape = shape,
        containerColor = Color.White,
        backdrop = backdrop,
        shadow = shadow,
    ))

@Suppress("unused")
private fun probeShapes(): Pair<com.kyant.shapes.RoundedRectangle, com.kyant.shapes.UnevenRoundedRectangle> =
    Pair(MenuShape, SheetShape)
