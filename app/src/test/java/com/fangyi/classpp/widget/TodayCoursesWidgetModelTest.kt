package com.fangyi.classpp.widget

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.data.model.CourseColor
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.WeekPattern
import java.util.Calendar
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 小组件的窗口选择 / 当前节判定 / 今日上完切明日 / 边界刷新时间：全部是纯函数，
 * 不依赖 Android 运行时。
 */
class TodayCoursesWidgetModelTest {

    private val paletteColors = WidgetColors(
        dark = false,
        brightFresh = false,
        background = Color.LightGray,
        surface = Color.White,
        placeholder = Color.White,
        onSurface = Color.Black,
        secondaryText = Color.Gray,
        primary = Color.Blue,
    )

    private val fiveRows = listOf(
        row("a", 8 * 60, 9 * 60 + 40),
        row("b", 10 * 60 + 10, 11 * 60 + 50),
        row("c", 14 * 60 + 30, 16 * 60 + 10),
        row("d", 16 * 60 + 40, 18 * 60 + 20),
        row("e", 19 * 60 + 10, 20 * 60 + 50),
    )

    @Test
    fun ongoingClassIsFirstThenUpcoming() {
        // 当前节是 c（索引 2），已上完的 a、b 不显示：窗口从当前节开始
        assertEquals(
            listOf("c", "d", "e"),
            selectWindow(fiveRows, nowMinute = 15 * 60, limit = 3).map { it.courseId },
        )
    }

    @Test
    fun ongoingFirstClassIsFirst() {
        assertEquals(
            listOf("a", "b", "c"),
            selectWindow(fiveRows, nowMinute = 8 * 60 + 30, limit = 3).map { it.courseId },
        )
    }

    @Test
    fun betweenClassesNextClassIsFirst() {
        // 10:00（b 10:10 开始前）：窗口从下一节开始
        assertEquals(
            listOf("b", "c", "d"),
            selectWindow(fiveRows, nowMinute = 10 * 60, limit = 3).map { it.courseId },
        )
    }

    @Test
    fun beforeFirstClassShowsUpcoming() {
        assertEquals(
            listOf("a", "b", "c"),
            selectWindow(fiveRows, nowMinute = 7 * 60, limit = 3).map { it.courseId },
        )
    }

    @Test
    fun finishedClassDisappearsAtEndMinute() {
        // a 在 9:40 结束：结束前一分钟仍在窗口，下课那一刻立即隐藏
        assertEquals(
            listOf("a", "b", "c"),
            selectWindow(fiveRows, nowMinute = 9 * 60 + 39, limit = 3).map { it.courseId },
        )
        assertEquals(
            listOf("b", "c", "d"),
            selectWindow(fiveRows, nowMinute = 9 * 60 + 40, limit = 3).map { it.courseId },
        )
    }

    @Test
    fun afterDayShowsNothing() {
        assertTrue(selectWindow(fiveRows, nowMinute = 23 * 60, limit = 3).isEmpty())
    }

    @Test
    fun smallerAndLargerLimits() {
        assertEquals(
            listOf("c", "d"),
            selectWindow(fiveRows, nowMinute = 15 * 60, limit = 2).map { it.courseId },
        )
        // 上限大于剩余课程数：只返回未上完的 3 节，不再回补已结束的课
        assertEquals(
            listOf("c", "d", "e"),
            selectWindow(fiveRows, nowMinute = 15 * 60, limit = 6).map { it.courseId },
        )
        assertTrue(selectWindow(fiveRows, nowMinute = 15 * 60, limit = 0).isEmpty())
    }

    @Test
    fun widgetLayoutModeCarriesInsetTable() {
        // 适应布局档位的 insets 口径（top / bottom dp）
        assertEquals(0 to 0, WidgetLayoutMode.Standard.run { insetTopDp to insetBottomDp })
        assertEquals(12 to 14, WidgetLayoutMode.Grid4x6.run { insetTopDp to insetBottomDp })
        assertEquals(8 to 10, WidgetLayoutMode.Grid4x7.run { insetTopDp to insetBottomDp })
        assertEquals(21 to 5, WidgetLayoutMode.Grid4x6NoText.run { insetTopDp to insetBottomDp })
        assertEquals(17 to 2, WidgetLayoutMode.Grid4x7NoText.run { insetTopDp to insetBottomDp })
    }

    @Test
    fun snapshotRoundTripsAdaptiveInset() {
        val state = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 10 * 60 + 30,
            colors = paletteColors,
            insetTopDp = 12,
            insetBottomDp = 14,
        )

