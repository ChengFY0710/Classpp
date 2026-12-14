package com.fangyi.freshui.effect

import androidx.compose.runtime.MonotonicFrameClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Haze 退让状态机的 JVM 单测（手动帧时钟推进 `withFrameNanos`，不依赖设备）：
 * - [HazeRetreatState.forRewrite]：两帧后挂回；
 * - [HazeRetreatState.forCommit]：等待 [HazeRetreatState.onReflow] 后再延两帧，回流不来走
 *   30 帧兜底；
 * - 跨轮竞态：上一轮仍在挂起等待的 [HazeRetreatState.onReflow] 恢复时若代次已变，
 *   不得清理新一轮的退让窗口。
 */
class HazeRetreatStateTest {

    /** 手动帧时钟：advanceFrame() 推一帧，恢复挂起在 `withFrameNanos` 上的协程 */
    private class ManualFrameClock : MonotonicFrameClock {
        private var timeNanos = 0L
        private val waiters = mutableListOf<(Long) -> Unit>()

        override suspend fun <R> withFrameNanos(onFrame: (frameTimeNanos: Long) -> R): R =
            suspendCancellableCoroutine { cont ->
                val waiter: (Long) -> Unit = { time ->
                    cont.resumeWith(Result.success(onFrame(time)))
                }
                waiters += waiter
                cont.invokeOnCancellation { waiters.remove(waiter) }
            }

        fun advanceFrame() {
            timeNanos += FrameMillis * 1_000_000L
            val due = waiters.toList()
            waiters.clear()
            due.forEach { it(timeNanos) }
        }

        private companion object {
            const val FrameMillis = 16L
        }
    }

    private val clock = ManualFrameClock()
    private val scope = CoroutineScope(Dispatchers.Unconfined + clock)
    private val state = HazeRetreatState(scope)

    @Test
    fun rewriteSuspendsForTwoFrames() {
        state.forRewrite { assertTrue(state.suspended) }
        assertTrue(state.suspended)
        clock.advanceFrame()
        assertTrue("第一帧后仍在退让窗口内", state.suspended)
        clock.advanceFrame()
        assertFalse("两帧后挂回", state.suspended)
    }

    @Test
    fun commitStaysSuspendedUntilReflowPlusTwoFrames() {
        state.forCommit { assertTrue(state.suspended) }
        repeat(5) { clock.advanceFrame() }
        assertTrue("回流未到前保持退让", state.suspended)
        scope.launch { state.onReflow() }
        clock.advanceFrame()
        assertTrue("回流后再等两帧", state.suspended)
        clock.advanceFrame()
        assertFalse(state.suspended)
    }

    @Test
    fun commitFallsBackWhenReflowNeverArrives() {
        state.forCommit { }
        // 与 HazeRetreat.kt 的 HazeCommitFallbackFrames 一致：30 帧
        repeat(29) { clock.advanceFrame() }
        assertTrue("兜底帧数未到仍退让", state.suspended)
        clock.advanceFrame()
        assertFalse("兜底帧数到后挂回", state.suspended)
    }

    /** 跨轮竞态：上一轮挂起的 onReflow 不能把新一轮 forRewrite 的退让提前挂回 */
    @Test
    fun staleReflowDoesNotResumeNewerRewrite() {
        state.forCommit { }
        scope.launch { state.onReflow() }
        clock.advanceFrame() // 上一轮 onReflow 等过第一帧，仍挂起等第二帧
        // 新一轮同步改写到来：新的两帧挂回计时从此刻起算
        state.forRewrite { }
        clock.advanceFrame() // 上一轮 onReflow 恢复（代次已过期，不得清理）；新 forRewrite 刚过第一帧
        assertTrue("上一轮 onReflow 不能把新一轮退让提前挂回", state.suspended)
        clock.advanceFrame()
        assertFalse("新一轮自己的两帧走完才挂回", state.suspended)
    }

    /** 跨轮竞态：上一轮挂起的 onReflow 不能把新一轮 forCommit 提前挂回 */
    @Test
    fun staleReflowDoesNotResumeNewerCommit() {
        state.forCommit { }
        scope.launch { state.onReflow() }
        clock.advanceFrame()
        state.forCommit { } // 新一轮落库确认：代次自增，旧 onReflow 仍在途
        clock.advanceFrame() // 旧 onReflow 恢复：代次过期，不得清理新一轮
        assertTrue("新一轮 commit 仍等待自己的回流", state.suspended)
        scope.launch { state.onReflow() } // 新一轮回流到来
        clock.advanceFrame()
        assertTrue(state.suspended)
        clock.advanceFrame()
        assertFalse(state.suspended)
    }

    @Test
    fun rewriteAfterCommitDropsPendingCommitWait() {
        state.forCommit { }
        state.forRewrite { }
        // 上一轮 commit 的等待已被改写清掉：此刻到来的回流是空操作，不干扰 forRewrite 的计时
        scope.launch { state.onReflow() }
        clock.advanceFrame()
        assertTrue(state.suspended)
        clock.advanceFrame()
        assertFalse(state.suspended)
    }
}
