package com.fangyi.classpp.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.model.IsoDate
import com.fangyi.classpp.data.model.RepeatRule
import com.fangyi.classpp.data.model.RepeatType
import com.fangyi.classpp.data.model.TodoUrgency
import com.fangyi.classpp.ui.component.ClassppSlider
import com.fangyi.classpp.ui.component.ClassppSwitch
import com.fangyi.classpp.ui.component.ColorSwatchCard
import com.fangyi.classpp.ui.component.RowChoiceCard
import com.fangyi.classpp.ui.component.SettingsInfoHeaderCard
import com.fangyi.classpp.ui.component.SheetCard
import com.fangyi.classpp.ui.component.SheetInfoBanner
import com.fangyi.classpp.ui.component.SheetInfoCard
import com.fangyi.classpp.ui.component.SheetInfoEntry
import com.fangyi.classpp.ui.component.SheetInfoPillRow
import com.fangyi.classpp.ui.component.clearFocusOnTap
import com.fangyi.classpp.ui.theme.ClassppTheme
import com.fangyi.classpp.ui.theme.PageHorizontalSpacing
import com.fangyi.classpp.ui.theme.classppColors
import com.fangyi.classpp.ui.component.SheetTopAction
import kotlin.math.roundToInt
import com.fangyi.classpp.ui.component.PopupMenuCard
import com.fangyi.classpp.ui.component.PopupMenuItem
import com.fangyi.classpp.ui.component.PopupMenuSection
import com.fangyi.classpp.ui.component.SettingsCard
import com.fangyi.classpp.ui.component.SettingsCardItem
import com.fangyi.classpp.ui.component.SettingsCardwithIcon
import com.fangyi.classpp.ui.component.SettingsCardwithIconItem
import com.fangyi.classpp.ui.component.SheetPillButton
import com.fangyi.classpp.ui.component.SheetSearchField
import com.fangyi.classpp.ui.component.SheetTextArea
import com.fangyi.classpp.ui.component.SheetTextField
import com.fangyi.classpp.ui.component.SheetTextFieldGroup
import com.fangyi.classpp.ui.component.SheetTextFieldItem
import com.fangyi.classpp.ui.component.BottomColorSelectCard
import com.fangyi.classpp.ui.component.BottomNumberSelectCard
import com.fangyi.classpp.ui.component.BottomSelectSheet
import com.fangyi.classpp.ui.component.BottomTimeSelectCard
import com.fangyi.classpp.ui.component.TagChoosingCard
import com.fangyi.classpp.ui.component.TagItem
import com.fangyi.classpp.ui.component.WebAddressBar
import androidx.compose.ui.res.stringResource

