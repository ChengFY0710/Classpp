package com.fangyi.classpp.ui.navigation

import androidx.annotation.StringRes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.fangyi.classpp.R
import com.fangyi.freshui.component.NavTabItem
import com.fangyi.freshui.icon.FreshIcons

/**
 * 底部导航的产品页签（日程 / 课表 / 待办）：产品路由枚举，留在宿主侧。
 * 图标与文案随枚举携带，经 [rememberNavTabItems] 映射成库 `BottomNavBar` 的展示项。
 */
enum class AppTab(
    val icon: ImageVector,
    @StringRes val labelRes: Int,
    /** 选中态改用的图标：待办页选中后胶囊变为「新建待办」入口，null 表示不变 */
    val selectedIcon: ImageVector? = null,
    /** 选中态改用的文案，null 表示不变 */
    @StringRes val selectedLabelRes: Int? = null,
) {
    Agenda(FreshIcons.Day, R.string.nav_schedule),
    Timetable(FreshIcons.Calendar, R.string.nav_timetable),
    Todo(
        icon = FreshIcons.Notes,
        labelRes = R.string.nav_todo,
        selectedIcon = FreshIcons.NoteAdd,
        selectedLabelRes = R.string.nav_todo_create,
    ),
}

/**
 * 把全部 [AppTab] 解析成库导航栏的展示项：文案经 `stringResource` 读当前语言，
 * 列表按解析后的文案结构 `remember`——语言切换时随文案重建，其余重组复用同一实例，
 * 导航栏入参稳定不连带重组。顺序与 [AppTab.entries] 一致（下标 = `AppTab.ordinal`）。
 */
@Composable
fun rememberNavTabItems(): List<NavTabItem> {
    val items = AppTab.entries.map { tab ->
        NavTabItem(
            icon = tab.icon,
            label = stringResource(tab.labelRes),
            selectedIcon = tab.selectedIcon,
            selectedLabel = tab.selectedLabelRes?.let { stringResource(it) },
        )
    }
    return remember(items) { items }
}
