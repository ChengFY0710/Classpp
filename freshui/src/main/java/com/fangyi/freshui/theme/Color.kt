package com.fangyi.freshui.theme

import androidx.compose.ui.graphics.Color

// 品牌：蓝 #0077FF（Primary 即其微调版，见下行）/ 黑 #000000 / 白 #FFFFFF / 背景浅灰 #F2F4F6（浅色专用）
// Primary 微调为 #006FEF，使白字对比度达到 4.65:1（WCAG AA）
// 主题色九档色板见 ThemeAccent.kt；默认蓝档即复用本文件的 Primary 家族
internal val Primary = Color(0xFF006FEF)
internal val OnPrimary = Color(0xFFFFFFFF)
// primary/error 染色玻璃上的前景色（装配见 Theme.kt 的 FreshColors.onPrimaryGlass）
internal val OnPrimaryGlass = Color(0xFFFFFFFF)
internal val PrimaryContainer = Color(0x1F006FEF)
internal val OnPrimaryContainer = Color(0x1A000000)

/**
 * 选中方格的 primaryContainer 不透明版：半透明底在按压反馈提亮/压暗时会透出下层色、
 * 产生色相跳变闪烁，方格式的选中底改用它。浅色 = 蓝 12% 叠白后的实色。
 * 默认蓝档由 ThemeAccent.Blue 复用；其余主题色的实色在 ThemeAccent.kt 逐档手调。
 */
internal val PrimaryContainerSolid = Color(0xFFE2EDFB)
internal val DarkPrimaryContainerSolid = Color(0xFF394C67)

// 默认蓝档页面底；其余主题色由 ThemeAccent.background() 按 HSL 派生（H 取主色，S/L 同本值）
internal val Background = Color(0xFFF2F4F6)

// 浅色卡片面恒为白色，不随主题色
internal val Surface = Color(0xFFFFFFFF)
internal val OnSurface = Color(0xFF000000)
internal val OnSurfaceVariant = Color(0xFF444746)

//BottomSelectSheet专属背景色，用于掩盖Haze 的 effect 图层内容被多缩了一次，左侧的亮边问题。
internal val BottomSheetColor = Color(0xFFFFFFFF)

// M3 对话框（AlertDialog/DatePickerDialog）的默认"高一级表面"底色，不可省
internal val SurfaceContainerHigh = Color(0xFFEAEDF1)

// 默认蓝档分割线；其余主题色由 ThemeAccent.outline() 按 HSL 派生（H 取主色，S/L 同本值）
internal val Outline = Color(0xFFDCE2E7)

// 默认蓝档卡面细弱元素（卡片内分隔线、点状轨道，浅色与 outline 同值）；其余主题色由
// ThemeAccent.onSurfaceCard() 按 HSL 派生（H 取主色，S/L 同本值）
internal val OnSurfaceCard = Color(0xFFDCE2E7)

internal val InversePrimary = Color(0x4D006FEF)

internal val Error = Color(0xFFF44336)
// 与 Error 成对的前景色：装配到 colorScheme.onError
internal val OnError = Color(0xFFFFFFFF)
internal val ErrorContainer = Color(0xFFF9DEDC)
internal val OnErrorContainer = Color(0xFF410E0B)

// 默认蓝档压暗遮罩（alpha 固定 20%）；其余主题色在 ThemeAccent.kt
internal val Scrim = Color(0x332A333C)

/**
 * 学期开始日标记绿字（CourseGrid / ScheduleHeader），不分深浅系有意。
 * 与 urgentGreen（不急旗标/已完成分组）、标签草绿 #66BB6A 语义不同，勿混用。
 */
internal val Correct = Color(0xFF22B14C)

// 开关（FreshSwitch）不可点击时的置灰轨道色，无论 checked 取该值
internal val SwitchDisabled = Color(0xFFEEEEEE)

// ===== 紧急程度旗标（UrgentFlagCard）：红用 Error、灰用 freshColors.secondaryText，橙/黄/绿在此 =====
// 对齐设计稿马卡龙外一档的高饱和取色；深色按 DarkPrimary 的提亮惯例整体浅一档，保深卡对比
internal val UrgentOrange = Color(0xFFF2921B)
internal val UrgentYellow = Color(0xFFF2C11C)
internal val UrgentGreen = Color(0xFF3BC222)

