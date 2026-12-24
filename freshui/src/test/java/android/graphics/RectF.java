package android.graphics;

/**
 * JVM 单测的 {@code android.graphics.RectF} 替身：Compose `AndroidPath.addRoundRect` 会给
 * `Outline.Rounded` 构造圆角矩形路径并调用 {@code set}；android.jar 桩在单测里抛
 * 「not mocked」，这里提供最小可调用的字段与 setter，数值由 RoundRect 本身承载。
 */
public class RectF {

    public float left;
    public float top;
    public float right;
    public float bottom;

    public RectF() {}

    public RectF(float left, float top, float right, float bottom) {
        set(left, top, right, bottom);
    }

    public void set(float left, float top, float right, float bottom) {
        this.left = left;
        this.top = top;
        this.right = right;
        this.bottom = bottom;
    }
}
