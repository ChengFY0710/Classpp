package com.fangyi.freshui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.Expandable
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.rememberPressProgress
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.R

/** 行选择卡的白卡内距（6dp，对齐设计稿的紧凑行）：提为常量，避免每次组合新建实例 */
private val RowChoiceCardContentPadding = PaddingValues(6.dp)

/** 按压时选项内容的放大倍率：只放大文字（勾 + 文字内容组），不做整格缩放与白底提亮 */
private const val RowChoicePressScale = 1.08f

/** 对勾图标尺寸（槽位固定宽 24dp = 勾 18dp + 间距 6dp） */
private val RowChoiceIconSize: Dp = 18.dp
private val RowChoiceIconSlot: Dp = 24.dp

/** 勾/文字随出现进度的半步平移量（槽位让出的一半宽度） */
private val RowChoiceIconSlotShift: Dp = 12.dp

/**
 * 行选择卡片：白卡片内一行均分的选项（如 全选 / 单周 / 双周）。
 *
 * 选中态 = 浅蓝胶囊 + 蓝色勾 + 蓝字；未选中 = 黑字。[selectedIndex] 为 null 表示
 * 「无匹配项不高亮」（如周数为自定义组合时）。
 *
 * [expandContent] 可选：画在选项行下方的展开内容（如「时段」选中后的
 * [TimeRangeSlider]），内距由内容自理；显示/收起由调用方按选中态决定（传 null 即
 * 收起），高度动画复用 motion 层 [Expandable]——展开/收起时行块实时改变上报高度，
 * 卡片下方的兄弟内容逐帧让位。收起当帧插槽已被调用方置空，组件记住上一份内容把
 * 画面撑到退场动画缩完（AnimatedVisibility 结束即把内容移出组合，快照随之失效）。
 *
 * 选中动效（所有过渡同走 Motion.FastMillis 先快后慢，与 SheetTextField 描边、周数方格渐变同一节奏）：
 * - 浅蓝胶囊是一整块滑动层：换选时从旧位**平移**到新位，取消选中时原地淡出；
 * - 对勾随选中缩放出现/消失，占位宽度同步伸缩、推动文字平移；
 * - 文字颜色随选中渐变。
 *
 * 按压反馈：按下选项只放大其内容（勾 + 文字，[RowChoicePressScale]），不做整格缩放与
 * 白底提亮；节奏沿用 [rememberPressProgress]（与全局按压反馈同一套上行/回弹）。
 */
