package com.fangyi.classpp.data.xmu

import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoTimeKind
import java.security.MessageDigest

/** 单条远端待办的映射结果：成功映射成 [Todo]，或按原因跳过（同步层计数展示） */
sealed interface XmuMapOutcome {
    data class Mapped(val todo: Todo) : XmuMapOutcome
    data class Skipped(val reason: SkipReason) : XmuMapOutcome
}

/**
 * 跳过原因（预览摘要聚合展示；InvalidId/NotStudent 属接口异常形态，计入「无效」）。
 * [NoDeadline]（end_time 为空）是合法业务形态——作业类无截止不导入，测验（exam/quiz）
 * 无截止照常导入；[DeadlineUnparseable]（非空但解析失败）是接口形态变化的信号，
 * UI 单独提示，不能混在「无截止」里静默跳过。
 */
enum class SkipReason {
    NotStudent, InvalidId, BlankTitle, NoDeadline, DeadlineUnparseable, Locked, Overdue,
}

/**
 * 课程中心待办 → Classpp [Todo] 的映射与过滤。
 *
 * 本地 id 取确定性 `xmu-{courseId}-{activityId}`：重复同步天然幂等——再次导入只会撞
 * [com.fangyi.classpp.data.TodoError.DuplicateId]，不会产生重复待办。只设截止
 * （timeKind=None + deadline 成对，无截止的测验则两者皆空）、不设时段/日期；只增不改，
 * 不写回远端。
 */
object XmuTodoMapper {

    const val SOURCE_XMU = "xmu"
    const val ID_PREFIX = "${SOURCE_XMU}-"

    /** 自动分组稳定标识：远端 type → 本地分组（[TodoGroup.autoKey]）。未知 type 不分组 */
    const val AUTO_GROUP_KEY_HOMEWORK = "xmu:homework"
    const val AUTO_GROUP_KEY_QUIZ = "xmu:quiz"

    /** 分组键的固定顺序（新建分组时按「作业、测验」追加，避免受远端返回顺序影响） */
    val AUTO_GROUP_KEY_ORDER = listOf(AUTO_GROUP_KEY_HOMEWORK, AUTO_GROUP_KEY_QUIZ)

    /**
     * 远端 `type` → 自动分组键；大小写/首尾空白容错。`homework` 归作业组，
     * `exam`（平台实测的测验类型，如「期末选择题练习」）/`quiz` 归测验组，其他取值
     * （含空串）返回 null——未知类型不猜、保持未分组。
     */
    fun autoGroupKey(type: String): String? = when (type.trim().lowercase()) {
        "homework" -> AUTO_GROUP_KEY_HOMEWORK
        "exam", "quiz" -> AUTO_GROUP_KEY_QUIZ
        else -> null
    }

    /** 是否测验类条目（exam/quiz）：无截止照常导入的判定口径 */
    fun isQuizType(type: String): Boolean = autoGroupKey(type) == AUTO_GROUP_KEY_QUIZ

    /**
     * 远端唯一键（课程 + activity id）：buildPlan 去重与 entries 映射（内存/落盘）的统一键。
     * 与 [localId] 同含 courseId——activity id 若只在课程内唯一，同 id 不同课程也不会互相顶掉。
     */
    fun remoteKey(dto: XmuTodoDto): String = remoteKey(dto.courseId, dto.id)

    /** 映射条目的远端唯一键（与 dto 同口径）：entries 的内存 map 一律按它配对，不能按 remoteId 单键 */
    fun remoteKey(entry: XmuSyncEntry): String = remoteKey(entry.courseId, entry.remoteId)

    fun remoteKey(courseId: Long, activityId: Long): String = "xmu:$courseId:$activityId"

    /**
     * 确定性本地 id：`xmu-{courseId}-{activityId}`。courseId 一并入键——activity id 若只在
     * 课程内唯一，同 id 不同课程也不会互相顶掉（formatVersion 2 起）。
     */
    fun localId(dto: XmuTodoDto): String = "$ID_PREFIX${dto.courseId}-${dto.id}"

    /**
     * formatVersion 1 的本地 id 口径（不含 courseId）：**只用于**升级或映射丢失时找回旧条目，
     * 新导入不再使用。迁移期映射丢失时由通用引擎按确定性 id 找回（v1 口径仅发布前老版本）。
     */
    fun legacyLocalId(dto: XmuTodoDto): String = "$ID_PREFIX${dto.id}"

    /** 判断本地待办是否来自课程中心（来源标识之外的防御性口径，退出清理也按它圈定） */
    fun isSyncedLocalId(id: String): Boolean = id.startsWith(ID_PREFIX)

    /**
     * 同步待办匹配到的课程标签：来源课程名（去首尾空格）在 [courseNames]（激活课表课程名集）
     * 内时返回课表内的课程名（即「当前课表内有对应的课程」），否则 null；非课程中心来源恒 null。
     */
    fun matchedCourseTag(todo: Todo, courseNames: Set<String>): String? =
        if (todo.source == SOURCE_XMU) {
            todo.sourceDetail?.trim()?.takeIf { it in courseNames }
        } else {
            null
        }

    /** 跳转链接：作业走活动路由 `#/{id}`，测验（exam）走测验路由 `#/exam/{id}`（实测 2026-12-02） */
    fun activityUrl(dto: XmuTodoDto): String {
        val route = if (dto.type.trim().equals("exam", ignoreCase = true)) {
            "#/exam/${dto.id}"
        } else {
            "#/${dto.id}"
        }
        return "https://lnt.xmu.edu.cn/course/${dto.courseId}/learning-activity$route"
    }

