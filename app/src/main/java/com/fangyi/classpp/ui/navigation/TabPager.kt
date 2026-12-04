package com.fangyi.classpp.ui.navigation

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.withFrameNanos
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.zIndex
import com.fangyi.freshui.motion.Motion
import com.fangyi.freshui.motion.TabTransitionState
import com.fangyi.freshui.motion.rememberDeviceCornerRadius
import com.kyant.shapes.UnevenRoundedRectangle
import kotlin.math.roundToInt
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * tab 页转场状态机：惰性挂载 + 常驻不销毁的页面仓库与切页动画驱动（原内联在
 * MainActivity，纯搬移）。持有 [selectedTab]（Saver 持久化，旋转/进程重建后保持）、
 * 每页一份 [TabPageState]，并提供 [selectTab]/[reRecordParkedTabs] 两个动作入口；
 * 渲染由 [TabPager] 完成，页面内容经 content lambda 由调用方装配。
 *
 * scope 经 [rememberTabPagerState] 以 SideEffect 注入（不进 Saver——协程作用域不可
 * 序列化）。[selectTab] 刻意**不**做 suspend 由调用方提供 scope：通知落页的
 * LaunchedEffect 消费 pendingNotificationTab 后置空触发自身重启，若动画协程是该
 * effect 的子协程会被中途取消——长生命周期 scope（组合作用域）正是动画连贯的关键。
 */
@Stable
class TabPagerState internal constructor(initialTab: AppTab) {

    /** 当前选中页；写入一律经 [selectTab]（先动 z 序再启动动画，与挂载同帧） */
    var selectedTab by mutableStateOf(initialTab)
        private set

    /**
     * 惰性挂载：启动只组合默认页，其余页首次选中才进组合，挂载成本推迟到
     * 第一次访问。挂载后常驻（切走时停靠屏外、渲染层剔除，不销毁）——按 key
     * 重建课表页会首帧 headerHeight 跳闪，常驻保住状态，惰性省掉启动开销
     */
    private val mountedTabs = mutableStateListOf(initialTab)

    /** 每页一份的转场状态（首选取值即原位）：x 页宽分数（0=原位、±1=相邻屏外）、
     * 透明度、缩放，动画全走 Animatable、每帧只更新 layer 矩阵 */
    private val pageStates = mutableMapOf<AppTab, TabPageState>()
        .apply { put(initialTab, TabPageState(0f)) }

    /** 递增 z 序：最新选中的页取最高值，永远盖住正在淡出的旧页；
     * 底部导航栏由调用方另用极大值压在所有页面之上 */
    private var zIndexTick by mutableFloatStateOf(0f)

    /** 动画协程作用域（组合作用域）；rememberTabPagerState 每次组合后 SideEffect 注入 */
    private var scope: CoroutineScope? = null

    internal fun attachScope(scope: CoroutineScope) {
        this.scope = scope
    }

    private val animationScope: CoroutineScope
        get() = requireNotNull(scope) { "TabPagerState 未经 rememberTabPagerState() 创建（scope 未注入）" }

