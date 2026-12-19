package com.fangyi.freshui.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxColors
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.NoteCardShape
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowCardPaddingHorizontal
import com.fangyi.freshui.theme.RowCardPaddingVertical
import com.fangyi.freshui.theme.SheetFieldHeight
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.theme.tabularNumbers
import com.kyant.shapes.RoundedRectangle
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * 属性行横向间距：时间项之间、时间项与首个标签之间取 [PropertySpacing]（12dp）；
 * 标签之间取 [TagSpacing]（8dp，标签带底更耐紧）。FlowRow 的行距只能统一一个值，
 * 所以行距取 TagSpacing、时间项各带 [TimeItemEndPadding] 末位内距把间距补回 PropertySpacing。
 */
private val PropertySpacing = 12.dp
private val TagSpacing = 4.dp
private val TimeItemEndPadding = PropertySpacing - TagSpacing

private val FlagIconSize = 25.dp

/** 已删除样式的撤回按钮：图标 24dp，按压反馈视觉盒与勾选框同规格（36dp，见卡片右侧；交互命中区 48dp 在外层） */
private val RestoreIconSize = 24.dp

/** 勾选框/撤回按钮的按压反馈与裁剪形状（6dp 小圆角，≤6dp 直接用 RoundedRectangle）：文件级复用，避免每次重组新建 */
private val NoteCardActionShape = RoundedRectangle(6.dp)

/** 标签胶囊底 **/
private val TagChipShape = PillShape
private val TagChipPadding = 8.dp
private val TagChipVerticalPadding = 3.dp

/** 标题与属性行的纵向间距 */
private val TitlePropertySpacing = 2.dp

/**
 * 倒计时（[CountdownLabel]）：数字 [FreshTextTokens.countdownNumber] 半粗突出，单位与「逾期」
 * 前缀 [FreshTextTokens.countdownUnit] 收小；倒计时与右侧内容列相距 [CountdownEndSpacing]（沿用紧急旗后的节奏）。
 */
private val CountdownEndSpacing = 12.dp

/**
 * 倒计时完成退场的左移幅度（CountdownExitSlot）：标签淡出时向卡边漂移的距离——
 * 收在 16dp 卡横向内距内，不会被卡片 clip 裁掉。
 */
private val CountdownExitSlide = 12.dp

/**
 * 打卡进度条（[CheckInProgressBar]）：高 6dp、通栏贴卡底——内容区高度不变、整卡 +6dp；
 * 填充头部（右端）取半高圆角，左端直角由卡片形状的 clip 自然裁出，未填充段不画（卡面即轨道）。
 */
private val CheckInBarHeight = 6.dp
private val CheckInBarHeadRadius = 3.dp

/**
 * 单枚标签胶囊：标签色 10% 圆角底 + 标签名（文字取标签色）——无图标、纯文字胶囊。
 * 标签色由调用方按 [color] 注入（标签选择卡挑选的颜色 / 课程卡配色；缺省主题 Primary）。
 * 底加水平内距（8dp）与上下内距（3dp，计入布局高度、撑起所在行）。
 * 卡片属性行（[NoteCard]）与待办详情浮层共用同一形态；外层间距由调用方排布。
 */
@Composable
internal fun TagChip(tag: String, color: Color = MaterialTheme.colorScheme.primary) {
    Text(
        text = tag,
        style = FreshTextTokens.tagChip.copy(color = color),
        modifier = Modifier
            .clip(TagChipShape)
            .background(color.copy(alpha = 0.1f))
            .padding(
                horizontal = TagChipPadding,
                vertical = TagChipVerticalPadding,
            ),
    )
}

/**
 * 来源徽标：外部同步的待办在属性行显示来源（课程中心场景 = 课程名）——形态与 [TagChip]
 * 同构（10% 圆角底 + 同款内距），配色取中性 secondaryText：与用户标签的标签色文字一眼区分。
 */
@Composable
internal fun SourceBadge(label: String) {
    val color = MaterialTheme.freshColors.secondaryText
    Row(
        modifier = Modifier
            .clip(TagChipShape)
            .background(color.copy(alpha = 0.12f))
            .padding(
                start = TagChipPadding,
                end = TagChipPadding,
                top = TagChipVerticalPadding,
                bottom = TagChipVerticalPadding,
            ),
    ) {
        Text(
            text = label,
            style = FreshTextTokens.tagChip.copy(color = color),
        )
    }
}

