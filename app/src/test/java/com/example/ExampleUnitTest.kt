package com.example

import com.example.data.model.Album
import com.example.data.model.Artist
import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import com.example.data.model.formatDuration
import com.example.data.source.CatalogMetadataExtractor
import com.example.data.source.isValidPlayableUri
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun formatDuration_formatsMinutesAndSecondsCorrectly() {
        assertEquals("0:00", formatDuration(0L))
        assertEquals("0:24", formatDuration(24_000L))
        assertEquals("3:05", formatDuration(185_000L))
    }

    @Test
    fun isValidPlayableUri_validatesOnlineAndLocalSchemesOnly() {
        assertTrue(isValidPlayableUri("https://cdn.example.com/track.mp3"))
        assertTrue(isValidPlayableUri("http://cdn.example.com/track.mp3"))
        assertTrue(isValidPlayableUri("content://media/external/audio/123"))
        assertTrue(isValidPlayableUri("file:///storage/emulated/0/Music/track.mp3"))
        assertFalse(isValidPlayableUri(""))
        assertFalse(isValidPlayableUri("ftp://invalid.example.com/track.mp3"))
    }

    @Test
    fun songSourceBadge_onlyReflectsOnlineOrLocal() {
        val online = Song(
            id = "1",
            title = "Track Online",
            artistName = "Artist A",
            audioUrl = "https://cdn.example.com/1.mp3",
            sourceType = MusicSourceType.STREAMING
        )
        val local = online.copy(
            id = "2",
            sourceType = MusicSourceType.LOCAL,
            audioUrl = "content://media/external/audio/2"
        )
        assertEquals("ONLINE", online.sourceBadge)
        assertEquals("LOKAL", local.sourceBadge)
    }

    @Test
    fun catalogMetadataExtractor_mergesRemoteArtistsAndAlbumsWithSongs() {
        val songs = listOf(
            Song(
                id = "s1",
                title = "Nocturne",
                artistName = "Sorevia Ensemble",
                albumTitle = "Monochrome",
                artistId = "a1",
                albumId = "alb1",
                genre = "Ambient",
                coverUrl = "https://cdn.example.com/cover.jpg",
                audioUrl = "https://cdn.example.com/s1.mp3"
            )
        )
        val remoteArtists = listOf(
            Artist(id = "a1", name = "Sorevia Ensemble", bio = "Studio", genre = "Ambient")
        )
        val remoteAlbums = listOf(
            Album(id = "alb1", title = "Monochrome", artistId = "a1", artistName = "")
        )

        val mergedArtists = CatalogMetadataExtractor.mergeArtists(
            songs = songs,
            remoteArtists = remoteArtists,
            followedNames = setOf("Sorevia Ensemble")
        )
        val mergedAlbums = CatalogMetadataExtractor.mergeAlbums(
            songs = songs,
            remoteAlbums = remoteAlbums,
            remoteArtists = remoteArtists,
            savedTitles = setOf("Monochrome")
        )

        assertEquals(1, mergedArtists.size)
        assertTrue(mergedArtists.first().isFollowed)
        assertEquals(1, mergedAlbums.size)
        assertEquals("Sorevia Ensemble", mergedAlbums.first().artistName)
        assertTrue(mergedAlbums.first().isSaved)
    }
}
