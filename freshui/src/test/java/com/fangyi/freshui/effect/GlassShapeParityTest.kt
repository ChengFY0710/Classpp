package com.fangyi.freshui.effect

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.Rectangle
import com.kyant.shapes.RectangleCornerRadii
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangularShape
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle
import dev.chrisbanes.haze.glass.ContinuousCurvatureShape
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.CurvatureCornerStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * 形状映射测试：kyant shapes 1.2.1 的 [RoundedRectangle] / [UnevenRoundedRectangle] / [Capsule] /
 * [Rectangle] 映射成 Haze 圆弧光学形状 [ContinuousCurvatureShape]（`style = Circular`）后，
 * 圆角尺寸 / 方向 / 钳制与原始形状的标称圆角（`corners()`）一致；同时锁定原始 kyant 形状的
 * `createOutline` 仍生成精确连续曲率裁切路径，Glass 可见外轮廓由它裁切（`hazeGlassStyle` 的
 * `shaderSilhouette(false)` 让着色器不再输出自己的轮廓遮罩），映射出的圆弧光学形状只用于
 * 内部折射梯度。
 *
 * 本地单测里 android.jar 的 `android.graphics.Path` 是桩，路径命令靠 `src/test/java/android/graphics/Path.java`
 * 的最小替身录制（moveTo / lineTo / cubicTo / close），因此这里能读取 kyant 生成的路径命令。
 */
class GlassShapeParityTest {

    private val density = Density(2f)

    @Test
    fun mapping_mapsKyantShapesToCircularOpticsShapes() {
        assertEquals(
            ContinuousCurvatureShape(24.dp, style = CurvatureCornerStyle.Circular),
            RoundedRectangle(24.dp).toHazeGlassOpticsShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(24.dp, style = CurvatureCornerStyle.Circular),
            RoundedRectangle(24.dp, RoundedCornerStyle.Circular).toHazeGlassOpticsShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(
                topStart = 12.dp,
                topEnd = 36.dp,
                bottomEnd = 22.dp,
                bottomStart = 48.dp,
                style = CurvatureCornerStyle.Circular,
            ),
            UnevenRoundedRectangle(
                topStart = 12.dp,
                topEnd = 36.dp,
                bottomEnd = 22.dp,
                bottomStart = 48.dp,
            ).toHazeGlassOpticsShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(percent = 50, style = CurvatureCornerStyle.Circular),
            Capsule(RoundedCornerStyle.Circular).toHazeGlassOpticsShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(percent = 50, style = CurvatureCornerStyle.Circular),
            Capsule().toHazeGlassOpticsShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(0.dp, style = CurvatureCornerStyle.Circular),
            Rectangle.toHazeGlassOpticsShape(),
        )
        // 内部光学形状必须固定走圆弧：即使输入是 kyant Continuous 也不保留三段贝塞尔变体
        // （可见轮廓由外层精确 kyant clip 裁切，不依赖着色器复刻曲率）。
        val mapped = RoundedRectangle(8.dp).toHazeGlassOpticsShape()
        assertTrue("kyant 形状应映射为 ContinuousCurvatureShape", mapped is ContinuousCurvatureShape)
        assertEquals(CurvatureCornerStyle.Circular, (mapped as ContinuousCurvatureShape).style)
    }

    @Test
    fun mapping_passesLegacyHazeShapesThrough() {
        val legacyContinuous = ContinuousRoundedCornerShape(20.dp)
        val legacyRounded = RoundedCornerShape(8.dp)
        assertSame(legacyContinuous, legacyContinuous.toHazeGlassOpticsShape())
        assertSame(legacyRounded, legacyRounded.toHazeGlassOpticsShape())
    }

    @Test
    fun mapping_rejectsUnsupportedShapes() {
        try {
            UnsupportedShape().toHazeGlassOpticsShape()
            fail("不支持的 Shape 不应被 glassSurface / hazeGlassStyle 接受")
        } catch (expected: IllegalArgumentException) {
            assertTrue(
                "错误信息应点明不支持的类型：${expected.message}",
                expected.message?.contains("UnsupportedShape") == true,
            )
        }
    }

    private class UnsupportedShape : Shape {
        override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
            Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
    }

