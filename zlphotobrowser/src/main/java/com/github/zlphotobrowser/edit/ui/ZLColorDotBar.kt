package com.github.zlphotobrowser.edit.ui

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout

/** 横向色点条。 */
internal object ZLColorDotBar {

    /** 填充色点。 */
    fun bind(
        context: Context,
        row: LinearLayout,
        colors: List<Int>,
        density: Float,
        onColor: (Int) -> Unit,
    ): (selectedColor: Int) -> Unit {
        row.removeAllViews()
        val dp = { v: Int -> (v * density).toInt() }
        val dots = ArrayList<FrameLayout>(colors.size)
        for (color in colors) {
            val dot = colorDot(context, color, dp)
            dot.setOnClickListener { onColor(color) }
            dots.add(dot)
            row.addView(dot)
        }
        return { selectedColor ->
            for (i in colors.indices) {
                applyDotSelected(dots[i], colors[i] == selectedColor, dp)
            }
        }
    }

    /** 色点：白底环 + 内色圆。 */
    private fun colorDot(context: Context, color: Int, dp: (Int) -> Int): FrameLayout {
        val size = dp(36)
        return FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(size, size).apply {
                marginEnd = dp(2)
                gravity = Gravity.CENTER_VERTICAL
            }
            val ring = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER)
                background = oval(Color.WHITE)
            }
            val fill = View(context).apply {
                layoutParams = FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER)
                background = oval(color)
                tag = "fill"
            }
            addView(ring)
            addView(fill)
        }
    }

    /** 选中白环 28，未选 24。 */
    private fun applyDotSelected(dot: FrameLayout, selected: Boolean, dp: (Int) -> Int) {
        val ring = dot.getChildAt(0) ?: return
        val ringSize = if (selected) dp(28) else dp(24)
        ring.layoutParams = FrameLayout.LayoutParams(ringSize, ringSize, Gravity.CENTER)
        ring.requestLayout()
    }

    private fun oval(color: Int): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(color)
        }
}
