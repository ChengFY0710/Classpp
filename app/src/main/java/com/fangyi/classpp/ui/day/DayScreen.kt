package com.fangyi.classpp.ui.day

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.overscroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ScheduleRepository
import com.fangyi.classpp.data.OpResult
import com.fangyi.classpp.data.TagRepository
import com.fangyi.classpp.data.TodoFilter
import com.fangyi.classpp.data.TodoOpResult
import com.fangyi.classpp.data.TodoReadResult
import com.fangyi.classpp.data.TodoRepository
import com.fangyi.classpp.data.calendar.ChineseDayMarks
import com.fangyi.classpp.data.datesCoveredWithin
import com.fangyi.classpp.data.expandRepeatOccurrences
import com.fangyi.classpp.data.expandTimelineOccurrences
import com.fangyi.classpp.data.filterTodos
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.TimeText
import com.fangyi.classpp.data.occurrencesOn
import com.fangyi.classpp.data.weekOf
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoGroup
import com.fangyi.classpp.data.model.TodoTimeKind
import com.fangyi.classpp.data.withMatchedCourseTag
import com.fangyi.classpp.ui.LocalToday
import com.fangyi.classpp.ui.rememberDayImageDark
import com.fangyi.classpp.ui.components.BottomFadeScrim
import com.fangyi.classpp.ui.components.DayCalendar
import com.fangyi.classpp.ui.components.DayCalendarFoldState
import com.fangyi.classpp.ui.components.DayCourseAlert
import com.fangyi.classpp.ui.components.DayCourseAlertState
import com.fangyi.classpp.ui.components.DayTask
import com.fangyi.classpp.ui.components.DayTaskAlldayAlert
import com.fangyi.classpp.ui.components.DayTimeline
import com.fangyi.classpp.ui.components.DayTodoAlert
import com.fangyi.freshui.component.LoadingOverlay
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.effect.TopBarBlurFadeDistance
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.topBarBlurOverhang
import com.fangyi.freshui.effect.topBarBlurProgress

import com.fangyi.freshui.motion.BlurText
import com.fangyi.freshui.motion.DragDirection
import com.fangyi.freshui.motion.DragDirectionLock
import com.fangyi.freshui.motion.FreezeFrame
import com.fangyi.freshui.motion.LocalPageOverlayTransform
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.OffsetOverscrollEffect
import com.fangyi.freshui.motion.PageOverlayTransitionState
import com.fangyi.freshui.motion.ProvideOverscroll
import com.fangyi.freshui.motion.RubberBandLazyColumn
import com.fangyi.freshui.motion.TabTransitionState
import com.fangyi.freshui.motion.TiltParallaxEffects
import com.fangyi.freshui.motion.TiltParallaxState
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.motion.rememberDeviceCornerRadius
import com.fangyi.freshui.motion.rememberTiltParallaxState
import com.fangyi.freshui.motion.sharePointerInputWithSiblings
import com.fangyi.freshui.motion.tiltParallax
import com.fangyi.freshui.motion.transitionFreeze
import com.fangyi.freshui.component.NavReserve
import com.fangyi.classpp.ui.note.CalendarPickerHost
import com.fangyi.classpp.ui.note.NewTodoSheet
import com.fangyi.classpp.ui.note.TodoDetailSheet
import com.fangyi.classpp.ui.note.deadlineColor
import com.fangyi.classpp.ui.note.rememberAddToAlarm
import com.fangyi.classpp.ui.note.rememberCalendarAddState
import com.fangyi.classpp.ui.note.rememberTodoAttachmentOpener
import com.fangyi.classpp.ui.note.repeatCardText
import com.fangyi.classpp.ui.note.toAbsoluteDateText
import com.fangyi.classpp.ui.note.todoAttachmentSources
import com.fangyi.classpp.ui.schedule.CourseColor
import com.fangyi.classpp.ui.schedule.CourseDetailSheet
import com.fangyi.classpp.ui.schedule.CourseTodoSheet
import com.fangyi.classpp.ui.schedule.courseTagColors
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.DayCardShape
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalStatusBarHeight
import com.fangyi.freshui.theme.LocalStatusBarInsets
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.isDarkTheme
import com.kyant.shapes.RoundedRectangle
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.util.GregorianCalendar
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 接管 02↔04 吸附所需的最小竖向确认距离（× touchSlop）。
 *
 * 横滑起手常带一小段竖向弧线，刚过方向锁阈值就去停吸附，会让横滑把在途吸附
 * 打断、再按阈值重新吸附（表现为「左右滑触发阈值」）。因此要求竖向位移达到
 * 这个距离、且仍明显压过横向位移，才允许接管；未确认前一律不消费、不动画。
 */
private const val SnapTakeOverConfirmSlopFactor = 2f

/** 上课提醒卡与日历卡的间距 */
private val CourseAlertTopSpacing = 10.dp

/** 上课提醒卡的时刻对表间隔：倒计时按分钟显示，30s 步进保证一分钟内跳字 */
private const val CourseAlertResyncMillis = 30_000L

/** 01 态内容区预组合的 idle 等待：落定后再留一段静默，避免首挂载撞上转场尾帧 */
private const val ContentPrewarmDelayMillis = 200L

/** 02 态顶栏预挂载的 idle 等待：与内容区预组合同一节奏，等吸附/切页彻底落定 */
private const val TopBarPrewarmDelayMillis = 200L

/** 时间轴与上方提醒卡（全天任务卡 / 待办提醒卡）的间距；两张卡都折叠时自然成为与上课提醒卡的间距 */
private val TimelineTopSpacing = 10.dp

/**
 * 末行之后的尾部留白：扩大内容列表的可滚动范围（与课表页 CourseGrid 同款，
 * 叠加在 contentPadding 的导航栏 inset + NavReserve 之上）。
 * 内容较少时末段时间轴/卡片也能拉离屏底阅读；按需调整此常量即可。
 */
private val TrailingScrollSpace = 120.dp

/**
 * 内容列表条目的复用桶（LazyColumn contentType）：占位 Spacer、日历卡、横滑内容组三种
 * 形态的结构与测量差异极大，不分桶时节点跨形态回收、复用即整棵重编。只影响回收归类，
 * 不参与视觉与转场。
 */
private const val DayListTypeSpacer = "spacer"
private const val DayListTypeCalendar = "calendar"
private const val DayListTypeContent = "content"

/**
 * 日程页（AppTab.Agenda）：手势驱动的台历三态页面。
 *
 * 真实状态只有 01 台历（[DayStage.Calendar]）、02 台历缩小态（[DayStage.Compact]）、
 * 04 台历完全收起态（[DayStage.Schedule]）；设计稿 03 只是 02↔04 的中间构图，由
 * open/collapse 两个进度派生，不存在停留点。
 *
 * 01→02：图片从全屏连续收成顶部圆角卡、日期组移入卡片、底部模糊层变为卡片下段
 * 模糊带、白卡从屏底升入、底部渐变遮罩（BottomFadeScrim）从屏底跟手升入。02→04：
 * 白卡上移、图片卡收窄下移、顶栏渐入。02 禁止下滑
 * 回 01；点 02 图片卡用同一曲线重播 02→01（纯视觉，不写持久化）。所有几何集中在
 * [DayGeometry]，每帧只在 layout/draw 阶段读进度，拖拽不触发重组。
 *
 * 背景图仍是唯一图片源（[DayImageStore]）；ic_image 仍呼起 [DayImageSheet]，浮层
 * 在场时继续藏底部导航栏。
 *
 * [active]：本页是否为选中 tab，由宿主以 `derivedStateOf { tab == pagerState.selectedTab }`
 * 提供 **State**。读取全部收口在页内小宿主（视差 / 失活清理 / 状态栏图标 / 预组合 /
 * 手势门控 / 换图按钮）与两处事件期读取（根级 nestedScroll 与 pointerInput）里，
 * 切 tab 不重执行本页函数体，只有对应小宿主失效。
 *
 * [todoRepository] 喂日历卡的待办小点与日历卡下方的待办提醒卡（DayTodoAlert）：前者
 * 按 DayCalendar 回报的网格窗口取覆盖日期（[datesCoveredWithin]），后者按截止窗口
 * （逾期 ~ 后天）取未完成待办；未注入（预览/首帧）都按无待办处理。是否显示相对查看日
 * 已逾期的待办由 [showOverdueTodos] 决定（个性化「日程」开关，默认关闭，关闭后只看
 * 查看日起 2 天内截止的）。待办提醒卡行与时间轴
 * 待办卡可点击唤起待办详情浮层（TodoDetailSheet，与待办页同款两段式接线，含备注/步骤/
 * 倒计时与「编辑」叠层 NewTodoSheet）。
 *
 * [tagRepository] 只喂待办提醒卡的标签配色（与待办页同源，见 tagColorMap）；
 * 未注入（预览/首帧）标签回落主题 Primary。
 *
 * [scheduleRepository] 只喂日历卡下方的上课提醒卡（DayCourseAlert）：按今天的周号/星期/
 * 周规律取该上的课，结合当前时刻给出倒计时/上课中/课已上完/今日无课；未注入（预览/
 * 首帧）按「今日无课」处理。有课的上课提醒卡与时间轴上课卡（DayTaskCard.Course）可点击
 * 唤起课程详情浮层（CourseDetailSheet，与课表页同款两段式接线，含备注编辑、课程待办与
 * 「新建课程待办」叠层浮层），浮层在场时经 [onOverlayOverNavBarChange] 藏底部导航栏。
 *
 * [tabTransition]：tab 转场状态只读视图（TabPager 状态机）。非空时，01 顶部磨砂与
 * 02 图片下段模糊带在 tab 转场期间冻结重放就位帧；宿主经 [LocalPageOverlayTransform]
 * 注入设置页覆盖层视差状态后，视差期间同样冻结。冻结还要求页面内部静止
 * （[DayTransitionState.isAtRest]）且背景图换图淡入已完成，否则回退实时绘制。
 */
@Composable
internal fun DayScreen(
    /** 启动时经 IO 预读的持久化快照：首挂载不再在主线程读盘/解析 JSON */
    initialData: DayInitialData,
    modifier: Modifier = Modifier,
    active: State<Boolean> = remember { mutableStateOf(true) },
    todoRepository: TodoRepository? = null,
    scheduleRepository: ScheduleRepository? = null,
    tagRepository: TagRepository? = null,
    /** 是否显示相对查看日已逾期的待办（个性化「日程」开关，默认关闭） */
    showOverdueTodos: State<Boolean> = mutableStateOf(false),
    /** 顶栏右侧 AI 按钮：唤起宿主（MainActivity）根级的 AI 对话浮层 */
    onOpenAiChat: () -> Unit = {},
    onOverlayOverNavBarChange: (Boolean) -> Unit = {},
    tabTransition: TabTransitionState? = null,
    /** 台历图 → 底部导航栏联动快照（宿主持有）：本页镜像全屏覆盖率与当前图明暗 */
    navImageState: DayNavBarImageState? = null,
) {
    // 薄外壳：不读 active、不持有页面状态；主体自成 restart scope
    DayScreenContent(
        initialData = initialData,
        modifier = modifier,
        active = active,
        todoRepository = todoRepository,
        scheduleRepository = scheduleRepository,
        tagRepository = tagRepository,
        showOverdueTodos = showOverdueTodos,
        onOpenAiChat = onOpenAiChat,
        onOverlayOverNavBarChange = onOverlayOverNavBarChange,
        tabTransition = tabTransition,
        navImageState = navImageState,
    )
}

