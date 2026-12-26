package com.fangyi.classpp.ui.schedule

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredHeight
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import java.util.Date
import kotlin.math.ceil
import kotlin.math.roundToInt

/** 日期带高度（滚动渐隐的参考高度，模糊进度也以此为刻度） */
internal val DateBandHeight = 41.dp

/** 行高基准时长（分钟）：行高随节次时长线性伸缩以此为锚（默认作息即 100 分钟一节） */
internal const val BaseSlotMinutes = 100

/**
 * 5 天视图下 100 分钟节的基准行高（容纳两行课程名 + 教师/地点/房间 + 起止时间）。
 * 其他时长的行高按比例伸缩（见 [slotRowHeight]）：时长越长卡片越高。
 */
internal val GridRowHeight = 150.dp

/**
 * 7 天视图基准行高**多加**的部分：列一窄，课名换行更多，卡片就得更长一点。
 * 想调"7 日视图比 5 日视图高多少"只改这一个数值：
 * 基准行高、各行行高、页高、跨节卡高度、@Preview 全部由 [gridRowHeight] 派生。
 */
internal val SevenDayRowExtraHeight = 10.dp

/**
 * 按列数取 100 分钟节的基准行高：5 天视图 [GridRowHeight]，7 天视图再加
 * [SevenDayRowExtraHeight]（其他天数按 7 天算）。
 */
internal fun gridRowHeight(daysPerWeek: Int): Dp =
    if (daysPerWeek > 5) GridRowHeight + SevenDayRowExtraHeight else GridRowHeight

/**
 * 通用行高下限（纯函数默认值）：48dp 保证极短节次仍有基本触控/可读面积。
 * 课表网格的实际下限由卡片内容实算（见 [minCardRowHeight]），会随教师开关、
 * 网格线开关与字号变化。
 */
internal val MinRowHeight = 48.dp

/**
 * 一个节次行的行高：基准行高（[gridRowHeight]）按该节时长占 [BaseSlotMinutes] 的比例伸缩，
 * 再乘个性化倍率（[CardHeightScales]，默认 1.0），短于 [minRowHeight] 时钳到下限。
 * 默认 [MinRowHeight] 供不感知卡片内容的调用方使用；课表网格传入 [minCardRowHeight]。
 * 先算时长占比再乘基准 dp：基准时长 × 1.0 倍处无浮点误差，与固定行高逐像素一致。
 */
internal fun slotRowHeight(
    durationMinutes: Int,
    daysPerWeek: Int,
    scale: Float,
    minRowHeight: Dp = MinRowHeight,
): Dp =
    (gridRowHeight(daysPerWeek) * (durationMinutes.toFloat() / BaseSlotMinutes) * scale)
        .coerceAtLeast(minRowHeight)

/**
 * 卡片内容驱动的行高下限：收起起止时间后仍要放下课程名、教师（可选）、地点各 1 行。
 * 默认字号下显示教师 61dp、关闭教师 44dp（关闭网格线时竖向单元内距收窄 1dp，
 * 对应 60/43dp），系统字体放大时同步增长；
 * 网格用它作为实际下限，卡片不会再缩到内容被裁切。
 */
internal fun minCardRowHeight(
    showTeacher: Boolean,
    fontScale: Float,
    showGridLines: Boolean = true,
    textScale: Float = 1f,
): Dp {
    val paddings = cellPaddings(showGridLines)
    return (cardContentHeightDp(
        fontScale = fontScale,
        showTeacher = showTeacher,
        showStartTime = false,
        showEndTime = false,
        textScale = textScale,
    ) + (paddings.top + paddings.bottom).value).dp
}

/**
 * 卡片高度倍率的可调/渲染区间（见 [cardHeightBounds]）。
 * 滑条与网格共用同一份区间：滑条把存储值钳入区间显示，网格按同一函数钳入后计算行高，
 * 自动钳制不写回偏好（换回宽区间课表时恢复原用户值）。
 */
internal data class CardHeightBounds(val minScale: Float, val maxScale: Float) {
    fun clamp(scale: Float): Float = scale.coerceIn(minScale, maxScale)
}

/**
 * 计算当前课表的倍率区间：
 * - 下限 = 参考节（[referenceDurationMinutes]）恰好降到 [minCardRowHeight] 的倍率，
 *   向上取到 0.01。倍率再低时参考行也开始被行高下限钳住，滑条对全部卡片进入死区，
 *   故作为下限；更短的节允许更早触底并由行高下限单行钳制，不再反向抬高全局下限。
 * - 上限 = 常规上限 [CardHeightPreferences.NominalMaxScale]；参考节极短导致下限超过
 *   常规上限时，自适应抬到「下限 + 可调带宽」，保证滑条区间不塌缩；整体钳在存储范围内。
 */
internal fun cardHeightBounds(
    referenceDurationMinutes: Int,
    daysPerWeek: Int,
    fontScale: Float,
    showTeacher: Boolean,
    showGridLines: Boolean = true,
    textScale: Float = 1f,
): CardHeightBounds {
    val duration = referenceDurationMinutes.coerceAtLeast(1)
    val minRowDp = minCardRowHeight(showTeacher, fontScale, showGridLines, textScale).value
    val baseRowDp = gridRowHeight(daysPerWeek).value * duration / BaseSlotMinutes
    // 向上取整到 0.01：保证参考行在下限处 >= 行高下限；减极小量避免整除时浮点误差多进一档
    val steppedMin = ceil(minRowDp / baseRowDp * 100f - 1e-3f) / 100f
    val minScale = steppedMin.coerceIn(
        CardHeightPreferences.StorageRange.start,
        CardHeightPreferences.StorageRange.endInclusive,
    )
    val maxScale = maxOf(
        CardHeightPreferences.NominalMaxScale,
        minScale + CardHeightPreferences.AdaptiveUpperHeadroom,
    ).coerceIn(minScale, CardHeightPreferences.StorageRange.endInclusive)
    return CardHeightBounds(minScale = minScale, maxScale = maxScale)
}

/**
 * 单元格内边距，卡片间形成网格沟槽（@Preview 与开线网格保持一致）。
 * 网格线显示时左右/下 3dp、上 2dp——顶部少 1dp 用于平衡线宽的视觉偏差；
 * 关闭网格线后沟槽不再需要给线让位，整套改用 [CellPaddingCompact]（见 [cellPaddings]）。
 */
internal val CellPadding = 3.dp
internal val CellPaddingTop = 2.dp

/** 关闭网格线时的统一单元格内距：四边 2dp，横竖卡距由约 6dp 收到 4dp，空间让给卡片 */
private val CellPaddingCompact = 2.dp

/** 单元格四边内距（左右 [side] 与上下 [top]/[bottom]）：随网格线开关整套切换 */
internal data class CellPaddings(val side: Dp, val top: Dp, val bottom: Dp)

private val CellPaddingsWithLines =
    CellPaddings(side = CellPadding, top = CellPaddingTop, bottom = CellPadding)
private val CellPaddingsNoLines = CellPaddings(
    side = CellPaddingCompact,
    top = CellPaddingCompact,
    bottom = CellPaddingCompact,
)

/** 当前网格线开关下的单元格内距：卡片布局、跨节卡高度与行高下限共用这一真源 */
internal fun cellPaddings(showGridLines: Boolean): CellPaddings =
    if (showGridLines) CellPaddingsWithLines else CellPaddingsNoLines

/** 网格线笔宽 */
private val GridLineWidth = 1.dp

/**
 * 末行之后的尾部留白：扩大课表的可滚动范围（含原 8dp 间距）。
 * 节次少时也能有足够的滚动行程展示折叠/模糊过渡，按需调整此常量即可。
 */
private val TrailingScrollSpace = 120.dp

/**
 * 「无内距」的共享实例：默认参数每次调用都新建 PaddingValues，新实例会把下游 LazyColumn
 * 及其整列卡片判成参数变化而重排，故提到文件级常量。
 */
private val NoContentPadding = PaddingValues(0.dp)

/** 日期带渐隐速率：值越大消失越快；1.0f 为原始速度（滚完自身高度才消失） */
private const val DateBandFadeSpeed = 3.0f

/**
 * 编辑态空位加号卡的浮现参数：按「列 + 行」对角线递增延迟，形成从左上方铺开的扫入感。
 * 延迟是**进度占比**（总时长 Motion.EditMillis），末尾格封顶 [AddCardRevealMaxDelay]
 * （约 80ms），避免最后几格明显迟到；退出时进度反向，后出现的格子先消失。
 */
private const val AddCardRevealStep = 0.02f
private const val AddCardRevealMaxDelay = 0.22f
private const val AddCardRevealStartScale = 0.92f
private val AddCardRevealRise = 6.dp

