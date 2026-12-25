package com.github.zlphotobrowser.config

import android.graphics.Color
import androidx.annotation.ColorInt
import java.io.Serializable

/** 图编配置。 */
data class ZLEditImageConfiguration(
    val tools: Set<EditTool> = EditTool.entries.toSet(),
    val forceSquareClip: Boolean = false,
    /** 仅裁剪工具时进页直开裁剪。 */
    val showClipDirectlyIfOnlyHasClipTool: Boolean = false,
    @ColorInt val defaultColors: List<Int> = DEFAULT_COLORS,
    @ColorInt val defaultDrawColor: Int = Color.rgb(249, 80, 81),
    /** 强调色（完成钮/滤镜选中）。 */
    @ColorInt val accentColor: Int = ZLPhotoUIConfiguration.DEFAULT_THEME_COLOR,
) : Serializable {
    /** 底栏可展示的编辑工具。 */
    enum class EditTool {
        DRAW,
        CLIP,
        TEXT,
        MOSAIC,
        FILTER,
        ADJUST,
    }

    /** 直开裁剪页。 */
    fun shouldOpenClipDirectly(): Boolean =
        showClipDirectlyIfOnlyHasClipTool && tools == setOf(EditTool.CLIP)

    companion object {
        private const val serialVersionUID = 1L

        /** 默认 11 色。 */
        val DEFAULT_COLORS: List<Int> = listOf(
            Color.WHITE,
            Color.BLACK,
            Color.rgb(249, 80, 81),
            Color.rgb(248, 156, 59),
            Color.rgb(255, 195, 0),
            Color.rgb(145, 211, 0),
            Color.rgb(0, 193, 94),
            Color.rgb(16, 173, 254),
            Color.rgb(16, 132, 236),
            Color.rgb(99, 103, 240),
            Color.rgb(127, 127, 127),
        )

        /** 全工具默认配置。 */
        @JvmStatic
        fun default(): ZLEditImageConfiguration = ZLEditImageConfiguration()

        /** 头像裁剪配置。 */
        @JvmStatic
        fun avatar(): ZLEditImageConfiguration = ZLEditImageConfiguration(
            tools = setOf(EditTool.CLIP),
            forceSquareClip = true,
            showClipDirectlyIfOnlyHasClipTool = true,
        )
    }
}
