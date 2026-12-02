package com.fangyi.classpp.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceId
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.PreviewSizeMode
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.appwidget.updateAll
import androidx.glance.currentState
import com.fangyi.classpp.R
import java.util.concurrent.atomic.AtomicReference
import com.fangyi.classpp.data.model.CourseColor
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 首页「今日课程」组件（4×2）。
 *
 * 渲染数据走 Glance 状态（[WidgetSnapshotKey]）：`provideGlance` 只在会话启动时跑一次，
 * 之后的 `updateAll` 只会让会话重读状态并重组。所以「读课表 + 解析当前节 + 取主题色」
 * 统一在 [refreshTodayCoursesWidget] 里完成并写入状态，组合只读状态渲染。
 */
class TodayCoursesWidget : GlanceAppWidget() {

    // Exact：按 launcher 实际给的尺寸渲染，行数由 LocalSize 自适应
    override val sizeMode: SizeMode = SizeMode.Exact

    // 组件选择器预览按 4×2 设计基准 320×157dp 渲染（真机 2 格实测高度）；
    // 默认 Single 会取 minWidth/minHeight（250×110dp），预览版式失真
    override val previewSizeMode: PreviewSizeMode =
        SizeMode.Responsive(setOf(DpSize(320.dp, 157.dp)))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val initialState = withContext(Dispatchers.IO) { loadTodayCoursesWidgetState(context) }
        val initialEncoded = encodeWidgetState(initialState)
        // 会话启动时先把现场快照落到状态里：旧会话残留的状态可能来自昨天
        runCatching {
            updateAppWidgetState(context, id) { prefs ->
                prefs[WidgetSnapshotKey] = initialEncoded
            }
        }
        provideContent {
            val encoded = currentState(WidgetSnapshotKey) ?: initialEncoded
            val state = remember(encoded) { decodeWidgetState(encoded) ?: initialState }
            TodayCoursesWidgetContent(state)
        }
    }

    /**
     * 组件选择器预览：用示意数据渲染（不读用户课表，避免在 picker 里泄露真实课程名）。
     * 版式与设计稿一致——当前节在第一位，已上完的课不显示。
     */
    override suspend fun providePreview(context: Context, widgetCategory: Int) {
        val state = previewState(context)
        provideContent { TodayCoursesWidgetContent(state) }
    }

    private fun previewState(context: Context): TodayCoursesWidgetState {
        val scheduleStyle = WidgetStylePreferences.load(context).resolveScheduleStyle(context)
        val colors = resolveWidgetColors(context, scheduleStyle)
        val layout = WidgetLayoutPreferences.load(context)
        val rows = listOf(
            previewRow(
                context = context,
                colors = colors,
                nameRes = R.string.widget_preview_course_1,
                locationRes = R.string.widget_preview_location_1,
                color = CourseColor.Blue,
                startMinute = 10 * 60 + 10,
                endMinute = 11 * 60 + 50,
                current = false,
            ),
            previewRow(
                context = context,
                colors = colors,
                nameRes = R.string.widget_preview_course_2,
                locationRes = R.string.widget_preview_location_2,
                color = CourseColor.Orange,
                startMinute = 14 * 60 + 30,
                endMinute = 16 * 60 + 10,
                current = true,
            ),
            previewRow(
                context = context,
                colors = colors,
                nameRes = R.string.widget_preview_course_3,
                locationRes = R.string.widget_preview_location_3,
                color = CourseColor.Green,
                startMinute = 19 * 60 + 10,
                endMinute = 20 * 60 + 50,
                current = false,
            ),
        )
        return TodayCoursesWidgetState(
            hasSchedule = true,
            weekNumber = 12,
            weekday = 4,
            nowMinute = 14 * 60 + 40,
            palette = colors.toPalette(),
            insetTopDp = layout.insetTopDp,
            insetBottomDp = layout.insetBottomDp,
            entries = rows,
        )
    }

    /** 预览示意行：与真实快照同口径解析四种课程色（竖条 / 行卡底 / 课程名 / 时间·地点）。 */
    private fun previewRow(
        context: Context,
        colors: WidgetColors,
        @StringRes nameRes: Int,
        @StringRes locationRes: Int,
        color: CourseColor,
        startMinute: Int,
        endMinute: Int,
        current: Boolean,
    ): WidgetCourseRow = WidgetCourseRow(
        courseId = "preview-$nameRes",
        name = context.getString(nameRes),
        location = context.getString(locationRes),
        barColor = colors.courseBar(color).toArgb(),
        cardColor = colors.courseCard(color).toArgb(),
        titleColor = colors.courseTitle(color).toArgb(),
        metaColor = colors.courseMeta(color).toArgb(),
        startMinute = startMinute,
        endMinute = endMinute,
        current = current,
    )
}

class TodayCoursesWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodayCoursesWidget()

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        // launcher 主动更新（添加 / 周期到点 / 尺寸变化）：重写快照并续排边界闹钟。
        // 只调超类不够——已存在的会话不会重跑 provideGlance，会继续渲染旧快照
        refreshTodayCoursesWidgetInBackground(context)
    }

    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        refreshTodayCoursesWidgetInBackground(context)
    }

    override fun onDisabled(context: Context) {
        super.onDisabled(context)
        // 最后一个实例被移除：停掉边界闹钟，不留常驻唤醒
        WidgetRefresh.cancel(context)
    }
}

/**
 * 上一次成功写入所有实例的编码快照（进程内）。
 *
 * 边界闹钟每分钟触发一次，上课期间「XX 分钟后」每分钟都在变、必须重绘；但系统事件
 * （BOOT_COMPLETED / TIME_SET 等）与 App 内不影响今日可见内容的变更触发时，算出来的
 * 快照往往与上一版逐字节相同——此时跳过逐实例状态写入与 updateAll 的整机重绘。
 * 只在成功写入后更新，失败（含实例已移除）下次照常重试；进程重启后为空，首次必刷。
 */
private val lastRefreshedSnapshot = AtomicReference<String?>(null)

/**
 * 把现场快照写入所有组件实例的 Glance 状态并触发重绘（无实例时为空操作）。
 * App 内数据 / 主题变化、边界闹钟、系统事件都走这一条路径。
 * 读取现场走 [loadTodayCoursesWidgetState]：容器已装配时直接用仓库内存态投影
 * （`AppContainer.peek()`），不重读整库。
 */
internal suspend fun refreshTodayCoursesWidget(context: Context) {
    val appContext = context.applicationContext
    val ids = GlanceAppWidgetManager(appContext).getGlanceIds(TodayCoursesWidget::class.java)
    if (ids.isEmpty()) return
    val encoded = withContext(Dispatchers.IO) {
        encodeWidgetState(loadTodayCoursesWidgetState(appContext))
    }
    // 内容与上一版完全一致：状态写入 + updateAll 整机重绘都省掉
    if (lastRefreshedSnapshot.get() == encoded) return
    runCatching {
        ids.forEach { id ->
            updateAppWidgetState(appContext, id) { prefs ->
                prefs[WidgetSnapshotKey] = encoded
            }
        }
        TodayCoursesWidget().updateAll(appContext)
    }.onSuccess {
        lastRefreshedSnapshot.set(encoded)
    }
}

/** 系统回调（onUpdate / onEnabled）不能挂起：后台刷新 + 续排，失败静默。 */
internal fun refreshTodayCoursesWidgetInBackground(context: Context) {
    val appContext = context.applicationContext
    val handler = CoroutineExceptionHandler { _, _ -> }
    CoroutineScope(SupervisorJob() + Dispatchers.Default + handler).launch {
        refreshTodayCoursesWidget(appContext)
        WidgetRefresh.scheduleNext(appContext)
    }
}

/**
 * 把 [TodayCoursesWidget.providePreview] 渲染的生成式预览推给系统组件选择器（Android 15+）。
 *
 * **为什么必须显式推**：`providePreview` 只是内容提供者，系统不会主动回调；Android 15 起由
 * app 自己调 `setWidgetPreviews` 发布（[PreviewSizeMode] 决定渲染尺寸）。Android 14 及以下
 * 用 `appwidget-provider` 的静态 `previewImage` 缩略图，本函数无副作用。
 *
 * 系统对该 API 有频率限制（约每小时两次），超限返回 `SET_WIDGET_PREVIEWS_RESULT_RATE_LIMITED`；
 * 预览内容只是示意数据，不追求实时，所以调用方在冷启动时调一次即可，失败（含限流）静默。
 */
internal suspend fun publishTodayCoursesWidgetPreview(context: Context) {
    runCatching {
        GlanceAppWidgetManager(context.applicationContext)
            .setWidgetPreviews(TodayCoursesWidgetReceiver::class)
    }
}
