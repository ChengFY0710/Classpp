package com.fangyi.freshui.effect

import android.graphics.Bitmap
import android.graphics.Canvas as AndroidCanvas
import android.graphics.Paint as AndroidPaint
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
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
import dev.chrisbanes.haze.glass.RefractionProfile
import dev.chrisbanes.haze.glass.hazeGlass
import dev.chrisbanes.haze.glass.prewarmGlassShaders
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 全 app 唯一的材质层入口（玻璃 / 磨砂 / 普通三态，模式由 `theme/LocalMaterialMode.kt` 下发）：
 * - [activeMaterialMode] 解析某个表面的有效材质（无采样状态 / API < 31 → Plain）；
 *   `!= Plain` 管材质底材 / 染色 / 内容色 / 投影档，`== Glass` 只决定是否走 Haze Glass
 *   材质底材（折射等玻璃光学）。形状不再是材质分叉：三材质共用同一个 kyant shapes 形状
 *   （[glassSurface] / `hazeGlassStyle` 单一 `shape: Shape`）——Glass 的可见外轮廓由原始
 *   kyant 形状裁切（[glassSurface] 的 `.clip(shape)`、`PopupGlassCard` 外壳 clip）与沿
 *   kyant 轮廓的自绘边光决定，Haze 着色器经 `shaderSilhouette(false)` 不再输出自己的
 *   轮廓 coverage / edgeSoftness 过渡；光学着色器仅经 [toHazeGlassOpticsShape] 映射为
 *   圆弧近似形状，用于内部折射梯度；磨砂 / 普通直接用形状自己的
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
 * 样式以 [GlassStyle.regular] 为底（保留折射等玻璃底材），
 * 但**外观参数全部显式接管**——Haze 的内建 regular 预设按系统 uiMode
 * （LocalConfiguration）选深浅，与应用内手动主题可能不一致；其深色预设还带
 * contrast −0.31 / whitePoint −0.23 / chroma ×1.25，会把玻璃往中灰压。这里把
 * 差异通道全部写死，深浅只由主题令牌控制：
 * - shape：单一 `shape: Shape?`，默认 kyant `RoundedRectangle(cornerRadius × cornerScale)`
 *   （16dp，见 [HazeGlassCornerRadius]）。传入的 kyant 形状（`RoundedRectangle` /
 *   `UnevenRoundedRectangle` / `Capsule` / `Rectangle`）经 [toHazeGlassOpticsShape] 映射为
 *   Haze 的圆弧光学形状 [ContinuousCurvatureShape]（`style = Circular`），只作内部折射
 *   梯度 / 光学计算的轻量近似（走 Haze 轻量圆角着色器）；可见轮廓与边缘抗锯齿由原始 kyant
 *   形状裁切（[glassSurface] 的 `.clip(shape)`、`PopupGlassCard` 外壳 clip）与自绘 kyant
 *   轮廓边光决定（`shaderSilhouette(false)` 关掉着色器自身的轮廓 coverage 与 edgeSoftness
 *   过渡，轮廓与 shapes 库 `createOutline` 严格一致）；旧 `ContinuousRoundedCornerShape` /
 *   `RoundedCornerShape` 原样透传（兼容旧调用）；其它任何 `Shape` 明确抛
 *   `IllegalArgumentException`（不静默回退到其它形状）；
 * - optics：模糊半径固定 [HazeGlassBlurRadius]，depth 固定 1（纯模糊输入）——内置
 *   regular 的深度是按最短边响应式的（0.65→1），小尺寸表面落在插值区会把清晰背景混进
 *   材质，背后文字出现「轮廓清晰的残影」；边缘折射四项在 regular（0.7 / 0.15 / 48dp /
 *   Edge(20dp)）基础上略抬一档（[HazeGlassRefractionStrength] /
 *   [HazeGlassRefractionHeightFraction] / [HazeGlassRefractionDisplacement] /
 *   [HazeGlassRefractionEdgeWidth]），抬高一档增强透镜玻璃感；
 * - 染纱：默认取 `freshColors.glassTint`（含 alpha）——浅色白 50% 奶白，深色纯黑 50%
 *   压暗；[tint] 非空时用调用方颜色（如导航选中蓝玻璃，浓度已烘进 alpha）；
 * - specular / ambient：Haze 内置 specular 与 ambient（fresnel 边缘提亮）一律关闭
 *   （强度 0）——Glass 的边光只由自绘层提供，与磨砂材质同一套边光观感；
 *   色散关闭（chromaticAberrationStrength 0，不产生边缘彩边，也省去色散区域的额外采样）；
 * - contrast / whitePoint 固定中性值（0 / 0），不再继承内建预设的深浅差异；
 *   chromaMultiplier 取上限 [HazeGlassChromaMultiplier]（2.0）补回白 / 黑纱 50% 压掉的彩度
 *   （在染纱之前作用于折射采样色，饱和色由 shader 按 sRGB 色域夹紧、不会溢出）；
 * - 描边：显式关掉 regular 内置的黑色 edgeOutline 与 edgeShadow（透明 + 0dp）——
 *   Haze 的 edgeOutline 画在形状外侧，会被外层形状 clip 裁掉；
 * - 边光：Haze 内置 rim 颜色固定白（`vec3(highlight)`）、沿边只有上下权重，无颜色变化，
 *   一律显式关闭；改由 [HazeGlassSurface] / `glassSurface` / [HazeGlassOutline] 自绘
 *   **加色边光**（`BlendMode.Plus` + 左上→右下定向渐变，两端隐没点卡在圆角上）——光色由玻璃染色向白色混合、
 *   叠加在染纱后的玻璃面上，边光自然呈染色提亮、不再是一道固定白光，
 *   对齐旧 backdrop Highlight 的手感。强度恒取浅色档 70%（深色不再降到 20%、几乎不可见），
 *   光色仍随染色提亮、彩色染色保留更多本色：白面出白边、蓝玻璃出浅蓝边、深色面出灰边
 *   （不是纯白描边）。描边沿原始 kyant 轮廓居中绘制、裁到轮廓内侧，圆角严格贴合
 *   shapes 库连续曲率；边光常亮、随所在图层缩放（不做渐入）。
 *
 * [cornerScale] 服务缩放动画的形状跟卡补偿（见 PopupGlassCard 的
 * glassMotionCompensation）：圆角逐帧取 `cornerRadius × cornerScale()`，让玻璃材质轮廓在
 * 采样钉住背景的同时仍贴住缩放后的卡缘（弹层玻璃卡传
 * `rememberGlassCornerScale(blurScale, liquid)`：外层弹层缩放 × 液态形变两轴均值，
 * 与 PopupGlassCard 的采样补偿同源）。lambda 在 Style 求值块内逐帧读取、每次重解析都按
 * 当前缩放重建 kyant 形状：`RoundedRectangle` 缩放 `cornerRadius`、
 * `UnevenRoundedRectangle` 逐角缩放 `cornerRadii`，`Capsule` 半径由尺寸决定不缩放参数
 * （见 [scaledForCornerScale]），再映射为圆弧光学形状；null 表示恒 1。[shape] 非空时同样按
 * 该规则缩放，[cornerRadius] 只作默认形状半径。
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
    return remember(
        blurRadius, cornerRadius, cornerScale, shape, glassTint, baseColor,
    ) {
        GlassStyle.regular.then {
            // 圆角随缩放补偿逐帧取值（动画过冲也只在小范围，coerce 兜住异常输入）。
            // 默认形状 = kyant RoundedRectangle(cornerRadius)；调用方传入的 kyant 形状同样按
            // scale 缩放圆角参数（Capsule 半径由尺寸决定、不缩放），再映射为圆弧光学形状
            // （外轮廓由原始 kyant 形状裁切）——缩放动画期间圆角始终等于
            // cornerRadius × cornerScale，与采样补偿同源
            val scale = (cornerScale?.invoke() ?: 1f).coerceIn(0f, 4f)
            val resolvedShape = (shape ?: RoundedRectangle(cornerRadius)).scaledForCornerScale(scale)
            // Haze 的 shape(...) 按具体类型分重载：映射结果只可能是 Haze 的三种形状
            when (val hazeShape = resolvedShape.toHazeGlassOpticsShape()) {
                is ContinuousCurvatureShape -> shape(hazeShape)
                is ContinuousRoundedCornerShape -> shape(hazeShape)
                is RoundedCornerShape -> shape(hazeShape)
                else -> error("unreachable: ${hazeShape::class.qualifiedName}")
            }
            // 可见轮廓只由宿主的精确 kyant 路径裁切（glassSurface 的 .clip(shape) /
            // PopupGlassCard 外壳 clip）与沿 kyant 轮廓的自绘边光决定：关闭 Haze 着色器
            // 按光学形状生成的轮廓 coverage 与 edgeSoftness 过渡，否则圆弧 SDF 会在
            // kyant 连续曲率圆角内侧切出一圈透明弧、把圆角读成圆弧。着色器的 Circular SDF
            // 只负责内部折射梯度（与 AndroidLiquidGlass 同一分工：外轮廓精确裁切、
            // 内部光学保持轻量圆弧近似，不引入 Curvature 精确着色器的首帧开销）
            shaderSilhouette(false)
            optics {
                copy(
                    blurRadius = OpticalSizeValue.Fixed(blurRadius),
                    // 纯模糊输入：不混入清晰背景，避免背后文字出现轮廓残影
                    depth = OpticalSizeValue.Fixed(1f),
                    // 边缘折射在 regular 基础上略抬一档，增强透镜玻璃感
                    refractionStrength = HazeGlassRefractionStrength,
                    refractionHeightFraction = HazeGlassRefractionHeightFraction,
                    refractionDisplacement = HazeGlassRefractionDisplacement,
                    refractionProfile = RefractionProfile.Edge(HazeGlassRefractionEdgeWidth),
                )
            }
            // 关闭色散：不要边缘彩边，也省去色散区域（边缘折射带内）的额外纹理采样
            chromaticAberrationStrength(0f)
            // 采样透明区补底色：Haze 玻璃输出 α 跟随采样 α，源在玻璃背后没有内容时
            // （顶栏下方未滚到内容、卡片留白）整块材质会是透明的——底色不补，染色就
            // 完全看不见、按钮只剩一圈描边。null = 不补（卡面子层自绘底色，如弹层玻璃卡）
            if (baseColor != null) backgroundColor(baseColor)
            // 染纱全部取主题令牌（含 alpha），深浅只由令牌控制
            tint(glassTint)
            // Haze 内置 specular / ambient（fresnel 边缘提亮）关闭：Glass 与 Frosted 共用
            // 同一套自绘边光，不额外叠一层 Haze 内部边缘高光；折射保持不变
            specularIntensity(0f)
            ambientResponse(0f)
            // 解耦 Haze 内建预设对系统 uiMode 的依赖：固定中性对比度 / 白点，
            // 去掉深色预设的 -0.31 / -0.23；彩度取上限补回染纱压掉的彩度
            contrast(0f)
            whitePoint(0f)
            chromaMultiplier(HazeGlassChromaMultiplier)
            // 去掉黑色描边与暗边；Haze rim 固定白、无颜色变化，也一并关掉——
            // 边光由自绘层补齐（drawGlassEdgeLight）
            edgeOutline(Color.Transparent, 0.dp)
            edgeShadow(Color.Transparent)
            rimHighlight(0f, 0.dp, sides = 0f)
        }
    }
}

