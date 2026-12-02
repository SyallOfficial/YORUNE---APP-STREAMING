package com.example.data.source

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import com.example.data.local.UploadedSongEntity
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.UUID

data class UploadImportResult(
    val imported: List<Pair<Song, UploadedSongEntity>>,
    val rejectedCount: Int,
    val errorMessages: List<String> = emptyList()
)

class SoreviaUploadManager(private val context: Context) {

    private fun uploadsDir(): File =
        File(context.filesDir, "sorevia_uploads").apply { mkdirs() }

    private fun uploadCoversDir(): File =
        File(context.filesDir, "sorevia_upload_covers").apply { mkdirs() }

    private fun playlistCoversDir(): File =
        File(context.filesDir, "playlist_covers").apply { mkdirs() }

    suspend fun importUploadedAudioUris(uris: List<Uri>): UploadImportResult = withContext(Dispatchers.IO) {
        if (uris.isEmpty()) return@withContext UploadImportResult(emptyList(), 0)

        val imported = mutableListOf<Pair<Song, UploadedSongEntity>>()
        val errors = mutableListOf<String>()
        var rejected = 0

        uris.forEach { uri ->
            val mime = context.contentResolver.getType(uri)?.lowercase().orEmpty()
            val displayName = queryDisplayName(uri) ?: "audio_${System.currentTimeMillis()}"
            val ext = guessAudioExtension(displayName, mime)
            if (mime.isNotBlank() && !mime.startsWith("audio/") && mime != "application/ogg" && ext == null) {
                rejected++
                errors.add("$displayName bukan format audio yang didukung.")
                return@forEach
            }

            val safeExt = ext ?: "mp3"
            val songId = "upload_${sha256Short("${uri}_${UUID.randomUUID()}")}"
            val outFile = File(uploadsDir(), "$songId.$safeExt")

            val copiedOk = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(outFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var total = 0L
                        while (true) {
                            val r = input.read(buffer)
                            if (r == -1) break
                            output.write(buffer, 0, r)
                            total += r
                        }
                        output.flush()
                        total
                    }
                } ?: 0L
            }.getOrDefault(0L)

            if (copiedOk < 512L || !outFile.exists()) {
                outFile.delete()
                rejected++
                errors.add("Gagal membaca berkas $displayName.")
                return@forEach
            }

            val metadata = extractMetadataFromFile(outFile, displayName)
            if (metadata == null) {
                outFile.delete()
                rejected++
                errors.add("Format $displayName rusak atau tidak didukung.")
                return@forEach
            }

            val coverUri = saveEmbeddedCover(songId, metadata.coverBytes)
            val song = Song(
                id = songId,
                title = metadata.title,
                artistName = metadata.artist,
                albumTitle = metadata.album,
                genre = metadata.genre,
                mood = "Diunggah",
                durationMs = metadata.durationMs,
                coverUrl = coverUri,
                audioUrl = Uri.fromFile(outFile).toString(),
                sourceType = MusicSourceType.LOCAL,
                accentHex = 0xFFFFFFFF,
                isPopular = false,
                isNewRelease = false
            )
            val entity = UploadedSongEntity(
                songId = songId,
                localFilePath = outFile.absolutePath,
                fileSizeBytes = outFile.length(),
                mimeType = mime.ifBlank { "audio/$safeExt" },
                importedAt = System.currentTimeMillis()
            )
            imported.add(song to entity)
        }

        UploadImportResult(
            imported = imported,
            rejectedCount = rejected,
            errorMessages = errors
        )
    }

    suspend fun savePlaylistCoverImage(playlistId: String, imageUri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(playlistCoversDir(), "${sha256Short(playlistId)}_${System.currentTimeMillis()}.jpg")
            context.contentResolver.openInputStream(imageUri)?.use { input ->
                FileOutputStream(outFile).use { output ->
                    input.copyTo(output)
                    output.flush()
                }
            }
            if (outFile.exists() && outFile.length() > 100L) {
                Uri.fromFile(outFile).toString()
            } else {
                outFile.delete()
                null
            }
        }.getOrNull()
    }

    fun deleteUploadedFiles(songId: String, localFilePath: String?) {
        runCatching {
            if (!localFilePath.isNullOrBlank()) File(localFilePath).delete()
            File(uploadCoversDir(), "$songId.jpg").delete()
        }
    }

    private data class ExtractedAudioMeta(
        val title: String,
        val artist: String,
        val album: String,
        val genre: String,
        val durationMs: Long,
        val coverBytes: ByteArray?
    )

    private fun extractMetadataFromFile(file: File, displayName: String): ExtractedAudioMeta? {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            val durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val hasAudio = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO)
            if (hasAudio != null && hasAudio.equals("no", ignoreCase = true) && durationMs <= 0L) {
                return null
            }

            val fallbackTitle = displayName
                .substringBeforeLast('.')
                .replace('_', ' ')
                .trim()
                .ifBlank { "Audio Diunggah" }

            ExtractedAudioMeta(
                title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotBlank() } ?: fallbackTitle,
                artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() } ?: "Unggahan Pribadi",
                album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                    ?.trim()?.takeIf { it.isNotBlank() } ?: "Koleksi Diunggah",
                genre = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_GENRE)
                    ?.trim()?.takeIf { it.isNotBlank() } ?: "Diunggah",
                durationMs = durationMs.coerceAtLeast(0L),
                coverBytes = retriever.embeddedPicture
            )
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun saveEmbeddedCover(songId: String, bytes: ByteArray?): String? {
        if (bytes == null || bytes.isEmpty()) return null
        return runCatching {
            val out = File(uploadCoversDir(), "$songId.jpg")
            out.writeBytes(bytes)
            Uri.fromFile(out).toString()
        }.getOrNull()
    }

    private fun guessAudioExtension(displayName: String, mime: String): String? {
        val rawExt = displayName.substringAfterLast('.', "").lowercase()
        if (rawExt in setOf("mp3", "m4a", "aac", "wav", "flac", "ogg", "opus", "webm", "3gp")) {
            return rawExt
        }
        return when {
            mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
            mime.contains("mp4") || mime.contains("aac") || mime.contains("m4a") -> "m4a"
            mime.contains("flac") -> "flac"
            mime.contains("wav") -> "wav"
            mime.contains("ogg") -> "ogg"
            mime.contains("webm") -> "webm"
            else -> null
        }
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
