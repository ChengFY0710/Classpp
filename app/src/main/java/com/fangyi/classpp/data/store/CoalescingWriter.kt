package com.fangyi.classpp.data.store

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** 一次落盘失败：[lastPersisted] 是最后一次成功落盘的状态，[generation] 是失败快照的代际 */
internal class PersistFailure<T : Any>(
    val detail: String,
    val generation: Long,
    val lastPersisted: T,
)

/**
 * 合并落盘器：与仓库的「内存先发」配套——每次变更把最新整库快照交给 [enqueue]，
 * 由一条写协程串行落盘；写盘期间到达的新快照只保留最新一版（连续快速编辑合并为
 * 一次整库写，不会各写一遍）。
 *
 * 失败语义：某版快照写失败后回调 [onPersistFailed]。调用方经 [isCurrent] 判断该代际
 * 之后是否还有更新的变更——没有才回滚到 [PersistFailure.lastPersisted]（内存回到与
 * 磁盘一致，用户看到数据没保存）；有更新的变更则它们会继续落盘，内存保持最新。
 * 判断必须与发布在同一把仓库互斥锁内完成（enqueue 也发生在该锁内），否则会与在途
 * 变更竞争。
 *
 * [flush] 等待所有已入队快照落盘（备份导出、恢复重载等直接读盘的旁路前调用）；
 * [markPersisted] 在装载后重置「已落盘」锚点。
 */
internal class CoalescingWriter<T : Any>(
    initial: T,
    scope: CoroutineScope,
    private val save: suspend (T) -> StoreResult,
    private val onPersistFailed: suspend (PersistFailure<T>) -> Unit,
) {
    private val lock = Any()
    private var lastPersisted: T = initial
    private var pending: T? = null
    private var generation = 0L
    private val idle = MutableStateFlow(true)
    private val wake = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            // 合并通道：写盘期间连续 enqueue 只留一个信号，drain 每次取最新一版
            for (unused in wake) drain()
        }
    }

    /** 入队一版最新整库快照：覆盖尚未开始写的旧快照 */
    fun enqueue(next: T) {
        synchronized(lock) {
            pending = next
            generation += 1
            idle.value = false
        }
        wake.trySend(Unit)
    }

    /** 等待全部已入队快照落盘 */
    suspend fun flush() {
        idle.first { it }
    }

    /** 该代际之后是否没有更新的变更（须在仓库互斥锁内调用，与 enqueue 串行） */
    fun isCurrent(generation: Long): Boolean = synchronized(lock) { this.generation == generation }

    /** 装载 / 备份恢复后重置「已落盘」锚点（调用方须先 [flush] 保证 pending 为空） */
    fun markPersisted(file: T) {
        synchronized(lock) { lastPersisted = file }
    }

    private suspend fun drain() {
        while (true) {
            val snapshot: T
            val snapshotGeneration: Long
            synchronized(lock) {
                val next = pending
                if (next == null) {
                    idle.value = true
                    return
                }
                pending = null
                snapshot = next
                snapshotGeneration = generation
            }
            val result = runCatching { save(snapshot) }
                .getOrElse { StoreResult.Failed(it.message ?: "save failed") }
            when (result) {
                StoreResult.Ok -> synchronized(lock) { lastPersisted = snapshot }
                is StoreResult.Failed -> {
                    // 回调异常不能杀死写协程（否则 flush 会永远等不到 idle）；吞掉继续服务后续快照
                    runCatching {
                        onPersistFailed(
                            PersistFailure(
                                detail = result.detail,
                                generation = snapshotGeneration,
                                lastPersisted = synchronized(lock) { lastPersisted },
                            ),
                        )
                    }
                }
            }
        }
    }
}
