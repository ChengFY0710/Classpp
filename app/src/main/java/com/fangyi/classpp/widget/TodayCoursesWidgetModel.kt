package com.fangyi.classpp.widget

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.datastore.preferences.core.stringPreferencesKey
import com.fangyi.classpp.data.AppContainer
import com.fangyi.classpp.data.DayAgendaEntry
import com.fangyi.classpp.data.agendaOn
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.activeSchedule
import com.fangyi.classpp.data.store.FileScheduleStore
import com.fangyi.classpp.data.weekOf
import java.util.Calendar
import java.util.GregorianCalendar
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * 首页「今日课程」组件的数据模型。
 *
 * **为什么渲染数据要进 Glance 状态**：Glance 的 `updateAll` 只会让已存在的会话重新读一次
 * 状态并重组，**不会重跑 `provideGlance`**。如果渲染数据只是 `provideGlance` 里读到的普通
 * 局部变量，那么 App 内改课表 / 换主题后调 `updateAll` 也只是把旧快照再画一遍（组件看起来
 * 「不刷新」）。所以每次刷新都把整份快照写进 `PreferencesGlanceStateDefinition`，组合只读
 * 这份状态（见 [WidgetSnapshotKey]）。
 *
 * 快照里连主题色一起存：主题切换时快照字符串变化，组合才会重组并用新色重绘。
 */
internal val WidgetSnapshotKey = stringPreferencesKey("today_courses_widget_snapshot")

private val SnapshotJson = Json { ignoreUnknownKeys = true }

/**
 * 组件取色快照（ARGB int）：与 `widget/WidgetTheme.kt` 的 [WidgetColors] 一一对应。
 * [brightFresh] 决定组件底与行卡取色口径，[placeholder] 为补白卡底。
 */
@Serializable
internal data class WidgetPalette(
    val dark: Boolean,
    val brightFresh: Boolean = false,
    /** 组件整体底；不给默认值：旧快照缺此键走解码失败回退 initialState（默认 0 会渲染成透明黑）。 */
    val background: Int,
    val surface: Int,
    /** 补白卡底（明快清新取页面灰 background）；同样不给默认值，旧快照回退 initialState。 */
    val placeholder: Int,
    val onSurface: Int,
    val secondaryText: Int,
    val primary: Int,
)

/**
 * 渲染一行课程：竖条颜色即课程色（浅深映射已解析），当前节的竖条与倒计时同取此色。
 * 行卡底 / 课程名 / 时间·地点三色随样式在快照里解析好（明快清新同课表页课程卡），
 * 组合期只透传，不再做颜色计算。
 */
@Serializable
internal data class WidgetCourseRow(
    val courseId: String,
    val name: String,
    val location: String,
    val barColor: Int,
    /** 行卡底：简约高级 = surface，明快清新 = 课程色 15% 预混到页面底 surface。 */
    val cardColor: Int,
    /** 课程名：简约高级 = onSurface，明快清新 = 反板课程色同比压暗一档。 */
    val titleColor: Int,
    /** 时间 · 地点：简约高级 = secondaryText，明快清新 = 当前板课程色。 */
    val metaColor: Int,
    val startMinute: Int,
    val endMinute: Int,
    val current: Boolean,
)

@Serializable
internal data class TodayCoursesWidgetState(
    val hasSchedule: Boolean,
    /** 展示用周次：开学前钳到 0（与课表页一致），学期结束后钳到总周数。明日模式取明日周次。 */
    val weekNumber: Int,
    /** 展示日的星期：1 = 周一 … 7 = 周日；明日模式为明日星期 */
    val weekday: Int,
    val nowMinute: Int,
    val palette: WidgetPalette,
    /**
     * 「适应布局」档位带来的卡片上下内缩（dp）：补偿桌面网格差异，换网格后卡片视觉高度
     * 与标准档一致。默认 0（旧快照缺省即标准档，下次刷新会被现场快照覆盖）。
     */
    val insetTopDp: Int = 0,
    val insetBottomDp: Int = 0,
    /**
     * 展示的是明日课程：今天已无课可上（都上完，或本来就没课）且明日有课
     * （见 [buildTodayCoursesWidgetState]）。为 true 时 [weekNumber] / [weekday] /
     * [entries] 都是明日的，组合期不再按 [nowMinute] 过滤（[visibleRows]）。
     * 旧快照缺此键即 false（今天）。
     */
    val showingTomorrow: Boolean = false,
    /** 展示日的全部课程（升序）；显示几行在组合期按组件高度裁（[visibleRows]）。 */
    val entries: List<WidgetCourseRow> = emptyList(),
)

