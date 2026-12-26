package com.fangyi.freshui.component

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.IntrinsicMeasureScope
import androidx.compose.ui.layout.IntrinsicMeasurable
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.MeasurePolicy
import androidx.compose.ui.layout.MeasureResult
import androidx.compose.ui.layout.MeasureScope
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.motion.BlurRevealState
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.blurRevealLayer
import com.fangyi.freshui.motion.rememberBlurRevealState
import com.fangyi.freshui.theme.SettingsCardShape
import com.fangyi.freshui.theme.SheetFieldHeight
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * 内容浮现的槽位进度阈值：弹簧展开没有固定时长，让位走到接近全高后再让内容起播
 * 模糊浮现——「让位将尽、顺势浮现」（同 RevealExpandable 的领先量语义，那边 160ms
 * 处约 97.9%）。单一效果参数，留在本文件。
 */
private const val RevealStartFraction = 0.97f

/**
 * 槽位弹簧的吸附阈值（高度比例单位）：槽位弹簧跑在 0..1 的比例上，默认阈值 0.01
 * 意味着收尾一帧吸附掉单行高度的 1%~1.5%——多行合计数百 dp 时一帧跳变数个 dp，
 * 「多行收起为一行」的顿挫正出自这里（同 Motion.settle 的阈值语义）。0.0005 在
 * 常规行高上折算 0.1~0.3px，吸附隐形；多出的亚像素收尾肉眼不可见。
 */
internal const val SlotSpringVisibilityThreshold = 0.0005f

/**
 * 设置卡单行的运行期条目：稳定身份（[label] 匹配）、当前内容、显隐目标与槽位高度比例。
 * 条目的组合状态（标签交叉模糊、弹出菜单、按压源等）随 [id] 跨列表改写保留。
 */
@Stable
internal class SettingsCardRowEntry<T : Any>(
    val id: Long,
    label: String,
    initialItem: T,
    initialVisible: Boolean,
) {
    /** 展示快照：稳定行仅在内容真变化时原地更新；退场行冻结在最后一次的值，谢幕期间不含糊 */
    var item by mutableStateOf(initialItem)

    /** 最新条目（普通字段，不进快照）：仅回调实例变化时展示快照不更新，回调经 [latest] 取最新 */
    var latestItem: T = initialItem

    /** 稳定取最新条目的入口：行内容在点击 / 变更回调里经它调用最新 lambda */
    val latest: () -> T = { latestItem }

    /** 行数变化时配对稳定行用的身份键（行数不变的原位改写会同步刷新） */
    var label: String = label

    /** 显隐目标：翻 false 播「模糊谢幕 → 槽位收拢」，播完由宿主收回条目 */
    var visible by mutableStateOf(initialVisible)

    /**
     * 新行入场摆渡：先以收起态组合一帧，再由槽位翻 [visible]——首帧即 visible 会按
     * 「首帧只算出现」直接落位，没有让位与浮现（同 BlurReveal 的首帧约定）。
     */
    var enterPending by mutableStateOf(false)

    /** 槽位高度比例（1 = 全高）：布局期按它折算行高，整卡高度与落点随行逐帧渐变 */
    val fraction = Animatable(if (initialVisible) 1f else 0f)

    /**
     * 槽位内容浮现进度（BlurReveal 图层态，1 = 完全呈现）：行槽位在组合期挂回本字段，
     * 整卡限差分摊读取——稳定行分摊的下限拉伸按「新行内容浮现进度」让回（见
     * [SettingsCardRows] 测量注释）。普通字段即可，进度本身是状态、读取点在测量期。
     */
    var revealState: BlurRevealState? = null
}

/**
 * 行集合状态：items 增删时按 [label] 配对稳定行（重复 label 按旧序先到先得），
 * 未配对的旧行原位退场、未配对的新项入场；行数不变时只按位置原地刷新内容——
 * 结构性动效只属于「行数变化」，文字改写由 BlurText 表达。
 */
@Stable
internal class SettingsCardRowsState<T : Any>(private val labelOf: (T) -> String) {

    val rows = mutableStateListOf<SettingsCardRowEntry<T>>()
    private var nextId = 0L

    /** 最近一次全稳定态的下限分摊总额（px）：入场期间稳定行按它「让回」拉伸 */
    var settledShareTotalPx = 0

