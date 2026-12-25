package com.github.zlphotobrowser.edit.util

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream

/** 合成图写 cache，返回 Uri。 */
object EditExportHelper {
    /** 写出 JPEG。 */
    fun writeCacheJpeg(context: Context, bitmap: Bitmap, quality: Int = 92): Uri? {
        val dir = File(context.cacheDir, "zl_edit").apply { mkdirs() }
        val file = File(dir, "edit_${System.currentTimeMillis()}.jpg")
        return runCatching {
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
            }
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.zlphotobrowser.fileprovider",
                file,
            )
        }.getOrNull()
    }
}
