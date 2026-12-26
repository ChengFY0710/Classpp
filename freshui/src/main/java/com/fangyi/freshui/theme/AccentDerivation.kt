package com.fangyi.freshui.theme

import androidx.compose.ui.graphics.Color

// ===== 主题色派生规则（预设与自定义共用）=====
// 所有中性色按「H 取主色、S/L 锁定参考值」派生；默认蓝档的特判保留值由 ThemeAccent
// 自身处理，不经过这里的派生（保证改动前观感逐位一致）。saturationScale < 1 用于自定义
// 主题色：种子色度过低（近灰）时按比例收掉中性色的色度，避免灰主题把页面底染成暖灰。

// ===== 页面背景的 HSL 固定端 =====
// S/L 固定取中性底（饱和度较原中性底减半，背景更接近中性）：浅 S 9.09% / L 95.69%
// （默认蓝派生 #F3F4F5）、深 S 7.14% / L 6.86%（默认蓝派生 #101113）
private const val BackgroundSaturationLight = 1f / 11f
private const val BackgroundLightnessLight = 244f / 255f
private const val BackgroundSaturationDark = 1f / 14f
private const val BackgroundLightnessDark = 17.5f / 255f

// ===== 深色卡片面（surface）的 HSL 固定端 =====
// S/L 取自默认深色 surface #292D32（S 9.89% / L 17.84%）；浅色 surface 恒 #FFFFFF，
// 不随主题色。低色度自定义主题额外乘 saturationScale。
private const val SurfaceLightnessDark = 45.5f / 255f

// ===== outline 的 HSL 固定端 =====
// S/L 取自默认 outline：浅 #DCE2E7（S 18.64% / L 88.43%）、深 #2A2F36（S 12.5% / L 18.82%）
private const val OutlineSaturationLight = 11f / 59f
private const val OutlineLightnessLight = 225.5f / 255f
private const val OutlineSaturationDark = 1f / 8f
private const val OutlineLightnessDark = 48f / 255f

// ===== secondaryText 的 HSL 固定端 =====
// S/L 取自默认灰：浅 #ABAFB4（S 5.66% / L 68.82%）、深 #7E858D（S 6.17% / L 52.35%）
private const val SecondaryTextSaturationLight = 9f / 159f
private const val SecondaryTextLightnessLight = 175.5f / 255f
private const val SecondaryTextSaturationDark = 15f / 243f
private const val SecondaryTextLightnessDark = 133.5f / 255f

// ===== secondaryGrey 的 HSL 固定端 =====
// S/L 取自默认灰：浅 #60656C（S 5.88% / L 40%）、深 #C3C7CA（S 6.19% / L 77.84%）
private const val SecondaryGreySaturationLight = 12f / 204f
private const val SecondaryGreyLightnessLight = 102f / 255f
private const val SecondaryGreySaturationDark = 7f / 113f
private const val SecondaryGreyLightnessDark = 198.5f / 255f

// ===== onSurfaceCard 的 HSL 固定端 =====
// S/L 取自默认值：浅 #DCE2E7（S 18.64% / L 88.43%）、深 #4D5157（S 6.10% / L 32.16%）
private const val OnSurfaceCardSaturationLight = 11f / 59f
private const val OnSurfaceCardLightnessLight = 225.5f / 255f
private const val OnSurfaceCardSaturationDark = 10f / 164f
private const val OnSurfaceCardLightnessDark = 82f / 255f

/** 页面背景：H 取主色，S/L 固定取中性底（见上方常量），色度按 [saturationScale] 收敛 */
internal fun derivedBackground(
    hue: Float,
    darkTheme: Boolean,
    saturationScale: Float = 1f,
): Color = Color.hsl(
    hue = hue,
    saturation = (if (darkTheme) BackgroundSaturationDark else BackgroundSaturationLight) *
        saturationScale,
    lightness = if (darkTheme) BackgroundLightnessDark else BackgroundLightnessLight,
)

/** 深色卡片面：H 取主色，S 由调用方给定（预设按档位、自定义取 6%），L 取默认深色 surface */
internal fun derivedSurfaceDark(
    hue: Float,
    saturation: Float,
    saturationScale: Float = 1f,
): Color = Color.hsl(
    hue = hue,
    saturation = saturation * saturationScale,
    lightness = SurfaceLightnessDark,
)

/** 次级说明文字灰：H 取主色，S/L 固定取默认灰 */
internal fun derivedSecondaryText(
    hue: Float,
    darkTheme: Boolean,
    saturationScale: Float = 1f,
): Color = Color.hsl(
    hue = hue,
    saturation = (if (darkTheme) SecondaryTextSaturationDark else SecondaryTextSaturationLight) *
        saturationScale,
    lightness = if (darkTheme) SecondaryTextLightnessDark else SecondaryTextLightnessLight,
)

/** SettingsCard 说明行标题灰：H 取主色，S/L 固定取默认灰 */
internal fun derivedSecondaryGrey(
    hue: Float,
    darkTheme: Boolean,
    saturationScale: Float = 1f,
): Color = Color.hsl(
    hue = hue,
    saturation = (if (darkTheme) SecondaryGreySaturationDark else SecondaryGreySaturationLight) *
        saturationScale,
    lightness = if (darkTheme) SecondaryGreyLightnessDark else SecondaryGreyLightnessLight,
)

/** 卡面细弱元素：H 取主色，S/L 固定取默认值 */
internal fun derivedOnSurfaceCard(
    hue: Float,
    darkTheme: Boolean,
    saturationScale: Float = 1f,
): Color = Color.hsl(
    hue = hue,
    saturation = (if (darkTheme) OnSurfaceCardSaturationDark else OnSurfaceCardSaturationLight) *
        saturationScale,
    lightness = if (darkTheme) OnSurfaceCardLightnessDark else OnSurfaceCardLightnessLight,
)

/** 分割线/网格线：H 取主色，S/L 固定取默认 outline */
internal fun derivedOutline(
    hue: Float,
    darkTheme: Boolean,
    saturationScale: Float = 1f,
): Color = Color.hsl(
    hue = hue,
    saturation = (if (darkTheme) OutlineSaturationDark else OutlineSaturationLight) *
        saturationScale,
    lightness = if (darkTheme) OutlineLightnessDark else OutlineLightnessLight,
)

/** sRGB 色相（0..360）与 HSL 饱和度/明度；自定义主题色按种子色相派生中性色。 */
internal data class HslColor(
    val hue: Float,
    val saturation: Float,
    val lightness: Float,
)

internal fun Color.toHslColor(): HslColor {
    val max = maxOf(red, green, blue)
    val min = minOf(red, green, blue)
    val delta = max - min
    val lightness = (max + min) / 2f
    if (delta == 0f) return HslColor(hue = 0f, saturation = 0f, lightness = lightness)
    val saturation = delta / (1f - kotlin.math.abs(2f * lightness - 1f))
    val rawHue = when (max) {
        red -> 60f * (((green - blue) / delta) % 6f)
        green -> 60f * ((blue - red) / delta + 2f)
        else -> 60f * ((red - green) / delta + 4f)
    }
    return HslColor(
        hue = if (rawHue < 0f) rawHue + 360f else rawHue,
        saturation = saturation,
        lightness = lightness,
    )
}

/** sRGB 色相（0..360）；仅用于由主色派生中性色。 */
internal fun Color.hueDegrees(): Float = toHslColor().hue
