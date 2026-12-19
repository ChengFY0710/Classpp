package com.fangyi.classpp.ui.note

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ScheduleRepository
import com.fangyi.classpp.data.TagOpResult
import com.fangyi.classpp.data.TagRepository
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatEndType
import com.fangyi.classpp.data.model.RepeatRule
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.TagEntry
import com.fangyi.classpp.data.model.Todo
import com.fangyi.classpp.data.model.TodoGroup
import com.fangyi.classpp.data.model.TodoTimeKind
import com.fangyi.classpp.data.model.TodoUrgency
import com.fangyi.classpp.data.model.TimeText
import com.fangyi.classpp.data.model.cycleDays
import com.fangyi.classpp.data.model.occurrencesBetween
import com.fangyi.freshui.component.BackHandlerHidesKeyboard
import com.fangyi.freshui.component.BottomColorSelectCard
import com.fangyi.freshui.component.BottomDateSelectCard
import com.fangyi.freshui.component.BottomTextFieldCard
import com.fangyi.freshui.component.BottomTimeSelectCard
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.ConfirmDialogCard
import com.fangyi.classpp.ui.components.CustomColorSwatch
import com.fangyi.classpp.ui.components.DateSelection
import com.fangyi.classpp.ui.components.DateSelectionCard
import com.fangyi.freshui.component.DialogPillButton
import com.fangyi.freshui.component.FadeOverlayDialog
import com.fangyi.freshui.component.GroupCard
import com.fangyi.freshui.component.GroupCardItem
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.component.RowChoiceCard
import com.fangyi.freshui.component.SettingsCardwithIcon
import com.fangyi.freshui.component.SettingsCardwithIconItem
import com.fangyi.freshui.component.SheetImeBehavior
import com.fangyi.freshui.component.SheetTextArea
import com.fangyi.freshui.component.SheetTextField
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.component.TagChoosingCard
import com.fangyi.freshui.component.rememberPopupActionGate
import com.fangyi.freshui.component.TagItem
import com.fangyi.classpp.ui.components.TimeRangeSlider
import com.fangyi.classpp.ui.components.UrgentFlagCard
import com.fangyi.classpp.ui.schedule.courseTagColors
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.SheetSectionSpacingBetween
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/** 时段滑块的初始区间：8:00–18:00（当天分钟数） */
private const val INITIAL_START_MINUTE = 480
private const val INITIAL_END_MINUTE = 1080

/**
 * 标签选色板的候选色（硬编码，深浅主题同值）：排在默认 Primary 之后，绕色环取一圈
 * 中饱和糖果色——作标签胶囊底色时选中态白字可读、未选中 30% 透明底上文字也清晰。
 */
private val NewTagColorPalette = listOf(
    Color(0xFFE5645C), // 珊瑚红
    Color(0xFFEF8A3C), // 暖橙
    Color(0xFFE3B23E), // 芒果黄
    Color(0xFF66BB6A), // 草绿
    Color(0xFF26A69A), // 湖青
    Color(0xFF5C9CE6), // 晴蓝
    Color(0xFF9575CD), // 薰紫
    Color(0xFFF06292), // 桃粉
)

/**
 * 新建/编辑待办浮层：同一套表单，[existing] 区分模式（同 [com.fangyi.classpp.ui.schedule.AddCoursePanel]
 * 的 existing 语义），容器为 [OverlaySheet]，「确认」胶囊在右上（confirmAtEnd）。
 * 组装结果经 [onConfirm] 交回调用方落库——新建以 id 空串为底（仓库补 id/createdAt），
 * 编辑以 [existing] 为底 copy、原样保留 id/完成状态/子步骤/创建时间；实际执行
 * （addTodo / updateTodo / removeTodo）由调用方负责，这里纯 UI——除标签增删
 * 直写 TagRepository 外不碰仓库。
 *
 * 模式差异：标题「新建待办」/「编辑待办」；左上胶囊「取消」/ 红色「删除」（[onDelete] 非空时，
 * 同 AddCoursePanel）。删除先弹 [DeleteTodoConfirmDialog] 应用内二次确认（破坏性操作，
 * 同课表删除确认），确认才回调 [onDelete]；弹窗是整屏压暗的页内对话框，层级由遮罩表达，
 * 本浮层保持原位不缩小（项目规范：FadeOverlayDialog 永不触发 covered）。编辑初值整体回填。
 *
 * 表单按浮层内容规范排版：顶层块一律 [CardSection]——待办名是孤立的输入卡，收进无题分组；
 * 其余按语义分组：分组（[SettingsCardwithIcon] 待办分组入口 → [GroupPickSheet] 选择分组浮层）→
 * 提醒与优先级（截止日期 + 紧急旗帜）→ 日期与时间（DateSelectionCard + 无/全天/时段，
 * 选「时段」展开 TimeRangeSlider）→ 标签 → 更多（待办地点 + 备注）。顶层块间距走
 * [SheetSectionSpacingBetween]（18dp），组内卡间距由 CardSection 默认值负责（10dp）。
 *
 * 分组选择随表单落库：编辑初值从 [Todo.group] 回填，新建初值取 [initialGroup]（宿主按当前
 * 页面身份传入——自定义分组页默认该组，其余页未分组），选中值进 [onConfirm] 组装的 [Todo]
 * （引用不存在的组由仓库归一化清回 null）；未选 = 「未分组」。计数口径与 [TodoGroupsSheet]
 * 一致（未分组 = `group == null` 的待办数、自定义分组 = 该组名的待办数）。
 * 选择分组浮层的左上「新建」可当场建组（命名卡 → 追加分组，**[onGroupsChange] 交给宿主落库**），
 * 建完留在列表里等用户点选，不自动选中。
 *
 * 待办名为空时点「确认」不创建：输入卡红描边报错（AddCoursePanel 同款交互），输入即清除。
 * 选了「全天/时段」但没选日期时点「确认」Toast 提示不关浮层（TodoValidator 的
 * DatesRequired 前置拦截）。表单字段随浮层卸载而复位（remember，旋转重建回默认值）。
 *
 * 日期卡的「重复」进二级浮层设置页（[RepeatSettingsSheet]，分层同选择分组浮层）：确认后
 * 规则随日期卡回写，组装 [Todo] 时一并落库（仅自定义日期带重复，其余档位存默认值）。
 * 「截止日期」入口行同理进二级设置浮层（[DeadlineSettingsSheet]）：开关 + 日期/时刻 +
 * 重复待办的「下一次重复开始前」（无重复日期时该开关禁用锁定），确认才回写表单、随浮层
 * 确认一并落库（开关关 = 截止 null 对）。
 */
