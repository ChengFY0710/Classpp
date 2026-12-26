package com.fangyi.classpp.data

import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.overlappingCourses

/**
 * 某门课在某周课表中的一次呈现。
 *
 * [adjustment] 非空 = 这是一张**调课卡**：它的有效上课位置取 [CourseAdjustment] 的目标值，
 * 而 [course] 仍保留原条目的星期/节次/跨度——UI 用原值显示"原 周三 第1-2节"。
 */
data class CourseOccurrence(
    val course: CourseEntry,
    /** 该周是否真上课（false = 本周不上，UI 按 showInactiveCourses 决定灰显或隐藏） */
    val active: Boolean,
    /** 非空 = 本次是单次调课卡 */
    val adjustment: CourseAdjustment? = null,
) {
    /** 有效星期：调课卡取目标星期，常规课取原值 */
    val dayOfWeek: Int get() = adjustment?.toDayOfWeek ?: course.dayOfWeek

    /** 有效起始节：调课卡取目标起始节 */
    val startSlot: Int get() = adjustment?.toStartSlot ?: course.startSlot

    /** 有效跨度：调课卡取目标跨度 */
    val span: Int get() = adjustment?.toSpan ?: course.span

    val endSlot: Int get() = startSlot + span - 1

    val adjusted: Boolean get() = adjustment != null

    /** 有效教师：调课可单独改，null 沿用原课程 */
    val teacher: String get() = adjustment?.teacher ?: course.teacher

    /** 有效地点：调课可单独改，null 沿用原课程 */
    val location: String get() = adjustment?.location ?: course.location
}

/** 调课卡占用的节次区间（[CourseAdjustment.toStartSlot] 起 [CourseAdjustment.toSpan] 节） */
private fun CourseAdjustment.slotRange(): IntRange = toStartSlot..(toStartSlot + toSpan - 1)

/** 两个节次区间是否相交；空区间（start > end）恒不相交 */
private fun IntRange.overlaps(other: IntRange): Boolean =
    !isEmpty() && !other.isEmpty() && first <= other.last && other.first <= last

/**
 * [date] 落在第几个教学周（第 1 周 = termStart 所在日历周，可为 0 / 负数 / 超过总周数）。
 * 与 [ScheduleRepository.calendarWeek] 同一公式，供纯函数与下游共用。
 */
fun Schedule.weekOf(date: IsoDate): Int =
    ((date.mondayOfWeek() - termStart.mondayOfWeek()).toInt() / 7) + 1

/**
 * 第 [week] 周的全部课次：常规课 + 调入的调课卡，**源课次被调走则整条不再出现**。
 *
 * - `week < 1`（开学前）保持旧口径：全部课程 `active = false`，不应用调课；
 * - **学期日期边界**：开学日是周中某天时，第 1 周里早于 termStart 的那几天尚未开学；
 *   termEnd 停在周中时，末周里晚于它的那几天已放假。每门课按真实日期判定
 *   （第 N 周周一 + 星期偏移，与 R14 同口径）：落在 `termStart..termEnd` 之外的一律
 *   `active = false`，网格置灰或隐藏、日视图/通知/小组件不再把它们当"要上的课"；
 * - 常规课仍按 [CourseEntry.weeks] 决定 active；调课卡恒为 active（它是一次真实要上的课），
 *   目标日期越出学期（正常数据被 R15 拦住，不会出现）时不加入；
 * - **覆盖**：调入本周的调课卡先占位（`overridesExisting` 的卡优先，同级后添加者优先），
 *   与占位卡节次相交的**本周要上的**常规课次、以及更早的调课卡本周不再出现。被覆盖的课
 *   只是不显示，[Schedule.courses] 原样保留——删除那条调课卡后它们自动回来；
 * - 顺序沿用原课程列表顺序，调课卡追加在后。交替课的"先添加者补位"规则因此不受影响
 *   （调课卡先占位，被覆盖的交替课不再参与补位）。
 */
