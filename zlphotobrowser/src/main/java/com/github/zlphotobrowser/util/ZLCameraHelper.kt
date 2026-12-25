package com.github.zlphotobrowser.util

import android.app.Activity
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.provider.MediaStore
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 系统相机。 */
object ZLCameraHelper {

    /** 拍摄结果。 */
    data class CaptureRequest(
        val intent: Intent,
        val outputUri: Uri,
        val isVideo: Boolean,
    )

    /** 拍照 Intent。 */
    fun createImageCapture(activity: Activity): CaptureRequest? {
        val name = "ZL_" + stamp() + ".jpg"
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/ZLPhotoBrowser")
        }
        val uri = activity.contentResolver.insert(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            values,
        ) ?: return null
        val intent = Intent(MediaStore.ACTION_IMAGE_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return CaptureRequest(intent, uri, isVideo = false)
    }

    /** 录像 Intent。 */
    fun createVideoCapture(activity: Activity): CaptureRequest? {
        val name = "ZL_" + stamp() + ".mp4"
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/ZLPhotoBrowser")
        }
        val uri = activity.contentResolver.insert(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            values,
        ) ?: return null
        val intent = Intent(MediaStore.ACTION_VIDEO_CAPTURE).apply {
            putExtra(MediaStore.EXTRA_OUTPUT, uri)
            putExtra(MediaStore.EXTRA_VIDEO_QUALITY, 1)
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return CaptureRequest(intent, uri, isVideo = true)
    }

        /** 选择拍照或录像。 */
    fun createCaptureForConfig(
        activity: Activity,
        allowImage: Boolean,
        allowVideo: Boolean,
    ): CaptureRequest? {
        return when {
            allowVideo && !allowImage -> createVideoCapture(activity)
            else -> createImageCapture(activity)
        }
    }

    private fun stamp(): String =
        SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
}