@Composable
internal fun NewTodoSheet(
    visible: Boolean,
    onDismissed: () -> Unit,
    onDismiss: () -> Unit,
    tagRepository: TagRepository?,
    scheduleRepository: ScheduleRepository?,
    // 分组列表（顺序即显示序，置顶项须构成连续前缀）与待办列表（计数用）：
    // 由宿主从 TodoRepository 的 StateFlow 传入（同 TodoGroupsSheet）
    groups: List<TodoGroup> = emptyList(),
    todos: List<Todo> = emptyList(),
    // 分组整表写回入口（同 TodoGroupsSheet 的同名参数，宿主可直接传 commitGroups）：
    // 选择分组浮层的左上「新建」经它把「分组表 + 新组」落库；本浮层只追加不重命名，
    // renames 恒传空表。缺省空实现（预览等无需落库的场景）
    onGroupsChange: (groups: List<TodoGroup>, renames: Map<String, String>) -> Unit = { _, _ -> },
    onConfirm: (todo: Todo) -> Unit,
    existing: Todo? = null,
    // 新建模式的默认分组（仅 existing == null 生效；编辑模式仍从 existing.group 回填）：
    // 宿主按当前页面身份传入——自定义分组页 = 该组名，其余页面 null = 未分组
    initialGroup: String? = null,
    onDelete: (() -> Unit)? = null,
) {
    // 表单初值：编辑模式从 existing 整体回填（快照语义，挂载时取一次）
    var name by remember { mutableStateOf(existing?.name ?: "") }
    var nameBlank by remember { mutableStateOf(false) }
    var deadlineDate by remember { mutableStateOf(existing?.deadlineDate) }
    var deadlineMinute by remember { mutableStateOf(existing?.deadlineMinute) }
    var deadlineBeforeRepeat by remember { mutableStateOf(existing?.deadlineBeforeRepeat ?: false) }
    var deadlineBeforeDays by remember { mutableIntStateOf(existing?.deadlineBeforeDays ?: 0) }
    var urgency by remember { mutableStateOf(existing?.urgency ?: TodoUrgency.None) }
    var dateSelection by remember { mutableStateOf(existing.toDateSelection()) }
    var dateExpanded by remember { mutableStateOf(false) }
    var timeKind by remember { mutableStateOf(existing?.timeKind ?: TodoTimeKind.None) }
    var startMinute by remember { mutableIntStateOf(existing?.startMinute ?: INITIAL_START_MINUTE) }
    var endMinute by remember { mutableIntStateOf(existing?.endMinute ?: INITIAL_END_MINUTE) }
    var location by remember { mutableStateOf(existing?.location ?: "") }
    var note by remember { mutableStateOf(existing?.note ?: "") }
    var selectedTagNames by remember { mutableStateOf(existing?.tags?.toSet() ?: emptySet()) }
    // 新标签的颜色草稿（null = 跟随主题 Primary，TagEntry.colorArgb 同语义）：输入行颜色球
    // 显示、选色弹卡确认回写、建标签成功后复位——下一个新标签回到默认 Primary
    var newTagColorArgb by remember { mutableStateOf<Long?>(null) }

    val focusManager = LocalFocusManager.current
    val keyboard = LocalSoftwareKeyboardController.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val datesRequiredMessage = stringResource(R.string.todo_error_dates_required)
    val repeatEndInvalidMessage = stringResource(R.string.repeat_end_invalid)

    // 标签数据：仓库为 null 仅首帧毫秒级（MainActivity 启动即装配），此时给空流兜底
    val userTagEntries by remember(tagRepository) {
        tagRepository?.tags ?: MutableStateFlow(emptyList())
    }.collectAsState()
    val primaryColor = MaterialTheme.colorScheme.primary
    val userTags = userTagEntries.map { it.toTagItem(primaryColor) }
    val activeSchedule by remember(scheduleRepository) {
        scheduleRepository?.activeSchedule ?: MutableStateFlow<Schedule?>(null)
    }.collectAsState()
    // 课程标签由课表数据派生（同名课去重），不入库（TagRepository 同约定）；
    // 课程色取课程标签配色表（Schedule.courseTagColors，取与主题相反的课程卡配色）；
    // dark 在 remember 外读取（remember 块内不能调 Composable），并作 key：深浅切换时重建标签色
    val dark = MaterialTheme.isDarkTheme
    val courseTags = remember(activeSchedule, dark) {
        activeSchedule?.courseTagColors(dark)
            ?.map { (name, color) -> TagItem(name = name, color = color) }
            ?: emptyList()
    }

    // 返回键优先收键盘（键盘收起后不返回给应用），键盘已收起时才关浮层
    BackHandlerHidesKeyboard(onBack = onDismiss)

    // 删除二次确认：期望态 + 挂载态两段式（同浮层）；确认/取消先清请求播淡出，播完才卸载。
    // 确认框是整屏压暗的 FadeOverlayDialog，不参与 covered——弹窗盖上来时本浮层保持原位
    //（项目规范：FadeOverlayDialog 永不触发 OverlaySheet 缩小后退）
    var deleteRequested by remember { mutableStateOf(false) }
    var deleteMounted by remember { mutableStateOf(false) }
    if (deleteRequested) deleteMounted = true

    // 表单内容的 haze 采样源：OverlaySheet 顶栏磨砂用，叠在其上的两枚滚轮弹窗
    // （自定义日期/时段时刻）也拿它做卡片磨砂背景模糊——同一状态同源采样
    // （二级浮层——分组/重复/截止设置——自建采样源，见各自声明处）
    val sheetHazeState = rememberHazeState()

    // 截止日期设置浮层（入口行上报）：草稿在浮层内自持，确认才回写表单的截止四项
    // （开关关 = 截止 null 对 + 随重复开关复位）。两段式挂载，声明在 OverlaySheet 之前
    // ——浮层在场时经 covered 让本浮层缩小后退（同重复浮层）
    var deadlineSheetVisible by remember { mutableStateOf(false) }
    var deadlineSheetMounted by remember { mutableStateOf(false) }

    // 待办「自定义日期」滚轮弹窗（DateSelectionCard 的自定义行上报）
    var customDateVisible by remember { mutableStateOf(false) }
    var customDateMounted by remember { mutableStateOf(false) }
    var customDateInitial by remember { mutableStateOf(IsoDate.today()) }
    var customDateCallback by remember { mutableStateOf<((IsoDate) -> Unit)?>(null) }

    // 「重复」浮层设置页（DateSelectionCard 的重复行上报）：确认把规则交回卡片经
    // onPicked 回写；锚日期（自定义日期）供浮层在切频率单位时播种方格。两段式挂载，
    // 声明在 OverlaySheet 之前——浮层在场时经 covered 让本浮层缩小后退（同分组浮层）
    var repeatVisible by remember { mutableStateOf(false) }
    var repeatMounted by remember { mutableStateOf(false) }
    var repeatInitial by remember { mutableStateOf(RepeatRule()) }
    var repeatAnchor by remember { mutableStateOf(IsoDate.today()) }
    var repeatCallback by remember { mutableStateOf<((RepeatRule) -> Unit)?>(null) }

    // 时段起止时刻滚轮弹窗（TimeRangeSlider 的胶囊点按上报）：确认的分钟数经 onPicked
    // 原路交回滑块，由它按顺序约束夹紧后经 onRangeChange 提交
    var rangeTimeVisible by remember { mutableStateOf(false) }
    var rangeTimeMounted by remember { mutableStateOf(false) }
    var rangeTimeInitial by remember { mutableIntStateOf(0) }
    var rangeTimeCallback by remember { mutableStateOf<((Int) -> Unit)?>(null) }

    // 标签选色弹卡（TagChoosingCard 输入行颜色球上报）：确认把选中色回写颜色草稿。
    // 两段式挂载（同自定义日期轮），声明在 OverlaySheet 之前——弹卡在场时经 covered
    // 让本浮层缩小后退
    var colorPickVisible by remember { mutableStateOf(false) }
    var colorPickMounted by remember { mutableStateOf(false) }
    // 已保存自定义标签色（全局色库，与主题色 / 课程色已保存色同构）：排在默认 Primary 与
    // 8 色候选之后、末位自定义球之前；打开色球卡与保存成功后刷新
    var savedTagColors by remember {
        mutableStateOf(SavedTagColorsPreferences.load(context))
    }
    // 自定义标签色选色卡（色球卡末位「自定义」进入）：两段式挂载/可见，声明在 OverlaySheet
    // 之前——在场时经 covered 让本浮层缩小后退
    var customColorPickVisible by remember { mutableStateOf(false) }
    var customColorPickMounted by remember { mutableStateOf(false) }
    // 色球卡点「自定义」→ 等色球卡退场播完再开选色卡，两张弹卡不叠在同一帧
    var pendingOpenCustomColorPick by remember { mutableStateOf(false) }
    // 待应用的标签色（选色卡确认 / 命名保存成功后记下，等对应弹卡退场播完才回写草稿）
    var pendingTagColorArgb by remember { mutableStateOf<Long?>(null) }
    // 命名输入卡的用途：保存新色（选色卡先退场，确认后保存并自动应用）/ 重命名已保存色
    var tagColorNamingIntent by remember { mutableStateOf<TagColorNamingIntent?>(null) }
    var tagColorNamingMounted by remember { mutableStateOf(false) }
    var tagColorNamingVisible by remember { mutableStateOf(false) }
    var tagColorNamingDraft by remember { mutableStateOf("") }
    // 已保存色球的长按菜单（重命名 / 删除）：锚点取被长按球的窗口坐标，退场播完才清。
    // 菜单的模糊采样源 = 色球卡内容（独立于表单源：菜单盖在色球卡上，被采样的是色球卡自身）；
    // 删除会重写该源，落库经 gate 延后到菜单退场播完（Haze 活采样期间源结构不可重写）
    val swatchMenuHazeState = rememberHazeState()
    val savedColorMenuGate = rememberPopupActionGate()
    var savedColorMenuIndex by remember { mutableStateOf<Int?>(null) }
    var savedColorMenuAnchor by remember { mutableStateOf(Rect.Zero) }
    var savedColorMenuExpanded by remember { mutableStateOf(false) }

    // 待办分组选择：selectedGroupName 为 null = 未分组，编辑模式从 existing.group 回填、
    // 新建模式取 [initialGroup]（宿主随页面身份传入），确认时随 Todo 组装落库（引用完整性
    // 由仓库归一化维护）。选择分组浮层期望态 + 挂载态两段式（同滚轮弹窗），声明在
    // OverlaySheet 之前——浮层在场时经 covered 让本浮层缩小后退
    var selectedGroupName by remember { mutableStateOf(existing?.group ?: initialGroup) }
    var groupPickVisible by remember { mutableStateOf(false) }
    var groupPickMounted by remember { mutableStateOf(false) }

    // 截止入口行的展示值：未设 = 「无」；随重复（下一次重复开始前）= 规则文本——各期截止
    // 由展示层自动折算，固定的存储日期不再是实际截止；否则 = 「2026/3/12 8:00」（无前导零）
    val entryDate = deadlineDate
    val entryMinute = deadlineMinute
    val deadlineEntryValue = when {
        entryDate == null || entryMinute == null -> stringResource(R.string.deadline_card_none)
        deadlineBeforeRepeat -> stringResource(
            R.string.deadline_before_repeat_value,
            deadlineBeforeDays,
        )
        else -> "${entryDate.toDeadlineDateText()} ${TimeText.format(entryMinute)}"
    }

    // 截止设置浮层的重复语义参数：自定义日期 + 有效重复规则才带重复；周期天数 = 实际
    // 相邻两期的间隔天数（挂载时取值，浮层内不随表单后续改动重算；无重复传 1 不消费）。
    // 打卡模式下截止只能是固定日期——「下一次重复开始前」在浮层里置灰锁定
    val repeatSelection = dateSelection as? DateSelection.Custom
    val hasRepeat = repeatSelection != null && repeatSelection.repeat.type != RepeatType.None
    val checkIn = repeatSelection?.repeat?.checkIn == true &&
        repeatSelection.repeat.endType == RepeatEndType.Count
    val repeatCycleDays =
        if (repeatSelection != null) repeatSelection.repeat.cycleDays(repeatSelection.date) else 1

    OverlaySheet(
        title = stringResource(if (existing == null) R.string.todo_new_title else R.string.todo_edit_title),
        confirmLabel = stringResource(R.string.edit_confirm),
        // 确认在右、取消/删除在左（同新建课表浮层）
        confirmAtEnd = true,
        onConfirm = {
            if (name.isBlank()) {
                nameBlank = true
            } else {
                // 相对档位在落库前解析成具体日期（今天/明天）；重复规则只在自定义日期下有意义
                val dates = when (val selection = dateSelection) {
                    DateSelection.None -> emptyList()
                    DateSelection.Today -> listOf(IsoDate.today())
                    DateSelection.Tomorrow -> listOf(IsoDate.today() + 1)
                    is DateSelection.Custom -> listOf(selection.date)
                }
                if (timeKind != TodoTimeKind.None && dates.isEmpty()) {
                    AppToasts.show(context, datesRequiredMessage)
                } else if (endRepeatInvalid(dateSelection)) {
                    // 结束日期过早的二次拦截：重复浮层关闭后再改锚日期，日期档可能展不开首期
                    AppToasts.show(context, repeatEndInvalidMessage)
                } else {
                    // 编辑以 existing 为底 copy：id/完成状态/子步骤/创建时间原样保留，只覆盖表单字段
                    onConfirm(
                        (existing ?: Todo(id = "", name = "")).copy(
                            name = name.trim(),
                            dates = dates,
                            repeat = (dateSelection as? DateSelection.Custom)?.repeat ?: RepeatRule(),
                            timeKind = timeKind,
                            startMinute = if (timeKind == TodoTimeKind.Period) startMinute else null,
                            endMinute = if (timeKind == TodoTimeKind.Period) endMinute else null,
                            deadlineDate = deadlineDate,
                            deadlineMinute = deadlineMinute,
                            deadlineBeforeRepeat = deadlineDate != null && deadlineBeforeRepeat,
                            deadlineBeforeDays = deadlineBeforeDays,
                            location = location.trim(),
                            tags = selectedTagNames.toList(),
                            urgency = urgency,
                            note = note,
                            group = selectedGroupName,
                        ),
                    )
                }
            }
        },
        rightAction = if (existing != null && onDelete != null) {
            // 编辑模式左上改红色「删除」（同 AddCoursePanel）；关闭改走返回/下拉/点遮罩
            SheetTopAction(
                label = stringResource(R.string.edit_delete),
                icon = FreshIcons.SubtractCircle,
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                contentColorGlass = MaterialTheme.freshColors.onPrimaryGlass,
                onClick = onDelete,
            )
        } else {
            SheetTopAction(
                label = stringResource(R.string.settings_cancel),
                icon = FreshIcons.DismissCircle,
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                onClick = onDismiss,
            )
        },
        onDismiss = onDismiss,
        visible = visible,
        // 删除确认框是整屏压暗的 FadeOverlayDialog：层级由遮罩表达，不并入 covered
        //（项目规范：FadeOverlayDialog 永不触发 OverlaySheet 缩小后退）
        covered = deadlineSheetVisible || customDateVisible || rangeTimeVisible ||
            groupPickVisible || repeatVisible || colorPickVisible ||
            customColorPickVisible || tagColorNamingVisible,
        onDismissed = onDismissed,
        imeBehavior = SheetImeBehavior.ContentScroll,
        // 共享采样源：叠在本浮层上的滚轮弹窗拿它做卡片磨砂背景模糊（见 sheetHazeState 声明处）
        hazeState = sheetHazeState,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SheetSectionSpacingBetween)) {
            // 待办名是孤立的输入卡：无题 CardSection 收拢（单子项，卡内间距不生效）
            CardSection {
                SheetTextField(
                    label = stringResource(R.string.todo_name_label),
                    value = name,
                    onValueChange = {
                        name = it
                        nameBlank = false
                    },
                    placeholder = stringResource(R.string.todo_name_hint),
                    imeAction = ImeAction.Done,
                    // 键盘「完成」收起键盘，创建走右上「确认」
                    onImeAction = { focusManager.clearFocus() },
                    isError = nameBlank,
                )
            }

            CardSection(title = stringResource(R.string.todo_action_group)) {
                SettingsCardwithIcon(
                    items = listOf(
                        SettingsCardwithIconItem(
                            icon = FreshIcons.Folder,
                            label = stringResource(R.string.todo_groups_title),
                            // 右侧当前分组：未选 = 默认「未分组」（选中值随确认落库，见类 KDoc）
                            value = selectedGroupName ?: stringResource(R.string.todo_group_ungrouped),
                            onClick = {
                                // 同卡片行进弹层前收键盘（截止日期入口同款），再挂载选择分组浮层
                                focusManager.clearFocus()
                                keyboard?.hide()
                                groupPickMounted = true
                                groupPickVisible = true
                            },
                        ),
                    ),
                )
            }

            CardSection(title = stringResource(R.string.todo_section_reminder)) {
                SettingsCardwithIcon(
                    items = listOf(
                        SettingsCardwithIconItem(
                            icon = FreshIcons.ClockAlarm,
                            label = stringResource(R.string.deadline_card_label),
                            // 右侧当前截止：未设 = 「无」（已设展示见 deadlineEntryValue 声明处）
                            value = deadlineEntryValue,
                            onClick = {
                                // 同卡片行进弹层前收键盘（待办分组入口同款），再挂载截止日期设置浮层
                                focusManager.clearFocus()
                                keyboard?.hide()
                                deadlineSheetMounted = true
                                deadlineSheetVisible = true
                            },
                        ),
                    ),
                )
                UrgentFlagCard(
                    selected = urgency,
                    onSelect = { urgency = it },
                )
            }

            CardSection(title = stringResource(R.string.todo_section_date_time)) {
                DateSelectionCard(
                    value = dateSelection,
                    expanded = dateExpanded,
                    onValueChange = { dateSelection = it },
                    onExpandedChange = { dateExpanded = it },
                    // 自定义日期步：挂载日期轮（画在本浮层之后），初值由卡片给出
                    onCustomDatePickRequest = { initialDate, onPicked ->
                        customDateInitial = initialDate
                        customDateCallback = onPicked
                        customDateMounted = true
                        customDateVisible = true
                    },
                    // 重复步：挂载重复浮层设置页（画在本浮层之后），初值与锚日期由卡片给出
                    onRepeatEditRequest = { initial, anchorDate, onPicked ->
                        repeatInitial = initial
                        repeatAnchor = anchorDate
                        repeatCallback = onPicked
                        repeatMounted = true
                        repeatVisible = true
                    },
                )
                RowChoiceCard(
                    options = listOf(
                        stringResource(R.string.todo_time_none),
                        stringResource(R.string.todo_time_all_day),
                        stringResource(R.string.todo_time_period),
                    ),
                    selectedIndex = when (timeKind) {
                        TodoTimeKind.None -> 0
                        TodoTimeKind.AllDay -> 1
                        TodoTimeKind.Period -> 2
                    },
                    onSelect = { index ->
                        timeKind = when (index) {
                            1 -> TodoTimeKind.AllDay
                            2 -> TodoTimeKind.Period
                            else -> TodoTimeKind.None
                        }
                    },
                    // 选「时段」展开滑块（RowChoiceCard 展开插槽，SheetComponentsPreviews 同款接法）；
                    // 滑块无状态：分钟数由本浮层持有（0 ≤ 开始 < 结束 ≤ 1439 由滑块保证），
                    // 每次拖动/钟表确认都整体提交开始与结束两个值
                    expandContent = if (timeKind == TodoTimeKind.Period) {
                        {
                            Spacer(modifier = Modifier.size(6.dp))
                            TimeRangeSlider(
                                startMinutes = startMinute,
                                endMinutes = endMinute,
                                onRangeChange = { start, end ->
                                    startMinute = start
                                    endMinute = end
                                },
                                // 点按胶囊：挂载时刻轮（画在本浮层之后），初值由滑块给出；
                                // 确认的分钟数经 onPicked 原路交回滑块夹紧后提交
                                onTimePickRequest = { initialMinute, _, onPicked ->
                                    rangeTimeInitial = initialMinute
                                    rangeTimeCallback = onPicked
                                    rangeTimeMounted = true
                                    rangeTimeVisible = true
                                },
                            )
                        }
                    } else {
                        null
                    },
                )
            }

            CardSection(title = stringResource(R.string.todo_section_tags)) {
                TagChoosingCard(
                    deleteLabel = stringResource(R.string.edit_delete),
                    userTags = userTags,
                    courseTags = courseTags,
                    selectedNames = selectedTagNames,
                    onSelectionChange = { selectedTagNames = it },
                    // 长按删除菜单与叠在本浮层上的滚轮弹窗同材质：共享采样源磨砂表单内容
                    hazeState = sheetHazeState,
                    // 增删直写标签库：成功才同步选中态并复位颜色草稿（重名等失败静默忽略，
                    // 同组件约定）；新标签颜色随 addTag 落库（null = 跟随主题 Primary）
                    onAddTag = { tagName, colorArgb ->
                        scope.launch {
                            if (tagRepository?.addTag(tagName, colorArgb) is TagOpResult.Ok) {
                                selectedTagNames = selectedTagNames + tagName
                                newTagColorArgb = null
                            }
                        }
                    },
                    // 输入行颜色球上报：挂载选色弹卡（画在本浮层之后，同自定义日期轮）
                    newTagColorArgb = newTagColorArgb,
                    onPickColor = {
                        // 每次打开都重读已保存色：保存/备份恢复后色球即时对齐
                        savedTagColors = SavedTagColorsPreferences.load(context)
                        colorPickMounted = true
                        colorPickVisible = true
                    },
                    onDeleteTag = { tagName ->
                        scope.launch {
                            if (tagRepository?.removeTag(tagName) is TagOpResult.Ok) {
                                selectedTagNames = selectedTagNames - tagName
                            }
                        }
                    },
                )
            }

            CardSection(title = stringResource(R.string.todo_section_more)) {
                SheetTextField(
                    label = stringResource(R.string.todo_location_label),
                    value = location,
                    onValueChange = { location = it },
                    placeholder = stringResource(R.string.todo_location_hint),
                    imeAction = ImeAction.Done,
                    onImeAction = { focusManager.clearFocus() },
                )
                SheetTextArea(
                    value = note,
                    onValueChange = { note = it },
                    placeholder = stringResource(R.string.todo_note_hint),
                )
            }
        }
    }

    // 选择分组浮层画在表单浮层之后（组合顺序即绘制顺序），叠在表单之上；后注册 BackHandler，
    // 返回键先关选择浮层、再轮到表单出口。选中任意分组/未分组即回写入口值并请求关闭；
    // 点遮罩、下拉、关闭胶囊、返回同走 onDismiss（两段式，同滚轮弹窗）。
    // 不传表单的 sheetHazeState：本浮层（含其上的命名卡）自建采样源、只模糊自身内容——
    // 共享表单的采样源会把下拖时露出的表单内容模糊进本层顶栏（见 GroupPickSheet 的 KDoc）
    if (groupPickMounted) {
        GroupPickSheet(
            todos = todos,
            groups = groups,
            visible = groupPickVisible,
            onDismiss = { groupPickVisible = false },
            onDismissed = { groupPickMounted = false },
            onGroupsChange = onGroupsChange,
            onPick = { name ->
                selectedGroupName = name
                groupPickVisible = false
            },
        )
    }

    // 「重复」浮层设置页画在表单浮层之后（组合顺序即绘制顺序），叠在表单之上；其内部
    // 后注册 BackHandler，返回键先关重复浮层、再轮到表单出口。确认把规则经 DateSelectionCard
    // 的回调回写；取消/遮罩/返回只请求关闭，播完退场才卸载（两段式，同分组浮层）
    if (repeatMounted) {
        RepeatSettingsSheet(
            visible = repeatVisible,
            initial = repeatInitial,
            anchorDate = repeatAnchor,
            onDismiss = { repeatVisible = false },
            onDismissed = {
                repeatMounted = false
                repeatCallback = null
            },
            onConfirm = { rule ->
                repeatCallback?.invoke(rule)
                repeatCallback = null
                // 打卡与「下一次重复开始前」互斥：切到打卡即清掉随重复开关，避免悬挂
                if (rule.checkIn) deadlineBeforeRepeat = false
            },
        )
    }

    // 截止日期设置浮层画在表单浮层之后（组合顺序即绘制顺序），叠在表单之上；其内部
    // 后注册 BackHandler，返回键先关截止浮层、再轮到表单出口。确认把草稿四项回写表单
    // （开关关 = 截止 null 对 + 随重复开关复位）；取消/遮罩/返回只请求关闭，播完退场才
    // 卸载（两段式，同重复浮层）
    if (deadlineSheetMounted) {
        DeadlineSettingsSheet(
            visible = deadlineSheetVisible,
            initialEnabled = deadlineDate != null && deadlineMinute != null,
            // 未设过截止时的播种值：今天 + 8:00（开关一开即有值可选）
            initialDate = deadlineDate ?: IsoDate.today(),
            initialMinute = deadlineMinute ?: DEFAULT_DEADLINE_MINUTE,
            initialBeforeRepeat = deadlineBeforeRepeat,
            initialBeforeDays = deadlineBeforeDays,
            hasRepeat = hasRepeat,
            checkIn = checkIn,
            repeatCycleDays = repeatCycleDays,
            onDismiss = { deadlineSheetVisible = false },
            onDismissed = { deadlineSheetMounted = false },
            onConfirm = { enabled, date, minute, beforeRepeat, beforeDays ->
                deadlineDate = if (enabled) date else null
                deadlineMinute = if (enabled) minute else null
                deadlineBeforeRepeat = enabled && beforeRepeat
                deadlineBeforeDays = beforeDays
            },
        )
    }

    // 待办「自定义日期」滚轮弹窗：确认经 DateSelectionCard 的回调回写
    if (customDateMounted) {
        val (initYear, initMonth, initDay) = customDateInitial.yearMonthDay()
        BottomDateSelectCard(
            visible = customDateVisible,
            onDismiss = { customDateVisible = false },
            onDismissed = {
                customDateMounted = false
                customDateCallback = null
            },
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            hazeState = sheetHazeState,
            initialYear = initYear,
            initialMonth = initMonth,
            initialDay = initDay,
            onConfirm = { year, month, day ->
                customDateVisible = false
                customDateCallback?.invoke(IsoDate.of(year, month, day))
                customDateCallback = null
            },
        )
    }

    // 标签选色弹卡：确认把选中色回写颜色草稿（存无符号 0xAARRGGBB，TagEntry.colorArgb
    // 同约定）；取消/遮罩/返回只请求关闭，播完退场才卸载（两段式，同自定义日期轮）。
    // 色板 = 默认 Primary 打头 + 硬编码候选色（NewTagColorPalette）+ 已保存自定义标签色
    // （实色球）+ 末位「自定义」渐变球（再进 HSV 选色卡）
    if (colorPickMounted) {
        val tagColorPalette = listOf(primaryColor) + NewTagColorPalette
        val savedSwatches = savedTagColors.map { Color(it.argb) }
        val allSwatches = tagColorPalette + savedSwatches
        BottomColorSelectCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = colorPickVisible,
            onDismiss = { colorPickVisible = false },
            onDismissed = {
                colorPickMounted = false
                if (pendingOpenCustomColorPick) {
                    pendingOpenCustomColorPick = false
                    customColorPickMounted = true
                    customColorPickVisible = true
                }
                // 重命名：色球卡退场播完后，命名输入卡再出现（两张弹卡不叠同一帧）
                if (tagColorNamingIntent is TagColorNamingIntent.Rename) {
                    tagColorNamingMounted = true
                    tagColorNamingVisible = true
                }
            },
            colors = allSwatches,
            hazeState = sheetHazeState,
            selectedIndex = newTagColorArgb?.let { argb ->
                val color = Color(argb)
                val paletteIndex = tagColorPalette.indexOf(color)
                when {
                    paletteIndex >= 0 -> paletteIndex
                    else -> {
                        // 命中已保存色则高亮对应色球，否则高亮末位「自定义」渐变球
                        val savedIndex = savedSwatches.indexOf(color)
                        if (savedIndex >= 0) tagColorPalette.size + savedIndex
                        else allSwatches.size
                    }
                }
            } ?: -1,
            extraSwatch = { CustomColorSwatch() },
            onExtraSwatch = {
                pendingOpenCustomColorPick = true
                colorPickVisible = false
            },
            // 已保存色球支持长按菜单（预设与末位渐变球不挂长按）
            onLongSelect = { index, anchor ->
                val savedIndex = index - tagColorPalette.size
                if (savedIndex in savedTagColors.indices) {
                    savedColorMenuAnchor = anchor
                    savedColorMenuIndex = savedIndex
                    savedColorMenuExpanded = true
                }
            },
            longSelectable = { index ->
                (index - tagColorPalette.size) in savedTagColors.indices
            },
            // 色球内容作为长按菜单的磨砂采样源（与卡片自身的表单磨砂分开）
            contentHazeState = swatchMenuHazeState,
            onConfirm = { index ->
                colorPickVisible = false
                when {
                    index < tagColorPalette.size ->
                        newTagColorArgb =
                            tagColorPalette[index].toArgb().toLong() and 0xFFFFFFFFL
                    index < allSwatches.size ->
                        newTagColorArgb = savedTagColors[index - tagColorPalette.size].argb
                    // 末位「自定义」球只经 onExtraSwatch 打开选色卡，确认不会带出该索引
                }
            },
        )
    }
    // 自定义标签色选色卡：确认才把种子色回写（回写延迟到退场播完，弹卡不会在退场途中先变色）
    if (customColorPickMounted) {
        TagColorPickerCard(
            visible = customColorPickVisible,
            initialColor = newTagColorArgb?.let { Color(it) } ?: primaryColor,
            onDismiss = { customColorPickVisible = false },
            onDismissed = {
                customColorPickMounted = false
                pendingTagColorArgb?.let { argb ->
                    pendingTagColorArgb = null
                    newTagColorArgb = argb
                }
                // 保存请求：选色卡退场播完后，命名输入卡再出现（两张弹卡不叠同一帧）
                if (tagColorNamingIntent is TagColorNamingIntent.Save) {
                    tagColorNamingDraft = ""
                    tagColorNamingMounted = true
                    tagColorNamingVisible = true
                }
            },
            hazeState = sheetHazeState,
            onConfirm = { seed ->
                pendingTagColorArgb = seed.toArgb().toLong() and 0xFFFFFFFFL
                customColorPickVisible = false
            },
            onSaveRequested = { seed ->
                tagColorNamingIntent = TagColorNamingIntent.Save(
                    seed.toArgb().toLong() and 0xFFFFFFFFL,
                )
                customColorPickVisible = false
            },
        )
    }
    // 颜色命名输入弹卡：保存自定义标签色（选色卡退场后）与重命名已保存色（色球卡退场后）
    // 共用；保存/重命名确认后都自动应用该颜色（应用延迟到本卡退场播完）
    if (tagColorNamingMounted) {
        BottomTextFieldCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = tagColorNamingVisible,
            onDismiss = { tagColorNamingVisible = false },
            onDismissed = {
                tagColorNamingMounted = false
                tagColorNamingIntent = null
                pendingTagColorArgb?.let { argb ->
                    pendingTagColorArgb = null
                    newTagColorArgb = argb
                }
            },
            title = stringResource(R.string.appearance_accent_naming_title),
            placeholder = stringResource(R.string.appearance_accent_naming_hint),
            value = tagColorNamingDraft,
            onValueChange = { tagColorNamingDraft = it },
            confirmEnabled = tagColorNamingDraft.trim().isNotEmpty(),
            hazeState = sheetHazeState,
            onConfirm = {
                tagColorNamingVisible = false
                val name = tagColorNamingDraft.trim()
                val intent = tagColorNamingIntent
                tagColorNamingIntent = null
                if (intent != null && name.isNotEmpty()) {
                    when (intent) {
                        is TagColorNamingIntent.Save -> {
                            SavedTagColorsPreferences.add(
                                context,
                                SavedTagColor(name, intent.argb),
                            )
                            savedTagColors = SavedTagColorsPreferences.load(context)
                            AppToasts.show(
                                context,
                                context.getString(R.string.appearance_accent_saved_toast, name),
                            )
                            pendingTagColorArgb = intent.argb
                        }
                        is TagColorNamingIntent.Rename -> {
                            val updated = savedTagColors.toMutableList()
                            val target = updated.getOrNull(intent.index)
                            if (target != null) {
                                updated[intent.index] = target.copy(name = name)
                                SavedTagColorsPreferences.save(context, updated)
                                savedTagColors = updated
                                // 重命名确认后自动切换为该颜色（应用延迟到输入卡退场播完）
                                pendingTagColorArgb = target.argb
                            }
                        }
                    }
                }
            },
        )
    }
    // 已保存色球的长按菜单：锚点保留到退场播完（项目既有两态生命周期约定）；
    // 重命名等菜单退场再开命名输入卡，删除经 gate 延后到菜单退场播完
    if (savedColorMenuIndex != null) {
        SavedTagColorMenuPopup(
            anchor = savedColorMenuAnchor,
            expanded = savedColorMenuExpanded,
            // 采样色球卡内容（表单源隔着不透明弹卡，采出来不是菜单背后的画面）
            hazeState = swatchMenuHazeState,
            onDismiss = { savedColorMenuExpanded = false },
            onRename = {
                val index = savedColorMenuIndex
                val target = index?.let { savedTagColors.getOrNull(it) }
                if (index != null && target != null) {
                    tagColorNamingDraft = target.name
                    tagColorNamingIntent = TagColorNamingIntent.Rename(index)
                    // 色球卡先退场，退场播完再开命名输入卡（见色球卡 onDismissed）
                    colorPickVisible = false
                }
                savedColorMenuExpanded = false
            },
            onDelete = {
                // 删除 = 同帧重写被采样的色球卡内容：落库经 gate 延后到菜单退场播完
                val index = savedColorMenuIndex
                if (index != null) {
                    savedColorMenuGate.defer {
                        if (index in savedTagColors.indices) {
                            val updated = savedTagColors.toMutableList()
                                .apply { removeAt(index) }
                            SavedTagColorsPreferences.save(context, updated)
                            savedTagColors = updated
                        }
                    }
                }
                savedColorMenuExpanded = false
            },
            onExitFinished = {
                savedColorMenuGate.flush()
                savedColorMenuIndex = null
            },
        )
    }

    // 时段起止时刻滚轮弹窗：确认分钟数经 onPicked 原路交回 TimeRangeSlider（夹紧后提交），
    // 取消/遮罩/返回只请求关闭，播完退场才卸载（两段式，同删除确认框）
    if (rangeTimeMounted) {
        BottomTimeSelectCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = rangeTimeVisible,
            onDismiss = { rangeTimeVisible = false },
            onDismissed = {
                rangeTimeMounted = false
                rangeTimeCallback = null
            },
            initialHour = rangeTimeInitial / 60,
            initialMinute = rangeTimeInitial % 60,
            hazeState = sheetHazeState,
            onConfirm = { hour, minute ->
                rangeTimeVisible = false
                rangeTimeCallback?.invoke(hour * 60 + minute)
                rangeTimeCallback = null
            },
        )
    }

    // 删除确认框画在表单浮层之后（组合顺序即绘制顺序）；后注册 BackHandler，
    // 返回键先关确认框、再关浮层（编辑叠在详情上时最后才轮到详情）
    if (deleteMounted) {
        DeleteTodoConfirmDialog(
            todoName = existing?.name.orEmpty(),
            visible = deleteRequested,
            onDismissed = { deleteMounted = false },
            onCancel = { deleteRequested = false },
            onConfirm = {
                deleteRequested = false
                onDelete?.invoke()
            },
        )
    }
}

