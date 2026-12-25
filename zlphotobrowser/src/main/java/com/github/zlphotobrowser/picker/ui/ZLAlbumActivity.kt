package com.github.zlphotobrowser.picker.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.CheckBox
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.recyclerview.widget.SimpleItemAnimator
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.edit.ui.ZLClipImageActivity
import com.github.zlphotobrowser.edit.ui.ZLEditImageActivity
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.picker.album.ZLAlbumBucket
import com.github.zlphotobrowser.picker.loader.ZLMediaLoader
import com.github.zlphotobrowser.picker.session.ZLPickerSession
import com.github.zlphotobrowser.picker.session.ZLPickerSessionStore
import com.github.zlphotobrowser.picker.session.isGif
import com.github.zlphotobrowser.util.ZLCameraHelper
import com.github.zlphotobrowser.util.ZLEditIntent
import com.github.zlphotobrowser.util.ZLPermissionHelper
import com.github.zlphotobrowser.util.ZLResultBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** 相册网格页。 */
class ZLAlbumActivity : AppCompatActivity() {

    private lateinit var requestId: String
    private lateinit var session: ZLPickerSession
    private lateinit var loader: ZLMediaLoader
    private lateinit var gridAdapter: ZLMediaGridAdapter
    private lateinit var bucketAdapter: ZLAlbumBucketAdapter

    private lateinit var titleView: TextView
    private lateinit var doneView: TextView
    private lateinit var previewEntry: TextView
    private lateinit var emptyView: TextView
    private lateinit var bucketPanel: View
    private lateinit var recycler: RecyclerView
    private lateinit var bucketRecycler: RecyclerView
    private var toggleRow: View? = null
    private var toggleCheck: CheckBox? = null
    private var toggleLabel: TextView? = null

    private var currentBucketId: String = ZLAlbumBucket.ALL_BUCKET_ID
    private val mediaItems = ArrayList<ZLMediaItem>()
    private var offset = 0
    private var loading = false
    private var hasMore = true
    private var pendingCaptureUri: Uri? = null
    private var pendingCaptureIsVideo: Boolean = false
    private var finishing = false
    /** 直进编辑的源项。 */
    private var pendingDirectEditItem: ZLMediaItem? = null

