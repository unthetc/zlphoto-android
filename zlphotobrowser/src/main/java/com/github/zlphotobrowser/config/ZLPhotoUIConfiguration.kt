package com.github.zlphotobrowser.config

import android.graphics.Color
import androidx.annotation.ColorInt
import java.io.Serializable

/** 选图/预览品牌 UI。 */
data class ZLPhotoUIConfiguration(
    /** 强调色。 */
    @ColorInt val themeColor: Int = DEFAULT_THEME_COLOR,
    /** 角标内序号文字色。 */
    @ColorInt val indexLabelTextColor: Int = Color.WHITE,
    /** 选中角标是否显示序号。 */
    val showIndexOnSelectBtn: Boolean = true,
) : Serializable {

    companion object {
        private const val serialVersionUID = 1L

        /** 默认主题色 #07C160。 */
        @ColorInt
        @JvmField
        val DEFAULT_THEME_COLOR: Int = Color.rgb(7, 193, 96)

        /** 默认 UI。 */
        @JvmStatic
        fun default(): ZLPhotoUIConfiguration = ZLPhotoUIConfiguration()
    }
}