internal fun WidgetColors.toPalette(): WidgetPalette = WidgetPalette(
    dark = dark,
    brightFresh = brightFresh,
    background = background.toArgb(),
    surface = surface.toArgb(),
    placeholder = placeholder.toArgb(),
    onSurface = onSurface.toArgb(),
    secondaryText = secondaryText.toArgb(),
    primary = primary.toArgb(),
)

internal fun WidgetPalette.toColors(): WidgetColors = WidgetColors(
    dark = dark,
    brightFresh = brightFresh,
    background = Color(background),
    surface = Color(surface),
    placeholder = Color(placeholder),
    onSurface = Color(onSurface),
    secondaryText = Color(secondaryText),
    primary = Color(primary),
)

internal fun encodeWidgetState(state: TodayCoursesWidgetState): String =
    SnapshotJson.encodeToString(state)

internal fun decodeWidgetState(encoded: String): TodayCoursesWidgetState? =
    runCatching { SnapshotJson.decodeFromString<TodayCoursesWidgetState>(encoded) }.getOrNull()

/** 当前课表：进程内容器优先，未装配时退回只读快照（不会触发损坏隔离副作用）。 */
internal fun loadActiveSchedule(context: Context): Schedule? =
    AppContainer.peek()?.scheduleRepository?.activeSchedule?.value
        ?: FileScheduleStore(context.filesDir).peek()?.activeSchedule

/** 读一次现场数据 + 主题 + 样式 + 适应布局档位，生成可写入 Glance 状态的快照。 */
internal fun loadTodayCoursesWidgetState(
    context: Context,
    nowMillis: Long = System.currentTimeMillis(),
): TodayCoursesWidgetState {
    val layout = WidgetLayoutPreferences.load(context)
    val scheduleStyle = WidgetStylePreferences.load(context).resolveScheduleStyle(context)
    return buildTodayCoursesWidgetState(
        schedule = loadActiveSchedule(context),
        today = IsoDate.today(nowMillis),
        nowMinute = minuteOfDay(nowMillis),
        colors = resolveWidgetColors(context, scheduleStyle),
        insetTopDp = layout.insetTopDp,
        insetBottomDp = layout.insetBottomDp,
    )
}

/** 当天第几分钟（0..1439）。minSdk 24 未开脱糖，用 Calendar 而非 java.time。 */
internal fun minuteOfDay(millis: Long = System.currentTimeMillis()): Int {
    val cal = GregorianCalendar().apply { timeInMillis = millis }
    return cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
}

internal fun buildTodayCoursesWidgetState(
    schedule: Schedule?,
    today: IsoDate,
    nowMinute: Int,
    colors: WidgetColors,
    insetTopDp: Int = 0,
    insetBottomDp: Int = 0,
): TodayCoursesWidgetState {
    val weekday = today.isoDayOfWeek()
    val palette = colors.toPalette()
    if (schedule == null) {
        return TodayCoursesWidgetState(
            hasSchedule = false,
            weekNumber = 0,
            weekday = weekday,
            nowMinute = nowMinute,
            palette = palette,
            insetTopDp = insetTopDp,
            insetBottomDp = insetBottomDp,
        )
    }
    val todayAgenda = schedule.agendaOn(today)
    // 今天没有可上的课（都上完了，或本来就没课）才看明日；还有课没上就不预告
    val tomorrow = today + 1
    val tomorrowAgenda = if (todayAgenda.none { it.endMinute > nowMinute }) {
        schedule.agendaOn(tomorrow)
    } else {
        emptyList()
    }
    // 今天已无课可上、明日还有课：整卡切到明日课程，周次 / 星期同步换成明日
    // （明日也没课时不切，留在今天：上完的走「今日课程已结束」、本来没课走「今天没有课」）
    if (tomorrowAgenda.isNotEmpty()) {
        return TodayCoursesWidgetState(
            hasSchedule = true,
            weekNumber = schedule.weekOf(tomorrow).coerceIn(0, schedule.totalWeeks),
            weekday = tomorrow.isoDayOfWeek(),
            nowMinute = nowMinute,
            palette = palette,
            insetTopDp = insetTopDp,
            insetBottomDp = insetBottomDp,
            showingTomorrow = true,
            entries = tomorrowAgenda.map { colors.courseRow(it, current = false) },
        )
    }
    return TodayCoursesWidgetState(
        hasSchedule = true,
        weekNumber = schedule.weekOf(today).coerceIn(0, schedule.totalWeeks),
        weekday = weekday,
        nowMinute = nowMinute,
        palette = palette,
        insetTopDp = insetTopDp,
        insetBottomDp = insetBottomDp,
        entries = todayAgenda.map { entry ->
            colors.courseRow(
                entry,
                current = isOngoing(entry.startMinute, entry.endMinute, nowMinute),
            )
        },
    )
}

