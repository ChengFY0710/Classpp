package com.fangyi.classpp.ui.ai

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ScheduleRepository
import com.fangyi.classpp.data.TagRepository
import com.fangyi.classpp.data.TodoOpResult
import com.fangyi.classpp.data.TodoRepository
import com.fangyi.classpp.data.ai.AiChatMessage
import com.fangyi.classpp.data.ai.AiChatRepository
import com.fangyi.classpp.data.ai.AiChatRole
import com.fangyi.classpp.data.ai.AiConnection
import com.fangyi.classpp.data.ai.AiConversation
import com.fangyi.classpp.data.ai.AiException
import com.fangyi.classpp.data.ai.AiImageStore
import com.fangyi.classpp.data.ai.AiProviderPresets
import com.fangyi.classpp.data.ai.AiTodoChange
import com.fangyi.classpp.data.ai.SendAcceptance
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.TagEntry
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoGroup
import com.fangyi.freshui.component.AiChatInputBar
import com.fangyi.freshui.component.LoadingOverlay
import com.fangyi.freshui.component.LocalOverlayContentHazeState
import com.fangyi.freshui.component.LocalOverlayBottomHazeState
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SheetImeBehavior
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.component.SwipeCoordinator
import com.fangyi.freshui.component.TopBarHeight
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.effect.rememberHazeRetreat
import com.fangyi.freshui.component.rememberImeVisible
import com.fangyi.freshui.motion.BlurReveal
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PressShade
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.rememberSystemAnimationsEnabled
import com.fangyi.classpp.ui.note.NewTodoSheet
import com.fangyi.classpp.ui.note.TodoDetailSheet
import com.fangyi.classpp.ui.note.rememberAddToAlarm
import com.fangyi.classpp.ui.note.rememberTodoAttachmentOpener
import com.fangyi.classpp.ui.note.todoAttachmentSources
import com.fangyi.classpp.ui.schedule.courseTagColors
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.LocalStatusBarHeight
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.SheetFieldHeight
import com.fangyi.freshui.theme.currentMaterialMode
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 输入栏上方的消息尾部留白：自动滚底时最后一条消息停在输入栏上方，不被底部渐隐带盖住。
 * 光场已改为整卡背景，这条留白只负责内容安全区；高度恒定——若随光场出现收放，
 * 思考开始 / 结束时消息列表会整体跳动。
 */
private val AuroraHeadroom = 120.dp

/** 钉底输入槽上下内距：槽位布局与空态居中计算共用，避免两处漂移 */
private val BottomSlotTopPadding = 12.dp
private val BottomSlotBottomPadding = 24.dp

// 空态在可见聊天区内「居中偏上」的抬升比例：与日程页图片选择浮层同款，
// 几何居中后再上移可见区高度的 10%（常见手机约 45dp）
private const val EmptyStateLiftFraction = 0.10f

/**
 * 底部渐变遮罩：从钉底槽顶再往上多画 [BottomScrimExtend]，高度比未延展时略高一点；
 * 颜色由透明平滑渐隐到 [BottomScrimMaxAlpha] 的浅底色，输入框与胶囊落在渐隐的尾段里，
 * 滚到输入栏后的消息完整淡出。
 */
private val BottomScrimExtend = 32.dp

/** 底部渐隐遮罩的最大不透明度：0.6f，保留部分底部光场颜色，文字仍柔和淡出 */
private const val BottomScrimMaxAlpha = 0.6f

/**
 * 底部渐隐的平滑采样：alpha 从 0 平滑升到 [BottomScrimMaxAlpha]，两端斜率为零。
 * 两段线性渐变会在遮罩起始处形成斜率突变，在彩色光场上看起来像一条横线；
 * 采成多段 smoothstep 后，最底部仍是满不透明度，但看不出起始边界。
 */
private fun bottomScrimStops(scrimColor: Color): Array<Pair<Float, Color>> {
    val steps = 20
    return Array(steps + 1) { index ->
        val t = index / steps.toFloat()
        val eased = t * t * (3f - 2f * t)
        t to scrimColor.copy(alpha = BottomScrimMaxAlpha * eased)
    }
}

/** 拍照临时文件目录名（cacheDir 下；FileProvider 只对这一段授权给系统相机写入） */
private const val CaptureDirName = "ai_capture"

/**
 * AI 对话浮层（日程页顶栏右侧按钮唤起，M1 唯一 AI 入口）。
 *
 * 基于 [OverlaySheet]：遮罩/进出场/下拉关闭/顶栏磨砂复用组件内置规格；键盘让位不走
 * 内容列的滚动追踪——输入栏在钉底槽里用 `imePadding()` 自行让位，消息列表的跟随由本层
 * 的 IME 补偿实现（见下方「键盘弹起时消息列表跟随」）。
 * 消息列即采样源；「切换对话内容塌缩 / 流式逐字重写」曾触发 Adreno Vulkan 驱动崩溃
 * 而整链退让，根因是 HazeSourceSelection.All 无视 z 序采样，改 Behind（f958dbb）后
 * 重新挂回，真机验证不再崩溃；
 * 消息列表走浮层自带滚动列（onScrollStateReady 接管 ScrollState 做自动滚底），
 * 输入栏钉底（bottomScrim = false，底部渐隐/导航栏留白自绘并随键盘上移）；
 * 思考光场由 [AiThinkingAurora] 绘制在整卡背景层（[OverlaySheet] 的 backgroundContent），
 * 只在 AI 思考 / 回答（sending）期间淡入——铺满卡片下半约 2/3、缓慢游走并整片轮换
 * 蓝绿 / 蓝紫 / 红粉 / 橙黄配色，结束即淡出、空闲完全不绘制；输入栏玻璃同时采样光场层
 * （背景层挂同一个 HazeState 的第二个源）与消息内容列，玻璃后同时透出消息与光球，
 * 玻璃关闭/API<31 时回退实心底。
 * 无消息空态（含未配置引导）里内容列没有输入框，浮层切 [SheetImeBehavior.IgnoreIme]：
 * 键盘弹起时内容不追加 IME 余量、空态不避让键盘；滚动容器与橡皮筋过滚动保留。
 * 有消息时恢复 [SheetImeBehavior.ContentScroll] 只为尾部余量：「输入框随内容列滚到键盘
 * 上方/收起回滚」在这里不适用——输入栏在钉底槽、不参与内容列 ImeScrollTracker，收起时
 * 也不会触发该 tracker 的回滚（P2-4）。
 *
 * - 发送中输入禁用、发送键变停止键（产品取舍：为回答让出屏幕；发送即收键盘，2026-11-10
 *   确认保留）：发送 Job 由 [AiChatRepository] 自己的 scope 驱动，
 *   收起浮层/旋转屏幕不会中断流；停止 = [AiChatRepository.cancelSending]，半截回复由
 *   仓库标记 interrupted 保留（重试走 [AiChatRepository.retryInBackground]）；
 * - AI 回复里的待办由仓库**直接落库**（无需确认）：本层按消息里的 todo id 从
 *   TodoRepository 现取，用 NoteCard 卡片展示；点卡片拉起 [TodoDetailSheet]（详情里的
 *   备注/步骤/倒计时/归档全部落库），侧滑呼出删除动作卡（满色松手即软删）；
 * - 「编辑」打开预填的 [NewTodoSheet]（existing 整体回填），对话浮层随之 covered 后退，
 *   两层动效由 OverlaySheet 的 covered 机制同帧衔接；
 * - 顶栏（同其它浮层的顶栏规格）：左上白「对话」= 打开「所有对话」管理浮层
 *   （[AiConversationsSheet]，叠在本浮层之上、covered 后退分层动效）：新建 / 切换 /
 *   删除对话，新建/切换即时落库（管理浮层同步收起，退场动画照播——播完时内容已切
 *   到位、高亮已移到新对话）；没有对话时按钮保持可点但点击无反应（列表空无从管理，发消息会隐式
 *   建对话），不显示居中标题，右上白「关闭」收起浮层；
 * - AI 设置由设置页的「AI 设置」子页承载（设置 → AI 设置），浮层内不再有 ⚙ 入口：
 *   只有未配置引导卡经 [onOpenSettings] 请求宿主跳转（宿主先收起本浮层，再打开设置页
 *   并直达 AI 子页）；
 * - 输入栏上方模型胶囊：活动方案保存了多个模型时出现，点开切换当前模型（落库到活动
 *   方案 / 自定义槽位，对后续消息生效；发送中禁用）。单模型时不显示，保持原布局。
 *   玻璃材质与输入栏同源采样（整卡光场背景层），玻璃关闭 / API<31 时回退实心 surface 底。
 * - 系统分享草稿（[draft]）：图片与提示词由宿主经分享入口投递，进入输入栏后由用户
 *   确认发送，不做自动发送；消费后回调 [onDraftConsumed] 清掉宿主侧待处理草稿。
 * - 输入草稿（未发送的文字）由 [AiChatRepository.inputDraft] 进程内持有：收起浮层再
 *   打开仍在，应用被彻底关闭才清空；发送成功后清空。待发送图片不跨浮层保留（退场即删
 *   副本，见 clearPendingImages）。
 *
 * 未配置（[AiChatRepository.configured] = false）时渲染引导态，输入栏禁用。
 */
