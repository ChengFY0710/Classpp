package com.fangyi.freshui.motion

import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OverscrollPullProgressTest {

    private fun effect() = OffsetOverscrollEffect(
        animationScope = CoroutineScope(Dispatchers.Unconfined),
        animationSpec = OffsetOverscrollEffect.DefaultAnimationSpec,
        maxFraction = OffsetOverscrollEffect.DefaultMaxFraction,
    )

    // 已取消动画作用域的实例：定格落位同步生效，回弹 spring 不启动（测试环境无帧时钟）
    private fun heldEffect() = OffsetOverscrollEffect(
        animationScope = CoroutineScope(Dispatchers.Unconfined + Job().apply { cancel() }),
        animationSpec = OffsetOverscrollEffect.DefaultAnimationSpec,
        maxFraction = OffsetOverscrollEffect.DefaultMaxFraction,
    )

    /** 对某个实例下一次下拉（原始未阻尼拉距 [px]） */
    private fun pull(effect: OffsetOverscrollEffect, px: Float) {
        effect.applyToScroll(Offset(0f, px), NestedScrollSource.UserInput) { Offset.Zero }
    }

    @Test
    fun maxPullYReportsTheActiveInstance() {
        val progress = OverscrollPullProgress()
        val first = effect()
        val second = effect()
        progress.register(first)
        progress.register(second)

        // 未拉动时恒为 0
        assertEquals(0f, progress.maxPullY(), 0.001f)

        // 同一时刻只有一个实例有拉距，取最大值即当前手势的拉距
        pull(first, 120f)
        pull(second, 40f)
        assertEquals(120f, progress.maxPullY(), 0.001f)

        first.reset()
        assertEquals(40f, progress.maxPullY(), 0.001f)

        // 注销后不再参与取最大（切页卸载旧实例后不会残留拉距）
        progress.unregister(second)
        assertEquals(0f, progress.maxPullY(), 0.001f)
    }

    @Test
    fun minPullYReportsTheActiveUpwardOverscroll() {
        // 与 maxPullY 对称：向上过滚动为负，多实例并存时取最小即当前活跃实例的拉出量
        // （列表可滚时活跃的是容器内部实例，调用方自己持有的实例收不到过滚动）
        val progress = OverscrollPullProgress()
        val first = effect()
        val second = effect()
        progress.register(first)
        progress.register(second)

        // 未拉动时恒为 0
        assertEquals(0f, progress.minPullY(), 0.001f)

        // 只有活跃实例为负，另一个空闲实例的 0 不会把它盖掉
        pull(first, -120f)
        assertEquals(-120f, progress.minPullY(), 0.001f)

        pull(second, -40f)
        assertEquals(-120f, progress.minPullY(), 0.001f)

        first.reset()
        assertEquals(-40f, progress.minPullY(), 0.001f)

        // 注销后不再参与取最小（切页卸载旧实例后不会残留拉距）
        progress.unregister(second)
        assertEquals(0f, progress.minPullY(), 0.001f)
    }

    @Test
    fun registerIsIdempotentSoOneUnregisterClearsIt() {
        val progress = OverscrollPullProgress()
        val effect = effect()
        progress.register(effect)
        progress.register(effect)
        pull(effect, 80f)
        assertEquals(80f, progress.maxPullY(), 0.001f)

        progress.unregister(effect)
        assertEquals(0f, progress.maxPullY(), 0.001f)
    }

    @Test
    fun instanceRegisteredDuringHoldSnapsToRestPosition() {
        // 同步中切分组：旧页实例注销、新页实例注册即续接展示位，
        // 指示定位读取的 maxPullY 不因换实例塌回 0（胶囊不会错位）
        val progress = OverscrollPullProgress()
        progress.holdAll(96f)
        val oldPage = heldEffect()
        val newPage = heldEffect()
        progress.register(oldPage)
        progress.register(newPage)
        assertEquals(96f, progress.maxPullY(), 0.001f)

        progress.unregister(oldPage)
        assertEquals(96f, progress.maxPullY(), 0.001f)
    }

    @Test
    fun releaseHoldAllClearsRestForLaterRegistrations() {
        val progress = OverscrollPullProgress()
        progress.holdAll(96f)
        val held = heldEffect()
        progress.register(held)
        assertEquals(1, progress.releaseHoldAll().size)

        // 退出定格后新登记的实例不再续接展示位
        progress.unregister(held)
        val fresh = heldEffect()
        progress.register(fresh)
        assertEquals(0f, progress.maxPullY(), 0.001f)
    }

    @Test
    fun readingTheRegistryIsSnapshotObserved() {
        // 绘制期读者（graphicsLayer 的延迟读取）靠快照读订阅登记表：读空表也必须登记读，
        // 注册/注销本身才能让读者失效、重新读取当册实例。登记表若换回普通集合，读集合
        // 不产生任何读，此断言会失败——切页后第一次下拉「松手后同步」提示不出现即由此而来
        val progress = OverscrollPullProgress()
        var observed = false
        Snapshot.observe(readObserver = { observed = true }) {
            progress.maxPullY()
        }
        assertTrue(observed)
    }
}
