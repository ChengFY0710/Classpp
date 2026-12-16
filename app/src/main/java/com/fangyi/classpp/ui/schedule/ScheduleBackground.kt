package com.fangyi.classpp.ui.schedule

import android.content.Context
import android.net.Uri
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.IntSize
import coil3.compose.AsyncImage
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.preferences.UiPrefs
import com.fangyi.classpp.data.store.BackgroundImageImporter
import com.fangyi.classpp.ui.WallpaperTone
import com.fangyi.classpp.ui.day.DayImageStore
import com.fangyi.classpp.ui.day.pickRandomDayImage
import com.fangyi.freshui.motion.Motion
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 课表页背景来源（个性化页「课表」分组的选择行）：无背景、相册自定义图片、与日程页
 * 当前台历图片同步。跟随模式不复制图片：渲染时直接读日程页图库的当前文件，随机轮播
 * 开启时跟随当日命中；日程页没有用户图片（或文件缺失）时回退同一张默认台历图。
 */
enum class ScheduleBackgroundMode(@StringRes val labelRes: Int) {
    None(R.string.schedule_background_none),
    Custom(R.string.schedule_background_custom),
    FollowDay(R.string.schedule_background_follow_day),
}

/**
 * 课表页顶栏展开态的模糊样式（仅背景图在场时生效）：渐变模糊顶部最强、向下渐隐；
 * 均匀模糊整块满强度，随折叠进度过渡回收起态的渐变模糊。
 */
enum class ScheduleTopBarBlurStyle(@StringRes val labelRes: Int) {
    Gradient(R.string.schedule_topbar_blur_gradient),
    Uniform(R.string.schedule_topbar_blur_uniform),
}

/**
 * 课表背景设置快照：模式 + 自定义图片文件名（仅 [ScheduleBackgroundMode.Custom] 使用）
 * + 亮度 [brightness] + 模糊度 [blur] + 顶栏展开态模糊样式 [topBarBlurStyle]。
 */
data class ScheduleBackgroundSettings(
    val mode: ScheduleBackgroundMode = ScheduleBackgroundMode.None,
    val image: String? = null,
    /** 背景亮度（[BrightnessMin]–[BrightnessMax]，默认 [BrightnessDefault]）：负数压暗、正数提亮、0 = 原图直出 */
    val brightness: Float = BrightnessDefault,
    /** 模糊度比例（0–[BlurMax]，默认 [BlurDefault] = 不模糊）：满值映射 [BlurRadiusDp] dp */
    val blur: Float = BlurDefault,
    /** 顶栏展开态模糊样式（有背景图时生效，收起态恒为渐变模糊） */
    val topBarBlurStyle: ScheduleTopBarBlurStyle = ScheduleTopBarBlurStyle.Gradient,
) {
    companion object {
        /** 亮度默认值：与原「压暗 20%」观感一致，可手动调到 0 或正值提亮 */
        const val BrightnessDefault = -0.2f
        /** 亮度下限（滑条可调范围 ±0.6）：负值黑纱压暗 */
        const val BrightnessMin = -0.6f
        /** 亮度上限（滑条可调范围 ±0.6）：正值白纱提亮 */
        const val BrightnessMax = 0.6f
        /** 模糊度默认值：轻度模糊，可手动调到 0 */
        const val BlurDefault = 0.1f
        /** 模糊度上限（滑条满值处） */
        const val BlurMax = 1f
        /** 模糊度满值对应的模糊半径（dp）：0–[BlurMax] 按比例映射到 0–30dp */
        const val BlurRadiusDp = 30f
    }
}

/**
 * 课表页背景设置持久化：与其它 UI 偏好同存统一文件 [UiPrefs]（冷启动随 `ui_prefs`
 * 合并读盘，不再单开 prefs 文件；apply 异步落盘，UI 状态由调用方同步更新）。自定义
 * 图片导入时拷贝进 [imageDir]——Photo Picker 的 URI 是临时授权，跨重启失效，持久化
 * 只记文件名；换图时旧副本由调用方清理（见 MainActivity 的落盘回调）。
 *
 * 键名带 `schedule_background_` 前缀：`ui_prefs` 是全局共享文件，裸 `mode` / `image`
 * 会与其它偏好语义撞车。
 */
