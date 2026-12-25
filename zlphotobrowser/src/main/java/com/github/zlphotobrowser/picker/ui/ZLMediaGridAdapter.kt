package com.github.zlphotobrowser.picker.ui

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.picker.session.ZLPickerSession
import com.github.zlphotobrowser.util.ZLMediaThumbLoader
import java.util.Locale
import java.util.concurrent.TimeUnit

/** 相册网格（首格拍摄+角标）。 */
class ZLMediaGridAdapter(
    private val session: ZLPickerSession,
    private val showCamera: Boolean,
    private val onCameraClick: () -> Unit,
    private val onItemClick: (ZLMediaItem, Int) -> Unit,
    private val onCheckClick: (ZLMediaItem) -> Unit,
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    private val items = ArrayList<ZLMediaItem>()

    /** 全量替换当前页数据并刷新。 */
    fun submit(list: List<ZLMediaItem>) {
        items.clear()
        items.addAll(list)
        notifyDataSetChanged()
    }

    /** 追加分页。 */
    fun append(list: List<ZLMediaItem>) {
        if (list.isEmpty()) return
        val adapterStart = cameraOffset() + items.size
        items.addAll(list)
        notifyItemRangeInserted(adapterStart, list.size)
    }

        /** 刷新角标。 */
    fun notifySelectionChanged() {
        val n = items.size
        if (n == 0) return
        notifyItemRangeChanged(cameraOffset(), n, PAYLOAD_SELECTION)
    }

    /** 媒体条数。 */
    fun mediaCount(): Int = items.size

    /** 取对应媒体。 */
    fun mediaAt(adapterPosition: Int): ZLMediaItem? {
        val idx = adapterPosition - cameraOffset()
        return items.getOrNull(idx)
    }

    /** 拍摄格数量。 */
    private fun cameraOffset(): Int = if (showCamera) 1 else 0

    override fun getItemViewType(position: Int): Int {
        return if (showCamera && position == 0) TYPE_CAMERA else TYPE_MEDIA
    }

    override fun getItemCount(): Int = items.size + cameraOffset()

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        val inflater = LayoutInflater.from(parent.context)
        return if (viewType == TYPE_CAMERA) {
            CameraVH(inflater.inflate(R.layout.item_zl_media_camera, parent, false))
        } else {
            MediaVH(inflater.inflate(R.layout.item_zl_media_grid, parent, false))
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        when (holder) {
            is CameraVH -> holder.bind(onCameraClick)
            is MediaVH -> {
                val item = mediaAt(position) ?: return
                holder.bind(item, session, onItemClick, onCheckClick)
            }
        }
    }

    override fun onBindViewHolder(
        holder: RecyclerView.ViewHolder,
        position: Int,
        payloads: MutableList<Any>,
    ) {
        if (payloads.isNotEmpty() && payloads.all { it == PAYLOAD_SELECTION } && holder is MediaVH) {
            val item = mediaAt(position) ?: return
            holder.bindSelection(item, session)
            return
        }
        super.onBindViewHolder(holder, position, payloads)
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        if (holder is MediaVH) {
            holder.onRecycled()
        }
        super.onViewRecycled(holder)
    }

    /** 拍摄入口格（首位）。 */
    private class CameraVH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        /** 绑拍摄点击。 */
        fun bind(onCameraClick: () -> Unit) {
            itemView.setOnClickListener { onCameraClick() }
        }
    }

    /** 媒体缩略图格。 */
    private class MediaVH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val thumb: ImageView = itemView.findViewById(R.id.zl_thumb)
        private val badgeView: TextView = itemView.findViewById(R.id.zl_index)
        private val duration: TextView = itemView.findViewById(R.id.zl_duration)
        private val mask: View = itemView.findViewById(R.id.zl_mask)
        private var boundUri: Uri? = null

        /** 绑定网格项。 */
        fun bind(
            item: ZLMediaItem,
            session: ZLPickerSession,
            onItemClick: (ZLMediaItem, Int) -> Unit,
            onCheckClick: (ZLMediaItem) -> Unit,
        ) {
            if (boundUri != item.uri) {
                boundUri = item.uri
                ZLMediaThumbLoader.load(thumb, item.uri, crossfade = false)
            }
            bindSelection(item, session)
            if (item.isVideo && item.durationMs > 0) {
                duration.visibility = View.VISIBLE
                duration.text = formatDuration(item.durationMs)
            } else {
                duration.visibility = View.GONE
            }
            itemView.setOnClickListener { onItemClick(item, bindingAdapterPosition) }
            badgeView.setOnClickListener { onCheckClick(item) }
        }

        /** 更新选中角标。 */
        fun bindSelection(item: ZLMediaItem, session: ZLPickerSession) {
            val index = session.selectionIndex(item)
            ZLPickerChrome.bindGridSelection(badgeView, index, session.config.ui)
            mask.visibility = if (index > 0) View.VISIBLE else View.GONE
        }

        /** 回收时清 URI 标记。 */
        fun onRecycled() {
            boundUri = null
        }

        /** 格式化视频时长为 m:ss。 */
        private fun formatDuration(ms: Long): String {
            val totalSec = TimeUnit.MILLISECONDS.toSeconds(ms)
            return String.format(Locale.US, "%d:%02d", totalSec / 60, totalSec % 60)
        }
    }

    companion object {
        private const val TYPE_CAMERA = 1
        private const val TYPE_MEDIA = 2
        /** 选中态局部刷新 payload。 */
        const val PAYLOAD_SELECTION = "zl_selection"
    }
}
