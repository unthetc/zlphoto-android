package com.github.zlphotobrowser.edit.model

import android.graphics.RectF

/** 归一化裁剪框。 */
data class ZLClipStatus(
    val normalizedRect: RectF = RectF(0f, 0f, 1f, 1f),
) {
    /** 是否近似全图。 */
    fun isIdentity(): Boolean =
        normalizedRect.left <= 0.001f &&
            normalizedRect.top <= 0.001f &&
            normalizedRect.right >= 0.999f &&
            normalizedRect.bottom >= 0.999f
}