/**
 * 已保存自定义标签色球的长按菜单：重命名 + 删除。删除项 `destructive`（error 色 +
 * 自动前补分割线，项目一贯的危险项处理）；材质走 [PopupMenuPopup] 共享宿主，
 * [hazeState] 传色球卡内容采样源。
 */
@Composable
private fun SavedTagColorMenuPopup(
    anchor: Rect,
    expanded: Boolean,
    hazeState: HazeState?,
    onDismiss: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onExitFinished: () -> Unit,
) {
    PopupMenuPopup(
        expanded = expanded,
        onDismiss = onDismiss,
        sections = listOf(
            PopupMenuSection(
                items = listOf(
                    PopupMenuItem(
                        label = stringResource(R.string.edit_rename),
                        icon = FreshIcons.Rename,
                        onClick = onRename,
                    ),
                    PopupMenuItem(
                        label = stringResource(R.string.edit_delete),
                        icon = FreshIcons.Delete,
                        destructive = true,
                        onClick = onDelete,
                    ),
                ),
            ),
        ),
        anchor = anchor,
        hazeState = hazeState,
        onExitFinished = onExitFinished,
    )
}

/** 颜色命名输入卡的用途：保存新色（确认后保存并自动应用该颜色）或重命名已保存色 */
private sealed interface TagColorNamingIntent {
    data class Save(val argb: Long) : TagColorNamingIntent
    data class Rename(val index: Int) : TagColorNamingIntent
}

