package com.fangyi.freshui.web

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.ColorSwatchCard
import com.fangyi.freshui.component.RowChoiceCard
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SettingsCardwithIcon
import com.fangyi.freshui.component.SettingsCardwithIconItem
import com.fangyi.freshui.component.SettingsInfoHeaderCard
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.showcase.BasicControlsGallery
import com.fangyi.freshui.theme.AccentSpec
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.ThemeAccent
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import dev.chrisbanes.haze.HazeState
import kotlin.math.roundToInt

/** 首页：内联基础控件陈列 + 「组件分组」导航卡（对应 miuix 示例 MainPage 的内联演示 + 跳转行）。 */
@Composable
internal fun HomePage(
    scrollState: ScrollState,
    hazeState: HazeState?,
    bottomInset: Dp = 0.dp,
    onOpenGroup: (GalleryGroup) -> Unit,
) {
    val groups = remember { galleryGroups() }
    GalleryPageScaffold(
        title = tr("首页", "Home"),
        scrollState = scrollState,
        hazeState = hazeState,
        bottomInset = bottomInset,
    ) {
        BasicControlsGallery()
        CardSection(title = tr("组件分组", "Component Groups")) {
            SettingsCardwithIcon(
                items = groups.map { group ->
                    SettingsCardwithIconItem(
                        icon = group.icon,
                        label = tr(group.titleZh, group.titleEn),
                        description = tr(group.descriptionZh, group.descriptionEn),
                        onClick = { onOpenGroup(group) },
                    )
                },
            )
        }
    }
}

/** 组件分组详情页：顶栏带返回圆钮，正文复用 `src/debug` 的陈列函数（对应 miuix ComponentPage）。 */
@Composable
internal fun GroupDetailPage(
    group: GalleryGroup,
    hazeState: HazeState?,
    onBack: () -> Unit,
) {
    val scrollState = rememberScrollState()
    GalleryPageScaffold(
        title = tr(group.titleZh, group.titleEn),
        scrollState = scrollState,
        hazeState = hazeState,
        onBack = onBack,
    ) {
        group.content()
    }
}

