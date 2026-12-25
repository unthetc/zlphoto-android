package com.github.zlphotobrowser.edit.editor

import com.github.zlphotobrowser.edit.filter.ZLFilter
import com.github.zlphotobrowser.edit.model.ZLAdjustStatus
import com.github.zlphotobrowser.edit.model.ZLClipStatus
import com.github.zlphotobrowser.edit.path.DrawPath
import com.github.zlphotobrowser.edit.path.MosaicPath
import com.github.zlphotobrowser.edit.widget.ZLTextStickerState

/** 编辑动作。 */
sealed class ZLEditorAction {
    data class Draw(val path: DrawPath) : ZLEditorAction()
    data class Eraser(val removed: List<DrawPath>) : ZLEditorAction()
    data class Clip(val oldStatus: ZLClipStatus, val newStatus: ZLClipStatus) : ZLEditorAction()
    data class Sticker(
        val oldState: ZLTextStickerState?,
        val newState: ZLTextStickerState?,
    ) : ZLEditorAction()
    data class Mosaic(val path: MosaicPath) : ZLEditorAction()
    data class Filter(val oldFilter: ZLFilter, val newFilter: ZLFilter) : ZLEditorAction()
    data class Adjust(val oldStatus: ZLAdjustStatus, val newStatus: ZLAdjustStatus) : ZLEditorAction()
}

/** action 栈变更回调。 */
interface ZLEditorManagerListener {
    /** undo/redo 可用性变化。 */
    fun onActionsUpdated(canUndo: Boolean, canRedo: Boolean)

    /** 撤销回放一条。 */
    fun onUndo(action: ZLEditorAction)

    /** 重做回放一条。 */
    fun onRedo(action: ZLEditorAction)
}

/** 撤销重做栈。 */
class ZLEditorManager {
    private val actions = mutableListOf<ZLEditorAction>()
    private val redoActions = mutableListOf<ZLEditorAction>()

    var listener: ZLEditorManagerListener? = null

    /** 可否 undo。 */
    fun canUndo(): Boolean = actions.isNotEmpty()

    /** 可否 redo。 */
    fun canRedo(): Boolean = actions.size < redoActions.size

    /** 压入编辑动作。 */
    fun storeAction(action: ZLEditorAction) {
        actions.add(action)
        redoActions.clear()
        redoActions.addAll(actions)
        notifyUpdated()
    }

    /** 弹出并回放最近一条。 */
    fun undo() {
        val action = actions.removeLastOrNull() ?: return
        listener?.onUndo(action)
        notifyUpdated()
    }

    /** 从 redo 恢复下一条。 */
    fun redo() {
        if (actions.size >= redoActions.size) return
        val action = redoActions[actions.size]
        actions.add(action)
        listener?.onRedo(action)
        notifyUpdated()
    }

    /** 清空栈。 */
    fun clear() {
        actions.clear()
        redoActions.clear()
        notifyUpdated()
    }

    private fun notifyUpdated() {
        listener?.onActionsUpdated(canUndo(), canRedo())
    }
}
