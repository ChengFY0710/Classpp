package com.fangyi.classpp.data.backup

import kotlinx.serialization.Serializable

/** 备份包格式版本；读取时拒绝更高版本（与各整库 formatVersion 同策略）。
 *  v2 起包内新增 `attachments/` entry；v3 起新增 `schedule_background.json` 与
 *  `schedule_images/`（课表页背景图）；v4 起新增 `saved_accent_colors.json`
 *  （已保存自定义主题色）；v5 起新增 `saved_course_colors.json`（已保存自定义课程色）；
 *  v6 起新增 `saved_tag_colors.json`（已保存自定义标签色）。
 *  旧版本应用会按不支持版本拒绝。 */
const val BACKUP_FORMAT_VERSION = 6

/** 备份包类型标识：manifest 里与 formatVersion 一起构成合法性闸门 */
const val BACKUP_KIND = "classpp.backup"

/**
 * 备份包清单（manifest.json，ZIP 的第一个 entry）。
 *
 * 只描述「这个包是什么、由哪个版本导出、里面有多少内容」——真正可还原的数据在
 * `data` 目录的 JSON、`images` 目录的日程背景图、`schedule_images` 目录的课表背景图
 * 与 `attachments` 目录的待办附件里。计数用于导入前的覆盖确认弹窗，也让用户能在
 * 解压后快速核对包内容。
 */
@Serializable
data class BackupManifest(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val kind: String = BACKUP_KIND,
    val appVersionName: String = "",
    val exportedAtMillis: Long = 0,
    val counts: BackupCounts = BackupCounts(),
)

/** 备份内容计数（导入确认文案用） */
@Serializable
data class BackupCounts(
    val schedules: Int = 0,
    val courses: Int = 0,
    val todos: Int = 0,
    val tags: Int = 0,
    val aiMessages: Int = 0,
    val dayImages: Int = 0,
    val attachments: Int = 0,
    /** 课表页自定义背景图张数（0/1，v3 起）；旧备份缺失该字段按 0 读 */
    val scheduleBackgroundImages: Int = 0,
    /** 已保存自定义主题色条数（v4 起）；旧备份缺失该字段按 0 读 */
    val savedAccentColors: Int = 0,
    /** 已保存自定义课程色条数（v5 起）；旧备份缺失该字段按 0 读 */
    val savedCourseColors: Int = 0,
    /** 已保存自定义标签色条数（v6 起）；旧备份缺失该字段按 0 读 */
    val savedTagColors: Int = 0,
)

/**
 * 日程背景图图库的持久化元数据（day_image_prefs 的备份投影）。
 *
 * 图片文件本身在 `images/<name>` 里；这里只带「有哪些图、选中哪张、随机轮播与
 * 视差开关」——与 [com.fangyi.classpp.ui.day.DayImageStore] 的字段一一对应。
 * `randomPick`（当日命中）属于当天临时状态，不备份：恢复后由当前日期重新抽取。
 */
@Serializable
data class BackupDayImages(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val images: List<String> = emptyList(),
    val selected: String? = null,
    val randomEnabled: Boolean = false,
    val tiltEnabled: Boolean = true,
)

/**
 * 课表页背景设置的备份投影（[com.fangyi.classpp.ui.schedule.ScheduleBackgroundStore]
 * 的持久化字段）。
 *
 * 图片文件本身在 `schedule_images/<name>` 里（至多一张）；[mode] 存枚举名，未知值按
 * 「无背景」读取（与 `scheduleBackgroundModeFromStorage` 同口径）。[image] 与 [mode]
 * 相互独立：应用内切到「无背景 / 跟随台历图片」后自定义图副本仍保留（供切回时复用），
 * 备份同样保留，恢复后行为一致。
 *
 * [dim] / [blur] / [brightness] / [topBarBlurStyle] 是背景调节的增量字段，
 * 不升 [BACKUP_FORMAT_VERSION]：
 * 旧备份缺该字段按默认读——导出时那版应用还没有对应能力，恢复后重现当时的原图观感；
 * 旧版本应用读新备份靠 `ignoreUnknownKeys` 忽略本字段。
 *
 * [dim] 是旧版「压暗浓度」（0–0.6），仅为读取旧备份保留，新导出只写 [brightness]；
 * 恢复时亮度字段优先，缺失则按「压暗 d = 亮度 -d」迁移，两个字段都缺 = 原图直出。
 */
