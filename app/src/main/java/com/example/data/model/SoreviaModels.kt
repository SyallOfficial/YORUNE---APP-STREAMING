package com.example.data.model

import java.util.Locale

enum class AppTab(val label: String) {
    HOME("Home"),
    EXPLORE("Explore"),
    LIBRARY("Library"),
    LISTEN_TOGETHER("Dengar Bersama"),
    PROFILE("Profile")
}

enum class CollectionType(
    val title: String,
    val shortDescription: String
) {
    FAVORITES("Favorites", "Lagu favorit yang kamu sukai"),
    DOWNLOADS("Unduhan", "Lagu tersimpan untuk diputar offline"),
    DEVICE_LOCAL("Tersimpan di Perangkat", "Audio lokal langsung dari perangkatmu"),
    TOP_50("Teratas Saya 50", "50 lagu yang paling sering kamu putar"),
    UPLOADED("Diunggah", "File musik pribadi yang kamu tambahkan")
}

enum class DownloadStatus {
    IDLE,
    DOWNLOADING,
    COMPLETED,
    FAILED
}

data class DownloadProgressState(
    val songId: String,
    val status: DownloadStatus,
    val progress: Float = 0f,
    val bytesDownloaded: Long = 0L,
    val totalBytes: Long = 0L,
    val errorMessage: String? = null
)

data class DownloadedTrackInfo(
    val song: Song,
    val localFilePath: String,
    val localCoverPath: String? = null,
    val fileSizeBytes: Long = 0L,
    val downloadedAt: Long = System.currentTimeMillis(),
    val status: DownloadStatus = DownloadStatus.COMPLETED
)

data class TopTrackEntry(
    val rank: Int,
    val song: Song,
    val playCount: Int,
    val lastPlayedAt: Long = 0L
)

data class UploadedTrackEntry(
    val song: Song,
    val localFilePath: String,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "audio/*",
    val importedAt: Long = System.currentTimeMillis()
)

enum class PlaylistSortOption(val label: String) {
    CUSTOM("Urutan Playlist"),
    TITLE_AZ("Judul A–Z"),
    ARTIST_AZ("Artis A–Z"),
    DURATION("Durasi")
}

enum class StreamingQuality(
    val label: String,
    val description: String
) {
    NORMAL("Normal", "96 kbps • Hemat kuota"),
    HIGH("Tinggi", "192 kbps • Seimbang"),
    LOSSLESS("Maksimal", "320 kbps • Kualitas studio")
}

enum class RepeatMode {
    OFF,
    ALL,
    ONE
}

enum class MusicSourceType {
    STREAMING,
    LOCAL
}

enum class ExploreFilter(val label: String) {
    ALL("Semua"),
    SONGS("Lagu"),
    ARTISTS("Artis"),
    ALBUMS("Album")
}

enum class LibraryFilter(val label: String) {
    ALL("Semua"),
    PLAYLISTS("Playlist"),
    LIKED("Favorites"),
    LOCAL("Koleksi Lokal"),
    ALBUMS("Album"),
    ARTISTS("Artis"),
    HISTORY("Baru Diputar")
}

enum class SortOption(val label: String) {
    RECENT("Terbaru"),
    TITLE_AZ("Judul A–Z"),
    ARTIST_AZ("Artis A–Z"),
    DURATION("Durasi")
}

data class UserSession(
    val userId: String = "",
    val email: String = "",
    val fullName: String = "Pendengar Sorevia",
    val avatarUrl: String? = null,
    val accessToken: String = "",
    val refreshToken: String = "",
    val isLocalMode: Boolean = false
) {
    val isSignedIn: Boolean get() = accessToken.isNotBlank() && userId.isNotBlank()
    val hasActiveAccess: Boolean get() = isSignedIn || isLocalMode
}

data class Artist(
    val id: String,
    val name: String,
    val bio: String = "",
    val imageUrl: String? = null,
    val genre: String = "Elektronik",
    val isFollowed: Boolean = false
)

data class Album(
    val id: String,
    val title: String,
    val artistId: String,
    val artistName: String,
    val coverUrl: String? = null,
    val releaseYear: Int = 2026,
    val isSaved: Boolean = false
)

