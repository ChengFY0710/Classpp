package com.fangyi.classpp.ui.schedule

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** 课程卡片圆角偏好（默认值/范围/钳制）的纯 JVM 用例 */
class CourseCardCornerTest {
    @Test
    fun `defaultRadiusSitsInsideSliderRange`() {
        // 默认值必须落在滑条范围内：吸附默认值的标记球按范围定位
        assertTrue(
            CourseCardCornerPreferences.DefaultRadius >= CourseCardCornerPreferences.Range.start &&
                CourseCardCornerPreferences.DefaultRadius <=
                CourseCardCornerPreferences.Range.endInclusive,
        )
    }

    @Test
    fun `defaultRadiusMatchesLegacyFixedCorner`() {
        // 接入滑条前课程卡固定 6dp：默认值必须与之一致，老用户升级无感
        assertEquals(6f, CourseCardCornerPreferences.DefaultRadius, 0f)
    }

    @Test
    fun `normalizeClampsIntoSliderRange`() {
        assertEquals(0f, normalizeCardCornerRadius(-3f), 0f)
        assertEquals(16f, normalizeCardCornerRadius(99f), 0f)
        assertEquals(8f, normalizeCardCornerRadius(8f), 0f)
    }
}