@Composable
private fun DayScreenContent(
    initialData: DayInitialData,
    modifier: Modifier,
    active: State<Boolean>,
    todoRepository: TodoRepository?,
    scheduleRepository: ScheduleRepository?,
    tagRepository: TagRepository?,
    showOverdueTodos: State<Boolean>,
    onOpenAiChat: () -> Unit,
    onOverlayOverNavBarChange: (Boolean) -> Unit,
    tabTransition: TabTransitionState?,
    navImageState: DayNavBarImageState?,
) {
    val context = LocalContext.current
    val today = LocalToday
    // 选中查看的日期：默认今天；跨零点 today 变化时随 remember(today) 自动重置回今天
    //（与下方跨天重置同拍）。日历点选/「回到今天」只改这里，页面日期文案、背景图、
    // 时间轴任务全部按它取
    var selectedDate by remember(today) { mutableStateOf(today) }
    // 日历点选跳日指令（02/04 态下发——内容区可见的两个形态）：目标日 + 递增会话号
    //（DayContentSwipe 的驱动 key）。相邻日回放手势式滑动、非相邻日走「先退后进」的
    // 整页滑入（旧日先缩小淡出，淡出接近尾声目标日再从方向侧滑入）；两条路径都在
    // 转场起步时先提交日期（日历球/图片卡日期/背景图与动画同帧联动，不等落位）。
    // 01 台历页点击（内容不在视野内）与跨天重置不经此路径，照旧直接换日
    var jumpTargetDate by remember { mutableStateOf<IsoDate?>(null) }
    var jumpSession by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current
    val pxPerDp = density.density
    val scope = rememberCoroutineScope()
    // 02 端点的整组过滚动：直接复用 ui.motion 的 OffsetOverscrollEffect，
    // 阻尼比例、回弹弹簧与内容区 OverScroll 完全同款；效果节点挂在整页上，
    // 容器尺寸就是屏幕，拉出曲线和 04 的内容列表一致。
    val compactOverscroll = remember(scope) {
        OffsetOverscrollEffect(
            animationScope = scope,
            animationSpec = OffsetOverscrollEffect.DefaultAnimationSpec,
            maxFraction = OffsetOverscrollEffect.DefaultMaxFraction,
        )
    }
    val view = LocalView.current
    val activity = remember(view) { view.context.findActivity() }
    val darkTheme = MaterialTheme.isDarkTheme
    // 01 静止态全屏图满幅直角；滑动一开始才取机身真实 R 角，01→02 再连续
    // 过渡到 DayCardShape 的 24dp。图片卡外层用 shapes 库的 RoundedRectangle
    // 裁剪，圆滑圆角与白卡同源。
    val deviceCornerRadius = rememberDeviceCornerRadius()

    // 图片采样与白卡采样分开：图片 scrim/模糊带只采图片，顶栏只采内容卡，
    // 避免两种材质互相串色（Haze 2 一个 State 可以承载多种源，这里刻意隔离）。
    val imageHazeState = rememberHazeState()
    val contentHazeState = rememberHazeState()

    // 「添加到日历」流程（待办详情菜单项唤起）：权限/列账户/写入/账户选择卡全在
    // CalendarAddFlow 编排（与待办页详情共用同一套），这里取状态与总入口
    val calendarAdd = rememberCalendarAddState()
    // 「添加到闹钟」（待办详情菜单项）：目标时刻映射与结果 Toast 收口在 AddToAlarmFlow
    val addToAlarm = rememberAddToAlarm()

    // 用户图片库与当前背景：持久化快照由 MainActivity 在 IO 线程预读后传入，
    // 之后改动即时落盘（DayImageStore）。key 用 initialData：数据管理页导入备份后
    // 宿主会重新预读快照，实例一变即按新图库重建这几项状态（否则背景图要等重启才换）
    var images by remember(initialData) { mutableStateOf(initialData.images) }
    var selectedImage by remember(initialData) { mutableStateOf(initialData.selectedImage) }
    // 随机轮播：开启时背景取「当日命中」，命中即落盘锁定（DayImageStore）——当天内导入
    // 新图不重抽（背景不随图库变动切换），命中图被删才重抽，跨零点（today 变化）重抽；
    // 关闭或图库为空回退手动选中。查看其他日期时不落盘：按该日种子现抽当"那天的图"预览，
    // 不改动今天已锁定的命中
    var randomEnabled by remember(initialData) { mutableStateOf(initialData.randomEnabled) }
    // 壁纸视差开关：01 态背景图随重力倾斜微移（效果本体在 ui.motion 的 TiltParallax，
    // 状态接线见下方 tilt）；口径同随机轮播——首帧取预读快照，改动即时落盘
    var tiltEnabled by remember(initialData) { mutableStateOf(initialData.tiltEnabled) }
    var randomPick by remember(initialData) { mutableStateOf(initialData.randomPick) }
    // 命中在组合期同步算出（首帧即正确）：今天沿用已锁定命中，没有才按今天种子现抽；
    // 其他日期一律按该日种子现抽（种子保证同天同图库下重组结果稳定）。落盘只针对今天
    val dayPickName = pickRandomDayImage(
        images = images,
        randomEnabled = randomEnabled,
        epochDay = selectedDate.epochDay,
        // 已锁定命中只对今天有效：查看其他日期时按该日种子现抽，不复用今天的命中
        picked = if (selectedDate == today) randomPick else null,
    )
    val dayPick = dayPickName?.let { selectedDate.epochDay to it }
    LaunchedEffect(dayPick) {
        if (dayPick != null && selectedDate == today && randomPick != dayPick) {
            randomPick = dayPick
            DayImageStore.saveRandomPick(context, dayPick.first, dayPick.second)
        }
    }
    val backgroundImage = if (randomEnabled && images.isNotEmpty()) {
        dayPick?.second
    } else {
        selectedImage
    }
    // 浮层两段式：mounted 决定是否在组合里，visible 管进出场——出场播完才移出组合
    var sheetMounted by remember { mutableStateOf(false) }
    var sheetVisible by remember { mutableStateOf(false) }
    // 课程详情浮层：被点课程 id + 被点课次的调课 id（点上课提醒卡/时间轴上课卡进入，
    // 从调课卡进入时详情的位置胶囊要显示目标时间）；空 = 未打开。条目从当前课表反查，
    // 课程被删/切课表后反查落空 → 请求清空 → 浮层自动关闭
    //（两段式约定同课表页，宿主块见底部挂载处）
    var detailTargetId by rememberSaveable { mutableStateOf("") }
    var detailAdjustmentId by rememberSaveable { mutableStateOf("") }
    // 参考周 = 被点卡片所在日期所属教学周（schedule.weekOf(viewDate)），
    // 供详情交替课程判定是否本周在课（0 = 未记录，按全组非本周处理）
    var detailWeek by rememberSaveable { mutableIntStateOf(0) }
    var detailMounted by remember { mutableStateOf<CourseEntry?>(null) }
    // 待办详情浮层：被点待办 id + 所点条目的分期日期（ISO 文本，空 = 非逐期卡）——
    // 点待办提醒卡行/时间轴待办卡进入；条目从原始待办列表反查（id 不随分期展开变化），
    // 待办被删后反查落空 → 请求清空 → 浮层自动关闭（两段式约定同待办页，宿主块同下）
    var todoDetailTargetId by rememberSaveable { mutableStateOf("") }
    var todoDetailTargetDate by rememberSaveable { mutableStateOf("") }
    var todoDetailMounted by remember { mutableStateOf<Todo?>(null) }
    // 编辑待办浮层：详情顶栏「编辑」进入（快照表单同待办页，叠在详情之上）；空 = 未打开
    var todoEditTargetId by rememberSaveable { mutableStateOf("") }
    var todoEditMounted by remember { mutableStateOf<Todo?>(null) }
    // 任一浮层（图片/课程详情/待办详情/待办编辑）在场：根级转场手势、
    // 嵌套滚动接管与内容列表滚动一并闭闸——根级 pointerInput 走 Initial pass，先于浮层
    // 子树拿到事件，不闭闸会把浮层顶栏的下拉关闭抢去驱动 02↔04 转场（浮层自身手势被吞，
    // 表现为列表跟手）。AI 对话浮层已上提到宿主根级，不在此列
    val overlayMounted = sheetMounted || detailMounted != null ||
        todoDetailMounted != null || todoEditMounted != null
    LaunchedEffect(overlayMounted) {
        onOverlayOverNavBarChange(overlayMounted)
    }

    // 持久化记录：进入时按「记录日期 == 今天」恢复 02/04，否则 01（快照同经 IO 预读）。
    val initialRecord = remember { initialData.record }
    val initialStage = remember(initialRecord, today) { initialRecord.restoredStage(today) }
    var openedDay by remember { mutableStateOf(initialRecord.openedDay) }
    var persistedStage by remember {
        mutableStateOf(
            if (initialRecord.openedDay == today) initialRecord.stage else DayStage.Calendar,
        )
    }
    // 提交回调要始终读最新 today/openedDay：用 State 持有 lambda，转场状态只捕获 State。
    val commitState = rememberUpdatedState<(DayStage) -> Unit>(
        newValue = { target ->
            if (target != DayStage.Calendar &&
                (openedDay != today || persistedStage != target)
            ) {
                DayStateStore.save(context, today, target)
                openedDay = today
                persistedStage = target
            }
        },
    )
    val transition = remember {
        DayTransitionState(initialStage, scope) { target -> commitState.value(target) }
    }
    // 台历图 → 底部导航栏的明暗联动：当前图明暗随换图重判；全屏覆盖率逐帧镜像
    // （1 - open，拖拽退出 01 时导航栏颜色跟手渐变回全局配色）
    val dayImageDark = rememberDayImageDark(backgroundImage)
    LaunchedEffect(navImageState, transition) {
        val target = navImageState ?: return@LaunchedEffect
        snapshotFlow { (1f - transition.open).coerceIn(0f, 1f) }
            .collect { target.imageCoverage = it }
    }
    LaunchedEffect(navImageState, dayImageDark) {
        navImageState?.imageDark = dayImageDark
    }
    // 回到 01 台历页即作废未消费的跳日指令：内容 item 可能随竖向滚动离场后重建（remember
    // 状态随之丢失），残留指令会在重组后重放一次旧转场。02/04 态内容常驻可见、指令有效
    LaunchedEffect(transition.stage) {
        if (transition.stage == DayStage.Calendar) jumpTargetDate = null
    }
    // 整页 transform 状态（tab 转场 / 设置页覆盖层视差）：tilt 门控与冻结层共用。
    // 声明在 tiltActive 之前：页面被整页 transform 移动期间要暂停重力视差，
    // 否则 shiftX/shiftY 逐帧变化会让冻结键失配、转场期回退实时 Haze
    val overlayTransform = LocalPageOverlayTransform.current
    // 壁纸视差（01 态专属）：仅「本页活跃 + 图片浮层未开 + 停在 01 + 没有整页 transform」
    // 才注册重力传感器（TiltParallaxEffects 内部再叠加生命周期 RESUMED 门控，切后台必
    // 注销），转场离开 01 即注销定格，02/04 态不空转。位移效果不靠注销收敛——靠图片层的
    // gate（1 - open）随转场进度收敛到 0，落位像素精确回到几何落位（见 DayBackgroundImage
    // 接线处）。这里只建派生 State、不读值；active 的读取收在 TiltParallaxEffects 内，
    // sheetMounted/stage 由 derivedStateOf 自身订阅快照，不冻结在首次组合
    val tiltActive: State<Boolean> = remember(active, tabTransition, overlayTransform) {
        derivedStateOf {
            isDayTiltActive(
                active = active.value,
                sheetMounted = sheetMounted,
                stage = transition.stage,
                pageTransforming = tabTransition?.isTransitioning == true ||
                    overlayTransform?.isTransforming == true,
            )
        }
    }
    // active 管暂停（浮层/切 tab/离开 01 → 画面定格原地），enabled 管用户开关
    // （关闭 → 画面平滑滑回中心），两种失效走向不同，见 TiltParallaxEffects。
    // 状态常驻创建、传感器/帧循环的 active 读取收在 Unit 型副作用宿主内
    //（返回值型 composable 无 restart scope，不能在宿主里读 State 再返回）
    val tilt = rememberTiltParallaxState()
    TiltParallaxEffects(state = tilt, active = tiltActive, enabled = tiltEnabled)
    // 04 内容卡（DayCalendar）的折叠进度：与 open/collapse 同一驱动口径（跟手同步直写
    // + 松手吸附），由下方根级转场手势在 04 统一驱动——上滑先折叠日历、下滑先展开折叠
    // 再过渡 02（见手势块注释），02 阶段恒为展开态。
    val calendarFold = remember { DayCalendarFoldState(scope) }

    // 整页 transform 冻结层（tab 转场 / 设置页覆盖层视差）：01 顶部磨砂与 02 图片
    // 下段模糊带各自录制就位帧，转场期间整帧重放，避免 Haze 逐帧重采样。资源声明在
    // 根组合：showTopScrim/showBand 条件块进出组合不丢帧；停靠页的帧由
    // TabPagerState.reRecordParkedTabs 维持
    val topScrimFreezeLayer = rememberGraphicsLayer()
    val topScrimFreezeFrame = remember { FreezeFrame() }
    val bandFreezeLayer = rememberGraphicsLayer()
    val bandFreezeFrame = remember { FreezeFrame() }
    val hasPageFreezeSource = tabTransition != null || overlayTransform != null

    // 背景图 cross-dissolve/Coil 解码未完成时关闭冻结：否则会把淡入定格在半程。
    // 只在换图边界翻转（DayBackgroundImage 回报），不逐帧写状态
    var backgroundVisualSettled by remember { mutableStateOf(true) }

    // 页面级 transform：tab 转场或设置页视差，且页面内部与背景视觉都必须静止。
    // backgroundVisualSettled 在 lambda 内动态读 State（draw 期读、只失效绘制），
    // 不要先取到局部变量再捕获——那会冻结在创建时的值
    val pageTransforming: () -> Boolean = remember(
        tabTransition,
        overlayTransform,
        transition,
    ) {
        {
            (tabTransition?.isTransitioning == true ||
                overlayTransform?.isTransforming == true) &&
                transition.isAtRest &&
                backgroundVisualSettled
        }
    }

    // 图片模糊层的内容键：源 = 背景图 + 页面底色；内部视觉 = open/collapse/收角；
    // 视差 = tilt 位移；settled 记录录制时背景图是否已完成换图。停靠页停止录制后，
    // 若停靠前最后一帧录在拖拽中途或淡入途中，键不匹配会让转场回退实时绘制。
    // 只在绘制期求值
    val imageFreezeKey: () -> Any = remember(backgroundImage, darkTheme, transition, tilt) {
        {
            DayImageFreezeKey(
                backgroundImage = backgroundImage,
                darkTheme = darkTheme,
                stage = transition.stage,
                open = transition.open,
                collapse = transition.collapse,
                deviceCornerAlpha = transition.deviceCornerAlpha,
                tiltX = tilt.shiftX,
                tiltY = tilt.shiftY,
                settled = backgroundVisualSettled,
            )
        }
    }
    // 稳定键（转场期只比较这一层）：剔除 tilt 位移——转场排空传感器要收敛几帧，
    // 留在比较里会让冻结层在整个转场期回退实时绘制。settled 保留：排除换图淡入
    // 半程录下的帧（重录停靠页时可能撞上 cross-dissolve）
    val imageFreezeStableKey: () -> Any = remember(backgroundImage, darkTheme, transition) {
        {
            DayImageFreezeStableKey(
                backgroundImage = backgroundImage,
                darkTheme = darkTheme,
                stage = transition.stage,
                open = transition.open,
                collapse = transition.collapse,
                deviceCornerAlpha = transition.deviceCornerAlpha,
                settled = backgroundVisualSettled,
            )
        }
    }

    // 日历待办小点：活跃待办在日历网格窗口内覆盖的日期（显式日期 + 重复分期；无待办
    // 时间只有截止的按创建 → 截止整段，见 datesCoveredWithin）。网格窗口由 DayCalendar
    // 回报（锚点月翻页时变化，组合后首帧才到——首帧按无小点渲染，与仓库异步装载同拍）；
    // 待办回流实时刷新。
    val todosState = todoRepository?.todos?.collectAsState()
    // 仓库原始值：展示用的派生列表在下方课表数据就绪后统一生成（见 todos）
    val rawTodos = todosState?.value ?: emptyList()
    // 待办分组列表（编辑待办浮层的选分组浮层用）：与待办同源（TodoRepository StateFlow）
    val groupsState = todoRepository?.groups?.collectAsState()
    val groups = groupsState?.value ?: emptyList()
    var calendarRange by remember { mutableStateOf<Pair<IsoDate, IsoDate>?>(null) }
    val todoMarkedDates = remember(rawTodos, calendarRange) {
        val range = calendarRange ?: return@remember emptySet<IsoDate>()
        rawTodos.datesCoveredWithin(range.first, range.second)
    }

    // 标签配色表（标签名 → 颜色）：待办提醒卡的标签胶囊取色，与待办页同源——用户标签
    // 取 TagEntry.colorArgb（null = 跟随主题 Primary）；课程标签取与主题相反的课程卡配色
    // （见下方 courseTagColorMap）。两表合并后供提醒卡与详情浮层共用
    val userTagEntries by remember(tagRepository) {
        tagRepository?.tags ?: MutableStateFlow(emptyList())
    }.collectAsState()
    val primaryColor = MaterialTheme.colorScheme.primary
    val userTagColorMap = remember(userTagEntries, primaryColor) {
        userTagEntries.associate { it.name to (it.colorArgb?.let(::Color) ?: primaryColor) }
    }
    // 待办提醒卡的勾选完成落库：回显与停一拍由 DayTodoAlert 负责，这里只做路由——
    // 重复待办按分期结算（setOccurrenceCompleted），普通待办整条结算；失败 Toast 提示
    val todoSaveFailedMessage = stringResource(R.string.todo_error_save_failed)
    val completeAlertTodo: (Todo) -> Unit = { todo ->
        val repository = todoRepository
        if (repository != null) {
            scope.launch {
                val date = todo.dates.firstOrNull()
                val result = if (todo.repeat.type != RepeatType.None && date != null) {
                    repository.setOccurrenceCompleted(todo.id, date, true)
                } else {
                    repository.setCompleted(todo.id, true)
                }
                if (result is TodoOpResult.Err) {
                    AppToasts.show(context, todoSaveFailedMessage)
                }
            }
        }
    }
    // 时间轴待办卡的勾选落库：与 completeAlertTodo 同一结算口径，但支持双向（勾/取消勾）；
    // 卡片自带完成态回显（划线置灰），无需停一拍编排
    val toggleTaskTodo: (Todo, Boolean) -> Unit = { todo, checked ->
        val repository = todoRepository
        if (repository != null) {
            scope.launch {
                val date = todo.dates.firstOrNull()
                val result = if (todo.repeat.type != RepeatType.None && date != null) {
                    repository.setOccurrenceCompleted(todo.id, date, checked)
                } else {
                    repository.setCompleted(todo.id, checked)
                }
                if (result is TodoOpResult.Err) {
                    AppToasts.show(context, todoSaveFailedMessage)
                }
            }
        }
    }
    // 分组写回统一入口（编辑待办浮层的选分组浮层「新建」用）：整表连 renames 交仓库
    // setGroups 落盘，失败 Toast；日程页无分组过滤 UI，不需要待办页的选中组跟随逻辑
    val commitGroups: (List<TodoGroup>, Map<String, String>) -> Unit = { newGroups, renames ->
        val repository = todoRepository
        if (repository != null) {
            scope.launch {
                if (repository.setGroups(newGroups, renames) is TodoOpResult.Err) {
                    AppToasts.show(context, todoSaveFailedMessage)
                }
            }
        }
    }
    // 待办详情唤起统一入口（待办提醒卡行 + 时间轴待办卡 + 课程详情浮层的待办卡共用）：
    // 记 id 与分期日期——详情浮层按 id 反查原始待办，逐期上下文只由点击带入
    // （同待办页两态口径，宿主块见底部挂载处）
    val openTodoDetail: (Todo) -> Unit = { todo ->
        todoDetailTargetId = todo.id
        todoDetailTargetDate = todo.dates.firstOrNull()?.toString().orEmpty()
    }

    // 课表数据：日历下方内容按页日期现算上课提醒卡/时间轴课程卡（横滑容器预组合前后两天，
    // 故不在页面级提前算好某一天）。时刻对表：前台每 30s 一跳 + 回前台立即对表（进程冻结
    // 期间 delay 不走，与 LocalToday 同款兜底）。
    val scheduleState = scheduleRepository?.activeSchedule?.collectAsState()
    // 课程标签名集（匹配用）：课程中心同步的待办命中激活课表课程时直接并入标签列表——
    // 与待办页同一派生口径（见 withMatchedCourseTag）：待办提醒卡/时间轴卡的标签胶囊、
    // 课程详情浮层的按课程名关联、编辑浮层的标签初值都从这里拿到课程标签
    val courseTagNameSet = remember(scheduleState?.value) {
        scheduleState?.value?.courses?.map { it.name }?.toSet() ?: emptySet()
    }
    // 课程标签配色（课程名 → 课程卡配色）：取与主题相反的课程卡配色——浅色主题用深色卡
    // 配色（浅色板偏亮作标签文字对比不足），深色主题用浅色卡配色（深卡配色在深底上过闷）
    val courseTagColorMap = remember(scheduleState?.value, darkTheme) {
        scheduleState?.value?.courseTagColors(darkTheme) ?: emptyMap()
    }
    // 合并配色表：课程标签优先（同名用户标签与课程标签撞名时以课程卡配色为准）
    val tagColorMap = remember(userTagColorMap, courseTagColorMap) {
        userTagColorMap + courseTagColorMap
    }
    // 展示用待办：同步待办匹配到激活课表课程时补上对应课程标签（幂等，未匹配原样；
    // 勾选/编辑落库只按 id 定位，不受派生影响）
    val todos = remember(rawTodos, courseTagNameSet) {
        rawTodos.map { it.withMatchedCourseTag(courseTagNameSet) }
    }
    // 对表结果以 State 透传到内容区：只有今天的提醒卡槽、时间轴主体与今天的待办行读取，
    // 30s 一跳不重组横滑三页的整页内容（读取点见 DayDateContent 的叶子参数）
    val nowMinute = remember { mutableIntStateOf(nowMinuteOfDay()) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) nowMinute.intValue = nowMinuteOfDay()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            nowMinute.intValue = nowMinuteOfDay()
            delay(CourseAlertResyncMillis)
        }
    }

    // 跨天/回前台对表：LocalToday 已含 onResume 与前台每分钟对表；日期变化立即回 01。
    LaunchedEffect(today) {
        if (openedDay != today) {
            compactOverscroll.reset()
            transition.resetForNewDay()
            calendarFold.reset()
            persistedStage = DayStage.Calendar
        }
    }
    // 离开 02 或切到别的停留态时，整组过滚动必须归零，避免残余位移带进 01/04。
    LaunchedEffect(transition.stage) {
        if (transition.stage != DayStage.Compact) compactOverscroll.reset()
    }
    // 切到其它 tab 时手势会中断，过滚动也要立即归零，回页时不带残余位移。
    // active 的读取收在宿主内：切 tab 只失效本宿主，页面主体不参与
    DayDeactivateEffect(active = active, compactOverscroll = compactOverscroll)

    // 状态栏图标：01 图片上强制浅色；02/04 随主题（浅色主题深图标），浮层恢复主题。
    // 派生与 effect 一并下沉到宿主：onCalendarVisual 必须被组合读取（DisposableEffect
    // key）才能订阅 derivedStateOf，读取与 active 一起收在小作用域
    DayStatusBarIconsEffect(
        active = active,
        activity = activity,
        view = view,
        transition = transition,
        sheetMounted = sheetMounted,
        darkTheme = darkTheme,
    )

    // 日期组淡出后图片 icon 仍会参与命中测试：用 derivedStateOf 在跨过淡出终点时
    // 只重组一次，把不可见的按钮一并禁用，避免 04 过滚动露出区域还能点开换图浮层。
    val dateIconVisible by remember {
        derivedStateOf { transition.collapse < DayDateFadeEnd }
    }

    val listState = rememberLazyListState()
    // 内容列表的显式过滚动实例：内容不足一屏时列表滚不动，向上拉动走橡皮筋过滚动把整块
    // 内容拉进顶栏下方，顶栏渐进模糊要把这份位移一并计入
    val listOverscrollEffect = remember(scope) {
        OffsetOverscrollEffect(
            animationScope = scope,
            animationSpec = OffsetOverscrollEffect.DefaultAnimationSpec,
            maxFraction = OffsetOverscrollEffect.DefaultMaxFraction,
        )
    }
    // 日程顶栏渐进模糊进度（0..1）：内容列表首项是顶栏高的 spacer，滚动量本身就是内容
    // 进入顶栏下方的有效位移；内容不足一屏时并入口径「滚动量 − 过滚动偏移」（向下过滚动
    // 为正会抵消）；内容进入顶栏底缘后渐显，静止在顶部 / 02 态不挂 Haze
    val dayTopBarBlurFadePx = with(density) { TopBarBlurFadeDistance.toPx() }
    val dayTopBarBlurProgress = remember(listState, listOverscrollEffect, dayTopBarBlurFadePx) {
        derivedStateOf {
            val overscrollPx = listOverscrollEffect.currentOffset.y
            if (listState.firstVisibleItemIndex == 0) {
                topBarBlurProgress(
                    listState.firstVisibleItemScrollOffset - overscrollPx,
                    dayTopBarBlurFadePx,
                )
            } else {
                1f
            }
        }
    }
    val dragDistancePx = with(density) { DayDragDistance.toPx() }
    val flingThresholdPx = with(density) { DayFlingVelocity.toPx() }
    // 02↔04 的跟手统一由根级 pointerInput 驱动（见下方）：02 恒由根级接管（内容区
    // 滚动只在 04 开启）、04 列表在顶部时也由根级接管——图片卡/内容卡上任意起手都
    // 用同一份原始 dy 推进 collapse，没有起手阈值。
    val bandTintBrush = remember {
        // 与 DayBandStyle 的 LinearEasing 渐入同曲线：01 底部 30% 黑 tint，只是拆到 Haze 外，
        // 让 02 起能把 tint 干净地降到 0（Haze style 在组合期固定，不能逐帧改 tint）。
        Brush.verticalGradient(
            colors = List(11) { index ->
                Color.Black.copy(alpha = index / 10f)
            },
        )
    }

    // active 是 State 实例：key 稳定，回调在事件期读实时值——切 tab 不再重建连接对象
    //（旧写法把 Boolean 值放进 key，是因为值会被闭包冻结；State 实例本身不会）。
    // 拒绝时机不变：从「下次重组后」提前到同一帧的下一段 delta，只会更早停
    val nestedScrollConnection = remember(
        transition,
        listState,
        dragDistancePx,
        flingThresholdPx,
        active,
        overlayMounted,
    ) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (!active.value || overlayMounted || transition.isAnimating) return Offset.Zero
                // 只跟手；fling 阶段由 onPreFling 统一收束，避免同一手势被写两次
                if (source != NestedScrollSource.UserInput) return Offset.Zero
                val deltaY = available.y
                val consumed = when {
                    deltaY < 0f && transition.open < 1f ->
                        transition.dragOpenBy(deltaY, dragDistancePx)
                    // 02→04 的上滑推进 collapse；04 的上滑只属于内容 Overscroll，
                    // 即使 collapse 还没回到 1 也不在 pre 阶段拉回去（会打断橡皮筋）。
                    deltaY < 0f &&
                        transition.collapse < 1f &&
                        transition.stage != DayStage.Schedule ->
                        transition.dragCollapseBy(deltaY, dragDistancePx)
                    // 04 下滑（列表回滚）：先展开日历折叠，归零后剩余才推进 04→02
                    // （与根级手势「先展开折叠，再过渡 02」同口径）。
                    deltaY > 0f &&
                        transition.open >= 1f &&
                        transition.collapse > 0f &&
                        !listState.canScrollBackward ->
                        if (calendarFold.progress > 0f) {
                            calendarFold.dragBy(deltaY)
                        } else {
                            transition.dragCollapseBy(deltaY, dragDistancePx)
                        }
                    else -> 0f
                }
                return Offset(0f, consumed)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (!active.value || overlayMounted) return Velocity.Zero
                // 吸附/重播中合入的速度一律吃掉，别让内容再起一场无意义 fling
                if (transition.isAnimating) return Velocity(0f, available.y)
                val canMove = when {
                    transition.open < 1f -> true
                    transition.collapse > 0f && transition.collapse < 1f -> true
                    // 端点上的甩动：02 上甩收台历；04 任何向下速度都交给 04→02，
                    // 不能让它落到内容 Overscroll 上造成反向橡皮筋。
                    transition.collapse <= 0f && available.y < -flingThresholdPx -> true
                    // 04 向下甩：仅在列表顶部时交给 04→02；列表已下滚时让列表自己 fling。
                    transition.collapse >= 1f &&
                        available.y > 0f &&
                        !listState.canScrollBackward -> true
                    else -> false
                }
                if (!canMove) return Velocity.Zero
                // 04 下滑甩：先展开日历折叠（同拖拽口径「先展开折叠，再过渡 02」）——
                // 折叠收束本场速度、不启动 04→02 吸附；已展开时按原逻辑交回转场。
                if (transition.collapse >= 1f && calendarFold.progress > 0f) {
                    calendarFold.settle(available.y)
                    return Velocity(0f, available.y)
                }
                transition.settle(available.y, flingThresholdPx)
                return Velocity(0f, available.y)
            }
        }
    }

    // 日期文案（日期组与顶栏共用同一份选中日期）
    val (year, month, dayOfMonth) = remember(selectedDate) { selectedDate.yearMonthDay() }
    // 节日/节气当天用同名两字文案替换大日期数字；名称用字已包含在字体子集中。
    val dayMark = remember(selectedDate) { ChineseDayMarks.markOf(selectedDate) }
    val yearMonth = stringResource(R.string.date_year_month_format, year, month)
    val weekday = stringArrayResource(R.array.weekdays)[selectedDate.isoDayOfWeek() - 1]
    val monthDay = stringResource(R.string.month_day_format, month, dayOfMonth)
    val topBarTitle = stringResource(R.string.date_title_format, monthDay, weekday)
    // 01 顶部提示随查看日期分档：今天开新一天（开锁）；已过去回顾这一天（图标不变）；
    // 还没到先看看这一天（图标换闭锁——未来还锁着，过去随时可翻）
    val swipeHintText = stringResource(
        when {
            selectedDate.epochDay < today.epochDay -> R.string.day_swipe_hint_past
            selectedDate.epochDay > today.epochDay -> R.string.day_swipe_hint_future
            else -> R.string.day_swipe_hint
        },
    )
    val swipeHintIcon =
        if (selectedDate.epochDay > today.epochDay) FreshIcons.LockClosed else FreshIcons.LockOpen
    val cardBackLabel = stringResource(R.string.cd_day_card_back)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .nestedScroll(nestedScrollConnection)
            // 根级转场手势：Initial pass 先于内容卡/图片卡拿到事件，按方向决定是否消费。
            // 02 上滑、04 下滑时直接消费并推进 collapse（没有起手阈值；04 方向锁定后
            // 上下都跟手）；04 起手按主方向仲裁，横向占优让位给内容手势（卡片侧滑等），
            // 上滑占优不驱动 collapse、留给内容区 OverScroll 橡皮筋。02↔04 吸附动画期间
            // 竖向起手可直接接管（停住动画、从当前进度继续跟手）。抬手速度仍在这里
            // 统一交给 settle（04 仍在 1 时跳过，避免打断橡皮筋）。
            .pointerInput(
                // active 传 State 实例：切 tab 不重启协程，活跃判定移入手势起手/逐事件
                active,
                overlayMounted,
                flingThresholdPx,
                dragDistancePx,
                compactOverscroll,
            ) {
                val tracker = VelocityTracker()

                // 02 端点的整组过滚动：向下全收；向上只收到当前拉出量归零，
                // 剩余位移由调用方交给 collapse。返回本次被过滚动消费的 dy。
                fun applyCompactOverscroll(
                    deltaY: Float,
                    change: PointerInputChange,
                ): Float {
                    val current = compactOverscroll.currentOffset.y
                    val overscrollDelta = when {
                        deltaY > 0f -> deltaY
                        current > 0f -> maxOf(deltaY, -current)
                        else -> 0f
                    }
                    if (overscrollDelta == 0f) return 0f
                    val consumed = compactOverscroll.applyToScroll(
                        delta = Offset(0f, overscrollDelta),
                        source = NestedScrollSource.UserInput,
                    ) { Offset.Zero }.y
                    if (consumed != 0f) change.consume()
                    return consumed
                }

                awaitEachGesture {
                    val down = awaitFirstDown(
                        requireUnconsumed = false,
                        pass = PointerEventPass.Initial,
                    )
                    // 起手读实时活跃态：失活、浮层在场或 tab 转场中整场放过，不消费任何事件
                    //（TabPager 转场期在 Initial 阶段整层消费触摸；本手势走 Initial 且
                    // requireUnconsumed=false，需自己再挡一道 tab 转场）
                    if (!active.value || overlayMounted ||
                        tabTransition?.isTransitioning == true
                    ) {
                        return@awaitEachGesture
                    }
                    // 吸附/重播期间不接新手势，避免整组过滚动在转场动画上再叠位移。
                    // 例外：02↔04 吸附允许新手势接管（canTakeOverSnap），其余动画整段屏蔽。
                    if (transition.isAnimating && !transition.canTakeOverSnap) {
                        return@awaitEachGesture
                    }
                    // 本次起手是否用于接管在途的 02↔04 吸附（01↔02 吸附/重播不会走到这里）。
                    val snapTakeOver = transition.canTakeOverSnap
                    val snapTakeOverConfirmPx =
                        viewConfiguration.touchSlop * SnapTakeOverConfirmSlopFactor
                    // 02→04 与 04→02 都由根级统一驱动跟手；04 起手先做横/竖轴仲裁：
                    // 横向占优整段让位，竖向（上滑）占优不写 collapse，留给内容区 Overscroll。
                    // 04 只要列表在顶部就由根级接管，避免未到达列表滚动阈值前
                    // 出现“只吸不跟手”；列表已下滚时让给列表。接管吸附时无视列表状态——
                    // 动画期间内容滚动本就是关闭的。
                    val drivesCollapse = snapTakeOver || shouldDriveCollapse(
                        stage = transition.stage,
                        canScrollBackward = listState.canScrollBackward,
                    )
                    tracker.resetTracking()
                    tracker.addPosition(down.uptimeMillis, down.position)
                    val pointerId = down.id
                    var lastX = down.position.x
                    var lastY = down.position.y
                    // 接管吸附也走 04 同一套轴仲裁与双向跟手，只是竖向定轴后先停住动画。
                    val scheduleGesture =
                        transition.stage == DayStage.Schedule || snapTakeOver
                    // 04 起手轴仲裁：复用横滑手势同一把方向锁（占比阈值 + 单次定轴），
                    // 竖向占优才由根级驱动 04→02；横向占优立即让位给卡片的横滑/其它
                    // 横向手势，不消费事件、也不写 collapse。未定轴前一律不消费，点击不受影响。
                    val scheduleAxisLock = DragDirectionLock(viewConfiguration.touchSlop)
                    // 0 = 未定，1 = 下滑（驱动 collapse），-1 = 上滑（只做 Overscroll）
                    var scheduleDirection = 0
                    var directionAccum = 0f
                    var horizontalAccum = 0f
                    // 横向定轴后整段让位：结束时不再走 settle，吸附动画自行跑完。
                    var gaveWayToHorizontal = false
                    // 定轴/接管后从累计位移开始跟手：下滑方向补上定向前位移，
                    // 上滑方向不碰 collapse（0 不给调用方消费）。
                    fun startVerticalDrag(): Float =
                        if (scheduleDirection > 0) {
                            transition.dragCollapseBy(directionAccum, dragDistancePx)
                        } else {
                            0f
                        }
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                        // 中途切走 tab 或 tab 转场开始：本场手势作废（等价旧实现里键变化
                        // 导致协程重启取消），直接结束、不走 settle——否则会在屏外继续吸附
                        if (!active.value || tabTransition?.isTransitioning == true) {
                            return@awaitEachGesture
                        }
                        tracker.addPosition(change.uptimeMillis, change.position)
                        val dx = change.position.x - lastX
                        lastX = change.position.x
                        val dy = change.position.y - lastY
                        lastY = change.position.y
                        if (drivesCollapse) {
                            if (scheduleGesture) {
                                when (scheduleDirection) {
                                    0 -> {
                                        directionAccum += dy
                                        horizontalAccum += dx
                                        when (scheduleAxisLock.onMove(dx, dy)) {
                                            // 横向手势：让位，整段不再驱动 collapse。
                                            DragDirection.Horizontal -> {
                                                gaveWayToHorizontal = true
                                                break
                                            }
                                            DragDirection.Vertical -> {
                                                // 接管在途吸附要求明确的竖向意图：只看
                                                // 方向锁定轴还不够（横滑起手常带竖向弧线），
                                                // 必须再走出一段竖向位移且仍压过横向。
                                                val takeOverConfirmed = snapTakeOver &&
                                                    confirmsSnapTakeOver(
                                                        directionAccum,
                                                        horizontalAccum,
                                                        snapTakeOverConfirmPx,
                                                    )
                                                when {
                                                    // 还在观察（吸附中或已结束）：不消费、
                                                    // 不碰 collapse，动画/阈值都不被打断。
                                                    snapTakeOver && !takeOverConfirmed -> Unit
                                                    snapTakeOver && transition.canTakeOverSnap -> {
                                                        // 接管在途吸附：动画停在当前进度，
                                                        // 上下两个方向都直接跟手。
                                                        transition.takeOverSnap()
                                                        scheduleDirection = 1
                                                        val consumed = startVerticalDrag()
                                                        if (consumed != 0f) change.consume()
                                                    }
                                                    // 确认竖向时吸附已自己结束：按普通竖向手势继续。
                                                    snapTakeOver -> {
                                                        scheduleDirection =
                                                            if (
                                                                transition.stage == DayStage.Schedule &&
                                                                directionAccum < 0f
                                                            ) {
                                                                -1
                                                            } else {
                                                                1
                                                            }
                                                        val consumed = startVerticalDrag()
                                                        if (consumed != 0f) change.consume()
                                                    }
                                                    transition.stage == DayStage.Schedule &&
                                                        directionAccum < 0f -> {
                                                        // 上滑锁定：完全不碰 collapse，放给 Overscroll。
                                                        scheduleDirection = -1
                                                    }
                                                    else -> {
                                                        scheduleDirection = 1
                                                        val consumed = startVerticalDrag()
                                                        if (consumed != 0f) change.consume()
                                                    }
                                                }
                                            }
                                            DragDirection.Undecided -> Unit
                                        }
                                    }
                                    1 -> {
                                        // 下滑锁定（或接管吸附）后仍双向跟手：上滑把 collapse
                                        // 拉回 04，松手时才按最终进度判是否回 02——拖出去再
                                        // 拉回来（未越过阈值）不会提前触发 02。
                                        // 04 下滑先跟手展开日历折叠，归零后剩余位移才走原有
                                        // 链路（04→02、02 端点整组过滚动）——「先展开折叠，
                                        // 再过渡 02」在单次手势内完成。
                                        val unfoldConsumed =
                                            if (dy > 0f && calendarFold.progress > 0f) {
                                                calendarFold.dragBy(dy)
                                            } else {
                                                0f
                                            }
                                        if (unfoldConsumed != 0f) change.consume()
                                        val dyAfterUnfold = dy - unfoldConsumed
                                        if (transition.collapse <= 0f && dyAfterUnfold > 0f) {
                                            // 04→02 已经拖到 02：继续下滑交给整组过滚动，
                                            // 不再让内容列表自己的 overscroll 接走——
                                            // 切回 Compact 时那条效果会被移除，回位会硬切。
                                            applyCompactOverscroll(dyAfterUnfold, change)
                                        } else if (dyAfterUnfold != 0f) {
                                            // 上滑先收回 02 的整组过滚动，剩余位移再拉回 collapse。
                                            val overscrollConsumed =
                                                if (dyAfterUnfold < 0f && transition.collapse <= 0f) {
                                                    applyCompactOverscroll(dyAfterUnfold, change)
                                                } else {
                                                    0f
                                                }
                                            val remaining = dyAfterUnfold - overscrollConsumed
                                            if (remaining != 0f) {
                                                val consumed = transition.dragCollapseBy(
                                                    remaining,
                                                    dragDistancePx,
                                                )
                                                if (consumed != 0f) change.consume()
                                            }
                                        }
                                    }
                                    -1 -> {
                                        // 上滑锁定：先跟手折叠日历（04 上滑即开始折叠）；
                                        // 折叠到头后不再消费，剩余位移放给内容 Overscroll
                                        // 橡皮筋——与此前「上滑不写 collapse」的让位行为
                                        // 在折叠到头后完全一致。
                                        if (dy < 0f && calendarFold.progress < 1f) {
                                            if (calendarFold.dragBy(dy) != 0f) change.consume()
                                        }
                                    }
                                }
                            } else if (dy != 0f) {
                                if (transition.collapse <= 0f) {
                                    // 02 端点：向下喂给 OffsetOverscrollEffect 做整组
                                    // 过滚动；向上先收到拉出量归零，剩余才推进 02→04。
                                    val consumedByOverscroll = applyCompactOverscroll(dy, change)
                                    val remaining = dy - consumedByOverscroll
                                    if (remaining != 0f) {
                                        val consumed = transition.dragCollapseBy(
                                            remaining,
                                            dragDistancePx,
                                        )
                                        if (consumed != 0f) change.consume()
                                    }
                                } else {
                                    val consumed = transition.dragCollapseBy(dy, dragDistancePx)
                                    if (consumed != 0f) change.consume()
                                }
                            }
                        }
                        if (!change.pressed) break
                    }
                    // 04 上滑起手只做过滚动：collapse 仍在 1 时不 settle，避免任何吸附
                    // 动画打断橡皮筋回弹；下滑过（collapse < 1）则松手按最终进度/速度
                    // 判回 02 还是回弹 04。04 列表已下滚时手势归列表收束，根级同样不 settle。
                    // 没有驱动转场的手势（横向让位 / 吸附起手但没真正接管）整段只算观察：
                    // 不 settle，否则横滑残留的竖向抖动会再触发一次阈值吸附。
                    val passiveGesture = gaveWayToHorizontal ||
                        (snapTakeOver && scheduleDirection == 0)
                    val shouldSettle = !passiveGesture && when (transition.stage) {
                        DayStage.Schedule ->
                            drivesCollapse && transition.collapse < 1f
                        else -> true
                    }
                    // 还拉着整组过滚动时只做回位动画，不启动 02→04 吸附。
                    // 04→02 已经拖过 02 的情况也在这里：先无动画地提交 02，
                    // 再由 OffsetOverscrollEffect 的默认临界阻尼弹簧把内容送回原位；
                    // 效果挂在页面根上，不会因切回 Compact 被移除而硬切。
                    // 折叠停在半程（拖了但没到端点、或松手速度不足以判向）：只吸附折叠
                    // 本身——collapse 仍为 1，不启动 02↔04 吸附。折叠已到端点的手势走
                    // 原有收束：fold=1 时 collapse<1f 不成立、无吸附；fold=0 且拖过
                    // collapse 的按最终进度判回 02/回弹 04。
                    val foldMid = calendarFold.progress > 0f && calendarFold.progress < 1f
                    val compactPulled = !passiveGesture &&
                        transition.collapse <= 0f &&
                        compactOverscroll.currentOffset != Offset.Zero
                    if (foldMid && !passiveGesture && drivesCollapse) {
                        calendarFold.settle(tracker.calculateVelocity().y)
                    } else if (compactPulled) {
                        if (transition.stage == DayStage.Schedule) {
                            transition.settle(0f, flingThresholdPx)
                        }
                        val velocityY = tracker.calculateVelocity().y
                        scope.launch {
                            compactOverscroll.applyToFling(Velocity(0f, velocityY)) {
                                Velocity.Zero
                            }
                        }
                    } else if (shouldSettle) {
                        transition.settle(tracker.calculateVelocity().y, flingThresholdPx)
                    }
                }
            }
    ) {
        val statusBarDp = LocalStatusBarHeight.current.value
        val navBarDp = LocalNavigationBarHeight.current.value
        val metrics = remember(
            maxWidth.value,
            maxHeight.value,
            statusBarDp,
            navBarDp,
            deviceCornerRadius.value,
        ) {
            DayMetrics(
                screenWidth = maxWidth.value,
                screenHeight = maxHeight.value,
                statusBar = statusBarDp,
                navBar = navBarDp,
                deviceCornerRadius = deviceCornerRadius.value,
            )
        }

        // 同一组进度的画面几何：derivedStateOf 每帧只算一次，所有 layout/draw 读者
        // 拿同一实例。composition 只经 showBand 的布尔派生读它，不逐帧重组。
        // deviceCornerAlpha 统一传实际值：它只影响 imageRadius，其余读者不受影响
        val dayFrame = remember(metrics, transition) {
            derivedStateOf {
                DayGeometry.frame(
                    metrics = metrics,
                    open = transition.open,
                    collapse = transition.collapse,
                    deviceCornerAlpha = transition.deviceCornerAlpha,
                )
            }
        }

        val showContent by remember { derivedStateOf { transition.open > 0f } }
        val showTopScrim by remember { derivedStateOf { transition.open < 1f } }
        val showTopBar by remember { derivedStateOf { transition.collapse > 0f } }
        val showBand by remember(dayFrame) {
            derivedStateOf { dayFrame.value.bandHeight > 0f }
        }

        // 01 态预组合内容区 + 02 态预挂载顶栏：两个 idle 挂载 effect 收在宿主内
        //（active 读取不落在页面主体，细节见 DayPrewarmEffects KDoc）
        var contentMounted by remember { mutableStateOf(false) }
        var topBarMounted by remember { mutableStateOf(false) }
        DayPrewarmEffects(
            active = active,
            transition = transition,
            overlayMounted = overlayMounted,
            tabTransition = tabTransition,
            overlayTransform = overlayTransform,
            onContentReady = { contentMounted = true },
            onTopBarReady = { topBarMounted = true },
        )

        // 手势总闸：只建派生 State、不读值——读取收在门控宿主内，切 tab 不让内容区重组。
        // 01 的上滑仍由整屏 draggable 负责；02/04 的转场跟手由根级 pointerInput 统一驱动
        // （02 恒由根级接管、不依赖内容是否可滚，见 shouldDriveCollapse），不再额外挂
        // Schedule 的整屏层，避免同一次拖动被写两遍
        val gestureAllowed: State<Boolean> = remember(active, overlayMounted, transition) {
            derivedStateOf { active.value && !overlayMounted && !transition.isAnimating }
        }

        val fullScreenDragState = rememberDraggableState { delta ->
            transition.dragOpenBy(delta, dragDistancePx)
        }
        val compactCard = remember(metrics) {
            DayGeometry.frame(metrics, open = 1f, collapse = 0f).image
        }

        // 02 的整组过滚动：OffsetOverscrollEffect 的渲染节点从页面根内收到这层内容组
        // 包装上——平移时把图片卡、日期组、内容列表、顶栏作为整组图层拖出，而底部渐变
        // 遮罩（9）与 10.5 起的各浮层留在包装之外：遮罩与导航栏同为屏幕固定层，橡皮筋
        // 拉出时钉在屏幕底部不动；浮层本就不参与过滚动。包装容器仍是全屏，阻尼分母
        // 与手感不变。
        Box(
            Modifier
                .fillMaxSize()
                .overscroll(compactOverscroll),
        ) {
            // 0) 图片卡与页面底色作为同一个 Haze 源：图片卡下方的模糊带同时采到
            // 图片和卡片外底色，图片卡的边界（底边/两侧）会一起被晕开。01 全屏图
            // 完全盖住底色，不改变现有画面。
            Box(
                Modifier
                    .fillMaxSize()
                    .hazeSource(imageHazeState)
                    .background(MaterialTheme.colorScheme.background),
            ) {
                // 1) 图片卡：全屏图固定解码尺寸，父层随进度改变尺寸/位置/圆角，
                // 图片在卡内居中裁切。
                Layout(
                    content = {
                    DayBackgroundImage(
                        context = context,
                        backgroundImage = backgroundImage,
                        tilt = tilt,
                        // 01 静止态视差满量；拖拽/吸附向 02 收敛（open→1 位移归零），
                        // 02→01 重播时自然恢复。open 在 graphicsLayer 内绘制阶段读
                        tiltGate = { 1f - transition.open },
                        // 换图淡入边界回报：未完成时页面冻结关闭，避免定格半程淡入
                        onSettledChange = { backgroundVisualSettled = it },
                            modifier = Modifier
                                .requiredSize(metrics.screenWidth.dp, metrics.screenHeight.dp)
                                .graphicsLayer {
                                    val frame = dayFrame.value
                                    val scale = frame.imageScale(metrics)
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = frame.imageTranslationX(metrics) * pxPerDp
                                    translationY = frame.imageTranslationY(metrics) * pxPerDp
                                },
                        )
                    },
                    modifier = Modifier
                        .offset {
                            val frame = dayFrame.value
                            IntOffset(
                                (frame.image.left * pxPerDp).roundToInt(),
                                (frame.image.top * pxPerDp).roundToInt(),
                            )
                        }
                        .graphicsLayer {
                            val frame = dayFrame.value
                            // 02→04 后段渐隐：白卡被 Overscroll 拖上去时不再露出台历残影。
                            alpha = frame.imageAlpha
                            // 01 静止态是满幅直角：不裁剪，避免 RoundedRectangle(0) 在
                            // 屏幕边缘留下抗锯齿细线；滑动一开始（open > 0）立即套机身圆角。
                            val radius = frame.imageRadius
                            if (radius > 0f) {
                                clip = true
                                shape = RoundedRectangle(radius.dp)
                            } else {
                                clip = false
                            }
                        },
                ) { measurables, _ ->
                    val frame = dayFrame.value
                    val layoutWidth = (frame.image.width * pxPerDp).roundToInt().coerceAtLeast(1)
                    val layoutHeight = (frame.image.height * pxPerDp).roundToInt().coerceAtLeast(1)
                    val child = measurables[0].measure(
                        Constraints.fixed(
                            (metrics.screenWidth * pxPerDp).roundToInt().coerceAtLeast(1),
                            (metrics.screenHeight * pxPerDp).roundToInt().coerceAtLeast(1),
                        ),
                    )
                    layout(layoutWidth, layoutHeight) {
                        child.place(0, 0)
                    }
                }
            }

            // 2) 图片卡下段模糊带：底边延伸到图片卡底边以下 DayBandBleed、压到白卡顶边
            // 之下；白卡（不透明）叠在带上方盖住越界段——模糊始终遮住图片卡底部，
            // 02 静止态白卡两侧留白与 02↔04 白卡扫过图片卡时都不再有切线。
            if (showBand) {
                Layout(
                    content = {
                        Box(
                            Modifier
                                .fillMaxSize()
                                // 冻结层包在 tint 与 hazeBlur 之外：录制帧是「tint + 模糊」
                                // 的完整局部画面；外层 Layout 的 imageAlpha 保持实时（内部
                                // 静止时它本就不变，未静止时 isAtRest 已让冻结关闭）
                                .then(
                                    if (hasPageFreezeSource) {
                                        Modifier.transitionFreeze(
                                            layer = bandFreezeLayer,
                                            frame = bandFreezeFrame,
                                            key = imageFreezeKey,
                                            stableKey = imageFreezeStableKey,
                                            isTransforming = pageTransforming,
                                        )
                                    } else {
                                        Modifier
                                    },
                                )
                                .drawWithContent {
                                    drawContent()
                                    val frame = dayFrame.value
                                    val tint = frame.bandTintAlpha
                                    if (tint > 0f) {
                                        // 黑色压暗只作用在图片卡内部，并复用图片卡同一 RoundedRectangle
                                        // 轮廓裁剪：底部两角随 imageRadius 一起从机身圆角过渡到
                                        // DayCardShape，页面背景与卡间间隙不再被压暗。
                                        // 01 静止态（圆角 0）用矩形轮廓，与不裁剪的图片一致。
                                        val cardWidthPx =
                                            (frame.image.width * pxPerDp).coerceAtLeast(1f)
                                        val cardHeightPx =
                                            (frame.image.height * pxPerDp).coerceAtLeast(1f)
                                        val cardSize = Size(cardWidthPx, cardHeightPx)
                                        val outline = if (frame.imageRadius > 0f) {
                                            RoundedRectangle(frame.imageRadius.dp).createOutline(
                                                size = cardSize,
                                                layoutDirection = layoutDirection,
                                                density = this,
                                            )
                                        } else {
                                            RectangleShape.createOutline(
                                                size = cardSize,
                                                layoutDirection = layoutDirection,
                                                density = this,
                                            )
                                        }
                                        val cardClip = Path().apply { addOutline(outline) }
                                        // 图片卡在模糊带局部坐标系里的落位：band child 顶部 = bandTop
                                        cardClip.translate(
                                            Offset(
                                                x = frame.image.left * pxPerDp,
                                                y = (frame.image.top - frame.bandTop) * pxPerDp,
                                            ),
                                        )
                                        clipPath(cardClip) {
                                            drawRect(bandTintBrush, alpha = tint)
                                        }
                                    }
                                }
                                .hazeBlur(
                                    input = hazeSources(imageHazeState),
                                    style = DayBandStyle,
                                    performanceMode = HazePerformanceMode.Balanced,
                                ),
                        )
                    },
                    modifier = Modifier
                        .fillMaxSize()
                        // 模糊带与图片卡同一条淡出曲线，避免图片卡消失后只剩一条模糊。
                        .graphicsLayer {
                            alpha = dayFrame.value.imageAlpha
                        },
                ) { measurables, constraints ->
                    val frame = dayFrame.value
                    val bandTopPx = (frame.bandTop * pxPerDp).roundToInt()
                    val bandHeightPx = (frame.bandHeight * pxPerDp).roundToInt()
                    val child = measurables[0].measure(
                        Constraints.fixed(constraints.maxWidth, bandHeightPx.coerceAtLeast(1)),
                    )
                    layout(constraints.maxWidth, constraints.maxHeight) {
                        if (bandHeightPx > 0) child.place(0, bandTopPx)
                    }
                }
            }

            // 3) 01 顶部渐变磨砂：上移 + 淡出，02 起移出组合。
            if (showTopScrim) {
                Box(
                    Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(DayTopScrimHeight)
                        // 冻结层在最外层：录到的是含内部 alpha/translationY 的完整模糊
                        // 画面；转场期间内部状态静止（isAtRest），重放正确
                        .then(
                            if (hasPageFreezeSource) {
                                Modifier.transitionFreeze(
                                    layer = topScrimFreezeLayer,
                                    frame = topScrimFreezeFrame,
                                    key = imageFreezeKey,
                                    stableKey = imageFreezeStableKey,
                                    isTransforming = pageTransforming,
                                )
                            } else {
                                Modifier
                            },
                        )
                        .graphicsLayer {
                            val alpha = 1f - transition.open
                            this.alpha = alpha
                            translationY = -(1f - alpha) * DayTopScrimExitOffset.value * pxPerDp
                        }
                        .hazeBlur(
                            input = hazeSources(imageHazeState),
                            style = DayTopScrimStyle,
                            performanceMode = HazePerformanceMode.Balanced,
                        ),
                )
            }

            // 4) 「上滑…」提示：跟随顶部磨砂一起上移淡出；文案/图标随查看日期分档（见上）。
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .windowInsetsPadding(LocalStatusBarInsets.current)
                    .padding(top = DayHintTopPadding)
                    .graphicsLayer {
                        val alpha = 1f - transition.open
                        this.alpha = alpha
                        translationY = -(1f - alpha) * DayHintExitOffset.value * pxPerDp
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = swipeHintIcon,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = swipeHintText,
                    style = FreshTextTokens.secondaryTextLarge,
                    color = Color.White,
                )
            }

            // 5) 整屏手势层：01 上滑开台历 / 04 下滑收顶栏；透明、不画内容。
            // 门控读取收在 DayGestureGate 内：切 tab / 阶段翻转只失效该宿主
            DayGestureGate(gestureAllowed, transition.stage, DayStage.Calendar) { enabled ->
                if (enabled) {
                    Box(
                        Modifier
                            .fillMaxSize()
                            .draggable(
                                state = fullScreenDragState,
                                orientation = Orientation.Vertical,
                            ),
                    )
                }
            }

            // 6) 02 图片卡手势层：点击原路重播回 01（竖向跟手归根级 pointerInput 统一驱动）；
            // 固定在 02 卡片矩形。
            DayGestureGate(gestureAllowed, transition.stage, DayStage.Compact) { enabled ->
                if (enabled) {
                    Box(
                        Modifier
                            .offset(x = compactCard.left.dp, y = compactCard.top.dp)
                            .width(compactCard.width.dp)
                            .height(compactCard.height.dp)
                            .clickable(
                                enabled = enabled,
                                role = Role.Button,
                                onClickLabel = cardBackLabel,
                                onClick = {
                                    compactOverscroll.reset()
                                    transition.replayToCalendar()
                                },
                            )
                            .semantics { contentDescription = cardBackLabel },
                    )
                }
            }

            // 7) 日期组：01 左下 → 02 卡内左下 → 02→04 随卡下移；日期行尺寸不变。
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = DayDateEdgePadding)
                    .padding(bottom = navBarDp.dp + NavReserve + DayDateBottomGap)
                    .offset {
                        val frame = dayFrame.value
                        IntOffset(
                            (frame.dateTranslationX * pxPerDp).roundToInt(),
                            (frame.dateTranslationY * pxPerDp).roundToInt(),
                        )
                    }
                    .graphicsLayer {
                        // 日期组（大数字、日期行、图片 icon）整组淡出：04 被 Overscroll
                        // 拖出白卡时不再露出白色日期文字/图标。
                        alpha = dayFrame.value.dateAlpha
                    },
            ) {
                // 日期 / 日期文字 / 图片 icon 作为一组整体缩放：锚在组内左下角，
                // 02→04 跟随图片卡收窄，三个元素同步缩小并随卡片下移。
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val frame = dayFrame.value
                            transformOrigin = TransformOrigin(0f, 1f)
                            scaleX = frame.dateScale
                            scaleY = frame.dateScale
                        },
                ) {
                    // 换日时大数字交叉模糊：旧字模糊淡出、新字从模糊中聚焦（仅模糊，不上浮）。
                    // 数字（64sp）与节日/节气（52sp）字盒高度不同，槽位必须按数字字盒恒高：
                    // 否则过渡期容器取两条的较大高、收尾切回单条 Text 的瞬间骤缩，字块会
                    // 向下猛跳一下
                    BlurText(
                        text = dayMark to dayOfMonth.toString(),
                        modifier = Modifier.graphicsLayer {
                            // 设计稿实测 01/02 的“21”等大；组级缩放之外仍保留这个 token。
                            transformOrigin = TransformOrigin(0f, 1f)
                            scaleX = DayDateNumberScale
                            scaleY = DayDateNumberScale
                        },
                    ) { (mark, day), textModifier ->
                        Box(modifier = textModifier) {
                            // 透明占位把槽位高度钉在数字字盒上（不参与无障碍树）
                            Text(
                                text = "0",
                                style = FreshTextTokens.displayDate,
                                color = Color.Transparent,
                                modifier = Modifier.clearAndSetSemantics { },
                            )
                            Text(
                                text = mark ?: day,
                                // 文字贴底：节庆字盒较矮时仍与数字共用同一条底边（对日期行）
                                modifier = Modifier.align(Alignment.BottomStart),
                                // 中文节日/节气比日期数字略小，避免两字文案在视觉上过宽
                                style = if (mark != null) {
                                    FreshTextTokens.displayDateMark
                                } else {
                                    FreshTextTokens.displayDate
                                },
                                color = Color.White,
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // 换日时日期行交叉模糊：与大数字、顶栏标题同一节奏
                        BlurText(
                            text = stringResource(R.string.date_title_format, yearMonth, weekday),
                        ) { text, textModifier ->
                            Text(
                                text = text,
                                modifier = textModifier,
                                style = FreshTextTokens.calendarSubtitle,
                                color = Color.White,
                            )
                        }
                        Spacer(Modifier.weight(1f))
                        DayImagePickIcon(
                            active = active,
                            transition = transition,
                            visible = dateIconVisible,
                            onClick = {
                                compactOverscroll.reset()
                                sheetMounted = true
                                sheetVisible = true
                            },
                        )
                    }
                }
            }

            // 8) 日历卡（DayCalendar）是日程页的内容卡，也是滚动列表的首条实体；高度随月/周
            // 折叠形态自适应，位置仍由 frame.content.top 决定（白卡顶边几何不变）。
            // 04 滑到底时 Overscroll 会拖动这张卡本身；后续真实内容直接排在它后面。
            // 内容视口铺满全屏，白卡位置 = 视口 offset + 首条 spacer（恒为 04 顶栏高度）
            // 之和，恒等于 frame.content.top：02 时视口顶抬到白卡上方 spacer 处（不盖
            // 图片卡），04 时视口贴屏幕顶、spacer 垫在顶栏下方，卡与后续内容才能滚进
            // 顶栏下面。spacer 不可随进度归零，原因见 spacer 处注释。
            // 内容区在 01 态也保持组合（contentMounted 后常驻）：位置在屏幕下方不可见，
            // 首次 01→02 只剩几何变化，不再在手势第一帧组合整棵列表
            if (showContent || contentMounted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(contentHazeState)
                        // 01 态预挂载但整块沉在屏幕下方不可见：清空语义，否则 TalkBack /
                        // 语义自动化仍能聚焦并激活屏下控件（课程卡、待办行会直接唤起浮层）。
                        // 与 02 预挂载顶栏同一口径，只看 open>0，不随转场进度逐帧切换。
                        .then(
                            if (showContent) Modifier
                            else Modifier.clearAndSetSemantics { },
                        )
                        // 02 的内容视口顶垫进图片卡下半部（首条 spacer 恒高，见列表处注释），
                        // 列表 scrollable 节点即使手势关闭也构成命中，会把下层图片卡点击层
                        // 与换背景 icon 整片挡死；声明与下层兄弟共享命中后二者恢复可点。
                        .sharePointerInputWithSiblings(),
                ) {
                    ProvideOverscroll {
                        // 04 内容列表滚动门控收在宿主内：切 tab / 阶段翻转只失效该宿主
                        DayGestureGate(
                            gestureAllowed,
                            transition.stage,
                            DayStage.Schedule,
                        ) { scrollEnabled ->
                            RubberBandLazyColumn(
                                state = listState,
                                userScrollEnabled = scrollEnabled,
                                // 滚动余量与课表页同口径：滚动到底时时间轴末线停在导航栏胶囊上方，
                                // 底部渐变遮罩之下不露内容断茬。内距只在导航栏高度变化时换实例，
                                // 转场逐帧的 offset 重绘不连带把整列内容判成变化。
                                contentPadding = remember(navBarDp) {
                                    PaddingValues(bottom = navBarDp.dp + NavReserve)
                                },
                                overscrollEffect = listOverscrollEffect,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .offset {
                                        val frame = dayFrame.value
                                        // 视口顶 = 白卡顶 − 顶栏高度，与恒高的首条 spacer 相加
                                        // 恒等于 frame.content.top；collapse 越大视口越早覆盖
                                        // 顶栏区域，内容才有机会进入顶栏下面。
                                        val viewportTop =
                                            frame.content.top - metrics.contentTopSchedule()
                                        IntOffset(0, (viewportTop * pxPerDp).roundToInt())
                                    },
                            ) {
                                // 首条 spacer：恒为 04 顶栏高度（状态栏 + 标题行 + 间距），把白卡
                                // 顶边垫到 frame.content.top。高度绝不能随 collapse 归零——02 态
                                // 若 spacer 高 0，LazyList 会把这个 0 高的 firstVisibleItem 规范化
                                // 跳过（firstVisibleItemIndex 推进到日历、占位被永久丢弃），之后
                                // 02→04 落位时日历贴屏幕顶、内容整体上移一个顶栏高度。
                                item(key = "contentTopSpacer", contentType = DayListTypeSpacer) {
                                    Spacer(
                                        Modifier.height(metrics.contentTopSchedule().dp),
                                    )
                                }
                                // 第二条 = 日历卡：白卡占位已替换为 DayCalendar 组件（自带 surface
                                // 卡壳与 DayCardShape，高度随月/周折叠形态自适应）；折叠进度由根级
                                // 转场手势统一驱动（calendarFold），组件内不自挂手势。后续日程条目
                                // 继续 item { } 追加。
                                item(key = "dayCard", contentType = DayListTypeCalendar) {
                                    DayCalendar(
                                        selectedDate = selectedDate,
                                        markedDates = todoMarkedDates,
                                        // 02/04 态点选/回到今天走跳日指令（相邻日回放手势滑动、
                                        // 非相邻日整页滑入，与课表页跨多周跳转同款），日期在
                                        // 转场起步时提交；01 台历页照旧直接换日（内容不在
                                        // 视野内，无需动画）
                                        onDateClick = { date ->
                                            if (transition.stage != DayStage.Calendar && date != selectedDate) {
                                                jumpSession += 1
                                                jumpTargetDate = date
                                            } else {
                                                selectedDate = date
                                            }
                                        },
                                        onBackToToday = {
                                            if (transition.stage != DayStage.Calendar && today != selectedDate) {
                                                jumpSession += 1
                                                jumpTargetDate = today
                                            } else {
                                                selectedDate = today
                                            }
                                        },
                                        onGridRangeChange = { firstDate, lastDate ->
                                            calendarRange = firstDate to lastDate
                                        },
                                        foldState = calendarFold,
                                        today = today,
                                        modifier = Modifier.padding(horizontal = PageHorizontalSpacing),
                                    )
                                }
                                // 第三条 = 日历下方内容组（横滑切日）：上课提醒卡 + 待办提醒卡 +
                                // 时间轴合并为同一个 item，交给 DayContentSwipe 预组合昨天/选中日/
                                // 明天三页并跟手横滑（手感同课表页课表内容的 HorizontalPager）。
                                // 日历卡本身不在滑轨内，横滑只认日历下方的这块内容；竖向滚动与
                                // 日历折叠仍归根级手势/LazyColumn，互不干扰。三页各按自己的日期
                                // 现算提醒与时间轴，横滑途中相邻日实时滑入。
                                item(key = "dayContent", contentType = DayListTypeContent) {
                                    // 横滑切日门控同样收在宿主内（与列表滚动同源门控）
                                    DayGestureGate(
                                        gestureAllowed,
                                        transition.stage,
                                        DayStage.Schedule,
                                    ) { swipeEnabled ->
                                        DayContentSwipe(
                                            selectedDate = selectedDate,
                                            onDateChange = { selectedDate = it },
                                            enabled = swipeEnabled,
                                            // 日历点选跳日指令：相邻日回放手势滑动、非相邻日先退后进
                                            // 的整页滑入（旧日先淡出，淡出尾声新日再滑入，时序见
                                            // DayContentSwipe 的 DayJump* 常量）
                                            jumpTargetDate = jumpTargetDate,
                                            jumpSession = jumpSession,
                                            modifier = Modifier.fillMaxWidth(),
                                        ) { viewDate, revision ->
                                            DayDateContent(
                                                viewDate = viewDate,
                                                revision = revision,
                                                schedule = scheduleState?.value,
                                                todos = todos,
                                                today = today,
                                                nowMinute = nowMinute,
                                                tagColors = tagColorMap,
                                                showOverdueTodos = showOverdueTodos.value,
                                                onCompleteTodo = completeAlertTodo,
                                                onToggleTodo = toggleTaskTodo,
                                                onTodoClick = openTodoDetail,
                                                onCourseClick = { courseId, adjustmentId ->
                                                    detailTargetId = courseId
                                                    detailAdjustmentId = adjustmentId.orEmpty()
                                                    // 被点卡片属于当前页 viewDate 那一周：参考周按它换算
                                                    detailWeek = scheduleState?.value?.weekOf(viewDate) ?: 0
                                                },
                                            )
                                        }
                                    }
                                }
                                // 第六条 = 尾部留白（TrailingScrollSpace）：纯占位，扩大可滚动
                                // 范围，与课表页末行之后的留白同构。
                                item(key = "trailingScrollSpace", contentType = DayListTypeSpacer) {
                                    Spacer(Modifier.height(TrailingScrollSpace))
                                }
                            }
                        }
                    }
                }
            }
            // 10) 日程顶栏：内容卡顶部贴住它；Haze 采样白卡，标题样式复刻 ScheduleHeader。
            // 02 落定后已预挂载（topBarMounted）：04 态显示条件仍只看 collapse>0
            if (showTopBar || topBarMounted) {
                DayTopBar(
                    title = topBarTitle,
                    // AI 对话入口：唤起宿主根级的 AI 对话浮层（与长按选中导航胶囊共用）
                    onChatClick = onOpenAiChat,
                    height = statusBarDp.dp + DayTopBarRowHeight + DayTopBarGap,
                    contentAlpha = { dayFrame.value.topBarContentAlpha },
                    backgroundAlpha = { dayFrame.value.topBarBackgroundAlpha },
                    translationYDp = { dayFrame.value.topBarTranslationY },
                    blurProgress = dayTopBarBlurProgress,
                    hazeState = contentHazeState,
                    // 预挂载时 alpha=0 但 clickable 仍会吞点击、挡住 02 卡片的点按重播：
                    // 只在顶栏真正可见（collapse>0）时挂聊天入口的指针输入
                    interactive = showTopBar,
                    modifier = Modifier.align(Alignment.TopCenter),
                )
            }
        }

        // 9) 02 底部渐变遮罩：与 01↔02 转场同一进度源（open）跟手——01→02 从屏幕底外
        // 一比一升入落位，02→01 反向沉出（拖拽与吸附动画都自动跟随）；02/04 常驻盖住
        // 滚进导航栏区域的内容卡。画在内容组包装（过滚动层）之外、各浮层之下：整组
        // 橡皮筋平移时遮罩钉在屏幕底部不动，内容沉入固定的渐变里被盖住。
        if (showContent) {
            BottomFadeScrim(
                progress = { transition.open },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }

        // 10.5) 课程详情浮层：点上课提醒卡/时间轴上课卡唤起，与课表页（ScheduleScreen）
        // 同款接线。条目从当前课表反查（课程被删/切课表后反查落空 → 请求清空 → 浮层自动
        // 关闭）；从调课卡点进来时按 id 反查调课记录传给详情，位置胶囊显示目标时间。
        // 挂载/可见两段式：收场动画期间 detailMounted 保持内容稳定不闪空。
        // 画在顶栏之后、图片浮层之前——图片浮层保持最顶层（盖住整个页面，含浮层）。
        val activeSchedule = scheduleState?.value
        val detailAdjustment = activeSchedule?.adjustments
            ?.firstOrNull { it.id == detailAdjustmentId }
        val detailEntry = activeSchedule?.courses?.firstOrNull { it.id == detailTargetId }
        if (detailEntry != null) detailMounted = detailEntry
        detailMounted?.let { detail ->
            val schedule = activeSchedule ?: return@let
            // 该课程标签（=课程名）命中的全部待办：先做重复待办的分期展开（同待办列表页
            // 口径——分期副本的日期与"随重复"折算截止才是当期真实值），再按标签过滤（标签
            // 语义走 filterTodos 的"任一重合"）；排序由浮层内按截止日期降序、无截止按
            // 待办时间（见 CourseDetailSheet）。
            // 分期展开按选中日期算：从查看日的时间轴卡点进来，相关待办就是那天的口径
            val courseTodos = remember(todos, selectedDate, detail.name) {
                todos
                    .expandRepeatOccurrences(selectedDate)
                    .filterTodos(TodoFilter(tags = setOf(detail.name)))
            }
            // 新建课程待办浮层：详情浮层左上「新建」请求挂载。期望态 + 挂载态两段式
            //（同其它浮层），期望态同时驱动详情浮层 covered（上层在场时缩小后退）
            var courseTodoVisible by remember { mutableStateOf(false) }
            var courseTodoMounted by remember { mutableStateOf(false) }
            val keyboard = LocalSoftwareKeyboardController.current
            val noteSaveFailedMessage = stringResource(R.string.error_persist_failed)
            key(detail.id) {
                CourseDetailSheet(
                    visible = detailEntry != null,
                    entry = detail,
                    schedule = schedule,
                    referenceWeek = detailWeek,
                    todos = courseTodos,
                    // 调课卡进入：位置胶囊显示目标周/节次，信息卡补「原 周X 第a-b节」
                    adjustment = detailAdjustment,
                    // 新建课程待办浮层、待办详情浮层（待办卡点进，走下方 10.6 的宿主块）
                    // 盖上来时本层缩小后退；covered 用期望态，收上层时同帧反向恢复
                    covered = courseTodoVisible || todoDetailTargetId != "",
                    // 同时间轴待办卡：勾选结算走 toggleTaskTodo（分期/整条 + 失败 Toast）
                    onTodoCheckedChange = toggleTaskTodo,
                    // 待办卡整卡点击进待办详情：与时间轴待办卡同一唤起入口（记 id + 分期
                    // 日期，宿主块按 id 反查原始待办、按分期日期折算当期截止）
                    onTodoClick = openTodoDetail,
                    onNoteSave = { note ->
                        val cleaned = note.trim()
                        if (cleaned != detail.note) {
                            scope.launch {
                                val result = scheduleRepository?.upsertCourse(
                                    schedule.id,
                                    detail.copy(note = cleaned),
                                )
                                if (result is OpResult.Err) {
                                    AppToasts.show(context, noteSaveFailedMessage)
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
            // 新建课程待办浮层：画在详情浮层之后（组合顺序即绘制顺序）叠层，返回键
            // 后注册先响应（先于详情浮层的关闭拦截）。确认落库：Ok 关浮层回详情（新
            // 待办带课程名标签，回流后即出现在上方待办卡列表）；Err Toast 不关，可改后重试
            if (courseTodoMounted) {
                CourseTodoSheet(
                    visible = courseTodoVisible,
                    entry = detail,
                    schedule = schedule,
                    onConfirm = { todo ->
                        scope.launch {
                            when (val result = todoRepository?.addTodo(todo)) {
                                is TodoReadResult.Ok -> courseTodoVisible = false
                                is TodoReadResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                                null -> Unit
                            }
                        }
                    },
                    onDismiss = { courseTodoVisible = false },
                    onDismissed = { courseTodoMounted = false },
                )
            }
        }

        // 10.6) 待办详情浮层：点待办提醒卡行/时间轴待办卡/课程详情浮层的待办卡唤起，
        // 与待办页（TodoScreen）同款接线。条目从原始待办列表反查（id 不随分期展开变化），
        // 待办被删后反查落空 → 请求清空 → 浮层自动关闭；分期日期由点击带入，随重复的
        // 截止行据此折算。画在课程详情浮层之后（组合顺序即绘制顺序：从课程详情点待办卡
        // 进入时盖在其上，课程详情经 covered 同帧缩小后退）、图片浮层之前——图片浮层
        // 保持最顶层（盖住整个页面）。
        val todoDetailEntry = todos.firstOrNull { it.id == todoDetailTargetId }
        if (todoDetailEntry != null) todoDetailMounted = todoDetailEntry
        todoDetailMounted?.let { detail ->
            val repository = todoRepository ?: return@let
            // 回调（协程）里不是组合上下文，字符串在组合期解析（同待办页浮层约定）
            val stepDeletedMessage = stringResource(R.string.toast_todo_step_deleted)
            val todoArchivedMessage = stringResource(R.string.toast_todo_archived)
            val todoPinnedMessage = stringResource(R.string.toast_todo_pinned)
            val todoUnpinnedMessage = stringResource(R.string.toast_todo_unpinned)
            val attachmentDeletedMessage = stringResource(R.string.toast_todo_attachment_deleted)
            val attachmentOpenFailedMessage = stringResource(R.string.toast_todo_attachment_open_failed)
            val attachmentDownloadFailedMessage =
                stringResource(R.string.toast_todo_attachment_download_failed)
            val attachmentDownloadingMessage = stringResource(R.string.todo_attachment_downloading)
            val attachmentOpener = rememberTodoAttachmentOpener(
                todoId = detail.id,
                repository = repository,
                onOpenFailed = { AppToasts.show(context, attachmentOpenFailedMessage) },
                onDownloadFailed = { AppToasts.show(context, attachmentDownloadFailedMessage) },
            )
            key(detail.id) {
                TodoDetailSheet(
                    visible = todoDetailEntry != null,
                    // 编辑浮层盖上来时本层缩小后退，清 id（确认/取消/删除）的瞬间同步回位
                    covered = todoEditTargetId != "",
                    todo = detail,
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
                        if (cleaned != detail.note) {
                            val raw = rawTodos.firstOrNull { it.id == detail.id }
                            if (raw != null) {
                                scope.launch {
                                    if (repository.updateTodo(raw.copy(note = cleaned)) is TodoOpResult.Err) {
                                        AppToasts.show(context, todoSaveFailedMessage)
                                    }
                                }
                            }
                        }
                    },
                    // 详情保留在下层不关：最新快照（含未落盘备注）直接当表单初值挂载编辑浮层
                    //（叠在详情之上），确认/取消后回到详情；不等落盘——备注不丢、打开零延迟
                    onEdit = { latest ->
                        todoEditMounted = latest
                        todoEditTargetId = latest.id
                    },
                    // 步骤新增/勾选：各自落库（addStep 现铸步骤 id、setStepDone 按 id 定点切换），
                    // Err（待办已删/空标题等异常）Toast 提示；列表随仓库回流自动刷新
                    onStepAdd = { title ->
                        scope.launch {
                            if (repository.addStep(detail.id, title) is TodoOpResult.Err) {
                                AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    onStepToggle = { stepId, done ->
                        scope.launch {
                            if (repository.setStepDone(detail.id, stepId, done) is TodoOpResult.Err) {
                                AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    // 步骤侧滑删除：松手过阈值即删（removeStep 按 todo+step 双 id 定点滤除），
                    // 成功 Toast 反馈；Err Toast 提示、卡片由侧滑层自动滑回
                    onStepDelete = { stepId ->
                        scope.launch {
                            when (repository.removeStep(detail.id, stepId)) {
                                TodoOpResult.Ok -> AppToasts.show(context, stepDeletedMessage)
                                is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    // 附件：多选 URI 交仓库复制并落库；点击本机附件直接打开，同步附件先下载
                    // 再打开；长按菜单删除仅本机附件，落库后清理文件
                    onAttachmentsAdd = { uris ->
                        scope.launch {
                            val sources = todoAttachmentSources(context, uris)
                            if (sources.isNotEmpty() &&
                                repository.addAttachments(detail.id, sources) is TodoOpResult.Err
                            ) {
                                AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    onAttachmentOpen = attachmentOpener.open,
                    onAttachmentDelete = { attachmentId ->
                        scope.launch {
                            when (repository.removeAttachment(detail.id, attachmentId)) {
                                TodoOpResult.Ok -> AppToasts.show(context, attachmentDeletedMessage)
                                is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    // 完成情况浮层里的绿/红球切换：按所点分期落库（补完成先归账逾期、取消完成
                    // 出完成集合）；Err Toast 提示，其余随仓库回流刷新
                    onOccurrenceCompletedChange = { date, completed ->
                        scope.launch {
                            val result = repository.setOccurrenceCompleted(detail.id, date, completed)
                            if (result is TodoOpResult.Err) {
                                AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    // 置顶开关（详情菜单项）：落库后待办移入/移出「已置顶」组，本浮层菜单
                    // 文案随仓库回流自动切换；成功 Toast 同步反馈
                    onPinToggle = { pinned ->
                        scope.launch {
                            when (repository.setPinned(detail.id, pinned)) {
                                TodoOpResult.Ok ->
                                    AppToasts.show(context, if (pinned) todoPinnedMessage else todoUnpinnedMessage)
                                is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    // 倒计时开关：落库后列表卡左区显示剩余天数（详情菜单文案随仓库回流自动切换）
                    onCountdownToggle = { enabled ->
                        scope.launch {
                            if (repository.setCountdown(detail.id, enabled) is TodoOpResult.Err) {
                                AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    // 「添加到日历」（详情菜单项）：权限/账户选择/写入由 calendarAdd 编排；
                    // 重复待办把「当期副本」（dates = 所点期次，由时间轴/提醒卡带入）交给
                    // 日历——事件落在所点期次而不是锚日期；副本只供日历规划，不进落库路径。
                    // 非重复待办或无逐期上下文时维持原始 detail
                    onAddToCalendar = {
                        val occurrence = IsoDate.parseOrNull(todoDetailTargetDate)
                        val calendarTodo = if (detail.repeat.type != RepeatType.None && occurrence != null) {
                            detail.copy(dates = listOf(occurrence))
                        } else {
                            detail
                        }
                        calendarAdd.begin(listOf(calendarTodo))
                    },
                    // 「添加到闹钟」（详情菜单项）：按截止时刻（优先）或开始时刻把待办
                    // 写入系统时钟的一次性闹钟，跳转与 Toast 由 AddToAlarmFlow 编排
                    onAddToAlarm = { addToAlarm(detail) },
                    // 「归档」（详情菜单项）：落库后待办移入已归档页，本浮层随活跃列表反查
                    // 落空自动收起（同待办页详情的收场路径）；目标 id 同步显式清空——归档
                    // 条目取消归档后会重回活跃列表，残留 id 会让浮层凭空重新弹出；
                    // Err Toast 提示、浮层保持打开
                    onArchive = {
                        scope.launch {
                            when (repository.archiveTodo(detail.id)) {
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
            LoadingOverlay(
                visible = attachmentOpener.downloading,
                message = attachmentDownloadingMessage,
            )
        }
        // 日历账户选择卡：画在待办详情浮层之后（组合顺序即绘制顺序，盖在详情之上），
        // 两段式挂载收口在 CalendarPickerHost
        CalendarPickerHost(calendarAdd, hazeState = contentHazeState)
        // 编辑待办浮层：两段式挂载同详情，画在详情之后（组合顺序即绘制顺序）叠在详情之上。
        // todoEditTargetId 是期望目标（空 = 关），todoEditMounted 是挂载时的快照（表单初值
        // 只取一次）；visible 从当前列表反查：待办被删反查落空 → 自动收起
        val todoEditEntry = todos.firstOrNull { it.id == todoEditTargetId }
        todoEditMounted?.let { initial ->
            val repository = todoRepository ?: return@let
            key(initial.id) {
                NewTodoSheet(
                    visible = todoEditEntry != null,
                    onDismissed = { todoEditMounted = null },
                    onDismiss = { todoEditTargetId = "" },
                    tagRepository = tagRepository,
                    scheduleRepository = scheduleRepository,
                    groups = groups,
                    todos = todos,
                    // 选择分组浮层的「新建」走同一套整表写回（落盘失败 Toast 由 commitGroups 统一弹）
                    onGroupsChange = commitGroups,
                    existing = initial,
                    onConfirm = { todo ->
                        scope.launch {
                            // 空名等非法值已在浮层内拦截，Err 仅剩落盘失败等异常，Toast 提示、
                            // 表单保持原样
                            when (repository.updateTodo(todo)) {
                                TodoOpResult.Ok -> todoEditTargetId = ""
                                is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                    onDelete = {
                        scope.launch {
                            when (repository.removeTodo(initial.id)) {
                                TodoOpResult.Ok -> {
                                    // 反查落空本会让两个浮层自动收起，这里显式清 id 收尾
                                    todoEditTargetId = ""
                                    todoDetailTargetId = ""
                                    todoDetailTargetDate = ""
                                }
                                is TodoOpResult.Err -> AppToasts.show(context, todoSaveFailedMessage)
                            }
                        }
                    },
                )
            }
        }

        // 11) 图片选择浮层保持最后挂载，盖住整个页面（含顶栏）。
        if (sheetMounted) {
            DayImageSheet(
                visible = sheetVisible,
                images = images,
                // 当前显示中的背景（随机命中或手动选中）：浮层里它的删除项置灰不可点
                currentImage = backgroundImage,
                randomEnabled = randomEnabled,
                onRandomChange = { enabled ->
                    randomEnabled = enabled
                    DayImageStore.saveRandomEnabled(context, enabled)
                    // 关闭随机不切换背景：把当日命中固化为手动选中，画面保持原样
                    //（无有效命中——图库空或跨天残留——时不固化，显示自然不变）
                    if (!enabled) {
                        randomPick?.let { (day, name) ->
                            if (day == today.epochDay && name in images) {
                                selectedImage = name
                                DayImageStore.saveSelected(context, name)
                            }
                        }
                    }
                },
                parallaxEnabled = tiltEnabled,
                onParallaxChange = { enabled ->
                    tiltEnabled = enabled
                    DayImageStore.saveTiltParallaxEnabled(context, enabled)
                },
                onImported = { imported ->
                    images = images + imported
                    DayImageStore.saveImages(context, images)
                },
                onSelect = { name ->
                    selectedImage = name
                    DayImageStore.saveSelected(context, name)
                    // 随机开启时点选立即切换：点中的图固化为当日命中（随机保持开启，
                    // 当天锁定不再重抽，跨零点恢复每日随机）
                    if (randomEnabled) {
                        randomPick = today.epochDay to name
                        DayImageStore.saveRandomPick(context, today.epochDay, name)
                    }
                    sheetVisible = false
                },
                onDelete = { name ->
                    DayImageStore.deleteImage(context, name)
                    images = images - name
                    DayImageStore.saveImages(context, images)
                    if (selectedImage == name) {
                        selectedImage = null
                        DayImageStore.saveSelected(context, null)
                    }
                },
                onDismiss = { sheetVisible = false },
                onDismissed = { sheetMounted = false },
            )
        }
    }
}

/** 切走 tab 时过滚动归零的宿主：active 读取收在这里（切 tab 只失效本宿主）。 */
@Composable
private fun DayDeactivateEffect(active: State<Boolean>, compactOverscroll: OffsetOverscrollEffect) {
    LaunchedEffect(active.value) {
        if (!active.value) compactOverscroll.reset()
    }
}

/**
 * 状态栏图标宿主：onCalendarVisual 必须作为 DisposableEffect 的 key 被组合读取才能
 * 订阅 derivedStateOf（只写在 SideEffect 里会让图标停在浅色），故派生与 effect 一并
 * 下沉，active 读取不落在页面主体。只在当前页活跃时覆写：非活跃不写、退场也不回写
 * ——根部 SystemBarsEffect 每次重组都按选中 tab 兜底，切页时两处不抢最后一次写入。
 */
@Composable
private fun DayStatusBarIconsEffect(
    active: State<Boolean>,
    activity: Activity?,
    view: View,
    transition: DayTransitionState,
    sheetMounted: Boolean,
    darkTheme: Boolean,
) {
    val onCalendarVisual by remember {
        derivedStateOf {
            transition.stage == DayStage.Calendar ||
                transition.open < DayCalendarIconSwitch
        }
    }
    DisposableEffect(active.value, sheetMounted, onCalendarVisual, darkTheme) {
        val window = activity?.window
        if (window != null && active.value) {
            val lightIcons = if (!sheetMounted && onCalendarVisual) false else !darkTheme
            WindowCompat.getInsetsController(window, view).isAppearanceLightStatusBars = lightIcons
        }
        onDispose { }
    }
}

/**
 * 01 内容区 / 02 顶栏的空闲预挂载宿主：active 读取收在 effect key 里，切 tab 只失效
 * 本宿主。两段的既有纪律：
 * - 内容区在屏幕下方不可见，但首次上滑那帧才组合 LazyColumn/日历/三页横滑代价太大；
 *   本页活跃且 01 落定后 idle 置真，挂载后常驻、回 01 不反复卸载重挂。先等 tab 转场/
 *   设置页视差落定，再留 200ms idle，避免首挂载落在转场帧；
 * - 顶栏在 collapse=0 时不可见，第一次 02→04 上滑那帧才组合 DayTopBar + 它的 Haze；
 *   02 落定后 idle 挂载，首挂载/文本测量/Haze 初始化移出手势帧。
 */
@Composable
private fun DayPrewarmEffects(
    active: State<Boolean>,
    transition: DayTransitionState,
    overlayMounted: Boolean,
    tabTransition: TabTransitionState?,
    overlayTransform: PageOverlayTransitionState?,
    onContentReady: () -> Unit,
    onTopBarReady: () -> Unit,
) {
    val contentReady by rememberUpdatedState(onContentReady)
    val topBarReady by rememberUpdatedState(onTopBarReady)
    LaunchedEffect(active.value, transition.stage, overlayMounted) {
        if (!active.value || transition.stage != DayStage.Calendar || overlayMounted) {
            return@LaunchedEffect
        }
        snapshotFlow {
            tabTransition?.isTransitioning == true || overlayTransform?.isTransforming == true
        }.first { !it }
        delay(ContentPrewarmDelayMillis)
        contentReady()
    }
    LaunchedEffect(active.value, transition.stage, overlayMounted) {
        if (!active.value || transition.stage != DayStage.Compact || overlayMounted) {
            return@LaunchedEffect
        }
        snapshotFlow {
            tabTransition?.isTransitioning == true || overlayTransform?.isTransforming == true
        }.first { !it }
        delay(TopBarPrewarmDelayMillis)
        topBarReady()
    }
}

/**
 * 手势门控宿主：读取 [allowed] 与阶段后只在自身作用域给出 Boolean——
 * 切 tab / 阶段翻转 / 吸附动画起止只失效对应门控，页面主体不参与。
 */
@Composable
private fun DayGestureGate(
    allowed: State<Boolean>,
    stage: DayStage,
    enabledStage: DayStage,
    content: @Composable (enabled: Boolean) -> Unit,
) {
    content(allowed.value && stage == enabledStage)
}

/** 日期组的换图按钮：enabled 里的 active 读取收在本叶子内，切 tab 只重组这一处。 */
@Composable
private fun DayImagePickIcon(
    active: State<Boolean>,
    transition: DayTransitionState,
    visible: Boolean,
    onClick: () -> Unit,
) {
    Icon(
        imageVector = FreshIcons.Image,
        contentDescription = stringResource(R.string.cd_day_background),
        tint = Color.White,
        modifier = Modifier
            .size(30.dp)
            .pressClickable(
                shape = CircleShape,
                scale = 1.10f,
                enabled = active.value && !transition.isAnimating && visible,
                onClick = onClick,
            ),
    )
}

/**
 * 日历下方单日内容（横滑三页中的一页）：上课提醒卡 + 待办提醒卡 + 全天任务提醒卡 + 时间轴。
 *
 * 三页各自按 [viewDate] 现算，横滑途中相邻日实时滑入，故这里不做任何「当前选中日」的
 * 假设。课表取课口径与页面级一致：今天随时刻对表出倒计时/上课中/课已上完/今日无课，
 * 其他日期出整天节数概览（开学前/学期外 0 节）；时间轴只接该日有起止时刻的课程与待办。
 *
 * [nowMinute] 以 State 形式透传，本函数**不读取**它的值：读取点下沉到今天上课提醒卡
 * （[DayTodayCourseAlert]）、[DayTodoAlert] 的今天行与 [DayTimeline] 主体，30s 对表
 * 只失效这些叶子，不再重组横滑轨里的三页整页内容。
 *
 * [showOverdueTodos] 透传给两张提醒卡的候选口径：是否显示相对查看日已逾期的待办
 * （个性化「日程」开关，默认关闭），两张卡同值传入以保证让位互斥一致。
 *
 * [revision] 在每次换日提交时自增（横滑松手判定 / 日历跳日），用作两张提醒卡
 * （[DayTodoAlert] / [DayTaskAlldayAlert]）的行镜重置键：提交瞬间内容必须从新日期的
 * 完整行集起画——若复用旧日期的行镜，会先重播一遍「跨日行增减」动画（表现为新页面
 * 刚滑进来又闪回旧待办行）。点日历球等外部换日不经过 revision，原有跨日行动画保持不变。
 */
@Composable
private fun DayDateContent(
    viewDate: IsoDate,
    revision: Int,
    schedule: Schedule?,
    todos: List<Todo>,
    today: IsoDate,
    nowMinute: State<Int>,
    tagColors: Map<String, Color>,
    showOverdueTodos: Boolean,
    onCompleteTodo: (Todo) -> Unit,
    onToggleTodo: (Todo, Boolean) -> Unit,
    onTodoClick: (Todo) -> Unit,
    // 上课卡点击上报（课程 id + 被点课次的调课 id，后者非空 = 点的是调课卡）
    onCourseClick: (courseId: String, adjustmentId: String?) -> Unit,
) {
    val isToday = viewDate == today
    // 非今天整天概览卡的节数：同一取课口径（周号 + 星期 + 周规律，开学前/学期外 0 节）
    val dayCourseCount = remember(schedule, viewDate) {
        schedule?.let { todayCourses(it, viewDate).size } ?: 0
    }
    // 时间轴任务卡：该日有起止时刻的课程 + 待办（口径见 dayTasks），装配成 DayTask 列表。
    // 截止取色是 @Composable 口径（读 LocalToday），故在组合期装配而非 remember 块里；
    // 上课卡/待办卡的点击分别经 onCourseClick/onTodoClick 记下目标，唤起详情浮层
    //（宿主块见底部挂载处）
    val timelineTasks = dayTasks(
        schedule,
        todos,
        viewDate,
        onToggleTodo,
        onCourseClick = onCourseClick,
        onTodoClick = onTodoClick,
    )

    Column(Modifier.fillMaxWidth()) {
        if (isToday) {
            // 上课提醒卡：今天有课可点（唤起课程详情浮层），对表 State 只在这一支读取
            DayTodayCourseAlert(
                schedule = schedule,
                today = viewDate,
                nowMinute = nowMinute,
                onCourseClick = onCourseClick,
                modifier = Modifier.padding(
                    top = CourseAlertTopSpacing,
                    start = PageHorizontalSpacing,
                    end = PageHorizontalSpacing,
                ),
            )
        } else {
            // 非今天整天概览卡：未来「这天 N 节课 做好准备」，过去「已上完 N 节课 好好休息吧」
            DayCourseAlert(
                state = DayCourseAlertState.DaySummary(
                    count = dayCourseCount,
                    isPast = viewDate.epochDay < today.epochDay,
                ),
                modifier = Modifier.padding(
                    top = CourseAlertTopSpacing,
                    start = PageHorizontalSpacing,
                    end = PageHorizontalSpacing,
                ),
            )
        }
        // 待办提醒卡：截止窗口随查看日期推算——[showOverdueTodos] 开启时今天收
        //「今明后天 + 已逾期」、查看其他日期收「那天起 2 天内」窗口 + 全部已逾期；
        // 关闭后只收查看日起 2 天内截止的，查看日当天未逾期的照常显示，相对查看日
        // 已逾期的不上卡。无候选时整卡折叠不占位。倒计时（含取色）与标题逾期标红随
        // 查看日期同源推算；非今天截止文案取绝对日期（避免与倒计时错位）。完成勾选走
        // 落库路由，行点击经 openTodoDetail 唤起待办详情浮层。key(revision) 的落位重置
        // 口径见函数 KDoc。
        key(revision) {
            DayTodoAlert(
                todos = todos,
                today = today,
                viewDate = viewDate,
                nowMinute = nowMinute,
                tagColors = tagColors,
                onComplete = onCompleteTodo,
                onTodoClick = onTodoClick,
                showOverdueTodos = showOverdueTodos,
                modifier = Modifier.padding(horizontal = PageHorizontalSpacing),
            )
            // 全天任务提醒卡：只收查看日命中的全天（AllDay）未完成待办；截止窗口内的
            // 全天任务已在上一张卡显示，这里让位不重复。行不显示截止/倒计时（只回答
            //「这一天有哪些全天任务」）。无候选时整卡折叠，10dp 间距随内容一并收起。
            // 逾期待办的让位口径与上一张卡同源（showOverdueTodos 关闭时过期的全天任务
            // 不再让位，在本卡按查看日正常显示）
            DayTaskAlldayAlert(
                todos = todos,
                today = today,
                viewDate = viewDate,
                tagColors = tagColors,
                onComplete = onCompleteTodo,
                onTodoClick = onTodoClick,
                showOverdueTodos = showOverdueTodos,
                modifier = Modifier.padding(horizontal = PageHorizontalSpacing),
            )
        }
        // 时间轴（DayTimeline）：0:00 → 次日 0:00 全宽网格 + 左侧 44dp 时间列；网格线与
        // 屏幕同宽，故不加水平 padding。右侧卡片区域渲染当天任务卡，按任务时长比例
        // （1 小时 = 50dp）排布；当前时刻指示器仅在今天显示，无任务时照常显示整条留白。
        DayTimeline(
            tasks = timelineTasks,
            nowMinute = if (isToday) nowMinute else null,
            modifier = Modifier.padding(top = TimelineTopSpacing),
        )
    }
}

/**
 * 今天的上课提醒卡：[nowMinute] 的读取点收敛在这里，30s 对表只让这张卡随时刻更新，
 * 不牵动整页内容（待办卡、全天卡与时间轴主体各自只订阅自己需要的那份状态）。
 * 取数口径与状态判定见 [dayCourseAlertData]。
 */
@Composable
private fun DayTodayCourseAlert(
    schedule: Schedule?,
    today: IsoDate,
    nowMinute: State<Int>,
    onCourseClick: (courseId: String, adjustmentId: String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val minute = nowMinute.value
    val courseAlert = remember(schedule, today, minute) {
        dayCourseAlertData(schedule, today, minute)
    }
    DayCourseAlert(
        state = courseAlert.state,
        courseName = courseAlert.course?.name.orEmpty(),
        startTime = courseAlert.startTimeText,
        endTime = courseAlert.endTimeText,
        color = courseAlert.course?.let { CourseColor.from(it.color, it.customColorArgb) }
            ?: CourseColor.Blue,
        teacher = courseAlert.course?.teacher,
        location = courseAlert.course?.location,
        note = courseAlert.course?.note,
        // 从调课卡点进详情也要带调课 id：详情位置胶囊显示目标时间而非原课次
        onClick = courseAlert.course?.let { course ->
            { onCourseClick(course.id, courseAlert.adjustmentId) }
        },
        modifier = modifier,
    )
}

/**
 * 背景图：调用方解析好的背景文件名（手动选中，或随机轮播按天抽取的图）有就换上去
 * （文件缺失/解码失败回退默认测试图）。尺寸由调用方通过 requiredSize 固定为屏幕大小，
 * 图片卡内部只做图层缩放/平移，换卡尺寸时不会触发 Coil 重新按新尺寸请求。
 *
 * 换图（02 态点日历切日期按日命中新图、图片浮层换选/开关随机）走单向 cross-dissolve：
 * 底图恒满强度垫底，新图等 Coil 解码就绪（失败回退默认图也算）才以 [Motion.Overlay]
 * 淡入盖上——双向各淡一半会在中段同时半透明、透出页面底色；等就绪再起播则让
 * [Motion.AgendaImageFadeMillis] 只花在真正的淡入上、不被磁盘解码吃掉。快速连续换图
 * 恒最多两层：在途层已就绪的瞬时落定为底图再起新一场，未就绪的直接丢弃（底图从未
 * 离开，不闪页面底色）。
 */
@Composable
private fun DayBackgroundImage(
    context: Context,
    backgroundImage: String?,
    tilt: TiltParallaxState,
    tiltGate: () -> Float,
    /** 背景图视觉是否已落定（无换图 / 淡入播完）；只在边界回调，供冻结层闭闸 */
    onSettledChange: (Boolean) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    var settledImage by remember { mutableStateOf(backgroundImage) }
    var incomingImage by remember { mutableStateOf<String?>(null) }
    var incomingReady by remember { mutableStateOf(false) }
    val fade = remember { Animatable(1f) }
    LaunchedEffect(backgroundImage) {
        val target = backgroundImage
        if (target == null || target == settledImage) {
            // null（图库删空/选中被删，回退默认测试图）只由图片浮层触达、浮层盖着屏幕，
            // 直接换不淡入；等于底图是首帧同图重复，或淡入途中折返回底图——弃掉在途层即可
            settledImage = target
            incomingImage = null
            fade.snapTo(1f)
            onSettledChange(true)
            return@LaunchedEffect
        }
        if (incomingImage != null) {
            // 上一场未播完被顶替：已就绪的半成品瞬时落定为底图（快连点时 alpha 有个
            // 小跳变，好过叠出第三层）；未就绪的直接丢弃
            if (incomingReady) settledImage = incomingImage
            incomingImage = null
            fade.snapTo(1f)
        }
        onSettledChange(false)
        incomingImage = target
        incomingReady = false
        fade.snapTo(0f)
        snapshotFlow { incomingReady }.first { it }
        fade.animateTo(1f, tween(Motion.AgendaImageFadeMillis, easing = Motion.Overlay))
        // 播完收台：新图成为底图、在途层退场（中途被顶替时本协程已取消，走不到这）
        settledImage = target
        incomingImage = null
        onSettledChange(true)
    }
    Box(modifier) {
        // 视差包在两层换图图层之外：cross-dissolve 的底图与在途层同动不错位；且位于
        // 转场 transform（外层 graphicsLayer 的缩放/平移）内侧——位移在局部空间里随
        // 卡片收缩被同比例缩小，[tiltGate] 再把它收敛到 0，02 落位不受视差影响
        Box(
            Modifier
                .matchParentSize()
                .tiltParallax(tilt, tiltGate),
        ) {
            DayImageLayer(context, settledImage, Modifier.fillMaxSize())
            if (incomingImage != null) {
                DayImageLayer(
                    context = context,
                    image = incomingImage,
                    // 淡入进度只在绘制阶段读，逐帧动画不触发重组；fillMaxSize 维持
                    // requiredSize 固定的解码尺寸，Coil 不按图片固有尺寸另起请求
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = fade.value },
                    // 回报先与本层图名比对：被顶替的旧层迟到的回调不误放行
                    onReady = { image -> if (image == incomingImage) incomingReady = true },
                )
            }
        }
    }
}

/**
 * 图片模糊层冻结帧的内容键：任一字段变化都说明「当前画面 ≠ 录制帧」，转场期间
 * 回退实时绘制。open/collapse/deviceCornerAlpha 必须在内：停靠页停止录制后，若
 * 停靠前最后一帧录在拖拽中途，键会把这类过期帧排除掉；settled 排除换图淡入途中
 * 录下的帧（重录停靠页时可能撞上 cross-dissolve）。
 */
private data class DayImageFreezeKey(
    val backgroundImage: String?,
    val darkTheme: Boolean,
    val stage: DayStage,
    val open: Float,
    val collapse: Float,
    val deviceCornerAlpha: Float,
    val tiltX: Float,
    val tiltY: Float,
    val settled: Boolean,
)

/**
 * 冻结键的稳定层：从 [DayImageFreezeKey] 剔除 tilt 位移。转场期只比较稳定键——
 * 视差排空不进判定，冻结层不会因 tilt 收敛而回退实时绘制。契约见
 * `FreezeFrame.stableKey`：完整键相同则稳定键必相同。
 */
private data class DayImageFreezeStableKey(
    val backgroundImage: String?,
    val darkTheme: Boolean,
    val stage: DayStage,
    val open: Float,
    val collapse: Float,
    val deviceCornerAlpha: Float,
    val settled: Boolean,
)

/** 单层背景图：文件交给 Coil 按测量尺寸解码（缺失/失败回退默认测试图），null 直接默认图。 */
@Composable
private fun DayImageLayer(
    context: Context,
    image: String?,
    modifier: Modifier = Modifier,
    onReady: ((String?) -> Unit)? = null,
) {
    val file = remember(image) { image?.let { DayImageStore.imageFile(context, it) } }
    if (file != null) {
        AsyncImage(
            model = file,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            error = painterResource(R.drawable.bg_day_default),
            onSuccess = { onReady?.invoke(image) },
            onError = { onReady?.invoke(image) },
            modifier = modifier,
        )
    } else {
        Image(
            painter = painterResource(R.drawable.bg_day_default),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = modifier,
        )
    }
}

/**
 * 日程页顶栏：整条渐变模糊 + 单行日期标题 + 行尾 AI 对话入口。
 *
 * 背景与内容拆成两层：背景（Haze 渐变模糊，不叠同色实底遮罩）固定在顶栏位置，只随
 * [backgroundAlpha] 淡入淡出；内容层独立使用 [contentAlpha] 与 [translationYDp]，
 * 02→04 先淡入下移，04→02 后淡出上移。所有进度在 graphicsLayer 的绘制阶段读取，
 * 跟手进出场不触发重组；Haze 采样内容卡（[hazeState]），与待办顶栏同一配方。
 * 顶栏渐进模糊只在内容滚入顶栏下方（[blurProgress] > 0）且背景已淡入（[backgroundAlpha] > 0）
 * 时挂载：静止在顶部 / 02 预挂载态不产生模糊开销，滚动渐显由 Style 内的 State 驱动。
 * 标题左侧 33dp、23sp SemiBold / onSurface / -0.3sp，与 ScheduleHeader 的日期行一致。
 *
 * [interactive] = false（02 态预挂载）：两层 alpha 均为 0，不可见；此时不挂聊天入口的
 * 指针输入——alpha 为 0 的 clickable 仍会参与命中，会挡住 02 图片卡的点按重播。
 */
@Composable
private fun DayTopBar(
    title: String,
    onChatClick: () -> Unit,
    height: Dp,
    contentAlpha: () -> Float,
    backgroundAlpha: () -> Float,
    translationYDp: () -> Float,
    blurProgress: State<Float>,
    hazeState: HazeState,
    interactive: Boolean,
    modifier: Modifier = Modifier,
) {
    // 顶栏渐进模糊：内容滚入顶栏下方（blurProgress > 0）且背景可见才挂 hazeBlur，
    // 静止在顶部 / 02 预挂载态不产生模糊开销；跨过 0 才重组一次，进度变化逐帧不重组
    val hazeActive by remember(blurProgress, backgroundAlpha) {
        derivedStateOf { blurProgress.value > 0f && backgroundAlpha() > 0f }
    }
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            // 预挂载态不可见：清空语义，避免无障碍聚焦到屏幕上看不见的标题/AI 入口
            .then(if (interactive) Modifier else Modifier.clearAndSetSemantics { }),
    ) {
        // 背景层固定在顶栏位置，只做透明度：晚于内容出现、早于内容消失，不参与位移。
        // 只画渐变模糊、不叠同色实底遮罩：静止在顶部 / 02 预挂载态不画任何东西，
        // 内容滚入后由模糊层随进度渐显收边；绘制层向下多画 TopBarBlurOverhang（不占布局、不顶起内容）
        Box(
            Modifier
                .matchParentSize()
                .topBarBlurOverhang()
                .graphicsLayer { alpha = backgroundAlpha() }
                .then(
                    if (hazeActive) {
                        Modifier.hazeBlur(
                            input = hazeSources(hazeState),
                            style = hazeTopBarStyle(opacity = blurProgress),
                            performanceMode = HazePerformanceMode.Balanced,
                        )
                    } else {
                        Modifier
                    },
                ),
        )
        // 内容层：淡入/淡出 + 上下位移；04 停在原位，02 方向缩回上方。
        Column(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = contentAlpha()
                    translationY = translationYDp() * density
                }
                .windowInsetsPadding(LocalStatusBarInsets.current),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(DayTopBarRowHeight)
                    .padding(horizontal = DayTopBarEdgePadding),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // 切换日期时标题交叉模糊：旧字模糊淡出、新字从模糊中聚焦（仅模糊，不上浮）
                BlurText(text = title) { text, textModifier ->
                    Text(
                        text = text,
                        modifier = textModifier,
                        style = FreshTextTokens.pageTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
                Spacer(Modifier.weight(1f))
                // AI 对话入口：图标 30dp，右缘钉在行内容区右缘（屏幕右 33dp，与标题左
                // 33dp 对称），随行垂直居中即与标题同一条中线。不用 M3 IconButton——
                // 48dp 最小触控区会把图标顶成居中放置，右缘离 33dp 基线 9dp；故手写
                // 触控区（触控盒 48dp、图标贴右缘），按压反馈画在图标自身的圆上（同
                // 课表顶栏小图标钮：CircleShape + 放大 1.10）
                val chatPress = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        // 预挂载态不挂指针输入：alpha=0 的 clickable 仍会吃掉点击
                        .then(
                            if (interactive) {
                                Modifier.clickable(
                                    interactionSource = chatPress,
                                    indication = null,
                                    onClick = onChatClick,
                                )
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.CenterEnd,
                ) {
                    Icon(
                        imageVector = FreshIcons.Ai,
                        contentDescription = stringResource(R.string.cd_day_chat),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier
                            .size(30.dp)
                            .pressFeedback(chatPress, CircleShape, scale = 1.10f),
                    )
                }
            }
            Spacer(Modifier.height(DayTopBarGap))
        }
    }
}

/**
 * 01 顶部磨砂配方：顶部最强向下线性渐隐，黑色 tint 24%（照片底恒定用黑，不随主题）。
 * 无参数、不读主题，提成单例共享；2.1 的 Style 按 identity 比较，单例天然稳定。
 */
private val DayTopScrimStyle: HazeBlurStyle = HazeBlurStyle {
    blurRadius(25.dp)
    progressive(
        HazeProgressive.verticalGradient(
            easing = LinearEasing,
            startIntensity = 1f,
            endIntensity = 0f,
        )
    )
    colorEffects(listOf(HazeColorEffect.tint(Color.Black.copy(alpha = 0.24f))))
    noiseFactor(0f)
}

/** 图片卡下段模糊带：只出模糊线性渐入，tint 由 drawWithContent 的渐变叠层按进度控制。 */
private val DayBandStyle: HazeBlurStyle = HazeBlurStyle {
    blurRadius(25.dp)
    progressive(
        HazeProgressive.verticalGradient(
            easing = LinearEasing,
            startIntensity = 0f,
            endIntensity = 1f,
        )
    )
    noiseFactor(0f)
}

/** 从 Context 包装链里找 Activity（状态栏图标需要 window）。 */
private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/** 当前时刻的当天分钟数（0..1439），与 TimeText.parseMinutes 同口径可直接比较 */
private fun nowMinuteOfDay(): Int {
    val cal = GregorianCalendar()
    return cal.get(GregorianCalendar.HOUR_OF_DAY) * 60 + cal.get(GregorianCalendar.MINUTE)
}

/** 上课提醒卡渲染数据：状态 + 最近一节的课程字段与起止时间（无课/课已上完 course = null） */
private data class DayCourseAlertData(
    val state: DayCourseAlertState,
    val course: CourseEntry? = null,
    val startTimeText: String = "",
    val endTimeText: String = "",
    /** 被点课次的调课 id（点进详情显示目标位置用）；非空 = 当前这张卡是调课卡 */
    val adjustmentId: String? = null,
)

/**
 * 提醒卡取数：今天该上的课 + 当前时刻 → 卡片状态。取课口径同 NotificationPlanner.planCourses
 * （周号 + 星期 + 周规律过滤，开学前/学期外整段跳过），但**不按 daysPerWeek 跳过周末**：
 * 那只是网格显示列数，周末排了课仍要提醒：
 * - 进行中的课（开始 ≤ 现在 < 结束）→ Ongoing，多节并发取节次最早者；
 * - 否则最近一节未开始的课 → Countdown（分钟差，标题按小时分档的文案由组件派生）；
 * - 今天的课全部上完 → DayDone；今天没排课（含学期外/课表未装载）→ NoCourse。
 * 结束时间取末节 endTime：跨节（span > 1）的课 = 最后一节的下课时刻。
 */
private fun dayCourseAlertData(schedule: Schedule?, today: IsoDate, nowMinute: Int): DayCourseAlertData {
    if (schedule == null) return DayCourseAlertData(DayCourseAlertState.NoCourse)
    val courses = todayCourses(schedule, today)
    if (courses.isEmpty()) return DayCourseAlertData(DayCourseAlertState.NoCourse)

    var next: Triple<TodayCourse, Pair<String, String>, Int>? = null
    for (item in courses) {
        val course = item.entry
        val startSlot = schedule.slots.getOrNull(course.startSlot - 1) ?: continue
        val endSlot = schedule.slots.getOrNull(course.endSlot - 1) ?: startSlot
        val startMinute = TimeText.parseMinutes(startSlot.startTime) ?: continue
        val endMinute = TimeText.parseMinutes(endSlot.endTime) ?: continue
        if (startMinute <= nowMinute && nowMinute < endMinute) {
            return DayCourseAlertData(
                state = DayCourseAlertState.Ongoing,
                course = course,
                startTimeText = startSlot.startTime,
                endTimeText = endSlot.endTime,
                adjustmentId = item.adjustmentId,
            )
        }
        if (next == null && startMinute > nowMinute) {
            next = Triple(item, startSlot.startTime to endSlot.endTime, startMinute)
        }
    }
    val (courseItem, times, startMinute) = next ?: return DayCourseAlertData(DayCourseAlertState.DayDone)
    return DayCourseAlertData(
        state = DayCourseAlertState.Countdown(startMinute - nowMinute),
        course = courseItem.entry,
        startTimeText = times.first,
        endTimeText = times.second,
        adjustmentId = courseItem.adjustmentId,
    )
}

/** 当天一次课的点击载荷：有效位置已写入 [entry]，另带被点课次的调课 id（详情定位用） */
private data class TodayCourse(
    val entry: CourseEntry,
    val adjustmentId: String?,
)

/**
 * 今天该上的课（周号 + 星期 + 周规律 + 单次调课，开学前/学期外整段跳过）。
 * **不按 daysPerWeek 跳过周末**：那只是网格的显示列数，周末真实排了课仍要提醒/上时间轴。
 *
 * 调课口径统一走 [occurrencesOn]：源课次在源日期消失，调课卡在目标日期以目标节次出现。
 * 返回的 [TodayCourse.entry] 已把 dayOfWeek/startSlot/span 改写成当天有效值——下游
 * （上课提醒卡、时间轴）只认这些字段；教师/地点同样取有效值（调课可单独改）；
 * 调课 id 一并带出，点进详情显示目标位置。
 *
 * 上课提醒卡（[dayCourseAlertData]）与时间轴任务卡（[dayTasks]）共用同一取课口径。
 */
private fun todayCourses(schedule: Schedule, today: IsoDate): List<TodayCourse> =
    schedule.occurrencesOn(today).map { occurrence ->
        TodayCourse(
            entry = occurrence.course.copy(
                dayOfWeek = occurrence.dayOfWeek,
                startSlot = occurrence.startSlot,
                span = occurrence.span,
                teacher = occurrence.teacher,
                location = occurrence.location,
            ),
            adjustmentId = occurrence.adjustment?.id,
        )
    }

/**
 * 时间轴任务卡取数（组合期调用——截止取色是 @Composable 口径，读 LocalToday）：
 * 今天该上的课 + 当天有起止时刻（Period 档）的待办。
 * 课程口径同 [todayCourses]，时刻经大节定义解析（跨节 span > 1 = 末节下课时刻）；
 * 上课卡经 [onCourseClick]（课程 id + 调课 id）、待办卡经 [onTodoClick]（分期副本，宿主取
 * id + 分期日期）接详情浮层的唤起；待办先按 [expandTimelineOccurrences] 展开分期再取落在今天的，
 * 已完成分期也上轴（卡片内置灰划线呈现）——合并/打卡口径勾选完成后滚动卡会前移到下一
 * 期，时间轴靠该口径把当天这一张补回、原地保留完成态；AllDay/无时刻的待办在比例时间轴
 * 上无处安放、不上轴；截止文案取绝对日期（如「10/27 6:00」），重复规则取档位名
 * （如「每天」），备注取 todo.note（空白不传）。
 */
@Composable
private fun dayTasks(
    schedule: Schedule?,
    todos: List<Todo>,
    today: IsoDate,
    onToggleTodo: (Todo, Boolean) -> Unit,
    onCourseClick: (courseId: String, adjustmentId: String?) -> Unit = { _, _ -> },
    onTodoClick: (Todo) -> Unit = {},
): List<DayTask> = buildList {
    if (schedule != null) {
        for (item in todayCourses(schedule, today)) {
            val course = item.entry
            val startSlot = schedule.slots.getOrNull(course.startSlot - 1) ?: continue
            val endSlot = schedule.slots.getOrNull(course.endSlot - 1) ?: startSlot
            val startMinute = TimeText.parseMinutes(startSlot.startTime) ?: continue
            val endMinute = TimeText.parseMinutes(endSlot.endTime) ?: continue
            add(
                DayTask.Course(
                    name = course.name,
                    teacher = course.teacher.takeIf { it.isNotBlank() },
                    location = course.location.takeIf { it.isNotBlank() },
                    note = course.note.takeIf { it.isNotBlank() },
                    // 存储枚举（data.model）+ 自定义色 → UI 配色，barColor 取色同源
                    color = CourseColor.from(course.color, course.customColorArgb),
                    startMinute = startMinute,
                    endMinute = endMinute,
                    // 调课卡点进详情带调课 id：位置胶囊显示目标时间而非原课次
                    onClick = { onCourseClick(course.id, item.adjustmentId) },
                ),
            )
        }
    }
    for (todo in todos.expandTimelineOccurrences(today)) {
        if (today !in todo.dates) continue
        if (todo.timeKind != TodoTimeKind.Period) continue
        val startMinute = todo.startMinute ?: continue
        val endMinute = todo.endMinute ?: continue
        add(
            DayTask.Todo(
                id = todo.id,
                name = todo.name,
                completed = todo.completed,
                deadlineText = todo.deadlineDate?.let { date ->
                    listOfNotNull(
                        date.toAbsoluteDateText(today),
                        todo.deadlineMinute?.let(TimeText::format),
                    ).joinToString(" ")
                },
                deadlineColor = todo.deadlineColor(),
                repeatText = todo.repeatCardText(),
                note = todo.note.takeIf { it.isNotBlank() },
                onToggle = { checked -> onToggleTodo(todo, checked) },
                onClick = { onTodoClick(todo) },
                startMinute = startMinute,
                endMinute = endMinute,
            ),
        )
    }
}.sortedBy { it.startMinute }
