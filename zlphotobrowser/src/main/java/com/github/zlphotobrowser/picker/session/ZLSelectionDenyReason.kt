package com.github.zlphotobrowser.picker.session

/** 选中失败原因。 */
enum class ZLSelectionDenyReason {
    NONE,
    LIMIT,
    MUTUAL_EXCLUSION,
    VIDEO_DURATION,
    VIDEO_COUNT,
    GIF,
}
