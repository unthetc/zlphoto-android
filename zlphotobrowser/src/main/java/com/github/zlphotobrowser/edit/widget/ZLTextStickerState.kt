package com.github.zlphotobrowser.edit.widget

import androidx.annotation.ColorInt

/** 文字贴纸快照。 */
data class ZLTextStickerState(
    val id: Long,
    val text: String,
    @ColorInt val color: Int,
    val style: ZLInputTextStyle = ZLInputTextStyle.NORMAL,
    val centerXNorm: Float,
    val centerYNorm: Float,
    val scale: Float = 1f,
    val rotation: Float = 0f,
)