/**
 * 跨多周跳转的离场页捕获：跳转起手时先让当前可见页把**绘制内容**录进 [layer]，
 * 退场层随后直接重放该图层，而不是再组合/测量一整页。
 *
 * 为什么需要：旧周页面在 Pager 瞬移后立即退出组合，退场层只能另起炉灶。现组合同一页
 * 要重跑全部卡片与文本排版，正好落在跳转起手那一帧上，是动画最大的卡顿源；录制只
 * 重放已有的绘制指令，绘制一次即可，没有组合/测量成本。
 *
 * [page] 是待录制的 Pager 页索引，由 ScheduleScreen 在跳转前指定；页面在绘制期把自身
 * 内容录进 [layer] 并把 [ready] 置真。页面绘制 lambda 读 [page]，普通浏览期不产生
 * 额外重组或绘制开销。
 */
class WeekPageCapture(val layer: GraphicsLayer) {
    /** 待录制的页索引；null = 不录制 */
    var page by mutableStateOf<Int?>(null)

    /**
     * 录制请求计数：绘制 lambda 在绘制期读它。同一页被连续请求时 [page] 值不变，
     * 不产生重组；靠它失效一次绘制，保证一定重新录制
     */
    var revision by mutableIntStateOf(0)

    /** 是否已完成录制（绘制期写入、跳转协程轮询，不参与组合观察） */
    var ready = false

    fun request(page: Int) {
        ready = false
        this.page = page
        revision++
    }

    fun clear() {
        page = null
    }
}

/**
 * 课表网格：整块内容区是一个横向 Pager，**每周一页**（日期数字带 + 按节次分行的课程格）。
 * 左右滑动即切换上一周/下一周，卡片与网格线跟手横移，顶栏不动。
 *
 * 列数由 [daysPerWeek] 决定（5 = 周一~五，7 = 周一~日），行/列结构与顶栏星期行同为零水平边距
 * 等分，天然列对齐；每周页里 `content.dates` 的个数应与 [daysPerWeek] 一致（见 ScheduleScreen）。
 *
 * 关键结构：Pager 是列表里的**唯一 item**，纵向滚动留在 Pager 之外——
 * 三页因此共享同一纵向位置与折叠状态，拖动途中相邻周与当前周严格对齐；
 * 每页高度显式给出（日期带 + 各行 + 尾部留白，浏览与编辑态都保留日期带），
 * 故给 Pager 显式高度，避开 item 纵向约束无界。
 *
 * 日期带高亮列与星期行高亮列同源（均由顶栏日期推导，见 [WeekPageContent.highlightDate]）。
 * 折叠通过外部 modifier.nestedScroll 接入，本组件不感知折叠状态。
 * 列表状态由调用方持有（供模糊进度与日期带渐隐计算），顶部留白直接使用顶栏实测高度
 * [headerHeight]（折叠、编辑动作行展开时随头部实际高度同步变化）；
 * Pager 状态同样由调用方持有（供周次 ↔ 翻页双向同步）。
 *
 * 喂进来的 [WeekPageContent.courses] 已由 resolveWeekCards 解析过：各卡两两不重叠
 * （交替课程只画当周那门，起止节次可以不一致），非本周的交替课只剩卡片底部 1/4 色条。
 */
