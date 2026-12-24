package com.fangyi.freshui.effect

import android.graphics.Bitmap
import android.graphics.BlurMaskFilter
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.currentMaterialMode
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.toHslColor
import com.kyant.shapes.Capsule
import com.kyant.shapes.Rectangle
import com.kyant.shapes.RectangleCornerRadii
import com.kyant.shapes.RoundedCornerStyle
import com.kyant.shapes.RoundedRectangularShape
import com.kyant.shapes.RoundedRectangle
import com.kyant.shapes.UnevenRoundedRectangle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.glass.ContinuousCurvatureShape
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.CurvatureCornerStyle
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.prewarmGlassShaders
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 全 app 唯一的材质层入口（玻璃 / 磨砂 / 普通三态，模式由 `theme/LocalMaterialMode.kt` 下发）：
 * - [activeMaterialMode] 解析某个表面的有效材质（无采样状态 / API < 31 → Plain）；
 *   `!= Plain` 管材质底材 / 染色 / 内容色 / 投影档，`== Glass` 只决定是否走 Haze Glass
 *   材质底材（折射等玻璃光学）。形状不再是材质分叉：三材质共用同一个 kyant shapes 形状
 *   （[glassSurface] / [hazeGlassStyle] 单一 `shape: Shape`）——Glass 经 Haze 原生
 *   `ContinuousCurvatureShape` 按同一套 kyant 曲线渲染，磨砂 / 普通直接用形状自己的
 *   `createOutline`；边光仅 Glass / Frosted 绘制（Plain 不画），指尖光斑 / 液态形变 /
 *   Q 弹按压三材质共用，不按材质门控；
 * - 玻璃观感参数 [hazeGlassStyle]——弹层玻璃卡、顶栏胶囊、导航胶囊、浮层按钮、搜索框 /
 *   地址栏等全部走它，改一处全局生效；
 * - 卡面组件 [HazeGlassSurface]（自带边光，缩放补偿宿主另见 [HazeGlassOutline]）；
 * - 按钮 / 胶囊的底材 `Modifier.glassSurface`——Plain 实心、Frosted 普通高斯模糊 + 同款染色、
 *   Glass Haze Glass，三态一次接好（磨砂样式见 [hazeFrostedStyle] / [hazeFrostedCardStyle]）；
 *   三态共用同一套指尖光斑（边光另由 Glass / Frosted 绘制）。
 *
 * 技术路线：Haze 的 Glass 管线——源在主窗口、效果在 Popup / Dialog 窗口时，由 Haze 核心的
 * Screen 定位策略自动升格采样（HazePositionStrategy）。采样输入一律经 [hazeSources] 构造
 * （Behind 选择，见 docs/AGENTS.md），跨窗口 / 同窗口同一套接线。
 *
 * 样式以 [GlassStyle.regular] 为底（内置响应式光学：折射、rim、specular 等），
 * 但**外观参数全部显式接管**——Haze 的内建 regular 预设按系统 uiMode
 * （LocalConfiguration）选深浅，与应用内手动主题可能不一致；其深色预设还带
 * contrast −0.31 / whitePoint −0.23 / chroma ×1.25，会把玻璃往中灰压。这里把
 * 差异通道全部写死，深浅只由主题令牌控制：
 * - shape：单一 `shape: Shape?`，默认 kyant `RoundedRectangle(cornerRadius × cornerScale)`
 *   （16dp，见 [HazeGlassCornerRadius]）。传入的 kyant 形状（`RoundedRectangle` /
 *   `UnevenRoundedRectangle` / `Capsule` / `Rectangle`）经 [toHazeGlassShape] 映射为 Haze
 *   原生零误差形状 [ContinuousCurvatureShape]——Haze 以 kyant 1.2.1 的三段三次贝塞尔逐点
 *   复刻，Glass 的遮罩 / 折射 / 照明 / 边光与 shapes 库的 `createOutline` 零误差重合；
 *   旧 `ContinuousRoundedCornerShape` / `RoundedCornerShape` 原样透传（兼容旧调用）；
 *   其它任何 `Shape` 明确抛 `IllegalArgumentException`（不静默回退、不近似）；
 * - optics：模糊半径固定 [HazeGlassBlurRadius]，depth 固定 1（纯模糊输入）——内置
 *   regular 的深度是按最短边响应式的（0.65→1），小尺寸表面落在插值区会把清晰背景混进
 *   材质，背后文字出现「轮廓清晰的残影」；
 * - 染纱：默认取 `freshColors.glassTint`（含 alpha）——浅色白 50% 奶白，深色纯黑 50%
 *   压暗；[tint] 非空时用调用方颜色（如导航选中蓝玻璃，浓度已烘进 alpha）；
 * - specular / ambient：强度分别取 `freshColors.glassSpecular` / `glassAmbient` 的
 *   alpha（浅 48% / 15%，深 onSurface 20% / 20%）；色散保持关闭（强度 0）；
 * - contrast / whitePoint / chromaMultiplier 固定中性值（0 / 0 / 1），
 *   不再继承内建预设的深浅差异；
 * - 描边：显式关掉 regular 内置的黑色 edgeOutline 与 edgeShadow（透明 + 0dp）——
 *   Haze 的 edgeOutline 画在形状外侧，会被外层形状 clip 裁掉；
 * - 边光：Haze 内置 rim 颜色固定白（`vec3(highlight)`）、沿边只有上下权重，无颜色变化，
 *   一律显式关闭；改由 [HazeGlassSurface] / `glassSurface` / [HazeGlassOutline] 自绘
 *   **加色边光**（`BlendMode.Plus` + 轮廓法向受光，对齐 AndroidLiquidGlass Highlight）——
 *   圆角矩形 SDF 外法向与光源方向点乘（`|N·L|^falloff`），直边均匀受光、正对光源的圆角
 *   最亮、相反方向隐没；固定左上光源按 LiquidGlass Default 等权（`|N·L|`），指尖光源
 *   按按压 × 距离斜坡交叉淡变（近端全亮、对侧 0.55 轻回亮）。描边为完整轮廓 `2×` 线宽
 *   居中描边裁进形状 + `BlurMaskFilter` 真模糊（线宽 1dp / 模糊 0.5dp，模糊比例同 LiquidGlass
 *   `width/2`）；API 33+ 走 AGSL 法向着色器，31–32 退回纯色模糊描边。光色对齐「同色相的
 *   光」：彩色染色不向白混，保留色相并拔高饱和度与明度（蓝玻璃边光明显更蓝更亮，像光
 *   照亮而不是傻白），中性染色向白混 60%（白面白边 / 深色面灰边）；彩色边光峰值 90%、
 *   中性 70%，两者都随染色叠加在染纱后的玻璃面上。
 *   specular 方向对齐旧 backdrop：exponent 24 → 14（比预设更宽柔、比 10 更集中）、
 *   光源移左上形成斜向反光。边光常亮、随所在图层缩放（不做渐入）。
 *
 * [cornerScale] 服务缩放动画的形状跟卡补偿（见 PopupGlassCard 的
 * glassMotionCompensation）：圆角逐帧取 `cornerRadius × cornerScale()`，让玻璃材质轮廓在
 * 采样钉住背景的同时仍贴住缩放后的卡缘（弹层玻璃卡传
 * `rememberGlassCornerScale(blurScale, liquid)`：外层弹层缩放 × 液态形变两轴均值，
 * 与 PopupGlassCard 的采样补偿同源）。lambda 在 Style 求值块内逐帧读取、每次重解析都按
 * 当前缩放重建 kyant 形状：`RoundedRectangle` 缩放 `cornerRadius`、
 * `UnevenRoundedRectangle` 逐角缩放 `cornerRadii`，`Capsule` 半径由尺寸决定不缩放参数
 * （见 [scaledForCornerScale]）；null 表示恒 1。[shape] 非空时同样按该规则缩放，
 * [cornerRadius] 只作默认形状半径。
 * [baseColor] 非空时作为「采样透明区底色」合成在采样内容之后（见下）；null = 不补，
 * 由卡面子层自绘底色（弹层玻璃卡）。
 *
 * 玻璃输出 α 跟随采样 α：源在玻璃背后没有内容时（顶栏下方内容未滚到、卡片留白），
 * 材质整块透明、染色不可见。按钮 / 胶囊一律传不透明的 [baseColor] 兜底；玻璃卡
 * （[HazeGlassSurface]）保持 null——卡壳自身画了不透明底色。
 *
 * haze-glass 的 Style 按 identity（合并后按各部分）比较，每次重组新建会让效果重解析，
 * 必须 remember；参数变化才重建。
 */
@Composable
fun hazeGlassStyle(
    blurRadius: Dp = HazeGlassBlurRadius,
    cornerRadius: Dp = HazeGlassCornerRadius,
    cornerScale: (() -> Float)? = null,
    shape: Shape? = null,
    tint: Color? = null,
    baseColor: Color? = null,
): GlassStyle {
    val glassTint = tint ?: MaterialTheme.freshColors.glassTint
    val glassSpecular = MaterialTheme.freshColors.glassSpecular
    val glassAmbient = MaterialTheme.freshColors.glassAmbient
    return remember(
        blurRadius, cornerRadius, cornerScale, shape, glassTint, baseColor,
        glassSpecular, glassAmbient,
    ) {
        GlassStyle.regular.then {
            // 圆角随缩放补偿逐帧取值（动画过冲也只在小范围，coerce 兜住异常输入）。
            // 默认形状 = kyant RoundedRectangle(cornerRadius)；调用方传入的 kyant 形状同样按
            // scale 缩放圆角参数（Capsule 半径由尺寸决定、不缩放），再映射为 Haze 原生零误差
            // 形状——缩放动画期间圆角始终等于 cornerRadius × cornerScale，与采样补偿同源
            val scale = (cornerScale?.invoke() ?: 1f).coerceIn(0f, 4f)
            val resolvedShape = (shape ?: RoundedRectangle(cornerRadius)).scaledForCornerScale(scale)
            // Haze 的 shape(...) 按具体类型分重载：映射结果只可能是 Haze 的三种形状
            when (val hazeShape = resolvedShape.toHazeGlassShape()) {
                is ContinuousCurvatureShape -> shape(hazeShape)
                is ContinuousRoundedCornerShape -> shape(hazeShape)
                is RoundedCornerShape -> shape(hazeShape)
                else -> error("unreachable: ${hazeShape::class.qualifiedName}")
            }
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(blurRadius),
                    // 纯模糊输入：不混入清晰背景，避免背后文字出现轮廓残影
                    depth = OpticalSizeValue.Fixed(1f),
                )
            }
            // 采样透明区补底色：Haze 玻璃输出 α 跟随采样 α，源在玻璃背后没有内容时
            // （顶栏下方未滚到内容、卡片留白）整块材质会是透明的——底色不补，染色就
            // 完全看不见、按钮只剩一圈描边。null = 不补（卡面子层自绘底色，如弹层玻璃卡）
            if (baseColor != null) backgroundColor(baseColor)
            // 染纱与高光强度全部取主题令牌（含 alpha），深浅只由令牌控制
            tint(glassTint)
            specularIntensity(glassSpecular.alpha)
            ambientResponse(glassAmbient.alpha)
            // 解耦 Haze 内建预设对系统 uiMode 的依赖：固定中性对比度 / 白点 / 彩度，
            // 去掉深色预设的 -0.31 / -0.23 / 1.25（会把玻璃往灰里压）
            contrast(0f)
            whitePoint(0f)
            chromaMultiplier(1f)
            // 去掉黑色描边与暗边；Haze rim 固定白、无颜色变化，也一并关掉——
            // 边光由自绘层补齐（drawGlassEdgeLight）
            edgeOutline(Color.Transparent, 0.dp)
            edgeShadow(Color.Transparent)
            rimHighlight(0f, 0.dp, sides = 0f)
            // 方向性柔光对齐旧 backdrop 的 Highlight.Default：
            // 内建预设 24 的光斑太锐，14 比预设更宽柔、比 10 更集中；
            // 光源移左上形成斜向反光
            specularExponent(14f)
            lightPosition(Alignment.TopStart)
        }
    }
}

