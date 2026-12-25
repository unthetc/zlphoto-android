package com.github.zlphotobrowser.edit.util

import android.graphics.ColorMatrix
import com.github.zlphotobrowser.edit.model.ZLAdjustStatus

/** 调色转色矩阵。 */
object ColorMatrixHelper {
    /** 调色参数范围。 */
    fun fromAdjust(status: ZLAdjustStatus): ColorMatrix {
        val brightness = status.brightness
        val contrast = status.contrast
        val saturation = status.saturation
        val b = brightness * 255f
        // 对比度映射。
        val c = 1f + contrast
        val translate = (-0.5f * c + 0.5f) * 255f + b
        val contrastMatrix = ColorMatrix(
            floatArrayOf(
                c, 0f, 0f, 0f, translate,
                0f, c, 0f, 0f, translate,
                0f, 0f, c, 0f, translate,
                0f, 0f, 0f, 1f, 0f,
            ),
        )
        val sat = ColorMatrix().apply { setSaturation((1f + saturation).coerceAtLeast(0f)) }
        sat.postConcat(contrastMatrix)
        return sat
    }
}
