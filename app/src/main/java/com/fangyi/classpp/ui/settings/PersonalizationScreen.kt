package com.fangyi.classpp.ui.settings

import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ScheduleRepository
import com.fangyi.classpp.data.model.Schedule
import com.fangyi.classpp.data.model.occupiedSlotIds
import com.fangyi.freshui.component.BottomColorSelectCard
import com.fangyi.freshui.component.BottomSelectCard
import com.fangyi.freshui.component.BottomSelectSheet
import com.fangyi.freshui.component.BottomTextFieldCard
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.rememberPopupActionGate
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SettingsInfoHeaderCard
import com.fangyi.freshui.component.SheetBottomSlack
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.LocalPageOverlayActive
import com.fangyi.freshui.motion.LocalPageOverlayPrewarm
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PressShade
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.rememberOffsetOverscrollEffect
import com.fangyi.classpp.ui.schedule.CardHeightPreferences
import com.fangyi.classpp.ui.schedule.CardHeightScales
import com.fangyi.classpp.ui.schedule.CourseCardCornerPreferences
import com.fangyi.classpp.ui.schedule.CourseCardTextScalePreferences
import com.fangyi.classpp.ui.schedule.DefaultTimeSlots
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundMode
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundSettings
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundStore
import com.fangyi.classpp.ui.schedule.ScheduleCardStyle
import com.fangyi.classpp.ui.schedule.ScheduleColorMode
import com.fangyi.classpp.ui.schedule.ScheduleTopBarBlurStyle
import com.fangyi.classpp.ui.schedule.cardHeightBounds
import com.fangyi.classpp.ui.schedule.referenceDurationMinutes
import com.fangyi.classpp.ui.schedule.toUiSlots
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.DefaultAccentSpec
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.RowCardPaddingHorizontal
import com.fangyi.freshui.theme.RowCardPaddingVertical
import com.fangyi.freshui.theme.ThemeAccent
import com.fangyi.freshui.theme.ThemeMode
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.theme.isDarkTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * 个性化子页（设置 → 个性化）：由 [SettingsScreen] 以整页覆盖转场组合在根页之上
 * （与设置页覆盖层同源，见 ui.motion 的 PageOverlayTransition），返回按钮/返回键经 [onBack] 回到设置根页。
 *
 * 骨架与设置根页同构（Scaffold + 滚动内容列 + 顶栏叠加），正文承载 app 级外观与个性化设置：
 * 「颜色模式」三选一（跟随系统/浅色/深色，[themeMode] / [onThemeModeChange]），
 * 行尾显示当前模式，点行唤起 [ThemeModeSelectCard] 选择卡，确认并等收起动画播完才全局生效；
 * 「主题色」八档预设 + 已保存自定义色球 + 末位「自定义」渐变球（[themeAccent] /
 * [onThemeAccentChange]），点行唤起色球弹卡，渐变球再进 HSV 选色卡（卡内实时预览派生
 * 效果），选色卡内「保存自定义颜色」先生成命名（选色卡退场后出现输入卡），确认保存并
 * 自动应用，已保存色随后作为独立色球出现在色球卡；「课表」分组为课程卡片高度滑条（[cardHeights] /
 * [onCardHeightsChange]，调节**用户倍率**：网格行高随每节课实际时长伸缩，倍率整体缩放；
 * 滑条可调下限 = 当前课表最短一节与「显示教师」开关触发卡片最低高度所需倍率，
 * 见 [ScheduleSection]；
 * 5 天 / 7 天模式各存一份，由 [repository] 激活课表的天数决定当前编辑哪份）
 * 与课程卡片圆角滑条（[cardCornerRadius] / [onCardCornerRadiusChange]，0–16dp、
 * 默认 6dp，走 shapes 库连续曲率圆滑圆角，见 [ScheduleSection]）
 * 与课程卡片字号滑条（[cardTextScale] / [onCardTextScaleChange]，80%–150%、默认 100%，
 * 课程标题 12sp 与地点/教师/备注 11sp 同倍率缩放、比例不变，见 [ScheduleSection]）
 * 及「显示教师」开关（[showTeacher] / [onShowTeacherChange]，控制课程卡片上教师行的显隐）
 * 与「显示课程备注」开关（[showCourseNote] / [onShowCourseNoteChange]，默认开启，
 * 备注作为最低优先级内容只在卡片有剩余空间时显示，描述中注明局限）；
 * 背景图在场时另有「课表颜色模式」选择行（[scheduleColorMode] /
 * [onScheduleColorModeChange]，跟随壁纸/浅色/深色，见 [ScheduleSection]）。
 * 「待办」分组为收集箱「瀑布流视图」开关（[todoMasonry] / [onTodoMasonryChange]）：
 * 开启时收集箱非空分组达 3 个后自动两列瀑布流，关闭后始终整宽竖排（默认开启，
 * 保持既有布局行为，设置项只提供关闭入口）。
 * 「通用」分组为「默认首页」选择行（[defaultHome] / [onDefaultHomeChange]）：点行弹出
 * 三选一菜单（日程/课表/待办），选中即落盘，下一次冷启动以该页为初始落页（旋转等
 * 进程内重建由 TabPagerState 的 Saver 恢复上次选中页，不受它影响；持久化见
 * [DefaultHomePagePreferences]）。
 * 「日程」分组（页末）为「显示逾期待办」开关（[showOverdueTodos] /
 * [onShowOverdueTodosChange]）：决定日程页是否显示相对查看日已逾期的待办。关闭（默认）
 * 时只显示查看日起 2 天内截止的（查看日当天未逾期的照常显示），开启后恢复「逾期始终
 * 在场」原口径。持久化见 [AgendaPreferences]。
 * 后续外观类设置项（字号、图标风格等）继续加入本页。
 */
