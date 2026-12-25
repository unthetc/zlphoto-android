package com.github.zlphotobrowser.model

import android.net.Uri

/** 单条媒体结果。 */
data class ZLMediaItem(
    val uri: Uri,
    val mimeType: String,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val isVideo: Boolean = false,
    val id: Long = 0L,
    val bucketId: String = "",
    val bucketName: String = "",
    val displayName: String = "",
    val dateAddedSec: Long = 0L,
) {

    /** 选中稳定键（同 Uri）。 */
    fun selectionKey(): String = uri.toString()
}
