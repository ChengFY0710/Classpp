package com.fangyi.classpp.data

import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.REPEAT_END_COUNT_DEFAULT
import com.fangyi.classpp.data.model.RepeatEndType
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoTimeKind
import com.fangyi.classpp.data.model.TodoUrgency
import com.fangyi.classpp.data.model.nextOccurrenceAfter
import com.fangyi.classpp.data.model.occurrencesBetween
import kotlin.math.roundToInt

/**
 * 待办检索过滤器：条件之间取"与"，集合条件取"或"（任一命中）。
 * 纯数据 + 纯函数，UI 在 StateFlow 上组合使用（如"今天/本周/已完成"分组）。
 *
 * @param keyword 匹配名称/备注/地点/步骤标题，大小写不敏感；空白视为无关键字
 * @param tags 标签任一命中即通过；空集 = 不限
 * @param urgencies 紧急程度任一命中即通过；空集 = 不限
 * @param completed 完成情况；null = 不限
 * @param datesFrom/datesTo 待办日期范围（含端点）：待办的任一日期落在区间内即通过
 * @param deadlineFrom/deadlineTo 截止日范围（含端点）：无截止日期的待办不通过
 */
data class TodoFilter(
    val keyword: String = "",
    val tags: Set<String> = emptySet(),
    val urgencies: Set<TodoUrgency> = emptySet(),
    val completed: Boolean? = null,
    val datesFrom: IsoDate? = null,
    val datesTo: IsoDate? = null,
    val deadlineFrom: IsoDate? = null,
    val deadlineTo: IsoDate? = null,
)

/** 按过滤器筛选；默认 [TodoFilter]（全字段缺省）原样返回全部待办 */
fun List<Todo>.filterTodos(filter: TodoFilter): List<Todo> {
    val keyword = filter.keyword.trim()
    return filter { todo ->
        if (filter.completed != null && todo.completed != filter.completed) return@filter false
        if (filter.urgencies.isNotEmpty() && todo.urgency !in filter.urgencies) return@filter false
        if (filter.tags.isNotEmpty() && todo.tags.none { it in filter.tags }) return@filter false

        if (filter.datesFrom != null || filter.datesTo != null) {
            val hit = todo.dates.any { date ->
                (filter.datesFrom == null || date.epochDay >= filter.datesFrom.epochDay) &&
                    (filter.datesTo == null || date.epochDay <= filter.datesTo.epochDay)
            }
            if (!hit) return@filter false
        }

        if (filter.deadlineFrom != null || filter.deadlineTo != null) {
            val deadline = todo.deadlineDate ?: return@filter false
            if (filter.deadlineFrom != null && deadline.epochDay < filter.deadlineFrom.epochDay) return@filter false
            if (filter.deadlineTo != null && deadline.epochDay > filter.deadlineTo.epochDay) return@filter false
        }

        if (keyword.isNotEmpty()) {
            val haystack = buildString {
                append(todo.name).append('\n')
                append(todo.note).append('\n')
                append(todo.location).append('\n')
                todo.steps.forEach { append(it.title).append('\n') }
            }
            if (!haystack.contains(keyword, ignoreCase = true)) return@filter false
        }
        true
    }
}

/**
 * 待办排序键。各 comparator 均稳定（同键保持原列表次序）。降序（默认）按各字段
 * 「更要紧的在前」定义：
 * - [Urgency]：紧急度高在前（非常急 → … → 不急 → 无）；
 * - [Deadline]：截止早的在前，无截止的排最后（升序整体反序，无截止改排最前）；
 * - [Created]：创建早的在前（等得久的排前面）；
 * - [Name]：名称字典序（A→Z）。
 * 除 [Deadline] 外的模式共用同一次级并列键：同键并列时截止时间近的在前（截止日 +
 * 截止时刻，无截止的排该组最后）——截止越近越要紧，与「更要紧的在前」同向。
 * 升序 = 降序整体反序（[comparator] 的 descending = false）。
 */
enum class TodoSort {
    Deadline,
    Urgency,
    Created,
    Name,
}

/** 紧急程度权重：数值越大紧急度越低（Critical 最小、None 最大） */
private val URGENCY_RANK: Map<TodoUrgency, Int> = mapOf(
    TodoUrgency.Critical to 0,
    TodoUrgency.High to 1,
    TodoUrgency.Medium to 2,
    TodoUrgency.Low to 3,
    TodoUrgency.None to 4,
)

