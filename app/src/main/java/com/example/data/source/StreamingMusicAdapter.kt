package com.example.data.source

import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.Playlist
import com.example.data.model.Song
import com.example.data.remote.SupabaseDatabaseService

interface MusicCatalogAdapter {
    suspend fun fetchSongs(accessToken: String?): List<Song>
}

class SupabaseCatalogAdapter(
    private val dbService: SupabaseDatabaseService
) : MusicCatalogAdapter {

    override suspend fun fetchSongs(accessToken: String?): List<Song> {
        return dbService.fetchCatalogSongs(accessToken).filter { song ->
            isValidPlayableUri(song.audioUrl)
        }
    }

    suspend fun fetchPublicPlaylists(
        accessToken: String?,
        excludeUserId: String? = null
    ): List<Playlist> = dbService.fetchPublicPlaylists(accessToken, excludeUserId)

    suspend fun fetchArtists(accessToken: String?): List<Artist> =
        dbService.fetchCatalogArtists(accessToken)

    suspend fun fetchAlbums(accessToken: String?): List<Album> =
        dbService.fetchCatalogAlbums(accessToken)
}

object CatalogMetadataExtractor {

    fun mergeArtists(
        songs: List<Song>,
        remoteArtists: List<Artist>,
        followedNames: Set<String>
    ): List<Artist> {
        val songCountsByArtist = songs.groupBy { it.artistName.trim().lowercase() }
        val remoteById = remoteArtists.associateBy { it.id }
        val remoteByName = remoteArtists.associateBy { it.name.trim().lowercase() }

        val merged = mutableMapOf<String, Artist>()

        remoteArtists.forEach { artist ->
            val key = artist.name.trim().lowercase()
            val matchingSongs = songCountsByArtist[key].orEmpty()
            val bioText = artist.bio.ifBlank {
                if (matchingSongs.isNotEmpty()) "${matchingSongs.size} lagu tersedia" else "Artis Katalog Sorevia"
            }
            merged[key] = artist.copy(
                bio = bioText,
                isFollowed = followedNames.contains(artist.name)
            )
        }

        songs.groupBy { it.artistName }.entries.forEachIndexed { idx, (name, artistSongs) ->
            val key = name.trim().lowercase()
            if (key.isBlank() || merged.containsKey(key)) return@forEachIndexed
            val first = artistSongs.first()
            val matchedRemote = first.artistId?.let { remoteById[it] } ?: remoteByName[key]
            merged[key] = Artist(
                id = matchedRemote?.id ?: first.artistId ?: "art_$idx",
                name = name,
                bio = matchedRemote?.bio?.ifBlank { "${artistSongs.size} lagu tersedia" }
                    ?: "${artistSongs.size} lagu tersedia",
                imageUrl = matchedRemote?.imageUrl ?: first.coverUrl,
                genre = matchedRemote?.genre?.ifBlank { first.genre } ?: first.genre,
                isFollowed = followedNames.contains(name)
            )
        }

        return merged.values.toList()
    }

    fun mergeAlbums(
        songs: List<Song>,
        remoteAlbums: List<Album>,
        remoteArtists: List<Artist>,
        savedTitles: Set<String>
    ): List<Album> {
        val artistNameById = remoteArtists.associate { it.id to it.name }
        val merged = mutableMapOf<String, Album>()

        remoteAlbums.forEach { album ->
            val key = album.title.trim().lowercase()
            val songsInAlbum = songs.filter { it.albumId == album.id || it.albumTitle.equals(album.title, ignoreCase = true) }
            val resolvedArtist = album.artistName.ifBlank {
                artistNameById[album.artistId]
                    ?: songsInAlbum.firstOrNull()?.artistName
                    ?: "Artis Sorevia"
            }
            merged[key] = album.copy(
                artistName = resolvedArtist,
                coverUrl = album.coverUrl ?: songsInAlbum.firstOrNull()?.coverUrl,
                isSaved = savedTitles.contains(album.title)
            )
        }

        songs.groupBy { it.albumTitle }.entries.forEachIndexed { idx, (title, albumSongs) ->
            val key = title.trim().lowercase()
            if (key.isBlank() || merged.containsKey(key)) return@forEachIndexed
            val first = albumSongs.first()
            merged[key] = Album(
                id = first.albumId ?: "alb_$idx",
                title = title,
                artistId = first.artistId ?: "art_$idx",
                artistName = first.artistName,
                coverUrl = first.coverUrl,
                releaseYear = first.releaseYear,
                isSaved = savedTitles.contains(title)
            )
        }

        return merged.values.toList()
    }
}

fun isValidPlayableUri(url: String?): Boolean {
    if (url.isNullOrBlank()) return false
    val trimmed = url.trim()
    return trimmed.startsWith("https://") ||
        trimmed.startsWith("http://") ||
        trimmed.startsWith("content://") ||
        trimmed.startsWith("file://")
}
