package com.fangyi.freshui.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.CacheDrawScope
import androidx.compose.ui.draw.DrawResult
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.SoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.ceil
import kotlin.math.min

/**
 * 输入框「整行热区」：挂在输入框所在行 / 卡壳的容器上，且必须位于 `padding` **之前**，
 * 让图标、label、左右内距与行内空白点下去都聚焦输入框并拉起键盘。
 *
 * 用 pointerInput 而非 clickable——clickable 会把本行合并成单个可点语义节点，
 * 吞掉内部输入框的可编辑语义（TalkBack 只读得到一个按钮）。文本区与行内按钮的点击
 * 被子级先消费，不会走到这里；子级未消费的按压（含拖动）由父滚动容器接手。
 *
 * [focusRequester] 必须已挂在本行输入框上；[keyboard] 为宿主的作用域键盘控制器，
 * null（如 @Preview）时只聚焦不拉键盘。
 */
internal fun Modifier.fieldTapHotZone(
    focusRequester: FocusRequester,
    keyboard: SoftwareKeyboardController?,
): Modifier = pointerInput(focusRequester) {
    detectTapGestures {
        focusRequester.requestFocus()
        keyboard?.show()
    }
}

/**
 * 输入框聚焦描边（SheetTextField / SheetTextArea / SheetSearchField / BottomTextFieldCard /
 * TagChoosingCard / AiChatInputBar / WebAddressBar 共用）：把描边进度留在绘制期读取，
 * 聚焦动画逐帧不再触发重组、也不再每帧重建 `Modifier.border`。
 *
 * 视觉与 `Modifier.border(width = maxWidth * progress, color = color.copy(alpha =
 * color.alpha * progress), shape = shape)` 同口径：线宽按 ceiling 取整像素（同 BorderLogic
 * 的 strokeWidthPx 口径），内描边 = 2×线宽居中描边裁到轮廓内侧（border 对 kyant 连续曲率
 * 轮廓的 Alpha8 掩码做法与「居中描边 + 裁内」等价），进度归 0 直接跳过、不画发丝线。
 * 轮廓 Path 由 [drawWithCache] 按形状 / 线宽缓存并按引用 stable 的构建块保持，逐帧只改
 * 线宽与透明度。
 */
@Composable
internal fun Modifier.fieldStroke(
    progress: () -> Float,
    color: Color,
    shape: Shape,
    maxWidth: Dp = FieldStrokeWidth,
): Modifier {
    val currentProgress = rememberUpdatedState(progress)
    val currentColor = rememberUpdatedState(color)
    val build: CacheDrawScope.() -> DrawResult = remember(shape, maxWidth) {
        {
            val path = shape.createOutline(size, layoutDirection, this).outlinePath()
            onDrawWithContent {
                drawContent()
                val p = currentProgress.value()
                if (p > 0f) {
                    // 与 BorderLogic 同口径：线宽取整像素、不超过短边一半
                    val strokeWidthPx = min(
                        ceil((maxWidth * p).toPx()),
                        ceil(size.minDimension / 2),
                    )
                    if (strokeWidthPx > 0f) {
                        val strokeColor = currentColor.value
                        clipPath(path) {
                            drawPath(
                                path = path,
                                color = strokeColor,
                                alpha = strokeColor.alpha * p,
                                style = Stroke(width = strokeWidthPx * 2),
                            )
                        }
                    }
                }
            }
        }
    }
    return drawWithCache(build)
}

private val FieldStrokeWidth: Dp = 2.dp

private fun Outline.outlinePath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Rectangle -> Path().apply { addRect(rect) }
}
