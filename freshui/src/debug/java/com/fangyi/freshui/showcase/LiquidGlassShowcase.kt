package com.fangyi.freshui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.effect.HazeGlassOutline
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidDeform
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalMaterialMode
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.MenuShape
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * 液态玻璃的陈列页：三态材质（普通 / 磨砂 / 玻璃）+ 指尖光斑 / 边光指向 + 形变量级。
 *
 * - **三态材质**：三张样例各自用局部 `LocalMaterialMode` + 独立 `HazeState` 采样彩色底纹，
 *   玻璃胶囊经 `glassSurface` 出底（普通 = 实心回退，磨砂 = 高斯模糊 + 染色，玻璃 = 折射 + 染色），
 *   按压时叠加 Q 弹放大、指尖光斑与液态鼓起——三材质并排对照；静态预览无采样源时退化为普通；
 * - **指尖光斑与边光指向**：直接叠 [HazeGlassOutline]（无材质、纯自绘高光层），
 *   三张卡分别是「无指尖（固定左上光）/ 指尖在左下 / 指尖在右上」——近端随指尖全亮，
 *   光斑以指尖为中心；
 * - **形变量级**：用生产同一份 [liquidDeform] 算出的静止 / 按住 / 横向 / 纵向四档，
 *   卡身是普通 surface 卡（形变是绘制变换，与材质无关）。拖拽量按卡面短边的比例给，
 *   与屏幕密度无关。
 */
@Composable
internal fun LiquidGlassShowcase() {
    ShowcaseSection(title = "三态材质（普通 / 磨砂 / 玻璃）") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MaterialModeSample(mode = MaterialMode.Plain, label = "普通", modifier = Modifier.weight(1f))
            MaterialModeSample(mode = MaterialMode.Frosted, label = "磨砂", modifier = Modifier.weight(1f))
            MaterialModeSample(mode = MaterialMode.Glass, label = "玻璃", modifier = Modifier.weight(1f))
        }
    }
    ShowcaseSection(title = "指尖光斑与边光指向") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            HighlightSample(label = "无指尖", spot = null)
            HighlightSample(label = "指尖左下", spot = Offset(20f, 150f))
            HighlightSample(label = "指尖右上", spot = Offset(260f, 24f))
        }
    }
    ShowcaseSection(title = "形变量级") {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DeformSample(label = "静止", pressProgress = 0f)
            DeformSample(label = "按住（+3.9%）", pressProgress = 1f)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DeformSample(
                label = "横拖半短边",
                pressProgress = 1f,
                dragFraction = Offset(0.5f, 0f),
            )
            DeformSample(
                label = "纵拖满短边",
                pressProgress = 1f,
                dragFraction = Offset(0f, 1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            DeformSample(
                label = "斜拖满短边",
                pressProgress = 1f,
                dragFraction = Offset(1f, 1f),
            )
            DeformSample(
                label = "拖十倍短边（渐近上限）",
                pressProgress = 1f,
                dragFraction = Offset(10f, 0f),
            )
        }
    }
}

/**
 * 一张三态材质样卡：局部 `LocalMaterialMode` 指定 [mode]，独立 `HazeState` 采样彩色底纹，
 * 玻璃胶囊经 `glassSurface` 出底（按压叠加 Q 弹放大、指尖光斑与液态鼓起）。
 * 采样源层（渐变 + 圆点 + 斜线）与玻璃表面是前后两层兄弟节点，玻璃不在源节点内。
 */
