package com.fangyi.classpp.widget

import android.content.Intent
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.ColorFilter
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.Text
import com.fangyi.classpp.MainActivity
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.TimeText
import com.fangyi.classpp.ui.theme.WidgetColors
import com.fangyi.classpp.ui.theme.fixedColorProvider
import com.fangyi.classpp.ui.theme.widgetCountdownStyle
import com.fangyi.classpp.ui.theme.widgetCourseMetaStyle
import com.fangyi.classpp.ui.theme.widgetCourseTitleStyle
import com.fangyi.classpp.ui.theme.widgetTextStyles

/**
 * 「今日课程」组件（4×2）的 Glance 布局。
 *
 * 视觉与 `ui/components/CourseInfoCard.kt` 同一套：左侧课程色竖条 4dp（距行卡左 8dp）+ 10dp
 * 间距 + 文字列（课程名 / 时间 · 地点）。取色随小组件样式（设置 → 小部件「样式」）：
 * - 「简约高级」：组件底 `background` 单层圆角卡面（小米系 24dp、其余 20dp），课程行恒为
 *   `surface` 行卡（正在上课也不换底），标题 `onSurface`、时间 / 地点 `secondaryText`；
 * - 「明快清新」：组件底 `surface`，课程行卡 = 当前板课程色 15% 预混到 `surface`（同课表页
 *   课程卡），标题 = 反板课程色同比压暗一档、时间 / 地点 = 当前板课程色，补白卡取页面灰
 *   `background`；
 * - 两种样式下当前节都在卡片**外侧**画 2dp 课程色外描边、竖条用课程色，行尾追加课程色的
 *   「XX 分钟后」倒计时。
 * 行卡底 / 课程名 / 时间·地点三色由快照逐行解析好（[WidgetCourseRow]），本文件只透传。
 *
 * 外描边画法：Glance 1.2 没有 border 修饰符、也没有负边距，环只能占真实布局空间——每行在
 * 卡片外预留 [RowRingWidth] 的环位（从行距里让出来），当前节把环位涂成课程色。卡片本身
 * 与普通行同尺寸，圆角 / 内距也完全一致，不做任何补偿。
 *
 * 版式：行卡按权重弹性铺满（不留底部空条）、色条通高胶囊、视觉行距 6dp（行距 2 + 两侧环位
 * 各 2），不画 1dp 描边壳。上完的课立即隐藏，窗口从当前节 / 下一节开始（[selectWindow]）；
 * 剩余课程少于可见行时用补白卡补满，行高始终均分。
 * 标题行首是 17dp 日历图标（`ic_calendar_regular`，按标题色 tint，含无课表态），居 20dp
 * 行高内、与标题留 5dp——不改变标题行高度和标题↔首卡间距。
 * 支持「适应布局」档位（[WidgetLayoutMode]）：按档位在卡片上下各内缩一段，换桌面网格后
 * 卡片视觉高度与标准档一致，多余高度透明留白。
 *
 * 取色 / 字号全部来自 [WidgetColors] / WidgetTheme 的样式构造，
 * 本文件只做布局与尺寸。
 */
