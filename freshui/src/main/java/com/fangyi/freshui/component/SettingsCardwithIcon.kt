package com.fangyi.freshui.component

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.BlurText
import com.fangyi.freshui.motion.PressShade
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.theme.RowCardPaddingHorizontal
import com.fangyi.freshui.theme.RowCardPaddingVertical
import com.fangyi.freshui.theme.SettingsCardShape
import com.fangyi.freshui.theme.SheetFieldHeight
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.theme.isDarkTheme

/**
 * 带图标设置卡条目：导航行（左侧图标 + label + 主题色箭头），
 * 可带右侧 primary 色当前值与灰色描述文字（自动换行、行卡随之长高）。
 *
 * [trailingIcon] 覆盖尾部指示图标（null = 默认主题色右箭头）：选择行传
 * [FreshIcons.ChevronUpDown]（上下箭头，同 [SettingsCardItem.Select] 行尾规格），
 * 提示「点行弹菜单」而非「进入下一层」。
 *
 * [onLongClick] 可选长按回调（带该行窗口坐标，供调用方锚定上下文菜单）；null = 只支持单击。
 */
@Immutable
data class SettingsCardwithIconItem(
    val icon: ImageVector,
    val label: String,
    val description: String? = null,
    val value: String? = null,
    val trailingIcon: ImageVector? = null,
    val onLongClick: ((Rect) -> Unit)? = null,
    val onClick: () -> Unit,
)

/**
 * 带图标设置卡片：[SettingsCard] 导航行加行首图标的变体，卡体与整卡行高均摊逻辑一致——
 * 白底（surface）+ [SettingsCardShape] 连续曲率圆角，内含一至多行 [SettingsCardwithIconItem]。
 * [rowSpacing] = 0（默认）时行与行无缝堆叠，整行按压反馈（放大 + 提亮）铺满行宽、溢出被
 * 卡片圆角裁剪（对齐设计稿「点击反馈」）；需要行间留白时传正值（间隙不可点，四周边距不受影响）。
 * [rowMinHeight] 为行高下限（默认 [SheetFieldHeight]）：多行内容卡要收紧行距时传小值，
 * 行高回落为自然高（上下内距 14×2 + 内容高），只影响传入该参数的卡片。
 * [contentVerticalPadding] 为卡内首行之前 / 末行之后的额外留白（默认 0）。
 *
 * 规格（对齐 [SettingsCard]）：
 * - 字体：label 走 fieldLabel（16sp SemiBold onSurface），描述走 fieldPlaceholder
 *   （14sp/20sp 行高 Normal secondaryText），行值走 fieldValue；
 * - 图标：24dp onSurface（随深浅色模式），与文字间距 12dp；
 * - 动效：行值改写时走 [BlurText] 交叉模糊（同 [SettingsCard]），右缘钉住（textAlign End）、
 *   过渡期宽度只向左让位，尾部图标不漂；首帧只算「出现」不播动效，API 31 以下直接换字；
 * - 间距：行高下限 [rowMinHeight]（默认 60dp = [SheetFieldHeight]）判在**整卡**而非单行，
 *   整卡内容不足时差额均摊给各行撑高（单行卡与旧「行高 min 60」规格渲染一致）；行内
 *   左右 16，内距画在交互区**内侧**；
 * - 颜色只取四处主题色：surface（卡底）、onSurface（label/图标）、primary（箭头/行值，
 *   值经 fieldValue 角色）、freshColors.secondaryText（描述），深浅模式自动适配。
 */
