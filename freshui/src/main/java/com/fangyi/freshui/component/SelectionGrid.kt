package com.fangyi.freshui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.blurRevealLayer
import com.fangyi.freshui.motion.pressSelectable
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.SettingsCardShape
import com.fangyi.freshui.theme.WeekCellShape
import com.fangyi.freshui.theme.freshColors
import kotlin.math.ceil

/** 每行最少格数；均分后单格宽于上限就加列（末行补空位，保证每格同宽同高） */
private const val CellsPerRowMin = 6
private val GridCellGap = 6.dp
private val GridCellMaxWidth = 60.dp

/** 是否含中文（CJK 统一表意文字），用于选择降字号（中文格子走 [FreshTextTokens.weekCellChinese]） */
private fun String.hasChinese(): Boolean = any { it in '\u4E00'..'\u9FFF' }

/**
 * 选择方格：卡片内的方格阵列多选控件（课程编辑的周数方格同款，重复设置复用）。
 * 卡片壳与 [SettingsCard] 同规格（surface 底 + [SettingsCardShape] 连续曲率圆角），
 * 四周内距恒为格距 [GridCellGap]——方格组与卡缘的留白和方格格距视觉一致。
 * 格子以 [values] 的值为身份键——未选中 = background 底 + onSurface 字（白卡上仍看得见
 * 格子边界），[selected] 中的值 primaryContainerSolid 底 + primary 字（选中底取不透明色，
 * 避免按压反馈提亮时半透明 primaryContainer 透底闪烁），点一下选中 /
 * 再点取消；[blocked] 里的值禁用不可点（如已被同格其它交替课占用的周）——底取
 * onSurfaceCard（卡面细弱元素色）、字取 secondaryText，与普通格子的 background 底 +
 * onSurface 字拉开层级但保持同色系。
 *
 * [labels] 与 [values] 一一对应，为各格展示文字（周数方格即数字本身，重复设置的星期
 * 是「一/二/…」、月份是「N月」）；标签含中文时用 17sp 特殊展示字号（[FreshTextTokens.weekCellChinese]），
 * 纯数字保持 20sp。布局：每行最少 [CellsPerRowMin] 格，按卡内可用宽均分、
 * 单格宽超 [GridCellMaxWidth] 就加列，末行补空位保证每格同宽同高。选中/取消走 150ms
 * 颜色渐变，背景与字色同步过渡（[Motion.FastMillis] 先快后慢）；按压反馈铺满格子
 * （pressSelectable 取代涟漪并带选中语义）。
 *
 * 动效：首次组合直接落位——打开浮层 / 分组展开属于「出现」，不播动效（同 BlurReveal
 * 首帧约定）。之后 [values] 改写（换组，如重复设置切「周↔月↔年」）走两段式：旧组先在
 * 原位按 BlurReveal 退场风格模糊谢幕（透明度 + 下沉 + 缩放 + 散焦，
 * [Motion.BlurRevealExitMillis]，期间画面保持旧内容、点按锁住），播完才落新组（高度在
 * 不可见的这一帧切换），新组再以 [Motion.BlurRevealEnterMillis] 从模糊中浮现；API 31
 * 以下退化为纯透明度过渡。显隐本身（如切到「天」方格消失）由调用方套
 * [com.fangyi.freshui.motion.RevealExpandable] 等编排处理，组件只负责内容换组。
 */
@Composable
fun SelectionGrid(
    values: List<Int>,
    labels: List<String>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    modifier: Modifier = Modifier,
    blocked: Set<Int> = emptySet(),
) {
    // 展示快照：换组时旧组先谢幕、播完才落新组——旧内容有完整的模糊退场，
    // 而不是被新内容瞬间顶替
    var shown by remember { mutableStateOf(SelectionGridContent(values, labels, blocked)) }
    // 与展示内容一致时的选中态镜像：换单位时标记与 values 同帧重建，谢幕帧不写入，
    // 旧组按「谢幕开始前最后一致的选中态」退场
    val displayedSelected = remember { mutableStateOf(selected) }
    SideEffect {
        if (shown.values == values) displayedSelected.value = selected
    }
    // 槽位进度（0 = 完全隐去）：绘制期读取，不逐帧重组；停稳后撤层零代价
    val revealProgress = remember { Animatable(1f) }
    var layerActive by remember { mutableStateOf(false) }
    LaunchedEffect(values) {
        val incoming = SelectionGridContent(values, labels, blocked)
        if (incoming == shown) {
            // 谢幕途中目标又回到原组（快速切回）：从当前进度直接回浮，不换组
            if (layerActive) {
                revealProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(Motion.BlurRevealEnterMillis, easing = Motion.Standard),
                )
                layerActive = false
            }
            return@LaunchedEffect
        }
        // 一段：旧组原位模糊谢幕（高度不动），播完才换组
        layerActive = true
        revealProgress.animateTo(
            targetValue = 0f,
            animationSpec = tween(Motion.BlurRevealExitMillis, easing = Motion.Standard),
        )
        // 二段：落新组（高度在不可见的这一帧切换），新组从模糊中浮现
        shown = incoming
        revealProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(Motion.BlurRevealEnterMillis, easing = Motion.Standard),
        )
        layerActive = false
    }
    // 换组进行中（values 与展示内容不一致）：沿用旧选中态、锁住点按——
    // 谢幕中的旧标签不能把旧语义的标记写进新单位的集合
    val settled = shown.values == values
    Box(
        modifier = modifier.then(
            if (layerActive) {
                Modifier.blurRevealLayer(progress = { revealProgress.value })
            } else {
                Modifier
            },
        ),
    ) {
        SelectionGridCard(
            values = shown.values,
            labels = shown.labels,
            selected = if (settled) selected else displayedSelected.value,
            onToggle = onToggle,
            blocked = if (settled) blocked else shown.blocked,
            interactionEnabled = settled,
        )
    }
}

