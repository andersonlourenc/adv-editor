package com.ifce.adveditor.data.model

import android.net.Uri

data class VideoProject(
    val name: String,
    val videoUri: Uri,
) {
    val advName: String get() = name.substringBeforeLast('.') + ".adv"
}
