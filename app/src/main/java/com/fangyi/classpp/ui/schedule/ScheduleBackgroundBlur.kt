package com.fangyi.classpp.ui.schedule

import android.content.res.Resources
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.ui.day.DayImageStore
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.withContext

/**
 * 背景图预模糊：把照片按当前模糊度在 IO 线程烘焙成低分辨率纹理，绘制期只做贴图，
 * 消除「全屏 RenderEffect 每帧重算 + 每张课程卡各自 Haze 实时模糊」的逐帧模糊开销。
 *
 * - 背景档 [ScheduleBlurredBitmaps.background]：页面底图，模糊度 = 滑条比例 ×
 *   [ScheduleBackgroundSettings.BlurRadiusDp]（与旧 RenderEffect 同一映射）；
 *   模糊度为 0 时为 null——背景层回到原图直出（不做低分辨率拉伸）；
 * - 卡片档 [ScheduleBlurredBitmaps.card]：在背景档基础上再模糊 [CardFrostBlurRadius]
 *   （课程卡磨砂的固有半径，模糊度为 0 时即「原图 + 8dp」），课程卡按自身位置裁剪
 *   这张图做磨砂底。
 *
 * 纹理长边压到 [BlurTextureLongSide]（模糊本身抹细节，拉伸回全屏观感一致），CPU 三次
 * 盒式模糊在此分辨率下毫秒级。产物只随「图源 / 模糊度 / 屏幕尺寸」重建，模糊度走
 * [BackgroundBlurSettleMillis] 去抖——拖动滑条期间不重建，停顿后一次性烘焙。
 *
 * 低版本（API 31 以下）与旧行为对齐：不烘焙（返回 null），背景原图直出、卡片不磨砂
 * （旧版 Haze 的平台默认在该版本本就不启用模糊）。
 */
class ScheduleBlurredBitmaps(
    /** 页面底图纹理；null = 模糊度为 0，背景层应原图直出 */
    val background: ImageBitmap?,
    val card: ImageBitmap,
    /** 烘焙时的屏幕像素尺寸：绘制期把纹理拉伸到这个尺寸，再按窗口偏移裁剪 */
    val screenSize: IntSize,
)

/**
 * 课程卡磨砂绘制源（背景图在场时由 ScheduleScreen 创建并下传）：
 * 卡片绘制期用「卡片窗口位置 − 背景层窗口位置」把 [blurred] 卡片档纹理的对应子区域
 * 贴进卡片裁剪区，贴图时套与背景层共享的亮度滤镜（[brightnessFilter]，ScheduleScreen
 * 按亮度派生的单一实例，绘制期只读不分配），再叠纱色——等价于旧版每卡 Haze 采样
 * 「背景图专用源」的观感。[blurred] 以 State 下传、绘制期读值：烘焙完成只失效绘制，
 * 不驱动课程卡/网格重组；纹理未就绪（低版本 / 烘焙中）时卡片只保留半透明卡底。
 */
class ScheduleCardFrost(
    /** 预模糊纹理（背景档 + 卡片档）：绘制期读取，烘焙完成不触发网格重组 */
    val blurred: State<ScheduleBlurredBitmaps?>,
    val brightnessFilter: State<ColorFilter?>,
    /** 背景图层窗口位置：背景层 onGloballyPositioned 写入（普通快照态，卡片绘制期读） */
    val backgroundPosition: State<IntOffset?>,
)

/** 卡面磨砂在背景模糊之上再叠的模糊半径（课程卡磨砂的固有半径，不再与旧 Haze 的 14dp 同值） */
internal val CardFrostBlurRadius: Dp = 8.dp

/** 预模糊纹理长边上限：越大越清晰、烘焙越慢，640 在相机照片与纯色底上观感与全屏一致 */
internal const val BlurTextureLongSide = 640

/** 模糊度去抖时长（毫秒）：拖动滑条停顿后才重新烘焙，与卡片高度/圆角的落定纪律一致 */
private const val BackgroundBlurSettleMillis = 300L