    @Test
    fun scaledForCornerScale_scalesOnlyKyantCornerParameters() {
        assertEquals(
            RoundedRectangle(8.dp),
            RoundedRectangle(16.dp).scaledForCornerScale(0.5f),
        )
        assertEquals(
            RoundedRectangle(24.dp, RoundedCornerStyle.Circular),
            RoundedRectangle(16.dp, RoundedCornerStyle.Circular).scaledForCornerScale(1.5f),
        )
        assertEquals(
            UnevenRoundedRectangle(
                topStart = 6.dp,
                topEnd = 18.dp,
                bottomEnd = 11.dp,
                bottomStart = 24.dp,
            ),
            UnevenRoundedRectangle(
                topStart = 12.dp,
                topEnd = 36.dp,
                bottomEnd = 22.dp,
                bottomStart = 48.dp,
            ).scaledForCornerScale(0.5f),
        )
        val capsule = Capsule()
        assertSame(capsule, capsule.scaledForCornerScale(0.5f))
        assertSame(Rectangle, Rectangle.scaledForCornerScale(0.5f))
        val legacy = ContinuousRoundedCornerShape(20.dp)
        assertSame(legacy, legacy.scaledForCornerScale(0.5f))
    }

    @Test
    fun opticsOutline_matchesKyantNominalCircularCornersAcrossShapesSizesAndDirections() {
        val shapes: List<RoundedRectangularShape> = listOf(
            RoundedRectangle(0.dp),
            RoundedRectangle(6.dp),
            RoundedRectangle(16.dp),
            RoundedRectangle(24.dp, RoundedCornerStyle.Circular),
            RoundedRectangle(24.dp, RoundedCornerStyle.Continuous),
            RoundedRectangle(120.dp),
            UnevenRoundedRectangle(
                topStart = 12.dp,
                topEnd = 36.dp,
                bottomEnd = 22.dp,
                bottomStart = 48.dp,
            ),
            UnevenRoundedRectangle(
                topStart = 12.dp,
                topEnd = 36.dp,
                bottomEnd = 22.dp,
                bottomStart = 48.dp,
                style = RoundedCornerStyle.Circular,
            ),
            UnevenRoundedRectangle(topStart = 100.dp, bottomEnd = 100.dp),
            Capsule(),
            Capsule(RoundedCornerStyle.Circular),
            Rectangle,
        )
        val sizes = listOf(
            Size(400f, 120f),
            Size(120f, 400f),
            Size(160f, 160f),
            Size(200f, 150f),
            Size(300f, 220f),
        )
        for (shape in shapes) {
            val mapped = shape.toHazeGlassOpticsShape()
            assertTrue("$shape 应映射为 ContinuousCurvatureShape", mapped is ContinuousCurvatureShape)
            assertEquals(
                "$shape 的光学形状应固定为圆弧",
                CurvatureCornerStyle.Circular,
                (mapped as ContinuousCurvatureShape).style,
            )
            for (size in sizes) {
                for (direction in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
                    val label = "$shape size=$size dir=$direction"
                    val expected = nominalCircularOutline(shape, size, direction)
                    val actual = mapped.createOutline(size, direction, density)
                    assertOutlinesMatch(label, expected, actual)
                }
            }
        }
    }

    @Test
    fun kyantOutline_keepsExactContinuousCurvatureClipPath() {
        val size = Size(400f, 120f)
        val capsuleClip = Capsule().createOutline(size, LayoutDirection.Ltr, density)
        assertTrue("原始 kyant Capsule 的裁切轮廓应为连续曲率路径", capsuleClip is Outline.Generic)
        val commands = commandsOf((capsuleClip as Outline.Generic).path)
        // 4 个角 × 3 段三次贝塞尔 + 4 条直边 + 起点 moveTo + close。
        assertEquals(
            listOf("M", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "Z"),
            commands.map { it.first },
        )
        assertEquals("Z", commands.last().first)
        // 起点是右上角在上边上的起点：w − r + x0·r = 400 − 60 + (−2/3)·60 = 300。
        assertEquals(300f, commands.first().second[0], 0.01f)
        assertEquals(0f, commands.first().second[1], 0.01f)
        commands.forEach { (op, args) ->
            if (op != "Z") {
                for (i in args.indices step 2) {
                    val x = args[i]
                    val y = args[i + 1]
                    assertTrue("命令 $op 的 x=$x 越界", x in -0.01f..400.01f)
                    assertTrue("命令 $op 的 y=$y 越界", y in -0.01f..120.01f)
                }
            }
        }

        // 同一 kyant 形状：裁切轮廓保留精确连续曲率，光学映射只取圆弧圆角。
        val roundedShape = RoundedRectangle(16.dp)
        val roundedClip = roundedShape.createOutline(size, LayoutDirection.Ltr, density)
        assertTrue("原始 kyant RoundedRectangle 的裁切轮廓应为连续曲率路径", roundedClip is Outline.Generic)
        val opticsOutline = roundedShape.toHazeGlassOpticsShape()
            .createOutline(size, LayoutDirection.Ltr, density)
        assertTrue("光学形状应按圆弧圆角输出", opticsOutline is Outline.Rounded)
    }