    /**
     * 切 tab：旧页居中缩小淡出、新页从相对方向整屏滑入（无压暗、无圆角裁切，
     * 那是设置页覆盖层的专属效果）。方向由序号差决定；所有属性同一条 spec
     * （Motion.TabMillis + Motion.Overlay，与设置页进场同一节奏）同帧启动
     */
    fun selectTab(tab: AppTab) {
        if (tab == selectedTab) return
        val from = selectedTab
        // 新页在右则从右缘滑入，在左则从左缘滑入
        val dir = if (tab.ordinal > from.ordinal) 1f else -1f
        selectedTab = tab
        // 本次才挂载的新页：首帧留给组合/布局/Haze 初始化，动画晚一帧启动
        val newlyMounted = tab !in mountedTabs
        if (newlyMounted) {
            mountedTabs.add(tab)
            // 与组合同帧生效：初始 x 即滑入起点，首帧就在屏外、不会闪现原位
            pageStates[tab] = TabPageState(dir)
        }
        zIndexTick += 1f
        pageStates.getValue(tab).zIndex = zIndexTick
        val spec = tween<Float>(durationMillis = Motion.TabMillis, easing = Motion.Overlay)
        val incoming = pageStates.getValue(tab)
        // 首绘制就绪：尚未画过一帧的页（本次才挂载）先把动画推迟到「首绘制 + 1 帧」，
        // 让组合/布局/Haze 初始化落在不可见的帧里；上限 TabFirstDrawTimeoutMillis，
        // 超时照常启动。只建一份信号、新旧两侧等同一个——两侧必须同帧起步；
        // 已画过的页（预热挂载、二次切换）直通零等待
        val drawReady: Deferred<Unit>? = if (incoming.hasDrawn) {
            null
        } else {
            animationScope.async { awaitFirstDrawFrames(incoming) }
        }
        animationScope.launch {
            drawReady?.await()
            val gen = ++incoming.generation
            if (incoming.alpha.value <= 0f) {
                // 隐藏页停靠屏外：先把三属性摆到滑入起点（此刻不可见，无跳变），
                // 再整屏滑入——滑入全程不透明，不叠淡入淡出。转场全程只有图层
                // 矩阵在动，页面显示列表（含顶栏已画好的模糊）原样复用，不重画
                incoming.x.snapTo(dir)
                incoming.alpha.snapTo(1f)
                incoming.scale.snapTo(1f)
                incoming.x.animateTo(0f, spec)
            } else {
                // 转场中途被再次选中：从当前值就地淡回原位，不重新定位
                launch { incoming.x.animateTo(0f, spec) }
                launch { incoming.alpha.animateTo(1f, spec) }
                incoming.scale.animateTo(1f, spec)
            }
        }
        pageStates.getValue(from).let { outgoing ->
            animationScope.launch {
                // 与新页同帧起步：等同一个首绘制信号，新页挂载那一帧先不推进
                drawReady?.await()
                val gen = ++outgoing.generation
                // 旧页原位不动（x 归 0 兜住中途被切换的残位）、居中缩小淡出，
                // 与新页滑入同 spec 同帧；Animatable 互斥保证连点时各属性
                // 一律从当前值继续，任何连点序列都无跳变
                launch { outgoing.x.animateTo(0f, spec) }
                launch { outgoing.scale.animateTo(Motion.TabShrinkScale, spec) }
                // 末位的 alpha 直接挂起等待（不可包 launch）：外层协程要等淡出彻底完成
                // 才走停靠；中途被再次选中时 Animatable 互斥取消的正是此刻挂起的外层协程，
                // generation 守卫与「停靠在淡出之后」都靠这一行的挂起语义成立
                outgoing.alpha.animateTo(0f, spec)
                if (outgoing.generation == gen) {
                    // 彻底淡出后停靠屏外：命中测试收不到、渲染线程整层剔除。
                    // 停靠期间顶栏冻结层只重放、不重录；进多任务等场景系统
                    // 会丢弃不可见窗口的 RenderNode 显示列表，故回前台时由
                    // 调用方（MainActivity 的回前台/切主题 LaunchedEffect 经
                    // reRecordParkedTabs）回位一帧重录，冻结层跨后台保持有效。
                    // generation 守卫：若淡出途中该页又被选中，本协程已随
                    // Animatable 互斥被取消，不会走到这里
                    outgoing.x.snapTo(dir * TabParkFraction)
                    outgoing.scale.snapTo(1f)
                }
            }
        }
    }

    /**
     * 停靠页顶栏冻结帧回位重录（回前台与主题切换共用，时机由调用方的
     * LaunchedEffect 触发）：给停靠页造一帧原位绘制时机——x 归零（alpha=0 且压在
     * 当前页之下，不可见、无实际命中风险）→ 位置回调把 haze 几何刷回就位值 →
     * 该帧绘制照常走录制分支、冻结帧重录 → 再弹回停靠位。两次 withFrameNanos：
     * 第一次恢复在下一帧的动画相位（早于其绘制），第二次恢复时中间那帧已完成
     * 绘制并重录完毕，回弹才安全。就位页（被选中）逐帧自录、淡出中页（alpha>0）
     * 由转场协程管理，均跳过
     */
    fun reRecordParkedTabs() {
        mountedTabs.forEach { tab ->
            if (tab == selectedTab) return@forEach
            val page = pageStates.getValue(tab)
            if (page.alpha.value > 0f) return@forEach
            animationScope.launch {
                val parkX = page.x.value
                page.x.snapTo(0f)
                withFrameNanos { }
                withFrameNanos { }
                // 这一帧内该页被再次选中（转场已接管 x、alpha=1）时不再回弹；
                // 此时冻结帧刚录好，该次转场正好直接受保护
                if (page.alpha.value <= 0f && page.x.value == 0f) {
                    page.x.snapTo(parkX)
                }
            }
        }
    }

