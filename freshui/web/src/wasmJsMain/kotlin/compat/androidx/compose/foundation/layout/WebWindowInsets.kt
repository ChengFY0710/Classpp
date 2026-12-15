package androidx.compose.foundation.layout

import androidx.compose.ui.unit.dp

/**
 * Web 兼容垫片：freshui 的 `ImeVisibility` / `ImeScrollIntoView` / `StableWindowInsets`
 * 读取 Android 专属的 WindowInsets 扩展属性（输入法可见态、输入法动画终值、忽略可见性的
 * 系统栏高度）。浏览器没有系统栏与输入法 inset 概念：
 * - 输入法恒不可见、终值高度恒 0（键盘相关滚动 / 顶起逻辑自动退化为无操作）；
 * - 忽略可见性的状态栏 / 导航栏高度恒 0（页面不留系统栏让位）。
 */
val WindowInsets.Companion.isImeVisible: Boolean
    get() = false

val WindowInsets.Companion.imeAnimationTarget: WindowInsets
    get() = WindowInsets(0, 0, 0, 0)

val WindowInsets.Companion.statusBarsIgnoringVisibility: WindowInsets
    get() = WindowInsets(0, 0, 0, 0)

val WindowInsets.Companion.navigationBarsIgnoringVisibility: WindowInsets
    get() = WindowInsets(0, 0, 0, 0)
