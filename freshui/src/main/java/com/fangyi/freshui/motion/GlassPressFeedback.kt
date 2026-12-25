package com.fangyi.freshui.motion

import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Shape

/**
 * 材质按钮的按压反馈（玻璃 / 磨砂 / 普通三材质共用）：统一走 Q弹按压放大
 * （[pressScale]：官方软弹簧果冻过冲 + 沿轮廓加色提亮），不再按材质回退普通按压。
 * 接在带 clip 的图层（柔影等）之前——投影随组件一起放大。
 * [pressedScale] 属动效由调用点自定（顶栏胶囊与导航胶囊均为 1.10），不进样式。
 *
 * 按压语义见 [pressScale]：指尖滑出边界但未松手时保持放大，真正抬手
 * 才回弹——照 `PressInteraction.Cancel` 立即回弹会读作「按着按着按钮自己缩了」。
 * 与指尖高光（[liquid]）的跟手口径一致：手指还在屏上，按压就还在。该行为经
 * [pressScale] 的 `holdOutsideBounds = true` 对三材质统一开启。
 *
 * [liquid]（可选）：指尖高光（边光指向 + 光斑 + 松手扩散）的状态机，交给 [pressScale]
 * 的指针探针**统一驱动**——按下、逐帧位置、抬起与「被滚动抢走」都取自同一份采样，
 * 因此放大与高光永远同进同出（旧的「独立挂一条 liquidGlassGesture」会让两条探针各跑一遍，
 * 且 stolen 判定不一致：放大收了、光斑还在跟手）。按钮不做形变（尺寸小、周围没有留白，
 * 位移会被容器裁或压到邻粒），所以只取位置与按压进度，调用点把
 * `glassSurface(lightOrigin / spotStrength / spotSpread)` 接到同一个状态即可。
 * 手势不消费任何事件：点击、长按、滚动照常。[enabled] 为 false 时不驱动液态（禁用态
 * 传 null —— clickable 在 disabled 时不发 Press，手势却仍会观察到按下，读作「可以点」）。
 * [liquidDeform] 为 true 时同一条探针把拖动位移也写进液态形变（宿主另挂
 * `liquidGlassLayer`），默认 false 只跟手不形变。[claimDrag] 为 true 时拖过触摸阈值后
 * 由本探针接管（consume）位移，外层 draggable（如浮层顶栏下拉关闭）不会被触发。
 *
 * 为什么不用 `InteractionSource` 的 `PressInteraction.Press.pressPosition`：那里只有按下
 * 那一刻的位置，`Release` 之前没有第二个采样点——按住滑动时光斑会僵在原地。触摸位置
 * 必须逐帧从指针事件里拿。
 *
 * **为什么在 `ui.motion` 而不是材质层**：它是 [pressScale] 的组合与状态机，本质是动效；
 * 放在 effect 会让 effect 反向依赖 motion（层序 theme ← effect ← motion ← component）。
 */
@Composable
fun Modifier.glassPressFeedback(
    interactionSource: InteractionSource,
    shape: Shape,
    pressedScale: Float = 1.10f,
    liquid: LiquidGlassState? = null,
    liquidDeform: Boolean = false,
    claimDrag: Boolean = false,
    enabled: Boolean = true,
): Modifier = this.pressScale(
    interactionSource = interactionSource,
    shape = shape,
    pressedScale = pressedScale,
    holdOutsideBounds = true,
    liquid = if (enabled) liquid else null,
    liquidDeform = liquidDeform,
    claimDrag = if (enabled) claimDrag else false,
)
