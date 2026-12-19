package com.fangyi.classpp.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Test

/** 已保存自定义课程色的行表编解码守卫：往返一致、坏行跳过、整体损坏回退空表 */
class SavedCourseColorsTest {

    @Test
    fun roundTripsNamedColors() {
        val colors = listOf(
            SavedCourseColor("海盐绿", 0xFF5AB949L),
            SavedCourseColor("Night blue", 0xFF204586L),
        )
        assertEquals(colors, decodeSavedCourseColors(encodeSavedCourseColors(colors)))
    }

    @Test
    fun malformedEntriesAreSkipped() {
        assertEquals(emptyList<SavedCourseColor>(), decodeSavedCourseColors(null))
        assertEquals(emptyList<SavedCourseColor>(), decodeSavedCourseColors(""))
        assertEquals(emptyList<SavedCourseColor>(), decodeSavedCourseColors("没有分隔符"))
        assertEquals(emptyList<SavedCourseColor>(), decodeSavedCourseColors("坏色值\u001Fzzzz"))
        assertEquals(emptyList<SavedCourseColor>(), decodeSavedCourseColors("\u001Fff0000"))

        val mixed = "好色\u001Fff5ab949\n坏行\n\n坏色\u001Fnot-hex"
        assertEquals(
            listOf(SavedCourseColor("好色", 0xFF5AB949L)),
            decodeSavedCourseColors(mixed),
        )
    }

    @Test
    fun namesWithSeparatorsAreFlattened() {
        val encoded = encodeSavedCourseColors(
            listOf(SavedCourseColor("上\n下\u001F左", 0xFF5AB949L)),
        )
        assertEquals(listOf("上 下 左"), decodeSavedCourseColors(encoded).map { it.name })
    }

    @Test
    fun alphaIsForcedOpaque() {
        val decoded = decodeSavedCourseColors("半透明\u001F005AB949")
        assertEquals(listOf(SavedCourseColor("半透明", 0xFF5AB949L)), decoded)
    }
}
