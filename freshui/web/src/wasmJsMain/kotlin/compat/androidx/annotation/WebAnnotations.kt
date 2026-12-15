package androidx.annotation

/**
 * Web 兼容垫片：freshui 源码（AccentSpec / ThemeAccent / ThemeMode）用 `@StringRes`
 * 标注 `labelRes: Int` 资源 id。wasmJs 侧没有 androidx.annotation 构件，保留同名注解即可，
 * 该标注只服务 Lint，不参与运行。
 */
@Retention(AnnotationRetention.BINARY)
@Target(
    AnnotationTarget.FIELD,
    AnnotationTarget.FUNCTION,
    AnnotationTarget.PROPERTY_GETTER,
    AnnotationTarget.VALUE_PARAMETER,
)
annotation class StringRes
