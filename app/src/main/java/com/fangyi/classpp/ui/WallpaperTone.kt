package com.fangyi.classpp.ui

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.annotation.DrawableRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.fangyi.classpp.R
import com.fangyi.classpp.ui.day.DayImageStore
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 壁纸明暗判定（课表页背景图 / 日程页台历图共用）：解码缩略图统计「很白很亮」像素
 * 占比——感知亮度（Rec.601 加权）≥ [BrightLuma] 的像素不足 [BrightShareForLight]
 * 时判为暗色壁纸。浅色只留给大片泛白的照片：偏亮但泛白不足的中灰照片一律按深色
 * 适配，保证照片上的课表与导航栏可读。返回 null = 图片不可读/解码失败。
 * 涉及位图解码，必须在 IO 线程调用。
 *
 * 判定结果进程内缓存：根层（导航栏配色）、课表页（颜色模式覆盖）、日程页（导航栏
 * 联动）会各判一次同一张图，冷启动与跨天随机轮播换图时只应解码一次。文件键含
 * 「路径 + 大小 + 修改时间」，同名换内容会自然失效；打包资源按资源 id 缓存。
 */
internal object WallpaperTone {
    /** 缩略图采样目标边长：明暗统计不需要细节，48px 足够且采样极快 */
    private const val SampleTargetPx = 48

    /** 「很白很亮」的像素亮度下限（0–1，Rec.601 感知亮度） */
    internal const val BrightLuma = 0.85f

    /** 判浅色所需的亮像素占比：过半泛白才判浅色，否则判暗 */
    internal const val BrightShareForLight = 0.5f

    /** 判定缓存条目上限：只存布尔结论，LRU 淘汰足够 */
    private const val CacheMaxEntries = 8

    private val toneCache = object : LinkedHashMap<String, Boolean?>(CacheMaxEntries, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Boolean?>?,
        ): Boolean = size > CacheMaxEntries
    }

    fun darkOf(file: File): Boolean? =
        cached("${file.absolutePath}|${file.length()}|${file.lastModified()}") {
            decodeSampled { options -> BitmapFactory.decodeFile(file.path, options) }
        }

    fun darkOf(context: Context, @DrawableRes resId: Int): Boolean? =
        cached("res:$resId") {
            decodeSampled { options -> BitmapFactory.decodeResource(context.resources, resId, options) }
        }

    /** 先查缓存再解码；解码不持锁（首个并发请求可能重复解码一次，结果一致） */
    private fun cached(key: String, compute: () -> Boolean?): Boolean? {
        synchronized(toneCache) {
            if (toneCache.containsKey(key)) return toneCache[key]
        }
        val value = compute()
        synchronized(toneCache) { toneCache[key] = value }
        return value
    }

    /** 亮像素占比 → 明暗（纯计算，单测直接覆盖）：不足 [BrightShareForLight] 记为暗色壁纸 */
    internal fun isDark(brightShare: Float): Boolean = brightShare < BrightShareForLight

    /** 先读尺寸算 2 的幂采样率（JPEG 可 DCT 缩放，解码开销极低），再统计亮像素占比 */
    private fun decodeSampled(decode: (BitmapFactory.Options) -> Bitmap?): Boolean? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        decode(bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= SampleTargetPx) {
            sample *= 2
        }
        val bitmap = decode(BitmapFactory.Options().apply { inSampleSize = sample }) ?: return null
        return try {
            isDark(bitmap)
        } finally {
            bitmap.recycle()
        }
    }

    private fun isDark(bitmap: Bitmap): Boolean {
        val width = bitmap.width
        val height = bitmap.height
        if (width <= 0 || height <= 0) return false
        val pixels = IntArray(width * height)
        bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
        var bright = 0
        for (pixel in pixels) {
            val r = (pixel shr 16 and 0xFF) / 255f
            val g = (pixel shr 8 and 0xFF) / 255f
            val b = (pixel and 0xFF) / 255f
            if (0.299f * r + 0.587f * g + 0.114f * b >= BrightLuma) bright++
        }
        return isDark(bright.toFloat() / pixels.size)
    }
}

/**
 * 日程页台历图（图库文件名；null = 默认台历图）的明暗判定：换图/随机轮播跨天重抽时
 * 按新图重判，重判期间保留上一张图的结论，避免壁纸联动色瞬间闪回。图片缺失/解码失败
 * 回退默认台历图——与日程页背景渲染的兜底同口径。
 */
@Composable
internal fun rememberDayImageDark(imageName: String?): Boolean? {
    val context = LocalContext.current
    val dark = remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(imageName) {
        dark.value = withContext(Dispatchers.IO) {
            val fileDark = imageName
                ?.takeIf { it.isNotEmpty() }
                ?.let { DayImageStore.imageFile(context, it) }
                ?.takeIf { it.isFile }
                ?.let { WallpaperTone.darkOf(it) }
            fileDark ?: WallpaperTone.darkOf(context, R.drawable.bg_day_default)
        }
    }
    return dark.value
}