/** [SelectionGrid] 展示内容的快照：换组谢幕期间保持旧组（值 / 标签 / 禁用集）不动 */
private data class SelectionGridContent(
    val values: List<Int>,
    val labels: List<String>,
    val blocked: Set<Int>,
)

/** [SelectionGrid] 的卡壳与方格阵列本体（不含换组编排）；[interactionEnabled] = false 时整组锁住点按与按压反馈 */
@Composable
private fun SelectionGridCard(
    values: List<Int>,
    labels: List<String>,
    selected: Set<Int>,
    onToggle: (Int) -> Unit,
    blocked: Set<Int>,
    interactionEnabled: Boolean,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(MaterialTheme.colorScheme.surface)
            // 四边同格距：卡缘到方格组的留白与格子之间一致
            .padding(GridCellGap),
    ) {
        BoxWithConstraints {
            // 列数取"均分后单格不超上限"的最小值，但不低于下限：
            // (宽 − (n−1)×格距)/n ≤ 上限 ⟺ n ≥ (宽 + 格距)/(上限 + 格距)
            val columns = maxOf(
                CellsPerRowMin,
                ceil((maxWidth + GridCellGap) / (GridCellMaxWidth + GridCellGap)).toInt(),
            )
            Column(verticalArrangement = Arrangement.spacedBy(GridCellGap)) {
                values.indices.chunked(columns).forEach { rowCells ->
                    Row(horizontalArrangement = Arrangement.spacedBy(GridCellGap)) {
                        rowCells.forEach { index ->
                            val value = values[index]
                            val isSelected = value in selected
                            val isBlocked = value in blocked
                            // 背景/字色各走一条渐变：点选渐变到选中色、再点渐变回背景色，字色同步渐变
                            //（Motion.FastMillis 先快后慢，与 SheetTextField 描边动画同一节奏）
                            val cellColor by animateColorAsState(
                                targetValue = when {
                                    // 选中底用不透明实色：半透明 primaryContainer 在按压提亮/压暗时会透底变色
                                    isSelected -> MaterialTheme.freshColors.primaryContainerSolid
                                    // 禁用态：卡面细弱元素底，与普通格子的 background 底区分
                                    isBlocked -> MaterialTheme.freshColors.onSurfaceCard

                                    else -> MaterialTheme.colorScheme.background
                                },
                                animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
                                label = "selectionCellColor",
                            )
                            val labelColor by animateColorAsState(
                                targetValue = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isBlocked -> MaterialTheme.freshColors.secondaryText
                                    else -> MaterialTheme.colorScheme.onSurface
                                },
                                animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
                                label = "selectionCellLabel",
                            )
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    // 按压反馈（自带按压源 + 选中语义 + 点击，涟漪由其取代）整体放在 clip 之前：
                                    // blocked 与换组谢幕期都走 enabled=false，点击、选中与反馈一起失效
                                    .pressSelectable(
                                        selected = isSelected,
                                        shape = WeekCellShape,
                                        enabled = !isBlocked && interactionEnabled,
                                        role = Role.Checkbox,
                                        onClick = { onToggle(value) },
                                    )
                                    .clip(WeekCellShape)
                                    .background(cellColor),
                                contentAlignment = Alignment.Center,
                            ) {
                                val label = labels[index]
                                // 中文比数字宽：两字中文（「N月」）按 20sp 会贴边，换 17sp 特殊展示字号
                                val labelStyle = if (label.hasChinese()) {
                                    FreshTextTokens.weekCellChinese
                                } else {
                                    FreshTextTokens.weekCell
                                }
                                Text(
                                    text = label,
                                    style = labelStyle.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = labelColor,
                                )
                            }
                        }
                        repeat(columns - rowCells.size) {
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                            )
                        }
                    }
                }
            }
        }
    }
}

/** 多选方格快速预览（Android Studio 中直接查看） */
