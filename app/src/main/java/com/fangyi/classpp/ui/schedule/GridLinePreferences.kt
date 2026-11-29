package com.fangyi.classpp.ui.schedule

import android.content.Context

/**
 * 课表网格线显示开关：SharedPreferences 单键存储（同 [TeacherDisplayPreferences] 模式，
 * 单值不值得引入 DataStore；apply 异步落盘，UI 状态由调用方同步更新）。
 * 控制课表页列分隔、行分隔、日期带分隔线与翻页接缝线的绘制；仅作用课表页，
 * 日程页时间轴等其它网格不受影响。
 */
object GridLinePreferences {
    private const val FILE_NAME = "grid_line_prefs"
    private const val KEY_SHOW_GRID_LINES = "show_grid_lines"

    /** 读取开关；无记录回退 true（默认显示网格线，与既有网格行为一致） */
    fun load(context: Context): Boolean =
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_SHOW_GRID_LINES, true)

    /** 保存开关（apply 异步落盘，不阻塞点击） */
    fun save(context: Context, show: Boolean) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_SHOW_GRID_LINES, show)
            .apply()
    }
}
