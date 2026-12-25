package com.fangyi.freshui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.liquidGlassGesture
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.PillShape
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * 底部动作行的一项：纯展示数据，图标走 `FreshIcons`，文案由宿主经 `stringResource` 解析
 * （库不持有业务文案）。[enabled] = false 为禁点项：图标与文字不透明度降到
 * [DisabledContentAlpha]（30%），不响应点击，跨项拖动吸附也会跳过该项。
 */
public data class ActionRowItem(
    val icon: ImageVector,
    val label: String,
    val enabled: Boolean = true,
)

/** 动作行胶囊高度：56dp（与导航胶囊同高），距底部仍与导航栏一致。 */
private val ActionRowHeight: Dp = 56.dp

/** 单个选项胶囊固定宽度：80dp。 */
private val ActionRowItemWidth: Dp = 80.dp

/** 胶囊底与容器四周的内缩：4dp。 */
private val ActionRowIndicatorInset: Dp = 4.dp

/** 无选中项且未按压时胶囊底的隐藏缩放：再次出现时从该尺寸放大到原大小，不越过原大小。 */
private const val IndicatorHiddenScale = 0.85f

/** 按压期间手指所在项内容的透明度（参考 miuix GlassNavigationBar 的 PressedAlpha）。 */
private const val PressedContentAlpha = 0.6f

/** 禁点项内容（图标与文字）的不透明度：30%。 */
private const val DisabledContentAlpha = 0.3f

/** 按下时胶囊底在常色基础上加深的透明度增量（常色 10% / 20%，按下 18% / 28%）。 */
private const val PressedTintAlphaDelta = 0.08f

/**
 * 底部固定悬浮动作行：一整条胶囊容器内横向排列的选项（图标在上、标签在下），材质 / 形状 /
 * 阴影与 [BottomNavBar] 胶囊一致——距屏幕底部与导航栏一致（导航栏 inset + [PillBottomOffset]）、
 * 胶囊高度 [ActionRowHeight]（56dp）、总高 `LocalNavigationBarHeight + PillBottomOffset +
 * ActionRowHeight`、形状 [PillShape]、阴影同导航胶囊（45dp 投影 + 黑色 30% spotShadowColor）。
 * 每个选项固定宽 [ActionRowItemWidth]（80dp），整条胶囊宽度随选项数与内缩自适应、水平居中。
 * 选项内容规格为 25dp 图标、`navLabel` 标签，图标与文字间距 3dp，图标与文字作为一列在胶囊内垂直居中。
 * 调用方负责整体对齐（如 `Modifier.align(Alignment.BottomCenter)`），组件自身不画底部渐变遮罩。
 *
 * 容器是**一个整体胶囊**：选项之间无间隙、等宽平铺，选中项在容器内侧内缩
 * [ActionRowIndicatorInset]（4dp）画 `onPrimaryContainer` 胶囊底、图标与文字转 `primary`。
 * 普通 / 玻璃 / 磨砂三种材质下选中表现一致，不因材质切换成整胶囊蓝染色；外层胶囊材质随
 * [hazeState] 走 `glassSurface` 三态（玻璃 / 磨砂固定用导航栏未选中白玻璃染色
 * [NavIdleTintAlpha]，普通材质为 `surface` 实心白底）。采样源由调用方标记，本组件必须在
 * 采样节点之外（与 [BottomNavBar] 同口径）。
 *
 * 单选且无状态：[selectedIndex] 是 [items] 的下标，越界（含 -1）表示无选中项；点击任一
 * 选项（含已选中项）都把下标抛回 [onItemSelected]，由宿主决定更新或取消选中。无长按。
 *
 * 按压 / 选中反馈参考 miuix `GlassNavigationBar`：整条动作行共用一层 `onPrimaryContainer`
 * 胶囊底（选项本身不放大）。选中项常驻显示；按下时胶囊底以欠阻尼弹簧吸附到手指所在项槽位，
 * 前缘（运动方向一侧）比后缘快半拍，移动中胶囊被拉长、落位带轻微过冲（Q弹）；按住不松手在
 * 选项间滑动时同样按项吸附（不跟手逐像素移动），松手在落点项执行 [onItemSelected]（滑出
 * 动作行只清胶囊底、不触发），原地松手仍由选项自身点击处理。按压期间胶囊底加深染色、手指
 * 所在项内容降到 [PressedContentAlpha]，松手弹回（胶囊底不按压缩放）；无选中项时胶囊底仅
 * 按压期间出现（从 [IndicatorHiddenScale] 放大淡入，松手收回）。
 * 语义为 `selectableGroup` + `Role.Tab` + `selected`。
 *
 * 禁点项（[ActionRowItem.enabled] = false）：图标与文字固定 [DisabledContentAlpha]（30%）
 * 不透明度（状态切换时按 [Motion.FastMillis] 补间），不响应点击（selectable 置 disabled），
 * 胶囊底不落在禁点项上——从禁点项起手不亮胶囊底、不接管跨项拖动；拖动途中滑过禁点项时
 * 与滑出动作行同处理（清胶囊底、松手不触发），滑回可用项后恢复吸附。
 *
 * 指尖液态（与弹出菜单同源）：按住鼓起、拖动时整条胶囊沿拖动方向轻微拉伸并跟手偏移
 * （`tanh` 阻尼、渐近上限 ≤ 1.07 / ≤ 20dp）、玻璃边光指向指尖、指尖处亮起加色光斑，
 * 松手带过冲弹回（形变上限与回弹由 `liquidDeform` / 当前软硬档收住）。三材质共用，
 * 不按材质门控（边光仅玻璃 / 磨砂，普通材质只有光斑）；手势挂在胶囊内容区，只观察
 * 不消费——选项点按、跨项拖动吸附均不受影响。
 */