// ===== 存储用量三段（数据管理页用量条与图例专用）=====
// 蓝 = 应用大小（固定品牌蓝，不随主题色切换，避免绿色系主题与缓存绿撞色）；
// 黄/绿对齐设计稿的用户数据/缓存两段。只允许 DataManagementScreen 的用量条与图例消费。
internal val StorageApp = Color(0xFF006FEF)
internal val StorageUser = Color(0xFFF2B93E)
internal val StorageCache = Color(0xFF4CC38A)

// ===== AI 思考光场（AiThinkingAurora 专用，全 app 唯一多色装饰性渐变）=====
// 四组配色按「蓝绿 → 蓝紫 → 红粉 → 橙黄」轮换（冷色相邻、暖色相邻），每组四色
// 对应四颗光斑；浅色取设计稿实测的柔和色，不取高饱和原色——光场由多个光斑叠加
// 后再经白玻璃提亮。只由 AiThinkingAurora 经 freshColors.aiAuroraPalettes 消费，
// 不得挪作其它背景或强调色。
//
// 一组四色按光斑从左到右（或从下到上）的顺序取色；只在 AiThinkingAurora 内部按
// 索引插值，不参与业务语义。
class AiAuroraPalette(
    val leading: Color,
    val midLeft: Color,
    val midRight: Color,
    val trailing: Color,
) {
    operator fun get(index: Int): Color = when (index) {
        0 -> leading
        1 -> midLeft
        2 -> midRight
        else -> trailing
    }
}

internal val AiAuroraPaletteBlueGreen = AiAuroraPalette(
    leading = Color(0xFF5AA6FF), // 蓝
    midLeft = Color(0xFF5BD8F5), // 青
    midRight = Color(0xFF5FE4CC), // 青绿
    trailing = Color(0xFF9DEFD6), // 浅水绿
)
internal val AiAuroraPaletteRose = AiAuroraPalette(
    leading = Color(0xFFFFA6C0), // 玫瑰
    midLeft = Color(0xFFFFB7C9), // 粉
    midRight = Color(0xFFFFC6BD), // 珊瑚
    trailing = Color(0xFFFFD6B8), // 蜜桃
)
internal val AiAuroraPaletteAmber = AiAuroraPalette(
    leading = Color(0xFFFFB866), // 琥珀
    midLeft = Color(0xFFFFC984), // 杏
    midRight = Color(0xFFFFD9A0), // 奶油
    trailing = Color(0xFFFFE6A8), // 浅金
)
internal val AiAuroraPaletteViolet = AiAuroraPalette(
    leading = Color(0xFF93A6FF), // 长春花蓝
    midLeft = Color(0xFFAC9BFF), // 紫罗兰
    midRight = Color(0xFFC6B2FF), // 薰衣草
    trailing = Color(0xFFDAC8FF), // 淡丁香
)

// ===== FreshColors 扩展色的深浅取值（装配见 Theme.kt，语义注释也在装配处）=====

/** 默认蓝档次级说明文字灰；其余主题色由 ThemeAccent.secondaryText() 按 HSL 派生（H 取主色，S/L 同本值） */
internal val SecondaryText = Color(0xFFABAFB4)
internal val DarkSecondaryText = Color(0xFF7E858D)

/** 默认蓝档 SettingsCard 纯文字行标题灰；其余主题色由 ThemeAccent.secondaryGrey() 按 HSL 派生（H 取主色，S/L 同本值）；比 secondaryText 更实 */
internal val SecondaryGrey = Color(0xFF60656C)
internal val DarkSecondaryGrey = Color(0xFFC3C7CA)

/** 「刻意弱化」置灰：浅色取卡片底；深色卡底上取更暗的灰，保持同等弱化视觉强度 */
internal val Negative = Color(0xFFCBCBCB)
internal val DarkNegative = Color(0xFF666666)

/** Haze 磨砂叠加基础色：浅色白提亮、深色黑压暗，调用处按强度 copy(alpha) */
internal val HazeTint = Color.White
internal val DarkHazeTint = Color.Black

/** 玻璃材质染纱（含 alpha）：浅色白 50% 奶白，深色纯黑 50% 压暗 */
internal val GlassTint = Color(0x80FFFFFF)
internal val DarkGlassTint = Color(0x80000000)

/** 玻璃 specular 强度载体：浅白 48%（regularLight 同值）/ 深 onSurface 20% */
internal val GlassSpecular = Color(0x7AFFFFFF)
internal val DarkGlassSpecular = Color(0x33E4E7EA)

/** 玻璃 ambient 强度载体：浅白 15%（regularLight 同值）/ 深 onSurface 20% */
internal val GlassAmbient = Color(0x26FFFFFF)
internal val DarkGlassAmbient = Color(0x33E4E7EA)

