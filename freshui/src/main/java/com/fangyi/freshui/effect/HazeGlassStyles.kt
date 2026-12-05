package com.fangyi.freshui.effect

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassOptics
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue

/**
 * 弹层菜单卡的玻璃材质（haze-glass）。与按钮的液态玻璃（Kyant backdrop）不同，
 * 这里走 Haze 的 Glass 管线：源在主窗口、效果在 Popup 窗口时，由 Haze 核心的
 * Screen 定位策略自动升格采样（HazePositionStrategy）。backdrop 做不到跨窗口——
 * 其 LayerBackdrop 用 localPositionOf 算偏移，只在同一 root / 窗口内成立，这正是
 * 菜单卡不能复用 glassSurface 的原因。
 *
 * 观感以 [GlassStyle.regular] 为底（内置响应式光学：折射、rim highlight、
 * edge outline、specular / ambient 全套），覆盖五处：
 * - shape：16dp 连续圆角，与 MenuShape 同尺寸。Haze 只接受自己的
 *   RoundedCornerShape / ContinuousRoundedCornerShape，吃不了 kyant shapes 的
 *   RoundedRectangle，卡壳 clip 仍用 MenuShape，两者圆滑程度需视觉核对；
 * - optics：模糊半径固定 16dp，与旧版菜单毛玻璃（hazeCardStyle radius = 16dp）对齐，
 *   折射位移 / 深度沿用 regular 的响应式取值；
 * - tint：主题 hazeTint（浅色白纱 / 深色黑纱）50%。低于磨砂卡的 70%——玻璃材质自带
 *   光学提亮，浓度过高会把折射与 rim 盖没，菜单可读性由卡壳不透明底色兜底；
 * - 描边：显式关掉 regular 内置的黑色 edgeOutline 与 edgeShadow（透明 + 0dp），
 *   轮廓描边由卡壳（PopupGlassCard）自绘：浅色白、深色黑；
 * - 轮廓高光：浅色保留 rimHighlight 绕四边（sides = 1，regular 只亮上下边），
 *   与自绘白色描边形成高光轮廓；深色关闭白色 rim（rim 颜色固定白，无法变黑），
 *   轮廓只由自绘的黑色描边表达——否则白色光带会把黑描边盖成「白色描边」。
 *   rim / specular 颜色由 Haze 固定为白色，只能调强度、宽度与亮边分布；
 *   方向性柔光再按 backdrop 的默认观感调校：specularExponent 24 → 10（光斑更宽更柔）、
 *   lightPosition 移到左上形成斜向反光。
 *
 * 同 [hazeTopBarStyle]：haze-glass 的 Style 按 identity（合并后按各部分）比较，
 * 每次重组新建会让效果重解析，必须 remember；参数变化才重建。
 */
@Composable
fun menuGlassStyle(
    blurRadius: Dp = 16.dp,
    tintAlpha: Float = 0.5f,
    cornerRadius: Dp = 16.dp,
): GlassStyle {
    val glassTint = MaterialTheme.freshColors.hazeTint
    val isDark = MaterialTheme.isDarkTheme
    return remember(blurRadius, tintAlpha, cornerRadius, glassTint, isDark) {
        GlassStyle.regular.then {
            shape(ContinuousRoundedCornerShape(cornerRadius))
            optics { copy(blurRadius = OpticalSizeValue.Fixed(blurRadius)) }
            tint(glassTint.copy(alpha = tintAlpha))
            // 去掉黑色描边与暗边，轮廓描边由卡壳自绘（浅色白 / 深色黑）
            edgeOutline(Color.Transparent, 0.dp)
            edgeShadow(Color.Transparent)
            if (isDark) {
                // 深色关闭白色 rim：轮廓交给深色下自绘的黑色描边，
                // 否则白色光带叠在边缘，观感仍是「白色描边」
                rimHighlight(0f, 0.dp, sides = 0f)
            } else {
                // 白色轮廓高光绕四边（Haze 颜色固定白，不可配；regular 默认只亮上下边）
                rimHighlight(0.7f, 1.5.dp, sides = 1f)
            }
            // 方向性柔光对齐 backdrop 的 Highlight.Default：
            // 默认 24 的光斑太锐，降到 10 沿边铺开；光源移左上形成斜向反光
            specularExponent(10f)
            lightPosition(Alignment.TopStart)
        }
    }
}
