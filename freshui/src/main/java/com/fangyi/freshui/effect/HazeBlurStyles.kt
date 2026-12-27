package com.fangyi.freshui.effect

import androidx.compose.animation.core.LinearEasing
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeSourceRetention
import dev.chrisbanes.haze.HazeSourceSelection
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.LocalHazePerformanceMode
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import kotlin.math.abs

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

/** 顶栏磨砂的 tint 默认浓度（[hazeTopBarStyle] 的 `tintAlpha` 默认值，36%）。 */
const val HazeTopBarTintAlpha = 0.36f

/**
 * 顶栏渐变磨砂：默认顶部最强、向下线性渐弱（vertical 1→0 + LinearEasing），磨砂 tint 36%。
 *
 * 1.x 的 `hazeEffect { blurRadius = ...; progressive = ...; tints = ... }` 在 2.0 改为
 * 不可变、可共享的 [HazeBlurStyle]：属性写入变成 Style 函数，tint 由 [HazeColorEffect] 工厂创建。
 * [opacity] 供课表头 / 编辑栏随滚动进度渐入（旧 `alpha = progress`），传 null 表示恒 1
 * （设置 / 待办 / 日程等静态顶栏与 Preview）。
 * [endIntensity] 是渐变**底部**的模糊强度：null / 0 即默认的「上实下虚」；传 1 则整块
 * 均匀满强度（课表页有背景图且选均匀模糊时，展开态取 1、随折叠进度渐回 0）。
 * [tintAlpha] 是 tint 染色浓度：默认 [HazeTopBarTintAlpha]（36%）；课表页顶栏压在
 * 背景图上时不再叠白/黑纱，改由 [brightness] 对采样背景做乘性亮度（浅色提亮 / 深色压暗），
 * 保留照片自身的色彩与对比、观感不发灰。
 *
 * [brightness] 非 0 时启用乘性亮度并忽略 [tintAlpha]：把采样到的背景 RGB 按
 * (1 + brightness) 缩放（正值提亮、负值压暗，钳入 0–2），只作用于模糊采样输出，
 * 不回写页面底图；非模糊兜底（API 31 以下 scrim）仍用 [tint] 以 |brightness| 为
 * alpha 叠纱，方向应与主题 tint 一致（浅色正向提亮、深色负向压暗）。
 *
 * 2.1 起 `HazeBlurStyle { }` 按 identity 比较（2.0.1 按值比较）：每次重组新建实例会被判为
 * 「样式变了」，触发效果重解析 + 重绘；同时 Style 块可以读快照状态，变化时由效果节点
 * 重新解析并重绘，不重组调用点。故 remember 的键是进度 [State] 的**身份**而不是它当前的值：
 * 宿主 remember 一次 State（滚动派生值）后，进度逐帧变化既不新建 Style、也不重组。
 * 调用方不得传入每次重组都新建的 State——那等于退回逐帧重建。
 */
@Composable
fun hazeTopBarStyle(
    radius: Dp = 12.dp,
    opacity: State<Float>? = null,
    endIntensity: State<Float>? = null,
    tintAlpha: Float = HazeTopBarTintAlpha,
    brightness: Float = 0f,
): HazeBlurStyle {
    val tint = MaterialTheme.freshColors.hazeTint
    // 乘性亮度滤镜：按 (1 + brightness) 缩放采样背景 RGB，保留色彩与对比
    val brightnessFilter = remember(brightness) {
        if (brightness == 0f) {
            null
        } else {
            val factor = (1f + brightness).coerceIn(0f, 2f)
            ColorFilter.colorMatrix(
                ColorMatrix().apply { setToScale(factor, factor, factor, 1f) },
            )
        }
    }
    return remember(radius, tint, opacity, endIntensity, tintAlpha, brightness) {
        HazeBlurStyle {
            blurRadius(radius)
            progressive(
                HazeProgressive.verticalGradient(
                    easing = LinearEasing,
                    startIntensity = 1f,
                    endIntensity = (endIntensity?.value ?: 0f).coerceIn(0f, 1f),
                )
            )
            if (brightnessFilter != null) {
                colorEffects(listOf(HazeColorEffect.colorFilter(brightnessFilter)))
                // API 31 以下无模糊走 scrim 兜底：沿用原染色语义（白纱提亮 / 黑纱压暗）
                fallbackColorEffect(
                    HazeColorEffect.tint(tint.copy(alpha = abs(brightness).coerceIn(0f, 1f))),
                )
            } else {
                colorEffects(listOf(HazeColorEffect.tint(tint.copy(alpha = tintAlpha))))
            }
            noiseFactor(0f)
            alpha((opacity?.value ?: 1f).coerceIn(0f, 1f))
        }
    }
}

/**
 * 顶栏渐进模糊的渐显距离：内容进入顶栏底缘后，再滚动这么多距离模糊从 0 渐显到 1。
 * 各页顶栏共用同一档（课表页顶栏按自己的日期带高度渐显，不取本值）。
 */
val TopBarBlurFadeDistance: Dp = 24.dp

/**
 * 顶栏渐进模糊向下多画的延伸量：模糊绘制节点比顶栏布局高度多向下延伸这么多，
 * 只在绘制层多模糊一截（渐变随之延长、底缘仍有少量残余强度并在这段内渐隐到 0），
 * 不占位、不顶起内容、不改原有布局与手势区（课表页顶栏不取本值）。
 */
val TopBarBlurOverhang: Dp = 12.dp

