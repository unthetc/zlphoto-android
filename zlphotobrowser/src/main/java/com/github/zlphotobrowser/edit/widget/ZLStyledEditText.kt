package com.github.zlphotobrowser.edit.widget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import androidx.appcompat.widget.AppCompatEditText

/** 四态可编辑文字。 */
class ZLStyledEditText @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : AppCompatEditText(context, attrs) {
    private var style: ZLInputTextStyle = ZLInputTextStyle.NORMAL
    private var baseColor: Int = Color.WHITE

    init {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
        typeface = Typeface.DEFAULT_BOLD
        background = null
        setTextColor(Color.WHITE)
        includeFontPadding = false
        gravity = android.view.Gravity.CENTER
    }

    /** 应用文字颜色与样式。 */
    fun bindStyle(color: Int, textStyle: ZLInputTextStyle) {
        baseColor = color
        style = textStyle
        ZLTextAppearance.apply(this, color, textStyle)
        // 自绘描边文字。
        if (textStyle == ZLInputTextStyle.STROKE) {
            setTextColor(Color.TRANSPARENT)
            setHintTextColor(0x66FFFFFF)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        if (style == ZLInputTextStyle.STROKE) {
            layout?.let { lay ->
                ZLStrokeTextDrawer.draw(
                    canvas = canvas,
                    layout = lay,
                    strokeColor = baseColor,
                    strokeWidthPx = 4f * resources.displayMetrics.density,
                    horizontalPadding = totalPaddingLeft,
                    verticalPadding = totalPaddingTop,
                )
            }
        }
        super.onDraw(canvas)
    }
}
