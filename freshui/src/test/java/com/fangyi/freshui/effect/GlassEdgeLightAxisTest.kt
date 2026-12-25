package com.fangyi.freshui.effect

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 指尖高光的三条纯数学（[glassEdgeLightAxis] / [glassLightDirectedProximity] /
 * [glassSpotRadius]）的守卫：
 *
 * - **无指尖时与既有实现同一条轴**：左上角 → 对角垂足（`2wh²/D, 2w²h/D`），三段
 *   0.8 / 0.1 / 0.75。这条断言就是「静止态逐像素一致」的可测部分，改轴必被审；
 * - **指尖贴正中心时轴退化回同一条轴**：两端点重合，零长度渐变没有方向；
 * - **有指尖时轴指向指尖**：近端起于指尖（先钳进卡面）、远端是指尖关于中心的对称点
 *   再外推 15%，三段 0.8 / 0.25 / 0.55（近端封顶与固定档同为 0.8，按压时不压过按压高光）；
 * - **指向权重是连续斜坡**：死区内恒 0（与旧语义一致）、死区外 smoothstep 到 1，
 *   没有硬切点——早先在死区边界上直接换轴，按住划过中心会看到边光「啪」地翻方向；
 * - **指尖落在左上角时与固定轴同向**：按下瞬间只拉长、不跳轴；
 * - **光斑半径**：短边的 0.9 倍为基准，随强度从 20% 长到 100%；松手扩散只在强度
 *   衰减段生效（按住不动时不会突然缩小）。
 */
class GlassEdgeLightAxisTest {

    private val card = Size(200f, 200f)

    private fun axis(light: Offset?) = glassEdgeLightAxis(card, light)

    private fun proximity(light: Offset?) = glassLightDirectedProximity(card, light)

    @Test
    fun noLightKeepsTheFixedTopStartAxis() {
        // 200×100：D = 50000，垂足 = (2·200·100²/D, 2·200²·100/D) = (80, 160)
        val fixed = glassEdgeLightAxis(Size(200f, 100f), null)
        assertEquals(Offset.Zero, fixed.start)
        assertEquals(80f, fixed.end.x, 1e-4f)
        assertEquals(160f, fixed.end.y, 1e-4f)
        assertEquals(0.8f, fixed.near, 0f)
        assertEquals(0.1f, fixed.mid, 0f)
        assertEquals(0.75f, fixed.far, 0f)
    }

    /** 指尖压在正中心：轴两端重合，退化回固定轴（零长度渐变没有方向可言）。 */
    @Test
    fun lightAtCenterFallsBackToTheFixedAxis() {
        val centered = axis(Offset(100f, 100f))
        val fixed = axis(null)
        assertEquals(fixed, centered)
    }

    /**
     * 死区以内权重恒 0（等价于旧的「退回固定左上」）；死区外 smoothstep 爬到 1。
     * 短边 200 → 死区半径 30px、斜坡宽 10px，满权重在 40px 处。
     */
    @Test
    fun directedWeightRampsOutsideTheDeadZoneInsteadOfSwitching() {
        assertEquals(0f, proximity(Offset(100f, 75f)), 1e-4f)
        assertEquals(0f, proximity(Offset(100f, 70f)), 1e-4f)
        // 35px：斜坡中点，smoothstep 恰为 0.5
        assertEquals(0.5f, proximity(Offset(100f, 65f)), 1e-3f)
        assertEquals(1f, proximity(Offset(100f, 60f)), 1e-4f)
        assertEquals(1f, proximity(Offset(160f, 100f)), 1e-4f)
    }

    /** 权重沿径向单调不减、且没有跳变（相邻采样差不超过斜坡的最大斜率）。 */
    @Test
    fun directedWeightIsContinuousAndMonotonic() {
        val samples = (0..40).map { step -> proximity(Offset(100f, 100f - step * 2.5f)) }
        samples.zipWithNext { inner, outer ->
            assertTrue("权重应单调不减：$inner → $outer", outer >= inner - 1e-5f)
            // smoothstep 峰值斜率 1.5 / 斜坡宽(10px) = 0.15/px，采样步长 2.5px → 0.375
            assertTrue("权重跳变：$inner → $outer", abs(outer - inner) <= 0.38f)
        }
        assertEquals(0f, samples.first(), 1e-4f)
        assertEquals(1f, samples.last(), 1e-4f)
    }