object ScheduleBackgroundStore {
    private const val KEY_MODE = "schedule_background_mode"
    private const val KEY_IMAGE = "schedule_background_image"
    private const val KEY_BRIGHTNESS = "schedule_background_brightness"
    /** 旧版「压暗浓度」键：仅作迁移读取，新写入只落 [KEY_BRIGHTNESS] */
    private const val KEY_LEGACY_DIM = "schedule_background_dim"
    private const val KEY_BLUR = "schedule_background_blur"
    private const val KEY_TOPBAR_BLUR_STYLE = "schedule_background_topbar_blur_style"
    private const val DIR_NAME = "schedule_background_images"

    fun imageDir(context: Context): File = File(context.filesDir, DIR_NAME)

    fun imageFile(context: Context, name: String): File = File(imageDir(context), name)

    /**
     * 读取背景设置；无记录或模式无法识别回退「无背景」，亮度/模糊含量钳入滑条范围。
     * 亮度键缺失时迁移旧版「压暗浓度」：压暗 d = 亮度 -d（旧默认 0.2 即新默认 -0.2，
     * 老用户升级观感不变）；两个键都没有则取默认亮度。
     */
    fun load(context: Context): ScheduleBackgroundSettings {
        val prefs = prefs(context)
        val brightness = if (prefs.contains(KEY_BRIGHTNESS)) {
            prefs.getFloat(KEY_BRIGHTNESS, ScheduleBackgroundSettings.BrightnessDefault)
        } else if (prefs.contains(KEY_LEGACY_DIM)) {
            -prefs.getFloat(KEY_LEGACY_DIM, 0f)
        } else {
            ScheduleBackgroundSettings.BrightnessDefault
        }
        return ScheduleBackgroundSettings(
            mode = scheduleBackgroundModeFromStorage(prefs.getString(KEY_MODE, null)),
            image = prefs.getString(KEY_IMAGE, null)?.takeIf { it.isNotEmpty() },
            brightness = brightness.coerceIn(
                ScheduleBackgroundSettings.BrightnessMin,
                ScheduleBackgroundSettings.BrightnessMax,
            ),
            blur = prefs.getFloat(KEY_BLUR, ScheduleBackgroundSettings.BlurDefault)
                .coerceIn(0f, ScheduleBackgroundSettings.BlurMax),
            topBarBlurStyle = scheduleTopBarBlurStyleFromStorage(
                prefs.getString(KEY_TOPBAR_BLUR_STYLE, null),
            ),
        )
    }

    /** 保存背景设置（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun save(context: Context, settings: ScheduleBackgroundSettings) {
        prefs(context).edit()
            .putString(KEY_MODE, settings.mode.name)
            .putString(KEY_IMAGE, settings.image)
            .putFloat(KEY_BRIGHTNESS, settings.brightness)
            .putFloat(KEY_BLUR, settings.blur)
            .putString(KEY_TOPBAR_BLUR_STYLE, settings.topBarBlurStyle.name)
            .apply()
    }

    /**
     * 从相册 URI 导入自定义背景图（解码转正、最长边压进 2048 后 JPEG 落盘）。
     * 返回新文件名；失败返回 null。涉及位图解码与写盘，必须在 IO 线程调用。
     * 落地后立即判定明暗并持久化：课表页冷启动首帧同步读缓存覆盖主题，不再异步翻转（S2）。
     */
    fun importImage(context: Context, uri: Uri): String? {
        val name = BackgroundImageImporter.import(context, uri, imageDir(context)) ?: return null
        WallpaperTone.darkOf(context, imageFile(context, name))
        return name
    }

    /** 删除一张背景图副本（换图时由调用方清理旧文件）；只接受纯文件名，防路径穿越 */
    fun deleteImage(context: Context, name: String) {
        if (name.isEmpty() || name.contains(File.separatorChar)) return
        imageFile(context, name).delete()
    }

    private fun prefs(context: Context) = UiPrefs.file(context)
}

/** 存储名 → 枚举（load 与单测共用的纯映射；null/未知回退 [ScheduleBackgroundMode.None]） */
internal fun scheduleBackgroundModeFromStorage(name: String?): ScheduleBackgroundMode =
    ScheduleBackgroundMode.entries.firstOrNull { it.name == name } ?: ScheduleBackgroundMode.None

/** 存储名 → 顶栏模糊样式（load / 备份恢复与单测共用的纯映射；null/未知回退 Gradient） */
internal fun scheduleTopBarBlurStyleFromStorage(name: String?): ScheduleTopBarBlurStyle =
    ScheduleTopBarBlurStyle.entries.firstOrNull { it.name == name }
        ?: ScheduleTopBarBlurStyle.Gradient

