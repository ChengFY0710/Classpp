package com.fangyi.classpp.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 预模糊纹理磁盘缓存的纯 JVM 用例：锁定缓存键的「同设置同键、异设置异键」语义
 * （键一变即冷启动重新烘焙）与文件名的安全性。
 */
class ScheduleBackgroundBlurCacheTest {

    private fun key(
        sourceId: String = "f|/data/bg.jpg|1024|1700000000000",
        blur: Float = 0.1f,
        width: Int = 1080,
        height: Int = 2400,
        density: Float = 3f,
        version: Int = BlurCacheVersion,
    ) = blurCacheKey(sourceId, blur, width, height, density, version)

    @Test
    fun `sameInputsProduceSameKey`() {
        assertEquals(key(), key())
    }

    @Test
    fun `blurIsQuantizedToSliderStep`() {
        // 滑条步进 1%：同一格内的浮点噪声不应让缓存失效，相邻两格必须换键
        assertEquals(key(blur = 0.101f), key(blur = 0.104f))
        assertNotEquals(key(blur = 0.1f), key(blur = 0.11f))
        assertNotEquals(key(blur = 0.1f), key(blur = 0.2f))
    }

    @Test
    fun `blurIsClampedToRange`() {
        // 越界值钳到 0–1，与边界键一致
        assertEquals(key(blur = 0f), key(blur = -0.5f))
        assertEquals(key(blur = 1f), key(blur = 2f))
    }

    @Test
    fun `sourceScreenDensityAndVersionAllChangeKey`() {
        val base = key()
        assertNotEquals(base, key(sourceId = "f|/data/other.jpg|1024|1700000000000"))
        // 同名换内容：大小/修改时间变了就是另一张图
        assertNotEquals(base, key(sourceId = "f|/data/bg.jpg|2048|1700000000000"))
        assertNotEquals(base, key(sourceId = "f|/data/bg.jpg|1024|1700000000001"))
        assertNotEquals(base, key(width = 1200))
        assertNotEquals(base, key(height = 2000))
        assertNotEquals(base, key(density = 2f))
        assertNotEquals(base, key(version = BlurCacheVersion + 1))
    }

    @Test
    fun `fileNameIsSafeAndDeterministic`() {
        val name = blurCacheFileName(key(), "card")
        assertEquals(name, blurCacheFileName(key(), "card"))
        assertTrue(name.endsWith("-card.webp"))
        // SHA-1 十六进制 + 后缀：无路径分隔符，可直接落盘
        val body = name.removeSuffix("-card.webp")
        assertEquals(40, body.length)
        assertTrue(body.all { it in '0'..'9' || it in 'a'..'f' })
    }

    @Test
    fun `tiersAndKeysGetDistinctFileNames`() {
        val background = blurCacheFileName(key(), "bg")
        val card = blurCacheFileName(key(), "card")
        assertNotEquals(background, card)
        assertTrue(background.endsWith("-bg.webp"))
        // 不同键几乎不可能撞名（SHA-1 前 160 位）
        assertNotEquals(card, blurCacheFileName(key(blur = 0.2f), "card"))
    }
}
