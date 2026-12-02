package com.fangyi.classpp.data

import com.fangyi.classpp.data.model.TagEntry
import com.fangyi.classpp.data.model.TagFile
import com.fangyi.classpp.data.store.CoalescingWriter
import com.fangyi.classpp.data.store.LoadIssue
import com.fangyi.classpp.data.store.LoadOutcome
import com.fangyi.classpp.data.store.TagStore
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
 * 用户自定义标签仓库：内存真源（StateFlow）+ 磁盘持久化（[TagStore]），与 TodoRepository 同构。
 *
 * - 读：StateFlow 直接 collect，无 I/O；
 * - 写：Mutex 串行化状态推进，内存先发 + 后台合并落盘（[CoalescingWriter]）——交互
 *   不再等一次整库序列化 + fsync；连续快速编辑合并为一次写。落盘失败时回滚到上次
 *   成功落盘的状态并经 [PersistFailureBus] 提示；
 * - [flush] 等全部入队快照落盘：备份导出、恢复重载等直接读盘的旁路前必须调用。
 *
 * 标签只有增删与改色（名字是唯一键，改名 = 全量待办回写，本期不做）。课程标签不在
 * 这里——它由课表数据派生（courses.distinctBy { it.name }），不入库；标签库只管
 * 用户在标签选择卡里自建的标签。
 *
 * 构造：测试用 [create] 注入 fake store；应用内经 [AppContainer] 装配（进程级单例）。
 */
class TagRepository internal constructor(
    private val store: TagStore,
) {
    private val mutex = Mutex()

    // 合并落盘：内存先发后由单条写协程串行落盘（失败/回滚语义见 CoalescingWriter）
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // 声明与初始化分开：onPersistFailed 回调内引用 writer 自身（判断代际），
    // 直接写在属性初始化器里会让类型推断自引用（TYPECHECKER_HAS_RUN_INTO_RECURSIVE_PROBLEM）
    private val writer: CoalescingWriter<TagFile>

    init {
        writer = CoalescingWriter(
            initial = TagFile(),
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
    private val fileState = MutableStateFlow(TagFile())

    private val _tags = MutableStateFlow<List<TagEntry>>(emptyList())
    val tags: StateFlow<List<TagEntry>> = _tags.asStateFlow()

    private val _loadState = MutableStateFlow(LoadState.Ready)
    val loadState: StateFlow<LoadState> = _loadState.asStateFlow()

    // ---------- 生命周期 ----------

    /** 从磁盘载入（阻塞 I/O，经 Dispatchers.IO） */
    private suspend fun bootstrap() {
        val outcome = withContext(Dispatchers.IO) { store.load() }
        _loadState.value = when (outcome.issue) {
            LoadIssue.None -> LoadState.Ready
            LoadIssue.RestoredFromBackup -> LoadState.RestoredFromBackup
            LoadIssue.ResetAfterCorruption -> LoadState.ResetAfterCorruption
        }
        val loaded = when (outcome) {
            is LoadOutcome.Loaded<TagFile> -> outcome.file
            is LoadOutcome.Fresh<TagFile> -> outcome.file
        }
        publish(loaded)
        // 装载出的状态即「已落盘」锚点：此后任何写失败都回滚到它，不会回滚成空库
        writer.markPersisted(loaded)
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

    private fun publish(file: TagFile) {
        fileState.value = file
        _tags.value = file.tags
    }

    /** 内存先发：发布后立即返回，整库写合并进后台落盘器；失败回滚见 [writer] 的回调 */
    private fun commit(next: TagFile): TagOpResult {
        publish(next)
        writer.enqueue(next)
        return TagOpResult.Ok
    }

    /** 等待全部入队快照落盘（备份导出 / 恢复重载等直接读盘的旁路前调用） */
    suspend fun flush() {
        writer.flush()
    }

    // ---------- 标签 CRUD ----------

    /** 新增标签：trim 非空、库内不重名后追加（新标签排在末尾，保持创建顺序） */
    suspend fun addTag(name: String, colorArgb: Long? = null): TagOpResult = mutex.withLock {
        val prepared = name.trim()
        if (prepared.isEmpty()) return@withLock TagOpResult.Err(TagError.BlankName)
        if (fileState.value.tags.any { it.name == prepared }) {
            return@withLock TagOpResult.Err(TagError.DuplicateName(prepared))
        }
        commit(TagFile(fileState.value.formatVersion, fileState.value.tags + TagEntry(prepared, colorArgb)))
    }

    /** 按名字删除标签 */
    suspend fun removeTag(name: String): TagOpResult = mutex.withLock {
        if (fileState.value.tags.none { it.name == name }) {
            return@withLock TagOpResult.Err(TagError.NotFound(name))
        }
        commit(TagFile(fileState.value.formatVersion, fileState.value.tags.filterNot { it.name == name }))
    }

    /**
     * 重命名标签：只改标签库里的名字——待办侧的引用回写由调用方跟进（[TodoRepository]
     * 的 renameTagInTodos，两个文件无法同一次提交原子落盘），本方法先落标签库。
     * 校验同 [addTag]：新名 trim 非空、不与其它标签重名；与原标签同名 = 无操作（允许确认）。
     */
    suspend fun renameTag(from: String, to: String): TagOpResult = mutex.withLock {
        val prepared = to.trim()
        if (prepared.isEmpty()) return@withLock TagOpResult.Err(TagError.BlankName)
        if (fileState.value.tags.none { it.name == from }) {
            return@withLock TagOpResult.Err(TagError.NotFound(from))
        }
        if (prepared != from && fileState.value.tags.any { it.name == prepared }) {
            return@withLock TagOpResult.Err(TagError.DuplicateName(prepared))
        }
        commit(
            TagFile(
                fileState.value.formatVersion,
                fileState.value.tags.map { if (it.name == from) it.copy(name = prepared) else it },
            ),
        )
    }

    /**
     * 标签整表替换：编辑态确认（拖拽重排）、批量删除（滤除）共用这一个入口（同
     * [TodoRepository.setGroups] 的整表语义）。归一化：name trim、空白丢弃、按名去重
     * （保留首个）。标签无置顶概念，不做划分；待办侧的解绑由调用方跟进
     * （[TodoRepository.removeTagsFromTodos]，两个文件无法同一次提交原子落盘）。
     */
    suspend fun setTags(newTags: List<TagEntry>): TagOpResult = mutex.withLock {
        val cleaned = newTags
            .map { it.copy(name = it.name.trim()) }
            .filter { it.name.isNotEmpty() }
            .distinctBy { it.name }
        commit(TagFile(fileState.value.formatVersion, cleaned))
    }

    /** 改标签色（颜色选择器接入后用）；null = 回到跟随主题 Primary */
    suspend fun setTagColor(name: String, colorArgb: Long?): TagOpResult = mutex.withLock {
        if (fileState.value.tags.none { it.name == name }) {
            return@withLock TagOpResult.Err(TagError.NotFound(name))
        }
        commit(
            TagFile(
                fileState.value.formatVersion,
                fileState.value.tags.map { if (it.name == name) it.copy(colorArgb = colorArgb) else it },
            ),
        )
    }

    companion object {
        /** 构建并从磁盘载入（阻塞 I/O 经 Dispatchers.IO） */
        suspend fun create(store: TagStore): TagRepository = TagRepository(store).also { it.bootstrap() }
    }
}
