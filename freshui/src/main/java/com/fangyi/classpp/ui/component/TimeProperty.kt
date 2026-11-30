package com.fangyi.classpp.ui.component

import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.ui.theme.ClassppTextTokens
import com.fangyi.classpp.ui.theme.classppTextStyles
import com.fangyi.classpp.ui.theme.tabularNumbers

/** 属性项图标尺寸：与 14sp 正文同高，图标与文字同色 */
private val TimeIconSize = 16.dp

/**
 * 时间/截止/重复属性项：图标 16dp + 文本（同色），图标与文字相距 4dp。
 * 待办时间固定 secondaryText（ic_clock）；截止时间按剩余天数取紧急色（ic_clock_alarm）；
 * 重复规则取 primary（ic_arrow_repeat）——图标与文字颜色始终一致。
 * 图标可空（收集箱两列紧凑卡的时间项不画 ic_clock，给 12sp 的窄卡省出文字宽度）。
 * 文本样式默认 [MaterialTheme.classppTextStyles.noteProperty]（14sp Normal · tnum）；紧凑卡传
 * [ClassppTextTokens.metaTextSmall]（12sp Medium / 行高 16 / tnum）。文本默认不限行数
 * （全宽卡不会触界）；窄容器（时间轴任务卡重叠分列）传 maxLines = 1 + Ellipsis，
 * 避免时刻被逐字折行。
 */
@Composable
fun TimeProperty(
    @DrawableRes icon: Int?,
    text: String,
    tint: Color,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    textStyle: TextStyle = MaterialTheme.classppTextStyles.noteProperty.tabularNumbers(),
) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icon != null) {
            Icon(
                painter = painterResource(icon),
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(TimeIconSize),
            )
        }
        Text(
            text = text,
            style = textStyle.copy(color = tint),
            maxLines = maxLines,
            overflow = overflow,
        )
    }
}
