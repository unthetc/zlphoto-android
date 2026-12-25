package com.github.zlphotobrowser.edit.model

/** 调色状态。 */
data class ZLAdjustStatus(
    val brightness: Float = 0f,
    val contrast: Float = 0f,
    val saturation: Float = 0f,
) {
    /** 是否未调色。 */
    fun isIdentity(): Boolean =
        brightness == 0f && contrast == 0f && saturation == 0f
}