/**
 * [TodoSort] 对应的 comparator（[descending] = 降序，默认 true）。
 * 各字段的降序定义见 [TodoSort] 注释。
 */
fun TodoSort.comparator(descending: Boolean = true): Comparator<Todo> {
    // 截止并列键：截止日 + 截止时刻升序（近的在前），无截止排最后——
    // Deadline 模式的主键，也是其余模式的次级并列键（两处口径保持一致）
    val deadlineKey = compareBy<Todo>(
        { it.deadlineDate?.epochDay ?: Long.MAX_VALUE },
        { it.deadlineMinute ?: Int.MAX_VALUE },
    )
    val base = when (this) {
        TodoSort.Deadline -> deadlineKey
        // 非截止模式：自身维度为主键，同键并列按截止近的在前
        // （Urgency 降序 = 紧急度高在前 = 权重值小（Critical=0）的在前）
        TodoSort.Urgency -> compareBy<Todo> { URGENCY_RANK.getValue(it.urgency) }.then(deadlineKey)
        TodoSort.Created -> compareBy<Todo> { it.createdAtMillis }.then(deadlineKey)
        TodoSort.Name -> compareBy<Todo> { it.name }.then(deadlineKey)
    }
    return if (descending) base else base.reversed()
}

/** 过滤后的常用入口：按 [sort] 与方向排序返回新列表 */
fun List<Todo>.sortedFor(sort: TodoSort, descending: Boolean = true): List<Todo> =
    sortedWith(sort.comparator(descending))

/**
 * 课程详情浮层待办排序：有截止日期的按截止日期降序（同 [TodoSort.Deadline] 降序——
 * 截止早的在前，同日按截止时刻、无时刻垫后），没有截止日期的排在其后按待办时间升序
 * （首个待办日期，同日按开始时刻、全天/无时刻垫后）；待办日期也缺的垫底。
 * 稳定排序，同键保持原次序。
 */
fun List<Todo>.sortedForCourseDetail(): List<Todo> {
    val (withDeadline, withoutDeadline) = partition { it.deadlineDate != null }
    return withDeadline.sortedFor(TodoSort.Deadline) +
        withoutDeadline.sortedWith(
            compareBy<Todo>(
                { it.dates.minOfOrNull { date -> date.epochDay } ?: Long.MAX_VALUE },
                {
                    if (it.timeKind == TodoTimeKind.Period) {
                        it.startMinute ?: Int.MAX_VALUE
                    } else {
                        Int.MAX_VALUE
                    }
                },
            ),
        )
}

/**
 * 是否已逾期：只有截止日期能判定——截止日早于 [today]，或正是 [today] 且截止时刻
 * 已过（[nowMinute] 为当天分钟数 0..1439）。无截止日期、或截止日当天无时刻（按全天算，
 * 当天未过完）都不算逾期；已完成的待办也不逾期（完成态优先于过期）。
 *
 * [today]/[nowMinute] 由调用方取（UI 在组合期取当前时刻，测试注入固定值）。
 */
fun Todo.isOverdue(today: IsoDate, nowMinute: Int): Boolean {
    if (completed) return false
    val deadline = deadlineDate ?: return false
    return when {
        deadline.epochDay < today.epochDay -> true
        deadline.epochDay > today.epochDay -> false
        else -> deadlineMinute != null && deadlineMinute < nowMinute
    }
}