/** 盒式模糊遍数：三次盒式近似高斯，外观与单次 RenderEffect 模糊接近 */
private const val BlurPasses = 3

/**
 * 按屏幕像素尺寸算纹理尺寸：保持宽高比，长边压到 [BlurTextureLongSide] 以内。
 * 屏幕本身更小时按原尺寸（不放大）。
 */
internal fun blurTextureSize(screenWidth: Int, screenHeight: Int): IntSize {
    if (screenWidth <= 0 || screenHeight <= 0) return IntSize.Zero
    val longSide = max(screenWidth, screenHeight)
    if (longSide <= BlurTextureLongSide) return IntSize(screenWidth, screenHeight)
    val scale = BlurTextureLongSide.toFloat() / longSide
    return IntSize(
        (screenWidth * scale).roundToInt().coerceAtLeast(1),
        (screenHeight * scale).roundToInt().coerceAtLeast(1),
    )
}

/**
 * dp 半径 → 纹理像素半径：按纹理相对屏幕的线性缩放折算，保证拉伸回全屏后
 * 视觉模糊量与旧 RenderEffect（全屏像素空间）一致。
 */
internal fun blurTextureRadiusPx(
    radiusDp: Float,
    density: Float,
    screen: IntSize,
    texture: IntSize,
): Int {
    if (radiusDp <= 0f || density <= 0f || screen.width <= 0 || texture.width <= 0) return 0
    val scale = texture.width.toFloat() / screen.width
    return (radiusDp * density * scale).roundToInt().coerceAtLeast(0)
}

/**
 * 生成背景图两级预模糊纹理：图源解析（自定义副本 / 台历图文件 / 默认台历图资源）→
 * 按屏幕宽高比 cover 裁剪并降采样 → CPU 模糊。图源缺失（自定义图被删）返回 null，
 * 背景层按「不画图」处理，与旧版一致。
 *
 * 返回 `State` 而非即时值：课表页组合期不读产物（烘焙完成只让背景层自身与各卡绘制
 * 失效，不触发整页/网格重组）；卡片在绘制期读 [ScheduleBlurredBitmaps.card]。
 */
@Composable
internal fun rememberScheduleBlurredBitmaps(
    mode: ScheduleBackgroundMode,
    customImage: String?,
    followDayImage: String?,
    blur: State<Float>,
): State<ScheduleBlurredBitmaps?> {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || mode == ScheduleBackgroundMode.None) {
        // 无烘焙（低版本 / 无背景）：恒为空的稳定 State，调用方按 State 透传
        return remember { mutableStateOf<ScheduleBlurredBitmaps?>(null) }
    }
    val context = LocalContext.current
    val resources = context.resources
    val density = LocalDensity.current.density
    val containerSize = LocalWindowInfo.current.containerSize
    val screenSize = IntSize(containerSize.width, containerSize.height)
    val source = remember(mode, customImage, followDayImage) {
        when (mode) {
            ScheduleBackgroundMode.Custom -> customImage
                ?.takeIf { it.isNotEmpty() }
                ?.let { BackgroundSource.FileSource(ScheduleBackgroundStore.imageFile(context, it)) }

            ScheduleBackgroundMode.FollowDay -> followDayImage
                ?.takeIf { it.isNotEmpty() }
                ?.let { BackgroundSource.FileSource(DayImageStore.imageFile(context, it)) }
                ?: BackgroundSource.ResourceSource(R.drawable.bg_day_default)

            ScheduleBackgroundMode.None -> null
        }
    }
    // 模糊度去抖：只订阅不在组合期读值（读 .value 会让本组件逐帧重组）；
    // 初值在效应内取，冷启动第一帧不被 debounce 延迟
    var settledBlur by remember { mutableStateOf<Float?>(null) }
    LaunchedEffect(blur) {
        settledBlur = blur.value
        snapshotFlow { blur.value }
            .distinctUntilChanged()
            .debounce(BackgroundBlurSettleMillis)
            .collect { settledBlur = it }
    }
    // 烘焙产物：重建期间保留旧值（换图/调模糊度不闪原图），完成后整体替换。
    // 烘焙内部逐行带取消检查：拖动滑条/换图让本效应重启时，旧任务及时停算，不叠加占用 CPU
    val holder = remember { mutableStateOf<ScheduleBlurredBitmaps?>(null) }
    val blurFraction = settledBlur
    LaunchedEffect(source, blurFraction, screenSize, density) {
        if (source == null || blurFraction == null ||
            screenSize.width <= 0 || screenSize.height <= 0
        ) {
            holder.value = null
            return@LaunchedEffect
        }
        val built = withContext(Dispatchers.IO) {
            buildBlurredBitmaps(resources, source, blurFraction, density, screenSize)
        }
        holder.value = built
    }
    return holder
}

