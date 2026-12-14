package com.fangyi.classpp.ui.schedule

import android.content.Context
import com.fangyi.classpp.data.preferences.UiPrefs

/**
 * 课程卡片「显示课程备注」全局开关：SharedPreferences 单键存储（同 [TeacherDisplayPreferences] /
 * [GridLinePreferences] 模式，单值不值得引入 DataStore；apply 异步落盘，应用状态由调用方同步更新）。
 * 控制课程卡片上课程备注的显隐。备注是可选、最低优先级内容：只在课程名/地点分配后仍有
 * 剩余行预算时显示（最多两行，空间不足自动隐藏），不参与最小行高与卡片高度区间。
 */
object CourseNoteDisplayPreferences {
    private const val KEY_SHOW_COURSE_NOTE = "show_course_note"

    /** 读取开关；无记录回退 true（默认显示课程备注） */
    fun load(context: Context): Boolean =
        UiPrefs.file(context)
            .getBoolean(KEY_SHOW_COURSE_NOTE, true)

    /** 保存开关（apply 异步落盘，不阻塞点击） */
    fun save(context: Context, show: Boolean) {
        UiPrefs.file(context)
            .edit()
            .putBoolean(KEY_SHOW_COURSE_NOTE, show)
            .apply()
    }
}
