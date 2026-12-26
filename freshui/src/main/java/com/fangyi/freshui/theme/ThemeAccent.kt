package com.fangyi.freshui.theme

import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import com.fangyi.freshui.R

// ===== 主题色九档（文件私有）=====
// 每档手工调校浅/深两套主色、前景色、选中实色与压暗遮罩；默认蓝直接复用 Color.kt 既有
// 常量，保证默认观感逐位一致。页面背景、深色 surface、secondaryText 默认按 HSL 规则
// 派生，个别档位（澎湃）可在 tokens 里直接指定覆盖；outline、secondaryGrey 与
// onSurfaceCard 不在此定义：派生规则集中在 AccentDerivation.kt（H = 主色色相，S/L 取
// 对应中性色；浅色 surface 恒 #FFFFFF）；outline、secondaryGrey 与 onSurfaceCard 的
// 默认蓝保留原值。scrim 保持既有 alpha（浅 20% / 深 75%），默认蓝保留原值、其余档饱和度较原值降低 30%、只换暗色色相。自定义主题色
// 由 AccentSpec.Custom 按同一套规则全派生。
// 对比度约束（primary/onPrimary ≥ 4.5:1，澎湃例外）由 ThemeAccentTest 固化。
private val TealPrimary = Color(0xFF007C8C)
private val TealPrimaryContainerSolid = Color(0xFFE0F1F3)
private val TealScrim = Color(0x332D393A)

private val GreenPrimary = Color(0xFF0C7F38)
private val GreenPrimaryContainerSolid = Color(0xFFE1F3E7)
private val GreenScrim = Color(0x332E3A33)

private val PurplePrimary = Color(0xFF6B4BE0)
private val PurplePrimaryContainerSolid = Color(0xFFEDE8FB)
private val PurpleScrim = Color(0x33302D39)

private val OrangePrimary = Color(0xFFB85600)
private val OrangePrimaryContainerSolid = Color(0xFFF8EBDE)
private val OrangeScrim = Color(0x3339332D)

private val PinkPrimary = Color(0xFFD6336C)
private val PinkPrimaryContainerSolid = Color(0xFFFAE6ED)
private val PinkScrim = Color(0x33392D33)

// 厦大蓝：浅色取给定的品牌 navy #204586；深色按既有惯例提亮
private val XmuBluePrimary = Color(0xFF204586)
private val XmuBluePrimaryContainerSolid = Color(0xFFE4E9F4)
private val XmuBlueScrim = Color(0x332D3139)

// 山大红：浅色取给定的品牌 red #86201D；深色按既有惯例提亮
private val SduRedPrimary = Color(0xFF86201D)
private val SduRedPrimaryContainerSolid = Color(0xFFF6E5E3)
private val SduRedScrim = Color(0x33392D2D)

// 澎湃：主色、背景、深色 surface 与次级说明文字按指定色值直接取值（浅 primary #4B80F7 /
// 深 #4077EF，背景浅 #F3F3F3 / 深 #0F1114，深色 surface #242424，次级文字浅 #999999 /
// 深 #959595），onPrimary 恒白、不做对比度微调
private val HyperOsPrimary = Color(0xFF4B80F7)
private val HyperOsPrimaryContainerSolid = Color(0xFFE9F0FE)
private val HyperOsScrim = Color(0x332D3139)
private val HyperOsBackground = Color(0xFFF3F3F3)
private val HyperOsSecondaryText = Color(0xFF999999)

private val DarkTealPrimary = Color(0xFF4FC8D4)
private val DarkTealOnPrimary = Color(0xFF003A40)
private val DarkTealPrimaryContainerSolid = Color(0xFF2E464B)
private val DarkTealScrim = Color(0xBF080F0F)

private val DarkGreenPrimary = Color(0xFF55CC7C)
private val DarkGreenOnPrimary = Color(0xFF00391A)
private val DarkGreenPrimaryContainerSolid = Color(0xFF2F4437)
private val DarkGreenScrim = Color(0xBF080F0A)

private val DarkPurplePrimary = Color(0xFFA98BFF)
private val DarkPurpleOnPrimary = Color(0xFF2A1060)
private val DarkPurplePrimaryContainerSolid = Color(0xFF3B3556)
private val DarkPurpleScrim = Color(0xBF0E0C13)

