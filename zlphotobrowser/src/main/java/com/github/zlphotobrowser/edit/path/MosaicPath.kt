package com.github.zlphotobrowser.edit.path

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import kotlin.math.hypot

/** 马赛克笔刷路径。 */
class MosaicPath(
    val strokeWidthPx: Float,
    startX: Float,
    startY: Float,
    val imageWidth: Int,
    val imageHeight: Int,
) {
    private val points = mutableListOf(PointF(startX / imageWidth, startY / imageHeight))
    private val path = Path()
    private var pathDirty = true

    /** 追加马赛克点。 */
    fun addPoint(x: Float, y: Float) {
        val nx = (x / imageWidth).coerceIn(0f, 1f)
        val ny = (y / imageHeight).coerceIn(0f, 1f)
        val last = points.last()
        if (hypot(nx - last.x, ny - last.y) * imageWidth < 1.5f) return
        points.add(PointF(nx, ny))
        pathDirty = true
    }

    /** 结束笔画。 */
    fun finish() {
        pathDirty = true
        rebuildPath()
    }

    /** 马赛克遮罩。 */
    fun applyMask(canvas: Canvas, paint: Paint) {
        rebuildPath()
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = strokeWidthPx
        paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawPath(path, paint)
        paint.xfermode = null
    }

    /** 直接描边绘制（用于合成层）。 */
    fun drawStroke(canvas: Canvas, paint: Paint) {
        rebuildPath()
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.strokeWidth = strokeWidthPx
        paint.color = 0xFFFFFFFF.toInt()
        canvas.drawPath(path, paint)
    }

    private fun rebuildPath() {
        if (!pathDirty) return
        pathDirty = false
        path.reset()
        if (points.isEmpty()) return
        val w = imageWidth.toFloat()
        val h = imageHeight.toFloat()
        path.moveTo(points[0].x * w, points[0].y * h)
        if (points.size == 1) {
            path.lineTo(points[0].x * w + 0.1f, points[0].y * h)
            return
        }
        for (i in 1 until points.size) {
            val prev = points[i - 1]
            val cur = points[i]
            val midX = (prev.x + cur.x) / 2f * w
            val midY = (prev.y + cur.y) / 2f * h
            if (i == 1) {
                path.lineTo(midX, midY)
            } else {
                path.quadTo(prev.x * w, prev.y * h, midX, midY)
            }
        }
        val last = points.last()
        path.lineTo(last.x * w, last.y * h)
    }
}
