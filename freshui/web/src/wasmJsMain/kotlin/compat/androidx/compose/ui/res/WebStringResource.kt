package androidx.compose.ui.res

import androidx.compose.runtime.Composable
import com.fangyi.freshui.web.WebResources

/**
 * Web 兼容垫片：freshui 源码里的 `stringResource(R.string.xxx)` 走 Android 资源管线，
 * wasmJs 侧改读 [WebResources] 的同一份中英文案表（id 由 `R.kt` 生成，与 `R.string.*` 一一对应）。
 */
@Composable
fun stringResource(id: Int): String = WebResources.text(id)
