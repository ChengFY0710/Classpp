package com.fangyi.classpp.ui.schedule

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.round
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.COURSE_COLOR_PALETTE
import com.fangyi.classpp.data.model.CourseColor as DataCourseColor
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.darkened
import com.fangyi.freshui.theme.isDarkTheme
import com.kyant.shapes.RoundedRectangle
import kotlin.math.roundToInt

private val BarWidth = 3.dp

/**
 * 磨砂卡半透明卡底浓度（原卡色 × 0.60）：浅色页保留半透明卡底（深色页不叠卡底、
 * 纯亮度压暗）；位图/位置未就绪（低版本 / 烘焙首帧）时作为兜底卡底
 */
private const val CardFrostBaseAlpha = 0.60f

/**
 * 磨砂卡面亮度档（替代原 18% 白/黑纱）：在背景亮度上再乘一档
 * （浅色页提亮 +45%、深色页压暗 −45%），纯亮度缩放卡片档位图、保留照片色彩对比
 */
internal const val CardFrostBrightnessDelta = 0.45f

/** 背景图在场时「简约高级」教师/地点的墨色浓度：浅色 36%（轻墨，观感与 secondaryText 同档） */
private const val CardFrostSecondaryInkAlphaLight = 0.36f

/**
 * 背景图在场时「简约高级」教师/地点的墨色浓度：深色 75%（近白墨，固定灰阶在深色磨砂卡上过暗）。
 * 周数选择弹窗的普通周数字复用同款近白墨（`ScheduleHeader` 的 `WeekCell`）。
 */
internal const val CardFrostSecondaryInkAlphaDark = 0.75f

/** 「明快清新」磨砂卡的课程色纱浓度：纱色换成课程色，取 15% 轻纱，照片透出更多 */
private const val CardFrostCourseTintAlpha = 0.15f

/** 「明快清新」磨砂卡在深色页上的教师/地点透明度：标题取浅色板课程色原色，次级同色弱一档 */
private const val CardFrostFreshMetaAlpha = 0.7f

/**
 * 磨砂底绘制：把预模糊卡片档纹理中「卡片覆盖的那块子区域」贴进卡形裁剪区——
 * 纹理像素按「卡片窗口位置 − 背景层窗口位置」映射，换算到卡片本地坐标后只采样
 * 卡片大小的一小块（不再整屏贴图靠裁剪丢弃），采样量从整屏降到卡片级。贴图套共享的
 * 亮度滤镜实例（[ScheduleCardFrost.frostBrightnessFilter]，亮度不变时零分配）：
 * 背景亮度档 × 卡面亮度档的纯亮度缩放；明快清新之后再叠课程色纱（[tint] 非空时）。
 * 纹理不可用 / 位置未就绪（低版本、烘焙首帧）时只画 [fallbackSurface] 兜底卡底。
 * 位置来自两处 onGloballyPositioned 的窗口坐标差——滚动、翻周、
 * 编辑转场等布局位移会随放置回调逐帧刷新；跨周跳转的纯图层位移（不触发布局）期间
 * 存在最多一帧滞后，转场时长内可忽略。翻周转场中相邻周卡片瞬时移出屏幕纹理范围，
 * 越界部分裁掉（与整屏贴图按卡片裁剪的口径一致）。
 */
private fun Modifier.frostBackdrop(
    frost: ScheduleCardFrost,
    selfPosition: State<IntOffset?>,
    fallbackSurface: Color,
    tint: Color? = null,
): Modifier = drawBehind {
    val bitmaps = frost.blurred.value
    val background = frost.backgroundPosition.value
    val self = selfPosition.value
    val screen = bitmaps?.screenSize
    if (bitmaps == null || background == null || self == null ||
        screen == null || screen.width <= 0 || screen.height <= 0
    ) {
        drawRect(fallbackSurface)
        return@drawBehind
    }
    val bitmap = bitmaps.card
    val scaleX = bitmap.width.toFloat() / screen.width
    val scaleY = bitmap.height.toFloat() / screen.height
    val srcX = ((self.x - background.x) * scaleX).roundToInt()
    val srcY = ((self.y - background.y) * scaleY).roundToInt()
    val srcWidth = (size.width * scaleX).roundToInt().coerceAtLeast(1)
    val srcHeight = (size.height * scaleY).roundToInt().coerceAtLeast(1)
    // 与纹理边界求交：越界部分不画（dst 同步内缩），而不是钳边采样
    val left = srcX.coerceAtLeast(0)
    val top = srcY.coerceAtLeast(0)
    val right = (srcX + srcWidth).coerceAtMost(bitmap.width)
    val bottom = (srcY + srcHeight).coerceAtMost(bitmap.height)
    if (right > left && bottom > top) {
        val fullyInside = left == srcX && top == srcY &&
            right - left == srcWidth && bottom - top == srcHeight
        // 常规（完全覆盖）：dst 直接用卡片像素尺寸，避免取整后边缘 1px 接缝
        val dstOffset = if (fullyInside) {
            IntOffset.Zero
        } else {
            IntOffset(
                ((left - srcX) / scaleX).roundToInt(),
                ((top - srcY) / scaleY).roundToInt(),
            )
        }
        val dstSize = if (fullyInside) {
            IntSize(size.width.roundToInt(), size.height.roundToInt())
        } else {
            IntSize(
                ((right - left) / scaleX).roundToInt().coerceAtLeast(1),
                ((bottom - top) / scaleY).roundToInt().coerceAtLeast(1),
            )
        }
        drawImage(
            image = bitmap,
            srcOffset = IntOffset(left, top),
            srcSize = IntSize(right - left, bottom - top),
            dstOffset = dstOffset,
            dstSize = dstSize,
            colorFilter = frost.frostBrightnessFilter.value,
        )
    }
    if (tint != null) drawRect(tint)
}

/** 「明快清新」卡底混色比例：课程色 15% 预混到页面底色，预混结果为不透明色（网格线不透出） */
internal const val ScheduleCardTintAlpha = 0.15f

/** 「明快清新」课程名的压暗系数：反板课程色再同比压暗一档（两种主题同系数） */
internal const val ScheduleCardTitleDim = 0.85f

/** 内容区内边距：行预算的固定开销与实测文本宽度都由这里推导，改 padding 不必再同步改预算 */
private val CardPaddingStart = 4.dp
private val CardPaddingEnd = 2.dp
private val CardPaddingVertical = 3.dp

/** 行预算的安全余量：吸收 dp→px 取整与课程名/教师之间的 1dp 间距 */
private val CardBudgetSafety = 1.dp

/** 卡内文本行之间的间距：课程名↔教师、教师↔地点（教师行显示时计入内容高度） */
private val CardLineGap = 1.dp

