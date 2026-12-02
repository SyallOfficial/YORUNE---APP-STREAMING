package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.MusicSourceType

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: String,
    val title: String,
    val artistName: String,
    val albumTitle: String,
    val artistId: String?,
    val albumId: String?,
    val genre: String,
    val mood: String,
    val durationMs: Long,
    val coverUrl: String?,
    val audioUrl: String,
    val videoId: String? = null,
    val watchUrl: String? = null,
    val sourceType: String = MusicSourceType.STREAMING.name,
    val accentHex: Long = 0xFFC7F36B,
    val releaseYear: Int = 2026,
    val isPopular: Boolean = false,
    val isNewRelease: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val coverUrl: String?,
    val isPublic: Boolean = false,
    val isEditorial: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "playlist_songs",
    primaryKeys = ["playlistId", "songId"],
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = SongEntity::class,
            parentColumns = ["id"],
            childColumns = ["songId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("playlistId"), Index("songId")]
)
data class PlaylistSongCrossRef(
    val playlistId: String,
    val songId: String,
    val position: Int,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val songId: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "listening_history")
data class ListeningHistoryEntity(
    @PrimaryKey val songId: String,
    val playedAt: Long = System.currentTimeMillis(),
    val lastPositionMs: Long = 0L
)

@Entity(tableName = "downloaded_songs")
data class DownloadedSongEntity(
    @PrimaryKey val songId: String,
    val localFilePath: String,
    val localCoverPath: String? = null,
    val fileSizeBytes: Long = 0L,
    val status: String = "COMPLETED",
    val downloadedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "uploaded_songs")
data class UploadedSongEntity(
    @PrimaryKey val songId: String,
    val localFilePath: String,
    val fileSizeBytes: Long = 0L,
    val mimeType: String = "audio/*",
    val importedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "track_play_stats")
data class TrackPlayStatEntity(
    @PrimaryKey val songId: String,
    val playCount: Int = 0,
    val lastPlayedAt: Long = System.currentTimeMillis()
)