@Composable
fun AiChatOverlay(
    visible: Boolean,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    aiChatRepository: AiChatRepository?,
    todoRepository: TodoRepository?,
    tagRepository: TagRepository?,
    scheduleRepository: ScheduleRepository?,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    draft: AiChatDraft? = null,
    onDraftConsumed: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val saveFailedMessage = stringResource(R.string.todo_error_save_failed)
    val sendBusyMessage = stringResource(R.string.ai_send_busy)
    val actionBusyMessage = stringResource(R.string.ai_action_busy)
    val aiSaveFailedMessage = stringResource(R.string.ai_save_failed)
    val stepDeletedMessage = stringResource(R.string.toast_todo_step_deleted)
    val archivedMessage = stringResource(R.string.toast_todo_archived)
    val todoPinnedMessage = stringResource(R.string.toast_todo_pinned)
    val todoUnpinnedMessage = stringResource(R.string.toast_todo_unpinned)
    val attachmentDeletedMessage = stringResource(R.string.toast_todo_attachment_deleted)
    val attachmentOpenFailedMessage = stringResource(R.string.toast_todo_attachment_open_failed)
    val attachmentDownloadFailedMessage =
        stringResource(R.string.toast_todo_attachment_download_failed)
    val attachmentDownloadingMessage = stringResource(R.string.todo_attachment_downloading)
    // 「添加到闹钟」（待办详情菜单项）：目标时刻映射与结果 Toast 收口在 AddToAlarmFlow；
    // 与日历不同，闹钟不需要权限/账户编排上下文，AI 浮层同样可用
    val addToAlarm = rememberAddToAlarm()

    // 收集为 State 实例而非直接解包：根组合只读 derived 后的 hasMessages/scrollSignal，
    // 流式增量（每 50ms 一批）不再让整个浮层根函数重组
    val messagesState: State<List<AiChatMessage>> =
        aiChatRepository?.messages?.collectAsState()
            ?: remember { mutableStateOf(emptyList<AiChatMessage>()) }
    val hasMessages by remember(messagesState) {
        derivedStateOf { messagesState.value.isNotEmpty() }
    }
    // 只在这些信号变化时做离散滚底：流式正文增长（size/卡计数不变）不触发
    val scrollSignal by remember(messagesState) {
        derivedStateOf {
            val list = messagesState.value
            val last = list.lastOrNull()
            ChatScrollSignal(
                size = list.size,
                todoIds = last?.todoIds?.size ?: 0,
                changes = last?.todoChanges?.size ?: 0,
                completions = last?.todoCompletions?.size ?: 0,
                lifecycles = last?.todoLifecycles?.size ?: 0,
            )
        }
    }
    val sending by aiChatRepository?.sending?.collectAsState() ?: remember { mutableStateOf(false) }
    val lastError by aiChatRepository?.lastError?.collectAsState()
        ?: remember { mutableStateOf<AiException?>(null) }
    val configured by aiChatRepository?.configured?.collectAsState() ?: remember { mutableStateOf(false) }
    // 当前生效连接：模型胶囊据此展示与切换；只在切换模型时发射，不随流式增量重组
    val activeConnection by aiChatRepository?.activeConnection?.collectAsState()
        ?: remember { mutableStateOf(AiConnection()) }
    val conversationsState: State<List<AiConversation>> =
        aiChatRepository?.conversations?.collectAsState()
            ?: remember { mutableStateOf(emptyList<AiConversation>()) }
    val hasConversations by remember(conversationsState) {
        derivedStateOf { conversationsState.value.isNotEmpty() }
    }
    val activeConversationId by aiChatRepository?.activeConversationId?.collectAsState()
        ?: remember { mutableStateOf<String?>(null) }
    // 正在应用确认卡的消息 id：null = 空闲。只影响对应消息的按钮态，不阻塞输入
    val changesApplyingMessageId by aiChatRepository?.todoChangesApplyingMessageId?.collectAsState()
        ?: remember { mutableStateOf<String?>(null) }
    // 正在撤销完成记录的消息 id：同上，只禁用撤销按钮
    val completionUndoingMessageId by aiChatRepository?.todoCompletionUndoingMessageId?.collectAsState()
        ?: remember { mutableStateOf<String?>(null) }
    // 正在撤销归档/恢复记录的消息 id
    val lifecycleUndoingMessageId by aiChatRepository?.todoLifecycleUndoingMessageId?.collectAsState()
        ?: remember { mutableStateOf<String?>(null) }
    // 分组与待办流只保留 State 实例、不在根作用域解包：值下放到真正需要它的叶子
    // （消息里的待办卡、详情/编辑宿主）读取，任意一条待办变化不再让整个浮层根函数重组
    val groupsState: State<List<TodoGroup>> = todoRepository?.groups?.collectAsState()
        ?: remember { mutableStateOf(emptyList<TodoGroup>()) }
    val todosState: State<List<Todo>> = todoRepository?.todos?.collectAsState()
        ?: remember { mutableStateOf(emptyList<Todo>()) }
    val tags by tagRepository?.tags?.collectAsState()
        ?: remember { mutableStateOf(emptyList<TagEntry>()) }

    // 底部玻璃采样：光场节点与消息列注册到同一个 HazeState（OverlaySheet 下发的卡片级
    // 状态），按 z 序合成——光场在下、内容列在上，玻璃后同时透出消息内容与光球颜色。
    // 两者都在消费节点（输入栏 / 胶囊）之外，不会出现读写同一层的反馈环。
    // 普通材质（API<31 自动按普通）时光场不挂采样源，输入栏回退现有实心底；玻璃与磨砂
    // 都需要采样，磨砂输入栏同样要透出光场颜色。
    val materialActive = currentMaterialMode() != MaterialMode.Plain
    val density = LocalDensity.current
    // 键盘可见性：消息列表跟随键盘的触发源（输入栏在钉底槽，不参与内容列的滚动追踪）
    val imeVisible = rememberImeVisible()

    // 标签配色表（标签名 → 颜色）：用户标签取 TagEntry.colorArgb、未挑色回落主题 Primary；
    // 课程标签取课程卡配色（与主题相反，见 courseTagColors）——与待办页列表卡/详情浮层
    // 同一份口径。课程标签优先：AI 直接给课程待办打的课程名标签不在标签库里，不合并这张表
    // 就会整体回落成主题 Primary
    val primaryColor = MaterialTheme.colorScheme.primary
    val activeSchedule by remember(scheduleRepository) {
        scheduleRepository?.activeSchedule ?: MutableStateFlow<Schedule?>(null)
    }.collectAsState()
    val darkTheme = MaterialTheme.isDarkTheme
    val courseTagColorMap = remember(activeSchedule, darkTheme) {
        activeSchedule?.courseTagColors(darkTheme) ?: emptyMap()
    }
    val tagColors = remember(tags, primaryColor, courseTagColorMap) {
        tags.associate { it.name to (it.colorArgb?.let(::Color) ?: primaryColor) } + courseTagColorMap
    }

    // 输入草稿由仓库进程内持有（不落盘）：收起浮层再打开仍在，应用被彻底关闭才清空。
    // 初值只在浮层挂载时从仓库取一次，键入与分享草稿都经 setInputText 同步回仓库。
    val inputState = remember { mutableStateOf(aiChatRepository?.inputDraft?.value.orEmpty()) }
    fun setInputText(text: String) {
        inputState.value = text
        aiChatRepository?.updateInputDraft(text)
    }
    // 仓库晚于浮层就绪（冷启动时分享直达）时补写：输入栏里可能已有分享草稿或用户键入，
    // 而它们发生时仓库还是 null，没有承接方
    LaunchedEffect(aiChatRepository) {
        val repository = aiChatRepository ?: return@LaunchedEffect
        if (repository.inputDraft.value != inputState.value) {
            repository.updateInputDraft(inputState.value)
        }
    }
    // 「所有对话」管理浮层两态口径（同 ScheduleScreen 的 switcherVisible/mounted）：
    // visible 请求进出场，mounted 是挂载快照（出场动画播完才卸载）
    var conversationsVisible by remember { mutableStateOf(false) }
    var conversationsMounted by remember { mutableStateOf(false) }
    // 切换对话期间顶栏 Haze 的退让开关（见 applyConversationChange 的崩溃史注释）：
    // true 时整条 Haze 链卸载、顶栏走静态底材；落库并绘制完成后再挂回
    var conversationHazeSuspended by remember { mutableStateOf(false) }
    // 在途的对话切换协程（单飞闸门）：退场途中连点两张卡只认第一张，避免两场协程
    // 交错把 Haze 提前挂回源子树重写窗口
    var conversationChangeJob by remember { mutableStateOf<Job?>(null) }
    // 删除对话的落库回流窗口：删除是唯一留在管理浮层内落库的对话操作——列表行消失
    // （删光为 N→0）与活动对话被删时的消息列整块换写都发生在窗口内，两层顶栏磨砂
    // 一起退让（崩溃史同 applyConversationChange / tombstone_05；机制见 HazeRetreatState）
    val deleteHazeRetreat = rememberHazeRetreat()
    // 「显示更早消息」的展开窗口：一次向消息列顶部补一批历史，属采样源的结构重写。
    // 按《AGENTS.md》的 Haze 规范（弹层在场期间采样源不得结构重写），展开与源卸载必须
    // 落同帧：forRewrite 同步置 suspended 后执行展开，两帧后再挂回（崩溃史同 tombstone_05）
    val historyRetreat = rememberHazeRetreat()
    // 发送 / 重试的退让窗口：发送会在消息列（Haze 采样源）尾部追加 user 消息与 assistant
    // 占位（空态→消息列、思考光场挂载也同帧落定）——按《AGENTS.md》的 Haze 规范，弹层在场
    // 期间被采样源不得结构重写：forCommit 同步置 suspended、退让保持到追加回流（onReflow）
    // 后再延两帧挂回，重写帧所有窗口零 Haze 节点（同 deleteHazeRetreat 的接线）
    val sendRetreat = rememberHazeRetreat()
    // 详情/编辑目标两态口径（同 TodoScreen 的 detail/edit）：id 是期望目标，mounted 是
    // 挂载快照（详情随仓库回流刷新，编辑表单只取一次初值）
    var detailTodoId by remember { mutableStateOf("") }
    var detailMounted by remember { mutableStateOf<Todo?>(null) }
    var editTodoId by remember { mutableStateOf("") }
    var editMounted by remember { mutableStateOf<Todo?>(null) }
    // 卡片侧滑互斥：同一时刻至多一张展开；返回键先收展开卡
    val swipeCoordinator = remember { SwipeCoordinator() }
    val chatScroll = remember { mutableStateOf<androidx.compose.foundation.ScrollState?>(null) }
    // 系统是否允许动画：关闭时气泡直接呈现、列表直接到底（不做位移与缓动）
    val animationsEnabled = rememberSystemAnimationsEnabled()
    // 发送落位请求：只在「用户主动发送」这一条路径上存在，播完即清。
    // 钉底与滚动都要靠它——布局先于 LaunchedEffect 执行，若不在布局阶段读它，
    // 新消息首帧就会被「发送中逐帧钉底」直接钉到底，滚动接住整段看不见。
    var sendEntrance by remember { mutableStateOf<SendEntrance?>(null) }
    // 上一次已响应的消息 id 序列：滚底 effect 也会被切对话/打开浮层/待办卡落位触发，
    // 只有「原列表原样延长」才算发送追加（判定见 isPureAppend）。初值留空，
    // 由滚底 effect 首跑时写入——避免根组合读 messagesState（会订阅每批流式发射）
    var lastMessageIds by remember { mutableStateOf<List<String>>(emptyList()) }

    // ——— 图片附件：相册选图 / 拍照（Photo Picker 无需权限；TakePicture 唤系统相机） ———

    val imageStore = aiChatRepository?.imageStore
    // 待发送图片附件（已导入的压缩副本文件名）：发送时随消息入流；浮层退场仍未发送则删副本
    val pendingImagesState = rememberSaveable { mutableStateOf(listOf<String>()) }
    // 拍照临时文件（TakePicture 的输出目标）：结果回来后导入压缩，无论成败即删
    var captureFile by remember { mutableStateOf<File?>(null) }
    // 全屏预览的已发送图片文件名（气泡缩略图点开）；null = 无预览
    var previewImageName by remember { mutableStateOf<String?>(null) }

    /** 相册多选导入：Photo Picker 的 URI 是临时授权，先导入压缩副本（IO），超额度截断 */
    fun importImages(uris: List<Uri>) {
        val store = imageStore ?: return
        val remaining = MaxImagesPerMessage - pendingImagesState.value.size
        if (remaining <= 0 || uris.isEmpty()) return
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                uris.take(remaining).mapNotNull { store.import(context, it) }
            }
            if (imported.isNotEmpty()) {
                pendingImagesState.value =
                    (pendingImagesState.value + imported).take(MaxImagesPerMessage)
            }
        }
    }

    /** 拍照结果导入：临时文件先压缩进副本库，导入完成即删（成败都删） */
    fun importCapturedImage(temp: File) {
        val store = imageStore ?: run {
            temp.delete()
            return
        }
        scope.launch {
            val imported = withContext(Dispatchers.IO) {
                store.import(context, Uri.fromFile(temp)).also { temp.delete() }
            }
            if (imported != null) {
                if (pendingImagesState.value.size < MaxImagesPerMessage) {
                    pendingImagesState.value =
                        (pendingImagesState.value + imported).take(MaxImagesPerMessage)
                } else {
                    // 额度满（理论上入口已拦住）：不留孤儿副本
                    withContext(Dispatchers.IO) { store.delete(imported) }
                }
            }
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MaxImagesPerMessage),
    ) { uris -> importImages(uris) }

    val cameraLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { captured ->
        val temp = captureFile
        captureFile = null
        if (temp != null) {
            if (captured) importCapturedImage(temp) else temp.delete()
        }
    }

    /** 相册选图入口：额度满不再拉起选择器 */
    fun launchGallery() {
        if (imageStore == null) return
        if (pendingImagesState.value.size >= MaxImagesPerMessage) return
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    /** 拍照入口：预建 cacheDir 临时文件，经 FileProvider 授权给系统相机写入 */
    fun startCapture() {
        if (imageStore == null) return
        if (pendingImagesState.value.size >= MaxImagesPerMessage) return
        val dir = File(context.cacheDir, CaptureDirName).apply { mkdirs() }
        // 上一次拍照没带回结果（拍照中途收浮层，结果回调不再执行）的残留临时文件顺手清掉
        dir.listFiles()?.forEach { it.delete() }
        val file = File(dir, "${UUID.randomUUID()}.jpg")
        captureFile = file
        cameraLauncher.launch(
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file),
        )
    }

    /** 移除一张待发送图片：引用与副本文件一起删（还没随消息落库，没有别的持有方） */
    fun removePendingImage(file: File) {
        val store = imageStore ?: return
        pendingImagesState.value = pendingImagesState.value - file.name
        scope.launch(Dispatchers.IO) { store.delete(file.name) }
    }

    /** 浮层退场收尾：未发送的待发送图片没有持有方了，副本一并删除 */
    fun clearPendingImages() {
        val stale = pendingImagesState.value
        if (stale.isEmpty()) return
        pendingImagesState.value = emptyList()
        val store = imageStore ?: return
        scope.launch(Dispatchers.IO) {
            stale.forEach { store.delete(it) }
        }
    }

    // ——— 系统分享草稿 ———

    // 分享只把图片与提示词送进输入栏，发送仍由用户确认；同一份草稿（id）只消费一次。
    // 输入栏已有用户草稿时另起一段提示词，不覆盖正在编辑的内容。
    LaunchedEffect(draft?.id) {
        val incoming = draft ?: return@LaunchedEffect
        if (incoming.prompt.isNotBlank()) {
            setInputText(
                when {
                    inputState.value.isBlank() -> incoming.prompt
                    else -> inputState.value.trimEnd() + "\n\n" + incoming.prompt
                },
            )
        }
        if (incoming.images.isNotEmpty()) {
            val existing = pendingImagesState.value
            val room = (MaxImagesPerMessage - existing.size).coerceAtLeast(0)
            val incomingImages = incoming.images.distinct()
            val accepted = incomingImages.filterNot { it in existing }.take(room)
            pendingImagesState.value = existing + accepted
            // 超出额度或已在输入栏里的副本没有新持有方：只删没被接住的那几张
            val rejected = incomingImages.filterNot { it in existing || it in accepted }
            val store = imageStore
            if (rejected.isNotEmpty() && store != null) {
                scope.launch(Dispatchers.IO) { rejected.forEach(store::delete) }
            }
        }
        onDraftConsumed(incoming.id)
    }

    // 返回键：编辑器 → 详情 → 展开的侧滑卡 → 先收输入键盘 → 收起对话浮层
    //（详情自身的返回拦截注册更晚，详情在场时由它先处理备注落盘，这里只兜底非详情场景）
    BackHandler(enabled = visible) {
        when {
            editTodoId != "" -> editTodoId = ""
            detailTodoId != "" -> detailTodoId = ""
            swipeCoordinator.activeKey != null -> swipeCoordinator.activeKey = null
            imeVisible -> keyboard?.hide()
            else -> onDismiss()
        }
    }

    // 主浮层由宿主外部收起（跳设置页等）时清掉管理浮层与详情/编辑目标：重开对话不会
    // 凭空弹回上次的浮层（挂载快照由各自 onDismissed 在退场结束后清理）
    LaunchedEffect(visible) {
        if (!visible) {
            conversationsVisible = false
            detailTodoId = ""
            editTodoId = ""
            swipeCoordinator.activeKey = null
        }
    }

    // 删光对话时自动收起管理浮层：列表空了无从管理，回到无对话态（入口点击不再有反应）。
    // key 取「是否为空」而非列表本身：流式增量刷新 conversations 不该反复重启本协程
    LaunchedEffect(hasConversations) {
        if (!hasConversations) conversationsVisible = false
    }

    // 删除对话的落库回流落定：重写帧仍在 deleteHazeRetreat 的退让窗口内，此处只推迟挂回。
    // snapshotFlow 只观察对话 id 序列：流式增量只改消息内容，不该每 50ms 重启一次
    LaunchedEffect(deleteHazeRetreat, conversationsState) {
        snapshotFlow { conversationsState.value.map { it.id } }
            .distinctUntilChanged()
            .collect { deleteHazeRetreat.onReflow() }
    }

    // 发送 / 重试退让的回流落定：scrollSignal 只在消息结构维度（条数、卡片计数）变化时
    // 翻转，追加或替换入列即触发 onReflow 再延两帧挂回（未处于退让窗口时为空操作）
    LaunchedEffect(sendRetreat, scrollSignal) {
        sendRetreat.onReflow()
    }

    // 离散事件滚底：新消息入列 / 待办卡落位 / 切换对话 / 浮层可见——等下一帧布局完成后滚一次。
    // 用户主动发送那一次改走短缓动「接住」新气泡（Motion.ChatScrollCatchMillis + Overlay）；
    // 其余路径（打开浮层、切对话、待办卡落位）保持原来的立即到底——它们没有「我刚发了一条」
    // 这个因果，缓动只会让页面看起来在自作主张地动。
    // 流式增量不走这里（见下方「流式钉底」），那一层不能动画化。
    LaunchedEffect(scrollSignal, activeConversationId, visible) {
        if (!visible) return@LaunchedEffect
        withFrameNanos { }
        val scroll = chatScroll.value
        val request = sendEntrance
        // 流式增量只改内容不改条数，这里天然不会被触发；切对话 / 删除是整体换写，追加判定为假
        val ids = messagesState.value.map { it.id }
        val appended = isPureAppend(lastMessageIds, ids)
        lastMessageIds = ids
        try {
            // 用户手势 / 惯性接管期间不滚：scrollTo 是 Default 优先级的挂起滚动，拖动期间
            // 会排队、等松手后再把列表拉到底——读感是「刚滑上去又弹回底部」。这次离散滚底
            // 直接作废即可：停到底部后由流式跟底或下一次离散事件恢复。
            if (scroll != null && !scroll.isScrollInProgress) {
                val catchUp = request != null && appended && request.atBottom && animationsEnabled &&
                    scroll.maxValue - scroll.value > with(density) { ScrollCatchMinSlop.roundToPx() }
                if (catchUp) {
                    scroll.animateScrollTo(
                        value = scroll.maxValue,
                        animationSpec = tween(
                            durationMillis = Motion.ChatScrollCatchMillis,
                            easing = Motion.Overlay,
                        ),
                    )
                    // 动画目标固定在启动时的 maxValue；动画期间内容若继续增长，剩余差值
                    // 交给流式平滑跟底逐帧补齐——这里不能再硬 scrollTo，否则会把「回复正在
                    // 快速出字」的那段积压在一帧内拉完，读感就是卡片突然变长后猛地闪现上移
                } else {
                    scroll.scrollTo(scroll.maxValue)
                }
            }
        } finally {
            // 只在「确实发生了追加」这一趟消费请求：新对话的首条消息会先建对话、把消息列
            // 清空一次，那次状态更新可能单独占一帧，此时清掉请求会把紧随其后的真追加掐掉。
            // 没被消费的请求由超时兜底清。
            if (appended) sendEntrance = null
        }
    }

    // 发送请求的兜底清理：收起浮层即失效（重开时列表可能整块换写，不能留旧请求）；
    // 超时兜底另管「迟迟没有消息入列」的路径——正常路径由滚底 effect 消费后清掉。
    // 不按 activeConversationId 清：新对话的首条消息会先建对话再追加消息，两次状态更新
    // 可能落在两帧里，按 id 清会把这次发送的落位半路掐掉。
    LaunchedEffect(visible) {
        if (!visible) sendEntrance = null
    }
    LaunchedEffect(sendEntrance) {
        if (sendEntrance != null) {
            delay(SendEntranceTimeoutMillis)
            sendEntrance = null
        }
    }
    // ——— 键盘弹起时消息列表跟随 ———
    // 输入栏在钉底槽里，不在内容列 ImeScrollTracker 的作用域内：键盘弹起时尾部余量逐帧
    // 增长，但 ScrollState 不会自己动，末条消息因此滑进键盘区。这里只在「弹起前就在底部」
    // 时跟随——正在翻历史的用户不该被拽走。
    val chatScrollState = chatScroll.value
    var chatAtBottomBeforeIme by remember { mutableStateOf(true) }
    // 键盘未弹起期间持续记录底部状态，供弹起那一帧取用（弹起后冻结，避免被自身补偿改写）
    LaunchedEffect(chatScrollState, imeVisible, visible) {
        val scroll = chatScrollState ?: return@LaunchedEffect
        if (!visible || imeVisible) return@LaunchedEffect
        val slopPx = with(density) { SendAtBottomSlop.roundToPx() }
        snapshotFlow { scroll.maxValue - scroll.value }.collect { gap ->
            chatAtBottomBeforeIme = gap <= slopPx
        }
    }
    // 弹起动画期间尾部余量逐帧增长：逐帧钉到新的 maxValue，内容随输入栏一起上移。
    // 跟随窗口取 IME 动画量级（600ms）而不是「连续 N 帧不变」：动画起止段可能连续几帧
    // 高度相同，按稳定帧收手会提前退出；窗口内用户一开始拖动就把控制权交还。
    // 收起不需要另做动画：尾部余量收缩把 maxValue 压小，停在底部的滚动值会被
    // ScrollState 自动钳制，内容随输入栏一起回落。
    LaunchedEffect(chatScrollState, imeVisible, visible) {
        val scroll = chatScrollState ?: return@LaunchedEffect
        if (!visible || !imeVisible || !chatAtBottomBeforeIme) return@LaunchedEffect
        val startNanos = withFrameNanos { it }
        while (withFrameNanos { it } - startNanos < ImeFollowWindowMillis * 1_000_000L) {
            if (scroll.isScrollInProgress) return@LaunchedEffect
            val max = scroll.maxValue
            if (max != scroll.value) scroll.scrollTo(max)
        }
    }

    // 流式钉底（平滑跟随）：内容高度在布局阶段写回 ScrollState.maxValue，这里每帧把滚动
    // 位置向 maxValue 逼近，而不是一帧内瞬移。瞬移会把「一个 chunk 带来的整段高度」直接
    // 读成一次上跳——回复/思考很快时，卡片先突然变长、再猛地闪上去了。按帧逼近后同样的
    // 高度增量会被摊成几帧的平滑上移；流结束或中途停顿时也能在几帧内收敛到底。
    // 用户手势/惯性接管（用户上滑读历史）即停止跟随，回到底部后自动恢复；发送接住动画
    // 期间让位，不抢它的目标值。
    val currentSendEntrance by rememberUpdatedState(sendEntrance)
    val streamFollow = remember { StreamFollowState() }
    LaunchedEffect(chatScrollState, visible, sending) {
        val scroll = chatScrollState ?: return@LaunchedEffect
        if (!visible) {
            // 收起浮层期间不跟；重开时由 visible 的离散滚底直接到底
            streamFollow.settleNeeded = false
            return@LaunchedEffect
        }
        val slopPx = with(density) { SendAtBottomSlop.roundToPx() }
        val maxStepPx = with(density) { StreamFollowMaxStep.roundToPx() }
        fun easeStep() {
            val gap = scroll.maxValue - scroll.value
            if (gap <= 0) return
            val step = if (gap <= 1) {
                gap
            } else {
                minOf(maxStepPx, (gap * StreamFollowFraction).toInt().coerceAtLeast(1))
            }
            scroll.dispatchRawDelta(step.toFloat())
        }

        if (!sending) {
            // 回复收尾：最后一批内容的尺寸 tween 可能还有一小段尾巴（maxValue 还在长），
            // 继续跟几帧到底；用户已上滑读历史时不打扰
            if (!streamFollow.settleNeeded || !streamFollow.following ||
                scroll.isScrollInProgress
            ) {
                streamFollow.settleNeeded = false
                return@LaunchedEffect
            }
            val start = withFrameNanos { it }
            while (withFrameNanos { it } - start < StreamFollowSettleMillis * 1_000_000L) {
                if (scroll.isScrollInProgress) break
                val gap = scroll.maxValue - scroll.value
                if (gap <= 0) break
                easeStep()
            }
            streamFollow.settleNeeded = false
            return@LaunchedEffect
        }

        streamFollow.settleNeeded = true
        streamFollow.following = true
        var userTookOver = false
        var scrollingFrames = 0
        while (true) {
            withFrameNanos { }
            val sendCatchUp = currentSendEntrance?.atBottom == true
            if (scroll.isScrollInProgress) {
                // 发送接住动画也是「滚动进行中」，但由程序发起，不算用户接管。
                // 非动画的 scrollTo 只占同一帧，连续两帧仍在滚动才认成手势/惯性。
                if (!sendCatchUp && ++scrollingFrames >= 2) userTookOver = true
                continue
            }
            scrollingFrames = 0
            if (userTookOver) {
                // 手势/惯性结束：停在底部才继续跟随，否则把控制权交还用户
                streamFollow.following = scroll.maxValue - scroll.value <= slopPx
                userTookOver = false
            }
            if (!streamFollow.following) {
                // 用户自己回到底部后恢复跟随
                if (scroll.maxValue - scroll.value <= slopPx) {
                    streamFollow.following = true
                } else {
                    continue
                }
            }
            if (sendCatchUp) continue
            easeStep()
        }
    }

    // ——— 动作集合 ———

    // 「显示更早消息」已展开的批次数（按对话重置）：每批 = MessageWindowStep 条
    var earlierBatches by remember(activeConversationId) { mutableIntStateOf(0) }

    /**
     * 展开一批更早消息，并把视口锚回展开前的那条：新增内容在顶部，若只增大窗口，
     * ScrollState 的数值不变会把视口留在新内容的开头（观感是往回跳一批）。等布局把
     * 新增高度写进 maxValue 后，把滚动值加上这段高度，用户当前读的那条保持不动。
     *
     * 展开属消息列（Haze 采样源）的结构重写，按《AGENTS.md》的 Haze 规范经
     * [historyRetreat] 让源与重写落同帧，两帧后再挂回。
     */
    fun loadEarlierMessages() {
        val scroll = chatScroll.value ?: return
        if (scroll.isScrollInProgress) return
        val beforeMax = scroll.maxValue
        historyRetreat.forRewrite { earlierBatches += 1 }
        scope.launch {
            // 两帧：第一帧完成重组与测量，第二帧 maxValue 已稳定
            withFrameNanos { }
            withFrameNanos { }
            val added = scroll.maxValue - beforeMax
            if (added > 0 && !scroll.isScrollInProgress) {
                scroll.scrollTo((scroll.value + added).coerceAtMost(scroll.maxValue))
            }
        }
    }

    fun sendMessage(text: String) {
        val repository = aiChatRepository ?: return
        if (sending) return
        if (text.isBlank() && pendingImagesState.value.isEmpty()) return
        val images = pendingImagesState.value
        // 落位请求必须在清空输入、仓库追加之前定：atBottom 读的是「用户按下发送那一刻」
        // 的滚动位置，消息入列之后再读已经不是同一件事了
        val scroll = chatScroll.value
        sendEntrance = SendEntrance(
            atBottom = scroll != null &&
                scroll.maxValue - scroll.value <= with(density) { SendAtBottomSlop.roundToPx() },
            sentAtMillis = System.currentTimeMillis(),
        )
        // 发送受理会在消息列（Haze 采样源）尾部追加消息：退让窗口覆盖到追加回流落定
        // （forCommit 等 onReflow；未受理时没有结构变化，立即走回流收尾挂回）
        var acceptance: SendAcceptance? = null
        sendRetreat.forCommit {
            acceptance = repository.sendInBackground(text, images)
        }
        // 只在仓库受理后才清空输入与待发图片：Busy / 未配置时草稿必须保留
        when (val result = acceptance) {
            is SendAcceptance.Accepted -> {
                setInputText("")
                // 图片随消息发出：文件名已由仓库随 user 消息持有，预览条清空但**不删副本**
                pendingImagesState.value = emptyList()
                keyboard?.hide()
            }
            SendAcceptance.Busy -> {
                scope.launch { sendRetreat.onReflow() }
                // 闸门占用时给一次轻提示，不静默吞掉用户输入
                AppToasts.show(context, sendBusyMessage)
                keyboard?.hide()
            }
            SendAcceptance.NotConfigured -> {
                scope.launch { sendRetreat.onReflow() }
                onOpenSettings()
            }
            null -> scope.launch { sendRetreat.onReflow() }
        }
    }

    fun stopSending() {
        aiChatRepository?.cancelSending()
    }

    fun retryLast() {
        val repository = aiChatRepository ?: return
        // 重试会摘掉尾部 assistant 并追加新占位：与发送同属采样源尾部结构重写，走同一退让窗口
        sendRetreat.forCommit { repository.retryInBackground() }
    }

    // ——— 对话管理（「所有对话」浮层的回调，执行在仓库、浮层随回流关闭） ———

    /** 打开管理浮层：没有对话时不响应（按钮可点但无反应，见顶栏 KDoc） */
    fun openConversations() {
        if (!hasConversations) return
        keyboard?.hide()
        conversationsVisible = true
    }

    /**
     * 对话切换的落库收口：**即时落仓库**（管理浮层同步收起、退场动画照播，切换不再
     * 等退场播完）。Haze 退让窗口收窄为「源子树重写的前后各两帧」：
     *
     * 崩溃史（tombstone_05，2026-11-07 03:39）：消息列是 Haze 采样源，切换对话时内容
     * 从长列表塌缩成空态——源子树在同一帧被整块重写，Haze 2 的 source fallback 会构建
     * 自引用 RenderNode，RenderThread 在 prepareTreeImpl 无限递归、栈溢出（tombstone 的
     * 512 帧全是 libhwui 同一段递归）。消费方（顶栏磨砂——「浮层顶栏模糊」开关开启时）
     * 与消息列没有祖先 hazeSource，Behind 采样修复覆盖不到这条路径，故在此显式退让：
     * 落库前先等两帧，让整条 Haze 链（hazeEnabled=false：内容列不挂采样源、钉底槽不下发
     * 状态；顶栏磨砂随之退回渐变遮罩）卸载并完整绘制一帧，源子树重写才落在零
     * Haze 节点的帧上；落库后再等两帧——重组
     * 与绘制都走完——才挂回。稳态磨砂与其余浮层不受影响。
     *
     * 单飞：上一场切换在途时忽略再次点选（浮层已在退场，连点只认第一张），避免两场
     * 协程交错在前一场挂回 Haze 时后一场还在重写源子树。
     */
    fun applyConversationChange(block: suspend () -> Unit) {
        if (conversationChangeJob?.isActive == true) return
        conversationHazeSuspended = true
        conversationsVisible = false
        conversationChangeJob = scope.launch {
            try {
                // 前两帧：Haze 链卸载并完整绘制一帧，源子树重写与卸载不同帧
                withFrameNanos { }
                withFrameNanos { }
                block()
                // 崩溃发生在 RenderThread 准备新内容那一帧渲染树的阶段：源节点要在
                // 落库后的重组与绘制都走完之后才允许挂回
                withFrameNanos { }
                withFrameNanos { }
            } finally {
                conversationHazeSuspended = false
            }
        }
    }

    /**
     * 新建对话：即时落仓库（管理浮层同步收起、退场动画照播）——新对话为空态，
     * 发首条消息时由仓库自动命名
     */
    fun createConversation() {
        val repository = aiChatRepository ?: return
        applyConversationChange { repository.createConversation() }
    }

    /** 切换对话：即时落仓库（管理浮层同步收起），退场期间高亮已切到新对话 */
    fun switchConversation(id: String) {
        val repository = aiChatRepository ?: return
        applyConversationChange { repository.switchConversation(id) }
    }

    /**
     * 删除对话：留在管理浮层，列表随仓库回流更新（删光由 LaunchedEffect 收起浮层）。
     * 删除活动对话时消息列也会整块换写（tombstone_05 同型源重写），落库窗口内两层顶栏
     * Haze 退让（机制见 HazeRetreatState），回流落定后再等两帧自动挂回。
     */
    fun deleteConversation(id: String) {
        val repository = aiChatRepository ?: return
        deleteHazeRetreat.forCommit {
            scope.launch {
                repository.deleteConversation(id)
            }
        }
    }

    // 分组整表写回（编辑器里选分组浮层的「新建」用），与 DayScreen 的 commitGroups 同规格
    val commitGroups: (List<TodoGroup>, Map<String, String>) -> Unit = { newGroups, renames ->
        val repository = todoRepository
        if (repository != null) {
            scope.launch {
                if (repository.setGroups(newGroups, renames) is TodoOpResult.Err) {
                    AppToasts.show(context, saveFailedMessage)
                }
            }
        }
    }

    // ——— 待办动作（与待办页同一套仓库 API） ———

    fun openTodo(todo: Todo) {
        detailMounted = todo
        detailTodoId = todo.id
    }

    fun deleteTodo(todo: Todo) {
        val repository = todoRepository ?: return
        scope.launch {
            if (repository.removeTodo(todo.id) is TodoOpResult.Err) {
                AppToasts.show(context, saveFailedMessage)
            }
        }
    }

    fun toggleCompleted(todo: Todo, completed: Boolean) {
        val repository = todoRepository ?: return
        scope.launch {
            if (repository.setCompleted(todo.id, completed) is TodoOpResult.Err) {
                AppToasts.show(context, saveFailedMessage)
            }
        }
    }

    OverlaySheet(
        // 标题置空：对话浮层不显示顶栏标题，只保留左右两颗胶囊
        title = "",
        // 左上「对话」= 打开「所有对话」管理浮层；没有对话时按钮保持可点、点击无反应。
        // 配色与右上「关闭」胶囊同款（白底深色字），不再用确认默认的蓝底白字
        confirmLabel = stringResource(R.string.ai_sheet_chat),
        confirmIcon = FreshIcons.AddCircle,
        confirmContainerColor = MaterialTheme.colorScheme.surface,
        confirmContentColor = MaterialTheme.colorScheme.onSurface,
        onConfirm = ::openConversations,
        // 右上「关闭」：白胶囊深色 ✕，点击即收起浮层（与其它浮层顶栏关闭同一颗胶囊）
        rightAction = SheetTopAction(
            label = stringResource(R.string.ai_sheet_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        visible = visible,
        onDismiss = onDismiss,
        onDismissed = {
            // 退场播完才清：未发送的待发送图片副本删掉，不留孤儿文件
            clearPendingImages()
            onDismissed()
        },
        // 管理浮层/详情/编辑浮层叠上来时本层缩小后退
        covered = conversationsVisible || detailTodoId != "" || editTodoId != "",
        onScrollStateReady = { chatScroll.value = it },
        bottomScrim = false,
        // 空态（未配置 / 无消息）里内容列没有输入框：不参与键盘让位——键盘弹起时尾部
        // 不再撑出 IME 余量（否则空态可被拖进一大片空白）。滚动容器与橡皮筋过滚动仍由
        // OverlaySheet 正常提供，不受本开关影响。有消息时恢复 ContentScroll 的输入框让位。
        imeBehavior = if (!hasMessages) {
            SheetImeBehavior.IgnoreIme
        } else {
            SheetImeBehavior.ContentScroll
        },
        // 切换 / 删除对话、发送 / 重试、「显示更早消息」展开的落库与绘制窗口内整条 Haze 链退让
        // （崩溃史见 applyConversationChange 与 deleteConversation）；平时保持挂载，稳态磨砂不变
        hazeEnabled = !conversationHazeSuspended && !deleteHazeRetreat.suspended &&
            !historyRetreat.suspended && !sendRetreat.suspended,
        // 崩溃与修复史（ec9fa71 退让 → f958dbb 改 Behind → 本次再复现）：消息列是采样源，
        // 切换对话时内容从长列表塌缩成空态、流式期间逐字重写——「内容结构频繁重写采样源」
        // 曾触发 RenderThread SIGSEGV（切换到空对话必崩）。All→Behind 修复了效果位于源子树
        // 内的路径，但消费方（顶栏磨砂、跨 Popup 窗口的钉底槽弹出菜单）与消息列没有祖先
        // hazeSource，切换对话那一帧源子树整块重写仍可能构建自引用 RenderNode
        // （tombstone_05，2026-11-07 03:39，prepareTreeImpl 512 帧递归栈溢出）。折中方案：
        // 切换落库/绘制窗口内由 conversationHazeSuspended 让整条链退让（零采样/效果节点），
        // 落定后挂回——稳态磨砂保留；退让期间顶栏磨砂退回渐变遮罩。
        // 光场与输入栏玻璃走 Haze 的同一状态：退让期间一并零节点，不受影响。
        // 思考光场：整卡背景层（Surface 之上、消息列与顶栏之下），只在发送期间绘制。
        // 本层把 OverlaySheet 下发的卡片采样状态挂成第二个 hazeSource（只录光斑、
        // 不录底色），与内容列按 z 序合成后供输入栏 / 模型胶囊的玻璃采样。
        backgroundContent = {
            val cardHazeState = LocalOverlayContentHazeState.current
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(
                        if (materialActive && cardHazeState != null) {
                            Modifier.hazeSource(cardHazeState)
                        } else {
                            Modifier
                        },
                    ),
            ) {
                AiThinkingAurora(
                    // 只在思考 / 回答期间出现：整片淡入并缓慢游走、轮换配色，结束后
                    // 下沉淡出并停掉帧循环；收起浮层同样触发退场
                    active = visible && sending,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        },
        bottomContent = {
            // 与顶栏、光场同源的 Haze 采样状态：既喂附件 / 模型菜单的磨砂，
            // 也喂输入栏与胶囊的玻璃底材（同一状态 = 内容列 + 光场两个源）
            val bottomHazeState = LocalOverlayBottomHazeState.current
            // 模型胶囊只要有可展示的模型就出现（单模型也显示，点开菜单只有一个已选项），
            // 让「当前用的哪个模型」始终可见；思考强度胶囊仍只在该模型配置了多个推理等级
            // 时出现，与模型胶囊同排
            val modelOptions = activeConnection.modelOptions
            val showModelChip = configured && modelOptions.isNotEmpty()
            val reasoningConfig = activeConnection.modelConfig(activeConnection.model)
            val reasoningLevels = reasoningConfig.reasoningLevels
            val showReasoningChip = configured && reasoningLevels.size > 1
            // 始终思考的模型族首档不是「关」：胶囊文案整体后移一位
            val reasoningOffSupported = AiProviderPresets.thinkingControlFor(
                activeConnection.providerId,
                activeConnection.model,
            ).supportsOff
            val showChipRow = showModelChip || showReasoningChip
            val chipBlockHeight = if (showChipRow) {
                ModelSwitchChipHeight + ModelSwitchChipGap
            } else {
                0.dp
            }
            // 底部渐隐遮罩：整段只有渐隐、没有实心段，高度比槽本身略高一点；
            // 用 drawBehind 向上溢出绘制，槽的测量高度与输入栏布局保持不变，
            // 输入框与胶囊落在渐隐段里，槽顶以上的部分盖在消息列尾部让文字更早淡出。
            // 底部遮罩最大 0.6f：保留部分光场颜色，文字仍柔和淡出；起始段走平滑曲线
            val scrimColor = MaterialTheme.colorScheme.background
            val scrimExtendPx = with(density) { BottomScrimExtend.toPx() }
            val scrimStops = remember(scrimColor) { bottomScrimStops(scrimColor) }
            // 思考期间（光场出现）底部渐隐遮罩淡出、思考结束后淡回：与光场进场 / 退场
            // 共用同一套时长与缓动，两者同帧衔接；系统关闭动画时直接切换
            val thinking = visible && sending
            val scrimAlpha by animateFloatAsState(
                targetValue = if (thinking) 0f else 1f,
                animationSpec = if (animationsEnabled) {
                    tween(
                        durationMillis = if (thinking) {
                            Motion.AiAuroraEnterMillis
                        } else {
                            Motion.AiAuroraExitMillis
                        },
                        easing = if (thinking) Motion.Decelerate else Motion.Accelerate,
                    )
                } else {
                    snap()
                },
                label = "aiBottomScrimAlpha",
            )
            // 钉底输入栏：光场在整卡背景层，这里只负责底部渐隐 + 输入栏/模型胶囊。
            // inset 消费顺序：底部导航栏让位先吃掉小白条，imePadding 补键盘高出
            // 导航栏的部分；整个槽随键盘上移。
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    // 消息向输入栏后方淡出：平滑渐隐，最底部叠 60% 底色；思考时整段淡出
                    .drawBehind {
                        if (scrimAlpha <= 0f) return@drawBehind
                        drawRect(
                            brush = Brush.verticalGradient(
                                colorStops = scrimStops,
                                startY = -scrimExtendPx,
                                endY = size.height,
                            ),
                            topLeft = Offset(0f, -scrimExtendPx),
                            size = Size(size.width, size.height + scrimExtendPx),
                            alpha = scrimAlpha,
                        )
                    },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(LocalNavigationBarInsets.current)
                        .imePadding()
                        .padding(top = BottomSlotTopPadding, bottom = BottomSlotBottomPadding)
                        .padding(horizontal = PageHorizontalSpacing),
                ) {
                    // 输入栏上方留出消息尾部安全区；胶囊行占用的高度从这段头寸里扣：
                    // 钉底槽总高度不变，消息列末尾留白（Spacer(AuroraHeadroom)）不用
                    // 跟着胶囊显示/隐藏变化
                    Spacer(Modifier.height(AuroraHeadroom - chipBlockHeight))
                    if (showChipRow) {
                        Row(horizontalArrangement = Arrangement.spacedBy(SwitchChipSpacing)) {
                            if (showModelChip) {
                                AiModelSwitchChip(
                                    models = modelOptions,
                                    currentModel = activeConnection.model,
                                    // 发送中禁用：回答期间不切模型，避免「这条回复用的哪个模型」歧义
                                    enabled = !sending,
                                    hazeState = bottomHazeState,
                                    // 与输入栏同源的玻璃采样状态（内容列 + 光球）：
                                    // 玻璃关闭 / API<31 时回退实心 surface 底
                                    glassState = bottomHazeState,
                                    onSwitch = { model ->
                                        scope.launch {
                                            val repository = aiChatRepository
                                            if (repository == null || !repository.switchModel(model)) {
                                                AppToasts.show(context, aiSaveFailedMessage)
                                            }
                                        }
                                    },
                                )
                            }
                            if (showReasoningChip) {
                                AiReasoningSwitchChip(
                                    levels = reasoningLevels,
                                    currentLevel = reasoningConfig.reasoningLevel,
                                    // 发送中禁用：回答期间不切强度，避免这条回复的思考档位歧义
                                    enabled = !sending,
                                    hazeState = bottomHazeState,
                                    glassState = bottomHazeState,
                                    offSupported = reasoningOffSupported,
                                    onSwitch = { level ->
                                        scope.launch {
                                            val repository = aiChatRepository
                                            if (repository == null || !repository.setReasoningLevel(level)) {
                                                AppToasts.show(context, aiSaveFailedMessage)
                                            }
                                        }
                                    },
                                )
                            }
                        }
                        Spacer(Modifier.height(ModelSwitchChipGap))
                    }
                    // 输入状态由本叶子读取：键入只重组输入栏，不失效整个对话浮层
                    AiChatComposer(
                        inputText = inputState,
                        onInputChange = ::setInputText,
                        pendingImagesState = pendingImagesState,
                        imageStore = imageStore,
                        sending = sending,
                        enabled = configured,
                        onSend = ::sendMessage,
                        onStop = ::stopSending,
                        onTakePhoto = ::startCapture,
                        onAddImage = ::launchGallery,
                        onRemoveImage = ::removePendingImage,
                        hazeState = bottomHazeState,
                    )
                }
            }
        },
    ) {
        when {
            aiChatRepository == null -> AiChatLoadingState()
            !configured -> AiChatEmptyArea { lift ->
                AiChatNotConfigured(onOpenSettings = onOpenSettings, modifier = lift)
            }
            !hasMessages -> AiChatEmptyArea { lift ->
                AiChatEmptyState(modifier = lift)
            }
            else -> AiChatMessageList(
                messagesState = messagesState,
                // 渲染窗口的身份与已展开批次：切对话重置窗口，展开由宿主包 Haze 退让
                conversationId = activeConversationId,
                earlierBatches = earlierBatches,
                onLoadEarlier = ::loadEarlierMessages,
                sending = sending,
                sendEntrance = sendEntrance,
                lastError = lastError,
                todosState = todosState,
                tagColors = tagColors,
                imageStore = imageStore,
                swipeCoordinator = swipeCoordinator,
                changesApplyingMessageId = changesApplyingMessageId,
                completionUndoingMessageId = completionUndoingMessageId,
                lifecycleUndoingMessageId = lifecycleUndoingMessageId,
                onImageClick = { name -> previewImageName = name },
                onOpenTodo = ::openTodo,
                onDeleteTodo = ::deleteTodo,
                onToggleCompleted = ::toggleCompleted,
                onApplyChanges = { id ->
                    if (!aiChatRepository.applyTodoChangesInBackground(id)) {
                        AppToasts.show(context, actionBusyMessage)
                    }
                },
                onDismissChanges = { id -> aiChatRepository.dismissTodoChanges(id) },
                onUndoCompletion = { id, index ->
                    if (!aiChatRepository.undoTodoCompletionInBackground(id, index)) {
                        AppToasts.show(context, actionBusyMessage)
                    }
                },
                onUndoLifecycle = { id, index ->
                    if (!aiChatRepository.undoTodoLifecycleInBackground(id, index)) {
                        AppToasts.show(context, actionBusyMessage)
                    }
                },
                onRetry = ::retryLast,
                onDismissError = { aiChatRepository?.dismissError() },
            )
        }
        // 输入栏上方留出尾部安全区：滚动内容末尾补同样高度，
        // 自动滚底时最后一条消息停在输入栏上方，不被底部渐隐带盖住
        Spacer(Modifier.height(AuroraHeadroom))
    }

    // ——— 已发送图片的全屏预览：气泡缩略图点开，点任意处关闭 ———
    previewImageName?.takeIf { imageStore != null }?.let { name ->
        Dialog(
            onDismissRequest = { previewImageName = null },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                    ) { previewImageName = null },
                contentAlignment = Alignment.Center,
            ) {
                AsyncImage(
                    model = imageStore?.file(name),
                    contentDescription = stringResource(R.string.cd_ai_image_preview),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }

    // ——— 「所有对话」管理浮层：左上「对话」胶囊唤起，交互同切换课表浮层 ———
    // 挂载在主浮层之后：画到其上、BackHandler 后注册先收到（返回键先收管理层）。
    // visible 叠加宿主 visible：主浮层收起时管理浮层一并退场，不留孤儿浮层
    if (conversationsVisible) conversationsMounted = true
    if (conversationsMounted) {
        AiConversationsSheet(
            visible = visible && conversationsVisible,
            onDismissed = { conversationsMounted = false },
            conversationsState = conversationsState,
            activeConversationId = activeConversationId,
            onCreate = ::createConversation,
            onDismiss = { conversationsVisible = false },
            onSwitch = ::switchConversation,
            onDelete = ::deleteConversation,
            // 删除落库窗口内管理浮层同样退让：它自己的列表也是采样源（行消失 / 删光 N→0）
            hazeEnabled = !deleteHazeRetreat.suspended,
            // 详情/编辑浮层盖上来时缩小后退（与管理浮层互斥的路径，防御性接线同主浮层）
            covered = detailTodoId != "" || editTodoId != "",
        )
    }

    // ——— 待办详情浮层：点击 AI 创建的卡片唤起，接线同待办页 ———
    // 目标只按 id 投影：未打开（空目标）恒为 null，任意待办变化都不触发根重组；
    // 打开后只有这条待办自身变化（或被删除）才让根函数重组
    val detailEntry by remember(detailTodoId, todosState) {
        derivedStateOf {
            if (detailTodoId.isEmpty()) {
                null
            } else {
                todosState.value.firstOrNull { it.id == detailTodoId }
            }
        }
    }
    if (detailEntry != null) detailMounted = detailEntry
    detailMounted?.let { detail ->
        val repository = todoRepository
        val attachmentOpener = rememberTodoAttachmentOpener(
            todoId = detail.id,
            repository = repository,
            onOpenFailed = { AppToasts.show(context, attachmentOpenFailedMessage) },
            onDownloadFailed = { AppToasts.show(context, attachmentDownloadFailedMessage) },
        )
        key(detail.id) {
            TodoDetailSheet(
                // 主浮层收起时详情一并退场（宿主外部关闭不会留下孤儿浮层）
                visible = visible && detailEntry != null,
                covered = editTodoId != "",
                todo = detail,
                tagColors = tagColors,
                occurrenceDate = null,
                onDismiss = { detailTodoId = "" },
                onDismissed = { detailMounted = null },
                onNoteSave = { note ->
                    val cleaned = note.trim()
                    if (repository != null && cleaned != detail.note) {
                        scope.launch {
                            if (repository.updateTodo(detail.copy(note = cleaned)) is TodoOpResult.Err) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onEdit = { latest ->
                    editMounted = latest
                    editTodoId = latest.id
                },
                onStepAdd = { title ->
                    if (repository != null) {
                        scope.launch {
                            if (repository.addStep(detail.id, title) is TodoOpResult.Err) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onStepToggle = { stepId, done ->
                    if (repository != null) {
                        scope.launch {
                            if (repository.setStepDone(detail.id, stepId, done) is TodoOpResult.Err) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onStepDelete = { stepId ->
                    if (repository != null) {
                        scope.launch {
                            when (repository.removeStep(detail.id, stepId)) {
                                TodoOpResult.Ok -> AppToasts.show(context, stepDeletedMessage)
                                is TodoOpResult.Err -> AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                // 附件：多选 URI 交仓库复制并落库；点击本机附件直接打开，同步附件先下载
                // 再打开；长按菜单删除仅本机附件，落库后清理文件（AI 浮层仓库未装配时全部跳过）
                onAttachmentsAdd = { uris ->
                    if (repository != null) {
                        scope.launch {
                            val sources = todoAttachmentSources(context, uris)
                            if (sources.isNotEmpty() &&
                                repository.addAttachments(detail.id, sources) is TodoOpResult.Err
                            ) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onAttachmentOpen = attachmentOpener.open,
                onAttachmentDelete = { attachmentId ->
                    if (repository != null) {
                        scope.launch {
                            when (repository.removeAttachment(detail.id, attachmentId)) {
                                TodoOpResult.Ok -> AppToasts.show(context, attachmentDeletedMessage)
                                is TodoOpResult.Err -> AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onOccurrenceCompletedChange = { date, completed ->
                    if (repository != null) {
                        scope.launch {
                            if (repository.setOccurrenceCompleted(detail.id, date, completed) is TodoOpResult.Err) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                // 置顶开关（详情菜单项）：落库后待办移入/移出「已置顶」组，本浮层菜单
                // 文案随仓库回流自动切换；AI 浮层仓库未装配时跳过
                onPinToggle = { pinned ->
                    if (repository != null) {
                        scope.launch {
                            when (repository.setPinned(detail.id, pinned)) {
                                TodoOpResult.Ok ->
                                    AppToasts.show(context, if (pinned) todoPinnedMessage else todoUnpinnedMessage)
                                is TodoOpResult.Err -> AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onCountdownToggle = { enabled ->
                    if (repository != null) {
                        scope.launch {
                            if (repository.setCountdown(detail.id, enabled) is TodoOpResult.Err) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                onArchive = {
                    if (repository != null) {
                        scope.launch {
                            when (repository.archiveTodo(detail.id)) {
                                TodoOpResult.Ok -> {
                                    detailTodoId = ""
                                    AppToasts.show(context, archivedMessage)
                                }
                                is TodoOpResult.Err -> AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    }
                },
                // AI 浮层没有日历权限/账户选择编排上下文：菜单项置灰，不提供假入口
                calendarAvailable = false,
                onAddToCalendar = {},
                // 「添加到闹钟」只拉起系统时钟（无需权限/编排上下文），AI 浮层照常可用
                onAddToAlarm = { addToAlarm(detail) },
            )
        }
        LoadingOverlay(
            visible = attachmentOpener.downloading,
            message = attachmentDownloadingMessage,
        )
    }

    // ——— 待办编辑浮层：预填的 NewTodoSheet，叠在详情/对话之上 ———
    // 全量待办/分组在宿主叶子内读取（编辑浮层关闭时零订阅），不牵动对话浮层根作用域
    AiChatTodoEditHost(
        visible = visible,
        editTodoId = editTodoId,
        editMounted = editMounted,
        todosState = todosState,
        groupsState = groupsState,
        tagRepository = tagRepository,
        scheduleRepository = scheduleRepository,
        onGroupsChange = commitGroups,
        onDismiss = { editTodoId = "" },
        onDismissed = { editMounted = null },
        onConfirm = { todo ->
            val repository = todoRepository
            if (repository != null) {
                scope.launch {
                    when (repository.updateTodo(todo)) {
                        TodoOpResult.Ok -> editTodoId = ""
                        is TodoOpResult.Err -> AppToasts.show(context, saveFailedMessage)
                    }
                }
            }
        },
        onDelete = { todo ->
            val repository = todoRepository
            if (repository != null) {
                scope.launch {
                    when (repository.removeTodo(todo.id)) {
                        TodoOpResult.Ok -> {
                            editTodoId = ""
                            detailTodoId = ""
                        }
                        is TodoOpResult.Err -> AppToasts.show(context, saveFailedMessage)
                    }
                }
            }
        },
    )
}

/**
 * 待办编辑浮层宿主：NewTodoSheet 需要全量待办与分组（编辑器里的分组浮层 / 冲突校验），
 * 读取收在本叶子——待办流变化只重组编辑浮层，不牵动对话浮层根作用域；未打开时零订阅。
 */
@Composable
private fun AiChatTodoEditHost(
    visible: Boolean,
    editTodoId: String,
    editMounted: Todo?,
    todosState: State<List<Todo>>,
    groupsState: State<List<TodoGroup>>,
    tagRepository: TagRepository?,
    scheduleRepository: ScheduleRepository?,
    onGroupsChange: (List<TodoGroup>, Map<String, String>) -> Unit,
    onConfirm: (Todo) -> Unit,
    onDelete: (Todo) -> Unit,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
) {
    val initial = editMounted ?: return
    // 编辑目标只按 id 投影：其它待办变化不重组本浮层
    val editEntry by remember(editTodoId, todosState) {
        derivedStateOf {
            if (editTodoId.isEmpty()) {
                null
            } else {
                todosState.value.firstOrNull { it.id == editTodoId }
            }
        }
    }
    key(initial.id) {
        NewTodoSheet(
            // 主浮层收起时编辑浮层一并退场（同详情浮层）
            visible = visible && editEntry != null,
            onDismissed = onDismissed,
            onDismiss = onDismiss,
            tagRepository = tagRepository,
            scheduleRepository = scheduleRepository,
            groups = groupsState.value,
            todos = todosState.value,
            onGroupsChange = onGroupsChange,
            existing = initial,
            onConfirm = onConfirm,
            onDelete = { onDelete(initial) },
        )
    }
}

/**
 * AI 消息列：自己读 [messagesState]，流式增量只重组本列，不失效 AiChatOverlay 根作用域。
 * 非懒加载 Column（OverlaySheet 的 verticalScroll 契约与本文件 Haze 采样约束见上方注释）：
 * 每批合并只有尾部一条消息换了实例，其余消息按下标槽位跳过重组——**前提是卡片段的
 * 入参也保持稳定**，所以待办卡的反查在各自的小叶子里按待办流投影（只有本条消息引用的
 * 待办真的变化才重组该叶），撤销/应用回调在各自 `if` 里用 remember 固定（见下方注释）。
 * 列本身仍会随每批重组（它要读新内容），这是「批发布」的固有成本。
 *
 * 为把这份固有成本从「历史长度」里解耦，本列在挂载时只组合最近 [MessageWindowInitial] 条
 * 消息，顶部一行「更早消息」按 [MessageWindowStep] 逐批向前展开。窗口起点挂载后不再移动：
 * 之后只有尾部追加（窗口向下生长），不会从顶部抽走消息——消息列是 Haze 采样源，
 * 在场期间的结构重写只允许「显示更早」这一处，且由宿主经 `HazeRetreatState` 让源与
 * 重写落同帧（《AGENTS.md》Haze 磨砂规范）。选择有界窗口而不是换 LazyColumn，是因为
 * 消息列同时是 Haze 采样源、流式钉底与键盘让位都建立在同一个 ScrollState 上
 * （见上方钉底/IME 跟随的注释），换容器会连带重写这些时序；窗口方案拿到同等的
 * 组合/测量收益，滚动语义零改动。
 */
@Composable
private fun AiChatMessageList(
    messagesState: State<List<AiChatMessage>>,
    /** 对话身份：切换对话时重置渲染窗口（窗口按对话独立） */
    conversationId: String?,
    /** 已展开的更早消息批次数（每批 [MessageWindowStep] 条，宿主在 Haze 退让窗口内推进） */
    earlierBatches: Int,
    /** 顶部「显示更早消息」的点击回调（宿主负责扩大窗口并锚回视口） */
    onLoadEarlier: () -> Unit,
    sending: Boolean,
    sendEntrance: SendEntrance?,
    lastError: AiException?,
    /** 活跃待办流（State 实例，不在根作用域解包）：待办卡叶子按各自引用的 id 投影 */
    todosState: State<List<Todo>>,
    tagColors: Map<String, Color>,
    imageStore: AiImageStore?,
    swipeCoordinator: SwipeCoordinator,
    changesApplyingMessageId: String?,
    completionUndoingMessageId: String?,
    lifecycleUndoingMessageId: String?,
    onImageClick: (String) -> Unit,
    onOpenTodo: (Todo) -> Unit,
    onDeleteTodo: (Todo) -> Unit,
    onToggleCompleted: (Todo, Boolean) -> Unit,
    onApplyChanges: (String) -> Unit,
    onDismissChanges: (String) -> Unit,
    onUndoCompletion: (String, Int) -> Unit,
    onUndoLifecycle: (String, Int) -> Unit,
    onRetry: () -> Unit,
    onDismissError: () -> Unit,
) {
    val messages = messagesState.value
    // ——— 渲染窗口 ———
    // 消息列是非 lazy 的 Column（Haze 采样源 + 流式钉底/键盘让位都建立在同一个
    // ScrollState 上，见函数 KDoc），长会话若整列组合，打开 / 滚动 / 每批流式都是
    // O(全部消息)。挂载时只组合最近 [MessageWindowInitial] 条，顶部一行可每次再向前
    // 展开一批：组合与测量成本变成常数级，滚动语义、采样源与钉底逻辑一概不动。
    // 起点在挂载后不再移动（只有尾部追加让窗口向下生长）——从顶部抽条属采样源结构重写，
    // 只允许「显示更早」这一处，由宿主包 Haze 退让（见 loadEarlierMessages）。
    val initialStart = remember(conversationId) {
        (messages.size - MessageWindowInitial).coerceAtLeast(0)
    }
    val windowStart = (initialStart - earlierBatches * MessageWindowStep)
        .coerceAtLeast(0)
        .coerceAtMost(messages.lastIndex.coerceAtLeast(0))
    val visibleMessages = if (windowStart == 0) {
        messages
    } else {
        messages.subList(windowStart, messages.size)
    }
    // 消息之间（含回复气泡与下方待办卡）统一走全局「卡↔卡」节奏（10dp）
    Column(verticalArrangement = Arrangement.spacedBy(CardSectionSpacing)) {
        if (windowStart > 0) {
            AiChatEarlierMessagesHint(
                hiddenCount = windowStart,
                onLoadEarlier = onLoadEarlier,
            )
        }
        // 尾部 user 消息与尾部消息的 id：入场只认这次发送追加的 user 条，以及同帧追加的
        // assistant 占位（发送的产物；重试不设 sendEntrance，不会误播）
        val lastUserId = messages.lastOrNull { it.role == AiChatRole.User }?.id
        val lastMessageId = messages.lastOrNull()?.id
        visibleMessages.forEachIndexed { index, message ->
            // key 让入场状态跟着消息 id 走：切对话 / 删除导致槽位复用时，上一条的
            // 「正在入场」不会串到别的气泡上（key 不产生布局节点，spacedBy 不变）
            key(message.id) {
                // 入场判定只在首次组合时求一次：之后清 sendEntrance 既不撤图层、也不重播。
                // user 条与同一批追加的 assistant 占位一起模糊浮现：「正在思考」的占位也是
                // 这次发送的产物，直接弹出会和上方的 user 气泡脱节
                val entering = remember {
                    val request = sendEntrance
                    request != null &&
                        message.createdAtMillis >= request.sentAtMillis &&
                        when (message.role) {
                            AiChatRole.User -> message.id == lastUserId
                            AiChatRole.Assistant -> message.id == lastMessageId
                        }
                }
                val isTail = index == visibleMessages.lastIndex
                AiChatMessageBubble(
                    message = message,
                    imageStore = imageStore,
                    onImageClick = onImageClick,
                    // 思考阶段 = 本场流仍在进行、这是尾部消息、正文还没开始：
                    // 折叠块默认展开，正文一到就自动收起
                    thinkingInProgress = sending && isTail &&
                        message.role == AiChatRole.Assistant &&
                        message.content.isEmpty(),
                    // 流式尾部不挂尺寸 tween：合并批次本身就是平滑的
                    streamingTail = sending && isTail && message.role == AiChatRole.Assistant,
                    // 重试只对尾部消息有意义（retryLast 绑定活跃对话的失败尾巴）
                    onRetry = if (isTail) onRetry else null,
                    modifier = if (entering) {
                        Modifier.chatBubbleEntrance()
                    } else {
                        Modifier
                    },
                )
                if (message.todoSaveFailed) {
                    AiChatTodoSaveFailedHint()
                }
                // 已创建待办：按落盘的 id 顺序从活跃待办流反查（被删除/归档的自然消失）。
                // 反查收在 AiChatCreatedTodoSection 叶子内：任意待办变化不会让整列重组，
                // 只有本条消息引用的待办真的变了才重组这一小段；回调实例来自根参数，
                // 根不随待办变化重组，流式批次期间它们保持稳定。
                // 解析完成时卡片在运行期出现：BlurReveal 模糊浮现；打开历史 / 切对话的
                // 首帧直接落位（BlurReveal「首次组合只是出现不是变化」）
                BlurReveal(visible = message.todoIds.isNotEmpty()) {
                    AiChatCreatedTodoSection(
                        todoIds = message.todoIds,
                        todosState = todosState,
                        tagColors = tagColors,
                        swipeCoordinator = swipeCoordinator,
                        onOpen = onOpenTodo,
                        onDelete = onDeleteTodo,
                        onCheckedChange = onToggleCompleted,
                    )
                }
                // 已完成/取消完成：直接生效，行尾可撤销（先于待确认项展示）
                if (message.todoCompletions.isNotEmpty()) {
                    val onUndo = remember(onUndoCompletion) {
                        { index: Int -> onUndoCompletion(message.id, index) }
                    }
                    AiChatTodoCompletionList(
                        completions = message.todoCompletions,
                        undoing = completionUndoingMessageId == message.id,
                        onUndo = onUndo,
                    )
                }
                // 归档/取消归档/恢复：直接生效，行尾可撤销
                if (message.todoLifecycles.isNotEmpty()) {
                    val onUndo = remember(onUndoLifecycle) {
                        { index: Int -> onUndoLifecycle(message.id, index) }
                    }
                    AiChatTodoLifecycleList(
                        lifecycles = message.todoLifecycles,
                        undoing = lifecycleUndoingMessageId == message.id,
                        onUndo = onUndo,
                    )
                }
                // 待确认的修改/删除：确认前不写库；目标已消失时卡片仍按名称快照展示。
                // 卡片在运行期出现时经 BlurReveal 模糊浮现，历史首帧直接落位（同上）
                BlurReveal(visible = message.todoChanges.isNotEmpty()) {
                    val onApply = remember(onApplyChanges) { { onApplyChanges(message.id) } }
                    val onDismiss = remember(onDismissChanges) { { onDismissChanges(message.id) } }
                    AiChatTodoChangeSection(
                        changes = message.todoChanges,
                        todosState = todosState,
                        applying = changesApplyingMessageId == message.id,
                        onApply = onApply,
                        onDismiss = onDismiss,
                    )
                }
                if (message.todoChangeDropped) {
                    AiChatTodoChangeDroppedHint()
                }
                if (message.todoParseFailed) {
                    AiChatTodoParseFailedHint()
                }
            }
        }
        lastError?.let { error ->
            AiChatErrorBanner(
                error = error.error,
                onRetry = onRetry,
                onDismiss = onDismissError,
            )
        }
    }
}

/**
 * 已创建待办卡的待办流投影叶子：按 [todoIds] 顺序从活跃待办流里只取本消息引用的那几条。
 * 待办流变化（AI 写待办、用户在别处勾选）只在本条投影结果真的变了时才重组本叶，
 * 不牵动消息列与浮层根作用域。
 */
@Composable
private fun AiChatCreatedTodoSection(
    todoIds: List<String>,
    todosState: State<List<Todo>>,
    tagColors: Map<String, Color>,
    swipeCoordinator: SwipeCoordinator,
    onOpen: (Todo) -> Unit,
    onDelete: (Todo) -> Unit,
    onCheckedChange: (Todo, Boolean) -> Unit,
) {
    val created by remember(todoIds, todosState) {
        derivedStateOf {
            val byId = todosState.value.associateBy { it.id }
            todoIds.mapNotNull(byId::get)
        }
    }
    AiChatCreatedTodoList(
        todos = created,
        tagColors = tagColors,
        swipeCoordinator = swipeCoordinator,
        onOpen = onOpen,
        onDelete = onDelete,
        onCheckedChange = onCheckedChange,
    )
}

/**
 * 待确认变更卡的待办流投影叶子：只投影 [changes] 涉及的待办 id（判断目标是否仍存在、
 * 是否为学校同步待办），其它待办变化不重组本叶。
 */
@Composable
private fun AiChatTodoChangeSection(
    changes: List<AiTodoChange>,
    todosState: State<List<Todo>>,
    applying: Boolean,
    onApply: () -> Unit,
    onDismiss: () -> Unit,
) {
    val todosById by remember(changes, todosState) {
        derivedStateOf {
            val wanted = changes.mapTo(HashSet()) { it.todoId }
            todosState.value.filter { it.id in wanted }.associateBy { it.id }
        }
    }
    AiChatTodoChangeCard(
        changes = changes,
        todosById = todosById,
        applying = applying,
        onApply = onApply,
        onDismiss = onDismiss,
    )
}

/**
 * 消息窗口顶部的「更早消息」入口：窗口只组合最近若干条，点一次向前多展开一批。
 * 视觉是一条低对比度的文字胶囊（与气泡同宽节奏），不抢内容注意力；只有窗口确实截断时
 * 才出现，短会话看不到它。
 */
@Composable
private fun AiChatEarlierMessagesHint(
    hiddenCount: Int,
    onLoadEarlier: () -> Unit,
) {
    val shade = if (MaterialTheme.isDarkTheme) PressShade.Brighten else PressShade.Darken
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        // 点按热区只包住文字（不是整行）：胶囊按压反馈不会在整行铺开一条深色带
        Box(
            modifier = Modifier
                .pressClickable(
                    shape = PillShape,
                    shade = shade,
                    role = Role.Button,
                    onClick = onLoadEarlier,
                )
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = stringResource(R.string.ai_history_window_earlier, hiddenCount),
                style = FreshTextTokens.secondaryText,
                color = MaterialTheme.freshColors.secondaryText,
            )
        }
    }
}

/**
 * 输入栏叶子：键入只读 [inputText]，不把根 Composable 拉进重组；
 * 待发送图片同理交给本叶子读取，发送时根回调再取当前值。
 * 键入经 [onInputChange] 回到根（同步仓库草稿），本叶子不直接持有编辑态。
 */
@Composable
private fun AiChatComposer(
    inputText: State<String>,
    onInputChange: (String) -> Unit,
    pendingImagesState: State<List<String>>,
    imageStore: AiImageStore?,
    sending: Boolean,
    enabled: Boolean,
    onSend: (String) -> Unit,
    onStop: () -> Unit,
    onTakePhoto: () -> Unit,
    onAddImage: () -> Unit,
    onRemoveImage: (File) -> Unit,
    hazeState: HazeState?,
) {
    AiChatInputBar(
        value = inputText.value,
        onValueChange = onInputChange,
        placeholder = stringResource(R.string.ai_input_hint),
        sendingPlaceholder = stringResource(R.string.ai_input_sending_hint),
        sending = sending,
        enabled = enabled,
        onSend = { onSend(inputText.value) },
        onStop = onStop,
        onTakePhoto = onTakePhoto,
        onAddImage = onAddImage,
        pendingImages = imageStore
            ?.let { store -> pendingImagesState.value.map(store::file) }
            ?: emptyList(),
        onRemoveImage = onRemoveImage,
        hazeState = hazeState,
    )
}

/**
 * 空态在可见聊天区内「居中偏上」的承载容器：可见区 = 顶栏下缘 ↔ 钉底输入槽上缘。
 * 滚动内容列给子项的纵向约束无界，撑不满整屏，改按窗口容器高度扣除状态栏、顶栏、
 * 导航栏让位与钉底输入槽高度算出可见区高度，再在等高的 Box 里居中放置；抬升比例
 * 与日程页图片选择浮层同款（几何居中后上移可见区高度的 10%）。
 */
@Composable
private fun AiChatEmptyArea(content: @Composable (Modifier) -> Unit) {
    val windowSize = LocalWindowInfo.current.containerDpSize
    // 钉底槽高度 = 导航栏让位 + 上下内距 + 头部留白与胶囊行（两者之和恒为
    // AuroraHeadroom，见 bottomContent 的 chipBlockHeight）+ 输入栏单行高度
    val bottomSlotHeight = LocalNavigationBarHeight.current +
        BottomSlotTopPadding + AuroraHeadroom + SheetFieldHeight + BottomSlotBottomPadding
    val emptyAreaHeight = (windowSize.height - LocalStatusBarHeight.current -
        TopBarHeight - bottomSlotHeight).coerceAtLeast(0.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(emptyAreaHeight),
        contentAlignment = Alignment.Center,
    ) {
        content(Modifier.offset(y = -(emptyAreaHeight * EmptyStateLiftFraction)))
    }
}

/** AI 仓库尚未完成后台预热：既不显示“未配置”引导，也不允许发送 */
@Composable
private fun AiChatLoadingState() {
    // 内容列在 verticalScroll 内（高度约束无限）：只铺宽 + 固定上留白居中，
    // 不用 fillMaxSize（无限高时不会真正撑满）
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 120.dp),
        contentAlignment = Alignment.Center,
    ) {
        CircularProgressIndicator()
    }
}

/** 离散滚底信号：只包含会改变列表结构/待办卡数量的维度，流式正文增长不在此列 */
private data class ChatScrollSignal(
    val size: Int,
    val todoIds: Int,
    val changes: Int,
    val completions: Int,
    val lifecycles: Int,
)

/**
 * 一次发送的「落位请求」：只在用户主动发送这一条路径上存在，滚底 effect 消费后即清。
 *
 * [atBottom] 在按下发送那一刻读定——为 true 时列表用 [Motion.ChatScrollCatchMillis] 缓动
 * 接住新气泡；为 false（用户正在翻历史）时沿用原来的立即到底。
 * [sentAtMillis] 用来认领「这一条」发送追加的气泡（user 条与同帧追加的 assistant 占位）：
 * 只有创建时刻不早于本次发送的消息才算刚落位，请求在窗口内没被消费就切了对话时，
 * 新对话尾部那条旧消息不会误播入场。
 */
private class SendEntrance(val atBottom: Boolean, val sentAtMillis: Long)

/**
 * 流式跟底状态：跨 `sending` 翻转存活。
 * - [following]：用户是否仍在跟底（上滑读过历史则为 false），收尾阶段据此决定
 *   要不要把尺寸 tween 的尾巴补完；
 * - [settleNeeded]：本次是否刚从流式回复结束，避免打开历史对话时误做收尾滚动。
 */
private class StreamFollowState {
    var following = true
    var settleNeeded = false
}

/**
 * 消息列首屏渲染的消息条数：更早的历史按 [MessageWindowStep] 手动展开（见
 * [AiChatEarlierMessagesHint]）。非 lazy 列里这是把「历史长度」从成本公式里拿掉的
 * 关键参数——默认 20 条足够覆盖当前对话轮次与待办卡，长会话的打开/滚动/流式每批的
 * 遍历、放置与采样重录成本因此有界（更早的历史由顶部入口按批展开）。
 */
private const val MessageWindowInitial = 20

/** 「更早消息」每次展开的条数 */
private const val MessageWindowStep = 30

/** 判定「在底部」的容差：与列表末尾差这么多以内都算在底部，照常缓动接住。 */
private val SendAtBottomSlop = 8.dp

/** 缓动接住的最小滚动距离：比这更近时直接到底——位移看不出来，动画白跑一趟。 */
private val ScrollCatchMinSlop = 24.dp

/** 流式跟底的单帧最大步长：一个 chunk 带来一大段高度时，摊成多帧补，避免一帧闪上去。 */
private val StreamFollowMaxStep = 24.dp

/** 流式跟底每帧补齐剩余差值的比例：约 8~12 帧收敛到底。 */
private const val StreamFollowFraction = 0.28f

/** 回复结束后的收尾跟随窗口：把气泡高度过渡的最后一段尾巴补到底。 */
private const val StreamFollowSettleMillis = 300L

/**
 * 落位请求的存活上限：正常路径由滚底 effect 消费后立即清掉，这里只兜「仓库迟迟没追加」
 * （凭据读取被阻塞等）的情况——超过这个时长就当这次发送没有落位可言，不再等它。
 * 不能太长：残留的请求会被下一次列表变化误认成发送。
 */
private const val SendEntranceTimeoutMillis = 1200L

/**
 * 键盘弹起后消息列表跟随的最大窗口：覆盖系统 IME 动画时长即可。窗口内逐帧把滚动钉到
 * `maxValue`（尾部余量随 IME 增长），用户拖动会提前退出。取固定窗口而不是「连续 N 帧
 * 不变」：IME 动画起止段可能连续几帧高度相同，按稳定帧判断会提前收手。
 */
private const val ImeFollowWindowMillis = 600L