/**
 * 可见行（起止时间、教师按需）对应的内容高度：与行预算的固定开销同源——
 * 上下内边距 3dp × 2 + 1dp 间距/安全余量 + 教师行存在时的 1dp 教师↔地点间距，
 * 加上各可见文本行的 lineHeight × fontScale。
 * 起止时间行取未缩放的 [FreshTextTokens.courseCardMeta]；课程名与地点/教师行取
 * [textScale] 缩放后的行高（课程名 12sp、地点/教师 11sp 同倍率缩放，见
 * [FreshTextTokens.compactCardTitleScaled] / [FreshTextTokens.courseCardLocationScaled]）。
 * 默认字号下：完整 88dp（显示教师）/ 71dp（关闭教师），去掉结束时间 72/55，
 * 只剩课程名/教师/地点 56/39。可选课程备注不参与此高度（只在剩余预算里显示，
 * 不影响起止时间收起阈值、最小行高与卡片高度区间）。
 */
internal fun cardContentHeightDp(
    fontScale: Float,
    showTeacher: Boolean,
    showStartTime: Boolean,
    showEndTime: Boolean,
    textScale: Float = 1f,
): Float {
    val meta = FreshTextTokens.courseCardMeta.lineHeight.value
    val title = FreshTextTokens.compactCardTitleScaled(textScale).lineHeight.value
    val secondary = FreshTextTokens.courseCardLocationScaled(textScale).lineHeight.value
    val lines = (if (showStartTime) meta else 0f) + title + secondary +
        (if (showTeacher) secondary else 0f) + (if (showEndTime) meta else 0f)
    // 课程名↔教师的 1dp 已计入安全余量；教师行显示时再多教师↔地点的 1dp
    val teacherLocationGap = if (showTeacher) CardLineGap.value else 0f
    return (CardPaddingVertical * 2 + CardBudgetSafety).value + teacherLocationGap +
        lines * fontScale
}

/** 卡内起止时间的收起结果：结束时间先收、开始时间后收 */
internal data class CardRowVisibility(val showStartTime: Boolean, val showEndTime: Boolean)

/**
 * 按卡片可用高度决定起止时间是否可见：完整内容放不下先收结束时间，
 * 连去掉结束时间的内容都放不下再收开始时间。结束时间可见时开始时间必然可见。
 */
internal fun resolveCardVisibility(
    cardHeightDp: Float,
    fullContentDp: Float,
    withoutEndContentDp: Float,
): CardRowVisibility = CardRowVisibility(
    showStartTime = cardHeightDp >= withoutEndContentDp,
    showEndTime = cardHeightDp >= fullContentDp,
)

/** [DataCourseColor] 到卡片竖条/时间文字颜色的浅色映射（浅色主题用，清透柔和浅色板；深色见 [barColorDark]）。
 *  「明快清新」下同一色板还用于卡底混色与次级文字。分支顺序与枚举声明一致（色板 17 色，Mint 仅兼容旧数据） */
private val DataCourseColor.barColorLight: Color
    get() = when (this) {
        DataCourseColor.Pink -> Color(0xFFF5A6C1)
        DataCourseColor.Lilac -> Color(0xFFE8A9F3)
        DataCourseColor.Purple -> Color(0xFFC6AFF9)
        DataCourseColor.Blue -> Color(0xFFA2BCF6)
        DataCourseColor.SkyBlue -> Color(0xFF8DC7F3)
        DataCourseColor.SteelBlue -> Color(0xFF9ABDE6)
        DataCourseColor.IceBlue -> Color(0xFF83D4EF)
        DataCourseColor.Aqua -> Color(0xFF6CDFDF)
        DataCourseColor.Teal -> Color(0xFF69D2C5)
        DataCourseColor.Green -> Color(0xFF72D880)
        DataCourseColor.BrightGreen -> Color(0xFF6EDD5D)
        DataCourseColor.Mint -> Color(0xFF6EDD5D)
        DataCourseColor.Greentwo -> Color(0xFF9CE04F)
        DataCourseColor.Olive -> Color(0xFFBBD55E)
        DataCourseColor.Lemon -> Color(0xFFE2D51C)
        DataCourseColor.Yellow -> Color(0xFFEEC453)
        DataCourseColor.Orange -> Color(0xFFF5AF87)
        DataCourseColor.Coral -> Color(0xFFF6A49E)
    }

/**
 * [DataCourseColor] 的深色映射（DarkSurface 深卡底）：与浅色板同色相族的手工配对色，
 * 饱和度较旧版略提但保持柔和；卡上时间文字对比约 3.9–5.9（深底 #292D32），
 * 明快清新浅色卡的反板压暗标题（深板 ×0.85）在 15% 浅卡底上对比 ≥ 3.0，
 * 深色卡标题（浅板压暗 0.85）对比约 4.1–5.0。经 [barColor] 取用。
 */
private val DataCourseColor.barColorDark: Color
    get() = when (this) {
        DataCourseColor.Pink -> Color(0xFFD86C91)
        DataCourseColor.Lilac -> Color(0xFFC16FD1)
        DataCourseColor.Purple -> Color(0xFF9676E0)
        DataCourseColor.Blue -> Color(0xFF6A8BD9)
        DataCourseColor.SkyBlue -> Color(0xFF5B9AC9)
        DataCourseColor.SteelBlue -> Color(0xFF6B96C6)
        DataCourseColor.IceBlue -> Color(0xFF4EA6C3)
        DataCourseColor.Aqua -> Color(0xFF44ABAB)
        DataCourseColor.Teal -> Color(0xFF47ACA1)
        DataCourseColor.Green -> Color(0xFF49B257)
        DataCourseColor.BrightGreen -> Color(0xFF4DB13E)
        DataCourseColor.Mint -> Color(0xFF4DB13E)
        DataCourseColor.Greentwo -> Color(0xFF75A939)
        DataCourseColor.Olive -> Color(0xFF8EA443)
        DataCourseColor.Lemon -> Color(0xFFB5AC29)
        DataCourseColor.Yellow -> Color(0xFFBC9734)
        DataCourseColor.Orange -> Color(0xFFCC865D)
        DataCourseColor.Coral -> Color(0xFFD5736C)
    }

/**
 * 自定义课程色浅色档：H 取种子色相，S = 种子饱和度 × 0.9（上限 82%），
 * L 取种子明度并收口到 46%..82%——尽量保留种子本身的浓淡与明暗，
 * 不把所有种子色压成同一档浅粉彩（近灰种子仍保持低饱和）
 */
private const val CustomBarSaturationScale = 0.9f
private const val CustomBarSaturationMax = 0.82f
private const val CustomBarLightnessMin = 0.46f
private const val CustomBarLightnessMax = 0.82f

/** 自定义课程色深色档系数：明度、饱和度同比降至自定义浅色档的 75%，明度保底 0.44 */
private const val CustomBarDarkFactor = 0.75f
private const val CustomBarDarkMinLightness = 0.44f

