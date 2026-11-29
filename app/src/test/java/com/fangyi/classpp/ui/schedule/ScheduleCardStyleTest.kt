package com.fangyi.classpp.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

/** 课表样式偏好映射（存储名 ↔ 枚举）与选项文案的纯 JVM 用例 */
class ScheduleCardStyleTest {
    @Test
    fun `noRecordFallsBackToSimplePremium`() {
        assertEquals(ScheduleCardStyle.SimplePremium, scheduleCardStyleFromStorage(null))
    }

    @Test
    fun `unknownNameFallsBackToSimplePremium`() {
        assertEquals(ScheduleCardStyle.SimplePremium, scheduleCardStyleFromStorage("Vintage"))
        assertEquals(ScheduleCardStyle.SimplePremium, scheduleCardStyleFromStorage(""))
    }

    @Test
    fun `knownNamesRoundTrip`() {
        ScheduleCardStyle.entries.forEach { style ->
            assertEquals(style, scheduleCardStyleFromStorage(style.name))
        }
    }

    @Test
    fun `optionLabelResourcesAreDistinct`() {
        val labelResIds = ScheduleCardStyle.entries.map { it.labelRes }
        assertEquals(labelResIds.size, labelResIds.distinct().size)
    }
}
