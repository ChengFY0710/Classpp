package com.fangyi.classpp.ui.schedule

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.freshui.component.BackHandlerHidesKeyboard
import com.fangyi.freshui.component.BottomDateSelectCard
import com.fangyi.freshui.component.BottomNumberSelectCard
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SettingsCardwithIcon
import com.fangyi.freshui.component.SettingsCardwithIconItem
import com.fangyi.freshui.component.SheetImeBehavior
import com.fangyi.freshui.component.SheetTextField
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.classpp.ui.settings.TermDatesCard
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.SheetSectionSpacingBetween
import dev.chrisbanes.haze.rememberHazeState

/**
 * 新建课表浮层：两个入口——无激活课表的空态经「创建课表」按钮打开；切换课表浮层的
 * 「新建」打开时**叠在切换课表之上**（调用方负责挂载与 covered 接线，动效同待办详情→编辑）。
 * 容器为 [OverlaySheet]，与课程编辑/切换课表浮层同一套交互语言。表单只保留课表名与
 * 学期设置（[TermDatesCard]，设置页同款三行卡：开学日/结束日弹日期选择、总周数弹输入框）。
 * 「确认」胶囊在右上、「取消」在左上（confirmAtEnd，同课程编辑面板的顶栏排布）；
 * 创建的实际执行由调用方负责（createSchedule 在无激活课表时自动激活新课表），这里纯 UI。
 *
 * 表单末尾另有「导入」入口卡（[SettingsCardwithIcon]，置于「导入」题 [CardSection] 分组内，
 * 仅 [onImport] 非空时渲染）：空态新建时
 * 不想手动建空表的用户点击即刻唤起导入课表浮层（[ScheduleImportSheets]，调用方挂载，
 * 叠在本浮层之上）；盖上来时本浮层经 [covered] 缩小后退（分层动效同其他浮层叠层）。
 * 切换课表浮层的「新建」不传（已有课表的场景没有空态导入诉求）。
 *
 * 表单字段随浮层卸载而复位（remember，旋转重建回默认值）。
 */