@Composable
fun CourseGrid(
    pagerState: PagerState,
    timeSlots: List<TimeSlot>,
    // 卡片高度下限的参考节时长（有课节次里的最长节；无课回退全部节次最长值）：
    // 由 ScheduleScreen 按当前课表 / 编辑草稿算好传入，换周不跳动
    referenceDurationMinutes: Int = timeSlots.longestDurationMinutes(),
    contentForPage: (Int) -> WeekPageContent,
    // 根容器（包住旧周快照与移动网格）的修饰符：Haze 采样源挂在这里。
    // 采样源必须是这个坐标固定的容器——跨多周跳转的位移发生在其子层，源节点窗口坐标
    // 不变，顶栏磨砂才能连续采到「旧周快照 + 目标周」的合成内容；挂在移动中的网格上
    // 会让源滑出屏幕，磨砂采不到快照、露出兜底色
    modifier: Modifier = Modifier,
    // 网格层（LazyColumn）的修饰符：只放跟内容移动/滚动相关的装饰（转场位移、嵌套滚动）
    gridModifier: Modifier = Modifier,
    state: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = NoContentPadding,
    editMode: Boolean = false,
    // 编辑转场进度（0 = 浏览、1 = 编辑）：顶部留白、日期带高度、页高与加号卡浮现
    // 全部由这一条进度派生。用 State 实例传递：值在本组件组合内读取，
    // ScheduleScreen 不跟着逐帧重组（与 cardHeights 同一条纪律）
    editProgress: State<Float> = remember { mutableStateOf(0f) },
    // 跨多周跳转的离场页捕获：非空时当前页会在绘制期把内容录进它的 layer，
    // 退场层优先重放该图层；页面组合本身不受影响
    weekPageCapture: WeekPageCapture? = null,
    // 跨多周跳转的退场层：捕获层优先；为空时退回 jumpExitContent 现场组合快照
    jumpExitCapturedLayer: GraphicsLayer? = null,
    // 跨多周跳转的旧周定格内容（兜底：捕获不可用时才组合）：渲染在移动网格下方的
    // 静态快照，随 jumpProgress 原位缩小淡出。旧页在 Pager 瞬移后即退出组合，快照负责退场
    jumpExitContent: WeekPageContent? = null,
    // 跨多周跳转进度（0 = 旧周完整、目标周屏外；1 = 目标周落定）。
    // 值只在快照图层的 graphicsLayer 内读取，动画期间本组件不重组
    jumpProgress: State<Float> = remember { mutableStateOf(1f) },
    // 加号卡的两段式挂载：退场期间保持 true、随进度淡出，播完才卸载；
    // 只按 editMode 组合会让卡片在退场第一帧凭空消失
    addCardsMounted: Boolean = editMode,
    // 顶栏实测高度（含折叠后的顶栏行与编辑动作行）：内容顶部留白直接跟随，
    // 网格随顶栏实际高度同步收拢 / 回落
    headerHeight: Dp = contentPadding.calculateTopPadding(),
    showDates: Boolean = true,
    daysPerWeek: Int = 5,
    // 课程卡片高度倍率状态（个性化页滑条，State 实例传递：值只在下方 rowHeights 处读取，
    // 拖动时上游全部 skip、本组件每帧重组重排——行高变化的本质需求）。
    // 只换行高本体：单元格内边距、网格线、日期带等间距常量一律不动
    cardHeights: State<CardHeightScales> = mutableStateOf(CardHeightScales()),
    // 课程卡片「显示教师」开关（个性化页开关，State 实例传递纪律同上）：
    // 值在下方读取一次为布尔，经 WeekPage/GridRow 传给各课程卡片
    showTeacher: State<Boolean> = mutableStateOf(true),
    // 课程卡片「显示课程备注」开关（个性化页开关，State 实例传递纪律同上）：
    // 值在下方读取一次，经 WeekPage/GridRow 传给各课程卡片；备注只吃剩余行预算，不影响行高
    showCourseNote: State<Boolean> = mutableStateOf(true),
    // 网格线显示开关（个性化页开关，State 实例传递纪律同上）：值在下方读取一次，
    // 经 WeekPage/GridRow 控制各网格线绘制
    showGridLines: State<Boolean> = mutableStateOf(true),
    // 课表样式（个性化页选择行，State 实例传递纪律同上）：值在下方读取一次，
    // 经 WeekPage/GridRow 传给各课程卡片
    cardStyle: State<ScheduleCardStyle> = mutableStateOf(ScheduleCardStyle.SimplePremium),
    // 课程卡片圆角（个性化页滑条，State 实例传递纪律同上）：值在下方读取一次为 Dp，
    // 经 WeekPage/GridRow 传给各课程卡片与添加卡
    cardCornerRadius: State<Float> = mutableStateOf(CourseCardCornerPreferences.DefaultRadius),
    // 课程卡片文字大小倍率（个性化页滑条，State 实例传递纪律同上）：值在下方读取一次，
    // 经 WeekPage/GridRow 传给各课程卡片；同时参与行高下限与高度区间推导
    cardTextScale: State<Float> = mutableStateOf(CourseCardTextScalePreferences.DefaultScale),
    // 课表页背景图是否在场：在场时网格底与退场层让出底色、日期带不再垫页面底、
    // 网格线改取 onPrimaryContainer，露出根层的背景图（见 background 槽）；
    // 课程卡另按 cardFrost 走位图裁剪磨砂
    backgroundImageVisible: Boolean = false,
    // 日期带顶部横线（顶栏底缘）仅随网格线开关显示：有背景图且顶栏展开为渐变模糊时
    // 为 true（渐变磨砂底缘渐隐到 0，关掉网格线时横线压在照片上会显得突兀），
    // 其余情况为 false（恒画）
    dateBandTopLineOnlyWhenGridLines: Boolean = false,
    // 根层背景图（自定义图片 / 跟随日程页台历图）：画在网格与旧周快照之下、随本组件
    // 根容器一起被顶栏 Haze 采样，折叠后顶栏模糊能采到图片
    background: (@Composable () -> Unit)? = null,
    // 课程卡磨砂绘制源（宿主按背景图烘焙的预模糊位图 + 背景层窗口位置）：
    // 非 null 时课程卡改磨砂（卡下裁剪位图 + 半透明卡底）；null = 无背景图，卡保持不透明
    cardFrost: ScheduleCardFrost? = null,
    onAddClick: ((day: Int, slot: TimeSlot) -> Unit)? = null,
    // adjustmentId 非空 = 被点的是调课卡（编辑态据此打开调课面板而不是课程面板）
    onEditClick: ((courseId: String, adjustmentId: String?) -> Unit)? = null,
    onCourseLongClick: ((courseId: String, adjustmentId: String?, anchor: Rect) -> Unit)? = null,
    onSlotLongClick: ((day: Int, slot: TimeSlot, anchor: Rect) -> Unit)? = null,
) {
    // 列数至少 1（0/负值理论上被校验挡住，这里兜一下避免算出空页宽或除零）
    val days = daysPerWeek.coerceAtLeast(1)
    // 行高随列数与**各节自己的时长**变：基准行高（100 分钟节）按每节实际分钟数伸缩、
    // 再乘个性化倍率（见 slotRowHeight）。页高、每行、跨节卡三处都取自同一份 rowHeights，
    // 否则卡片会溢出格子。倍率取自个性化页滑条（读 .value → 本组件随拖动每帧重组重排），
    // 默认 1.0 且默认作息全为 100 分钟节，行高与基准恒等，默认渲染无差异。
    // 行高下限按卡片内容实算（见 minCardRowHeight）：卡片收起起止时间后仍能放下
    // 课程名/教师/地点各 1 行（关闭教师时少一行），随教师开关与字号变
    val scales = cardHeights.value
    // 教师行显隐：同 scales 一样在本组件读取一次，向下传纯布尔
    val showTeacherOnCard = showTeacher.value
    // 课程备注显隐：同 showTeacher 读取一次，向下传纯布尔
    val showCourseNoteOnCard = showCourseNote.value
    // 网格线显隐：同 showTeacher 在本组件读取一次，向下传纯布尔
    val showGridLinesOnGrid = showGridLines.value
    // 日期带顶部横线（顶栏底缘）：默认恒画，仅渐变模糊顶栏场景随网格线开关显示
    val dateBandTopLineVisible = !dateBandTopLineOnlyWhenGridLines || showGridLinesOnGrid
    // 课表样式：同 showTeacher 在本组件读取一次，向下传纯枚举
    val cardStyleOnCard = cardStyle.value
    // 卡片圆角：同 showTeacher 在本组件读取一次，向下传纯 Dp（圆角只影响卡片自身绘制，
    // 不参与行高/页高推导）
    val cornerRadius = cardCornerRadius.value.dp
    // 卡片文字大小倍率：同 showTeacher 读取一次，向下传纯 Float（参与行高/页高推导）
    val textScale = cardTextScale.value
    // 页面底：简约高级 background、明快清新 surface（与展开态顶栏带互换）
    val pageBackground = cardStyleOnCard.pageBackground()
    // 内容下限随教师开关、系统字号、文字大小倍率与网格线开关变；页高/跨节卡高度自动跟随
    val fontScale = LocalDensity.current.fontScale
    val minRowHeight = remember(showTeacherOnCard, showGridLinesOnGrid, fontScale, textScale) {
        minCardRowHeight(showTeacherOnCard, fontScale, showGridLinesOnGrid, textScale)
    }
    // 倍率区间：下限由参考节（有课节次最长节）推导，短节在行高下限处单独钳制；
    // 常规上限 2.0，极短课表自适应上抬保证区间不塌缩。滑条与本网格共用同一 bounds
    val bounds = remember(
        referenceDurationMinutes,
        days,
        fontScale,
        showTeacherOnCard,
        showGridLinesOnGrid,
        textScale,
    ) {
        cardHeightBounds(
            referenceDurationMinutes = referenceDurationMinutes,
            daysPerWeek = days,
            fontScale = fontScale,
            showTeacher = showTeacherOnCard,
            showGridLines = showGridLinesOnGrid,
            textScale = textScale,
        )
    }
    val scale = bounds.clamp(if (days > 5) scales.seven else scales.five)
    val rowHeights = remember(timeSlots, days, scale, minRowHeight) {
        timeSlots.map { slot ->
            slotRowHeight(slot.durationMinutes(), days, scale, minRowHeight)
        }
    }
    // 编辑进度：读 State → 转场期间本组件逐帧重组重排（与拖动卡片高度同一量级），
    // 页面高度、日期带高、顶部留白都随之连续变化；Steady 状态下恒为 0/1
    val editFraction = editProgress.value.coerceIn(0f, 1f)
    // 顶部留白 = 顶栏实测高度：折叠、编辑动作行展开时随头部实际高度同步变化
    val topPadding = headerHeight
    // 日期带在浏览态与编辑态都保留，不随编辑进度收拢
    val dateBandHeight = if (showDates) DateBandHeight else 0.dp
    val pageHeight = dateBandHeight + rowHeights.fold(0.dp) { acc, h -> acc + h } + TrailingScrollSpace
    // 接缝竖线是否要画：派生成布尔 state —— 拖动中恒为真，只在起手/落位翻转一次。
    // 切不可让 draw 直接读 currentPageOffsetFraction（拖动中逐帧都变）：那会让页面图层
    // 被逐帧判为失效、整页绘制指令（日期带 + 各行卡片）跟着重录一遍，图层也就白加了。
    // 派生 state 只在结果翻转时通知读者，与"是否滚过阈值"是同一用法。
    val seamVisible: State<Boolean> = remember(pagerState) {
        derivedStateOf { pagerState.isSeamVisible }
    }
    // 顶部留白在这里合并：调用方只给底部导航预留等静态留白，
    // 顶部随编辑进度逐帧变化（读 State 的范围止于本组件）
    val layoutDirection = LocalLayoutDirection.current
    val contentStartPadding = contentPadding.calculateStartPadding(layoutDirection)
    val contentEndPadding = contentPadding.calculateEndPadding(layoutDirection)
    val contentBottomPadding = contentPadding.calculateBottomPadding()
    // 内距实例记忆化：稳态（editFraction 恒 0/1）下四边都不变 → 同一实例，LazyColumn 不会
    // 把每帧重组读作留白变化而重排整页；编辑转场期间 topPadding 逐帧变，仍按帧换实例
    val resolvedPadding = remember(
        topPadding,
        contentStartPadding,
        contentEndPadding,
        contentBottomPadding,
    ) {
        PaddingValues(
            start = contentStartPadding,
            top = topPadding,
            end = contentEndPadding,
            bottom = contentBottomPadding,
        )
    }
    // 网格整体 + 跨多周跳转的旧周定格层：快照先画（下），移动中的 Pager 网格后画（上），
    // 与底部导航切页「新页盖住旧页」的层级一致；背景图垫在最下，与网格同处 Haze 采样源
    Box(modifier = modifier.fillMaxSize()) {
        background?.invoke()
        if (jumpExitCapturedLayer != null || jumpExitContent != null) {
            WeekExitLayer(
                capturedLayer = jumpExitCapturedLayer,
                content = jumpExitContent,
                progress = jumpProgress,
                topPadding = topPadding,
                pageHeight = pageHeight,
                listState = state,
                startPadding = contentStartPadding,
                endPadding = contentEndPadding,
                timeSlots = timeSlots,
                days = days,
                rowHeights = rowHeights,
                showTeacher = showTeacherOnCard,
                showCourseNote = showCourseNoteOnCard,
                showGridLines = showGridLinesOnGrid,
                cardStyle = cardStyleOnCard,
                cardCornerRadius = cornerRadius,
                cardTextScale = textScale,
                backgroundImageVisible = backgroundImageVisible,
                cardFrost = cardFrost,
                showDates = showDates,
                dateBandHeight = dateBandHeight,
                dateBandTopLineVisible = dateBandTopLineVisible,
                editProgress = editProgress,
                addCardsMounted = addCardsMounted,
                editMode = editMode,
            )
        }
        LazyColumn(
            state = state,
            contentPadding = resolvedPadding,
            // 有背景图时网格底透明，露出根层图片；否则铺不透明页面底
            modifier = gridModifier.fillMaxSize().then(
                if (backgroundImageVisible) {
                    Modifier
                } else {
                    Modifier.background(pageBackground)
                },
            ),
        ) {
            item(key = "weekPager") {
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(pageHeight),
                    // 编辑态与浏览态同样可左右滑动换周，邻页照常预组合
                    beyondViewportPageCount = 1,
                    userScrollEnabled = true,
                    // 一次手势最多翻一周（对应「上一周/下一周」），甩动不跨周跳
                    flingBehavior = PagerDefaults.flingBehavior(
                        state = pagerState,
                        pagerSnapDistance = PagerSnapDistance.atMost(1),
                    ),
                ) { page ->
                    // 离场页录制：只有被指定的当前页在绘制时把内容录进捕获层，
                    // 其余页与普通浏览期都是空 modifier，不增加绘制开销
                    val capture = weekPageCapture
                    WeekPage(
                        // 这里刻意不 remember：编辑态的 provider 会读草稿 state，
                        // 记忆会让"刚加的课"刷不出来（key 没变 → 计算不重跑）。
                        // 入参是**页索引**：页 0 = 最左页（学期前为第 0 周/当今周，学期后为
                        // 第 1 周），页 → 周的换算由调用方在 contentForPage 内完成
                        content = contentForPage(page),
                        timeSlots = timeSlots,
                        days = days,
                        rowHeights = rowHeights,
                        showTeacher = showTeacherOnCard,
                        showCourseNote = showCourseNoteOnCard,
                        showGridLines = showGridLinesOnGrid,
                        cardStyle = cardStyleOnCard,
                        cardCornerRadius = cornerRadius,
                        cardTextScale = textScale,
                        backgroundImageVisible = backgroundImageVisible,
                        cardFrost = cardFrost,
                        seamVisible = seamVisible,
                        listState = state,
                        showDates = showDates,
                        dateBandHeight = dateBandHeight,
                        dateBandTopLineVisible = dateBandTopLineVisible,
                        editProgress = editProgress,
                        addCardsMounted = addCardsMounted,
                        editMode = editMode,
                        onAddClick = onAddClick,
                        onEditClick = onEditClick,
                        onCourseLongClick = onCourseLongClick,
                        onSlotLongClick = onSlotLongClick,
                        modifier = if (capture?.page == page) {
                            Modifier.drawWithContent {
                                // 读 revision：同一页连续请求时页面不重组，也能靠本状态
                                // 失效一次绘制，保证录制一定发生
                                val revision = capture.revision
                                if (revision >= 0 && !capture.ready) {
                                    // 录进离场层供跳转退场重放：只执行绘制指令，
                                    // 不触发重组/测量；ready 置真后本帧其余重绘直接跳过
                                    capture.layer.record { this@drawWithContent.drawContent() }
                                    capture.ready = true
                                }
                                drawContent()
                            }
                        } else {
                            Modifier
                        },
                    )
                }
            }
        }
    }
}