/**
 * 左侧倒计时：[days] ≥ 0 显「N天」（今天即 0 天）；< 0 显「逾期N天」（数字取绝对值）。
 * 文案取整句占位符模板（中英各一条，语序随语言，不用首尾空格拼接），按占位符拆成
 * 前缀 / 数字 / 后缀三段：数字半粗、前后缀收小，三段同一个 [tint]（与右侧截止时间同色，
 * 见 [NoteCard.countdownDays]）；混排字号拼进同一个 Text，基线天然对齐（锁 1 行，
 * 避免单位被挤到下一行）。
 */
@Composable
private fun CountdownLabel(
    days: Long,
    tint: Color,
) {
    val template = stringResource(
        if (days < 0) R.string.note_countdown_overdue else R.string.note_countdown_days,
    )
    val number = abs(days).toString()
    val prefix = template.substringBefore(CountdownNumberPlaceholder)
    val suffix = template.substringAfter(CountdownNumberPlaceholder)
    val unitStyle = SpanStyle(fontSize = FreshTextTokens.countdownUnit.fontSize)
    val text = buildAnnotatedString {
        if (prefix.isNotEmpty()) {
            withStyle(unitStyle) { append(prefix) }
        }
        withStyle(
            SpanStyle(
                fontSize = FreshTextTokens.countdownNumber.fontSize,
                fontWeight = FreshTextTokens.countdownNumber.fontWeight,
            ),
        ) {
            append(number)
        }
        if (suffix.isNotEmpty()) {
            withStyle(unitStyle) { append(suffix) }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.freshTextStyles.noteProperty.copy(color = tint).tabularNumbers(),
        maxLines = 1,
    )
}

/** 倒计时整句模板里的数字占位符（见 `note_countdown_days` / `note_countdown_overdue`） */
private const val CountdownNumberPlaceholder = "%1\$s"

/**
 * 倒计时进出场槽位（编排见 [NoteCard] 内的注释块）：[slotProgress] 1→0 时槽位宽度从
 * 内容自然宽（标签 + [CountdownEndSpacing]）收缩到 0——右区内容列 weight(1f) 由布局
 * 自动跟随左移；内容本体按 [labelProgress] 向左漂移 [CountdownExitSlide] 并淡出。
 * 两个进度分开驱动，「标签先走、内容跟随」的错拍由调用方编排保证。放开 minWidth，
 * 混排 Text 才能在 Row 的约束下取到固有宽。
 */
@Composable
private fun CountdownExitSlot(
    days: Long,
    tint: Color,
    labelProgress: Float,
    slotProgress: Float,
) {
    Row(
        modifier = Modifier.layout { measurable, constraints ->
            val placeable = measurable.measure(constraints.copy(minWidth = 0))
            layout(
                width = (placeable.width * slotProgress).roundToInt(),
                height = placeable.height,
            ) {
                placeable.placeRelative(0, 0)
            }
        },
    ) {
        Row(
            modifier = Modifier.graphicsLayer {
                alpha = labelProgress
                translationX = -CountdownExitSlide.toPx() * (1f - labelProgress)
            },
        ) {
            CountdownLabel(days = days, tint = tint)
            Spacer(Modifier.width(CountdownEndSpacing))
        }
    }
}

/**
 * 左侧打卡进度：[percent] 0..100——数字半粗突出、「%」收小，与 [CountdownLabel] 同一套
 * 混排字号与基线口径（锁 1 行）。[tint] 取截止配色（见 [NoteCard.checkInPercent]），
 * 与卡底进度条同色。
 */
@Composable
private fun CheckInPercentLabel(
    percent: Int,
    tint: Color,
) {
    val percentUnit = stringResource(R.string.note_countdown_percent_unit)
    val text = buildAnnotatedString {
        withStyle(
            SpanStyle(
                fontSize = FreshTextTokens.countdownNumber.fontSize,
                fontWeight = FreshTextTokens.countdownNumber.fontWeight,
            ),
        ) {
            append(percent.toString())
        }
        withStyle(SpanStyle(fontSize = FreshTextTokens.countdownUnit.fontSize)) { append(percentUnit) }
    }
    Text(
        text = text,
        style = MaterialTheme.freshTextStyles.noteProperty.copy(color = tint).tabularNumbers(),
        maxLines = 1,
    )
}

/**
 * 卡底打卡进度条：通栏 [CheckInBarHeight]（6dp），填充宽度按 [percent] 比例，颜色取 [color]
 * （截止配色）。头部（右端）圆角 [CheckInBarHeadRadius]、左端直角——贴卡底左缘，圆角交给
 * 外层的卡片 clip 统一裁出；[percent] ≤ 0 时只占位不画（未填充段即卡面，无独立轨道）。
 */
@Composable
private fun CheckInProgressBar(
    percent: Int,
    color: Color,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(CheckInBarHeight)
            .drawBehind {
                val safePercent = percent.coerceIn(0, 100)
                if (safePercent <= 0) return@drawBehind
                val fillWidth = size.width * (safePercent / 100f)
                val headRadius = CornerRadius(CheckInBarHeadRadius.toPx())
                drawPath(
                    path = Path().apply {
                        addRoundRect(
                            RoundRect(
                                rect = Rect(Offset.Zero, Size(fillWidth, size.height)),
                                topLeft = CornerRadius.Zero,
                                topRight = headRadius,
                                bottomRight = headRadius,
                                bottomLeft = CornerRadius.Zero,
                            ),
                        )
                    },
                    color = color,
                )
            },
    )
}

