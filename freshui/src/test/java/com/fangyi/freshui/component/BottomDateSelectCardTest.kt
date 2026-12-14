package com.fangyi.freshui.component

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 日期滚轮「日」轮天数换算的 JVM 单测：
 * - [monthLength] 按真实年份判闰年（含世纪平年）；
 * - [monthLengthAt] 把年份轮下标换算回真实年份，不能把 0 起下标直接当年份喂给闰年判断。
 */
class BottomDateSelectCardTest {

    @Test
    fun monthLengthCoversAllMonthKinds() {
        assertEquals(31, monthLength(2026, 1))
        assertEquals(28, monthLength(2026, 2))
        assertEquals(31, monthLength(2026, 3))
        assertEquals(30, monthLength(2026, 4))
        assertEquals(30, monthLength(2026, 9))
        assertEquals(31, monthLength(2026, 12))
    }

    @Test
    fun leapFebruaryGets29Days() {
        assertEquals(29, monthLength(2028, 2))
        assertEquals(29, monthLength(2000, 2))
        // 世纪平年不是闰年
        assertEquals(28, monthLength(2100, 2))
    }

    @Test
    fun yearWheelIndexResolvesRealYearForLeapCheck() {
        val range = 2025..2036
        // 下标 3 = 2028（闰年）：2 月 29 天
        assertEquals(29, monthLengthAt(range, yearIndex = 3, monthIndex = 1))
        // 下标 2 = 2027（平年）：2 月 28 天
        assertEquals(28, monthLengthAt(range, yearIndex = 2, monthIndex = 1))
    }

    @Test
    fun wheelIndexZeroBasedIsNotTreatedAsYear() {
        // 回归：曾把年份轮下标 2 直接当年份（公元 2 年非闰年）判成 28 天，
        // 实际该下标在 2026 起的区间里是 2028 年，闰年 2 月应为 29 天
        val range = 2026..2036
        assertEquals(29, monthLengthAt(range, yearIndex = 2, monthIndex = 1))
    }
}
