package com.fangyi.freshui.effect

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 玻璃边光 / 指尖高光的纯数学守卫：
 *
 * - **固定渐变轴（不透明卡面四周边光沿用）**：左上角 → 对角垂足（`2wh²/D, 2w²h/D`），
 *   三段 0.8 / 0.1 / 0.75；
 * - **光源方向**：无指尖或指尖压在中心时固定左上（`-0.707, -0.707`，45° 斜向受光），
 *   有指尖时从卡面中心指向指尖（先钳进卡面）；指尖在左上角时与固定方向一致；
 * - **指向权重是连续斜坡**：死区内恒 0（与固定左上一档一致）、死区外 smoothstep 到 1，
 *   没有硬切点——早先在死区边界上直接换轴，按住划过中心会看到边光「啪」地翻方向；
 * - **光斑半径**：短边的 0.9 倍为基准，随强度从 20% 长到 100%；松手扩散只在强度
 *   衰减段生效（按住不动时不会突然缩小）。
 */
class GlassEdgeLightAxisTest {

    private val card = Size(200f, 200f)

    private fun axis() = glassEdgeLightAxis(card)

    private fun direction(light: Offset?) = glassEdgeLightDirection(card, light)

    private fun proximity(light: Offset?) = glassLightDirectedProximity(card, light)

    @Test
    fun fixedAxisKeepsTheDiagonalFootpoint() {
        // 200×100：D = 50000，垂足 = (2·200·100²/D, 2·200²·100/D) = (80, 160)
        val fixed = glassEdgeLightAxis(Size(200f, 100f))
        assertEquals(Offset.Zero, fixed.start)
        assertEquals(80f, fixed.end.x, 1e-4f)
        assertEquals(160f, fixed.end.y, 1e-4f)
        assertEquals(0.8f, fixed.near, 0f)
        assertEquals(0.1f, fixed.mid, 0f)
        assertEquals(0.75f, fixed.far, 0f)
    }

    /** 无指尖 / 指尖压在正中心：光源方向退回固定左上 45°。 */
    @Test
    fun directionFallsBackToFixedTopStart() {
        val fixed = direction(null)
        assertEquals(-0.70710677f, fixed.x, 1e-5f)
        assertEquals(-0.70710677f, fixed.y, 1e-5f)
        assertEquals(fixed, direction(Offset(100f, 100f)))
        // 退化尺寸也不除零
        assertEquals(fixed, glassEdgeLightDirection(Size.Zero, Offset.Zero))
    }

    /**
     * 死区以内权重恒 0（等价于固定左上）；死区外 smoothstep 爬到 1。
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

    /** 指尖方向从卡面中心指向指尖：上 / 右 / 右下三个方向的单位向量。 */
    @Test
    fun edgeLightDirectionPointsTowardTheFinger() {
        val top = direction(Offset(100f, 25f))
        assertEquals(0f, top.x, 1e-5f)
        assertEquals(-1f, top.y, 1e-5f)

        val right = direction(Offset(175f, 100f))
        assertEquals(1f, right.x, 1e-5f)
        assertEquals(0f, right.y, 1e-5f)

        val bottomRight = direction(Offset(200f, 200f))
        assertEquals(0.70710677f, bottomRight.x, 1e-5f)
        assertEquals(0.70710677f, bottomRight.y, 1e-5f)
    }

    /** 指尖落在左上角：方向与固定左上光源同向，按下瞬间不翻方向。 */
    @Test
    fun cornerPressKeepsTheFixedDirection() {
        val fixed = direction(null)
        val corner = direction(Offset.Zero)
        assertEquals(fixed, corner)
    }

    /** 各象限 / 边角指尖方向始终是单位向量，且与「中心 → 指尖」同向。 */
    @Test
    fun edgeLightDirectionIsUnitLengthAndPointsAwayFromCenter() {
        val samples = listOf(
            Offset(0f, 0f),
            Offset(200f, 0f),
            Offset(200f, 200f),
            Offset(0f, 200f),
            Offset(150f, 30f),
            Offset(20f, 180f),
        )
        for (sample in samples) {
            val dir = direction(sample)
            assertEquals(1f, dir.getDistance(), 1e-5f)
            val fromCenter = Offset(sample.x - 100f, sample.y - 100f)
            assertTrue(dir.x * fromCenter.x + dir.y * fromCenter.y > 0f)
        }
    }

    /** 指针落在留白 / 卡外：先钳进卡面，不把光源方向拽到形状之外。 */
    @Test
    fun lightDirectionClampsOutsidePointIntoCard() {
        assertEquals(direction(Offset.Zero), direction(Offset(-50f, -20f)))
        assertEquals(direction(Offset(200f, 40f)), direction(Offset(260f, 40f)))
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