/**
 * 把调用方传入的形状映射成 Haze Glass 的**光学形状**（仅 freshui 内部使用，不把 kyant 类型
 * 带进 Haze 公共 API）：
 * - kyant [RoundedRectangle] / [UnevenRoundedRectangle]：按相同圆角与尺寸映射为 Haze
 *   [ContinuousCurvatureShape]，[CurvatureCornerStyle] 固定 `Circular`——着色器只把
 *   圆弧圆角用于内部折射梯度（`shaderSilhouette(false)` 已关闭它的轮廓 coverage /
 *   edgeSoftness 过渡）；可见外轮廓由原始 kyant 形状裁切（[glassSurface] 的 Glass 分支
 *   `.clip(shape)`、`PopupGlassCard` 外壳 `graphicsLayer` clip），不靠着色器复刻三段
 *   贝塞尔曲线、也不引入 Curvature 精确着色器的首帧编译开销；
 * - [Capsule]：映射为 `percent = 50` 的圆弧形状（短边一半作半径：方形即正圆、非方形为
 *   各向异性圆弧端，与 [Capsule] 的圆角尺寸一致）；
 * - [Rectangle]：映射为零圆角 [ContinuousCurvatureShape]（矩形快路径，走圆形着色器）；
 * - 旧形状 [ContinuousRoundedCornerShape] / [RoundedCornerShape] 原样透传（兼容旧调用）；
 * - 其它任何 [Shape] 直接抛 [IllegalArgumentException]（不静默回退到其它形状）。
 */
