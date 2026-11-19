package com.ifce.adveditor.feature.projects

import com.ifce.adveditor.data.model.VideoProject

data class ProjectListItem(
    val project: VideoProject,
    val hasSavedAdv: Boolean?,
)

internal fun hasSavedAdv(
    videoFileName: String,
    advFileNames: Set<String>,
): Boolean {
    val expectedName = videoFileName.substringBeforeLast('.') + ".adv"
    return advFileNames.any { it.equals(expectedName, ignoreCase = true) }
}

internal fun projectDisplayName(fileName: String): String =
    fileName.substringBeforeLast('.', missingDelimiterValue = fileName)
