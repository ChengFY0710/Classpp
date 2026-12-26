package com.fangyi.classpp.ui.day

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.fangyi.classpp.R
import com.fangyi.freshui.component.EmptyState
import com.fangyi.freshui.component.MenuGravity
import com.fangyi.freshui.component.MenuPlacement
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.PopupMenuItem
import com.fangyi.freshui.component.PopupMenuPopup
import com.fangyi.freshui.component.PopupMenuSection
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SheetImeBehavior
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.component.TopBarHeight
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.theme.DayImageCellShape
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.LocalStatusBarHeight
import com.fangyi.freshui.theme.PageHorizontalSpacing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// 网格内部规格（对照设计稿）：横纵间距 12dp、单元约 3:5、圆角 16dp
// （平滑圆角，收在 ui.theme 的 DayImageCellShape，与全局形状常量同源）；
// 自适应列数的最小单元宽——常见手机（≈390-430dp 宽）出 3 列
private val GridSpacing = 12.dp
private val MinCellWidth = 110.dp
private const val CellAspectRatio = 3f / 5f

// 一次最多导入张数（PickMultipleVisualMedia 要求 ≥ 2）
private const val MaxPickCount = 20

// 空态在可见内容区「居中偏上」的抬升比例：几何居中后再上移内容区高度的 10%
// （常见手机约 65dp），让视觉重心略高于几何中心
private const val EmptyStateLiftFraction = 0.10f

/**
 * 日程页「选择图片」浮层：网格展示已导入的图片，点一张即设为日程页背景并关闭；
 * 长按一张弹上下文菜单（单组单项「删除」），删除对应图片（文件与名单由日程页经
 * [onDelete] 落盘清理）。当前正在显示的背景（[currentImage]，随机命中或手动选中）
 * 不可删——菜单删除项置灰（negative 色）不可点，背景图被删的跳变与删除时序一并规避。
 *
 * 网格上方一张 [SettingsCard] 双行开关卡：「随机轮播」开启后每天从图库随机抽一张当
 * 背景——抽取逻辑（按当天日期做种子）在日程页，本浮层只管开关状态与落盘
 * （[onRandomChange]）；「壁纸视差」控制 01 态背景图随重力倾斜微移（[onParallaxChange]，
 * 逻辑在 ui.motion 的 TiltParallax）——两行都只管开关状态与落盘，效果本体不在浮层；
 * 无图可随机，空态不显示卡片，只显示垂直居中略偏上的通用 [EmptyState]（图标用
 * [FreshIcons.ImageRegular]）。卡片与下方网格 16dp（对照设计稿）。
 *
 * 顶栏两颗胶囊走 OverlaySheet 自带规格：左上「导入」= 确认胶囊（同「新建」按钮的
 * 蓝底加号），唤起系统相册（Photo Picker，[ActivityResultContracts.PickVisualMedia.ImageOnly]
 * 从源头限制只能选图片，一次至多 [MaxPickCount] 张）；右上「关闭」= 动作胶囊（白底 ✕ 圆）。
 *
 * 相册 URI 是临时授权、跨重启失效，所以选择结果先拷贝进应用内部存储（[DayImageStore]，
 * IO 线程解码转正压缩）再入列——浮层只管选择流程，状态与落盘由日程页持有。
 *
 * 网格不写死列数：按内容区可用宽除以 [MinCellWidth] 动态求列数，单元宽扣除间隙均分。
 * 浮层走 OverlaySheet 的 lazy 内容模式：网格按行分块、每行一个 item（只组合视口内的行），
 * 行内每格以文件名作 key——图片很多时也不再挂载时一次组合全部格子。
 *
 * 两段式关闭同既有浮层：[onDismiss]（关闭按钮 / 遮罩 / 下拉 / 点图选中）只翻转 visible，
 * 出场动画播完回调 [onDismissed]，调用方此刻才把浮层移出组合。
 */
