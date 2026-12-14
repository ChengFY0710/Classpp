package com.fangyi.freshui.effect

import androidx.compose.animation.core.LinearEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect

/**
 * Haze 2 的采样输入：本项目每个 [HazeState] 只承载「本页 / 本浮层滚动内容」一组源。
 * selection 固定 [HazeSourceSelection.Behind]（Haze 2 默认值，显式写出以锁定约定）：
 * 只采样 z 序位于最近祖先 hazeSource 之后的源，无匹配祖先时回退为全部源。
 * 项目**禁用 [HazeSourceSelection.All]**（见 docs/AGENTS.md）：它会无视 z 序采集
 * state 的全部源，效果与源交叠时会把前景 / 自身内容一并采进模糊——DayAdjustSheet /
 * AiChatOverlay / AiConversationsSheet 三处闪退的根因，统一改 Behind 后真机确认修复
 * （2026-11-07）。
 * [HazeSourceRetention.KeepLastFrame] 与 Haze 2 默认一致：源短暂不可用时保留上一帧，
 * 避免切换 / 重组瞬间闪空。
 *
 * 归属 `ui.effect` 层（effect ← theme，motion / component → effect）：磨砂样式是纯表现层能力，
 * 顶栏与弹层共用，不能挂在某一个组件包里，否则 motion 要反向依赖 components。
 */
fun hazeSources(state: HazeState): HazeInput.Sources =
    HazeInput.Sources(
        state = state,
        selection = HazeSourceSelection.Behind,
        retention = HazeSourceRetention.KeepLastFrame,
    )

/** 顶栏磨砂的 tint 默认浓度（[hazeTopBarStyle] 的 `tintAlpha` 默认值）。 */
const val HazeTopBarTintAlpha = 0.30f

/**
 * 顶栏渐变磨砂：默认顶部最强、向下线性渐弱（vertical 1→0 + LinearEasing），磨砂 tint 30%。
 *
 * 1.x 的 `hazeEffect { blurRadius = ...; progressive = ...; tints = ... }` 在 2.0 改为
 * 不可变、可共享的 [HazeBlurStyle]：属性写入变成 Style 函数，tint 由 [HazeColorEffect] 工厂创建。
 * [opacity] 供课表头 / 编辑栏随滚动进度渐入（旧 `alpha = progress`），传 null 表示恒 1
 * （设置 / 待办 / 日程等静态顶栏与 Preview）。
 * [endIntensity] 是渐变**底部**的模糊强度：null / 0 即默认的「上实下虚」；传 1 则整块
 * 均匀满强度（课表页有背景图时展开态用，顶栏整体压在照片上、不需要向下让位）。
 * [tintAlpha] 是 tint 染色浓度：默认 [HazeTopBarTintAlpha]（30%）；课表页顶栏压在
 * 背景图上时由调用方降到 15%——展开态整块均匀磨砂，30% 白纱在照片上偏糊。
 *
 * 2.1 起 `HazeBlurStyle { }` 按 identity 比较（2.0.1 按值比较）：每次重组新建实例会被判为
 * 「样式变了」，触发效果重解析 + 重绘；同时 Style 块可以读快照状态，变化时由效果节点
 * 重新解析并重绘，不重组调用点。故 remember 的键是进度 [State] 的**身份**而不是它当前的值：
 * 宿主 remember 一次 State（滚动派生值）后，进度逐帧变化既不新建 Style、也不重组。
 * 调用方不得传入每次重组都新建的 State——那等于退回逐帧重建。
 */
@Composable
fun hazeTopBarStyle(
    radius: Dp = 18.dp,
    opacity: State<Float>? = null,
    endIntensity: State<Float>? = null,
    tintAlpha: Float = HazeTopBarTintAlpha,
): HazeBlurStyle {
    val tint = MaterialTheme.freshColors.hazeTint
    return remember(radius, tint, opacity, endIntensity, tintAlpha) {
        HazeBlurStyle {
            blurRadius(radius)
            progressive(
                HazeProgressive.verticalGradient(
                    easing = LinearEasing,
                    startIntensity = 1f,
                    endIntensity = (endIntensity?.value ?: 0f).coerceIn(0f, 1f),
                )
            )
            colorEffects(listOf(HazeColorEffect.tint(tint.copy(alpha = tintAlpha))))
            noiseFactor(0f)
            alpha((opacity?.value ?: 1f).coerceIn(0f, 1f))
        }
    }
}

/**
 * 白卡 / 浮层卡磨砂：磨砂 tint 60%（弹出菜单卡、周数选择卡、底部选择卡同款配方）。
 * [radius] 由调用方给出：白卡 12dp，底部选择卡用自己的 CardBlurRadius。
 * [tintAlpha] 染色浓度（0~1）：越大玻璃越「实」、背景越淡；调用点可单独覆盖，
 * 默认 60% 与既有观感一致。
 * [tint] 纱色：默认跟随主题 `hazeTint`（浅色白提亮、深色黑压暗）；课表「明快清新」+
 * 背景图时传课程色，让磨砂卡保留课程色身份。
 *
 * 同 [hazeTopBarStyle]：2.1 的 Style 按 identity 比较，必须 remember，否则每次重组
 * （含 [PopupGlassCard] 默认参数求值）都会新建实例并让效果失效一次。
 */
@Composable
internal fun hazeCardStyle(
    radius: Dp = 12.dp,
    tintAlpha: Float = 0.6f,
    tint: Color = MaterialTheme.freshColors.hazeTint,
): HazeBlurStyle {
    return remember(radius, tintAlpha, tint) {
        HazeBlurStyle {
            blurRadius(radius)
            colorEffects(listOf(HazeColorEffect.tint(tint.copy(alpha = tintAlpha))))
            noiseFactor(0f)
        }
    }
}
