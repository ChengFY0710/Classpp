package com.fangyi.classpp.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.freshui.component.ActionRowCard
import com.fangyi.freshui.component.BottomSelectSheet
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.SheetCardPadding
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.SheetCardShape
import com.fangyi.freshui.theme.buildFreshColorScheme
import com.fangyi.freshui.theme.buildFreshColors
import com.fangyi.freshui.theme.freshTextStyles
import dev.chrisbanes.haze.HazeState

private val PickerSquareHeight = 150.dp
private val HueBarHeight = 22.dp
private val PreviewFramePadding = 12.dp
private val ThumbRadius = 9.dp

/**
 * 自定义主题色选色卡（[BottomSelectSheet] 变体，本页私有）：HSV 色板（饱和/明度二维）
 * + 色相条 + 派生效果预览。
 *
 * 草稿式：拖动/点选只改卡内 HSV 草稿，预览区实时按 [AccentSpec.Custom] 派生整套色板
 * （页面底、卡片面、primary/onPrimary、次级文字），**确认胶囊才经 [onConfirm] 交回种子色**；
 * 宿主收起弹卡、等退场播完再全局应用（同模式选择卡），弹卡不会在退场途中先变色。
 * 取消/遮罩/返回键放弃草稿；重开时以 [initialColor] 重新取 HSV 初值。
 *
 * 分组末尾的「保存自定义颜色」行动作卡把当前草稿种子经 [onSaveRequested] 交宿主：
 * 宿主收起本卡、退场播完再打开颜色命名输入弹卡（命名确认后保存并应用该颜色）。
 * 其余行为（两段式关闭、遮罩、键盘收起、卡片磨砂 [hazeState]、阴影参数）同
 * [BottomSelectSheet]。
 */
@Composable
internal fun AccentColorPickerCard(
    visible: Boolean,
    initialColor: Color,
    darkTheme: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit,
    onSaveRequested: (seed: Color) -> Unit,
    modifier: Modifier = Modifier,
    onDismissed: () -> Unit = {},
    hazeState: HazeState? = null,
    shadowAlpha: Float = 0.3f,
) {
    val initialHsv = remember(initialColor) { initialColor.toHsv() }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val draft = Color.hsv(hue, saturation, value)
    BottomSelectSheet(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        title = stringResource(R.string.appearance_accent_custom_title),
        visible = visible,
        onDismiss = onDismiss,
        onDismissed = onDismissed,
        shadowAlpha = shadowAlpha,
        hazeState = hazeState,
        modifier = modifier,
        onConfirm = { onConfirm(draft) },
    ) {
        // 三部分收进同一个分组：纵向节奏统一走 CardSection 的默认间距
        CardSection(
            modifier = Modifier
                .fillMaxWidth()
                // 与 BottomColorSelectCard 的内容内距对齐（色卡自带 16/14 内距）
                .padding(horizontal = 15.dp),
        ) {
            AccentPreview(seed = draft, darkTheme = darkTheme)
            HsvSquare(
                hue = hue,
                saturation = saturation,
                value = value,
                onPick = { pickedSaturation, pickedValue ->
                    saturation = pickedSaturation
                    value = pickedValue
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PickerSquareHeight),
            )
            HueBar(
                hue = hue,
                onPick = { hue = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HueBarHeight),
            )
            // 保存入口：行动作白卡（待办「添加步骤」同款）；宿主收起本卡后再开命名弹卡
            ActionRowCard(
                label = stringResource(R.string.appearance_accent_save_action),
                icon = FreshIcons.AddCircleRegular,
                enabled = true,
                onClick = { onSaveRequested(draft) },
            )
        }
    }
}

/** 饱和/明度二维选色板：横向白→纯色相、纵向透明→黑，白色描边圆点标记当前值 */
@Composable
private fun HsvSquare(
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

/** 色相条：0–360° 横向渐变，白描边圆点标记当前色相 */
@Composable
private fun HueBar(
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

/**
 * 派生效果预览：按草稿种子构建与全局同源的深浅色板，展示页面底、卡片面、
 * primary/onPrimary 与次级说明文字的实际取色。
 */
@Composable
private fun AccentPreview(seed: Color, darkTheme: Boolean) {
    val spec = remember(seed) { AccentSpec.Custom(seed) }
    val scheme = remember(spec, darkTheme) { buildFreshColorScheme(darkTheme, spec) }
    val colors = remember(spec, darkTheme) { buildFreshColors(darkTheme, spec) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SheetCardShape)
            .background(scheme.background)
            // 外层是页面底样张的画框，保持 12dp；14/16 只用于内层卡片与其内容
            .padding(PreviewFramePadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RowShape)
                .background(scheme.surface)
                .padding(SheetCardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // 提示文案在左，同时充当标题/描述的配色样张（onSurface / secondaryText）
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = stringResource(R.string.appearance_accent_custom_hint_title),
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = scheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.appearance_accent_custom_hint_desc),
                    style = MaterialTheme.freshTextStyles.noteProperty,
                    color = colors.secondaryText,
                )
            }
            Spacer(Modifier.width(12.dp))
            // 颜色球（primary/onPrimary 样张）靠右
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(scheme.primary)
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            ) {
                Text(
                    text = PreviewPillText,
                    style = MaterialTheme.freshTextStyles.pillButton,
                    color = scheme.onPrimary,
                )
            }
        }
    }
}

/** 预览按钮样张文字：仅作字形/配色载体，不含业务语义 */
private const val PreviewPillText = "Aa"

/** sRGB → HSV（0..360, 0..1, 0..1）；选色卡打开时把当前种子还原成草稿初值 */
private fun Color.toHsv(): FloatArray {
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
