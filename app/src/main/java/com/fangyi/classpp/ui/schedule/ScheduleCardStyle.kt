package com.fangyi.classpp.ui.schedule

import android.content.Context
import com.fangyi.classpp.data.preferences.UiPrefs
import androidx.annotation.StringRes
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import com.fangyi.classpp.R
import com.fangyi.freshui.theme.freshColors
import com.fangyi.freshui.theme.isDarkTheme

/**
 * 课表页配色样式（个性化页「课表」分组切换）：[SimplePremium] 为原样式（灰页 + 白卡、
 * surface 顶栏带、胶囊灰底）；[BrightFresh] 为明快清新——页面底取 surface、展开态顶栏带取
 * background（两者互换），周数胶囊取 surface；卡底 = 课程色 15% 预混到页面底、
 * 标题取反板课程色、教师/地点/起止时间取课程色；有背景图时课程色板固定浅色板，
 * 深色页另走主次双档（标题浅色板原色、教师/地点同色 70% 透明度）。影响课表页课程卡、
 * 页面底与浏览态顶栏：编辑态添加卡、编辑栏与日程页不变；桌面小组件在「跟随课表」
 * 样式下同样跟随（见 `widget/WidgetStyle.kt`）。
 */
enum class ScheduleCardStyle(
    @StringRes val labelRes: Int,
) {
    SimplePremium(R.string.schedule_card_style_simple_premium),
    BrightFresh(R.string.schedule_card_style_fresh_bright),
}

/**
 * 课表样式持久化：SharedPreferences 单键存储（模式同 [CardHeightPreferences] /
 * [TeacherDisplayPreferences]：apply 异步落盘，UI 状态由调用方同步更新）。
 * 按枚举名存储，新增样式不影响旧选择；无记录或无法识别回退 [ScheduleCardStyle.SimplePremium]，
 * 升级用户默认保持原样式观感。
 */
object ScheduleCardStylePreferences {
    private const val KEY_STYLE = "schedule_card_style"

    /** 读取样式；无记录或记录无法识别时回退原样式 */
    fun load(context: Context): ScheduleCardStyle =
        scheduleCardStyleFromStorage(
            UiPrefs.file(context)
                .getString(KEY_STYLE, null),
        )

    /** 保存样式（apply 异步落盘，不阻塞点击） */
    fun save(context: Context, style: ScheduleCardStyle) {
        UiPrefs.file(context)
            .edit()
            .putString(KEY_STYLE, style.name)
            .apply()
    }
}

/** 存储名 → 枚举（load 与单测共用的纯映射；null/未知回退 [ScheduleCardStyle.SimplePremium]） */
internal fun scheduleCardStyleFromStorage(name: String?): ScheduleCardStyle =
    ScheduleCardStyle.entries.firstOrNull { it.name == name } ?: ScheduleCardStyle.SimplePremium

/**
 * 课表页页面底色：简约高级 = `background`（灰页 + 白卡）；明快清新 = `surface`
 * （白页 + 课程色卡，展开态顶栏带改取 `background`，与页面底互换）。
 * 网格底、日期带、跳周退场层、窗口 Scaffold、玻璃采样底色与底部渐隐遮罩终点共用这一真源。
 */
@Composable
internal fun ScheduleCardStyle.pageBackground(): Color =
    when (this) {
        ScheduleCardStyle.SimplePremium -> MaterialTheme.colorScheme.background
        ScheduleCardStyle.BrightFresh -> MaterialTheme.colorScheme.surface
    }

/**
 * 课表网格线：简约高级 = `outline`；明快清新浅色 = `outline` 以 50% 预混到页面底 surface 的
 * **不透明实色**（颜色冲淡一档，线条恒 100% 不透明度——半透明线条在按压/转场叠层下会透出
 * 下层色）；明快清新深色 = `onSurfaceCard` 以 25% 预混到 `outline` 的不透明实色（深色页面底
 * 比 outline 亮，冲淡会让线条消失，改为在 outline 上提亮一小档；直接取 onSurfaceCard 过亮）。
 * 列分隔、行分隔、日期带与翻页接缝同源。
 *
 * [overImage] = 课表页背景图在场：两种样式统一改取 `onPrimaryContainer`（浅色半透明黑、
 * 深色半透明灰蓝）——照片上画面明暗不可控，固定槽位比按页面底派生的线条更稳定。
 */
@Composable
internal fun ScheduleCardStyle.gridLineColor(overImage: Boolean = false): Color {
    if (overImage) return MaterialTheme.colorScheme.onPrimaryContainer
    val outline = MaterialTheme.colorScheme.outline
    // 深色分档：浅色冲淡、深色提亮一小档；局部变量形态符合颜色守卫
    val dark = MaterialTheme.isDarkTheme
    return when (this) {
        ScheduleCardStyle.SimplePremium -> outline
        ScheduleCardStyle.BrightFresh -> if (dark) {
            MaterialTheme.freshColors.onSurfaceCard
                .copy(alpha = GridLineDarkLift)
                .compositeOver(outline)
        } else {
            outline.copy(alpha = GridLineDilution)
                .compositeOver(MaterialTheme.colorScheme.surface)
        }
    }
}

/** 「明快清新」浅色网格线的冲淡比例：outline 混入页面底 surface 的权重 */
private const val GridLineDilution = 0.5f

/** 「明快清新」深色网格线的提亮比例：onSurfaceCard 混入 outline 的权重（一小档） */
private const val GridLineDarkLift = 0.25f