/**
 * 日程页图库快照（宿主把启动协程预读的 DayInitialData 投影成这四项）：课表页「跟随
 * 台历图片」首次组合直接按它解析当日图片，避免先画默认图再闪到用户图。之后图库变更
 * 由 [DayImageStore.observeChanges] 在页内刷新。
 */
data class DayImageSnapshot(
    val images: List<String> = emptyList(),
    val selected: String? = null,
    val randomEnabled: Boolean = false,
    val randomPick: Pair<Long, String>? = null,
)

/**
 * 日程页在指定日期实际显示的台历图片（跟随模式的取图口径，与 DayScreen 的
 * backgroundImage 同源）：随机轮播开启且图库非空时取当日命中（[pickRandomDayImage]），
 * 否则取手动选中。null = 日程页回落默认台历图。
 */
internal fun resolveFollowDayImage(
    images: List<String>,
    selected: String?,
    randomEnabled: Boolean,
    randomPick: Pair<Long, String>?,
    epochDay: Long,
): String? =
    if (randomEnabled && images.isNotEmpty()) {
        pickRandomDayImage(
            images = images,
            randomEnabled = true,
            epochDay = epochDay,
            picked = randomPick,
        )
    } else {
        selected
    }

/**
 * 背景亮度 → RGB 缩放系数：亮度 0 为 1，负值按比例压暗（-20% → ×0.8）、正值按比例
 * 提亮（+20% → ×1.2），钳入 0–2。压暗与黑纱同数学（乘性），提亮是加亮而非叠白纱——
 * 基于图片自身明暗缩放，对比度随亮度等比保留，不是给整层蒙一层黑白。
 * [localBoost] 为叠在背景亮度上的局部亮度档（如磨砂卡面）：在背景档系数上再乘
 * (1 + localBoost)，两档各钳 0–2、乘积再钳 0–2；默认 0 与原结果逐位一致。
 */
internal fun brightnessScaleFactor(brightness: Float, localBoost: Float = 0f): Float {
    val base = (1f + brightness).coerceIn(0f, 2f)
    if (localBoost == 0f) return base
    return (base * (1f + localBoost).coerceIn(0f, 2f)).coerceIn(0f, 2f)
}

/** 背景亮度滤镜：RGB 乘 [brightnessScaleFactor]（高光溢出钳白）、alpha 不变；0 返回 null 直出 */
internal fun brightnessColorFilter(brightness: Float, localBoost: Float = 0f): ColorFilter? {
    val factor = brightnessScaleFactor(brightness, localBoost)
    if (factor == 1f) return null
    return ColorFilter.colorMatrix(
        ColorMatrix().apply { setToScale(factor, factor, factor, 1f) },
    )
}

