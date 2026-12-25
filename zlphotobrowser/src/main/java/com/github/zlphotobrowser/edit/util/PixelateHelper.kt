package com.github.zlphotobrowser.edit.util

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import kotlin.math.max

/** 整图像素化（后台）。 */
object PixelateHelper {
    /** 像素块边长。 */
    fun pixelate(source: Bitmap, blockSize: Int = 24): Bitmap {
        val w = source.width
        val h = source.height
        val block = max(4, blockSize)
        val smallW = max(1, w / block)
        val smallH = max(1, h / block)
        val small = Bitmap.createScaledBitmap(source, smallW, smallH, false)
        val scaled = Bitmap.createScaledBitmap(small, w, h, false)
        if (small !== scaled) small.recycle()
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint().apply { isFilterBitmap = false }
        canvas.drawBitmap(scaled, 0f, 0f, paint)
        if (scaled !== source) scaled.recycle()
        return out
    }
}