/**
 * 待办卡片：左侧倒计时（可选）+ 标题 + 属性行（待办时间、截止时间、标签，自动换行）+ 右侧紧急旗帜与勾选框。
 *
 * - 颜色全部取自主题：卡片底 surface，标题 fieldLabel（onSurface），旗帜色由调用方映射，
 *   勾选框 primary；
 * - [flagColor] 紧急旗标颜色：null 不画旗（默认），非空画 25dp 旗标——颜色由调用方按业务
 *   档位映射（宿主的紧急程度枚举 → error / urgentOrange / urgentYellow / urgentGreen / secondaryText）；
 * - [tagColors] 标签配色表（标签名 → 颜色）：标签胶囊底取标签色 10% 透明、文字取
 *   标签色（标签选择卡未选中胶囊同款）。配色由调用方从标签库解析（用户标签颜色Argb；
 *   课程标签取与主题相反的课程卡配色）；表里没有的名字回落主题 Primary；
 * - [sourceLabel] 来源徽标（外部同步的待办，如课程中心的课程名）：与标签胶囊同构但取
 *   中性 secondaryText、无图标，排在重复规则之后、用户标签之前；null 不渲染；
 * - [time] 待办时间（已格式化文本，如 "12:30"、"明天 14:00-16:00"）：ic_clock 图标
 *   18dp + 文本，图标与文字均 secondaryText；
 * - [deadline] 截止时间（已格式化文本，如 "今天 8:00"、"3/12 6:00"）：ic_clock_alarm
 *   图标 18dp + 文本，图标与文字同取 [deadlineColor]（调用方按剩余天数映射紧急色）；
 * - [repeat] 重复规则（已格式化文本，如 "每天"、"自定义"）：ic_arrow_repeat 图标 18dp +
 *   文本，图标与文字均 primary，排在待办时间、截止时间之后、标签之前；
 * - [countdownDays] 左侧倒计时，开关即是否传值（见 [CountdownLabel]）：非 null 时在内容列
 *   左侧画倒计时，≥0 显「N天」、<0 显「逾期N天」，取色直接复用 [deadlineColor]——与右侧
 *   截止时间同色同逻辑；null（用户关闭 / 无截止日期）整个元素不渲染、不占位；
 *   完成态（[completed] = true）同样不渲染、不占位——但不是瞬时增删：标记完成后标签
 *   「左移淡出」退场、槽位收拢让右区内容跟随左移，取消完成反向入场（见 CountdownExitSlot）；
 *   若 [countdownDays] 本身变 null（浮层里关掉开关）则维持旧口径直接收场，不走动画；
 * - [checkInPercent] 打卡模式完成进度（0..100，调用方按自己的数据计算）：非 null
 *   时左区显示「XX%」（混排字号同倒计时：数字 23sp 半粗、单位 14sp）+ 卡底通栏 6dp 进度条，
 *   两者同取 [deadlineColor]（蓝 → 黄 → 橙 → 红，与截止倒计时同源）。打卡形态下倒计时让位
 *   不渲染（即使 [countdownDays] 有值）；进度与完成态无关——系列收口停在最后一期时照显
 *   100%。null（默认）整卡与原有形态完全一致：无进度条、无额外高度；
 * - 各时间项缺席时均不占位，属性行整体走 FlowRow，放不下自动换行；
 * - 行内横向间距：时间项之间、时间项与首个标签之间 12dp，标签之间 8dp（见 [PropertySpacing] /
 *   [TagSpacing]——FlowRow 行距统一取后者，时间项靠末位内距补差）；
 * - [completed] 完成态：标题划线置灰（时间/标签/旗帜不变），勾选框选中——切换带过渡
 *   动画（颜色渐变 + 删除线按进度自绘「划过去」，取消完成反向擦除，见 titleStyle 处）；
 *   左区倒计时随完成「左移淡出」退场、右区内容跟随左移（即使 [countdownDays] 有值），
 *   取消完成后反向入场恢复；
 * - [overdue] 逾期态：标题标红（theme 的 error，时间/标签/旗帜不变）；完成态优先于逾期态；
 * - [deleted] 已删除样式（最近删除页）：右侧勾选框换成 24dp 撤回按钮（ic_arrow_reset，
 *   theme 的 error 色），点按回调 [onRestore]；其余样式与普通卡完全一致——唯一区别是右侧；
 *   该样式下 [onCheckedChange] 不参与渲染；
 * - [archived] 已归档样式（已归档页）：与已删除样式同构——右侧勾选框换成 24dp 取消归档
 *   按钮（同 ic_arrow_reset「放回」图形，取 primary 蓝与回收站撤回按钮的 error 红区分语义），
 *   点按回调 [onUnarchive]；与 [deleted] 互斥（调用方只传其一），该样式下 [onCheckedChange]
 *   同样不参与渲染；
 * - 时间、截止、重复与标签全缺席时卡片仍有 60dp 最小高度，不塌成纯文字高度；
 * - [swipe] 侧滑动作（见 [NoteCardSwipe]）：非 null 时卡片包进侧滑层——左右滑呼出删除/
 *   置顶动作卡，双阈值结算（不足展开阈值回弹复位、越过执行阈值松手即执行、展开态
 *   动作卡可点按、点卡片主体收起）；null（默认）不加层，卡片与原来完全一致；
 * - [selected] 编辑态选中（传非 null 即进入选中形态）：选中卡画 2dp Primary 描边——宽度与
 *   透明度共用同一条 150ms 进度动画「生长+淡入」（与 SheetTextField 聚焦蓝框同规格）；
 *   右侧勾选框同时转纯展示（保留完成态视觉、不拦截点击），整卡任意位置单击即切换选中
 *   （onClick 由调用方接「切换选中」）；null（默认）无选中形态，卡片与原来完全一致；
 * - [onLongClick] 长按回调（待办列表长按进编辑页的入口）：与 onClick 同时非 null 时手势
 *   从 pressClickable 换成 pressFeedback + combinedClickable 手动配对（长按需自建按压源）；
 *   null（默认）维持纯单击；
 * - [verticalPadding] 主体行上下内距：默认 [RowCardPaddingVertical]（整卡形态的 14dp 节奏）；
 *   多条待办合并一张外卡的形态传 12dp，行距按合并卡节奏收紧；
 * - [shape] 卡片形状：按压提亮轮廓、背景/内容裁剪与选中描边共用；默认 [NoteCardShape]
 *   （整卡形态），合并卡形态传 RectangleShape——行与行之间的按压高亮取直角，外缘圆角
 *   由外层形状统一裁出（高亮随缩放溢出行界时也被外层 clip 收进卡片轮廓）；
 * - [modifier] 作用于侧滑层之外（整卡节点）：列表项级 animateItem 与卡间距内距由宿主
 *   挂在这里、不进卡内布局链——动作卡经 matchParentSize 撑满侧滑层实测尺寸，内距若进
 *   卡内 Row 会把动作卡一起撑高（比主体卡多出一份透明内距）。
 */
