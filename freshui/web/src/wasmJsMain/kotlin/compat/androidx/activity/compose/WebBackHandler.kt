package androidx.activity.compose

import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Web 兼容垫片：freshui 的浮层 / 弹卡用 `BackHandler` 接系统返回键收起。
 * 浏览器没有系统返回键事件（返回由历史记录接管），这里保留同名签名做空实现；
 * 浮层仍可通过遮罩点按 / 顶栏按钮 / Esc 等组件自带入口关闭。
 */
@Composable
fun BackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    // 浏览器端无系统返回键分发，占位不处理。
}

/**
 * Web 兼容垫片：`MenuBackHandler` 先看宿主是否提供返回键分发器再挂 `BackHandler`。
 * 默认 null，与 Android 预览环境的语义一致。
 */
val LocalOnBackPressedDispatcherOwner = staticCompositionLocalOf<Any?> { null }