/**
 * 顶栏模糊绘制节点向下扩展 [overhang]（默认 [TopBarBlurOverhang]）但保持布局高度不变：
 * 节点尺寸须由父约束给定（`matchParentSize` / 固定高度容器），内部按「父给高度 + 下探」
 * 测量并绘制（[hazeBlur] 与冻结层都量到扩展后的高度），对外仍上报原高度——父容器不裁剪
 * 时多出的部分画到顶栏下方内容上。必须挂在 `hazeBlur` 之外（同一条修饰符链的左侧），
 * 模糊节点本身才量到扩展高度；无界高度时退化为不改尺寸。
 */
fun Modifier.topBarBlurOverhang(overhang: Dp = TopBarBlurOverhang): Modifier =
    layout { measurable, constraints ->
        if (!constraints.hasBoundedHeight || !constraints.hasBoundedWidth) {
            val placeable = measurable.measure(constraints)
            return@layout layout(placeable.width, placeable.height) { placeable.place(0, 0) }
        }
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val extraPx = overhang.roundToPx()
        val placeable = if (extraPx > 0) {
            measurable.measure(
                constraints.copy(
                    minHeight = height + extraPx,
                    maxHeight = height + extraPx,
                ),
            )
        } else {
            measurable.measure(constraints)
        }
        layout(width, height) { placeable.place(0, 0) }
    }

/**
 * 顶栏渐进模糊的滚动进度（0..1，纯函数供单测与各宿主共用）：
 * [enteredPx] 是内容已进入顶栏下方的有效位移（px，<= 0 表示内容还没到顶栏底缘），
 * 到 [fadeDistancePx] 时完全显现。中间用 Hermite smoothstep（两端导数为 0），
 * 起止处没有透明度折角；[fadeDistancePx] 非正时退化为阶跃。
 *
 * 进度为 0 时顶栏不挂 `hazeBlur`（Haze 在 style alpha 为 0 时也会跳过模糊准备与绘制），
 * 内容滚入顶栏下方才开始渐显，静止在顶部时不产生任何模糊开销。
 */
fun topBarBlurProgress(enteredPx: Float, fadeDistancePx: Float): Float {
    if (fadeDistancePx <= 0f) return if (enteredPx > 0f) 1f else 0f
    val t = (enteredPx / fadeDistancePx).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * 磨砂材质（[com.fangyi.freshui.theme.MaterialMode.Frosted]）的普通高斯模糊样式：
 * 仅模糊 + 染色，不掺折射 / 色散 / 边光等玻璃光学。[tint] 由调用方按玻璃同一口径解析好
 * （玻璃按钮取显式 tint 或 `containerColor × HazeGlassButtonTintAlpha`，玻璃卡取
 * `freshColors.glassTint`），alpha 已烘进颜色，这里不再乘浓度。
 *
 * 与 [hazeTopBarStyle] / [hazeCardStyle] 同一纪律：Haze 2.1 起 `HazeBlurStyle` 按
 * identity 比较，必须 remember，否则每次重组都会让材质节点重新解析并重绘。
 */
@Composable
internal fun hazeFrostedStyle(
    radius: Dp,
    tint: Color,
): HazeBlurStyle {
    return remember(radius, tint) {
        HazeBlurStyle {
            blurRadius(radius)
            colorEffects(listOf(HazeColorEffect.tint(tint)))
            noiseFactor(0f)
        }
    }
}

/**
 * 玻璃卡 / 弹层卡在磨砂材质下的默认模糊样式：沿用玻璃卡同一档半径
 * （[HazeGlassCardBlurRadius]）与同一染色令牌（`freshColors.glassTint`，已含 alpha）——
 * 磨砂与玻璃的底材浓淡保持同一套视觉真值，指尖光斑 / 液态形变与 Q 弹按压三材质共用
 * （边光仅玻璃 / 磨砂共用）。只在 Glass 与 Frosted 下使用，Plain / API < 31 不挂 Haze 节点。
 */
@Composable
internal fun hazeFrostedCardStyle(): HazeBlurStyle {
    val tint = MaterialTheme.freshColors.glassTint
    return hazeFrostedStyle(radius = HazeGlassCardBlurRadius, tint = tint)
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

/**
 * 动画期 Haze 性能档作用域（[com.fangyi.freshui.component.OverlaySheet] /
 * [com.fangyi.freshui.component.BottomSelectSheet] 的入场、收场、叠放后退、拖拽阶段用）：
 * [active] 读取到 true（浮层位移 / 缩放动画或拖拽进行中）时，把子树的
 * [LocalHazePerformanceMode] 降到 [HazePerformanceMode.Performance]——输入采样 0.79x → 0.5x
 * （像素量约 1/2.5），Glass 半分辨率模糊副本 sigma 3.5 → 3；动画结束恢复
 * [HazePerformanceMode.Balanced]，静止画面与未包本作用域时逐像素一致。
 *
 * 被包住的 Haze 效果不显式传 `performanceMode`（传 null 继承本地下发），由 Haze 节点观察
 * 本地值变化并自行重解析。浮层位移 / 整卡缩放时源与效果同层移动、局部采样相位不变，
 * 动画中降档不会出现形状跟卡补偿玻璃卡那种逐帧相位漂移的闪烁（那类玻璃卡仍固定 Quality）。
 *
 * [active] 与它读取的状态都收在 [derivedStateOf] 里观察：只有布尔结果翻转才触发本函数重组
 * 并下发新本地值，外层浮层及内容不随之重组。
 */
@Composable
internal fun HazeMotionPerformanceScope(
    active: () -> Boolean,
    content: @Composable () -> Unit,
) {
    val currentActive = rememberUpdatedState(active)
    val animating by remember {
        derivedStateOf { currentActive.value() }
    }
    CompositionLocalProvider(
        LocalHazePerformanceMode provides if (animating) {
            HazePerformanceMode.Performance
        } else {
            HazePerformanceMode.Balanced
        },
        content = content,
    )
}
