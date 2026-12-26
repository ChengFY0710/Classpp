package com.fangyi.freshui.motion

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier

/**
 * 内容区展开/收起动画（可复用）：[content] 的高度按 [Motion.expandSpring] 展开、
 * 按 [Motion.collapseSpring] 收起，供「头部行可点、下方内容折叠」类组件（标签选择卡
 * 课程区等）复用。展开走弹层菜单 PopupMenuCard 同款果冻曲线（上升 200ms 冲到峰值、
 * 回程 240ms 临界阻尼落回，回弹长于展开），内容不加淡入淡出、全程实色窗帘式
 * 揭示（同 iOS DisclosureGroup）。
 *
 * 两条关键机制（官方 expandVertically/AnimatedVisibility 的测量语义）：
 * - **兄弟组件实时让位**：动画期间节点向父布局上报的是「动画中的高度」，父布局每帧
 *   重新摆放兄弟项——不是播完才跳，连续快速翻转也会平滑掉头（AnimatedVisibility
 *   原生支持中途反向）。
 * - **子内容不重排**：内容每帧用动画之外的原始约束测量，按完整自然尺寸排好版后仅
 *   裁切显示（窗帘式揭示）——FlowRow 等换行布局在整个动画过程中排版稳定，
 *   动画只动外框、不逐帧挤压重排。
 *
 * 规格：进场走 [Motion.expandSpring]（两段果冻曲线，峰值过冲约 7%、回程 240ms），退场走
 * [Motion.collapseSpring]（临界阻尼、不过冲——向 0 收束欠冲到负高度有布局风险，
 * 且被裁剪在 0 也看不见）；从上缘拉开（expandFrom = Top），与卡片内自上而下的
 * 展开方向一致。
 *
 * [content] 拿到的是 [AnimatedVisibilityScope]，需要错峰/联动的子项可用
 * `animateEnterExit` 跟随展开进度。多个子项直接并列即可——AnimatedVisibility 的
 * 测量策略把直接子项全部叠放在同一原点（Box 式 place(0,0)），本组件内部包了一层
 * Column 保证内容按纵向依次排列。
 *
 * @param expanded 展开态；翻转即启动动画，动画中途再翻转则从当前值反向
 * @param content 折叠内容，收起时被裁切并最终退出组合（不接收命中测试）
 */
@Composable
fun Expandable(
    expanded: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable AnimatedVisibilityScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = expanded,
        modifier = modifier,
        enter = expandVertically(
            animationSpec = Motion.expandSpring(),
            expandFrom = Alignment.Top,
        ),
        exit = shrinkVertically(
            animationSpec = Motion.collapseSpring(),
            shrinkTowards = Alignment.Top,
        ),
    ) {
        Column { content() }
    }
}
