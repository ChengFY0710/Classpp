package com.fangyi.freshui.motion

import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 让位 → 浮现时序的守卫（直接采样 RevealExpandable 的槽位 tween）：
 * - 让位是强减速曲线：前 1/3 时长走完 85% 以上，且全区间单调不减；
 * - 浮现起点（[Motion.RevealSlotLeadMillis]）处高度 ≥ 97%——「避让快结束时才浮现」；
 * - 浮现尾段与让位收尾重叠：Lead + BlurRevealEnter > SlotExpand；
 * - 浮现不在前半程起播（Lead ≥ 总时长一半的边界），落点精确 100%。
 */
class RevealSlotTimingTest {

    private val animation = TargetBasedAnimation(
        animationSpec = tween(
            durationMillis = Motion.RevealSlotExpandMillis,
            easing = Motion.ExpoOut,
        ),
        typeConverter = Float.VectorConverter,
        initialValue = 0f,
        targetValue = 1f,
    )

    private val durationMs = animation.durationNanos / 1_000_000L

    private fun valueAt(ms: Long): Float = animation.getValueFromNanos(ms * 1_000_000L)

    @Test
    fun slotReachesNinetySevenPercentWhenTheRevealStarts() {
        val atLead = valueAt(Motion.RevealSlotLeadMillis.toLong())
        assertTrue(
            "让位到 ${Motion.RevealSlotLeadMillis}ms 高度只有 $atLead（< 0.97）",
            atLead >= 0.97f,
        )
    }

    @Test
    fun slotSettlesExactlyOnFullHeight() {
        assertEquals(0f, valueAt(0), 1e-6f)
        assertEquals(1f, animation.getValueFromNanos(animation.durationNanos), 0f)
        assertEquals(Motion.RevealSlotExpandMillis.toLong(), durationMs)
    }

    @Test
    fun slotGrowthIsFrontLoadedAndMonotonic() {
        val atHundred = valueAt(100)
        assertTrue(
            "前 1/3 时长应走完 85% 以上，实际 ${atHundred}",
            atHundred >= 0.85f,
        )
        var previous = 0f
        for (ms in 0..durationMs) {
            val current = valueAt(ms)
            assertTrue(
                "非单调 ${ms}ms: $previous -> $current",
                current >= previous - 1e-6f,
            )
            previous = current
        }
    }

    @Test
    fun revealTailOverlapsTheSlotSettle() {
        assertTrue(
            "浮现须收在让位之后（尾段重叠）",
            Motion.RevealSlotLeadMillis + Motion.BlurRevealEnterMillis >
                Motion.RevealSlotExpandMillis,
        )
    }

    @Test
    fun revealStartsInTheSecondHalfOfTheSlotGrowth() {
        assertTrue(
            "浮现起点须在让位过半之后，实际 ${Motion.RevealSlotLeadMillis}ms",
            Motion.RevealSlotLeadMillis * 2 >= Motion.RevealSlotExpandMillis,
        )
    }
}
