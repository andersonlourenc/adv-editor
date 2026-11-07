package com.ifce.adveditor.data.repository

import android.Manifest
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.pm.PackageManager
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.ContextCompat
import com.ifce.adveditor.data.model.VideoProject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale

class VideoLibraryRepository(context: Context) {
    private val applicationContext = context.applicationContext
    private val contentResolver = applicationContext.contentResolver

    fun canAccessLibrary(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
        ContextCompat.checkSelfPermission(
            applicationContext,
            Manifest.permission.WRITE_EXTERNAL_STORAGE,
        ) == PackageManager.PERMISSION_GRANTED

    fun listProjects(): List<VideoProject> {
        if (!canAccessLibrary()) return emptyList()

        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                listMediaStoreProjects()
            } else {
                listLegacyProjects()
            }
        } catch (error: Exception) {
            throw LibraryAccessException(error)
        }
    }

    fun importVideo(sourceUri: Uri): ImportVideoResult {
        if (!canAccessLibrary()) throw LibraryAccessException()

        val displayName = queryDisplayName(sourceUri)
            ?.toSafeFileName()
            ?.takeIf(String::isNotBlank)
            ?: throw InvalidVideoException()
        val mimeType = contentResolver.getType(sourceUri)
            ?.takeIf { it.startsWith(VIDEO_MIME_PREFIX) }
            ?: MimeTypeMap.getSingleton().getMimeTypeFromExtension(displayName.extension())
            ?: throw InvalidVideoException()

        if (displayName.extension() !in VIDEO_EXTENSIONS) {
            throw InvalidVideoException()
        }
        if (listProjects().any { it.name.equals(displayName, ignoreCase = true) }) {
            return ImportVideoResult(displayName, wasCopied = false)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            importWithMediaStore(sourceUri, displayName, mimeType)
        } else {
            importIntoLegacyFolder(sourceUri, displayName, mimeType)
        }

        return ImportVideoResult(displayName, wasCopied = true)
    }

    private fun listMediaStoreProjects(): List<VideoProject> {
        val videos = mutableListOf<VideoProject>()
        val videoCollection = MediaStore.Video.Media.getContentUri(
            MediaStore.VOLUME_EXTERNAL_PRIMARY,
        )
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
        )
        val selection = "${MediaStore.Video.Media.RELATIVE_PATH} = ?"
        val selectionArgs = arrayOf(RELATIVE_VIDEOS_PATH)
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC, " +
            "${MediaStore.Video.Media.DISPLAY_NAME} COLLATE NOCASE ASC"
        val advFiles = loadMediaStoreAdvFiles()

        contentResolver.query(
            videoCollection,
            projection,
            selection,
            selectionArgs,
            sortOrder,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn) ?: continue
                val videoUri = ContentUris.withAppendedId(
                    videoCollection,
                    cursor.getLong(idColumn),
                )
                videos += VideoProject(
                    name = name,
                    videoUri = videoUri,
                    advUri = advFiles[name.baseName().lowercase(Locale.ROOT)],
                )
            }
        }

        return videos
    }

    private fun loadMediaStoreAdvFiles(): Map<String, Uri> = runCatching {
        val filesCollection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
        )
        val selection = "${MediaStore.Files.FileColumns.RELATIVE_PATH} = ? AND " +
            "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ?"
        val selectionArgs = arrayOf(RELATIVE_VIDEOS_PATH, "%.adv")
        val advFiles = mutableMapOf<String, Uri>()

        contentResolver.query(
            filesCollection,
            projection,
            selection,
            selectionArgs,
            null,
        )?.use { cursor ->
            val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameColumn = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)

            while (cursor.moveToNext()) {
                val name = cursor.getString(nameColumn) ?: continue
                val uri = ContentUris.withAppendedId(
                    filesCollection,
                    cursor.getLong(idColumn),
                )
                advFiles[name.baseName().lowercase(Locale.ROOT)] = uri
            }
        }
        advFiles
    }.getOrDefault(emptyMap())

    private fun listLegacyProjects(): List<VideoProject> {
        val directory = legacyVideosDirectory()
        val files = directory.listFiles()?.filter(File::isFile).orEmpty()
        val advFiles = files
            .filter { it.extension.equals(ADV_EXTENSION, ignoreCase = true) }
            .associateBy { it.nameWithoutExtension.lowercase(Locale.ROOT) }

        return files
            .filter { it.extension.lowercase(Locale.ROOT) in VIDEO_EXTENSIONS }
            .sortedWith(
                compareByDescending<File> { it.lastModified() }
                    .thenBy { it.name.lowercase(Locale.ROOT) },
            )
            .map { file ->
                VideoProject(
                    name = file.name,
                    videoUri = Uri.fromFile(file),
                    advUri = advFiles[file.nameWithoutExtension.lowercase(Locale.ROOT)]
                        ?.let(Uri::fromFile),
                )
            }
    }

    private fun importWithMediaStore(sourceUri: Uri, displayName: String, mimeType: String) {
        val videoCollection = MediaStore.Video.Media.getContentUri(
            MediaStore.VOLUME_EXTERNAL_PRIMARY,
        )
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Video.Media.MIME_TYPE, mimeType)
            put(MediaStore.Video.Media.RELATIVE_PATH, RELATIVE_VIDEOS_PATH)
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val targetUri = contentResolver.insert(videoCollection, values)
            ?: throw VideoImportException()

        try {
            copy(sourceUri, targetUri)
            val publishedValues = ContentValues().apply {
                put(MediaStore.Video.Media.IS_PENDING, 0)
            }
            contentResolver.update(targetUri, publishedValues, null, null)
        } catch (error: Exception) {
            contentResolver.delete(targetUri, null, null)
            if (error is VideoImportException) throw error
            throw VideoImportException(error)
        }
    }

    private fun importIntoLegacyFolder(sourceUri: Uri, displayName: String, mimeType: String) {
        val directory = legacyVideosDirectory()
        if (!directory.exists() && !directory.mkdirs()) {
            throw VideoImportException()
        }

        val target = File(directory, displayName)
        val temporary = File(directory, ".partial-${System.nanoTime()}-$displayName")
        try {
            contentResolver.openInputStream(sourceUri).use { inputStream ->
                if (inputStream == null) throw VideoImportException()
                FileOutputStream(temporary).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            if (!temporary.renameTo(target)) throw VideoImportException()
            MediaScannerConnection.scanFile(
                applicationContext,
                arrayOf(target.absolutePath),
                arrayOf(mimeType),
                null,
            )
        } catch (error: Exception) {
            temporary.delete()
            if (error is VideoImportException) throw error
            throw VideoImportException(error)
        }
    }

    private fun copy(sourceUri: Uri, targetUri: Uri) {
        contentResolver.openInputStream(sourceUri).use { inputStream ->
            if (inputStream == null) throw VideoImportException()
            contentResolver.openOutputStream(targetUri, WRITE_MODE).use { outputStream ->
                if (outputStream == null) throw VideoImportException()
                inputStream.copyTo(outputStream)
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? = contentResolver.query(
        uri,
        arrayOf(OpenableColumns.DISPLAY_NAME),
        null,
        null,
        null,
    )?.use { cursor ->
        if (!cursor.moveToFirst()) return@use null
        val nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (nameColumn < 0) null else cursor.getString(nameColumn)
    }

    @Suppress("DEPRECATION")
    private fun legacyVideosDirectory(): File = File(
        Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES),
        VIDEOS_DIRECTORY_NAME,
    )

    private fun String.extension(): String = substringAfterLast('.', missingDelimiterValue = "")
        .lowercase(Locale.ROOT)

    private fun String.baseName(): String = substringBeforeLast('.', missingDelimiterValue = this)

    private fun String.toSafeFileName(): String = trim()
        .replace(UNSAFE_FILE_NAME_CHARACTERS, "_")

    data class ImportVideoResult(
        val fileName: String,
        val wasCopied: Boolean,
    )

    class LibraryAccessException(cause: Throwable? = null) : IOException(cause)
    class InvalidVideoException : IOException()
    class VideoImportException(cause: Throwable? = null) : IOException(cause)

    private companion object {
        private const val VIDEOS_DIRECTORY_NAME = "videos"
        private const val RELATIVE_VIDEOS_PATH = "Movies/videos/"
        private const val ADV_EXTENSION = "adv"
        private const val VIDEO_MIME_PREFIX = "video/"
        private const val WRITE_MODE = "w"
        private val VIDEO_EXTENSIONS = setOf("mp4", "m4v", "mkv", "webm", "avi", "mov", "3gp")
        private val UNSAFE_FILE_NAME_CHARACTERS = Regex("[\\\\/\\u0000-\\u001F]")
    }
}
