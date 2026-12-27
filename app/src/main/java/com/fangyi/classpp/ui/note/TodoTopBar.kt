package com.fangyi.classpp.ui.note

import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import com.fangyi.classpp.R
import com.fangyi.freshui.component.MenuGravity
import com.fangyi.freshui.component.MenuPlacement
import com.fangyi.freshui.component.PopupMenuCard
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.effect.hazeSources
import com.fangyi.freshui.effect.hazeTopBarStyle
import com.fangyi.freshui.effect.topBarBlurOverhang
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.LocalPageOverlayTransform
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.motion.TabTransitionState
import com.fangyi.freshui.motion.rememberOffsetOverscrollFactory
import com.fangyi.freshui.motion.rubberBandHorizontalScroll
import com.fangyi.freshui.motion.transitionFreeze
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.EditActionBarHeight
import com.fangyi.freshui.theme.EditActionIconSize
import com.fangyi.freshui.theme.EditActionInnerPadding
import com.fangyi.freshui.theme.EditActionLabelGap
import com.fangyi.freshui.theme.EditActionShape
import com.fangyi.freshui.theme.EditBarTopPadding
import com.fangyi.freshui.theme.LocalStatusBarInsets
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassLayer
import dev.chrisbanes.haze.HazePerformanceMode
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.roundToInt

/** 顶栏胶囊高度（与 ScheduleHeader 的 WeekPill 同款 40dp） */
private val TopBarPillHeight = 40.dp

/** 胶囊横向间距 */
private val PillSpacing = 12.dp

/** 胶囊内边距：图标/文字距胶囊左右缘 */
private val PillInnerPadding = 16.dp

/** 胶囊内图标边长 */
private val PillIconSize = 24.dp

/** 分组条胶囊行首图标边长：置顶图钉与特殊分组页图标同款（GroupCard 置顶标记同款 20dp） */
private val GroupTabIconSize = 20.dp

/** 分组条胶囊内行首图标与文字的间距（GroupCard 置顶标记同款 12dp） */
private val GroupTabIconSpacing = 12.dp

/** 左侧常驻图标胶囊宽度（图标 + 左右内边距） */
private val IconPillWidth = PillIconSize + PillInnerPadding * 2

/** 更多按钮右缘在顶栏坐标系里的位置：固定行自带 12dp 页边距（PageHorizontalSpacing） */
private val MorePillRightEdge = PageHorizontalSpacing + IconPillWidth

/**
 * 裁切线：分组条视口左边界相对更多按钮右缘的偏移（与静止间距 [RestGap] 互相独立）。
 * 默认 -[TopBarPillHeight] / 2（半枚胶囊）：切割边完全藏进按钮不透明底之下——胶囊
 * 滑到按钮右缘即视觉消失，且按钮四角的胶囊曲率收缩区也不会露出裁切残影；
 * 调到 0 = 贴缘裁（按钮圆角附近可能看到细缝残影），正值 = 在按钮右侧空隙中悬空切割。
 */
private val ClipLineOffset = -TopBarPillHeight / 2

/** 首粒胶囊（置顶分组或「全部」）静止位与更多按钮右缘的间距（不影响裁切线位置） */
private val RestGap = PillSpacing

/** 阴影呼吸位：胶囊柔影上下各留一份，防 LazyRow 视口把阴影裁掉 */
private val ShadowOverhang = 8.dp

/** 胶囊柔影：大 elevation 换软边、低透明 spot 压深浅 */
private val PillShadowElevation = 36.dp
private val PillShadowColor = Color.Black.copy(alpha = 0.1f)

/**
 * 动作行菜单卡（排序/分类）顶缘与动作块底缘的视觉间距。
 * 只管视觉值：上方 16dp 投影留白在定位时自动扣除，改这里不会牵动阴影活动空间。
 */
private val BarActionMenuPopupGap = 12.dp

/** 顶栏与状态栏的间距 */
private val TopBarTopPadding = 0.dp

/** 裁剪形状纵向的外扩量：容纳 45dp elevation 柔影的可见扩散范围 */
private val ShadowBleed = 200.dp

/**
 * 展开动作行的总占位高（上方留白 + 行高）：宿主列表让位用。公开 internal 让
 * [com.fangyi.classpp.ui.note.TodoScreen] 直接引用，不再走手工镜像常量。
 */
internal val TopBarActionRowSpace = EditBarTopPadding + EditActionBarHeight

/**
 * 常规顶栏（胶囊行）在内容坐标系里的占位高（状态栏之上另算）：顶部留白
 * [TopBarTopPadding] + 胶囊行 Box 高（[TopBarPillHeight] + 上下阴影呼吸位
 * [ShadowOverhang]×2）。宿主列表让位用——公开 internal 同 [TopBarActionRowSpace]
 * 约定，宿主直接引用、不做手工镜像常量，布局常量调整时让位值自动跟随。
 */
internal val TopBarRowSpace = TopBarTopPadding + TopBarPillHeight + ShadowOverhang * 2

/**
 * 分组条的裁剪形状：左右封闭在节点边界（左 = 裁切线）、上下向外扩 [ShadowBleed]。
 * horizontalScroll 不自带视口裁剪，不裁则滑向排序按钮的胶囊会画进常驻区；但整体
 * clipToBounds 会把 45dp 柔影上下切平——故只封水平方向，纵向放行柔影。
 */
private val HorizontalClipShape = object : Shape {
    override fun createOutline(
        size: Size,
        layoutDirection: LayoutDirection,
        density: Density,
    ): Outline {
        val bleed = with(density) { ShadowBleed.toPx() }
        return Outline.Rectangle(
            Rect(
                left = 0f,
                top = -bleed,
                right = size.width + bleed,
                bottom = size.height + bleed,
            ),
        )
    }
}

/**
 * 待办特殊分组页：分组浮层第二部分（状态/留存）的六个入口——点入后宿主收起浮层，
 * 顶栏分组条首位出现对应胶囊（[SpecialGroupPill]），再点一次胶囊退出。最近删除接入
 * 软删除（仓库 deletedTodos 流：单卡撤回恢复 / 左滑彻底删除）；已归档接入归档
 * （仓库 archivedTodos 流：单卡取消归档 / 左滑软删进最近删除）。
 *
 * [icon]/[labelRes] 供胶囊渲染，[emptyHintRes] 供空列表占位；强调色不在枚举里
 * 存死（Color 非资源语义），按条目在 [SpecialGroupPill] 处映射：已完成 = 绿
 * （urgentGreen）、已逾期/最近删除 = 红（error）、其余 = primary 蓝。
 */
