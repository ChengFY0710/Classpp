package com.fangyi.classpp.ui.note

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.alarm.AlarmClockPlanner
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.TimeText
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoAttachment
import com.fangyi.classpp.data.model.TodoTimeKind
import com.fangyi.classpp.data.currentOccurrence
import com.fangyi.classpp.data.withOccurrenceDeadline
import com.fangyi.classpp.ui.LocalToday
import com.fangyi.freshui.component.BackHandlerHidesKeyboard
import com.fangyi.freshui.component.BottomTextFieldCard
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.MenuGravity
import com.fangyi.freshui.component.MenuPlacement
import com.fangyi.freshui.component.NoteCard
import com.fangyi.freshui.component.NoteCardSwipe
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SettingsCardwithIcon
import com.fangyi.freshui.component.SettingsCardwithIconItem
import com.fangyi.freshui.component.SheetInfoCard
import com.fangyi.freshui.component.SheetInfoEntry
import com.fangyi.freshui.component.SheetPill
import com.fangyi.freshui.component.SheetPillRow
import com.fangyi.freshui.component.SheetTextArea
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.component.SwipeAction
import com.fangyi.freshui.component.SwipeCoordinator
import com.fangyi.freshui.component.rememberPopupActionGate
import com.fangyi.classpp.ui.components.customRuleText
import com.fangyi.classpp.ui.components.endConditionText
import com.fangyi.classpp.ui.components.flagColor
import com.fangyi.classpp.ui.components.flagLabel
import com.fangyi.classpp.ui.components.labelText
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.NoteCardShape
import com.fangyi.freshui.theme.RowCardPaddingHorizontal
import com.fangyi.freshui.theme.RowCardPaddingVertical
import com.fangyi.freshui.theme.SheetFieldHeight
import com.fangyi.freshui.theme.SheetSectionSpacingBetween
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState

/** 标题行「更多」按钮边长：与 detailTitle 行高（28sp）等高，顶对齐下视觉居中于标题首行 */
private val TitleMoreIconSize = 28.dp

/** 标题与「更多」按钮的间距 */
private val TitleMoreSpacing = 12.dp

/** 更多菜单卡顶缘与按钮底缘的间距（同 TodoTopBar 排序菜单节奏） */
private val TitleMenuGap = 12.dp

/**
 * 待办详情浮层：点待办卡弹出，结构对标 [com.fangyi.classpp.ui.schedule.CourseDetailSheet]——
 * 正文为待办标题、标题下方的标签行（[SheetPill] 胶囊：几何与字排同课程详情的
 * [com.fangyi.classpp.ui.components.SheetInfoPillRow] 信息胶囊，配色取传入的标签色、
 * 与列表卡同源；空标签不渲染）、四行只读信息
 * （[SheetInfoCard]：截止日期 / 紧急程度 / 待办时间 / 待办地点，四行常显，
 * 空值显灰「无」）、备注输入（[SheetTextArea]）、「步骤」分组（列表走 [NoteCard]
 * 右侧勾选框、支持向右滑呼出删除动作卡（双阈值手势见
 * [com.fangyi.freshui.component.NoteCardSwipeLayer]），其下是等高的
 * 「添加步骤」行卡 [AddItemCard]）、条件渲染的
 * 「重复」分组（[SheetInfoCard] 只读信息行：
 * 重复类型 /（自定义时）重复规则 / 结束，其下一张 [SettingsCard] 的「完成情况」导航行
 * 唤起 [TodoCompletionSheet]——逐日完成状态日历 + 完成率/次数卡）、带标题的「更多信息」
 * 分组（[SheetInfoCard] 时刻戳：分组、创建时间常显、完成时间仅已完成时渲染）与最后的
 * 「附件」分组（[SettingsCardwithIcon] 多行卡：
 * 点击交宿主用系统 App 打开（同步附件未下载时先下载再打开）、**本机附件**长按弹
 * 「删除附件」菜单（同步附件不可删除，下次同步会恢复），其下是等高的「添加附件」行卡
 * [AddItemCard]——与添加步骤同款，点击拉起系统文件选择器多选）。
 *
 * 信息行行首各带 24dp onSurface 图标（[InfoRowIcon]），值色两处按紧急度取色、与
 * 列表卡同源：截止值走 [deadlineColor]（剩 2 天黄 / 1 天橙 / 当天及逾期红 / 其余 primary）、
 * 紧急程度走 [flagColor]（非常紧急红 / 很紧急橙 / 紧急黄 / 不紧急绿 / 无档灰）；
 * 时间与地点保持默认 primary。
 *
 * 正文按浮层内容规范排版：标题行、标签行、信息卡与备注同收进一个无题 [CardSection]
 * （组内走 CardSection 默认节奏）；顶层块间距走 [SheetSectionSpacingBetween]。
 *
 * 顶栏左「编辑」右「关闭」：编辑把**最新快照**（备注 trim 后、可尚未落盘）经 [onEdit] 交回调用方，
 * 据此打开编辑待办浮层（叠在本浮层之上，本浮层保持打开）；备注在任意关闭路径
 * （关闭胶囊 / 系统返回 / 下拉 / 点遮罩）先经 [onNoteSave] 落盘再关，输入不丢；
 * 调用方负责实际持久化与去重。
 *
 * 浮层框架是 [OverlaySheet]：两段式关闭（visible / onDismissed）；键盘避让走默认的
 * ContentScroll（备注聚焦时内容滚动让位）。
 */
