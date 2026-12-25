package com.github.zlphotobrowser.picker.ui

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.VideoView
import androidx.recyclerview.widget.RecyclerView
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.util.ZLMediaThumbLoader

/** 预览分页。 */
class ZLPreviewPagerAdapter : RecyclerView.Adapter<ZLPreviewPagerAdapter.VH>() {

    private val items = ArrayList<ZLMediaItem>()
    private var playingHolder: VH? = null

    /** 提交预览媒体列表。 */
    fun submit(list: List<ZLMediaItem>) {
        pausePlaying()
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    /** 按下标取项。 */
    fun getItem(position: Int): ZLMediaItem? = items.getOrNull(position)

    /** 整表替换预览列表。 */
    fun replaceAll(list: List<ZLMediaItem>) {
        submit(list)
    }

    /** 切页/离屏时停播。 */
    fun pausePlaying() {
        playingHolder?.resetPlayback()
        playingHolder = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_zl_preview_page, parent, false)
        return VH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position]) { vh ->
            if (playingHolder !== vh) {
                pausePlaying()
                playingHolder = vh
            }
        }
    }

    override fun onViewRecycled(holder: VH) {
        if (playingHolder === holder) {
            playingHolder = null
        }
        holder.resetPlayback()
        super.onViewRecycled(holder)
    }

    override fun onViewDetachedFromWindow(holder: VH) {
        if (playingHolder === holder) {
            playingHolder = null
        }
        holder.resetPlayback()
        super.onViewDetachedFromWindow(holder)
    }

    /** 单页：图 / 视频点播。 */
    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val image: ImageView = itemView.findViewById(R.id.zl_preview_image)
        private val video: VideoView = itemView.findViewById(R.id.zl_preview_video)
        private val play: ImageView = itemView.findViewById(R.id.zl_preview_play)
        private var isVideo: Boolean = false

        /** 绑定预览项。 */
        fun bind(item: ZLMediaItem, onStartPlay: (VH) -> Unit) {
            resetPlayback()
            isVideo = item.isVideo
            image.visibility = View.VISIBLE
            ZLMediaThumbLoader.loadPreview(image, item.uri, item.isVideo)
            if (item.isVideo) {
                play.visibility = View.VISIBLE
                play.setOnClickListener { startPlayback(item.uri, onStartPlay) }
                image.setOnClickListener { startPlayback(item.uri, onStartPlay) }
                video.setOnClickListener { resetPlayback() }
            } else {
                play.visibility = View.GONE
                play.setOnClickListener(null)
                image.setOnClickListener(null)
                video.setOnClickListener(null)
            }
        }

        /** 开始播放视频。 */
        private fun startPlayback(uri: Uri, onStartPlay: (VH) -> Unit) {
            if (!isVideo) return
            onStartPlay(this)
            try {
                video.setOnCompletionListener {
                    resetPlayback()
                }
                video.setOnErrorListener { _, _, _ ->
                    resetPlayback()
                    true
                }
                video.setVideoURI(uri)
                image.visibility = View.GONE
                play.visibility = View.GONE
                video.visibility = View.VISIBLE
                video.setOnPreparedListener { mp ->
                    mp.isLooping = false
                    video.start()
                }
            } catch (_: Exception) {
                resetPlayback()
            }
        }

        /** 停播并回到海报态。 */
        fun resetPlayback() {
            try {
                if (video.isPlaying) {
                    video.stopPlayback()
                } else {
                    video.suspend()
                }
            } catch (_: Exception) {
            }
            video.setOnCompletionListener(null)
            video.setOnErrorListener(null)
            video.setOnPreparedListener(null)
            video.visibility = View.GONE
            image.visibility = View.VISIBLE
            if (isVideo) {
                play.visibility = View.VISIBLE
            } else {
                play.visibility = View.GONE
            }
        }
    }
}
