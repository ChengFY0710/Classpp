package com.fangyi.classpp.ui.ai

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ai.AiConversation
import com.fangyi.freshui.component.ConfirmDialogCard
import com.fangyi.freshui.component.DialogPillButton
import com.fangyi.freshui.component.FadeOverlayDialog
import com.fangyi.freshui.component.OverlaySheet
import com.fangyi.freshui.component.SheetCard
import com.fangyi.freshui.component.SheetImeBehavior
import com.fangyi.freshui.component.SheetTopAction
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.pressFeedback
import com.fangyi.freshui.theme.CardSectionSpacing
import com.fangyi.freshui.theme.freshTextStyles

/**
 * 「所有对话」管理浮层（AI 对话浮层左上「对话」胶囊唤起）——容器为 [OverlaySheet]，
 * 列表与交互同「切换课表」浮层（[com.fangyi.classpp.ui.schedule.ScheduleSwitcherSheet]）
 * 同一套语言：
 * - 每场对话一张白卡（单行名称 + 删除），当前对话主色高亮 + 对勾，点卡片即时切换并
 *   关闭浮层（调用方当场落库，退场期间内容已切到位、高亮已移到新对话）；
 *   列表按最近更新在前排序；
 * - 左上「新建」即时新建空对话并关闭浮层（新对话发首条消息时自动命名）；
 * - 删除先弹 [AiConversationDeleteDialog] 确认（破坏性操作），确认后才回调 [onDelete]，
 *   确认后留在浮层——列表随仓库回流更新，删光时由调用方关闭浮层。
 *
 * 切换/新建/删除的实际执行由调用方（AiChatOverlay）负责，这里纯 UI。
 * 名称回退：未命名对话（title 为空）显示「新对话」；文案随深浅主题由 token/主题装配。
 *
 * 与 [OverlaySheet] 同一约定：页内覆盖层而非窗口类对话框，列表无输入框，键盘不必让位
 * （IgnoreIme）；删除确认框挂载在 OverlaySheet 之后（画到浮层卡片之上、后注册返回键），
 * 取消/返回只关确认框、留在浮层。
 */
@Composable
internal fun AiConversationsSheet(
    visible: Boolean,
    onDismissed: () -> Unit,
    // State 实例透传：流式增量只让本浮层（打开时）重组，不失效 AiChatOverlay 根作用域
    conversationsState: State<List<AiConversation>>,
    activeConversationId: String?,
    onCreate: () -> Unit,
    onDismiss: () -> Unit,
    onSwitch: (String) -> Unit,
    onDelete: (String) -> Unit,
    covered: Boolean = false,
) {
    val conversations = conversationsState.value
    // 待删除的对话 id（非空 = 删除确认框打开）
    var deletingId by remember { mutableStateOf<String?>(null) }

    // 返回键关浮层；删除确认框后注册、比它先收到（见挂载处）
    BackHandler(enabled = true) {
        onDismiss()
    }

    // 最近更新在前：正在聊的对话排最上（删除回落「最近更新」与列表排序同一口径）
    val sorted = remember(conversations) {
        conversations.sortedByDescending { it.updatedAtMillis }
    }
    val defaultName = stringResource(R.string.ai_conversation_default_name)

    OverlaySheet(
        title = stringResource(R.string.ai_conversations_title),
        confirmLabel = stringResource(R.string.ai_conversations_new),
        confirmIcon = FreshIcons.AddCircle,
        // 「新建」：新建对话并关闭浮层（回调由调用方收口）
        onConfirm = onCreate,
        rightAction = SheetTopAction(
            label = stringResource(R.string.ai_sheet_close),
            icon = FreshIcons.DismissCircle,
            containerColor = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            onClick = onDismiss,
        ),
        onDismiss = onDismiss,
        visible = visible,
        covered = covered,
        onDismissed = onDismissed,
        // 采样输入统一走 Behind（hazeSources()），叠加态两条模糊链的 z 序采样互不干扰。
        // 列表没有输入框，键盘不必让位
        imeBehavior = SheetImeBehavior.IgnoreIme,
        // lazy 内容模式：对话卡每张一个 item（只组合视口内的卡），卡间 10dp 由 item 底部
        // 内距承担（末项不垫）——对话很多时不再挂载即组合全部卡片
        lazyContent = {
            itemsIndexed(
                items = sorted,
                key = { _, conversation -> conversation.id },
            ) { index, conversation ->
                ConversationCard(
                    conversation = conversation,
                    displayName = conversation.title.ifBlank { defaultName },
                    isActive = conversation.id == activeConversationId,
                    modifier = Modifier.padding(
                        bottom = if (index == sorted.lastIndex) 0.dp else CardSectionSpacing,
                    ),
                    onClick = { if (conversation.id != activeConversationId) onSwitch(conversation.id) },
                    onDelete = { deletingId = conversation.id },
                )
            }
        },
    )

    // 删除确认框：挂在 OverlaySheet 调用之后（画到浮层卡片之上），后注册 BackHandler——
    // 返回键先到它：取消/返回只关确认框、留在浮层，关掉后才轮到浮层的关闭。
    // 挂载与可见性分离（同浮层两段式关闭）：确认/取消先清 deletingId 播淡出，播完才卸载
    var deleteDialogMounted by remember { mutableStateOf(false) }
    val deleteDialogVisible = deletingId != null
    if (deleteDialogVisible) deleteDialogMounted = true
    if (deleteDialogMounted) {
        AiConversationDeleteDialog(
            conversationName = sorted.firstOrNull { it.id == deletingId }
                ?.let { it.title.ifBlank { defaultName } }
                .orEmpty(),
            visible = deleteDialogVisible,
            onDismissed = { deleteDialogMounted = false },
            onCancel = { deletingId = null },
            onConfirm = {
                val id = deletingId
                deletingId = null
                id?.let(onDelete)
            },
        )
    }
}