internal enum class TodoSpecialSection(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    @StringRes val emptyHintRes: Int,
) {
    Completed(
        FreshIcons.CheckboxChecked,
        R.string.todo_section_completed,
        R.string.todo_empty_completed,
    ),
    Incomplete(
        FreshIcons.CheckboxUnchecked,
        R.string.todo_section_incomplete,
        R.string.todo_empty_incomplete,
    ),
    Overdue(
        FreshIcons.CheckboxWarning,
        R.string.todo_section_overdue,
        R.string.todo_empty_overdue,
    ),
    Pinned(FreshIcons.Pin, R.string.todo_section_pinned, R.string.todo_empty_pinned),
    Archived(FreshIcons.Archive, R.string.todo_section_archived, R.string.todo_empty_archived),
    Trash(FreshIcons.Delete, R.string.todo_section_trash, R.string.todo_empty_trash),
}

/**
 * 待办页顶栏：左侧常驻「更多」胶囊（•••）+ 右侧可滑动的分组胶囊条
 * （置顶分组固定最前 + 「全部」/「未分组」常驻 + 其余用户自定义分组）。
 *
 * 分组条视觉顺序：置顶分组（[pinnedGroupCount] 个，行首 20dp 图钉，GroupCard 置顶
 * 标记同款规格，未选 primary 蓝 / 选中 onPrimary）→「全部」→「未分组」→ 未置顶
 * 分组（各段内部保持 [groups] 原序）；仓库维持置顶分组构成 [groups] 连续前缀的不变式，
 * 前 [pinnedGroupCount] 个即置顶组。
 *
 * 特殊分组页（[specialSection] 非 null）：分组条最前再插一粒对应胶囊（[SpecialGroupPill]），
 * 位于置顶自定义分组之前，打开后**常驻**——[specialSectionSelected] = 页面在场（强调色
 * 整粒底 + 白内容）；false = 页面已离开但胶囊保留（surface 底 + 强调色内容，设计图未选
 * 样式），此时常规胶囊恢复选中态高亮。点击已选中的特殊胶囊 = 退出关闭（[onSpecialSectionClick]，
 * 胶囊一并消失）；点击未选中的 = 回到该特殊分组页。胶囊出入场经 [TwoPhasePillPresence]
 * 两段式编排——先让位后现身 / 先谢幕后收拢（标签胶囊同套）。
 *
 * 标签特殊分组页（[tagPillName] 非 null）：同套常驻语义，胶囊插在特殊分组胶囊之后、
 * 置顶分组之前（[AccentPill]，行首 ic_tag）——强调色 = 标签色（[tagPillColor]，宿主从标签
 * 配色表取值并兜底 primary），选中 = 整粒标签色底 + 白内容、未选 = surface 底 + 标签色内容；
 * 点击已选中 = 退出关闭（[onTagPillClick]，胶囊一并消失）、未选中 = 回到该标签页。
 *
 * 布局：左侧常驻群浮在上层；右侧分组条的视口左边界即裁切线（[ClipLineOffset]，
 * 相对更多按钮右缘），首粒胶囊（置顶分组或「全部」）静止位与按钮右缘保持 [RestGap]
 * 间距——向左滑动
 * 时越过分界线的部分被视口直接裁掉，即「滑入更多按钮背后」（常驻群不透明，无缝隙穿帮）。
 *
 * 展开：点击更多胶囊翻转 [menuExpanded]，胶囊行之下展开一条动作行（分组 / 排序 /
 * 分类 / 视图 / 概览，「图标在上、标签在下」，课表编辑栏 EditAction 同规格）——
 * 动作行画在顶栏模糊层之上，模糊 Box 包裹整条 Column、随展开自动长高覆盖；
 * 进出场 expand/shrink + 淡入淡出（Motion.ExpandMillis，进场 Decelerate、退场
 * Accelerate，Expandable 同款），列表让位由宿主按 [TopBarActionRowSpace]
 * 同步让出。收起更多胶囊即收起动作行——排序菜单锚在动作行的排序块上，宿主收起时
 * 应同步关闭菜单（锚点随行消失）。
 *
 * 极限橡皮筋：经 LocalOverscrollFactory 注入 iOS 式橡皮筋效果，回弹弹簧取全局
 * [Motion.Settle]（与浮层拖拽松手回位同一令牌）；分组条用橡皮筋增强版
 * horizontalScroll（[rubberBandHorizontalScroll]）——分组不足一行、本无滚动范围时
 * 也能拉出橡皮筋，任何状态下滑动都有反馈。
 *
 * 材质：顶栏容器叠设置页同款的整条渐变模糊（SettingsTopBar 配方：12dp + 半分辨率
 * 输入 + 垂直渐变 mask，顶部最强向下渐弱，不叠同色实底遮罩）——
 * 模糊层从屏幕顶铺下，状态栏区域沉浸式覆盖；[pillHazeState] 为 null（默认，如
 * @Preview / 无采样源）时胶囊一律实心 surface（选中 primary），与课表页 WeekPill
 * 浮在毛玻璃顶栏上同一套材质关系；非空且玻璃材质开启时三种胶囊（分组/特殊分组/更多）
 * 改 Haze Glass 底 + Q弹按压放大 + 液态拖拽形变回弹（三材质共用，见 topBarPillMaterial）
 * ——采样源由宿主挂在列表内容节点上（胶囊与顶栏磨砂
 * 同一源，见 TodoScreen）；[hazeState] 为 null（如 @Preview）时容器退化为不透明兜底色。
 *
 * [tabTransition] 非 null 时启用转场冻结层（[transitionFreeze]）；宿主通过
 * [LocalPageOverlayTransform] 注入设置页覆盖层视差状态后，视差期间同样冻结：
 * 整帧重放就位时录制的栏面（含模糊输出），绕开 Haze 对转场中间态几何的重采样——
 * 与课表页顶栏同一机制，杜绝快速切 tab / 开关设置页时毛玻璃闪缺、露出纯兜底色帧。
 *
 * 分组胶囊下标语义：0 = 全部、1 = 未分组、2 起 = 用户分组（[groups] 下标偏移 2）——
 * 置顶分组只是视觉位置前移，下标仍按 [groups] 原序偏移，宿主（TodoScreen）的过滤
 * 与分组浮层的跳转映射不受影响。点击切选中高亮，可见列表由宿主（TodoScreen）按下标
 * 派生过滤；更多胶囊点击回调
 * [onMoreClick]（宿主翻转展开态）；展开后排序块点击回调 [onSortClick]（宿主置
 * 菜单展开态），分组块点击回调 [onGroupClick]（宿主打开待办分组浮层），
 * 分类块点击回调 [onCategoryClick]（宿主置分类菜单展开态），
 * 视图块经 [onViewClick]/[viewMenuExpanded]/[onViewMenuDismiss]/[viewMenuSections] 接入
 * 列表/收集箱视图菜单（[inboxView] 决定动作块图标），概览块点击回调
 * [onOverviewClick]；分类块配色/可用性经
 * [categoryEnabled]/[categoryFiltered] 下发——特殊分组页在场置灰（negative）不可点，
 * 分组显隐未全选（有分组被隐藏）时 primary 提示；视图块可用性经 [viewEnabled] 下发——
 * 最近删除页置灰（negative）不可点（该页恒走列表，视图切换无意义）；排序块可用性经
 * [sortEnabled] 下发——最近删除/已归档页置灰（negative）不可点（两页固定按删除/归档
 * 时刻倒序，排序规则不参与）；
 * 排序菜单
 * 经 [sortMenuExpanded]/[onSortMenuDismiss]/[sortMenuSections] 三件套下发，
 * 分类菜单经 [categoryMenuExpanded]/[onCategoryMenuDismiss]/[categoryMenuSections]
 * 同款三件套下发；视图菜单同款三件套；[BarActionMenuPopup] 挂在动作块同一 Box 里（父布局即锚点）：
 * 走 [PopupMenuPopup] 共享弹层（[PopupMenuCard] 白卡）——DropdownMenu 的壳自带
 * 默认阴影且换不掉，换壳才能吃上菜单卡的柔影。
 */
