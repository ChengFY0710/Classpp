package com.fangyi.classpp

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Process
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.core.content.IntentCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.lifecycleScope
import com.fangyi.classpp.appVersionCode
import com.fangyi.classpp.data.AppContainer
import com.fangyi.classpp.data.PersistFailureBus
import com.fangyi.classpp.data.LoadState
import com.fangyi.classpp.data.ai.AiChatRepository
import com.fangyi.classpp.data.ai.AiImageStore
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.notification.NotificationAlarmReceiver
import com.fangyi.classpp.data.notification.NotificationScheduler
import com.fangyi.classpp.data.update.AppUpdateChecker
import com.fangyi.classpp.data.update.AppUpdatePreferences
import com.fangyi.classpp.data.update.AvailableUpdate
import com.fangyi.classpp.data.update.UpdateCheckResult
import com.fangyi.classpp.ui.AppTheme
import com.fangyi.classpp.ui.LocalToday
import com.fangyi.classpp.ui.ai.AiChatDraft
import com.fangyi.classpp.ui.ai.AiChatOverlay
import com.fangyi.classpp.ui.ai.MaxImagesPerMessage
import com.fangyi.freshui.component.LocalMenuOutsideTap
import com.fangyi.freshui.component.LocalOverlayTopBarBlur
import com.fangyi.freshui.motion.LocalLiquidSoftness
import com.fangyi.freshui.component.MenuOutsideTapRegistry
import com.fangyi.freshui.component.menuOutsideTapDismiss
import com.fangyi.freshui.effect.prewarmHazeGlassShaders
import com.fangyi.classpp.ui.day.DayInitialData
import com.fangyi.classpp.ui.day.DayNavBarImageState
import com.fangyi.classpp.ui.day.DayScreen
import com.fangyi.freshui.motion.LocalPageOverlayTransform
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PageOverlayTransition
import com.fangyi.freshui.motion.rememberPageOverlayTransitionState
import com.fangyi.classpp.ui.navigation.AppTab
import com.fangyi.classpp.ui.navigation.TabPager
import com.fangyi.classpp.ui.navigation.TabPagerState
import com.fangyi.classpp.ui.navigation.rememberNavTabItems
import com.fangyi.classpp.ui.navigation.rememberTabPagerState
import com.fangyi.freshui.component.BottomNavBar
import com.fangyi.freshui.component.NavBarTransitionHeadroom
import com.fangyi.classpp.ui.note.LocalTodoSourceBadges
import com.fangyi.classpp.ui.note.TodoInboxPreferences
import com.fangyi.classpp.ui.note.TodoScreen
import com.fangyi.classpp.ui.schedule.CardHeightPreferences
import com.fangyi.classpp.ui.schedule.CardHeightScales
import com.fangyi.classpp.ui.schedule.CourseCardCornerPreferences
import com.fangyi.classpp.ui.schedule.CourseCardTextScalePreferences
import com.fangyi.classpp.ui.schedule.CourseNoteDisplayPreferences
import com.fangyi.classpp.ui.schedule.DayImageSnapshot
import com.fangyi.classpp.ui.schedule.GridLinePreferences
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundMode
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundPreload
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundSettings
import com.fangyi.classpp.ui.schedule.ScheduleBackgroundStore
import com.fangyi.classpp.ui.schedule.ScheduleCardStyle
import com.fangyi.classpp.ui.schedule.ScheduleCardStylePreferences
import com.fangyi.classpp.ui.schedule.ScheduleColorMode
import com.fangyi.classpp.ui.schedule.ScheduleColorModePreferences
import com.fangyi.classpp.ui.schedule.ScheduleScreen
import com.fangyi.classpp.ui.schedule.TeacherDisplayPreferences
import com.fangyi.classpp.ui.schedule.rememberScheduleFollowDayImage
import com.fangyi.classpp.ui.schedule.rememberScheduleWallpaperDark
import com.fangyi.classpp.ui.schedule.resolveDark
import com.fangyi.classpp.ui.settings.AboutUpdateSheet
import com.fangyi.classpp.ui.settings.AgendaPreferences
import com.fangyi.classpp.ui.settings.DefaultHomePage
import com.fangyi.classpp.ui.settings.DefaultHomePagePreferences
import com.fangyi.classpp.ui.settings.LiquidSoftnessPreferences
import com.fangyi.classpp.ui.settings.LocalSettingsFreezeEpoch
import com.fangyi.classpp.ui.settings.MaterialPreferences
import com.fangyi.classpp.ui.settings.LocalSettingsTopBarMeasured
import com.fangyi.classpp.ui.settings.OverlayTopBarPreferences
import com.fangyi.classpp.ui.settings.SettingsScreen
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalMaterialMode
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.ThemeMode
import com.fangyi.freshui.theme.currentMaterialMode
import com.fangyi.freshui.theme.ThemePreferences
import com.fangyi.freshui.theme.buildFreshColorScheme
import com.fangyi.classpp.widget.WidgetRefresh
import com.fangyi.classpp.widget.publishTodayCoursesWidgetPreview
import com.fangyi.classpp.widget.refreshTodayCoursesWidget
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 设置页覆盖层预热帧的启动延迟：等 tab 预热（三页各两帧 + 两轮停靠重录 + 500ms）
 * 全部落定后再做，避免两批首挂载/Haze 初始化抢同一帧；仍留出充足时间，用户首次
 * 打开设置通常远晚于此。
 */
private const val SettingsPrewarmDelayMillis = 1000L

/** 设置页预 warm 的顶栏量高等待上限（≈4 帧@60Hz）：超时照常收尾，不拖死预 warm。 */
private const val SettingsPrewarmReadyTimeoutMillis = 64L

/**
 * 冷启动首次通知排期的延迟：等首帧与 tab/设置预热先落定，避免数据就绪后 500ms
 * 的 debounce 正好撞上同一批绘制。之后的数据变更仍按 debounce 合并，不重复延迟。
 */
private const val NotificationInitialDelayMillis = 1000L

/**
 * 冷启动自动检查更新的延迟：等首帧与 tab/设置预热落定后再访问远端清单（检查本身在
 * IO 完成，不占主线程），也让「启动时自动同步」先走，两个启动期网络请求不挤同一拍。
 */
private const val UpdateCheckStartupDelayMillis = 1500L

/** 系统分享草稿的实例状态键：旋转重建后继续预填，不重新读分享 URI */
private const val AiShareStateId = "ai_share_state_id"
private const val AiShareStatePrompt = "ai_share_state_prompt"
private const val AiShareStateImages = "ai_share_state_images"

/**
 * 玻璃运行时着色器后台预热是否已发起：SkSL 编译结果进程内复用，冷启动（当前已是玻璃）、
 * 冷启动首帧后与进入设置页都会触发，靠它保证一次进程只起一条预热线程（旋转重建不重复）。
 */
private val glassShaderPrewarmStarted = AtomicBoolean(false)

class MainActivity : ComponentActivity() {

    /**
     * 通知点击的落页 tab：冷启动读 intent extras、应用在前台被复用时 onNewIntent 写入；
     * 组合内的 LaunchedEffect 消费（切 tab）后清空。null = 无待落页。
     */
    private val pendingNotificationTab = mutableStateOf<AppTab?>(null)

    /**
     * 系统分享草稿：图片导入完成后写入，组合层消费后打开 AI 浮层。
     * 分享只预填输入栏，不自动发送。
     */
    private val pendingAiShare = mutableStateOf<AiChatDraft?>(null)

    /** 分享导入世代：连续分享时只认最后一次，前一次已导入的副本在完成后清掉 */
    private var aiShareGeneration = 0

    /**
     * 后台预热玻璃材质的 Haze 运行时着色器（幂等）：连续曲率形状的 SkSL 编译较重，
     * 放到单条低优先级后台线程按顺序提前编译，避免与交互帧抢 CPU 或在主线程临时编译卡顿。
     * 这里只预热 SkSL 编译，GPU 管线仍由 HWUI 首次绘制时创建；线程不绑定 Activity 生命周期，
     * 旋转重建不中断、也不会重复发起。
     */
    private fun prewarmGlassShadersIfNeeded() {
        if (!glassShaderPrewarmStarted.compareAndSet(false, true)) return
        Thread({
            Process.setThreadPriority(Process.THREAD_PRIORITY_BACKGROUND)
            runCatching { prewarmHazeGlassShaders() }
        }, "classpp-glass-prewarm").apply {
            isDaemon = true
            start()
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        pendingNotificationTab.value = notificationTabOf(intent)
        handleShareIntent(intent)
    }

    /** 通知 extras → 落页 tab：课程提醒进课表、待办提醒进待办；无标记返回 null */
    private fun notificationTabOf(intent: Intent?): AppTab? =
        when (intent?.getStringExtra(NotificationAlarmReceiver.EXTRA_NOTIFICATION_TAB)) {
            NotificationAlarmReceiver.TAB_COURSE -> AppTab.Timetable
            NotificationAlarmReceiver.TAB_TODO -> AppTab.Todo
            else -> null
        }

    /**
     * 系统分享 → AI 草稿：图片先经 [AiImageStore] 压进对话副本目录（分享 URI 是临时
     * 授权，不能跨生命周期引用），文本包进「新建待办」提示词。导入完成后写入
     * [pendingAiShare]，由组合层打开 AI 浮层预填；用户仍需自己确认发送。
     */
    private fun handleShareIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action != Intent.ACTION_SEND && intent.action != Intent.ACTION_SEND_MULTIPLE) {
            return
        }
        val sharedText = intent.getCharSequenceExtra(Intent.EXTRA_TEXT)?.toString()?.trim().orEmpty()
        val uris = sharedStreamUris(intent)
        if (uris.isEmpty() && sharedText.isEmpty()) return