/**
 * 重复待办的列表展开（显示层的"虚拟独立待办"）：未完成的重复待办替换为可见条目
 * （Todo 副本——同 id、`dates` 换成分期日期、`completed` 标分期完成态），其余待办
 * 原样透传。分组、排序、勾选路由都在副本上进行（勾选经回调按 repeat 路由回
 * setOccurrenceCompleted）。
 *
 * 展开口径由 [RepeatRule.merge] 切换：
 * - **打卡模式（[RepeatRule.checkIn]，优先于 [RepeatRule.merge]）**：整条系列恒出一条卡——
 *   未完成时是「今天起（含今天）最近一期未完成分期」，漏掉的期不成拖欠卡、不记漏期；完成
 *   次数达 [RepeatRule.endCount] 后停在最后一期（完成态照实，进已完成组），系列收口；
 * - **合并（默认开）**：整条系列只出一条卡，显示今天起（含今天）最近一期未完成分期——
 *   过去的已完成/拖欠期不再逐期成卡（"过去的就过去吧"），完成当期自动前移到下一期；
 *   系列走完（次数/日期档到头）时保留最后一期（完成态照实），整条待办不从列表消失；
 * - **拆分**：按下面逐期展开——
 *   - 已完成分期：每期一条 `completed = true` 副本（列表落"已完成"组）；
 *   - 有拖欠（应完成日期 ≤ 今天的未完成分期）时：只显示这些拖欠期——"下一个"不出现，
 *     按顺序补完拖欠后窗口才前移；
 *   - 无拖欠时：显示未来最近的一期（"下一个"）——完成它自动再前移到再下一期；从已完成
 *     取消它则窗口回退到它（再下一期隐藏）。
 *
 * 「下一次重复开始前」的逐期折算：开着 [Todo.deadlineBeforeRepeat] 的重复待办，每条副本的
 * 截止日期经 [withOccurrenceDeadline] 改写为「下一期开始日期提前 N 天」（时刻沿用）——
 * 卡片文案、倒计时、逾期判定、排序过滤都读副本的截止，自动跟随；存储的原始截止不动
 * （仅作时刻与开关的载体）。合并口径同样生效。
 */
fun List<Todo>.expandRepeatOccurrences(today: IsoDate): List<Todo> = buildList {
    for (todo in this@expandRepeatOccurrences) {
        // 非重复待办、整条完成的重复待办（历史遗留形态）原样透传
        if (todo.repeat.type == RepeatType.None || todo.completed) {
            add(todo)
            continue
        }
        val anchor = todo.dates.minByOrNull { it.epochDay } ?: run {
            add(todo)
            continue
        }
        val completed = todo.completedOccurrences.toSet()
        // 打卡模式：只出一条「当前期」卡（漏掉的期不记漏期、不逐期成卡），优先于合并开关
        if (todo.isCheckInMode) {
            addCheckInOccurrence(todo, anchor, today, completed)
            continue
        }
        // 合并口径：整条系列只出一条滚动卡（过去的就过去吧）
        if (todo.repeat.merge) {
            addMergedOccurrence(todo, anchor, today, completed)
            continue
        }
        // 已完成分期：整期进"已完成"（含规则修改后不再是合法分期的历史日期——记录不丢）
        for (date in todo.completedOccurrences) {
            add(todo.copy(completed = true, dates = listOf(date)).withOccurrenceDeadline(anchor, date))
        }
        // 拖欠 = 应完成日期 ≤ 今天（含今天，当天未过完）的未完成分期
        val overdueWindow = todo.repeat.occurrencesBetween(anchor, anchor, today + 1)
            .filter { it !in completed }
        if (overdueWindow.isNotEmpty()) {
            // 有拖欠：只显示拖欠期（按期序），未来的"下一个"等拖欠清完再出现
            for (date in overdueWindow) {
                add(todo.copy(dates = listOf(date)).withOccurrenceDeadline(anchor, date))
            }
        } else {
            // 无拖欠：显示未来最近的一期
            todo.repeat.nextOccurrenceAfter(anchor, today + 1, skip = completed)?.let { date ->
                add(todo.copy(dates = listOf(date)).withOccurrenceDeadline(anchor, date))
            }
        }
    }
}

/**
 * 日程页时间轴口径的重复展开：在列表口径 [expandRepeatOccurrences] 的基础上，补回
 * 「[day] 当天已完成的分期」。
 *
 * 合并/打卡口径勾选完成后会把滚动卡前移到下一期（列表里「过去的就过去吧」），时间轴
 * 当天这一格会当场消失；时间轴要求完成态卡片原地保留（划线置灰），直到翻篇。补卡
 * 条件：展开结果里没有任何一张卡落在 [day]（拆分口径的已完成期已逐期展开、系列收口
 * 停在当天的卡都在此列，不重复补）+ 该待办是有效重复且非整条完成的历史形态 +
 * [day] 在 [Todo.completedOccurrences] 里。补出的副本 `dates = [day]`、
 * `completed = true`，截止按 [withOccurrenceDeadline] 折算，与列表口径的已完成期一致。
 */