@Composable
fun PersonalizationScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    themeMode: ThemeMode = ThemeMode.System,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    themeAccent: AccentSpec = DefaultAccentSpec,
    onThemeAccentChange: (AccentSpec) -> Unit = {},
    repository: ScheduleRepository? = null,
    // State 实例透传（本层不读 .value，值只在 ScheduleSection 叶子内读）：
    // 拖动滑条时本页整体 skip，只有滑条卡片子树每帧重组
    cardHeights: State<CardHeightScales> = mutableStateOf(CardHeightScales()),
    onCardHeightsChange: (CardHeightScales) -> Unit = {},
    // 课程卡片圆角（dp；State 实例透传纪律同上，值只在 ScheduleSection 叶子内读）
    cardCornerRadius: State<Float> = mutableStateOf(CourseCardCornerPreferences.DefaultRadius),
    onCardCornerRadiusChange: (Float) -> Unit = {},
    // 课程卡片文字大小倍率（State 实例透传纪律同上，值只在 ScheduleSection 叶子内读）
    cardTextScale: State<Float> = mutableStateOf(CourseCardTextScalePreferences.DefaultScale),
    onCardTextScaleChange: (Float) -> Unit = {},
    // 课程卡片「显示教师」开关（State 实例透传纪律同上）
    showTeacher: State<Boolean> = mutableStateOf(true),
    onShowTeacherChange: (Boolean) -> Unit = {},
    // 课程卡片「显示课程备注」开关（State 实例透传纪律同上；兜底值与偏好默认一致为开启）
    showCourseNote: State<Boolean> = mutableStateOf(true),
    onShowCourseNoteChange: (Boolean) -> Unit = {},
    // 网格线显示开关（State 实例透传纪律同上）
    showGridLines: State<Boolean> = mutableStateOf(true),
    onShowGridLinesChange: (Boolean) -> Unit = {},
    // 课表样式选择行（State 实例透传纪律同上，值只在 ScheduleSection 叶子内读）
    scheduleCardStyle: State<ScheduleCardStyle> = mutableStateOf(ScheduleCardStyle.SimplePremium),
    onScheduleCardStyleChange: (ScheduleCardStyle) -> Unit = {},
    // 课表页背景图设置（State 实例透传纪律同上，值只在 ScheduleSection 叶子内读）：
    // 无背景 / 相册自定义图片 / 跟随日程页台历图
    scheduleBackground: State<ScheduleBackgroundSettings> =
        mutableStateOf(ScheduleBackgroundSettings()),
    onScheduleBackgroundChange: (ScheduleBackgroundSettings) -> Unit = {},
    // 课表颜色模式（有背景图时生效；State 实例透传纪律同上，值只在 ScheduleSection 叶子内读）
    scheduleColorMode: State<ScheduleColorMode> =
        mutableStateOf(ScheduleColorMode.FollowWallpaper),
    onScheduleColorModeChange: (ScheduleColorMode) -> Unit = {},
    // 材质模式（玻璃 / 磨砂 / 普通；State 实例透传纪律同上，值只在 ColorModeSection
    // 与选择卡叶子内读；兜底值与 MaterialPreferences 默认一致为磨砂）
    materialMode: State<MaterialMode> = mutableStateOf(MaterialMode.Frosted),
    onMaterialModeChange: (MaterialMode) -> Unit = {},
    // 待办收集箱「瀑布流视图」开关（State 实例透传纪律同上，值只在 TodoSection 叶子内读）
    todoMasonry: State<Boolean> = mutableStateOf(true),
    onTodoMasonryChange: (Boolean) -> Unit = {},
    // 日程页「其他日期显示逾期待办」开关（State 实例透传纪律同上，值只在 AgendaSection 叶子内读）
    showOverdueTodos: State<Boolean> = mutableStateOf(false),
    onShowOverdueTodosChange: (Boolean) -> Unit = {},
    // 「默认首页」三选一（State 实例透传纪律同上，值只在 GeneralSection 叶子内读）
    defaultHome: State<DefaultHomePage> = mutableStateOf(DefaultHomePage.Timetable),
    onDefaultHomeChange: (DefaultHomePage) -> Unit = {},
    // 浮层顶栏模糊开关（State 实例透传纪律同上，值只在 ColorModeSection 叶子内读）
    overlayTopBarBlur: State<Boolean> = mutableStateOf(false),
    onOverlayTopBarBlurChange: (Boolean) -> Unit = {},
    // 液态拖拽软硬程度（State 实例透传纪律同上，值只在 LiquidSoftnessCard 叶子内读；
    // 兜底值与偏好默认一致为标准手感）
    liquidSoftness: State<Float> = mutableStateOf(Motion.LiquidSoftnessDefault),
    onLiquidSoftnessChange: (Float) -> Unit = {},
    // 设置页任一覆盖层（外层 + 各子页）是否正在转场：顶栏据此冻结重放就位帧
    settingsTransforming: () -> Boolean = { false },
) {
    // 当前激活课表决定滑条编辑 5 天还是 7 天那份倍率（两份各存、互不覆盖）；
    // 无课表（加载中/空）回退 5 天
    val schedule by remember(repository) {
        repository?.activeSchedule ?: MutableStateFlow<Schedule?>(null)
    }.collectAsState()
    val daysPerWeek = schedule?.daysPerWeek ?: 5
    // 滑条倍率区间按当前课表「有课节次最长节」推导（见 ScheduleSection）；无课表按默认作息
    val slots = remember(schedule) { schedule?.slots?.toUiSlots() ?: DefaultTimeSlots }
    val cardHeightReferenceMinutes = remember(schedule, slots) {
        slots.referenceDurationMinutes(
            occupiedSlotIds(
                courses = schedule?.courses.orEmpty(),
                adjustments = schedule?.adjustments.orEmpty(),
            ),
        )
    }
    // 采样源提到 Scaffold 之外：主题色弹卡挂在页面末尾，也要用它对页面做卡片磨砂
    val hazeState = rememberHazeState()
    val darkTheme = MaterialTheme.isDarkTheme
    val context = LocalContext.current
    // 色球用当前深浅档的主色；预设八档固定，按深浅缓存列表实例
    val accentSwatches = remember(darkTheme) {
        ThemeAccent.entries.map { it.primary(darkTheme) }
    }
    // 已保存自定义主题色：排在八档预设之后、自定义渐变色球之前，各占一颗实色球；
    // 打开色球卡与保存成功后刷新（导入备份后的变化也在打开时读到）
    var savedAccentColors by remember {
        mutableStateOf(SavedAccentColorsPreferences.load(context))
    }
    val savedSwatches = remember(savedAccentColors) { savedAccentColors.map { it.seed } }
    val accentSwatchColors = remember(accentSwatches, savedSwatches) {
        accentSwatches + savedSwatches
    }
    // 主题色行尾名称：命中已保存自定义色时显示其名称，否则按预设名/「自定义」显示
    val themeAccentName = when (val spec = themeAccent) {
        is AccentSpec.Preset -> stringResource(spec.accent.labelRes)
        is AccentSpec.Custom -> savedAccentColors
            .firstOrNull { it.seed.toArgb() == spec.seed.toArgb() }
            ?.name
            ?: stringResource(spec.labelRes)
    }
    var accentPickerMounted by rememberSaveable { mutableStateOf(false) }
    var accentPickerVisible by rememberSaveable { mutableStateOf(false) }
    // 色球卡点「自定义」→ 等色球卡退场播完再开选色卡，两张弹卡不叠在同一帧
    var customPickerMounted by rememberSaveable { mutableStateOf(false) }
    var customPickerVisible by rememberSaveable { mutableStateOf(false) }
    var pendingOpenCustomPicker by rememberSaveable { mutableStateOf(false) }
    // 命名输入卡的用途：保存新色（选色卡先退场，确认后保存并自动应用）/ 重命名已保存色
    var namingIntent by remember { mutableStateOf<AccentNamingIntent?>(null) }
    var pendingApplySeed by remember { mutableStateOf<Color?>(null) }
    var namingMounted by rememberSaveable { mutableStateOf(false) }
    var namingVisible by rememberSaveable { mutableStateOf(false) }
    var namingDraft by remember { mutableStateOf("") }
    // 已保存色球的长按菜单（重命名 / 删除）：锚点取被长按球的窗口坐标，退场播完才清。
    // 菜单的模糊采样源 = 色球卡内容（独立于页面源：菜单盖在弹卡上，被采样的是弹卡自身）；
    // 删除会重写该源，落库经 gate 延后到菜单退场播完（Haze 活采样期间源结构不可重写）
    val swatchMenuHazeState = rememberHazeState()
    val savedColorMenuGate = rememberPopupActionGate()
    var savedColorMenuIndex by remember { mutableStateOf<Int?>(null) }
    var savedColorMenuAnchor by remember { mutableStateOf(Rect.Zero) }
    var savedColorMenuExpanded by remember { mutableStateOf(false) }
    var modePickerMounted by rememberSaveable { mutableStateOf(false) }
    var modePickerVisible by rememberSaveable { mutableStateOf(false) }
    var materialPickerMounted by rememberSaveable { mutableStateOf(false) }
    var materialPickerVisible by rememberSaveable { mutableStateOf(false) }
    Scaffold(
        modifier = modifier,
        // 统一不避让横向 inset：内容全宽出血（左右顶到屏幕边缘）；纵向由内容与顶栏自理（同设置根页）
        contentWindowInsets = WindowInsets(0),
    ) { contentPadding ->
        // contentWindowInsets = WindowInsets(0)：padding 恒为 0，显式消费以满足 Scaffold 内距约定
        // 顶栏叠在内容之上：内容整屏铺开（hazeSource），首屏经 topBarHeight 内缩到顶栏之下，
        // 上滑时从顶栏背后滚过，顶栏用 Haze 对其做自上而下的渐变背景模糊
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            // 顶栏磨砂与返回按钮的玻璃同一个采样源：正文列挂 hazeSource，按钮在顶栏层
            var topBarHeight by remember { mutableStateOf(0.dp) }
            val density = LocalDensity.current
            // 滚动状态上提：冻结键要读滚动位置
            val scrollState = rememberScrollState()
            // 滚动位置不跨次留存：本页退场播完后滚回顶部，下次进入从顶部开始
            ResetScrollWhenHidden(LocalPageOverlayActive.current, scrollState)
            // 标题渐显要把过滚动算进内容位移（可滚页面读边缘橡皮筋，不足一屏读整页橡皮筋）
            val overscrollEffect = rememberOffsetOverscrollEffect()
            // 预热帧也要挂 Haze；隐藏态不录制，保留上一次活跃期的就位帧
            val hazeActive = LocalPageOverlayActive.current || LocalPageOverlayPrewarm.current
            val freezeEpoch = LocalSettingsFreezeEpoch.current
            val freezeKey: () -> Any = remember(darkTheme, themeAccent, scrollState, freezeEpoch) {
                {
                    SettingsTopBarFreezeKey(
                        page = SettingsPage.Personalization,
                        darkTheme = darkTheme,
                        topBarHeight = topBarHeight,
                        scroll = scrollState.value,
                        epoch = freezeEpoch,
                        inputs = listOf(
                            cardHeights.value,
                            cardCornerRadius.value,
                            cardTextScale.value,
                            showTeacher.value,
                            showCourseNote.value,
                            showGridLines.value,
                            scheduleCardStyle.value,
                            materialMode.value,
                            overlayTopBarBlur.value,
                            liquidSoftness.value,
                            todoMasonry.value,
                            showOverdueTodos.value,
                            defaultHome.value,
                            themeMode,
                            themeAccent,
                        ),
                    )
                }
            }
            // 手势条（小白条）区域：内容可铺到屏幕底，末尾留出这段避免被遮挡
            val navBarPadding = LocalNavigationBarHeight.current

            // 采样源始终存在：正文列挂 hazeSource，顶栏背后才有内容可采（不可省）
            SettingsScrollContent(
                scrollState = scrollState,
                overscrollEffect = overscrollEffect,
                hazeState = hazeState,
                topPadding = topBarHeight + TopBarContentGap,
                bottomPadding = navBarPadding + SheetBottomSlack,
                // 转场期禁滚：冻结键含滚动位置，滚动会让键失配回退实时 Haze
                scrollBlocked = settingsTransforming,
            ) {
                ColorModeSection(
                    mode = themeMode,
                    onThemeModeClick = {
                        modePickerMounted = true
                        modePickerVisible = true
                    },
                    themeAccentName = themeAccentName,
                    onThemeAccentClick = {
                        // 每次打开都重读已保存色：保存/备份恢复后色球即时对齐
                        savedAccentColors = SavedAccentColorsPreferences.load(context)
                        accentPickerMounted = true
                        accentPickerVisible = true
                    },
                    materialMode = materialMode,
                    onMaterialModeClick = {
                        materialPickerMounted = true
                        materialPickerVisible = true
                    },
                    overlayTopBarBlur = overlayTopBarBlur,
                    onOverlayTopBarBlurChange = onOverlayTopBarBlurChange,
                    liquidSoftness = liquidSoftness,
                    onLiquidSoftnessChange = onLiquidSoftnessChange,
                )
                GeneralSection(
                    defaultHome = defaultHome,
                    onDefaultHomeChange = onDefaultHomeChange,
                    hazeState = hazeState,
                )
                ScheduleSection(
                    daysPerWeek = daysPerWeek,
                    referenceDurationMinutes = cardHeightReferenceMinutes,
                    title = stringResource(R.string.section_schedule),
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
                    scheduleCardStyle = scheduleCardStyle,
                    onScheduleCardStyleChange = onScheduleCardStyleChange,
                    scheduleBackground = scheduleBackground,
                    onScheduleBackgroundChange = onScheduleBackgroundChange,
                    scheduleColorMode = scheduleColorMode,
                    onScheduleColorModeChange = onScheduleColorModeChange,
                    hazeState = hazeState,
                )
                TodoSection(
                    masonryView = todoMasonry,
                    onMasonryViewChange = onTodoMasonryChange,
                )
                AgendaSection(
                    showOverdueTodos = showOverdueTodos,
                    onShowOverdueTodosChange = onShowOverdueTodosChange,
                )
            }

            SettingsTopBar(
                title = stringResource(R.string.settings_personalization),
                onBack = onBack,
                // 子页在覆盖层隐藏时仍常驻组合、整页停在屏外：只在活跃期挂 Haze 效果，
                // 避免对屏外页面做源捕获/模糊（Haze 2 下会触发 RenderThread 递归崩溃）
                hazeState = if (hazeActive) hazeState else null,
                freezeKey = freezeKey,
                recordWhen = { hazeActive },
                isTransforming = settingsTransforming,
                titleAlpha = rememberSettingsTitleAlpha(scrollState, overscrollEffect),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .onGloballyPositioned { coords ->
                        // 顶栏实测高度 = 内容首屏内缩量（px → dp）
                        topBarHeight = with(density) { coords.size.height.toFloat().toDp() }
                    },
            )
        }
    }

    // 颜色模式 / 主题色弹卡挂在页面末尾（Scaffold 之后）：都是确认才交回并全局生效。
    // 模式切换与自定义主题色在卡片收起动画播完（onDismissed）才应用，避免弹卡自己在
    // 退场途中先变色；预设色球沿既有行为在确认时立即交回
    var pendingThemeMode by remember { mutableStateOf<ThemeMode?>(null) }
    var pendingMaterialMode by remember { mutableStateOf<MaterialMode?>(null) }
    var pendingCustomSeed by remember { mutableStateOf<Color?>(null) }
    if (modePickerMounted) {
        ThemeModeSelectCard(
            visible = modePickerVisible,
            mode = themeMode,
            onDismiss = { modePickerVisible = false },
            onDismissed = {
                modePickerMounted = false
                pendingThemeMode?.let { picked ->
                    pendingThemeMode = null
                    onThemeModeChange(picked)
                }
            },
            hazeState = hazeState,
            onConfirm = { picked ->
                // 先记下选择并请求收起，应用延迟到退场播完（见 onDismissed）
                pendingThemeMode = picked
                modePickerVisible = false
            },
        )
    }
    if (materialPickerMounted) {
        MaterialModeSelectCard(
            visible = materialPickerVisible,
            mode = materialMode,
            onDismiss = { materialPickerVisible = false },
            onDismissed = {
                materialPickerMounted = false
                pendingMaterialMode?.let { picked ->
                    pendingMaterialMode = null
                    onMaterialModeChange(picked)
                }
            },
            hazeState = hazeState,
            onConfirm = { picked ->
                // 同样等弹卡退场播完再应用，避免弹卡自己在退场途中换材质
                pendingMaterialMode = picked
                materialPickerVisible = false
            },
        )
    }
    if (accentPickerMounted) {
        BottomColorSelectCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = accentPickerVisible,
            onDismiss = { accentPickerVisible = false },
            onDismissed = {
                accentPickerMounted = false
                if (pendingOpenCustomPicker) {
                    pendingOpenCustomPicker = false
                    customPickerMounted = true
                    customPickerVisible = true
                }
                // 重命名：色球卡退场播完后，命名输入卡再出现（两张弹卡不叠同一帧）
                if (namingIntent is AccentNamingIntent.Rename) {
                    namingMounted = true
                    namingVisible = true
                }
            },
            title = stringResource(R.string.appearance_theme_accent),
            // 八档预设 + 已保存自定义色（实色球）+ 末位「自定义」渐变球
            colors = accentSwatchColors,
            selectedIndex = when (val spec = themeAccent) {
                is AccentSpec.Preset -> ThemeAccent.entries.indexOf(spec.accent)
                is AccentSpec.Custom -> {
                    // 命中已保存色则高亮对应色球，否则高亮末位「自定义」渐变球
                    val savedIndex = savedAccentColors.indexOfFirst {
                        it.seed.toArgb() == spec.seed.toArgb()
                    }
                    if (savedIndex >= 0) {
                        ThemeAccent.entries.size + savedIndex
                    } else {
                        ThemeAccent.entries.size + savedAccentColors.size
                    }
                }
            },
            extraSwatch = { CustomAccentSwatch() },
            onExtraSwatch = {
                pendingOpenCustomPicker = true
                accentPickerVisible = false
            },
            // 已保存色球支持长按菜单（预设/末位渐变球不挂长按，长按无触感反馈）
            onLongSelect = { index, anchor ->
                val savedIndex = index - ThemeAccent.entries.size
                if (savedIndex in savedAccentColors.indices) {
                    savedColorMenuAnchor = anchor
                    savedColorMenuIndex = savedIndex
                    savedColorMenuExpanded = true
                }
            },
            longSelectable = { index ->
                (index - ThemeAccent.entries.size) in savedAccentColors.indices
            },
            // 色球内容作为长按菜单的磨砂采样源（与卡片自身的页面磨砂分开）
            contentHazeState = swatchMenuHazeState,
            hazeState = hazeState,
            onConfirm = { index ->
                accentPickerVisible = false
                when {
                    index < ThemeAccent.entries.size ->
                        onThemeAccentChange(AccentSpec.Preset(ThemeAccent.entries[index]))
                    index < ThemeAccent.entries.size + savedAccentColors.size ->
                        onThemeAccentChange(
                            AccentSpec.Custom(
                                savedAccentColors[index - ThemeAccent.entries.size].seed,
                            ),
                        )
                    // 末位「自定义」球只经 onExtraSwatch 打开选色卡，确认不会带出该索引
                }
            },
        )
    }
    if (customPickerMounted) {
        AccentColorPickerCard(
            visible = customPickerVisible,
            initialColor = when (val spec = themeAccent) {
                is AccentSpec.Custom -> spec.seed
                // 种子语义 = 浅色主色：从预设进入时以浅色档为初值，不随当前深浅漂移
                is AccentSpec.Preset -> spec.accent.primary(false)
            },
            darkTheme = darkTheme,
            onDismiss = { customPickerVisible = false },
            onDismissed = {
                customPickerMounted = false
                pendingCustomSeed?.let { seed ->
                    pendingCustomSeed = null
                    onThemeAccentChange(AccentSpec.Custom(seed))
                }
                // 保存请求：选色卡退场播完后，命名输入卡再出现（两张弹卡不叠同一帧）
                if (namingIntent is AccentNamingIntent.Save) {
                    namingDraft = ""
                    namingMounted = true
                    namingVisible = true
                }
            },
            hazeState = hazeState,
            onConfirm = { seed ->
                // 先记下种子并请求收起，应用延迟到退场播完（见 onDismissed）
                pendingCustomSeed = seed
                customPickerVisible = false
            },
            onSaveRequested = { seed ->
                // 量化到与落盘一致的不透明 ARGB：保存/应用后能与色球精确对上
                namingIntent = AccentNamingIntent.Save(Color(seed.copy(alpha = 1f).toArgb()))
                customPickerVisible = false
            },
        )
    }
    // 颜色命名输入弹卡：保存自定义色（选色卡退场后）与重命名已保存色（色球卡退场后）
    // 共用；保存/重命名确认后都自动应用该颜色（应用延迟到本卡退场播完）
    if (namingMounted) {
        BottomTextFieldCard(
            cancelLabel = stringResource(R.string.settings_cancel),
            confirmLabel = stringResource(R.string.edit_confirm),
            visible = namingVisible,
            onDismiss = { namingVisible = false },
            onDismissed = {
                namingMounted = false
                namingIntent = null
                pendingApplySeed?.let { seed ->
                    pendingApplySeed = null
                    onThemeAccentChange(AccentSpec.Custom(seed))
                }
            },
            title = stringResource(R.string.appearance_accent_naming_title),
            placeholder = stringResource(R.string.appearance_accent_naming_hint),
            value = namingDraft,
            onValueChange = { namingDraft = it },
            confirmEnabled = namingDraft.trim().isNotEmpty(),
            hazeState = hazeState,
            onConfirm = {
                namingVisible = false
                val name = namingDraft.trim()
                val intent = namingIntent
                namingIntent = null
                if (intent != null && name.isNotEmpty()) {
                    when (intent) {
                        is AccentNamingIntent.Save -> {
                            SavedAccentColorsPreferences.add(
                                context,
                                SavedAccentColor(name, intent.seed),
                            )
                            savedAccentColors = SavedAccentColorsPreferences.load(context)
                            AppToasts.show(
                                context,
                                context.getString(R.string.appearance_accent_saved_toast, name),
                            )
                            pendingApplySeed = intent.seed
                        }
                        is AccentNamingIntent.Rename -> {
                            val updated = savedAccentColors.toMutableList()
                            val target = updated.getOrNull(intent.index)
                            if (target != null) {
                                updated[intent.index] = target.copy(name = name)
                                SavedAccentColorsPreferences.save(context, updated)
                                savedAccentColors = updated
                                // 重命名确认后自动切换为该颜色（应用延迟到输入卡退场播完）
                                pendingApplySeed = target.seed
                            }
                        }
                    }
                }
            },
        )
    }
    // 已保存色球的长按菜单：锚点保留到退场播完（项目既有两态生命周期约定）；
    // 重命名等菜单退场再开命名输入卡，删除与收起同帧执行
    if (savedColorMenuIndex != null) {
        SavedColorMenuPopup(
            anchor = savedColorMenuAnchor,
            expanded = savedColorMenuExpanded,
            // 采样色球卡内容（页面源隔着不透明弹卡，采出来不是菜单背后的画面）
            hazeState = swatchMenuHazeState,
            onDismiss = { savedColorMenuExpanded = false },
            onRename = {
                val index = savedColorMenuIndex
                val target = index?.let { savedAccentColors.getOrNull(it) }
                if (index != null && target != null) {
                    namingDraft = target.name
                    namingIntent = AccentNamingIntent.Rename(index)
                    // 色球卡先退场，退场播完再开命名输入卡（见色球卡 onDismissed）
                    accentPickerVisible = false
                }
                savedColorMenuExpanded = false
            },
            onDelete = {
                // 删除 = 同帧重写被采样的色球卡内容：落库经 gate 延后到菜单退场播完
                val index = savedColorMenuIndex
                if (index != null) {
                    savedColorMenuGate.defer {
                        if (index in savedAccentColors.indices) {
                            val updated = savedAccentColors.toMutableList()
                                .apply { removeAt(index) }
                            SavedAccentColorsPreferences.save(context, updated)
                            savedAccentColors = updated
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
}

/**
 * 已保存自定义色球的长按菜单：重命名 + 删除。删除项 `destructive`（error 色 +
 * 自动前补分割线，项目一贯的危险项处理）；材质走 [PopupMenuPopup] 共享宿主，
 * [hazeState] 传页面采样源。
 */
@Composable
private fun SavedColorMenuPopup(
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
private sealed interface AccentNamingIntent {
    data class Save(val seed: Color) : AccentNamingIntent
    data class Rename(val index: Int) : AccentNamingIntent
}

/** 自定义主题色入口的彩虹渐变球：排在八档预设与已保存色球之后（选中环由色球卡统一绘制） */
@Composable
internal fun CustomAccentSwatch() {
    val brush = remember {
        Brush.sweepGradient(
            (0..6).map { index -> Color.hsv((index * 60f) % 360f, 0.85f, 1f) },
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .clip(CircleShape)
            .background(brush),
    )
}

/**
 * 「通用」分组：「默认首页」选择行单独一张卡（[defaultHome] / [onDefaultHomeChange]），
 * 行尾显示当前选择，点行弹出三选一菜单（日程/课表/待办，行文案复用底部导航页签标签）。
 * 选中即落盘（[DefaultHomePagePreferences]），下一次冷启动以该页为初始落页；旋转等
 * 进程内重建由 TabPagerState 的 Saver 恢复上次选中页，通知点击落页也不受它影响。
 *
 * State 实例由调用方透传、值只在本叶子读取：切换选择只重组本卡片，不牵动整页
 * （同 ScheduleSection / TodoSection 的透传纪律）。菜单选值随选重写本行内容，
 * 防护内建于 [SettingsCardItem.Select]（重写延后到菜单退场播完，见 SelectMenu）。
 * [hazeState] 转给选择行菜单做背景模糊（页面滚动内容即其采样源）。
 */
@Composable
private fun GeneralSection(
    defaultHome: State<DefaultHomePage>,
    onDefaultHomeChange: (DefaultHomePage) -> Unit,
    hazeState: HazeState,
) {
    // 值读取点（叶子）：切换选择只重组本卡片
    val current = defaultHome.value
    CardSection(title = stringResource(R.string.section_general)) {
        SettingsCard(
            // 选择行菜单的磨砂采样源：页面自己的 hazeState（正文列即其采样源，
            // 与通知页 Select 行同款接线）；不传菜单退化为不透明白卡
            hazeState = hazeState,
            items = listOf(
                SettingsCardItem.Select(
                    label = stringResource(R.string.default_home_page),
                    description = stringResource(R.string.default_home_page_desc),
                    value = stringResource(current.labelRes),
                    // 选项 id 用 labelRes：三档各占一个字符串资源，天然互异且随语言切换
                    items = DefaultHomePage.entries.map { page ->
                        page.labelRes to stringResource(page.labelRes)
                    },
                    selectedId = current.labelRes,
                    onPick = { labelRes ->
                        DefaultHomePage.entries.firstOrNull { it.labelRes == labelRes }
                            ?.let(onDefaultHomeChange)
                    },
                ),
            ),
        )
    }
}

/**
 * 「课表」分组：课程卡片高度滑条 + 课程卡片圆角滑条 + 课程卡片字号滑条
 * + 「显示教师」「显示网格线」双开关 + 课表样式选择行，三条滑条同卡（「卡片外观」），
 * 开关卡与样式卡各占一张独立卡片
 * （CardSection 卡间距分隔）。本分组同时是个性化子页与课表页「课表外观」浮层
 * （[com.fangyi.classpp.ui.schedule.ScheduleAppearanceSheet]）的共用内容：浮层内
 * [title] 传 null（浮层顶栏已有标题，不再重复分组标题），个性化页传「课表」。
 * 高度滑条调节**用户倍率**
 * （存储范围 [CardHeightPreferences.StorageRange]，常规上限 [CardHeightPreferences.NominalMaxScale]
 * = 2.0，默认 1.0 = 基准行高）：网格行高随每节课实际时长伸缩（见
 * [com.fangyi.classpp.ui.schedule.slotRowHeight]），倍率整体缩放。
 * 可调区间由 [cardHeightBounds] 按当前课表实算：下限 = 参考节（有课节次里的最长节）刚好
 * 触及最低高度的倍率（向上取整到 0.01），短节到达行高下限后单行钳制、不再抬高全局下限；
 * 极短课表的下限超过常规上限时自适应上抬上限，保证滑条区间不塌缩。
 * 显示值与网格渲染共用同一份区间钳制；自动钳制不写库，课表结构恢复后自动还原。
 * 值等于 100% 时右上显示「默认」，否则显示百分比。5 天 / 7 天模式各存一份倍率
 * （[daysPerWeek] 决定当前编辑哪份），切换模式互不覆盖。圆角滑条（[cardCornerRadius] /
 * [onCardCornerRadiusChange]）为全局单值 0–16dp、默认 6dp，以 1dp 为步进，右上显示
 * 「6dp」形式的当前值；课程卡与编辑态添加卡共用同一圆角（shapes 库连续曲率）。
 * 字号滑条（[cardTextScale] / [onCardTextScaleChange]）为全局单值 80%–150%、默认 100%，
 * 以 1% 为步进，右上显示「默认」或百分比；课程标题与地点/教师/备注共用倍率、保持 12:11
 * 比例，起止时间不参与；字号放大后卡片高度滑条下限与网格最小行高同步上抬。
 * 开关控制课程卡片上教师行的显隐
 * （[TeacherDisplayPreferences]），关闭后地点行上移、行高预算自动归还课程名/地点，
 * 最低高度（60→44dp）与滑条下限同步降低。「显示课程备注」开关（[CourseNoteDisplayPreferences]）
 * 默认开启，备注取主题 Primary、最多显示两行且只在课程名/地点分配完后的剩余行预算里显示
 * （放不下自动隐藏，不参与最小行高与卡片高度区间），局限性写在开关描述中。
 * 网格线开关（[com.fangyi.classpp.ui.schedule.GridLinePreferences]）
 * 控制课表页列分隔、行分隔、日期带分隔线与翻页接缝线的显隐，默认开启。
 * 样式选择行（[ScheduleCardStyle]）两选一：「简约高级」为原白卡样式，「明快清新」为页面底转
 * surface、顶栏带转 background 的课程色浅底样式；菜单选中即交回并落盘
 * （[com.fangyi.classpp.ui.schedule.ScheduleCardStylePreferences]），课表页页面底、顶栏、
 * 周数胶囊与课程卡即时换色。
 * 背景图卡片（[scheduleBackground]）在背景生效后追加「课表颜色模式」选择行
 * （[scheduleColorMode] / [onScheduleColorModeChange]）：跟随壁纸/浅色/深色，
 * 决定课表页与课表页选中时底部导航栏的深浅覆盖（见
 * [com.fangyi.classpp.ui.schedule.ScheduleColorMode]）、「顶栏模糊」选择行（展开态
 * 渐变 / 均匀两选一，仅 API 31+ 显示，见 [ScheduleTopBarBlurStyle]），以及
 * 「背景模糊」「背景亮度」两条滑条行：模糊度 0–100%、默认 10%（API 31+ 才显示，见
 * [ScheduleBackgroundSettings.blur]），亮度 -60%–+60%、默认 -20%
 * （负数压暗、正数提亮，见 [ScheduleBackgroundSettings.brightness]），拖动即时生效。
 */
@Composable
internal fun ScheduleSection(
    daysPerWeek: Int,
    referenceDurationMinutes: Int,
    title: String?,
    cardHeights: State<CardHeightScales>,
    onCardHeightsChange: (CardHeightScales) -> Unit,
    cardCornerRadius: State<Float>,
    onCardCornerRadiusChange: (Float) -> Unit,
    cardTextScale: State<Float>,
    onCardTextScaleChange: (Float) -> Unit,
    showTeacher: State<Boolean>,
    onShowTeacherChange: (Boolean) -> Unit,
    showCourseNote: State<Boolean>,
    onShowCourseNoteChange: (Boolean) -> Unit,
    showGridLines: State<Boolean>,
    onShowGridLinesChange: (Boolean) -> Unit,
    scheduleCardStyle: State<ScheduleCardStyle>,
    onScheduleCardStyleChange: (ScheduleCardStyle) -> Unit,
    scheduleBackground: State<ScheduleBackgroundSettings>,
    onScheduleBackgroundChange: (ScheduleBackgroundSettings) -> Unit,
    scheduleColorMode: State<ScheduleColorMode>,
    onScheduleColorModeChange: (ScheduleColorMode) -> Unit,
    hazeState: HazeState,
) {
    // 值读取点（叶子）：拖动时只有本函数及其子树（卡片/滑条）每帧重组
    val sevenDay = daysPerWeek > 5
    // 与课表页网格 / 外观浮层同读一份实时状态：滑到哪都即时呈现、即时落盘
    val cornerRadiusDp = cardCornerRadius.value
    val textScaleOnCard = cardTextScale.value
    val showTeacherOnCard = showTeacher.value
    val showCourseNoteOnCard = showCourseNote.value
    val showGridLinesOnGrid = showGridLines.value
    val cardStyleOnCard = scheduleCardStyle.value
    // 倍率区间：参考节（有课最长节）决定下限、常规上限 2.0 / 极短课表自适应上抬，
    // 与网格共用同一份 bounds（见 cardHeightBounds）
    val fontScale = LocalDensity.current.fontScale
    val bounds = remember(
        referenceDurationMinutes,
        daysPerWeek,
        fontScale,
        showTeacherOnCard,
        showGridLinesOnGrid,
        textScaleOnCard,
    ) {
        cardHeightBounds(
            referenceDurationMinutes = referenceDurationMinutes,
            daysPerWeek = daysPerWeek,
            fontScale = fontScale,
            showTeacher = showTeacherOnCard,
            showGridLines = showGridLinesOnGrid,
            textScale = textScaleOnCard,
        )
    }
    val valueRange = bounds.minScale..bounds.maxScale
    // 存的是用户倍率；落在区间外时显示按 bounds 钳制，但不改写存储
    val scale = bounds.clamp(
        if (sevenDay) cardHeights.value.seven else cardHeights.value.five,
    )
    val percent = (scale * 100).roundToInt()
    val textPercent = (textScaleOnCard * 100).roundToInt()
    CardSection(title = title) {
        SettingsCard(
            items = listOf(
                SettingsCardItem.Slider(
                    label = stringResource(R.string.card_height_label),
                    description = stringResource(R.string.card_height_desc),
                    value = scale,
                    onValueChange = { value ->
                        // 四舍五入到 0.01（百分比的最小步进），避免浮点长尾进偏好；
                        // 吸附等路径回吐的区间外值一并钳回可调区间
                        val rounded = (value * 100).roundToInt() / 100f
                        val stored = bounds.clamp(rounded)
                        // 事件回调里读 .value 不订阅组合，无重组开销
                        val current = cardHeights.value
                        onCardHeightsChange(
                            if (sevenDay) current.copy(seven = stored)
                            else current.copy(five = stored),
                        )
                    },
                    valueText = if (percent == 100) {
                        stringResource(R.string.card_height_default)
                    } else {
                        stringResource(R.string.card_height_value, percent)
                    },
                    // 下限高于 100% 时默认标记/吸附点跟着抬到下限，避免吸附出不可选的值
                    defaultValue = maxOf(CardHeightPreferences.DefaultScale, bounds.minScale),
                    valueRange = valueRange,
                ),
                // 课程卡片圆角：0–16dp（默认 6dp，与接入滑条前的固定圆角一致），
                // 以 1dp 为步进；拖动即时生效，网格同读这份状态、逐档实时重排
                SettingsCardItem.Slider(
                    label = stringResource(R.string.card_corner_label),
                    description = stringResource(R.string.card_corner_desc),
                    value = cornerRadiusDp,
                    onValueChange = { value ->
                        val rounded = value.roundToInt().toFloat()
                        onCardCornerRadiusChange(
                            rounded.coerceIn(
                                CourseCardCornerPreferences.Range.start,
                                CourseCardCornerPreferences.Range.endInclusive,
                            ),
                        )
                    },
                    valueText = stringResource(
                        R.string.card_corner_value,
                        cornerRadiusDp.roundToInt(),
                    ),
                    defaultValue = CourseCardCornerPreferences.DefaultRadius,
                    valueRange = CourseCardCornerPreferences.Range,
                ),
                // 课程卡片字号：80%–150%（默认 100%），按 1% 步进；课程名 12sp 与
                // 地点/教师/备注 11sp 共用同一倍率、比例保持 12:11，拖动即时生效
                SettingsCardItem.Slider(
                    label = stringResource(R.string.card_text_size_label),
                    description = stringResource(R.string.card_text_size_desc),
                    value = textScaleOnCard,
                    onValueChange = { value ->
                        val rounded = (value * 100).roundToInt() / 100f
                        onCardTextScaleChange(
                            rounded.coerceIn(
                                CourseCardTextScalePreferences.Range.start,
                                CourseCardTextScalePreferences.Range.endInclusive,
                            ),
                        )
                    },
                    valueText = if (textPercent == 100) {
                        stringResource(R.string.card_text_size_default)
                    } else {
                        stringResource(R.string.card_text_size_value, textPercent)
                    },
                    defaultValue = CourseCardTextScalePreferences.DefaultScale,
                    valueRange = CourseCardTextScalePreferences.Range,
                ),
            ),
        )
        // 独立一张卡片：三枚显示开关收在同一卡（同「玻璃材质」双开关卡），与滑条分开
        //（组内卡间距 10dp，见 CardSection）；备注开关的描述注明「空间不足隐藏、最多两行」局限
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle(
                    label = stringResource(R.string.show_teacher),
                    checked = showTeacherOnCard,
                    onCheckedChange = onShowTeacherChange,
                ),
                SettingsCardItem.Toggle(
                    label = stringResource(R.string.show_grid_lines),
                    checked = showGridLinesOnGrid,
                    onCheckedChange = onShowGridLinesChange,
                ),
                SettingsCardItem.Toggle(
                    label = stringResource(R.string.show_course_note),
                    description = stringResource(R.string.show_course_note_desc),
                    checked = showCourseNoteOnCard,
                    onCheckedChange = onShowCourseNoteChange,
                ),
            ),
        )
        // 独立一张卡片：课表样式两选一（选择行菜单与「默认首页」同款，选中即落盘；
        // 选项 id 用 labelRes，天然互异且随语言切换）
        SettingsCard(
            hazeState = hazeState,
            items = listOf(
                SettingsCardItem.Select(
                    label = stringResource(R.string.schedule_card_style),
                    description = stringResource(R.string.schedule_card_style_desc),
                    value = stringResource(cardStyleOnCard.labelRes),
                    items = ScheduleCardStyle.entries.map { style ->
                        style.labelRes to stringResource(style.labelRes)
                    },
                    selectedId = cardStyleOnCard.labelRes,
                    onPick = { labelRes ->
                        ScheduleCardStyle.entries.firstOrNull { it.labelRes == labelRes }
                            ?.let(onScheduleCardStyleChange)
                    },
                ),
            ),
        )
        // 独立一张卡片：课表页背景图。值为叶子读取（ScheduleBackgroundCard 内部）：
        // 模糊/亮度滑条拖动只重组本卡，不牵动同分区的其它三张卡与整段 buildList
        ScheduleBackgroundCard(
            scheduleBackground = scheduleBackground,
            onScheduleBackgroundChange = onScheduleBackgroundChange,
            scheduleColorMode = scheduleColorMode,
            onScheduleColorModeChange = onScheduleColorModeChange,
            hazeState = hazeState,
        )
    }
}

/**
 * 「课表背景图」卡片（叶子读值，独立组件只为收窄重组范围）：
 * 选择「自定义图片」时已有副本直接切回、没有则拉起系统相册（导入成功才落为自定义）；
 * 自定义模式下多一行「更换 / 从相册选择」；背景生效后（任一模式非「无背景」）追加
 * 「课表颜色模式」选择行、「顶栏模糊」选择行（展开态渐变 / 均匀，收起态恒为渐变）
 * 与「背景模糊 / 背景亮度」滑条行——颜色模式跟随壁纸时按壁纸明暗自动适配课表页
 * 深浅，选中即交回并落盘；两条滑条连续拖动只更新背景层绘制。
 */
@Composable
private fun ScheduleBackgroundCard(
    scheduleBackground: State<ScheduleBackgroundSettings>,
    onScheduleBackgroundChange: (ScheduleBackgroundSettings) -> Unit,
    scheduleColorMode: State<ScheduleColorMode>,
    onScheduleColorModeChange: (ScheduleColorMode) -> Unit,
    hazeState: HazeState,
) {
    // 值读取点（本卡）：背景滑条每个 onValueChange 只重组这张卡
    val backgroundOnCard = scheduleBackground.value
    val colorModeOnCard = scheduleColorMode.value
    // 系统相册（Photo Picker）：ImageOnly 只出图片；选择结果在 IO 线程导入本地副本，
    // 成功后落为自定义背景（旧副本由宿主的落盘回调清理），失败弹 Toast 保持原设置
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val importFailedMessage = stringResource(R.string.schedule_background_import_failed)
    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val name = withContext(Dispatchers.IO) {
                ScheduleBackgroundStore.importImage(context, uri)
            }
            if (name != null) {
                // 用当前设置 copy：换图保留已有的背景亮度（新建实例会重置回默认值）
                onScheduleBackgroundChange(
                    scheduleBackground.value.copy(
                        mode = ScheduleBackgroundMode.Custom,
                        image = name,
                    ),
                )
            } else {
                AppToasts.show(context, importFailedMessage)
            }
        }
    }
    val launchPicker = {
        pickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }
    SettingsCard(
        hazeState = hazeState,
        items = buildList {
            add(
                SettingsCardItem.Select(
                    label = stringResource(R.string.schedule_background),
                    description = stringResource(R.string.schedule_background_desc),
                    value = stringResource(backgroundOnCard.mode.labelRes),
                    items = ScheduleBackgroundMode.entries.map { mode ->
                        mode.labelRes to stringResource(mode.labelRes)
                    },
                    selectedId = backgroundOnCard.mode.labelRes,
                    onPick = { labelRes ->
                        val mode = ScheduleBackgroundMode.entries
                            .firstOrNull { it.labelRes == labelRes }
                        if (mode != null) {
                            if (mode == ScheduleBackgroundMode.Custom &&
                                backgroundOnCard.image == null
                            ) {
                                launchPicker()
                            } else {
                                onScheduleBackgroundChange(
                                    backgroundOnCard.copy(mode = mode),
                                )
                            }
                        }
                    },
                ),
            )
            if (backgroundOnCard.mode == ScheduleBackgroundMode.Custom) {
                add(
                    SettingsCardItem.Nav(
                        label = stringResource(
                            if (backgroundOnCard.image == null) {
                                R.string.schedule_background_pick
                            } else {
                                R.string.schedule_background_change
                            },
                        ),
                        onClick = launchPicker,
                    ),
                )
            }
            if (backgroundOnCard.mode != ScheduleBackgroundMode.None) {
                add(
                    SettingsCardItem.Select(
                        label = stringResource(R.string.schedule_color_mode),
                        description = stringResource(R.string.schedule_color_mode_desc),
                        value = stringResource(colorModeOnCard.labelRes),
                        items = ScheduleColorMode.entries.map { mode ->
                            mode.labelRes to stringResource(mode.labelRes)
                        },
                        selectedId = colorModeOnCard.labelRes,
                        onPick = { labelRes ->
                            ScheduleColorMode.entries
                                .firstOrNull { it.labelRes == labelRes }
                                ?.let(onScheduleColorModeChange)
                        },
                    ),
                )
                // 背景模糊滑条：0–100%（默认 10%），满值映射 30dp 模糊半径，
                // 拖动即时生效；值同样在背景层绘制期读取，拖动不重组课表页
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    // 顶栏模糊样式：仅控制展开态（渐变 / 均匀），收起态固定渐变；
                    // 与背景模糊同属 Haze / RenderEffect 能力，API 31+ 才显示
                    add(
                        SettingsCardItem.Select(
                            label = stringResource(R.string.schedule_topbar_blur_style),
                            description = stringResource(
                                R.string.schedule_topbar_blur_style_desc,
                            ),
                            value = stringResource(backgroundOnCard.topBarBlurStyle.labelRes),
                            items = ScheduleTopBarBlurStyle.entries.map { style ->
                                style.labelRes to stringResource(style.labelRes)
                            },
                            selectedId = backgroundOnCard.topBarBlurStyle.labelRes,
                            onPick = { labelRes ->
                                ScheduleTopBarBlurStyle.entries
                                    .firstOrNull { it.labelRes == labelRes }
                                    ?.let { style ->
                                        onScheduleBackgroundChange(
                                            scheduleBackground.value.copy(
                                                topBarBlurStyle = style,
                                            ),
                                        )
                                    }
                            },
                        ),
                    )
                    add(
                        SettingsCardItem.Slider(
                            label = stringResource(R.string.schedule_background_blur),
                            description = stringResource(R.string.schedule_background_blur_desc),
                            value = backgroundOnCard.blur,
                            onValueChange = { value ->
                                // 四舍五入到 1%（与亮度同一最小步进），并钳入滑条范围
                                val rounded = (value * 100).roundToInt() / 100f
                                onScheduleBackgroundChange(
                                    scheduleBackground.value.copy(
                                        blur = rounded.coerceIn(
                                            0f,
                                            ScheduleBackgroundSettings.BlurMax,
                                        ),
                                    ),
                                )
                            },
                            valueText = stringResource(
                                R.string.schedule_background_blur_value,
                                (backgroundOnCard.blur * 100).roundToInt(),
                            ),
                            defaultValue = ScheduleBackgroundSettings.BlurDefault,
                            valueRange = 0f..ScheduleBackgroundSettings.BlurMax,
                        ),
                    )
                }
                // 背景亮度滑条：-60%–+60%（默认 -20%，负数压暗、正数提亮），
                // 拖动即时生效；滑条值与网格渲染同源（ScheduleBackgroundSettings.brightness）
                val brightnessPercent = (backgroundOnCard.brightness * 100).roundToInt()
                add(
                    SettingsCardItem.Slider(
                        label = stringResource(R.string.schedule_background_brightness),
                        description = stringResource(
                            R.string.schedule_background_brightness_desc,
                        ),
                        value = backgroundOnCard.brightness,
                        onValueChange = { value ->
                            // 四舍五入到 1%（百分比的最小步进），并钳入滑条范围；
                            // 用 State 当前值 copy，避免捕获过期快照
                            val rounded = (value * 100).roundToInt() / 100f
                            onScheduleBackgroundChange(
                                scheduleBackground.value.copy(
                                    brightness = rounded.coerceIn(
                                        ScheduleBackgroundSettings.BrightnessMin,
                                        ScheduleBackgroundSettings.BrightnessMax,
                                    ),
                                ),
                            )
                        },
                        valueText = stringResource(
                            R.string.schedule_background_brightness_value,
                            if (brightnessPercent > 0) {
                                "+$brightnessPercent"
                            } else {
                                brightnessPercent.toString()
                            },
                        ),
                        defaultValue = ScheduleBackgroundSettings.BrightnessDefault,
                        valueRange = ScheduleBackgroundSettings.BrightnessMin..
                            ScheduleBackgroundSettings.BrightnessMax,
                    ),
                )
            }
        },
    )
}

/**
 * 「待办」分组：收集箱「瀑布流视图」开关单独一张卡（[todoMasonry] /
 * [onTodoMasonryChange]）。开启时待办页收集箱在非空分组达 3 个后自动两列瀑布流
 * （一至两组始终整宽竖排）；关闭后无论几组都整宽竖排。持久化见
 * [com.fangyi.classpp.ui.note.TodoInboxPreferences]。
 *
 * State 实例由调用方透传、值只在本叶子读取：切换开关只重组本卡片，不牵动整页
 * （同 ScheduleSection / ColorModeSection 的透传纪律）。
 */
@Composable
private fun TodoSection(
    masonryView: State<Boolean>,
    onMasonryViewChange: (Boolean) -> Unit,
) {
    CardSection(title = stringResource(R.string.section_todo)) {
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle(
                    label = stringResource(R.string.todo_masonry_view),
                    description = stringResource(R.string.todo_masonry_view_desc),
                    checked = masonryView.value,
                    onCheckedChange = onMasonryViewChange,
                ),
            ),
        )
    }
}