/** 课次 → 渲染行：四种课程色随样式解析好，[current] 决定行尾倒计时（明日课程恒 false）。 */
private fun WidgetColors.courseRow(
    entry: DayAgendaEntry,
    current: Boolean,
): WidgetCourseRow = WidgetCourseRow(
    courseId = entry.courseId,
    name = entry.name,
    location = entry.location,
    barColor = courseBar(entry.color, entry.customColorArgb).toArgb(),
    cardColor = courseCard(entry.color, entry.customColorArgb).toArgb(),
    titleColor = courseTitle(entry.color, entry.customColorArgb).toArgb(),
    metaColor = courseMeta(entry.color, entry.customColorArgb).toArgb(),
    startMinute = entry.startMinute,
    endMinute = entry.endMinute,
    current = current,
)

/** 当前是否正在上这节课：开始含、结束不含（与 DayCourseAlert 同口径）。 */
internal fun isOngoing(startMinute: Int, endMinute: Int, nowMinute: Int): Boolean =
    nowMinute >= startMinute && nowMinute < endMinute

/**
 * 当前节行尾倒计时「XX 分钟后」：距本节下课的整分钟数（下课分钟 − 现在分钟）。
 * 只在 [isOngoing] 为真时展示，所以结果至少 1；跨天 / 时间异常时钳到 0。
 */
internal fun remainingMinutesOf(endMinute: Int, nowMinute: Int): Int =
    (endMinute - nowMinute).coerceAtLeast(0)

/**
 * 取一段可显示的课程：
 * - 上完的课立即消失（下课分钟即视为已结束，与 [isOngoing] 的结束不含同口径）；
 * - 有当前节：当前节恒在第一位，后面接即将上的课；
 * - 无当前节：从下一节开始取；
 * - 最多 [limit] 节，不足的可见行由组件层补白卡占位。
 */
internal fun selectWindow(
    rows: List<WidgetCourseRow>,
    nowMinute: Int,
    limit: Int,
): List<WidgetCourseRow> {
    if (limit <= 0) return emptyList()
    return rows.filter { it.endMinute > nowMinute }.take(limit)
}

/**
 * 组合期真正渲染的课程（按组件高度裁到 [limit] 行）：
 * - 今天：[selectWindow]——上完的课隐藏，窗口从当前节 / 下一节开始；
 * - 明日（[TodayCoursesWidgetState.showingTomorrow]）：全部展示，不按 [nowMinute] 过滤
 *   （明日课程尚未开始，用今天的分钟数过滤会把上午的课全裁掉）。
 */
internal fun TodayCoursesWidgetState.visibleRows(limit: Int): List<WidgetCourseRow> =
    if (showingTomorrow) {
        entries.take(limit.coerceAtLeast(0))
    } else {
        selectWindow(entries, nowMinute, limit)
    }

/**
 * 下一次需要重绘的时间点：今天所有课的开始 / 结束、上课期间的下一个整分钟、次日零点，
 * 取最近的一个。返回值一定晚于 [nowMillis]——同一分钟触发后续排不会排回自己，避免闹钟自激。
 *
 * 上课期间加整分钟刻度：当前节行尾的「XX 分钟后」每分钟都会变，只在节次边界刷新会让
 * 倒计时停在上课那一刻。下课之后没有可见变化，重新退回纯边界刷新。
 */
internal fun nextRefreshMillis(schedule: Schedule?, nowMillis: Long): Long {
    val midnight = nextMidnightMillis(nowMillis)
    val nowMinute = minuteOfDay(nowMillis)
    val today = IsoDate.today(nowMillis)
    val agenda = schedule?.agendaOn(today).orEmpty()
    val boundaries = agenda
        .flatMap { listOf(it.startMinute, it.endMinute) }
        .map { minuteMillis(nowMillis, it) }
    val countdownTick = if (agenda.any { isOngoing(it.startMinute, it.endMinute, nowMinute) }) {
        minuteMillis(nowMillis, nowMinute) + MinuteMillis
    } else {
        null
    }
    return (boundaries + listOfNotNull(countdownTick) + midnight)
        .filter { it > nowMillis }
        .minOrNull() ?: midnight
}

private const val MinuteMillis = 60_000L

private fun minuteMillis(nowMillis: Long, minuteOfDay: Int): Long =
    GregorianCalendar().apply {
        timeInMillis = nowMillis
        set(Calendar.HOUR_OF_DAY, (minuteOfDay / 60).coerceIn(0, 23))
        set(Calendar.MINUTE, (minuteOfDay % 60).coerceIn(0, 59))
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

private fun nextMidnightMillis(nowMillis: Long): Long =
    GregorianCalendar().apply {
        timeInMillis = nowMillis
        add(Calendar.DAY_OF_YEAR, 1)
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
