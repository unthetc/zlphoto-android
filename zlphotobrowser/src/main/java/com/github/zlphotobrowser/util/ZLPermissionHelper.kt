package com.github.zlphotobrowser.util

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.github.zlphotobrowser.config.ZLPhotoConfiguration

/** 媒体与相机权限。 */
object ZLPermissionHelper {

    const val REQUEST_MEDIA = 0x5A10
    const val REQUEST_CAMERA = 0x5A11

    /** 收集媒体读权限。 */
    fun mediaPermissions(context: Context, config: ZLPhotoConfiguration): Array<String> {
        val sdk = Build.VERSION.SDK_INT
        val target = context.applicationInfo.targetSdkVersion
        return when {
            sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                target >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> {
                val list = ArrayList<String>(3)
                list.add(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)
                if (config.allowImage) list.add(Manifest.permission.READ_MEDIA_IMAGES)
                if (config.allowVideo) list.add(Manifest.permission.READ_MEDIA_VIDEO)
                list.toTypedArray()
            }
            sdk >= Build.VERSION_CODES.TIRAMISU &&
                target >= Build.VERSION_CODES.TIRAMISU -> {
                val list = ArrayList<String>(2)
                if (config.allowImage) list.add(Manifest.permission.READ_MEDIA_IMAGES)
                if (config.allowVideo) list.add(Manifest.permission.READ_MEDIA_VIDEO)
                if (list.isEmpty()) {
                    arrayOf(
                        Manifest.permission.READ_MEDIA_IMAGES,
                        Manifest.permission.READ_MEDIA_VIDEO,
                    )
                } else {
                    list.toTypedArray()
                }
            }
            // Android 12 存储读权限。
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    /** 是否可访问媒体。 */
    fun hasMediaPermission(context: Context, config: ZLPhotoConfiguration): Boolean {
        val sdk = Build.VERSION.SDK_INT
        if (sdk >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            if (isGranted(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED)) {
                return true
            }
            val imagesOk = !config.allowImage ||
                isGranted(context, Manifest.permission.READ_MEDIA_IMAGES)
            val videoOk = !config.allowVideo ||
                isGranted(context, Manifest.permission.READ_MEDIA_VIDEO)
            return imagesOk && videoOk
        }
        if (sdk >= Build.VERSION_CODES.TIRAMISU) {
            val imagesOk = !config.allowImage ||
                isGranted(context, Manifest.permission.READ_MEDIA_IMAGES)
            val videoOk = !config.allowVideo ||
                isGranted(context, Manifest.permission.READ_MEDIA_VIDEO)
            return imagesOk && videoOk
        }
        // API 31–32 存储权限。
        return isGranted(context, Manifest.permission.READ_EXTERNAL_STORAGE)
    }

    /** 是否有相机权限。 */
    fun hasCameraPermission(context: Context): Boolean {
        return isGranted(context, Manifest.permission.CAMERA)
    }

    /** 申请媒体读权限。 */
    fun requestMedia(activity: Activity, config: ZLPhotoConfiguration) {
        ActivityCompat.requestPermissions(
            activity,
            mediaPermissions(activity, config),
            REQUEST_MEDIA,
        )
    }

    /** 申请相机权限。 */
    fun requestCamera(activity: Activity) {
        ActivityCompat.requestPermissions(
            activity,
            arrayOf(Manifest.permission.CAMERA),
            REQUEST_CAMERA,
        )
    }

    /** 媒体权限回调是否视为可用。 */
    fun isMediaGrantResultOk(
        context: Context,
        config: ZLPhotoConfiguration,
        permissions: Array<out String>,
        grantResults: IntArray,
    ): Boolean {
        if (permissions.isEmpty() && grantResults.isEmpty()) {
            return hasMediaPermission(context, config)
        }
        return hasMediaPermission(context, config)
    }

    private fun isGranted(context: Context, permission: String): Boolean {
        return ContextCompat.checkSelfPermission(context, permission) ==
            PackageManager.PERMISSION_GRANTED
    }
}