@Composable
internal fun TodoDetailSheet(
    visible: Boolean,
    todo: Todo,
    // 标签配色表（标签名 → 颜色，与列表卡 NoteCard 同源同表）：标签行胶囊据此着色，
    // 缺席的名字回落主题 Primary
    tagColors: Map<String, Color> = emptyMap(),
    // 所点条目的分期日期（重复待办的逐期卡带入）：「下一次重复开始前」的截止行按它折算出
    // 该条目的具体截止（见 [withOccurrenceDeadline]）；非重复待办或无逐期上下文传 null，
    // 按首期（锚日期）折算
    occurrenceDate: IsoDate? = null,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    onNoteSave: (String) -> Unit,
    onEdit: (Todo) -> Unit,
    // 新增一条步骤（标题已 trim、非空）；勾选/取消一条步骤——两者都由宿主落库，
    // 失败 Toast 也由宿主提示
    onStepAdd: (String) -> Unit,
    onStepToggle: (String, Boolean) -> Unit,
    // 侧滑删除一条步骤（展开后再拖到完全变色松手才执行，无确认框）；由宿主落库、失败 Toast
    onStepDelete: (stepId: String) -> Unit,
    // 添加附件：系统文件选择器多选后交回 URI 列表，由宿主复制进私有目录并落库
    onAttachmentsAdd: (List<Uri>) -> Unit,
    // 点击一条附件：本机附件直接打开；同步附件先按需下载再打开，失败 Toast
    onAttachmentOpen: (TodoAttachment) -> Unit,
    // 长按附件行菜单「删除附件」：宿主落库并从私有目录删除文件
    onAttachmentDelete: (attachmentId: String) -> Unit,
    // 完成情况浮层里点绿/红球切换某一期的完成状态（true = 补完成、false = 取消完成）；
    // 由宿主落库（repository.setOccurrenceCompleted），失败 Toast
    onOccurrenceCompletedChange: (date: IsoDate, completed: Boolean) -> Unit,
    // 开关置顶（true = 置顶、false = 取消置顶）；落库后列表卡移入/移出「已置顶」组、
    // 本层菜单文案随传入的 todo 自动回流，失败 Toast 由宿主提示
    onPinToggle: (Boolean) -> Unit,
    // 开关列表卡倒计时（true = 开启）；落库后本层菜单文案随传入的 todo 自动回流
    onCountdownToggle: (Boolean) -> Unit,
    // 归档本待办（移入「已归档」特殊分组页，归档后本浮层由宿主反查落空自动收起）；
    // 权限外的持久化与失败 Toast 均由宿主编排
    onArchive: () -> Unit,
    // 把本待办写入系统日历（权限请求/账户选择/写入与 Toast 均由宿主编排）；所有待办
    // 都可写入（没有日期时落在截止日期、再退到当天），本回调在可点时总会被触发
    onAddToCalendar: () -> Unit,
    // 「添加到闹钟」（更多菜单项）：把待办映射为系统时钟的一次性闹钟（截止时刻优先、
    // 回退待办开始时刻，见 AlarmClockPlanner）；Intent 启动与 Toast 由宿主经
    // rememberAddToAlarm 编排。无时刻或已完成的待办菜单项置灰，本回调不会被触发
    onAddToAlarm: () -> Unit,
    // 当前视图是否提供倒计时开关：收集箱卡不渲染倒计时（TodoInboxCard 组件口径），
    // 从收集箱打开的详情传 false 把「开启倒计时」整体置灰（开关无可视反馈）
    countdownAvailable: Boolean = true,
    // 当前宿主是否具备「添加到日历」的编排上下文（权限/账户选择/写入）：AI 对话浮层
    // 等没有日历流程的宿主传 false，菜单项置灰，避免可点却无任何反应
    calendarAvailable: Boolean = true,
    // 被编辑浮层盖住：本层缩小后退（透传 OverlaySheet 的分层动效）
    covered: Boolean = false,
) {
    // 备注本地态：键在待办 id + 仓库 note 上——换目标重建时初值跟着换；编辑浮层改了备注
    // 并确认（仓库 note 变化）也触发重初始化，否则残留旧值会在关闭时把新值覆盖回去。
    // 打字不回流仓库（值未变不重置）；落盘后回流同值同样不重置
    var note by rememberSaveable(todo.id, todo.note) { mutableStateOf(todo.note) }
    // 新增步骤弹卡的草稿与两段式挂载（同 TodoGroupsSheet 的命名卡）：挂载与可见性分离，
    // 打开时清草稿；确认即关、由宿主落库
    var stepDraft by remember { mutableStateOf("") }
    var stepRequested by remember { mutableStateOf(false) }
    var stepMounted by remember { mutableStateOf(false) }
    // 附件长按菜单：目标（附件快照 + 行窗口坐标锚点）与展开态
    var attachmentMenuTarget by remember { mutableStateOf<AttachmentMenuTarget?>(null) }
    var attachmentMenuVisible by remember { mutableStateOf(false) }
    // 系统文件选择器（多选）：结果 URI 列表交宿主复制进私有目录并落库；取消时列表为空
    val attachmentPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments(),
    ) { uris ->
        if (uris.isNotEmpty()) onAttachmentsAdd(uris)
    }
    // 完成情况浮层的两段式挂载（同步骤弹卡）：requested = 可见请求，mounted 在退场播完
    // 前保持内容在场；打开时详情缩小后退（covered 见 OverlaySheet 参数）
    var completionRequested by remember { mutableStateOf(false) }
    var completionMounted by remember { mutableStateOf(false) }
    // 标题行更多菜单的展开态；倒计时开关是持久化状态（Todo.countdown），这里只读不存
    var moreExpanded by remember { mutableStateOf(false) }
    // haze 采样源：自建后同时交给本浮层容器（顶栏磨砂）与叠在其上的输入弹卡
    // （弹卡背景模糊）——两者必须同一个实例，否则弹卡按默认平底渲染（见 BottomTextFieldCard KDoc）
    val sheetHazeState = rememberHazeState()
    val closeWithSave = {
        onNoteSave(note.trim())
        onDismiss()
    }
    // 系统返回 = 收起浮层而非退出 app；与关闭/下拉同走 closeWithSave，备注照常先落盘。
    // 键盘在场时返回键只收键盘（避免把输入中的备注直接落盘关层）。
    // enabled 跟 visible：出场动画期间不再拦截（visible 已 false，重复提交被挡在门外）
    BackHandlerHidesKeyboard(enabled = visible, onBack = closeWithSave)
    // 步骤侧滑互斥协调器：同一时刻至多一张步骤卡展开。其 BackHandler 注册在上面的浮层
    // 出口之后（后注册者优先，同项目分层出口约定）——展开态下系统返回先收起卡片，
    // 无展开卡才轮到关浮层
    val stepSwipeCoordinator = remember { SwipeCoordinator() }
    SwipeCollapseBackHandler(stepSwipeCoordinator)
    // 点「编辑」先收键盘：详情还挂在编辑浮层下层，焦点不清会把键盘带进编辑表单
    val focusManager = LocalFocusManager.current

    OverlaySheet(
        title = stringResource(R.string.todo_detail_title),
        confirmLabel = stringResource(R.string.detail_edit),
        confirmIcon = FreshIcons.CircleEdit,
        onConfirm = {
            focusManager.clearFocus()
            onEdit(todo.copy(note = note.trim()))
        },
        rightAction = SheetTopAction(
            label = stringResource(R.string.detail_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = closeWithSave,
        ),
        onDismiss = closeWithSave,
        visible = visible,
        // 编辑浮层、步骤弹卡或完成情况浮层盖上来时本层缩小后退（透传 OverlaySheet 的分层
        // 动效）；弹卡用可见请求态——退场时与上层收场同帧反向恢复
        covered = covered || stepRequested || completionRequested,
        onDismissed = onDismissed,
        // 采样源交给容器（见 sheetHazeState 声明处）：顶栏磨砂与叠层弹卡的背景模糊同源
        hazeState = sheetHazeState,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SheetSectionSpacingBetween)) {
            // 空值占位灰字「无」（同截止入口行的未设态文案），下方信息卡与「更多信息」分组共用；
            // 「今天」在组合期取一次：下面 [listOfNotNull] 的 let 不是组合上下文，值先落地
            val noneText = stringResource(R.string.deadline_card_none)
            val today = LocalToday
            // 标题行、标签行、四行信息卡与备注输入收进同一个无题 CardSection：标题与标签
            // 不再是裸元素，组内间距统一走 CardSection 默认节奏（10dp）
            CardSection {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp),
                    // 顶对齐：标题换行长高时「更多」按钮钉在首行右侧不动
                    //（按钮 28dp = detailTitle 行高，首行内视觉居中）
                    verticalAlignment = Alignment.Top,
                ) {
                    Text(
                        text = todo.name,
                        style = FreshTextTokens.detailTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                        // 避让按钮：占满剩余宽度，过长自动换行
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(TitleMoreSpacing))
                    // 菜单锚点：弹层挂在按钮的 Box 内，锚点窗口坐标即按钮窗口坐标（PopupMenuPopup 约定）
                    Box {
                        Icon(
                            imageVector = FreshIcons.MoreCircle,
                            contentDescription = stringResource(R.string.cd_todo_more),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(TitleMoreIconSize)
                                .pressClickable(CircleShape, onClick = { moreExpanded = true }),
                        )
                        TitleMoreMenu(
                            expanded = moreExpanded,
                            onDismiss = { moreExpanded = false },
                            hazeState = sheetHazeState,
                            // 所有待办都可添加到日历（没有待办日期时落在截止日期、再退到当天，
                            // 见 CalendarEventPlanner）；宿主没有日历编排上下文
                            // （calendarAvailable = false）时置灰
                            calendarEnabled = calendarAvailable,
                            onAddToCalendar = onAddToCalendar,
                            // 有截止时刻（优先）或待办开始时刻、且未完成时可点：系统闹钟只取
                            // 「时:分」，具体日期不参与映射（见 AlarmClockPlanner）
                            alarmEnabled = !todo.completed &&
                                AlarmClockPlanner.minuteOf(todo) != null,
                            onAddToAlarm = onAddToAlarm,
                            pinned = todo.pinned,
                            onPinToggle = onPinToggle,
                            // 无截止日期、已标记完成或当前视图不显示倒计时（收集箱）：倒计时
                            // 项置灰不可点（无截止时仓库不变式也保证开关必为 false；完成后仅
                            // 禁用入口，开关值原样保留，取消完成即恢复可点）
                            countdownEnabled = countdownAvailable &&
                                todo.deadlineDate != null && !todo.completed,
                            countdownOn = todo.countdown,
                            onCountdownToggle = onCountdownToggle,
                            onArchive = onArchive,
                        )
                    }
                }
                if (todo.tags.isNotEmpty()) {
                    // 标签色与列表卡同源（tagColors 缺席的名字回落主题 Primary）；胶囊几何走浮层
                    // 信息行同款 [SheetPillRow] / [SheetPill]——与课程详情标题下的胶囊严格同形
                    //（全圆角、12/8 内距、14sp 字排、10dp 间距），只有配色换成 NoteCard 的
                    // 标签色（10% 底 + 标签色文字）
                    val fallbackTagColor = MaterialTheme.colorScheme.primary
                    SheetPillRow {
                        todo.tags.forEach { tag ->
                            val color = tagColors[tag] ?: fallbackTagColor
                            SheetPill(
                                text = tag,
                                containerColor = color.copy(alpha = 0.1f),
                                contentColor = color,
                            )
                        }
                    }
                }
                // 四行常显：截止日期与紧急程度是结构化字段（未设也占位），时间/地点同理——
                // 值一律右对齐走 fieldValue，空值占位灰字「无」（noneText 见上方共用声明）；
                // 行首图标同 NoteCard 属性行（闹钟/旗/时钟/定位针），尺寸与着色见 [InfoRowIcon]
                // 截止行的展示视图：随重复的待办按所点条目的分期折算出该条目的具体截止
                // （下一期开始前 N 天，见 [withOccurrenceDeadline]）；无逐期上下文（AI 对话
                // 浮层）按当前期折算（与列表滚动卡、AI 工具同口径，不按锚日期折出早已过期的
                // 首期截止）；值与色同源都取折算视图，存储的载体截止不外显
                val deadlineView = remember(todo, occurrenceDate, today) {
                    val anchor = todo.dates.minByOrNull { it.epochDay }
                    when {
                        anchor == null -> todo
                        occurrenceDate != null -> todo.withOccurrenceDeadline(anchor, occurrenceDate)
                        else -> todo.currentOccurrence(today)
                            ?.let { todo.withOccurrenceDeadline(anchor, it) }
                            ?: todo
                    }
                }
                SheetInfoCard(
                    entries = listOf(
                        SheetInfoEntry(
                            label = stringResource(R.string.deadline_card_label),
                            value = deadlineView.deadlineText() ?: noneText,
                            icon = { InfoRowIcon(FreshIcons.ClockAlarm) },
                            // 截止值色与列表卡同源（[deadlineColor]）：离截止越近越急
                            valueColor = deadlineView.deadlineColor(),
                        ),
                        SheetInfoEntry(
                            label = stringResource(R.string.sort_urgency),
                            value = todo.urgency.flagLabel(),
                            icon = { InfoRowIcon(FreshIcons.FlagRegular) },
                            // 档位色与旗标同源（[flagColor]）：红/橙/黄/绿，无档显灰
                            valueColor = todo.urgency.flagColor(),
                        ),
                        SheetInfoEntry(
                            label = stringResource(R.string.todo_detail_time_label),
                            // 重复待办有所点期次时只显示该期（与所点列表卡一致），否则显示存储日期
                            value = todo.scheduledText(occurrenceDate) ?: noneText,
                            icon = { InfoRowIcon(FreshIcons.Clock) },
                        ),
                        SheetInfoEntry(
                            label = stringResource(R.string.todo_location_label),
                            value = todo.location.ifBlank { noneText },
                            icon = { InfoRowIcon(FreshIcons.Location) },
                        ),
                    ),
                )
                SheetTextArea(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = stringResource(R.string.detail_note_ph),
                )
            }
            // 步骤：列表走 NoteCard（右侧勾选框、完成态划线置灰；支持向右滑呼出删除——
            // 双阈值手势见 [NoteCardSwipeLayer]，[stepSwipeCoordinator] 保证单卡展开、
            // 展开态按系统返回先收起），其下是等高的「添加步骤」行卡；步骤为空时只有按钮卡
            CardSection(title = stringResource(R.string.todo_section_steps)) {
                todo.steps.forEach { step ->
                    NoteCard(
                        title = step.title,
                        completed = step.done,
                        // 卡片本身静态（不传 onClick）：勾选框是唯一交互位
                        onCheckedChange = { onStepToggle(step.id, it) },
                        // 侧滑只配删除侧（向右滑呼出，error 红，展开后再拖满色松手即删）；
                        // pin 传 null——向左方向不可拖出
                        swipe = NoteCardSwipe(
                            key = step.id,
                            coordinator = stepSwipeCoordinator,
                            delete = SwipeAction(
                                icon = FreshIcons.Delete,
                                tint = MaterialTheme.colorScheme.error,
                                activeColor = MaterialTheme.colorScheme.error,
                                onActiveColor = MaterialTheme.colorScheme.onError,
                                contentDescription = stringResource(R.string.todo_swipe_delete),
                                onAction = { onStepDelete(step.id) },
                            ),
                            pin = null,
                        ),
                    )
                }
                AddItemCard(
                    label = stringResource(R.string.todo_step_add),
                    onClick = {
                        stepDraft = ""
                        stepMounted = true
                        stepRequested = true
                    },
                )
            }
            // 重复：仅设置过重复的待办显示（重复待办 = 一组截止日期不同的虚拟独立待办，
            // 统计按 repeat 规则展开的应完成日期序列计）——信息卡（只读行：类型 / 自定义时
            // 的完整策略 / 结束）+ 完成情况入口卡；逐日状态与计数在完成情况浮层里看
            if (todo.repeat.type != RepeatType.None) {
                val repeatTypeText = todo.repeat.type.labelText()
                val repeatRuleText = todo.repeat.customRuleText()
                val repeatEndText = todo.repeat.endConditionText()
                val repeatTypeLabel = stringResource(R.string.todo_detail_repeat_type)
                val repeatRuleLabel = stringResource(R.string.todo_detail_repeat_rule)
                val repeatEndLabel = stringResource(R.string.repeat_end_title)
                CardSection(title = stringResource(R.string.todo_section_repeat)) {
                    // 原信息展示沿用 SheetInfoCard：label 左、值右（fieldValue 角色色）
                    SheetInfoCard(
                        entries = buildList {
                            add(SheetInfoEntry(label = repeatTypeLabel, value = repeatTypeText))
                            // 自定义档位追加完整策略（每N单位 + 方格标记）；预设档位不出现该行
                            if (repeatRuleText != null) {
                                add(SheetInfoEntry(label = repeatRuleLabel, value = repeatRuleText))
                            }
                            add(SheetInfoEntry(label = repeatEndLabel, value = repeatEndText))
                        },
                    )
                    // 完成情况入口：SettingsCard 导航行（尾部蓝色箭头）
                    SettingsCard(
                        items = listOf(
                            SettingsCardItem.Nav(
                                label = stringResource(R.string.todo_detail_completion),
                                onClick = {
                                    completionMounted = true
                                    completionRequested = true
                                },
                            ),
                        ),
                    )
                }
            }
            // 更多信息：分组 + 只读时刻戳，无图标槽；值色固定 Primary（不传 valueColor 即默认）
            CardSection(title = stringResource(R.string.todo_section_more_info)) {
                SheetInfoCard(
                    entries = listOfNotNull(
                        // 分组：group 即分组名，null（未分组）显既有「未分组」文案
                        SheetInfoEntry(
                            label = stringResource(R.string.todo_detail_group_label),
                            value = todo.group ?: stringResource(R.string.todo_group_ungrouped),
                        ),
                        SheetInfoEntry(
                            label = stringResource(R.string.todo_created_label),
                            // 旧数据文件缺 createdAt 时仓库尚未补齐（0）：仍占位显「无」，不显 1970 假数据
                            value = if (todo.createdAtMillis == 0L) {
                                noneText
                            } else {
                                epochMillisText(todo.createdAtMillis, today)
                            },
                        ),
                        // 完成时间：仓库不变式保证未完成时 completedAtMillis 为 null，此行随之不渲染
                        todo.completedAtMillis?.let { millis ->
                            SheetInfoEntry(
                                label = stringResource(R.string.todo_completed_label),
                                value = epochMillisText(millis, today),
                            )
                        },
                    ),
                )
            }
            // 附件：多行卡走 SettingsCardwithIcon（本机附件点击打开、长按弹删除菜单；
            // 同步附件点击才下载再打开、不提供删除），其下是与「添加步骤」同款的添加行卡；
            // 附件为空时只渲染按钮卡
            CardSection(title = stringResource(R.string.todo_section_attachments)) {
                if (todo.attachments.isNotEmpty()) {
                    SettingsCardwithIcon(
                        items = todo.attachments.map { attachment ->
                            SettingsCardwithIconItem(
                                icon = todoAttachmentIcon(attachment),
                                label = attachment.name,
                                onClick = { onAttachmentOpen(attachment) },
                                // 同步附件只允许点击下载/打开，不长按删除（下次同步会重新出现）
                                onLongClick = if (attachment.remoteUrl == null) {
                                    { anchor ->
                                        attachmentMenuTarget = AttachmentMenuTarget(attachment, anchor)
                                        attachmentMenuVisible = true
                                    }
                                } else {
                                    null
                                },
                            )
                        },
                    )
                }
                AddItemCard(
                    label = stringResource(R.string.todo_attachment_add),
                    onClick = { attachmentPicker.launch(arrayOf("*/*")) },
                )
            }
        }
    }
    // 附件长按菜单：锚定为被长按的行，删除是破坏性动作。删除会重写本浮层内容列
    //（被采样源），与标题「更多」菜单同规——经 PopupActionGate 延后到退场播完再执行，
    // 弹层退场期间保持活采样毛玻璃
    attachmentMenuTarget?.let { target ->
        val rewriteGate = rememberPopupActionGate()
        PopupMenuPopup(
            expanded = attachmentMenuVisible,
            onDismiss = { attachmentMenuVisible = false },
            sections = listOf(
                PopupMenuSection(
                    items = listOf(
                        PopupMenuItem(
                            label = stringResource(R.string.todo_attachment_delete),
                            icon = FreshIcons.Delete,
                            destructive = true,
                            onClick = {
                                attachmentMenuVisible = false
                                rewriteGate.defer { onAttachmentDelete(target.attachment.id) }
                            },
                        ),
                    ),
                ),
            ),
            placement = MenuPlacement(gravity = MenuGravity.BottomStart, gap = 8.dp),
            anchor = target.anchor,
            hazeState = sheetHazeState,
            onExitFinished = {
                rewriteGate.flush()
                attachmentMenuTarget = null
            },
        )
    }
    // 新增步骤弹卡（[BottomTextFieldCard]）：组合在浮层之后（画到浮层之上），返回键/遮罩/
    // 键盘让位由弹卡框架接管；确认即关并交宿主落库，空名时确认钮置灰
    if (stepMounted) {
        BottomTextFieldCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = stepRequested,
            onDismiss = { stepRequested = false },
            onDismissed = { stepMounted = false },
            title = stringResource(R.string.todo_step_add),
            placeholder = stringResource(R.string.todo_step_create_hint),
            value = stepDraft,
            onValueChange = { stepDraft = it },
            confirmEnabled = stepDraft.isNotBlank(),
            // 卡片磨砂：采样源同本浮层顶栏（见 sheetHazeState 声明处）
            hazeState = sheetHazeState,
            onConfirm = {
                stepRequested = false
                onStepAdd(stepDraft.trim())
            },
        )
    }
    // 完成情况浮层：画在本浮层之后（组合顺序即绘制顺序），叠在详情之上；本层 covered
    // 同步缩小后退。纯展示浮层，关闭只请求、播完退场才卸载（两段式）
    if (completionMounted) {
        TodoCompletionSheet(
            visible = completionRequested,
            todo = todo,
            onOccurrenceCompletedChange = onOccurrenceCompletedChange,
            onDismiss = { completionRequested = false },
            onDismissed = { completionMounted = false },
        )
    }
}