internal fun Shape.toHazeGlassOpticsShape(): Shape = when (this) {
    is RoundedRectangle -> ContinuousCurvatureShape(
        CornerSize(cornerRadius),
        style = CurvatureCornerStyle.Circular,
    )
    is UnevenRoundedRectangle -> ContinuousCurvatureShape(
        topStart = CornerSize(cornerRadii.topStart),
        topEnd = CornerSize(cornerRadii.topEnd),
        bottomEnd = CornerSize(cornerRadii.bottomEnd),
        bottomStart = CornerSize(cornerRadii.bottomStart),
        style = CurvatureCornerStyle.Circular,
    )
    is Capsule -> ContinuousCurvatureShape(percent = 50, style = CurvatureCornerStyle.Circular)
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
 * 玻璃材质的运行时着色器编译较重，切换材质或首次打开带玻璃的
 * 界面时若在主线程临时编译会明显卡顿。
 * 只预热 SkSL 编译，GPU 管线仍由 HWUI 在首次绘制时创建。
 * 编译结果进程内复用、重复/并发调用安全。本函数会阻塞调用线程，请在后台线程调用；
 * API < 33 等无运行时着色器支持的平台直接返回。
 */
public fun prewarmHazeGlassShaders(): Unit {
    prewarmGlassShaders()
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
 * 玻璃边缘折射四项：在 [GlassOptics.regular]（0.7 / 0.15 / 48dp / Edge(20dp)）基础上抬高一档，
 * 增强透镜玻璃感——强度取 clear 预设同档 0.85，位移上限 72dp（有效最大位移
 * 0.85 × 72dp ≈ 61dp，此前 0.75 × 50dp = 37.5dp），边缘带宽 24dp（略宽于 regular 的 20dp，
 * 弯折区向内多铺一点）；heightFraction 只参与光照（specular / ambient 已关），保持 0.20。
 */
private const val HazeGlassRefractionStrength = 0.85f
private const val HazeGlassRefractionHeightFraction = 0.20f
private val HazeGlassRefractionDisplacement: Dp = 72.dp
private val HazeGlassRefractionEdgeWidth: Dp = 24.dp

/**
 * 玻璃材质彩度倍率（在染纱之前作用于折射采样色）：白 / 黑纱 50% 会把彩度压掉一半，
 * 取 Freshaze 允许的上限 2.0 尽量拉回（对齐 liquid-glass frosted 面「奶白但彩度高」的观感；
 * 白纱 50% 后淡色约回到原始彩度，饱和色由 shader 按 sRGB 色域夹紧、不会溢出）。
 */
private const val HazeGlassChromaMultiplier = 2f

/** 自绘边光：内缘亮线宽（外侧柔光按 [HazeGlassEdgeLightSoftWidthRatio] 加宽再叠一遍）。 */
private val HazeGlassEdgeLightWidth = 1.dp

/**
 * 玻璃材质按钮 / 胶囊的亮线宽：在默认 [HazeGlassEdgeLightWidth] 上略粗一档，外侧柔光按
 * [HazeGlassEdgeLightSoftWidthRatio] 同步放大（2.16dp）。仅 [glassSurface] 的 Glass 分支
 * 使用；磨砂材质与玻璃卡仍用默认 1dp。
 */
private val HazeGlassButtonEdgeLightWidth = 1.2.dp

/** 外侧柔光相对亮线的宽度倍率（近似旧 Highlight 的模糊带；收窄，亮线更突出）。 */
private const val HazeGlassEdgeLightSoftWidthRatio = 1.8f

/** 外侧柔光的透明度（亮线保持 1）。 */
private const val HazeGlassEdgeLightSoftAlpha = 0.28f

/**
 * 边光强度：恒取浅色档 70%（深色不再降档到 20%——那一档几乎不可见），
 * 峰值再乘 [HazeGlassEdgeLightPeakScale]（~49%，对齐旧 backdrop Highlight 的 50%）。
 */
private const val HazeGlassEdgeLightIntensity = 0.70f

/** 边光峰值 = 强度 × 此系数（70% → ~49%）。 */
private const val HazeGlassEdgeLightPeakScale = 0.7f

/** 中性染色的向白混合比例——「染色提亮」的基本盘：白面出白边、深色面出灰边。 */
private const val HazeGlassEdgeLightWhiten = 0.6f

/** 全饱和染色的向白混合比例：比中性少混白、保留更多染色本色（蓝 / 红玻璃的染色感更明显）。 */
private const val HazeGlassEdgeLightWhitenTinted = 0.45f

/**
 * 边光默认取色：由玻璃自身染色（忽略其 alpha）向白色混合，「提亮染色」而不是画白描边。
 * 混合比例随染色饱和度从 [HazeGlassEdgeLightWhiten]（中性 → 白 / 灰边）降到
 * [HazeGlassEdgeLightWhitenTinted]（彩色保留更多本色、染色更明显）。
 * 强度恒取浅色档 [HazeGlassEdgeLightIntensity]：光色随染色、亮度不随深浅降档。
 */
private fun defaultGlassEdgeLightColor(base: Color): Color {
    val opaque = base.copy(alpha = 1f)
    val whiten = HazeGlassEdgeLightWhiten -
        (HazeGlassEdgeLightWhiten - HazeGlassEdgeLightWhitenTinted) * opaque.toHslColor().saturation
    return lerp(opaque, Color.White, whiten)
        .copy(alpha = HazeGlassEdgeLightIntensity)
}

/** 定向渐变近端（左上）比例：80%。 */
private const val HazeGlassEdgeLightStartRatio = 0.8f

/** 定向渐变中段比例：左上后衰减到 10%。 */
private const val HazeGlassEdgeLightMidRatio = 0.1f

/** 定向渐变远端（右下）比例：回亮到 75%，与左上主光形成呼应。 */
private const val HazeGlassEdgeLightEndRatio = 0.75f

/**
 * 指向指尖时的三段比例：近端封顶 0.8（与固定方向光的近端峰值一致，按压时最亮透明度
 * 不超过当前按压峰值的 80%——旧值全亮 1 比静止档亮 25%）、中段隐没、远端轻微回亮
 * （0.8 / 0.25 / 0.55）。仍比固定方向光的 0.8 / 0.1 / 0.75 更「近亮远暗」——光源是
 * 一个点而不是一个方向。
 */
private const val HazeGlassDirectedNearRatio = 0.8f
private const val HazeGlassDirectedMidRatio = 0.25f
private const val HazeGlassDirectedEndRatio = 0.55f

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

/** 定向渐变轴的最短长度（px）：两端点几乎重合时渐变没有方向，退回固定轴。 */
private const val HazeGlassLightAxisMinLength = 0.5f

/**
 * 指向指尖时渐变轴远端的再外推比例（相对「指尖关于中心的对称点」）：推到形状之外，
 * 保证远端那一侧完全落地、不在卡缘突然截断。
 */
private const val HazeGlassLightAxisOvershoot = 0.15f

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
 * 放在底色之上、内容之下，`Modifier.matchParentSize()` 铺满卡片（外层宿主用原始 kyant
 * 形状裁切出精确轮廓，如 [PopupGlassCard] 的外壳 `graphicsLayer` clip；本层玻璃光学按
 * 圆弧近似）：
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
 * 强度恒取浅色档、深色下不再变暗：以 `BlendMode.Plus` 叠在材质上、
 * 沿左上→右下定向渐变——加色光随染色提亮，复杂背景上不会像固定白描边；传
 * `Color.Transparent` 关闭。Haze 内置 rim 固定白、edgeOutline 又画在形状外侧会被
 * clip 裁掉，故边光在层内自绘。
 *
 * 玻璃层自身不做采样补偿：Haze 的材质轮廓（rim / 折射边）画在子层形状边界上，
 * 直接反向缩放会把轮廓钉在静止位置。需要缩放动画的宿主用「布局尺寸随缩放取
 * s × 卡面 + 1/s 反向缩放」的形状跟卡方案（见 PopupGlassCard 的
 * glassMotionCompensation），把 [hazeGlassStyle] 的 `cornerScale` 接同一缩放值，
 * 并把边光改挂到随卡缩放的图层（[HazeGlassOutline]）。
 *
 * 指尖（液态）参数全部是可空 lambda、在绘制阶段才求值，静止时传 null 即与既有观感
 * 逐像素一致：
 * - [lightOrigin]：指尖在卡面局部坐标系的 px 位置。非空时边光渐变轴由它反推
 *   （近端指向指尖），并成为光斑中心；
 * - [spotStrength]：光斑强度 0..1（一般接按压进度），0 或 null 不画光斑；
 * - [spotSpread]：松手后的扩散进度 0..1，让光斑在淡出中向外散开。
 *
 * 光斑画在内容之下、边光画在内容之上——顺序反了会把内容一起加色洗白。
 *
 * [performanceMode]：弹层玻璃卡传 [HazePerformanceMode.Quality]——Balanced 把玻璃输入
 * 采样降到约 0.79x，且宽模糊走「降采样副本」链（源先缩小约 5 倍、模糊后再放大叠回），
 * 而玻璃卡的形状跟卡补偿会逐帧改节点几何，采样相位每帧漂移，文字这类高频背景在进出场
 * 与拖拽动画里会闪；Quality 为全分辨率输入采样 + 平台全分辨率模糊链，无降采样相位抖动。
 * 按钮 / 胶囊的几何不逐帧重排（`glassSurface` 不显式指定档位，继承
 * [dev.chrisbanes.haze.LocalHazePerformanceMode]：默认 Balanced，浮层位移 / 缩放动画期经
 * [HazeMotionPerformanceScope] 降到 Performance），不在此列。
 */
@Composable
internal fun HazeGlassSurface(
    input: HazeInput,
    shape: Shape,
    modifier: Modifier = Modifier,
    style: GlassStyle = hazeGlassStyle(),
    performanceMode: HazePerformanceMode = HazePerformanceMode.Balanced,
    edgeLightColor: Color = defaultGlassEdgeLightColor(MaterialTheme.freshColors.glassTint),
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
 * - [MaterialMode.Glass]：Haze Glass 出底——按 [shape] `.clip(shape)` 裁出精确外轮廓、表面
 *   叠染色，与 [HazeGlassSurface] 同一套 [hazeGlassStyle] 配方（[shape] 经
 *   [toHazeGlassOpticsShape] 映射为圆弧光学形状）；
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
 * 边光（仅 Glass / Frosted，Plain 不画）：[edgeLightColor] 默认由 `(tint ?: containerColor)` 向白色混合取色，强度
 * 恒取浅色档，以加色渐变叠在内缘；传 `Color.Transparent` 关闭。Glass 分支亮线取
 * [HazeGlassButtonEdgeLightWidth]（1.2dp，柔光同比 2.16dp），磨砂分支沿用默认 1dp。
 * [edgeLightAlpha] 是边光的额外浓度系数（绘制期读取的 lambda，逐帧动画不触发重组），供聚焦态线性淡尽，
 * 0 = 边光与指尖光斑一并跳过，避免加色边光罩住调用点后挂的 2dp 聚焦描边。
 *
 * 采样：调用方把本组件的采样源（页面 / 浮层内容）挂 `hazeSource(state)`，[state] 传同一个
 * HazeState；材质节点必须在采样源之外（读写同一层是 GPU 反馈环，玻璃 / 磨砂会照见自己）。
 * 玻璃与磨砂都要采样源，[state] 为 null 即无材质可采——宿主采样门控用
 * [currentMaterialMode] / [activeMaterialMode]，不要在调用点按旧玻璃开关摘状态。
 *
 * 形状：单一 [shape: Shape]（默认 [PillShape] 即 kyant `Capsule`）——胶囊传 [PillShape]、
 * 圆角卡传对应 kyant 形状（如 AI 输入卡传 [com.fangyi.freshui.theme.SheetCardShape]），
 * clip / 背景 / 高光 / 玻璃精确轮廓全部同一形状（Glass 的折射等光学按圆弧近似）；Glass
 * 分支接受 kyant shapes 形状或旧 `ContinuousRoundedCornerShape` / `RoundedCornerShape`，
 * 其它 Shape 抛 `IllegalArgumentException`（见 [toHazeGlassOpticsShape]）。
 *
 * 指尖（液态）参数三材质共用、绘制阶段才求值，null 即既有观感：[lightOrigin] 同时
 * 决定边光渐变轴近端与光斑中心，[spotStrength] 为光斑强度 0..1，[spotSpread] 为松手
 * 扩散进度 0..1。
 *
 * 性能档：Frosted / Glass 两个材质分支都不显式传 `performanceMode`，继承
 * [dev.chrisbanes.haze.LocalHazePerformanceMode]（未提供时即默认 Balanced，与既有观感一致）；
 * 浮层容器在位移 / 缩放动画期经 [HazeMotionPerformanceScope] 把它降到 Performance，
 * 动画结束恢复 Balanced，静止观感不变。
 */
@Composable
fun Modifier.glassSurface(
    state: HazeState?,
    containerColor: Color,
    tint: Color? = null,
    shape: Shape = PillShape,
    edgeLightColor: Color = defaultGlassEdgeLightColor(tint ?: containerColor),
    edgeLightAlpha: () -> Float = { 1f },
    baseColor: Color = MaterialTheme.colorScheme.background,
    lightOrigin: (() -> Offset)? = null,
    spotStrength: (() -> Float)? = null,
    spotSpread: (() -> Float)? = null,
): Modifier {
    if (state == null) {
        return background(containerColor, shape).glassHighlights(
            shape = shape,
            edgeLightColor = edgeLightColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightAlpha = edgeLightAlpha,
            edgeLightEnabled = false,
        )
    }
    val material = currentMaterialMode()
    if (material == MaterialMode.Plain) {
        return background(containerColor, shape).glassHighlights(
            shape = shape,
            edgeLightColor = edgeLightColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightAlpha = edgeLightAlpha,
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
            )
            .glassHighlights(
                shape = shape,
                edgeLightColor = edgeLightColor,
                lightOrigin = lightOrigin,
                spotStrength = spotStrength,
                spotSpread = spotSpread,
                edgeLightAlpha = edgeLightAlpha,
            )
    }
    val style = hazeGlassStyle(
        shape = shape,
        tint = resolvedTint,
        baseColor = baseColor,
    )
    return this
        .clip(shape)
        .hazeGlass(
            input = hazeSources(state),
            style = style,
        )
        // 光斑在内容之下（否则文字/图标一起被加色洗白），边光在内容之上；
        // 两者共用同一个指尖位置：边光的近端与光斑中心都指向手指。
        .glassHighlights(
            shape = shape,
            edgeLightColor = edgeLightColor,
            lightOrigin = lightOrigin,
            spotStrength = spotStrength,
            spotSpread = spotSpread,
            edgeLightAlpha = edgeLightAlpha,
            // 玻璃按钮 / 胶囊边光略粗一档（亮线 1.2dp、柔光同比）；磨砂与玻璃卡仍用默认 1dp
            edgeLightWidth = HazeGlassButtonEdgeLightWidth,
        )
}

/**
 * 浮层顶缘光束：把玻璃边光的**观感**搬到一片不透明卡面的顶边上——
 * [com.fangyi.freshui.component.OverlaySheet] 的卡片顶边是它唯一的宿主。
 *
 * 与玻璃边光同源的三件事：`BlendMode.Plus` 加色、光色由玻璃染纱向白色混合
 * （[defaultGlassEdgeLightColor]：浅色白 / 深色灰）、窄亮线 + 宽软晕的纵向衰减。
 * 不同的两件事：
 * - **只画顶缘**：光束裁在卡缘往里 [SheetTopEdgeLightDepth] 的高度内，
 *   圆角以下不画；
 * - **横向是「一束光」**：中心最亮、整条顶边都有光，两端在 [cornerFadeWidth] 内沿圆角
 *   隐没（剖面见 [sheetTopEdgeLightFalloff]）——所以光会**一直铺到圆角上**：圆角处的
 *   横向位置 x 随弧线下降而变小，浓度随之掉到 0，裁剪高度上那 0 出头的一截本来就看不见，
 *   不会留下断口。读作一束光打在卡片顶边、沿两侧圆角散下去。
 *
 * 纵向衰减是**连续**的：alpha 按横向剖面 × 纵向剖面（[sheetTopEdgeLightVerticalFalloff]，
 * 逐像素从 1 连续衰减到 0）× 峰值逐格算进一张低分辨率位图，绘制期只做一次双线性贴图
 * （`Plus` 加色、轮廓 Path 裁剪，与卡片四周边光 [glassCardEdgeLight] 的宽晕位图同款做法）。
 * 早先是在 [`saveLayer`] 离屏层里「横向渐变填轮廓 → `DstIn` 纵向蒙版 → `Plus` 叠回」，
 * 内容每滚一帧就重录一次三步离屏合成；位图把每帧固定成本压到一次贴图（宽晕与横向光束
 * 都是低频渐变，每 dp 1.5 格的采样放大后依然平滑）。
 *
 * 浓度按卡面的**加色余量**定（见 [edgeLightHeadroomAlpha]）：加色最多把像素推到纯白，
 * 浅色卡面（`colorScheme.background` 已接近白）只剩几个百分点的余量、深色卡面几乎全余量，
 * 所以同一套配方浅色下是一条细亮边、深色下才读得出柔和光晕——与玻璃边光的深浅表现同源。
 *
 * 本层没有材质、没有内容：光束位图与轮廓 Path 缓存在 [TopEdgeLightCache]（跨重组与尺寸
 * 变化保留）里，只在宽度 / 光束层高 / 光色变化时才重建——半屏展开时高度逐帧变化，
 * 宽度与 28dp 光束层高不变就复用同一张位图，不再每帧重建渐变与蒙版。宿主把它挂成**最后**
 * 一层铺满卡片（`matchParentSize`）——顶栏顶段是不透明底色（渐变遮罩 / 磨砂兜底），
 * 画在顶栏下面会被整段盖掉。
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
    // 缓存持有者跨重组保留：位图 / 轮廓 Path 只在失效条件命中时重建（见 TopEdgeLightCache）
    val cache = remember(shape) { TopEdgeLightCache() }
    return drawBehind {
        cache.draw(
            scope = this,
            shape = shape,
            lightColor = light,
            cornerFadeWidthPx = cornerFadeWidth.toPx(),
        )
    }
}

/**
 * 顶缘光束的绘制缓存（[glassTopEdgeLight] 专用）：
 * - 光束位图按「宽度 / 光束层高 / 光色 / 隐没段宽」缓存：半屏展开时卡片高度逐帧变化，
 *   但光束层高恒为 min([SheetTopEdgeLightDepth], 卡高) = 28dp、宽度也不变，位图整段复用；
 * - 轮廓 Path 另按尺寸缓存（高度真正变化才重建），绘制期只做一次 `clipPath` + 位图贴图。
 * 实例由调用方 remember，跨重组与尺寸变化保留。
 */
private class TopEdgeLightCache {
    private var bitmap: ImageBitmap? = null
    private var bitmapWidthPx = -1f
    private var bitmapHeightPx = -1f
    private var bitmapLight: Color = Color.Unspecified
    private var bitmapFadePx = -1f
    private var outline: Path? = null
    private var outlineSize: Size = Size.Unspecified

    fun draw(
        scope: DrawScope,
        shape: Shape,
        lightColor: Color,
        cornerFadeWidthPx: Float,
    ) = with(scope) {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) return
        val layerHeight = min(SheetTopEdgeLightDepth.toPx(), height)
        if (layerHeight <= 0f) return
        if (outlineSize != size) {
            outline = shape.createOutline(size, layoutDirection, this).asPath()
            outlineSize = size
        }
        if (bitmap == null || bitmapWidthPx != width || bitmapHeightPx != layerHeight ||
            bitmapLight != lightColor || bitmapFadePx != cornerFadeWidthPx
        ) {
            bitmap = buildTopEdgeLightBitmap(
                lightColor = lightColor,
                peak = lightColor.alpha,
                widthPx = width,
                heightPx = layerHeight,
                density = this,
                cornerFadeWidthPx = cornerFadeWidthPx,
            )
            bitmapWidthPx = width
            bitmapHeightPx = layerHeight
            bitmapLight = lightColor
            bitmapFadePx = cornerFadeWidthPx
        }
        val image = bitmap ?: return
        val path = outline ?: return
        val dstWidth = width.roundToInt()
        val dstHeight = layerHeight.roundToInt()
        if (dstWidth <= 0 || dstHeight <= 0) return
        clipPath(path) {
            drawImage(
                image = image,
                dstOffset = IntOffset.Zero,
                dstSize = IntSize(dstWidth, dstHeight),
                blendMode = BlendMode.Plus,
                filterQuality = FilterQuality.Low,
            )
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
 * 宽晕与亮线共用同一峰值（[HazeGlassEdgeLightPeakScale]）与定向渐变，整圈光强分布仍是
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
    // 光晕位图按尺寸缓存（小型 LRU）：卡片高度随内容变化（多行输入每换一行就改高）时
    // 会在几个高度之间来回切换，回到旧高度直接复用位图，不再重做距离变换
    val density = LocalDensity.current
    val haloCache = remember(shape, light, density) { CardEdgeHaloCache() }
    return drawWithCache {
        val paths = glassEdgeLightPaths(
            shape = shape,
            size = size,
            layoutDirection = layoutDirection,
            density = this,
            withEdgeLight = true,
        )
        val strokePeak = light.alpha * HazeGlassEdgeLightPeakScale
        // 固定轴渐变笔刷与路径同缓存：避免每次重绘新建 ShaderBrush、重建 LinearGradient shader
        val strokeBrush = glassEdgeLightBandBrush(glassEdgeLightAxis(size, null), light, strokePeak)
        val halo = if (size.width > 0f && size.height > 0f) {
            haloCache.get(size) {
                buildCardEdgeHaloBitmap(
                    outline = paths.outline,
                    size = size,
                    density = this,
                    lightColor = light,
                    peak = strokePeak,
                )
            }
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
            clipPath(paths.outline) {
                drawGlassEdgeStroke(
                    path = paths.outline,
                    stroke = paths.coreWidth * 2f,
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

/** 光晕位图按尺寸缓存的最大张数：卡片高度在几个内容高度间来回切换时复用旧位图。 */
private const val CardEdgeHaloCacheEntries = 4

/**
 * 环带距离变换的整数比例：直边一步 = [HaloDistanceScale]，斜边一步 ≈ ×√2（与 chamfer
 * 的 1 / 1.414 同一度量），距离按它放大后存进 Short（环带最多约 45 格，不会溢出）。
 */
private const val HaloDistanceScale = 500
private const val HaloStraightStep = HaloDistanceScale
private const val HaloDiagonalStep = 707

/**
 * 卡片四周光晕位图的小型 LRU 缓存（按位图像素尺寸命中）：位图只在尺寸 / 光色 / 形状
 * 变化时重建，但底部输入卡多行换行等场景会让卡片高度在几个值之间来回跳——保留最近
 * 几张，回到旧高度直接复用，不再重做距离变换。
 */
private class CardEdgeHaloCache {
    private val keys = LongArray(CardEdgeHaloCacheEntries)
    private val bitmaps = arrayOfNulls<ImageBitmap>(CardEdgeHaloCacheEntries)
    private val lastUsed = LongArray(CardEdgeHaloCacheEntries)
    private var clock = 0L

    fun get(size: Size, build: () -> ImageBitmap?): ImageBitmap? {
        val widthPx = size.width.roundToInt()
        val heightPx = size.height.roundToInt()
        val key = (widthPx.toLong() shl 32) or (heightPx.toLong() and 0xFFFFFFFFL)
        for (index in keys.indices) {
            if (bitmaps[index] != null && keys[index] == key) {
                lastUsed[index] = ++clock
                return bitmaps[index]
            }
        }
        val bitmap = build() ?: return null
        var victim = 0
        for (index in keys.indices) {
            if (bitmaps[index] == null) {
                victim = index
                break
            }
            if (lastUsed[index] < lastUsed[victim]) victim = index
        }
        keys[victim] = key
        bitmaps[victim] = bitmap
        lastUsed[victim] = ++clock
        return bitmap
    }
}

/** 环带距离变换用的整型队列：底层数组只扩容不逐次分配，出队用游标推进、排空后归零复用。 */
private class HaloCellQueue(initialCapacity: Int = 1024) {
    private var data = IntArray(initialCapacity)
    private var head = 0
    private var tail = 0

    fun enqueue(value: Int) {
        if (tail == data.size) {
            if (head > data.size / 2) {
                data.copyInto(data, 0, head, tail)
                tail -= head
                head = 0
            } else {
                data = data.copyOf(data.size * 2)
            }
        }
        data[tail++] = value
    }

    fun isNotEmpty(): Boolean = head < tail

    fun dequeue(): Int = data[head++]
}

/**
 * 生成卡片四周的 1→28dp 连续宽晕位图（整卡尺寸，ARGB 颜色 + alpha，尚未预乘）：
 * - 轮廓栅格化成低分辨率二值蒙版（形状路径按 [size] 缩放画进格子）；
 * - 从轮廓边界格出发做队列松弛求每格到最近卡外格的距离（直边一步 500、斜边一步 707，
 *   与 chamfer 同一度量）：**只计算轮廓内侧 28dp 环带以内**的距离——深内区深度远超
 *   光晕范围，不参与变换也不写出（原两遍全卡扫描在卡片大时绝大部分格子都是白算）；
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

    // 外圈垫一格「外部」格：形状贴到画布边时距离仍从卡缘算起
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

    val cellDp = (widthDp / bitmapWidth + heightDp / bitmapHeight) * 0.5f
    val maxDepthDp = SheetTopEdgeLightDepth.value
    // 环带上限（格）：与输出判据 depthDp < maxDepthDp 同口径，取整后多留一格余量
    val bandLimit = ((maxDepthDp / cellDp + 0.5f).toInt() + 1) * HaloDistanceScale
    // 距离状态：0 = 未触及（环带外或深内区）、负 = 在队列中（值为 -距离）、正 = 已落定
    val distance = ShortArray(gridWidth * gridHeight)
    val queue = HaloCellQueue()
    for (gy in 1..bitmapHeight) {
        val row = gy * gridWidth
        for (gx in 1..bitmapWidth) {
            val index = row + gx
            if (!inside[index]) continue
            val step = when {
                !inside[index - gridWidth] || !inside[index + gridWidth] ||
                    !inside[index - 1] || !inside[index + 1] -> HaloStraightStep
                !inside[index - gridWidth - 1] || !inside[index - gridWidth + 1] ||
                    !inside[index + gridWidth - 1] || !inside[index + gridWidth + 1] ->
                    HaloDiagonalStep
                else -> 0
            }
            if (step != 0) {
                distance[index] = (-step).toShort()
                queue.enqueue(index)
            }
        }
    }
    // 队列松弛（只在环带以内传播）：边界格一步到卡外，向内逐圈累加直边 / 斜边步长；
    // 深内区不访问、不写出——光晕在图外区域恒透明
    while (queue.isNotEmpty()) {
        val index = queue.dequeue()
        val queued = distance[index].toInt()
        if (queued >= 0) continue
        val base = -queued
        distance[index] = base.toShort()
        val gy = index / gridWidth
        val gx = index - gy * gridWidth
        for (dy in -1..1) {
            val ny = gy + dy
            if (ny <= 0 || ny >= gridHeight - 1) continue
            val neighborRow = ny * gridWidth
            for (dx in -1..1) {
                if (dx == 0 && dy == 0) continue
                val nx = gx + dx
                if (nx <= 0 || nx >= gridWidth - 1) continue
                val neighbor = neighborRow + nx
                if (!inside[neighbor]) continue
                val next = base + if (dx != 0 && dy != 0) HaloDiagonalStep else HaloStraightStep
                if (next > bandLimit) continue
                val current = distance[neighbor].toInt()
                when {
                    current == 0 -> {
                        distance[neighbor] = (-next).toShort()
                        queue.enqueue(neighbor)
                    }
                    // 已在队列：直接降到更小值，出队时按最新值继续传播
                    current < 0 -> if (current < -next) distance[neighbor] = (-next).toShort()
                    current > next -> {
                        distance[neighbor] = (-next).toShort()
                        queue.enqueue(neighbor)
                    }
                }
            }
        }
    }

    val axis = glassEdgeLightAxis(size, null)
    val axisDx = axis.end.x - axis.start.x
    val axisDy = axis.end.y - axis.start.y
    val axisLengthSquared = axisDx * axisDx + axisDy * axisDy
    val cellPxX = size.width / bitmapWidth
    val cellPxY = size.height / bitmapHeight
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
            val scaled = distance[gridIndex].toInt()
            // 深内区未参与环带变换：深度必超出光晕范围，不写出
            if (scaled <= 0) continue
            val depthDp = (scaled / HaloDistanceScale.toFloat() - 0.5f).coerceAtLeast(0f) * cellDp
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
 * 顶缘光束位图的分辨率（每 dp 采样格数）：与卡片四周宽晕同款（1.5 格/dp）——横向光束与
 * 纵向剖面都是低频渐变，低分辨率逐格求值后绘制期双线性放大依然平滑，成本压到一张
 * 「卡宽 × 28dp」的小图，只随宽度 / 光束层高 / 光色重建（见 [TopEdgeLightCache]）。
 */
private const val TopEdgeLightCellsPerDp = 1.5f

/**
 * 生成顶缘光束位图（光束层区域，ARGB 颜色 + alpha，尚未预乘）：每格
 * alpha = 峰值 [`peak`] × 横向剖面 [sheetTopEdgeLightFalloff]（t 取格心横坐标 / 宽）×
 * 纵向剖面 [sheetTopEdgeLightVerticalFalloff]（深度取格心在光束层内的纵向位置换算到
 * 光束层高口径——与原纵向渐变把 [SheetTopEdgeLightDepth] 铺满光束层一致），RGB 统一取
 * [lightColor]（浅色白 / 深色灰）。绘制期只做一次 `Plus` 贴图，不再有 `saveLayer` 离屏层。
 */
private fun buildTopEdgeLightBitmap(
    lightColor: Color,
    peak: Float,
    widthPx: Float,
    heightPx: Float,
    density: Density,
    cornerFadeWidthPx: Float,
): ImageBitmap? {
    if (widthPx <= 0f || heightPx <= 0f || peak <= 0f) return null
    val widthDp = widthPx / density.density
    val heightDp = heightPx / density.density
    val bitmapWidth = (widthDp * TopEdgeLightCellsPerDp).roundToInt().coerceAtLeast(1)
    val bitmapHeight = (heightDp * TopEdgeLightCellsPerDp).roundToInt().coerceAtLeast(1)
    val fadeRatio = if (widthPx > 0f) cornerFadeWidthPx / widthPx else 0.5f
    val maxDepthDp = SheetTopEdgeLightDepth.value
    val red = (lightColor.red * 255f).roundToInt().coerceIn(0, 255)
    val green = (lightColor.green * 255f).roundToInt().coerceIn(0, 255)
    val blue = (lightColor.blue * 255f).roundToInt().coerceIn(0, 255)
    val rgb = (red shl 16) or (green shl 8) or blue
    val output = IntArray(bitmapWidth * bitmapHeight)
    for (cy in 0 until bitmapHeight) {
        // 与原纵向渐变的采样口径一致：位置比例 f 处的深度 = maxDepth × f
        val depthDp = maxDepthDp * (cy + 0.5f) / bitmapHeight
        val depthAlpha = sheetTopEdgeLightVerticalFalloff(depthDp, maxDepthDp)
        if (depthAlpha <= 0f) continue
        val rowBase = cy * bitmapWidth
        for (cx in 0 until bitmapWidth) {
            val t = (cx + 0.5f) / bitmapWidth
            val alpha = (peak * sheetTopEdgeLightFalloff(t, fadeRatio) * depthAlpha)
                .coerceIn(0f, 1f)
            val a = (alpha * 255f).roundToInt()
            if (a > 0) output[rowBase + cx] = (a shl 24) or rgb
        }
    }
    return Bitmap.createBitmap(output, bitmapWidth, bitmapHeight, Bitmap.Config.ARGB_8888)
        .asImageBitmap()
}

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

/** 横向剖面采样段数已并入光束位图（见 [buildTopEdgeLightBitmap]），此处不再有渐变色标 */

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
    edgeLightColor: Color = defaultGlassEdgeLightColor(MaterialTheme.freshColors.glassTint),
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
 * 边光渐变轴：`start` 是近端、`end` 是远端，三段比例按 [near] / [mid] / [far] 取。
 * 把两端点与三条比例绑在一起，形状 / 指向只在这里算一次。
 */
internal data class GlassEdgeLightAxis(
    val start: Offset,
    val end: Offset,
    val near: Float,
    val mid: Float,
    val far: Float,
)

/**
 * 由指尖反推边光渐变轴（纯函数，便于单测）：
 * - **无指尖** → 固定左上：渐变轴从左上角指向对角垂足（`2wh²/D, 2w²h/D`，
 *   D = w²+h²），三段 0.8 / 0.1 / 0.75。这条就是既有实现的那一条，静止态逐像素不变；
 * - **有指尖** → 近端放在指尖、远端放在「指尖关于卡面中心的对称点」再向外推 15%，
 *   三段 0.8 / 0.25 / 0.55（近端封顶与固定档同为 0.8，按压时最亮不超过静止档）；指尖落在
 *   左上角时与固定轴同向，只是拉长——按下不会有跳轴。
 *
 * **本函数不再做死区退化**：早先指尖贴近中心时直接返回固定轴，结果是轴在死区边界上
 * 硬切（按住划过中心会看到边光「啪」地换方向）。现在轴照常指向指尖，由
 * [glassLightDirectedProximity] 给出连续的指向权重、在 [drawGlassEdgeLight] 里与固定轴
 * 交叉淡变——死区内权重趋零，等价于固定轴，但过渡是平滑的。
 * 只在两端点几乎重合（指尖压得极准）时退回固定轴：零长度渐变没有方向可言。
 *
 * 指尖先钳进卡面矩形（指针在留白上时不会把轴拽到卡外），RTL 无镜像问题：两端点都是
 * 左上原点的 px。
 */
internal fun glassEdgeLightAxis(size: Size, lightOrigin: Offset?): GlassEdgeLightAxis {
    val width = size.width
    val height = size.height
    val diagonal = width * width + height * height
    val fixed = GlassEdgeLightAxis(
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
    val light = lightOrigin ?: return fixed
    val clamped = Offset(
        x = light.x.coerceIn(0f, width),
        y = light.y.coerceIn(0f, height),
    )
    val center = Offset(width / 2f, height / 2f)
    val mirrored = center * 2f - clamped
    val end = mirrored + (mirrored - clamped) * HazeGlassLightAxisOvershoot
    if ((end - clamped).getDistance() < HazeGlassLightAxisMinLength) return fixed
    return GlassEdgeLightAxis(
        start = clamped,
        end = end,
        near = HazeGlassDirectedNearRatio,
        mid = HazeGlassDirectedMidRatio,
        far = HazeGlassDirectedEndRatio,
    )
}

/**
 * 指尖指向的连续权重 0..1（纯函数，便于单测）：决定边光「转向指尖」占几成，
 * 与固定左上轴按它交叉淡变。
 *
 * 死区（距中心不足短边 [HazeGlassLightOriginDeadZone]）以内恒 0——袖珍控件（47dp 圆钮）
 * 点正中时边光留在左上，而不是被一枚几乎为零的轴硬拽到手指上；死区外再用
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
 * 玻璃装饰层的缓存几何：形状精确轮廓（光斑裁剪路径 + 边光描边原路径）与两档描边线宽。
 *
 * 边光不再重建内缩形状：描边直接沿原始 kyant 轮廓居中画（stroke = 可见带宽 × 2），
 * 再 `clipPath` 到轮廓内侧，可见带宽与旧实现一致，圆角严格贴合 shapes 库连续曲线。
 * 这些 Path 原先在 `drawWithContent` 里每帧重建（光斑 1 次、边光 2 次 `createOutline`），
 * 而玻璃胶囊密集的页面（顶栏 / 导航栏 / 列表卡）每帧都在重画。改用 `drawWithCache` 后
 * 只在图层尺寸变化时重建一次，绘制期只改 Brush 与 alpha。
 */
private class GlassEdgeLightPaths(
    val outline: Path,
    val coreWidth: Float,
    val softWidth: Float,
)

/**
 * 玻璃的两层自绘高光：光斑在内容之下（否则文字/图标一起被加色洗白）、边光在内容之上。
 * 三个 lambda 每帧只求值一次，光斑与边光共用同一个指尖位置与同一段进度。
 *
 * [edgeLightEnabled] 为 false 时只画指尖光斑、不画边光与描边（Plain 材质用；光斑仍取
 * [edgeLightColor] 的光色）；边光与光斑都没有可绘制输入时（无有效边光，且 [lightOrigin] /
 * [spotStrength] 缺一）直接返回原 Modifier，不挂绘制层也不建路径——玻璃卡的材质子层就是
 * 这种情况（边光与光斑都由外层 [HazeGlassOutline] 画），缩放补偿逐帧改尺寸时不会再空转
 * 重建几何。
 *
 * [edgeLightAlpha] 是边光浓度系数（绘制期读取，供聚焦态随描边进度线性淡尽，不触发重组）：
 * 按 0..1 钳制，≤ 0 时边光与指尖光斑一并跳过（等价于传入 alpha 为 0 的边光色）；默认 1 沿用
 * 缓存笔刷，逐帧只乘到绘制 alpha 上、不重建渐变。
 *
 * [shape] 视为在组件生命周期内不变（调用点都传常量形状），路径按尺寸缓存；
 * 尺寸变化（弹出生长 / 缩放补偿）时 [drawWithCache] 会自动重建。
 * [edgeLightWidth] 是亮线宽度（柔光按 [HazeGlassEdgeLightSoftWidthRatio] 同比），默认
 * [HazeGlassEdgeLightWidth]；仅 [glassSurface] 的 Glass 分支传更粗一档。
 */
private fun Modifier.glassHighlights(
    shape: Shape,
    edgeLightColor: Color,
    lightOrigin: (() -> Offset)?,
    spotStrength: (() -> Float)?,
    spotSpread: (() -> Float)?,
    edgeLightEnabled: Boolean = true,
    edgeLightWidth: Dp = HazeGlassEdgeLightWidth,
    edgeLightAlpha: (() -> Float)? = null,
): Modifier {
    val drawEdgeLight = edgeLightEnabled && edgeLightColor.alpha > 0f
    if (!drawEdgeLight && (lightOrigin == null || spotStrength == null)) return this
    return drawWithCache {
        // 边光是透明色（如弹层卡面层：描边改挂 HazeGlassOutline）或 Plain 材质关闭边光时
        // 不建描边路径——那类图层在进出场动画里逐帧改尺寸，缓存层没必要为不画的东西重建 Path
        val paths = glassEdgeLightPaths(
            shape = shape,
            size = size,
            layoutDirection = layoutDirection,
            density = this,
            withEdgeLight = drawEdgeLight,
            edgeLightWidth = edgeLightWidth,
        )
        // 静止态（权重 0，绝大多数帧）的固定轴与渐变笔刷随路径一起缓存：ShaderBrush 按
        // 实例缓存 shader，每帧新建会让 LinearGradient shader 重复创建
        val peak = edgeLightColor.alpha * HazeGlassEdgeLightPeakScale
        val fixedAxis = glassEdgeLightAxis(size, null)
        val fixedBrush = if (drawEdgeLight) {
            glassEdgeLightBandBrush(fixedAxis, edgeLightColor, peak)
        } else {
            null
        }
        // 指向指尖的边光笔刷缓存：按压 / 拖动期间轴随指尖逐帧变化，原实现每帧新建
        // LinearGradient；按量化后的轴端点复用，按住不动时零重建、拖动时只随移动换新
        val directedBrushCache = if (drawEdgeLight) {
            DirectedEdgeBrushCache(
                lightColor = edgeLightColor,
                peak = peak,
                quantumPx = DirectedAxisQuantum.toPx(),
            )
        } else {
            null
        }
        // 指尖光斑的单位径向笔刷（半径 1、圆心在原点）：绘制期平移到指尖、缩放到实际半径、
        // 沿轮廓裁剪后贴图——不再每帧新建 RadialGradient shader；笔刷颜色固定，光斑强度
        // 逐帧只乘到绘制 alpha 上
        val spotBrush = Brush.radialGradient(
            0f to edgeLightColor.copy(alpha = 1f),
            HazeGlassSpotMidStop to edgeLightColor.copy(alpha = HazeGlassSpotMidRatio),
            1f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f,
        )
        onDrawWithContent {
            val light = lightOrigin?.invoke()
            val strength = spotStrength?.invoke() ?: 0f
            val edgeAlpha = edgeLightAlpha?.invoke()?.coerceIn(0f, 1f) ?: 1f
            if (edgeAlpha > 0f) {
                drawGlassSpotlight(
                    paths = paths,
                    center = light,
                    lightColor = edgeLightColor,
                    strength = strength,
                    spread = spotSpread?.invoke() ?: 0f,
                    cardSize = size,
                    alpha = edgeAlpha,
                    unitBrush = spotBrush,
                )
            }
            drawContent()
            if (fixedBrush != null && edgeAlpha > 0f && directedBrushCache != null) {
                drawGlassEdgeLight(
                    paths = paths,
                    lightColor = edgeLightColor,
                    lightOrigin = light,
                    directedWeight = strength,
                    cardSize = size,
                    peak = peak,
                    fixedAxis = fixedAxis,
                    fixedBrush = fixedBrush,
                    directedBrushCache = directedBrushCache,
                    alpha = edgeAlpha,
                )
            }
        }
    }
}

/** 指向轴渐变笔刷量化步长（dp）：轴端点按它量化后作为笔刷复用键，误差远小于柔光带宽。 */
private val DirectedAxisQuantum: Dp = 4.dp

/**
 * 指向轴渐变笔刷的复用缓存（按压 / 拖动期间逐帧复用）：按住不动时轴不变、拖动时也只缓慢
 * 变化，按量化后的轴端点复用同一 `LinearGradient`，命中即不再新建 ShaderBrush。
 */
private class DirectedEdgeBrushCache(
    private val lightColor: Color,
    private val peak: Float,
    private val quantumPx: Float,
) {
    private var keyStartX = Int.MIN_VALUE
    private var keyStartY = Int.MIN_VALUE
    private var keyEndX = Int.MIN_VALUE
    private var keyEndY = Int.MIN_VALUE
    private var brush: Brush? = null

    fun brush(axis: GlassEdgeLightAxis): Brush {
        val sx = (axis.start.x / quantumPx).roundToInt()
        val sy = (axis.start.y / quantumPx).roundToInt()
        val ex = (axis.end.x / quantumPx).roundToInt()
        val ey = (axis.end.y / quantumPx).roundToInt()
        val cached = brush
        if (cached != null && sx == keyStartX && sy == keyStartY && ex == keyEndX && ey == keyEndY) {
            return cached
        }
        keyStartX = sx
        keyStartY = sy
        keyEndX = ex
        keyEndY = ey
        return glassEdgeLightBandBrush(axis, lightColor, peak).also { brush = it }
    }
}

/** 构建 [GlassEdgeLightPaths]（只在缓存失效时调用）。[withEdgeLight] 为 false 时跳过描边线宽。 */
private fun glassEdgeLightPaths(
    shape: Shape,
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
    withEdgeLight: Boolean,
    edgeLightWidth: Dp = HazeGlassEdgeLightWidth,
): GlassEdgeLightPaths {
    val outline = edgeLightOutlinePath(shape, size, layoutDirection, density)
    if (!withEdgeLight) {
        return GlassEdgeLightPaths(outline, 0f, 0f)
    }
    val coreWidth = with(density) { edgeLightWidth.toPx() }
    val softWidth = coreWidth * HazeGlassEdgeLightSoftWidthRatio
    return GlassEdgeLightPaths(
        outline = outline,
        coreWidth = coreWidth,
        softWidth = softWidth,
    )
}

/**
 * 边光描边与光斑共用的形状轮廓路径：直接取原始 kyant 形状的精确轮廓（不做内缩、
 * 不平移）；亮线与柔光通过「居中描边 + 裁到轮廓内侧」得到内侧带宽。
 */
internal fun edgeLightOutlinePath(
    shape: Shape,
    size: Size,
    layoutDirection: LayoutDirection,
    density: Density,
): Path = shape.createOutline(size, layoutDirection, density).asPath()

/**
 * 沿形状内缘画自绘边光（旧 backdrop Highlight 的等价物）：加色（[BlendMode.Plus]）叠在
 * 染纱后的玻璃面上，边光自然呈染色提亮。
 *
 * 渐变轴有三种落法，权重 = 按压进度 × [glassLightDirectedProximity]：
 * - 权重为 0（静止 / 抬手淡尽 / 指尖压在死区里）→ 固定左上：左上 80% → 中段 10% →
 *   右下 75%，中段隐没线
 *   （t=0.5）恰好穿过右上 / 左下两个圆角，两端隐没点卡在胶囊曲线上——与形状宽高比
 *   无关（圆形即对角 45°）。这就是既有实现的逐像素原样；
 * - 权重满（按住 / 拖动，且指尖离开死区）→ 由指尖反推（[glassEdgeLightAxis]），
 *   近端封顶 0.8（与固定档最亮持平，不压过按压高光）：点光源比方向光更「近亮远暗」，
 *   读作指尖压出的那一圈亮边；
 * - 两者之间（按下淡入 / 抬手淡出 / 指尖在死区斜坡上移动）→ 两条轴按权重叠画，
 *   边光**转**过去而不是啪地跳过去。
 *
 * 两遍叠画：宽而淡的外侧柔光 + 窄而亮的内缘线，近似旧 Highlight 的模糊带。
 */
private fun DrawScope.drawGlassEdgeLight(
    paths: GlassEdgeLightPaths,
    lightColor: Color,
    lightOrigin: Offset?,
    directedWeight: Float,
    cardSize: Size,
    peak: Float,
    fixedAxis: GlassEdgeLightAxis,
    fixedBrush: Brush,
    directedBrushCache: DirectedEdgeBrushCache,
    alpha: Float = 1f,
) {
    if (lightColor.alpha <= 0f || alpha <= 0f) return
    if (cardSize.width <= 0f || cardSize.height <= 0f) return
    if (paths.coreWidth <= 0f || paths.softWidth <= 0f) return
    val weight = if (lightOrigin == null) {
        0f
    } else {
        (directedWeight.coerceIn(0f, 1f) *
            glassLightDirectedProximity(cardSize, lightOrigin)).coerceIn(0f, 1f)
    }
    // 指向轴只在真正有权重时才需要（权重 0 时全程用固定轴的缓存笔刷）；笔刷经缓存复用，
    // 按住不动时不再逐帧新建 LinearGradient
    val directed = if (weight > 0f) glassEdgeLightAxis(cardSize, lightOrigin) else fixedAxis
    when {
        weight <= 0f -> drawGlassEdgeBand(paths, fixedBrush, alpha = alpha)
        weight >= 1f -> drawGlassEdgeBand(
            paths,
            directedBrushCache.brush(directed),
            alpha = alpha,
        )
        else -> {
            // 两条轴都是加色（BlendMode.Plus），各自按权重取 alpha，叠出来就是交叉淡变：
            // 权重 0.5 时两条各半，亮度与单画一条时相当，不会出现中段变暗的凹陷
            drawGlassEdgeBand(paths, fixedBrush, alpha = (1f - weight) * alpha)
            drawGlassEdgeBand(
                paths,
                directedBrushCache.brush(directed),
                alpha = weight * alpha,
            )
        }
    }
}

/** 一条渐变轴上的两遍描边（外侧柔光 + 内缘亮线）。[alpha] 供两条轴交叉淡变时加权。 */
private fun DrawScope.drawGlassEdgeBand(
    paths: GlassEdgeLightPaths,
    brush: Brush,
    alpha: Float = 1f,
) {
    // 描边沿原始轮廓居中绘制，再裁到轮廓内侧：可见带宽 = stroke / 2，
    // 两遍都完整落在形状内侧（不外溢成光晕），圆角贴合原始连续曲率
    clipPath(paths.outline) {
        drawGlassEdgeStroke(
            path = paths.outline,
            stroke = paths.softWidth * 2f,
            brush = brush,
            alpha = HazeGlassEdgeLightSoftAlpha * alpha,
        )
        drawGlassEdgeStroke(
            path = paths.outline,
            stroke = paths.coreWidth * 2f,
            brush = brush,
            alpha = alpha,
        )
    }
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
    paths: GlassEdgeLightPaths,
    center: Offset?,
    lightColor: Color,
    strength: Float,
    spread: Float,
    cardSize: Size,
    alpha: Float = 1f,
    unitBrush: Brush,
) {
    if (center == null || strength <= 0f || lightColor.alpha <= 0f || alpha <= 0f) return
    val peak = lightColor.alpha * alpha * HazeGlassSpotPeak * strength.coerceIn(0f, 1f)
    if (peak <= 0f) return
    val radius = glassSpotRadius(cardSize, strength, spread)
    if (radius <= 0f) return
    // 缓存的单位径向笔刷：画布先平移到指尖、按半径缩放，再画一个单位方块的贴图；
    // 轮廓裁剪成卡面形状（与原来 drawPath(outline, radialGradient) 等价）
    clipPath(paths.outline) {
        withTransform({
            translate(center.x, center.y)
            scale(radius, radius, pivot = Offset.Zero)
        }) {
            drawRect(
                brush = unitBrush,
                topLeft = Offset(-1f, -1f),
                size = Size(2f, 2f),
                alpha = peak,
                blendMode = BlendMode.Plus,
            )
        }
    }
}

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