/**
 * 把调用方传入的形状映射成 Haze Glass 可渲染的形状（仅 freshui 内部使用，不把 kyant 类型
 * 带进 Haze 公共 API）：
 * - kyant [RoundedRectangle] / [UnevenRoundedRectangle]：按相同圆角与风格映射为 Haze
 *   [ContinuousCurvatureShape]——Haze 以 kyant 1.2.1 的三段三次贝塞尔逐点复刻，Glass 的
 *   遮罩 / 折射 / 照明 / 边光与 shapes 库的 `createOutline` 零误差重合；
 * - [Capsule]：映射为 `percent = 50` 的 [ContinuousCurvatureShape]（短边一半作半径：方形即
 *   正圆、非方形为各向异性连续端，与 [Capsule] 的轮廓一致）；
 * - [Rectangle]：映射为零圆角 [ContinuousCurvatureShape]（矩形快路径，走圆形着色器）；
 * - 旧形状 [ContinuousRoundedCornerShape] / [RoundedCornerShape] 原样透传（兼容旧调用）；
 * - 其它任何 [Shape] 直接抛 [IllegalArgumentException]（不静默回退、不近似）。
 */
internal fun Shape.toHazeGlassShape(): Shape = when (this) {
    is RoundedRectangle -> ContinuousCurvatureShape(
        CornerSize(cornerRadius),
        style = style.toHazeCurvatureStyle(),
    )
    is UnevenRoundedRectangle -> ContinuousCurvatureShape(
        topStart = CornerSize(cornerRadii.topStart),
        topEnd = CornerSize(cornerRadii.topEnd),
        bottomEnd = CornerSize(cornerRadii.bottomEnd),
        bottomStart = CornerSize(cornerRadii.bottomStart),
        style = style.toHazeCurvatureStyle(),
    )
    is Capsule -> ContinuousCurvatureShape(percent = 50, style = style.toHazeCurvatureStyle())
    Rectangle -> ContinuousCurvatureShape(0.dp, style = CurvatureCornerStyle.Circular)
    is ContinuousRoundedCornerShape -> this
    is RoundedCornerShape -> this
    else -> throw IllegalArgumentException(
        "glassSurface / hazeGlassStyle 只支持 kyant shapes（RoundedRectangle / " +
            "UnevenRoundedRectangle / Capsule / Rectangle）或 Haze 旧形状" +
            "（ContinuousRoundedCornerShape / RoundedCornerShape），不支持 " +
            (this::class.qualifiedName ?: this::class.simpleName),
    )
}

private fun RoundedCornerStyle.toHazeCurvatureStyle(): CurvatureCornerStyle = when (this) {
    RoundedCornerStyle.Circular -> CurvatureCornerStyle.Circular
    RoundedCornerStyle.Continuous -> CurvatureCornerStyle.Continuous
}

/**
 * 按缩放补偿因子 [scale] 缩放形状圆角参数：kyant [RoundedRectangle] 缩放 `cornerRadius`，
 * [UnevenRoundedRectangle] 逐角缩放 `cornerRadii`；[Capsule] 半径由尺寸决定、参数不缩放，
 * 其余形状（[Rectangle] / 旧形状）原样返回。
 */
internal fun Shape.scaledForCornerScale(scale: Float): Shape = when (this) {
    is RoundedRectangle -> copy(cornerRadius = cornerRadius * scale)
    is UnevenRoundedRectangle -> copy(
        cornerRadii = RectangleCornerRadii(
            topStart = cornerRadii.topStart * scale,
            topEnd = cornerRadii.topEnd * scale,
            bottomEnd = cornerRadii.bottomEnd * scale,
            bottomStart = cornerRadii.bottomStart * scale,
        ),
    )
    else -> this
}

/**
 * 某个表面实际生效的材质模式：没有采样状态（[state] 为 null）时无论宿主选择什么都退回
 * [MaterialMode.Plain]——玻璃与磨砂都必须有 Haze 采样源才能出材质；否则返回
 * [currentMaterialMode]（含 API 31+ 门控）。
 *
 * 组件与宿主自定义表面统一用它解析三态：
 * - `activeMaterialMode(state) != Plain`：有材质（玻璃 / 磨砂）——材质底材、染色、内容色、
 *   投影档、采样源门控；
 * - `activeMaterialMode(state) == Glass`：只决定材质底材是否走 Haze Glass（折射 / 玻璃光学 /
 *   玻璃卡形状跟卡补偿）；形状三材质共用同一个 kyant 形状（不再按材质切换）；指尖光斑、
 *   液态形变、Q 弹按压三材质共用，边光仅 Glass / Frosted 绘制（Plain 不画），均不受它门控。
 * 不要再用 `hazeState != null` 当玻璃开关。
 */
@Composable
public fun activeMaterialMode(state: HazeState?): MaterialMode =
    if (state == null) MaterialMode.Plain else currentMaterialMode()

/**
 * 后台预热玻璃材质的 Haze 运行时着色器：把 SkSL 的一次性编译从首帧绘制挪到调用线程。
 *
 * 玻璃（尤其零误差连续曲率形状）的运行时着色器编译较重，切换材质或首次打开带玻璃的
 * 界面时若在主线程临时编译会明显卡顿；这里同时预热自绘边光的法向受光 AGSL 着色器。
 * 只预热 SkSL 编译，GPU 管线仍由 HWUI 在首次绘制时创建。
 * 编译结果进程内复用、重复/并发调用安全。本函数会阻塞调用线程，请在后台线程调用；
 * API < 33 等无运行时着色器支持的平台直接返回。
 */
public fun prewarmHazeGlassShaders(): Unit {
    prewarmGlassShaders()
    obtainGlassEdgeLightShader()
}

/**
 * 默认玻璃模糊半径（4dp）：顶栏 / 导航胶囊、浮层按钮、搜索框 / 地址栏等按钮级玻璃取这一档。
 * 小尺寸控件不单独降档——同一套材质是「全项目同一玻璃」的前提。
 */
internal val HazeGlassBlurRadius: Dp = 4.dp

/**
 * 弹层玻璃卡（[com.fangyi.freshui.component.PopupMenuCard] 与课表周数选择弹窗）的模糊半径：
 * 卡片面积大、背后内容密，取更深一档 10dp 保证卡面可读；按钮级玻璃仍用
 * [HazeGlassBlurRadius]（4dp）。
 */
val HazeGlassCardBlurRadius: Dp = 10.dp

/** 玻璃卡（非胶囊）的默认圆角（[hazeGlassStyle] 未传 shape 时的默认形状半径）；胶囊 / 圆形组件传 [PillShape]。 */
internal val HazeGlassCornerRadius: Dp = 16.dp

/**
 * 玻璃自绘边光的线宽（1dp）：机制对齐 AndroidLiquidGlass `Highlight`（完整轮廓 `2×`
 * 线宽居中描边、裁进形状只留内侧 + 模糊柔光），但线宽不做 LiquidGlass 默认的 0.5dp——
 * 在 Classpp 上比原先标定的 1dp 主亮线 + 柔光明显更细，这里保持 1dp 观感厚度。
 */
private val HazeGlassEdgeLightWidth: Dp = 1.dp

/** 边光模糊半径（= 线宽 / 2，对齐 LiquidGlass 的 `blurRadius = width / 2`）：把内缘亮线揉成连续衰减的柔光。 */
private val HazeGlassEdgeLightBlurRadius: Dp = HazeGlassEdgeLightWidth / 2f

/** 不透明卡面四周边光（[glassCardEdgeLight]）的亮线宽度：仍取 1dp，不随玻璃边光收细。 */
private val HazeGlassCardEdgeLightWidth: Dp = 1.dp

/**
 * 玻璃自绘边光的中性强度：恒取浅色档 70%（深色不再降档到 20%——那一档几乎不可见）；
 * 彩色染色另见 [HazeGlassEdgeLightTintIntensity]。
 */
private const val HazeGlassEdgeLightIntensity = 0.70f

/**
 * 彩色染色边光强度（0.90）：彩色光自身的亮度低于纯白，按 0.70 加色时「提亮/发光」不足；
 * 抬高到 0.90 才能像光一样把有色玻璃照亮，同时保持同色相不洗白。
 */
private const val HazeGlassEdgeLightTintIntensity = 0.90f

/**
 * 玻璃自绘边光峰值 = 颜色 alpha × 此系数（1.0 不额外衰减）：中性 70%、彩色 90%。
 *
 * LiquidGlass `Highlight.Default` 是白色 50%；Classpp 采用同色相的有色光，峰值需更高
 * 才能补足彩色光亮度（见 [HazeGlassEdgeLightTintIntensity]），直边受光 `0.707 × 峰值`。
 */
private const val HazeGlassEdgeLightPeakScale = 1.0f

/** 卡面四周边光（[glassCardEdgeLight]）沿用原 0.7 档峰值，不随玻璃自绘边光上探。 */
private const val HazeGlassCardEdgeLightPeakScale = 0.7f

/** 中性染色的向白混合比例——「染色提亮」的基本盘：白面出白边、深色面出灰边。 */
private const val HazeGlassEdgeLightWhiten = 0.6f

/** 全饱和染色的向白混合比例：比中性少混白、保留更多染色本色（蓝 / 红玻璃的染色感更明显）。 */
private const val HazeGlassEdgeLightWhitenTinted = 0.45f

/** 边光「彩色染色」的 HSL 饱和度阈值：低于此值按中性白 / 灰边处理。 */
private const val HazeGlassEdgeLightNeutralMaxSaturation = 0.15f

