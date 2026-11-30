package com.fangyi.classpp.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 课程色降明度：RGB 同比乘 [factor]（色相与透明度不变）。
 *
 * [factor] 是**压暗后保留的亮度比例**而不是压暗量：`0.85f` = 压暗 15%，不是压到 15%。
 * 传入 1f 原样返回，传入 0f 得到同透明度的纯黑。
 *
 * 现由课表课程卡标题（反板课程色再压一档）、日程课程提醒标签与时间轴任务卡标签、
 * 桌面小组件的明快清新样式共用——同一档压暗系数，保证各处课程色标题明度一致。
 *
 * 定义在 theme 层（而非某个组件内）：颜色派生是设计系统能力，组件只允许消费。
 */
fun Color.darkened(factor: Float): Color =
    Color(red = red * factor, green = green * factor, blue = blue * factor, alpha = alpha)
