package com.example.data.source

import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest

class LocalMusicScanner(private val context: Context) {

    suspend fun importAudioUris(uris: List<Uri>): List<Song> = withContext(Dispatchers.IO) {
        uris.mapNotNull { uri ->
            takePersistentReadPermission(uri)
            extractSongMetadata(uri)
        }
    }

    suspend fun importAudioFolderTree(treeUri: Uri): List<Song> = withContext(Dispatchers.IO) {
        takePersistentReadPermission(treeUri)
        val audioUris = mutableListOf<Uri>()
        runCatching {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            collectAudioDocsRecursively(treeUri, docId, audioUris, depth = 0)
        }
        audioUris.take(150).mapNotNull { uri ->
            extractSongMetadata(uri)
        }
    }

    suspend fun scanAccessibleMediaStoreAudio(): List<Song> = withContext(Dispatchers.IO) {
        val results = mutableListOf<Song>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.IS_MUSIC
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
        runCatching {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                "${MediaStore.Audio.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndex(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndex(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndex(MediaStore.Audio.Media.ALBUM)
                val durationCol = cursor.getColumnIndex(MediaStore.Audio.Media.DURATION)

                while (cursor.moveToNext() && results.size < 150) {
                    val mediaId = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(
                        MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                        mediaId
                    )
                    val title = if (titleCol >= 0) cursor.getString(titleCol)?.trim().orEmpty() else ""
                    val artist = if (artistCol >= 0) cursor.getString(artistCol)?.trim().orEmpty() else ""
                    val album = if (albumCol >= 0) cursor.getString(albumCol)?.trim().orEmpty() else ""
                    val durationMs = if (durationCol >= 0) cursor.getLong(durationCol).coerceAtLeast(0L) else 0L
                    val songId = "local_${sha256Short(contentUri.toString())}"

                    results.add(
                        Song(
                            id = songId,
                            title = title.ifBlank { "Audio Perangkat" },
                            artistName = if (artist.isBlank() || artist == "<unknown>") "Perangkat Lokal" else artist,
                            albumTitle = if (album.isBlank() || album == "<unknown>") "Tersimpan di Perangkat" else album,
                            genre = "Lokal",
                            mood = "Koleksi Lokal",
                            durationMs = durationMs,
                            coverUrl = null,
                            audioUrl = contentUri.toString(),
                            sourceType = MusicSourceType.LOCAL,
                            accentHex = 0xFFFFFFFF,
                            isPopular = false,
                            isNewRelease = false
                        )
                    )
                }
            }
        }
        results
    }

    private fun collectAudioDocsRecursively(
        treeUri: Uri,
        parentDocId: String,
        out: MutableList<Uri>,
        depth: Int
    ) {
        if (depth > 3 || out.size >= 150) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_MIME_TYPE
        )
        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idIdx = cursor.getColumnIndexOrThrow(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val mimeIdx = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext() && out.size < 150) {
                    val docId = cursor.getString(idIdx) ?: continue
                    val mime = if (mimeIdx >= 0) cursor.getString(mimeIdx).orEmpty() else ""
                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR -> {
                            collectAudioDocsRecursively(treeUri, docId, out, depth + 1)
                        }
                        mime.startsWith("audio/") || mime == "application/ogg" -> {
                            out.add(DocumentsContract.buildDocumentUriUsingTree(treeUri, docId))
                        }
                    }
                }
            }
        }
    }

    private fun takePersistentReadPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        }
    }

    private fun extractSongMetadata(uri: Uri): Song? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val fallbackName = queryDisplayName(uri)
                ?.substringBeforeLast('.')
                ?.replace('_', ' ')
                ?.trim()
                ?.takeIf { it.isNotBlank() }
                ?: "Audio Lokal"

            val title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                ?.trim()?.takeIf { it.isNotBlank() } ?: fallbackName
            val artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                ?.trim()?.takeIf { it.isNotBlank() } ?: "Perangkat Lokal"
            val album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                ?.trim()?.takeIf { it.isNotBlank() } ?: "Berkas Lokal"
            val genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                ?.trim()?.takeIf { it.isNotBlank() } ?: "Lokal"
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L

            val songId = "local_${sha256Short(uri.toString())}"
            val coverUri = saveEmbeddedCoverIfPresent(songId, retriever.embeddedPicture)

            Song(
                id = songId,
                title = title,
                artistName = artist,
                albumTitle = album,
                genre = genre,
                mood = "Koleksi Lokal",
                durationMs = durationMs,
                coverUrl = coverUri,
                audioUrl = uri.toString(),
                sourceType = MusicSourceType.LOCAL,
                accentHex = 0xFFFFFFFF,
                isPopular = false,
                isNewRelease = true
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveEmbeddedCoverIfPresent(songId: String, bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching {
            val dir = File(context.filesDir, "local_covers").apply { mkdirs() }
            val outFile = File(dir, "$songId.jpg")
            outFile.writeBytes(bytes)
            Uri.fromFile(outFile).toString()
        }.getOrNull()
    }

    private fun queryDisplayName(uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) cursor.getString(idx) else null
                    } else null
                }
        }.getOrNull()
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(10).joinToString("") { "%02x".format(it) }
    }
}
