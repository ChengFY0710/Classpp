package com.fangyi.classpp.ui.component

import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.isImeVisible
import androidx.compose.runtime.Composable

/**
 * 键盘是否弹起：取 `isImeVisible`（系统给出的「输入法是否在显示」状态，弹起动画一开始即为真），
 * 不用「IME 高度大于导航栏」那类高度比较——导航栏的输入法切换条、状态栏的光标控制条在部分
 * 机型上也会计入 `ime`，按高度判断会误判。
 *
 * 单独成文件（而不是跟着 [ImeScrollIntoView] 留在 app）：[BackHandlerHidesKeyboard] 需要它，
 * 而两者一起入库后 app 侧只剩自动滚动那部分代码，这个环境查询是共用的最小单元。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun rememberImeVisible(): Boolean = WindowInsets.isImeVisible
