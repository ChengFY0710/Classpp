package com.fangyi.freshui.effect

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * Haze 玻璃材质（可复用）：样式本体 [hazeGlassStyle] + 玻璃层组件 [HazeGlassSurface]。
 * 目前由弹层玻璃卡（PopupMenuCard / 周数选择弹窗）消费，其他需要玻璃表层的组件可直接复用。
 *
 * 技术路线：Haze 的 Glass 管线——源在主窗口、效果在 Popup 窗口时，由 Haze 核心的
 * Screen 定位策略自动升格采样（HazePositionStrategy）。Kyant backdrop 做不到跨窗口——
 * 其 LayerBackdrop 用 localPositionOf 算偏移，只在同一 root / 窗口内成立，这正是
 * 弹层卡不能复用 glassSurface 的原因。
 *
 * 样式以 [GlassStyle.regular] 为底（内置响应式光学：折射、rim、specular 等），
 * 但**外观参数全部显式接管**——Haze 的内建 regular 预设按系统 uiMode
 * （LocalConfiguration）选深浅，与应用内手动主题可能不一致；其深色预设还带
 * contrast −0.31 / whitePoint −0.23 / chroma ×1.25，会把玻璃往中灰压。这里把
 * 差异通道全部写死，深浅只由主题令牌控制：
 * - shape：连续圆角，默认 16dp（与 MenuShape 同尺寸）。Haze 只接受自己的
 *   RoundedCornerShape / ContinuousRoundedCornerShape，吃不了 kyant shapes 的
 *   RoundedRectangle；
 * - optics：模糊半径默认 10dp，depth 固定 1（纯模糊输入）——内置 regular 的深度是
 *   按最短边响应式的（0.65→1），弹层卡尺寸落在插值区会把清晰背景混进材质，背后
 *   文字出现「轮廓清晰的残影」；
 * - 染纱：取 `freshColors.glassTint`（含 alpha）——浅色白 50% 奶白，深色纯黑 50% 压暗；
 * - specular / ambient：强度分别取 `freshColors.glassSpecular` / `glassAmbient` 的
 *   alpha（浅 48% / 15%，深 onSurface 20% / 20%）；
 * - contrast / whitePoint / chromaMultiplier 固定中性值（0 / 0 / 1），
 *   不再继承内建预设的深浅差异；
 * - 描边：显式关掉 regular 内置的黑色 edgeOutline 与 edgeShadow（透明 + 0dp），
 *   轮廓描边由 [HazeGlassSurface] 自绘（浅色白、深色黑）——Haze 的 edgeOutline
 *   画在形状外侧，会被外层形状 clip 裁掉；
 * - 轮廓高光：rimHighlight 绕四边（sides = 1，regular 只亮上下边），强度取
 *   `freshColors.glassRimHighlight` 的 alpha（浅 70% / 深 onSurface 20%）。
 *   specular 方向对齐 backdrop 的 Highlight.Default：exponent 24 → 10（光斑更宽更柔）、
 *   光源移左上形成斜向反光。边光常亮、随所在图层缩放（不做渐入）。
 *
 * [cornerScale] 服务缩放动画的形状跟卡补偿（见 PopupGlassCard 的
 * glassMotionCompensation）：形状圆角逐帧取 `cornerRadius × cornerScale()`，
 * 让玻璃材质轮廓在采样钉住背景的同时仍贴住缩放后的卡缘。lambda 需读取弹层生命周期内
 * 同一份动画状态（Style 块会观察它并逐帧重解析，不重组调用点）；null 表示恒 1。
 *
 * 同 [hazeTopBarStyle]：haze-glass 的 Style 按 identity（合并后按各部分）比较，
 * 每次重组新建会让效果重解析，必须 remember；参数变化才重建。
 */
