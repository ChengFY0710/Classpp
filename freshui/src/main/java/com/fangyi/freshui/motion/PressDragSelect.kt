package com.fangyi.freshui.motion

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates

/**
 * 「按住拖动选中」的目标登记表：把容器与每个可点目标（菜单行 / 周数方格 / 任意格子）的
 * 布局坐标、按压源登记进来，交给 [Modifier.pressDragSelect] 统一驱动。
 *
 * 交互契约（宿主只需要登记，不需要自己写手势）：按下某个目标后不松手、滑到另一个目标上，
 * 高亮（与普通按下同一套 `pressFeedback`）随指尖换行；在目标上松手即执行它；滑出容器 /
 * 滑到目标间隙只清高亮，不执行。目标自己的 `clickable` / `selectable` **必须与本表共用
 * 同一个按压源**（`sourceOf(key)`），否则拖动换行时补发的 `Press` / `Cancel` 落不到它的
 * 按压反馈上。
 *
 * 实例经 [rememberPressDragTargets] 取得（构造器不对宿主开放）：坐标与按压源都按 key 缓存，
 * 跨重组稳定；键盘、无障碍、长按都仍走目标自身那套，不受本表影响。
 */
class PressDragTargets internal constructor() {

    private var container: LayoutCoordinates? = null
    private val coordinates = HashMap<Int, LayoutCoordinates>()
    private val sources = HashMap<Int, MutableInteractionSource>()

    /** 容器（手势节点）自己的坐标：命中判定把目标换算到它的局部空间，见 [targetAt] */
    fun placeContainer(coordinates: LayoutCoordinates) {
        container = coordinates
    }

    /** 目标在容器里的坐标：命中查询在松手前逐次读取，滚动 / 形变都不会读到旧值 */
    fun placeTarget(key: Int, coordinates: LayoutCoordinates) {
        this.coordinates[key] = coordinates
    }

    /**
     * 目标对应的按压源（按 key 缓存）：同时交给目标的 pressFeedback 与 clickable / selectable，
     * 也交给本手势补发 `Press` / `Cancel`——同一个源才有「同一套观感」与「换行不失焦」。
     */
    fun sourceOf(key: Int): MutableInteractionSource =
        sources.getOrPut(key) { MutableInteractionSource() }

    /**
     * 容器局部坐标 → 命中的目标 key；-1 = 不在任何目标上（间隙、容器内边距、容器外）。
     * 用 [LayoutCoordinates.localBoundingBoxOf]（目标 → 容器的最近公共祖先换算），祖先的
     * 进出场缩放 / 液态变形不参与，触点与目标的坐标系始终一致。
     */
    fun targetAt(position: Offset): Int {
        val container = container ?: return -1
        if (!container.isAttached) return -1
        for ((key, target) in coordinates) {
            if (!target.isAttached) continue
            if (container.localBoundingBoxOf(target, clipBounds = false).contains(position)) return key
        }
        return -1
    }
}

/** 取得 [PressDragTargets]（与 [Modifier.pressDragSelect] 配套的唯一入口） */
@Composable
fun rememberPressDragTargets(): PressDragTargets = remember { PressDragTargets() }

/**
 * 拖动途中的按压发射器：同一时刻最多一个目标处于「被本手势按着」的状态。
 *
 * 换行 = 旧目标 `Cancel`（立即回弹，与 clickable 越界同语义）+ 新目标 `Press`；
 * 滑到目标外 = `Cancel` 全部；在目标上松手 = `Release`（等按压动画播完再回弹，与点按同节奏）。
 */
internal class PressDragDriver(private val targets: PressDragTargets) {

    private var key = -1
    private var source: MutableInteractionSource? = null
    private var press: PressInteraction.Press? = null

    /** 让 [key] 目标进入按压态；与当前目标相同则幂等（拖动每帧都会报一次命中） */
    fun press(key: Int, position: Offset) {
        val source = targets.sourceOf(key)
        if (key == this.key && source === this.source) return
        cancel()
        this.key = key
        this.source = source
        val event = PressInteraction.Press(position)
        press = event
        source.tryEmit(event)
    }

    /** 清掉高亮（换行 / 滑出容器 / 多点触控 / 手势被取消）：立即回弹 */
    fun cancel() {
        val source = this.source ?: return
        val press = this.press
        key = -1
        this.source = null
        this.press = null
        if (press != null) source.tryEmit(PressInteraction.Cancel(press))
    }

    /** 在目标上松手：先松（回弹动画照常播）再有执行方调 onSelect */
    fun release() {
        val source = this.source ?: return
        val press = this.press
        key = -1
        this.source = null
        this.press = null
        if (press != null) source.tryEmit(PressInteraction.Release(press))
    }
}

