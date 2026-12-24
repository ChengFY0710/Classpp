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
 * 形状对拍：kyant shapes 1.2.1 的 [RoundedRectangle] / [UnevenRoundedRectangle] / [Capsule] /
 * [Rectangle] 与 freshui 映射成的 Haze [ContinuousCurvatureShape] 逐点一致。
 *
 * 本地单测里 android.jar 的 `android.graphics.Path` 是桩，路径命令靠 `src/test/java/android/graphics/Path.java`
 * 的最小替身录制（moveTo / lineTo / cubicTo / close），因此这里能直接比较 Outline 类型、
 * RoundRect 数值、路径命令序列与全部立方控制点——误差仅在 Float 舍入级。
 */
class GlassShapeParityTest {

    private val density = Density(2f)

    @Test
    fun mapping_mapsKyantShapesToExactHazeShapes() {
        assertEquals(
            ContinuousCurvatureShape(24.dp),
            RoundedRectangle(24.dp).toHazeGlassShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(24.dp, style = CurvatureCornerStyle.Circular),
            RoundedRectangle(24.dp, RoundedCornerStyle.Circular).toHazeGlassShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(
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
            ).toHazeGlassShape(),
        )
        assertEquals(
            ContinuousCurvatureShape(percent = 50, style = CurvatureCornerStyle.Circular),
            Capsule(RoundedCornerStyle.Circular).toHazeGlassShape(),
        )
        assertEquals(ContinuousCurvatureShape(percent = 50), Capsule().toHazeGlassShape())
        assertEquals(
            ContinuousCurvatureShape(0.dp, style = CurvatureCornerStyle.Circular),
            Rectangle.toHazeGlassShape(),
        )
        // 映射结果必须是 Haze 的精确曲率形状，而不是旧的超椭圆形状。
        assertTrue(RoundedRectangle(8.dp).toHazeGlassShape() is ContinuousCurvatureShape)
    }

    @Test
    fun mapping_passesLegacyHazeShapesThrough() {
        val legacyContinuous = ContinuousRoundedCornerShape(20.dp)
        val legacyRounded = RoundedCornerShape(8.dp)
        assertSame(legacyContinuous, legacyContinuous.toHazeGlassShape())
        assertSame(legacyRounded, legacyRounded.toHazeGlassShape())
    }

    @Test
    fun mapping_rejectsUnsupportedShapes() {
        try {
            UnsupportedShape().toHazeGlassShape()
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
    fun createOutline_matchesKyantAcrossShapesSizesAndDirections() {
        val shapes: List<Shape> = listOf(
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
            val mapped = shape.toHazeGlassShape()
            assertTrue("$shape 应映射为 ContinuousCurvatureShape", mapped is ContinuousCurvatureShape)
            for (size in sizes) {
                for (direction in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
                    val label = "$shape size=$size dir=$direction"
                    val expected = shape.createOutline(size, direction, density)
                    val actual = mapped.createOutline(size, direction, density)
                    assertOutlinesMatch(label, expected, actual)
                }
            }
        }
    }

    @Test
    fun continuousCapsulePath_recordsTwelveCubicsAndCloses() {
        val size = Size(400f, 120f)
        val outline = Capsule().toHazeGlassShape()
            .createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic
        val commands = commandsOf(outline.path)
        // 4 个角 × 3 段三次贝塞尔 + 4 条直边 + 起点 moveTo + close：每角连续 3 段 cubic，
        // 角与角之间由 lineTo 连接。
        assertEquals(
            listOf("M", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "Z"),
            commands.map { it.first },
        )
        assertEquals("Z", commands.last().first)
        // 起点是右上角在上边上的起点：w − r + x0·r = 400 − 60 + (−2/3)·60 = 300。
        assertEquals(300f, commands.first().second[0], 0.01f)
        assertEquals(0f, commands.first().second[1], 0.01f)
        // 每个控制点都落在卡片矩形内（连续曲率曲线不越出 400×120）。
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
        // 采样每段三次贝塞尔：与 kyant 的对应路径命令一致，且全部点在矩形内。
        val expectedCommands = commandsOf(
            (Capsule().createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic).path,
        )
        assertCommandsEqual("capsule", expectedCommands, commands)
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
                assertTrue("$label 应为 Generic，实际 $actual", actual is Outline.Generic)
                assertCommandsEqual(
                    label,
                    commandsOf(expected.path),
                    commandsOf((actual as Outline.Generic).path),
                )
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

    private fun assertCommandsEqual(
        label: String,
        expected: List<Pair<String, FloatArray>>,
        actual: List<Pair<String, FloatArray>>,
    ) {
        assertEquals("$label 命令数不一致", expected.size, actual.size)
        expected.forEachIndexed { index, (expectedOp, expectedArgs) ->
            val (actualOp, actualArgs) = actual[index]
            assertEquals("$label 第 $index 条命令", expectedOp, actualOp)
            assertEquals("$label 第 $index 条命令参数个数", expectedArgs.size, actualArgs.size)
            for (i in expectedArgs.indices) {
                assertEquals(
                    "$label 第 $index 条命令第 $i 个参数",
                    expectedArgs[i],
                    actualArgs[i],
                    1e-4f,
                )
            }
        }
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