/** 图标页：FreshIcons 按首字母分组，每组一张白卡、四列网格（图标 + 名称）。 */
@Composable
internal fun IconPage(
    scrollState: ScrollState,
    hazeState: HazeState?,
    bottomInset: Dp = 0.dp,
) {
    val sections = remember { iconSections() }
    GalleryPageScaffold(
        title = tr("图标", "Icons"),
        scrollState = scrollState,
        hazeState = hazeState,
        bottomInset = bottomInset,
    ) {
        sections.forEach { (letter, icons) ->
            CardSection(title = letter) {
                SheetCard(contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        icons.chunked(4).forEach { rowIcons ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                rowIcons.forEach { (name, vector) ->
                                    IconCell(
                                        name = name,
                                        vector = vector,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                                repeat(4 - rowIcons.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun iconSections(): List<Pair<String, List<Pair<String, ImageVector>>>> =
    galleryIcons
        .groupBy { icon -> icon.first.firstOrNull()?.uppercaseChar()?.toString() ?: "#" }
        .entries
        .sortedBy { it.key }
        .map { (letter, icons) -> letter to icons.sortedBy { it.first } }

@Composable
private fun IconCell(
    name: String,
    vector: ImageVector,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.padding(vertical = 10.dp, horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = vector,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(26.dp),
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = name,
            style = FreshTextTokens.tagText,
            color = MaterialTheme.freshColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
    }
}

/** 主题页：浅 / 深预览卡、跟随系统、三态材质、九档主题色与自定义主题色、当前主题颜色 token。 */
@Composable
internal fun ThemePage(
    darkTheme: Boolean,
    themeMode: GalleryThemeMode,
    onThemeModeChange: (GalleryThemeMode) -> Unit,
    accent: AccentSpec,
    onAccentChange: (AccentSpec) -> Unit,
    materialMode: MaterialMode,
    onMaterialModeChange: (MaterialMode) -> Unit,
    scrollState: ScrollState,
    hazeState: HazeState?,
    bottomInset: Dp = 0.dp,
) {
    val accentPresets = ThemeAccent.entries
    val colorRows = colorTokenRows()
    GalleryPageScaffold(
        title = tr("主题", "Theme"),
        scrollState = scrollState,
        hazeState = hazeState,
        bottomInset = bottomInset,
    ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                ThemeModePreview(
                    title = tr("浅色", "Light"),
                    dark = false,
                    selected = !darkTheme,
                    onClick = { onThemeModeChange(GalleryThemeMode.Light) },
                    modifier = Modifier.weight(1f),
                )
                ThemeModePreview(
                    title = tr("深色", "Dark"),
                    dark = true,
                    selected = darkTheme,
                    onClick = { onThemeModeChange(GalleryThemeMode.Dark) },
                    modifier = Modifier.weight(1f),
                )
            }
            CardSection {
                SettingsCard(
                    items = listOf(
                        SettingsCardItem.Toggle(
                            label = tr("跟随系统", "Follow system"),
                            checked = themeMode == GalleryThemeMode.System,
                            onCheckedChange = { follow ->
                                onThemeModeChange(
                                    if (follow) {
                                        GalleryThemeMode.System
                                    } else if (darkTheme) {
                                        GalleryThemeMode.Dark
                                    } else {
                                        GalleryThemeMode.Light
                                    },
                                )
                            },
                        ),
                    ),
                )
            }
            CardSection(title = tr("材质", "Material")) {
                RowChoiceCard(
                    options = MaterialModeOptions.map { mode ->
                        when (mode) {
                            MaterialMode.Plain -> tr("普通", "Plain")
                            MaterialMode.Frosted -> tr("磨砂", "Frosted")
                            MaterialMode.Glass -> tr("玻璃", "Glass")
                        }
                    },
                    selectedIndex = MaterialModeOptions.indexOf(materialMode),
                    onSelect = { index -> onMaterialModeChange(MaterialModeOptions[index]) },
                )
                Text(
                    text = tr(
                        "普通为实心回退，磨砂为高斯模糊加染色，玻璃为折射加染色",
                        "Plain falls back to solid colors, frosted adds blur and tint, glass adds refraction and tint",
                    ),
                    style = MaterialTheme.freshTextStyles.noteProperty,
                    modifier = Modifier.padding(horizontal = 6.dp),
                )
            }
            CardSection(title = tr("主题色", "Accent")) {
                ColorSwatchCard(
                    colors = accentPresets.map { it.primary(darkTheme) },
                    selectedIndex = (accent as? AccentSpec.Preset)
                        ?.let { preset -> accentPresets.indexOf(preset.accent) }
                        ?: -1,
                    onSelect = { index ->
                        onAccentChange(AccentSpec.Preset(accentPresets[index]))
                    },
                )
            }
            CardSection(title = tr("自定义主题色", "Custom Accent")) {
                ColorSwatchCard(
                    colors = CustomAccentSeeds.map { seed ->
                        AccentSpec.Custom(seed).primary(darkTheme)
                    },
                    selectedIndex = (accent as? AccentSpec.Custom)
                        ?.let { custom -> CustomAccentSeeds.indexOfFirst { it == custom.seed } }
                        ?: -1,
                    onSelect = { index ->
                        onAccentChange(AccentSpec.Custom(CustomAccentSeeds[index]))
                    },
                )
            }
            CardSection(title = tr("颜色", "Colors")) {
                SheetCard(contentPadding = PaddingValues(0.dp)) {
                    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                        colorRows.forEach { row ->
                            ColorTokenRow(row)
                        }
                    }
                }
            }
    }
}

/** 自定义主题色种子：演示 [AccentSpec.Custom] 的全派生（主色、背景、次级文字等随种子联动）。 */
private val MaterialModeOptions = listOf(
    MaterialMode.Plain,
    MaterialMode.Frosted,
    MaterialMode.Glass,
)

private val CustomAccentSeeds = listOf(
    Color(0xFF7C5CFF),
    Color(0xFF00A6A6),
    Color(0xFFB85C9E),
    Color(0xFF6CA369),
)

/** 浅 / 深主题预览卡：小插图 + 标签，选中项主题色描边与主色标签（同 miuix ThemeModePreview）。 */
@Composable
private fun ThemeModePreview(
    title: String,
    dark: Boolean,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val borderColor = if (selected) primary else Color.Transparent
    Column(
        modifier = modifier
            .clip(RowShape)
            .pressClickable(shape = RowShape, scale = 1.02f, onClick = onClick)
            .padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.35f)
                .clip(RowShape)
                .background(if (dark) Color(0xFF121212) else Color(0xFFF2F4F6))
                .border(2.dp, borderColor, RowShape)
                .drawBehind {
                    val panel = if (dark) Color(0xFF2A2A2A) else Color.White
                    val line = if (dark) Color(0xFF3D3D3D) else Color(0xFFE3E6EA)
                    val padX = size.width * 0.12f
                    val panelWidth = size.width - padX * 2
                    val rowHeight = size.height * 0.16f
                    val gap = size.height * 0.08f
                    val panelRadius = CornerRadius(rowHeight / 2.6f)
                    var top = size.height * 0.16f
                    // 第一行：主色短条，代表选中项
                    drawRoundRect(
                        color = panel,
                        topLeft = Offset(padX, top),
                        size = Size(panelWidth, rowHeight),
                        cornerRadius = panelRadius,
                    )
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(padX + rowHeight * 0.5f, top + rowHeight * 0.28f),
                        size = Size(panelWidth * 0.24f, rowHeight * 0.44f),
                        cornerRadius = CornerRadius(rowHeight * 0.22f),
                    )
                    top += rowHeight + gap
                    repeat(2) {
                        drawRoundRect(
                            color = panel,
                            topLeft = Offset(padX, top),
                            size = Size(panelWidth, rowHeight),
                            cornerRadius = panelRadius,
                        )
                        drawRoundRect(
                            color = line,
                            topLeft = Offset(padX + rowHeight * 0.5f, top + rowHeight * 0.34f),
                            size = Size(panelWidth * 0.5f, rowHeight * 0.32f),
                            cornerRadius = CornerRadius(rowHeight * 0.16f),
                        )
                        top += rowHeight + gap
                    }
                },
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = FreshTextTokens.secondaryTextLarge,
            color = if (selected) primary else MaterialTheme.freshColors.secondaryText,
        )
    }
}

private class ColorTokenRow(
    val name: String,
    val color: Color,
)

@Composable
private fun colorTokenRows(): List<ColorTokenRow> {
    val scheme = MaterialTheme.colorScheme
    val colors = MaterialTheme.freshColors
    return remember(scheme, colors) {
        listOf(
            ColorTokenRow("primary", scheme.primary),
            ColorTokenRow("primaryContainer", scheme.primaryContainer),
            ColorTokenRow("background", scheme.background),
            ColorTokenRow("surface", scheme.surface),
            ColorTokenRow("onSurface", scheme.onSurface),
            ColorTokenRow("secondaryText", colors.secondaryText),
            ColorTokenRow("outline", scheme.outline),
            ColorTokenRow("error", scheme.error),
        )
    }
}

@Composable
private fun ColorTokenRow(row: ColorTokenRow) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(row.color)
                .border(1.dp, MaterialTheme.freshColors.onSurfaceCard, CircleShape),
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = row.name,
            style = FreshTextTokens.secondaryTextLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = row.color.toHexString(),
            style = FreshTextTokens.metaTextSmall,
            color = MaterialTheme.freshColors.secondaryText,
        )
    }
}

/** 颜色转 `#RRGGBB`（Wasm 无 `String.format`，手写十六进制）。 */
private fun Color.toHexString(): String {
    fun channel(value: Float): String =
        (value * 255f).roundToInt().coerceIn(0, 255).toString(16).uppercase().padStart(2, '0')
    return "#${channel(red)}${channel(green)}${channel(blue)}"
}

private class TextStyleEntry(
    val name: String,
    val style: TextStyle,
    val spec: String,
)

/** 文字页：FreshTextTokens 分组样例（样式名 + 规格 + 样例句，对应 miuix TextStylePage）。 */
@Composable
internal fun TextStylePage(
    scrollState: ScrollState,
    hazeState: HazeState?,
    bottomInset: Dp = 0.dp,
) {
    val sections = remember {
        listOf(
            Triple(
                "标题",
                "Titles",
                listOf(
                    TextStyleEntry("pageTitle", FreshTextTokens.pageTitle, "23sp SemiBold"),
                    TextStyleEntry("detailTitle", FreshTextTokens.detailTitle, "23sp SemiBold"),
                    TextStyleEntry("sheetTitle", FreshTextTokens.sheetTitle, "20sp SemiBold"),
                    TextStyleEntry("cardTitle", FreshTextTokens.cardTitle, "16sp SemiBold"),
                    TextStyleEntry("listRowTitle", FreshTextTokens.listRowTitle, "16sp SemiBold"),
                    TextStyleEntry("sectionTitle", FreshTextTokens.sectionTitle, "14sp Medium"),
                ),
            ),
            Triple(
                "正文",
                "Body",
                listOf(
                    TextStyleEntry("fieldLabel", FreshTextTokens.fieldLabel, "16sp SemiBold"),
                    TextStyleEntry("bodyValue", FreshTextTokens.bodyValue, "16sp Medium"),
                    TextStyleEntry("secondaryText", FreshTextTokens.secondaryText, "14sp Normal"),
                    TextStyleEntry("settingsDescription", FreshTextTokens.settingsDescription, "14sp Normal"),
                    TextStyleEntry("metaText", FreshTextTokens.metaText, "14sp Normal"),
                    TextStyleEntry("metaTextSmall", FreshTextTokens.metaTextSmall, "12sp Medium"),
                ),
            ),
            Triple(
                "动作",
                "Actions",
                listOf(
                    TextStyleEntry("buttonText", FreshTextTokens.buttonText, "16sp SemiBold"),
                    TextStyleEntry("textButton", FreshTextTokens.textButton, "16sp Medium"),
                    TextStyleEntry("actionLabel", FreshTextTokens.actionLabel, "14sp Medium"),
                    TextStyleEntry("tagText", FreshTextTokens.tagText, "12sp Medium"),
                    TextStyleEntry("navLabel", FreshTextTokens.navLabel, "11sp Medium"),
                ),
            ),
            Triple(
                "数字",
                "Numbers",
                listOf(
                    TextStyleEntry("statNumber", FreshTextTokens.statNumber, "23sp SemiBold"),
                    TextStyleEntry("countdownNumber", FreshTextTokens.countdownNumber, "23sp SemiBold"),
                    TextStyleEntry("dateWheelNumber", FreshTextTokens.dateWheelNumber, "32sp Medium"),
                ),
            ),
        )
    }
    val sample = tr("FreshUI 组件展示 0123", "FreshUI Showcase 0123")
    GalleryPageScaffold(
        title = tr("文字", "Typography"),
        scrollState = scrollState,
        hazeState = hazeState,
        bottomInset = bottomInset,
    ) {
            sections.forEach { (titleZh, titleEn, entries) ->
                CardSection(title = tr(titleZh, titleEn)) {
                    SheetCard(contentPadding = PaddingValues(0.dp)) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            entries.forEachIndexed { index, entry ->
                                if (index > 0) {
                                    Box(
                                        modifier = Modifier
                                            .padding(horizontal = 16.dp)
                                            .fillMaxWidth()
                                            .height(1.dp)
                                            .background(MaterialTheme.freshColors.onSurfaceCard),
                                    )
                                }
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                ) {
                                    Text(
                                        text = sample,
                                        style = entry.style,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Row(modifier = Modifier.fillMaxWidth()) {
                                        Text(
                                            text = entry.name,
                                            style = FreshTextTokens.metaTextSmall,
                                            color = MaterialTheme.freshColors.secondaryText,
                                        )
                                        Spacer(Modifier.weight(1f))
                                        Text(
                                            text = entry.spec,
                                            style = FreshTextTokens.metaTextSmall,
                                            color = MaterialTheme.freshColors.secondaryText,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
    }
}

/** 设置页：语言切换、关于头卡、技术栈与字体署名（对应 miuix SettingsPage）。 */
@Composable
internal fun SettingsPage(
    scrollState: ScrollState,
    hazeState: HazeState?,
    bottomInset: Dp = 0.dp,
) {
    GalleryPageScaffold(
        title = tr("设置", "Settings"),
        scrollState = scrollState,
        hazeState = hazeState,
        bottomInset = bottomInset,
    ) {
            CardSection(title = tr("语言", "Language")) {
                RowChoiceCard(
                    options = listOf("中文", "EN"),
                    selectedIndex = if (WebResources.language == "en") 1 else 0,
                    onSelect = { index -> WebResources.setLanguage(if (index == 0) "zh" else "en") },
                )
            }
            CardSection(title = tr("关于", "About")) {
                SettingsInfoHeaderCard(
                    title = "FreshUI",
                    description = tr(
                        "组件展示画廊，由 Compose Multiplatform 与 Kotlin/Wasm 实时渲染",
                        "Component gallery rendered live with Compose Multiplatform and Kotlin/Wasm",
                    ),
                    icon = FreshIcons.Compose,
                )
            }
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "FreshUI · Compose Multiplatform · Kotlin/Wasm",
                    style = FreshTextTokens.metaTextSmall,
                    color = MaterialTheme.freshColors.secondaryText,
                )
                Text(
                    text = tr("界面字体：MiSans（小米）", "Interface font: MiSans (Xiaomi)"),
                    style = FreshTextTokens.metaTextSmall,
                    color = MaterialTheme.freshColors.secondaryText,
                    textAlign = TextAlign.Center,
                )
            }
    }
}
