package com.fangyi.classpp.data.ai

import com.fangyi.classpp.data.Clock
import com.fangyi.classpp.data.LoadState
import com.fangyi.classpp.data.ReadResult
import com.fangyi.classpp.data.TodoValidator
import com.fangyi.classpp.data.isCheckInMode
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.occurrencesBetween
import com.fangyi.classpp.data.store.LoadIssue
import com.fangyi.classpp.data.store.LoadOutcome
import com.fangyi.classpp.data.systemMinuteOfDay
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicReference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

/** 一次对话调用的上下文快照：由 contextProvider 从各仓库 StateFlow 现取（只读，不落盘） */
data class AiChatContext(
    val schedule: Schedule? = null,
    val currentWeek: Int? = null,
    /** 活跃待办（不含归档/软删除），含已完成 */
    val todos: List<Todo> = emptyList(),
    /** 已归档待办（不含软删除）：AI 的「取消归档」目标来源 */
    val archivedTodos: List<Todo> = emptyList(),
    /** 回收站待办（软删除）：AI 的「恢复」目标来源 */
    val deletedTodos: List<Todo> = emptyList(),
    val groups: List<String> = emptyList(),
    val tags: List<String> = emptyList(),
    /**
     * 课程标签：激活课表的课程名（按名字去重，保持课表顺序）。与 [tags]（用户标签库）
     * 是两个命名空间——课程标签由课表派生、不入库（见 TagRepository 注释），但同样是
     * 合法的 tag 值；装配方按 `courses.distinctBy { it.name }` 取，与 UI 课程标签区同口径。
     */
    val courseTags: List<String> = emptyList(),
    /** “今天”：工具执行时由仓库用自身时钟覆盖，与 system prompt 的日期口径一致 */
    val today: IsoDate = IsoDate.today(),
    /**
     * 当前时刻（当天第几分钟 0..1439）：工具执行时由仓库用自身时钟覆盖，与 [today] 同源。
     * `get_current_time` 用它回答“现在几点”，避免跨午夜后日期与时刻来自两个时钟。
     */
    val nowMinute: Int = systemMinuteOfDay(),
    /**
     * 写工具的执行通道：由仓库在原生工具循环里按当前 assistant 消息绑定。
     * **不是注入内容**——不参与提示词拼装，只把「参数已校验的动作」交回仓库执行；
     * null = 当前调用不支持写工具（如 JSON 回退模式），写工具会返回 `wrong_state`。
     */
    val writes: AiToolWriteGateway? = null,
    /**
     * 当前模型声明的上下文窗口（token）；0 = 未知。只影响工具结果的预算缩放，
     * 不进提示词。仓库在工具执行前按当前连接配置覆盖。
     */
    val modelContextWindowTokens: Int = 0,
)

/**
 * UI 发送入口的受理结果：只有 [Accepted] 才清空输入与待发图片；[Busy] 保留草稿并轻提示；
 * [NotConfigured] 保留草稿并打开配置引导。拒绝时绝不能静默吞掉用户内容。
 */
sealed interface SendAcceptance {
    data class Accepted(val job: Job) : SendAcceptance

    data object Busy : SendAcceptance

    data object NotConfigured : SendAcceptance
}

/**
 * 待办落库回调：AI 回复解析出的待办由仓库直接写入 TodoRepository（无需用户确认）。
 * 抽成接口是为了让 AiChatRepository 不反向依赖具体仓库、单测可注入 fake。
 * 返回 true = 整批落库成功（`TodoRepository.addTodos` 是全量校验、零落盘的批量语义）。
 */
fun interface AiTodoPersister {
    suspend fun addAll(todos: List<Todo>): Boolean
}

/** 新建分组/标签的写入结果：同名已存在也算成功（工具层据此回报「已存在」而不是报错）。 */
enum class AiOrganizerWriteOutcome { Created, Existing, Failed }

/**
 * AI 新建待办分组/标签的写入口（立即落库）。
 *
 * 与 [AiTodoPersister] 同样抽成接口：AiChatRepository 不反向依赖具体数据仓库，单测可注入
 * fake。实现侧接 `TodoRepository.applyGroupAssignments`（分组在 mutex 内原子追加，同名幂等）
 * 与 `TagRepository.addTag`（同名返回 DuplicateName，转为 [AiOrganizerWriteOutcome.Existing]）。
 *
 * 只负责新建；重命名/删除仍走现有分组/标签管理 UI。
 */
interface AiTodoOrganizerWriter {
    suspend fun ensureGroup(name: String): AiOrganizerWriteOutcome

    suspend fun ensureTag(name: String): AiOrganizerWriteOutcome

    companion object {
        /** 未装配时的安全默认：写失败，避免工具在漏装配时静默成功 */
        val Unavailable: AiTodoOrganizerWriter = object : AiTodoOrganizerWriter {
            override suspend fun ensureGroup(name: String): AiOrganizerWriteOutcome =
                AiOrganizerWriteOutcome.Failed

            override suspend fun ensureTag(name: String): AiOrganizerWriteOutcome =
                AiOrganizerWriteOutcome.Failed
        }
    }
}

/**
 * AI 修改/删除待办的写入口（用户确认后才会调用）。
 *
 * 与 [AiTodoPersister] 分开：新建仍是「立即落库」语义，修改/删除走确认卡，
 * 两者的失败处理与测试替身都不同。实现侧接 `TodoRepository.updateTodo`（归一化 +
 * 校验 + 单次提交）与 `removeTodos`（批量软删除、单次提交）。
 */
interface AiTodoChangeWriter {
    /** 写入一条修改后的待办；false = 归一化/校验/落盘失败 */
    suspend fun update(todo: Todo): Boolean

    /** 批量软删除（移入回收站）；false = 落盘失败 */
    suspend fun deleteAll(ids: List<String>): Boolean

    /** 普通待办的完成/取消完成；false = 落盘失败 */
    suspend fun setCompleted(id: String, completed: Boolean): Boolean

    /** 重复待办某一期的完成/取消完成；false = 落盘失败 */
    suspend fun setOccurrenceCompleted(id: String, date: IsoDate, completed: Boolean): Boolean

    /** 归档（隐藏并冻结）；false = 落盘失败 */
    suspend fun archive(id: String): Boolean

    /** 取消归档；false = 落盘失败 */
    suspend fun unarchive(id: String): Boolean

    /** 从回收站恢复；false = 落盘失败 */
    suspend fun restore(id: String): Boolean
}

/** 保存 AI 配置的结果：配置本身是否落盘 + 保存后是否具备可解密的 Key */
data class AiConfigSaveOutcome(
    val configSaved: Boolean,
    val keySaved: Boolean,
)

/**
 * 「保存为新方案」时沿用已存 API Key 的来源（[AiChatRepository.createProfile] 的
 * `apiKey` 为空时生效）：浮层草稿来自哪个条目，Key 就从哪里带进新方案。
 */
sealed interface AiProfileKeySource {

    /** 「自定义」槽位：Key 迁入新方案后，槽位里的 Key 一并置空（移动而非复制） */
    data object CustomSlot : AiProfileKeySource

    /** 已保存方案：Key 复制进新方案，来源方案的 Key 保留 */
    data class SavedProfile(val id: String) : AiProfileKeySource
}

/**
 * AI 对话仓库：内存真源（StateFlow）+ 磁盘持久化（[AiChatStore]），与 TodoRepository
 * 同构；流式增量按 50ms 合并后写入消息流（UI 约 20 次/秒刷新）。
 *
 * **多对话模型**：真源是 [_conversations]（每场对话各自的消息），[_activeConversationId]
 * 指向当前活跃对话；公开的 [messages] 是活跃对话消息的同步镜像（见 [updateConversation]）。
 * 每场发送在锁内绑定一场对话（无活跃对话时隐式新建，未命名借首条用户消息命名），
 * 流式增量按绑定 id 定向落库——中途切换对话，回复仍完整落在发起时的对话里。
 *
 * **调用编排**（见 .mimocode/docs/AI功能计划.md §6.3）：
 * - [send] 先对历史窗口拍快照 → 追加 user 消息与空的 assistant 占位 → 拼 system
 *   prompt（上下文快照 + 历史快照 + 本轮 user）→ [AiClient.streamChat] 流式 →
 *   完成后解析草稿块 → **直接映射并落库** → 把创建成功的 todo id 挂到消息上 → 落盘；
 * - 中断/失败保留半截文本（interrupted 标记 + [lastError]），重试走 [retryLast]
 *   （不重复追加 user 消息）；半截回复不创建待办——只认完整结束的回复；
 * - 发送 Job 归仓库自有的 [scope]（[sendInBackground] / [retryInBackground]）：收起
 *   对话浮层、旋转屏幕都不会中断流；停止 = [cancelSending]，[send] 捕获
 *   CancellationException 后先落盘半截再原样传播——取消语义不吞；
 * - 流过长时按 [CHECKPOINT_INTERVAL_MILLIS] 节流做半截 checkpoint，进程被杀也能
 *   恢复已收到的部分。
 *
 * **待办落库**：草稿解析成功后由 [persister] 写入待办库，消息只落成功创建的 id；
 * UI 从 TodoRepository 现取内容渲染 NoteCard（详情/编辑/侧划删除都走真实待办）。
 * 缺名称的草稿会被映射器滤掉（否则整批校验失败），落库抛错则消息标记
 * [AiChatMessage.todoSaveFailed]。
 *
 * **修改/删除待办**：updates/deletes 不直接写库——解析后校验目标与补丁，挂到消息的
 * [AiChatMessage.todoChanges] 上等待用户确认；确认卡「应用变更」经 [changeWriter]
 * 逐条写入（删除为软删除），状态随消息落盘；「忽略」只把待确认标记为已忽略。
 * 只有完整结束的回复才会生成待确认变更（半截回复不产生）。
 *
 * **完成/取消完成**：completes/reopens 解析后**直接执行**（重复待办按注入的期次日期
 * 校验），结果挂到 [AiChatMessage.todoCompletions]；[undoTodoCompletionInBackground]
 * 可按记录反向写回（撤销失败只标记状态，不谎报原操作未发生）。
 *
 * **归档/取消归档/恢复**：archives/unarchives/restores 同样**直接执行**（目标必须处于
 * 对应状态：活跃→归档、已归档→取消归档、回收站→恢复），结果挂到
 * [AiChatMessage.todoLifecycles]，[undoTodoLifecycleInBackground] 反向写回。
 *
 * **原生工具（P1 只读 / P2 写 / P3 精简上下文）**：连接支持时把 4 个只读工具与 5 个写工具作为 native
 * tools 发送；模型返回 tool_calls 就顺序执行、回填 `tool(results)` 再请求，最多
 * [MAX_TOOL_ROUNDS] 轮 / [MAX_TOTAL_CALLS] 次调用。只读自动执行；新建/完成/归档经
 * [AiToolWriteGateway] 立即落库并可撤销；修改/删除只生成待确认变更（确认卡仍是唯一
 * 写入口）。工具结果与调用成对写入 [AiChatMessage.toolRounds]（v3），最近两轮精确回放、
 * 更早轮次折叠；连接不支持（400 且去掉 tools 重试成功）时缓存 Unsupported 并回退到
 * 现有 JSON 信封。回退模式的写操作仍走 JSON 代码块 + 确认卡/撤销；原生模式下不再解析
 * 正文 JSON 块，避免同一动作执行两次。
 *
 * 写：Mutex 串行化（同一次对话期间禁止并发 send），流程 = 内存变更 → `store.save`
 * → 成功与否只影响下次装载（对话历史可弃，失败不回滚内存）。对话管理操作
 * （[createConversation] / [switchConversation] / [deleteConversation]）刻意不取该
 * Mutex——否则「新建/切换/删除」会卡到在途流式结束；安全性由定向写入保证（见
 * [updateConversation]），落盘仍统一经 [persistMutex] 串行。
 */
