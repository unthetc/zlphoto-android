package com.github.zlphotobrowser.edit.widget

import com.github.zlphotobrowser.R

/** 文字贴纸四态样式。 */
enum class ZLInputTextStyle {
    NORMAL,
    BG,
    STROKE,
    SHADOW,
    ;

    /** 循环切换到下一样式。 */
    fun next(): ZLInputTextStyle = when (this) {
        NORMAL -> BG
        BG -> STROKE
        STROKE -> SHADOW
        SHADOW -> NORMAL
    }

    /** 文字样式图标。 */
    fun iconRes(): Int = when (this) {
        NORMAL -> R.drawable.zl_input_font
        BG -> R.drawable.zl_input_font_bg
        STROKE -> R.drawable.zl_input_font_stroke
        SHADOW -> R.drawable.zl_input_font_shadow
    }

    companion object {
        /** 解析文字样式。 */
        fun fromName(name: String?): ZLInputTextStyle =
            entries.firstOrNull { it.name == name } ?: NORMAL
    }
}
