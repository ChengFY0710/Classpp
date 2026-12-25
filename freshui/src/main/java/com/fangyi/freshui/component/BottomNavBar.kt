package com.fangyi.freshui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.effect.activeMaterialMode
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.MaterialMode
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.freshColors
import dev.chrisbanes.haze.HazeState

/**
 * 底部导航胶囊的一项：纯展示数据，由宿主从自己的页签 / 路由枚举映射而来
 * （图标走 `FreshIcons`，文案由宿主经 `stringResource` 解析）。库不认识宿主的业务枚举。
 *
 * [selectedIcon] / [selectedLabel] 非空时选中态整体换装（例如选中后胶囊变为「新建」入口）；
 * null 表示选中态沿用常态图标 / 文案。
 */
public data class NavTabItem(
    val icon: ImageVector,
    val label: String,
    val selectedIcon: ImageVector? = null,
    val selectedLabel: String? = null,
)

/** 胶囊高度：11sp/13sp 底栏标签 + 32dp 图标 + 上下呼吸位恰好 56dp。 */
internal val PillHeight: Dp = 56.dp

internal val PillBottomOffset: Dp = 8.dp
private val PillSpacing = 18.dp
private val PillShadowElevation = 8.dp
/** 选中指示器相对白胶囊边缘的内缩 */
private val PillIndicatorInset = 3.dp
private val PillHorizontalPadding = 33.dp

/** 导航胶囊玻璃染色浓度：选中主题蓝 0.70 / 未选中白 0.55（沿用迁移前 backdrop 档） */
private const val NavSelectedTintAlpha = 0.70f
/** 未选中白玻璃染色浓度（ActionRow 外层胶囊玻璃 / 磨砂共用） */
internal const val NavIdleTintAlpha = 0.55f

/** 胶囊区上方被渐变遮罩盖住的延伸高度（页面底部渐变遮罩取用） */
public val GradientOverhang: Dp = 40.dp

/** 课表网格等内容需为导航栏预留的底部高度（不含系统导航栏 inset） */
public val NavReserve: Dp = PillBottomOffset + PillHeight

/**
 * 导航栏装进转场层（AnimatedVisibility，滑入滑出带淡入淡出）时的顶部余量。
 * 转场层 alpha < 1 时 Android 按层自身边界做离屏合成，越界绘制被裁——「新建」胶囊
 * 按压放大 1.10（Y 轴弹簧过冲 ≈1.11）顶边溢出布局约 3dp、胶囊投影上探更多，
 * 浮层打开导航下移的瞬间就被层边界裁出一条平直切边；层边界不随内容下滑移动，
 * 导航越下移裁得越多。余量把放大顶溢与上方投影带收进层内，转场全程不再被裁。
 */
public val NavBarTransitionHeadroom: Dp = 20.dp

/**
 * 底部导航：三个胶囊按钮（数量与每项内容由 [tabs] 决定）。渐变遮罩不在其中——由各页面
 * 自绘底部渐变遮罩，高度与此处几何常量（[NavReserve] / [GradientOverhang]）对齐。
 * 调用方负责对齐（如 `Modifier.align(Alignment.BottomCenter)`）。
 *
 * [selectedIndex] 是 [tabs] 的下标（越界时无选中项）；点击 / 长按回调把被点击项的下标
 * 抛回宿主，由宿主自行映射回自己的页签类型。[onTabLongPress] 只为**当前选中**的胶囊
 * 注册长按（未选中胶囊长按无反应）；传 null 时长按动作与触感都不挂。
 * [longPressLabel] 是长按动作的无障碍朗读标签（仅在有长按回调时生效），由宿主按当前
 * 语言传入。长按触感由 combinedClickable 自带（hapticFeedbackEnabled 默认开启），
 * 调用点不再手动补播——Compose 1.12 起 combinedClickable 在 onLongClick 后自动播
 * LongPress 触感，手动再播会连震两下。
 *
 * 材质（[hazeState] 非空时按有效材质渲染，门控收在材质层——调用方传页面世界的采样状态）：
 * 玻璃 / 磨砂时胶囊改由 `glassSurface` 出底（模糊 + 表面染色：选中项主题蓝、未选中白玻璃 /
 * 白磨砂），选中蓝底指示器取消、图标文字转白；玻璃另带折射；指尖光斑 / Q弹按压 / 拖拽
 * 形变回弹三材质共用（边光仅玻璃 / 磨砂）；普通材质回退白底实心实现。
 * 尺寸 / 间距 / 形状 / 投影档 / 按压与白底布局一致；[hazeState] 的采样源由调用方标记
 * （页面世界挂 hazeSource），导航栏自身必须在采样节点之外，否则材质会照见自己。
 */