/**
 * 自定义种子色 → 浅/深两档课程色：
 * - 浅色档：H 取种子色相，S = 种子饱和度 × [CustomBarSaturationScale]（上限
 *   [CustomBarSaturationMax]），L 取种子明度收口到 [CustomBarLightnessMin]..[CustomBarLightnessMax]；
 * - 深色档：自定义浅色档明度、饱和度同比降至 [CustomBarDarkFactor]
 *   （明度保底 [CustomBarDarkMinLightness]，色相不变）。
 */
internal fun customCourseBarColor(seedArgb: Long, dark: Boolean): Color {
    val seed = Color(seedArgb.toInt())
    val max = maxOf(seed.red, seed.green, seed.blue)
    val min = minOf(seed.red, seed.green, seed.blue)
    val delta = max - min
    val seedLightness = (max + min) / 2f
    val seedSaturation = if (delta == 0f) {
        0f
    } else {
        delta / (1f - kotlin.math.abs(2f * seedLightness - 1f))
    }
    val rawHue = when {
        delta == 0f -> 0f
        max == seed.red -> 60f * (((seed.green - seed.blue) / delta) % 6f)
        max == seed.green -> 60f * ((seed.blue - seed.red) / delta + 2f)
        else -> 60f * ((seed.red - seed.green) / delta + 4f)
    }
    val hue = if (rawHue < 0f) rawHue + 360f else rawHue
    val lightSaturation = (seedSaturation * CustomBarSaturationScale)
        .coerceAtMost(CustomBarSaturationMax)
    val lightLightness = seedLightness
        .coerceIn(CustomBarLightnessMin, CustomBarLightnessMax)
    return if (dark) {
        Color.hsl(
            hue = hue,
            saturation = lightSaturation * CustomBarDarkFactor,
            lightness = maxOf(
                lightLightness * CustomBarDarkFactor,
                CustomBarDarkMinLightness,
            ),
        )
    } else {
        Color.hsl(hue = hue, saturation = lightSaturation, lightness = lightLightness)
    }
}

/**
 * 自定义种子色最接近的预设档位（按浅色档 RGB 欧氏距离）：写入 [CourseEntry.color]
 * 作旧版本降级回退——旧版本忽略 customColorArgb 时仍能显示相近的预设配色。
 */
internal fun nearestCoursePreset(seedArgb: Long): DataCourseColor {
    val seed = Color(seedArgb.toInt())
    return COURSE_COLOR_PALETTE.minBy { preset ->
        val light = preset.barColorLight
        val dr = seed.red - light.red
        val dg = seed.green - light.green
        val db = seed.blue - light.blue
        dr * dr + dg * dg + db * db
    }
}

/**
 * 按当前主题取课程配色（[dark] = MaterialTheme.isDarkTheme，设置页手动覆盖时同源）：
 * 预设档走 18 色浅/深双表，自定义色按种子自动派生两档（见 [customCourseBarColor]）。
 * 编辑弹窗的色块同源。
 */
internal fun CourseColor.barColor(dark: Boolean): Color {
    val custom = customArgb
    if (custom != null) return customCourseBarColor(custom, dark)
    val preset = preset ?: return Color.Transparent
    return if (dark) preset.barColorDark else preset.barColorLight
}

/** 卡内文本行数分配结果：[name] 课程名、[location] 地点、[note] 课程备注（可选，最低优先级；教师恒 1 行） */
internal data class CardLines(val name: Int, val location: Int, val note: Int = 0)

/** 单张卡在当前高度下的内容方案：起止时间可见性 + 课程名/地点行数 */
private data class CardPlan(val visibility: CardRowVisibility, val lines: CardLines)

/** 单字段最多显示行数：超长课名/地点在跨节大卡里也不至于铺满整卡 */
private const val MaxFieldLines = 8

/** 课程备注最多显示行数：可选最低优先级内容，超出省略号截断 */
internal const val MaxCourseNoteLines = 2

/** 偏好序（好→差）：增长段地点 3→6 → 课名 3→6 → 地点 6→8 → 课名 6→8（封顶 8/8）→ 默认段 (3,3) → 降级段课程名先降（保底 1/1） */
private val CardLineTiers = listOf(
    CardLines(8, 8),
    CardLines(7, 8),
    CardLines(6, 8),
    CardLines(6, 7),
    CardLines(6, 6),
    CardLines(5, 6),
    CardLines(4, 6),
    CardLines(3, 6),
    CardLines(3, 5),
    CardLines(3, 4),
    CardLines(3, 3),
    CardLines(2, 3),
    CardLines(1, 3),
    CardLines(1, 2),
    CardLines(1, 1),
)

/**
 * 行数分配：**实测实际行数先封顶、再按预算在偏好序上 first-fit**。
 *
 * 每个档位的字段行数不超过内容的自然行数（[wantedName]/[wantedLocation]），
 * 因此不再为不存在的文本预留空行：内容短就直接落到更小的档位、把预算让给另一字段；
 * 内容长才真正用到 maxLines 截断。偏好序见 [CardLineTiers]：
 * 地点 3→6 → 课名 3→6 → 地点 6→8 → 课名 6→8，降级段课程名先降、保底 1/1。
 *
 * 行成本 = 各自 Text 的 lineHeight px（[nameLinePx]/[locationLinePx]，调用处已乘 fontScale）；
 * 连保底档都装不下也返回 (1,1)，溢出交给 maxLines + 省略号。
 * 默认行高（5 天 150 / 7 天 160dp，预算约 94/104）下，实测 3/3 的课分别落在 (2,3) / (3,3)，
 * 与旧版结果一致；课名实测只占 1 行时，预算可还给地点显示更多实际行。
 *
 * 课程备注是**可选最低优先级内容**：不参与上面的课程名/地点档位分配（不挤占二者），
 * 只在 core 档位用完后按剩余预算分配，封顶 [MaxCourseNoteLines]（实测自然行数同时封顶），
 * 每条备注前多一段 [noteGapPx] 间距；连一行备注都放不下时 note = 0（隐藏）。
 * [wantedNote] <= 0 或 [noteLinePx] <= 0（关闭开关/无备注）时行为与旧版完全一致。
 */