private val DarkOrangePrimary = Color(0xFFF2933D)
private val DarkOrangeOnPrimary = Color(0xFF4A2600)
private val DarkOrangePrimaryContainerSolid = Color(0xFF4C3B2A)
private val DarkOrangeScrim = Color(0xBF110C07)

private val DarkPinkPrimary = Color(0xFFFF7DA0)
private val DarkPinkOnPrimary = Color(0xFF4D0A20)
private val DarkPinkPrimaryContainerSolid = Color(0xFF4C2F3B)
private val DarkPinkScrim = Color(0xBF130B0E)

private val DarkXmuBluePrimary = Color(0xFF8FB2FF)
private val DarkXmuBlueOnPrimary = Color(0xFF0A1A40)
private val DarkXmuBluePrimaryContainerSolid = Color(0xFF303C5C)
private val DarkXmuBlueScrim = Color(0xBF0C0E13)

private val DarkSduRedPrimary = Color(0xFFFF8A80)
private val DarkSduRedOnPrimary = Color(0xFF450B08)
private val DarkSduRedPrimaryContainerSolid = Color(0xFF4A2B29)
private val DarkSduRedScrim = Color(0xBF130C0B)

private val DarkHyperOsPrimary = Color(0xFF4077EF)
private val DarkHyperOsOnPrimary = Color(0xFFFFFFFF)
private val DarkHyperOsPrimaryContainerSolid = Color(0xFF344260)
private val DarkHyperOsScrim = Color(0xBF0A0C10)
private val DarkHyperOsBackground = Color(0xFF0F1114)
private val DarkHyperOsSurface = Color(0xFF242424)
private val DarkHyperOsSecondaryText = Color(0xFF959595)

// 半透明槽位的派生透明度：与改动前的蓝值逐位一致（0x1F/0x4D/0x45/0x99）
internal const val PrimaryContainerAlphaLight = 0x1F / 255f
internal const val PrimaryContainerAlphaDark = 0x45 / 255f
internal const val InversePrimaryAlphaLight = 0x4D / 255f
internal const val InversePrimaryAlphaDark = 0x99 / 255f

// ===== 深色卡片面（surface）的 HSL 固定端 =====
// S/L 取自默认深色 surface #292D32（S 9.89% / L 17.84%），H 取当前深色主色；
// 浅色 surface 恒 #FFFFFF，不随主题色。除默认蓝与厦大蓝外，其余档在深色面上
// S 降至 6%，避免低明度底色过艳（澎湃直接指定深色 surface，不参与派生）。
private const val SurfaceSaturationDark = 9f / 91f
private const val SurfaceSaturationDarkSoft = 0.06f

/**
 * 主题色（强调色）九选一：换 primary 家族——primary / onPrimary / primaryContainer /
 * inversePrimary / [FreshColors.primaryContainerSolid]——以及页面背景 [background]、
 * 深色卡片面 [surface]、分割线 [outline]、次级说明文字 [secondaryText]、
 * SettingsCard 说明行标题 [secondaryGrey]、卡面细弱元素 [FreshColors.onSurfaceCard]
 * 与弹层压暗遮罩 [scrim]；其余背景层（error、
 * 紧急旗标、AI 光场）与 [FreshColors.storageApp] 均固定。
 * 枚举顺序即色板顺序（蓝/澎湃/厦大蓝/青/绿/紫/橙/粉/山大红）。
 *
 * 业务代码只在主题色选择器里读色球颜色（[primary]），其余场景一律读
 * `colorScheme` / `freshColors` 槽位。
 */
