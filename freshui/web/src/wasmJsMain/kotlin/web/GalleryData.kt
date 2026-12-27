package com.fangyi.freshui.web

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.showcase.BasicControlsGallery
import com.fangyi.freshui.showcase.CardGallery
import com.fangyi.freshui.showcase.FormGallery
import com.fangyi.freshui.showcase.LiquidGlassShowcase
import com.fangyi.freshui.showcase.MotionGallery
import com.fangyi.freshui.showcase.OverlayMenuGallery
import com.fangyi.freshui.showcase.OverlaySheetGallery

/** 页面内文案：按当前语言返回中文或英文（读取 [WebResources.language] 并订阅其变化）。 */
@Composable
internal fun tr(zh: String, en: String): String =
    if (WebResources.language == "en") en else zh

/** 画廊主题模式：跟随系统 / 固定浅色 / 固定深色（对应 miuix 示例的 colorMode 开关）。 */
internal enum class GalleryThemeMode {
    System,
    Light,
    Dark,
}

/** 五个顶层页签，顺序即底栏胶囊与宽屏左侧 rail 的排列顺序。 */
internal enum class GalleryTab(
    val id: String,
    val titleZh: String,
    val titleEn: String,
    val icon: ImageVector,
) {
    Home("home", "首页", "Home", FreshIcons.Compose),
    Icons("icons", "图标", "Icons", FreshIcons.LayoutCellFour),
    Theme("theme", "主题", "Theme", FreshIcons.Color),
    Typography("typography", "文字", "Typography", FreshIcons.Edit),
    Settings("settings", "设置", "Settings", FreshIcons.Settings),
}

/**
 * 组件分组：导航元信息 + 复用 `:freshui` `src/debug` 的陈列内容。
 *
 * [content] 直接调用对应的 Gallery 函数（[BasicControlsGallery] 等），不复制任何示例代码——
 * Android Studio 预览与网页画廊看的是同一份陈列源码，组件改动只需改一处。
 * 各 Gallery 内部由多个 `ShowcaseSection`（分组标题 + 组件）组成，调用方需要把它放进
 * 一个纵向 `Column` 里承载。
 */
internal class GalleryGroup(
    val id: String,
    val titleZh: String,
    val titleEn: String,
    val descriptionZh: String,
    val descriptionEn: String,
    val icon: ImageVector,
    val content: @Composable () -> Unit,
)

/** 七个组件分组，顺序与 `FreshShowcase.kt` 的 @Preview 分组一致。 */
internal fun galleryGroups(): List<GalleryGroup> = listOf(
    GalleryGroup(
        id = "basic",
        titleZh = "基础控件",
        titleEn = "Basic Controls",
        descriptionZh = "开关、滑杆、滚轮、色板与空态",
        descriptionEn = "Switches, sliders, wheels, swatches and empty states",
        icon = FreshIcons.Settings,
        content = { BasicControlsGallery() },
    ),
    GalleryGroup(
        id = "form",
        titleZh = "表单与输入",
        titleEn = "Forms & Input",
        descriptionZh = "输入框、搜索条、选择行与设置卡",
        descriptionEn = "Text fields, search bars, choice rows and settings cards",
        icon = FreshIcons.Edit,
        content = { FormGallery() },
    ),
    GalleryGroup(
        id = "overlay",
        titleZh = "浮层与弹卡",
        titleEn = "Sheets & Overlays",
        descriptionZh = "主浮层、底部选择卡与确认框",
        descriptionEn = "Sheets, bottom selectors and dialogs",
        icon = FreshIcons.Document,
        content = { OverlaySheetGallery() },
    ),
    GalleryGroup(
        id = "popup",
        titleZh = "弹卡与菜单",
        titleEn = "Popups & Menus",
        descriptionZh = "底部弹卡、菜单卡与加载层",
        descriptionEn = "Bottom cards, menu cards and loading overlays",
        icon = FreshIcons.LayoutRowThree,
        content = { OverlayMenuGallery() },
    ),
    GalleryGroup(
        id = "card",
        titleZh = "卡片与展示",
        titleEn = "Cards & Displays",
        descriptionZh = "信息卡、待办卡、AI 输入条与通用行卡",
        descriptionEn = "Info cards, todo cards, AI input bar and rows",
        icon = FreshIcons.Note,
        content = { CardGallery() },
    ),
    GalleryGroup(
        id = "motion",
        titleZh = "动效与手势",
        titleEn = "Motion & Gestures",
        descriptionZh = "按压反馈、液态形变、弹性滚动与转场",
        descriptionEn = "Press feedback, liquid deform, rubber-band scroll and transitions",
        icon = FreshIcons.ArrowRepeat,
        content = { MotionGallery() },
    ),
    GalleryGroup(
        id = "glass",
        titleZh = "液态玻璃",
        titleEn = "Liquid Glass",
        descriptionZh = "普通、磨砂、玻璃三态材质与液态高光",
        descriptionEn = "Plain, frosted and glass materials with liquid highlights",
        icon = FreshIcons.PaintBrush,
        content = { LiquidGlassShowcase() },
    ),
)
