/**
 * 文字交叉模糊：文字被改写时，旧字模糊淡出、新字从模糊中聚焦，两者交叉重叠。
 * 只动透明度与模糊——不上浮、不缩放，文字原位交叉。
 *
 * 四条硬约束：
 * 1. **稳态零代价**：不动画时容器与 graphicsLayer 整块不挂载，调用方的 modifier
 *    原样交给唯一的那个 Text，节点数与直接写 Text 相同。进度只在绘制期读取，
 *    过渡期间零重组。
 * 2. **首帧不播**：首次组合只是「出现」，不是「变化」。不跳过的话，列表滚动 /
 *    页面进入时每个字都会糊一下，看起来像渲染故障。
 * 3. **低版本退化**：API 31 以下没有 RenderEffect，直接换字、不播动效。
 * 4. **模糊是包络不是钟形**：换字瞬间先攻击到满糊再散焦，半途再换字从当前值
 *    重新攻击（见 [Motion.BlurTextAttackMillis]）。
 *
 * ⚠ 状态一律在协程里写，绝不在组合期写——组合期写状态一旦哪里不收敛就是整片重组。
 */
package com.fangyi.freshui.motion

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * 模糊半径上限（dp）。
 *
 * 只糊到这个量级有原因：`renderEffect` 每处都要建一份离屏缓冲，半径越大离屏面积越大。
 */
private val BlurTextRadius = 8.dp

/** 从半路拉回满糊的最短时长（ms），按剩余距离折算，别让它慢悠悠地爬。 */
private const val BlurTextReattackMinMillis = 40

/**
 * 文字交叉模糊容器：包住一段文字，内容（[text]）改写时旧字模糊淡出、新字从模糊中
 * 聚焦。透明度与模糊分开驱动——淡入走 [Motion.BlurTextFadeMillis]，模糊走
 * [Motion.BlurTextAttackMillis] 攻击 + [Motion.BlurTextReleaseMillis] 散焦。
 *
 * **布局契约**：调用方的 modifier 交给本函数的 [modifier]，不要再贴到 Text 上，
 * 布局稳定性由这里保证。过渡态旧字与新字各画一份（透明度挂在各自身上），容器取
 * 两者的较大尺寸；父级给**固定宽度**（`weight` / `fillMaxWidth`）时两条同宽、落点
 * 恒为 0，与稳态逐像素一致；父级给**松约束**时短的那条按 [textAlign] 靠边——
 * 靠父级居中的文字要自己传 `textAlign = TextAlign.Center`。
 *
 * **低版本**：API 31 以下没有 RenderEffect，退化为直接换字（不做无模糊的交叉，
 * 两行不同文字半透明叠在一起反而显脏）。
 *
 * @param text 用于比较的文字内容，相等即视为「没变」
 * @param modifier 落在外层容器 / 稳态时直接落到 Text 上
 * @param textAlign 过渡态文字的横向落点，只影响过渡帧；稳态对齐由 Text 自己处理
 * @param content 绘制文字：参数是要画的文字，以及应施加于该 Text 的修饰
 */