fun List<CourseEntry>.occurrencesForWeek(
    week: Int,
    termStart: IsoDate,
    termEnd: IsoDate,
    adjustments: List<CourseAdjustment> = emptyList(),
): List<CourseOccurrence> {
    if (week < 1) return map { CourseOccurrence(it, active = false) }

    // 第 N 周的日历锚点：与 datesForWeek 同式（第 1 周 = termStart 所在日历周）
    val weekMonday = termStart.mondayOfWeek() + (week - 1) * 7

    val movedSources = adjustments
        .filter { it.fromWeek == week }
        .mapTo(HashSet()) { it.courseId }

    // 调入本周的调课卡（目标日期须落在学期内），按「override 优先、同级后添加优先」排序：
    // 先占位的卡显示，后到且与它相交的卡被覆盖
    val coursesById = associateBy { it.id }
    val incoming = adjustments.withIndex()
        .filter { (_, adjustment) ->
            adjustment.toWeek == week &&
                adjustment.courseId in coursesById &&
                (weekMonday + (adjustment.toDayOfWeek - 1)).epochDay in
                termStart.epochDay..termEnd.epochDay
        }
        .sortedWith(
            compareByDescending<IndexedValue<CourseAdjustment>> { it.value.overridesExisting }
                .thenByDescending { it.index },
        )

    val occupied = mutableListOf<Pair<Int, IntRange>>()
    val cards = ArrayList<CourseOccurrence>(incoming.size)
    for ((_, adjustment) in incoming) {
        val range = adjustment.slotRange()
        if (occupied.any { (day, slots) -> day == adjustment.toDayOfWeek && slots.overlaps(range) }) {
            continue
        }
        occupied += adjustment.toDayOfWeek to range
        cards += CourseOccurrence(coursesById.getValue(adjustment.courseId), active = true, adjustment = adjustment)
    }

    val result = ArrayList<CourseOccurrence>(size + cards.size)
    for (course in this) {
        if (course.id in movedSources) continue
        val courseDate = weekMonday + (course.dayOfWeek - 1)
        val active = course.weeks.contains(week) && courseDate.epochDay in termStart.epochDay..termEnd.epochDay
        // 只覆盖本周真要上的课；本周不上的交替课保留（置灰 / 色条口径不变）
        val covered = active && occupied.any { (day, slots) ->
            day == course.dayOfWeek && slots.overlaps(course.startSlot..course.endSlot)
        }
        if (covered) continue
        result += CourseOccurrence(course, active = active)
    }
    result += cards
    return result
}

/** 第 [week] 周的全部课次（学期边界与调课/覆盖规则见列表版同名扩展），课表自带起止日 */
fun Schedule.occurrencesForWeek(week: Int): List<CourseOccurrence> =
    courses.occurrencesForWeek(week, termStart, termEnd, adjustments)

/**
 * 交替课程堆叠卡的一项：组内课程 + 该课程在参考周是否在课（[activeThisWeek]）。
 * 课程详情浮层按 [Schedule.alternateCourseCards] 的顺序渲染，非本周项在标题卡描述开头
 * 以 Primary 色标「非本周」。
 */
data class AlternateCourseCard(
    val course: CourseEntry,
    val activeThisWeek: Boolean,
)

/**
 * 课程详情交替课程堆叠的排序口径：返回 [entry] 所在交替组（同一天 span 相交，含自身）的
 * 全部成员及各自在 [referenceWeek] 是否在课，按「active 降序 → 是否 entry 降序 → 原列表
 * 顺序」排好。
 *
 * - 交替组恒按 [entry] 原课程的星期 / 起始节 / 跨度判定（调课卡不按调课目标位置重新分组）；
 * - active 与课表卡片「本周是否上课」同一口径：`occurrencesForWeek(referenceWeek)` 中存在
 *   该课程的 active 课次（含调入本周的调课卡）；[referenceWeek] 为 0 或超出 `1..totalWeeks`
 *   时全组视为非本周；
 * - [entryAdjustedThisWeek] 为 true（调课卡详情且 referenceWeek == 调课目标周）时 [entry]
 *   强制视为本周在课：即使常规周规律不含该周也排第一、不带「非本周」。
 */
