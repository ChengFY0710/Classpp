package com.fangyi.classpp.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.ui.components.BottomFadeScrim
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.FreshTheme
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalNavigationBarInsets
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isGlassStyleEnabled
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.effect.glassPillShape
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.rememberLiquidGlassState
import dev.chrisbanes.haze.HazeState

enum class AppTab(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    /** 选中态改用的图标：待办页选中后胶囊变为「新建待办」入口，null 表示不变 */
    val selectedIcon: ImageVector? = null,
    /** 选中态改用的文案，null 表示不变 */
    @StringRes val selectedLabelRes: Int? = null,
) {
    Agenda(FreshIcons.Day, R.string.nav_schedule),
    Timetable(FreshIcons.Calendar, R.string.nav_timetable),
    Todo(
        icon = FreshIcons.Notes,
        labelRes = R.string.nav_todo,
        selectedIcon = FreshIcons.NoteAdd,
        selectedLabelRes = R.string.nav_todo_create,
    ),
}

/** 胶囊高度：11sp/13sp 底栏标签 + 32dp 图标 + 上下呼吸位恰好 56dp。 */
internal val PillHeight = 56.dp
internal val PillBottomOffset = 8.dp
private val PillSpacing = 18.dp
private val PillShadowElevation = 8.dp
/** 选中指示器相对白胶囊边缘的内缩 */
private val PillIndicatorInset = 3.dp
private val PillHorizontalPadding = 33.dp

/** 导航胶囊玻璃染色浓度：选中主题蓝 0.70 / 未选中白 0.55（沿用迁移前 backdrop 档） */
private const val NavSelectedTintAlpha = 0.70f
private const val NavIdleTintAlpha = 0.55f

/** 胶囊区上方被渐变遮罩盖住的延伸高度（遮罩已下沉为页面的 BottomFadeScrim，仅供其取用） */
internal val GradientOverhang = 40.dp

/** 课表网格等内容需为导航栏预留的底部高度（不含系统导航栏 inset） */
val NavReserve = PillBottomOffset + PillHeight

/**
 * 导航栏装进转场层（MainActivity 的 AnimatedVisibility，滑入滑出带淡入淡出）时的顶部
 * 余量。转场层 alpha < 1 时 Android 按层自身边界做离屏合成，越界绘制被裁——「新建」
 * 胶囊按压放大 1.15（Y 轴弹簧过冲 ≈1.16）顶边溢出布局约 4.5dp、胶囊投影上探更多，
 * 浮层打开导航下移的瞬间就被层边界裁出一条平直切边；层边界不随内容下滑移动，导航越
 * 下移裁得越多。余量把放大顶溢与上方投影带收进层内，转场全程不再被裁。
 */
val NavBarTransitionHeadroom = 20.dp

/**
 * 底部导航：三个胶囊按钮。渐变遮罩不在其中——已下沉为各页面自绘的
 * BottomFadeScrim（ui.components），高度与此处几何常量对齐。
 * 调用方负责对齐（如 Modifier.align(Alignment.BottomCenter)）。
 *
 * [onTabLongPress] 只为**当前选中**的胶囊注册长按（日程/课表/待办任一选中态），
 * 未选中胶囊长按无反应；传 null（设置关闭）时长按动作与触感都不挂。
 * 长按触感由 combinedClickable 自带（hapticFeedbackEnabled 默认开启），调用点不再手动补播——
 * Compose 1.12 起 combinedClickable 在 onLongClick 后自动播 LongPress 触感，手动再播会连震两下。
 *
 * 玻璃样式（[hazeState] 非空时启用，与全 app 玻璃按钮同一套材质——调用方传页面世界的
 * 采样状态、开关判定收在材质层）：胶囊白底改由 Haze Glass 渲染——模糊 + 折射 + 表面
 * 染色（选中项主题蓝、未选中白玻璃），选中蓝底指示器取消、图标文字转白；
 * 尺寸/间距/形状/投影/按压反馈与白底实现完全一致。
 * [hazeState] 的采样源由调用方标记（页面世界 Box 挂 `hazeSource`），导航栏自身必须在
 * 采样节点之外，否则玻璃会照见自己。
 */
