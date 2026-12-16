package com.fangyi.classpp.ui.settings

import com.fangyi.freshui.motion.Motion
import org.junit.Assert.assertEquals
import org.junit.Test

/** 液态软硬偏好的存储值归一化：越界钳到 0..1、NaN 回退标准手感。 */
class LiquidSoftnessPreferencesTest {

    @Test
    fun valuesInsideRangePassThrough() {
        assertEquals(0f, normalizeLiquidSoftness(0f), 0f)
        assertEquals(0.5f, normalizeLiquidSoftness(0.5f), 0f)
        assertEquals(1f, normalizeLiquidSoftness(1f), 0f)
        assertEquals(0.73f, normalizeLiquidSoftness(0.73f), 0f)
    }

    @Test
    fun outOfRangeValuesClampToEndpoints() {
        assertEquals(0f, normalizeLiquidSoftness(-0.4f), 0f)
        assertEquals(1f, normalizeLiquidSoftness(2.5f), 0f)
    }

    @Test
    fun nanFallsBackToStandardSoftness() {
        assertEquals(Motion.LiquidSoftnessDefault, normalizeLiquidSoftness(Float.NaN), 0f)
    }
}
