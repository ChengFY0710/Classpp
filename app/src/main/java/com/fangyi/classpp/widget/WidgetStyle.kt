package com.fangyi.classpp.widget

import android.content.Context
import androidx.annotation.StringRes
import com.fangyi.classpp.R
import com.fangyi.classpp.ui.schedule.ScheduleCardStyle
import com.fangyi.classpp.ui.schedule.ScheduleCardStylePreferences

/**
 * 小组件样式（小部件设置页「样式」三选一）：跟随课表为默认。
 *
 * [FollowSchedule] 每次刷新快照时读课表页当前样式（[ScheduleCardStylePreferences]），
 * 课表换样式后组件跟着换；[SimplePremium] / [BrightFresh] 固定为指定样式，不随课表变化。
 * 选项文案复用课表样式的两个条目，只新增「跟随课表」一个字符串。
 */
internal enum class WidgetStyle(@StringRes val labelRes: Int) {
    FollowSchedule(R.string.widget_style_follow_schedule),
    SimplePremium(R.string.schedule_card_style_simple_premium),
    BrightFresh(R.string.schedule_card_style_fresh_bright),
}

/** 存储名 → 枚举（load 与单测共用的纯映射；null/未知回退 [WidgetStyle.FollowSchedule]） */
internal fun widgetStyleFromStorage(name: String?): WidgetStyle =
    WidgetStyle.entries.firstOrNull { it.name == name } ?: WidgetStyle.FollowSchedule

/** 解析出实际绘制的课表样式：跟随课表 = 课表页当前样式；其余两项固定。 */
internal fun WidgetStyle.resolveScheduleStyle(context: Context): ScheduleCardStyle =
    when (this) {
        WidgetStyle.FollowSchedule -> ScheduleCardStylePreferences.load(context)
        WidgetStyle.SimplePremium -> ScheduleCardStyle.SimplePremium
        WidgetStyle.BrightFresh -> ScheduleCardStyle.BrightFresh
    }

/**
 * 小组件样式持久化（SharedPreferences 单键存储，同 [ScheduleCardStylePreferences] 惯例）。
 * 按枚举名存储，新增样式不影响旧选择；无记录或无法识别回退 [WidgetStyle.FollowSchedule]。
 * 样式变化由设置页主动刷新组件快照生效。
 */
internal object WidgetStylePreferences {
    private const val FILE_NAME = "widget_style_prefs"
    private const val KEY_STYLE = "widget_style"

    fun load(context: Context): WidgetStyle =
        widgetStyleFromStorage(
            context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
                .getString(KEY_STYLE, null),
        )

    fun save(context: Context, style: WidgetStyle) {
        context.getSharedPreferences(FILE_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_STYLE, style.name)
            .apply()
    }
}
