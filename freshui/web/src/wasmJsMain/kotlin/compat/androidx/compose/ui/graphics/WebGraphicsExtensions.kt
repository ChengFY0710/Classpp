package androidx.compose.ui.graphics

import android.graphics.Bitmap
import android.graphics.Path as AndroidPath

/**
 * Web 兼容垫片：`effect/HazeGlass.kt` 在 Android 上把 Compose `Path` 转成 `android.graphics.Path`
 * 画进位图、再把 `Bitmap` 转回 `ImageBitmap`。Web 侧只保留同名签名让源码编译，退回空路径与
 * 等尺寸空位图（Web 画廊走 Plain 材质，不画这条边光）。
 */
fun Path.asAndroidPath(): AndroidPath = AndroidPath()

fun Bitmap.asImageBitmap(): ImageBitmap = ImageBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1))