enum class ThemeAccent(@StringRes val labelRes: Int, private val tokens: AccentTokens) {
    Blue(
        R.string.appearance_accent_blue,
        AccentTokens(
            lightPrimary = Primary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = PrimaryContainerSolid,
            lightScrim = Scrim,
            darkPrimary = DarkPrimary,
            darkOnPrimary = DarkOnPrimary,
            darkContainerSolid = DarkPrimaryContainerSolid,
            darkScrim = DarkScrim,
        ),
    ),
    HyperOs(
        R.string.appearance_accent_hyperos,
        AccentTokens(
            lightPrimary = HyperOsPrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = HyperOsPrimaryContainerSolid,
            lightScrim = HyperOsScrim,
            darkPrimary = DarkHyperOsPrimary,
            darkOnPrimary = DarkHyperOsOnPrimary,
            darkContainerSolid = DarkHyperOsPrimaryContainerSolid,
            darkScrim = DarkHyperOsScrim,
            lightBackground = HyperOsBackground,
            darkBackground = DarkHyperOsBackground,
            darkSurface = DarkHyperOsSurface,
            lightSecondaryText = HyperOsSecondaryText,
            darkSecondaryText = DarkHyperOsSecondaryText,
        ),
    ),
    XmuBlue(
        R.string.appearance_accent_xmu_blue,
        AccentTokens(
            lightPrimary = XmuBluePrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = XmuBluePrimaryContainerSolid,
            lightScrim = XmuBlueScrim,
            darkPrimary = DarkXmuBluePrimary,
            darkOnPrimary = DarkXmuBlueOnPrimary,
            darkContainerSolid = DarkXmuBluePrimaryContainerSolid,
            darkScrim = DarkXmuBlueScrim,
        ),
    ),
    Teal(
        R.string.appearance_accent_teal,
        AccentTokens(
            lightPrimary = TealPrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = TealPrimaryContainerSolid,
            lightScrim = TealScrim,
            darkPrimary = DarkTealPrimary,
            darkOnPrimary = DarkTealOnPrimary,
            darkContainerSolid = DarkTealPrimaryContainerSolid,
            darkScrim = DarkTealScrim,
            darkSurfaceSaturation = SurfaceSaturationDarkSoft,
        ),
    ),
    Green(
        R.string.appearance_accent_green,
        AccentTokens(
            lightPrimary = GreenPrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = GreenPrimaryContainerSolid,
            lightScrim = GreenScrim,
            darkPrimary = DarkGreenPrimary,
            darkOnPrimary = DarkGreenOnPrimary,
            darkContainerSolid = DarkGreenPrimaryContainerSolid,
            darkScrim = DarkGreenScrim,
            darkSurfaceSaturation = SurfaceSaturationDarkSoft,
        ),
    ),
    Purple(
        R.string.appearance_accent_purple,
        AccentTokens(
            lightPrimary = PurplePrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = PurplePrimaryContainerSolid,
            lightScrim = PurpleScrim,
            darkPrimary = DarkPurplePrimary,
            darkOnPrimary = DarkPurpleOnPrimary,
            darkContainerSolid = DarkPurplePrimaryContainerSolid,
            darkScrim = DarkPurpleScrim,
            darkSurfaceSaturation = SurfaceSaturationDarkSoft,
        ),
    ),
    Orange(
        R.string.appearance_accent_orange,
        AccentTokens(
            lightPrimary = OrangePrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = OrangePrimaryContainerSolid,
            lightScrim = OrangeScrim,
            darkPrimary = DarkOrangePrimary,
            darkOnPrimary = DarkOrangeOnPrimary,
            darkContainerSolid = DarkOrangePrimaryContainerSolid,
            darkScrim = DarkOrangeScrim,
            darkSurfaceSaturation = SurfaceSaturationDarkSoft,
        ),
    ),
    Pink(
        R.string.appearance_accent_pink,
        AccentTokens(
            lightPrimary = PinkPrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = PinkPrimaryContainerSolid,
            lightScrim = PinkScrim,
            darkPrimary = DarkPinkPrimary,
            darkOnPrimary = DarkPinkOnPrimary,
            darkContainerSolid = DarkPinkPrimaryContainerSolid,
            darkScrim = DarkPinkScrim,
            darkSurfaceSaturation = SurfaceSaturationDarkSoft,
        ),
    ),
    SduRed(
        R.string.appearance_accent_sdu_red,
        AccentTokens(
            lightPrimary = SduRedPrimary,
            lightOnPrimary = OnPrimary,
            lightContainerSolid = SduRedPrimaryContainerSolid,
            lightScrim = SduRedScrim,
            darkPrimary = DarkSduRedPrimary,
            darkOnPrimary = DarkSduRedOnPrimary,
            darkContainerSolid = DarkSduRedPrimaryContainerSolid,
            darkScrim = DarkSduRedScrim,
            darkSurfaceSaturation = SurfaceSaturationDarkSoft,
        ),
    ),
    ;

