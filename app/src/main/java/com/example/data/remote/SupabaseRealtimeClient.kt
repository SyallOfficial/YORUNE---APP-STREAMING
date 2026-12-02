package com.example.data.remote

import com.example.data.model.ListeningRoom
import com.example.data.model.RoomChatMessage
import com.example.data.model.RoomMember
import com.example.data.model.RoomQueueItem
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

sealed class RoomRealtimeEvent {
    data object Connected : RoomRealtimeEvent()
    data class Reconnecting(val attempt: Int) : RoomRealtimeEvent()
    data object Disconnected : RoomRealtimeEvent()
    data class RoomUpdated(val room: ListeningRoom) : RoomRealtimeEvent()
    data class MemberUpserted(val member: RoomMember) : RoomRealtimeEvent()
    data class MemberRemoved(val userId: String?, val memberId: String?) : RoomRealtimeEvent()
    data class QueueChanged(
        val eventType: String,
        val item: RoomQueueItem?,
        val deletedId: String?
    ) : RoomRealtimeEvent()
    data class MessageInserted(val message: RoomChatMessage) : RoomRealtimeEvent()
}

/**
 * Supabase Realtime Phoenix Channels WebSocket client scoped strictly to a single active room.
 * Authenticates every subscription using the user's Supabase JWT so RLS filters apply end-to-end.
 */
class SupabaseRealtimeClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .pingInterval(25, TimeUnit.SECONDS)
        .build(),
    private val baseUrlProvider: () -> String = { SupabaseConfig.baseUrl },
    private val anonKeyProvider: () -> String = { SupabaseConfig.anonKey }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refCounter = AtomicInteger(1)

    @Volatile
    private var webSocket: WebSocket? = null

    @Volatile
    private var activeRoomId: String? = null

    @Volatile
    private var activeAccessToken: String = ""

    @Volatile
    private var intentionallyClosed: Boolean = false

    @Volatile
    private var hasEverJoined: Boolean = false

    private var heartbeatJob: Job? = null
    private var reconnectJob: Job? = null
    private var reconnectAttempts: Int = 0
    private var currentListener: ((RoomRealtimeEvent) -> Unit)? = null
    private var currentReconnectCallback: (() -> Unit)? = null

    fun subscribeToRoom(
        roomId: String,
        accessToken: String,
        onEvent: (RoomRealtimeEvent) -> Unit,
        onResyncRequested: () -> Unit
    ) {
        if (roomId.isBlank() || accessToken.isBlank()) return
        disconnectInternal(emitDisconnected = false)

        intentionallyClosed = false
        hasEverJoined = false
        reconnectAttempts = 0
        activeRoomId = roomId
        activeAccessToken = accessToken
        currentListener = onEvent
        currentReconnectCallback = onResyncRequested

        openSocket(roomId = roomId, accessToken = accessToken)
    }

    fun updateAccessToken(newAccessToken: String) {
        if (newAccessToken.isBlank()) return
        activeAccessToken = newAccessToken
        val roomId = activeRoomId ?: return
        val ws = webSocket ?: return
        val payload = JSONObject().apply {
            put("topic", roomTopic(roomId))
            put("event", "access_token")
            put("payload", JSONObject().apply { put("access_token", newAccessToken) })
            put("ref", refCounter.getAndIncrement().toString())
        }.toString()
        runCatching { ws.send(payload) }
    }

    fun disconnect() {
        disconnectInternal(emitDisconnected = true)
    }

    fun release() {
        disconnectInternal(emitDisconnected = false)
        scope.cancel()
    }

    private fun openSocket(roomId: String, accessToken: String) {
        val wsUrl = buildRealtimeWebSocketUrl(baseUrlProvider(), anonKeyProvider()) ?: return
        val request = Request.Builder().url(wsUrl).build()

        webSocket = client.newWebSocket(request, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                if (intentionallyClosed || activeRoomId != roomId) {
                    webSocket.close(1000, "closed")
                    return
                }
                reconnectAttempts = 0
                sendJoinFrame(webSocket, roomId, accessToken)
                startHeartbeatLoop(webSocket)
            }

            override fun onMessage(webSocket: WebSocket, text: String) {
                if (intentionallyClosed || activeRoomId != roomId) return
                handleRawFrame(roomId, text)
            }

            override fun onClosing(webSocket: WebSocket, code: Int, reason: String) {
                webSocket.close(1000, null)
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                heartbeatJob?.cancel()
                if (!intentionallyClosed && activeRoomId == roomId) {
                    scheduleReconnect(roomId)
                }
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                heartbeatJob?.cancel()
                if (!intentionallyClosed && activeRoomId == roomId) {
                    scheduleReconnect(roomId)
                }
            }
        })
    }

    private fun sendJoinFrame(ws: WebSocket, roomId: String, accessToken: String) {
        val changes = JSONArray().apply {
            put(JSONObject().apply {
                put("event", "*")
                put("schema", "public")
                put("table", "listening_rooms")
                put("filter", "id=eq.$roomId")
            })
            put(JSONObject().apply {
                put("event", "*")
                put("schema", "public")
                put("table", "room_members")
                put("filter", "room_id=eq.$roomId")
            })
            put(JSONObject().apply {
                put("event", "*")
                put("schema", "public")
                put("table", "room_queue")
                put("filter", "room_id=eq.$roomId")
            })
            put(JSONObject().apply {
                put("event", "INSERT")
                put("schema", "public")
                put("table", "room_messages")
                put("filter", "room_id=eq.$roomId")
            })
        }

        val joinPayload = JSONObject().apply {
            put("topic", roomTopic(roomId))
            put("event", "phx_join")
            put("ref", refCounter.getAndIncrement().toString())
            put("payload", JSONObject().apply {
                put("config", JSONObject().apply {
                    put("broadcast", JSONObject().apply { put("self", false) })
                    put("presence", JSONObject().apply { put("key", "") })
                    put("postgres_changes", changes)
                })
                put("access_token", accessToken)
            })
        }.toString()

        runCatching { ws.send(joinPayload) }
    }

    private fun startHeartbeatLoop(ws: WebSocket) {
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch {
            while (isActive && !intentionallyClosed) {
                delay(25_000L)
                val hb = JSONObject().apply {
                    put("topic", "phoenix")
                    put("event", "heartbeat")
                    put("payload", JSONObject())
                    put("ref", refCounter.getAndIncrement().toString())
                }.toString()
                if (!runCatching { ws.send(hb) }.getOrDefault(false)) {
                    break
                }
            }
        }
    }

    private fun scheduleReconnect(roomId: String) {
        reconnectJob?.cancel()
        reconnectAttempts++
        val attempt = reconnectAttempts
        currentListener?.invoke(RoomRealtimeEvent.Reconnecting(attempt))
        val backoffMs = (1_000L * (1L shl (attempt - 1).coerceAtMost(4))).coerceAtMost(15_000L)
        reconnectJob = scope.launch {
            delay(backoffMs)
            if (intentionallyClosed || activeRoomId != roomId) return@launch
            val token = activeAccessToken
            if (token.isNotBlank()) {
                openSocket(roomId = roomId, accessToken = token)
            }
        }
    }

    private fun handleRawFrame(roomId: String, raw: String) {
        val root = runCatching { JSONObject(raw) }.getOrNull() ?: return
        val event = root.optString("event")
        val payload = root.optJSONObject("payload") ?: return

        when (event) {
            "phx_reply" -> {
                val status = payload.optString("status")
                if (status.equals("ok", ignoreCase = true) && root.optString("topic") == roomTopic(roomId)) {
                    val wasReconnect = hasEverJoined
                    hasEverJoined = true
                    currentListener?.invoke(RoomRealtimeEvent.Connected)
                    if (wasReconnect) {
                        currentReconnectCallback?.invoke()
                    }
                }
            }
            "postgres_changes" -> {
                val data = payload.optJSONObject("data") ?: payload
                val table = data.optString("table")
                val changeType = data.optString("type").uppercase()
                val record = data.optJSONObject("record")
                val oldRecord = data.optJSONObject("old_record")

                when (table) {
                    "listening_rooms" -> {
                        if (record != null) {
                            SupabaseListeningRoomService.parseRoomJson(record)?.let { parsedRoom ->
                                currentListener?.invoke(RoomRealtimeEvent.RoomUpdated(parsedRoom))
                            }
                        }
                    }
                    "room_members" -> {
                        if (changeType == "DELETE") {
                            val removedUserId = oldRecord?.optString("user_id")?.takeIf { it.isNotBlank() && it != "null" }
                            val removedId = oldRecord?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                            currentListener?.invoke(RoomRealtimeEvent.MemberRemoved(removedUserId, removedId))
                        } else if (record != null) {
                            SupabaseListeningRoomService.parseMemberJson(record)?.let { parsedMember ->
                                currentListener?.invoke(RoomRealtimeEvent.MemberUpserted(parsedMember))
                            }
                        }
                    }
                    "room_queue" -> {
                        val item = record?.let { SupabaseListeningRoomService.parseQueueItemJson(it) }
                        val deletedId = oldRecord?.optString("id")?.takeIf { it.isNotBlank() && it != "null" }
                        currentListener?.invoke(
                            RoomRealtimeEvent.QueueChanged(
                                eventType = changeType,
                                item = item,
                                deletedId = deletedId
                            )
                        )
                    }
                    "room_messages" -> {
                        if (record != null) {
                            SupabaseListeningRoomService.parseMessageJson(record)?.let { parsedMsg ->
                                currentListener?.invoke(RoomRealtimeEvent.MessageInserted(parsedMsg))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun disconnectInternal(emitDisconnected: Boolean) {
        intentionallyClosed = true
        activeRoomId = null
        heartbeatJob?.cancel()
        reconnectJob?.cancel()
        webSocket?.let { ws ->
            runCatching { ws.close(1000, "leave_room") }
        }
        webSocket = null
        if (emitDisconnected) {
            currentListener?.invoke(RoomRealtimeEvent.Disconnected)
        }
        currentListener = null
        currentReconnectCallback = null
    }

    private fun roomTopic(roomId: String): String = "realtime:listening_room_$roomId"

    companion object {
        fun buildRealtimeWebSocketUrl(baseUrl: String, anonKey: String): String? {
            val trimmed = baseUrl.trim().trimEnd('/')
            if (trimmed.isBlank() || anonKey.isBlank()) return null
            val wsSchemeBase = when {
                trimmed.startsWith("https://") -> "wss://" + trimmed.removePrefix("https://")
                trimmed.startsWith("http://") -> "ws://" + trimmed.removePrefix("http://")
                else -> return null
            }
            val encodedKey = URLEncoder.encode(anonKey, StandardCharsets.UTF_8.name())
            return "$wsSchemeBase/realtime/v1/websocket?apikey=$encodedKey&vsn=1.0.0"
        }
    }
}
