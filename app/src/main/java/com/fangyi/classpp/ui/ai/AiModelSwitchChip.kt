package com.fangyi.classpp.ui.ai

import android.os.SystemClock
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.freshui.component.MenuGravity
import com.fangyi.freshui.component.MenuPlacement
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import dev.chrisbanes.haze.HazeState

/** 胶囊高度：固定在输入栏上方头寸内，切换显示/隐藏不改变钉底槽总高度 */
internal val ModelSwitchChipHeight = 36.dp

/** 胶囊与输入栏之间的间距 */
internal val ModelSwitchChipGap = 10.dp

/** 同一排两枚胶囊之间的间距（模型 + 思考强度） */
internal val SwitchChipSpacing = 10.dp

/** 非 focusable 菜单收起后极短窗口内忽略胶囊的「打开」请求（同 SettingsCard.SelectMenu） */
private const val MenuReopenGuardMillis = 200L

/** 胶囊在窗口里的坐标（菜单锚点）：布局回调只写普通字段，不写 snapshot state */
private class ChipAnchorBounds {
    var value: Rect = Rect.Zero
}

/**
 * 对话浮层输入栏上方的模型切换胶囊：行首机器人图标 + 当前模型名，点开列出本方案保存的模型
 * （骨架与交互见 [SwitchChip]）。
 *
 * 只在本方案有可用模型时由宿主渲染（见 AI 对话浮层）；只有一个模型时同样显示、同样
 * 可点开（菜单里就那一个已选项），让「当前用的哪个模型」始终可见。切换经
 * [onSwitch] 交给仓库落库，菜单本身不持有配置状态。
 */
@Composable
fun AiModelSwitchChip(
    models: List<String>,
    currentModel: String,
    enabled: Boolean,
    hazeState: HazeState?,
    onSwitch: (String) -> Unit,
    glassState: HazeState? = null,
    modifier: Modifier = Modifier,
) {
    val switchDescription = stringResource(R.string.cd_ai_switch_model, currentModel)
    SwitchChip(
        label = currentModel,
        icon = FreshIcons.BotSparkle,
        contentDescription = switchDescription,
        enabled = enabled,
        hazeState = hazeState,
        items = models.map { model ->
            SwitchChipItem(
                label = model,
                selected = model.equals(currentModel, ignoreCase = true),
                onPick = { onSwitch(model) },
            )
        },
        glassState = glassState,
        modifier = modifier,
    )
}

/**
 * 对话浮层输入栏上方的思考强度胶囊：与 [AiModelSwitchChip] 同款外形与交互
 * （[SwitchChip]），展示当前模型推理等级的友好文案（按等级数量位置映射，见
 * [reasoningIntensityLabel]），点开列出该模型的全部等级。支持关的模型族第一个
 * 等级为「关」，选中它时不开启思考；始终思考的模型族（Kimi K3、GLM-5.3）首档只是
 * 最低强度，[offSupported] 传 false 后文案不再出现「关」。
 *
 * 胶囊只展示等级本身（如「最高」），「思考强度」这层含义由无障碍描述
 * （[R.string.cd_ai_switch_reasoning]）承载，视觉上不重复。
 *
 * 只在该模型配置了多个推理等级时由宿主渲染；切换经 [onSwitch] 交给仓库落库。
 */
@Composable
fun AiReasoningSwitchChip(
    levels: List<String>,
    currentLevel: String,
    enabled: Boolean,
    hazeState: HazeState?,
    onSwitch: (String) -> Unit,
    glassState: HazeState? = null,
    offSupported: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val currentLabel = reasoningIntensityLabel(levels, currentLevel, offSupported)
    SwitchChip(
        label = currentLabel,
        icon = FreshIcons.BrainSparkle,
        contentDescription = stringResource(R.string.cd_ai_switch_reasoning, currentLabel),
        enabled = enabled,
        hazeState = hazeState,
        items = levels.map { level ->
            SwitchChipItem(
                label = reasoningIntensityLabel(levels, level, offSupported),
                selected = level.equals(currentLevel, ignoreCase = true),
                onPick = { onSwitch(level) },
            )
        },
        glassState = glassState,
        modifier = modifier,
    )
}

/** 胶囊菜单项：展示文案 + 是否当前选中；[onPick] 只在非当前项被点选时回调 */
private data class SwitchChipItem(
    val label: String,
    val selected: Boolean,
    val onPick: () -> Unit,
)

/**
 * 胶囊骨架（模型 / 思考强度共用）：行首图标 + 当前值文案 + 上下箭头，点开用
 * [PopupMenuPopup]（独立 Popup 窗口、白卡 + 磨砂）向上展开：
 * - 非 focusable：点胶囊时键盘保持原位，菜单不抢焦点；
 * - 点外部收起与落回胶囊的点击是同一个手势，收起后 [MenuReopenGuardMillis] 内忽略
 *   这次「打开」，避免退场动画播到一半又反向进场；
 * - 锚点取点开那一刻的胶囊窗口坐标，键盘让位/inset 变化时菜单不跟着漂。
 *
 * 玻璃 / 磨砂材质：宿主下发 [glassState]（null = 无采样源，普通材质），与输入栏同源。
 * 非空且玻璃 / 磨砂材质开启时胶囊改 [glassSurface] 出底（全 app 同一套材质样式），按压
 * 走 [glassPressFeedback]（pressScale Q 弹放大）；指尖光斑与 Q弹按压三材质共用（边光仅
 * 玻璃 / 磨砂）；无采样源 / 普通材质时底材回退实心 surface。另接入液态拖拽形变回弹
 * （鼓起 + 拉伸 / 跟手偏移 + 回弹，与弹出菜单 / 导航胶囊同源；禁用态不驱动）。
 */
