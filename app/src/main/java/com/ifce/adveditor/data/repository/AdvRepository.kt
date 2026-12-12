package com.ifce.adveditor.data.repository

import android.content.Context
import android.content.ContentUris
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import com.ifce.adveditor.data.model.AudioDescription
import com.ifce.adveditor.data.model.VideoProject
import com.ifce.adveditor.data.parser.AdvParser
import com.ifce.adveditor.data.parser.AdvWriter
import java.io.IOException
import java.io.ByteArrayOutputStream
import java.util.UUID
import java.util.TreeMap

class AdvRepository(context: Context) {
    private val resolver = context.applicationContext.contentResolver
    private val pendingWrites = context.applicationContext.getSharedPreferences("adv_storage", Context.MODE_PRIVATE)
    private val parser = AdvParser()
    private val writer = AdvWriter()

    fun hasAccess(): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return true

        return resolver.persistedUriPermissions.any {
            it.uri == tree && it.isReadPermission && it.isWritePermission
        }
    }

    fun authorize(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) return

        require(uri.authority == AUTHORITY &&
            DocumentsContract.getTreeDocumentId(uri) == DIRECTORY_ID
        ) { "Selecione a pasta Movies do armazenamento interno." }
        resolver.takePersistableUriPermission(
            uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION,
        )
        listFiles()
    }

    fun load(project: VideoProject): List<AudioDescription> {
        val file = recover(project.advName) ?: return emptyList()
        return parser.parse(read(file))
    }

    fun saveProject(project: VideoProject, descriptions: List<AudioDescription>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            ensureVideo(project)
        }
        val name = project.advName
        val bytes = writer.write(descriptions)
        checkSize(bytes.size)
        val previous = recover(name)

        val prefix = "adv-editor-" + UUID.randomUUID()
        if (!pendingWrites.edit().putString(name, prefix).commit()) {
            throw IOException("Não foi possível preparar a gravação.")
        }
        try {
            val temporary = writeTemporary("$prefix.tmp", bytes)
            if (previous != null) rename(previous, "$prefix.bak")
            rename(temporary, name)
        } catch (error: Exception) {
            runCatching { recover(name) }.exceptionOrNull()?.let(error::addSuppressed)
            throw error
        }
        runCatching { recover(name) }
    }

    private fun ensureVideo(project: VideoProject) {
        val temporaryName = "adv-editor-copy-${project.name}"
        val files = listFiles()
        if (files.containsKey(project.name)) {
            files[temporaryName]?.let { runCatching { delete(it) } }
            return
        }
        files[temporaryName]?.let(::delete)

        val directory = DocumentsContract.buildDocumentUriUsingTree(tree, DIRECTORY_ID)
        val temporary = DocumentsContract.createDocument(
            resolver,
            directory,
            resolver.getType(project.videoUri) ?: "video/*",
            temporaryName,
        ) ?: throw IOException("Não foi possível preparar a cópia do vídeo.")

        try {
            resolver.openInputStream(project.videoUri).use { source ->
                if (source == null) throw IOException("Não foi possível abrir o vídeo.")
                resolver.openOutputStream(temporary, "wt").use { target ->
                    if (target == null) throw IOException("Não foi possível copiar o vídeo.")
                    source.copyTo(target)
                }
            }
            rename(temporary, project.name)
        } catch (error: Exception) {
            runCatching { delete(temporary) }
            throw error
        }
    }

    private fun writeTemporary(name: String, bytes: ByteArray): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Files.FileColumns.DISPLAY_NAME, name)
                put(MediaStore.Files.FileColumns.MIME_TYPE, ADV_MIME_TYPE)
                put(MediaStore.Files.FileColumns.RELATIVE_PATH, RELATIVE_MOVIES_PATH)
            }
            val file = resolver.insert(
                MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY),
                values,
            ) ?: throw IOException("Não foi possível criar o arquivo temporário.")
            try {
                val output = resolver.openOutputStream(file, "wt")
                    ?: throw IOException("Falha ao abrir o ADV.")
                output.use { it.write(bytes) }
                if (!read(file).contentEquals(bytes)) {
                    throw IOException("A gravação do ADV ficou incompleta.")
                }
                return file
            } catch (error: Exception) {
                runCatching { resolver.delete(file, null, null) }
                throw error
            }
        }

        val directory = DocumentsContract.buildDocumentUriUsingTree(tree, DIRECTORY_ID)
        val file = DocumentsContract.createDocument(resolver, directory, "application/octet-stream", name)
            ?: throw IOException("Não foi possível criar o arquivo temporário.")
        val output = resolver.openOutputStream(file, "wt") ?: throw IOException("Falha ao abrir o ADV.")
        output.use { it.write(bytes) }
        if (!read(file).contentEquals(bytes)) throw IOException("A gravação do ADV ficou incompleta.")
        return file
    }

    private fun recover(name: String): Uri? {
        val files = listFiles()
        val prefix = pendingWrites.getString(name, null) ?: return files[name]
        val backup = files["$prefix.bak"]
        var current = files[name]
        if (backup != null) {
            if (current == null) current = rename(backup, name) else delete(backup)
        }
        files["$prefix.tmp"]?.let(::delete)
        pendingWrites.edit().remove(name).apply()
        return current
    }

    private fun listFiles(): Map<String, Uri> {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            return listMediaStoreFiles()
        }

        if (!hasAccess()) throw IOException("Autorize o acesso à pasta Movies.")
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, DIRECTORY_ID)
        val result = TreeMap<String, Uri>(String.CASE_INSENSITIVE_ORDER)
        val columns = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        )
        val cursor = resolver.query(children, columns, null, null, null)
            ?: throw IOException("Não foi possível ler Movies.")
        cursor.use {
            while (it.moveToNext()) {
                val name = it.getString(1)
                if (result.containsKey(name)) throw IOException("Existem arquivos duplicados: $name")
                result[name] = DocumentsContract.buildDocumentUriUsingTree(tree, it.getString(0))
            }
        }
        return result
    }

    private fun listMediaStoreFiles(): Map<String, Uri> {
        val collection = MediaStore.Files.getContentUri(
            MediaStore.VOLUME_EXTERNAL_PRIMARY,
        )
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
        )
        val result = TreeMap<String, Uri>(String.CASE_INSENSITIVE_ORDER)
        val cursor = resolver.query(
            collection,
            projection,
            "${MediaStore.Files.FileColumns.RELATIVE_PATH} = ?",
            arrayOf(RELATIVE_MOVIES_PATH),
            null,
        ) ?: throw IOException("Não foi possível ler Movies.")

        cursor.use {
            val idColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
            val nameColumn = it.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
            while (it.moveToNext()) {
                val name = it.getString(nameColumn)
                if (result.containsKey(name)) {
                    throw IOException("Existem arquivos duplicados: $name")
                }
                result[name] = ContentUris.withAppendedId(
                    collection,
                    it.getLong(idColumn),
                )
            }
        }
        return result
    }

    private fun read(uri: Uri): ByteArray = resolver.openInputStream(uri)?.use {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var count = it.read(buffer)
        while (count != -1) {
            checkSize(output.size() + count)
            output.write(buffer, 0, count)
            count = it.read(buffer)
        }
        output.toByteArray()
    } ?: throw IOException("Não foi possível ler o ADV.")

    private fun rename(uri: Uri, name: String): Uri {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Files.FileColumns.DISPLAY_NAME, name)
            }
            if (resolver.update(uri, values, null, null) != 1) {
                throw IOException("Não foi possível concluir a gravação.")
            }
            return uri
        }

        return DocumentsContract.renameDocument(resolver, uri, name)
            ?: throw IOException("Não foi possível concluir a gravação.")
    }

    private fun delete(uri: Uri) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            if (resolver.delete(uri, null, null) != 1) {
                throw IOException("Não foi possível remover o arquivo temporário.")
            }
            return
        }

        if (!DocumentsContract.deleteDocument(resolver, uri)) {
            throw IOException("Não foi possível remover o arquivo temporário.")
        }
    }

    private fun checkSize(bytes: Int) {
        if (bytes > MAX_ADV_BYTES) throw IOException("O roteiro ultrapassa 5 MiB.")
    }

    companion object {
        private const val AUTHORITY = "com.android.externalstorage.documents"
        private const val DIRECTORY_ID = "primary:Movies"
        private const val RELATIVE_MOVIES_PATH = "Movies/"
        private const val ADV_MIME_TYPE = "application/octet-stream"
        private const val MAX_ADV_BYTES = 5 * 1024 * 1024
        private val tree = DocumentsContract.buildTreeDocumentUri(AUTHORITY, DIRECTORY_ID)
        val initialDirectory: Uri = DocumentsContract.buildDocumentUri(AUTHORITY, DIRECTORY_ID)
    }
}