/** 设计稿四态与各卡片的快速预览（Android Studio 中直接查看）。 */
@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetTextFieldPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetTextField(
            label = "课程名",
            value = "",
            onValueChange = {},
            placeholder = "微积分 I-2",
        )
        SheetTextField(
            label = "课程名",
            value = "微积分 I-2",
            onValueChange = {},
        )
        // 超宽自动换行：值区宽度固定，行卡长高、上下内距不变
        SheetTextField(
            label = "课程名",
            value = "微积分 I-2微积分 I-2微积分 I-2微积分 I-2微积分 I-2",
            onValueChange = {},
        )
        SheetTextField(
            label = "课程名",
            value = "",
            onValueChange = {},
            isError = true,
        )
        SheetTextField(
            label = "教师",
            value = "XX 老师",
            onValueChange = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetTextFieldGroupPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 两行卡：60dp 下限判在整卡，各行按自然高堆叠、行间无缝
        SheetTextFieldGroup(
            fields = listOf(
                SheetTextFieldItem(
                    label = "教师",
                    value = "XX 老师",
                    onValueChange = {},
                ),
                SheetTextFieldItem(
                    label = "上课地点",
                    value = "学武楼 C201",
                    onValueChange = {},
                ),
            ),
        )
        // 单行 Group：与旧单卡等高（60dp）
        SheetTextFieldGroup(
            fields = listOf(
                SheetTextFieldItem(
                    label = "课表名",
                    value = "",
                    onValueChange = {},
                    placeholder = "2024-2025 秋季",
                ),
            ),
        )
        // 任一行报错：整卡红描边压过聚焦蓝
        SheetTextFieldGroup(
            fields = listOf(
                SheetTextFieldItem(
                    label = "教师",
                    value = "",
                    onValueChange = {},
                    placeholder = "XX 老师",
                    isError = true,
                ),
                SheetTextFieldItem(
                    label = "上课地点",
                    value = "学武楼 C201",
                    onValueChange = {},
                ),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetSearchFieldPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 空值：灰色占位文字、无清空钮；点入后蓝色聚焦描边生长
        SheetSearchField(
            value = "",
            onValueChange = {},
            placeholder = "搜索学校或适配名称",
            clearContentDescription = "清除搜索",
        )
        // 有值：蓝色输入文字 + 右侧清空钮（按压圆内提亮放大）
        SheetSearchField(
            value = "厦门大学",
            onValueChange = {},
            placeholder = "搜索学校或适配名称",
            clearContentDescription = "清除搜索",
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun WebAddressBarPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 空值：灰色 globe + 占位，右侧不显示按钮；点入后蓝色聚焦描边生长
        WebAddressBar(
            value = "",
            onValueChange = {},
            onOpen = {},
            placeholder = "输入网址",
            desktopMode = true,
            onDesktopModeChange = {},
        )
        // 已输入、尚未跳转：右侧 primary 前往箭头
        WebAddressBar(
            value = "https://jw.xmu.edu.cn",
            onValueChange = {},
            onOpen = {},
            placeholder = "输入网址",
            desktopMode = true,
            onDesktopModeChange = {},
        )
        // 已跳转、未聚焦：右侧 primary 更多按钮（点击弹出 UA 菜单）
        WebAddressBar(
            value = "https://jw.xmu.edu.cn",
            onValueChange = {},
            onOpen = {},
            openedUrl = "https://jw.xmu.edu.cn",
            desktopMode = true,
            onDesktopModeChange = {},
        )
        // 加载中：左侧 globe 换成 primary 加载圆环，右侧保持更多
        WebAddressBar(
            value = "https://jw.xmu.edu.cn",
            onValueChange = {},
            onOpen = {},
            openedUrl = "https://jw.xmu.edu.cn",
            loading = true,
            desktopMode = true,
            onDesktopModeChange = {},
        )
        // 识别中只读态：状态文案走 fieldValue primary 色，右侧 more 保留但不可点
        WebAddressBar(
            value = "https://jw.xmu.edu.cn",
            onValueChange = {},
            onOpen = {},
            openedUrl = "https://jw.xmu.edu.cn",
            statusText = "AI正在识别，可能会花费较长时间",
            readOnly = true,
            desktopMode = true,
            onDesktopModeChange = {},
        )
        // 固定入口页：地址只读展示，右侧 more 仍可点（切换手机 / 电脑版 UA）
        WebAddressBar(
            value = "https://jw.xmu.edu.cn/student/course",
            onValueChange = {},
            onOpen = {},
            openedUrl = "https://jw.xmu.edu.cn/student/course",
            addressEditable = false,
            desktopMode = true,
            onDesktopModeChange = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun RowChoiceCardPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RowChoiceCard(
            options = listOf("全选", "单周", "双周"),
            selectedIndex = 0,
            onSelect = {},
        )
        RowChoiceCard(
            options = listOf("全选", "单周", "双周"),
            selectedIndex = null,
            onSelect = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun TimeRangeChoicePreview() = ClassppTheme {
    // 「无 / 全天 / 时段」整卡可交互：选「时段」展开滑块（RowChoiceCard 展开插槽的实际用法）；
    // 下方两张静态卡对照设计稿：常规间距 8:00–18:00、贴靠态 17:59–18:00
    var choice by remember { mutableStateOf(2) }
    var range by remember { mutableStateOf(780 to 1260) } // 13:00–21:00
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        RowChoiceCard(
            options = listOf("无", "全天", "时段"),
            selectedIndex = choice,
            onSelect = { choice = it },
            expandContent = if (choice == 2) {
                {
                    TimeRangeSlider(
                        startMinutes = range.first,
                        endMinutes = range.second,
                        onRangeChange = { start, end -> range = start to end },
                    )
                }
            } else {
                null
            },
        )
        SheetCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(6.dp)) {
            TimeRangeSlider(
                startMinutes = 480,
                endMinutes = 1080,
                onRangeChange = { _, _ -> },
                modifier = Modifier.weight(1f),
            )
        }
        SheetCard(modifier = Modifier.fillMaxWidth(), contentPadding = PaddingValues(6.dp)) {
            TimeRangeSlider(
                startMinutes = 1079,
                endMinutes = 1080,
                onRangeChange = { _, _ -> },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetInfoCardPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetInfoCard(
            entries = listOf(
                SheetInfoEntry("教师", "XX 老师"),
                SheetInfoEntry("上课地点", "学武楼 C201"),
            ),
        )
        // 值超宽自动换行：卡片长高、上下边距不变、label 垂直居中
        SheetInfoCard(
            entries = listOf(
                SheetInfoEntry("教师", "XX 老师"),
                SheetInfoEntry("上课地点", "学武楼学武楼学武楼学武楼学武楼学武楼学武楼学武楼"),
            ),
        )
        // 图标槽（24dp + 12dp 间距，同 SettingsCardwithIcon）+ 值自定义颜色：
        // 不传 icon 的行仍不渲染图标元素，槽位为空时 label 起点与旧版一致
        SheetInfoCard(
            entries = listOf(
                SheetInfoEntry(
                    label = "教师",
                    value = "XX 老师",
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_flag_regular),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                ),
                SheetInfoEntry(
                    label = "上课地点",
                    value = "学武楼 C201",
                    icon = {
                        Icon(
                            painter = painterResource(R.drawable.ic_location),
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp),
                        )
                    },
                ),
                // 值色覆盖：默认主题 primary，传色后只换颜色、字号字重不变
                SheetInfoEntry(
                    label = "上课周数",
                    value = "第 1-16 周",
                    valueColor = MaterialTheme.classppColors.secondaryText,
                ),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetInfoPillRowPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            // 浮层滚动内容列自带 PageHorizontalSpacing，这里补上以还原真实横向位置
            .padding(horizontal = PageHorizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 课程编辑 / 详情浮层的三枚位置胶囊：胶囊左缘比卡片再内缩 3dp
        SheetInfoPillRow(values = listOf("周一", "第 2 节", "08:00 - 09:40"))
        // 跨节课程：节次胶囊带上起止
        SheetInfoPillRow(values = listOf("周三", "第 3-4 节", "10:00 - 11:40"))
        // 英文 / 系统大字号放不下时自动换行（FlowRow），不挤出屏幕
        SheetInfoPillRow(values = listOf("Wednesday", "Periods 3-4", "10:00 - 11:40"))
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetTextAreaPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SheetTextArea(
            value = "",
            onValueChange = {},
            placeholder = "点击输入添加备注",
        )
        SheetTextArea(
            value = "",
            onValueChange = {},
            isError = true,
        )
        SheetTextArea(
            value = "这是备注这是备注这是备注这是备注这是备注这是备注这是备注这是备注" +
                "这是备注这是备注这是备注这是备注这是备注这是备注这是备注这是备注这是备注" +
                "这是备注这是备注这是备注",
            onValueChange = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun ClassppSwitchPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ClassppSwitch(
            checked = true,
            onCheckedChange = {},
        )
        ClassppSwitch(
            checked = false,
            onCheckedChange = {},
        )
        ClassppSwitch(
            checked = true,
            onCheckedChange = null,
            enabled = false,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun ClassppSliderPreview() = ClassppTheme {
    // 受控组件：预览自持状态，可直接拖动
    var middleDefault by remember { mutableStateOf(0.25f) }
    var quarterDefault by remember { mutableStateOf(0.55f) }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // 默认值在中点
        ClassppSlider(
            value = middleDefault,
            onValueChange = { middleDefault = it },
            defaultValue = 0.5f,
            modifier = Modifier.fillMaxWidth(),
        )
        // 默认值在 1/4 处
        ClassppSlider(
            value = quarterDefault,
            onValueChange = { quarterDefault = it },
            defaultValue = 0.25f,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SettingsCardSliderPreview() = ClassppTheme {
    // 复刻设计图：卡一单滑块行（label + 右上当前值），卡二滑块组（label + 两行「值 + 滑条」）
    var single by remember { mutableStateOf(0.35f) }
    var volume by remember { mutableStateOf(0.6f) }
    var brightness by remember { mutableStateOf(0.4f) }
    fun percent(v: Float) = "${(v * 100).roundToInt()}%"
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SettingsCard(
            items = listOf(
                SettingsCardItem.Slider(
                    label = "设置项label",
                    value = single,
                    onValueChange = { single = it },
                    valueText = percent(single),
                    defaultValue = 0.5f,
                ),
            ),
        )
        SettingsCard(
            items = listOf(
                SettingsCardItem.SliderGroup(
                    label = "设置项label",
                    lines = listOf(
                        SettingsCardItem.SliderGroup.Line(
                            value = volume,
                            onValueChange = { volume = it },
                            valueText = percent(volume),
                            defaultValue = 0.5f,
                        ),
                        SettingsCardItem.SliderGroup.Line(
                            value = brightness,
                            onValueChange = { brightness = it },
                            valueText = percent(brightness),
                            defaultValue = 0.75f,
                        ),
                    ),
                ),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 1100)
@Composable
private fun SettingsCardPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 单行导航
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav("设置项label") {},
            ),
        )
        // 单行开关
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle("设置项label", checked = true, onCheckedChange = {}),
            ),
        )
        // 值 + 导航：右侧展示当前设置项的值（primary 色）
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav(
                    label = "设置项label",
                    value = "设置项的值",
                    onClick = {},
                ),
            ),
        )
        // 选择行：点行弹出菜单
        SettingsCard(
            items = listOf(
                SettingsCardItem.Select(
                    label = "结束节次",
                    value = "2",
                    items = (1..5).map { it to "第 $it 节" },
                    selectedId = 2,
                    onPick = {},
                ),
            ),
        )
        // 自定义行：尾部槽位放任意控件（节次卡加减按钮 / 时间胶囊同款）
        SettingsCard(
            items = listOf(
                SettingsCardItem.Custom(
                    label = "设置项label",
                    trailing = {
                        androidx.compose.material3.Text(
                            text = "操作",
                            color = MaterialTheme.colorScheme.primary,
                        )
                    },
                ),
            ),
        )
        // 纯文字行：trailing 缺省无尾部控件，标题与描述撑满整行宽（无尾部避让间隙）
        SettingsCard(
            items = listOf(
                SettingsCardItem.Custom(
                    label = "设置项label",
                    description = "纯文字行的说明文字，右侧没有图标与值，标题与描述撑满整行宽度",
                ),
            ),
        )
        // 多行导航
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav("设置项label") {},
                SettingsCardItem.Nav("设置项label") {},
            ),
        )
        // 多行开关
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle("设置项label", checked = true, onCheckedChange = {}),
                SettingsCardItem.Toggle("设置项label", checked = true, onCheckedChange = {}),
                SettingsCardItem.Toggle("设置项label", checked = true, onCheckedChange = {}),
            ),
        )
        // 多行导航 + 行距：rowSpacing > 0 时行间留白（四周边距不变，间隙不可点）
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav("设置项label") {},
                SettingsCardItem.Nav("设置项label") {},
            ),
            rowSpacing = 12.dp,
        )
        // 描述 + 导航
        SettingsCard(
            items = listOf(
                SettingsCardItem.Nav(
                    label = "设置项label",
                    description = "描述性文字描述性文字描述性文字",
                    onClick = {},
                ),
            ),
        )
        // 描述 + 开关：描述超宽自动换行，行卡长高
        SettingsCard(
            items = listOf(
                SettingsCardItem.Toggle(
                    label = "设置项label",
                    description = "描述性文字描述性文字描述性文字描述性文" +
                        "字描述性文字描述性文字",
                    checked = true,
                    onCheckedChange = {},
                ),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 640)
@Composable
private fun SettingsCardwithIconPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 单行导航
        SettingsCardwithIcon(
            items = listOf(
                SettingsCardwithIconItem(R.drawable.ic_paint_brush, "设置项label") {},
            ),
        )
        // 双行导航
        SettingsCardwithIcon(
            items = listOf(
                SettingsCardwithIconItem(R.drawable.ic_paint_brush, "设置项label") {},
                SettingsCardwithIconItem(R.drawable.ic_paint_brush, "设置项label") {},
            ),
        )
        // 三行导航
        SettingsCardwithIcon(
            items = listOf(
                SettingsCardwithIconItem(R.drawable.ic_paint_brush, "设置项label") {},
                SettingsCardwithIconItem(R.drawable.ic_paint_brush, "设置项label") {},
                SettingsCardwithIconItem(R.drawable.ic_paint_brush, "设置项label") {},
            ),
        )
        // 值 + 导航：右侧展示当前设置项的值（primary 色）
        SettingsCardwithIcon(
            items = listOf(
                SettingsCardwithIconItem(
                    icon = R.drawable.ic_paint_brush,
                    label = "设置项label",
                    value = "设置项的值",
                    onClick = {},
                ),
            ),
        )
        // 描述 + 导航：描述超宽自动换行，行卡长高
        SettingsCardwithIcon(
            items = listOf(
                SettingsCardwithIconItem(
                    icon = R.drawable.ic_paint_brush,
                    label = "设置项label",
                    description = "描述性文字描述性文字描述性文字描述性文" +
                        "字描述性文字描述性文字",
                    onClick = {},
                ),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SettingsInfoHeaderCardPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = PageHorizontalSpacing, vertical = 16.dp),
    ) {
        // 信息头部卡：渐变图标 + 居中标题/说明，卡高随说明行数自适应（两行时 159dp）
        SettingsInfoHeaderCard(
            icon = R.drawable.ic_arrow_sync_circle,
            title = "同步你的厦大账号",
            description = "使用厦门大学统一身份认证，即可同步作业、测验等相关待办",
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun ColorSwatchCardPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ColorSwatchCard(
            colors = listOf(
                Color(0xFFB1C4EE),
                Color(0xFF81D689),
                Color(0xFF98D651),
                Color(0xFFE3C160),
                Color(0xFFEBB8A7),
                Color(0xFFCBBCF0),
                Color(0xFF7CD3D0),
                Color(0xFFEDB5C9),
            ),
            selectedIndex = 0,
            onSelect = {},
        )
        // 顶栏胶囊按钮
        SheetPillButton(
            label = "确认",
            icon = R.drawable.ic_checkmark_circle,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            onClick = {},
        )
        SheetPillButton(
            label = "取消",
            icon = R.drawable.ic_dismiss_circle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            iconAtEnd = true,
            onClick = {},
        )
        SheetPillButton(
            label = "删除",
            icon = R.drawable.ic_delete_filled,
            containerColor = MaterialTheme.colorScheme.error,
            contentColor = MaterialTheme.colorScheme.onError,
            iconAtEnd = true,
            onClick = {},
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun TagChoosingCardPreview() = ClassppTheme {
    // 预览内模拟宿主数据流：标签列表/选中集合都在内存，输入新增、点击选中、长按删除皆可交互。
    // 新增标签恒用 Primary（颜色选择器接入前的默认色）。
    val primaryColor = MaterialTheme.colorScheme.primary
    val errorColor = MaterialTheme.colorScheme.error
    val userTags = remember {
        mutableStateListOf(
            TagItem("紧急", primaryColor),
            TagItem("本周", Color(0xFF22B14C)),
            TagItem("实验报告", Color(0xFFE3C160)),
            TagItem("复习", errorColor),
        )
    }
    // 课程标签的宿主映射示例：激活课表课程按名去重 + 课程卡配色（CourseColor.barColor 的色值）
    val courseTags = listOf(
        TagItem("高等数学", Color(0xFFB1C4EE)),
        TagItem("大学英语", Color(0xFF81D689)),
        TagItem("数据结构", Color(0xFF98D651)),
        TagItem("大学物理", Color(0xFFE3C160)),
        TagItem("有机化学", Color(0xFFEBB8A7)),
        TagItem("毛概", Color(0xFFCBBCF0)),
    )
    var selected by remember { mutableStateOf(setOf("紧急")) }
    val onAddTag: (String, Long?) -> Unit = { name, colorArgb ->
        // 未挑色（null = 跟随主题）落到 Primary；onPickColor 默认空实现，颜色球不可交互
        userTags.add(TagItem(name, colorArgb?.let { Color(it) } ?: primaryColor))
    }
    // 删除时同步从选中集合移除：选中键是标签名，残留会让同名新标签带着选中态复活
    val onDeleteTag: (String) -> Unit = { name ->
        userTags.removeAll { it.name == name }
        selected = selected - name
    }

    // clearFocusOnTap：点空白失焦提交输入（真实宿主 OverlaySheet 内容列已内置，此处对齐）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp)
            .clearFocusOnTap(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TagChoosingCard(
            deleteLabel = stringResource(R.string.edit_delete),
            userTags = userTags,
            courseTags = courseTags,
            selectedNames = selected,
            onSelectionChange = { selected = it },
            onAddTag = onAddTag,
            onDeleteTag = onDeleteTag,
        )
        // 展开态：课程标签 FlowRow 换行显示
        TagChoosingCard(
            deleteLabel = stringResource(R.string.edit_delete),
            userTags = userTags,
            courseTags = courseTags,
            selectedNames = selected,
            onSelectionChange = { selected = it },
            onAddTag = onAddTag,
            onDeleteTag = onDeleteTag,
            initialCourseExpanded = true,
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun UrgentFlagCardPreview() = ClassppTheme {
    // 设计稿五态：每张卡固定一个当前档位，右侧展示其余四档旗标
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TodoUrgency.entries.forEach { urgency ->
            UrgentFlagCard(selected = urgency, onSelect = {})
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun PopupMenuCardPreview() = ClassppTheme {
    // 设计稿左图：排序菜单两分组（组间分割线）；下方附单组形态（无分割线）
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        PopupMenuCard(
            sections = listOf(
                PopupMenuSection(
                    items = listOf(
                        PopupMenuItem("时间", checked = true, onClick = {}),
                        PopupMenuItem("截止日期", onClick = {}),
                        PopupMenuItem("地点", onClick = {}),
                        PopupMenuItem("标签", onClick = {}),
                        PopupMenuItem("紧急程度", onClick = {}),
                    ),
                ),
                PopupMenuSection(
                    showDivider = true,
                    items = listOf(
                        PopupMenuItem("升序", checked = true, onClick = {}),
                        PopupMenuItem("降序", onClick = {}),
                    ),
                ),
            ),
        )
        PopupMenuCard(
            sections = listOf(
                PopupMenuSection(
                    items = listOf(
                        PopupMenuItem("时间", checked = true, onClick = {}),
                        PopupMenuItem("截止日期", onClick = {}),
                    ),
                ),
            ),
        )
        // 图标型菜单（待办详情标题行更多菜单）：行首 24dp 图标；置灰项 = negative 色、不可点
        PopupMenuCard(
            sections = listOf(
                PopupMenuSection(
                    items = listOf(
                        PopupMenuItem(
                            label = "添加到日历",
                            icon = R.drawable.ic_calendar_regular,
                            onClick = {},
                        ),
                        PopupMenuItem(
                            label = "开启倒计时",
                            icon = R.drawable.ic_hourglass_half,
                            onClick = {},
                        ),
                        // 无截止日期：置灰 + 不吃点击
                        PopupMenuItem(
                            label = "开启倒计时",
                            icon = R.drawable.ic_hourglass_half,
                            enabled = false,
                        ),
                    ),
                ),
            ),
        )
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 640)
@Composable
private fun DateSelectionCardPreview() = ClassppTheme {
    // 设计稿四态：无（值模式）/ 快捷选项（选项模式）/ 自定义+每周（静态）/ 自定义+每天（全交互，
    // 自定义日期行接真实的滚轮日期弹窗托管，代码同 NewTodoSheet）
    var interactiveValue by remember {
        mutableStateOf<DateSelection>(DateSelection.Custom(IsoDate.of(2026, 10, 3), RepeatRule(type = RepeatType.Daily)))
    }
    var interactiveExpanded by remember { mutableStateOf(false) }
    var dateMounted by remember { mutableStateOf(false) }
    var dateVisible by remember { mutableStateOf(false) }
    var dateInitial by remember { mutableStateOf(IsoDate.today()) }
    var dateCallback by remember { mutableStateOf<((IsoDate) -> Unit)?>(null) }
    Box {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            DateSelectionCard(
                value = DateSelection.None,
                expanded = false,
                onValueChange = {},
                onExpandedChange = {},
                // 静态展示卡：不接弹窗
                onCustomDatePickRequest = { _, _ -> },
                onRepeatEditRequest = { _, _, _ -> },
            )
            DateSelectionCard(
                value = DateSelection.None,
                expanded = true,
                onValueChange = {},
                onExpandedChange = {},
                onCustomDatePickRequest = { _, _ -> },
                onRepeatEditRequest = { _, _, _ -> },
            )
            DateSelectionCard(
                value = DateSelection.Custom(IsoDate.of(2026, 10, 3), RepeatRule(type = RepeatType.Weekly)),
                expanded = false,
                onValueChange = {},
                onExpandedChange = {},
                onCustomDatePickRequest = { _, _ -> },
                onRepeatEditRequest = { _, _, _ -> },
            )
            DateSelectionCard(
                value = interactiveValue,
                expanded = interactiveExpanded,
                onValueChange = { interactiveValue = it },
                onExpandedChange = { interactiveExpanded = it },
                onCustomDatePickRequest = { initialDate, onPicked ->
                    dateInitial = initialDate
                    dateCallback = onPicked
                    dateMounted = true
                    dateVisible = true
                },
                onRepeatEditRequest = { _, _, _ -> },
            )
        }
        if (dateMounted) {
            BottomDateSelectCard(
                visible = dateVisible,
                onDismiss = { dateVisible = false },
                onDismissed = {
                    dateMounted = false
                    dateCallback = null
                },
                initialDate = dateInitial,
                onConfirm = { date ->
                    dateVisible = false
                    dateCallback?.invoke(date)
                    dateCallback = null
                },
            )
        }
    }
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 500)
@Composable
private fun BottomSelectSheetPreview() = ClassppTheme {
    // 骨架预览：内容槽放一个占位块，看顶栏双胶囊、居中标题、圆角与上下间距
    BottomSelectSheet(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        title = "标题",
        onDismiss = {},
        content = {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
            )
        },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 500)
@Composable
private fun BottomTimeSelectCardPreview() = ClassppTheme {
    // 时间选择弹窗：拖动滚轮可看渐隐缩放与橡皮筋，确认/取消走 BottomSelectSheet 顶栏
    BottomTimeSelectCard(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        visible = true,
        onDismiss = {},
        onConfirm = { _, _ -> },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 500)
@Composable
private fun BottomDateSelectCardPreview() = ClassppTheme {
    // 日期选择弹窗：日轮天数随年月联动（滚到 4 月看 30 天），确认回调 IsoDate
    BottomDateSelectCard(
        visible = true,
        onDismiss = {},
        initialDate = IsoDate.of(2026, 8, 27),
        onConfirm = { },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 500)
@Composable
private fun BottomNumberSelectCardPreview() = ClassppTheme {
    // 数值选择弹窗（横向滚轮）：左右拖动看渐隐缩放与橡皮筋，范围可调（此处 1..30 周）
    BottomNumberSelectCard(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        visible = true,
        onDismiss = {},
        title = "选择周数",
        valueRange = 1..30,
        initialValue = 16,
        onConfirm = { },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390, heightDp = 500)
@Composable
private fun BottomColorSelectCardPreview() = ClassppTheme {
    // 颜色选择弹窗：色球逐行均布（色板越宽每行越多），点色球换高亮、确认交回索引；
    // 色板为 ColorSwatchCardPreview 同款 8 色示例（生产默认单 Primary）
    BottomColorSelectCard(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        visible = true,
        onDismiss = {},
        colors = listOf(
            Color(0xFFB1C4EE),
            Color(0xFF81D689),
            Color(0xFF98D651),
            Color(0xFFE3C160),
            Color(0xFFEBB8A7),
            Color(0xFFCBBCF0),
            Color(0xFF7CD3D0),
            Color(0xFFEDB5C9),
        ),
        selectedIndex = 2,
        onConfirm = { },
    )
}

@Preview(showBackground = true, backgroundColor = 0xFFF2F4F6, widthDp = 390)
@Composable
private fun SheetInfoBannerPreview() = ClassppTheme {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(PageHorizontalSpacing),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // 单行：条高 40dp，整组居中
        SheetInfoBanner(text = "课程占 3-3 节, 占 1 节")
        // 换行：条高随行数增长，行首左对齐，图标随文字块垂直居中
        SheetInfoBanner(text = "课程占 1-2 节，跨 2 节课程占 1-2 节，跨 2 节课程占 1-2 节")
        // 错误态：图标与文字统一 Error 红（调课/调休浮层底部校验提示）
        SheetInfoBanner(text = "第 2 周 周三 第 1-2 节与「大学物理 B（上）」冲突", isError = true)
    }
}
