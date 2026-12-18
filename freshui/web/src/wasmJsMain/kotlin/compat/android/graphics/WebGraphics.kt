package android.graphics

/**
 * Web 兼容垫片：`effect/HazeGlass.kt` 的 `buildCardEdgeHaloBitmap`（底部选择卡四周边光宽晕位图）
 * 直接使用 Android `Bitmap` / `Canvas` / `Paint` 做 CPU 距离变换。Web 画廊走 Plain 材质不画边光，
 * 这里只保留编译所需的同名签名与最小退化实现（位图尺寸可读、像素读出为全透明）。
 */
class Bitmap private constructor(
    val width: Int,
    val height: Int,
) {
    enum class Config { ARGB_8888 }

    fun getPixels(pixels: IntArray, offset: Int, stride: Int, x: Int, y: Int, width: Int, height: Int) {
        pixels.fill(0)
    }

    companion object {
        fun createBitmap(width: Int, height: Int, config: Config): Bitmap = Bitmap(width, height)

        fun createBitmap(colors: IntArray, width: Int, height: Int, config: Config): Bitmap =
            Bitmap(width, height)
    }
}

class Canvas(bitmap: Bitmap) {
    fun scale(sx: Float, sy: Float) = Unit
    fun drawPath(path: Path, paint: Paint) = Unit
}

class Paint(flags: Int) {
    var color: Int = 0

    companion object {
        const val ANTI_ALIAS_FLAG: Int = 1
    }
}

class Path
