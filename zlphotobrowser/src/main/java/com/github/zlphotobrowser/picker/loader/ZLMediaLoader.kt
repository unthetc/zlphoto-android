package com.github.zlphotobrowser.picker.loader

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.picker.album.ZLAlbumBucket

/** 相册媒体加载。 */
class ZLMediaLoader(private val context: Context) {

    private val resolver get() = context.contentResolver

    /** 加载相册桶。 */
    fun loadBuckets(allowImage: Boolean, allowVideo: Boolean): List<ZLAlbumBucket> {
        val map = LinkedHashMap<String, MutableBucket>()
        if (allowImage) accumulateBuckets(map, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        if (allowVideo) accumulateBuckets(map, MediaStore.Video.Media.EXTERNAL_CONTENT_URI)
        val allCount = map.values.sumOf { it.count }
        val allCover = map.values.firstOrNull { it.coverUri != null }?.coverUri
        val result = ArrayList<ZLAlbumBucket>(map.size + 1)
        result.add(
            ZLAlbumBucket(
                bucketId = ZLAlbumBucket.ALL_BUCKET_ID,
                displayName = context.getString(R.string.zl_album_all),
                count = allCount,
                coverUri = allCover,
            ),
        )
        map.values
            .sortedByDescending { it.count }
            .forEach { b ->
                result.add(
                    ZLAlbumBucket(
                        bucketId = b.bucketId,
                        displayName = b.displayName,
                        count = b.count,
                        coverUri = b.coverUri,
                    ),
                )
            }
        return result
    }

    /** 按桶分页加载。 */
    fun loadPage(
        bucketId: String?,
        allowImage: Boolean,
        allowVideo: Boolean,
        offset: Int,
        limit: Int,
    ): List<ZLMediaItem> {
        if (limit <= 0) return emptyList()
        return when {
            allowImage && !allowVideo ->
                queryMedia(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, false, bucketId, offset, limit)
            !allowImage && allowVideo ->
                queryMedia(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, true, bucketId, offset, limit)
            else -> {
                val need = offset + limit
                val images = queryMedia(
                    MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                    false,
                    bucketId,
                    0,
                    need,
                )
                val videos = queryMedia(
                    MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                    true,
                    bucketId,
                    0,
                    need,
                )
                (images + videos)
                    .sortedByDescending { it.dateAddedSec }
                    .drop(offset)
                    .take(limit)
            }
        }
    }

    /** 汇总相册桶。 */
    private fun accumulateBuckets(
        map: LinkedHashMap<String, MutableBucket>,
        contentUri: Uri,
    ) {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
        )
        val sort = "${MediaStore.MediaColumns.DATE_ADDED} DESC"
        resolver.query(contentUri, projection, null, null, sort)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            while (cursor.moveToNext()) {
                val bucketId = cursor.getString(bucketIdCol) ?: continue
                val bucketName = cursor.getString(bucketNameCol)
                    ?: context.getString(R.string.zl_album_unnamed)
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(contentUri, id)
                val existing = map[bucketId]
                if (existing == null) {
                    map[bucketId] = MutableBucket(bucketId, bucketName, 1, uri)
                } else {
                    existing.count += 1
                }
            }
        }
    }

    /** 查询单表媒体列表。 */
    private fun queryMedia(
        contentUri: Uri,
        isVideo: Boolean,
        bucketId: String?,
        offset: Int,
        limit: Int,
    ): List<ZLMediaItem> {
        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.WIDTH,
            MediaStore.MediaColumns.HEIGHT,
            MediaStore.MediaColumns.DURATION,
            MediaStore.MediaColumns.BUCKET_ID,
            MediaStore.MediaColumns.BUCKET_DISPLAY_NAME,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.DATE_ADDED,
        )
        val selection: String?
        val selectionArgs: Array<String>?
        if (bucketId != null && bucketId != ZLAlbumBucket.ALL_BUCKET_ID) {
            selection = "${MediaStore.MediaColumns.BUCKET_ID}=?"
            selectionArgs = arrayOf(bucketId)
        } else {
            selection = null
            selectionArgs = null
        }
        val queryArgs = Bundle().apply {
            putInt(android.content.ContentResolver.QUERY_ARG_LIMIT, limit.coerceAtLeast(1))
            putInt(android.content.ContentResolver.QUERY_ARG_OFFSET, offset.coerceAtLeast(0))
            putStringArray(
                android.content.ContentResolver.QUERY_ARG_SORT_COLUMNS,
                arrayOf(MediaStore.MediaColumns.DATE_ADDED),
            )
            putInt(
                android.content.ContentResolver.QUERY_ARG_SORT_DIRECTION,
                android.content.ContentResolver.QUERY_SORT_DIRECTION_DESCENDING,
            )
            if (selection != null) {
                putString(android.content.ContentResolver.QUERY_ARG_SQL_SELECTION, selection)
                putStringArray(
                    android.content.ContentResolver.QUERY_ARG_SQL_SELECTION_ARGS,
                    selectionArgs,
                )
            }
        }
        val items = ArrayList<ZLMediaItem>()
        resolver.query(contentUri, projection, queryArgs, null)?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
            val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
            val wCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.WIDTH)
            val hCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.HEIGHT)
            val durCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DURATION)
            val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_ID)
            val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.BUCKET_DISPLAY_NAME)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_ADDED)
            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val uri = ContentUris.withAppendedId(contentUri, id)
                val mime = cursor.getString(mimeCol) ?: if (isVideo) "video/*" else "image/*"
                items.add(
                    ZLMediaItem(
                        uri = uri,
                        mimeType = mime,
                        width = cursor.getInt(wCol),
                        height = cursor.getInt(hCol),
                        durationMs = if (isVideo) cursor.getLong(durCol) else 0L,
                        isVideo = isVideo,
                        id = id,
                        bucketId = cursor.getString(bucketIdCol).orEmpty(),
                        bucketName = cursor.getString(bucketNameCol).orEmpty(),
                        displayName = cursor.getString(nameCol).orEmpty(),
                        dateAddedSec = cursor.getLong(dateCol),
                    ),
                )
            }
        }
        return items
    }

    /** 桶聚合临时结构。 */
    private class MutableBucket(
        val bucketId: String,
        val displayName: String,
        var count: Int,
        var coverUri: Uri?,
    )
}