@Composable
internal fun TodoTopBar(
    groups: List<String>,
    pinnedGroupCount: Int,
    selectedGroupIndex: Int,
    onGroupSelect: (Int) -> Unit,
    onMoreClick: () -> Unit,
    onSortClick: () -> Unit,
    onGroupClick: () -> Unit,
    // 概览块点击（打开待办概览浮层；纯展示，不改页面过滤状态）
    onOverviewClick: () -> Unit = {},
    specialSection: TodoSpecialSection? = null,
    specialSectionSelected: Boolean = false,
    onSpecialSectionClick: () -> Unit = {},
    // 标签特殊分组页胶囊（特殊分组胶囊之后、置顶分组之前，常驻）：[tagPillName] 非 null =
    // 已有标签页被打开过（胶囊存在）；[tagPillSelected] = 页面在场（整粒标签色底 + 白内容），
    // false = 页面已离开（surface 底 + 标签色内容）。[tagPillColor] = 标签强调色（宿主取
    // 标签配色表，colorArgb null 已兜底 primary；查不到的残留名同样兜底），点击回调
    // [onTagPillClick] 同特殊胶囊的整粒切换语义
    tagPillName: String? = null,
    tagPillColor: Color? = null,
    tagPillSelected: Boolean = false,
    onTagPillClick: () -> Unit = {},
    // 分类块状态配色：false = 置灰（negative）不可点；true 且 [categoryFiltered] = primary 提示
    categoryEnabled: Boolean = true,
    // 分组显隐过滤生效中（四组未全选）= 分类块 primary 提示有分组被隐藏
    categoryFiltered: Boolean = false,
    onCategoryClick: () -> Unit = {},
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    // 顶栏渐进模糊进度（0..1）：当前页列表内容滚入顶栏下方才渐显；null / 0 时不挂 hazeBlur
    blurProgress: State<Float>? = null,
    // 顶栏胶囊的玻璃采样状态（非空 = 分组/特殊分组/更多三处胶囊走玻璃底 + Q弹按压，
    // 见 topBarPillMaterial）：宿主传列表内容列的 HazeState 并按材质开关（含 API 31+）
    // 门控（开着传同一状态、关闭传 null），null（默认）= 原实心底实现
    pillHazeState: HazeState? = null,
    tabTransition: TabTransitionState? = null,
    menuExpanded: Boolean = false,
    // 排序块可用性：false = 置灰（negative）不可点（最近删除/已归档页固定按删除/归档
    // 时刻倒序，列表不消费排序规则，排序选择无意义）
    sortEnabled: Boolean = true,
    sortMenuExpanded: Boolean = false,
    onSortMenuDismiss: () -> Unit = {},
    sortMenuSections: List<PopupMenuSection> = emptyList(),
    categoryMenuExpanded: Boolean = false,
    onCategoryMenuDismiss: () -> Unit = {},
    categoryMenuSections: List<PopupMenuSection> = emptyList(),
    // 视图模式（false = 列表，true = 收集箱）：动作块图标随当前模式切换（列表
    // ic_layout_row_three / 收集箱 ic_layout_cell_four）；菜单两项单选，展开态与
    // 菜单内容由宿主下发（与排序/分类菜单同款三件套）。
    // [viewEnabled] = 视图块可用性：false = 置灰（negative）不可点（最近删除页恒走列表）
    inboxView: Boolean = false,
    viewEnabled: Boolean = true,
    onViewClick: () -> Unit = {},
    viewMenuExpanded: Boolean = false,
    onViewMenuDismiss: () -> Unit = {},
    viewMenuSections: List<PopupMenuSection> = emptyList(),
) {
    val overscrollFactory = rememberOffsetOverscrollFactory(animationSpec = Motion.Settle)
    // 转场冻结层：就位帧（含模糊输出）录制于此，tab 转场/设置页视差期间整帧重放。
    // overlayTransform 只在组合期取引用；isTransforming 在绘制期读，禁止在组合期读
    val transitionFreezeLayer = rememberGraphicsLayer()
    val overlayTransform = LocalPageOverlayTransform.current
    val hasFreezeSource = tabTransition != null || overlayTransform != null
    // 顶栏渐进模糊：内容滚入顶栏下方（blurProgress > 0）才挂 hazeBlur，静止在顶部
    // 不产生模糊开销；跨过 0 才重组一次，进度变化由 Style 内的 State 读取、逐帧不重组
    val hazeActive by remember(blurProgress) {
        derivedStateOf { (blurProgress?.value ?: 0f) > 0f }
    }
    CompositionLocalProvider(LocalOverscrollFactory provides overscrollFactory) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                // 转场冻结层包在背景层与 hazeBlur 之外（最外层 draw）：录制帧才是
                // 「模糊 + 内容」的完整栏面，转场期间整条重放、不重采样
                .then(
                    if (hasFreezeSource) {
                        Modifier.transitionFreeze(transitionFreezeLayer) {
                            tabTransition?.isTransitioning == true ||
                                overlayTransform?.isTransforming == true
                        }
                    } else {
                        Modifier
                    },
                ),
        ) {
            // 背景层单独成层：纯渐变模糊、不叠同色实底遮罩——静止在顶部（不挂 Haze）时
            // 整条顶栏透明、背后就是页面底色（观感与实底一致），内容滚入后只由模糊层随
            // 进度渐显收边；绘制层向下多画 TopBarBlurOverhang（不占布局、不顶起内容）
            if (hazeState != null) {
                if (hazeActive) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .topBarBlurOverhang()
                            // 设置页顶栏同款渐变模糊：12dp + 下采样档（Balanced = Fixed(0.5)）
                            // ——整页覆盖层转场逐帧重合成毛玻璃，模糊预算必须收紧
                            .hazeBlur(
                                input = hazeSources(hazeState),
                                style = hazeTopBarStyle(opacity = blurProgress),
                                performanceMode = HazePerformanceMode.Balanced,
                            ),
                    )
                }
            } else {
                // 无采样源（预览等不挂顶栏模糊的场景）：维持同色不透明底
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(MaterialTheme.colorScheme.background),
                )
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(LocalStatusBarInsets.current)
                    .padding(top = TopBarTopPadding),
            ) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(TopBarPillHeight + ShadowOverhang * 2),
                ) {
                    val scrollState = rememberScrollState()
                    // 退场动画期间宿主参数已归 null 而胶囊须继续渲染到收尾——各记最近一次
                    // 非 null 值，供 AnimatedVisibility 的内容在退场中读取
                    var lastSpecialSection by remember { mutableStateOf(specialSection) }
                    if (specialSection != null) lastSpecialSection = specialSection
                    var lastTagPillName by remember { mutableStateOf(tagPillName) }
                    if (tagPillName != null) lastTagPillName = tagPillName
                    // 特殊分组页/标签页胶囊在分组条最前：打开时若分组条停在右侧滚动位，首粒
                    // 胶囊会藏在更多按钮背后看不见——跳转打开即滚回首位（切常规 tab 不动滚动位）。
                    // 收束配 Motion.Overlay 前重后轻（TodoPillRowSnapMillis，台历吸附同手感）
                    LaunchedEffect(specialSection, tagPillName) {
                        if (specialSection != null || tagPillName != null) {
                            scrollState.animateScrollTo(
                                0,
                                animationSpec = tween(
                                    durationMillis = Motion.TodoPillRowSnapMillis,
                                    easing = Motion.Overlay,
                                ),
                            )
                        }
                    }
                    // 视口左边界 = 裁切线（MorePillRightEdge + ClipLineOffset）；contentPadding
                    // 反向补偿裁切偏移，让静止间距只由 RestGap 决定——两个旋钮互不干扰。
                    // 分组条用橡皮筋增强版 horizontalScroll：不足一行时也能拉出橡皮筋。
                    // horizontalScroll 不自带视口裁剪（LazyRow 自带），须补裁剪——但整体
                    // clipToBounds 会把 45dp 柔影上下切平，故用只封水平方向的形状：
                    // 左缘 = 裁切线照常切割，纵向外扩放行柔影
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .fillMaxHeight()
                            .padding(start = MorePillRightEdge + ClipLineOffset)
                            .fillMaxWidth()
                            .clip(HorizontalClipShape)
                            .rubberBandHorizontalScroll(scrollState)
                            .padding(
                                start = RestGap - ClipLineOffset,
                                top = ShadowOverhang,
                                end = PageHorizontalSpacing,
                                bottom = ShadowOverhang,
                            ),
                        horizontalArrangement = Arrangement.spacedBy(PillSpacing),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 特殊分组页胶囊：被跳转的特殊页打开后固定分组条最前（置顶自定义分组
                        // 之前）且常驻——选中（页面在场）= 整粒一色，未选 = 白底彩字；再点
                        // 已选中的退出关闭、点未选中的回到该页（行为由宿主按状态接管）。
                        // 出入场经 TwoPhasePillPresence 两段式编排——先让位后现身 /
                        // 先谢幕后收拢
                        TwoPhasePillPresence(visible = specialSection != null) {
                            lastSpecialSection?.let { section ->
                                SpecialGroupPill(
                                    section = section,
                                    selected = specialSectionSelected,
                                    onClick = onSpecialSectionClick,
                                    hazeState = pillHazeState,
                                )
                            }
                        }
                        // 标签特殊分组页胶囊：同特殊胶囊的常驻语义（分组浮层标签区跳转进入），
                        // 强调色 = 标签色（宿主下发，null 兜底 primary）；选中 = 整粒标签色底 +
                        // 白内容，未选 = surface 底 + 标签色内容——设计稿标签胶囊的两种形态。
                        // 出入场同特殊胶囊（TwoPhasePillPresence）
                        TwoPhasePillPresence(visible = tagPillName != null) {
                            lastTagPillName?.let { name ->
                                AccentPill(
                                    icon = FreshIcons.Tag,
                                    label = name,
                                    accent = tagPillColor ?: MaterialTheme.colorScheme.primary,
                                    selected = tagPillSelected,
                                    onClick = onTagPillClick,
                                    hazeState = pillHazeState,
                                )
                            }
                        }
                        // 视觉顺序：置顶分组固定最前（特殊胶囊之后、「全部」之前，行首图钉），
                        // 之后依次「全部」「未分组」与未置顶分组，各段内部保持 [groups] 原序。
                        // 下标语义不变（0 = 全部、1 = 未分组、2 起按 [groups] 原序偏移 2）：
                        // 置顶组占 [groups] 前缀，其原下标恰好就是视觉最前段的 i + 2；未置顶段
                        // 整体后移 [pinnedGroupCount] 个位置补回原下标。
                        // 特殊页/标签页在场时常规胶囊一律不亮选中态（高亮由最前的特殊胶囊
                        // /标签胶囊独占）；离开页面（胶囊保留未选）后常规选中态恢复
                        val regularSelection =
                            if (specialSectionSelected || tagPillSelected) Int.MIN_VALUE else selectedGroupIndex
                        val pinnedGroups = groups.take(pinnedGroupCount)
                        val unpinnedGroups = groups.drop(pinnedGroupCount)
                        pinnedGroups.forEachIndexed { index, group ->
                            GroupPill(
                                label = group,
                                pinned = true,
                                selected = regularSelection == index + 2,
                                onClick = { onGroupSelect(index + 2) },
                                hazeState = pillHazeState,
                            )
                        }
                        GroupPill(
                            label = stringResource(R.string.todo_group_all),
                            selected = regularSelection == 0,
                            onClick = { onGroupSelect(0) },
                            hazeState = pillHazeState,
                        )
                        // 未分组固定占下标 1（全部之后、用户分组之前），与用户分组编辑无关
                        GroupPill(
                            label = stringResource(R.string.todo_group_ungrouped),
                            selected = regularSelection == 1,
                            onClick = { onGroupSelect(1) },
                            hazeState = pillHazeState,
                        )
                        unpinnedGroups.forEachIndexed { index, group ->
                            GroupPill(
                                label = group,
                                selected = regularSelection == index + 2 + pinnedGroupCount,
                                onClick = { onGroupSelect(index + 2 + pinnedGroupCount) },
                                hazeState = pillHazeState,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = PageHorizontalSpacing),
                    ) {
                        IconPill(
                            icon = FreshIcons.MoreHorizontal,
                            contentDescription = stringResource(R.string.cd_todo_more),
                            onClick = onMoreClick,
                            hazeState = pillHazeState,
                        )
                    }
                }
                // 展开动作行：画在顶栏模糊层之上（外层 Box 包裹整条 Column、随展开自动
                // 长高，模糊跟着覆盖）；进出场同 Expandable——expand/shrink + 淡入
                // 淡出，Motion.ExpandMillis 一条时长，进场 Decelerate、退场 Accelerate。
                // 列表让位由宿主按 TopBarActionRowSpace 用同帧同曲线动画同步让出
                AnimatedVisibility(
                    visible = menuExpanded,
                    enter = expandVertically(
                        animationSpec = tween(Motion.ExpandMillis, easing = Motion.Decelerate),
                        expandFrom = Alignment.Top,
                    ) + fadeIn(tween(Motion.ExpandMillis, easing = Motion.Decelerate)),
                    exit = shrinkVertically(
                        animationSpec = tween(Motion.ExpandMillis, easing = Motion.Accelerate),
                        shrinkTowards = Alignment.Top,
                    ) + fadeOut(tween(Motion.ExpandMillis, easing = Motion.Accelerate)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = EditBarTopPadding)
                            .height(EditActionBarHeight),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // 分组块打开待办分组浮层；概览块打开待办概览浮层
                        TodoBarAction(
                            label = stringResource(R.string.todo_action_group),
                            icon = FreshIcons.Folder,
                            onClick = onGroupClick,
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentWidth(Alignment.CenterHorizontally),
                        )
                        // 排序块 + 锚定其下的排序菜单：BarActionMenuPopup 挂在动作块同一
                        // Box 里（内层 Box 包住动作块即锚点，菜单卡左缘对齐动作块左缘，与
                        // 原先锚定常驻胶囊的行为一致），展开态与菜单分组内容由宿主下发。
                        // 外层 Box 只负责占一等份格槽并居中，避免锚点扩大到整格。
                        // 块色随可用性：最近删除/已归档页 = negative 置灰不可点（两页固定按
                        // 删除/归档时刻倒序，排序规则不参与），其余默认 onSurface
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box {
                                TodoBarAction(
                                    label = stringResource(R.string.todo_action_sort),
                                    icon = FreshIcons.ArrowSort,
                                    onClick = onSortClick,
                                    contentColor = if (sortEnabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.freshColors.negative
                                    },
                                    enabled = sortEnabled,
                                )
                                BarActionMenuPopup(
                                    expanded = sortMenuExpanded && sortEnabled,
                                    onDismiss = onSortMenuDismiss,
                                    sections = sortMenuSections,
                                    hazeState = hazeState,
                                )
                            }
                        }
                        // 分类块 + 锚定其下的分类菜单：与排序块同构（外层占格槽、内层锚点），
                        // 菜单项是分组显隐的多选开关，展开态与勾选内容由宿主下发。
                        // 块色随状态：特殊分组页在场 = negative 置灰不可点（该页本身就是
                        // 过滤口径，显隐开关无意义）；四组未全选 = primary 提示有分组被隐藏；
                        // 其余默认 onSurface
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box {
                                TodoBarAction(
                                    label = stringResource(R.string.todo_action_category),
                                    icon = FreshIcons.Filter,
                                    onClick = onCategoryClick,
                                    contentColor = when {
                                        !categoryEnabled -> MaterialTheme.freshColors.negative
                                        categoryFiltered -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    },
                                    enabled = categoryEnabled,
                                )
                                BarActionMenuPopup(
                                    expanded = categoryMenuExpanded,
                                    onDismiss = onCategoryMenuDismiss,
                                    sections = categoryMenuSections,
                                    hazeState = hazeState,
                                )
                            }
                        }
                        // 视图块 + 锚定其下的视图菜单：图标随当前模式切换（列表行图标 /
                        // 收集箱格图标），菜单两项单选（列表视图默认 / 收集箱视图）。
                        // 外层占格槽、内层锚点，与排序/分类块同构。
                        // 块色随可用性：最近删除页 = negative 置灰不可点（该页恒走列表，
                        // 视图切换无意义），其余默认 onSurface
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box {
                                TodoBarAction(
                                    label = stringResource(R.string.todo_action_view),
                                    icon = if (inboxView) {
                                        FreshIcons.LayoutCellFour
                                    } else {
                                        FreshIcons.LayoutRowThree
                                    },
                                    onClick = onViewClick,
                                    contentColor = if (viewEnabled) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.freshColors.negative
                                    },
                                    enabled = viewEnabled,
                                )
                                BarActionMenuPopup(
                                    expanded = viewMenuExpanded && viewEnabled,
                                    onDismiss = onViewMenuDismiss,
                                    sections = viewMenuSections,
                                    hazeState = hazeState,
                                )
                            }
                        }
                        TodoBarAction(
                            label = stringResource(R.string.todo_action_overview),
                            icon = FreshIcons.ClipboardTask,
                            onClick = onOverviewClick,
                            modifier = Modifier
                                .weight(1f)
                                .wrapContentWidth(Alignment.CenterHorizontally),
                        )
                    }
                }
            }
        }
    }
}

