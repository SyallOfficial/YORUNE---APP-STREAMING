package com.example

import com.example.data.model.MusicSourceType
import com.example.data.model.Song
import com.example.data.model.extractYouTubeVideoId
import com.example.data.model.isYouTubeWatchUrl
import com.example.data.remote.SoreviaApiConfig
import com.example.data.remote.SoreviaMusicApiService
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SoreviaMusicApiParserTest {

    @Test
    fun buildEndpointUrl_andAudioFallbackUrl_matchMalzOfficialContract() {
        val base = "https://malz-official.com/music/api.php?endpoint="
        val searchUrl = SoreviaApiConfig.buildEndpointUrl(
            action = "search",
            params = mapOf("query" to "Tulus Hati", "type" to "all"),
            base = base
        )
        assertEquals(
            "https://malz-official.com/music/api.php?endpoint=search&query=Tulus%20Hati&type=all",
            searchUrl
        )

        val ytplayUrl = SoreviaApiConfig.buildEndpointUrl(
            action = "ytplay",
            base = base
        )
        assertEquals("https://malz-official.com/music/api.php?endpoint=ytplay", ytplayUrl)

        val audioFallback = SoreviaApiConfig.buildAudioFallbackUrl(
            videoId = "dQw4w9WgXcQ",
            base = base
        )
        assertEquals("https://malz-official.com/music/audio?id=dQw4w9WgXcQ", audioFallback)
    }

    @Test
    fun songHelpers_detectYouTubeWatchUrlsAndVideoIds() {
        assertTrue(isYouTubeWatchUrl("https://music.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertTrue(isYouTubeWatchUrl("https://youtube.com/watch?v=abc12345&si=xyz"))
        assertTrue(isYouTubeWatchUrl("https://youtu.be/abc12345"))
        assertFalse(isYouTubeWatchUrl("https://rr3---sn.googlevideo.com/videoplayback?id=1"))

        assertEquals("abc12345", extractYouTubeVideoId("https://music.youtube.com/watch?v=abc12345&list=RD"))
        assertEquals("xyz98765", extractYouTubeVideoId("https://youtu.be/xyz98765"))

        val apiSong = Song(
            id = "v_999999",
            title = "API Song",
            artistName = "Sorevia",
            audioUrl = "https://music.youtube.com/watch?v=v_999999",
            videoId = "v_999999",
            sourceType = MusicSourceType.STREAMING
        )
        assertTrue(apiSong.needsStreamResolution)
        assertEquals("v_999999", apiSong.resolvedVideoId)

        val directSong = apiSong.copy(
            videoId = null,
            audioUrl = "https://cdn.example.com/audio.mp3"
        )
        assertFalse(directSong.needsStreamResolution)
    }

    @Test
    fun parseDurationToMs_handlesColonDotAndSecondsFormats() {
        assertEquals(180_000L, SoreviaMusicApiService.parseDurationToMs("3.00"))
        assertEquals(221_000L, SoreviaMusicApiService.parseDurationToMs("3:41"))
        assertEquals(3_725_000L, SoreviaMusicApiService.parseDurationToMs("1:02:05"))
        assertEquals(200_000L, SoreviaMusicApiService.parseDurationToMs("200"))
        assertEquals(0L, SoreviaMusicApiService.parseDurationToMs(""))
    }

    @Test
    fun pickBestThumbnail_andUpgradeYtThumb_preferSquareAndWebp() {
        val obj = JSONObject(
            """
            {
              "thumbnails": [
                {"url": "https://i.ytimg.com/vi/abc123/hqdefault.jpg", "width": 480, "height": 360},
                {"url": "https://lh3.googleusercontent.com/cover=w544-h544-l90-rj", "width": 544, "height": 544}
              ]
            }
            """.trimIndent()
        )
        assertEquals(
            "https://lh3.googleusercontent.com/cover=w544-h544-l90-rj",
            SoreviaMusicApiService.pickBestThumbnail(obj, fallbackVideoId = "abc123")
        )

        val ytUpgraded = SoreviaMusicApiService.upgradeYtThumb("https://i.ytimg.com/vi/abc123/hqdefault.jpg")
        assertEquals("https://i.ytimg.com/vi_webp/abc123/hqdefault.webp", ytUpgraded)

        val fallback = SoreviaMusicApiService.pickBestThumbnail(JSONObject("{}"), fallbackVideoId = "vid777")
        assertEquals("https://i.ytimg.com/vi_webp/vid777/hqdefault.webp", fallback)
    }

    @Test
    fun parseSearchResponse_extractsSongsArtistsAndAlbums() {
        val json = JSONObject(
            """
            {
              "result": {
                "songs": [
                  {
                    "videoId": "vid_001",
                    "title": "Hati-Hati di Jalan",
                    "artist": "Tulus - Topic",
                    "album": "Manusia",
                    "artistId": "UC_TULUS",
                    "albumId": "MPREb_MANUSIA",
                    "duration": "4:02",
                    "thumbnails": [{"url": "https://lh3.googleusercontent.com/tulus=w544-h544", "width": 544, "height": 544}]
                  }
                ],
                "artists": [
                  {
                    "artistId": "UC_TULUS",
                    "name": "Tulus - Topic",
                    "subtitle": "Artis Indonesia",
                    "thumbnail": "https://lh3.googleusercontent.com/art=w544-h544"
                  }
                ],
                "albums": [
                  {
                    "id": "MPREb_MANUSIA",
                    "title": "Manusia",
                    "artist": "Tulus",
                    "year": "2022",
                    "thumbnail": "https://lh3.googleusercontent.com/alb=w544-h544"
                  }
                ]
              }
            }
            """.trimIndent()
        )

        val res = SoreviaMusicApiService.parseSearchResponse(json, fallbackQuery = "Tulus", markPopular = true)
        assertEquals(1, res.songs.size)
        val song = res.songs.first()
        assertEquals("vid_001", song.id)
        assertEquals("Tulus", song.artistName)
        assertEquals("Manusia", song.albumTitle)
        assertEquals("UC_TULUS", song.artistId)
        assertEquals("MPREb_MANUSIA", song.albumId)
        assertEquals(242_000L, song.durationMs)
        assertTrue(song.needsStreamResolution)
        assertTrue(song.isPopular)

        assertEquals(1, res.artists.size)
        assertEquals("Tulus", res.artists.first().name)
        assertEquals("UC_TULUS", res.artists.first().id)

        assertEquals(1, res.albums.size)
        assertEquals("MPREb_MANUSIA", res.albums.first().id)
        assertEquals(2022, res.albums.first().releaseYear)
    }

    @Test
    fun parseSuggestResponse_handlesArrayAndResultObjectFormats() {
        assertEquals(
            listOf("tulus", "tulus manusia"),
            SoreviaMusicApiService.parseSuggestResponse("""["tulus", "tulus manusia"]""")
        )
        assertEquals(
            listOf("bernadya", "bernadya satu bulan"),
            SoreviaMusicApiService.parseSuggestResponse("""{"result":["bernadya","bernadya satu bulan"]}""")
        )
        assertEquals(emptyList<String>(), SoreviaMusicApiService.parseSuggestResponse(""))
    }

    @Test
    fun parseArtistAndAlbumDetailResponses_mapTopSongsAndAlbums() {
        val artistJson = JSONObject(
            """
            {
              "result": {
                "artistId": "UC_NDK",
                "name": "Nadin Amizah",
                "thumbnail": "https://lh3.googleusercontent.com/nadin=w800-h800",
                "topSongs": [
                  {"videoId": "s_10", "title": "Bertaut", "duration": "5:15"}
                ],
                "topAlbums": [
                  {"id": "MPREb_SELAMAT", "title": "Selamat Ulang Tahun", "year": "2020"}
                ],
                "topSingles": [
                  {"id": "MPREb_RAYUAN", "title": "Rayuan Perempuan Gila", "year": "2023"}
                ]
              }
            }
            """.trimIndent()
        )
        val artistDetail = SoreviaMusicApiService.parseArtistDetailResponse(artistJson)
        assertEquals("Nadin Amizah", artistDetail.artist.name)
        assertEquals(1, artistDetail.topSongs.size)
        assertEquals("Nadin Amizah", artistDetail.topSongs.first().artistName)
        assertEquals(2, artistDetail.topAlbums.size)

        val albumJson = JSONObject(
            """
            {
              "result": {
                "id": "MPREb_SELAMAT",
                "title": "Selamat Ulang Tahun",
                "description": "Album • Nadin Amizah • 2020",
                "thumbnail": "https://lh3.googleusercontent.com/album=w800-h800",
                "songs": [
                  {"videoId": "s_11", "title": "Sorak Sorai", "artist": "Nadin Amizah", "duration": "4:21"}
                ]
              }
            }
            """.trimIndent()
        )
        val albumDetail = SoreviaMusicApiService.parseAlbumDetailResponse(albumJson)
        assertEquals("Selamat Ulang Tahun", albumDetail.album.title)
        assertEquals(2020, albumDetail.album.releaseYear)
        assertEquals(1, albumDetail.songs.size)
        assertEquals("Sorak Sorai", albumDetail.songs.first().title)
        val albumUnknownArtistJson = JSONObject(
            """
            {
              "result": {
                "id": "MPREb_1uocyMZbPZk",
                "title": "30",
                "description": "Album • Adele",
                "songs": [
                  {"videoId": "U3ASj1L6_sY", "title": "Easy On Me", "artist": "Unknown Artist", "duration": "3:45"}
                ]
              }
            }
            """.trimIndent()
        )
        val adeleAlbum = SoreviaMusicApiService.parseAlbumDetailResponse(albumUnknownArtistJson)
        assertEquals("Adele", adeleAlbum.album.artistName)
        assertEquals("Adele", adeleAlbum.songs.first().artistName)
    }

    @Test
    fun extractAudioUrl_prioritizesResultDownloadAudioAndWhitelistedHosts() {
        val mixedJson = JSONObject(
            """
            {
              "result": {
                "link": "https://example.org/promo",
                "download": {
                  "audio": "https://cdn405.savetube.vip/media/dQw4w9WgXcQ/track.mp3"
                }
              }
            }
            """.trimIndent()
        )
        val extracted = SoreviaMusicApiService.extractAudioUrl(mixedJson)
        assertEquals(
            "https://cdn405.savetube.vip/media/dQw4w9WgXcQ/track.mp3",
            extracted
        )
        assertTrue(SoreviaMusicApiService.isAllowedAudioHost("https://malz-official.com/music/audio?id=dQw4w9WgXcQ"))
        assertTrue(SoreviaMusicApiService.isAllowedAudioHost("https://cdn.savetube.vip/track.mp3"))
        assertFalse(SoreviaMusicApiService.isAllowedAudioHost("https://untrusted.example.com/audio.mp3"))

        assertNull(SoreviaMusicApiService.extractAudioUrl(JSONObject("""{"result":{}}""")))
    }

    @Test
    fun parseLyricsResponse_extractsSyncedLinesAndTranslations() {
        val lyricsJson = JSONObject(
            """
            {
              "result": {
                "videoId": "vid_001",
                "lyrics": {
                  "type": "synced",
                  "lines": [
                    {"time": 12.5, "text": "Baris pertama", "translation": "First line"},
                    {"time": 18.0, "text": "Baris kedua"}
                  ]
                }
              }
            }
            """.trimIndent()
        )
        val state = SoreviaMusicApiService.parseLyricsResponse(lyricsJson, fallbackVideoId = "vid_001")
        assertNotNull(state)
        assertEquals("vid_001", state.videoId)
        assertEquals("synced", state.type)
        assertEquals(2, state.lines.size)
        assertEquals(12.5, state.lines[0].timeSec, 0.001)
        assertEquals("First line", state.lines[0].translation)
        assertNull(state.lines[1].translation)
        assertTrue(state.isSynced)
    }

    @Test
    fun parseLyricsResponse_handlesLrcPlainStringsSortingAndEmpty() {
        val lrcJson = JSONObject(
            """
            {
              "result": {
                "videoId": "vid_lrc",
                "lyrics": "[00:25.00]Baris kedua\n[00:10.50]Baris pertama"
              }
            }
            """.trimIndent()
        )
        val lrcState = SoreviaMusicApiService.parseLyricsResponse(lrcJson, fallbackVideoId = "vid_lrc")
        assertTrue(lrcState.isSynced)
        assertEquals("synced", lrcState.type)
        assertEquals(2, lrcState.lines.size)
        assertEquals(10.5, lrcState.lines[0].timeSec, 0.01)
        assertEquals("Baris pertama", lrcState.lines[0].text)
        assertEquals(25.0, lrcState.lines[1].timeSec, 0.01)

        val plainJson = JSONObject(
            """
            {
              "result": {
                "videoId": "vid_plain",
                "lyrics": {
                  "type": "plain",
                  "lines": ["Baris polos satu", "Baris polos dua"]
                }
              }
            }
            """.trimIndent()
        )
        val plainState = SoreviaMusicApiService.parseLyricsResponse(plainJson, fallbackVideoId = "vid_plain")
        assertFalse(plainState.isSynced)
        assertEquals("plain", plainState.type)
        assertEquals(2, plainState.lines.size)

        val emptyJson = JSONObject("""{"result":{"videoId":"vid_none"}}""")
        val emptyState = SoreviaMusicApiService.parseLyricsResponse(emptyJson, fallbackVideoId = "vid_none")
        assertFalse(emptyState.isSynced)
        assertEquals("none", emptyState.type)
        assertTrue(emptyState.lines.isEmpty())
    }
}
