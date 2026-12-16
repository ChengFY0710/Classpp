package com.fangyi.freshui.theme

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 全宽页面（设置页、各浮层）内容的横向边距：内容卡片与屏幕两侧的距离。
 * 设置页（SettingsScreen）与浮层骨架（OverlaySheet，含其顶栏按钮行）共用，
 * 保证两处的卡片宽度一致——改这一个值，两侧同步。
 */
val PageHorizontalSpacing: Dp = 12.dp

/**
 * 卡片分组（CardSection）与待办列表逐卡项（TodoList 挂在每张卡 item 底部的内距）内的
 * 纵向**卡间距（卡↔卡）**。
 * 两个场景共用它作默认值，设置页与各浮层（加课面板、新建待办、课表设置）都取默认，
 * 不再逐处覆盖——改这一个值，全局卡片节奏同步。
 *
 * 「标题↔首卡」已与它解耦，另走 [CardSectionTitleSpacing]（当前卡↔卡 10dp、标题↔首卡 8dp，两个独立值）。
 */
val CardSectionSpacing: Dp = 10.dp

/**
 * 卡片分组**标题与其下方内容（首卡）**之间的间距：CardSection 与待办列表分组头
 * （NoteCardSectionHeader，内置在头组件里）共用。
 * 与 [CardSectionSpacing]（卡↔卡）是两个独立值——想让标题更贴近或更远离内容，
 * 只改这一个，卡片之间的节奏不受影响。
 */
val CardSectionTitleSpacing: Dp = 8.dp

/**
 * 浮层滚动内容里**顶层块之间的间距**：所有 OverlaySheet 的内容列统一用它（加课面板、
 * 新建/编辑待办、选择分组、待办详情、待办分组、新建课表、切换课表、课表设置、课程详情）。
 *
 * 顶层块按浮层内容规范一律是 `CardSection`（见其 KDoc）——成组的卡片列表与孤块
 * （输入框、单张卡片）都收进分组，唯二的例外是直接的文本内容与待办标签行，它们也按本值
 * 与相邻分组相隔。
 *
 * 与组内间距的分工：分组的**组内**「卡↔卡」是 [CardSectionSpacing]、「标题↔首卡」是
 * [CardSectionTitleSpacing]（当前卡↔卡 10dp、标题↔首卡 8dp），这里是**组与组之间**（以及组与组外的裸元素
 * 之间）的 18dp——组内节奏与组间节奏分开，两个维度各自独立。
 * 与设置页的 [SettingsSectionSpacing] 同值（18dp），全应用组与组之间共用一套节奏。
 * 课程详情卡片单独设置10dp，其余统一使用SheetSectionSpacingBetween变量
 */
val SheetSectionSpacingBetween: Dp = 18.dp

/**
 * 设置类页面的**分组间距**：设置根页 / 个性化 / 通知与提醒的内容分组之间用它。
 * 与浮层（OverlaySheet）顶层块的 [SheetSectionSpacingBetween] 同值（18dp），两侧节奏一致；
 * 两个 token 仍按场景分开，便于日后单独调整。
 *
 * 两档分工：分组内「卡↔卡」是 [CardSectionSpacing]（10dp）、「标题↔首卡」是
 * [CardSectionTitleSpacing]（8dp）；组与组之间（浮层顶层块 / 设置页分组）统一取 18dp
 * （课程详情卡片单独设置10dp，其余统一使用SheetSectionSpacingBetween变量）。
 */
val SettingsSectionSpacing: Dp = 18.dp

/**
 * 浮层顶栏（OverlaySheet）与底部弹出选择卡（BottomSelectSheet）顶栏按钮行的横向边距。
 * 刻意大于内容的 [PageHorizontalSpacing]（12dp）：胶囊贴边更收、与卡片左缘不齐平
 * （设计如此）——两处顶栏按钮行共用，改这一个值同步。
 */
internal val TopBarRowHorizontalPadding: Dp = 15.dp

/**
 * 浮层行卡与设置卡统一行高（行高下限）：单行输入框（SheetTextField）与信息展示框
 * （SheetInfoCard）按它取 `heightIn(min)`；多行输入卡（SheetTextFieldGroup）与设置卡
 * （SettingsCard、SettingsCardwithIcon）以它为**整卡**行高下限——单行仍为 60dp，
 * 多行时各行按自然高无缝堆叠，保证各卡等高；
 * 系统字体放大时行高同步增长，等高关系依旧成立。
 * 例外：输入值超宽自动换行时输入行卡按行数长高（上下内距不变），其余卡维持此高度。
 */
val SheetFieldHeight: Dp = 60.dp

/**
 * 行卡（浮层行卡、设置卡及同规格卡片）标准内距，两个值成对使用：
 * `padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical)`。
 * SheetCard 的默认 `SheetCardPadding`、SheetTextField、SettingsCard(withIcon)、SelectCard、
 * TagChoosingCard、BottomTextFieldCard、DateSelectionCard、UrgentFlagCard、GroupCard、
 * NoteCard 与各浮层属性行共用——改这一组，全部行卡内距同步。
 *
 * 分工：[SheetFieldHeight] 管行高下限，本组管内容到卡缘的内距；[PageHorizontalSpacing]
 * 是卡片到屏幕的边距，不混用。待办顶栏胶囊内距（TodoTopBar 的 PillInnerPadding 16dp）
 * 是独立场景，不走本组。
 */

/** 行卡横向内距 */
val RowCardPaddingHorizontal: Dp = 16.dp

/** 行卡纵向内距 */
val RowCardPaddingVertical: Dp = 14.dp

/**
 * 编辑/展开动作块的共享几何：课表编辑顶栏（ScheduleEditBar）、待办编辑顶栏
 * （TodoEditBar）与待办常规顶栏的展开动作行（TodoTopBar）的「图标在上、文字在下」
 * 动作块逐项共用——改这里的值，三处同步。
 */

/** 动作图标边长 */
val EditActionIconSize: Dp = 30.dp

/** 动作图标与其下方 14sp Medium 标签的间距 */
val EditActionLabelGap: Dp = 5.dp

/** 动作块的水平内边距 */
val EditActionInnerPadding: Dp = 8.dp

/** 动作行高度：纵向「图标 + 标签」块在其中垂直居中，上下留出呼吸空间 */
val EditActionBarHeight: Dp = 64.dp

/** 动作行上方的留白：编辑栏在状态栏 inset 之外再加，待办展开动作行与上方胶囊行之间 */
val EditBarTopPadding: Dp = 6.dp

/**
 * 弹层卡壳（弹出菜单、周数选择卡等）**四周的投影留白**：Popup 窗口内卡片四周留出的透明
 * 区域，供柔影向外扩散而不被窗口边缘裁切，同时充当液态拖拽形变的外溢余量（放大 /
 * 位移后的卡缘不切边）。左右与顶部取本值。
 *
 * 只描述几何、不含业务语义，故随间距令牌放在 theme 层；卡片落位由安全区钳位，留白
 * 允许随窗口悬出屏幕外。
 */
val CardShadowPadding: Dp = 64.dp

/**
 * 弹层卡壳**底部的投影留白**：投影向下延伸最多，底部单独加大透明留白，防止被 Popup
 * 窗口下缘裁切（菜单族与 [CardShadowPadding] 成对使用）。
 */
val CardShadowBottomPadding: Dp = 96.dp
