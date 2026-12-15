package com.fangyi.freshui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.SheetBottomSlack
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.SettingsSectionSpacing

/**
 * 陈列页骨架：套主题、给统一背景与滚动，深浅两态由 [darkTheme] 切换。
 * 横向页边距、组间节奏与底部余量直接复用 App 设置页同一组 token
 * （[PageHorizontalSpacing] / [SettingsSectionSpacing] / [SheetBottomSlack]），
 * 组件直接摆在页面背景上，不再垫统一展示卡。
 *
 * 预览统一放 `src/debug`（不进 release AAR），所以这里可以放心用 `remember { mutableStateOf }`
 * 持有演示状态——库内正式组件仍必须无状态（见 docs/组件库API规范.md 第 2 条）。
 */
@Composable
internal fun ShowcasePage(
    darkTheme: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    FreshTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PageHorizontalSpacing)
                .padding(top = SettingsSectionSpacing, bottom = SheetBottomSlack),
            verticalArrangement = Arrangement.spacedBy(SettingsSectionSpacing),
            content = content,
        )
    }
}

/** 一组组件：直接由 [CardSection] 给出分组标题与卡片节奏（与 App 设置页 / 浮层同口径）。 */
@Composable
internal fun ShowcaseSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    CardSection(title = title, content = content)
}