internal fun allocateCardLines(
    budgetPx: Float,
    nameLinePx: Float,
    locationLinePx: Float,
    wantedName: Int,
    wantedLocation: Int,
    wantedNote: Int = 0,
    noteLinePx: Float = 0f,
    noteGapPx: Float = 0f,
): CardLines {
    val nameCap = wantedName.coerceIn(1, MaxFieldLines)
    val locationCap = wantedLocation.coerceIn(1, MaxFieldLines)
    var core = CardLines(1, 1)
    for (tier in CardLineTiers) {
        val name = minOf(tier.name, nameCap)
        val location = minOf(tier.location, locationCap)
        if (name * nameLinePx + location * locationLinePx <= budgetPx) {
            core = CardLines(name, location)
            break
        }
    }
    val noteCap = wantedNote.coerceIn(0, MaxCourseNoteLines)
    if (noteCap == 0 || noteLinePx <= 0f) return core
    val coreUsed = core.name * nameLinePx + core.location * locationLinePx
    val availableForNote = budgetPx - coreUsed - noteGapPx
    if (availableForNote <= 0f) return core
    // 加极小量吸收 px 取整/浮点误差：恰好放下整行时不因 15.9999 少算一行
    val fitLines = (availableForNote / noteLinePx + 1e-4f).toInt().coerceAtLeast(0)
    val note = minOf(noteCap, fitLines)
    return if (note > 0) core.copy(note = note) else core
}

/**
 * 文本在 [widthPx] 宽度下的自然行数（[maxLines] 可限制上限，供备注只需判断 1/2 行时收窄）。
 * 用 [rememberTextMeasurer] 实测而非按字符数估算——换行结果与 Text 的真实排版同源；
 * 结果按 文本/样式/宽度/字号缩放/行数上限 记忆，只在输入变化时重测，其余重组零开销。
 * 测量器随卡片私有、只缓存本卡文本，避免整屏卡片挤同一个 LRU。
 */
@Composable
private fun rememberNaturalLineCount(
    text: AnnotatedString,
    style: TextStyle,
    widthPx: Float,
    maxLines: Int = Int.MAX_VALUE,
): Int {
    val measurer = rememberTextMeasurer(cacheSize = 4)
    val fontScale = LocalDensity.current.fontScale
    return remember(text, style, widthPx, fontScale, measurer, maxLines) {
        measurer.measure(
            text = text,
            style = style,
            maxLines = maxLines,
            constraints = Constraints(maxWidth = widthPx.toInt().coerceAtLeast(1)),
        ).lineCount
    }
}

/**
 * 课程卡片：圆角卡 + 左侧彩色竖条。
 *
 * [style] 为个性化页「课表」分组的样式选择（默认 [ScheduleCardStyle.SimplePremium]，白卡）；
 * [ScheduleCardStyle.BrightFresh] 下卡底 = 课程色 15% 预混到页面底 surface（不透明），
 * 课程名取反板课程色（浅色主题用深色板、深色主题用浅色板）再同比压暗一档，教师/地点随
 * 起止时间取课程色。有背景图时课程色板固定浅色板；其中深色页另走主次双档——课程名取
 * 浅色板原色（鲜亮），教师/地点同色 [CardFrostFreshMetaAlpha] 透明度（弱一档），浅色页
 * 维持反板压暗配方；卡底预混底色仍随页面深浅。整卡置灰（本周不上）的规则两种样式一致。
 *
 * 自上而下：开始时间（竖条同色）→ 课程名 → 教师 → @楼名 房间 → 课程备注，底部对齐结束时间。
 * 卡高不足时按「结束时间 → 开始时间」的顺序收起（阈值见 [cardContentHeightDp]）：
 * 显示教师时完整内容 88dp、去掉结束时间 72dp、只剩课程名/教师/地点 56dp；
 * 关闭教师时 71/55/39dp。最终只留三行各 1 行，网格行高由 [minCardRowHeight] 钳住，
 * 卡片不会再缩到内容被裁切。课程备注**不参与**上述内容高度、收起阈值与最小行高——
 * 它是可选最低优先级内容，仅在课程名/地点分配后剩余的行预算里显示（最多 2 行，放不下即隐藏），
 * 因此不会改变卡片高度区间与滑条下限。
 * 课程名/地点的行数上限 = min(实测自然行数, 预算放得下的档位)（[allocateCardLines]）：
 * 先按 [rememberNaturalLineCount] 在卡宽下实测文本行数封顶，再在偏好序上 first-fit——
 * 内容短不为空行预留空间，内容长才用省略号截断；教师/起止时间恒 1 行——设置页调小行高
 * 文本变密、调大变疏。备注同样按实测自然行数封顶（[MaxCourseNoteLines]），到达上限或预算
 * 不足时以省略号截断；颜色取主题 Primary，本周不上的置灰卡随整卡规则取 negative。
 *
 * [showTeacher] = 个性化页「显示教师」开关：关闭时教师行不渲染，视为教师留空——
 * 地点行上移、行高预算同步少扣一行；收起阈值与最终下限也按无教师（71/55/39dp）计算。
 * [showCourseNote] = 个性化页「显示课程备注」开关：关闭或备注为空时不渲染备注、不占预算。
 *
 * 竖条分两段表示交替课程：本周上的那门占上 3/4，非本周的交替课占下 1/4
 * （见 [Course.alternateBar]）；组内非本周的课再多也只占这 1/4、只用一个颜色。
 * 整卡置灰（本周不上）时竖条全灰、不分段。
 *
 * [onLongClick] 仅编辑态会传：长按出"新建交替课程"菜单。[onClick] 编辑态与浏览态都会传
 * （编辑态进编辑面板、浏览态开课程详情浮层，由调用方路由），仅当调用方根本不响应点击时为 null。
 * [endTime] 覆盖底部结束时间：跨节卡传末结束节次的时间，单节默认取 [slot] 的结束时间。
 *
 * [frost] 非空 = 课表页背景图在场：卡面改磨砂——绘制期按「卡片窗口位置 − 背景层窗口
 * 位置」裁剪预模糊位图（背景层已由 IO 线程烘焙好，含卡面档模糊），贴图时套亮度滤镜
 * （[ScheduleCardFrost.frostBrightnessFilter]：背景亮度档 × 卡面亮度档，浅色 +45%
 * 提亮、深色 −45% 压暗——纯亮度缩放替代原 18% 白/黑纱，保留照片色彩对比）；浅色页
 * 再叠半透明卡底（原卡色 ×[CardFrostBaseAlpha]），深色页不叠卡底、纯亮度压暗；
 * 文字/竖条仍是实色。
 * 「简约高级」下教师/地点改取主题墨色透明度（`onSurface`，浅 [CardFrostSecondaryInkAlphaLight]
 * 轻墨、深 [CardFrostSecondaryInkAlphaDark] 近白墨）——照片明暗不可控，固定灰阶 `secondaryText`
 * 会随照片明暗失真（浅色暗部糊掉、深色整体过暗）。
 * 不再逐卡 Haze 实时采样模糊（见 ScheduleBackgroundBlur.kt）。纱色：「简约高级」不再
 * 叠中性纱（改由卡面亮度档提亮/压暗）；「明快清新」保留课程色纱（有背景图时固定浅色板；
 * 置灰卡随 [barColor] 变灰纱），浓度 [CardFrostCourseTintAlpha]，同样套卡面亮度档滤镜。
 * 位图未就绪（低版本/烘焙中/位置未就绪）时只画 60% 兜底卡底（[CardFrostBaseAlpha]），
 * 与旧版低版本不启用模糊的行为一致。
 *
 * [cornerRadius] = 卡片圆角（个性化页「课程卡片圆角」滑条，经 CourseGrid 下传）：走
 * shapes 库 [RoundedRectangle] 的连续曲率圆滑圆角（闭合、裁剪与按压反馈三处同形），
 * 默认 [CourseCardCornerPreferences.DefaultRadius] 与接入滑条前的 6dp 观感一致。
 *
 * [textScale] = 课程卡片文字大小倍率（个性化页「课程卡片字号」滑条，经 CourseGrid 下传）：
 * 课程名（12sp）与地点/教师/备注（11sp）共用同一倍率，字号与行高同比缩放、比例保持
 * 12:11；起止时间行不参与缩放。行预算与收起阈值同源使用缩放后的行高。
 */
