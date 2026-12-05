package com.fangyi.classpp.ui.schedule

import android.content.Context
import android.os.Build
import android.view.WindowManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import com.fangyi.classpp.ui.day.DayInitialData
import java.util.concurrent.Callable
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit

/**
 * 课表背景冷启动预载（对齐 NexioSchedule 的首帧思路：应用启动阶段后台线程预解，
 * 首帧组合只取结果，不再「空白 → 突现」）：
 *
 * - 纹理档（模糊 > 0，API 31+）：[ScheduleBlurCache.preload] 从磁盘缓存直接解码 640 长边
 *   的两张小图，跳过「解码原图 → 降采样 → CPU 模糊」整条链路；
 * - 原图档（模糊 = 0 / API 31 以下）：在启动线程把原图按屏幕像素做 cover 裁剪解码，
 *   首帧直接贴图（Nexio 同款的屏幕级预解码），不再等 Coil 异步解码；
 * - 跟随台历图模式另需当日图名：由调用方（MainActivity）在冷启动时同步预读图库快照
 *   后传入，保证预载图源与首帧渲染（rememberScheduleFollowDayImage）解析结果一致。
 *
 * 预载与 Activity 其余初始化并行，组合期由 [rememberScheduleBlurredBitmaps] 调
 * [await] 取结果：通常首帧前已完成，未完成时最多等 [AwaitTimeoutMillis]，宁可多等
 * 几毫秒也不闪一帧空白。结果同时写入 [ScheduleBlurCache] 的内存槽，旋转等重建直接复用。
 */
internal object ScheduleBackgroundPreload {
    /** 首帧组合等待上限：预载通常已就绪，这里只是「绝不闪空白」的兜底 */
    private const val AwaitTimeoutMillis = 100L

    private val executor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "classpp-schedule-background-preload").apply { isDaemon = true }
    }

    @Volatile
    private var future: Future<*>? = null

    /** 最近一次预载结论：同图源同屏幕尺寸的重建（如旋转）直接复用，不再解码 */
    @Volatile
    private var lastResult: Result? = null

    class Result(
        val sourceId: String,
        val screenSize: IntSize,
        /** 量化模糊度（1% 档）：换模糊度后旧结论不能顶替新预载 */
        val blurPercent: Int,
        /** 纹理档：模糊 > 0 时含背景档；模糊 = 0 时仅卡片磨砂档（缓存缺失时为 null） */
        val bitmaps: ScheduleBlurredBitmaps?,
        /** 原图档（模糊 = 0 / API 31 以下）：屏幕像素 cover 裁剪，首帧直接贴图 */
        val sharp: ImageBitmap?,
    ) {
        fun matches(sourceId: String, screenSize: IntSize, blurPercent: Int): Boolean =
            this.sourceId == sourceId &&
                this.screenSize == screenSize &&
                this.blurPercent == blurPercent
    }

    /**
     * 启动预载（主线程调用，只做图源/尺寸解析，解码都在预载线程）。无背景或图源缺失
     * 直接不启动，[await] 返回 null，调用方维持原异步链路。
     */
    fun start(
        activity: Context,
        settings: ScheduleBackgroundSettings,
        dayInitial: DayInitialData?,
        todayEpochDay: Long,
    ) {
        if (settings.mode == ScheduleBackgroundMode.None) return
        val appContext = activity.applicationContext
        val screen = windowPixelSize(activity)
        // 与 rememberScheduleBlurredBitmaps 的烘焙门控一致：低版本恒定按原图直出处理
        val effectiveBlur =
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) settings.blur else 0f
        val followDayImage = if (settings.mode == ScheduleBackgroundMode.FollowDay) {
            dayInitial?.let {
                resolveFollowDayImage(
                    images = it.images,
                    selected = it.selectedImage,
                    randomEnabled = it.randomEnabled,
                    randomPick = it.randomPick,
                    epochDay = todayEpochDay,
                )
            }
        } else {
            null
        }
        val source = scheduleBackgroundSource(
            context = appContext,
            mode = settings.mode,
            customImage = settings.image,
            followDayImage = followDayImage,
        ) ?: return
        val sourceId = source.cacheId()
        val percent = blurPercentOf(effectiveBlur)
        if (lastResult?.matches(sourceId, screen, percent) == true) {
            // 旋转等重建：同图源同屏幕同模糊度的结论可直接复用（sharp 为首要复用对象）
            future = null
            return
        }
        future = executor.submit(Callable {
            val bitmaps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                ScheduleBlurCache.preload(appContext, sourceId, effectiveBlur)
            } else {
                null
            }
            val sharp = if (effectiveBlur <= 0f) {
                decodeCoverBitmap(
                    resources = appContext.resources,
                    source = source,
                    targetWidth = screen.width,
                    targetHeight = screen.height,
                )?.asImageBitmap()
            } else {
                null
            }
            Result(sourceId, screen, percent, bitmaps, sharp).also { lastResult = it }
        })
    }

    /** 取预载结果（组合期调用）：未启动/超时/失败返回 null，调用方走原有异步链路 */
    fun await(timeoutMillis: Long = AwaitTimeoutMillis): Result? {
        future?.let { running ->
            runCatching { running.get(timeoutMillis, TimeUnit.MILLISECONDS) }
        }
        return lastResult
    }

    /** 窗口像素尺寸（cover 裁剪与纹理键的参照系）：优先当前窗口 metrics，低版本退回屏幕 */
    private fun windowPixelSize(context: Context): IntSize {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bounds = context.getSystemService(WindowManager::class.java)
                .currentWindowMetrics.bounds
            if (bounds.width() > 0 && bounds.height() > 0) {
                return IntSize(bounds.width(), bounds.height())
            }
        }
        val metrics = context.resources.displayMetrics
        return IntSize(metrics.widthPixels, metrics.heightPixels)
    }
}
