package com.fangyi.freshui.web

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.showcase.BasicControlsGallery
import com.fangyi.freshui.showcase.CardGallery
import com.fangyi.freshui.showcase.FormGallery
import com.fangyi.freshui.showcase.LiquidGlassShowcase
import com.fangyi.freshui.showcase.OverlayMenuGallery
import com.fangyi.freshui.showcase.OverlaySheetGallery

/** 页面内文案：按当前语言返回中文或英文（读取 [WebResources.language] 并订阅其变化）。 */
@Composable
internal fun tr(zh: String, en: String): String =
    if (WebResources.language == "en") en else zh

/**
 * 展示画廊的一个分组：导航元信息 + 复用 `:freshui` `src/debug` 的陈列内容。
 *
 * [content] 直接调用对应的 Gallery 函数（[BasicControlsGallery] 等），不复制任何示例代码——
 * Android Studio 预览与网页画廊看的是同一份陈列源码，组件改动只需改一处。
 * 各 Gallery 内部由多个 `ShowcaseSection`（分组标题 + 组件）组成，调用方需要把它放进
 * 一个纵向 `Column` 里承载。
 */
internal class GalleryCategory(
    val id: String,
    val titleZh: String,
    val titleEn: String,
    val icon: ImageVector,
    val content: @Composable () -> Unit,
)

/** 六个分组，顺序与 `FreshShowcase.kt` 的 @Preview 分组一致。 */
internal fun galleryCategories(): List<GalleryCategory> = listOf(
    GalleryCategory(
        id = "basic",
        titleZh = "基础控件",
        titleEn = "Basic Controls",
        icon = FreshIcons.Settings,
        content = { BasicControlsGallery() },
    ),
    GalleryCategory(
        id = "form",
        titleZh = "表单与输入",
        titleEn = "Forms & Input",
        icon = FreshIcons.Edit,
        content = { FormGallery() },
    ),
    GalleryCategory(
        id = "overlay",
        titleZh = "浮层与弹卡",
        titleEn = "Sheets & Overlays",
        icon = FreshIcons.Document,
        content = { OverlaySheetGallery() },
    ),
    GalleryCategory(
        id = "popup",
        titleZh = "弹卡与菜单",
        titleEn = "Popups & Menus",
        icon = FreshIcons.LayoutRowThree,
        content = { OverlayMenuGallery() },
    ),
    GalleryCategory(
        id = "card",
        titleZh = "卡片与展示",
        titleEn = "Cards & Displays",
        icon = FreshIcons.Note,
        content = { CardGallery() },
    ),
    GalleryCategory(
        id = "glass",
        titleZh = "液态玻璃",
        titleEn = "Liquid Glass",
        icon = FreshIcons.PaintBrush,
        content = { LiquidGlassShowcase() },
    ),
)
