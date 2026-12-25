package com.github.zlphotobrowser.util

import android.content.ContentResolver
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import android.provider.MediaStore
import android.util.Size
import android.widget.ImageView
import coil.ImageLoader
import coil.decode.DataSource
import coil.fetch.DrawableResult
import coil.fetch.Fetcher
import coil.load
import coil.request.Options
import coil.size.Dimension
import coil.size.Size as CoilSize
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** 缩略图加载。 */
internal object ZLMediaThumbLoader {
    @Volatile
    private var loader: ImageLoader? = null

    /** 缩略图 ImageLoader。 */
    fun imageLoader(context: android.content.Context): ImageLoader {
        loader?.let { return it }
        return synchronized(this) {
            loader ?: ImageLoader.Builder(context.applicationContext)
                .components { add(MediaStoreThumbFetcher.Factory()) }
                .build()
                .also { loader = it }
        }
    }

    /** 网格/桶/胶卷条缩略图。 */
    fun load(imageView: ImageView, uri: Uri?, crossfade: Boolean = true) {
        if (uri == null) {
            imageView.setImageDrawable(null)
            return
        }
        imageView.load(uri, imageLoader(imageView.context)) {
            crossfade(crossfade)
        }
    }

    /** 加载预览图。 */
    fun loadPreview(imageView: ImageView, uri: Uri, isVideo: Boolean) {
        if (isVideo) {
            load(imageView, uri, crossfade = true)
        } else {
            imageView.load(uri) { crossfade(true) }
        }
    }
}

/** 读取系统缩略图。 */
private class MediaStoreThumbFetcher(
    private val data: Uri,
    private val options: Options,
) : Fetcher {
    override suspend fun fetch(): DrawableResult {
        val px = options.size.toThumbPx()
        val bitmap = withContext(Dispatchers.IO) {
            options.context.contentResolver.loadThumbnail(data, Size(px, px), null)
        }
        return DrawableResult(
            drawable = BitmapDrawable(options.context.resources, bitmap),
            isSampled = true,
            dataSource = DataSource.DISK,
        )
    }

    /** 拦截媒体 Uri。 */
    class Factory : Fetcher.Factory<Uri> {
        override fun create(data: Uri, options: Options, imageLoader: ImageLoader): Fetcher? {
            if (data.scheme != ContentResolver.SCHEME_CONTENT) return null
            val auth = data.authority ?: return null
            if (auth != MediaStore.AUTHORITY && !auth.contains("media", ignoreCase = true)) {
                return null
            }
            return MediaStoreThumbFetcher(data, options)
        }
    }
}

/** Coil Size → 缩略边长。 */
private fun CoilSize.toThumbPx(): Int {
    val w = (width as? Dimension.Pixels)?.px
    val h = (height as? Dimension.Pixels)?.px
    val edge = maxOf(w ?: 0, h ?: 0)
    return if (edge > 0) edge.coerceIn(64, 1024) else 512
}
