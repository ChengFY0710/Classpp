package com.fangyi.freshui.effect

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isGlassStyleEnabled
import com.fangyi.freshui.theme.toHslColor
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.glass.ContinuousRoundedCornerShape
import dev.chrisbanes.haze.glass.GlassStyle
import dev.chrisbanes.haze.glass.OpticalSizeValue
import dev.chrisbanes.haze.glass.hazeGlass

/**
 * 全 app 唯一的玻璃材质（Haze Glass）：
 * - 观感参数 [hazeGlassStyle]——弹层玻璃卡、顶栏胶囊、导航胶囊、浮层按钮、搜索框 / 地址栏等
 *   全部走它，改一处全局生效；
 * - 卡面组件 [HazeGlassSurface]（自带边光，缩放补偿宿主另见 [HazeGlassOutline]）；
 * - 按钮 / 胶囊的底材 `Modifier.glassSurface`——玻璃与非玻璃回退一次接好。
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
 * - shape：连续圆角，默认 16dp（玻璃卡同尺寸，见 [HazeGlassCornerRadius]）；胶囊 /
 *   圆形按钮传 [HazeGlassPillShape]（percent 50：短边一半作半径、正圆端，方形即正圆）。
 *   Haze 只接受自己的 RoundedCornerShape / ContinuousRoundedCornerShape，吃不了
 *   kyant shapes 的 RoundedRectangle；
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
 *   **加色边光**（`BlendMode.Plus` + 左上→右下定向渐变，两端隐没点卡在圆角上）——光色由玻璃染色向白色混合、
 *   叠加在染纱后的玻璃面上，边光自然呈染色提亮、不再是一道固定白光，
 *   对齐旧 backdrop Highlight 的手感。强度恒取浅色档 70%（深色不再降到 20%、几乎不可见），
 *   光色仍随染色提亮、彩色染色保留更多本色：白面出白边、蓝玻璃出浅蓝边、深色面出灰边
 *   （不是纯白描边）。
 *   specular 方向对齐旧 backdrop：exponent 24 → 14（比预设更宽柔、比 10 更集中）、
 *   光源移左上形成斜向反光。边光常亮、随所在图层缩放（不做渐入）。
 *
 * [cornerScale] 服务缩放动画的形状跟卡补偿（见 PopupGlassCard 的
 * glassMotionCompensation）：形状圆角逐帧取 `cornerRadius × cornerScale()`，
 * 让玻璃材质轮廓在采样钉住背景的同时仍贴住缩放后的卡缘。lambda 需读取弹层生命周期内
 * 同一份动画状态（Style 块会观察它并逐帧重解析，不重组调用点）；null 表示恒 1。
 * [shape] 非空时直接用它，[cornerRadius] / [cornerScale] 不再参与。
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
    shape: ContinuousRoundedCornerShape? = null,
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
            // 圆角随缩放补偿逐帧取值（动画过冲也只在小范围，coerce 兜住异常输入）
            val scale = (cornerScale?.invoke() ?: 1f).coerceIn(0f, 4f)
            shape(shape ?: ContinuousRoundedCornerShape(cornerRadius * scale))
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
 * 默认玻璃模糊半径（4dp）：顶栏 / 导航胶囊、浮层按钮、搜索框 / 地址栏等按钮级玻璃取这一档。
 * 小尺寸控件不单独降档——同一套材质是「全项目同一玻璃」的前提。
 */
val HazeGlassBlurRadius: Dp = 4.dp

/**
 * 弹层玻璃卡（[com.fangyi.freshui.component.PopupMenuCard] 与课表周数选择弹窗）的模糊半径：
 * 卡片面积大、背后内容密，取更深一档 10dp 保证卡面可读；按钮级玻璃仍用
 * [HazeGlassBlurRadius]（4dp）。
 */
val HazeGlassCardBlurRadius: Dp = 10.dp

/** 玻璃卡（非胶囊）的统一圆角；胶囊 / 圆形组件用 [HazeGlassPillShape]。 */
val HazeGlassCornerRadius: Dp = 16.dp

/**
 * 胶囊玻璃形状：`percent = 50` 标准胶囊（短边一半作半径，两端正圆；
 * 方形组件传它即正圆——设置页 47dp 圆钮、AI 发送圆钮）。
 *
 * 端部为什么不是连续曲率：Haze 的 `fitSmoothingTo` 每边上限为
 * `(边长 − 相邻两角半径和) / (0.5287 × 半径和)`，percent = 50 时短边上限为 0，
 * smoothing 被强制归零——「标准胶囊 + 连续曲率端」不可兼得（KDoc 明示 capsule
 * draws circular ends）。半径压到短边一半以下可解锁连续端（percent 45 ≈ 0.21、
 * 40 ≈ 0.47、33 ≈ 0.97，拟合后足迹与标准胶囊完全一致），2026-12-11 试过 45 档后
 * 决定保持正圆端。
 *
 * 调用点的 clip / 描边 / 投影 / 按压提亮形状统一经 [glassPillShape] 解析：
 * 玻璃态 = 本形状，非玻璃态回退 shapes 库 [PillShape]（kyant Capsule）。
 */