@Composable
fun RowChoiceCard(
    options: List<String>,
    selectedIndex: Int?,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    expandContent: (@Composable () -> Unit)? = null,
) {
    val colors = MaterialTheme.colorScheme
    // 取消选中（null）时胶囊停在最后位置原地淡出；选中则滑向新索引
    var lastSelected by remember { mutableStateOf(selectedIndex ?: 0) }
    if (selectedIndex != null) lastSelected = selectedIndex
    val pillOffset by animateFloatAsState(
        targetValue = lastSelected.toFloat(),
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "rowChoicePillOffset",
    )
    val pillAlpha by animateFloatAsState(
        targetValue = if (selectedIndex != null) 1f else 0f,
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "rowChoicePillAlpha",
    )

    // 收起动画当帧 expandContent 已被调用方置空（传 null）：记住上一份内容把滑块
    // 撑到行块平滑缩完，避免「内容瞬间消失、空白条再慢慢收」的断裂感
    var lastExpandContent by remember { mutableStateOf(expandContent) }
    if (expandContent != null) lastExpandContent = expandContent

    SheetCard(modifier = modifier, contentPadding = RowChoiceCardContentPadding) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                // 滑动蓝底：宽度恒为 1/选项数，按选中索引平移；透明度与位移是两条独立动画——
                // 换选 = 只平移不淡出，取消 = 原地淡出不平移。选中底取不透明实色，
                // 半透明 primaryContainer 在按压提亮时透底会闪烁
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .graphicsLayer { alpha = pillAlpha },
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(1f / options.size)
                            .fillMaxHeight()
                            .graphicsLayer { translationX = pillOffset * size.width }
                            .background(MaterialTheme.freshColors.primaryContainerSolid, RowShape),
                    )
                }
                Row(modifier = Modifier.fillMaxWidth()) {
                    options.forEachIndexed { index, label ->
                        val selected = index == selectedIndex
                        // 按压源与 selectable 共用：按压进度只驱动内容放大，整格不缩放、不提亮
                        val press = remember { MutableInteractionSource() }
                        val pressProgress = rememberPressProgress(press)
                        // 对勾出现进度（0..1）：勾缩放淡入、槽位与文字平移共用一条动画。
                        // 只在绘制期读取（graphicsLayer），逐帧不重组、不重布局（取代原先用
                        // animateDpAsState 驱动槽位宽度的做法——那会逐帧重布局并重测文字）
                        val iconProgress = animateFloatAsState(
                            targetValue = if (selected) 1f else 0f,
                            animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
                            label = "rowChoiceIconScale",
                        )
                        val textColor by animateColorAsState(
                            targetValue = if (selected) colors.primary else colors.onSurface,
                            animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
                            label = "rowChoiceText",
                        )
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                // 涟漪由按压反馈取代：indication 置 null，按压态仍从同一个源发出
                                .selectable(
                                    selected = selected,
                                    interactionSource = press,
                                    indication = null,
                                    role = Role.RadioButton,
                                    onClick = { onSelect(index) },
                                )
                                .clip(RowShape)
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                // 按压反馈只作用于内容（勾 + 文字）：随按压进度放大，松手回弹
                                modifier = Modifier.graphicsLayer {
                                    val s = 1f + (RowChoicePressScale - 1f) * pressProgress.value
                                    scaleX = s
                                    scaleY = s
                                },
                            ) {
                                // 勾的槽位固定 24dp（勾 18dp + 间距 6dp），不再逐帧改宽度：槽位与文字
                                // 各按进度平移半步（勾偏右、文字偏左），几何上等价于「槽位 0→24dp
                                // 把文字推开、整体居中」，但不触发重布局
                                Box(
                                    modifier = Modifier
                                        .width(RowChoiceIconSlot)
                                        .graphicsLayer {
                                            translationX =
                                                RowChoiceIconSlotShift.toPx() * (1f - iconProgress.value)
                                        },
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Icon(
                                        imageVector = FreshIcons.Checkmark,
                                        contentDescription = null,
                                        tint = colors.primary,
                                        modifier = Modifier
                                            .size(RowChoiceIconSize)
                                            .graphicsLayer {
                                                val p = iconProgress.value
                                                // 复现旧「被槽位宽约束的 18dp 勾」的逐帧几何：可见宽 = min(18, 24p)，
                                                // 再按 p 绕自身中心缩放淡入（原点贴左缘 + 平移等价于原中心缩放）
                                                val visible = minOf(
                                                    RowChoiceIconSize.value,
                                                    RowChoiceIconSlot.value * p,
                                                ).dp.toPx()
                                                scaleX = p * visible / RowChoiceIconSize.toPx()
                                                scaleY = p
                                                transformOrigin = TransformOrigin(0f, 0.5f)
                                                translationX = (1f - p) * visible / 2f
                                                alpha = p
                                            },
                                    )
                                }
                                Text(
                                    text = label,
                                    style = MaterialTheme.freshTextStyles.fieldLabel,
                                    color = textColor,
                                    modifier = Modifier.graphicsLayer {
                                        translationX =
                                            -RowChoiceIconSlotShift.toPx() * (1f - iconProgress.value)
                                    },
                                )
                            }
                        }
                    }
                }
            }
            Expandable(expanded = expandContent != null) {
                lastExpandContent?.invoke()
            }
        }
    }
}
