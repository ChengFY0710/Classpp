package com.fangyi.freshui.theme

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// 显式装配的槽位之外，secondary / tertiary / outlineVariant 等停留 M3 紫色基线：
// 当前业务零消费属有意留白，任何槽位使用前必须先在此显式装配（见《颜色使用规范》第 12 节）。
private val LightColorScheme = lightColorScheme(
    primary = Primary,
    onPrimary = OnPrimary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = OnPrimaryContainer,
    inversePrimary = InversePrimary,
    background = Background,
    surface = Surface,
    onSurface = OnSurface,
    onSurfaceVariant = OnSurfaceVariant,
    // M3 对话框（AlertDialog/DatePickerDialog）的默认底色就是它，不可省：
    // 不传会静默回退库默认的淡紫灰 baseline
    surfaceContainerHigh = SurfaceContainerHigh,
    outline = Outline,
    error = Error,
    onError = OnError,
    errorContainer = ErrorContainer,
    onErrorContainer = OnErrorContainer,
    scrim = Scrim,
)

private val DarkColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = DarkInversePrimary,
    background = DarkBackground,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceContainerHigh,
    outline = DarkOutline,
    error = DarkError,
    onError = DarkOnError,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    scrim = DarkScrim,
)

/**
 * colorScheme 槽位之外的自定义主题色。
 * 浅色/深色各一套取值，由 [FreshTheme] 按模式 provide。
 */
@Immutable
data class FreshColors(
    /**
     * 次级说明文字灰：H 取主色、S/L 取默认灰，随主题色切换
     * （默认蓝为浅 #ABAFB4 / 深 #7E858D）。
     */
    val secondaryText: Color,
    /**
     * 说明行标题灰（SettingsCard 纯文字行）：比 [secondaryText] 更实——弱化层级但保持标题可读。
     * 随主题色（H 取主色，S/L 取默认灰；默认蓝为浅 #60656C / 深 #C3C7CA）。
     */
    val secondaryGrey: Color,
    /**
     * primary/error 染色玻璃上的前景色（图标/文字）：浅 #FFFFFF / 深 #E4E7EA。
     * 玻璃染色后底材偏暗，深色下不能再沿用 [MaterialTheme.colorScheme.onPrimary]
     * 的深蓝图文；白色玻璃仍用各自的 onSurface/primary 内容色。
     */
    val onPrimaryGlass: Color,
    /**
     * 选中方格的不透明 primaryContainer 替身：半透明底色在按压反馈提亮/压暗时会透出
     * 下层色导致闪烁，方格选中底改用本实色。随 [FreshTheme] 的主题色取值
     * （见 [ThemeAccent]）；默认蓝为浅 #E2EDFB / 深 #394C67。
     */
    val primaryContainerSolid: Color,
    /**
     * 卡面细弱元素（卡片内分隔线、点状轨道、滑杆未填充轨道、开关未选中轨道、
     * 日历待办小点、选择方格禁用底）：浅 = outline 同值，深 = 卡面上可见的中灰。
     * 随主题色（H 取主色，S/L 取默认值；默认蓝为 #DCE2E7 / #4D5157）。
     */
    val onSurfaceCard: Color,
    /**
     * 顶栏等 Haze 磨砂的叠加基础色（浅色 = 白提亮、深色 = 深底色压暗）。
     * 调用处按强度 copy(alpha)——各磨砂位强度不同（0.30f / 0.6f），基础色只有一个来源。
     */
    val hazeTint: Color,
    /**
     * 玻璃材质染纱（含 alpha）：浅 = 白 50% 奶白，深 = 纯黑 50% 压暗。
     * （自绘边光强度常量在 HazeGlass 内，恒取浅色档。）
     */
    val glassTint: Color,
    /**
     * 玻璃 specular 强度载体：Haze 的 specular 固定白，只取本色的 alpha 作强度。
     * 浅 = 48%（与内建浅色预设同值），深 = onSurface 20%。
     */
    val glassSpecular: Color,
    /**
     * 玻璃 ambient 响应强度载体：浅 = 15%（与内建浅色预设同值），深 = onSurface 20%。
     */
    val glassAmbient: Color,
    /**
     * 置灰规范色（需求 7）：本周不上的课等「刻意弱化」场景。
     * 浅色 = 卡片底 #CBCBCB；深色卡底上取更暗的灰，保持同等弱化的视觉强度。
     */
    val negative: Color,
    /**
     * 学期起止日标记绿字（课程表日期带与星期行的开学日标记），不分深浅系有意：
     * 浅深都取 #22B14C；结束日红字走 `MaterialTheme.colorScheme.error`。
     */
    val correct: Color,
    /**
     * 开关（FreshSwitch）不可点击时的置灰轨道色：浅 #EEEEEE / 深 #1F1F1F，
     * 不论 checked 与否——与 [negative] 的「弱化」语义分开，专表禁用。
     */
    val switchDisabled: Color,
    /**
     * 底部弹出选择卡（BottomSelectSheet）卡底色：浅色 = 白卡浮于浅灰页面；
     * 深色与页面背景同值（最深一档），不再像 surface 那样比页面亮一档。
     */
    val bottomSheetColor: Color,
    /**
     * 紧急程度旗标三色（UrgentFlagCard）：橙 = 很急、黄 = 急、绿 = 不急；
     * 红 = colorScheme.error、灰 = [secondaryText]，不在此列。深浅各一套。
     */
    val urgentOrange: Color,
    val urgentYellow: Color,
    val urgentGreen: Color,
    /**
     * 存储用量三段色（数据管理页的用量条与图例专用）：应用大小 = 固定品牌蓝、
     * 用户数据 = 黄、缓存 = 绿。深浅各一套；不参与主题色切换，避免绿色系主题
     * 与缓存绿撞色；也不用于任何业务强调或旗标。
     */
    val storageApp: Color,
    val storageUser: Color,
    val storageCache: Color,
    /**
     * AI 思考光场四组配色（AiThinkingAurora 专用）：顺序固定为蓝绿（现有）/ 蓝紫 /
     * 红粉 / 橙黄，思考/回答期间整片交叉轮换（冷色相邻、暖色相邻，减少整片换色时
     * 的灰调过渡）；浅色为柔和光斑，深色为同色相压暗的深极光。全 app 唯一的多色
     * 装饰性渐变，只允许
     * 供 AI 思考光场（宿主业务层）消费，不得挪作其它背景或强调色。
     */
    val aiAuroraPalettes: List<AiAuroraPalette>,
)

