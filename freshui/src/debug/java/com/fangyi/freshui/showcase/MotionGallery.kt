package com.fangyi.freshui.showcase

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.component.RowChoiceCard
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.effect.glassSurface
import com.fangyi.freshui.motion.BlurReveal
import com.fangyi.freshui.motion.BlurText
import com.fangyi.freshui.motion.CrossPages
import com.fangyi.freshui.motion.Expandable
import com.fangyi.freshui.motion.LocalLiquidSoftness
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.PageOverlayTransition
import com.fangyi.freshui.motion.ProvideOverscroll
import com.fangyi.freshui.motion.RevealExpandable
import com.fangyi.freshui.motion.RubberBandLazyColumn
import com.fangyi.freshui.motion.blurRevealLayer
import com.fangyi.freshui.motion.containedRubberBandVerticalScroll
import com.fangyi.freshui.motion.glassPressFeedback
import com.fangyi.freshui.motion.liquidGlassGesture
import com.fangyi.freshui.motion.liquidGlassLayer
import com.fangyi.freshui.motion.pageOverlayParallax
import com.fangyi.freshui.motion.popupMotionScale
import com.fangyi.freshui.motion.pressClickable
import com.fangyi.freshui.motion.pressDragSelect
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.motion.rememberBlurRevealState
import com.fangyi.freshui.motion.rememberCardShrinkMotion
import com.fangyi.freshui.motion.rememberLiquidGlassState
import com.fangyi.freshui.motion.rememberPageOverlayTransitionState
import com.fangyi.freshui.motion.rememberPopupMotion
import com.fangyi.freshui.motion.rememberPressDragTargets
import com.fangyi.freshui.motion.rubberBandHorizontalScroll
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.PillShape
import com.fangyi.freshui.theme.RowShape
import com.fangyi.freshui.theme.SheetCardShape
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.freshTextStyles
import kotlin.math.roundToInt

/**
 * 动效与手势陈列：FreshUI 的 motion / effect 原语（组件陈列之外的全部交互特性）。
 *
 * - 按压反馈与指尖光斑：`pressClickable`、`glassPressFeedback` + `glassSurface`（三材质共用的
 *   Q 弹按压、指尖光斑与液态鼓起）；
 * - 液态拖拽形变：`rememberLiquidGlassState` + `liquidGlassGesture` + `liquidGlassLayer` +
 *   `LocalLiquidSoftness`（软硬档实时调节）；
 * - 橡皮筋过滚动：`ProvideOverscroll` 作用域下的 `RubberBandLazyColumn`、
 *   `rubberBandHorizontalScroll` 与 `containedRubberBandVerticalScroll`；
 * - 展开收起：`Expandable` 果冻弹簧窗帘式揭示；
 * - 按住拖动选中：`rememberPressDragTargets` + `Modifier.pressDragSelect`；
 * - 弹层进出场：`rememberPopupMotion` + `popupMotionScale`；
 * - 页面覆盖层转场：`PageOverlayTransition` + `pageOverlayParallax`；
 * - 交叉切页：`CrossPages`；
 * - 卡片缩小回弹：`rememberCardShrinkMotion`；
 * - 模糊浮现：`rememberBlurRevealState` + `blurRevealLayer`、`BlurReveal`、`RevealExpandable`、
 *   `BlurText`。
 *
 * 行为 / 性能型 API 不产生独立视觉，无预览，契约写在各自 KDoc：`sharePointerInputWithSiblings`、
 * `blockScrollWhile`、`rememberSystemAnimationsEnabled`、`DragDirectionLock` /
 * `detectHorizontalSwipeGestures`、`transitionFreeze` / `FreezeFrame`、`rememberDeviceCornerRadius`、
 * `rememberOffsetOverscrollFactory`。`TiltParallax` 是 Android 重力传感器视差，Web 画廊不编译。
 */
