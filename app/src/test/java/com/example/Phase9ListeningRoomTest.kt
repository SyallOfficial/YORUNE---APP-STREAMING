package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.domain.ChatMessageSanitizer
import com.example.data.domain.ClientChatRateLimiter
import com.example.data.domain.PlaybackSyncReconciler
import com.example.data.domain.RoomCodeValidator
import com.example.data.domain.RoomDurationFormatter
import com.example.data.domain.RoomIsoTimestampParser
import com.example.data.domain.ServerClockEstimator
import com.example.data.model.ListenTogetherUiState
import com.example.data.model.ListeningRoom
import com.example.data.model.LyricLine
import com.example.data.model.LyricsState
import com.example.data.model.MusicSourceType
import com.example.data.model.PlayerState
import com.example.data.model.RoomChatMessage
import com.example.data.model.RoomMember
import com.example.data.model.RoomPlaybackStatus
import com.example.data.model.RoomQueueItem
import com.example.data.model.RoomRole
import com.example.data.model.RoomStatus
import com.example.data.model.RoomTabSection
import com.example.data.model.Song
import com.example.data.model.UserSession
import com.example.data.remote.SupabaseListeningRoomService
import com.example.data.remote.SupabaseRealtimeClient
import com.example.ui.components.CassettePlayer
import com.example.ui.components.CreateRoomModal
import com.example.ui.components.JoinRoomModal
import com.example.ui.components.ListeningRoomChatPanel
import com.example.ui.components.ListeningRoomView
import com.example.ui.screens.ListenTogetherScreen
import com.example.ui.theme.SoreviaTheme
import com.example.ui.viewmodel.SoreviaUiState
import org.json.JSONObject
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class Phase9ListeningRoomTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun sampleSong(
        id: String = "yt_abc123",
        title: String = "Kaset Malam",
        artist: String = "Sorevia Band",
        album: String = "Analog Sessions",
        durationMs: Long = 215_000L
    ) = Song(
        id = id,
        title = title,
        artistName = artist,
        albumTitle = album,
        durationMs = durationMs,
        coverUrl = "https://example.com/cover.jpg",
        audioUrl = "https://www.youtube.com/watch?v=$id",
        videoId = id,
        watchUrl = "https://www.youtube.com/watch?v=$id",
        sourceType = MusicSourceType.STREAMING
    )

    private fun sampleRoom(
        status: RoomStatus = RoomStatus.ACTIVE,
        playbackStatus: RoomPlaybackStatus = RoomPlaybackStatus.PLAYING,
        track: Song? = sampleSong()
    ) = ListeningRoom(
        id = "room-uuid-1",
        roomCode = "A7K9P2",
        roomName = "Malam Akustik",
        hostId = "user-host",
        status = status,
        currentTrack = track,
        playbackStatus = playbackStatus,
        playbackPositionMs = 45_000L,
        playbackStartedAtEpochMs = 1_700_000_000_000L,
        startedAtEpochMs = 1_700_000_000_000L,
        closedAtEpochMs = if (status == RoomStatus.ACTIVE) null else 1_700_000_125_000L,
        expiresAtEpochMs = 1_700_043_200_000L,
        updatedAtEpochMs = 1_700_000_010_000L
    )

    @Test
    fun roomCodeValidator_normalizesInputAndRejectsInvalidCodes() {
        assertEquals("A7K9P2", RoomCodeValidator.normalizeInput("a7-k9!p2xx"))
        assertTrue(RoomCodeValidator.isValid("a7k9p2"))
        assertTrue(RoomCodeValidator.isValid("  Z9M4Q1 "))
        assertFalse(RoomCodeValidator.isValid("ABC12"))
        assertFalse(RoomCodeValidator.isValid("ABC12$"))
    }

    @Test
    fun isoTimestampParser_clockEstimator_andDurationFormatter_computeServerSyncedTime() {
        val t1 = RoomIsoTimestampParser.parseToEpochMs("2026-12-01T10:00:00Z")
        val t2 = RoomIsoTimestampParser.parseToEpochMs("2026-12-01T10:05:25.500+00:00")
        assertNotNull(t1)
        assertNotNull(t2)
        assertEquals(325_500L, t2!! - t1!!)

        val estimator = ServerClockEstimator()
        estimator.recordServerTime(serverEpochMs = 2_000_000L, clientReceiveEpochMs = 1_995_000L)
        assertEquals(5_000L, estimator.currentOffsetMs())
        assertEquals(2_005_000L, estimator.estimatedServerNowMs(2_000_000L))

        // Active room timer (MM:SS -> HH:MM:SS)
        assertEquals(
            "05:25",
            RoomDurationFormatter.formatElapsed(
                startedAtEpochMs = t1,
                closedAtEpochMs = null,
                serverNowEpochMs = t2
            )
        )
        assertEquals(
            "01:02:03",
            RoomDurationFormatter.formatMillis((3600L + 120L + 3L) * 1000L)
        )
        // Closed room stops timer at closedAt even if serverNow advances further
        assertEquals(
            "02:05",
            RoomDurationFormatter.formatElapsed(
                startedAtEpochMs = 1_000_000L,
                closedAtEpochMs = 1_125_000L,
                serverNowEpochMs = 9_999_000L
            )
        )
    }

    @Test
    fun playbackSyncReconciler_handlesDrift_trackSwitch_staleEvents_andClosedRoom() {
        val track = sampleSong(id = "track_1", durationMs = 240_000L)
        val room = ListeningRoom(
            id = "r1",
            roomCode = "K9L2M3",
            roomName = "Sync Test",
            hostId = "host1",
            status = RoomStatus.ACTIVE,
            currentTrack = track,
            playbackStatus = RoomPlaybackStatus.PLAYING,
            playbackPositionMs = 30_000L,
            playbackStartedAtEpochMs = 1_000_000L,
            updatedAtEpochMs = 1_010_000L
        )
        // Expected at serverNow = 1_010_000 is 30s + 10s = 40_000ms
        assertEquals(40_000L, PlaybackSyncReconciler.computeExpectedPositionMs(room, 1_010_000L))

        // Small jitter within 1800ms does NOT seek
        val jitterAction = PlaybackSyncReconciler.decideListenerSyncAction(
            room = room,
            lastAppliedUpdatedAtMs = 1_000_000L,
            currentLocalTrackId = "track_1",
            currentLocalIsPlaying = true,
            currentLocalPositionMs = 40_900L,
            serverNowEpochMs = 1_010_000L
        )
        assertEquals(PlaybackSyncReconciler.SyncAction.AdjustPlayback(null, null), jitterAction)

        // Large drift (>1800ms) seeks cleanly
        val driftAction = PlaybackSyncReconciler.decideListenerSyncAction(
            room = room,
            lastAppliedUpdatedAtMs = 1_000_000L,
            currentLocalTrackId = "track_1",
            currentLocalIsPlaying = true,
            currentLocalPositionMs = 32_000L,
            serverNowEpochMs = 1_010_000L
        )
        assertEquals(PlaybackSyncReconciler.SyncAction.AdjustPlayback(40_000L, null), driftAction)

        // Different track loads new track at expected synced offset
        val trackSwitch = PlaybackSyncReconciler.decideListenerSyncAction(
            room = room,
            lastAppliedUpdatedAtMs = 1_000_000L,
            currentLocalTrackId = "other_track",
            currentLocalIsPlaying = false,
            currentLocalPositionMs = 0L,
            serverNowEpochMs = 1_010_000L
        )
        assertEquals(
            PlaybackSyncReconciler.SyncAction.LoadTrack("track_1", 40_000L, true),
            trackSwitch
        )

        // Stale event rejected
        val stale = PlaybackSyncReconciler.decideListenerSyncAction(
            room = room.copy(updatedAtEpochMs = 999_000L),
            lastAppliedUpdatedAtMs = 1_010_000L,
            currentLocalTrackId = "track_1",
            currentLocalIsPlaying = true,
            currentLocalPositionMs = 40_000L,
            serverNowEpochMs = 1_010_000L
        )
        assertEquals(PlaybackSyncReconciler.SyncAction.IgnoreStaleEvent, stale)

        // Closed room stops playback immediately
        val closed = PlaybackSyncReconciler.decideListenerSyncAction(
            room = room.copy(status = RoomStatus.CLOSED),
            lastAppliedUpdatedAtMs = 1_000_000L,
            currentLocalTrackId = "track_1",
            currentLocalIsPlaying = true,
            currentLocalPositionMs = 40_000L,
            serverNowEpochMs = 1_010_000L
        )
        assertEquals(PlaybackSyncReconciler.SyncAction.RoomClosedStop, closed)
    }

    @Test
    fun chatSanitizer_andRateLimiter_enforceLimitsAndStripHtmlTags() {
        assertTrue(ChatMessageSanitizer.validateForSend("   ") is ChatMessageSanitizer.ValidationResult.Invalid)
        assertTrue(
            ChatMessageSanitizer.validateForSend("a".repeat(501)) is ChatMessageSanitizer.ValidationResult.Invalid
        )
        val valid = ChatMessageSanitizer.validateForSend("Halo <script>alert(1)</script> semua! ")
        assertTrue(valid is ChatMessageSanitizer.ValidationResult.Valid)
        assertEquals("Halo alert(1) semua!", (valid as ChatMessageSanitizer.ValidationResult.Valid).cleaned)

        val limiter = ClientChatRateLimiter(minIntervalMs = 450L, windowMs = 10_000L, maxMessagesPerWindow = 3)
        assertTrue(limiter.canSend(1_000L))
        limiter.recordSent(1_000L)
        assertFalse(limiter.canSend(1_200L))
        assertTrue(limiter.canSend(1_500L))
        limiter.recordSent(1_500L)
        assertTrue(limiter.canSend(2_000L))
        limiter.recordSent(2_000L)
        assertFalse(limiter.canSend(3_000L)) // 3 messages in window hit limit
    }

    @Test
    fun supabaseParsers_andRealtimeUrlBuilder_parseRoomJoinQueueChatAndErrors() {
        val track = sampleSong()
        val roomJson = JSONObject().apply {
            put("id", "room-uuid-1")
            put("room_code", "A7K9P2")
            put("room_name", "Lo-Fi Night")
            put("host_id", "user-host")
            put("status", "active")
            put("current_track_id", track.id)
            put("current_track_metadata", SupabaseListeningRoomService.songToMetadataJson(track))
            put("playback_status", "playing")
            put("playback_position", 12_500L)
            put("playback_started_at", "2026-12-01T10:00:00Z")
            put("started_at", "2026-12-01T09:50:00Z")
            put("expires_at", "2026-12-01T21:50:00Z")
            put("updated_at", "2026-12-01T10:00:02Z")
        }
        val memberJson = JSONObject().apply {
            put("id", "mem-1")
            put("room_id", "room-uuid-1")
            put("user_id", "user-host")
            put("display_name", "Raka")
            put("role", "host")
            put("is_online", true)
        }
        val joinWrapper = JSONObject().apply {
            put("room", roomJson)
            put("member", memberJson)
            put("server_now", "2026-12-01T10:00:05Z")
        }

        val joinResult = SupabaseListeningRoomService.parseRoomJoinResult(joinWrapper)
        assertNotNull(joinResult)
        assertEquals("A7K9P2", joinResult!!.room.roomCode)
        assertEquals(RoomRole.HOST, joinResult.member.role)
        assertEquals("Kaset Malam", joinResult.room.currentTrack?.title)

        val queueJson = JSONObject().apply {
            put("id", "q-1")
            put("room_id", "room-uuid-1")
            put("track_id", track.id)
            put("track_metadata", SupabaseListeningRoomService.songToMetadataJson(track))
            put("position", 1)
            put("added_by", "user-host")
        }
        val parsedQueue = SupabaseListeningRoomService.parseQueueItemJson(queueJson)
        assertNotNull(parsedQueue)
        assertEquals(1, parsedQueue!!.position)

        val msgJson = JSONObject().apply {
            put("id", "m-1")
            put("room_id", "room-uuid-1")
            put("sender_id", "user-2")
            put("sender_name", "Nadia")
            put("sender_role", "listener")
            put("message", "<b>Mantap</b> lagu ini!")
            put("created_at", "2026-12-01T10:01:00Z")
        }
        val parsedMsg = SupabaseListeningRoomService.parseMessageJson(msgJson)
        assertNotNull(parsedMsg)
        assertEquals("Mantap lagu ini!", parsedMsg!!.message)
        assertEquals(RoomRole.LISTENER, parsedMsg.senderRole)

        assertEquals(
            "Room tidak ditemukan atau kode tidak valid.",
            SupabaseListeningRoomService.parseSupabaseErrorMessage("""{"message":"ROOM_NOT_FOUND"}""", 400)
        )
        assertEquals(
            "Terlalu banyak percobaan kode room. Tunggu sebentar sebelum mencoba lagi.",
            SupabaseListeningRoomService.parseSupabaseErrorMessage("""{"message":"RATE_LIMITED"}""", 429)
        )

        val wsUrl = SupabaseRealtimeClient.buildRealtimeWebSocketUrl(
            baseUrl = "https://xyz.supabase.co/",
            anonKey = "anon-key-123"
        )
        assertEquals("wss://xyz.supabase.co/realtime/v1/websocket?apikey=anon-key-123&vsn=1.0.0", wsUrl)
    }

    @Test
    fun landingHub_createModal_andJoinModal_enforcePrivacyAndValidation() {
        var createClicked = false
        var joinClicked = false

        composeRule.setContent {
            SoreviaTheme {
                ListenTogetherScreen(
                    uiState = SoreviaUiState(
                        isBootstrapping = false,
                        session = UserSession(isLocalMode = true)
                    ),
                    onOpenAuthGate = {},
                    onOpenCreateRoom = { createClicked = true },
                    onOpenJoinRoom = { joinClicked = true },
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

        composeRule.onNodeWithTag("listen_together_create_btn").performClick()
        composeRule.onNodeWithTag("listen_together_join_btn").performClick()
        assertTrue(createClicked)
        assertTrue(joinClicked)
        composeRule.onNodeWithTag("listen_together_auth_banner")
            .performScrollTo()
            .assertIsDisplayed()
        composeRule.onNodeWithTag("listen_together_privacy_card")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun joinRoomModal_normalizesInputToSixUppercaseAlphanumericChars() {
        var joinedCode: String? = null
        composeRule.setContent {
            SoreviaTheme {
                JoinRoomModal(
                    isJoining = false,
                    errorMessage = null,
                    highContrast = false,
                    onDismiss = {},
                    onJoinRoom = { joinedCode = it }
                )
            }
        }

        composeRule.onNodeWithTag("join_room_submit_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("join_room_code_input").performTextInput("a7-k9p2z")
        composeRule.onNodeWithTag("join_room_submit_btn").assertIsEnabled()
        composeRule.onNodeWithTag("join_room_submit_btn").performClick()
        assertEquals("A7K9P2", joinedCode)
    }

    @Test
    fun createRoomModal_submitsTrimmedName() {
        var createdName: String? = null
        composeRule.setContent {
            SoreviaTheme {
                CreateRoomModal(
                    isCreating = false,
                    errorMessage = null,
                    highContrast = false,
                    onDismiss = {},
                    onCreateRoom = { createdName = it }
                )
            }
        }

        composeRule.onNodeWithTag("create_room_submit_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("create_room_name_input").performTextInput("  Senja Kaset  ")
        composeRule.onNodeWithTag("create_room_submit_btn").assertIsEnabled()
        composeRule.onNodeWithTag("create_room_submit_btn").performClick()
        assertEquals("Senja Kaset", createdName)
    }

    @Test
    fun cassettePlayer_hostVsListenerControls_andSpinningState() {
        val song = sampleSong()
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            SoreviaTheme {
                CassettePlayer(
                    track = song,
                    playerState = PlayerState(
                        currentSong = song,
                        isPlaying = true,
                        positionMs = 45_000L,
                        durationMs = 215_000L
                    ),
                    isHost = true,
                    isRoomActive = true,
                    highContrast = false,
                    onPlayPause = {},
                    onNext = {},
                    onPrevious = {},
                    onSeek = {},
                    onPickSongClick = {}
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(64L)
        composeRule.onNodeWithTag("cassette_track_title").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_reels_spinning").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_host_controls").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_host_seek_slider").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_listener_sync_banner").assertDoesNotExist()
    }

    @Test
    fun cassettePlayer_listenerPaused_hidesHostControlsAndStopsReels() {
        val song = sampleSong()
        composeRule.setContent {
            SoreviaTheme {
                CassettePlayer(
                    track = song,
                    playerState = PlayerState(
                        currentSong = song,
                        isPlaying = false,
                        positionMs = 45_000L,
                        durationMs = 215_000L
                    ),
                    isHost = false,
                    isRoomActive = true,
                    highContrast = false,
                    onPlayPause = {},
                    onNext = {},
                    onPrevious = {},
                    onSeek = {},
                    onPickSongClick = {}
                )
            }
        }

        composeRule.onNodeWithTag("cassette_reels_stopped").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_listener_sync_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_listener_progress").assertIsDisplayed()
        composeRule.onNodeWithTag("cassette_host_controls").assertDoesNotExist()
    }

    @Test
    fun listeningRoomView_tabs_rolePermissions_durationTimer_andChatSend() {
        val song = sampleSong()
        val room = sampleRoom(track = song)
        val hostMember = RoomMember(
            id = "m-host",
            roomId = room.id,
            userId = "user-host",
            displayName = "Raka",
            role = RoomRole.HOST,
            isOnline = true
        )
        val listenerMember = RoomMember(
            id = "m-listener",
            roomId = room.id,
            userId = "user-2",
            displayName = "Nadia",
            role = RoomRole.LISTENER,
            isOnline = true
        )
        val queueItem = RoomQueueItem(
            id = "q-1",
            roomId = room.id,
            song = song,
            position = 0,
            addedByUserId = "user-host"
        )
        val sentMessages = mutableListOf<String>()

        composeRule.setContent {
            SoreviaTheme {
                ListeningRoomView(
                    roomState = ListenTogetherUiState(
                        activeRoom = room,
                        myRole = RoomRole.HOST,
                        members = listOf(hostMember, listenerMember),
                        queue = listOf(queueItem),
                        messages = emptyList(),
                        activeTabSection = RoomTabSection.CHAT,
                        roomDurationFormatted = "04:18",
                        isRealtimeConnected = true
                    ),
                    playerState = PlayerState(
                        currentSong = song,
                        isPlaying = true,
                        positionMs = 45_000L,
                        durationMs = 215_000L
                    ),
                    lyricsState = LyricsState(
                        videoId = song.id,
                        type = "synced",
                        lines = listOf(LyricLine(timeSec = 10.0, text = "Baris pertama kaset malam"))
                    ),
                    currentUserId = "user-host",
                    highContrast = false,
                    onSelectTabSection = {},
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
                    onSendChatMessage = { txt, clear ->
                        sentMessages += txt
                        clear()
                    },
                    onLoadOlderChatMessages = {},
                    onRetryChatMessages = {},
                    onClearChatError = {},
                    onRetryLyrics = {}
                )
            }
        }

        composeRule.onNodeWithTag("room_header_name").assertIsDisplayed()
        composeRule.onNodeWithTag("room_duration_timer").assertIsDisplayed()
        composeRule.onNodeWithText("04:18").assertIsDisplayed()
        composeRule.onNodeWithTag("room_code_copy_chip").assertIsDisplayed()
        composeRule.onNodeWithText("A7K9P2").assertIsDisplayed()

        // Chat empty state & send flow
        composeRule.onNodeWithTag("room_chat_empty_state").assertIsDisplayed()
        composeRule.onNodeWithTag("room_chat_input").performTextInput("Halo teman-teman!")
        composeRule.onNodeWithTag("room_chat_send_btn").performClick()
        assertEquals(listOf("Halo teman-teman!"), sentMessages)
    }

    @Test
    fun listeningRoomChatPanel_closedRoomDisablesInput_andShowsMessages() {
        val msg = RoomChatMessage(
            id = "msg-1",
            roomId = "room-1",
            senderId = "user-host",
            senderName = "Raka",
            senderRole = RoomRole.HOST,
            message = "Terima kasih sudah ikut mendengarkan!",
            createdAtEpochMs = 1_700_000_050_000L
        )
        composeRule.setContent {
            SoreviaTheme {
                ListeningRoomChatPanel(
                    messages = listOf(msg),
                    currentUserId = "user-2",
                    isRoomActive = false,
                    isLoadingMessages = false,
                    isLoadingOlderMessages = false,
                    hasMoreMessages = false,
                    isSendingMessage = false,
                    chatError = null,
                    highContrast = false,
                    onSendMessage = { _, _ -> },
                    onLoadOlderMessages = {},
                    onRetryLoadMessages = {},
                    onClearChatError = {}
                )
            }
        }

        composeRule.onNodeWithTag("chat_bubble_msg-1").assertIsDisplayed()
        composeRule.onNodeWithText("Room ditutup — chat dinonaktifkan").assertIsDisplayed()
        composeRule.onNodeWithTag("room_chat_input").assertIsNotEnabled()
        composeRule.onNodeWithTag("room_chat_send_btn").assertIsNotEnabled()
    }
}
