package com.fangyi.freshui.web

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.CardSectionTitle
import com.fangyi.freshui.component.ColorSwatchCard
import com.fangyi.freshui.component.FreshSwitch
import com.fangyi.freshui.component.RowChoiceCard
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.CardSectionTitleSpacing
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.SettingsSectionSpacing
import com.fangyi.freshui.theme.ThemeAccent
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.kyant.shapes.RoundedRectangle

/** 品牌标记：主题色圆角方块 + 白色 Compose 图标，尺寸随调用处变化。 */
@Composable
internal fun BrandMark(size: Dp, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedRectangle(size * 0.28f))
            .background(MaterialTheme.colorScheme.primary),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = FreshIcons.Compose,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(size * 0.54f),
        )
    }
}

/** 桌面端侧栏：品牌（点击回顶）、分组导航；外观 / 主题色 / 语言直接用库内组件承载。 */
@Composable
internal fun GallerySidebar(
    categories: List<GalleryCategory>,
    activeId: String,
    darkTheme: Boolean,
    accent: AccentSpec,
    onDarkThemeChange: (Boolean) -> Unit,
    onAccentChange: (AccentSpec) -> Unit,
    onSelectCategory: (String) -> Unit,
    onScrollTop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val accentPresets = ThemeAccent.entries
    val selectedAccentIndex = accentPresets.indexOfFirst { preset ->
        (accent as? AccentSpec.Preset)?.accent == preset
    }
    Column(
        modifier = modifier
            .verticalScroll(rememberScrollState())
            .padding(horizontal = PageHorizontalSpacing, vertical = SettingsSectionSpacing),
    ) {
        Row(
            modifier = Modifier
                .clip(RowShape)
                .pressClickable(shape = RowShape, scale = 1.02f, onClick = onScrollTop)
                .padding(vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            BrandMark(38.dp)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(
                    text = "FreshUI",
                    style = FreshTextTokens.listRowTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = tr("组件展示画廊", "Component Gallery"),
                    style = FreshTextTokens.metaTextSmall,
                    color = MaterialTheme.freshColors.secondaryText,
                )
            }
        }
        Spacer(Modifier.height(24.dp))
        CardSectionTitle(tr("分组", "Sections"))
        Spacer(Modifier.height(CardSectionTitleSpacing))
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            categories.forEach { category ->
                SidebarNavItem(
                    category = category,
                    selected = category.id == activeId,
                    onClick = { onSelectCategory(category.id) },
                )
            }
        }
        Spacer(Modifier.height(SettingsSectionSpacing))
        CardSectionTitle(tr("外观", "Appearance"))
        Spacer(Modifier.height(CardSectionTitleSpacing))
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle(
                    label = tr("深色模式", "Dark mode"),
                    checked = darkTheme,
                    onCheckedChange = onDarkThemeChange,
                ),
            ),
        )
        Spacer(Modifier.height(CardSectionSpacing))
        CardSectionTitle(tr("主题色", "Accent"))
        Spacer(Modifier.height(CardSectionTitleSpacing))
        ColorSwatchCard(
            colors = accentPresets.map { it.primary(darkTheme) },
            selectedIndex = selectedAccentIndex,
            onSelect = { index -> onAccentChange(AccentSpec.Preset(accentPresets[index])) },
        )
        Spacer(Modifier.height(SettingsSectionSpacing))
        CardSectionTitle(tr("语言", "Language"))
        Spacer(Modifier.height(CardSectionTitleSpacing))
        RowChoiceCard(
            options = listOf("中文", "EN"),
            selectedIndex = if (WebResources.language == "en") 1 else 0,
            onSelect = { index -> WebResources.setLanguage(if (index == 0) "zh" else "en") },
        )
    }
}

/** 侧栏分组项：选中态用主题色浅底 + 主色图文。 */
@Composable
private fun SidebarNavItem(
    category: GalleryCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
        label = "sidebarNavBackground",
    )
    val contentColor =
        if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(42.dp)
            .clip(RowShape)
            .background(background)
            .pressClickable(shape = RowShape, scale = 1.02f, onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = category.icon,
            contentDescription = null,
            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.freshColors.secondaryText,
            modifier = Modifier.size(20.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = tr(category.titleZh, category.titleEn),
            style = FreshTextTokens.listRowTitle,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
    }
}

