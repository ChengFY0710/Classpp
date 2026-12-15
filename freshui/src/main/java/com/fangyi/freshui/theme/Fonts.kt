package com.fangyi.freshui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.fangyi.freshui.R

/**
 * 展示用衬线：思源宋体（Source Han Serif CN）Heavy 子集，SIL OFL 授权随包分发。
 * 供日程页大日期数字与节日/节气文案使用。字表与再生成脚本在仓库 tools/fonts/——
 * 子集缺字不会报错，运行时会静默回退系统无衬线，新用字必须先进字表重新生成。
 */
val SerifDisplay = FontFamily(
    Font(R.font.source_han_serif_heavy_subset, FontWeight.Black),
)

/**
 * 默认无衬线字族：Android 走系统默认字体；展示画廊（`:freshui:web`）用同名 Web 源
 * （`freshui/web/.../compat/com/fangyi/freshui/theme/WebFonts.kt`）替换为 MiSans。
 * 文字 token 与 `Typography` 显式引用它，保证 Web 端英文 / 数字也不会落到 Skia 内置默认字体。
 */
internal val FreshSans: FontFamily = FontFamily.Default
