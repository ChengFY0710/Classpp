package com.fangyi.freshui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.SheetCardShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.tabularNumbers

/** 标题与分割线、分割线与信息行之间的纵向留白：与弹出菜单分割线的上下 8dp 同款 */
private val TitleDividerVerticalPadding = 8.dp

/** 信息条目之间的分隔符：左右各留一个空格，视觉上不贴字 */
private const val InfoSeparator = " | "

/** 「更多」图标的绘制边长：24dp 标准图标档（超出布局盒居中绘制） */
private val ActionIconSize = 24.dp

/** 「更多」图标的布局盒边长：与信息行文行高（20dp）同档，图标溢出绘制、不撑高信息行 */
private val ActionIconSlotSize = 20.dp

/** 信息文本与右侧「更多」图标的间距：文字折行时留出呼吸，不贴图标 */
private val ActionIconSpacing = 12.dp

/**
 * 标题信息卡：一张白卡内自上而下排「标题 + 分割线 + 信息行」，用于浮层顶部的主标题
 * 与其下摘要（课程详情：课程名与星期 / 节次 / 起止时间；待办详情：待办名与标签）。
 *
 * - 卡片配方与 [SheetInfoCard] 同族：同样的 [SheetCardShape]、[MaterialTheme.colorScheme.surface]
 *   白底与 [SheetCardPadding] 内距（水平 16 / 垂直 14）；
 * - 标题：走 [FreshTextTokens.titleInfoCardTitle]（23sp SemiBold、字距 0.5sp，字号与
 *   [FreshTextTokens.detailTitle] 一致）+ `onSurface`，过长自动换行、不截断；
 * - 分割线：1dp + `freshColors.onSurfaceCard` 以 50% 不透明度绘制（颜色配方同弹出菜单分割线），
 *   上下各留 [TitleDividerVerticalPadding]（8dp），横向铺满卡片内容区（不额外内缩，卡片内距已收 16）；
 * - 信息行：[infos] 各项以 ` | ` 连接后排布（超宽自然折行），走 [FreshTextTokens.secondaryTextSmall]
 *   + 等宽数字（14sp Normal）；每一项的颜色可经 [infoColors] 按下标分别指定（缺项与未传的项
 *   回落 `freshColors.secondaryText`，如待办详情按各标签色分别着色），` | ` 分隔符恒为
 *   `freshColors.secondaryText`；
 * - 右侧「更多」图标按钮：[onActionClick] 非空时，信息行最右侧固定显示
 *   [FreshIcons.MoreHorizontal] 图标（`primary` 着色，24dp 绘制在 20dp 布局盒内居中溢出，
 *   不撑高信息行）、无涟漪、按压有缩放与提亮（`pressClickable`，[CircleShape]）；无障碍描述由
 *   [actionContentDescription] 传入；[infos] 为空时按钮仍显示（分割线与信息行照常占位，
 *   按钮靠右）；
 * - 菜单锚点：[actionMenu] 槽位渲染在图标按钮的同一 [Box] 内（与按钮共用命中区），宿主把
 *   `PopupMenuPopup` 一类的弹层放进来即可按按钮边界定位（同原图标式「更多」按钮的锚点约定）。
 *
 * 卡片本体与信息行纯展示（无点击、焦点与动效）；交互只在图标按钮上。文案全部由调用方传入，
 * 组件不内置任何文案。
 */
@Composable
public fun TitleInfoCard(
    title: String,
    infos: List<String>,
    modifier: Modifier = Modifier,
    infoColors: List<Color> = emptyList(),
    onActionClick: (() -> Unit)? = null,
    actionContentDescription: String? = null,
    actionMenu: @Composable () -> Unit = {},
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(SheetCardShape)
            .background(MaterialTheme.colorScheme.surface)
            .padding(SheetCardPadding),
    ) {
        Text(
            text = title,
            style = FreshTextTokens.titleInfoCardTitle,
            color = MaterialTheme.colorScheme.onSurface,
        )
        if (infos.isNotEmpty() || onActionClick != null) {
            HorizontalDivider(
                modifier = Modifier.padding(vertical = TitleDividerVerticalPadding),
                color = MaterialTheme.freshColors.onSurfaceCard.copy(alpha = 0.5f),
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (infos.isNotEmpty()) {
                    // 各项按 [infoColors] 下标着色；分隔符不包 SpanStyle，沿用 Text 基色 secondaryText
                    val infoText = buildAnnotatedString {
                        infos.forEachIndexed { index, info ->
                            if (index > 0) append(InfoSeparator)
                            val itemColor = infoColors.getOrNull(index)
                            if (itemColor != null) {
                                withStyle(SpanStyle(color = itemColor)) { append(info) }
                            } else {
                                append(info)
                            }
                        }
                    }
                    Text(
                        text = infoText,
                        style = FreshTextTokens.secondaryTextSmall.tabularNumbers(),
                        color = MaterialTheme.freshColors.secondaryText,
                        modifier = Modifier.weight(1f),
                    )
                    if (onActionClick != null) {
                        Spacer(Modifier.width(ActionIconSpacing))
                    }
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (onActionClick != null) {
                    // 菜单锚点：弹层与图标按钮同在一个 Box 内，锚点窗口坐标即按钮命中区
                    Box(
                        modifier = Modifier
                            .pressClickable(
                                shape = CircleShape,
                                role = Role.Button,
                                onClick = onActionClick,
                            )
                            .clip(CircleShape)
                            .size(ActionIconSlotSize),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = FreshIcons.MoreHorizontal,
                            contentDescription = actionContentDescription,
                            tint = MaterialTheme.colorScheme.primary,
                            // 固定 24dp 绘制、不参与 Row 高度量测（布局盒仍是 20dp）
                            modifier = Modifier.requiredSize(ActionIconSize),
                        )
                        actionMenu()
                    }
                }
            }
        }
    }
}
