package com.fangyi.classpp.ui.schedule

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.fangyi.classpp.R
import com.fangyi.freshui.component.MenuGravity
import com.fangyi.freshui.component.MenuPlacement
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.effect.HazeGlassCardBlurRadius
import com.fangyi.freshui.effect.activeMaterialMode
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.effect.hazeGlassStyle
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.motion.BlurReveal
import com.fangyi.freshui.motion.BlurText
import com.fangyi.freshui.motion.LiquidGlassState
import com.fangyi.freshui.motion.LocalPageOverlayTransform
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PageOverlayTransitionState
import com.fangyi.freshui.motion.PopupGlassCard
import com.fangyi.freshui.motion.PressDragTargets
import com.fangyi.freshui.motion.liquidGlassGesture
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.popupMotionScale
import com.fangyi.freshui.motion.pressDragSelect
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.motion.rememberGlassCornerScale
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.motion.rememberPressDragTargets
import com.fangyi.freshui.motion.rememberPopupMotion
import com.fangyi.freshui.motion.TabTransitionState
import com.fangyi.freshui.motion.blurRevealLayer
import com.fangyi.freshui.motion.transitionFreeze
import com.fangyi.freshui.theme.EditActionBarHeight
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalStatusBarHeight
import com.fangyi.freshui.theme.LocalStatusBarInsets
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme
import com.fangyi.freshui.motion.glassPressFeedback
import com.kyant.shapes.RoundedRectangle
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import java.util.Calendar
import java.util.Date
import kotlin.math.roundToInt

internal val TopBarHeight = 56.dp  //顶栏行自然高度，也是最大折叠量

/** 顶栏压在背景图上时的亮度档：把原 15% 白/黑染色换成采样背景乘性亮度（浅色提亮 +15%、深色压暗 −15%） */
private const val TopBarBrightnessOverImage = 0.15f

private val WeekPillHeight = 40.dp
/** 周数胶囊尾部箭头旋转时长：打开/关闭同值 */
private const val WeekPillArrowRotateMillis = 360
private val HeaderEdgePadding = 33.dp

/** 编辑动作行与上方日期行、下方星期行之间的额外留白（编辑态展开，随 editFraction 同步收拢） */
private val EditActionsTopGap = 2.dp
private val EditActionsBottomGap = 4.dp

/**
 * 图标中心距屏幕边缘恒为 44dp（原实现 = 20dp 留白 + 48dp 按钮盒的一半），盒宽取其两倍、
 * IconButton 内容居中 → 图标原位不动，只有热区变大（40×40 → 64×40）。
 */
private val TopBarIconTouchWidth = 64.dp

/** 折叠态胶囊右缘距屏幕右侧的距离（与顶栏设置图标右缘 ~29dp 基本对齐） */
private val PillEndPadding = 30.dp

/** 周数选择器顶部与胶囊底部的固定垂直间距（展开/折叠态一致），也是高度预算里扣掉的间距。 */
internal val WeekPickerGap = 16.dp

/**
 * 高度预算的胶囊下缘预留：顶栏内垂直居中的胶囊底边（展开态 = 48dp，折叠态停在日期行中心、
 * 更低）。用它而不是整窗高，弹窗高度只看胶囊下方真正可用的空间。
 */
private val WeekPickerPillBottomReserve = (TopBarHeight + WeekPillHeight) / 2

/**
 * 周数选择弹窗的投影留白上限（与菜单族 `CardShadowPadding` / `CardShadowBottomPadding`
 * 同档）：52dp 柔影比菜单族更重，左右/顶部最多留 64dp，底部坠得最远、单独用
 * [WeekPickerShadowBottomPadding]（96dp）。顶部留白向上压进头部区域，**不占**高度预算；
 * 左右/底部只做上下限钳制，实际值由剩余空间决定，不再反过来挤压卡片。
 */
internal val WeekPickerShadowPadding = 64.dp

/** 周数选择弹窗专用的底部投影留白上限（其余三边用 [WeekPickerShadowPadding]）。 */
internal val WeekPickerShadowBottomPadding = 96.dp

/**
 * 投影留白的最低余量：高度不足时等比缩放会吃掉留白，但始终给投影留 8dp，
 * 避免卡片贴死在 Popup 窗口边缘（再不足就进入内部滚动，见 [WeekPickerGeometry]）。
 */
internal val WeekPickerShadowMinPadding = 8.dp

/** 左右最低留白：宽 384dp 时卡片到屏幕边缘恒为 17dp（1dp 边距 + 16dp 留白）。 */
internal val WeekPickerSideMinPadding = 16.dp

internal val WeekPickerCellSpace = 8.dp // 周数选择器里小方块间距

/** 弹窗边距：卡片居中后窗口左右各留 1dp，保证窗口收在屏幕内（384dp 时卡片到屏幕 17dp）。 */
internal val WeekPickerEdgeMargin = 1.dp

/**
 * 384dp 宽（正常手机）时的方格边长，也是宽度缩小的参考值：
 * 6×49 + 7×8 间距/内边距 + 2×16 留白 + 2×1 边距 = 384，卡片到屏幕两侧恒为 17dp。
 */
internal val WeekCellSizeBase = 49.dp

/**
 * 方格边长上限：450dp 宽时格子涨到 60dp（卡片 416dp、两侧仍 17dp），更宽（平板/横屏）
 * 不再放大，卡片 416dp 居中、投影留白自然变宽——正好也与平板的观感匹配。
 */
internal val WeekCellSizeMax = 60.dp

/**
 * 等比缩小的可读下限：28dp 方格约对应 13sp 字号。缩到这里仍放不下时不再压缩，
 * 改为卡片内部纵向滚动（[WeekPickerGeometry.scrollable]）。
 */
internal val WeekCellSizeMin = 28.dp

/** 卡片与方格的圆角参考值（[WeekPickerGeometry.visualScale] = 1），实际按它缩放。 */
internal val WeekPickerCardCorner = 20.dp
internal val WeekPickerCellCorner = 12.dp

/** 卡片投影高度参考值（[WeekPickerGeometry.visualScale] = 1），实际按它缩放；毛玻璃回退用。 */
internal val WeekPickerShadowElevation = 52.dp

/** 玻璃材质开启时的卡片投影参考值：玻璃卡需要更重的投影压住背景。 */
internal val WeekPickerGlassShadowElevation = 58.dp

/**
 * 周数选择弹窗的完整尺寸。宽度分三段：
 *
 * - ≤384dp：卡片占满「屏幕 − 两侧 17dp」，方格从 49dp 等比缩小，间距、字号、圆角、
 *   投影一起乘同一比例，窄窗不挤压；
 * - 384–450dp：卡片继续占满「屏幕 − 两侧 17dp」，只放大方格（49→60dp），
 *   间距 8dp、字号 23sp、圆角、投影保持基准值——弹窗随屏宽放大但字号不变；
 * - >450dp：卡片封顶 416dp（方格 60dp），居中显示，投影留白自然变宽，适合平板。
 *
 * 高度只受「胶囊下缘 → 窗口底部」的预算约束：卡片顶边固定在胶囊下方
 * [WeekPickerGap]，顶部投影留白向上压进头部区域，不占预算。行数参与反推，
 * 2 行的短学期不会被按 4 行缩。矮窗放不下时整张卡片（含字号、圆角、投影）按
 * 同一比例缩小。
 *
 * [scrollable] 为 true 时高度已缩到 [WeekCellSizeMin] 仍放不下：卡片高度锁在
 * [maxCardHeight]，网格在卡片内部滚动——宁可滚动，也不压扁底行或裁掉内容。
 *
 * [visualScale] 只作用于字号、圆角、投影高度：宽度放大段恒为 1（字号不变），
 * 窄窗/矮窗的等比缩小段才小于 1。
 */
internal data class WeekPickerGeometry(
    val visualScale: Float,
    val cellSize: Dp,
    val cellSpace: Dp,
    val sidePadding: Dp,
    val topPadding: Dp,
    val bottomPadding: Dp,
    val shadowElevation: Dp,
    val cardCorner: Dp,
    val cellCorner: Dp,
    val scrollable: Boolean,
    val maxCardHeight: Dp,
)

/**
 * 按可用空间计算周数弹窗尺寸。两个输入都未知（0，首帧之前/预览）时回落到参考设计。
 *
 * [availableHeightBelowPillDp] 是胶囊下缘到窗口可用底部的距离（组合期已扣除状态栏、
 * 顶栏预留与底部导航栏让位）；函数内部再扣 [WeekPickerGap] 与投影最低余量。
 *
 * 宽度本身连最低留白都放不下时允许跌破 [WeekCellSizeMin]（横向没有补救空间，
 * 宁可小也不能溢出）；只有高度不足才触发下限 + 滚动。
 */