@Composable
internal fun MotionGallery() {
    ShowcaseSection("按压反馈与指尖光斑") {
        PressFeedbackSample()
    }

    ShowcaseSection("液态拖拽形变") {
        LiquidDragSample()
    }

    ShowcaseSection("橡皮筋过滚动") {
        ProvideOverscroll {
            RubberBandSample()
        }
    }

    ShowcaseSection("Expandable 展开收起") {
        ExpandableSample()
    }

    ShowcaseSection("按住拖动选中") {
        DragSelectSample()
    }

    ShowcaseSection("弹层进出场") {
        PopupMotionSample()
    }

    ShowcaseSection("页面覆盖层转场") {
        OverlayTransitionSample()
    }

    ShowcaseSection("CrossPages 交叉切页") {
        CrossPagesSample()
    }

    ShowcaseSection("卡片缩小回弹") {
        CardShrinkSample()
    }

    ShowcaseSection("模糊浮现图层") {
        BlurRevealStateSample()
    }

    ShowcaseSection("BlurReveal 模糊浮现 / 消失") {
        var shown by remember { mutableStateOf(true) }
        BlurReveal(visible = shown) {
            SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { shown = false }) {
                Text(
                    text = "点我消失",
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        BlurReveal(visible = !shown) {
            SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { shown = true }) {
                Text(
                    text = "点我浮现",
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }

    ShowcaseSection("RevealExpandable 让位后模糊浮现") {
        var shown by remember { mutableStateOf(false) }
        SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { shown = !shown }) {
            Text(
                text = if (shown) "点我收起" else "点我展开",
                style = MaterialTheme.freshTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        RevealExpandable(expanded = shown) {
            SheetCard(modifier = Modifier.fillMaxWidth(), onClick = {}) {
                Text(
                    text = "内容卡",
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
        SheetCard(modifier = Modifier.fillMaxWidth(), onClick = {}) {
            Text(
                text = "邻居卡",
                style = MaterialTheme.freshTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    ShowcaseSection("BlurText 文字交叉模糊") {
        var index by remember { mutableIntStateOf(0) }
        val words = listOf("高等数学", "大学物理", "线性代数与解析几何")
        SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { index = (index + 1) % words.size }) {
            BlurText(
                text = words[index],
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            ) { value, textModifier ->
                Text(
                    text = value,
                    modifier = textModifier,
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

/** 按压反馈：`pressClickable` 整卡放大提亮 + 玻璃胶囊的 Q 弹按压 / 指尖光斑 / 液态鼓起。 */
@Composable
private fun PressFeedbackSample() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(SheetCardShape)
            .pressClickable(shape = SheetCardShape, scale = 1.03f, onClick = {})
            .background(MaterialTheme.colorScheme.surface)
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Text(
            text = "pressClickable：按住放大并提亮",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    val press = remember { MutableInteractionSource() }
    val liquid = rememberLiquidGlassState()
    val pillShape = PillShape
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .liquidGlassLayer(liquid)
            .glassPressFeedback(
                interactionSource = press,
                shape = pillShape,
                liquid = liquid,
                liquidDeform = true,
            )
            .graphicsLayer {
                shape = pillShape
                clip = true
                shadowElevation = 30.dp.toPx()
                spotShadowColor = Color.Black.copy(alpha = 0.25f)
            }
            .glassSurface(
                state = null,
                containerColor = MaterialTheme.colorScheme.primary,
                shape = pillShape,
                lightOrigin = { liquid.light },
                spotStrength = { liquid.pressProgress },
                spotSpread = { liquid.spotSpread },
            )
            .clickable(interactionSource = press, indication = null, onClick = {}),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "按住：Q 弹按压 + 指尖光斑 + 液态鼓起",
            style = MaterialTheme.freshTextStyles.pillButton,
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

/** 液态拖拽形变：按住拖动整卡鼓起 / 拉伸 / 跟手 / 松手回弹，软硬档可调。 */
@Composable
private fun LiquidDragSample() {
    val softness = remember { mutableFloatStateOf(Motion.LiquidSoftnessDefault) }
    CompositionLocalProvider(LocalLiquidSoftness provides softness) {
        val liquid = rememberLiquidGlassState()
        val cardShape = RowShape
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .liquidGlassLayer(liquid)
                .graphicsLayer {
                    shape = cardShape
                    clip = true
                    shadowElevation = 30.dp.toPx()
                    spotShadowColor = Color.Black.copy(alpha = 0.25f)
                }
                .glassSurface(
                    state = null,
                    containerColor = MaterialTheme.colorScheme.surface,
                    shape = cardShape,
                    lightOrigin = { liquid.light },
                    spotStrength = { liquid.pressProgress },
                    spotSpread = { liquid.spotSpread },
                )
                .liquidGlassGesture(liquid),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "按住并拖动我：鼓起、拉伸、跟手与回弹",
                style = MaterialTheme.freshTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        SettingsCard(
            items = listOf(
                SettingsCardItem.Slider(
                    label = "液态软硬档（0 最硬，1 最软）",
                    value = softness.floatValue,
                    onValueChange = { softness.floatValue = it },
                    valueText = "${(softness.floatValue * 100).roundToInt()}%",
                    defaultValue = Motion.LiquidSoftnessDefault,
                ),
            ),
        )
    }
}

/** 橡皮筋过滚动：定高列表与不足一屏的横向行，拖到边缘继续拉有阻尼回弹。 */
@Composable
private fun RubberBandSample() {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(180.dp),
    ) {
        RubberBandLazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(CardSectionSpacing),
        ) {
            items(8) { index ->
                SheetCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "列表项 ${index + 1}：拖到边缘继续拉出橡皮筋",
                        style = MaterialTheme.freshTextStyles.fieldLabel,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .rubberBandHorizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(3) { index ->
            Box(
                modifier = Modifier
                    .clip(PillShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Text(
                    text = "横向标签 ${index + 1}",
                    style = MaterialTheme.freshTextStyles.noteProperty,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
    // 自包含橡皮筋：嵌在卡片里的短列表，到边继续拉在卡内回弹，不把外层页面带走
    SheetCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .containedRubberBandVerticalScroll(
                    state = rememberScrollState(),
                    maxHeight = 120.dp,
                ),
        ) {
            repeat(6) { index ->
                Text(
                    text = "卡内列表项 ${index + 1}：拉到头继续拉在卡内回弹",
                    style = MaterialTheme.freshTextStyles.noteProperty,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(vertical = 6.dp),
                )
            }
        }
    }
}

/** 展开收起：`Expandable` 果冻弹簧 + 窗帘式揭示，邻居实时让位。 */
@Composable
private fun ExpandableSample() {
    var expanded by remember { mutableStateOf(true) }
    SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { expanded = !expanded }) {
        Text(
            text = if (expanded) "点我收起" else "点我展开",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Expandable(expanded = expanded) {
        SheetCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "展开内容：果冻弹簧 + 窗帘式揭示",
                style = MaterialTheme.freshTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    SheetCard(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "邻居卡（随展开实时让位）",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

/** 按住拖动选中：按住某格滑到另一格，高亮随指尖换格，松手选中。 */
@Composable
private fun DragSelectSample() {
    var selected by remember { mutableIntStateOf(3) }
    val targets = rememberPressDragTargets()
    val cellShape = RowShape
    Text(
        text = "按住某格滑到另一格：高亮跟手，松手选中",
        style = MaterialTheme.freshTextStyles.noteProperty,
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .onGloballyPositioned { targets.placeContainer(it) }
            .pressDragSelect(
                targets = targets,
                onSelect = { value -> selected = value },
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        (1..12).toList().chunked(6).forEach { rowValues ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowValues.forEach { value ->
                    val press = targets.sourceOf(value)
                    val isSelected = value == selected
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            // 坐标取未缩放的那一档（必须在 pressFeedback 图层之外）
                            .onGloballyPositioned { targets.placeTarget(value, it) }
                            .pressFeedback(press, cellShape)
                            .clip(cellShape)
                            .background(
                                if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface
                                },
                            )
                            .clickable(
                                interactionSource = press,
                                indication = null,
                                onClick = { selected = value },
                            ),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = value.toString(),
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

/** 弹层进出场：`rememberPopupMotion` + `popupMotionScale` 的果冻缩放与尾淡。 */
@Composable
private fun PopupMotionSample() {
    var expanded by remember { mutableStateOf(false) }
    val motion = rememberPopupMotion(expanded = expanded)
    SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { expanded = !expanded }) {
        Text(
            text = if (expanded) "点我收起弹层卡" else "点我弹出弹层卡",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (motion.shown) {
            SheetCard(
                modifier = Modifier
                    .fillMaxWidth(0.72f)
                    .popupMotionScale(motion),
            ) {
                Text(
                    text = "果冻缩放进出场的弹层卡",
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** 页面覆盖层转场：覆盖页从右缘滑入，底层页视差让位 + 压暗遮罩。 */
@Composable
private fun OverlayTransitionSample() {
    var visible by remember { mutableStateOf(false) }
    val state = rememberPageOverlayTransitionState()
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
            .clip(SheetCardShape),
    ) {
        PageOverlayTransition(
            visible = visible,
            modifier = Modifier.fillMaxSize(),
            state = state,
            behind = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pageOverlayParallax(state)
                        .background(MaterialTheme.colorScheme.surface),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "底层页",
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        SheetCard(onClick = { visible = true }) {
                            Text(
                                text = "打开覆盖页",
                                style = MaterialTheme.freshTextStyles.fieldLabel,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            },
            overlay = {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
                ) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "覆盖页：右滑入场，下层视差让位",
                            style = MaterialTheme.freshTextStyles.fieldLabel,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        SheetCard(onClick = { visible = false }) {
                            Text(
                                text = "返回",
                                style = MaterialTheme.freshTextStyles.fieldLabel,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            },
        )
    }
}

/** 交叉切页：`CrossPages` 层级交叉淡入淡出 + 浮起缩放，状态经 SaveableStateProvider 保活。 */
@Composable
private fun CrossPagesSample() {
    var page by remember { mutableIntStateOf(0) }
    RowChoiceCard(
        options = listOf("页 A", "页 B", "页 C"),
        selectedIndex = page,
        onSelect = { page = it },
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(120.dp),
    ) {
        CrossPages(
            selectedKey = page,
            modifier = Modifier.fillMaxSize(),
        ) { key ->
            SheetCard(modifier = Modifier.fillMaxSize()) {
                Text(
                    text = "页面 ${'A' + key}：交叉淡入淡出 + 浮起缩放，旧页退场后卸载",
                    style = MaterialTheme.freshTextStyles.fieldLabel,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** 卡片缩小回弹：`rememberCardShrinkMotion` 的进度句柄驱动缩放与透明度。 */
@Composable
private fun CardShrinkSample() {
    var active by remember { mutableStateOf(false) }
    val shrink = rememberCardShrinkMotion(active = active)
    SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { active = !active }) {
        Text(
            text = if (active) "点我回弹放大" else "点我缩小成卡",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(0.86f)
                .height(96.dp)
                .graphicsLayer {
                    val progress = shrink.progress.value
                    val scale = 1f - 0.18f * progress
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f - 0.35f * progress
                }
                .clip(RowShape)
                .background(MaterialTheme.colorScheme.surface),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "网页冻结卡：缩小与回弹",
                style = MaterialTheme.freshTextStyles.fieldLabel,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

/** 模糊浮现图层：`rememberBlurRevealState` + `Modifier.blurRevealLayer` 自管进度。 */
@Composable
private fun BlurRevealStateSample() {
    var visible by remember { mutableStateOf(true) }
    val revealState = rememberBlurRevealState(visible = visible)
    SheetCard(modifier = Modifier.fillMaxWidth(), onClick = { visible = !visible }) {
        Text(
            text = if (visible) "点我隐藏标题" else "点我显示标题",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "自管进度的模糊浮现标题",
            style = MaterialTheme.freshTextStyles.fieldLabel,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = if (revealState.isAnimating) {
                Modifier.blurRevealLayer(revealState, transform = false)
            } else {
                Modifier
            },
        )
    }
}
