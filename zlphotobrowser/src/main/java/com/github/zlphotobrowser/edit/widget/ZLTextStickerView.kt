package com.github.zlphotobrowser.edit.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.util.TypedValue
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.appcompat.widget.AppCompatTextView

/** 可拖拽文字贴纸。 */
@SuppressLint("ClickableViewAccessibility")
class ZLTextStickerView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    fixedId: Long? = null,
) : FrameLayout(context, attrs) {
    val stickerId: Long = fixedId ?: System.nanoTime()

    private val label = object : AppCompatTextView(context) {
        override fun onDraw(canvas: Canvas) {
            if (currentStyle == ZLInputTextStyle.STROKE) {
                val layout = layout ?: return
                ZLStrokeTextDrawer.draw(
                    canvas = canvas,
                    layout = layout,
                    strokeColor = currentColor,
                    strokeWidthPx = 4f * resources.displayMetrics.density,
                    horizontalPadding = totalPaddingLeft,
                    verticalPadding = totalPaddingTop,
                )
            } else {
                super.onDraw(canvas)
            }
        }
    }.apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 32f)
        typeface = Typeface.DEFAULT_BOLD
        gravity = Gravity.CENTER
        includeFontPadding = false
        // 贴纸限宽。
        val pad = (20f * resources.displayMetrics.density).toInt()
        maxWidth = (resources.displayMetrics.widthPixels - pad).coerceAtLeast(1)
    }

    private var lastX = 0f
    private var lastY = 0f
    private var scaleFactor = 1f
    private var currentColor: Int = Color.WHITE
    private var currentStyle: ZLInputTextStyle = ZLInputTextStyle.NORMAL
    private var dragging = false

    /** 拖动开始（显示删除区）。 */
    var onDragStart: ((ZLTextStickerView) -> Unit)? = null

    /** 拖动中，参数为屏幕坐标。 */
    var onDragMove: ((ZLTextStickerView, Float, Float) -> Unit)? = null

    /** 提交贴纸位移。 */
    var onDragEnd: ((ZLTextStickerView, Float, Float) -> Unit)? = null

    /** 双击进入再编辑。 */
    var onEditRequest: ((ZLTextStickerView) -> Unit)? = null

    private val gestureDetector = GestureDetector(
        context,
        object : GestureDetector.SimpleOnGestureListener() {
            override fun onDoubleTap(e: MotionEvent): Boolean {
                onEditRequest?.invoke(this@ZLTextStickerView)
                return true
            }

            override fun onDown(e: MotionEvent): Boolean = true
        },
    )

    init {
        addView(
            label,
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply {
                gravity = Gravity.CENTER
            },
        )
        setOnTouchListener { v, event ->
            gestureDetector.onTouchEvent(event)
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    lastX = event.rawX
                    lastY = event.rawY
                    dragging = false
                    bringToFront()
                    // 禁止父级拦截拖拽。
                    v.parent?.requestDisallowInterceptTouchEvent(true)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - lastX
                    val dy = event.rawY - lastY
                    if (!dragging && (dx * dx + dy * dy) > touchSlopSq()) {
                        dragging = true
                        onDragStart?.invoke(this)
                    }
                    if (dragging) {
                        translationX += dx
                        translationY += dy
                        lastX = event.rawX
                        lastY = event.rawY
                        onDragMove?.invoke(this, event.rawX, event.rawY)
                    } else {
                        lastX = event.rawX
                        lastY = event.rawY
                    }
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.parent?.requestDisallowInterceptTouchEvent(false)
                    if (dragging) {
                        onDragEnd?.invoke(this, event.rawX, event.rawY)
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    /** 设置贴纸文案、颜色与样式。 */
    fun bind(text: String, color: Int, style: ZLInputTextStyle = ZLInputTextStyle.NORMAL) {
        currentColor = color
        currentStyle = style
        label.text = text
        if (style == ZLInputTextStyle.STROKE) {
            ZLTextAppearance.apply(label, color, style)
            label.setTextColor(Color.TRANSPARENT)
        } else {
            ZLTextAppearance.apply(label, color, style)
        }
        label.invalidate()
    }

    /** 贴纸文案。 */
    fun text(): String = label.text?.toString().orEmpty()

    /** 贴纸基色。 */
    fun color(): Int = currentColor

    /** 贴纸样式。 */
    fun style(): ZLInputTextStyle = currentStyle

    /** 导出贴纸状态。 */
    fun toState(parentWidth: Int, parentHeight: Int): ZLTextStickerState {
        val cx = (left + width / 2f + translationX) / parentWidth.coerceAtLeast(1)
        val cy = (top + height / 2f + translationY) / parentHeight.coerceAtLeast(1)
        return ZLTextStickerState(
            id = stickerId,
            text = text(),
            color = currentColor,
            style = currentStyle,
            centerXNorm = cx.coerceIn(0f, 1f),
            centerYNorm = cy.coerceIn(0f, 1f),
            scale = scaleFactor,
            rotation = rotation,
        )
    }

    /** 按状态定位到父容器。 */
    fun applyState(state: ZLTextStickerState, parentWidth: Int, parentHeight: Int) {
        bind(state.text, state.color, state.style)
        scaleFactor = state.scale
        scaleX = scaleFactor
        scaleY = scaleFactor
        rotation = state.rotation
        post {
            val pw = (parent as? ViewGroup)?.width?.takeIf { it > 0 } ?: parentWidth
            val ph = (parent as? ViewGroup)?.height?.takeIf { it > 0 } ?: parentHeight
            val targetX = state.centerXNorm * pw - width / 2f
            val targetY = state.centerYNorm * ph - height / 2f
            translationX = targetX - left
            translationY = targetY - top
        }
    }

    private fun touchSlopSq(): Float {
        val slop = android.view.ViewConfiguration.get(context).scaledTouchSlop
        return (slop * slop).toFloat()
    }
}