@Composable
public fun ActionRow(
    items: List<ActionRowItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    val pillShape = PillShape
    // 指尖液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹；无选项时不驱动
    // （与下方手势早退同口径）
    val liquid = rememberLiquidGlassState(enabled = items.isNotEmpty())
    // 三个 lambda 只在绘制阶段读状态（不重组）；remember 钉住实例，避免每次重组新建
    // lambda 让 glassHighlights 的参数变化、白白失效一次绘制缓存
    val lightOrigin = remember(liquid) { { liquid.light } }
    val spotStrength = remember(liquid) { { liquid.pressProgress } }
    val spotSpread = remember(liquid) { { liquid.spotSpread } }
    // 整条胶囊玻璃 / 磨砂固定走导航栏未选中白玻璃染色档（选中态由内层 primaryContainer
    // 胶囊表达，不随选中改整胶囊蓝染色）；普通材质下 glassSurface 忽略 tint，走实心 surface
    val surfaceTint = MaterialTheme.colorScheme.surface.copy(alpha = NavIdleTintAlpha)
    val density = LocalDensity.current
    val itemWidthPx = with(density) { ActionRowItemWidth.toPx() }
    val indicatorInsetPx = with(density) { ActionRowIndicatorInset.toPx() }
    // 当前按压 / 拖动中的选项下标：-1 = 无。按下即亮胶囊底，不松手横向滑动时跟手移动，
    // 松手清空（回到宿主选中项或收回）
    var pressedIndex by remember { mutableIntStateOf(-1) }
    var dragging by remember { mutableStateOf(false) }
    val latestOnItemSelected = rememberUpdatedState(onItemSelected)
    val latestSelectedIndex = rememberUpdatedState(selectedIndex)
    // 手势块只在 items.size 变化时重启：禁点态逐项动态变化（如宿主随选中集切换），
    // 跨项拖动里读最新一份，不重启手势
    val latestItems = rememberUpdatedState(items)
    val pressed = pressedIndex >= 0
    val indicatorVisible = pressed || selectedIndex in items.indices
    // 指示器左右边缘（选项内容坐标系像素）：分别走前缘 / 后缘弹簧，移动时前缘先到、后缘
    // 慢半拍把胶囊拉长，落位带轻微过冲（参考 miuix GlassNavigationBar）
    val initialIndex = selectedIndex.takeIf { it in items.indices } ?: 0
    val indicatorLeft = remember { Animatable(initialIndex * itemWidthPx) }
    val indicatorRight = remember { Animatable((initialIndex + 1) * itemWidthPx) }
    // 指示器显隐：选中项常驻，无选中项时仅按压期间显示
    val indicatorAlpha = remember { Animatable(if (selectedIndex in items.indices) 1f else 0f) }
    val scope = rememberCoroutineScope()

    fun animateIndicator(
        newLeft: Float,
        newRight: Float,
        leftSpring: SpringSpec<Float> = edgeSpring(newLeft <= indicatorLeft.value),
        rightSpring: SpringSpec<Float> = edgeSpring(newLeft > indicatorLeft.value),
    ) {
        if (indicatorLeft.targetValue == newLeft && indicatorRight.targetValue == newRight) return
        // 共享弹簧：目标变化时从当前速度继续
        scope.launch { indicatorLeft.animateTo(newLeft, leftSpring) }
        scope.launch { indicatorRight.animateTo(newRight, rightSpring) }
    }

    // 隐藏状态下直接落位（不在淡入时横穿整条动作行），可见时交给弹簧滑过去；
    // 落位与动画都排在同一 scope 上，按调用顺序执行、不会互相插队
    fun placeIndicator(newLeft: Float, newRight: Float) {
        if (indicatorAlpha.value <= 0f) {
            scope.launch {
                indicatorLeft.snapTo(newLeft)
                indicatorRight.snapTo(newRight)
            }
        } else {
            animateIndicator(newLeft, newRight)
        }
    }

    // 选中项落位：松手提交 / 外部改选中后，从当前位置与速度弹回目标槽位
    LaunchedEffect(selectedIndex, dragging, items.size, itemWidthPx) {
        if (dragging) return@LaunchedEffect
        val target = selectedIndex.takeIf { it in items.indices } ?: return@LaunchedEffect
        val targetLeft = target * itemWidthPx
        placeIndicator(targetLeft, targetLeft + itemWidthPx)
    }
    // 显隐淡入淡出
    LaunchedEffect(indicatorVisible) {
        indicatorAlpha.animateTo(
            targetValue = if (indicatorVisible) 1f else 0f,
            animationSpec = tween(
                durationMillis = Motion.FastMillis,
                easing = Motion.Decelerate,
            ),
        )
    }

    // 按压动画（参考 miuix）：按下加深染色、松手弹回，不做按压缩放（缩放只服务显隐）；
    // 状态只在绘制期读取，不逐帧重组
    val restingColor = MaterialTheme.colorScheme.onPrimaryContainer
    val pressedColor = restingColor.copy(
        alpha = (restingColor.alpha + PressedTintAlphaDelta).coerceAtMost(1f),
    )
    val indicatorScale = animateFloatAsState(
        targetValue = if (indicatorVisible) 1f else IndicatorHiddenScale,
        animationSpec = tween(
            durationMillis = Motion.FastMillis,
            easing = Motion.Decelerate,
        ),
        label = "actionRowIndicatorScale",
    )
    val indicatorFill = animateColorAsState(
        targetValue = if (pressed) pressedColor else restingColor,
        animationSpec = if (pressed) Motion.ActionRowPressEnter else Motion.ActionRowPressExit,
        label = "actionRowIndicatorFill",
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(
                LocalNavigationBarHeight.current + PillBottomOffset + ActionRowHeight,
            ),
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(LocalNavigationBarInsets.current)
                .padding(bottom = PillBottomOffset)
                .height(ActionRowHeight)
                // 液态变形层：在高度约束之内、底材 / 指示器 / 选项之外，整条胶囊（含投影）
                // 一起变形；图层尺寸即胶囊尺寸，手势坐标与图层同源，contentOffset 为零
                // （锚点 = 按下点，绕指尖变形）
                .liquidGlassLayer(liquid, enabled = items.isNotEmpty())
                // 指尖液态手势：挂在胶囊内容区，只观察不消费——选项点按、跨项拖动吸附照常；
                // 整个按住期间都跟手（含跨项拖动），只有真正抬起才走回弹
                .liquidGlassGesture(liquid, enabled = items.isNotEmpty()),
        ) {
            // 整条胶囊底材：单独一层承载投影与三态材质（玻璃 / 磨砂的 clip 只裁底材自身，
            // 不裁内部选项的按压放大）；白底必须不透明，避免投影从半透明底透上来
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        shape = pillShape
                        clip = true
                        shadowElevation = 45.dp.toPx()
                        spotShadowColor = Color.Black.copy(alpha = 0.3f)
                    }
                    .glassSurface(
                        containerColor = MaterialTheme.colorScheme.surface,
                        state = hazeState,
                        tint = surfaceTint,
                        shape = pillShape,
                        // 指尖光斑 / 边光指向 / 松手扩散：绘制期读状态，不重组
                        lightOrigin = lightOrigin,
                        spotStrength = spotStrength,
                        spotSpread = spotSpread,
                    ),
            )
            // 共享按压 / 选中胶囊底：三材质共用一层，画在选项内容之下；左右与宽度按左右边缘
            // 实时布局，边缘越界在绘制前逐帧钳回动作行内容范围（弹簧本体继续跑，保证回弹）
            if (items.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .padding(vertical = ActionRowIndicatorInset)
                        .layout { measurable, constraints ->
                            val bounds = indicatorBounds(
                                left = indicatorLeft.value,
                                right = indicatorRight.value,
                                contentWidth = items.size * itemWidthPx,
                            )
                            val start = (indicatorInsetPx + bounds.x).roundToInt()
                            val width = (bounds.y - bounds.x).roundToInt().coerceAtLeast(0)
                            val placeable = measurable.measure(
                                constraints.copy(minWidth = width, maxWidth = width),
                            )
                            layout(constraints.maxWidth, placeable.height) {
                                placeable.place(IntOffset(start, 0))
                            }
                        }
                        .graphicsLayer {
                            val scale = indicatorScale.value
                            scaleX = scale
                            scaleY = scale
                            alpha = indicatorAlpha.value
                        }
                        .clip(pillShape)
                        .drawBehind { drawRect(indicatorFill.value) },
                )
            }
            // 选项行：固定宽度平铺无间隙；左右内缩 ActionRowIndicatorInset，首尾选中项的胶囊底
            // 与整条胶囊保持 4dp 边距
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = ActionRowIndicatorInset)
                    .selectableGroup()
                    // 按住跨项吸附（参考 miuix GlassNavigationBar）：按下只观察不消费（原地松手
                    // 仍走选项自己的 selectable），跨到新项后接管、在 Initial pass 消费 move
                    // （挡住滚动并取消起始项点击），胶囊底以弹簧吸附到手指所在项槽位，松手在
                    // 落点项执行；滑出动作行只清胶囊底、不触发，滑回继续吸附。禁点项不参与：
                    // 从禁点项起手不接管，滑动经过禁点项时同滑出处理（清胶囊底、松手不触发）
                    .pointerInput(items.size, itemWidthPx) {
                        val count = items.size
                        val slotWidth = ActionRowItemWidth.toPx()
                        fun indexAt(x: Float): Int =
                            (x / slotWidth).toInt().coerceIn(0, count - 1)
                        fun isEnabled(index: Int): Boolean =
                            latestItems.value.getOrNull(index)?.enabled == true

                        fun settleToSelection() {
                            val selected = latestSelectedIndex.value
                            if (selected in 0 until count) {
                                val slotLeft = selected * slotWidth
                                placeIndicator(slotLeft, slotLeft + slotWidth)
                            }
                        }

                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            if (count == 0) return@awaitEachGesture
                            var selectionX = down.position.x
                            val start = indexAt(selectionX)
                            // 从禁点项起手：不接管按压（不亮胶囊底、不进入跨项吸附）
                            if (!isEnabled(start)) return@awaitEachGesture
                            var current = start
                            var activated = false
                            var inside = true
                            pressedIndex = current
                            dragging = true
                            val pressedLeft = current * slotWidth
                            placeIndicator(pressedLeft, pressedLeft + slotWidth)
                            try {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    if (change.isConsumed) break
                                    // 多点触控：结束跟踪，不把胶囊底交给后来的手指
                                    if (event.changes.count { it.pressed } > 1) break
                                    if (!change.pressed) {
                                        // 松手：接管过才在落点项执行；原地松手由 selectable 负责
                                        if (change.changedToUp() && activated && inside) {
                                            selectionX += change.position.x - change.previousPosition.x
                                            val released = indexAt(selectionX)
                                            if (isEnabled(released)) {
                                                val slotLeft = released * slotWidth
                                                animateIndicator(slotLeft, slotLeft + slotWidth)
                                                latestOnItemSelected.value(released)
                                                change.consume()
                                            }
                                        }
                                        break
                                    }
                                    selectionX += change.position.x - change.previousPosition.x
                                    val pointerInside = change.position.x in 0f..size.width.toFloat() &&
                                        change.position.y in 0f..size.height.toFloat()
                                    val hovered = if (pointerInside) indexAt(selectionX) else -1
                                    // 滑出动作行或滑到禁点项：只清胶囊底（回到选中项或收回），不触发
                                    if (!pointerInside || !isEnabled(hovered)) {
                                        if (inside) {
                                            inside = false
                                            pressedIndex = -1
                                            settleToSelection()
                                        }
                                        if (activated) change.consume()
                                        continue
                                    }
                                    if (!inside) {
                                        // 滑回动作行：胶囊底吸附回手指所在项
                                        inside = true
                                        current = hovered
                                        pressedIndex = hovered
                                        val slotLeft = hovered * slotWidth
                                        animateIndicator(slotLeft, slotLeft + slotWidth)
                                        if (activated) change.consume()
                                        continue
                                    }
                                    if (hovered != current) {
                                        // 跨项：吸附到落点项槽位，前缘快、后缘慢拉出 Q弹
                                        current = hovered
                                        activated = true
                                        pressedIndex = hovered
                                        val slotLeft = hovered * slotWidth
                                        animateIndicator(slotLeft, slotLeft + slotWidth)
                                    }
                                    if (activated) change.consume()
                                }
                            } finally {
                                pressedIndex = -1
                                dragging = false
                            }
                        }
                    },
            ) {
                items.forEachIndexed { index, item ->
                    ActionRowOption(
                        item = item,
                        selected = index == selectedIndex,
                        pressed = index == pressedIndex,
                        onClick = { onItemSelected(index) },
                        modifier = Modifier
                            .width(ActionRowItemWidth)
                            .fillMaxHeight(),
                    )
                }
            }
        }
    }
}

