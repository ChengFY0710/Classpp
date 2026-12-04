package com.fangyi.classpp.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.fangyi.classpp.AppToasts
import com.fangyi.classpp.R
import com.fangyi.classpp.data.ai.AiChatRepository
import com.fangyi.classpp.data.ai.AiConnection
import com.fangyi.classpp.data.ai.AiDebugTrace
import com.fangyi.classpp.data.ai.AiLocalNetworkAccess
import com.fangyi.classpp.data.ai.AiProfile
import com.fangyi.classpp.data.ai.AiProfileKeySource
import com.fangyi.classpp.data.ai.AiToolTrace
import com.fangyi.classpp.data.ai.AiTurnTrace
import com.fangyi.freshui.component.CardSection
import com.fangyi.freshui.component.SettingsCard
import com.fangyi.freshui.component.SettingsCardItem
import com.fangyi.freshui.component.SettingsInfoHeaderCard
import com.fangyi.freshui.component.SheetBottomSlack
import com.fangyi.freshui.component.SheetInfoBanner
import com.fangyi.freshui.icon.FreshIcons
import com.fangyi.freshui.motion.LocalPageOverlayActive
import com.fangyi.freshui.motion.LocalPageOverlayPrewarm
import com.fangyi.freshui.motion.rememberOffsetOverscrollEffect
import com.fangyi.freshui.theme.FreshTextTokens
import com.fangyi.freshui.theme.DialogShape
import com.fangyi.freshui.theme.LocalNavigationBarHeight
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme
import com.fangyi.freshui.theme.themeAccent
import com.kyant.backdrop.backdrops.layerBackdrop
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * AI 设置子页（设置 → AI 设置）：由 [SettingsScreen] 以整页覆盖转场组合在根页之上
 * （与个性化/通知子页同源，ui.motion 的 PageOverlayTransition），返回按钮/返回键经
 * [onBack] 回到设置根页。
 *
 * 骨架与其余设置子页同构（Scaffold + 滚动内容列 + 顶栏叠加），正文用设置页的
 * 卡片语言：
 * - 顶部无题分组：信息头卡（ic_ai）；
 * - 「配置方案」分组：一行入口显示当前方案名与「服务商 · 模型」摘要，点开
 *   [AiProfileSheet]（独立 OverlaySheet）管理方案库——保存多套、切换、重命名、删除
 *   都在浮层内完成，浮层右上「确认」才保存并切换生效配置；
 * - 「隐私与安全」分组：固定展示隐私说明（纯文字行卡）；Keystore 不可用时页面顶部
 *   出现警告条（[SheetInfoBanner]），保存失败原因同步为「安全存储不可用」；
 * - 「对话记录」分组：清空对话历史为两击确认的行（不弹窗），3s 无后续点击自动解除。
 *
 * 页面本身不持有连接表单：活动配置、方案库与生效状态都由 [AiChatRepository] 的
 * StateFlow 驱动，浮层里保存后入口行即时刷新。子页与其他子页一样隐藏时仍常驻组合：
 * 数据装载与两击确认的复位只在覆盖层活跃期有意义，隐藏态不重读凭据。
 */
