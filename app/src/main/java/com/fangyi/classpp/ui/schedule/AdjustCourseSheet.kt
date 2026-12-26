package com.fangyi.classpp.ui.schedule

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ScheduleError
import com.fangyi.classpp.data.ScheduleValidator
import com.fangyi.classpp.data.coveredByOverrideCards
import com.fangyi.classpp.data.coveredOccurrences
import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.newUuid
import com.fangyi.freshui.component.BottomNumberSelectCard
import com.fangyi.freshui.component.CardSection
import com.fangyi.classpp.ui.components.CourseInfoCard
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SelectionGrid
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SheetInfoBanner
import com.fangyi.freshui.component.SheetTextFieldGroup
import com.fangyi.freshui.component.SheetTextFieldItem
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.SheetSectionSpacingBetween
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.rememberHazeState

/**
 * 调课编辑浮层：把「某门课第 N 周那一次课」移到目标周/星期/节次。
 *
 * 入口复用同一块面板：
 *  - 长按课程卡菜单「调课」→ 原课次默认当前浏览周（该周无课时取最近有课的周）；
 *  - 设置 → 设置调课 → 点某条记录「编辑调课」→ [existingId] 定位已有记录。
 *
 * [schedule] 是**有效课表**：编辑态由调用方传入 `courses = 课程草稿`、
 * `adjustments = 调课草稿` 的副本，保证校验看到的是用户眼前的数据。确认只回调草稿，
 * 真正的落库仍由编辑栏「保存」统一完成；右上「删除」同样只删草稿。
 *
 * 校验口径与 [ScheduleValidator] 完全一致（源课次成立、目标越界、同课次唯一、目标格冲突），
 * 面板内实时提示，确认时再拦一次（Toast）。
 */
