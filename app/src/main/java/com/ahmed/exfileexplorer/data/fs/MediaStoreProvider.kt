package com.ahmed.exfileexplorer.data.fs

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.ahmed.exfileexplorer.data.model.FileItem
import com.ahmed.exfileexplorer.data.model.SourceType
import java.io.File

object MediaStoreProvider {

    fun queryCollection(context: Context, collectionKey: String, checkedPaths: Set<String>): List<FileItem> {
        val results = mutableListOf<FileItem>()
        val collectionUri: Uri = when (collectionKey) {
            "__COLLECTION_PHOTOS__" -> MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            "__COLLECTION_VIDEOS__" -> MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            "__COLLECTION_MUSIC__" -> MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
            else -> MediaStore.Files.getContentUri("external")
        }

        val projection = arrayOf(
            MediaStore.MediaColumns._ID,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE,
            MediaStore.MediaColumns.DATA
        )

        val selection: String? = when (collectionKey) {
            "__COLLECTION_DOCUMENTS__" ->
                "${MediaStore.MediaColumns.MIME_TYPE} LIKE 'application/pdf' OR " +
                    "${MediaStore.MediaColumns.MIME_TYPE} LIKE 'text/%' OR " +
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.docx' OR " +
                    "${MediaStore.MediaColumns.DISPLAY_NAME} LIKE '%.md'"
            "__COLLECTION_DOWNLOADS__" -> "${MediaStore.MediaColumns.DATA} LIKE '%/Download/%'"
            else -> null
        }

        runCatching {
            context.contentResolver.query(
                collectionUri,
                projection,
                selection,
                null,
                "${MediaStore.MediaColumns.DATE_MODIFIED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)
                val dataCol = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)

                var count = 0
                while (cursor.moveToNext() && count < 400) {
                    val id = cursor.getLong(idCol)
                    val name = cursor.getString(nameCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    val mod = cursor.getLong(dateCol) * 1000L
                    val mime = cursor.getString(mimeCol) ?: FormatUtils.guessMimeType(name)
                    val dataPath = cursor.getString(dataCol) ?: name
                    val contentUri = ContentUris.withAppendedId(collectionUri, id)

                    results.add(
                        FileItem(
                            id = contentUri.toString(),
                            name = name,
                            path = dataPath,
                            isDirectory = false,
                            size = size,
                            lastModified = mod,
                            mimeType = mime,
                            isChecked = dataPath in checkedPaths,
                            uriString = contentUri.toString(),
                            sourceType = SourceType.MEDIA_COLLECTION
                        )
                    )
                    count++
                }
            }
        }

        // Also blend in app-private workspace files so collections stay rich even before All Files Access
        if (results.size < 20) {
            val base = context.getExternalFilesDir(null) ?: context.filesDir
            base.walkTopDown().maxDepth(4).filter { it.isFile }.forEach { f ->
                val ext = f.extension.lowercase()
                val match = when (collectionKey) {
                    "__COLLECTION_PHOTOS__" -> ext in setOf("jpg", "jpeg", "png", "webp", "gif")
                    "__COLLECTION_VIDEOS__" -> ext in setOf("mp4", "mkv", "webm", "mov")
                    "__COLLECTION_MUSIC__" -> ext in setOf("mp3", "m4a", "wav", "ogg", "flac")
                    "__COLLECTION_DOCUMENTS__" -> ext in setOf("pdf", "txt", "md", "html", "json", "xml", "csv")
                    "__COLLECTION_DOWNLOADS__" -> f.parentFile?.name.equals("Downloads", true)
                    "__COLLECTION_RECENT__" -> true
                    else -> false
                }
                if (match && results.none { it.path == f.absolutePath }) {
                    results.add(
                        FileItem(
                            id = f.absolutePath,
                            name = f.name,
                            path = f.absolutePath,
                            isDirectory = false,
                            size = f.length(),
                            lastModified = f.lastModified(),
                            mimeType = FormatUtils.guessMimeType(f.name),
                            isChecked = f.absolutePath in checkedPaths,
                            sourceType = SourceType.LOCAL
                        )
                    )
                }
            }
        }

        return results.sortedByDescending { it.lastModified }
    }
}