    /**
     * 空闲预挂载：把目标页先以「原位、alpha=0、压在所有页之下」挂进组合，等页面层
     * 首绘制完成（[TabPageState.awaitDrawn]：组合、布局、Coil 解码入口、Haze 初始化、
     * 冻结帧录制都发生在这一帧）再多画一帧余量，然后停靠到与 [selectTab] 一致的屏外位。
     * 首次切页因此只剩矩阵动画 + 整帧重放。
     *
     * 就绪驱动而非固定帧数：低端机上首绘制可能超过两帧，固定两帧会漏停靠/录到不完整帧；
     * 高端机上首绘制一帧即完成，可提前停靠、少抢一帧主线程。[PrewarmFirstDrawTimeoutMillis]
     * 封顶——页面迟迟不画时照常继续，最坏等于固定帧数。
     *
     * 必须在 x=0 预热而不是屏外：Haze 2 对屏外页面的效果节点有 RenderThread 递归
     * 风险；alpha=0 时内容不可见、zIndex 为负不参与命中。预热与当前切页动画互斥
     * （先等选中页落定），不与首帧/手势抢主线程。停靠页只重放不重录，结束后补录
     * 一次；背景图经 Coil 异步解码，稍后再补录一次，避免首次切回重放无图模糊。
     */
    fun prewarm(tabs: List<AppTab>) {
        val pending = tabs.filter { it != selectedTab && it !in mountedTabs }
        if (pending.isEmpty()) return
        animationScope.launch {
            // 等当前切页动画落定：预热页虽然不可见，但首挂载会抢同一帧
            while (pageStates.getValue(selectedTab).let { it.x.value != 0f || it.scale.value != 1f }) {
                withFrameNanos { }
            }
            pending.forEach { tab ->
                if (tab == selectedTab || tab in mountedTabs) return@forEach
                val page = TabPageState(0f)
                // 先置 0 再挂载：组合里永远不会以 alpha=1 出现
                page.alpha.snapTo(0f)
                page.zIndex = -1f
                pageStates[tab] = page
                mountedTabs.add(tab)
                // 等首绘制就绪（组合/布局/Haze 初始化/冻结帧录制完成）+ 一帧余量；
                // 超时照常停靠，最坏等价于固定两帧
                withTimeoutOrNull(PrewarmFirstDrawTimeoutMillis) {
                    page.awaitDrawn()
                }
                withFrameNanos { }
                if (tab == selectedTab) return@forEach
                if (page.alpha.value <= 0f && page.x.value == 0f) {
                    val dir = if (tab.ordinal > selectedTab.ordinal) 1f else -1f
                    page.x.snapTo(dir * TabParkFraction)
                }
            }
            reRecordParkedTabs()
            delay(PrewarmReRecordDelayMillis)
            reRecordParkedTabs()
        }
    }

    /**
     * 页的转场只读视图（供页内顶栏的转场冻结层在绘制期判定，见 ui.motion 的
     * transitionFreeze）；未挂载的页返回 null（调用方屏内默认值兜底）。
     */
    fun transitionFor(tab: AppTab): TabTransitionState? = pageStates[tab]?.transition

    /** 供同文件的 [TabPager] 遍历挂载页；不对外暴露可变集合（写入一律经 selectTab） */
    internal val mountedPages: List<AppTab> get() = mountedTabs

    /** 页的转场状态实例（挂载后恒定同一实例）；供 [TabPager] 承载转场层 */
    internal fun pageState(tab: AppTab): TabPageState = pageStates.getValue(tab)

    companion object {
        /**
         * 只持久化 [selectedTab]：挂载集合与转场状态是派生态，恢复时以选中页为
         * 初始页重建（与冷启动「mountedTabs 从默认页起步」同一形态，切到历史页
         * 会重新走一遍滑入动画，无状态错位）。
         */
        val Saver: Saver<TabPagerState, Any> = listSaver(
            save = { listOf(it.selectedTab.name) },
            restore = { saved -> TabPagerState(AppTab.valueOf(saved[0])) },
        )
    }
}

/**
 * 记住一份 [TabPagerState]（旋转/进程重建经 Saver 恢复选中页）并注入动画作用域：
 * SideEffect 在每次成功组合后把组合作用域挂上——恢复重建后 state 是新实例、scope
 * 是新作用域，两者在同一次组合内配对，不会错挂。
 */