    private fun nominalCircularOutline(
        shape: RoundedRectangularShape,
        size: Size,
        direction: LayoutDirection,
    ): Outline {
        val corners = shape.corners(size, direction, density)
        val allZero = corners.topLeft == 0f && corners.topRight == 0f &&
            corners.bottomRight == 0f && corners.bottomLeft == 0f
        if (allZero) {
            return Outline.Rectangle(Rect(0f, 0f, size.width, size.height))
        }
        return Outline.Rounded(
            RoundRect(
                left = 0f,
                top = 0f,
                right = size.width,
                bottom = size.height,
                topLeftCornerRadius = CornerRadius(corners.topLeft),
                topRightCornerRadius = CornerRadius(corners.topRight),
                bottomRightCornerRadius = CornerRadius(corners.bottomRight),
                bottomLeftCornerRadius = CornerRadius(corners.bottomLeft),
            ),
        )
    }

    private fun assertOutlinesMatch(label: String, expected: Outline, actual: Outline) {
        when (expected) {
            is Outline.Rectangle -> {
                assertTrue("$label 应为 Rectangle，实际 $actual", actual is Outline.Rectangle)
                assertRectsEqual("$label rect", expected.rect, (actual as Outline.Rectangle).rect)
            }
            is Outline.Rounded -> {
                assertTrue("$label 应为 Rounded，实际 $actual", actual is Outline.Rounded)
                assertRoundRectsEqual("$label roundRect", expected.roundRect, (actual as Outline.Rounded).roundRect)
            }
            is Outline.Generic -> {
                fail("$label 期望圆弧轮廓，不应为 Generic")
            }
        }
    }

    private fun assertRectsEqual(label: String, expected: Rect, actual: Rect) {
        assertEquals("$label left", expected.left, actual.left, 1e-4f)
        assertEquals("$label top", expected.top, actual.top, 1e-4f)
        assertEquals("$label right", expected.right, actual.right, 1e-4f)
        assertEquals("$label bottom", expected.bottom, actual.bottom, 1e-4f)
    }

    private fun assertRoundRectsEqual(label: String, expected: RoundRect, actual: RoundRect) {
        assertEquals("$label left", expected.left, actual.left, 1e-4f)
        assertEquals("$label top", expected.top, actual.top, 1e-4f)
        assertEquals("$label right", expected.right, actual.right, 1e-4f)
        assertEquals("$label bottom", expected.bottom, actual.bottom, 1e-4f)
        assertCornerRadiusEquals("$label topLeft", expected.topLeftCornerRadius, actual.topLeftCornerRadius)
        assertCornerRadiusEquals("$label topRight", expected.topRightCornerRadius, actual.topRightCornerRadius)
        assertCornerRadiusEquals("$label bottomRight", expected.bottomRightCornerRadius, actual.bottomRightCornerRadius)
        assertCornerRadiusEquals("$label bottomLeft", expected.bottomLeftCornerRadius, actual.bottomLeftCornerRadius)
    }

    private fun assertCornerRadiusEquals(label: String, expected: CornerRadius, actual: CornerRadius) {
        assertEquals("$label x", expected.x, actual.x, 1e-4f)
        assertEquals("$label y", expected.y, actual.y, 1e-4f)
    }

    /** 取出路径替身录制的命令序列；`android.graphics.Path` 的字段由测试替身提供。 */
    private fun commandsOf(path: Path): List<Pair<String, FloatArray>> {
        val platformPath = path.asAndroidPath()
        val commands = platformPath.javaClass.getField("commands").get(platformPath) as List<*>
        return commands.map { raw ->
            val parts = raw as Array<*>
            val op = parts[0] as String
            val args = FloatArray(parts.size - 1) { index ->
                (parts[index + 1] as Number).toFloat()
            }
            op to args
        }
    }
}
