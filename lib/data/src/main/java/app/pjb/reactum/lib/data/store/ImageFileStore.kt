package app.pjb.reactum.lib.data.store

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.MimeTypeMap
import androidx.core.database.getStringOrNull
import androidx.core.provider.DocumentFile
import java.io.File
import java.util.UUID

data class StoredFile(
    val fileName: String,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val originalDisplayName: String,
)

class ImageFileStore(
    private val context: Context,
) {
    private val filesDir: File
        get() = context.filesDir

    private val imagesDir: File
        get() {
            val dir = File(filesDir, "images")
            if (!dir.exists()) {
                dir.mkdirs()
            }
            return dir
        }

    suspend fun import(
        source: Uri,
    ): StoredFile = withContext(androidx.coroutines.Dispatchers.IO) {
        val displayName = resolveDisplayName(source)
        val mimeType = context.contentResolver.getType(source) ?: "image/png"
        val extension = deriveExtension(displayName, mimeType)
        val uniqueName = "${UUID.randomUUID()}.$extension"
        val destFile = File(imagesDir, uniqueName)

        val options = android.graphics.BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        context.contentResolver.openInputStream(source)?.use { inputStream ->
            android.graphics.BitmapFactory.decodeStream(inputStream, null, options)
        }
        val width = options.outWidth
        val height = options.outHeight

        context.contentResolver.openInputStream(source)?.use { inputStream ->
            destFile.outputStream().use { outputStream ->
                inputStream.copyTo(outputStream)
            }
        }

        StoredFile(
            fileName = uniqueName,
            width = width,
            height = height,
            mimeType = mimeType,
            originalDisplayName = displayName,
        )
    }

    private fun resolveDisplayName(source: Uri): String {
        var name: String? = null
        try {
            context.contentResolver.query(
                source,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    name = cursor.getStringOrNull(0)
                }
            }
        } catch (_: Exception) {
        }

        if (name.isNullOrEmpty()) {
            name = DocumentFile.fromSingleUri(context, source)?.name
                ?: "image_${System.currentTimeMillis()}"
        }

        if (!name.contains('.')) {
            val mimeType = context.contentResolver.getType(source)
            if (mimeType != null) {
                val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType)
                if (!ext.isNullOrEmpty()) {
                    name = "$name.$ext"
                }
            }
        }

        return name
    }

    private fun deriveExtension(displayName: String, mimeType: String): String {
        if (displayName.contains('.')) {
            return displayName.substringAfterLast('.')
        }
        return MimeTypeMap.getSingleton().getExtensionFromMimeType(mimeType) ?: "png"
    }

    suspend fun delete(fileName: String) {
        withContext(androidx.coroutines.Dispatchers.IO) {
            val file = File(imagesDir, fileName)
            if (file.exists()) {
                file.delete()
            }
        }
    }

    fun fileFor(fileName: String): File {
        return File(imagesDir, fileName)
    }

    fun providerUriFor(fileName: String): Uri {
        return androidx.core.content.FileProvider.getUriForFile(
            context,
            "app.pjb.reactum.fileprovider",
            fileFor(fileName),
        )
    }
}
