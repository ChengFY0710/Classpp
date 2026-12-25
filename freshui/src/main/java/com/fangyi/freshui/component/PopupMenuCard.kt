package com.fangyi.freshui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.effect.HazeGlassCardBlurRadius
import com.fangyi.freshui.effect.activeMaterialMode
import com.fangyi.freshui.effect.hazeGlassStyle
import com.fangyi.freshui.motion.LiquidGlassState
import com.fangyi.freshui.motion.PopupGlassCard
import com.fangyi.freshui.motion.PressDragTargets
import com.fangyi.freshui.motion.liquidGlassGesture
import com.fangyi.freshui.motion.pressDragSelect
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.motion.rememberGlassCornerScale
import com.fangyi.freshui.motion.rememberPressDragTargets
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.MenuShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import dev.chrisbanes.haze.HazeState

/** 勾选图标边长；未勾选行保留同宽空槽，勾选/未勾选的文字左缘对齐（设计稿） */
private val CheckIconSize = 20.dp

/** 行首图标边长（[PopupMenuItem.icon]）：比勾选槽宽，槽宽随之取本值，图标型菜单内各行仍左缘对齐 */
private val MenuIconSize = 24.dp

private val RowHorizontalPadding = 25.dp
private val RowVerticalPadding = 12.dp

/** 勾选图标与文字的间距 */
private val CheckLabelSpacing = 12.dp

/** 分割线内缩：左右各收 8dp，比行内容更贴边（设计稿分割线明显宽于文字区） */
private val DividerHorizontalInset = 8.dp

/** 分割线上下留白 */
private val DividerVerticalPadding = 8.dp

/** 键盘焦点行的高亮透明度（只在方向键导航后显示，不与按压反馈抢视觉） */
private const val FocusHighlightAlpha = 0.10f

/**
 * 弹出菜单项：文案 + 勾选态 + 行首图标 + 置灰态 + 危险态 + 点击动作
 * （收起菜单由调用方与动作一起处理，这里只管渲染）。
 *
 * @param checked 勾选态：行首画勾选标记、内容色取 primary
 * @param icon 行首图标（可选）：与勾选槽共位，传入时该槽改画图标（勾选标记让位，两者语义互斥）；
 *   图标型菜单的行首槽加宽到 [MenuIconSize]
 * @param enabled false = 置灰不可点：内容色取主题置灰色 `freshColors.negative`，行不吃点击与按压反馈
 * @param destructive 危险动作（删除 / 归档等）：内容色取主题 error，且内容层会在它之前自动补
 *   一条分割线与普通项隔离（iOS destructive item / Material error 色同语义）
 * @param maxLines 文案行数上限：默认 1（超长省略，菜单不被长文案撑宽）；需要多行的场景显式放开
 */
data class PopupMenuItem(
    val label: String,
    val checked: Boolean = false,
    val icon: ImageVector? = null,
    val enabled: Boolean = true,
    val destructive: Boolean = false,
    val maxLines: Int = 1,
    val onClick: () -> Unit = {},
)

/** 弹出菜单分组：纯视觉分段；[showDivider] = 与上一分组之间画分割线（可选，首组忽略） */
data class PopupMenuSection(
    val items: List<PopupMenuItem>,
    val showDivider: Boolean = false,
)