@Composable
fun AISettingsScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    aiChatRepository: AiChatRepository? = null,
    // 设置页任一覆盖层是否正在转场：顶栏据此冻结重放就位帧
    settingsTransforming: () -> Boolean = { false },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedMessage = stringResource(R.string.ai_settings_saved)
    val saveFailedMessage = stringResource(R.string.ai_save_failed)
    val keyRequiredMessage = stringResource(R.string.ai_settings_key_required)
    val secureUnavailableMessage = stringResource(R.string.ai_settings_secure_unavailable)
    val profileSavedMessage = stringResource(R.string.ai_profile_saved)
    val profileDeletedMessage = stringResource(R.string.ai_profile_deleted)
    val localNetworkDeniedMessage = stringResource(R.string.ai_local_network_denied)

    // Keystore 可用性是响应式状态：读取/保存 Key 后仓库会同步，横幅随之出现/消失
    val secureAvailable by aiChatRepository?.secureAvailable?.collectAsState()
        ?: remember { mutableStateOf(true) }
    // 方案库 / 活动指针 / 活动连接：设置页入口行的数据源（浮层保存后自动刷新）
    val profiles by aiChatRepository?.profiles?.collectAsState()
        ?: remember { mutableStateOf(emptyList<AiProfile>()) }
    val activeProfileId by aiChatRepository?.activeProfileId?.collectAsState()
        ?: remember { mutableStateOf<String?>(null) }
    val activeConnection by aiChatRepository?.activeConnection?.collectAsState()
        ?: remember { mutableStateOf(AiConnection()) }
    // 原生只读工具总开关：关闭后完全走现有 JSON 回退
    val toolsEnabled by aiChatRepository?.toolsEnabled?.collectAsState()
        ?: remember { mutableStateOf(true) }
    // 长按已选中的底部导航胶囊呼出 AI 对话：默认开启
    val navAiLongPressEnabled by aiChatRepository?.navAiLongPressEnabled?.collectAsState()
        ?: remember { mutableStateOf(true) }
    // 方案库解析失败过：提示重新保存，不静默清空
    val profilesCorrupt by aiChatRepository?.profilesCorrupt?.collectAsState()
        ?: remember { mutableStateOf(false) }

    // 仓库非空即 bootstrap 已完成（含 refreshConfigured），首帧可直接展示；
    // null（后台预热未完成）才走加载态
    var loaded by remember { mutableStateOf(aiChatRepository != null) }
    // 「清空对话历史」两击确认：第一次点击置位，3s 无后续点击自动解除，覆盖层收起复位
    var clearArmed by remember { mutableStateOf(false) }
    // 「AI 配置方案」子浮层：挂载与可见性分离（同其他叠层）
    var profileSheetVisible by remember { mutableStateOf(false) }
    var profileSheetMounted by remember { mutableStateOf(false) }
    // 工具调用日志（仅 debug 构建）：页内覆盖层，不需要挂载/可见性分离（无进场动画）
    var debugTraceVisible by remember { mutableStateOf(false) }
    // 本地网络权限（Android 17）：申请期间暂存待继续的保存 / 拉取动作
    var pendingLocalNetworkAction by remember { mutableStateOf<(() -> Unit)?>(null) }
    var runPendingActionOnDenied by remember { mutableStateOf(false) }
    val localNetworkLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val action = pendingLocalNetworkAction
        val runOnDenied = runPendingActionOnDenied
        pendingLocalNetworkAction = null
        runPendingActionOnDenied = false
        // 保存配置不依赖网络，被拒也照常落库，只提示权限缺失；拉取模型被拒则直接取消
        if (granted || runOnDenied) action?.invoke()
        if (!granted) AppToasts.show(context, localNetworkDeniedMessage)
    }
    val overlayActive = LocalPageOverlayActive.current

    /**
     * 本地 Ollama 等局域网端点需要 Android 17 的本地网络权限：未授权时先弹系统授权，
     * 结果回来后继续 [action]。[runOnDenied] 为 true 的动作（保存配置）在拒绝后也执行。
     */
    fun withLocalNetworkAccess(
        connection: AiConnection,
        runOnDenied: Boolean = false,
        action: () -> Unit,
    ) {
        if (!AiLocalNetworkAccess.isPermissionRequired(context, connection)) {
            action()
            return
        }
        pendingLocalNetworkAction = action
        runPendingActionOnDenied = runOnDenied
        localNetworkLauncher.launch(AiLocalNetworkAccess.permission)
    }

    // 子页首次打开（或从隐藏态重新展开）时才读方案库/活动连接/解密 Key：
    // 设置子页懒挂载后隐藏态不再执行该副作用，避免冷启动无谓的 Keystore 往返
    LaunchedEffect(aiChatRepository, overlayActive) {
        if (!overlayActive) return@LaunchedEffect
        val repository = aiChatRepository ?: return@LaunchedEffect
        repository.refreshConfigured()
        loaded = true
    }

    // 覆盖层收起时复位两击确认：页面常驻组合，避免下次进入仍处于「再次点击确认」态
    LaunchedEffect(overlayActive) {
        if (!overlayActive) clearArmed = false
    }
    LaunchedEffect(clearArmed) {
        if (clearArmed) {
            delay(3000)
            clearArmed = false
        }
    }

    Scaffold(
        modifier = modifier,
        // 统一不避让横向 inset：内容全宽出血（左右顶到屏幕边缘）；纵向由内容与顶栏自理（同设置根页）
        contentWindowInsets = WindowInsets(0),
    ) { contentPadding ->
        // contentWindowInsets = WindowInsets(0)：padding 恒为 0，显式消费以满足 Scaffold 内距约定
        // 顶栏叠在内容之上：内容整屏铺开（hazeSource），首屏经 topBarHeight 内缩到顶栏之下，
        // 上滑时从顶栏背后滚过，顶栏用 Haze 对其做自上而下的渐变背景模糊
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding),
        ) {
            val hazeState = rememberHazeState()
            // 顶栏返回按钮的液态玻璃：采样层挂下方正文列（与 hazeSource 同一节点，
            // Haze 管顶栏磨砂、Backdrop 只喂返回按钮）；null = 玻璃关闭，标记不挂载
            val glassBackdrop = rememberSettingsGlassBackdrop()
            var topBarHeight by remember { mutableStateOf(0.dp) }
            val density = LocalDensity.current
            // 滚动状态上提：冻结键要读滚动位置
            val scrollState = rememberScrollState()
            // 滚动位置不跨次留存：本页退场播完后滚回顶部，下次进入从顶部开始
            ResetScrollWhenHidden(LocalPageOverlayActive.current, scrollState)
            // 标题渐显要把过滚动算进内容位移（可滚页面读边缘橡皮筋，不足一屏读整页橡皮筋）
            val overscrollEffect = rememberOffsetOverscrollEffect()
            // 预热帧也要挂 Haze；隐藏态不录制，保留上一次活跃期的就位帧
            val hazeActive = LocalPageOverlayActive.current || LocalPageOverlayPrewarm.current
            val darkTheme = MaterialTheme.isDarkTheme
            val themeAccent = MaterialTheme.themeAccent
            val freezeEpoch = LocalSettingsFreezeEpoch.current
            // 冻结键：主题/顶栏高度/滚动位置/方案与配置状态任一变化都回退实时绘制
            val freezeKey: () -> Any = remember(
                darkTheme,
                themeAccent,
                scrollState,
                profiles,
                activeProfileId,
                activeConnection,
                secureAvailable,
                freezeEpoch,
            ) {
                {
                    SettingsTopBarFreezeKey(
                        page = SettingsPage.AiSettings,
                        darkTheme = darkTheme,
                        topBarHeight = topBarHeight,
                        scroll = scrollState.value,
                        epoch = freezeEpoch,
                        inputs = listOf(
                            themeAccent,
                            profiles,
                            activeProfileId,
                            activeConnection,
                            secureAvailable,
                        ),
                    )
                }
            }
            // 手势条（小白条）区域：内容可铺到屏幕底，末尾留出这段避免被遮挡
            val navBarPadding = LocalNavigationBarHeight.current

            when {
                // 采样源始终存在：加载态也挂 hazeSource，避免顶栏背后无源可采
                aiChatRepository == null || !loaded -> Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .then(
                            if (glassBackdrop != null) {
                                Modifier.layerBackdrop(glassBackdrop)
                            } else {
                                Modifier
                            },
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    CircularProgressIndicator()
                }

                else -> {
                    // 展示用：当前方案名（活动方案名 / 自定义）与模型名摘要
                    val customLabel = stringResource(R.string.ai_profile_custom)
                    val activeProfileName = activeProfileId
                        ?.let { id -> profiles.firstOrNull { it.id == id }?.name }
                        ?: customLabel
                    val profileDescription = if (activeConnection.isConfigured) {
                        activeConnection.model
                    } else {
                        stringResource(R.string.ai_profile_entry_desc)
                    }

                    // 设置子页共用滚动正文：整页拖拽/过滚动、Haze 采样源与玻璃采样标记统一
                    SettingsScrollContent(
                        scrollState = scrollState,
                        overscrollEffect = overscrollEffect,
                        hazeState = hazeState,
                        glassBackdrop = glassBackdrop,
                        topPadding = topBarHeight + TopBarContentGap,
                        bottomPadding = navBarPadding + SheetBottomSlack,
                        // 转场期禁滚：冻结键含滚动位置，滚动会让键失配回退实时 Haze
                        scrollBlocked = settingsTransforming,
                    ) {
                        // Keystore 不可用：置顶提示（Key 无法保存，连接与方案仍可落盘）
                        if (!secureAvailable) {
                            SheetInfoBanner(text = stringResource(R.string.ai_settings_secure_unavailable))
                        }
                        if (profilesCorrupt) {
                            SheetInfoBanner(text = stringResource(R.string.ai_settings_profiles_corrupt))
                        }

                        CardSection {
                            SettingsInfoHeaderCard(
                                icon = FreshIcons.Ai,
                                title = stringResource(R.string.ai_settings_header_title),
                                description = stringResource(R.string.ai_settings_header_description),
                            )
                        }

                        // 配置方案：整个方案库（保存/切换/重命名/删除）在子浮层内管理，
                        // 这里只保留一行入口；浮层「确认」后才切换生效配置
                        CardSection(title = stringResource(R.string.ai_settings_section_profile)) {
                            SettingsCard(
                                items = listOf(
                                    SettingsCardItem.Nav(
                                        label = stringResource(R.string.ai_profile_title),
                                        description = profileDescription,
                                        value = activeProfileName,
                                        onClick = {
                                            profileSheetMounted = true
                                            profileSheetVisible = true
                                        },
                                    ),
                                ),
                            )
                        }

                        // 工具调用：原生只读 tools 总开关（关闭后完全走 JSON 回退）
                        CardSection(title = stringResource(R.string.ai_settings_section_tools)) {
                            SettingsCard(
                                items = listOf(
                                    SettingsCardItem.Toggle(
                                        label = stringResource(R.string.ai_settings_tools_toggle),
                                        description = stringResource(R.string.ai_settings_tools_desc),
                                        checked = toolsEnabled,
                                        onCheckedChange = { enabled ->
                                            scope.launch { aiChatRepository.setToolsEnabled(enabled) }
                                        },
                                    ),
                                ),
                            )
                        }

                        // 交互：长按已选中的底部导航胶囊呼出 AI 对话（默认开启）
                        CardSection(title = stringResource(R.string.ai_settings_section_interaction)) {
                            SettingsCard(
                                items = listOf(
                                    SettingsCardItem.Toggle(
                                        label = stringResource(
                                            R.string.ai_settings_nav_ai_long_press_toggle,
                                        ),
                                        description = stringResource(
                                            R.string.ai_settings_nav_ai_long_press_desc,
                                        ),
                                        checked = navAiLongPressEnabled,
                                        onCheckedChange = { enabled ->
                                            scope.launch {
                                                aiChatRepository.setNavAiLongPressEnabled(enabled)
                                            }
                                        },
                                    ),
                                ),
                            )
                        }

                        // 调试（仅 debug 构建）：观察 token / 首字延迟 / 工具误用（设计稿 §13 P3）
                        if (AiDebugTrace.enabled) {
                            val traceCount = AiDebugTrace.recent().size
                            CardSection(title = stringResource(R.string.ai_settings_section_debug)) {
                                SettingsCard(
                                    items = listOf(
                                        SettingsCardItem.Nav(
                                            label = stringResource(R.string.ai_debug_trace_title),
                                            description = stringResource(R.string.ai_debug_trace_desc),
                                            value = if (traceCount == 0) {
                                                null
                                            } else {
                                                stringResource(R.string.ai_debug_trace_value, traceCount)
                                            },
                                            onClick = { debugTraceVisible = true },
                                        ),
                                    ),
                                )
                            }
                        }

                        // 隐私与安全：固定展示数据流向与 Key 的存储方式
                        CardSection(title = stringResource(R.string.ai_settings_section_privacy)) {
                            SettingsCard(
                                items = listOf(
                                    SettingsCardItem.Custom(
                                        label = stringResource(R.string.ai_settings_privacy_title),
                                        description = stringResource(R.string.ai_settings_privacy),
                                    ),
                                ),
                            )
                        }

                        // 对话记录：两击确认的行内动作（不弹窗）
                        CardSection(title = stringResource(R.string.ai_settings_section_history)) {
                            SettingsCard(
                                items = listOf(
                                    SettingsCardItem.Nav(
                                        label = stringResource(
                                            if (clearArmed) {
                                                R.string.ai_settings_clear_history_confirm
                                            } else {
                                                R.string.ai_settings_clear_history
                                            },
                                        ),
                                        description = stringResource(
                                            R.string.ai_settings_clear_history_desc,
                                        ),
                                        onClick = {
                                            if (clearArmed) {
                                                clearArmed = false
                                                // 本分支 aiChatRepository 已由外层 when 排除 null
                                                scope.launch {
                                                    aiChatRepository.clearHistory()
                                                    AppToasts.show(
                                                        context,
                                                        context.getString(
                                                            R.string.ai_settings_clear_history_done,
                                                        ),
                                                    )
                                                }
                                            } else {
                                                clearArmed = true
                                            }
                                        },
                                    ),
                                ),
                            )
                        }
                    }
                }
            }

            SettingsTopBar(
                title = stringResource(R.string.ai_settings_title),
                onBack = onBack,
                // 只在活跃期挂 Haze 效果，避免对屏外页面做源捕获/模糊
                hazeState = if (hazeActive) hazeState else null,
                buttonBackdrop = glassBackdrop,
                freezeKey = freezeKey,
                recordWhen = { hazeActive },
                isTransforming = settingsTransforming,
                titleAlpha = rememberSettingsTitleAlpha(scrollState, overscrollEffect),
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .onGloballyPositioned { coords ->
                        // 顶栏实测高度 = 内容首屏内缩量（px → dp）
                        topBarHeight = with(density) { coords.size.height.toFloat().toDp() }
                    },
            )

            // 配置方案子浮层：叠在设置页之上（后注册因此先收返回键）。
            // 确认 → 保存并激活（成功才关，Key 缺失 toast 并保留草稿）；
            // 保存为新方案 → 独立入库、不激活，成功后经 profiles 流回到浮层顶部列表
            val repository = aiChatRepository
            if (repository != null && loaded && profileSheetMounted) {
                AiProfileSheet(
                    profiles = profiles,
                    activeProfileId = activeProfileId,
                    visible = profileSheetVisible,
                    onDismiss = { profileSheetVisible = false },
                    onDismissed = { profileSheetMounted = false },
                    onApply = { profileId, connection, apiKey ->
                        // 本地端点先拿本地网络权限；保存配置本身不依赖网络，拒绝也继续落库
                        withLocalNetworkAccess(connection, runOnDenied = true) {
                            scope.launch {
                                val outcome = if (profileId != null) {
                                    repository.updateProfile(profileId, connection, apiKey)
                                } else {
                                    repository.saveCustom(connection, apiKey)
                                }
                                when {
                                    !outcome.configSaved -> AppToasts.show(context, saveFailedMessage)
                                    // Key 失败优先按真实原因提示（Keystore 不可用 ≠ 没填）
                                    !outcome.keySaved && !repository.secureAvailable.value ->
                                        AppToasts.show(context, secureUnavailableMessage)
                                    !outcome.keySaved -> AppToasts.show(context, keyRequiredMessage)
                                    else -> {
                                        AppToasts.show(context, savedMessage)
                                        profileSheetVisible = false
                                    }
                                }
                            }
                        }
                    },
                    onSaveAs = { name, connection, apiKey, sourceProfileId ->
                        scope.launch {
                            // Key 随方案一同保存：草稿来自哪个条目就从那里沿用已存 Key，
                            // 来源是「自定义」槽位时迁移后槽位置空（见 createProfile）
                            val keySource = if (sourceProfileId != null) {
                                AiProfileKeySource.SavedProfile(sourceProfileId)
                            } else {
                                AiProfileKeySource.CustomSlot
                            }
                            if (repository.createProfile(name, connection, apiKey, keySource) != null) {
                                AppToasts.show(context, profileSavedMessage)
                            } else {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    },
                    onRename = { id, name ->
                        scope.launch {
                            if (!repository.renameProfile(id, name)) {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    },
                    onDelete = { id ->
                        scope.launch {
                            if (repository.deleteProfile(id)) {
                                AppToasts.show(context, profileDeletedMessage)
                            } else {
                                AppToasts.show(context, saveFailedMessage)
                            }
                        }
                    },
                    loadCustomConfig = { repository.loadCustomConfig() },
                    loadProfileKeyPresent = { id -> repository.loadProfileKeyPresent(id) },
                    loadSavedKey = { id -> repository.loadSavedKey(id) },
                    fetchModels = { connection, apiKey ->
                        repository.fetchModels(connection, apiKey)
                    },
                    ensureLocalNetworkAccess = { connection, onAllowed ->
                        // 拉取模型必须有权限：拒绝时不回调，原地提示并保持浮层
                        withLocalNetworkAccess(connection) { onAllowed() }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
            }

            // 工具调用日志（仅 debug 构建）：叠在设置页之上的页内覆盖层
            if (debugTraceVisible) {
                AiDebugTracePanel(
                    onDismiss = { debugTraceVisible = false },
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}

/** 覆盖层展示的轮次上限：够看最近几次提问，又不至于滚成一片 */
private const val DEBUG_TRACE_MAX_ROWS = 8

/**
 * 工具调用日志覆盖层（仅 debug 构建可达）：每轮两行摘要 + 每次调用一行。
 *
 * 只读 [AiDebugTrace] 的内存快照（进入时取一次）；文案由数据侧给出结构、这里拼 ASCII，
 * 刻意不做本地化——它是开发期排查工具，不是用户功能。点遮罩/「关闭」收起，
 * 「清空」清掉缓冲并收起。
 */
@Composable
private fun AiDebugTracePanel(
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    /** 默认读内存快照；Preview 直接喂假数据（Preview 没有运行时记录） */
    traces: List<AiTurnTrace> = remember { AiDebugTrace.recent().take(DEBUG_TRACE_MAX_ROWS) },
) {
    val lines = remember(traces) { traceLines(traces) }
    Box(
        modifier = modifier
            .background(MaterialTheme.colorScheme.scrim.copy(alpha = DEBUG_TRACE_SCRIM_ALPHA))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = DialogShape,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = PageHorizontalSpacing)
                // 吃掉卡片内的点击，避免穿透到遮罩把面板关掉
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                ),
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(R.string.ai_debug_trace_dialog),
                    style = FreshTextTokens.dialogTitle,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.ai_debug_trace_hint),
                    style = FreshTextTokens.secondaryTextSmall,
                    color = MaterialTheme.freshColors.secondaryText,
                )
                Spacer(Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .heightIn(max = DEBUG_TRACE_MAX_HEIGHT)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (lines.isEmpty()) {
                        Text(
                            text = stringResource(R.string.ai_debug_trace_empty),
                            style = FreshTextTokens.metaTextSmall,
                            color = MaterialTheme.freshColors.secondaryText,
                        )
                    } else {
                        lines.forEach { line ->
                            Text(
                                text = line,
                                style = FreshTextTokens.metaTextSmall,
                                color = MaterialTheme.freshColors.secondaryText,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                ) {
                    Text(
                        text = stringResource(R.string.ai_debug_trace_clear),
                        style = FreshTextTokens.textButton,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable {
                                AiDebugTrace.reset()
                                onDismiss()
                            }
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                    Text(
                        text = stringResource(R.string.ai_debug_trace_close),
                        style = FreshTextTokens.textButton,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clickable(onClick = onDismiss)
                            .padding(horizontal = 12.dp, vertical = 6.dp),
                    )
                }
            }
        }
    }
}

/** 一轮 = 两行（规模 / 延迟）+ 每次调用一行；纯 ASCII，便于对照 logcat */
private fun traceLines(traces: List<AiTurnTrace>): List<String> {
    if (traces.isEmpty()) return emptyList()
    val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
    return buildList {
        traces.forEachIndexed { index, trace ->
            add(
                "#${index + 1} ${timeFormat.format(Date(trace.atMillis))} " +
                    "tools=${if (trace.toolsAttached) "on" else "off"} turns=${trace.turnCount}",
            )
            add(
                "    chars=${trace.promptChars} tokens~${trace.promptTokens} " +
                    "first=${trace.firstDeltaMillis?.let { "${it}ms" } ?: "-"} " +
                    "req=${trace.requestCount} calls=${trace.toolCallCount} " +
                    "errors=${trace.toolErrorCount}${if (trace.capped) " capped" else ""} " +
                    "err=${trace.error ?: "-"}",
            )
            trace.calls.forEach { call ->
                add(
                    "    · ${call.name} " +
                        (if (call.ok) "ok" else "ERR:${call.errorCode ?: "unknown"}") +
                        " ${call.resultChars}ch ${call.elapsedMillis}ms",
                )
            }
        }
    }
}

/** 遮罩浓度：比图片预览轻，仍能压住底下的设置内容 */
private const val DEBUG_TRACE_SCRIM_ALPHA = 0.32f

/** 日志列表的最大高度：超出后内部滚动（单次几何，不进间距阶梯——调试覆盖层专用） */
private val DEBUG_TRACE_MAX_HEIGHT = 380.dp

@Preview(name = "工具调用日志", showBackground = true)
@Composable
private fun AiDebugTracePanelPreview() {
    MaterialTheme {
        AiDebugTracePanel(
            onDismiss = {},
            traces = listOf(
                AiTurnTrace(
                    atMillis = 0,
                    promptChars = 4_120,
                    promptTokens = 2_640,
                    turnCount = 8,
                    toolsAttached = true,
                    firstDeltaMillis = 820,
                    requestCount = 2,
                    calls = listOf(
                        AiToolTrace("search_todos", true, null, 412, 12),
                        AiToolTrace("get_todo", false, "not_found", 96, 3),
                    ),
                    capped = false,
                    error = null,
                ),
                AiTurnTrace(
                    atMillis = 0,
                    promptChars = 5_960,
                    promptTokens = 3_810,
                    turnCount = 12,
                    toolsAttached = true,
                    firstDeltaMillis = null,
                    requestCount = 1,
                    calls = emptyList(),
                    capped = true,
                    error = "Network",
                ),
            ),
        )
    }
}