/**
 * 「日程」分组（页末）：日程页「显示逾期待办」开关单独一张卡
 * （[showOverdueTodos] / [onShowOverdueTodosChange]）。关闭（默认）时只显示查看日起
 * 2 天内截止的待办，相对查看日已逾期的不上卡（查看日当天未逾期的照常显示），开启后
 * 恢复「逾期始终在场」原口径。持久化见 [AgendaPreferences]。
 *
 * State 实例由调用方透传、值只在本叶子读取：切换开关只重组本卡片，不牵动整页
 * （同 ScheduleSection / TodoSection 的透传纪律）。
 */
@Composable
private fun AgendaSection(
    showOverdueTodos: State<Boolean>,
    onShowOverdueTodosChange: (Boolean) -> Unit,
) {
    CardSection(title = stringResource(R.string.section_agenda)) {
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle(
                    label = stringResource(R.string.show_overdue_todos),
                    description = stringResource(R.string.show_overdue_todos_desc),
                    checked = showOverdueTodos.value,
                    onCheckedChange = onShowOverdueTodosChange,
                ),
            ),
        )
    }
}

/**
 * 外观分组：颜色模式 app 级三选一（跟随系统/浅色/深色），行尾显示当前模式，点行唤起
 * [ThemeModeSelectCard] 选择卡（挂载与状态在页面层，确认后等弹卡收起再全局生效）。
 * 「主题色」行尾显示当前色名，点行唤起 [BottomColorSelectCard]
 * 色球弹卡（八档预设：蓝/厦大蓝/青/绿/紫/橙/粉/山大红，随后是已保存自定义色球，
 * 末位「自定义」渐变色球再进 [AccentColorPickerCard] HSV 选色卡，卡内实时预览派生效果），
 * 确认才交回并全局生效（[themeAccent] / [onThemeAccentChange]，弹卡的挂载与状态在页面层）。
 * 保存流程：选色卡「保存自定义颜色」→ 选色卡退场 → 颜色命名输入卡 → 确认保存并自动应用。
 * 同组下方为「材质」选择行（[materialMode] / [onMaterialModeClick]，行尾显示当前材质名，
 * 点行唤起 [MaterialModeSelectCard] 三选一：玻璃 / 磨砂 / 普通；持久化见
 * MaterialPreferences）。「浮层顶栏模糊」开关（[overlayTopBarBlur] /
 * [onOverlayTopBarBlurChange]，开启时 OverlaySheet 顶栏在非普通材质下用 Haze 渐变模糊，
 * 关闭或普通材质用 Background 同色渐变遮罩；持久化见 OverlayTopBarPreferences）与其同卡：
 * 两者同属材质观感；普通材质下该开关置灰且不生效，但保留底层偏好。
 * 材质卡下方为独立一张「拖拽软硬」滑条卡（[liquidSoftness] / [onLiquidSoftnessChange]，
 * 见 [LiquidSoftnessCard]）：0 最硬 … 1 最软、默认 0.5 标准手感，三材质共用。
 */
