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
 * 玻璃分支的按压语义见 [pressScale]：指尖滑出玻璃边界但未松手时保持放大，真正抬手
 * 才回弹——照 `PressInteraction.Cancel` 立即回弹会读作「按着按着按钮自己缩了」。
 * 与指尖高光（[liquid]）的跟手口径一致：手指还在屏上，按压就还在。该行为**只在玻璃
 * 分支开启**（[pressScale] 的 `holdOutsideBounds` 只在这里传 true）：玻璃材质关闭后
 * 走 [pressFeedback]，`Cancel` 一律立即回弹，手感与改动前完全一致。
 *
 * [liquid]（可选）：给按钮 / 胶囊挂一条**只观察不消费**的手势（[liquidGlassGesture]，
 * `deform = false`）——按住时逐帧报告指尖位置，边光与光斑因此真正跟手；按钮不做形变
 * （尺寸小、周围没有留白，位移会被容器裁或压到邻粒），所以只取位置与按压进度，
 * 调用点把 `glassSurface(lightOrigin / spotStrength / spotSpread)` 接到同一个状态即可。
 * 手势不消费任何事件：点击、长按、滚动照常。玻璃关闭（[state] 为 null 或开关关）或
 * [enabled] 为 false 时不挂手势，状态恒为无效果值。
 *
 * 为什么不用 `InteractionSource` 的 `PressInteraction.Press.pressPosition`：那里只有按下
 * 那一刻的位置，`Release` 之前没有第二个采样点——按住滑动时光斑会僵在原地。触摸位置
 * 必须逐帧从指针事件里拿。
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
    liquid: LiquidGlassState? = null,
    enabled: Boolean = true,
): Modifier {
    val glassOn = state != null && isGlassStyleEnabled()
    return this
        .then(
            // 禁用态不发按压事件（pressScale 自然不动），手势也一起关：否则禁用的按钮
            // 仍会在按下时亮一颗光斑，读作「可以点」
            if (glassOn && liquid != null && enabled) {
                Modifier.liquidGlassGesture(liquid, enabled = true, deform = false)
            } else {
                Modifier
            },
        )
        .then(
            if (glassOn) {
                Modifier.pressScale(
                    interactionSource = interactionSource,
                    shape = shape,
                    pressedScale = pressedScale,
                    // 按住滑出边界仍保持放大：只属玻璃材质，非玻璃分支（pressFeedback）
                    // 保持原行为
                    holdOutsideBounds = true,
                )
            } else {
                Modifier.pressFeedback(
                    interactionSource = interactionSource,
                    shape = shape,
                    scale = pressedScale,
                )
            },
        )
}