private val LightFreshColors = FreshColors(
    secondaryText = SecondaryText,
    secondaryGrey = SecondaryGrey,
    onPrimaryGlass = OnPrimaryGlass,
    primaryContainerSolid = PrimaryContainerSolid,
    onSurfaceCard = OnSurfaceCard,
    hazeTint = HazeTint,
    glassTint = GlassTint,
    glassSpecular = GlassSpecular,
    glassAmbient = GlassAmbient,
    negative = Negative,
    correct = Correct,
    switchDisabled = SwitchDisabled,
    bottomSheetColor = BottomSheetColor,
    urgentOrange = UrgentOrange,
    urgentYellow = UrgentYellow,
    urgentGreen = UrgentGreen,
    storageApp = StorageApp,
    storageUser = StorageUser,
    storageCache = StorageCache,
    aiAuroraPalettes = listOf(
        AiAuroraPaletteBlueGreen,
        AiAuroraPaletteViolet,
        AiAuroraPaletteRose,
        AiAuroraPaletteAmber,
    ),
)

private val DarkFreshColors = FreshColors(
    secondaryText = DarkSecondaryText,
    secondaryGrey = DarkSecondaryGrey,
    onPrimaryGlass = DarkOnPrimaryGlass,
    primaryContainerSolid = DarkPrimaryContainerSolid,
    onSurfaceCard = DarkOnSurfaceCard,
    hazeTint = DarkHazeTint,
    glassTint = DarkGlassTint,
    glassSpecular = DarkGlassSpecular,
    glassAmbient = DarkGlassAmbient,
    negative = DarkNegative,
    correct = Correct,
    switchDisabled = DarkSwitchDisabled,
    bottomSheetColor = DarkBottomSheetColor,
    urgentOrange = DarkUrgentOrange,
    urgentYellow = DarkUrgentYellow,
    urgentGreen = DarkUrgentGreen,
    storageApp = DarkStorageApp,
    storageUser = DarkStorageUser,
    storageCache = DarkStorageCache,
    aiAuroraPalettes = listOf(
        DarkAiAuroraPaletteBlueGreen,
        DarkAiAuroraPaletteViolet,
        DarkAiAuroraPaletteRose,
        DarkAiAuroraPaletteAmber,
    ),
)

private val LocalFreshColors = staticCompositionLocalOf { LightFreshColors }

/** 默认 = 浅色一组（与 [FreshColors] 同一约定），未包 [FreshTheme] 时预览不崩 */
private val LocalFreshTextStyles = staticCompositionLocalOf {
    freshTextStyles(LightColorScheme, LightFreshColors)
}

private val LocalFreshDarkTheme = staticCompositionLocalOf { false }

private val LocalAccentSpec = staticCompositionLocalOf { DefaultAccentSpec }

/** 当前主题色（预设或自定义）：设置页顶栏冻结键等色彩相关缓存的失效依据（同 [isDarkTheme]） */
val MaterialTheme.accentSpec: AccentSpec
    @Composable get() = LocalAccentSpec.current

/** 主题自定义色访问入口，用法：`MaterialTheme.freshColors.secondaryText` */
val MaterialTheme.freshColors: FreshColors
    @Composable get() = LocalFreshColors.current

/** 角色化文字样式访问入口，用法：`MaterialTheme.freshTextStyles.fieldLabel`（定义见 Type.kt） */
val MaterialTheme.freshTextStyles: FreshTextStyles
    @Composable get() = LocalFreshTextStyles.current

