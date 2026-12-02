package com.fangyi.classpp.data

import com.fangyi.classpp.data.export.ShareCodec
import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.DEFAULT_SLOTS
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.MAX_SLOT_DURATION
import com.fangyi.classpp.data.model.MIN_SLOT_DURATION
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.ScheduleFile
import com.fangyi.classpp.data.model.TimeScheme
import com.fangyi.classpp.data.model.TimeSlotDef
import com.fangyi.classpp.data.model.TimeText
import com.fangyi.classpp.data.model.activeSchedule
import com.fangyi.classpp.data.model.newUuid
import com.fangyi.classpp.data.store.CoalescingWriter
import com.fangyi.classpp.data.store.LoadIssue
import com.fangyi.classpp.data.store.LoadOutcome
import com.fangyi.classpp.data.store.ScheduleStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * 课表仓库：内存真源（StateFlow）+ 磁盘持久化（[ScheduleStore]）。
 *
 * - 读：StateFlow 直接 collect，无 I/O；
 * - 写：Mutex 串行化状态推进，内存先发 + 后台合并落盘（[CoalescingWriter]）——编辑
 *   不再等一次整库序列化 + fsync；连续快速编辑合并为一次写。落盘失败时回滚到上次
 *   成功落盘的状态并经 [PersistFailureBus] 提示；
 * - [flush] 等全部入队快照落盘：备份导出、恢复重载等直接读盘的旁路前必须调用；
 * - 设置变更若波及已有课程：整体拒绝返回 [ScheduleError.CoursesOutOfRange]，绝不静默删课。
 *
 * 构造：测试用 [create] 注入 fake store / FakeClock；应用内经 [AppContainer] 装配（进程级单例）。
 */
