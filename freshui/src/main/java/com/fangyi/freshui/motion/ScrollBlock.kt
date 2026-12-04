package com.fangyi.freshui.motion

import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity

/**
 * 条件成立时吞掉子树里全部滚动量（拖拽与惯性），点击/长按不受影响。
 *
 * 挂在滚动容器**之前**（外层）：本修饰符的 nestedScroll 节点成为滚动容器的祖先，
 * 在 pre 阶段把 delta 与 fling 速度整份消费，滚动容器及其过滚动效果都收不到任何量；
 * 条件为假时一律返回 Zero，滚动链路等价于未挂本修饰符。
 *
 * 用途：整页覆盖层转场期间禁止页面滚动——设置页顶栏冻结键含滚动位置，转场期一旦
 * 滚动就会失配、回退实时 Haze（闪帧）；禁滚让键在转场期天然稳定。
 *
 * [blocked] 在事件期（每次滚动派发）求值，不要在组合期读它的值再传 Boolean——
 * 那会把状态变化变成整页重组。本修饰符无视觉产出，不配预览。
 */
fun Modifier.blockScrollWhile(blocked: () -> Boolean): Modifier =
    nestedScroll(
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset =
                if (blocked()) available else Offset.Zero

            override suspend fun onPreFling(available: Velocity): Velocity =
                if (blocked()) available else Velocity.Zero
        },
    )
