package com.fangyi.freshui.showcase

import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview

/**
 * FreshUI 组件陈列（FreshShowcase）——组件库的视觉回归基线。
 *
 * ## 为什么在 `src/debug`
 * 预览不进 release AAR：`src/main` 只放组件实现，任何演示数据、`remember` 状态、假数据都留在这里。
 * 同一个组件在浅色 / 深色各渲染一次（[Preview] 的 `uiMode` 由 `darkTheme` 参数驱动），改动前后
 * 截图即可对比。
 *
 * ## 七组
 * - 基础控件：开关、滑杆、方格选择、滚轮、色板、空态、胶囊、加载卡（[BasicControlsGallery]）
 * - 表单：输入框、搜索、地址栏、单选 / 多选、设置卡各行型、分组卡、标签、分组标题（[FormGallery]）
 * - 浮层：主浮层（含钉顶搜索条接法）、底部选择卡、淡入浮层、确认框（[OverlaySheetGallery]）
 * - 弹卡与菜单：四种底部弹卡、锚定菜单弹层、菜单卡、加载层（[OverlayMenuGallery]）
 * - 卡片：信息卡、校验横幅、待办清单卡（含侧滑动作）、AI 输入条、通用行卡、底部导航（[CardGallery]）
 * - 动效与手势：按压反馈、液态拖拽、橡皮筋过滚动、展开收起、拖动选中、弹层进出场、
 *   页面覆盖层转场、交叉切页、卡片缩小回弹与模糊浮现（[MotionGallery]）
 * - 液态玻璃：三态材质（普通 / 磨砂 / 玻璃）对照、指尖光斑 / 边光指向、形变量级
 *   （[LiquidGlassShowcase]；静态预览无采样源时材质退化为普通）
 *
 * ## 不在此陈列的 public API
 * - `clearFocusOnTap` / `fieldTapHotZone` / `menuOutsideTapDismiss` / `BackHandlerHidesKeyboard` /
 *   `groupInAlphabetOrder`：行为型 API，不产生视觉；
 * - `PopupMenuPopup`：带锚点定位的 `Popup` 窗口，静态预览不渲染窗口内容，视觉由
 *   [com.fangyi.freshui.component.PopupMenuContent] 代表。
 */

@Preview(name = "基础控件 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 2100)
@Composable
private fun BasicControlsLightPreview() = ShowcasePage(darkTheme = false) { BasicControlsGallery() }

@Preview(name = "基础控件 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 2100)
@Composable
private fun BasicControlsDarkPreview() = ShowcasePage(darkTheme = true) { BasicControlsGallery() }

@Preview(name = "表单 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 2900)
@Composable
private fun FormLightPreview() = ShowcasePage(darkTheme = false) { FormGallery() }

@Preview(name = "表单 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 2900)
@Composable
private fun FormDarkPreview() = ShowcasePage(darkTheme = true) { FormGallery() }

@Preview(name = "浮层 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 1300)
@Composable
private fun OverlaySheetLightPreview() = ShowcasePage(darkTheme = false) { OverlaySheetGallery() }

@Preview(name = "浮层 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 1300)
@Composable
private fun OverlaySheetDarkPreview() = ShowcasePage(darkTheme = true) { OverlaySheetGallery() }

@Preview(name = "弹卡与菜单 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 2500)
@Composable
private fun OverlayMenuLightPreview() = ShowcasePage(darkTheme = false) { OverlayMenuGallery() }

@Preview(name = "弹卡与菜单 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 2500)
@Composable
private fun OverlayMenuDarkPreview() = ShowcasePage(darkTheme = true) { OverlayMenuGallery() }

@Preview(name = "卡片 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 1800)
@Composable
private fun CardLightPreview() = ShowcasePage(darkTheme = false) { CardGallery() }

@Preview(name = "卡片 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 1800)
@Composable
private fun CardDarkPreview() = ShowcasePage(darkTheme = true) { CardGallery() }

@Preview(name = "动效与手势 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 2600)
@Composable
private fun MotionLightPreview() = ShowcasePage(darkTheme = false) { MotionGallery() }

@Preview(name = "动效与手势 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 2600)
@Composable
private fun MotionDarkPreview() = ShowcasePage(darkTheme = true) { MotionGallery() }

@Preview(name = "液态玻璃 · 浅色", showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 1000)
@Composable
private fun LiquidGlassLightPreview() = ShowcasePage(darkTheme = false) { LiquidGlassShowcase() }

@Preview(name = "液态玻璃 · 深色", showBackground = true, backgroundColor = 0xFF121212, widthDp = 390, heightDp = 1000)
@Composable
private fun LiquidGlassDarkPreview() = ShowcasePage(darkTheme = true) { LiquidGlassShowcase() }