/**
 * 动作行菜单弹层（排序/分类/视图块共用）：[PopupMenuPopup] 共享弹层宿主（[PopupMenuCard]
 * 白卡 + 自定义锚定 Popup），投影留白、越界钳制与 scale/alpha 进出场均由宿主处理
 * （见 [PopupMenuPopup]）。
 *
 * 定位：卡片左缘对齐动作块左缘、顶缘与动作块底缘保持 [BarActionMenuPopupGap] 间距
 * （0 = 贴住，DropdownMenu 原位）；下方放不下时由共享层自动翻到动作块上方，生长锚点按
 * 最终落位反推（屏底动作块不再「在别处长出来」）。
 * [hazeState] 下发给 [PopupMenuCard] 做毛玻璃（跨窗口采样页面 hazeSource，WeekPicker
 * 周数弹窗同款），null（如 @Preview）退化为不透明白卡。
 */
@Composable
private fun BarActionMenuPopup(
    expanded: Boolean,
    onDismiss: () -> Unit,
    sections: List<PopupMenuSection>,
    hazeState: HazeState? = null,
) {
    PopupMenuPopup(
        expanded = expanded,
        onDismiss = onDismiss,
        sections = sections,
        hazeState = hazeState,
        placement = MenuPlacement(
            gravity = MenuGravity.BottomStart,
            gap = BarActionMenuPopupGap,
        ),
    )
}