        val generation = ++aiShareGeneration
        val requestId = UUID.randomUUID().toString()
        if (uris.isEmpty()) {
            pendingAiShare.value = AiChatDraft(
                id = requestId,
                prompt = getString(R.string.ai_share_text_prompt, sharedText),
            )
            return
        }
        lifecycleScope.launch {
            val store = AiImageStore(File(applicationContext.filesDir, AiImageStore.DirectoryName))
            val imported = withContext(Dispatchers.IO) {
                uris.take(MaxImagesPerMessage).mapNotNull { uri ->
                    runCatching { store.import(applicationContext, uri) }.getOrNull()
                }
            }
            if (generation != aiShareGeneration) {
                // 后一次分享已覆盖本次请求：这批副本没有持有方，直接清掉
                if (imported.isNotEmpty()) {
                    withContext(Dispatchers.IO) { imported.forEach(store::delete) }
                }
                return@launch
            }
            pendingAiShare.value = AiChatDraft(
                id = requestId,
                // 有分享文本时把文本包进待办指令：图配文也走同一条提示，避免只发来一句
                // 说明或文件标题、模型不知道要建待办
                prompt = if (sharedText.isEmpty()) {
                    getString(R.string.ai_share_todo_prompt)
                } else {
                    getString(R.string.ai_share_text_prompt, sharedText)
                },
                images = imported,
            )
            if (imported.isEmpty()) {
                Toast.makeText(
                    this@MainActivity,
                    R.string.ai_share_import_failed,
                    Toast.LENGTH_SHORT,
                ).show()
            }
        }
    }

    /** 分享附带的图片 URI：兼容 EXTRA_STREAM 单值/多值与 ClipData 三种投递方式 */
    private fun sharedStreamUris(intent: Intent): List<Uri> {
        // 按 action 读对应形态：SEND_MULTIPLE 的 EXTRA_STREAM 是 ArrayList，不能按单值取
        val streams = when (intent.action) {
            Intent.ACTION_SEND_MULTIPLE ->
                IntentCompat.getParcelableArrayListExtra(
                    intent,
                    Intent.EXTRA_STREAM,
                    Uri::class.java,
                ).orEmpty()
            else -> listOfNotNull(
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java),
            )
        }
        val clipped = intent.clipData?.let { data ->
            (0 until data.itemCount).mapNotNull { index -> data.getItemAt(index).uri }
        }.orEmpty()
        return (streams + clipped).distinct()
    }

    /** 旋转等重建：恢复已导入的分享草稿，不再重新读取原分享 URI */
    private fun restorePendingAiShare(state: Bundle) {
        val id = state.getString(AiShareStateId) ?: return
        pendingAiShare.value = AiChatDraft(
            id = id,
            prompt = state.getString(AiShareStatePrompt).orEmpty(),
            images = state.getStringArrayList(AiShareStateImages).orEmpty(),
        )
    }

    /**
     * 退后台时补一次冲刷：内存先发的写盘在后台合并落盘，这里把「进程被杀丢最后几笔」
     * 的窗口缩到最短。不阻塞主线程，写盘在仓库的写协程里完成。
     */
    override fun onStop() {
        super.onStop()
        val container = AppContainer.peek() ?: return
        lifecycleScope.launch {
            container.scheduleRepository.flush()
            container.todoRepository.flush()
            container.tagRepository.flush()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingAiShare.value?.let { draft ->
            outState.putString(AiShareStateId, draft.id)
            outState.putString(AiShareStatePrompt, draft.prompt)
            outState.putStringArrayList(AiShareStateImages, ArrayList(draft.images))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // 外观模式真源：冷启动只读这一次，早于 super.onCreate，下面的 setTheme 才能生效
        val savedThemeMode = ThemePreferences.load(this)
        // 主题色（强调色）：同 prefs 真源，冷启动读一次；不影响窗口背景，无需早于 setTheme
        val savedThemeAccent = ThemePreferences.loadAccent(this)
        // 手动浅色/深色时覆盖窗口背景主题：Compose 首帧之前窗口底色就是对的，不闪白。
        // 跟随系统不 setTheme：manifest 的 Theme.Classpp + values-night 已按系统深浅自动选中
        when (savedThemeMode) {
            ThemeMode.System -> Unit
            ThemeMode.Light -> setTheme(R.style.Theme_Classpp_Light)
            ThemeMode.Dark -> setTheme(R.style.Theme_Classpp_Dark)
        }
        // 课程卡片高度倍率：与主题同为 SharedPreferences 真源，冷启动读一次
        // （load 内按范围钳制；旧版本存的绝对 dp 行高在 load 内自动换算迁移）
        val savedCardScales = CardHeightPreferences.load(this)
        // 课程卡片圆角半径（dp）：同为 SharedPreferences 真源，冷启动读一次（load 内钳范围）
        val savedCardCornerRadius = CourseCardCornerPreferences.load(this)
        // 课程卡片文字大小倍率：同为 SharedPreferences 真源，冷启动读一次（load 内钳范围）
        val savedCardTextScale = CourseCardTextScalePreferences.load(this)
        // 课程卡片「显示教师」开关：同为 SharedPreferences 真源，冷启动读一次
        val savedShowTeacher = TeacherDisplayPreferences.load(this)
        // 课程卡片「显示课程备注」开关：同为 SharedPreferences 真源，冷启动读一次
        val savedShowCourseNote = CourseNoteDisplayPreferences.load(this)
        // 课表网格线显示开关：同为 SharedPreferences 真源，冷启动读一次
        val savedShowGridLines = GridLinePreferences.load(this)
        // 课表样式（简约高级 / 明快清新）：同为 SharedPreferences 真源，冷启动读一次
        val savedScheduleCardStyle = ScheduleCardStylePreferences.load(this)
        // 课表页背景设置（无背景 / 自定义图片 / 跟随日程页台历图）：同为 prefs 真源，读一次
        val savedScheduleBackground = ScheduleBackgroundStore.load(this)
        // 跟随台历图模式的背景图名来自日程图库快照：量小（一个 prefs 文件 + 文件名列表
        // JSON），冷启动同步预读一次，背景预载与首帧明暗判定才能按当日用户图解析；
        // 其余模式不读（日程页自己的快照预读仍走下方启动协程）
        val savedDayInitial =
            if (savedScheduleBackground.mode == ScheduleBackgroundMode.FollowDay) {
                DayInitialData.load(this)
            } else {
                null
            }
        // 课表颜色模式（跟随壁纸 / 浅色 / 深色）：同为 prefs 真源，读一次
        val savedScheduleColorMode = ScheduleColorModePreferences.load(this)
        // 材质模式（玻璃 / 磨砂 / 普通）：同为 SharedPreferences 真源，冷启动读一次
        val savedMaterialMode = MaterialPreferences.load(this)
        // 液态拖拽软硬程度（0 硬 .. 1 软）：同为 SharedPreferences 真源，冷启动读一次
        val savedLiquidSoftness = LiquidSoftnessPreferences.load(this)
        // 待办收集箱「瀑布流视图」开关：同为 SharedPreferences 真源，冷启动读一次
        val savedTodoMasonry = TodoInboxPreferences.loadMasonryView(this)
        // 浮层顶栏模糊开关：同为 SharedPreferences 真源，冷启动读一次
        val savedOverlayTopBarBlur = OverlayTopBarPreferences.load(this)
        // 日程页「其他日期显示逾期待办」开关：同为 SharedPreferences 真源，冷启动读一次
        val savedShowOverdueTodos = AgendaPreferences.loadShowOverdueTodos(this)
        // 「默认首页」三选一：同为 SharedPreferences 真源，冷启动读一次（决定初始落页）
        val savedDefaultHome = DefaultHomePagePreferences.load(this)
        super.onCreate(savedInstanceState)
        // 玻璃着色器预热：当前材质已是玻璃时与启动预载并行提前编译，避免首个玻璃
        // 首帧在主线程临时编译 SkSL 造成卡顿
        if (savedMaterialMode == MaterialMode.Glass) {
            prewarmGlassShadersIfNeeded()
        }
        // 课表背景秒出：启动线程与下方 setContent 之后的页面初始化并行，预解
        // 「纹理档（磁盘缓存小图）」或「原图档（屏幕像素 cover）」，首帧组合只取结果——
        // 不再有「空白 → 突现」。旋转等重建会重新预载（同图源同尺寸复用上次结论，
        // 不重复解码）
        ScheduleBackgroundPreload.start(
            activity = this,
            settings = savedScheduleBackground,
            dayInitial = savedDayInitial,
            todayEpochDay = IsoDate.today().epochDay,
        )
        // 系统栏外观随主题：状态栏/导航栏全透明、前景图标深浅按模式切换。
        // 必须显式 light 而非 auto：auto 会把 isNavigationBarContrastEnforced 置为 true，
        // 三键导航下系统会自动垫一层灰色遮罩。Compose 首帧后由 SideEffect 随 darkTheme
        // 维护（见下），这里只兜首帧，darkTheme 初值与组合内计算同源
        val initialDark = when (savedThemeMode) {
            ThemeMode.System ->
                (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
                    Configuration.UI_MODE_NIGHT_YES
            ThemeMode.Light -> false
            ThemeMode.Dark -> true
        }
        // 窗口底色随主题色：默认蓝与 XML 完全一致；其余档位在首帧前覆盖窗口背景，
        // 避免先闪一帧中性底（系统启动窗仍走 themes.xml，无法按用户主题色预渲染）
        window.setBackgroundDrawable(
            ColorDrawable(savedThemeAccent.background(initialDark).toArgb()),
        )
        enableEdgeToEdge(
            statusBarStyle = systemBarStyle(initialDark),
            navigationBarStyle = systemBarStyle(initialDark),
        )
        // 通知点击冷启动：extras 指定落页 tab（旋转等重建不复读，避免把用户已切走的 tab 拉回）。
        // 系统分享同理：重建时只恢复已导入的草稿，不重新读取原分享 URI
        if (savedInstanceState == null) {
            pendingNotificationTab.value = notificationTabOf(intent)
            handleShareIntent(intent)
        } else {
            restorePendingAiShare(savedInstanceState)
        }
        // 真冷启动标记：除了通知落页/分享，启动时自动检查更新也以此为准入——
        // 旋转等重建不重查，也不把用户已关掉的更新弹窗复活
        val coldStart = savedInstanceState == null
        // 组件选择器的生成式预览（Android 15+）：系统不回调，由 app 在冷启动推一次；
        // 有频率限制（约每小时两次），限流与失败都静默，不影响启动
        if (coldStart) {
            lifecycleScope.launch { publishTodayCoursesWidgetPreview(this@MainActivity) }
        }
        // 「已知新版本」徽标（设置根页「关于」入口卡 / 关于页检查更新行）磁盘播种：
        // 之后冷启动/手动检查经 saveKnownAvailableVersionCode 读写，UI collect 即时跟上
        AppUpdatePreferences.loadKnownAvailableVersionCode(this)
        setContent {
            // 外观模式状态：prefs 是真源，旋转/系统深色切换等重建时 onCreate 重读，无需 saveable
            var themeMode by remember { mutableStateOf(savedThemeMode) }
            // 主题色状态：同 themeMode，prefs 真源、重建时重读
            var themeAccent by remember { mutableStateOf(savedThemeAccent) }
            // 课程卡片高度倍率状态：同 themeMode，prefs 真源、重建时重读。
            // 以 State 实例向下传递（实参不读 .value）：拖动滑条只失效真正消费值的
            // 叶子（个性化页滑条卡片、CourseGrid），根 lambda 与两块屏幕全部 skip。
            // 课表外观设置实时生效：滑条每一档变化同帧写回状态并即时落盘，网格读同一份
            // 状态实时重排——外观浮层半屏时课表就在眼前，滑到哪就呈现到哪、落到哪
            val cardHeightsState = remember { mutableStateOf(savedCardScales) }
            // 课程卡片圆角状态：prefs 真源、重建时重读；与高度同一条实时纪律——
            // 单份状态同时喂滑条、外观浮层与课表网格，逐档变化即时落盘
            val cardCornerRadiusState = remember { mutableStateOf(savedCardCornerRadius) }
            // 课程卡片文字大小倍率状态：同 cardCornerRadius（单份状态喂滑条、浮层与网格）
            val cardTextScaleState = remember { mutableStateOf(savedCardTextScale) }
            // 「显示教师」开关状态：prefs 真源、重建时重读；布尔翻转无连续变化，
            // 落盘在回调里即时完成（同 themeMode），无需去抖
            val showTeacherState = remember { mutableStateOf(savedShowTeacher) }
            // 课程备注显示开关状态：同 showTeacher（prefs 真源、回调即时落盘）
            val showCourseNoteState = remember { mutableStateOf(savedShowCourseNote) }
            // 网格线显示开关状态：同 showTeacher（prefs 真源、回调即时落盘）
            val showGridLinesState = remember { mutableStateOf(savedShowGridLines) }
            // 课表样式状态：同 showTeacher（prefs 真源、回调即时落盘）；
            // State 实例同时喂课表页渲染与个性化页选择行
            val scheduleCardStyleState = remember { mutableStateOf(savedScheduleCardStyle) }
            // 课表页背景设置状态：prefs 真源；State 实例同时喂课表页渲染与个性化页
            // 「课表背景图」选择行。课表外观设置实时落盘：本效应把每一次变化（含
            // 亮度/模糊滑条的逐档拖动）即时写进偏好——背景层绘制期读同一状态，
            // 滑到哪背景就实时呈现到哪；模式/图片离散切换在回调里再即时落一次
            val scheduleBackgroundState = remember { mutableStateOf(savedScheduleBackground) }
            LaunchedEffect(scheduleBackgroundState) {
                snapshotFlow { scheduleBackgroundState.value }
                    .drop(1)
                    .collect { ScheduleBackgroundStore.save(this@MainActivity, it) }
            }
            // 课表颜色模式状态：同 scheduleCardStyle（prefs 真源、回调即时落盘）；
            // 根部据此解析课表页深浅覆盖，State 实例同时喂个性化页「课表颜色模式」选择行
            val scheduleColorModeState = remember { mutableStateOf(savedScheduleColorMode) }
            // 材质模式状态：同 showTeacher（prefs 真源、回调即时落盘）；State 实例同时喂
            // 个性化页「材质」选择行与根部 LocalMaterialMode 下发
            val materialModeState = remember { mutableStateOf(savedMaterialMode) }
            // 液态拖拽软硬状态：同 showTeacher（prefs 真源、回调即时落盘）；State 实例同时
            // 喂个性化页滑条与根部 LocalLiquidSoftness（组件只在绘制/手势期读 .value，连续
            // 拖动滑条不会重组整棵树）
            val liquidSoftnessState = remember { mutableStateOf(savedLiquidSoftness) }
            // 待办收集箱「瀑布流视图」开关状态：同 showTeacher（prefs 真源、回调即时落盘）；
            // State 实例透传给待办页，收集箱布局在叶子内读值
            val todoMasonryState = remember { mutableStateOf(savedTodoMasonry) }
            // 浮层顶栏模糊开关状态：同 showTeacher（prefs 真源、回调即时落盘）；
            // 经 LocalOverlayTopBarBlur 在组合根部下发，OverlaySheet 顶栏在叶子内读值
            val overlayTopBarBlurState = remember { mutableStateOf(savedOverlayTopBarBlur) }
            // 日程页「其他日期显示逾期待办」开关状态：同 showTeacher（prefs 真源、
            // 回调即时落盘）；State 实例同时喂个性化页开关与日程页两张提醒卡的候选口径
            val showOverdueTodosState = remember { mutableStateOf(savedShowOverdueTodos) }
            // 「默认首页」三选一状态：同 showTeacher（prefs 真源、回调即时落盘）
            val defaultHomeState = remember { mutableStateOf(savedDefaultHome) }
            val darkTheme = when (themeMode) {
                ThemeMode.System -> isSystemInDarkTheme()
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            // 材质模式与浮层顶栏模糊开关：组合根部下发，FreshUI 组件经 LocalMaterialMode /
            // LocalOverlayTopBarBlur 读取；读 .value，翻转自根部重组（与 themeMode 同拍）
            // 非 focusable 菜单的「点外部收起」注册表：菜单展开时向窗口根部的按下观察层
            // 登记，窗口内任意按下即收起（部分机型非焦点弹窗收不到 ACTION_OUTSIDE，
            // 见 MenuOutsideTap 的 KDoc）
            val menuOutsideTap = remember { MenuOutsideTapRegistry() }
            CompositionLocalProvider(
                LocalMaterialMode provides materialModeState.value,
                LocalOverlayTopBarBlur provides overlayTopBarBlurState.value,
                LocalLiquidSoftness provides liquidSoftnessState,
                LocalMenuOutsideTap provides menuOutsideTap,
            ) {
                AppTheme(darkTheme = darkTheme, accent = themeAccent) {
                    // 设置页开关（全屏覆盖层，经下方 PageOverlayTransition 盖在三屏与底部导航之上）
                    var showSettings by rememberSaveable { mutableStateOf(false) }
                    // 设置页覆盖层转场状态：进度提升到组合外，供 behind 里的 tab 页面
                    // （课表/待办顶栏、日程页 Haze）在视差期间读取并冻结模糊输出
                    val settingsOverlayState = rememberPageOverlayTransitionState()
                    // 设置页覆盖层空闲预热帧：首帧后 idle 把根页在 x=0 近透明画两帧，
                    // 让顶栏的 Haze 初始化并录下带模糊的就位帧（子页首次打开时才挂载/预热）
                    var settingsPrewarm by remember { mutableStateOf(false) }
                    // 一次性标记：预热只做一次。设置页已打开过（用户已看到真实帧）或预热
                    // 已完成后，关闭设置不再重复预热整棵树
                    var settingsPrewarmed by remember { mutableStateOf(false) }
                    // 设置页冻结帧代际：离开 RESUMED 递增（窗口不可见后系统可能清空
                    // 冻结层显示列表；设置页隐藏期不录制，旧帧会变空帧）
                    var settingsFreezeEpoch by remember { mutableStateOf(0) }
                    // 设置根页顶栏实测高度（dp）：空闲预 warm 等它 >0 再收尾，预热帧的
                    // 冻结键（含顶栏高度）才与打开时一致
                    val settingsRootTopBarHeight = remember { mutableStateOf(0.dp) }
                    // 子页首次打开预 warm 的「顶栏量高就绪」信号：设置树内各顶栏完成
                    // 有尺寸布局时写入（LocalSettingsTopBarMeasured），等待方在 SettingsScreen
                    val settingsSubPrewarmMeasured = remember { mutableStateOf(false) }
                    // 设置页直达子页标志：课表页教务导入浮层的「账号与同步」跳转先置真再开
                    // 设置页，账号与同步子页随之展开（SettingsScreen 消费后回调复位）
                    var settingsOpenAccountSync by rememberSaveable { mutableStateOf(false) }
                    // AI 对话浮层的设置入口同样直达：先置真再开设置页，AI 设置子页随之展开
                    var settingsOpenAi by rememberSaveable { mutableStateOf(false) }
                    // 课表编辑态：由课表页的编辑按钮进入，编辑期间隐藏底部导航栏
                    var editing by rememberSaveable { mutableStateOf(false) }
                    // 课表页的全屏浮层（课程详情）在场时同样藏导航栏：导航栏在组合顺序上
                    // 画在页面（连同页内浮层）之上，只能以「藏」实现浮层「盖住」它。
                    // saveable 记住：旋转重建时浮层若开着，导航栏首帧就不闪现
                    var navBarHiddenByOverlay by rememberSaveable { mutableStateOf(false) }
                    // 新建待办浮层开关：待办页已选中时再点底部导航的「新建」胶囊置真
                    var showNewTodoSheet by rememberSaveable { mutableStateOf(false) }
                    // AI 对话浮层（日程页顶栏按钮 / 长按已选中的导航胶囊唤起）：浮层必须挂在
                    // 页面世界之上——页内挂载会被当前 tab 的页层 zIndex 压住，只有日程页可见。
                    // 两段式约定同页内浮层：visible 驱动进出场，mounted 管收场移出组合
                    var aiChatMounted by remember { mutableStateOf(false) }
                    var aiChatVisible by remember { mutableStateOf(false) }
                    val container = rememberAppContainer()
                    val repository = container?.scheduleRepository
                    val todoRepository = container?.todoRepository
                    val tagRepository = container?.tagRepository
                    // 学校注册表与自动同步入口（校无关契约）：三屏只通过它们接触学校能力，
                    // 不再穿学校内部对象（Phase 2 删除三层穿透参数）
                    val schools = container?.schools
                    val dailySync = container?.dailySync
                    // 待办来源徽标表（source → 徽标文案）：来自学校注册表，待办页据此显示
                    // 来源徽标（未注册来源不显示，不再硬编码学校 id）。collect 注册表学校列表
                    // ——远端学校运行时合并后徽标自动补齐（远端声明见 data/sync/remote）
                    val todoSourceBadges = if (schools != null) {
                        schools.schools.collectAsState().value
                            .associate { it.id to it.sourceBadge }
                    } else {
                        emptyMap()
                    }
                    // AI 对话（日程页顶栏右侧按钮唤起对话浮层，M1 唯一 AI 入口）。
                    // 容器只发布句柄：AI 历史在容器就绪后后台预热，本 State 负责接住
                    // null→Ready 的一次翻转；未就绪时 AI 浮层/AI 设置显示加载态
                    val aiChatRepository by container?.aiChatRepository?.collectAsState()
                        ?: remember { mutableStateOf<AiChatRepository?>(null) }
                    // 长按已选中的导航胶囊呼出 AI：AI 仓库预热完成前按默认开启。
                    // 开关在 AI 设置页（默认开启），关闭时导航栏不注册长按动作
                    val navAiLongPressEnabled by aiChatRepository?.navAiLongPressEnabled
                        ?.collectAsState()
                        ?: remember { mutableStateOf(true) }
                    // tab 页转场状态机：惰性挂载/常驻/切页动画/停靠页冻结帧回位的全部机制
                    // 见 ui.navigation 的 TabPagerState（原内联于此，纯搬移）。
                    // 初始落页 = 个性化页「默认首页」偏好：只在冷启动建态时生效，旋转等
                    // 重建由 Saver 恢复上次选中页，通知点击落页随后 selectTab 覆盖
                    val pagerState = rememberTabPagerState(initialTab = savedDefaultHome.appTab)

                    // 日程页首挂载所需的持久化快照：启动协程在 IO 线程预读，首次切到
                    // 日程页时不再在主线程组合期读 5 项 prefs + 解析图片列表 JSON。
                    // 「跟随台历图」模式下 onCreate 已同步预读（见 savedDayInitial），
                    // 首帧即按当日用户图渲染，不再先闪默认台历图再切用户图
                    var dayInitial by remember { mutableStateOf<DayInitialData?>(savedDayInitial) }
                    // 数据管理页导入备份后递增：重新预读快照，让日程页背景图/图库立即跟上
                    var dataRestoreEpoch by remember { mutableStateOf(0) }
                    LaunchedEffect(dataRestoreEpoch) {
                        // 已有同步快照且不是恢复事件：跳过重复预读
                        if (dataRestoreEpoch == 0 && dayInitial != null) return@LaunchedEffect
                        dayInitial = withContext(Dispatchers.IO) {
                            runCatching { DayInitialData.load(this@MainActivity.applicationContext) }
                                .getOrDefault(DayInitialData())
                        }
                    }
                    // 课表页「跟随台历图片」的首帧快照：从日程页快照投影，数据类等值稳定，
                    // 其余无关重组不会连带课表页重绘；之后图库变更由课表页自行监听 prefs
                    val dayImageSnapshot = remember(dayInitial) {
                        dayInitial?.let {
                            DayImageSnapshot(
                                images = it.images,
                                selected = it.selectedImage,
                                randomEnabled = it.randomEnabled,
                                randomPick = it.randomPick,
                            )
                        }
                    }

                    // 日程页台历图 → 底部导航栏联动：台历铺满全屏（01）时导航栏跟随壁纸
                    // 明暗、上滑退出全屏按覆盖率跟手渐回全局配色。DayScreen 在组合内镜像
                    // 覆盖率与当前图明暗，本层只透传实例（值在导航栏叶子内读）
                    val dayNavImageState = remember { DayNavBarImageState() }

                    // 课表页颜色模式：背景图在场时解析逐页深浅覆盖（跟随壁纸/浅色/深色，
                    // 暗壁纸 → 深色），null = 不覆盖、沿用全局主题。跟随模式的当日图片与
                    // 课表页同源解析（同一 prefs 监听，随机轮播按日命中），壁纸明暗在 IO
                    // 线程按缩略图平均亮度判定。
                    // mode / image 是个性化页的离散字段：派生 State 收窄订阅——背景亮度
                    // 滑条的连续拖动不改这两项，不重组根组合
                    val scheduleBackgroundMode by remember {
                        derivedStateOf { scheduleBackgroundState.value.mode }
                    }
                    val scheduleBackgroundImage by remember {
                        derivedStateOf { scheduleBackgroundState.value.image }
                    }
                    val scheduleColorMode = scheduleColorModeState.value
                    val scheduleFollowDayImage = rememberScheduleFollowDayImage(
                        mode = scheduleBackgroundMode,
                        today = LocalToday,
                        initial = dayImageSnapshot,
                    )
                    val scheduleWallpaperDark = rememberScheduleWallpaperDark(
                        mode = scheduleBackgroundMode,
                        customImage = scheduleBackgroundImage,
                        followDayImage = scheduleFollowDayImage,
                    )
                    val scheduleOverrideDark = remember(
                        scheduleBackgroundMode,
                        scheduleColorMode,
                        scheduleWallpaperDark,
                    ) {
                        if (scheduleBackgroundMode == ScheduleBackgroundMode.None) {
                            null
                        } else {
                            scheduleColorMode.resolveDark(scheduleWallpaperDark)
                        }
                    }

                    // 回调记忆化：ScheduleScreen 的其余入参都稳定（repository 单例、editing 仅
                    // 编辑翻转才变），回调若每次重组都是新实例，切 tab 改 selectedTab 就会连带
                    // 课表页整树无谓重组，打乱 haze 源/效果同帧失效的节奏（快速切 tab 时顶栏
                    // 毛玻璃闪帧的诱因之一）。闭包捕获 rememberSaveable 的同一 State 实例，
                    // 语义与内联写法一致
                    val onEditingChange = remember { { value: Boolean -> editing = value } }
                    val onOverlayOverNavBarChange =
                        remember { { value: Boolean -> navBarHiddenByOverlay = value } }
                    val onOpenSettings = remember { { showSettings = true } }
                    // 教务导入浮层「账号与同步」：先置直达子页标志再开设置页（同一帧生效）
                    val onOpenAccountSync = remember {
                        {
                            settingsOpenAccountSync = true
                            showSettings = true
                        }
                    }
                    val onAccountSyncDirectlyOpened =
                        remember { { settingsOpenAccountSync = false } }
                    // AI 对话浮层的设置入口：直达设置页的 AI 设置子页
                    val onOpenAiSettings = remember {
                        {
                            settingsOpenAi = true
                            showSettings = true
                        }
                    }
                    val onAiSettingsDirectlyOpened = remember { { settingsOpenAi = false } }
                    // AI 对话浮层：日程页顶栏按钮与长按已选中导航胶囊共用同一实例
                    val onOpenAiChat = remember {
                        {
                            aiChatMounted = true
                            aiChatVisible = true
                        }
                    }
                    val onAiChatDismiss = remember { { aiChatVisible = false } }
                    val onAiChatDismissed = remember { { aiChatMounted = false } }
                    // 浮层内的设置入口：先收起浮层，再直达设置页 AI 子页
                    val onAiChatOpenSettings = remember {
                        {
                            aiChatVisible = false
                            onOpenAiSettings()
                        }
                    }
                    // 系统分享草稿消费：只清掉同一份草稿，避免连续分享时把后一份也清掉
                    val onAiShareDraftConsumed = remember {
                        { id: String ->
                            if (pendingAiShare.value?.id == id) {
                                pendingAiShare.value = null
                            }
                        }
                    }
                    // 分享草稿就绪（图片已导入）后拉起 AI 浮层。分享来自设置页时先收起设置，
                    // 否则浮层会被设置覆盖层压在下面
                    val aiShareDraft = pendingAiShare.value
                    LaunchedEffect(aiShareDraft?.id) {
                        if (aiShareDraft != null) {
                            showSettings = false
                            aiChatMounted = true
                            aiChatVisible = true
                        }
                    }
                    val onNewTodoSheetDismiss = remember { { showNewTodoSheet = false } }
                    // 页面 modifier 同理记忆化：Modifier.fillMaxSize() 每次调用都是新实例，
                    // 内联写在调用点上会让三页在每次切 tab 时都白重组一遍
                    val pageModifier = remember { Modifier.fillMaxSize() }
                    // 设置页入参记忆化（同款理由）：设置页各屏常驻组合，MainActivity 每次
                    // 重组若传出新的 lambda/Modifier，整棵设置树会白重组一遍。闭包捕获的
                    // 是同一批 State 实例，语义与内联写法一致
                    val onCloseSettings = remember { { showSettings = false } }
                    // 数据管理页导入备份完成：重新预读日程页快照（背景图/图库立即生效），
                    // 并回读课表背景设置——恢复会整体替换副本与 mode，内存态不能停在旧值
                    val onDataRestored = remember {
                        {
                            dataRestoreEpoch = dataRestoreEpoch + 1
                            scheduleBackgroundState.value =
                                ScheduleBackgroundStore.load(this@MainActivity)
                        }
                    }
                    val onSettingsThemeModeChange = remember {
                        { mode: ThemeMode ->
                            themeMode = mode
                            ThemePreferences.save(this@MainActivity, mode)
                        }
                    }
                    val onSettingsThemeAccentChange = remember {
                        { accent: AccentSpec ->
                            themeAccent = accent
                            ThemePreferences.saveAccent(this@MainActivity, accent)
                        }
                    }
                    // 实时落盘：滑条每一档变化同帧写回状态并写偏好（网格读同一状态，
                    // 浮层半屏时滑到哪就呈现到哪；个性化页与课表外观浮层两个入口共用）
                    val onSettingsCardHeightsChange = remember {
                        { scales: CardHeightScales ->
                            cardHeightsState.value = scales
                            CardHeightPreferences.save(this@MainActivity, scales)
                        }
                    }
                    // 实时落盘：同 onSettingsCardHeightsChange（apply 异步，不阻塞拖动）
                    val onSettingsCardCornerRadiusChange = remember {
                        { radius: Float ->
                            cardCornerRadiusState.value = radius
                            CourseCardCornerPreferences.save(this@MainActivity, radius)
                        }
                    }
                    // 实时落盘：同 onSettingsCardCornerRadiusChange
                    val onSettingsCardTextScaleChange = remember {
                        { scale: Float ->
                            cardTextScaleState.value = scale
                            CourseCardTextScalePreferences.save(this@MainActivity, scale)
                        }
                    }
                    val onSettingsShowTeacherChange = remember {
                        { show: Boolean ->
                            showTeacherState.value = show
                            TeacherDisplayPreferences.save(this@MainActivity, show)
                        }
                    }
                    val onSettingsShowCourseNoteChange = remember {
                        { show: Boolean ->
                            showCourseNoteState.value = show
                            CourseNoteDisplayPreferences.save(this@MainActivity, show)
                        }
                    }
                    val onSettingsShowGridLinesChange = remember {
                        { show: Boolean ->
                            showGridLinesState.value = show
                            GridLinePreferences.save(this@MainActivity, show)
                        }
                    }
                    val onSettingsScheduleCardStyleChange: (ScheduleCardStyle) -> Unit = remember {
                        { style: ScheduleCardStyle ->
                            scheduleCardStyleState.value = style
                            ScheduleCardStylePreferences.save(this@MainActivity, style)
                            // 小组件样式默认「跟随课表」：课表换样式后立即重绘快照，
                            // 固定样式的组件也会被安全地重绘一次（快照内容不变）
                            lifecycleScope.launch {
                                refreshTodayCoursesWidget(this@MainActivity.applicationContext)
                            }
                        }
                    }
                    // 课表背景设置：只改状态即时生效，落盘由上方同拍效应统一完成
                    //（亮度/模糊滑条的逐档变化同样即时写入）。模式/图片离散切换在回调里
                    // 再即时落一次——进程被杀也不丢选择；换自定义图片后异步清理旧副本，
                    // 避免反复换图累积孤儿文件
                    val onSettingsScheduleBackgroundChange: (ScheduleBackgroundSettings) -> Unit =
                        remember {
                            { settings: ScheduleBackgroundSettings ->
                                val previous = scheduleBackgroundState.value
                                scheduleBackgroundState.value = settings
                                if (settings.mode != previous.mode ||
                                    settings.image != previous.image
                                ) {
                                    ScheduleBackgroundStore.save(this@MainActivity, settings)
                                }
                                val replaced = previous.image?.takeIf { it != settings.image }
                                if (replaced != null) {
                                    lifecycleScope.launch(Dispatchers.IO) {
                                        ScheduleBackgroundStore.deleteImage(
                                            this@MainActivity.applicationContext,
                                            replaced,
                                        )
                                    }
                                }
                            }
                        }
                    val onSettingsScheduleColorModeChange = remember {
                        { mode: ScheduleColorMode ->
                            scheduleColorModeState.value = mode
                            ScheduleColorModePreferences.save(this@MainActivity, mode)
                        }
                    }
                    val onSettingsMaterialModeChange = remember {
                        { mode: MaterialMode ->
                            materialModeState.value = mode
                            MaterialPreferences.save(this@MainActivity, mode)
                        }
                    }
                    // 实时落盘：同 onSettingsCardCornerRadiusChange（apply 异步，不阻塞拖动）
                    val onSettingsLiquidSoftnessChange = remember {
                        { softness: Float ->
                            liquidSoftnessState.value = softness
                            LiquidSoftnessPreferences.save(this@MainActivity, softness)
                        }
                    }
                    val onSettingsTodoMasonryChange = remember {
                        { enabled: Boolean ->
                            todoMasonryState.value = enabled
                            TodoInboxPreferences.saveMasonryView(this@MainActivity, enabled)
                        }
                    }
                    val onSettingsOverlayTopBarBlurChange = remember {
                        { enabled: Boolean ->
                            overlayTopBarBlurState.value = enabled
                            OverlayTopBarPreferences.save(this@MainActivity, enabled)
                        }
                    }
                    val onSettingsShowOverdueTodosChange = remember {
                        { enabled: Boolean ->
                            showOverdueTodosState.value = enabled
                            AgendaPreferences.saveShowOverdueTodos(this@MainActivity, enabled)
                        }
                    }
                    val onSettingsDefaultHomeChange = remember {
                        { page: DefaultHomePage ->
                            defaultHomeState.value = page
                            DefaultHomePagePreferences.save(this@MainActivity, page)
                        }
                    }
                    val settingsModifier = remember { Modifier.fillMaxSize() }

                    // 通知点击落页：消费 pendingNotificationTab（冷启动 extras / onNewIntent 写入）
                    // 切到对应 tab；target 与当前一致时 selectTab 幂等直接返回
                    LaunchedEffect(pendingNotificationTab.value) {
                        pendingNotificationTab.value?.let { target ->
                            pagerState.selectTab(target)
                            pendingNotificationTab.value = null
                        }
                    }

                    // 首帧之后空闲预热：提前组合其余页面并录好停靠冻结帧，首次切页只剩
                    // 矩阵动画 + 整帧重放。依赖拆分：待办/课表页只依赖容器（仓库为 null
                    // 时页面只画加载指示，提前预热没有意义），日程页才依赖预读快照
                    // dayInitial（快照就绪前 Agenda 分支根本不组合 DayScreen）。
                    // 两段互斥列表，prewarm 内部对 mountedTabs 判重，并发安全
                    LaunchedEffect(pagerState, repository, todoRepository) {
                        if (repository == null || todoRepository == null) return@LaunchedEffect
                        withFrameNanos { }
                        pagerState.prewarm(listOf(AppTab.Todo, AppTab.Timetable))
                    }
                    LaunchedEffect(pagerState, dayInitial) {
                        if (dayInitial == null) return@LaunchedEffect
                        withFrameNanos { }
                        pagerState.prewarm(listOf(AppTab.Agenda))
                    }

                    // 冷启动首帧后空闲预热玻璃 SkSL：即使当前材质不是玻璃也提前编译一次（幂等），
                    // 让之后进入设置切换玻璃或首次遇到玻璃界面时无需在主线程临时编译
                    LaunchedEffect(Unit) {
                        withFrameNanos { }
                        prewarmGlassShadersIfNeeded()
                    }

                    // 进入设置即后台预热玻璃 SkSL（幂等）：材质切换入口在设置内（个性化 → 材质），
                    // 提前编译可让用户点到「玻璃」时无需在主线程临时编译
                    LaunchedEffect(showSettings) {
                        if (showSettings) prewarmGlassShadersIfNeeded()
                    }

                    // 设置页覆盖层预热帧：等 tab 预热与首批重录落定后再做，避免与切页/
                    // 首挂载抢同一帧。预热期根页停在 x=0、alpha≈0.01（见 PageOverlayTransition），
                    // 两帧就够 Haze 初始化 + 冻结层录制；用户若在此期间打开设置，visible
                    // 翻转会让位给正常转场，finally 保证近透明覆盖层不会残留。
                    // 一次性：首轮完成后（或用户已打开过设置）不再重复，关闭设置不重新预热
                    LaunchedEffect(pagerState, dayInitial, showSettings) {
                        if (settingsPrewarmed || dayInitial == null) return@LaunchedEffect
                        if (showSettings) {
                            // 用户已打开设置：真实帧已经渲染，无需预热，也不再重复
                            settingsPrewarmed = true
                            return@LaunchedEffect
                        }
                        withFrameNanos { }
                        delay(SettingsPrewarmDelayMillis)
                        if (showSettings) {
                            settingsPrewarmed = true
                            return@LaunchedEffect
                        }
                        // 与切页动画互斥：预热会抢同一帧，先等选中页落定再画
                        snapshotFlow {
                            pagerState.transitionFor(pagerState.selectedTab)?.isTransitioning == true
                        }.first { !it }
                        if (showSettings) {
                            settingsPrewarmed = true
                            return@LaunchedEffect
                        }
                        settingsPrewarm = true
                        try {
                            // 预热帧 1：预热态首次绘制（Haze 初始化 + 首轮冻结帧录制）
                            withFrameNanos { }
                            // 等根页顶栏实测高度就绪（正常启动时首帧已量过，这里是防御；
                            // 超时兜底不拖死预 warm）——冻结键含顶栏高度，量高前录的帧
                            // 与打开态键不一致
                            withTimeoutOrNull(SettingsPrewarmReadyTimeoutMillis) {
                                snapshotFlow { settingsRootTopBarHeight.value > 0.dp }
                                    .first { it }
                            }
                            // 按真实高度重录 + 出图/录制余量各一帧
                            withFrameNanos { }
                            withFrameNanos { }
                        } finally {
                            settingsPrewarm = false
                            settingsPrewarmed = true
                        }
                    }

                    // 一次性存储降级提示：get() 返回即 bootstrap 完成，loadState 已定型
                    LaunchedEffect(repository) {
                        val repo = repository ?: return@LaunchedEffect
                        val message = when (repo.loadState.value) {
                            LoadState.Ready -> null
                            LoadState.RestoredFromBackup -> R.string.load_state_restored
                            LoadState.ResetAfterCorruption -> R.string.load_state_reset
                        }
                        if (message != null) {
                            Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                        }
                    }

                    // 后台落盘失败提示：内存先发后写盘失败发生在后台（仓库已回滚到磁盘一致的
                    // 状态），这里统一提示一次，避免静默丢改动
                    LaunchedEffect(Unit) {
                        PersistFailureBus.details.collect {
                            Toast.makeText(
                                this@MainActivity,
                                R.string.error_persist_failed,
                                Toast.LENGTH_SHORT,
                            ).show()
                        }
                    }

                    // 通知续排：课表/待办数据首次加载完成与每次变化（编辑课程、增删改待办等）
                    // 都整体重排提醒闹钟（首条 emit 即冷启动排闹）；通知设置的变化由通知页自己
                    // 触发重排，不经过这里。debounce 合并连发的数据变更，只重排一次；
                    // 首个窗口再延后到首帧/预热之后，排期本身已下沉 IO，不再占主线程
                    LaunchedEffect(repository, todoRepository) {
                        val scheduleRepository = repository ?: return@LaunchedEffect
                        val todoRepository = todoRepository ?: return@LaunchedEffect
                        delay(NotificationInitialDelayMillis)
                        combine(scheduleRepository.activeSchedule, todoRepository.todos) { _, _ -> }
                            .debounce(500)
                            .collect {
                                // 内存先发后磁盘可能还在合并落盘：排期读盘前先冲刷，避免按旧数据排
                                scheduleRepository.flush()
                                todoRepository.flush()
                                NotificationScheduler.reschedule(this@MainActivity.applicationContext)
                            }
                    }

                    // 今日课程小组件：课表首次加载完成与每次变化（编辑课程、同步、切换课表）
                    // 都整体重绘，并续排节次边界闹钟。debounce 与通知续排同拍合并连发变更；
                    // widget 无实例时 updateAll 为空操作，不影响没装组件的用户
                    LaunchedEffect(repository) {
                        val scheduleRepository = repository ?: return@LaunchedEffect
                        val appContext = this@MainActivity.applicationContext
                        scheduleRepository.activeSchedule
                            .debounce(500)
                            .collect {
                                refreshTodayCoursesWidget(appContext)
                                WidgetRefresh.scheduleNext(appContext)
                            }
                    }

                    // 启动时自动同步：每次冷启动静默同步一次（开关关则跳过），
                    // 有更新发系统通知汇报，无更新零提示。学校会话惰性装配，
                    // 失败只影响本次同步（runCatching），不拖垮 UI
                    LaunchedEffect(dailySync) {
                        val controller = dailySync ?: return@LaunchedEffect
                        val appContext = applicationContext
                        try {
                            controller.runAtStartup(appContext)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // 学校适配失败只影响本次同步，不影响其它页面
                        }
                    }

                    // 启动时检查更新：开关（检查更新浮层结果卡内的「启动时检查更新」）开启
                    // 且真冷启动时，等首帧/预热落定后静默检查一次远端清单——命中新版本弹
                    // 「检查更新」浮层（下方根级挂载，复用关于页同一层浮层），已是最新、
                    // 检查失败或开关关闭都零提示，不打扰启动。旋转等重建（coldStart = false）不重查
                    var startupUpdate by remember { mutableStateOf<AvailableUpdate?>(null) }
                    val onStartupUpdateConsumed = remember { { startupUpdate = null } }
                    LaunchedEffect(coldStart) {
                        if (!coldStart) return@LaunchedEffect
                        delay(UpdateCheckStartupDelayMillis)
                        val appContext = applicationContext
                        if (!AppUpdatePreferences.loadCheckOnStartup(appContext)) {
                            return@LaunchedEffect
                        }
                        try {
                            val result = AppUpdateChecker(
                                packageName = packageName,
                                currentVersionCode = appVersionCode(appContext),
                                language = resources.configuration.locales[0].language,
                            ).check()
                            when (result) {
                                is UpdateCheckResult.Available -> {
                                    startupUpdate = result.update
                                    // 命中即记录：设置根页「关于」入口卡 / 关于页检查更新行
                                    // 右侧补「新版本」徽标
                                    AppUpdatePreferences.saveKnownAvailableVersionCode(
                                        appContext,
                                        result.update.versionCode,
                                    )
                                }
                                is UpdateCheckResult.UpToDate ->
                                    // 已是最新：清掉徽标记录（含清单撤版回退的情形）
                                    AppUpdatePreferences.saveKnownAvailableVersionCode(appContext, 0L)
                                is UpdateCheckResult.Failed -> Unit
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // 检查链路自身不抛异常，这里只兜底：启动期检查失败零提示
                        }
                    }

                    // 容器就绪后的后台预热：AI 历史延后 300ms 装配（不阻塞首帧）；
                    // 学校会话立即在后台装配（ScheduleScreen/设置页读 activeSession 槽位）
                    LaunchedEffect(container) {
                        container?.warmUpAiChat()
                    }
                    LaunchedEffect(container?.schools) {
                        val schools = container?.schools ?: return@LaunchedEffect
                        try {
                            schools.session()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (_: Exception) {
                            // activeSession 已置 Failed，UI 按槽位展示；下次触发可重试
                        }
                    }

                    // 回前台重录顶栏转场冻结帧：进多任务/回桌面时窗口不可见，系统会丢弃
                    // RenderNode 的显示列表（haze 为同一问题在 onStop 释放捕获层，
                    // chrisbanes/haze#497），transitionFreeze 录制的就位帧随之清空。
                    // 可见页回前台全量重画即自愈（就位分支照常重录）；停靠页（x=±1.2、
                    // alpha=0）永远处于「转场中」判定（x≠0），冻结层只重放、从不重录，
                    // 空帧会一直带进下次切回课表页的滑入——顶栏整条空白露出底色
                    val lifecycleOwner = LocalLifecycleOwner.current
                    LaunchedEffect(lifecycleOwner) {
                        lifecycleOwner.lifecycle.currentStateFlow.collect { state ->
                            if (state != Lifecycle.State.RESUMED) {
                                // 设置页各屏隐藏时不录制（Haze 已卸载），窗口不可见后
                                // 旧帧可能被系统清空：递增代际让冻结键失配，下次打开
                                // 先实时绘制、落定后再录新帧，绝不重放空帧/过期帧
                                settingsFreezeEpoch++
                                return@collect
                            }
                            pagerState.reRecordParkedTabs()
                        }
                    }

                    // 深浅主题 / 主题色切换后重录停靠页冻结帧：冻结帧录的是录制当时主题的
                    // 整条栏面（兜底色 + Haze 模糊输出 + 胶囊），停靠页只重放不重录——切完
                    // 主题再切回该页，滑入全程整帧重放旧主题栏面，落定那帧才换新（顶栏模糊
                    // 慢半拍才变色，旧深色栏面压在浅色页上穿帮一瞬，反之亦然）。切主题即
                    // 回位重录新主题帧，后续滑入重放的就是新帧——主题色同理：只换 accent
                    // 不换深浅时同样是整条栏面换色，必须一并重录。课表页深浅覆盖
                    // （scheduleOverrideDark）变化同理：停靠的课表页整条栏面换深浅
                    LaunchedEffect(darkTheme, themeAccent, scheduleOverrideDark) {
                        pagerState.reRecordParkedTabs()
                    }

                    // 今日课程小组件跟随外观：切深浅 / 换主题色后立即重绘。widget 侧从
                    // theme_prefs 读同一份外观，颜色仍由 buildFreshColorScheme 装配
                    LaunchedEffect(darkTheme, themeAccent) {
                        refreshTodayCoursesWidget(this@MainActivity.applicationContext)
                    }

                    // 跨天后重录停靠页冻结帧：日程页背景图/日期随 LocalToday 变化，旧帧
                    // 的内容键已失效；停靠页只重放不重录，主动补一帧新画面，首次切回仍能
                    // 全程冻结。重录若撞上背景图 cross-dissolve，冻结键里的 settled 状态
                    // 会让该帧在淡入完成后自动失效（回退实时绘制），不会重放半程淡入
                    LaunchedEffect(LocalToday) {
                        pagerState.reRecordParkedTabs()
                    }

                    // 材质模式：玻璃 / 磨砂时把页面世界标记成 Haze 采样源，三胶囊经 glassSurface
                    // 按有效材质出底（玻璃折射 / 磨砂高斯模糊，均含染色）；普通材质不挂源。
                    // 采样内容 = 页面底色 + 各 tab 页——底色必须画在 hazeSource 内侧（Haze 只录
                    // 节点内侧内容，色画外侧会漏采、材质后漏透明像素）；导航栏在采样 Box 之外，
                    // 材质不会照见自己。blur 需 API 31+，currentMaterialMode 已含该门控。
                    val useMaterial = currentMaterialMode() != MaterialMode.Plain
                    val navHazeState = rememberHazeState()
                    // 导航栏显隐：编辑态 / 页内全屏浮层 / AI 对话浮层在场时隐藏（退场动画仍占组合）。
                    // 采样层只在导航栏真正留在组合里时挂载——退场动画中胶囊仍在屏上取样，
                    // 提前摘层会采到过期底图；完全离场后再摘，长时间编辑/浮层期间采样零开销
                    val navBarVisible = !editing && !navBarHiddenByOverlay && !aiChatMounted
                    val navBarVisibility = remember { MutableTransitionState(navBarVisible) }
                    navBarVisibility.targetState = navBarVisible
                    val navBarMounted =
                        navBarVisibility.currentState || navBarVisibility.targetState

                    // 系统栏外观：主题切换（含设置页即时改选）后重设；enableEdgeToEdge 幂等。
                    // 课表页颜色模式覆盖时（选中课表页、无根级浮层遮挡），状态栏/导航栏图标
                    // 跟随课表页深浅；其余情况跟全局主题（DayScreen 在日程页内按台历状态
                    // 再覆写状态栏图标）。宿主每次重组都重写，内层覆写不会被此处打回；
                    // selectedTab 收进宿主内读取，切 tab 不再让屏幕级 lambda 整体失效
                    SystemBarsEffect(
                        activity = this@MainActivity,
                        pagerState = pagerState,
                        scheduleOverrideDark = scheduleOverrideDark,
                        settingsOpen = showSettings,
                        aiChatMounted = aiChatMounted,
                        globalDark = darkTheme,
                    )

                    // 设置页覆盖层完整转场（ui.motion 的 PageOverlayTransition）：下层让位视差、
                    // 压暗遮罩、右滑进出场与转场期左缘圆角都在其中，与个性化子页共用同一实现
                    PageOverlayTransition(
                        visible = showSettings,
                        // 进度状态外部持有：供 behind 里的 tab 页面在视差期间冻结 Haze
                        state = settingsOverlayState,
                        // 空闲预热帧：仅在不打开时生效，打开即让位给正常转场
                        prewarm = settingsPrewarm,
                        modifier = Modifier
                            .fillMaxSize()
                            // 页面世界的基础底色，随主题即时切换：窗口 windowBackground（XML
                            // 主题）只在 Activity 重建时更新，应用内切颜色模式后仍是旧色；
                            // tab 转场旧页淡出、设置页转场视差让位时都会露出页面背后的底色，
                            // 用这层 Compose background 兜住，转场底色才跟着主题走
                            .background(MaterialTheme.colorScheme.background)
                            // 非 focusable 菜单的「点外部收起」：整窗内容都在本层之下，
                            // 按下观察覆盖三屏、底部导航与所有浮层（见 MenuOutsideTap）
                            .menuOutsideTapDismiss(),
                        behind = {
                            // 已挂载的页面层（惰性挂载与常驻机制见 TabPagerState/TabPager）：
                            // 每页由 TabPager 包一层 Box 承载转场变换，页面内容仅组合一次、
                            // 之后常驻；tab 分派与各屏参数在本 lambda 内装配。
                            // 玻璃开启时外面包一层采样源 Box（TabPager 无 modifier 参数）：
                            // hazeSource 与页面底色挂在同一节点；关闭时不挂，Box 纯透传不影响原渲染路径
                            Box(
                                Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (useMaterial && navBarMounted) {
                                            Modifier
                                                .hazeSource(navHazeState)
                                                .background(MaterialTheme.colorScheme.background)
                                        } else {
                                            Modifier
                                        },
                                    ),
                            ) {
                                // 设置页视差状态只注入 tab 页面世界：页内顶栏/日程页
                                // 据此外在视差期间冻结 Haze 模糊输出。设置页自身内容
                                // 不消费该 local（嵌套覆盖层移动的是设置页内容）
                                CompositionLocalProvider(
                                    LocalPageOverlayTransform provides settingsOverlayState,
                                ) {
                                    TabPager(state = pagerState) { tab, transition ->
                                        when (tab) {
                                            AppTab.Agenda -> {
                                                // 快照就绪前不组合：保证预热的这一帧就是完整
                                                // 画面（冻结帧才录得到真实内容），寻常启动时
                                                // 加载只需几毫秒，用户无感
                                                val initial = dayInitial
                                                if (initial != null) {
                                                    DayScreen(
                                                        initialData = initial,
                                                        modifier = pageModifier,
                                                        // 是否选中 tab：State 形态透传——组合期只建
                                                        // 派生状态，真实读取收在日程页内部的小宿主
                                                        //（视差/状态栏/预优化/手势门控），切 tab 不再
                                                        // 让本页函数体重组
                                                        active = remember(tab) {
                                                            derivedStateOf {
                                                                tab == pagerState.selectedTab
                                                            }
                                                        },
                                                        // 日历卡待办小点的数据源（网格窗口内取覆盖日期）
                                                        todoRepository = todoRepository,
                                                        // 上课提醒卡数据源：今天该上的课 + 当前时刻 →
                                                        // 倒计时/上课中/课已上完/今日无课
                                                        scheduleRepository = repository,
                                                        // 待办提醒卡标签配色数据源（与待办页同源）
                                                        tagRepository = tagRepository,
                                                        // 查看非今天日期时是否仍显示逾期待办（个性化页开关）
                                                        showOverdueTodos = showOverdueTodosState,
                                                        // AI 对话入口：宿主根级浮层，与长按选中导航胶囊共用
                                                        onOpenAiChat = onOpenAiChat,
                                                        // 选择图片浮层在场时藏底部导航栏（同课表/待办页浮层）
                                                        onOverlayOverNavBarChange = onOverlayOverNavBarChange,
                                                        // tab 转场状态：01/02 的 Haze 冻结层据此重放就位帧
                                                        tabTransition = transition,
                                                        // 台历图 → 底部导航栏明暗联动（覆盖率/明暗由页内镜像）
                                                        navImageState = dayNavImageState,
                                                    )
                                                }
                                            }
                                            AppTab.Timetable -> {
                                                // 课表页颜色模式：背景图在场时按设置覆盖深浅
                                                // （跟随壁纸/浅色/深色），只包课表页及其页内
                                                // 浮层；无覆盖时与全局主题同值。包层常驻、不按
                                                // 开关增删——切换模式不能让课表页整树重建丢状态
                                                FreshTheme(
                                                    darkTheme = scheduleOverrideDark ?: darkTheme,
                                                    accent = themeAccent,
                                                ) {
                                                    ScheduleScreen(
                                                        modifier = pageModifier,
                                                        repository = repository,
                                                        todoRepository = todoRepository,
                                                        // 课程详情内待办详情的标签配色与编辑浮层的标签选择
                                                        tagRepository = tagRepository,
                                                        editing = editing,
                                                        onEditingChange = onEditingChange,
                                                        onOverlayOverNavBarChange = onOverlayOverNavBarChange,
                                                        onOpenSettings = onOpenSettings,
                                                        onOpenAccountSync = onOpenAccountSync,
                                                        // AI 识别导入：未配置引导态与设置页 AI 子页直达
                                                        aiChatRepository = aiChatRepository,
                                                        onOpenAiSettings = onOpenAiSettings,
                                                        schools = schools,
                                                        tabTransition = transition,
                                                        // 课程卡片高度倍率（个性化页 / 课表外观浮层
                                                        // 滑条写入）：单份实时状态同时喂网格与浮层，
                                                        // 滑到哪课表就呈现到哪
                                                        cardHeights = cardHeightsState,
                                                        // 课程卡片教师行显隐（个性化页开关写入）
                                                        showTeacher = showTeacherState,
                                                        // 课程卡片备注显隐（个性化页开关写入）
                                                        showCourseNote = showCourseNoteState,
                                                        // 网格线显隐（个性化页开关写入）
                                                        showGridLines = showGridLinesState,
                                                        // 课表样式（个性化页选择行写入）：顶栏与课程卡配色
                                                        cardStyle = scheduleCardStyleState,
                                                        // 课程卡片圆角（同上，实时跟手）
                                                        cardCornerRadius = cardCornerRadiusState,
                                                        // 课程卡片文字大小倍率（同上，实时跟手）
                                                        cardTextScale = cardTextScaleState,
                                                        // 课表页背景图（个性化页「课表背景图」写入）
                                                        scheduleBackground = scheduleBackgroundState,
                                                        // 课表外观浮层（顶栏「更多」→「课表外观」）：
                                                        // 写回回调与个性化页同源，变化即时落盘
                                                        onCardHeightsChange = onSettingsCardHeightsChange,
                                                        onCardCornerRadiusChange =
                                                            onSettingsCardCornerRadiusChange,
                                                        onCardTextScaleChange =
                                                            onSettingsCardTextScaleChange,
                                                        onShowTeacherChange = onSettingsShowTeacherChange,
                                                        onShowCourseNoteChange = onSettingsShowCourseNoteChange,
                                                        onShowGridLinesChange = onSettingsShowGridLinesChange,
                                                        onScheduleCardStyleChange =
                                                            onSettingsScheduleCardStyleChange,
                                                        onScheduleBackgroundChange =
                                                            onSettingsScheduleBackgroundChange,
                                                        scheduleColorMode = scheduleColorModeState,
                                                        onScheduleColorModeChange =
                                                            onSettingsScheduleColorModeChange,
                                                        // 跟随模式当日台历图：根层已统一解析（配色与
                                                        // 页内渲染共用），下传免去页内二次监听与解析
                                                        followDayImage = scheduleFollowDayImage,
                                                        // 页内 OverlaySheet 家族跟应用主题：颜色模式
                                                        // 只覆盖课表页内容，浮层深浅与壁纸无关
                                                        overlayDarkTheme = darkTheme,
                                                    )
                                                }
                                            }
                                            AppTab.Todo -> CompositionLocalProvider(
                                                LocalTodoSourceBadges provides todoSourceBadges,
                                            ) {
                                                TodoScreen(
                                                    modifier = pageModifier,
                                                    repository = todoRepository,
                                                    tagRepository = tagRepository,
                                                    scheduleRepository = repository,
                                                    showNewTodoSheet = showNewTodoSheet,
                                                    onNewTodoSheetDismiss = onNewTodoSheetDismiss,
                                                    onOverlayOverNavBarChange = onOverlayOverNavBarChange,
                                                    tabTransition = transition,
                                                    // 收集箱「瀑布流视图」开关（个性化页写入，默认开启）
                                                    masonryView = todoMasonryState,
                                                    // 学校注册表与自动同步入口（待办页下拉同步用）
                                                    schools = schools,
                                                    dailySync = dailySync,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            // 编辑态或课表页全屏浮层在场时隐藏底部导航栏（设计稿如此，也避免编辑中途被切走）：
                            // 下移出屏 / 上移入屏，与网格收拢、遮罩（ScheduleScreen 内）共用
                            // [Motion.EditMillis] + [Motion.Overlay]，同一个 editing 翻转同帧启动；
                            // 顶栏换场同帧但另用更缓的 [Motion.Standard]（见 ScheduleScreen）
                            AnimatedVisibility(
                                visibleState = navBarVisibility,
                                enter = slideInVertically(
                                    // 从自身高度下方起步：上移入
                                    animationSpec = tween(Motion.EditMillis, easing = Motion.Overlay),
                                ) { it } + fadeIn(tween(Motion.EditMillis, easing = Motion.Overlay)),
                                exit = slideOutVertically(
                                    // 滑向自身高度下方：下移出
                                    animationSpec = tween(Motion.EditMillis, easing = Motion.Overlay),
                                ) { it } + fadeOut(tween(Motion.EditMillis, easing = Motion.Overlay)),
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    // 导航栏永远压在所有页面之上：页面 z 序随选中递增无上界，
                                    // 用极大值一劳永逸——切 tab 转场中新页从它下方滑过，它纹丝不动
                                    .zIndex(Float.MAX_VALUE),
                            ) {
                                // 顶部余量见 NavBarTransitionHeadroom：转场层 alpha 合成按层
                                // 边界裁剪，按压放大的「新建」胶囊顶边与投影必须留在层内。
                                // 外层包壁纸联动配色：课表页（颜色模式覆盖）与日程页（台历图
                                // 铺满全屏）的导航栏颜色随壁纸明暗，切页/退出全屏渐变回全局
                                WallpaperNavBarColors(
                                    activeTab = pagerState.selectedTab,
                                    scheduleDark = scheduleOverrideDark,
                                    dayImage = dayNavImageState,
                                    globalDark = darkTheme,
                                    accent = themeAccent,
                                ) {
                                    val navTabItems = rememberNavTabItems()
                                    val navLongPressLabel = if (navAiLongPressEnabled) {
                                        stringResource(R.string.cd_nav_ai_long_press)
                                    } else {
                                        null
                                    }
                                    BottomNavBar(
                                        tabs = navTabItems,
                                        selectedIndex = pagerState.selectedTab.ordinal,
                                        modifier = Modifier.padding(top = NavBarTransitionHeadroom),
                                        // 关闭时必须传 null：状态非空即玻璃（材质层再判开关），
                                        // 采样状态对象本身常驻（源挂载与否由 useMaterial 门控），
                                        // 普通材质传 null，胶囊走实心底
                                        hazeState = if (useMaterial) navHazeState else null,
                                        // 退场动画期间仍在组合中，挡掉点击：编辑中途或浮层打开时不许切 tab。
                                        // 设置页是模态覆盖层：打开与转场期间导航不切页（否则设置会盖着
                                        // 背后新 tab，状态不一致）。待办页已选中时胶囊即「新建」入口
                                        onTabSelected = { index ->
                                            val tab = AppTab.entries[index]
                                            if (!editing && !navBarHiddenByOverlay && !aiChatMounted &&
                                                !showSettings && !settingsOverlayState.isTransforming
                                            ) {
                                                if (tab == pagerState.selectedTab && tab == AppTab.Todo) {
                                                    showNewTodoSheet = true
                                                } else {
                                                    pagerState.selectTab(tab)
                                                }
                                            }
                                        },
                                        // 长按已选中的胶囊呼出 AI 对话浮层（AI 设置页可关，默认开启）：
                                        // 与点击同款闸门，编辑态/页内浮层退场/设置页模态期间不响应
                                        onTabLongPress = if (navAiLongPressEnabled) {
                                            { _ ->
                                                if (!editing && !navBarHiddenByOverlay && !aiChatMounted &&
                                                    !showSettings && !settingsOverlayState.isTransforming
                                                ) {
                                                    onOpenAiChat()
                                                }
                                            }
                                        } else {
                                            null
                                        },
                                        longPressLabel = navLongPressLabel,
                                    )
                                }
                            }

                            // AI 对话浮层：根级挂载，任 tab 的选中胶囊长按都能唤起；位于页面世界
                            // 与导航栏之上、设置页覆盖层之下。整棵浮层树包在一层同级 zIndex 的
                            // Box 里——浮层内部「所有对话」/待办详情等叠层必须留在同一 z 组内；
                            // 若只给主浮层挂 zIndex，后组合的叠层会被主浮层压住（管理浮层错位）
                            if (aiChatMounted) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .zIndex(Float.MAX_VALUE),
                                ) {
                                    AiChatOverlay(
                                        visible = aiChatVisible,
                                        onDismiss = onAiChatDismiss,
                                        onDismissed = onAiChatDismissed,
                                        aiChatRepository = aiChatRepository,
                                        todoRepository = todoRepository,
                                        tagRepository = tagRepository,
                                        scheduleRepository = repository,
                                        onOpenSettings = onAiChatOpenSettings,
                                        draft = aiShareDraft,
                                        onDraftConsumed = onAiShareDraftConsumed,
                                    )
                                }
                            }
                        },
                    ) {
                        // 冻结帧代际：各屏顶栏的冻结键读它；离开 RESUMED 后自动失效，
                        // 避免重放被系统清空的旧帧
                        // 顶栏量高就绪信号：子页首次打开预 warm 等它（见 SettingsScreen）
                        CompositionLocalProvider(
                            LocalSettingsFreezeEpoch provides settingsFreezeEpoch,
                            LocalSettingsTopBarMeasured provides settingsSubPrewarmMeasured,
                        ) {
                            SettingsScreen(
                                onClose = onCloseSettings,
                                repository = repository,
                                schools = schools,
                                // 数据管理子页：备份导入后重载待办/标签内存态，并回调重读日程页快照
                                todoRepository = todoRepository,
                                tagRepository = tagRepository,
                                onDataRestored = onDataRestored,
                                // AI 设置子页的数据源（连接/Key/清空历史）；根页入口卡展示配置态
                                aiChatRepository = aiChatRepository,
                                openAccountSyncDirectly = settingsOpenAccountSync,
                                onAccountSyncDirectlyOpened = onAccountSyncDirectlyOpened,
                                openAiSettingsDirectly = settingsOpenAi,
                                onAiSettingsDirectlyOpened = onAiSettingsDirectlyOpened,
                                themeMode = themeMode,
                                onThemeModeChange = onSettingsThemeModeChange,
                                themeAccent = themeAccent,
                                onThemeAccentChange = onSettingsThemeAccentChange,
                                cardHeights = cardHeightsState,
                                // 逐档写回即落盘（回调内即时保存，网格同帧跟手）
                                onCardHeightsChange = onSettingsCardHeightsChange,
                                cardCornerRadius = cardCornerRadiusState,
                                // 逐档写回即落盘（同上）
                                onCardCornerRadiusChange = onSettingsCardCornerRadiusChange,
                                cardTextScale = cardTextScaleState,
                                // 逐档写回即落盘（同上）
                                onCardTextScaleChange = onSettingsCardTextScaleChange,
                                showTeacher = showTeacherState,
                                // 只改内存即时生效 + 即时落盘（布尔翻转无连续变化，无需去抖）
                                onShowTeacherChange = onSettingsShowTeacherChange,
                                showCourseNote = showCourseNoteState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onShowCourseNoteChange = onSettingsShowCourseNoteChange,
                                showGridLines = showGridLinesState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onShowGridLinesChange = onSettingsShowGridLinesChange,
                                scheduleCardStyle = scheduleCardStyleState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onScheduleCardStyleChange = onSettingsScheduleCardStyleChange,
                                scheduleBackground = scheduleBackgroundState,
                                // 只改内存即时生效 + 即时落盘（离散切换，同 showTeacher）；
                                // 换图时旧副本在回调内异步清理
                                onScheduleBackgroundChange = onSettingsScheduleBackgroundChange,
                                scheduleColorMode = scheduleColorModeState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）；课表页与
                                // 底部导航栏的深浅覆盖随状态翻转
                                onScheduleColorModeChange = onSettingsScheduleColorModeChange,
                                materialMode = materialModeState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onMaterialModeChange = onSettingsMaterialModeChange,
                                liquidSoftness = liquidSoftnessState,
                                // 逐档写回即落盘（同 cardCornerRadius），液态组件读根部下发状态
                                onLiquidSoftnessChange = onSettingsLiquidSoftnessChange,
                                todoMasonry = todoMasonryState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onTodoMasonryChange = onSettingsTodoMasonryChange,
                                overlayTopBarBlur = overlayTopBarBlurState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onOverlayTopBarBlurChange = onSettingsOverlayTopBarBlurChange,
                                showOverdueTodos = showOverdueTodosState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）
                                onShowOverdueTodosChange = onSettingsShowOverdueTodosChange,
                                defaultHome = defaultHomeState,
                                // 只改内存即时生效 + 即时落盘（同 showTeacher）；冷启动落页由
                                // rememberTabPagerState 的 initialTab 读同一份偏好
                                onDefaultHomeChange = onSettingsDefaultHomeChange,
                                // 设置页根页顶栏的冻结层要读外层覆盖层进度
                                overlayTransitionState = settingsOverlayState,
                                // 根页顶栏实测高度：空闲预 warm 据此等「量高就绪」
                                rootTopBarHeightState = settingsRootTopBarHeight,
                                modifier = settingsModifier,
                            )
                        }
                    }

                    // 启动自动检查命中的更新浮层：组合在设置页覆盖层之后（画在其上），
                    // 复用关于页同一层「发现新版本 → 下载 → 安装」浮层；手动入口仍由
                    // AboutScreen 自持，两层实例互不干扰
                    AboutUpdateSheet(
                        request = null,
                        startupUpdate = startupUpdate,
                        onStartupUpdateConsumed = onStartupUpdateConsumed,
                    )
                }
            }
        }
    }
}

/**
 * 进程级依赖容器：remember 持有、LaunchedEffect 内调起 suspend [AppContainer.get]。
 * 返回即核心三库磁盘加载完成（并行装配）；学校会话与 AI 历史不再阻塞容器返回，
 * 分别由宿主后台预热/惰性装配。null 仅首帧毫秒级（各屏自行显示加载态）。
 */
@Composable
private fun rememberAppContainer(): AppContainer? {
    var container by remember { mutableStateOf<AppContainer?>(null) }
    val context = LocalContext.current
    LaunchedEffect(context) {
        container = AppContainer.get(context.applicationContext)
    }
    return container
}

/**
 * 系统栏样式按主题二选一：全透明底，前景图标深色（浅色主题）/浅色（深色主题）。
 * 两处调用（onCreate 兜首帧 + SideEffect 随主题维护）同源，规格不漂移。
 */
private fun systemBarStyle(dark: Boolean): SystemBarStyle =
    if (dark) {
        SystemBarStyle.dark(Color.TRANSPARENT)
    } else {
        SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
    }

/**
 * 系统栏加载微宿主：[TabPagerState.selectedTab] 的读取收进独立 restart scope——
 * 切 tab 只失效这里，承载页面世界的屏幕级内容 lambda 不再每次切换都重跑组合入口。
 * 保留 SideEffect（而非一次性 LaunchedEffect）：每次重组都重写系统栏，日程页等
 * 内层覆写不会被打回；选中页 / 课表深浅覆盖 / 设置页与 AI 浮层在场态 / 全局深浅
 * 任一变化时宿主重组并重新断言，覆盖范围与原根部逻辑一致。
 */
@Composable
private fun SystemBarsEffect(
    activity: ComponentActivity,
    pagerState: TabPagerState,
    scheduleOverrideDark: Boolean?,
    settingsOpen: Boolean,
    aiChatMounted: Boolean,
    globalDark: Boolean,
) {
    // 只在本小作用域内读 selectedTab：写在调用点会让屏幕级 lambda 整体失效
    val dark = if (
        pagerState.selectedTab == AppTab.Timetable &&
        scheduleOverrideDark != null &&
        !settingsOpen && !aiChatMounted
    ) {
        scheduleOverrideDark
    } else {
        globalDark
    }
    SideEffect {
        activity.enableEdgeToEdge(
            statusBarStyle = systemBarStyle(dark),
            navigationBarStyle = systemBarStyle(dark),
        )
    }
}

/**
 * 底部导航栏的壁纸联动配色：两个联动页各自把「壁纸深浅」贡献给导航栏明暗——
 * - 课表页：启用背景图颜色模式时（[scheduleDark] 非空），按 tab 在场系数渐变；
 * - 日程页：台历图明暗（[DayNavBarImageState.imageDark]）乘以图片全屏覆盖率
 *   （[DayNavBarImageState.imageCoverage]，拖拽退出 01 时逐帧跟手衰减）。
 *
 * 目标明暗取「全局主题 + 各页贡献的差量」，两个 tab 切换时前一页贡献递减、后一页
 * 递增（同一时长互补），颜色全程连续；逐帧只重组导航栏子树，页面世界不参与。
 * 仅消费导航栏实际用到的四个色槽（胶囊底 surface、选中指示器 primaryContainer、
 * 图标文字色 primary / onSurface）。
 */
@Composable
private fun WallpaperNavBarColors(
    activeTab: AppTab,
    scheduleDark: Boolean?,
    dayImage: DayNavBarImageState,
    globalDark: Boolean,
    accent: AccentSpec,
    content: @Composable () -> Unit,
) {
    val timetablePresence by animateFloatAsState(
        targetValue = if (activeTab == AppTab.Timetable) 1f else 0f,
        animationSpec = tween(Motion.TabMillis, easing = Motion.Overlay),
        label = "navBarTimetableTint",
    )
    val agendaPresence by animateFloatAsState(
        targetValue = if (activeTab == AppTab.Agenda) 1f else 0f,
        animationSpec = tween(Motion.TabMillis, easing = Motion.Overlay),
        label = "navBarAgendaTint",
    )
    // 目标明暗：0 = 浅色方案、1 = 深色方案
    val globalTone = if (globalDark) 1f else 0f
    var tone = globalTone
    if (scheduleDark != null) {
        val scheduleTone = if (scheduleDark) 1f else 0f
        tone += timetablePresence * (scheduleTone - globalTone)
    }
    val dayTone = dayImage.imageDark
    if (dayTone != null) {
        val imageTone = if (dayTone) 1f else 0f
        tone += agendaPresence * dayImage.imageCoverage * (imageTone - globalTone)
    }
    tone = tone.coerceIn(0f, 1f)
    val lightScheme = remember(accent) { buildFreshColorScheme(darkTheme = false, accent = accent) }
    val darkScheme = remember(accent) { buildFreshColorScheme(darkTheme = true, accent = accent) }
    val scheme = remember(lightScheme, darkScheme, tone) {
        when {
            tone <= 0f -> lightScheme
            tone >= 1f -> darkScheme
            else -> lightScheme.copy(
                primary = lerp(lightScheme.primary, darkScheme.primary, tone),
                primaryContainer = lerp(
                    lightScheme.primaryContainer,
                    darkScheme.primaryContainer,
                    tone,
                ),
                surface = lerp(lightScheme.surface, darkScheme.surface, tone),
                onSurface = lerp(lightScheme.onSurface, darkScheme.onSurface, tone),
            )
        }
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
