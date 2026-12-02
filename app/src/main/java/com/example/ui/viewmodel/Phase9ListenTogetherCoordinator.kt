package com.example.ui.viewmodel

import com.example.data.domain.ChatMessageSanitizer
import com.example.data.domain.ClientChatRateLimiter
import com.example.data.domain.PlaybackSyncReconciler
import com.example.data.domain.RoomCodeValidator
import com.example.data.domain.RoomDurationFormatter
import com.example.data.domain.ServerClockEstimator
import com.example.data.model.ListenTogetherUiState
import com.example.data.model.ListeningRoom
import com.example.data.model.RoomChatMessage
import com.example.data.model.RoomMember
import com.example.data.model.RoomPlaybackStatus
import com.example.data.model.RoomQueueItem
import com.example.data.model.RoomRole
import com.example.data.model.RoomStatus
import com.example.data.model.RoomTabSection
import com.example.data.model.Song
import com.example.data.model.UserSession
import com.example.data.remote.RoomRealtimeEvent
import com.example.data.remote.SupabaseConfig
import com.example.data.remote.SupabaseListeningRoomService
import com.example.data.remote.SupabaseRealtimeClient
import com.example.data.repository.SoreviaRepository
import com.example.player.RoomTransportCallbacks
import com.example.player.SoreviaPlayerController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class Phase9ListenTogetherCoordinator(
    private val repository: SoreviaRepository,
    private val playerController: SoreviaPlayerController,
    private val scope: CoroutineScope,
    private val isOnline: () -> Boolean,
    private val onShowToast: (String) -> Unit,
    private val onRequireAuth: () -> Unit,
    private val roomService: SupabaseListeningRoomService = SupabaseListeningRoomService(),
    private val realtimeClient: SupabaseRealtimeClient = SupabaseRealtimeClient()
) {
    private val _state = MutableStateFlow(ListenTogetherUiState())
    val state: StateFlow<ListenTogetherUiState> = _state.asStateFlow()

    private val clockEstimator = ServerClockEstimator()
    private val chatRateLimiter = ClientChatRateLimiter()

    private var timerAndSyncJob: Job? = null
    private var heartbeatJob: Job? = null
    private var addSongSearchJob: Job? = null
    private var queueResyncJob: Job? = null

    private var lastAppliedPlaybackUpdatedAtMs: Long = 0L
    private var lastObservedSessionUserId: String = ""

    private val roomTransportCallbacks = object : RoomTransportCallbacks {
        override fun onHostPlayToggled(shouldPlay: Boolean, positionMs: Long) {
            broadcastHostPlayback(
                track = playerController.playerState.value.currentSong ?: _state.value.activeRoom?.currentTrack,
                status = if (shouldPlay) RoomPlaybackStatus.PLAYING else RoomPlaybackStatus.PAUSED,
                positionMs = positionMs
            )
        }

        override fun onHostSeek(positionMs: Long) {
            val playing = playerController.playerState.value.isPlaying
            broadcastHostPlayback(
                track = playerController.playerState.value.currentSong ?: _state.value.activeRoom?.currentTrack,
                status = if (playing) RoomPlaybackStatus.PLAYING else RoomPlaybackStatus.PAUSED,
                positionMs = positionMs
            )
        }

        override fun onHostSkipNext() {
            hostSkipNext()
        }

        override fun onHostSkipPrevious() {
            hostSkipPrevious()
        }

        override fun onHostTrackEnded() {
            advanceHostToNextTrackInQueue()
        }

        override fun onListenerControlBlocked() {
            onShowToast("Hanya Host yang dapat mengontrol pemutaran room.")
        }
    }

    init {
        playerController.setRoomTransportCallbacks(roomTransportCallbacks)
    }

    fun onSessionChanged(session: UserSession) {
        val active = _state.value.activeRoom
        if (active != null && (!session.isSignedIn || (lastObservedSessionUserId.isNotBlank() && session.userId != lastObservedSessionUserId))) {
            cleanupRoomSession(clearRoomState = true, restoreSolo = true)
        } else if (active != null && session.isSignedIn && session.accessToken.isNotBlank()) {
            realtimeClient.updateAccessToken(session.accessToken)
        }
        lastObservedSessionUserId = session.userId
    }

    fun onConnectivityRestored() {
        val room = _state.value.activeRoom ?: return
        if (room.isClosedOrExpired) return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (session.isSignedIn) {
                refreshRoomSnapshot(room.id, session.accessToken)
            }
        }
    }

    fun openCreateRoomModal() {
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!ensureAuthenticatedForRoom(session)) return@launch
            _state.update {
                it.copy(
                    showCreateRoomModal = true,
                    showJoinRoomModal = false,
                    formError = null
                )
            }
        }
    }

    fun dismissCreateRoomModal() {
        _state.update { it.copy(showCreateRoomModal = false, formError = null) }
    }

    fun openJoinRoomModal() {
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!ensureAuthenticatedForRoom(session)) return@launch
            _state.update {
                it.copy(
                    showJoinRoomModal = true,
                    showCreateRoomModal = false,
                    formError = null
                )
            }
        }
    }

    fun dismissJoinRoomModal() {
        _state.update { it.copy(showJoinRoomModal = false, formError = null) }
    }

    fun dismissPendingCreatedRoomPrompt() {
        _state.update { it.copy(pendingCreatedRoom = null) }
    }

    fun selectTabSection(section: RoomTabSection) {
        _state.update { it.copy(activeTabSection = section) }
    }

    fun createRoom(rawRoomName: String) {
        val trimmed = rawRoomName.trim()
        if (trimmed.isEmpty()) {
            _state.update { it.copy(formError = "Masukkan nama room terlebih dahulu.") }
            return
        }
        if (trimmed.length > 80) {
            _state.update { it.copy(formError = "Nama room maksimal 80 karakter.") }
            return
        }
        if (!isOnline()) {
            _state.update { it.copy(formError = "Tidak ada koneksi internet untuk membuat room.") }
            return
        }

        scope.launch {
            val session = repository.sessionFlow.first()
            if (!ensureAuthenticatedForRoom(session)) return@launch

            _state.update { it.copy(isCreatingRoom = true, formError = null) }
            val currentSoloTrack = playerController.playerState.value.currentSong?.takeIf { !it.isLocal }
            val currentPos = if (currentSoloTrack != null) playerController.playerState.value.positionMs else 0L

            roomService.createRoom(
                roomName = trimmed,
                initialTrack = currentSoloTrack,
                initialPositionMs = currentPos,
                accessToken = session.accessToken
            ).onSuccess { joinRes ->
                joinRes.serverNowEpochMs?.let { clockEstimator.recordServerTime(it) }
                _state.update {
                    it.copy(
                        isCreatingRoom = false,
                        showCreateRoomModal = false,
                        pendingCreatedRoom = joinRes.room,
                        formError = null
                    )
                }
                enterJoinedRoom(
                    room = joinRes.room,
                    role = RoomRole.HOST,
                    initialMember = joinRes.member,
                    session = session
                )
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isCreatingRoom = false,
                        formError = err.message ?: "Gagal membuat room."
                    )
                }
            }
        }
    }

    fun joinRoom(rawCode: String) {
        val normalized = RoomCodeValidator.normalizeStrict(rawCode)
        if (!RoomCodeValidator.isValid(normalized)) {
            _state.update { it.copy(formError = "Masukkan 6 karakter kode room (huruf A–Z atau angka 0–9).") }
            return
        }
        if (!isOnline()) {
            _state.update { it.copy(formError = "Tidak ada koneksi internet untuk bergabung ke room.") }
            return
        }

        scope.launch {
            val session = repository.sessionFlow.first()
            if (!ensureAuthenticatedForRoom(session)) return@launch

            _state.update { it.copy(isJoiningRoom = true, formError = null) }
            roomService.joinRoom(
                roomCode = normalized,
                accessToken = session.accessToken
            ).onSuccess { joinRes ->
                joinRes.serverNowEpochMs?.let { clockEstimator.recordServerTime(it) }
                _state.update {
                    it.copy(
                        isJoiningRoom = false,
                        showJoinRoomModal = false,
                        pendingCreatedRoom = null,
                        formError = null
                    )
                }
                enterJoinedRoom(
                    room = joinRes.room,
                    role = joinRes.member.role,
                    initialMember = joinRes.member,
                    session = session
                )
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isJoiningRoom = false,
                        formError = err.message ?: "Gagal bergabung ke room."
                    )
                }
            }
        }
    }

    fun leaveOrCloseRoom() {
        val active = _state.value.activeRoom ?: return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (session.isSignedIn && isOnline()) {
                roomService.leaveRoom(active.id, session.accessToken)
            }
            cleanupRoomSession(clearRoomState = true, restoreSolo = true)
            onShowToast(
                if (_state.value.isHost) "Room ditutup."
                else "Keluar dari room Dengar Bersama."
            )
        }
    }

    fun hostCloseRoom() {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost) return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (session.isSignedIn) {
                roomService.closeRoom(active.id, session.accessToken)
                    .onSuccess { closed ->
                        applyClosedRoomState(closed, notice = "Room telah ditutup oleh Host.")
                        onShowToast("Room ditutup.")
                    }
                    .onFailure { err ->
                        onShowToast(err.message ?: "Gagal menutup room.")
                    }
            }
        }
    }

    fun exitAfterRoomEnded() {
        cleanupRoomSession(clearRoomState = true, restoreSolo = true)
    }

    fun hostPlayTrack(song: Song, addToQueueIfMissing: Boolean = true) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        if (song.isLocal) {
            onShowToast("Lagu lokal perangkat tidak bisa disinkronkan. Pilih lagu online.")
            return
        }

        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            repository.cacheSongs(listOf(song))

            if (addToQueueIfMissing && _state.value.queue.none { it.song.id == song.id }) {
                roomService.manageRoomQueue(
                    roomId = active.id,
                    action = "add",
                    song = song,
                    accessToken = session.accessToken
                )
            }

            val displayQueue = _state.value.queue.map { it.song }.ifEmpty { listOf(song) }
            playerController.loadRoomTrack(
                song = song,
                queue = displayQueue,
                startPositionMs = 0L,
                autoPlay = true
            )
            broadcastHostPlayback(
                track = song,
                status = RoomPlaybackStatus.PLAYING,
                positionMs = 0L
            )
            refreshRoomSnapshot(active.id, session.accessToken)
        }
    }

    fun hostTogglePlayPause() {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) {
            if (!_state.value.isHost) onShowToast("Hanya Host yang dapat mengontrol pemutaran.")
            return
        }
        val playerState = playerController.playerState.value
        val activeSong = playerState.currentSong ?: active.currentTrack ?: _state.value.queue.firstOrNull()?.song
        if (activeSong == null) {
            openAddSongModal()
            onShowToast("Pilih lagu terlebih dahulu untuk diputar bersama.")
            return
        }

        val currentPos = playerState.positionMs
        if (playerState.currentSong?.id != activeSong.id) {
            playerController.loadRoomTrack(
                song = activeSong,
                queue = _state.value.queue.map { it.song },
                startPositionMs = currentPos,
                autoPlay = true
            )
            broadcastHostPlayback(activeSong, RoomPlaybackStatus.PLAYING, currentPos)
            return
        }

        val nextPlay = !playerState.isPlaying
        playerController.togglePlayPause()
        broadcastHostPlayback(
            track = activeSong,
            status = if (nextPlay) RoomPlaybackStatus.PLAYING else RoomPlaybackStatus.PAUSED,
            positionMs = currentPos
        )
    }

    fun hostSeekTo(positionMs: Long) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        val song = playerController.playerState.value.currentSong ?: active.currentTrack ?: return
        val clamped = positionMs.coerceAtLeast(0L)
        playerController.seekTo(clamped)
        val status = if (playerController.playerState.value.isPlaying) {
            RoomPlaybackStatus.PLAYING
        } else {
            RoomPlaybackStatus.PAUSED
        }
        broadcastHostPlayback(song, status, clamped)
    }

    fun hostSkipNext() {
        if (!_state.value.isHost) return
        advanceHostToNextTrackInQueue(manualSkip = true)
    }

    fun hostSkipPrevious() {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        val currentPos = playerController.playerState.value.positionMs
        val queue = _state.value.queue.map { it.song }
        val currentId = playerController.playerState.value.currentSong?.id ?: active.currentTrack?.id
        val currentIndex = queue.indexOfFirst { it.id == currentId }
        if (currentPos > 3_500L || currentIndex <= 0) {
            hostSeekTo(0L)
            return
        }
        val prevSong = queue.getOrNull(currentIndex - 1) ?: return
        playerController.loadRoomTrack(prevSong, queue, 0L, autoPlay = true)
        broadcastHostPlayback(prevSong, RoomPlaybackStatus.PLAYING, 0L)
    }

    private fun advanceHostToNextTrackInQueue(manualSkip: Boolean = false) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        val queue = _state.value.queue.map { it.song }
        if (queue.isEmpty()) {
            if (manualSkip) onShowToast("Antrean room masih kosong.")
            return
        }
        val currentId = playerController.playerState.value.currentSong?.id ?: active.currentTrack?.id
        val curIdx = queue.indexOfFirst { it.id == currentId }
        val nextSong = when {
            curIdx >= 0 && curIdx + 1 < queue.size -> queue[curIdx + 1]
            curIdx == -1 -> queue.firstOrNull()
            else -> null
        }
        if (nextSong == null) {
            if (manualSkip) {
                onShowToast("Sudah berada di lagu terakhir antrean.")
            } else {
                val track = playerController.playerState.value.currentSong ?: active.currentTrack
                broadcastHostPlayback(track, RoomPlaybackStatus.PAUSED, 0L)
            }
            return
        }
        playerController.loadRoomTrack(nextSong, queue, 0L, autoPlay = true)
        broadcastHostPlayback(nextSong, RoomPlaybackStatus.PLAYING, 0L)
    }

    fun openAddSongModal() {
        if (!_state.value.isHost) return
        addSongSearchJob?.cancel()
        _state.update {
            it.copy(
                showAddSongModal = true,
                addSongQuery = "",
                addSongResults = emptyList(),
                isSearchingAddSong = false
            )
        }
    }

    fun closeAddSongModal() {
        addSongSearchJob?.cancel()
        _state.update {
            it.copy(
                showAddSongModal = false,
                addSongQuery = "",
                addSongResults = emptyList(),
                isSearchingAddSong = false
            )
        }
    }

    fun setAddSongSearchQuery(query: String) {
        _state.update { it.copy(addSongQuery = query) }
        val cleaned = query.trim()
        addSongSearchJob?.cancel()
        if (cleaned.length < 2 || !isOnline()) {
            _state.update { it.copy(addSongResults = emptyList(), isSearchingAddSong = false) }
            return
        }
        addSongSearchJob = scope.launch {
            delay(320L)
            _state.update { it.copy(isSearchingAddSong = true) }
            repository.searchMusic(cleaned, type = "songs")
                .onSuccess { res ->
                    if (_state.value.addSongQuery.trim() == cleaned) {
                        _state.update {
                            it.copy(
                                addSongResults = res.songs.filter { s -> !s.isLocal },
                                isSearchingAddSong = false
                            )
                        }
                    }
                }
                .onFailure {
                    _state.update { it.copy(isSearchingAddSong = false) }
                }
        }
    }

    fun hostAddSongToQueue(song: Song, playImmediatelyIfIdle: Boolean = true) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        if (song.isLocal) {
            onShowToast("Lagu lokal perangkat tidak dapat ditambahkan ke antrean Dengar Bersama.")
            return
        }
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            repository.cacheSongs(listOf(song))
            roomService.manageRoomQueue(
                roomId = active.id,
                action = "add",
                song = song,
                accessToken = session.accessToken
            ).onSuccess { serverNow ->
                serverNow?.let { clockEstimator.recordServerTime(it) }
                onShowToast("\"${song.title}\" ditambahkan ke antrean room.")
                val shouldAutoStart = playImmediatelyIfIdle && active.currentTrack == null
                if (shouldAutoStart) {
                    playerController.loadRoomTrack(song, listOf(song), 0L, autoPlay = true)
                    broadcastHostPlayback(song, RoomPlaybackStatus.PLAYING, 0L)
                }
                refreshRoomSnapshot(active.id, session.accessToken)
            }.onFailure { err ->
                onShowToast(err.message ?: "Gagal menambahkan lagu ke antrean.")
            }
        }
    }

    fun hostPlayNextInQueue(song: Song) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        if (song.isLocal) {
            onShowToast("Lagu lokal perangkat tidak dapat ditambahkan ke antrean room.")
            return
        }
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            repository.cacheSongs(listOf(song))
            roomService.manageRoomQueue(
                roomId = active.id,
                action = "play_next",
                song = song,
                accessToken = session.accessToken
            ).onSuccess {
                onShowToast("Diputar berikutnya di room: ${song.title}")
                refreshRoomSnapshot(active.id, session.accessToken)
            }.onFailure { err ->
                onShowToast(err.message ?: "Gagal mengatur lagu berikutnya.")
            }
        }
    }

    fun hostRemoveQueueItem(itemId: String) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            roomService.manageRoomQueue(
                roomId = active.id,
                action = "remove",
                queueItemId = itemId,
                accessToken = session.accessToken
            ).onSuccess {
                refreshRoomSnapshot(active.id, session.accessToken)
            }.onFailure { err ->
                onShowToast(err.message ?: "Gagal menghapus lagu dari antrean.")
            }
        }
    }

    fun hostMoveQueueItem(fromPosition: Int, toPosition: Int) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired || fromPosition == toPosition) return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            roomService.manageRoomQueue(
                roomId = active.id,
                action = "move",
                fromPosition = fromPosition,
                toPosition = toPosition,
                accessToken = session.accessToken
            ).onSuccess {
                refreshRoomSnapshot(active.id, session.accessToken)
            }
        }
    }

    fun hostKickMember(targetUserId: String) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            roomService.kickMember(active.id, targetUserId, session.accessToken)
                .onSuccess {
                    _state.update { st ->
                        st.copy(members = st.members.filterNot { it.userId == targetUserId })
                    }
                    onShowToast("Anggota dikeluarkan dari room.")
                }
                .onFailure { err ->
                    onShowToast(err.message ?: "Gagal mengeluarkan anggota.")
                }
        }
    }

    fun sendChatMessage(rawText: String, onAccepted: () -> Unit = {}) {
        val active = _state.value.activeRoom ?: return
        if (active.isClosedOrExpired) {
            _state.update { it.copy(chatError = "Room sudah ditutup. Tidak dapat mengirim pesan.") }
            return
        }
        val validation = ChatMessageSanitizer.validateForSend(rawText)
        if (validation is ChatMessageSanitizer.ValidationResult.Invalid) {
            _state.update { it.copy(chatError = validation.reason) }
            return
        }
        if (!chatRateLimiter.canSend()) {
            _state.update { it.copy(chatError = "Terlalu cepat mengirim pesan. Tunggu sebentar.") }
            return
        }
        if (!isOnline()) {
            _state.update { it.copy(chatError = "Koneksi terputus. Pesan gagal dikirim.") }
            return
        }

        val cleaned = (validation as ChatMessageSanitizer.ValidationResult.Valid).cleaned
        chatRateLimiter.recordSent()
        onAccepted()

        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            _state.update { it.copy(isSendingMessage = true, chatError = null) }
            roomService.sendRoomMessage(
                roomId = active.id,
                rawMessage = cleaned,
                accessToken = session.accessToken
            ).onSuccess { res ->
                res.serverNowEpochMs?.let { clockEstimator.recordServerTime(it) }
                appendRealtimeChatMessage(res.message)
                _state.update { it.copy(isSendingMessage = false, chatError = null) }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isSendingMessage = false,
                        chatError = err.message ?: "Gagal mengirim pesan."
                    )
                }
            }
        }
    }

    fun clearChatError() {
        _state.update { it.copy(chatError = null) }
    }

    fun loadOlderChatMessages() {
        val active = _state.value.activeRoom ?: return
        val currentMessages = _state.value.messages
        if (_state.value.isLoadingOlderMessages || !_state.value.hasMoreMessages || currentMessages.isEmpty()) return

        val oldestEpoch = currentMessages.first().createdAtEpochMs
        val cursorIso = formatEpochMsToIsoUtc(oldestEpoch)

        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            _state.update { it.copy(isLoadingOlderMessages = true) }
            roomService.fetchRoomMessages(
                roomId = active.id,
                accessToken = session.accessToken,
                limit = 40,
                beforeCreatedAtIso = cursorIso
            ).onSuccess { page ->
                _state.update { st ->
                    val merged = (page.messages + st.messages).distinctBy { it.id }
                    st.copy(
                        messages = merged,
                        hasMoreMessages = page.hasMore,
                        isLoadingOlderMessages = false
                    )
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        isLoadingOlderMessages = false,
                        chatError = err.message ?: "Gagal memuat riwayat pesan sebelumnya."
                    )
                }
            }
        }
    }

    fun retryLoadMessages() {
        val active = _state.value.activeRoom ?: return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (session.isSignedIn) {
                loadInitialChatMessages(active.id, session.accessToken)
            }
        }
    }

    private suspend fun enterJoinedRoom(
        room: ListeningRoom,
        role: RoomRole,
        initialMember: RoomMember,
        session: UserSession
    ) {
        lastObservedSessionUserId = session.userId
        lastAppliedPlaybackUpdatedAtMs = room.updatedAtEpochMs
        chatRateLimiter.reset()

        val initialDuration = RoomDurationFormatter.formatElapsed(
            startedAtEpochMs = room.startedAtEpochMs,
            closedAtEpochMs = room.closedAtEpochMs,
            serverNowEpochMs = clockEstimator.estimatedServerNowMs()
        )

        _state.update {
            it.copy(
                activeRoom = room,
                myRole = role,
                members = listOf(initialMember),
                queue = emptyList(),
                messages = emptyList(),
                hasMoreMessages = false,
                isLoadingMessages = true,
                chatError = null,
                roomNotice = null,
                roomDurationFormatted = initialDuration,
                serverClockOffsetMs = clockEstimator.currentOffsetMs(),
                activeTabSection = RoomTabSection.PLAYER
            )
        }

        val initialExpectedPos = PlaybackSyncReconciler.computeExpectedPositionMs(
            room = room,
            serverNowEpochMs = clockEstimator.estimatedServerNowMs()
        )
        playerController.enterRoomAudioMode(
            isHost = role == RoomRole.HOST,
            initialTrack = room.currentTrack,
            queue = listOfNotNull(room.currentTrack),
            startPositionMs = initialExpectedPos,
            autoPlay = room.playbackStatus == RoomPlaybackStatus.PLAYING && room.isActive
        )

        subscribeRealtime(room.id, session.accessToken)
        refreshRoomSnapshot(room.id, session.accessToken)
        loadInitialChatMessages(room.id, session.accessToken)
        startTimerAndSyncLoop()
        startHeartbeatLoop(room.id)
    }

    private suspend fun loadInitialChatMessages(roomId: String, accessToken: String) {
        _state.update { it.copy(isLoadingMessages = true, chatError = null) }
        roomService.fetchRoomMessages(roomId = roomId, accessToken = accessToken, limit = 40)
            .onSuccess { page ->
                _state.update { st ->
                    if (st.activeRoom?.id != roomId) return@update st
                    st.copy(
                        messages = page.messages,
                        hasMoreMessages = page.hasMore,
                        isLoadingMessages = false,
                        chatError = null
                    )
                }
            }
            .onFailure { err ->
                _state.update { st ->
                    if (st.activeRoom?.id != roomId) return@update st
                    st.copy(
                        isLoadingMessages = false,
                        chatError = err.message ?: "Gagal memuat chat room."
                    )
                }
            }
    }

    private suspend fun refreshRoomSnapshot(roomId: String, accessToken: String) {
        roomService.getRoomSnapshot(roomId, accessToken)
            .onSuccess { snap ->
                snap.serverNowEpochMs?.let { clockEstimator.recordServerTime(it) }
                if (_state.value.activeRoom?.id != roomId) return@onSuccess

                val myId = lastObservedSessionUserId
                val updatedRole = snap.members.firstOrNull { it.userId == myId }?.role
                    ?: if (snap.room.hostId == myId) RoomRole.HOST else RoomRole.LISTENER

                val wasMemberRemoved = myId.isNotBlank() && snap.members.none { it.userId == myId }
                if (wasMemberRemoved && updatedRole != RoomRole.HOST) {
                    cleanupRoomSession(clearRoomState = true, restoreSolo = true)
                    onShowToast("Anda telah dikeluarkan dari room oleh Host.")
                    return@onSuccess
                }

                _state.update {
                    it.copy(
                        activeRoom = snap.room,
                        myRole = updatedRole,
                        members = snap.members,
                        queue = snap.queue,
                        serverClockOffsetMs = clockEstimator.currentOffsetMs()
                    )
                }

                playerController.updateRoomQueueDisplay(
                    queue = snap.queue.map { it.song },
                    activeTrackId = snap.room.currentTrack?.id
                )

                if (snap.room.isClosedOrExpired) {
                    applyClosedRoomState(
                        snap.room,
                        notice = if (snap.room.status == RoomStatus.EXPIRED) {
                            "Room telah kedaluwarsa."
                        } else {
                            "Host telah menutup room."
                        }
                    )
                } else if (updatedRole == RoomRole.LISTENER) {
                    applyListenerSync(snap.room)
                }
            }
    }

    private fun subscribeRealtime(roomId: String, accessToken: String) {
        realtimeClient.subscribeToRoom(
            roomId = roomId,
            accessToken = accessToken,
            onEvent = { event ->
                scope.launch {
                    handleRealtimeEvent(roomId, event)
                }
            },
            onResyncRequested = {
                scope.launch {
                    val session = repository.sessionFlow.first()
                    if (session.isSignedIn && _state.value.activeRoom?.id == roomId) {
                        refreshRoomSnapshot(roomId, session.accessToken)
                    }
                }
            }
        )
    }

    private suspend fun handleRealtimeEvent(roomId: String, event: RoomRealtimeEvent) {
        val currentRoom = _state.value.activeRoom ?: return
        if (currentRoom.id != roomId) return

        when (event) {
            is RoomRealtimeEvent.Connected -> {
                _state.update { it.copy(isRealtimeConnected = true, isReconnectingRealtime = false) }
            }
            is RoomRealtimeEvent.Reconnecting -> {
                _state.update { it.copy(isRealtimeConnected = false, isReconnectingRealtime = true) }
            }
            is RoomRealtimeEvent.Disconnected -> {
                _state.update { it.copy(isRealtimeConnected = false, isReconnectingRealtime = false) }
            }
            is RoomRealtimeEvent.RoomUpdated -> {
                val incoming = event.room
                if (incoming.updatedAtEpochMs > 0L && incoming.updatedAtEpochMs < lastAppliedPlaybackUpdatedAtMs) {
                    return
                }
                if (incoming.updatedAtEpochMs > 0L) {
                    lastAppliedPlaybackUpdatedAtMs = incoming.updatedAtEpochMs
                }
                _state.update { it.copy(activeRoom = incoming) }
                if (incoming.isClosedOrExpired) {
                    applyClosedRoomState(
                        incoming,
                        notice = if (incoming.status == RoomStatus.EXPIRED) {
                            "Room telah kedaluwarsa."
                        } else {
                            "Host telah menutup room."
                        }
                    )
                } else if (!_state.value.isHost) {
                    applyListenerSync(incoming)
                }
            }
            is RoomRealtimeEvent.MemberUpserted -> {
                _state.update { st ->
                    val updated = (st.members.filterNot { it.userId == event.member.userId } + event.member)
                        .sortedBy { it.joinedAtEpochMs }
                    st.copy(members = updated)
                }
            }
            is RoomRealtimeEvent.MemberRemoved -> {
                val myId = lastObservedSessionUserId
                if (event.userId != null && event.userId == myId && !_state.value.isHost) {
                    cleanupRoomSession(clearRoomState = true, restoreSolo = true)
                    onShowToast("Anda telah dikeluarkan dari room oleh Host.")
                    return
                }
                _state.update { st ->
                    st.copy(
                        members = st.members.filterNot { m ->
                            (event.userId != null && m.userId == event.userId) ||
                                (event.memberId != null && m.id == event.memberId)
                        }
                    )
                }
            }
            is RoomRealtimeEvent.QueueChanged -> {
                // Trigger serialized snapshot refresh so normalized contiguous positions stay exact
                scheduleQueueResync(roomId)
            }
            is RoomRealtimeEvent.MessageInserted -> {
                appendRealtimeChatMessage(event.message)
            }
        }
    }

    private fun scheduleQueueResync(roomId: String) {
        queueResyncJob?.cancel()
        queueResyncJob = scope.launch {
            delay(180L)
            val session = repository.sessionFlow.first()
            if (session.isSignedIn && _state.value.activeRoom?.id == roomId) {
                refreshRoomSnapshot(roomId, session.accessToken)
            }
        }
    }

    private fun appendRealtimeChatMessage(msg: RoomChatMessage) {
        _state.update { st ->
            if (st.activeRoom?.id != msg.roomId) return@update st
            if (st.messages.any { it.id == msg.id }) return@update st
            val nextList = (st.messages + msg).sortedWith(
                compareBy<RoomChatMessage> { it.createdAtEpochMs }.thenBy { it.id }
            )
            st.copy(messages = nextList)
        }
    }

    private fun applyListenerSync(room: ListeningRoom) {
        val localState = playerController.playerState.value
        val serverNow = clockEstimator.estimatedServerNowMs()
        val action = PlaybackSyncReconciler.decideListenerSyncAction(
            room = room,
            lastAppliedUpdatedAtMs = lastAppliedPlaybackUpdatedAtMs,
            currentLocalTrackId = localState.currentSong?.id,
            currentLocalIsPlaying = localState.isPlaying,
            currentLocalPositionMs = localState.positionMs,
            serverNowEpochMs = serverNow
        )

        when (action) {
            is PlaybackSyncReconciler.SyncAction.IgnoreStaleEvent -> Unit
            is PlaybackSyncReconciler.SyncAction.RoomClosedStop -> {
                playerController.syncRoomPlayStateQuietly(false)
            }
            is PlaybackSyncReconciler.SyncAction.LoadTrack -> {
                val track = room.currentTrack ?: return
                val queueSongs = _state.value.queue.map { it.song }.ifEmpty { listOf(track) }
                playerController.loadRoomTrack(
                    song = track,
                    queue = queueSongs,
                    startPositionMs = action.targetPositionMs,
                    autoPlay = action.shouldPlay
                )
                if (room.updatedAtEpochMs > 0L) {
                    lastAppliedPlaybackUpdatedAtMs = room.updatedAtEpochMs
                }
            }
            is PlaybackSyncReconciler.SyncAction.AdjustPlayback -> {
                action.targetPositionMs?.let { targetPos ->
                    playerController.syncRoomPositionQuietly(targetPos)
                }
                action.desiredPlayState?.let { shouldPlay ->
                    playerController.syncRoomPlayStateQuietly(shouldPlay)
                }
                if (room.updatedAtEpochMs > 0L) {
                    lastAppliedPlaybackUpdatedAtMs = room.updatedAtEpochMs
                }
            }
        }
    }

    private fun broadcastHostPlayback(
        track: Song?,
        status: RoomPlaybackStatus,
        positionMs: Long
    ) {
        val active = _state.value.activeRoom ?: return
        if (!_state.value.isHost || active.isClosedOrExpired) return
        scope.launch {
            val session = repository.sessionFlow.first()
            if (!session.isSignedIn) return@launch
            roomService.updateRoomPlayback(
                roomId = active.id,
                track = track,
                playbackStatus = status,
                positionMs = positionMs,
                accessToken = session.accessToken
            ).onSuccess { res ->
                res.serverNowEpochMs?.let { clockEstimator.recordServerTime(it) }
                if (res.room.updatedAtEpochMs > 0L) {
                    lastAppliedPlaybackUpdatedAtMs = maxOf(lastAppliedPlaybackUpdatedAtMs, res.room.updatedAtEpochMs)
                }
                _state.update {
                    it.copy(
                        activeRoom = res.room,
                        serverClockOffsetMs = clockEstimator.currentOffsetMs()
                    )
                }
            }
        }
    }

    private fun applyClosedRoomState(closedRoom: ListeningRoom, notice: String) {
        heartbeatJob?.cancel()
        val frozenDuration = RoomDurationFormatter.formatElapsed(
            startedAtEpochMs = closedRoom.startedAtEpochMs,
            closedAtEpochMs = closedRoom.closedAtEpochMs ?: clockEstimator.estimatedServerNowMs(),
            serverNowEpochMs = clockEstimator.estimatedServerNowMs()
        )
        playerController.syncRoomPlayStateQuietly(false)
        realtimeClient.disconnect()
        _state.update {
            it.copy(
                activeRoom = closedRoom,
                roomDurationFormatted = frozenDuration,
                roomNotice = notice,
                isRealtimeConnected = false,
                isReconnectingRealtime = false
            )
        }
    }

    private fun startTimerAndSyncLoop() {
        timerAndSyncJob?.cancel()
        timerAndSyncJob = scope.launch {
            while (isActive) {
                val st = _state.value
                val room = st.activeRoom ?: break
                val serverNow = clockEstimator.estimatedServerNowMs()
                val formatted = RoomDurationFormatter.formatElapsed(
                    startedAtEpochMs = room.startedAtEpochMs,
                    closedAtEpochMs = room.closedAtEpochMs,
                    serverNowEpochMs = serverNow
                )
                if (formatted != st.roomDurationFormatted) {
                    _state.update { it.copy(roomDurationFormatted = formatted) }
                }

                // Gentle Listener drift self-heal check while room playback is active
                if (room.isActive && !st.isHost && room.playbackStatus == RoomPlaybackStatus.PLAYING && room.currentTrack != null) {
                    val localPlayer = playerController.playerState.value
                    if (!localPlayer.isBuffering && localPlayer.currentSong?.id == room.currentTrack.id) {
                        val expectedPos = PlaybackSyncReconciler.computeExpectedPositionMs(room, serverNow)
                        if (kotlin.math.abs(localPlayer.positionMs - expectedPos) > PlaybackSyncReconciler.DEFAULT_DRIFT_TOLERANCE_MS) {
                            playerController.syncRoomPositionQuietly(expectedPos)
                        }
                    }
                }
                delay(1_000L)
            }
        }
    }

    private fun startHeartbeatLoop(roomId: String) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive) {
                delay(15_000L)
                val room = _state.value.activeRoom ?: break
                if (room.id != roomId || room.isClosedOrExpired) break
                val session = repository.sessionFlow.first()
                if (!session.isSignedIn || !isOnline()) continue
                roomService.sendHeartbeat(roomId, session.accessToken)
                    .onSuccess { res ->
                        res.serverNowEpochMs?.let { clockEstimator.recordServerTime(it) }
                        if (res.room.isClosedOrExpired) {
                            applyClosedRoomState(
                                res.room,
                                notice = if (res.room.status == RoomStatus.EXPIRED) {
                                    "Room telah kedaluwarsa."
                                } else {
                                    "Host telah menutup room."
                                }
                            )
                        }
                    }
            }
        }
    }

    private fun cleanupRoomSession(clearRoomState: Boolean, restoreSolo: Boolean) {
        timerAndSyncJob?.cancel()
        heartbeatJob?.cancel()
        addSongSearchJob?.cancel()
        queueResyncJob?.cancel()
        realtimeClient.disconnect()
        chatRateLimiter.reset()
        lastAppliedPlaybackUpdatedAtMs = 0L
        if (restoreSolo) {
            playerController.exitRoomAudioMode()
        }
        if (clearRoomState) {
            _state.value = ListenTogetherUiState()
        }
    }

    private fun ensureAuthenticatedForRoom(session: UserSession): Boolean {
        if (!SupabaseConfig.isConfigured) {
            _state.update {
                it.copy(
                    formError = "Fitur Dengar Bersama memerlukan konfigurasi Supabase (SUPABASE_URL & SUPABASE_ANON_KEY)."
                )
            }
            onShowToast("Konfigurasi Supabase belum tersedia.")
            return false
        }
        if (!session.isSignedIn) {
            onShowToast("Masuk dengan akun Sorevia untuk menggunakan Dengar Bersama.")
            onRequireAuth()
            return false
        }
        return true
    }

    fun release() {
        cleanupRoomSession(clearRoomState = true, restoreSolo = false)
        playerController.setRoomTransportCallbacks(null)
        realtimeClient.release()
    }

    private fun formatEpochMsToIsoUtc(epochMs: Long): String {
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        return sdf.format(Date(epochMs))
    }
}
