package com.fangyi.classpp.ui.schedule

import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.annotation.StringRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.preferences.UiPrefs
import com.fangyi.classpp.data.store.BackgroundImageImporter
import com.fangyi.classpp.ui.day.DayImageStore
import com.fangyi.classpp.ui.day.pickRandomDayImage
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import java.io.File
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
 * 课表背景设置快照：模式 + 自定义图片文件名（仅 [ScheduleBackgroundMode.Custom] 使用）
 * + 压暗遮罩浓度 [dim] + 模糊度 [blur]。
 */
data class ScheduleBackgroundSettings(
    val mode: ScheduleBackgroundMode = ScheduleBackgroundMode.None,
    val image: String? = null,
    /** 压暗遮罩浓度（0–[DimMax]，默认 [DimDefault]）：0 = 原图直出 */
    val dim: Float = DimDefault,
    /** 模糊度比例（0–[BlurMax]，默认 [BlurDefault] = 不模糊）：满值映射 [BlurRadiusDp] dp */
    val blur: Float = BlurDefault,
) {
    companion object {
        /** 压暗遮罩默认浓度：轻度压暗，可手动调到 0 */
        const val DimDefault = 0.2f
        /** 压暗遮罩浓度上限（滑条可调范围 0–0.6） */
        const val DimMax = 0.6f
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
    private const val KEY_DIM = "schedule_background_dim"
    private const val KEY_BLUR = "schedule_background_blur"
    private const val DIR_NAME = "schedule_background_images"

    fun imageDir(context: Context): File = File(context.filesDir, DIR_NAME)

    fun imageFile(context: Context, name: String): File = File(imageDir(context), name)

    /** 读取背景设置；无记录或模式无法识别回退「无背景」，压暗/模糊含量钳入滑条范围 */
    fun load(context: Context): ScheduleBackgroundSettings {
        val prefs = prefs(context)
        return ScheduleBackgroundSettings(
            mode = scheduleBackgroundModeFromStorage(prefs.getString(KEY_MODE, null)),
            image = prefs.getString(KEY_IMAGE, null)?.takeIf { it.isNotEmpty() },
            dim = prefs.getFloat(KEY_DIM, ScheduleBackgroundSettings.DimDefault)
                .coerceIn(0f, ScheduleBackgroundSettings.DimMax),
            blur = prefs.getFloat(KEY_BLUR, ScheduleBackgroundSettings.BlurDefault)
                .coerceIn(0f, ScheduleBackgroundSettings.BlurMax),
        )
    }

    /** 保存背景设置（apply 异步落盘；UI 状态由调用方同步更新，不等落盘） */
    fun save(context: Context, settings: ScheduleBackgroundSettings) {
        prefs(context).edit()
            .putString(KEY_MODE, settings.mode.name)
            .putString(KEY_IMAGE, settings.image)
            .putFloat(KEY_DIM, settings.dim)
            .putFloat(KEY_BLUR, settings.blur)
            .apply()
    }

    /**
     * 从相册 URI 导入自定义背景图（解码转正、最长边压进 2048 后 JPEG 落盘）。
     * 返回新文件名；失败返回 null。涉及位图解码与写盘，必须在 IO 线程调用。
     */
    fun importImage(context: Context, uri: Uri): String? =
        BackgroundImageImporter.import(context, uri, imageDir(context))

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
 * 课表页背景图图层：铺满内容区画图片（可模糊），再叠一层黑色压暗遮罩（浓度 [dim]）——
 * 图片不再原样透出，网格线、日期带与课程卡各自负责自身可读性（网格线在图片上另取
 * `onPrimaryContainer`，课程卡走磨砂）。遮罩画在图片之上、打磨砂采样之内：课程卡与
 * 顶栏的磨砂采到的就是压暗后的照片。
 * 跟随模式复用日程页图库文件（文件缺失回退默认台历图），自定义模式只认自己的副本
 * （缺失时不画图，整层留空）。
 *
 * [dim] / [blur] 传 State 而非 Float：滑条拖动是连续变化，值在绘制期读取——只重绘
 * 本层，不重组背景与课表整页。[blur] 只虚化照片本身（压暗遮罩叠在模糊之上不受影响），
 * 按比例映射 0–[ScheduleBackgroundSettings.BlurRadiusDp] dp 模糊半径；API 31 以下
 * 没有 RenderEffect，原图直出（设置页同时隐藏模糊滑条）。
 *
 * [hazeState] 非空时把本层注册成独立采样源（只含图片与遮罩，不含网格与卡片）：课程卡的
 * 磨砂效果按这个 state 采样，卡下就是模糊后的照片；与页面级采样源（顶栏磨砂用）
 * 分开，卡内效果不会把整块网格采进去。
 */
@Composable
internal fun ScheduleBackgroundLayer(
    mode: ScheduleBackgroundMode,
    customImage: String?,
    followDayImage: String?,
    dim: State<Float>,
    blur: State<Float>,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    if (mode == ScheduleBackgroundMode.None) return
    val context = LocalContext.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .then(if (hazeState != null) Modifier.hazeSource(hazeState) else Modifier),
    ) {
        // 图片子树整体虚化：压暗遮罩是兄弟节点，叠在模糊之上
        Box(
            Modifier
                .fillMaxSize()
                .backgroundBlur(blur),
        ) {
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
                            modifier = Modifier.fillMaxSize(),
                        )
                    } else {
                        Image(
                            painter = painterResource(R.drawable.bg_day_default),
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }

                ScheduleBackgroundMode.None -> Unit
            }
        }
        // 压暗遮罩：浓度在绘制期读，滑条拖动只重绘不重组
        Box(
            Modifier
                .matchParentSize()
                .drawBehind {
                    drawRect(Color.Black.copy(alpha = dim.value.coerceIn(0f, 1f)))
                },
        )
    }
}

/**
 * 背景图模糊：API 31+（RenderEffect）按 [blur] 比例虚化，半径 0–30dp
 * （[ScheduleBackgroundSettings.BlurRadiusDp]）。值在 graphicsLayer 块内读取（绘制期），
 * 滑块拖动只失效本图层、不重组页面。边缘用 [TileMode.Clamp]：照片铺满整层，模糊取样
 * 到边界时沿用边缘像素，不会在屏幕边缘出现半透明渐隐。API 31 以下无 RenderEffect，
 * 原图直出。
 */
private fun Modifier.backgroundBlur(blur: State<Float>): Modifier =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        graphicsLayer {
            val fraction = blur.value.coerceIn(0f, ScheduleBackgroundSettings.BlurMax)
            val blurPx = ScheduleBackgroundSettings.BlurRadiusDp.dp.toPx() * fraction
            renderEffect = if (blurPx > 0.01f) {
                BlurEffect(blurPx, blurPx, TileMode.Clamp)
            } else {
                null
            }
        }
    } else {
        this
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
