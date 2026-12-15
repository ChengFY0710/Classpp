package java.lang

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.time.Clock
import kotlin.time.ExperimentalTime
import kotlin.time.TimeSource

/**
 * Web 兼容垫片：freshui 源码（Overscroll / SharePointerInput 显式 `import java.lang.System`）
 * 用 `System.currentTimeMillis()` 计时、`System.identityHashCode(this)` 给单例 ModifierNodeElement 取哈希。
 * wasmJs 没有 `java.lang.System`：
 * - 当前时间取系统墙上时钟毫秒；
 * - 身份哈希返回 0（`equals` 仍是引用相等，全 0 哈希只是桶冲突，语义合法）。
 */
@OptIn(ExperimentalTime::class)
object System {
    private val monotonicOrigin = TimeSource.Monotonic.markNow()

    fun currentTimeMillis(): Long = Clock.System.now().toEpochMilliseconds()

    fun nanoTime(): Long = monotonicOrigin.elapsedNow().inWholeNanoseconds

    fun identityHashCode(obj: Any?): Int = 0
}

/**
 * Web 兼容垫片：`AccentSpec`（显式 `import java.lang.Math`）的 HSL 派生用
 * `Math.toRadians / toDegrees / cbrt`。wasmJs 没有 `java.lang.Math`，转发到 `kotlin.math` 的同义实现。
 */
object Math {
    fun toRadians(degrees: Double): Double = degrees * PI / 180.0

    fun toDegrees(radians: Double): Double = radians * 180.0 / PI

    fun cbrt(value: Double): Double = when {
        value == 0.0 || value.isNaN() || value.isInfinite() -> value
        else -> {
            val root = abs(value).pow(1.0 / 3.0)
            if (value < 0.0) -root else root
        }
    }
}