/**
 * 步骤侧滑展开态的系统返回拦截：读取 [SwipeCoordinator.activeKey] 收进独立的小组合作用域，
 * 任一卡片起滑/收起只重组本节点，不再牵动整个详情浮层（同 TodoScreen 的
 * SwipeCollapseBackHandler）。
 */
@Composable
private fun SwipeCollapseBackHandler(coordinator: SwipeCoordinator) {
    BackHandler(enabled = coordinator.activeKey != null) {
        coordinator.activeKey = null
    }
}

/**
 * 标题行「更多」菜单（本文件私有）：[PopupMenuPopup] 共享弹层宿主——投影留白、安全区
 * 钳位、自动翻转与 scale/alpha 进出场由宿主处理；卡片右缘对齐锚点（按钮）右缘、顶缘与
 * 按钮底缘留 [TitleMenuGap]，下方放不下时自动翻到按钮上方；生长锚点按最终落位反推。
 *
 * 条目：添加到日历（[calendarEnabled] = false 即宿主没有日历编排上下文时置灰不可点；
 * 可时点按交 [onAddToCalendar] 由宿主写入系统日历，流程见 CalendarAddFlow——待办页与日程页
 * 两个详情浮层共用同一套）；添加到闹钟（[alarmEnabled] = false 即无截止时刻/待办开始时刻
 * 或该待办已标记完成时置灰不可点；可时点按交 [onAddToAlarm]，由宿主经 rememberAddToAlarm
 * 写入系统时钟的一次性闹钟——静默添加、不设重复星期）。以上两项与下方操作之间画分割线
 *（第二分组 `showDivider = true`）。置顶：随传入的 [pinned] 在「置顶/取消置顶」间切换
 *（状态源 = `Todo.pinned`，不在本组件内留存），点按把新值交 [onPinToggle] 落库；倒计时在
 * [countdownEnabled] 为 false（无截止日期、该待办已标记完成，或当前视图不显示倒计时）
 * 时置灰不可点（`freshColors.negative`）、可点时点按把新开关值交 [onCountdownToggle]
 * 落库；文案：置灰时恒显「开启倒计时」（不暴露「关闭」误导用户以为还能操作），
 * 可点时随传入的 [countdownOn] 在「开启/关闭倒计时」间切换（状态源 = `Todo.countdown`，
 * 不在本组件内留存）；归档（恒可点，详情只可能被活跃待办打开）点按交 [onArchive]
 * 由宿主落库——待办移入「已归档」特殊分组页，本浮层随宿主反查落空自动收起。
 */
