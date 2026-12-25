package com.github.zlphotobrowser

import android.app.Activity
import com.github.zlphotobrowser.config.ZLPhotoConfiguration
import com.github.zlphotobrowser.model.ZLMediaItem
import com.github.zlphotobrowser.picker.session.ZLPickerSessionStore
import com.github.zlphotobrowser.picker.ui.ZLAlbumActivity
import com.github.zlphotobrowser.util.ZLPickResult
import com.github.zlphotobrowser.util.ZLResultBridge

/** 公开选图入口。 */
object ZLPhotoPicker {

    /** 打开选图。 */
    @JvmStatic
    @JvmOverloads
    fun pick(
        activity: Activity,
        config: ZLPhotoConfiguration = ZLPhotoConfiguration(),
        onCancel: () -> Unit = {},
        onResult: (List<ZLMediaItem>) -> Unit,
    ) {
        val requestId = ZLPickerSessionStore.create(config)
        ZLResultBridge.register(requestId, onCancel, onResult)
        activity.startActivity(ZLAlbumActivity.createIntent(activity, requestId))
    }

    /** 打开选图并回传勾选状态。 */
    @JvmStatic
    @JvmOverloads
    fun pickWithOutcome(
        activity: Activity,
        config: ZLPhotoConfiguration = ZLPhotoConfiguration(),
        onCancel: () -> Unit = {},
        onResult: (ZLPickResult) -> Unit,
    ) {
        val requestId = ZLPickerSessionStore.create(config)
        ZLResultBridge.registerWithOutcome(requestId, onCancel, onResult)
        activity.startActivity(ZLAlbumActivity.createIntent(activity, requestId))
    }
}
