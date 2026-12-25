package com.fangyi.freshui.effect

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.Rectangle
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/**
 * 边光描边内缩的圆角修正（[insetCorners]）守卫：内缩轮廓的圆角半径要同步减去半线宽，
 * 否则「尺寸缩 stroke + 平移半线宽」得到的描边中心线会偏离原形状的真实平行曲线
 * （圆角弧心向内偏移，45° 处亮线偏浅并探出轮廓）。
 */
class GlassEdgeLightInsetTest {

    private val density = Density(2f)
    private val outer = Size(400f, 120f)

    /** 1dp 亮线的半线宽（密度 2 → 2px 线宽的一半），换算为 0.5dp。 */
    private val halfStroke = 1f

    private val innerSize = Size(outer.width - halfStroke * 2f, outer.height - halfStroke * 2f)

    @Test
    fun roundedRectangle_insetShrinksCornerRadiusByHalfStroke() {
        val inset = RoundedRectangle(16.dp).insetCorners(halfStroke, outer, density) as RoundedRectangle
        assertEquals(15.5f, inset.cornerRadius.value, 1e-4f)
        // 缩小后的形状自身圆角 = 32px − 1px，恰为外形圆角的内缩平行曲线
        assertEquals(
            32f - halfStroke,
            inset.corners(innerSize, LayoutDirection.Ltr, density).topLeft,
            1e-4f,
        )
        // 半径不足半线宽时钳到 0，不出现负圆角
        val clamped = RoundedRectangle(0.25.dp).insetCorners(halfStroke, outer, density)
            as RoundedRectangle
        assertEquals(0f, clamped.cornerRadius.value, 1e-4f)
    }

    @Test
    fun unevenRoundedRectangle_insetShrinksEachCornerAndClampsAtZero() {
        val shape = UnevenRoundedRectangle(
            topStart = 20.dp,
            topEnd = 0.25.dp,
            bottomEnd = 10.dp,
            bottomStart = 0.dp,
        )
        val inset = shape.insetCorners(halfStroke, outer, density) as UnevenRoundedRectangle
        assertEquals(19.5f, inset.cornerRadii.topStart.value, 1e-4f)
        assertEquals(0f, inset.cornerRadii.topEnd.value, 1e-4f)
        assertEquals(9.5f, inset.cornerRadii.bottomEnd.value, 1e-4f)
        assertEquals(0f, inset.cornerRadii.bottomStart.value, 1e-4f)
    }

    @Test
    fun capsuleRadiusFollowsReducedSizeAndRectangleHasNoCorners() {
        val capsule = Capsule()
        assertSame(capsule, capsule.insetCorners(halfStroke, outer, density))
        assertSame(Rectangle, Rectangle.insetCorners(halfStroke, outer, density))
        val outerCorner = capsule.corners(outer, LayoutDirection.Ltr, density).topLeft
        val innerCorner = capsule.corners(innerSize, LayoutDirection.Ltr, density).topLeft
        // 胶囊半径由缩小后的短边一半自动给出：60px → 59px，恰为外形半径 − 半线宽
        assertEquals(outerCorner - halfStroke, innerCorner, 1e-4f)
    }

    @Test
    fun legacyRoundedShapes_insetResolvedCornerPixels() {
        val insetRounded = RoundedCornerShape(8.dp)
            .insetCorners(halfStroke, outer, density) as RoundedCornerShape
        assertEquals(16f - halfStroke, insetRounded.topStart.toPx(innerSize, density), 1e-4f)
        assertEquals(16f - halfStroke, insetRounded.bottomEnd.toPx(innerSize, density), 1e-4f)

        val insetContinuous = ContinuousRoundedCornerShape(20.dp)
            .insetCorners(halfStroke, outer, density) as ContinuousRoundedCornerShape
        assertEquals(1f, insetContinuous.smoothing, 0f)
        assertEquals(40f - halfStroke, insetContinuous.topStart.toPx(innerSize, density), 1e-4f)
        assertEquals(40f - halfStroke, insetContinuous.bottomStart.toPx(innerSize, density), 1e-4f)
    }

    @Test
    fun nonPositiveInsetReturnsSameShape() {
        val shape = RoundedRectangle(16.dp)
        assertSame(shape, shape.insetCorners(0f, outer, density))
        assertSame(shape, shape.insetCorners(-1f, outer, density))
    }
}
