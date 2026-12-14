package com.fangyi.classpp.ui.schedule

import com.fangyi.classpp.data.model.CourseAdjustment
import com.fangyi.classpp.data.model.CourseColor
import com.fangyi.classpp.data.model.CourseEntry
import com.fangyi.classpp.data.model.WeekPattern
import com.fangyi.classpp.data.model.occupiedSlotIds
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卡片高度倍率区间 [cardHeightBounds]：
 * - 下限 = 参考节（有课节次最长节）刚好触及行高下限的倍率，向上取整到 0.01；
 * - 常规上限 2.0；参考节极短导致下限超过常规上限时自适应上抬，区间不塌缩；
 * - 短节由行高下限单行钳制，不再反向抬高全局下限。
 */
class CardHeightBoundsTest {

    @Test
    fun `100 minute periods use the base row threshold`() {
        assertEquals(0.41f, cardHeightBounds(100, 5, 1f, showTeacher = true).minScale, 0.0001f)
        assertEquals(0.39f, cardHeightBounds(100, 7, 1f, showTeacher = true).minScale, 0.0001f)
        assertEquals(0.30f, cardHeightBounds(100, 5, 1f, showTeacher = false).minScale, 0.0001f)
        assertEquals(0.28f, cardHeightBounds(100, 7, 1f, showTeacher = false).minScale, 0.0001f)
    }

    @Test
    fun `normal schedules use the nominal upper bound`() {
        val cases = listOf(
            cardHeightBounds(100, 5, 1f, showTeacher = true),
            cardHeightBounds(100, 7, 1f, showTeacher = false),
            cardHeightBounds(45, 5, 1f, showTeacher = true),
            cardHeightBounds(30, 5, 1f, showTeacher = true),
        )
        for (bounds in cases) {
            assertEquals(CardHeightPreferences.NominalMaxScale, bounds.maxScale, 0.0001f)
        }
        assertEquals(2f, CardHeightPreferences.NominalMaxScale, 0.0001f)
    }

    @Test
    fun `shorter reference periods need a higher minimum scale`() {
        assertEquals(0.91f, cardHeightBounds(45, 5, 1f, showTeacher = true).minScale, 0.0001f)
        assertEquals(0.85f, cardHeightBounds(45, 7, 1f, showTeacher = true).minScale, 0.0001f)
        assertEquals(1.36f, cardHeightBounds(30, 5, 1f, showTeacher = true).minScale, 0.0001f)
        assertEquals(1.28f, cardHeightBounds(30, 7, 1f, showTeacher = true).minScale, 0.0001f)
        assertEquals(0.66f, cardHeightBounds(45, 5, 1f, showTeacher = false).minScale, 0.0001f)
    }

    @Test
    fun `ultra short schedules lift the upper bound so range never collapses`() {
        val fiveDay20 = cardHeightBounds(20, 5, 1f, showTeacher = true)
        assertEquals(2.04f, fiveDay20.minScale, 0.0001f)
        assertEquals(2.54f, fiveDay20.maxScale, 0.0001f)
        assertTrue(fiveDay20.maxScale > fiveDay20.minScale)

        val sevenDay20 = cardHeightBounds(20, 7, 1f, showTeacher = true)
        assertEquals(1.91f, sevenDay20.minScale, 0.0001f)
        assertEquals(2.41f, sevenDay20.maxScale, 0.0001f)

        val fiveDay10 = cardHeightBounds(10, 5, 1f, showTeacher = true)
        assertEquals(4.07f, fiveDay10.minScale, 0.0001f)
        assertEquals(4.57f, fiveDay10.maxScale, 0.0001f)
        assertEquals(3.82f, cardHeightBounds(10, 7, 1f, showTeacher = true).minScale, 0.0001f)
    }

    @Test
    fun `minimum scale follows font scale`() {
        assertEquals(0.51f, cardHeightBounds(100, 5, 1.3f, showTeacher = true).minScale, 0.0001f)
        assertEquals(0.48f, cardHeightBounds(100, 7, 1.3f, showTeacher = true).minScale, 0.0001f)
        assertEquals(0.36f, cardHeightBounds(100, 5, 1.3f, showTeacher = false).minScale, 0.0001f)
        assertEquals(0.34f, cardHeightBounds(100, 7, 1.3f, showTeacher = false).minScale, 0.0001f)
    }

    @Test
    fun `grid line toggle lowers the floor by one dp worth of scale`() {
        assertEquals(
            0.40f,
            cardHeightBounds(100, 5, 1f, showTeacher = true, showGridLines = false).minScale,
            0.0001f,
        )
        assertEquals(
            0.38f,
            cardHeightBounds(100, 7, 1f, showTeacher = true, showGridLines = false).minScale,
            0.0001f,
        )
        assertEquals(
            0.29f,
            cardHeightBounds(100, 5, 1f, showTeacher = false, showGridLines = false).minScale,
            0.0001f,
        )
        assertEquals(
            0.27f,
            cardHeightBounds(100, 7, 1f, showTeacher = false, showGridLines = false).minScale,
            0.0001f,
        )
    }

