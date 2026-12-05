package com.fangyi.classpp.ui.schedule

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.IntSize
import java.io.File
import java.security.MessageDigest
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * 缓存格式/烘焙算法版本：改动 [buildBlurredBitmaps] 的产物含义（纹理尺寸上限、模糊遍数、
 * 裁剪口径、编码格式）或替换打包的默认台历图时递增，旧缓存随之失效。
 *
 * 版本 2：纹理旁多写一份元数据（[MetaFileName]），冷启动预载（[ScheduleBlurCache.preload]）
 * 据此在进程启动阶段直接还原纹理；版本 1 的缓存没有元数据、无法预载，随版本号整体作废
 * （升级后首次冷启动重烘一次，之后恢复秒出）。
 */
internal const val BlurCacheVersion = 2

/** 单槽缓存的元数据文件名：记录当前纹理档的键组成，供冷启动预载校验与还原 */
private const val MetaFileName = "cache.meta"

/**
 * 预模糊纹理的一次缓存读写请求：完整缓存键 + 参与键计算的各组成项。键只由这些项拼成，
 * 随纹理一起落盘为元数据——冷启动预载按「版本 + 图源 + 模糊度」校验后直接解码贴图，
 * 不再走「解码原图 → 降采样 → CPU 模糊」整条链路。
 */
internal class BlurCacheEntry(
    val key: String,
    val version: Int,
    val sourceId: String,
    val blurPercent: Int,
    val screenSize: IntSize,
    val densityPercent: Int,
)

/** 模糊度 → 百分比整数（按 1% 量化：滑条步进本就是 1%，浮点噪声不会让缓存失效） */
internal fun blurPercentOf(blurFraction: Float): Int =
    (blurFraction.coerceIn(0f, 1f) * 100f).roundToInt()

/** 密度 → 百分比整数（同 1% 量化口径） */
internal fun blurDensityPercentOf(density: Float): Int = (density * 100f).roundToInt()

/** 由键组成项构造缓存请求：键与各组成项只在 `blurCacheEntry` 里对一次，落盘与预载共用同一口径 */
internal fun blurCacheEntry(
    sourceId: String,
    blurFraction: Float,
    screenSize: IntSize,
    density: Float,
    version: Int = BlurCacheVersion,
): BlurCacheEntry = BlurCacheEntry(
    key = blurCacheKey(sourceId, blurFraction, screenSize.width, screenSize.height, density, version),
    version = version,
    sourceId = sourceId,
    blurPercent = blurPercentOf(blurFraction),
    screenSize = screenSize,
    densityPercent = blurDensityPercentOf(density),
)

/**
 * 元数据文本：首行版本，其后为量化模糊度、烘焙屏幕像素、量化密度，最后两行是图源标识
 * 与完整缓存键。图源标识含路径分隔符与 `|`（文件键形如 `f|/path|size|mtime`），固定放在
 * 倒数第二行、键放最后一行，避免分隔符解析歧义。
 */
internal fun blurCacheMetaText(entry: BlurCacheEntry): String = buildString {
    append(entry.version)
    append('\n')
    append(entry.blurPercent)
    append('\n')
    append(entry.screenSize.width)
    append('\n')
    append(entry.screenSize.height)
    append('\n')
    append(entry.densityPercent)
    append('\n')
    append(entry.sourceId)
    append('\n')
    append(entry.key)
}

/** 解析后的缓存元数据（字段语义见 [blurCacheMetaText]） */
internal data class BlurCacheMeta(
    val version: Int,
    val blurPercent: Int,
    val screenSize: IntSize,
    val densityPercent: Int,
    val sourceId: String,
    val key: String,
)

