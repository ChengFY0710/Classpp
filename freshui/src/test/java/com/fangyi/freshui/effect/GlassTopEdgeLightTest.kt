package com.fangyi.freshui.effect

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 浮层顶缘光束的横向剖面 [sheetTopEdgeLightFalloff] 的守卫：
 *
 * - **两端必须是 0**：圆角处的横向位置随弧线下降而变小，浓度在这里归零，裁剪高度上那
 *   一截才不会是「亮线被切断」，圆角外也不会多出一条竖线；
 * - **平直顶边保持高浓度**：隐没段以内浓度贴住上限——2026-12-13 调宽的核心诉求
 *   （此前光在圆角之前就淡没了，走不到 36dp 的圆角上）；
 * - **圆角中段仍看得见**：段宽取顶角半径 2/3，弧走到一半还有三四成，读得出「沿圆角散下去」；
 * - **中心最亮且明显高于圆角起点**：剖面仍是「一束光」，不是一条等亮的边；
 * - **左右对称、无硬折线**：两端与中心导数都归零，加色叠在卡面上不会读出折线（Mach band）。
 */
class GlassTopEdgeLightTest {

    /** 390dp 卡宽 + 24dp 隐没段（= 36dp 顶角半径的 2/3），与 OverlaySheet 的默认参数一致 */
    private val fade = 24f / 390f

    private fun falloff(t: Float, fadeRatio: Float = fade) =
        sheetTopEdgeLightFalloff(t, fadeRatio)

    @Test
    fun bothEndsVanish() {
        assertEquals(0f, falloff(0f), 1e-5f)
        assertEquals(0f, falloff(1f), 1e-5f)
        // 越界输入被钳住，调用点不必自己防
        assertEquals(0f, falloff(-3f), 1e-5f)
        assertEquals(0f, falloff(9f), 1e-5f)
        assertEquals(1f, falloff(0.5f), 1e-5f)
    }

    @Test
    fun centerIsTheBrightestPoint() {
        assertEquals(1f, falloff(0.5f), 1e-5f)
        assertTrue(falloff(0.5f) > falloff(0.5f - fade))
        assertTrue(falloff(0.5f) > falloff(fade))
    }

    /** 平直顶边（隐没段以内）浓度保持在四成以上：整条顶边都有光，圆角起点也是亮的。 */
    @Test
    fun straightTopStaysLitUpToTheCorner() {
        assertTrue("圆角起点应仍有至少四成光：${falloff(fade)}", falloff(fade) >= 0.4f)
        assertTrue("圆角起点应仍有至少四成光：${falloff(1f - fade)}", falloff(1f - fade) >= 0.4f)
        // 圆角弧走到一半（x ≈ 0.29R ≈ 10dp，落在隐没段中段）：仍可见，不是「亮一下就没了」
        assertTrue("圆角中段应仍看得见：${falloff(fade / 2f)}", falloff(fade / 2f) > 0.15f)
    }

    /** 剖面按顶边中线镜像。 */
    @Test
    fun profileIsMirroredAboutTheCenter() {
        for (step in 0..50) {
            val t = step / 50f
            assertEquals(
                "t=$t 与 1−t 应等亮",
                falloff(t),
                falloff(1f - t),
                1e-5f,
            )
        }
    }

    /** 从两端往中心单调变亮，且没有跳变（隐没段斜率最大，按它定上限）。 */
    @Test
    fun profileGrowsSmoothlyTowardsTheCenter() {
        val samples = (0..300).map { step -> falloff(step / 300f) }
        // 前半段（t: 0 → 0.5）一路变亮，后半段由镜像测试兜住
        samples.subList(0, 151).zipWithNext { left, right ->
            assertTrue("应向中心单调变亮：$left → $right", right >= left - 1e-6f)
            assertTrue("剖面跳变：$left → $right", right - left <= 0.04f)
        }
        assertEquals(0f, samples.first(), 1e-5f)
        assertEquals(1f, samples[150], 1e-5f)
        assertEquals(0f, samples.last(), 1e-5f)
    }

    /**
     * 中心一带是平顶：`t` 在 0.4–0.6 内仍保留九成以上浓度，
     * 读作「一束光」而不是一根针尖。
     */
    @Test
    fun centerKeepsAPlateau() {
        assertTrue(falloff(0.4f) > 0.9f)
        assertTrue(falloff(0.6f) > 0.9f)
        assertTrue(falloff(0.3f) < falloff(0.4f))
    }

    /**
     * 隐没段越窄，同一位置越亮（斜坡更陡）——但更早贴到 0，圆角末端会读出断口。
     * 这条把「段宽」这个参数的方向钉死，也解释了默认值为什么取半径 2/3 而不是更窄。
     */
    @Test
    fun narrowerFadeSegmentRampsHarder() {
        val wide = falloff(fade / 2f, fade)
        val narrow = falloff(fade / 2f, fade / 4f)
        assertTrue("段窄时同一位置更亮：$narrow vs $wide", narrow > wide)
        // 段窄到 1/4 时，隐没段终点以外几乎没有光（= 圆角只亮开头一小段）
        assertTrue(falloff(fade / 4f, fade / 4f) < 0.55f)
    }
}