    /** 首次组合按 items 直接铺行（全部在场，不播动效） */
    fun seed(items: List<T>) {
        items.forEach { rows += SettingsCardRowEntry(nextId++, labelOf(it), it, initialVisible = true) }
    }

    /**
     * 对账：[contentEquals] 判定两版条目的展示内容是否相同（比较展示字段、忽略回调实例）——
     * 相同则保留旧展示快照不写状态，只静默刷新 [SettingsCardRowEntry.latestItem] 供回调读取；
     * 不同才更新 [SettingsCardRowEntry.item] 触发该行重组。默认全量比较。
     */
    fun reconcile(
        items: List<T>,
        contentEquals: (T, T) -> Boolean = { old, new -> old == new },
    ) {
        if (items.size == rows.size) {
            items.forEachIndexed { index, item ->
                val entry = rows[index]
                entry.label = labelOf(item)
                entry.latestItem = item
                if (!contentEquals(entry.item, item)) entry.item = item
                // 极短窗口内的退场/入场残留：行数已复原，直接让行回到在场态
                if (!entry.visible) entry.visible = true
                if (entry.enterPending) entry.enterPending = false
            }
            return
        }

        val old = rows.toList()
        val unmatched = old.toMutableList()
        val kept = arrayOfNulls<SettingsCardRowEntry<T>>(items.size)
        items.forEachIndexed { index, item ->
            val label = labelOf(item)
            val hit = unmatched.indexOfFirst { it.label == label }
            if (hit >= 0) kept[index] = unmatched.removeAt(hit)
        }

        // 退场行保持原位：挂到旧序列里的前驱之后（前驱是首行则挂表头）；前驱本身退场时
        // 形成链，emit 递归展开——中间行移除时，它仍在自己的坑位谢幕，下方行随后收拢上来
        val removed: Set<SettingsCardRowEntry<T>> = unmatched.toHashSet()
        val headRemoved = mutableListOf<SettingsCardRowEntry<T>>()
        val attachedAfter = LinkedHashMap<SettingsCardRowEntry<T>, MutableList<SettingsCardRowEntry<T>>>()
        var previous: SettingsCardRowEntry<T>? = null
        old.forEach { entry ->
            if (entry in removed) {
                val predecessor = previous
                if (predecessor == null) {
                    headRemoved += entry
                } else {
                    attachedAfter.getOrPut(predecessor) { mutableListOf() } += entry
                }
                if (entry.visible) entry.visible = false
            }
            previous = entry
        }

        fun emit(entry: SettingsCardRowEntry<T>, out: MutableList<SettingsCardRowEntry<T>>) {
            out += entry
            attachedAfter[entry]?.forEach { emit(it, out) }
        }

        val render = mutableListOf<SettingsCardRowEntry<T>>()
        headRemoved.forEach { emit(it, render) }
        items.forEachIndexed { index, item ->
            val keptEntry = kept[index]
            if (keptEntry != null) {
                keptEntry.latestItem = item
                if (!contentEquals(keptEntry.item, item)) keptEntry.item = item
                if (!keptEntry.visible) keptEntry.visible = true
                keptEntry.enterPending = false
                emit(keptEntry, render)
            } else {
                render += SettingsCardRowEntry(nextId++, labelOf(item), item, initialVisible = false)
                    .apply { enterPending = true }
            }
        }
        if (render != rows) {
            rows.clear()
            rows.addAll(render)
        }
    }

    /** 退场播完才移除条目；若谢幕期间又被加回（visible 已翻回），保留原条目续播反向 */
    fun prune(entry: SettingsCardRowEntry<T>) {
        if (!entry.visible && !entry.enterPending) rows.remove(entry)
    }
}