/** 解析元数据；行数不足/数字字段非法返回 null（当作未命中，调用方回退烘焙） */
internal fun parseBlurCacheMeta(text: String): BlurCacheMeta? {
    val lines = text.split('\n')
    if (lines.size < 7) return null
    val version = lines[0].toIntOrNull() ?: return null
    val blurPercent = lines[1].toIntOrNull() ?: return null
    val width = lines[2].toIntOrNull() ?: return null
    val height = lines[3].toIntOrNull() ?: return null
    val densityPercent = lines[4].toIntOrNull() ?: return null
    if (width <= 0 || height <= 0) return null
    if (blurPercent !in 0..100) return null
    return BlurCacheMeta(
        version = version,
        blurPercent = blurPercent,
        screenSize = IntSize(width, height),
        densityPercent = densityPercent,
        sourceId = lines[5],
        key = lines[6],
    )
}

/**
 * 预模糊纹理的磁盘缓存：把 [ScheduleBlurredBitmaps] 的两张纹理（背景档 / 卡片档）按
 * 「图源 + 模糊度 + 屏幕像素 + 密度 + 算法版本」烘焙一次后落盘，冷启动直接读回小图，
 * 不再重复「解码原图 → 降采样 → CPU 模糊」整条链路（调用方见
 * [rememberScheduleBlurredBitmaps] 与 [ScheduleBackgroundPreload]）。
 *
 * 缓存键（[blurCacheKey]）只由字符串与数值拼成，不含时间戳：图源标识对文件取「绝对路径 +
 * 大小 + 修改时间」（同名换内容自然失效，与 WallpaperTone 的 fileKey 同口径），对打包资源
 * 取资源 id。模糊度与密度按 1% 量化——滑条步进本就是 1%，量化后不会因浮点噪声反复失效。
 *
 * 产物落在 `cacheDir/schedule_background_blur/`：属派生数据，随系统或「清除缓存」失效都
 * 可接受（StorageUsage 的缓存口径天然包含它），不进备份包。单槽策略——只保留当前键的
 * 两张纹理 + 元数据，换图 / 改模糊度后旧文件在下次写入时清掉；随机轮播跨天换图各烘焙
 * 一次，与改造前同频。
 *
 * 内存另存一份单槽结论（[memoryKey] 及按图源记录的 [memorySourceId] / [memoryPercent]）：
 * 同进程内旋转、返回课表页与冷启动预载（[preload]）都不再二次解码。读回的实例带
 * [ScheduleBlurredBitmaps.cached] 标记，背景层据此跳过「清晰原图 → 模糊」的 450ms 淡入——
 * 那条动画只为掩盖首次烘焙的跳变而存在。
 *
 * 读写都在 IO 线程：读是小图解码（640 长边），写是 WebP 编码，均由调用方
 * `withContext(Dispatchers.IO)` 或本对象的单线程写队列承担，不落在组合/绘制帧上。
 */
internal object ScheduleBlurCache {
    private const val DirName = "schedule_background_blur"
    private const val BackgroundSuffix = "bg"
    private const val CardSuffix = "card"

    /** WebP 编码质量：纹理最终被拉伸并压在课程卡/网格之下，90 在体积与观感上都够 */
    private const val WebpQuality = 90

    private val lock = Any()

    /** 内存单槽：键一致即直接复用，避免重建时重复解码 */
    private var memoryKey: String? = null

    /** 内存结论的图源与量化模糊度：冷启动预载按这两个字段命中（键里的屏幕像素不参与） */
    private var memorySourceId: String? = null
    private var memoryPercent: Int? = null
    private var memoryValue: ScheduleBlurredBitmaps? = null

    /** 写队列：串行化落盘，并记住最新请求的键，过期的烘焙结果直接丢弃 */
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    @Volatile
    private var latestKey: String? = null

