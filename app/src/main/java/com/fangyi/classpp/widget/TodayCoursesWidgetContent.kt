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
import androidx.glance.layout.ColumnScope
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
 * - 两种样式下当前节只用课程色竖条 + 行尾课程色「XX 分钟后」倒计时区分（不画描边）；
 *   顶部标题与日历图标取 `onSurface`（与课程名同档实色），「今日 / 明日 N 节」恒次级灰。
 * 行卡底 / 课程名 / 时间·地点三色由快照逐行解析好（[WidgetCourseRow]），本文件只透传。
 *
 * 展示日由快照决定（[TodayCoursesWidgetState.showingTomorrow]）：今天 → 上完的课隐藏、窗口
 * 从当前节 / 下一节开始；**今天已无课可上（都上完，或本来就没课）且明日有课** → 整卡换成
 * 明日课程（标题周次 / 星期与「明日 N 节」计数都取明日，课行不带倒计时）；明日也没课 → 留在
 * 今天：上完了走「今日课程已结束」，本来没课走「今天没有课」。
 *
 * 版式：行卡按权重弹性铺满（不留底部空条）、色条通高胶囊、行间距 [RowGap] = 8dp 均分到
 * 行槽位上下内缩（首行不留顶、末行不留底，不占列的子元素名额，见 [CourseSlot]）、不画
 * 1dp 描边壳。上完的课立即隐藏，窗口从当前节 / 下一节开始（[visibleRows]）；剩余课程少于
 * 可见行时用补白卡补满，所有行卡等高。
 * 标题行首是 17dp 日历图标（`ic_calendar_regular`，按 onSurface tint，含无课表态），居 20dp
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
    // 今天：隐藏上完的课；明日模式：明日课程全部展示。
    // 今天无课可上且明日也没课 → 空列表 → 空态
    val rows = state.visibleRows(maxRows)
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
                    // 描边图标按 onSurface tint，与标题同色（vector 自带 #212121 实色，必须覆盖）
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
                                if (state.showingTomorrow) {
                                    R.string.widget_tomorrow_count
                                } else {
                                    R.string.widget_today_count
                                },
                                state.entries.size,
                            ),
                            style = styles.headerMeta,
                            maxLines = 1,
                        )
                    }
                }
                Spacer(modifier = GlanceModifier.height(HeaderGap))
                if (rows.isEmpty()) {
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
                    rows.forEachIndexed { index, entry ->
                        CourseSlot(index = index, slots = maxRows) {
                            CourseRow(
                                entry = entry,
                                nowMinute = state.nowMinute,
                                modifier = GlanceModifier.fillMaxSize(),
                            )
                        }
                    }
                    repeat(placeholderCount) { slotIndex ->
                        CourseSlot(index = rows.size + slotIndex, slots = maxRows) {
                            CoursePlaceholder(
                                colors = colors,
                                modifier = GlanceModifier.fillMaxSize(),
                            )
                        }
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

/**
 * 课程行：底色取快照解析的 [WidgetCourseRow.cardColor]（简约高级 surface、明快清新课程色
 * 15% 预混底），当前节不换底、不画描边，只在行尾多一段课程色倒计时。课程名 / 时间·地点
 * 颜色同样逐行取自快照（[WidgetCourseRow.titleColor] / [WidgetCourseRow.metaColor]），
 * 本函数不做颜色计算。
 */
@Composable
private fun CourseRow(
    entry: WidgetCourseRow,
    nowMinute: Int,
    modifier: GlanceModifier = GlanceModifier,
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
            .fillMaxWidth()
            .background(Color(entry.cardColor))
            .cornerRadius(RowCornerRadius)
            .padding(
                start = BarLeadingInset,
                end = RowPaddingEnd,
            ),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 色条通高：外盒上下内缩 [BarVerticalInset]，内盒把颜色铺满剩余高度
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
            .background(colors.placeholder)
            .cornerRadius(RowCornerRadius),
    ) {}
}

/**
 * 行槽位：权重铺满剩余高度，行间距 [RowGap] 均分到槽位的上下内缩，内层卡填满槽位。
 *
 * 行距不能只做在「非首行」槽位的顶部内缩：权重均分的是槽位而不是卡，首行槽没有内缩时
 * 首张卡会比其余卡高一个 [RowGap]。改为槽 i 顶缩 = 8i/n、底缩 = 8(n-1-i)/n 后，每张卡 =
 * 槽高 - 顶缩 - 底缩（顶缩 + 底缩 恒为 8(n-1)/n）→ 所有卡等高；相邻卡间距 = 上槽底缩 +
 * 下槽顶缩 = 恒 8dp；首槽顶缩 0、末槽底缩 0 → 首卡贴标题下间距、末卡贴卡底内距。
 *
 * 也不能改成按 LocalSize 算显式高度：桌面实际给的像素区与 LocalSize 不保证严格相等，
 * 固定高度总和略超出就会被裁切；权重始终按实际剩余空间分配，不会溢出。
 *
 * 间距必须做在槽位内缩而不是用独立 Spacer 子元素：Glance 容器最多 10 个子元素，超出部分
 * 会被静默截断。独立 Spacer 时 5 行档凑出 2 + 5 + 4 = 11 个，末行被丢掉且最后一个保留的
 * 子元素恰好是行距 Spacer，底部留白变成 12 + 8dp。
 */
@Composable
private fun ColumnScope.CourseSlot(
    index: Int,
    slots: Int,
    content: @Composable () -> Unit,
) {
    Box(
        modifier = GlanceModifier
            .defaultWeight()
            .fillMaxWidth()
            .padding(
                top = slotTopGap(index, slots),
                bottom = slotBottomGap(index, slots),
            ),
    ) {
        content()
    }
}

/** 槽位顶缩：第 [index] 槽 = 8×index/slots，首槽为 0。 */
internal fun slotTopGap(index: Int, slots: Int): Dp = RowGap * index / slots

/** 槽位底缩：第 [index] 槽 = 8×(slots-1-index)/slots，末槽为 0。 */
internal fun slotBottomGap(index: Int, slots: Int): Dp = RowGap * (slots - 1 - index) / slots

/** 3 行档的最小组件高度（扣掉适应布局内缩后）：低于它最多 2 行。 */
private val ThreeRowMinHeight = 200.dp

/**
 * 按组件实际高度算能放几行：卡内边距 + 标题行 + 标题下间距之后，按「最小行高 + 行距」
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

// ---- 几何（卡面左右 12 / 上 10 / 下 12、标题↔首卡 6、卡片间距 8；
// 14sp+12sp 两行约 31.5dp：4×2 基准 157dp（真机实测 2 格高度）内容区 109dp 放 2 行；
// 200dp 起启用 3 行） ----
// 行卡等高由行距均分到槽位上下内缩实现（见 [CourseSlot]），实际行高由 weight 均分。
// 适应布局档位（WidgetLayoutMode）的上下内缩在内容里扣除后再算行数。
// HyperOS（小米系）桌面组件按系统规范用 24dp 外框圆角，其余 20dp。
// 注：Glance 的 cornerRadius 只在 Android 12+ 生效，更低版本回退直角；这是平台限制，
// 不影响卡面颜色与行布局。
private val CardCornerRadius: Dp
    get() = if (WidgetLayoutMode.isXiaomiDevice) 24.dp else 20.dp
// 行卡距组件边缘 12dp（含底部）；标题行自带 6dp，绝对位置 18dp
private val CardPaddingHorizontal = 12.dp
private val CardPaddingTop = 10.dp
private val CardPaddingBottom = 12.dp
private val HeaderHeight = 20.dp
// 标题↔首卡 6dp
private val HeaderGap = 6.dp
private val HeaderPaddingHorizontal = 6.dp
private val HeaderIconSize = 17.dp
private val HeaderIconGap = 5.dp
private val HeaderCountGap = 8.dp
private val MinRowHeight = 32.dp
// 行间距 8dp（折进行槽位顶部内缩）
private val RowGap = 8.dp
private val RowCornerRadius = 12.dp
// 数行步进：最小行高 + 行距（32 + 8 = 40dp）
private val RowStride = MinRowHeight + RowGap
// 行卡内距：色条距行卡左边 8dp、右侧文字/倒计时距右边 10dp
private val BarLeadingInset = 8.dp
private val RowPaddingEnd = 10.dp
private val CountdownGap = 8.dp
private val BarWidth = 4.dp
private val BarVerticalInset = 10.dp
private val BarCornerRadius = 2.dp
// 色条↔文字 10dp：色条距左 8dp 时，文字列落在 22dp（8 + 4 + 10）
private val BarTextGap = 10.dp
private val TitleMetaGap = 1.dp
private val EmptyTextBottomBias = 12.dp

/**
 * 拉高后最多显示的行数：留出余量给未来 4×4，不无限铺满。
 * 与标题行 + 标题下间距合计为 2 + [MaxRows] 个列子元素，不得超过 Glance 容器的 10 子元素
 * 上限（超出的会被静默截断）。
 */
private const val MaxRows = 6