    private val previewLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK &&
                result.data?.getBooleanExtra(ZLPreviewActivity.EXTRA_COMPLETE, false) == true
            ) {
                finishing = true
                finish()
                return@registerForActivityResult
            }
            refreshGridSelection()
            updateDoneButton()
        }

    private val directEditLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val source = pendingDirectEditItem
            pendingDirectEditItem = null
            if (result.resultCode != Activity.RESULT_OK || source == null) {
                return@registerForActivityResult
            }
            val edited = ZLEditIntent.resultUri(result.data) ?: return@registerForActivityResult
            val out = source.copy(uri = edited)
            if (!session.selectOnly(out)) {
                Toast.makeText(
                    this,
                    ZLPickerChrome.selectionDeniedMessage(this, session),
                    Toast.LENGTH_SHORT,
                ).show()
                return@registerForActivityResult
            }
            completeAndFinish()
        }

    private val captureLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val uri = pendingCaptureUri
            val isVideo = pendingCaptureIsVideo
            pendingCaptureUri = null
            pendingCaptureIsVideo = false
            if (result.resultCode != Activity.RESULT_OK || uri == null) {
                if (uri != null) contentResolver.delete(uri, null, null)
                return@registerForActivityResult
            }
            onCaptured(uri, isVideo)
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestId = intent.getStringExtra(EXTRA_REQUEST_ID).orEmpty()
        val s = ZLPickerSessionStore.get(requestId)
        if (s == null) {
            finish()
            return
        }
        session = s
        loader = ZLMediaLoader(this)
        setContentView(R.layout.activity_zl_album)
        bindViews()
        setupGrid()
        setupBuckets()
        bindClicks()
        setupBottomToggle()
        updateDoneButton()
        ensurePermissionAndLoad()
    }

    /** 找控件引用。 */
    private fun bindViews() {
        titleView = findViewById(R.id.zl_album_title)
        doneView = findViewById(R.id.zl_album_done)
        previewEntry = findViewById(R.id.zl_album_preview)
        emptyView = findViewById(R.id.zl_album_empty)
        bucketPanel = findViewById(R.id.zl_bucket_panel)
        recycler = findViewById(R.id.zl_album_recycler)
        bucketRecycler = findViewById(R.id.zl_bucket_recycler)
        toggleRow = findViewById(R.id.zl_album_toggle_row)
        toggleCheck = findViewById(R.id.zl_album_toggle_check)
        toggleLabel = findViewById(R.id.zl_album_toggle_label)
        titleView.text = getString(R.string.zl_album_all)
    }

    /** 初始化底栏勾选项。 */
    private fun setupBottomToggle() {
        val option = session.config.bottomToggle ?: run {
            toggleRow?.visibility = View.GONE
            return
        }
        toggleLabel?.text = option.title
        toggleCheck?.isChecked = session.bottomToggleOn
        toggleCheck?.setOnCheckedChangeListener { _, checked ->
            session.setBottomToggleOn(checked)
        }
    }

    /** 初始化网格。 */
    private fun setupGrid() {
        val showCamera = session.config.allowTakePhoto &&
            (session.config.allowImage || session.config.allowVideo) &&
            hasCameraHardware()
        gridAdapter = ZLMediaGridAdapter(
            session = session,
            showCamera = showCamera,
            onCameraClick = { onCameraClick() },
            onItemClick = { item, _ -> onGridItemClick(item) },
            onCheckClick = { item -> onToggle(item) },
        )
        val lm = GridLayoutManager(this, SPAN_COUNT)
        recycler.layoutManager = lm
        recycler.adapter = gridAdapter
        // 关闭变更动画。
        (recycler.itemAnimator as? SimpleItemAnimator)?.supportsChangeAnimations = false
        val spacing = resources.getDimensionPixelSize(R.dimen.zl_grid_spacing)
        recycler.addItemDecoration(ZLGridSpacingDecoration(SPAN_COUNT, spacing))
        recycler.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(recyclerView: RecyclerView, dx: Int, dy: Int) {
                if (dy <= 0 || loading || !hasMore) return
                val last = lm.findLastVisibleItemPosition()
                if (last >= gridAdapter.itemCount - SPAN_COUNT) {
                    loadMore()
                }
            }
        })
    }

    /** 初始化相册桶列表。 */
    private fun setupBuckets() {
        bucketAdapter = ZLAlbumBucketAdapter { bucket ->
            currentBucketId = bucket.bucketId
            titleView.text = bucket.displayName
            bucketPanel.visibility = View.GONE
            reload()
        }
        bucketRecycler.layoutManager = LinearLayoutManager(this)
        bucketRecycler.adapter = bucketAdapter
    }

    /** 绑顶栏与桶面板。 */
    private fun bindClicks() {
        findViewById<View>(R.id.zl_album_close).setOnClickListener { cancelAndFinish() }
        findViewById<View>(R.id.zl_album_title_row).setOnClickListener {
            bucketPanel.visibility =
                if (bucketPanel.visibility == View.VISIBLE) View.GONE else View.VISIBLE
        }
        bucketPanel.setOnClickListener { bucketPanel.visibility = View.GONE }
        doneView.setOnClickListener { completeAndFinish() }
        previewEntry.setOnClickListener { openPreviewSelected() }
    }

    /** 申请权限后加载首屏。 */
    private fun ensurePermissionAndLoad() {
        if (ZLPermissionHelper.hasMediaPermission(this, session.config)) {
            loadBuckets()
            reload()
        } else {
            ZLPermissionHelper.requestMedia(this, session.config)
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray,
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        when (requestCode) {
            ZLPermissionHelper.REQUEST_MEDIA -> {
                if (ZLPermissionHelper.isMediaGrantResultOk(
                        this,
                        session.config,
                        permissions,
                        grantResults,
                    )
                ) {
                    loadBuckets()
                    reload()
                } else {
                    Toast.makeText(this, R.string.zl_permission_media_denied, Toast.LENGTH_SHORT)
                        .show()
                    emptyView.visibility = View.VISIBLE
                }
            }
            ZLPermissionHelper.REQUEST_CAMERA -> {
                if (grantResults.isNotEmpty() &&
                    grantResults[0] == PackageManager.PERMISSION_GRANTED
                ) {
                    launchCamera()
                } else {
                    Toast.makeText(this, R.string.zl_permission_camera_denied, Toast.LENGTH_SHORT)
                        .show()
                }
            }
        }
    }

    /** 异步加载相册桶。 */
    private fun loadBuckets() {
        lifecycleScope.launch {
            val buckets = withContext(Dispatchers.IO) {
                loader.loadBuckets(session.config.allowImage, session.config.allowVideo)
            }
            bucketAdapter.submit(buckets, currentBucketId)
        }
    }

    /** 切换桶后从头加载。 */
    private fun reload() {
        offset = 0
        hasMore = true
        mediaItems.clear()
        gridAdapter.submit(emptyList())
        loadMore()
    }

    /** 加载下一页媒体。 */
    private fun loadMore() {
        if (loading || !hasMore) return
        loading = true
        val pageOffset = offset
        lifecycleScope.launch {
            val page = withContext(Dispatchers.IO) {
                loader.loadPage(
                    bucketId = currentBucketId,
                    allowImage = session.config.allowImage,
                    allowVideo = session.config.allowVideo,
                    offset = pageOffset,
                    limit = PAGE_SIZE,
                )
            }
            loading = false
            if (page.size < PAGE_SIZE) hasMore = false
            offset += page.size
            if (pageOffset == 0) {
                mediaItems.clear()
                mediaItems.addAll(page)
                gridAdapter.submit(page)
            } else {
                mediaItems.addAll(page)
                gridAdapter.append(page)
            }
            emptyView.visibility =
                if (mediaItems.isEmpty() && !session.config.allowTakePhoto) View.VISIBLE
                else View.GONE
        }
    }

    /** 切换选中并刷新角标。 */
    private fun onToggle(item: ZLMediaItem) {
        val ok = session.toggle(item)
        if (!ok) {
            Toast.makeText(
                this,
                ZLPickerChrome.selectionDeniedMessage(this, session),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        refreshGridSelection()
        updateDoneButton()
    }

    /** 刷新选中角标。 */
    private fun refreshGridSelection() {
        gridAdapter.notifySelectionChanged()
    }

    /** 更新底栏预览/完成态。 */
    private fun updateDoneButton() {
        val count = session.selectedCount()
        ZLPickerChrome.bindDone(doneView, count, session.config.ui.themeColor)
        ZLPickerChrome.bindPreviewEntry(previewEntry, count)
        val option = session.config.bottomToggle
        if (option == null) {
            toggleRow?.visibility = View.GONE
        } else {
            toggleRow?.visibility = if (count >= option.minSelectCount) View.VISIBLE else View.GONE
            toggleCheck?.isChecked = session.bottomToggleOn
        }
    }

    /** 处理格子点击。 */
    private fun onGridItemClick(item: ZLMediaItem) {
        if (tryDirectEditOrFinish(item)) {
            return
        }
        openPreview(item)
    }

    /** 单选点选后进编辑。 */
    private fun tryDirectEditOrFinish(item: ZLMediaItem): Boolean {
        val c = session.config
        if (!c.editAfterSelectThumbnailImage || c.maxSelectCount != 1 || item.isVideo) {
            return false
        }
        if (item.isGif()) {
            if (!c.allowSelectGif) {
                if (!session.selectOnly(item)) {
                    Toast.makeText(
                        this,
                        ZLPickerChrome.selectionDeniedMessage(this, session),
                        Toast.LENGTH_SHORT,
                    ).show()
                }
                return true
            }
            if (!session.selectOnly(item)) {
                Toast.makeText(
                    this,
                    ZLPickerChrome.selectionDeniedMessage(this, session),
                    Toast.LENGTH_SHORT,
                ).show()
                return true
            }
            completeAndFinish()
            return true
        }
        if (!c.allowEdit) {
            return false
        }
        pendingDirectEditItem = item
        val editCfg = c.editImageConfiguration
        // 直开裁剪页。
        if (editCfg.shouldOpenClipDirectly()) {
            ZLClipImageActivity.clip(
                activity = this,
                uri = item.uri,
                forceSquare = editCfg.forceSquareClip,
                launcher = directEditLauncher,
            )
            return true
        }
        ZLEditImageActivity.edit(
            activity = this,
            uri = item.uri,
            config = editCfg,
            launcher = directEditLauncher,
        )
        return true
    }

    /** 打开大图预览（点格子）。 */
    private fun openPreview(item: ZLMediaItem) {
        session.previewMedia = mediaItems.toList()
        val index = mediaItems.indexOfFirst { it.selectionKey() == item.selectionKey() }
            .coerceAtLeast(0)
        previewLauncher.launch(ZLPreviewActivity.createIntent(this, requestId, index))
    }

    /** 打开已选预览。 */
    private fun openPreviewSelected() {
        val selected = session.selectedItems()
        if (selected.isEmpty()) return
        session.previewMedia = mediaItems.toList()
        val first = selected.first()
        val index = mediaItems.indexOfFirst { it.selectionKey() == first.selectionKey() }
            .coerceAtLeast(0)
        previewLauncher.launch(ZLPreviewActivity.createIntent(this, requestId, index))
    }

    /** 点击拍照入口。 */
    private fun onCameraClick() {
        if (!ZLPermissionHelper.hasCameraPermission(this)) {
            ZLPermissionHelper.requestCamera(this)
            return
        }
        launchCamera()
    }

    /** 启动系统相机（拍照或录像）。 */
    private fun launchCamera() {
        val req = ZLCameraHelper.createCaptureForConfig(
            activity = this,
            allowImage = session.config.allowImage,
            allowVideo = session.config.allowVideo,
        )
        if (req == null) {
            Toast.makeText(this, R.string.zl_camera_failed, Toast.LENGTH_SHORT).show()
            return
        }
        pendingCaptureUri = req.outputUri
        pendingCaptureIsVideo = req.isVideo
        captureLauncher.launch(req.intent)
    }

    /** 插入拍摄结果。 */
    private fun onCaptured(uri: Uri, isVideo: Boolean) {
        val item = ZLMediaItem(
            uri = uri,
            mimeType = if (isVideo) "video/mp4" else "image/jpeg",
            isVideo = isVideo,
            displayName = uri.lastPathSegment.orEmpty(),
            dateAddedSec = System.currentTimeMillis() / 1000,
        )
        mediaItems.add(0, item)
        gridAdapter.submit(mediaItems.toList())
        loadBuckets()
        if (!isVideo && tryDirectEditOrFinish(item)) {
            return
        }
        session.toggle(item)
        refreshGridSelection()
        updateDoneButton()
    }

    /** 完成选图并回调。 */
    private fun completeAndFinish() {
        if (finishing) return
        finishing = true
        val items = session.selectedItems()
        val toggleOn = session.bottomToggleOn
        ZLPickerSessionStore.remove(requestId)
        ZLResultBridge.deliverResult(requestId, items, toggleOn)
        finish()
    }

    /** 取消选图并回调。 */
    private fun cancelAndFinish() {
        if (finishing) return
        finishing = true
        ZLPickerSessionStore.remove(requestId)
        ZLResultBridge.deliverCancel(requestId)
        finish()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        cancelAndFinish()
    }

    /** 是否有摄像头。 */
    private fun hasCameraHardware(): Boolean =
        packageManager.hasSystemFeature(PackageManager.FEATURE_CAMERA_ANY)

    companion object {
        private const val EXTRA_REQUEST_ID = "extra_request_id"
        private const val SPAN_COUNT = 4
        private const val PAGE_SIZE = 60

        /** 相册页 Intent。 */
        fun createIntent(context: Context, requestId: String): Intent {
            return Intent(context, ZLAlbumActivity::class.java).apply {
                putExtra(EXTRA_REQUEST_ID, requestId)
            }
        }
    }
}
