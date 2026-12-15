package android.os

import kotlin.time.TimeSource

/**
 * Web 兼容垫片：freshui 源码用 `Build.VERSION.SDK_INT >= 31` 判定 RenderEffect（模糊 / 玻璃）能力。
 * Web 端 canvas 后端（Skia）原生支持模糊，这里统一报 34（Android 14），走同一套能力分支；
 * `Transitions.rememberDeviceCornerRadius` 在 API 31 分支读机身圆角，由 [android.view.WindowInsets] 垫片返回 null 回退 24dp。
 */
object Build {
    object VERSION {
        const val SDK_INT: Int = 34
    }

    object VERSION_CODES {
        const val O: Int = 26
        const val S: Int = 31
    }
}

/**
 * Web 兼容垫片：freshui 只用 `SystemClock.uptimeMillis()` 做菜单重开防抖的时间差。
 * 用单调时钟的已流逝毫秒承接（差值语义一致）。
 */
object SystemClock {
    private val origin = TimeSource.Monotonic.markNow()

    fun uptimeMillis(): Long = origin.elapsedNow().inWholeMilliseconds
}
