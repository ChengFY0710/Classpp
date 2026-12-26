package com.fangyi.freshui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.fangyi.freshui.R
// 显式导入（JVM 下 java.lang.* 默认导入；显式写出便于非 JVM 目标按同一份源码编译）
import java.lang.Math
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 主题色选择：预设档位（[Preset]，九档手调 token）或自定义种子（[Custom]，全派生）。
 *
 * 业务侧只在设置页的主题色选择里构造它，取色一律读 `colorScheme` / `freshColors`；
 * 它同时是色彩缓存（顶栏冻结帧、小组件重绘）的失效键——[Preset] / [Custom] 都是
 * 值相等的 data class，重组与跨进程读取都能稳定比较。
 *
 * 自定义派生规则（[Custom]）：
 * - 浅色主色精确采用种子色（强制不透明）；onPrimary 默认白色，仅当白字对比度低于
 *   2.3:1（种子明显很浅）才切纯黑——中等偏浅的颜色（如 #6CA369 / #5AB949）
 *   保留白字，不再按 AA 4.5:1 / 3:1 提前变黑；
 * - 深色主色在 Oklch 中保持色相、色度夹取到 sRGB 边界，提亮到相对亮度 ≈ 0.40
 *   （对齐现有九档深色主色实测区间；种子已足够亮时原样使用），onPrimary 取色相化
 *   深色并保持 AA 4.5:1；
 * - 其余槽位复用预设的 HSL 派生规则，低色度种子按 Oklch 色度收敛中性色饱和度，
 *   避免灰主题把页面底与分割线染暖。
 */
sealed interface AccentSpec {

    /** 设置页行尾显示的名称（预设取九档色名，自定义取「自定义」） */
    @get:StringRes
    val labelRes: Int

    /** 主色：预设取自档位手调 token；自定义浅色精确采用种子、深色按 Oklch 提亮到相对亮度约 0.40 */
    fun primary(darkTheme: Boolean): Color

    /** 主色上的前景色：浅色默认白字、对比度低于 2.3:1 切黑；深色取色相化深色并保证 AA 4.5:1 */
    fun onPrimary(darkTheme: Boolean): Color

    /** 选中方格用的 primaryContainer 不透明实色（替代半透明底，避免按压反馈透底闪烁） */
    fun containerSolid(darkTheme: Boolean): Color

    /** 弹层压暗遮罩色（alpha 固定：浅色 20%、深色 75%） */
    fun scrim(darkTheme: Boolean): Color

    /** 页面背景：默认 H 取主色，S/L 取中性底（预设可按档位直接指定） */
    fun background(darkTheme: Boolean): Color

    /** 卡片 / 浮层底色：浅色恒白，深色默认 H 取主色、S/L 取默认深色 surface（预设可按档位直接指定） */
    fun surface(darkTheme: Boolean): Color

    /** 次级说明文字灰：默认 H 取主色，S/L 取默认灰（预设可按档位直接指定） */
    fun secondaryText(darkTheme: Boolean): Color

    /** SettingsCard 纯文字说明行标题灰（比次级说明文字更实） */
    fun secondaryGrey(darkTheme: Boolean): Color

    /** 卡面细弱元素（卡片内分隔线、点状轨道、未选轨道、禁用底等） */
    fun onSurfaceCard(darkTheme: Boolean): Color

    /** 分割线 / 网格线 */
    fun outline(darkTheme: Boolean): Color

    /** 九档预设：完全复用 [ThemeAccent] 的手调 token 与既有 HSL 派生，默认蓝逐位不变 */
    @Immutable
    data class Preset(val accent: ThemeAccent) : AccentSpec {
        override val labelRes: Int get() = accent.labelRes
        override fun primary(darkTheme: Boolean): Color = accent.primary(darkTheme)
        override fun onPrimary(darkTheme: Boolean): Color = accent.onPrimary(darkTheme)
        override fun containerSolid(darkTheme: Boolean): Color = accent.containerSolid(darkTheme)
        override fun scrim(darkTheme: Boolean): Color = accent.scrim(darkTheme)
        override fun background(darkTheme: Boolean): Color = accent.background(darkTheme)
        override fun surface(darkTheme: Boolean): Color = accent.surface(darkTheme)
        override fun secondaryText(darkTheme: Boolean): Color = accent.secondaryText(darkTheme)
        override fun secondaryGrey(darkTheme: Boolean): Color = accent.secondaryGrey(darkTheme)
        override fun onSurfaceCard(darkTheme: Boolean): Color = accent.onSurfaceCard(darkTheme)
        override fun outline(darkTheme: Boolean): Color = accent.outline(darkTheme)
    }

