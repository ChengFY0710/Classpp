package com.fangyi.freshui.motion

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape
import com.fangyi.freshui.theme.isGlassStyleEnabled
import dev.chrisbanes.haze.HazeState

/**
 * 材质按钮的按压反馈（三态材质）：[state] 非空且当前为玻璃材质（[isGlassStyleEnabled]，
 * 即 `Glass` + API 31+ 门控）走 Q弹按压放大（[pressScale]：官方软弹簧果冻过冲 + 沿轮廓
 * 加色提亮）；磨砂与普通材质维持 [pressFeedback]（硬节奏缩放提亮）——磨砂只保留高斯
 * 模糊与染色，不含 Q弹 / 液态。接在带 clip 的图层（柔影等）之前——投影随组件一起放大。
 * [pressedScale] 属动效由调用点自定（顶栏胶囊 1.10、导航胶囊 1.15），不进样式。
 *
 * [state] 与底材 [com.fangyi.freshui.effect.glassSurface] 的 state 参数同源传入：
 * 两者门控口径一致，不会出现「玻璃底 + 实心按压」或反过来的混搭。
 *
 * 玻璃分支的按压语义见 [pressScale]：指尖滑出玻璃边界但未松手时保持放大，真正抬手
 * 才回弹——照 `PressInteraction.Cancel` 立即回弹会读作「按着按着按钮自己缩了」。
 * 与指尖高光（[liquid]）的跟手口径一致：手指还在屏上，按压就还在。该行为**只在玻璃
 * 分支开启**（[pressScale] 的 `holdOutsideBounds` 只在这里传 true）：磨砂 / 普通材质
 * 走 [pressFeedback]，`Cancel` 一律立即回弹，手感与改动前完全一致。
 *
 * [liquid]（可选）：指尖高光（边光指向 + 光斑 + 松手扩散）的状态机，交给 [pressScale]
 * 的指针探针**统一驱动**——按下、逐帧位置、抬起与「被滚动抢走」都取自同一份采样，
 * 因此放大与高光永远同进同出（旧的「独立挂一条 liquidGlassGesture」会让两条探针各跑一遍，
 * 且 stolen 判定不一致：放大收了、光斑还在跟手）。按钮不做形变（尺寸小、周围没有留白，
 * 位移会被容器裁或压到邻粒），所以只取位置与按压进度，调用点把
 * `glassSurface(lightOrigin / spotStrength / spotSpread)` 接到同一个状态即可。
 * 手势不消费任何事件：点击、长按、滚动照常。玻璃材质未生效（[state] 为 null、磨砂 /
 * 普通材质、低于 API 31）或 [enabled] 为 false 时既不挂手势也不挂探针，状态恒为无效果值。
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
    return this.then(
        if (glassOn) {
            Modifier.pressScale(
                interactionSource = interactionSource,
                shape = shape,
                pressedScale = pressedScale,
                // 按住滑出边界仍保持放大：只属玻璃材质，非玻璃分支（pressFeedback）
                // 保持原行为
                holdOutsideBounds = true,
                // 指尖高光与放大共用这一条探针（见 KDoc）；禁用态传 null —— clickable 在
                // disabled 时不发 Press，手势却仍会观察到按下，读作「可以点」
                liquid = if (enabled) liquid else null,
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
