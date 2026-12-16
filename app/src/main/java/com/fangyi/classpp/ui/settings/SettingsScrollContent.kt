package com.fangyi.classpp.ui.settings

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.fangyi.freshui.motion.OffsetOverscrollEffect
import com.fangyi.freshui.motion.blockScrollWhile
import com.fangyi.freshui.theme.PageHorizontalSpacing
import com.fangyi.freshui.theme.SettingsSectionSpacing
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource

/**
 * 设置子页通用滚动正文（个性化 / 通知 / AI / 账号与同步共用），统一四件事：
 * - 整页铺开并挂 Haze 采样源（顶栏模糊与玻璃返回按钮同一个源，背后始终有内容可采）；
 *   页面底色也画在采样源内侧（同 MainActivity / WebViewPageScaffold 约定）——Haze 只录
 *   节点内侧内容，底色留在外侧会在卡片间隙留下透明采样洞，弹层玻璃卡（输出 α 跟随采样
 *   α）在那里整块透明、露出卡壳的 surface 灰底；
 * - 标准 verticalScroll + 页面自有 [OffsetOverscrollEffect]：内容可滚时边缘橡皮筋、
 *   顶栏标题渐显都读同一实例；
 * - 正文至少一屏高、并留 [OverScrollSlack] 可滚余量——内容偏短的子页（如移走连接表单后的
 *   AI 设置页）也能整页拖拽/过滚动：foundation 的 ScrollNode 只按「内容高度」占位，
 *   内容不足一屏时空白区域收不到手势（short-page 兜底手势层也只覆盖内容自身高度）；
 * - 页边距与分区间距固定走设置页全局 token，调用点只需给顶栏/底部让位。
 */
@Composable
internal fun SettingsScrollContent(
    scrollState: ScrollState,
    overscrollEffect: OffsetOverscrollEffect,
    hazeState: HazeState,
    topPadding: Dp,
    bottomPadding: Dp,
    modifier: Modifier = Modifier,
    // 转场期禁滚：顶栏冻结键含滚动位置，转场中滚动会让键失配回退实时 Haze
    scrollBlocked: () -> Boolean = { false },
    content: @Composable ColumnScope.() -> Unit,
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val viewportHeight = maxHeight
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                // 页面底色必须画在 hazeSource 内侧（节点外侧的底色不在录制范围内），
                // 否则卡片间隙在采样源里是透明像素（Scaffold 同色兜底，静态观感不变）
                .background(MaterialTheme.colorScheme.background)
                // 必须在 verticalScroll 之前（祖先位）：pre 阶段整份消费滚动量
                .blockScrollWhile(scrollBlocked)
                .verticalScroll(
                    scrollState,
                    overscrollEffect = overscrollEffect,
                )
                // 内容偏短时撑满一屏并留出可滚余量（见 KDoc）
                .heightIn(min = viewportHeight + OverScrollSlack)
                .padding(horizontal = PageHorizontalSpacing)
                .padding(top = topPadding, bottom = bottomPadding),
            verticalArrangement = Arrangement.spacedBy(SettingsSectionSpacing),
            content = content,
        )
    }
}

/**
 * 设置页「不记录滚动位置」：本页覆盖层关闭（退场动画播完、整页停在屏外）后把滚动位置
 * 归零，下次进入总是从顶部开始。
 *
 * 归零放在「已隐藏」而不是「即将显示」：`LocalPageOverlayActive` 的语义是
 * `visible || !hidden`（`hidden` 为进度已归零），退场期间它仍为真，所以归零发生在页面
 * 已经移出屏幕之后，用户看不到内容跳动；若改成进场那一帧归零，滑入的首帧还会带着
 * 上一次的位置。
 *
 * 设置页各屏都是常驻组合（见 `SettingsScreen` 的懒挂载说明：已访问过的子页保持挂载、
 * 根页整层常驻），滚动位置不会因退出重进而自然丢失，必须显式清。
 *
 * 已知副作用（可接受，勿当缺陷清理）：各页顶栏冻结键 `SettingsTopBarFreezeKey` 含滚动
 * 位置，归零后与「关闭前录下的就位帧」失配，进场那一趟顶栏改走
 * `transitionFreeze` 的实时绘制兜底（不再重放冻结帧）。从顶部进场时顶栏背后只有
 * `SettingsScrollContent` 的顶部内缩空白，实时绘制出的仍是同一块兜底色，逐像素等价；
 * 代价只是这一趟进场的顶栏模糊要逐帧重采样。落定后冻结帧即按 scroll = 0 重录，
 * 之后不再滚动的话，再进就恢复重放。
 *
 * @param active 本页覆盖层的活跃标志（根页传 `overlayActive`，子页传各自的
 *   `LocalPageOverlayActive`）
 */
@Composable
internal fun ResetScrollWhenHidden(active: Boolean, scrollState: ScrollState) {
    LaunchedEffect(active) {
        if (!active) scrollState.scrollTo(0)
    }
}

/** 短内容页面额外留出的可滚余量：保证滚动手势与过滚动判定恒有非零量程 */
private val OverScrollSlack = 8.dp
