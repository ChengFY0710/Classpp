package com.fangyi.freshui.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import kotlinx.coroutines.delay

/**
 * 「先让位、再浮现」的展开/收起（设置卡随开关 / 档位出现、消失时用）：
 * - 出现：槽位先在内容全透明的状态下按 [Motion.RevealSlotExpandMillis] + [Motion.ExpoOut]
 *   从 0 长到全高，兄弟内容逐帧让位；让位走到 [Motion.RevealSlotLeadMillis]（高度约
 *   97.9%）时内容才起播 [Motion.BlurRevealEnterMillis] 的模糊浮现，两段尾段重叠——
 *   邻卡先腾地方、卡片再顺势现身；
 * - 消失：内容先播 [Motion.BlurRevealExitMillis] 的模糊退场（槽位保持全高、兄弟不动），
 *   播完槽位再按 [Motion.collapseSpring] 收拢，兄弟随后合拢——先谢幕、再收桌。
 *
 * 与 [Expandable] 的分工：[Expandable] 是 iOS 窗帘式揭示（全程实色、无错峰），适合内容
 * 一直在场、只折叠/展开的场景；本组件把「让位」与「浮现」拆成先后两段，适合内容随开关
 * 凭空出现/消失、需要与周边卡片分清主次的场景。
 *
 * 首帧只是「在场」不是「变化」：首组合即 [expanded] = true 时直接落位、不播动画。
 *
 * 实现要点：内容在槽位张开的瞬间就挂载、按原始尺寸测量（AnimatedVisibility 的窗帘式
 * 揭示，全程不重排），显隐只由 [rememberBlurRevealState] + [Modifier.blurRevealLayer]
 * 驱动——不用 [BlurReveal] 直接包内容：它在退场播完就把节点摘掉，槽位随即测到 0 高，
 * 收拢弹簧没有真实高度可收；保住节点、只把 alpha 钉在 0，槽位才收得动。入场停稳后图层
 * 撤走（稳态零代价），[expanded] 连续翻转时 effect 取消重启，进度从当前值掉头。
 *
 * @param expanded 展开态；翻转即启动两段编排，动画中途再翻转从当前状态掉头
 * @param modifier 落在 AnimatedVisibility 节点上
 * @param content 展开的内容；出现前约 160ms 与消失后约 200ms 内不可见但仍在组合中
 */
@Composable
fun RevealExpandable(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    // 槽位（AnimatedVisibility）与内容（模糊浮现图层）各自一个显隐目标
    var slotVisible by remember { mutableStateOf(expanded) }
    var contentVisible by remember { mutableStateOf(expanded) }
    val reveal = rememberBlurRevealState(visible = contentVisible)

    LaunchedEffect(expanded) {
        if (expanded) {
            val slotAlreadyOpen = slotVisible
            slotVisible = true
            if (!contentVisible) {
                // 槽位已全高（只差内容回场）直接续播，否则等让位走到 97.9%
                if (!slotAlreadyOpen) delay(Motion.RevealSlotLeadMillis.toLong())
                contentVisible = true
            }
        } else {
            val wasRevealed = contentVisible
            contentVisible = false
            // 卡先谢幕：本值结束时图层 alpha 恰好归零，槽位此后才收
            if (wasRevealed) delay(Motion.BlurRevealExitMillis.toLong())
            slotVisible = false
        }
    }

    AnimatedVisibility(
        visible = slotVisible,
        modifier = modifier,
        enter = expandVertically(
            animationSpec = tween(Motion.RevealSlotExpandMillis, easing = Motion.ExpoOut),
            expandFrom = Alignment.Top,
        ),
        exit = shrinkVertically(
            animationSpec = Motion.collapseSpring(),
            shrinkTowards = Alignment.Top,
        ),
    ) {
        // 与 Expandable 同构：AnimatedVisibility 把直接子项叠放，包 Column 保证纵向排列
        Column(
            modifier = if (reveal.isAnimating) Modifier.blurRevealLayer(reveal) else Modifier,
        ) {
            content()
        }
    }
}
