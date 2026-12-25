package com.fangyi.freshui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.PillShape
import dev.chrisbanes.haze.HazeState

/**
 * 底部动作行的一项：纯展示数据，图标走 `FreshIcons`，文案由宿主经 `stringResource` 解析
 * （库不持有业务文案）。
 */
public data class ActionRowItem(
    val icon: ImageVector,
    val label: String,
)

/**
 * 底部固定悬浮动作行：一行等宽胶囊选项（图标在上、标签在下），几何 / 材质 / 阴影与
 * [BottomNavBar] 胶囊一致——距屏幕底部与导航栏一致（导航栏 inset + [PillBottomOffset]）、
 * 胶囊高度 [PillHeight]、总高 `LocalNavigationBarHeight + NavReserve`、形状 [PillShape]、
 * 阴影同导航胶囊（45dp 投影 + 黑色 30% spotShadowColor）。调用方负责整体对齐
 * （如 `Modifier.align(Alignment.BottomCenter)`），组件自身不画底部渐变遮罩。
 *
 * 单选且无状态：[selectedIndex] 是 [items] 的下标，越界（含 -1）表示无选中项；点击任一
 * 选项（含已选中项）都把下标抛回 [onItemSelected]，由宿主决定更新或取消选中。无长按。
 *
 * 选中态在普通 / 玻璃 / 磨砂三种材质下表现一致：选中项在胶囊内侧内缩 [PillIndicatorInset]
 * 画 `primaryContainer` 蓝底、图标与文字转 `primary`，不因材质切换成整胶囊蓝染色；外层胶囊
 * 材质随 [hazeState] 走 `glassSurface` 三态（玻璃 / 磨砂固定用导航栏未选中白玻璃染色
 * [NavIdleTintAlpha]，普通材质为 `surface` 实心白底）。采样源由调用方标记，本组件必须在
 * 采样节点之外（与 [BottomNavBar] 同口径）。
 *
 * 按压反馈三材质共用 `glassPressFeedback`：Q 弹按压放大 1.15 + 沿轮廓提亮 + 指尖光斑，
 * 与导航胶囊同源。语义为 `selectableGroup` + `Role.Tab` + `selected`。
 */
@Composable
public fun ActionRow(
    items: List<ActionRowItem>,
    selectedIndex: Int,
    onItemSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(
                LocalNavigationBarHeight.current + NavReserve,
            ),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = PillHorizontalPadding)
                .windowInsetsPadding(LocalNavigationBarInsets.current)
                .padding(bottom = PillBottomOffset)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(PillSpacing),
        ) {
            items.forEachIndexed { index, item ->
                ActionRowPill(
                    item = item,
                    selected = index == selectedIndex,
                    hazeState = hazeState,
                    onClick = { onItemSelected(index) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun ActionRowPill(
    item: ActionRowItem,
    selected: Boolean,
    hazeState: HazeState?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val contentColor =
        if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurface
        }
    // 外层胶囊玻璃 / 磨砂固定走导航栏未选中白玻璃染色档（选中态由内层 primaryContainer
    // 胶囊表达，不随选中改整胶囊蓝染色）；普通材质下 glassSurface 忽略 tint，走实心 surface
    val surfaceTint = MaterialTheme.colorScheme.surface.copy(alpha = NavIdleTintAlpha)
    // 按压态的唯一来源：pressFeedback 与 selectable 共用（涟漪由按压反馈取代，不挂 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    // 三材质共用同一胶囊形状：kyant Capsule
    val pillShape = PillShape
    // 液态：按住时指尖亮起光斑、松手扩散（胶囊只上光斑，不做形变）。三材质共用
    val liquid = rememberLiquidGlassState()
    Box(
        modifier = modifier
            .height(PillHeight)
            // 按压反馈：三材质共用 Q 弹按压放大 + 沿轮廓提亮，倍率与导航胶囊一致（1.15）
            .glassPressFeedback(
                interactionSource = pressInteraction,
                shape = pillShape,
                pressedScale = 1.15f,
                liquid = liquid,
            )
            .graphicsLayer {
                shape = pillShape
                clip = true
                shadowElevation = 45.dp.toPx()
                spotShadowColor = Color.Black.copy(alpha = 0.3f)
            }
            // 三态材质底材：普通实心 surface、磨砂 / 玻璃走 Haze + 同款染色；白底必须不透明
            .glassSurface(
                containerColor = MaterialTheme.colorScheme.surface,
                state = hazeState,
                tint = surfaceTint,
                shape = pillShape,
                lightOrigin = { liquid.light },
                spotStrength = { liquid.pressProgress },
                spotSpread = { liquid.spotSpread },
            )
            .selectable(
                selected = selected,
                interactionSource = pressInteraction,
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 选中指示器：三材质共用，浮在白胶囊内侧，四周内缩 PillIndicatorInset（同导航栏普通材质蓝底）
        if (selected) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(PillIndicatorInset)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        pillShape,
                    ),
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(5.dp))
            Icon(
                imageVector = item.icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = item.label,
                style = FreshTextTokens.navLabel,
                color = contentColor,
                modifier = Modifier.offset(y = - 1.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}