// ===== 深色模式 =====
// 与浅色同构的冷灰阶梯：Background 最深、Surface（卡片）亮一档、容器再亮——
// 对应浅色「页面灰底 → 白卡」的层级关系反转。Primary 提亮为 #479CFF，
// 保证深底上文字/图标对比达标。
internal val DarkPrimary = Color(0xFF479CFF)
internal val DarkOnPrimary = Color(0xFF003062)
// primary/error 染色玻璃上的前景色（装配见 Theme.kt 的 FreshColors.onPrimaryGlass）
internal val DarkOnPrimaryGlass = Color(0xFFE4E7EA)
internal val DarkPrimaryContainer = Color(0x45479CFF)
internal val DarkOnPrimaryContainer = Color(0x339AA2AC)

// 默认蓝档深色页面底；其余主题色由 ThemeAccent.background() 按 HSL 派生（H 取主色，S/L 同本值）
internal val DarkBackground = Color(0xFF0F1114)

// 默认蓝档深色卡片面；其余主题色由 ThemeAccent.surface() 按 HSL 派生（H 取主色，S/L 同本值）
internal val DarkSurface = Color(0xFF292D32)
internal val DarkOnSurface = Color(0xFFE4E7EA)
internal val DarkOnSurfaceVariant = Color(0xFF9BA2AB)

internal val DarkBottomSheetColor = Color(0xFF0B0C0F)

internal val DarkSurfaceContainerHigh = Color(0xFF1E2227)

// 默认蓝档深色分割线；其余主题色由 ThemeAccent.outline() 按 HSL 派生（H 取主色，S/L 同本值）
internal val DarkOutline = Color(0xFF2A2F36)

// 默认蓝档深色卡面细弱元素；其余主题色由 ThemeAccent.onSurfaceCard() 按 HSL 派生（H 取主色，S/L 同本值）
internal val DarkOnSurfaceCard = Color(0xFF4D5157)

internal val DarkInversePrimary = Color(0x99479CFF)

internal val DarkError = Color(0xFFFF5449)
// 与 Error 成对的前景色：装配到 colorScheme.onError
internal val DarkOnError = Color(0xFF7A0700)
internal val DarkErrorContainer = Color(0xFF4A1C18)
internal val DarkOnErrorContainer = Color(0xFFFFD9D4)

internal val DarkUrgentOrange = Color(0xFFF6A94C)
internal val DarkUrgentYellow = Color(0xFFF6CE52)
internal val DarkUrgentGreen = Color(0xFF67D257)

// 存储用量三段：深色下与紧急旗标同档提亮，保证深卡上的分段仍可区分（应用段固定品牌蓝，不随主题色）
internal val DarkStorageApp = Color(0xFF479CFF)
internal val DarkStorageUser = Color(0xFFF6CE52)
internal val DarkStorageCache = Color(0xFF67D257)

// 深色光场 = 同色相压暗（明度 35–45%），在深底上呈现低亮度极光，不采用浅色值直接发光
internal val DarkAiAuroraPaletteBlueGreen = AiAuroraPalette(
    leading = Color(0xFF2E6FB8),
    midLeft = Color(0xFF2A7E8C),
    midRight = Color(0xFF2C7A6B),
    trailing = Color(0xFF498F78),
)
internal val DarkAiAuroraPaletteRose = AiAuroraPalette(
    leading = Color(0xFFA34862),
    midLeft = Color(0xFF994F63),
    midRight = Color(0xFF95604F),
    trailing = Color(0xFF8A6B49),
)
internal val DarkAiAuroraPaletteAmber = AiAuroraPalette(
    leading = Color(0xFFA26629),
    midLeft = Color(0xFF9C7134),
    midRight = Color(0xFF8F7B38),
    trailing = Color(0xFF7F7D3A),
)
internal val DarkAiAuroraPaletteViolet = AiAuroraPalette(
    leading = Color(0xFF3D55A8),
    midLeft = Color(0xFF544D9C),
    midRight = Color(0xFF665B9A),
    trailing = Color(0xFF5E5890),
)

// 默认蓝档深色压暗遮罩（alpha 固定 75%）；其余主题色在 ThemeAccent.kt
internal val DarkScrim = Color(0xBF000000)

// 开关（FreshSwitch）不可点击时的置灰轨道色，无论 checked 取该值
internal val DarkSwitchDisabled = Color(0xFF1F1F1F)
