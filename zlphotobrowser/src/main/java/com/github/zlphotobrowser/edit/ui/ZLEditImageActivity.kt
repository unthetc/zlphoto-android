package com.github.zlphotobrowser.edit.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.config.ZLEditImageConfiguration
import com.github.zlphotobrowser.databinding.ZlEditActivityEditImageBinding
import com.github.zlphotobrowser.edit.editor.ZLEditorAction
import com.github.zlphotobrowser.edit.editor.ZLEditorManager
import com.github.zlphotobrowser.edit.editor.ZLEditorManagerListener
import com.github.zlphotobrowser.edit.filter.ZLFilter
import com.github.zlphotobrowser.edit.model.ZLAdjustStatus
import com.github.zlphotobrowser.edit.model.ZLClipStatus
import com.github.zlphotobrowser.edit.util.BitmapSampler
import com.github.zlphotobrowser.edit.util.EditExportHelper
import com.github.zlphotobrowser.edit.util.PixelateHelper
import com.github.zlphotobrowser.edit.widget.ZLEditImageView
import com.github.zlphotobrowser.edit.widget.ZLInputTextStyle
import com.github.zlphotobrowser.edit.widget.ZLTextStickerState
import com.github.zlphotobrowser.edit.widget.ZLTextStickerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 图片编辑壳。 */
class ZLEditImageActivity : AppCompatActivity(), ZLEditorManagerListener {
    private lateinit var binding: ZlEditActivityEditImageBinding
    private val editorManager = ZLEditorManager()
    private var config: ZLEditImageConfiguration = ZLEditImageConfiguration.default()
    private var originalBitmap: Bitmap? = null
    private var workingBitmap: Bitmap? = null
    private var selectedTool: ZLEditImageConfiguration.EditTool? = null
    private var clipStatus = ZLClipStatus()
    private var pendingAdjust = ZLAdjustStatus()
    private var currentDrawColor: Int = Color.rgb(249, 80, 81)
    private var drawBarRefresh: ((Int, Boolean) -> Unit)? = null
    private val stickers = mutableListOf<ZLTextStickerView>()
    private val filters = ZLFilter.defaults()
    private var filterThumbs: Map<String, Bitmap> = emptyMap()
    private var filterPrepToken = 0
    private var editingStickerId: Long? = null
    private var dragStartState: ZLTextStickerState? = null
    private var chromeHiddenForDrag = false

