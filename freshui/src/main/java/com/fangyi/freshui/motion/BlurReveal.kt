/**
 * 元素模糊浮现 / 模糊消失：出现时从满糊中上浮聚焦，消失时淡出变糊。
 * 透明度、上浮、缩放、散焦四条属性挂在同一图层、由同一进度驱动，同帧起播同帧走完。
 *
 * 两种用法：[BlurReveal]（首选，直接包住元素）或 [rememberBlurRevealState] +
 * [Modifier.blurRevealLayer]（元素已有自己的 graphicsLayer 时自铺图层）。
 * 上浮与缩放可经 `transform = false` 关掉，只留透明度 + 模糊（文字 / 小图标按钮的
 * 显隐用这一档，浮动会显得跳动）。
 *
 * 四条约定：
 * 1. **稳态零代价**：停稳后撤掉 graphicsLayer，静态只剩 Box。
 * 2. **进度只在绘制阶段读**：整段动画零重组，只有一个「是否还在动」布尔在起止各翻一次。
 * 3. **消失是真正的消失**：退场播完节点退出组合，布局与触摸随之释放；需要保占位的
 *    场景用状态 + 图层自管节点（见 [rememberBlurRevealState]）。
 * 4. **低版本退化**：API 31 以下没有 RenderEffect，自动退化为纯透明度过渡，
 *    时长与布局不变。
 *
 * ⚠ 状态一律在协程里写，绝不在组合期写——组合期写进度一旦哪里不收敛就是整片重组。
 */
package com.fangyi.freshui.motion

import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** [BlurReveal] 的几何与模糊幅度；进出场时长在 [Motion]。 */
private object BlurRevealSpec {

    /** 入场起始下沉量（dp）：元素从下方少许浮上来。 */
    const val OFFSET_DP = 8f

    /** 入场起始缩放：只收一点点，再大就成了弹跳。 */
    const val SCALE_FROM = 0.97f

    /** 模糊上限（dp）：入场从满糊聚焦，退场散回满糊。方向跟着进度走，不需要单独配。 */
    const val BLUR_DP = 12f

    /** 退场播完后多留一帧再摘节点，保证最后一帧 alpha = 0 已经画出去。 */
    const val REMOVE_GRACE_MILLIS = 32L

    /** API 31 才有 RenderEffect；低版本不构造 BlurEffect，退化为纯透明度过渡。 */
    val renderEffectSupported = Build.VERSION.SDK_INT >= 31

    /** 进度 [progress]（0..1）对应的缩放。 */
    fun scaleOf(progress: Float): Float = SCALE_FROM + (1f - SCALE_FROM) * progress
}

/**
 * 模糊浮现进度，交给 [Modifier.blurRevealLayer] 铺图层。
 *
 * [value] **只能在绘制阶段读**（graphicsLayer / drawWithContent 里），
 * 组合期读会变成逐帧重组。
 */
@Stable
class BlurRevealState internal constructor(
    private val progress: Animatable<Float, AnimationVector1D>,
    private val animating: State<Boolean>,
) {
    /** 0 = 完全隐去，1 = 完全呈现。 */
    val value: Float get() = progress.value

    /**
     * 图层是否必须保留：动画期间、以及退场停住在 0 的阶段为 true。
     * false 时调用方可以撤掉 [Modifier.blurRevealLayer]（稳态零代价）；
     * true 时撤掉会让 alpha 跳回 1（节点还挂着就会「诈尸」闪一帧）。
     */
    val isAnimating: Boolean get() = animating.value
}

/**
 * 创建一份模糊浮现进度，供自写图层（[Modifier.blurRevealLayer]）的调用方使用。
 *
 * 首次组合只是「出现」不是「变化」：默认直接落位、不播入场（列表滚动 / 页面进入
 * 不会满屏发糊），只在之后的显隐翻转时播进出场。进度跨翻转连续：动画半途反向
 * 会从当前状态立即掉头，不会跳回端点。
 *
 * ⚠ 本函数只管进度，不负责节点显隐。用状态 + 图层的调用方需要自己决定节点何时
 * 挂载 / 移除：退场停在 0 后节点若还在树里，图层必须留着（`isAnimating` 恒为 true）。
 *
 * @param visible 是否应当呈现；false 播退场
 * @param animateEnter 首次组合就播入场（运行期新增的元素传 true）
 */
