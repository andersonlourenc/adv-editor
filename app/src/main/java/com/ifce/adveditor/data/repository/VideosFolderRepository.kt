package com.ifce.adveditor.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import androidx.documentfile.provider.DocumentFile
import com.ifce.adveditor.data.model.VideosFolder
import java.io.IOException

class VideosFolderRepository(context: Context) {
    private val applicationContext = context.applicationContext
    private val contentResolver = applicationContext.contentResolver
    private val preferences = applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE,
    )

    fun loadFolder(): VideosFolder? {
        val uri = savedFolderUri() ?: return null
        val hasPermission = contentResolver.persistedUriPermissions.any { permission ->
            permission.uri == uri && permission.isReadPermission && permission.isWritePermission
        }

        if (!hasPermission) {
            preferences.edit().remove(KEY_FOLDER_URI).apply()
            return null
        }

        return runCatching { folderFromUri(uri) }.getOrNull()
    }

    fun configureFolder(uri: Uri): VideosFolder {
        val folder = folderFromUri(uri)
        val permissionFlags = Intent.FLAG_GRANT_READ_URI_PERMISSION or
            Intent.FLAG_GRANT_WRITE_URI_PERMISSION

        try {
            contentResolver.takePersistableUriPermission(uri, permissionFlags)
        } catch (_: SecurityException) {
            throw FolderAccessException()
        }

        val previousUri = savedFolderUri()
        preferences.edit().putString(KEY_FOLDER_URI, uri.toString()).apply()

        if (previousUri != null && previousUri != uri) {
            runCatching {
                contentResolver.releasePersistableUriPermission(previousUri, permissionFlags)
            }
        }

        return folder
    }

    private fun folderFromUri(uri: Uri): VideosFolder {
        val document = DocumentFile.fromTreeUri(applicationContext, uri)
            ?: throw FolderAccessException()
        val name = document.name ?: throw FolderAccessException()

        if (!document.isDirectory || !name.equals(VIDEOS_FOLDER_NAME, ignoreCase = true)) {
            throw InvalidVideosFolderException()
        }
        if (!document.canRead() || !document.canWrite()) {
            throw FolderAccessException()
        }

        return VideosFolder(
            uri = uri,
            name = name,
            location = folderLocation(uri, name),
        )
    }

    private fun savedFolderUri(): Uri? = preferences.getString(KEY_FOLDER_URI, null)
        ?.let(Uri::parse)

    private fun folderLocation(uri: Uri, fallbackName: String): String {
        val documentId = runCatching { DocumentsContract.getTreeDocumentId(uri) }.getOrNull()
        if (documentId?.startsWith(PRIMARY_STORAGE_PREFIX) == true) {
            val path = documentId.removePrefix(PRIMARY_STORAGE_PREFIX)
            return if (path.isBlank()) {
                PRIMARY_STORAGE_LABEL
            } else {
                "$PRIMARY_STORAGE_LABEL/${path.replace("/", " › ")}"
            }
        }
        return fallbackName
    }

    class InvalidVideosFolderException : IOException()
    class FolderAccessException : IOException()

    private companion object {
        const val PREFERENCES_NAME = "videos_folder"
        const val KEY_FOLDER_URI = "folder_uri"
        const val VIDEOS_FOLDER_NAME = "videos"
        const val PRIMARY_STORAGE_PREFIX = "primary:"
        const val PRIMARY_STORAGE_LABEL = "Armazenamento interno"
    }
}