internal fun weekPickerGeometry(
    availableWidthDp: Float,
    availableHeightBelowPillDp: Float,
    rows: Int,
    shadowElevationBase: Dp = WeekPickerShadowElevation,
): WeekPickerGeometry {
    val referenceCell = WeekCellSizeBase.value
    val maxCell = WeekCellSizeMax.value
    val referenceSpace = WeekPickerCellSpace.value
    val rowCount = rows.coerceAtLeast(1)
    val edge = WeekPickerEdgeMargin.value
    val sideMin = WeekPickerSideMinPadding.value
    val baseCardWidth = 6f * referenceCell + 7f * referenceSpace
    val maxCardWidth = 6f * maxCell + 7f * referenceSpace

    // 宽度：≤450dp 时卡片始终占满「屏幕 − 两侧 17dp」；>450dp 封顶 416dp
    val cardWidthTarget = if (availableWidthDp > 0f) {
        (availableWidthDp - 2f * edge - 2f * sideMin).coerceIn(0f, maxCardWidth)
    } else {
        baseCardWidth
    }
    val widthScale = cardWidthTarget / baseCardWidth

    // 384dp 以下：所有 token 等比缩小；384–450dp：只放大方格，间距与字号保持基准值
    val baseCell: Float
    val baseSpace: Float
    if (cardWidthTarget <= baseCardWidth) {
        baseCell = referenceCell * widthScale
        baseSpace = referenceSpace * widthScale
    } else {
        baseCell = (cardWidthTarget - 7f * referenceSpace) / 6f
        baseSpace = referenceSpace
    }
    val baseCardHeight = rowCount * baseCell + (rowCount + 1) * baseSpace

    // 高度：只受胶囊下方可用空间约束，行数参与反推；放不下时整卡等比缩小
    val cardSpace = if (availableHeightBelowPillDp > 0f) {
        (availableHeightBelowPillDp - WeekPickerGap.value - WeekPickerShadowMinPadding.value)
            .coerceAtLeast(0f)
    } else {
        Float.MAX_VALUE
    }
    var heightScale = if (baseCardHeight > cardSpace) {
        (cardSpace / baseCardHeight).coerceIn(0f, 1f)
    } else {
        1f
    }
    // 可读下限只约束高度方向：宽度本身放不下时宁可更小，也绝不让卡片横向溢出
    val floorScale = if (baseCell > 0f) WeekCellSizeMin.value / baseCell else 0f
    val scrollable = baseCell >= WeekCellSizeMin.value && heightScale < floorScale
    if (scrollable) heightScale = floorScale

    val cellSize = baseCell * heightScale
    val cellSpace = baseSpace * heightScale
    val cardHeight = rowCount * cellSize + (rowCount + 1) * cellSpace
    val frameHeight = if (scrollable) cardSpace else cardHeight
    // 宽度放大段字号/圆角/投影不跟着涨；窄窗与矮窗的缩小段才等比缩
    val visualScale = widthScale.coerceAtMost(1f) * heightScale

    return WeekPickerGeometry(
        visualScale = visualScale,
        cellSize = cellSize.dp,
        cellSpace = cellSpace.dp,
        sidePadding = if (availableWidthDp > 0f) {
            ((availableWidthDp - 6f * cellSize - 7f * cellSpace) / 2f - edge)
                .coerceIn(0f, WeekPickerShadowPadding.value).dp
        } else {
            WeekPickerSideMinPadding
        },
        topPadding = WeekPickerShadowPadding,
        bottomPadding = if (availableHeightBelowPillDp > 0f) {
            (availableHeightBelowPillDp - WeekPickerGap.value - frameHeight)
                .coerceIn(0f, WeekPickerShadowBottomPadding.value).dp
        } else {
            WeekPickerShadowBottomPadding
        },
        shadowElevation = shadowElevationBase * visualScale,
        cardCorner = WeekPickerCardCorner * visualScale,
        cellCorner = WeekPickerCellCorner * visualScale,
        scrollable = scrollable,
        maxCardHeight = if (scrollable) cardSpace.dp else 0.dp,
    )
}

/**
 * 折叠态（fraction = 1）周数胶囊的左缘坐标：胶囊「结束侧」边缘距屏幕同侧边缘恒为 [endPadPx]，
 * 由胶囊实测宽度反推左缘位置。
 *
 * 宽度必须参与计算：折叠终点不能只用固定偏移量判定，否则不同字宽的周数
 * （如「第 9 周」与「第 10 周」实测宽度不同）会停在距屏幕右侧不同的距离上，甚至整体滑出屏幕。
 * RTL 下结束侧在左，轴对称处理。
 */
internal fun collapsedPillX(
    widthPx: Int,
    pillWidthPx: Int,
    endPadPx: Int,
    isRtl: Boolean,
): Float = if (isRtl) {
    endPadPx.toFloat()
} else {
    (widthPx - pillWidthPx - endPadPx).toFloat()
}

/**
 * 可折叠课表头部：顶栏行（编辑 | 周数胶囊 | 更多）+ 日期行 + 星期行；
 * 编辑态在日期行与星期行之间多一行导入 / 切换 / 设置动作，顶栏左右换成取消 / 保存。
 *
 * 顶栏右端的「更多」按钮（ic_more_circle）唤起 [PopupMenuPopup] 两项菜单：
 * 「设置」经 [onSettingsClick] 打开设置页、「课表外观」经 [onAppearanceClick]
 * 打开课表外观浮层；行点击即收起菜单并执行动作（两者只开页面/浮层，不同帧重写
 * 课表采样源）。菜单打开期间经 [onMenuExpandedChange] 报告 menuOpen 冻结折叠，
 * 网格甩动不再挪走锚点；材质与周数弹窗同源（hazeState 采样课表网格）。
 *
 * [collapseFraction] ∈ [0,1]：0 完全展开，1 完全折叠——
 * 顶栏行高度收缩为 0，其中的编辑/更多或取消/保存渐隐，日期行、编辑动作行与星期行自然上移，
 * 周数胶囊从中央平移到日期行右端（与日期同一行右对齐）。
 * 编辑动作行不随顶栏折叠消失；fraction 外置便于 @Preview 直接预览两态。
 *
 * [editing] / [editProgress]：编辑态仍复用本头部，不换成固定编辑栏。顶栏左右按钮按
 * [editProgress] 在编辑 / 更多与取消 / 保存之间交叉淡入淡出；动作行高度按
 * [EditActionBarHeight] × 进度展开 / 收拢。进度为 null（预览）时按 [editing] 取端点；
 * 宿主传与网格转场共用的同一份 [State]，保证高度、日期带与网格留白同帧联动。
 * 编辑态折叠、周数胶囊与背景 / Haze 行为与浏览态完全一致，周切换在编辑态同样可用。
 *
 * 星期行按 [daysPerWeek] 等分（5 或 7 列），与网格列硬对齐；
 * 7 天视图下多出周六/周日两列，高亮列仍由顶栏日期推导。
 * [onDaysPerWeekToggle] 非空时整行可点：点一下在 5 天 / 7 天视图间切换
 * （把「每周上课天数」从设置深处搬到课表首屏——7 天课表的学期结束日是周日，
 * 不先改回周五就无法从设置页切回 5 天，这个开关是那条退路）。
 *
 * [blurProgress] ∈ [0,1]（与日期带渐隐同步）：>0 时头部背景改为
 * Haze 背景模糊（叠在兜底色之上，简约高级为 surface、明快清新为 background），
 * 顶部最强、向下渐弱；同时驱动周数胶囊从扁平灰底过渡到半透明白 + 投影
 * （明快清新下胶囊恒为 surface 底，投影照旧随进度长出）。
 * 传 [State] 而非 Float：兜底色 / 胶囊底材 / 投影 / 玻璃 alpha 与 Haze Style 全在
 * 绘制期（或 Style 解析时）读它，滚动不触发重组；null（如 @Preview）视作 0，
 * 保持不透明背景。State 身份必须由宿主 remember 稳定持有。
 * [hazeState] 为 null 时同样保持不透明背景。
 *
 * [overImage]（课表页有背景图）：顶栏整体压在照片上，磨砂改为**常驻**——
 * 展开态按 [topBarBlurStyle] 取「顶部最强、向下渐弱」的渐变磨砂
 * （[ScheduleTopBarBlurStyle.Gradient]）或整块均匀模糊（[ScheduleTopBarBlurStyle.Uniform]，
 * 随折叠进度过渡回收起态的渐变），收起态恒为渐变磨砂，不再叠白/黑纱，
 * 改按 [TopBarBrightnessOverImage] 对采样背景做乘性亮度（浅色提亮 +15%、
 * 深色压暗 −15%，保留照片色彩对比、不发灰）；同时周数胶囊从第一帧就是收起态材质
 * （玻璃开关开着用玻璃，否则恒为 surface 白底 + 投影），不再有展开态的扁平灰底。
 * 深色页的周数选择弹窗随之把普通周数字换成课程卡教师/地点的近白墨——弹窗压在
 * 照片上同样深浅不可控，固定灰阶在深色玻璃/卡底上过暗。
 *
 * [tabTransition] 非 null 时启用转场冻结层（[transitionFreeze]）；此外，宿主通过
 * [LocalPageOverlayTransform] 注入设置页覆盖层视差状态（或经 [overlayTransitionState]
 * 传入本页自己的覆盖层状态）后，视差期间同样冻结。两种
 * transform 进行中整帧重放就位时录制的画面（含模糊输出），绕开 Haze 对转场中间态
 * 几何的重采样，杜绝快速切 tab / 开关设置页时顶栏闪出展开态的白/黑帧。
 *
 * [hazeState] 非空且玻璃材质开启时周数胶囊折叠终态改 Haze Glass 底 + Q弹按压放大——
 * 玻璃随 [blurProgress] 淡入接替实心底渐变（展开态的扁平灰底形态不变，见 WeekPill）；
 * null（默认，如 @Preview / 无采样源）维持原实心底 + pressFeedback。
 *
 * [style] 为个性化页「课表」分组的样式选择（默认 [ScheduleCardStyle.SimplePremium]）：
 * [ScheduleCardStyle.BrightFresh] 下页面底取 surface、展开态顶栏带取 background（与页面底
 * 互换），滚动时兜底色渐回页面底 surface；周数胶囊取 surface（两端同色）。Haze 与玻璃行为不变。
 *
 * [termStartWeekdayIndex]/[termEndWeekdayIndex] 非空时星期行的对应列绿（`freshColors.correct`）/红（`colorScheme.error`）：
 * 查看开学/结课所在周时由调用方传入该日期的星期下标（周一起始，与 [weekIndex] 同规则），
 * 与日期带的学期起止日标记上下对齐；起止日恰为「今天」时调用方传 null，
 * 让位给「今天/查看日」的蓝字高亮。
 */
