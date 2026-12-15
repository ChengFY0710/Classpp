package com.fangyi.freshui.web

import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.LoadedFont
import org.jetbrains.skiko.loadBytesFromPath

/**
 * 展示画廊的默认字体：随站点自托管的 MiSans 子集（Regular / Medium / Semibold，
 * 生成脚本 `freshui/web/tools/gen_misans_fonts.py`）。
 *
 * Compose Web 用 Skia 画布自绘文字，读不到浏览器本地字体；Skia 又自带 Roboto 作为默认字体，
 * 只靠回退表会让英文与数字留在 Roboto。因此 FreshUI 的文字 token 与 Typography 显式引用
 * `FreshSans`，Web 侧把它替换成本对象装配的 MiSans 字族（见 `compat/.../theme/WebFonts.kt`），
 * 首帧前由 [preload] 取回三个字重的字节；子集缺字仍由同源 Noto 回退字体兜底。
 */
internal object GalleryFont {
    private const val BASE_PATH = "fonts/misans/"

    private val faces = linkedMapOf(
        "MiSans-Regular.ttf" to FontWeight.Normal,
        "MiSans-Medium.ttf" to FontWeight.Medium,
        "MiSans-Semibold.ttf" to FontWeight.SemiBold,
    )

    private val bytes = mutableMapOf<String, ByteArray>()

    suspend fun preload() {
        val loaded = faces.keys.associateWith { file -> loadBytesFromPath(BASE_PATH + file) }
        bytes.putAll(loaded)
    }

    fun loadFontFamily(): FontFamily = FontFamily(
        faces.map { (file, weight) ->
            LoadedFont(
                identity = "freshui.web.misans.$file",
                getData = { bytes[file] ?: error("MiSans subset not loaded: $file") },
                weight = weight,
                style = FontStyle.Normal,
            )
        },
    )
}
