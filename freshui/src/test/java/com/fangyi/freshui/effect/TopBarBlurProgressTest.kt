package com.fangyi.freshui.effect

import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 顶栏渐进模糊进度（纯 JVM）：内容还没进入顶栏（有效位移 <= 0）时为 0，
 * 进入后按 Hermite smoothstep 在渐显距离内从 0 到 1，回滚对称消失。
 */
class TopBarBlurProgressTest {

    private val fadePx = 24f

    private fun progress(enteredPx: Float): Float = topBarBlurProgress(enteredPx, fadePx)

    @Test
    fun hiddenUntilContentEntersTopBar() {
        assertEquals(0f, progress(-10f), 0f)
        assertEquals(0f, progress(0f), 0f)
    }

    @Test
    fun smoothstepMidpointIsHalf() {
        assertEquals(0.5f, progress(12f), 1e-4f)
    }

    @Test
    fun fullyVisibleAtFadeDistanceAndBeyond() {
        assertEquals(1f, progress(24f), 0f)
        assertEquals(1f, progress(500f), 0f)
    }

    @Test
    fun monotonicWithoutJumps() {
        var previous = progress(0f)
        for (step in 1..24) {
            val next = progress(step.toFloat())
            assertEquals("进度应单调不减：step=$step", true, next >= previous)
            // smoothstep 最大斜率 1.5 / 渐显距离，逐 px 增量不超过 1.5 / 24
            assertEquals(
                "相邻像素不应跳变：step=$step",
                true,
                next - previous <= 1.5f / fadePx + 1e-5f,
            )
            previous = next
        }
    }

    @Test
    fun nonPositiveFadeDistanceBecomesStep() {
        assertEquals(0f, topBarBlurProgress(0f, 0f), 0f)
        assertEquals(1f, topBarBlurProgress(1f, 0f), 0f)
        assertEquals(1f, topBarBlurProgress(1f, -5f), 0f)
    }
}
