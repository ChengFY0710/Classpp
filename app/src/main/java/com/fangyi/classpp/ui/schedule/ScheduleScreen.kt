package com.fangyi.classpp.ui.schedule

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.unit.round
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.FieldReason
import com.fangyi.classpp.data.OpResult
import com.fangyi.classpp.data.ReadResult
import com.fangyi.classpp.data.ScheduleError
import com.fangyi.classpp.data.ScheduleJson
import com.fangyi.classpp.data.ScheduleRepository
import com.fangyi.classpp.data.ScheduleValidator
import com.fangyi.classpp.data.TagRepository
import com.fangyi.classpp.data.TodoFilter
import com.fangyi.classpp.data.TodoOpResult
import com.fangyi.classpp.data.TodoReadResult
import com.fangyi.classpp.data.TodoRepository
import com.fangyi.classpp.data.ai.AiChatRepository
import com.fangyi.classpp.data.expandRepeatOccurrences
import com.fangyi.classpp.data.filterTodos
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.ScheduleFile
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoGroup
import com.fangyi.classpp.data.model.overlappingCourses
import com.fangyi.classpp.data.model.occupiedSlotIds
import com.fangyi.classpp.data.sync.SchoolRegistry
import com.fangyi.classpp.data.withMatchedCourseTag
import com.fangyi.classpp.ui.LocalToday
import com.fangyi.classpp.ui.LocalTodayState
import com.fangyi.classpp.ui.components.BottomFadeScrim
import com.fangyi.freshui.component.ActionRow
import com.fangyi.freshui.component.ActionRowItem
import com.fangyi.freshui.component.EmptyState
import com.fangyi.freshui.component.EmptyStateActionButton
import com.fangyi.freshui.component.LoadingOverlay
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.LocalPageOverlayTransform
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.TabTransitionState
import com.fangyi.freshui.motion.pageOverlayParallax
import com.fangyi.freshui.motion.rememberPageOverlayTransitionState
import com.fangyi.freshui.component.NavReserve
import com.fangyi.classpp.ui.note.CalendarPickerHost
import com.fangyi.classpp.ui.note.NewTodoSheet
import com.fangyi.classpp.ui.note.TodoDetailSheet
import com.fangyi.classpp.ui.note.rememberAddToAlarm
import com.fangyi.classpp.ui.note.rememberCalendarAddState
import com.fangyi.classpp.ui.note.rememberTodoAttachmentOpener
import com.fangyi.classpp.ui.note.todoAttachmentSources
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.accentSpec
import com.fangyi.freshui.theme.isDarkTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** [selectedWeek] 的「未初始化」哨兵：0 与负数都是合法周号（开学前的日历周），故取最小值 */
private const val WEEK_UNSET = Int.MIN_VALUE

/**
 * 页索引 ↔ 周号换算：最左页（页 0）= [firstPageWeek]——开学前是今周所在的日历周
 * （原始周号 ≤ 0，天然不可左越），学期中/后是第 1 周——向右每周一页直到学期最后一周。
 */
private fun pageOfWeek(week: Int, firstPageWeek: Int): Int = week - firstPageWeek

private fun weekOfPage(page: Int, firstPageWeek: Int): Int = page + firstPageWeek


/**
 * 课表页：可折叠头部（顶栏行/日期行/星期行）+ 课表网格。
 * 折叠状态由 [CollapseState] 的 NestedScrollConnection 驱动，跟手折叠/展开。
 *
 * 网格与顶栏为叠层（Box）：网格铺满全屏并经 contentPadding.top 让位于顶栏，
 * 折叠后内容从顶栏背后滚过，顶栏通过 Haze 对其做背景模糊（随日期带渐隐同步渐入）。
 *
 * 网格内容区是横向 Pager（每周一页，见 [CourseGrid]）：左右滑动跟手翻上一周/下一周，
 * 顶栏是叠层里的独立一层，翻页期间位置与内容均不动，只在拖动过半时随周次更新文案。
 *
 * [editing] 为编辑态：复用同一可折叠顶栏，顶栏左右换成取消 / 保存，日期带保留、翻周与
 * 周数胶囊照常可用；底部导航栏隐藏后，页面底部上移出现 [ActionRow]（导入 / 切换 / 设置）；
 * 空位渲染添加卡片，点它开弹窗加课。改动只落进 [ScheduleEditSession] 的草稿，
 * 点保存才写回仓库，取消（或返回键）整份丢弃。
 *
 * [onOverlayOverNavBarChange]：需要盖住底部导航栏的全屏浮层（课程详情/课程详情内的
 * 待办详情与编辑待办/新建课表/教务课表网页）以及编辑态底部动作行（含退场）在场与否。
 * 导航栏在组合顺序上位于本页之上、会画在浮层头顶，故由调用方以「藏」实现「盖」——
 * 浮层入场即上报、退场动画播完（卸载）才解除。
 *
 * [tabTransition]：tab 转场状态只读视图（ui.navigation 的 TabPager 状态机）。非空时顶栏
 * （浏览 / 编辑共用同一头部）启用「转场冻结层」——转场进行中重放就位帧、绕开 haze 对
 * 中间态几何的重采样，杜绝快速切 tab 时顶栏毛玻璃闪白/闪黑（详见 ui.motion 的 transitionFreeze）。
 *
 * 数据来自 [repository]（null = 尚未加载完成，显示指示器）；
 * 无激活课表时显示空状态，「创建课表」按钮打开 [NewScheduleSheet] 新建首份课表，
 * 其「导入」卡与有课表时的编辑栏「导入」按钮共用页面末尾的 [ScheduleImportSheets]
 * 唤起导入课表浮层（导入落库成功即激活新课表，空态翻转为网格）。
 */