/**
 * 弹出选择菜单卡（设计稿：白圆角卡 + 左侧勾选行 + 按压反馈 + 组间可选分割线）。
 * [MenuShape] 卡壳（[PopupGlassCard] 共享配方：投影 / 毛玻璃 / 分层动画契约都在那里）
 * + [PopupMenuContent] 内容；自带容器的宿主（如 DropdownMenu）直接用 [PopupMenuContent]
 * 铺内容，避免双层卡片。
 *
 * 宽度：默认收窄到最宽行（上限 [MenuMaxWidth]）；要固定/铺满宽度给 [modifier] 加
 * width/widthIn/fillMaxWidth，行是 fillMaxWidth 会跟着撑开。
 *
 * [interactive] = false（退场期间）时所有行立即置为不可点、内容列停止滚动（A2）；
 * [paneTitle] 暴露为无障碍窗格标题；[focusFirstItem] 在首帧后把焦点落到第一个可用项
 * （仅 focusable 弹层传 true）；[maxHeight] 是内容高度上限，超出转内部滚动（B2）。
 * [selectionMode] 为 null 时按「任一行带勾选态」自动判定：勾选型菜单行用
 * `selectable(role = RadioButton)` 暴露选中语义，动作型菜单行用 `clickable(role = Button)`。
 *
 * 与弹出动画的联动（均 lambda 延迟读取，draw 阶段取值、零重组，宿主经
 * [com.fangyi.freshui.motion.rememberPopupMotion] 取值）：
 * [blurProgress] ∈ [0,1] 缩放投影强度（默认恒 1f 完整阴影）；[contentAlpha] 只淡内容行
 * （整卡的首尾淡入淡出由宿主缩放层统一做，见
 * [com.fangyi.freshui.motion.Motion.PopupCardFadeMillis]）；[blurScale] 供毛玻璃子层
 * 反向缩放、玻璃形状跟卡补偿（圆角 × s，并叠液态形变缩放），动画全程与真实背景 1:1
 * 对位；[blurOrigin] 是生长锚点在卡面坐标系下的比例点（缩放 ≤1 段的反向缩放绕同一点，
 * 两层相乘为恒等；>1 的回弹 / 拖拽变形段改以卡面中心对齐，见
 * [com.fangyi.freshui.motion.PopupGlassCard]）。
 *
 * 材质：按有效材质三态（[com.fangyi.freshui.effect.activeMaterialMode]）——
 * `Glass` 且 [hazeState] 非空时白底之上叠 Haze 玻璃（haze-glass：折射 / rim / 边缘描边，
 * 20dp 连续圆角，染纱取 `glassTint` 令牌，见 [hazeGlassStyle]，投影 44dp）；`Frosted`
 * 走磨砂卡（跨 Popup 窗口采样宿主页面的 hazeSource，普通高斯模糊 + 同款 `glassTint`，
 * 不含折射等玻璃光学，投影 44dp）；`Plain`、API < 31 或 [hazeState] 为 null（如
 * @Preview）退化为不透明白卡（投影 36dp）。指尖光斑、液态形变回弹三材质共用（边光仅
 * Glass / Frosted）。
 * 宿主 [com.fangyi.freshui.component.PopupMenuPopup]
 * 退场全程保持活采样（约定见 [PopupMenuPopup] KDoc），玻璃 / 磨砂不中途卸载。
 *
 * 指尖（液态）参数 [liquid]：传同一个 [LiquidGlassState] 即可——卡片玻璃层的边光指向、
 * 指尖光斑、松手扩散由它驱动，手势（按下 / 拖动 / 抬起）挂在内容区、
 * 不消费任何事件；三材质共用（玻璃 / 磨砂 / 普通都挂手势、形变与指尖光斑；边光仅玻璃 / 磨砂）。拖拽形变的
 * 缩放同样纳入玻璃与磨砂的采样补偿（与外侧 `liquidGlassLayer` 同门控，退场 / 非交互期
 * 自动退回恒等），玻璃 / 磨砂全程与真实背景 1:1。默认 null，静止态与既有观感一致。
 */
