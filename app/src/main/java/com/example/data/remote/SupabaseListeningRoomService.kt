package com.example.data.remote

import com.example.data.domain.ChatMessageSanitizer
import com.example.data.domain.RoomCodeValidator
import com.example.data.domain.RoomIsoTimestampParser
import com.example.data.model.ListeningRoom
import com.example.data.model.MusicSourceType
import com.example.data.model.RoomChatMessage
import com.example.data.model.RoomMember
import com.example.data.model.RoomPlaybackStatus
import com.example.data.model.RoomQueueItem
import com.example.data.model.RoomRole
import com.example.data.model.RoomStatus
import com.example.data.model.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit

data class RoomJoinResult(
    val room: ListeningRoom,
    val member: RoomMember,
    val serverNowEpochMs: Long?
)

data class RoomSnapshotResult(
    val room: ListeningRoom,
    val members: List<RoomMember>,
    val queue: List<RoomQueueItem>,
    val serverNowEpochMs: Long?
)

data class RoomPlaybackUpdateResult(
    val room: ListeningRoom,
    val serverNowEpochMs: Long?
)

data class RoomMessagesPage(
    val messages: List<RoomChatMessage>,
    val hasMore: Boolean
)

data class RoomMessageSendResult(
    val message: RoomChatMessage,
    val serverNowEpochMs: Long?
)

data class RoomLeaveResult(
    val roomClosed: Boolean,
    val closedRoom: ListeningRoom?,
    val serverNowEpochMs: Long?
)