@Composable
private fun ActionRowOption(
    item: ActionRowItem,
    selected: Boolean,
    pressed: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor =
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    // 按压动画：手指所在项内容降到 PressedContentAlpha（参考 miuix 的 PressedAlpha），
    // 松手回满；禁点项固定降到 DisabledContentAlpha（图标与文字 30% 不透明度，状态切换
    // 时补间）；在绘制期读取，不逐帧重组
    val contentAlpha = animateFloatAsState(
        targetValue = when {
            !item.enabled -> DisabledContentAlpha
            pressed -> PressedContentAlpha
            else -> 1f
        },
        animationSpec = tween(
            durationMillis = Motion.FastMillis,
            easing = Motion.Standard,
        ),
        label = "actionRowOptionPressAlpha",
    )
    // 涟漪由共享胶囊底按压反馈取代，不挂 Indication；按压源只喂 selectable 自身
    val pressInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = pressInteraction,
            indication = null,
            enabled = item.enabled,
            role = Role.Tab,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        // 内容列：图标 25dp + 间距 3dp + navLabel 标签，不加不对称留白，
        // 由外层 Box(contentAlignment = Center) 在胶囊内整体垂直居中
        Column(
            modifier = Modifier
                .graphicsLayer { alpha = contentAlpha.value }
                .padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(25.dp),
            )
            Spacer(Modifier.height(3.dp))
            Text(
                text = item.label,
                style = FreshTextTokens.navLabel,
                color = contentColor,
                modifier = Modifier.offset(y = (-0.5).dp),
            )
        }
    }
}

/** 前缘（运动方向那一侧）用更快的弹簧，后缘慢半拍，胶囊移动时被拉长再收拢（Q弹）。 */
private fun edgeSpring(leading: Boolean): SpringSpec<Float> =
    if (leading) Motion.ActionRowIndicatorLead else Motion.ActionRowIndicatorTrail

/** 把指示器左右边缘逐帧钳回动作行内容范围；返回 (start, end)，用 [Offset] 的 x / y 承载。 */
private fun indicatorBounds(left: Float, right: Float, contentWidth: Float): Offset {
    val start = left.coerceIn(0f, contentWidth)
    return Offset(start, right.coerceIn(start, contentWidth))
}
