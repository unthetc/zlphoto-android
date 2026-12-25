package com.github.zlphotobrowser.sample

import android.app.Activity
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.github.zlphotobrowser.ZLPhotoPicker
import com.github.zlphotobrowser.config.ZLEditImageConfiguration
import com.github.zlphotobrowser.config.ZLPhotoConfiguration
import com.github.zlphotobrowser.config.ZLPhotoUIConfiguration
import com.github.zlphotobrowser.edit.ui.ZLEditImageActivity

/** Sample 入口。 */
class MainActivity : AppCompatActivity() {

    private lateinit var preview: ImageView
    private lateinit var status: TextView
    private var lastImageUri: Uri? = null

    private val editLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode != Activity.RESULT_OK) {
                Toast.makeText(this, R.string.sample_cancelled, Toast.LENGTH_SHORT).show()
                return@registerForActivityResult
            }
            @Suppress("DEPRECATION")
            val uri = result.data?.getParcelableExtra<Uri>(ZLEditImageActivity.EXTRA_RESULT_URI)
            if (uri != null) {
                lastImageUri = uri
                preview.setImageURI(uri)
                status.setText(R.string.sample_edited)
            } else {
                Toast.makeText(this, R.string.sample_cancelled, Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        preview = findViewById(R.id.preview)
        status = findViewById(R.id.status)
        findViewById<Button>(R.id.btnPickImages).setOnClickListener {
            pick(ZLPhotoConfiguration.images(9, allowEdit = true))
        }
        findViewById<Button>(R.id.btnPickVideos).setOnClickListener {
            pick(ZLPhotoConfiguration.videos(1))
        }
        findViewById<Button>(R.id.btnPickMix).setOnClickListener {
            pick(ZLPhotoConfiguration.imagesOrVideo(9, allowEdit = true))
        }
        findViewById<Button>(R.id.btnPickAvatar).setOnClickListener { pickAvatar() }
        findViewById<Button>(R.id.btnPickTheme).setOnClickListener {
            pick(
                ZLPhotoConfiguration.images(9, allowEdit = true).copy(
                    ui = ZLPhotoUIConfiguration(
                        themeColor = Color.rgb(255, 149, 0),
                        showIndexOnSelectBtn = true,
                    ),
                ),
            )
        }
        findViewById<Button>(R.id.btnEdit).setOnClickListener { editLastOrPickThenEdit() }
    }

    /** 通用选图入口。 */
    private fun pick(config: ZLPhotoConfiguration) {
        ZLPhotoPicker.pick(
            activity = this,
            config = config,
            onCancel = {
                Toast.makeText(this, R.string.sample_cancelled, Toast.LENGTH_SHORT).show()
            },
            onResult = { items ->
                val first = items.firstOrNull()
                if (first != null && !first.isVideo) {
                    lastImageUri = first.uri
                    preview.setImageURI(first.uri)
                }
                status.text = getString(R.string.sample_result, items.size)
            },
        )
    }

    /** 头像方裁示例。 */
    private fun pickAvatar() {
        val config = ZLPhotoConfiguration.images(1, allowEdit = true).copy(
            allowSelectGif = false,
            ui = ZLPhotoUIConfiguration(showIndexOnSelectBtn = false),
            editImageConfiguration = ZLEditImageConfiguration.avatar(),
            editAfterSelectThumbnailImage = true,
        )
        ZLPhotoPicker.pick(
            activity = this,
            config = config,
            onCancel = {
                Toast.makeText(this, R.string.sample_cancelled, Toast.LENGTH_SHORT).show()
            },
            onResult = { items ->
                val uri = items.firstOrNull()?.uri ?: return@pick
                lastImageUri = uri
                preview.setImageURI(uri)
                status.text = getString(R.string.sample_result, items.size)
            },
        )
    }

    /** 打开图片编辑。 */
    private fun editLastOrPickThenEdit() {
        val existing = lastImageUri
        if (existing != null) {
            ZLEditImageActivity.edit(
                activity = this,
                uri = existing,
                config = ZLEditImageConfiguration.default(),
                launcher = editLauncher,
            )
            return
        }
        ZLPhotoPicker.pick(
            activity = this,
            config = ZLPhotoConfiguration.images(1, allowEdit = false),
            onCancel = {
                Toast.makeText(this, R.string.sample_cancelled, Toast.LENGTH_SHORT).show()
            },
            onResult = { items ->
                val uri = items.firstOrNull()?.uri
                if (uri == null) {
                    Toast.makeText(this, R.string.sample_pick_hint, Toast.LENGTH_SHORT).show()
                    return@pick
                }
                lastImageUri = uri
                preview.setImageURI(uri)
                ZLEditImageActivity.edit(
                    activity = this,
                    uri = uri,
                    config = ZLEditImageConfiguration.default(),
                    launcher = editLauncher,
                )
            },
        )
    }
}