/**
 * 课表页背景图图层：铺满内容区画图片（预模糊位图或原图），图片经 [brightnessColorFilter]
 * 按背景亮度乘性压暗/提亮——图片不再原样透出，网格线、日期带与课程卡各自负责自身
 * 可读性（网格线在图片上另取 `onPrimaryContainer`，课程卡按预模糊位图裁剪做磨砂）。
 * 跟随模式复用日程页图库文件（文件缺失回退默认台历图），自定义模式只认自己的副本
 * （缺失时不画图，整层留空）。
 *
 * 本层整体位于课表页的 Haze 采样源与玻璃胶囊采样节点内：滤镜**不得用 saveLayer
 * 离屏层**实现（离屏层会被逐帧录进采样纹理，打开设置页等触发顶栏冻结/重采样时
 * 出现黑底闪帧）。预模糊位图走 drawBehind 里的 `drawImage(colorFilter=…)` 直接贴图；
 * 原图直出路径走 Image / AsyncImage 原生 `colorFilter` 参数，均为普通绘制指令。
 *
 * 模糊不再走全屏 RenderEffect：由 [rememberScheduleBlurredBitmaps] 在 IO 线程按当前
 * 模糊度烘焙低分辨率纹理（[blurred]），本层只贴图；模糊度为 0 或纹理未就绪（首帧、
 * API 31 以下）时原图直出，观感与旧版一致。贴图按烘焙时的屏幕宽高比做 cover 裁剪，
 * 拉伸回全屏不产生形变。[blurred] 以 State 下传：烘焙完成只重组本层（读值驱动淡入
 * 状态机），不牵动课表页其余部分；课程卡在绘制期自行读同一 State。
 *
 * 首帧仍显示解码原图（不做空白占位），纹理烘焙完成时不再瞬切：原图满强度垫底，
 * 纹理自 0 单向淡入盖上（[Motion.ScheduleImageFadeMillis] + [Motion.Overlay]，同
 * 日程页换图 cross-dissolve 手法），消除清晰→模糊的跳变；播完纹理成为底图、原图
 * 图层退出组合（释放 Coil 解码的位图）。只有「首次出纹理」淡入——纹理替换（换图 /
 * 改模糊度重烘焙）与回退原图直接切换，这两类都发生在设置页覆盖层之下，不可见。
 *
 * 冷启动优先走磁盘缓存（[ScheduleBlurCache]）：命中时纹理带 `cached` 标记，直接接管
 * 底图、不播淡入，也不再组合原图分支——「解码全屏原图 + 烘焙」两道开销一并省掉，
 * 打开课表页即是烘焙好的模糊底图。更早一步的兜底来自冷启动预载
 * （[ScheduleBackgroundPreload]）：Activity 启动线程已把纹理或屏幕级原图
 * （[sharp]）解码好，`blurred` / `sharp` 的初值就带画面，首帧不再「空白 → 突现」。
 *
 * [brightnessFilter] 是 ScheduleScreen 按亮度值派生的共享滤镜 State（亮度不变时复用
 * 同一 ColorFilter 实例）：预模糊位图在绘制期读取（拖动滑条只重绘、不重组、不逐帧
 * 分配）；仅原图直出路径（无位图可贴）在组合期读值，粒度限于本子树。滤镜只作用于
 * 照片本身，课程卡的磨砂位图读同一实例，卡片裁剪区的明暗始终与背景一致。
 */