class SupabaseListeningRoomService(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build(),
    private val baseUrlProvider: () -> String = { SupabaseConfig.baseUrl },
    private val anonKeyProvider: () -> String = { SupabaseConfig.anonKey },
    private val isConfiguredProvider: () -> Boolean = { SupabaseConfig.isConfigured }
) {
    private val jsonType = "application/json; charset=utf-8".toMediaType()

    suspend fun createRoom(
        roomName: String,
        initialTrack: Song?,
        initialPositionMs: Long,
        accessToken: String
    ): Result<RoomJoinResult> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Masuk dengan akun Sorevia untuk membuat room."))
        }
        val cleanName = roomName.trim()
        if (cleanName.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Nama room tidak boleh kosong."))
        }

        val shareableTrack = initialTrack?.takeIf { !it.isLocal }
        val payload = JSONObject().apply {
            put("p_room_name", cleanName.take(80))
            if (shareableTrack != null) {
                put("p_current_track_id", shareableTrack.id)
                put("p_current_track_metadata", songToMetadataJson(shareableTrack))
                put("p_playback_position", initialPositionMs.coerceAtLeast(0L))
            } else {
                put("p_current_track_id", JSONObject.NULL)
                put("p_current_track_metadata", JSONObject.NULL)
                put("p_playback_position", 0L)
            }
        }
        executeRpc("create_listening_room", payload, accessToken).mapCatching { raw ->
            parseRoomJoinResult(JSONObject(raw))
                ?: throw IllegalStateException("Respons pembuatan room tidak lengkap.")
        }
    }

    suspend fun joinRoom(
        roomCode: String,
        accessToken: String
    ): Result<RoomJoinResult> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Masuk dengan akun Sorevia untuk bergabung ke room."))
        }
        val normalized = RoomCodeValidator.normalizeStrict(roomCode)
        if (!RoomCodeValidator.isValid(normalized)) {
            return@withContext Result.failure(IllegalArgumentException("Kode room harus terdiri dari 6 karakter huruf atau angka."))
        }
        val payload = JSONObject().apply {
            put("p_room_code", normalized)
        }
        executeRpc("join_listening_room", payload, accessToken).mapCatching { raw ->
            parseRoomJoinResult(JSONObject(raw))
                ?: throw IllegalStateException("Respons bergabung room tidak lengkap.")
        }
    }

    suspend fun getRoomSnapshot(
        roomId: String,
        accessToken: String
    ): Result<RoomSnapshotResult> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sesi akun diperlukan."))
        }
        val payload = JSONObject().apply { put("p_room_id", roomId) }
        executeRpc("get_room_snapshot", payload, accessToken).mapCatching { raw ->
            val obj = JSONObject(raw)
            val room = parseRoomJson(obj.optJSONObject("room"))
                ?: throw IllegalStateException("Data room tidak ditemukan.")
            val membersArr = obj.optJSONArray("members") ?: JSONArray()
            val queueArr = obj.optJSONArray("queue") ?: JSONArray()
            val members = buildList {
                for (i in 0 until membersArr.length()) {
                    parseMemberJson(membersArr.optJSONObject(i))?.let { add(it) }
                }
            }
            val queue = buildList {
                for (i in 0 until queueArr.length()) {
                    parseQueueItemJson(queueArr.optJSONObject(i))?.let { add(it) }
                }
            }.sortedBy { it.position }
            val serverNow = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("server_now"))
            RoomSnapshotResult(
                room = room,
                members = members,
                queue = queue,
                serverNowEpochMs = serverNow
            )
        }
    }

    suspend fun updateRoomPlayback(
        roomId: String,
        track: Song?,
        playbackStatus: RoomPlaybackStatus,
        positionMs: Long,
        accessToken: String
    ): Result<RoomPlaybackUpdateResult> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sesi akun diperlukan."))
        }
        val payload = JSONObject().apply {
            put("p_room_id", roomId)
            if (track != null) {
                put("p_current_track_id", track.id)
                put("p_current_track_metadata", songToMetadataJson(track))
            } else {
                put("p_current_track_id", JSONObject.NULL)
                put("p_current_track_metadata", JSONObject.NULL)
            }
            put("p_playback_status", playbackStatus.wireValue)
            put("p_playback_position", positionMs.coerceAtLeast(0L))
        }
        executeRpc("update_room_playback", payload, accessToken).mapCatching { raw ->
            val obj = JSONObject(raw)
            val room = parseRoomJson(obj.optJSONObject("room"))
                ?: throw IllegalStateException("Gagal membaca status playback room.")
            val serverNow = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("server_now"))
            RoomPlaybackUpdateResult(room = room, serverNowEpochMs = serverNow)
        }
    }

    suspend fun manageRoomQueue(
        roomId: String,
        action: String,
        queueItemId: String? = null,
        song: Song? = null,
        fromPosition: Int? = null,
        toPosition: Int? = null,
        accessToken: String
    ): Result<Long?> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sesi akun diperlukan."))
        }
        val payload = JSONObject().apply {
            put("p_room_id", roomId)
            put("p_action", action)
            put("p_queue_item_id", queueItemId ?: JSONObject.NULL)
            if (song != null) {
                put("p_track_id", song.id)
                put("p_track_metadata", songToMetadataJson(song))
            } else {
                put("p_track_id", JSONObject.NULL)
                put("p_track_metadata", JSONObject.NULL)
            }
            put("p_from_position", fromPosition ?: JSONObject.NULL)
            put("p_to_position", toPosition ?: JSONObject.NULL)
        }
        executeRpc("manage_room_queue", payload, accessToken).map { raw ->
            val obj = runCatching { JSONObject(raw) }.getOrNull()
            RoomIsoTimestampParser.parseToEpochMs(obj?.optCleanString("server_now"))
        }
    }

    suspend fun fetchRoomMessages(
        roomId: String,
        accessToken: String,
        limit: Int = 40,
        beforeCreatedAtIso: String? = null
    ): Result<RoomMessagesPage> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sesi akun diperlukan."))
        }
        val pageLimit = limit.coerceIn(10, 100) + 1
        val sb = StringBuilder()
            .append(baseUrlProvider().trimEnd('/'))
            .append("/rest/v1/room_messages?select=*")
            .append("&room_id=eq.").append(URLEncoder.encode(roomId, StandardCharsets.UTF_8.name()))
        if (!beforeCreatedAtIso.isNullOrBlank()) {
            sb.append("&created_at=lt.").append(URLEncoder.encode(beforeCreatedAtIso, StandardCharsets.UTF_8.name()))
        }
        sb.append("&order=created_at.desc,id.desc&limit=").append(pageLimit)

        val request = baseRequest(sb.toString(), accessToken).get().build()
        runCatching {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(parseSupabaseErrorMessage(raw, response.code))
                }
                val arr = JSONArray(raw)
                val parsedDesc = buildList {
                    for (i in 0 until arr.length()) {
                        parseMessageJson(arr.optJSONObject(i))?.let { add(it) }
                    }
                }
                val hasMore = parsedDesc.size > limit.coerceIn(10, 100)
                val sliced = parsedDesc.take(limit.coerceIn(10, 100)).reversed()
                RoomMessagesPage(messages = sliced, hasMore = hasMore)
            }
        }
    }

    suspend fun sendRoomMessage(
        roomId: String,
        rawMessage: String,
        accessToken: String
    ): Result<RoomMessageSendResult> = withContext(Dispatchers.IO) {
        if (!isConfiguredProvider() || accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sesi akun diperlukan."))
        }
        when (val validation = ChatMessageSanitizer.validateForSend(rawMessage)) {
            is ChatMessageSanitizer.ValidationResult.Invalid -> {
                return@withContext Result.failure(IllegalArgumentException(validation.reason))
            }
            is ChatMessageSanitizer.ValidationResult.Valid -> {
                val payload = JSONObject().apply {
                    put("p_room_id", roomId)
                    put("p_message", validation.cleaned)
                }
                executeRpc("send_room_message", payload, accessToken).mapCatching { raw ->
                    val obj = JSONObject(raw)
                    val msg = parseMessageJson(obj.optJSONObject("message"))
                        ?: throw IllegalStateException("Pesan gagal diproses.")
                    val serverNow = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("server_now"))
                    RoomMessageSendResult(message = msg, serverNowEpochMs = serverNow)
                }
            }
        }
    }

    suspend fun closeRoom(
        roomId: String,
        accessToken: String
    ): Result<ListeningRoom> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply { put("p_room_id", roomId) }
        executeRpc("close_listening_room", payload, accessToken).mapCatching { raw ->
            val obj = JSONObject(raw)
            parseRoomJson(obj.optJSONObject("room"))
                ?: throw IllegalStateException("Gagal menutup room.")
        }
    }

    suspend fun leaveRoom(
        roomId: String,
        accessToken: String
    ): Result<RoomLeaveResult> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply { put("p_room_id", roomId) }
        executeRpc("leave_listening_room", payload, accessToken).mapCatching { raw ->
            val obj = JSONObject(raw)
            RoomLeaveResult(
                roomClosed = obj.optBoolean("closed", false),
                closedRoom = parseRoomJson(obj.optJSONObject("room")),
                serverNowEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("server_now"))
            )
        }
    }

    suspend fun kickMember(
        roomId: String,
        targetUserId: String,
        accessToken: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply {
            put("p_room_id", roomId)
            put("p_target_user_id", targetUserId)
        }
        executeRpc("kick_room_member", payload, accessToken).map { }
    }

    suspend fun sendHeartbeat(
        roomId: String,
        accessToken: String
    ): Result<RoomPlaybackUpdateResult> = withContext(Dispatchers.IO) {
        val payload = JSONObject().apply { put("p_room_id", roomId) }
        executeRpc("heartbeat_room_member", payload, accessToken).mapCatching { raw ->
            val obj = JSONObject(raw)
            val room = parseRoomJson(obj.optJSONObject("room"))
                ?: throw IllegalStateException("Room tidak tersedia.")
            val serverNow = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("server_now"))
            RoomPlaybackUpdateResult(room = room, serverNowEpochMs = serverNow)
        }
    }

    private fun executeRpc(
        rpcName: String,
        payload: JSONObject,
        accessToken: String
    ): Result<String> {
        val base = baseUrlProvider().trimEnd('/')
        val request = baseRequest("$base/rest/v1/rpc/$rpcName", accessToken)
            .post(payload.toString().toRequestBody(jsonType))
            .build()
        return runCatching {
            client.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IllegalStateException(parseSupabaseErrorMessage(raw, response.code))
                }
                raw
            }
        }
    }

    private fun baseRequest(url: String, accessToken: String): Request.Builder {
        val anon = anonKeyProvider()
        return Request.Builder()
            .url(url)
            .addHeader("apikey", anon)
            .addHeader("Authorization", "Bearer $accessToken")
            .addHeader("Content-Type", "application/json")
    }

    companion object {
        fun songToMetadataJson(song: Song): JSONObject {
            return JSONObject().apply {
                put("id", song.id)
                put("title", song.title)
                put("artist_name", song.artistName)
                put("album_title", song.albumTitle)
                put("artist_id", song.artistId ?: "")
                put("album_id", song.albumId ?: "")
                put("genre", song.genre)
                put("mood", song.mood)
                put("duration_ms", song.durationMs)
                put("cover_url", song.coverUrl ?: "")
                put("audio_url", song.audioUrl)
                put("video_id", song.videoId ?: "")
                put("watch_url", song.watchUrl ?: "")
                put("source_type", song.sourceType.name)
            }
        }

        fun metadataJsonToSong(obj: JSONObject?, fallbackId: String? = null): Song? {
            if (obj == null) return null
            val id = obj.optCleanString("id").ifBlank { fallbackId.orEmpty() }
            if (id.isBlank()) return null
            val title = obj.optCleanString("title", "Lagu Sorevia")
            val artist = obj.optCleanString("artist_name", "Artis")
            val album = obj.optCleanString("album_title", "Single")
            val cover = obj.optCleanString("cover_url").ifBlank { null }
            val audio = obj.optCleanString("audio_url")
            val videoId = obj.optCleanString("video_id").ifBlank { null }
            val watchUrl = obj.optCleanString("watch_url").ifBlank { null }
            val resolvedAudio = when {
                audio.isNotBlank() -> audio
                !watchUrl.isNullOrBlank() -> watchUrl
                !videoId.isNullOrBlank() -> "https://www.youtube.com/watch?v=$videoId"
                else -> ""
            }
            if (resolvedAudio.isBlank()) return null
            val src = runCatching {
                MusicSourceType.valueOf(obj.optCleanString("source_type", MusicSourceType.STREAMING.name))
            }.getOrDefault(MusicSourceType.STREAMING)
            return Song(
                id = id,
                title = title,
                artistName = artist,
                albumTitle = album,
                artistId = obj.optCleanString("artist_id").ifBlank { null },
                albumId = obj.optCleanString("album_id").ifBlank { null },
                genre = obj.optCleanString("genre", "Pop"),
                mood = obj.optCleanString("mood", "Chill"),
                durationMs = obj.optLong("duration_ms", 0L).coerceAtLeast(0L),
                coverUrl = cover,
                audioUrl = resolvedAudio,
                videoId = videoId,
                watchUrl = watchUrl,
                sourceType = src
            )
        }

        fun parseRoomJoinResult(obj: JSONObject?): RoomJoinResult? {
            if (obj == null) return null
            val room = parseRoomJson(obj.optJSONObject("room")) ?: return null
            val member = parseMemberJson(obj.optJSONObject("member")) ?: return null
            val serverNow = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("server_now"))
            return RoomJoinResult(room = room, member = member, serverNowEpochMs = serverNow)
        }

        fun parseRoomJson(obj: JSONObject?): ListeningRoom? {
            if (obj == null) return null
            val id = obj.optCleanString("id")
            val code = obj.optCleanString("room_code")
            val name = obj.optCleanString("room_name")
            val hostId = obj.optCleanString("host_id")
            if (id.isBlank() || code.isBlank() || hostId.isBlank()) return null

            val trackObj = obj.optJSONObject("current_track_metadata")
            val trackId = obj.optCleanString("current_track_id").ifBlank { null }
            val currentTrack = metadataJsonToSong(trackObj, fallbackId = trackId)

            return ListeningRoom(
                id = id,
                roomCode = code,
                roomName = name.ifBlank { "Ruang Dengar Bersama" },
                hostId = hostId,
                status = RoomStatus.fromWire(obj.optCleanString("status")),
                currentTrack = currentTrack,
                playbackStatus = RoomPlaybackStatus.fromWire(obj.optCleanString("playback_status")),
                playbackPositionMs = obj.optLong("playback_position", 0L).coerceAtLeast(0L),
                playbackStartedAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("playback_started_at")),
                startedAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("started_at")) ?: 0L,
                closedAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("closed_at")),
                expiresAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("expires_at")) ?: 0L,
                updatedAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("updated_at")) ?: 0L
            )
        }

        fun parseMemberJson(obj: JSONObject?): RoomMember? {
            if (obj == null) return null
            val id = obj.optCleanString("id")
            val roomId = obj.optCleanString("room_id")
            val userId = obj.optCleanString("user_id")
            if (roomId.isBlank() || userId.isBlank()) return null
            return RoomMember(
                id = id.ifBlank { "${roomId}_$userId" },
                roomId = roomId,
                userId = userId,
                displayName = obj.optCleanString("display_name", "Pendengar Sorevia"),
                avatarUrl = obj.optCleanString("avatar_url").ifBlank { null },
                role = RoomRole.fromWire(obj.optCleanString("role")),
                joinedAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("joined_at")) ?: 0L,
                lastSeenAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("last_seen_at")) ?: 0L,
                isOnline = obj.optBoolean("is_online", true)
            )
        }

        fun parseQueueItemJson(obj: JSONObject?): RoomQueueItem? {
            if (obj == null) return null
            val id = obj.optCleanString("id")
            val roomId = obj.optCleanString("room_id")
            val trackId = obj.optCleanString("track_id")
            val song = metadataJsonToSong(obj.optJSONObject("track_metadata"), fallbackId = trackId)
                ?: return null
            if (id.isBlank() || roomId.isBlank()) return null
            return RoomQueueItem(
                id = id,
                roomId = roomId,
                song = song,
                position = obj.optInt("position", 0).coerceAtLeast(0),
                addedByUserId = obj.optCleanString("added_by"),
                createdAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("created_at")) ?: 0L
            )
        }

        fun parseMessageJson(obj: JSONObject?): RoomChatMessage? {
            if (obj == null) return null
            val id = obj.optCleanString("id")
            val roomId = obj.optCleanString("room_id")
            val senderId = obj.optCleanString("sender_id")
            val message = ChatMessageSanitizer.sanitizeInput(obj.optCleanString("message"))
            if (id.isBlank() || roomId.isBlank() || message.isBlank()) return null
            return RoomChatMessage(
                id = id,
                roomId = roomId,
                senderId = senderId,
                senderName = obj.optCleanString("sender_name", "Pendengar Sorevia"),
                senderAvatarUrl = obj.optCleanString("sender_avatar").ifBlank { null },
                senderRole = RoomRole.fromWire(obj.optCleanString("sender_role")),
                message = message,
                createdAtEpochMs = RoomIsoTimestampParser.parseToEpochMs(obj.optCleanString("created_at"))
                    ?: System.currentTimeMillis()
            )
        }

        fun parseSupabaseErrorMessage(raw: String, httpCode: Int): String {
            val serverMessage = runCatching {
                val obj = JSONObject(raw)
                obj.optCleanString("message").ifBlank {
                    obj.optCleanString("error_description").ifBlank {
                        obj.optCleanString("hint").ifBlank { obj.optCleanString("error") }
                    }
                }
            }.getOrNull().orEmpty()

            return when {
                serverMessage.contains("RATE_LIMITED", ignoreCase = true) ->
                    "Terlalu banyak percobaan kode room. Tunggu sebentar sebelum mencoba lagi."
                serverMessage.contains("CHAT_RATE_LIMITED", ignoreCase = true) ->
                    "Mengirim pesan terlalu cepat. Tunggu sebentar."
                serverMessage.contains("ROOM_NOT_FOUND", ignoreCase = true) ->
                    "Room tidak ditemukan atau kode tidak valid."
                serverMessage.contains("ROOM_CLOSED", ignoreCase = true) ->
                    "Room ini sudah ditutup."
                serverMessage.contains("ROOM_EXPIRED", ignoreCase = true) ->
                    "Room ini sudah kedaluwarsa."
                serverMessage.contains("INVALID_CODE_FORMAT", ignoreCase = true) ->
                    "Kode room harus terdiri dari 6 karakter huruf atau angka."
                serverMessage.contains("INVALID_ROOM_NAME", ignoreCase = true) ->
                    "Nama room harus 1 hingga 80 karakter."
                serverMessage.contains("HOST_ONLY", ignoreCase = true) ->
                    "Hanya host yang dapat mengontrol room ini."
                serverMessage.contains("MESSAGE_TOO_LONG", ignoreCase = true) ->
                    "Pesan maksimal 500 karakter."
                serverMessage.contains("EMPTY_MESSAGE", ignoreCase = true) ->
                    "Pesan tidak boleh kosong."
                serverMessage.contains("UNAUTHORIZED", ignoreCase = true) || httpCode == 401 ->
                    "Sesi akun berakhir. Silakan masuk kembali."
                serverMessage.contains("FORBIDDEN", ignoreCase = true) || httpCode == 403 ->
                    "Anda tidak memiliki akses ke room ini."
                serverMessage.isNotBlank() -> serverMessage.substringAfter(": ").ifBlank { serverMessage }
                else -> "Permintaan gagal diproses server (HTTP $httpCode)."
            }
        }
    }
}

private fun JSONObject.optCleanString(key: String, fallback: String = ""): String {
    if (isNull(key)) return fallback
    val value = optString(key, fallback)
    return if (value.equals("null", ignoreCase = true)) fallback else value.trim()
}