/** 顶栏胶囊的柔影：graphicsLayer 定形状投影（与 WeekPill / NavPill 同款范式） */
private fun Modifier.topBarPillShadow(shape: Shape): Modifier = graphicsLayer {
    this.shape = shape
    clip = true
    shadowElevation = PillShadowElevation.toPx()
    spotShadowColor = PillShadowColor
}

/**
 * 顶栏胶囊的按压反馈 + 柔影 + 底材一体（分组/特殊分组/更多三处共用）：按压与底材
 * 走 effect/HazeGlass 的统一封装（[glassPressFeedback] / [glassSurface]，全 app 同一套
 * 样式）——[hazeState] 非空且玻璃 / 磨砂材质开启时走材质底材，null（默认，如 @Preview /
 * 无采样源）维持实心底；指尖光斑与 Q弹按压三材质共用（边光仅玻璃 / 磨砂）。按压放大取 1.10（顶栏胶囊
 * 既有规格）。另接入液态拖拽形变（鼓起 + 拉伸 / 跟手偏移 + 回弹，与弹出菜单 / 导航胶囊同源）：
 * 放大、高光、形变由同一条指针探针驱动；分组条内的胶囊横向拖动会被横向滚动接管（立即回弹），
 * 竖向拖动照常形变。
 * 顺序：液态变形层 → 按压反馈 → 柔影 → 底材——变形与按压缩放各占一层 graphicsLayer，
 * 投影随组件一起放大，材质受同一 clip 约束。
 */