/**
 * 设置卡/带图标设置卡的行集合骨架：白底 + [SettingsCardShape] 圆角外壳，逐行渲染 [rowContent]，
 * 并在 items 行数变化时播「让位 → 浮现 / 谢幕 → 收拢」两段式编排。展开/收起曲线与
 * app 的展开动画 Expandable 同源：让位按 [Motion.expandSpring]（欠阻尼弹簧，尾部约
 * 1.5% 过冲、带轻微回弹），走到接近全高后内容再走 [Motion.BlurRevealEnterMillis] 模糊
 * 浮现；退场内容先走 [Motion.BlurRevealExitMillis] 模糊谢幕，槽位随后按
 * [Motion.collapseSpring] 收拢。
 *
 * 布局与行高下限判法与既有实现一致：行高下限 [rowMinHeight] 判在整卡，整卡不足下限时
 * 差额均摊给各行撑高（只分给已完成动画的行，展开/收拢中的行不被下限撑住卡住动画；
 * 全部稳定时与旧版逐像素一致）。差额的释放方向做了时间化处理：入场期间稳定行的拉伸
 * 按「上一个全稳定态的分摊 × 新行内容浮现进度」逐帧让回（260ms 淡入曲线），与
 * 「多行→一行」在收拢尾段长回同速率——不会随展开弹簧的快起段两三帧蒸发（原行内容
 * 位置突变）。行高由槽位比例折算进整卡测量，比例动画逐帧驱动重测——卡高、行落点与
 * 其他行位移从同一进度派生，不会各走各的。
 */
@Composable
internal fun <T : Any> SettingsCardRows(
    items: List<T>,
    labelOf: (T) -> String,
    // 展示内容相等判定：忽略回调实例身份，避免每帧新 lambda 把兄弟行一并写回重组
    contentEquals: (T, T) -> Boolean = { old, new -> old == new },
    modifier: Modifier = Modifier,
    // 行与行之间的额外间距：默认 0 = 无缝堆叠（各行点区相接），> 0 = 行间留白
    rowSpacing: Dp = 0.dp,
    // 行高下限：默认 60dp（对齐 SheetTextField）；多行卡收紧行距时传小值
    rowMinHeight: Dp = SheetFieldHeight,
    // 卡内内容的上下内距：首行之前与末行之后各留一份
    contentVerticalPadding: Dp = 0.dp,
    rowContent: @Composable (item: T, latest: () -> T) -> Unit,
) {
    val state = remember { SettingsCardRowsState(labelOf).apply { seed(items) } }
    // 对账放 SideEffect，不把含 lambda 的 items 当 effect key（否则每次重组重启 effect，
    // 并把所有行写回一遍）。items / 比较器走 rememberUpdatedState 取最新；reconcile 内部
    // 只在展示内容或结构真变化时写展示状态，只换回调实例的兄弟行保持原快照不重组
    val latestItems by rememberUpdatedState(items)
    val latestContentEquals by rememberUpdatedState(contentEquals)
    SideEffect { state.reconcile(latestItems, latestContentEquals) }
    val rows = state.rows
    Layout(
        content = {
            rows.forEach { entry ->
                key(entry.id) {
                    SettingsCardRowSlot(
                        entry = entry,
                        onExited = { state.prune(entry) },
                    ) {
                        rowContent(entry.item, entry.latest)
                    }
                }
            }
        },
        modifier = modifier
            .fillMaxWidth()
            .clip(SettingsCardShape)
            .background(MaterialTheme.colorScheme.surface),
    ) { measurables, constraints ->
        val spacingPx = rowSpacing.roundToPx()
        val minHeightPx = rowMinHeight.roundToPx()
        val insetPx = contentVerticalPadding.roundToPx()
        val width = constraints.maxWidth
        // 逐帧读槽位比例：比例动画（绘制期外的普通状态读）驱动整卡重测，
        // 卡高与各行落点随让位/收拢连续变化
        val fractions = rows.map { it.fraction.value }
        // 同一个 Measurable 一次布局只允许 measure() 一次：各行「全高」先用 intrinsic
        // 查询（不产生正式测量），再乘槽位比例得到当前应占高度
        val fulls = measurables.map { it.minIntrinsicHeight(width) }
        val naturals = fulls.mapIndexed { index, full ->
            // 兜底取 0：万一测量跑在行集合收缩、组合尚未同步之间，残影槽位按收起处理，
            // 不会闪现一帧全高
            (full * fractions.getOrElse(index) { 0f }).roundToInt()
        }
        val contentHeight = naturals.sum() + spacingPx * (naturals.size - 1).coerceAtLeast(0) +
            insetPx * 2
        val cardHeight = if (naturals.isEmpty()) 0 else
            contentHeight.coerceAtLeast(minHeightPx).coerceAtMost(constraints.maxHeight)
        // 下限分摊的两个口径取大：
        // 1. 真实口径（退场行按真实比例计入，收拢方向的拉伸长回保持原手感）；
        // 2. 「让回」口径——入场行越过地板只需长到 ~14%（展开弹簧快起段的两三帧），
        //    仅按真实口径拉伸会在那时突然蒸发、原行内容位置突变。故入场期间再拿
        //    「上一个全稳定态的分摊总额」按新行内容浮现进度（260ms 淡入，绘制期外的
        //    时间曲线）逐帧让回，与「多行→一行」在收拢尾段长回同速率。
        // 全部稳定时两口径同值，分摊结果与旧实现逐像素一致；拉伸携带期的行高溢出
        // 由整卡圆角外壳裁剪，入场行内容尚不可见、无观感
        val shareRaw = (minHeightPx - contentHeight).coerceAtLeast(0)
        // 刷新「稳定态分摊」必须等浮现也完成：弹簧过冲段 fraction 已 ≥ 1 而内容还在浮现，
        // 此时按真实口径的 0 覆盖会让让回额度提前清零、拉伸在过冲穿越 1.0 的帧上突变
        val allSettled = rows.isNotEmpty() && rows.all {
            it.visible && !it.enterPending && it.fraction.value >= 1f &&
                (it.revealState?.value ?: 1f) >= 1f
        }
        if (allSettled) state.settledShareTotalPx = shareRaw
        val enteringReveal = rows
            .filter { it.visible && (it.revealState?.value ?: 1f) < 1f }
            .minOfOrNull { it.revealState?.value ?: 1f }
        val carry = if (enteringReveal != null) {
            (state.settledShareTotalPx * (1f - enteringReveal)).roundToInt()
        } else {
            0
        }
        val shareTotal = maxOf(shareRaw, carry)
        // 差额均摊给稳定行（余数按行序 +1px 补齐）；展开/收拢中的行（比例 < 1）不参与，
        // 否则槽位会被下限撑住、动画卡住
        val settled = naturals.indices.filter { fractions.getOrElse(it) { 0f } >= 1f }
        val shareBase = if (shareTotal > 0 && settled.isNotEmpty()) shareTotal / settled.size else 0
        val shareRemainder = if (shareBase > 0) shareTotal % settled.size else 0
        val placeables = measurables.mapIndexed { index, measurable ->
            val share = if (shareBase == 0) {
                0
            } else {
                val order = settled.indexOf(index)
                if (order < 0) 0 else shareBase + if (order < shareRemainder) 1 else 0
            }
            measurable.measure(
                constraints.copy(minHeight = (naturals[index] + share).coerceAtMost(constraints.maxHeight)),
            )
        }
        layout(width, cardHeight) {
            var y = insetPx
            placeables.forEach { placeable ->
                placeable.place(0, y)
                y += placeable.height + spacingPx
            }
        }
    }
}

