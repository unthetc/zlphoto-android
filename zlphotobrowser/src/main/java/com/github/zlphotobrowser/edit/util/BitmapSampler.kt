package com.github.zlphotobrowser.edit.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import java.io.InputStream
import kotlin.math.max
import kotlin.math.roundToInt

/** 采样解码与 EXIF 校正。 */
object BitmapSampler {
    private const val MAX_EDGE = 4096

    /** 按长边采样解码。 */
    fun decode(context: Context, uri: Uri, maxEdge: Int = MAX_EDGE): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        open(context, uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        val sample = calcInSampleSize(bounds.outWidth, bounds.outHeight, maxEdge)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = open(context, uri)?.use { BitmapFactory.decodeStream(it, null, opts) } ?: return null
        return applyExifRotation(context, uri, raw)
    }

    /** 生成缩略图（滤镜条用）。 */
    fun thumbnail(source: Bitmap, maxEdge: Int = 120): Bitmap {
        val scale = maxEdge.toFloat() / max(source.width, source.height).coerceAtLeast(1)
        if (scale >= 1f) return source.copy(Bitmap.Config.ARGB_8888, false)
        val w = (source.width * scale).roundToInt().coerceAtLeast(1)
        val h = (source.height * scale).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(source, w, h, true)
    }

    /** 按归一化矩形裁剪。 */
    fun cropNormalized(source: Bitmap, left: Float, top: Float, right: Float, bottom: Float): Bitmap {
        val l = (left * source.width).roundToInt().coerceIn(0, source.width - 1)
        val t = (top * source.height).roundToInt().coerceIn(0, source.height - 1)
        val r = (right * source.width).roundToInt().coerceIn(l + 1, source.width)
        val b = (bottom * source.height).roundToInt().coerceIn(t + 1, source.height)
        return Bitmap.createBitmap(source, l, t, r - l, b - t)
    }

    private fun calcInSampleSize(width: Int, height: Int, maxEdge: Int): Int {
        var sample = 1
        var w = width
        var h = height
        while (max(w, h) / sample > maxEdge) {
            sample *= 2
        }
        return sample.coerceAtLeast(1)
    }

    private fun open(context: Context, uri: Uri): InputStream? =
        runCatching { context.contentResolver.openInputStream(uri) }.getOrNull()

    private fun applyExifRotation(context: Context, uri: Uri, bitmap: Bitmap): Bitmap {
        val orientation = runCatching {
            open(context, uri)?.use { ExifInterface(it) }
                ?.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
        }.getOrNull() ?: return bitmap
        val degrees = when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> 90f
            ExifInterface.ORIENTATION_ROTATE_180 -> 180f
            ExifInterface.ORIENTATION_ROTATE_270 -> 270f
            else -> return bitmap
        }
        val matrix = Matrix().apply { postRotate(degrees) }
        val rotated = Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        if (rotated !== bitmap) bitmap.recycle()
        return rotated
    }
}