@Composable
fun BottomNavBar(
    selectedTab: AppTab,
    onTabSelected: (AppTab) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState? = null,
    onTabLongPress: ((AppTab) -> Unit)? = null,
) {
    val useGlass = hazeState != null
    Box(
        modifier = modifier
            .fillMaxWidth()
            // 系统 inset + 胶囊区：遮罩不再属于导航栏，页面滚进胶囊区上方的淡出
            // 由各页面的 BottomFadeScrim 负责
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
            AppTab.entries.forEach { tab ->
                val selected = tab == selectedTab
                NavPill(
                    tab = tab,
                    selected = selected,
                    useGlass = useGlass,
                    hazeState = hazeState,
                    onClick = { onTabSelected(tab) },
                    // 仅选中项响应长按：未选中胶囊不注册长按动作
                    onLongClick = if (selected) {
                        onTabLongPress?.let { callback -> { callback(tab) } }
                    } else {
                        null
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun NavPill(
    tab: AppTab,
    selected: Boolean,
    useGlass: Boolean,
    hazeState: HazeState?,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    // 玻璃模式下选中项转白：染了主题蓝的玻璃上用主题蓝/深色图文都读不清
    val contentColor =
        when {
            useGlass && selected -> MaterialTheme.freshColors.onPrimaryGlass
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
    val labelRes = if (selected) tab.selectedLabelRes ?: tab.labelRes else tab.labelRes
    // 按压态的唯一来源：pressFeedback 与 combinedClickable 共用（涟漪由按压反馈取代，
    // 故手势不再挂 Indication）
    val pressInteraction = remember { MutableInteractionSource() }
    // 胶囊形状随材质解析：玻璃 = Haze 标准胶囊（正圆端），非玻璃 = shapes 库 Capsule
    val pillShape = glassPillShape(hazeState)
    // 液态：按住时指尖亮起光斑、松手扩散（胶囊只上光斑，不做形变）。与玻璃材质同门控：
    // 开关关闭 / 低于 API 31 时状态恒为无效果值
    val liquid = rememberLiquidGlassState(enabled = hazeState != null && isGlassStyleEnabled())
    // 长按语义：仅启用的选中项声明标签，无障碍朗读与触感同步
    val isSelected = selected
    val longClickLabel = if (onLongClick != null) {
        stringResource(R.string.cd_nav_ai_long_press)
    } else {
        null
    }
    Box(
        modifier = modifier
            .height(PillHeight)
            // 按压反馈：玻璃模式换官方 Q弹按压放大（软弹簧果冻过冲 + 沿轮廓加色提亮），
            // 非玻璃维持 pressFeedback（封装见 effect/HazeGlass + motion）；导航胶囊单独
            // 调大到 1.15（与其他玻璃按钮的 1.10 不同，沿用胶囊原按压记忆）。
            // 缩放会让玻璃采样跟着放大（无 layerBlock 补偿），blur + 染色下不可感知，
            // 与原实现同一取舍
            .glassPressFeedback(
                interactionSource = pressInteraction,
                shape = pillShape,
                state = hazeState,
                pressedScale = 1.15f,
                liquid = liquid,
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
                fallbackShape = pillShape,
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
                onLongClickLabel = longClickLabel,
                // 长按触感交给 combinedClickable 默认行为（hapticFeedbackEnabled 默认 true）：
                // 这里再手动 performHapticFeedback 会与框架内置的一起连震两下
                onLongClick = onLongClick,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // 选中指示器：浮在白胶囊内侧，四周内缩 PillIndicatorInset。
        // 玻璃模式的选中态由整胶囊主题蓝染色 + 白色图文承担，蓝底指示器退场
        if (selected && !useGlass) {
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
                text = stringResource(labelRes),
                style = FreshTextTokens.navLabel,
                color = contentColor,
                modifier = Modifier.offset(y = - 1.dp),
            )
            Spacer(Modifier.height(6.dp))
        }
    }
}

@Preview(showBackground = true, widthDp = 412, heightDp = 360, name = "日程选中")
@Composable
private fun AgendaSelectedPreview() = BottomNavBarPreview(AppTab.Agenda)

@Preview(showBackground = true, widthDp = 412, heightDp = 360, name = "课表选中")
@Composable
private fun TimetableSelectedPreview() = BottomNavBarPreview(AppTab.Timetable)

@Preview(showBackground = true, widthDp = 412, heightDp = 360, name = "待办选中")
@Composable
private fun TodoSelectedPreview() = BottomNavBarPreview(AppTab.Todo)

/** 模拟页面内容置于导航栏之后，便于观察渐变遮罩的淡出效果 */
@Composable
private fun BottomNavBarPreview(selectedTab: AppTab) {
    FreshTheme {
        Box(
            Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
            ) {
                repeat(12) {
                    Text(
                        text = "16:40  形式与政策  XX老师  @学武楼 B101",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.4f),
                        modifier = Modifier.padding(vertical = 10.dp),
                    )
                }
            }
            BottomFadeScrim(modifier = Modifier.align(Alignment.BottomCenter))
            BottomNavBar(
                selectedTab = selectedTab,
                onTabSelected = {},
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
