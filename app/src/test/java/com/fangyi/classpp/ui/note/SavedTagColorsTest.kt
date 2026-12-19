package com.fangyi.classpp.ui.note

import org.junit.Assert.assertEquals
import org.junit.Test

/** 已保存自定义标签色的行表编解码守卫：往返一致、坏行跳过、整体损坏回退空表 */
class SavedTagColorsTest {

    @Test
    fun roundTripsNamedColors() {
        val colors = listOf(
            SavedTagColor("薄荷绿", 0xFF5AB949L),
            SavedTagColor("Night blue", 0xFF204586L),
        )
        assertEquals(colors, decodeSavedTagColors(encodeSavedTagColors(colors)))
    }

    @Test
    fun malformedEntriesAreSkipped() {
        assertEquals(emptyList<SavedTagColor>(), decodeSavedTagColors(null))
        assertEquals(emptyList<SavedTagColor>(), decodeSavedTagColors(""))
        assertEquals(emptyList<SavedTagColor>(), decodeSavedTagColors("没有分隔符"))
        assertEquals(emptyList<SavedTagColor>(), decodeSavedTagColors("坏色值\u001Fzzzz"))
        assertEquals(emptyList<SavedTagColor>(), decodeSavedTagColors("\u001Fff0000"))

        val mixed = "好色\u001Fff5ab949\n坏行\n\n坏色\u001Fnot-hex"
        assertEquals(
            listOf(SavedTagColor("好色", 0xFF5AB949L)),
            decodeSavedTagColors(mixed),
        )
    }

    @Test
    fun namesWithSeparatorsAreFlattened() {
        val encoded = encodeSavedTagColors(
            listOf(SavedTagColor("上\n下\u001F左", 0xFF5AB949L)),
        )
        assertEquals(listOf("上 下 左"), decodeSavedTagColors(encoded).map { it.name })
    }

    @Test
    fun alphaIsForcedOpaque() {
        val decoded = decodeSavedTagColors("半透明\u001F005AB949")
        assertEquals(listOf(SavedTagColor("半透明", 0xFF5AB949L)), decoded)
    }
}