/** 彩色边光的 HSL 饱和度增益 / 补量：把染色色度拔满，边缘读作同色相的光而非混白的浅色。 */
private const val HazeGlassEdgeLightTintSaturationGain = 1.35f
private const val HazeGlassEdgeLightTintSaturationBoost = 0.15f

/** 彩色边光的 HSL 明度下限：提亮到发光色，但不向白混（避免「傻白」）。 */
private const val HazeGlassEdgeLightTintLightness = 0.68f

/**
 * 不透明卡面边光（[glassTopEdgeLight] / [glassCardEdgeLight]）的默认取色：由卡面底色
 * 向白色混合（中性 60% / 彩色 45%），保持既有卡面观感。
 */
private fun defaultGlassEdgeLightColor(base: Color): Color {
    val opaque = base.copy(alpha = 1f)
    val whiten = HazeGlassEdgeLightWhiten -
        (HazeGlassEdgeLightWhiten - HazeGlassEdgeLightWhitenTinted) * opaque.toHslColor().saturation
    return lerp(opaque, Color.White, whiten)
        .copy(alpha = HazeGlassEdgeLightIntensity)
}

/**
 * 玻璃自绘边光的默认取色（[HazeGlassSurface] / `glassSurface` / [HazeGlassOutline]）：
 * - **彩色染色**（如蓝色胶囊玻璃）→ 同色相的光：不向白混，保留色相并拔高 HSL 饱和度与
 *   明度，让蓝玻璃边光明显更蓝、更亮，像光打在有色玻璃上（混白会发灰、变成「傻白」）；
 * - **中性染色**（白面 / 深色玻璃卡灰边）→ 仍向白混合 60%，保持原有中性边观感。
 * 强度：中性 [HazeGlassEdgeLightIntensity]，彩色 [HazeGlassEdgeLightTintIntensity]。
 */
private fun defaultGlassHighlightColor(base: Color): Color {
    val opaque = base.copy(alpha = 1f)
    val hsl = opaque.toHslColor()
    if (hsl.saturation < HazeGlassEdgeLightNeutralMaxSaturation) {
        return lerp(opaque, Color.White, HazeGlassEdgeLightWhiten)
            .copy(alpha = HazeGlassEdgeLightIntensity)
    }
    val saturation = (hsl.saturation * HazeGlassEdgeLightTintSaturationGain +
        HazeGlassEdgeLightTintSaturationBoost).coerceAtMost(1f)
    val lightness = maxOf(hsl.lightness, HazeGlassEdgeLightTintLightness)
    return Color.hsl(
        hue = hsl.hue,
        saturation = saturation,
        lightness = lightness,
    ).copy(alpha = HazeGlassEdgeLightTintIntensity)
}

/** 卡面四周边光定向渐变近端（左上）权重：80%。 */
private const val HazeGlassEdgeLightStartRatio = 0.8f

/** 卡面四周边光定向渐变中段隐没线权重：10%（玻璃法向受光在相反法向处归零）。 */
private const val HazeGlassEdgeLightMidRatio = 0.1f

/** 卡面四周边光定向渐变远端（右下）权重：75%，与左上主光形成呼应。 */
private const val HazeGlassEdgeLightEndRatio = 0.75f

/**
 * 法向受光的固定左上光源权重：对齐 LiquidGlass `HighlightStyle.Default` 等权——受光强度
 * 完全由 `|N·L|` 决定（直边 0.707、正对光源圆角 1、相反法向 0），不再额外衰减。
 */
private const val HazeGlassEdgeLightFixedNearRatio = 1f
private const val HazeGlassEdgeLightFixedFarRatio = 1f

/**
 * 指向指尖时的近 / 远端权重：近端全亮、远端轻微回亮（1 / 0.55），比固定光源更
 * 「近亮远暗」——光源是一个点而不是一个方向。中段由法向受光自然归零。
 */
private const val HazeGlassDirectedNearRatio = 1f
private const val HazeGlassDirectedEndRatio = 0.55f

/** 法向受光的 falloff（对齐 LiquidGlass Highlight 默认 1：|N·L| 线性受光）。 */
private const val HazeGlassEdgeLightFalloff = 1f

/** 固定光源方向分量：指向左上角（45° 斜向受光，与 LiquidGlass Highlight 默认角度一致）。 */
private const val HazeGlassEdgeLightFixedDirComponent = 0.70710677f

/** 固定左上光源方向（单位向量，指向光源）。 */
private val HazeGlassEdgeLightFixedDirection = Offset(
    -HazeGlassEdgeLightFixedDirComponent,
    -HazeGlassEdgeLightFixedDirComponent,
)

/** 光源方向的最短判定长度（px）：指尖压在卡面中心时退回固定左上方向。 */
private const val HazeGlassEdgeLightDirectionMinLength = 1e-4f

/**
 * 指尖离卡面中心的「满权重」半径（相对短边）：再近一点指向权重开始衰减，正中心为 0。
 *
 * **不是硬阈值**：早先死区边界上直接返回固定轴，按住划过中心会看到边光「啪」地换方向。
 * 现在死区以内权重恒 0（等价于旧的固定左上），死区外再用 [HazeGlassLightOriginRamp]
 * 宽的斜坡爬到 1——两端导数为 0，穿出死区时不抖。
 */
private const val HazeGlassLightOriginDeadZone = 0.15f

/** 指向权重的斜坡宽度（相对短边）：死区外再走这么远才到满权重。 */
private const val HazeGlassLightOriginRamp = 0.05f

/**
 * 玻璃边光的 AGSL 着色器（受光模型对齐 AndroidLiquidGlass `HighlightStyle.Default`，
 * Apache-2.0）：圆角矩形 SDF 梯度给出逐像素外法向，受光强度 = |N·L|^falloff 再按
 * 近 / 远侧权重缩放；`gradRadius = min(radius * 1.5, 短边/2)` 放大 SDF 圆角，让圆角
 * 法向过渡更平缓。固定左上光源与指尖光源两套方向按 weight 交叉淡变。
 */
private const val GlassEdgeLightShaderString = """
uniform float2 size;
uniform float4 cornerRadii;
uniform float4 color;
uniform float falloff;
uniform float2 fixedDir;
uniform float2 touchDir;
uniform float4 scales;
uniform float weight;

float radiusAt(float2 centeredCoord, float4 radii) {
    if (centeredCoord.x >= 0.0) {
        if (centeredCoord.y <= 0.0) return radii.y;
        else return radii.z;
    } else {
        if (centeredCoord.y <= 0.0) return radii.x;
        else return radii.w;
    }
}

float2 gradSdRoundedRect(float2 coord, float2 halfSize, float radius) {
    float2 cornerCoord = abs(coord) - (halfSize - float2(radius));
    if (cornerCoord.x > 0.0 || cornerCoord.y > 0.0) {
        return sign(coord) * normalize(max(cornerCoord, 0.0));
    } else {
        float gradX = step(cornerCoord.y, cornerCoord.x);
        return sign(coord) * float2(gradX, 1.0 - gradX);
    }
}

half4 main(float2 coord) {
    float2 halfSize = size * 0.5;
    float2 centeredCoord = coord - halfSize;
    float radius = radiusAt(centeredCoord, cornerRadii);
    float gradRadius = min(radius * 1.5, min(halfSize.x, halfSize.y));
    float2 grad = gradSdRoundedRect(centeredCoord, halfSize, gradRadius);
    float fixedD = dot(grad, fixedDir);
    float touchD = dot(grad, touchDir);
    float fixedIntensity = pow(abs(fixedD), falloff) * (fixedD >= 0.0 ? scales.x : scales.y);
    float touchIntensity = pow(abs(touchD), falloff) * (touchD >= 0.0 ? scales.z : scales.w);
    float intensity = mix(fixedIntensity, touchIntensity, weight);
    return half4(color.rgb * intensity, intensity);
}
"""

/**
 * 进程内共享的边光着色器程序（分编译一次；setUniform 只在记录绘制时调用，绘制操作会
 * 快照 uniform，与 Haze 共享 RuntimeShader 的方式一致）。编译失败返回 null，绘制退回
 * 纯色模糊描边。
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private object GlassEdgeLightShaderHolder {
    private val lock = Any()
    @Volatile private var attempted = false
    @Volatile private var shader: android.graphics.RuntimeShader? = null

    fun obtain(): android.graphics.RuntimeShader? {
        shader?.let { return it }
        if (attempted) return null
        synchronized(lock) {
            if (!attempted) {
                shader = runCatching { android.graphics.RuntimeShader(GlassEdgeLightShaderString) }
                    .getOrNull()
                attempted = true
            }
        }
        return shader
    }
}

/** API 33+ 取得共享边光着色器；更低版本返回 null（退回纯色模糊描边）。 */
private fun obtainGlassEdgeLightShader(): android.graphics.RuntimeShader? =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        GlassEdgeLightShaderHolder.obtain()
    } else {
        null
    }

/** 指尖光斑：半径取短边的 0.9 倍，随强度从 20% 长到 100%。 */
private const val HazeGlassSpotRadiusRatio = 0.9f
private const val HazeGlassSpotStartRatio = 0.2f

/** 指尖光斑峰值：边光强度的 30%，明显可见但不把底下的图文洗白。 */
private const val HazeGlassSpotPeak = 0.30f

/**
 * 松手后的扩散倍率：半径在淡出中从 1 倍扩到约 2.2 倍（`0.2 + 2 × 1`），
 * 读作抬手后余光散开，而不是光斑原地收缩熄灭。
 */
private const val HazeGlassSpotReleaseSpread = 2f

/** 指尖光斑径向渐变的两个内档：中心满强度、0.55 处衰减到 35%、边缘归零。 */
private const val HazeGlassSpotMidStop = 0.55f
private const val HazeGlassSpotMidRatio = 0.35f

/**
 * 按钮 / 胶囊玻璃的默认染色浓度：未显式传 tint 时 `containerColor` 按这档染色
 * （迁移前 backdrop 的 Pill 档同值）。显式 tint 自带浓度、不在此覆盖（导航选中 0.70 /
 * 未选 0.55）；玻璃卡不算按钮，走 [hazeGlassStyle] 的 `glassTint` 令牌浓度。
 */
internal val HazeGlassButtonTintAlpha: Float = 0.70f

