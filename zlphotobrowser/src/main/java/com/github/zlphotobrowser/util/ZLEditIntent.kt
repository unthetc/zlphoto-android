package com.github.zlphotobrowser.util

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build

/** 图编 Intent 约定。 */
object ZLEditIntent {

    const val ACTIVITY_CLASS = "com.github.zlphotobrowser.edit.ui.ZLEditImageActivity"
    const val EXTRA_URI = "extra_uri"
    const val EXTRA_RESULT_URI = "extra_result_uri"

    /** 图编 Intent。 */
    fun createEditIntent(activity: Activity, uri: Uri): Intent {
        return Intent().apply {
            setClassName(activity, ACTIVITY_CLASS)
            putExtra(EXTRA_URI, uri)
        }
    }

    /** 读取编辑结果。 */
    fun resultUri(data: Intent?): Uri? {
        if (data == null) return null
        return if (Build.VERSION.SDK_INT >= 33) {
            data.getParcelableExtra(EXTRA_RESULT_URI, Uri::class.java)
        } else {
            @Suppress("DEPRECATION")
            data.getParcelableExtra(EXTRA_RESULT_URI)
        }
    }
}
