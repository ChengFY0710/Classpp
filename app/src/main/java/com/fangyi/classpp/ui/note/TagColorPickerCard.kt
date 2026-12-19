package com.fangyi.classpp.ui.note

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.ui.components.HsvSquare
import com.fangyi.classpp.ui.components.HueBar
import com.fangyi.classpp.ui.components.toHsv
import com.fangyi.freshui.component.ActionRowCard
import com.fangyi.freshui.component.BottomSelectSheet
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.SheetCardPadding
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.SheetCardShape
import dev.chrisbanes.haze.HazeState

private val PickerSquareHeight = 150.dp
private val HueBarHeight = 22.dp
private val PreviewFramePadding = 12.dp
private val TagPreviewIconSize = 14.dp

/** 预览胶囊未选中态底色透明度：与 TagChoosingCard 的胶囊未选中态同规格 */
private const val TagPreviewBackgroundAlpha = 0.1f

/**
 * 自定义标签色选色卡（[BottomSelectSheet] 变体，本页私有）：HSV 色板（饱和/明度二维）
 * + 色相条 + 标签胶囊配色预览。
 *
 * 草稿式：拖动/点选只改卡内 HSV 草稿，预览区实时展示未选中（标签色 10% 底 + 标签色字）
 * 与选中（标签色实心底 + 白字）两种胶囊取色，**确认胶囊才经 [onConfirm] 交回种子色**；
 * 宿主收起弹卡、等退场播完再回写新标签颜色草稿，弹卡不会在退场途中先变色。
 * 取消/遮罩/返回键放弃草稿；重开时以 [initialColor] 重新取 HSV 初值。
 *
 * 分组末尾的「保存自定义颜色」行动作卡把当前草稿种子经 [onSaveRequested] 交宿主：
 * 宿主收起本卡、退场播完再打开颜色命名输入弹卡（命名确认后保存到已保存标签色库并应用）。
 * 其余行为（两段式关闭、遮罩、键盘收起、卡片磨砂 [hazeState]、阴影参数）同
 * [BottomSelectSheet]。
 */
@Composable
internal fun TagColorPickerCard(
    visible: Boolean,
    initialColor: Color,
    onDismiss: () -> Unit,
    onConfirm: (Color) -> Unit,
    onSaveRequested: (seed: Color) -> Unit,
    modifier: Modifier = Modifier,
    onDismissed: () -> Unit = {},
    hazeState: HazeState? = null,
    shadowAlpha: Float = 0.3f,
) {
    val initialHsv = remember(initialColor) { initialColor.toHsv() }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var saturation by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    val draft = Color.hsv(hue, saturation, value)
    BottomSelectSheet(
        cancelLabel = stringResource(R.string.settings_cancel),
        confirmLabel = stringResource(R.string.edit_confirm),
        title = stringResource(R.string.tag_color_custom_title),
        visible = visible,
        onDismiss = onDismiss,
        onDismissed = onDismissed,
        shadowAlpha = shadowAlpha,
        hazeState = hazeState,
        modifier = modifier,
        onConfirm = { onConfirm(draft) },
    ) {
        // 三部分收进同一个分组：纵向节奏统一走 CardSection 的默认间距
        CardSection(
            modifier = Modifier
                .fillMaxWidth()
                // 与 BottomColorSelectCard 的内容内距对齐（色卡自带 16/14 内距）
                .padding(horizontal = 15.dp),
        ) {
            TagColorPreview(seed = draft)
            HsvSquare(
                hue = hue,
                saturation = saturation,
                value = value,
                onPick = { pickedSaturation, pickedValue ->
                    saturation = pickedSaturation
                    value = pickedValue
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(PickerSquareHeight),
            )
            HueBar(
                hue = hue,
                onPick = { hue = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(HueBarHeight),
            )
            // 保存入口：行动作白卡（主题色 / 课程色选色卡同款）；宿主收起本卡后再开命名弹卡
            ActionRowCard(
                label = stringResource(R.string.appearance_accent_save_action),
                icon = FreshIcons.AddCircleRegular,
                enabled = true,
                onClick = { onSaveRequested(draft) },
            )
        }
    }
}

/**
 * 标签胶囊配色预览：按草稿种子展示未选中与选中两种胶囊取色（与 TagChoosingCard 的
 * 胶囊规格同源），当前主题下即时反映所选颜色。
 */
@Composable
private fun TagColorPreview(seed: Color) {
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SheetCardShape)
            .background(scheme.background)
            // 外层是页面底样张的画框，保持 12dp；14/16 只用于内层卡片与其内容
            .padding(PreviewFramePadding),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RowShape)
                .background(scheme.surface)
                .padding(SheetCardPadding),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // 未选中态：标签色 10% 底 + 标签色字
            TagPreviewCapsule(
                label = stringResource(R.string.tag_color_custom_preview_label),
                color = seed,
                selected = false,
            )
            // 选中态：标签色实心底 + 白字（标签胶囊选中态恒白，颜色规范 6.5 例外）
            TagPreviewCapsule(
                label = stringResource(R.string.tag_color_custom_preview_selected),
                color = seed,
                selected = true,
            )
        }
    }
}

@Composable
private fun TagPreviewCapsule(label: String, color: Color, selected: Boolean) {
    val contentColor = if (selected) Color.White else color
    Row(
        modifier = Modifier
            .clip(PillShape)
            .background(if (selected) color else color.copy(alpha = TagPreviewBackgroundAlpha))
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Icon(
            imageVector = FreshIcons.Tag,
            contentDescription = null,
            tint = contentColor,
            modifier = Modifier.size(TagPreviewIconSize),
        )
        Text(
            text = label,
            style = FreshTextTokens.secondaryTextSmall.copy(color = contentColor),
        )
    }
}