val HazeGlassPillShape: ContinuousRoundedCornerShape = ContinuousRoundedCornerShape(percent = 50)

/**
 * 胶囊形状按当前材质解析（门控与 [glassSurface] / [glassPressFeedback] 同口径）：
 * 玻璃开启（[state] 非空且 [isGlassStyleEnabled]）= [HazeGlassPillShape]（标准胶囊，
 * 正圆端，材质与轮廓同形状）；否则回退 shapes 库 [PillShape]（kyant Capsule 的
 * 连续曲率全圆角）。玻璃胶囊调用点的 clip / 描边 / 投影 / 按压提亮形状统一用它，
 * 开关切换时轮廓由材质层一次接好，调用点不再各自判断开关。
 */
@Composable
fun glassPillShape(state: HazeState?): Shape =
    if (state != null && isGlassStyleEnabled()) HazeGlassPillShape else PillShape

/** 自绘边光：内缘亮线宽（外侧柔光按 [HazeGlassEdgeLightSoftWidthRatio] 加宽再叠一遍）。 */
private val HazeGlassEdgeLightWidth = 1.dp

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
 * 按钮 / 胶囊玻璃的默认染色浓度：未显式传 tint 时 `containerColor` 按这档染色
 * （迁移前 backdrop 的 Pill 档同值）。显式 tint 自带浓度、不在此覆盖（导航选中 0.70 /
 * 未选 0.55）；玻璃卡不算按钮，走 [hazeGlassStyle] 的 `glassTint` 令牌浓度。
 */
val HazeGlassButtonTintAlpha: Float = 0.70f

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
 */
@Composable
fun HazeGlassSurface(
    input: HazeInput,
    shape: Shape,
    modifier: Modifier = Modifier,
    style: GlassStyle = hazeGlassStyle(),
    edgeLightColor: Color = defaultGlassEdgeLightColor(MaterialTheme.freshColors.glassTint),
) {
    Box(
        modifier = modifier
            .hazeGlass(
                input = input,
                style = style,
                performanceMode = HazePerformanceMode.Balanced,
            )
            .drawWithContent {
                drawContent()
                drawGlassEdgeLight(shape, edgeLightColor)
            },
    )
}

/**
 * 玻璃按钮 / 胶囊的统一底材（玻璃与非玻璃二选一，全 app 共用一套参数）：
 * [state] 非空且玻璃材质开启时由 Haze Glass 出底——采样内容裁进 [shape]，表面叠染色；
 * null / 开关关闭维持实心底 [Modifier.background]。与 [HazeGlassSurface] 同一套观感
 * （同一个 [hazeGlassStyle] 配方、同一条自绘边光），差别只在调用形态：本函数是
 * 普通 Modifier，可直接接在组件现有的按压反馈 / 投影 / 手势链里。
 *
 * 染色口径：显式 [tint] 用其自身 alpha（导航选中蓝 0.70 / 未选白 0.55）；未传时
 * `containerColor` 取 [HazeGlassButtonTintAlpha]（0.70，迁移前 Pill 档）——按钮的
 * 语义色始终读得出来（确认钮主题蓝、动作钮白、选中分组蓝）。
 *
 * 底色：Haze 玻璃输出 α 跟随采样 α，采样源在按钮背后没有内容时（顶栏下方内容还没
 * 滚到、卡片留白）材质整块透明、染色完全不可见（只剩一圈边光）。[baseColor] 以
 * `GlassStyle.backgroundColor` 合成在采样内容之后兜底，默认主题页面底
 * `colorScheme.background`；特殊页面（如课表 BrightFresh 的周数胶囊）传本页页面底。
 *
 * 边光：[edgeLightColor] 默认由 `(tint ?: containerColor)` 向白色混合取色（浅蓝玻璃出
 * 浅蓝边、白 / 深色面出白 / 灰边），强度恒取浅色档、不随深色变暗，以加色渐变叠在内缘
 * （见 drawGlassEdgeLight），光随染纱提亮、沿周长有强弱；传 `Color.Transparent` 关闭。
 *
 * 采样：调用方把本组件的采样源（页面 / 浮层内容）挂 `hazeSource(state)`，[state] 传同一个
 * HazeState；玻璃节点必须在采样源之外（读写同一层是 GPU 反馈环，玻璃会照见自己）。
 * 开关门控收在本函数内（[isGlassStyleEnabled]，含 SDK 双门控）：[state] 为 null 或开关
 * 关闭即原实心底——宿主只判断「有没有采样源」，不必各自再叠一遍开关判定（内容色的
 * 二选一除外）。
 *
 * 非玻璃回退形状：[fallbackShape] 只用于 null / 开关关闭时的实心底。胶囊调用点传
 * [PillShape]（shapes 库 Capsule 的连续曲率全圆角）——非玻璃态与全 app 实心胶囊
 * 同源，玻璃的回退底不再沿用 Haze 形状；不传则沿用 [shape]（玻璃卡场景两者一致）。
 */
