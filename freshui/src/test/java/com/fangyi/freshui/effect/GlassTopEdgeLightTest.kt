package com.fangyi.freshui.effect

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 浮层顶缘光束剖面的守卫：
 *
 * 横向 [sheetTopEdgeLightFalloff]：
 * - **两端必须是 0**：圆角处的横向位置随弧线下降而变小，浓度在这里归零，裁剪高度上那
 *   一截才不会是「亮线被切断」，圆角外也不会多出一条竖线；
 * - **平直顶边保持高浓度**：隐没段以内浓度贴住上限——2026-12-13 调宽的核心诉求
 *   （此前光在圆角之前就淡没了，走不到 36dp 的圆角上）；
 * - **圆角中段仍看得见**：段宽取顶角半径 1/3，圆角弧线从顶边往下保持接近谷底亮度，
 *   中段仍有近三成，读得出「沿圆角散下去」；
 * - **中心最亮且明显高于圆角起点**：剖面仍是「一束光」，不是一条等亮的边；
 * - **左右对称、无硬折线**：两端与中心导数都归零，加色叠在卡面上不会读出折线（Mach band）。
 *
 * 纵向 [sheetTopEdgeLightVerticalFalloff]：
 * - **卡缘峰值 1、28dp 归零**，越界输入被钳住；
 * - **与旧五层累计档位基本一致**（1 / 3 / 7 / 15dp 处 ≈ 0.50 / 0.24 / 0.10 / 0.03）；
 * - **单调递减、逐段连续**：相邻采样点的变化没有断崖，不再出现层间硬跳的阶梯。
 */
class GlassTopEdgeLightTest {

    /** 390dp 卡宽 + 12dp 隐没段（= 36dp 顶角半径的 1/3），与 OverlaySheet 的默认参数一致 */
    private val fade = 12f / 390f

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
        // 圆角弧中段（x = 隐没段一半 = 6dp，距顶边约 16dp）：仍保留近三成亮度，不是「亮一下就没了」
        assertTrue("圆角中段应仍看得见：${falloff(fade / 2f)}", falloff(fade / 2f) > 0.25f)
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

    /** 从两端往中心单调变亮，且没有跳变（smoothstep 的最大斜率为 1.5 / 隐没段宽）。 */
    @Test
    fun profileGrowsSmoothlyTowardsTheCenter() {
        val samples = (0..300).map { step -> falloff(step / 300f) }
        val maxJump = 1.5f / fade / 300f
        // 前半段（t: 0 → 0.5）一路变亮，后半段由镜像测试兜住
        samples.subList(0, 151).zipWithNext { left, right ->
            assertTrue("应向中心单调变亮：$left → $right", right >= left - 1e-6f)
            assertTrue("剖面跳变：$left → $right", right - left <= maxJump)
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
     * 隐没段越窄，同一位置越亮（斜坡更陡）——默认取半径 1/3：够小让圆角整体接近谷底亮度，
     * 又保留横向渐隐到 0、沿圆角散尽的过渡。
     */
    @Test
    fun narrowerFadeSegmentRampsHarder() {
        val wide = falloff(fade / 2f, fade)
        val narrow = falloff(fade / 2f, fade / 4f)
        assertTrue("段窄时同一位置更亮：$narrow vs $wide", narrow > wide)
        // 段窄到 1/4 时，隐没段终点以外只剩谷底一档（≈ 0.58），不再有额外边缘衰减
        assertTrue(falloff(fade / 4f, fade / 4f) < 0.60f)
    }

    // ——— 纵向剖面 ———

    private val maxDepth = 28f

    private fun vertical(depth: Float) = sheetTopEdgeLightVerticalFalloff(depth, maxDepth)

    @Test
    fun verticalPeakAtEdgeAndZeroAtMaxDepth() {
        assertEquals(1f, vertical(0f), 1e-5f)
        assertEquals(0f, vertical(maxDepth), 1e-5f)
        // 越界输入被钳住，调用点不必自己防
        assertEquals(1f, vertical(-4f), 1e-5f)
        assertEquals(0f, vertical(99f), 1e-5f)
        assertEquals(0f, sheetTopEdgeLightVerticalFalloff(1f, 0f), 1e-5f)
    }

    /** 与旧五层描边的累计档位基本一致：连亮线手感与软晕宽度都保留，只去掉层间硬跳。 */
    @Test
    fun verticalMatchesLegacyCumulativeBands() {
        assertEquals("1dp 处应约为旧 0.5 档", 0.50f, vertical(1f), 0.02f)
        assertEquals("3dp 处应约为旧 0.24 档", 0.24f, vertical(3f), 0.02f)
        assertEquals("7dp 处应约为旧 0.10 档", 0.10f, vertical(7f), 0.02f)
        assertEquals("15dp 处应约为旧 0.035 档", 0.035f, vertical(15f), 0.015f)
    }

    /**
     * 单调递减且无断崖：以 0.05dp 为步长采样，相邻变化不超过卡缘最大斜率（1 / dp），
     * 相邻变化之差（二阶差分）同样平稳——旧五层描边在 1dp 处一档就跳 0.5，这里不再是阶梯。
     */
    @Test
    fun verticalDecaysMonotonicallyWithoutCliffs() {
        val samples = (0..560).map { index -> vertical(index * 0.05f) }
        val drops = samples.zipWithNext { near, far ->
            assertTrue("应向卡内单调衰减：$near → $far", far <= near + 1e-6f)
            assertTrue("相邻采样跳变过大：$near → $far", near - far <= 0.05f)
            near - far
        }
        drops.zipWithNext { left, right ->
            assertTrue("剖面出现折线（阶梯残留）：$left → $right", kotlin.math.abs(right - left) <= 0.01f)
        }
    }

    // ——— 加色余量换算（顶缘光束与卡片四周边光共用） ———

    @Test
    fun headroomAlphaAdaptsToCardFace() {
        // 浅色卡面（近白）余量极小：压到下限 0.08
        val lightFace = edgeLightHeadroomAlpha(Color(0xFFF2F4F6), 0.70f)
        assertEquals(0.70f * 0.08f, lightFace, 1e-4f)
        // 深色卡面几乎全余量：放到上限 0.85
        val darkFace = edgeLightHeadroomAlpha(Color(0xFF0B0C0F), 0.70f)
        assertEquals(0.70f * 0.85f, darkFace, 1e-4f)
        // 中间灰卡面按余量线性放大（不触上下限）：约 0.70 × (0.498 × 1.6) ≈ 0.558
        val midFace = edgeLightHeadroomAlpha(Color(128, 128, 128), 0.70f)
        assertEquals(0.558f, midFace, 1e-3f)
        assertTrue("中间灰应在深浅之间：$lightFace / $midFace / $darkFace",
            midFace > lightFace && midFace < darkFace)
        // lightAlpha <= 0 不画
        assertEquals(0f, edgeLightHeadroomAlpha(Color.Black, 0f), 1e-6f)
    }
}
