package com.fangyi.freshui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.motion.pressSelectable

/** 色球直径（选中环在其外侧，格子统一 46dp 保证行列对齐）。 */
private val BallSize = 36.dp
private val CellSize = 46.dp
private val RingWidth = 2.5.dp
private val RingGap = 2.5.dp
/** 行内相邻球的最小间距：按它反推每行球数，整行实际间距均分后只多不少 */
private val BallGapMin = 6.dp
private val RowGap = 6.dp

/**
 * 颜色选择卡片：白卡片内色球逐行均布——每行球数随卡片宽度动态调整
 * （按「相邻球间距不小于 [BallGapMin]」反推行容量，屏窄每行少、屏宽每行多）。
 * 整行铺满：剩余宽度只均分给球与球之间（SpaceBetween），首末球贴齐卡片左右
 * 16dp 内距；末行不满不拉满，靠左按整行的实际球距排（行距上下一致）。
 * 色球固定尺寸、不参与权重，保证不被挤压、完整展示。
 * 选中态 = 外圈主题色环 + 白缝 + 色球。
 *
 * 选中动效：主题色环随选中渐隐渐现（Motion.FastMillis 先快后慢，与全局动效同一节奏）；
 * 色球在选中/未选中两态下是同一布局（恒 [BallSize] 居中），环常驻叠加、只动透明度，
 * 切换时色球位置零位移。
 *
 * [extraSwatch] 在 [colors] 之后追加一颗自定义入口（如主题色的「自定义」渐变球）：
 * 占位与选中环同普通色球，索引 = `colors.size`（[onSelect] 会带出该索引），
 * 球面内容由宿主自绘（在 36dp 圆形槽内填充）。
 *
 * [onLongSelect] 非空时色球支持长按：回调带出被长按球的索引与窗口坐标矩形
 * （[boundsInWindow]），宿主据此锚定上下文菜单；长按不触发 [onSelect]。
 * [longSelectable] 进一步限定可长按的索引（如只有宿主追加的自定义色球有菜单），
 * 不满足的球保留纯单击手势、长按不播触感；null = 全部可长按。
 * [onLongSelect] 传 null（默认）时不挂长按手势，行为与旧版一致。
 */
@Composable
fun ColorSwatchCard(
    colors: List<Color>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    extraSwatch: (@Composable () -> Unit)? = null,
    onLongSelect: ((index: Int, anchor: Rect) -> Unit)? = null,
    longSelectable: ((Int) -> Boolean)? = null,
) {
    SheetCard(
        modifier = modifier.fillMaxWidth(),
        // 内距走 SheetCard 默认值（左右 16、上下 14），与其它浮层卡片一致
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            // 每行球数：n 球占宽 n×格 + (n−1)×最小距 ≤ 可用宽
            // ⟺ n ≤ (宽 + 最小距)/(格 + 最小距)，取其下取整
            val perRow = ((maxWidth + BallGapMin) / (CellSize + BallGapMin))
                .toInt()
                .coerceAtLeast(1)
            // 整行的实际球距：行容量定下后，剩余宽度均分给球与球之间；
            // 末行靠左排也用它，末行与整行的球距一致
            val rowGap = if (perRow > 1) (maxWidth - CellSize * perRow) / (perRow - 1).toFloat() else 0.dp
            val totalCount = colors.size + if (extraSwatch != null) 1 else 0
            // 逐球状态上提到行循环之外并按 index 设 key：每行球数随宽度变化时色球会在
            // 不同行之间挪位，状态若挂在行内会随父级变化丢失；上提后按压源 / 长按锚点 /
            // 选中环动画跨重排保留，不因换列闪断或串位
            val pressSources = remember(totalCount) {
                arrayOfNulls<MutableInteractionSource>(totalCount)
            }
            val boundsList = remember(totalCount) {
                arrayOfNulls<MutableState<Rect>>(totalCount)
            }
            val ringAlphas = remember(totalCount) {
                arrayOfNulls<State<Float>>(totalCount)
            }
            for (index in 0 until totalCount) {
                key(index) {
                    pressSources[index] = remember { MutableInteractionSource() }
                    boundsList[index] = remember { mutableStateOf(Rect.Zero) }
                    ringAlphas[index] = animateFloatAsState(
                        targetValue = if (index == selectedIndex) 1f else 0f,
                        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
                        label = "colorSwatchRing",
                    )
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(RowGap)) {
                (0 until totalCount).chunked(perRow).forEach { rowIndices ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (rowIndices.size == perRow) {
                            Arrangement.SpaceBetween
                        } else {
                            Arrangement.spacedBy(rowGap)
                        },
                    ) {
                        rowIndices.forEach { index ->
                            key(index) {
                                val selected = index == selectedIndex
                                // 长按菜单按「被长按球」锚定：逐球记录窗口坐标；按压反馈手动配对
                                // （长按要 combinedClickable，pressSelectable 只接单击）
                                val supportsLongPress =
                                    onLongSelect != null && (longSelectable?.invoke(index) ?: true)
                                val press = pressSources[index]!!
                                val bounds = boundsList[index]!!
                                // 选中环透明度：选中渐现、取消渐隐（环始终在场，宽 2.5dp 恒定、只动 alpha）
                                val ringAlpha by ringAlphas[index]!!
                                Box(
                                    modifier = Modifier
                                        .size(CellSize)
                                        // 按压反馈在 clip 之前：缩放不被圆形裁掉，提亮范围与 CircleShape 对齐
                                        .then(
                                            if (supportsLongPress && onLongSelect != null) {
                                                Modifier
                                                    .onGloballyPositioned {
                                                        bounds.value = it.boundsInWindow()
                                                    }
                                                    .pressFeedback(press, CircleShape)
                                                    .combinedClickable(
                                                        interactionSource = press,
                                                        indication = null,
                                                        role = Role.RadioButton,
                                                        onClick = { onSelect(index) },
                                                        onLongClick = {
                                                            onLongSelect(index, bounds.value)
                                                        },
                                                    )
                                                    // 选中语义：长按路径走 combinedClickable，补上 selectable 同款语义
                                                    .semantics { this.selected = selected }
                                            } else {
                                                Modifier.pressSelectable(
                                                    selected = selected,
                                                    shape = CircleShape,
                                                ) {
                                                    onSelect(index)
                                                }
                                            },
                                        )
                                        .clip(CircleShape),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    // 色球恒 36dp 居中：选中/未选中同一布局，切换时零位移；
                                    // 末位自定义入口同尺寸，内容由宿主填充
                                    Box(
                                        modifier = Modifier
                                            .size(BallSize)
                                            .clip(CircleShape),
                                    ) {
                                        if (index < colors.size) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxSize()
                                                    .background(colors[index]),
                                            )
                                        } else {
                                            extraSwatch?.invoke()
                                        }
                                    }
                                    // 外圈主题色环：46dp 描边内缩绘制，环内缘与球缘之间留 RingGap 白缝
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer { alpha = ringAlpha }
                                            .border(RingWidth, MaterialTheme.colorScheme.primary, CircleShape),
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