/**
 * 可复用的玻璃表层：把玻璃材质与自绘边光一次接好，通常作为卡片的背景层使用——
 * 放在底色之上、内容之下，`Modifier.matchParentSize()` 铺满卡片：
 *
 * ```kotlin
 * Box(Modifier.clip(shape).background(surface)) {
 *     HazeGlassSurface(
 *         input = hazeSources(hazeState),
 *         shape = shape,
 *         modifier = Modifier.matchParentSize(),
 *     )
 *     content()
 * }
 * ```
 *
 * [input] 统一经 [hazeSources] 构造（采样 z 序约定见 docs/AGENTS.md）；
 * [edgeLightColor] 默认由玻璃染纱 `freshColors.glassTint` 向白色混合取色（浅色白 / 深色灰），
 * 强度恒取浅色档、深色下不再变暗：以 `BlendMode.Plus` 叠在材质上（轮廓法向受光 +
 * 模糊柔光，对齐 AndroidLiquidGlass Highlight）——加色光随染色提亮，复杂背景上不会像
 * 固定白描边；传 `Color.Transparent` 关闭。Haze 内置 rim 固定白、edgeOutline 又画在形状
 * 外侧会被 clip 裁掉，故边光在层内自绘。
 *
 * 玻璃层自身不做采样补偿：Haze 的材质轮廓（rim / 折射边）画在子层形状边界上，
 * 直接反向缩放会把轮廓钉在静止位置。需要缩放动画的宿主用「布局尺寸随缩放取
 * s × 卡面 + 1/s 反向缩放」的形状跟卡方案（见 PopupGlassCard 的
 * glassMotionCompensation），把 [hazeGlassStyle] 的 `cornerScale` 接同一缩放值，
 * 并把边光改挂到随卡缩放的图层（[HazeGlassOutline]）。
 *
 * 指尖（液态）参数全部是可空 lambda、在绘制阶段才求值，静止时传 null 即与既有观感
 * 逐像素一致：
 * - [lightOrigin]：指尖在卡面局部坐标系的 px 位置。非空时边光光源方向由它反推
 *   （从卡面中心指向指尖，受光侧转向指尖），并成为光斑中心；
 * - [spotStrength]：光斑强度 0..1（一般接按压进度），0 或 null 不画光斑；
 * - [spotSpread]：松手后的扩散进度 0..1，让光斑在淡出中向外散开。
 *
 * 光斑画在内容之下、边光画在内容之上——顺序反了会把内容一起加色洗白。
 *
 * [performanceMode]：弹层玻璃卡传 [HazePerformanceMode.Quality]——Balanced 把玻璃输入
 * 采样降到约 0.79x，且宽模糊走「降采样副本」链（源先缩小约 5 倍、模糊后再放大叠回），
 * 而玻璃卡的形状跟卡补偿会逐帧改节点几何，采样相位每帧漂移，文字这类高频背景在进出场
 * 与拖拽动画里会闪；Quality 为全分辨率输入采样 + 平台全分辨率模糊链，无降采样相位抖动。
 * 按钮 / 胶囊的几何不逐帧重排（走 `glassSurface` 的 Balanced），不在此列。
 */
@Composable
internal fun HazeGlassSurface(
    input: HazeInput,
    shape: Shape,
    modifier: Modifier = Modifier,
    style: GlassStyle = hazeGlassStyle(),
    performanceMode: HazePerformanceMode = HazePerformanceMode.Balanced,
    edgeLightColor: Color = defaultGlassHighlightColor(MaterialTheme.freshColors.glassTint),
    lightOrigin: (() -> Offset)? = null,
    spotStrength: (() -> Float)? = null,
    spotSpread: (() -> Float)? = null,
) {
    Box(
        modifier = modifier
            .hazeGlass(
                input = input,
                style = style,
                performanceMode = performanceMode,
            )
            .glassHighlights(shape, edgeLightColor, lightOrigin, spotStrength, spotSpread),
    )
}

/**
 * 按钮 / 胶囊等表面的统一材质底材（玻璃 / 磨砂 / 普通三态，全 app 共用一套参数）；
 * 门控收在本函数内（[currentMaterialMode] + [state]）：
 * - [state] 为 null、API < 31 或当前材质为 [MaterialMode.Plain]：维持实心底
 *   [Modifier.background]（形状用 [shape]）；
 * - [MaterialMode.Glass]：Haze Glass 出底——采样内容裁进 [shape]、表面叠染色，与
 *   [HazeGlassSurface] 同一套 [hazeGlassStyle] 配方（[shape] 经 [toHazeGlassShape] 映射为
 *   Haze 原生零误差形状）；
 * - [MaterialMode.Frosted]：普通高斯模糊 + 同款染色——按 [shape] 裁剪，[baseColor] 垫底，
 *   再叠 `hazeBlur(hazeFrostedStyle(HazeGlassBlurRadius, 解析后的 tint))`。
 * 三态共用同一个 [shape]（kyant shapes 形状或其旧形状）与同一套指尖光斑
 * （[glassHighlights]）；边光仅 Glass / Frosted 绘制，Plain（含无采样状态）不画。
 *
 * 染色口径（玻璃与磨砂共用）：显式 [tint] 用其自身 alpha（导航选中蓝 0.70 / 未选白
 * 0.55）；未传时 `containerColor` 取 [HazeGlassButtonTintAlpha]（0.70）——按钮的语义色
 * 始终读得出来（确认钮主题蓝、动作钮白、选中分组蓝）。
 *
 * 底色：Haze 玻璃输出 α 跟随采样 α，采样源在按钮背后没有内容时（顶栏下方内容还没滚到、
 * 卡片留白）整块透明、染色完全不可见。玻璃分支用 `GlassStyle.backgroundColor`、磨砂分支
 * 用形状内的 `background(baseColor)` 兜底，默认主题页面底 `colorScheme.background`；特殊
 * 页面（如课表 BrightFresh 的周数胶囊）传本页页面底。
 *
 * 边光（仅 Glass / Frosted，Plain 不画）：[edgeLightColor] 默认由 `(tint ?: containerColor)` 取
 * 「同色相的光」——彩色染色保留色相、拔高饱和度与明度（蓝玻璃边光更蓝更亮，不向白混成
 * 傻白），中性染色向白混 60%（白边 / 深色灰边）；以法向受光加色边光（模糊柔光）叠在内缘。
 * 传 `Color.Transparent` 关闭。[edgeLightAlpha] 是边光
 * 的额外浓度系数，供聚焦态线性淡尽，避免加色边光罩住调用点后挂的 2dp 聚焦描边。
 *
 * 采样：调用方把本组件的采样源（页面 / 浮层内容）挂 `hazeSource(state)`，[state] 传同一个
 * HazeState；材质节点必须在采样源之外（读写同一层是 GPU 反馈环，玻璃 / 磨砂会照见自己）。
 * 玻璃与磨砂都要采样源，[state] 为 null 即无材质可采——宿主采样门控用
 * [currentMaterialMode] / [activeMaterialMode]，不要在调用点按旧玻璃开关摘状态。
 *
 * 形状：单一 [shape: Shape]（默认 [PillShape] 即 kyant `Capsule`）——胶囊传 [PillShape]、
 * 圆角卡传对应 kyant 形状（如 AI 输入卡传 [com.fangyi.freshui.theme.SheetCardShape]），
 * clip / 背景 / 高光 / 玻璃轮廓全部同一形状；Glass 分支接受 kyant shapes 形状或旧
 * `ContinuousRoundedCornerShape` / `RoundedCornerShape`，其它 Shape 抛
 * `IllegalArgumentException`（见 [toHazeGlassShape]）。
 *
 * 指尖（液态）参数三材质共用、绘制阶段才求值，null 即既有观感：[lightOrigin] 同时
 * 决定边光光源方向（从中心指向指尖）与光斑中心，[spotStrength] 为光斑强度 0..1，
 * [spotSpread] 为松手扩散进度 0..1。
 */
@Composable
fun Modifier.glassSurface(
    state: HazeState?,
    containerColor: Color,
    tint: Color? = null,
    shape: Shape = PillShape,
    edgeLightColor: Color = defaultGlassHighlightColor(tint ?: containerColor),
    edgeLightAlpha: Float = 1f,
    baseColor: Color = MaterialTheme.colorScheme.background,
    lightOrigin: (() -> Offset)? = null,
    spotStrength: (() -> Float)? = null,
    spotSpread: (() -> Float)? = null,
): Modifier {
    // 边光浓度由 edgeLightAlpha 统一缩放（0 = 不画：路径也不建，见 glassHighlights）
    val scaledEdgeColor = edgeLightColor.copy(
        alpha = edgeLightColor.alpha * edgeLightAlpha.coerceIn(0f, 1f),
    )
    if (state == null) {
        return background(containerColor, shape).glassHighlights(
            shape = shape,
            edgeLightColor = scaledEdgeColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightEnabled = false,
        )
    }
    val material = currentMaterialMode()
    if (material == MaterialMode.Plain) {
        return background(containerColor, shape).glassHighlights(
            shape = shape,
            edgeLightColor = scaledEdgeColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightEnabled = false,
        )
    }
    val resolvedTint = tint ?: containerColor.copy(alpha = HazeGlassButtonTintAlpha)
    if (material == MaterialMode.Frosted) {
        val frostedStyle = hazeFrostedStyle(
            radius = HazeGlassBlurRadius,
            tint = resolvedTint,
        )
        return this
            .clip(shape)
            .background(baseColor, shape)
            .hazeBlur(
                input = hazeSources(state),
                style = frostedStyle,
                performanceMode = HazePerformanceMode.Balanced,
            )
            .glassHighlights(
                shape = shape,
                edgeLightColor = scaledEdgeColor,
                lightOrigin = lightOrigin,
                spotStrength = spotStrength,
                spotSpread = spotSpread,
            )
    }
    val style = hazeGlassStyle(
        shape = shape,
        tint = resolvedTint,
        baseColor = baseColor,
    )
    return this
        .hazeGlass(
            input = hazeSources(state),
            style = style,
            performanceMode = HazePerformanceMode.Balanced,
        )
        // 光斑在内容之下（否则文字/图标一起被加色洗白），边光在内容之上；
        // 两者共用同一个指尖位置：边光受光侧与光斑中心都指向手指。
        .glassHighlights(
            shape = shape,
            edgeLightColor = scaledEdgeColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
        )
}

