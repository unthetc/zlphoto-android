package com.github.zlphotobrowser.picker.album

import android.net.Uri

/** 相册桶。 */
data class ZLAlbumBucket(
    val bucketId: String,
    val displayName: String,
    val count: Int,
    val coverUri: Uri? = null,
) {

    companion object {
        /** 全部相册 id。 */
        const val ALL_BUCKET_ID = "__zl_all__"
    }

    /** 是否「全部」桶。 */
    fun isAll(): Boolean = bucketId == ALL_BUCKET_ID
}
