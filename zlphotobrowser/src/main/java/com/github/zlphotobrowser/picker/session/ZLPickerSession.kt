package com.github.zlphotobrowser.picker.session

import com.github.zlphotobrowser.config.ZLPhotoConfiguration
import com.github.zlphotobrowser.model.ZLMediaItem
import java.util.Locale
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

/** 单次选图会话。 */
class ZLPickerSession(
    val requestId: String,
    val config: ZLPhotoConfiguration,
) {
    private val selectedOrder = LinkedHashMap<String, ZLMediaItem>()

    /** 底栏勾选状态。 */
    var bottomToggleOn: Boolean = config.bottomToggle?.defaultOn ?: false
        private set

    /** 最近 toggle 失败原因。 */
    var lastDenyReason: ZLSelectionDenyReason = ZLSelectionDenyReason.NONE
        private set

    /** 预览用媒体快照（当前桶）。 */
    var previewMedia: List<ZLMediaItem> = emptyList()

    /** 已选列表（选中先后）。 */
    fun selectedItems(): List<ZLMediaItem> = selectedOrder.values.toList()

    /** 已选条数。 */
    fun selectedCount(): Int = selectedOrder.size

    /** 已选视频条数。 */
    fun selectedVideoCount(): Int = selectedOrder.values.count { it.isVideo }

    /** 选中序号。 */
    fun selectionIndex(item: ZLMediaItem): Int {
        val key = item.selectionKey()
        val idx = selectedOrder.keys.indexOf(key)
        return if (idx >= 0) idx + 1 else 0
    }

    /** 是否已在选中表。 */
    fun isSelected(item: ZLMediaItem): Boolean = selectedOrder.containsKey(item.selectionKey())

    /** 切换底栏勾选项。 */
    fun setBottomToggleOn(on: Boolean) {
        bottomToggleOn = on
    }

    /** 清空已选。 */
    fun clearSelection() {
        selectedOrder.clear()
        lastDenyReason = ZLSelectionDenyReason.NONE
    }

    /** 仅选中一项（先清空）。 */
    fun selectOnly(item: ZLMediaItem): Boolean {
        clearSelection()
        return toggle(item)
    }

    /** 切换选中。 */
    fun toggle(item: ZLMediaItem): Boolean {
        val key = item.selectionKey()
        if (selectedOrder.containsKey(key)) {
            selectedOrder.remove(key)
            lastDenyReason = ZLSelectionDenyReason.NONE
            return true
        }
        if (selectedOrder.size >= config.maxSelectCount) {
            lastDenyReason = ZLSelectionDenyReason.LIMIT
            return false
        }
        if (!config.allowSelectGif && item.isGif()) {
            lastDenyReason = ZLSelectionDenyReason.GIF
            return false
        }
        if (config.mutualExclusionImageVideo && selectedOrder.isNotEmpty()) {
            val firstVideo = selectedOrder.values.first().isVideo
            if (firstVideo != item.isVideo) {
                lastDenyReason = ZLSelectionDenyReason.MUTUAL_EXCLUSION
                return false
            }
        }
        if (item.isVideo && selectedVideoCount() >= config.maxVideoSelectCount) {
            lastDenyReason = ZLSelectionDenyReason.VIDEO_COUNT
            return false
        }
        if (!canSelectVideoDuration(item)) {
            lastDenyReason = ZLSelectionDenyReason.VIDEO_DURATION
            return false
        }
        selectedOrder[key] = item
        lastDenyReason = ZLSelectionDenyReason.NONE
        return true
    }

    /** 视频时长是否可加选。 */
    fun canSelectVideoDuration(item: ZLMediaItem): Boolean {
        val maxSec = config.maxSelectVideoDurationSec
        if (!item.isVideo || maxSec <= 0) return true
        if (item.durationMs <= 0L) return true
        return item.durationMs <= maxSec * 1000L
    }

    /** 更新已选编辑结果。 */
    fun replaceUri(oldKey: String, newItem: ZLMediaItem) {
        if (!selectedOrder.containsKey(oldKey)) {
            selectedOrder[newItem.selectionKey()] = newItem
            return
        }
        val rebuilt = LinkedHashMap<String, ZLMediaItem>()
        for ((k, v) in selectedOrder) {
            if (k == oldKey) {
                rebuilt[newItem.selectionKey()] = newItem
            } else {
                rebuilt[k] = v
            }
        }
        selectedOrder.clear()
        selectedOrder.putAll(rebuilt)
    }

    /** 预览快照替换一项。 */
    fun replaceInPreview(oldKey: String, newItem: ZLMediaItem) {
        previewMedia = previewMedia.map { if (it.selectionKey() == oldKey) newItem else it }
        if (selectedOrder.containsKey(oldKey)) {
            replaceUri(oldKey, newItem)
        }
    }
}

/** 是否 GIF。 */
fun ZLMediaItem.isGif(): Boolean {
    val mime = mimeType.lowercase(Locale.US)
    if (mime.contains("gif")) return true
    val path = uri.toString().lowercase(Locale.US)
    return path.endsWith(".gif")
}

/** 进程内会话表。 */
object ZLPickerSessionStore {

    private val sessions = ConcurrentHashMap<String, ZLPickerSession>()

    /** 建会话，返回 requestId。 */
    fun create(config: ZLPhotoConfiguration): String {
        val id = UUID.randomUUID().toString()
        sessions[id] = ZLPickerSession(id, config)
        return id
    }

    /** 取会话。 */
    fun get(requestId: String): ZLPickerSession? = sessions[requestId]

    /** 移除会话。 */
    fun remove(requestId: String) {
        sessions.remove(requestId)
    }
}
