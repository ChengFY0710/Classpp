package com.fangyi.classpp.ui.schedule

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.keyframes
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.AlternateCourseCard
import com.fangyi.classpp.data.alternateCourseCards
import com.fangyi.classpp.data.checkInPercent
import com.fangyi.classpp.data.isOverdue
import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.sortedForCourseDetail
import com.fangyi.classpp.ui.LocalToday
import com.fangyi.freshui.component.BackHandlerHidesKeyboard
import com.fangyi.freshui.component.CardSection
import com.fangyi.classpp.data.model.TodoUrgency
import com.fangyi.classpp.ui.components.flagColor
import com.fangyi.freshui.component.NoteCard
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SheetInfoCard
import com.fangyi.freshui.component.SheetInfoEntry
import com.fangyi.freshui.component.SheetTextArea
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.component.TitleInfoCard
import com.fangyi.classpp.ui.note.cardTimeText
import com.fangyi.classpp.ui.note.currentMinuteOfDay
import com.fangyi.classpp.ui.note.deadlineCardText
import com.fangyi.classpp.ui.note.deadlineColor
import com.fangyi.classpp.ui.note.repeatCardText
import com.fangyi.classpp.ui.note.deadlineDaysLeft
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PopupEnterDefaultTiming
import com.fangyi.freshui.motion.PopupEnterTiming
import com.fangyi.freshui.motion.PressShade
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.SheetCardShape
import com.fangyi.freshui.theme.SheetSectionSpacingBetween
import com.fangyi.freshui.theme.isDarkTheme
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 课程详情浮层：浏览态点课程卡弹出，只读展示课程名 / 上课位置（周几、节次、时间）、
 * 任课教师与上课地点（[SheetInfoCard]），并附备注输入（[SheetTextArea]）；
 * 备注之后追加该课程标签下的待办卡片（[NoteCard]，[todos] 为调用方按课程名命中的全部
 * 待办——重复待办已分期展开，每张卡是一个分期副本，口径与待办列表页一致；空列表则整块
 * 不出现）。默认只显未完成；勾选框可切换完成（经 [onTodoCheckedChange] 交调用方对所勾
 * 分期落盘），**本次打开期间勾选的**卡片原地变划线置灰并保留到关闭，重开才消失（重复
 * 待办勾选后下一期照常出现为新的未完成卡，与列表页一致）；打开时即已完成的不显示。
 *
 * 待办卡随该待办的倒计时开关（`Todo.countdown`）在左区显示距截止剩余天数（[deadlineDaysLeft]，
 * 与待办列表页同口径）；完成态由 [NoteCard] 自行隐藏倒计时。
 *
 * 待办卡排序（[sortedForCourseDetail]）：有截止日期的按截止日期降序（同待办列表页
 * 「截止日期降序」——截止早的在前），没有截止日期的排在其后按待办时间升序。
 *
 * 待办卡整卡可点（[onTodoClick] 非空时）：交调用方唤起待办详情浮层（叠在本浮层之上，
 * 本层经 covered 缩小后退）——所点副本的分期日期随 todo.dates 首位带入，详情浮层的截止行
 * 按它折算当期口径；null（预览等无宿主场景）保持不可点。
 *
 * 正文按浮层内容规范排版：标题信息卡（课程名 + 分割线 + 星期 / 节次 / 起止时间，
 * [TitleInfoCard]）、信息卡、备注、待办卡列表各收进一个无题 [CardSection]
 * （后两者是列表，组内卡间距走 CardSection 默认的 10dp）；顶层块间距走
 * [SheetSectionSpacingBetween]。
 *
 * 交替课程堆叠：存在交替课程（`schedule.courses` 内与 [entry] 原位置同一天 span 相交的
 * 课程，含自身，组大小 > 1）时，标题信息卡升级为可展开的卡片堆叠——顶部卡底部垫一个
 * `onPrimaryContainer` 小圆角矩形，卡片可点（按压反馈 + 弹簧单进度展开 / 收起）展开其余
 * 交替卡；排序口径见 [alternateCourseCards]（active 降序 → 是否 entry 降序 → 原列表顺序），
 * 本周在课的那门排第一，全组都不在课时当前 [entry] 排第一。非本周卡（`activeThisWeek` 为
 * false）在描述开头以 Primary 色标「非本周」；每张卡显示各自课程名与各自位置，[entry] 卡在
 * 调课场景下沿用调课目标位置，其余交替卡显示各自原位置。无交替课程时保持单卡原样
 * （无垫片、无点击、无按压反馈）。
 *
 * [referenceWeek] 为打开详情时的查看周（必传）：组内各课是否在课经
 * `occurrencesForWeek(referenceWeek)` 判定，与课表卡片「本周是否上课」同一口径；
 * 0 或超出学期范围时全组视为非本周。从调课卡进入（[adjustment] 非空）且
 * `referenceWeek == adjustment.toWeek` 时，[entry] 强制视为本周在课（排第一、不带「非本周」），
 * 但交替组仍按 [entry] 原课程的星期 / 节次 / 跨度判定、不按调课目标位置重新分组；原交替组
 * 只有 [entry] 自身时即使调课目标位置有其他课也不启用堆叠。
 *
 * 备注没有显式保存按钮（设计稿顶栏只有"关闭"）：**任意关闭路径**（关闭胶囊 / 系统返回 /
 * 下拉 / 点遮罩）都会先经 [onNoteSave] 落盘再关，输入不丢；调用方负责实际持久化与去重。
 *
 * 顶栏左上是「新建」蓝胶囊（待办分组浮层顶栏同款设计）：点击经 [onCreateTodoClick] 请求
 * 打开「新建课程待办」浮层（由调用方叠在本浮层之上），新建的待办自动打上本课程标签，
 * 落库回流后即出现在上方待办卡列表。
 *
 * 浮层框架是 [OverlaySheet]：两段式关闭（visible / onDismissed）。[covered] = 被上层浮层
 * （如新建课程待办）盖住时本层缩小后退（分层动效，透传容器）。
 *
 * [adjustment] 非空 = 从调课卡点进来：位置胶囊显示**目标**周/节次/时间，信息卡补一行
 * 「调课：原 周X 第a-b节」；[entry] 仍是原课程，备注保存写回原条目。
 */