/** 图源：本地文件（自定义副本 / 台历图）或打包资源（默认台历图兜底） */
private sealed interface BackgroundSource {
    class FileSource(val file: File) : BackgroundSource
    class ResourceSource(val id: Int) : BackgroundSource
}

/** IO 线程烘焙：解码 → 降采样 cover 裁剪 → 背景档模糊 → 卡片档再模糊 */
private suspend fun buildBlurredBitmaps(
    resources: Resources,
    source: BackgroundSource,
    blurFraction: Float,
    density: Float,
    screen: IntSize,
): ScheduleBlurredBitmaps? {
    val texture = blurTextureSize(screen.width, screen.height)
    val cover = decodeCoverBitmap(resources, source, texture.width, texture.height) ?: return null
    currentCoroutineContext().ensureActive()
    val width = cover.width
    val height = cover.height
    val pixels = IntArray(width * height)
    cover.getPixels(pixels, 0, width, 0, 0, width, height)
    cover.recycle()
    // 背景档与卡片档共用一块 scratch（每次模糊原样分配同尺寸数组的两倍内存）
    val scratch = IntArray(pixels.size)
    val backgroundRadius = blurTextureRadiusPx(
        radiusDp = ScheduleBackgroundSettings.BlurRadiusDp * blurFraction.coerceIn(0f, 1f),
        density = density,
        screen = screen,
        texture = texture,
    )
    // 模糊度为 0：背景档不产出（原图直出），卡片档仍按「原图 + 卡面半径」走 CPU 模糊
    val background = if (backgroundRadius > 0) {
        blurPixels(pixels, scratch, width, height, backgroundRadius)
        bitmapFromPixels(pixels, width, height)
    } else {
        null
    }
    val cardRadius = blurTextureRadiusPx(
        radiusDp = CardFrostBlurRadius.value,
        density = density,
        screen = screen,
        texture = texture,
    )
    if (cardRadius > 0) blurPixels(pixels, scratch, width, height, cardRadius)
    val card = bitmapFromPixels(pixels, width, height)
    return ScheduleBlurredBitmaps(
        background = background?.asImageBitmap(),
        card = card.asImageBitmap(),
        screenSize = screen,
    )
}

/**
 * 解码图源并按「cover + 居中裁剪」缩到目标纹理尺寸；文件缺失/解码失败返回 null。
 * 缩放与裁剪由矩阵一步完成（`createBitmap(...) + Matrix`），不再产生中间放大位图——
 * 最坏峰值从 3 张降到 2 张（解码图 + 结果图）。
 */