@Composable
internal fun AdjustCourseSheet(
    visible: Boolean,
    schedule: Schedule,
    courseId: String,
    /** 长按入口的当前浏览周；编辑已有调课时以记录自身的 fromWeek 为准 */
    initialFromWeek: Int,
    existingId: String? = null,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    onConfirm: (CourseAdjustment) -> Unit,
    onDelete: (() -> Unit)? = null,
) {
    val course = schedule.courses.firstOrNull { it.id == courseId } ?: return
    val existing = remember(existingId, courseId, initialFromWeek, schedule.adjustments) {
        existingId?.let { id -> schedule.adjustments.firstOrNull { it.id == id } }
            ?: schedule.adjustmentFor(courseId, initialFromWeek)
    }

    // 原课次候选：只列这门课真正上课的周（交替课/单双周因此不会给出无效选项）
    val activeWeeks = remember(course.weeks, schedule.totalWeeks) {
        (1..schedule.totalWeeks).filter { course.weeks.contains(it) }
    }
    val preferredSource = existing?.fromWeek ?: initialFromWeek
    val initialSource = remember(activeWeeks, preferredSource) {
        when {
            activeWeeks.isEmpty() -> preferredSource
            preferredSource in activeWeeks -> preferredSource
            else -> activeWeeks.firstOrNull { it >= preferredSource } ?: activeWeeks.last()
        }
    }

    // 目标跨度沿用原课程/已有调课；起始节必须放得下这一跨度
    val span = existing?.toSpan ?: course.span
    val maxStartSlot = (schedule.slotCount - span + 1).coerceAtLeast(1)
    val initialStartSlot = (existing?.toStartSlot ?: course.startSlot).coerceIn(1, maxStartSlot)

    var sourceWeek by rememberSaveable(courseId, existingId) { mutableStateOf(initialSource) }
    var targetWeek by rememberSaveable(courseId, existingId) {
        mutableStateOf(existing?.toWeek ?: initialSource)
    }
    var targetDay by rememberSaveable(courseId, existingId) {
        mutableStateOf(existing?.toDayOfWeek ?: course.dayOfWeek)
    }
    var targetStartSlot by rememberSaveable(courseId, existingId) {
        mutableStateOf(initialStartSlot)
    }
    // 新建时初值 = 原课次（还没改就是 no-op），只有用户动过或编辑已有记录才显示校验错误
    var touched by rememberSaveable(courseId, existingId) { mutableStateOf(false) }
    // 本次课次可单独更换教师/地点：默认原值，null 记录 = 未修改（跟随课程原值）
    var teacherText by rememberSaveable(courseId, existingId) {
        mutableStateOf(existing?.teacher ?: course.teacher)
    }
    var locationText by rememberSaveable(courseId, existingId) {
        mutableStateOf(existing?.location ?: course.location)
    }

    val adjustmentId = remember(courseId, existingId) { existing?.id ?: newUuid() }
    val candidate = CourseAdjustment(
        id = adjustmentId,
        courseId = course.id,
        fromWeek = sourceWeek,
        toWeek = targetWeek,
        toDayOfWeek = targetDay,
        toStartSlot = targetStartSlot,
        toSpan = span,
        teacher = teacherText.trim().takeIf { it != course.teacher },
        location = locationText.trim().takeIf { it != course.location },
        // 调休生成的覆盖卡被编辑时保留覆盖标记，否则改一次目标就会被判成冲突
        overridesExisting = existing?.overridesExisting ?: false,
    )
    // 校验与覆盖课次只看课次几何（周 / 星期 / 起始节 / 节数），与教师、地点文本无关：
    // 按几何字段 remember 一份校验输入，输入教师 / 地点时每个按键不再重跑整张课表的
    // 冲突校验与覆盖扫描
    val validationTarget = remember(
        adjustmentId,
        course.id,
        sourceWeek,
        targetWeek,
        targetDay,
        targetStartSlot,
        span,
        existing?.overridesExisting,
    ) {
        CourseAdjustment(
            id = adjustmentId,
            courseId = course.id,
            fromWeek = sourceWeek,
            toWeek = targetWeek,
            toDayOfWeek = targetDay,
            toStartSlot = targetStartSlot,
            toSpan = span,
            overridesExisting = existing?.overridesExisting ?: false,
        )
    }

    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val weekdayNames = stringArrayResource(R.array.weekdays)
    val validationError = remember(validationTarget, schedule) {
        findAdjustmentError(schedule, validationTarget)
    }
    val errorText = validationError
        ?.takeIf { touched || existing != null }
        ?.toMessage(context)
    // 覆盖卡（调休生成）落到有课的时间：列出会被覆盖的课次，确认后它们当周不再显示、
    // 数据保留，删除本条调课即还原
    val coveredNames = remember(validationTarget, schedule) {
        if (validationTarget.overridesExisting && validationTarget.toSpan >= 1) {
            schedule.coveredOccurrences(validationTarget).map { it.course.name }.distinct()
        } else {
            emptyList()
        }
    }

    val sheetHazeState = rememberHazeState()
    var weekPickerVisible by remember { mutableStateOf(false) }
    var weekPickerMounted by remember { mutableStateOf(false) }
    var slotPickerVisible by remember { mutableStateOf(false) }
    var slotPickerMounted by remember { mutableStateOf(false) }

    fun submit() {
        touched = true
        val error = findAdjustmentError(schedule, candidate)
        if (error != null) {
            AppToasts.show(context, error.toMessage(context))
            return
        }
        onConfirm(candidate)
    }

    BackHandler(enabled = true) { onDismiss() }

    OverlaySheet(
        title = stringResource(
            if (existing != null) R.string.adjust_sheet_edit_title else R.string.adjust_sheet_title,
        ),
        confirmLabel = stringResource(R.string.edit_confirm),
        confirmAtEnd = true,
        onConfirm = { submit() },
        rightAction = if (existing != null && onDelete != null) {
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
        covered = weekPickerVisible || slotPickerVisible,
        onDismissed = onDismissed,
        hazeState = sheetHazeState,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(SheetSectionSpacingBetween)) {
            // 课程信息卡与调休浮层的当天课程行共用同一组件：色条 + 课名 + 教师 · 地点。
            // 教师/地点取**草稿值**（本次课次可单独改，默认原值），编辑输入框在「调到」分组内。
            CourseInfoCard(
                course = course,
                detail = listOfNotNull(
                    teacherText.trim().takeIf { it.isNotBlank() },
                    locationText.trim().takeIf { it.isNotBlank() },
                ).joinToString(" · "),
            )

            CardSection(title = stringResource(R.string.adjust_section_source)) {
                OccurrenceHintCard(
                    schedule = schedule,
                    week = sourceWeek,
                    dayOfWeek = course.dayOfWeek,
                    startSlot = course.startSlot,
                    span = course.span,
                    label = stringResource(
                        R.string.adjust_source_summary,
                        sourceWeek,
                        weekdayNames.getOrElse(course.dayOfWeek - 1) { "" },
                        slotRangeText(course.startSlot, course.span),
                    ),
                )
                if (activeWeeks.isEmpty()) {
                    SheetInfoBanner(text = stringResource(R.string.adjust_no_source_week))
                } else {
                    SelectionGrid(
                        values = (1..schedule.totalWeeks).toList(),
                        labels = (1..schedule.totalWeeks).map { it.toString() },
                        selected = setOf(sourceWeek),
                        blocked = (1..schedule.totalWeeks)
                            .filterNot { course.weeks.contains(it) }
                            .toSet(),
                        onToggle = { week ->
                            // 单周/双周课只能选自己上课的周；blocked 已拦住，这里再防御一次
                            if (course.weeks.contains(week)) {
                                sourceWeek = week
                                touched = true
                            }
                        },
                    )
                }
            }

            CardSection(title = stringResource(R.string.adjust_section_target)) {
                OccurrenceHintCard(
                    schedule = schedule,
                    week = targetWeek,
                    dayOfWeek = targetDay,
                    startSlot = targetStartSlot,
                    span = span,
                    label = stringResource(
                        R.string.adjust_target_summary,
                        targetWeek,
                        weekdayNames.getOrElse(targetDay - 1) { "" },
                        slotRangeText(targetStartSlot, span),
                    ),
                )
                SettingsCard(
                    hazeState = sheetHazeState,
                    items = listOf(
                        SettingsCardItem.Nav(
                            label = stringResource(R.string.adjust_target_week),
                            value = stringResource(R.string.adjust_week_value, targetWeek),
                            onClick = {
                                weekPickerMounted = true
                                weekPickerVisible = true
                            },
                        ),
                        SettingsCardItem.Select(
                            label = stringResource(R.string.adjust_target_day),
                            value = weekdayNames.getOrElse(targetDay - 1) { "" },
                            items = (1..7).map { it to weekdayNames[it - 1] },
                            selectedId = targetDay,
                            onPick = {
                                targetDay = it
                                touched = true
                            },
                        ),
                        SettingsCardItem.Nav(
                            label = stringResource(R.string.adjust_target_slot),
                            value = slotValueText(schedule, targetStartSlot, span),
                            onClick = {
                                slotPickerMounted = true
                                slotPickerVisible = true
                            },
                        ),
                    ),
                )
                // 教师/地点：课程编辑同款两行合并卡；默认原值，仅改这次课次不动课程本身
                SheetTextFieldGroup(
                    fields = listOf(
                        SheetTextFieldItem(
                            label = stringResource(R.string.edit_course_teacher),
                            value = teacherText,
                            onValueChange = { teacherText = it },
                            placeholder = stringResource(R.string.edit_course_teacher_ph),
                            imeAction = ImeAction.Next,
                            onImeAction = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                        SheetTextFieldItem(
                            label = stringResource(R.string.edit_course_location),
                            value = locationText,
                            onValueChange = { locationText = it },
                            placeholder = stringResource(R.string.edit_course_location_ph),
                            imeAction = ImeAction.Done,
                            onImeAction = { focusManager.clearFocus() },
                        ),
                    ),
                )
                if (coveredNames.isNotEmpty()) {
                    SheetInfoBanner(
                        text = stringResource(
                            R.string.adjust_cover_hint,
                            coveredNames.joinToString("、"),
                        ),
                    )
                }
                if (targetDay > schedule.daysPerWeek) {
                    SheetInfoBanner(text = stringResource(R.string.adjust_weekend_hidden))
                }
                errorText?.let { message ->
                    SheetInfoBanner(text = message, isError = true)
                }
            }
        }
    }

    // 目标周滚轮：画在浮层之后（组合顺序即绘制顺序），covered 让本浮层缩小后退
    if (weekPickerMounted) {
        BottomNumberSelectCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = weekPickerVisible,
            onDismiss = { weekPickerVisible = false },
            onDismissed = { weekPickerMounted = false },
            title = stringResource(R.string.adjust_week_picker_title),
            valueRange = 1..schedule.totalWeeks,
            initialValue = targetWeek,
            unit = stringResource(R.string.adjust_unit_week),
            hazeState = sheetHazeState,
            onConfirm = { week ->
                targetWeek = week
                touched = true
                weekPickerVisible = false
            },
        )
    }

    // 目标起始节滚轮：范围只到「放得下整段跨度」的最后一节
    if (slotPickerMounted) {
        BottomNumberSelectCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = slotPickerVisible,
            onDismiss = { slotPickerVisible = false },
            onDismissed = { slotPickerMounted = false },
            title = stringResource(R.string.adjust_slot_picker_title),
            valueRange = 1..maxStartSlot,
            initialValue = targetStartSlot.coerceIn(1, maxStartSlot),
            unit = stringResource(R.string.adjust_unit_slot),
            hazeState = sheetHazeState,
            onConfirm = { slot ->
                targetStartSlot = slot
                touched = true
                slotPickerVisible = false
            },
        )
    }
}

