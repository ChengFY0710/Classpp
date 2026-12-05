package com.fangyi.freshui.effect

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue

/**
 * 弹层玻璃卡（PopupMenuCard / 周数选择弹窗）共用的玻璃材质（haze-glass）。
 * 与按钮的液态玻璃（Kyant backdrop）不同，
 * 这里走 Haze 的 Glass 管线：源在主窗口、效果在 Popup 窗口时，由 Haze 核心的
 * Screen 定位策略自动升格采样（HazePositionStrategy）。backdrop 做不到跨窗口——
 * 其 LayerBackdrop 用 localPositionOf 算偏移，只在同一 root / 窗口内成立，这正是
 * 弹层卡不能复用 glassSurface 的原因。
 *
 * 观感以 [GlassStyle.regular] 为底（内置响应式光学：折射、rim、specular 等），
 * 但**外观参数全部显式接管**——Haze 的内建 regular 预设按系统 uiMode
 * （LocalConfiguration）选深浅，与应用内手动主题可能不一致；其深色预设还带
 * contrast −0.31 / whitePoint −0.23 / chroma ×1.25，会把玻璃往中灰压。这里把
 * 差异通道全部写死，深浅只由主题令牌控制：
 * - shape：16dp 连续圆角，与 MenuShape 同尺寸。Haze 只接受自己的
 *   RoundedCornerShape / ContinuousRoundedCornerShape，吃不了 kyant shapes 的
 *   RoundedRectangle，卡壳 clip 仍用 MenuShape，两者圆滑程度需视觉核对；
 * - optics：模糊半径固定 16dp，与旧版菜单毛玻璃（hazeCardStyle radius = 16dp）对齐；
 *   depth 固定 1（纯模糊输入）——内置 regular 的深度是按最短边响应式的（0.65→1），
 *   弹层卡尺寸落在插值区，会把清晰背景按比例混进材质，背后文字出现「轮廓清晰的鬼影」；
 *   折射位移 / 深度以外的光学参数沿用 regular；
 * - 染纱：取 `freshColors.glassTint`（含 alpha）——浅色白 50% 奶白，
 *   深色黑 65% 压出纯黑观感；
 * - specular / ambient：强度分别取 `freshColors.glassSpecular` /
 *   `glassAmbient` 的 alpha（浅 48% / 15%，深 20% / 4%），深色压暗白色高光；
 * - contrast / whitePoint / chromaMultiplier 固定中性值（0 / 0 / 1），
 *   不再继承内建预设的深浅差异；
 * - 描边：显式关掉 regular 内置的黑色 edgeOutline 与 edgeShadow（透明 + 0dp），
 *   轮廓描边由卡壳（PopupGlassCard）自绘：浅色白、深色黑；
 * - 轮廓高光：rimHighlight 绕四边（sides = 1，regular 只亮上下边），强度取
 *   `freshColors.glassRimHighlight` 的 alpha——浅色 70%，深色 0（关闭白色光带，
 *   轮廓只由卡壳自绘的黑色描边表达）。specular 方向对齐 backdrop 的
 *   Highlight.Default：exponent 24 → 10（光斑更宽更柔）、光源移左上形成斜向反光。
 *
 * 同 [hazeTopBarStyle]：haze-glass 的 Style 按 identity（合并后按各部分）比较，
 * 每次重组新建会让效果重解析，必须 remember；参数变化才重建。
 *
 * [edgeProgress] 是玻璃边光的渐入进度（0~1，draw 阶段读取）：进场 scale 动画期间玻璃层
 * 被采样补偿反向缩放钉在最终几何上，rim / specular / ambient 若常亮会看起来不跟卡缩放；
 * 传弹层的收尾进度（`motion::glassEdgeProgress`）让边光在 scale 动画完成后才渐入。
 * 必须引用整个弹层生命周期稳定的状态源（motion），本函数按首次组合捕获该 lambda。
 */
@Composable
fun popupGlassStyle(
    blurRadius: Dp = 16.dp,
    cornerRadius: Dp = 16.dp,
    edgeProgress: (() -> Float)? = null,
): GlassStyle {
    val glassTint = MaterialTheme.freshColors.glassTint
    val glassSpecular = MaterialTheme.freshColors.glassSpecular
    val glassAmbient = MaterialTheme.freshColors.glassAmbient
    val glassRim = MaterialTheme.freshColors.glassRimHighlight
    return remember(blurRadius, cornerRadius, glassTint, glassSpecular, glassAmbient, glassRim) {
        GlassStyle.regular.then {
            // 边光渐入因子：在 Style 求值内读取，状态变化逐帧重解析、零重组
            val edge = (edgeProgress?.invoke() ?: 1f).coerceIn(0f, 1f)
            shape(ContinuousRoundedCornerShape(cornerRadius))
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(blurRadius),
                    // 纯模糊输入：不混入清晰背景（内置 regular 小尺寸会留 35% 清晰度，
                    // 背后文字会出现轮廓鬼影）
                    depth = OpticalSizeValue.Fixed(1f),
                )
            }
            // 染纱与高光强度全部取主题令牌（含 alpha），深浅只由令牌控制
            tint(glassTint)
            specularIntensity(glassSpecular.alpha * edge)
            ambientResponse(glassAmbient.alpha * edge)
            // 解耦 Haze 内建预设对系统 uiMode 的依赖：固定中性对比度 / 白点 / 彩度，
            // 去掉深色预设的 -0.31 / -0.23 / 1.25（会把玻璃往灰里压）
            contrast(0f)
            whitePoint(0f)
            chromaMultiplier(1f)
            // 去掉黑色描边与暗边，轮廓描边由卡壳自绘（浅色白 / 深色黑）
            edgeOutline(Color.Transparent, 0.dp)
            edgeShadow(Color.Transparent)
            // 白色轮廓高光绕四边：强度取令牌 alpha（浅 70% / 深 0），并随 [edgeProgress] 渐入
            rimHighlight(glassRim.alpha * edge, 1.5.dp, sides = 1f)
            // 方向性柔光对齐 backdrop 的 Highlight.Default：
            // 默认 24 的光斑太锐，降到 10 沿边铺开；光源移左上形成斜向反光
            specularExponent(10f)
            lightPosition(Alignment.TopStart)
        }
    }
}
