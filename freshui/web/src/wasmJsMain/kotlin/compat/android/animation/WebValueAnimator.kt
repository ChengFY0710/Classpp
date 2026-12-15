package android.animation

/**
 * Web 兼容垫片：freshui 的 `rememberSystemAnimationsEnabled` 用 `ValueAnimator.areAnimatorsEnabled()`
 * 判断系统是否允许动画。浏览器没有该级开关，恒返回 true（网页动效照常播放）。
 */
object ValueAnimator {
    fun areAnimatorsEnabled(): Boolean = true
}