@Composable
public fun BottomNavBar(
    tabs: List<NavTabItem>,
    selectedIndex: Int,
    onTabSelected: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    onTabLongPress: ((Int) -> Unit)? = null,
    longPressLabel: String? = null,
) {
    // 有材质（玻璃 / 磨砂，含 API 31+ 门控）时选中项走材质前景色并取消实心指示器；
    // 普通材质（或无采样状态）保持原实心配色与指示器
    val materialActive = activeMaterialMode(hazeState) != MaterialMode.Plain
    Box(
        modifier = modifier
            .fillMaxWidth()
            // 系统 inset + 胶囊区：页面滚进胶囊区上方的淡出由页面自绘遮罩负责
            .height(
                LocalNavigationBarHeight.current + NavReserve,
            ),
    ) {
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = PillHorizontalPadding)
                .windowInsetsPadding(LocalNavigationBarInsets.current)
                .padding(bottom = PillBottomOffset)
                .selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(PillSpacing),
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                NavPill(
                    tab = tab,
                    selected = selected,
                    materialActive = materialActive,
                    hazeState = hazeState,
                    onClick = { onTabSelected(index) },
                    // 仅选中项响应长按：未选中胶囊不注册长按动作
                    onLongClick = if (selected) {
                        onTabLongPress?.let { callback -> { callback(index) } }
                    } else {
                        null
                    },
                    longClickLabel = longPressLabel,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NavPill(
    tab: NavTabItem,
    selected: Boolean,
    materialActive: Boolean,
    hazeState: HazeState?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    longClickLabel: String?,
    modifier: Modifier = Modifier,
) {
    // 有材质（玻璃 / 磨砂）时选中项转白：染了主题蓝的材质表面上用主题蓝 / 深色图文都读不清
    val contentColor =
        when {
            materialActive && selected -> MaterialTheme.freshColors.onPrimaryGlass
            selected -> MaterialTheme.colorScheme.primary
            else -> MaterialTheme.colorScheme.onSurface
        }
    // 玻璃表面染色：选中项主题蓝（深色模式自动用 DarkPrimary）、未选中白玻璃；
    // 浓度沿用迁移前 backdrop 档（选中 0.70 / 未选 0.55），显式 tint 的 alpha 原样生效
    val surfaceTint =
        if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = NavSelectedTintAlpha)
        } else {
            MaterialTheme.colorScheme.surface.copy(alpha = NavIdleTintAlpha)
        }
    // 选中态的胶囊内容可整体换装（待办 → 新建入口），未定义则与常态相同
    val icon = if (selected) tab.selectedIcon ?: tab.icon else tab.icon
    val label = if (selected) tab.selectedLabel ?: tab.label else tab.label
    // 按压态的唯一来源：pressFeedback 与 combinedClickable 共用（涟漪由按压反馈取代，
    // 故手势不再挂 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    // 三材质共用同一胶囊形状：kyant Capsule（Glass 轮廓精确裁切 + 光学圆弧近似）
    val pillShape = PillShape
    // 液态：按住鼓起 + 拖动拉伸 / 跟手偏移 + 指尖光斑，松手过冲回弹。三材质共用
    val liquid = rememberLiquidGlassState()
    // 长按语义：仅启用的选中项声明标签，无障碍朗读与触感同步
    val isSelected = selected
    val resolvedLongClickLabel = if (onLongClick != null) longClickLabel else null
    Box(
        modifier = modifier
            .height(PillHeight)
            // 液态变形层：单独一层 graphicsLayer（不与 pressScale 的按压缩放抢同一层），
            // 整颗胶囊（含投影）一起变形；图层尺寸即胶囊尺寸，手势坐标与图层同源
            .liquidGlassLayer(liquid)
            // 按压反馈：三材质共用官方 Q弹按压放大（软弹簧果冻过冲 + 沿轮廓加色提亮，
            // 封装见 effect/HazeGlass + motion）；放大档与顶栏胶囊统一为 1.10（液态鼓起会
            // 再叠一层小幅放大，不再单独抬高按压档）。
            // 缩放会让材质采样跟着放大（无 layerBlock 补偿），blur + 染色下不可感知，
            // 与原实现同一取舍
            .glassPressFeedback(
                interactionSource = pressInteraction,
                shape = pillShape,
                pressedScale = 1.10f,
                liquid = liquid,
                // 同一条探针把拖动位移写进液态形变（与放大 / 高光同进同出）
                liquidDeform = true,
            )
            .graphicsLayer {
                shape = pillShape
                clip = true
                shadowElevation = 45.dp.toPx()
                spotShadowColor = Color.Black.copy(alpha = 0.3f)
            }
            // 白底必须不透明：PrimaryContainer 仅 12% alpha，若直接铺在胶囊上，
            // graphicsLayer 的投影会从半透明底里透上来，在图标后形成一条淡横线。
            // 玻璃模式改由 Haze Glass 出底（采样内容裁进胶囊形状，表面再叠染色——
            // 选中蓝玻璃/未选白玻璃）；非玻璃实心底，投影环境不变
            .glassSurface(
                containerColor = MaterialTheme.colorScheme.surface,
                state = hazeState,
                tint = surfaceTint,
                shape = pillShape,
                // 指尖光斑：与按压放大共用同一颗 interactionSource（绘制期读，不重组）
                lightOrigin = { liquid.light },
                spotStrength = { liquid.pressProgress },
                spotSpread = { liquid.spotSpread },
            )
            // selectable 换成 combinedClickable（长按需与单击同源分流）：按压反馈仍共用
            // 同一个 interactionSource；Tab 角色与选中态经 semantics 补回，无障碍语义不变
            .semantics {
                this.role = Role.Tab
                this.selected = isSelected
            }
            .combinedClickable(
                interactionSource = pressInteraction,
                indication = null,
                onLongClickLabel = resolvedLongClickLabel,
                // 长按触感交给 combinedClickable 默认行为（hapticFeedbackEnabled 默认 true）：
                // 这里再手动 performHapticFeedback 会与框架内置的一起连震两下
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 选中指示器：浮在白胶囊内侧，四周内缩 PillIndicatorInset。
        // 玻璃模式的选中态由整胶囊主题蓝染色 + 白色图文承担，蓝底指示器退场
        if (selected && !materialActive) {
            Box(
                Modifier
                    .matchParentSize()
                    .padding(PillIndicatorInset)
                    .background(
                        MaterialTheme.colorScheme.primaryContainer,
                        pillShape,
                    ),
            )
        }
        Column(
            modifier = Modifier.padding(horizontal = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(5.dp))
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = label,
                style = FreshTextTokens.navLabel,
                color = contentColor,
                modifier = Modifier.offset(y = - 1.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}