fun List<Todo>.expandTimelineOccurrences(day: IsoDate): List<Todo> = buildList {
    val expanded = this@expandTimelineOccurrences.expandRepeatOccurrences(day)
    addAll(expanded)
    val covered = expanded.asSequence()
        .filter { day in it.dates }
        .mapTo(mutableSetOf()) { it.id }
    for (todo in this@expandTimelineOccurrences) {
        if (todo.id in covered) continue
        if (todo.repeat.type == RepeatType.None || todo.completed) continue
        if (day !in todo.completedOccurrences) continue
        val anchor = todo.dates.minByOrNull { it.epochDay } ?: continue
        add(
            todo.copy(completed = true, dates = listOf(day))
                .withOccurrenceDeadline(anchor, day),
        )
    }
}

/**
 * 合并口径的单条副本：今天起（含今天）最近一期未完成分期；系列走完（次数/日期档到头）
 * 或未来期全部已完成时，回退到最后一期（完成态照实），保证整条待办始终有一张入口卡，
 * 不因合并从列表消失。漏期/已完成的历史分期不再逐期成卡。
 *
 * 回退链的最后一级是「已完成的最后一期」：未来锚点 + 全部期次已提前完成时，
 * `nextOccurrenceAfter`（全在 skip 里）与 `occurrencesBetween`（锚日 > 今天 + 1）
 * 都落空，没有它整条系列会凭空消失。IsoDate 未实现 Comparable，取最大值走 epochDay。
 */
private fun MutableList<Todo>.addMergedOccurrence(
    todo: Todo,
    anchor: IsoDate,
    today: IsoDate,
    completed: Set<IsoDate>,
) {
    // nextOccurrenceAfter 起点含端点：传 today 即「今天起（含）」，skip 跳过已完成期
    val date = todo.repeat.nextOccurrenceAfter(anchor, today, skip = completed)
        // 系列走完或未来期全部已完成：保留最后一期，待办不从列表消失
        ?: todo.repeat.occurrencesBetween(anchor, anchor, today + 1).lastOrNull()
        // 未来锚点且全部期次已提前完成：回退到已完成的最后一期，保证有入口卡
        ?: completed.maxByOrNull { it.epochDay }
        ?: return
    add(
        todo.copy(
            // 完成态照实（回退到最后一期时该期可能已完成——进"已完成"组）
            completed = date in completed,
            dates = listOf(date),
        ).withOccurrenceDeadline(anchor, date),
    )
}

/**
 * 打卡口径的单条副本：未达标时取今天起（含今天）最近一期未完成分期（漏掉的期不补卡、
 * 不记漏期——打卡只数完成次数，不问期数）；完成次数达 [RepeatRule.endCount] 后停在最后
 * 一期并标完成（进已完成组，进度 100%）。目标次数缺失（外来脏数据）或系列展不开时不出卡。
 */
private fun MutableList<Todo>.addCheckInOccurrence(
    todo: Todo,
    anchor: IsoDate,
    today: IsoDate,
    completed: Set<IsoDate>,
) {
    val target = todo.repeat.endCount ?: REPEAT_END_COUNT_DEFAULT
    if (todo.completedOccurrences.size >= target) {
        val last = todo.completedOccurrences.maxByOrNull { it.epochDay } ?: return
        add(todo.copy(completed = true, dates = listOf(last)).withOccurrenceDeadline(anchor, last))
        return
    }
    // 打卡序列不按期数封顶（见 occurrencesBetween），nextOccurrenceAfter 恒有解；
    // 回退分支只防御病态规则（锚日期缺失等），与合并口径同
    val date = todo.repeat.nextOccurrenceAfter(anchor, today, skip = completed)
        ?: todo.repeat.occurrencesBetween(anchor, anchor, today + 1).lastOrNull()
        ?: return
    add(
        todo.copy(
            completed = date in completed,
            dates = listOf(date),
        ).withOccurrenceDeadline(anchor, date),
    )
}

/**
 * 打卡模式是否生效：开关只在次数档有意义——与仓库归一化（[com.fangyi.classpp.data.TodoRepository]
 * 的 normalizeRepeat）同一口径，脏数据下的悬挂开关不参与语义。展示层据此切「打卡」文案、
 * 进度与补勾口径，与周期展开分支同源。
 */
val Todo.isCheckInMode: Boolean
    get() = repeat.checkIn && repeat.endType == RepeatEndType.Count

/**
 * 打卡模式在 `[fromInclusive, toInclusive]` 内可「补勾 / 取消」的日期：待办时间起始日
 * 至今（含今天）的**整段**日期。
 *
 * 打卡漏掉的期不记漏期（没有红色状态球可点），所以灰点日期也得能补打卡——补勾位取
 * 「窗口 ∩ [待办时间起始, 今天]」的连续区间，不按重复规则逐期取（锚日前、未来日期都
 * 不给补勾）。非打卡模式或无待办时间返回空集。纯函数，完成情况浮层与单测共用。
 */
