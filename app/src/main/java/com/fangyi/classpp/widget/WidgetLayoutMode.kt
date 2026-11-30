package com.fangyi.classpp.widget

import android.os.Build
import androidx.annotation.StringRes
import com.fangyi.classpp.R
import java.util.Locale

/**
 * 小组件「适应布局」档位：补偿不同桌面网格下 4×2 组件实际高度的差异
 * （HyperOS 的 4×6 / 4×7 网格、图标无字模式都会改变 2 格的实际高度）。
 *
 * [insetTopDp] / [insetBottomDp] 作用在卡片整体外侧：换网格后卡片的视觉高度与「标准」
 * 档保持一致，不会因为格子变高而显得被拉长。数值口径——4×6 系上下合计 26dp，4×7 系
 * 18~19dp，「无字」档把更多留白分给顶部（无字网格下图标的视觉重心更靠上）。
 *
 * 默认档：小米系（HyperOS 按 4×6 网格绘制）未手动选择时用 [Grid4x6]，其余机型 [Standard]；
 * 用户选过之后按枚举名落盘（[WidgetLayoutPreferences]），不再随机型变化。
 */
internal enum class WidgetLayoutMode(
    @StringRes val labelRes: Int,
    val insetTopDp: Int,
    val insetBottomDp: Int,
) {
    Standard(R.string.widget_layout_standard, 0, 0),
    Grid4x6(R.string.widget_layout_4x6, 12, 14),
    Grid4x7(R.string.widget_layout_4x7, 8, 10),
    Grid4x6NoText(R.string.widget_layout_4x6_no_text, 21, 5),
    Grid4x7NoText(R.string.widget_layout_4x7_no_text, 17, 2),
    ;

    companion object {
        /** 小米系品牌（HyperOS）：与组件圆角特判同一口径 */
        val isXiaomiDevice: Boolean by lazy {
            val brands = setOf("xiaomi", "redmi", "poco")
            Build.BRAND.orEmpty().lowercase(Locale.ROOT) in brands ||
                Build.MANUFACTURER.orEmpty().lowercase(Locale.ROOT) in brands
        }

        /** 出厂默认档：仅在用户从未手动选择时生效 */
        val defaultForDevice: WidgetLayoutMode
            get() = if (isXiaomiDevice) Grid4x6 else Standard
    }
}