/** 窄屏顶栏：品牌、深色开关、主题色色板、语言与可横向滑动的分组胶囊。随页面滚动。 */
@Composable
internal fun MobileHeader(
    categories: List<GalleryCategory>,
    activeId: String,
    darkTheme: Boolean,
    accent: AccentSpec,
    onDarkThemeChange: (Boolean) -> Unit,
    onAccentChange: (AccentSpec) -> Unit,
    onSelectCategory: (String) -> Unit,
    onScrollTop: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = PageHorizontalSpacing, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clip(RowShape)
                    .pressClickable(shape = RowShape, scale = 1.02f, onClick = onScrollTop),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BrandMark(34.dp)
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(
                        text = "FreshUI",
                        style = FreshTextTokens.listRowTitle,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = tr("组件展示画廊", "Component Gallery"),
                        style = FreshTextTokens.metaTextSmall,
                        color = MaterialTheme.freshColors.secondaryText,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = tr("深色", "Dark"),
                style = FreshTextTokens.metaTextSmall,
                color = MaterialTheme.freshColors.secondaryText,
            )
            Spacer(Modifier.width(6.dp))
            FreshSwitch(checked = darkTheme, onCheckedChange = onDarkThemeChange)
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccentSwatches(
                accent = accent,
                darkTheme = darkTheme,
                onAccentChange = onAccentChange,
                modifier = Modifier.weight(1f),
            )
            LanguageToggle()
        }
        Spacer(Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            categories.forEach { category ->
                MobileNavChip(
                    category = category,
                    selected = category.id == activeId,
                    onClick = { onSelectCategory(category.id) },
                )
            }
        }
    }
}

@Composable
private fun MobileNavChip(
    category: GalleryCategory,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val contentColor = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val chipModifier = Modifier
        .clip(PillShape)
        .background(background)
        .then(
            if (selected) {
                Modifier
            } else {
                Modifier.border(1.dp, MaterialTheme.freshColors.onSurfaceCard, PillShape)
            },
        )
        .pressClickable(shape = PillShape, scale = 1.04f, onClick = onClick)
        .padding(horizontal = 12.dp, vertical = 7.dp)
    Text(
        text = tr(category.titleZh, category.titleEn),
        style = FreshTextTokens.secondaryTextLarge,
        color = contentColor,
        modifier = chipModifier,
    )
}

/**
 * 主题色色板：九档预设色球（顺序即 [ThemeAccent] 枚举顺序），选中档加同色描边环。
 * 色球颜色是「主题色选择器」场景唯一允许直接读 `primary` 的地方（颜色使用规范约定）。
 */
@Composable
internal fun AccentSwatches(
    accent: AccentSpec,
    darkTheme: Boolean,
    onAccentChange: (AccentSpec) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThemeAccent.entries.forEach { preset ->
            val selected = (accent as? AccentSpec.Preset)?.accent == preset
            val dotColor = preset.primary(darkTheme)
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .pressClickable(shape = CircleShape, scale = 1.12f) {
                        onAccentChange(AccentSpec.Preset(preset))
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .border(2.dp, dotColor, CircleShape),
                    )
                    Box(
                        modifier = Modifier
                            .size(11.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                            .background(dotColor),
                    )
                }
            }
        }
    }
}

/** 中英切换：两枚胶囊，选中态主色实底，未选中描边透明底。 */
@Composable
internal fun LanguageToggle(modifier: Modifier = Modifier) {
    val language = WebResources.language
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        LanguagePill(
            label = "中文",
            selected = language == "zh",
            onClick = { WebResources.setLanguage("zh") },
        )
        LanguagePill(
            label = "EN",
            selected = language == "en",
            onClick = { WebResources.setLanguage("en") },
        )
    }
}

@Composable
private fun LanguagePill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val background = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    val contentColor =
        if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.freshColors.secondaryText
    Box(
        modifier = Modifier
            .height(28.dp)
            .clip(PillShape)
            .background(background)
            .then(
                if (selected) {
                    Modifier
                } else {
                    Modifier.border(1.dp, MaterialTheme.freshColors.onSurfaceCard, PillShape)
                },
            )
            .pressClickable(shape = PillShape, scale = 1.05f, onClick = onClick)
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = FreshTextTokens.tagText,
            color = contentColor,
        )
    }
}
