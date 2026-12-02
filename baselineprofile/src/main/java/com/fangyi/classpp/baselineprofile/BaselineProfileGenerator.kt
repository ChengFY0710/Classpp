package com.fangyi.classpp.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test

/**
 * Baseline Profile 采集：覆盖「桌面点图标 → 首帧」冷启动与三个主 Tab 的关键用户路径。
 *
 * 生成命令（本机连设备；按项目约定不在 CI/模拟器跑）：
 * ```
 * ./gradlew :app:generateReleaseBaselineProfile
 * ```
 *
 * 采集在 nonMinifiedRelease 变体上进行，规则以原始类名落盘，随后由插件 / AGP 的 R8
 * profile 重写映射到 release 的混淆名。
 *
 * 这里不生成 startup profile（`includeInStartupProfile = false`）：插件的 startup profile
 * 按设计不过滤，写回 `src` 时会把依赖库规则一起合回来；只保留 App 过滤后的 baseline
 * profile，既覆盖冷启动代码路径，也避免生成文件膨胀数倍。
 *
 * BaselineProfileRule 官方支持 Android 13+，或 root 的 Android 9+；低于该条件会直接失败，
 * 生成时请使用 API 33+ 设备。
 */
class BaselineProfileGenerator {

    @get:Rule
    val baselineProfileRule = BaselineProfileRule()

    /** 冷启动：进程未存活的「桌面点图标 → 首帧 → 首屏加载落定」路径。 */
    @Test
    fun coldStartup() = baselineProfileRule.collect(
        packageName = PACKAGE_NAME,
        includeInStartupProfile = false,
    ) {
        pressHome()
        startActivityAndWait()
        // 容器装载与首屏内容在首帧之后才落定（首帧先是加载指示器）；等 UI 空闲，
        // 把「加载完成 → 真实课表/待办渲染」这段启动路径也纳入 profile
        device.waitForIdle()
    }

    /**
     * 关键用户路径：冷启动后依次切到课表 / 待办 / 日程三个主 Tab。
     * 只做点击与等待，不触发网络、导入、写盘等副作用；Tab 文案由默认 strings.xml 提供。
     */
    @Test
    fun mainTabJourney() = baselineProfileRule.collect(
        packageName = PACKAGE_NAME,
        includeInStartupProfile = false,
    ) {
        pressHome()
        startActivityAndWait()
        device.waitForIdle()

        clickTab(TAB_TIMETABLE_ZH, TAB_TIMETABLE_EN)
        clickTab(TAB_TODO_ZH, TAB_TODO_EN)
        clickTab(TAB_AGENDA_ZH, TAB_AGENDA_EN)
    }

    private fun androidx.benchmark.macro.MacrobenchmarkScope.clickTab(vararg labels: String) {
        // 兼容中文（默认 strings.xml）与英文（values-en）两种界面语言；底部导航文案
        // 可能随选中态变化（待办选中后变「新建」/ New），只等待点击前的目标文案
        val node = labels.asSequence()
            .mapNotNull { label -> device.wait(Until.findObject(By.text(label)), LABEL_TIMEOUT_MS) }
            .firstOrNull()
        node?.click()
        device.waitForIdle()
    }

    private companion object {
        const val PACKAGE_NAME = "com.fangyi.classpp"
        const val TAB_TIMETABLE_ZH = "课表"
        const val TAB_TIMETABLE_EN = "Timetable"
        const val TAB_TODO_ZH = "待办"
        const val TAB_TODO_EN = "Todo"
        const val TAB_AGENDA_ZH = "日程"
        const val TAB_AGENDA_EN = "Schedule"
        const val LABEL_TIMEOUT_MS = 5_000L
    }
}
