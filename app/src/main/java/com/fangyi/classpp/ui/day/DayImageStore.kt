package com.fangyi.classpp.ui.day

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import com.fangyi.classpp.data.store.BackgroundImageImporter
import com.fangyi.classpp.ui.WallpaperTone
import kotlinx.serialization.SerializationException
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.random.Random

/**
 * 日程页用户图片库：导入背景图的副本目录 + 图片列表/选中项的持久化。
 *
 * 相册选图走 Photo Picker，返回的 URI 是临时授权（无 persistable 权限，跨重启即失效），
 * 直接存 URI 当背景会失效——导入时把图片解码转正压缩后拷贝进 [imageDir]，持久化的只是
 * 文件名。列表、选中项与随机轮播状态（开关、当日命中）存 SharedPreferences 单文件
 * （模式同 MaterialPreferences：单值不值得引入 DataStore），列表用 JSON 数组承载以保持导入顺序。
 */
object DayImageStore {
    private const val FILE_NAME = "day_image_prefs"
    private const val KEY_IMAGES = "images"
    private const val KEY_SELECTED = "selected"
    private const val KEY_RANDOM_ENABLED = "random_enabled"
    private const val KEY_TILT_PARALLAX_ENABLED = "tilt_parallax_enabled"
    private const val KEY_RANDOM_PICK_DATE = "random_pick_date"
    private const val KEY_RANDOM_PICK = "random_pick"
    private const val DIR_NAME = "day_images"

    private val json = Json

    fun imageDir(context: Context): File = File(context.filesDir, DIR_NAME)

    fun imageFile(context: Context, name: String): File = File(imageDir(context), name)

    /** 读取已导入的图片文件名列表（导入顺序）；无记录或记录损坏时回退空列表 */
    fun loadImages(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_IMAGES, null) ?: return emptyList()
        return try {
            json.decodeFromString<List<String>>(raw)
        } catch (e: SerializationException) {
            emptyList()
        }
    }

    /** 保存图片列表（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun saveImages(context: Context, images: List<String>) {
        prefs(context).edit().putString(KEY_IMAGES, json.encodeToString(images)).apply()
    }

    /** 读取当前选中的背景文件名；未设置时回退 null（日程页用默认测试图） */
    fun loadSelected(context: Context): String? =
        prefs(context).getString(KEY_SELECTED, null)?.takeIf { it.isNotEmpty() }

    /** 保存选中背景（传 null 即恢复默认） */
    fun saveSelected(context: Context, name: String?) {
        prefs(context).edit().putString(KEY_SELECTED, name).apply()
    }

    /** 读取「随机轮播」开关（每天从图库随机抽一张当背景）；无记录默认关闭 */
    fun loadRandomEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_RANDOM_ENABLED, false)

    /** 保存「随机轮播」开关（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun saveRandomEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_RANDOM_ENABLED, enabled).apply()
    }

    /** 读取「壁纸视差」开关（01 态背景图随重力倾斜微移）；无记录默认开启 */
    fun loadTiltParallaxEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TILT_PARALLAX_ENABLED, true)

    /** 保存「壁纸视差」开关（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun saveTiltParallaxEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean(KEY_TILT_PARALLAX_ENABLED, enabled).apply()
    }

    /**
     * 读取随机轮播的「当日命中」：返回（抽样日期 epochDay to 文件名），无记录返回 null。
     * 命中落盘后当天锁定——导入新图不重抽，跨零点才换（保证背景不随图库变动而切换）。
     */
    fun loadRandomPick(context: Context): Pair<Long, String>? {
        val prefs = prefs(context)
        val day = prefs.getLong(KEY_RANDOM_PICK_DATE, Long.MIN_VALUE)
        val name = prefs.getString(KEY_RANDOM_PICK, null)?.takeIf { it.isNotEmpty() }
        return if (day == Long.MIN_VALUE || name == null) null else day to name
    }

    /** 保存随机轮播的「当日命中」（日期 + 文件名成对写入，apply 异步落盘） */
    fun saveRandomPick(context: Context, epochDay: Long, name: String) {
        prefs(context).edit()
            .putLong(KEY_RANDOM_PICK_DATE, epochDay)
            .putString(KEY_RANDOM_PICK, name)
            .apply()
    }

    /**
     * 从相册 URI 导入一张图：解码 → EXIF 转正 → 最长边压进 2048 → JPEG 落盘。
     * 返回新文件名；解码/写入失败返回 null（调用方过滤，不影响同批其余图片）。
     * 落地后立即判定明暗并持久化（日程页导航栏与课表页跟随模式共用）：冷启动与
     * 跨天换图的首帧直接命中缓存，不再异步翻转主题（S2）。
     * 涉及磁盘与位图解码，必须在 IO 线程调用。
     */
    fun importImage(context: Context, uri: Uri): String? {
        val name = BackgroundImageImporter.import(context, uri, imageDir(context)) ?: return null
        WallpaperTone.darkOf(context, imageFile(context, name))
        return name
    }

    /**
     * 监听图库/选中项/随机轮播的持久化变更（同进程内日程页与课表页共享状态：课表页
     * 「跟随台历图片」据此即时跟进日程页内的换图、删图与随机开关）。回调在主线程触发，
     * 返回值用于注销监听。
     */
    fun observeChanges(context: Context, onChange: () -> Unit): () -> Unit {
        val prefs = prefs(context)
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> onChange() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        return { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }

    /**
     * 删除一张已导入的图片副本（列表与选中项由调用方同步维护落盘）；文件不存在时静默忽略。
     * 名单是自持数据，仍防一手路径穿越：只接受纯文件名。
     */
    fun deleteImage(context: Context, name: String) {
        if (name.isEmpty() || name.contains(File.separatorChar)) return
        imageFile(context, name).delete()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
}

/**
 * 随机轮播在指定日期的抽图（纯函数，日程页与课表页「跟随台历图片」共用同一口径）：
 * 未开启随机或图库为空返回 null；[picked] 是已锁定的当日命中（仅今天传），命中有效则
 * 沿用，否则按 [epochDay] 做种子从图库现抽——同天同图库下结果稳定，命中落盘后当天
 * 不再重抽（见 DayImageStore.loadRandomPick）。
 */
internal fun pickRandomDayImage(
    images: List<String>,
    randomEnabled: Boolean,
    epochDay: Long,
    picked: Pair<Long, String>? = null,
): String? {
    if (!randomEnabled || images.isEmpty()) return null
    picked?.let { (day, name) ->
        if (day == epochDay && name in images) return name
    }
    return images[Random(epochDay).nextInt(images.size)]
}