    private val clipLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != Activity.RESULT_OK) {
            // 头像直开裁剪。
            if (config.shouldOpenClipDirectly()) finish()
            return@registerForActivityResult
        }
        val data = result.data ?: return@registerForActivityResult
        val uri = data.getParcelableExtra<Uri>(ZLClipImageActivity.EXTRA_RESULT_URI)
            ?: return@registerForActivityResult
        if (config.shouldOpenClipDirectly()) {
            setResult(
                Activity.RESULT_OK,
                Intent().apply {
                    putExtra(EXTRA_RESULT_URI, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
            )
            finish()
            return@registerForActivityResult
        }
        val old = clipStatus
        val left = data.getFloatExtra(ZLClipImageActivity.EXTRA_CLIP_LEFT, 0f)
        val top = data.getFloatExtra(ZLClipImageActivity.EXTRA_CLIP_TOP, 0f)
        val right = data.getFloatExtra(ZLClipImageActivity.EXTRA_CLIP_RIGHT, 1f)
        val bottom = data.getFloatExtra(ZLClipImageActivity.EXTRA_CLIP_BOTTOM, 1f)
        val newStatus = ZLClipStatus(RectF(left, top, right, bottom))
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                BitmapSampler.decode(this@ZLEditImageActivity, uri)
            } ?: return@launch
            applyClippedBitmap(bmp, old, newStatus, storeAction = true)
        }
    }

    private val textLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val editId = editingStickerId
        editingStickerId = null
        if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
        val data = result.data ?: return@registerForActivityResult
        val text = data.getStringExtra(ZLInputTextActivity.EXTRA_TEXT).orEmpty()
        val color = data.getIntExtra(ZLInputTextActivity.EXTRA_COLOR, Color.WHITE)
        val style = ZLInputTextStyle.fromName(data.getStringExtra(ZLInputTextActivity.EXTRA_STYLE))
        if (editId != null) {
            updateSticker(editId, text, color, style)
        } else if (text.isNotBlank()) {
            addSticker(text, color, style)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        binding = ZlEditActivityEditImageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyEditChromeInsets()
        // 贴纸拖出图边时不被裁切
        binding.canvasContainer.clipChildren = false
        binding.imageStage.clipChildren = false
        binding.stickerContainer.clipChildren = false
        (binding.canvasContainer.parent as? ViewGroup)?.clipChildren = false
        // 删除区圆角裁切
        binding.ashbinView.outlineProvider = ViewOutlineProvider.BACKGROUND
        binding.ashbinView.clipToOutline = true
        // 贴纸层与底图同尺寸。
        binding.editImageView.addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
            syncStickerContainerSize(v.width, v.height)
        }
        editorManager.listener = this
        config = resolveConfig()
        currentDrawColor = config.defaultDrawColor
        bindChrome()
        buildToolBar()
        loadImage()
    }

    /** 贴纸容器尺寸。 */
    private fun syncStickerContainerSize(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        val sc = binding.stickerContainer
        val lp = sc.layoutParams as? FrameLayout.LayoutParams
        if (lp != null && lp.width == w && lp.height == h) return
        sc.layoutParams = FrameLayout.LayoutParams(w, h).apply {
            gravity = android.view.Gravity.CENTER
        }
    }

    /** 仅给顶/底浮层垫安全区。 */
    private fun applyEditChromeInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.editRoot) { _, insets ->
            val sys = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            binding.topChrome.updatePadding(top = sys.top)
            binding.bottomChrome.updatePadding(bottom = sys.bottom)
            // 删除区底边距。
            binding.ashbinView.updateLayoutParams<ViewGroup.MarginLayoutParams> {
                bottomMargin = dp(40)
            }
            insets
        }
        ViewCompat.requestApplyInsets(binding.editRoot)
    }

    /** 解析编辑配置。 */
    private fun resolveConfig(): ZLEditImageConfiguration {
        val force = intent.getBooleanExtra(EXTRA_FORCE_SQUARE, false)
        @Suppress("DEPRECATION")
        val parcel = intent.getSerializableExtra(EXTRA_CONFIG) as? ZLEditImageConfiguration
        return (parcel ?: ZLEditImageConfiguration.default()).copy(
            forceSquareClip = force || (parcel?.forceSquareClip == true),
        )
    }

    /** 绑顶栏与画布回调。 */
    private fun bindChrome() {
        binding.btnCancel.setOnClickListener { finish() }
        binding.btnDone.setOnClickListener { exportResult() }
        binding.btnUndo.setOnClickListener { editorManager.undo() }
        binding.btnRedo.setOnClickListener { editorManager.redo() }
        binding.btnUndo.isEnabled = false
        binding.btnRedo.isEnabled = false
        binding.editImageView.onDrawPathFinished = { path ->
            editorManager.storeAction(ZLEditorAction.Draw(path))
        }
        binding.editImageView.onEraserFinished = { removed ->
            if (removed.isNotEmpty()) editorManager.storeAction(ZLEditorAction.Eraser(removed))
        }
        binding.editImageView.onMosaicPathFinished = { path ->
            editorManager.storeAction(ZLEditorAction.Mosaic(path))
        }
    }

    /** 采样解码输入图。 */
    private fun loadImage() {
        val uri = intent.getParcelableExtra<Uri>(EXTRA_URI)
        if (uri == null) {
            finish()
            return
        }
        // 直开裁剪。
        if (config.shouldOpenClipDirectly()) {
            openClipDirect(uri)
            return
        }
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) {
                BitmapSampler.decode(this@ZLEditImageActivity, uri)
            }
            if (bmp == null) {
                Toast.makeText(this@ZLEditImageActivity, R.string.zl_edit_load_failed, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            originalBitmap = bmp
            workingBitmap = bmp
            binding.editImageView.setBaseBitmap(bmp)
            prepareMosaicAndFilters(bmp)
        }
    }

    /** 直开裁剪页。 */
    private fun openClipDirect(uri: Uri) {
        clipLauncher.launch(
            Intent(this, ZLClipImageActivity::class.java).apply {
                putExtra(ZLClipImageActivity.EXTRA_URI, uri)
                putExtra(ZLClipImageActivity.EXTRA_FORCE_SQUARE, config.forceSquareClip)
            },
        )
    }

    /** 生成马赛克底图与滤镜缩略。 */
    private fun prepareMosaicAndFilters(bmp: Bitmap) {
        val token = ++filterPrepToken
        lifecycleScope.launch {
            val mosaic = withContext(Dispatchers.IO) { PixelateHelper.pixelate(bmp) }
            if (token != filterPrepToken) {
                mosaic.recycle()
                return@launch
            }
            binding.editImageView.setMosaicBitmap(mosaic)
            val thumbs = withContext(Dispatchers.Default) {
                val thumbSrc = BitmapSampler.thumbnail(bmp, 96)
                try {
                    filters.associate { f ->
                        f.id to if (f.isNormal()) {
                            thumbSrc.copy(Bitmap.Config.ARGB_8888, false)
                        } else {
                            f.apply(thumbSrc)
                        }
                    }
                } finally {
                    if (!thumbSrc.isRecycled) thumbSrc.recycle()
                }
            }
            if (token != filterPrepToken) {
                thumbs.values.forEach { if (!it.isRecycled) it.recycle() }
                return@launch
            }
            recycleFilterThumbs()
            filterThumbs = thumbs
            if (selectedTool == ZLEditImageConfiguration.EditTool.FILTER) {
                showFilterBar()
            }
        }
    }

    /** 回收滤镜条缩略图缓存。 */
    private fun recycleFilterThumbs() {
        filterThumbs.values.forEach { if (!it.isRecycled) it.recycle() }
        filterThumbs = emptyMap()
    }

    /** 挂载底栏工具。 */
    private fun buildToolBar() {
        val bar = binding.toolBar
        bar.removeAllViews()
        val tools = listOf(
            ZLEditImageConfiguration.EditTool.DRAW,
            ZLEditImageConfiguration.EditTool.CLIP,
            ZLEditImageConfiguration.EditTool.TEXT,
            ZLEditImageConfiguration.EditTool.MOSAIC,
            ZLEditImageConfiguration.EditTool.FILTER,
            ZLEditImageConfiguration.EditTool.ADJUST,
        )
        for (tool in tools) {
            if (tool !in config.tools) continue
            bar.addView(
                ImageView(this).apply {
                    // 紧凑触控格 ~24dp
                    layoutParams = LinearLayout.LayoutParams(dp(36), dp(40)).apply {
                        marginEnd = dp(2)
                    }
                    setPadding(dp(6), dp(8), dp(6), dp(8))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                    tag = tool
                    setOnClickListener { selectTool(tool) }
                },
            )
        }
        highlightTools()
    }

    /** 工具未选中/选中态资源。 */
    private fun toolIconPair(tool: ZLEditImageConfiguration.EditTool): Pair<Int, Int?> {
        return when (tool) {
            ZLEditImageConfiguration.EditTool.DRAW ->
                R.drawable.zl_draw_line to R.drawable.zl_draw_line_selected
            ZLEditImageConfiguration.EditTool.CLIP ->
                R.drawable.zl_clip to null
            ZLEditImageConfiguration.EditTool.TEXT ->
                R.drawable.zl_text_sticker to null
            ZLEditImageConfiguration.EditTool.MOSAIC ->
                R.drawable.zl_mosaic to R.drawable.zl_mosaic_selected
            ZLEditImageConfiguration.EditTool.FILTER ->
                R.drawable.zl_filter to R.drawable.zl_filter_selected
            ZLEditImageConfiguration.EditTool.ADJUST ->
                R.drawable.zl_adjust to R.drawable.zl_adjust_selected
        }
    }

    /** 切换编辑工具并展示对应二级条。 */
    private fun selectTool(tool: ZLEditImageConfiguration.EditTool) {
        if (tool == ZLEditImageConfiguration.EditTool.CLIP) {
            openClip()
            return
        }
        if (tool == ZLEditImageConfiguration.EditTool.TEXT) {
            openTextEditor(null)
            return
        }
        selectedTool = tool
        highlightTools()
        when (tool) {
            ZLEditImageConfiguration.EditTool.DRAW -> showDrawBar()
            ZLEditImageConfiguration.EditTool.MOSAIC -> {
                binding.editImageView.touchMode = ZLEditImageView.TouchMode.MOSAIC
                hideSecondary()
            }
            ZLEditImageConfiguration.EditTool.FILTER -> showFilterBar()
            ZLEditImageConfiguration.EditTool.ADJUST -> showAdjustBar()
            else -> hideSecondary()
        }
    }

    /** 隐藏二级面板。 */
    private fun hideSecondary() {
        binding.secondaryBar.isVisible = false
        binding.secondaryScroll.isVisible = false
        binding.adjustPanel.isVisible = false
        drawBarRefresh = null
    }

    /** 显示横向滚动二级条。 */
    private fun showSecondaryScroll() {
        binding.secondaryBar.isVisible = true
        binding.secondaryScroll.isVisible = true
        binding.adjustPanel.isVisible = false
    }

    /** 切换工具选中态。 */
    private fun highlightTools() {
        val accent = config.accentColor
        for (i in 0 until binding.toolBar.childCount) {
            val child = binding.toolBar.getChildAt(i) as? ImageView ?: continue
            val tool = child.tag as? ZLEditImageConfiguration.EditTool ?: continue
            val (normal, selectedRes) = toolIconPair(tool)
            val on = tool == selectedTool
            if (on && selectedRes != null) {
                child.setImageResource(selectedRes)
                child.imageTintList = null
            } else {
                child.setImageResource(normal)
                child.imageTintList = if (on) {
                    android.content.res.ColorStateList.valueOf(accent)
                } else {
                    null
                }
            }
        }
    }

    /** 涂鸦工具条。 */
    private fun showDrawBar() {
        binding.editImageView.touchMode = ZLEditImageView.TouchMode.DRAW
        binding.editImageView.drawColor = currentDrawColor
        val refresh = ZLDrawColorBar.bind(
            context = this,
            row = binding.secondaryContent,
            colors = config.defaultColors,
            density = resources.displayMetrics.density,
            onEraser = {
                binding.editImageView.touchMode = ZLEditImageView.TouchMode.ERASER
                drawBarRefresh?.invoke(currentDrawColor, true)
            },
            onColor = { color ->
                currentDrawColor = color
                binding.editImageView.touchMode = ZLEditImageView.TouchMode.DRAW
                binding.editImageView.drawColor = color
                drawBarRefresh?.invoke(color, false)
            },
        )
        drawBarRefresh = refresh
        refresh(currentDrawColor, binding.editImageView.touchMode == ZLEditImageView.TouchMode.ERASER)
        showSecondaryScroll()
    }

    /** 滤镜横向条。 */
    private fun showFilterBar() {
        binding.editImageView.touchMode = ZLEditImageView.TouchMode.NONE
        val row = binding.secondaryContent
        row.removeAllViews()
        val currentId = binding.editImageView.currentFilter.id
        val accent = config.accentColor
        for (filter in filters) {
            row.addView(buildFilterItem(filter, filter.id == currentId, accent))
        }
        showSecondaryScroll()
    }

    /** 单个滤镜缩略项。 */
    private fun buildFilterItem(filter: ZLFilter, selected: Boolean, accent: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(dp(64), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = dp(8)
            }
            addView(
                ImageView(this@ZLEditImageActivity).apply {
                    layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                    }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    filterThumbs[filter.id]?.let { setImageBitmap(it) }
                    background = GradientDrawable().apply {
                        setStroke(dp(2), if (selected) accent else Color.TRANSPARENT)
                        cornerRadius = dp(4).toFloat()
                    }
                },
            )
            addView(
                TextView(this@ZLEditImageActivity).apply {
                    text = filterDisplayName(filter)
                    setTextColor(if (selected) accent else Color.WHITE)
                    textSize = 11f
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    maxLines = 1
                    ellipsize = android.text.TextUtils.TruncateAt.END
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                    ).apply {
                        topMargin = dp(4)
                    }
                },
            )
            setOnClickListener {
                val old = binding.editImageView.currentFilter
                if (old.id == filter.id) return@setOnClickListener
                binding.editImageView.applyFilter(filter)
                editorManager.storeAction(ZLEditorAction.Filter(old, filter))
                showFilterBar()
            }
        }
    }

    /** 调色滑杆。 */
    private fun showAdjustBar() {
        binding.editImageView.touchMode = ZLEditImageView.TouchMode.NONE
        pendingAdjust = binding.editImageView.currentAdjust
        val row = binding.adjustPanel
        row.removeAllViews()
        addAdjustSlider(row, getString(R.string.zl_edit_brightness), pendingAdjust.brightness) {
            pendingAdjust = pendingAdjust.copy(brightness = it)
            binding.editImageView.applyAdjust(pendingAdjust)
        }
        addAdjustSlider(row, getString(R.string.zl_edit_contrast), pendingAdjust.contrast) {
            pendingAdjust = pendingAdjust.copy(contrast = it)
            binding.editImageView.applyAdjust(pendingAdjust)
        }
        addAdjustSlider(row, getString(R.string.zl_edit_saturation), pendingAdjust.saturation) {
            pendingAdjust = pendingAdjust.copy(saturation = it)
            binding.editImageView.applyAdjust(pendingAdjust)
        }
        binding.secondaryBar.isVisible = true
        binding.secondaryScroll.isVisible = false
        binding.adjustPanel.isVisible = true
    }

    /** 添加一条调色滑杆。 */
    private fun addAdjustSlider(
        row: LinearLayout,
        label: String,
        value: Float,
        onChange: (Float) -> Unit,
    ) {
        val line = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40))
        }
        line.addView(
            TextView(this).apply {
                text = label
                setTextColor(Color.WHITE)
                textSize = 12f
                layoutParams = LinearLayout.LayoutParams(dp(56), ViewGroup.LayoutParams.WRAP_CONTENT)
            },
        )
        line.addView(
            SeekBar(this).apply {
                max = 200
                progress = ((value + 1f) * 100f).toInt().coerceIn(0, 200)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    private var startStatus = ZLAdjustStatus()
                    override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                        if (!fromUser) return
                        onChange(progress / 100f - 1f)
                    }
                    override fun onStartTrackingTouch(seekBar: SeekBar?) {
                        startStatus = binding.editImageView.currentAdjust
                    }
                    override fun onStopTrackingTouch(seekBar: SeekBar?) {
                        val neu = pendingAdjust
                        if (startStatus != neu) {
                            editorManager.storeAction(ZLEditorAction.Adjust(startStatus, neu))
                        }
                    }
                })
            },
        )
        row.addView(line)
    }

    /** 打开裁剪页。 */
    private fun openClip() {
        val uri = intent.getParcelableExtra<Uri>(EXTRA_URI) ?: return
        lifecycleScope.launch {
            val bmp = workingBitmap ?: return@launch
            val temp = withContext(Dispatchers.IO) {
                EditExportHelper.writeCacheJpeg(this@ZLEditImageActivity, bmp)
            } ?: uri
            clipLauncher.launch(
                Intent(this@ZLEditImageActivity, ZLClipImageActivity::class.java).apply {
                    putExtra(ZLClipImageActivity.EXTRA_URI, temp)
                    putExtra(ZLClipImageActivity.EXTRA_FORCE_SQUARE, config.forceSquareClip)
                },
            )
        }
    }

    /** 应用裁剪结果。 */
    private fun applyClippedBitmap(
        bmp: Bitmap,
        oldStatus: ZLClipStatus,
        newStatus: ZLClipStatus,
        storeAction: Boolean,
    ) {
        workingBitmap?.takeIf { it !== originalBitmap && !it.isRecycled }?.recycle()
        workingBitmap = bmp
        clipStatus = newStatus
        binding.editImageView.clearPaths()
        binding.editImageView.setBaseBitmap(bmp)
        prepareMosaicAndFilters(bmp)
        if (storeAction) {
            editorManager.clear()
            editorManager.storeAction(ZLEditorAction.Clip(oldStatus, newStatus))
        }
    }

    /** 打开全屏文字输入（新建或再编辑）。 */
    private fun openTextEditor(existing: ZLTextStickerView?) {
        editingStickerId = existing?.stickerId
        val bgUri = intent.getParcelableExtra<Uri>(EXTRA_URI)
        textLauncher.launch(
            ZLInputTextActivity.intent(
                activity = this,
                bgUri = bgUri,
                colors = config.defaultColors,
                text = existing?.text().orEmpty(),
                color = existing?.color() ?: Color.WHITE,
                style = existing?.style() ?: ZLInputTextStyle.NORMAL,
            ),
        )
    }

    /** 添加文字贴纸并记入 undo。 */
    private fun addSticker(text: String, color: Int, style: ZLInputTextStyle) {
        val container = binding.stickerContainer
        val sticker = createStickerView(fixedId = null).apply {
            bind(text, color, style)
        }
        container.addView(sticker)
        stickers.add(sticker)
        container.post {
            centerStickerInContainer(sticker, container)
            val pw = container.width.coerceAtLeast(1)
            val ph = container.height.coerceAtLeast(1)
            editorManager.storeAction(
                ZLEditorAction.Sticker(null, sticker.toState(pw, ph)),
            )
        }
    }

    /** 将贴纸中心对准容器中心。 */
    private fun centerStickerInContainer(sticker: ZLTextStickerView, container: ViewGroup) {
        val pw = container.width
        val ph = container.height
        if (pw <= 0 || ph <= 0) return
        var w = sticker.width
        var h = sticker.height
        if (w <= 0 || h <= 0) {
            sticker.measure(
                View.MeasureSpec.makeMeasureSpec(pw, View.MeasureSpec.AT_MOST),
                View.MeasureSpec.makeMeasureSpec(ph, View.MeasureSpec.AT_MOST),
            )
            w = sticker.measuredWidth
            h = sticker.measuredHeight
        }
        if (w <= 0 || h <= 0) return
        sticker.translationX = (pw - w) / 2f - sticker.left
        sticker.translationY = (ph - h) / 2f - sticker.top
    }

    /** 更新已有贴纸文案/样式。 */
    private fun updateSticker(id: Long, text: String, color: Int, style: ZLInputTextStyle) {
        val sticker = stickers.find { it.stickerId == id } ?: return
        val container = binding.stickerContainer
        val old = sticker.toState(container.width, container.height)
        if (text.isBlank()) {
            removeStickerView(sticker)
            editorManager.storeAction(ZLEditorAction.Sticker(old, null))
            return
        }
        sticker.bind(text, color, style)
        container.post {
            val neu = sticker.toState(container.width, container.height)
            if (old != neu) {
                editorManager.storeAction(ZLEditorAction.Sticker(old, neu))
            }
        }
    }

    /** 创建可拖拽贴纸。 */
    private fun createStickerView(fixedId: Long?): ZLTextStickerView {
        return ZLTextStickerView(this, fixedId = fixedId).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
            )
            onEditRequest = { openTextEditor(it) }
            onDragStart = { beginStickerDrag(it) }
            onDragMove = { view, x, y -> onStickerDragging(view, x, y) }
            onDragEnd = { view, x, y -> endStickerDrag(view, x, y) }
        }
    }

    /** 拖贴纸：藏浮层并滑出删除区。 */
    private fun beginStickerDrag(sticker: ZLTextStickerView) {
        val container = binding.stickerContainer
        dragStartState = sticker.toState(container.width, container.height)
        chromeHiddenForDrag = true
        binding.topChrome.animate().cancel()
        binding.bottomChrome.animate().cancel()
        binding.topChrome.alpha = 0f
        binding.bottomChrome.alpha = 0f
        // 降 elevation。
        binding.topChrome.elevation = 0f
        binding.bottomChrome.elevation = 0f
        setAshbinHot(false)
        binding.ashbinView.isClickable = false
        binding.ashbinView.isFocusable = false
        binding.ashbinView.isVisible = true
        binding.ashbinView.post {
            val h = binding.ashbinView.height.toFloat().coerceAtLeast(dp(80).toFloat())
            binding.ashbinView.translationY = h
            binding.ashbinView.animate().translationY(0f).setDuration(220).start()
        }
    }

    /** 拖动中：命中删除区高亮。 */
    private fun onStickerDragging(sticker: ZLTextStickerView, rawX: Float, rawY: Float) {
        val hot = isOverAshbin(rawX, rawY)
        setAshbinHot(hot)
        sticker.animate().cancel()
        val targetAlpha = if (hot) 0.5f else 1f
        if (sticker.alpha != targetAlpha) {
            sticker.animate().alpha(targetAlpha).setDuration(160).start()
        }
    }

    /** 拖动结束：删除或提交位移。 */
    private fun endStickerDrag(sticker: ZLTextStickerView, rawX: Float, rawY: Float) {
        val old = dragStartState
        dragStartState = null
        restoreChromeAfterDrag()
        sticker.animate().cancel()
        sticker.alpha = 1f
        if (isOverAshbin(rawX, rawY)) {
            if (old != null) {
                removeStickerView(sticker)
                editorManager.storeAction(ZLEditorAction.Sticker(old, null))
            }
            return
        }
        val container = binding.stickerContainer
        val neu = sticker.toState(container.width, container.height)
        if (old != null && old != neu) {
            editorManager.storeAction(ZLEditorAction.Sticker(old, neu))
        }
    }

    /** 恢复顶底浮层并收起删除区。 */
    private fun restoreChromeAfterDrag() {
        if (!chromeHiddenForDrag) {
            binding.ashbinView.isVisible = false
            setAshbinHot(false)
            return
        }
        chromeHiddenForDrag = false
        binding.topChrome.elevation = dp(8).toFloat()
        binding.bottomChrome.elevation = dp(8).toFloat()
        binding.topChrome.animate().alpha(1f).setDuration(200).start()
        binding.bottomChrome.animate().alpha(1f).setDuration(200).start()
        binding.ashbinView.animate().cancel()
        binding.ashbinView.isVisible = false
        binding.ashbinView.translationY = 0f
        setAshbinHot(false)
    }

    /** 屏幕坐标是否落在删除区。 */
    private fun isOverAshbin(rawX: Float, rawY: Float): Boolean {
        val loc = IntArray(2)
        binding.ashbinView.getLocationOnScreen(loc)
        val l = loc[0].toFloat()
        val t = loc[1].toFloat()
        val r = l + binding.ashbinView.width
        val b = t + binding.ashbinView.height
        return rawX in l..r && rawY in t..b
    }

    /** 删除区状态。 */
    private fun setAshbinHot(hot: Boolean) {
        val color = ContextCompat.getColor(
            this,
            if (hot) R.color.zl_edit_ashbin_tint else R.color.zl_edit_ashbin_normal,
        )
        ViewCompat.setBackgroundTintList(
            binding.ashbinView,
            android.content.res.ColorStateList.valueOf(color),
        )
        binding.ashbinImg.setImageResource(
            if (hot) R.drawable.zl_ashbin_open else R.drawable.zl_ashbin,
        )
    }

    /** 从容器与列表移除贴纸。 */
    private fun removeStickerView(sticker: ZLTextStickerView) {
        binding.stickerContainer.removeView(sticker)
        stickers.remove(sticker)
    }

    /** 导出合成图。 */
    private fun exportResult() {
        lifecycleScope.launch {
            val composed = withContext(Dispatchers.Default) { composeWithStickers() }
            if (composed == null) {
                Toast.makeText(this@ZLEditImageActivity, R.string.zl_edit_export_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            val uri = withContext(Dispatchers.IO) {
                EditExportHelper.writeCacheJpeg(this@ZLEditImageActivity, composed)
            }
            if (!composed.isRecycled) composed.recycle()
            if (uri == null) {
                Toast.makeText(this@ZLEditImageActivity, R.string.zl_edit_export_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            releaseEditBitmaps()
            setResult(
                Activity.RESULT_OK,
                Intent().apply {
                    putExtra(EXTRA_RESULT_URI, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                },
            )
            finish()
        }
    }

    /** 合成贴纸。 */
    private fun composeWithStickers(): Bitmap? {
        val base = binding.editImageView.composeBitmap() ?: return null
        if (stickers.isEmpty()) return base
        val canvas = Canvas(base)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val container = binding.stickerContainer
        val pw = container.width.coerceAtLeast(1).toFloat()
        val ph = container.height.coerceAtLeast(1).toFloat()
        val sx = base.width / pw
        val sy = base.height / ph
        for (sticker in stickers) {
            val w = sticker.width.coerceAtLeast(1)
            val h = sticker.height.coerceAtLeast(1)
            val stickerBmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
            sticker.draw(Canvas(stickerBmp))
            val state = sticker.toState(pw.toInt(), ph.toInt())
            canvas.save()
            canvas.translate(state.centerXNorm * base.width, state.centerYNorm * base.height)
            canvas.scale(sx, sy)
            canvas.drawBitmap(stickerBmp, -w / 2f, -h / 2f, paint)
            canvas.restore()
            stickerBmp.recycle()
        }
        return base
    }

    /** 释放编辑位图。 */
    private fun releaseEditBitmaps() {
        filterPrepToken++
        recycleFilterThumbs()
        binding.editImageView.releaseBitmaps()
        workingBitmap?.takeIf { it !== originalBitmap && !it.isRecycled }?.recycle()
        originalBitmap?.takeIf { !it.isRecycled }?.recycle()
        workingBitmap = null
        originalBitmap = null
    }

    /** 刷新撤销/重做按钮。 */
    override fun onActionsUpdated(canUndo: Boolean, canRedo: Boolean) {
        binding.btnUndo.isEnabled = canUndo
        binding.btnRedo.isEnabled = canRedo
        binding.btnUndo.setImageResource(
            if (canUndo) R.drawable.zl_undo else R.drawable.zl_undo_disable,
        )
        binding.btnRedo.setImageResource(
            if (canRedo) R.drawable.zl_redo else R.drawable.zl_redo_disable,
        )
        binding.btnUndo.imageTintList = null
        binding.btnRedo.imageTintList = null
        binding.btnUndo.alpha = 1f
        binding.btnRedo.alpha = 1f
    }

    override fun onUndo(action: ZLEditorAction) {
        when (action) {
            is ZLEditorAction.Draw -> {
                binding.editImageView.drawPaths().remove(action.path)
                binding.editImageView.invalidate()
            }
            is ZLEditorAction.Eraser -> {
                binding.editImageView.drawPaths().addAll(action.removed)
                binding.editImageView.invalidate()
            }
            is ZLEditorAction.Mosaic -> {
                binding.editImageView.mosaicPaths().remove(action.path)
                binding.editImageView.invalidateMosaicCache()
            }
            is ZLEditorAction.Filter -> binding.editImageView.applyFilter(action.oldFilter)
            is ZLEditorAction.Adjust -> binding.editImageView.applyAdjust(action.oldStatus)
            is ZLEditorAction.Sticker -> undoSticker(action)
            is ZLEditorAction.Clip -> undoClip(action.oldStatus)
        }
    }

    override fun onRedo(action: ZLEditorAction) {
        when (action) {
            is ZLEditorAction.Draw -> {
                binding.editImageView.drawPaths().add(action.path)
                binding.editImageView.invalidate()
            }
            is ZLEditorAction.Eraser -> {
                binding.editImageView.drawPaths().removeAll(action.removed.toSet())
                binding.editImageView.invalidate()
            }
            is ZLEditorAction.Mosaic -> {
                binding.editImageView.mosaicPaths().add(action.path)
                binding.editImageView.invalidateMosaicCache()
            }
            is ZLEditorAction.Filter -> binding.editImageView.applyFilter(action.newFilter)
            is ZLEditorAction.Adjust -> binding.editImageView.applyAdjust(action.newStatus)
            is ZLEditorAction.Sticker -> redoSticker(action)
            is ZLEditorAction.Clip -> redoClip(action.newStatus)
        }
    }

    /** 撤销贴纸变更。 */
    private fun undoSticker(action: ZLEditorAction.Sticker) {
        applyStickerTransition(from = action.newState, to = action.oldState)
    }

    /** 重做贴纸变更。 */
    private fun redoSticker(action: ZLEditorAction.Sticker) {
        applyStickerTransition(from = action.oldState, to = action.newState)
    }

    /** 切换贴纸状态。 */
    private fun applyStickerTransition(from: ZLTextStickerState?, to: ZLTextStickerState?) {
        if (to == null) {
            val id = from?.id ?: return
            stickers.find { it.stickerId == id }?.let { removeStickerView(it) }
            return
        }
        val container = binding.stickerContainer
        var sticker = stickers.find { it.stickerId == to.id }
        if (sticker == null) {
            sticker = createStickerView(fixedId = to.id)
            container.addView(sticker)
            stickers.add(sticker)
        }
        sticker.applyState(to, container.width, container.height)
    }

    /** 撤销裁剪到底图状态。 */
    private fun undoClip(old: ZLClipStatus) {
        val src = originalBitmap ?: return
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.Default) { cropOrCopy(src, old) }
            applyClippedBitmap(bmp, clipStatus, old, storeAction = false)
        }
    }

    /** 重做裁剪。 */
    private fun redoClip(neu: ZLClipStatus) {
        val src = originalBitmap ?: return
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.Default) { cropOrCopy(src, neu) }
            applyClippedBitmap(bmp, clipStatus, neu, storeAction = false)
        }
    }

    /** 按归一化矩形裁剪或整图拷贝。 */
    private fun cropOrCopy(src: Bitmap, status: ZLClipStatus): Bitmap {
        return if (status.isIdentity()) {
            src.copy(Bitmap.Config.ARGB_8888, false)
        } else {
            BitmapSampler.cropNormalized(
                src,
                status.normalizedRect.left,
                status.normalizedRect.top,
                status.normalizedRect.right,
                status.normalizedRect.bottom,
            )
        }
    }

    /** 滤镜显示名（缺资源时回落 id）。 */
    private fun filterDisplayName(filter: ZLFilter): String {
        val resId = resources.getIdentifier(filter.nameResKey, "string", packageName)
        return if (resId != 0) getString(resId) else filter.id
    }

    private fun dp(v: Int): Int = (v * resources.displayMetrics.density).toInt()

    override fun onDestroy() {
        editorManager.listener = null
        if (originalBitmap != null || workingBitmap != null || filterThumbs.isNotEmpty()) {
            releaseEditBitmaps()
        }
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_RESULT_URI = "extra_result_uri"
        const val EXTRA_FORCE_SQUARE = "extra_force_square"
        const val EXTRA_CONFIG = "extra_config"
        const val REQ_EDIT = 0x5E01

        /** 启动图片编辑。 */
        @JvmStatic
        @JvmOverloads
        fun edit(
            activity: Activity,
            uri: Uri,
            forceSquareClip: Boolean = false,
            config: ZLEditImageConfiguration? = null,
            launcher: ActivityResultLauncher<Intent>? = null,
        ) {
            val intent = Intent(activity, ZLEditImageActivity::class.java).apply {
                putExtra(EXTRA_URI, uri)
                putExtra(EXTRA_FORCE_SQUARE, forceSquareClip || config?.forceSquareClip == true)
                if (config != null) putExtra(EXTRA_CONFIG, config)
            }
            if (launcher != null) launcher.launch(intent) else activity.startActivityForResult(intent, REQ_EDIT)
        }
    }
}
