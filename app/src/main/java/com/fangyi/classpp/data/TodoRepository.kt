package com.fangyi.classpp.data

import com.fangyi.classpp.data.export.TodoShareCodec
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.REPEAT_END_COUNT_DEFAULT
import com.fangyi.classpp.data.model.REPEAT_END_COUNT_MAX
import com.fangyi.classpp.data.model.REPEAT_END_COUNT_MIN
import com.fangyi.classpp.data.model.RepeatEndType
import com.fangyi.classpp.data.model.RepeatRule
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.RepeatUnit
import com.fangyi.classpp.data.model.markRange
import com.fangyi.classpp.data.model.occurrencesBetween
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoAttachment
import com.fangyi.classpp.data.model.TodoFile
import com.fangyi.classpp.data.model.TodoGroup
import com.fangyi.classpp.data.model.TodoStep
import com.fangyi.classpp.data.model.activeTodos
import com.fangyi.classpp.data.model.cycleDays
import com.fangyi.classpp.data.model.isDeleted
import com.fangyi.classpp.data.model.isArchived
import com.fangyi.classpp.data.model.newUuid
import com.fangyi.classpp.data.store.CoalescingWriter
import com.fangyi.classpp.data.store.LoadIssue
import com.fangyi.classpp.data.store.LoadOutcome
import com.fangyi.classpp.data.store.TodoAttachmentStore
import com.fangyi.classpp.data.store.TodoStore
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** 最近删除的保留天数：从删除时刻起满 30 天自动彻底删除（见 [TodoRepository.purgeExpiredDeleted]） */
const val TRASH_RETENTION_DAYS = 30

/** 回收站保留期的毫秒长度 */
private const val TRASH_RETENTION_MILLIS = TRASH_RETENTION_DAYS * 86_400_000L

/** 外部同步批量完成/恢复的落库计数（供 SyncReport 展示） */
data class SyncCompletionCounts(val completed: Int, val reopened: Int)

/**
 * 待办仓库：内存真源（StateFlow）+ 磁盘持久化（[TodoStore]），与 ScheduleRepository 同构。
 * 同时持有**待办分组**（[TodoFile.groups]）：与待办同文件、同 mutex 原子写入，
 * 删除分组经 [setGroups] 级联把该组待办置回未分组；重命名分组经 [setGroups] 的 renames
 * 映射让该组待办的归属同一次提交跟随到新名。
 *
 * **软删除（最近删除）**：删除统一是软删——[removeTodo] / [removeTodos] 只写
 * [Todo.deletedAtMillis]，条目仍留在 todos.json；读侧按标记分成两个流：
 * [todos] 只发活跃待办（通知、日历、课程详情等既有消费方天然看不到回收站），
 * [deletedTodos] 只发回收站条目。恢复走 [restoreTodo]（清标记重回活跃流），
 * 彻底删除走 [purgeTodo]（才真正从文件移除）。回收站条目另有保留期：删除满
 * [TRASH_RETENTION_DAYS] 天由 [purgeExpiredDeleted] 自动彻底删除（装载时跑一次，
 * 最近删除页打开时再跑一次）。
 *
 * **归档（已归档）**：归档同软删是纯标记隐藏——[archiveTodo] 只写 [Todo.archivedAtMillis]，
 * 条目仍留在 todos.json；读侧同样按标记分流：[todos] 再剔除已归档条目，
 * [archivedTodos] 只发已归档条目（归档条目从此对全部既有消费方不可见，仅已归档页读取）。
 * 取消归档走 [unarchiveTodo]（清标记重回活跃流）。归档条目对常规写路径是冻结态
 * （编辑/完成/置顶/步骤等，经 todoOrNull 反查都不认它），仅有的两个出口是取消归档与
 * 删除：软删 [removeTodo] / [removeTodos] 都扫得到已归档条目（删除统一是软删，单条供
 * 列表侧滑、批量供外部同步的退出清理），软删不清归档标记——回收站恢复后仍回已归档页。
 *
 * - 读：StateFlow 直接 collect，无 I/O；
 * - 写：Mutex 串行化状态推进，内存先发 + 后台合并落盘（[CoalescingWriter]）——交互
 *   不再等一次整库序列化 + fsync；连续快速编辑合并为一次写。落盘失败时回滚到上次
 *   成功落盘的状态并经 [PersistFailureBus] 提示；
 * - [flush] 等全部入队快照落盘：备份导出、恢复重载等直接读盘的旁路前必须调用。
 *
 * 构造：测试用 [create] 注入 fake store / 时钟；应用内经 [AppContainer] 装配（进程级单例）。
 */