fun Schedule.alternateCourseCards(
    entry: CourseEntry,
    referenceWeek: Int,
    entryAdjustedThisWeek: Boolean = false,
): List<AlternateCourseCard> {
    val group = courses.overlappingCourses(entry.dayOfWeek, entry.startSlot, entry.endSlot)
        .let { members -> if (members.any { it.id == entry.id }) members else members + entry }
    val activeIds: Set<String> = if (referenceWeek in 1..totalWeeks) {
        occurrencesForWeek(referenceWeek)
            .filter { it.active }
            .mapTo(HashSet()) { it.course.id }
    } else {
        emptySet()
    }
    val order = group.withIndex().associate { (index, course) -> course.id to index }
    return group
        .map { course ->
            AlternateCourseCard(
                course = course,
                activeThisWeek = (entryAdjustedThisWeek && course.id == entry.id) ||
                    course.id in activeIds,
            )
        }
        .sortedWith(
            compareByDescending<AlternateCourseCard> { it.activeThisWeek }
                .thenByDescending { it.course.id == entry.id }
                .thenBy { order[it.course.id] ?: Int.MAX_VALUE },
        )
}

/**
 * [date] 这一天真正要上的课（含调课），按起始节排序。日视图、上课提醒与"下一节课"
 * 共用这一口径：源课次在源日期消失，调课卡在目标日期以目标节次出现，被调课卡覆盖的
 * 常规课次当天不再计入（删除调课即还原）。
 *
 * 日期边界先于周号判断：早于 termStart 或晚于 termEnd 的日期一律无课——周号只对齐
 * 日历周（开学日是周中时，第 1 周里开学前的那几天、末周里 termEnd 之后的那几天
 * 都不再产出课次），学期结束后的隐藏周末课也不会再被日视图计为"这天有课"。
 */
fun Schedule.occurrencesOn(date: IsoDate): List<CourseOccurrence> {
    if (date.epochDay < termStart.epochDay || date.epochDay > termEnd.epochDay) {
        return emptyList()
    }
    val week = weekOf(date)
    if (week !in 1..totalWeeks) return emptyList()
    val day = date.isoDayOfWeek()
    return occurrencesForWeek(week)
        .filter { it.active && it.dayOfWeek == day }
        .sortedBy { it.startSlot }
}

/**
 * 候选调课落在目标时间时，会覆盖掉的目标日**本来要上的**课次（常规课或更早的调课卡）。
 * 浮层用它给提示；调休计划另按同一口径汇总被覆盖的课程。
 *
 * 计算前先把候选自身从课表摘掉——编辑已有记录时它已经在课表里，摘掉后看到的才是
 * 「没有这条调课时的目标日」。只统计与候选节次相交、且不是同一门课的课次：同门课
 * 自己的课次不算"被覆盖"，避免提示成「会覆盖自己」。目标越界时返回空表。
 */
fun Schedule.coveredOccurrences(candidate: CourseAdjustment): List<CourseOccurrence> {
    if (candidate.toWeek !in 1..totalWeeks || candidate.toDayOfWeek !in 1..7) return emptyList()
    if (candidate.toSpan < 1) return emptyList()
    val date = termStart.mondayOfWeek() +
        (candidate.toWeek - 1) * 7 + (candidate.toDayOfWeek - 1)
    if (date.epochDay !in termStart.epochDay..termEnd.epochDay) return emptyList()
    val range = candidate.slotRange()
    return copy(adjustments = adjustments.filterNot { it.id == candidate.id })
        .occurrencesOn(date)
        .filter { occurrence ->
            occurrence.course.id != candidate.courseId &&
                (occurrence.startSlot..occurrence.endSlot).overlaps(range)
        }
}

/**
 * 目标时间上被**覆盖卡**（调休生成，[CourseAdjustment.overridesExisting]）占着的课次。
 *
 * 校验器对覆盖卡豁免冲突（调休本来就要盖掉目标日的旧卡），但一张普通调课卡钻到覆盖卡
 * 下面只会变成「调了却看不见」——单次调课编辑面板据此仍按冲突拦一次。
 */
fun Schedule.coveredByOverrideCards(candidate: CourseAdjustment): List<CourseOccurrence> =
    coveredOccurrences(candidate).filter { it.adjustment?.overridesExisting == true }