@Composable
internal fun TodayCoursesWidgetContent(state: TodayCoursesWidgetState) {
    val context = LocalContext.current
    val colors = state.palette.toColors()
    val styles = widgetTextStyles(colors)
    val insetTop = state.insetTopDp.dp
    val insetBottom = state.insetBottomDp.dp
    // 行数按「扣掉适应布局内缩后的可用高度」计算（200dp 起启用 3 行，低于 200dp 最多 2 行）
    val maxRows = maxRowsForHeight(LocalSize.current.height - insetTop - insetBottom)
    val rows = selectWindow(state.entries, state.nowMinute, maxRows)
    // 今天的课全部上完：走「已结束」空态（补白卡只在还有课可显示时补位）
    val allFinished = state.entries.isNotEmpty() &&
        state.entries.none { it.endMinute > state.nowMinute }
    val openApp = actionStartActivity(
        Intent(context, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
    )

    // 适应布局：外层先按档位上下内缩再画卡片，点击区仍覆盖整个格子；
    // 内缩出来的高度透明留白
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .padding(top = insetTop, bottom = insetBottom)
            .clickable(openApp),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(colors.background)
                .cornerRadius(CardCornerRadius)
                .padding(
                    start = CardPaddingHorizontal,
                    top = CardPaddingTop,
                    end = CardPaddingHorizontal,
                    bottom = CardPaddingBottom,
                ),
        ) {
            Column(modifier = GlanceModifier.fillMaxSize()) {
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .height(HeaderHeight)
                        .padding(horizontal = HeaderPaddingHorizontal),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 图标 17dp 居 20dp 行高内：不改变标题行高度与标题↔首卡间距；
                    // 描边图标按标题色 tint（vector 自带 #212121 实色，必须覆盖）
                    Image(
                        provider = ImageProvider(R.drawable.ic_calendar_regular),
                        contentDescription = null,
                        modifier = GlanceModifier.size(HeaderIconSize),
                        colorFilter = ColorFilter.tint(fixedColorProvider(colors.onSurface)),
                    )
                    Spacer(modifier = GlanceModifier.width(HeaderIconGap))
                    Text(
                        text = headerTitle(state),
                        modifier = GlanceModifier.defaultWeight(),
                        style = styles.headerTitle,
                        maxLines = 1,
                    )
                    if (state.entries.isNotEmpty()) {
                        Spacer(modifier = GlanceModifier.width(HeaderCountGap))
                        Text(
                            text = context.getString(
                                R.string.widget_today_count,
                                state.entries.size,
                            ),
                            style = styles.headerMeta,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.height(HeaderGap))
                if (state.entries.isEmpty() || allFinished) {
                    // 底部留白把文案重心略上提，桌面里看起来才居中
                    Box(
                        modifier = GlanceModifier
                            .fillMaxWidth()
                            .defaultWeight()
                            .padding(bottom = EmptyTextBottomBias),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = context.getString(
                                when {
                                    !state.hasSchedule -> R.string.empty_title
                                    state.entries.isEmpty() -> R.string.widget_no_course_today
                                    else -> R.string.widget_no_course_finished
                                },
                            ),
                            style = styles.empty,
                            maxLines = 1,
                        )
                    }
                } else {
                    // 剩余课程先渲染，不足的可见行用补白卡补满：行高始终均分，单行不拉伸
                    val placeholderCount = (maxRows - rows.size).coerceAtLeast(0)
                    var slot = 0
                    rows.forEach { entry ->
                        if (slot > 0) Spacer(modifier = GlanceModifier.height(RowGap))
                        CourseRow(
                            entry = entry,
                            nowMinute = state.nowMinute,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        slot++
                    }
                    repeat(placeholderCount) {
                        if (slot > 0) Spacer(modifier = GlanceModifier.height(RowGap))
                        CoursePlaceholder(
                            colors = colors,
                            modifier = GlanceModifier.defaultWeight(),
                        )
                        slot++
                    }
                }
            }
        }
    }
}

@Composable
private fun headerTitle(state: TodayCoursesWidgetState): String {
    val context = LocalContext.current
    if (!state.hasSchedule) return context.getString(R.string.widget_today_label)
    val weekday = context.resources.getStringArray(R.array.weekdays)
        .getOrElse(state.weekday - 1) { "" }
    return context.getString(
        R.string.widget_week_weekday,
        context.getString(R.string.week_format, state.weekNumber),
        weekday,
    )
}

