package com.example.data.model

enum class RoomStatus(val wireValue: String) {
    ACTIVE("active"),
    CLOSED("closed"),
    EXPIRED("expired");

    companion object {
        fun fromWire(value: String?): RoomStatus = when (value?.trim()?.lowercase()) {
            "closed" -> CLOSED
            "expired" -> EXPIRED
            else -> ACTIVE
        }
    }
}

enum class RoomRole(val wireValue: String, val label: String) {
    HOST("host", "Host"),
    LISTENER("listener", "Listener");

    companion object {
        fun fromWire(value: String?): RoomRole =
            if (value.equals("host", ignoreCase = true)) HOST else LISTENER
    }
}

enum class RoomPlaybackStatus(val wireValue: String) {
    PLAYING("playing"),
    PAUSED("paused"),
    BUFFERING("buffering"),
    STOPPED("stopped");

    companion object {
        fun fromWire(value: String?): RoomPlaybackStatus = when (value?.trim()?.lowercase()) {
            "playing" -> PLAYING
            "buffering" -> BUFFERING
            "stopped" -> STOPPED
            else -> PAUSED
        }
    }
}

enum class RoomTabSection(val label: String) {
    PLAYER("Pemutar"),
    LYRICS("Lirik"),
    QUEUE("Antrean"),
    MEMBERS("Anggota"),
    CHAT("Chat")
}

data class ListeningRoom(
    val id: String,
    val roomCode: String,
    val roomName: String,
    val hostId: String,
    val status: RoomStatus = RoomStatus.ACTIVE,
    val currentTrack: Song? = null,
    val playbackStatus: RoomPlaybackStatus = RoomPlaybackStatus.PAUSED,
    val playbackPositionMs: Long = 0L,
    val playbackStartedAtEpochMs: Long? = null,
    val startedAtEpochMs: Long = 0L,
    val closedAtEpochMs: Long? = null,
    val expiresAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L
) {
    val isActive: Boolean get() = status == RoomStatus.ACTIVE
    val isClosedOrExpired: Boolean get() = status != RoomStatus.ACTIVE
}

data class RoomMember(
    val id: String,
    val roomId: String,
    val userId: String,
    val displayName: String,
    val avatarUrl: String? = null,
    val role: RoomRole = RoomRole.LISTENER,
    val joinedAtEpochMs: Long = 0L,
    val lastSeenAtEpochMs: Long = 0L,
    val isOnline: Boolean = true
)

data class RoomQueueItem(
    val id: String,
    val roomId: String,
    val song: Song,
    val position: Int,
    val addedByUserId: String,
    val createdAtEpochMs: Long = 0L
)

data class RoomChatMessage(
    val id: String,
    val roomId: String,
    val senderId: String,
    val senderName: String,
    val senderAvatarUrl: String? = null,
    val senderRole: RoomRole = RoomRole.LISTENER,
    val message: String,
    val createdAtEpochMs: Long = 0L
)

data class ListenTogetherUiState(
    val activeRoom: ListeningRoom? = null,
    val myRole: RoomRole = RoomRole.LISTENER,
    val members: List<RoomMember> = emptyList(),
    val queue: List<RoomQueueItem> = emptyList(),
    val messages: List<RoomChatMessage> = emptyList(),
    val hasMoreMessages: Boolean = false,
    val isLoadingMessages: Boolean = false,
    val isLoadingOlderMessages: Boolean = false,
    val isSendingMessage: Boolean = false,
    val chatError: String? = null,
    val activeTabSection: RoomTabSection = RoomTabSection.PLAYER,
    val roomDurationFormatted: String = "00:00",
    val serverClockOffsetMs: Long = 0L,
    val isCreatingRoom: Boolean = false,
    val isJoiningRoom: Boolean = false,
    val pendingCreatedRoom: ListeningRoom? = null,
    val formError: String? = null,
    val roomNotice: String? = null,
    val isRealtimeConnected: Boolean = false,
    val isReconnectingRealtime: Boolean = false,
    val showCreateRoomModal: Boolean = false,
    val showJoinRoomModal: Boolean = false,
    val showAddSongModal: Boolean = false,
    val addSongQuery: String = "",
    val addSongResults: List<Song> = emptyList(),
    val isSearchingAddSong: Boolean = false
) {
    val isInRoom: Boolean get() = activeRoom != null
    val isHost: Boolean get() = myRole == RoomRole.HOST && activeRoom != null
    val onlineMemberCount: Int get() = members.count { it.isOnline }
}
