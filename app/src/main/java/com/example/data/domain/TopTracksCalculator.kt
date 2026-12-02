package com.example.data.domain

import com.example.data.local.TrackPlayStatEntity
import com.example.data.model.Song
import com.example.data.model.TopTrackEntry

/**
 * Prevents double-counting play counts on pause/resume, seek, buffering retries,
 * or duplicate events emitted for the same playback session token.
 */
class PlayCountSessionDeduplicator(
    private val minRepeatSameSongCooldownMs: Long = 2_000L
) {
    private var lastCountedSessionToken: String? = null
    private var lastCountedSongId: String? = null
    private var lastCountedAtMs: Long = 0L

    @Synchronized
    fun shouldCountPlay(
        playbackSessionToken: String,
        songId: String,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (playbackSessionToken.isBlank() || songId.isBlank()) return false
        if (playbackSessionToken == lastCountedSessionToken) return false
        if (songId == lastCountedSongId && (nowMs - lastCountedAtMs) in 0L until minRepeatSameSongCooldownMs) {
            return false
        }
        lastCountedSessionToken = playbackSessionToken
        lastCountedSongId = songId
        lastCountedAtMs = nowMs
        return true
    }

    @Synchronized
    fun reset() {
        lastCountedSessionToken = null
        lastCountedSongId = null
        lastCountedAtMs = 0L
    }
}

object TopTracksCalculator {
    const val MAX_TOP_TRACKS = 50

    fun computeTop50(
        stats: List<TrackPlayStatEntity>,
        songMap: Map<String, Song>
    ): List<TopTrackEntry> {
        return stats.asSequence()
            .filter { it.playCount > 0 }
            .mapNotNull { stat ->
                val song = songMap[stat.songId] ?: return@mapNotNull null
                Triple(stat, song, stat.playCount)
            }
            .sortedWith(
                compareByDescending<Triple<TrackPlayStatEntity, Song, Int>> { it.third }
                    .thenByDescending { it.first.lastPlayedAt }
                    .thenBy { it.second.title.lowercase() }
            )
            .take(MAX_TOP_TRACKS)
            .mapIndexed { index, (stat, song, count) ->
                TopTrackEntry(
                    rank = index + 1,
                    song = song,
                    playCount = count,
                    lastPlayedAt = stat.lastPlayedAt
                )
            }
            .toList()
    }
}
