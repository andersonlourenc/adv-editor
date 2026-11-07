package com.ifce.adveditor.core.file

import android.net.Uri
import android.provider.DocumentsContract

object StorageLocations {
    private const val EXTERNAL_STORAGE_AUTHORITY =
        "com.android.externalstorage.documents"
    private const val PRIMARY_MOVIES_DOCUMENT_ID = "primary:Movies"

    fun moviesDirectoryUri(): Uri = DocumentsContract.buildDocumentUri(
        EXTERNAL_STORAGE_AUTHORITY,
        PRIMARY_MOVIES_DOCUMENT_ID,
    )
}
