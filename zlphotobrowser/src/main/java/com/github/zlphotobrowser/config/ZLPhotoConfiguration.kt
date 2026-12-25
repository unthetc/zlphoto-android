package com.github.zlphotobrowser.config

import java.io.Serializable

/** 选图/预览行为配置。 */
data class ZLPhotoConfiguration(
    /** 最多可选数量（≥1）。 */
    val maxSelectCount: Int = 9,
    /** 允许选图。 */
    val allowImage: Boolean = true,
    /** 允许选视频。 */
    val allowVideo: Boolean = true,
    /** 显示系统相机入口。 */
    val allowTakePhoto: Boolean = true,
    /** 预览显示编辑入口。 */
    val allowEdit: Boolean = true,
    /** 单选点缩略图进编辑。 */
    val editAfterSelectThumbnailImage: Boolean = false,
    /** 图视频互斥。 */
    val mutualExclusionImageVideo: Boolean = true,
    /** 视频最长秒数。 */
    val maxSelectVideoDurationSec: Int = DEFAULT_MAX_VIDEO_DURATION_SEC,
    /** 最多可选视频条数。 */
    val maxVideoSelectCount: Int = 1,
    /** 允许选 GIF。 */
    val allowSelectGif: Boolean = true,
    /** 品牌 UI。 */
    val ui: ZLPhotoUIConfiguration = ZLPhotoUIConfiguration.default(),
    /** 预览进图编配置。 */
    val editImageConfiguration: ZLEditImageConfiguration = ZLEditImageConfiguration.default(),
    /** 底栏勾选项。 */
    val bottomToggle: ZLBottomToggleOption? = null,
) : Serializable {

    init {
        require(maxSelectCount >= 1) { "maxSelectCount must be >= 1" }
        require(maxVideoSelectCount >= 1) { "maxVideoSelectCount must be >= 1" }
        require(allowImage || allowVideo) { "at least one of allowImage/allowVideo must be true" }
    }

    companion object {
        private const val serialVersionUID = 1L

        /** 默认最长视频 120 秒。 */
        const val DEFAULT_MAX_VIDEO_DURATION_SEC: Int = 120

        /** 仅图片多选。 */
        @JvmStatic
        fun images(maxSelectCount: Int = 9, allowEdit: Boolean = true): ZLPhotoConfiguration {
            return ZLPhotoConfiguration(
                maxSelectCount = maxSelectCount.coerceAtLeast(1),
                allowImage = true,
                allowVideo = false,
                allowTakePhoto = true,
                allowEdit = allowEdit,
                mutualExclusionImageVideo = true,
                allowSelectGif = true,
            )
        }

        /** 仅视频（默认单选）。 */
        @JvmStatic
        fun videos(maxSelectCount: Int = 1): ZLPhotoConfiguration {
            val n = maxSelectCount.coerceAtLeast(1)
            return ZLPhotoConfiguration(
                maxSelectCount = n,
                allowImage = false,
                allowVideo = true,
                allowTakePhoto = true,
                allowEdit = false,
                mutualExclusionImageVideo = true,
                maxVideoSelectCount = n,
                allowSelectGif = false,
            )
        }

        /** 图视频混选。 */
        @JvmStatic
        fun mixed(maxSelectCount: Int = 9, allowEdit: Boolean = true): ZLPhotoConfiguration {
            val n = maxSelectCount.coerceAtLeast(1)
            return ZLPhotoConfiguration(
                maxSelectCount = n,
                allowImage = true,
                allowVideo = true,
                allowTakePhoto = true,
                allowEdit = allowEdit,
                mutualExclusionImageVideo = false,
                maxVideoSelectCount = n,
                allowSelectGif = true,
            )
        }

        /** 图视频互斥。 */
        @JvmStatic
        fun imagesOrVideo(maxImages: Int = 9, allowEdit: Boolean = true): ZLPhotoConfiguration {
            return ZLPhotoConfiguration(
                maxSelectCount = maxImages.coerceAtLeast(1),
                allowImage = true,
                allowVideo = true,
                allowTakePhoto = true,
                allowEdit = allowEdit,
                mutualExclusionImageVideo = true,
                maxVideoSelectCount = 1,
                allowSelectGif = true,
            )
        }
    }
}