@Composable
fun DayImageSheet(
    visible: Boolean,
    images: List<String>,
    // 当前正在显示的背景图（随机轮播的当日命中或手动选中）：它的删除项置灰不可点——
    // 背景图被删后回退默认图属破坏性跳变，且删除它正是曾触发崩溃的最坏时序
    currentImage: String?,
    randomEnabled: Boolean,
    onRandomChange: (Boolean) -> Unit,
    parallaxEnabled: Boolean,
    onParallaxChange: (Boolean) -> Unit,
    onImported: (List<String>) -> Unit,
    onSelect: (String) -> Unit,
    onDelete: (String) -> Unit,
    onDismiss: () -> Unit,
    onDismissed: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    BackHandler(enabled = visible, onBack = onDismiss)

    // 长按菜单目标：文件名 + 该图当时的窗口坐标（菜单锚点）。收起只翻 menuVisible，
    // 锚点保留到退场播完（onExitFinished 清）——退场 150ms 里菜单内容稳定、动作仍可命中
    var menuTarget by remember { mutableStateOf<MenuTarget?>(null) }
    var menuVisible by remember { mutableStateOf(false) }
    // 长按菜单的毛玻璃——浮层滚动列是采样源，顶栏磨砂与菜单的背景模糊同源（同 TodoGroupsSheet
    // 的 sheetHazeState 接法：OverlaySheet 收到共享实例即复用，不再自建）。
    // 曾因跨窗口采样在「删除」时触发 RenderThread 栈溢出而短暂摘除，随「当前背景图不可删」
    // （[currentImage]，删除项置灰不可点）落地后恢复——删除不再驱动网格与菜单退场同帧重组
    val sheetHazeState = rememberHazeState()

    // 系统相册（Photo Picker）：ImageOnly 只出图片，视频等文件类型不可选
    val pickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickMultipleVisualMedia(MaxPickCount),
    ) { uris ->
        if (uris.isEmpty()) return@rememberLauncherForActivityResult
        scope.launch(Dispatchers.IO) {
            val imported = uris.mapNotNull { DayImageStore.importImage(context, it) }
            withContext(Dispatchers.Main) {
                if (imported.isNotEmpty()) onImported(imported)
            }
        }
    }

    // 网格列数与单元宽（lazy 列表 DSL 内不是组合上下文，在组合期先算好）：
    // 内容区可用宽 = 窗口宽 − 浮层左右页边距（与列模式 BoxWithConstraints 的 maxWidth 同口径），
    // 列数按均分后单格不超 MinCellWidth 的最小值求、且至少 1 列
    val containerWidth = LocalWindowInfo.current.containerDpSize.width
    val gridWidth = (containerWidth - PageHorizontalSpacing * 2).coerceAtLeast(0.dp)
    val gridColumns = (gridWidth / MinCellWidth).toInt().coerceAtLeast(1)
    val gridCellWidth = (gridWidth - GridSpacing * (gridColumns - 1)) / gridColumns

    OverlaySheet(
        title = stringResource(R.string.day_image_sheet_title),
        confirmLabel = stringResource(R.string.day_image_import),
        confirmIcon = FreshIcons.AddCircle,
        onConfirm = {
            pickerLauncher.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
            )
        },
        rightAction = SheetTopAction(
            label = stringResource(R.string.day_image_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        onDismiss = onDismiss,
        visible = visible,
        onDismissed = onDismissed,
        // 纯网格浮层没有输入框，键盘不必让位（同待办分组浮层）
        imeBehavior = SheetImeBehavior.IgnoreIme,
        // 采样源交给容器（同 TodoGroupsSheet）：顶栏磨砂与叠在浮层上的长按菜单同源
        hazeState = sheetHazeState,
        modifier = modifier,
        // lazy 内容模式：图片网格按行分块、每行一个 item（只组合视口内的行），行内每格以
        // 文件名为 key 保持身份——删除一张图只重建所在行，其余行不重载；末行不足一列补空位
        lazyContent = {
            if (images.isEmpty()) {
                // 空图库：复用通用空态（图标 + 标题 + 描述），引导从顶栏「导入」添加。
                // 垂直居中于浮层可见内容区（顶栏下缘 ↔ 导航栏上缘）：滚动内容列给子项的
                // 纵向约束无界，撑不满整屏，改按窗口容器高度扣除状态栏、顶栏与导航栏让位
                // 算出内容区高度，在等高的 Box 里居中放置
                item(key = DayImageEmptyKey) {
                    val windowSize = LocalWindowInfo.current.containerDpSize
                    val emptyAreaHeight = (windowSize.height - LocalStatusBarHeight.current -
                        TopBarHeight - LocalNavigationBarHeight.current).coerceAtLeast(0.dp)
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(emptyAreaHeight),
                        contentAlignment = Alignment.Center,
                    ) {
                        EmptyState(
                            icon = FreshIcons.ImageRegular,
                            title = stringResource(R.string.day_image_empty_title),
                            description = stringResource(R.string.day_image_empty_desc),
                            modifier = Modifier.offset(y = -(emptyAreaHeight * EmptyStateLiftFraction)),
                        )
                    }
                }
            } else {
                // 开关卡（与下方网格 16dp，对照设计稿）；卡片到顶栏的留白由
                // OverlaySheet 的 TopBarHeight 余量承担。整行可点切换，整行按压反馈铺满卡片
                item(key = DayImageSwitchesKey) {
                    SettingsCard(
                        hazeState = sheetHazeState,
                        items = listOf(
                            SettingsCardItem.Toggle(
                                label = stringResource(R.string.day_image_random_title),
                                description = stringResource(R.string.day_image_random_desc),
                                checked = randomEnabled,
                                onCheckedChange = onRandomChange,
                            ),
                            SettingsCardItem.Toggle(
                                label = stringResource(R.string.day_image_parallax_title),
                                description = stringResource(R.string.day_image_parallax_desc),
                                checked = parallaxEnabled,
                                onCheckedChange = onParallaxChange,
                            ),
                        ),
                        modifier = Modifier.padding(bottom = DayImageGridTopGap),
                    )
                }
                // 网格列数与单元宽在组合期算好（lazy 列表 DSL 内不是组合上下文）：
                // 内容区可用宽 = 窗口宽 − 浮层左右页边距，与列模式下 BoxWithConstraints 同口径
                val rows = images.chunked(gridColumns)
                itemsIndexed(
                    items = rows,
                    // 行内容作为 key：删除一张图后内容未变的行复用原 item，不重载
                    key = { _, row -> DayImageRowKeyPrefix + row.joinToString("|") },
                ) { rowIndex, row ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = if (rowIndex == rows.lastIndex) 0.dp else GridSpacing),
                        horizontalArrangement = Arrangement.spacedBy(GridSpacing),
                    ) {
                        row.forEach { name ->
                            key(name) {
                                DayImageCell(
                                    name = name,
                                    cellWidth = gridCellWidth,
                                    onSelect = onSelect,
                                    onLongClick = { selectedName, anchor ->
                                        menuTarget = MenuTarget(selectedName, anchor)
                                        menuVisible = true
                                    },
                                )
                            }
                        }
                        // 末行不足一列时补空位：保持每格同宽、左对齐
                        repeat(gridColumns - row.size) {
                            Spacer(Modifier.width(gridCellWidth))
                        }
                    }
                }
            }
        },
    )

    menuTarget?.let { target ->
        ImageMenuPopup(
            anchor = target.anchor,
            expanded = menuVisible,
            onDismiss = { menuVisible = false },
            onDelete = {
                menuVisible = false
                onDelete(target.name)
            },
            // 当前背景图不可删：删除项置灰（negative 色）不可点
            deleteEnabled = target.name != currentImage,
            hazeState = sheetHazeState,
            // 锚点保留到退场播完，同 ScheduleScreen 的 menuAnchor
            onExitFinished = { menuTarget = null },
        )
    }
}

