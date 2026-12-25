package com.github.zlphotobrowser.edit.widget

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import androidx.annotation.ColorInt
import kotlin.math.abs

/** 文字前景/底/阴影外观。 */
internal object ZLTextAppearance {
    private const val BG_RADIUS_DP = 10f

    /** 解析前景色。 */
    @ColorInt
    fun foreground(@ColorInt baseColor: Int, style: ZLInputTextStyle): Int {
        if (style != ZLInputTextStyle.BG) return baseColor
        return when {
            isNearWhite(baseColor) -> Color.BLACK
            isNearBlack(baseColor) -> Color.WHITE
            else -> Color.WHITE
        }
    }

    /** 应用文字样式。 */
    fun apply(tv: TextView, @ColorInt baseColor: Int, style: ZLInputTextStyle) {
        val density = tv.resources.displayMetrics.density
        tv.setTextColor(foreground(baseColor, style))
        when (style) {
            ZLInputTextStyle.BG -> {
                tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                tv.background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = BG_RADIUS_DP * density
                    setColor(baseColor)
                }
                val padH = (10 * density).toInt()
                val padV = (8 * density).toInt()
                tv.setPadding(padH, padV, padH, padV)
            }
            ZLInputTextStyle.SHADOW -> {
                tv.background = null
                tv.setShadowLayer(3f * density, 2f * density, 2f * density, Color.BLACK)
                val pad = (8 * density).toInt()
                tv.setPadding(pad, pad, pad, pad)
            }
            ZLInputTextStyle.STROKE -> {
                tv.background = null
                tv.setShadowLayer(0f, 0f, 0f, Color.TRANSPARENT)
                val pad = (8 * density).toInt()
                tv.setPadding(pad, pad, pad, pad)
            }
            ZLInputTextStyle.NORMAL -> {
                tv.background = null
                tv.setShadowLayer(4f * density, 0f, 1f * density, Color.BLACK)
                val pad = (8 * density).toInt()
                tv.setPadding(pad, (4 * density).toInt(), pad, (4 * density).toInt())
            }
        }
    }

    private fun isNearWhite(@ColorInt c: Int): Boolean {
        val r = Color.red(c)
        val g = Color.green(c)
        val b = Color.blue(c)
        return r > 240 && g > 240 && b > 240
    }

    private fun isNearBlack(@ColorInt c: Int): Boolean {
        val r = Color.red(c)
        val g = Color.green(c)
        val b = Color.blue(c)
        return r < 30 && g < 30 && b < 30 && abs(Color.alpha(c) - 255) < 5
    }
}
