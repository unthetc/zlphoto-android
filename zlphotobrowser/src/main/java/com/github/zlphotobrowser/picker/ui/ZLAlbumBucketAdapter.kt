package com.github.zlphotobrowser.picker.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.picker.album.ZLAlbumBucket
import com.github.zlphotobrowser.util.ZLMediaThumbLoader

/** 相册桶列表适配器。 */
class ZLAlbumBucketAdapter(
    private val onClick: (ZLAlbumBucket) -> Unit,
) : RecyclerView.Adapter<ZLAlbumBucketAdapter.VH>() {

    private val items = ArrayList<ZLAlbumBucket>()
    private var selectedId: String = ZLAlbumBucket.ALL_BUCKET_ID

    /** 提交桶列表并标记当前选中桶。 */
    fun submit(list: List<ZLAlbumBucket>, selectedBucketId: String) {
        items.clear()
        items.addAll(list)
        selectedId = selectedBucketId
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_zl_album_bucket, parent, false)
        return VH(view)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        holder.bind(items[position], items[position].bucketId == selectedId, onClick)
    }

    /** 单行相册桶。 */
    class VH(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val cover: ImageView = itemView.findViewById(R.id.zl_bucket_cover)
        private val name: TextView = itemView.findViewById(R.id.zl_bucket_name)
        private val count: TextView = itemView.findViewById(R.id.zl_bucket_count)
        private val check: View = itemView.findViewById(R.id.zl_bucket_check)

        /** 绑封面/名称/选中。 */
        fun bind(bucket: ZLAlbumBucket, selected: Boolean, onClick: (ZLAlbumBucket) -> Unit) {
            if (bucket.coverUri != null) {
                ZLMediaThumbLoader.load(cover, bucket.coverUri)
            } else {
                cover.setImageDrawable(null)
                cover.setBackgroundColor(0xFF222222.toInt())
            }
            name.text = bucket.displayName
            count.text = itemView.context.getString(R.string.zl_album_count, bucket.count)
            check.visibility = if (selected) View.VISIBLE else View.INVISIBLE
            itemView.setOnClickListener { onClick(bucket) }
        }
    }
}