/** 网格单格：单元宽扣除 12dp 间隙均分，单击选中，长按弹上下文菜单（[onLongClick] 带该图窗口坐标作菜单锚点） */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DayImageCell(
    name: String,
    cellWidth: Dp,
    onSelect: (String) -> Unit,
    onLongClick: (String, Rect) -> Unit,
) {
    val context = LocalContext.current
    val press = remember { MutableInteractionSource() }
    val bounds = remember(name) { BoundsHolder() }
    AsyncImage(
        model = DayImageStore.imageFile(context, name),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        // 按压反馈手动配对（长按菜单要 combinedClickable，pressClickable 只接单击），
        // 反馈与 clip 的相对位置同 pressClickable 惯例：反馈在外侧（放大不被裁掉）、
        // 提亮轮廓与圆角对齐
        modifier = Modifier
            .width(cellWidth)
            .aspectRatio(CellAspectRatio)
            .onGloballyPositioned { bounds.value = it.boundsInWindow() }
            .pressFeedback(press, DayImageCellShape)
            .clip(DayImageCellShape)
            .combinedClickable(
                interactionSource = press,
                indication = null,
                onClick = { onSelect(name) },
                onLongClick = { onLongClick(name, bounds.value) },
            ),
    )
}

// 网格与开关卡的间距（对照设计稿）
private val DayImageGridTopGap = 16.dp

