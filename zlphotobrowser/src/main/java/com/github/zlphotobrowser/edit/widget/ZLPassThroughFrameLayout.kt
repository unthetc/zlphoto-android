package com.github.zlphotobrowser.edit.widget

import android.content.Context
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout

/** 空白透传触摸到下层画布。 */
class ZLPassThroughFrameLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : FrameLayout(context, attrs) {
    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean = false

    override fun onTouchEvent(event: MotionEvent): Boolean = false

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        val x = ev.x
        val y = ev.y
        for (i in childCount - 1 downTo 0) {
            val child = getChildAt(i)
            if (child.visibility != View.VISIBLE || !child.isEnabled) continue
            if (!childCanReceiveTouch(child)) continue
            if (x < child.left || x >= child.right || y < child.top || y >= child.bottom) continue
            val ox = ev.x
            val oy = ev.y
            ev.setLocation(ox - child.left, oy - child.top)
            val handled = child.dispatchTouchEvent(ev)
            ev.setLocation(ox, oy)
            if (handled) return true
        }
        return false
    }

    /** 装饰性叶子不接触摸。 */
    private fun childCanReceiveTouch(child: View): Boolean {
        if (child is ViewGroup) return true
        return child.isClickable || child.isLongClickable || child.hasOnClickListeners()
    }
}