fun Todo.checkInBackfillDates(
    fromInclusive: IsoDate,
    toInclusive: IsoDate,
    today: IsoDate,
): Set<IsoDate> {
    if (!isCheckInMode) return emptySet()
    val start = dates.minByOrNull { it.epochDay } ?: return emptySet()
    val firstEpochDay = maxOf(fromInclusive.epochDay, start.epochDay)
    val lastEpochDay = minOf(toInclusive.epochDay, today.epochDay)
    return buildSet { for (day in firstEpochDay..lastEpochDay) add(IsoDate(day)) }
}

/**
 * 打卡模式的完成进度百分比（0..100）：完成次数 ÷ 设定次数，四舍五入、超额夹到 100。
 * 非打卡模式或次数缺失返回 null（卡片不显示进度）。纯函数，展示层与单测共用。
 */
fun Todo.checkInPercent(): Int? {
    if (repeat.type == RepeatType.None || !isCheckInMode) return null
    val target = repeat.endCount?.takeIf { it >= 1 } ?: return null
    return (completedOccurrences.size * 100.0 / target).roundToInt().coerceIn(0, 100)
}

/**
 * 「下一次重复开始前」的逐期截止折算：该期的截止日期 = 下一期开始日期提前
 * [Todo.deadlineBeforeDays] 天（时刻沿用已设的截止时刻）；不早于该期自身日期——多标记的
 * 每周规则相邻间隔可能小于周期上限，提前天数会越过期日，此时收拢到期日当天。
 * 非「随重复」开关、无截止日期或展不开下一期（病态规则）时原样返回。
 * 展示层专用：[expandRepeatOccurrences] 的逐期副本与详情浮层的截止行都经它取折算视图，
 * 存储的原始截止不动。
 */
fun Todo.withOccurrenceDeadline(anchor: IsoDate, date: IsoDate): Todo {
    if (!deadlineBeforeRepeat || deadlineDate == null) return this
    // fromExclusive 走 occurrencesBetween 的含端点起点：传 date + 1 才是「严格晚于该期」
    val next = repeat.nextOccurrenceAfter(anchor, date + 1) ?: return this
    val adjusted = next - deadlineBeforeDays
    return copy(deadlineDate = if (adjusted.epochDay < date.epochDay) date else adjusted)
}

/**
 * 展示口径的漏期分期：落账集合 + 锚日到今天（不含）之间尚未完成、尚未落账的分期。
 * 产品口径（3.1 已定）：**逾期 = 已过截止**——错过的应完成日期叫「漏期」，不进任何
 * 「逾期」分组/计数（列表/概览/分组浮层只按 [isOverdue] 的截止口径），只有完成情况
 * 浮层（日历红球与「漏期次数」）消费这份集合。
 *
 * 仓库只在写库时结算漏期（TodoRepository.sweepOverdue），浮层跨天驻留或长时间不操作时，
 * 界面靠这份实时补算就能看到新漏期，不用等下一次写库。迟到补完成不撤销已落账拖欠——
 * 完成集合只把实时补算部分排除在外，落账集合原样保留（与仓库口径一致）。
 */
fun Todo.displayOverdueOccurrences(today: IsoDate): List<IsoDate> {
    if (repeat.type == RepeatType.None) return overdueOccurrences
    // 打卡模式漏掉的期不记漏期：只认落账集合（仓库也不会再结算新拖欠），不做实时补算
    if (isCheckInMode) return overdueOccurrences
    val anchor = dates.minByOrNull { it.epochDay } ?: return overdueOccurrences
    val known = overdueOccurrences.toSet() + completedOccurrences.toSet()
    val missed = repeat.occurrencesBetween(anchor, anchor, today).filter { it !in known }
    if (missed.isEmpty()) return overdueOccurrences
    return (overdueOccurrences + missed).distinct().sortedBy { it.epochDay }
}

/**
 * 重复待办的「当前期」：与合并口径滚动卡**同一取值**（含回退链）——今天起（含今天）
 * 最近一期未完成分期（提前勾掉未来某期后自动前移）；系列走完（次数/日期档到头）回退
 * 到最后一期，未来期全部提前完成时回退到已完成的最后一期。非重复、打卡模式（收口只看
 * 完成次数）或无锚日期时返回 null。列表滚动卡、详情截止行与 AI 的当前期截止/逾期判定
 * 共用，三处口径一致。
 */