    /**
     * 读缓存（组合期探测）：内存命中直接返回，否则解码两张小图。未命中、文件缺失、
     * 解码失败都返回 null（调用方回退烘焙）。模糊度为 0 时背景档本就不产出，
     * 不能让一次半途写入被当成「合法的无背景纹理」。
     */
    fun load(context: Context, entry: BlurCacheEntry): ScheduleBlurredBitmaps? {
        synchronized(lock) {
            if (memoryKey == entry.key) {
                val memory = memoryValue
                // 内存结论也要匹配「本次是否该有背景档」：模糊度极小、半径取整为 0 时烘焙
                // 只产出卡片档，不能被当成合法的背景纹理返回（否则会一直显示清晰原图）
                if (memory != null && (entry.blurPercent == 0 || memory.background != null)) {
                    return memory
                }
            }
        }
        val dir = dir(context)
        val cardFile = File(dir, blurCacheFileName(entry.key, CardSuffix))
        if (!cardFile.isFile) return null
        val card = decode(cardFile) ?: return null
        val background = if (entry.blurPercent > 0) {
            val backgroundFile = File(dir, blurCacheFileName(entry.key, BackgroundSuffix))
            if (!backgroundFile.isFile) return null
            decode(backgroundFile) ?: return null
        } else {
            null
        }
        val value = ScheduleBlurredBitmaps(
            background = background,
            card = card,
            screenSize = entry.screenSize,
            cached = true,
        )
        storeMemory(entry, value)
        return value
    }

    /**
     * 冷启动预载（调用方保证不在主线程）：先按「图源 + 量化模糊度」命中内存槽，再读元数据
     * 校验并解码两张小图，供首帧组合直接贴图。屏幕像素不参与校验——元数据里的烘焙尺寸
     * 只在分辨率变化后的一次性重烘前充当首帧垫图，随后由组合期的精确键探测接管。
     */
    fun preload(context: Context, sourceId: String, blurFraction: Float): ScheduleBlurredBitmaps? {
        val percent = blurPercentOf(blurFraction)
        synchronized(lock) {
            val memory = memoryValue
            if (memory != null &&
                memorySourceId == sourceId &&
                memoryPercent == percent &&
                (percent == 0 || memory.background != null)
            ) {
                return memory
            }
        }
        val dir = dir(context)
        val meta = runCatching {
            parseBlurCacheMeta(File(dir, MetaFileName).readText())
        }.getOrNull() ?: return null
        if (meta.version != BlurCacheVersion ||
            meta.sourceId != sourceId ||
            meta.blurPercent != percent
        ) {
            return null
        }
        val card = decode(File(dir, blurCacheFileName(meta.key, CardSuffix))) ?: return null
        val background = if (percent > 0) {
            decode(File(dir, blurCacheFileName(meta.key, BackgroundSuffix))) ?: return null
        } else {
            null
        }
        val value = ScheduleBlurredBitmaps(
            background = background,
            card = card,
            screenSize = meta.screenSize,
            cached = true,
        )
        synchronized(lock) {
            memoryKey = meta.key
            memorySourceId = sourceId
            memoryPercent = percent
            memoryValue = value
        }
        return value
    }

    /**
     * 请求落盘（不阻塞调用方）：编码与清理在本对象的写协程里串行执行。已被更新烘焙取代的
     * 请求直接丢弃，避免旧键的文件把新键的缓存清掉（单槽清理按「当前写入键」保留）。
     */
    fun requestSave(context: Context, entry: BlurCacheEntry, bitmaps: ScheduleBlurredBitmaps) {
        latestKey = entry.key
        val appContext = context.applicationContext
        writeScope.launch {
            writeMutex.withLock {
                if (latestKey != entry.key) return@withLock
                write(appContext, entry, bitmaps)
            }
        }
    }

