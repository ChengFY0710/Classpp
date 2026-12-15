package androidx.compose.ui.platform

import android.content.Context
import android.content.res.Configuration
import android.view.View
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Web 兼容垫片：Android 端 `androidx.compose.ui.platform` 的这三个 CompositionLocal
 * 在 Compose Multiplatform 的 wasmJs 目标里不存在，而 freshui 源码有少量读取：
 * - [LocalContext]：`rememberSystemAnimationsEnabled` / `TiltParallaxEffects` 取系统服务；
 * - [LocalView]：`rememberDeviceCornerRadius` 读机身圆角（Web 无此概念，回退 24dp 近似）；
 * - [LocalConfiguration]：`PopupMenuPopup` 计算菜单最大高度的屏幕高度兜底。
 * 这里给出最小默认值，宿主可在根部覆盖。
 */
val LocalContext = staticCompositionLocalOf { Context() }

val LocalView = staticCompositionLocalOf { View() }

val LocalConfiguration = staticCompositionLocalOf { Configuration() }