@Composable
fun hazeGlassStyle(
    blurRadius: Dp = 10.dp,
    cornerRadius: Dp = 16.dp,
    cornerScale: (() -> Float)? = null,
): GlassStyle {
    val glassTint = MaterialTheme.freshColors.glassTint
    val glassSpecular = MaterialTheme.freshColors.glassSpecular
    val glassAmbient = MaterialTheme.freshColors.glassAmbient
    val glassRim = MaterialTheme.freshColors.glassRimHighlight
    return remember(blurRadius, cornerRadius, cornerScale, glassTint, glassSpecular, glassAmbient, glassRim) {
        GlassStyle.regular.then {
            // 圆角随缩放补偿逐帧取值（动画过冲也只在小范围，coerce 兜住异常输入）
            val scale = (cornerScale?.invoke() ?: 1f).coerceIn(0f, 4f)
            shape(ContinuousRoundedCornerShape(cornerRadius * scale))
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(blurRadius),
                    // 纯模糊输入：不混入清晰背景，避免背后文字出现轮廓残影
                    depth = OpticalSizeValue.Fixed(1f),
                )
            }
            // 染纱与高光强度全部取主题令牌（含 alpha），深浅只由令牌控制
            tint(glassTint)
            specularIntensity(glassSpecular.alpha)
            ambientResponse(glassAmbient.alpha)
            // 解耦 Haze 内建预设对系统 uiMode 的依赖：固定中性对比度 / 白点 / 彩度，
            // 去掉深色预设的 -0.31 / -0.23 / 1.25（会把玻璃往灰里压）
            contrast(0f)
            whitePoint(0f)
            chromaMultiplier(1f)
            // 去掉黑色描边与暗边，轮廓描边由 HazeGlassSurface 自绘（浅色白 / 深色黑）
            edgeOutline(Color.Transparent, 0.dp)
            edgeShadow(Color.Transparent)
            // 白色轮廓高光绕四边：强度取令牌 alpha（浅 70% / 深 onSurface 20%）
            rimHighlight(glassRim.alpha, 1.5.dp, sides = 1f)
            // 方向性柔光对齐 backdrop 的 Highlight.Default：
            // 默认 24 的光斑太锐，降到 10 沿边铺开；光源移左上形成斜向反光
            specularExponent(10f)
            lightPosition(Alignment.TopStart)
        }
    }
}

/** 玻璃高光描边线宽（自绘，[HazeGlassSurface] 专用）。 */
private val HazeGlassOutlineWidth = 1.dp

/**
 * 可复用的玻璃表层：把玻璃材质与自绘高光描边一次接好，通常作为卡片的背景层使用——
 * 放在底色之上、内容之下，`Modifier.matchParentSize()` 铺满卡片：
 *
 * ```kotlin
 * Box(Modifier.clip(shape).background(surface)) {
 *     HazeGlassSurface(
 *         input = hazeSources(hazeState),
 *         shape = shape,
 *         modifier = Modifier.matchParentSize(),
 *     )
 *     content()
 * }
 * ```
 *
 * [input] 统一经 [hazeSources] 构造（采样 z 序约定见 docs/AGENTS.md）；
 * [outlineColor] 默认取主题令牌 `freshColors.glassHighlightOutline`（浅色白 50% /
 * 深色黑 20%），传 `Color.Transparent` 可关闭描边。Haze 的 edgeOutline 是固定色、
 * 且画在形状外侧，会被外层形状 clip 裁掉，故描边在层内自绘。
 *
 * 玻璃层自身不做采样补偿：Haze 的材质轮廓（rim / 折射边）画在子层形状边界上，
 * 直接反向缩放会把轮廓钉在静止位置。需要缩放动画的宿主用「布局尺寸随缩放取
 * s × 卡面 + 1/s 反向缩放」的形状跟卡方案（见 PopupGlassCard 的
 * glassMotionCompensation），把 [hazeGlassStyle] 的 `cornerScale` 接同一缩放值，
 * 并把描边改挂到随卡缩放的图层（[HazeGlassOutline]）。
 */
@Composable
fun HazeGlassSurface(
    input: HazeInput,
    shape: Shape,
    modifier: Modifier = Modifier,
    style: GlassStyle = hazeGlassStyle(),
    outlineColor: Color = MaterialTheme.freshColors.glassHighlightOutline,
) {
    Box(
        modifier = modifier
            .hazeGlass(
                input = input,
                style = style,
                performanceMode = HazePerformanceMode.Balanced,
            )
            .drawWithContent {
                drawContent()
                drawGlassOutline(shape, outlineColor)
            },
    )
}

/**
 * 玻璃高光描边的独立绘制层（无材质、空内容）：供做缩放采样补偿的宿主把描边挂回
 * 随卡缩放的图层——补偿子层（1/s 反向缩放）里的描边会失去卡壳的缩放。形状按本层
 * 尺寸创建、随所在图层一起缩放；通常 `Modifier.matchParentSize()` 铺在玻璃层之上、
 * 内容之下，描边色默认同 [HazeGlassSurface]。
 */
@Composable
internal fun HazeGlassOutline(
    shape: Shape,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.freshColors.glassHighlightOutline,
) {
    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            drawGlassOutline(shape, color)
        },
    )
}

/** 沿形状内缘画 1dp 高光描边：描边整体内缩半线宽，避免被形状 clip 切掉一半。 */
private fun DrawScope.drawGlassOutline(shape: Shape, color: Color) {
    if (color.alpha <= 0f) return
    val stroke = HazeGlassOutlineWidth.toPx()
    val outline = shape.createOutline(
        size = Size(
            width = (size.width - stroke).coerceAtLeast(0f),
            height = (size.height - stroke).coerceAtLeast(0f),
        ),
        layoutDirection = layoutDirection,
        density = this,
    )
    translate(stroke / 2f, stroke / 2f) {
        drawOutline(outline = outline, color = color, style = Stroke(width = stroke))
    }
}
