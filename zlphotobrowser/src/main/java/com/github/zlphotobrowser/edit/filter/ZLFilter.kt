package com.github.zlphotobrowser.edit.filter

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint

/** 色矩阵滤镜。 */
data class ZLFilter(
    val id: String,
    val nameResKey: String,
    private val matrixFactory: (() -> ColorMatrix)? = null,
) {
    /** 应用滤镜。 */
    fun apply(source: Bitmap): Bitmap {
        val factory = matrixFactory ?: return source
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        paint.colorFilter = ColorMatrixColorFilter(factory())
        canvas.drawBitmap(source, 0f, 0f, paint)
        return out
    }

    /** 是否原图滤镜。 */
    fun isNormal(): Boolean = matrixFactory == null

    companion object {
        val NORMAL = ZLFilter("normal", "zl_edit_filter_normal")

        /** 内置滤镜列表。 */
        fun defaults(): List<ZLFilter> = listOf(
            NORMAL,
            ZLFilter("chrome", "zl_edit_filter_chrome") {
                ColorMatrix().apply {
                    setSaturation(1.25f)
                    postConcat(contrastMatrix(1.15f))
                }
            },
            ZLFilter("fade", "zl_edit_filter_fade") {
                ColorMatrix().apply {
                    setSaturation(0.7f)
                    postConcat(brightnessMatrix(0.08f))
                }
            },
            ZLFilter("instant", "zl_edit_filter_instant") {
                ColorMatrix(
                    floatArrayOf(
                        1.2f, 0.1f, 0.1f, 0f, 10f,
                        0.05f, 1.1f, 0.05f, 0f, 5f,
                        0.05f, 0.05f, 0.9f, 0f, 0f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            },
            ZLFilter("process", "zl_edit_filter_process") {
                ColorMatrix(
                    floatArrayOf(
                        0.9f, 0.1f, 0.2f, 0f, 0f,
                        0.1f, 1.0f, 0.1f, 0f, 0f,
                        0.2f, 0.1f, 1.1f, 0f, 20f,
                        0f, 0f, 0f, 1f, 0f,
                    ),
                )
            },
            ZLFilter("transfer", "zl_edit_filter_transfer") {
                ColorMatrix().apply {
                    setSaturation(1.15f)
                    postConcat(
                        ColorMatrix(
                            floatArrayOf(
                                1.1f, 0.1f, 0f, 0f, 15f,
                                0.05f, 1.0f, 0.05f, 0f, 5f,
                                0f, 0.05f, 0.9f, 0f, 0f,
                                0f, 0f, 0f, 1f, 0f,
                            ),
                        ),
                    )
                }
            },
            ZLFilter("sepia", "zl_edit_filter_sepia") {
                ColorMatrix().apply {
                    setSaturation(0f)
                    postConcat(
                        ColorMatrix(
                            floatArrayOf(
                                1f, 0f, 0f, 0f, 40f,
                                0f, 1f, 0f, 0f, 20f,
                                0f, 0f, 1f, 0f, -20f,
                                0f, 0f, 0f, 1f, 0f,
                            ),
                        ),
                    )
                }
            },
            ZLFilter("mono", "zl_edit_filter_mono") {
                ColorMatrix().apply { setSaturation(0f) }
            },
        )

        private fun contrastMatrix(contrast: Float): ColorMatrix {
            val scale = contrast
            val translate = (-0.5f * scale + 0.5f) * 255f
            return ColorMatrix(
                floatArrayOf(
                    scale, 0f, 0f, 0f, translate,
                    0f, scale, 0f, 0f, translate,
                    0f, 0f, scale, 0f, translate,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }

        private fun brightnessMatrix(value: Float): ColorMatrix {
            val t = value * 255f
            return ColorMatrix(
                floatArrayOf(
                    1f, 0f, 0f, 0f, t,
                    0f, 1f, 0f, 0f, t,
                    0f, 0f, 1f, 0f, t,
                    0f, 0f, 0f, 1f, 0f,
                ),
            )
        }
    }
}
