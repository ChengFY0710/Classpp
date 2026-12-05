package com.fangyi.classpp.ui.day

import android.content.Context

/**
 * 日程页首次组合所需的持久化快照。
 *
 * 由 MainActivity 在启动协程里经 Dispatchers.IO 预读，作为参数传给 DayScreen：
 * SharedPreferences 读取（5 项）与图片列表 JSON 解析不再落在首次切到日程页的
 * 组合帧上。字段默认值与各 Store 的「无记录」口径一致。
 *
 * 例外：课表背景为「跟随台历图」时，冷启动在 MainActivity.onCreate 同步读一次
 * （见下方的调用点说明）——课表背景预载与首帧明暗判定都依赖当日图名，
 * 不能让首帧先按默认台历图渲染再切用户图。
 */
internal data class DayInitialData(
    val images: List<String> = emptyList(),
    val selectedImage: String? = null,
    val randomEnabled: Boolean = false,
    val tiltEnabled: Boolean = true,
    val randomPick: Pair<Long, String>? = null,
    val record: DayOpenRecord = DayOpenRecord.Empty,
) {
    companion object {
        /**
         * 常规预读必须在 IO 线程调用（SharedPreferences 首次访问与 JSON 解析都可能读盘）；
         * 唯一例外是「跟随台历图」背景的冷启动首帧预读（MainActivity.onCreate，量小且
         * 与其它十余项 prefs 冷启动读取同批）。
         */
        fun load(context: Context): DayInitialData = DayInitialData(
            images = DayImageStore.loadImages(context),
            selectedImage = DayImageStore.loadSelected(context),
            randomEnabled = DayImageStore.loadRandomEnabled(context),
            tiltEnabled = DayImageStore.loadTiltParallaxEnabled(context),
            randomPick = DayImageStore.loadRandomPick(context),
            record = DayStateStore.load(context),
        )
    }
}