private fun decodeCoverBitmap(
    resources: Resources,
    source: BackgroundSource,
    targetWidth: Int,
    targetHeight: Int,
): Bitmap? {
    if (targetWidth <= 0 || targetHeight <= 0) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    decodeSource(resources, source, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
    var sample = 1
    while (bounds.outWidth / (sample * 2) >= targetWidth &&
        bounds.outHeight / (sample * 2) >= targetHeight
    ) {
        sample *= 2
    }
    val decoded = decodeSource(
        resources,
        source,
        BitmapFactory.Options().apply { inSampleSize = sample },
    ) ?: return null
    val scale = max(
        targetWidth.toFloat() / decoded.width,
        targetHeight.toFloat() / decoded.height,
    )
    // 源坐标下的居中裁剪窗：放大后恰好覆盖目标纹理
    val sourceWidth = (targetWidth / scale).roundToInt().coerceIn(1, decoded.width)
    val sourceHeight = (targetHeight / scale).roundToInt().coerceIn(1, decoded.height)
    val x = (decoded.width - sourceWidth) / 2
    val y = (decoded.height - sourceHeight) / 2
    val matrix = Matrix().apply { setScale(scale, scale) }
    val cropped = Bitmap.createBitmap(decoded, x, y, sourceWidth, sourceHeight, matrix, true)
    if (cropped !== decoded) decoded.recycle()
    return cropped
}

private fun decodeSource(
    resources: Resources,
    source: BackgroundSource,
    options: BitmapFactory.Options,
): Bitmap? = when (source) {
    is BackgroundSource.FileSource ->
        if (source.file.exists()) BitmapFactory.decodeFile(source.file.path, options) else null
    is BackgroundSource.ResourceSource ->
        BitmapFactory.decodeResource(resources, source.id, options)
}

private fun bitmapFromPixels(pixels: IntArray, width: Int, height: Int): Bitmap =
    Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
        setPixels(pixels, 0, width, 0, 0, width, height)
    }

/**
 * CPU 模糊：三次「水平 + 垂直」滑动窗口盒式平均，近似高斯（移动求和，O(像素数)）。
 * 输入为不透明照片（JPEG/PNG 解码），只模糊 RGB，保留每像素原 alpha。scratch 由
 * 调用方提供并复用；每 32 行检查一次协程取消——快速拖动模糊滑条/换图时旧烘焙及时停算。
 */
private suspend fun blurPixels(
    pixels: IntArray,
    scratch: IntArray,
    width: Int,
    height: Int,
    radius: Int,
) {
    if (radius < 1 || width < 1 || height < 1) return
    repeat(BlurPasses) {
        boxBlurHorizontal(pixels, scratch, width, height, radius)
        boxBlurVertical(scratch, pixels, width, height, radius)
    }
}

private suspend fun boxBlurHorizontal(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int,
) {
    val div = radius * 2 + 1
    val lastX = width - 1
    for (y in 0 until height) {
        if (y % 32 == 0) currentCoroutineContext().ensureActive()
        val row = y * width
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val c = src[row + i.coerceIn(0, lastX)]
            rSum += (c shr 16) and 0xFF
            gSum += (c shr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (x in 0 until width) {
            val center = src[row + x]
            dst[row + x] = (center and -0x1000000) or
                ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val out = src[row + (x - radius).coerceIn(0, lastX)]
            val inn = src[row + (x + radius + 1).coerceIn(0, lastX)]
            rSum += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
            gSum += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
            bSum += (inn and 0xFF) - (out and 0xFF)
        }
    }
}

private suspend fun boxBlurVertical(
    src: IntArray,
    dst: IntArray,
    width: Int,
    height: Int,
    radius: Int,
) {
    val div = radius * 2 + 1
    val lastY = height - 1
    for (x in 0 until width) {
        if (x % 32 == 0) currentCoroutineContext().ensureActive()
        var rSum = 0
        var gSum = 0
        var bSum = 0
        for (i in -radius..radius) {
            val c = src[i.coerceIn(0, lastY) * width + x]
            rSum += (c shr 16) and 0xFF
            gSum += (c shr 8) and 0xFF
            bSum += c and 0xFF
        }
        for (y in 0 until height) {
            val index = y * width + x
            val center = src[index]
            dst[index] = (center and -0x1000000) or
                ((rSum / div) shl 16) or ((gSum / div) shl 8) or (bSum / div)
            val out = src[(y - radius).coerceIn(0, lastY) * width + x]
            val inn = src[(y + radius + 1).coerceIn(0, lastY) * width + x]
            rSum += ((inn shr 16) and 0xFF) - ((out shr 16) and 0xFF)
            gSum += ((inn shr 8) and 0xFF) - ((out shr 8) and 0xFF)
            bSum += (inn and 0xFF) - (out and 0xFF)
        }
    }
}