    private fun write(context: Context, entry: BlurCacheEntry, bitmaps: ScheduleBlurredBitmaps) {
        val dir = dir(context)
        if (!dir.isDirectory && !dir.mkdirs()) return
        val backgroundName = blurCacheFileName(entry.key, BackgroundSuffix)
        val cardName = blurCacheFileName(entry.key, CardSuffix)
        val background = bitmaps.background
        if (background != null) {
            writeBitmap(File(dir, backgroundName), background)
        } else {
            File(dir, backgroundName).delete()
        }
        writeBitmap(File(dir, cardName), bitmaps.card)
        // 元数据最后写：它标记「该键的纹理已完整落盘」，先写会让冷启动预载读到半套文件
        writeMeta(File(dir, MetaFileName), entry)
        // 单槽：当前键以外的纹理（换图 / 改模糊度前的旧文件、写成一半的残留）一并清掉
        dir.listFiles()?.forEach { file ->
            if (file.name != backgroundName && file.name != cardName && file.name != MetaFileName) {
                file.delete()
            }
        }
        storeMemory(
            entry,
            ScheduleBlurredBitmaps(
                background = background,
                card = bitmaps.card,
                screenSize = bitmaps.screenSize,
                cached = true,
            ),
        )
    }

    private fun storeMemory(entry: BlurCacheEntry, value: ScheduleBlurredBitmaps) {
        synchronized(lock) {
            memoryKey = entry.key
            memorySourceId = entry.sourceId
            memoryPercent = entry.blurPercent
            memoryValue = value
        }
    }

    /**
     * 编码为 WebP 并原子替换（先写 `.tmp` 再改名）：读侧不会看到写了一半的文件，
     * 进程被杀留下的临时文件由下一次单槽清理带走。
     */
    @Suppress("DEPRECATION")
    private fun writeBitmap(target: File, image: ImageBitmap): Boolean {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val written = runCatching {
            tmp.outputStream().use { out ->
                image.asAndroidBitmap().compress(Bitmap.CompressFormat.WEBP, WebpQuality, out)
            }
        }.getOrDefault(false)
        if (!written) {
            tmp.delete()
            return false
        }
        if (target.exists()) target.delete()
        if (tmp.renameTo(target)) return true
        tmp.delete()
        return false
    }

    /** 元数据同样走「先写 .tmp 再改名」的原子替换 */
    private fun writeMeta(target: File, entry: BlurCacheEntry): Boolean {
        val tmp = File(target.parentFile, "${target.name}.tmp")
        val written = runCatching { tmp.writeText(blurCacheMetaText(entry)) }.isSuccess
        if (!written) {
            tmp.delete()
            return false
        }
        if (target.exists()) target.delete()
        if (tmp.renameTo(target)) return true
        tmp.delete()
        return false
    }

    private fun decode(file: File): ImageBitmap? = runCatching {
        BitmapFactory.decodeFile(file.path)
            ?.takeIf { it.width > 0 && it.height > 0 }
            ?.asImageBitmap()
    }.getOrNull()

    private fun dir(context: Context): File = File(context.cacheDir, DirName)
}

/**
 * 缓存键：按「版本 | 图源 | 模糊度百分比 | 屏幕像素 | 密度百分比」拼装。纯函数，便于
 * 单测锁定「同设置同键、异设置异键」的语义——键一变就意味着冷启动要重新烘焙。
 */
internal fun blurCacheKey(
    sourceId: String,
    blurFraction: Float,
    screenWidth: Int,
    screenHeight: Int,
    density: Float,
    version: Int = BlurCacheVersion,
): String = buildString {
    append(version)
    append('|')
    append(sourceId)
    append('|')
    append(blurPercentOf(blurFraction))
    append('|')
    append(screenWidth)
    append('x')
    append(screenHeight)
    append('|')
    append(blurDensityPercentOf(density))
}

/** 缓存文件名：键的 SHA-1 + 档位后缀。哈希把任意长键（含绝对路径）压成安全文件名 */
internal fun blurCacheFileName(key: String, suffix: String): String {
    val digest = MessageDigest.getInstance("SHA-1").digest(key.toByteArray(Charsets.UTF_8))
    val hex = buildString(digest.size * 2) {
        for (byte in digest) {
            val value = byte.toInt() and 0xFF
            append(HEX_DIGITS[value ushr 4])
            append(HEX_DIGITS[value and 0x0F])
        }
    }
    return "$hex-$suffix.webp"
}

private const val HEX_DIGITS = "0123456789abcdef"
