package com.github.zlphotobrowser.picker.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.edit.ui.ZLEditImageActivity
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.picker.session.ZLPickerSession
import com.github.zlphotobrowser.picker.session.ZLPickerSessionStore
import com.github.zlphotobrowser.util.ZLEditIntent
import com.github.zlphotobrowser.util.ZLResultBridge

/** 大图预览。 */
class ZLPreviewActivity : AppCompatActivity() {

    private lateinit var requestId: String
    private lateinit var session: ZLPickerSession
    private lateinit var pager: ViewPager2
    private lateinit var selectView: TextView
    private lateinit var doneView: TextView
    private lateinit var editView: TextView
    private lateinit var thumbs: RecyclerView
    private lateinit var pagerAdapter: ZLPreviewPagerAdapter
    private lateinit var thumbAdapter: ZLPreviewThumbAdapter

    private var startIndex: Int = 0

    private val editLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) return@registerForActivityResult
            val newUri = ZLEditIntent.resultUri(result.data) ?: return@registerForActivityResult
            applyEditedUri(newUri)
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
        startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0).coerceAtLeast(0)
        setContentView(R.layout.activity_zl_preview)
        bindViews()
        setupPager()
        setupThumbs()
        bindClicks()
        updateChrome()
    }

    /** 找控件引用。 */
    private fun bindViews() {
        pager = findViewById(R.id.zl_preview_pager)
        selectView = findViewById(R.id.zl_preview_select)
        doneView = findViewById(R.id.zl_preview_done)
        editView = findViewById(R.id.zl_preview_edit)
        thumbs = findViewById(R.id.zl_preview_thumbs)
    }

    /** 初始化 ViewPager2。 */
    private fun setupPager() {
        pagerAdapter = ZLPreviewPagerAdapter()
        pagerAdapter.submit(session.previewMedia)
        pager.adapter = pagerAdapter
        val max = (session.previewMedia.size - 1).coerceAtLeast(0)
        pager.setCurrentItem(startIndex.coerceAtMost(max), false)
        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) {
                pagerAdapter.pausePlaying()
                updateChrome()
            }
        })
    }

    override fun onPause() {
        if (::pagerAdapter.isInitialized) {
            pagerAdapter.pausePlaying()
        }
        super.onPause()
    }

    /** 初始化已选胶卷条。 */
    private fun setupThumbs() {
        thumbAdapter = ZLPreviewThumbAdapter { item ->
            val idx = session.previewMedia.indexOfFirst { it.selectionKey() == item.selectionKey() }
            if (idx >= 0) pager.setCurrentItem(idx, true)
        }
        thumbs.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        thumbs.adapter = thumbAdapter
    }

    /** 绑顶底栏点击。 */
    private fun bindClicks() {
        findViewById<View>(R.id.zl_preview_back).setOnClickListener { finish() }
        selectView.setOnClickListener { toggleCurrent() }
        doneView.setOnClickListener { completePick() }
        editView.setOnClickListener { launchEdit() }
    }

    /** 完成选图并回传。 */
    private fun completePick() {
        if (session.selectedCount() == 0) {
            currentItem()?.let { session.toggle(it) }
        }
        if (session.selectedCount() == 0) return
        val items = session.selectedItems()
        val toggleOn = session.bottomToggleOn
        ZLPickerSessionStore.remove(requestId)
        ZLResultBridge.deliverResult(requestId, items, toggleOn)
        setResult(Activity.RESULT_OK, Intent().putExtra(EXTRA_COMPLETE, true))
        finish()
    }

    /** 刷新预览底栏。 */
    private fun updateChrome() {
        val item = currentItem() ?: return
        val ui = session.config.ui
        ZLPickerChrome.bindPreviewCheck(selectView, session.selectionIndex(item), ui)
        ZLPickerChrome.bindDone(doneView, session.selectedCount(), ui.themeColor)
        editView.visibility =
            if (session.config.allowEdit && !item.isVideo) View.VISIBLE else View.GONE
        val selected = session.selectedItems()
        if (selected.isEmpty()) {
            thumbs.visibility = View.GONE
        } else {
            thumbs.visibility = View.VISIBLE
            thumbAdapter.submit(selected, item)
        }
    }

    /** 切换当前页选中。 */
    private fun toggleCurrent() {
        val item = currentItem() ?: return
        val ok = session.toggle(item)
        if (!ok) {
            Toast.makeText(
                this,
                ZLPickerChrome.selectionDeniedMessage(this, session),
                Toast.LENGTH_SHORT,
            ).show()
            return
        }
        updateChrome()
    }

    /** 打开图片编辑。 */
    private fun launchEdit() {
        val item = currentItem() ?: return
        if (item.isVideo) return
        val editCfg = session.config.editImageConfiguration.copy(
            accentColor = session.config.ui.themeColor,
        )
        ZLEditImageActivity.edit(this, item.uri, config = editCfg, launcher = editLauncher)
    }

    /** 用编辑结果 Uri 替换当前项。 */
    private fun applyEditedUri(newUri: Uri) {
        val old = currentItem() ?: return
        val newItem = old.copy(uri = newUri, mimeType = "image/jpeg", isVideo = false)
        session.replaceInPreview(old.selectionKey(), newItem)
        pagerAdapter.replaceAll(session.previewMedia)
        updateChrome()
    }

    /** 当前页媒体。 */
    private fun currentItem(): ZLMediaItem? = pagerAdapter.getItem(pager.currentItem)

    companion object {
        private const val EXTRA_REQUEST_ID = "extra_request_id"
        private const val EXTRA_START_INDEX = "extra_start_index"
        const val EXTRA_COMPLETE = "extra_complete"

        /** 预览页 Intent。 */
        fun createIntent(context: Context, requestId: String, startIndex: Int): Intent {
            return Intent(context, ZLPreviewActivity::class.java).apply {
                putExtra(EXTRA_REQUEST_ID, requestId)
                putExtra(EXTRA_START_INDEX, startIndex)
            }
        }
    }
}