/**
 * 只取「本条候选调课」相关的校验错误：编辑态整份草稿里可能还有别的历史错误，
 * 不能因为别处的问题把当前面板卡死。重复项按 courseId + fromWeek 认领。
 *
 * 校验器对调休生成的**覆盖卡**豁免冲突（整日调休本来就要盖掉目标日的旧卡，否则永远调不过去），
 * 但普通单次调课钻到覆盖卡下面只会「调了却看不见」——这里补一道面板级冲突拦截。
 */
private fun findAdjustmentError(
    schedule: Schedule,
    candidate: CourseAdjustment,
): ScheduleError? {
    val updated = schedule.copy(
        adjustments = schedule.adjustments.filterNot { it.id == candidate.id } + candidate,
    )
    val validatorError = ScheduleValidator.validateCourses(updated).firstOrNull { error ->
        when (error) {
            is ScheduleError.AdjustmentSourceInvalid -> error.adjustmentId == candidate.id
            is ScheduleError.AdjustmentTargetInvalid -> error.adjustmentId == candidate.id
            is ScheduleError.AdjustmentUnchanged -> error.adjustmentId == candidate.id
            is ScheduleError.AdjustmentConflict -> error.adjustmentId == candidate.id
            is ScheduleError.AdjustmentDuplicate ->
                error.courseId == candidate.courseId && error.fromWeek == candidate.fromWeek
            else -> false
        }
    }
    if (validatorError != null || candidate.overridesExisting) return validatorError
    val blocker = schedule.coveredByOverrideCards(candidate).firstOrNull() ?: return null
    return ScheduleError.AdjustmentConflict(
        adjustmentId = candidate.id,
        courseName = schedule.courses.firstOrNull { it.id == candidate.courseId }?.name.orEmpty(),
        conflictName = blocker.course.name,
        dayOfWeek = candidate.toDayOfWeek,
        startSlot = candidate.toStartSlot,
        endSlot = candidate.toStartSlot + candidate.toSpan - 1,
    )
}