// lazy 列表稳定 key（空态 / 开关卡常驻，行 key 由行内容拼出——见 lazyContent）
private const val DayImageEmptyKey = "day_image_empty"
private const val DayImageSwitchesKey = "day_image_switches"
private const val DayImageRowKeyPrefix = "day_image_row:"

/** 菜单上缘压进图片底缘的量：菜单贴着图片长出来，而不是悬空在下方（同课表右键菜单） */
private val MenuOverlap = 12.dp

/** 菜单左缘相对图片左缘的内缩（同课表右键菜单） */
private val MenuLeftInset = 8.dp

/**
 * 长按图片弹出的上下文菜单（单组单项「删除」）：[PopupMenuPopup] 共享宿主
 * （同课表右键菜单的 ContextMenuPopup 范式）。
 *
 * 定位只认长按那张图的窗口坐标 [anchor]（菜单贴它的左下角长出），翻转、安全区钳位与
 * 生长锚点由 [PopupMenuPopup] 的 [com.fangyi.classpp.ui.components.MenuPlacement] 统一处理。
 * 生命周期走「锚点 + 可见性」两态（同 ScheduleScreen）：宿主收起只翻 [expanded]，锚点
 * 保留到退场播完（[onExitFinished] 后再清）——删除动作照旧与收起同帧执行，视觉移除
 * 交给退场动画；退场 120ms 里菜单内容稳定、行点击动作仍可命中（退场期间行已锁，A2）。
 * [hazeState] 传浮层的共享采样源（滚动列）：菜单卡对背后的网格内容做毛玻璃
 * （跨 Popup 窗口采样，同周数弹窗/排序菜单材质）；null 退化为不透明白卡（@Preview 用）。
 * [deleteEnabled] = false（长按的是当前背景图）时删除项置灰（negative 色）不可点。
 */
@Composable
private fun ImageMenuPopup(
    anchor: Rect,
    expanded: Boolean,
    onDismiss: () -> Unit,
    onDelete: () -> Unit,
    deleteEnabled: Boolean,
    hazeState: HazeState?,
    onExitFinished: () -> Unit = {},
) {
    PopupMenuPopup(
        expanded = expanded,
        onDismiss = onDismiss,
        sections = listOf(
            PopupMenuSection(
                items = listOf(
                    PopupMenuItem(
                        label = stringResource(R.string.day_image_delete),
                        icon = FreshIcons.Delete,
                        enabled = deleteEnabled,
                        destructive = true,
                        onClick = onDelete,
                    ),
                ),
            ),
        ),
        placement = MenuPlacement(
            gravity = MenuGravity.BottomStart,
            gap = 0.dp,
            overlap = MenuOverlap,
            inset = MenuLeftInset,
        ),
        anchor = anchor,
        hazeState = hazeState,
        onExitFinished = onExitFinished,
    )
}

/** 长按菜单的目标：图片文件名 + 长按那一刻该图的窗口坐标（菜单锚点） */
private class MenuTarget(val name: String, val anchor: Rect)

/**
 * 图片窗口坐标（长按弹菜单的锚点）：只在长按回调里读，故存普通字段而非 Compose state
 * ——写在 onGloballyPositioned 里也不会像 state 那样让布局阶段触发重组（CourseGrid 同款）。
 */
private class BoundsHolder {
    var value: Rect = Rect.Zero
}
