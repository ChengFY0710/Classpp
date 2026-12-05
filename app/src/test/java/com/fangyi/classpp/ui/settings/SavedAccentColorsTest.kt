package com.fangyi.classpp.ui.settings

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

/** 已保存自定义主题色的行表编解码守卫：往返一致、坏行跳过、整体损坏回退空表 */
class SavedAccentColorsTest {

    @Test
    fun roundTripsNamedColors() {
        val colors = listOf(
            SavedAccentColor("海盐绿", Color(0xFF5AB949)),
            SavedAccentColor("Night blue", Color(0xFF204586)),
        )
        assertEquals(colors, decodeSavedAccentColors(encodeSavedAccentColors(colors)))
    }

    @Test
    fun malformedEntriesAreSkipped() {
        assertEquals(emptyList<SavedAccentColor>(), decodeSavedAccentColors(null))
        assertEquals(emptyList<SavedAccentColor>(), decodeSavedAccentColors(""))
        assertEquals(emptyList<SavedAccentColor>(), decodeSavedAccentColors("没有分隔符"))
        assertEquals(emptyList<SavedAccentColor>(), decodeSavedAccentColors("坏色值\u001Fzzzz"))
        assertEquals(emptyList<SavedAccentColor>(), decodeSavedAccentColors("\u001Fff0000"))

        val mixed = "好色\u001Fff5ab949\n坏行\n\n坏色\u001Fnot-hex"
        assertEquals(
            listOf(SavedAccentColor("好色", Color(0xFF5AB949))),
            decodeSavedAccentColors(mixed),
        )
    }

    @Test
    fun namesWithSeparatorsAreFlattened() {
        val encoded = encodeSavedAccentColors(
            listOf(SavedAccentColor("上\n下\u001F左", Color(0xFF5AB949))),
        )
        assertEquals(listOf("上 下 左"), decodeSavedAccentColors(encoded).map { it.name })
    }
}
