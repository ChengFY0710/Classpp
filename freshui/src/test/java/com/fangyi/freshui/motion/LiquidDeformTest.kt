package com.fangyi.freshui.motion

import androidx.compose.animation.core.SpringSpec
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs

/**
 * 液态形变纯函数（[liquidDeform]）与按压弹簧的守卫：
 *
 * - 零输入恒等：不按不拖 → 两轴 1f、位移 0；
 * - 各向异性：拖哪一轴胀哪一轴，正交分量严格不动；
 * - 量级：拖满短边横向约 +3.4%（乘长宽比惩罚 0.97 后再经 tanh 渐近略收），纵向因参考
 *   长度收到 60% 而放大到约 +4.9%；
 * - tanh 渐近：位移 / 放大随拖距持续增长，越接近渐近上限涨得越慢但始终在动，
 *   任何输入下都不越过 [Motion.LiquidMaxScale] / [Motion.LiquidMaxTranslationDp]；
 * - 长条控件（[liquidDeform] 的 `aspectPenalty = 1f`）不被 0.97 压掉纵向拉伸；
 * - 对称性：正反向拖动只有位移反号，缩放完全相同；
 * - 鼓起分母：卡高夹在 [Motion.LiquidPressReferenceMin]～[Motion.LiquidPressReferenceMax]
 *   之间，矮控件鼓起约 +3.9%、整屏高卡约 +1.4%。
 *
 * 断言里的数字都是「观感规格」而不是实现细节：改 token 必须同步这里，改动即被审。
 */
class LiquidDeformTest {

    /** 1dp = 1px，位移渐近上限 = 20px、参考高度 = 80..240px，数字最好读 */
    private val unitDensity = Density(1f)

    private fun deform(
        size: Size,
        drag: Offset = Offset.Zero,
        pressProgress: Float = 0f,
        density: Density = unitDensity,
        aspectPenalty: Float? = null,
    ) = liquidDeform(
        size = size,
        pressProgress = pressProgress,
        drag = drag,
        density = density,
        aspectPenalty = aspectPenalty,
    )

    @Test
    fun zeroInputIsIdentity() {
        val deform = deform(Size(200f, 200f))
        assertEquals(1f, deform.scaleX, 0f)
        assertEquals(1f, deform.scaleY, 0f)
        assertEquals(0f, deform.translationX, 0f)
        assertEquals(0f, deform.translationY, 0f)
    }

    @Test
    fun unmeasuredSizeIsIdentity() {
        assertEquals(LiquidDeform.Identity, deform(Size.Zero, drag = Offset(50f, 50f)))
        assertEquals(LiquidDeform.Identity, deform(Size(200f, 0f), drag = Offset(50f, 0f)))
        assertEquals(LiquidDeform.Identity, deform(Size(0f, 200f), drag = Offset(0f, 50f)))
    }

    /**
     * 横向拖满短边：原始 `0.038 × 200 / 200 × 0.97` = +3.686%，经 tanh 渐近后约 +3.38%。
     * 纵向正交分量为 0，严格 1f。
     */
    @Test
    fun horizontalDragStretchesOnlyTheHorizontalAxis() {
        val deform = deform(Size(200f, 200f), drag = Offset(200f, 0f))
        assertEquals(1.0338f, deform.scaleX, 1e-4f)
        assertEquals(1f, deform.scaleY, 0f)
        assertEquals(0f, deform.translationY, 0f)
    }

    /**
     * 纵向拖满短边：参考长度随拖拽比例收到 `0.6 × 短边`，原始
     * `0.038 / 0.6 × 0.97` ≈ +6.14%，经 tanh 渐近后约 +4.94%——仍比横向明显一档。
     */
    @Test
    fun verticalDragAmplifiesAgainstTheShrunkReference() {
        val deform = deform(Size(200f, 200f), drag = Offset(0f, 200f))
        assertEquals(1.0494f, deform.scaleY, 1e-4f)
        assertEquals(1f, deform.scaleX, 0f)
        assertEquals(0f, deform.translationX, 0f)
    }

    /**
     * 位移走 `20 × tanh(0.07 × d / 20)`：拖满短边约 12.09px，拖两倍短边约 17.71px
     * ——持续增长但涨得越来越慢，不会在某个距离突然停住。
     */
    @Test
    fun translationSaturatesInsteadOfGrowingLinearly() {
        val oneShortSide = deform(Size(200f, 200f), drag = Offset(200f, 0f))
        val twoShortSides = deform(Size(200f, 200f), drag = Offset(400f, 0f))
        assertTrue(
            "一倍短边 ${oneShortSide.translationX}px、两倍 ${twoShortSides.translationX}px",
            twoShortSides.translationX < 2f * oneShortSide.translationX,
        )
        assertEquals(12.087f, oneShortSide.translationX, 0.01f)
        assertTrue(twoShortSides.translationX > oneShortSide.translationX)
        assertTrue(twoShortSides.translationX <= Motion.LiquidMaxTranslationDp)
    }

