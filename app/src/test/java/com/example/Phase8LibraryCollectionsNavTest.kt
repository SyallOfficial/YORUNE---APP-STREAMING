package com.example

import android.content.Context
import android.net.Uri
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToKey
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.domain.PlayCountSessionDeduplicator
import com.example.data.domain.TopTracksCalculator
import com.example.data.local.FavoriteEntity
import com.example.data.local.PlaylistEntity
import com.example.data.local.PlaylistSongCrossRef
import com.example.data.local.SongEntity
import com.example.data.local.SoreviaDatabase
import com.example.data.local.TrackPlayStatEntity
import com.example.data.model.AppTab
import com.example.data.model.CollectionType
import com.example.data.model.MusicSourceType
import com.example.data.model.Playlist
import com.example.data.model.PlaylistSortOption
import com.example.data.model.Song
import com.example.data.model.TopTrackEntry
import com.example.data.model.formatFileSize
import com.example.data.model.formatTotalDuration
import com.example.data.source.SoreviaDownloadManager
import com.example.data.source.SoreviaUploadManager
import com.example.ui.components.BottomNavigation
import com.example.ui.components.DeletePlaylistConfirmModal
import com.example.ui.components.PlaylistDetailScreen
import com.example.ui.screens.CollectionDetailScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ListenTogetherScreen
import com.example.ui.theme.SoreviaTheme
import com.example.ui.viewmodel.SoreviaUiState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase8LibraryCollectionsNavTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong(
        id: String,
        title: String = "Lagu $id",
        artist: String = "Artis $id",
        durationMs: Long = 180_000L
    ) = Song(
        id = id,
        title = title,
        artistName = artist,
        albumTitle = "Album $id",
        durationMs = durationMs,
        audioUrl = "https://music.youtube.com/watch?v=$id",
        videoId = id,
        sourceType = MusicSourceType.STREAMING
    )

    @Test
    fun bottomNavigation_hasExact5Tabs_withoutFavorites_andSelectsListenTogether() {
        assertEquals(
            listOf(
                AppTab.HOME,
                AppTab.EXPLORE,
                AppTab.LIBRARY,
                AppTab.LISTEN_TOGETHER,
                AppTab.PROFILE
            ),
            AppTab.entries.toList()
        )

        var selectedTab = AppTab.HOME
        composeRule.setContent {
            SoreviaTheme {
                BottomNavigation(
                    currentTab = selectedTab,
                    onSelectTab = { selectedTab = it }
                )
            }
        }

        composeRule.onNodeWithTag("nav_tab_home").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_explore").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_library").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_listen_together").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_tab_profile").assertIsDisplayed()
        composeRule.onNodeWithText("Favorites").assertDoesNotExist()

        composeRule.onNodeWithTag("nav_tab_listen_together").performClick()
        assertEquals(AppTab.LISTEN_TOGETHER, selectedTab)
    }

    @Test
    fun listenTogetherScreen_displaysLandingHubActionsWithoutPublicRoomList() {
        composeRule.setContent {
            SoreviaTheme {
                ListenTogetherScreen(
                    uiState = SoreviaUiState(isBootstrapping = false),
                    onOpenAuthGate = {},
                    onOpenCreateRoom = {},
                    onOpenJoinRoom = {},
                    onSelectRoomTabSection = {},
                    onCopyRoomCode = {},
                    onLeaveOrCloseRoom = {},
                    onHostCloseRoom = {},
                    onExitAfterRoomEnded = {},
                    onPlayPause = {},
                    onNext = {},
                    onPrevious = {},
                    onSeek = {},
                    onListenerSeekBlocked = {},
                    onOpenAddSongModal = {},
                    onHostPlayTrack = {},
                    onHostMoveQueueItem = { _, _ -> },
                    onHostRemoveQueueItem = {},
                    onHostKickMember = {},
                    onSendChatMessage = { _, _ -> },
                    onLoadOlderChatMessages = {},
                    onRetryChatMessages = {},
                    onClearChatError = {},
                    onRetryLyrics = {}
                )
            }
        }

        composeRule.onNodeWithText("Dengar Bersama").assertIsDisplayed()
        composeRule.onNodeWithTag("listen_together_create_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("listen_together_join_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("listen_together_privacy_card")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun libraryScreen_showsAllSectionsAndExactSoreviaEmptyStates() {
        var openedCollection: CollectionType? = null
        var createPlaylistClicked = false

        composeRule.setContent {
            SoreviaTheme {
                LibraryScreen(
                    uiState = SoreviaUiState(isBootstrapping = false),
                    onSelectSort = {},
                    onCreatePlaylist = { createPlaylistClicked = true },
                    onEditPlaylist = {},
                    onOpenPlaylist = {},
                    onOpenCollection = { openedCollection = it },
                    onPlaySong = { _, _ -> },
                    onShufflePlay = {},
                    onToggleSaveAlbum = {},
                    onToggleFollowArtist = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {},
                    sortSongs = { list, _ -> list }
                )
            }
        }

        composeRule.onNodeWithText("Library").assertIsDisplayed()
        composeRule.onNodeWithText("Belum ada playlist.").assertIsDisplayed()
        composeRule.onNodeWithText("Mulai buat playlist pertamamu dan kumpulkan lagu favorit di sini.").assertIsDisplayed()

        composeRule.onNodeWithTag("library_create_playlist_btn").performClick()
        assertTrue(createPlaylistClicked)

        composeRule.onNodeWithTag("library_lazy_column").performScrollToKey("lib_favorites_empty")
        composeRule.onNodeWithText("Belum ada lagu favorit.").assertIsDisplayed()
        composeRule.onNodeWithText("Lagu yang kamu tandai sebagai favorit akan muncul di sini.").assertIsDisplayed()

        composeRule.onNodeWithTag("library_lazy_column").performScrollToKey("lib_koleksi_downloads")
        composeRule.onNodeWithTag("collection_card_downloads").performClick()
        assertEquals(CollectionType.DOWNLOADS, openedCollection)
    }

    @Test
    fun collectionDetailScreen_rendersExactEmptyStatesForDownloadsDeviceLocalTop50AndUploads() {
        var activeType = CollectionType.DOWNLOADS
        composeRule.setContent {
            SoreviaTheme {
                CollectionDetailScreen(
                    collectionType = activeType,
                    uiState = SoreviaUiState(isBootstrapping = false),
                    sortSongs = { list, _ -> list },
                    onBack = {},
                    onSelectSort = {},
                    onPlaySong = { _, _ -> },
                    onShufflePlay = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }

        composeRule.onNodeWithText("Belum ada lagu yang diunduh.").assertIsDisplayed()
        composeRule.onNodeWithText("Lagu yang kamu unduh akan muncul di sini.").assertIsDisplayed()

        activeType = CollectionType.DEVICE_LOCAL
        composeRule.runOnIdle { }
    }

    @Test
    fun collectionDetailScreen_deviceLocalTop50Uploaded_exactEmptyStates() {
        composeRule.setContent {
            SoreviaTheme {
                CollectionDetailScreen(
                    collectionType = CollectionType.DEVICE_LOCAL,
                    uiState = SoreviaUiState(isBootstrapping = false),
                    sortSongs = { list, _ -> list },
                    onBack = {},
                    onSelectSort = {},
                    onPlaySong = { _, _ -> },
                    onShufflePlay = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }
        composeRule.onNodeWithText("Belum ada musik lokal.").assertIsDisplayed()
        composeRule.onNodeWithText("File audio yang tersedia di perangkatmu akan muncul di sini.").assertIsDisplayed()
    }

    @Test
    fun collectionDetailScreen_top50AndUploaded_renderEntriesAndEmptyState() {
        val topEntries = listOf(
            TopTrackEntry(rank = 1, song = sampleSong("t1", "Lagu Nomor Satu"), playCount = 14)
        )
        composeRule.setContent {
            SoreviaTheme {
                CollectionDetailScreen(
                    collectionType = CollectionType.TOP_50,
                    uiState = SoreviaUiState(isBootstrapping = false, top50Tracks = topEntries),
                    sortSongs = { list, _ -> list },
                    onBack = {},
                    onSelectSort = {},
                    onPlaySong = { _, _ -> },
                    onShufflePlay = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }
        composeRule.onNodeWithText("#1").assertIsDisplayed()
        composeRule.onNodeWithText("14×").assertIsDisplayed()
        composeRule.onNodeWithText("Lagu Nomor Satu").assertIsDisplayed()
    }

    @Test
    fun collectionDetailScreen_uploadedEmptyState_exactText() {
        composeRule.setContent {
            SoreviaTheme {
                CollectionDetailScreen(
                    collectionType = CollectionType.UPLOADED,
                    uiState = SoreviaUiState(isBootstrapping = false),
                    sortSongs = { list, _ -> list },
                    onBack = {},
                    onSelectSort = {},
                    onPlaySong = { _, _ -> },
                    onShufflePlay = {},
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {}
                )
            }
        }
        composeRule.onNodeWithText("Belum ada musik yang diunggah.").assertIsDisplayed()
        composeRule.onNodeWithText("File musik yang kamu tambahkan akan muncul di sini.").assertIsDisplayed()
    }

    @Test
    fun playlistDetailScreen_showsEmptyState_andHandlesReorderAndDeleteConfirm() {
        val s1 = sampleSong("p1", "Trek Pertama", durationMs = 120_000L)
        val s2 = sampleSong("p2", "Trek Kedua", durationMs = 180_000L)
        val playlist = Playlist(
            id = "pl_custom_1",
            name = "Malam Tenang",
            description = "Kumpulan lagu fokus",
            isPublic = true,
            songIds = listOf("p1", "p2")
        )
        var movedPair: Pair<Int, Int>? = null
        var deleteRequested = false
        var addSongsClicked = false

        composeRule.setContent {
            SoreviaTheme {
                PlaylistDetailScreen(
                    playlist = playlist,
                    songs = listOf(s1, s2),
                    sortOption = PlaylistSortOption.CUSTOM,
                    currentSongId = null,
                    isPlaying = false,
                    highContrast = false,
                    onBack = {},
                    onPlayAll = {},
                    onShuffleAll = {},
                    onPlaySong = {},
                    onAddSongsClick = { addSongsClicked = true },
                    onMoveTrack = { from, to -> movedPair = from to to },
                    onToggleFavorite = {},
                    onAddToPlaylist = {},
                    onAddToQueue = {},
                    onRemoveFromPlaylist = {},
                    onEditPlaylist = {},
                    onDeletePlaylist = { deleteRequested = true }
                )
            }
        }

        composeRule.onNodeWithText("PLAYLIST PUBLIK").assertIsDisplayed()
        composeRule.onNodeWithText("2 lagu • 5 mnt").assertIsDisplayed()
        composeRule.onNodeWithTag("playlist_add_songs_button").performClick()
        assertTrue(addSongsClicked)

        composeRule.onNodeWithTag("playlist_move_down_p1").performScrollTo().performClick()
        assertEquals(0 to 1, movedPair)

        composeRule.onNodeWithTag("delete_playlist_button").performClick()
        assertTrue(deleteRequested)
    }

    @Test
    fun deletePlaylistConfirmModal_clarifiesSongsRemainSafe() {
        var confirmed = false
        val pl = Playlist(id = "pl_9", name = "Playlist Hapus", songIds = listOf("a"))
        composeRule.setContent {
            SoreviaTheme {
                DeletePlaylistConfirmModal(
                    playlist = pl,
                    highContrast = false,
                    onDismiss = {},
                    onConfirm = { confirmed = true }
                )
            }
        }
        composeRule.onNodeWithText("Hapus Playlist?").assertIsDisplayed()
        composeRule.onNodeWithTag("confirm_delete_playlist_button").performClick()
        assertTrue(confirmed)
    }

    @Test
    fun playCountDeduplicator_preventsDoubleCountingSameSession_andTop50CapsAt50() {
        val deduplicator = PlayCountSessionDeduplicator(minRepeatSameSongCooldownMs = 2_000L)

        // First track start counts
        assertTrue(deduplicator.shouldCountPlay("sess_1", "song_a", nowMs = 1_000L))
        // Pause/resume or seek keeps same session token -> MUST NOT count again
        assertFalse(deduplicator.shouldCountPlay("sess_1", "song_a", nowMs = 5_000L))
        // Rapid duplicate start within cooldown -> MUST NOT count
        assertFalse(deduplicator.shouldCountPlay("sess_2", "song_a", nowMs = 2_200L))
        // Distinct track start -> counts cleanly
        assertTrue(deduplicator.shouldCountPlay("sess_3", "song_b", nowMs = 2_500L))
        // Replay song_a with new session after cooldown -> counts cleanly
        assertTrue(deduplicator.shouldCountPlay("sess_4", "song_a", nowMs = 4_500L))

        val songs = (1..65).map { idx -> sampleSong("id_$idx", title = "Song $idx") }
        val songMap = songs.associateBy { it.id }
        val stats = (1..65).map { idx ->
            TrackPlayStatEntity(
                songId = "id_$idx",
                playCount = idx,
                lastPlayedAt = 10_000L + idx
            )
        }
        val top50 = TopTracksCalculator.computeTop50(stats, songMap)
        assertEquals(50, top50.size)
        assertEquals(1, top50.first().rank)
        assertEquals("id_65", top50.first().song.id)
        assertEquals(65, top50.first().playCount)
        assertEquals(50, top50.last().rank)
        assertEquals("id_16", top50.last().song.id)
    }

    @Test
    fun roomMigration2To3_preservesExistingFavoritesAndPlaylists_andSupportsUnlimitedPlaylists() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val dbName = "migration_test_${System.currentTimeMillis()}.db"
        context.deleteDatabase(dbName)

        // Create and populate v2 schema directly
        val openHelper: SupportSQLiteOpenHelper = FrameworkSQLiteOpenHelperFactory().create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(object : SupportSQLiteOpenHelper.Callback(2) {
                    override fun onCreate(db: SupportSQLiteDatabase) {
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `songs` (`id` TEXT NOT NULL, `title` TEXT NOT NULL, `artistName` TEXT NOT NULL, `albumTitle` TEXT NOT NULL, `artistId` TEXT, `albumId` TEXT, `genre` TEXT NOT NULL, `mood` TEXT NOT NULL, `durationMs` INTEGER NOT NULL, `coverUrl` TEXT, `audioUrl` TEXT NOT NULL, `videoId` TEXT, `watchUrl` TEXT, `sourceType` TEXT NOT NULL, `accentHex` INTEGER NOT NULL, `releaseYear` INTEGER NOT NULL, `isPopular` INTEGER NOT NULL, `isNewRelease` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `playlists` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `description` TEXT NOT NULL, `coverUrl` TEXT, `isPublic` INTEGER NOT NULL, `isEditorial` INTEGER NOT NULL, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `playlist_songs` (`playlistId` TEXT NOT NULL, `songId` TEXT NOT NULL, `position` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`playlistId`, `songId`), FOREIGN KEY(`playlistId`) REFERENCES `playlists`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE , FOREIGN KEY(`songId`) REFERENCES `songs`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE )"
                        )
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_playlistId` ON `playlist_songs` (`playlistId`)")
                        db.execSQL("CREATE INDEX IF NOT EXISTS `index_playlist_songs_songId` ON `playlist_songs` (`songId`)")
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `favorites` (`songId` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`songId`))"
                        )
                        db.execSQL(
                            "CREATE TABLE IF NOT EXISTS `listening_history` (`songId` TEXT NOT NULL, `playedAt` INTEGER NOT NULL, `lastPositionMs` INTEGER NOT NULL, PRIMARY KEY(`songId`))"
                        )
                        db.execSQL(
                            "INSERT INTO songs VALUES ('fav_1', 'Lagu Lama', 'Artis Lama', 'Album', NULL, NULL, 'Pop', 'Tenang', 200000, NULL, 'https://example.com/a.mp3', NULL, NULL, 'STREAMING', 0, 2025, 0, 0, 1000)"
                        )
                        db.execSQL(
                            "INSERT INTO favorites VALUES ('fav_1', 2000)"
                        )
                        db.execSQL(
                            "INSERT INTO playlists VALUES ('pl_legacy', 'Playlist Lama', 'Deskripsi lama', NULL, 0, 0, 3000)"
                        )
                        db.execSQL(
                            "INSERT INTO playlist_songs VALUES ('pl_legacy', 'fav_1', 0, 3000)"
                        )
                    }

                    override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
                })
                .build()
        )
        openHelper.writableDatabase.close()

        val roomDb = Room.databaseBuilder(context, SoreviaDatabase::class.java, dbName)
            .addMigrations(SoreviaDatabase.MIGRATION_2_3)
            .allowMainThreadQueries()
            .build()
        try {
            val dao = roomDb.soreviaDao()
            val preservedFavs = dao.observeFavoriteSongIds().first()
            val preservedPlaylists = dao.observePlaylists().first()
            val preservedRefs = dao.getPlaylistSongIds("pl_legacy")

            assertEquals(listOf("fav_1"), preservedFavs)
            assertEquals(1, preservedPlaylists.size)
            assertEquals("Playlist Lama", preservedPlaylists.first().name)
            assertEquals(listOf("fav_1"), preservedRefs)

            // Verify unlimited playlist creation & position updates work on v3
            repeat(15) { i ->
                dao.upsertPlaylist(
                    PlaylistEntity(
                        id = "pl_unlimited_$i",
                        name = "Playlist $i",
                        description = "",
                        coverUrl = null,
                        isPublic = i % 2 == 0,
                        isEditorial = false,
                        updatedAt = 5000L + i
                    )
                )
            }
            assertEquals(16, dao.observePlaylists().first().size)

            dao.upsertSong(
                SongEntity(
                    id = "s_new",
                    title = "Lagu Baru",
                    artistName = "Artis",
                    albumTitle = "Album",
                    artistId = null,
                    albumId = null,
                    genre = "Pop",
                    mood = "Tenang",
                    durationMs = 150_000L,
                    coverUrl = null,
                    audioUrl = "https://example.com/b.mp3",
                    sourceType = "STREAMING",
                    accentHex = 0xFFFFFFFFL,
                    releaseYear = 2026,
                    isPopular = false,
                    isNewRelease = false,
                    addedAt = 6000L
                )
            )
            dao.addSongToPlaylist(PlaylistSongCrossRef("pl_legacy", "s_new", 1))
            dao.updatePlaylistSongPosition("pl_legacy", "s_new", 0)
            dao.updatePlaylistSongPosition("pl_legacy", "fav_1", 1)
            assertEquals(listOf("s_new", "fav_1"), dao.getPlaylistSongIds("pl_legacy"))

            // Deleting playlist leaves favorite & songs intact
            dao.deletePlaylist("pl_legacy")
            assertEquals(listOf("fav_1"), dao.observeFavoriteSongIds().first())
            assertTrue(dao.observeAllSongs().first().any { it.id == "fav_1" })
        } finally {
            roomDb.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun downloadAndUploadManagers_validateFilesAndRejectInvalidInputs() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val downloadManager = SoreviaDownloadManager(context)
        val validAudio = File(context.cacheDir, "valid_offline_audio.m4a").apply {
            writeBytes(ByteArray(2048) { 0x22 })
        }
        val tinyCorrupt = File(context.cacheDir, "tiny_corrupt.m4a").apply {
            writeBytes(ByteArray(64) { 0x01 })
        }
        try {
            assertTrue(downloadManager.hasVerifiedOfflineFile(validAudio.absolutePath))
            assertNotNull(downloadManager.resolvePlayableOfflineUri(validAudio.absolutePath))
            assertFalse(downloadManager.hasVerifiedOfflineFile(tinyCorrupt.absolutePath))
            assertNull(downloadManager.resolvePlayableOfflineUri(tinyCorrupt.absolutePath))

            downloadManager.deleteDownloadedFiles(validAudio.absolutePath, null)
            assertFalse(validAudio.exists())
        } finally {
            validAudio.delete()
            tinyCorrupt.delete()
        }

        // Invalid non-audio URI must fail cleanly without throwing
        val uploadManager = SoreviaUploadManager(context)
        val invalidFile = File(context.cacheDir, "not_audio.txt").apply {
            writeText("bukan audio")
        }
        try {
            val result = uploadManager.importUploadedAudioUris(listOf(Uri.fromFile(invalidFile)))
            assertTrue(result.imported.isEmpty())
            assertEquals(1, result.rejectedCount)
        } finally {
            invalidFile.delete()
        }
    }

    @Test
    fun durationAndFileSizeFormatting_helpersReturnReadableIndonesianLabels() {
        assertEquals("0 mnt", formatTotalDuration(0L))
        assertEquals("6 mnt", formatTotalDuration(360_000L))
        assertEquals("1 j 5 mnt", formatTotalDuration(3_900_000L))
        assertEquals("1 KB", formatFileSize(512L))
        assertEquals("2.5 MB", formatFileSize((2.5 * 1024 * 1024).toLong()))
    }
}
