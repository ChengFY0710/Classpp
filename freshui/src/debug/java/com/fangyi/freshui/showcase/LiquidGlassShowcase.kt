package com.fangyi.freshui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.effect.HazeGlassOutline
import com.fangyi.freshui.motion.liquidDeform
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.MenuShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles

/**
 * 液态玻璃的陈列页：指尖光斑 / 边光指向 + 形变量级。
 *
 * 静态预览渲染不出 Haze 玻璃本体（采样源只存在于真机窗口内），所以这里只锁两件能截图
 * 的东西——它们正是「液态」的全部可见要素，与材质叠在一起就是真机观感：
 * - **指尖光斑与边光指向**：直接叠 [HazeGlassOutline]（无材质、纯自绘高光层），
 *   三张卡分别是「无指尖（固定左上光）/ 指尖在左下 / 指尖在右上」——近端随指尖全亮，
 *   光斑以指尖为中心；
 * - **形变量级**：用生产同一份 [liquidDeform] 算出的静止 / 按住 / 横向 / 纵向四档，
 *   卡身是普通 surface 卡（形变是绘制变换，与材质无关）。拖拽量按卡面短边的比例给，
 *   与屏幕密度无关。
 *
 * 磨砂底、染纱、模糊背景漂移与真机手感不在预览覆盖范围内，需在设备上看。
 */
@Composable
internal fun LiquidGlassShowcase() {
    ShowcaseSection(title = "指尖光斑与边光指向") {
        ShowcaseCard {
            ShowcaseField(label = "lightOrigin / spotStrength（无材质，只叠自绘高光层）") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    HighlightSample(label = "无指尖", spot = null)
                    HighlightSample(label = "指尖左下", spot = Offset(20f, 150f))
                    HighlightSample(label = "指尖右上", spot = Offset(260f, 24f))
                }
            }
            ShowcaseNote(
                "边光的近端从固定左上改为指向指尖，光斑以指尖为中心向外衰减——" +
                    "两颗光一起读作「手电照在磨砂玻璃上」。",
            )
        }
    }
    ShowcaseSection(title = "形变量级") {
        ShowcaseCard {
            ShowcaseField(label = "按压鼓起 + 各向异性拉伸 + tanh 阻尼位移（拖拽量 = 短边比例）") {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    DeformSample(label = "静止", pressProgress = 0f)
                    DeformSample(label = "按住（+0.8%）", pressProgress = 1f)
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
                        label = "拖十倍短边（钳位）",
                        pressProgress = 1f,
                        dragFraction = Offset(10f, 0f),
                    )
                }
            }
            ShowcaseNote(
                "量级刻意极小：拖动只在短边的 3%～10% 内收敛，放大不超过 3%——" +
                    "读作被指尖黏住拉走一点，卡片不会真的离开锚点。",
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
