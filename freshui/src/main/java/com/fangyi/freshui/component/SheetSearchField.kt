package com.fangyi.freshui.component

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.R
import com.fangyi.freshui.component.fieldTapHotZone
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowCardPaddingHorizontal
import com.fangyi.freshui.theme.RowCardPaddingVertical
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassGesture
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import dev.chrisbanes.haze.HazeState

/**
 * 浮层内搜索输入框：[SheetTextField] 的搜索形态，共用同一套文字规格——
 * 白底胶囊卡（三材质共用 kyant Capsule [PillShape]：裁剪 / 描边 / 玻璃同源，Glass 轮廓
 * 精确裁切 + 光学圆弧近似）、行内距
 * 水平 16 / 垂直 14、输入值 16sp Medium 蓝色
 * （fieldValue）、占位 16sp Medium 灰色（fieldPlaceholder）；聚焦 2dp 蓝描边与
 * SheetTextField 同走一条生长/萎缩动画（宽度与不透明度共用 0→1 进度）。
 *
 * 与 SheetTextField 的差异（搜索语义）：
 * - 卡高不带 60dp 下限：14×2 上下内距 + 24dp 图标自然撑出 ≈52dp 单行条；
 * - 左侧恒显 ic_search（24dp 灰），有内容时右侧补 ic_dismiss_circle 清空钮
 *   （24dp 灰，按压反馈直接落在图标圆上：三材质共用 Q弹放大）；
 * - singleLine 硬行 + 滤换行符：搜索词永不换行（SheetTextField 是视觉换行、逻辑单行）；
 * - 整条点击热区：图标、左右内距与行内空白都算输入区，点任一处聚焦输入框并拉起键盘
 *   （文本区自身仍由 BasicTextField 处理光标落点，清空钮的点击仍归清空钮）；
 * - 占位空值即显（聚焦也显示，光标停在占位文字首字前），不学表单框聚焦即藏；
 * - 键盘动作恒 Search，按下搜索键收起焦点；无 label、无 isError（搜索词不参与表单校验）。
 *
 * 材质：[hazeState] 是宿主下发的采样状态（浮层经 LocalOverlayContentHazeState /
 * LocalOverlayBottomHazeState 下发，null = 无采样源）。玻璃 / 磨砂时底材改 [glassSurface]
 * （玻璃 Haze Glass、磨砂普通高斯模糊 + 同款染色，全 app 同一套），清空钮改
 * [glassPressFeedback]（三材质共用 Q弹按压）；聚焦时蓝描边
 * **不吃边光**：边光随描边进度淡尽（[glassSurface] 的 edgeLightAlpha），2dp 蓝描边
 * 保持普通描边的手感（边光加色会罩在描边上、把蓝色洗成玻璃描边，AiChatInputBar 同款）。
 * null / 普通材质时底材完全回退实心实现（无采样源，边光不画），指尖光斑与按压放大三材质共用。
 * 搜索条本体另接入液态拖拽形变回弹（鼓起 + 拉伸 / 跟手偏移 + 回弹，与弹出菜单 / 导航胶囊
 * 同源）：手势只观察不消费，输入、光标、选区与清空钮点击照常。
 *
 * 键盘行为与 SheetTextField 一致：已聚焦时再点搜索条任意处重新 show 一次键盘——Compose
 * 输入框已聚焦时再点不会拉起键盘，键盘一旦被收起就唤不回来（上机踩过）。
 * 「聚焦后点空白取消聚焦（收起键盘）」由宿主容器提供（clearFocusOnTap，
 * OverlaySheet 的内容列、顶栏与钉底槽已内置），字段自身无需处理。
 */