    /**
     * 自定义主题色：以 [seed] 为唯一真源派生整套色板。
     * 种子按不透明处理；派生结果在构造时一次算好（拖拽预览每帧构造的成本可忽略）。
     */
    @Immutable
    data class Custom(val seed: Color) : AccentSpec {
        private val palette = CustomPalette(seed)

        override val labelRes: Int get() = R.string.appearance_accent_custom
        override fun primary(darkTheme: Boolean): Color = palette.primary(darkTheme)
        override fun onPrimary(darkTheme: Boolean): Color = palette.onPrimary(darkTheme)
        override fun containerSolid(darkTheme: Boolean): Color = palette.containerSolid(darkTheme)
        override fun scrim(darkTheme: Boolean): Color = palette.scrim(darkTheme)
        override fun background(darkTheme: Boolean): Color =
            derivedBackground(palette.hue, darkTheme, palette.saturationScale)

        override fun surface(darkTheme: Boolean): Color =
            if (!darkTheme) {
                Surface
            } else {
                derivedSurfaceDark(
                    palette.hue,
                    SurfaceSaturationDarkForCustom,
                    palette.saturationScale,
                )
            }

        override fun secondaryText(darkTheme: Boolean): Color =
            derivedSecondaryText(palette.hue, darkTheme, palette.saturationScale)

        override fun secondaryGrey(darkTheme: Boolean): Color =
            derivedSecondaryGrey(palette.hue, darkTheme, palette.saturationScale)

        override fun onSurfaceCard(darkTheme: Boolean): Color =
            derivedOnSurfaceCard(palette.hue, darkTheme, palette.saturationScale)

        override fun outline(darkTheme: Boolean): Color =
            derivedOutline(palette.hue, darkTheme, palette.saturationScale)
    }
}

/** 默认主题色（九档预设的第一档） */
val DefaultAccentSpec: AccentSpec = AccentSpec.Preset(ThemeAccent.Blue)

// ===== 自定义主题色派生常量 =====

/** 深色主色的相对亮度目标：现有九档深色主色实测 0.32–0.48，取中值 */
private const val DarkPrimaryTargetLuminance = 0.40f
/** 浅色 onPrimary 的切黑门槛：白字对比度不低于 2.3:1 就保留白（仅明显很浅才切黑） */
private const val LightOnPrimaryWhiteMinContrast = 2.3f
/** 深色 onPrimary 色相化深色候选的对比度底线（WCAG AA） */
private const val DarkOnPrimaryMinContrast = 4.5f
/** 深色面上自定义主题的中性底色度（与预设的非蓝/厦大蓝档一致） */
private const val SurfaceSaturationDarkForCustom = 0.06f
/** 自定义浅色选中底：主色 12% 叠白，即默认蓝 #E2EDFB 的构造方式 */
private const val LightContainerSolidAlpha = 0.12f
/** 深色选中底的固定 S/L：落在现有九档深色实色 S 19–32% / L 22–31% 的区间内 */
private const val DarkContainerSolidSaturation = 0.25f
private const val DarkContainerSolidLightness = 0.26f
/** 浅色压暗遮罩：反推自九档 #2D3339 一族（H 取主色、S 12.32%、L 20%，alpha 固定 20%） */
private const val LightScrimSaturation = 0.1232f
private const val LightScrimLightness = 0.20f
private const val LightScrimAlpha = 0x33 / 255f
/** 深色压暗遮罩：反推自九档近黑（S 随种子收缩到 21–42%、L ≈ 5%，alpha 固定 75%） */
private const val DarkScrimSaturationScale = 0.35f
private const val DarkScrimSaturationMin = 0.21f
private const val DarkScrimSaturationMax = 0.42f
private const val DarkScrimLightness = 0.05f
private const val DarkScrimAlpha = 0xBF / 255f
/** 深色主色上的前景：色相化深色（九档深色 onPrimary 的 S 71–100%、L 11–22%） */
private const val DarkOnPrimarySaturationBoost = 1.1f
private const val DarkOnPrimarySaturationMin = 0.7f
private const val DarkOnPrimaryLightness = 0.15f
/** 种子 Oklch 色度低于该值时按比例收敛中性色饱和度（0 = 纯灰，保持中性） */
private const val GrayChromaThreshold = 0.03f