@Composable
fun Modifier.glassSurface(
    state: HazeState?,
    containerColor: Color,
    tint: Color? = null,
    shape: ContinuousRoundedCornerShape = HazeGlassPillShape,
    fallbackShape: Shape = shape,
    edgeLightColor: Color = defaultGlassEdgeLightColor(tint ?: containerColor),
    baseColor: Color = MaterialTheme.colorScheme.background,
): Modifier {
    if (state == null || !isGlassStyleEnabled()) return background(containerColor, fallbackShape)
    val style = hazeGlassStyle(
        shape = shape,
        tint = tint ?: containerColor.copy(alpha = HazeGlassButtonTintAlpha),
        baseColor = baseColor,
    )
    return this
        .hazeGlass(
            input = hazeSources(state),
            style = style,
            performanceMode = HazePerformanceMode.Balanced,
        )
        .drawWithContent {
            drawContent()
            drawGlassEdgeLight(shape, edgeLightColor)
        }
}

/**
 * 玻璃边光的独立绘制层（无材质、空内容）：供做缩放采样补偿的宿主把边光挂回
 * 随卡缩放的图层——补偿子层（1/s 反向缩放）里的边光会失去卡壳的缩放。形状按本层
 * 尺寸创建、随所在图层一起缩放；通常 `Modifier.matchParentSize()` 铺在玻璃层之上、
 * 内容之下，颜色默认同 [HazeGlassSurface]。
 */
@Composable
internal fun HazeGlassOutline(
    shape: Shape,
    modifier: Modifier = Modifier,
    edgeLightColor: Color = defaultGlassEdgeLightColor(MaterialTheme.freshColors.glassTint),
) {
    Box(
        modifier = modifier.drawWithContent {
            drawContent()
            drawGlassEdgeLight(shape, edgeLightColor)
        },
    )
}

/**
 * 沿形状内缘画自绘边光（旧 backdrop Highlight 的等价物）：加色（[BlendMode.Plus]）叠在
 * 染纱后的玻璃面上，边光自然呈染色提亮。光照方向固定左上（与 specular 的
 * `lightPosition = TopStart` 同向）：渐变轴按形状对角的垂足方向取，
 * 左上 80% → 中段 10% → 右下 75%——中段隐没线（t=0.5）恰好穿过右上 / 左下两个圆角，
 * 两端隐没点卡在胶囊的曲线上；边光因此有明确的投影方向感，而不是均匀一圈。
 * 两遍叠画：宽而淡的外侧柔光 + 窄而亮的内缘线，近似旧 Highlight 的模糊带。
 * 描边整体内缩半线宽，避免被形状 clip 切掉一半。
 */
private fun DrawScope.drawGlassEdgeLight(shape: Shape, lightColor: Color) {
    if (lightColor.alpha <= 0f) return
    val core = HazeGlassEdgeLightWidth.toPx()
    val peak = lightColor.alpha * HazeGlassEdgeLightPeakScale
    // 渐变轴终点按对角垂足取（2wh²/D, 2w²h/D，D = w²+h²）：由此 t=0 / 0.5 / 1 恰好
    // 投影到左上角 / 右上与左下角 / 右下角——中段隐没线穿过右上、左下两个圆角，
    // 两端隐没点落在胶囊曲线上，与形状宽高比无关（圆形即对角 45°）
    val diagonal = size.width * size.width + size.height * size.height
    fun bandBrush(alpha: Float): Brush = Brush.linearGradient(
        0f to lightColor.copy(alpha = alpha * HazeGlassEdgeLightStartRatio),
        0.5f to lightColor.copy(alpha = alpha * HazeGlassEdgeLightMidRatio),
        1f to lightColor.copy(alpha = alpha * HazeGlassEdgeLightEndRatio),
        start = Offset.Zero,
        end = Offset(
            x = 2f * size.width * size.height * size.height / diagonal,
            y = 2f * size.width * size.width * size.height / diagonal,
        ),
    )
    // 各自按自身线宽内缩，两遍都完整落在形状内侧（不外溢成光晕）
    drawGlassEdgeStroke(
        shape,
        core * HazeGlassEdgeLightSoftWidthRatio,
        bandBrush(peak),
        alpha = HazeGlassEdgeLightSoftAlpha,
    )
    drawGlassEdgeStroke(shape, core, bandBrush(peak), alpha = 1f)
}

private fun DrawScope.drawGlassEdgeStroke(shape: Shape, stroke: Float, brush: Brush, alpha: Float) {
    if (stroke <= 0f) return
    val inset = Size(
        width = (size.width - stroke).coerceAtLeast(0f),
        height = (size.height - stroke).coerceAtLeast(0f),
    )
    if (inset.width <= 0f || inset.height <= 0f) return
    val path = shape.createOutline(inset, layoutDirection, this).asPath()
    translate(stroke / 2f, stroke / 2f) {
        drawPath(
            path = path,
            brush = brush,
            alpha = alpha,
            style = Stroke(width = stroke),
            blendMode = BlendMode.Plus,
        )
    }
}

private fun Outline.asPath(): Path = when (this) {
    is Outline.Generic -> path
    is Outline.Rounded -> Path().apply { addRoundRect(roundRect) }
    is Outline.Rectangle -> Path().apply { addRect(rect) }
}
