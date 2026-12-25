package com.github.zlphotobrowser.picker.ui

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.widget.TextView
import androidx.annotation.ColorInt
import com.github.zlphotobrowser.R
import com.github.zlphotobrowser.config.ZLPhotoUIConfiguration
import com.github.zlphotobrowser.picker.session.ZLPickerSession
import com.github.zlphotobrowser.picker.session.ZLSelectionDenyReason

/** 相册/预览选中态与完成钮绑定。 */
object ZLPickerChrome {

        /** 网格角标。 */
    fun bindGridSelection(
        badgeView: TextView,
        selectionIndex: Int,
        ui: ZLPhotoUIConfiguration = ZLPhotoUIConfiguration.default(),
    ) {
        if (selectionIndex > 0) {
            badgeView.background = selectedBadgeDrawable(badgeView.context, ui.themeColor)
            badgeView.setTextColor(ui.indexLabelTextColor)
            badgeView.text = if (ui.showIndexOnSelectBtn) selectionIndex.toString() else ""
        } else {
            badgeView.setBackgroundResource(R.drawable.zl_btn_unselected)
            badgeView.text = ""
        }
    }

        /** 预览顶栏勾选（与网格同形）。 */
    fun bindPreviewCheck(
        checkView: TextView,
        selectionIndex: Int,
        ui: ZLPhotoUIConfiguration = ZLPhotoUIConfiguration.default(),
    ) {
        bindGridSelection(checkView, selectionIndex, ui)
    }

    /** 绑定完成钮文案/可点/主题色。 */
    fun bindDone(
        view: TextView,
        count: Int,
        @ColorInt themeColor: Int = ZLPhotoUIConfiguration.DEFAULT_THEME_COLOR,
    ) {
        view.isEnabled = count > 0
        view.alpha = if (count > 0) 1f else 0.4f
        view.text = if (count > 0) {
            view.context.getString(R.string.zl_done_count, count)
        } else {
            view.context.getString(R.string.zl_done)
        }
        view.background = doneButtonDrawable(view.context, themeColor)
    }

    /** 无选中时预览入口半透明不可点。 */
    fun bindPreviewEntry(view: TextView, count: Int) {
        view.isEnabled = count > 0
        view.alpha = if (count > 0) 1f else 0.4f
    }

    /** 选中失败 Toast 文案。 */
    fun selectionDeniedMessage(context: Context, session: ZLPickerSession): String {
        return when (session.lastDenyReason) {
            ZLSelectionDenyReason.LIMIT ->
                context.getString(R.string.zl_select_limit, session.config.maxSelectCount)
            ZLSelectionDenyReason.VIDEO_DURATION ->
                context.getString(
                    R.string.zl_select_video_duration,
                    session.config.maxSelectVideoDurationSec,
                )
            ZLSelectionDenyReason.VIDEO_COUNT ->
                context.getString(
                    R.string.zl_select_video_count,
                    session.config.maxVideoSelectCount,
                )
            ZLSelectionDenyReason.GIF ->
                context.getString(R.string.zl_select_gif_disabled)
            ZLSelectionDenyReason.MUTUAL_EXCLUSION,
            ZLSelectionDenyReason.NONE,
            ->
                context.getString(R.string.zl_select_mutual_exclusion)
        }
    }

    /** 主题色圆角标 Drawable。 */
    private fun selectedBadgeDrawable(context: Context, @ColorInt themeColor: Int): GradientDrawable {
        val size = context.resources.getDimensionPixelSize(R.dimen.zl_badge_size)
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(themeColor)
            setSize(size, size)
        }
    }

    /** 主题色完成钮 Drawable。 */
    private fun doneButtonDrawable(context: Context, @ColorInt themeColor: Int): GradientDrawable {
        val r = context.resources.getDimension(R.dimen.zl_done_btn_radius)
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = r
            setColor(themeColor)
        }
    }
}