@Composable
private fun Modifier.topBarPillMaterial(
    pressInteraction: MutableInteractionSource,
    containerColor: Color,
    hazeState: HazeState?,
): Modifier {
    // 三材质共用同一胶囊形状：kyant Capsule（Glass 轮廓精确裁切 + 光学圆弧近似）
    val pillShape = PillShape
    // 液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹。三材质共用
    val liquid = rememberLiquidGlassState()
    return this
        // 液态变形层：单独一层 graphicsLayer（不与 pressScale 的按压缩放抢同一层），
        // 整颗胶囊（含投影）一起变形；图层尺寸即胶囊尺寸，手势坐标与图层同源
        .liquidGlassLayer(liquid)
        .glassPressFeedback(
            interactionSource = pressInteraction,
            shape = pillShape,
            liquid = liquid,
            // 同一条探针把拖动位移写进液态形变（与放大 / 高光同进同出）
            liquidDeform = true,
        )
        .topBarPillShadow(pillShape)
        .glassSurface(
            containerColor = containerColor,
            state = hazeState,
            shape = pillShape,
            // 指尖光斑：与按压放大共用同一颗 pressInteraction（绘制期读，不重组）
            lightOrigin = { liquid.light },
            spotStrength = { liquid.pressProgress },
            spotSpread = { liquid.spotSpread },
        )
}

/**
 * 分组胶囊：选中 = primary 底 onPrimary 字，未选 = surface 底黑字（与 NavPill 同一配色逻辑）；
 * 玻璃模式下选中粒的前景换 onPrimaryGlass（primary 玻璃偏暗，深色下深蓝字读不清）。
 * [pinned] = 置顶分组：行首 20dp 图钉（GroupCard 置顶标记同款规格 + 12dp 间距），
 * 配色随选中态切换——未选 primary 蓝、选中与文字同色（图钉纯装饰不进语义，
 * 文字已承载胶囊语义）。按压与底材见 [topBarPillMaterial]（[hazeState] 非空走玻璃）。
 */
