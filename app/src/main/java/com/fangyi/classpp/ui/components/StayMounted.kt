package com.fangyi.classpp.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember

/**
 * 两段式浮层的挂载闸门：把挂载态收进只读写自身状态的小组件，替代宿主页面里的
 * `if (visible) mounted = true` 组合期反向写——那种写法在打开帧会让读了这个状态的
 * 整个页面体重组两遍；收进这里后状态变化只失效本小组件（content lambda 实例不变时
 * 直接跳过），不再牵动页面体。
 *
 * 语义与宿主持有的 mounted 状态一致：入场时 [visible] 为 true，直接组合 [content] 并经
 * SideEffect 记下已挂载；关闭先清 [visible]，[content] 保持挂载播完退场，收到回调的
 * onDismissed 后闸门落下、移出组合。[visible] 是 saveable 时同样成立：旋转重建恢复出
 * visible = true 会直接渲染（`mounted || visible` 的派生）。
 */
@Composable
fun StayMounted(
    visible: Boolean,
    content: @Composable (onDismissed: () -> Unit) -> Unit,
) {
    val mounted = remember { mutableStateOf(false) }
    if (mounted.value || visible) {
        content { mounted.value = false }
    }
    SideEffect { if (visible && !mounted.value) mounted.value = true }
}

/**
 * [StayMounted] 的值快照版本：请求对象（由 id 派生的调用请求等）在退场期间已清空，
 * 仍要以最后一次请求的值保持 [content] 的参数稳定，播完 onDismissed 才卸载。
 */
@Composable
fun <T : Any> StayMountedValue(
    value: T?,
    content: @Composable (value: T, onDismissed: () -> Unit) -> Unit,
) {
    val mounted = remember { mutableStateOf<T?>(null) }
    val current = value ?: mounted.value
    if (current != null) {
        content(current) { mounted.value = null }
    }
    SideEffect { if (value != null && mounted.value != value) mounted.value = value }
}
