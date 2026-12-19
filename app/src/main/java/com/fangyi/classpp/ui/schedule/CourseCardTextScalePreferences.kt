package com.fangyi.classpp.ui.schedule

import android.content.Context
import com.fangyi.classpp.data.preferences.UiPrefs

/**
 * 课程卡片文字大小倍率：SharedPreferences 单键存储（同 [CourseCardCornerPreferences] /
 * [CardHeightPreferences] 模式，单值不值得引入 DataStore；apply 异步落盘，UI 状态
 * 由调用方同步更新）。个性化页与课表外观浮层滑条写入，课表页课程卡统一取用：
 * 课程名（12sp）与地点/教师/备注（11sp）共用同一倍率，字号比例始终保持 12:11。
 */
object CourseCardTextScalePreferences {
    private const val KEY_TEXT_SCALE = "card_text_scale"

    /** 默认倍率：105%（标准字号 100% 为标题 12sp / 地点·教师·备注 11sp，默认放大 5%） */
    const val DefaultScale = 1.05f

    /** 可调范围：80%–150%（缩小到 80%，放大到 150%） */
    val Range = 0.8f..1.5f

    /** 读取文字大小倍率；无记录回退默认值，脏数据钳回 [Range] */
    fun load(context: Context): Float =
        normalizeCardTextScale(UiPrefs.file(context).getFloat(KEY_TEXT_SCALE, DefaultScale))

    /** 保存文字大小倍率（apply 异步落盘，不阻塞拖动） */
    fun save(context: Context, scale: Float) {
        UiPrefs.file(context)
            .edit()
            .putFloat(KEY_TEXT_SCALE, scale)
            .apply()
    }
}

/** 存储值 → 合法文字大小倍率：钳入 [CourseCardTextScalePreferences.Range]（load 与单测共用） */
internal fun normalizeCardTextScale(scale: Float): Float =
    scale.coerceIn(
        CourseCardTextScalePreferences.Range.start,
        CourseCardTextScalePreferences.Range.endInclusive,
    )
