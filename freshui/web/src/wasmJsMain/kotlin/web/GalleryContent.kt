package com.fangyi.freshui.web

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.freshColors

/** 分组之间（章与章的区块间距）：沿用间距阶梯 32dp 档。 */
internal val GalleryCategorySpacing = 32.dp

/** 页首品牌标题：只留品牌标记与标题本身，不再堆统计数字与长简介。 */
@Composable
internal fun GalleryHero(modifier: Modifier = Modifier) {
    Row(
        modifier = modifier.padding(start = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BrandMark(34.dp)
        Spacer(Modifier.width(10.dp))
        Text(
            text = tr("FreshUI 展示画廊", "The FreshUI Showcase Gallery"),
            style = FreshTextTokens.pageTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 分组标题：只留组名，左缩进与 [com.fangyi.freshui.component.CardSectionTitle] 对齐。 */
@Composable
internal fun CategoryHeader(category: GalleryCategory, modifier: Modifier = Modifier) {
    Text(
        text = tr(category.titleZh, category.titleEn),
        style = FreshTextTokens.pageTitle,
        color = MaterialTheme.colorScheme.onSurface,
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 6.dp),
    )
}

/** 页脚：只留技术栈与字体署名两行小字。 */
@Composable
internal fun GalleryFooter(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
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