    @Test
    fun `lower bound is clamped to the storage range`() {
        // 600 分钟超长节所需倍率低于存储下限 0.1
        val bounds = cardHeightBounds(600, 5, 1f, showTeacher = false)
        assertEquals(CardHeightPreferences.StorageRange.start, bounds.minScale, 0.0001f)
        assertEquals(CardHeightPreferences.NominalMaxScale, bounds.maxScale, 0.0001f)
        assertTrue(bounds.minScale in CardHeightPreferences.StorageRange)
        assertTrue(bounds.maxScale in CardHeightPreferences.StorageRange)
    }

    @Test
    fun `bounds clamp stored values for both slider and grid`() {
        val bounds = cardHeightBounds(20, 5, 1f, showTeacher = true)
        assertEquals(bounds.minScale, bounds.clamp(0.5f), 0.0001f)
        assertEquals(bounds.maxScale, bounds.clamp(9f), 0.0001f)
        assertEquals(2.2f, bounds.clamp(2.2f), 0.0001f)
    }

    @Test
    fun `reference row at lower bound does not clamp`() {
        val cases = listOf(
            Triple(100, 5, true),
            Triple(100, 7, false),
            Triple(45, 5, true),
            Triple(30, 7, true),
            Triple(20, 5, true),
            Triple(20, 7, false),
            Triple(10, 5, true),
        )
        for ((duration, days, teacher) in cases) {
            for (fontScale in listOf(1f, 1.3f)) {
                for (gridLines in listOf(true, false)) {
                    val floor = minCardRowHeight(teacher, fontScale, gridLines)
                    val bounds = cardHeightBounds(duration, days, fontScale, teacher, gridLines)
                    val base = gridRowHeight(days).value * duration / BaseSlotMinutes
                    val rawRow = base * bounds.minScale
                    assertTrue(
                        "duration=$duration days=$days font=$fontScale teacher=$teacher " +
                            "grid=$gridLines min=${bounds.minScale} raw=$rawRow floor=${floor.value}",
                        rawRow >= floor.value - 0.001f,
                    )
                    assertTrue(
                        "下限向上取整幅度应小于 0.01 倍基准行高：raw=$rawRow floor=${floor.value}",
                        rawRow - floor.value <= base * 0.01f + 0.001f,
                    )
                }
            }
        }
    }

    @Test
    fun `short rows clamp independently while reference row keeps scaling`() {
        // 混合 100 / 20 分钟课表：参考节 = 100 分钟，下限 41%，不再被 20 分钟短节顶到 150%
        val bounds = cardHeightBounds(100, 5, 1f, showTeacher = true)
        assertEquals(0.41f, bounds.minScale, 0.0001f)
        assertEquals(2f, bounds.maxScale, 0.0001f)
        val floor = minCardRowHeight(showTeacher = true, fontScale = 1f)
        val longRow = slotRowHeight(100, 5, bounds.minScale, floor)
        val shortRow = slotRowHeight(20, 5, bounds.minScale, floor)
        assertTrue(longRow > floor)
        assertEquals(floor.value, shortRow.value, 0.001f)
    }

    @Test
    fun `uniform short schedule stays adjustable at the lifted bounds`() {
        val bounds = cardHeightBounds(20, 5, 1f, showTeacher = true)
        val floor = minCardRowHeight(showTeacher = true, fontScale = 1f)
        val rowAtMin = slotRowHeight(20, 5, bounds.minScale, floor)
        assertEquals(61.2f, rowAtMin.value, 0.05f)
        assertTrue(slotRowHeight(20, 5, bounds.maxScale, floor) > rowAtMin)
    }

    @Test
    fun `reference duration uses longest occupied slot and ignores empty slots`() {
        val slots = listOf(
            TimeSlot(1, "8:00", "9:40"),
            TimeSlot(2, "10:05", "10:50"),
            TimeSlot(3, "11:20", "13:00"),
        )
        // 无占用回退全部节次最长值
        assertEquals(100, slots.referenceDurationMinutes(emptySet()))
        // 只在 45 分钟节有课：空着的 100 分钟节不参与
        assertEquals(45, slots.referenceDurationMinutes(setOf(2)))
        // 多节占用取最长
        assertEquals(100, slots.referenceDurationMinutes(setOf(1, 2)))
        // 占用集合无匹配节次时回退
        assertEquals(100, slots.referenceDurationMinutes(setOf(99)))
        assertEquals(100, emptyList<TimeSlot>().referenceDurationMinutes(emptySet()))
    }

    @Test
    fun `occupied slot ids include spans and adjustment targets`() {
        val courses = listOf(
            CourseEntry(
                id = "c1",
                name = "微积分",
                teacher = "老师",
                location = "@学武楼 101",
                dayOfWeek = 1,
                startSlot = 2,
                span = 2,
                weeks = WeekPattern.everyWeek(16),
                color = CourseColor.Blue,
            ),
        )
        val adjustments = listOf(
            CourseAdjustment(
                id = "a1",
                courseId = "c1",
                fromWeek = 1,
                toWeek = 2,
                toDayOfWeek = 3,
                toStartSlot = 4,
                toSpan = 2,
            ),
        )
        assertEquals(setOf(2, 3, 4, 5), occupiedSlotIds(courses, adjustments))
        assertEquals(setOf(2, 3), occupiedSlotIds(courses))
    }
}
