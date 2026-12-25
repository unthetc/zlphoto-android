package com.github.zlphotobrowser.edit.widget

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.text.Layout
import android.text.TextPaint
import androidx.annotation.ColorInt

/** 描边文字绘制。 */
internal object ZLStrokeTextDrawer {

    /** 先描边再填充。 */
    fun draw(
        canvas: Canvas,
        layout: Layout,
        @ColorInt strokeColor: Int,
        strokeWidthPx: Float,
        horizontalPadding: Int,
        verticalPadding: Int,
    ) {
        val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            set(layout.paint)
            style = Paint.Style.FILL_AND_STROKE
            strokeJoin = Paint.Join.ROUND
            strokeWidth = strokeWidthPx
            color = dimFill(strokeColor)
        }
        canvas.save()
        canvas.translate(horizontalPadding.toFloat(), verticalPadding.toFloat())
        for (i in 0 until layout.lineCount) {
            val start = layout.getLineStart(i)
            val end = layout.getLineEnd(i)
            val x = layout.getLineLeft(i)
            val y = layout.getLineBaseline(i).toFloat()
            canvas.drawText(layout.text, start, end, x, y, tp)
        }
        // 填充前景色。
        tp.style = Paint.Style.FILL
        tp.strokeWidth = 0f
        tp.color = if (isNearBlack(strokeColor)) Color.WHITE else strokeColor
        for (i in 0 until layout.lineCount) {
            val start = layout.getLineStart(i)
            val end = layout.getLineEnd(i)
            val x = layout.getLineLeft(i)
            val y = layout.getLineBaseline(i).toFloat()
            canvas.drawText(layout.text, start, end, x, y, tp)
        }
        canvas.restore()
    }

    private fun dimFill(@ColorInt c: Int): Int {
        val r = (Color.red(c) * 0.55f).toInt()
        val g = (Color.green(c) * 0.55f).toInt()
        val b = (Color.blue(c) * 0.55f).toInt()
        return Color.rgb(r, g, b)
    }

    private fun isNearBlack(@ColorInt c: Int): Boolean =
        Color.red(c) < 30 && Color.green(c) < 30 && Color.blue(c) < 30
}