        val decoded = decodeWidgetState(encodeWidgetState(state))
        assertEquals(state, decoded)
        assertEquals(12, decoded?.insetTopDp)
        assertEquals(14, decoded?.insetBottomDp)
    }

    @Test
    fun threeRowsStartAtTwoHundredHeight() {
        // 3 行档从 200dp 起启用：4×2 基准 157dp（真机实测 2 格高度）只放 2 行
        assertEquals(2, maxRowsForHeight(150.dp))
        assertEquals(2, maxRowsForHeight(157.dp))
        assertEquals(2, maxRowsForHeight(199.dp))
        assertEquals(3, maxRowsForHeight(200.dp))
        assertEquals(3, maxRowsForHeight(239.dp))
        // 行步进 = 最小行高 32 + 卡片间距 8 = 40dp：240dp 起第 4 行
        assertEquals(4, maxRowsForHeight(240.dp))
    }

    @Test
    fun shorterWidgetDegradesGracefully() {
        assertEquals(1, maxRowsForHeight(110.dp))
        assertEquals(2, maxRowsForHeight(140.dp))
        assertEquals(0, maxRowsForHeight(75.dp))
        assertEquals(0, maxRowsForHeight(20.dp))
        assertEquals(6, maxRowsForHeight(400.dp))
    }

    @Test
    fun visibleRowsStayWithinGlanceChildLimit() {
        // 回归：标题行 + 标题下间距各占 1 个列子元素，再加行槽位必须 ≤ 10——
        // Glance 容器超出 10 的子元素会被静默截断，表现为拉高后末行丢失、底部留白大于 12dp
        assertTrue(2 + maxRowsForHeight(10_000.dp) <= 10)
    }

    @Test
    fun slotInsetsKeepCardsEqualAndGapsConstant() {
        // 回归 1（首张卡高一个 RowGap）：顶缩 + 底缩恒等 → 权重均分下所有卡等高
        // 回归 2（显式高度被裁切）：槽位全部走权重，不依赖 LocalSize 与实际高度严格一致
        val slots = 5
        val insetTotal = 8f * (slots - 1) / slots
        (0 until slots).forEach { index ->
            assertEquals(
                insetTotal,
                (slotTopGap(index, slots) + slotBottomGap(index, slots)).value,
                0.001f,
            )
            if (index < slots - 1) {
                // 相邻卡间距 = 本槽底缩 + 下槽顶缩 = 恒 8dp
                assertEquals(
                    8f,
                    (slotBottomGap(index, slots) + slotTopGap(index + 1, slots)).value,
                    0.001f,
                )
            }
        }
        // 首槽不留顶缩、末槽不留底缩：首末卡分别贴住标题下间距与卡底内距
        assertEquals(0f, slotTopGap(0, slots).value, 0.001f)
        assertEquals(0f, slotBottomGap(slots - 1, slots).value, 0.001f)
    }

    @Test
    fun fourByTwoShowsTwoCoursesAndTallerShowsThree() {
        // 回归：15:00 时已上完的 a、b 隐藏，4×2（157dp）显示 c、d；200dp 起显示 c、d、e
        val rows = selectWindow(fiveRows, nowMinute = 15 * 60, maxRowsForHeight(157.dp))
        assertEquals(listOf("c", "d"), rows.map { it.courseId })
        val taller = selectWindow(fiveRows, nowMinute = 15 * 60, maxRowsForHeight(200.dp))
        assertEquals(listOf("c", "d", "e"), taller.map { it.courseId })
    }

    @Test
    fun ongoingBoundariesAreStartInclusiveEndExclusive() {
        val classC = fiveRows[2]
        assertFalse(isOngoing(classC.startMinute, classC.endMinute, classC.startMinute - 1))
        assertTrue(isOngoing(classC.startMinute, classC.endMinute, classC.startMinute))
        assertTrue(isOngoing(classC.startMinute, classC.endMinute, classC.endMinute - 1))
        assertFalse(isOngoing(classC.startMinute, classC.endMinute, classC.endMinute))
    }

    @Test
    fun countdownCountsMinutesToClassEnd() {
        // 14:30–16:10 的课：15:00 时行尾显示「70 分钟后」，下课那一刻钳到 0
        assertEquals(70, remainingMinutesOf(16 * 60 + 10, 15 * 60))
        assertEquals(1, remainingMinutesOf(16 * 60 + 10, 16 * 60 + 9))
        assertEquals(0, remainingMinutesOf(16 * 60 + 10, 16 * 60 + 10))
    }

    @Test
    fun showsTomorrowAfterTodayClassesAreOver() {
        // 今日（周四）的课上完、明日（周五）有课：整卡切到明日，周次 / 星期 / 行都换成明日
        val state = buildTodayCoursesWidgetState(
            schedule = scheduleWithTomorrow(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 21 * 60,
            colors = paletteColors,
        )

        assertTrue(state.showingTomorrow)
        assertEquals(5, state.weekday)
        assertEquals(1, state.weekNumber)
        assertEquals(listOf("f", "g"), state.entries.map { it.courseId })
        // 明日课程尚未开始：行不带当前节标记
        assertTrue(state.entries.none { it.current })
    }

    @Test
    fun tomorrowRowsIgnoreCurrentMinute() {
        // 21:00 已晚于明日头两节的下课时间：明日模式不按 nowMinute 过滤，两节都要展示
        val state = buildTodayCoursesWidgetState(
            schedule = scheduleWithTomorrow(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 21 * 60,
            colors = paletteColors,
        )

        assertEquals(listOf("f", "g"), state.visibleRows(limit = 3).map { it.courseId })
        // 今日模式同一批课表在 21:00 已无课可显示
        assertTrue(selectWindow(state.entries, nowMinute = 21 * 60, limit = 3).isEmpty())
    }

    @Test
    fun tomorrowRowsNeverMarkCurrent() {
        // 明日 19:10–20:50 的课与「今天的 20:00」时间上重叠，也不能标成当前节
        val state = buildTodayCoursesWidgetState(
            schedule = scheduleWithTomorrowEveningClass(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 20 * 60,
            colors = paletteColors,
        )

        assertTrue(state.showingTomorrow)
        assertEquals(listOf("e"), state.entries.map { it.courseId })
        assertFalse(state.entries.single().current)
    }

    @Test
    fun staysOnTodayWhenTomorrowHasNoClasses() {
        // 明日没课：不切模式，留在今日；窗口为空 → 组件走「今日课程已结束」空态
        val state = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 21 * 60,
            colors = paletteColors,
        )

        assertFalse(state.showingTomorrow)
        assertEquals(4, state.weekday)
        assertEquals(listOf("c"), state.entries.map { it.courseId })
        assertTrue(state.visibleRows(limit = 3).isEmpty())
    }

    @Test
    fun noClassesTodayStillPreviewsTomorrow() {
        // 今天（周四）本来没课、明日（周五）有课：同样预告明日
        val state = buildTodayCoursesWidgetState(
            schedule = scheduleWithOnlyTomorrow(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 8 * 60,
            colors = paletteColors,
        )

        assertTrue(state.showingTomorrow)
        assertEquals(5, state.weekday)
        assertEquals(listOf("f"), state.entries.map { it.courseId })
        assertEquals(listOf("f"), state.visibleRows(limit = 2).map { it.courseId })
    }

    @Test
    fun noClassesTodayOrTomorrowStaysOnTodayEmpty() {
        // 今天没课、明日也没课：不切模式，留在今天走「今天没有课」空态
        val state = buildTodayCoursesWidgetState(
            schedule = scheduleWithOnlyMonday(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 8 * 60,
            colors = paletteColors,
        )

        assertFalse(state.showingTomorrow)
        assertEquals(4, state.weekday)
        assertTrue(state.entries.isEmpty())
        assertTrue(state.visibleRows(limit = 3).isEmpty())
    }

    @Test
    fun keepsTodayBeforeLastClassEnds() {
        // 11:49（末节下课前一分钟）仍在今日模式
        val state = buildTodayCoursesWidgetState(
            schedule = scheduleWithTomorrow(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 11 * 60 + 49,
            colors = paletteColors,
        )

        assertFalse(state.showingTomorrow)
        assertEquals(listOf("c"), state.visibleRows(limit = 3).map { it.courseId })
    }

    @Test
    fun tomorrowModeRollsWeekNumberOnSunday() {
        // 周日全部上完、明日（周一）有课：周次 +1、星期回到 1
        val state = buildTodayCoursesWidgetState(
            schedule = weekendSchedule(),
            today = IsoDate.of(2026, 9, 13),
            nowMinute = 21 * 60,
            colors = paletteColors,
        )

        assertTrue(state.showingTomorrow)
        assertEquals(1, state.weekday)
        assertEquals(2, state.weekNumber)
        assertEquals(listOf("mon"), state.entries.map { it.courseId })
    }

    @Test
    fun stateWithoutScheduleCarriesWeekdayOnly() {
        val state = buildTodayCoursesWidgetState(
            schedule = null,
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 12 * 60,
            colors = paletteColors,
        )

        assertFalse(state.hasSchedule)
        assertEquals(4, state.weekday)
        assertTrue(state.entries.isEmpty())
    }

    @Test
    fun stateClampsWeekNumberAndMarksTheOngoingRow() {
        // 开学前：周号 0（与课表页一致）
        val before = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 8, 31),
            nowMinute = 0,
            colors = paletteColors,
        )
        assertEquals(0, before.weekNumber)

        // 学期内第 1 周、课程时间 10:10-11:50：10:30 时该行是当前节
        val inTerm = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 10 * 60 + 30,
            colors = paletteColors,
        )
        assertEquals(1, inTerm.weekNumber)
        assertEquals(listOf("c"), inTerm.entries.map { it.courseId })
        assertTrue(inTerm.entries.single().current)
        assertEquals(paletteColors.courseBar(CourseColor.Purple).toArgb(), inTerm.entries.single().barColor)
    }

    @Test
    fun snapshotRoundTripsThroughGlanceStateEncoding() {
        val state = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 10 * 60 + 30,
            colors = paletteColors,
        )

        assertEquals(state, decodeWidgetState(encodeWidgetState(state)))
        assertNull(decodeWidgetState("不是 JSON"))
    }

    @Test
    fun widgetStyleFallsBackToFollowSchedule() {
        // 无记录 / 无法识别：默认跟随课表；已知存储名往返一致
        assertEquals(WidgetStyle.FollowSchedule, widgetStyleFromStorage(null))
        assertEquals(WidgetStyle.FollowSchedule, widgetStyleFromStorage("Vintage"))
        assertEquals(WidgetStyle.FollowSchedule, widgetStyleFromStorage(""))
        WidgetStyle.entries.forEach { style ->
            assertEquals(style, widgetStyleFromStorage(style.name))
        }
    }

    @Test
    fun simpleStyleSnapshotCarriesSurfaceRowColors() {
        val state = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 10 * 60 + 30,
            colors = paletteColors,
        )
        val row = state.entries.single()
        // 简约高级：行卡底 surface、标题 onSurface、描述 secondaryText
        assertEquals(paletteColors.surface.toArgb(), row.cardColor)
        assertEquals(paletteColors.onSurface.toArgb(), row.titleColor)
        assertEquals(paletteColors.secondaryText.toArgb(), row.metaColor)
    }

    @Test
    fun brightFreshSnapshotCarriesCourseColoredRows() {
        // 明快清新：组件底 surface、补白卡页面灰 background，行卡 / 标题 / 描述取课程色系
        val fresh = paletteColors.copy(
            brightFresh = true,
            background = Color.White,
            placeholder = Color.LightGray,
        )
        val state = buildTodayCoursesWidgetState(
            schedule = schedule(),
            today = IsoDate.of(2026, 9, 10),
            nowMinute = 10 * 60 + 30,
            colors = fresh,
        )
        val row = state.entries.single()
        assertEquals(fresh.courseBar(CourseColor.Purple).toArgb(), row.barColor)
        assertEquals(fresh.courseCard(CourseColor.Purple).toArgb(), row.cardColor)
        assertEquals(fresh.courseTitle(CourseColor.Purple).toArgb(), row.titleColor)
        assertEquals(fresh.courseMeta(CourseColor.Purple).toArgb(), row.metaColor)
        // 快照可完整往返（含样式与逐行取色）
        assertEquals(state, decodeWidgetState(encodeWidgetState(state)))
        assertTrue(state.palette.brightFresh)
        assertEquals(Color.LightGray.toArgb(), state.palette.placeholder)
    }

    @Test
    fun widgetStyleHasThreeOptionsWithDistinctLabels() {
        assertEquals(3, WidgetStyle.entries.size)
        val labelResIds = WidgetStyle.entries.map { it.labelRes }
        assertEquals(labelResIds.size, labelResIds.distinct().size)
    }

    @Test
    fun nextRefreshPicksNearestBoundary() {
        val schedule = schedule()
        val now = localMillis(2026, 9, 10, 9, 0)
        val next = localCalendar(nextRefreshMillis(schedule, now))

        assertEquals(10, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(10, next.get(Calendar.MINUTE))
        assertEquals(10, next.get(Calendar.DAY_OF_MONTH))
    }

    @Test
    fun nextRefreshTicksEveryMinuteDuringClass() {
        // 上课期间行尾倒计时每分钟变：刚在上课时刻触发过（10:10）→ 下一分钟再刷
        val atStart = localCalendar(
            nextRefreshMillis(schedule(), localMillis(2026, 9, 10, 10, 10)),
        )
        assertEquals(10, atStart.get(Calendar.HOUR_OF_DAY))
        assertEquals(11, atStart.get(Calendar.MINUTE))

        // 课中任意秒数（10:30:45）→ 下一个整分钟 10:31:00
        val midClass = localCalendar(
            nextRefreshMillis(schedule(), localMillis(2026, 9, 10, 10, 30, second = 45)),
        )
        assertEquals(10, midClass.get(Calendar.HOUR_OF_DAY))
        assertEquals(31, midClass.get(Calendar.MINUTE))
        assertEquals(0, midClass.get(Calendar.SECOND))
    }

    @Test
    fun nextRefreshStopsMinuteTicksAfterClassEnds() {
        // 下课那一刻（11:50，end 不含）倒计时消失，不再逐分钟唤醒：下一位是次日零点
        val next = localCalendar(nextRefreshMillis(schedule(), localMillis(2026, 9, 10, 11, 50)))

        assertEquals(11, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, next.get(Calendar.MINUTE))
    }

    @Test
    fun nextRefreshFallsBackToMidnight() {
        val schedule = schedule()
        val now = localMillis(2026, 9, 10, 23, 0)
        val next = localCalendar(nextRefreshMillis(schedule, now))

        assertEquals(11, next.get(Calendar.DAY_OF_MONTH))
        assertEquals(0, next.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, next.get(Calendar.MINUTE))
    }

    private fun row(id: String, start: Int, end: Int) = WidgetCourseRow(
        courseId = id,
        name = id,
        location = "",
        barColor = 0,
        cardColor = 0,
        titleColor = 0,
        metaColor = 0,
        startMinute = start,
        endMinute = end,
        current = false,
    )

    /** 周四第 2 节 + 周五第 1、2 节：用来验证「今日上完 → 明日有课」的切换。 */
    private fun scheduleWithTomorrow(): Schedule = schedule(
        courses = listOf(
            course(id = "c", name = "电路原理", dayOfWeek = 4, startSlot = 2),
            course(id = "f", name = "大学英语", dayOfWeek = 5, startSlot = 1),
            course(id = "g", name = "线性代数", dayOfWeek = 5, startSlot = 2),
        ),
    )

    /** 只有周五第 1 节：今天（周四）没课，明日有课。 */
    private fun scheduleWithOnlyTomorrow(): Schedule = schedule(
        courses = listOf(course(id = "f", name = "大学英语", dayOfWeek = 5, startSlot = 1)),
    )

    /** 只有周一第 1 节：今天（周四）与明日（周五）都没课。 */
    private fun scheduleWithOnlyMonday(): Schedule = schedule(
        courses = listOf(course(id = "mon", name = "周一课", dayOfWeek = 1, startSlot = 1)),
    )

    /** 周四第 2 节 + 周五第 5 节（19:10–20:50）：明日行与「今天的 20:00」时间重叠。 */
    private fun scheduleWithTomorrowEveningClass(): Schedule = schedule(
        courses = listOf(
            course(id = "c", name = "电路原理", dayOfWeek = 4, startSlot = 2),
            course(id = "e", name = "晚课", dayOfWeek = 5, startSlot = 5),
        ),
    )

    /** 周日第 2 节 + 周一第 1 节，七天课表：验证跨周切换。 */
    private fun weekendSchedule(): Schedule = schedule(
        daysPerWeek = 7,
        courses = listOf(
            course(id = "sun", name = "周日课", dayOfWeek = 7, startSlot = 2),
            course(id = "mon", name = "周一课", dayOfWeek = 1, startSlot = 1),
        ),
    )

    private fun schedule(
        daysPerWeek: Int = 5,
        courses: List<CourseEntry> = listOf(
            course(id = "c", name = "电路原理", dayOfWeek = 4, startSlot = 2),
        ),
    ): Schedule = Schedule(
        id = "s",
        name = "测试课表",
        termStart = IsoDate.of(2026, 9, 7),
        termEnd = IsoDate.of(2026, 12, 27),
        daysPerWeek = daysPerWeek,
        courses = courses,
    )

    private fun course(
        id: String,
        name: String,
        dayOfWeek: Int,
        startSlot: Int,
    ): CourseEntry = CourseEntry(
        id = id,
        name = name,
        teacher = "",
        location = "学武楼 A206",
        dayOfWeek = dayOfWeek,
        startSlot = startSlot,
        weeks = WeekPattern.everyWeek(16),
        color = CourseColor.Purple,
    )

    private fun localMillis(
        year: Int,
        month: Int,
        day: Int,
        hour: Int,
        minute: Int,
        second: Int = 0,
    ): Long = GregorianCalendar(year, month - 1, day, hour, minute, second).timeInMillis

    private fun localCalendar(millis: Long): GregorianCalendar =
        GregorianCalendar().apply { timeInMillis = millis }
}
