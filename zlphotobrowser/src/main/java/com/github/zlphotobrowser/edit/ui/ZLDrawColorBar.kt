package com.github.zlphotobrowser.edit.ui

import android.content.Context
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.content.ContextCompat
import com.github.zlphotobrowser.R

/** 涂鸦二级条：橡皮|分隔|色点。 */
internal object ZLDrawColorBar {

    /** 填充工具条。 */
    fun bind(
        context: Context,
        row: LinearLayout,
        colors: List<Int>,
        density: Float,
        onEraser: () -> Unit,
        onColor: (Int) -> Unit,
    ): (selectedColor: Int, eraserSelected: Boolean) -> Unit {
        row.removeAllViews()
        val dp = { v: Int -> (v * density).toInt() }
        val eraser = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setImageResource(R.drawable.zl_eraser)
            scaleType = ImageView.ScaleType.FIT_CENTER
            setOnClickListener { onEraser() }
        }
        row.addView(eraser)
        row.addView(
            View(context).apply {
                layoutParams = LinearLayout.LayoutParams(dp(1), dp(24)).apply {
                    marginStart = dp(8)
                    marginEnd = dp(8)
                    gravity = Gravity.CENTER_VERTICAL
                }
                setBackgroundColor(0x66FFFFFF)
            },
        )
        val colorRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.MATCH_PARENT,
            )
        }
        row.addView(colorRow)
        val refreshColors = ZLColorDotBar.bind(context, colorRow, colors, density, onColor)
        return { selectedColor, eraserSelected ->
            val accent = ContextCompat.getColor(context, R.color.zl_edit_accent)
            eraser.imageTintList = if (eraserSelected) {
                android.content.res.ColorStateList.valueOf(accent)
            } else {
                null
            }
            refreshColors(if (eraserSelected) Int.MIN_VALUE else selectedColor)
        }
    }
}
