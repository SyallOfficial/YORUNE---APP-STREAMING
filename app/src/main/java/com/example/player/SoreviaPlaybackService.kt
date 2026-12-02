package com.example.player

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.drawable.Icon
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.os.SystemClock
import android.util.LruCache
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.exoplayer.ExoPlayer
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * Native foreground media playback service owning the single global ExoPlayer instance,
 * platform MediaSession (lock-screen + AVRCP/headset controls), cached artwork loader,
 * and dynamic AUDIO_BECOMING_NOISY disconnect handling.
 */
class SoreviaPlaybackService : Service() {

    interface TransportCallback {
        fun onPlayRequested()
        fun onPauseRequested()
        fun onPlayPauseRequested()
        fun onNextRequested()
        fun onPreviousRequested()
        fun onSeekRequested(positionMs: Long)
        fun onStopRequested()
        fun onBecomingNoisy()
    }

    inner class LocalBinder : Binder() {
        fun getPlayer(): ExoPlayer = exoPlayer

        fun setTransportCallback(callback: TransportCallback?) {
            transportCallback = callback
        }

        fun updateNowPlaying(
            title: String,
            artist: String,
            album: String,
            coverUrl: String?,
            durationMs: Long,
            positionMs: Long,
            isPlaying: Boolean,
            isBuffering: Boolean,
            promoteForeground: Boolean
        ) {
            currentTitle = title.ifBlank { "SOREVIA" }
            currentArtist = artist.ifBlank { "Pemutar Musik" }
            currentAlbum = album.ifBlank { "SOREVIA" }
            currentDurationMs = durationMs.coerceAtLeast(0L)
            currentPositionMs = positionMs.coerceAtLeast(0L)
            currentIsPlaying = isPlaying
            currentIsBuffering = isBuffering

            val normalizedCover = coverUrl?.trim()?.takeIf { it.isNotBlank() }
            if (normalizedCover != currentCoverUrl) {
                currentCoverUrl = normalizedCover
                resolveArtworkAsync(normalizedCover)
            }

            updatePlatformMediaSession()
            val notification = buildPlaybackNotification()
            if (promoteForeground || !isForegroundActive) {
                promoteToForeground(notification)
            } else {
                notifyIfPermitted(notification)
            }
        }

        fun demoteForeground() {
            artworkJob?.cancel()
            currentCoverUrl = null
            currentArtworkBitmap = null
            currentIsPlaying = false
            currentIsBuffering = false
            updatePlatformMediaSession()
            if (isForegroundActive) {
                ServiceCompat.stopForeground(
                    this@SoreviaPlaybackService,
                    ServiceCompat.STOP_FOREGROUND_REMOVE
                )
                isForegroundActive = false
            }
        }
    }

    private val binder = LocalBinder()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val artworkClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val artworkCache = LruCache<String, Bitmap>(12)

    private lateinit var exoPlayer: ExoPlayer
    private var mediaSession: MediaSession? = null
    private var transportCallback: TransportCallback? = null
    private var noisyReceiverRegistered = false
    private var artworkJob: Job? = null
    private var fallbackArtworkBitmap: Bitmap? = null

    private var isForegroundActive = false
    private var currentTitle = "SOREVIA"
    private var currentArtist = "Siap Memutar"
    private var currentAlbum = "SOREVIA"
    private var currentCoverUrl: String? = null
    private var currentArtworkBitmap: Bitmap? = null
    private var currentDurationMs = 0L
    private var currentPositionMs = 0L
    private var currentIsPlaying = false
    private var currentIsBuffering = false