    /** 轴本身不再做死区退化：死区里的指尖也照样把近端钉在自己身上。 */
    @Test
    fun axisStillStartsAtTheFingerInsideTheDeadZone() {
        val directed = axis(Offset(100f, 75f))
        assertEquals(Offset(100f, 75f), directed.start)
        // 死区内权重为 0，绘制层因此只画固定轴（等价于旧观感）
        assertEquals(0f, proximity(Offset(100f, 75f)), 1e-4f)
    }

    @Test
    fun lightPointsTheAxisAwayFromTheFinger() {
        val corner = axis(Offset.Zero)
        assertEquals(Offset.Zero, corner.start)
        // 远端 = 对称点 (200, 200) 再外推 15% → (230, 230)
        assertEquals(230f, corner.end.x, 1e-4f)
        assertEquals(230f, corner.end.y, 1e-4f)
        assertEquals(0.8f, corner.near, 0f)
        assertEquals(0.25f, corner.mid, 0f)
        assertEquals(0.55f, corner.far, 0f)
    }

    /** 指尖落在左上角：与固定轴同向（叉积为 0），按下瞬间只是把轴拉长。 */
    @Test
    fun cornerPressExtendsTheSameDirection() {
        val fixed = axis(null)
        val corner = axis(Offset.Zero)
        val cross = fixed.end.x * corner.end.y - fixed.end.y * corner.end.x
        assertEquals(0f, cross, 1e-3f)
        assertTrue(corner.end.getDistance() > fixed.end.getDistance())
    }

    /** 指针落在留白 / 卡外：先钳进卡面，不把渐变轴拽到形状之外。 */
    @Test
    fun lightOutsideTheCardIsClampedIntoIt() {
        assertEquals(axis(Offset.Zero), axis(Offset(-50f, -20f)))
        assertEquals(axis(Offset(200f, 40f)), axis(Offset(260f, 40f)))
    }

    @Test
    fun spotRadiusUseTheShortSide() {
        assertEquals(180f, glassSpotRadius(card, strength = 1f, spread = 0f), 1e-4f)
        // 400×200 的胶囊：短边 200，同样 180
        assertEquals(180f, glassSpotRadius(Size(400f, 200f), 1f, 0f), 1e-4f)
    }

    @Test
    fun spotRadiusGrowsWithStrength() {
        val start = glassSpotRadius(card, strength = 0f, spread = 0f)
        val mid = glassSpotRadius(card, strength = 0.5f, spread = 0f)
        val full = glassSpotRadius(card, strength = 1f, spread = 0f)
        assertEquals(36f, start, 1e-4f)
        assertEquals(108f, mid, 1e-4f)
        assertTrue(start < mid && mid < full)
    }

    /** 松手扩散：强度衰减的同时半径扩到 2.2 倍；按住不动（强度 1）时扩散项不生效。 */
    @Test
    fun releaseSpreadOnlyBloomsWhileFading() {
        val full = glassSpotRadius(card, strength = 1f, spread = 0f)
        assertEquals(full, glassSpotRadius(card, strength = 1f, spread = 1f), 1e-4f)
        assertEquals(396f, glassSpotRadius(card, strength = 0f, spread = 1f), 1e-4f)
        // 半程：强度 0.5、扩散 0.5 → 180 × (0.2 + 0.4 + 2 × 0.5 × 0.5) = 198
        assertEquals(198f, glassSpotRadius(card, strength = 0.5f, spread = 0.5f), 1e-4f)
        // 淡到两成、扩散到八成：180 × (0.2 + 0.16 + 2 × 0.8 × 0.8) = 295.2
        val expected = 180f * (0.2f + 0.8f * 0.2f + 2f * 0.8f * (1f - 0.2f))
        assertTrue(abs(glassSpotRadius(card, 0.2f, 0.8f) - expected) < 0.01f)
    }
}