@Composable
internal fun SheetSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    /** 清空按钮的无障碍描述（TalkBack 朗读用），默认取库文案「清空搜索」，空串时按钮对读屏不可见 */
    clearContentDescription: String = stringResource(R.string.cd_search_clear),
    /** 材质采样状态：null = 普通实心材质（无采样源 / 当前为普通材质 / API < 31） */
    hazeState: HazeState? = null,
) {
    val focusManager = LocalFocusManager.current
    val clearInteraction = remember { MutableInteractionSource() }
    var focused by remember { mutableStateOf(false) }
    val interactionSource = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    // 已聚焦时再点文本区：Compose 不会重新拉起键盘，键盘一旦被收起就唤不回（上机踩过）；
    // 文本区以外的行内区域由下面的整行热区兜住
    LaunchedEffect(interactionSource) {
        interactionSource.interactions.collect { interaction ->
            if (interaction is PressInteraction.Release) keyboard?.show()
        }
    }

    // 聚焦蓝描边：宽度与不透明度共用同一条 0→1 动画（与 SheetTextField 同源同曲线），
    // 聚焦“生长+淡入”、失焦“萎缩+淡出”严格同步；进度归 0 后干脆不挂 border
    // （0 宽描边会被 Skia 画成 1px 发丝线而非不可见）
    val strokeProgress by animateFloatAsState(
        targetValue = if (focused) 1f else 0f,
        animationSpec = tween(durationMillis = Motion.FastMillis, easing = Motion.Decelerate),
        label = "sheetSearchStroke",
    )
    val strokeColor = MaterialTheme.colorScheme.primary
    val strokeWidth = 2.dp * strokeProgress
    // 三材质共用同一胶囊形状：kyant Capsule（Glass 轮廓精确裁切 + 光学圆弧近似）
    val pillShape = PillShape
    // 液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹。三材质共用
    val liquid = rememberLiquidGlassState()
    // 指尖光斑 / 边光指向 / 松手扩散：绘制期读状态（不重组），remember 钉住实例
    val lightOrigin = remember(liquid) { { liquid.light } }
    val spotStrength = remember(liquid) { { liquid.pressProgress } }
    val spotSpread = remember(liquid) { { liquid.spotSpread } }

    Box(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                // 液态变形层 + 手势：在带 clip 的图层之前，整条搜索胶囊（含描边与内容）
                // 一起鼓起 / 拉伸 / 跟手偏移；手势只观察不消费，输入 / 光标 / 选区照常
                .liquidGlassLayer(liquid)
                .liquidGlassGesture(liquid)
                .clip(pillShape)
                // 玻璃 / 磨砂由 Haze 出底（采样源透出钉住时下方滚过的内容）；其余回退实心 surface
                .glassSurface(
                    shape = pillShape,
                    containerColor = MaterialTheme.colorScheme.surface,
                    state = hazeState,
                    // 聚焦时玻璃边光随描边生长淡尽：边光画在内容之后（加色 Plus），
                    // 不淡掉会罩住下面这条 2dp 蓝描边、读成「玻璃描边」
                    edgeLightAlpha = 1f - strokeProgress,
                    // 指尖光斑 / 边光指向 / 松手扩散：绘制期读状态，不重组
                    lightOrigin = lightOrigin,
                    spotStrength = spotStrength,
                    spotSpread = spotSpread,
                )
                .then(
                    if (strokeWidth > 0.dp) {
                        Modifier.border(
                            width = strokeWidth,
                            color = strokeColor.copy(alpha = strokeColor.alpha * strokeProgress),
                            shape = pillShape,
                        )
                    } else {
                        Modifier
                    },
                )
                .onFocusChanged { focused = it.hasFocus }
                // 整行热区（padding 之前）：图标、左右内距与行内空白点下去都聚焦输入框
                // 并拉起键盘；文本区与清空钮的点击被子级先消费，不会走到这里
                .fieldTapHotZone(focusRequester, keyboard)
                .padding(horizontal = RowCardPaddingHorizontal, vertical = RowCardPaddingVertical),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = FreshIcons.Search,
                contentDescription = null,
                tint = MaterialTheme.freshColors.secondaryText,
                modifier = Modifier.size(24.dp),
            )
            Spacer(Modifier.width(12.dp))
            BasicTextField(
                value = value,
                // 键盘/粘贴带入的换行符一律滤掉：搜索词是逻辑单行
                onValueChange = { onValueChange(it.filterNot { ch -> ch == '\n' || ch == '\r' }) },
                textStyle = MaterialTheme.freshTextStyles.fieldValue,
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                singleLine = true,
                interactionSource = interactionSource,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                modifier = Modifier
                    .weight(1f)
                    .focusRequester(focusRequester)
                    // 参与宿主的「键盘弹起把输入框滚到键盘上方」（OverlaySheet 的 ImeScrollTracker）：
                    // 宿主没这项能力时此修饰符空转
                    .imeFieldTracking(),
                decorationBox = { innerTextField ->
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        // 搜索框占位空值即显（聚焦也显示，光标停在占位文字首字前），不学表单框聚焦即藏
                        if (value.isEmpty() && placeholder.isNotEmpty()) {
                            Text(
                                text = placeholder,
                                style = MaterialTheme.freshTextStyles.fieldPlaceholder,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        innerTextField()
                    }
                },
            )
            if (value.isNotEmpty()) {
                Spacer(Modifier.width(12.dp))
                // 占位：清空钮由外层 48dp 命中区绘制，行布局与旧版逐字一致
                Spacer(Modifier.size(24.dp))
            }
        }
        if (value.isNotEmpty()) {
            // 清空钮命中区：48dp 覆盖在行尾（不改行内距与行高）。
            // 图标中心距右缘 16+12=28dp；48dp 盒子贴齐右缘时中心距 24dp，故左移 4dp 对齐。
            // 放外层而非行内：整行热区的 pointerInput 会直接抢走命中区内侧边 12dp 的点击
            Box(
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .offset(x = (-4).dp)
                    .size(48.dp)
                    .clickable(
                        interactionSource = clearInteraction,
                        indication = null,
                        role = Role.Button,
                        onClick = { onValueChange("") },
                    ),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = FreshIcons.DismissCircle,
                    contentDescription = clearContentDescription.ifEmpty { null },
                    tint = MaterialTheme.freshColors.secondaryText,
                    // 按压反馈直接落在 24dp 图标圆上：三材质共用 pressScale Q弹放大
                    modifier = Modifier
                        .size(24.dp)
                        .glassPressFeedback(clearInteraction, CircleShape),
                )
            }
        }
    }
}