class ScheduleRepository internal constructor(
    private val store: ScheduleStore,
    private val clock: Clock = Clock.system,
) {
    private val mutex = Mutex()

    // 合并落盘：内存先发后由单条写协程串行落盘（失败/回滚语义见 CoalescingWriter）
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // 声明与初始化分开：onPersistFailed 回调内引用 writer 自身（判断代际），
    // 直接写在属性初始化器里会让类型推断自引用（TYPECHECKER_HAS_RUN_INTO_RECURSIVE_PROBLEM）
    private val writer: CoalescingWriter<ScheduleFile>

    init {
        writer = CoalescingWriter(
            initial = ScheduleFile(),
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
    private val fileState = MutableStateFlow(ScheduleFile())

    private val _schedules = MutableStateFlow<List<Schedule>>(emptyList())
    val schedules: StateFlow<List<Schedule>> = _schedules.asStateFlow()

    private val _activeScheduleId = MutableStateFlow<String?>(null)
    val activeScheduleId: StateFlow<String?> = _activeScheduleId.asStateFlow()

    private val _activeSchedule = MutableStateFlow<Schedule?>(null)
    val activeSchedule: StateFlow<Schedule?> = _activeSchedule.asStateFlow()

    private val _loadState = MutableStateFlow(LoadState.Ready)
    val loadState: StateFlow<LoadState> = _loadState.asStateFlow()

    private val _timeSchemes = MutableStateFlow<List<TimeScheme>>(emptyList())

    /** 全局「课程时间方案」库（跨课表复用）；方案保存/回滚后自动刷新 */
    val timeSchemes: StateFlow<List<TimeScheme>> = _timeSchemes.asStateFlow()

    // ---------- 生命周期 ----------

    /** 从磁盘载入并修复悬挂的 activeScheduleId（阻塞 I/O，经 Dispatchers.IO） */
    private suspend fun bootstrap() {
        val outcome = withContext(Dispatchers.IO) { store.load() }
        _loadState.value = when (outcome.issue) {
            LoadIssue.None -> LoadState.Ready
            LoadIssue.RestoredFromBackup -> LoadState.RestoredFromBackup
            LoadIssue.ResetAfterCorruption -> LoadState.ResetAfterCorruption
        }
        val file = when (outcome) {
            is LoadOutcome.Loaded<ScheduleFile> -> outcome.file
            is LoadOutcome.Fresh<ScheduleFile> -> outcome.file
        }
        val activeExists = file.activeScheduleId != null &&
            file.schedules.any { it.id == file.activeScheduleId }
        val repaired = if (file.activeScheduleId != null && !activeExists) {
            file.copy(activeScheduleId = file.schedules.firstOrNull()?.id)
        } else {
            file
        }
        publish(repaired)
        // 装载出的状态即「已落盘」锚点：此后任何写失败都回滚到它，不会回滚成空库
        writer.markPersisted(repaired)
    }

    /**
     * 备份恢复后整体重读磁盘：与冷启动的 [bootstrap] 同一条路径，mutex 串行化保证
     * 不与在途写入交叉。恢复在设置页内触发，此时没有编辑操作。
     */
    suspend fun reloadFromDisk() {
        // 先冲刷在途写：否则挂起的旧快照可能在恢复后落盘、覆盖刚导入的数据
        writer.flush()
        mutex.withLock { bootstrap() }
    }

    private fun publish(file: ScheduleFile) {
        fileState.value = file
        _schedules.value = file.schedules
        _activeScheduleId.value = file.activeScheduleId
        // 悬空 id 的回落规则与只读旁路共用（见 ScheduleFile.activeSchedule）：
        // bootstrap 会先把悬空 id 修好，这里再读一遍只是为了两条路径同一实现
        _activeSchedule.value = file.activeSchedule
        _timeSchemes.value = file.timeSchemes
    }

    /** 内存先发：发布后立即返回，整库写合并进后台落盘器；失败回滚见 [writer] 的回调 */
    private fun commit(next: ScheduleFile): OpResult {
        publish(next)
        writer.enqueue(next)
        return OpResult.Ok
    }

    /** 等待全部入队快照落盘（备份导出 / 恢复重载等直接读盘的旁路前调用） */
    suspend fun flush() {
        writer.flush()
    }

    private fun scheduleOrNull(id: String): Schedule? =
        fileState.value.schedules.firstOrNull { it.id == id }

    // ---------- 课表 CRUD ----------

    /** 新建课表；无激活课表时自动设为激活。Ok 的值为新课表 id */
    suspend fun createSchedule(
        name: String,
        termStart: IsoDate,
        termEnd: IsoDate,
        daysPerWeek: Int = 5,
        slots: List<TimeSlotDef> = DEFAULT_SLOTS,
    ): ReadResult<String> = mutex.withLock {
        val id = newUuid()
        val schedule = Schedule(
            id = id,
            name = name,
            termStart = termStart,
            termEnd = termEnd,
            daysPerWeek = daysPerWeek,
            slots = normalizeSlots(slots),
        )
        val errors = ScheduleValidator.validate(schedule)
        if (errors.isNotEmpty()) return@withLock ReadResult.Err(errors.first())

        val current = fileState.value
        val next = current.copy(
            schedules = current.schedules + schedule,
            activeScheduleId = current.activeScheduleId ?: id,
        )
        when (val r = commit(next)) {
            OpResult.Ok -> ReadResult.Ok(id)
            is OpResult.Err -> ReadResult.Err(r.error)
        }
    }

    suspend fun renameSchedule(id: String, name: String): OpResult = mutex.withLock {
        val current = fileState.value
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        val updated = target.copy(name = name)
        val errors = ScheduleValidator.validate(updated)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(errors.first())
        commit(current.replace(target, updated))
    }

    /** 删除课表；删激活项则落到剩余第一份，删空则为 null。文件保留 */
    suspend fun deleteSchedule(id: String): OpResult = mutex.withLock {
        val current = fileState.value
        if (current.schedules.none { it.id == id }) {
            return@withLock OpResult.Err(ScheduleError.NotFound(id))
        }
        val remaining = current.schedules.filterNot { it.id == id }
        val newActive = if (current.activeScheduleId == id) remaining.firstOrNull()?.id
        else current.activeScheduleId
        commit(current.copy(schedules = remaining, activeScheduleId = newActive))
    }

    suspend fun setActiveSchedule(id: String): OpResult = mutex.withLock {
        if (scheduleOrNull(id) == null) return@withLock OpResult.Err(ScheduleError.NotFound(id))
        commit(fileState.value.copy(activeScheduleId = id))
    }

    // ---------- 编辑态事务（保存提交 / 取消整库回滚） ----------

    /**
     * 编辑态事务基线：进入编辑时整库快照一次，取消时经 [restoreEditBaseline] 恢复。
     * mutex 下读取，与写路径看到的状态严格一致（schedules + activeScheduleId 不会错位）。
     */
    suspend fun snapshot(): ScheduleFile = mutex.withLock { fileState.value }

    /**
     * 取消编辑：恢复编辑前的课表集合与激活项，但 [ScheduleFile.timeSchemes] 取**当前**值——
     * 方案库是全局资源，保存方案在浮层内确认即落库，不受课表编辑的保存/取消控制。
     * 一次落盘 + 一次发布，天然原子；落盘失败内存零变更。快照取自先前合法的库态，此处不再校验。
     */
    suspend fun restoreEditBaseline(file: ScheduleFile): OpResult = mutex.withLock {
        commit(file.copy(timeSchemes = fileState.value.timeSchemes))
    }

    // ---------- 设置变更（波及课程则整体拒绝） ----------

    suspend fun setTerm(id: String, start: IsoDate, end: IsoDate): OpResult = mutex.withLock {
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        val updated = target.copy(termStart = start, termEnd = end)
        // 严格口径（含隐藏课）：缩短学期不能制造"切回 7 天视图才暴露"的越界课
        val errors = ScheduleValidator.validate(updated, includeHidden = true)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(rejection(updated, errors))
        commit(fileState.value.replace(target, updated))
    }

    /**
     * 切换每周天数：**纯视图设置**——只校验取值本身（5/7），不校验课程、不碰学期结束日。
     *
     * 5 天视图只是少画周六/周日两列——那两天的课留在数据里（默认校验口径也放行，见
     * ScheduleValidator 的"视图切换友好"约定），切回 7 天即原样出现。故 5 ⇄ 7 的切换
     * 永远可逆、永远无损，也不会出现"想切回去却被自己的课挡住"的死角。会不会让数据
     * 非法由其余设置类 mutator（严格口径）把关，这里绝不因课程失败。
     */
    suspend fun setDaysPerWeek(id: String, days: Int): OpResult = mutex.withLock {
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        if (days != 5 && days != 7) {
            return@withLock OpResult.Err(ScheduleError.DaysPerWeekInvalid(days))
        }
        commit(fileState.value.replace(target, target.copy(daysPerWeek = days)))
    }

    suspend fun setSlots(id: String, slots: List<TimeSlotDef>): OpResult = mutex.withLock {
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        val updated = target.copy(slots = normalizeSlots(slots))
        // 严格口径（含隐藏课）：缩节数不能让隐藏课的节次越界
        val errors = ScheduleValidator.validate(updated, includeHidden = true)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(rejection(updated, errors))
        commit(fileState.value.replace(target, updated))
    }

    /** 每节课时长（分钟）：改开始时间自动推算结束/级联顺延的依据；合法范围 10..200 */
    suspend fun setSlotDuration(id: String, minutes: Int): OpResult = mutex.withLock {
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        if (minutes !in MIN_SLOT_DURATION..MAX_SLOT_DURATION) {
            return@withLock OpResult.Err(ScheduleError.SlotDurationInvalid(minutes))
        }
        commit(fileState.value.replace(target, target.copy(slotDurationMinutes = minutes)))
    }

    suspend fun setShowInactiveCourses(id: String, show: Boolean): OpResult = mutex.withLock {
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        commit(fileState.value.replace(target, target.copy(showInactiveCourses = show)))
    }

    /**
     * 「课程时间方案」确认的统一落库出口：节次表、每节课时长、当前有效课程与调课
     * 一次校验、一次提交（合并两小节也走这里）。
     *
     * 合并会改写课程的 startSlot/span 与调课的目标节次，四者必须同批落盘——调课若只写进
     * 编辑草稿而不同批持久化，切换课表/放弃草稿/进程被杀后，仓库就是"新节表 + 旧目标
     * 下标"的错位数据。课程越界仍整体拒绝（[rejection]），不产生部分生效的中间态；
     * 隐藏课按严格口径校验，不留"切回 7 天即非法"的数据。
     */
    suspend fun setSlotsDurationCoursesAndAdjustments(
        id: String,
        slots: List<TimeSlotDef>,
        durationMinutes: Int,
        courses: List<CourseEntry>,
        adjustments: List<CourseAdjustment>,
    ): OpResult = mutex.withLock {
        val target = scheduleOrNull(id) ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        val courseIds = courses.mapTo(HashSet()) { it.id }
        val updated = target.copy(
            slots = normalizeSlots(slots),
            slotDurationMinutes = durationMinutes,
            courses = courses,
            // 达到草稿里已删除课程的调课防御性清理（同 replaceCoursesAndAdjustments）
            adjustments = adjustments.filter { it.courseId in courseIds },
        )
        val errors = ScheduleValidator.validate(updated, includeHidden = true)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(rejection(updated, errors))
        commit(fileState.value.replace(target, updated))
    }

    // ---------- 课程时间方案库 ----------

    /**
     * 保存一套自定义时间方案（全局库，跨课表复用）。名称去首尾空白后不得为空；
     * 节次表复用整表设置校验（节数 1..30 / 时间格式 / 先后有序）。方案允许重名——
     * 列表按 id 区分，重名不覆盖既有方案。
     */
    suspend fun addTimeScheme(
        name: String,
        slots: List<TimeSlotDef>,
        durationMinutes: Int,
    ): OpResult = mutex.withLock {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withLock OpResult.Err(ScheduleError.InvalidTimeSchemeName)
        val normalized = normalizeSlots(slots)
        // 探针课表只为跑通「设置」校验：学期取同一天（必然合法），名称已单独检查
        val today = clock.today()
        val probe = Schedule(
            id = "",
            name = trimmed,
            termStart = today,
            termEnd = today,
            slots = normalized,
            slotDurationMinutes = durationMinutes,
        )
        val errors = ScheduleValidator.validateSettingsOnly(probe)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(errors.first())

        val current = fileState.value
        val scheme = TimeScheme(
            id = newUuid(),
            name = trimmed,
            slots = normalized,
            slotDurationMinutes = durationMinutes,
        )
        commit(current.copy(timeSchemes = current.timeSchemes + scheme))
    }

    /**
     * 重命名方案：名称去首尾空白后不得为空（[ScheduleError.InvalidTimeSchemeName]）；
     * 允许与其他方案重名（同 [addTimeScheme]，列表按 id 区分）；名称未变视为成功空操作。
     */
    suspend fun renameTimeScheme(id: String, name: String): OpResult = mutex.withLock {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return@withLock OpResult.Err(ScheduleError.InvalidTimeSchemeName)
        val current = fileState.value
        val target = current.timeSchemes.firstOrNull { it.id == id }
            ?: return@withLock OpResult.Err(ScheduleError.NotFound(id))
        if (target.name == trimmed) return@withLock OpResult.Ok
        commit(
            current.copy(
                timeSchemes = current.timeSchemes.map {
                    if (it.id == id) it.copy(name = trimmed) else it
                },
            ),
        )
    }

    /** 删除方案：按 id 移除；方案不存在返回 [ScheduleError.NotFound]（同课表删除语义）。 */
    suspend fun deleteTimeScheme(id: String): OpResult = mutex.withLock {
        val current = fileState.value
        if (current.timeSchemes.none { it.id == id }) {
            return@withLock OpResult.Err(ScheduleError.NotFound(id))
        }
        commit(current.copy(timeSchemes = current.timeSchemes.filterNot { it.id == id }))
    }

    /**
     * 校验失败的归类：设置本身非法 → 返回首个设置错误；
     * 仅课程受影响 → [ScheduleError.CoursesOutOfRange] 携带受影响课程引用（零变更）。
     */
    private fun rejection(target: Schedule, errors: List<ScheduleError>): ScheduleError {
        val settingsErrors = ScheduleValidator.validateSettingsOnly(target)
        if (settingsErrors.isNotEmpty()) return settingsErrors.first()

        val affectedIds = buildSet {
            for (e in errors) {
                when (e) {
                    is ScheduleError.CourseFieldInvalid -> add(e.courseId)
                    is ScheduleError.WeekSegmentInvalid -> add(e.courseId)
                    is ScheduleError.WeeksBeyondTerm -> add(e.courseId)
                    // 末周被收掉后越界的课：归到具体课程上
                    is ScheduleError.TermEndInvalid -> add(e.courseId)
                    is ScheduleError.GridConflict -> {
                        add(e.a.id); add(e.b.id)
                    }
                    else -> Unit
                }
            }
        }
        val affected = target.courses.filter { it.id in affectedIds }.map { it.toRef() }
        return if (affected.isEmpty()) errors.first()
        else ScheduleError.CoursesOutOfRange(affected)
    }

    // ---------- 课程 CRUD ----------

    /** 新增或按 id 覆盖课程；id 为空则由仓库生成。提交前做全量校验（含同格周数重叠） */
    suspend fun upsertCourse(scheduleId: String, course: CourseEntry): OpResult = mutex.withLock {
        val target = scheduleOrNull(scheduleId)
            ?: return@withLock OpResult.Err(ScheduleError.NotFound(scheduleId))
        val withId = if (course.id.isBlank()) course.copy(id = newUuid()) else course
        val courses = if (target.courses.any { it.id == withId.id }) {
            target.courses.map { if (it.id == withId.id) withId else it }
        } else {
            target.courses + withId
        }
        val updated = target.copy(courses = courses)
        val errors = ScheduleValidator.validateCourses(updated)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(errors.first())
        commit(fileState.value.replace(target, updated))
    }

    suspend fun removeCourse(scheduleId: String, courseId: String): OpResult = mutex.withLock {
        val target = scheduleOrNull(scheduleId)
            ?: return@withLock OpResult.Err(ScheduleError.NotFound(scheduleId))
        if (target.courses.none { it.id == courseId }) {
            return@withLock OpResult.Err(ScheduleError.NotFound(courseId))
        }
        commit(
            fileState.value.replace(
                target,
                target.copy(
                    courses = target.courses.filterNot { it.id == courseId },
                    // 课程删了，它的单次调课一起清掉，不留悬空引用
                    adjustments = target.adjustments.filterNot { it.courseId == courseId },
                ),
            ),
        )
    }

    /** 批量删除；未知 id 宽容忽略（批量语义），同时级联清理这些课程的调课 */
    suspend fun removeCourses(scheduleId: String, courseIds: List<String>): OpResult = mutex.withLock {
        val target = scheduleOrNull(scheduleId)
            ?: return@withLock OpResult.Err(ScheduleError.NotFound(scheduleId))
        val drop = courseIds.toSet()
        commit(
            fileState.value.replace(
                target,
                target.copy(
                    courses = target.courses.filterNot { it.id in drop },
                    adjustments = target.adjustments.filterNot { it.courseId in drop },
                ),
            ),
        )
    }

    /**
     * 整份替换课程 + 单次调课（编辑态保存走这条）：课程与例外表一次校验、一次提交，
     * 草稿要么整体生效、要么原样不动。
     *
     * 不能用逐条 [upsertCourse]/[removeCourse] 拼出同样的结果——每条都拿"当时的仓库"做全量校验，
     * 中间态一旦非法就整轮失败，而合法的草稿经常要经过非法中间态：例如把原课周数缩成单周、
     * 同格再加一门双周的交替课，先写新课那一刻原课还占着全部周数，于是报出一场最终并不存在的冲突。
     *
     * 调课可能引用本次编辑里**新加、尚未落库**的课程 id，因此不能先写课程
     * 再逐条写调课；两者必须同批提交。达到草稿里已删除课程的调课会被防御性清理。
     * id 由调用方保证（草稿条目都带 id）。与其它 mutator 一致：失败时内存态零变更。
     */
    suspend fun replaceCoursesAndAdjustments(
        scheduleId: String,
        courses: List<CourseEntry>,
        adjustments: List<CourseAdjustment>,
    ): OpResult = mutex.withLock {
        val target = scheduleOrNull(scheduleId)
            ?: return@withLock OpResult.Err(ScheduleError.NotFound(scheduleId))
        val courseIds = courses.mapTo(HashSet()) { it.id }
        val updated = target.copy(
            courses = courses,
            adjustments = adjustments.filter { it.courseId in courseIds },
        )
        val errors = ScheduleValidator.validateCourses(updated)
        if (errors.isNotEmpty()) return@withLock OpResult.Err(errors.first())
        commit(fileState.value.replace(target, updated))
    }

    // ---------- 按周查询（替代 mock 的 findAt/datesForWeek） ----------

    /**
     * 第 [week] 周全部课程及活跃标记；课表不存在或周越界返回空（宽松读，不抛错）。
     * 开学前的周（原始周号 ≤ 0，见 [calendarWeek]）一律视为不上课：全部课程
     * `active = false`——UI 据此整页置灰，或按课表开关整页隐藏。
     */
    fun coursesForWeek(scheduleId: String, week: Int): List<CourseOccurrence> {
        val s = scheduleOrNull(scheduleId) ?: return emptyList()
        if (week > s.totalWeeks) return emptyList()
        return s.occurrencesForWeek(week)
    }

    /** 占据 (day, slot) 格子的课程；span 覆盖该节即命中，含本周不活跃的（灰显候选）与调课卡 */
    fun courseAt(scheduleId: String, week: Int, day: Int, slot: Int): CourseOccurrence? =
        coursesForWeek(scheduleId, week).firstOrNull {
            it.dayOfWeek == day && slot in it.startSlot..it.endSlot
        }

    /**
     * 按课表开关过滤后的可见课程：
     * `showInactiveCourses=false` 时剔除本周不上的课；true 则全部返回（UI 置灰 #cbcbcb/#737a83）。
     */
    fun visibleCoursesForWeek(scheduleId: String, week: Int): List<CourseOccurrence> {
        val s = scheduleOrNull(scheduleId) ?: return emptyList()
        val all = coursesForWeek(scheduleId, week)
        return if (s.showInactiveCourses) all else all.filter { it.active }
    }

    /**
     * 第 [week] 周各上课日日期（5 天模式 5 个、7 天模式 7 个）；周越界返回空。
     * 周按**日历周**对齐：第 1 周 = termStart 所在的周一~周日周（开学日可为任意星期几，
     * 开学前的那几天也落在第 1 周内），第 N 周周一 = 第 1 周周一 + (N-1)*7。
     * 同一公式向负数延伸：第 0 周 = 开学前一个日历周，第 -1 周再往前一周……
     * （学期前的周页即由此取日期，与「今天」无关）。
     */
    fun datesForWeek(scheduleId: String, week: Int): List<IsoDate> {
        val s = scheduleOrNull(scheduleId) ?: return emptyList()
        if (week > s.totalWeeks) return emptyList()
        val base = s.termStart.mondayOfWeek() + (week - 1) * 7
        return (0 until s.daysPerWeek).map { base + it }
    }

    // ---------- 当前周 ----------

    /**
     * [today] 按日历周对齐的**原始周号**：第 1 周 = termStart 所在日历周（周一~周日）。
     * 开学前为 0、-1、-2…（开学前的每个日历周在 UI 上都是一页「第 0 周」），
     * 学期中 1..totalWeeks，学期后 > totalWeeks；课表不存在返回 null。
     * 与 [termPosition] 的周号同源，只是不钳制、不区分学期前后。
     */
    fun calendarWeek(scheduleId: String, today: IsoDate = clock.today()): Int? {
        val s = scheduleOrNull(scheduleId) ?: return null
        return ((today.mondayOfWeek() - s.termStart.mondayOfWeek()) / 7).toInt() + 1
    }

    /**
     * [today] 相对学期位置；课表不存在返回 null。不钳制、不抛错。
     * 位置按**日历周**判定（与 [datesForWeek] 同一对齐）：今天所在周早于开学周 → Before，
     * 晚于结束周 → After，否则 InTerm(周号)——开学日是周中某天时，其所在周的
     * 前几天（尚未开学）也已算入第 1 周，与"第 N 周 = 第 N 个日历周"自洽。
     */
    fun termPosition(scheduleId: String, today: IsoDate = clock.today()): TermPosition? {
        val s = scheduleOrNull(scheduleId) ?: return null
        val diff = today.mondayOfWeek() - s.termStart.mondayOfWeek()
        return when {
            diff < 0 -> TermPosition.BeforeTerm
            diff > s.termEnd.mondayOfWeek() - s.termStart.mondayOfWeek() -> TermPosition.AfterTerm
            else -> TermPosition.InTerm((diff / 7).toInt() + 1)
        }
    }

    /** 学期内的当前周号；学期外或课表不存在为 null */
    fun currentWeek(scheduleId: String): Int? =
        (termPosition(scheduleId) as? TermPosition.InTerm)?.week

    // ---------- 分享 ----------

    /** 导出为 pretty JSON 文本（分享载荷），由调用方写入用户选定的文件 */
    suspend fun exportSchedule(id: String): ReadResult<String> {
        val s = scheduleOrNull(id) ?: return ReadResult.Err(ScheduleError.NotFound(id))
        return ReadResult.Ok(ShareCodec.encode(s, System.currentTimeMillis()))
    }

    /**
     * 导入分享 JSON 并保存为**新**课表：解析 → 版本/kind 闸门 → id 全量重铸 → 全量校验 →
     * 名称去重后缀 → 落盘。不切换激活课表（不劫持当前视图）。
     */
    suspend fun importSchedule(json: String): ReadResult<String> = mutex.withLock {
        val imported = when (val r = ShareCodec.decodeForImport(json)) {
            is ReadResult.Err -> return@withLock ReadResult.Err(r.error)
            is ReadResult.Ok -> r.value
        }
        val current = fileState.value
        val name = dedupName(imported.name, current.schedules.map { it.name }.toSet())
        val saved = imported.copy(name = name)
        val next = current.copy(schedules = current.schedules + saved)
        when (val r = commit(next)) {
            OpResult.Ok -> ReadResult.Ok(saved.id)
            is OpResult.Err -> ReadResult.Err(r.error)
        }
    }

    private fun dedupName(name: String, existing: Set<String>): String {
        if (name !in existing) return name
        var candidate = "$name (导入)"
        var i = 2
        while (candidate in existing) {
            candidate = "$name (导入 $i)"
            i++
        }
        return candidate
    }

    // ---------- 工具 ----------

    /** 时间归一化：`08:00` → `8:00`；非法文本原样保留（交由校验报错） */
    private fun normalizeSlots(slots: List<TimeSlotDef>): List<TimeSlotDef> = slots.map {
        TimeSlotDef(
            startTime = TimeText.normalize(it.startTime) ?: it.startTime,
            endTime = TimeText.normalize(it.endTime) ?: it.endTime,
        )
    }

    private fun ScheduleFile.replace(old: Schedule, new: Schedule): ScheduleFile =
        copy(schedules = schedules.map { if (it.id == old.id) new else it })

    companion object {
        /** 构建并从磁盘载入（阻塞 I/O 经 Dispatchers.IO） */
        suspend fun create(
            store: ScheduleStore,
            clock: Clock = Clock.system,
        ): ScheduleRepository = ScheduleRepository(store, clock).also { it.bootstrap() }
    }
}
