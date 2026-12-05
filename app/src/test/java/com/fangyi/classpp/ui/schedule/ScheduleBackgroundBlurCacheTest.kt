package com.fangyi.classpp.ui.schedule

import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

    @Test
    fun `entryKeyMatchesLegacyKeyComputation`() {
        // 缓存条目是落盘元数据与键的唯一口径：键必须与旧 blurCacheKey 完全一致
        val entry = blurCacheEntry(
            sourceId = "f|/data/bg.jpg|1024|1700000000000",
            blurFraction = 0.1f,
            screenSize = IntSize(1080, 2400),
            density = 3f,
        )
        assertEquals(key(), entry.key)
        assertEquals(10, entry.blurPercent)
        assertEquals(300, entry.densityPercent)
    }

    @Test
    fun `entryQuantizesBlurAndDensity`() {
        // 1% 量化：同格浮点噪声得到同一键/百分比，相邻格必须不同
        val a = blurCacheEntry("src", 0.101f, IntSize(1080, 2400), 2.751f)
        val b = blurCacheEntry("src", 0.104f, IntSize(1080, 2400), 2.754f)
        assertEquals(a.key, b.key)
        assertEquals(10, a.blurPercent)
        assertEquals(275, a.densityPercent)
        assertNotEquals(a.blurPercent, blurCacheEntry("src", 0.11f, IntSize(1080, 2400), 2.75f).blurPercent)
    }

    @Test
    fun `metaTextRoundTrips`() {
        val entry = blurCacheEntry(
            sourceId = "f|/data/some|dir/bg.jpg|1024|1700000000000",
            blurFraction = 0.1f,
            screenSize = IntSize(1080, 2400),
            density = 3f,
        )
        val meta = parseBlurCacheMeta(blurCacheMetaText(entry))
        assertNotNull(meta)
        meta!!
        assertEquals(entry.version, meta.version)
        assertEquals(entry.blurPercent, meta.blurPercent)
        assertEquals(entry.screenSize, meta.screenSize)
        assertEquals(entry.densityPercent, meta.densityPercent)
        // 图源标识自带 `|`（文件键），必须原样还原、不与键的分隔符混淆
        assertEquals(entry.sourceId, meta.sourceId)
        assertEquals(entry.key, meta.key)
    }

    @Test
    fun `metaParsingRejectsMalformedText`() {
        assertNull(parseBlurCacheMeta(""))
        assertNull(parseBlurCacheMeta("2\n10\n1080\n2400"))
        assertNull(parseBlurCacheMeta("2\nnotanumber\n1080\n2400\n300\nsrc\nkey"))
        assertNull(parseBlurCacheMeta("2\n10\n0\n2400\n300\nsrc\nkey"))
        assertNull(parseBlurCacheMeta("2\n101\n1080\n2400\n300\nsrc\nkey"))
        assertNull(parseBlurCacheMeta("2\n10\n1080\n2400\n300\nsrc"))
    }
}