/**
 * 课次提示卡：上半行「第 N 周 周X 第 a-b 节」，下半行「YYYY/M/D | 起-止时间」。
 * 原课次与「调到」分组顶部共用同一形态，分别传入源/目标课次的周次与日期。
 */
@Composable
private fun OccurrenceHintCard(
    schedule: Schedule,
    week: Int,
    dayOfWeek: Int,
    startSlot: Int,
    span: Int,
    label: String,
) {
    // 当天真实日期：第 N 周周一 + 星期偏移（与 occurrencesForWeek 同口径）
    val date = remember(week, dayOfWeek, schedule.termStart) {
        schedule.termStart.mondayOfWeek() + (week - 1) * 7 + (dayOfWeek - 1)
    }
    val (year, month, day) = remember(date) { date.yearMonthDay() }
    val dateText = stringResource(R.string.date_slash_format, year, month, day)
    // 节次时间：起节开始 → 末节结束；节次数据缺失时只显示日期
    val start = schedule.slots.getOrNull(startSlot - 1)
    val end = schedule.slots.getOrNull(startSlot + span - 2)
    val timeRange = if (start != null && end != null) {
        stringResource(R.string.time_range_format, start.startTime, end.endTime)
    } else {
        null
    }
    SettingsCard(
        items = listOf(
            SettingsCardItem.Custom(
                label = label,
                description = if (timeRange == null) {
                    dateText
                } else {
                    stringResource(R.string.adjust_occurrence_date_time, dateText, timeRange)
                },
            ),
        ),
    )
}

/** 「第 a-b 节」/「第 a 节」：列表与编辑面板共用 */
@Composable
internal fun slotRangeText(startSlot: Int, span: Int): String =
    if (span <= 1) {
        stringResource(R.string.slot_format, startSlot)
    } else {
        stringResource(R.string.slot_range_format, startSlot, startSlot + span - 1)
    }

/** 「第 a 节 · 08:00-09:40」；节次时间非法时退回纯节次文案 */
@Composable
private fun slotValueText(schedule: Schedule, startSlot: Int, span: Int): String {
    val start = schedule.slots.getOrNull(startSlot - 1)
    val end = schedule.slots.getOrNull(startSlot + span - 2)
    val range = if (start != null && end != null) {
        stringResource(R.string.time_range_format, start.startTime, end.endTime)
    } else {
        null
    }
    return if (range == null) {
        stringResource(R.string.adjust_slot_value, startSlot)
    } else {
        stringResource(R.string.adjust_slot_with_time, startSlot, range)
    }
}