@Composable
fun ScheduleHeader(
    collapseFraction: Float,
    date: Date,
    selectedWeek: Int,
    todayWeek: Int? = null,
    onWeekSelected: (Int) -> Unit,
    onEditClick: () -> Unit,
    onSettingsClick: () -> Unit,
    modifier: Modifier = Modifier,
    // 更多菜单第二项：打开课表外观浮层（个性化页「课表」分组的同名设置）
    onAppearanceClick: () -> Unit = {},
    blurProgress: State<Float>? = null,
    hazeState: HazeState? = null,
    weekRange: IntRange = 1..20,
    daysPerWeek: Int = 5,
    onDaysPerWeekToggle: (() -> Unit)? = null,
    onMenuExpandedChange: (Boolean) -> Unit = {},
    termStartWeekdayIndex: Int? = null,
    termEndWeekdayIndex: Int? = null,
    tabTransition: TabTransitionState? = null,
    // 本页自己的覆盖层转场状态（AI/教务网页的视差）：非空时优先于
    // [LocalPageOverlayTransform] 注入的外层状态，用于视差期间顶栏冻结
    overlayTransitionState: PageOverlayTransitionState? = null,
    style: ScheduleCardStyle = ScheduleCardStyle.SimplePremium,
    // 课表页背景图在场：顶栏常驻磨砂，周数胶囊常驻收起态材质（玻璃 / 白底 + 投影），
    // 见 [WeekPill]
    overImage: Boolean = false,
    // 背景图在场时顶栏展开态的模糊样式（渐变 / 均匀）；收起态恒为渐变，无背景图不生效
    topBarBlurStyle: ScheduleTopBarBlurStyle = ScheduleTopBarBlurStyle.Gradient,
    // 编辑态复用同一可折叠头部：顶栏按钮换成取消 / 保存，日期行与星期行之间展开
    // 导入 / 切换 / 设置三动作行；editProgress 与网格转场共用，驱动动作行高度与按钮交叉淡入淡出
    editing: Boolean = false,
    editProgress: State<Float>? = null,
    onCancelEdit: () -> Unit = {},
    onSaveEdit: () -> Unit = {},
    onImportSchedule: () -> Unit = {},
    onSwitchSchedule: () -> Unit = {},
    onScheduleSettings: () -> Unit = {},
) {
    val fraction = collapseFraction.coerceIn(0f, 1f)
    val iconAlpha = 1f - fraction
    val iconsEnabled = fraction < 0.5f
    // 编辑进度：null（预览）按 editing 取端点；非空时由宿主与网格共用同一条动画进度
    val editFraction = (editProgress?.value ?: if (editing) 1f else 0f).coerceIn(0f, 1f)
    val browseActionsEnabled = iconsEnabled && editFraction < 0.5f
    // 顶栏取消 / 保存随折叠禁用；中间三个编辑动作按钮不随顶栏折叠，收起后仍可点
    val editActionsEnabled = iconsEnabled && editing && editFraction > 0.5f
    val editBarActionsEnabled = editing && editFraction > 0.5f
    // 滚动进度只在绘制期读：兜底色、胶囊、Haze Style 块共用这一个读取口，组合期不读，
    // 渐隐窗口内滚动不重组（State 身份由宿主 remember 稳定持有）
    fun progress(): Float = (blurProgress?.value ?: 0f).coerceIn(0f, 1f)
    // Haze 效果只在进度跨过 0 时挂载 / 卸载：派生成布尔，组合期只在端点翻转一次。
    // 背景图在场时展开态就要磨砂（顶栏直接压在照片上），故恒为 true
    val hazeActive by remember(blurProgress, overImage) {
        derivedStateOf { overImage || progress() > 0f }
    }
    // 磨砂透明度：无背景图沿用「随滚动渐入」；有背景图时顶栏常驻磨砂，恒为满透明度。
    // remember 住的派生 State，Style 只按身份比较、逐帧变化不重建
    val hazeAlpha = remember(blurProgress, overImage) {
        derivedStateOf { if (overImage) 1f else progress() }
    }
    // 渐变底部强度：背景图 + 均匀模糊样式时展开态整块满强度（1），随折叠进度淡回
    // 收起态的渐变磨砂（0）；渐变样式 / 无背景图恒取默认 0（上实下虚）
    val hazeEndIntensity: State<Float>? = remember(
        blurProgress,
        overImage,
        topBarBlurStyle,
    ) {
        if (overImage && topBarBlurStyle == ScheduleTopBarBlurStyle.Uniform) {
            derivedStateOf { 1f - progress() }
        } else {
            null
        }
    }
    // 兜底色两端：展开端（进度 0）与页面底（进度 1）。简约高级 surface → background；
    // 明快清新页面底与顶栏带互换，展开端 background → 滚动端 surface。
    // 颜色在组合期取好，插值进度留到 draw 阶段读
    val dark = MaterialTheme.isDarkTheme
    // 背景图在场时顶栏的乘性亮度方向随主题：浅色提亮、深色压暗
    val overImageBrightness = if (dark) -TopBarBrightnessOverImage else TopBarBrightnessOverImage
    val pageBase = style.pageBackground()
    val bandBase = if (style == ScheduleCardStyle.BrightFresh) {
        MaterialTheme.colorScheme.background
    } else {
        MaterialTheme.colorScheme.surface
    }

    val calendar = remember(date) { Calendar.getInstance().apply { time = date } }
    val monthDay = stringResource(
        R.string.month_day_format,
        calendar.get(Calendar.MONTH) + 1,
        calendar.get(Calendar.DAY_OF_MONTH),
    )
    // Calendar 以周日为 1，转成周一起始的下标（周一 = 0）
    val weekIndex = (calendar.get(Calendar.DAY_OF_WEEK) + 5) % 7
    val weekdayNames = stringArrayResource(R.array.weekdays)
    // 列数只认资源里真有的星期名：7 天视图展示周一~周日，5 天视图只到周五
    val days = daysPerWeek.coerceIn(1, weekdayNames.size)
    // 星期行的列标签用单字简称资源（中文「周X」→「X」，英文 Mon/Tue/…），勿再对全名做字符串假设
    val weekdays = stringArrayResource(R.array.weekdays_short).take(days)
    // 标题读的是**真实日期的真实星期**：周末在 5 天视图下没有对应列（weekIndex ≥ days），
    // 也不能对截断后的 weekdays 取模——那会把周六/周日回绕成周一/周二
    val dateTitle = stringResource(R.string.date_title_format, monthDay, weekdayNames[weekIndex])
    // 无障碍文案：点整行是切换视图，读屏用户看不到"行可点"这回事，故显式说明
    val daysToggleDescription = stringResource(
        if (days == 7) R.string.cd_switch_to_5_days else R.string.cd_switch_to_7_days,
    )

    // 「返回本周」= 回到今周：学期前今周是第 0 周（当今周），学期中是当前周，
    // 学期后没有今周页（不显示）。查看的周与今周相同则按钮隐藏
    val showBackToCurrent = todayWeek != null && selectedWeek != todayWeek

    // 转场冻结层：就位帧（含模糊输出）录制于此，tab 转场/设置页视差期间整帧重放。
    // overlayTransform 只在组合期取引用；isTransforming 在绘制期读，禁止在组合期读
    val transitionFreezeLayer = rememberGraphicsLayer()
    val overlayTransform = overlayTransitionState ?: LocalPageOverlayTransform.current
    val hasFreezeSource = tabTransition != null || overlayTransform != null

    Layout(
        content = {
            // 1) 顶栏行：高度随折叠收缩，图标渐隐
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(TopBarHeight * (1f - fraction))
                    .clipToBounds()
                    // 水平留白必须在裁剪之内（clipToBounds 之后）：裁剪线随之外移到屏幕
                    // 边缘，按压放大 1.10 的左右外扩（64→70.4dp，各 3.2dp）才不会在按钮
                    // 外缘被裁成直边；垂直裁剪照旧——折叠时行高收缩，图标溢出部分仍被裁掉。
                    // 两种顺序的子项约束与本 Box 尺寸一致，按钮原位不动。
                    .padding(start = 12.dp, end = 12.dp),
            ) {
                // M3 按钮的涟漪在组件内部硬编码、调用侧置不了 null：本阶段只叠加按压反馈——
                // 按压源经 interactionSource 形参交给按钮，pressFeedback 追加在 modifier 链末尾
                // （最靠近按钮本体：缩放不裹挟外层 padding/alpha，还随折叠渐隐一起淡出）
                val editPress = remember { MutableInteractionSource() }
                IconButton(
                    onClick = onEditClick,
                    enabled = browseActionsEnabled,
                    interactionSource = editPress,
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        // 盒子从屏幕左缘铺起并铺满行高，热区随之扩大；内容居中，图标原位不动
                        .fillMaxHeight()
                        .padding(top = 8.dp, bottom = 8.dp)
                        .width(TopBarIconTouchWidth)
                        // 折叠渐隐与编辑态切换的模糊浮现分开两层：折叠只走 alpha，
                        // 与取消 / 保存互换时走 freshui 的透明度 + 模糊（不上浮不缩放）
                        .graphicsLayer { alpha = iconAlpha }
                        .blurRevealLayer(progress = { 1f - editFraction }, transform = false)
                        // 顶栏图标钮视觉尺寸小，按压放大单独调大到 1.10（不随全局默认）
                        .pressFeedback(editPress, CircleShape, scale = 1.10f),
                ) {
                    Icon(
                        imageVector = FreshIcons.CalendarEdit,
                        contentDescription = stringResource(R.string.cd_edit_schedule),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(30.dp)
                    )
                }
                // 编辑态左端「取消」：与编辑图标同一槽位、同款图标钮样式，随顶栏折叠一同渐隐
                if (editFraction > 0f) {
                    TopBarIconAction(
                        icon = FreshIcons.CalendarCancel,
                        contentDescription = stringResource(R.string.edit_cancel),
                        tint = MaterialTheme.colorScheme.error,
                        enabled = editActionsEnabled,
                        collapseAlpha = iconAlpha,
                        revealProgress = editFraction,
                        onClick = onCancelEdit,
                        modifier = Modifier.align(Alignment.CenterStart),
                    )
                }
                // 更多菜单（设置 / 课表外观）：菜单锚在按钮盒上，从按钮下缘右对齐长出。
                // 打开期间经 onMenuExpandedChange 报告 menuOpen 冻结折叠（同周数弹窗），
                // 网格甩动不再挪走锚点；行点击即收起并执行动作——两者只开设置页 / 外观
                // 浮层，不同帧重写课表采样源，弹层毛玻璃安全
                var moreMenuExpanded by remember { mutableStateOf(false) }
                fun setMoreMenu(expanded: Boolean) {
                    moreMenuExpanded = expanded
                    onMenuExpandedChange(expanded)
                }
                val morePress = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        // 同编辑按钮：热区铺到屏幕右缘，图标居中原位
                        .fillMaxHeight()
                        .padding(top = 8.dp, bottom = 8.dp)
                        .width(TopBarIconTouchWidth)
                        .graphicsLayer { alpha = iconAlpha }
                        .blurRevealLayer(progress = { 1f - editFraction }, transform = false),
                ) {
                    IconButton(
                        onClick = { setMoreMenu(true) },
                        enabled = browseActionsEnabled,
                        interactionSource = morePress,
                        modifier = Modifier
                            .fillMaxSize()
                            // 与编辑钮同规格：小按钮按压放大单独调大到 1.10（不随全局默认）
                            .pressFeedback(morePress, CircleShape, scale = 1.10f),
                    ) {
                        Icon(
                            imageVector = FreshIcons.MoreCircle,
                            contentDescription = stringResource(R.string.cd_more),
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    PopupMenuPopup(
                        expanded = moreMenuExpanded,
                        onDismiss = { setMoreMenu(false) },
                        sections = listOf(
                            PopupMenuSection(
                                items = listOf(
                                    PopupMenuItem(
                                        label = stringResource(R.string.settings_root_title),
                                        icon = FreshIcons.Settings,
                                        onClick = {
                                            setMoreMenu(false)
                                            onSettingsClick()
                                        },
                                    ),
                                    PopupMenuItem(
                                        label = stringResource(R.string.schedule_appearance),
                                        icon = FreshIcons.Color,
                                        onClick = {
                                            setMoreMenu(false)
                                            onAppearanceClick()
                                        },
                                    ),
                                ),
                            ),
                        ),
                        // 材质与周数弹窗同源：hazeState 采样课表网格（null 如预览退化为白卡）
                        hazeState = hazeState,
                        placement = MenuPlacement(
                            gravity = MenuGravity.BottomEnd,
                            // 菜单右缘对齐图标右缘：按钮盒 64dp、图标 30dp 居中各留 17dp
                            inset = 17.dp,
                        ),
                    )
                }
                // 编辑态右端「保存」：与更多图标同一槽位、同款图标钮样式，随顶栏折叠一同渐隐
                if (editFraction > 0f) {
                    TopBarIconAction(
                        icon = FreshIcons.CalendarCheckmark,
                        contentDescription = stringResource(R.string.edit_save),
                        tint = MaterialTheme.colorScheme.primary,
                        enabled = editActionsEnabled,
                        collapseAlpha = iconAlpha,
                        revealProgress = editFraction,
                        onClick = onSaveEdit,
                        modifier = Modifier.align(Alignment.CenterEnd),
                    )
                }
            }

            // 2) 日期行：左侧日期，右侧按需附带返回本周按钮（随图标一同渐隐）
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = HeaderEdgePadding,
                        top = 12.dp,
                        bottom = 12.dp,
                        end = 27.dp,
                    ),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 换周时日期文字交叉模糊：旧字模糊淡出、新字从模糊中聚焦（仅模糊，不上浮）
                BlurText(text = dateTitle) { text, textModifier ->
                    Text(
                        text = text,
                        modifier = textModifier,
                        style = FreshTextTokens.pageTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Spacer(Modifier.weight(1f))
                // 箭头方向只在按钮可见时更新：跳回今周后 selectedWeek == todayWeek，
                // 渐隐退场若沿用实时方向会当场翻面（左箭头变右箭头）
                val backLookingForward = todayWeek != null && selectedWeek > todayWeek
                var backLookingForwardShown by remember { mutableStateOf(backLookingForward) }
                if (showBackToCurrent) {
                    backLookingForwardShown = backLookingForward
                }
                // 模糊淡化出现/消失（BlurReveal，transform = false：仅透明度 + 模糊，
                // 不上浮不缩放——小图标按钮浮动会显得跳动）
                BlurReveal(visible = showBackToCurrent, transform = false) {
                    BackToCurrentButton(
                        // 箭头指向"回到本周"的方向：查看更后的周 → 左箭头往回，更前的周 → 右箭头往前
                        icon = if (backLookingForwardShown) {
                            FreshIcons.ArrowCircleLeft
                        } else {
                            FreshIcons.ArrowCircleRight
                        },
                        onClick = { todayWeek?.let(onWeekSelected) },
                        enabled = iconsEnabled,
                        alpha = iconAlpha,
                    )
                }
            }

            // 3) 编辑动作行：导入 / 切换 / 设置，位于日期行与星期行之间。
            //    高度随编辑进度展开 / 收拢，内层保持 64dp 实际高度再由外层裁剪，避免动画中途压扁；
            //    出现 / 消失走 freshui 的 blurRevealLayer（透明度 + 模糊，transform = false），
            //    进度与高度共用 editFraction，同帧起播同帧走完；
            //    该行不随顶栏折叠消失（顶栏折叠只收顶栏行，取消 / 保存随顶栏行渐隐）
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(
                        (EditActionBarHeight + EditActionsTopGap + EditActionsBottomGap) * editFraction,
                    )
                    .clipToBounds(),
            ) {
                // 浏览态整行高度为 0 时不挂动作内容：避免不可见按钮仍参与命中测试
                if (editFraction > 0f) {
                    ScheduleEditBar(
                        onImport = onImportSchedule,
                        onSwitchSchedule = onSwitchSchedule,
                        onScheduleSettings = onScheduleSettings,
                        enabled = editBarActionsEnabled,
                        // 上下留白做在动作行内侧：整行高度按 editFraction 展开 / 收拢，
                        // 内层保持完整高度再被外层裁剪，避免动画中途压扁；
                        // 模糊浮现只取透明度 + 模糊一档，小图标按钮不上浮不缩放
                        modifier = Modifier
                            .wrapContentHeight(Alignment.Top, unbounded = true)
                            .padding(top = EditActionsTopGap, bottom = EditActionsBottomGap)
                            .blurRevealLayer(progress = { editFraction }, transform = false),
                    )
                }
            }

            // 4) 星期行：按 daysPerWeek 等分（5/7 列），今天高亮（周起始下标与日期行一致）；
            //    传了 onDaysPerWeekToggle 时整行可点 → 5 天 / 7 天视图互切
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 10.dp, bottom = 7.dp)
                    .then(
                        if (onDaysPerWeekToggle != null) {
                            // 条件挂载 → 按压源也只在条件内创建（同 SheetCard 的写法）：
                            // pressFeedback 与 clickable 共用它，按压放大提亮取代涟漪
                            val press = remember { MutableInteractionSource() }
                            Modifier
                                // 本行没有 clip：反馈原位放最外侧，整行按下都有响应
                                .pressFeedback(press, RectangleShape)
                                .clickable(
                                    interactionSource = press,
                                    indication = null,
                                    onClick = onDaysPerWeekToggle,
                                )
                                .semantics { contentDescription = daysToggleDescription }
                                .padding(bottom = 3.dp)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                for (i in weekdays.indices) {
                    Text(
                        text = weekdays[i],
                        modifier = Modifier.weight(1f),
                        style = FreshTextTokens.calendarWeekday,
                        textAlign = TextAlign.Center,
                        // 学期起止日标记优先于「今天/查看日」高亮：与下方日期带的同日标记
                        // 同列同色（开始日绿、结束日红）；为今天时调用方已传 null，蓝字保留。
                        // 下标越界（5 天视图里开学/结课在周六日）时列不存在，自然不标
                        color = when {
                            i == termStartWeekdayIndex -> MaterialTheme.freshColors.correct
                            i == termEndWeekdayIndex -> MaterialTheme.colorScheme.error
                            i == weekIndex -> MaterialTheme.colorScheme.primary
                            else -> MaterialTheme.colorScheme.onSurface
                        },
                    )
                }
            }

            // 5) 周数胶囊：顶层 overlay，在两锚点间插值；模糊激活时材质同步变化
            // 始终可点（折叠态也要能打开周数菜单），图标仍随折叠禁用。
            // 「本周」高亮传今周：开学前今周是第 0 周，弹窗里没有 0 格 → 自然无高亮
            WeekPill(
                selectedWeek = selectedWeek,
                currentWeek = todayWeek,
                weekRange = weekRange,
                onWeekSelected = onWeekSelected,
                blurProgress = blurProgress,
                hazeState = hazeState,
                onMenuExpandedChange = onMenuExpandedChange,
                style = style,
                overImage = overImage,
            )
        },
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (hasFreezeSource) {
                    Modifier.transitionFreeze(transitionFreezeLayer) {
                        tabTransition?.isTransitioning == true ||
                            overlayTransform?.isTransforming == true
                    }
                } else {
                    Modifier
                },
            )
            // 兜底色随模糊进度由展开端色渐向页面底（简约高级 surface→background，
            // 明快清新 background→surface）：progress≈0 时与原不透明背景逐帧一致；
            // 模糊激活后，模糊输出盖不到的区域（跨多周跳转整块平移网格时的覆盖缺口、
            // progressive 渐弱到 0 的顶栏底缘）露出的就是这层兜底——对齐到下方页面基础底色
            // background，缺口才不会以亮一档的 surface 闪出白块（深色主题同理）。
            // 稳态下源图层满屏、兜底色完全被模糊盖住，此渐变对正常观感无影响
            // 颜色在组合期取好，进度在 draw 阶段读——滚动不触发重组
            .drawBehind {
                drawRect(lerp(bandBase, pageBase, progress()))
            }
            .then(
                if (hazeState != null && hazeActive) {
                    // 背景模糊画在兜底色之上、内容之下；opacity 随进度渐入实现无缝衔接。
                    // Haze 2 由库内负责源失效与几何对齐（旧 forceInvalidateOnPreDraw 已移除），
                    // 原先「源重画后强制重采样、杜绝快速切 tab 首帧空白」的诉求由库接管；
                    // 转场期另有 transitionFreeze 整帧重放兜底。Style 块内读进度 State，
                    // 进度变化只让效果重解析 + 重绘，不重建 Style、不重组顶栏
                    Modifier.hazeBlur(
                        input = hazeSources(hazeState),
                        style = hazeTopBarStyle(
                            radius = 25.dp,
                            opacity = hazeAlpha,
                            endIntensity = hazeEndIntensity,
                            brightness = if (overImage) overImageBrightness else 0f,
                        ),
                        // 被采样源是滚动的课表列：Quality 关降采样等于每帧全分辨率多趟重采样，
                        // Balanced（库默认档）采样量减半、半径仍是 25dp，观感不变
                        performanceMode = HazePerformanceMode.Balanced,
                    )
                } else {
                    Modifier
                },
            )
            .windowInsetsPadding(LocalStatusBarInsets.current),
    ) { measurables, constraints ->
        // 本 Layout 自身用了 fillMaxWidth → 收到的约束是 minWidth == maxWidth，
        // 若原样下发给子项，每个子项都会被撑满整屏（周数胶囊实测宽度也会变成屏宽，
        // 于是任何按「胶囊实际宽度」算出的定位全部失真）。故测量子项前清掉 minWidth：
        // 顶栏行/日期行/编辑动作行/星期行各自声明了 fillMaxWidth，仍是满宽；只有胶囊按内容收窄。
        val childConstraints = constraints.copy(minWidth = 0, minHeight = 0)
        val topBarPlaceable = measurables[0].measure(childConstraints)
        val datePlaceable = measurables[1].measure(childConstraints)
        val editBarPlaceable = measurables[2].measure(childConstraints)
        val weekdayPlaceable = measurables[3].measure(childConstraints)
        val pillPlaceable = measurables[4].measure(childConstraints)

        val width = constraints.maxWidth
        val totalHeight = topBarPlaceable.height + datePlaceable.height +
            editBarPlaceable.height + weekdayPlaceable.height

        // 胶囊位置：x 居中 → 右对齐，y 顶栏中心 → 日期行中心
        val pillWidth = pillPlaceable.width
        val pillHeight = pillPlaceable.height
        val endPad = PillEndPadding.roundToPx()
        val centerX = (width - pillWidth) / 2f
        // 折叠终点交给 collapsedPillX：由胶囊实测宽度反推，右缘距屏幕右侧恒为 PillEndPadding
        val endX = collapsedPillX(
            widthPx = width,
            pillWidthPx = pillWidth,
            endPadPx = endPad,
            isRtl = layoutDirection == LayoutDirection.Rtl,
        )
        val pillX = centerX + (endX - centerX) * fraction
        val topBarCenterY = TopBarHeight.roundToPx() / 2f
        val dateCenterY = topBarPlaceable.height + datePlaceable.height / 2f
        val pillCenterY = topBarCenterY + (dateCenterY - topBarCenterY) * fraction

        layout(width, totalHeight) {
            var y = 0
            topBarPlaceable.placeRelative(0, y)
            y += topBarPlaceable.height
            datePlaceable.placeRelative(0, y)
            y += datePlaceable.height
            editBarPlaceable.placeRelative(0, y)
            y += editBarPlaceable.height
            weekdayPlaceable.placeRelative(0, y)

            pillPlaceable.place(
                pillX.roundToInt(),
                (pillCenterY - pillHeight / 2f).roundToInt(),
            )
        }
    }
}

