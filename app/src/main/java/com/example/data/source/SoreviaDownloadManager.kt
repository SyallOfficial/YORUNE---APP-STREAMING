package com.example.data.source

import android.content.Context
import android.net.Uri
import android.os.StatFs
import com.example.data.local.DownloadedSongEntity
import com.example.data.model.DownloadProgressState
import com.example.data.model.DownloadStatus
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import com.example.data.model.isYouTubeWatchUrl
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

class SoreviaDownloadManager(
    private val context: Context,
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val _progressMap = MutableStateFlow<Map<String, DownloadProgressState>>(emptyMap())
    val progressMap: StateFlow<Map<String, DownloadProgressState>> = _progressMap.asStateFlow()

    private fun downloadsDir(): File =
        File(context.filesDir, "sorevia_downloads").apply { mkdirs() }

    private fun coversDir(): File =
        File(context.filesDir, "sorevia_download_covers").apply { mkdirs() }

    fun hasVerifiedOfflineFile(localFilePath: String?): Boolean {
        if (localFilePath.isNullOrBlank()) return false
        val file = File(localFilePath)
        return file.exists() && file.isFile && file.length() >= MIN_VALID_AUDIO_BYTES
    }

    fun resolvePlayableOfflineUri(localFilePath: String?): String? {
        if (!hasVerifiedOfflineFile(localFilePath)) return null
        return Uri.fromFile(File(localFilePath!!)).toString()
    }

    suspend fun downloadSong(
        song: Song,
        resolveStreamUrl: suspend (Song) -> Result<String>
    ): Result<DownloadedSongEntity> = withContext(Dispatchers.IO) {
        if (song.sourceType == MusicSourceType.LOCAL) {
            return@withContext Result.failure(
                IllegalArgumentException("Lagu lokal perangkat tidak perlu diunduh ulang.")
            )
        }

        val currentState = _progressMap.value[song.id]
        if (currentState?.status == DownloadStatus.DOWNLOADING) {
            return@withContext Result.failure(IllegalStateException("Pengunduhan sedang berlangsung."))
        }

        if (!hasEnoughFreeSpace(MIN_REQUIRED_FREE_BYTES)) {
            val err = "Penyimpanan perangkat penuh. Kosongkan ruang sebelum mengunduh."
            setProgress(song.id, DownloadStatus.FAILED, errorMessage = err)
            return@withContext Result.failure(IllegalStateException(err))
        }

        setProgress(song.id, DownloadStatus.DOWNLOADING, progress = 0.02f)

        val resolvedUrl = if (song.needsStreamResolution || isYouTubeWatchUrl(song.audioUrl)) {
            resolveStreamUrl(song).getOrElse { err ->
                val msg = err.message ?: "Gagal mendapatkan sumber audio untuk diunduh."
                setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
                return@withContext Result.failure(IllegalStateException(msg))
            }
        } else {
            song.audioUrl
        }

        if (!isValidPlayableUri(resolvedUrl) || isYouTubeWatchUrl(resolvedUrl) ||
            (!resolvedUrl.startsWith("https://") && !resolvedUrl.startsWith("http://"))
        ) {
            val msg = "Sumber audio tidak tersedia untuk diunduh secara offline."
            setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
            return@withContext Result.failure(IllegalStateException(msg))
        }

        val safeBase = sha256Short(song.id)
        val tempFile = File(downloadsDir(), "$safeBase.part")

        try {
            val request = Request.Builder()
                .url(resolvedUrl)
                .header("User-Agent", "SOREVIA-Android/1.0")
                .get()
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val msg = "Server audio menolak pengunduhan (HTTP ${response.code})."
                    setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val body = response.body ?: run {
                    val msg = "Respons audio kosong."
                    setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val contentLength = body.contentLength().coerceAtLeast(0L)
                if (contentLength > 0L && !hasEnoughFreeSpace(contentLength + 4 * 1024 * 1024L)) {
                    val msg = "Ruang penyimpanan tidak mencukupi untuk berkas ini."
                    setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                val mime = response.header("Content-Type")?.lowercase().orEmpty()
                val ext = when {
                    mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                    mime.contains("ogg") || mime.contains("opus") -> "ogg"
                    mime.contains("webm") -> "webm"
                    mime.contains("flac") -> "flac"
                    else -> "m4a"
                }
                val finalFile = File(downloadsDir(), "$safeBase.$ext")

                var downloaded = 0L
                val buffer = ByteArray(16 * 1024)
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            val fraction = if (contentLength > 0L) {
                                (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0.05f, 0.98f)
                            } else {
                                (0.1f + (downloaded % (2 * 1024 * 1024L)) / 3_000_000f).coerceIn(0.1f, 0.9f)
                            }
                            setProgress(
                                songId = song.id,
                                status = DownloadStatus.DOWNLOADING,
                                progress = fraction,
                                bytesDownloaded = downloaded,
                                totalBytes = contentLength
                            )
                        }
                        output.flush()
                    }
                }

                if (!tempFile.exists() || tempFile.length() < MIN_VALID_AUDIO_BYTES) {
                    tempFile.delete()
                    val msg = "Berkas unduhan rusak atau tidak lengkap."
                    setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
                    return@withContext Result.failure(IllegalStateException(msg))
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }

                val localCoverPath = cacheCoverArtwork(safeBase, song.coverUrl)
                val entity = DownloadedSongEntity(
                    songId = song.id,
                    localFilePath = finalFile.absolutePath,
                    localCoverPath = localCoverPath,
                    fileSizeBytes = finalFile.length(),
                    status = DownloadStatus.COMPLETED.name,
                    downloadedAt = System.currentTimeMillis()
                )
                setProgress(
                    songId = song.id,
                    status = DownloadStatus.COMPLETED,
                    progress = 1f,
                    bytesDownloaded = finalFile.length(),
                    totalBytes = finalFile.length()
                )
                Result.success(entity)
            }
        } catch (e: Exception) {
            tempFile.delete()
            val msg = e.message ?: "Gagal mengunduh lagu."
            setProgress(song.id, DownloadStatus.FAILED, errorMessage = msg)
            Result.failure(e)
        }
    }

    fun deleteDownloadedFiles(localFilePath: String?, localCoverPath: String?) {
        runCatching {
            if (!localFilePath.isNullOrBlank()) File(localFilePath).delete()
            if (!localCoverPath.isNullOrBlank()) File(localCoverPath).delete()
        }
    }

    fun clearProgress(songId: String) {
        _progressMap.update { it - songId }
    }

    private fun cacheCoverArtwork(safeBase: String, coverUrl: String?): String? {
        if (coverUrl.isNullOrBlank()) return null
        if (!coverUrl.startsWith("http://") && !coverUrl.startsWith("https://")) return null
        return runCatching {
            val req = Request.Builder().url(coverUrl).get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return null
                val bytes = resp.body?.bytes() ?: return null
                if (bytes.size < 100) return null
                val coverFile = File(coversDir(), "$safeBase.jpg")
                coverFile.writeBytes(bytes)
                coverFile.absolutePath
            }
        }.getOrNull()
    }

    private fun hasEnoughFreeSpace(requiredBytes: Long): Boolean {
        return runCatching {
            val stat = StatFs(context.filesDir.absolutePath)
            stat.availableBytes >= requiredBytes
        }.getOrDefault(true)
    }

    private fun setProgress(
        songId: String,
        status: DownloadStatus,
        progress: Float = 0f,
        bytesDownloaded: Long = 0L,
        totalBytes: Long = 0L,
        errorMessage: String? = null
    ) {
        _progressMap.update { current ->
            current + (songId to DownloadProgressState(
                songId = songId,
                status = status,
                progress = progress,
                bytesDownloaded = bytesDownloaded,
                totalBytes = totalBytes,
                errorMessage = errorMessage
            ))
        }
    }

    private fun sha256Short(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }

    companion object {
        private const val MIN_VALID_AUDIO_BYTES = 1024L
        private const val MIN_REQUIRED_FREE_BYTES = 15L * 1024L * 1024L
    }
}
