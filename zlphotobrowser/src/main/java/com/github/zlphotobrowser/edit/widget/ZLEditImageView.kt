package com.github.zlphotobrowser.edit.widget

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import com.github.zlphotobrowser.edit.filter.ZLFilter
import com.github.zlphotobrowser.edit.model.ZLAdjustStatus
import com.github.zlphotobrowser.edit.path.DrawPath
import com.github.zlphotobrowser.edit.path.MosaicPath
import com.github.zlphotobrowser.edit.util.ColorMatrixHelper
import kotlin.math.min

/** 编辑画布。 */
class ZLEditImageView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
) : View(context, attrs) {
    enum class TouchMode { NONE, DRAW, ERASER, MOSAIC }

    private val bitmapPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val pathPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val imageMatrix = Matrix()
    private val inverseMatrix = Matrix()
    private val displayRect = RectF()

    private var baseBitmap: Bitmap? = null
    private var filteredBitmap: Bitmap? = null
    private var mosaicBitmap: Bitmap? = null
    private var mosaicLayerCache: Bitmap? = null

    private val drawPaths = mutableListOf<DrawPath>()
    private val mosaicPaths = mutableListOf<MosaicPath>()
    private var currentDraw: DrawPath? = null
    private var currentMosaic: MosaicPath? = null
    private var eraserRemoved: MutableList<DrawPath>? = null

    var touchMode: TouchMode = TouchMode.NONE
    var drawColor: Int = 0xFFF95051.toInt()
    var drawStrokeDp: Float = 6f
    var mosaicStrokeDp: Float = 28f
    var currentFilter: ZLFilter = ZLFilter.NORMAL
        private set
    var currentAdjust: ZLAdjustStatus = ZLAdjustStatus()
        private set

    var onDrawPathFinished: ((DrawPath) -> Unit)? = null
    var onEraserFinished: ((List<DrawPath>) -> Unit)? = null
    var onMosaicPathFinished: ((MosaicPath) -> Unit)? = null

    /** 设置底图并重建派生缓存。 */
    fun setBaseBitmap(bitmap: Bitmap?) {
        recycleDerived()
        baseBitmap = bitmap
        rebuildFiltered()
        invalidate()
        requestLayout()
    }

    /** 裁剪后底图。 */
    fun baseBitmap(): Bitmap? = baseBitmap

    /** 涂鸦路径列表。 */
    fun drawPaths(): MutableList<DrawPath> = drawPaths

    /** 马赛克路径列表。 */
    fun mosaicPaths(): MutableList<MosaicPath> = mosaicPaths

    /** 设置马赛克底图。 */
    fun setMosaicBitmap(bitmap: Bitmap?) {
        mosaicBitmap?.takeIf { it !== bitmap && !it.isRecycled }?.recycle()
        mosaicBitmap = bitmap
        mosaicLayerCache?.recycle()
        mosaicLayerCache = null
        invalidate()
    }

    /** 应用滤镜并刷新。 */
    fun applyFilter(filter: ZLFilter) {
        currentFilter = filter
        rebuildFiltered()
        invalidate()
    }

    /** 应用调色并刷新。 */
    fun applyAdjust(status: ZLAdjustStatus) {
        currentAdjust = status
        invalidate()
    }

    /** 合成可见效果。 */
    fun composeBitmap(): Bitmap? {
        val base = baseBitmap ?: return null
        val out = Bitmap.createBitmap(base.width, base.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        drawContent(canvas, base.width.toFloat(), base.height.toFloat())
        return out
    }

    /** 清除全部路径。 */
    fun clearPaths() {
        drawPaths.clear()
        mosaicPaths.clear()
        currentDraw = null
        currentMosaic = null
        invalidateMosaicCache()
        invalidate()
    }

    /** 外部改动马赛克路径后刷新缓存。 */
    fun invalidateMosaicCache() {
        mosaicLayerCache?.recycle()
        mosaicLayerCache = null
        invalidate()
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val bmp = baseBitmap
        if (bmp == null) {
            super.onMeasure(widthMeasureSpec, heightMeasureSpec)
            return
        }
        val maxW = MeasureSpec.getSize(widthMeasureSpec)
        val maxH = MeasureSpec.getSize(heightMeasureSpec)
        val scale = min(maxW / bmp.width.toFloat(), maxH / bmp.height.toFloat())
        setMeasuredDimension((bmp.width * scale).toInt(), (bmp.height * scale).toInt())
    }

    override fun onDraw(canvas: Canvas) {
        val bmp = baseBitmap ?: return
        updateMatrix(bmp.width, bmp.height, width, height)
        canvas.save()
        canvas.concat(imageMatrix)
        drawContent(canvas, bmp.width.toFloat(), bmp.height.toFloat())
        canvas.restore()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (touchMode == TouchMode.NONE) return false
        val bmp = baseBitmap ?: return false
        val pts = floatArrayOf(event.x, event.y)
        inverseMatrix.mapPoints(pts)
        val ix = pts[0].coerceIn(0f, bmp.width.toFloat())
        val iy = pts[1].coerceIn(0f, bmp.height.toFloat())
        val density = resources.displayMetrics.density
        when (touchMode) {
            TouchMode.DRAW -> handleDraw(event.actionMasked, ix, iy, density * drawStrokeDp, bmp)
            TouchMode.ERASER -> handleEraser(event.actionMasked, ix, iy, density * drawStrokeDp * 2)
            TouchMode.MOSAIC -> handleMosaic(event.actionMasked, ix, iy, density * mosaicStrokeDp, bmp)
            TouchMode.NONE -> return false
        }
        return true
    }

    private fun handleDraw(action: Int, x: Float, y: Float, stroke: Float, bmp: Bitmap) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                currentDraw = DrawPath(drawColor, stroke, x, y, bmp.width, bmp.height)
            }
            MotionEvent.ACTION_MOVE -> {
                currentDraw?.addPoint(x, y)
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val path = currentDraw ?: return
                path.finish()
                drawPaths.add(path)
                currentDraw = null
                onDrawPathFinished?.invoke(path)
                invalidate()
            }
        }
    }

    private fun handleEraser(action: Int, x: Float, y: Float, radius: Float) {
        when (action) {
            MotionEvent.ACTION_DOWN -> eraserRemoved = mutableListOf()
            MotionEvent.ACTION_MOVE, MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val bag = eraserRemoved ?: return
                val hit = drawPaths.filter { it.hitTest(x, y, radius) }
                if (hit.isNotEmpty()) {
                    drawPaths.removeAll(hit.toSet())
                    bag.addAll(hit)
                    invalidate()
                }
                if (action == MotionEvent.ACTION_UP || action == MotionEvent.ACTION_CANCEL) {
                    if (bag.isNotEmpty()) onEraserFinished?.invoke(bag.toList())
                    eraserRemoved = null
                }
            }
        }
    }

    private fun handleMosaic(action: Int, x: Float, y: Float, stroke: Float, bmp: Bitmap) {
        when (action) {
            MotionEvent.ACTION_DOWN -> {
                currentMosaic = MosaicPath(stroke, x, y, bmp.width, bmp.height)
                mosaicLayerCache?.recycle()
                mosaicLayerCache = null
            }
            MotionEvent.ACTION_MOVE -> {
                currentMosaic?.addPoint(x, y)
                mosaicLayerCache?.recycle()
                mosaicLayerCache = null
                invalidate()
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                val path = currentMosaic ?: return
                path.finish()
                mosaicPaths.add(path)
                currentMosaic = null
                mosaicLayerCache?.recycle()
                mosaicLayerCache = null
                onMosaicPathFinished?.invoke(path)
                invalidate()
            }
        }
    }

    private fun drawContent(canvas: Canvas, w: Float, h: Float) {
        val filtered = filteredBitmap ?: baseBitmap ?: return
        bitmapPaint.colorFilter = if (currentAdjust.isIdentity()) {
            null
        } else {
            ColorMatrixColorFilter(ColorMatrixHelper.fromAdjust(currentAdjust))
        }
        canvas.drawBitmap(filtered, 0f, 0f, bitmapPaint)
        bitmapPaint.colorFilter = null
        drawMosaicLayer(canvas, w.toInt(), h.toInt())
        for (p in drawPaths) p.draw(canvas, pathPaint)
        currentDraw?.draw(canvas, pathPaint)
    }

    private fun drawMosaicLayer(canvas: Canvas, w: Int, h: Int) {
        val mosaic = mosaicBitmap ?: return
        val allPaths = mosaicPaths.toMutableList()
        currentMosaic?.let { allPaths.add(it) }
        if (allPaths.isEmpty()) return
        var layer = mosaicLayerCache
        if (layer == null || layer.isRecycled || layer.width != w || layer.height != h) {
            layer?.recycle()
            layer = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val lc = Canvas(layer)
            val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            val mc = Canvas(mask)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            for (p in allPaths) p.drawStroke(mc, paint)
            lc.drawBitmap(mosaic, 0f, 0f, null)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
            lc.drawBitmap(mask, 0f, 0f, paint)
            paint.xfermode = null
            mask.recycle()
            mosaicLayerCache = layer
        }
        canvas.drawBitmap(layer, 0f, 0f, null)
    }

    private fun rebuildFiltered() {
        val base = baseBitmap ?: return
        val old = filteredBitmap
        filteredBitmap = if (currentFilter.isNormal()) {
            base
        } else {
            currentFilter.apply(base)
        }
        if (old != null && old !== base && old !== filteredBitmap && !old.isRecycled) {
            old.recycle()
        }
        mosaicLayerCache?.recycle()
        mosaicLayerCache = null
    }

    private fun updateMatrix(bw: Int, bh: Int, vw: Int, vh: Int) {
        displayRect.set(0f, 0f, vw.toFloat(), vh.toFloat())
        val src = RectF(0f, 0f, bw.toFloat(), bh.toFloat())
        imageMatrix.setRectToRect(src, displayRect, Matrix.ScaleToFit.CENTER)
        imageMatrix.invert(inverseMatrix)
    }

    private fun recycleDerived() {
        filteredBitmap?.takeIf { it !== baseBitmap && !it.isRecycled }?.recycle()
        filteredBitmap = null
        mosaicBitmap?.takeIf { !it.isRecycled }?.recycle()
        mosaicBitmap = null
        mosaicLayerCache?.recycle()
        mosaicLayerCache = null
        drawPaths.clear()
        mosaicPaths.clear()
    }

    /** 释放派生位图。 */
    fun releaseBitmaps() {
        filteredBitmap?.takeIf { it !== baseBitmap && !it.isRecycled }?.recycle()
        filteredBitmap = null
        mosaicBitmap?.takeIf { !it.isRecycled }?.recycle()
        mosaicBitmap = null
        mosaicLayerCache?.recycle()
        mosaicLayerCache = null
        baseBitmap = null
    }

    override fun onDetachedFromWindow() {
        super.onDetachedFromWindow()
        releaseBitmaps()
    }
}