@Composable
fun CourseCard(
    course: Course,
    slot: TimeSlot,
    modifier: Modifier = Modifier,
    showTeacher: Boolean = true,
    showCourseNote: Boolean = true,
    style: ScheduleCardStyle = ScheduleCardStyle.SimplePremium,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    endTime: String = slot.endTime,
    cornerRadius: Dp = CourseCardCornerPreferences.DefaultRadius.dp,
    textScale: Float = CourseCardTextScalePreferences.DefaultScale,
    frost: ScheduleCardFrost? = null,
) {
    // shapes 库连续曲率形状：equals 稳定，半径不变时重组恒得同一实例
    val cardShape = remember(cornerRadius) { RoundedRectangle(cornerRadius) }
    // 文字样式随倍率派生：课程名 12sp、地点/教师/备注 11sp，同一倍率保持 12:11 比例
    val titleStyle = remember(textScale) {
        FreshTextTokens.compactCardTitleScaled(textScale)
    }
    val secondaryStyle = remember(textScale) {
        FreshTextTokens.courseCardLocationScaled(textScale)
    }
    val inactiveColor = MaterialTheme.freshColors.negative
    val dark = MaterialTheme.isDarkTheme
    val freshStyle = style == ScheduleCardStyle.BrightFresh
    // 明快清新 + 背景图：课程色板固定浅色板（不随页面深浅换深色板）——照片上的磨砂卡
    // 深浅不可控，深色板文字过暗；卡底预混底色仍随页面深浅
    val paletteDark = if (freshStyle && frost != null) false else dark
    // 明快清新 + 背景图 + 深色页：课程文字专用主次双档——标题取浅色板原色（鲜亮），
    // 教师/地点同色降透明度弱一档；浅色页维持原配方（标题反板压暗）
    val frostDarkPage = freshStyle && frost != null && dark
    val barColor = if (course.active) {
        course.color.barColor(paletteDark)
    } else {
        inactiveColor
    }
    // 教师/地点：明快清新取课程色（与起止时间同色；有背景图时固定浅色板，深色页再取
    // 主次双档的「次」档透明度），原作维持次级文字色；置灰卡恒 negative；
    // 原作 + 背景图时改主题墨色透明度（浅 36% / 深 75%）——照片明暗不可控，
    // 固定灰阶会随照片失真
    val secondaryColor = when {
        !course.active -> inactiveColor
        frostDarkPage -> barColor.copy(alpha = CardFrostFreshMetaAlpha)
        freshStyle -> barColor
        frost != null -> MaterialTheme.colorScheme.onSurface.copy(
            alpha = if (dark) CardFrostSecondaryInkAlphaDark else CardFrostSecondaryInkAlphaLight,
        )
        else -> MaterialTheme.freshColors.secondaryText
    }
    // 调课卡在课程名前内联一个 Primary 色的「调」字：与课名同排同行，不再占角标宽度；
    // 无障碍描述带上原名次，视障用户也能知道这张卡是从哪次课调过来的
    val adjustedDescription = if (course.adjustmentId != null) {
        adjustedCourseDescription(course)
    } else {
        null
    }
    // 课程名：明快清新取反板课程色（浅色主题用深色板、深色主题用浅色板）后再同比压暗一档，
    // 保证彩色卡底上足够沉、可读；有背景图的深色页改取浅色板原色（主次双档的「主」档，最鲜亮）
    val nameColor = when {
        !course.active -> inactiveColor
        frostDarkPage -> barColor
        freshStyle -> course.color.barColor(dark = !dark).darkened(ScheduleCardTitleDim)
        else -> MaterialTheme.colorScheme.onSurface
    }
    // 卡底：明快清新页面底为 surface，当前板课程色 15% 预混到页面上（置灰卡 barColor 已是
    // negative，自动得灰底）；预混为不透明色，网格线与按压提亮都不会从卡底透出
    val cardColor = if (freshStyle) {
        barColor.copy(alpha = ScheduleCardTintAlpha)
            .compositeOver(MaterialTheme.colorScheme.surface)
    } else {
        MaterialTheme.colorScheme.surface
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    // 课程备注固定用 Primary 突出；本周不上的置灰卡随整卡规则取 negative
    val noteColor = if (course.active) primaryColor else inactiveColor
    // 磨砂卡（背景图在场）：浅色页保留半透明卡底并叠纯亮度档；深色页不叠卡底、纯亮度压暗。
    // 明快清新保留课程色纱（课程色身份）；简约高级不叠纱，仅靠卡面亮度档
    val frostTint = if (freshStyle) {
        barColor.copy(alpha = CardFrostCourseTintAlpha)
    } else {
        null
    }
    val frostSelfPosition = remember { mutableStateOf<IntOffset?>(null) }
    val cardSurface = when {
        frost == null -> cardColor
        dark -> null
        else -> cardColor.copy(alpha = CardFrostBaseAlpha)
    }
    val namePrefix = if (course.adjustmentId != null) {
        stringResource(R.string.course_adjusted_prefix)
    } else {
        null
    }
    val courseName = remember(course.name, namePrefix, primaryColor) {
        if (namePrefix == null) {
            AnnotatedString(course.name)
        } else {
            buildAnnotatedString {
                withStyle(SpanStyle(color = primaryColor)) { append(namePrefix) }
                append(course.name)
            }
        }
    }
    // 长按与点击同源：都在 clip 之内（圆角外的点击被裁掉），按压反馈与它们共用按压源
    val pressInteraction = remember { MutableInteractionSource() }
    val clickModifier = when {
        onLongClick != null -> Modifier.combinedClickable(
            interactionSource = pressInteraction,
            indication = null,
            onClick = onClick ?: {},
            onLongClick = onLongClick,
        )
        onClick != null -> Modifier.clickable(
            interactionSource = pressInteraction,
            indication = null,
            onClick = onClick,
        )
        else -> Modifier
    }
    // 按压反馈只在真的可点时接，且接在 clip 之前：缩放连圆角裁剪一起放大，提亮范围与卡形对齐
    val pressModifier = if (onLongClick != null || onClick != null) {
        Modifier.pressFeedback(interactionSource = pressInteraction, shape = cardShape)
    } else {
        Modifier
    }

    Row(
        modifier = modifier
            .then(pressModifier)
            .clip(cardShape)
            // 磨砂层画在卡底位置：按卡片相对背景层的位置裁剪预模糊位图，纯亮度缩放、
            // 不叠半透明卡底（纹理未就绪时才画兜底卡底），卡上文字仍是实色
            .then(
                if (frost != null) {
                    Modifier
                        .onGloballyPositioned { coords ->
                            frostSelfPosition.value = coords.positionInWindow().round()
                        }
                        .frostBackdrop(
                            frost = frost,
                            selfPosition = frostSelfPosition,
                            fallbackSurface = cardColor.copy(alpha = CardFrostBaseAlpha),
                            tint = frostTint,
                        )
                } else {
                    Modifier
                },
            )
            .then(if (cardSurface != null) Modifier.background(cardSurface) else Modifier)
            .then(clickModifier),
    ) {
        // 左侧彩色竖条：3:1 分段对单节卡与跨节卡（requiredHeight 撑出的整卡高度）都成立
        Column(
            modifier = Modifier
                .width(BarWidth)
                .fillMaxHeight(),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(3f)
                    .background(barColor),
            )
            val alternate = course.alternateBar
            if (course.active && alternate != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .background(alternate.barColor(paletteDark)),
                )
            }
        }
        // 内容区包一层 BoxWithConstraints：卡高约束首帧组合期即可用（无先溢出后修正的闪跳）。
        // 先按卡片实际高度决定起止时间是否收起（见 resolveCardVisibility），行预算只扣
        // 当前可见的时间行 + 教师行 + 内边距 + 安全余量；行成本取各 Text 的 lineHeight（16sp）
        // × fontScale × density，各字段的自然行数按内容区实际文本宽度实测。
        BoxWithConstraints(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight(),
        ) {
            // 「显示教师」关闭或教师留空都不渲染教师行：地点上移、预算少扣一行
            val hasTeacher = showTeacher && course.teacher.isNotBlank()
            // 课程备注可选：开关开启且有内容才参与剩余预算；不参与起止时间收起阈值与最小行高
            val hasNote = showCourseNote && course.note.isNotBlank()
            // 备注字体规格与教师/地点完全一致（11sp Medium 同款 token、随 textScale 同比缩放），
            // 测量自然行数与渲染共用这一份 style
            val noteStyle = secondaryStyle
            val plan = if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
                CardPlan(CardRowVisibility(true, true), CardLines(3, 3))
            } else {
                val localDensity = LocalDensity.current
                val fontScale = localDensity.fontScale
                val spPx = { sp: Float -> sp * fontScale * localDensity.density }
                // 卡高不足时先收结束时间、再收开始时间；阈值 = 各可见行组合的内容高度
                val visibility = resolveCardVisibility(
                    cardHeightDp = maxHeight.value,
                    fullContentDp = cardContentHeightDp(
                        fontScale,
                        hasTeacher,
                        true,
                        true,
                        textScale = textScale,
                    ),
                    withoutEndContentDp = cardContentHeightDp(
                        fontScale,
                        hasTeacher,
                        true,
                        false,
                        textScale = textScale,
                    ),
                )
                // 预算只扣当前可见的时间行：隐藏一行时间，16sp 让给课程名/地点
                val nameLinePx = spPx(titleStyle.lineHeight.value)
                val locationLinePx = spPx(secondaryStyle.lineHeight.value)
                val visibleContentPx = with(localDensity) {
                    cardContentHeightDp(
                        fontScale = fontScale,
                        showTeacher = hasTeacher,
                        showStartTime = visibility.showStartTime,
                        showEndTime = visibility.showEndTime,
                        textScale = textScale,
                    ).dp.toPx()
                }
                val fixedPx = visibleContentPx - nameLinePx - locationLinePx
                val textWidthPx = constraints.maxWidth -
                    with(localDensity) { (CardPaddingStart + CardPaddingEnd).toPx() }
                CardPlan(
                    visibility = visibility,
                    lines = allocateCardLines(
                        budgetPx = constraints.maxHeight - fixedPx,
                        nameLinePx = nameLinePx,
                        locationLinePx = locationLinePx,
                        wantedName = rememberNaturalLineCount(courseName, titleStyle, textWidthPx),
                        wantedLocation = rememberNaturalLineCount(
                            AnnotatedString(course.location),
                            secondaryStyle,
                            textWidthPx,
                        ),
                        wantedNote = if (hasNote) {
                            rememberNaturalLineCount(
                                AnnotatedString(course.note),
                                noteStyle,
                                textWidthPx,
                                maxLines = MaxCourseNoteLines,
                            )
                        } else {
                            0
                        },
                        noteLinePx = spPx(noteStyle.lineHeight.value),
                        noteGapPx = with(localDensity) { CardLineGap.toPx() },
                    ),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = CardPaddingStart,
                        end = CardPaddingEnd,
                        top = CardPaddingVertical,
                        bottom = CardPaddingVertical,
                    ),
                // 开始时间也收起后只剩课程名/教师/地点：在整卡内容区内垂直居中；
                // 其余状态保持原布局（正常高度卡片不受影响）
                verticalArrangement = if (plan.visibility.showStartTime) {
                    Arrangement.SpaceBetween
                } else {
                    Arrangement.Center
                },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                    if (plan.visibility.showStartTime) {
                        Text(
                            text = slot.startTime,
                            style = FreshTextTokens.courseCardMeta,
                            color = barColor,
                            maxLines = 1,
                            textAlign = TextAlign.Start,
                        )
                    }
                    Column() {
                        Text(
                            text = courseName,
                            style = titleStyle,
                            color = nameColor,
                            maxLines = plan.lines.name,
                            overflow = TextOverflow.Ellipsis,
                            modifier = if (adjustedDescription != null) {
                                Modifier.semantics { contentDescription = adjustedDescription }
                            } else {
                                Modifier
                            },
                        )
                        Spacer(modifier = Modifier.size(CardLineGap))
                        // 教师留空时不占位，地点直接上移
                        if (hasTeacher) {
                            Text(
                                text = course.teacher,
                                style = secondaryStyle,
                                color = secondaryColor,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                            )
                            Spacer(modifier = Modifier.size(CardLineGap))
                        }
                        // 上课地点：档位封顶之外还受实测自然行数约束（见 allocateCardLines）
                        Text(
                            text = course.location,
                            style = secondaryStyle,
                            color = secondaryColor,
                            textAlign = TextAlign.Start,
                            maxLines = plan.lines.location,
                            overflow = TextOverflow.Ellipsis,
                        )
                        // 课程备注：可选最低优先级内容，只在剩余行预算里显示（Primary 色，最多两行）
                        if (plan.lines.note > 0) {
                            Spacer(modifier = Modifier.size(CardLineGap))
                            Text(
                                text = course.note,
                                style = noteStyle,
                                color = noteColor,
                                maxLines = plan.lines.note,
                                overflow = TextOverflow.Ellipsis,
                                textAlign = TextAlign.Start,
                            )
                        }
                    }
                }
                if (plan.visibility.showEndTime) {
                    Text(
                        text = endTime,
                        style = FreshTextTokens.courseCardMeta,
                        color = barColor,
                        maxLines = 1,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}

/**
 * 调课卡课程名的无障碍描述：带上课程名与原课次，替换课程名 Text 默认的文字朗读。
 */
@Composable
private fun adjustedCourseDescription(course: Course): String {
    val weekday = course.adjustedFromDayOfWeek
    val start = course.adjustedFromSlot
    val end = course.adjustedFromEndSlot
    return if (weekday != null && start != null && end != null) {
        val weekdays = stringArrayResource(R.array.weekdays)
        val dayName = weekdays[(weekday - 1).coerceIn(weekdays.indices)]
        val slotText = if (start == end) {
            stringResource(R.string.slot_format, start)
        } else {
            stringResource(R.string.slot_range_format, start, end)
        }
        stringResource(R.string.course_adjusted_name_description_full, course.name, dayName, slotText)
    } else {
        stringResource(R.string.course_adjusted_name_description, course.name)
    }
}

/** 添加卡片中间加号的尺寸（设计稿里占卡片中部一大块） */
private val AddIconSize = 30.dp

/** 添加卡片左侧内缩 = 课程卡片的色条 3dp + 内缩 4dp，使两者起止时间同一条竖线 */
private val AddCardStartPadding = 7.dp

/** 添加卡片上下内边距：内容高度与展开时的 padding 同源 */
private val AddCardPaddingVertical = 3.dp

/**
 * 添加卡片的内容高度（dp）：上下内边距 + 加号 + 按需的起止时间行。
 * 默认字号下完整 68dp、去掉结束时间 52dp、只剩加号 36dp。
 */
internal fun addCardContentHeightDp(
    fontScale: Float,
    showStartTime: Boolean,
    showEndTime: Boolean,
): Float {
    val meta = FreshTextTokens.courseCardMeta.lineHeight.value
    val lines = (if (showStartTime) meta else 0f) + (if (showEndTime) meta else 0f)
    return (AddCardPaddingVertical * 2).value + AddIconSize.value + lines * fontScale
}

/**
 * 编辑态空位上的「添加卡片」：与 [CourseCard] 同骨架——上开始时间、下结束时间，
 * 中间是加号；无左侧色条。点整卡打开添加课程弹窗。
 * 卡高不足时与课程卡片一样先收结束时间、再收开始时间，最终只留加号
 * （内容高 68/52/36dp，阈值见 [addCardContentHeightDp]）。
 *
 * [onLongClick] 仅编辑态且剪贴板有课时会传（长按出"粘贴课程"菜单，见 ScheduleScreen）；
 * 与 [CourseCard] 同源：长按与点击都在 clip 之内（圆角外的点击被裁掉），按压反馈共用按压源。
 *
 * [frost] 非空 = 课表页背景图在场：与 [CourseCard] 同配方磨砂——按卡片相对背景层的
 * 位置裁剪预模糊位图，套 [ScheduleCardFrost.frostBrightnessFilter]（背景亮度 × 卡面
 * 亮度档，浅色 +45% 提亮、深色 −45% 压暗），不叠纱；浅色页保留半透明卡底、深色页
 * 纯亮度压暗（仅纹理未就绪时画兜底卡底）；添加卡没有课程色，两种课表样式同配方。
 *
 * [cornerRadius] 与 [CourseCard] 同源：个性化页「课程卡片圆角」滑条下传，添加卡与课程卡
 * 圆角观感一致。
 */
@Composable
fun AddCourseCard(
    slot: TimeSlot,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    cornerRadius: Dp = CourseCardCornerPreferences.DefaultRadius.dp,
    frost: ScheduleCardFrost? = null,
) {
    val cardShape = remember(cornerRadius) { RoundedRectangle(cornerRadius) }
    // 按压与点击同源共用按压源（涟漪由按压反馈取代）
    val pressInteraction = remember { MutableInteractionSource() }
    val clickModifier = if (onLongClick != null) {
        Modifier.combinedClickable(
            interactionSource = pressInteraction,
            indication = null,
            onClick = onClick,
            onLongClick = onLongClick,
        )
    } else {
        Modifier.clickable(
            interactionSource = pressInteraction,
            indication = null,
            onClick = onClick,
        )
    }
    // 磨砂卡（背景图在场）：与课程卡同款位图裁剪磨砂、卡面亮度档（不叠中性纱）；
    // 浅色页保留半透明卡底、深色页纯亮度压暗；无背景图时占位卡底同样用 60% 不透明度
    val dark = MaterialTheme.isDarkTheme
    val frostSelfPosition = remember { mutableStateOf<IntOffset?>(null) }
    val cardSurface = when {
        frost == null -> MaterialTheme.colorScheme.surface.copy(alpha = CardFrostBaseAlpha)
        dark -> null
        else -> MaterialTheme.colorScheme.surface.copy(alpha = CardFrostBaseAlpha)
    }
    BoxWithConstraints(
        modifier = modifier
            // 按压反馈接在 clip 之前：缩放连圆角裁剪一起放大，提亮范围与卡形对齐
            .pressFeedback(
                interactionSource = pressInteraction,
                shape = cardShape,
            )
            .clip(cardShape)
            .then(
                if (frost != null) {
                    Modifier
                        .onGloballyPositioned { coords ->
                            frostSelfPosition.value = coords.positionInWindow().round()
                        }
                        .frostBackdrop(
                            frost = frost,
                            selfPosition = frostSelfPosition,
                            fallbackSurface = MaterialTheme.colorScheme.surface.copy(
                                alpha = CardFrostBaseAlpha,
                            ),
                        )
                } else {
                    Modifier
                },
            )
            .then(if (cardSurface != null) Modifier.background(cardSurface) else Modifier)
            .then(clickModifier),
    ) {
        // 与课程卡片同一收起规则：完整内容放不下先收结束时间，再收开始时间
        val visibility = if (!constraints.hasBoundedWidth || !constraints.hasBoundedHeight) {
            CardRowVisibility(true, true)
        } else {
            val fontScale = LocalDensity.current.fontScale
            resolveCardVisibility(
                cardHeightDp = maxHeight.value,
                fullContentDp = addCardContentHeightDp(fontScale, true, true),
                withoutEndContentDp = addCardContentHeightDp(fontScale, true, false),
            )
        }
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = AddCardStartPadding,
                    end = 5.dp,
                    top = AddCardPaddingVertical,
                    bottom = AddCardPaddingVertical,
                ),
            verticalArrangement = Arrangement.Top,
            horizontalAlignment = Alignment.Start,
        ) {
            if (visibility.showStartTime) {
                AddCardTime(text = slot.startTime)
            }
            // 加号在「开始时间下方的剩余区域」内垂直居中；开始时间也收起时即整卡内容区居中。
            // 起止时间都显示时剩余区域 = 加号高度 + 上下等分余量，与旧 SpaceBetween 版式一致。
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FreshIcons.Add,
                    contentDescription = stringResource(R.string.cd_add_course),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(AddIconSize),
                )
            }
            if (visibility.showEndTime) {
                AddCardTime(text = slot.endTime)
            }
        }
    }
}

