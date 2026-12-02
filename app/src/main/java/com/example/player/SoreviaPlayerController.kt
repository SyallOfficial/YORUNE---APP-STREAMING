package com.example.player

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.net.Uri
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import com.example.data.domain.PlayCountSessionDeduplicator
import com.example.data.model.MusicSourceType
import com.example.data.model.PlayerState
import com.example.data.model.RepeatMode
import com.example.data.model.Song
import com.example.data.model.isYouTubeWatchUrl
import com.example.data.source.isValidPlayableUri
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class RoomTransportMode {
    NONE,
    HOST,
    LISTENER
}

interface RoomTransportCallbacks {
    fun onHostPlayToggled(shouldPlay: Boolean, positionMs: Long)
    fun onHostSeek(positionMs: Long)
    fun onHostSkipNext()
    fun onHostSkipPrevious()
    fun onHostTrackEnded()
    fun onListenerControlBlocked()
}

/**
 * Single global audio playback controller synchronizing ExoPlayer (hosted in SoreviaPlaybackService)
 * with QueueManager, AudioFocus / becoming-noisy awareness, buffering timeout protection, and UI state.
 */
class SoreviaPlayerController(
    private val context: Context,
    private val isNetworkAvailable: () -> Boolean = { true },
    private val onTrackStarted: (Song, Long) -> Unit = { _, _ -> },
    private val onQualifiedPlay: (Song) -> Unit = {},
    private val resolveOfflineAudioUri: suspend (Song) -> String? = { null },
    private val resolveAudioStreamUrl: suspend (Song) -> Result<String> = { Result.success(it.audioUrl) },
    private val onStreamFailure: (Song) -> Unit = {}
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val queueManager = QueueManager()
    private val playDeduplicator = PlayCountSessionDeduplicator()

    private var serviceBinder: SoreviaPlaybackService.LocalBinder? = null
    private var player: ExoPlayer? = null
    private var listenerAttached = false
    private var isConnecting = false
    private var isBound = false
    private var progressJob: Job? = null
    private var bufferingTimeoutJob: Job? = null
    private var streamResolveJob: Job? = null
    private var loadToken: Long = 0L
    private var pendingAction: ((ExoPlayer) -> Unit)? = null
    private var preMuteVolume: Float = 0.9f

    @Volatile
    private var roomTransportMode: RoomTransportMode = RoomTransportMode.NONE
    private var roomCallbacks: RoomTransportCallbacks? = null
    private var savedSoloSnap: QueueSnapshot? = null
    private var savedSoloPositionMs: Long = 0L

    private val _playerState = MutableStateFlow(PlayerState())
    val playerState: StateFlow<PlayerState> = _playerState.asStateFlow()

    private val transportCallback = object : SoreviaPlaybackService.TransportCallback {
        override fun onPlayRequested() {
            when (roomTransportMode) {
                RoomTransportMode.LISTENER -> roomCallbacks?.onListenerControlBlocked()
                RoomTransportMode.HOST -> {
                    val pos = player?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
                    resumePlayback()
                    roomCallbacks?.onHostPlayToggled(true, pos)
                }
                RoomTransportMode.NONE -> resumePlayback()
            }
        }

        override fun onPauseRequested() {
            when (roomTransportMode) {
                RoomTransportMode.LISTENER -> roomCallbacks?.onListenerControlBlocked()
                RoomTransportMode.HOST -> {
                    val pos = player?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
                    pausePlayback()
                    roomCallbacks?.onHostPlayToggled(false, pos)
                }
                RoomTransportMode.NONE -> pausePlayback()
            }
        }

        override fun onPlayPauseRequested() {
            when (roomTransportMode) {
                RoomTransportMode.LISTENER -> roomCallbacks?.onListenerControlBlocked()
                RoomTransportMode.HOST -> {
                    val nextPlay = !_playerState.value.isPlaying
                    val pos = player?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
                    togglePlayPause()
                    roomCallbacks?.onHostPlayToggled(nextPlay, pos)
                }
                RoomTransportMode.NONE -> togglePlayPause()
            }
        }

        override fun onNextRequested() {
            when (roomTransportMode) {
                RoomTransportMode.LISTENER -> roomCallbacks?.onListenerControlBlocked()
                RoomTransportMode.HOST -> roomCallbacks?.onHostSkipNext()
                RoomTransportMode.NONE -> skipNext()
            }
        }

        override fun onPreviousRequested() {
            when (roomTransportMode) {
                RoomTransportMode.LISTENER -> roomCallbacks?.onListenerControlBlocked()
                RoomTransportMode.HOST -> roomCallbacks?.onHostSkipPrevious()
                RoomTransportMode.NONE -> skipPrevious()
            }
        }

        override fun onSeekRequested(positionMs: Long) {
            when (roomTransportMode) {
                RoomTransportMode.LISTENER -> roomCallbacks?.onListenerControlBlocked()
                RoomTransportMode.HOST -> {
                    seekTo(positionMs)
                    roomCallbacks?.onHostSeek(positionMs)
                }
                RoomTransportMode.NONE -> seekTo(positionMs)
            }
        }

        override fun onStopRequested() {
            if (roomTransportMode == RoomTransportMode.LISTENER) {
                roomCallbacks?.onListenerControlBlocked()
            } else {
                stopPlayback()
            }
        }

        override fun onBecomingNoisy() {
            bufferingTimeoutJob?.cancel()
            progressJob?.cancel()
            _playerState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    playbackNotice = "Perangkat audio dilepas. Pemutaran dijeda."
                )
            }
            if (roomTransportMode == RoomTransportMode.HOST) {
                val pos = player?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
                roomCallbacks?.onHostPlayToggled(false, pos)
            }
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _playerState.update {
                it.copy(
                    isPlaying = isPlaying,
                    positionMs = player?.currentPosition?.coerceAtLeast(0L) ?: it.positionMs,
                    playbackNotice = if (isPlaying) null else it.playbackNotice
                )
            }
            if (isPlaying) {
                bufferingTimeoutJob?.cancel()
                startProgressLoop()
            } else {
                progressJob?.cancel()
            }
            pushNotificationUpdate(promoteForeground = isPlaying)
        }

        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            when {
                !playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS -> {
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            playbackNotice = "Pemutaran dijeda karena aplikasi lain memutar audio."
                        )
                    }
                    pushNotificationUpdate(promoteForeground = false)
                }
                !playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_BECOMING_NOISY -> {
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            playbackNotice = "Perangkat audio dilepas. Pemutaran dijeda."
                        )
                    }
                    pushNotificationUpdate(promoteForeground = false)
                }
                !playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_SUPPRESSED_TOO_LONG -> {
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            playbackNotice = "Pemutaran dihentikan setelah gangguan audio terlalu lama."
                        )
                    }
                    pushNotificationUpdate(promoteForeground = false)
                }
                playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST -> {
                    _playerState.update { it.copy(playbackNotice = null) }
                }
            }
        }

        override fun onPlaybackSuppressionReasonChanged(playbackSuppressionReason: Int) {
            when (playbackSuppressionReason) {
                Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS -> {
                    _playerState.update {
                        it.copy(playbackNotice = "Dijeda sementara (panggilan atau notifikasi).")
                    }
                    pushNotificationUpdate(promoteForeground = false)
                }
                @Suppress("DEPRECATION")
                Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_ROUTE,
                Player.PLAYBACK_SUPPRESSION_REASON_UNSUITABLE_AUDIO_OUTPUT -> {
                    _playerState.update {
                        it.copy(playbackNotice = "Rute output audio berubah. Pemutaran dijeda.")
                    }
                    pushNotificationUpdate(promoteForeground = false)
                }
                Player.PLAYBACK_SUPPRESSION_REASON_NONE -> {
                    _playerState.update { it.copy(playbackNotice = null) }
                }
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val activePlayer = player ?: return
            when (playbackState) {
                Player.STATE_BUFFERING -> {
                    _playerState.update { it.copy(isBuffering = true) }
                    startBufferingTimeout()
                    pushNotificationUpdate(promoteForeground = false)
                }
                Player.STATE_READY -> {
                    bufferingTimeoutJob?.cancel()
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            durationMs = activePlayer.duration.takeIf { d -> d > 0 }
                                ?: it.currentSong?.durationMs ?: 0L,
                            errorMessage = null
                        )
                    }
                    pushNotificationUpdate(promoteForeground = activePlayer.isPlaying)
                }
                Player.STATE_ENDED -> {
                    bufferingTimeoutJob?.cancel()
                    handleTrackEnded(activePlayer)
                }
                Player.STATE_IDLE -> {
                    bufferingTimeoutJob?.cancel()
                    _playerState.update { it.copy(isBuffering = false) }
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            bufferingTimeoutJob?.cancel()
            progressJob?.cancel()
            val failedSong = _playerState.value.currentSong
            if (failedSong != null) {
                onStreamFailure(failedSong)
            }
            val songTitle = failedSong?.title ?: "Lagu"
            _playerState.update {
                it.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = "\"$songTitle\" gagal dimuat atau format tidak didukung (${error.errorCodeName})."
                )
            }
            pushNotificationUpdate(promoteForeground = false)
        }
    }

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            isConnecting = false
            val binder = service as? SoreviaPlaybackService.LocalBinder
            if (binder == null) {
                isBound = false
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        errorMessage = "Audio engine gagal terhubung ke layanan pemutar."
                    )
                }
                return
            }
            serviceBinder = binder
            binder.setTransportCallback(transportCallback)

            val exo = binder.getPlayer()
            player = exo
            exo.volume = if (_playerState.value.isMuted) 0f else _playerState.value.volume
            exo.shuffleModeEnabled = false // QueueManager drives deterministic shuffle order
            exo.repeatMode = Player.REPEAT_MODE_OFF // QueueManager drives Repeat Off/One/All
            if (!listenerAttached) {
                exo.addListener(playerListener)
                listenerAttached = true
            }
            pendingAction?.invoke(exo)
            pendingAction = null
            syncStateFromPlayer(exo)
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            isConnecting = false
            isBound = false
            listenerAttached = false
            serviceBinder = null
            player = null
        }
    }

    init {
        connectToService()
    }

    private fun connectToService() {
        if (player != null || isConnecting) return
        isConnecting = true
        val intent = Intent(context, SoreviaPlaybackService::class.java)
        val bound = runCatching {
            context.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
        }.getOrDefault(false)
        isBound = bound
        if (!bound) {
            isConnecting = false
            _playerState.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = "Audio engine gagal terhubung ke layanan pemutar."
                )
            }
        }
    }

    fun restoreLastTrack(song: Song, positionMs: Long) {
        if (_playerState.value.currentSong != null) return
        val snap = queueManager.setQueue(listOf(song), 0)
        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = snap.currentSong,
                durationMs = song.durationMs,
                positionMs = positionMs.coerceIn(0L, song.durationMs.coerceAtLeast(0L)),
                isPlaying = false,
                isBuffering = false
            )
        }
    }

    fun playQueue(songs: List<Song>, startIndex: Int = 0) {
        val validSongs = songs.filter { isValidPlayableUri(it.audioUrl) }
        if (validSongs.isEmpty()) {
            _playerState.update {
                it.copy(isBuffering = false, errorMessage = "Antrean kosong atau URL audio tidak valid.")
            }
            return
        }
        val safeIndex = startIndex.coerceIn(0, validSongs.lastIndex)
        val snap = queueManager.setQueue(validSongs, safeIndex)
        playCurrentFromQueue(snap, startPositionMs = 0L)
    }

    fun playNext(song: Song): Boolean {
        if (!isValidPlayableUri(song.audioUrl)) {
            _playerState.update { it.copy(errorMessage = "URL audio tidak valid untuk diputar berikutnya.") }
            return false
        }
        if (queueManager.snapshot().queue.isEmpty()) {
            playQueue(listOf(song), 0)
            return true
        }
        val snap = queueManager.playNext(song)
        _playerState.update { it.copy(queue = snap.queue, currentIndex = snap.currentIndex) }
        return true
    }

    fun addToQueue(song: Song): Boolean {
        if (!isValidPlayableUri(song.audioUrl)) {
            _playerState.update { it.copy(errorMessage = "URL audio tidak valid untuk ditambahkan ke antrean.") }
            return false
        }
        val (snap, added) = queueManager.addToQueue(song)
        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = snap.currentSong
            )
        }
        if (snap.queue.size == 1 && added) {
            playCurrentFromQueue(snap, 0L)
        }
        return added
    }

    fun removeFromQueue(index: Int) {
        val before = queueManager.snapshot()
        val removedCurrent = index == before.currentIndex
        val snap = queueManager.removeFromQueue(index)
        if (snap.queue.isEmpty()) {
            stopPlayback()
            return
        }
        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = snap.currentSong
            )
        }
        if (removedCurrent) {
            playCurrentFromQueue(snap, 0L)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val snap = queueManager.moveItem(fromIndex, toIndex)
        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = snap.currentSong
            )
        }
    }

    fun clearUpcomingQueue() {
        val snap = queueManager.clearUpcoming()
        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = snap.currentSong
            )
        }
    }

    fun resumePlayback() {
        val current = _playerState.value.currentSong ?: return
        withPlayer { exo ->
            if (exo.mediaItemCount == 0) {
                val snap = queueManager.snapshot()
                if (snap.currentSong != null) {
                    playCurrentFromQueue(snap, _playerState.value.positionMs)
                } else {
                    playQueue(listOf(current), 0)
                }
                return@withPlayer
            }
            if (!exo.isPlaying) {
                _playerState.update { it.copy(playbackNotice = null) }
                ensureForegroundServiceStarted()
                if (exo.playbackState == Player.STATE_ENDED) {
                    exo.seekTo(0L)
                }
                exo.play()
            }
        }
    }

    fun pausePlayback() {
        val currentPlayer = player ?: return
        if (currentPlayer.isPlaying || currentPlayer.playWhenReady) {
            currentPlayer.pause()
        }
    }

    fun togglePlayPause() {
        val current = _playerState.value.currentSong ?: run {
            _playerState.update { it.copy(errorMessage = "Pilih lagu terlebih dahulu untuk memutar.") }
            return
        }
        withPlayer { exo ->
            if (exo.mediaItemCount == 0) {
                val snap = queueManager.snapshot()
                if (snap.currentSong != null) {
                    playCurrentFromQueue(snap, _playerState.value.positionMs)
                } else {
                    playQueue(listOf(current), 0)
                }
                return@withPlayer
            }
            if (exo.isPlaying) {
                exo.pause()
            } else {
                _playerState.update { it.copy(playbackNotice = null) }
                ensureForegroundServiceStarted()
                if (exo.playbackState == Player.STATE_ENDED) {
                    exo.seekTo(0L)
                }
                exo.play()
            }
        }
    }

    fun stopPlayback() {
        loadToken++
        streamResolveJob?.cancel()
        bufferingTimeoutJob?.cancel()
        progressJob?.cancel()
        player?.let { exo ->
            exo.stop()
            exo.clearMediaItems()
        }
        serviceBinder?.demoteForeground()
        val snap = queueManager.clearAll()
        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = null,
                isPlaying = false,
                isBuffering = false,
                positionMs = 0L,
                durationMs = 0L,
                playbackNotice = null
            )
        }
    }

    fun seekTo(positionMs: Long) {
        val maxDur = _playerState.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val clamped = positionMs.coerceIn(0L, maxDur)
        _playerState.update { it.copy(positionMs = clamped) }
        withPlayer { exo ->
            exo.seekTo(clamped)
            pushNotificationUpdate(promoteForeground = exo.isPlaying)
        }
    }

    fun skipNext() {
        val nextIdx = queueManager.nextIndex(
            repeatMode = _playerState.value.repeatMode,
            isAutoTransition = false
        )
        if (nextIdx == null) {
            _playerState.update { it.copy(errorMessage = "Tidak ada lagu berikutnya di antrean.") }
            return
        }
        val snap = queueManager.snapshot()
        playCurrentFromQueue(snap, 0L)
    }

    fun skipPrevious() {
        val currentPos = player?.currentPosition ?: _playerState.value.positionMs
        when (queueManager.previousAction(currentPos, _playerState.value.repeatMode)) {
            PreviousAction.RestartCurrent -> seekTo(0L)
            is PreviousAction.JumpToIndex -> {
                val snap = queueManager.snapshot()
                playCurrentFromQueue(snap, 0L)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val snap = queueManager.setCurrentIndex(index)
        if (snap.currentSong == null) return
        playCurrentFromQueue(snap, 0L)
    }

    fun setShuffleEnabled(enabled: Boolean) {
        val snap = queueManager.setShuffleEnabled(enabled)
        _playerState.update {
            it.copy(
                shuffleEnabled = snap.shuffleEnabled,
                queue = snap.queue,
                currentIndex = snap.currentIndex
            )
        }
    }

    fun setRepeatMode(mode: RepeatMode) {
        _playerState.update { it.copy(repeatMode = mode) }
    }

    fun setVolume(volume: Float) {
        val clamped = volume.coerceIn(0f, 1f)
        if (clamped > 0f) preMuteVolume = clamped
        _playerState.update {
            it.copy(volume = clamped, isMuted = clamped == 0f)
        }
        player?.volume = clamped
    }

    fun toggleMute() {
        val currentlyMuted = _playerState.value.isMuted
        if (currentlyMuted) {
            val restored = preMuteVolume.coerceIn(0.15f, 1f)
            _playerState.update { it.copy(isMuted = false, volume = restored) }
            player?.volume = restored
        } else {
            val cur = _playerState.value.volume
            if (cur > 0f) preMuteVolume = cur
            _playerState.update { it.copy(isMuted = true, volume = 0f) }
            player?.volume = 0f
        }
    }

    fun clearError() {
        _playerState.update { it.copy(errorMessage = null, playbackNotice = null) }
    }

    fun setRoomTransportCallbacks(callbacks: RoomTransportCallbacks?) {
        roomCallbacks = callbacks
    }

    fun currentRoomMode(): RoomTransportMode = roomTransportMode

    fun enterRoomAudioMode(
        isHost: Boolean,
        initialTrack: Song?,
        queue: List<Song>,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        if (roomTransportMode == RoomTransportMode.NONE) {
            savedSoloSnap = queueManager.snapshot()
            savedSoloPositionMs = player?.currentPosition?.coerceAtLeast(0L) ?: _playerState.value.positionMs
        }
        roomTransportMode = if (isHost) RoomTransportMode.HOST else RoomTransportMode.LISTENER

        if (initialTrack == null) {
            loadToken++
            streamResolveJob?.cancel()
            bufferingTimeoutJob?.cancel()
            progressJob?.cancel()
            player?.let { exo ->
                exo.pause()
                exo.stop()
                exo.clearMediaItems()
            }
            serviceBinder?.demoteForeground()
            val displayQueue = queue.filter { isValidPlayableUri(it.audioUrl) }
            val snap = if (displayQueue.isNotEmpty()) {
                queueManager.setQueue(displayQueue, 0)
            } else {
                queueManager.clearAll()
            }
            _playerState.update {
                it.copy(
                    queue = snap.queue,
                    currentIndex = if (displayQueue.isNotEmpty()) 0 else -1,
                    currentSong = null,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    playbackNotice = null
                )
            }
            return
        }

        loadRoomTrack(
            song = initialTrack,
            queue = queue,
            startPositionMs = startPositionMs,
            autoPlay = autoPlay
        )
    }

    fun exitRoomAudioMode() {
        if (roomTransportMode == RoomTransportMode.NONE) return
        roomTransportMode = RoomTransportMode.NONE

        loadToken++
        streamResolveJob?.cancel()
        bufferingTimeoutJob?.cancel()
        progressJob?.cancel()
        player?.let { exo ->
            exo.pause()
            exo.stop()
            exo.clearMediaItems()
        }
        serviceBinder?.demoteForeground()

        val solo = savedSoloSnap
        savedSoloSnap = null
        val soloPos = savedSoloPositionMs
        savedSoloPositionMs = 0L

        if (solo != null && solo.queue.isNotEmpty() && solo.currentSong != null) {
            val restoredSnap = queueManager.setQueue(solo.queue, solo.currentIndex.coerceIn(0, solo.queue.lastIndex))
            _playerState.update {
                it.copy(
                    queue = restoredSnap.queue,
                    currentIndex = restoredSnap.currentIndex,
                    currentSong = restoredSnap.currentSong,
                    durationMs = restoredSnap.currentSong?.durationMs ?: 0L,
                    positionMs = soloPos.coerceAtLeast(0L),
                    isPlaying = false,
                    isBuffering = false,
                    playbackNotice = null
                )
            }
        } else {
            val emptySnap = queueManager.clearAll()
            _playerState.update {
                it.copy(
                    queue = emptySnap.queue,
                    currentIndex = emptySnap.currentIndex,
                    currentSong = null,
                    isPlaying = false,
                    isBuffering = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    playbackNotice = null
                )
            }
        }
    }

    fun loadRoomTrack(
        song: Song,
        queue: List<Song>,
        startPositionMs: Long,
        autoPlay: Boolean
    ) {
        val mergedQueue = if (queue.any { it.id == song.id }) queue else listOf(song) + queue
        val valid = mergedQueue.filter { isValidPlayableUri(it.audioUrl) }
        val targetIndex = valid.indexOfFirst { it.id == song.id }.coerceAtLeast(0)
        if (valid.isEmpty()) {
            _playerState.update {
                it.copy(isPlaying = false, isBuffering = false, errorMessage = "URL audio untuk \"${song.title}\" tidak valid.")
            }
            return
        }
        val snap = queueManager.setQueue(valid, targetIndex)
        playCurrentFromQueue(snap, startPositionMs = startPositionMs.coerceAtLeast(0L), autoPlay = autoPlay)
    }

    fun updateRoomQueueDisplay(queue: List<Song>, activeTrackId: String?) {
        val valid = queue.filter { isValidPlayableUri(it.audioUrl) }
        val current = _playerState.value.currentSong
        val effectiveQueue = when {
            current != null && valid.none { it.id == current.id } -> listOf(current) + valid
            else -> valid
        }
        if (effectiveQueue.isEmpty()) {
            val snap = queueManager.clearAll()
            _playerState.update {
                it.copy(queue = snap.queue, currentIndex = snap.currentIndex)
            }
            return
        }
        val activeIdx = activeTrackId?.let { tid ->
            effectiveQueue.indexOfFirst { it.id == tid }.takeIf { it >= 0 }
        } ?: current?.let { c ->
            effectiveQueue.indexOfFirst { it.id == c.id }.takeIf { it >= 0 }
        } ?: 0
        val snap = queueManager.setQueue(effectiveQueue, activeIdx.coerceIn(0, effectiveQueue.lastIndex))
        _playerState.update {
            it.copy(queue = snap.queue, currentIndex = snap.currentIndex)
        }
    }

    fun syncRoomPositionQuietly(targetPositionMs: Long) {
        val maxDur = _playerState.value.durationMs.takeIf { it > 0L } ?: Long.MAX_VALUE
        val clamped = targetPositionMs.coerceIn(0L, maxDur)
        _playerState.update { it.copy(positionMs = clamped) }
        withPlayer { exo ->
            exo.seekTo(clamped)
            pushNotificationUpdate(promoteForeground = exo.isPlaying)
        }
    }

    fun syncRoomPlayStateQuietly(shouldPlay: Boolean) {
        if (shouldPlay) {
            resumePlayback()
        } else {
            pausePlayback()
        }
    }

    fun release() {
        loadToken++
        streamResolveJob?.cancel()
        bufferingTimeoutJob?.cancel()
        progressJob?.cancel()
        if (listenerAttached) {
            player?.removeListener(playerListener)
            listenerAttached = false
        }
        serviceBinder?.setTransportCallback(null)
        if (isBound) {
            runCatching { context.unbindService(serviceConnection) }
            isBound = false
        }
        serviceBinder = null
        player = null
    }

    private fun handleTrackEnded(exo: ExoPlayer) {
        if (roomTransportMode == RoomTransportMode.LISTENER) {
            _playerState.update {
                it.copy(isPlaying = false, isBuffering = false, positionMs = _playerState.value.durationMs.coerceAtLeast(0L))
            }
            exo.pause()
            pushNotificationUpdate(promoteForeground = false)
            return
        }
        if (roomTransportMode == RoomTransportMode.HOST) {
            _playerState.update {
                it.copy(isPlaying = false, isBuffering = false)
            }
            exo.pause()
            pushNotificationUpdate(promoteForeground = false)
            roomCallbacks?.onHostTrackEnded()
            return
        }

        val repeatMode = _playerState.value.repeatMode
        val nextIdx = queueManager.nextIndex(repeatMode = repeatMode, isAutoTransition = true)
        if (nextIdx == null) {
            _playerState.update {
                it.copy(isPlaying = false, isBuffering = false, positionMs = 0L)
            }
            exo.seekTo(0L)
            exo.pause()
            pushNotificationUpdate(promoteForeground = false)
            return
        }
        if (repeatMode == RepeatMode.ONE) {
            _playerState.value.currentSong?.let { activeSong ->
                val loopToken = "repeat_${++loadToken}_${activeSong.id}"
                if (playDeduplicator.shouldCountPlay(loopToken, activeSong.id)) {
                    onQualifiedPlay(activeSong)
                }
            }
            exo.seekTo(0L)
            exo.play()
            return
        }
        playCurrentFromQueue(queueManager.snapshot(), 0L)
    }

    private fun playCurrentFromQueue(
        snap: QueueSnapshot,
        startPositionMs: Long,
        autoPlay: Boolean = true
    ) {
        val song = snap.currentSong ?: return
        if (!isValidPlayableUri(song.audioUrl)) {
            _playerState.update {
                it.copy(isBuffering = false, isPlaying = false, errorMessage = "URL audio untuk \"${song.title}\" tidak valid.")
            }
            return
        }

        streamResolveJob?.cancel()
        val myToken = ++loadToken

        _playerState.update {
            it.copy(
                queue = snap.queue,
                currentIndex = snap.currentIndex,
                currentSong = song,
                durationMs = song.durationMs,
                positionMs = startPositionMs,
                isPlaying = false,
                isBuffering = true,
                errorMessage = null,
                playbackNotice = null
            )
        }
        onTrackStarted(song, startPositionMs)
        startBufferingTimeout(timeoutMs = if (song.needsStreamResolution) 22_000L else 12_000L)
        if (autoPlay) {
            ensureForegroundServiceStarted()
        }
        pushNotificationUpdate(promoteForeground = autoPlay)

        player?.stop()
        streamResolveJob = scope.launch {
            val offlineUri = resolveOfflineAudioUri(song)
            if (myToken != loadToken || _playerState.value.currentSong?.id != song.id) {
                return@launch
            }

            if (!offlineUri.isNullOrBlank() && isValidPlayableUri(offlineUri)) {
                val playSessionToken = "play_${myToken}_${song.id}"
                if (autoPlay && playDeduplicator.shouldCountPlay(playSessionToken, song.id)) {
                    onQualifiedPlay(song)
                }
                withPlayer { exo ->
                    if (myToken != loadToken) return@withPlayer
                    exo.stop()
                    exo.setMediaItem(song.toMediaItem(offlineUri), startPositionMs)
                    exo.prepare()
                    if (autoPlay) exo.play() else exo.pause()
                }
                return@launch
            }

            if (song.sourceType == MusicSourceType.STREAMING && !isNetworkAvailable()) {
                bufferingTimeoutJob?.cancel()
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "Tidak ada koneksi internet untuk memutar \"${song.title}\"."
                    )
                }
                pushNotificationUpdate(promoteForeground = false)
                return@launch
            }

            val resolvedUri = if (!song.needsStreamResolution) {
                song.audioUrl
            } else {
                val res = resolveAudioStreamUrl(song)
                if (myToken != loadToken || _playerState.value.currentSong?.id != song.id) {
                    return@launch
                }
                res.getOrElse { err ->
                    bufferingTimeoutJob?.cancel()
                    onStreamFailure(song)
                    _playerState.update {
                        it.copy(
                            isBuffering = false,
                            isPlaying = false,
                            errorMessage = err.message ?: "Gagal memuat stream \"${song.title}\"."
                        )
                    }
                    pushNotificationUpdate(promoteForeground = false)
                    return@launch
                }
            }

            if (!isValidPlayableUri(resolvedUri) || isYouTubeWatchUrl(resolvedUri)) {
                bufferingTimeoutJob?.cancel()
                onStreamFailure(song)
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "URL stream audio untuk \"${song.title}\" tidak valid."
                    )
                }
                pushNotificationUpdate(promoteForeground = false)
                return@launch
            }

            val playSessionToken = "play_${myToken}_${song.id}"
            if (autoPlay && playDeduplicator.shouldCountPlay(playSessionToken, song.id)) {
                onQualifiedPlay(song)
            }

            withPlayer { exo ->
                if (myToken != loadToken) return@withPlayer
                exo.stop()
                exo.setMediaItem(song.toMediaItem(resolvedUri), startPositionMs)
                exo.prepare()
                if (autoPlay) exo.play() else exo.pause()
            }
        }
    }

    private fun ensureForegroundServiceStarted() {
        runCatching {
            ContextCompat.startForegroundService(
                context,
                Intent(context, SoreviaPlaybackService::class.java)
            )
        }
    }

    private fun pushNotificationUpdate(promoteForeground: Boolean) {
        val state = _playerState.value
        val song = state.currentSong ?: return
        serviceBinder?.updateNowPlaying(
            title = song.title,
            artist = song.artistName,
            album = song.albumTitle,
            coverUrl = song.coverUrl,
            durationMs = state.durationMs,
            positionMs = state.positionMs,
            isPlaying = state.isPlaying,
            isBuffering = state.isBuffering,
            promoteForeground = promoteForeground
        )
    }

    private fun startBufferingTimeout(timeoutMs: Long = 12_000L) {
        bufferingTimeoutJob?.cancel()
        bufferingTimeoutJob = scope.launch {
            delay(timeoutMs)
            val state = _playerState.value
            if (state.isBuffering && !state.isPlaying) {
                streamResolveJob?.cancel()
                player?.pause()
                state.currentSong?.let { onStreamFailure(it) }
                _playerState.update {
                    it.copy(
                        isBuffering = false,
                        isPlaying = false,
                        errorMessage = "Waktu muat audio habis. Periksa koneksi atau berkas sumber."
                    )
                }
                pushNotificationUpdate(promoteForeground = false)
            }
        }
    }

    private fun withPlayer(block: (ExoPlayer) -> Unit) {
        val activePlayer = player
        if (activePlayer != null) {
            block(activePlayer)
        } else {
            pendingAction = block
            connectToService()
        }
    }

    private fun syncStateFromPlayer(exo: ExoPlayer) {
        val livePos = exo.currentPosition.coerceAtLeast(0L)
        _playerState.update {
            it.copy(
                isPlaying = exo.isPlaying,
                positionMs = if (exo.mediaItemCount > 0) livePos else it.positionMs,
                durationMs = exo.duration.takeIf { d -> d > 0 } ?: it.currentSong?.durationMs ?: it.durationMs
            )
        }
        if (exo.isPlaying) startProgressLoop()
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val exo = player ?: break
                if (!exo.isPlaying) break
                val nextPos = exo.currentPosition.coerceAtLeast(0L)
                val nextDur = exo.duration.takeIf { d -> d > 0 }
                    ?: _playerState.value.currentSong?.durationMs
                    ?: _playerState.value.durationMs
                if (nextPos != _playerState.value.positionMs || nextDur != _playerState.value.durationMs) {
                    _playerState.update {
                        it.copy(
                            positionMs = nextPos,
                            durationMs = nextDur
                        )
                    }
                }
                delay(250L)
            }
        }
    }

    private fun Song.toMediaItem(resolvedAudioUrl: String = audioUrl): MediaItem {
        val metaBuilder = MediaMetadata.Builder()
            .setTitle(title)
            .setArtist(artistName)
            .setAlbumTitle(albumTitle)
        if (!coverUrl.isNullOrBlank()) {
            runCatching { Uri.parse(coverUrl) }.getOrNull()?.let { uri ->
                metaBuilder.setArtworkUri(uri)
            }
        }
        return MediaItem.Builder()
            .setMediaId(id)
            .setUri(Uri.parse(resolvedAudioUrl))
            .setMediaMetadata(metaBuilder.build())
            .build()
    }
}