/**
 * 翻页/拖动途中（当前页偏移非零）→ 页右缘正是相邻周的分界，需要补一条竖线。
 * 静止时页右缘与屏幕右缘重合，补线只会贴着屏幕边缘，故不画。
 */
private val PagerState.isSeamVisible: Boolean
    get() = currentPageOffsetFraction != 0f

/**
 * 跨多周跳转的旧周定格层：与 Pager 页逐像素同形（同一内容、行高、日期带与纵向滚动偏移），
 * 但纯展示、不参与交互。它垫在移动中的网格下方，随 [progress] 原位缩小淡出——与底部导航
 * 切页的旧页退场共用 [Motion.TabMillis] / [Motion.Overlay] / [Motion.TabShrinkScale]：
 * 同一进度派生透明度与缩放，两条属性同帧同曲线。
 *
 * 内容优先用 [capturedLayer]（跳转前从离场页录下的绘制指令，零重组/零测量）；只有捕获
 * 不可用时才退回 [content] 现场组合一整页。两条路径画面一致，前者把起手帧的最大
 * CPU 开销（整页组合 + 文本测量）省掉。
 *
 * 图层自带整屏底色：目标周从屏外滑入前旧周仍铺满视口，不会漏出页面背景色；
 * 目标周滑入后从上方逐段盖住它，等价于 tab 切页「新页盖旧页」的层级。
 */
@Composable
private fun WeekExitLayer(
    // 捕获层：跳转前录下的离场页绘制内容，优先使用（零重组/零测量）
    capturedLayer: GraphicsLayer?,
    // 兜底内容：捕获不可用时现场组合快照，保证视觉一致
    content: WeekPageContent?,
    progress: State<Float>,
    topPadding: Dp,
    pageHeight: Dp,
    listState: LazyListState,
    startPadding: Dp,
    endPadding: Dp,
    timeSlots: List<TimeSlot>,
    days: Int,
    rowHeights: List<Dp>,
    showTeacher: Boolean,
    showCourseNote: Boolean,
    showGridLines: Boolean,
    cardStyle: ScheduleCardStyle,
    cardCornerRadius: Dp,
    cardTextScale: Float,
    backgroundImageVisible: Boolean,
    // 课程卡磨砂绘制源：无背景图时为 null（卡保持不透明）
    cardFrost: ScheduleCardFrost?,
    showDates: Boolean,
    dateBandHeight: Dp,
    dateBandTopLineVisible: Boolean,
    editProgress: State<Float>,
    addCardsMounted: Boolean,
    editMode: Boolean,
) {
    // 快照是静止页：翻页接缝线恒不画（起跳时 Pager 已落定，静止态本就无接缝）
    val seamVisible = remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            // 纯展示快照：清空语义，转场期间无障碍不把旧周内容与目标周重复暴露
            // （同 TabPager 对非选中页的处理）
            .clearAndSetSemantics { }
            // 与导航栏切页的旧页同款：居中缩小 + 淡出；值只在图层内读，不触发重组
            .graphicsLayer {
                val fraction = progress.value.coerceIn(0f, 1f)
                alpha = 1f - fraction
                val shrink = 1f - (1f - Motion.TabShrinkScale) * fraction
                scaleX = shrink
                scaleY = shrink
            }
            .clipToBounds()
            // 背景图在场时让出底色（露出根层图片），否则铺页面底盖住移动中的网格
            .background(
                if (backgroundImageVisible) {
                    Color.Transparent
                } else {
                    cardStyle.pageBackground()
                },
            ),
    ) {
        Box(
            modifier = Modifier
                // offset 必须在最外层：位移的是整页（日期带 + 各行），不是页内内容
                .offset {
                    IntOffset(
                        x = 0,
                        // 与 LazyColumn 的 Pager item 同一位置：顶部留白 − 列表已滚动像素。
                        // Pager 是列表唯一 item，firstVisibleItemIndex 恒为 0，无需累加前序项高度
                        y = topPadding.roundToPx() - listState.firstVisibleItemScrollOffset,
                    )
                }
                .fillMaxWidth()
                .padding(start = startPadding, end = endPadding)
                .height(pageHeight),
        ) {
            when {
                capturedLayer != null -> {
                    // 捕获层：直接重放跳转前录下的页面绘制指令，与离场页逐像素等价；
                    // 跳过了整页重新组合/测量，起手帧只剩一次图层重放
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .drawBehind { drawLayer(capturedLayer) },
                    )
                }

                content != null -> WeekPage(
                    content = content,
                    timeSlots = timeSlots,
                    days = days,
                    rowHeights = rowHeights,
                    showTeacher = showTeacher,
                    showCourseNote = showCourseNote,
                    showGridLines = showGridLines,
                    cardStyle = cardStyle,
                    cardCornerRadius = cardCornerRadius,
                    cardTextScale = cardTextScale,
                    backgroundImageVisible = backgroundImageVisible,
                    cardFrost = cardFrost,
                    seamVisible = seamVisible,
                    listState = listState,
                    showDates = showDates,
                    dateBandHeight = dateBandHeight,
                    dateBandTopLineVisible = dateBandTopLineVisible,
                    editProgress = editProgress,
                    addCardsMounted = addCardsMounted,
                    editMode = editMode,
                    // 纯展示：回调全为 null，转场途中误触不会打开旧周的课程/添加面板
                    onAddClick = null,
                    onEditClick = null,
                    onCourseLongClick = null,
                    onSlotLongClick = null,
                )
            }
        }
    }
}