@Composable
fun NoteCard(
    title: String,
    modifier: Modifier = Modifier,
    time: String? = null,
    deadline: String? = null,
    deadlineColor: Color = MaterialTheme.colorScheme.primary,
    repeat: String? = null,
    countdownDays: Long? = null,
    // 打卡模式完成进度（0..100）：非 null 时左区显示「XX%」+ 卡底 6dp 进度条，整卡 +6dp
    checkInPercent: Int? = null,
    tags: List<String> = emptyList(),
    // 标签配色表（标签名 → 颜色）：缺席的名字回落主题 Primary
    tagColors: Map<String, Color> = emptyMap(),
    // 来源徽标（外部同步的待办，如课程中心课程名）：null 不渲染，与用户标签视觉区分
    sourceLabel: String? = null,
    // 紧急旗标颜色：null 不画旗（默认），非空画旗——由调用方按业务档位映射
    flagColor: Color? = null,
    completed: Boolean = false,
    overdue: Boolean = false,
    // 已删除样式（最近删除页）：右侧勾选框换成撤回按钮，点按回调 onRestore；
    // 其余样式不变（唯一区别是右侧），onCheckedChange 在该样式下不参与渲染
    deleted: Boolean = false,
    onRestore: (() -> Unit)? = null,
    // 已归档样式（已归档页）：右侧勾选框换成取消归档按钮，点按回调 onUnarchive；
    // 与 deleted 互斥（调用方只传其一），渲染同 deleted 分支（图标同形、primary 蓝）
    archived: Boolean = false,
    onUnarchive: (() -> Unit)? = null,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    // 编辑态选中：非 null 进入选中形态（Primary 蓝框 + 勾选框纯展示），null 无此形态
    selected: Boolean? = null,
    // 长按回调（进编辑页入口）：与 onClick 同时非 null 才生效
    onLongClick: (() -> Unit)? = null,
    // 主体行上下内距：默认整卡节奏（RowCardPaddingVertical），合并卡形态传 12dp
    verticalPadding: Dp = RowCardPaddingVertical,
    // 卡片形状：按压提亮轮廓、背景/内容裁剪与选中描边共用；合并卡形态传 RectangleShape，
    // 行与行之间的按压高亮取直角
    shape: Shape = NoteCardShape,
    swipe: NoteCardSwipe? = null,
) {
    // 完成态过渡：删除线不再用 TextDecoration（只能整体开关，无动画）——颜色渐变 +
    // 按进度自绘（见标题 Text 的 drawBehind）。颜色端点同旧口径：completed 优先于
    // overdue（都真时取完成灰），普通态取 fieldLabel 自带的 onSurface
    val completedProgress by animateFloatAsState(
        targetValue = if (completed) 1f else 0f,
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "noteCardCompletedStrike",
    )
    val titleColor by animateColorAsState(
        targetValue = when {
            completed -> MaterialTheme.freshColors.secondaryText
            overdue -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurface
        },
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "noteCardTitleColor",
    )
    val titleStyle = MaterialTheme.freshTextStyles.fieldLabel.copy(color = titleColor)
    // 标题布局结果（onTextLayout 回传，随文本/宽度变化刷新）：删除线自绘要按行取
    // 基线与行宽，逐行揭示才能正确处理换行标题
    var titleLayout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // 标签配色的回落色：配色表里没有的名字（含调用方未接线时）统一落主题 Primary
    val fallbackTagColor = MaterialTheme.colorScheme.primary
    // 选中蓝框（编辑态）：宽度与透明度共用同一条 0→1 进度动画，选中「生长+淡入」、
    // 取消「萎缩+淡出」严格同步——SheetTextField 聚焦描边同规格（150ms LinearOutSlowIn）
    val selectionProgress by animateFloatAsState(
        targetValue = if (selected == true) 1f else 0f,
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "noteCardSelectionStroke",
    )
    val selectionStrokeColor = MaterialTheme.colorScheme.primary
    val selectionStrokeWidth = 2.dp * selectionProgress
    // 倒计时进出场编排：目标态 = 有天数且未完成。完成/取消完成不再瞬时卸载/恢复，
    // 而是两条 Animatable 编排——标签「左移淡出」（alpha + 左移幅度）与槽位宽度收拢
    // （右区内容由布局跟随左移），取消完成镜像入场。shown 控制是否参与组合：退场动画
    // 播完才卸载；初值取首帧目标态，常驻展示的卡不会起播一条无谓动画。快速连点时
    // LaunchedEffect 重启，Animatable 从当前值自然反转，「播完再卸载」随取消自动作废
    val countdownTarget = countdownDays != null && !completed
    var countdownShown by remember { mutableStateOf(countdownTarget) }
    val countdownLabelProgress = remember { Animatable(if (countdownTarget) 1f else 0f) }
    val countdownSlotProgress = remember { Animatable(if (countdownTarget) 1f else 0f) }
    LaunchedEffect(countdownTarget) {
        if (countdownTarget) {
            // 入场（取消完成，与退场互为倒带）：标签先从左淡入回归，槽位延后一拍张回，
            // 内容右移让位
            countdownShown = true
            launch {
                countdownLabelProgress.animateTo(
                    1f,
                    tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
                )
            }
            delay(Motion.TodoCountdownFollowDelayMillis.toLong())
            countdownSlotProgress.animateTo(
                1f,
                tween(durationMillis = Motion.TodoCountdownFollowMillis, easing = Motion.Decelerate),
            )
        } else {
            // 退场（完成）：标签先左移淡出，槽位收拢延后一拍启动，内容跟随滑入让位
            launch {
                countdownLabelProgress.animateTo(
                    0f,
                    tween(durationMillis = Motion.TodoCountdownExitMillis, easing = Motion.Accelerate),
                )
            }
            delay(Motion.TodoCountdownFollowDelayMillis.toLong())
            countdownSlotProgress.animateTo(
                0f,
                tween(durationMillis = Motion.TodoCountdownFollowMillis, easing = Motion.Decelerate),
            )
            countdownShown = false
        }
    }
    // 侧滑层：swipe 非 null 时卡片包进侧滑层（左右滑呼出动作卡），下方卡体原样不动；
    // null = 不加层，输出与无侧滑时完全一致。[modifier] 挂在侧滑层之外（整卡节点）——
    // 列表项级 animateItem 与卡间距内距由宿主挂这里、不进卡内布局链：动作卡经
    // matchParentSize 撑满侧滑层实测尺寸，内距若进卡体会把动作卡一起撑高（比主体卡
    // 多出一份透明内距，表现为滑出的动作卡比待办卡高）
    NoteCardSwipeLayer(swipe = swipe, modifier = modifier) {
        // 卡体 = 内容行 + 卡底打卡进度条（可选）：clip/背景/选中描边/手势挂整卡列，
        // 16dp 横向与 14dp 纵向内距留在内容行内——打卡形态只多出进度条的 6dp，
        // 内容区高度与原卡完全一致
        Column(
            modifier = Modifier
                .fillMaxWidth()
                // 按压反馈同 SheetCard「可点才挂」：位置在 clip 之前（缩放作用于整卡、不被圆角
                // 裁掉），提亮范围与卡片形状（shape）对齐；null = 静态卡，涟漪由按压反馈取代。
                // 长按形态（编辑入口）手动配对 pressFeedback + combinedClickable——
                // pressClickable 只封了单击（长按需自建按压源，见其 KDoc）
                .then(
                    when {
                        onClick != null && onLongClick != null -> {
                            val press = remember { MutableInteractionSource() }
                            Modifier.pressFeedback(press, shape).combinedClickable(
                                interactionSource = press,
                                indication = null,
                                onClick = onClick,
                                onLongClick = onLongClick,
                            )
                        }
                        onClick != null -> Modifier.pressClickable(shape, onClick = onClick)
                        else -> Modifier
                    },
                )
                .clip(shape)
                .background(MaterialTheme.colorScheme.surface)
                .then(
                    // 进度归 0 后干脆不挂 border：0 宽描边会被 Skia 画成 1px 发丝线而非不可见
                    // （SheetTextField 上机踩过的坑，同款规避）
                    if (selectionStrokeWidth > 0.dp) {
                        Modifier.border(
                            width = selectionStrokeWidth,
                            color = selectionStrokeColor.copy(
                                alpha = selectionStrokeColor.alpha * selectionProgress,
                            ),
                            shape = shape,
                        )
                    } else {
                        Modifier
                    },
                ),
        ) {
            // 右侧勾选框 / 撤回钮的按压源：外层 48dp 命中区与视觉按压反馈共用
            val checkboxPress = remember { MutableInteractionSource() }
            val restorePress = remember { MutableInteractionSource() }
            Box(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = SheetFieldHeight)
                        .padding(horizontal = RowCardPaddingHorizontal, vertical = verticalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 左区独占块，垂直居中随外层 Row 的 CenterVertically；槽位收拢后内容列
                    // weight(1f) 自动占满让出的宽，右侧旗帜与勾选框布局不受影响。
                    // 打卡模式优先：恒显「XX%」（与完成态无关，系列收口即 100%），倒计时让位；
                    // 否则画倒计时（传值即开启；完成/取消完成走上方编排的动画进出场，不瞬时增删）
                    if (checkInPercent != null) {
                        CheckInPercentLabel(percent = checkInPercent, tint = deadlineColor)
                        Spacer(Modifier.width(CountdownEndSpacing))
                    } else if (countdownShown && countdownDays != null) {
                        CountdownExitSlot(
                            days = countdownDays,
                            tint = deadlineColor,
                            labelProgress = countdownLabelProgress.value,
                            slotProgress = countdownSlotProgress.value,
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(TitlePropertySpacing),
                    ) {
                        Text(
                            text = title,
                            style = titleStyle,
                            onTextLayout = { titleLayout = it },
                            modifier = Modifier.drawBehind {
                                val layout = titleLayout ?: return@drawBehind
                                if (completedProgress <= 0f) return@drawBehind
                                // 删除线按进度从行首向行尾揭示（多行标题按行序擦过去），取消完成
                                // 反向擦除。位置取基线上方 0.3×字号（平台 LineThrough 的常规视觉位），
                                // 线宽 1dp 与 16sp 字号的系统删除线粗细相当；平头端帽对齐系统样式
                                val fontPx = titleStyle.fontSize.toPx()
                                var total = 0f
                                for (line in 0 until layout.lineCount) {
                                    total += layout.getLineRight(line) - layout.getLineLeft(line)
                                }
                                var budget = total * completedProgress
                                for (line in 0 until layout.lineCount) {
                                    if (budget <= 0f) break
                                    val left = layout.getLineLeft(line)
                                    val drawn = minOf(layout.getLineRight(line) - left, budget)
                                    budget -= drawn
                                    drawLine(
                                        color = titleColor,
                                        start = Offset(left, layout.getLineBaseline(line) - fontPx * 0.30f),
                                        end = Offset(left + drawn, layout.getLineBaseline(line) - fontPx * 0.30f),
                                        strokeWidth = 1.dp.toPx(),
                                        cap = StrokeCap.Butt,
                                    )
                                }
                            },
                        )
                        if (time != null || deadline != null || repeat != null || sourceLabel != null || tags.isNotEmpty()) {
                            FlowRow(
                                // 行距取标签间距；时间项各带末位内距，把与后续项（含首个标签）的间距补到 PropertySpacing
                                horizontalArrangement = Arrangement.spacedBy(TagSpacing),
                                verticalArrangement = Arrangement.spacedBy(3.dp),
                                itemVerticalAlignment = Alignment.CenterVertically,
                            ) {
                                if (time != null) {
                                    TimeProperty(
                                        icon = FreshIcons.Clock,
                                        text = time,
                                        tint = MaterialTheme.freshColors.secondaryText,
                                        modifier = Modifier.padding(end = TimeItemEndPadding),
                                    )
                                }
                                if (deadline != null) {
                                    TimeProperty(
                                        icon = FreshIcons.ClockAlarm,
                                        text = deadline,
                                        tint = deadlineColor,
                                        modifier = Modifier.padding(end = TimeItemEndPadding),
                                    )
                                }
                                if (repeat != null) {
                                    TimeProperty(
                                        icon = FreshIcons.ArrowRepeat,
                                        text = repeat,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(end = TimeItemEndPadding),
                                    )
                                }
                                if (sourceLabel != null) {
                                    SourceBadge(sourceLabel)
                                }
                                tags.forEach { tag ->
                                    TagChip(tag, tagColors[tag] ?: fallbackTagColor)
                                }
                            }
                        }
                    }
                    if (flagColor != null) {
                        Icon(
                            imageVector = FreshIcons.Flag,
                            contentDescription = null,
                            tint = flagColor,
                            modifier = Modifier.size(FlagIconSize),
                        )
                        Spacer(Modifier.width(16.dp))
                    }
                    if (deleted || archived) {
                        // 已删除/已归档样式：右侧撤回/取消归档按钮由外层 48dp 命中区绘制，
                        // 这里只占位保留旧布局（24dp 图标、36×36 热区）
                        Spacer(Modifier.size(36.dp))
                    } else {
                        // M3 Checkbox 占位（后续按设计稿自绘）：颜色先取主题 primary——未选 = 蓝描边框，已选，蓝底白勾。
                        // 配色经 noteCardCheckboxColors() 独立小组合按主题色缓存（见该函数注释）。
                        // 按压源由 pressFeedback 与 toggleable 共用（indication 置 null，涟漪由按压反馈取代）；
                        // 编辑选中形态（selected 非 null）转纯展示——不挂按压反馈与 toggleable，
                        // 点击穿透给整卡（单击任意位置切换选中），勾选框只保留完成态视觉。
                        // toggleable 移交给外层 48dp 命中区，视觉仍保持 36dp
                        Row(
                            modifier = Modifier
                                // 按压反馈在 clip 之前：缩放作用于整个触控区，提亮范围与勾选框圆角对齐
                                .then(
                                    if (selected == null) {
                                        Modifier
                                            .pressFeedback(checkboxPress, NoteCardActionShape)
                                            .clip(NoteCardActionShape)
                                    } else {
                                        Modifier
                                    },
                                )
                                .height(36.dp)  //定义checkBox热区高度
                                .width(36.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center,
                        ) {
                            Checkbox(
                                checked = completed,
                                onCheckedChange = null, // 事件交给外层，这里固定null
                                colors = noteCardCheckboxColors(),
                            )
                        }
                    }
                }
                // 右侧按钮命中区：48dp 覆盖在行尾（不改行高与视觉尺寸）。
                // 按钮中心距右缘 16+18=34dp；48dp 盒子贴齐右缘时中心距 24dp，故左移 10dp 对齐
                if (deleted || archived) {
                    val restoreLabel = stringResource(
                        if (archived) R.string.cd_note_card_unarchive else R.string.cd_note_card_restore,
                    )
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = (-10).dp)
                            .size(48.dp)
                            .clickable(
                                interactionSource = restorePress,
                                indication = null,
                                role = Role.Button,
                                onClick = { (if (archived) onUnarchive else onRestore)?.invoke() },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .pressFeedback(restorePress, NoteCardActionShape)
                                .clip(NoteCardActionShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = FreshIcons.ArrowReset,
                                // 取消归档取 primary 蓝（正向出口），回收站撤回取 error 红（警示）；
                                // 同一「放回」图形，靠颜色与语境（所在页）区分语义
                                contentDescription = restoreLabel,
                                tint = if (archived) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.error
                                },
                                modifier = Modifier.size(RestoreIconSize),
                            )
                        }
                    }
                } else if (selected == null) {
                    // 勾选框命中区：透明 48dp 覆盖在行尾，toggleable 语义（Checkbox 角色 + 勾选态）
                    // 与读屏焦点都落在这层；按压反馈仍由内部 36dp 视觉盒监听同一按压源播放
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .offset(x = (-10).dp)
                            .size(48.dp)
                            .toggleable(
                                value = completed,
                                interactionSource = checkboxPress,
                                indication = null,
                                onValueChange = { onCheckedChange?.invoke(it) }, // 安全调用
                                role = Role.Checkbox,
                            ),
                    )
                }
            }
            // 卡底打卡进度条：只占 6dp、不占内容区内距（整体高度 +6dp）
            if (checkInPercent != null) {
                CheckInProgressBar(percent = checkInPercent, color = deadlineColor)
            }
        }
    }
}

/**
 * 勾选框配色（未选 = 主题 primary 蓝描边，已选 = primary 蓝底白勾）：`CheckboxDefaults.colors`
 * 是 @Composable 且每次调用都 copy 一个新的 [CheckboxColors]，不能直接放进 `remember`。
 * 独立成无参小组合后，卡片自身因完成态/标题等重组时可整体跳过，只在主题色变化时重建配色。
 */
@Composable
private fun noteCardCheckboxColors(): CheckboxColors {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    return CheckboxDefaults.colors(
        checkedColor = primary,
        uncheckedColor = primary,
        checkmarkColor = onPrimary,
    )
}
