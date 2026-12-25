package com.github.zlphotobrowser.picker.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.util.ZLMediaThumbLoader

/** 预览底栏胶卷条。 */
class ZLPreviewThumbAdapter(
    private val onClick: (ZLMediaItem) -> Unit,
) : RecyclerView.Adapter<ZLPreviewThumbAdapter.VH>() {

    private val items = ArrayList<ZLMediaItem>()
    private var currentKey: String? = null

    /** 提交已选列表与当前高亮项。 */
    fun submit(list: List<ZLMediaItem>, current: ZLMediaItem?) {
        items.clear()
        items.addAll(list)
        currentKey = current?.selectionKey()
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_zl_preview_thumb, parent, false)
        return VH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position], items[position].selectionKey() == currentKey, onClick)
    }

    /** 胶卷缩略格。 */
    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val thumb: ImageView = itemView.findViewById(R.id.zl_thumb)
        private val border: View = itemView.findViewById(R.id.zl_border)

        /** 绑缩略与选中框。 */
        fun bind(item: ZLMediaItem, selected: Boolean, onClick: (ZLMediaItem) -> Unit) {
            ZLMediaThumbLoader.load(thumb, item.uri, crossfade = false)
            border.visibility = if (selected) View.VISIBLE else View.GONE
            itemView.setOnClickListener { onClick(item) }
        }
    }
}
