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
import com.fangyi.classpp.data.preferences.UiPrefs
import com.fangyi.classpp.ui.day.DayImageStore
import java.io.File
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

/**
 * 壁纸明暗判定（课表页背景图 / 日程页台历图共用）：解码缩略图统计「很白很亮」像素
 * 占比——感知亮度（Rec.601 加权）≥ [BrightLuma] 的像素不足 [BrightShareForLight]
 * 时判为暗色壁纸。浅色只留给大片泛白的照片：偏亮但泛白不足的中灰照片一律按深色
 * 适配，保证照片上的课表与导航栏可读。返回 null = 图片不可读/解码失败。
 * 涉及位图解码，必须在 IO 线程调用。
 *
 * 两级缓存：内存 LRU（同进程内根层/课表页/日程页各判一次同一张图只解码一次）+
 * [UiPrefs] 持久结论（[cachedDarkOf] 同步读，冷启动首帧即可按上次结论覆盖主题，
 * 不再「首帧不覆盖 → 判定完成后整页换色」异步翻转，S2）。文件键含「路径 + 大小 +
 * 修改时间」，同名换内容自然失效；打包资源按资源 id 缓存。图片导入时预热（见
 * DayImageStore / ScheduleBackgroundStore 的 importImage），跨天换图后台重判。
 */
internal object WallpaperTone {
    /** 缩略图采样目标边长：明暗统计不需要细节，48px 足够且采样极快 */
    private const val SampleTargetPx = 48

    /** 「很白很亮」的像素亮度下限（0–1，Rec.601 感知亮度） */
    internal const val BrightLuma = 0.85f

    /** 判浅色所需的亮像素占比：过半泛白才判浅色，否则判暗 */
    internal const val BrightShareForLight = 0.5f

    /** 内存判定缓存条目上限：只存布尔结论，LRU 淘汰足够 */
    private const val CacheMaxEntries = 8

    /** 持久结论在 [UiPrefs] 中的键 */
    private const val PersistPrefsKey = "wallpaper_tone_cache"

    /** 持久结论条目上限：与内存缓存同档，超出按插入顺序淘汰最旧 */
    private const val PersistMaxEntries = 8

    private val toneCache = object : LinkedHashMap<String, Boolean?>(CacheMaxEntries, 0.75f, true) {
        override fun removeEldestEntry(
            eldest: MutableMap.MutableEntry<String, Boolean?>?,
        ): Boolean = size > CacheMaxEntries
    }

    private val persistLock = Any()

    fun darkOf(context: Context, file: File): Boolean? {
        val key = fileKey(file)
        return memoized(key) {
            decodeSampled { options -> BitmapFactory.decodeFile(file.path, options) }
        }?.also { persist(context, key, it) }
    }

    fun darkOf(context: Context, @DrawableRes resId: Int): Boolean? {
        val key = resourceKey(resId)
        return memoized(key) {
            decodeSampled { options -> BitmapFactory.decodeResource(context.resources, resId, options) }
        }?.also { persist(context, key, it) }
    }

    /** 同步读持久结论（组合期可用，不做解码）：未缓存返回 null */
    fun cachedDarkOf(context: Context, file: File): Boolean? =
        readPersisted(context)[fileKey(file)]

    fun cachedDarkOf(context: Context, @DrawableRes resId: Int): Boolean? =
        readPersisted(context)[resourceKey(resId)]

    private fun fileKey(file: File): String =
        "${file.absolutePath}|${file.length()}|${file.lastModified()}"

    private fun resourceKey(@DrawableRes resId: Int): String = "res:$resId"

    /** 先查内存缓存再解码；解码不持锁（首个并发请求可能重复解码一次，结果一致） */
    private fun memoized(key: String, compute: () -> Boolean?): Boolean? {
        synchronized(toneCache) {
            if (toneCache.containsKey(key)) return toneCache[key]
        }
        val value = compute()
        synchronized(toneCache) { toneCache[key] = value }
        return value
    }

    /** 持久结论存 [UiPrefs]：JSON 有序数组 [key, dark] 对，插入序即淘汰序 */
    private fun readPersisted(context: Context): Map<String, Boolean> {
        val raw = UiPrefs.file(context).getString(PersistPrefsKey, null) ?: return emptyMap()
        return try {
            val array = JSONArray(raw)
            buildMap {
                for (i in 0 until array.length()) {
                    val entry = array.optJSONArray(i) ?: continue
                    val key = entry.optString(0)
                    if (key.isEmpty()) continue
                    put(key, entry.optBoolean(1))
                }
            }
        } catch (_: JSONException) {
            emptyMap()
        }
    }

    private fun persist(context: Context, key: String, dark: Boolean) {
        synchronized(persistLock) {
            val tones = readPersisted(context).toMutableMap()
            tones.remove(key)
            tones[key] = dark
            while (tones.size > PersistMaxEntries) {
                tones.remove(tones.keys.first())
            }
            val array = JSONArray()
            tones.forEach { (k, v) -> array.put(JSONArray().put(k).put(v)) }
            UiPrefs.file(context).edit().putString(PersistPrefsKey, array.toString()).apply()
        }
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
 * 回退默认台历图——与日程页背景渲染的兜底同口径。首帧同步读持久结论（导入时预热）；
 * 无缓存时后台判定，冷启动因此不再「先按全局主题画一帧再翻转」（S2）。
 */
@Composable
internal fun rememberDayImageDark(imageName: String?): Boolean? {
    val context = LocalContext.current
    val dark = remember { mutableStateOf(cachedDayImageDark(context, imageName)) }
    LaunchedEffect(imageName) {
        val file = imageName
            ?.takeIf { it.isNotEmpty() }
            ?.let { DayImageStore.imageFile(context, it) }
            ?.takeIf { it.isFile }
        val cached = if (file != null) {
            WallpaperTone.cachedDarkOf(context, file)
        } else {
            WallpaperTone.cachedDarkOf(context, R.drawable.bg_day_default)
        }
        if (cached != null) {
            dark.value = cached
            return@LaunchedEffect
        }
        dark.value = withContext(Dispatchers.IO) {
            val fileDark = file?.let { WallpaperTone.darkOf(context, it) }
            fileDark ?: WallpaperTone.darkOf(context, R.drawable.bg_day_default)
        }
    }
    return dark.value
}

/** 当前图（含默认台历图兜底）的持久结论；文件存在但从未判定过时返回 null（不回退默认图结论） */
private fun cachedDayImageDark(context: Context, imageName: String?): Boolean? {
    val file = imageName
        ?.takeIf { it.isNotEmpty() }
        ?.let { DayImageStore.imageFile(context, it) }
        ?.takeIf { it.isFile }
    return if (file != null) {
        WallpaperTone.cachedDarkOf(context, file)
    } else {
        WallpaperTone.cachedDarkOf(context, R.drawable.bg_day_default)
    }
}
