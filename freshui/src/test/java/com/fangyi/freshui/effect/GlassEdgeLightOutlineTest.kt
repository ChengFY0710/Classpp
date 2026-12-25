package com.fangyi.freshui.effect

import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.kyant.shapes.Capsule
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

/**
 * 边光描边路径（[edgeLightOutlinePath]）守卫：描边必须直接复用原始 kyant 形状的精确
 * 轮廓，不能缩小尺寸重建内缩形状、也不能平移半线宽——亮线 / 柔光靠「居中描边 + 裁到
 * 轮廓内侧」得到内侧带宽，圆角才能严格贴合 shapes 库连续曲率。
 *
 * 本地单测里 android.jar 的 `android.graphics.Path` 是桩，路径命令靠
 * `src/test/java/android/graphics/Path.java` 的最小替身录制。
 */
class GlassEdgeLightOutlineTest {

    private val density = Density(2f)

    @Test
    fun roundedRectangle_usesExactKyantOutlineWithoutInsetOrTranslation() {
        val shape = RoundedRectangle(16.dp)
        val size = Size(400f, 120f)
        val commands = commandsOf(edgeLightOutlinePath(shape, size, LayoutDirection.Ltr, density))

        assertEquals(
            listOf("M", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "Z"),
            commands.map { it.first },
        )
        // 起点 = w − r + x0·r = 400 − 32 + (−2/3)·32 ≈ 346.67，未缩小、未平移。
        assertEquals(346.6667f, commands.first().second[0], 0.01f)
        assertEquals(0f, commands.first().second[1], 0.01f)
        assertCommandsEqual(
            "roundedRectangle",
            commandsOf((shape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic).path),
            commands,
        )
    }

    @Test
    fun capsule_usesExactKyantOutlineWithoutInsetOrTranslation() {
        val shape = Capsule()
        val size = Size(400f, 120f)
        val commands = commandsOf(edgeLightOutlinePath(shape, size, LayoutDirection.Ltr, density))

        assertEquals(
            listOf("M", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "L", "C", "C", "C", "Z"),
            commands.map { it.first },
        )
        // 起点 = w − r + x0·r = 400 − 60 + (−2/3)·60 = 300，未缩小、未平移。
        assertEquals(300f, commands.first().second[0], 0.01f)
        assertEquals(0f, commands.first().second[1], 0.01f)
        assertCommandsEqual(
            "capsule",
            commandsOf((shape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic).path),
            commands,
        )
    }

    @Test
    fun unevenRoundedRectangle_preservesCornersAndLayoutDirection() {
        val shape = UnevenRoundedRectangle(
            topStart = 12.dp,
            topEnd = 36.dp,
            bottomEnd = 22.dp,
            bottomStart = 48.dp,
        )
        val size = Size(400f, 120f)
        val ltr = commandsOf(edgeLightOutlinePath(shape, size, LayoutDirection.Ltr, density))
        val rtl = commandsOf(edgeLightOutlinePath(shape, size, LayoutDirection.Rtl, density))

        assertCommandsEqual(
            "uneven ltr",
            commandsOf((shape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic).path),
            ltr,
        )
        assertCommandsEqual(
            "uneven rtl",
            commandsOf((shape.createOutline(size, LayoutDirection.Rtl, density) as Outline.Generic).path),
            rtl,
        )
        assertTrue("LTR 与 RTL 的逐角轮廓应有差异", commandsDiffer(ltr, rtl))
    }

    @Test
    fun clampedRadius_matchesKyantOutline() {
        val shape = RoundedRectangle(120.dp)
        val size = Size(200f, 150f)
        // 最短边 150 → 最大半径 75px（120dp×2=240px 被钳到 75）；横向剩余空间较大，
        // 连续曲率沿上边延伸比例 tW = (100−75)/75 = 1/3，起点 = 200 − 75 − (2/3 × 1/3) × 75。
        val commands = commandsOf(edgeLightOutlinePath(shape, size, LayoutDirection.Ltr, density))
        assertCommandsEqual(
            "clampedRadius",
            commandsOf((shape.createOutline(size, LayoutDirection.Ltr, density) as Outline.Generic).path),
            commands,
        )
        assertEquals(108.3333f, commands.first().second[0], 0.01f)
        assertEquals(0f, commands.first().second[1], 0.01f)
    }

    @Test
    fun outlinePath_matchesKyantAcrossSizesAndDirections() {
        val shapes = listOf(
            RoundedRectangle(6.dp),
            RoundedRectangle(16.dp),
            RoundedRectangle(24.dp),
            UnevenRoundedRectangle(
                topStart = 12.dp,
                topEnd = 36.dp,
                bottomEnd = 22.dp,
                bottomStart = 48.dp,
            ),
            Capsule(),
        )
        val sizes = listOf(
            Size(400f, 120f),
            Size(120f, 400f),
            Size(300f, 220f),
            Size(200f, 150f),
        )
        for (shape in shapes) {
            for (size in sizes) {
                for (direction in listOf(LayoutDirection.Ltr, LayoutDirection.Rtl)) {
                    val expected = shape.createOutline(size, direction, density)
                    assertTrue("$shape size=$size 应为连续曲率路径", expected is Outline.Generic)
                    val actual = commandsOf(
                        edgeLightOutlinePath(shape, size, direction, density),
                    )
                    assertCommandsEqual(
                        "$shape size=$size dir=$direction",
                        commandsOf((expected as Outline.Generic).path),
                        actual,
                    )
                    commandsOf((expected).path).forEach { (op, args) ->
                        if (op != "Z") {
                            for (i in args.indices step 2) {
                                assertTrue(
                                    "$shape size=$size 路径越界：$op ${args[i]},${args[i + 1]}",
                                    args[i] in -0.01f..(size.width + 0.01f) &&
                                        args[i + 1] in -0.01f..(size.height + 0.01f),
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    /** 比较两条路径命令序列；`FloatArray` 需逐元素比对。 */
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

    private fun commandsDiffer(
        first: List<Pair<String, FloatArray>>,
        second: List<Pair<String, FloatArray>>,
    ): Boolean {
        if (first.size != second.size) return true
        return first.indices.any { index ->
            val (firstOp, firstArgs) = first[index]
            val (secondOp, secondArgs) = second[index]
            firstOp != secondOp || firstArgs.size != secondArgs.size ||
                firstArgs.indices.any { abs(firstArgs[it] - secondArgs[it]) > 1e-4f }
        }
    }

    /** 取出路径替身录制的命令序列。 */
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