@Serializable
data class BackupScheduleBackground(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val mode: String = "None",
    val image: String? = null,
    /** 旧版压暗浓度：仅兼容读取，新导出不再写入 */
    val dim: Float = 0f,
    /** 模糊度比例（0–1，满值 30dp）；缺省 0 = 不模糊 */
    val blur: Float = 0f,
    /** 背景亮度（-0.6–0.6，负数压暗、正数提亮）；缺省（旧备份）回退 -[dim] */
    val brightness: Float? = null,
    /** 顶栏展开态模糊样式（Gradient / Uniform）；缺省或未知回退 Gradient */
    val topBarBlurStyle: String? = null,
)

/** 有效背景亮度：新字段优先，旧备份按「压暗 d = 亮度 -d」迁移，两者都缺为 0（原图） */
fun BackupScheduleBackground.effectiveBrightness(): Float = brightness ?: -dim

/**
 * 已保存自定义主题色的备份投影（[com.fangyi.classpp.ui.settings.SavedAccentColorsPreferences]
 * 的持久化字段）：每条 = 名称 + 不透明 ARGB（0..0xFFFFFFFF）。
 *
 * v4 新增成员：旧备份（v3 及更早）没有该 entry，恢复时保持本机已保存颜色不动；
 * entry 在但解析失败按损坏处理（同课表背景设置）。
 */
@Serializable
data class BackupSavedAccentColors(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val colors: List<BackupSavedAccentColor> = emptyList(),
)

/** 单条已保存自定义主题色：名称由单行输入弹卡产生，[argb] 为无符号 32 位颜色值 */
@Serializable
data class BackupSavedAccentColor(
    val name: String = "",
    val argb: Long = 0,
)

/**
 * 已保存自定义课程色的备份投影（[com.fangyi.classpp.ui.schedule.SavedCourseColorsPreferences]
 * 的持久化字段）：每条 = 名称 + 不透明 ARGB（0..0xFFFFFFFF）。
 *
 * v5 新增成员：旧备份（v4 及更早）没有该 entry，恢复时保持本机已保存颜色不动；
 * entry 在但解析失败按损坏处理（同已保存主题色）。
 */
@Serializable
data class BackupSavedCourseColors(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val colors: List<BackupSavedCourseColor> = emptyList(),
)

/** 单条已保存自定义课程色：名称由单行输入弹卡产生，[argb] 为无符号 32 位颜色值 */
@Serializable
data class BackupSavedCourseColor(
    val name: String = "",
    val argb: Long = 0,
)

/**
 * 已保存自定义标签色的备份投影（[com.fangyi.classpp.ui.note.SavedTagColorsPreferences]
 * 的持久化字段）：每条 = 名称 + 不透明 ARGB（0..0xFFFFFFFF）。
 *
 * v6 新增成员：旧备份（v5 及更早）没有该 entry，恢复时保持本机已保存颜色不动；
 * entry 在但解析失败按损坏处理（同已保存主题色 / 课程色）。
 */
@Serializable
data class BackupSavedTagColors(
    val formatVersion: Int = BACKUP_FORMAT_VERSION,
    val colors: List<BackupSavedTagColor> = emptyList(),
)

/** 单条已保存自定义标签色：名称由单行输入弹卡产生，[argb] 为无符号 32 位颜色值 */
@Serializable
data class BackupSavedTagColor(
    val name: String = "",
    val argb: Long = 0,
)

/** manifest 是否可被当前版本读取：类型正确且版本不高于当前 */
fun BackupManifest.isSupported(): Boolean =
    kind == BACKUP_KIND && formatVersion <= BACKUP_FORMAT_VERSION
