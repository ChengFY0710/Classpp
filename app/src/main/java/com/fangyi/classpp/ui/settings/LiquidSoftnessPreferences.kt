package com.fangyi.classpp.ui.settings

import android.content.Context
import com.fangyi.classpp.data.preferences.UiPrefs
import com.fangyi.freshui.motion.Motion

/**
 * 液态拖拽与回弹的软硬程度（0 最硬 … 1 最软，默认 [Motion.LiquidSoftnessDefault] = 0.5
 * 标准手感）：SharedPreferences 单键存储（模式同 [MaterialPreferences]；apply 异步落盘，
 * UI 状态由调用方同步更新）。个性化页滑条逐档写入并即时落盘，经组合根部
 * [com.fangyi.freshui.motion.LocalLiquidSoftness] 下发给 FreshUI 液态拖拽组件。
 */
object LiquidSoftnessPreferences {
    private const val KEY_LIQUID_SOFTNESS = "liquid_softness"

    /** 可调区间：0 = 最硬、1 = 最软（0.5 为标准手感） */
    val Range = 0f..1f

    /** 读取软硬程度；无记录回退标准手感，脏数据钳回 [Range] */
    fun load(context: Context): Float =
        normalizeLiquidSoftness(
            UiPrefs.file(context).getFloat(KEY_LIQUID_SOFTNESS, Motion.LiquidSoftnessDefault),
        )

    /** 保存软硬程度（apply 异步落盘，不阻塞滑条拖动） */
    fun save(context: Context, softness: Float) {
        UiPrefs.file(context)
            .edit()
            .putFloat(KEY_LIQUID_SOFTNESS, normalizeLiquidSoftness(softness))
            .apply()
    }
}

/** 存储值 → 合法软硬值：钳入 [LiquidSoftnessPreferences.Range]，NaN 回退标准手感（load 与单测共用） */
internal fun normalizeLiquidSoftness(softness: Float): Float =
    if (softness.isNaN()) {
        Motion.LiquidSoftnessDefault
    } else {
        softness.coerceIn(
            LiquidSoftnessPreferences.Range.start,
            LiquidSoftnessPreferences.Range.endInclusive,
        )
    }