/**
 * 一周的整页：日期带 + 各节次行 + 尾部留白。
 *
 * 页右缘的接缝竖线分两段补：课程行区由本页补（行内无底色，画在身后即可），
 * 日期带区由 [DateBand] 自己补（带的底色会盖住身后画的线），两段同 x 同笔宽、接成一条。
 * 开关取自派生后的布尔 state（见 [CourseGrid]），只在起手/落位翻转，不随逐帧偏移抖动。
 *
 * 本页自带**独立图层**（空 `graphicsLayer` 即可）：周 Pager 靠放置（placement）移动页面，
 * 页面若没有自己的图层，其绘制指令会被录进 Pager 那一层——每帧位移都要把整页
 * （日期带 + 各行卡片）的指令重录一遍，翻周时就掉帧；有图层后每帧只更新"这一层画在哪"，
 * 页面内容的指令表保持缓存（与 tab 页转场层同一手法，见 MainActivity.tabLayer）。
 *
 * **跨节卡叠加层**：[Box] 内第二层镜像复刻行/列结构（同 weight 分列、同行高、同一份
 * 单元格内距，见 [cellPaddings]），后绘制故不透明卡片压过行分界网格线；
 * 空节点无 pointerInput，点击穿透回底层网格。
 * 编辑态跨节卡整卡可点（含续格覆盖区域）→ 编辑该课；长按 → 交替课程菜单。
 * 底层 [GridRow] 对起始格与续格留空（见其注释），两层分工不重叠。
 *
 * 编辑态空位的添加卡片：点击 → 新建课程；长按 → 粘贴课程菜单（[onSlotLongClick]，
 * 仅剪贴板有课时调用方才弹菜单，见 ScheduleScreen）。
 */