@Composable
fun SettingsCardwithIcon(
    items: List<SettingsCardwithIconItem>,
    modifier: Modifier = Modifier,
    // 行与行之间的额外间距：默认 0 = 无缝堆叠（各行点区相接），> 0 = 行间留白
    rowSpacing: Dp = 0.dp,
    // 行高下限：默认 60dp（对齐 SheetTextField）；多行卡收紧行距时传小值，
    // 行高回落为自然高（上下内距 14×2 + 内容），不传则其余卡片渲染不变
    rowMinHeight: Dp = SheetFieldHeight,
    // 卡内内容的上下内距：首行之前与末行之后各留一份（默认 0，卡外四周不受影响）
    contentVerticalPadding: Dp = 0.dp,
) {
    // 行高下限判在整卡而非单行：先按内容自然高度测各行，整卡不足 [rowMinHeight]
    // 时把差额均摊给各行撑高——行变高后按压反馈仍铺满整卡、内容仍居中，单行卡与旧的
    // 「行高 min 60dp」规格渲染一致；内容超出下限后各行保持自然高度
    Layout(
        content = {
            items.forEach { item ->
                SettingsCardwithIconRow(item)
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(MaterialTheme.colorScheme.surface),
    ) { measurables, constraints ->
        val spacingPx = rowSpacing.roundToPx()
        val minHeightPx = rowMinHeight.roundToPx()
        val insetPx = contentVerticalPadding.roundToPx()
        // 同一个 Measurable 一次布局只允许 measure() 一次：各行自然高度先用 intrinsic 查询
        // （不产生正式测量），再带着算好的下限一次性正式测量
        val width = constraints.maxWidth
        val naturals = measurables.map { it.minIntrinsicHeight(width) }
        val contentHeight = naturals.sum() + spacingPx * (naturals.size - 1).coerceAtLeast(0) +
            insetPx * 2
        // 空卡片不兜底；已达下限或超出的卡片各行维持自然高度
        val cardHeight = if (naturals.isEmpty()) 0 else
            contentHeight.coerceAtLeast(minHeightPx).coerceAtMost(constraints.maxHeight)
        // 整卡不足下限时把差额均摊给各行（余数按行序 +1px 补齐），行高 = max(自然高, 均摊份额)；
        // 行被撑高后按压反馈仍铺满整卡、内容仍居中，单行卡与旧「行高 min 60dp」规格渲染一致
        val extra = cardHeight - contentHeight
        val placeables = measurables.mapIndexed { index, measurable ->
            val share = if (extra > 0) {
                extra / measurables.size + if (index < extra % measurables.size) 1 else 0
            } else 0
            // 自然高可能超过父级给的最大高（如预览页面底部剩余空间不足），min 不得越过 max
            measurable.measure(
                constraints.copy(minHeight = (naturals[index] + share).coerceAtMost(constraints.maxHeight)),
            )
        }
        layout(width, cardHeight) {
            var y = insetPx
            placeables.forEach { placeable ->
                placeable.place(0, y)
                y += placeable.height + spacingPx
            }
        }
    }
}

/**
 * 单行渲染：padding 在按压反馈内侧，放大提亮铺满整行宽。行高随内容，
 * 不再自行兜底 60dp——下限由 [SettingsCardwithIcon] 判在整卡上。
 *
 * 未传 [SettingsCardwithIconItem.onLongClick] 时走单一点击的 [pressClickable]（既有行为不变）；
 * 传入时改用 [pressFeedback] + [combinedClickable] 手动配对，并在 [onGloballyPositioned] 里
 * 记录行窗口坐标，作为长按上下文菜单的锚点（同 DayImageGrid 的图片长按菜单）。
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SettingsCardwithIconRow(item: SettingsCardwithIconItem) {
    // 浅色模式下白底行加色白提亮无感（白色无法更亮），改用微微压暗表达按压；深色模式仍提亮
    val rowShade = if (MaterialTheme.isDarkTheme) PressShade.Brighten else PressShade.Darken
    val longClick = item.onLongClick
    val press = remember { MutableInteractionSource() }
    val bounds = remember { SettingsRowBoundsHolder() }
    val interactionModifier = if (longClick != null) {
        Modifier
            .onGloballyPositioned { bounds.value = it.boundsInWindow() }
            .pressFeedback(press, RectangleShape, shade = rowShade)
            .combinedClickable(
                interactionSource = press,
                indication = null,
                onClick = item.onClick,
                onLongClick = { longClick(bounds.value) },
            )
    } else {
        Modifier.pressClickable(RectangleShape, shade = rowShade, onClick = item.onClick)
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(interactionModifier)
            .padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = item.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(24.dp),
        )
        Spacer(Modifier.width(12.dp))
        SettingsRowText(label = item.label, description = item.description, modifier = Modifier.weight(1f))
        val value = item.value
        if (value != null) {
            // 值改写时交叉模糊（旧字模糊淡出、新字从模糊中聚焦）。右缘钉住（End 对齐）：
            // 过渡态容器取新旧较宽者，但宽度只向左让位，文字右缘与尾部图标全程不动
            BlurText(text = value, textAlign = TextAlign.End) { text, textModifier ->
                Text(
                    text = text,
                    modifier = textModifier,
                    style = MaterialTheme.freshTextStyles.fieldValue,
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        if (item.trailingIcon != null) {
            Icon(
                imageVector = item.trailingIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
        } else {
            Chevron()
        }
    }
}

/**
 * 行窗口坐标（长按弹菜单的锚点）：普通字段而非 Compose state——在
 * [onGloballyPositioned] 里写入不会像 state 那样让布局阶段触发重组（同 DayImageGrid）。
 */
private class SettingsRowBoundsHolder {
    var value: Rect = Rect.Zero
}
