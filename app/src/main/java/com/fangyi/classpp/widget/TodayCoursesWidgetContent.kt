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
import androidx.glance.unit.ColorProvider
import com.fangyi.classpp.MainActivity
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.TimeText
import com.fangyi.classpp.ui.theme.WidgetColors
import com.fangyi.classpp.ui.theme.WidgetTextStyles
import com.fangyi.classpp.ui.theme.widgetTextStyles

/**
 * 「今日课程」组件（4×2）的 Glance 布局。
 *
 * 视觉与 `ui/components/CourseInfoCard.kt` 同一套：左侧课程色竖条 4dp + 12dp 间距 + 文字列
 * （课程名 / 时间 · 地点）。取色语义：
 * - 组件底是 `colorScheme.background` 单层圆角卡面（小米系 24dp、其余 20dp）；课程行是
 *   `surface` 行卡，当前节换 `classppColors.primaryContainerSolid`
 *   选中底、竖条改 `colorScheme.primary`；
 * - 文字仍按规范取色：标题 `onSurface`、时间/地点 `secondaryText`。
 *
 * 版式：行卡按权重弹性铺满（不留底部空条）、色条通高胶囊、行距 6dp，不画 1dp 描边壳。
 * 标题行首是 17dp 日历图标（`ic_calendar_regular`，按标题色 tint，含无课表态），居 20dp
 * 行高内、与标题留 5dp——不改变标题行高度和标题↔首卡间距。
 * 支持「适应布局」档位（[WidgetLayoutMode]）：按档位在卡片上下各内缩一段，换桌面网格后
 * 卡片视觉高度与标准档一致，多余高度透明留白。
 *
 * 取色 / 字号全部来自 [WidgetColors] / [WidgetTextStyles]（ui/theme 按组件设计给定），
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
                        colorFilter = ColorFilter.tint(ColorProvider(colors.onSurface)),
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
                if (state.entries.isEmpty()) {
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
                                if (state.hasSchedule) {
                                    R.string.widget_no_course_today
                                } else {
                                    R.string.empty_title
                                },
                            ),
                            style = styles.empty,
                            maxLines = 1,
                        )
                    }
                } else {
                    rows.forEachIndexed { index, entry ->
                        if (index > 0) Spacer(modifier = GlanceModifier.height(RowGap))
                        CourseRow(
                            entry = entry,
                            colors = colors,
                            styles = styles,
                            modifier = GlanceModifier.defaultWeight(),
                        )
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
    colors: WidgetColors,
    styles: WidgetTextStyles,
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
    val rowModifier = modifier
        .fillMaxWidth()
        .background(if (entry.current) colors.currentRowBackground else colors.surface)
        .cornerRadius(RowCornerRadius)
        .padding(horizontal = RowPaddingHorizontal)

    Row(
        modifier = rowModifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 色条通高：外盒上下内缩 6dp，内盒把颜色铺满剩余高度（圆角 2dp = 半宽，端头全圆）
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
            Text(text = entry.name, style = styles.courseTitle, maxLines = 1)
            Spacer(modifier = GlanceModifier.height(TitleMetaGap))
            Text(text = detail, style = styles.courseMeta, maxLines = 1)
        }
    }
}

/** 3 行档的最小组件高度（扣掉适应布局内缩后）：低于它最多 2 行。 */
private val ThreeRowMinHeight = 200.dp

/**
 * 按组件实际高度算能放几行：卡内边距 + 标题行 + 标题下间距之后，按「最小行高 + 行距」步进；
 * 3 行档单独设 200dp 门槛，低于门槛最多 2 行。
 */
internal fun maxRowsForHeight(height: Dp): Int {
    val usable = height - CardPaddingTop - CardPaddingBottom - HeaderHeight - HeaderGap
    if (usable <= 0.dp) return 0
    if (height < ThreeRowMinHeight) {
        val rows = ((usable + RowGap) / (MinRowHeight + RowGap)).toInt()
        return rows.coerceIn(0, 2)
    }
    val extraRows = ((height - ThreeRowMinHeight) / (MinRowHeight + RowGap)).toInt()
    return (3 + extraRows).coerceAtMost(MaxRows)
}

// ---- 几何（卡面左右 12 / 上 10 / 下 12、标题↔首卡 6；14sp+12sp 两行约 31.5dp：
// 4×2 基准 157dp（真机实测 2 格高度）内容区 109dp 放 2 行；200dp 起启用 3 行） ----
// 行卡弹性满高：[MinRowHeight] 只用于按高度数行数，实际行高由 weight 均分。
// 适应布局档位（WidgetLayoutMode）的上下内缩在内容里扣除后再算行数。
// HyperOS（小米系）桌面组件按系统规范用 24dp 外框圆角，其余 20dp。
// 注：Glance 的 cornerRadius 只在 Android 12+ 生效，更低版本回退直角；这是平台限制，
// 不影响卡面颜色与行布局。
private val CardCornerRadius: Dp
    get() = if (WidgetLayoutMode.isXiaomiDevice) 24.dp else 20.dp
private val CardPaddingHorizontal = 12.dp
private val CardPaddingTop = 10.dp
private val CardPaddingBottom = 12.dp
private val HeaderHeight = 20.dp
private val HeaderGap = 6.dp
private val HeaderPaddingHorizontal = 6.dp
private val HeaderIconSize = 17.dp
private val HeaderIconGap = 5.dp
private val HeaderCountGap = 8.dp
private val MinRowHeight = 32.dp
private val RowGap = 6.dp
private val RowCornerRadius = 12.dp
private val RowPaddingHorizontal = 6.dp
private val BarWidth = 4.dp
private val BarVerticalInset = 6.dp
private val BarCornerRadius = 2.dp
private val BarTextGap = 12.dp
private val TitleMetaGap = 1.dp
private val EmptyTextBottomBias = 12.dp

/** 拉高后最多显示的行数：留出余量给未来 4×4，不无限铺满。 */
private const val MaxRows = 6
