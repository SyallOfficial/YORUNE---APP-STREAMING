package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface SoreviaDao {
    @Query("SELECT * FROM songs ORDER BY addedAt DESC")
    fun observeAllSongs(): Flow<List<SongEntity>>

    @Query("SELECT * FROM songs WHERE sourceType = 'LOCAL' ORDER BY addedAt DESC")
    fun observeLocalSongs(): Flow<List<SongEntity>>

    @Upsert
    suspend fun upsertSongs(songs: List<SongEntity>)

    @Upsert
    suspend fun upsertSong(song: SongEntity)

    @Query("DELETE FROM songs WHERE id = :songId")
    suspend fun deleteSong(songId: String)

    @Query("DELETE FROM songs WHERE sourceType = 'BUNDLED'")
    suspend fun deleteLegacyBundledSongs()

    @Query("SELECT songId FROM favorites ORDER BY createdAt DESC")
    fun observeFavoriteSongIds(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE songId = :songId")
    suspend fun removeFavorite(songId: String)

    @Query("DELETE FROM favorites")
    suspend fun clearFavorites()

    @Query("SELECT * FROM playlists ORDER BY isEditorial DESC, updatedAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Upsert
    suspend fun upsertPlaylist(playlist: PlaylistEntity)

    @Query("DELETE FROM playlists WHERE id = :playlistId")
    suspend fun deletePlaylist(playlistId: String)

    @Query("DELETE FROM playlists WHERE id LIKE 'pl_ed_%'")
    suspend fun deleteLegacyDemoPlaylists()

    @Query("SELECT * FROM playlist_songs ORDER BY position ASC")
    fun observePlaylistSongRefs(): Flow<List<PlaylistSongCrossRef>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addSongToPlaylist(ref: PlaylistSongCrossRef)

    @Query("DELETE FROM playlist_songs WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun removeSongFromPlaylist(playlistId: String, songId: String)

    @Query("SELECT COUNT(*) FROM playlist_songs WHERE playlistId = :playlistId")
    suspend fun countSongsInPlaylist(playlistId: String): Int

    @Query("SELECT * FROM listening_history ORDER BY playedAt DESC LIMIT 30")
    fun observeListeningHistory(): Flow<List<ListeningHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertHistory(entry: ListeningHistoryEntity)

    @Query("UPDATE playlist_songs SET position = :position WHERE playlistId = :playlistId AND songId = :songId")
    suspend fun updatePlaylistSongPosition(playlistId: String, songId: String, position: Int)

    @Query("SELECT songId FROM playlist_songs WHERE playlistId = :playlistId ORDER BY position ASC")
    suspend fun getPlaylistSongIds(playlistId: String): List<String>

    @Query("SELECT * FROM downloaded_songs ORDER BY downloadedAt DESC")
    fun observeDownloadedSongs(): Flow<List<DownloadedSongEntity>>

    @Upsert
    suspend fun upsertDownloadedSong(entity: DownloadedSongEntity)

    @Query("DELETE FROM downloaded_songs WHERE songId = :songId")
    suspend fun deleteDownloadedSong(songId: String)

    @Query("SELECT * FROM downloaded_songs WHERE songId = :songId LIMIT 1")
    suspend fun getDownloadedSong(songId: String): DownloadedSongEntity?

    @Query("SELECT * FROM uploaded_songs ORDER BY importedAt DESC")
    fun observeUploadedSongs(): Flow<List<UploadedSongEntity>>

    @Upsert
    suspend fun upsertUploadedSong(entity: UploadedSongEntity)

    @Query("DELETE FROM uploaded_songs WHERE songId = :songId")
    suspend fun deleteUploadedSong(songId: String)

    @Query("SELECT * FROM uploaded_songs WHERE songId = :songId LIMIT 1")
    suspend fun getUploadedSong(songId: String): UploadedSongEntity?

    @Query("UPDATE songs SET title = :title, artistName = :artistName, albumTitle = :albumTitle WHERE id = :songId")
    suspend fun updateSongMetadata(songId: String, title: String, artistName: String, albumTitle: String)

    @Query("SELECT * FROM track_play_stats WHERE playCount > 0 ORDER BY playCount DESC, lastPlayedAt DESC LIMIT 50")
    fun observeTopTrackStats(): Flow<List<TrackPlayStatEntity>>

    @Query("SELECT * FROM track_play_stats")
    suspend fun getAllTrackPlayStats(): List<TrackPlayStatEntity>

    @Query("SELECT * FROM track_play_stats WHERE songId = :songId LIMIT 1")
    suspend fun getTrackPlayStat(songId: String): TrackPlayStatEntity?

    @Upsert
    suspend fun upsertTrackPlayStat(stat: TrackPlayStatEntity)

    @Upsert
    suspend fun upsertTrackPlayStats(stats: List<TrackPlayStatEntity>)
}
