package com.fangyi.classpp.ui.schedule

import android.content.ClipboardManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ReadResult
import com.fangyi.classpp.data.ScheduleError
import com.fangyi.classpp.data.ScheduleRepository
import com.fangyi.classpp.data.ai.AiChatRepository
import com.fangyi.classpp.data.ai.AiError
import com.fangyi.classpp.data.ai.AiScheduleRecognition
import com.fangyi.classpp.data.export.ShareCodec
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.sync.AvatarImage
import com.fangyi.classpp.data.sync.ImportBlockReason
import com.fangyi.classpp.data.sync.ImportError
import com.fangyi.classpp.data.sync.ImportOutcome
import com.fangyi.classpp.data.sync.ImportSemester
import com.fangyi.classpp.data.sync.ScheduleImportService
import com.fangyi.classpp.data.sync.SchoolRegistry
import com.fangyi.classpp.data.sync.SemestersOutcome
import com.fangyi.classpp.data.sync.SessionSlot
import com.fangyi.classpp.data.wakeup.WakeupImportExecutor
import com.fangyi.classpp.data.wakeup.WakeupScheduleMapper
import com.fangyi.classpp.data.wakeup.WakeupScriptStore
import com.fangyi.classpp.data.wakeup.WakeupShareText
import com.fangyi.classpp.ui.components.AccountStatusUi
import com.fangyi.classpp.ui.motion.PageOverlayTransitionState
import com.fangyi.classpp.ui.motion.PageSlideOverlay
import com.fangyi.classpp.ui.motion.pageOverlayParallax
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 导入课表浮层的 MIME 过滤：Classpp 分享 JSON 是主形态，但部分文件管理器把 .json
 * 报成 text/plain 或 application/octet-stream，一并放开（内容真伪仍由 ShareCodec 校验）。
 */
private val ScheduleJsonMimeTypes = arrayOf(
    "application/json",
    "text/plain",
    "application/octet-stream",
)

/**
 * 导入课表浮层家族宿主：「导入课表」入口浮层（[ImportScheduleSheet]）与叠在其上的全部
 * 导入子流程——AI 识别（[AiImportSheet] + AI 网页页）、教务（[SchoolImportSheet] +
 * 教务课表网页页）、拾光（[ShiguangImportFlow]）、Wakeup 口令、JSON 文件、剪贴板——
 * 以及各导入确认框，整串收进一个自包含组件。
 *
 * 两个入口共用同一实例（调用方持有入口浮层可见性 [visible] 与关闭请求 [onDismiss]）：
 * 有课表时由编辑栏「导入」打开，无课表（空态）时由新建课表浮层的「导入」卡打开。
 * 子浮层可见性 saveable 随旋转恢复；识别/导入的运行态刻意不 saveable——旋转/进程重建
 * 时协程作用域一并取消，识别就地作废（比跨重建续跑无头 WebView 更简单也更稳）。
 *
 * 导入落库成功（仓库导入返回新 id）统一回调 [onImported]：宿主已收起自身浮层串，
 * 调用方负责收起入口浮层并激活新课表（有课表走统一切换路径含脏草稿确认，空态直接激活）。
 * 转设置页的两个出口（AI 设置、账号与同步）：宿主先收起自身浮层串（[onDismiss] 收入口
 * 浮层），再回调 [onOpenAiSettings] / [onOpenAccountSync]；切换浮层、编辑态取消等外部链
 * 由调用方在回调里收。
 *
 * 全屏网页（教务课表页 / 拾光网页）在场（含退场动画）经 [onNavBarOverlayChange] 上报，
 * 调用方决定底部导航栏显隐（空态下需与新建浮层的让位合并成一次上报，故不由宿主直写）。
 * AI/教务网页的转场进度（[aiWebTransition] / [schoolWebTransition]）由调用方持有传入：
 * 背后课表页的视差与顶栏冻结读的是同一实例，宿主只消费。
 *
 * 组合顺序即层序（后者画在前者之上、返回键先收到）：导入入口浮层 → 拾光流程 →
 * AI 识别浮层（其上 AI 网页页 → 确认框）→ Wakeup 输入浮层 → 教务导入浮层 →
 * Wakeup 确认框 → 教务确认框 → 教务课表网页页（全屏页，画在所有浮层之上）。
 */