@Composable
fun <T : Any> BlurText(
    text: T,
    modifier: Modifier = Modifier,
    textAlign: TextAlign? = null,
    content: @Composable (text: T, modifier: Modifier) -> Unit,
) {
    // 当前该画的新文字
    var displayed by remember { mutableStateOf(text) }
    // 正在淡出的旧文字；非 null 即处于交叉淡入态
    var outgoing by remember { mutableStateOf<T?>(null) }
    // 模糊包络是否还在（含保持 / 散焦阶段），只在「起 / 收」两处翻转，不逐帧重组
    var blurActive by remember { mutableStateOf(false) }
    val fade = remember { Animatable(1f) }
    val blurLevel = remember { Animatable(0f) }
    // 平台不支持 RenderEffect（Android 12 以下）时全程退化为直接换字
    val supported = remember { Build.VERSION.SDK_INT >= 31 }
    // 用 State 承接最新的 text，动画循环只起一次，新值由 snapshotFlow 送进来
    val latestText by rememberUpdatedState(text)

    // 单循环 + collectLatest：新值到达时掐掉上一段，模糊停在当前值，再由下一段接住
    LaunchedEffect(Unit) {
        var isFirstEmission = true
        snapshotFlow { latestText }.collectLatest { newText ->
            if (isFirstEmission) {
                // 首帧只是「出现」，不是「变化」，不播动画
                isFirstEmission = false
                displayed = newText
                outgoing = null
                return@collectLatest
            }
            if (newText == displayed) return@collectLatest
            if (!supported) {
                displayed = newText
                outgoing = null
                blurActive = false
                return@collectLatest
            }
            // 交叉淡入：上一段已经播完（稳态）才从 0 起；半途换字接着当前进度走
            if (fade.value >= 1f) fade.snapTo(0f)
            outgoing = displayed
            displayed = newText
            blurActive = true
            // 淡入独立跑：它走完只代表「这一对字换清楚了」，不负责散焦
            launch {
                val remaining =
                    ((1f - fade.value) * Motion.BlurTextFadeMillis).roundToInt().coerceAtLeast(1)
                fade.animateTo(1f, tween(remaining, easing = Motion.Standard))
                outgoing = null
            }
            // 模糊包络：攻击 → 散焦（没有保持段）。半路又换字时本段被取消：
            // 正处在散焦（比如已散到 6）就会先把满糊拉回来，再重新攻击
            val from = blurLevel.value
            if (from < 1f) {
                val attack = ((1f - from) * Motion.BlurTextAttackMillis)
                    .roundToInt()
                    .coerceIn(BlurTextReattackMinMillis, Motion.BlurTextAttackMillis)
                blurLevel.animateTo(
                    targetValue = 1f,
                    // 往回拉时用「先快后慢」：视觉上是啪一下回到满模糊，而不是慢慢爬
                    animationSpec = tween(
                        attack,
                        easing = if (from > 0f) Motion.Decelerate else Motion.Standard,
                    ),
                )
            }
            // 到满值立刻开始散。连续换字时这一步总被打断，只有最后一次换字之后
            // 才真的走到底——这正是「一直模糊、最后才清晰」
            blurLevel.animateTo(
                targetValue = 0f,
                animationSpec = tween(Motion.BlurTextReleaseMillis, easing = Motion.Standard),
            )
            blurActive = false
        }
    }

    if (outgoing == null && !blurActive) {
        // 稳态：不套额外节点，调用方的 modifier 原样落到唯一的 Text 上
        content(displayed, modifier)
        return
    }

    // 过渡态：旧字与新字各画一份，叠在同一原点；模糊只在最外层套一次。
    // outgoing 可能已经清掉（淡入走完）而模糊还在散——这时只画一条，但模糊层不能撤
    val out = outgoing
    Layout(
        modifier = modifier.then(
            Modifier.graphicsLayer {
                // 绘制期读动画值：只失效本图层，不连累上层重组
                val blurPx = BlurTextRadius.toPx() * blurLevel.value
                renderEffect = if (blurPx > 0.01f) {
                    BlurEffect(blurPx, blurPx, TileMode.Decal)
                } else null
            },
        ),
        content = {
            if (out != null) {
                content(out, Modifier.graphicsLayer { alpha = 1f - fade.value })
                content(displayed, Modifier.graphicsLayer { alpha = fade.value })
            } else {
                // 淡入已走完、模糊还在散：只画最终字，alpha 恒为 1
                content(displayed, Modifier)
            }
        },
    ) { measurables, constraints ->
        val outPlaceable = if (out != null) measurables[0].measure(constraints) else null
        val inPlaceable = measurables[measurables.size - 1].measure(constraints)

        val width = maxOf(outPlaceable?.width ?: 0, inPlaceable.width)
        val height = maxOf(outPlaceable?.height ?: 0, inPlaceable.height)

        layout(width, height) {
            // 竖直方向一律贴顶：折行数变化时首行不动，比居中（整块下沉半行）稳
            outPlaceable?.place(alignX(outPlaceable.width, width, textAlign, layoutDirection), 0)
            inPlaceable.place(alignX(inPlaceable.width, width, textAlign, layoutDirection), 0)
        }
    }
}

/**
 * 过渡态里一条文字的横向落点。
 *
 * 只在容器比文字宽时才有偏移——容器宽 = 两条的较大值，所以宽的那条恒为 0（边界都不动），
 * 短的这条按对齐方式靠边：右对齐就贴右，居中就居中。
 *
 * 父级给固定宽度时两条同宽，[textWidth] == [boxWidth]，恒返回 0，对既有布局零影响。
 */
private fun alignX(
    textWidth: Int,
    boxWidth: Int,
    textAlign: TextAlign?,
    layoutDirection: LayoutDirection,
): Int {
    val slack = boxWidth - textWidth
    if (slack <= 0) return 0
    val ltr = layoutDirection == LayoutDirection.Ltr
    return when (textAlign) {
        TextAlign.Center -> slack / 2
        TextAlign.End -> if (ltr) slack else 0
        TextAlign.Start -> if (ltr) 0 else slack
        TextAlign.Right -> slack
        // Left / Justify / Unspecified / null 都按起点处理：左对齐是默认观感
        else -> 0
    }
}
