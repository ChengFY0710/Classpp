package com.fangyi.classpp.widget

import android.content.Context

/**
 * 小组件「适应布局」档位持久化（SharedPreferences，按枚举名存储，同 theme_prefs 惯例）。
 *
 * 无记录或记录无法识别时回退设备默认档（小米系 4×6、其余标准）；用户在小部件设置页
 * 手动选过之后即落盘，不再随机型变化。档位变化由设置页主动刷新组件快照生效。
 */
internal object WidgetLayoutPreferences {
    private const val FILE_NAME = "widget_prefs"
    private const val KEY_LAYOUT_MODE = "widget_layout_mode"

    fun load(context: Context): WidgetLayoutMode {
        val saved = context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAYOUT_MODE, null) ?: return WidgetLayoutMode.defaultForDevice
        return WidgetLayoutMode.entries.firstOrNull { it.name == saved }
            ?: WidgetLayoutMode.defaultForDevice
    }

    fun save(context: Context, mode: WidgetLayoutMode) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAYOUT_MODE, mode.name)
            .apply()
    }
}