@Composable
private fun SwitchChip(
    label: String,
    icon: ImageVector,
    contentDescription: String,
    enabled: Boolean,
    hazeState: HazeState?,
    items: List<SwitchChipItem>,
    glassState: HazeState?,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    var dismissedAtMillis by remember { mutableLongStateOf(0L) }
    val anchorBounds = remember { ChipAnchorBounds() }
    // 按压态的唯一来源：glassPressFeedback/pressScale 与 clickable 共用（涟漪由按压反馈取代）
    val pressInteraction = remember { MutableInteractionSource() }
    // 三材质共用同一胶囊形状：kyant Capsule（Glass 轮廓精确裁切 + 光学圆弧近似）
    //（本胶囊无 clip，形状即轮廓，按压提亮与底材必须同形状）
    val pillShape = PillShape
    // 液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹。三材质共用
    val liquid = rememberLiquidGlassState()
    val contentColor = if (enabled) {
        MaterialTheme.colorScheme.onSurface
    } else {
        MaterialTheme.freshColors.negative
    }

    // 发送中禁用：菜单若还开着就收起，避免回答期间切模型 / 切强度造成歧义
    LaunchedEffect(enabled) {
        if (!enabled) expanded = false
    }

    Box(
        modifier = modifier.onGloballyPositioned { coordinates ->
            anchorBounds.value = coordinates.boundsInWindow()
        },
    ) {
        Row(
            modifier = Modifier
                .height(ModelSwitchChipHeight)
                // 液态变形层：仅启用时挂载（禁用退回恒等）；单独一层 graphicsLayer，
                // 不与 pressScale 的按压缩放抢同一层；图层尺寸即胶囊尺寸，手势坐标同源
                .liquidGlassLayer(liquid, enabled = enabled)
                // 按压反馈接在底材之前：整体放大 + 提亮覆盖文字与箭头（三材质共用
                // pressScale Q 弹，封装见 effect/HazeGlass + motion）
                .glassPressFeedback(
                    interactionSource = pressInteraction,
                    shape = pillShape,
                    liquid = liquid,
                    // 同一条探针把拖动位移写进液态形变（禁用时不驱动）
                    liquidDeform = enabled,
                    enabled = enabled,
                )
                // 玻璃开关开启时由 Haze Glass 出底；无采样状态 / 开关关闭回退实心 surface
                .glassSurface(
                    containerColor = MaterialTheme.colorScheme.surface,
                    state = glassState,
                    shape = pillShape,
                    // 指尖光斑：与按压放大共用同一颗 pressInteraction（绘制期读，不重组）
                    lightOrigin = { liquid.light },
                    spotStrength = { liquid.pressProgress },
                    spotSpread = { liquid.spotSpread },
                )
                .clickable(
                    interactionSource = pressInteraction,
                    indication = null,
                    enabled = enabled,
                    role = Role.Button,
                ) {
                    if (expanded) {
                        // 菜单开着时再点胶囊 = 收起（退场动画照常播完），记下时刻防同手势重开
                        dismissedAtMillis = SystemClock.uptimeMillis()
                        expanded = false
                    } else if (
                        SystemClock.uptimeMillis() - dismissedAtMillis > MenuReopenGuardMillis
                    ) {
                        expanded = true
                    }
                }
                .semantics(mergeDescendants = true) {
                    this.contentDescription = contentDescription
                }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // 行首图标固定 16dp（与箭头同档）：胶囊高度由 ModelSwitchChipHeight 锁定，
            // 图标不参与撑高，切换方案 / 字号时胶囊保持原高度
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else contentColor,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = label,
                style = FreshTextTokens.metaText,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.widthIn(max = 180.dp),
            )
            Icon(
                imageVector = FreshIcons.ChevronUpDown,
                contentDescription = null,
                tint = if (enabled) MaterialTheme.colorScheme.primary else contentColor,
                modifier = Modifier.size(16.dp),
            )
        }

        PopupMenuPopup(
            expanded = expanded,
            onDismiss = {
                // 点外部 / 返回键收起也记时刻：同一手势落回胶囊的点击不再重开
                dismissedAtMillis = SystemClock.uptimeMillis()
                expanded = false
            },
            sections = listOf(
                PopupMenuSection(
                    items = items.map { item ->
                        PopupMenuItem(
                            label = item.label,
                            checked = item.selected,
                            onClick = {
                                // 退场播完前胶囊上的点击不再把菜单反向拉回来
                                dismissedAtMillis = SystemClock.uptimeMillis()
                                expanded = false
                                if (!item.selected) item.onPick()
                            },
                        )
                    },
                ),
            ),
            placement = MenuPlacement(gravity = MenuGravity.TopStart, gap = 8.dp),
            anchor = anchorBounds.value,
            hazeState = hazeState,
            // 单选型菜单：行暴露 selected 语义 + RadioButton 角色（TalkBack 播报已选中）
            selectionMode = true,
            // 非 focusable：胶囊不在输入框里，打开菜单时键盘保持原样；返回键由 MenuBackHandler 兜底
            focusable = false,
        )
    }
}
