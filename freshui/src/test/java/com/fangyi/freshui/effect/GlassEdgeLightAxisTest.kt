package com.fangyi.freshui.effect

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 指尖高光的两条纯数学（[glassEdgeLightAxis] / [glassSpotRadius]）的守卫：
 *
 * - **无指尖时与既有实现同一条轴**：左上角 → 对角垂足（`2wh²/D, 2w²h/D`），三段
 *   0.8 / 0.1 / 0.75。这条断言就是「静止态逐像素一致」的可测部分，改轴必被审；
 * - **指尖贴中心时退化回同一条轴**：距离不足短边 15%，避免渐变轴在中点来回翻；
 * - **有指尖时轴指向指尖**：近端起于指尖（先钳进卡面）、远端是指尖关于中心的对称点
 *   再外推 15%，三段 1 / 0.25 / 0.55；
 * - **指尖落在左上角时与固定轴同向**：按下瞬间只拉长、不跳轴；
 * - **光斑半径**：短边的 0.9 倍为基准，随强度从 20% 长到 100%；松手扩散只在强度
 *   衰减段生效（按住不动时不会突然缩小）。
 */
class GlassEdgeLightAxisTest {

    private val card = Size(200f, 200f)

    private fun axis(light: Offset?) = glassEdgeLightAxis(card, light)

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

    @Test
    fun lightAtCenterFallsBackToTheFixedAxis() {
        val centered = axis(Offset(100f, 100f))
        val fixed = axis(null)
        assertEquals(fixed, centered)
    }

    @Test
    fun lightInsideTheDeadZoneFallsBackToTheFixedAxis() {
        // 短边 200 → 死区半径 30px；25px 仍算贴中心
        assertEquals(axis(null), axis(Offset(100f, 75f)))
        // 31px 已经出死区：轴开始指向指尖
        val directed = axis(Offset(100f, 69f))
        assertEquals(Offset(100f, 69f), directed.start)
    }

    @Test
    fun lightPointsTheAxisAwayFromTheFinger() {
        val corner = axis(Offset.Zero)
        assertEquals(Offset.Zero, corner.start)
        // 远端 = 对称点 (200, 200) 再外推 15% → (230, 230)
        assertEquals(230f, corner.end.x, 1e-4f)
        assertEquals(230f, corner.end.y, 1e-4f)
        assertEquals(1f, corner.near, 0f)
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