@Composable
fun rememberBlurRevealState(
    visible: Boolean,
    animateEnter: Boolean = false,
): BlurRevealState {
    // 首帧就位：初次组合从呈现态直接落位，animateEnter 才从 0 播入场
    val progress = remember { Animatable(if (visible && !animateEnter) 1f else 0f) }
    // 图层初始是否挂载：隐藏态恒挂（alpha 必须钉在 0），animateEnter 首帧也挂
    val animating = remember { mutableStateOf(!visible || animateEnter) }
    var initialized by remember { mutableStateOf(false) }

    LaunchedEffect(visible) {
        if (!initialized) {
            initialized = true
            if (!animateEnter) return@LaunchedEffect
        }
        if (visible) {
            animating.value = true
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(Motion.BlurRevealEnterMillis, easing = Motion.Standard),
            )
            animating.value = false
        } else {
            animating.value = true
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(Motion.BlurRevealExitMillis, easing = Motion.Standard),
            )
            // 停在 0 时图层不能撤：撤掉 alpha 会跳回 1（BlurReveal 在节点移除后本就不再挂层）
        }
    }

    return remember { BlurRevealState(progress, animating) }
}

/**
 * 把 [BlurRevealState] 铺成「透明度 + 上浮 + 缩放 + 散焦」四合一图层。
 * 元素自己已有 graphicsLayer（要挂 `onGloballyPositioned` / `animateItem`）时用这个，
 * 不要自己再抄一遍那四个量。
 *
 * 只在 `state.isAnimating` 时挂载；进度在绘制阶段读取，整段动画零重组。
 * 上浮只动绘制层、不影响布局，邻居不随动。
 *
 * @param transform 是否带上浮与缩放；false 只做透明度 + 模糊（文字 / 小图标按钮的
 *   显隐用这一档，浮动会显得跳动）
 */
fun Modifier.blurRevealLayer(
    state: BlurRevealState,
    transform: Boolean = true,
): Modifier = blurRevealLayer(progress = { state.value }, transform = transform)

/**
 * [blurRevealLayer] 的显式进度形态：传入 0..1 进度（0 = 完全隐去），供自管进度的
 * 两段式编排复用同一套「透明度 + 上浮 + 缩放 + 散焦」几何与幅度（如 SelectionGrid
 * 换组时的旧组谢幕 / 新组浮现），不另抄一份参数。
 *
 * 进度**只能在绘制阶段读**（graphicsLayer / drawWithContent 里），组合期读会变成
 * 逐帧重组；稳态时调用方应撤掉本图层（动画停稳后 alpha 恒 1，留着徒增绘制节点）。
 *
 * @param transform 是否带上浮与缩放；false 只做透明度 + 模糊
 */
fun Modifier.blurRevealLayer(
    progress: () -> Float,
    transform: Boolean = true,
): Modifier = graphicsLayer {
    // 绘制阶段读：只失效本图层，不连累上层重组
    val p = progress()
    alpha = p
    if (transform) {
        translationY = (1f - p) * BlurRevealSpec.OFFSET_DP.dp.toPx()
        val scale = BlurRevealSpec.scaleOf(p)
        scaleX = scale
        scaleY = scale
    }
    clip = false
    // 入场 12→0 dp（从糊到清）；退场 p 反向走，自然就是 0→12
    val blurPx = BlurRevealSpec.BLUR_DP.dp.toPx() * (1f - p)
    renderEffect = if (BlurRevealSpec.renderEffectSupported && p > 0.01f && blurPx > 0.01f) {
        BlurEffect(blurPx, blurPx, TileMode.Decal)
    } else null
}

/**
 * 把任意元素包成「出现时从模糊中上浮聚焦、消失时淡出变糊」的容器。
 *
 * - 消失是真正的消失：退场（[Motion.BlurRevealExitMillis]）播完节点退出组合，
 *   布局与触摸随之释放；再翻 true 时从无到有模糊出现。
 * - 首次组合只是「出现」不是「变化」：默认直接落位不播动画，运行期新增的元素
 *   传 [animateEnter] = true 播入场。
 * - 稳态零代价：停稳后不挂 graphicsLayer。
 *
 * @param visible 是否应当呈现；翻 false 播退场，播完移除节点
 * @param modifier 落在外层 [Box] 上
 * @param animateEnter 首次组合时是否播入场
 * @param transform 是否带上浮与缩放；false 只做透明度 + 模糊（文字 / 小图标按钮的
 *   显隐用这一档，浮动会显得跳动）
 * @param content 参与显隐过渡的元素；退场期间仍在组合中，播完才移除
 */
@Composable
fun BlurReveal(
    visible: Boolean,
    modifier: Modifier = Modifier,
    animateEnter: Boolean = false,
    transform: Boolean = true,
    content: @Composable () -> Unit,
) {
    val reveal = rememberBlurRevealState(visible = visible, animateEnter = animateEnter)
    var present by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            present = true
        } else {
            // 多留一帧，保证最后一帧 alpha = 0 已经画出去再摘节点
            delay(Motion.BlurRevealExitMillis.toLong() + BlurRevealSpec.REMOVE_GRACE_MILLIS)
            present = false
        }
    }
    if (!present) return
    Box(
        modifier = modifier.then(
            // 停稳后不挂层：静态零代价
            if (reveal.isAnimating) {
                Modifier.blurRevealLayer(reveal, transform = transform)
            } else Modifier,
        ),
    ) {
        content()
    }
}
