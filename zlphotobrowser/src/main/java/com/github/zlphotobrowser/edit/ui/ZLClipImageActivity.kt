package com.github.zlphotobrowser.edit.ui

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.databinding.ZlEditActivityClipImageBinding
import com.github.zlphotobrowser.edit.util.BitmapSampler
import com.github.zlphotobrowser.edit.util.EditExportHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** 裁剪页。 */
class ZLClipImageActivity : AppCompatActivity() {
    private lateinit var binding: ZlEditActivityClipImageBinding
    private var originalBitmap: Bitmap? = null
    private var sourceBitmap: Bitmap? = null
    private var forceSquare = false
    private var rotating = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ZlEditActivityClipImageBinding.inflate(layoutInflater)
        setContentView(binding.root)
        forceSquare = intent.getBooleanExtra(EXTRA_FORCE_SQUARE, false)
        val uri = intent.getParcelableExtra<Uri>(EXTRA_URI)
        if (uri == null) {
            finish()
            return
        }
        lifecycleScope.launch {
            val bmp = withContext(Dispatchers.IO) { BitmapSampler.decode(this@ZLClipImageActivity, uri) }
            if (bmp == null) {
                Toast.makeText(this@ZLClipImageActivity, R.string.zl_edit_load_failed, Toast.LENGTH_SHORT).show()
                finish()
                return@launch
            }
            originalBitmap = bmp
            sourceBitmap = bmp
            binding.clipOverlay.setImage(bmp, forceSquare)
        }
        binding.btnClipCancel.setOnClickListener { finish() }
        binding.btnClipRevert.setOnClickListener { revertToOriginal() }
        binding.btnClipDone.setOnClickListener { exportClip() }
        binding.btnClipRotate.setOnClickListener { rotateCounterClockwise() }
    }

    /** 还原到初始图与默认裁剪框。 */
    private fun revertToOriginal() {
        if (rotating) return
        val orig = originalBitmap ?: return
        val old = sourceBitmap
        if (old != null && old !== orig && !old.isRecycled) {
            old.recycle()
        }
        sourceBitmap = orig
        binding.clipOverlay.setImage(orig, forceSquare)
    }

    /** 逆时针旋转。 */
    private fun rotateCounterClockwise() {
        if (rotating) return
        val bmp = sourceBitmap ?: return
        val px = binding.clipOverlay.clipRectInImage()
            ?: RectF(0f, 0f, bmp.width.toFloat(), bmp.height.toFloat())
        rotating = true
        lifecycleScope.launch {
            val rotated = withContext(Dispatchers.Default) { rotateBitmapLeft(bmp) }
            val newNorm = RectF(
                px.top / rotated.width,
                (rotated.height - px.right) / rotated.height,
                px.bottom / rotated.width,
                (rotated.height - px.left) / rotated.height,
            )
            val old = sourceBitmap
            sourceBitmap = rotated
            if (old != null && old !== rotated && old !== originalBitmap && !old.isRecycled) {
                old.recycle()
            }
            binding.clipOverlay.setImage(rotated, forceSquare, newNorm)
            rotating = false
        }
    }

    /** 位图逆时针 90°。 */
    private fun rotateBitmapLeft(src: Bitmap): Bitmap {
        val matrix = Matrix().apply { postRotate(-90f) }
        return Bitmap.createBitmap(src, 0, 0, src.width, src.height, matrix, true)
    }

    /** 按当前框裁剪并导出。 */
    private fun exportClip() {
        val bmp = sourceBitmap ?: return
        val rect = binding.clipOverlay.clipRectInImage() ?: run {
            finishWithBitmap(bmp)
            return
        }
        val l = rect.left.roundToInt().coerceIn(0, bmp.width - 1)
        val t = rect.top.roundToInt().coerceIn(0, bmp.height - 1)
        val r = rect.right.roundToInt().coerceIn(l + 1, bmp.width)
        val b = rect.bottom.roundToInt().coerceIn(t + 1, bmp.height)
        val cropped = Bitmap.createBitmap(bmp, l, t, r - l, b - t)
        val norm = RectF(
            l / bmp.width.toFloat(),
            t / bmp.height.toFloat(),
            r / bmp.width.toFloat(),
            b / bmp.height.toFloat(),
        )
        finishWithBitmap(cropped, norm)
    }

    private fun finishWithBitmap(bitmap: Bitmap, normalized: RectF? = null) {
        lifecycleScope.launch {
            val uri = withContext(Dispatchers.IO) {
                EditExportHelper.writeCacheJpeg(this@ZLClipImageActivity, bitmap)
            }
            if (uri == null) {
                Toast.makeText(this@ZLClipImageActivity, R.string.zl_edit_export_failed, Toast.LENGTH_SHORT).show()
                return@launch
            }
            setResult(
                Activity.RESULT_OK,
                Intent().apply {
                    putExtra(EXTRA_RESULT_URI, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    normalized?.let {
                        putExtra(EXTRA_CLIP_LEFT, it.left)
                        putExtra(EXTRA_CLIP_TOP, it.top)
                        putExtra(EXTRA_CLIP_RIGHT, it.right)
                        putExtra(EXTRA_CLIP_BOTTOM, it.bottom)
                    }
                },
            )
            finish()
        }
    }

    override fun onDestroy() {
        val src = sourceBitmap
        val orig = originalBitmap
        if (src != null && src !== orig && !src.isRecycled) src.recycle()
        if (orig != null && !orig.isRecycled) orig.recycle()
        sourceBitmap = null
        originalBitmap = null
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_RESULT_URI = "extra_result_uri"
        const val EXTRA_FORCE_SQUARE = "extra_force_square"
        const val EXTRA_CLIP_LEFT = "extra_clip_left"
        const val EXTRA_CLIP_TOP = "extra_clip_top"
        const val EXTRA_CLIP_RIGHT = "extra_clip_right"
        const val EXTRA_CLIP_BOTTOM = "extra_clip_bottom"

        /** 启动裁剪页。 */
        fun clip(
            activity: Activity,
            uri: Uri,
            forceSquare: Boolean = false,
            launcher: androidx.activity.result.ActivityResultLauncher<Intent>? = null,
        ) {
            val intent = Intent(activity, ZLClipImageActivity::class.java).apply {
                putExtra(EXTRA_URI, uri)
                putExtra(EXTRA_FORCE_SQUARE, forceSquare)
            }
            if (launcher != null) launcher.launch(intent) else activity.startActivityForResult(intent, REQ_CLIP)
        }

        const val REQ_CLIP = 0x5C11
    }
}
