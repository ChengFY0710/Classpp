package com.fangyi.classpp.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.DefaultAccentSpec
import com.fangyi.freshui.theme.FreshTheme

/**
 * 应用级主题入口：在 [FreshTheme]（纯配色 / 字号 / 形状）之上再注入宿主状态。
 *
 * 目前只注入一样—— [LocalTodayState]（见 [rememberTodayState]）：跨零点自动跳天、回前台
 * 对表，页面里所有按天派生的显示（倒计时、截止配色、今天/明天相对词、逾期分组）读
 * [LocalToday] 而非系统时钟，后者挂过夜只会停在打开那天的日期。
 *
 * **为什么拆成两个入口**：`FreshTheme` 要从 app 抽成独立的组件库主题，而"今天"依赖
 * 宿主的时钟与生命周期（`LocalLifecycleOwner`）——那是 app 的职责，不能进库。拆开后
 * [FreshTheme] 只管设计系统令牌，宿主状态在 `AppTheme` 这一层补齐。
 *
 * 用法：`setContent { AppTheme(darkTheme = ..., accent = ...) { ... } }`。
 * 直接包 [FreshTheme] 的场景（`@Preview`、库内 showcase）不注入"今天"，
 * [LocalTodayState] 退化为静态当天值——预览不需要跨零点刷新。
 */
@Composable
fun AppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: AccentSpec = DefaultAccentSpec,
    content: @Composable () -> Unit,
) {
    FreshTheme(darkTheme = darkTheme, accent = accent) {
        CompositionLocalProvider(
            LocalTodayState provides rememberTodayState(),
            content = content,
        )
    }
}
