package com.ifce.adveditor.data.model

import android.net.Uri

data class VideoProject(
    val name: String,
    val videoUri: Uri,
    val advUri: Uri?,
) {
    val hasAdv: Boolean
        get() = advUri != null
}