@Composable
fun rememberTabPagerState(initialTab: AppTab = AppTab.Timetable): TabPagerState {
    val scope = rememberCoroutineScope()
    val state = rememberSaveable(saver = TabPagerState.Saver) { TabPagerState(initialTab) }
    SideEffect { state.attachScope(scope) }
    return state
}

/**
 * 已挂载页面层的渲染器：按 [TabPagerState] 的挂载集合逐页包一层 Box 承载转场变换，
 * key 保证新增页面插队时已有页面的节点与状态原样保留（页面内容仅组合一次、之后
 * 常驻）。非选中页清空语义：屏外/淡出中的页面不该被无障碍、自动化视为可达内容。
 *
 * 页面内容经 [content] 由调用方装配（tab 分派与各屏参数在调用处），转场只读视图
 * 一并给出——Timetable/Todo 页透传给顶栏启用转场冻结层。
 */
@Composable
fun TabPager(
    state: TabPagerState,
    content: @Composable BoxScope.(tab: AppTab, transition: TabTransitionState?) -> Unit,
) {
    // tab 页转场圆角：滑入途中裁前缘两角、卡片化（缩小淡出）裁四角，全部取
    // 机身 R 角（shapes 库连续曲率，与设置页覆盖层转场同款）。圆角定义在
    // layer 本地坐标，随页面缩放等比变小——满屏时正好贴合机身 R 角
    val deviceCornerRadius = rememberDeviceCornerRadius()
    val tabShapes = remember(deviceCornerRadius) { TabShapes(deviceCornerRadius) }
    // 转场期页面世界拦触摸：选中页 x/scale 未落位期间，在 Initial 阶段消费全部事件，
    // 旧页的残留控件与新页未就位的内部手势都不响应。导航栏在 TabPager 之外，不受
    // 影响。判定只在事件期读 State（选中页转场值），不参与组合、不逐帧重组；
    // 落定后 isTransitioning 为 false，命中链路逐字节恢复
    Box(
        Modifier
            .fillMaxSize()
            .pointerInput(state) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        if (state.transitionFor(state.selectedTab)?.isTransitioning == true) {
                            event.changes.forEach { it.consume() }
                        }
                    }
                }
            },
    ) {
        state.mountedPages.forEach { tab ->
            key(tab) {
                val page = state.pageState(tab)
                Box(
                    Modifier
                        .fillMaxSize()
                        .then(
                            if (tab == state.selectedTab) Modifier
                            else Modifier.clearAndSetSemantics { },
                        )
                        .tabLayer(page, tabShapes)
                        // 首绘制就绪：绘制走到这里说明本页整棵子树（含 Haze 节点）已画过一遍
                        .drawWithContent {
                            drawContent()
                            page.markDrawn()
                        },
                ) {
                    content(tab, state.transitionFor(tab))
                }
            }
        }
    }
}

/**
 * tab 页的转场状态（每页一份，见 [TabPagerState.selectTab]）：动画全走 Animatable，在
 * [tabLayer] 的 graphicsLayer 块内读取——每帧只更新变换矩阵，子树布局、绘制指令、
 * 文字排版一概不动，与 PageOverlayTransition 同一性能形态。
 */
internal class TabPageState(initialX: Float) {
    /** 页宽分数：0=原位、±1=相邻一屏外、淡出后停靠 ±[TabParkFraction]。 */
    val x = Animatable(initialX)

    val alpha = Animatable(1f)

    val scale = Animatable(1f)

    /** 绘制层级：每次选中递增（[TabPagerState.selectTab]），最新页盖住正在淡出的旧页。 */
    var zIndex by mutableFloatStateOf(0f)

    /** 转场协程代号：淡出协程收尾（停靠屏外）前校验，被新协程取代即放弃。 */
    var generation = 0

    /**
     * 转场状态只读视图：课表页顶栏的转场冻结层据此在绘制期判定转场是否进行中
     * （转场期间重放就位帧、绕开 haze 的中间态几何重采样，见 ScheduleHeader）。
     */
    val transition = TabTransitionState(x, scale)

    /**
     * 首绘制就绪信号：[TabPager] 的页面转场层第一次走完绘制（整页含 Haze 效果节点
     * 的绘制指令已录进图层）即完成，进程内一次性。预热挂载的页在预热帧里已完成，
     * 之后切到它零等待；selectTab 对首次挂载的页据此把动画推迟到「首绘制 + 1 帧」。
     */
    private val firstDraw = CompletableDeferred<Unit>()

