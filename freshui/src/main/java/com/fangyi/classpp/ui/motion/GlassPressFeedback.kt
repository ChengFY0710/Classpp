package com.fangyi.classpp.ui.motion

import android.os.Build
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.kyant.backdrop.Backdrop

/**
 * 玻璃按钮的按压反馈（玻璃/非玻璃二选一）：[backdrop] 非空且 API 31+ 走 Q弹按压
 * 放大（[pressScale]：官方软弹簧果冻过冲 + 沿轮廓加色提亮）；否则维持 [pressFeedback]
 * （硬节奏缩放提亮）。接在带 clip 的图层（柔影等）之前——投影随组件一起放大。
 * [pressedScale] 属动效由调用点自定（顶栏胶囊 1.10、导航胶囊 1.15），不进样式。
 *
 * **为什么在 `ui.motion` 而不是 `ui.theme`**：它是 [pressScale] / [pressFeedback] 二选一的
 * 组合，本质是动效；放在 theme 会让 theme 反向依赖 motion（层序 theme ← effect ← motion ←
 * component）。底材（`glassSurface` / `LiquidGlassStyle`）仍留在 theme——那是材质令牌。
 */
@Composable
fun Modifier.glassPressFeedback(
    interactionSource: InteractionSource,
    shape: Shape,
    backdrop: Backdrop?,
    pressedScale: Float = 1.10f,
): Modifier = then(
    if (backdrop != null && Build.VERSION.SDK_INT >= 31) {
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