@Composable
fun PopupMenuCard(
    sections: List<PopupMenuSection>,
    modifier: Modifier = Modifier,
    blurProgress: () -> Float = { 1f },
    hazeState: HazeState? = null,
    contentAlpha: () -> Float = { 1f },
    blurScale: () -> Float = { 1f },
    blurOrigin: (Size) -> TransformOrigin = { TransformOrigin(0f, 0f) },
    interactive: Boolean = true,
    paneTitle: String? = null,
    focusFirstItem: Boolean = false,
    maxHeight: Dp? = null,
    selectionMode: Boolean? = null,
    liquid: LiquidGlassState? = null,
) {
    // 有效材质：无采样状态 / API < 31 时为普通；玻璃与磨砂都算有材质（卡面底材 / 投影档），
    // 玻璃样式只属于玻璃；液态高光与液态形变三材质共用（边光仅玻璃 / 磨砂）
    val material = activeMaterialMode(hazeState)
    val hasMaterial = material != MaterialMode.Plain
    val glassEnabled = material == MaterialMode.Glass
    // 液态（鼓起 / 形变 / 光斑 / 边光指向）三材质共用：有状态就挂，不再按材质开关关掉
    val liquidOn = liquid != null
    // 液态形变采样补偿：只在交互期生效（退场 / 收起那一帧与外侧变形层同门控一起退回恒等，
    // 避免退场瞬态两边换算不同步）；圆角缩放与 PopupGlassCard 的补偿同源
    val glassLiquid = liquid?.takeIf { interactive && liquidOn }
    val glassCornerScale = rememberGlassCornerScale(blurScale, glassLiquid)
    // 三个 lambda 只在绘制阶段读状态（不重组）；用 remember 钉住实例——每次重组新建
    // lambda 会让 HazeGlassOutline 的高光层参数变化、白白触发一次重绘失效
    val lightOrigin = remember(liquid) { liquid?.let { state -> { state.light } } }
    val spotStrength = remember(liquid) { liquid?.let { state -> { state.pressProgress } } }
    val spotSpread = remember(liquid) { liquid?.let { state -> { state.spotSpread } } }
    PopupGlassCard(
        shape = MenuShape,
        // 有材质（玻璃 / 磨砂）：44dp 柔影压住背景；普通白卡：原 36dp
        shadowElevation = if (hasMaterial) 44.dp else 36.dp,
        spotShadowColor = Color.Black.copy(alpha = 0.15f),
        hazeState = hazeState,
        // 玻璃配方（含 API 31+ 门控）：弹层玻璃卡取更深一档模糊（10dp）；cornerScale
        // 接同一缩放值——玻璃形状跟卡补偿，圆角逐帧取 20dp × s 保持贴合。
        // 磨砂 / 普通由 PopupGlassCard 内部按有效材质解析：磨砂用默认同染色模糊配方，
        // 普通不挂 Haze 节点，这里的 glassStyle 会被忽略
        glassStyle = if (hazeState != null && glassEnabled) {
            hazeGlassStyle(
                blurRadius = HazeGlassCardBlurRadius,
                shape = MenuShape,
                cornerScale = glassCornerScale,
            )
        } else {
            null
        },
        modifier = modifier,
        blurOrigin = blurOrigin,
        blurScale = blurScale,
        contentAlpha = contentAlpha,
        blurProgress = blurProgress,
        // 每个 lambda 都在绘制阶段才读状态（不重组）：指尖位置 / 光斑强度 / 松手扩散
        lightOrigin = lightOrigin,
        spotStrength = spotStrength,
        spotSpread = spotSpread,
        // 液态形变采样补偿（与外侧 liquidGlassLayer 同门控）：拖拽变形时玻璃仍与真实背景 1:1
        liquid = glassLiquid,
    ) {
        PopupMenuContent(
            sections = sections,
            // 手势挂在内容区：投影留白上的按下是「点外收起」，不该起液态；
            // 只观察不消费，行点击 / 长按 / 滚动照常
            modifier = Modifier.liquidGlassGesture(liquid, enabled = interactive && liquidOn),
            interactive = interactive,
            paneTitle = paneTitle,
            focusFirstItem = focusFirstItem,
            maxHeight = maxHeight,
            selectionMode = selectionMode,
        )
    }
}

/**
 * 弹出选择菜单的内容（无卡片壳）：勾选行 + 组间可选分割线。
 *
 * - 行：fieldLabel（16sp SemiBold）；勾选行 = primary 色 + 左侧 ic_checkmark，
 *   未勾选行 = onSurface、勾选槽占位保文字对齐；传 [PopupMenuItem.icon] 的图标型菜单
 *   在行首槽画 24dp 图标（槽随之加宽）；置灰行（`enabled = false`）= negative 色、
 *   图标/文案同色、不吃点击；危险项（`destructive = true`）= error 色、且自动在前面补
 *   分割线；点击走按压反馈（放大 + 提亮）；
 * - 分组：[PopupMenuSection.showDivider] 控制与上一分组之间的 [HorizontalDivider]
 *   （onSurfaceCard）——单组菜单不传分割线即为设计稿中右两态的无缝形态；
 * - 宽度：收窄到最宽行（IntrinsicSize.Max，CourseContextMenu 同款），上限 [MenuMaxWidth]；
 *   文案默认单行省略；宿主用 modifier 给固定宽度（width/widthIn/fillMaxWidth）时以其为准；
 * - 高度：[maxHeight] 以内自然高，超出转内部滚动（滚动条本身不额外占宽）；
 * - 拖动选行：按住一行不松手、滑到另一行时高亮（同一套按压反馈）随指尖换行，在目标行
 *   松手即执行它；滑出卡片 / 在菜单外松手只清高亮——不执行、也不收起菜单（收起仍只由
 *   点外的**一次按下**触发）。触点没离开起始行前仍完全由行自己的 clickable 处理，普通
 *   点按、长按、方向键都不受影响；第二根手指按下即结束跟踪。内容超高（可滚动）时不做
 *   跟踪——那类菜单里拖动就是滚动，二者互斥（手势原语与契约细节见
 *   [com.fangyi.freshui.motion.pressDragSelect]）；
 * - 收起由调用方与动作一起处理（这里只管渲染）。
 */
