package kotlinx.coroutines.android

import androidx.compose.runtime.withFrameNanos

/**
 * Web 兼容垫片：freshui 的 `motion/Overscroll.kt` 用 Android 协程调度器的 `awaitFrame()`
 * 等下一帧。wasmJs 侧没有 `kotlinx-coroutines-android`，改用 Compose 的帧时钟
 * [withFrameNanos] 等价实现（返回帧时间纳秒）。
 */
suspend fun awaitFrame(): Long = withFrameNanos { it }
