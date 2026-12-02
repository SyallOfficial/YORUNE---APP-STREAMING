package com.example.data.domain

import com.example.data.model.ListeningRoom
import com.example.data.model.RoomPlaybackStatus
import java.util.Calendar
import java.util.GregorianCalendar
import java.util.Locale
import java.util.TimeZone
import kotlin.math.abs

object RoomCodeValidator {
    private val CODE_REGEX = Regex("^[A-Z0-9]{6}$")
    private val ALLOWED_CHARS = Regex("[^A-Z0-9]")

    fun normalizeInput(raw: String): String {
        return raw.uppercase(Locale.US)
            .replace(ALLOWED_CHARS, "")
            .take(6)
    }

    fun isValid(code: String): Boolean {
        return CODE_REGEX.matches(normalizeStrict(code))
    }

    fun normalizeStrict(raw: String): String {
        return raw.trim().uppercase(Locale.US)
    }
}

object RoomIsoTimestampParser {
    private val ISO_REGEX = Regex(
        """^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2}):(\d{2})(?:\.(\d+))?(Z|[+-]\d{2}:?\d{2})?$"""
    )

    fun parseToEpochMs(raw: String?): Long? {
        val text = raw?.trim()?.takeIf { it.isNotBlank() && !it.equals("null", ignoreCase = true) }
            ?: return null
        val match = ISO_REGEX.matchEntire(text) ?: return null
        val year = match.groupValues[1].toIntOrNull() ?: return null
        val month = match.groupValues[2].toIntOrNull() ?: return null
        val day = match.groupValues[3].toIntOrNull() ?: return null
        val hour = match.groupValues[4].toIntOrNull() ?: return null
        val minute = match.groupValues[5].toIntOrNull() ?: return null
        val second = match.groupValues[6].toIntOrNull() ?: return null
        val fracRaw = match.groupValues[7]
        val millis = if (fracRaw.isBlank()) {
            0
        } else {
            fracRaw.padEnd(3, '0').take(3).toIntOrNull() ?: 0
        }

        val tzRaw = match.groupValues[8]
        val offsetMinutes = when {
            tzRaw.isBlank() || tzRaw.equals("Z", ignoreCase = true) -> 0
            else -> {
                val sign = if (tzRaw.startsWith("-")) -1 else 1
                val digits = tzRaw.substring(1).replace(":", "")
                val offH = digits.take(2).toIntOrNull() ?: 0
                val offM = digits.drop(2).take(2).toIntOrNull() ?: 0
                sign * (offH * 60 + offM)
            }
        }

        val cal = GregorianCalendar(TimeZone.getTimeZone("UTC"), Locale.US).apply {
            isLenient = false
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, millis)
        }
        return runCatching {
            cal.timeInMillis - (offsetMinutes * 60_000L)
        }.getOrNull()
    }
}

class ServerClockEstimator {
    @Volatile
    private var offsetMs: Long = 0L

    @Volatile
    private var hasMeasurement: Boolean = false

    fun recordServerTime(
        serverEpochMs: Long,
        clientReceiveEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val sample = serverEpochMs - clientReceiveEpochMs
        offsetMs = if (!hasMeasurement) {
            hasMeasurement = true
            sample
        } else {
            // Smooth small jitter, snap immediately if clock skew is significant
            if (abs(sample - offsetMs) > 2_000L) {
                sample
            } else {
                ((offsetMs * 3L) + sample) / 4L
            }
        }
        return offsetMs
    }

    fun recordServerIso(
        serverIso: String?,
        clientReceiveEpochMs: Long = System.currentTimeMillis()
    ): Long {
        val parsed = RoomIsoTimestampParser.parseToEpochMs(serverIso) ?: return offsetMs
        return recordServerTime(parsed, clientReceiveEpochMs)
    }

    fun currentOffsetMs(): Long = offsetMs

    fun estimatedServerNowMs(clientNowMs: Long = System.currentTimeMillis()): Long {
        return clientNowMs + offsetMs
    }

    fun reset() {
        offsetMs = 0L
        hasMeasurement = false
    }
}

object RoomDurationFormatter {
    fun elapsedMillis(
        startedAtEpochMs: Long,
        closedAtEpochMs: Long?,
        serverNowEpochMs: Long
    ): Long {
        if (startedAtEpochMs <= 0L) return 0L
        val endMs = closedAtEpochMs?.takeIf { it > 0L } ?: serverNowEpochMs
        return (endMs - startedAtEpochMs).coerceAtLeast(0L)
    }

    fun formatElapsed(
        startedAtEpochMs: Long,
        closedAtEpochMs: Long?,
        serverNowEpochMs: Long
    ): String {
        return formatMillis(elapsedMillis(startedAtEpochMs, closedAtEpochMs, serverNowEpochMs))
    }

    fun formatMillis(elapsedMs: Long): String {
        val totalSeconds = (elapsedMs.coerceAtLeast(0L)) / 1000L
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return if (hours > 0L) {
            String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
        } else {
            String.format(Locale.US, "%02d:%02d", minutes, seconds)
        }
    }

    fun formatChatTime(createdAtEpochMs: Long): String {
        if (createdAtEpochMs <= 0L) return ""
        val cal = Calendar.getInstance(Locale("id", "ID")).apply {
            timeInMillis = createdAtEpochMs
        }
        return String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }
}