@Composable
private fun TitleMoreMenu(
    expanded: Boolean,
    onDismiss: () -> Unit,
    hazeState: HazeState,
    calendarEnabled: Boolean,
    onAddToCalendar: () -> Unit,
    alarmEnabled: Boolean,
    onAddToAlarm: () -> Unit,
    pinned: Boolean,
    onPinToggle: (Boolean) -> Unit,
    countdownEnabled: Boolean,
    countdownOn: Boolean,
    onCountdownToggle: (Boolean) -> Unit,
    onArchive: () -> Unit,
) {
    // 置顶/日历/倒计时/归档四项动作都随落库重写本浮层采样源（置顶让列表卡片移入/移出
    //「已置顶」组并改写菜单文案、日历事件落待办、倒计时标签显隐、归档让详情与列表条目
    // 消失），菜单退场活采样期间不可撞：延后到退场播完（PopupActionGate，机制见
    // PopupMenuPopup KDoc）。「添加到闹钟」只拉起外部时钟应用、不改写采样源，收起菜单后
    // 直接执行
    val rewriteGate = rememberPopupActionGate()
    PopupMenuPopup(
        expanded = expanded,
        onDismiss = onDismiss,
        // 菜单卡的背景模糊与本浮层的顶栏磨砂同源（见 sheetHazeState 声明处）
        hazeState = hazeState,
        onExitFinished = { rewriteGate.flush() },
        sections = listOf(
            PopupMenuSection(
                items = listOf(
                    PopupMenuItem(
                        label = stringResource(R.string.todo_menu_add_to_calendar),
                        icon = FreshIcons.CalendarRegular,
                        // 所有待办都可添加到日历；置灰仅由宿主是否具备日历编排上下文决定
                        enabled = calendarEnabled,
                        onClick = {
                            onDismiss()
                            rewriteGate.defer(onAddToCalendar)
                        },
                    ),
                    // 添加到闹钟：按截止时刻（优先）或待办开始时刻写入系统时钟的一次性
                    // 闹钟；无时刻或已完成时置灰。拉起外部时钟应用不改写本浮层采样源，
                    // 收起菜单后直接执行，不走 rewriteGate
                    PopupMenuItem(
                        label = stringResource(R.string.todo_menu_add_to_alarm),
                        icon = FreshIcons.ClockAlarm,
                        enabled = alarmEnabled,
                        onClick = {
                            onDismiss()
                            onAddToAlarm()
                        },
                    ),
                ),
            ),
            // 置顶与倒计时紧随分割线之后；归档为 destructive，自动在其前再补一条分割线
            PopupMenuSection(
                showDivider = true,
                items = listOf(
                    // 置顶：文案与图标随 todo.pinned 在「置顶/取消置顶」间切换；详情只可能
                    // 被活跃待办打开，恒可点（重复待办整系列一并置顶，单模型字段语义同归档）
                    PopupMenuItem(
                        label = stringResource(
                            if (pinned) R.string.todo_menu_unpin else R.string.todo_menu_pin,
                        ),
                        icon = if (pinned) FreshIcons.PinOff else FreshIcons.Pin,
                        onClick = {
                            onDismiss()
                            // 交宿主落库（列表卡移入/移出「已置顶」组）；本层文案随回流切换
                            rewriteGate.defer { onPinToggle(!pinned) }
                        },
                    ),
                    PopupMenuItem(
                        // 置灰时恒显「开启倒计时」（同完成态：不暴露「关闭」误导用户以为
                        // 还能操作）；可点时随开关在「开启/关闭倒计时」间切换
                        label = stringResource(
                            if (countdownEnabled && countdownOn) {
                                R.string.todo_menu_countdown_stop
                            } else {
                                R.string.todo_menu_countdown_start
                            },
                        ),
                        icon = FreshIcons.HourglassHalf,
                        enabled = countdownEnabled,
                        onClick = {
                            onDismiss()
                            // 交宿主落库（列表卡随即显示/收起剩余天数）；本层文案随回流切换
                            rewriteGate.defer { onCountdownToggle(!countdownOn) }
                        },
                    ),
                    // 归档：把待办移入「已归档」特殊分组页（纯标记隐藏，详情随宿主反查落空
                    // 自动收起，同删除后详情的收场路径）；重复待办整系列一并归档
                    //（单模型字段语义，同删除/置顶），无置灰态——详情只可能被活跃待办打开。
                    // destructive：error 色 + 自动与常规项用分割线隔离（B6）
                    PopupMenuItem(
                        label = stringResource(R.string.todo_menu_archive),
                        icon = FreshIcons.Archive,
                        destructive = true,
                        onClick = {
                            onDismiss()
                            rewriteGate.defer(onArchive)
                        },
                    ),
                ),
            ),
        ),
        placement = MenuPlacement(
            gravity = MenuGravity.BottomEnd,
            gap = TitleMenuGap,
        ),
    )
}