/** 标签库条目 → 选择卡条目：无自定义色时跟随主题 Primary（TagEntry 同约定） */
private fun TagEntry.toTagItem(fallbackColor: Color): TagItem =
    TagItem(name = name, color = colorArgb?.let { Color(it) } ?: fallbackColor)

/**
 * 编辑回填：待办日期 → 日期卡选择态——空 → 无；无重复语义且恰为今天/明天 → 相对档位；
 * 其余（含带重复语义的任何日期）→ 自定义首日 + 存储的重复规则。
 * 相对档位的折叠必须让位给重复：锚在今天/明天的重复待办若被折成"今天/明天"，编辑浮层
 * 一打开重复状态就丢了（确认后落成无重复 + 具体日期）。
 * 表单是单日期 UI（多日期仅导入可达，本期无导入入口），确认时只写回这一个日期。
 */
internal fun Todo?.toDateSelection(): DateSelection {
    if (this == null || dates.isEmpty()) return DateSelection.None
    val single = dates.singleOrNull()
    if (repeat.type == RepeatType.None && single != null) {
        if (single == IsoDate.today()) return DateSelection.Today
        if (single == IsoDate.today() + 1) return DateSelection.Tomorrow
    }
    return DateSelection.Custom(dates.first(), repeat)
}

/**
 * 结束日期过早（日期档下连首期都展不进「锚日 ~ 结束日期」窗口，即重复不了）：
 * 保存前的二次拦截——重复浮层内已挡一次，关闭浮层后再改锚日期（如结束日期早于新日期）
 * 只有这里能拦住，否则会落库一条列表里展不开的「幽灵」重复待办。与重复浮层确认共用
 * [occurrencesBetween] 的口径。
 */
