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
 * 各 Gallery 内部由多个 `ShowcaseSection`（小节标题 + 白卡）组成，调用方需要把它放进
 * 一个纵向 `Column` 里承载。
 */
internal class GalleryCategory(
    val id: String,
    val number: String,
    val titleZh: String,
    val titleEn: String,
    val summaryZh: String,
    val summaryEn: String,
    val sectionsZh: String,
    val sectionsEn: String,
    val icon: ImageVector,
    val content: @Composable () -> Unit,
)

/** 六个分组，顺序与 `FreshShowcase.kt` 的 @Preview 分组一致。小节数与各 Gallery 的 `ShowcaseSection` 数量对齐。 */
internal fun galleryCategories(): List<GalleryCategory> = listOf(
    GalleryCategory(
        id = "basic",
        number = "01",
        titleZh = "基础控件",
        titleEn = "Basic Controls",
        summaryZh = "开关、滑杆、选择方格、色板、滚轮、空态与胶囊按钮，都是页面里反复使用的手感原语",
        summaryEn = "Switches, sliders, selection grids, swatches, wheels, empty states and pill buttons — the tactile primitives reused across every screen",
        sectionsZh = "11 个小节",
        sectionsEn = "11 sections",
        icon = FreshIcons.Settings,
        content = { BasicControlsGallery() },
    ),
    GalleryCategory(
        id = "form",
        number = "02",
        titleZh = "表单与输入",
        titleEn = "Forms & Input",
        summaryZh = "输入框、多行文本、搜索框、地址栏、单选与多选、设置卡、分组卡和标签选择",
        summaryEn = "Text fields, text areas, search, address bar, single and multi select, settings cards, group cards and tag pickers",
        sectionsZh = "15 个小节",
        sectionsEn = "15 sections",
        icon = FreshIcons.Edit,
        content = { FormGallery() },
    ),
    GalleryCategory(
        id = "overlay",
        number = "03",
        titleZh = "浮层与弹卡",
        titleEn = "Sheets & Overlays",
        summaryZh = "全屏主浮层、底部选择卡与淡入确认框，展示浮层容器与键盘、拖拽手势的完整接法",
        summaryEn = "Full-screen overlay sheet, bottom select sheet and fade-in dialogs, wired the same way host screens use them",
        sectionsZh = "3 个小节",
        sectionsEn = "3 sections",
        icon = FreshIcons.Document,
        content = { OverlaySheetGallery() },
    ),
    GalleryCategory(
        id = "popup",
        number = "04",
        titleZh = "弹卡与菜单",
        titleEn = "Popups & Menus",
        summaryZh = "锚点菜单卡、文本输入卡、数字与时间日期颜色选择卡、加载层，以及浮层里的信息卡",
        summaryEn = "Anchored menu card, text input card, number, time, date and color select cards, loading layer and in-sheet info card",
        sectionsZh = "8 个小节",
        sectionsEn = "8 sections",
        icon = FreshIcons.LayoutRowThree,
        content = { OverlayMenuGallery() },
    ),
    GalleryCategory(
        id = "card",
        number = "05",
        titleZh = "卡片与展示",
        titleEn = "Cards & Displays",
        summaryZh = "信息卡、校验横幅、待办清单卡、待办卡片、AI 输入条、底部导航，以及模糊浮现、文字模糊与让位展开三段动效",
        summaryEn = "Info card, validation banner, checklist, note card, AI input bar, bottom navigation and three motion primitives: blur reveal, blur text and reveal expandable",
        sectionsZh = "13 个小节",
        sectionsEn = "13 sections",
        icon = FreshIcons.Note,
        content = { CardGallery() },
    ),
    GalleryCategory(
        id = "glass",
        number = "06",
        titleZh = "液态玻璃",
        titleEn = "Liquid Glass",
        summaryZh = "指尖光斑、边光指向与按压形变量级，展示 Haze 玻璃材质之上的液态高光层",
        summaryEn = "Fingertip light spot, edge light direction and press deformation — the liquid highlight layer that sits on top of Haze glass",
        sectionsZh = "2 个小节",
        sectionsEn = "2 sections",
        icon = FreshIcons.PaintBrush,
        content = { LiquidGlassShowcase() },
    ),
)
