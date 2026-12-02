package com.example

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.example.data.model.LyricLine
import com.example.data.model.LyricsState
import com.example.data.model.MusicSourceType
import com.example.data.model.PlayerState
import com.example.data.model.Song
import com.example.data.remote.SoreviaApiConfig
import com.example.ui.components.ExpandedLyricsPanel
import com.example.ui.components.ExpandedPlayer
import com.example.ui.theme.SoreviaTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LyricsAndUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun syncedLyricsPanel_rendersTimestamps_andTapToSeekCallsCallback() {
        var seekedSec = -1.0
        val synced = LyricsState(
            videoId = "v1",
            isLoading = false,
            type = "synced",
            lines = listOf(
                LyricLine(timeSec = 5.0, text = "Baris pembuka"),
                LyricLine(timeSec = 12.0, text = "Baris aktif sekarang", translation = "Active line"),
                LyricLine(timeSec = 24.0, text = "Baris penutup")
            )
        )

        composeRule.setContent {
            SoreviaTheme {
                ExpandedLyricsPanel(
                    lyricsState = synced,
                    positionMs = 13_000L,
                    isPlaying = true,
                    onSeekToSec = { seekedSec = it }
                )
            }
        }

        composeRule.onNodeWithText("LIRIK TERSINKRON").assertIsDisplayed()
        composeRule.onNodeWithText("0:12").assertIsDisplayed()
        composeRule.onNodeWithText("Baris aktif sekarang").assertIsDisplayed()
        composeRule.onNodeWithText("Active line").assertIsDisplayed()

        composeRule.onNodeWithTag("lyric_line_2").performClick()
        assertEquals(24.0, seekedSec, 0.001)
    }

    @Test
    fun plainLyricsPanel_displaysPlainLines_andDoesNotSeekOnTap() {
        var seekInvoked = false
        val plain = LyricsState(
            videoId = "v_plain",
            isLoading = false,
            type = "plain",
            lines = listOf(
                LyricLine(timeSec = 0.0, text = "Bait pertama tanpa stempel waktu"),
                LyricLine(timeSec = 0.0, text = "Bait kedua tetap terbaca jelas")
            )
        )

        composeRule.setContent {
            SoreviaTheme {
                ExpandedLyricsPanel(
                    lyricsState = plain,
                    positionMs = 10_000L,
                    onSeekToSec = { seekInvoked = true }
                )
            }
        }

        composeRule.onNodeWithText("LIRIK LAGU").assertIsDisplayed()
        composeRule.onNodeWithText("Bait pertama tanpa stempel waktu").assertIsDisplayed()
        composeRule.onNodeWithTag("lyric_line_0").performClick()
        assertFalse(seekInvoked)
    }

    @Test
    fun lyricsPanel_rendersLoadingOfflineErrorAndEmptyStates_withRetry() {
        var retryCount = 0

        composeRule.setContent {
            SoreviaTheme {
                ExpandedLyricsPanel(
                    lyricsState = LyricsState(videoId = "v_load", isLoading = true),
                    positionMs = 0L,
                    onSeekToSec = {},
                    onRetryLyrics = { retryCount++ }
                )
            }
        }
        composeRule.onNodeWithTag("lyrics_loading_state").assertIsDisplayed()
        composeRule.onNodeWithText("Memuat lirik lagu...").assertIsDisplayed()
    }

    @Test
    fun offlineAndEmptyLyricsStates_triggerRetryCallback() {
        var retryCount = 0
        composeRule.setContent {
            SoreviaTheme {
                ExpandedLyricsPanel(
                    lyricsState = LyricsState(
                        videoId = "v_off",
                        isLoading = false,
                        type = "error",
                        errorMessage = "Koneksi internet terputus. Tidak dapat memuat lirik.",
                        isOfflineError = true
                    ),
                    positionMs = 0L,
                    onSeekToSec = {},
                    onRetryLyrics = { retryCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("lyrics_error_state").assertIsDisplayed()
        composeRule.onNodeWithText("Lirik Offline").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_retry_button").performClick()
        assertEquals(1, retryCount)
    }

    @Test
    fun emptyLyricsState_allowsManualRefresh() {
        var refreshCount = 0
        composeRule.setContent {
            SoreviaTheme {
                ExpandedLyricsPanel(
                    lyricsState = LyricsState(videoId = "v_empty", isLoading = false, type = "none"),
                    positionMs = 0L,
                    onSeekToSec = {},
                    onRetryLyrics = { refreshCount++ }
                )
            }
        }

        composeRule.onNodeWithTag("lyrics_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("Lirik tidak tersedia").assertIsDisplayed()
        composeRule.onNodeWithTag("lyrics_refresh_button").performClick()
        assertEquals(1, refreshCount)
    }

    @Test
    fun expandedPlayer_switchesBetweenCoverAndLyrics_andForwardsSeekAndRetry() {
        var seekMs = -1L
        var retryTapped = false
        val song = Song(
            id = "vid_ui",
            title = "Malam Sunyi",
            artistName = "Sorevia Artist",
            albumTitle = "Monokrom",
            durationMs = 180_000L,
            audioUrl = "https://music.youtube.com/watch?v=vid_ui",
            videoId = "vid_ui",
            sourceType = MusicSourceType.STREAMING
        )
        val playerState = PlayerState(
            currentSong = song,
            queue = listOf(song),
            currentIndex = 0,
            isPlaying = true,
            positionMs = 15_000L,
            durationMs = 180_000L
        )
        val lyrics = LyricsState(
            videoId = "vid_ui",
            type = "synced",
            lines = listOf(
                LyricLine(timeSec = 10.0, text = "Langit gelap di atas kota"),
                LyricLine(timeSec = 22.0, text = "Cahaya kaca memantul pelan")
            )
        )

        composeRule.setContent {
            SoreviaTheme {
                ExpandedPlayer(
                    playerState = playerState,
                    lyricsState = lyrics,
                    onCollapse = {},
                    onPlayPause = {},
                    onNext = {},
                    onPrevious = {},
                    onSeek = { seekMs = it },
                    onToggleShuffle = {},
                    onCycleRepeat = {},
                    onVolumeChange = {},
                    onToggleMute = {},
                    onStopPlayback = {},
                    onToggleFavorite = {},
                    onOpenQueue = {},
                    onAddToPlaylist = {},
                    onRetryLyrics = { retryTapped = true }
                )
            }
        }

        composeRule.onNodeWithTag("full_player_tab_lyrics").performClick()
        composeRule.onNodeWithTag("full_player_lyrics_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("lyric_line_1").performClick()
        assertEquals(22_000L, seekMs)

        composeRule.onNodeWithTag("full_player_tab_cover").performClick()
        composeRule.onNodeWithTag("full_player_lyrics_panel").assertDoesNotExist()
        assertFalse(retryTapped)
    }

    @Test
    fun releaseConfiguration_preservesSoreviaBrandingAndMalzApi() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("SOREVIA", context.getString(R.string.app_name))
        assertEquals("id.sorevia.music", BuildConfig.APPLICATION_ID)
        assertTrue(SoreviaApiConfig.DEFAULT_BASE_URL.startsWith("https://malz-official.com/music/api.php"))
    }
}
