package android.graphics;

import java.util.ArrayList;
import java.util.List;

/**
 * JVM 单测的 {@code android.graphics.Path} 替身：android.jar 的桩在本地单测里一调用就抛
 * 「not mocked」，形状映射 / 边光轮廓测试（GlassShapeParityTest、GlassEdgeLightOutlineTest）
 * 需要读取 kyant 生成的路径命令，这里用最小可录制实现记录 moveTo / lineTo / cubicTo / close 指令
 * （圆角矩形只需不抛异常）。
 *
 * 只覆盖路径构建用到的命令；其它 android.graphics 类型仍由 android.jar 桩或本目录的替身提供。
 */
public class Path {

    /** 与 android.graphics.Path.Direction 同名的最小子集（AndroidPath 的圆角矩形转换用）。 */
    public enum Direction {
        CW,
        CCW,
    }

    /** 按创建顺序记录所有实例，便于测试在 createOutline 后取对应路径的命令。 */
    public static final List<Path> CREATED = new ArrayList<>();

    public final List<Object[]> commands = new ArrayList<>();

    public Path() {
        CREATED.add(this);
    }

    public void moveTo(float x, float y) {
        commands.add(new Object[] { "M", x, y });
    }

    public void lineTo(float x, float y) {
        commands.add(new Object[] { "L", x, y });
    }

    public void cubicTo(
            float x1, float y1, float x2, float y2, float x3, float y3) {
        commands.add(new Object[] { "C", x1, y1, x2, y2, x3, y3 });
    }

    public void close() {
        commands.add(new Object[] { "Z" });
    }

    public void reset() {
        commands.clear();
    }

    public void addRoundRect(RectF rect, float[] radii, Direction direction) {
        // Outline.Rounded 的数据在 RoundRect 字段里，对拍不需要录制这条路径命令。
    }
}
