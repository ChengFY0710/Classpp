package com.fangyi.classpp.data.store

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.File
import java.util.UUID

/**
 * 相册图片副本导入：把 Photo Picker 返回的临时 URI 解码转正、压缩后写入指定目录，
 * 持久化只记文件名。日程页图片库（[com.fangyi.classpp.ui.day.DayImageStore]）与
 * 课表页自定义背景（[com.fangyi.classpp.ui.schedule.ScheduleBackgroundStore]）共用
 * 这一条管线：URI 无 persistable 权限，跨重启即失效，必须先拷贝成本地副本。
 *
 * 管线：边界解码定采样率 → EXIF 转正 → 最长边压进 [MaxDimension] → JPEG 落盘。
 * 涉及磁盘与位图解码，必须在 IO 线程调用。
 */
internal object BackgroundImageImporter {
    // 落盘前把最长边压到该值：铺满最大屏幕足够（背景不做局部裁切放大），
    // 同时把导入的磁盘/内存占用钉在可控范围
    private const val MaxDimension = 2048
    private const val JpegQuality = 90

    /**
     * 从相册 URI 导入一张图到 [dir]（不存在则创建）。返回新文件名；解码/写入失败
     * 返回 null（调用方过滤，不影响同批其余图片）。
     */
    fun import(context: Context, uri: Uri, dir: File): String? = runCatching {
        val resolver = context.contentResolver
        // 边界解码先拿原尺寸定采样率（EXIF 转正不改变最长边，按原尺寸估算即可）
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        // 采样率取 2 的幂档，把解码尺寸压到 1024~2048 档，避免全尺寸位图瞬时进内存
        var sampleSize = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / (sampleSize * 2) >= MaxDimension / 2) {
            sampleSize *= 2
        }
        val decoded = resolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(
                it,
                null,
                BitmapFactory.Options().apply { inSampleSize = sampleSize },
            )
        } ?: return null

        // BitmapFactory 不管 EXIF 方向，横竖颠倒的原片要按 orientation 转正（旋转/镜像全覆盖）
        val orientation = resolver.openInputStream(uri)?.use {
            ExifInterface(it).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL,
            )
        } ?: ExifInterface.ORIENTATION_NORMAL
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            ExifInterface.ORIENTATION_TRANSPOSE -> {
                matrix.postRotate(90f); matrix.postScale(-1f, 1f)
            }
            ExifInterface.ORIENTATION_TRANSVERSE -> {
                matrix.postRotate(270f); matrix.postScale(-1f, 1f)
            }
        }
        val oriented = if (matrix.isIdentity) {
            decoded
        } else {
            Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)
        }
        if (oriented !== decoded) decoded.recycle()

        // 采样率只保证落在档位内，转正后再做一次精确缩放兜底进 MaxDimension
        val longest = maxOf(oriented.width, oriented.height)
        val scaled = if (longest > MaxDimension) {
            val fraction = MaxDimension.toFloat() / longest
            Bitmap.createScaledBitmap(
                oriented,
                (oriented.width * fraction).toInt().coerceAtLeast(1),
                (oriented.height * fraction).toInt().coerceAtLeast(1),
                true,
            )
        } else {
            oriented
        }
        if (scaled !== oriented) oriented.recycle()

        if (!dir.exists()) dir.mkdirs()
        val fileName = "${UUID.randomUUID()}.jpg"
        File(dir, fileName).outputStream().use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, JpegQuality, out)
        }
        scaled.recycle()
        fileName
    }.getOrNull()
}