/**
 * 当前是否深色主题：跟随 [FreshTheme] 的入参（含设置页的手动覆盖），
 * 而非系统设置。colorScheme 槽位之外的颜色（置灰规范色、Haze tint 等）按它选深浅取值。
 */
val MaterialTheme.isDarkTheme: Boolean
    @Composable get() = LocalFreshDarkTheme.current

/**
 * 按深浅 + 主题色装配 colorScheme。
 *
 * 从 [FreshTheme] 抽出：桌面小组件（Glance）在组合之外也要拿到同一套色，
 * 不允许在 widget 侧另抄一份色值（见 `widget/WidgetTheme.kt`）。
 */
fun buildFreshColorScheme(darkTheme: Boolean, accent: AccentSpec): ColorScheme {
    val base = if (darkTheme) DarkColorScheme else LightColorScheme
    val primary = accent.primary(darkTheme)
    return base.copy(
        primary = primary,
        onPrimary = accent.onPrimary(darkTheme),
        primaryContainer = primary.copy(
            alpha = if (darkTheme) PrimaryContainerAlphaDark else PrimaryContainerAlphaLight,
        ),
        inversePrimary = primary.copy(
            alpha = if (darkTheme) InversePrimaryAlphaDark else InversePrimaryAlphaLight,
        ),
        background = accent.background(darkTheme),
        surface = accent.surface(darkTheme),
        outline = accent.outline(darkTheme),
        scrim = accent.scrim(darkTheme),
    )
}

/** 按深浅 + 主题色装配 [FreshColors]；与 [buildFreshColorScheme] 同源。 */
fun buildFreshColors(darkTheme: Boolean, accent: AccentSpec): FreshColors =
    (if (darkTheme) DarkFreshColors else LightFreshColors).copy(
        secondaryText = accent.secondaryText(darkTheme),
        secondaryGrey = accent.secondaryGrey(darkTheme),
        onSurfaceCard = accent.onSurfaceCard(darkTheme),
        primaryContainerSolid = accent.containerSolid(darkTheme),
    )

/**
 * FreshUI 主题入口：按 [darkTheme] 与 [accent] 装配 Material 3 [ColorScheme]、
 * [FreshColors] 与角色化文字样式（见 [freshTextStyles]），并在根部统一关闭 M3 涟漪
 * （按压反馈交给 motion）与提供稳定系统栏让位（见 [ProvideStableWindowInsets]）。
 *
 * 支持页面级嵌套：内层覆盖当前主题色 / 深浅，并延续外层已提供的稳定系统栏高度。
 *
 * @param darkTheme 最终深浅模式（含设置页手动覆盖后的值，默认跟随系统）
 * @param accent 主题色（九档预设或自定义种子），默认蓝 [DefaultAccentSpec]
 * @param content 主题作用域内的内容
 */
@Composable
fun FreshTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: AccentSpec = DefaultAccentSpec,
    content: @Composable () -> Unit,
) {
    // 主题色改 primary 家族、页面背景、深色 surface、分割线、遮罩与次级文字/灰；ColorScheme 无 equals，
    // 必须 remember 住实例，否则每次重组都会重建派生色并连带重建 textStyles
    val colorScheme = remember(accent, darkTheme) { buildFreshColorScheme(darkTheme, accent) }
    val freshColors = remember(accent, darkTheme) { buildFreshColors(darkTheme, accent) }
    // 角色化文字样式由主题色派生：深浅/主题色切换时重建，同一主题下实例稳定（static local 不额外失效）
    val textStyles = remember(colorScheme, freshColors) {
        freshTextStyles(colorScheme, freshColors)
    }
    CompositionLocalProvider(
        LocalFreshColors provides freshColors,
        LocalFreshTextStyles provides textStyles,
        LocalFreshDarkTheme provides darkTheme,
        LocalAccentSpec provides accent,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
        ) {
            // 涟漪整体退场：点击反馈统一由 ui.motion 的按压反馈（放大 + 提亮）接管。
            // 两路涟漪各走一个开关——裸 clickable 读 LocalIndication；M3 按钮内部是
            // 硬编码 ripple()、只看 LocalRippleConfiguration（提供 null 即彻底不画，
            // 官方注释明示）。两者都必须嵌在 MaterialTheme 之内，才盖得住它提供的默认值。
            // 已知取舍：M3 DatePicker/TimePicker 内部格子同属硬编码 ripple，会一并失去
            // 涟漪，靠选中态变色反馈；如需恢复可在这些弹层外局部提供回原配置。
            CompositionLocalProvider(
                LocalIndication provides NoOpIndication,
                LocalRippleConfiguration provides null,
            ) {
                // 全 app 的稳定系统栏让位（见 StableWindowInsets.kt）：顶栏 / 浮层 / 列表
                // 留白 / 底部导航统一从这里取，不再各自跟随系统 insets 的瞬时变化
                ProvideStableWindowInsets { content() }
            }
        }
    }
}