/**
 * 跨目标跟踪的状态机（纯逻辑，见 `PressDragSelectionTest`）：
 * [initialKey] 是按下点所在目标；[move] 报告每次事件的命中目标。
 *
 * `activated` 一旦成立就**保持**：离开过起始目标再滑回来，松手仍由本手势执行，因为那时
 * 起始目标的 clickable 早已越界 Cancel、不会再触发点击（否则「出去又回来」会整个丢失）。
 */
internal class PressDragSelection(private val initialKey: Int) {

    /** 当前命中目标；-1 = 不在任何目标上 */
    var targetKey: Int = initialKey
        private set

    /** 触点是否离开过起始目标（成立后不再回退，见类 KDoc） */
    var activated: Boolean = false
        private set

    fun move(hitKey: Int) {
        targetKey = hitKey
        if (hitKey != initialKey) activated = true
    }

    /** 松手时要执行的目标；`null` = 没离开过起始目标，交给目标自己的 clickable */
    fun releaseTarget(): Int? = if (activated) targetKey else null
}

/**
 * 按住拖动选中：挂在**容器**（菜单内容列 / 周数网格）上，目标经 [PressDragTargets] 登记。
 *
 * 与普通点按的分工：没离开起始目标时，按压与点击完全由目标自己的 clickable / selectable
 * 处理（本手势只观察）；一旦离开，clickable 已因越界自行 Cancel，之后由本手势补发
 * `Press` / `Cancel` 并在松手时调 [onSelect]——所以一次点按绝不会执行两次。
 *
 * 两个 pass 层面的取舍：
 * - down / up **不消费**：down 要让目标的 clickable 起按，up 要让「原地松手」仍走 clickable；
 * - 接管后（已离开起始目标）在 **Initial pass** 消费 move：`scrollable` 与拉伸回弹在 Main
 *   pass 判定「是否已被消费」，看到消费即放手，容器不会边选边被拽出橡皮筋。
 *
 * 滚动中的容器不做跟踪：[canStart] 返回 false（如内容列已能滚）时整套跳过——跨目标跟踪
 * 与滚动是同一个手势，二选一；这类容器里拖动仍是滚动，行为与接入前一致。
 *
 * 第二根手指按下即结束跟踪（不把高亮交给后来的手指），松手判定仍只看主指。
 *
 * @param targets 目标登记表（[rememberPressDragTargets]）
 * @param onSelect 在目标上松手时执行；参数是目标的 key
 * @param enabled false = 整个手势不挂（如菜单退场期间）
 * @param canStart 是否允许开始一轮跟踪（默认允许；可滚动容器应返回 false，见上）
 * @param targetEnabled 目标当下是否可点（置灰目标不亮、不执行；默认全部可点）
 */
@Composable
fun Modifier.pressDragSelect(
    targets: PressDragTargets,
    onSelect: (Int) -> Unit,
    enabled: Boolean = true,
    canStart: () -> Boolean = { true },
    targetEnabled: (Int) -> Boolean = { true },
): Modifier {
    // 手势协程长期存活，回调 / 数据经 State 取最新值，避免重组后读到旧的一轮
    val latestOnSelect = rememberUpdatedState(onSelect)
    val latestCanStart = rememberUpdatedState(canStart)
    val latestTargetEnabled = rememberUpdatedState(targetEnabled)
    val driver = remember(targets) { PressDragDriver(targets) }
    return this.pointerInput(enabled, targets) {
        if (!enabled) return@pointerInput
        fun selectable(key: Int): Boolean = latestTargetEnabled.value(key)
        try {
            awaitEachGesture {
                // down 只观察不消费：目标的 clickable 仍负责普通点按的按压与点击
                val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                if (!latestCanStart.value()) return@awaitEachGesture
                val start = targets.targetAt(down.position)
                if (start < 0 || !selectable(start)) return@awaitEachGesture

                val selection = PressDragSelection(start)
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    // 多点触控：结束跟踪，后续交给系统默认手势（目标的 clickable 已不受影响）
                    if (event.changes.count { it.pressed } > 1) break

                    if (!change.pressed) {
                        // 松手：接管过才执行落点目标；原地松手由 clickable 负责，这里什么都不做
                        val target = selection.releaseTarget()
                        if (target != null && target >= 0 && selectable(target)) {
                            driver.release()
                            latestOnSelect.value(target)
                        }
                        break
                    }

                    selection.move(targets.targetAt(change.position))
                    // 还没离开起始目标：pressFeedback / clickable 自己跟得好好的，不要插手
                    if (!selection.activated) continue

                    val highlight = selection.targetKey.takeIf { it >= 0 && selectable(it) }
                    if (highlight != null) {
                        driver.press(highlight, change.position)
                    } else {
                        driver.cancel()
                    }
                    // 接管后吃掉拖动：容器不滚、也不起拉伸回弹（松手不误触下层）
                    change.consume()
                }
                // 收尾（含 break 出去的每条路径）：高亮必须立刻消失，不等下一轮手势
                driver.cancel()
            }
        } finally {
            // 协程被取消（容器卸载 / enabled 翻成 false）也要清高亮
            driver.cancel()
        }
    }
}