@Composable
private fun ColorModeSection(
    mode: ThemeMode,
    onThemeModeClick: () -> Unit,
    // 行尾名称已由页面层解析（已保存自定义色显示其名称，否则预设名/「自定义」）
    themeAccentName: String,
    onThemeAccentClick: () -> Unit,
    materialMode: State<MaterialMode>,
    onMaterialModeClick: () -> Unit,
    overlayTopBarBlur: State<Boolean>,
    onOverlayTopBarBlurChange: (Boolean) -> Unit,
    liquidSoftness: State<Float>,
    onLiquidSoftnessChange: (Float) -> Unit,
) {
    // 颜色模式与材质同属外观分组：两卡收进同一 CardSection（无标题纯分组容器，
    // 组内卡间距 10dp），与「课表」分组的两卡结构对齐；顶部信息头卡用个性化图标 +
    // Primary 色渐变（iconColor 传入后在卡内做 45° 同色淡出渐变，见 SettingsInfoHeaderCard）
    CardSection {
        SettingsInfoHeaderCard(
            icon = FreshIcons.PaintBrush,
            iconColor = MaterialTheme.colorScheme.primary,
            title = stringResource(R.string.personalization_header_title),
            description = stringResource(R.string.personalization_header_description),
        )
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav(
                    label = stringResource(R.string.appearance_theme_mode),
                    value = stringResource(mode.labelRes),
                    onClick = onThemeModeClick,
                ),
                SettingsCardItem.Nav(
                    label = stringResource(R.string.appearance_theme_accent),
                    value = themeAccentName,
                    onClick = onThemeAccentClick,
                ),
            ),
        )
        // 独立一张卡片：模式行与开关分开（组内卡间距 10dp，见 CardSection）；
        // 材质选择行与顶栏模糊开关同属材质观感，收在同一卡
        val topBarBlurActive = materialMode.value != MaterialMode.Plain
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav(
                    label = stringResource(R.string.material_style),
                    value = stringResource(materialMode.value.labelRes()),
                    onClick = onMaterialModeClick,
                ),
                SettingsCardItem.Toggle(
                    label = stringResource(R.string.overlay_topbar_blur),
                    description = stringResource(R.string.overlay_topbar_blur_desc),
                    checked = topBarBlurActive && overlayTopBarBlur.value,
                    onCheckedChange = onOverlayTopBarBlurChange,
                    enabled = topBarBlurActive,
                ),
            ),
        )
        // 独立一张卡片：液态拖拽软硬滑条（与材质同属观感交互，叶子读值独立收窄重组）
        LiquidSoftnessCard(
            liquidSoftness = liquidSoftness,
            onLiquidSoftnessChange = onLiquidSoftnessChange,
        )
    }
}

