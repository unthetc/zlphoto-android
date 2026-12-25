package com.github.zlphotobrowser.edit.path

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PointF
import android.graphics.RectF
import androidx.annotation.ColorInt
import kotlin.math.hypot

/** 涂鸦矢量路径。 */
class DrawPath(
    @ColorInt val color: Int,
    val strokeWidthPx: Float,
    startX: Float,
    startY: Float,
    val imageWidth: Int,
    val imageHeight: Int,
) {
    private val points = mutableListOf(PointF(startX / imageWidth, startY / imageHeight))
    private val path = Path()
    private var pathDirty = true

    /** 追加触摸点。 */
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

    /** 绘制涂鸦路径。 */
    fun draw(canvas: Canvas, paint: Paint) {
        rebuildPath()
        paint.reset()
        paint.isAntiAlias = true
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeJoin = Paint.Join.ROUND
        paint.color = color
        paint.strokeWidth = strokeWidthPx
        canvas.drawPath(path, paint)
    }

    /** 橡皮命中测试（视图坐标）。 */
    fun hitTest(x: Float, y: Float, extraRadius: Float): Boolean {
        rebuildPath()
        val nx = x / imageWidth
        val ny = y / imageHeight
        val threshold = (strokeWidthPx / 2f + extraRadius) / imageWidth
        for (p in points) {
            if (hypot(p.x - nx, p.y - ny) <= threshold) return true
        }
        // 线段采样
        for (i in 1 until points.size) {
            val a = points[i - 1]
            val b = points[i]
            val steps = 8
            for (s in 0..steps) {
                val t = s / steps.toFloat()
                val px = a.x + (b.x - a.x) * t
                val py = a.y + (b.y - a.y) * t
                if (hypot(px - nx, py - ny) <= threshold) return true
            }
        }
        return false
    }

    /** 路径包围盒（图像像素坐标）。 */
    fun bounds(): RectF {
        rebuildPath()
        val out = RectF()
        path.computeBounds(out, true)
        out.inset(-strokeWidthPx, -strokeWidthPx)
        return out
    }

    private fun rebuildPath() {
        if (!pathDirty) return
        pathDirty = false
        path.reset()
        if (points.isEmpty()) return
        val w = imageWidth.toFloat()
        val h = imageHeight.toFloat()
        if (points.size == 1) {
            val p = points[0]
            path.moveTo(p.x * w, p.y * h)
            path.lineTo(p.x * w + 0.1f, p.y * h)
            return
        }
        path.moveTo(points[0].x * w, points[0].y * h)
        if (points.size == 2) {
            path.lineTo(points[1].x * w, points[1].y * h)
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