@Composable
private fun GroupPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    pinned: Boolean = false,
    hazeState: HazeState? = null,
) {
    val background =
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val contentColor = when {
        // primary 底玻璃染色后偏暗，深色下换玻璃前景色；未选白玻璃沿用 onSurface
        selected && hazeState != null -> MaterialTheme.freshColors.onPrimaryGlass
        selected -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    // 按压态的唯一来源：pressFeedback/pressScale 与 selectable 共用（涟漪由按压反馈取代，故 selectable 不再要 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(TopBarPillHeight)
            // 按压反馈 + 柔影 + 底材一体：接在柔影图层之前，投影随组件一起放大
            .topBarPillMaterial(pressInteraction, background, hazeState)
            .selectable(
                selected = selected,
                interactionSource = pressInteraction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = PillInnerPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (pinned) {
                Icon(
                    imageVector = FreshIcons.Pin,
                    contentDescription = null,
                    tint = if (selected) {
                        if (hazeState != null) {
                            MaterialTheme.freshColors.onPrimaryGlass
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        }
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                modifier = Modifier.size(GroupTabIconSize),
            )
            Spacer(Modifier.width(GroupTabIconSpacing))
            }
            Text(
                text = label,
                style = MaterialTheme.freshTextStyles.pillButton,
                color = contentColor,
                maxLines = 1,
            )
        }
    }
}

/**
 * 特殊分组页强调色：已完成 = 绿（[com.fangyi.freshui.theme.FreshColors.urgentGreen]）、
 * 已逾期/最近删除 = 红（colorScheme.error），未完成/已置顶/已归档 = primary 蓝（设计图六色）。
 */
@Composable
private fun TodoSpecialSection.accentColor(): Color = when (this) {
    TodoSpecialSection.Completed -> MaterialTheme.freshColors.urgentGreen
    TodoSpecialSection.Overdue, TodoSpecialSection.Trash -> MaterialTheme.colorScheme.error
    TodoSpecialSection.Incomplete, TodoSpecialSection.Pinned, TodoSpecialSection.Archived ->
        MaterialTheme.colorScheme.primary
}

/**
 * 特殊胶囊的两段式出入场容器（特殊分组页/标签页两处共用）：不用 AnimatedVisibility——
 * 它的展开/收起布局自带常驻 clipToBounds，胶囊按压放大（glassPressFeedback 的 1.10）超出
 * 布局边界的左右部分会被平切、36dp 柔影同样被裁；且组合转场里宽度与透明度同帧驱动，
 * 先后关系不受控（退场收拢的裁切会追上尚在淡出的本体）。改为显式两段编排 + 手写宽度
 * 布局，全程无裁切：
 *
 * - 进场：先让位——槽位列入组合，宽度从 0 长到本体实宽（layout 按 [slotProgress] 折算，
 *   [Motion.TodoPillPlaceMillis] + [Motion.Decelerate]，邻粒移到位），本体 alpha 持 0；
 *   让位播完本体才淡入（[Motion.TodoPillEnterMillis] + [Motion.Decelerate]）——
 *   「先腾地方、再现身」；
 * - 退场：先谢幕——本体淡出（[Motion.TodoPillExitMillis] + [Motion.Accelerate]），播完
 *   宽度再收到 0（[Motion.TodoPillPlaceMillis] + [Motion.Accelerate]），邻粒向左合拢——
 *   此时本体 alpha 已归 0，超出槽位的部分无需裁切藏内容——「先谢幕、再收桌」；收拢播完
 *   才把槽位移出组合（零宽槽在 spacedBy 行里会留幽灵间距）。
 *
 * [visible] 连续翻转时 LaunchedEffect 取消重启，两条 Animatable 从当前值续走：隐藏中途
 * 改显示则宽度续长、本体淡回；首组合即在场（如 @Preview）无进场动画。宽度的折算与
 * alpha 都在 layout/graphicsLayer 块内读 Animatable 值，逐帧推进不触发重组。
 */
@Composable
private fun TwoPhasePillPresence(
    visible: Boolean,
    content: @Composable () -> Unit,
) {
    val slotProgress = remember { Animatable(if (visible) 1f else 0f) }
    val pillAlpha = remember { Animatable(if (visible) 1f else 0f) }
    var slotComposed by remember { mutableStateOf(visible) }
    LaunchedEffect(visible) {
        if (visible) {
            slotComposed = true
            slotProgress.animateTo(1f, tween(Motion.TodoPillPlaceMillis, easing = Motion.Decelerate))
            pillAlpha.animateTo(1f, tween(Motion.TodoPillEnterMillis, easing = Motion.Decelerate))
        } else {
            pillAlpha.animateTo(0f, tween(Motion.TodoPillExitMillis, easing = Motion.Accelerate))
            slotProgress.animateTo(0f, tween(Motion.TodoPillPlaceMillis, easing = Motion.Accelerate))
            slotComposed = false
        }
    }
    if (slotComposed) {
        Box(
            modifier = Modifier
                .layout { measurable, constraints ->
                    val placeable = measurable.measure(constraints)
                    // 槽位宽 = 本体实宽 × 进度：只折算布局占位、不裁切内容——宽度不足全宽
                    // 时本体 alpha 必为 0（两段编排保证），超出槽位的部分无需藏
                    val width = (placeable.width * slotProgress.value).roundToInt()
                    layout(width, placeable.height) {
                        placeable.placeRelative(0, 0)
                    }
                }
                .accentPillFade(alpha = { pillAlpha.value }),
        ) {
            content()
        }
    }
}

/**
 * 本体淡入淡出（不建离屏合成层）：graphicsLayer 的 alpha 会让图层按节点布局尺寸录制
 * 内容，按压放大（glassPressFeedback 的 1.10 + 果冻过冲）超出布局边界的左右部分被图层
 * 边缘平切——表现为按下时胶囊出现直线切口（pressFeedback 规避「离屏缓冲裁断」的同一
 * 现象）。改用画布级 saveLayer 合成 alpha：合成范围取当前画布裁剪（祖先裁剪），本体
 * 可自由溢出；alpha == 1 直绘零开销。alpha 在 draw 块内读取（调用方传 Animatable 值），
 * 逐帧重画不触发重组。
 */
private fun Modifier.accentPillFade(alpha: () -> Float): Modifier {
    val paint = android.graphics.Paint()
    return drawWithContent {
        val a = alpha()
        when {
            a >= 1f -> drawContent()
            a <= 0f -> Unit
            else -> drawIntoCanvas { canvas ->
                paint.alpha = (a * 255f).roundToInt().coerceIn(0, 255)
                val saveCount = canvas.nativeCanvas.saveLayer(null, paint)
                drawContent()
                canvas.nativeCanvas.restoreToCount(saveCount)
            }
        }
    }
}

/**
 * 强调色胶囊（特殊分组页/标签页共用主体）：行首语义图标 + 标签 + 尾部关闭✕（ic_dismiss），
 * 整粒同色——[selected]（页面在场）= [accent] 底 + 白内容，未选 = surface 底 + [accent] 内容
 * （设计图两种形态；[accent] 由调用方决定——枚举特殊页取 [TodoSpecialSection.accentColor]，
 * 标签页取标签色，白内容对中饱和色板可读同 TagChoosingCard 选中态先例）。打开后常驻分组条
 * 最前，点击整粒切换：已选中 = 退出关闭（胶囊一并消失）、未选中 = 回到该页——行为由宿主
 * 按选中态接管（✕ 不单设命中区，同 [GroupPill] 的整粒点击语义）；图标与✕纯装饰不进语义树，
 * 标签文字已承载胶囊语义。规格同 [GroupPill]（40dp 高、16dp 内距、20dp 图标 + 12dp 间距、
 * 按压放大 1.10 + 柔影；按压与底材见 [topBarPillMaterial]，[hazeState] 非空走玻璃）。
 */
@Composable
private fun AccentPill(
    icon: ImageVector,
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val background = if (selected) accent else MaterialTheme.colorScheme.surface
    val contentColor = if (selected) Color.White else accent
    // 按压态的唯一来源：pressFeedback/pressScale 与 selectable 共用（涟漪由按压反馈取代，故 selectable 不再要 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .height(TopBarPillHeight)
            // 按压反馈 + 柔影 + 底材一体：接在柔影图层之前，投影随组件一起放大
            .topBarPillMaterial(pressInteraction, background, hazeState)
            .selectable(
                selected = selected,
                interactionSource = pressInteraction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            )
            .padding(horizontal = PillInnerPadding),
        contentAlignment = Alignment.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(GroupTabIconSize),
            )
            Spacer(Modifier.width(GroupTabIconSpacing))
            Text(
                text = label,
                style = MaterialTheme.freshTextStyles.pillButton,
                color = contentColor,
                maxLines = 1,
            )
            Spacer(Modifier.width(GroupTabIconSpacing))
            Icon(
                imageVector = FreshIcons.Dismiss,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(GroupTabIconSize),
            )
        }
    }
}