/**
 * 液态拖拽软硬滑条卡（叶子读值，独立组件只为收窄重组范围）：0（最硬）～1（最软）、
 * 默认 0.5 = 标准手感（与接入前的面板档一致）；拖动四舍五入到 1% 并钳入
 * [LiquidSoftnessPreferences.Range]，逐档写回即落盘（MainActivity 回调里保存）；菜单卡与
 * 周数选择弹窗的拖拽形变、回弹弹簧与玻璃采样补偿经组合根部 LocalLiquidSoftness 即时跟随，
 * 三材质共用。值等于默认时右上显示「标准」，否则显示百分比。
 */
@Composable
private fun LiquidSoftnessCard(
    liquidSoftness: State<Float>,
    onLiquidSoftnessChange: (Float) -> Unit,
) {
    val softness = liquidSoftness.value
    val percent = (softness * 100).roundToInt()
    val defaultPercent = (Motion.LiquidSoftnessDefault * 100).roundToInt()
    SettingsCard(
        items = listOf(
            SettingsCardItem.Slider(
                label = stringResource(R.string.liquid_softness_label),
                description = stringResource(R.string.liquid_softness_desc),
                value = softness,
                onValueChange = { value ->
                    val rounded = (value * 100).roundToInt() / 100f
                    onLiquidSoftnessChange(
                        rounded.coerceIn(
                            LiquidSoftnessPreferences.Range.start,
                            LiquidSoftnessPreferences.Range.endInclusive,
                        ),
                    )
                },
                valueText = if (percent == defaultPercent) {
                    stringResource(R.string.liquid_softness_default)
                } else {
                    stringResource(R.string.liquid_softness_value, percent)
                },
                defaultValue = Motion.LiquidSoftnessDefault,
                valueRange = LiquidSoftnessPreferences.Range,
            ),
        ),
    )
}

