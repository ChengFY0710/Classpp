package com.fangyi.classpp.ui.ai

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.fangyi.freshui.motion.blurRevealLayer
import com.fangyi.freshui.motion.rememberBlurRevealState
import com.fangyi.freshui.motion.rememberSystemAnimationsEnabled

/**
 * 本次列表变化是否为「发送追加」：`next` 是 `prev` 严格前缀延长、且只多 1–2 条
 * （user 消息 + 仓库同帧追加的 assistant 占位）。
 *
 * 用户发送之外，消息列的其余变化都**不能**播入场动画——切换对话（id 全新）、
 * 删除对话（变短）、流式逐字（同一条消息内容变、id 不变）、历史恢复（首帧整列出现）。
 * 这些全靠这一条判定挡掉，不依赖调用点自己记状态。
 */
internal fun isPureAppend(prevIds: List<String>, nextIds: List<String>): Boolean {
    val growth = nextIds.size - prevIds.size
    if (growth !in 1..2) return false
    return prevIds.indices.all { prevIds[it] == nextIds[it] }
}

/**
 * 新气泡「模糊浮现」：透明度、上浮、缩放、散焦四合一图层，与全项目元素浮现同一口径
 * （BlurReveal 的图层入口：rememberBlurRevealState + Modifier.blurRevealLayer），
 * 入场 260ms（Motion.BlurRevealEnterMillis）配 Motion.Standard。
 *
 * 图层只挂到浮现停稳、随后撤掉（稳态零代价）；全程只读动画值、只失效绘制，不参与
 * 测量与布局（消息列在发送中会被逐帧钉底）。
 *
 * 用法：只在「本气泡需要入场」时挂上——不需要入场的消息由调用点直接传 `Modifier`；
 * 判定（是否新消息）由调用点在 `key(message.id)` 作用域里用 `remember` 一次性捕获，
 * 之后清请求状态也不会撤图层或重播。系统关闭动画（无障碍「移除动画」/ 动画时长缩放
 * 归零）时直接呈现终态，连图层都不建。
 */
@Composable
internal fun Modifier.chatBubbleEntrance(): Modifier {
    if (!rememberSystemAnimationsEnabled()) return this
    val reveal = rememberBlurRevealState(visible = true, animateEnter = true)
    return if (reveal.isAnimating) Modifier.blurRevealLayer(reveal) else this
}