fun Todo.currentOccurrence(today: IsoDate): IsoDate? {
    if (repeat.type == RepeatType.None || isCheckInMode) return null
    val anchor = dates.minByOrNull { it.epochDay } ?: return null
    val completed = completedOccurrences.toSet()
    return repeat.nextOccurrenceAfter(anchor, today, skip = completed)
        ?: repeat.occurrencesBetween(anchor, anchor, today + 1).lastOrNull()
        ?: completed.maxByOrNull { it.epochDay }
}

/**
 * 「截止随重复」的当前折算截止日期：[currentOccurrence] 经 [withOccurrenceDeadline]
 * 折算（下一期开始日期提前 N 天、收拢不早于期日；系列末期的折算与列表卡同款回落到
 * 载体日期）。开关关闭、非重复、无截止或展不开当前期时返回 null。详情截止行（无逐期
 * 上下文时）与 AI 的截止文本共用——存储的载体日期会误导，不直接外显。
 */
fun Todo.currentOccurrenceDeadline(today: IsoDate): IsoDate? {
    if (!deadlineBeforeRepeat || deadlineDate == null) return null
    val anchor = dates.minByOrNull { it.epochDay } ?: return null
    val occurrence = currentOccurrence(today) ?: return null
    return withOccurrenceDeadline(anchor, occurrence).deadlineDate
}

/**
 * 待办时间在 `[startInclusive, endInclusive]` 窗口内覆盖的日期（日历待办小点取数）：
 * 待办时间 = 显式日期 [Todo.dates] ∪ 重复规则自锚日期展开的分期日期 ∪ 已记账的
 * 完成/漏期分期（规则修改后不再产生的历史分期仍算数）；截止日期是「什么时候要交」
 * 而非「待办时间」，有待办时间时不参与覆盖。完成态不影响覆盖——已完成的待办仍是
 * 那天的待办。
 *
 * **无待办时间、只有截止日期**（[Todo.dates] 为空且有 [Todo.deadlineDate]，如课程中心
 * 同步的作业）时改按「创建 → 截止」整段覆盖：创建日（[Todo.createdAtMillis] 按设备
 * 时区换算，与 [IsoDate.today] 同口径）到截止日（含两端）之间每天都算有待办——这类
 * 待办从建立起一直挂到截止。创建时刻缺失（0，旧文件未补齐）不推算、不铺开（详情页
 * 同样显「无」，不显 1970 假日期）；创建晚于截止（改过截止的历史待办）收拢到截止当天。
 *
 * 窗口外的日期不收：日历只给显示中的格子取点，调用方传网格首尾日期即可；
 * 锚日期远早于窗口的重复规则展开成本受 occurrencesBetween 的 MAX_PERIODS 兜底。
 */
fun List<Todo>.datesCoveredWithin(startInclusive: IsoDate, endInclusive: IsoDate): Set<IsoDate> {
    if (isEmpty()) return emptySet()
    val window = startInclusive.epochDay..endInclusive.epochDay
    val endExclusive = endInclusive + 1
    return buildSet {
        for (todo in this@datesCoveredWithin) {
            todo.dates.forEach { if (it.epochDay in window) add(it) }
            todo.completedOccurrences.forEach { if (it.epochDay in window) add(it) }
            todo.overdueOccurrences.forEach { if (it.epochDay in window) add(it) }
            val anchor = todo.dates.minByOrNull { it.epochDay }
            if (anchor != null && todo.repeat.type != RepeatType.None) {
                addAll(todo.repeat.occurrencesBetween(anchor, startInclusive, endExclusive))
            }
            val deadline = todo.deadlineDate
            if (todo.dates.isEmpty() && deadline != null && todo.createdAtMillis != 0L) {
                // 待办时间优先：有 dates 时只按上面的日期/分期覆盖，截止不铺开
                val createdDay = IsoDate.today(todo.createdAtMillis).epochDay
                val deadlineDay = deadline.epochDay
                val from = maxOf(minOf(createdDay, deadlineDay), window.first)
                val to = minOf(deadlineDay, window.last)
                for (day in from..to) add(IsoDate(day))
            }
        }
    }
}