    /**
     * 映射一条远端待办；不满足导入条件返回 Skipped（原因见 [SkipReason]）：
     * 非学生 / id 非法 / 标题空白 / 截止缺失或解析失败，以及默认滤掉的已锁定与已过期
     * （[includeClosedOrOverdue]=true 时后两类放行，预留给设置开关）。
     * 截止为空与「非空但解析不了」分开计数：后者是接口形态变化的信号。
     * 无截止的测验（exam/quiz）照常导入（只设课程备注与链接、不设截止），
     * 其他类型无截止仍按 [SkipReason.NoDeadline] 跳过。
     */
    fun map(
        dto: XmuTodoDto,
        nowMillis: Long,
        includeClosedOrOverdue: Boolean = false,
    ): XmuMapOutcome {
        if (!dto.isStudent) return XmuMapOutcome.Skipped(SkipReason.NotStudent)
        if (dto.id <= 0L) return XmuMapOutcome.Skipped(SkipReason.InvalidId)
        val name = dto.title.trim()
        if (name.isEmpty()) return XmuMapOutcome.Skipped(SkipReason.BlankTitle)
        val end = dto.endTime
        val deadline = XmuTime.parseDeadline(end)
        if (deadline == null) {
            if (!end.isNullOrBlank()) {
                return XmuMapOutcome.Skipped(SkipReason.DeadlineUnparseable)
            }
            if (!isQuizType(dto.type)) {
                return XmuMapOutcome.Skipped(SkipReason.NoDeadline)
            }
        }
        if (dto.isLocked && !includeClosedOrOverdue) return XmuMapOutcome.Skipped(SkipReason.Locked)
        if (deadline != null && !includeClosedOrOverdue &&
            XmuTime.isOverdue(deadline, nowMillis)
        ) {
            return XmuMapOutcome.Skipped(SkipReason.Overdue)
        }
        return XmuMapOutcome.Mapped(
            Todo(
                id = localId(dto),
                name = name,
                timeKind = TodoTimeKind.None,
                deadlineDate = deadline?.date,
                deadlineMinute = deadline?.minute,
                countdown = deadline != null,
                note = buildNote(dto),
                source = SOURCE_XMU,
                sourceDetail = dto.courseName.trim().ifEmpty { null },
            ),
        )
    }

    /**
     * 备注正文：课程名 + 类型 + 作业要求（可选）+ 跳转链接
     * （详情浮层直接可见可复制）。
     *
     * 附件**不写入备注**：同步附件以结构化 [com.fangyi.classpp.data.model.TodoAttachment]
     * 进入详情页「附件」区，按需下载。附件的远端正文由 [requirement.description] 提供。
     *
     * [requirement] 为 null 或正文为空时输出与旧版本逐字一致。
     */
    fun buildNote(
        dto: XmuTodoDto,
        requirement: XmuActivityRequirement? = null,
    ): String = buildString {
        append("课程：").append(dto.courseName)
        append("\n类型：").append(dto.type)
        val description = requirement?.description?.trim().orEmpty()
        if (description.isNotEmpty()) {
            append("\n作业要求：").append(description)
        }
        append("\n").append(activityUrl(dto))
    }

    /** 远端内容哈希（标题|截止|课程|类型）：P2 判断远端是否变化用；只落哈希不落标题原文 */
    fun remoteHash(dto: XmuTodoDto): String = sha256(
        listOf(dto.title.trim(), dto.endTime ?: "", dto.courseName, dto.type).joinToString("|"),
    )

    /** 本地内容哈希：导入时对映射结果取哈希，作为「用户是否编辑过」的基线（P2 冲突检测用） */
    fun localHash(todo: Todo): String = sha256(
        listOf(
            todo.name,
            todo.deadlineDate?.toString() ?: "",
            todo.deadlineMinute?.toString() ?: "",
            todo.note,
        ).joinToString("|"),
    )

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}

/**
 * 自动分组的默认显示名：AppContainer 按当前语言注入（[com.fangyi.classpp.R.string.xmu_group_homework]
 * / [com.fangyi.classpp.R.string.xmu_group_quiz]）；纯 JVM 测试与未注入场景回退中文。
 * 名称只在分组**首次创建**时写入 [com.fangyi.classpp.data.model.TodoGroup.name]，之后以
 * [com.fangyi.classpp.data.model.TodoGroup.autoKey] 定位，用户重命名不会被同步覆盖。
 */
data class XmuAutoGroupNames(
    val homework: String = "作业",
    val quiz: String = "测验",
) {
    /** 分组键 → 创建时使用的默认名；未知键返回 null（不建组） */
    fun nameFor(autoKey: String): String? = when (autoKey) {
        XmuTodoMapper.AUTO_GROUP_KEY_HOMEWORK -> homework
        XmuTodoMapper.AUTO_GROUP_KEY_QUIZ -> quiz
        else -> null
    }
}

/**
 * 展示用派生：课程中心同步的待办匹配到激活课表课程时，把对应课程标签直接并入 [Todo.tags]
 * ——与手动勾选的课程标签完全同口径：卡片按普通标签胶囊渲染（tagColors 取课程卡配色）、
 * 编辑/详情浮层显示为已选中、课程详情浮层按课程名关联待办也能命中。幂等；未匹配原样返回。
 * 只在 UI 展示源上派生，不写回仓库（用户编辑保存时随 selectedTags 自然落库）。
 */
fun Todo.withMatchedCourseTag(courseNames: Set<String>): Todo {
    val tag = XmuTodoMapper.matchedCourseTag(this, courseNames) ?: return this
    return if (tag in tags) this else copy(tags = tags + tag)
}
