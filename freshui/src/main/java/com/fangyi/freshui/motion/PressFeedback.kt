package com.fangyi.freshui.motion

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.selection.selectable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 按压反馈：按下时组件整体放大、主体提亮，松手还原。
 *
 * 按压态的唯一来源是调用方与 clickable/combinedClickable/selectable 共用的
 * [interactionSource]——禁止点击时点击修饰符不发按压事件、嵌套子控件按下时只有
 * 真正处理点击的那一层亮起，都由这一点自动成立。事件状态机见 [rememberPressProgress]。
 *
 * 曲线取 ui.motion 的公共 token：按下 [Motion.Decelerate]（起步即全速，无迟滞感），
 * 松手 [Motion.Settle] 弹簧回位。按压上行时长独用 [PressMillis]、不与 [Motion.FastMillis]
 * 共用——150ms 是选中/开关这类状态切换的节奏，按压是持续态，多留一拍才不显仓促。
 * 放大倍率、提亮幅度等仅供本效果使用的参数留在本文件。
 *
 * 提亮刻意没有走 graphicsLayer 的 colorFilter：colorFilter 会让 Compose 把整层内容
 * 渲染进一张与图层同尺寸的离屏缓冲（RenderNode 合成层），子树里向轮廓外溢出的投影
 * （如胶囊按钮的大柔影）会被缓冲边缘裁断——表现为按下时阴影四角出现直线切口。
 * 这里改为沿组件轮廓叠一层加色白（[BlendMode.Plus]，即 PorterDuff ADD，硬件画布通用），
 * 全程不建图层，投影完整；[shade] 可切换方向——[PressShade.Darken] 用低透明度黑
 * SrcOver 压暗（白色底在浅色模式下加色白无感），同样不建图层。
 *
 * 用法：接在调用方自己的 modifier 链上即可，[shape] 传组件自身的形状
 * （提亮范围与投影形状都以下它为准）：
 * ```
 * val press = remember { MutableInteractionSource() }
 * Row(
 *     modifier = Modifier
 *         .pressFeedback(press, PillShape)
 *         .background(containerColor, PillShape)
 *         .clickable(interactionSource = press, indication = null, onClick = onClick),
 * )
 * ```
 */
@Composable
fun Modifier.pressFeedback(
    interactionSource: InteractionSource,
    shape: Shape,
    scale: Float = DefaultPressScale,
    shade: PressShade = PressShade.Brighten,
): Modifier {
    val progress = rememberPressProgress(interactionSource)
    return this
        // 只做缩放变换：变换本身不触发合成层，子树投影不受影响
        .graphicsLayer {
            val s = 1f + (scale - 1f) * progress.value
            scaleX = s
            scaleY = s
        }
        // 明暗层画在内容之上、且只落在组件轮廓内，轮廓之外（投影所在区域）不沾边：
        // Brighten = 加色白把底色和图文一起抬亮（深色/彩色底）；
        // Darken = 低透明度黑 SrcOver（视觉上即乘法压暗），白底浅色模式下提亮无感的替代
        .pressHighlight(shape, shade) { progress.value }
}

/**
 * 按压进度（0..1）：[pressFeedback] 与自定义按压反馈共用的事件状态机。
 *
 * 动画**逐事件**驱动（直接消费 interactions 流，对标官方 RippleNode），不走
 * collectIsPressedAsState 的布尔中转：快速点按的 Press/Release 会落在同一帧窗口
 * （可滚动容器内 clickable 对 <100ms 的点按就是背靠背发射），布尔态被合并成 false、
 * LaunchedEffect(pressed) 从未以 true 运行，按压动画会整段丢失。Release 不打断上行——
 * 先等按压动画完整播完再回弹，保证每次按下都完整可见（对标系统 ripple 的最短可见
 * 时长做法）；Cancel（拖动被滚动抢走）则立即回弹，列表起手不闪。
 *
 * 返回值只在绘制阶段读取（如 graphicsLayer 块），不触发重组。常规整格缩放 + 提亮直接
 * 用 [pressFeedback]；需要「只放大内容 / 只改透明度」等自定义按压反馈的组件（如
 * RowChoiceCard 只放大文字）用它驱动自己的变换，不复制事件状态机。
 */
@Composable
internal fun rememberPressProgress(interactionSource: InteractionSource): State<Float> {
    val progress = remember { Animatable(0f) }
    // 逐事件驱动（见 KDoc）：pressJob = 上行，exitJob = 回弹。每个事件只做 Job 切换、
    // 不挂起——事件流（replay 0 + 16 槽 DROP_OLDEST）不会积压，快速连点时最新事件立即生效
    LaunchedEffect(interactionSource) {
        var pressJob: Job? = null
        var exitJob: Job? = null
        interactionSource.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    // 新按下立即接管：打断在播回弹与上一轮上行，从当前值接着亮
                    exitJob?.cancel()
                    pressJob?.cancel()
                    pressJob = launch {
                        progress.animateTo(1f, tween(PressMillis, easing = Motion.Decelerate))
                    }
                }
                is PressInteraction.Release -> {
                    // 抬起不打断上行：先等按下动画完整播完（join）再回弹——短按的
                    // Press/Release 常在同一帧批次到达，这样每次按下都保证完整可见。
                    // 先捕获引用再 launch，避免与后续新按下的 pressJob 串扰
                    exitJob?.cancel()
                    val pressAnim = pressJob
                    exitJob = launch {
                        pressAnim?.join()
                        progress.animateTo(0f, Motion.Settle)
                    }
                }
                is PressInteraction.Cancel -> {
                    // 取消（拖动被滚动抢走等）：立刻回弹、不等上行，列表起手不闪
                    pressJob?.cancel()
                    exitJob?.cancel()
                    exitJob = launch {
                        progress.animateTo(0f, Motion.Settle)
                    }
                }
                // Interaction 是普通接口（非 sealed，官方留的扩展点）：Hover/Focus/Drag 与按压无关
                else -> Unit
            }
        }
    }
    return progress.asState()
}

