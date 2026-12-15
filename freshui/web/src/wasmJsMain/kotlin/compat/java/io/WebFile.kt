package java.io

/**
 * Web 兼容垫片：freshui 的 `AiChatInputBar` 把待发送图片建模为 `List<File>`（Android 本地文件）。
 * wasmJs 没有 `java.io.File`，这里只保留类型占位让组件源码原样编译；浏览器端没有本地 File 图片，
 * 画廊里 `pendingImages` 恒为空，不会真的读写文件。
 */
class File(val path: String = "")