@Composable
private fun MaterialModeSample(
    mode: MaterialMode,
    label: String,
    modifier: Modifier = Modifier,
) {
    val hazeState = rememberHazeState()
    val liquid = rememberLiquidGlassState()
    val press = remember { MutableInteractionSource() }
    val pillShape = PillShape
    CompositionLocalProvider(LocalMaterialMode provides mode) {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(104.dp)
                    .clip(RowShape),
            ) {
                // 采样源层：彩色渐变底纹（hazeSource 只录本层内侧；玻璃表面在它之后）
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .hazeSource(hazeState)
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    Color(0xFF4F7CFF),
                                    Color(0xFFB45CFF),
                                    Color(0xFFFF8A4C),
                                ),
                            ),
                        )
                        .drawBehind {
                            // 圆点与斜线纹理：让模糊与折射可读
                            drawCircle(
                                color = Color.White.copy(alpha = 0.35f),
                                radius = size.minDimension * 0.18f,
                                center = Offset(size.width * 0.22f, size.height * 0.28f),
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = 0.25f),
                                radius = size.minDimension * 0.12f,
                                center = Offset(size.width * 0.82f, size.height * 0.72f),
                            )
                            drawLine(
                                color = Color.White.copy(alpha = 0.45f),
                                start = Offset(0f, size.height * 0.78f),
                                end = Offset(size.width, size.height * 0.22f),
                                strokeWidth = 3.dp.toPx(),
                            )
                        },
                )
                // 玻璃表面：普通 = 实心回退；磨砂 = 模糊 + 染色；玻璃 = 折射 + 染色
                Box(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .height(42.dp)
                        .liquidGlassLayer(liquid)
                        .glassPressFeedback(press, pillShape, liquid = liquid, liquidDeform = true)
                        .graphicsLayer {
                            shape = pillShape
                            clip = true
                            shadowElevation = 24.dp.toPx()
                            spotShadowColor = Color.Black.copy(alpha = 0.25f)
                        }
                        .glassSurface(
                            state = hazeState,
                            containerColor = MaterialTheme.colorScheme.primary,
                            shape = pillShape,
                            lightOrigin = { liquid.light },
                            spotStrength = { liquid.pressProgress },
                            spotSpread = { liquid.spotSpread },
                        )
                        .clickable(interactionSource = press, indication = null, onClick = {}),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        style = MaterialTheme.freshTextStyles.pillButton,
                        color = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.padding(horizontal = 18.dp),
                    )
                }
            }
            Text(
                text = label,
                style = FreshTextTokens.settingsDescription,
                color = MaterialTheme.freshColors.secondaryText,
            )
        }
    }
}

/** 一张高光样卡：[spot] 为空表示没有指尖（固定左上光），否则指尖在该 px 位置上。 */
@Composable
private fun HighlightSample(label: String, spot: Offset?) {
    val shape = MenuShape
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = SampleWidth, height = SampleHeight)
                .clip(shape)
                // 垫一层中性深色底：高光是加色（BlendMode.Plus），白底上画白边等于没画，
                // 这里只借一个中间调把边光与光斑的强度关系显出来（真机是磨砂背景）
                .background(HighlightBackdrop),
        ) {
            HazeGlassOutline(
                shape = shape,
                modifier = Modifier.matchParentSize(),
                lightOrigin = spot?.let { point -> { point } },
                spotStrength = if (spot != null) ({ 1f }) else null,
            )
        }
        Text(
            text = label,
            style = FreshTextTokens.settingsDescription,
            color = MaterialTheme.freshColors.secondaryText,
        )
    }
}

/** 一张形变样卡：[dragFraction] 是相对卡面短边的拖拽量（0.5 = 拖半个短边）。 */
@Composable
private fun DeformSample(
    label: String,
    pressProgress: Float,
    dragFraction: Offset = Offset.Zero,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(width = SampleWidth, height = SampleHeight)
                .graphicsLayer {
                    val shortSide = minOf(size.width, size.height)
                    val deform = liquidDeform(
                        size = size,
                        pressProgress = pressProgress,
                        drag = Offset(
                            x = dragFraction.x * shortSide,
                            y = dragFraction.y * shortSide,
                        ),
                        density = this,
                    )
                    scaleX = deform.scaleX
                    scaleY = deform.scaleY
                    translationX = deform.translationX
                    translationY = deform.translationY
                    transformOrigin = TransformOrigin(0.5f, 0.5f)
                }
                .clip(MenuShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "第 8 周",
                style = MaterialTheme.freshTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Text(
            text = label,
            style = FreshTextTokens.settingsDescription,
            color = MaterialTheme.freshColors.secondaryText,
        )
    }
}

/** 高光样卡的中性底色：预览专用（裸色值只在 src/debug，见 API 规范 §1.7）。 */
private val HighlightBackdrop = Color(0xFF5C6B7A)

private val SampleWidth = 96.dp
private val SampleHeight = 64.dp