    /** 当前档位主色（浅 / 深两套手调 token） */
    fun primary(darkTheme: Boolean): Color =
        if (darkTheme) tokens.darkPrimary else tokens.lightPrimary

    /** 主色上的前景色（浅 / 深两套手调 token） */
    fun onPrimary(darkTheme: Boolean): Color =
        if (darkTheme) tokens.darkOnPrimary else tokens.lightOnPrimary

    /** 选中方格用的 primaryContainer 不透明实色（浅 / 深两套手调 token） */
    fun containerSolid(darkTheme: Boolean): Color =
        if (darkTheme) tokens.darkContainerSolid else tokens.lightContainerSolid

    /** 页面背景：个别档位直接指定；其余 H 取当前主色，S/L 固定取中性底（规则见 AccentDerivation.kt） */
    fun background(darkTheme: Boolean): Color =
        (if (darkTheme) tokens.darkBackground else tokens.lightBackground)
            ?: derivedBackground(primary(darkTheme).hueDegrees(), darkTheme)

    /** 卡片/浮层底：浅色恒 #FFFFFF；深色个别档位直接指定，其余 H 取当前主色，S/L 取默认深色 surface（除默认蓝/厦大蓝外 S 降至 6%） */
    fun surface(darkTheme: Boolean): Color =
        if (!darkTheme) {
            Surface
        } else {
            tokens.darkSurface
                ?: derivedSurfaceDark(primary(true).hueDegrees(), tokens.darkSurfaceSaturation)
        }

    /** 次级说明文字灰：个别档位直接指定；其余 H 取当前主色，S/L 固定取默认灰（规则见 AccentDerivation.kt） */
    fun secondaryText(darkTheme: Boolean): Color =
        (if (darkTheme) tokens.darkSecondaryText else tokens.lightSecondaryText)
            ?: derivedSecondaryText(primary(darkTheme).hueDegrees(), darkTheme)

    /** SettingsCard 说明行标题灰：默认蓝保留原值；其余档 H 取当前主色，S/L 取默认灰 */
    fun secondaryGrey(darkTheme: Boolean): Color = when (this) {
        Blue -> if (darkTheme) DarkSecondaryGrey else SecondaryGrey
        else -> derivedSecondaryGrey(primary(darkTheme).hueDegrees(), darkTheme)
    }

    /** 卡面细弱元素：默认蓝保留原值；其余档 H 取当前主色，S/L 取默认值 */
    fun onSurfaceCard(darkTheme: Boolean): Color = when (this) {
        Blue -> if (darkTheme) DarkOnSurfaceCard else OnSurfaceCard
        else -> derivedOnSurfaceCard(primary(darkTheme).hueDegrees(), darkTheme)
    }

    /** 分割线/网格线：默认蓝保留原值；其余档 H 取当前主色，S/L 取默认 outline */
    fun outline(darkTheme: Boolean): Color = when (this) {
        Blue -> if (darkTheme) DarkOutline else Outline
        else -> derivedOutline(primary(darkTheme).hueDegrees(), darkTheme)
    }

    /** 弹层压暗遮罩色（alpha 固定：浅色 20%、深色 75%） */
    fun scrim(darkTheme: Boolean): Color =
        if (darkTheme) tokens.darkScrim else tokens.lightScrim
}

@Immutable
private data class AccentTokens(
    val lightPrimary: Color,
    val lightOnPrimary: Color,
    val lightContainerSolid: Color,
    val lightScrim: Color,
    val darkPrimary: Color,
    val darkOnPrimary: Color,
    val darkContainerSolid: Color,
    val darkScrim: Color,
    val darkSurfaceSaturation: Float = SurfaceSaturationDark,
    // 非空时覆盖 HSL 派生结果（如澎湃直接指定背景、深色 surface 与次级说明文字）
    val lightBackground: Color? = null,
    val darkBackground: Color? = null,
    val darkSurface: Color? = null,
    val lightSecondaryText: Color? = null,
    val darkSecondaryText: Color? = null,
)
