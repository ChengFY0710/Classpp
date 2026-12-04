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
 */
internal const val BlurCacheVersion = 1

/**
 * 预模糊纹理的磁盘缓存：把 [ScheduleBlurredBitmaps] 的两张纹理（背景档 / 卡片档）按
 * 「图源 + 模糊度 + 屏幕像素 + 密度 + 算法版本」烘焙一次后落盘，冷启动直接读回小图，
 * 不再重复「解码原图 → 降采样 → CPU 模糊」整条链路（调用方见
 * [rememberScheduleBlurredBitmaps]）。
 *
 * 缓存键（[blurCacheKey]）只由字符串与数值拼成，不含时间戳：图源标识对文件取「绝对路径 +
 * 大小 + 修改时间」（同名换内容自然失效，与 WallpaperTone 的 fileKey 同口径），对打包资源
 * 取资源 id。模糊度与密度按 1% 量化——滑条步进本就是 1%，量化后不会因浮点噪声反复失效。
 *
 * 产物落在 `cacheDir/schedule_background_blur/`：属派生数据，随系统或「清除缓存」失效都
 * 可接受（StorageUsage 的缓存口径天然包含它），不进备份包。单槽策略——只保留当前键的
 * 两张纹理，换图 / 改模糊度后旧文件在下次写入时清掉；随机轮播跨天换图各烘焙一次，
 * 与改造前同频。
 *
 * 内存另存一份单槽结论（[memoryKey] / [memoryValue]）：同进程内旋转、返回课表页等重建
 * 不再二次解码。读回的实例带 [ScheduleBlurredBitmaps.cached] 标记，背景层据此跳过
 * 「清晰原图 → 模糊」的 450ms 淡入——那条动画只为掩盖首次烘焙的跳变而存在。
 *
 * 读写都在 IO 线程：读是小图解码（640 长边，~10ms），写是 WebP 编码，均由调用方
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
    private var memoryValue: ScheduleBlurredBitmaps? = null

    /** 写队列：串行化落盘，并记住最新请求的键，过期的烘焙结果直接丢弃 */
    private val writeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeMutex = Mutex()

    @Volatile
    private var latestKey: String? = null

    /**
     * 读缓存：内存命中直接返回，否则解码两张小图。未命中、文件缺失、解码失败都返回 null
     * （调用方回退烘焙）。[expectBackground] 与模糊度对应——模糊度为 0 时背景档本就不产出，
     * 不能让一次半途写入被当成「合法的无背景纹理」。
     */
    fun load(
        context: Context,
        key: String,
        screenSize: IntSize,
        expectBackground: Boolean,
    ): ScheduleBlurredBitmaps? {
        synchronized(lock) {
            if (memoryKey == key) {
                val memory = memoryValue
                // 内存结论也要匹配「本次是否该有背景档」：模糊度极小、半径取整为 0 时烘焙
                // 只产出卡片档，不能被当成合法的背景纹理返回（否则会一直显示清晰原图）
                if (memory != null && (!expectBackground || memory.background != null)) {
                    return memory
                }
            }
        }
        val dir = dir(context)
        val cardFile = File(dir, blurCacheFileName(key, CardSuffix))
        if (!cardFile.isFile) return null
        val card = decode(cardFile) ?: return null
        val background = if (expectBackground) {
            val backgroundFile = File(dir, blurCacheFileName(key, BackgroundSuffix))
            if (!backgroundFile.isFile) return null
            decode(backgroundFile) ?: return null
        } else {
            null
        }
        val value = ScheduleBlurredBitmaps(
            background = background,
            card = card,
            screenSize = screenSize,
            cached = true,
        )
        synchronized(lock) {
            memoryKey = key
            memoryValue = value
        }
        return value
    }

    /**
     * 请求落盘（不阻塞调用方）：编码与清理在本对象的写协程里串行执行。已被更新烘焙取代的
     * 请求直接丢弃，避免旧键的文件把新键的缓存清掉（单槽清理按「当前写入键」保留）。
     */
    fun requestSave(context: Context, key: String, bitmaps: ScheduleBlurredBitmaps) {
        latestKey = key
        val appContext = context.applicationContext
        writeScope.launch {
            writeMutex.withLock {
                if (latestKey != key) return@withLock
                write(appContext, key, bitmaps)
            }
        }
    }

    private fun write(context: Context, key: String, bitmaps: ScheduleBlurredBitmaps) {
        val dir = dir(context)
        if (!dir.isDirectory && !dir.mkdirs()) return
        val backgroundName = blurCacheFileName(key, BackgroundSuffix)
        val cardName = blurCacheFileName(key, CardSuffix)
        val background = bitmaps.background
        if (background != null) {
            writeBitmap(File(dir, backgroundName), background)
        } else {
            File(dir, backgroundName).delete()
        }
        writeBitmap(File(dir, cardName), bitmaps.card)
        // 单槽：当前键以外的纹理（换图 / 改模糊度前的旧文件、写成一半的残留）一并清掉
        dir.listFiles()?.forEach { file ->
            if (file.name != backgroundName && file.name != cardName) file.delete()
        }
        synchronized(lock) {
            memoryKey = key
            memoryValue = ScheduleBlurredBitmaps(
                background = background,
                card = bitmaps.card,
                screenSize = bitmaps.screenSize,
                cached = true,
            )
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
    append((blurFraction.coerceIn(0f, 1f) * 100f).roundToInt())
    append('|')
    append(screenWidth)
    append('x')
    append(screenHeight)
    append('|')
    append((density * 100f).roundToInt())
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