    private val becomingNoisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) {
                if (::exoPlayer.isInitialized && (exoPlayer.isPlaying || exoPlayer.playWhenReady)) {
                    exoPlayer.pause()
                }
                currentIsPlaying = false
                currentIsBuffering = false
                transportCallback?.onBecomingNoisy()
                updatePlatformMediaSession()
                notifyIfPermitted(buildPlaybackNotification())
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannelIfNeeded()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        registerBecomingNoisyReceiver()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityIntent = PendingIntent.getActivity(
            this,
            1001,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaSession = MediaSession(this, "SoreviaMediaSession").apply {
            @Suppress("DEPRECATION")
            setFlags(
                MediaSession.FLAG_HANDLES_MEDIA_BUTTONS or
                    MediaSession.FLAG_HANDLES_TRANSPORT_CONTROLS
            )
            setSessionActivity(sessionActivityIntent)
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    transportCallback?.onPlayRequested()
                }

                override fun onPause() {
                    transportCallback?.onPauseRequested()
                }

                override fun onSkipToNext() {
                    transportCallback?.onNextRequested()
                }

                override fun onSkipToPrevious() {
                    transportCallback?.onPreviousRequested()
                }

                override fun onSeekTo(pos: Long) {
                    transportCallback?.onSeekRequested(pos)
                }

                override fun onStop() {
                    transportCallback?.onStopRequested()
                }
            })
            isActive = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_PLAY -> transportCallback?.onPlayRequested()
            ACTION_PAUSE -> transportCallback?.onPauseRequested()
            ACTION_PLAY_PAUSE -> transportCallback?.onPlayPauseRequested()
            ACTION_NEXT -> transportCallback?.onNextRequested()
            ACTION_PREVIOUS -> transportCallback?.onPreviousRequested()
            ACTION_STOP -> {
                transportCallback?.onStopRequested()
                if (isForegroundActive) {
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    isForegroundActive = false
                }
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                // Satisfy startForegroundService() contract immediately when promoted.
                promoteToForeground(buildPlaybackNotification())
            }
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder = binder

    override fun onTaskRemoved(rootIntent: Intent?) {
        if (!::exoPlayer.isInitialized || !exoPlayer.playWhenReady || exoPlayer.mediaItemCount == 0) {
            if (isForegroundActive) {
                ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                isForegroundActive = false
            }
            stopSelf()
        }
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        artworkJob?.cancel()
        serviceScope.cancel()
        unregisterBecomingNoisyReceiver()
        transportCallback = null
        mediaSession?.run {
            isActive = false
            release()
        }
        mediaSession = null
        if (::exoPlayer.isInitialized) {
            exoPlayer.release()
        }
        artworkCache.evictAll()
        fallbackArtworkBitmap?.recycle()
        fallbackArtworkBitmap = null
        isForegroundActive = false
        super.onDestroy()
    }

    private fun registerBecomingNoisyReceiver() {
        if (noisyReceiverRegistered) return
        val filter = IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
        runCatching {
            ContextCompat.registerReceiver(
                this,
                becomingNoisyReceiver,
                filter,
                ContextCompat.RECEIVER_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    private fun unregisterBecomingNoisyReceiver() {
        if (!noisyReceiverRegistered) return
        runCatching { unregisterReceiver(becomingNoisyReceiver) }
        noisyReceiverRegistered = false
    }

    private fun resolveArtworkAsync(coverUrl: String?) {
        artworkJob?.cancel()
        if (coverUrl.isNullOrBlank()) {
            currentArtworkBitmap = null
            return
        }
        val cached = artworkCache.get(coverUrl)
        if (cached != null && !cached.isRecycled) {
            currentArtworkBitmap = cached
            return
        }
        currentArtworkBitmap = null
        artworkJob = serviceScope.launch {
            val loaded = loadScaledArtworkBitmap(coverUrl)
            if (loaded != null && coverUrl == currentCoverUrl) {
                artworkCache.put(coverUrl, loaded)
                currentArtworkBitmap = loaded
                updatePlatformMediaSession()
                notifyIfPermitted(buildPlaybackNotification())
            }
        }
    }

    private suspend fun loadScaledArtworkBitmap(url: String): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val bytes = when {
                url.startsWith("http://") || url.startsWith("https://") -> {
                    val req = Request.Builder().url(url).get().build()
                    artworkClient.newCall(req).execute().use { resp ->
                        if (!resp.isSuccessful) return@runCatching null
                        resp.body?.bytes()
                    }
                }
                url.startsWith("content://") || url.startsWith("file://") -> {
                    contentResolver.openInputStream(Uri.parse(url))?.use { it.readBytes() }
                }
                else -> null
            } ?: return@withContext null

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > 512) {
                sampleSize *= 2
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
        }.getOrNull()
    }

    private fun getOrCreateFallbackArtwork(): Bitmap {
        fallbackArtworkBitmap?.takeIf { !it.isRecycled }?.let { return it }
        val size = 256
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#0A0A0A"))

        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, 255, 255, 255)
            style = Paint.Style.STROKE
            strokeWidth = 4f
        }
        canvas.drawRoundRect(RectF(8f, 8f, size - 8f, size - 8f), 40f, 40f, borderPaint)

        val ringPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = 10f
        }
        canvas.drawCircle(size / 2f, size / 2f, 54f, ringPaint)

        val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(size / 2f, size / 2f, 16f, dotPaint)

        fallbackArtworkBitmap = bmp
        return bmp
    }

    private fun promoteToForeground(notification: Notification) {
        val foregroundType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, foregroundType)
        isForegroundActive = true
    }

    private fun notifyIfPermitted(notification: Notification) {
        val canNotify = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        if (!canNotify) return
        val manager = getSystemService(NotificationManager::class.java)
        manager?.notify(NOTIFICATION_ID, notification)
    }

    private fun updatePlatformMediaSession() {
        val session = mediaSession ?: return
        val artwork = currentArtworkBitmap?.takeIf { !it.isRecycled } ?: getOrCreateFallbackArtwork()
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, currentArtist)
            .putString(MediaMetadata.METADATA_KEY_ALBUM, currentAlbum)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, currentDurationMs)
            .putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, artwork)
            .build()
        session.setMetadata(metadata)

        val stateCode = when {
            currentIsBuffering -> PlaybackState.STATE_BUFFERING
            currentIsPlaying -> PlaybackState.STATE_PLAYING
            ::exoPlayer.isInitialized && exoPlayer.mediaItemCount > 0 -> PlaybackState.STATE_PAUSED
            else -> PlaybackState.STATE_STOPPED
        }
        val playbackState = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_STOP
            )
            .setState(
                stateCode,
                currentPositionMs,
                if (currentIsPlaying) 1f else 0f,
                SystemClock.elapsedRealtime()
            )
            .build()
        session.setPlaybackState(playbackState)
    }

    private fun buildPlaybackNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            1001,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_prev),
            "Sebelumnya",
            actionPendingIntent(ACTION_PREVIOUS, 2001)
        ).build()

        val playPauseAction = Notification.Action.Builder(
            Icon.createWithResource(
                this,
                if (currentIsPlaying) R.drawable.ic_notif_pause else R.drawable.ic_notif_play
            ),
            if (currentIsPlaying) "Jeda" else "Putar",
            actionPendingIntent(ACTION_PLAY_PAUSE, 2002)
        ).build()

        val nextAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_notif_next),
            "Berikutnya",
            actionPendingIntent(ACTION_NEXT, 2003)
        ).build()

        val stopAction = Notification.Action.Builder(
            Icon.createWithResource(this, R.drawable.ic_sorevia_notification),
            "Hentikan",
            actionPendingIntent(ACTION_STOP, 2004)
        ).build()

        val style = Notification.MediaStyle()
            .setShowActionsInCompactView(0, 1, 2)
        mediaSession?.sessionToken?.let { token ->
            style.setMediaSession(token)
        }

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val largeArt = currentArtworkBitmap?.takeIf { !it.isRecycled } ?: getOrCreateFallbackArtwork()

        return builder
            .setSmallIcon(R.drawable.ic_sorevia_notification)
            .setLargeIcon(largeArt)
            .setContentTitle(currentTitle)
            .setContentText(currentArtist)
            .setSubText(currentAlbum)
            .setContentIntent(contentIntent)
            .setDeleteIntent(actionPendingIntent(ACTION_STOP, 2005))
            .setOngoing(currentIsPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(prevAction)
            .addAction(playPauseAction)
            .addAction(nextAction)
            .addAction(stopAction)
            .setStyle(style)
            .build()
    }

    private fun actionPendingIntent(action: String, requestCode: Int): PendingIntent {
        val intent = Intent(this, SoreviaPlaybackService::class.java).setAction(action)
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun createNotificationChannelIfNeeded() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            "Pemutaran Musik SOREVIA",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Kontrol pemutaran musik latar belakang SOREVIA"
            setShowBadge(false)
            setSound(null, null)
            enableVibration(false)
        }
        manager.createNotificationChannel(channel)
    }

    companion object {
        private const val CHANNEL_ID = "sorevia_playback_channel"
        private const val NOTIFICATION_ID = 1001
        const val ACTION_PLAY = "id.sorevia.music.ACTION_PLAY"
        const val ACTION_PAUSE = "id.sorevia.music.ACTION_PAUSE"
        const val ACTION_PLAY_PAUSE = "id.sorevia.music.ACTION_PLAY_PAUSE"
        const val ACTION_NEXT = "id.sorevia.music.ACTION_NEXT"
        const val ACTION_PREVIOUS = "id.sorevia.music.ACTION_PREVIOUS"
        const val ACTION_STOP = "id.sorevia.music.ACTION_STOP"
    }
}