/**
 * 浮层顶缘光束：把玻璃边光的**观感**搬到一片不透明卡面的顶边上——
 * [com.fangyi.freshui.component.OverlaySheet] 的卡片顶边是它唯一的宿主。
 *
 * 与玻璃边光同源的三件事：`BlendMode.Plus` 加色、光色由玻璃染纱向白色混合
 * （[defaultGlassEdgeLightColor]：浅色白 / 深色灰）、窄亮线 + 宽软晕的纵向衰减。
 * 不同的两件事：
 * - **只画顶缘**：离屏层边界把光裁在卡缘往里 [SheetTopEdgeLightDepth] 的高度内，
 *   圆角以下不画；
 * - **横向是「一束光」**：中心最亮、整条顶边都有光，两端在 [cornerFadeWidth] 内沿圆角
 *   隐没（剖面见 [sheetTopEdgeLightFalloff]）——所以光会**一直铺到圆角上**：圆角处的
 *   横向位置 x 随弧线下降而变小，浓度随之掉到 0，裁剪高度上那 0 出头的一截本来就看不见，
 *   不会留下断口。读作一束光打在卡片顶边、沿两侧圆角散下去。
 *
 * 纵向衰减是**连续**的：先在离屏层里用横向光束渐变填满形状轮廓，再用 `DstIn` 乘上
 * 纵向 alpha 蒙版（[glassTopEdgeLightVerticalStops]，剖面见
 * [sheetTopEdgeLightVerticalFalloff]，逐像素从 1 连续衰减到 0），最后整层以 `Plus`
 * 叠回卡面。早先的五层等浓度描边只在层内平涂、层间断崖跳变，浅深卡面上都会读出
 * 一圈一圈的阶梯状白底；连续蒙版从根上消除了层间硬边。
 *
 * 浓度按卡面的**加色余量**定（见 [edgeLightHeadroomAlpha]）：加色最多把像素推到纯白，
 * 浅色卡面（`colorScheme.background` 已接近白）只剩几个百分点的余量、深色卡面几乎全余量，
 * 所以同一套配方浅色下是一条细亮边、深色下才读得出柔和光晕——与玻璃边光的深浅表现同源。
 *
 * 本层没有材质、没有内容：形状路径、横向渐变与纵向蒙版在 [drawWithCache] 里只建一次，
 * 尺寸变化（缩放补偿 / 弹出生长）才重建。宿主把它挂成**最后**一层铺满卡片
 * （`matchParentSize`）——顶栏顶段是不透明底色（渐变遮罩 / 磨砂兜底），画在顶栏下面会被
 * 整段盖掉。
 *
 * [cornerFadeWidth] 是「两端沿圆角隐没」的宽度，默认取 [com.fangyi.freshui.theme.SheetShape]
 * 顶角半径的 1/3（见 [SheetTopEdgeLightCornerFadeWidth]）。圆角弧的横向位置 x 越小越靠近
 * 弧的下段，隐没段收窄让弧线更早到达谷底亮度、光更贴近整条圆角；x → 0 处浓度仍归零，
 * 在裁剪高度内自然收尽、不留断口。
 *
 * [intensity] 是总浓度系数（1 = 令牌原样，0 = 不画、连路径都不建）。
 * 仅 Glass / Frosted 材质绘制，Plain（含 API < 31）不画。
 */
@Composable
internal fun Modifier.glassTopEdgeLight(
    shape: Shape,
    color: Color = defaultGlassEdgeLightColor(MaterialTheme.freshColors.glassTint),
    cornerFadeWidth: Dp = SheetTopEdgeLightCornerFadeWidth,
    intensity: Float = 1f,
): Modifier {
    if (currentMaterialMode() == MaterialMode.Plain) return this
    val background = MaterialTheme.colorScheme.background
    val peak = edgeLightHeadroomAlpha(
        background = background,
        lightAlpha = color.alpha * intensity.coerceIn(0f, 1f),
    )
    if (peak <= 0f) return this
    val light = color.copy(alpha = peak)
    return drawWithCache {
        val clipHeight = with(this) { SheetTopEdgeLightDepth.toPx() }
        val layerHeight = min(clipHeight, size.height)
        if (size.width <= 0f || layerHeight <= 0f) return@drawWithCache onDrawBehind {}
        val fadePx = with(this) { cornerFadeWidth.toPx() }
        val beamStops = glassTopEdgeLightStops(light, size.width, fadePx)
        val beamBrush = Brush.horizontalGradient(
            colorStops = beamStops,
            startX = 0f,
            endX = size.width,
        )
        val fadeBrush = Brush.verticalGradient(
            colorStops = glassTopEdgeLightVerticalStops(),
            startY = 0f,
            endY = clipHeight,
        )
        val outline = shape.createOutline(size, layoutDirection, this).asPath()
        val layerPaint = Paint().apply { blendMode = BlendMode.Plus }
        onDrawBehind {
            val bounds = Rect(left = 0f, top = 0f, right = size.width, bottom = layerHeight)
            val canvas = drawContext.canvas
            canvas.saveLayer(bounds, layerPaint)
            // 横向光束渐变填满形状轮廓（被离屏层边界裁成顶缘），再以 DstIn 乘上纵向
            // 连续剖面——alpha 逐像素衰减，不再有层与层之间的浓度硬跳
            drawPath(path = outline, brush = beamBrush)
            // 蒙版向下多铺 2px：saveLayer 的离屏层边界按设备像素外扩取整，卡片拖动做
            // 亚像素位移时层底会多出不足 1px 的像素行——不罩住的话，整卡轮廓填充的光束
            // （未乘纵向剖面）会在光晕底部露出一条极细白线。纵向渐变在 endY 之后钳到
            // 末色标（alpha 0），多铺的这几像素正好把外扩行清成透明
            drawRect(
                brush = fadeBrush,
                topLeft = Offset.Zero,
                size = Size(bounds.width, bounds.height + 2f),
                blendMode = BlendMode.DstIn,
            )
            canvas.restore()
        }
    }
}

/**
 * 卡片四周的玻璃边光：把玻璃自绘边光的全周长定向版搬到不透明圆角卡面上——
 * [com.fangyi.freshui.component.BottomSelectSheet] 是它唯一的宿主。
 *
 * 与玻璃面内边光同源：`BlendMode.Plus` 加色、光色由卡面底色向白混合
 * （[defaultGlassEdgeLightColor]：浅色白 / 深色灰）、固定左上→右下定向渐变
 * （近端 80% / 中段 10% / 远端 75%，隐没线穿过右上、左下圆角）。
 * 1dp 亮线保留（[glassEdgeLightAxis] + [glassEdgeLightBandBrush] 的核心描边），外侧窄柔光
 * 换成与顶缘光束 [glassTopEdgeLight] 同款的 **1→28dp 连续宽晕**：纵向剖面复用
 * [sheetTopEdgeLightVerticalFalloff]（同一套 28dp 收尽曲线），沿整圈轮廓向内铺开，
 * 圆角处按真实轮廓距离连续过渡（见 [buildCardEdgeHaloBitmap]）。
 *
 * 强度口径与顶缘光束共用 [edgeLightHeadroomAlpha]（浅色卡面压到下限、深色卡面放到上限），
 * 宽晕与亮线共用同一峰值（[HazeGlassCardEdgeLightPeakScale]）与定向渐变，整圈光强分布仍是
 * 「左上主光 + 右下微回亮」。
 *
 * 仅 Glass / Frosted 材质绘制，Plain（含 API < 31）不画。
 * [background] 是卡面底色，只用于加色余量与默认光色换算（不参与绘制）；[color] 默认由
 * [background] 向白混合取色（浅色白边 / 深色灰边）；[intensity] 是总浓度系数（1 = 令牌
 * 原样，0 = 不画、连路径都不建）。宿主把它挂成卡片**最后**一层铺满卡片
 * （`matchParentSize`），空内容、无指针输入，不参与命中测试。
 */
@Composable
internal fun Modifier.glassCardEdgeLight(
    shape: Shape,
    background: Color = MaterialTheme.colorScheme.background,
    color: Color = defaultGlassEdgeLightColor(background),
    intensity: Float = 1f,
): Modifier {
    if (currentMaterialMode() == MaterialMode.Plain) return this
    val peak = edgeLightHeadroomAlpha(
        background = background,
        lightAlpha = color.alpha * intensity.coerceIn(0f, 1f),
    )
    if (peak <= 0f) return this
    val light = color.copy(alpha = peak)
    return drawWithCache {
        val geometry = glassOutlineGeometry(
            shape = shape,
            size = size,
            layoutDirection = layoutDirection,
            density = this,
        )
        val strokePeak = light.alpha * HazeGlassCardEdgeLightPeakScale
        val axis = glassEdgeLightAxis(size)
        val strokeBrush = glassEdgeLightBandBrush(axis, light, strokePeak)
        val coreWidth = with(this) { HazeGlassCardEdgeLightWidth.toPx() }
        val halo = if (size.width > 0f && size.height > 0f) {
            buildCardEdgeHaloBitmap(
                outline = geometry.outline,
                axis = axis,
                size = size,
                density = this,
                lightColor = light,
                peak = strokePeak,
            )
        } else {
            null
        }
        onDrawBehind {
            if (size.width <= 0f || size.height <= 0f) return@onDrawBehind
            if (halo != null) {
                drawImage(
                    image = halo,
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    blendMode = BlendMode.Plus,
                    filterQuality = FilterQuality.Low,
                )
            }
            clipPath(geometry.outline) {
                drawGlassEdgeStroke(
                    path = geometry.outline,
                    stroke = coreWidth * 2f,
                    brush = strokeBrush,
                    alpha = 1f,
                )
            }
        }
    }
}

/**
 * 四周宽晕位图的分辨率（每 dp 采样格数）：低分辨率生成 + 绘制期双线性放大——宽晕是
 * 低频渐变（28dp 内从 1 衰减到 0），放大后依然平滑，同时把 CPU 距离变换的成本压到
 * 一张小图；只随卡片尺寸 / 光色 / 主题重建（[drawWithCache]）。
 */
private const val CardEdgeHaloCellsPerDp = 1.5f

/**
 * 生成卡片四周的 1→28dp 连续宽晕位图（整卡尺寸，ARGB 颜色 + alpha，尚未预乘）：
 * - 轮廓栅格化成低分辨率二值蒙版（形状路径按 [size] 缩放画进格子）；
 * - 两遍 chamfer 距离变换求出每格到最近的卡外格的格距（外圈垫一格「外部」格，形状
 *   贴到画布边时距离仍从卡缘算起；格心距离减半格换算成距卡缘的深度）；
 * - 每格 alpha = [sheetTopEdgeLightVerticalFalloff]（距卡缘深度）× 定向渐变
 *   （[glassEdgeLightAxis] 的 0.8 / 0.1 / 0.75 三段线性投影）× [peak]，RGB 统一取
 *   [lightColor]（浅色白 / 深色灰）；
 * - 与形状相邻的外部格也填入边界值（深度 0），避免放大时双线性把卡缘附近的晕洗暗
 *   （卡外像素最终会被卡片 shape 裁剪裁掉）。
 *
 * 位图每帧只做一次缩放贴图（`BlendMode.Plus`），不用全卡尺寸的 `saveLayer`，拖动 /
 * 进出场动画期间也没有离屏层开销。
 */