/**
 * 「添加步骤 / 添加附件」行卡（本文件私有）：白底 + [NoteCardShape]（与步骤卡同形），
 * 行高下限同步骤卡（[SheetFieldHeight]），内容居中——primary 着色的 ic_add_circle
 * 24dp 与文案（[freshTextStyles] 的 fieldValue），两者间距 12dp。
 */
@Composable
private fun AddItemCard(label: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = SheetFieldHeight)
            .clip(NoteCardShape)
            .background(MaterialTheme.colorScheme.surface)
            // 按压反馈同 NoteCard 的可点态：位置在 clip 之前（缩放作用于整卡、不被圆角裁掉）
            .pressClickable(NoteCardShape, onClick = onClick)
            .padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = FreshIcons.AddCircleRegular,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = label,
            style = MaterialTheme.freshTextStyles.fieldValue,
        )
    }
}

/**
 * 附件行图标：按 MIME 分派到各格式的文档图标——图片 / PDF / Word 各有专属图标，
 * 其余类型（含未知与 `application/octet-stream`）回落通用文档图标 `ic_document`。
 * 同步附件的 MIME 由 [com.fangyi.classpp.data.xmu.XmuAttachmentMime] 按扩展名解析，
 * 本机附件取系统 Provider 的类型，都会落到这里。
 */