/**
 * 日期行右侧「返回本周」按钮：非本周时显示，点按触发 [onClick] 跳回本周。
 * [icon] 由调用方按方向给出（左箭头 = 从更后的周往回，右箭头 = 从更前的周往前）。
 * [alpha]/[enabled] 吃编辑/设置图标同款折叠渐隐值，上滑时随顶栏一同消失。
 */
@Composable
private fun BackToCurrentButton(
    icon: ImageVector,
    onClick: () -> Unit,
    enabled: Boolean,
    alpha: Float,
    modifier: Modifier = Modifier,
) {
    // 圆角只声明一次：按压反馈与 clip 共用同一形状，反馈范围与裁剪完全对齐
    val shape = RoundedCornerShape(6.dp)
    // 按压态的唯一来源：pressFeedback 与 clickable 共用（涟漪由按压反馈取代，故 clickable 不再要 Indication）
    val press = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .graphicsLayer { this.alpha = alpha }
            // 按压反馈插在 alpha 图层与 clip 之间：缩放/提亮发生在裁剪之前（clip 不影响点击输入），
            // 外层 alpha 照常生效 → 反馈随折叠与按钮一同渐隐
            .pressFeedback(press, shape)
            .clip(shape)
            .clickable(
                interactionSource = press,
                indication = null,
                enabled = enabled,
                onClick = onClick,
            )
            .padding(horizontal = 4.dp, vertical = 0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(
            text = stringResource(R.string.back_to_current_week),
            style = FreshTextTokens.calendarAction,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
        )
    }
}