/**
 * 单行槽位：行内容按原始尺寸测量（内容自带尺寸，不随槽位收拢重排），槽位按
 * [SettingsCardRows] 下发的 minHeight（已乘比例）占高并裁剪绘制；显隐由
 * [rememberBlurRevealState] + [blurRevealLayer] 驱动，节点常驻到谢幕播完才移除
 * （先谢幕、再收桌，同 RevealExpandable）。
 *
 * 入场：槽位先以内容全透明的状态按 [Motion.expandSpring] 张开（PopupMenuCard 同款两段
 * 果冻曲线：上升 200ms 冲到峰值、回程 240ms 落回，回弹长于展开），走到接近全高
 * （[RevealStartFraction]）后内容再模糊浮现。退场：内容先播
 * [Motion.BlurRevealExitMillis] 模糊谢幕（槽位保持全高），播完槽位按
 * [Motion.collapseSpring] 收拢，其余行跟随合拢。
 */
@Composable
private fun SettingsCardRowSlot(
    entry: SettingsCardRowEntry<*>,
    onExited: () -> Unit,
    content: @Composable () -> Unit,
) {
    // 新行摆渡：先以收起态组合一帧，再翻显隐目标触发入场（首帧直接 visible 只会原地落位）
    if (entry.enterPending) {
        LaunchedEffect(Unit) {
            entry.enterPending = false
            entry.visible = true
        }
    }
    var contentVisible by remember { mutableStateOf(entry.visible) }
    val reveal = rememberBlurRevealState(visible = contentVisible)
    // 挂回行条目：整卡限差分摊按「内容浮现进度」让回稳定行的拉伸（见 SettingsCardRows 测量注释）
    entry.revealState = reveal
    val exited = rememberUpdatedState(onExited)
    val targetVisible = entry.visible
    LaunchedEffect(targetVisible) {
        if (targetVisible) {
            // 让位与 app 的展开动画 Expandable 同一条果冻曲线（上升 200ms + 回程 240ms），
            // 卡片张开带果冻回弹、终点精确落 1
            if (entry.fraction.value < 1f) {
                launch {
                    entry.fraction.animateTo(
                        targetValue = 1f,
                        animationSpec = Motion.expandSpring(SlotSpringVisibilityThreshold),
                    )
                }
            }
            if (!contentVisible) {
                // 让位走到接近全高再让内容浮现（沿用 RevealExpandable「让位将尽、顺势浮现」
                // 的错峰口径）；槽位已在阈值之上则立即续播
                snapshotFlow { entry.fraction.value }.first { it >= RevealStartFraction }
                contentVisible = true
            }
        } else if (!entry.enterPending) {
            val wasRevealed = contentVisible
            contentVisible = false
            // 先谢幕：本值结束时图层 alpha 恰好归零，槽位此后才收
            if (wasRevealed) delay(Motion.BlurRevealExitMillis.toLong())
            // 吸附阈值按比例单位折算：多行同时收拢时收尾一帧不跳变，跟随的兄弟行不受顿挫
            entry.fraction.animateTo(0f, Motion.collapseSpring(SlotSpringVisibilityThreshold))
            exited.value()
        }
    }
    Layout(
        content = {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(
                        if (reveal.isAnimating) Modifier.blurRevealLayer(reveal) else Modifier,
                    ),
                // 下限撑高时把 min 约束传给行内容：与旧版「行直接带 60dp 下限测量」一致，
                // 行内容垂直居中、整行点区/按压反馈铺满分配高
                propagateMinConstraints = true,
            ) {
                content()
            }
        },
        modifier = Modifier
            .fillMaxWidth()
            .drawWithContent {
                // 收拢/张开期间把内容裁在槽位内；稳态（比例 1）不裁剪，
                // 行按压放大的溢出照旧由整卡圆角外壳兜住
                if (entry.fraction.value < 1f) {
                    clipRect(0f, 0f, size.width, size.height) { this@drawWithContent.drawContent() }
                } else {
                    drawContent()
                }
            },
        measurePolicy = RowSlotMeasurePolicy,
    )
}