private fun todoAttachmentIcon(attachment: TodoAttachment): ImageVector {
    val mime = attachment.mimeType.trim().lowercase()
    return when {
        mime.startsWith("image/") -> FreshIcons.DocumentImage
        mime == "application/pdf" -> FreshIcons.DocumentPdf
        mime == "application/msword" ||
            mime == "application/vnd.openxmlformats-officedocument.wordprocessingml.document" ->
            FreshIcons.DocumentWord
        else -> FreshIcons.Document
    }
}

/** 信息行图标：24dp、onSurface 着色（[SheetInfoCard] 图标槽规格，同
 *  [com.fangyi.classpp.ui.components.SettingsCardwithIcon]）；资源对齐
 *  [com.fangyi.freshui.component.NoteCard] 各属性行（闹钟 = 截止、时钟 = 待办时间）。 */
@Composable
private fun InfoRowIcon(icon: ImageVector) {
    Icon(
        imageVector = icon,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(24.dp),
    )
}

/**
 * 截止值 `3/12 8:00`（本年）/ `2027/3/12 8:00`（非本年）；未设截止返回 null（调用方显「无」）。
 * 随重复的待办由调用方先经 [withOccurrenceDeadline] 折算（[deadlineView]，见声明处）——
 * 重复组每一条目显示各自的具体截止，不是规则文本也不是存储的载体日期。
 */