@Composable
internal fun ScheduleImportSheets(
    visible: Boolean,
    onDismiss: () -> Unit,
    repository: ScheduleRepository,
    schools: SchoolRegistry?,
    aiChatRepository: AiChatRepository?,
    onOpenAiSettings: () -> Unit,
    onOpenAccountSync: () -> Unit,
    onNavBarOverlayChange: (Boolean) -> Unit,
    onImported: (String) -> Unit,
    aiWebTransition: PageOverlayTransitionState,
    schoolWebTransition: PageOverlayTransitionState,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 子浮层可见性：saveable 随旋转恢复（同调用方持有的入口浮层开关）
    // Wakeup 口令导入浮层：导入浮层第三入口打开，叠在导入浮层之上（同分层动效）
    var wakeupSheetVisible by rememberSaveable { mutableStateOf(false) }
    // 教务导入浮层：导入浮层第一入口打开，叠在导入浮层之上（同分层动效）
    var schoolImportVisible by rememberSaveable { mutableStateOf(false) }
    // AI 识别导入浮层：导入浮层第一张入口卡打开，叠在导入浮层之上（同分层动效）
    var aiImportVisible by rememberSaveable { mutableStateOf(false) }
    // 拾光教务导入流程：导入浮层「从拾光教务导入」打开，学校列表/网页/确认框
    // 由 ShiguangImportFlow 自包含管理（避免调用方继续膨胀）
    var shiguangImportVisible by rememberSaveable { mutableStateOf(false) }
    // 拾光服务（索引缓存 + 脚本下载器）由宿主持有、跨浮层打开复用：索引只解析一次。
    // 导入浮层一打开就预热学校列表（只读磁盘缓存、不联网），用户点到「从拾光教务导入」
    // 时列表已就绪——学校浮层第一帧就是全量列表，不会在入场动画中途插入 300 行
    // 列表结构（那一次长帧就是打开时的卡顿来源）
    val shiguangImportServices = rememberShiguangImportServices()
    LaunchedEffect(visible) {
        if (visible) shiguangImportServices.prewarm()
    }
    // 教务课表页（WebView 登录模式）：教务导入浮层第二张卡打开，全屏盖住课表页
    var schoolTimetableVisible by rememberSaveable { mutableStateOf(false) }

    // 活跃学校会话（fallback flow 保证 collectAsState 无条件调用，同设置页）：
    // 教务导入是可选能力——`scheduleImport == null` = 该校不实现。入口仍始终显示
    //（浮层内以「未适配」横幅说明并拦截确认，见 schoolImportBlockedText），
    // 不实现的学校照旧可以用同卡里的拾光入口
    val fallbackSchoolSlot = remember { MutableStateFlow<SessionSlot>(SessionSlot.Loading) }
    val activeSchoolSlot by
        (schools?.activeSession ?: fallbackSchoolSlot).collectAsState()
    val schoolSession = (activeSchoolSlot as? SessionSlot.Ready)?.session
    // 教务账号连接状态文案（与设置页同口径：uid 非空即已连接，统一显示「已连接」）
    val schoolSyncState = schoolSession?.sync?.state?.collectAsState()?.value
    // 已连接账户状态卡（设置页同款）：头像随同步下载。fallback flow 保证
    // collectAsState 无条件调用（同上面的 slot）
    val fallbackAvatarImage = remember { MutableStateFlow<AvatarImage?>(null) }
    val schoolAvatarImage by
        (schoolSession?.sync?.avatarImage ?: fallbackAvatarImage).collectAsState()
    // 未连接（uid 为空）→ null：浮层不渲染状态卡，只留「账号与同步」行
    val schoolAccountCard: AccountStatusUi? = schoolSyncState
        ?.takeIf { it.uid.isNotEmpty() }
        ?.let { state ->
            AccountStatusUi(
                accountName = state.accountName,
                lastSyncAtMillis = state.lastSyncAtMillis,
                avatarImage = schoolAvatarImage,
            )
        }
    val schoolAccountStatus = when {
        // 学校会话改为容器发布后后台装配：Loading 期间显示加载中，避免误报未连接
        activeSchoolSlot is SessionSlot.Loading ->
            stringResource(R.string.settings_value_loading)
        schoolSyncState == null || schoolSyncState.uid.isEmpty() ->
            stringResource(R.string.sync_not_connected_label)
        else -> stringResource(R.string.sync_connected_label)
    }
    // 教务导入服务（可选槽位）与阻断原因：不再由 UI 自己拼 hasCredentials
    val schoolScheduleImport: ScheduleImportService? = schoolSession?.scheduleImport
    val schoolImportBlockedReason: ImportBlockReason? =
        schoolScheduleImport?.blockedReason?.collectAsState()?.value
    // 网页方式导入：学校为教务导入声明了教务课表页，且当前是 WebView 登录模式
    //（已连接但没有原生凭据）。原生凭据可用（blockedReason == null）时不显示。
    val schoolWebViewTimetable = schoolScheduleImport?.webViewTimetable
    val schoolWebViewImportMode = schoolWebViewTimetable != null &&
        schoolImportBlockedReason == ImportBlockReason.NoCredentials
    // 全屏教务课表页在场（含退场动画）：转场与导航栏显隐共用同一判定。
    // derivedStateOf 的结果只在跨端点时翻转，动画帧不触发重组
    val schoolWebVisible = schoolTimetableVisible && schoolWebViewTimetable != null
    val schoolWebActive by remember(schoolWebVisible, schoolWebTransition) {
        derivedStateOf {
            schoolWebVisible || schoolWebTransition.progress.value > 0f
        }
    }
    // 教务课表页在场（含退场）→ 导航栏让位上报：调用方汇总决定显隐（空态下与新建浮层
    // 的让位合并，避免网页退场写回的 false 提前撤掉仍在前场浮层的让位）
    LaunchedEffect(schoolWebActive) {
        onNavBarOverlayChange(schoolWebActive)
    }
    // 未连接不额外加横幅：浮层账号行已是「未连接」，与改造前视觉一致；
    // 网页方式导入可用时不显示「不支持」横幅（改用课表页入口）；其余两类给出
    // 说明并拦截确认。
    // 会话已就绪、但该校根本没声明 SCHEDULE_IMPORT（scheduleImport 槽位为 null）时
    // 同样要说明：入口现在始终显示，缺这条横幅的话浮层里既没有学期列表、也没有任何
    // 解释，确认胶囊永久禁用，用户只能对着空卡猜。Loading 不判定（会话就绪后
    // 浮层处的 LaunchedEffect 会重拉学期），Failed 也不判定（账号行已显示未连接，
    // 会话装配失败不等于学校未适配，不下结论）
    val schoolImportNotAdapted =
        activeSchoolSlot is SessionSlot.Ready && schoolScheduleImport == null
    val schoolImportBlockedText: String? = when {
        schoolWebViewImportMode -> null
        schoolImportBlockedReason == ImportBlockReason.NoCredentials ||
            schoolImportBlockedReason == ImportBlockReason.Unsupported ->
            stringResource(R.string.sync_import_unsupported)
        schoolImportNotAdapted -> stringResource(R.string.sync_import_unavailable)
        else -> null
    }
    // 教务导入浮层「账号与同步」：收起宿主内的子浮层，经 onDismiss 收入口浮层，再由
    // 调用方收外部链（切换浮层/编辑态取消/新建浮层）后转到设置页-账号与同步
    val onSchoolAccountClick: () -> Unit = {
        schoolImportVisible = false
        wakeupSheetVisible = false
        shiguangImportVisible = false
        onDismiss()
        onOpenAccountSync()
    }
    // 教务导入浮层「从教务网页导入」：不收起浮层链，直接打开教务课表页——
    // 未导入就关页面时回到原浮层（教务导入浮层仍在意）；导入成功后的确认
    // 流程再按既有逻辑收起整串浮层
    val onSchoolWebViewImportClick: () -> Unit = {
        schoolTimetableVisible = true
    }

    // 导入：系统文件选择器读 JSON → 仓库导入（新 id、名称去重、不自动激活）→
    // 经 onImported 交调用方收链并激活；取消确认则新课表留在列表里但不激活
    val importReadFailedToast = stringResource(R.string.import_read_failed)
    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = try {
                    context.contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                } catch (_: Exception) {
                    null
                }
                if (json == null) {
                    Toast.makeText(
                        context,
                        importReadFailedToast,
                        Toast.LENGTH_SHORT,
                    ).show()
                } else {
                    when (val r = repository.importSchedule(json)) {
                        // 导入成功：交给调用方收起导入浮层并激活新课表
                        is ReadResult.Ok -> onImported(r.value)
                        is ReadResult.Err -> Toast.makeText(
                            context,
                            r.error.toEditMessage(context),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }
        }
    }
    // 剪贴板导入：读系统剪贴板里的 JSON 文本走同一套仓库导入（校验/名称去重/不自动激活）；
    // 空剪贴板只提示、不关浮层，便于用户复制后重试
    val clipboardEmptyToast = stringResource(R.string.import_clipboard_empty)
    val onImportClipboard: () -> Unit = {
        val text = context.getSystemService(ClipboardManager::class.java)
            ?.primaryClip
            ?.takeIf { it.itemCount > 0 }
            ?.getItemAt(0)
            ?.coerceToText(context)
            ?.toString()
            ?.trim()
        if (text.isNullOrEmpty()) {
            AppToasts.show(context, clipboardEmptyToast)
        } else {
            scope.launch {
                when (val r = repository.importSchedule(text)) {
                    is ReadResult.Ok -> onImported(r.value)
                    is ReadResult.Err ->
                        AppToasts.show(context, r.error.toEditMessage(context))
                }
            }
        }
    }

    // Wakeup 口令导入：解析口令 → 无头 WebView 跑云端适配脚本 → 纯函数映射成
    // Classpp 课表 → 确认弹窗（课程数/课表名）→ 走仓库导入（复用 JSON 导入的
    // 校验/名称去重/新 id 路径）。运行态（importing/进度/解析结果）刻意不
    // rememberSaveable：旋转/进程重建时 rememberCoroutineScope 一并取消，导入就地
    // 作废——比起跨重建续跑一个无头 WebView，作废重导更简单也更稳
    val wakeupKeyInvalidToast = stringResource(R.string.error_wakeup_key_invalid)
    val wakeupScriptToast = stringResource(R.string.error_wakeup_script)
    val wakeupTimeoutToast = stringResource(R.string.error_wakeup_timeout)
    val wakeupNoCoursesToast = stringResource(R.string.error_wakeup_no_courses)
    val unexpectedToast = stringResource(R.string.error_unexpected)
    val wakeupDefaultName = stringResource(R.string.import_wakeup_default_name)
    var wakeupImporting by remember { mutableStateOf(false) }
    var wakeupProgressText by remember { mutableStateOf("") }
    var wakeupParsed by remember { mutableStateOf<Schedule?>(null) }
    var wakeupImportJob by remember { mutableStateOf<Job?>(null) }
    val onWakeupImport: (String) -> Unit = { shareText ->
        if (!wakeupImporting) {
            val key = WakeupShareText.extractShareKey(shareText)
            // 口令非法就地拦截，垃圾输入不进无头 WebView
            if (!WakeupShareText.isValidKey(key)) {
                AppToasts.show(context, wakeupKeyInvalidToast)
            } else {
                wakeupImporting = true
                wakeupProgressText = ""
                wakeupImportJob = scope.launch {
                    try {
                        val script = WakeupScriptStore.ensureScript(context)
                        val payload = WakeupImportExecutor.import(context, key, script) { progress ->
                            // 进度文案来自脚本 toast（桥已收敛到主线程），直接进状态
                            wakeupProgressText = progress
                        }
                        val schedule = WakeupScheduleMapper.toScheduleOrNull(
                            payload,
                            shareText,
                            wakeupDefaultName,
                        )
                        if (schedule == null) {
                            AppToasts.show(context, wakeupNoCoursesToast)
                        } else {
                            wakeupParsed = schedule
                        }
                    } catch (e: WakeupScriptStore.ScriptUnavailableException) {
                        AppToasts.show(context, wakeupScriptToast)
                    } catch (e: WakeupImportExecutor.WakeupImportException) {
                        val message = when (e.reason) {
                            WakeupImportExecutor.Reason.Timeout,
                            WakeupImportExecutor.Reason.PageLoad,
                            -> wakeupTimeoutToast
                            WakeupImportExecutor.Reason.NoCourses -> wakeupNoCoursesToast
                            // 脚本给出的可读文案原样透传（如「无效的分享口令」）
                            WakeupImportExecutor.Reason.Failed ->
                                e.message?.takeIf { it.isNotBlank() } ?: unexpectedToast
                        }
                        AppToasts.show(context, message)
                    } finally {
                        wakeupImporting = false
                    }
                }
            }
        }
    }

    // 教务导入：学期列表随浮层打开拉取（卸载即弃，重开重拉——连接状态可能变化），
    // 选中学期确认后拉课表 → 映射 → 确认弹窗 → 复用 JSON 导入路径落库（同 Wakeup）
    var schoolSemesters by remember { mutableStateOf<List<ImportSemester>?>(null) }
    var schoolSemestersLoading by remember { mutableStateOf(false) }
    var schoolSemestersError by remember { mutableStateOf<ImportError?>(null) }
    var schoolImporting by remember { mutableStateOf(false) }
    var schoolImportJob by remember { mutableStateOf<Job?>(null) }
    var schoolParsed by remember { mutableStateOf<Schedule?>(null) }
    // 教务确认框所在的浮层块挂载标志：网页方式导入时浮层串已收起，靠它把块
    // 留到确认框退场播完（onDismissed 清），否则取消/确认瞬间会硬切掉动画
    var schoolConfirmBlockMounted by remember { mutableStateOf(false) }
    if (schoolParsed != null) schoolConfirmBlockMounted = true
    // 失败分类 → 文案（组合期解析 stringResource，协程里只查表）。这些键不含校名，
    // 通用 UI 直接复用旧键（资源名不影响显示）
    val schoolImportErrorTexts: Map<ImportError, String> = mapOf(
        ImportError.NeedLogin to stringResource(R.string.sync_import_error_need_login),
        ImportError.NeedCaptcha to stringResource(R.string.sync_import_error_captcha),
        ImportError.InvalidCredentials to stringResource(R.string.sync_import_error_credentials),
        ImportError.SessionExpired to stringResource(R.string.sync_import_error_session),
        ImportError.ServiceBusy to stringResource(R.string.sync_import_error_busy),
        ImportError.NetworkError to stringResource(R.string.sync_import_error_network),
        ImportError.Timeout to stringResource(R.string.sync_import_error_timeout),
        ImportError.LoginFormatChanged to stringResource(R.string.sync_import_error_login_format),
        ImportError.FormatChanged to stringResource(R.string.sync_import_error_format),
    )
    val schoolNoCoursesToast = stringResource(R.string.sync_import_error_no_courses)
    // 学期列表只在服务未阻断时拉取（阻断原因来自服务端 blockedReason，不再由 UI 拼
    // hasCredentials）；其余状态由浮层的账号行与拦截横幅引导，不出请求
    val schoolCanFetch = schoolScheduleImport != null &&
        schoolImportBlockedReason == null
    val loadSchoolSemesters: () -> Unit = {
        val service = schoolScheduleImport
        if (service != null && schoolCanFetch && !schoolSemestersLoading && !schoolImporting) {
            schoolSemestersLoading = true
            schoolSemestersError = null
            schoolImportJob = scope.launch {
                schoolSemesters = when (val r = service.fetchSemesters()) {
                    is SemestersOutcome.Ok -> r.semesters
                    is SemestersOutcome.Failed -> {
                        schoolSemestersError = r.error
                        schoolSemesters
                    }
                }
                schoolSemestersLoading = false
            }
        }
    }
    // 浮层确认 → 按选中学期拉课表（只取数 + 映射，落库仍走 JSON 导入路径）；
    // 未连接给引导 toast（浮层本身不拦截未连接），网页登录的拦截横幅已在浮层内说明
    val onSchoolImportConfirm: (Int) -> Unit = { semesterIndex ->
        val service = schoolScheduleImport
        val semester = schoolSemesters?.getOrNull(semesterIndex)
        if (service != null && semester != null && !schoolImporting) {
            when {
                !schoolCanFetch ->
                    AppToasts.show(
                        context,
                        schoolImportErrorTexts.getValue(ImportError.NeedLogin),
                    )
                else -> {
                    schoolImporting = true
                    schoolImportJob = scope.launch {
                        when (val r = service.fetchSchedule(semester)) {
                            is ImportOutcome.Ok -> schoolParsed = r.schedule
                            ImportOutcome.NoCourses ->
                                AppToasts.show(context, schoolNoCoursesToast)
                            is ImportOutcome.Failed -> AppToasts.show(
                                context,
                                schoolImportErrorTexts[r.error] ?: schoolNoCoursesToast,
                            )
                        }
                        schoolImporting = false
                    }
                }
            }
        }
    }

    // 导入入口浮层：挂载与可见性分离（两段式关闭）：关闭先播出场动画，播完才卸载
    var importSheetMounted by remember { mutableStateOf(false) }
    if (visible) importSheetMounted = true
    // 拾光导入流程同样两段式；其内部学校列表/网页/确认框收场后才卸载
    var shiguangFlowMounted by remember { mutableStateOf(false) }
    if (shiguangImportVisible) shiguangFlowMounted = true

    // 导入课表入口浮层：AI 识别/教务/拾光/JSON/剪贴板/Wakeup 六个入口的实际流程
    // 全由本宿主持有，入口浮层纯 UI；子浮层盖上来时经 covered 缩小后退
    if (importSheetMounted) {
        ImportScheduleSheet(
            visible = visible,
            onDismissed = { importSheetMounted = false },
            onDismiss = onDismiss,
            // AI 识别导入浮层盖上来时本浮层同样缩小后退（分层动效与新建表单一致）
            onImportAi = { aiImportVisible = true },
            // 教务导入浮层盖上来时本浮层缩小后退（分层动效与新建表单一致）。
            // 入口始终显示：活跃学校未实现教务导入时，浮层内用横幅说明并保留
            // 账号与同步入口（不再整行隐藏）
            onImportSchedule = { schoolImportVisible = true },
            // 拾光学校选择浮层盖上来时本浮层同样缩小后退
            onImportShiguang = { shiguangImportVisible = true },
            onImportJsonFile = { importLauncher.launch(ScheduleJsonMimeTypes) },
            onImportClipboard = onImportClipboard,
            // Wakeup 输入浮层盖上来时本浮层缩小后退（分层动效与新建表单一致）
            onImportWakeup = { wakeupSheetVisible = true },
            covered = wakeupSheetVisible || schoolImportVisible || aiImportVisible ||
                shiguangImportVisible,
        )
    }
    // 拾光教务导入流程：自包含宿主（学校列表 → 适配脚本 → WebView → 确认框
    // → 仓库落库）。组合顺序在导入浮层之后，因此学校列表/网页先收到返回键；
    // 成功后只回调新课表 id，关闭浮层链与激活仍由调用方处理
    if (shiguangFlowMounted) {
        ShiguangImportFlow(
            visible = shiguangImportVisible,
            onDismiss = { shiguangImportVisible = false },
            onDismissed = { shiguangFlowMounted = false },
            onImported = { id ->
                shiguangImportVisible = false
                onImported(id)
            },
            repository = repository,
            services = shiguangImportServices,
            onOverlayOverNavBarChange = onNavBarOverlayChange,
        )
    }
    // AI 识别导入浮层：叠在导入浮层之上，后注册因此先收到返回键。
    // 未配置服务商时浮层内走「先配置 AI 服务商」引导态（与 AI 对话浮层一致）；
    // 设置入口先收起 AI 浮层与导入浮层，再由宿主直达设置页 AI 子页（保留编辑态）
    var aiImportMounted by remember { mutableStateOf(false) }
    if (aiImportVisible) aiImportMounted = true
    if (aiImportMounted) {
        val aiConfigured by aiChatRepository?.configured?.collectAsState()
            ?: remember { mutableStateOf(false) }
        // 识别运行态：浮层纯展示，请求 / 临时图 / 结果都由宿主持有（同 Wakeup 导入）。
        // 刻意不 rememberSaveable：旋转/进程重建时 scope 一并取消，识别就地作废
        var aiAnalyzing by remember { mutableStateOf(false) }
        var aiError by remember { mutableStateOf<String?>(null) }
        var aiParsed by remember { mutableStateOf<Schedule?>(null) }
        // JSON 块外的模型假设说明：确认框展示，便于核对学期/周次/节次推断
        var aiNotes by remember { mutableStateOf("") }
        var aiJob by remember { mutableStateOf<Job?>(null) }
        var aiImageName by remember { mutableStateOf<String?>(null) }
        // 请求代号：取消后立刻重开时，旧协程的 finally / 迟到结果不得改写新请求的状态
        var aiRequestId by remember { mutableIntStateOf(0) }
        val aiRepo = aiChatRepository

        // 教务网页识别：全屏 WebView 页自带底部地址栏，用户可直接改网址。
        // 运行态与图片识别一样不 rememberSaveable（旋转即取消）；aiWebUrl
        // 只记最近一次明确打开的地址，重开页面时预填/直接加载
        var aiWebVisible by rememberSaveable { mutableStateOf(false) }
        var aiWebUrl by rememberSaveable { mutableStateOf("") }
        var aiWebRecognizing by remember { mutableStateOf(false) }
        var aiWebError by remember { mutableStateOf<String?>(null) }
        var aiWebJob by remember { mutableStateOf<Job?>(null) }
        // 请求代号：取消后立刻重开时，旧协程的 finally / 迟到结果不得改写新请求的状态
        var aiWebRequestId by remember { mutableIntStateOf(0) }

        // 外部收起整串浮层（如切换课表）时 aiImportVisible 直接翻转，不会走
        // onDismiss：这里兜底取消在途图片/网页识别并清运行态（同 onDismiss 的
        // 复位清单），避免浮层卸载后请求仍占着 AI 配额、或残留解析结果在下次
        // 打开时凭空弹出确认框
        LaunchedEffect(aiImportVisible) {
            if (!aiImportVisible) {
                aiRequestId++
                aiJob?.cancel()
                aiJob = null
                aiAnalyzing = false
                aiError = null
                aiParsed = null
                aiNotes = ""
                // 临时图片只保留当前这一份：收场清掉旧文件（clearAiImage 声明在下方，
                // 这里提前用不到它，内联同一套清理）
                val staleImage = aiImageName
                aiImageName = null
                if (staleImage != null) aiRepo?.imageStore?.delete(staleImage)
                aiWebRequestId++
                aiWebJob?.cancel()
                aiWebJob = null
                aiWebRecognizing = false
                aiWebError = null
                aiWebVisible = false
            }
        }

        // 错误文案在组合期解析，协程里只查表（同教务导入的映射方式）
        val aiErrorTexts: Map<AiError, String> = mapOf(
            AiError.Auth to stringResource(R.string.ai_error_auth),
            AiError.Quota to stringResource(R.string.ai_error_quota),
            AiError.NotFound to stringResource(R.string.ai_error_not_found),
            AiError.RateLimited to stringResource(R.string.ai_error_rate_limited),
            AiError.Server to stringResource(R.string.ai_error_server),
            AiError.Network to stringResource(R.string.ai_error_network),
            AiError.BadResponse to stringResource(R.string.ai_error_bad_response),
        )
        val aiVisionHint = stringResource(R.string.import_ai_error_vision_hint)
        val aiNoJsonText = stringResource(R.string.import_ai_error_no_json)
        val aiTruncatedText = stringResource(R.string.import_ai_error_truncated)
        val aiNoCoursesText = stringResource(R.string.import_ai_error_no_courses)
        val aiFormatText = stringResource(R.string.import_ai_error_invalid)
        val aiUnreadableText = stringResource(R.string.import_ai_error_unreadable)
        val aiNotConfiguredText = stringResource(R.string.ai_not_configured_hint)
        val aiConfirmDetail = stringResource(R.string.import_ai_confirm_detail)
        val aiWeekdayLabels = stringArrayResource(R.array.weekdays)
        // 确认框明细：学期起止/总周数 + 每天课程数 + 模型假设说明（JSON 块外正文）
        val aiConfirmDetailText = aiParsed?.let { parsed ->
            buildString {
                append(aiConfirmDetail)
                append('\n')
                append(
                    stringResource(
                        R.string.import_ai_confirm_term,
                        parsed.termStart.toString(),
                        parsed.termEnd.toString(),
                        parsed.totalWeeks,
                    ),
                )
                val dayCounts = (1..parsed.daysPerWeek.coerceIn(1, 7)).mapNotNull { day ->
                    val count = parsed.courses.count { it.dayOfWeek == day }
                    if (count == 0) {
                        null
                    } else {
                        stringResource(
                            R.string.import_ai_confirm_day_count,
                            aiWeekdayLabels[day - 1],
                            count,
                        )
                    }
                }
                if (dayCounts.isNotEmpty()) {
                    append('\n')
                    append(dayCounts.joinToString(" · "))
                }
                if (aiNotes.isNotBlank()) {
                    append('\n')
                    append(stringResource(R.string.import_ai_confirm_notes, aiNotes))
                }
            }
        } ?: aiConfirmDetail
        // 网页识别的专属失败文案：网页/登录页里没有课表，与截图版的「换一张图」区分
        val aiWebNoCourseText = stringResource(R.string.import_ai_web_error_no_course)
        val aiWebReadErrorText = stringResource(R.string.import_ai_web_error_empty)

        // 临时图片只保留当前这一份：换图 / 重试 / 收场都清掉旧文件
        val clearAiImage: () -> Unit = {
            val name = aiImageName
            aiImageName = null
            if (name != null) aiRepo?.imageStore?.delete(name)
        }
        // 课表格式类错误（模型没按契约输出）给 AI 专属文案；其余校验错误沿用现有映射
        val aiInvalidText: (ScheduleError) -> String = { error ->
            when (error) {
                is ScheduleError.ImportFormatInvalid,
                is ScheduleError.ImportVersionUnsupported,
                is ScheduleError.ImportKindMismatch,
                -> aiFormatText
                else -> error.toEditMessage(context)
            }
        }
        val onAiAnalyze: (Uri) -> Unit = { uri ->
            if (aiRepo != null && !aiAnalyzing) {
                aiAnalyzing = true
                aiError = null
                aiJob?.cancel()
                val requestId = aiRequestId + 1
                aiRequestId = requestId
                aiJob = scope.launch {
                    try {
                        val name = withContext(Dispatchers.IO) {
                            aiRepo.imageStore.import(context, uri)
                        }
                        if (aiRequestId != requestId) return@launch
                        if (name == null) {
                            aiError = aiUnreadableText
                        } else {
                            clearAiImage()
                            aiImageName = name
                            val recognition = aiRepo.recognizeSchedule(name)
                            // 取消后立即重开：旧请求的结果直接丢弃
                            if (aiRequestId != requestId) return@launch
                            aiError = when (recognition) {
                                is AiScheduleRecognition.Ok -> {
                                    aiParsed = recognition.schedule
                                    aiNotes = recognition.notes
                                    null
                                }
                                is AiScheduleRecognition.AiFailed -> {
                                    val base = aiErrorTexts.getValue(recognition.error)
                                    // 纯文本模型收到图片通常落到 BadResponse：补一句换视觉模型
                                    if (recognition.error == AiError.BadResponse) {
                                        base + "\n" + aiVisionHint
                                    } else {
                                        base
                                    }
                                }
                                is AiScheduleRecognition.Invalid ->
                                    aiInvalidText(recognition.error)
                                AiScheduleRecognition.NoJson -> aiNoJsonText
                                AiScheduleRecognition.Truncated -> aiTruncatedText
                                AiScheduleRecognition.NoCourses -> aiNoCoursesText
                                AiScheduleRecognition.ImageUnavailable -> aiUnreadableText
                                AiScheduleRecognition.NotConfigured -> aiNotConfiguredText
                            }
                        }
                    } finally {
                        if (aiRequestId == requestId) aiAnalyzing = false
                    }
                }
            }
        }

        // 网页识别：WebView 已提取页面文本；结果复用同一个确认弹窗。
        // 失败只更新网页页内的错误条，网页保持打开，用户可继续登录/切页后重试
        val onAiWebExtract: (String) -> Unit = { pageContent ->
            if (aiRepo != null && !aiWebRecognizing) {
                aiWebRecognizing = true
                aiWebError = null
                aiWebJob?.cancel()
                val requestId = aiWebRequestId + 1
                aiWebRequestId = requestId
                aiWebJob = scope.launch {
                    try {
                        val recognition = aiRepo.recognizeScheduleFromWeb(pageContent)
                        // 取消后立即重开：旧请求的结果直接丢弃
                        if (aiWebRequestId != requestId) return@launch
                        aiWebError = when (recognition) {
                            is AiScheduleRecognition.Ok -> {
                                aiParsed = recognition.schedule
                                aiNotes = recognition.notes
                                null
                            }
                            // 网页识别是纯文本，BadResponse 不再补「换视觉模型」提示
                            is AiScheduleRecognition.AiFailed ->
                                aiErrorTexts.getValue(recognition.error)
                            is AiScheduleRecognition.Invalid ->
                                aiInvalidText(recognition.error)
                            AiScheduleRecognition.NoJson -> aiWebNoCourseText
                            AiScheduleRecognition.Truncated -> aiTruncatedText
                            AiScheduleRecognition.NoCourses -> aiWebNoCourseText
                            AiScheduleRecognition.ImageUnavailable -> aiWebReadErrorText
                            AiScheduleRecognition.NotConfigured -> aiNotConfiguredText
                        }
                    } finally {
                        if (aiWebRequestId == requestId) aiWebRecognizing = false
                    }
                }
            }
        }

        // AI 浮层作为全屏网页的下层页面：网页进/退场时随进度左移 1/3 让位
        //（设置页覆盖层同款视差）。浮层自身的两段式显隐与层内动效不受影响
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pageOverlayParallax(aiWebTransition),
        ) {
            AiImportSheet(
                visible = aiImportVisible,
                onDismissed = { aiImportMounted = false },
                onDismiss = {
                    aiImportVisible = false
                    aiRequestId++
                    aiJob?.cancel()
                    aiJob = null
                    aiAnalyzing = false
                    aiError = null
                    aiParsed = null
                    clearAiImage()
                    // 网页识别同样收场：取消在途请求，关掉网页
                    aiWebRequestId++
                    aiWebJob?.cancel()
                    aiWebJob = null
                    aiWebRecognizing = false
                    aiWebError = null
                    aiWebVisible = false
                },
                configured = aiConfigured,
                onOpenSettings = {
                    aiImportVisible = false
                    onDismiss()
                    onOpenAiSettings()
                },
                // 直接打开全屏网页页：地址栏在页内，用户可随时改网址
                onOpenWebImport = {
                    aiWebError = null
                    aiWebVisible = true
                },
                analyzing = aiAnalyzing,
                errorText = aiError,
                onAnalyze = onAiAnalyze,
                onStopAnalyze = {
                    aiRequestId++
                    aiJob?.cancel()
                    aiJob = null
                    aiAnalyzing = false
                    clearAiImage()
                },
                onImageChanged = { aiError = null },
            )
        }

        // 全屏教务网页：叠在 AI 浮层之上（页内自带底部地址栏）；确认弹窗在其后
        // 组合，因此识别成功后始终盖在网页上方。网页关闭/取消识别都取消在途请求。
        // 进/退场取设置页覆盖层同款整页滑动 + 下方 AI 浮层左移让位：退场播完才
        // 卸载，页面 DisposableEffect 到这时才销毁 WebView
        PageSlideOverlay(
            visible = aiWebVisible,
            state = aiWebTransition,
            modifier = Modifier.fillMaxSize(),
        ) {
            AiWebImportSheet(
                initialUrl = aiWebUrl,
                recognizing = aiWebRecognizing,
                errorText = aiWebError,
                // 底部模型 / 思考强度胶囊与对话浮层同源，切换后网页识别直接使用
                aiRepository = aiRepo,
                // 记住最近一次明确打开的地址，重开页面时直接加载
                onUrlChanged = { aiWebUrl = it },
                // 未导入就关闭全屏页：回到下方 AI 识别导入浮层（浮层保持打开）
                onDismiss = {
                    aiWebVisible = false
                    aiWebRequestId++
                    aiWebJob?.cancel()
                    aiWebJob = null
                    aiWebRecognizing = false
                    aiWebError = null
                },
                // 退场动画期间页面仍挂载：迟到的抓取结果不再触发识别
                //（旧「卸载即取消」语义，页面卸载推迟到退场播完）
                onExtract = { content -> if (aiWebVisible) onAiWebExtract(content) },
                onStopRecognize = {
                    aiWebRequestId++
                    aiWebJob?.cancel()
                    aiWebJob = null
                    aiWebRecognizing = false
                    aiWebError = null
                },
            )
        }

        // 识别结果确认：复用 Wakeup / 教务同一个导入确认弹窗（课程数 + 课表名）。
        // 取消留在本浮层（图片仍在）可重试；确认 → 仓库导入（ShareCodec 编码走既有
        // JSON 导入路径）→ 经 onImported 交调用方收链并激活
        var aiConfirmMounted by remember { mutableStateOf(false) }
        val aiConfirmVisible = aiParsed != null
        if (aiConfirmVisible) aiConfirmMounted = true
        if (aiConfirmMounted) {
            ScheduleImportConfirmDialog(
                title = stringResource(R.string.import_ai_confirm_title),
                courseCount = aiParsed?.courses?.size ?: 0,
                scheduleName = aiParsed?.name.orEmpty(),
                detailLine = aiConfirmDetailText,
                visible = aiConfirmVisible,
                onDismissed = { aiConfirmMounted = false },
                onCancel = {
                    aiParsed = null
                    aiNotes = ""
                    clearAiImage()
                },
                onConfirm = {
                    val parsed = aiParsed
                    aiParsed = null
                    aiNotes = ""
                    if (parsed != null) {
                        scope.launch {
                            when (
                                val r = repository.importSchedule(
                                    ShareCodec.encode(parsed, System.currentTimeMillis()),
                                )
                            ) {
                                is ReadResult.Ok -> {
                                    aiImportVisible = false
                                    // 网页识别成功后确认：连同全屏网页一起收起
                                    aiWebVisible = false
                                    clearAiImage()
                                    onImported(r.value)
                                }
                                is ReadResult.Err -> AppToasts.show(
                                    context,
                                    r.error.toEditMessage(context),
                                )
                            }
                        }
                    }
                },
            )
        }
    }
    // Wakeup 口令导入浮层：叠在导入浮层之上（粘贴分享文案 → 跑云端适配脚本）。
    // 关浮层 = 取消导入（onDismissed 取消协程，执行器 finally 销毁 WebView）
    var wakeupSheetMounted by remember { mutableStateOf(false) }
    if (wakeupSheetVisible) wakeupSheetMounted = true
    if (wakeupSheetMounted) {
        WakeupImportSheet(
            visible = wakeupSheetVisible,
            onDismissed = {
                wakeupSheetMounted = false
                // 浮层收场即取消在途导入：解析态一并复位（确认弹窗未开时无副作用）
                wakeupImporting = false
                wakeupImportJob?.cancel()
            },
            onDismiss = { wakeupSheetVisible = false },
            onConfirm = onWakeupImport,
            importing = wakeupImporting,
            progressText = wakeupProgressText,
        )
    }
    // 教务导入浮层：叠在导入浮层之上（账号与同步行 + 可导入学期单选）。学期列表
    // 随浮层打开拉取、卸载即弃；确认 → 拉课表映射 → 确认弹窗
    var schoolImportMounted by remember { mutableStateOf(false) }
    if (schoolImportVisible) schoolImportMounted = true
    LaunchedEffect(schoolImportVisible, schoolScheduleImport) {
        if (schoolImportVisible) {
            schoolSemesters = null
            schoolSemestersError = null
            // 入口始终显示：冷启动会话仍在 Loading 时用户也可能先打开浮层，
            // 等 scheduleImport 就绪后这里随 key 变化再拉一次学期
            loadSchoolSemesters()
        }
    }
    if (schoolImportMounted) {
        // 教务课表网页进/退场时，教务导入浮层作为下层页面随进度左移 1/3
        //让位（与 AI 浮层同款视差）；浮层自身显隐与层内动效不受影响
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pageOverlayParallax(schoolWebTransition),
        ) {
            SchoolImportSheet(
                visible = schoolImportVisible,
                onDismissed = {
                    schoolImportMounted = false
                    // 浮层收场即取消在途请求与解析态（同 Wakeup 输入浮层）
                    schoolImportJob?.cancel()
                    schoolImporting = false
                    schoolParsed = null
                    schoolSemesters = null
                    schoolSemestersError = null
                },
                onDismiss = { schoolImportVisible = false },
                onOpenAccountSync = onSchoolAccountClick,
                // 非空 = WebView 登录模式：账号卡下方追加教务课表页入口，
                // 同时浮层隐藏「不支持」横幅与确认胶囊
                onOpenWebViewTimetable = if (schoolWebViewImportMode) {
                    onSchoolWebViewImportClick
                } else {
                    null
                },
                accountStatus = schoolAccountStatus,
                // 已连接账户的带头像状态卡（与设置页「账号与同步」同款）
                account = schoolAccountCard,
                // 非空 = 当前登录方式不支持教务导入：浮层内横幅说明并拦截确认
                importBlockedReason = schoolImportBlockedText,
                semesters = schoolSemesters?.map { it.name }.orEmpty(),
                semestersLoading = schoolSemestersLoading,
                semestersError = schoolSemestersError?.let { schoolImportErrorTexts[it] },
                onRetrySemesters = loadSchoolSemesters,
                importing = schoolImporting,
                onConfirm = onSchoolImportConfirm,
            )
        }
    }
    // Wakeup 导入确认框：叠在输入浮层之上（两段式同删除确认框）；
    // 确认 → 仓库导入（复用 JSON 导入路径）→ 经 onImported 交调用方收链并激活
    var wakeupConfirmMounted by remember { mutableStateOf(false) }
    val wakeupConfirmVisible = wakeupParsed != null
    if (wakeupConfirmVisible) wakeupConfirmMounted = true
    if (wakeupConfirmMounted) {
        ScheduleImportConfirmDialog(
            title = stringResource(R.string.import_wakeup_confirm_title),
            courseCount = wakeupParsed?.courses?.size ?: 0,
            scheduleName = wakeupParsed?.name.orEmpty(),
            visible = wakeupConfirmVisible,
            onDismissed = { wakeupConfirmMounted = false },
            onCancel = { wakeupParsed = null },
            onConfirm = {
                val parsed = wakeupParsed
                wakeupParsed = null
                if (parsed != null) {
                    scope.launch {
                        when (val r = repository.importSchedule(
                            WakeupScheduleMapper.toShareJson(parsed),
                        )) {
                            is ReadResult.Ok -> {
                                wakeupSheetVisible = false
                                onImported(r.value)
                            }
                            is ReadResult.Err -> AppToasts.show(
                                context,
                                r.error.toEditMessage(context),
                            )
                        }
                    }
                }
            },
        )
    }
    // 教务导入确认框：叠在教务导入浮层之上（同 Wakeup 确认框的两段式）；
    // 确认 → 仓库导入（ShareCodec 编码走既有 JSON 导入路径）→ 经 onImported 交调用方
    var schoolConfirmMounted by remember { mutableStateOf(false) }
    val schoolConfirmVisible = schoolParsed != null
    if (schoolConfirmVisible) schoolConfirmMounted = true
    if (schoolConfirmMounted) {
        ScheduleImportConfirmDialog(
            title = stringResource(R.string.sync_import_confirm_title),
            courseCount = schoolParsed?.courses?.size ?: 0,
            scheduleName = schoolParsed?.name.orEmpty(),
            // 开学日为推算默认值：确认时展示，导入后仍可在课表设置里调整
            detailLine = schoolParsed?.let {
                stringResource(R.string.import_confirm_detail, it.termStart.toString())
            },
            visible = schoolConfirmVisible,
            onDismissed = {
                schoolConfirmMounted = false
                schoolConfirmBlockMounted = false
            },
            onCancel = { schoolParsed = null },
            onConfirm = {
                val parsed = schoolParsed
                schoolParsed = null
                if (parsed != null) {
                    scope.launch {
                        when (val r = repository.importSchedule(
                            ShareCodec.encode(parsed, System.currentTimeMillis()),
                        )) {
                            is ReadResult.Ok -> {
                                schoolImportVisible = false
                                onImported(r.value)
                            }
                            is ReadResult.Err -> AppToasts.show(
                                context,
                                r.error.toEditMessage(context),
                            )
                        }
                    }
                }
            },
        )
    }
    // 教务课表页：WebView 登录模式下从教务导入浮层进入（全屏页，组合序最后 =
    // 画在所有浮层之上）；页面内脚本回传原文 → 学校适配层映射成课表。
    // 转场取设置页覆盖层同款整页滑动 + 教务导入浮层左移让位（背后课表页不动）：
    // 退场播完才卸载，页面 DisposableEffect 到这时才销毁 WebView
    PageSlideOverlay(
        visible = schoolWebVisible,
        state = schoolWebTransition,
        modifier = Modifier.fillMaxSize(),
    ) {
        val spec = schoolWebViewTimetable
        val importService = schoolScheduleImport
        if (spec != null) {
            SchoolTimetableWebViewSheet(
                spec = spec,
                onDismiss = { schoolTimetableVisible = false },
                // 网页方式导入：页面脚本回传原文 → 学校适配层映射成课表 →
                // 关页面并复用既有教务导入确认框（确认后走 JSON 导入路径落库）
                onExtract = if (spec.importScript != null) {
                    { raw ->
                        // 退场动画期间页面仍挂载：用户已关页时丢弃迟到的抓取结果
                        //（旧「卸载即取消」语义，页面卸载推迟到退场播完）
                        if (schoolTimetableVisible) {
                            when (val r = importService.importFromWebTimetable(raw)) {
                                is ImportOutcome.Ok -> {
                                    schoolTimetableVisible = false
                                    schoolParsed = r.schedule
                                }
                                ImportOutcome.NoCourses ->
                                    AppToasts.show(context, schoolNoCoursesToast)
                                is ImportOutcome.Failed -> AppToasts.show(
                                    context,
                                    schoolImportErrorTexts[r.error] ?: schoolNoCoursesToast,
                                )
                            }
                        }
                    }
                } else {
                    null
                },
            )
        }
    }
}
