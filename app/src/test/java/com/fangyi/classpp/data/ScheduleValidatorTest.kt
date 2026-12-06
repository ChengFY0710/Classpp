package com.fangyi.classpp.data

import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.CourseColor
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.DEFAULT_SLOTS
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.TimeSlotDef
import com.fangyi.classpp.data.model.WeekPattern
import com.fangyi.classpp.data.model.WeekSegment
import com.fangyi.classpp.data.model.Parity
import com.fangyi.classpp.data.model.defaultSlotsFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScheduleValidatorTest {

    // 2026-03-02 周一 ~ 2026-06-19 周五，16 整周（diff=109, 109%7=4）
    private val termStart = IsoDate.parse("2026-03-02")
    private val termEnd = IsoDate.parse("2026-06-19")

    private fun schedule(
        courses: List<CourseEntry> = emptyList(),
        daysPerWeek: Int = 5,
        slots: List<TimeSlotDef> = DEFAULT_SLOTS,
        start: IsoDate = termStart,
        end: IsoDate = termEnd,
        name: String = "2026春",
        adjustments: List<CourseAdjustment> = emptyList(),
    ) = Schedule(
        id = "s1", name = name, termStart = start, termEnd = end,
        daysPerWeek = daysPerWeek, slots = slots, courses = courses,
        adjustments = adjustments,
    )

    private fun adjust(
        id: String = "a1",
        courseId: String = "c1",
        fromWeek: Int = 1,
        toWeek: Int = 2,
        toDay: Int = 4,
        toStartSlot: Int = 1,
        toSpan: Int = 1,
        overridesExisting: Boolean = false,
    ) = CourseAdjustment(
        id = id,
        courseId = courseId,
        fromWeek = fromWeek,
        toWeek = toWeek,
        toDayOfWeek = toDay,
        toStartSlot = toStartSlot,
        toSpan = toSpan,
        overridesExisting = overridesExisting,
    )

    private fun course(
        id: String = "c1",
        day: Int = 3,
        startSlot: Int = 1,
        span: Int = 1,
        weeks: WeekPattern = WeekPattern.everyWeek(16),
        name: String = "微积分",
    ) = CourseEntry(
        id = id, name = name, teacher = "XX老师", location = "@学武楼 C201",
        dayOfWeek = day, startSlot = startSlot, span = span, weeks = weeks, color = CourseColor.Green,
    )

    private inline fun <reified T : ScheduleError> assertHas(errors: List<ScheduleError>) {
        assertTrue(
            "expected ${T::class.simpleName}, got: $errors",
            errors.any { it is T },
        )
    }

    private inline fun <reified T : ScheduleError> assertNo(errors: List<ScheduleError>) {
        assertFalse(
            "did not expect ${T::class.simpleName}, got: $errors",
            errors.any { it is T },
        )
    }

    // ---------- 设置规则 ----------

    @Test
    fun `valid schedule passes with zero errors`() {
        assertEquals(emptyList<ScheduleError>(), ScheduleValidator.validate(schedule()))
    }

    @Test
    fun `term start may be any weekday`() {
        // 原 R1「必须周一」已取消：周二、周三、周日开学都合法（第 1 周 = 开学日所在日历周）
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(start = IsoDate.parse("2026-03-03"))),
        )
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(start = IsoDate.parse("2026-03-04"))),
        )
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(start = IsoDate.parse("2026-03-08"))),
        )
    }

    @Test
    fun `R2 term end may fall on any weekday`() {
        // 周三结尾也合法：学期末周只上到周三
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(end = IsoDate.parse("2026-06-17"))),
        )
        // 周五、周日同样合法
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(end = IsoDate.parse("2026-06-19"))),
        )
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(end = IsoDate.parse("2026-06-21"))),
        )
    }

    @Test
    fun `R2 seven day mode may end on any weekday too`() {
        // 7 天模式不再要求周日结尾
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(daysPerWeek = 7, end = IsoDate.parse("2026-06-19"))),
        )
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(daysPerWeek = 7, end = IsoDate.parse("2026-06-21"))),
        )
    }

    @Test
    fun `R3 only rejects an end before the start`() {
        assertHas<ScheduleError.TermRangeInvalid>(
            ScheduleValidator.validate(
                schedule(start = IsoDate.parse("2026-03-02"), end = IsoDate.parse("2026-02-27")),
            ),
        )
        // 周三结尾不再算"非整周"
        assertNo<ScheduleError.TermRangeInvalid>(
            ScheduleValidator.validate(schedule(end = IsoDate.parse("2026-06-17"))),
        )
    }

    @Test
    fun `totalWeeks counts the week the end date falls in`() {
        // 周中结尾也归到它所在的日历周：周一是第 1 周的第 0 天，周三仍是第 1 周
        assertEquals(1, schedule(end = IsoDate.parse("2026-03-04")).totalWeeks)   // 周三
        assertEquals(1, schedule(end = IsoDate.parse("2026-03-08")).totalWeeks)   // 周日
        // 跨到下一周的第一天（周一）= 第 2 周
        assertEquals(2, schedule(end = IsoDate.parse("2026-03-09")).totalWeeks)
        // 16 周学期的周三 / 周日结尾都仍是第 16 周（周三停在周中，不额外多出一周）
        assertEquals(16, schedule(end = IsoDate.parse("2026-06-17")).totalWeeks)
        assertEquals(16, schedule(end = IsoDate.parse("2026-06-21")).totalWeeks)
    }

    /**
     * 开学日不是周一时，周数按**日历周**对齐：两端各取所在周的周一相减。
     * 2026-03-04 周三开学 ~ 2026-06-19 周五结束：第 1 周 = 03-02~03-08（含开学前的周一周二），
     * 末周 = 06-15~06-21，仍为 16 周。
     */
    @Test
    fun `totalWeeks aligns to calendar weeks for a non-monday start`() {
        val wednesday = schedule(start = IsoDate.parse("2026-03-04"), end = IsoDate.parse("2026-06-19"))
        assertEquals(16, wednesday.totalWeeks)

        // 结束日跨过整周边界（周二 06-16 所在周仍是 06-15 那周）不增周
        assertEquals(16, wednesday.copy(termEnd = IsoDate.parse("2026-06-16")).totalWeeks)
        // 结束日进入下一周（06-22 周一）即多出一周
        assertEquals(17, wednesday.copy(termEnd = IsoDate.parse("2026-06-22")).totalWeeks)
        // 单周学期：周六开学、同周周五结束 → 1 周
        assertEquals(
            1,
            schedule(start = IsoDate.parse("2026-03-07"), end = IsoDate.parse("2026-03-08")).totalWeeks,
        )
    }

    @Test
    fun `R14 a course may not end after the term end`() {
        // 末周只上到周三（2026-06-17）：同周周五的课没了落点
        val wednesdayEnd = schedule(
            end = IsoDate.parse("2026-06-17"),
            courses = listOf(course(day = 5, weeks = WeekPattern.everyWeek(16))),
        )
        assertHas<ScheduleError.TermEndInvalid>(ScheduleValidator.validate(wednesdayEnd))

        // 周一/周三的课仍放得下
        assertNo<ScheduleError.TermEndInvalid>(
            ScheduleValidator.validate(
                wednesdayEnd.copy(
                    courses = listOf(course(day = 3, weeks = WeekPattern.everyWeek(16))),
                ),
            ),
        )
    }

    /**
     * 学期结束日提前后，课程"最后一次上到哪天"必须能报给用户：
     * 7 天课表把结束日收成周三时，周日那门课要能报出 2026-06-21，
     * 否则界面只剩一句没有日期的错误（这里曾经直接把内部 id / 英文 message 漏给用户）。
     */
    @Test
    fun `term end error reports the real last class date`() {
        val errors = ScheduleValidator.validate(
            schedule(
                daysPerWeek = 7,
                end = IsoDate.parse("2026-06-17"),
                courses = listOf(course(day = 7, weeks = WeekPattern.everyWeek(16))),
            ),
        )
        val termEndError = errors.filterIsInstance<ScheduleError.TermEndInvalid>().single()

        assertEquals(IsoDate.parse("2026-06-21"), termEndError.date)
        assertEquals(7, termEndError.dayOfWeek)
        assertEquals("c1", termEndError.courseId)
    }

    @Test
    fun `R4 daysPerWeek only 5 or 7`() {
        assertHas<ScheduleError.DaysPerWeekInvalid>(ScheduleValidator.validate(schedule(daysPerWeek = 6)))
        assertHas<ScheduleError.DaysPerWeekInvalid>(ScheduleValidator.validate(schedule(daysPerWeek = 4)))
        assertNo<ScheduleError.DaysPerWeekInvalid>(ScheduleValidator.validate(schedule(daysPerWeek = 7,
            end = IsoDate.parse("2026-06-21"))))
    }

    /**
     * 节数边界样本：只看条数、不看时间内容（时间格式与顺序由 R6/R7 专测）。
     * 不用 [defaultSlotsFor]——它在 8:00–22:30 + 30 分钟课间的窗口里最多只能生成 29 节，
     * 撑不到 30 的上界，再高会返回 null（放不下）。
     */
    private fun slotsOf(count: Int) = List(count) { TimeSlotDef("8:00", "9:00") }

    @Test
    fun `R5 slot count bounds`() {
        // 上下界直接引 ScheduleValidator 的常量：节数上限曾按写死的 1–12 断言，上限放宽到
        // 30 后这条就过期了（13 节早已合法、断言却要它报错）。引常量后调边界这里自动同步
        assertHas<ScheduleError.SlotCountInvalid>(ScheduleValidator.validate(schedule(slots = emptyList())))
        assertHas<ScheduleError.SlotCountInvalid>(
            ScheduleValidator.validate(schedule(slots = slotsOf(ScheduleValidator.MAX_SLOTS + 1))),
        )
        assertNo<ScheduleError.SlotCountInvalid>(
            ScheduleValidator.validate(schedule(slots = slotsOf(ScheduleValidator.MAX_SLOTS))),
        )
        assertNo<ScheduleError.SlotCountInvalid>(
            ScheduleValidator.validate(schedule(slots = slotsOf(ScheduleValidator.MIN_SLOTS))),
        )
    }

    @Test
    fun `R5b slot duration bounds`() {
        // 分享/AI 导入经全量校验拦截非法时长：0/负数/超上界一律拒绝
        for (bad in listOf(0, -5, 9, 201)) {
            val errors = ScheduleValidator.validate(schedule().copy(slotDurationMinutes = bad))
            assertTrue(
                "duration $bad should be rejected, got: $errors",
                errors.any { it is ScheduleError.SlotDurationInvalid },
            )
        }
        // 边界值 10/200 合法
        for (good in listOf(10, 200)) {
            assertNo<ScheduleError.SlotDurationInvalid>(
                ScheduleValidator.validate(schedule().copy(slotDurationMinutes = good)),
            )
        }
    }

    @Test
    fun `R6 slot time format`() {
        val bad = listOf(TimeSlotDef("8:60", "9:40"))
        assertHas<ScheduleError.SlotTimeFormatInvalid>(ScheduleValidator.validate(schedule(slots = bad)))
        val bad2 = listOf(TimeSlotDef("8:00", "abc"))
        assertHas<ScheduleError.SlotTimeFormatInvalid>(ScheduleValidator.validate(schedule(slots = bad2)))
    }

    @Test
    fun `R7 slot order and overlap`() {
        // 倒序
        assertHas<ScheduleError.SlotOrderInvalid>(
            ScheduleValidator.validate(schedule(slots = listOf(TimeSlotDef("9:40", "8:00")))),
        )
        // 上一节结束晚于下一节开始（重叠）
        assertHas<ScheduleError.SlotOrderInvalid>(
            ScheduleValidator.validate(
                schedule(
                    slots = listOf(TimeSlotDef("8:00", "10:30"), TimeSlotDef("10:10", "11:50")),
                ),
            ),
        )
        // 首尾相接（0 分钟课间）合法
        assertNo<ScheduleError.SlotOrderInvalid>(
            ScheduleValidator.validate(
                schedule(slots = listOf(TimeSlotDef("8:00", "9:40"), TimeSlotDef("9:40", "11:10"))),
            ),
        )
    }

    @Test
    fun `R8 blank schedule name`() {
        assertHas<ScheduleError.InvalidScheduleName>(ScheduleValidator.validate(schedule(name = "  ")))
    }

    // ---------- 课程字段 ----------

    @Test
    fun `R9 weekend courses are kept when the view only has five days`() {
        // 5 天视图里的周六/周日课：保留、放行、只是不画 → 切回 7 天原样出现
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(courses = listOf(course(day = 6)))),
        )
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(schedule(courses = listOf(course(day = 7)))),
        )
        // 7 天模式同样放行（结束日改到周日，免得撞上"课排在学期结束之后"）
        val ok = ScheduleValidator.validate(
            schedule(
                courses = listOf(course(day = 7, weeks = WeekPattern.everyWeek(16))),
                daysPerWeek = 7,
                end = IsoDate.parse("2026-06-21"),
            ),
        )
        assertEquals(emptyList<ScheduleError>(), ok)
    }

    /**
     * 藏起来的课（落在当前天数之外）在**默认宽容口径**下连学期边界都不校验——这是
     * 「视图豁免」而非全局豁免：7 天课表把结束日收成周三后切 5 天，周日那门课的
     * "最后一天"晚于 termEnd，若照常报错，7→5 会被自己的课挡住再也切不回去
     * （daysPerWeek 是纯视图设置，setDaysPerWeek 不走全量校验）。
     * 设置类 mutator 传 includeHidden = true 走**严格口径**：藏起来的课照常参与
     * R10/R11/R14，禁止制造"切回 7 天视图才暴露"的非法数据。
     */
    @Test
    fun `R14 hidden weekend courses are exempt in the lenient scope but strict in settings mutators`() {
        val sevenDayEndWednesday = schedule(
            daysPerWeek = 7,
            end = IsoDate.parse("2026-06-17"),
            courses = listOf(course(day = 7, weeks = WeekPattern.everyWeek(16))),
        )
        assertHas<ScheduleError.TermEndInvalid>(ScheduleValidator.validate(sevenDayEndWednesday))

        // 同一个课表切到 5 天：默认口径下该课被藏起来，不再有任何错误（视图切换因此可逆）
        val fiveDay = sevenDayEndWednesday.copy(daysPerWeek = 5)
        assertEquals(emptyList<ScheduleError>(), ScheduleValidator.validate(fiveDay))

        // 严格口径（setTerm/setSlots 等设置类 mutator 用）：同一条非法数据现形
        assertHas<ScheduleError.TermEndInvalid>(
            ScheduleValidator.validate(fiveDay, includeHidden = true),
        )
        // 数据本身合法时，严格口径对隐藏课也放行（周末课 ≠ 非法）
        val validHidden = schedule(
            end = IsoDate.parse("2026-06-21"),
            courses = listOf(course(day = 7, weeks = WeekPattern.everyWeek(16))),
        )
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(validHidden, includeHidden = true),
        )
    }

    @Test
    fun `R10 span bounds`() {
        // 5 节制下 slot4+span5 → endSlot 8 越界
        assertHas<ScheduleError.CourseFieldInvalid>(
            ScheduleValidator.validate(schedule(courses = listOf(course(startSlot = 4, span = 5)))),
        )
        // span 上限 5（6 节制下也不允许 span=6）
        val sixSlots = schedule(
            courses = listOf(course(startSlot = 1, span = 6)),
            slots = defaultSlotsFor(6)!!,
        )
        assertHas<ScheduleError.CourseFieldInvalid>(ScheduleValidator.validate(sixSlots))
        // startSlot=0 非法
        assertHas<ScheduleError.CourseFieldInvalid>(
            ScheduleValidator.validate(schedule(courses = listOf(course(startSlot = 0)))),
        )
        // 恰好用满：slot1+span5 → endSlot 5 合法
        val full = schedule(courses = listOf(course(startSlot = 1, span = 5)))
        assertNo<ScheduleError.CourseFieldInvalid>(ScheduleValidator.validate(full))
    }

    @Test
    fun `R11 weeks beyond term and segment shape`() {
        // 总周数 16，weeks 到 17 → 拒
        assertHas<ScheduleError.WeeksBeyondTerm>(
            ScheduleValidator.validate(
                schedule(courses = listOf(course(weeks = WeekPattern(listOf(WeekSegment(1, 17)))))),
            ),
        )
        // start > end → 段形态错误
        assertHas<ScheduleError.WeekSegmentInvalid>(
            ScheduleValidator.validate(
                schedule(courses = listOf(course(weeks = WeekPattern(listOf(WeekSegment(8, 3)))))),
            ),
        )
        // start < 1 → 段形态错误
        assertHas<ScheduleError.WeekSegmentInvalid>(
            ScheduleValidator.validate(
                schedule(courses = listOf(course(weeks = WeekPattern(listOf(WeekSegment(0, 4)))))),
            ),
        )
        // 恰好到 16 合法
        assertNo<ScheduleError.WeeksBeyondTerm>(
            ScheduleValidator.validate(
                schedule(courses = listOf(course(weeks = WeekPattern(listOf(WeekSegment(1, 16)))))),
            ),
        )
    }

    @Test
    fun `R8 blank course name`() {
        assertHas<ScheduleError.CourseFieldInvalid>(
            ScheduleValidator.validate(schedule(courses = listOf(course(name = "   ")))),
        )
    }

    /**
     * R9 星期合法域：dayOfWeek 只能 1..7。0/8 这类 0-index 脏数据不再借"隐藏"豁免
     * 溜进库（此前它们永远不可见也删不掉）；1..7 内落在视图列数之外的课仍是合法隐藏课。
     */
    @Test
    fun `R9 dayOfWeek outside 1-7 is rejected`() {
        for (bad in listOf(0, 8)) {
            val errors = ScheduleValidator.validate(schedule(courses = listOf(course(day = bad))))
            val fieldError = errors.filterIsInstance<ScheduleError.CourseFieldInvalid>()
                .firstOrNull { it.reason == FieldReason.DayOutOfRange }
            assertNotNull("dayOfWeek $bad should be rejected, got: $errors", fieldError)
        }
        // 5 天模式下的周六/周日课仍合法（视图隐藏，非脏数据）
        assertEquals(
            emptyList<ScheduleError>(),
            ScheduleValidator.validate(
                schedule(
                    end = IsoDate.parse("2026-06-21"),
                    courses = listOf(course(day = 6), course(day = 7)),
                ),
            ),
        )
    }

    // ---------- R12 同格周数重叠矩阵 ----------

    @Test
    fun `R12 same day span intersect with intersecting weeks conflicts`() {
        val a = course(id = "a", day = 3, startSlot = 1, span = 2)
        // 完全包含：slot2 与 a 的 slot1-2 相交
        val b = course(id = "b", day = 3, startSlot = 2, span = 1)
        val errors = ScheduleValidator.validate(schedule(courses = listOf(a, b)))
        assertHas<ScheduleError.GridConflict>(errors)

        // 共用同一格
        val c = course(id = "c", day = 3, startSlot = 1, span = 1)
        val d = course(id = "d", day = 3, startSlot = 1, span = 1)
        assertHas<ScheduleError.GridConflict>(ScheduleValidator.validate(schedule(courses = listOf(c, d))))
    }

    @Test
    fun `R12 odd and even weeks do not conflict`() {
        val odd = course(id = "a", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(1, 16, Parity.ODD))))
        val even = course(id = "b", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(1, 16, Parity.EVEN))))
        assertNo<ScheduleError.GridConflict>(ScheduleValidator.validate(schedule(courses = listOf(odd, even))))
    }

    @Test
    fun `R12 ALL week course conflicts with ODD subset`() {
        val all = course(id = "a", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(1, 16, Parity.ALL))))
        val odd = course(id = "b", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(1, 8, Parity.ODD))))
        assertHas<ScheduleError.GridConflict>(ScheduleValidator.validate(schedule(courses = listOf(all, odd))))
    }

    @Test
    fun `R12 adjacent spans do not conflict`() {
        val a = course(id = "a", day = 3, startSlot = 1, span = 1)
        val b = course(id = "b", day = 3, startSlot = 2, span = 1)
        assertNo<ScheduleError.GridConflict>(ScheduleValidator.validate(schedule(courses = listOf(a, b))))
    }

    @Test
    fun `R12 different days never conflict`() {
        val a = course(id = "a", day = 2, startSlot = 1, span = 2)
        val b = course(id = "b", day = 4, startSlot = 1, span = 2)
        assertNo<ScheduleError.GridConflict>(ScheduleValidator.validate(schedule(courses = listOf(a, b))))
    }

    @Test
    fun `R12 disjoint weeks same cell pass`() {
        val first = course(id = "a", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(1, 8))))
        val second = course(id = "b", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(9, 16))))
        assertNo<ScheduleError.GridConflict>(ScheduleValidator.validate(schedule(courses = listOf(first, second))))
    }

    /**
     * R13 已知设计限制（现状文档化，产品决策未定，勿当作缺陷静默"修复"）：
     * R13 只按「同格 + 周数相交」判常规冲突，不考虑单次调课已把某个重叠课次移走。
     * 下例中 a、b 仅第 5 周同格重叠，而 b 的第 5 周已调去周四——最终课表实际无冲突，
     * 但 R13 仍报 GridConflict。若未来产品决定支持「调课解除同格冲突」，R13 需改为
     * 按实际 occurrence 逐周判定，复杂度较高，应单独立项。
     */
    @Test
    fun `R13 does not consider an adjustment moving the only overlapping occurrence away`() {
        val a = course(id = "a", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(1, 5, Parity.ODD)))) // {1, 3, 5}
        val b = course(id = "b", day = 3, startSlot = 1,
            weeks = WeekPattern(listOf(WeekSegment(5, 16))))            // {5..16}
        // b 的第 5 周课次调到周四第 1 节：调课本身完全合法
        val movedToThursday = adjust(courseId = "b", fromWeek = 5, toWeek = 5, toDay = 4, toStartSlot = 1)

        val errors = ScheduleValidator.validate(
            schedule(courses = listOf(a, b), adjustments = listOf(movedToThursday)),
        )
        // 现状：重叠周已被调走，R13 仍报同格冲突（R15 跳过被调走的课次，口径未同步到 R13）
        assertHas<ScheduleError.GridConflict>(errors)
    }

    // ---------- 整体行为 ----------

    @Test
    fun `returns all errors not fail-fast`() {
        val errors = ScheduleValidator.validate(
            schedule(
                name = "  ",
                daysPerWeek = 6,
                end = IsoDate.parse("2026-02-27"),
                courses = listOf(course(name = "")),
            ),
        )
        assertHas<ScheduleError.InvalidScheduleName>(errors)
        assertHas<ScheduleError.TermRangeInvalid>(errors)
        assertHas<ScheduleError.DaysPerWeekInvalid>(errors)
        assertHas<ScheduleError.CourseFieldInvalid>(errors)
        assertTrue("expected multiple errors, got $errors", errors.size >= 3)
    }

    @Test
    fun `grid conflict detected even when settings invalid`() {
        val errors = ScheduleValidator.validate(
            schedule(
                daysPerWeek = 6,
                courses = listOf(
                    course(id = "a", startSlot = 1, span = 2),
                    course(id = "b", startSlot = 2, span = 1),
                ),
            ),
        )
        assertHas<ScheduleError.GridConflict>(errors)
    }

    // ---------- 单次调课（R15） ----------

    @Test
    fun `adjustment moving one occurrence passes`() {
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course()),
                adjustments = listOf(adjust(fromWeek = 1, toWeek = 2, toDay = 4, toStartSlot = 2)),
            ),
        )
        assertEquals(emptyList<ScheduleError>(), errors)
    }

    @Test
    fun `adjustment source must be an occurrence of the course`() {
        val firstHalf = course(weeks = WeekPattern(listOf(WeekSegment(1, 8))))
        assertHas<ScheduleError.AdjustmentSourceInvalid>(
            ScheduleValidator.validate(
                schedule(courses = listOf(firstHalf), adjustments = listOf(adjust(fromWeek = 10))),
            ),
        )
    }

    @Test
    fun `adjustment target week must be within term`() {
        assertHas<ScheduleError.AdjustmentTargetInvalid>(
            ScheduleValidator.validate(
                schedule(courses = listOf(course()), adjustments = listOf(adjust(toWeek = 20))),
            ),
        )
    }

    @Test
    fun `adjustment target must fit in slot table`() {
        assertHas<ScheduleError.AdjustmentTargetInvalid>(
            ScheduleValidator.validate(
                schedule(
                    courses = listOf(course()),
                    adjustments = listOf(adjust(toStartSlot = 5, toSpan = 2)),
                ),
            ),
        )
    }

    @Test
    fun `adjustment target must differ from source`() {
        assertHas<ScheduleError.AdjustmentUnchanged>(
            ScheduleValidator.validate(
                schedule(
                    courses = listOf(course()),
                    adjustments = listOf(adjust(fromWeek = 1, toWeek = 1, toDay = 3, toStartSlot = 1)),
                ),
            ),
        )
    }

    @Test
    fun `duplicate adjustment for same occurrence rejected`() {
        assertHas<ScheduleError.AdjustmentDuplicate>(
            ScheduleValidator.validate(
                schedule(
                    courses = listOf(course()),
                    adjustments = listOf(adjust(id = "a1"), adjust(id = "a2")),
                ),
            ),
        )
    }

    @Test
    fun `adjustment conflicts with a course meeting in target week`() {
        val other = course(id = "c2", day = 4, startSlot = 2, name = "大学物理")
        assertHas<ScheduleError.AdjustmentConflict>(
            ScheduleValidator.validate(
                schedule(
                    courses = listOf(course(), other),
                    adjustments = listOf(adjust(toWeek = 2, toDay = 4, toStartSlot = 2)),
                ),
            ),
        )
    }

    @Test
    fun `overriding adjustment may cover a course on the target day`() {
        // 调休口径：调过来的课直接盖掉目标日原有课，不再报冲突（被覆盖的课数据仍保留）
        val other = course(id = "c2", day = 4, startSlot = 2, name = "大学物理")
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course(), other),
                adjustments = listOf(
                    adjust(toWeek = 2, toDay = 4, toStartSlot = 2, overridesExisting = true),
                ),
            ),
        )
        assertEquals(emptyList<ScheduleError>(), errors)
    }

    @Test
    fun `non overriding adjustment ignores a course already covered that week`() {
        // 目标日的大学物理已被覆盖卡盖掉、当周不显示：另一条调课落到同一时间不该点名它
        val other = course(id = "c2", day = 4, startSlot = 2, span = 2, name = "大学物理")
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course(), other, course(id = "c3", name = "线性代数")),
                adjustments = listOf(
                    adjust(id = "a1", toWeek = 2, toDay = 4, toStartSlot = 2, overridesExisting = true),
                    adjust(id = "a2", courseId = "c3", toWeek = 2, toDay = 4, toStartSlot = 3),
                ),
            ),
        )
        assertNo<ScheduleError.AdjustmentConflict>(errors)
    }

    @Test
    fun `overriding adjustment may cover an earlier adjustment card`() {
        // 目标日已有一张单次调课卡，调休调过来的课同样直接覆盖它
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course(), course(id = "c2", day = 5, startSlot = 1, span = 2)),
                adjustments = listOf(
                    adjust(id = "a1", courseId = "c1", toWeek = 2, toDay = 5, toStartSlot = 1, toSpan = 2),
                    adjust(id = "a2", courseId = "c2", toWeek = 2, toDay = 5, toStartSlot = 1, toSpan = 2, overridesExisting = true),
                ),
            ),
        )
        assertNo<ScheduleError.AdjustmentConflict>(errors)
        assertEquals(emptyList<ScheduleError>(), errors)
    }

    @Test
    fun `adjustment may use a slot freed by another adjustment`() {
        val c1 = course(id = "c1", day = 3, startSlot = 1)
        val c2 = course(
            id = "c2",
            day = 4,
            startSlot = 2,
            name = "大学物理",
            weeks = WeekPattern(listOf(WeekSegment(1, 8))),
        )
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(c1, c2),
                adjustments = listOf(
                    // c1 第 1 周 → 第 2 周周四第 2 节；c2 第 2 周那一次被调去第 10 周，
                    // 所以目标格在 c2 的原周里是空的
                    adjust(id = "a1", courseId = "c1", fromWeek = 1, toWeek = 2, toDay = 4, toStartSlot = 2),
                    adjust(id = "a2", courseId = "c2", fromWeek = 2, toWeek = 10, toDay = 4, toStartSlot = 2),
                ),
            ),
        )
        assertNo<ScheduleError.AdjustmentConflict>(errors)
    }

    @Test
    fun `inactive alternating course does not block target`() {
        val odd = course(
            id = "c2",
            day = 4,
            startSlot = 2,
            weeks = WeekPattern(listOf(WeekSegment(1, 8, Parity.ODD))),
        )
        // 目标第 2 周（双周）该格本来就不上课
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course(), odd),
                adjustments = listOf(adjust(toWeek = 2, toDay = 4, toStartSlot = 2)),
            ),
        )
        assertNo<ScheduleError.AdjustmentConflict>(errors)
    }

    @Test
    fun `moving to a week where the same course already meets conflicts`() {
        // 第 2 周原课次还在同一天同一节，调课卡不能再占同一格
        assertHas<ScheduleError.AdjustmentConflict>(
            ScheduleValidator.validate(
                schedule(
                    courses = listOf(course()),
                    adjustments = listOf(adjust(fromWeek = 1, toWeek = 2, toDay = 3, toStartSlot = 1)),
                ),
            ),
        )
    }

    @Test
    fun `moving to a week the course does not normally meet passes`() {
        val firstHalf = course(weeks = WeekPattern(listOf(WeekSegment(1, 8))))
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(firstHalf),
                adjustments = listOf(adjust(fromWeek = 1, toWeek = 10, toDay = 3, toStartSlot = 1)),
            ),
        )
        assertEquals(emptyList<ScheduleError>(), errors)
    }

    @Test
    fun `same week same day different slot passes`() {
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course()),
                adjustments = listOf(adjust(fromWeek = 1, toWeek = 1, toDay = 3, toStartSlot = 2)),
            ),
        )
        assertEquals(emptyList<ScheduleError>(), errors)
    }

    @Test
    fun `weekend target allowed in five day schedule`() {
        // 5 天视图不画周末列，但周末本身是合法落点；日视图/通知仍会提醒
        val errors = ScheduleValidator.validate(
            schedule(
                courses = listOf(course()),
                adjustments = listOf(adjust(toWeek = 2, toDay = 6, toStartSlot = 1)),
            ),
        )
        assertEquals(emptyList<ScheduleError>(), errors)
    }
}
