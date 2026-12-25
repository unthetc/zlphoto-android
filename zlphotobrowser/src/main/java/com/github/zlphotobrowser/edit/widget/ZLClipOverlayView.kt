package com.github.zlphotobrowser.edit.widget

import android.animation.ValueAnimator
import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.os.Handler
import android.os.Looper
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** 裁剪遮罩。 */
class ZLClipOverlayView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    private val dimPaint = Paint().apply { color = 0x99000000.toInt() }
    private val framePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f * resources.displayMetrics.density
        color = Color.WHITE
    }
    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = resources.displayMetrics.density
        color = 0x66FFFFFF
    }

    private var bitmap: Bitmap? = null
    /** 预缩放底图缓存。 */
    private var scaledCache: Bitmap? = null
    private val imageRect = RectF()
    private val clipRect = RectF()
    private var forceSquare = false
    private var layoutReady = false
    /** 旋转后恢复裁剪框。 */
    private var restoreNorm: RectF? = null

    private var dragMode = DragMode.NONE
    private var lastX = 0f
    private var lastY = 0f
    private val handle = 28f * resources.displayMetrics.density
    private val minSize = 64f * resources.displayMetrics.density
    private val pad = 24f * resources.displayMetrics.density

    private val settleHandler = Handler(Looper.getMainLooper())
    private val settleDelayMs = 800L
    private val settleAnimMs = 250L
    private var settleAnimator: ValueAnimator? = null
    private var settling = false
    private val settleRunnable = Runnable { moveClipContentToCenter() }

    private enum class DragMode { NONE, MOVE, LEFT, RIGHT, TOP, BOTTOM, LT, RT, LB, RB }

    /** 设置待裁剪位图。 */
    fun setImage(bitmap: Bitmap?, forceSquare: Boolean, restoreNorm: RectF? = null) {
        this.bitmap = bitmap
        this.forceSquare = forceSquare
        this.restoreNorm = restoreNorm
        layoutReady = false
        cleanSettleTimer()
        cancelSettleAnim()
        recycleScaledCache()
        post { layoutClip() }
        invalidate()
    }

    /** 相对原图的裁剪矩形。 */
    fun clipRectInImage(): RectF? {
        val bmp = bitmap ?: return null
        if (imageRect.width() <= 0f || imageRect.height() <= 0f) return null
        val l = (clipRect.left - imageRect.left) / imageRect.width() * bmp.width
        val t = (clipRect.top - imageRect.top) / imageRect.height() * bmp.height
        val r = (clipRect.right - imageRect.left) / imageRect.width() * bmp.width
        val b = (clipRect.bottom - imageRect.top) / imageRect.height() * bmp.height
        return RectF(l, t, r, b)
    }

    /** 归一化裁剪矩形（0~1）。 */
    fun normalizedClipRect(): RectF? {
        val bmp = bitmap ?: return null
        val px = clipRectInImage() ?: return null
        return RectF(
            px.left / bmp.width,
            px.top / bmp.height,
            px.right / bmp.width,
            px.bottom / bmp.height,
        )
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        if (!layoutReady) {
            layoutClip()
        }
    }

    override fun onDetachedFromWindow() {
        cleanSettleTimer()
        cancelSettleAnim()
        recycleScaledCache()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        val cache = scaledCache
        if (cache != null && !cache.isRecycled && !settling) {
            val src = android.graphics.Rect(0, 0, cache.width, cache.height)
            canvas.drawBitmap(cache, src, imageRect, null)
        } else {
            val bmp = bitmap ?: return
            val src = android.graphics.Rect(0, 0, bmp.width, bmp.height)
            canvas.drawBitmap(bmp, src, imageRect, null)
        }
        canvas.save()
        canvas.clipOutRect(clipRect)
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), dimPaint)
        canvas.restore()
        canvas.drawRect(clipRect, framePaint)
        val gx1 = clipRect.left + clipRect.width() / 3f
        val gx2 = clipRect.left + clipRect.width() * 2f / 3f
        val gy1 = clipRect.top + clipRect.height() / 3f
        val gy2 = clipRect.top + clipRect.height() * 2f / 3f
        canvas.drawLine(gx1, clipRect.top, gx1, clipRect.bottom, gridPaint)
        canvas.drawLine(gx2, clipRect.top, gx2, clipRect.bottom, gridPaint)
        canvas.drawLine(clipRect.left, gy1, clipRect.right, gy1, gridPaint)
        canvas.drawLine(clipRect.left, gy2, clipRect.right, gy2, gridPaint)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (settling) return true
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                cleanSettleTimer()
                lastX = event.x
                lastY = event.y
                dragMode = hitTest(event.x, event.y)
                parent?.requestDisallowInterceptTouchEvent(dragMode != DragMode.NONE)
                return dragMode != DragMode.NONE
            }
            MotionEvent.ACTION_MOVE -> {
                if (dragMode == DragMode.NONE) return false
                val dx = event.x - lastX
                val dy = event.y - lastY
                lastX = event.x
                lastY = event.y
                applyDrag(dx, dy)
                invalidate()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                if (dragMode != DragMode.NONE) {
                    startSettleTimer()
                }
                dragMode = DragMode.NONE
                parent?.requestDisallowInterceptTouchEvent(false)
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    /** 取消待执行的贴合放大。 */
    private fun cleanSettleTimer() {
        settleHandler.removeCallbacks(settleRunnable)
    }

    /** 松手 0.8s 后贴合放大。 */
    private fun startSettleTimer() {
        cleanSettleTimer()
        settleHandler.postDelayed(settleRunnable, settleDelayMs)
    }

    /** 取消进行中的贴合动画。 */
    private fun cancelSettleAnim() {
        settleAnimator?.cancel()
        settleAnimator = null
        settling = false
    }

    /** 裁剪框贴合放大。 */
    private fun moveClipContentToCenter() {
        if (width == 0 || height == 0) return
        val maxL = pad
        val maxT = pad
        val maxR = width - pad
        val maxB = height - pad
        val maxW = (maxR - maxL).coerceAtLeast(1f)
        val maxH = (maxB - maxT).coerceAtLeast(1f)
        val clipW = clipRect.width()
        val clipH = clipRect.height()
        if (clipW < 1f || clipH < 1f) return
        val scale = min(maxW / clipW, maxH / clipH)
        if (scale < 1.01f) return

        val focusX = clipRect.centerX()
        val focusY = clipRect.centerY()
        val midX = (maxL + maxR) / 2f
        val midY = (maxT + maxB) / 2f
        val newClipW = clipW * scale
        val newClipH = clipH * scale
        val endClip = RectF(
            midX - newClipW / 2f,
            midY - newClipH / 2f,
            midX + newClipW / 2f,
            midY + newClipH / 2f,
        )
        val endImage = RectF(
            midX + (imageRect.left - focusX) * scale,
            midY + (imageRect.top - focusY) * scale,
            midX + (imageRect.right - focusX) * scale,
            midY + (imageRect.bottom - focusY) * scale,
        )
        val startClip = RectF(clipRect)
        val startImage = RectF(imageRect)
        cancelSettleAnim()
        settling = true
        settleAnimator = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = settleAnimMs
            interpolator = DecelerateInterpolator()
            addUpdateListener { anim ->
                val t = anim.animatedValue as Float
                lerpRect(startClip, endClip, t, clipRect)
                lerpRect(startImage, endImage, t, imageRect)
                invalidate()
            }
            doOnEnd {
                clipRect.set(endClip)
                imageRect.set(endImage)
                settling = false
                rebuildScaledCache()
                invalidate()
            }
            start()
        }
    }

    /** 矩形线性插值写入 out。 */
    private fun lerpRect(a: RectF, b: RectF, t: Float, out: RectF) {
        out.set(
            a.left + (b.left - a.left) * t,
            a.top + (b.top - a.top) * t,
            a.right + (b.right - a.right) * t,
            a.bottom + (b.bottom - a.bottom) * t,
        )
    }

    /** 首次布局裁剪框。 */
    private fun layoutClip() {
        val bmp = bitmap ?: return
        if (width == 0 || height == 0) return
        if (layoutReady) return
        val availW = (width - pad * 2f).coerceAtLeast(1f)
        val availH = (height - pad * 2f).coerceAtLeast(1f)
        val scale = min(availW / bmp.width, availH / bmp.height)
        val dw = bmp.width * scale
        val dh = bmp.height * scale
        val left = (width - dw) / 2f
        val top = (height - dh) / 2f
        imageRect.set(left, top, left + dw, top + dh)
        rebuildScaledCache()
        val norm = restoreNorm
        restoreNorm = null
        if (norm != null) {
            clipRect.set(
                imageRect.left + norm.left * imageRect.width(),
                imageRect.top + norm.top * imageRect.height(),
                imageRect.left + norm.right * imageRect.width(),
                imageRect.top + norm.bottom * imageRect.height(),
            )
        } else if (forceSquare) {
            val side = min(imageRect.width(), imageRect.height())
            val cx = imageRect.centerX()
            val cy = imageRect.centerY()
            clipRect.set(cx - side / 2f, cy - side / 2f, cx + side / 2f, cy + side / 2f)
        } else {
            clipRect.set(imageRect)
        }
        layoutReady = true
        invalidate()
    }

    /** 缓存显示底图。 */
    private fun rebuildScaledCache() {
        recycleScaledCache()
        val bmp = bitmap ?: return
        val w = imageRect.width().roundToInt().coerceAtLeast(1)
        val h = imageRect.height().roundToInt().coerceAtLeast(1)
        // 限制缓存边长。
        val maxEdge = max(width, height).coerceAtLeast(1) * 2
        val scale = min(1f, maxEdge / max(w, h).toFloat())
        val cw = (w * scale).roundToInt().coerceAtLeast(1)
        val ch = (h * scale).roundToInt().coerceAtLeast(1)
        scaledCache = Bitmap.createScaledBitmap(bmp, cw, ch, true)
    }

    private fun recycleScaledCache() {
        scaledCache?.takeIf { !it.isRecycled }?.recycle()
        scaledCache = null
    }

    private fun hitTest(x: Float, y: Float): DragMode {
        val expanded = RectF(
            clipRect.left - handle,
            clipRect.top - handle,
            clipRect.right + handle,
            clipRect.bottom + handle,
        )
        if (!expanded.contains(x, y)) return DragMode.NONE
        val nearL = kotlin.math.abs(x - clipRect.left) <= handle
        val nearR = kotlin.math.abs(x - clipRect.right) <= handle
        val nearT = kotlin.math.abs(y - clipRect.top) <= handle
        val nearB = kotlin.math.abs(y - clipRect.bottom) <= handle
        return when {
            nearL && nearT -> DragMode.LT
            nearR && nearT -> DragMode.RT
            nearL && nearB -> DragMode.LB
            nearR && nearB -> DragMode.RB
            nearL -> DragMode.LEFT
            nearR -> DragMode.RIGHT
            nearT -> DragMode.TOP
            nearB -> DragMode.BOTTOM
            clipRect.contains(x, y) -> DragMode.MOVE
            else -> DragMode.NONE
        }
    }

    /** 按模式应用增量。 */
    private fun applyDrag(dx: Float, dy: Float) {
        when (dragMode) {
            DragMode.MOVE -> moveBy(dx, dy)
            DragMode.LEFT -> resizeLeft(dx)
            DragMode.RIGHT -> resizeRight(dx)
            DragMode.TOP -> resizeTop(dy)
            DragMode.BOTTOM -> resizeBottom(dy)
            DragMode.LT -> resizeCornerLT(dx, dy)
            DragMode.RT -> resizeCornerRT(dx, dy)
            DragMode.LB -> resizeCornerLB(dx, dy)
            DragMode.RB -> resizeCornerRB(dx, dy)
            DragMode.NONE -> Unit
        }
    }

    /** 平移裁剪框。 */
    private fun moveBy(dx: Float, dy: Float) {
        var odx = dx
        var ody = dy
        if (clipRect.left + odx < imageRect.left) odx = imageRect.left - clipRect.left
        if (clipRect.right + odx > imageRect.right) odx = imageRect.right - clipRect.right
        if (clipRect.top + ody < imageRect.top) ody = imageRect.top - clipRect.top
        if (clipRect.bottom + ody > imageRect.bottom) ody = imageRect.bottom - clipRect.bottom
        if (odx != 0f || ody != 0f) clipRect.offset(odx, ody)
    }

    /** 拖左边：右边固定。 */
    private fun resizeLeft(dx: Float) {
        if (forceSquare) {
            val right = clipRect.right
            val maxSide = min(right - imageRect.left, imageRect.height())
            val side = (right - (clipRect.left + dx)).coerceIn(minSize, maxSide)
            placeSquareVertical(right - side, right, side, keepCenterY = clipRect.centerY())
        } else {
            clipRect.left = (clipRect.left + dx).coerceIn(imageRect.left, clipRect.right - minSize)
        }
    }

    /** 拖右边：左边固定。 */
    private fun resizeRight(dx: Float) {
        if (forceSquare) {
            val left = clipRect.left
            val maxSide = min(imageRect.right - left, imageRect.height())
            val side = (clipRect.width() + dx).coerceIn(minSize, maxSide)
            placeSquareVertical(left, left + side, side, keepCenterY = clipRect.centerY())
        } else {
            clipRect.right = (clipRect.right + dx).coerceIn(clipRect.left + minSize, imageRect.right)
        }
    }

    /** 拖顶边：底边固定。 */
    private fun resizeTop(dy: Float) {
        if (forceSquare) {
            val bottom = clipRect.bottom
            val maxSide = min(bottom - imageRect.top, imageRect.width())
            val side = (bottom - (clipRect.top + dy)).coerceIn(minSize, maxSide)
            val newTop = bottom - side
            placeSquareHorizontal(newTop, bottom, side, keepCenterX = clipRect.centerX())
        } else {
            clipRect.top = (clipRect.top + dy).coerceIn(imageRect.top, clipRect.bottom - minSize)
        }
    }

    /** 拖底边：顶边固定。 */
    private fun resizeBottom(dy: Float) {
        if (forceSquare) {
            val top = clipRect.top
            val maxSide = min(imageRect.bottom - top, imageRect.width())
            val side = (clipRect.height() + dy).coerceIn(minSize, maxSide)
            val newBottom = top + side
            placeSquareHorizontal(top, newBottom, side, keepCenterX = clipRect.centerX())
        } else {
            clipRect.bottom = (clipRect.bottom + dy).coerceIn(clipRect.top + minSize, imageRect.bottom)
        }
    }

    /** 左上角：右下固定。 */
    private fun resizeCornerLT(dx: Float, dy: Float) {
        if (forceSquare) {
            val right = clipRect.right
            val bottom = clipRect.bottom
            val maxSide = min(right - imageRect.left, bottom - imageRect.top)
            val side = max(
                right - (clipRect.left + dx),
                bottom - (clipRect.top + dy),
            ).coerceIn(minSize, maxSide)
            clipRect.set(right - side, bottom - side, right, bottom)
        } else {
            clipRect.left = (clipRect.left + dx).coerceIn(imageRect.left, clipRect.right - minSize)
            clipRect.top = (clipRect.top + dy).coerceIn(imageRect.top, clipRect.bottom - minSize)
        }
    }

    /** 右上角：左下固定。 */
    private fun resizeCornerRT(dx: Float, dy: Float) {
        if (forceSquare) {
            val left = clipRect.left
            val bottom = clipRect.bottom
            val maxSide = min(imageRect.right - left, bottom - imageRect.top)
            val side = max(
                (clipRect.right + dx) - left,
                bottom - (clipRect.top + dy),
            ).coerceIn(minSize, maxSide)
            clipRect.set(left, bottom - side, left + side, bottom)
        } else {
            clipRect.right = (clipRect.right + dx).coerceIn(clipRect.left + minSize, imageRect.right)
            clipRect.top = (clipRect.top + dy).coerceIn(imageRect.top, clipRect.bottom - minSize)
        }
    }

    /** 左下角：右上固定。 */
    private fun resizeCornerLB(dx: Float, dy: Float) {
        if (forceSquare) {
            val right = clipRect.right
            val top = clipRect.top
            val maxSide = min(right - imageRect.left, imageRect.bottom - top)
            val side = max(
                right - (clipRect.left + dx),
                (clipRect.bottom + dy) - top,
            ).coerceIn(minSize, maxSide)
            clipRect.set(right - side, top, right, top + side)
        } else {
            clipRect.left = (clipRect.left + dx).coerceIn(imageRect.left, clipRect.right - minSize)
            clipRect.bottom = (clipRect.bottom + dy).coerceIn(clipRect.top + minSize, imageRect.bottom)
        }
    }

    /** 右下角：左上固定。 */
    private fun resizeCornerRB(dx: Float, dy: Float) {
        if (forceSquare) {
            val left = clipRect.left
            val top = clipRect.top
            val maxSide = min(imageRect.right - left, imageRect.bottom - top)
            val side = max(
                (clipRect.right + dx) - left,
                (clipRect.bottom + dy) - top,
            ).coerceIn(minSize, maxSide)
            clipRect.set(left, top, left + side, top + side)
        } else {
            clipRect.right = (clipRect.right + dx).coerceIn(clipRect.left + minSize, imageRect.right)
            clipRect.bottom = (clipRect.bottom + dy).coerceIn(clipRect.top + minSize, imageRect.bottom)
        }
    }

    /** 按左右边放置正方形。 */
    private fun placeSquareVertical(left: Float, right: Float, side: Float, keepCenterY: Float) {
        var top = keepCenterY - side / 2f
        var bottom = top + side
        if (top < imageRect.top) {
            top = imageRect.top
            bottom = top + side
        }
        if (bottom > imageRect.bottom) {
            bottom = imageRect.bottom
            top = bottom - side
        }
        clipRect.set(left, top, right, bottom)
    }

    /** 按上下边放置正方形。 */
    private fun placeSquareHorizontal(top: Float, bottom: Float, side: Float, keepCenterX: Float) {
        var left = keepCenterX - side / 2f
        var right = left + side
        if (left < imageRect.left) {
            left = imageRect.left
            right = left + side
        }
        if (right > imageRect.right) {
            right = imageRect.right
            left = right - side
        }
        clipRect.set(left, top, right, bottom)
    }
}

/** ValueAnimator 结束时回调。 */
private fun ValueAnimator.doOnEnd(block: () -> Unit) {
    addListener(object : android.animation.AnimatorListenerAdapter() {
        override fun onAnimationEnd(animation: android.animation.Animator) {
            block()
        }
    })
}
