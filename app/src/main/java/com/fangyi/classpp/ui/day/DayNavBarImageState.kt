package com.fangyi.classpp.ui.day

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/**
 * 日程页台历图对底部导航栏的联动快照：宿主持有、DayScreen 在组合内逐帧镜像、根级
 * 导航栏读取（方向固定为 day → navigation）。台历图铺满全屏（01）时导航栏颜色跟随
 * 壁纸明暗，上滑退出全屏时按 [imageCoverage] 逐帧跟手渐回全局配色。
 */
@Stable
class DayNavBarImageState {
    /** 01 全屏覆盖率：1 = 图片铺满全屏，0 = 已退出全屏（02/04）。 */
    var imageCoverage by mutableFloatStateOf(0f)
        internal set

    /** 当前台历图明暗：true = 暗色壁纸，false = 亮色，null = 尚未判定（按全局主题）。 */
    var imageDark by mutableStateOf<Boolean?>(null)
        internal set
}