data class Song(
    val id: String,
    val title: String,
    val artistName: String,
    val albumTitle: String = "Single",
    val artistId: String? = null,
    val albumId: String? = null,
    val genre: String = "Elektronik",
    val mood: String = "Fokus",
    val durationMs: Long = 0L,
    val coverUrl: String? = null,
    val coverArtBytes: ByteArray? = null,
    val audioUrl: String,
    val videoId: String? = null,
    val watchUrl: String? = null,
    val sourceType: MusicSourceType = MusicSourceType.STREAMING,
    val accentHex: Long = 0xFFFFFFFF,
    val releaseYear: Int = 2026,
    val isPopular: Boolean = false,
    val isNewRelease: Boolean = false,
    val isFavorite: Boolean = false
) {
    val isLocal: Boolean get() = sourceType == MusicSourceType.LOCAL
    val sourceBadge: String
        get() = when (sourceType) {
            MusicSourceType.LOCAL -> "LOKAL"
            MusicSourceType.STREAMING -> "ONLINE"
        }

    val resolvedVideoId: String?
        get() = videoId?.trim()?.takeIf { it.isNotBlank() }
            ?: extractYouTubeVideoId(watchUrl)
            ?: extractYouTubeVideoId(audioUrl)

    val needsStreamResolution: Boolean
        get() = sourceType == MusicSourceType.STREAMING &&
            resolvedVideoId != null &&
            isYouTubeWatchUrl(audioUrl)

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is Song) return false
        return id == other.id &&
            title == other.title &&
            artistName == other.artistName &&
            albumTitle == other.albumTitle &&
            audioUrl == other.audioUrl &&
            videoId == other.videoId &&
            watchUrl == other.watchUrl &&
            sourceType == other.sourceType &&
            isFavorite == other.isFavorite
    }

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + title.hashCode()
        result = 31 * result + audioUrl.hashCode()
        result = 31 * result + (videoId?.hashCode() ?: 0)
        result = 31 * result + isFavorite.hashCode()
        return result
    }
}

data class ArtistDetail(
    val artist: Artist,
    val topSongs: List<Song> = emptyList(),
    val topAlbums: List<Album> = emptyList(),
    val similarArtists: List<Artist> = emptyList()
)

data class AlbumDetail(
    val album: Album,
    val description: String = "",
    val songs: List<Song> = emptyList()
)

data class LyricLine(
    val timeSec: Double,
    val text: String,
    val translation: String? = null
)

data class LyricsState(
    val videoId: String? = null,
    val isLoading: Boolean = false,
    val type: String = "none",
    val lines: List<LyricLine> = emptyList(),
    val errorMessage: String? = null,
    val isOfflineError: Boolean = false
) {
    val isSynced: Boolean
        get() = lines.isNotEmpty() && (type.equals("synced", ignoreCase = true) || lines.any { it.timeSec > 0.0 })
}

data class Playlist(
    val id: String,
    val name: String,
    val description: String = "",
    val coverUrl: String? = null,
    val isPublic: Boolean = false,
    val isEditorial: Boolean = false,
    val songIds: List<String> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ListeningHistoryEntry(
    val songId: String,
    val playedAt: Long,
    val lastPositionMs: Long
)

data class PlayerState(
    val currentSong: Song? = null,
    val queue: List<Song> = emptyList(),
    val currentIndex: Int = -1,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatMode = RepeatMode.OFF,
    val volume: Float = 0.9f,
    val isMuted: Boolean = false,
    val errorMessage: String? = null,
    val playbackNotice: String? = null
)

data class AuthUiState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null
)

fun isYouTubeWatchUrl(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val lower = url.trim().lowercase()
    return (lower.contains("youtube.com/watch") ||
        lower.contains("youtu.be/") ||
        lower.contains("music.youtube.com/watch")) &&
        !lower.contains("googlevideo.com")
}

fun extractYouTubeVideoId(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val trimmed = url.trim()
    val vRegex = Regex("[?&]v=([a-zA-Z0-9_-]{6,})")
    vRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    val shortRegex = Regex("youtu\\.be/([a-zA-Z0-9_-]{6,})")
    shortRegex.find(trimmed)?.groupValues?.getOrNull(1)?.let { return it }
    return null
}

fun formatDuration(ms: Long): String {
    if (ms <= 0L) return "0:00"
    val totalSeconds = ms / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

fun formatTotalDuration(totalMs: Long): String {
    if (totalMs <= 0L) return "0 mnt"
    val totalMinutes = (totalMs / 60_000L).coerceAtLeast(1L)
    val hours = totalMinutes / 60L
    val minutes = totalMinutes % 60L
    return if (hours > 0L) {
        if (minutes > 0L) "$hours j $minutes mnt" else "$hours j"
    } else {
        "$totalMinutes mnt"
    }
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return "0 KB"
    val kb = bytes / 1024.0
    if (kb < 1024.0) return String.format(Locale.US, "%.0f KB", kb.coerceAtLeast(1.0))
    val mb = kb / 1024.0
    if (mb < 1024.0) return String.format(Locale.US, "%.1f MB", mb)
    val gb = mb / 1024.0
    return String.format(Locale.US, "%.2f GB", gb)
}