@Composable
private fun WeekPage(
    content: WeekPageContent,
    timeSlots: List<TimeSlot>,
    days: Int,
    // 各节次行的行高（随各节时长伸缩，与 CourseGrid 的 rowHeights 同一份）：
    // 主行循环与跨节卡叠加层按下标取同一行的值，两层才能逐行对齐
    rowHeights: List<Dp>,
    showTeacher: Boolean,
    showCourseNote: Boolean,
    showGridLines: Boolean,
    cardStyle: ScheduleCardStyle,
    // 课程卡与添加卡的圆角（个性化页滑条，[CourseGrid] 读取后下传）
    cardCornerRadius: Dp,
    // 课程卡片文字大小倍率（个性化页滑条，[CourseGrid] 读取后下传）
    cardTextScale: Float,
    // 背景图在场：日期带不再垫页面底（图片整幅透出），网格线改取 onPrimaryContainer
    backgroundImageVisible: Boolean,
    // 课程卡磨砂绘制源（预模糊位图）；null = 无背景图，卡保持不透明
    cardFrost: ScheduleCardFrost?,
    seamVisible: State<Boolean>,
    listState: LazyListState,
    showDates: Boolean,
    // 日期带高度（浏览态与编辑态一致；叠加层 Spacer 同步）
    dateBandHeight: Dp,
    dateBandTopLineVisible: Boolean,
    editProgress: State<Float>,
    addCardsMounted: Boolean,
    editMode: Boolean,
    onAddClick: ((day: Int, slot: TimeSlot) -> Unit)?,
    onEditClick: ((courseId: String, adjustmentId: String?) -> Unit)?,
    onCourseLongClick: ((courseId: String, adjustmentId: String?, anchor: Rect) -> Unit)?,
    onSlotLongClick: ((day: Int, slot: TimeSlot, anchor: Rect) -> Unit)?,
    // 最外层修饰符：跨多周跳转录制离场屏时在这里挂 drawWithContent，
    // 包住整页绘制（含页自己的隔离图层），默认空
    modifier: Modifier = Modifier,
) {
    val density = LocalDensity.current
    val bandPx = with(density) { dateBandHeight.toPx() }
    val trailingPx = with(density) { TrailingScrollSpace.toPx() }
    val outline = cardStyle.gridLineColor(overImage = backgroundImageVisible)
    // 单元格内距随网格线开关整套切换：主行与跨节卡叠加层用同一份，两层才能逐格对齐
    val cell = cellPaddings(showGridLines)
    // 进入编辑过渡（编辑进度未走满）：浏览态灰显的非本周课程卡渐隐退场；
    // 派生布尔只在翻转时重组，进度本身在图层块内读取，逐帧不重组
    val enteringEdit by remember(editMode) {
        derivedStateOf { editMode && editProgress.value < 1f }
    }
    Box(
        modifier = modifier
            .graphicsLayer { }
            .drawBehind {
                if (seamVisible.value && showGridLines) {
                    val stroke = GridLineWidth.toPx()
                    // 页右缘正是最后一列的边界（列按宽度等分）→ 与末尾接缝线同一条
                    val x = size.width - stroke / 2f
                    drawLine(
                        outline,
                        Offset(x, bandPx),
                        Offset(x, size.height - trailingPx),
                        strokeWidth = stroke,
                    )
                }
            },
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // 日期带在浏览态与编辑态都保留
            if (showDates && dateBandHeight > 0.dp) {
                DateBand(
                    weekDates = content.dates,
                    days = days,
                    cardStyle = cardStyle,
                    showGridLines = showGridLines,
                    backgroundImageVisible = backgroundImageVisible,
                    height = dateBandHeight,
                    topLineVisible = dateBandTopLineVisible,
                    highlightDate = content.highlightDate,
                    highlightIsToday = content.highlightIsToday,
                    termStartDate = content.termStartDate,
                    termEndDate = content.termEndDate,
                    listState = listState,
                    seamVisible = seamVisible,
                )
            }
            timeSlots.forEachIndexed { index, slot ->
                GridRow(
                    slot = slot,
                    courses = content.courses,
                    hiddenSlots = content.hiddenSlots,
                    hiddenCards = content.hiddenCards,
                    days = days,
                    rowHeight = rowHeights[index],
                    showTeacher = showTeacher,
                    showCourseNote = showCourseNote,
                    showGridLines = showGridLines,
                    cardCornerRadius = cardCornerRadius,
                    cardTextScale = cardTextScale,
                    backgroundImageVisible = backgroundImageVisible,
                    cardFrost = cardFrost,
                    cardStyle = cardStyle,
                    editProgress = editProgress,
                    addCardsMounted = addCardsMounted,
                    editMode = editMode,
                    onAddClick = onAddClick,
                    onEditClick = onEditClick,
                    onCourseLongClick = onCourseLongClick,
                    onSlotLongClick = onSlotLongClick,
                )
            }
            Spacer(modifier = Modifier.height(TrailingScrollSpace))
        }

        // ——— 跨节卡叠加层：y 偏移由镜像 Spacer(日期带) + 各行行高自然对齐 ———
        Column(modifier = Modifier.matchParentSize()) {
            if (showDates) Spacer(modifier = Modifier.height(dateBandHeight))
            timeSlots.forEachIndexed { index, slot ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(rowHeights[index]),
                ) {
                    for (day in 1..days) {
                        val course = content.courses.findAt(day, slot.id)
                        val cardBounds = remember(day) { BoundsHolder() }
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .padding(
                                    start = cell.side,
                                    end = cell.side,
                                    top = cell.top,
                                    bottom = cell.bottom,
                                ),
                        ) {
                            if (course != null && course.span > 1) {
                                val lastIdx = (slot.id - 1 + course.span - 1)
                                    .coerceAtMost(timeSlots.lastIndex)
                                // 跨节卡高度 = 所跨各行高之和 − 上下内缩（各行行高可不同，逐行求和）
                                val spanHeight = rowHeights
                                    .subList(slot.id - 1, lastIdx + 1)
                                    .fold(0.dp) { acc, h -> acc + h }
                                CourseCard(
                                    course = course,
                                    slot = slot,
                                    showTeacher = showTeacher,
                                    showCourseNote = showCourseNote,
                                    style = cardStyle,
                                    endTime = timeSlots[lastIdx].endTime,
                                    cornerRadius = cardCornerRadius,
                                    textScale = cardTextScale,
                                    // 背景图在场：跨节卡与单节卡同样磨砂
                                    frost = cardFrost,
                                    // 必须 required：单元格内容区最高只有一行（行高 − 内边距），
                                    // 普通 height() 会被父约束钳回单行高度，跨不出去。
                                    // requiredHeight 对被钳掉的超高内容默认居中放置（卡顶偏上 (H−行高)/2），
                                    // 先放开高度约束（无钳制即无居中），再按 Top 钉在格顶、向下溢出，
                                    // 卡顶/卡底与普通卡四边内缩一致，任意 span 成立
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .wrapContentHeight(align = Alignment.Top, unbounded = true)
                                        .requiredHeight(spanHeight - cell.top - cell.bottom)
                                        // 退出编辑：非本周跨节灰卡从占位卡位置渐显
                                        // （占位卡淡出见 GridRow 同名分支，两者交叉淡化）
                                        .then(
                                            if (!editMode && addCardsMounted && !course.active) {
                                                Modifier.crossfadeWithAddCard(day, slot.id, editProgress)
                                            } else {
                                                Modifier
                                            },
                                        )
                                        // 长按菜单的锚点取卡片自身窗口坐标（溢出部分按整卡算）
                                        .onGloballyPositioned { cardBounds.coordinates = it },
                                    // 整张跨节卡可点（含续格覆盖区域）→ 编辑态开编辑面板、
                                    // 浏览态开课程详情浮层，含义由调用方的回调路由
                                    onClick = if (onEditClick != null) {
                                        { onEditClick(course.id, course.adjustmentId) }
                                    } else {
                                        null
                                    },
                                    // 编辑态长按 → 复制课程 / 以这门课为基准新建交替课程
                                    onLongClick = if (editMode && onCourseLongClick != null) {
                                        {
                                            onCourseLongClick(
                                                course.id,
                                                course.adjustmentId,
                                                cardBounds.windowBounds(),
                                            )
                                        }
                                    } else {
                                        null
                                    },
                                )
                            } else if (enteringEdit) {
                                // 进入编辑过渡：浏览态灰显的非本周跨节卡渐隐退场
                                // （编辑态它被隐藏，起始格 / 续格的占位卡在 GridRow 浮现）
                                val hiddenCard = content.hiddenCards.findAt(day, slot.id)
                                if (hiddenCard != null && hiddenCard.span > 1) {
                                    val lastIdx = (slot.id - 1 + hiddenCard.span - 1)
                                        .coerceAtMost(timeSlots.lastIndex)
                                    val spanHeight = rowHeights
                                        .subList(slot.id - 1, lastIdx + 1)
                                        .fold(0.dp) { acc, h -> acc + h }
                                    CourseCard(
                                        course = hiddenCard,
                                        slot = slot,
                                        showTeacher = showTeacher,
                                        showCourseNote = showCourseNote,
                                        style = cardStyle,
                                        endTime = timeSlots[lastIdx].endTime,
                                        cornerRadius = cardCornerRadius,
                                        textScale = cardTextScale,
                                        frost = cardFrost,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .wrapContentHeight(align = Alignment.Top, unbounded = true)
                                            .requiredHeight(spanHeight - cell.top - cell.bottom)
                                            .crossfadeWithAddCard(day, slot.id, editProgress),
                                        // 退场过渡中的残影不可点
                                        onClick = null,
                                        onLongClick = null,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 日期数字带：各上课日一行日号，与顶栏日期同日 primary 高亮；随自身滚出量渐隐。
 * 列数与 [days]（5/7）一致，竖分隔线由 [columnDividerXs] 与课程行同源计算。
 * [highlightIsToday] = 高亮列是今天（查看今周）：该日号垫主题 primaryContainer 胶囊底；
 * 浏览其它周高亮该周周一，只变色不加底。
 *
 * 学期起止日标记（[termStartDate]/[termEndDate] 落在带内时）：绿（`freshColors.correct`）/红（`colorScheme.error`）字，
 * 标出学期的头尾；起止日恰为「今天」时不标记——今天样式（蓝字 + 胶囊底）优先。
 *
 * 翻页途中页右缘的接缝竖线由本带自己补（页级 drawBehind 补的那段会被带的底色盖住），
 * 画在自身 drawBehind 内 ⇒ 与带内其它竖线一同渐隐，不会在滚过顶栏后留一截浮线；
 * 开关同样取自派生后的布尔 state，避免拖动中逐帧重录本层指令。
 * 顶部横线（顶栏底缘）例外：默认不随「显示网格线」开关，恒画，随本带渐隐一起淡出；
 * 有背景图且顶栏展开为渐变模糊时改为随网格线开关显示。
 *
 * [height] 为日期带高度（浏览与编辑态均为 [DateBandHeight]）；滚出顶栏时由
 * 滚动偏移驱动淡出与裁剪。
 */
@Composable
private fun DateBand(
    weekDates: List<Date>,
    days: Int,
    cardStyle: ScheduleCardStyle,
    showGridLines: Boolean,
    backgroundImageVisible: Boolean,
    height: Dp,
    // 顶部横线（顶栏底缘）是否绘制：有背景图且顶栏展开为渐变模糊时仅随网格线开关显示
    topLineVisible: Boolean,
    highlightDate: Date,
    highlightIsToday: Boolean,
    termStartDate: Date?,
    termEndDate: Date?,
    listState: LazyListState,
    seamVisible: State<Boolean>,
) {
    val density = LocalDensity.current
    val bandHeightPx = with(density) { DateBandHeight.toPx() }
    val outline = cardStyle.gridLineColor(overImage = backgroundImageVisible)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
            // 在 draw 阶段读滚动偏移，滚动时不触发整列重组：
            // offset = 0 全显，≥ bandHeight 全隐
            .graphicsLayer {
                // LazyList 在带完全滚入顶部 contentPadding（藏进顶栏背后）后会把
                // firstVisibleItem 切到下一项、offset 归零重计；不加 index 守卫会让
                // alpha 在顶栏后跳回 1，被 Haze 模糊重新捕捉到。
                // 与 ScheduleScreen.blurProgress 的守卫保持一致：
                // index==0 时随 offset 爬升（乘速率倍数更快渐隐），否则带已滚过 → 恒全隐。
                val fadeProgress = if (listState.firstVisibleItemIndex == 0) {
                    (listState.firstVisibleItemScrollOffset * DateBandFadeSpeed / bandHeightPx)
                        .coerceIn(0f, 1f)
                } else {
                    1f
                }
                // clip 裁掉高度不足时的文字残行
                alpha = 1f - fadeProgress
                clip = true
            }

            // 背景图在场时日期带完全透明（图片整幅透出，不垫任何页面底）；
            // 否则铺与页面同色的底
            .background(
                if (backgroundImageVisible) {
                    Color.Transparent
                } else {
                    cardStyle.pageBackground()
                },
            )
            // 网格线画在 graphicsLayer 之后（更内层），随日期带渐隐一起淡出；
            // 画在 background 之后，线条压在带底色之上
            .drawBehind {
                val stroke = GridLineWidth.toPx()
                // 顶部横线（顶栏底缘）：不随「显示网格线」开关，恒画，随日期带渐隐一起淡出；
                // 仅渐变模糊顶栏场景（有背景图）随网格线开关显示；底部不画（与首行之间无线）
                if (topLineVisible) {
                    drawLine(
                        outline,
                        Offset(0f, stroke / 2),
                        Offset(size.width, stroke / 2),
                        strokeWidth = stroke,
                    )
                }
                if (!showGridLines) return@drawBehind
                // 各列内部边界（共 days-1 条）；末列右界即页右缘，与接缝线同一条故不重复画
                columnDividerXs(size.width, days).forEach { x ->
                    drawLine(outline, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                }
                // 右缘接缝竖线：仅在翻页途中出现，与下方课程行的补线接成一条（同一 x、同一笔宽）
                if (seamVisible.value) {
                    val x = size.width - stroke / 2f
                    drawLine(outline, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                }
            },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        weekDates.forEach { date ->
            val highlighted = date.isSameDay(highlightDate)
            // 今天样式 = 高亮列是今天（垫胶囊底的那种）：学期起止日恰为今天时绿/红让位
            val isTodayStyle = highlighted && highlightIsToday
            val isTermStart = !isTodayStyle && termStartDate != null && date.isSameDay(termStartDate)
            val isTermEnd = !isTodayStyle && termEndDate != null && date.isSameDay(termEndDate)
            // 当今日期（仅查看今周时高亮列是今天）：日号垫主题 primaryContainer 胶囊底——
            // 背景写在 padding 之前（包住文字与内边距），文字保持原字号原色，只多一层底；
            // 浏览其它周（高亮该周周一）只变色不加底。文字由等宽 Box 居中，非今天格视觉不变
            Box(
                modifier = Modifier
                    .weight(1f)
                    .offset(y = 1.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = date.dayOfMonth().toString(),
                    modifier = if (isTodayStyle) {
                        Modifier
                            .background(MaterialTheme.colorScheme.primaryContainer, PillShape)
                            .padding(horizontal = 14.dp, vertical = 3.dp)
                    } else {
                        Modifier
                    },
                    style = FreshTextTokens.courseGridDate.copy(
                        fontWeight = if (highlighted || isTermStart || isTermEnd) {
                            FontWeight.SemiBold
                        } else {
                            FontWeight.Medium
                        },
                    ),
                    // 学期起止日标记优先于普通高亮（今天样式已在上游让位）：
                    // 开始日绿、结束日红；一日起止的极端学期按开始日（绿）计
                    color = when {
                        isTermStart -> MaterialTheme.freshColors.correct
                        isTermEnd -> MaterialTheme.colorScheme.error
                        highlighted -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurface
                    },
                )
            }
        }
    }
}

/**
 * 一个节次行：按 [days] 等分（5 或 7）的等宽单元格，行高 [rowHeight]
 * （随该节时长伸缩，见 [slotRowHeight]）。
 * 普通态有课渲染课程卡片、无课露网格背景；编辑态空位渲染添加卡片（点击新建、长按出粘贴菜单），
 * 已有课程卡（含本周不上的置灰卡）点击进编辑、长按出课程菜单。
 * 跨节课的起始格与续格都留空——卡片由 [WeekPage] 的叠加层跨行绘制。
 *
 * 添加卡的出现/消失不复用 [editMode]：它由 [addCardsMounted] 控制挂载、由 [editProgress]
 * 在图层里算每格的斜向错峰（淡入 + 微缩放 + 上浮），退场时卡片留到进度归零才卸载；
 * 退场期间 [editMode] 已为 false，点击回调是 no-op。
 */
@Composable
private fun GridRow(
    slot: TimeSlot,
    courses: List<Course>,
    // 编辑态被隐藏的非本周课程占用的格（见 WeekPageContent.hiddenSlots）：
    // 占位卡据此在「变为非本周课程」时播渐隐脉冲提示
    hiddenSlots: Set<Pair<Int, Int>>,
    // 浏览态灰显、编辑态被隐藏的非本周课程卡（见 WeekPageContent.hiddenCards）：
    // 进入编辑过渡时按退场进度渐隐，与占位卡浮现交叉淡化
    hiddenCards: List<Course>,
    days: Int,
    rowHeight: Dp,
    showTeacher: Boolean,
    showCourseNote: Boolean,
    showGridLines: Boolean,
    // 课程卡与添加卡的圆角（个性化页滑条，WeekPage 下传）
    cardCornerRadius: Dp,
    // 课程卡片文字大小倍率（个性化页滑条，WeekPage 下传）
    cardTextScale: Float,
    // 背景图在场：网格线改取 onPrimaryContainer（照片上更稳）
    backgroundImageVisible: Boolean,
    // 课程卡磨砂绘制源（预模糊位图）；null = 无背景图，卡保持不透明
    cardFrost: ScheduleCardFrost?,
    cardStyle: ScheduleCardStyle,
    editProgress: State<Float>,
    addCardsMounted: Boolean,
    editMode: Boolean,
    onAddClick: ((day: Int, slot: TimeSlot) -> Unit)?,
    onEditClick: ((courseId: String, adjustmentId: String?) -> Unit)?,
    onCourseLongClick: ((courseId: String, adjustmentId: String?, anchor: Rect) -> Unit)?,
    onSlotLongClick: ((day: Int, slot: TimeSlot, anchor: Rect) -> Unit)?,
) {
    val outline = cardStyle.gridLineColor(overImage = backgroundImageVisible)
    // 内距与 WeekPage 跨节卡叠加层同源（见 cellPaddings）：关线时沟槽收到 4dp，卡片更大
    val cell = cellPaddings(showGridLines)
    // 进入编辑过渡（编辑进度未走满）：浏览态灰显的非本周课程卡渐隐退场；
    // 派生布尔只在翻转时重组，进度本身在图层块内读取，逐帧不重组
    val enteringEdit by remember(editMode) {
        derivedStateOf { editMode && editProgress.value < 1f }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(rowHeight)
            .drawBehind {
                if (!showGridLines) return@drawBehind
                val stroke = GridLineWidth.toPx()
                columnDividerXs(size.width, days).forEach { x ->
                    drawLine(outline, Offset(x, 0f), Offset(x, size.height), strokeWidth = stroke)
                }
                // 底部横线：行间分隔；顶部不画（与日期带之间无线）
                val y = size.height - stroke / 2
                drawLine(outline, Offset(0f, y), Offset(size.width, y), strokeWidth = stroke)
            },
    ) {
        for (day in 1..days) {
            val course = courses.findAt(day, slot.id)
            // 续格（被跨节课覆盖）：不画课卡也不画添加卡，点击自然落空
            val covered = courses.isContinuationAt(day, slot.id)
            // 覆盖该续格的跨节卡（口径同 isContinuationAt）：退出编辑时判断它是否非本周卡
            val coveringSpanCourse = if (covered) {
                courses.firstOrNull {
                    it.dayOfWeek == day && it.span > 1 &&
                        slot.id in (it.slotId + 1)..(it.slotId + it.span - 1)
                }
            } else {
                null
            }
            // 该格是否被隐藏的非本周课程占用（编辑态不显示，占位卡原地保留）
            val hidden = (day to slot.id) in hiddenSlots
            // 退出编辑过渡（editMode 已 false、占位卡尚未卸载）：编辑态被隐藏的非本周课程
            // 在浏览态灰显，这些格要从占位卡渐变成灰卡，不能顺切
            val exitingEdit = !editMode && addCardsMounted
            // 编辑态才有添加回调（只给空位添加卡用；已有课卡点击走 onEditClick）。
            // 退场期间为 null → 卡片仍显示但点击是 no-op
            val add: (() -> Unit)? = if (editMode && onAddClick != null && !covered) {
                { onAddClick(day, slot) }
            } else {
                null
            }
            val cardBounds = remember(day) { BoundsHolder() }
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(start = cell.side, end = cell.side, bottom = cell.bottom, top = cell.top),
            ) {
                // 进入编辑过渡：该格浏览态灰显的非本周单节卡渐隐退场，垫在占位卡下方
                // （编辑态该格是空位占位卡，占位卡按同一错峰进度浮现，两者交叉淡化）
                if (enteringEdit) {
                    val hiddenCard = hiddenCards.findAt(day, slot.id)
                    if (hiddenCard != null && hiddenCard.span == 1) {
                        CourseCard(
                            course = hiddenCard,
                            slot = slot,
                            showTeacher = showTeacher,
                            showCourseNote = showCourseNote,
                            style = cardStyle,
                            cornerRadius = cardCornerRadius,
                            textScale = cardTextScale,
                            frost = cardFrost,
                            modifier = Modifier
                                .fillMaxSize()
                                .crossfadeWithAddCard(day, slot.id, editProgress),
                            // 退场过渡中的残影不可点
                            onClick = null,
                            onLongClick = null,
                        )
                    }
                }
                when {
                    // 退出编辑：非本周单节灰卡从占位卡位置交叉淡化出来
                    // （占位卡按同一错峰进度淡出 + 灰卡反相渐显，同格叠放）
                    exitingEdit && course != null && course.span == 1 && !course.active -> {
                        AddCourseCard(
                            slot = slot,
                            onClick = {},
                            cornerRadius = cardCornerRadius,
                            frost = cardFrost,
                            modifier = Modifier
                                .fillMaxSize()
                                .addCardReveal(day, slot.id, editProgress),
                        )
                        CourseCard(
                            course = course,
                            slot = slot,
                            showTeacher = showTeacher,
                            showCourseNote = showCourseNote,
                            style = cardStyle,
                            cornerRadius = cardCornerRadius,
                            textScale = cardTextScale,
                            frost = cardFrost,
                            modifier = Modifier
                                .fillMaxSize()
                                .crossfadeWithAddCard(day, slot.id, editProgress)
                                .onGloballyPositioned { cardBounds.coordinates = it },
                            onClick = if (onEditClick != null) {
                                { onEditClick(course.id, course.adjustmentId) }
                            } else {
                                null
                            },
                            // 退场期间 editMode 已为 false：长按菜单不响应（与占位卡退场同口径）
                            onLongClick = null,
                        )
                    }
                    // 退出编辑：非本周跨节灰卡的起始格 / 续格在编辑态都是占位卡，随退场淡出，
                    // 灰卡由叠加层反相渐显（见 WeekPage 跨节卡叠加层）
                    exitingEdit && (
                        (course != null && course.span > 1 && !course.active) ||
                            (coveringSpanCourse != null && !coveringSpanCourse.active)
                        ) -> AddCourseCard(
                        slot = slot,
                        onClick = {},
                        cornerRadius = cardCornerRadius,
                        frost = cardFrost,
                        modifier = Modifier
                            .fillMaxSize()
                            .addCardReveal(day, slot.id, editProgress),
                    )
                    course == null && addCardsMounted && !covered -> AddCourseCard(
                        slot = slot,
                        onClick = add ?: {},
                        // 添加卡与课程卡同圆角、同磨砂
                        cornerRadius = cardCornerRadius,
                        frost = cardFrost,
                        // 长按粘贴菜单的锚点取添加卡片自身窗口坐标（填满格 = 格坐标）；
                        // 回调仅在编辑态传入（同下方课程卡），菜单是否弹出由调用方按剪贴板决定
                        modifier = Modifier
                            .fillMaxSize()
                            // 斜向错峰浮现 / 退场（见 addCardReveal）
                            .addCardReveal(day, slot.id, editProgress)
                            // 该格变为非本周课程（课程被隐藏、占位卡原地保留）时播一次渐隐脉冲
                            .hiddenCoursePulse(hidden)
                            .onGloballyPositioned { cardBounds.coordinates = it },
                        onLongClick = if (editMode && onSlotLongClick != null) {
                            { onSlotLongClick(day, slot, cardBounds.windowBounds()) }
                        } else {
                            null
                        },
                    )
                    course != null && course.span == 1 -> CourseCard(
                        course = course,
                        slot = slot,
                        showTeacher = showTeacher,
                        showCourseNote = showCourseNote,
                        style = cardStyle,
                        cornerRadius = cardCornerRadius,
                        textScale = cardTextScale,
                        // 背景图在场：单节卡磨砂（与跨节卡、日期带下的卡同一处理）
                        frost = cardFrost,
                        modifier = Modifier
                            .fillMaxSize()
                            // 长按菜单的锚点取卡片自身窗口坐标（填满格 = 格坐标）
                            .onGloballyPositioned { cardBounds.coordinates = it },
                        // 点击：编辑态开编辑面板、浏览态开课程详情浮层（回调路由见 ScheduleScreen）
                        onClick = if (onEditClick != null) {
                            { onEditClick(course.id, course.adjustmentId) }
                        } else {
                            null
                        },
                        // 长按菜单仅编辑态传入（复制/新建交替都是编辑动作）
                        onLongClick = if (editMode && onCourseLongClick != null) {
                            {
                                onCourseLongClick(
                                    course.id,
                                    course.adjustmentId,
                                    cardBounds.windowBounds(),
                                )
                            }
                        } else {
                            null
                        },
                    )
                    // span > 1 的起始格与 covered 格：留空，卡片由叠加层绘制
                }
            }
        }
    }
}

/**
 * 编辑态占位卡的斜向错峰浮现 / 退场图层：延迟按「列 + 行」递增；全局进度
 * [editProgress] 已被 Overlay 曲线整形，这里只切时间窗，退场自动按反向顺序消失。
 * 值在图层块内读取 → 逐帧只失效图层，不触发重组。
 */
private fun Modifier.addCardReveal(
    day: Int,
    slotId: Int,
    editProgress: State<Float>,
): Modifier = graphicsLayer {
    val local = addCardRevealLocal(editProgress.value, day, slotId)
    alpha = local
    val revealScale = AddCardRevealStartScale + (1f - AddCardRevealStartScale) * local
    scaleX = revealScale
    scaleY = revealScale
    translationY = (1f - local) * AddCardRevealRise.toPx()
}

/**
 * 编辑 / 浏览切换过渡中，与空位占位卡交叉淡化的非本周灰卡透明度图层：
 * 占位卡按 [addCardReveal] 的进度 local 呈现，本图层取反相（alpha = 1 − local）。
 * 退出编辑时 local 1→0 → 灰卡渐显盖回占位卡；进入编辑时 local 0→1 → 灰卡渐隐退场。
 * 只在过渡期间挂载，稳态不挂图层。
 */
private fun Modifier.crossfadeWithAddCard(
    day: Int,
    slotId: Int,
    editProgress: State<Float>,
): Modifier = graphicsLayer {
    alpha = 1f - addCardRevealLocal(editProgress.value, day, slotId)
}

/** 占位卡在 [day] 列第 [slotId] 行的错峰浮现进度（0 = 未出现、1 = 完全呈现） */
private fun addCardRevealLocal(progress: Float, day: Int, slotId: Int): Float {
    val delay = (((day - 1) + (slotId - 1)) * AddCardRevealStep).coerceAtMost(AddCardRevealMaxDelay)
    return ((progress - delay) / (1f - delay)).coerceIn(0f, 1f)
}

/**
 * 空位占位卡「变为非本周课程」时的渐隐脉冲：编辑态非本周课程一律隐藏，课程加进
 * 空位但本周不上时占位卡原地保留、画面毫无变化——这里在组合期间 [hidden] 由
 * false 翻 true 时让占位卡播一次「渐隐淡出 + 渐显淡入」（[Motion.BlurRevealExitMillis]
 * + [Motion.BlurRevealEnterMillis]），读作占位卡被替换成了那门看不见的课。
 *
 * 首次组合按当前状态落位不播（进入编辑态 / 翻周 / 旋转重建都不会误触发）；
 * 稳态不挂图层（零代价），脉冲途中状态翻转取消时立即收回落定态，不会停在半透明。
 */
@Composable
private fun Modifier.hiddenCoursePulse(hidden: Boolean): Modifier {
    val progress = remember { Animatable(1f) }
    var pulsing by remember { mutableStateOf(false) }
    var prevHidden by remember { mutableStateOf(hidden) }
    LaunchedEffect(hidden) {
        if (hidden && !prevHidden) {
            pulsing = true
            progress.animateTo(
                targetValue = 0f,
                animationSpec = tween(Motion.BlurRevealExitMillis, easing = Motion.Standard),
            )
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(Motion.BlurRevealEnterMillis, easing = Motion.Standard),
            )
            pulsing = false
        } else if (pulsing) {
            // 上一段脉冲被状态翻转取消：直接收回落定态，避免卡在中间帧
            progress.snapTo(1f)
            pulsing = false
        }
        prevHidden = hidden
    }
    return if (pulsing) {
        graphicsLayer {
            // 只在绘制阶段读进度：逐帧只失效图层，不触发重组
            alpha = progress.value
        }
    } else {
        this
    }
}

/**
 * 卡片的布局坐标（长按弹菜单的锚点）：只在长按回调里**现算**窗口坐标，故存普通字段
 * 而非 Compose state——写在 onGloballyPositioned 里也不会像 state 那样让布局阶段
 * 触发重组。存坐标而不是 Rect：转场期 Compose 会向整棵移动子树逐帧派发
 * onGloballyPositioned，回调里只记一个引用（不再逐帧 boundsInWindow + 分配 Rect），
 * 长按时按当前的布局坐标取值，锚点比逐帧缓存的旧帧更新鲜。
 */
private class BoundsHolder {
    var coordinates: LayoutCoordinates? = null

    fun windowBounds(): Rect {
        val coordinates = coordinates ?: return Rect.Zero
        return if (coordinates.isAttached) coordinates.boundsInWindow() else Rect.Zero
    }
}

@Preview(showBackground = true, name = "课表网格")
@Composable
private fun CourseGridPreview() {
    FreshTheme {
        CourseGrid(
            pagerState = rememberPagerState(initialPage = 1) { 20 },
            timeSlots = DefaultTimeSlots,
            contentForPage = { page ->
                val pageWeek = page + 1
                val dates = datesForWeek(pageWeek)
                WeekPageContent(
                    week = pageWeek,
                    // 预览仍用单周 mock：每周显示同一份课程
                    courses = MockCourses,
                    dates = dates,
                    // 与旧预览一致：高亮所看周的周二
                    highlightDate = dates[1],
                )
            },
        )
    }
}

/** 7 天视图预览：7 列（含周六/周日）与日期带 7 个日号同屏 */
@Preview(showBackground = true, name = "课表网格 · 7 天", widthDp = 411)
@Composable
private fun CourseGridSevenDayPreview() {
    FreshTheme {
        CourseGrid(
            pagerState = rememberPagerState(initialPage = 1) { 20 },
            timeSlots = DefaultTimeSlots,
            daysPerWeek = 7,
            contentForPage = { page ->
                val pageWeek = page + 1
                val dates = datesForWeek(pageWeek, daysPerWeek = 7)
                WeekPageContent(
                    week = pageWeek,
                    courses = MockCoursesWeekend,
                    dates = dates,
                    highlightDate = dates[1],
                )
            },
        )
    }
}