/**
 * 槽位测量策略：高度完全由外部约束（整卡下发的「自然高 × 比例 + 下限分摊」）决定，
 * 内容按原尺寸测量、从顶部裁切绘制。
 *
 * intrinsic 必须显式覆写：默认实现是「以 minHeight = 0 跑一遍 measure 取结果」，
 * 而本策略报的是 `constraints.minHeight`——intrinsic 探测下为 0，整卡会把每行的
 * 自然高算成 0，行间距与卡高全塌。这里直接下传内容的自然高，整卡的下限分摊
 * （`minIntrinsicHeight` 查询）才对得上「全高 × 比例」的折算。
 */
private object RowSlotMeasurePolicy : MeasurePolicy {
    override fun MeasureScope.measure(
        measurables: List<Measurable>,
        constraints: Constraints,
    ): MeasureResult {
        val placeable = measurables.first().measure(constraints)
        return layout(constraints.maxWidth, constraints.minHeight) {
            placeable.place(0, 0)
        }
    }

    override fun IntrinsicMeasureScope.minIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int = measurables.maxOfOrNull { it.minIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicWidth(
        measurables: List<IntrinsicMeasurable>,
        height: Int,
    ): Int = measurables.maxOfOrNull { it.maxIntrinsicWidth(height) } ?: 0

    override fun IntrinsicMeasureScope.minIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int = measurables.maxOfOrNull { it.minIntrinsicHeight(width) } ?: 0

    override fun IntrinsicMeasureScope.maxIntrinsicHeight(
        measurables: List<IntrinsicMeasurable>,
        width: Int,
    ): Int = measurables.maxOfOrNull { it.maxIntrinsicHeight(width) } ?: 0
}
