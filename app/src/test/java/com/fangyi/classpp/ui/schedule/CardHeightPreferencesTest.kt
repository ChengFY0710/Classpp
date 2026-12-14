package com.fangyi.classpp.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 卡片高度偏好纯逻辑：旧版绝对 dp 行高换算成倍率的迁移口径与存储范围。
 */
class CardHeightPreferencesTest {

    @Test
    fun `legacy dp heights convert to two decimal scales`() {
        assertEquals(1f, CardHeightPreferences.legacyHeightToScale(150, 150f), 0.0001f)
        assertEquals(1.2f, CardHeightPreferences.legacyHeightToScale(180, 150f), 0.0001f)
        assertEquals(1.88f, CardHeightPreferences.legacyHeightToScale(300, 160f), 0.0001f)
        assertEquals(1f, CardHeightPreferences.legacyHeightToScale(160, 0f), 0.0001f)
    }

    @Test
    fun `storage range preserves legacy seven day maximum`() {
        // 旧版 7 天最高 300dp → 1.88 倍，必须落在存储范围与常规上限内，不被截断成 1.5
        val legacyMaxScale = CardHeightPreferences.legacyHeightToScale(300, 160f)
        assertTrue(legacyMaxScale in CardHeightPreferences.StorageRange)
        assertTrue(legacyMaxScale <= CardHeightPreferences.NominalMaxScale)
    }
}
