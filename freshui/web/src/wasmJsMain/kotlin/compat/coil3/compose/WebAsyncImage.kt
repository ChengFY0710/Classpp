package coil3.compose

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale

/**
 * Web 兼容垫片：freshui 的 `AiChatInputBar` 用 coil3 的 `AsyncImage` 渲染待发送图片缩略图
 * （Android 上模型是本地 `File`）。浏览器端没有本地文件图片，画廊里 `pendingImages` 恒为空；
 * 这里保留组件源码用到的同名签名与参数，让 `AiChatInputBar` 原样编译，真的传入模型时只画透明占位。
 */
@Composable
fun AsyncImage(
    model: Any?,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit,
) {
    Box(modifier)
}
