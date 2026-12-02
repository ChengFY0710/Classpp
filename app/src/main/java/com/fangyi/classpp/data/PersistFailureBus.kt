package com.fangyi.classpp.data

import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

/**
 * 落盘失败广播：仓库改为「内存先发 + 后台合并落盘」后，写盘失败不再是某一次调用的
 * 返回值——失败在后台发生，内存随后回滚到磁盘一致的状态。仓库层拿不到 Context，
 * 失败详情经这条进程级总线交给宿主统一提示（MainActivity 收集后 toast）。
 */
object PersistFailureBus {
    private val _details = MutableSharedFlow<String>(
        extraBufferCapacity = 8,
        onBufferOverflow = BufferOverflow.DROP_OLDEST,
    )
    val details: SharedFlow<String> = _details.asSharedFlow()

    fun report(detail: String) {
        _details.tryEmit(detail)
    }
}
