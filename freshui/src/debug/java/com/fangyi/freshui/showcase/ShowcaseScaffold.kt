package com.fangyi.freshui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.CardSectionTitle
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.CardSectionTitleSpacing
import com.fangyi.freshui.theme.ClassppTheme
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.RowCardPaddingHorizontal
import com.fangyi.freshui.theme.RowCardPaddingVertical
import com.fangyi.freshui.theme.SettingsCardShape
import com.fangyi.freshui.theme.ClassppTextTokens
import com.fangyi.freshui.theme.classppColors
import com.fangyi.freshui.theme.classppTextStyles

/**
 * 陈列页骨架：套主题、给统一背景与滚动，深浅两态由 [darkTheme] 切换。
 *
 * 预览统一放 `src/debug`（不进 release AAR），所以这里可以放心用 `remember { mutableStateOf }`
 * 持有演示状态——库内正式组件仍必须无状态（见 docs/组件库API规范.md 第 2 条）。
 */
@Composable
internal fun ShowcasePage(
    darkTheme: Boolean,
    content: @Composable ColumnScope.() -> Unit,
) {
    ClassppTheme(darkTheme = darkTheme) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PageHorizontalSpacing, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(CardSectionSpacing),
            content = content,
        )
    }
}

/** 一组组件：小节标题 + 内容，间距与页面里 [com.fangyi.freshui.component.CardSection] 同口径。 */
@Composable
internal fun ShowcaseSection(
    title: String,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(CardSectionTitleSpacing)) {
        CardSectionTitle(title)
        content()
    }
}

/** 陈列用的白卡容器：卡底 + 连续曲率圆角，与 [com.fangyi.freshui.component.SettingsCard] 同观感。 */
@Composable
internal fun ShowcaseCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(vertical = 4.dp),
        content = content,
    )
}

/** 卡内一行：左侧标签（fieldLabel 角色）+ 右侧任意控件。 */
@Composable
internal fun ShowcaseRow(
    label: String,
    description: String? = null,
    trailing: @Composable RowScope.() -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.classppTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (description != null) {
                Text(
                    text = description,
                    style = ClassppTextTokens.settingsDescription,
                    color = MaterialTheme.classppColors.secondaryText,
                )
            }
        }
        trailing()
    }
}

/** 卡内整宽内容行（滑杆、滚轮、色板等需要占满一行宽度的控件）。 */
@Composable
internal fun ShowcaseField(
    label: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (label != null) {
            Text(
                text = label,
                style = MaterialTheme.classppTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        content()
    }
}

/** 行内说明文字：说明该组件的状态或调用约束。 */
@Composable
internal fun ShowcaseNote(text: String) {
    Text(
        text = text,
        style = ClassppTextTokens.settingsDescription,
        color = MaterialTheme.classppColors.secondaryText,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp),
    )
}