class AiChatRepository internal constructor(
    private val store: AiChatStore,
    private val settings: AiSettingsStore,
    private val client: AiClient,
    /** 上下文快照提供方：AppContainer 装配时读各仓库 StateFlow.value（同步、无 I/O） */
    private val contextProvider: () -> AiChatContext,
    /** AI 创建待办的落库入口（AppContainer 接 TodoRepository.addTodos） */
    private val persister: AiTodoPersister,
    /** AI 修改/删除待办的写入口（用户确认后调用；AppContainer 接 updateTodo/removeTodos） */
    private val changeWriter: AiTodoChangeWriter,
    /** AI 新建分组/标签的写入口（立即落库；AppContainer 接分组归并与标签库） */
    private val organizerWriter: AiTodoOrganizerWriter = AiTodoOrganizerWriter.Unavailable,
    /**
     * 图片附件库（AppContainer 接 filesDir/ai_chat_images）：UI 借它导入相册/拍照图片，
     * 发送时在锁内把消息引用的文件编码进请求。公开给 UI 是浮层直连仓库架构下的
     * 服务定位（同 messages/sending 的取用方式）。
     */
    val imageStore: AiImageStore,
    private val clock: Clock = Clock.system,
    private val nowMillis: () -> Long = System::currentTimeMillis,
) {
    private val mutex = Mutex()

    /** 落盘互斥：checkpoint 与最终落盘并发时，快照必须在锁内取，防旧快照覆盖新文件 */
    private val persistMutex = Mutex()

    /** 仓库自有协程域：发送 Job 不随浮层卸载/Activity 重建取消（AppContainer 进程级单例） */
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    /** 发送闸门：[_sending] 是异步翻转的，靠它挡住两次快速点击导致的并发 send */
    private val sendGate = AtomicBoolean(false)
    private val activeSend = AtomicReference<Job?>(null)

    /** 在途发送绑定的对话 id（send/retry 锁内绑定）：删除对话时据此决定是否掐断在途流 */
    private val activeSendConversationId = AtomicReference<String?>(null)

    /** 上次 checkpoint 时刻（[nowMillis] 口径）；只由流式回调线程写，读侧加 @Volatile */
    @Volatile
    private var lastCheckpointAt = 0L

    /** checkpoint 在途闸门：上一次整库写未完成时跳过本次，避免流式期间排队堆积 */
    private val checkpointInFlight = AtomicBoolean(false)

    /**
     * 流式增量缓冲：SSE 回调线程只 append（O(chunk)），经 [STREAM_FLUSH_INTERVAL_MILLIS]
     * 合并后一次性更新 StateFlow。避免每个 token 都复制全部对话/消息列表并重组整棵浮层。
     */
    private val streamAccumulators = ConcurrentHashMap<String, StreamAccumulator>()

    private val _conversations = MutableStateFlow<List<AiConversation>>(emptyList())

    /** 全部对话（含各自消息，按创建顺序）；「所有对话」浮层据此渲染列表 */
    val conversations: StateFlow<List<AiConversation>> = _conversations.asStateFlow()

    private val _activeConversationId = MutableStateFlow<String?>(null)

    /** 当前活跃对话 id；null = 无对话（对话浮层走空态，「所有对话」入口点击无反应） */
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    /**
     * 活跃对话的消息镜像（对话浮层渲染源）。真源是 [_conversations] 里活跃对话的
     * messages，由 [updateConversation] 在每次定向变更后同步回填——保持同步赋值
     * （而非派生流）让「发送 → UI 可见」在同帧内可见，也保证既有读侧语义不变。
     */
    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    /**
     * 输入栏未发送的草稿：只存进程内存（不落盘、不进备份）——收起 AI 浮层后重新打开
     * 仍在，应用被彻底关闭（进程结束）才清空。发送成功后由浮层显式清空。
     */
    private val _inputDraft = MutableStateFlow("")
    val inputDraft: StateFlow<String> = _inputDraft.asStateFlow()

    private val _loadState = MutableStateFlow(LoadState.Ready)
    val loadState: StateFlow<LoadState> = _loadState.asStateFlow()

    /** 发送中（发送键变停止键、输入禁用）；一次只允许一场对话 */
    private val _sending = MutableStateFlow(false)
    val sending: StateFlow<Boolean> = _sending.asStateFlow()

    /** 正在应用待确认变更的消息 id（null = 空闲）；UI 据此显示进度并禁用按钮 */
    private val _todoChangesApplyingMessageId = MutableStateFlow<String?>(null)
    val todoChangesApplyingMessageId: StateFlow<String?> =
        _todoChangesApplyingMessageId.asStateFlow()

    /** 应用闸门：确认落库一次只允许一批（连点「应用变更」只认第一批） */
    private val applyChangesGate = AtomicBoolean(false)

    /** 正在撤销完成操作的消息 id（null = 空闲）；UI 据此禁用撤销按钮 */
    private val _todoCompletionUndoingMessageId = MutableStateFlow<String?>(null)
    val todoCompletionUndoingMessageId: StateFlow<String?> =
        _todoCompletionUndoingMessageId.asStateFlow()

    /** 撤销闸门：一次只处理一条撤销（连点只认第一次） */
    private val undoCompletionGate = AtomicBoolean(false)

    /** 正在撤销归档/恢复操作的消息 id（null = 空闲） */
    private val _todoLifecycleUndoingMessageId = MutableStateFlow<String?>(null)
    val todoLifecycleUndoingMessageId: StateFlow<String?> =
        _todoLifecycleUndoingMessageId.asStateFlow()

    /** 归档/恢复撤销闸门：一次只处理一条 */
    private val undoLifecycleGate = AtomicBoolean(false)

    /**
     * 最近一次失败的分类错误（UI 错误条 + 重试）。错误**归属对话**：真源是
     * [AiConversation.lastError]，随对话落盘——退出浮层、切走再切回、进程重启后错误条
     * 都还在原位。公开流是活跃对话的镜像：归属对话正在查看时才对外可见（在途流失败时
     * 用户可能已切到别的对话，错误条不能串场）。新发送 / 用户关闭时清空。
     */
    private val _lastError = MutableStateFlow<AiException?>(null)
    val lastError: StateFlow<AiException?> = _lastError.asStateFlow()

    /** 记录归属对话的失败（定向写入对话，[mirrorLastError] 决定是否对外可见） */
    private fun storeLastError(error: AiException, conversationId: String?) {
        val id = conversationId ?: return
        updateConversation(id) { it.copy(lastError = error.error) }
        mirrorLastError()
    }

    /** 重镜像 [lastError]：切换/新建/删除对话后，错误条随归属对话显隐 */
    private fun mirrorLastError() {
        _lastError.value = activeConversation()?.lastError?.let { AiException(it) }
    }

    /** 清空活跃对话的错误（新一轮发送开始 / 用户关闭 / 清空历史） */
    private fun clearLastError() {
        val active = activeConversation()
        if (active != null && active.lastError != null) {
            updateConversation(active.id) { it.copy(lastError = null) }
        }
        mirrorLastError()
    }

    /** 配置是否就绪（连接 + Key）；bootstrap 与设置页保存后刷新，UI 据此走引导态 */
    private val _configured = MutableStateFlow(false)
    val configured: StateFlow<Boolean> = _configured.asStateFlow()

    /** AI 配置方案库（不含「自定义」槽位）；方案写操作与 bootstrap 后刷新 */
    private val _profiles = MutableStateFlow<List<AiProfile>>(emptyList())
    val profiles: StateFlow<List<AiProfile>> = _profiles.asStateFlow()

    /** 当前激活方案 id；null = 使用「自定义」槽位 */
    private val _activeProfileId = MutableStateFlow<String?>(null)
    val activeProfileId: StateFlow<String?> = _activeProfileId.asStateFlow()

    /** 当前生效连接（活动方案或自定义槽位），设置页入口行据此显示摘要 */
    private val _activeConnection = MutableStateFlow(AiConnection())
    val activeConnection: StateFlow<AiConnection> = _activeConnection.asStateFlow()

    /**
     * Keystore 是否可用（响应式）：读取/保存 Key 后同步——那些操作正是可用性可能
     * 翻转的时机，UI 据此展示不可用横幅与保存失败原因。
     */
    private val _secureAvailable = MutableStateFlow(settings.secureAvailable)
    val secureAvailable: StateFlow<Boolean> = _secureAvailable.asStateFlow()

    /** 方案库解析曾失败（原始 JSON 已留证）：设置页提示重新保存配置 */
    private val _profilesCorrupt = MutableStateFlow(false)
    val profilesCorrupt: StateFlow<Boolean> = _profilesCorrupt.asStateFlow()

    /** 原生只读工具总开关（设置页可见；关闭后完全走 JSON 回退） */
    private val _toolsEnabled = MutableStateFlow(true)
    val toolsEnabled: StateFlow<Boolean> = _toolsEnabled.asStateFlow()

    /** 长按已选中的底部导航胶囊呼出 AI 对话（设置页可见，默认开启） */
    private val _navAiLongPressEnabled = MutableStateFlow(true)
    val navAiLongPressEnabled: StateFlow<Boolean> = _navAiLongPressEnabled.asStateFlow()

    // ---------- 生命周期 ----------

    /** 从磁盘装载（阻塞 I/O，经 Dispatchers.IO）；对话历史可弃，损坏降级零负担 */
    suspend fun bootstrap() {
        val outcome = withContext(Dispatchers.IO) { store.load() }
        _loadState.value = when (outcome.issue) {
            LoadIssue.None -> LoadState.Ready
            LoadIssue.RestoredFromBackup -> LoadState.RestoredFromBackup
            LoadIssue.ResetAfterCorruption -> LoadState.ResetAfterCorruption
        }
        val file = when (outcome) {
            is LoadOutcome.Loaded<AiChatFile> -> outcome.file
            is LoadOutcome.Fresh<AiChatFile> -> outcome.file
        }
        // v1 顶层 messages 包装成一场对话；活跃指针悬空（手工改档等）回落「最近更新」
        val (migratedFile, migrated) = migrateFile(file)
        // 上次进程在工具执行中途被杀：Pending/Running 的轮次在装载时视为已取消
        val (normalized, roundsNormalized) = normalizeToolRounds(migratedFile)
        // 旧消息可能没有 id（v1/v2 早期文件）：补 UUID，确认卡定位与 UI key 都依赖它
        val (identified, idsFilled) = ensureMessageIds(normalized)
        _conversations.value = identified.conversations
        _activeConversationId.value = identified.activeConversationId
            ?.takeIf { id -> identified.conversations.any { it.id == id } }
            ?: identified.conversations.maxByOrNull { it.updatedAtMillis }?.id
        _messages.value = activeConversation()?.messages ?: emptyList()
        // 错误随对话落盘：重新装载后按活跃对话镜像恢复（退出浮层 / 重启后错误条仍在）
        mirrorLastError()
        _toolsEnabled.value = withContext(Dispatchers.IO) { settings.loadToolsEnabled() }
        _navAiLongPressEnabled.value =
            withContext(Dispatchers.IO) { settings.loadNavAiLongPressEnabled() }
        // 孤儿图片清理：persist 截最旧/装载降级后，历史已不引用的图片副本不再留着；
        // 宽限期豁免「已导入未发送」的待发送图片（它们还没有消息引用）
        withContext(Dispatchers.IO) {
            val referenced = _conversations.value
                .flatMap { conversation -> conversation.messages.flatMap { it.images } }
            imageStore.deleteExcept(referenced.toHashSet(), minAgeMillis = ORPHAN_IMAGE_GRACE_MILLIS)
        }
        if (migrated || roundsNormalized || idsFilled) persist()
        refreshConfigured()
    }

    /**
     * 旧文件的消息没有 id（v1 迁移前 / v2 早期）：补 UUID 并重写落盘。
     * 确认卡的应用/忽略按消息 id 定位、UI 的 `key(message.id)` 也要求唯一——空串会在
     * 同一列表里产生重复 key。
     */
    private fun ensureMessageIds(file: AiChatFile): Pair<AiChatFile, Boolean> {
        var changed = false
        val conversations = file.conversations.map { conversation ->
            var conversationChanged = false
            val messages = conversation.messages.map { message ->
                if (message.id.isBlank()) {
                    changed = true
                    conversationChanged = true
                    message.copy(id = newMessageId())
                } else {
                    message
                }
            }
            if (conversationChanged) conversation.copy(messages = messages) else conversation
        }
        return if (changed) file.copy(conversations = conversations) to true else file to false
    }

    /**
     * 装载归一：上次进程在工具执行中途被杀时，`Pending/Running` 的轮次没有完整结果，
     * 回放时必须视为已取消（不参与精确回放），UI 也能显示「上次执行未完成」。
     */
    private fun normalizeToolRounds(file: AiChatFile): Pair<AiChatFile, Boolean> {
        var changed = false
        val conversations = file.conversations.map { conversation ->
            val messages = conversation.messages.map { message ->
                if (message.toolRounds.none {
                        it.status == AiToolRoundStatus.Pending || it.status == AiToolRoundStatus.Running
                    }
                ) {
                    message
                } else {
                    changed = true
                    message.copy(
                        toolRounds = message.toolRounds.map { round ->
                            if (round.status == AiToolRoundStatus.Pending ||
                                round.status == AiToolRoundStatus.Running
                            ) {
                                round.copy(status = AiToolRoundStatus.Cancelled)
                            } else {
                                round
                            }
                        },
                    )
                }
            }
            conversation.copy(messages = messages)
        }
        return if (changed) file.copy(conversations = conversations) to true else file to false
    }

    /**
     * v1 → v2 迁移：旧信封的顶层 messages 包成一场对话（标题按命名规则取首条用户
     * 消息截断），activeConversationId 指向它。v2 信封与空库原样返回（不动）。
     * 迁移是幂等的：重写落盘失败时下次装载会再次走到这里。
     */
    private fun migrateFile(file: AiChatFile): Pair<AiChatFile, Boolean> {
        if (file.conversations.isNotEmpty() || file.messages.isEmpty()) return file to false
        val conversation = AiConversation(
            id = java.util.UUID.randomUUID().toString(),
            title = deriveTitle(
                file.messages.firstOrNull { it.role == AiChatRole.User }?.content.orEmpty(),
            ).orEmpty(),
            createdAtMillis = file.messages.firstOrNull()?.createdAtMillis ?: 0L,
            updatedAtMillis = file.messages.lastOrNull()?.createdAtMillis ?: 0L,
            messages = file.messages,
        )
        return AiChatFile(
            formatVersion = AI_CHAT_FORMAT_VERSION,
            conversations = listOf(conversation),
            activeConversationId = conversation.id,
        ) to true
    }

    /**
     * 读凭据：SharedPreferences 读与 Keystore 解密都是阻塞 I/O，调用方可能在 Main
     * （对话浮层直接触发 send）——统一经 Dispatchers.IO。连接与 Key 必须走
     * [AiSettingsStore.loadActiveCredentials] 原子快照：分两次读会和「切换方案」交错成
     * A 端点 + B Key。
     */
    private suspend fun loadCredentials(): Pair<AiConnection, String?> =
        withContext(Dispatchers.IO) {
            val credentials = settings.loadActiveCredentials()
            _secureAvailable.value = settings.secureAvailable
            credentials.connection to credentials.apiKey
        }

    /** 设置页保存/清除配置后调用；发送前也兜底刷新一次 */
    suspend fun refreshConfigured() {
        val snapshot = withContext(Dispatchers.IO) {
            CredentialsSnapshot(
                profiles = settings.loadProfiles(),
                activeProfileId = settings.loadActiveProfileId(),
                connection = settings.loadConnection(),
                apiKey = settings.loadApiKey(),
                profilesCorrupt = settings.hasCorruptProfiles(),
            ).also { _secureAvailable.value = settings.secureAvailable }
        }
        _profiles.value = snapshot.profiles
        _activeProfileId.value = snapshot.activeProfileId
        _activeConnection.value = snapshot.connection
        _profilesCorrupt.value = snapshot.profilesCorrupt
        _configured.value = snapshot.connection.isReady(snapshot.apiKey)
    }

    /**
     * 设置页「工具调用」开关：写设置并同步内存。重新开启时清空当前连接的能力缓存，
     * 让下一次发送重新探测（否则曾经自动回退的连接会永远不再尝试原生 tools）。
     */
    suspend fun setToolsEnabled(enabled: Boolean): Boolean {
        val saved = withContext(Dispatchers.IO) {
            val ok = settings.saveToolsEnabled(enabled)
            if (ok && enabled) {
                val connection = settings.loadConnection()
                settings.saveToolCapability(connection.toolCapabilityKey(), AiToolCapability.Unknown)
            }
            ok
        }
        if (saved) _toolsEnabled.value = enabled
        return saved
    }

    /** 设置页「长按已选中的导航胶囊呼出 AI」开关：写设置并同步内存 */
    suspend fun setNavAiLongPressEnabled(enabled: Boolean): Boolean {
        val saved = withContext(Dispatchers.IO) { settings.saveNavAiLongPressEnabled(enabled) }
        if (saved) _navAiLongPressEnabled.value = enabled
        return saved
    }

    private class CredentialsSnapshot(
        val profiles: List<AiProfile>,
        val activeProfileId: String?,
        val connection: AiConnection,
        val apiKey: String?,
        val profilesCorrupt: Boolean = false,
    )

    // ---------- 对话 ----------

    /** 同步输入栏草稿（浮层键入时调用）：仅进程内存，语义见 [inputDraft] */
    fun updateInputDraft(text: String) {
        _inputDraft.value = text
    }

    /**
     * UI 发送入口：Job 归仓库所有（不随浮层卸载/旋转取消）。返回 [SendAcceptance]：
     * UI 只在 [SendAcceptance.Accepted] 时清空输入与待发图片，闸门被占用或未配置时
     * 草稿必须保留。异常不外抛——分类错误经 [lastError] 发布，停止走 [cancelSending]。
     *
     * @param images 随消息发送的图片附件（[AiImageStore] 目录内的文件名，UI 已导入完毕）
     */
    fun sendInBackground(text: String, images: List<String> = emptyList()): SendAcceptance {
        // 同步预检：未配置直接返回（不做异步翻转的 sending 判断，避免「可点但被吞」）
        if (!_configured.value) return SendAcceptance.NotConfigured
        val job = launchSend { send(text, images) } ?: return SendAcceptance.Busy
        return SendAcceptance.Accepted(job)
    }

    /** 同 [sendInBackground]，重试最后一场失败的对话 */
    fun retryInBackground(): Job? = launchSend { retryLast() }

    /** 停止生成：取消后台 Job；半截文本由 [send] 的取消路径标记并落盘 */
    fun cancelSending() {
        activeSend.get()?.cancel()
    }

    /**
     * 后台发送的统一收口：Job 的异常绝不能漏到 [scope]（SupervisorJob 下会进全局
     * 异常处理器，Android 上表现为崩溃）；发送自身的分类错误已在内部发布。
     *
     * 释放顺序：**先清在途绑定与 sending，再放闸门**——反过来的话 UI 可能先看到
     * 闸门空闲、后看到 sending=false，出现「可点但被吞」的窗口。兜底完成回调只负责
     * 协程体未启动（开跑前被取消）的情况。
     */
    private fun launchSend(block: suspend () -> Unit): Job? {
        if (!sendGate.compareAndSet(false, true)) return null
        val job = scope.launch {
            try {
                block()
            } catch (_: CancellationException) {
                // 停止：半截已由 send/retryLast 标记 interrupted 并（NonCancellable）落盘
            } catch (e: Exception) {
                // 非分类的意外异常：先补中断标记，重试入口才可用
                val conversationId = activeSendConversationId.get()
                conversationId?.let { markLastInterrupted(it) }
                storeLastError(AiException(AiError.BadResponse, detail = e.message), conversationId)
                // 错误随对话落盘：退出浮层 / 重启后仍能看到失败提示
                persist()
            } finally {
                // 先解除在途绑定（checkpoint 快照据此不再标 interrupted）与 sending，
                // 最后放闸门：新发送被受理时不会撞见旧 job 的收尾
                activeSendConversationId.set(null)
                _sending.value = false
                sendGate.set(false)
            }
        }
        activeSend.set(job)
        // 兜底：任务「开跑前就被取消」时协程体不会执行，finally 也不会跑
        job.invokeOnCompletion {
            activeSend.compareAndSet(job, null)
            sendGate.set(false)
        }
        return job
    }

    /**
     * 发送一条用户消息并流式接收回复。
     *
     * 未配置（连接或 Key 缺失）时刷新 [configured] 后静默返回：UI 据此渲染引导态。
     * 流式过程中的分类错误发布到 [lastError]，不抛出。
     *
     * 本轮发送在锁内绑定一场对话：无活跃对话（删光后首次发言）时隐式新建，未命名
     * 对话借首条用户消息自动命名；流式增量按绑定的 id 定向落库——即使用户中途切换
     * 对话，回复仍完整落在发起时的对话里，不打扰当前显示。
     *
     * 允许「有图无文本」（图片即提问）：正文与图片至少其一非空；纯图消息的对话名
     * 借不到文本，保持未命名（UI 回落「新对话」）。
     *
     * @param images 随消息发送的图片附件（[AiImageStore] 目录内的文件名，UI 已导入完毕）
     * @throws CancellationException 调用方取消（半截文本已标记 interrupted 并落盘）
     */
    suspend fun send(text: String, images: List<String> = emptyList()) {
        val trimmed = text.trim()
        if (trimmed.isEmpty() && images.isEmpty()) return
        mutex.withLock {
            val (connection, apiKey) = loadCredentials()
            _configured.value = connection.isReady(apiKey)
            if (!connection.isReady(apiKey)) return
            // 无 Key 服务商（本地 Ollama）按空串进入请求层：编解码器不发认证头
            val key = apiKey.orEmpty()

            val conversationId = ensureConversationLocked(trimmed)

            // 当前轮 user 文本超过上限：不静默截断（会改变用户意图），显式报错让用户拆分
            if (trimmed.length > MAX_USER_TEXT_CHARS) {
                storeLastError(
                    AiException(
                        AiError.InputTooLong,
                        detail = "user text ${trimmed.length} chars > $MAX_USER_TEXT_CHARS",
                    ),
                    conversationId,
                )
                persist()
                return
            }
            // 输入已受理，才把对话标记为「有在途流」：checkpoint 快照据此给尾部 assistant
            // 打 interrupted（见 persist）
            activeSendConversationId.set(conversationId)

            clearLastError()
            _sending.value = true
            try {
                val userMessage = AiChatMessage(
                    role = AiChatRole.User,
                    content = trimmed,
                    createdAtMillis = nowMillis(),
                    images = images,
                    id = newMessageId(),
                )
                // 占位 assistant 消息先入流，onDelta 按位更新它的 content
                val placeholder = AiChatMessage(
                    role = AiChatRole.Assistant,
                    content = "",
                    createdAtMillis = nowMillis(),
                    id = newMessageId(),
                )
                // 历史快照必须在本轮 user/占位入流之前拍：否则请求里会重复本轮 user，
                // 并夹带一条 content="" 的 assistant（部分网关直接回 400）
                val history = boundMessages(conversationId)
                appendMessages(conversationId) { it + userMessage + placeholder }
                lastCheckpointAt = nowMillis()

                val streamed = try {
                    streamConversationTurn(
                        conversationId = conversationId,
                        history = history,
                        userText = trimmed,
                        userImages = images,
                        connection = connection,
                        apiKey = key,
                    )
                } catch (e: CancellationException) {
                    // 停止/退出：半截文本保留，标记 interrupted；取消的协程里 withContext
                    // 会直接抛出，落盘必须包 NonCancellable 才能执行完
                    markLastInterrupted(conversationId)
                    withContext(NonCancellable) { persist() }
                    throw e
                } catch (e: AiException) {
                    markLastInterrupted(conversationId)
                    storeLastError(e, conversationId)
                    persist()
                    return
                }

                // 主流式已结束：解除在途标记。此后 finalize / 修复重试被取消时正文已完整，
                // 落盘快照不能再把这条回答标成 interrupted
                activeSendConversationId.set(null)

                // HTTP 200 + [DONE] 但正文、工具调用全空（网关内容过滤、纯推理无正文、
                // 代理空包）：不能当成功收尾——否则气泡永久停在「正在思考…」且重试闸门
                // 不认（尾部不是 interrupted）。工具轮有结果时正文可以为空。
                if (streamed.text.isBlank() && !streamed.usedTools) {
                    markLastInterrupted(conversationId)
                    storeLastError(
                        AiException(AiError.EmptyResponse, detail = "empty response"),
                        conversationId,
                    )
                    persist()
                    return
                }

        try {
            finalizeLast(
                conversationId,
                streamed.text,
                connection,
                key,
                streamed.usedTools,
                streamed.truncated,
            )
            persist()
        } catch (e: CancellationException) {
            // 正文已在 finalizeLast 第一步写全：草稿解析（可能含修复请求）阶段被取消
            // 时，落盘要抢在取消传播前完成，否则重启后整段回复消失
            withContext(NonCancellable) { persist() }
            throw e
        }
            } finally {
                _sending.value = false
            }
        }
    }

    /**
     * 重试最后一场失败的对话：移除尾部 interrupted 的 assistant 消息后按原 user
     * 消息重新流式（不重复追加 user 消息）。无可重试状态（没有 interrupted 尾巴）
     * 时静默返回。绑定当前活跃对话——重试入口只存在于正在查看的对话里。
     *
     * 被摘掉的尾巴上的结果卡片（待确认变更、完成/归档撤销入口）会搬到新的占位消息，
     * 不会随旧消息一起丢失。若旧尾巴执行过**已落库**的写工具，本次请求的 system prompt
     * 末尾会补一句 [AiPromptBuilder.RETRY_WRITE_NOTE]：工具轮次随消息一起消失，不提醒的
     * 话模型可能把同一条待办再写一遍。update/delete 只生成确认卡，不算已生效。
     * 该说明只影响本次请求，不落盘。
     */
    suspend fun retryLast() {
        // 尾部没有可重试标记但有错误时，退化为重发最后一条 user 消息（见下方 gate）
        var resend: Pair<String, List<String>>? = null
        mutex.withLock {
            val conversationId = _activeConversationId.value ?: return
            val bound = boundMessages(conversationId)
            val tail = bound.lastOrNull()?.takeIf { it.role == AiChatRole.Assistant }
            // 可重试状态：中断的尾巴，或因输出上限被截断的完整回复
            if (tail == null || (!tail.interrupted && !tail.truncated)) {
                // 非分类异常等场景尾部没有中断标记：错误条上的「重试」不能没反应。
                // 退化为重发最后一条 user 消息（不能持锁调用 send，退出锁后执行）。
                val lastUser = bound.lastOrNull { it.role == AiChatRole.User }
                if (activeConversation()?.lastError != null && lastUser != null) {
                    resend = lastUser.content to lastUser.images
                }
                return@withLock
            }
            // 尾部 user 消息整体重发（正文 + 图片附件；图片文件可能已被清理，编码侧跳过）
            val lastUser = bound.lastOrNull { it.role == AiChatRole.User } ?: return
            // 先确认凭据再动消息：未配置时直接返回，不留下「尾巴被摘掉」的坏状态
            val (connection, apiKey) = loadCredentials()
            _configured.value = connection.isReady(apiKey)
            if (!connection.isReady(apiKey)) return
            // 无 Key 服务商（本地 Ollama）按空串进入请求层：编解码器不发认证头
            val key = apiKey.orEmpty()
            activeSendConversationId.set(conversationId)
            // 重试会摘掉整条 assistant 消息（含工具轮次）：若它已经执行过**落库**的写工具，
            // 模型在历史里看不到，必须补一句提醒，否则会把同一条待办再写一遍。
            // update/delete 只生成了待确认卡，不能算「已生效」。
            val dropped = bound.takeLastWhile { it.role == AiChatRole.Assistant }
            val writesApplied = dropped.any { message ->
                message.toolRounds.any { round ->
                    round.results.any { result ->
                        !result.isError && AiToolRegistry.isPersistedWriteTool(result.name)
                    }
                }
            }
            // 结果卡片（新建/完成/归档的撤销入口、待确认的修改/删除）不能随旧消息丢失：
            // 搬到新的占位消息上，重试完成后仍可应用变更 / 撤销。
            val carried = dropped.fold(
                AiChatMessage(
                    role = AiChatRole.Assistant,
                    content = "",
                    createdAtMillis = nowMillis(),
                    id = newMessageId(),
                ),
            ) { acc, message ->
                acc.copy(
                    todoIds = acc.todoIds + message.todoIds,
                    todoSaveFailed = acc.todoSaveFailed || message.todoSaveFailed,
                    todoChanges = acc.todoChanges + message.todoChanges,
                    todoChangeDropped = acc.todoChangeDropped || message.todoChangeDropped,
                    todoCompletions = acc.todoCompletions + message.todoCompletions,
                    todoLifecycles = acc.todoLifecycles + message.todoLifecycles,
                )
            }
            updateConversation(conversationId) { conversation ->
                conversation.copy(messages = conversation.messages.dropLastWhile { it.role == AiChatRole.Assistant })
            }
            // 尾部那条 user 就是本次要重发的：留在 history 里会与下面的重发重复
            val history = boundMessages(conversationId).dropLast(1)
            clearLastError()
            _sending.value = true
            try {
                appendMessages(conversationId) { it + carried }
                lastCheckpointAt = nowMillis()
                val streamed = try {
                    streamConversationTurn(
                        conversationId = conversationId,
                        history = history,
                        userText = lastUser.content,
                        userImages = lastUser.images,
                        connection = connection,
                        apiKey = key,
                        systemNote = if (writesApplied) AiPromptBuilder.RETRY_WRITE_NOTE else null,
                    )
                } catch (e: CancellationException) {
                    // 取消路径的落盘同样包 NonCancellable（见 send 的同款注释）
                    markLastInterrupted(conversationId)
                    withContext(NonCancellable) { persist() }
                    throw e
                } catch (e: AiException) {
                    markLastInterrupted(conversationId)
                    storeLastError(e, conversationId)
                    persist()
                    return
                }
                // 主流式结束：解除在途标记（同 send），修复阶段被取消不标 interrupted
                activeSendConversationId.set(null)
                // 空回复同 send：标记中断 + 空回复错误，重试闸门才能再次发起
                if (streamed.text.isBlank() && !streamed.usedTools) {
                    markLastInterrupted(conversationId)
                    storeLastError(
                        AiException(AiError.EmptyResponse, detail = "empty response"),
                        conversationId,
                    )
                    persist()
                    return
                }
                try {
                    finalizeLast(
                        conversationId,
                        streamed.text,
                        connection,
                        key,
                        streamed.usedTools,
                        streamed.truncated,
                    )
                    persist()
                } catch (e: CancellationException) {
                    // 同 send：正文已完整时落盘不能被取消吞掉
                    withContext(NonCancellable) { persist() }
                    throw e
                }
            } finally {
                _sending.value = false
            }
        }
        // 无中断尾巴但有错误：重发最后一条 user 消息（send 会重新取锁，不能在上面的锁内调用）
        resend?.let { (text, images) -> send(text, images) }
    }

    /**
     * 一次用户轮次的流式结果：最终正文 + 本轮是否执行过工具（决定 finalize 是否覆盖
     * content）+ 是否因输出上限被截断（`finish_reason=length` / `stop_reason=max_tokens`）。
     */
    private data class StreamedTurn(
        val text: String,
        val usedTools: Boolean,
        val truncated: Boolean = false,
    )

    /** 输出被 token 上限截断：OpenAI `finish_reason=length`、Anthropic `stop_reason=max_tokens` */
    private fun AiStreamResult.isTruncated(): Boolean =
        finishReason?.lowercase() in TRUNCATED_FINISH_REASONS

    /**
     * 错误是否明确指向「不支持 tools/function calling」：只有这类 400 才值得缓存
     * Unsupported；鉴权、额度、模型名等同样可能回 400，不能一次性永久降级。
     */
    private fun AiException.indicatesToolsUnsupported(): Boolean {
        val text = detail?.lowercase() ?: return false
        return TOOL_UNSUPPORTED_HINTS.any { it in text }
    }

    /** JSON 里是否出现已注册的动作段键（用于区分「显式空信封」与「完全无动作的普通对象」） */
    private fun String.hasActionEnvelopeKey(): Boolean =
        ACTION_ENVELOPE_KEYS.any { contains("\"$it\"") }

    /**
     * 流式 + 工具循环（send / retryLast 共用）。
     *
     * - 原生 tools 可用时每轮 `streamChatWithTools`：有 tool_calls 就执行并追加
     *   `assistant(toolCalls)` + `tool(results)` 继续下一轮，直到模型给出最终正文或预算耗尽；
     * - 能力 Unknown 且带 tools 请求被判为 `BadResponse` 且未交付任何增量时，去掉 tools
     *   重试一次；成功才缓存 Unsupported（失败保留原错误，不写缓存）；
     * - 工具执行异常不抛出：执行器转成 `{ok:false}` 结果交回模型，让模型自行解释/重试；
     * - 取消原样传播：已执行结果先落盘，未执行的调用补 `cancelled` 结果；
     * - 结束时把本轮规模/延迟/工具调用写进 [AiDebugTrace]（仅 debug 构建记录，P3 观察口径）。
     */
    private suspend fun streamConversationTurn(
        conversationId: String,
        history: List<AiChatMessage>,
        userText: String,
        userImages: List<String>,
        connection: AiConnection,
        apiKey: String,
        /** 追加到 system prompt 末尾的一次性说明（重试时提醒不要重复写库），不落盘 */
        systemNote: String? = null,
    ): StreamedTurn {
        val capabilityKey = connection.toolCapabilityKey()
        // 诊断口径（P3）：首字延迟从进入本函数算起，含鉴权与建连；上下文规模取首次拼装的 turns
        val startedAt = nowMillis()
        var firstDeltaAt: Long? = null
        var promptChars = 0
        var promptTokens = 0
        var turnCount = 0
        var toolsAttached = false
        var requestCount = 0
        val callTraces = mutableListOf<AiToolTrace>()
        var capped = false
        var failure: String? = null

        // 当前轮图片只编码一次：native-tools 能力回退会重建 turns，复用同一批 base64
        var encodedUserImages: List<AiTurnImage>? = null
        suspend fun buildTurnsFor(native: Boolean): List<AiChatTurn> {
            val encoded = encodedUserImages ?: encodeImages(userImages).also {
                encodedUserImages = it
            }
            return buildTurns(
                history,
                userText,
                userImages,
                nativeTools = native,
                systemNote = systemNote,
                encodedUserImages = encoded,
                contextWindowTokens = connection.modelConfig(connection.model).contextWindowTokens,
            ).also { built ->
                val text = built.joinToString("") { it.content }
                promptChars = text.length
                promptTokens = AiDebugTrace.estimateTokens(text)
                turnCount = built.size
                toolsAttached = native
            }
        }

        fun markDelivered() {
            if (firstDeltaAt == null) firstDeltaAt = nowMillis() - startedAt
        }

        try {
            var capability = withContext(Dispatchers.IO) { settings.loadToolCapability(capabilityKey) }
            var toolsMode = _toolsEnabled.value && capability != AiToolCapability.Unsupported
            var turns = buildTurnsFor(toolsMode)
            var totalCalls = 0
            var turnResultChars = 0
            var usedTools = false

            while (true) {
                currentCoroutineContext().ensureActive()
                var delivered = false
                val round = try {
                    client.streamChatWithTools(
                        connection = connection,
                        apiKey = apiKey,
                        turns = turns,
                        tools = if (toolsMode) AiToolRegistry.nativeSpecs else emptyList(),
                        // 会话路由头按对话稳定：同一场对话的工具循环复用同一会话
                        sessionId = conversationId,
                        onDelta = { chunk ->
                            delivered = true
                            markDelivered()
                            appendToLast(conversationId, chunk)
                        },
                        onReasoning = { chunk ->
                            delivered = true
                            markDelivered()
                            appendReasoningToLast(conversationId, chunk)
                        },
                    )
                } catch (e: AiException) {
                    // 能力探测：Unknown 且带 tools 的 400/422（未交付任何增量）→ 去掉 tools 重试一次
                    if (toolsMode && capability == AiToolCapability.Unknown &&
                        e.error == AiError.BadResponse && !delivered
                    ) {
                        toolsMode = false
                        turns = buildTurnsFor(native = false)
                        val fallback = try {
                            client.streamChatWithTools(
                                connection = connection,
                                apiKey = apiKey,
                                turns = turns,
                                tools = emptyList(),
                                // 去掉 tools 的重试仍是同一场对话：会话标识保持一致
                                sessionId = conversationId,
                                onDelta = { chunk ->
                                    markDelivered()
                                    appendToLast(conversationId, chunk)
                                },
                                onReasoning = { chunk ->
                                    markDelivered()
                                    appendReasoningToLast(conversationId, chunk)
                                },
                            )
                        } catch (retry: CancellationException) {
                            throw retry
                        } catch (_: AiException) {
                            throw e // 重试也失败：按原错误分类展示，不改能力缓存
                        }
                        // 只有错误明确指向 tools 才缓存 Unsupported：鉴权/额度/普通参数错误
                        // 也常是 400，缓存下来会让一次偶发失败永久退化为 JSON 回退
                        if (e.indicatesToolsUnsupported()) {
                            withContext(Dispatchers.IO) {
                                settings.saveToolCapability(
                                    capabilityKey,
                                    AiToolCapability.Unsupported,
                                )
                            }
                            capability = AiToolCapability.Unsupported
                        }
                        toolsMode = false
                        // 无 tools 请求不应产生 tool_calls；即便网关乱回也按纯文本处理
                        return StreamedTurn(
                            text = fallback.text,
                            usedTools = false,
                            truncated = fallback.isTruncated(),
                        )
                    }
                    throw e
                }

                requestCount++
                if (round.toolCalls.isEmpty()) {
                    // 最终回答：本轮请求已成功，且此前有过工具调用 → 确认连接支持原生 tools
                    if (usedTools && toolsMode) {
                        withContext(Dispatchers.IO) {
                            settings.saveToolCapability(capabilityKey, AiToolCapability.Supported)
                        }
                        capability = AiToolCapability.Supported
                    }
                    return StreamedTurn(round.text, usedTools, truncated = round.isTruncated())
                }

                usedTools = true
                // 总开关关闭 / 能力缓存 Unsupported 时只是请求不带 tools；网关仍可能回
                // tool_calls（缓存回包、忽略 tools 的代理）。不执行、不回填配对，按纯文本
                // 处理——总开关必须构成安全边界。
                if (!toolsMode) {
                    round.toolCalls.forEach { call ->
                        callTraces += AiToolTrace(call.name, false, "tools_disabled", 0, 0L)
                    }
                    return StreamedTurn(round.text, usedTools = false)
                }
                if (toolsMode) {
                    withContext(Dispatchers.IO) {
                        settings.saveToolCapability(capabilityKey, AiToolCapability.Supported)
                    }
                    capability = AiToolCapability.Supported
                }
                // 工具轮边界：先把本轮已收到的正文增量落进消息，再记录工具轮，
                // 否则 content（各轮文本顺序拼接）会缺 round.text 对应的增量
                flushStream(conversationId)
                val roundIndex = appendToolRound(conversationId, round.text, round.toolCalls)

                // 预算：轮数（含首次请求）或总调用数超限 → 保留正文，结果成对回填后结束
                if (requestCount >= MAX_TOOL_ROUNDS) {
                    capped = true
                    val results = round.toolCalls.map { call ->
                        callTraces += AiToolTrace(call.name, false, "limit_exceeded", 0, 0L)
                        AiToolExecutor.limitExceededResult(call, "已达到工具轮次上限")
                    }
                    completeToolRound(conversationId, roundIndex, results, AiToolRoundStatus.Failed)
                    markToolLoopCapped(conversationId)
                    maybeCheckpoint(force = true)
                    return StreamedTurn(round.text, usedTools = true, truncated = round.isTruncated())
                }
                if (totalCalls + round.toolCalls.size > MAX_TOTAL_CALLS) {
                    capped = true
                    val results = round.toolCalls.map { call ->
                        callTraces += AiToolTrace(call.name, false, "limit_exceeded", 0, 0L)
                        AiToolExecutor.limitExceededResult(call, "已达到工具调用总次数上限")
                    }
                    completeToolRound(conversationId, roundIndex, results, AiToolRoundStatus.Failed)
                    markToolLoopCapped(conversationId)
                    maybeCheckpoint(force = true)
                    return StreamedTurn(round.text, usedTools = true, truncated = round.isTruncated())
                }
                totalCalls += round.toolCalls.size

                val results = executeToolCalls(
                    conversationId = conversationId,
                    roundIndex = roundIndex,
                    calls = round.toolCalls,
                    traces = callTraces,
                    carriedChars = turnResultChars,
                    // 工具结果预算按模型窗口缩放（0 = 未知，保持既有字符级上限）
                    contextWindowTokens = connection.modelConfig(connection.model).contextWindowTokens,
                )
                turnResultChars += results.sumOf { it.contentJson.length }
                val status = if (results.any { it.isError }) {
                    AiToolRoundStatus.Failed
                } else {
                    AiToolRoundStatus.Completed
                }
                completeToolRound(conversationId, roundIndex, results, status)
                maybeCheckpoint(force = true)

                turns = turns +
                    AiChatTurn(role = "assistant", content = round.text, toolCalls = round.toolCalls) +
                    AiChatTurn(role = "tool", toolResults = results)
            }
        } catch (e: CancellationException) {
            failure = "cancelled"
            throw e
        } catch (e: AiException) {
            failure = e.error.name
            throw e
        } finally {
            // 流结束（成功/取消/失败）先把缓冲尾部写回消息，再由 finalize/markInterrupted
            // 读取完整正文；随后移除 accumulator，避免迟到 flush 污染最终消息
            flushStream(conversationId)
            streamAccumulators.remove(conversationId)
            // release 构建不分配诊断对象（enabled 恒 false），只留一行判断
            if (AiDebugTrace.enabled) {
                AiDebugTrace.record(
                    AiTurnTrace(
                        atMillis = startedAt,
                        promptChars = promptChars,
                        promptTokens = promptTokens,
                        turnCount = turnCount,
                        toolsAttached = toolsAttached,
                        firstDeltaMillis = firstDeltaAt,
                        requestCount = requestCount,
                        calls = callTraces.toList(),
                        capped = capped,
                        error = failure,
                    ),
                )
            }
        }
    }

    /**
     * 顺序执行一轮的全部调用（结果顺序与 calls 对齐）：
     * - 单轮超过 [MAX_TOOL_CALLS_PER_ROUND] 的调用不执行，返回 `limit_exceeded`；
     * - 单轮结果总量超过 [AiToolExecutor.MAX_ROUND_RESULT_CHARS]、或整轮累计超过
     *   [MAX_TURN_RESULT_CHARS] 的后续结果同样降级为错误；
     * - 取消时把已执行结果先写回，未执行的调用补 `cancelled`，round 标 Cancelled 后原样抛出；
     * - [traces] 收集每次调用的耗时/错误码，只进 debug 诊断（P3），不参与业务判断。
     *
     * @param carriedChars 本用户轮次此前各轮已返回的工具结果字符数
     */
    private suspend fun executeToolCalls(
        conversationId: String,
        roundIndex: Int,
        calls: List<AiToolCall>,
        traces: MutableList<AiToolTrace>,
        carriedChars: Int,
        contextWindowTokens: Int = 0,
    ): List<AiToolResult> {
        val context = contextProvider().copy(
            today = clock.today(),
            nowMinute = clock.minuteOfDay(),
            writes = toolWriteGateway(conversationId),
            modelContextWindowTokens = contextWindowTokens,
        )
        val results = mutableListOf<AiToolResult>()
        var totalChars = carriedChars
        try {
            for ((index, call) in calls.withIndex()) {
                currentCoroutineContext().ensureActive()
                if (index >= MAX_TOOL_CALLS_PER_ROUND) {
                    traces += AiToolTrace(call.name, false, "limit_exceeded", 0, 0L)
                    results += AiToolExecutor.limitExceededResult(
                        call,
                        "单轮最多执行 $MAX_TOOL_CALLS_PER_ROUND 个调用",
                    )
                    continue
                }
                val callStartedAt = nowMillis()
                val result = AiToolExecutor.executeSafely(call, context)
                val roundChars = totalChars - carriedChars
                val bounded = when {
                    totalChars + result.contentJson.length > MAX_TURN_RESULT_CHARS ->
                        AiToolExecutor.limitExceededResult(call, "本轮对话工具结果总量超过上限")
                    roundChars + result.contentJson.length > AiToolExecutor.MAX_ROUND_RESULT_CHARS ->
                        AiToolExecutor.limitExceededResult(call, "单轮工具结果总量超过上限")
                    else -> result
                }
                totalChars += bounded.contentJson.length
                traces += AiToolTrace(
                    name = call.name,
                    ok = !bounded.isError,
                    errorCode = bounded.errorCodeOrNull(),
                    resultChars = bounded.contentJson.length,
                    elapsedMillis = nowMillis() - callStartedAt,
                )
                results += bounded
            }
        } catch (e: CancellationException) {
            for (call in calls.drop(results.size)) {
                traces += AiToolTrace(call.name, false, "cancelled", 0, 0L)
            }
            // 已按顺序执行的结果原样保留；未处理到的调用补 cancelled（保持与 calls 对齐）
            val cancelled = calls.drop(results.size).map { AiToolExecutor.cancelledResult(it) }
            withContext(NonCancellable) {
                completeToolRound(
                    conversationId,
                    roundIndex,
                    results + cancelled,
                    AiToolRoundStatus.Cancelled,
                )
                persist()
            }
            throw e
        }
        return results
    }

    /** 失败结果里的 `error.code`（诊断用；解析失败按 internal_error 计） */
    private fun AiToolResult.errorCodeOrNull(): String? {
        if (!isError) return null
        return runCatching {
            val obj = AiJson.storage.parseToJsonElement(contentJson) as? JsonObject
            val error = obj?.get("error") as? JsonObject
            (error?.get("code") as? JsonPrimitive)?.content
        }.getOrNull() ?: "internal_error"
    }

    /** 追加一轮工具执行记录（状态 Running），返回它在消息 toolRounds 里的下标 */
    private fun appendToolRound(
        conversationId: String,
        text: String,
        calls: List<AiToolCall>,
    ): Int {
        var index = 0
        updateLastMessage(conversationId) { message ->
            index = message.toolRounds.size
            message.copy(
                toolRounds = message.toolRounds +
                    AiToolRound(text = text, calls = calls, status = AiToolRoundStatus.Running),
            )
        }
        return index
    }

    /** 回填一轮结果与最终状态（Running → Completed/Failed/Cancelled） */
    private fun completeToolRound(
        conversationId: String,
        roundIndex: Int,
        results: List<AiToolResult>,
        status: AiToolRoundStatus,
    ) {
        updateLastMessage(conversationId) { message ->
            if (roundIndex !in message.toolRounds.indices) {
                message
            } else {
                message.copy(
                    toolRounds = message.toolRounds.mapIndexed { index, round ->
                        if (index == roundIndex) round.copy(results = results, status = status) else round
                    },
                )
            }
        }
    }

    private fun markToolLoopCapped(conversationId: String) {
        updateLastMessage(conversationId) { it.copy(toolLoopCapped = true) }
    }

    /**
     * 写工具的执行通道（P2）：按当前 assistant 消息绑定，动作校验/落库/确认卡生成全部
     * 复用 JSON 信封路径，结果只**追加**到消息的对应字段（todoIds / todoCompletions /
     * todoLifecycles / todoChanges）——工具卡显示过程、业务卡片显示结果，两者看到同一
     * 份记录（设计稿 §7.1/§9.2）。
     *
     * 追加而非覆盖：一轮里可以有多个写调用、多轮之间也可以继续写，先前的撤销入口与
     * 待确认项不能被后一次调用抹掉。
     */
    private fun toolWriteGateway(conversationId: String): AiToolWriteGateway =
        object : AiToolWriteGateway {

            override suspend fun createTodos(drafts: List<AiTodoDraft>, dropped: Int): JsonObject {
                val outcome = createTodos(AiTodoDraftPayload(todos = drafts))
                updateLastMessage(conversationId) { message ->
                    message.copy(
                        todoIds = message.todoIds + outcome.ids,
                        todoSaveFailed = message.todoSaveFailed || outcome.failed,
                    )
                }
                val totalDropped = dropped + outcome.dropped
                if (outcome.created.isEmpty()) {
                    return toolFailure(
                        code = if (outcome.failed) "internal_error" else "invalid_arguments",
                        message = if (totalDropped > 0) {
                            "没有创建任何待办：$totalDropped 条参数无法解析或名称为空"
                        } else {
                            "没有创建任何待办：名称为空或落库失败"
                        },
                    )
                }
                return toolSuccess(
                    buildJsonObject {
                        put("count", outcome.created.size)
                        putJsonArray("created") {
                            outcome.created.forEach { item ->
                                add(
                                    buildJsonObject {
                                        put("id", item.id)
                                        put("name", item.name)
                                    },
                                )
                            }
                        }
                        if (totalDropped > 0) put("dropped", totalDropped)
                        put(
                            "message",
                            if (totalDropped > 0) {
                                "已创建 ${outcome.created.size} 条，另有 $totalDropped 条未能解析或未生效"
                            } else {
                                "已创建，可在消息下方撤销"
                            },
                        )
                    },
                )
            }

            override suspend fun updateTodos(
                drafts: List<AiTodoUpdateDraft>,
                dropped: Int,
            ): JsonObject =
                recordPendingChanges(conversationId, AiTodoDraftPayload(updates = drafts), dropped)

            override suspend fun deleteTodos(
                drafts: List<AiTodoDeleteDraft>,
                dropped: Int,
            ): JsonObject =
                recordPendingChanges(conversationId, AiTodoDraftPayload(deletes = drafts), dropped)

            override suspend fun completeTodos(
                completes: List<AiTodoCompletionDraft>,
                reopens: List<AiTodoCompletionDraft>,
                dropped: Int,
            ): JsonObject {
                val results = applyCompletions(
                    AiTodoDraftPayload(completes = completes, reopens = reopens),
                )
                updateLastMessage(conversationId) { message ->
                    message.copy(todoCompletions = message.todoCompletions + results)
                }
                return completionEnvelope(results, dropped)
            }

            override suspend fun archiveTodos(
                archives: List<AiTodoLifecycleDraft>,
                unarchives: List<AiTodoLifecycleDraft>,
                restores: List<AiTodoLifecycleDraft>,
                dropped: Int,
            ): JsonObject {
                val results = applyLifecycleActions(
                    AiTodoDraftPayload(
                        archives = archives,
                        unarchives = unarchives,
                        restores = restores,
                    ),
                )
                updateLastMessage(conversationId) { message ->
                    message.copy(todoLifecycles = message.todoLifecycles + results)
                }
                return lifecycleEnvelope(results, dropped)
            }

            override suspend fun createGroups(names: List<String>, dropped: Int): JsonObject =
                createOrganizers(
                    names,
                    kindLabel = "分组",
                    dropped = dropped,
                    ensure = organizerWriter::ensureGroup,
                )

            override suspend fun createTags(names: List<String>, dropped: Int): JsonObject =
                createOrganizers(
                    names,
                    kindLabel = "标签",
                    dropped = dropped,
                    ensure = organizerWriter::ensureTag,
                )
        }

    /**
     * 新建分组/标签的公共执行：逐个确保存在，按 [AiOrganizerWriteOutcome] 汇总。
     *
     * 同名已存在不算失败（模型重试/重复调用是常态）；全部写入失败才返回失败信封，
     * 避免模型声称「已经建好了」。成功结果同时给出 created/existing 两个数组，
     * 模型据此决定后续 create_todos 的 group/tags 是否可引用。
     */
    private suspend fun createOrganizers(
        names: List<String>,
        kindLabel: String,
        dropped: Int,
        ensure: suspend (String) -> AiOrganizerWriteOutcome,
    ): JsonObject {
        val created = mutableListOf<String>()
        val existing = mutableListOf<String>()
        val failed = mutableListOf<String>()
        for (name in names) {
            when (ensure(name)) {
                AiOrganizerWriteOutcome.Created -> created += name
                AiOrganizerWriteOutcome.Existing -> existing += name
                AiOrganizerWriteOutcome.Failed -> failed += name
            }
        }
        if (created.isEmpty() && existing.isEmpty()) {
            return toolFailure(
                "internal_error",
                if (dropped > 0) {
                    "没有新建任何${kindLabel}：写入失败，另有 $dropped 条参数无法解析"
                } else {
                    "没有新建任何${kindLabel}：写入失败"
                },
            )
        }
        return toolSuccess(
            buildJsonObject {
                put("count", created.size)
                putJsonArray("created") { created.forEach { add(it) } }
                putJsonArray("existing") { existing.forEach { add(it) } }
                if (failed.isNotEmpty()) {
                    putJsonArray("failed") { failed.forEach { add(it) } }
                }
                if (dropped > 0) put("dropped", dropped)
                put(
                    "message",
                    buildString {
                        when {
                            created.isEmpty() -> append("这些${kindLabel}已存在，无需重复创建")
                            existing.isEmpty() -> append("已新建 ${created.size} 个${kindLabel}")
                            else -> append("已新建 ${created.size} 个${kindLabel}，${existing.size} 个已存在")
                        }
                        if (failed.isNotEmpty()) append("；${failed.size} 个写入失败")
                        if (dropped > 0) append("；$dropped 条参数无法解析，未执行")
                    },
                )
            },
        )
    }

    /**
     * 修改/删除：只校验并生成待确认变更，返回 `pending_user_confirmation`。
     * 一条都生成不出来时返回失败结果（而不是空成功），避免模型声称已经改好。
     */
    private fun recordPendingChanges(
        conversationId: String,
        payload: AiTodoDraftPayload,
        dropped: Int,
    ): JsonObject {
        val (changes, invalid) = buildTodoChanges(payload)
        val totalDropped = dropped + invalid
        updateLastMessage(conversationId) { message ->
            message.copy(
                todoChanges = message.todoChanges + changes,
                todoChangeDropped = message.todoChangeDropped || totalDropped > 0,
            )
        }
        if (changes.isEmpty()) {
            return if (dropped > 0) {
                toolFailure(
                    code = "invalid_arguments",
                    message = "没有生成任何待确认变更：$dropped 条参数无法解析，未执行",
                )
            } else {
                toolFailure(
                    code = "not_found",
                    message = "没有生成任何待确认变更：目标待办不存在、状态不符或补丁非法",
                )
            }
        }
        return pendingConfirmationResult(changes, totalDropped)
    }

    private fun completionEnvelope(results: List<AiTodoCompletion>, dropped: Int): JsonObject {
        val applied = results.filter { it.status == AiTodoCompletionStatus.Applied }
        val failed = results.filter { it.status != AiTodoCompletionStatus.Applied }
        if (applied.isEmpty() && failed.isNotEmpty()) {
            val first = failed.first()
            return toolFailure(
                code = writeFailureCode(first.failure),
                message = "没有完成任何待办：" + first.todoName.ifBlank { first.todoId } + " 执行失败",
            )
        }
        return toolSuccess(
            buildJsonObject {
                put("count", applied.size)
                putJsonArray("applied") {
                    applied.forEach { item ->
                        add(
                            buildJsonObject {
                                put("id", item.todoId)
                                put("name", item.todoName)
                                put("completed", item.completed)
                                item.date?.let { put("date", it.toString()) }
                                put("changed", item.changed)
                            },
                        )
                    }
                }
                putJsonArray("failed") {
                    failed.forEach { item ->
                        add(
                            buildJsonObject {
                                put("id", item.todoId)
                                put("code", writeFailureCode(item.failure))
                            },
                        )
                    }
                }
                if (dropped > 0) put("dropped", dropped)
                put(
                    "message",
                    if (dropped > 0) {
                        "已生效，可在消息下方撤销；另有 $dropped 条参数无法解析，未执行"
                    } else {
                        "已生效，可在消息下方撤销"
                    },
                )
            },
        )
    }

    private fun lifecycleEnvelope(results: List<AiTodoLifecycle>, dropped: Int): JsonObject {
        val applied = results.filter { it.status == AiTodoLifecycleStatus.Applied }
        val failed = results.filter { it.status != AiTodoLifecycleStatus.Applied }
        if (applied.isEmpty() && failed.isNotEmpty()) {
            val first = failed.first()
            return toolFailure(
                code = writeFailureCode(first.failure),
                message = "没有任何待办发生变更：" + first.todoName.ifBlank { first.todoId } + " 执行失败",
            )
        }
        return toolSuccess(
            buildJsonObject {
                put("count", applied.size)
                putJsonArray("applied") {
                    applied.forEach { item ->
                        add(
                            buildJsonObject {
                                put("id", item.todoId)
                                put("name", item.todoName)
                                put("action", item.action.code())
                                put("changed", item.changed)
                            },
                        )
                    }
                }
                putJsonArray("failed") {
                    failed.forEach { item ->
                        add(
                            buildJsonObject {
                                put("id", item.todoId)
                                put("code", writeFailureCode(item.failure))
                            },
                        )
                    }
                }
                if (dropped > 0) put("dropped", dropped)
                put(
                    "message",
                    if (dropped > 0) {
                        "已生效，可在消息下方撤销；另有 $dropped 条参数无法解析，未执行"
                    } else {
                        "已生效，可在消息下方撤销"
                    },
                )
            },
        )
    }

    /** 写失败原因 → 工具结果错误码（设计稿 §4.5） */
    private fun writeFailureCode(failure: AiTodoChangeFailure): String = when (failure) {
        AiTodoChangeFailure.NotFound -> "not_found"
        AiTodoChangeFailure.InvalidDate, AiTodoChangeFailure.InvalidPatch -> "invalid_arguments"
        AiTodoChangeFailure.WrongState -> "wrong_state"
        AiTodoChangeFailure.SaveFailed, AiTodoChangeFailure.None -> "internal_error"
    }

    private fun AiTodoLifecycleAction.code(): String = when (this) {
        AiTodoLifecycleAction.Archive -> "archive"
        AiTodoLifecycleAction.Unarchive -> "unarchive"
        AiTodoLifecycleAction.Restore -> "restore"
    }

    /**
     * AI 识别导入：把 [imageName]（[imageStore] 里的临时图片）交给当前配置的模型，
     * 按 [AiScheduleImportPrompt] 的契约解析成可导入课表。
     *
     * 独立于对话：不读写 [messages] / [conversations]、不解析待办、不落盘；取消原样抛出
     * [CancellationException]（调用方取消协程即中断请求）。通道失败 / 无 JSON / 空课表 /
     * 校验失败分别用 [AiScheduleRecognition] 的分支表达，UI 据此显示错误条。
     *
     * 图片必须先经 [imageStore] 的 `import` 落盘（UI 层做），这里只按文件名编码。
     */
    suspend fun recognizeSchedule(imageName: String): AiScheduleRecognition {
        val (connection, apiKey) = loadCredentials()
        _configured.value = connection.isReady(apiKey)
        if (!connection.isReady(apiKey)) {
            return AiScheduleRecognition.NotConfigured
        }
        // 无 Key 服务商（本地 Ollama）按空串进入请求层：编解码器不发认证头
        val key = apiKey.orEmpty()

        val image = withContext(Dispatchers.IO) { imageStore.encode(imageName) }
            ?: return AiScheduleRecognition.ImageUnavailable

        val result = try {
            client.streamChatWithTools(
                connection = connection,
                apiKey = key,
                turns = listOf(
                    AiChatTurn(role = "system", content = AiScheduleImportPrompt.SYSTEM),
                    AiChatTurn(
                        role = "user",
                        content = AiScheduleImportPrompt.USER,
                        images = listOf(image),
                    ),
                ),
                tools = emptyList(),
                // 识别是确定性任务：greedy 采样，避免模型在多种排版假设间反复权衡
                temperature = 0.0,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            return AiScheduleRecognition.AiFailed(e.error)
        }
        // 输出被截断时 JSON 不完整，不能落到「没有可识别课表」的误导文案
        if (result.isTruncated()) return AiScheduleRecognition.Truncated

        return parseRecognition(result.text)
    }

    /**
     * AI 识别教务网页：把 WebView 提取的页面文本交给当前配置的模型，按
     * [AiScheduleWebImportPrompt] 的契约解析成可导入课表。
     *
     * 与 [recognizeSchedule] 同一套「一次性识别、不读写对话、不落盘」语义：教务页的登录态
     * 由 WebView 持有，模型侧只拿到已经提取好的文本；纯文本模型即可，不要求视觉能力。
     * 取消原样抛出 [CancellationException]；通道失败 / 无 JSON / 空课表 / 校验失败分别用
     * [AiScheduleRecognition] 的分支表达。
     */
    suspend fun recognizeScheduleFromWeb(pageContent: String): AiScheduleRecognition {
        val (connection, apiKey) = loadCredentials()
        _configured.value = connection.isReady(apiKey)
        if (!connection.isReady(apiKey)) {
            return AiScheduleRecognition.NotConfigured
        }
        // 无 Key 服务商（本地 Ollama）按空串进入请求层：编解码器不发认证头
        val key = apiKey.orEmpty()

        val result = try {
            client.streamChatWithTools(
                connection = connection,
                apiKey = key,
                turns = listOf(
                    AiChatTurn(role = "system", content = AiScheduleWebImportPrompt.SYSTEM),
                    AiChatTurn(
                        role = "user",
                        content = AiScheduleWebImportPrompt.userMessage(clock.today(), pageContent),
                    ),
                ),
                tools = emptyList(),
                // 识别是确定性任务：greedy 采样，避免模型在多种排版假设间反复权衡
                temperature = 0.0,
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: AiException) {
            return AiScheduleRecognition.AiFailed(e.error)
        }
        if (result.isTruncated()) return AiScheduleRecognition.Truncated

        return parseRecognition(result.text)
    }

    /** 识别回复的统一解析：截图与网页两条入口共用同一套代码块提取与导入校验 */
    private fun parseRecognition(reply: String): AiScheduleRecognition =
        when (val parsed = AiScheduleImportCodec.parse(reply)) {
            null -> AiScheduleRecognition.NoJson
            is ReadResult.Ok -> if (parsed.value.courses.isEmpty()) {
                AiScheduleRecognition.NoCourses
            } else {
                AiScheduleRecognition.Ok(
                    schedule = parsed.value,
                    notes = AiScheduleImportCodec.extractNotes(reply),
                )
            }
            is ReadResult.Err -> AiScheduleRecognition.Invalid(parsed.error)
        }

    /**
     * 清空对话历史（设置页「清空对话历史」）：删除全部对话（多对话模型下回到无对话
     * 状态，活跃指针置空）；落盘失败不回滚内存（历史可弃）。
     * 走 [persist] 而非直接 store.save：所有落盘在 [persistMutex] 上串行——在途
     * checkpoint 的旧快照不会晚于清空落盘，把刚清空的旧历史写回磁盘。
     */
    suspend fun clearHistory() {
        mutex.withLock {
            val staleImages = _conversations.value
                .flatMap { conversation -> conversation.messages.flatMap { it.images } }
            _conversations.value = emptyList()
            _activeConversationId.value = null
            _messages.value = emptyList()
            streamAccumulators.values.forEach { it.discard() }
            streamAccumulators.clear()
            clearLastError()
            // 用户已两次确认：落盘不能被浮层关闭取消，否则重启后旧历史回归
            withContext(NonCancellable) { persist() }
            withContext(Dispatchers.IO) {
                staleImages.forEach { imageStore.delete(it) }
            }
        }
    }

    // ---------- 对话管理（「所有对话」浮层经此读写） ----------

    /**
     * 新建空对话并置为活跃（「所有对话」浮层的「新建」）：不命名，发首条消息时自动
     * 命名。返回新对话 id；活跃对话已是空对话时直接复用（连点「新建」不堆积空对话）。
     *
     * 刻意不取 [mutex]：与在途发送互斥会让「新建」卡到流式结束。安全性由定向写入
     * 保证——在途流按发起时绑定的对话 id 落消息（见 [updateConversation]），新建只是
     * 追加一个成员并移动活跃指针，互不干扰。
     */
    suspend fun createConversation(): String {
        activeConversation()?.takeIf { it.messages.isEmpty() }?.let { return it.id }
        val conversation = AiConversation(
            id = java.util.UUID.randomUUID().toString(),
            createdAtMillis = nowMillis(),
            updatedAtMillis = nowMillis(),
        )
        val previousId = _activeConversationId.value
        _conversations.update { it + conversation }
        _activeConversationId.value = conversation.id
        _messages.value = emptyList()
        // 旧对话同样已离屏，顺手裁到内存上限（调用方处于 Haze 退让窗口内）
        previousId?.takeIf { it != conversation.id }?.let(::trimConversationMessages)
        mirrorLastError()
        persist()
        return conversation.id
    }

    /**
     * 切换活跃对话（「所有对话」浮层点卡片）：镜像切换 [messages]，错误条随归属
     * 对话显隐（[mirrorLastError]）。id 不存在或已是活跃对话时静默返回。并发安全与
     * [createConversation] 同理——不取 [mutex]，在途流按绑定 id 落库，切换只影响
     * 镜像与活跃指针。
     */
    suspend fun switchConversation(id: String) {
        if (id == _activeConversationId.value) return
        val target = _conversations.value.firstOrNull { it.id == id } ?: return
        val previousId = _activeConversationId.value
        _activeConversationId.value = target.id
        _messages.value = target.messages
        // 切走的对话已不在屏幕上、也不是采样源：顺手把它的内存消息裁到上限。
        // 调用方（浮层）在 Haze 退让窗口内执行本方法，结构重写不会撞上采样源
        previousId?.takeIf { it != target.id }?.let(::trimConversationMessages)
        mirrorLastError()
        persist()
    }

    /**
     * 把指定对话的内存消息裁到 [MAX_IN_MEMORY_MESSAGES]；活跃对话同步镜像。
     * 只在目标已离屏（切走 / 新建后）时调用：消息列在场期间它是 Haze 采样源，
     * 顶部裁剪属结构重写（见 [MAX_IN_MEMORY_MESSAGES] 的 KDoc）。
     */
    private fun trimConversationMessages(id: String) {
        val target = _conversations.value.firstOrNull { it.id == id } ?: return
        if (target.messages.size <= MAX_IN_MEMORY_MESSAGES) return
        _conversations.update { list ->
            list.map { conversation ->
                if (conversation.id == id) {
                    conversation.copy(
                        messages = conversation.messages.takeLast(MAX_IN_MEMORY_MESSAGES),
                    )
                } else {
                    conversation
                }
            }
        }
        if (id == _activeConversationId.value) {
            _messages.value = activeConversation()?.messages ?: emptyList()
        }
    }

    /**
     * 删除对话（「所有对话」浮层删除确认后）；id 不存在时静默返回。消息引用的图片
     * 副本一并删除（I/O 失败留下孤儿文件，bootstrap 装载时兜底清理）。
     * 在途发送绑定该对话时先 [cancelSending]（对话已删，半截回复不再有意义，流式
     * 增量随定向写入的目标消失而自然丢弃）；删除活跃对话时回落「最近更新」的剩余
     * 对话，删光后活跃置空——对话浮层走空态，入口按钮点击无反应，再次发言隐式新建。
     * 并发安全与 [createConversation] 同理。
     */
    suspend fun deleteConversation(id: String) {
        if (_conversations.value.none { it.id == id }) return
        if (activeSendConversationId.get() == id) cancelSending()
        streamAccumulators.remove(id)?.discard()
        val staleImages = _conversations.value
            .firstOrNull { it.id == id }
            ?.messages
            ?.flatMap { it.images }
            .orEmpty()
        _conversations.update { list -> list.filterNot { it.id == id } }
        if (_activeConversationId.value == id) {
            _activeConversationId.value = _conversations.value
                .maxByOrNull { it.updatedAtMillis }?.id
            _messages.value = activeConversation()?.messages ?: emptyList()
        }
        mirrorLastError()
        persist()
        // 图片副本的删除不回滚内存：I/O 失败留下孤儿文件，bootstrap 装载时兜底清理
        withContext(Dispatchers.IO) {
            staleImages.forEach { imageStore.delete(it) }
        }
    }

    /** 关闭错误条（UI 的「知道了」）：清空并落盘，退出/重启后不再出现；下次失败会重新发布 */
    fun dismissError() {
        clearLastError()
        scope.launch { persist() }
    }

    // ---------- 配置方案（AI 设置页与方案浮层经此读写，store 不直接出包） ----------

    /** 「自定义」槽位的连接与 Key 存在性（打开方案浮层时读取） */
    suspend fun loadCustomConfig(): Pair<AiConnection, Boolean> = withContext(Dispatchers.IO) {
        val connection = settings.loadCustomConnection()
        val hasKey = settings.loadCustomKey() != null
        _secureAvailable.value = settings.secureAvailable
        connection to hasKey
    }

    /** 指定方案是否已有可解密的 Key（解密失败与未配置同形返回 false） */
    suspend fun loadProfileKeyPresent(id: String): Boolean = withContext(Dispatchers.IO) {
        val present = settings.loadProfileKey(id) != null
        _secureAvailable.value = settings.secureAvailable
        present
    }

    /**
     * 读取指定方案（null = 「自定义」槽位）已保存的 API Key：供「拉取模型」在输入框
     * 留空时回落使用。未配置或解密失败返回 null，并同步 [secureAvailable]。
     * Key 只进请求头，不写日志、不改任何持久化状态。
     */
    suspend fun loadSavedKey(profileId: String?): String? = withContext(Dispatchers.IO) {
        val key = if (profileId != null) {
            settings.loadProfileKey(profileId)
        } else {
            settings.loadCustomKey()
        }
        _secureAvailable.value = settings.secureAvailable
        key
    }

    /**
     * 拉取服务商可用模型列表（含服务商附带的模型级配置，如 DeepSeek 的推理等级）：
     * 只读网络，不落库、不改活动配置。
     * Key 由调用方提供（配置方案浮层优先用输入框当前值，留空时读取已存 Key）。
     */
    suspend fun fetchModels(connection: AiConnection, apiKey: String): List<AiFetchedModel> =
        client.fetchModels(connection.withNormalizedModels(), apiKey)

    /**
     * 保存为新方案：只入库，**不激活**（当前生效配置不变，需在浮层「确认」后才切换）。
     * API Key 随方案一同保存：优先用 [apiKey]（本次输入），为空时按 [keySource] 沿用
     * 草稿来源条目已存的 Key。来源是「自定义」槽位时整份草稿搬到新方案：Key 迁移成功后
     * 清空槽位里的原 Key，模型名（当前模型 + 列表）也一并清空——旧单配置不再留半套。
     * 名称为空返回 null。
     */
    suspend fun createProfile(
        name: String,
        connection: AiConnection,
        apiKey: String?,
        keySource: AiProfileKeySource? = null,
    ): AiProfile? {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return null
        val profile = AiProfile(
            id = java.util.UUID.randomUUID().toString(),
            name = trimmed,
            // 返回值与落库口径一致：旧调用点只传单个 model 时也补出 models 列表
            connection = connection.withNormalizedModels(),
        )
        val saved = withContext(Dispatchers.IO) {
            val profileSaved = settings.saveProfile(profile, activate = false)
            // Key 落盘失败不回滚方案：方案仍在库中，补填 Key 即可，失败原因由 secureAvailable 呈现
            if (profileSaved) {
                val storedKey = when (keySource) {
                    null -> null
                    AiProfileKeySource.CustomSlot -> settings.loadCustomKey()
                    is AiProfileKeySource.SavedProfile -> settings.loadProfileKey(keySource.id)
                }
                val keyToSave = apiKey ?: storedKey
                val keySaved = keyToSave == null || settings.saveProfileKey(profile.id, keyToSave)
                if (keySource == AiProfileKeySource.CustomSlot) {
                    if (storedKey != null && keySaved) {
                        // 「自定义」槽位的 Key 已迁入新方案：置空旧槽位，避免两份 Key 各自漂移
                        settings.saveCustomKey(null)
                    }
                    // 模型名同样随草稿迁走：清空旧槽位，切回自定义不再看到已搬走的模型
                    settings.clearCustomModels()
                }
            }
            _secureAvailable.value = settings.secureAvailable
            profileSaved
        }
        if (saved) refreshConfigured()
        return profile.takeIf { saved }
    }

    /** 保存并激活已存方案：覆盖连接、按需覆盖 Key；Key 缺失按未配置返回 */
    suspend fun updateProfile(
        id: String,
        connection: AiConnection,
        apiKey: String?,
    ): AiConfigSaveOutcome {
        val target = withContext(Dispatchers.IO) {
            settings.loadProfiles().firstOrNull { it.id == id }
        } ?: return AiConfigSaveOutcome(configSaved = false, keySaved = false)
        val outcome = withContext(Dispatchers.IO) {
            val configSaved = settings.saveProfile(
                target.copy(connection = connection),
                activate = true,
            )
            val keySaved = if (apiKey != null) {
                settings.saveProfileKey(id, apiKey)
            } else {
                // 无 Key 服务商（本地 Ollama）不要求 Key，保存成功即视为已就绪
                settings.loadProfileKey(id) != null ||
                    !AiProviderPresets.requiresApiKey(connection.providerId)
            }
            _secureAvailable.value = settings.secureAvailable
            AiConfigSaveOutcome(configSaved = configSaved, keySaved = keySaved)
        }
        if (outcome.configSaved) refreshConfigured()
        return outcome
    }

    /** 保存并激活「自定义」槽位（活动指针置空）；Key 缺失按未配置返回 */
    suspend fun saveCustom(
        connection: AiConnection,
        apiKey: String?,
    ): AiConfigSaveOutcome {
        val outcome = withContext(Dispatchers.IO) {
            val configSaved = settings.saveCustomConnection(connection)
            val keySaved = if (apiKey != null) {
                settings.saveCustomKey(apiKey)
            } else {
                // 无 Key 服务商（本地 Ollama）不要求 Key，保存成功即视为已就绪
                settings.loadCustomKey() != null ||
                    !AiProviderPresets.requiresApiKey(connection.providerId)
            }
            _secureAvailable.value = settings.secureAvailable
            AiConfigSaveOutcome(configSaved = configSaved, keySaved = keySaved)
        }
        if (outcome.configSaved) refreshConfigured()
        return outcome
    }

    /** 只改方案名（即时落库，不影响活动配置） */
    suspend fun renameProfile(id: String, name: String): Boolean {
        val renamed = withContext(Dispatchers.IO) { settings.renameProfile(id, name) }
        if (renamed) refreshConfigured()
        return renamed
    }

    /** 删除方案及其 Key；删的是活动方案时活动配置回落「自定义」 */
    suspend fun deleteProfile(id: String): Boolean {
        val deleted = withContext(Dispatchers.IO) { settings.deleteProfile(id) }
        if (deleted) refreshConfigured()
        return deleted
    }

    /**
     * 对话浮层模型胶囊的切换入口：只改活动连接（活动方案 / 自定义槽位）的当前模型，
     * 不动 API Key 与活动指针；模型必须在该连接的 [AiConnection.modelOptions] 中。
     * 落盘成功后刷新 `activeConnection` / `profiles` / `configured`。只影响后续消息，
     * 在途流沿用发送时捕获的连接。
     */
    suspend fun switchModel(model: String): Boolean {
        val saved = withContext(Dispatchers.IO) { settings.setActiveModel(model) }
        if (saved) refreshConfigured()
        return saved
    }

    /**
     * 对话浮层思考强度胶囊的切换入口：只改活动连接**当前模型**的推理等级（必须在该模型的
     * [AiModelConfig.reasoningLevels] 中），不动模型、API Key 与活动指针。落盘成功后
     * 刷新 `activeConnection` / `profiles` / `configured`。只影响后续消息，在途流沿用
     * 发送时捕获的连接。
     */
    suspend fun setReasoningLevel(level: String): Boolean {
        val saved = withContext(Dispatchers.IO) { settings.setActiveReasoningLevel(level) }
        if (saved) refreshConfigured()
        return saved
    }

    // ---------- 待确认的修改/删除 ----------

    /**
     * UI「应用变更」入口：Job 归仓库自有 scope（收起浮层/旋转不中断），同一时刻只处理
     * 一批。待办写入在**应用时**基于最新状态重新套补丁——确认前用户可能在别处改过
     * 同一待办，未涉及字段不会被旧快照覆盖。
     */
    fun applyTodoChangesInBackground(messageId: String): Boolean {
        if (messageId.isBlank()) return false
        // 闸门占用返回 false：UI 给一次轻提示，不能静默忽略连点
        if (!applyChangesGate.compareAndSet(false, true)) return false
        _todoChangesApplyingMessageId.value = messageId
        scope.launch {
            try {
                applyTodoChanges(messageId)
            } catch (_: CancellationException) {
                // 仓库 scope 不主动取消；防御 apply 内部的可取消挂起点
            } catch (_: Exception) {
                // 意外异常不能让后台 Job 崩掉进程；已写入的条目保留状态，未写入的仍为 Pending
            } finally {
                _todoChangesApplyingMessageId.value = null
                applyChangesGate.set(false)
            }
        }
        return true
    }

    /** UI「忽略」入口：只把待确认标记为已忽略（不触碰待办库），并落盘 */
    fun dismissTodoChanges(messageId: String) {
        val located = findMessage(messageId) ?: return
        val (conversationId, message) = located
        if (message.todoChanges.none { it.status == AiTodoChangeStatus.Pending }) return
        updateMessageById(conversationId, messageId) { current ->
            current.copy(
                todoChanges = current.todoChanges.map { change ->
                    if (change.status == AiTodoChangeStatus.Pending) {
                        change.copy(status = AiTodoChangeStatus.Dismissed)
                    } else {
                        change
                    }
                },
            )
        }
        scope.launch {
            try {
                persist()
            } catch (_: Exception) {
                // 忽略是纯 UI 状态：落盘失败只影响下次装载，不打扰用户
            }
        }
    }

    /**
     * 应用一批待确认变更：修改先于删除执行；逐条记录 Applied/Failed 并落盘。
     *
     * - 修改：按 id 取**当前**待办 → 重新套补丁 → 校验 → [changeWriter] 写入；
     * - 删除：目标已不存在的记 NotFound，其余一次性批量软删除；
     * - 消息可能属于非活跃对话（用户中途切走），按消息 id 定位后定向写回。
     */
    private suspend fun applyTodoChanges(messageId: String) {
        val (conversationId, message) = findMessage(messageId) ?: return
        val pending = message.todoChanges.filter { it.status == AiTodoChangeStatus.Pending }
        if (pending.isEmpty()) return

        val context = contextProvider()
        // 工作快照：同一待办可能有多条修改，逐条写入后把新值回填，后一条基于前一条的结果
        // 继续套补丁（否则第二条会拿旧快照覆盖第一条的字段）
        val workingTodos = context.todos.associateBy { it.id }.toMutableMap()
        val results = pending.toMutableList()

        // 修改先行：同一目标同时出现在 updates 与 deletes 时，后续删除仍按最新状态执行
        for (index in pending.indices) {
            val change = pending[index]
            if (change.kind == AiTodoChangeKind.Update) {
                results[index] = applyUpdate(change, workingTodos, context)
            }
        }

        // 删除：目标不存在的不送去批量删除（避免把「目标已消失」记成删除成功）
        val deleteIndices = pending.indices.filter {
            pending[it].kind == AiTodoChangeKind.Delete
        }
        val existingDeleteIndices = deleteIndices.filter {
            workingTodos.containsKey(pending[it].todoId)
        }
        for (index in deleteIndices - existingDeleteIndices.toSet()) {
            results[index] = pending[index].copy(
                status = AiTodoChangeStatus.Failed,
                failure = AiTodoChangeFailure.NotFound,
            )
        }
        val deleteIds = existingDeleteIndices.map { pending[it].todoId }.distinct()
        if (deleteIds.isNotEmpty()) {
            val ok = try {
                changeWriter.deleteAll(deleteIds)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
            for (index in existingDeleteIndices) {
                results[index] = pending[index].copy(
                    status = if (ok) AiTodoChangeStatus.Applied else AiTodoChangeStatus.Failed,
                    failure = if (ok) AiTodoChangeFailure.None else AiTodoChangeFailure.SaveFailed,
                )
            }
        }

        // 按稳定 id 合并回**当前**列表：应用期间的挂起点内模型可能又追加了新的
        // Pending，旧快照整体回写会把它们抹掉（工具结果却告诉模型「已生成确认卡」）
        val appliedByKey = pending.indices.associate { pending[it].stableKey() to results[it] }
        updateMessageById(conversationId, messageId) { current ->
            current.copy(todoChanges = mergeTodoChangeResults(current.todoChanges, appliedByKey))
        }
        persist()
    }

    /** 单条修改：目标/补丁/校验任一不成立都标记失败，不写库；无实际变化视为已应用 */
    private suspend fun applyUpdate(
        change: AiTodoChange,
        todosById: MutableMap<String, Todo>,
        context: AiChatContext,
    ): AiTodoChange {
        val current = todosById[change.todoId]
            ?: return change.copy(status = AiTodoChangeStatus.Failed, failure = AiTodoChangeFailure.NotFound)
        val patch = change.patch
            ?: return change.copy(status = AiTodoChangeStatus.Failed, failure = AiTodoChangeFailure.InvalidPatch)
        val mapping = AiTodoPatchMapper.apply(current, patch, context.groups, context.tags)
        val next = mapping.todo
            ?: return change.copy(status = AiTodoChangeStatus.Failed, failure = AiTodoChangeFailure.InvalidPatch)
        if (!mapping.changed) return change.copy(status = AiTodoChangeStatus.Applied)
        val errors = TodoValidator.validate(next)
        if (errors.isNotEmpty()) {
            return change.copy(status = AiTodoChangeStatus.Failed, failure = AiTodoChangeFailure.InvalidPatch)
        }
        val ok = try {
            changeWriter.update(next)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        return if (ok) {
            // 写成功才回填：同一待办的下一条修改基于最新值继续
            todosById[change.todoId] = next
            change.copy(status = AiTodoChangeStatus.Applied)
        } else {
            change.copy(status = AiTodoChangeStatus.Failed, failure = AiTodoChangeFailure.SaveFailed)
        }
    }

    /** 按消息 id 在所有对话中定位（用户可能已切走）；返回对话 id + 当前消息快照 */
    private fun findMessage(messageId: String): Pair<String, AiChatMessage>? {
        if (messageId.isBlank()) return null
        for (conversation in _conversations.value) {
            val message = conversation.messages.firstOrNull { it.id == messageId }
            if (message != null) return conversation.id to message
        }
        return null
    }

    // ---------- 定向写入（多对话内核：一切消息变更按对话 id 落位） ----------

    /** 当前活跃对话（同步读取，配合 [_activeConversationId] 使用） */
    private fun activeConversation(): AiConversation? =
        _conversations.value.firstOrNull { it.id == _activeConversationId.value }

    /** 指定对话当前的消息快照（send/retry 的历史窗口读取用） */
    private fun boundMessages(conversationId: String): List<AiChatMessage> =
        _conversations.value.firstOrNull { it.id == conversationId }?.messages ?: emptyList()

    /**
     * 定向更新一场对话并同步 [messages] 镜像：目标是活跃对话时镜像随之刷新（发送中
     * 按合并批次可见），非活跃目标（后台在途流）只落库、不打扰当前显示；目标已被删除时
     * 整体静默跳过——「边发边删」的流式增量与收尾标记自然消失。
     *
     * 并发：`MutableStateFlow.update` 的 CAS 循环保证跨线程互不覆盖（流式回调线程与
     * 锁内协程都会走到这里，故管理操作不需要与 [mutex] 互斥）。
     */
    private fun updateConversation(id: String, update: (AiConversation) -> AiConversation) {
        _conversations.update { list -> list.map { if (it.id == id) update(it) else it } }
        if (id == _activeConversationId.value) {
            _messages.value = activeConversation()?.messages ?: emptyList()
        }
    }

    /** 向指定对话追加消息并刷新 [AiConversation.updatedAtMillis]（最近排序 / 回落依据） */
    private fun appendMessages(
        conversationId: String,
        transform: (List<AiChatMessage>) -> List<AiChatMessage>,
    ) {
        updateConversation(conversationId) { conversation ->
            val next = transform(conversation.messages)
            // 只裁非活跃对话：它的消息不在屏幕上、也不是 Haze 采样源，裁剪安全。
            // 活跃对话在切走 / 新建时才裁（调用方处于 Haze 退让窗口内）；
            // 在场期间从采样源顶部抽条属结构重写（见 MAX_IN_MEMORY_MESSAGES 的 KDoc）
            val background = conversationId != _activeConversationId.value
            conversation.copy(
                messages = if (background && next.size > MAX_IN_MEMORY_MESSAGES) {
                    next.takeLast(MAX_IN_MEMORY_MESSAGES)
                } else {
                    next
                },
                updatedAtMillis = nowMillis(),
            )
        }
    }

    /** 替换指定对话的尾部 assistant 消息（流式增量 / finalize / interrupted 共用） */
    private fun updateLastMessage(conversationId: String, transform: (AiChatMessage) -> AiChatMessage) {
        updateConversation(conversationId) { conversation ->
            val list = conversation.messages
            val last = list.lastOrNull() ?: return@updateConversation conversation
            if (last.role != AiChatRole.Assistant) return@updateConversation conversation
            conversation.copy(
                messages = list.toMutableList().also { it[it.lastIndex] = transform(last) },
                updatedAtMillis = nowMillis(),
            )
        }
    }

    /**
     * 按消息 id 定向替换一条消息（确认卡状态回写用）：消息所在的对话可能已不是活跃
     * 对话，定向写保证不打扰当前显示。刻意**不刷新** [AiConversation.updatedAtMillis]
     * ——确认/忽略是一次历史消息上的操作，不该把旧对话顶到「最近」最前面。
     */
    private fun updateMessageById(
        conversationId: String,
        messageId: String,
        transform: (AiChatMessage) -> AiChatMessage,
    ) {
        updateConversation(conversationId) { conversation ->
            val index = conversation.messages.indexOfFirst { it.id == messageId }
            if (index < 0) return@updateConversation conversation
            conversation.copy(
                messages = conversation.messages.toMutableList().also {
                    it[index] = transform(it[index])
                },
            )
        }
    }

    /**
     * 锁内：确保存在活跃对话，返回其 id。无活跃对话（删光后首次发言）时隐式新建；
     * 未命名对话借本轮首条用户消息自动命名（迁移进来的历史对话已在 bootstrap 命名）。
     */
    private fun ensureConversationLocked(firstUserText: String): String {
        val existing = activeConversation()
        if (existing != null) {
            if (existing.title.isBlank()) {
                deriveTitle(firstUserText)?.let { title ->
                    updateConversation(existing.id) { it.copy(title = title) }
                }
            }
            return existing.id
        }
        val conversation = AiConversation(
            id = java.util.UUID.randomUUID().toString(),
            title = deriveTitle(firstUserText).orEmpty(),
            createdAtMillis = nowMillis(),
            updatedAtMillis = nowMillis(),
        )
        _conversations.update { it + conversation }
        _activeConversationId.value = conversation.id
        _messages.value = emptyList()
        return conversation.id
    }

    /** 首条用户消息 → 对话名：压平换行取开头截断；空白返回 null（保持未命名） */
    private fun deriveTitle(text: String): String? {
        val flattened = text.replace('\n', ' ').trim()
        if (flattened.isEmpty()) return null
        return flattened.take(TITLE_MAX_LENGTH)
    }

    /** 新消息标识：确认卡的应用/忽略按它定位消息（旧文件里的消息没有 id） */
    private fun newMessageId(): String = java.util.UUID.randomUUID().toString()

    // ---------- 待办落库 ----------

    /**
     * 本次请求的消息序列：system prompt（上下文快照）+ 历史窗口快照（不含本轮
     * user）+ 本轮 user 消息。
     *
     * 上下文分两档（P3）：原生工具模式只拼今日摘要 + 计数（`nativeTools = true`），
     * 回退模式仍是全量课表/待办（回退侧没有工具可查，id 只能来自上下文）。
     *
     * 历史按「user 消息边界」切成逻辑对话轮，保留最近 [HISTORY_TURNS] 轮；最近
     * [EXACT_TOOL_REPLAY_TURNS] 轮精确回放工具配对，更早轮次折叠成最终正文 + 工具
     * 次数说明——绝不发送半截 assistant.tool_calls / tool_result 配对。
     *
     * 图片附件随消息原样回放；文件可能已被清理时编码失败静默跳过，不阻断整条请求。
     * 历史正文超长时按 [REPLAY_TEXT_MAX_CHARS] 截断回放（当前轮 user 消息不截断）。
     */
    private suspend fun buildTurns(
        history: List<AiChatMessage>,
        userText: String,
        userImages: List<String>,
        nativeTools: Boolean,
        systemNote: String? = null,
        /** 已编码的当前轮图片（能力回退重建 turns 时复用，避免重复读盘/base64） */
        encodedUserImages: List<AiTurnImage>? = null,
        /** 模型声明的上下文窗口（token）；0 = 未知，沿用固定字符级历史预算 */
        contextWindowTokens: Int = 0,
    ): List<AiChatTurn> {
        val context = contextProvider()
        val prompt = AiPromptBuilder.build(
            now = clock.today(),
            schedule = context.schedule,
            currentWeek = context.currentWeek,
            todos = context.todos,
            groups = context.groups,
            tags = context.tags,
            archivedTodos = context.archivedTodos,
            deletedTodos = context.deletedTodos,
            courseTags = context.courseTags,
            nativeTools = nativeTools,
        )
        val system = if (systemNote.isNullOrBlank()) prompt else prompt + systemNote + "\n"
        val systemTurn = AiChatTurn(role = "system", content = system)
        val userTurn = AiChatTurn(
            role = "user",
            content = userText,
            images = encodedUserImages ?: encodeImages(userImages),
        )
        val groups = history.groupByLogicalTurns()
        suspend fun assemble(keep: Int): List<AiChatTurn> =
            listOf(systemTurn) + replayGroups(groups.takeLast(keep)) + userTurn

        if (contextWindowTokens <= 0) return assemble(HISTORY_TURNS)
        // 预算口径：窗口的 70%（给输出与工具 schema 留余量），估算沿用 debug 面板的
        // estimateTokens；从最旧的历史轮开始丢，工具配对按逻辑轮整体保留。
        val budgetTokens = (contextWindowTokens * 0.7).toInt()
        val schemaTokens = if (nativeTools) AiToolRegistry.nativeSpecsTokenEstimate else 0
        var keep = minOf(HISTORY_TURNS, groups.size)
        var turns = assemble(keep)
        while (keep > 1 && estimateTurnTokens(turns) + schemaTokens > budgetTokens) {
            keep--
            turns = assemble(keep)
        }
        return turns
    }

    /** 一次请求的 token 粗估（正文 + 工具参数/结果 + 图片 base64），口径同 [AiDebugTrace] */
    private fun estimateTurnTokens(turns: List<AiChatTurn>): Int {
        var tokens = 0
        turns.forEach { turn ->
            tokens += AiDebugTrace.estimateTokens(turn.content)
            turn.toolCalls.forEach { call ->
                tokens += AiDebugTrace.estimateTokens(call.name) + 8
                tokens += AiDebugTrace.estimateTokens(call.argumentsJson)
            }
            turn.toolResults.forEach { result ->
                tokens += AiDebugTrace.estimateTokens(result.contentJson)
            }
            // base64 用 ASCII 计：4 字符约 1 token
            turn.images.forEach { image -> tokens += image.base64.length / 4 }
        }
        return tokens
    }

    /** 按已分组的逻辑轮回放（窗口裁剪时复用同一份分组，避免重复分组） */
    private suspend fun replayGroups(groups: List<List<AiChatMessage>>): List<AiChatTurn> {
        val exactFrom = groups.size - EXACT_TOOL_REPLAY_TURNS
        val turns = mutableListOf<AiChatTurn>()
        groups.forEachIndexed { index, group ->
            val exact = index >= exactFrom
            for (message in group) {
                // 历史图片不再每轮读盘 + base64 上传：最多 15 轮 × 4 张会让请求体膨胀到
                // 几十 MB。历史 user 消息用 [HISTORY_IMAGE_PLACEHOLDER] 占位，当前轮图片
                // 仍由 buildTurns 正常编码。
                turns += message.toTurns(exact, includeImages = false)
            }
        }
        return turns
    }

    /** 以 user 消息为边界切逻辑轮；开头若直接是 assistant 则自成一组的首段 */
    private fun List<AiChatMessage>.groupByLogicalTurns(): List<List<AiChatMessage>> {
        val groups = mutableListOf<MutableList<AiChatMessage>>()
        for (message in this) {
            if (groups.isEmpty() || message.role == AiChatRole.User) {
                groups += mutableListOf(message)
            } else {
                groups.last() += message
            }
        }
        return groups
    }

    /**
     * 一条持久化消息 → 回放 turns：
     * - user：原样（图片在 IO 线程编码）；
     * - assistant 无工具轮：空正文/中断的尾巴不回放；
     * - assistant 有工具轮：exact=true 时按轮重建 `assistant(toolCalls)` + `tool(results)`，
     *   只回放状态完整且结果配对的轮次；exact=false 时折叠成一条文本，绝不暴露半截配对。
     */
    private suspend fun AiChatMessage.toTurns(
        exact: Boolean,
        includeImages: Boolean = true,
    ): List<AiChatTurn> {
        if (role == AiChatRole.User) return listOf(toTurn(includeImages))
        if (interrupted) return emptyList()
        if (toolRounds.isEmpty()) {
            return if (content.isBlank()) emptyList() else listOf(toTurn(includeImages))
        }
        val toolCallCount = toolRounds.sumOf { it.calls.size }
        if (!exact) {
            return listOf(
                AiChatTurn(role = "assistant", content = foldedText(toolCallCount).truncatedForReplay()),
            )
        }
        val turns = mutableListOf<AiChatTurn>()
        for (round in toolRounds) {
            if (round.calls.isEmpty()) continue
            // 未完成/已取消的轮次没有可靠结果，整轮跳过（不拆散配对）
            if (round.status == AiToolRoundStatus.Pending ||
                round.status == AiToolRoundStatus.Running ||
                round.status == AiToolRoundStatus.Cancelled
            ) {
                continue
            }
            if (round.results.size != round.calls.size) continue
            turns += AiChatTurn(
                role = "assistant",
                content = round.text.truncatedForReplay(),
                toolCalls = round.calls,
            )
            turns += AiChatTurn(
                role = "tool",
                toolResults = round.results.map { it.truncatedForReplay() },
            )
        }
        val final = finalText()
        if (final.isNotBlank()) turns += AiChatTurn(role = "assistant", content = final.truncatedForReplay())
        return turns
    }

    /** 最终回答 = content 去掉全部工具轮文本前缀（content 是各轮文本的顺序拼接） */
    private fun AiChatMessage.finalText(): String {
        val prefix = toolRounds.sumOf { it.text.length }
        return content.drop(prefix.coerceAtMost(content.length))
    }

    private fun AiChatMessage.foldedText(toolCallCount: Int): String {
        val final = finalText()
        val note = "（此前使用了 $toolCallCount 次工具）"
        return if (final.isBlank()) note else "$final\n$note"
    }

    /** 回放截断：只影响发回模型的上下文，持久化原文保持完整 */
    private fun AiToolResult.truncatedForReplay(): AiToolResult =
        if (contentJson.length <= REPLAY_RESULT_MAX_CHARS) {
            this
        } else {
            copy(contentJson = truncateJsonForReplay(contentJson, REPLAY_RESULT_MAX_CHARS))
        }

    /** 回放截断（正文版）：长消息只保留开头并注明截断；当前轮不走回放，全文保留 */
    private fun String.truncatedForReplay(): String =
        if (length <= REPLAY_TEXT_MAX_CHARS) {
            this
        } else {
            take(REPLAY_TEXT_MAX_CHARS) + REPLAY_TEXT_TRUNCATED_NOTE
        }

    /** 持久化消息 → wire 消息：role 落小写串；includeImages=false 时历史图片只回占位文本 */
    private suspend fun AiChatMessage.toTurn(includeImages: Boolean = true): AiChatTurn {
        val turnContent = if (!includeImages && images.isNotEmpty()) {
            if (content.isBlank()) {
                HISTORY_IMAGE_PLACEHOLDER
            } else {
                content.truncatedForReplay() + "\n" + HISTORY_IMAGE_PLACEHOLDER
            }
        } else {
            content.truncatedForReplay()
        }
        return AiChatTurn(
            role = role.name.lowercase(),
            content = turnContent,
            images = if (includeImages) encodeImages(images) else emptyList(),
        )
    }

    /** 图片文件名 → base64 附件：文件缺失/读取失败跳过（见 [AiImageStore.encode]） */
    private suspend fun encodeImages(names: List<String>): List<AiTurnImage> =
        withContext(Dispatchers.IO) {
            names.mapNotNull { imageStore.encode(it) }
        }

    /** 流式正文增量：只进缓冲，按帧合并后 flush（见 [scheduleStreamFlush]） */
    private fun appendToLast(conversationId: String, chunk: String) {
        appendStreamChunk(conversationId, chunk, reasoning = false)
    }

    /**
     * 思考增量追加到绑定对话尾部 assistant 消息的 [AiChatMessage.reasoning]：与正文
     * 分列，UI 在气泡上方的折叠块里展示；同样进缓冲，参与 checkpoint 节流。
     */
    private fun appendReasoningToLast(conversationId: String, chunk: String) {
        appendStreamChunk(conversationId, chunk, reasoning = true)
    }

    private fun appendStreamChunk(conversationId: String, chunk: String, reasoning: Boolean) {
        val accumulator = streamAccumulators.getOrPut(conversationId) { StreamAccumulator() }
        synchronized(accumulator.lock) {
            if (reasoning) accumulator.reasoning.append(chunk) else accumulator.content.append(chunk)
        }
        scheduleStreamFlush(conversationId, accumulator)
    }

    /**
     * 单飞调度：同一对话同时最多一个 flush 协程。flush 期间到达的增量只进缓冲，
     * soon 由 finally 再补一拍——不会为每个 token 起 Job，也不会丢尾部文本。
     */
    private fun scheduleStreamFlush(conversationId: String, accumulator: StreamAccumulator) {
        val shouldSchedule = synchronized(accumulator.lock) {
            if (accumulator.flushScheduled) {
                false
            } else {
                accumulator.flushScheduled = true
                true
            }
        }
        if (!shouldSchedule) return
        scope.launch {
            delay(STREAM_FLUSH_INTERVAL_MILLIS)
            try {
                flushStream(conversationId)
            } finally {
                synchronized(accumulator.lock) { accumulator.flushScheduled = false }
                // 只有 accumulator 仍是该对话的当前缓冲时才续拍：对话被删除/清空后
                // 无主缓冲不再自调度（否则会形成“空转 job”循环）
                if (streamAccumulators[conversationId] === accumulator &&
                    !accumulator.isEmpty()
                ) {
                    scheduleStreamFlush(conversationId, accumulator)
                }
            }
        }
    }

    /**
     * 缓冲 → 一次 assistant 消息更新：一轮流式最多约 20 次 StateFlow 发射 / checkpoint 判定。
     *
     * **取走缓冲与写回消息必须在同一临界区**：flush 有三个并发入口（调度协程、
     * checkpoint 的 [flushAllStreams]、流协程的工具轮边界/收尾），都跑在多线程的
     * [scope] 上。若在锁外写回，A 取走 "abc" 尚未落地时、B 取走 "def" 并先落地，
     * 正文就会变成 "…defabc"；工具轮次没有 [finalizeLast] 的正文回写兜底，乱序会
     * 直接落盘。锁内只做非挂起的 StateFlow 更新（读取侧不被阻塞），不会形成挂起点。
     */
    private fun flushStream(conversationId: String) {
        val accumulator = streamAccumulators[conversationId] ?: return
        synchronized(accumulator.lock) {
            if (accumulator.content.isEmpty() && accumulator.reasoning.isEmpty()) return
            val content = accumulator.content.toString()
            accumulator.content.setLength(0)
            val reasoning = accumulator.reasoning.toString()
            accumulator.reasoning.setLength(0)
            updateLastMessage(conversationId) { message ->
                message.copy(
                    content = if (content.isEmpty()) message.content else message.content + content,
                    reasoning = if (reasoning.isEmpty()) {
                        message.reasoning
                    } else {
                        message.reasoning + reasoning
                    },
                )
            }
        }
        maybeCheckpoint()
    }

    /** 工具轮/收尾/落盘前把全部缓冲清空，保证消息正文与持久化快照一致 */
    private fun flushAllStreams() {
        streamAccumulators.keys.forEach(::flushStream)
    }

    private class StreamAccumulator {
        val lock = Any()
        val content = StringBuilder()
        val reasoning = StringBuilder()
        var flushScheduled = false

        fun isEmpty(): Boolean = synchronized(lock) {
            content.isEmpty() && reasoning.isEmpty()
        }

        /** 丢弃尚未 flush 的文本（对话删除/清空后不再有落点） */
        fun discard() {
            synchronized(lock) {
                content.setLength(0)
                reasoning.setLength(0)
            }
        }
    }

    /**
     * 长流中途落盘（默认节流到 [CHECKPOINT_INTERVAL_MILLIS]）：进程被杀时至少恢复已收到的
     * 部分。运行在仓库 scope，不阻塞读循环；上一次写未完成时跳过本次（不排队堆积）——
     * `force = true`（工具结果每轮回填）同样让位：这一拍不落盘，后续照常节流触发，
     * 本轮结束的 [persist] 还会做一次完整 durable 落盘兜底。checkpoint 走非 durable 写
     * （不 fsync/bak）。
     */
    private fun maybeCheckpoint(force: Boolean = false) {
        val now = nowMillis()
        if (!force && now - lastCheckpointAt < CHECKPOINT_INTERVAL_MILLIS) return
        // 在途时直接放弃：lastCheckpointAt 不推进，下一次触达仍会按节流窗口重试
        if (!checkpointInFlight.compareAndSet(false, true)) return
        lastCheckpointAt = now
        scope.launch {
            try {
                flushAllStreams()
                persist(durable = false)
            } catch (_: CancellationException) {
                // 仓库 scope 不主动取消任务；这里只防御 persist 内部的可取消挂起点
            } catch (_: Exception) {
                // checkpoint 是尽力而为：失败由最终落盘兜底，不能让后台 Job 崩掉进程
            } finally {
                checkpointInFlight.set(false)
            }
        }
    }

    /**
     * 流结束（成功）：先把完整正文写进消息（取消也不会丢），再解析动作块。
     * 新建草稿**直接落库**（现状不变）；完成/取消完成、归档/取消归档/恢复**直接执行**
     * （UI 可撤销）；修改/删除方案只校验并挂成待确认变更，等用户在确认卡上点
     * 「应用变更」。草稿解析失败会发起一次修复重试（同连接复用契约），该阶段被取消时
     * 正文已成立。
     *
     * 落库顺序：映射 → 过滤缺名称行 → 批量 addTodos（单次提交）→ 成功创建的 id 写回
     * 消息。落库失败只标记 [AiChatMessage.todoSaveFailed]，不影响正文与历史。
     * 只有完整结束的回复才会生成待确认变更（半截回复不产生）。
     *
     * 本轮执行过原生工具（[isToolRun]）时直接返回：写操作已由工具完成并挂到消息上，
     * 再解析正文 JSON 会把同一动作执行两次。
     */
    private suspend fun finalizeLast(
        conversationId: String,
        full: String,
        connection: AiConnection,
        apiKey: String,
        isToolRun: Boolean = false,
        truncated: Boolean = false,
    ) {
        // 有工具轮次时 content 已是各轮文本的顺序拼接，最后一段正文也经 onDelta 追加过；
        // 不能用最后一轮文本回写，否则会把前几轮正文覆盖掉。
        updateLastMessage(conversationId) {
            if (isToolRun) it.copy(interrupted = false, truncated = truncated)
            else it.copy(content = full, interrupted = false, truncated = truncated)
        }
        // 原生模式本轮已执行过工具：写操作已经通过 create_todos / update_todos 等工具完成，
        // 正文里的 JSON 代码块不再解析，避免同一动作执行两次（设计稿 §7.2）。
        if (isToolRun) return
        // 输出被截断时 JSON 必然不完整：不解析、不发起修复重试（UI 已提示 + 提供重试）
        if (truncated) return
        val payload = when (val extraction = extractActions(full, connection, apiKey)) {
            ActionExtraction.None -> return
            ActionExtraction.Failed -> {
                // 有动作 JSON 但解析/修复都失败：不能静默无动作（用户以为已经创建）
                updateLastMessage(conversationId) { it.copy(todoParseFailed = true) }
                return
            }
            ActionExtraction.Empty -> {
                // 合法但没有任何动作：模型正文却声称已经创建时给出可见提示
                if (CLAIMS_CREATION.containsMatchIn(full)) {
                    updateLastMessage(conversationId) { it.copy(todoParseFailed = true) }
                }
                return
            }
            is ActionExtraction.Parsed -> extraction.payload
        }
        // 只有 updates/deletes/completes/reopens 时不能走 addTodos（空批次会误报创建失败）
        val created = if (payload.todos.isNotEmpty()) {
            createTodos(payload)
        } else {
            CreateTodosOutcome()
        }
        // 完成/取消完成直接落库（可撤销）；修改/删除只生成待确认变更
        val completions = applyCompletions(payload)
        val lifecycles = applyLifecycleActions(payload)
        val (changes, dropped) = buildTodoChanges(payload)
        updateLastMessage(conversationId) { last ->
            last.copy(
                todoIds = created.ids,
                todoSaveFailed = created.failed,
                todoChanges = changes,
                todoChangeDropped = dropped > 0,
                todoCompletions = completions,
                todoLifecycles = lifecycles,
            )
        }
    }

    /** 一条成功落库的待办：工具结果要回 id + name，JSON 信封路径只用 id */
    private data class CreatedTodo(val id: String, val name: String)

    /**
     * 一次落库的结果：成功创建的待办 + 是否失败（草稿非空却零落库 / 写库异常）+
     * 丢弃的草稿条数（缺名称等被映射器滤掉，与工具层的解码丢弃数合并进结果的 `dropped`）。
     */
    private data class CreateTodosOutcome(
        val created: List<CreatedTodo> = emptyList(),
        val failed: Boolean = false,
        val dropped: Int = 0,
    ) {
        val ids: List<String> get() = created.map { it.id }
    }

    /**
     * 草稿 → Todo → 落库。缺名称的行在此被滤掉：`addTodos` 全量校验、任意一条非法即
     * 整批零落盘，与用户确认相比这里没有「改完再存」的机会，只能保证批次本身合法。
     * 取消原样抛出（调用方的落盘不能被跳过）；其余异常按落库失败处理。
     */
    private suspend fun createTodos(payload: AiTodoDraftPayload): CreateTodosOutcome {
        val context = contextProvider()
        val mappings = AiTodoMapper.map(payload.todos, context.groups, context.tags)
        val todos = mappings.filter { it.canSave }.map { it.todo }
        val dropped = mappings.count { !it.canSave }
        if (todos.isEmpty()) return CreateTodosOutcome(failed = true, dropped = dropped)
        val saved = try {
            persister.addAll(todos)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            false
        }
        return if (saved) {
            CreateTodosOutcome(todos.map { CreatedTodo(it.id, it.name) }, dropped = dropped)
        } else {
            CreateTodosOutcome(failed = true, dropped = dropped)
        }
    }

    /**
     * 校验 updates/deletes 并生成待确认变更。
     *
     * 目标必须存在于当前活跃待办（归档/回收站不可操作）；补丁必须能通过
     * [AiTodoPatchMapper] 与 [TodoValidator]；合法但无实际变化的补丁不生成确认项。
     * 任何一条不成立都丢弃并置 dropped——确认卡只展示真正可应用的变更，避免用户确认后
     * 才发现失败。删除按 id 去重。
     */
    private fun buildTodoChanges(payload: AiTodoDraftPayload): Pair<List<AiTodoChange>, Int> {
        val context = contextProvider()
        val todosById = context.todos.associateBy { it.id }
        val changes = mutableListOf<AiTodoChange>()
        var dropped = 0

        for (draft in payload.updates) {
            val id = draft.id.trim()
            val existing = todosById[id]
            if (id.isEmpty() || existing == null) {
                dropped++
                continue
            }
            val mapping = AiTodoPatchMapper.apply(existing, draft.patch, context.groups, context.tags)
            val next = mapping.todo
            if (next == null || !mapping.changed || TodoValidator.validate(next).isNotEmpty()) {
                dropped++
                continue
            }
            changes += AiTodoChange(
                kind = AiTodoChangeKind.Update,
                todoId = id,
                todoName = existing.name,
                patch = draft.patch,
                id = newMessageId(),
            )
        }

        val seenDeletes = mutableSetOf<String>()
        for (draft in payload.deletes) {
            val id = draft.id.trim()
            val existing = todosById[id]
            if (id.isEmpty() || existing == null) {
                dropped++
                continue
            }
            if (!seenDeletes.add(id)) continue
            changes += AiTodoChange(
                kind = AiTodoChangeKind.Delete,
                todoId = id,
                todoName = existing.name,
                id = newMessageId(),
            )
        }
        return changes to dropped
    }

    /**
     * 执行完成/取消完成（直接落库、不生成确认卡）。
     *
     * 重复待办必须带合法期次日期（按当前 repeat 规则展开校验），否则记
     * Failed(InvalidDate)；普通待办忽略 date。未知 id 记 Failed(NotFound)。
     * 同一 (id, date, completed) 去重，避免模型重复输出产生重复结果行。
     */
    private suspend fun applyCompletions(payload: AiTodoDraftPayload): List<AiTodoCompletion> {
        if (payload.completes.isEmpty() && payload.reopens.isEmpty()) return emptyList()
        val context = contextProvider()
        val todosById = context.todos.associateBy { it.id }
        val results = mutableListOf<AiTodoCompletion>()
        val seen = mutableSetOf<Triple<String, String?, Boolean>>()
        for (draft in payload.completes) {
            val key = Triple(draft.id.trim(), draft.date?.trim()?.takeIf { it.isNotEmpty() }, true)
            if (seen.add(key)) results += executeCompletion(draft, completed = true, todosById, context.today)
        }
        for (draft in payload.reopens) {
            val key = Triple(draft.id.trim(), draft.date?.trim()?.takeIf { it.isNotEmpty() }, false)
            if (seen.add(key)) results += executeCompletion(draft, completed = false, todosById, context.today)
        }
        return results
    }

    private suspend fun executeCompletion(
        draft: AiTodoCompletionDraft,
        completed: Boolean,
        todosById: Map<String, Todo>,
        today: IsoDate,
    ): AiTodoCompletion {
        val id = draft.id.trim()
        val requestedDate = parseDate(draft.date)
        val todo = todosById[id]
            ?: return AiTodoCompletion(
                todoId = id,
                completed = completed,
                date = requestedDate,
                status = AiTodoCompletionStatus.Failed,
                failure = AiTodoChangeFailure.NotFound,
            )
        if (todo.repeat.type != RepeatType.None) {
            if (requestedDate == null || !isValidOccurrence(todo, requestedDate, today)) {
                return AiTodoCompletion(
                    todoId = id,
                    todoName = todo.name,
                    completed = completed,
                    date = requestedDate,
                    status = AiTodoCompletionStatus.Failed,
                    failure = AiTodoChangeFailure.InvalidDate,
                )
            }
            // 已经是目标状态：不写库，也不提供撤销（否则会把用户原有的完成态翻掉）
            if ((requestedDate in todo.completedOccurrences) == completed) {
                return completionResult(todo, completed, requestedDate, changed = false, ok = true)
            }
            val ok = safeWrite { changeWriter.setOccurrenceCompleted(id, requestedDate, completed) }
            return completionResult(todo, completed, requestedDate, changed = true, ok = ok)
        }
        if (todo.completed == completed) {
            return completionResult(todo, completed, date = null, changed = false, ok = true)
        }
        val ok = safeWrite { changeWriter.setCompleted(id, completed) }
        return completionResult(todo, completed, date = null, changed = true, ok = ok)
    }

    private fun completionResult(
        todo: Todo,
        completed: Boolean,
        date: IsoDate?,
        changed: Boolean,
        ok: Boolean,
    ): AiTodoCompletion = AiTodoCompletion(
        todoId = todo.id,
        todoName = todo.name,
        completed = completed,
        date = date,
        changed = changed,
        status = if (ok) AiTodoCompletionStatus.Applied else AiTodoCompletionStatus.Failed,
        failure = if (ok) AiTodoChangeFailure.None else AiTodoChangeFailure.SaveFailed,
    )

    /**
     * 期次日期是否可勾：非打卡重复必须是规则期次（与仓库同一套展开规则，日期档/次数档
     * 一并生效）；打卡模式的补勾位是「待办起始日 .. 今天 + 7 天」的整段日期（同 UI
     * 完成情况浮层的 [checkInBackfillDates] 口径）——漏掉的灰点日期也放行，不要求是
     * 规则期次。上界留一周余量：当前期卡可能是未来的规则日（如每周打卡、今天在周中），
     * 但 `9999-12-31` 这类远期日期会虚增打卡次数、污染完成期次，必须拒绝。
     */
    private fun isValidOccurrence(todo: Todo, date: IsoDate, today: IsoDate): Boolean {
        val anchor = todo.dates.minByOrNull { it.epochDay } ?: return false
        if (todo.isCheckInMode) {
            val upper = today.epochDay + CHECK_IN_FUTURE_GRACE_DAYS
            return date.epochDay in anchor.epochDay..upper
        }
        return todo.repeat.occurrencesBetween(anchor, date, date + 1).contains(date)
    }

    private fun parseDate(text: String?): IsoDate? =
        text?.trim()?.takeIf { it.isNotEmpty() }?.let { IsoDate.parseOrNull(it) }

    /** 写待办统一收口：取消原样抛出（落盘不能被跳过），其余异常按失败处理 */
    private suspend inline fun safeWrite(block: suspend () -> Boolean): Boolean = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        false
    }

    /**
     * UI「撤销」入口：把一条已执行的完成/取消完成反向写回。Job 归仓库自有 scope。
     */
    fun undoTodoCompletionInBackground(messageId: String, completionIndex: Int): Boolean {
        if (messageId.isBlank()) return false
        if (!undoCompletionGate.compareAndSet(false, true)) return false
        _todoCompletionUndoingMessageId.value = messageId
        scope.launch {
            try {
                undoTodoCompletion(messageId, completionIndex)
            } catch (_: CancellationException) {
                // 仓库 scope 不主动取消；防御内部可取消挂起点
            } catch (_: Exception) {
                // 意外异常不能崩进程；原记录保持「已生效」状态
            } finally {
                _todoCompletionUndoingMessageId.value = null
                undoCompletionGate.set(false)
            }
        }
        return true
    }

    /**
     * 撤销一条完成记录：把 completed 取反写回（重复待办按记录里的期次日期）。
     * 目标不存在 → UndoFailed(NotFound)；期次失效 → UndoFailed(InvalidDate)；
     * 写库失败 → UndoFailed(SaveFailed)。原记录仍表示「操作已生效」。
     */
    private suspend fun undoTodoCompletion(messageId: String, completionIndex: Int) {
        val (conversationId, message) = findMessage(messageId) ?: return
        val completion = message.todoCompletions.getOrNull(completionIndex) ?: return
        if (completion.status != AiTodoCompletionStatus.Applied) return
        // 无实际变化的记录本来就没有可撤销的写入
        if (!completion.changed) return
        val context = contextProvider()
        val todo = context.todos.firstOrNull { it.id == completion.todoId }
        val next = if (todo == null) {
            completion.copy(
                status = AiTodoCompletionStatus.UndoFailed,
                failure = AiTodoChangeFailure.NotFound,
            )
        } else if (todo.repeat.type != RepeatType.None) {
            val date = completion.date
            if (date == null || !isValidOccurrence(todo, date, context.today)) {
                completion.copy(
                    status = AiTodoCompletionStatus.UndoFailed,
                    failure = AiTodoChangeFailure.InvalidDate,
                )
            } else if (isUndoTargetReached(todo, completion, date)) {
                // 已经是撤销后的目标状态（用户可能在别处手动改回）：不重复写库
                completion.copy(
                    status = AiTodoCompletionStatus.Undone,
                    failure = AiTodoChangeFailure.None,
                )
            } else {
                val ok = safeWrite {
                    changeWriter.setOccurrenceCompleted(todo.id, date, !completion.completed)
                }
                completion.copy(
                    status = if (ok) AiTodoCompletionStatus.Undone else AiTodoCompletionStatus.UndoFailed,
                    failure = if (ok) AiTodoChangeFailure.None else AiTodoChangeFailure.SaveFailed,
                )
            }
        } else {
            val target = !completion.completed
            if (isUndoTargetReached(todo, completion, date = null)) {
                // 已经是撤销后的目标状态：不重复写库
                completion.copy(
                    status = AiTodoCompletionStatus.Undone,
                    failure = AiTodoChangeFailure.None,
                )
            } else {
                val ok = safeWrite {
                    changeWriter.setCompleted(todo.id, target)
                }
                completion.copy(
                    status = if (ok) AiTodoCompletionStatus.Undone else AiTodoCompletionStatus.UndoFailed,
                    failure = if (ok) AiTodoChangeFailure.None else AiTodoChangeFailure.SaveFailed,
                )
            }
        }
        val updated = message.todoCompletions.toMutableList().also {
            it[completionIndex] = next
        }
        updateMessageById(conversationId, messageId) { it.copy(todoCompletions = updated) }
        persist()
    }

    /**
     * 撤销目标态是否已经成立：重复待办按记录里的期次判断，普通待办看整条完成标记。
     * 成立时不再写库（用户可能在别处手动改回），只把记录标成 Undone。
     */
    private fun isUndoTargetReached(
        todo: Todo,
        completion: AiTodoCompletion,
        date: IsoDate?,
    ): Boolean {
        val target = !completion.completed
        return if (date != null) {
            (date in todo.completedOccurrences) == target
        } else {
            todo.completed == target
        }
    }

    // ---------- 归档 / 取消归档 / 恢复（直接生效，可撤销） ----------

    private enum class TodoPresence { Active, Archived, Deleted, Missing }

    private fun AiChatContext.locateTodo(id: String): TodoPresence = when {
        todos.any { it.id == id } -> TodoPresence.Active
        archivedTodos.any { it.id == id } -> TodoPresence.Archived
        deletedTodos.any { it.id == id } -> TodoPresence.Deleted
        else -> TodoPresence.Missing
    }

    private fun AiChatContext.todoById(id: String): Todo? =
        todos.firstOrNull { it.id == id }
            ?: archivedTodos.firstOrNull { it.id == id }
            ?: deletedTodos.firstOrNull { it.id == id }

    /**
     * 执行归档/取消归档/恢复：全部直接落库（可撤销），不生成确认卡。
     * 目标按所在状态校验——归档只接受活跃待办、取消归档只接受已归档、恢复只接受
     * 回收站中的待办；已在目标状态的记 changed=false（不写库、无需撤销）。
     */
    private suspend fun applyLifecycleActions(payload: AiTodoDraftPayload): List<AiTodoLifecycle> {
        if (payload.archives.isEmpty() && payload.unarchives.isEmpty() && payload.restores.isEmpty()) {
            return emptyList()
        }
        val context = contextProvider()
        val results = mutableListOf<AiTodoLifecycle>()
        val seen = mutableSetOf<Pair<AiTodoLifecycleAction, String>>()
        fun accept(action: AiTodoLifecycleAction, rawId: String): Boolean =
            seen.add(action to rawId.trim())

        for (draft in payload.archives) {
            if (accept(AiTodoLifecycleAction.Archive, draft.id)) {
                results += executeLifecycle(AiTodoLifecycleAction.Archive, draft.id.trim(), context)
            }
        }
        for (draft in payload.unarchives) {
            if (accept(AiTodoLifecycleAction.Unarchive, draft.id)) {
                results += executeLifecycle(AiTodoLifecycleAction.Unarchive, draft.id.trim(), context)
            }
        }
        for (draft in payload.restores) {
            if (accept(AiTodoLifecycleAction.Restore, draft.id)) {
                results += executeLifecycle(AiTodoLifecycleAction.Restore, draft.id.trim(), context)
            }
        }
        return results
    }

    private suspend fun executeLifecycle(
        action: AiTodoLifecycleAction,
        id: String,
        context: AiChatContext,
    ): AiTodoLifecycle {
        val presence = if (id.isEmpty()) TodoPresence.Missing else context.locateTodo(id)
        val todo = if (id.isEmpty()) null else context.todoById(id)
        if (todo == null) {
            return AiTodoLifecycle(
                action = action,
                todoId = id,
                changed = false,
                status = AiTodoLifecycleStatus.Failed,
                failure = AiTodoChangeFailure.NotFound,
            )
        }
        return when (action) {
            AiTodoLifecycleAction.Archive -> when (presence) {
                TodoPresence.Active -> lifecycleWritten(
                    action,
                    todo,
                    safeWrite { changeWriter.archive(id) },
                )
                TodoPresence.Archived -> lifecycleNoop(action, todo)
                else -> lifecycleWrongState(action, todo)
            }
            AiTodoLifecycleAction.Unarchive -> when (presence) {
                TodoPresence.Archived -> lifecycleWritten(
                    action,
                    todo,
                    safeWrite { changeWriter.unarchive(id) },
                )
                TodoPresence.Active -> lifecycleNoop(action, todo)
                else -> lifecycleWrongState(action, todo)
            }
            AiTodoLifecycleAction.Restore -> when (presence) {
                TodoPresence.Deleted -> lifecycleWritten(
                    action,
                    todo,
                    safeWrite { changeWriter.restore(id) },
                )
                // 已不在回收站：视为「已恢复」，不写库
                else -> lifecycleNoop(action, todo)
            }
        }
    }

    private fun lifecycleNoop(action: AiTodoLifecycleAction, todo: Todo): AiTodoLifecycle =
        AiTodoLifecycle(
            action = action,
            todoId = todo.id,
            todoName = todo.name,
            changed = false,
            status = AiTodoLifecycleStatus.Applied,
        )

    private fun lifecycleWrongState(action: AiTodoLifecycleAction, todo: Todo): AiTodoLifecycle =
        AiTodoLifecycle(
            action = action,
            todoId = todo.id,
            todoName = todo.name,
            changed = false,
            status = AiTodoLifecycleStatus.Failed,
            failure = AiTodoChangeFailure.WrongState,
        )

    private fun lifecycleWritten(
        action: AiTodoLifecycleAction,
        todo: Todo,
        ok: Boolean,
    ): AiTodoLifecycle = AiTodoLifecycle(
        action = action,
        todoId = todo.id,
        todoName = todo.name,
        changed = true,
        status = if (ok) AiTodoLifecycleStatus.Applied else AiTodoLifecycleStatus.Failed,
        failure = if (ok) AiTodoChangeFailure.None else AiTodoChangeFailure.SaveFailed,
    )

    /** UI「撤销」入口：归档↔取消归档；恢复→重新软删除。Job 归仓库自有 scope。 */
    fun undoTodoLifecycleInBackground(messageId: String, lifecycleIndex: Int): Boolean {
        if (messageId.isBlank()) return false
        if (!undoLifecycleGate.compareAndSet(false, true)) return false
        _todoLifecycleUndoingMessageId.value = messageId
        scope.launch {
            try {
                undoTodoLifecycle(messageId, lifecycleIndex)
            } catch (_: CancellationException) {
                // 仓库 scope 不主动取消；防御内部可取消挂起点
            } catch (_: Exception) {
                // 意外异常不能崩进程；原记录保持「已生效」状态
            } finally {
                _todoLifecycleUndoingMessageId.value = null
                undoLifecycleGate.set(false)
            }
        }
        return true
    }

    private suspend fun undoTodoLifecycle(messageId: String, lifecycleIndex: Int) {
        val (conversationId, message) = findMessage(messageId) ?: return
        val record = message.todoLifecycles.getOrNull(lifecycleIndex) ?: return
        if (record.status != AiTodoLifecycleStatus.Applied || !record.changed) return
        val context = contextProvider()
        val presence = context.locateTodo(record.todoId)
        val todo = context.todoById(record.todoId)
        val next = if (todo == null || presence == TodoPresence.Missing) {
            record.copy(
                status = AiTodoLifecycleStatus.UndoFailed,
                failure = AiTodoChangeFailure.NotFound,
            )
        } else when (record.action) {
            AiTodoLifecycleAction.Archive -> when (presence) {
                TodoPresence.Archived -> undoLifecycleWritten(
                    record,
                    safeWrite { changeWriter.unarchive(todo.id) },
                )
                TodoPresence.Active -> record.copy(
                    status = AiTodoLifecycleStatus.Undone,
                    failure = AiTodoChangeFailure.None,
                )
                else -> record.copy(
                    status = AiTodoLifecycleStatus.UndoFailed,
                    failure = AiTodoChangeFailure.WrongState,
                )
            }
            AiTodoLifecycleAction.Unarchive -> when (presence) {
                TodoPresence.Active -> undoLifecycleWritten(
                    record,
                    safeWrite { changeWriter.archive(todo.id) },
                )
                TodoPresence.Archived -> record.copy(
                    status = AiTodoLifecycleStatus.Undone,
                    failure = AiTodoChangeFailure.None,
                )
                else -> record.copy(
                    status = AiTodoLifecycleStatus.UndoFailed,
                    failure = AiTodoChangeFailure.WrongState,
                )
            }
            AiTodoLifecycleAction.Restore -> when (presence) {
                TodoPresence.Deleted -> record.copy(
                    status = AiTodoLifecycleStatus.Undone,
                    failure = AiTodoChangeFailure.None,
                )
                TodoPresence.Active,
                TodoPresence.Archived,
                -> undoLifecycleWritten(
                    record,
                    safeWrite { changeWriter.deleteAll(listOf(todo.id)) },
                )
                TodoPresence.Missing -> record.copy(
                    status = AiTodoLifecycleStatus.UndoFailed,
                    failure = AiTodoChangeFailure.NotFound,
                )
            }
        }
        val updated = message.todoLifecycles.toMutableList().also {
            it[lifecycleIndex] = next
        }
        updateMessageById(conversationId, messageId) { it.copy(todoLifecycles = updated) }
        persist()
    }

    private fun undoLifecycleWritten(record: AiTodoLifecycle, ok: Boolean): AiTodoLifecycle =
        record.copy(
            status = if (ok) AiTodoLifecycleStatus.Undone else AiTodoLifecycleStatus.UndoFailed,
            failure = if (ok) AiTodoChangeFailure.None else AiTodoChangeFailure.SaveFailed,
        )

    /**
     * 取消/失败：标记 interrupted。半截回复不创建待办——只认完整结束的回复，
     * 避免用户按下停止时把半截 JSON 写成真实待办。
     */
    private fun markLastInterrupted(conversationId: String) {
        updateLastMessage(conversationId) { it.copy(interrupted = true) }
    }

    /**
     * 动作块解析结果：没有动作块（纯对话）/ 结构解析失败（含修复重试）/ 合法但没有动作 /
     * 解析出的动作信封。区分这四种形态才能在失败与空信封时给用户可见反馈。
     */
    private sealed interface ActionExtraction {
        data object None : ActionExtraction
        data object Failed : ActionExtraction
        data object Empty : ActionExtraction
        data class Parsed(val payload: AiTodoDraftPayload) : ActionExtraction
    }

    /**
     * 从回复文本提取动作信封（无块 = [ActionExtraction.None]）。解析失败带修复重试一次
     * （把动作 JSON 块原样附回，请模型修正后重新输出）；仍失败返回 [ActionExtraction.Failed]，
     * 由 finalizeLast 在消息上标记 `todoParseFailed`，不再静默当作纯对话。
     *
     * 信封可同时包含新建（todos）、修改（updates）与删除（deletes）；后者只生成待确认
     * 变更，不会直接写库。凭据由本次发送一路传入（同一场对话内不会变），省掉每次回复的
     * 重复解密；取消必须原样抛出——否则调用方的落盘会被跳过。
     */
    private suspend fun extractActions(
        reply: String,
        connection: AiConnection,
        apiKey: String,
    ): ActionExtraction {
        if (!connection.isConfigured) return ActionExtraction.None

        val json = AiTodoDraftCodec.extractJsonBlock(reply) ?: return ActionExtraction.None
        val direct = AiTodoDraftCodec.parseEnvelope(json)
        if (direct != null && direct.hasActions) return ActionExtraction.Parsed(direct)
        // 显式空动作信封（含动作键但数组为空）：结构合法，不再浪费一次修复请求
        if (direct != null && json.hasActionEnvelopeKey()) return ActionExtraction.Empty
        // 超过修复预算：不再截断携带（切坏的 JSON 只会得到另一份坏输出），直接失败
        if (json.length > REPAIR_CONTEXT_MAX) {
            return if (direct == null) ActionExtraction.Failed else ActionExtraction.Empty
        }

        // 修复重试：非流式轻量收口——复用流式通道但整块收，UI 无感（增量丢弃）。
        // system 同时带上新建与修改/删除的契约：修复请求里说「严格遵循格式」必须真的有声明可循。
        val repairPrompt = "你上一条回复里的 JSON 无法解析。请只输出一个修正后的 ```json 代码块，" +
            "严格遵循系统消息给出的格式，不要输出其他内容。"
        val repaired = try {
            client.streamChat(
                connection = connection,
                apiKey = apiKey,
                turns = listOf(
                    AiChatTurn(
                        role = "system",
                        // 契约文本由注册表统一生成（与 system prompt 同一份），避免两处手写漂移
                        content = AiToolRegistry.repairSystemPrompt,
                    ),
                    // 携带动作 JSON 块本身（不是截断的整段回复）：长 JSON 不会被切在半截
                    AiChatTurn(role = "user", content = json),
                    AiChatTurn(role = "user", content = repairPrompt),
                ),
            )
        } catch (e: CancellationException) {
            throw e // 取消语义不能吞：吞掉会让「正文已完整」的落盘被跳过
        } catch (_: Exception) {
            null // 修复失败按解析失败处理
        } ?: return if (direct == null) ActionExtraction.Failed else ActionExtraction.Empty
        val repairedJson = AiTodoDraftCodec.extractJsonBlock(repaired)
            ?: return if (direct == null) ActionExtraction.Failed else ActionExtraction.Empty
        val repairedPayload = AiTodoDraftCodec.parseEnvelope(repairedJson)
        return when {
            repairedPayload != null && repairedPayload.hasActions ->
                ActionExtraction.Parsed(repairedPayload)
            direct == null && repairedPayload == null -> ActionExtraction.Failed
            else -> ActionExtraction.Empty
        }
    }

    /**
     * 落盘（阻塞 I/O，经 Dispatchers.IO）；失败只影响下次装载（历史可弃）。
     * [persistMutex] 串行化所有落盘，且快照在锁内取：后台 checkpoint 的旧快照不会
     * 覆盖随后完成的最终落盘。
     *
     * @param durable false = 流式 checkpoint：不 fsync、不复制整库 bak（见
     *   [AiChatStore.saveCheckpoint]）；最终回复/管理操作保持 true。
     */
    private suspend fun persist(durable: Boolean = true) {
        withContext(Dispatchers.IO) {
            persistMutex.withLock {
                val inFlight = activeSendConversationId.get()
                // 每场对话各自截最旧：上限是单对话语义（一场长对话不会挤掉别的对话）
                val file = AiChatFile(
                    conversations = _conversations.value.map { conversation ->
                        val recent = conversation.messages.takeLast(MAX_PERSISTED_MESSAGES)
                        val messages = if (conversation.id == inFlight) {
                            // 在途流的尾部 assistant 只可能在流式中（还没经过 finalize）：
                            // 快照里标 interrupted，进程被杀后重装载按中断回放且可重试，
                            // 不会把半截回答当完整回答。内存态不动，正常收尾前会先解除
                            // 在途标记再落盘。
                            val tail = recent.lastOrNull()
                            if (tail != null && tail.role == AiChatRole.Assistant) {
                                recent.dropLast(1) + tail.copy(interrupted = true)
                            } else {
                                recent
                            }
                        } else {
                            recent
                        }
                        conversation.copy(messages = messages)
                    },
                    activeConversationId = _activeConversationId.value,
                )
                if (durable) store.save(file) else store.saveCheckpoint(file)
            }
        }
    }

    companion object {
        /** 发给模型的历史窗口（逻辑对话轮数；以 user 消息为边界；system prompt 不在此） */
        const val HISTORY_TURNS = 15

        /** 最近 N 个逻辑轮精确回放工具配对；更早轮次折叠成文本 */
        const val EXACT_TOOL_REPLAY_TURNS = 2

        /** 工具结果回放时的单条字符上限（只影响回放，持久化原文不变） */
        const val REPLAY_RESULT_MAX_CHARS = 2_000

        /**
         * 单条消息正文回放时的字符上限（只影响回放，持久化原文不变）：工具结果早有 2K
         * 截断，正文此前无界——用户贴一次长文，之后每轮都按 15 轮窗口原样重付。
         */
        const val REPLAY_TEXT_MAX_CHARS = 4_000

        /** 回放截断的尾注：告知模型该条不完整，不要当作全文引用 */
        const val REPLAY_TEXT_TRUNCATED_NOTE = "\n（此条过长，已截断）"

        /**
         * 工具循环预算：总请求轮数（含首次请求）。
         * 6 轮 = 最多 5 轮执行工具 + 1 轮最终回答，与 [MAX_TOTAL_CALLS] 配套
         * （5 × [MAX_TOOL_CALLS_PER_ROUND] = 20）。
         */
        const val MAX_TOOL_ROUNDS = 6

        /** 单轮最多执行的工具调用数；超出部分返回 limit_exceeded */
        const val MAX_TOOL_CALLS_PER_ROUND = 4

        /** 整个用户轮次的总工具调用上限 */
        const val MAX_TOTAL_CALLS = 20

        /**
         * 整个用户轮次的工具结果总量上限：防止多轮大结果叠加把上下文撑爆。
         * 单条 search_todos(all=true) 最大 120K，其余轮次合计仍有约 40K 余量。
         */
        const val MAX_TURN_RESULT_CHARS = 160_000

        /** 落盘的消息上限（每场对话各自截最旧，见计划 §4.3） */
        const val MAX_PERSISTED_MESSAGES = 200

        /**
         * 内存里单场对话保留的消息上限。落盘上限只约束磁盘，长会话在内存里仍可增长；
         * 裁剪只在目标对话**已离屏**时做：后台对话的流式追加、切走 / 新建对话之后
         * （调用方处于 Haze 退让窗口内）。活跃对话在场期间不裁剪——消息列是 Haze 采样源，
         * 从顶部抽条属结构重写（见 docs/AGENTS.md 的 Haze 磨砂规范）；它的内存由
         * 落盘上限 200 条 + 本次会话的新增消息构成，消息列本身也只渲染有界窗口。
         * AI 回放本身只取最近 [HISTORY_TURNS] 轮，裁掉的是翻阅价值最低的旧消息。
         */
        const val MAX_IN_MEMORY_MESSAGES = 300

        /** 对话名截断长度：取首条用户消息开头自动命名 */
        const val TITLE_MAX_LENGTH = 16

        /** 修复重试时携带的动作 JSON 上限：超过则不再修复（切坏的 JSON 只会得到坏输出） */
        const val REPAIR_CONTEXT_MAX = 16_000

        /** 空信封时判断正文是否声称已经创建：只有声称了才提示解析失败 */
        private val CLAIMS_CREATION =
            Regex("已(创建|添加|记下|记录|新建)|帮你(创建|添加|记下)")

        /** 孤儿图片清理的宽限期：比它新的未引用文件（已导入未发送的待发送图片）不删 */
        const val ORPHAN_IMAGE_GRACE_MILLIS = 24 * 60 * 60 * 1000L

        /** 历史回放时图片消息的文本占位：当前轮图片仍正常编码 */
        const val HISTORY_IMAGE_PLACEHOLDER = "[图片]"

        /** 输出被上限截断的 finish/stop reason（OpenAI length / Anthropic max_tokens） */
        private val TRUNCATED_FINISH_REASONS = setOf("length", "max_tokens")

        /** 明确表示「不支持 tools」的错误体关键词（能力缓存只认这些） */
        private val TOOL_UNSUPPORTED_HINTS = listOf(
            "tool",
            "function calling",
            "function_call",
            "unsupported",
            "not support",
        )

        /** 回退信封的动作段键（判断显式空信封用） */
        private val ACTION_ENVELOPE_KEYS = listOf(
            "todos", "updates", "deletes", "completes", "reopens",
            "archives", "unarchives", "restores",
        )

        /** 打卡模式补勾日期允许的「未来余量」：当前期可能是本周晚些时候的规则日 */
        const val CHECK_IN_FUTURE_GRACE_DAYS = 7

        /**
         * 当前轮用户文本的字符上限：超过直接报错要求拆分，不静默截断。长贴文按 32K
         * 字符估算约 1.6~3 万 token，已接近常见小窗口模型的一半上下文。
         */
        const val MAX_USER_TEXT_CHARS = 32_000

        /**
         * 流式期间半截 checkpoint 的节流间隔：整库（全部对话 + 工具结果）可达 MB 级，
         * 每 5 秒整体序列化一次会加重后台 GC；放宽到 15 秒，最终回复/管理操作仍有
         * durable 落盘兜底，进程被杀最多丢最近 15 秒的半截文本。
         */
        const val CHECKPOINT_INTERVAL_MILLIS = 15_000L

        /** 流式增量合并窗口：约 20 次/秒 StateFlow 更新（60Hz 屏上每三帧一次） */
        const val STREAM_FLUSH_INTERVAL_MILLIS = 50L

        /** 应用侧装配入口（AppContainer）；测试直接构造注入 fake store / fake client / fake writer */
        suspend fun create(
            store: AiChatStore,
            settings: AiSettingsStore,
            client: AiClient,
            contextProvider: () -> AiChatContext,
            persister: AiTodoPersister,
            changeWriter: AiTodoChangeWriter,
            organizerWriter: AiTodoOrganizerWriter,
            imageStore: AiImageStore,
        ): AiChatRepository =
            AiChatRepository(
                store,
                settings,
                client,
                contextProvider,
                persister,
                changeWriter,
                organizerWriter,
                imageStore,
            ).also { it.bootstrap() }
    }
}

/**
 * 历史回放的工具结果截断：必须保持外层 JSON 合法。旧实现直接 `take(2000)` 把 JSON
 * 切在半截，下一次请求里模型收到的 tool 消息是非法 JSON。这里按执行器同一套「对半
 * 砍最大数组」策略缩到预算内并标记 `truncated=true`；实在缩不下就给一个最小合法信封。
 */
internal fun truncateJsonForReplay(raw: String, limit: Int): String {
    val obj = runCatching {
        AiJson.storage.parseToJsonElement(raw) as? JsonObject
    }.getOrNull() ?: return raw.take(limit) + "…（已截断）"

    fun envelope(data: JsonObject): JsonObject = JsonObject(
        mapOf("ok" to JsonPrimitive(true), "data" to data),
    )

    val data: JsonObject = (obj["data"] as? JsonObject)
        ?: run {
            // 错误信封：截短 message，保持 {ok:false,error:{code,message}} 结构
            val error = obj["error"] as? JsonObject ?: return raw.take(limit) + "…（已截断）"
            val code = (error["code"] as? JsonPrimitive) ?: JsonPrimitive("internal_error")
            val message = (error["message"] as? JsonPrimitive)?.content.orEmpty()
            return JsonObject(
                mapOf(
                    "ok" to JsonPrimitive(false),
                    "error" to JsonObject(
                        mapOf(
                            "code" to code,
                            "message" to JsonPrimitive(message.take(limit / 2) + "…（已截断）"),
                        ),
                    ),
                ),
            ).toString()
        }

    var current = data
    var guard = 0
    while (envelope(current).toString().length > limit && guard++ < 16) {
        val largest = current.entries
            .filter { it.value is JsonArray }
            .maxByOrNull { (it.value as JsonArray).size }
            ?: break
        val array = largest.value as JsonArray
        if (array.isEmpty()) break
        current = JsonObject(current + (largest.key to JsonArray(array.take(array.size / 2))))
    }
    val withFlag = JsonObject(current + ("truncated" to JsonPrimitive(true)))
    val candidate = envelope(withFlag).toString()
    return if (candidate.length <= limit) {
        candidate
    } else {
        """{"ok":true,"data":{"truncated":true,"message":"…（已截断）"}}"""
    }
}