object PlaybackSyncReconciler {
    const val DEFAULT_DRIFT_TOLERANCE_MS = 1_800L

    sealed class SyncAction {
        data object IgnoreStaleEvent : SyncAction()
        data object RoomClosedStop : SyncAction()
        data class LoadTrack(
            val trackId: String,
            val targetPositionMs: Long,
            val shouldPlay: Boolean
        ) : SyncAction()
        data class AdjustPlayback(
            val targetPositionMs: Long?,
            val desiredPlayState: Boolean?
        ) : SyncAction()
    }

    fun computeExpectedPositionMs(
        room: ListeningRoom,
        serverNowEpochMs: Long
    ): Long {
        val base = room.playbackPositionMs.coerceAtLeast(0L)
        val raw = if (
            room.playbackStatus == RoomPlaybackStatus.PLAYING &&
            room.playbackStartedAtEpochMs != null &&
            room.playbackStartedAtEpochMs > 0L
        ) {
            val elapsed = (serverNowEpochMs - room.playbackStartedAtEpochMs).coerceAtLeast(0L)
            base + elapsed
        } else {
            base
        }
        val duration = room.currentTrack?.durationMs ?: 0L
        return if (duration > 0L) raw.coerceIn(0L, duration) else raw.coerceAtLeast(0L)
    }

    fun decideListenerSyncAction(
        room: ListeningRoom,
        lastAppliedUpdatedAtMs: Long,
        currentLocalTrackId: String?,
        currentLocalIsPlaying: Boolean,
        currentLocalPositionMs: Long,
        serverNowEpochMs: Long,
        driftToleranceMs: Long = DEFAULT_DRIFT_TOLERANCE_MS
    ): SyncAction {
        if (room.updatedAtEpochMs > 0L && room.updatedAtEpochMs < lastAppliedUpdatedAtMs) {
            return SyncAction.IgnoreStaleEvent
        }
        if (room.isClosedOrExpired || room.playbackStatus == RoomPlaybackStatus.STOPPED) {
            return SyncAction.RoomClosedStop
        }
        val remoteTrack = room.currentTrack ?: return SyncAction.AdjustPlayback(
            targetPositionMs = null,
            desiredPlayState = false
        )
        val expectedPos = computeExpectedPositionMs(room, serverNowEpochMs)
        val shouldPlay = room.playbackStatus == RoomPlaybackStatus.PLAYING

        if (currentLocalTrackId != remoteTrack.id) {
            return SyncAction.LoadTrack(
                trackId = remoteTrack.id,
                targetPositionMs = expectedPos,
                shouldPlay = shouldPlay
            )
        }

        val drift = abs(currentLocalPositionMs - expectedPos)
        val seekTarget = if (drift > driftToleranceMs) expectedPos else null
        val playChange = if (currentLocalIsPlaying != shouldPlay) shouldPlay else null
        return SyncAction.AdjustPlayback(
            targetPositionMs = seekTarget,
            desiredPlayState = playChange
        )
    }
}

object ChatMessageSanitizer {
    const val MAX_MESSAGE_LENGTH = 500
    private val CONTROL_CHARS = Regex("[\\x00-\\x08\\x0B\\x0C\\x0E-\\x1F\\x7F]")
    private val SCRIPT_TAG = Regex("</?script[^>]*>", RegexOption.IGNORE_CASE)
    private val HTML_TAG = Regex("</?[a-zA-Z][^>]*>")

    sealed class ValidationResult {
        data class Valid(val cleaned: String) : ValidationResult()
        data class Invalid(val reason: String) : ValidationResult()
    }

    fun sanitizeInput(raw: String): String {
        val noControl = raw.replace(CONTROL_CHARS, "")
        // Strip script/html tags cleanly so rendered plain-text never displays raw script injection tags
        return noControl
            .replace(SCRIPT_TAG, "")
            .replace(HTML_TAG, "")
            .trim()
    }

    fun validateForSend(raw: String): ValidationResult {
        val cleaned = sanitizeInput(raw)
        if (cleaned.isEmpty()) {
            return ValidationResult.Invalid("Pesan tidak boleh kosong.")
        }
        if (cleaned.length > MAX_MESSAGE_LENGTH) {
            return ValidationResult.Invalid("Pesan maksimal $MAX_MESSAGE_LENGTH karakter.")
        }
        return ValidationResult.Valid(cleaned)
    }
}

class ClientChatRateLimiter(
    private val minIntervalMs: Long = 450L,
    private val windowMs: Long = 10_000L,
    private val maxMessagesPerWindow: Int = 8
) {
    private val recentTimestamps = ArrayDeque<Long>()

    fun canSend(nowMs: Long = System.currentTimeMillis()): Boolean {
        pruneOld(nowMs)
        val last = recentTimestamps.lastOrNull()
        if (last != null && (nowMs - last) < minIntervalMs) return false
        return recentTimestamps.size < maxMessagesPerWindow
    }

    fun recordSent(nowMs: Long = System.currentTimeMillis()) {
        pruneOld(nowMs)
        recentTimestamps.addLast(nowMs)
    }

    fun reset() {
        recentTimestamps.clear()
    }

    private fun pruneOld(nowMs: Long) {
        val cutoff = nowMs - windowMs
        while (recentTimestamps.isNotEmpty() && recentTimestamps.first() < cutoff) {
            recentTimestamps.removeFirst()
        }
    }
}