    /** 拖十倍短边也不会把卡拖走：位移渐近贴住 20dp 上限但不越过。 */
    @Test
    fun translationStaysWithinTheSoftCeiling() {
        val deform = deform(Size(200f, 200f), drag = Offset(2000f, 0f))
        assertEquals(20f, deform.translationX, 0.01f)
        assertTrue(deform.translationX <= Motion.LiquidMaxTranslationDp)
        assertTrue(deform.translationX < 200f * 0.15f)
    }

    /** 软饱和：拖过短边后放大仍缓慢增长、越拉越拉不动，但不会越过渐近上限。 */
    @Test
    fun scaleSaturatesSmoothlyTowardsTheSoftCeiling() {
        val oneSide = deform(Size(200f, 200f), drag = Offset(200f, 0f))
        val oneAndHalfSides = deform(Size(200f, 200f), drag = Offset(300f, 0f))
        val far = deform(Size(200f, 200f), drag = Offset(2000f, 0f))
        assertTrue(oneAndHalfSides.scaleX > oneSide.scaleX)
        assertEquals(1.0461f, oneAndHalfSides.scaleX, 1e-3f)
        assertTrue(far.scaleX <= Motion.LiquidMaxScale)
        assertEquals(Motion.LiquidMaxScale, far.scaleX, 1e-3f)
    }

    /**
     * 长条控件（200×45 胶囊）：默认被长宽比惩罚压到 0.225，纵向拖满只有约 +1.4%——
     * 传 `aspectPenalty = 1f` 关掉惩罚后回到约 +5.0%。
     */
    @Test
    fun aspectPenaltyFloorRestoresTheVerticalStretch() {
        val capsule = Size(200f, 45f)
        val dragged = Offset(0f, 45f)
        assertEquals(1.0141f, deform(capsule, drag = dragged).scaleY, 1e-3f)
        assertEquals(1.0503f, deform(capsule, drag = dragged, aspectPenalty = 1f).scaleY, 1e-3f)
    }

    /** 任何输入下：放大 ≤ 1.07、位移绝对值 ≤ 20dp。 */
    @Test
    fun scaleAndTranslationNeverLeaveTheSlack() {
        val cases = listOf(
            Size(300f, 300f) to Offset(5000f, -5000f),
            Size(120f, 900f) to Offset(-4000f, 6000f),
            Size(1200f, 60f) to Offset(600f, -3000f),
        )
        for ((size, drag) in cases) {
            val deform = deform(size, drag = drag, pressProgress = 1f)
            assertTrue(
                "scaleX=${deform.scaleX} @$size/$drag",
                deform.scaleX <= Motion.LiquidMaxScale + 1e-5f,
            )
            assertTrue(
                "scaleY=${deform.scaleY} @$size/$drag",
                deform.scaleY <= Motion.LiquidMaxScale + 1e-5f,
            )
            assertTrue(
                "tx=${deform.translationX} @$size/$drag",
                abs(deform.translationX) <= Motion.LiquidMaxTranslationDp + 1e-4f,
            )
            assertTrue(
                "ty=${deform.translationY} @$size/$drag",
                abs(deform.translationY) <= Motion.LiquidMaxTranslationDp + 1e-4f,
            )
        }
    }

    /** 对称性：正反向拖动只有位移反号，缩放一模一样。 */
    @Test
    fun oppositeDragsMirrorOnlyTheTranslation() {
        val size = Size(240f, 160f)
        val forward = deform(size, drag = Offset(120f, 0f))
        val backward = deform(size, drag = Offset(-120f, 0f))
        assertEquals(forward.scaleX, backward.scaleX, 1e-6f)
        assertEquals(forward.scaleY, backward.scaleY, 1e-6f)
        assertEquals(forward.translationX, -backward.translationX, 1e-6f)
    }

    /**
     * 鼓起分母：200dp 高的卡（density 2 → 400px）按实际高度取，
     * 3.5dp 鼓起 = `7 / 400` = +1.75%，经 tanh 渐近约 +1.71%。
     */
    @Test
    fun pressLiftUsesTheCardHeightOnMidSizeCards() {
        val deform = deform(Size(400f, 400f), pressProgress = 1f, density = Density(2f))
        assertEquals(1.0171f, deform.scaleX, 1e-4f)
        assertEquals(1.0171f, deform.scaleY, 1e-4f)
    }