/** 一张对话卡：单行名称 + 删除；当前对话名称主色高亮、删除键左侧带对勾（点击切换） */
@Composable
private fun ConversationCard(
    conversation: AiConversation,
    displayName: String,
    isActive: Boolean,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    SheetCard(modifier = modifier.fillMaxWidth(), onClick = onClick) {
        Text(
            text = displayName,
            style = MaterialTheme.freshTextStyles.fieldLabel.copy(
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
            ),
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (isActive) {
            Icon(
                imageVector = FreshIcons.Checkmark,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(end = 12.dp),
            )
        }
        // M3 按钮的涟漪在组件内部硬编码、调用侧置不了 null：本阶段只叠加按压反馈——
        // 删除钮用独立按压源（宿主 SheetCard 的反馈是它自己的源，共享源规则下子钮不会跟着双亮），
        // pressFeedback 追加在 size 之后、最靠近按钮本体
        val press = remember { MutableInteractionSource() }
        IconButton(
            onClick = onDelete,
            interactionSource = press,
            modifier = Modifier
                .size(40.dp)
                .pressFeedback(press, CircleShape),
        ) {
            Icon(
                imageVector = FreshIcons.Delete,
                contentDescription = stringResource(R.string.edit_delete),
                tint = MaterialTheme.colorScheme.error,
            )
        }
    }
}

/**
 * 删除对话确认框：页内居中白卡（[ConfirmDialogCard]），点名对话并告知删除不可撤销。
 * 确认胶囊 error 红底白字标 destructive；返回键与遮罩点击都只取消。
 * 两段式关闭见 [FadeOverlayDialog]：确认/取消即清 deletingId（名称随之为空），
 * [shownName] 留住最后一份文案，淡出期间不闪空。
 */
@Composable
private fun AiConversationDeleteDialog(
    conversationName: String,
    visible: Boolean,
    onDismissed: () -> Unit,
    onCancel: () -> Unit,
    onConfirm: () -> Unit,
) {
    var shownName by remember { mutableStateOf(conversationName) }
    if (conversationName.isNotEmpty()) shownName = conversationName

    FadeOverlayDialog(
        visible = visible,
        onDismiss = onCancel,
        onDismissed = onDismissed,
    ) {
        ConfirmDialogCard(
            title = stringResource(R.string.ai_conversations_delete_title),
            message = stringResource(R.string.ai_conversations_delete_message, shownName),
        ) {
            DialogPillButton(
                label = stringResource(R.string.settings_cancel),
                containerColor = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
                enabled = visible,
                onClick = onCancel,
            )
            DialogPillButton(
                label = stringResource(R.string.edit_delete),
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
                modifier = Modifier.weight(1f),
                enabled = visible,
                onClick = onConfirm,
            )
        }
    }
}