@Composable
private fun Todo.deadlineText(): String? {
    val date = deadlineDate ?: return null
    val minute = deadlineMinute ?: return null
    // 「今天」取共享源（跨零点/跨年自动跳天，见 [LocalToday]），不直接读系统时钟
    return "${date.toAbsoluteDateText(LocalToday)} ${TimeText.format(minute)}"
}

/**
 * 待办时间：时段 `10/14 8:00 - 9:00`（本年）/ `2027/10/14 8:00 - 9:00`（非本年），
 * 全天 `10/14 全天` / `2027/10/14 全天`，多日 `10/14、10/20 全天`；无日期也无时刻返回 null。
 *
 * 重复待办带所点期次（[occurrenceDate]）时日期段只显示该期——列表分期卡（如显示 3/23）
 * 进详情，时间行必须与所点卡片一致，而不是存储的锚日期；无逐期上下文（null）按存储
 * 日期显示。日期段取值抽成 [todoScheduledDateText] 纯函数（可单测）。
 *
 * 与列表卡片的 [cardTimeText] 分工：这里不省略"今天"的日期段（详情页要给出确定的日期），
 * 日期段走 [toAbsoluteDateText]（本年省年份、月日不补零），也不兜底截止值（截止日期有自己的行）。
 */
@Composable
private fun Todo.scheduledText(occurrenceDate: IsoDate?): String? {
    val timePart = when (timeKind) {
        TodoTimeKind.Period -> {
            val start = startMinute
            val end = endMinute
            if (start != null && end != null) {
                // 起止之间的分隔符带空格（`HH:mm - HH:mm`）
                "${TimeText.format(start)} - ${TimeText.format(end)}"
            } else null
        }
        TodoTimeKind.AllDay -> stringResource(R.string.todo_time_all_day)
        TodoTimeKind.None -> null
    }
    // 「今天」在组合期取一次：joinToString 的变换 lambda 不是组合上下文，值先落地
    val today = LocalToday
    val datePart = todoScheduledDateText(this, occurrenceDate, today).takeIf { it.isNotEmpty() }
    return listOfNotNull(datePart, timePart)
        .joinToString(" ")
        .takeIf { it.isNotEmpty() }
}

/** 附件长按菜单的目标：附件快照 + 长按那一刻该行的窗口坐标（菜单锚点） */
private class AttachmentMenuTarget(
    val attachment: TodoAttachment,
    val anchor: Rect,
)