private fun endRepeatInvalid(selection: DateSelection): Boolean {
    val custom = selection as? DateSelection.Custom ?: return false
    val rule = custom.repeat
    val endDate = rule.endDate
    if (rule.type == RepeatType.None || rule.endType != RepeatEndType.Date || endDate == null) {
        return false
    }
    return rule.occurrencesBetween(custom.date, custom.date, endDate).isEmpty()
}

/**
 * 删除待办确认框：页内居中白卡（[ConfirmDialogCard]）+ 遮罩，叠加在编辑浮层**之后**组合——
 * 返回键时后注册的它先收到，优先于浮层与详情。两段式关闭见 [FadeOverlayDialog]：
 * 确认/取消先清请求播淡出，播完才卸载；名称取挂载快照，淡出期间不闪空。
 */
@Composable
private fun DeleteTodoConfirmDialog(
    todoName: String,
    visible: Boolean,
    onDismissed: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    FadeOverlayDialog(
        visible = visible,
        onDismiss = onCancel,
        onDismissed = onDismissed,
    ) {
        ConfirmDialogCard(
            title = stringResource(R.string.todo_delete_title),
            message = stringResource(R.string.todo_delete_message, todoName),
        ) {
            DialogPillButton(
                label = stringResource(R.string.settings_cancel),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                enabled = visible,
                onClick = onCancel,
            )
            DialogPillButton(
                label = stringResource(R.string.edit_delete),
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                modifier = Modifier.weight(1f),
                enabled = visible,
                onClick = onConfirm,
            )
        }
    }
}