/** 添加卡片上的起止时间（与课程卡片的时间同字号/同基线） */
@Composable
private fun AddCardTime(text: String) {
    Text(
        text = text,
        style = FreshTextTokens.courseCardMeta,
        color = MaterialTheme.colorScheme.inversePrimary,
        maxLines = 1,
    )
}

/** 预览用单元格：等宽、行高、内边距与网格一致（常量取自 CourseGrid） */
@Composable
private fun RowScope.GridCell(content: @Composable () -> Unit) {
    Box(
        modifier = Modifier
            .weight(1f)
            .fillMaxHeight()
            .padding(start = CellPadding, end = CellPadding, top = CellPaddingTop, bottom = CellPadding),
    ) {
        content()
    }
}

@Preview(showBackground = true, name = "添加卡片 · 整行实际尺寸", widthDp = 360)
@Composable
private fun AddCourseCardRowPreview() {
    FreshTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GridRowHeight)
                .background(MaterialTheme.colorScheme.background),
        ) {
            repeat(5) {
                GridCell {
                    AddCourseCard(
                        slot = DefaultTimeSlots[1],
                        onClick = {},
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

@Preview(showBackground = true, name = "添加卡片 · 与课程卡片对照", widthDp = 360)
@Composable
private fun AddCourseCardComparePreview() {
    FreshTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GridRowHeight)
                .background(MaterialTheme.colorScheme.background),
        ) {
            // 正常课程卡片：起止时间应与右侧添加卡片落在同一条竖线上
            GridCell {
                CourseCard(
                    course = MockCourses[4],
                    slot = DefaultTimeSlots[1],
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // 本周不上的置灰卡片：编辑态里它是可点的（点它去添加）
            GridCell {
                CourseCard(
                    course = MockCourses[4].copy(active = false),
                    slot = DefaultTimeSlots[1],
                    modifier = Modifier.fillMaxSize(),
                )
            }
            GridCell {
                AddCourseCard(
                    slot = DefaultTimeSlots[1],
                    onClick = {},
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

@Preview(showBackground = true, name = "常规卡片")
@Composable
private fun CourseCardPreview() {
    FreshTheme {
        CourseCard(
            course = MockCourses[4],
            slot = DefaultTimeSlots[1],
            modifier = Modifier.fillMaxWidth().height(150.dp),
        )
    }
}

@Preview(showBackground = true, name = "两行长名")
@Composable
private fun CourseCardLongNamePreview() {
    FreshTheme {
        CourseCard(
            course = MockCourses[0],
            slot = DefaultTimeSlots[0],
            modifier = Modifier.fillMaxWidth().height(150.dp),
        )
    }
}

@Preview(showBackground = true, name = "交替课程卡片", widthDp = 360)
@Composable
private fun CourseCardAlternatePreview() {
    FreshTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(GridRowHeight)
                .background(MaterialTheme.colorScheme.background),
        ) {
            // 普通单课：竖条整条同色
            GridCell {
                CourseCard(
                    course = MockCourses[4],
                    slot = DefaultTimeSlots[1],
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // 交替课程：本周课占上 3/4，非本周的交替课占下 1/4
            GridCell {
                CourseCard(
                    course = MockCourses[6].copy(alternateBar = CourseColor.Green),
                    slot = DefaultTimeSlots[1],
                    modifier = Modifier.fillMaxSize(),
                )
            }
            // 本周不上：整卡置灰，色条不分段
            GridCell {
                CourseCard(
                    course = MockCourses[6].copy(active = false, alternateBar = CourseColor.Green),
                    slot = DefaultTimeSlots[1],
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/**
 * 7 天视图的整行实际尺寸：固定放 7 门各具代表性的课（正常 / 跨节 / 交替 / 置灰 / 周末课），
 * 用来看 7 列窄卡下课程名与教师、地点的排版。行高取 [gridRowHeight]，与网格同源。
 */
@Preview(showBackground = true, name = "7 天视图 · 整行实际尺寸", widthDp = 411)
@Composable
private fun SevenDayRowPreview() {
    val weekend = MockCoursesWeekend.takeLast(2)
    val row = listOf(
        MockCourses[4],                                            // 常规课
        MockCourses[1],                                            // 跨节（span = 2）
        MockCourses[6].copy(alternateBar = CourseColor.Green),      // 交替课程
        MockCourses[7],                                            // 长课名
        MockCourses[12].copy(active = false),                      // 本周不上（置灰）
        weekend[0],                                                // 周六
        weekend[1],                                                // 周日
    )
    FreshTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(gridRowHeight(daysPerWeek = 7))
                .background(MaterialTheme.colorScheme.background),
        ) {
            row.forEach { course ->
                GridCell {
                    CourseCard(
                        course = course,
                        slot = DefaultTimeSlots[1],
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
        }
    }
}

/**
 * 收起起止时间的三个阶段（显示教师）：88dp 完整、80dp 只收结束时间、56dp 只剩
 * 课程名/教师/地点，用于在 Studio 预览里检查阈值切换。
 */
@Preview(showBackground = true, name = "收起起止时间", widthDp = 360)
@Composable
private fun CourseCardCollapsedPreview() {
    FreshTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(88.dp, 80.dp, 56.dp).forEach { height ->
                CourseCard(
                    course = MockCourses[4],
                    slot = DefaultTimeSlots[1],
                    modifier = Modifier
                        .weight(1f)
                        .height(height),
                )
            }
        }
    }
}

/**
 * 添加卡片收起起止时间的三个阶段：68dp 完整、60dp 加号在开始时间下方居中、
 * 36dp 只剩加号（整卡居中）。
 */
@Preview(showBackground = true, name = "添加卡片 · 收起起止时间", widthDp = 360)
@Composable
private fun AddCourseCardCollapsedPreview() {
    FreshTheme {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.background),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            listOf(68.dp, 60.dp, 36.dp).forEach { height ->
                AddCourseCard(
                    slot = DefaultTimeSlots[1],
                    onClick = {},
                    modifier = Modifier
                        .weight(1f)
                        .height(height),
                )
            }
        }
    }
}
