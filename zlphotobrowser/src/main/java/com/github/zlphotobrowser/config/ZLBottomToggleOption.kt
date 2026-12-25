package com.github.zlphotobrowser.config

import java.io.Serializable

/** 相册底栏勾选项。 */
data class ZLBottomToggleOption(
    /** 勾选项文案。 */
    val title: String,
    /** 已选数 ≥ 该值时显示。 */
    val minSelectCount: Int = 1,
    /** 初始是否勾选。 */
    val defaultOn: Boolean = true,
) : Serializable {
    init {
        require(title.isNotBlank()) { "title must not be blank" }
        require(minSelectCount >= 1) { "minSelectCount must be >= 1" }
    }

    companion object {
        private const val serialVersionUID = 1L
    }
}