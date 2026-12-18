package com.fangyi.freshui.theme

import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 表面材质模式：玻璃、磨砂、普通。
 *
 * - [Glass]：Haze Glass 材质底材——折射、染色、玻璃光学等完整观感；
 * - [Frosted]：普通高斯模糊 + 与玻璃同款的染色语义，保留容器色 / 选中色 / 文字对比度 /
 *   形状 / 投影档，不含折射等玻璃光学；
 * - [Plain]：无材质效果——实心底 / 不透明白卡 / 原胶囊形状 / 原配色，库内浮层顶栏模糊与
 *   选择卡底面模糊也一并关闭。
 *
 * 边光仅 Glass / Frosted 材质绘制（Plain 不画）；指尖光斑、Q 弹按压放大与液态拖拽形变回弹
 * 三材质共用，不受材质模式门控。
 * API < 31 时 [Glass] 与 [Frosted] 都按 [Plain] 生效（见 [currentMaterialMode]），此时无材质
 * 底材与边光，共用效果仍旧生效。
 */
public enum class MaterialMode {
    Glass,
    Frosted,
    Plain,
}

/**
 * 材质模式的组合本地下发：宿主在组合根部提供当前选择，任意深处的 FreshUI 组件读取。
 * 未提供（预览、Web 画廊等）时默认 [MaterialMode.Plain]——保持原无材质回退，不凭空挂
 * Haze 效果；宿主偏好层的默认值是 [MaterialMode.Frosted]（见 Classpp 的 MaterialPreferences）。
 *
 * 翻转由根部重组驱动（读 `.value` 后提供，与 themeMode 同一模式）。采样门控
 * （是否挂 `hazeSource` / 是否下发 `HazeState`）由宿主按 [currentMaterialMode] 判断，
 * 组件内部统一经 `activeMaterialMode(state)` 解析有效材质。
 */
public val LocalMaterialMode: ProvidableCompositionLocal<MaterialMode> =
    staticCompositionLocalOf { MaterialMode.Plain }

/**
 * 有效材质解析（纯函数，便于单测）：API 31 以下没有 RenderEffect blur，玻璃与磨砂都降级
 * 为普通材质；API 31+ 原样返回宿主选择。
 */
internal fun effectiveMaterialMode(
    selected: MaterialMode,
    sdkInt: Int = Build.VERSION.SDK_INT,
): MaterialMode = if (sdkInt >= 31) selected else MaterialMode.Plain

/**
 * 当前生效的材质模式（含 API 31+ 门控）。所有「是否使用材质底材」的判断都从这里取
 * （或经 `activeMaterialMode(state)` 叠加采样状态），不要在调用点自行检查 SDK 或旧布尔开关。
 */
@Composable
public fun currentMaterialMode(): MaterialMode =
    effectiveMaterialMode(LocalMaterialMode.current, Build.VERSION.SDK_INT)
