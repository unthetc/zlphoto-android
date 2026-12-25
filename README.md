# zlphoto-android

找事 App 组件库 · [github.com/unthetc/zlphoto-android](https://github.com/unthetc/zlphoto-android)

下载找事 App：[官网](https://quzhaoshi.com/) · [应用宝](https://a.app.qq.com/o/simple.jsp?pkgname=com.guairongyi.zs) · [华为应用市场](https://appgallery.huawei.com/app/detail?id=com.guairongyi.zs) · [华为下载](https://url.cloud.huawei.com/AI61su9Lgc) · [小米应用商店](https://app.xiaomi.com/details?id=com.guairongyi.zs) · [OPPO 软件商店](https://m.malink.cn/s/JRZR3u) · [vivo 应用商店](https://m.malink.cn/s/JRZR3u)

Kotlin Android photo picker + image editor. Public switches follow the [ZLPhotoBrowser](https://github.com/longitachi/ZLPhotoBrowser) subset used by 找事.

## Modules

| Module | Role |
|--------|------|
| `zlphotobrowser` | Library (self-contained) |
| `sample` | Standalone demo app (public API only) |

Open the project root in Android Studio and run `:sample`.

## Public API

```kotlin
ZLPhotoPicker.pick(activity, ZLPhotoConfiguration.images(9)) { items -> }
ZLEditImageActivity.edit(activity, uri, config = ZLEditImageConfiguration.default()) { }

// Factories
ZLPhotoConfiguration.images(max, allowEdit)
ZLPhotoConfiguration.videos(max)
ZLPhotoConfiguration.imagesOrVideo(maxImages, allowEdit)
ZLEditImageConfiguration.avatar() // CLIP + 1:1

// Nested
config.ui.themeColor                 // default #07C160
config.ui.showIndexOnSelectBtn       // default true
config.ui.indexLabelTextColor
config.maxSelectVideoDurationSec     // default 120; <=0 unlimited
config.editImageConfiguration
config.editAfterSelectThumbnailImage // avatar: tap thumb → edit; maxSelectCount=1
```

### iOS name mapping (product knobs)

| iOS | This library |
|-----|----------------|
| `allowSelectImage` | `allowImage` |
| `allowSelectVideo` | `allowVideo` |
| `allowTakePhotoInLibrary` | `allowTakePhoto` |
| `allowEditImage` | `allowEdit` |
| `editAfterSelectThumbnailImage` | `editAfterSelectThumbnailImage` |
| `allowMixSelect=false` | `mutualExclusionImageVideo=true` |
| `maxSelectVideoDuration` | `maxSelectVideoDurationSec` |
| `themeColor` / `showIndexOnSelectBtn` | `ui.*` |

## Integration

```kotlin
// settings.gradle.kts
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        maven { url = uri("https://jitpack.io") }
    }
}

// module build.gradle.kts
implementation("com.github.unthetc:zlphoto-android:0.1.0")
```

## License

Apache-2.0. See `LICENSE` and `NOTICE`.
