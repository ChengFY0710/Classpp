package com.fangyi.classpp.ui.settings

import com.fangyi.freshui.theme.MaterialMode
import org.junit.Assert.assertEquals
import org.junit.Test

/** 材质偏好解析：新键优先，旧布尔键按 true → 玻璃、false → 普通迁移，都无记录时默认磨砂。 */
class MaterialPreferencesTest {

    @Test
    fun newKeyParsesEnumName() {
        MaterialMode.entries.forEach { mode ->
            assertEquals(mode, resolveMaterialMode(mode.name, legacyGlassStyle = null))
            assertEquals(mode, resolveMaterialMode(mode.name, legacyGlassStyle = mode != MaterialMode.Plain))
        }
    }

    @Test
    fun missingNewKeyFallsBackToLegacyBoolean() {
        assertEquals(MaterialMode.Glass, resolveMaterialMode(saved = null, legacyGlassStyle = true))
        assertEquals(MaterialMode.Plain, resolveMaterialMode(saved = null, legacyGlassStyle = false))
    }

    @Test
    fun unknownOrMissingValuesDefaultToFrosted() {
        assertEquals(MaterialMode.Frosted, resolveMaterialMode(saved = "Unknown", legacyGlassStyle = null))
        assertEquals(MaterialMode.Frosted, resolveMaterialMode(saved = null, legacyGlassStyle = null))
    }

    @Test
    fun unknownNewKeyStillHonorsLegacyOff() {
        assertEquals(MaterialMode.Plain, resolveMaterialMode(saved = "", legacyGlassStyle = false))
    }
}