@Composable
private fun CourseRow(
    entry: WidgetCourseRow,
    nowMinute: Int,
    modifier: GlanceModifier = GlanceModifier,
) {
    // 外描边：每行在卡片外预留 [RowRingWidth] 的环位（普通行透明），当前节把环位涂成课程色。
    // Glance 1.2 没有 border / 负边距，环必须占真实布局空间——环位从行距里让出来，
    // 所以卡片本身与普通行同尺寸（不像「内描边」那样把卡片缩掉一圈）
    val ring = if (entry.current) {
        GlanceModifier.background(Color(entry.barColor)).cornerRadius(RowRingCornerRadius)
    } else {
        GlanceModifier
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .then(ring)
            .padding(RowRingWidth),
    ) {
        CourseRowBody(
            entry = entry,
            nowMinute = nowMinute,
            modifier = GlanceModifier.fillMaxSize(),
        )
    }
}

/**
 * 行内容：底色取快照解析的 [WidgetCourseRow.cardColor]（简约高级 surface、明快清新课程色
 * 15% 预混底），当前节只在行尾多一段倒计时。外描边由外层环位提供，这里的圆角 / 内距在所有
 * 行上完全一致，当前节不再缩内距。课程名 / 时间·地点颜色同样逐行取自快照
 * （[WidgetCourseRow.titleColor] / [WidgetCourseRow.metaColor]），本函数不做颜色计算。
 */
@Composable
private fun CourseRowBody(
    entry: WidgetCourseRow,
    nowMinute: Int,
    modifier: GlanceModifier,
) {
    val context = LocalContext.current
    val timeRange = context.getString(
        R.string.widget_course_time,
        TimeText.formatDisplay(entry.startMinute),
        TimeText.formatDisplay(entry.endMinute),
    )
    val location = entry.location.trim()
    val detail = if (location.isEmpty()) {
        timeRange
    } else {
        context.getString(R.string.widget_course_detail, timeRange, location)
    }
    // 底色 + 圆角必须先于 padding：背景要盖住整行（含行内缩进）
    Row(
        modifier = modifier
            .background(Color(entry.cardColor))
            .cornerRadius(RowCornerRadius)
            .padding(
                start = BarLeadingInset,
                end = RowPaddingEnd,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 色条通高：外盒上下内缩 10dp，内盒把颜色铺满剩余高度（圆角 2dp = 半宽，端头全圆）
        Box(
            modifier = GlanceModifier
                .width(BarWidth)
                .fillMaxHeight()
                .padding(vertical = BarVerticalInset),
        ) {
            Box(
                modifier = GlanceModifier
                    .width(BarWidth)
                    .fillMaxHeight()
                    .background(Color(entry.barColor))
                    .cornerRadius(BarCornerRadius),
            ) {}
        }
        Spacer(modifier = GlanceModifier.width(BarTextGap))
        Column(modifier = GlanceModifier.defaultWeight()) {
            Text(
                text = entry.name,
                style = widgetCourseTitleStyle(Color(entry.titleColor)),
                maxLines = 1,
            )
            Spacer(modifier = GlanceModifier.height(TitleMetaGap))
            Text(
                text = detail,
                style = widgetCourseMetaStyle(Color(entry.metaColor)),
                maxLines = 1,
            )
        }
        if (entry.current) {
            Spacer(modifier = GlanceModifier.width(CountdownGap))
            Text(
                text = context.getString(
                    R.string.widget_course_countdown,
                    remainingMinutesOf(entry.endMinute, nowMinute),
                ),
                style = widgetCountdownStyle(Color(entry.barColor)),
                maxLines = 1,
            )
        }
    }
}

/**
 * 补白卡：与课程行同尺寸的空卡，把不足的可见行补满，保证行高均分。
 * 卡底取快照解析的 [WidgetColors.placeholder]（简约高级 surface 白卡、明快清新页面灰）。
 */
@Composable
private fun CoursePlaceholder(
    colors: WidgetColors,
    modifier: GlanceModifier = GlanceModifier,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(RowRingWidth),
    ) {
        Box(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(colors.placeholder)
                .cornerRadius(RowCornerRadius),
        ) {}
    }
}

/** 3 行档的最小组件高度（扣掉适应布局内缩后）：低于它最多 2 行。 */
private val ThreeRowMinHeight = 200.dp

