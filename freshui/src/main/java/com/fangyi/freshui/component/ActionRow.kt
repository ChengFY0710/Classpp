package com.fangyi.freshui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.PillShape
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 底部动作行的一项：纯展示数据，图标走 `FreshIcons`，文案由宿主经 `stringResource` 解析
 * （库不持有业务文案）。
 */
public data class ActionRowItem(
    val icon: ImageVector,
    val label: String,
)

/** 动作行胶囊高度：56dp（与导航胶囊同高），距底部仍与导航栏一致。 */
private val ActionRowHeight: Dp = 56.dp

/** 单个选项胶囊固定宽度：80dp。 */
private val ActionRowItemWidth: Dp = 80.dp

/** 胶囊底与容器四周的内缩：4dp。 */
private val ActionRowIndicatorInset: Dp = 4.dp

/** 选中胶囊底出现动画的起始缩放：从该尺寸放大至原大小（1.0），不越过原大小。 */
private const val IndicatorEnterScale = 0.85f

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
 * 按压反馈为独立设计：选项本身不再按压放大，按下时该选项的 `onPrimaryContainer` 胶囊底从
 * [IndicatorEnterScale] 放大出现至原大小（缩放 + 淡入，`Motion.FastMillis` / `Motion.Decelerate`，
 * 不越过原大小），松手未选中则等放大播完再收回，选中项常驻显示；语义为 `selectableGroup` +
 * `Role.Tab` + `selected`。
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
    // 整条胶囊玻璃 / 磨砂固定走导航栏未选中白玻璃染色档（选中态由内层 primaryContainer
    // 胶囊表达，不随选中改整胶囊蓝染色）；普通材质下 glassSurface 忽略 tint，走实心 surface
    val surfaceTint = MaterialTheme.colorScheme.surface.copy(alpha = NavIdleTintAlpha)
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
                .height(ActionRowHeight),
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
                    ),
            )
            // 选项行：固定宽度平铺无间隙；左右内缩 ActionRowIndicatorInset，首尾选中项的胶囊底
            // 与整条胶囊保持 4dp 边距
            Row(
                modifier = Modifier
                    .fillMaxHeight()
                    .padding(horizontal = ActionRowIndicatorInset)
                    .selectableGroup(),
            ) {
                items.forEachIndexed { index, item ->
                    ActionRowOption(
                        item = item,
                        selected = index == selectedIndex,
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
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor =
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    // 三材质共用同一胶囊形状：kyant Capsule
    val pillShape = PillShape
    // 按压态的唯一来源：胶囊底动画与 selectable 共用（涟漪由按压反馈取代，不挂 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    // 胶囊底出现进度：0 = 隐藏（缩小 + 透明），1 = 原大小 + 不透明。
    // 按压反馈：按下从 IndicatorEnterScale 放大出现至原大小；松手未选中时等放大播完再收回；
    // 选中态（宿主 selectedIndex）常驻显示（选项本身不放大）
    val indicator = remember { Animatable(if (selected) 1f else 0f) }
    val currentSelected by rememberUpdatedState(selected)
    LaunchedEffect(pressInteraction) {
        var pressJob: Job? = null
        var exitJob: Job? = null
        pressInteraction.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> {
                    exitJob?.cancel()
                    pressJob?.cancel()
                    pressJob = launch {
                        indicator.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(
                                durationMillis = Motion.FastMillis,
                                easing = Motion.Decelerate,
                            ),
                        )
                    }
                }
                is PressInteraction.Release -> {
                    exitJob?.cancel()
                    val pressAnim = pressJob
                    exitJob = launch {
                        // 不打断放大：先等胶囊底放大到原大小，未选中再收回
                        pressAnim?.join()
                        if (!currentSelected) {
                            indicator.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = Motion.FastMillis,
                                    easing = Motion.Decelerate,
                                ),
                            )
                        }
                    }
                }
                is PressInteraction.Cancel -> {
                    pressJob?.cancel()
                    exitJob?.cancel()
                    exitJob = launch {
                        if (!currentSelected) {
                            indicator.animateTo(
                                targetValue = 0f,
                                animationSpec = tween(
                                    durationMillis = Motion.FastMillis,
                                    easing = Motion.Decelerate,
                                ),
                            )
                        }
                    }
                }
                else -> Unit
            }
        }
    }
    // 选中态变化（宿主更新 selectedIndex / 初始选中）：同步胶囊底显隐
    LaunchedEffect(selected) {
        indicator.animateTo(
            targetValue = if (selected) 1f else 0f,
            animationSpec = tween(
                durationMillis = Motion.FastMillis,
                easing = Motion.Decelerate,
            ),
        )
    }
    Box(
        modifier = modifier.selectable(
            selected = selected,
            interactionSource = pressInteraction,
            indication = null,
            role = Role.Tab,
            onClick = onClick,
        ),
        contentAlignment = Alignment.Center,
    ) {
        // 按压 / 选中胶囊底：三材质共用，在容器内侧内缩 ActionRowIndicatorInset 画
        // onPrimaryContainer 胶囊底；左右内缩由选项行承担，此处只做上下内缩
        Box(
            Modifier
                .matchParentSize()
                .padding(vertical = ActionRowIndicatorInset)
                .graphicsLayer {
                    val progress = indicator.value
                    val scale = IndicatorEnterScale + (1f - IndicatorEnterScale) * progress
                    scaleX = scale
                    scaleY = scale
                    alpha = progress
                }
                .background(
                    MaterialTheme.colorScheme.onPrimaryContainer,
                    pillShape,
                ),
        )
        // 内容列：图标 25dp + 间距 3dp + navLabel 标签，不加不对称留白，
        // 由外层 Box(contentAlignment = Center) 在胶囊内整体垂直居中
        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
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
