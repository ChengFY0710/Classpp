package com.fangyi.freshui.component

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import com.fangyi.freshui.component.ColorSwatchCard

/**
 * 颜色选择弹卡（BottomSelectSheet 变体）：内容为 [ColorSwatchCard] 色球阵列——逐行均布、
 * 每行球数随卡宽自适应，选中 = 外圈主题色环渐现（布局与动效全在该组件内，本壳只管骨架）。
 * 「新建标签挑颜色」等固定色板的选择场景。
 *
 * [colors] 色板可自定义，默认只放主题 Primary 一颗球；[selectedIndex] 为打开时的高亮位，
 * 越界值（含 -1 = 尚未挑过色）一律收进有效范围——-1 落到第一颗，即**默认选第一个**，
 * 保证 [onConfirm] 交回的索引恒有效（宿主按索引取色，越界会闪退）。点色球只改草稿，
 * **确认胶囊才经 [onConfirm] 交回选中的索引**——草稿在弹卡挂载期记忆，移出组合
 * （[onDismissed] 之后）重建时回到收进范围后的 [selectedIndex]。其余行为（两段式关闭、
 * 遮罩、返回键、卡片磨砂 [hazeState]、阴影参数 [shadowAlpha]）同 [BottomSelectSheet]，
 * [cancelLabel] / [confirmLabel] 由宿主给文案。
 *
 * [extraSwatch] 在色板末尾追加一颗自定义入口（如主题色的「自定义」渐变球），选中高亮与
 * 普通球一致；宿主传 [onExtraSwatch] 时点它改为回调宿主（通常用于打开二级选色卡），
 * 不进入草稿选择——该索引（`colors.size`）只可能来自打开时的高亮位，确认时原样交回。
 *
 * [onLongSelect] 透传 [ColorSwatchCard] 的长按能力（索引 + 被长按球的窗口坐标），
 * 宿主据此打开上下文菜单；长按不改草稿。宿主在弹卡打开期间改写 [colors]（如删除色球）时，
 * 草稿高亮会随 [selectedIndex] / 数量变化重新对齐，保证确认交回的索引与高亮球一致。
 *
 * [contentHazeState] 是叠在本卡之上的弹层（长按菜单等）的模糊采样源标记：色球内容
 * 挂上该状态后，菜单卡才能对色球卡自身做磨砂。必须与卡片自身的 [hazeState] 分开
 * （同一状态在采样源与效果层同时读写会形成反馈环）；删除色球等结构重写需由宿主经
 * `rememberPopupActionGate` 延后到菜单退场播完（Haze 活采样期间源结构不可重写）。
 * null = 不挂采样标记（本卡没有叠层弹窗时零开销）。
 */
@Composable
fun BottomColorSelectCard(
    visible: Boolean,
    onDismiss: () -> Unit,
    cancelLabel: String,
    confirmLabel: String,
    modifier: Modifier = Modifier,
    // 色板：默认单 Primary（跟随主题深浅取值）；宿主可传任意色集（如课程 18 色）
    colors: List<Color> = listOf(MaterialTheme.colorScheme.primary),
    selectedIndex: Int = 0,
    title: String = stringResource(R.string.color_select_title),
    shadowAlpha: Float = 0.3f,
    // 卡片磨砂的采样源（透传 [BottomSelectSheet]）：宿主把浮层内容的 HazeState 交给
    // OverlaySheet 后必须把同一状态传进来（见 BottomTextFieldCard 同名参数的说明）
    hazeState: HazeState? = null,
    // 色板末尾的自定义入口（见 KDoc）：非空时有效索引多一颗，点它只回调 [onExtraSwatch]
    extraSwatch: (@Composable () -> Unit)? = null,
    onExtraSwatch: (() -> Unit)? = null,
    // 长按回调（见 KDoc）：不传不挂长按手势；longSelectable 限定可长按的索引
    onLongSelect: ((index: Int, anchor: Rect) -> Unit)? = null,
    longSelectable: ((Int) -> Boolean)? = null,
    // 叠层弹层菜单的采样源标记（见 KDoc）：与 hazeState 分开，避免自采样
    contentHazeState: HazeState? = null,
    onConfirm: (index: Int) -> Unit,
    onDismissed: () -> Unit = {},
) {
    // 选中草稿：挂载期记忆（同滚轮卡的 WheelState），点色球即时高亮、确认才交回。
    // 初值收进有效范围：越界（含 -1 = 尚未挑过色）一律落到第一颗，确认回调拿到的
    // 索引恒有效（色板为空的极端场景钳到 0，交回值由宿主按自身色板兜底）
    val totalCount = colors.size + if (extraSwatch != null) 1 else 0
    var draftIndex by remember {
        mutableIntStateOf(selectedIndex.coerceIn(0, (totalCount - 1).coerceAtLeast(0)))
    }
    // 宿主在弹卡打开期间改写色板（如长按菜单删除已保存色）时，草稿重对齐到宿主选中态：
    // 高亮球与确认交回的索引始终一致（正常点选不改 selectedIndex，不会打断草稿）
    LaunchedEffect(selectedIndex, totalCount) {
        draftIndex = selectedIndex.coerceIn(0, (totalCount - 1).coerceAtLeast(0))
    }
    BottomSelectSheet(
        title = title,
        cancelLabel = cancelLabel,
        confirmLabel = confirmLabel,
        visible = visible,
        onDismiss = onDismiss,
        onDismissed = onDismissed,
        shadowAlpha = shadowAlpha,
        hazeState = hazeState,
        modifier = modifier,
        onConfirm = { onConfirm(draftIndex) },
    ) {
        // 内容槽横向 15dp：对齐 BottomTextFieldCard 的内容内距（色卡自带 16/14 内距，
        // 白卡衬在弹卡的磨砂玻璃上）
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 15.dp, end = 15.dp)
                .then(
                    if (contentHazeState != null) {
                        Modifier.hazeSource(contentHazeState)
                    } else {
                        Modifier
                    },
                ),
        ) {
            ColorSwatchCard(
                colors = colors,
                selectedIndex = draftIndex,
                onSelect = { index ->
                    if (index == colors.size && onExtraSwatch != null) {
                        onExtraSwatch()
                    } else {
                        draftIndex = index
                    }
                },
                extraSwatch = extraSwatch,
                onLongSelect = onLongSelect,
                longSelectable = longSelectable,
            )
        }
    }
}