class TodoRepository internal constructor(
    private val store: TodoStore,
    private val nowMillis: () -> Long = System::currentTimeMillis,
    // 附件文件仓库：应用内由 AppContainer 注入；测试可缺省（附件写操作返回错误）
    private val attachmentStore: TodoAttachmentStore? = null,
    // 远端附件流式下载：应用内由 AppContainer 注入；缺省时同步附件只能打开已下载文件
    private val remoteAttachmentFetcher: RemoteAttachmentFetcher? = null,
) {
    private val mutex = Mutex()

    // 合并落盘：内存先发后由单条写协程串行落盘（失败/回滚语义见 CoalescingWriter）
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // 声明与初始化分开：onPersistFailed 回调内引用 writer 自身（判断代际），
    // 直接写在属性初始化器里会让类型推断自引用（TYPECHECKER_HAS_RUN_INTO_RECURSIVE_PROBLEM）
    private val writer: CoalescingWriter<TodoFile>

    init {
        writer = CoalescingWriter(
            initial = TodoFile(),
            scope = writeScope,
            save = { withContext(Dispatchers.IO) { store.save(it) } },
            onPersistFailed = { failure ->
                mutex.withLock {
                    // 失败后没有更新的变更在途才回滚；判断与发布同在这把锁内（enqueue 也只在锁内发生）
                    if (writer.isCurrent(failure.generation)) publish(failure.lastPersisted)
                }
                PersistFailureBus.report(failure.detail)
            },
        )
    }

    // canonical in-memory file state（mutex 守护下写入；读走 StateFlow）
    private val fileState = MutableStateFlow(TodoFile())

    // 活跃待办（最近删除与已归档之外的全部条目）：通知/日历/课程详情等既有消费方只读这一份
    private val _todos = MutableStateFlow<List<Todo>>(emptyList())
    val todos: StateFlow<List<Todo>> = _todos.asStateFlow()

    // 最近删除（deletedAtMillis 非 null）：仅待办页回收站读取；按删除时刻倒序由 UI 排布
    private val _deletedTodos = MutableStateFlow<List<Todo>>(emptyList())
    val deletedTodos: StateFlow<List<Todo>> = _deletedTodos.asStateFlow()

    // 已归档（archivedAtMillis 非 null 且未删除）：仅待办页已归档页读取；按归档时刻倒序由 UI 排布
    private val _archivedTodos = MutableStateFlow<List<Todo>>(emptyList())
    val archivedTodos: StateFlow<List<Todo>> = _archivedTodos.asStateFlow()

    // 分组列表（顺序即显示序，置顶项构成连续前缀）：与 todos 同文件、同 commit 原子写入
    private val _groups = MutableStateFlow<List<TodoGroup>>(emptyList())
    val groups: StateFlow<List<TodoGroup>> = _groups.asStateFlow()

    private val _loadState = MutableStateFlow(LoadState.Ready)
    val loadState: StateFlow<LoadState> = _loadState.asStateFlow()

    // ---------- 生命周期 ----------

    /** 从磁盘载入（阻塞 I/O，经 Dispatchers.IO）；装载时顺带清理超过保留期的回收站条目 */
    private suspend fun bootstrap() {
        val outcome = withContext(Dispatchers.IO) { store.load() }
        _loadState.value = when (outcome.issue) {
            LoadIssue.None -> LoadState.Ready
            LoadIssue.RestoredFromBackup -> LoadState.RestoredFromBackup
            LoadIssue.ResetAfterCorruption -> LoadState.ResetAfterCorruption
        }
        val loaded = when (outcome) {
            is LoadOutcome.Loaded<TodoFile> -> outcome.file
            is LoadOutcome.Fresh<TodoFile> -> outcome.file
        }
        val expiredIds = loaded.expiredDeletedIds(nowMillis())
        // 过期条目不再进内存也不写回磁盘：内存立即隐藏（保留期是硬约束），落盘失败
        // 只影响下次装载时再清一遍
        val purged = if (expiredIds.isEmpty()) {
            loaded
        } else {
            loaded.copy(todos = loaded.todos.filterNot { it.id in expiredIds })
        }
        publish(purged)
        // 装载出的状态即「已落盘」锚点：此后任何写失败都回滚到它，不会回滚成空库
        writer.markPersisted(purged)
        withContext(Dispatchers.IO) {
            if (expiredIds.isNotEmpty()) store.save(purged)
            // 清扫崩溃 / 备份回退留下的孤儿附件目录；参照集取内存真源（含回收站与归档）。
            // 带 24h 年龄阈值，刚写入但尚未进旧快照的附件不会被立刻误删
            attachmentStore?.cleanupOrphans(purged.todos.attachmentIds())
        }
    }

    /** 全部待办（含回收站 / 归档）引用的附件 id 集：孤儿清扫的参照集 */
    private fun List<Todo>.attachmentIds(): Set<String> =
        asSequence()
            .flatMap { it.attachments.asSequence() }
            .mapTo(mutableSetOf()) { it.id }

    /** 回收站里已满保留期（[TRASH_RETENTION_DAYS] 天）的条目 id 集 */
    private fun TodoFile.expiredDeletedIds(now: Long): Set<String> =
        todos.asSequence()
            .filter { todo ->
                val deletedAt = todo.deletedAtMillis
                deletedAt != null && now - deletedAt >= TRASH_RETENTION_MILLIS
            }
            .mapTo(mutableSetOf()) { it.id }

    /**
     * 备份恢复后整体重读磁盘：与冷启动的 [bootstrap] 同一条路径（含回收站保留期清理），
     * mutex 串行化保证不与在途写入交叉。恢复在设置页内触发，此时没有编辑操作。
     */
    suspend fun reloadFromDisk() {
        // 先冲刷在途写：否则挂起的旧快照可能在恢复后落盘、覆盖刚导入的数据
        writer.flush()
        mutex.withLock { bootstrap() }
    }

    private fun publish(file: TodoFile) {
        fileState.value = file
        // 单文件三流：活跃/已归档/回收站按软删与归档标记分流（回收站优先——归档条目被删
        // 后只在回收站流），写入路径无需在多条列表间搬运条目。活跃流的过滤规则与
        // 通知排期等只读旁路共用（见 TodoFile.activeTodos）
        _todos.value = file.activeTodos
        _deletedTodos.value = file.todos.filter { it.isDeleted }
        _archivedTodos.value = file.todos.filter { it.isArchived && !it.isDeleted }
        _groups.value = file.groups
    }

    /** 内存先发：发布后立即返回，整库写合并进后台落盘器；失败回滚见 [writer] 的回调 */
    private fun commit(next: TodoFile): TodoOpResult {
        publish(next)
        writer.enqueue(next)
        return TodoOpResult.Ok
    }

    /** 等待全部入队快照落盘（备份导出 / 恢复重载等直接读盘的旁路前调用） */
    suspend fun flush() {
        writer.flush()
    }

    /** 活跃待办按 id 反查（已进回收站或已归档的条目对常规写路径不可见，返回 null） */
    private fun todoOrNull(id: String): Todo? =
        fileState.value.todos.firstOrNull { it.id == id && !it.isDeleted && !it.isArchived }

    /** 回收站条目按 id 反查（恢复/彻底删除专用） */
    private fun deletedTodoOrNull(id: String): Todo? =
        fileState.value.todos.firstOrNull { it.id == id && it.isDeleted }

    /** 已归档条目按 id 反查（取消归档专用） */
    private fun archivedTodoOrNull(id: String): Todo? =
        fileState.value.todos.firstOrNull { it.id == id && it.isArchived && !it.isDeleted }

    /** 未删除（活跃或已归档）条目按 id 反查（单条删除专用——删除统一是软删，两种状态都可删） */
    private fun undeletedTodoOrNull(id: String): Todo? =
        fileState.value.todos.firstOrNull { it.id == id && !it.isDeleted }

    /**
     * 写入前归一化：名称/标签/步骤标题 trim、标签去空、日期 distinct + 排序；
     * 完成不变式：completed=true 时 completedAtMillis 缺省补当前，false 时清空；
     * 倒计时不变式：无截止日期时开关回 false（清掉截止日期后不留悬挂的开启态）；
     * 截止随重复不变式：无截止日期或无重复规则时开关回 false（同理不留悬挂开启态），
     * 提前天数按重复的真实周期夹紧（[RepeatRule.cycleDays]，开关关闭时归 0）；
     * 分组引用完整性：group trim、空串与引用不存在的组一律清回 null（未分组）——
     * 由此读侧只需判 `group == null`，导入的带组名待办同此规则落为未分组；
     * 重复规则消洗见 [normalizeRepeat]、分期集合与迁移见本函数体、漏期归账见 [sweepOverdue]。
     * 归账在规则消洗**之后**进行（外来脏数据如次数档缺 endCount 先兜默认，才不会按
     * 无限系列展开出规则有效期之外的漏期）。在 mutex 内调用，读 [fileState] 的分组表安全。
     */
    private fun normalize(todo: Todo): Todo {
        val groupNames = fileState.value.groups.mapTo(mutableSetOf()) { it.name }
        // 迁移：重复待办不再整条完成——旧的整条完成态折算为「把既有日期计入分期完成集合」，
        // completed 复位后由完成不变式清掉 completedAtMillis
        val migrated = if (todo.repeat.type != RepeatType.None && todo.completed) {
            todo.copy(completed = false, completedOccurrences = todo.completedOccurrences + todo.dates)
        } else {
            todo
        }
        val repeat = normalizeRepeat(migrated.repeat)
        val anchor = migrated.dates.minByOrNull { it.epochDay }
        // 「下一次重复开始前」的天数按真实周期夹紧（前两期实际间隔，UI 滚轮本就限选，
        // AI/导入可越界）；开关关闭时归 0，不留让截止设置下次打开带上无意义的值
        val maxBeforeDays = if (repeat.type != RepeatType.None && anchor != null) {
            repeat.cycleDays(anchor)
        } else {
            0
        }
        val deadlineBeforeRepeat = migrated.deadlineBeforeRepeat &&
            migrated.deadlineDate != null && repeat.type != RepeatType.None && !repeat.checkIn
        // 先归一化除漏期外的全部字段，再用消洗后的规则结算漏期
        val normalized = migrated.copy(
            name = migrated.name.trim(),
            dates = migrated.dates.distinct().sortedBy { it.epochDay },
            repeat = repeat,
            completedOccurrences = migrated.completedOccurrences.distinct().sortedBy { it.epochDay },
            tags = migrated.tags.map { it.trim() }.filter { it.isNotEmpty() }.distinct(),
            steps = migrated.steps.map { it.copy(title = it.title.trim()) },
            attachments = migrated.attachments.map {
                it.copy(
                    name = it.name.trim(),
                    fileName = it.fileName.trim(),
                    mimeType = it.mimeType.trim().ifEmpty { "application/octet-stream" },
                    sizeBytes = it.sizeBytes.coerceAtLeast(0),
                    remoteUrl = it.remoteUrl?.trim()?.ifEmpty { null },
                )
            },
            completedAtMillis = if (migrated.completed) migrated.completedAtMillis ?: nowMillis() else null,
            countdown = migrated.countdown && migrated.deadlineDate != null,
            // 打卡模式的截止只能是固定日期（「下一次重复开始前」在设置页置灰），悬挂开关归 false
            deadlineBeforeRepeat = deadlineBeforeRepeat,
            deadlineBeforeDays = if (deadlineBeforeRepeat) {
                migrated.deadlineBeforeDays.coerceIn(0, maxBeforeDays)
            } else {
                0
            },
            group = migrated.group?.trim()?.takeIf { it.isNotEmpty() && it in groupNames },
        )
        return normalized.copy(overdueOccurrences = sweepOverdue(normalized, anchor))
    }

    /**
     * 重复待办的漏期归账（写库路径顺带结算）：应完成日期在今天之前、既不在完成
     * 集合也不在漏期集合的分期收进漏期集合——取消完成不会重复计账（该期早已在集合里），
     * 迟到的补完成也不撤销拖欠（勾选完成时先归账后入集，见 [setOccurrenceCompleted]）。
     * 当天的应完成日期还不算错过（与 [Todo.isOverdue] 同为日期粒度）；整条完成的待办不参与
     * 分期统计。返回值始终去重 + 升序归一（外来乱序/重复数据写一次就被消洗）。在 mutex 内
     * 调用（nowMillis 时钟一致），规则必须是消洗后的（见 [normalize] 的结算顺序）。
     */
    private fun sweepOverdue(todo: Todo, anchor: IsoDate?): List<IsoDate> {
        val settled = todo.overdueOccurrences.distinct().sortedBy { it.epochDay }
        if (todo.completed || todo.repeat.type == RepeatType.None || anchor == null) return settled
        // 打卡模式只数完成次数：漏掉的期不记拖欠，已落账集合原样保留
        if (todo.repeat.checkIn && todo.repeat.endType == RepeatEndType.Count) return settled
        val known = todo.overdueOccurrences.toSet() + todo.completedOccurrences.toSet()
        val missed = todo.repeat.occurrencesBetween(anchor, anchor, IsoDate.today(nowMillis()))
            .filter { it !in known }
        if (missed.isEmpty()) return settled
        return (settled + missed).distinct().sortedBy { it.epochDay }
    }

    /**
     * 重复规则消洗（导入的外来数据可能越界）：预设档位不带自定义参数——unit/interval/marks
     * 重置为默认值，**类型原样保留**；自定义档位间隔夹紧 1..99、方格标记按单位合法域剔除
     * （天的规则无方格语义，标记恒清空）。结束条件只随重复存在：无重复强制归「永不」，
     * 日期档缺日期回退「永不」，次数档缺次数兜底默认值、越界夹紧 1..999。显示层的
     * [RepeatRule.merge] 不参与周期语义，原样保留；打卡模式（[RepeatRule.checkIn]）只随
     * 次数档存在——切走次数档即归 false。
     */
    private fun normalizeRepeat(rule: RepeatRule): RepeatRule {
        val endType = when {
            rule.type == RepeatType.None -> RepeatEndType.Never
            rule.endType == RepeatEndType.Date && rule.endDate != null -> RepeatEndType.Date
            rule.endType == RepeatEndType.Count -> RepeatEndType.Count
            else -> RepeatEndType.Never
        }
        val base = when (rule.type) {
            RepeatType.Custom -> rule.copy(
                interval = rule.interval.coerceIn(1, 99),
                marks = rule.marks.filterTo(mutableSetOf()) { it in rule.unit.markRange },
            )
            // 预设档位（无/每天/每周/每月/每年）：只留类型，自定义参数一律归默认
            else -> rule.copy(unit = RepeatUnit.Week, interval = 1, marks = emptySet())
        }
        return base.copy(
            endType = endType,
            endDate = if (endType == RepeatEndType.Date) rule.endDate else null,
            endCount = if (endType == RepeatEndType.Count) {
                (rule.endCount ?: REPEAT_END_COUNT_DEFAULT)
                    .coerceIn(REPEAT_END_COUNT_MIN, REPEAT_END_COUNT_MAX)
            } else {
                null
            },
            checkIn = rule.checkIn && endType == RepeatEndType.Count,
        )
    }

    /**
     * 分组整表替换：新建（追加）、置顶/重排（调用方重排后写回）、删除（滤除）、重命名共用这一个入口。
     *
     * 归一化：name trim、空白丢弃、按名去重（保留首个），并做置顶连续前缀稳定划分
     * （`filter { pinned } + filter { !pinned }`，维持 TodoGroup/GroupCard 契约）。
     * 重命名跟随：[renames]（本次的原名 → 新名映射）在级联**之前**应用到待办的 group——
     * 改名后的新名已在 [newGroups] 里，引用因此同一次 commit 原子跟随，不会因旧名不在
     * 新表而被误级联成未分组（改名丢归属）；映射外的引用照常走级联规则。
     * 级联：本次被移除的组（含被删组），其待办的 group 一并清回 null——与分组表**同一次
     * commit 原子落盘**，不会出现悬挂引用。失败内存零变更（同其余写 API）。
     */
    suspend fun setGroups(
        newGroups: List<TodoGroup>,
        renames: Map<String, String> = emptyMap(),
    ): TodoOpResult = mutex.withLock {
        val normalized = normalizeGroups(newGroups)
        val kept = normalized.mapTo(mutableSetOf()) { it.name }
        val current = fileState.value
        // 重命名跟随 + 级联 = 对每条待办做一次分组引用归一化（trim + 重命名映射 + 成员检查，
        // 同 normalize 的 group 规则）
        val cascaded = current.todos.map { todo ->
            val group = todo.group?.trim()
                ?.let { renames[it] ?: it }
                ?.takeIf { it in kept }
            if (group != todo.group) todo.copy(group = group) else todo
        }
        commit(current.copy(groups = normalized, todos = cascaded))
    }

    /** 分组归一化：trim → 空白丢弃 → 按名去重 → 置顶连续前缀稳定划分（见 [setGroups]） */
    private fun normalizeGroups(groups: List<TodoGroup>): List<TodoGroup> {
        val cleaned = groups
            .map { it.copy(name = it.name.trim()) }
            .filter { it.name.isNotEmpty() }
            .distinctBy { it.name }
        return cleaned.filter { it.pinned } + cleaned.filter { !it.pinned }
    }

    /**
     * 外部同步的自动分组落库（单次 commit）：
     *
     * - [ensureGroups]：要确保存在的自动分组。按 [TodoGroup.autoKey] 优先匹配——已存在则
     *   完全保留现有 name/pinned（用户重命名、置顶后仍继续沿用）；否则按 name 匹配，同名
     *   用户分组只补 autoKey（收养，不改名、不挪位置）；都没有时追加到表尾（非置顶）。
     *   归一化仍走 [normalizeGroups]，维持置顶连续前缀。
     * - [assignments]：todoId → 分组名。只作用于**当前未分组**的待办，活跃/已归档/回收站
     *   三类都扫；已手动分组的条目保持用户选择，未知 id 与失效组名宽容忽略。
     * - 没有任何实际变化时不写盘（自动同步的「已是最新」路径不产生多余 I/O）。
     *
     * 不做全量 [normalize]：分组回填只改 group 引用，避免顺带触发重复待办的逾期结算等
     * 无关副作用；组名有效性由本次合并后的分组表保证。
     */
    suspend fun applyGroupAssignments(
        ensureGroups: List<TodoGroup>,
        assignments: Map<String, String>,
    ): TodoOpResult = mutex.withLock {
        if (ensureGroups.isEmpty() && assignments.isEmpty()) return@withLock TodoOpResult.Ok
        val current = fileState.value
        val merged = mergeGroups(current.groups, ensureGroups)
        val groupNames = merged.mapTo(mutableSetOf()) { it.name }
        val todos = if (assignments.isEmpty()) {
            current.todos
        } else {
            current.todos.map { todo ->
                val target = todo.group ?: assignments[todo.id]?.takeIf { it in groupNames }
                if (target == todo.group) todo else todo.copy(group = target)
            }
        }
        if (merged == current.groups && todos == current.todos) return@withLock TodoOpResult.Ok
        commit(current.copy(groups = merged, todos = todos))
    }

    /**
     * 合并外部同步要确保的自动分组（见 [applyGroupAssignments]）：autoKey 优先、name 次之。
     * 同名但已有其它 autoKey 的分组不抢占（调用方应先用唯一名）；同名用户分组只补 autoKey。
     */
    private fun mergeGroups(existing: List<TodoGroup>, incoming: List<TodoGroup>): List<TodoGroup> {
        val result = existing.toMutableList()
        for (group in incoming) {
            val name = group.name.trim()
            if (name.isEmpty()) continue
            val autoKey = group.autoKey
            if (autoKey != null && result.any { it.autoKey == autoKey }) continue
            val sameName = result.indexOfFirst { it.name == name }
            if (sameName >= 0) {
                val found = result[sameName]
                if (autoKey != null && found.autoKey == null) {
                    result[sameName] = found.copy(autoKey = autoKey)
                }
                continue
            }
            result += group.copy(name = name, pinned = false)
        }
        return normalizeGroups(result)
    }

    /**
     * 外部同步的批量完成/恢复（单次 commit）：
     * - [completeIds]：远端已消失的同步待办 → `completed=true` + 指定完成时刻；
     * - [reopenIds]：远端重新出现的同步待办 → `completed=false` + `completedAtMillis=null`；
     * - 只处理活跃条目（已删除/已归档不认），重复待办不整条完成（跳过），
     *   已完成/已未完成的条目宽容忽略；不做全量 [normalize]，避免同步顺带改写用户字段。
     *
     * 返回实际变更条数，供同步报告展示。无变化时不写盘。
     */
    suspend fun applySyncCompletion(
        completeIds: Collection<String>,
        reopenIds: Collection<String>,
        completedAtMillis: Long,
    ): TodoReadResult<SyncCompletionCounts> = mutex.withLock {
        val complete = completeIds.toSet()
        val reopen = reopenIds.toSet()
        if (complete.isEmpty() && reopen.isEmpty()) {
            return@withLock TodoReadResult.Ok(SyncCompletionCounts(0, 0))
        }
        var completed = 0
        var reopened = 0
        val todos = fileState.value.todos.map { todo ->
            when {
                todo.id in complete && !todo.isDeleted && !todo.isArchived &&
                    !todo.completed && todo.repeat.type == RepeatType.None -> {
                    completed++
                    todo.copy(completed = true, completedAtMillis = completedAtMillis)
                }
                todo.id in reopen && !todo.isDeleted && !todo.isArchived && todo.completed -> {
                    reopened++
                    todo.copy(completed = false, completedAtMillis = null)
                }
                else -> todo
            }
        }
        if (completed == 0 && reopened == 0) {
            return@withLock TodoReadResult.Ok(SyncCompletionCounts(0, 0))
        }
        when (val r = commit(fileState.value.copy(todos = todos))) {
            TodoOpResult.Ok -> TodoReadResult.Ok(SyncCompletionCounts(completed, reopened))
            is TodoOpResult.Err -> TodoReadResult.Err(r.error)
        }
    }

    /**
     * 外部同步的批量备注覆盖（单次 commit）：只替换 [Todo.note]，其余字段原样保留
     * （不做全量 [normalize]，避免同步顺带改写用户字段）；未知 id 宽容忽略，
     * 文本无变化时不写盘。
     *
     * 与 [applySyncCompletion] 同口径：这是同步的增量写路径，调用方已经完成映射与过滤；
     * note 没有校验约束，生成方负责 trim/截断。
     */
    suspend fun updateTodoNotes(notes: Map<String, String>): TodoOpResult = mutex.withLock {
        if (notes.isEmpty()) return@withLock TodoOpResult.Ok
        var changed = 0
        val todos = fileState.value.todos.map { todo ->
            val note = notes[todo.id] ?: return@map todo
            if (note == todo.note) {
                todo
            } else {
                changed++
                todo.copy(note = note)
            }
        }
        if (changed == 0) return@withLock TodoOpResult.Ok
        commit(fileState.value.copy(todos = todos))
    }

    /**
     * 外部同步的批量内容刷新（备注 + 同步附件，单次 commit）：
     * - [notes]：todoId → 新备注；
     * - [remoteAttachments]：todoId → 最新远端附件列表。**只替换 [TodoAttachment.remoteUrl]
     *   非空的同步附件**，本机附件（remoteUrl = null）原样保留；空列表 = 远端已无附件；
     *   未知 todoId 宽容忽略。
     *
     * 只有真正变化的条目会写入；附件变化时校验更新后的待办（不允许非法远端元数据落库）。
     * 落盘成功后清理被移除/改名旧附件的已下载文件；失败时文件与数据都不动。
     */
    suspend fun updateSyncedContent(
        notes: Map<String, String> = emptyMap(),
        remoteAttachments: Map<String, List<TodoAttachment>> = emptyMap(),
    ): TodoOpResult {
        if (notes.isEmpty() && remoteAttachments.isEmpty()) return TodoOpResult.Ok
        val removedFiles = mutableListOf<TodoAttachment>()
        var invalid: TodoError? = null
        val result = mutex.withLock {
            var changed = 0
            val todos = fileState.value.todos.map { todo ->
                val newNote = notes[todo.id]
                val incoming = remoteAttachments[todo.id]
                if (newNote == null && incoming == null) return@map todo
                val currentRemote = todo.attachments.filter { it.remoteUrl != null }
                val nextAttachments = if (incoming == null) {
                    todo.attachments
                } else {
                    val sanitized = incoming.asSequence()
                        .filter { !it.remoteUrl.isNullOrBlank() }
                        .map {
                            it.copy(
                                name = it.name.trim(),
                                fileName = it.fileName.trim(),
                                mimeType = it.mimeType.trim()
                                    .ifEmpty { "application/octet-stream" },
                                sizeBytes = it.sizeBytes.coerceAtLeast(0),
                                remoteUrl = it.remoteUrl?.trim(),
                            )
                        }
                        .distinctBy { it.id }
                        .toList()
                    val locals = todo.attachments.filter { it.remoteUrl == null }
                    val merged = (locals + sanitized).distinctBy { it.id }
                    currentRemote.asSequence()
                        .filter { old -> merged.none { it.id == old.id && it.fileName == old.fileName } }
                        .forEach { removedFiles += it }
                    merged
                }
                val nextNote = newNote ?: todo.note
                if (nextNote == todo.note && nextAttachments == todo.attachments) {
                    return@map todo
                }
                val updated = todo.copy(note = nextNote, attachments = nextAttachments)
                if (incoming != null) {
                    val errors = TodoValidator.validate(updated)
                    if (errors.isNotEmpty()) {
                        invalid = errors.first()
                        return@map todo
                    }
                }
                changed++
                updated
            }
            invalid?.let { return@withLock TodoOpResult.Err(it) }
            if (changed == 0) return@withLock TodoOpResult.Ok
            commit(fileState.value.copy(todos = todos))
        }
        if (result == TodoOpResult.Ok) deleteAttachmentFiles(removedFiles)
        return result
    }

    /** 新增待办：id 空则生成、createdAt 缺省（0）补当前时刻；归一化 + 校验后追加 */
    suspend fun addTodo(todo: Todo): TodoReadResult<String> = mutex.withLock {
        val prepared = normalize(
            todo.copy(
                id = todo.id.ifBlank { newUuid() },
                createdAtMillis = if (todo.createdAtMillis == 0L) nowMillis() else todo.createdAtMillis,
            ),
        )
        val errors = TodoValidator.validate(prepared)
        if (errors.isNotEmpty()) return@withLock TodoReadResult.Err(errors.first())
        if (fileState.value.todos.any { it.id == prepared.id }) {
            return@withLock TodoReadResult.Err(TodoError.DuplicateId(prepared.id))
        }
        when (val r = commit(fileState.value.copy(todos = fileState.value.todos + prepared))) {
            TodoOpResult.Ok -> TodoReadResult.Ok(prepared.id)
            is TodoOpResult.Err -> TodoReadResult.Err(r.error)
        }
    }

    /**
     * 批量新增（课程中心等外部同步导入走这条）：id/createdAt 补齐 → 全量归一化 → 逐条
     * 校验 → 查重 → **单次 commit**（导入 N 条只落盘一次，区别于逐条 addTodo）。
     * 任意一条非法、批内 id 重复或 id 与现有待办重复则整体失败、零落盘——同步层应先
     * 过滤非法项与已存在项（active + 回收站）再调用。批内查重与文件查重同一类破坏：
     * 两条同 id 落盘后反查只命中第一条、更新会双写、删除会同时删两条。
     */
    suspend fun addTodos(todos: List<Todo>): TodoReadResult<List<String>> = mutex.withLock {
        if (todos.isEmpty()) return@withLock TodoReadResult.Ok(emptyList())
        val prepared = todos.map {
            normalize(
                it.copy(
                    id = it.id.ifBlank { newUuid() },
                    createdAtMillis = if (it.createdAtMillis == 0L) nowMillis() else it.createdAtMillis,
                ),
            )
        }
        prepared.forEach { todo ->
            val errors = TodoValidator.validate(todo)
            if (errors.isNotEmpty()) return@withLock TodoReadResult.Err(errors.first())
        }
        // 批内查重（同批两条相同 id）先于文件查重：两条都落盘的破坏面与撞既有 id 相同
        val seen = mutableSetOf<String>()
        prepared.forEach { todo ->
            if (!seen.add(todo.id)) return@withLock TodoReadResult.Err(TodoError.DuplicateId(todo.id))
        }
        val existing = fileState.value.todos.mapTo(mutableSetOf()) { it.id }
        prepared.firstOrNull { it.id in existing }?.let {
            return@withLock TodoReadResult.Err(TodoError.DuplicateId(it.id))
        }
        when (val r = commit(fileState.value.copy(todos = fileState.value.todos + prepared))) {
            TodoOpResult.Ok -> TodoReadResult.Ok(prepared.map { it.id })
            is TodoOpResult.Err -> TodoReadResult.Err(r.error)
        }
    }

    /** 按 id 全量替换（编辑表单提交走这条）；归一化 + 校验后落盘，失败内存零变更 */
    suspend fun updateTodo(todo: Todo): TodoOpResult = mutex.withLock {
        if (todoOrNull(todo.id) == null) return@withLock TodoOpResult.Err(TodoError.NotFound(todo.id))
        val prepared = normalize(todo)
        val errors = TodoValidator.validate(prepared)
        if (errors.isNotEmpty()) return@withLock TodoOpResult.Err(errors.first())
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == prepared.id) prepared else it }))
    }

    /**
     * 删除待办 = 移入最近删除（软删）：只写 [Todo.deletedAtMillis]，条目留在 todos.json。
     * 删除统一是软删：活跃与已归档条目都可删（归档条目不另设删除路径——主列表与已归档页
     * 的左滑删除同一语义），归档标记原样保留，回收站恢复后仍回已归档页。
     * 活跃列表即时移除、回收站流即时出现；已删除或不存在返回 NotFound。
     */
    suspend fun removeTodo(id: String): TodoOpResult = mutex.withLock {
        if (undeletedTodoOrNull(id) == null) return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val deletedAt = nowMillis()
        commit(
            fileState.value.copy(
                todos = fileState.value.todos.map {
                    if (it.id == id) it.copy(deletedAtMillis = deletedAt) else it
                },
            ),
        )
    }

    /** 批量软删除；未知 id 宽容忽略（批量语义，同 removeCourses），已在回收站的不重复打标。
     *  已归档条目同样会打标（外部同步的退出清理要能扫到它们），归档标记原样保留——
     *  回收站恢复后仍回已归档页 */
    suspend fun removeTodos(ids: List<String>): TodoOpResult = mutex.withLock {
        val drop = ids.toSet()
        val deletedAt = nowMillis()
        commit(
            fileState.value.copy(
                todos = fileState.value.todos.map {
                    if (it.id in drop && !it.isDeleted) it.copy(deletedAtMillis = deletedAt) else it
                },
            ),
        )
    }

    /**
     * 从最近删除恢复：清 [Todo.deletedAtMillis] 后重回活跃列表。
     * 原分组 / 置顶 / 完成态与归档标记一并保留——删除前已在「已归档」的条目恢复后仍回
     * 已归档页；分组若在此期间被删，[normalize] 的引用完整性会把 group 兜底回未分组。
     * 不在回收站（不存在或仍活跃）返回 NotFound。
     */
    suspend fun restoreTodo(id: String): TodoOpResult = mutex.withLock {
        val target = deletedTodoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val restored = normalize(target.copy(deletedAtMillis = null))
        val errors = TodoValidator.validate(restored)
        if (errors.isNotEmpty()) return@withLock TodoOpResult.Err(errors.first())
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == id) restored else it }))
    }

    /**
     * 彻底删除（仅最近删除页的侧滑动作走这条）：才真正从 todos.json 移除、不可恢复。
     * 只允许删回收站里的条目——活跃条目误调返回 NotFound，避免绕过软删直接毁数据。
     * 落库成功后一并删除该待办的附件文件。
     */
    suspend fun purgeTodo(id: String): TodoOpResult {
        var removedAttachments: List<TodoAttachment> = emptyList()
        val result = mutex.withLock {
            val target = deletedTodoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
            removedAttachments = target.attachments
            commit(fileState.value.copy(todos = fileState.value.todos.filterNot { it.id == id }))
        }
        if (result == TodoOpResult.Ok) deleteAttachmentFiles(removedAttachments)
        return result
    }

    /**
     * 批量彻底删除（仅回收站条目）：一次 commit 完成，未知/活跃 id 宽容忽略。
     * 与 [purgeTodo] 同语义，供外部同步的「退出并删除」等批量场景使用——
     * 逐条 purge 会每条全量写一次 todos.json，条目多时落盘次数与中间态都不可接受。
     * 落库成功后一并删除被删条目的附件文件。
     */
    suspend fun purgeTodos(ids: Collection<String>): TodoOpResult {
        val removedAttachments = mutableListOf<TodoAttachment>()
        val result = mutex.withLock {
            val drop = ids.toSet()
            val remaining = fileState.value.todos.filterNot { todo ->
                val dropping = todo.id in drop && todo.isDeleted
                if (dropping) removedAttachments += todo.attachments
                dropping
            }
            if (remaining.size == fileState.value.todos.size) return@withLock TodoOpResult.Ok
            commit(fileState.value.copy(todos = remaining))
        }
        if (result == TodoOpResult.Ok) deleteAttachmentFiles(removedAttachments)
        return result
    }

    /**
     * 清理最近删除里已满保留期（[TRASH_RETENTION_DAYS] 天）的条目：真正从 todos.json 移除，
     * 不可恢复。装载时由 [bootstrap] 自动跑一次；最近删除页打开时再跑一次，补上应用装载后
     * 新到期的条目（应用长时间驻留时不重新装载也能按时清掉）。没有到期条目时不写盘。
     * 落库成功后一并删除被清条目的附件文件。
     */
    suspend fun purgeExpiredDeleted(): TodoOpResult {
        var removedAttachments: List<TodoAttachment> = emptyList()
        val result = mutex.withLock {
            val expiredIds = fileState.value.expiredDeletedIds(nowMillis())
            if (expiredIds.isEmpty()) return@withLock TodoOpResult.Ok
            removedAttachments = fileState.value.todos
                .filter { it.id in expiredIds }
                .flatMap { it.attachments }
            commit(fileState.value.copy(todos = fileState.value.todos.filterNot { it.id in expiredIds }))
        }
        if (result == TodoOpResult.Ok) deleteAttachmentFiles(removedAttachments)
        return result
    }

    /**
     * 归档待办 = 移入「已归档」（纯标记隐藏）：只写 [Todo.archivedAtMillis]，条目留在
     * todos.json。活跃列表即时移除（通知/日历/统计等消费方随之不可见）、已归档流即时出现；
     * 分组/置顶/完成态等字段一律不动（取消归档原样回到原状态）。
     * 已归档、已删除或不存在返回 NotFound。
     */
    suspend fun archiveTodo(id: String): TodoOpResult = mutex.withLock {
        val target = todoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val archivedAt = nowMillis()
        commit(
            fileState.value.copy(
                todos = fileState.value.todos.map {
                    if (it.id == id) it.copy(archivedAtMillis = archivedAt) else it
                },
            ),
        )
    }

    /**
     * 取消归档：清 [Todo.archivedAtMillis] 后重回活跃列表（唯一出口，已归档条目对常规
     * 写路径不可见）。原分组/置顶/完成态一并保留；分组若在归档期间被删，[normalize] 的
     * 引用完整性会把 group 兜底回未分组。不在已归档（不存在、仍活跃或已删除）返回 NotFound。
     */
    suspend fun unarchiveTodo(id: String): TodoOpResult = mutex.withLock {
        val target = archivedTodoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val restored = normalize(target.copy(archivedAtMillis = null))
        val errors = TodoValidator.validate(restored)
        if (errors.isNotEmpty()) return@withLock TodoOpResult.Err(errors.first())
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == id) restored else it }))
    }

    /**
     * 切换完成状态并维护 completedAtMillis；其余字段不动。
     * 重复待办的列表勾选不走这里（经 [setOccurrenceCompleted] 逐期结算）；若被误用，
     * 整条完成态由归一化迁移折算成把既有日期计入分期完成集合。
     */
    suspend fun setCompleted(id: String, completed: Boolean): TodoOpResult = mutex.withLock {
        val target = todoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val updated = normalize(target.copy(completed = completed))
        val errors = TodoValidator.validate(updated)
        if (errors.isNotEmpty()) return@withLock TodoOpResult.Err(errors.first())
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == id) updated else it }))
    }

    /**
     * 重复待办的分期勾选（列表里分期卡片的完成/取消完成）：向 [Todo.completedOccurrences]
     * 增删该期日期。勾选完成先跑一次逾期归账（用旧集合——迟到的补完成仍计拖欠），再入集；
     * 取消完成直接出集（该期若已逾期早已归账，集合语义天然不会重复计账）。
     * 待办不存在返回 NotFound；重复增删（无变化）直接 Ok。
     */
    suspend fun setOccurrenceCompleted(id: String, date: IsoDate, completed: Boolean): TodoOpResult = mutex.withLock {
        val target = todoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val current = target.completedOccurrences
        val prepared = if (completed) {
            if (date in current) return@withLock TodoOpResult.Ok
            normalize(
                target.copy(
                    completedOccurrences = (current + date).distinct().sortedBy { it.epochDay },
                    overdueOccurrences = sweepOverdue(target, target.dates.minByOrNull { it.epochDay }),
                ),
            )
        } else {
            if (date !in current) return@withLock TodoOpResult.Ok
            normalize(target.copy(completedOccurrences = current.filter { it != date }))
        }
        val errors = TodoValidator.validate(prepared)
        if (errors.isNotEmpty()) return@withLock TodoOpResult.Err(errors.first())
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == id) prepared else it }))
    }

    /** 切换置顶状态；其余字段不动（置顶条目归列表「已置顶」组，移动语义不与其余组重复） */
    suspend fun setPinned(id: String, pinned: Boolean): TodoOpResult = mutex.withLock {
        val target = todoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val updated = normalize(target.copy(pinned = pinned))
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == id) updated else it }))
    }

    /**
     * 批量置顶/取消置顶（单次 commit）：只改活跃条目的 [Todo.pinned]（逐条归一化，同
     * [setPinned]），未知 / 已删除 / 已归档 id 宽容忽略，置顶态本已一致的条目原样保留；
     * 全部无变化时不写盘。编辑顶栏整批置顶因此只重排一次列表、只落盘一次。
     */
    suspend fun setPinned(ids: Collection<String>, pinned: Boolean): TodoOpResult = mutex.withLock {
        val targets = ids.toSet()
        if (targets.isEmpty()) return@withLock TodoOpResult.Ok
        var changed = false
        val todos = fileState.value.todos.map { todo ->
            if (todo.id in targets && !todo.isDeleted && !todo.isArchived && todo.pinned != pinned) {
                changed = true
                normalize(todo.copy(pinned = pinned))
            } else {
                todo
            }
        }
        if (!changed) return@withLock TodoOpResult.Ok
        commit(fileState.value.copy(todos = todos))
    }

    /**
     * 批量移动分组（单次 commit）：只改活跃条目的 [Todo.group]，其余字段原样（不做全量
     * [normalize]，避免顺带触发重复待办的逾期结算等无关副作用，同 [applyGroupAssignments]）。
     * 目标组名 trim 后按现有分组表校验，空名或不在表内回落未分组（同 [normalize] 的引用
     * 完整性规则）；未知 / 已删除 / 已归档 id 与目标组相同的条目宽容忽略，全部无变化时
     * 不写盘。编辑顶栏整批移动因此只重排一次列表、只落盘一次。
     */
    suspend fun moveTodos(ids: Collection<String>, group: String?): TodoOpResult = mutex.withLock {
        val targets = ids.toSet()
        if (targets.isEmpty()) return@withLock TodoOpResult.Ok
        val current = fileState.value
        val groupNames = current.groups.mapTo(mutableSetOf()) { it.name }
        val target = group?.trim()?.takeIf { it.isNotEmpty() && it in groupNames }
        var changed = false
        val todos = current.todos.map { todo ->
            if (todo.id in targets && !todo.isDeleted && !todo.isArchived && todo.group != target) {
                changed = true
                todo.copy(group = target)
            } else {
                todo
            }
        }
        if (!changed) return@withLock TodoOpResult.Ok
        commit(current.copy(todos = todos))
    }

    /**
     * 开关倒计时（待办列表卡在截止时间左侧显示剩余天数）；其余字段不动。
     * 无截止日期时开启会被 [normalize] 的倒计时不变式归一化回 false（调用侧本就不该发这种请求）。
     */
    suspend fun setCountdown(id: String, enabled: Boolean): TodoOpResult = mutex.withLock {
        val target = todoOrNull(id) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(id))
        val updated = normalize(target.copy(countdown = enabled))
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == id) updated else it }))
    }

    /** 勾选/取消一条步骤；步骤不存在返回 NotFound */
    suspend fun setStepDone(todoId: String, stepId: String, done: Boolean): TodoOpResult = mutex.withLock {
        val target = todoOrNull(todoId) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(todoId))
        if (target.steps.none { it.id == stepId }) {
            return@withLock TodoOpResult.Err(TodoError.NotFound(stepId))
        }
        val updated = target.copy(steps = target.steps.map { if (it.id == stepId) it.copy(done = done) else it })
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == todoId) updated else it }))
    }

    /**
     * 追加一条步骤（标题 trim 后追加，id 现铸，同 [TodoShareCodec] 的步骤 id 规则）；
     * 标题 trim 后为空返回 [TodoError.StepInvalid]（同校验器的 BlankTitle 规则），
     * 待办不存在返回 NotFound。
     */
    suspend fun addStep(todoId: String, title: String): TodoOpResult = mutex.withLock {
        val target = todoOrNull(todoId) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(todoId))
        val trimmed = title.trim()
        if (trimmed.isEmpty()) {
            return@withLock TodoOpResult.Err(
                TodoError.StepInvalid(target.steps.size, TodoStepReason.BlankTitle),
            )
        }
        val updated = target.copy(steps = target.steps + TodoStep(id = newUuid(), title = trimmed))
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == todoId) updated else it }))
    }

    /** 删除一条步骤（侧滑删除走这条）；待办或步骤不存在返回 NotFound */
    suspend fun removeStep(todoId: String, stepId: String): TodoOpResult = mutex.withLock {
        val target = todoOrNull(todoId) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(todoId))
        if (target.steps.none { it.id == stepId }) {
            return@withLock TodoOpResult.Err(TodoError.NotFound(stepId))
        }
        val updated = target.copy(steps = target.steps.filterNot { it.id == stepId })
        commit(fileState.value.copy(todos = fileState.value.todos.map { if (it.id == todoId) updated else it }))
    }

    // ---------- 附件 ----------

    /**
     * 追加一批附件：**复制阶段不持锁**（大文件不阻塞其他待办写），复制完再在 mutex 内
     * 一次 commit 追加元数据。全有或全无——任一文件读取/写入失败或落库失败，已复制的
     * 文件全部清理，返回 [TodoError.AttachmentImportFailed]。
     *
     * 文件落在 `todo_attachments/<附件 id>/<安全文件名>`（见 [TodoAttachmentStore]）；
     * 待办在复制期间被删除/归档则落库时反查落空，同样清理文件并返回 NotFound。
     */
    suspend fun addAttachments(
        todoId: String,
        sources: List<TodoAttachmentSource>,
    ): TodoOpResult {
        if (sources.isEmpty()) return TodoOpResult.Ok
        val fileStore = attachmentStore
            ?: return TodoOpResult.Err(TodoError.AttachmentImportFailed("attachment storage unavailable"))
        // 复制前先做一次宽松反查：大部分「待办已被删」的请求不必白拷贝文件
        if (todoOrNull(todoId) == null) return TodoOpResult.Err(TodoError.NotFound(todoId))

        val prepared = mutableListOf<TodoAttachment>()
        try {
            withContext(Dispatchers.IO) {
                sources.forEach { source ->
                    val id = newUuid()
                    val displayName = source.displayName.trim().ifEmpty {
                        TodoAttachmentStore.safeFileName(source.displayName)
                    }
                    val fileName = TodoAttachmentStore.safeFileName(displayName)
                    val size = fileStore.write(id, fileName, source.openStream())
                        ?: throw IOException("cannot write attachment: $displayName")
                    prepared += TodoAttachment(
                        id = id,
                        name = displayName,
                        fileName = fileName,
                        mimeType = source.mimeType.trim().ifEmpty { "application/octet-stream" },
                        sizeBytes = size,
                    )
                }
            }
        } catch (e: CancellationException) {
            fileStore.deleteAll(prepared)
            throw e
        } catch (e: Exception) {
            fileStore.deleteAll(prepared)
            return TodoOpResult.Err(
                TodoError.AttachmentImportFailed(e.message ?: e::class.simpleName ?: "?"),
            )
        }

        val result = mutex.withLock {
            val target = todoOrNull(todoId)
                ?: return@withLock TodoOpResult.Err(TodoError.NotFound(todoId))
            commit(
                fileState.value.copy(
                    todos = fileState.value.todos.map {
                        if (it.id == todoId) it.copy(attachments = it.attachments + prepared) else it
                    },
                ),
            )
        }
        // 落库失败（或反查落空）时文件不能留在私有目录里
        if (result != TodoOpResult.Ok) deleteAttachmentFiles(prepared)
        return result
    }

    /** 删除一条附件：落库成功后删除文件；附件不存在返回 NotFound（文件删除失败留给下次装载清扫） */
    suspend fun removeAttachment(todoId: String, attachmentId: String): TodoOpResult {
        var removed: TodoAttachment? = null
        val result = mutex.withLock {
            val target = todoOrNull(todoId) ?: return@withLock TodoOpResult.Err(TodoError.NotFound(todoId))
            val attachment = target.attachments.firstOrNull { it.id == attachmentId }
                ?: return@withLock TodoOpResult.Err(TodoError.NotFound(attachmentId))
            removed = attachment
            commit(
                fileState.value.copy(
                    todos = fileState.value.todos.map {
                        if (it.id == todoId) {
                            it.copy(attachments = it.attachments.filterNot { a -> a.id == attachmentId })
                        } else {
                            it
                        }
                    },
                ),
            )
        }
        if (result == TodoOpResult.Ok) removed?.let { deleteAttachmentFiles(listOf(it)) }
        return result
    }

    /**
     * 附件文件（供 FileProvider 授权给系统 App 打开）：附件元数据不存在或文件已丢失返回 null。
     * 读内存快照，非挂起；调用方自行处理 FileProvider / ACTION_VIEW 失败提示。
     */
    fun attachmentFile(todoId: String, attachmentId: String): File? {
        val attachment = fileState.value.todos
            .firstOrNull { it.id == todoId }
            ?.attachments
            ?.firstOrNull { it.id == attachmentId }
            ?: return null
        return attachmentStore?.file(attachment)?.takeIf { it.isFile }
    }

    /**
     * 下载一条同步附件到私有目录并返回文件；本机附件或已下载文件直接返回。
     *
     * 只对 [TodoAttachment.remoteUrl] 非空的附件工作；下载在 IO 线程进行，流由
     * [TodoAttachmentStore.write] 落成 `.part` 后原子改名，取消/失败不会留下半个目标文件。
     * 下载期间待办被删除或附件被同步移除时，丢弃本次结果并清理文件。
     */
    suspend fun downloadRemoteAttachment(todoId: String, attachmentId: String): File? {
        val attachment = fileState.value.todos
            .firstOrNull { it.id == todoId }
            ?.attachments
            ?.firstOrNull { it.id == attachmentId }
            ?: return null
        val fileStore = attachmentStore ?: return null
        fileStore.file(attachment)?.takeIf { it.isFile }?.let { return it }
        val url = attachment.remoteUrl?.takeIf { it.isNotBlank() } ?: return null
        val fetcher = remoteAttachmentFetcher ?: return null
        val input = try {
            withContext(Dispatchers.IO) { fetcher.open(url, attachment.mimeType) }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        val size = try {
            withContext(Dispatchers.IO) {
                fileStore.write(attachment.id, attachment.fileName, input)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            null
        } ?: return null
        // 下载期间待办/附件可能已被删除或同步移除：不留孤儿文件
        val stillReferenced = fileState.value.todos.any { todo ->
            todo.id == todoId && todo.attachments.any { it.id == attachmentId }
        }
        if (!stillReferenced) {
            fileStore.delete(attachment)
            return null
        }
        // 远端大小未知（0）时用实际字节数补齐元数据；失败不影响本次打开
        if (attachment.sizeBytes <= 0L && size > 0L) {
            mutex.withLock {
                val current = fileState.value.todos.firstOrNull { it.id == todoId }
                if (current != null && current.attachments.any { it.id == attachmentId }) {
                    commit(
                        fileState.value.copy(
                            todos = fileState.value.todos.map { todo ->
                                if (todo.id != todoId) {
                                    todo
                                } else {
                                    todo.copy(
                                        attachments = todo.attachments.map {
                                            if (it.id == attachmentId) {
                                                it.copy(sizeBytes = size)
                                            } else {
                                                it
                                            }
                                        },
                                    )
                                }
                            },
                        ),
                    )
                }
            }
        }
        return fileStore.file(attachment)?.takeIf { it.isFile }
    }

    /** 删除附件文件（IO 线程，失败静默——孤儿目录由下次装载清扫兜底） */
    private suspend fun deleteAttachmentFiles(attachments: Collection<TodoAttachment>) {
        if (attachments.isEmpty()) return
        val fileStore = attachmentStore ?: return
        withContext(Dispatchers.IO) { fileStore.deleteAll(attachments) }
    }

    // ---------- 标签批量回写 ----------

    /**
     * 标签重命名的待办侧回写：把**全部**待办（含回收站条目，恢复后引用才不悬空）tags 里的
     * [from] 替换为 [to]。与 [TagRepository.renameTag] 配对使用（标签库先落、待办随后回写，
     * 两个文件无法同一次提交原子落盘）；调用方保证 [to] trim 非空且不与其它标签重名，空名
     * 宽容为无操作（批量语义，同 [removeTodos] 对未知 id 的处理）。
     *
     * 不逐条 [normalize]：tags 每次写入已归一化（trim/去空/去重），替换值为合法标签名后仍
     * 归一化，distinct 兜住「待办同时挂 from 与 to」时替换后叠加重复的情况；绕开 normalize
     * 也避免顺带触发重复待办的逾期归账等无关结算。
     */
    suspend fun renameTagInTodos(from: String, to: String): TodoOpResult = mutex.withLock {
        val prepared = to.trim()
        if (prepared.isEmpty() || from == prepared) return@withLock TodoOpResult.Ok
        commit(
            fileState.value.copy(
                todos = fileState.value.todos.map { todo ->
                    if (from !in todo.tags) {
                        todo
                    } else {
                        todo.copy(tags = todo.tags.map { if (it == from) prepared else it }.distinct())
                    }
                },
            ),
        )
    }

    /**
     * 删除标签的待办侧回写：从**全部**待办（含回收站条目）tags 里摘除 [names]——只解绑
     * 标签，待办本身保留。与 [TagRepository.setTags]（整表滤除）配对使用（顺序同
     * [renameTagInTodos]）；未知标签宽容为无操作（批量语义）。
     */
    suspend fun removeTagsFromTodos(names: Collection<String>): TodoOpResult = mutex.withLock {
        val drop = names.toSet()
        commit(
            fileState.value.copy(
                todos = fileState.value.todos.map { todo ->
                    if (todo.tags.none { it in drop }) {
                        todo
                    } else {
                        todo.copy(tags = todo.tags.filterNot { it in drop })
                    }
                },
            ),
        )
    }

    // ---------- 分享 ----------

    /**
     * 导出全部**活跃**待办为 pretty JSON 文本（分享载荷）；最近删除与已归档不随分享导出
     * （两者都是「不在活跃列表」的隐藏态，导出会把对方看不到的条目悄悄带进其已归档页）。
     */
    suspend fun exportTodos(): TodoReadResult<String> {
        val current = fileState.value
        val live = current.todos.filterNot { it.isDeleted || it.isArchived }
        return TodoReadResult.Ok(TodoShareCodec.encode(live, nowMillis()))
    }

    /**
     * 导入分享 JSON 并**追加**为本地待办：解析 → 版本/kind 闸门 → id 全量重铸
     * （todo 与 step，保证与本机零冲突）→ 逐条校验 → 全部追加。任一条非法整体拒绝。
     * 重名允许（名称不是唯一键）；createdAt 缺失（0）补当前时刻。
     */
    suspend fun importTodos(json: String): TodoReadResult<Int> = mutex.withLock {
        val imported = when (val r = TodoShareCodec.decodeForImport(json)) {
            is TodoReadResult.Err -> return@withLock TodoReadResult.Err(r.error)
            is TodoReadResult.Ok -> r.value
        }
        val prepared = imported.map { todo ->
            normalize(
                if (todo.createdAtMillis == 0L) todo.copy(createdAtMillis = nowMillis()) else todo,
            )
        }
        when (val r = commit(fileState.value.copy(todos = fileState.value.todos + prepared))) {
            TodoOpResult.Ok -> TodoReadResult.Ok(prepared.size)
            is TodoOpResult.Err -> TodoReadResult.Err(r.error)
        }
    }

    companion object {
        /** 构建并从磁盘载入（阻塞 I/O 经 Dispatchers.IO） */
        suspend fun create(
            store: TodoStore,
            nowMillis: () -> Long = System::currentTimeMillis,
            attachmentStore: TodoAttachmentStore? = null,
            remoteAttachmentFetcher: RemoteAttachmentFetcher? = null,
        ): TodoRepository =
            TodoRepository(store, nowMillis, attachmentStore, remoteAttachmentFetcher)
                .also { it.bootstrap() }
    }
}