@Composable
internal fun ScheduleBackgroundLayer(
    mode: ScheduleBackgroundMode,
    customImage: String?,
    followDayImage: String?,
    brightnessFilter: State<ColorFilter?>,
    blurred: State<ScheduleBlurredBitmaps?>,
    /** 模糊度 0 / API 31 以下的冷启动预解码原图：屏幕像素 cover 裁剪，首帧直接贴成底图 */
    sharp: ImageBitmap?,
    /** 磁盘缓存探测中：此时不组合原图分支，避免命中前闪一帧清晰图（见 [ScheduleBlurState]） */
    probing: State<Boolean>,
    modifier: Modifier = Modifier,
) {
    if (mode == ScheduleBackgroundMode.None) return
    val context = LocalContext.current
    val bitmaps = blurred.value
    val texture = bitmaps?.background
    // 缓存命中的纹理贴上去就是最终态：没有清晰原图要过渡，不播淡入
    val textureCached = bitmaps?.cached == true
    // 满强度底图（null = 原图直出仍是底图）；首次出纹理时纹理自 0 淡入，播完接管
    var settledTexture by remember { mutableStateOf<ImageBitmap?>(null) }
    // 在途淡入进度按纹理实例记忆：新纹理首帧恒从 0 起（不依赖效应启动时序，避免闪一帧全量纹理）
    val incomingFade = remember(texture) { Animatable(0f) }
    LaunchedEffect(texture, textureCached) {
        val incoming = texture
        when {
            incoming == null -> settledTexture = null
            settledTexture == incoming -> Unit
            settledTexture != null -> settledTexture = incoming
            textureCached -> settledTexture = incoming
            else -> {
                incomingFade.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(Motion.ScheduleImageFadeMillis, easing = Motion.Overlay),
                )
                settledTexture = incoming
            }
        }
    }
    // 缓存命中的纹理不等效应落定：本次组合即接管底图。否则 holder 与 probing 在同一次
    // 状态更新里到位，中间会有一帧落进下面的原图分支——旋转后 Coil 的内存缓存仍在时，
    // 那一帧会画出全屏清晰图，随后硬切到模糊
    val settled = if (textureCached) texture else settledTexture
    Box(modifier = modifier.fillMaxSize()) {
        if (settled != null) {
            // 预模糊位图：绘制期读共享滤镜，直接贴图（FillBounds 等价全屏拉伸）
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawBackdropBitmap(settled, brightnessFilter.value) },
            )
        } else if (sharp != null) {
            // 原图档（模糊 0 / 低版本）冷启动预解码：屏幕像素 cover 裁剪已是最终画面，
            // 直接贴成底图，不再等 Coil 异步解码（首帧即清晰，无空白 → 突现）
            Box(
                Modifier
                    .fillMaxSize()
                    .drawBehind { drawBackdropBitmap(sharp, brightnessFilter.value) },
            )
        } else if (!probing.value || (bitmaps != null && texture == null)) {
            // 原图直出：模糊为 0 / 纹理烘焙中 / API 31 以下（设置页同时隐藏模糊滑条）。
            // 缓存探测中（probing）不组合本分支：命中前先出清晰原图会在贴图瞬间硬切，
            // 缓存路径又不播淡入，宁可多等探测的几毫秒也不要闪这一帧。
            // 例外：纹理档已落定且没有背景档（模糊度为 0，[ScheduleBlurredBitmaps.background]
            // 按约定为 null）时最终画面本就是原图，不存在硬切目标，探测期间直接放行，
            // 免掉换图/跨天时「探测窗口内空白」的一帧。
            // 滤镜随组合读共享派生值——本分支只在无位图时走到，滑条拖动只重组本子树
            val imageFilter = brightnessFilter.value
            when (mode) {
                ScheduleBackgroundMode.Custom -> {
                    val file = remember(customImage) {
                        customImage?.takeIf { it.isNotEmpty() }
                            ?.let { ScheduleBackgroundStore.imageFile(context, it) }
                    }
                    if (file != null) {
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = imageFilter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                ScheduleBackgroundMode.FollowDay -> {
                    val file = remember(followDayImage) {
                        followDayImage?.takeIf { it.isNotEmpty() }
                            ?.let { DayImageStore.imageFile(context, it) }
                    }
                    if (file != null) {
                        AsyncImage(
                            model = file,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            // 与日程页同款兜底：文件缺失/解码失败回退默认台历图
                            error = painterResource(R.drawable.bg_day_default),
                            colorFilter = imageFilter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.bg_day_default),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            colorFilter = imageFilter,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                ScheduleBackgroundMode.None -> Unit
            }
        }
        // 烘焙完成后的首个纹理：在原图垫底之上淡入；播完 settledTexture 接管、本层退场
        if (settled == null && texture != null) {
            Box(
                Modifier
                    .fillMaxSize()
                    // 淡入进度只在绘制阶段读，逐帧动画不触发重组
                    .graphicsLayer { alpha = incomingFade.value }
                    .drawBehind { drawBackdropBitmap(texture, brightnessFilter.value) },
            )
        }
    }
}

/** 背景位图贴图：拉伸到图层尺寸（cover 裁剪已在烘焙/预解码期完成），绘制期读共享亮度滤镜 */
private fun DrawScope.drawBackdropBitmap(image: ImageBitmap, filter: ColorFilter?) {
    drawImage(
        image = image,
        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
        colorFilter = filter,
    )
}

/**
 * 跟随模式当前台历图片文件名：首次取宿主快照（与 DayScreen 同口径的纯计算），之后
 * 监听日程页图库 prefs——日程页内换图/开关随机/删图时即时刷新。prefs 读取与图片列表
 * JSON 解析放在 IO 线程，不落在组合帧上。
 */
@Composable
internal fun rememberScheduleFollowDayImage(
    mode: ScheduleBackgroundMode,
    today: IsoDate,
    initial: DayImageSnapshot?,
): String? {
    val context = LocalContext.current
    var revision by remember { mutableIntStateOf(0) }
    DisposableEffect(context, mode) {
        if (mode == ScheduleBackgroundMode.FollowDay) {
            val unregister = DayImageStore.observeChanges(context) { revision++ }
            onDispose { unregister() }
        } else {
            onDispose { }
        }
    }
    val initialImage = remember(initial, today) {
        initial?.let {
            resolveFollowDayImage(
                images = it.images,
                selected = it.selected,
                randomEnabled = it.randomEnabled,
                randomPick = it.randomPick,
                epochDay = today.epochDay,
            )
        }
    }
    val image by produceState(initialImage, mode, revision, today) {
        value = if (mode == ScheduleBackgroundMode.FollowDay) {
            withContext(Dispatchers.IO) {
                resolveFollowDayImage(
                    images = DayImageStore.loadImages(context),
                    selected = DayImageStore.loadSelected(context),
                    randomEnabled = DayImageStore.loadRandomEnabled(context),
                    randomPick = DayImageStore.loadRandomPick(context),
                    epochDay = today.epochDay,
                )
            }
        } else {
            null
        }
    }
    return image
}