@Composable
fun ScheduleScreen(
    modifier: Modifier = Modifier,
    repository: ScheduleRepository? = null,
    todoRepository: TodoRepository? = null,
    // 标签仓库：待办详情浮层的标签配色（用户标签）与编辑浮层的标签选择（同待办页/日程页）
    tagRepository: TagRepository? = null,
    editing: Boolean = false,
    onEditingChange: (Boolean) -> Unit = {},
    onOverlayOverNavBarChange: (Boolean) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    // 教务导入浮层「账号与同步」：收起浮层串、编辑态取消更改后由调用方转到设置页-账号与同步
    onOpenAccountSync: () -> Unit = {},
    // AI 识别导入浮层的数据源与设置出口：未配置引导态读 configured，按钮直达设置页 AI 子页
    aiChatRepository: AiChatRepository? = null,
    onOpenAiSettings: () -> Unit = {},
    // 学校注册表：教务导入的账号状态、拦截原因与取数编排全部来自活跃会话的
    // `scheduleImport` 槽位（可选能力）。null = 容器未装配，按未连接展示
    schools: SchoolRegistry? = null,
    tabTransition: TabTransitionState? = null,
    // 课程卡片高度倍率状态（MainActivity 持有、个性化页 / 课表外观浮层滑条写入；网格
    // 行高随每节时长伸缩，倍率整体缩放）：单份实时状态同时喂 CourseGrid 与外观浮层，
    // State 实例透传、本屏不读 .value——滑条拖动时 ScheduleScreen 整体 skip，只有
    // CourseGrid 与浮层滑条重组重排，课表滑到哪就呈现到哪
    cardHeights: State<CardHeightScales> = mutableStateOf(CardHeightScales()),
    // 课程卡片「显示教师」开关（MainActivity 持有、个性化页写入）：State 实例透传纪律同上
    showTeacher: State<Boolean> = mutableStateOf(true),
    // 课程卡片「显示课程备注」开关（MainActivity 持有、个性化页写入）：State 实例透传纪律同上
    showCourseNote: State<Boolean> = mutableStateOf(true),
    // 网格线显示开关（MainActivity 持有、个性化页写入）：State 实例透传纪律同上
    showGridLines: State<Boolean> = mutableStateOf(true),
    // 课表样式（MainActivity 持有、个性化页写入）：State 实例透传纪律同上。
    // 网格在 CourseGrid 内读取（叶片读值），顶栏只需离散切换的纯枚举
    cardStyle: State<ScheduleCardStyle> = mutableStateOf(ScheduleCardStyle.SimplePremium),
    // 课程卡片圆角（MainActivity 持有、个性化页 / 课表外观浮层滑条写入）：State 实例
    // 透传纪律同上，值只在 CourseGrid 与外观浮层叶子内读取（两边同读一份实时状态）
    cardCornerRadius: State<Float> = mutableStateOf(CourseCardCornerPreferences.DefaultRadius),
    // 课程卡片文字大小倍率（MainActivity 持有、个性化页 / 课表外观浮层滑条写入）：
    // State 实例透传纪律同上，值只在 CourseGrid 与外观浮层叶子内读取
    cardTextScale: State<Float> = mutableStateOf(CourseCardTextScalePreferences.DefaultScale),
    // 课表页背景图设置（MainActivity 持有、个性化页写入）：背景是整页离散切换，
    // 模式/图片变化时本屏随整体重组一次，值在组合期读取
    scheduleBackground: State<ScheduleBackgroundSettings> =
        mutableStateOf(ScheduleBackgroundSettings()),
    // ——— 课表外观浮层（顶栏「更多」→「课表外观」）的写回回调 ———
    // 与个性化页同源接线：滑条与网格同读上面那一份状态（拖到哪课表就呈现到哪），
    // 变化经这些回调写回状态并在 MainActivity 内即时落盘，与个性化页零分叉
    onCardHeightsChange: (CardHeightScales) -> Unit = {},
    onCardCornerRadiusChange: (Float) -> Unit = {},
    onCardTextScaleChange: (Float) -> Unit = {},
    onShowTeacherChange: (Boolean) -> Unit = {},
    onShowCourseNoteChange: (Boolean) -> Unit = {},
    onShowGridLinesChange: (Boolean) -> Unit = {},
    onScheduleCardStyleChange: (ScheduleCardStyle) -> Unit = {},
    onScheduleBackgroundChange: (ScheduleBackgroundSettings) -> Unit = {},
    scheduleColorMode: State<ScheduleColorMode> =
        mutableStateOf(ScheduleColorMode.FollowWallpaper),
    onScheduleColorModeChange: (ScheduleColorMode) -> Unit = {},
    // 跟随模式的当日台历图片：根层（rememberScheduleFollowDayImage）统一解析后下传，
    // 根层配色与页内渲染共用同一份结果，不再各开一条 prefs 监听与一次 IO 解析
    followDayImage: String? = null,
    // 页内 OverlaySheet 家族的深浅主题（应用全局深浅，MainActivity 传 app 级 darkTheme）：
    // 背景图颜色模式只覆盖课表页内容与导航栏，浮层不随壁纸深浅——叠层选择卡/输入卡
    // 随所属浮层同源（见 ScheduleOverlayTheme）
    overlayDarkTheme: Boolean = false,
) {
    // get() 返回即 bootstrap 完成，此分支仅首帧毫秒级；早返回后下方 smart cast 为非空
    if (repository == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    var selectedWeek by rememberSaveable { mutableIntStateOf(WEEK_UNSET) }

    // 「今天」动态跟随：跨天自动前进（前台挂过夜、后台存活数日）——共享源见
    // [rememberTodayState]（AppTheme 注入，待办页同源）。读 State 而非裸值：
    // Date 语义取本地正午——日期比较与日号显示不受时刻影响
    val todayIsoState = LocalTodayState.current
    val todayIso = todayIsoState.value
    val today = todayIso.toUiDate()

    // State 对象本身稳定（remember），供 Pager 的 pageCount 闭包长期读取；schedule 为当前值
    val scheduleState = repository.activeSchedule.collectAsState()
    val schedule = scheduleState.value
    // 全部课表（切换浮层列表数据源）
    val schedulesState = repository.schedules.collectAsState()
    // 待办仓库仅供课程详情浮层展示该课程标签下的待办；未注入（预览/首帧）视为空列表
    val todosState = todoRepository?.todos?.collectAsState()
    // 展示用待办：课程中心同步的待办匹配到激活课表课程时直接并入对应课程标签——与待办页/
    // 日视图同一派生口径（见 withMatchedCourseTag），课程详情浮层按课程名关联待办直接命中
    val rawTodos = todosState?.value ?: emptyList()
    val courseTagNameSet = remember(schedule) { schedule?.courses?.map { it.name }?.toSet() ?: emptySet() }
    val todos = remember(rawTodos, courseTagNameSet) {
        rawTodos.map { it.withMatchedCourseTag(courseTagNameSet) }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // 新建课表浮层（无激活课表的空态专用）：开关在空态分支（按钮打开）与 Scaffold 末尾
    // （承载块关闭）两处读写，挂在页面顶层；挂载与可见性分离的两段式关闭同其他浮层
    var newScheduleVisible by rememberSaveable { mutableStateOf(false) }
    var newScheduleMounted by remember { mutableStateOf(false) }

    // 导入课表浮层家族（ScheduleImportSheets，挂页面末尾）与切换课表浮层的屏级开关：
    // 编辑栏「导入」（有课表）与新建浮层「导入」卡（空态）都只翻 importSheetVisible，
    // 子浮层与导入运行态由宿主自持。开关上提到顶层是因为导入落库成功的激活路径
    // （onImportedSchedule）要在空态/网格两个分支之外做分支处理
    var importSheetVisible by rememberSaveable { mutableStateOf(false) }
    // 切换课表浮层：开关、待切换目标（非空 = 脏草稿确认打开）、新建表单浮层开关
    //（叠在切换课表上，两段式挂载见浮层处；新建失败走系统 Toast，无表单内联错误）
    var switcherVisible by rememberSaveable { mutableStateOf(false) }
    var pendingSwitchId by rememberSaveable { mutableStateOf("") }
    var switcherCreateVisible by rememberSaveable { mutableStateOf(false) }
    // 导入流程全屏网页（教务课表页/拾光网页）的导航栏让位上报落点：宿主只写这一状态，
    // 页面末尾统一与新建浮层的让位合并成一次上报——两个上报源直写会把对方的 false
    // 提前落场（如空态下网页退场会撤掉仍在前场的新建浮层让位）
    var importNavOverlayActive by remember { mutableStateOf(false) }
    // 全屏网页转场进度：设置页同款右滑进出场。进度实例挂在页面顶层：背后的课表页
    // 按它做视差（与教务课表页共用同一条课表页视差通道），导入宿主内的全屏网页页
    // 也读同一实例，进/退场才同步
    val aiWebTransition = rememberPageOverlayTransitionState()
    val schoolWebTransition = rememberPageOverlayTransitionState()

    // ——— 网格交互的瞬时状态（原网格分支声明上提）：统一切换路径（performSwitch /
    // requestSwitch）要在顶层定义（导入落库的激活也要走它，见 onImportedSchedule），
    // 被其复位的状态必须同层可见；网格分支照旧读写，语义不变 ———
    // 待添加的格子：[dayOfWeek, slotId]；空 = 添加面板未打开
    var addTarget by rememberSaveable { mutableStateOf(listOf<Int>()) }
    // 正在编辑的课程 id（点已有课卡进入）；空 = 编辑面板未打开。
    // 编辑条目从草稿反查，删除后反查落空 → 面板自动关闭
    var editTargetId by rememberSaveable { mutableStateOf("") }
    // 长按菜单：被长按卡的 id + 窗口坐标；空 = 菜单未打开。
    // 刻意不 rememberSaveable——菜单是瞬时 UI，旋转重建就收起（Rect 也不可存）
    var menuAnchor by remember { mutableStateOf<CardMenuAnchor?>(null) }
    // 菜单可见性，与锚点拆两态：收起只翻它，锚点保留到退场播完（onExitFinished 清）——
    // 退场 150ms 里菜单内容稳定、行点击动作仍可命中（动作用得上锚点里的 id/坐标）
    var menuVisible by remember { mutableStateOf(false) }
    // 选择要编辑的交替课程：被点卡片的 id；空 = 弹窗未打开
    var chooserSourceId by rememberSaveable { mutableStateOf("") }
    // 新建交替课程：源课 id（长按菜单进来）；空 = 面板未打开
    var alternateSourceId by rememberSaveable { mutableStateOf("") }

    // ——— 编辑态事务：保存提交 / 取消整库回滚 ———
    // 进入编辑时整库快照一次（全部课表 + 激活 id；JSON 存 saveable，进程重建后取消仍可回滚）。
    // 编辑期间的切换/设置/新建/删除/导入照旧即时落库，取消时以快照一次性恢复，保存则自然保留；
    // 方案库（timeSchemes）不在回滚范围：保存方案在浮层内确认即持久化，不受编辑保存/取消控制
    var editBaselineJson by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(editing) {
        if (editing) {
            // 进程死亡重建：基线已随 saveable 回来，不重拍（重拍会把切换/设置的中间态固化为基线）
            if (editBaselineJson.isEmpty()) {
                editBaselineJson = ScheduleJson.encodeStorage(repository.snapshot())
            }
        } else {
            editBaselineJson = ""
        }
    }

    val persistFailedToast = stringResource(R.string.error_persist_failed)

    // 取消编辑：恢复进入编辑前的整库快照（切换/设置/新建/删除/导入一并回滚），再退出编辑态。
    // 方案库除外：保存方案在浮层内确认即落库，不随编辑取消回滚（见 restoreEditBaseline）。
    // 基线先置空：连点取消/返回不会触发两次恢复；恢复失败仅 Toast（磁盘写失败极罕见），仍退出
    fun cancelEdit() {
        val baseline = editBaselineJson
        editBaselineJson = ""
        if (baseline.isEmpty()) {
            onEditingChange(false)
            return
        }
        scope.launch {
            val restored = repository.restoreEditBaseline(
                ScheduleJson.decodeStorage<ScheduleFile>(baseline),
            )
            if (restored is OpResult.Err) {
                Toast.makeText(
                    context,
                    persistFailedToast,
                    Toast.LENGTH_SHORT,
                ).show()
            }
            onEditingChange(false)
        }
    }

    // 无激活课表（如从切换浮层删空全部课表）时编辑态已无意义：网格与编辑栏都随之消失，
    // 若停留在编辑态，底部导航栏会一直隐藏（它的显隐跟着编辑态走）——走取消路径自动退出。
    // 删除已同步移出编辑基线（不可撤销），回滚不会使被删课表复活，退出后直接落空态
    LaunchedEffect(schedule) {
        if (schedule == null && editing) cancelEdit()
    }

    // ——— 编辑态：草稿只活在 UI 层，点保存才写回仓库 ———
    // 会话随 editing 重开（进来时取当前课表），退出即换成占位会话、草稿丢弃；
    // Saver 连 active 一起存，故旋转/进程重建不会把恢复出来的草稿清掉。
    // inputs 含 schedule.id：切换激活课表时 inputs 变化 → 旧会话连同草稿一起
    // 被丢弃、以新课表的课程快照重建——切换即隐式"丢弃旧草稿、开始编辑新课表"。
    // 会话处于编辑态事务内（见顶部 editBaselineJson）：其余课表/设置的改动虽即时
    // 落库，取消时都会随整库快照一并回滚，保存则随课程草稿一起保留。
    // 声明上提到页面顶层：下方顶层统一切换路径要读 editSession 做脏检查；空态
    //（schedule == null）键为空串且恒为占位会话（编辑态在空态会被自动取消）
    val session: ScheduleEditSession = rememberSaveable(
        editing,
        schedule?.id ?: "",
        saver = ScheduleEditSession.Saver,
    ) {
        if (editing && schedule != null) {
            ScheduleEditSession(
                draft = schedule.courses,
                draftAdjustments = schedule.adjustments,
            )
        } else {
            ScheduleEditSession.Inactive
        }
    }
    val editSession: ScheduleEditSession? = session.takeIf { it.active }

    // 编辑态底部动作行（导入 / 切换 / 设置）：等底部导航栏退场（Motion.EditMillis）后再上移出现；
    // 退场时动作行先滑下，期间经 onOverlayOverNavBarChange 继续让导航栏让位，滑完再恢复导航栏
    val editActionRowVisibility = remember {
        MutableTransitionState(editSession != null)
    }
    editActionRowVisibility.targetState = editSession != null
    val editActionRowMounted =
        editActionRowVisibility.currentState || editActionRowVisibility.targetState

    // 切换激活课表：关浮层、清脏确认，并把依赖旧草稿的瞬时状态全部复位——
    // 旧草稿的格子/编辑目标 id 在新课表里没有意义；selectedWeek 复位为未初始化，
    // 让选周逻辑（week 计算）重新按新课表的学期位置落周。
    // 声明上提到页面顶层：导入落库成功的激活路径（onImportedSchedule）在空态/网格
    // 两个分支之外做分支处理，网格态要复用它
    val performSwitch: (String) -> Unit = { id ->
        pendingSwitchId = ""
        switcherVisible = false
        switcherCreateVisible = false
        importSheetVisible = false
        addTarget = emptyList()
        editTargetId = ""
        chooserSourceId = ""
        alternateSourceId = ""
        menuAnchor = null
        menuVisible = false
        selectedWeek = WEEK_UNSET
        scope.launch {
            // 先关浮层再落盘：id 取自列表故 NotFound 不可达，落盘失败提示后重开浮层即可重试
            val r = repository.setActiveSchedule(id)
            if (r is OpResult.Err) {
                Toast.makeText(
                    context,
                    r.error.toEditMessage(context),
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }
    // 统一切换入口（行点击 / 导入 / 新建成功）：草稿有改动先弹丢弃确认。
    // 脏检查同时看课程与调课草稿——只改了调课/调休也算未保存的修改，
    // 否则切换会静默丢掉它们（重建会话后调课草稿不复存在）。
    // 空态（schedule == null）没有草稿可丢：直接切换
    val requestSwitch: (String) -> Unit = { id ->
        if (schedule == null || id != schedule.id) {
            if (schedule != null && editSession?.hasChanges(schedule) == true) {
                pendingSwitchId = id
            } else {
                performSwitch(id)
            }
        }
    }
    // 导入落库成功（ScheduleImportSheets 回调）：收起导入浮层并激活导入的课表。
    // 有激活课表走统一切换路径（脏草稿先确认）；空态没有草稿与网格态要复位，
    // 直接落盘激活——空态翻转为网格，新建浮层一并收起
    val onImportedSchedule: (String) -> Unit = { id ->
        importSheetVisible = false
        if (schedule == null) {
            newScheduleVisible = false
            scope.launch { repository.setActiveSchedule(id) }
        } else {
            requestSwitch(id)
        }
    }

    // 今周原始周号（按日历周对齐，第 1 周 = 开学所在日历周）：开学前 ≤ 0——开学前的每个
    // 日历周都是一页「第 0 周」，最左页始终是当今周；学期后 > 总周数 → 无今周（默认停末周）
    val todayWeek: Int? = schedule?.let { s ->
        (((todayIso.mondayOfWeek() - s.termStart.mondayOfWeek()) / 7).toInt() + 1)
            .takeIf { it <= s.totalWeeks }
    }
    // 最左页的周号：开学前 = 今周（第 0 周区段的第一页），学期中/后 = 第 1 周
    val firstPageWeek: Int = if (todayWeek != null && todayWeek < 1) todayWeek else 1

    // 选周：WEEK_UNSET=未初始化 → 落到今周（学期后取末周）；学期起止被设置页修改后
    // 自动钳制到新范围（下界 = 最左页的周号）
    val week = when {
        schedule == null -> 1
        selectedWeek == WEEK_UNSET -> todayWeek ?: schedule.totalWeeks
        else -> selectedWeek.coerceIn(firstPageWeek, schedule.totalWeeks)
    }
    LaunchedEffect(week) {
        if (selectedWeek != week) selectedWeek = week
    }

    // 顶栏显示周：常规换周即时跟随 week；跨多周跳转例外——起手要先把旧周录进捕获层、
    // 再瞬移并整页组合目标页，最重的一帧正好压在换字动画开场，提前翻顶栏会让周数胶囊
    // 宽度/日期交叉的快速前段被整段吃掉。跳转路径在目标页落位（scrollToPage 返回）后
    // 才对齐，换字动画与 520ms 滑入同帧起播（与跨日跳转「首帧留给起手帧」同一纪律）。
    // 初始值挂「课表是否就绪」：空态加载完成的那一帧就落到正确周，不闪一帧旧周
    var headerWeek by remember(schedule == null) { mutableIntStateOf(week) }

    // 顶栏日期：查看今周（含开学前的第 0 周）显示今天，其它周显示该周周一；
    // 头部日期标题与星期高亮均由 date 驱动，随之联动（格式仍为 #月#日 周X）
    val headerDate = if (schedule != null && headerWeek != todayWeek) {
        remember(schedule, headerWeek) {
            repository.datesForWeek(schedule.id, headerWeek).first().toUiDate()
        }
    } else {
        today
    }

    // 节次：结构性数据，随 schedule 换新而变；实例只建一次，避免翻页期三页无谓重组
    val timeSlots = if (schedule != null) {
        remember(schedule) { schedule.slots.toUiSlots() }
    } else {
        emptyList()
    }

    // 卡片高度倍率区间的参考节：当前显示课程（编辑态取草稿）与调课目标占用的最长节次，
    // 无课回退全部节次最长值；与滑条下限、网格倍率同源，不随换周跳动
    val cardHeightReferenceMinutes = remember(
        schedule,
        timeSlots,
        editSession?.courses,
        editSession?.adjustments,
    ) {
        timeSlots.referenceDurationMinutes(
            occupiedSlotIds(
                courses = editSession?.courses ?: schedule?.courses.orEmpty(),
                adjustments = editSession?.adjustments ?: schedule?.adjustments.orEmpty(),
            ),
        )
    }

    val density = LocalDensity.current
    val maxCollapsePx = with(density) { TopBarHeight.toPx() }
    val collapseState = rememberCollapseState(maxCollapsePx)

    val listState = rememberLazyListState()
    val hazeState = rememberHazeState()
    // 页面底（明快清新取 surface，与展开态顶栏带互换）：Scaffold、玻璃采样底色与底部
    // 渐隐遮罩共用；样式为离散切换，这里读一次值、切换时随整屏重组一次
    val pageBackground = cardStyle.value.pageBackground()
    // 背景图：mode / image 为离散切换、亮度与模糊为滑条连续值——各用派生 State
    // 收窄订阅：mode / image 变化才重组本页；亮度与模糊值只经 State 下传、背景层绘制期读，
    // 拖动滑条不重组整页
    val backgroundMode by remember(scheduleBackground) {
        derivedStateOf { scheduleBackground.value.mode }
    }
    val backgroundImage by remember(scheduleBackground) {
        derivedStateOf { scheduleBackground.value.image }
    }
    val backgroundBrightness = remember(scheduleBackground) {
        derivedStateOf { scheduleBackground.value.brightness }
    }
    // 亮度滤镜：按亮度值派生一次、亮度不变时复用同一 ColorFilter 实例。背景层与
    // 课程卡在绘制期各读自己的共享滤镜（见 ScheduleBackgroundLayer / ScheduleCardFrost），
    // 滚动与任何重绘帧不再各自新建 ColorMatrix / ColorFilter（含 native 对象）
    val backgroundFilter = remember(backgroundBrightness) {
        derivedStateOf { brightnessColorFilter(backgroundBrightness.value) }
    }
    // 磨砂卡面亮度档：去掉 18% 白/黑纱，改为纯亮度缩放位图（浅色提亮 +45%、深色压暗 −45%）；
    // 浅色页保留 60% 半透明卡底，深色页不叠卡底
    val dark = MaterialTheme.isDarkTheme
    val cardFrostBoost = if (dark) -CardFrostBrightnessDelta else CardFrostBrightnessDelta
    // 局部亮度滤镜：背景亮度档 × 卡面亮度档；与 backgroundFilter 同样派生共享实例，
    // 所有磨砂卡（简约高级 / 明快清新 / 添加卡）在绘制期读取（亮度不变时零分配）
    val frostBrightnessFilter = remember(backgroundBrightness, cardFrostBoost) {
        derivedStateOf { brightnessColorFilter(backgroundBrightness.value, cardFrostBoost) }
    }
    val backgroundBlur = remember(scheduleBackground) {
        derivedStateOf { scheduleBackground.value.blur }
    }
    // 顶栏展开态模糊样式（离散切换）：派生 State 收窄订阅，亮度/模糊滑条拖动不牵动本页
    val backgroundTopBarBlurStyle by remember(scheduleBackground) {
        derivedStateOf { scheduleBackground.value.topBarBlurStyle }
    }
    val backgroundImageVisible = backgroundMode != ScheduleBackgroundMode.None
    // 顶栏底缘横线（日期带顶部）：有背景图且顶栏展开为渐变模糊时仅随网格线开关显示
    //（渐变磨砂底缘渐隐到 0，关掉网格线时横线压在照片上会显得突兀）
    val dateBandTopLineOnlyWhenGridLines = backgroundImageVisible &&
        backgroundTopBarBlurStyle == ScheduleTopBarBlurStyle.Gradient
    // 预模糊位图：IO 线程烘焙背景档/卡片档纹理，模糊度去抖（见 ScheduleBackgroundBlur.kt）。
    // 不再有全屏 RenderEffect 与逐卡 Haze 模糊，绘制期只贴图。[blurredBackground] 是
    // 稳定 State：烘焙完成只重构背景层自身与各卡绘制，不触发本屏/网格整树重组
    val blurredBackground = rememberScheduleBlurredBitmaps(
        mode = backgroundMode,
        customImage = backgroundImage,
        followDayImage = followDayImage,
        blur = backgroundBlur,
    )
    // 背景图层窗口位置：背景层布局回调写入，课程卡按「卡片窗口位置 − 它」裁剪磨砂位图
    val backgroundLayerPosition = remember { mutableStateOf<IntOffset?>(null) }
    // 课程卡磨砂绘制源：背景图在场即非空（纹理经 State 在绘制期读，未就绪/低版本时
    // 只留半透明卡底）；实例只随设置对象变化，滚动与烘焙完成都不牵动网格重组
    val cardFrost = remember(
        blurredBackground.bitmaps,
        frostBrightnessFilter,
        backgroundLayerPosition,
    ) {
        if (!backgroundImageVisible) {
            null
        } else {
            ScheduleCardFrost(
                blurred = blurredBackground.bitmaps,
                frostBrightnessFilter = frostBrightnessFilter,
                backgroundPosition = backgroundLayerPosition,
            )
        }
    }
    val backgroundLayer: (@Composable () -> Unit)? = if (backgroundImageVisible) {
        {
            ScheduleBackgroundLayer(
                mode = backgroundMode,
                customImage = backgroundImage,
                followDayImage = followDayImage,
                brightnessFilter = backgroundFilter,
                blurred = blurredBackground.bitmaps,
                // 模糊 0 / 低版本的冷启动预解码原图：首帧直接贴，不再等 Coil
                sharp = blurredBackground.sharp,
                probing = blurredBackground.probing,
                modifier = Modifier.onGloballyPositioned { coords ->
                    backgroundLayerPosition.value = coords.positionInWindow().round()
                },
            )
        }
    } else {
        null
    }
    // 顶栏周数胶囊的玻璃：与整条顶栏的磨砂同一采样源（下面根容器的 hazeSource）——
    // 网格从顶栏下滚过，玻璃才有东西可折射；胶囊在采样节点之外，玻璃不会照见自己。
    // 开关判定收在材质层（glassSurface / glassPressFeedback），这里只传状态

    // 顶栏实测高度（含状态栏 inset）→ 网格顶部留白。编辑态复用同一可折叠顶栏，
    // 实测高度已包含折叠后的顶栏行与编辑动作行；onGloballyPositioned 持续校正，
    // 首次进入用估算值，首帧绘制前即会校正
    var headerHeight by remember { mutableStateOf(HeaderHeightGuess) }
    val bandHeightPx = with(density) { DateBandHeight.toPx() }
    // 与日期带渐隐同步：index==0 时 offset/bandHeight 爬升，带滚过后恒为 1。
    // 保持为 State 原样下传（不在组合期 by 委托取值）：顶栏 / 编辑栏在绘制期与
    // Haze Style 块内读它，渐隐窗口内滚动不触发重组，也不重建 HazeBlurStyle
    val blurProgressState = remember(bandHeightPx) {
        derivedStateOf {
            if (listState.firstVisibleItemIndex == 0) {
                (listState.firstVisibleItemScrollOffset / bandHeightPx).coerceIn(0f, 1f)
            } else {
                1f
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        // 统一不避让横向 inset：内容全宽出血；纵向由头部与网格自理
        contentWindowInsets = WindowInsets(0),
        // 页面底随课表样式：简约高级 background、明快清新 surface
        containerColor = pageBackground,
    ) { contentPadding ->
        // contentWindowInsets = WindowInsets(0)：padding 恒为 0；显式消费以满足 Scaffold
        // 的内容内距约定，纵向 inset 仍由头部与网格自理
        if (schedule == null) {
            // 空状态：不组合头部与网格，「创建课表」按钮打开新建课表浮层；
            // 背景图照常垫底（空态也是课表页），内容卡由不透明组件承载
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                backgroundLayer?.invoke()
                EmptyScheduleContent(
                    onCreateSchedule = { newScheduleVisible = true },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        } else {
            // ——— 内容区横向翻周 ———
            // 初始页即目标周：Pager 只在有课表时创建，避免首帧从第 1 周跳变到当前周。
            // pageCount 刻意读 State 而非局部值：该闭包在创建时被 Pager 捕获，
            // 读局部值会让学期起止修改后的周数变化（如 20 → 25 周）不再生效
            val pagerState = rememberPagerState(initialPage = pageOfWeek(week, firstPageWeek)) {
                // 闭包创建时捕获：读 State + 现算最左页，页数才跟得上学期起止修改、开学翻转
                // 与跨天（今周前进）。todayIso 必须经 State 现读——捕获普通值会冻结在创建那一刻
                scheduleState.value?.let { s ->
                    val cw = repository.calendarWeek(s.id, todayIsoState.value)
                    val first = if (cw != null && cw < 1) cw else 1
                    s.totalWeeks - first + 1
                } ?: 1
            }

            // 每周页内容（纯函数、无 I/O）：key=schedule 覆盖置灰开关/时段/天数/学期等全部变更源——
            // 任意 mutator 成功都会发布新的 Schedule 实例，记忆随之失效、同帧刷新。
            // 入参是**页索引**：页 → 周的换算在此处做（CourseGrid 不感知周号）
            val contentForPage: (Int) -> WeekPageContent = remember(schedule, todayWeek, today) {
                { page ->
                    val pageWeek = weekOfPage(page, firstPageWeek)
                    val dates = repository.datesForWeek(schedule.id, pageWeek)
                    WeekPageContent(
                        week = pageWeek,
                        // 先解析再按开关过滤：同格只留当周那张卡，非本周的交替课只剩色条，
                        // 关掉「显示本周不上的课」也照旧看得到这格还有别的课
                        // （第 0 周 = 开学前的当今周，整页视为不上课 → 全灰/按开关隐藏）
                        courses = repository.coursesForWeek(schedule.id, pageWeek)
                            .toWeekCards(schedule.showInactiveCourses),
                        // 天数即列数：仓库按 daysPerWeek 返回 5 或 7 个日期，网格与星期行同步列数
                        dates = dates.map { it.toUiDate() },
                        // 与顶栏日期同规则：查看今周（含第 0 周）高亮今天，其它周高亮该周周一
                        // （越界周 dates 为空时退回今天，页内无日期带可高亮）
                        highlightDate = if (pageWeek == todayWeek) {
                            today
                        } else {
                            (dates.firstOrNull() ?: IsoDate.today()).toUiDate()
                        },
                        // 高亮列是今天 → 日期带给它垫胶囊底；浏览其它周只变色不加底
                        highlightIsToday = pageWeek == todayWeek,
                        // 学期起止日标记：日期带里出现时绿/红字（恰为今天时带内自动让位给蓝字胶囊底）
                        termStartDate = schedule.termStart.toUiDate(),
                        termEndDate = schedule.termEnd.toUiDate(),
                    )
                }
            }

            // ——— 编辑态：草稿只活在 UI 层，点保存才写回仓库 ———
            // 会话（session/editSession）已上提到页面顶层：顶层统一切换路径读
            // editSession 做脏检查（切换/导入成功共用），此处照旧只读
            // 编辑态内容过渡进度：0 = 浏览、1 = 编辑，驱动网格顶部留白、
            // 编辑动作行展开 / 收拢与空位加号卡的渐次浮现。顶栏与网格共用
            // [Motion.EditMillis] + [Motion.Overlay]，同一个 editing 翻转同帧启动；
            // Animatable 互斥且从当前值续播——转场中途反向操作（如快速取消再进入）
            // 会就地反向，不会跳帧
            val editContentProgress = remember {
                Animatable(if (editSession != null) 1f else 0f)
            }
            // 传给网格的是只读 State：Animatable 本身是 State<Float, AnimationVector1D>，
            // 与 State<Float> 不同型；remember 一次避免每帧新建包装对象
            val editContentState = remember(editContentProgress) {
                editContentProgress.asState()
            }
            // 待添加格子 / 编辑目标 / 菜单锚点等瞬时状态上提到页面顶层（统一切换路径
            // 要复位它们），此处照旧读写
            // 两段式挂载（同 OverlaySheet 的 mounted 手法）：退场期间加号卡保持在场、
            // 随进度淡出，播完才卸载；否则退场第一帧卡片就会凭空消失
            var editContentMounted by remember { mutableStateOf(editSession != null) }
            LaunchedEffect(editSession != null) {
                val entering = editSession != null
                if (entering) editContentMounted = true
                editContentProgress.animateTo(
                    targetValue = if (entering) 1f else 0f,
                    animationSpec = tween(Motion.EditMillis, easing = Motion.Overlay),
                )
                if (!entering) editContentMounted = false
            }
            // addTarget / editTargetId / menuAnchor / menuVisible / chooserSourceId /
            // alternateSourceId 已上提到页面顶层（统一切换路径要复位它们），此处照旧读写
            // 课程详情浮层：被点课程 id（浏览态点课卡进入）；空 = 未打开。
            // 编辑态点课卡仍开编辑面板，路由见 onEditClick；条目从当前课表反查。
            // 点的是调课卡时另外记住调课 id：详情展示目标时间并补一行原课次。
            // detailWeek = 点击时当前显示周（headerWeek），作详情交替课程判定的参考周
            var detailTargetId by rememberSaveable { mutableStateOf("") }
            var detailAdjustmentId by rememberSaveable { mutableStateOf("") }
            var detailWeek by rememberSaveable { mutableIntStateOf(0) }
            // 调课编辑面板：课程 id + 原课次周 + 已有调课 id（空 = 新建）。
            // 与 AddCoursePanel 同款「id 状态 → 请求 → 两段式挂载」，旋转重建后仍能恢复
            var adjustCourseId by rememberSaveable { mutableStateOf("") }
            var adjustFromWeek by rememberSaveable { mutableStateOf(0) }
            var adjustExistingId by rememberSaveable { mutableStateOf("") }
            // 调课列表浮层（设置 → 设置调课）：可见性 + 挂载态两段式
            var adjustListVisible by rememberSaveable { mutableStateOf(false) }
            var adjustListMounted by remember { mutableStateOf(false) }
            // 整天调休浮层（设置 → 设置调休）：可见性 + 挂载态两段式
            var dayAdjustVisible by rememberSaveable { mutableStateOf(false) }
            var dayAdjustMounted by remember { mutableStateOf(false) }
            // 课程剪贴板：被复制课程的完整快照。不随编辑会话/课表清除——退出编辑再进、
            // 甚至切换课表后仍可粘贴；源课被删不受影响（快照语义），再复制即覆盖
            var copiedEntry by rememberSaveable(stateSaver = CopiedEntrySaver) {
                mutableStateOf<CourseEntry?>(null)
            }
            // 空位长按菜单：被长按格 [dayOfWeek, slotId] + 格子窗口坐标；空 = 菜单未打开。
            // 刻意不 rememberSaveable——菜单是瞬时 UI，旋转重建就收起（Rect 也不可存），同 menuAnchor
            var pasteAnchor by remember { mutableStateOf<SlotMenuAnchor?>(null) }
            // 可见性同 menuVisible：收起只翻它，锚点保留到退场播完
            var pasteVisible by remember { mutableStateOf(false) }
            // 切换/导入浮层开关与全屏网页转场已上提到页面顶层（统一切换路径与页面末尾的
            // 导入宿主共用），此处照旧读写
            // 视差期间顶栏冻结要读最近一层覆盖层状态：AI/教务网页任一在场时用其转场，
            // 否则沿用外层设置页覆盖层经 LocalPageOverlayTransform 注入的状态。
            // 学校会话派生（教务服务/账号卡/阻断文案）随导入家族迁入 ScheduleImportSheets
            val webPageTransition by remember(aiWebTransition, schoolWebTransition) {
                derivedStateOf {
                    when {
                        schoolWebTransition.progress.value > 0f -> schoolWebTransition
                        aiWebTransition.progress.value > 0f -> aiWebTransition
                        else -> null
                    }
                }
            }
            val effectiveOverlayTransform =
                webPageTransition ?: LocalPageOverlayTransform.current

            // 课表设置浮层：编辑栏按钮打开（内容自原设置页迁入，见 ScheduleSettingsSheet）
            var settingsSheetVisible by rememberSaveable { mutableStateOf(false) }
            // 课表外观浮层（浏览态顶栏「更多」→「课表外观」）：可见性与挂载两段式；
            // 半屏展开、盖住底部导航栏（挂载期并入下方浮层让位上报）。
            // mounted 在声明处同步置真：下方让位上报（较早组合）同帧就能读到，导航栏
            // 与浮层入场同帧启动
            var appearanceSheetVisible by rememberSaveable { mutableStateOf(false) }
            var appearanceSheetMounted by remember { mutableStateOf(false) }
            if (appearanceSheetVisible) appearanceSheetMounted = true
            // 编辑态的网格数据源：草稿 → 渲染模型（复用仓库路径同一套映射与置灰规则）。
            // 同样收**页索引**，页 → 周换算在 lambda 内做
            val displayedContentForPage: (Int) -> WeekPageContent =
                if (editSession != null) {
                    remember(editSession, schedule, todayWeek, today) {
                        { page ->
                            val pageWeek = weekOfPage(page, firstPageWeek)
                            val dates = repository.datesForWeek(schedule.id, pageWeek)
                            val editWeek = editSession.courses.toEditWeekCards(
                                pageWeek,
                                schedule.termStart,
                                schedule.termEnd,
                                editSession.adjustments,
                                showInactiveCards = schedule.showInactiveCourses,
                            )
                            WeekPageContent(
                                week = pageWeek,
                                // 编辑态**一律不显示非本周课程**（不受「显示本周不上的课」
                                // 开关影响，无法切换）：要看非本周的课翻到对应周即可
                                // （第 0 周 = 开学前的当今周，整页视为不上课 → 空网格）
                                courses = editWeek.cards,
                                // 被隐藏的非本周课程占用格：占位卡「变为非本周课程」时播提示动画
                                hiddenSlots = editWeek.hiddenSlots,
                                // 浏览态灰显的卡：进入编辑过渡时渐隐退场（与占位卡浮现交叉）
                                hiddenCards = editWeek.hiddenCards,
                                dates = dates.map { it.toUiDate() },
                                highlightDate = if (pageWeek == todayWeek) {
                                    today
                                } else {
                                    (dates.firstOrNull() ?: IsoDate.today()).toUiDate()
                                },
                                // 高亮列是今天 → 日期带给它垫胶囊底；浏览其它周只变色不加底
                                highlightIsToday = pageWeek == todayWeek,
                                // 编辑态保留日期带（showDates 默认 true），标记随数据一起带上保持同构
                                termStartDate = schedule.termStart.toUiDate(),
                                termEndDate = schedule.termEnd.toUiDate(),
                            )
                        }
                    }
                } else {
                    contentForPage
                }

            // 星期行学期标记：查看第 1 周时开学日的星期列绿（Correct）、最后一周时结束日的
            // 星期列红（Error），与下方日期带的同日标记上下对齐（星期行在日期带正上方）。
            // 开始日恒在第 1 周、结束日恒在第 totalWeeks 周（totalWeeks 按所在日历周的周一
            // 相减计）；起止日恰为今天时传 null——星期列让位给「今天」的蓝字高亮。
            // 下标与顶栏 weekIndex 同为周一起始（isoDayOfWeek 1 = 周一）
            val termStartWeekdayIndex: Int? =
                if (headerWeek == 1 && schedule.termStart != todayIso) {
                    schedule.termStart.isoDayOfWeek() - 1
                } else {
                    null
                }
            val termEndWeekdayIndex: Int? =
                if (headerWeek == schedule.totalWeeks && schedule.termEnd != todayIso) {
                    schedule.termEnd.isoDayOfWeek() - 1
                } else {
                    null
                }

            val onAddClick: (Int, TimeSlot) -> Unit = remember {
                { day, slot -> addTarget = listOf(day, slot.id) }
            }
            // 点已有课卡：浏览态 → 课程详情浮层；编辑态：与之相交的只有一门 → 直接开编辑面板，
            // 多门（span 相交的交替课程，含跨节覆盖的续格课）→ 先让用户点名要编辑哪门，
            // 否则被跨节卡盖住的那几门永远进不去（它们不在本周的网格上）
            val onEditClick: (String, String?) -> Unit = remember(editSession) {
                { courseId, adjustmentId ->
                    val session = editSession
                    if (session == null) {
                        detailTargetId = courseId
                        detailAdjustmentId = adjustmentId ?: ""
                        // 参考周 = 当前显示周（跨多周跳转期间 headerWeek 冻结在旧周，
                        // 与用户眼前这页一致）
                        detailWeek = headerWeek
                    } else if (adjustmentId != null) {
                        // 点调课卡：直接编辑这条调课（而不是课程本身）
                        val adjustment = session.adjustments.firstOrNull { it.id == adjustmentId }
                        if (adjustment != null) {
                            adjustCourseId = adjustment.courseId
                            adjustFromWeek = adjustment.fromWeek
                            adjustExistingId = adjustment.id
                        }
                    } else {
                        val entry = session.courses.firstOrNull { it.id == courseId }
                        if (entry != null && session.courses.overlappingCourses(
                                entry.dayOfWeek,
                                entry.startSlot,
                                entry.endSlot,
                            ).size > 1
                        ) {
                            chooserSourceId = courseId
                        } else {
                            editTargetId = courseId
                        }
                    }
                }
            }
            // 长按已有课卡 → 弹上下文菜单，锚点用卡片自己的窗口坐标
            val onCourseLongClick: (String, String?, Rect) -> Unit = remember {
                { courseId, adjustmentId, anchor ->
                    menuAnchor = CardMenuAnchor(courseId, adjustmentId, anchor)
                    menuVisible = true
                }
            }
            // 长按空位 → 弹「粘贴课程」菜单；剪贴板为空时无响应（没东西可粘贴）。
            // lambda 里读的是 copiedEntry 的 state 本体，弹出与否始终跟随当前剪贴板
            val onSlotLongClick: (Int, TimeSlot, Rect) -> Unit = remember {
                { day, slot, anchor ->
                    if (copiedEntry != null) {
                        pasteAnchor = SlotMenuAnchor(day, slot.id, anchor)
                        pasteVisible = true
                    }
                }
            }

            // 跨多周跳转：与底部导航切页同源——旧周原位缩小淡出、目标周从相对方向滑入，
            // 共用 Motion.TabMillis / Motion.Overlay / Motion.TabShrinkScale。
            // jumpProgress：0 = 旧周完整、目标周停在屏外；1 = 目标周落定（空闲）。
            // 一个进度派生目标周位移、旧周淡出、旧周缩小三层效果，天然同帧同曲线；
            // 值只在图层块内读取，动画期间本屏不重组。
            // 旧页在 scrollToPage 后即退出组合：跳转前先把它**录进捕获层**（只重放绘制
            // 指令，不重新组合/测量整页），退场层直接画这一层——现场重组合一整页正是
            // 起手帧最大的卡顿源。捕获失败才退回现组合快照兜底
            val jumpProgress = remember { Animatable(1f) }
            val jumpProgressState = remember(jumpProgress) { jumpProgress.asState() }
            val jumpCaptureLayer = rememberGraphicsLayer()
            val jumpCapture = remember(jumpCaptureLayer) { WeekPageCapture(jumpCaptureLayer) }
            var jumpDir by remember { mutableFloatStateOf(0f) }
            var jumpExitCaptured by remember { mutableStateOf(false) }
            var jumpExitContent by remember { mutableStateOf<WeekPageContent?>(null) }
            var jumpGeneration by remember { mutableIntStateOf(0) }

            // 手势 → 周次：currentPage 在拖动过半时即翻转，顶栏周数胶囊与日期随之切换；
            // 写回同值时 State 自身忽略，不产生额外重组。
            // 页 → 周换算依赖最左页（随开学状态/学期日期变化），把它挂进 key 防闭包捕获过期
            LaunchedEffect(pagerState, firstPageWeek) {
                snapshotFlow { pagerState.currentPage }.collect { page ->
                    selectedWeek = weekOfPage(page, firstPageWeek)
                }
            }

            // 周次 → 翻页：周数弹窗、返回本周、学期范围钳制触发的换周。
            // 相邻周走 Pager 原生滑动（与手势翻页连贯）；跨多周先把旧周录成捕获层、
            // 目标周瞬移落位后从相对方向滑入一页宽。滑入动画挂在 scope 上而非本效果里：
            // week 途中再变时本效果会重启，动画不能被连带取消、停在半程偏移上；
            // snapTo(0) 同时会打断上一次未完成的跳转，连续跳转收敛到最后一次。
            // 跳多远都恒定一页宽——不途经中间页（途经页的组合成本随距离线性涨）
            LaunchedEffect(week, firstPageWeek) {
                val target = pageOfWeek(week, firstPageWeek)
                val current = pagerState.currentPage
                if (current == target) {
                    // 已在目标页（手势过半翻周、数据变更落到当前页）：顶栏即时跟随
                    headerWeek = week
                    return@LaunchedEffect
                }
                if (abs(current - target) == 1) {
                    // 相邻翻周走 Pager 原生滑动，顶栏与滑动同帧切换
                    headerWeek = week
                    pagerState.animateScrollToPage(target)
                    return@LaunchedEffect
                }

                val forward = target > current
                jumpDir = if (forward) 1f else -1f
                val generation = ++jumpGeneration

                // 上一段跨周转场还没播完：先让它落定并卸载退场层（捕获层此时正被绘制，
                // 不能立刻重录），等一帧后再开始新转场。只在快速连选时发生
                if (jumpExitCaptured || jumpExitContent != null) {
                    jumpProgress.snapTo(1f)
                    jumpExitCaptured = false
                    jumpExitContent = null
                    withFrameNanos { }
                    if (generation != jumpGeneration) return@LaunchedEffect
                }

                // 离场页录制：当前页在下一帧绘制时把内容录进捕获层；等待期间画面
                // 完全不动（还没滚动、也没挂退场层），最多等 4 帧兜底
                jumpCapture.request(current)
                val captured = try {
                    var frames = 0
                    while (!jumpCapture.ready && frames < 4) {
                        withFrameNanos { }
                        frames++
                    }
                    jumpCapture.ready
                } finally {
                    // 被新一轮跳转接管时不能清掉它的录制请求
                    if (generation == jumpGeneration) jumpCapture.clear()
                }
                if (generation != jumpGeneration) return@LaunchedEffect

                if (captured) {
                    jumpExitCaptured = true
                } else {
                    // 兜底：捕获失败（极端情况）才现场组合快照，视觉一致、起手成本高
                    jumpExitContent = displayedContentForPage(current)
                }

                // 退场层与目标页同帧就位，再起播
                jumpProgress.snapTo(0f)
                pagerState.scrollToPage(target)
                // 目标页整页组合（最重的一帧）完成后再翻顶栏：胶囊换字/宽度与日期
                // 交叉模糊从完整旧态起播，与下方滑入同拍，不被起手帧吞掉
                headerWeek = week
                scope.launch {
                    // 首帧留给退场层/目标页合成，动画从完整旧周起步
                    withFrameNanos { }
                    if (generation != jumpGeneration) return@launch
                    jumpProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = Motion.TabMillis,
                            easing = Motion.Overlay,
                        ),
                    )
                    if (generation == jumpGeneration) {
                        jumpExitCaptured = false
                        jumpExitContent = null
                    }
                }
            }

            // 点顶栏星期行 = 5 天 / 7 天视图互切（等价于设置页的「每周上课天数」）。
            // daysPerWeek 是纯视图设置：周六/周日的课保留在数据里、5 天视图只是不画它们，
            // 切回 7 天原样出现，仓库只校验取值本身，切换永不因课程数据失败。
            // 万一 Err（NotFound/非法取值）也照设置页口径 toast，绝不静默没反应
            val onToggleDaysPerWeek: () -> Unit = {
                val targetDays = if (schedule.daysPerWeek == 7) 5 else 7
                scope.launch {
                    val result = repository.setDaysPerWeek(schedule.id, targetDays)
                    if (result is OpResult.Err) {
                        Toast.makeText(
                            context,
                            result.error.toEditMessage(context),
                            Toast.LENGTH_SHORT,
                        ).show()
                    }
                }
            }

            // 保存：先拿"草稿 + 快照"整份预检（给用户可读的原因），再整份写回仓库。
            //
            // 必须整份替换，不能按 diff 逐条 upsert：逐条写在中间态短暂非法时就整轮失败，
            // 而合法的草稿常常必然经过非法中间态——典型的是"把原课周数缩成单周 + 同格再加一门
            // 双周的交替课"：先写新课那一步，仓库里的原课还占着全部周数，于是弹出一场
            // 最终并不存在的"与「原课」时间冲突"。
            val onSaveEdit: () -> Unit = {
                val session = editSession
                if (session != null) {
                    val blocking = ScheduleValidator
                        .validateCourses(
                            schedule.copy(
                                courses = session.courses,
                                adjustments = session.adjustments,
                            ),
                        )
                        .firstOrNull()
                    if (blocking != null) {
                        Toast.makeText(
                            context,
                            blocking.toEditMessage(context),
                            Toast.LENGTH_SHORT,
                        ).show()
                    } else {
                        scope.launch {
                            val result = repository.replaceCoursesAndAdjustments(
                                schedule.id,
                                session.courses,
                                session.adjustments,
                            )
                            if (result is OpResult.Err) {
                                Toast.makeText(
                                    context,
                                    result.error.toEditMessage(context),
                                    Toast.LENGTH_SHORT,
                                ).show()
                            } else {
                                onEditingChange(false)
                            }
                        }
                    }
                }
            }

            // 切换激活课表（performSwitch）与统一切换入口（requestSwitch）已上提到
            // 页面顶层（导入落库的激活路径也要走它），此处照旧调用

            // 导出：当前激活课表 → pretty JSON 文件，经系统文件选择器写到用户选定位置
            // （文件名 = 课表名 + 时间戳）。读的是仓库已保存状态，草稿里未保存的改动不包含在内
            // （已接受的限制）
            val exportDoneToast = stringResource(R.string.switcher_export_done)
            val exportFailedToast = stringResource(R.string.switcher_export_failed)
            // 点击时锁定的课表 id：文件选择器在场期间激活课表仍可能被切换，回调按点击时导出。
            // 选择器是外部 Activity，进程/配置重建后靠 rememberSaveable 恢复
            var pendingExportId by rememberSaveable { mutableStateOf("") }
            val exportLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.CreateDocument("application/json"),
            ) { uri ->
                val exportId = pendingExportId
                pendingExportId = ""
                if (uri != null) {
                    scope.launch {
                        when (val r = repository.exportSchedule(exportId)) {
                            is ReadResult.Ok -> {
                                // 写盘失败（URI 失效 / 存储已满）统一提示，不区分原因
                                val written = withContext(Dispatchers.IO) {
                                    try {
                                        context.contentResolver.openOutputStream(uri)
                                            ?.bufferedWriter()
                                            ?.use { it.write(r.value) } != null
                                    } catch (_: Exception) {
                                        false
                                    }
                                }
                                Toast.makeText(
                                    context,
                                    if (written) exportDoneToast else exportFailedToast,
                                    Toast.LENGTH_SHORT,
                                ).show()
                            }
                            is ReadResult.Err -> Toast.makeText(
                                context,
                                r.error.toEditMessage(context),
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }
                }
            }
            val onExport: () -> Unit = {
                val exportId = schedule.id
                val stamp = SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(Date())
                // 课表名用户可自由输入，去掉文件系统保留字符并限长，避免选择器侧写文件名失败
                val name = schedule.name
                    .replace(Regex("""[\\/:*?"<>|]"""), "_")
                    .trim()
                    .take(40)
                pendingExportId = exportId
                exportLauncher.launch(
                    context.getString(R.string.switcher_export_file_name, name, stamp),
                )
            }
            // 新建：成功先关表单浮层回切换列表再走切换（脏则弹确认；取消确认也不会停在
            // 表单里重复点创建）；失败走系统 Toast（新建失败多为重名/名称非法，表单内容无需改动引导）。
            val onCreateConfirm: (String, IsoDate, IsoDate) -> Unit = { name, start, end ->
                scope.launch {
                    when (val r = repository.createSchedule(name, start, end)) {
                        is ReadResult.Ok -> {
                            switcherCreateVisible = false
                            requestSwitch(r.value)
                        }
                        is ReadResult.Err -> AppToasts.show(context, r.error.toEditMessage(context))
                    }
                }
            }
            // 删除课表：仓库删除（删激活项自动回落到剩余第一张，全部数据层校验已就绪）；
            // 删的是当前激活课表时周选择复位防越界（同 performSwitch 的复位思路）；
            // 删空则关浮层回无课表空态（新建课表页）。
            // 删除为最终态（弹窗已告知不可撤销）：同步把被删课表从编辑基线里移除——
            // 取消编辑的整库回滚因此不会复活它，其余改动照旧可回滚。
            val onDeleteSchedule: (String) -> Unit = { id ->
                scope.launch {
                    when (val r = repository.deleteSchedule(id)) {
                        is OpResult.Ok -> {
                            if (id == schedule.id) selectedWeek = WEEK_UNSET
                            if (repository.schedules.value.isEmpty()) {
                                switcherVisible = false
                                switcherCreateVisible = false
                            }
                            if (editing && editBaselineJson.isNotEmpty()) {
                                val baseline =
                                    ScheduleJson.decodeStorage<ScheduleFile>(editBaselineJson)
                                editBaselineJson = ScheduleJson.encodeStorage(
                                    baseline.copy(
                                        schedules = baseline.schedules.filterNot { it.id == id },
                                        // 基线激活 id 指向被删课表时回落到剩余第一张（同仓库语义）
                                        activeScheduleId = baseline.activeScheduleId?.takeIf { it != id }
                                            ?: baseline.schedules.firstOrNull { it.id != id }?.id,
                                    ),
                                )
                            }
                        }
                        is OpResult.Err -> AppToasts.show(context, r.error.toEditMessage(context))
                    }
                }
            }
            // JSON 文件/剪贴板/Wakeup/教务的导入机器已随导入家族迁入 ScheduleImportSheets

            // 编辑态的返回键 = 取消：整库恢复进入编辑前的快照（同取消按钮），再退出编辑态
            BackHandler(enabled = editSession != null) { cancelEdit() }

            // 网格内距的记忆化实例：滚动到底时最后一行可停在导航栏胶囊上方，网格背景仍铺满
            // 屏幕底缘。顶部留白不在这里给：由 CourseGrid 按 editProgress 在下方两个高度间
            // 插值（State 在网格内部读取，逐帧重组不外溢到本屏）
            val navBarHeight = LocalNavigationBarHeight.current
            val gridContentPadding = remember(navBarHeight) {
                PaddingValues(bottom = navBarHeight + NavReserve)
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding)
                    // AI/教务网页进/退场：背后课表页（网格 + 顶栏）跟随对应转场左移
                    // 1/3 让位（设置页覆盖层同款视差）；只动图层，不触发布局
                    .pageOverlayParallax(schoolWebTransition)
                    .pageOverlayParallax(aiWebTransition),
            ) {
                CourseGrid(
                    pagerState = pagerState,
                    timeSlots = timeSlots,
                    referenceDurationMinutes = cardHeightReferenceMinutes,
                    contentForPage = displayedContentForPage,
                    state = listState,
                    contentPadding = gridContentPadding,
                    editMode = editSession != null,
                    // 编辑进度：网格顶部留白、编辑动作行与加号卡浮现共用这一条进度
                    editProgress = editContentState,
                    addCardsMounted = editContentMounted,
                    headerHeight = headerHeight,
                    // 列数：5 天课表 5 列、7 天课表 7 列（含周六/周日），与顶栏星期行/日期带同源
                    daysPerWeek = schedule.daysPerWeek,
                    // State 实例透传，值在 CourseGrid 内读取（拖动时本屏 skip 的关键）
                    cardHeights = cardHeights,
                    showTeacher = showTeacher,
                    showCourseNote = showCourseNote,
                    showGridLines = showGridLines,
                    cardStyle = cardStyle,
                    cardCornerRadius = cardCornerRadius,
                    cardTextScale = cardTextScale,
                    // 背景图在场：网格底/日期带让出底色，根层画背景图（与网格同处
                    // 本组件的 Haze 采样节点，折叠顶栏模糊能采到图片）
                    backgroundImageVisible = backgroundImageVisible,
                    // 顶栏底缘横线：有背景图且顶栏展开为渐变模糊时仅随网格线开关显示
                    dateBandTopLineOnlyWhenGridLines = dateBandTopLineOnlyWhenGridLines,
                    background = backgroundLayer,
                    // 有背景图时课程卡磨砂：预模糊位图 + 背景层窗口位置（见 ScheduleCardFrost）
                    cardFrost = cardFrost,
                    onAddClick = onAddClick,
                    onEditClick = onEditClick,
                    onCourseLongClick = onCourseLongClick,
                    onSlotLongClick = onSlotLongClick,
                    // 跨多周跳转：离场页先录进捕获层（退场层直接重放，避免现场重组合
                    // 整页）；捕获失败才退回组合快照。目标周按进度从相对方向滑入
                    weekPageCapture = jumpCapture,
                    jumpExitCapturedLayer = if (jumpExitCaptured) jumpCapture.layer else null,
                    jumpExitContent = jumpExitContent,
                    jumpProgress = jumpProgressState,
                    // Haze / 玻璃胶囊的采样源固定在根容器（快照 + 移动网格的合成层）：
                    // 跨多周跳转的位移只发生在网格子层，源节点窗口坐标不变，顶栏磨砂
                    // 才能连续采到「旧周快照 + 目标周」；挂在移动网格上会让源滑出屏幕，
                    // 模糊采不到快照、只剩兜底色
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState),
                    gridModifier = Modifier
                        .fillMaxSize()
                        // 跨多周跳转的目标周滑入：位移 = 方向 × (1 − 进度) × 自身宽度，
                        // 只动图层不触发布局；取整避免动画期间文字亚像素发虚
                        .graphicsLayer {
                            translationX = (jumpDir * (1f - jumpProgress.value) * size.width)
                                .roundToInt()
                                .toFloat()
                        }
                        // 编辑态同样可折叠：顶栏复用同一可折叠头部，滚动连接始终参与
                        .nestedScroll(collapseState.nestedScrollConnection),
                )
                // 底部渐变遮罩：页面自绘（原导航栏内置层下沉至此），盖住滚进导航栏区域的网格。
                // 编辑态随导航栏一同下移出屏；退出编辑时等动作行滑完、导航栏将回来时才升入，
                // 避免与动作行遮罩交叉。与 MainActivity 的导航栏共用 Motion.EditMillis + Motion.Overlay。
                // 背景图在场时整条隐藏：图片要一直铺到屏底，页面色渐变会在下半屏压出一条灰带
                BottomFadeScrim(
                    visible = editSession == null && !editActionRowMounted && !backgroundImageVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    // 渐隐终点随课表样式对齐页面底（明快清新为 surface）
                    fadeColor = pageBackground,
                )
                // 编辑态底部动作行同款遮罩：与 ActionRow 一起等导航栏退场后升入、随动作行滑出；
                // 背景图在场同样隐藏，保持图片铺到屏底
                BottomFadeScrim(
                    visible = editSession != null && !backgroundImageVisible,
                    modifier = Modifier.align(Alignment.BottomCenter),
                    fadeColor = pageBackground,
                    enterDelayMillis = Motion.EditMillis,
                )
                // 顶栏进出编辑态：不整块换场，只让顶栏左右按钮模糊切换；
                // 与网格顶部留白共用 editContentState（Motion.EditMillis + Motion.Overlay），
                // 折叠状态与周数胶囊全程保留
                ScheduleHeader(
                    collapseFraction = collapseState.collapseFraction,
                    date = headerDate,
                    // 跨多周跳转起手期间由 headerWeek 冻结在旧周（见其声明处）
                    selectedWeek = headerWeek,
                    todayWeek = todayWeek,
                    onWeekSelected = { selectedWeek = it },
                    onEditClick = { onEditingChange(true) },
                    onSettingsClick = onOpenSettings,
                    // 更多菜单第二项：打开课表外观浮层（个性化页「课表」分组同源内容）
                    onAppearanceClick = { appearanceSheetVisible = true },
                    onMenuExpandedChange = { collapseState.menuOpen = it },
                    weekRange = 1..schedule.totalWeeks,
                    daysPerWeek = schedule.daysPerWeek,
                    onDaysPerWeekToggle = onToggleDaysPerWeek,
                    blurProgress = blurProgressState,
                    hazeState = hazeState,
                    tabTransition = tabTransition,
                    // AI/教务网页视差期间顶栏冻结（Haze 不重采样中间态几何）
                    overlayTransitionState = effectiveOverlayTransform,
                    termStartWeekdayIndex = termStartWeekdayIndex,
                    termEndWeekdayIndex = termEndWeekdayIndex,
                    style = cardStyle.value,
                    // 背景图在场：顶栏常驻磨砂、周数胶囊常驻收起态材质（玻璃/白底），
                    // 展开态模糊样式由课表外观设置决定（渐变 / 均匀）
                    overImage = backgroundImageVisible,
                    topBarBlurStyle = backgroundTopBarBlurStyle,
                    editing = editSession != null,
                    editProgress = editContentState,
                    // 取消：整库恢复进入编辑前的快照（切换/设置一并回滚）
                    onCancelEdit = { cancelEdit() },
                    onSaveEdit = onSaveEdit,
                    modifier = Modifier.onGloballyPositioned { coords ->
                        headerHeight = with(density) { coords.size.height.toFloat().toDp() }
                    },
                )
                // 编辑态底部动作行：复用 freshui 的 ActionRow，与底部导航栏同位置 / 同胶囊样式；
                // 导航栏先退场（Motion.EditMillis），动作行再延迟同样时长上移出现，退场立即滑下
                AnimatedVisibility(
                    visibleState = editActionRowVisibility,
                    enter = slideInVertically(
                        animationSpec = tween(
                            durationMillis = Motion.EditMillis,
                            delayMillis = Motion.EditMillis,
                            easing = Motion.Overlay,
                        ),
                    ) { it } + fadeIn(
                        tween(
                            durationMillis = Motion.EditMillis,
                            delayMillis = Motion.EditMillis,
                            easing = Motion.Overlay,
                        ),
                    ),
                    exit = slideOutVertically(
                        animationSpec = tween(Motion.EditMillis, easing = Motion.Overlay),
                    ) { it } + fadeOut(tween(Motion.EditMillis, easing = Motion.Overlay)),
                    modifier = Modifier.align(Alignment.BottomCenter),
                ) {
                    val editActionItems = listOf(
                        ActionRowItem(
                            icon = FreshIcons.CalendarArrowDown,
                            label = stringResource(R.string.edit_import),
                        ),
                        ActionRowItem(
                            icon = FreshIcons.CalendarMultiple,
                            label = stringResource(R.string.edit_switch_schedule),
                        ),
                        ActionRowItem(
                            icon = FreshIcons.CalendarSettings,
                            label = stringResource(R.string.edit_schedule_settings),
                        ),
                    )
                    ActionRow(
                        items = editActionItems,
                        // 三个都是即时动作而非页签，不保留选中态
                        selectedIndex = -1,
                        onItemSelected = { index ->
                            when (index) {
                                0 -> importSheetVisible = true
                                1 -> switcherVisible = true
                                2 -> settingsSheetVisible = true
                            }
                        },
                        // 与顶栏 / 周数胶囊同一采样源（课表网格），材质三态由组件内部按状态解析
                        hazeState = hazeState,
                    )
                }
            }

            // 面板目标反查：添加=目标格子（进度 / 旋转重建后 slotId 仍有效）；编辑=草稿反查条目；
            // 交替课=源课与它的起始节（新面板沿用同一格的位置）
            val targetDay = addTarget.firstOrNull()
            val targetSlot = addTarget.getOrNull(1)?.let { id -> timeSlots.firstOrNull { it.id == id } }
            val editingEntry = editSession?.courses?.firstOrNull { it.id == editTargetId }
            val editingSlot = editingEntry?.let { e -> timeSlots.firstOrNull { it.id == e.startSlot } }
            val alternateSource = editSession?.courses?.firstOrNull { it.id == alternateSourceId }
            val alternateSlot = alternateSource?.let { e -> timeSlots.firstOrNull { it.id == e.startSlot } }
            // 选择弹窗的候选：被点课程 span 相交的同天课程（交替组，含跨节卡覆盖的续格课）。
            // 从草稿反查，条目没了弹窗自然关闭
            val chooserCourses = editSession?.let { draft ->
                draft.courses.firstOrNull { it.id == chooserSourceId }?.let { entry ->
                    draft.courses.overlappingCourses(entry.dayOfWeek, entry.startSlot, entry.endSlot)
                }
            }.orEmpty()

            // 添加/编辑课程面板：页内覆盖层而非 Dialog 窗口——输入法要接得进来（见 AddCoursePanel 注释）。
            // 三种入口互斥：点已有课卡编辑 / 点空格新建 / 长按已有课新建交替课，归一成一个面板请求。
            // 编辑态从草稿反查条目，命中才给请求（删除后条目消失 → 请求清空 → 面板自动关闭）。
            // 收场动画期间请求已清空但面板还在组合里——mountedRequest 记住最后一次请求，
            // 参数保持稳定让面板带着原内容滑出；动画播完（onDismissed）才真正卸载。
            // key() 保证换目标时面板整体重建（表单初值复位，与旧的 if 分支行为一致）。
            val panelRequest = when {
                editingEntry != null && editingSlot != null -> AddCourseRequest(
                    day = editingEntry.dayOfWeek,
                    slot = editingSlot,
                    existing = editingEntry,
                )
                targetDay != null && targetSlot != null -> AddCourseRequest(
                    day = targetDay,
                    slot = targetSlot,
                )
                alternateSource != null && alternateSlot != null -> AddCourseRequest(
                    day = alternateSource.dayOfWeek,
                    slot = alternateSlot,
                    alternateFrom = alternateSource,
                )
                else -> null
            }
            var mountedRequest by remember { mutableStateOf<AddCourseRequest?>(null) }
            if (panelRequest != null) mountedRequest = panelRequest
            mountedRequest?.let { request ->
                key(request) {
                    // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                    ScheduleOverlayTheme(overlayDarkTheme) {
                        AddCoursePanel(
                            visible = panelRequest != null,
                            day = request.day,
                            slot = request.slot,
                            schedule = schedule,
                            draftCourses = editSession?.courses.orEmpty(),
                            // 草稿调课：校验口径与 ScheduleEditSession 一致，仓库已保存的
                            // 旧调课不参与判定
                            adjustments = editSession?.adjustments.orEmpty(),
                            existing = request.existing,
                            alternateFrom = request.alternateFrom,
                            onDismiss = {
                                editTargetId = ""
                                addTarget = emptyList()
                                alternateSourceId = ""
                            },
                            onDismissed = { mountedRequest = null },
                            onConfirm = { entry ->
                                val existingId = request.existing?.id
                                if (existingId != null) editSession?.update(existingId, entry) else editSession?.add(entry)
                                editTargetId = ""
                                addTarget = emptyList()
                                alternateSourceId = ""
                            },
                            onDelete = request.existing?.let { existing ->
                                {
                                    editSession?.remove(existing.id)
                                    editTargetId = ""
                                }
                            },
                        )
                    }
                }
            }

            // 待办详情浮层（课程详情浮层的待办卡点进）与编辑浮层：id 是期望目标（空 = 关），
            // mounted 在收场动画期间保持内容稳定不闪空，onDismissed 才卸载（两段式同其它
            // 浮层）。条目从展示列表反查（id 不随分期展开变化），待办被删后反查落空 →
            // 请求清空 → 浮层自动关闭；分期日期由点击带入，随重复的截止行据此折算
            var todoDetailTargetId by rememberSaveable { mutableStateOf("") }
            var todoDetailTargetDate by rememberSaveable { mutableStateOf("") }
            var todoDetailMounted by remember { mutableStateOf<Todo?>(null) }
            // 编辑待办浮层：详情顶栏「编辑」进入（快照表单同待办页，叠在详情之上）
            var todoEditTargetId by rememberSaveable { mutableStateOf("") }
            var todoEditMounted by remember { mutableStateOf<Todo?>(null) }

            // ——— 待办详情浮层的共享编排（接线同待办页/日程页）———
            // 「添加到日历」与「添加到闹钟」流程：纯状态编排，收口组件在下方宿主块之后组合
            val calendarAdd = rememberCalendarAddState()
            val addToAlarm = rememberAddToAlarm()
            // 待办分组列表（编辑待办浮层的选分组浮层用）：与待办同源（TodoRepository StateFlow）
            val groupsState = todoRepository?.groups?.collectAsState()
            val groups = groupsState?.value ?: emptyList()
            // 分组写回统一入口（编辑待办浮层的选分组浮层「新建」用）：整表连 renames 交仓库
            // setGroups 落盘，失败 Toast（课表页无分组过滤 UI，不需要待办页的选中组跟随逻辑）
            val todoSaveFailedMessage = stringResource(R.string.todo_error_save_failed)
            val commitGroups: (List<TodoGroup>, Map<String, String>) -> Unit = { newGroups, renames ->
                scope.launch {
                    if (todoRepository?.setGroups(newGroups, renames) is TodoOpResult.Err) {
                        AppToasts.show(context, todoSaveFailedMessage)
                    }
                }
            }
            // 标签配色表（标签名 → 颜色，与待办页/日程页同源）：用户标签取 TagEntry.colorArgb
            // （null 跟随主题 Primary——浮层跟应用主题，取应用深浅下的主色），课程标签取与
            // 主题相反的课程卡配色；两表合并，撞名时以课程卡配色为准（待办详情浮层的标签
            // 行胶囊据此着色，配色口径与浮层内的应用主题一致）
            val userTagEntries by remember(tagRepository) {
                tagRepository?.tags ?: MutableStateFlow(emptyList())
            }.collectAsState()
            val primaryColor = MaterialTheme.accentSpec.primary(overlayDarkTheme)
            val userTagColorMap = remember(userTagEntries, primaryColor) {
                userTagEntries.associate { it.name to (it.colorArgb?.let(::Color) ?: primaryColor) }
            }
            val tagColorMap = remember(userTagColorMap, schedule, overlayDarkTheme) {
                userTagColorMap + schedule.courseTagColors(overlayDarkTheme)
            }

            // 课程详情浮层：浏览态点课卡进入。条目从当前课表反查（浏览态无草稿），
            // 课程被删/切课表后反查落空 → 请求清空 → 浮层自动关闭。
            // 挂载/可见两段式与面板相同：收场动画期间 mountedDetail 保持内容稳定不闪空
            val detailAdjustment = schedule.adjustments
                .firstOrNull { it.id == detailAdjustmentId }
            // 条目保持原课程（备注保存写回的就是它）；详情里的位置胶囊在 CourseDetailSheet
            // 内按 adjustment 的目标值显示，原课次另起一行
            val detailEntry = schedule.courses.firstOrNull { it.id == detailTargetId }
            var detailMounted by remember { mutableStateOf<CourseEntry?>(null) }
            if (detailEntry != null) detailMounted = detailEntry
            detailMounted?.let { detail ->
                // 该课程标签（=课程名）命中的全部待办：先做重复待办的分期展开（同待办列表页
                // 口径——分期副本的日期与"随重复"折算截止才是当期真实值，直接用存储层数据
                // 会显示锚日期与原始截止），再按标签过滤（标签语义走 filterTodos 的"任一重合"）；
                // 排序由浮层内按截止日期降序、无截止按待办时间（见 CourseDetailSheet）；
                // todos 回流时列表实时刷新。
                // "只显未完成"与"本次勾选的保留显示"的区分在浮层内做（见 CourseDetailSheet）
                val today = LocalToday
                val courseTodos = remember(todos, today, detail.name) {
                    todos
                        .expandRepeatOccurrences(today)
                        .filterTodos(TodoFilter(tags = setOf(detail.name)))
                }
                // 新建课程待办浮层：详情浮层左上「新建」请求挂载。期望态 + 挂载态两段式
                //（同其它浮层），期望态同时驱动详情浮层 covered（上层在场时缩小后退）
                var courseTodoVisible by remember { mutableStateOf(false) }
                var courseTodoMounted by remember { mutableStateOf(false) }
                val keyboard = LocalSoftwareKeyboardController.current
                val saveFailedMessage = stringResource(R.string.todo_error_save_failed)
                key(detail.id) {
                    // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                    ScheduleOverlayTheme(overlayDarkTheme) {
                        CourseDetailSheet(
                            visible = detailEntry != null,
                            entry = detail,
                            schedule = schedule,
                            referenceWeek = detailWeek,
                            todos = courseTodos,
                            adjustment = detailAdjustment,
                            // 新建课程待办浮层、待办详情浮层（待办卡点进，走下方宿主块）盖上
                            // 来时本层缩小后退；covered 用期望态，收上层时同帧反向恢复
                            covered = courseTodoVisible || todoDetailTargetId != "",
                            onTodoCheckedChange = { todo, checked ->
                                // 同 TodoScreen：异步提交，Err（如已被删）静默忽略。分期副本
                                // dates[0] 即所勾分期日期，走逐期结算；普通待办整条完成
                                scope.launch {
                                    if (todo.repeat.type != RepeatType.None) {
                                        todo.dates.firstOrNull()?.let { date ->
                                            todoRepository?.setOccurrenceCompleted(todo.id, date, checked)
                                        }
                                    } else {
                                        todoRepository?.setCompleted(todo.id, checked)
                                    }
                                }
                            },
                            // 待办卡整卡点击进待办详情：记 id + 分期日期（分期副本 dates 首位），
                            // 宿主块按 id 反查原始待办、按分期日期折算当期截止
                            onTodoClick = { todo ->
                                todoDetailTargetId = todo.id
                                todoDetailTargetDate = todo.dates.firstOrNull()?.toString().orEmpty()
                            },
                            onNoteSave = { note ->
                                val cleaned = note.trim()
                                if (cleaned != detail.note) {
                                    scope.launch {
                                        val result = repository.upsertCourse(schedule.id, detail.copy(note = cleaned))
                                        if (result is OpResult.Err) {
                                            Toast.makeText(
                                                context,
                                                result.error.toEditMessage(context),
                                                Toast.LENGTH_SHORT,
                                            ).show()
                                        }
                                    }
                                }
                            },
                            // 左上「新建」：收键盘后挂载新建课程待办浮层（入口进弹层的通用约定）
                            onCreateTodoClick = {
                                keyboard?.hide()
                                courseTodoMounted = true
                                courseTodoVisible = true
                            },
                            onDismiss = {
                                detailTargetId = ""
                                detailAdjustmentId = ""
                                // detailWeek 不随关闭清零：退场动画期间浮层仍按原参考周渲染，
                                // 下一次点课卡时会被新查看周覆盖
                            },
                            onDismissed = { detailMounted = null },
                        )
                    }
                }
                // 新建课程待办浮层：画在详情浮层之后（组合顺序即绘制顺序）叠层，返回键
                // 后注册先响应（先于详情浮层的关闭拦截）。确认落库：Ok 关浮层回详情（新
                // 待办带课程名标签，回流后即出现在上方待办卡列表）；Err Toast 不关，可改后重试
                if (courseTodoMounted) {
                    ScheduleOverlayTheme(overlayDarkTheme) {
                        CourseTodoSheet(
                            visible = courseTodoVisible,
                            entry = detail,
                            schedule = schedule,
                            onConfirm = { todo ->
                                scope.launch {
                                    when (todoRepository?.addTodo(todo)) {
                                        is TodoReadResult.Ok -> courseTodoVisible = false
                                        is TodoReadResult.Err -> AppToasts.show(context, saveFailedMessage)
                                        null -> Unit
                                    }
                                }
                            },
                            onDismiss = { courseTodoVisible = false },
                            onDismissed = { courseTodoMounted = false },
                        )
                    }
                }
            }
            // 浮层（课程详情/待办详情/编辑待办）在场（含收场动画期间）就请调用方藏导航栏；
            // onDismissed 卸载后才放回来，导航栏不会在浮层还挂着出场时提前滑回
            // 课表外观浮层同样盖住底部导航栏：半屏卡片占满下半屏，胶囊浮在卡上会压住
            // 内容；并入同一个让位上报（浮层含退场期都算在场）
            val pageOverlaysMounted = detailMounted != null ||
                todoDetailMounted != null || todoEditMounted != null || appearanceSheetMounted
            LaunchedEffect(pageOverlaysMounted) {
                onOverlayOverNavBarChange(pageOverlaysMounted)
            }

            // ——— 待办详情浮层：课程详情浮层的待办卡点进，接线同待办页（TodoScreen）———
            // 画在课程详情浮层之后（组合顺序即绘制顺序：点待办卡进入时盖在其上，课程详情
            // 经 covered 同帧缩小后退）、新建课程待办浮层之后（两者互不叠加，无层级关系）
            val todoDetailEntry = todos.firstOrNull { it.id == todoDetailTargetId }
            if (todoDetailEntry != null) todoDetailMounted = todoDetailEntry
            todoDetailMounted?.let { todo ->
                // 本块内 repository 专指待办仓库（日程仓库仍用外层 repository，同日程页命名）
                val todoRepo = todoRepository ?: return@let
                // 回调（协程）里不是组合上下文，字符串在组合期解析（同待办页浮层约定）
                val stepDeletedMessage = stringResource(R.string.toast_todo_step_deleted)
                val todoArchivedMessage = stringResource(R.string.toast_todo_archived)
                val todoPinnedMessage = stringResource(R.string.toast_todo_pinned)
                val todoUnpinnedMessage = stringResource(R.string.toast_todo_unpinned)
                val attachmentDeletedMessage = stringResource(R.string.toast_todo_attachment_deleted)
                val attachmentOpenFailedMessage =
                    stringResource(R.string.toast_todo_attachment_open_failed)
                val attachmentDownloadFailedMessage =
                    stringResource(R.string.toast_todo_attachment_download_failed)
                val attachmentDownloadingMessage = stringResource(R.string.todo_attachment_downloading)
                val attachmentOpener = rememberTodoAttachmentOpener(
                    todoId = todo.id,
                    repository = todoRepo,
                    onOpenFailed = { AppToasts.show(context, attachmentOpenFailedMessage) },
                    onDownloadFailed = { AppToasts.show(context, attachmentDownloadFailedMessage) },
                )
                key(todo.id) {
                    // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                    ScheduleOverlayTheme(overlayDarkTheme) {
                        TodoDetailSheet(
                            visible = todoDetailEntry != null,
                            // 编辑浮层盖上来时本层缩小后退，清 id（确认/取消/删除）的瞬间同步回位
                            covered = todoEditTargetId != "",
                            todo = todo,
                            tagColors = tagColorMap,
                            occurrenceDate = IsoDate.parseOrNull(todoDetailTargetDate),
                            onDismiss = {
                                todoDetailTargetId = ""
                                todoDetailTargetDate = ""
                            },
                            onDismissed = { todoDetailMounted = null },
                            // 备注随任意关闭路径落盘：未改动零开销；Err 仅剩校验不过等异常（Toast 提示）。
                            // 写路径按 id 从原始列表取——todos 是带派生课程标签的展示列表，直接写回
                            // 会把课程标签固化成用户标签；只改 note、其余字段原样
                            onNoteSave = { note ->
                                val cleaned = note.trim()
                                if (cleaned != todo.note) {
                                    val raw = rawTodos.firstOrNull { it.id == todo.id }
                                    if (raw != null) {
                                        scope.launch {
                                            if (todoRepo.updateTodo(raw.copy(note = cleaned)) is TodoOpResult.Err) {
                                                AppToasts.show(context, todoSaveFailedMessage)
                                            }
                                        }
                                    }
                                }
                            },
                            // 详情保留在下层不关：最新快照（含未落盘备注）直接当表单初值挂载
                            // 编辑浮层（叠在详情之上），确认/取消后回到详情
                            onEdit = { latest ->
                                todoEditMounted = latest
                                todoEditTargetId = latest.id
                            },
                            // 步骤新增/勾选：各自落库（addStep 现铸步骤 id、setStepDone 按 id 定点切换），
                            // Err（待办已删/空标题等异常）Toast 提示；列表随仓库回流自动刷新
                            onStepAdd = { title ->
                                scope.launch {
                                    if (todoRepo.addStep(todo.id, title) is TodoOpResult.Err) {
                                        AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            onStepToggle = { stepId, done ->
                                scope.launch {
                                    if (todoRepo.setStepDone(todo.id, stepId, done) is TodoOpResult.Err) {
                                        AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            // 步骤侧滑删除：松手过阈值即删（removeStep 按 todo+step 双 id 定点滤除），
                            // 成功 Toast 反馈；Err Toast 提示、卡片由侧滑层自动滑回
                            onStepDelete = { stepId ->
                                scope.launch {
                                    when (todoRepo.removeStep(todo.id, stepId)) {
                                        TodoOpResult.Ok -> AppToasts.show(context, stepDeletedMessage)
                                        is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            // 附件：多选 URI 交仓库复制进私有目录并落库；点击本机附件直接打开，
                            // 同步附件先下载再打开（下载浮层在详情之后）；长按删除仅本机附件
                            onAttachmentsAdd = { uris ->
                                scope.launch {
                                    val sources = todoAttachmentSources(context, uris)
                                    if (sources.isNotEmpty() &&
                                        todoRepo.addAttachments(todo.id, sources) is TodoOpResult.Err
                                    ) {
                                        AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            onAttachmentOpen = attachmentOpener.open,
                            onAttachmentDelete = { attachmentId ->
                                scope.launch {
                                    when (todoRepo.removeAttachment(todo.id, attachmentId)) {
                                        TodoOpResult.Ok -> AppToasts.show(context, attachmentDeletedMessage)
                                        is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            // 完成情况浮层里的绿/红球切换：按所点分期落库（补完成先归账逾期、
                            // 取消完成出完成集合）；Err Toast 提示
                            onOccurrenceCompletedChange = { date, completed ->
                                scope.launch {
                                    if (todoRepo.setOccurrenceCompleted(todo.id, date, completed) is TodoOpResult.Err) {
                                        AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            // 置顶开关（详情菜单项）：落库后待办卡移入/移出「已置顶」组，
                            // 本浮层菜单文案随仓库回流自动切换；成功 Toast 同步反馈
                            onPinToggle = { pinned ->
                                scope.launch {
                                    when (todoRepo.setPinned(todo.id, pinned)) {
                                        TodoOpResult.Ok ->
                                            AppToasts.show(context, if (pinned) todoPinnedMessage else todoUnpinnedMessage)
                                        is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            // 倒计时开关：落库后课程详情的待办卡左区显示剩余天数（详情菜单文案随
                            // 仓库回流自动切换）
                            onCountdownToggle = { enabled ->
                                scope.launch {
                                    if (todoRepo.setCountdown(todo.id, enabled) is TodoOpResult.Err) {
                                        AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                            // 「添加到日历」（详情菜单项）：权限/账户选择/写入由 calendarAdd 编排；
                            // 重复待办把「当期副本」（dates = 所点分期，由课程详情的分期卡带入）
                            // 交给日历——事件落在所点期次而不是锚日期；副本只供日历规划，不进
                            // 落库路径。非重复待办或无逐期上下文时维持原始快照
                            onAddToCalendar = {
                                val occurrence = IsoDate.parseOrNull(todoDetailTargetDate)
                                val calendarTodo = if (todo.repeat.type != RepeatType.None && occurrence != null) {
                                    todo.copy(dates = listOf(occurrence))
                                } else {
                                    todo
                                }
                                calendarAdd.begin(listOf(calendarTodo))
                            },
                            // 「添加到闹钟」（详情菜单项）：按截止时刻（优先）或开始时刻把待办
                            // 写入系统时钟的一次性闹钟，跳转与 Toast 由 AddToAlarmFlow 编排
                            onAddToAlarm = { addToAlarm(todo) },
                            // 「归档」（详情菜单项）：落库后待办移入已归档页，本浮层随活跃列表反查
                            // 落空自动收起（同待办页详情的收场路径）；目标 id 同步显式清空——归档
                            // 条目取消归档后会重回活跃列表，残留 id 会让浮层凭空重新弹出；
                            // Err Toast 提示、浮层保持打开
                            onArchive = {
                                scope.launch {
                                    when (todoRepo.archiveTodo(todo.id)) {
                                        TodoOpResult.Ok -> {
                                            todoDetailTargetId = ""
                                            todoDetailTargetDate = ""
                                            AppToasts.show(context, todoArchivedMessage)
                                        }
                                        is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            },
                        )
                    }
                }
                LoadingOverlay(
                    visible = attachmentOpener.downloading,
                    message = attachmentDownloadingMessage,
                )
            }
            // 日历账户选择卡：详情菜单「添加到日历」的编排收口，画在详情浮层之后
            //（组合顺序即绘制顺序，盖在详情之上），磨砂采样源同页面顶栏。
            // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
            ScheduleOverlayTheme(overlayDarkTheme) {
                CalendarPickerHost(calendarAdd, hazeState = hazeState)
            }
            // 编辑待办浮层：详情顶栏「编辑」进入，画在详情之后（组合顺序即绘制顺序）叠在
            // 详情之上。todoEditTargetId 是期望目标（空 = 关），todoEditMounted 是挂载时的
            // 快照（表单初值只取一次）；visible 从当前列表反查：待办被删反查落空 → 自动收起
            val todoEditEntry = todos.firstOrNull { it.id == todoEditTargetId }
            todoEditMounted?.let { initial ->
                key(initial.id) {
                    // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                    ScheduleOverlayTheme(overlayDarkTheme) {
                        NewTodoSheet(
                            visible = todoEditEntry != null,
                            onDismissed = { todoEditMounted = null },
                            onDismiss = { todoEditTargetId = "" },
                            tagRepository = tagRepository,
                            scheduleRepository = repository,
                            groups = groups,
                            todos = todos,
                            // 选择分组浮层的「新建」走同一套整表写回（落盘失败 Toast 由 commitGroups 统一弹）
                            onGroupsChange = commitGroups,
                            existing = initial,
                            onConfirm = { updated ->
                                scope.launch {
                                    when (todoRepository?.updateTodo(updated)) {
                                        TodoOpResult.Ok -> todoEditTargetId = ""
                                        is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                        null -> Unit
                                    }
                                }
                            },
                            onDelete = {
                                scope.launch {
                                    when (todoRepository?.removeTodo(initial.id)) {
                                        TodoOpResult.Ok -> {
                                            // 反查落空本会让两个浮层自动收起，这里显式清 id 收尾
                                            //（删除的条目取消归档后会重回活跃列表，残留 id 会让
                                            // 浮层凭空重新弹出）
                                            todoEditTargetId = ""
                                            todoDetailTargetId = ""
                                            todoDetailTargetDate = ""
                                        }
                                        is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                        null -> Unit
                                    }
                                }
                            },
                        )
                    }
                }
            }

            // 交替课程选择弹窗：同格多门时才出现（见 onEditClick），选完开那一门的编辑面板。
            // 挂载与可见性分离（同浮层两段式关闭）：选完/关闭先播淡出，播完（onDismissed）才卸载
            var chooserMounted by remember { mutableStateOf(false) }
            val chooserVisible = editSession != null && chooserCourses.size > 1
            if (chooserVisible) chooserMounted = true
            if (chooserMounted) {
                AlternatePickerDialog(
                    courses = chooserCourses,
                    visible = chooserVisible,
                    onDismissed = { chooserMounted = false },
                    onDismiss = { chooserSourceId = "" },
                    onPick = { entry ->
                        chooserSourceId = ""
                        editTargetId = entry.id
                    },
                )
            }

            // 切换课表浮层挂载块：编辑栏「切换」打开。挂载与可见性分离（同课程面板的
            // 两段式关闭）：关闭先播浮层出场动画，播完（onDismissed）才真正卸载。
            // 导入课表浮层家族（入口浮层 + AI/教务/拾光/Wakeup/JSON/剪贴板子流程与
            // 确认框 + 教务课表网页页）已抽出为 ScheduleImportSheets，挂在本页末尾
            //（编辑栏「导入」与空态新建浮层「导入」卡两个入口共用，见彼处注释）
            var switcherMounted by remember { mutableStateOf(false) }
            if (switcherVisible) switcherMounted = true
            if (switcherMounted) {
                // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                ScheduleOverlayTheme(overlayDarkTheme) {
                    ScheduleSwitcherSheet(
                        visible = switcherVisible,
                        onDismissed = { switcherMounted = false },
                        schedules = schedulesState.value,
                        activeScheduleId = schedule.id,
                        // 「新建」= 打开表单浮层（复用 NewScheduleSheet）；盖上来时本浮层经
                        // covered 缩小后退，清开关（取消/确认）的瞬间同步回位
                        onCreate = { switcherCreateVisible = true },
                        // 新建表单盖上来时本浮层缩小后退（分层动效与待办详情→编辑一致）
                        covered = switcherCreateVisible,
                        onDismiss = { switcherVisible = false },
                        onSwitch = requestSwitch,
                        onDelete = onDeleteSchedule,
                        onExport = onExport,
                    )
                }
            }
            // 新建表单浮层：叠在切换课表之上（同待办详情→编辑的接线与动效）。
            // 确认创建 → 关表单回列表再走切换（脏则弹确认）；取消/返回只收表单
            var switcherCreateMounted by remember { mutableStateOf(false) }
            if (switcherCreateVisible) switcherCreateMounted = true
            if (switcherCreateMounted) {
                ScheduleOverlayTheme(overlayDarkTheme) {
                    NewScheduleSheet(
                        visible = switcherCreateVisible,
                        onDismissed = { switcherCreateMounted = false },
                        onDismiss = { switcherCreateVisible = false },
                        onConfirm = onCreateConfirm,
                    )
                }
            }

            // 课表设置浮层：内容自设置页迁入（改即时提交仓库，失败 Toast）。
            // 挂载与可见性分离（同切换课表浮层的两段式关闭）：关闭先播浮层出场动画，
            // 播完（onDismissed）才真正卸载
            var settingsSheetMounted by remember { mutableStateOf(false) }
            if (settingsSheetVisible) settingsSheetMounted = true
            if (settingsSheetMounted) {
                // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                ScheduleOverlayTheme(overlayDarkTheme) {
                    ScheduleSettingsSheet(
                        schedule = schedule,
                        // 设置浮层只在编辑态打开：课程/调课草稿才是网格真源，合并输入取草稿；
                        // 合并落库成功后同步回草稿，避免保存编辑用旧 span/旧节次覆盖结果
                        mergeCourses = editSession?.courses ?: schedule.courses,
                        adjustments = editSession?.adjustments ?: schedule.adjustments,
                        repository = repository,
                        visible = settingsSheetVisible,
                        onDismissed = { settingsSheetMounted = false },
                        onDismiss = { settingsSheetVisible = false },
                        onCoursesMerged = { merged -> editSession?.replaceAll(merged) },
                        onAdjustmentsMerged = { merged -> editSession?.replaceAdjustments(merged) },
                        onOpenAdjustments = {
                            adjustListMounted = true
                            adjustListVisible = true
                        },
                        onOpenDayAdjust = {
                            dayAdjustMounted = true
                            dayAdjustVisible = true
                        },
                        extraCovered = adjustListVisible || adjustCourseId.isNotEmpty() ||
                            dayAdjustVisible,
                    )
                }
            }

            // 课表外观浮层：浏览态顶栏「更多」菜单打开（内容与个性化子页「课表」分组
            // 同源，见 ScheduleAppearanceSheet）。挂载与可见性分离（两段式关闭，同切换
            // 课表浮层）：关闭先播出场动画，播完（onDismissed）才卸载
            if (appearanceSheetMounted) {
                // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                ScheduleOverlayTheme(overlayDarkTheme) {
                    ScheduleAppearanceSheet(
                        daysPerWeek = schedule.daysPerWeek,
                        // 与网格同源的参考节时长（下限按有课节次最长节推导）
                        referenceDurationMinutes = cardHeightReferenceMinutes,
                        // 滑条与网格读同一份实时状态：拖到哪，课表就实时呈现到哪
                        cardHeights = cardHeights,
                        onCardHeightsChange = onCardHeightsChange,
                        cardCornerRadius = cardCornerRadius,
                        onCardCornerRadiusChange = onCardCornerRadiusChange,
                        cardTextScale = cardTextScale,
                        onCardTextScaleChange = onCardTextScaleChange,
                        showTeacher = showTeacher,
                        onShowTeacherChange = onShowTeacherChange,
                        showCourseNote = showCourseNote,
                        onShowCourseNoteChange = onShowCourseNoteChange,
                        showGridLines = showGridLines,
                        onShowGridLinesChange = onShowGridLinesChange,
                        scheduleCardStyle = cardStyle,
                        onScheduleCardStyleChange = onScheduleCardStyleChange,
                        scheduleBackground = scheduleBackground,
                        onScheduleBackgroundChange = onScheduleBackgroundChange,
                        scheduleColorMode = scheduleColorMode,
                        onScheduleColorModeChange = onScheduleColorModeChange,
                        visible = appearanceSheetVisible,
                        onDismiss = { appearanceSheetVisible = false },
                        onDismissed = { appearanceSheetMounted = false },
                    )
                }
            }

            // 有效课表（编辑态 = 课程/调课草稿）：调课列表与编辑面板的校验口径。
            // 仓库里的调课是上次保存的结果，草稿里的才是用户眼前的数据
            val effectiveSchedule = schedule.copy(
                courses = editSession?.courses ?: schedule.courses,
                adjustments = editSession?.adjustments ?: schedule.adjustments,
            )

            // 设置 → 设置调课：列表叠在设置浮层之上（画在设置之后）
            // visible 是 saveable：旋转恢复出 visible=true 时 mounted 必须跟上，
            // 否则列表不渲染、设置浮层还因 extraCovered 停在「被覆盖」的缩小态
            if (adjustListVisible) adjustListMounted = true
            if (adjustListMounted) {
                // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                ScheduleOverlayTheme(overlayDarkTheme) {
                    AdjustmentListSheet(
                        visible = adjustListVisible,
                        schedule = effectiveSchedule,
                        covered = adjustCourseId.isNotEmpty(),
                        onDismiss = { adjustListVisible = false },
                        onDismissed = { adjustListMounted = false },
                        onEdit = { adjustment ->
                            adjustCourseId = adjustment.courseId
                            adjustFromWeek = adjustment.fromWeek
                            adjustExistingId = adjustment.id
                        },
                        onDelete = { adjustment -> editSession?.removeAdjustment(adjustment.id) },
                    )
                }
            }

            // 调课编辑浮层：长按菜单 / 列表点击 / 点调课卡都汇到这里。
            // 请求由 saveable 的 id/周状态派生；收场动画期间用 mounted 快照保持内容稳定
            val adjustRequest = if (adjustCourseId.isNotEmpty()) {
                AdjustRequest(adjustCourseId, adjustFromWeek, adjustExistingId)
            } else {
                null
            }
            var mountedAdjustRequest by remember { mutableStateOf<AdjustRequest?>(null) }
            if (adjustRequest != null) mountedAdjustRequest = adjustRequest
            mountedAdjustRequest?.let { request ->
                key(request) {
                    // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                    ScheduleOverlayTheme(overlayDarkTheme) {
                        AdjustCourseSheet(
                            visible = adjustRequest != null,
                            schedule = effectiveSchedule,
                            courseId = request.courseId,
                            initialFromWeek = request.fromWeek,
                            existingId = request.existingId.takeIf { it.isNotEmpty() },
                            onDismiss = {
                                adjustCourseId = ""
                                adjustFromWeek = 0
                                adjustExistingId = ""
                            },
                            onDismissed = { mountedAdjustRequest = null },
                            onConfirm = { adjustment ->
                                if (editSession?.adjustments?.any { it.id == adjustment.id } == true) {
                                    editSession.updateAdjustment(adjustment.id, adjustment)
                                } else {
                                    editSession?.addAdjustment(adjustment)
                                }
                                adjustCourseId = ""
                                adjustFromWeek = 0
                                adjustExistingId = ""
                            },
                            onDelete = request.existingId.takeIf { it.isNotEmpty() }?.let { id ->
                                {
                                    editSession?.removeAdjustment(id)
                                    adjustCourseId = ""
                                    adjustFromWeek = 0
                                    adjustExistingId = ""
                                }
                            },
                        )
                    }
                }
            }

            // 整天调休浮层：设置 → 调休。确认只写编辑草稿（课程/调课同批保存），
            // 与单次调课面板一致；收场动画期间用 mounted 快照保持内容稳定。
            // 初值：原周 = 当前浏览周；原星期 = 浏览今周时取今天，否则周一
            if (dayAdjustVisible) dayAdjustMounted = true
            if (dayAdjustMounted) {
                // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
                ScheduleOverlayTheme(overlayDarkTheme) {
                    DayAdjustSheet(
                        visible = dayAdjustVisible,
                        schedule = effectiveSchedule,
                        initialWeek = week.coerceIn(1, schedule.totalWeeks.coerceAtLeast(1)),
                        initialDay = if (week == todayWeek) todayIso.isoDayOfWeek() else 1,
                        onDismiss = { dayAdjustVisible = false },
                        onDismissed = { dayAdjustMounted = false },
                        onConfirm = { upserts, removals ->
                            val session = editSession
                            if (session != null) {
                                removals.forEach(session::removeAdjustment)
                                upserts.forEach { adjustment ->
                                    // 统一「先删再追加」：本次调休的卡排到列表末尾。同格重叠时
                                    // 后添加的卡优先显示（覆盖口径），就地更新会让旧卡反压新卡
                                    session.removeAdjustment(adjustment.id)
                                    session.addAdjustment(adjustment)
                                }
                            }
                            dayAdjustVisible = false
                        },
                    )
                }
            }

            // 长按卡片的上下文菜单（Popup 独立窗口，位置由卡片坐标决定）。
            // 单节与跨节课程都可复制：粘贴端保留源课跨度
            menuAnchor?.let { anchor ->
                val copiedToast = stringResource(R.string.toast_course_copied)
                val session = editSession
                val source = session?.courses?.firstOrNull { it.id == anchor.courseId }
                // 调课卡的菜单只保留「编辑调课」：复制/新建交替针对周期课程，不适用于单次例外
                val adjusted = anchor.adjustmentId?.let { id ->
                    session?.adjustments?.firstOrNull { it.id == id }
                }
                if (adjusted != null) {
                    CourseContextMenu(
                        anchor = anchor.rect,
                        expanded = menuVisible,
                        onDismiss = { menuVisible = false },
                        onCopy = null,
                        onAdjust = {
                            adjustCourseId = adjusted.courseId
                            adjustFromWeek = adjusted.fromWeek
                            adjustExistingId = adjusted.id
                            menuVisible = false
                        },
                        adjustIsEditing = true,
                        hazeState = hazeState,
                        onExitFinished = { menuAnchor = null },
                    )
                } else {
                    // 当前浏览周不是该课的上课周时没有可调课次，隐藏调课项
                    val existingAdjustment = source?.let { session.adjustmentFor(it.id, week) }
                    val canAdjust = source != null && source.weeks.contains(week)
                    CourseContextMenu(
                        anchor = anchor.rect,
                        expanded = menuVisible,
                        onDismiss = { menuVisible = false },
                        onCopy = source?.let { entry ->
                            {
                                copiedEntry = entry
                                AppToasts.show(context, copiedToast)
                                menuVisible = false
                            }
                        },
                        onNewAlternate = {
                            alternateSourceId = anchor.courseId
                            menuVisible = false
                        },
                        onAdjust = if (canAdjust) {
                            {
                                adjustCourseId = anchor.courseId
                                adjustFromWeek = week
                                adjustExistingId = existingAdjustment?.id ?: ""
                                menuVisible = false
                            }
                        } else {
                            null
                        },
                        adjustIsEditing = existingAdjustment != null,
                        hazeState = hazeState,
                        // 锚点保留到退场播完（收起只翻 menuVisible）：退场期间内容稳定、动作仍可命中
                        onExitFinished = { menuAnchor = null },
                    )
                }
            }

            // 空位长按的粘贴菜单：只有剪贴板有课时才会被 onSlotLongClick 打开。
            // 粘贴 = 以快照为模板在长按格新建一门课（星期/起始节换成目标格、跨度随源课保留），
            // 其余参数原样保留；剪贴板不清空，可连续粘贴多格
            pasteAnchor?.let { anchor ->
                SlotContextMenu(
                    anchor = anchor.rect,
                    expanded = pasteVisible,
                    onDismiss = { pasteVisible = false },
                    hazeState = hazeState,
                    // 锚点保留到退场播完，同上方 menuAnchor
                    onExitFinished = { pasteAnchor = null },
                    onPaste = {
                        pasteVisible = false
                        // 会话与剪贴板快照在点选帧读取，随后直接落格
                        val session = editSession
                        val source = copiedEntry
                        if (session != null && source != null) {
                            val entry = source.pastedAt(anchor.day, anchor.slotId)
                            // 跨节粘贴会覆盖下方格子：整份预检兜住同格冲突 / 末节越界 /
                            // 跨课表粘贴的周次越界；只拦与这门新课相关的错误，草稿里无关的旧错误不误伤
                            val blocking = ScheduleValidator
                                .validateCourses(schedule.copy(courses = session.courses + entry))
                                .firstOrNull { it.involvesCourse(entry.id) }
                            if (blocking != null) {
                                AppToasts.show(context, blocking.toPasteMessage(context, entry.span))
                            } else {
                                session.add(entry)
                            }
                        }
                    },
                )
            }

        }
        // 新建课表浮层：无激活课表的空态经「创建课表」按钮打开。挂在空态/网格 if-else 之外——
        // 创建成功瞬间新课表就位、空态翻转为网格，浮层照常播完出场动画（onDismissed）才卸载。
        // 「导入」卡 = 不手动建空表，点击即刻唤起导入课表浮层（挂在本浮层之后的宿主）；
        // 导入浮层盖上来时本浮层缩小后退（分层动效同其他浮层叠层）
        if (newScheduleVisible) newScheduleMounted = true
        if (newScheduleMounted) {
            // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
            ScheduleOverlayTheme(overlayDarkTheme) {
                NewScheduleSheet(
                    visible = newScheduleVisible,
                    onDismissed = { newScheduleMounted = false },
                    onDismiss = { newScheduleVisible = false },
                    onImport = { importSheetVisible = true },
                    covered = importSheetVisible,
                    onConfirm = { name, start, end ->
                        scope.launch {
                            when (val r = repository.createSchedule(name, start, end)) {
                                // 无激活课表时 createSchedule 自动激活新课表，空态自行翻转为网格
                                is ReadResult.Ok -> newScheduleVisible = false
                                // 失败（名称非法等）走系统 Toast，表单保持原样便于修正
                                is ReadResult.Err -> AppToasts.show(context, r.error.toEditMessage(context))
                            }
                        }
                    },
                )
            }
        }
        // 导入课表浮层家族：编辑栏「导入」（有课表）与新建浮层「导入」卡（空态）共用同一
        // 宿主，挂在页面最末——组合序在所有浮层之后：子浮层与教务课表网页页画在最上层，
        // 返回键也先于本页其他浮层收到（网页页 → 确认框 → 输入浮层 → AI 识别 → 导入入口
        // 浮层）。子浮层可见性/导入运行态/学校会话派生全由宿主自持，本页只持有入口浮层开关。
        // OverlaySheet 家族跟应用主题（见 ScheduleOverlayTheme）
        ScheduleOverlayTheme(overlayDarkTheme) {
            ScheduleImportSheets(
                visible = importSheetVisible,
                onDismiss = { importSheetVisible = false },
                repository = repository,
                schools = schools,
                aiChatRepository = aiChatRepository,
                // AI 设置出口：宿主已收起自身浮层串（含入口浮层），本页直转设置页 AI 子页
                onOpenAiSettings = onOpenAiSettings,
                // 账号与同步出口：宿主已收起自身浮层串（含入口浮层），这里收切换浮层与
                // 编辑态（整库回滚，同编辑栏取消）后转页
                onOpenAccountSync = {
                    switcherVisible = false
                    if (editing) cancelEdit()
                    onOpenAccountSync()
                },
                onNavBarOverlayChange = { importNavOverlayActive = it },
                onImported = onImportedSchedule,
                aiWebTransition = aiWebTransition,
                schoolWebTransition = schoolWebTransition,
            )
        }
        // 脏草稿确认：切换/导入落库成功而有未保存草稿时弹出（requestSwitch 置
        // pendingSwitchId）。挂页面末尾（导入宿主之后）：导入落库关浮层串的同时弹出，
        // 确认框盖在退场中的浮层串上；返回键也先于其他浮层收到（优先级最高，同原
        // 共用挂载块的排布）
        var discardMounted by remember { mutableStateOf(false) }
        val discardVisible = pendingSwitchId.isNotEmpty()
        if (discardVisible) discardMounted = true
        if (discardMounted) {
            DiscardSwitchConfirmDialog(
                visible = discardVisible,
                onDismissed = { discardMounted = false },
                onCancel = { pendingSwitchId = "" },
                onConfirm = { performSwitch(pendingSwitchId) },
            )
        }
        // 底部导航栏让位：新建课表浮层（空态）、导入流程的全屏网页（教务课表页/拾光
        // 网页）与编辑态底部动作行（含退场动画）任一在场即隐藏。多个上报源合并成一次
        // 上报——宿主只写 importNavOverlayActive，这里统一发给调用方，避免网页退场写回的
        // false 提前撤掉仍在前场的新建浮层让位，也保证动作行滑下后导航栏才回来
        LaunchedEffect(newScheduleMounted, importNavOverlayActive, editActionRowMounted) {
            onOverlayOverNavBarChange(
                newScheduleMounted || importNavOverlayActive || editActionRowMounted,
            )
        }
    }
}

/** 顶栏总高估算（状态栏 + 顶栏行 + 日期行 + 星期行），首帧后由实测值覆盖 */
private val HeaderHeightGuess = 168.dp

/**
 * 长按菜单的锚点：被长按卡的 id（菜单动作用它回查草稿）与卡片的窗口坐标（菜单贴卡片定位）。
 * 非 saveable 的瞬时状态，见 [ScheduleScreen] 里的 menuAnchor。
 */
private data class CardMenuAnchor(
    val courseId: String,
    /** 非空 = 被长按的是调课卡，菜单只给「编辑调课」 */
    val adjustmentId: String?,
    val rect: Rect,
)

/**
 * 空位长按菜单的锚点：被长按格的星期与节次（粘贴动作以这格为目标建课）+ 格子的窗口坐标
 * （菜单贴格子定位）。非 saveable 的瞬时状态，同 [CardMenuAnchor]。
 */
private data class SlotMenuAnchor(val day: Int, val slotId: Int, val rect: Rect)

/**
 * 课程剪贴板的 Saver：CourseEntry 走存储 JSON 序列化（同 [ScheduleEditSession.Saver] 存草稿），
 * 旋转 / 进程重建后剪贴板不丢；空串表示「没有复制」。
 */
private val CopiedEntrySaver: Saver<CourseEntry?, String> = Saver(
    save = { entry -> entry?.let { ScheduleJson.encodeStorage<CourseEntry>(it) } ?: "" },
    restore = { text -> if (text.isEmpty()) null else ScheduleJson.decodeStorage<CourseEntry>(text) },
)

/**
 * 课程面板请求：三种入口（点课卡编辑 / 空格新建 / 长按新建交替课）归一后的参数快照。
 * 三个入口互斥；数据类相等性配合 key() 使用——同一目标重组合不重建面板，换目标才重建。
 */
private data class AddCourseRequest(
    val day: Int,
    val slot: TimeSlot,
    val existing: CourseEntry? = null,
    val alternateFrom: CourseEntry? = null,
)

/**
 * 调课编辑面板请求：课程 id + 原课次周 + 已有调课 id（空 = 新建）。
 * 三个入口（长按菜单 / 列表点击 / 点调课卡）归一成同一份参数；数据类相等性配合 key()。
 */
private data class AdjustRequest(
    val courseId: String,
    val fromWeek: Int,
    val existingId: String,
)

/**
 * 数据层错误 → 用户可读文案（编辑流程的 Toast 用）。课程类错误一律点名到课程或给中文结论，
 * 绝不把内部 id / 英文 message 直接抛给用户；真正没覆盖到的形态才落到通用文案。
 */
internal fun ScheduleError.toEditMessage(context: Context): String = when (this) {
    is ScheduleError.CourseFieldInvalid -> when (reason) {
        FieldReason.BlankName -> context.getString(R.string.error_course_name_blank)
        else -> context.getString(R.string.error_unexpected)
    }
    is ScheduleError.WeeksBeyondTerm -> context.getString(R.string.error_weeks_beyond_term)
    // 末周被收掉后放不下的课：给中文结论（课程名请去网格里看）
    is ScheduleError.TermEndInvalid -> context.getString(R.string.error_term_end_short)
    // 学期被改短/改窄后放不下的课：说清是哪几门
    is ScheduleError.CoursesOutOfRange -> context.getString(
        R.string.error_courses_out_of_range,
        affected.size,
        affected.take(3).joinToString { it.name },
    )
    // 冲突对里 a 是列表靠前的那门（新增的课总在末尾），故指它
    is ScheduleError.GridConflict -> context.getString(R.string.error_grid_conflict, a.name)
    is ScheduleError.AdjustmentSourceInvalid ->
        context.getString(R.string.error_adjust_source_invalid, courseName, fromWeek)
    is ScheduleError.AdjustmentTargetInvalid -> context.getString(R.string.error_adjust_target_invalid)
    is ScheduleError.AdjustmentUnchanged -> context.getString(R.string.error_adjust_unchanged)
    is ScheduleError.AdjustmentConflict -> context.getString(R.string.error_adjust_conflict, conflictName)
    is ScheduleError.AdjustmentDuplicate ->
        context.getString(R.string.error_adjust_duplicate, courseName, fromWeek)
    is ScheduleError.AdjustmentCourseMissing -> context.getString(R.string.error_adjust_course_missing)
    is ScheduleError.PersistFailed -> context.getString(R.string.error_persist_failed)
    is ScheduleError.NotFound -> context.getString(R.string.error_not_found)
    is ScheduleError.ImportFormatInvalid -> context.getString(R.string.error_import_format)
    is ScheduleError.ImportVersionUnsupported -> context.getString(R.string.error_import_version)
    is ScheduleError.ImportKindMismatch -> context.getString(R.string.error_import_kind)
    // 导入第三方数据可能触发的设置类错误：给出具体结论而非通用兜底
    is ScheduleError.InvalidScheduleName -> context.getString(R.string.error_schedule_name)
    is ScheduleError.TermRangeInvalid -> context.getString(R.string.error_term_range)
    is ScheduleError.DaysPerWeekInvalid -> context.getString(R.string.error_days_per_week)
    is ScheduleError.SlotCountInvalid -> context.getString(R.string.error_slot_count)
    is ScheduleError.SlotDurationInvalid -> context.getString(R.string.error_slot_duration)
    is ScheduleError.SlotTimeFormatInvalid -> context.getString(R.string.error_slot_time_format)
    is ScheduleError.SlotOrderInvalid -> context.getString(R.string.error_slot_order)
    // 真正没覆盖到的形态：不把内部 message 抛给用户
    else -> context.getString(R.string.error_unexpected)
}

/** 粘贴预检错误 → 用户可读文案：跨节课程放不下时提示换位置，其余沿用编辑流程文案 */
private fun ScheduleError.toPasteMessage(context: Context, span: Int): String = when (this) {
    is ScheduleError.CourseFieldInvalid -> when (reason) {
        FieldReason.SpanOutOfRange ->
            context.getString(R.string.error_paste_span_out_of_range, span)
        else -> toEditMessage(context)
    }
    else -> toEditMessage(context)
}

/** 无激活课表时的空状态：图标 + 标题 + 说明 + 新建按钮（打开 [NewScheduleSheet]） */
@Composable
private fun EmptyScheduleContent(
    onCreateSchedule: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // 空态落在窗口正中间：纵向居中、横向居中（EmptyState 自带 48dp 对称内距，
    // 不影响内容块的视觉中心）
    Box(
        modifier = modifier,
        contentAlignment = Alignment.Center,
    ) {
        EmptyState(
            icon = FreshIcons.CalendarRegular,
            title = stringResource(R.string.empty_title),
            description = stringResource(R.string.empty_desc),
        ) {
            EmptyStateActionButton(
                label = stringResource(R.string.create_schedule),
                onClick = onCreateSchedule,
            )
        }
    }
}

/**
 * 课表页 OverlaySheet 家族的主题作用域（包裹浮层调用，不进页面内容）：课表页内容
 * 随背景图颜色模式覆盖深浅（壁纸明暗 / 手动指定），浮层统一改取应用全局主题的深浅
 * （[darkTheme] = MainActivity 的 app 级 light/dark），与壁纸无关；浮层上叠的选择卡
 * 与输入卡位于浮层组合内，随所属浮层同源。长按菜单、淡入确认框这类小浮层不在此列，
 * 仍跟课表页深浅。
 */
@Composable
private fun ScheduleOverlayTheme(
    darkTheme: Boolean,
    content: @Composable () -> Unit,
) {
    FreshTheme(darkTheme = darkTheme, accent = MaterialTheme.accentSpec, content = content)
}

@Preview(showBackground = true)
@Composable
private fun ScheduleScreenPreview() {
    FreshTheme {
        ScheduleScreen(overlayDarkTheme = false)
    }
}
