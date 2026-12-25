package com.github.zlphotobrowser.util

import com.github.zlphotobrowser.model.ZLMediaItem
import java.util.concurrent.ConcurrentHashMap

/** 选图完成结果（含底栏勾选态）。 */
data class ZLPickResult(
    val items: List<ZLMediaItem>,
    val bottomToggleOn: Boolean = false,
)

/** 选图结果回调桥。 */
object ZLResultBridge {

    /** 单次选图的取消/完成回调。 */
    private data class Pending(
        val onCancel: () -> Unit,
        val onResult: (ZLPickResult) -> Unit,
    )

    private val pending = ConcurrentHashMap<String, Pending>()

    /** 注册回调。 */
    fun register(
        requestId: String,
        onCancel: () -> Unit,
        onResult: (List<ZLMediaItem>) -> Unit,
    ) {
        pending[requestId] = Pending(onCancel) { outcome -> onResult(outcome.items) }
    }

    /** 交付选中结果。 */
    fun registerWithOutcome(
        requestId: String,
        onCancel: () -> Unit,
        onResult: (ZLPickResult) -> Unit,
    ) {
        pending[requestId] = Pending(onCancel, onResult)
    }

    /** 交付选中结果并清除寄存。 */
    fun deliverResult(requestId: String, items: List<ZLMediaItem>, bottomToggleOn: Boolean = false) {
        pending.remove(requestId)?.onResult?.invoke(ZLPickResult(items, bottomToggleOn))
    }

    /** 交付取消并清除寄存。 */
    fun deliverCancel(requestId: String) {
        pending.remove(requestId)?.onCancel?.invoke()
    }

    /** 丢弃未交付回调。 */
    fun clear(requestId: String) {
        pending.remove(requestId)
    }
}