    /** 首绘制是否已完成（供 selectTab 在事件期同步判定是否需要等待） */
    internal val hasDrawn: Boolean get() = firstDraw.isCompleted

    /** 由 [TabPager] 的页面层在每次绘制后调用（幂等，已完成即空转） */
    internal fun markDrawn() {
        if (!firstDraw.isCompleted) firstDraw.complete(Unit)
    }

    /** 等首绘制完成；耐心上限由调用方的 withTimeoutOrNull 给 */
    internal suspend fun awaitDrawn() = firstDraw.await()
}

/** 旧页淡出后的屏外停靠位：多留 0.2 屏余量，任何缩放与像素圆整下都不会露边。 */
private const val TabParkFraction = 1.2f

/** 预热停靠后补录冻结帧的延时：覆盖背景图 Coil 异步解码完成的时间。 */
private const val PrewarmReRecordDelayMillis = 500L

/** 切页首绘制等待上限（≈2 帧@60Hz）：超时直接启动动画，绝不牺牲点击响应。 */
private const val TabFirstDrawTimeoutMillis = 32L

/** 预 warm 首绘制等待上限（≈4 帧@60Hz）：预 warm 不赶点击响应，可以多等一点。 */
private const val PrewarmFirstDrawTimeoutMillis = 64L

/**
 * 等页面转场层完成首绘制，再多等一帧：首绘制保证组合/布局/一次完整 draw（Haze 效果
 * 节点随之初始化）；多一帧给 Haze 出图与首帧冻结录制留余量。超时封顶——页面迟迟
 * 不画（窗口不可见、极端卡顿）时放行动画，最坏等价于改造前。
 */
private suspend fun awaitFirstDrawFrames(page: TabPageState) {
    withTimeoutOrNull(TabFirstDrawTimeoutMillis) {
        page.awaitDrawn()
        withFrameNanos { }
    }
}

/**
 * tab 页转场层：z 序 + 转场矩阵（平移/透明度/缩放）合并进同一个 graphicsLayer，
 * 动画每帧只更新这一个矩阵；隐藏页停靠屏外，渲染线程整层剔除。
 * translationX 取整到整像素：动画期间文字不糊，收尾正好归 0 与原位重合。
 *
 * 圆角裁剪（[TabShapes]，机身 R 角连续曲率），按优先级取用：
 * - 缩放 < 1（卡片化：淡出中、或被中途唤回长回全屏途中）→ 裁四角；
 * - 缩放 = 1 且 x ≠ 0（滑入途中，前缘露在屏内、后缘贴着屏外）→ 裁前缘两角，
 *   x > 0 从右滑入裁左缘、x < 0 从左滑入裁右缘；
 * - 就位（x = 0、缩放 = 1）→ 恢复矩形：前缘两角此时正贴机身 R 角，摘掉裁剪无跳变；
 * 停靠屏外的隐藏页也命中"前缘两角"分支，但 alpha=0 不可见，无碍。
 */
private fun Modifier.tabLayer(state: TabPageState, shapes: TabShapes): Modifier = this
    .zIndex(state.zIndex)
    .graphicsLayer {
        translationX = (state.x.value * size.width).roundToInt().toFloat()
        alpha = state.alpha.value
        val shrink = state.scale.value
        scaleX = shrink
        scaleY = shrink
        when {
            shrink < 1f -> {
                shape = shapes.card
                clip = true
            }
            state.x.value != 0f -> {
                shape = if (state.x.value > 0f) shapes.leftCorners else shapes.rightCorners
                clip = true
            }
            else -> {
                shape = RectangleShape
                clip = false
            }
        }
    }

/**
 * tab 页转场期的圆角裁剪形状：全部取机身 R 角、连续曲率（shapes 库
 * [UnevenRoundedRectangle]，与设置页覆盖层转场同款），只按裁剪位置区分。
 */
private class TabShapes(corner: Dp) {
    /** 左缘两角圆滑：页面停在右侧屏外或从右滑入时，露出的前缘是左缘。 */
    val leftCorners = UnevenRoundedRectangle(topStart = corner, bottomStart = corner)

    /** 右缘两角圆滑：从左滑入时露出的前缘是右缘。 */
    val rightCorners = UnevenRoundedRectangle(topEnd = corner, bottomEnd = corner)

    /** 四角全圆：缩小淡出的卡片，以及被中途唤回后长回全屏的途中。 */
    val card = UnevenRoundedRectangle(
        topStart = corner,
        topEnd = corner,
        bottomStart = corner,
        bottomEnd = corner,
    )
}