private fun buildCardEdgeHaloBitmap(
    outline: Path,
    axis: GlassEdgeLightAxis,
    size: Size,
    density: Density,
    lightColor: Color,
    peak: Float,
): ImageBitmap? {
    if (size.width <= 0f || size.height <= 0f || peak <= 0f) return null
    val widthDp = size.width / density.density
    val heightDp = size.height / density.density
    val bitmapWidth = (widthDp * CardEdgeHaloCellsPerDp).roundToInt().coerceAtLeast(1)
    val bitmapHeight = (heightDp * CardEdgeHaloCellsPerDp).roundToInt().coerceAtLeast(1)
    val maskBitmap = Bitmap.createBitmap(bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
    val canvas = AndroidCanvas(maskBitmap)
    canvas.scale(bitmapWidth / size.width, bitmapHeight / size.height)
    val maskPaint = AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
    canvas.drawPath(outline.asAndroidPath(), maskPaint)
    val maskPixels = IntArray(bitmapWidth * bitmapHeight)
    maskBitmap.getPixels(maskPixels, 0, bitmapWidth, 0, 0, bitmapWidth, bitmapHeight)

    val gridWidth = bitmapWidth + 2
    val gridHeight = bitmapHeight + 2
    val inside = BooleanArray(gridWidth * gridHeight)
    for (y in 0 until bitmapHeight) {
        val row = (y + 1) * gridWidth + 1
        val pixelRow = y * bitmapWidth
        for (x in 0 until bitmapWidth) {
            inside[row + x] = (maskPixels[pixelRow + x] ushr 24) >= 128
        }
    }

    val large = 1e6f
    val distance = FloatArray(gridWidth * gridHeight) { index -> if (inside[index]) large else 0f }
    val diagonal = 1.4142135f
    for (y in 0 until gridHeight) {
        for (x in 0 until gridWidth) {
            val index = y * gridWidth + x
            if (!inside[index]) continue
            var best = distance[index]
            if (x > 0) best = min(best, distance[index - 1] + 1f)
            if (y > 0) {
                best = min(best, distance[index - gridWidth] + 1f)
                if (x > 0) best = min(best, distance[index - gridWidth - 1] + diagonal)
                if (x < gridWidth - 1) best = min(best, distance[index - gridWidth + 1] + diagonal)
            }
            distance[index] = best
        }
    }
    for (y in gridHeight - 1 downTo 0) {
        for (x in gridWidth - 1 downTo 0) {
            val index = y * gridWidth + x
            if (!inside[index]) continue
            var best = distance[index]
            if (x < gridWidth - 1) best = min(best, distance[index + 1] + 1f)
            if (y < gridHeight - 1) {
                best = min(best, distance[index + gridWidth] + 1f)
                if (x < gridWidth - 1) best = min(best, distance[index + gridWidth + 1] + diagonal)
                if (x > 0) best = min(best, distance[index + gridWidth - 1] + diagonal)
            }
            distance[index] = best
        }
    }

    val axisDx = axis.end.x - axis.start.x
    val axisDy = axis.end.y - axis.start.y
    val axisLengthSquared = axisDx * axisDx + axisDy * axisDy
    val cellPxX = size.width / bitmapWidth
    val cellPxY = size.height / bitmapHeight
    val cellDp = (widthDp / bitmapWidth + heightDp / bitmapHeight) * 0.5f
    val maxDepthDp = SheetTopEdgeLightDepth.value
    val red = (lightColor.red * 255f).roundToInt().coerceIn(0, 255)
    val green = (lightColor.green * 255f).roundToInt().coerceIn(0, 255)
    val blue = (lightColor.blue * 255f).roundToInt().coerceIn(0, 255)
    val rgb = (red shl 16) or (green shl 8) or blue

    fun directionalRatio(px: Float, py: Float): Float {
        val t = if (axisLengthSquared > 0f) {
            (((px - axis.start.x) * axisDx + (py - axis.start.y) * axisDy) / axisLengthSquared)
                .coerceIn(0f, 1f)
        } else {
            0f
        }
        return if (t < 0.5f) {
            axis.near + (axis.mid - axis.near) * (t * 2f)
        } else {
            axis.mid + (axis.far - axis.mid) * ((t - 0.5f) * 2f)
        }
    }

    val output = IntArray(bitmapWidth * bitmapHeight)
    for (cy in 0 until bitmapHeight) {
        val gridRow = (cy + 1) * gridWidth + 1
        val py = (cy + 0.5f) * cellPxY
        for (cx in 0 until bitmapWidth) {
            val gridIndex = gridRow + cx
            if (!inside[gridIndex]) continue
            val depthDp = (distance[gridIndex] - 0.5f).coerceAtLeast(0f) * cellDp
            if (depthDp >= maxDepthDp) continue
            val depthAlpha = sheetTopEdgeLightVerticalFalloff(depthDp, maxDepthDp)
            if (depthAlpha <= 0f) continue
            val px = (cx + 0.5f) * cellPxX
            val alpha = (peak * directionalRatio(px, py) * depthAlpha).coerceIn(0f, 1f)
            val a = (alpha * 255f).roundToInt()
            if (a > 0) output[cy * bitmapWidth + cx] = (a shl 24) or rgb
        }
    }
    for (cy in 0 until bitmapHeight) {
        val gridRow = (cy + 1) * gridWidth + 1
        val py = (cy + 0.5f) * cellPxY
        for (cx in 0 until bitmapWidth) {
            val gridIndex = gridRow + cx
            if (inside[gridIndex]) continue
            var nearInside = false
            for (dy in -1..1) {
                val row = gridIndex + dy * gridWidth
                for (dx in -1..1) {
                    if ((dx != 0 || dy != 0) && inside[row + dx]) {
                        nearInside = true
                        break
                    }
                }
                if (nearInside) break
            }
            if (!nearInside) continue
            val px = (cx + 0.5f) * cellPxX
            val alpha = (peak * directionalRatio(px, py)).coerceIn(0f, 1f)
            val a = (alpha * 255f).roundToInt()
            if (a > 0) output[cy * bitmapWidth + cx] = (a shl 24) or rgb
        }
    }
    return Bitmap.createBitmap(output, bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}

/**
 * 顶缘光束的纵向光晕深度（从卡缘往里量）：28dp 内浓度连续衰减到 0，再往里不画
 * （浮层顶栏 78dp，30dp 之后浓度只剩百分之几，肉眼已经收干净了）。
 */
private val SheetTopEdgeLightDepth: Dp = 28.dp

/**
 * 纵向剖面的采样段数：剖面由 [glassTopEdgeLightVerticalStops] 采成多段线性，
 * 采样点按平方分布（靠近卡缘更密，衰减最陡的一段在 0~3dp）。
 */
private const val SheetTopEdgeLightVerticalStopCount = 32

/**
 * 顶缘光束的纵向浓度剖面（0..1，纯函数，便于单测）：[depthDp] 为距卡缘的深度（dp），
 * [maxDepthDp] 为光晕总深度。
 *
 * `1 / (1 + y)` 乘尾段 smoothstep 收口到 0：在 1 / 3 / 7 / 15dp 处约
 * 0.50 / 0.24 / 0.11 / 0.03，与旧五层描边的累计档位基本一致，但逐像素连续衰减，
 * y = 0 为峰值 1，到 [maxDepthDp] 处导数为 0 平滑归零。
 */
internal fun sheetTopEdgeLightVerticalFalloff(depthDp: Float, maxDepthDp: Float): Float {
    if (maxDepthDp <= 0f) return 0f
    val y = depthDp.coerceIn(0f, maxDepthDp)
    val t = y / maxDepthDp
    val tail = 1f - t * t * (3f - 2f * t)
    return (1f / (1f + y)) * tail
}

/** 横向剖面的采样段数：曲线折点够密就看不出接缝（同顶栏渐变遮罩的做法）。 */
private const val SheetTopEdgeLightStopCount = 48

/**
 * 「两端沿圆角隐没」段（[glassTopEdgeLight] 的 `cornerFadeWidth`）的默认宽度：取
 * [com.fangyi.freshui.theme.SheetShape] 顶角半径 36dp 的 1/3（12dp）。
 *
 * 横向位置与弧长的关系不是线性的（`x = R(1 − sinθ)`）：弧走到 θ=45° 时 x 才 0.29R，
 * 越靠近弧底 x 越小。隐没段越窄、smoothstep(x / 段宽) 越早爬到满浓度，圆角弧线在更低的
 * 位置也保持谷底亮度——12dp 时整条圆角（含弧中段）都被照亮、仍沿弧向下渐隐到 0；
 * 再窄（< 半径 1/3）整条弧接近等亮、底部收口变陡，读作断口而不是沿圆角散尽。
 */
private val SheetTopEdgeLightCornerFadeWidth: Dp = 12.dp

/**
 * 横向剖面的「谷底」：两端（圆角处）至少保留多少比例。0 = 圆角完全暗掉（旧观感），
 * 0.58 = 光铺满整条顶边、两侧圆角弧线更亮更满，同时保留中心平顶的「一束光」层次
 * （中心 : 圆角 ≈ 1 : 0.6）。
 */
private const val SheetTopEdgeLightBeamFloor = 0.58f

/** 加色余量 → 浓度的增益：浅色卡面余量 ~4% 时顶到下限，深色卡面顶到上限。 */
private const val SheetTopEdgeLightHeadroomGain = 1.6f

/** 浓度下限：再暗也要留一条能读出来的亮边（浅色卡面就到这一档）。 */
private const val SheetTopEdgeLightPeakMin = 0.08f

/** 浓度上限：深色卡面几乎全余量，压到这一档免得顶缘糊成一条白条。 */
private const val SheetTopEdgeLightPeakMax = 0.85f

/**
 * 加色余量 → 浓度系数（顶缘光束 [glassTopEdgeLight] 与卡片四周边光 [glassCardEdgeLight]
 * 共用）：加色（`BlendMode.Plus`）最多把像素推到纯白，能加多少取决于卡面还剩多少余量——
 * 浅色 `background` 已经接近白（余量只有几个百分点），深色几乎全余量。所以按
 * [sRGBLuminance] 求余量再换算浓度：同一套配方在浅色下是细亮边、深色下是柔光晕，
 * 不必为深浅各写一套（与 `isDarkTheme` 手动挑色不同，这里算的是物理上的可加空间）。
 */
internal fun edgeLightHeadroomAlpha(background: Color, lightAlpha: Float): Float {
    if (lightAlpha <= 0f) return 0f
    val headroom = (1f - background.sRGBLuminance()).coerceIn(0f, 1f)
    val gain = (headroom * SheetTopEdgeLightHeadroomGain)
        .coerceIn(SheetTopEdgeLightPeakMin, SheetTopEdgeLightPeakMax)
    return lightAlpha * gain
}

/** 三通道加权亮度（0..1，sRGB 空间）：加色在 sRGB 里截断，余量也按同一空间算。 */
private fun Color.sRGBLuminance(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

/**
 * 横向剖面（纯函数，便于单测）：`t = 0 / 1` 是顶边的两端、`t = 0.5` 是正中，
 * [fadeRatio] 是「隐没段」占全宽的比例（= 段宽 / 卡宽，默认段宽取顶角半径的 2/3）。两段相乘：
 * - **两端隐没**：`smoothstep(t / fadeRatio)` × 端侧镜像，在 `t = 0` 处恰好为 0、到
 *   `t = fadeRatio` 处爬到 1。圆角处的横向位置随弧线下降而变小，浓度就跟着这条曲线
 *   自然掉到 0——光因此能一直铺到圆角上，又不会在裁剪高度上留下断口；
 * - **中心亮起来**：`谷底 [SheetTopEdgeLightBeamFloor] + (1 − 谷底) × (1 − u²)²`
 *   （`u = |2t − 1|`），中心平顶、两端斜率归零，读作一束光而不是一条等亮的边。
 *
 * 两段都在两端导数归零，加色叠在卡面上不会读出折线（Mach band）。
 */
internal fun sheetTopEdgeLightFalloff(t: Float, fadeRatio: Float): Float {
    val x = t.coerceIn(0f, 1f)
    val fade = fadeRatio.coerceIn(1e-3f, 0.5f)
    val edge = smoothStep(x / fade) * smoothStep((1f - x) / fade)
    val u = abs(2f * x - 1f)
    val k = 1f - u * u
    val beam = SheetTopEdgeLightBeamFloor + (1f - SheetTopEdgeLightBeamFloor) * k * k
    return edge * beam
}

/** 两端导数为 0 的平滑插值（0..1 输入，越界钳住）。 */
private fun smoothStep(t: Float): Float {
    val c = t.coerceIn(0f, 1f)
    return c * c * (3f - 2f * c)
}

/**
 * 横向剖面的色标：浓度按 [sheetTopEdgeLightFalloff] 取，RGB 保持光色不变（只降 alpha）。
 * [fadePx] 是两端隐没段宽度（px），换算成比例后与 [width] 无关地作用于每个采样点。
 */
private fun glassTopEdgeLightStops(
    lightColor: Color,
    width: Float,
    fadePx: Float,
): Array<Pair<Float, Color>> {
    val fadeRatio = if (width > 0f) fadePx / width else 0.5f
    return Array(SheetTopEdgeLightStopCount + 1) { index ->
        val t = index / SheetTopEdgeLightStopCount.toFloat()
        t to lightColor.copy(alpha = lightColor.alpha * sheetTopEdgeLightFalloff(t, fadeRatio))
    }
}

/**
 * 纵向剖面的色标（白色只作 alpha 载体，供 `DstIn` 乘到横向光束渐变上）：
 * 第 i 个采样点落在 `(i / N)²` 深度比例处——平方分布让卡缘附近（衰减最陡）采样更密、
 * 尾部平坦段稀疏；alpha 按 [sheetTopEdgeLightVerticalFalloff] 取，末端为 0。
 */
private fun glassTopEdgeLightVerticalStops(): Array<Pair<Float, Color>> =
    Array(SheetTopEdgeLightVerticalStopCount + 1) { index ->
        val step = index / SheetTopEdgeLightVerticalStopCount.toFloat()
        val fraction = step * step
        val alpha = sheetTopEdgeLightVerticalFalloff(
            depthDp = SheetTopEdgeLightDepth.value * fraction,
            maxDepthDp = SheetTopEdgeLightDepth.value,
        )
        fraction to Color.White.copy(alpha = alpha)
    }

/**
 * 玻璃边光的独立绘制层（无材质、空内容）：供做缩放采样补偿的宿主把边光挂回
 * 随卡缩放的图层——补偿子层（1/s 反向缩放）里的边光会失去卡壳的缩放。形状按本层
 * 尺寸创建、随所在图层一起缩放；通常 `Modifier.matchParentSize()` 铺在玻璃层之上、
 * 内容之下，颜色默认同 [HazeGlassSurface]。
 *
 * 弹层玻璃卡的指尖高光也挂在这里：卡面子层的边光是透明的（否则形变层与补偿层会各画
 * 一份边光），光斑与指向指尖的边光在本层统一画。
 * [edgeLightEnabled] 为 false 时只画指尖光斑、不画边光（Plain 材质用）。
 */
@Composable
internal fun HazeGlassOutline(
    shape: Shape,
    modifier: Modifier = Modifier,
    edgeLightColor: Color = defaultGlassHighlightColor(MaterialTheme.freshColors.glassTint),
    lightOrigin: (() -> Offset)? = null,
    spotStrength: (() -> Float)? = null,
    spotSpread: (() -> Float)? = null,
    edgeLightEnabled: Boolean = true,
) {
    Box(
        modifier = modifier.glassHighlights(
            shape = shape,
            edgeLightColor = edgeLightColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightEnabled = edgeLightEnabled,
        ),
    )
}

/**
 * 固定边光渐变轴：`start` 是左上角、`end` 是对角垂足（`2wh²/D, 2w²h/D`，D = w²+h²），
 * 三段比例按 [near] / [mid] / [far]（0.8 / 0.1 / 0.75）取。只供不透明卡面四周边光
 * [glassCardEdgeLight] 及它的宽晕位图使用；玻璃自绘边光已改为轮廓法向受光着色器
 * （见 [drawGlassEdgeLight]）。
 */
internal data class GlassEdgeLightAxis(
    val start: Offset,
    val end: Offset,
    val near: Float,
    val mid: Float,
    val far: Float,
)

/** 固定边光渐变轴（纯函数，便于单测）：左上角 → 对角垂足，0.8 / 0.1 / 0.75 三段。 */
internal fun glassEdgeLightAxis(size: Size): GlassEdgeLightAxis {
    val width = size.width
    val height = size.height
    val diagonal = width * width + height * height
    return GlassEdgeLightAxis(
        start = Offset.Zero,
        end = if (diagonal > 0f) {
            Offset(
                x = 2f * width * height * height / diagonal,
                y = 2f * width * width * height / diagonal,
            )
        } else {
            Offset.Zero
        },
        near = HazeGlassEdgeLightStartRatio,
        mid = HazeGlassEdgeLightMidRatio,
        far = HazeGlassEdgeLightEndRatio,
    )
}

/**
 * 边光光源方向（单位向量，指向光源 / 指尖；纯函数，便于单测）：
 * - 无指尖或指尖压在卡面中心：固定左上方向（`-0.707, -0.707`，45° 斜向受光）；
 * - 有指尖：从卡面中心指向指尖（先钳进卡面矩形），让指尖一侧成为近端受光侧。
 */
internal fun glassEdgeLightDirection(size: Size, lightOrigin: Offset?): Offset {
    if (lightOrigin == null) return HazeGlassEdgeLightFixedDirection
    val clamped = Offset(
        x = lightOrigin.x.coerceIn(0f, size.width),
        y = lightOrigin.y.coerceIn(0f, size.height),
    )
    val dx = clamped.x - size.width / 2f
    val dy = clamped.y - size.height / 2f
    val distance = Offset(dx, dy).getDistance()
    if (distance < HazeGlassEdgeLightDirectionMinLength) return HazeGlassEdgeLightFixedDirection
    return Offset(dx / distance, dy / distance)
}

/**
 * 指尖指向的连续权重 0..1（纯函数，便于单测）：决定边光光源从固定左上转向指尖占几成，
 * 着色器按它在固定 / 指尖两套受光方向之间交叉淡变。
 *
 * 死区（距中心不足短边 [HazeGlassLightOriginDeadZone]）以内恒 0——袖珍控件（47dp 圆钮）
 * 点正中时边光留在左上，而不是被一枚几乎为零的方向硬拽到手指上；死区外再用
 * [HazeGlassLightOriginRamp] 宽的 smoothstep 爬到 1，两端导数为 0，指尖滑出死区时
 * 不会忽快忽慢。**不再有硬切点**：旧实现在死区边界上直接换轴，按住划过中心会看到
 * 边光「啪」地翻方向。
 */
internal fun glassLightDirectedProximity(size: Size, lightOrigin: Offset?): Float {
    if (lightOrigin == null) return 0f
    val shortSide = min(size.width, size.height)
    if (shortSide <= 0f) return 0f
    val clamped = Offset(
        x = lightOrigin.x.coerceIn(0f, size.width),
        y = lightOrigin.y.coerceIn(0f, size.height),
    )
    val center = Offset(size.width / 2f, size.height / 2f)
    val deadZone = HazeGlassLightOriginDeadZone * shortSide
    val ramp = HazeGlassLightOriginRamp * shortSide
    val t = (((clamped - center).getDistance() - deadZone) / ramp).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

/**
 * 指尖光斑半径（px，纯函数）：短边的 [HazeGlassSpotRadiusRatio] 倍为基准，随强度从 20%
 * 长到 100%；松手扩散进度再把它放大到约 2.2 倍，且只在强度衰减段生效（按住不动时
 * 扩散项恒为 0，光斑不会在按下瞬间从大缩到小）。
 */
internal fun glassSpotRadius(size: Size, strength: Float, spread: Float): Float {
    val progress = strength.coerceIn(0f, 1f)
    val release = spread.coerceIn(0f, 1f)
    // 0.2 起步 → 强度满时 1.0 → 松手扩散再叠加到 2.2（且只在强度衰减段生效）
    val growth = HazeGlassSpotStartRatio +
        (1f - HazeGlassSpotStartRatio) * progress +
        HazeGlassSpotReleaseSpread * release * (1f - progress)
    return min(size.width, size.height) * HazeGlassSpotRadiusRatio * growth
}

/**
 * 玻璃装饰层的缓存几何：单条完整轮廓（光斑裁剪 + 边光描边 / 裁剪共用）、Android 原生
 * 路径（边光 Paint 绘制用）与四角圆角半径（受光 SDF 用）。
 *
 * 边光不建内缩路径：完整轮廓做 `2×` 线宽的居中描边、再裁进轮廓只留内侧（与
 * AndroidLiquidGlass Highlight 同一做法），圆角处严格贴住真实轮廓；圆角半径取自形状
 * 本身（kyant [RoundedRectangularShape] / Compose [CornerBasedShape]），供法向受光
 * 着色器逐像素计算受光强度。
 *
 * 这些 Path 原先在 `drawWithContent` 里每帧重建，改用 `drawWithCache` 后只在图层
 * 尺寸 / 形状变化时重建一次；绘制期只更新着色器 uniform。
 */
private class GlassOutlineGeometry(
    val outline: Path,
    val androidOutline: android.graphics.Path,
    val cornerRadii: FloatArray,
)

/** 构建 [GlassOutlineGeometry]（只在缓存失效时调用）。 */
private fun glassOutlineGeometry(
    shape: Shape,
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): GlassOutlineGeometry {
    val outline = shape.createOutline(size, layoutDirection, density).asPath()
    return GlassOutlineGeometry(
        outline = outline,
        androidOutline = outline.asAndroidPath(),
        cornerRadii = shape.edgeLightCornerRadii(size, layoutDirection, density),
    )
}

/**
 * 形状四角圆角半径（px，顺序 左上 / 右上 / 右下 / 左下，钳到短边一半）：
 * kyant [RoundedRectangularShape] 走自身 `corners`（已按 layoutDirection / 边界钳位），
 * Compose [CornerBasedShape] 按 [layoutDirection] 取四角，其它形状退回整圆胶囊半径
 * （与 AndroidLiquidGlass 的 `getCornerRadii` 一致）。
 */
private fun Shape.edgeLightCornerRadii(
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): FloatArray {
    val maxRadius = size.minDimension / 2f
    return when (this) {
        is RoundedRectangularShape -> {
            val corners = corners(size, layoutDirection, density)
            floatArrayOf(
                corners.topLeft.coerceAtMost(maxRadius),
                corners.topRight.coerceAtMost(maxRadius),
                corners.bottomRight.coerceAtMost(maxRadius),
                corners.bottomLeft.coerceAtMost(maxRadius),
            )
        }
        is CornerBasedShape -> {
            val isLtr = layoutDirection == LayoutDirection.Ltr
            val topLeft = if (isLtr) topStart.toPx(size, density) else topEnd.toPx(size, density)
            val topRight = if (isLtr) topEnd.toPx(size, density) else topStart.toPx(size, density)
            val bottomRight =
                if (isLtr) bottomEnd.toPx(size, density) else bottomStart.toPx(size, density)
            val bottomLeft =
                if (isLtr) bottomStart.toPx(size, density) else bottomEnd.toPx(size, density)
            floatArrayOf(
                topLeft.coerceAtMost(maxRadius),
                topRight.coerceAtMost(maxRadius),
                bottomRight.coerceAtMost(maxRadius),
                bottomLeft.coerceAtMost(maxRadius),
            )
        }
        else -> FloatArray(4) { maxRadius }
    }
}

/**
 * 玻璃的两层自绘高光：光斑在内容之下（否则文字/图标一起被加色洗白）、边光在内容之上。
 * 三个 lambda 每帧只求值一次，光斑与边光共用同一个指尖位置与同一段进度。
 *
 * [edgeLightEnabled] 为 false 或光色透明时只画指尖光斑（Plain 材质用）；边光与光斑
 * 都没有可绘制输入时（无有效边光，且 [lightOrigin] / [spotStrength] 缺一）直接返回原
 * Modifier，不挂绘制层也不建路径——玻璃卡的材质子层就是这种情况（边光与光斑都由外层
 * [HazeGlassOutline] 画），缩放补偿逐帧改尺寸时不会再空转重建几何。
 *
 * [shape] 视为在组件生命周期内不变（调用点都传常量形状），路径按尺寸缓存；
 * 尺寸变化（弹出生长 / 缩放补偿）时 [drawWithCache] 会自动重建。
 */
private fun Modifier.glassHighlights(
    shape: Shape,
    edgeLightColor: Color,
    lightOrigin: (() -> Offset)?,
    spotStrength: (() -> Float)?,
    spotSpread: (() -> Float)?,
    edgeLightEnabled: Boolean = true,
): Modifier {
    val drawEdgeLight = edgeLightEnabled && edgeLightColor.alpha > 0f
    if (!drawEdgeLight && (lightOrigin == null || spotStrength == null)) return this
    return drawWithCache {
        val geometry = glassOutlineGeometry(
            shape = shape,
            size = size,
            layoutDirection = layoutDirection,
            density = this,
        )
        val edgePaint = if (drawEdgeLight) {
            glassEdgeLightPaint(edgeLightColor = edgeLightColor, cardSize = size, density = this)
        } else {
            null
        }
        val edgeShader = if (drawEdgeLight) obtainGlassEdgeLightShader() else null
        if (edgePaint != null && edgeShader != null) {
            edgePaint.shader = edgeShader
        }
        onDrawWithContent {
            val light = lightOrigin?.invoke()
            val strength = spotStrength?.invoke() ?: 0f
            drawGlassSpotlight(
                geometry = geometry,
                center = light,
                lightColor = edgeLightColor,
                strength = strength,
                spread = spotSpread?.invoke() ?: 0f,
                cardSize = size,
            )
            drawContent()
            if (edgePaint != null) {
                drawGlassEdgeLight(
                    geometry = geometry,
                    paint = edgePaint,
                    shader = edgeShader,
                    lightColor = edgeLightColor,
                    lightOrigin = light,
                    directedWeight = strength,
                    cardSize = size,
                )
            }
        }
    }
}

/**
 * 配置 LiquidGlass 同款边光 Paint：完整轮廓 `2×` 线宽居中描边（外侧一半由轮廓裁剪切掉）、
 * 线宽向上取整到整物理像素并钳到短边一半、`BlurMaskFilter` 模糊 [HazeGlassEdgeLightBlurRadius]。
 * 着色器可用时挂上共享 RuntimeShader（光色 alpha 由 Paint alpha 调制为峰值）；API 31–32
 * 无 AGSL 时退回纯色模糊描边（与 LiquidGlass 相同降级）。
 */
private fun glassEdgeLightPaint(
    edgeLightColor: Color,
    cardSize: Size,
    density: Density,
): AndroidPaint {
    val peak = edgeLightColor.alpha * HazeGlassEdgeLightPeakScale
    val widthPx = with(density) { HazeGlassEdgeLightWidth.toPx() }
    val blurPx = with(density) { HazeGlassEdgeLightBlurRadius.toPx() }
    return AndroidPaint(AndroidPaint.ANTI_ALIAS_FLAG).apply {
        style = AndroidPaint.Style.STROKE
        strokeWidth = ceil(widthPx.coerceAtMost(cardSize.minDimension / 2f)) * 2f
        color = edgeLightColor.copy(alpha = peak).toArgb()
        if (blurPx > 0f) {
            maskFilter = BlurMaskFilter(blurPx, BlurMaskFilter.Blur.NORMAL)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            blendMode = android.graphics.BlendMode.PLUS
        } else {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.ADD)
        }
    }
}

/**
 * 沿形状内缘画自绘边光（受光模型对齐 AndroidLiquidGlass Highlight）：
 * 加色（[BlendMode.Plus]）叠在染纱后的玻璃面上，边光自然呈染色提亮。
 *
 * 受光强度由 SDF 外法向与光源方向决定（`|N·L|^falloff`）：直边均匀受光、正对光源的
 * 圆角最亮、相反方向（右上 / 左下）隐没；固定左上光源按 LiquidGlass Default 等权，
 * 指尖光源按权重（= 按压进度 × [glassLightDirectedProximity]）交叉淡变，指尖侧近端
 * 全亮、对侧 0.55 轻回亮。描边为完整轮廓 `2×` 线宽的居中描边 + `BlurMaskFilter` 模糊
 * （1dp 线宽 / 0.5dp 模糊），外侧一半由轮廓裁剪切掉；API 33+ 走 AGSL 法向着色器；
 * 31–32 无运行时着色器时退回纯色模糊描边。
 */
private fun DrawScope.drawGlassEdgeLight(
    geometry: GlassOutlineGeometry,
    paint: AndroidPaint,
    shader: android.graphics.RuntimeShader?,
    lightColor: Color,
    lightOrigin: Offset?,
    directedWeight: Float,
    cardSize: Size,
) {
    if (lightColor.alpha <= 0f) return
    if (cardSize.width <= 0f || cardSize.height <= 0f) return
    if (shader != null) {
        val touchDirection = glassEdgeLightDirection(cardSize, lightOrigin)
        val weight = if (lightOrigin == null) {
            0f
        } else {
            (directedWeight.coerceIn(0f, 1f) *
                glassLightDirectedProximity(cardSize, lightOrigin)).coerceIn(0f, 1f)
        }
        shader.setFloatUniform("size", cardSize.width, cardSize.height)
        shader.setFloatUniform("cornerRadii", geometry.cornerRadii)
        shader.setFloatUniform("color", lightColor.red, lightColor.green, lightColor.blue, 1f)
        shader.setFloatUniform("falloff", HazeGlassEdgeLightFalloff)
        shader.setFloatUniform(
            "fixedDir",
            HazeGlassEdgeLightFixedDirection.x,
            HazeGlassEdgeLightFixedDirection.y,
        )
        shader.setFloatUniform("touchDir", touchDirection.x, touchDirection.y)
        shader.setFloatUniform(
            "scales",
            HazeGlassEdgeLightFixedNearRatio,
            HazeGlassEdgeLightFixedFarRatio,
            HazeGlassDirectedNearRatio,
            HazeGlassDirectedEndRatio,
        )
        shader.setFloatUniform("weight", weight)
    }
    val canvas = drawContext.canvas.nativeCanvas
    val saveCount = canvas.save()
    canvas.clipPath(geometry.androidOutline)
    canvas.drawPath(geometry.androidOutline, paint)
    canvas.restoreToCount(saveCount)
}

/** 玻璃边光的定向渐变笔刷（左上→右下 0.8 / 0.1 / 0.75 三段），[weight] 为峰值浓度。 */
private fun glassEdgeLightBandBrush(
    axis: GlassEdgeLightAxis,
    lightColor: Color,
    weight: Float,
): Brush = Brush.linearGradient(
    0f to lightColor.copy(alpha = weight * axis.near),
    0.5f to lightColor.copy(alpha = weight * axis.mid),
    1f to lightColor.copy(alpha = weight * axis.far),
    start = axis.start,
    end = axis.end,
)

/**
 * 指尖光斑：以指尖为中心的加色径向光斑（`BlendMode.Plus`），画在**内容之下**——
 * 画在内容之上会把按钮文字与图标一起提亮洗白，白底浅色模式下尤其明显（顺序见
 * [glassHighlights]）。
 *
 * 强度为 0（未按下 / 无指尖）时直接早退，静止帧零成本；半径按 [glassSpotRadius]
 * 随强度与松手扩散变化，松手后原地扩散熄灭。
 */
private fun DrawScope.drawGlassSpotlight(
    geometry: GlassOutlineGeometry,
    center: Offset?,
    lightColor: Color,
    strength: Float,
    spread: Float,
    cardSize: Size,
) {
    if (center == null || strength <= 0f || lightColor.alpha <= 0f) return
    val peak = lightColor.alpha * HazeGlassSpotPeak * strength.coerceIn(0f, 1f)
    if (peak <= 0f) return
    drawPath(
        path = geometry.outline,
        brush = Brush.radialGradient(
            0f to lightColor.copy(alpha = peak),
            HazeGlassSpotMidStop to lightColor.copy(alpha = peak * HazeGlassSpotMidRatio),
            1f to Color.Transparent,
            center = center,
            radius = glassSpotRadius(cardSize, strength, spread),
        ),
        blendMode = BlendMode.Plus,
    )
}

/** 沿完整轮廓居中描边：[stroke] 是可见内缘线宽的 2 倍，外侧一半由调用方的轮廓裁剪切掉。 */
private fun DrawScope.drawGlassEdgeStroke(path: Path, stroke: Float, brush: Brush, alpha: Float) {
    if (stroke <= 0f || alpha <= 0f) return
    drawPath(
        path = path,
        brush = brush,
        alpha = alpha,
        style = Stroke(width = stroke),
        blendMode = BlendMode.Plus,
    )
}

private fun Outline.asPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Rectangle -> Path().apply { addRect(rect) }
}