@Immutable
private class CustomPalette(rawSeed: Color) {

    /** 种子强制不透明：带 alpha 的输入（取色器不会产生，防御外部传入）按实色处理 */
    private val seed = rawSeed.copy(alpha = 1f)
    private val hsl = seed.toHslColor()

    /** 1 = 正常上色；近灰种子趋近 0，中性色随之收掉色度 */
    private val chromaScale =
        (seed.toOklch().chroma / GrayChromaThreshold).coerceIn(0f, 1f)

    val hue: Float get() = hsl.hue
    val saturationScale: Float get() = chromaScale

    private val lightPrimary = seed
    private val darkPrimary =
        if (seed.luminance() >= DarkPrimaryTargetLuminance) {
            seed
        } else {
            liftToLuminance(seed, DarkPrimaryTargetLuminance)
        }

    private val lightOnPrimary =
        if (contrastRatio(seed, Color.White) >= LightOnPrimaryWhiteMinContrast) {
            Color.White
        } else {
            Color.Black
        }

    private val darkOnPrimary = run {
        val candidate = Color.hsl(
            hue = hsl.hue,
            saturation = (hsl.saturation * DarkOnPrimarySaturationBoost)
                .coerceIn(DarkOnPrimarySaturationMin, 1f) * chromaScale,
            lightness = DarkOnPrimaryLightness,
        )
        if (contrastRatio(candidate, darkPrimary) >= DarkOnPrimaryMinContrast) {
            candidate
        } else {
            Color.Black
        }
    }

    private val lightContainerSolid =
        seed.copy(alpha = LightContainerSolidAlpha).compositeOver(Color.White)

    private val darkContainerSolid = Color.hsl(
        hue = hsl.hue,
        saturation = DarkContainerSolidSaturation * chromaScale,
        lightness = DarkContainerSolidLightness,
    )

    private val lightScrim = Color.hsl(
        hue = hsl.hue,
        saturation = LightScrimSaturation * chromaScale,
        lightness = LightScrimLightness,
    ).copy(alpha = LightScrimAlpha)

    private val darkScrim = Color.hsl(
        hue = hsl.hue,
        saturation = (hsl.saturation * DarkScrimSaturationScale)
            .coerceIn(DarkScrimSaturationMin, DarkScrimSaturationMax) * chromaScale,
        lightness = DarkScrimLightness,
    ).copy(alpha = DarkScrimAlpha)

    fun primary(darkTheme: Boolean): Color = if (darkTheme) darkPrimary else lightPrimary
    fun onPrimary(darkTheme: Boolean): Color = if (darkTheme) darkOnPrimary else lightOnPrimary
    fun containerSolid(darkTheme: Boolean): Color =
        if (darkTheme) darkContainerSolid else lightContainerSolid

    fun scrim(darkTheme: Boolean): Color = if (darkTheme) darkScrim else lightScrim
}

private fun contrastRatio(first: Color, second: Color): Float {
    val firstLuminance = first.luminance() + 0.05f
    val secondLuminance = second.luminance() + 0.05f
    return maxOf(firstLuminance, secondLuminance) / minOf(firstLuminance, secondLuminance)
}

// ===== Oklch（sRGB 往返 + 色域夹取）=====
// 深色主色提亮用：HSL 明度在跨色相时不均匀（同 L 的黄色远比蓝色亮），自定义主题色
// 可能落在任意色相上，因此深色档按感知均匀的 Oklch 求解目标亮度。

private class Oklch(val lightness: Float, val chroma: Float, val hue: Float)