/**
 * 选择分组浮层：编辑/新建浮层「待办分组」入口进入，内容结构参考 [TodoGroupsSheet] 的分组区——
 * 「分组」小标题下未分组单行卡（[SettingsCardwithIcon]）+ 自定义分组 [GroupCard]（非编辑态，
 * 长按不进编辑）。**点击任意行即选中并关闭**（[onPick] 带回组名，null = 未分组）。
 * 顶栏左上「新建」蓝胶囊（[OverlaySheet] 的确认槽，同 [TodoGroupsSheet] 普通态的新建按钮：
 * 文案「新建」+ ic_add_circle + primary 底）、右上「关闭」白胶囊同 [TodoGroupsSheet] 普通态样式。
 *
 * 待办编辑页的批量「移动」复用同一浮层（TodoScreen 唤起）：点选分组即把选中待办整批
 * 移动过去，「新建」当场建组后同样留在列表等点选。
 *
 * 「新建」走 [BottomTextFieldCard] 命名卡（两段式挂载，同 [TodoGroupsSheet] 的新建流程）：
 * 挂载即聚焦弹键盘、确认 = 追加 `TodoGroup(name)`（pinned = false，落列表末尾——保持置顶项
 * 构成连续前缀的 [TodoGroup] 不变式）经 [onGroupsChange] 整表写回，落库失败的 Toast 由宿主
 * 统一弹；**建完留在列表里等用户点选，不自动选中**。空名/重名时确认胶囊置灰（点击与键盘
 * Done 同一闸门）。命名卡画在本浮层之后（组合顺序即绘制顺序），在场时本浮层经 covered
 * 缩小后退（同 [TodoGroupsSheet] 的层级动效）；它的 BackHandler 后注册，返回键先关命名卡。
 *
 * 两段式关闭（visible / onDismissed），系统返回与点遮罩、下拉、关闭胶囊同走 [onDismiss]；
 * 列表型浮层走 [SheetImeBehavior.IgnoreIme]（命名卡的键盘让位由弹卡框架自己接管），返回键
 * 由本组合的 BackHandler 接（后注册，先于表单浮层的出口）。**弹卡磨砂**：本组件自建 hazeState
 * 一并交给 [OverlaySheet] 与命名卡——浮层滚动列作采样源，顶栏磨砂与命名卡背景模糊同源；
 * 刻意不复用表单浮层的 sheetHazeState，那样顶栏会把下拖时露出的表单内容模糊进来。
 *
 * **计数口径**同 [TodoGroupsSheet]：未分组 = `group == null` 的待办数、
 * 自定义分组 = 该组名的待办数（新建即得 0）。
 *
 * @param onGroupsChange 分组整表写回入口（同 [TodoGroupsSheet] 的同名参数）：本浮层只追加
 *   分组，[Map] 形参恒传空表
 * @param onPick 选中回调：组名（null = 未分组），由调用方回写入口值并请求关闭
 */
