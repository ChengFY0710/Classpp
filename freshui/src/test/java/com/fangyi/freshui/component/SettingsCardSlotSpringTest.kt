package com.fangyi.freshui.component

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.TargetBasedAnimation
import androidx.compose.animation.core.VectorConverter
import com.fangyi.freshui.motion.Motion
import kotlin.math.abs
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 行槽位弹簧收尾跳变的守卫（槽位跑在 0..1 的高度比例上）：
 * - 默认吸附阈值 0.01 在比例单位上等于末帧吸附掉单行高度的 1%~1.5%——多行合计数百 dp
 *   时一帧跳数个 dp，「多行收起为一行」的顿挫正出自这里（同 Motion.settle 的阈值 KDoc）；
 * - 槽位实际使用的阈值 [SlotSpringVisibilityThreshold] 把末帧跳变压到 0.1% 以内，
 *   数百 dp 的堆叠也不足 0.5dp。
 */
class SettingsCardSlotSpringTest {

    /** 动画在「估计终点前一帧」的剩余距离——即终止帧吸附的跳变幅度（比例单位）。 */
    private fun remainingAtFinalFrame(spec: FiniteAnimationSpec<Float>): Float {
        val animation = TargetBasedAnimation(
            animationSpec = spec,
            typeConverter = Float.VectorConverter,
            initialValue = 0f,
            targetValue = 1f,
        )
        val oneFrameNanos = 16_666_667L
        return abs(1f - animation.getValueFromNanos(animation.durationNanos - oneFrameNanos))
    }

    @Test
    fun defaultThresholdSnapIsVisibleOnFractionUnits() {
        val snap = remainingAtFinalFrame(Motion.collapseSpring())
        assertTrue(
            "默认阈值下末帧跳变应为单行高度的 1% 量级（实际 $snap）",
            snap > 0.005f,
        )
    }

    @Test
    fun collapseSettleSnapIsSubPixelWithSlotThreshold() {
        val snap = remainingAtFinalFrame(Motion.collapseSpring(SlotSpringVisibilityThreshold))
        assertTrue(
            "槽位收拢末帧跳变须 < 0.1% 总高（实际 $snap）",
            snap < 0.001f,
        )
    }

    @Test
    fun expandSettleSnapIsSubPixelWithSlotThreshold() {
        val snap = remainingAtFinalFrame(Motion.expandSpring(SlotSpringVisibilityThreshold))
        assertTrue(
            "槽位展开末帧跳变须 < 0.1% 总高（实际 $snap）",
            snap < 0.001f,
        )
    }
}