@Composable
internal fun PopupMenuContent(
    sections: List<PopupMenuSection>,
    modifier: Modifier = Modifier,
    interactive: Boolean = true,
    paneTitle: String? = null,
    focusFirstItem: Boolean = false,
    maxHeight: Dp? = null,
    selectionMode: Boolean? = null,
) {
    // 单选型菜单判定：显式优先；未指定时「任一行带勾选态」即按单选语义暴露
    val resolvedSelectionMode = selectionMode
        ?: sections.any { section -> section.items.any { it.checked } }
    val scrollState = rememberScrollState()
    // 拖动选行的接线：行把自己的坐标与按压源登记进来，内容层用一次手势按命中行补发按压
    // （原语见 motion/PressDragSelect.kt，周数选择弹窗共用同一套）
    val pressTargets = rememberPressDragTargets()
    val flatItems = remember(sections) { sections.flatMap { section -> section.items } }
    val firstItemFocusRequester = remember { FocusRequester() }
    // 方向键导航后才显示焦点高亮：手机触摸打开时不抢视觉（首焦点仍然落位，键盘可达）
    var keyboardNavigationActive by remember { mutableStateOf(false) }
    val firstEnabledIndex = remember(sections) {
        var index = 0
        var found = -1
        for (section in sections) {
            for (item in section.items) {
                if (item.enabled) {
                    found = index
                    break
                }
                index++
            }
            if (found >= 0) break
        }
        found
    }
    val announcedPaneTitle = paneTitle
    LaunchedEffect(focusFirstItem) {
        if (!focusFirstItem) return@LaunchedEffect
        // 等首帧量测完成再请求：FocusRequester 在节点 attach 前 requestFocus 会抛异常
        withFrameNanos { }
        runCatching { firstItemFocusRequester.requestFocus() }
    }
    Column(
        modifier = modifier
            .widthIn(max = MenuMaxWidth)
            .then(if (maxHeight != null) Modifier.heightIn(max = maxHeight) else Modifier)
            .width(IntrinsicSize.Max)
            .verticalScroll(scrollState, enabled = interactive)
            .focusGroup()
            .semantics { announcedPaneTitle?.let { this.paneTitle = it } }
            // 内容列的坐标是拖动选行的换算基准（行 → 内容列，见 PressDragTargets.targetAt）
            .onGloballyPositioned { pressTargets.placeContainer(it) }
            // 按住跨行的按压跟踪：只在没离开起始行之后接管，见 pressDragSelect 的 KDoc
            .pressDragSelect(
                targets = pressTargets,
                // 行序号即 key（与 rows 的展开顺序一致）
                onSelect = { index -> flatItems.getOrNull(index)?.onClick?.invoke() },
                enabled = interactive,
                // 能滚的菜单不跟踪：跨行跟踪与滚动是同一个手势，二选一
                canStart = { !scrollState.canScrollForward && !scrollState.canScrollBackward },
                targetEnabled = { index -> flatItems.getOrNull(index)?.enabled == true },
            ),
    ) {
        var itemIndex = 0
        var previousWasDestructive = false
        var dividerJustDrawn = false
        sections.forEachIndexed { sectionIndex, section ->
            if (sectionIndex > 0 && section.showDivider && itemIndex > 0) {
                MenuDivider()
                dividerJustDrawn = true
            }
            section.items.forEach { item ->
                // 危险项与普通项之间自动补一条分割线（与上一分组分割线不重复）
                if (
                    item.destructive &&
                    itemIndex > 0 &&
                    !previousWasDestructive &&
                    !dividerJustDrawn
                ) {
                    MenuDivider()
                }
                PopupMenuRow(
                    item = item,
                    index = itemIndex,
                    targets = pressTargets,
                    interactive = interactive,
                    selectionMode = resolvedSelectionMode,
                    showFocusHighlight = keyboardNavigationActive,
                    focusRequester = if (itemIndex == firstEnabledIndex) {
                        firstItemFocusRequester
                    } else {
                        null
                    },
                    onKeyNavigation = { keyboardNavigationActive = true },
                )
                previousWasDestructive = item.destructive
                dividerJustDrawn = false
                itemIndex++
            }
        }
    }
}

