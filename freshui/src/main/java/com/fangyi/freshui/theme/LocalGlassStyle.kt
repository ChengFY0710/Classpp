package com.fangyi.freshui.theme

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 玻璃材质开关的组合本地下发：玻璃效果复用在多个共享组件，调用点分散，逐层传参
 * 会穿透一长串中间签名——组合根部提供、任意深处读取。MainActivity 在 FreshTheme
 * 外层用「更高级的玻璃材质」开关的即时值提供（读 .value，翻转自根部重组，与
 * themeMode 同一模式）；未提供（预览等）时默认关闭 = 原实现。持久化见
 * ui.settings.GlassPreferences；启用判定统一走 [isGlassStyleEnabled]（含 SDK 双门控）。
 */
val LocalGlassStyle = staticCompositionLocalOf { false }

/**
 * 玻璃材质是否启用：「更高级的玻璃材质」开关 + API 31+（RenderEffect，blur 的门槛）
 * 双门控。各玻璃调用点的宿主用它决定是否下发采样状态，关闭即全链路回退原实现、
 * 采样层零开销。
 *
 * 材质本体与底材封装在 `effect/HazeGlass.kt`：样式 [com.fangyi.freshui.effect.hazeGlassStyle]、
 * 卡面 [com.fangyi.freshui.effect.HazeGlassSurface]、按钮底材
 * [com.fangyi.freshui.effect.glassSurface]。本文件只留开关判定，不碰 Haze 类型。
 */
@Composable
fun isGlassStyleEnabled(): Boolean = LocalGlassStyle.current && Build.VERSION.SDK_INT >= 31