/**
 * 特殊分组页胶囊（已完成/未完成/已逾期/已置顶/已归档/最近删除）：[TodoSpecialSection] 的
 * 图标/文案/强调色（[TodoSpecialSection.accentColor]）接入 [AccentPill]。
 */
@Composable
private fun SpecialGroupPill(
    section: TodoSpecialSection,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    AccentPill(
        icon = section.icon,
        label = stringResource(section.labelRes),
        accent = section.accentColor(),
        selected = selected,
        onClick = onClick,
        modifier = modifier,
        hazeState = hazeState,
    )
}

/** 常驻图标胶囊：surface 底 + primary 图标（设计图蓝色图标） */
@Composable
private fun IconPill(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    // 按压态的唯一来源：pressFeedback/pressScale 与 clickable 共用（涟漪由按压反馈取代，故 clickable 不再要 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(width = IconPillWidth, height = TopBarPillHeight)
            // 按压反馈 + 柔影 + 底材一体：接在柔影图层之前，投影随组件一起放大
            .topBarPillMaterial(
                pressInteraction,
                MaterialTheme.colorScheme.surface,
                hazeState,
            )
            .clickable(
                interactionSource = pressInteraction,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .padding(horizontal = PillInnerPadding),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(PillIconSize),
        )
    }
}

/**
 * 顶栏展开动作块：图标在上、14sp Medium 标签在下（课表编辑栏 EditAction 同规格），
 * 两者水平居中对齐，整块可点。图标与标签同色（[contentColor]，默认 onSurface 设计图
 * 深色；分类块用它表达状态——分组显隐过滤生效中 = primary、特殊分组页在场 = negative
 * 置灰）。[enabled] = false 时整块不可点，点击与按压反馈一并停。文字已承载语义，
 * 故图标 contentDescription 为空（同 EditAction）。
 */
@Composable
private fun TodoBarAction(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    contentColor: Color = MaterialTheme.colorScheme.onSurface,
    enabled: Boolean = true,
) {
    Column(
        modifier = modifier
            // 按压反馈（自带按压源 + 点击，涟漪由其取代）放在 clip 之前：
            // 缩放/提亮作用于整块动作区，EditActionShape 圆角裁剪在其内侧；
            // 放大倍率与课表编辑栏动作块同规格单独调大到 1.10（不随全局默认）
            .pressClickable(EditActionShape, scale = 1.10f, enabled = enabled, onClick = onClick)
            .clip(EditActionShape)
            .padding(horizontal = EditActionInnerPadding, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(EditActionIconSize),
        )
        Spacer(Modifier.height(EditActionLabelGap))
        Text(
            text = label,
            color = contentColor,
            style = FreshTextTokens.actionLabel,
        )
    }
}

private val PreviewGroups = listOf("作业", "日常琐事", "考试复习", "社团活动", "购物清单", "长期计划")

@Preview(showBackground = true, widthDp = 412, name = "待办顶栏")
@Composable
private fun TodoTopBarPreview() {
    FreshTheme {
        TodoTopBarPreviewContent()
    }
}

@Preview(showBackground = true, widthDp = 412, name = "待办顶栏（特殊分组页）")
@Composable
private fun TodoTopBarSpecialPreview() {
    FreshTheme {
        TodoTopBarPreviewContent(specialSection = TodoSpecialSection.Completed)
    }
}

@Preview(showBackground = true, widthDp = 412, name = "待办顶栏（特殊胶囊未选中）")
@Composable
private fun TodoTopBarSpecialInactivePreview() {
    FreshTheme {
        // 胶囊常驻但页面已离开：白底彩字形态，常规选中态恢复（选中「全部」）
        TodoTopBarPreviewContent(
            specialSection = TodoSpecialSection.Completed,
            specialSectionSelected = false,
        )
    }
}

@Preview(showBackground = true, widthDp = 412, name = "待办顶栏（展开）")
@Composable
private fun TodoTopBarExpandedPreview() {
    FreshTheme {
        TodoTopBarPreviewContent(initialMenuExpanded = true)
    }
}

@Preview(showBackground = true, widthDp = 412, name = "待办顶栏（深色，展开）")
@Composable
private fun TodoTopBarDarkPreview() {
    FreshTheme(darkTheme = true) {
        TodoTopBarPreviewContent(initialMenuExpanded = true)
    }
}

@Composable
private fun TodoTopBarPreviewContent(
    initialMenuExpanded: Boolean = false,
    specialSection: TodoSpecialSection? = null,
    specialSectionSelected: Boolean = true,
) {
    var selected by remember { mutableIntStateOf(0) }
    var menuExpanded by remember { mutableStateOf(initialMenuExpanded) }
    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        TodoTopBar(
            groups = PreviewGroups,
            // 预览固定 1 个置顶分组（首组「作业」行首图钉），覆盖置顶最前的排布分支
            pinnedGroupCount = 1,
            specialSection = specialSection,
            specialSectionSelected = specialSectionSelected,
            onSpecialSectionClick = {},
            selectedGroupIndex = selected,
            onGroupSelect = { selected = it },
            onMoreClick = { menuExpanded = !menuExpanded },
            onSortClick = {},
            onGroupClick = {},
            menuExpanded = menuExpanded,
        )
    }
}