@Composable
internal fun GroupPickSheet(
    todos: List<Todo>,
    groups: List<TodoGroup>,
    visible: Boolean,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    onGroupsChange: (groups: List<TodoGroup>, renames: Map<String, String>) -> Unit,
    onPick: (String?) -> Unit,
) {
    // 新建分组弹卡：期望态 + 挂载态两段式（同 TodoGroupsSheet），普通态顶栏「新建」触发；
    // createDraft 是受控草稿（打开时清空），确认才追加进分组表并交 [onGroupsChange] 落库
    var createRequested by remember { mutableStateOf(false) }
    var createMounted by remember { mutableStateOf(false) }
    var createDraft by remember { mutableStateOf("") }
    if (createRequested) createMounted = true

    // haze 采样源：自建（见类 KDoc 为何不复用表单浮层的 sheetHazeState）后同时交给本浮层
    // 与命名卡——浮层滚动列作采样源，顶栏磨砂与弹卡背景模糊同源（同 TodoGroupsSheet 的接法），
    // 命名卡因此是磨砂玻璃质感而不是平底卡
    val pickHazeState = rememberHazeState()

    BackHandler(enabled = visible, onBack = onDismiss)

    OverlaySheet(
        title = stringResource(R.string.todo_group_pick_title),
        // 左上「新建」（同 TodoGroupsSheet 普通态）：点开命名卡，不当作确认语义——本浮层
        // 没有需要确认的动作，确认槽只借位置与配色（与分组浮层一致的蓝胶囊）
        confirmLabel = stringResource(R.string.todo_groups_create),
        confirmIcon = FreshIcons.AddCircle,
        onConfirm = {
            createDraft = ""
            createMounted = true
            createRequested = true
        },
        rightAction = SheetTopAction(
            label = stringResource(R.string.todo_groups_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        onDismiss = onDismiss,
        visible = visible,
        // 命名卡在场时本浮层缩小后退（用可见请求态而非挂载态，退场时与上层收场同帧反向恢复，
        // 同 TodoGroupsSheet 的 covered 约定）
        covered = createRequested,
        onDismissed = onDismissed,
        // 列表型浮层：没有输入框，键盘不必让位（同 TodoGroupsSheet）
        imeBehavior = SheetImeBehavior.IgnoreIme,
        // 采样源交给容器（见 pickHazeState 声明处）：顶栏磨砂与命名卡的背景模糊同源
        hazeState = pickHazeState,
    ) {
        // 分区小标题与卡间距同 TodoGroupsSheet 的分组区
        Column(verticalArrangement = Arrangement.spacedBy(SheetSectionSpacingBetween)) {
            CardSection(title = stringResource(R.string.todo_action_group)) {
                // 未分组单行卡：group == null 的待办数（引用完整性由仓库归一化维护）
                SettingsCardwithIcon(
                    items = listOf(
                        SettingsCardwithIconItem(
                            icon = FreshIcons.FolderHint,
                            label = stringResource(R.string.todo_group_ungrouped),
                            value = todos.count { it.group == null }.toString(),
                            onClick = { onPick(null) },
                        ),
                    ),
                )
                // 自定义分组：GroupCard 非编辑态（长按不进编辑），点击即选择；
                // 分组以名字为身份键，计数 = 该组名的待办数
                if (groups.isNotEmpty()) {
                    GroupCard(
                        items = groups.map { group ->
                            GroupCardItem(
                                id = group.name,
                                label = group.name,
                                value = todos.count { it.group == group.name }.toString(),
                                pinned = group.pinned,
                            )
                        },
                        onItemClick = { onPick(it) },
                    )
                }
            }
        }
    }

    // 新建分组命名卡画在本浮层之后（组合顺序即绘制顺序），叠在浮层之上：挂载即自动聚焦
    // 弹键盘、整卡被键盘顶起（BottomTextFieldCard 框架自带）；确认 = 追加分组经
    // [onGroupsChange] 整表写回落库，落库失败的 Toast 由宿主统一处理
    if (createMounted) {
        val createName = createDraft.trim()
        BottomTextFieldCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = createRequested,
            onDismiss = { createRequested = false },
            onDismissed = { createMounted = false },
            title = stringResource(R.string.todo_group_create_title),
            placeholder = stringResource(R.string.todo_group_create_hint),
            value = createDraft,
            onValueChange = { createDraft = it },
            // 实时校验：空名或与现有分组重名时确认钮置灰（同 TodoGroupsSheet 的新建弹卡）
            confirmEnabled = createName.isNotEmpty() && createName !in groups.map { it.name },
            // 卡片磨砂：采样源同本浮层顶栏（见 pickHazeState 声明处）
            hazeState = pickHazeState,
            onConfirm = {
                createRequested = false
                onGroupsChange(groups + TodoGroup(createName), emptyMap())
            },
        )
    }
}
