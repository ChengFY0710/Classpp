package com.fangyi.classpp.data.preferences

import android.content.Context
import android.content.SharedPreferences

/**
 * 应用 UI 偏好的统一存储文件。
 *
 * 此前每个设置项各占一个 SharedPreferences 文件，冷启动在 `super.onCreate` 之前要
 * 串行首读 9 个文件（每个文件的首个访问都阻塞等整份读盘）。合并成单一文件后冷启动
 * 只读 1 次，之后组合期的零散读取全部是内存命中；键名、值语义与各 Preferences 对象
 * 的 API 全部不变。外观主题（`theme_prefs`）在 `:freshui` 库内、不属于应用偏好，
 * 保持独立文件（库不能反向依赖宿主的存储约定）。
 *
 * 迁移：旧文件**只读一次**——新文件首次被访问时把各旧文件里尚不存在的键整体镜像
 * 进来并落迁移标记，此后冷启动不再碰旧文件。旧文件不删除：迁移是一次性的，
 * 留着既不影响读取也不丢任何用户数据。
 */
object UiPrefs {
    /** 合并后的统一 UI 偏好文件 */
    const val FILE_NAME = "ui_prefs"

    /** 迁移标记：落盘后旧文件不再参与读取 */
    private const val KEY_LEGACY_MIGRATED = "legacy_migrated"

    /**
     * 迁移来源（合并前各自的文件）。同名键以新位置为准：`inbox_view` 现居
     * `todo_top_bar_prefs`，旧位置 `todo_inbox_prefs` 里的同名键是更早的存储，
     * 因此新位置排在前面（先到先得，旧位置被跳过）。
     */
    private val LEGACY_FILES = listOf(
        "todo_top_bar_prefs",
        "todo_inbox_prefs",
        "card_height_prefs",
        "teacher_display_prefs",
        "grid_line_prefs",
        "schedule_card_style_prefs",
        "nav_glass_prefs",
        "overlay_topbar_prefs",
        "agenda_prefs",
        "default_home_prefs",
        "calendar_prefs",
    )

    /** 统一 UI 偏好文件；升级后的首次访问顺带完成旧文件迁移 */
    fun file(context: Context): SharedPreferences {
        val prefs = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
        if (!prefs.getBoolean(KEY_LEGACY_MIGRATED, false)) migrate(context, prefs)
        return prefs
    }

    private fun migrate(context: Context, target: SharedPreferences) {
        val seen = target.all.keys.toMutableSet()
        val editor = target.edit()
        for (legacyName in LEGACY_FILES) {
            val legacy = context.getSharedPreferences(legacyName, Context.MODE_PRIVATE)
            for ((key, value) in legacy.all) {
                // 新文件已有（或先前来源已拷贝）的键不覆盖；幂等，标记未落盘时重跑无副作用
                if (!seen.add(key)) continue
                when (value) {
                    is Boolean -> editor.putBoolean(key, value)
                    is Float -> editor.putFloat(key, value)
                    is Int -> editor.putInt(key, value)
                    is Long -> editor.putLong(key, value)
                    is String -> editor.putString(key, value)
                    is Set<*> -> editor.putStringSet(key, value.filterIsInstance<String>().toSet())
                }
            }
        }
        editor.putBoolean(KEY_LEGACY_MIGRATED, true).apply()
    }
}
