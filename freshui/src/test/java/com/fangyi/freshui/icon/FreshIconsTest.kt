package com.fangyi.freshui.icon

import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * 图标集守卫：FreshIcons 由 `tools/gen_fresh_icons.py` 生成，这里锁住生成结果的形态——
 * 成员数量、名字唯一，并在 JVM 上实例化全部 62 个图标（PathParser 会真实解析每段
 * pathData，畸形的路径在 CI 即失败）。增删图标时先改脚本再重跑生成。
 */
class FreshIconsTest {

    private val sourceFile = locateFreshIconsFile()

    @Test
    fun generatedFileIsDiscoverable() {
        assertTrue("未找到 FreshIcons.kt：${sourceFile.absolutePath}", sourceFile.isFile)
    }

    @Test
    fun generatedFileHasSixtyTwoUniqueMembers() {
        val members = Regex("""val (\w+): ImageVector by lazy""")
            .findAll(sourceFile.readText(Charsets.UTF_8))
            .map { it.groupValues[1] }
            .toList()
        assertEquals(
            "FreshIcons 成员数应为 62（库内 26 + 宿主自有 36），改数量先改 tools/gen_fresh_icons.py",
            62,
            members.size,
        )
        assertEquals("FreshIcons 成员名不得重复", members.size, members.toSet().size)
    }

    @Test
    fun everyIconParsesOnJvm() {
        val instance = FreshIcons::class.java.getField("INSTANCE").get(null)
        val icons = FreshIcons::class.java.declaredMethods
            .filter {
                it.parameterCount == 0 &&
                    it.name.matches(Regex("""get[A-Z]\w+""")) &&
                    it.returnType == ImageVector::class.java
            }
            .map { it.invoke(instance) as ImageVector }
        assertEquals("反射取到的图标数与成员数不一致", 62, icons.size)
        icons.forEach { icon ->
            assertTrue("${icon.name} 的 viewport 非法", icon.viewportWidth > 0f && icon.viewportHeight > 0f)
        }
    }

    @Test
    fun representativeIconsKeepSourceGeometry() {
        // 24dp / 24 viewport 的库内样本
        assertEquals(24f, FreshIcons.Pin.viewportWidth, 0f)
        // 20dp / 20 viewport 的宿主样本：默认尺寸随源，不强制 24
        assertEquals(20f, FreshIcons.Rename.viewportWidth, 0f)
        assertEquals(20.dp, FreshIcons.Rename.defaultWidth)
    }

    private fun locateFreshIconsFile(): File {
        val candidates = listOf(
            "src/main/java/com/fangyi/freshui/icon/FreshIcons.kt",
            "freshui/src/main/java/com/fangyi/freshui/icon/FreshIcons.kt",
            "../freshui/src/main/java/com/fangyi/freshui/icon/FreshIcons.kt",
        )
        return candidates.map(::File).firstOrNull { it.isFile } ?: File(candidates.first())
    }
}
