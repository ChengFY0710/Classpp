package com.fangyi.consumercheck

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.theme.MenuShape
import com.fangyi.freshui.theme.SheetCardGlassShape
import com.fangyi.freshui.theme.SheetShape

/**
 * 独立 consumer 编译探针：本模块只 `implementation` 依赖 :freshui，不含 haze / kyant
 * 任何直接声明。下面每个引用都刻意触达 :freshui 公开签名里出现的第三方类型——解析
 * 通过即证明这些类型随 `api` 传递；任何一处降回 `implementation` 都会让
 * `:consumer-check:compileDebugKotlin` 编译失败。
 *
 * 覆盖清单：
 * - dev.chrisbanes.haze.HazeState / HazeInput.Sources（haze-core）：
 *   [hazeSources] 的参数与返回值，[probeGlass] 的参数类型
 * - dev.chrisbanes.haze.blur.HazeBlurStyle（haze-blur）：[probeGlass] 的参数类型
 * - dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape（haze-glass）：
 *   [glassSurface] 的 shape 参数与 [SheetCardGlassShape] 的实际类型
 * - com.kyant.shapes.RoundedRectangle / UnevenRoundedRectangle：库公开形状常量
 *   [MenuShape] / [SheetShape] 的实际类型
 */
@Suppress("unused")
@Composable
private fun probeGlass(
    state: dev.chrisbanes.haze.HazeState,
    blurStyle: dev.chrisbanes.haze.blur.HazeBlurStyle,
    glassShape: dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape,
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
private fun probeShapes(): Pair<com.kyant.shapes.RoundedRectangle, com.kyant.shapes.UnevenRoundedRectangle> =
    Pair(MenuShape, SheetShape)

@Suppress("unused")
private fun probeGlassShape(): dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape =
    SheetCardGlassShape