/** 材质模式名对应的界面文案 */
private fun MaterialMode.labelRes(): Int = when (this) {
    MaterialMode.Glass -> R.string.material_glass
    MaterialMode.Frosted -> R.string.material_frosted
    MaterialMode.Plain -> R.string.material_plain
}

/**
 * 颜色模式选择卡（[BottomSelectSheet] 变体，本页私有）：内容为 [BottomSelectCard] 白卡内
 * 纵向无缝堆叠的三行模式（跟随系统/浅色/深色），行语言与 SelectCard 一致——选中行文字
 * primary 色 + 行尾 ic_checkmark（20dp），选中过渡走 Motion.FastMillis 先快后慢。
 *
 * 草稿式：点行只改高亮草稿，**确认胶囊才经 [onConfirm] 交回选中模式**——宿主先收起
 * 弹卡、等退场动画播完再全局应用，弹卡不会在退场途中先变色；取消/遮罩/返回键放弃草稿。
 * 草稿在挂载期以 [mode] 为初值记忆，
 * 弹卡移出组合（[onDismissed] 之后）再打开会重新对齐当前生效模式。
 * 其余行为（两段式关闭、遮罩、卡片磨砂 [hazeState]、阴影参数 [shadowAlpha]）同
 * [BottomSelectSheet]。
 */
