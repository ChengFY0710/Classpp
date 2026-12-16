package com.fangyi.freshui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

/** 三态材质的 API 31+ 门控：玻璃 / 磨砂在低版本都降级为普通材质。 */
class MaterialModeTest {

    @Test
    fun api31AndAboveKeepsSelectedMode() {
        for (mode in MaterialMode.entries) {
            assertEquals(mode, effectiveMaterialMode(mode, sdkInt = 31))
            assertEquals(mode, effectiveMaterialMode(mode, sdkInt = 36))
        }
    }

    @Test
    fun belowApi31FallsBackToPlain() {
        assertEquals(MaterialMode.Plain, effectiveMaterialMode(MaterialMode.Glass, sdkInt = 30))
        assertEquals(MaterialMode.Plain, effectiveMaterialMode(MaterialMode.Frosted, sdkInt = 30))
        assertEquals(MaterialMode.Plain, effectiveMaterialMode(MaterialMode.Plain, sdkInt = 24))
    }
}