@Composable
fun CourseDetailSheet(
    visible: Boolean,
    entry: CourseEntry,
    schedule: Schedule,
    // 打开详情时的查看周（0 或学期外 = 全组视为非本周），用于判定交替组内各课是否在课
    referenceWeek: Int,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    onNoteSave: (String) -> Unit,
    todos: List<Todo> = emptyList(),
    onTodoCheckedChange: ((todo: Todo, checked: Boolean) -> Unit)? = null,
    // 待办卡整卡点击交调用方唤起待办详情浮层；null（预览等无宿主场景）保持不可点
    onTodoClick: ((todo: Todo) -> Unit)? = null,
    covered: Boolean = false,
    onCreateTodoClick: () -> Unit = {},
    // 非空 = 从调课卡点进来的：位置胶囊显示目标时间，信息卡补一行「原 周X 第a-b节」
    adjustment: CourseAdjustment? = null,
) {
    // 本次打开期间勾选过的待办（id + 分期日期）：无 key——浮层卸载（收场动画结束）即清空，
    // 换课程随调用方的 key(detail.id) 重建。勾选先本地记账，StateFlow 回流后
    // completed 变 true 仍靠它保留在展示列表里（划线置灰而非消失）。按分期记账而非裸 id：
    // 同一系列的分期卡共用 id，裸 id 会在勾选一期时把该系列所有已完成分期都显出来。
    // 取消勾选的摘除不能同步做（见渲染处 LaunchedEffect）——落盘回流前
    // completed 还是 true，同步摘 key 会让卡片滤出→回流又滤入，闪一下
    var checkedThisSession by remember { mutableStateOf(emptySet<Pair<String, String>>()) }
    // 备注本地态：键在课程 id 上，换目标浮层重建时初值跟着换；
    // 保存后仓库回流同 id 条目不重置（值本就一致）
    var note by rememberSaveable(entry.id) { mutableStateOf(entry.note) }
    val closeWithSave = {
        onNoteSave(note.trim())
        onDismiss()
    }
    // 系统返回 = 收起浮层而非退出 app；与关闭/下拉同走 closeWithSave，备注照常先落盘。
    // enabled 跟 visible：出场动画期间不再拦截（visible 已 false，重复提交被挡在门外）
    BackHandlerHidesKeyboard(enabled = visible, onBack = closeWithSave)

    // 标签配色（课程名 → 课程卡配色）：课程标签取与主题相反的课程卡配色；其余标签
    // （用户标签）不在表内，由 NoteCard 回落主题 Primary（本浮层无标签仓库）
    val dark = MaterialTheme.isDarkTheme
    val tagColors = remember(schedule, dark) { schedule.courseTagColors(dark) }

    // 位置信息胶囊行：与 AddCoursePanel 的构造同源（星期数组 + 节次 + 起止时间）。
    // 从调课卡进来时顶部 entry 卡显示**目标**位置，其余交替卡显示各自原位置；
    // [entry] 保持原课程，备注保存仍写回原条目。
    // 教师/地点同样取调课卡的有效值（单次课次可单独更换）。
    val weekdays = stringArrayResource(R.array.weekdays)
    val displayTeacher = adjustment?.teacher ?: entry.teacher
    val displayLocation = adjustment?.location ?: entry.location
    // 交替课程堆叠：组内各课在 referenceWeek 是否在课走 occurrencesForWeek 同口径；
    // 调课卡进入且查看周 == 调课目标周时 entry 强制视为本周在课（见 alternateCourseCards）
    val alternateCards = remember(schedule, entry, referenceWeek, adjustment) {
        schedule.alternateCourseCards(
            entry = entry,
            referenceWeek = referenceWeek,
            entryAdjustedThisWeek = adjustment != null && referenceWeek == adjustment.toWeek,
        )
    }
    val stackable = alternateCards.size > 1
    // 展开态：默认收起，随浮层重建（调用方按 detail.id key）自然复位；
    // 交替组变回单卡时也随 key 复位，数据回流后重新变多不会自己弹开
    var expanded by remember(entry.id, stackable) { mutableStateOf(false) }
    val notThisWeekLabel = stringResource(R.string.detail_not_this_week)

    OverlaySheet(
        // 顶栏标题置空：课程名已由正文标题信息卡承担
        title = "",
        // 左上「新建」蓝胶囊（待办分组浮层顶栏同款）：请求打开新建课程待办浮层
        confirmLabel = stringResource(R.string.detail_create_todo),
        confirmIcon = FreshIcons.AddCircle,
        onConfirm = onCreateTodoClick,
        rightAction = SheetTopAction(
            label = stringResource(R.string.detail_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = closeWithSave,
        ),
        onDismiss = closeWithSave,
        visible = visible,
        covered = covered,
        onDismissed = onDismissed,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(/**SheetSectionSpacingBetween 课程详情卡片单独设置，其余统一使用SheetSectionSpacingBetween变量**/10.dp)) {
            // 标题信息卡：课程名 + 分割线 + 位置信息（星期 / 节次 / 起止时间，| 分隔）。
            // 存在交替课程时为可展开堆叠（垫片 + 单进度弹簧 + 裁剪滑出），无交替保持单卡
            CardSection {
                AlternateTitleStack(
                    cards = alternateCards,
                    entry = entry,
                    adjustment = adjustment,
                    schedule = schedule,
                    weekdays = weekdays,
                    notThisWeekLabel = notThisWeekLabel,
                    expanded = expanded,
                    onToggleExpanded = { expanded = !expanded },
                )
            }
            // 教师 / 地点留空的字段不显示假数据；两者全空且无周数时不出现
            val infoEntries = buildList {
                if (displayTeacher.isNotBlank()) {
                    add(SheetInfoEntry(stringResource(R.string.detail_teacher), displayTeacher))
                }
                if (displayLocation.isNotBlank()) {
                    add(SheetInfoEntry(stringResource(R.string.detail_location), displayLocation))
                }
                // 上课周数：文案与编辑面板的周数摘要同款（weeksSummary，如「第 1-16 周」）
                add(SheetInfoEntry(stringResource(R.string.edit_course_weeks), weeksSummary(entry.weeks)))
                if (adjustment != null) {
                    add(
                        SheetInfoEntry(
                            label = stringResource(R.string.detail_adjust_label),
                            value = stringResource(
                                R.string.detail_adjust_from,
                                weekdays[(entry.dayOfWeek - 1).coerceIn(weekdays.indices)],
                                slotRangeText(entry.startSlot, entry.span),
                            ),
                        ),
                    )
                }
            }
            // 判空留在分组之外：三项都缺时不出现空分组、也不多出一段 12dp 间隔
            if (infoEntries.isNotEmpty()) {
                CardSection {
                    SheetInfoCard(entries = infoEntries)
                }
            }
            CardSection {
                SheetTextArea(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = stringResource(R.string.detail_note_ph),
                )
            }
            // 该课程标签下的待办：打开时即已完成的不显示；本次会话勾选的
            // （checkedThisSession）保留在列——StateFlow 回流后 completed=true，
            // 卡片转划线置灰而非消失，关闭浮层重开才移除。
            // 逾期"此刻"随重组取值（同 TodoList），跨截止时刻后重算标红；
            // completed 态 isOverdue 恒 false（完成优先于过期），无需特判
            val visibleTodos = todos
                .filter { todo ->
                    !todo.completed || todo.occurrenceKey() in checkedThisSession
                }
                .sortedForCourseDetail()
            if (visibleTodos.isNotEmpty()) {
                // 「今天」取 LocalToday（跨零点自动跳天）：与 deadlineDaysLeft 的天数口径同源，
                // 逾期标红与左区倒计时不会在挂过夜后各说各话（同 TodoDetailSheet）
                val today = LocalToday
                val nowMinute = currentMinuteOfDay()
                // 待办卡是直接排成一列的同型卡列表：整列收进一个无题 CardSection
                //（组内 10dp 卡间距，与待办页列表的节奏一致）
                CardSection {
                    visibleTodos.forEach { todo ->
                        // 分期副本共用 id，key 带分期日期兜同屏重复（同 TodoScreen 侧滑 key 约定）
                        key(todo.id, todo.dates.firstOrNull()?.epochDay) {
                            // 取消勾选的摘 id 延迟到回流确认：setCompleted 异步落盘，点击瞬间
                            // completed 仍为 true，此刻摘会让 !completed 与会话集同时踩空、
                            // 卡片闪没一下。等 StateFlow 回流 completed=false（卡片本就靠
                            // !completed 可见）再摘，任意时序都无空档；落盘失败则 completed
                            // 恒为 true、id 保留，与勾选样式自洽
                            LaunchedEffect(todo.completed) {
                                if (!todo.completed) checkedThisSession = checkedThisSession - todo.occurrenceKey()
                            }
                            NoteCard(
                                title = todo.name,
                                time = todo.cardTimeText(),
                                deadline = todo.deadlineCardText(),
                                deadlineColor = todo.deadlineColor(),
                                repeat = todo.repeatCardText(),
                                // 倒计时：开关开着且仍有截止日期时才有天数可显（截止被清掉时
                                // 仓库已把开关归一化回 false）；完成态由 NoteCard 自行隐藏
                                countdownDays = if (todo.countdown) todo.deadlineDaysLeft() else null,
                                // 打卡进度：非打卡待办为 null（卡片保持原形态）
                                checkInPercent = todo.checkInPercent(),
                                tags = todo.tags,
                                tagColors = tagColors,
                                flagColor = todo.urgency.takeIf { it != TodoUrgency.None }?.flagColor(),
                                completed = todo.completed,
                                overdue = todo.isOverdue(today, nowMinute),
                                onCheckedChange = { checked ->
                                    // 只记"勾上"（先于回流，保勾选方向无空档）；"取消"的摘除
                                    // 交给上面的 LaunchedEffect 等回流确认后再做
                                    if (checked) checkedThisSession = checkedThisSession + todo.occurrenceKey()
                                    onTodoCheckedChange?.invoke(todo, checked)
                                },
                                // 整卡点击进待办详情：所点分期副本的日期随 todo.dates 首位
                                // 带回宿主（详情浮层的截止行据此折算当期口径）
                                onClick = onTodoClick?.let { onTodoClick -> { onTodoClick(todo) } },
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 分期副本的会话记账 key：id + 分期日期（ISO 文本）。同一系列的分期卡共用 id，
 * 「本次勾选保留显示」须按期区分——按裸 id 记账会把该系列所有已完成分期都显出来。
 */
private fun Todo.occurrenceKey(): Pair<String, String> =
    id to (dates.firstOrNull()?.toString().orEmpty())

/** 顶部卡片下方垫片：左右各距卡片 30dp、与原卡同高同圆角，顶部藏在卡片背后，底部露出 6dp */
private val SpacerHorizontalInset = 30.dp
private val SpacerExposedHeight = 6.dp

/** 垫片淡出区间占展开进度的前 35%：展开初期淡出，收起末段淡入 */
private const val SpacerFadeFraction = 0.35f

/**
 * 收起弹簧的吸附阈值（进度比例单位）：默认 0.01 会在动画末帧吸附掉展开增量的 1%
 * （数百 px 的堆叠高度约 1~3dp 跳变，下方跟随让位的内容会明显闪跳一下）；压到 0.0002
 * 后末帧残余不足 0.5px，收尾平滑落位。
 */
private const val StackCollapseVisibilityThreshold = 0.0002f

private fun spacerAlpha(progress: Float): Float =
    (1f - progress / SpacerFadeFraction).coerceIn(0f, 1f)

/**
 * 展开果冻曲线：直接参考弹层菜单 PopupMenuCard 的出现动画（PopupMotion 的 popupEnterJelly
 * 同款两段解析曲线）——上升段按欠阻尼 spring（ζ = 0.64）冲到峰值，回程段临界阻尼衰减落回 1。
 * 时间轴复用 [PopupEnterDefaultTiming]：峰值 200ms、回程 240ms，回弹时长大于展开时长，
 * 回程拉长不推迟峰值、过冲幅度只由阻尼比决定。
 *
 * [start] 传当前进度：中途反向点击从当前进度接着展开，不跳帧。
 */
private fun stackEnterJelly(
    start: Float,
    timing: PopupEnterTiming = PopupEnterDefaultTiming,
): FiniteAnimationSpec<Float> {
    val samples = stackEnterJellySamples(start, timing)
    return keyframes {
        durationMillis = samples.last().first
        samples.forEach { (millis, value) ->
            value at millis using LinearEasing
        }
    }
}

/** 进场上升段的阻尼比：与 PopupMotion 的果冻曲线一致（峰值过冲约 7%） */
private const val JellyEnterDampingRatio = 0.64f

/** 果冻曲线采样间隔：与 PopupMotion 一致，60Hz 下约 2 帧一个点、120Hz 下约 1 帧一个点 */
private const val JellySampleIntervalMillis = 8

/** [stackEnterJelly] 的采样表：上升段欠阻尼 spring 自然响应，回程段临界阻尼衰减 + smoothstep 终点修正 */
private fun stackEnterJellySamples(
    start: Float,
    timing: PopupEnterTiming,
): List<Pair<Int, Float>> {
    val zeta = JellyEnterDampingRatio.toDouble()
    val oscillation = sqrt(1.0 - zeta * zeta)
    // 峰值时刻反推上升段刚度：ωd = π / peak，过冲幅度只由 ζ 决定
    val peakSeconds = (timing.peakMillis / 1000.0).coerceAtLeast(0.001)
    val dampedOmega = PI / peakSeconds
    val omega = dampedOmega / oscillation
    val decay = zeta * omega
    val step = 1.0 - start
    val peakValue = 1.0 + step * exp(-PI * zeta / oscillation)
    val returnDeviation = peakValue - 1.0
    val returnSeconds = (timing.returnMillis / 1000.0).coerceAtLeast(0.001)
    val returnEndDecay = (1.0 + omega * returnSeconds) * exp(-omega * returnSeconds)

    fun rise(seconds: Double): Double =
        1.0 - step * exp(-decay * seconds) *
            (cos(dampedOmega * seconds) + (decay / dampedOmega) * sin(dampedOmega * seconds))

    fun settle(seconds: Double): Double {
        val x = omega * seconds
        val decayed = (1.0 + x) * exp(-x)
        val progress = (seconds / returnSeconds).coerceIn(0.0, 1.0)
        val endCorrection =
            returnEndDecay * (3.0 * progress * progress - 2.0 * progress * progress * progress)
        return 1.0 + returnDeviation * (decayed - endCorrection)
    }

    val total = timing.totalMillis.toLong()
    val samples = ArrayList<Pair<Int, Float>>((total / JellySampleIntervalMillis).toInt() + 2)
    var millis = 0L
    while (millis <= total) {
        val seconds = millis / 1000.0
        val value = if (seconds <= peakSeconds) rise(seconds) else settle(seconds - peakSeconds)
        samples += millis.toInt() to value.toFloat()
        millis += JellySampleIntervalMillis
    }
    if (samples.last().first.toLong() == total) {
        samples[samples.lastIndex] = total.toInt() to 1f
    } else {
        samples += total.toInt() to 1f
    }
    return samples
}

/**
 * 交替课程标题卡堆叠：顶部卡片固定在顶部、绘制在最上层；[cards] 数量 > 1 时底部垫一个
 * 与顶部卡同高同圆角、左右各内缩 30dp 的 `onPrimaryContainer` 垫片并支持点击展开 / 收起，
 * 无交替课程时保持单卡原样。
 *
 * 展开 / 收起由同一条进度驱动（展开走 [stackEnterJelly] 果冻曲线、收起走
 * [Motion.collapseSpring]，中途反向从当前进度继续）：容器布局高度在「顶部卡 + 垫片露出」
 * 与「全部卡片 + 卡间距」之间连续插值；其余卡片放进起点在顶部卡下缘的裁剪区，随进度从
 * 顶部卡背后依次向下滑出。进度只在 layout / graphicsLayer 阶段读取，不触发逐帧重组；
 * 裁剪只作用于额外卡片区域，顶部卡不被裁剪（按压放大时四边不被切平）。
 */
@Composable
private fun AlternateTitleStack(
    cards: List<AlternateCourseCard>,
    entry: CourseEntry,
    adjustment: CourseAdjustment?,
    schedule: Schedule,
    weekdays: Array<String>,
    notThisWeekLabel: String,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
) {
    val topCard = cards.firstOrNull() ?: return
    val stackable = cards.size > 1
    val extraCards = cards.drop(1)
    val progress = remember { Animatable(0f) }
    val progressState = remember(progress) { progress.asState() }
    val targetExpanded = expanded && stackable
    // 展开走 PopupMenuCard 同款果冻曲线（峰值 200ms + 回程 240ms），收起走 collapseSpring
    // （吸附阈值按进度比例压到极小，避免末帧高度跳变）；中途反向时 LaunchedEffect 重启、
    // 从当前进度接着播，不跳帧
    LaunchedEffect(targetExpanded) {
        if (targetExpanded) {
            if (progress.value != 1f) {
                progress.stop()
                progress.animateTo(
                    targetValue = 1f,
                    animationSpec = stackEnterJelly(progress.value),
                )
            }
        } else if (progress.value != 0f) {
            progress.animateTo(
                targetValue = 0f,
                animationSpec = Motion.collapseSpring(StackCollapseVisibilityThreshold),
            )
        }
    }
    val primaryColor = MaterialTheme.colorScheme.primary
    // 垫片色 10% 不透明度
    val spacerColor = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.1f)
    val topCardModifier = if (stackable) {
        Modifier.pressClickable(
            shape = SheetCardShape,
            shade = if (MaterialTheme.isDarkTheme) PressShade.Brighten else PressShade.Darken,
            role = Role.Button,
            onClick = onToggleExpanded,
        )
    } else {
        Modifier
    }
    Layout(
        modifier = Modifier.fillMaxWidth(),
        content = {
            // 垫片：z 序最底（与原卡同高同圆角，主体藏在顶部卡片背后、底部露出 6dp），
            // 展开初期淡出、收起末段淡入
            Box(
                modifier = Modifier
                    .graphicsLayer {
                        alpha = if (stackable) spacerAlpha(progressState.value) else 0f
                    }
                    .clip(SheetCardShape)
                    .background(spacerColor),
            )
            // 其余交替卡：起点在顶部卡下缘的裁剪区，随进度向下滑出（z 序在顶部卡之下）
            ExtraTitleCardsLayer(progress = progressState) {
                extraCards.forEach { card ->
                    key(card.course.id) {
                        CourseTitleInfoCard(
                            card = card,
                            entry = entry,
                            adjustment = adjustment,
                            schedule = schedule,
                            weekdays = weekdays,
                            notThisWeekLabel = notThisWeekLabel,
                            primaryColor = primaryColor,
                            markInactive = stackable,
                        )
                    }
                }
            }
            // 顶部卡片：始终固定在顶部、绘制层级最高；仅交替组 > 1 时可点
            CourseTitleInfoCard(
                card = topCard,
                entry = entry,
                adjustment = adjustment,
                schedule = schedule,
                weekdays = weekdays,
                notThisWeekLabel = notThisWeekLabel,
                primaryColor = primaryColor,
                markInactive = stackable,
                modifier = topCardModifier,
            )
        },
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val topPlaceable = measurables[2].measure(
            Constraints(
                minWidth = width,
                maxWidth = width,
                minHeight = 0,
                maxHeight = Constraints.Infinity,
            ),
        )
        // 垫片与原卡同高：测量放在顶部卡之后，直接取顶部卡实测高度
        val spacerWidth = (width - SpacerHorizontalInset.roundToPx() * 2).coerceAtLeast(0)
        val spacerPlaceable = measurables[0].measure(
            Constraints.fixed(spacerWidth, topPlaceable.height),
        )
        val extrasPlaceable = measurables[1].measure(
            Constraints(
                minWidth = width,
                maxWidth = width,
                minHeight = 0,
                maxHeight = Constraints.Infinity,
            ),
        )
        val p = if (stackable) progressState.value else 0f
        val exposedPx = if (stackable) SpacerExposedHeight.roundToPx() else 0
        // 收起态 = 顶部卡 + 垫片露出；展开态 = 顶部卡 + 展开增量（extras 裁剪区高度），
        // 两态随进度连续插值，下方内容平滑让位
        val containerHeight = (
            topPlaceable.height +
                exposedPx * (1f - p) +
                extrasPlaceable.height
            ).roundToInt().coerceAtLeast(0)
        layout(width, containerHeight) {
            spacerPlaceable.place(
                x = (width - spacerPlaceable.width) / 2,
                y = topPlaceable.height + SpacerExposedHeight.roundToPx() - spacerPlaceable.height,
            )
            extrasPlaceable.place(0, topPlaceable.height)
            topPlaceable.place(0, 0)
        }
    }
}

/**
 * 额外交替卡的裁剪层：自身高度 = 展开增量 × 进度（0 时高度 0、完全不可见），
 * 子卡按展开态的最终纵向位置排布（首张前留一个 [CardSectionSpacing]），每张卡的
 * translationY 从「完全藏在裁剪区上沿之上」随同一进度插值到 0，不单独跑弹簧。
 */
@Composable
private fun ExtraTitleCardsLayer(
    progress: State<Float>,
    content: @Composable () -> Unit,
) {
    Layout(
        modifier = Modifier
            .fillMaxWidth()
            .clipToBounds(),
        content = content,
    ) { measurables, constraints ->
        val width = constraints.maxWidth
        val cardConstraints = Constraints(
            minWidth = width,
            maxWidth = width,
            minHeight = 0,
            maxHeight = Constraints.Infinity,
        )
        val placeables = measurables.map { it.measure(cardConstraints) }
        val spacing = CardSectionSpacing.roundToPx()
        val tops = IntArray(placeables.size)
        var totalHeight = 0
        placeables.forEachIndexed { index, placeable ->
            // 首张额外卡前也留一个卡间距：totalHeight = 展开态总高 - 顶部卡高
            tops[index] = totalHeight + spacing
            totalHeight = tops[index] + placeable.height
        }
        val clipHeight = (totalHeight * progress.value).roundToInt().coerceAtLeast(0)
        layout(width, clipHeight) {
            placeables.forEachIndexed { index, placeable ->
                val top = tops[index]
                val cardHeight = placeable.height
                placeable.placeWithLayer(0, top) {
                    translationY = -(1f - progress.value) * (top + cardHeight)
                }
            }
        }
    }
}

/** 单张交替课程标题卡：各自课程名 + 各自位置信息，非本周项在描述开头以 Primary 色标「非本周」 */
@Composable
private fun CourseTitleInfoCard(
    card: AlternateCourseCard,
    entry: CourseEntry,
    adjustment: CourseAdjustment?,
    schedule: Schedule,
    weekdays: Array<String>,
    notThisWeekLabel: String,
    primaryColor: Color,
    markInactive: Boolean,
    modifier: Modifier = Modifier,
) {
    val course = card.course
    // 调课卡进入时只有 entry 自身沿用调课目标位置，其余交替卡显示各自原位置
    val cardAdjustment = if (course.id == entry.id) adjustment else null
    val day = cardAdjustment?.toDayOfWeek ?: course.dayOfWeek
    val start = cardAdjustment?.toStartSlot ?: course.startSlot
    val span = cardAdjustment?.toSpan ?: course.span
    val end = start + span - 1
    val weekdayName = weekdays[(day - 1).coerceIn(weekdays.indices)]
    val slotLabel = if (span == 1) {
        stringResource(R.string.slot_format, start)
    } else {
        stringResource(R.string.slot_range_format, start, end)
    }
    val slots = schedule.slots
    val startDef = slots[(start - 1).coerceIn(slots.indices)]
    val endDef = slots[(end - 1).coerceIn(slots.indices)]
    val timeRange = stringResource(R.string.time_range_format, startDef.startTime, endDef.endTime)
    val inactive = markInactive && !card.activeThisWeek
    val infos = buildList {
        if (inactive) add(notThisWeekLabel)
        add(weekdayName)
        add(slotLabel)
        add(timeRange)
    }
    TitleInfoCard(
        title = course.name,
        infos = infos,
        // 只给第 0 项「非本周」着色，其余项与分隔符沿用 secondaryText
        infoColors = if (inactive) listOf(primaryColor) else emptyList(),
        modifier = modifier,
    )
}