/** 分组 / 危险项前的分割线（同一配方：左右各内缩 8dp、上下 8dp 留白） */
@Composable
private fun MenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(
            horizontal = DividerHorizontalInset,
            vertical = DividerVerticalPadding,
        ),
        color = MaterialTheme.freshColors.onSurfaceCard,
    )
}

/**
 * 菜单行：行首槽（勾选标记或图标，未勾选/无图标时占位对齐）+ 文案；
 * 内容色：置灰（negative）> 危险（error）> 勾选（primary）> 默认（onSurface），
 * 图标与文案同色。
 *
 * 无障碍（B4）：勾选型菜单走 selectable（选中态 + RadioButton 角色），动作型菜单走
 * clickable（Button 角色）；置灰态由 clickable/selectable 自动带 disabled 语义。
 * 方向键上下在行间移动焦点（Enter / 空格由 clickable 族自带，不能重复处理，否则一次
 * 按键会执行两次），焦点行在方向键导航后画一层浅 primary 底色。
 *
 * 按压源由 [PressDragTargets] 按行序号持有（不是行内 remember）：同一次按住里内容层的
 * 跨行跟踪要能代它补发 Press / Cancel，所以 pressFeedback 与 clickable 必须共用这一个源
 * ——观感与普通按下逐帧一致，拖动换行时也不需要行自己知道被谁接管。
 */
@Composable
private fun PopupMenuRow(
    item: PopupMenuItem,
    index: Int,
    targets: PressDragTargets,
    interactive: Boolean,
    selectionMode: Boolean,
    showFocusHighlight: Boolean,
    focusRequester: FocusRequester?,
    onKeyNavigation: () -> Unit,
) {
    val contentColor = when {
        !item.enabled -> MaterialTheme.freshColors.negative
        item.destructive -> MaterialTheme.colorScheme.error
        item.checked -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val focusManager = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    val enabled = item.enabled && interactive
    // 行坐标与按压源都登记到目标表：拖动选行的手势把触点换算成行序号
    val press = targets.sourceOf(index)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { targets.placeTarget(index, it) }
            .onFocusChanged { focused = it.isFocused }
            .then(
                if (focusRequester != null) {
                    Modifier.focusRequester(focusRequester)
                } else {
                    Modifier
                },
            )
            .onKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                when (event.key) {
                    Key.DirectionDown -> {
                        onKeyNavigation()
                        focusManager.moveFocus(FocusDirection.Down)
                        true
                    }
                    Key.DirectionUp -> {
                        onKeyNavigation()
                        focusManager.moveFocus(FocusDirection.Up)
                        true
                    }
                    else -> false
                }
            }
            // 行无自有 clip：矩形提亮原位接在行上，卡壳 MenuShape clip（祖先）兜住缩放溢出
            .pressFeedback(interactionSource = press, shape = RectangleShape)
            .then(
                if (selectionMode) {
                    Modifier.selectable(
                        selected = item.checked,
                        interactionSource = press,
                        indication = null,
                        enabled = enabled,
                        role = Role.RadioButton,
                        onClick = item.onClick,
                    )
                } else {
                    Modifier.clickable(
                        interactionSource = press,
                        indication = null,
                        enabled = enabled,
                        role = Role.Button,
                        onClick = item.onClick,
                    )
                },
            )
            // 键盘焦点底色：只在方向键导航后显示（触摸打开的首焦点不闪高亮）
            .background(
                if (focused && showFocusHighlight) {
                    MaterialTheme.colorScheme.primary.copy(alpha = FocusHighlightAlpha)
                } else {
                    Color.Transparent
                },
            )
            .padding(start = 20.dp, end = RowHorizontalPadding, top = RowVerticalPadding, bottom = RowVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            // 图标型菜单的行首槽取图标边长，勾选型维持原槽宽（既有菜单的文字左缘不动）
            Modifier.width(if (item.icon != null) MenuIconSize else CheckIconSize),
            contentAlignment = Alignment.CenterStart,
        ) {
            when {
                item.icon != null -> Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(MenuIconSize),
                )
                item.checked -> Icon(
                    imageVector = FreshIcons.Checkmark,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(CheckIconSize),
                )
            }
        }
        Spacer(Modifier.width(CheckLabelSpacing))
        Text(
            text = item.label,
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = contentColor,
            maxLines = item.maxLines,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