/**
 * 顶栏图标动作（编辑态取消 / 保存）：与浏览态编辑 / 更多图标钮完全同款——
 * 64dp 热区宽、上下各 8dp 内距、30dp 图标、CircleShape 按压反馈与 1.10 倍放大；
 * [collapseAlpha] 负责随顶栏折叠渐隐，[revealProgress] 走 freshui 的模糊浮现
 * （透明度 + 模糊，不上浮不缩放）。
 *
 * 禁用态只画图标、不挂 IconButton：与浏览态图标钮同槽叠放，若保留 disabled 点击节点，
 * 它会留在图标钮上层参与命中测试，导致按钮点不动。
 */
@Composable
private fun TopBarIconAction(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    enabled: Boolean,
    collapseAlpha: Float,
    revealProgress: Float,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionModifier = modifier
        .fillMaxHeight()
        .padding(top = 8.dp, bottom = 8.dp)
        .width(TopBarIconTouchWidth)
        .graphicsLayer { this.alpha = collapseAlpha }
        .blurRevealLayer(progress = { revealProgress }, transform = false)
    if (enabled) {
        val press = remember { MutableInteractionSource() }
        IconButton(
            onClick = onClick,
            interactionSource = press,
            modifier = actionModifier.pressFeedback(press, CircleShape, scale = 1.10f),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
        }
    } else {
        Box(
            modifier = actionModifier,
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp),
            )
        }
    }
}