@Composable
internal fun NewScheduleSheet(
    visible: Boolean,
    onDismissed: () -> Unit,
    onDismiss: () -> Unit,
    onConfirm: (name: String, start: IsoDate, end: IsoDate) -> Unit,
    // 「导入」入口卡：非空 = 渲染卡片，点击直接唤起导入课表浮层（调用方挂载，
    // 叠在本浮层之上）；null = 不渲染（切换课表的「新建」）
    onImport: (() -> Unit)? = null,
    // 导入课表浮层盖上来时本浮层缩小后退（上层是浮层的叠层场景，同日期滚轮弹窗）
    covered: Boolean = false,
) {
    var name by remember { mutableStateOf("") }
    val defaultStart = remember { IsoDate.today() }
    var start by remember { mutableStateOf(defaultStart) }
    // 默认结束日按日历周锚定（第 16 周周五）：任一星期几开学，默认总周数都是 16 周
    var end by remember { mutableStateOf(defaultTermEnd(defaultStart)) }

    // 开学/结束日期滚轮弹窗（BottomDateSelectCard）：期望态 + 挂载态两段式（同新建待办
    // 的各滚轮弹窗），声明在 OverlaySheet 之前——弹窗在场时经 covered 让本浮层缩小后退
    var pickerVisible by remember { mutableStateOf(false) }
    var pickerMounted by remember { mutableStateOf(false) }
    var pickerInitial by remember { mutableStateOf(IsoDate.today()) }
    var pickerCallback by remember { mutableStateOf<((IsoDate) -> Unit)?>(null) }

    // 学期周数横向滚轮弹窗（BottomNumberSelectCard）：两段式同上；初值在请求时快照
    // （挂载期间表单的起止日不会再变）
    var weeksVisible by remember { mutableStateOf(false) }
    var weeksMounted by remember { mutableStateOf(false) }
    var weeksInitial by remember { mutableIntStateOf(TERM_WEEKS_MIN) }
    val focusManager = LocalFocusManager.current

    // 返回键优先收键盘（键盘收起后不返回给应用），键盘已收起时才关浮层
    BackHandlerHidesKeyboard(onBack = onDismiss)

    // 表单内容的 haze 采样源：OverlaySheet 顶栏磨砂用，叠在其上的开学/结束日期滚轮弹窗
    // 也拿它做卡片磨砂背景模糊——同一状态同源采样
    val sheetHazeState = rememberHazeState()

    OverlaySheet(
        title = stringResource(R.string.switcher_new),
        confirmLabel = stringResource(R.string.edit_confirm),
        // 确认在右、取消在左（同课程编辑面板）
        confirmAtEnd = true,
        onConfirm = { onConfirm(name.trim(), start, end) },
        rightAction = SheetTopAction(
            label = stringResource(R.string.settings_cancel),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        onDismiss = onDismiss,
        visible = visible,
        covered = pickerVisible || weeksVisible || covered,
        onDismissed = onDismissed,
        imeBehavior = SheetImeBehavior.ContentScroll,
        // 共享采样源：叠在本浮层上的日期滚轮弹窗拿它做卡片磨砂背景模糊（见 sheetHazeState 声明处）
        hazeState = sheetHazeState,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SheetSectionSpacingBetween)) {
            // 课表名是孤立的输入卡：无题 CardSection 收拢（单子项，卡内间距不生效）
            CardSection {
                SheetTextField(
                    label = stringResource(R.string.schedule_name_label),
                    value = name,
                    onValueChange = { name = it },
                    placeholder = stringResource(R.string.schedule_name_hint),
                    imeAction = ImeAction.Done,
                    // 键盘「完成」收起键盘，创建走右上「确认」
                    onImeAction = { focusManager.clearFocus() },
                )
            }
            // 学期三行卡：TermDatesCard 自带带题 CardSection，勿再包一层（否则标题重复）
            TermDatesCard(
                start = start,
                end = end,
                // 改开始日 → 结束日随日历周锚点整周平移（周数与星期几都不变，见
                // [endForShiftedStart]），与设置页同一联动；闭包捕获 var 本体，
                // 确认时读到的就是最新值
                onPickStart = {
                    pickerInitial = start
                    pickerCallback = { picked ->
                        end = endForShiftedStart(start, picked, end)
                        start = picked
                    }
                    pickerMounted = true
                    pickerVisible = true
                },
                onPickEnd = {
                    pickerInitial = end
                    pickerCallback = { picked -> end = picked }
                    pickerMounted = true
                    pickerVisible = true
                },
                // 改周数 → 挂横向滚轮弹窗（画在本浮层之后）；确认后结束日整周平移
                // （星期几不变），与设置页同一联动
                onPickWeeks = {
                    weeksInitial = totalWeeks(start, end)
                    weeksMounted = true
                    weeksVisible = true
                },
                onSetWeeks = { weeks -> end = endForTotalWeeks(start, end, weeks) },
            )
            // 导入入口卡：另一条路——不手动建空表，点击即刻唤起导入课表浮层
            //（教务/AI 识别/拾光/Wakeup/JSON 文件/剪贴板，浮层由调用方挂载）。
            // 仅空态新建渲染（onImport 非空）；切换课表的「新建」没有空态导入诉求
            onImport?.let {
                CardSection(title = stringResource(R.string.new_schedule_import_group)) {
                    SettingsCardwithIcon(
                        items = listOf(
                            SettingsCardwithIconItem(
                                icon = FreshIcons.CalendarArrowDown,
                                label = stringResource(R.string.import_sheet_title),
                                description = stringResource(R.string.new_schedule_import_desc),
                                onClick = it,
                            ),
                        ),
                    )
                }
            }
        }
    }

    // 开学日期滚轮弹窗画在浮层之后（组合顺序即绘制顺序）；确认沿用同一套联动：
    // 开始日任意一天可选、平移结束日保持学期长度；结束日同样任意一天都合法
    if (pickerMounted) {
        val (initYear, initMonth, initDay) = pickerInitial.yearMonthDay()
        BottomDateSelectCard(
            visible = pickerVisible,
            onDismiss = { pickerVisible = false },
            onDismissed = {
                pickerMounted = false
                pickerCallback = null
            },
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            hazeState = sheetHazeState,
            initialYear = initYear,
            initialMonth = initMonth,
            initialDay = initDay,
            onConfirm = { year, month, day ->
                pickerVisible = false
                pickerCallback?.invoke(IsoDate.of(year, month, day))
                pickerCallback = null
            },
        )
    }

    // 学期周数横向滚轮弹窗（BottomNumberSelectCard）画在浮层之后（组合顺序即绘制顺序）；
    // 确认把结束日整周平移到目标周数（星期几不变），取消/遮罩/返回只请求关闭，
    // 播完退场才卸载（两段式，同日期轮）
    if (weeksMounted) {
        BottomNumberSelectCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = weeksVisible,
            onDismiss = { weeksVisible = false },
            onDismissed = { weeksMounted = false },
            title = stringResource(R.string.weeks_select_title),
            valueRange = TERM_WEEKS_MIN..TERM_WEEKS_MAX,
            initialValue = weeksInitial,
            unit = stringResource(R.string.unit_week),
            hazeState = sheetHazeState,
            onConfirm = { weeks ->
                weeksVisible = false
                end = endForTotalWeeks(start, end, weeks)
            },
        )
    }
}
