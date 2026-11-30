package com.fangyi.classpp.ui.theme

import androidx.compose.foundation.IndicationNodeFactory
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.node.DelegatableNode
import androidx.compose.ui.node.DrawModifierNode

/**
 * 空 Indication：在 [ClassppTheme] 根部替换 `LocalIndication`，去掉裸 `clickable` 的涟漪——
 * 点击反馈统一由 `ui.motion` 的 `pressFeedback` / `pressClickable` / `pressScale` 接管后，
 * 涟漪整体退场。
 *
 * **为什么定义在 theme 而不是 motion**：它是「全 app 涟漪退场」这条设计决策的产物——由
 * 主题根装配、与具体动效实现无关（只是什么都不画）。放在 theme 才能让 [ClassppTheme] 不必
 * 反向依赖 motion（层序为 theme ← effect ← motion ← component）。
 *
 * foundation 1.10.4 起 Indication 的扩展点是 [IndicationNodeFactory]
 * （旧的 IndicationInstance / rememberUpdatedInstance 已弃用至 ERROR 级，不可实现）；
 * 接口契约要求单例值等价，故覆写 equals/hashCode。
 */
object NoOpIndication : IndicationNodeFactory {
    override fun create(interactionSource: InteractionSource): DelegatableNode =
        object : Modifier.Node(), DrawModifierNode {
            override fun ContentDrawScope.draw() {
                drawContent()
            }
        }

    override fun equals(other: Any?): Boolean = other === this

    override fun hashCode(): Int = 0
}
