package com.fangyi.classpp.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.CircleShape
import com.fangyi.freshui.theme.RowShape

/** HSV 选色圆点半径（饱和/明度色板与色相条共用） */
private val ThumbRadius = 9.dp

/**
 * 饱和/明度二维选色板：横向白→纯色相、纵向透明→黑，白色描边圆点标记当前值。
 * 主题色选色卡与课程色选色卡共用。
 */
@Composable
internal fun HsvSquare(
    hue: Float,
    saturation: Float,
    value: Float,
    onPick: (saturation: Float, value: Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RowShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun pick(position: Offset) {
                        onPick(
                            (position.x / size.width).coerceIn(0f, 1f),
                            (1f - position.y / size.height).coerceIn(0f, 1f),
                        )
                    }
                    val down = awaitFirstDown()
                    pick(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        pick(change.position)
                        change.consume()
                    }
                }
            },
    ) {
        drawRect(Brush.horizontalGradient(listOf(Color.White, Color.hsv(hue, 1f, 1f))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val radius = ThumbRadius.toPx()
        // 圆点贴边时向内收半径，避免被圆角裁剪成半圆
        val center = Offset(
            x = (saturation * size.width).coerceIn(radius, size.width - radius),
            y = ((1f - value) * size.height).coerceIn(radius, size.height - radius),
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.25f),
            radius = radius + 1.dp.toPx(),
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = Color.White,
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

/** 色相条：0–360° 横向渐变，白描边圆点标记当前色相；主题色与课程色选色卡共用 */
@Composable
internal fun HueBar(
    hue: Float,
    onPick: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    Canvas(
        modifier = modifier
            .clip(RowShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun pick(position: Offset) {
                        onPick((position.x / size.width).coerceIn(0f, 1f) * 360f)
                    }
                    val down = awaitFirstDown()
                    pick(down.position)
                    down.consume()
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        pick(change.position)
                        change.consume()
                    }
                }
            },
    ) {
        drawRect(Brush.horizontalGradient(hueGradientColors()))
        val radius = size.height / 2f - 2.dp.toPx()
        val center = Offset(
            x = (hue / 360f * size.width).coerceIn(radius, size.width - radius),
            y = size.height / 2f,
        )
        drawCircle(
            color = Color.Black.copy(alpha = 0.25f),
            radius = radius + 1.dp.toPx(),
            center = center,
            style = Stroke(width = 1.dp.toPx()),
        )
        drawCircle(
            color = Color.White,
            radius = radius,
            center = center,
            style = Stroke(width = 2.dp.toPx()),
        )
    }
}

private fun hueGradientColors(): List<Color> =
    List(7) { index -> Color.hsv((index * 60f) % 360f, 1f, 1f) }

/** sRGB → HSV（0..360, 0..1, 0..1）；选色卡打开时把当前种子还原成草稿初值 */
internal fun Color.toHsv(): FloatArray {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min
    val rawHue = when {
        delta == 0f -> 0f
        max == red -> 60f * (((green - blue) / delta) % 6f)
        max == green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }
    return floatArrayOf(
        if (rawHue < 0f) rawHue + 360f else rawHue,
        if (max == 0f) 0f else delta / max,
        max,
    )
}

/** 自定义颜色入口的彩虹渐变球：排在色板末尾（选中环由色球卡统一绘制） */
@Composable
internal fun CustomColorSwatch() {
    val brush = remember {
        Brush.sweepGradient(
            (0..6).map { index -> Color.hsv((index * 60f) % 360f, 0.85f, 1f) },
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(brush),
    )
}
