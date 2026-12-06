package com.fangyi.freshui.motion

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.fangyi.freshui.theme.isGlassStyleEnabled
import dev.chrisbanes.haze.HazeState

/**
 * 玻璃按钮的按压反馈（玻璃/非玻璃二选一）：[state] 非空且玻璃材质开启（
 * [isGlassStyleEnabled]，含 API 31+ 门控）走 Q弹按压放大（[pressScale]：官方软弹簧
 * 果冻过冲 + 沿轮廓加色提亮）；否则维持 [pressFeedback]（硬节奏缩放提亮）。接在带 clip
 * 的图层（柔影等）之前——投影随组件一起放大。
 * [pressedScale] 属动效由调用点自定（顶栏胶囊 1.10、导航胶囊 1.15），不进样式。
 *
 * [state] 与底材 [com.fangyi.freshui.effect.glassSurface] 的 state 参数同源传入：
 * 两者门控口径一致，不会出现「玻璃底 + 实心按压」或反过来的混搭。
 *
 * **为什么在 `ui.motion` 而不是材质层**：它是 [pressScale] / [pressFeedback] 二选一的
 * 组合，本质是动效；放在 effect 会让 effect 反向依赖 motion（层序 theme ← effect ←
 * motion ← component）。
 */
@Composable
fun Modifier.glassPressFeedback(
    interactionSource: InteractionSource,
    shape: Shape,
    state: HazeState? = null,
    pressedScale: Float = 1.10f,
): Modifier = then(
    if (state != null && isGlassStyleEnabled()) {
        Modifier.pressScale(
            interactionSource = interactionSource,
            shape = shape,
            pressedScale = pressedScale,
        )
    } else {
        Modifier.pressFeedback(
            interactionSource = interactionSource,
            shape = shape,
            scale = pressedScale,
        )
    },
)
