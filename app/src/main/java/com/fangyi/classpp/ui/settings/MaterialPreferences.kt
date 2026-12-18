package com.fangyi.classpp.ui.settings

import android.content.Context
import com.fangyi.classpp.data.preferences.UiPrefs
import com.fangyi.freshui.theme.MaterialMode

/** 读取/保存材质模式；无新键时回退旧「更高级的玻璃材质」开关。 */
object MaterialPreferences {
    private const val KEY_MATERIAL_MODE = "material_mode"

    // 旧键名沿用初版 GlassPreferences：新键缺失时按 true → 玻璃、false → 普通迁移
    private const val LEGACY_KEY_GLASS_STYLE = "glass_style"

    /** 读取材质模式；无新键且无旧开关记录时默认磨砂 */
    fun load(context: Context): MaterialMode {
        val prefs = UiPrefs.file(context)
        val legacy = if (prefs.contains(LEGACY_KEY_GLASS_STYLE)) {
            prefs.getBoolean(LEGACY_KEY_GLASS_STYLE, true)
        } else {
            null
        }
        return resolveMaterialMode(
            saved = prefs.getString(KEY_MATERIAL_MODE, null),
            legacyGlassStyle = legacy,
        )
    }

    /** 保存材质模式（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun save(context: Context, mode: MaterialMode) {
        UiPrefs.file(context)
            .edit()
            .putString(KEY_MATERIAL_MODE, mode.name)
            .apply()
    }
}

/**
 * 材质偏好解析（纯函数，便于单测）：新键按枚举名解析；缺失或无法识别时回退旧布尔键
 * （true → 玻璃、false → 普通）；两者都没有则默认磨砂。
 */
internal fun resolveMaterialMode(
    saved: String?,
    legacyGlassStyle: Boolean?,
): MaterialMode {
    MaterialMode.entries.firstOrNull { it.name == saved }?.let { return it }
    return when (legacyGlassStyle) {
        false -> MaterialMode.Plain
        true -> MaterialMode.Glass
        null -> MaterialMode.Frosted
    }
}
