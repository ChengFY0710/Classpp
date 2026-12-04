package com.fangyi.classpp.ui.schedule

import android.content.Context
import com.fangyi.classpp.data.preferences.UiPrefs

/**
 * 课程卡片圆角半径（dp）：SharedPreferences 单键存储（同 [CardHeightPreferences] /
 * [TeacherDisplayPreferences] 模式，单值不值得引入 DataStore；apply 异步落盘，UI 状态
 * 由调用方同步更新）。个性化页滑条写入，课表页课程卡与编辑态添加卡统一取用；
 * 圆角形状走 shapes 库的连续曲率（见 CourseCard）。
 */
object CourseCardCornerPreferences {
    private const val KEY_RADIUS = "card_corner_radius"

    /** 默认圆角（dp）：与接入滑条前的固定 6dp 一致，默认渲染无差异 */
    const val DefaultRadius = 6f

    /** 可调范围（dp）：0 = 直角，16 约等于日程页任务卡的圆润程度 */
    val Range = 0f..16f

    /** 读取圆角半径；无记录回退默认值，脏数据钳回 [Range] */
    fun load(context: Context): Float =
        normalizeCardCornerRadius(UiPrefs.file(context).getFloat(KEY_RADIUS, DefaultRadius))

    /** 保存圆角半径（apply 异步落盘，不阻塞拖动） */
    fun save(context: Context, radius: Float) {
        UiPrefs.file(context)
            .edit()
            .putFloat(KEY_RADIUS, radius)
            .apply()
    }
}

/** 存储值 → 合法圆角（dp）：钳入 [CourseCardCornerPreferences.Range]（load 与单测共用） */
internal fun normalizeCardCornerRadius(radius: Float): Float =
    radius.coerceIn(
        CourseCardCornerPreferences.Range.start,
        CourseCardCornerPreferences.Range.endInclusive,
    )
