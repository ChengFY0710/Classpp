package com.fangyi.freshui.motion

import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 液态拖拽软硬档（[liquidTuning]）的守卫：
 *
 * - 默认值 0.5 等于标准档 token（含回弹弹簧）；
 * - 端点 0 / 1 等于 Motion 里的硬端 / 软端档位，越界钳位、NaN 回退默认；
 * - 硬 → 标准 → 软 单调：形变幅度逐档变大，回弹阻尼比与刚度逐档变小（过冲更大、余振更慢）；
 * - 同一拖距下 [liquidDeform] 的输出随软硬值单调（软档最大、硬档最小），且不越过软端上限。
 */
class LiquidSoftnessTest {

    private val unitDensity = Density(1f)

    @Test
    fun defaultSoftnessEqualsStandardTokens() {
        val tuning = liquidTuning(Motion.LiquidSoftnessDefault)
        assertEquals(Motion.LiquidPressLiftDp, tuning.pressLiftDp, 1e-6f)
        assertEquals(Motion.LiquidStretchRatio, tuning.stretchRatio, 1e-6f)
        assertEquals(Motion.LiquidTranslationDamping, tuning.translationDamping, 1e-6f)
        assertEquals(Motion.LiquidMaxTranslationDp, tuning.maxTranslationDp, 1e-6f)
        assertEquals(Motion.LiquidMaxScale, tuning.maxScale, 1e-6f)
        assertEquals(Motion.LiquidSettleDampingRatio, tuning.settleDampingRatio, 1e-6f)
        assertEquals(Motion.LiquidSettleStiffness, tuning.settleStiffness, 1e-6f)
        val settle = tuning.settleSpec as SpringSpec<Float>
        val standard = Motion.LiquidDragSettleFloat as SpringSpec<Float>
        assertEquals(standard.dampingRatio, settle.dampingRatio, 0f)
        assertEquals(standard.stiffness, settle.stiffness, 0f)
    }

    @Test
    fun hardAndSoftEndpointsMatchMotionTokens() {
        val hard = liquidTuning(0f)
        assertEquals(Motion.LiquidHardPressLiftDp, hard.pressLiftDp, 0f)
        assertEquals(Motion.LiquidHardStretchRatio, hard.stretchRatio, 0f)
        assertEquals(Motion.LiquidHardTranslationDamping, hard.translationDamping, 0f)
        assertEquals(Motion.LiquidHardMaxTranslationDp, hard.maxTranslationDp, 0f)
        assertEquals(Motion.LiquidHardMaxScale, hard.maxScale, 0f)
        assertEquals(Motion.LiquidHardSettleDampingRatio, hard.settleDampingRatio, 0f)
        assertEquals(Motion.LiquidHardSettleStiffness, hard.settleStiffness, 0f)

        val soft = liquidTuning(1f)
        assertEquals(Motion.LiquidSoftPressLiftDp, soft.pressLiftDp, 0f)
        assertEquals(Motion.LiquidSoftStretchRatio, soft.stretchRatio, 0f)
        assertEquals(Motion.LiquidSoftTranslationDamping, soft.translationDamping, 0f)
        assertEquals(Motion.LiquidSoftMaxTranslationDp, soft.maxTranslationDp, 0f)
        assertEquals(Motion.LiquidSoftMaxScale, soft.maxScale, 0f)
        assertEquals(Motion.LiquidSoftSettleDampingRatio, soft.settleDampingRatio, 0f)
        assertEquals(Motion.LiquidSoftSettleStiffness, soft.settleStiffness, 0f)
    }

    @Test
    fun softnessScalesAmplitudeAndBounceMonotonically() {
        val hard = liquidTuning(0f)
        val standard = liquidTuning(Motion.LiquidSoftnessDefault)
        val soft = liquidTuning(1f)
        assertTrue(hard.pressLiftDp < standard.pressLiftDp && standard.pressLiftDp < soft.pressLiftDp)
        assertTrue(hard.stretchRatio < standard.stretchRatio && standard.stretchRatio < soft.stretchRatio)
        assertTrue(
            hard.translationDamping < standard.translationDamping &&
                standard.translationDamping < soft.translationDamping,
        )
        assertTrue(
            hard.maxTranslationDp < standard.maxTranslationDp &&
                standard.maxTranslationDp < soft.maxTranslationDp,
        )
        assertTrue(hard.maxScale < standard.maxScale && standard.maxScale < soft.maxScale)
        assertTrue(
            hard.settleDampingRatio > standard.settleDampingRatio &&
                standard.settleDampingRatio > soft.settleDampingRatio,
        )
        assertTrue(
            hard.settleStiffness > standard.settleStiffness &&
                standard.settleStiffness > soft.settleStiffness,
        )
        // 硬 ↔ 标准 正中点线性插值：位移渐近上限恰在两端中间
        val midHard = liquidTuning(0.25f)
        assertEquals((hard.maxTranslationDp + standard.maxTranslationDp) / 2f, midHard.maxTranslationDp, 1e-5f)
    }

    @Test
    fun outOfRangeAndNaNAreNormalized() {
        assertEquals(liquidTuning(0f), liquidTuning(-3f))
        assertEquals(liquidTuning(1f), liquidTuning(3f))
        assertEquals(liquidTuning(Motion.LiquidSoftnessDefault), liquidTuning(Float.NaN))
    }

    @Test
    fun deformAmplitudeGrowsWithSoftness() {
        val size = Size(240f, 220f)
        val drag = Offset(200f, 0f)
        val hard = liquidDeform(size, 1f, drag, unitDensity, tuning = liquidTuning(0f))
        val standard = liquidDeform(size, 1f, drag, unitDensity)
        val soft = liquidDeform(size, 1f, drag, unitDensity, tuning = liquidTuning(1f))
        assertTrue(hard.scaleX < standard.scaleX && standard.scaleX < soft.scaleX)
        assertTrue(hard.translationX < standard.translationX && standard.translationX < soft.translationX)
        assertTrue(soft.scaleX <= Motion.LiquidSoftMaxScale)
        assertTrue(soft.translationX <= Motion.LiquidSoftMaxTranslationDp)
    }
}