@Composable
private fun WeekPill(
    selectedWeek: Int,
    currentWeek: Int?,
    weekRange: IntRange,
    onWeekSelected: (Int) -> Unit,
    hazeState: HazeState? = null,
    modifier: Modifier = Modifier,
    blurProgress: State<Float>? = null,
    style: ScheduleCardStyle = ScheduleCardStyle.SimplePremium,
    onMenuExpandedChange: (Boolean) -> Unit = {},
    // 背景图在场：胶囊常驻收起态材质——玻璃（开关开着时）或 surface 白底 + 投影，
    // 不再随滚动从扁平灰底渐入
    overImage: Boolean = false,
) {
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        var menuExpanded by remember { mutableStateOf(false) }
        // 点选周后不立刻换周：换周会驱动 Pager 换页 / 整页换入，这一大帧会把 120ms 的
        // 退场动画整段吞掉。统一先把目标周记下来，退场播完再换周，相邻周与非相邻周手感一致。
        var pendingJumpWeek by remember { mutableStateOf<Int?>(null) }
        val latestOnWeekSelected by rememberUpdatedState(onWeekSelected)
        // 换周时胶囊宽度的目标：按与 Text 相同的 style / maxLines 实测新文字宽度（px）。
        // 首帧 Animatable 初值即目标，不做进场动画
        val weekText = stringResource(R.string.week_format, selectedWeek.coerceAtLeast(0))
        val textMeasurer = rememberTextMeasurer()
        val weekTextWidthPx = remember(textMeasurer, weekText) {
            textMeasurer.measure(
                text = weekText,
                style = FreshTextTokens.weekPill,
                maxLines = 1,
            ).size.width
        }
        // 换周时文字槽宽立即向新文字宽度收缩/张开（[Motion.FastMillis] 微交互节奏）：
        // 单段动画、不陪交叉模糊等到淡出末尾才补跳；连续切周从当前宽度续走，不重播不跳变
        val textSlotWidth = remember { Animatable(weekTextWidthPx.toFloat()) }
        LaunchedEffect(weekTextWidthPx) {
            textSlotWidth.animateTo(
                targetValue = weekTextWidthPx.toFloat(),
                animationSpec = tween(Motion.FastMillis, easing = Motion.Decelerate),
            )
        }
        // 尾部箭头随弹窗开合旋转：同一张 chevron 下箭头转 180° 当上箭头用，
        // 打开与关闭同走固定时长，转角读在 layer 内不触发重组
        val arrowRotation by animateFloatAsState(
            targetValue = if (menuExpanded) 180f else 0f,
            animationSpec = tween(WeekPillArrowRotateMillis, easing = Motion.Standard),
            label = "weekPillArrow",
        )
        // 进出场动画（果冻曲线 + 整卡首尾淡入淡出 + 分层淡入 + 尾淡兜底，与弹出菜单族
        // 同一套 motion）：收起动画期间 motion.shown 保持 Popup 在场
        val motion = rememberPopupMotion(
            expanded = menuExpanded,
            onExitFinished = {
                pendingJumpWeek?.let { week ->
                    pendingJumpWeek = null
                    latestOnWeekSelected(week)
                }
            },
            // 起始缩放 0.5：半尺寸小卡收在胶囊正下方，从胶囊中心「涌出」的读感才够强
            // （胶囊中心距卡片顶边仅 36dp，默认 0.8 的锚点差肉眼不可辨）
            enterStartScale = 0.5f,
        )

        fun closeMenu() {
            menuExpanded = false
            onMenuExpandedChange(false)
        }

        // 弹窗尺寸随宿主窗口自适应（见 weekPickerGeometry）：≤384dp 等比缩小；
        // 384–450dp 卡片铺满两侧 17dp、只放大方格；>450dp 封顶 416dp 卡片。
        // 高度预算只算「胶囊下缘 → 窗口底部」：扣掉状态栏让位、胶囊下缘预留
        // 与底部导航栏让位后，再交给几何函数扣固定间距；顶部投影留白向上压进头部区域，
        // 不占这份预算。多窗口/分屏下 containerDpSize 是当前窗口而非整块屏幕，与定位一致
        val windowSizeDp = LocalWindowInfo.current.containerDpSize
        val availableWidthDp = windowSizeDp.width.value
        val availableHeightBelowPillDp =
            (windowSizeDp.height - LocalStatusBarHeight.current - WeekPickerPillBottomReserve -
                LocalNavigationBarHeight.current).value
        val weekRows = ((weekRange.last - weekRange.first + 1 + 5) / 6).coerceAtLeast(1)
        // 投影按有效材质分档：玻璃 / 磨砂用更重的参考值，普通材质保持原值
        val pickerShadowElevation = if (activeMaterialMode(hazeState) != MaterialMode.Plain) {
            WeekPickerGlassShadowElevation
        } else {
            WeekPickerShadowElevation
        }
        val geometry = remember(
            availableWidthDp,
            availableHeightBelowPillDp,
            weekRows,
            pickerShadowElevation,
        ) {
            weekPickerGeometry(
                availableWidthDp = availableWidthDp,
                availableHeightBelowPillDp = availableHeightBelowPillDp,
                rows = weekRows,
                shadowElevationBase = pickerShadowElevation,
            )
        }

        // 按压态的唯一来源：glassPressFeedback 与 clickable 共用（涟漪由按压反馈取代，故 clickable 不再要 Indication）
        val pressInteraction = remember { MutableInteractionSource() }
        // 有效材质：有采样状态且当前材质为玻璃 / 磨砂时走材质底材（形状 / 投影 / 染色同口径）；
        // 指尖光斑、Q弹按压与周数弹窗的液态形变回弹三材质共用（边光仅玻璃 / 磨砂）
        val material = activeMaterialMode(hazeState)
        val useMaterial = material != MaterialMode.Plain
        // 滚动进度只在绘制期读；null 视作 0（预览 / 无进度宿主）。
        // 背景图在场时直接取 1：底材、投影与玻璃 alpha 全都停在「收起态」——展开态压在
        // 照片上，原扁平灰底会糊成一块；玻璃关闭时同样恒为 surface，不再有灰→白过渡
        fun pillProgress(): Float =
            if (overImage) 1f else (blurProgress?.value ?: 0f).coerceIn(0f, 1f)
        // 底材两端色与玻璃染色随主题在组合期取好（DrawScope 读不了组合上下文），
        // 插值进度留到 draw 阶段。明快清新展开端也取 surface（两端同色 → 胶囊恒为 surface 底）
        val pillSurface = MaterialTheme.colorScheme.surface
        val pillBackground = if (style == ScheduleCardStyle.BrightFresh) {
            pillSurface
        } else {
            MaterialTheme.colorScheme.background
        }
        // 三材质共用同一胶囊形状：kyant Capsule（Glass 轮廓精确裁切 + 光学圆弧近似）
        val pillShape = PillShape
        // 液态：按住时光斑亮在指尖、松手扩散（按钮类只上光斑，不做形变——尺寸小，
        // 形变会读作抖动）。三材质共用
        val liquid = rememberLiquidGlassState()
        // 胶囊 = 按压反馈 + 柔影 + 手势 + 内容；底材单独拆成底层子 Box——玻璃要随
        // blurProgress 淡入，只有独立子图层才能只淡玻璃底、不牵连文字内容
        //（graphicsLayer 若放在同一链上，alpha 会连子内容一起淡掉）
        Box(
            modifier = Modifier
                .height(WeekPillHeight)
                // 按压反馈：三材质共用官方 Q弹按压放大（软弹簧果冻过冲 + 沿轮廓加色提亮，
                // 封装见 effect/HazeGlass + motion）；两态同取 1.10。
                // 接在带 clip 的图层之前，投影随组件一起放大
                .glassPressFeedback(
                    interactionSource = pressInteraction,
                    shape = pillShape,
                    liquid = liquid,
                )
                // 投影随模糊进度长出；graphicsLayer 在 draw 阶段读进度 State，不引发重组
                .graphicsLayer {
                    shape = pillShape
                    clip = true
                    shadowElevation = 45.dp.toPx() * pillProgress()
                    spotShadowColor = Color.Black.copy(alpha = 0.2f)
                }
                .clickable(
                    interactionSource = pressInteraction,
                    indication = null,
                    onClick = {
                        // 新一轮交互作废上一次尚未落地的延后换周
                        pendingJumpWeek = null
                        menuExpanded = true
                        onMenuExpandedChange(true)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            // 底材层：扁平灰底 → surface 的原渐变原样保留（玻璃模式也不改终点；明快清新两端
            // 同色）——玻璃在不透明底材上按进度淡入，中段是两张不透明图像的干净叠化，
            // 不会有半透明底透出原始网格的发暗感。
            // 底材插值与玻璃 alpha 都在 draw 阶段读进度，滚动期间零重组
            Box(
                Modifier
                    .matchParentSize()
                    .drawBehind {
                        drawRect(lerp(pillBackground, pillSurface, pillProgress()))
                    }
                    .then(
                        if (useMaterial) {
                            Modifier
                                .graphicsLayer { alpha = pillProgress() }
                                .glassSurface(
                                    shape = pillShape,
                                    containerColor = pillSurface,
                                    state = hazeState,
                                    // 采样透明区补本页页面底（BrightFresh 为 surface，
                                    // 简约高级为 background）：不补则玻璃整块透明、染色不可见
                                    baseColor = pillBackground,
                                    // 指尖光斑：位置与强度都从同一颗按压源来（绘制期读）
                                    lightOrigin = { liquid.light },
                                    spotStrength = { liquid.pressProgress },
                                    spotSpread = { liquid.spotSpread },
                                )
                        } else {
                            // 普通材质：底材保留 drawBehind 原渐变，不覆盖底色；边光仅玻璃 /
                            // 磨砂（此处隐藏），指尖光斑三材质共用（透明底只跳过实心背景，光色仍取 pillSurface）
                            Modifier.glassSurface(
                                shape = pillShape,
                                containerColor = pillSurface.copy(alpha = 0f),
                                state = null,
                                lightOrigin = { liquid.light },
                                spotStrength = { liquid.pressProgress },
                                spotSpread = { liquid.spotSpread },
                            )
                        },
                    ),
            )
            Row(
                modifier = Modifier.padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 换周时周数文字交叉模糊：旧字模糊淡出、新字从模糊中聚焦（仅模糊，不上浮）；
                // 文字槽宽同步向新实测宽度做 150ms 伸缩，交叉期间两条文字在槽内居中重合，
                // 宽度变化只由这一条动画表达（BlurText 的「取两条较大宽度」被固定槽约束收编）
                BlurText(
                    // 学期前有多页「第 0 周」（原始周号 ≤ 0：今周~开学前一周），胶囊一律显示「第 0 周」
                    text = weekText,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.layout { measurable, constraints ->
                        // 槽宽在 layout 期读动画值：逐帧推进只重测量、不触发重组；
                        // 固定约束下发，过渡态两条文字同宽，落点恒为 0
                        val slot = textSlotWidth.value.roundToInt()
                        val placeable = measurable.measure(
                            constraints.copy(minWidth = slot, maxWidth = slot),
                        )
                        layout(slot, placeable.height) { placeable.place(0, 0) }
                    },
                ) { text, textModifier ->
                    Text(
                        text = text,
                        modifier = textModifier,
                        style = FreshTextTokens.weekPill,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.width(4.dp))
                Icon(
                    imageVector = FreshIcons.ChevronDown,
                    contentDescription = null,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { rotationZ = arrowRotation },
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
        }

        // 屏幕水平居中 + 垂直固定：卡片顶部落在胶囊底部下方 WeekPickerGap（展开/折叠态一致）。
        // DropdownMenu 的位置策略锚定胶囊左缘无法满足居中，故用自定义定位器。
        // 窗口含投影留白（顶部/左右/底部都按可用空间分配），定位按窗口计算需将其扣除：
        // 卡片顶部仍落在胶囊底部下方 WeekPickerGap
        val density = LocalDensity.current
        val gapPx = with(density) { (WeekPickerGap - geometry.topPadding).roundToPx() }
        val sidePaddingPx = with(density) { geometry.sidePadding.toPx() }
        val topPaddingPx = with(density) { geometry.topPadding.toPx() }
        // 缩放锚点跟随胶囊实际位置：定位回调存下「弹层落位 + 胶囊实际中心」快照
        // （胶囊会随头部展开/折叠移动，常量推算的固定锚点会脱靶），锚点在 draw 阶段
        // 读快照实时跟随——胶囊动到哪，锚点跟到哪
        val anchorSnapshot = remember { mutableStateOf(PopupAnchorSnapshot.Zero) }
        val positionProvider = remember(gapPx) {
            object : PopupPositionProvider {
                override fun calculatePosition(
                    anchorBounds: IntRect,
                    windowSize: IntSize,
                    layoutDirection: LayoutDirection,
                    popupContentSize: IntSize,
                ): IntOffset {
                    // 尺寸预算已保证放得下；clamp 是 dp→px 取整 / insets 抖动的兜底，
                    // 避免窗口贴出屏幕底部后被系统裁切
                    val offset = IntOffset(
                        x = (windowSize.width - popupContentSize.width) / 2,
                        y = (anchorBounds.bottom + gapPx).coerceIn(
                            minimumValue = 0,
                            maximumValue = (windowSize.height - popupContentSize.height)
                                .coerceAtLeast(0),
                        ),
                    )
                    // anchorBounds 即胶囊自身的窗口坐标（本 Popup 挂在胶囊容器上）
                    anchorSnapshot.value = PopupAnchorSnapshot(
                        contentOffset = offset,
                        pillCenter = anchorBounds.center,
                    )
                    return offset
                }
            }
        }

        // 开关动画与菜单族同款（rememberPopupMotion）：果冻曲线 + 只淡内容行 + 尾淡兜底；
        // 缩放锚点跟随胶囊实际中心（见上方 anchorSnapshot），收起播完才移除 Popup。
        // 液态（与菜单卡同一套：按住鼓起 + 拖拽形变 + 指尖光斑跟手）门控也在这一档：
        // 只在「在场且展开」时挂，退场那一帧立即清零——它占独立图层，
        // 与 popupMotionScale 的缩放各占一层，否则「边退边歪」。三材质共用，不按材质门控
        val pickerLiquidEnabled = motion.shown && menuExpanded
        val pickerLiquid = rememberLiquidGlassState(enabled = pickerLiquidEnabled)
        if (motion.shown) {
            Popup(
                onDismissRequest = { closeMenu() },
                popupPositionProvider = positionProvider,
                // focusable：返回键收起；dismissOnClickOutside 默认开启
                properties = PopupProperties(focusable = true),
            ) {
                WeekPickerCardShell(
                    selectedWeek = selectedWeek,
                    currentWeek = currentWeek,
                    weekRange = weekRange,
                    overImage = overImage,
                    hazeState = hazeState,
                    geometry = geometry,
                    liquid = pickerLiquid,
                    liquidEnabled = pickerLiquidEnabled,
                    blurOrigin = { size ->
                        // 胶囊中心在卡面坐标下的位置（扣一圈投影留白），随快照实时跟随
                        TransformOrigin(
                            pivotFractionX =
                                (anchorSnapshot.value.pillCenter.x -
                                    anchorSnapshot.value.contentOffset.x - sidePaddingPx) /
                                size.width.coerceAtLeast(1f),
                            pivotFractionY =
                                (anchorSnapshot.value.pillCenter.y -
                                    anchorSnapshot.value.contentOffset.y - topPaddingPx) /
                                size.height.coerceAtLeast(1f),
                        )
                    },
                    blurScale = motion::blurScale,
                    contentAlpha = { motion.contentAlpha.value },
                    blurProgress = motion::blurProgress,
                    // 排在外壳 padding/裁剪/投影/毛玻璃之外：整卡一起缩放（含退场尾淡），
                    // 缩放锚点 = 胶囊实际中心（在卡片上方、窗口外 → 负分数锚点），
                    // 卡片从胶囊中心向下「长」出来，胶囊移动时锚点随快照实时跟随
                    modifier = Modifier.popupMotionScale(
                        motion,
                        origin = { size ->
                            TransformOrigin(
                                pivotFractionX =
                                    (anchorSnapshot.value.pillCenter.x -
                                        anchorSnapshot.value.contentOffset.x) /
                                    size.width.coerceAtLeast(1f),
                                pivotFractionY =
                                    (anchorSnapshot.value.pillCenter.y -
                                        anchorSnapshot.value.contentOffset.y) /
                                    size.height.coerceAtLeast(1f),
                            )
                        },
                    ),
                    onWeekSelected = { week ->
                        // 所有周次都延后到退场播完（onExitFinished）再落地，避免换周帧
                        // 与退场同帧；点当前周也会先播完退场再写回同值（无副作用）
                        pendingJumpWeek = week
                        closeMenu()
                    },
                    // 投影留白区的点按 = 点卡片外：走与 dismissOnClickOutside 相同的收起路径
                    onDismiss = { closeMenu() },
                )
            }
        }
    }
}


@Composable
private fun WeekPickerCard(
    selectedWeek: Int,
    currentWeek: Int?,
    weekRange: IntRange,
    overImage: Boolean,
    geometry: WeekPickerGeometry,
    onWeekSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val weeks = remember(weekRange) { weekRange.toList() }
    val cellShape = remember(geometry.cellCorner) { RoundedRectangle(geometry.cellCorner) }
    // 字号/行高仍只来自 token：等比缩放形态由 TextTokens 提供（业务代码不碰裸字号）
    val numberStyle = remember(geometry.visualScale) {
        FreshTextTokens.weekGridNumberScaled(geometry.visualScale)
    }
    // 深色 + 背景图：普通周数字改取课程卡教师/地点同款近白墨（onSurface 75%，系数与
    // CourseCard 同源）——弹窗压在照片上深浅不可控，固定灰阶在深色玻璃/卡底上过暗；
    // 选中格、本周格仍走各自语义色（白字 / 主题色）区分状态
    val dark = MaterialTheme.isDarkTheme
    val colors = MaterialTheme.colorScheme
    val plainNumberColor = if (overImage && dark) {
        colors.onSurface.copy(alpha = CardFrostSecondaryInkAlphaDark)
    } else {
        colors.onSurfaceVariant
    }
    // 矮到连可读下限都放不下时：卡片高度锁在预算内、网格内部滚动，绝不靠压缩底行硬塞
    val scrollModifier = if (geometry.scrollable) {
        Modifier
            .heightIn(max = geometry.maxCardHeight)
            .verticalScroll(rememberScrollState())
    } else {
        Modifier
    }
    // 按住拖动选周：与菜单同一套原语（pressDragSelect）。key 直接用周数，
    // 方格把坐标与按压源登记进来——按下某周后滑到别的周，高亮跟手，松手即跳周
    val dragTargets = rememberPressDragTargets()

    Column(
        modifier = modifier
            .then(scrollModifier)
            .padding(horizontal = geometry.cellSpace, vertical = geometry.cellSpace)
            // 网格自身的坐标是命中换算基准（方格 → 网格，见 PressDragTargets.targetAt）
            .onGloballyPositioned { dragTargets.placeContainer(it) }
            .pressDragSelect(
                targets = dragTargets,
                onSelect = { week -> onWeekSelected(week) },
                // 网格可滚（矮屏）时拖动就是滚动：跨格跟踪与滚动是同一个手势，二选一
                canStart = { !geometry.scrollable },
            ),
        verticalArrangement = Arrangement.spacedBy(geometry.cellSpace),
    ) {
        weeks.chunked(6).forEach { rowWeeks ->
            Row(horizontalArrangement = Arrangement.spacedBy(geometry.cellSpace)) {
                rowWeeks.forEach { week ->
                    WeekCell(
                        week = week,
                        selected = week == selectedWeek,
                        isCurrent = week == currentWeek,
                        size = geometry.cellSize,
                        shape = cellShape,
                        numberStyle = numberStyle,
                        plainNumberColor = plainNumberColor,
                        targets = dragTargets,
                        onClick = { onWeekSelected(week) },
                    )
                }
            }
        }
    }
}

/**
 * 弹窗卡片外壳：[PopupGlassCard] 共享配方（投影 / 毛玻璃 / 分层动画契约都在那里，
 * 圆角、投影都随 [WeekPickerGeometry.visualScale] 等比缩放）+ 周数网格内容；四周透明留白
 * （顶部固定 [WeekPickerShadowPadding]，左右/底部按剩余空间分配）容纳投影，
 * 避免被 Popup 窗口边界裁剪。
 * 材质与菜单卡同源：开启「更高级的玻璃材质」（API 31+）且 [hazeState] 非空时白底之上
 * 叠 haze-glass 玻璃，磨砂走高斯模糊 + 同染色，普通为白卡（材质底材三态；液态形变回弹等
 * 效果三材质共用、边光仅玻璃 / 磨砂）。玻璃 / 磨砂都跨 Popup 窗口采样课表网格 hazeSource。
 */
@Composable
private fun WeekPickerCardShell(
    selectedWeek: Int,
    currentWeek: Int?,
    weekRange: IntRange,
    overImage: Boolean,
    hazeState: HazeState?,
    geometry: WeekPickerGeometry,
    liquid: LiquidGlassState?,
    liquidEnabled: Boolean,
    blurOrigin: (Size) -> TransformOrigin,
    blurScale: () -> Float,
    contentAlpha: () -> Float,
    blurProgress: () -> Float,
    onWeekSelected: (Int) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cardShape = remember(geometry.cardCorner) { RoundedRectangle(geometry.cardCorner) }
    // 液态形变采样补偿：只在液态启用期生效（退场 / 收起那一帧与外侧变形层同门控退回恒等）
    val glassLiquid = liquid?.takeIf { liquidEnabled }
    // 玻璃材质（开关 + API 31+ 门控）：与菜单卡同一配方、同一档更深模糊（10dp）；
    // 形状跟卡补偿的圆角逐帧取卡圆角 × s（cornerScale = 弹层缩放 × 液态形变两轴均值，
    // 与 PopupGlassCard 的采样补偿同源），玻璃轮廓贴住变形后的卡缘
    val glassCornerScale = rememberGlassCornerScale(blurScale, glassLiquid)
    // 只构造玻璃配方；磨砂由 PopupGlassCard 用磨砂卡样式（普通高斯模糊 + 同染色）渲染，
    // 普通材质则不挂 Haze 节点。指尖光斑 / 液态形变三材质共用（边光仅玻璃 / 磨砂），由 PopupGlassCard 统一挂载
    val glassStyle = if (activeMaterialMode(hazeState) == MaterialMode.Glass) {
        hazeGlassStyle(
            blurRadius = HazeGlassCardBlurRadius,
            shape = cardShape,
            cornerScale = glassCornerScale,
        )
    } else {
        null
    }
    // 三个 lambda 只在绘制阶段读状态（不重组）；remember 钉住实例，避免每次重组让
    // HazeGlassOutline 的高光层参数变化而白掉一次重绘
    val lightOrigin = remember(liquid) { liquid?.let { state -> { state.light } } }
    val spotStrength = remember(liquid) { liquid?.let { state -> { state.pressProgress } } }
    val spotSpread = remember(liquid) { liquid?.let { state -> { state.spotSpread } } }
    Box(modifier = modifier) {
        // 留白层的点按语义等同「点卡片外」→ 收起弹窗：顶部 64dp 留白会盖住胶囊下半，
        // 不接住点击就是「点了没反应」的死区（窗口无法把点击穿透给下层窗口）
        Box(
            Modifier
                .matchParentSize()
                .pointerInput(Unit) { detectTapGestures { onDismiss() } },
        )
        PopupGlassCard(
            shape = cardShape,
            shadowElevation = geometry.shadowElevation,
            spotShadowColor = Color.Black.copy(alpha = 0.2f),
            hazeState = hazeState,
            glassStyle = glassStyle,
            // 投影留白垫在缩放图层之内、卡壳之外（裁切线 = Popup 窗口边缘）：顶部固定、
            // 左右/底部为剩余空间——投影高度也随 scale 缩，留白比例在任何尺寸下都成立；
            // 没有这层留白投影会整体画在窗口外被裁掉，卡片落位也会偏移（gapPx 按窗口含留白反推）
            modifier = Modifier
                // 液态变形层：在投影留白之外（padding 之前）、进出场缩放图层之内，
                // 整卡（含柔影）一起变形。contentOffset 交出手势节点（周数网格）在本图层
                // 里的偏移——留白不补，绕出来的锚点会比指尖偏一圈（顶部 64dp 最明显）
                .liquidGlassLayer(
                    state = liquid,
                    enabled = liquidEnabled,
                    contentOffset = DpOffset(geometry.sidePadding, geometry.topPadding),
                )                .padding(
                    start = geometry.sidePadding,
                    top = geometry.topPadding,
                    end = geometry.sidePadding,
                    bottom = geometry.bottomPadding,
                )
                // 卡片区域兜住点击：卡内空白/格间距的点击被吞掉，不冒泡到留白层收起弹窗；
                // 方格点击仍由子级优先处理（子级 click 先消费 down，本层不会触发）
                .pointerInput(Unit) { detectTapGestures { /* 卡内空白点按：吞掉 */ } },
            blurOrigin = blurOrigin,
            blurScale = blurScale,
            contentAlpha = contentAlpha,
            blurProgress = blurProgress,
            // 每个 lambda 都在绘制阶段才读状态（不重组）：指尖位置 / 光斑强度 / 松手扩散
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            // 液态形变采样补偿（与外侧 liquidGlassLayer 同门控）：拖拽变形时玻璃仍与真实背景 1:1
            liquid = glassLiquid,
            // 周数网格按内容自适应宽度，不吃外壳最小约束（与原壳行为一致）
            propagateMinConstraints = false,
        ) {
            WeekPickerCard(
                selectedWeek = selectedWeek,
                currentWeek = currentWeek,
                weekRange = weekRange,
                overImage = overImage,
                geometry = geometry,
                onWeekSelected = onWeekSelected,
                // 手势挂在周数网格（卡片内容区）上：投影留白上的按下是「点外收起」，
                // 不该起液态；只观察不消费，方格点击 / 长按 / 网格滚动照常
                modifier = Modifier.liquidGlassGesture(liquid, enabled = liquidEnabled),
            )
        }
    }
}

/**
 * 弹层锚点快照：弹层内容的窗口落位 + 胶囊实际窗口中心（均窗口坐标）。
 * 由 Popup 定位回调在每次布局时写入，缩放锚点（含毛玻璃反向缩放）在 draw 阶段读取——
 * 胶囊随头部展开/折叠移动时，锚点与弹层同步跟随，零重组。
 */
private data class PopupAnchorSnapshot(
    val contentOffset: IntOffset,
    val pillCenter: IntOffset,
) {
    companion object {
        val Zero = PopupAnchorSnapshot(IntOffset.Zero, IntOffset.Zero)
    }
}

/**
 * 周数网格中的一格：方形圆角（随 scale 缩放）；选中态主色底白字，本周（未选中）浅蓝底蓝字；
 * 普通格数字色由调用方经 [plainNumberColor] 下发（深色 + 背景图取课程卡教师/地点近白墨）。
 *
 * 按压源由 [PressDragTargets] 按周数持有（不是格内 remember）：同一次按住里网格层的
 * 跨格跟踪要能代它补发 Press / Cancel，所以 pressFeedback 与 clickable 必须共用这个源。
 */
@Composable
private fun WeekCell(
    week: Int,
    selected: Boolean,
    isCurrent: Boolean,
    size: Dp,
    shape: Shape,
    numberStyle: TextStyle,
    plainNumberColor: Color,
    targets: PressDragTargets,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val description = stringResource(R.string.week_format, week)
    // 按压态的唯一来源：pressFeedback 与 clickable 共用（涟漪由按压反馈取代，故 clickable 不再要 Indication）
    val press = targets.sourceOf(week)
    Box(
        modifier = Modifier
            .size(size)
            // 坐标取未缩放的那一档（必须在 pressFeedback 的图层之外），
            // 拖动划过时命中框不会随按压放大而抖动
            .onGloballyPositioned { targets.placeTarget(week, it) }
            // 按压反馈接在 clip 之前：缩放/提亮作用于整格，圆角裁剪在其内侧
            .pressFeedback(press, shape)
            .clip(shape)
            .background(
                when {
                    selected -> colors.primary
                    isCurrent -> colors.primaryContainer
                    else -> MaterialTheme.colorScheme.onPrimaryContainer
                },
            )
            .semantics { contentDescription = description }
            .clickable(interactionSource = press, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = week.toString(),
            style = numberStyle.copy(
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            ),
            color = when {
                selected -> colors.onPrimary
                isCurrent -> colors.primary
                else -> plainNumberColor
            },
        )
    }
}

@Preview(showBackground = true, name = "展开态")
@Composable
private fun ScheduleHeaderExpandedPreview() {
    FreshTheme {
        ScheduleHeader(
            collapseFraction = 0f,
            date = previewDate(),
            selectedWeek = 2,
            onWeekSelected = {},
            onEditClick = {},
            onSettingsClick = {},
        )
    }
}

@Preview(showBackground = true, name = "编辑态展开")
@Composable
private fun ScheduleHeaderEditingPreview() {
    FreshTheme {
        ScheduleHeader(
            collapseFraction = 0f,
            date = previewDate(),
            selectedWeek = 2,
            onWeekSelected = {},
            onEditClick = {},
            onSettingsClick = {},
            editing = true,
            editProgress = remember { mutableStateOf(1f) },
        )
    }
}

@Preview(showBackground = true, name = "折叠态")
@Composable
private fun ScheduleHeaderCollapsedPreview() {
    FreshTheme {
        ScheduleHeader(
            collapseFraction = 1f,
            date = previewDate(),
            selectedWeek = 2,
            onWeekSelected = {},
            onEditClick = {},
            onSettingsClick = {},
        )
    }
}

/** 7 天视图：星期行七等分（含周六/周日），与 7 列网格对齐 */
@Preview(showBackground = true, name = "展开态 · 7 天", widthDp = 411)
@Composable
private fun ScheduleHeaderSevenDayPreview() {
    FreshTheme {
        ScheduleHeader(
            collapseFraction = 0f,
            date = previewDate(),
            selectedWeek = 2,
            onWeekSelected = {},
            onEditClick = {},
            onSettingsClick = {},
            daysPerWeek = 7,
        )
    }
}

// 2026-03-10 周二
private fun previewDate(): Date =
    Calendar.getInstance().apply { set(2026, Calendar.MARCH, 10) }.time