private fun Color.toOklch(): Oklch {
    val r = linearizeChannel(red)
    val g = linearizeChannel(green)
    val b = linearizeChannel(blue)
    val l = 0.4122214708f * r + 0.5363325363f * g + 0.0514459929f * b
    val m = 0.2119034982f * r + 0.6806995451f * g + 0.1073969566f * b
    val s = 0.0883024619f * r + 0.2817188376f * g + 0.6299787005f * b
    val l_ = cbrt(l)
    val m_ = cbrt(m)
    val s_ = cbrt(s)
    val lightness = 0.2104542553f * l_ + 0.7936177850f * m_ - 0.0040720468f * s_
    val a = 1.9779984951f * l_ - 2.4285922050f * m_ + 0.4505937099f * s_
    val bb = 0.0259040371f * l_ + 0.7827717662f * m_ - 0.8086757660f * s_
    val chroma = sqrt(a * a + bb * bb)
    val rawHue = Math.toDegrees(atan2(bb.toDouble(), a.toDouble())).toFloat()
    return Oklch(
        lightness = lightness,
        chroma = chroma,
        hue = if (rawHue < 0f) rawHue + 360f else rawHue,
    )
}

/** 提亮到目标相对亮度：在 Oklch 中保色相、色度按 sRGB 色域夹取，二分求解明度 */
private fun liftToLuminance(seed: Color, targetLuminance: Float): Color {
    val base = seed.toOklch()
    var low = base.lightness
    var high = 1f
    var best = seed
    repeat(24) {
        val mid = (low + high) / 2f
        val candidate = oklchToColor(mid, base.chroma, base.hue)
        best = candidate
        if (candidate.luminance() < targetLuminance) low = mid else high = mid
    }
    return best
}

/** Oklch → sRGB；超出色域时逐步收敛色度直到落回 sRGB（最后兜底为同明度中性灰） */
private fun oklchToColor(lightness: Float, chroma: Float, hue: Float): Color {
    var currentChroma = chroma
    while (currentChroma > 1e-4f) {
        oklchToSrgb(lightness, currentChroma, hue)?.let { (r, g, b) ->
            return Color(r, g, b, 1f)
        }
        currentChroma *= 0.86f
    }
    val (r, g, b) = oklchToSrgb(lightness, 0f, hue) ?: Triple(0f, 0f, 0f)
    return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
}

/** 返回 sRGB 编码值（0..1）；任一分量越界返回 null（可容 1e-4 的浮点误差） */
private fun oklchToSrgb(lightness: Float, chroma: Float, hueDegrees: Float): Triple<Float, Float, Float>? {
    val radians = Math.toRadians(hueDegrees.toDouble())
    val a = chroma * cos(radians).toFloat()
    val b = chroma * sin(radians).toFloat()
    val l_ = lightness + 0.3963377774f * a + 0.2158037573f * b
    val m_ = lightness - 0.1055613458f * a - 0.0638541728f * b
    val s_ = lightness - 0.0894841775f * a - 1.2914855480f * b
    val l = l_ * l_ * l_
    val m = m_ * m_ * m_
    val s = s_ * s_ * s_
    val r = 4.0767416621f * l - 3.3077115913f * m + 0.2309699292f * s
    val g = -1.2684380046f * l + 2.6097574011f * m - 0.3413193965f * s
    val blue = -0.0041960863f * l - 0.7034186147f * m + 1.7076147010f * s
    val sr = delinearizeChannel(r)
    val sg = delinearizeChannel(g)
    val sb = delinearizeChannel(blue)
    val epsilon = 1e-4f
    val inGamut = { value: Float -> value >= -epsilon && value <= 1f + epsilon }
    if (!inGamut(sr) || !inGamut(sg) || !inGamut(sb)) return null
    return Triple(sr.coerceIn(0f, 1f), sg.coerceIn(0f, 1f), sb.coerceIn(0f, 1f))
}

private fun linearizeChannel(channel: Float): Float =
    if (channel <= 0.04045f) {
        channel / 12.92f
    } else {
        ((channel + 0.055f) / 1.055f).pow(2.4f)
    }

private fun delinearizeChannel(channel: Float): Float =
    if (channel <= 0.0031308f) {
        12.92f * channel
    } else {
        1.055f * channel.pow(1f / 2.4f) - 0.055f
    }

private fun cbrt(value: Float): Float = Math.cbrt(value.toDouble()).toFloat()
