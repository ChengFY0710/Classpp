package com.fangyi.freshui.component

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalFocusManager

/**
 * 「点空白取消聚焦」：点击容器内**未被子级消费**的位置（卡片间隙、留白、尾部余量）
 * 时清除输入焦点，键盘随之收起；子级可点元素（输入框、卡片、按钮）照常消费点击、不受影响。
 *
 * 用 pointerInput + detectTapGestures 而非 clickable——同 [fieldTapHotZone]：clickable 会把
 * 整列合并成单个可点语义节点，吞掉内部输入框的可编辑语义（TalkBack 只读得到一个按钮）。
 * 子级未消费的按压（含拖动）仍由父滚动容器 / 顶栏手势接手，拖拽被消费时点击检测自动取消，
 * 不影响滚动与下拉关闭。
 *
 * 这是给 [SheetTextField] / [SheetTextArea] 一族配套的宿主能力：字段只能看到自己
 * 范围内的点击，「聚焦后点空白收起键盘」只能由承载它们的容器实现。OverlaySheet 已在
 * 两处内置：滚动内容列与顶栏（标题/空白）；钉底槽只在容器自绘规格（bottomScrim = true）
 * 时内置——自绘槽（如 AI 对话的输入栏 + 光场 headroom）不挂，否则槽会整块截走滚动列
 * 的手势，空白清焦由背后的内容列兜住。页面直排的表单需自行挂载。
 */
@Composable
internal fun Modifier.clearFocusOnTap(): Modifier {
    val focusManager = LocalFocusManager.current
    return this.pointerInput(focusManager) {
        detectTapGestures { focusManager.clearFocus() }
    }
}
