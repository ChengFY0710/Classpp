package com.fangyi.classpp.data

import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatRule
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.TodoTimeKind
import com.fangyi.classpp.data.model.TodoUrgency
import java.util.GregorianCalendar
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TodoQueryTest {

    private val d0610 = IsoDate.parse("2026-06-10")
    private val d0611 = IsoDate.parse("2026-06-11")
    private val d0612 = IsoDate.parse("2026-06-12")
    private val d0613 = IsoDate.parse("2026-06-13")
    private val d0615 = IsoDate.parse("2026-06-15")
    private val d0616 = IsoDate.parse("2026-06-16")
    private val d0617 = IsoDate.parse("2026-06-17")
    private val d0618 = IsoDate.parse("2026-06-18")
    private val d0619 = IsoDate.parse("2026-06-19")
    private val d0620 = IsoDate.parse("2026-06-20")

    private val lab = testTodo(
        id = "t1",
        name = "Physics Lab",
        note = "带上数据",
        location = "实验楼 301",
        tags = listOf("物理"),
        urgency = TodoUrgency.Critical,
        dates = listOf(d0610, d0615),
        timeKind = TodoTimeKind.AllDay,
        deadlineDate = d0618,
        deadlineMinute = 600,
        steps = listOf(testStep("s1", title = "打印讲义")),
        createdAtMillis = 100,
    )
    private val essay = testTodo(
        id = "t2",
        name = "写论文",
        tags = listOf("写作"),
        urgency = TodoUrgency.Medium,
        deadlineDate = d0620,
        deadlineMinute = 1439,
        createdAtMillis = 300,
    )
    private val done1 = testTodo(id = "t3", name = "买书", completed = true, completedAtMillis = 500, createdAtMillis = 200)

    private val all = listOf(lab, essay, done1)

    @Test
    fun `default filter returns everything`() {
        assertEquals(all, all.filterTodos(TodoFilter()))
    }

    @Test
    fun `keyword matches name note location and step titles case-insensitively`() {
        assertEquals(listOf(lab), all.filterTodos(TodoFilter(keyword = "physics")))
        assertEquals(listOf(lab), all.filterTodos(TodoFilter(keyword = "数据")))
        assertEquals(listOf(lab), all.filterTodos(TodoFilter(keyword = "实验楼")))
        assertEquals(listOf(lab), all.filterTodos(TodoFilter(keyword = "讲义")))
        assertEquals(emptyList<com.fangyi.classpp.data.model.Todo>(), all.filterTodos(TodoFilter(keyword = "不存在")))
    }

    @Test
    fun `tags match any`() {
        assertEquals(listOf(lab, essay), all.filterTodos(TodoFilter(tags = setOf("物理", "写作"))))
        assertEquals(listOf(lab), all.filterTodos(TodoFilter(tags = setOf("物理"))))
    }

    @Test
    fun `urgencies match any`() {
        assertEquals(
            listOf(lab, essay),
            all.filterTodos(TodoFilter(urgencies = setOf(TodoUrgency.Critical, TodoUrgency.Medium))),
        )
    }

    @Test
    fun `completed filter`() {
        assertEquals(listOf(done1), all.filterTodos(TodoFilter(completed = true)))
        assertEquals(listOf(lab, essay), all.filterTodos(TodoFilter(completed = false)))
    }

    @Test
    fun `date range hits if any date falls inside`() {
        val filter = TodoFilter(datesFrom = d0612, datesTo = d0618)
        assertEquals(listOf(lab), all.filterTodos(filter)) // 06-15 命中

        val narrow = TodoFilter(datesFrom = d0616, datesTo = d0617)
        assertEquals(emptyList<com.fangyi.classpp.data.model.Todo>(), all.filterTodos(narrow))
    }

    @Test
    fun `deadline range excludes todos without deadline`() {
        assertEquals(listOf(lab), all.filterTodos(TodoFilter(deadlineFrom = d0610, deadlineTo = d0618)))
        assertEquals(listOf(essay), all.filterTodos(TodoFilter(deadlineFrom = d0620, deadlineTo = d0620)))
        assertEquals(
            emptyList<com.fangyi.classpp.data.model.Todo>(),
            all.filterTodos(TodoFilter(deadlineFrom = IsoDate.parse("2026-07-01"))),
        )
    }

    @Test
    fun `conditions combine with and`() {
        val filter = TodoFilter(urgencies = setOf(TodoUrgency.Critical), completed = false, keyword = "lab")
        assertEquals(listOf(lab), all.filterTodos(filter))
    }

    // ---------- 排序 ----------

    @Test
    fun `sort by deadline puts no-deadline last`() {
        val list = listOf(done1, essay, lab) // 乱序
        assertEquals(listOf(lab, essay, done1), list.sortedFor(TodoSort.Deadline)) // 06-18 10:00 < 06-20
    }

    @Test
    fun `sort by deadline breaks tie on minute`() {
        val a = testTodo(id = "a", name = "A", deadlineDate = d0618, deadlineMinute = 900)
        val b = testTodo(id = "b", name = "B", deadlineDate = d0618, deadlineMinute = 540)
        assertEquals(listOf(b, a), listOf(a, b).sortedFor(TodoSort.Deadline))
    }

    @Test
    fun `sort by urgency direction`() {
        val list = listOf(done1, essay, lab)
        // 降序 = 紧急度高在前（Critical > Medium > Low）
        assertEquals(listOf(lab, essay, done1), list.sortedFor(TodoSort.Urgency))
        // 升序 = 紧急度低在前
        assertEquals(listOf(done1, essay, lab), list.sortedFor(TodoSort.Urgency, descending = false))
    }

    @Test
    fun `sort by created direction`() {
        val list = listOf(lab, essay, done1) // 创建时刻 100 / 300 / 200
        // 降序 = 创建早的在前
        assertEquals(listOf(lab, done1, essay), list.sortedFor(TodoSort.Created))
        // 升序 = 新在前
        assertEquals(listOf(essay, done1, lab), list.sortedFor(TodoSort.Created, descending = false))
    }

    @Test
    fun `sort by name`() {
        val c = testTodo(id = "c", name = "Alpha")
        val a = testTodo(id = "a", name = "Beta")
        val b = testTodo(id = "b", name = "Alpha2")
        assertEquals(listOf(c, b, a), listOf(a, b, c).sortedFor(TodoSort.Name))
    }

    @Test
    fun `non-deadline sorts break tie on nearer deadline`() {
        // 同紧急度并列：截止近的在前（同日按时刻），无截止的排该组最后
        val far = testTodo(id = "far", name = "远截止", urgency = TodoUrgency.High, deadlineDate = d0620, deadlineMinute = 600)
        val near = testTodo(id = "near", name = "近截止", urgency = TodoUrgency.High, deadlineDate = d0618, deadlineMinute = 900)
        val none = testTodo(id = "none", name = "无截止", urgency = TodoUrgency.High)
        val sameDay = testTodo(id = "same", name = "同日按时刻", urgency = TodoUrgency.High, deadlineDate = d0618, deadlineMinute = 480)
        assertEquals(
            listOf(sameDay, near, far, none),
            listOf(far, none, near, sameDay).sortedFor(TodoSort.Urgency),
        )
    }

    @Test
    fun `non-deadline sorts keep own dimension as primary key`() {
        // 并列键只救并列：紧急度高但截止远的，仍排在紧急度低但截止近的前面
        val criticalFar = testTodo(id = "cf", name = "紧急但截止远", urgency = TodoUrgency.Critical, deadlineDate = d0620, deadlineMinute = 600)
        val lowNear = testTodo(id = "ln", name = "不急但截止近", urgency = TodoUrgency.Low, deadlineDate = d0618, deadlineMinute = 600)
        assertEquals(listOf(criticalFar, lowNear), listOf(lowNear, criticalFar).sortedFor(TodoSort.Urgency))
    }

    @Test
    fun `course detail sort orders by deadline desc then no-deadline by todo time`() {
        val early = testTodo(id = "early", deadlineDate = d0618, deadlineMinute = 600)
        val sameDayLateMinute = testTodo(id = "sameDay", deadlineDate = d0618, deadlineMinute = 900)
        val late = testTodo(id = "late", deadlineDate = d0620, deadlineMinute = 600)
        val morning = testTodo(
            id = "morning",
            dates = listOf(d0610),
            timeKind = TodoTimeKind.Period,
            startMinute = 540,
            endMinute = 600,
        )
        val evening = testTodo(
            id = "evening",
            dates = listOf(d0610),
            timeKind = TodoTimeKind.Period,
            startMinute = 1080,
            endMinute = 1140,
        )
        val allDay = testTodo(id = "allDay", dates = listOf(d0610), timeKind = TodoTimeKind.AllDay)
        val multiDate = testTodo(id = "multi", dates = listOf(d0615, d0611))
        val noDate = testTodo(id = "noDate")
        val shuffled = listOf(noDate, late, multiDate, evening, sameDayLateMinute, allDay, early, morning)
        // 有截止：截止早的在前（同日按时刻）；无截止在后：按首个待办日期，同日按开始时刻，
        // 全天/无时刻垫后；无日期垫底
        assertEquals(
            listOf(early, sameDayLateMinute, late, morning, evening, allDay, multiDate, noDate),
            shuffled.sortedForCourseDetail(),
        )
    }

    // ---------- 逾期判定 ----------

    @Test
    fun `overdue when deadline date has passed`() {
        // 截止 06-18 10:00：次日即逾期，当天时刻未到不算
        assertTrue(lab.isOverdue(IsoDate.parse("2026-06-19"), nowMinute = 0))
        assertFalse(lab.isOverdue(d0618, nowMinute = 599))
        assertFalse(essay.isOverdue(d0618, nowMinute = 1439)) // 截止 06-20，未到
    }

    @Test
    fun `overdue on deadline day only after the minute`() {
        val todo = testTodo(deadlineDate = d0618, deadlineMinute = 600)
        assertFalse(todo.isOverdue(d0618, nowMinute = 599))
        assertFalse(todo.isOverdue(d0618, nowMinute = 600)) // 截止那一分钟还没过
        assertTrue(todo.isOverdue(d0618, nowMinute = 601))
    }

    @Test
    fun `deadline day without minute is not overdue that day`() {
        val todo = testTodo(deadlineDate = d0618)
        assertFalse(todo.isOverdue(d0618, nowMinute = 1439))
        assertTrue(todo.isOverdue(IsoDate.parse("2026-06-19"), nowMinute = 0))
    }

    @Test
    fun `no deadline is never overdue`() {
        assertFalse(testTodo().isOverdue(d0618, nowMinute = 1439))
    }

    @Test
    fun `completed todo is never overdue`() {
        val todo = testTodo(deadlineDate = d0610, completed = true, completedAtMillis = 1)
        assertFalse(todo.isOverdue(d0618, nowMinute = 0))
    }

    // ---------- 待办时间覆盖日期（日历待办小点） ----------

    @Test
    fun `covered dates are explicit dates clipped to window`() {
        // lab dates = 06-10 / 06-15，截止 06-18——截止日期不算待办时间
        assertEquals(setOf(d0610, d0615), listOf(lab).datesCoveredWithin(d0610, d0615))
        assertEquals(setOf(d0615), listOf(lab).datesCoveredWithin(d0612, d0616))
        assertEquals(emptySet<IsoDate>(), listOf(lab).datesCoveredWithin(d0616, d0617))
    }

    @Test
    fun `repeat occurrences expand from anchor and clip to window`() {
        val weekly = testTodo(
            id = "r1",
            dates = listOf(d0610), // 2026-06-10 是周三：锚周起每周三一期
            repeat = RepeatRule(type = RepeatType.Weekly),
        )
        assertEquals(setOf(d0610, d0617), listOf(weekly).datesCoveredWithin(d0610, d0617))
        // 窗口晚于锚日（翻月浏览）：只剩窗内的分期
        assertEquals(setOf(d0617), listOf(weekly).datesCoveredWithin(d0616, d0620))
        // 锚日晚于窗口：没有任何分期
        assertEquals(emptySet<IsoDate>(), listOf(weekly).datesCoveredWithin(d0612, d0615))
    }

    @Test
    fun `recorded occurrences count even when rule no longer produces them`() {
        // 规则修改后不再产生的历史分期（已记账的完成分期）仍算那天有待办：
        // 周三规则不产生 06-15（周一），但记录在案就照样覆盖
        val moved = testTodo(
            id = "r2",
            dates = listOf(d0610),
            repeat = RepeatRule(type = RepeatType.Weekly),
            completedOccurrences = listOf(d0615),
        )
        assertEquals(setOf(d0610, d0615, d0617), listOf(moved).datesCoveredWithin(d0610, d0620))
    }

    @Test
    fun `todos without dates or deadline cover nothing`() {
        assertEquals(emptySet<IsoDate>(), listOf(done1).datesCoveredWithin(d0610, d0620))
        assertEquals(emptySet<IsoDate>(), emptyList<com.fangyi.classpp.data.model.Todo>().datesCoveredWithin(d0610, d0620))
    }

    // ---------- 无待办时间、只有截止：创建 → 截止整段覆盖 ----------

    @Test
    fun `deadline-only todo covers creation to deadline`() {
        val homework = testTodo(
            id = "e1",
            deadlineDate = d0618,
            createdAtMillis = localMillis(d0612),
        )
        // 创建日到截止日（含两端）整段都算有待办
        val expected = (d0612.epochDay..d0618.epochDay).mapTo(mutableSetOf()) { IsoDate(it) }
        assertEquals(expected, listOf(homework).datesCoveredWithin(d0610, d0620))
        // 窗口只取显示中的格子：两端都裁到窗口内
        assertEquals(setOf(d0615, d0616), listOf(homework).datesCoveredWithin(d0615, d0616))
        assertEquals(setOf(d0612, IsoDate(d0612.epochDay + 1)), listOf(homework).datesCoveredWithin(d0610, d0613))
        // 窗口整体落在跨期之外：没有覆盖
        assertEquals(emptySet<IsoDate>(), listOf(homework).datesCoveredWithin(d0610, d0611))
        assertEquals(emptySet<IsoDate>(), listOf(homework).datesCoveredWithin(d0619, d0620))
    }

    @Test
    fun `todo dates win over deadline span`() {
        // 有待办时间（dates 非空）时以待办时间为准：截止日不铺开（lab 只有 06-10 / 06-15）
        assertEquals(setOf(d0610, d0615), listOf(lab).datesCoveredWithin(d0610, d0620))
    }

    @Test
    fun `deadline-only todo created after deadline collapses to deadline day`() {
        val late = testTodo(deadlineDate = d0615, createdAtMillis = localMillis(d0618))
        assertEquals(setOf(d0615), listOf(late).datesCoveredWithin(d0610, d0620))
    }

    @Test
    fun `deadline-only todo without creation time covers nothing`() {
        // createdAtMillis = 0（旧文件未补齐）：不按 1970 假日期铺开
        val legacy = testTodo(deadlineDate = d0618)
        assertEquals(emptySet<IsoDate>(), listOf(legacy).datesCoveredWithin(d0610, d0620))
    }

    /** 本地时区某天正午的时刻戳：换算回本地日期稳定，不受夏令时午夜跳变影响 */
    private fun localMillis(date: IsoDate): Long {
        val (year, month, day) = date.yearMonthDay()
        return GregorianCalendar().apply {
            clear()
            set(year, month - 1, day, 12, 0, 0)
        }.timeInMillis
    }
}
