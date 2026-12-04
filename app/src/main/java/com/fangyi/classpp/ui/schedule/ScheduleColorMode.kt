package com.fangyi.classpp.ui.schedule

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.fangyi.classpp.R
import com.fangyi.classpp.data.preferences.UiPrefs
import com.fangyi.classpp.ui.WallpaperTone
import com.fangyi.classpp.ui.rememberDayImageDark
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 课表页颜色模式（个性化页「课表」分组的「课表颜色模式」选择行，有背景图时出现）：
 * 课表页与底部导航栏（仅课表页选中时）的深浅覆盖，其余页面与全局颜色模式不受影响。
 * 默认 [FollowWallpaper]——按当前背景壁纸的明暗自动适配（判定口径见
 * [com.fangyi.classpp.ui.WallpaperTone]：大片泛白的壁纸才判浅色，其余按深色适配）；
 * [Light] / [Dark] 手动指定。
 */
enum class ScheduleColorMode(@StringRes val labelRes: Int) {
    FollowWallpaper(R.string.schedule_color_mode_follow_wallpaper),
    Light(R.string.schedule_color_mode_light),
    Dark(R.string.schedule_color_mode_dark),
}

/**
 * 课表颜色模式持久化：与其它 UI 偏好同存统一文件 [UiPrefs]（冷启动随 `ui_prefs`
 * 合并读盘）。键名带 `schedule_` 前缀——`ui_prefs` 是全局共享文件，裸 `color_mode`
 * 会与其它偏好语义撞车。apply 异步落盘，UI 状态由调用方同步更新。
 */
object ScheduleColorModePreferences {
    private const val KEY_MODE = "schedule_color_mode"

    /** 读取颜色模式；无记录或模式无法识别回退 [ScheduleColorMode.FollowWallpaper] */
    fun load(context: Context): ScheduleColorMode =
        scheduleColorModeFromStorage(UiPrefs.file(context).getString(KEY_MODE, null))

    /** 保存颜色模式（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun save(context: Context, mode: ScheduleColorMode) {
        UiPrefs.file(context).edit().putString(KEY_MODE, mode.name).apply()
    }
}

/** 存储名 → 枚举（load 与单测共用的纯映射；null/未知回退 [ScheduleColorMode.FollowWallpaper]） */
internal fun scheduleColorModeFromStorage(name: String?): ScheduleColorMode =
    ScheduleColorMode.entries.firstOrNull { it.name == name }
        ?: ScheduleColorMode.FollowWallpaper

/**
 * 解析课表页最终的深浅覆盖：跟随壁纸取壁纸明暗判定（[wallpaperDark]），浅色/深色
 * 强制指定。跟随壁纸但壁纸明暗未知（图片缺失/解码失败）时返回 null——不覆盖、
 * 沿用全局颜色模式；浅色/深色不受壁纸判定影响。
 */
internal fun ScheduleColorMode.resolveDark(wallpaperDark: Boolean?): Boolean? = when (this) {
    ScheduleColorMode.FollowWallpaper -> wallpaperDark
    ScheduleColorMode.Light -> false
    ScheduleColorMode.Dark -> true
}

/**
 * 当前课表背景壁纸的明暗（true = 暗色壁纸）：无背景/图片缺失/解码失败返回 null。
 * 自定义模式按自身副本判定；跟随模式与日程页台历图同源判定
 * （[rememberDayImageDark]，图片缺失回退默认台历图）。解码在 IO 线程，切图（含跨天
 * 换图）时按新图重新判定；重新判定期间保留上一张图的结论，避免换图瞬间课表页与
 * 导航栏闪回全局主题。
 */
@Composable
internal fun rememberScheduleWallpaperDark(
    mode: ScheduleBackgroundMode,
    customImage: String?,
    followDayImage: String?,
): Boolean? = when (mode) {
    ScheduleBackgroundMode.None -> null
    ScheduleBackgroundMode.Custom -> rememberScheduleCustomImageDark(customImage)
    ScheduleBackgroundMode.FollowDay -> rememberDayImageDark(followDayImage)
}

/**
 * 「自定义图片」模式：只认自身副本，文件缺失不画图 → null（不覆盖）。首帧同步读
 * 持久结论（导入时预热）；无缓存时后台判定，冷启动不再异步翻转主题（S2）。
 */
@Composable
private fun rememberScheduleCustomImageDark(customImage: String?): Boolean? {
    val context = LocalContext.current
    val name = customImage?.takeIf { it.isNotEmpty() }
    val dark = remember { mutableStateOf(cachedCustomImageDark(context, name)) }
    LaunchedEffect(name) {
        val file = name
            ?.let { ScheduleBackgroundStore.imageFile(context, it) }
            ?.takeIf { it.isFile }
        if (file == null) {
            dark.value = null
            return@LaunchedEffect
        }
        val cached = WallpaperTone.cachedDarkOf(context, file)
        if (cached != null) {
            dark.value = cached
            return@LaunchedEffect
        }
        dark.value = withContext(Dispatchers.IO) { WallpaperTone.darkOf(context, file) }
    }
    return dark.value
}

/** 自定义副本的持久结论；文件缺失或从未判定过返回 null */
private fun cachedCustomImageDark(context: Context, name: String?): Boolean? {
    val file = name
        ?.let { ScheduleBackgroundStore.imageFile(context, it) }
        ?.takeIf { it.isFile }
        ?: return null
    return WallpaperTone.cachedDarkOf(context, file)
}