/**
 * 按组件实际高度算能放几行：卡内边距 + 标题行 + 标题下间距之后，按「最小行高 + 环位 + 行距」
 * 步进（[RowStride]）；3 行档单独设 200dp 门槛，低于门槛最多 2 行。
 */
internal fun maxRowsForHeight(height: Dp): Int {
    val usable = height - CardPaddingTop - CardPaddingBottom - HeaderHeight - HeaderGap
    if (usable <= 0.dp) return 0
    if (height < ThreeRowMinHeight) {
        val rows = ((usable + RowGap) / RowStride).toInt()
        return rows.coerceIn(0, 2)
    }
    val extraRows = ((height - ThreeRowMinHeight) / RowStride).toInt()
    return (3 + extraRows).coerceAtMost(MaxRows)
}

// ---- 几何（卡面左右 10 + 行卡外 2dp 环位 = 视觉 12 / 上 10 / 下 12、标题↔首卡 6；
// 14sp+12sp 两行约 31.5dp：4×2 基准 157dp（真机实测 2 格高度）内容区 109dp 放 2 行；
// 200dp 起启用 3 行） ----
// 行卡弹性满高：[MinRowHeight] 只用于按高度数行数，实际行高由 weight 均分。
// 外描边（当前节）：每行预留 [RowRingWidth] 环位，行距因此收到 [RowGap]（视觉行距
// = 行距 + 两行各 2dp 环位 = 6dp），卡片尺寸与普通行完全一致。
// 适应布局档位（WidgetLayoutMode）的上下内缩在内容里扣除后再算行数。
// HyperOS（小米系）桌面组件按系统规范用 24dp 外框圆角，其余 20dp。
// 注：Glance 的 cornerRadius 只在 Android 12+ 生效，更低版本回退直角；这是平台限制，
// 不影响卡面颜色与行布局。
private val CardCornerRadius: Dp
    get() = if (WidgetLayoutMode.isXiaomiDevice) 24.dp else 20.dp
// 卡内距 10 + 环位 2 = 行卡距组件边缘仍是 12dp（含底部）；标题行自带 8dp，绝对位置仍是 18dp
private val CardPaddingHorizontal = 10.dp
private val CardPaddingTop = 10.dp
private val CardPaddingBottom = 10.dp
private val HeaderHeight = 20.dp
// 标题↔首卡视觉 6dp = HeaderGap 4 + 首行环位 2
private val HeaderGap = 4.dp
private val HeaderPaddingHorizontal = 8.dp
private val HeaderIconSize = 17.dp
private val HeaderIconGap = 5.dp
private val HeaderCountGap = 8.dp
private val MinRowHeight = 32.dp
// 视觉行距 6dp = 环位 2 + RowGap 2 + 环位 2
private val RowGap = 2.dp
private val RowCornerRadius = 12.dp
// 外描边：环宽 2dp，环位从行距里让出来；外圆角比卡片大一档，环厚度才均匀
private val RowRingWidth = 2.dp
private val RowRingCornerRadius = RowCornerRadius + RowRingWidth
// 数行步进：最小卡片高 + 上下环位 + 行距（32 + 4 + 2 = 38dp，与旧版 32 + 6 同值）
private val RowStride = MinRowHeight + RowRingWidth * 2 + RowGap
// 行卡内距：色条距行卡左边 8dp、右侧文字/倒计时距右边 10dp（环位在行卡外，不再补偿）
private val BarLeadingInset = 8.dp
private val RowPaddingEnd = 10.dp
private val CountdownGap = 8.dp
private val BarWidth = 4.dp
private val BarVerticalInset = 10.dp
private val BarCornerRadius = 2.dp
// 色条↔文字 10dp：色条距左 8dp 时，文字列仍落在 22dp（8 + 4 + 10）
private val BarTextGap = 10.dp
private val TitleMetaGap = 1.dp
private val EmptyTextBottomBias = 12.dp

/** 拉高后最多显示的行数：留出余量给未来 4×4，不无限铺满。 */
private const val MaxRows = 6
