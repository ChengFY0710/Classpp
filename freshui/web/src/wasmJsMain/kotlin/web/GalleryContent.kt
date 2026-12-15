package com.fangyi.freshui.web

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fangyi.freshui.theme.FreshSans
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.SettingsCardShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.kyant.shapes.RoundedRectangle

/** 一组统计口径：数字 + 双语标签。数字与 `freshui/README.md` 的文档基线一致。 */
private class StatItem(val value: String, val label: String)

/** 页首主视觉：渐变底卡、标题、说明与四项统计。宽屏四列、窄屏两列。 */
@Composable
internal fun GalleryHero(compact: Boolean, modifier: Modifier = Modifier) {
    val colorScheme = MaterialTheme.colorScheme
    val stats = listOf(
        StatItem("53", tr("公开组件", "Public composables")),
        StatItem("111", tr("矢量图标", "Vector icons")),
        StatItem("8", tr("档主题色", "Accent presets")),
        StatItem("45", tr("组双语文案", "Bilingual string sets")),
    )
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(
                Brush.linearGradient(
                    listOf(
                        colorScheme.primary.copy(alpha = 0.16f),
                        colorScheme.surface,
                        colorScheme.surface,
                    ),
                ),
            )
            .border(1.dp, MaterialTheme.freshColors.onSurfaceCard, SettingsCardShape)
            .padding(
                horizontal = if (compact) 20.dp else 28.dp,
                vertical = if (compact) 22.dp else 28.dp,
            ),
    ) {
        Column {
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(colorScheme.primaryContainer)
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            ) {
                Text(
                    text = "FRESHUI SHOWCASE",
                    style = FreshTextTokens.metaTextSmall.copy(letterSpacing = 1.2.sp),
                    color = colorScheme.primary,
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = tr("FreshUI 展示画廊", "The FreshUI Showcase Gallery"),
                style = TextStyle(
                    fontFamily = FreshSans,
                    fontSize = if (compact) 26.sp else 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    lineHeight = if (compact) 32.sp else 38.sp,
                    letterSpacing = (-0.5).sp,
                ),
                color = colorScheme.onSurface,
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = tr(
                    "Classpp 的设计系统与通用组件库，53 个公开组件、111 个矢量图标与完整的深浅主题，全部由 Compose 实时渲染在浏览器画布里",
                    "The design system and component library behind Classpp — 53 public composables, 111 vector icons and complete light and dark theming, rendered live in your browser by Compose for Web",
                ),
                style = FreshTextTokens.settingsDescription,
                color = MaterialTheme.freshColors.secondaryText,
            )
            Spacer(Modifier.height(22.dp))
            if (compact) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(stats[0], Modifier.weight(1f))
                        StatTile(stats[1], Modifier.weight(1f))
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        StatTile(stats[2], Modifier.weight(1f))
                        StatTile(stats[3], Modifier.weight(1f))
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    stats.forEach { item -> StatTile(item, Modifier.weight(1f)) }
                }
            }
        }
    }
}

@Composable
private fun StatTile(item: StatItem, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RowShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.freshColors.onSurfaceCard, RowShape)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(
            text = item.value,
            style = FreshTextTokens.statNumber,
            color = MaterialTheme.colorScheme.primary,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = item.label,
            style = FreshTextTokens.metaTextSmall,
            color = MaterialTheme.freshColors.secondaryText,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** 分组标题：序号徽标 + 组名 + 小节数胶囊，下方一行说明。 */
@Composable
internal fun CategoryHeader(category: GalleryCategory, modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .height(24.dp)
                    .clip(RoundedRectangle(8.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .padding(horizontal = 8.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = category.number,
                    style = FreshTextTokens.metaTextSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(10.dp))
            Text(
                text = tr(category.titleZh, category.titleEn),
                style = FreshTextTokens.pageTitle,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier
                    .height(22.dp)
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.freshColors.onSurfaceCard, PillShape)
                    .padding(horizontal = 9.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = tr(category.sectionsZh, category.sectionsEn),
                    style = FreshTextTokens.metaTextSmall,
                    color = MaterialTheme.freshColors.secondaryText,
                )
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(
            text = tr(category.summaryZh, category.summaryEn),
            style = FreshTextTokens.settingsDescription,
            color = MaterialTheme.freshColors.secondaryText,
        )
    }
}

/** 页脚：一条细线 + 渲染说明。 */
@Composable
internal fun GalleryFooter(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(MaterialTheme.freshColors.onSurfaceCard),
        )
        Spacer(Modifier.height(18.dp))
        Text(
            text = "FreshUI · Compose Multiplatform · Kotlin/Wasm",
            style = FreshTextTokens.metaTextSmall,
            color = MaterialTheme.freshColors.secondaryText,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr(
                "本页所有组件都由 :freshui 的同一份源码在浏览器中实时渲染",
                "Every component on this page is rendered live from the same :freshui sources",
            ),
            style = FreshTextTokens.secondaryTextSmall,
            color = MaterialTheme.freshColors.secondaryText,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = tr("界面字体：MiSans（小米）", "Interface font: MiSans (Xiaomi)"),
            style = FreshTextTokens.metaTextSmall,
            color = MaterialTheme.freshColors.secondaryText,
            textAlign = TextAlign.Center,
        )
    }
}