    /** 整屏高的卡：参考高度封顶 240dp，鼓起仍有约 +1.4%，不被摊薄到看不见。 */
    @Test
    fun pressLiftKeepsAVisibleFloorOnTallCards() {
        val deform = deform(Size(400f, 1000f), pressProgress = 1f)
        assertEquals(1.0144f, deform.scaleX, 1e-4f)
    }

    /** 45dp 的胶囊：参考高度按 80dp 起算，原始鼓起 +4.375%，经 tanh 渐近约 +3.88%。 */
    @Test
    fun pressLiftIsCappedOnShortControls() {
        val deform = deform(Size(200f, 45f), pressProgress = 1f)
        assertEquals(1.0388f, deform.scaleX, 1e-4f)
    }

    /** 按压与拖动叠加：鼓起作为两轴共同的底数，横向拉伸落在它之上，一起受渐近上限约束。 */
    @Test
    fun dragStretchAddsOnTopOfThePressLift() {
        val pressed = deform(Size(200f, 200f), pressProgress = 1f)
        val pressedAndDragged = deform(Size(200f, 200f), drag = Offset(200f, 0f), pressProgress = 1f)
        assertEquals(pressed.scaleY, pressedAndDragged.scaleY, 1e-6f)
        assertEquals(1.0456f, pressedAndDragged.scaleX, 1e-4f)
        assertTrue(pressedAndDragged.scaleX > pressed.scaleX)
    }

    /** 按压进度按 0..1 处理：越界值不放大形变。 */
    @Test
    fun pressProgressIsClampedToOne() {
        assertEquals(
            deform(Size(200f, 200f), pressProgress = 1f),
            deform(Size(200f, 200f), pressProgress = 2f),
        )
    }

    /**
     * 按压弹簧：响应时长按 `(2π / 响应)²` 换算刚度、临界阻尼（无过冲）——
     * 进档（0.15s）比灭档（0.4s）硬得多，这一档差异就是「快起慢灭」。
     */
    @Test
    fun pressSpringConvertsResponseTimeToStiffness() {
        val enter = Motion.liquidPressSpring(Motion.LiquidPressInResponse) as SpringSpec<Float>
        val exit = Motion.liquidPressSpring(Motion.LiquidPressOutResponse) as SpringSpec<Float>
        val expectedEnter = (2.0 * PI / 0.15).toFloat()
        assertEquals(expectedEnter * expectedEnter, enter.stiffness, 0.5f)
        assertEquals(1f, enter.dampingRatio, 0f)
        assertEquals(1f, exit.dampingRatio, 0f)
        assertTrue(enter.stiffness > exit.stiffness * 4f)
    }

    /** 回弹必须过冲：ζ = 0.5 的弹簧不能与无过冲的 [Motion.Settle] 混用。 */
    @Test
    fun releaseSpringIsUnderdamped() {
        val settle = Motion.LiquidDragSettleFloat as SpringSpec<Float>
        assertNotEquals(1f, settle.dampingRatio)
        assertTrue(settle.dampingRatio < 0.8f)
    }

    /**
     * 弹层采样补偿（玻璃 / 磨砂共用）的合成缩放：外层弹层缩放与液态形变逐轴相乘
     * （两层相乘为恒等），圆角取两轴均值；恒定输入即外层缩放原值，极端输入钳在补偿层区间内。
     */
    @Test
    fun glassCompensationCombinesOuterAndLiquidScalePerAxis() {
        assertEquals(
            GlassCompensationScale(0.8f, 0.8f),
            glassCompensationScale(outerScale = 0.8f, deform = LiquidDeform.Identity),
        )
        val deform = deform(Size(200f, 200f), drag = Offset(200f, 0f), pressProgress = 1f)
        val scale = glassCompensationScale(outerScale = 0.5f, deform = deform)
        assertEquals(0.5f * deform.scaleX, scale.x, 1e-6f)
        assertEquals(0.5f * deform.scaleY, scale.y, 1e-6f)
        assertEquals((deform.scaleX + deform.scaleY) * 0.5f, liquidCornerScale(deform), 1e-6f)
        assertEquals(1f, liquidCornerScale(LiquidDeform.Identity), 0f)
        val clamped = glassCompensationScale(outerScale = 4f, deform = deform)
        assertEquals(2f, clamped.x, 0f)
        assertEquals(2f, clamped.y, 0f)
    }
}
