package com.fangyi.freshui.theme

import android.content.Context
import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.fangyi.freshui.R

/**
 * 外观模式：设置页「深色模式」三选一。
 * [System] 跟随系统深色开关（系统切换时 Activity 重建/重组自动生效），
 * [Light] / [Dark] 手动覆盖系统设置。
 */
enum class ThemeMode(@StringRes val labelRes: Int) {
    System(R.string.appearance_theme_system),
    Light(R.string.appearance_theme_light),
    Dark(R.string.appearance_theme_dark),
}

/**
 * 外观偏好持久化：同一 SharedPreferences 文件内两个独立键（外观模式 / 主题色）。
 *
 * 选 SharedPreferences 而非 DataStore：单个枚举值不值得为此引入依赖；且 [load] 同步
 * 返回，冷启动在 super.onCreate 之前就能拿到模式（定窗口背景主题）并传入首帧组合，
 * 主题从第一帧起就是正确的，无跳变。
 */
object ThemePreferences {
    private const val FILE_NAME = "theme_prefs"
    private const val KEY_MODE = "theme_mode"
    private const val KEY_ACCENT = "theme_accent"

    /** 读取外观模式；无记录或记录无法识别时回退 [ThemeMode.System] */
    fun load(context: Context): ThemeMode {
        val saved = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getString(KEY_MODE, null) ?: return ThemeMode.System
        return ThemeMode.entries.firstOrNull { it.name == saved } ?: ThemeMode.System
    }

    /** 保存外观模式（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun save(context: Context, mode: ThemeMode) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_MODE, mode.name)
            .apply()
    }

    /** 读取主题色（预设或自定义）；无记录或记录无法识别（含版本回退）时回退默认蓝 */
    fun loadAccent(context: Context): AccentSpec {
        val saved = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ACCENT, null) ?: return DefaultAccentSpec
        return decodeAccent(saved)
    }

    /** 保存主题色（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun saveAccent(context: Context, accent: AccentSpec) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ACCENT, encodeAccent(accent))
            .apply()
    }
}

/** 自定义主题色的持久化前缀：预设仍存枚举名，保证旧版本读到未知值时安全回退默认蓝 */
private const val CUSTOM_ACCENT_PREFIX = "custom:"

/** 主题色持久化编码：预设 = 枚举名，自定义 = `custom:#AARRGGBB` */
internal fun encodeAccent(accent: AccentSpec): String = when (accent) {
    is AccentSpec.Preset -> accent.accent.name
    is AccentSpec.Custom -> CUSTOM_ACCENT_PREFIX +
        accent.seed.copy(alpha = 1f).toArgb().toUInt().toString(16).padStart(8, '0').uppercase()
}

/** 解析持久化值：预设枚举名 / `custom:十六进制`；无法识别一律回退默认蓝 */
internal fun decodeAccent(saved: String): AccentSpec {
    if (saved.startsWith(CUSTOM_ACCENT_PREFIX)) {
        val hex = saved.removePrefix(CUSTOM_ACCENT_PREFIX)
        val argb = hex.toUIntOrNull(16)?.toInt() ?: return DefaultAccentSpec
        // 自定义主题色恒不透明：六位输入补满 alpha，八位输入也收敛到 FF
        return AccentSpec.Custom(Color(argb or (0xFF shl 24)))
    }
    val preset = ThemeAccent.entries.firstOrNull { it.name == saved } ?: return DefaultAccentSpec
    return AccentSpec.Preset(preset)
}