@Composable
private fun ThemeModeSelectCard(
    visible: Boolean,
    mode: ThemeMode,
    onConfirm: (ThemeMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissed: () -> Unit = {},
    hazeState: HazeState? = null,
    shadowAlpha: Float = 0.3f,
) {
    var draft by remember { mutableStateOf(mode) }
    BottomSelectSheet(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        title = stringResource(R.string.appearance_theme_mode),
        visible = visible,
        onDismiss = onDismiss,
        onDismissed = onDismissed,
        shadowAlpha = shadowAlpha,
        hazeState = hazeState,
        modifier = modifier,
        onConfirm = { onConfirm(draft) },
    ) {
        BottomSelectCard {
            ThemeMode.entries.forEach { candidate ->
                OptionSelectRow(
                    label = stringResource(candidate.labelRes),
                    selected = candidate == draft,
                    onClick = { draft = candidate },
                )
            }
        }
    }
}

/**
 * 材质选择卡：与 [ThemeModeSelectCard] 同构的三选一（玻璃 / 磨砂 / 普通），草稿确认后
 * 由宿主在收起播完再应用——弹卡本身也在切材质，若确认即切换会让退场中的卡片中途换材质。
 * [mode] 传 State 实例，仅在挂载时（打开弹卡时）读一次作为草稿初值，不把值读取带回页面层。
 */
@Composable
private fun MaterialModeSelectCard(
    visible: Boolean,
    mode: State<MaterialMode>,
    onConfirm: (MaterialMode) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    onDismissed: () -> Unit = {},
    hazeState: HazeState? = null,
    shadowAlpha: Float = 0.3f,
) {
    var draft by remember { mutableStateOf(mode.value) }
    BottomSelectSheet(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        title = stringResource(R.string.material_style),
        visible = visible,
        onDismiss = onDismiss,
        onDismissed = onDismissed,
        shadowAlpha = shadowAlpha,
        hazeState = hazeState,
        modifier = modifier,
        onConfirm = { onConfirm(draft) },
    ) {
        BottomSelectCard {
            MaterialMode.entries.forEach { candidate ->
                OptionSelectRow(
                    label = stringResource(candidate.labelRes()),
                    selected = candidate == draft,
                    onClick = { draft = candidate },
                )
            }
        }
    }
}

/** 模式 / 材质选择行：文字占满、勾贴行尾（同 SelectCard 行的选中动效与按压反馈） */
@Composable
private fun OptionSelectRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    // 浅色模式下白底行加色白提亮无感（白色无法更亮），改用微微压暗表达按压；深色模式仍提亮
    val rowShade = if (MaterialTheme.isDarkTheme) PressShade.Brighten else PressShade.Darken
    val textColor by animateColorAsState(
        targetValue = if (selected) colors.primary else colors.onSurface,
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "themeModeText",
    )
    // 勾随选中缩放出现/消失；恒在组合内（勾贴行尾，占位不推动文字），退场动画才有得播
    val checkScale by animateFloatAsState(
        targetValue = if (selected) 1f else 0f,
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "themeModeCheck",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable(RectangleShape, shade = rowShade, onClick = onClick)
            .padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = textColor,
            modifier = Modifier.weight(1f),
        )
        Icon(
            imageVector = FreshIcons.Checkmark,
            contentDescription = null,
            tint = colors.primary,
            modifier = Modifier
                .size(20.dp)
                .graphicsLayer {
                    scaleX = checkScale
                    scaleY = checkScale
                    alpha = checkScale
                },
        )
    }
}
