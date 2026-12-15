package com.fangyi.freshui.theme

import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.fangyi.freshui.R
import com.fangyi.freshui.web.GalleryFont

/**
 * Web 兼容替代：库里的 `theme/Fonts.kt` 在 wasm 编译时被排除，这里给出同包同名的字族声明。
 * `SerifDisplay` 沿用思源宋体 Heavy 子集（经 `androidx.compose.ui.text.font.Font` Web 垫片
 * 读取 `WebFontData.serifSubsetBase64`）；`FreshSans` 指向随站点自托管的 MiSans 子集，
 * 由 `GalleryFont.preload()` 在首帧前取回字节。
 */
val SerifDisplay = FontFamily(
    Font(R.font.source_han_serif_heavy_subset, FontWeight.Black),
)

internal val FreshSans: FontFamily = GalleryFont.loadFontFamily()
