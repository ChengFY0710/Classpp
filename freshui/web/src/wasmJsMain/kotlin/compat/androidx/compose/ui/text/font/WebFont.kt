package androidx.compose.ui.text.font

import androidx.compose.ui.text.platform.LoadedFont
import com.fangyi.freshui.web.WebFontData
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

@OptIn(ExperimentalEncodingApi::class)
private val serifSubsetBytes: ByteArray by lazy {
    Base64.Default.decode(WebFontData.serifSubsetBase64)
}

/**
 * Web 兼容垫片：freshui 的 `theme/Fonts.kt` 用 Android 资源构造函数
 * `Font(R.font.source_han_serif_heavy_subset, FontWeight.Black)` 装配展示衬线。
 * wasmJs 侧没有 Android 资源管线（多平台自带的 `ResourceFont(resId)` 需接入 Compose Resources），
 * 这里以同名顶层函数承接：按资源 id 取打包进模块的同一份字体子集字节
 * （`tools/gen_web_resources.py` 从 `freshui/src/main/res/font/` 导出 base64），
 * 用多平台的 [LoadedFont] 直接加载字节数据。
 */
fun Font(resId: Int, weight: FontWeight, style: FontStyle = FontStyle.Normal): Font =
    LoadedFont(
        identity = "freshui.font.$resId",
        getData = { serifSubsetBytes },
        weight = weight,
        style = style,
    )
