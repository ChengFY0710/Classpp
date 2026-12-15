package androidx.compose.ui.tooling.preview

/**
 * Web 兼容垫片：`:freshui` 的 `src/debug` 陈列函数带 Android Studio `@Preview` 注解
 * （`androidx.compose.ui.tooling.preview.Preview` 只随 Android 端 tooling 提供）。
 * wasmJs 侧保留同名注解与画廊源码会传的参数，让 `FreshShowcase.kt` 等原样编译；
 * 参数本身只服务 IDE 预览，网页端不读取。
 */
@Retention(AnnotationRetention.SOURCE)
@Target(AnnotationTarget.FUNCTION)
annotation class Preview(
    val name: String = "",
    val showBackground: Boolean = false,
    val backgroundColor: Long = 0,
    val widthDp: Int = -1,
    val heightDp: Int = -1,
)