/**
 * 按压明暗层（pressFeedback 与 pressScale 共用）：沿 [shape] 轮廓叠一层加色白提亮或
 * 低透明度黑压暗。`drawWithCache` 按当前尺寸 / 布局方向 / 形状缓存轮廓 Path，
 * 按压动画每帧只改透明度、不重建 Path；[progress] 只在绘制阶段读取，不进组合。
 *
 * 构建块按 [shape] / [shade] remember：`DrawWithCacheElement` 按引用比较构建 lambda，
 * 每次重组新建实例会 `invalidateDrawCache()` 重建轮廓 Path 并重录绘制——组件一重组就
 * 变成重绘。最新 [progress] 经 `rememberUpdatedState` 读取，缓存块不随重组失效。
 */
@Composable
internal fun Modifier.pressHighlight(
    shape: Shape,
    shade: PressShade,
    progress: () -> Float,
): Modifier {
    val currentProgress = rememberUpdatedState(progress)
    val build: CacheDrawScope.() -> DrawResult = remember(shape, shade) {
        {
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }
            onDrawWithContent {
                drawContent()
                val p = currentProgress.value()
                if (p > BrightnessThreshold) {
                    when (shade) {
                        PressShade.Brighten -> drawPath(
                            path = path,
                            color = Color.White,
                            alpha = BrightnessLift * p,
                            blendMode = BlendMode.Plus,
                        )
                        PressShade.Darken -> drawPath(
                            path = path,
                            color = Color.Black,
                            alpha = DarkenShade * p,
                        )
                    }
                }
            }
        }
    }
    return drawWithCache(build)
}

/** 默认按压放大倍率：中小控件够用；大卡片可传更小值、小图标钮可传更大值。 */
private const val DefaultPressScale = 1.04f

/** 按压上行时长：不与 [Motion.FastMillis]（150ms）共用——按压是持续态，比状态切换多留一拍更从容。 */
private const val PressMillis = 200

/** 提亮幅度（加色白的峰值透明度）。白底组件物理上无法更亮，反馈由缩放承担。 */
private const val BrightnessLift = 0.15f

/** 低于该进度不再绘制提亮：弹簧收尾是渐近的，防止停在极小值上每帧空画。 */
private const val BrightnessThreshold = 0.004f

/** 压暗幅度（黑罩峰值透明度）：微微压暗，深色图文几乎不受影响、白底明显降一档。 */
private const val DarkenShade = 0.06f

/**
 * 按压明暗层的方向：[Brighten] 加色白提亮（深色/彩色底，默认）；
 * [Darken] 低透明度黑压暗——白色底在浅色模式下物理上无法更亮，
 * 由调用方按主题选它（如设置行浅色模式压暗、深色模式照常提亮）。
 */
enum class PressShade { Brighten, Darken }

/**
 * [pressFeedback] + clickable 三件套的便捷封装：内部自建按压源，同时交给
 * [pressFeedback]（观察按压）与 clickable（indication 置 null，涟漪由按压反馈取代），
 * 普通点击点位一行接入。禁用态点击不发按压事件，反馈自动消失。
 *
 * 需要自行配对的形态仍用手动写法：长按 combinedClickable、toggleable/selectable、
 * 以及 M3 按钮（interactionSource 是它们的形参，clickable 不存在于调用侧）。
 */
@Composable
fun Modifier.pressClickable(
    shape: Shape,
    scale: Float = DefaultPressScale,
    shade: PressShade = PressShade.Brighten,
    enabled: Boolean = true,
    role: Role? = null,
    onClick: () -> Unit,
): Modifier {
    val press = remember { MutableInteractionSource() }
    return pressFeedback(
        interactionSource = press,
        shape = shape,
        scale = scale,
        shade = shade,
    ).clickable(
        interactionSource = press,
        indication = null,
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

/**
 * [pressFeedback] + selectable 的便捷封装（[pressClickable] 的选中态版本）：菜单勾选行 /
 * 单选列表项用——按压反馈与选中语义共用同一个 interactionSource，TalkBack 报「已选中」，
 * 置灰态自动带 disabled 语义。方向键由调用方另接（clickable/selectable 自带 Enter / 空格
 * 触发，不要重复处理）。
 */
@Composable
internal fun Modifier.pressSelectable(
    selected: Boolean,
    shape: Shape,
    scale: Float = DefaultPressScale,
    shade: PressShade = PressShade.Brighten,
    enabled: Boolean = true,
    role: Role? = Role.RadioButton,
    onClick: () -> Unit,
): Modifier {
    val press = remember { MutableInteractionSource() }
    return pressFeedback(
        interactionSource = press,
        shape = shape,
        scale = scale,
        shade = shade,
    ).selectable(
        selected = selected,
        interactionSource = press,
        indication = null,
        enabled = enabled,
        role = role,
        onClick = onClick,
    )
}

