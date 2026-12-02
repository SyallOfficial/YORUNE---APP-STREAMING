package com.example.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RemoveCircleOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.model.ListenTogetherUiState
import com.example.data.model.ListeningRoom
import com.example.data.model.LyricsState
import com.example.data.model.PlayerState
import com.example.data.model.RoomMember
import com.example.data.model.RoomQueueItem
import com.example.data.model.RoomRole
import com.example.data.model.RoomTabSection
import com.example.data.model.Song
import com.example.data.model.formatDuration
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaAccentTint
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass

@Composable
fun ListeningRoomView(
    roomState: ListenTogetherUiState,
    playerState: PlayerState,
    lyricsState: LyricsState,
    currentUserId: String,
    highContrast: Boolean,
    onSelectTabSection: (RoomTabSection) -> Unit,
    onCopyRoomCode: (String) -> Unit,
    onLeaveOrCloseRoom: () -> Unit,
    onHostCloseRoom: () -> Unit,
    onExitAfterRoomEnded: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onSeek: (Long) -> Unit,
    onListenerSeekBlocked: () -> Unit,
    onOpenAddSongModal: () -> Unit,
    onHostPlayTrack: (Song) -> Unit,
    onHostMoveQueueItem: (Int, Int) -> Unit,
    onHostRemoveQueueItem: (String) -> Unit,
    onHostKickMember: (String) -> Unit,
    onSendChatMessage: (String, () -> Unit) -> Unit,
    onLoadOlderChatMessages: () -> Unit,
    onRetryChatMessages: () -> Unit,
    onClearChatError: () -> Unit,
    onRetryLyrics: () -> Unit,
    modifier: Modifier = Modifier
) {
    val room = roomState.activeRoom ?: return
    val isHost = roomState.isHost
    val isRoomActive = room.isActive
    val clipboardManager = LocalClipboardManager.current
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    var showHostCloseConfirm by remember { mutableStateOf(false) }
    var lastChatCountWhenViewed by remember { mutableIntStateOf(roomState.messages.size) }
    var hasUnreadChat by remember { mutableStateOf(false) }

    LaunchedEffect(roomState.messages.size, roomState.activeTabSection) {
        if (roomState.activeTabSection == RoomTabSection.CHAT) {
            lastChatCountWhenViewed = roomState.messages.size
            hasUnreadChat = false
        } else if (roomState.messages.size > lastChatCountWhenViewed) {
            hasUnreadChat = true
        } else if (roomState.messages.size < lastChatCountWhenViewed) {
            lastChatCountWhenViewed = roomState.messages.size
        }
    }

    BackHandler(enabled = !showHostCloseConfirm) {
        if (room.isClosedOrExpired) {
            onExitAfterRoomEnded()
        } else if (isHost) {
            showHostCloseConfirm = true
        } else {
            onLeaveOrCloseRoom()
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
            .testTag("listening_room_view")
    ) {
        val isWide = maxWidth >= 600.dp
        val bottomSpacing = when {
            isWide -> 16.dp
            isImeVisible -> 8.dp
            else -> 92.dp
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .padding(top = 10.dp, bottom = bottomSpacing),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Room Top Header Bar (Code, Role, Server-Synced Duration, Online Count, Exit/Close)
            ListeningRoomHeader(
                room = room,
                myRole = roomState.myRole,
                roomDurationFormatted = roomState.roomDurationFormatted,
                onlineMemberCount = roomState.onlineMemberCount,
                totalMemberCount = roomState.members.size,
                isRealtimeConnected = roomState.isRealtimeConnected,
                isReconnectingRealtime = roomState.isReconnectingRealtime,
                highContrast = highContrast,
                onCopyCode = {
                    clipboardManager.setText(AnnotatedString(room.roomCode))
                    onCopyRoomCode(room.roomCode)
                },
                onExitClick = {
                    if (room.isClosedOrExpired) {
                        onExitAfterRoomEnded()
                    } else if (isHost) {
                        showHostCloseConfirm = true
                    } else {
                        onLeaveOrCloseRoom()
                    }
                }
            )

            // Closed / Expired Terminal Banner
            if (room.isClosedOrExpired) {
                RoomClosedBanner(
                    room = room,
                    notice = roomState.roomNotice,
                    highContrast = highContrast,
                    onExitAfterEnded = onExitAfterRoomEnded
                )
            }

            if (isWide) {
                // Wide layout (Tablets / Foldables): Left = Cassette + Secondary Panel, Right = Live Chat Dock
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1.12f)
                            .fillMaxHeight(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CassettePlayer(
                            track = room.currentTrack,
                            playerState = playerState,
                            isHost = isHost,
                            isRoomActive = isRoomActive,
                            highContrast = highContrast,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onPrevious = onPrevious,
                            onSeek = onSeek,
                            onPickSongClick = onOpenAddSongModal
                        )

                        val secondaryTab = when (roomState.activeTabSection) {
                            RoomTabSection.LYRICS,
                            RoomTabSection.QUEUE,
                            RoomTabSection.MEMBERS -> roomState.activeTabSection
                            else -> RoomTabSection.LYRICS
                        }

                        RoomSectionSwitcher(
                            sections = listOf(RoomTabSection.LYRICS, RoomTabSection.QUEUE, RoomTabSection.MEMBERS),
                            selectedSection = secondaryTab,
                            queueCount = roomState.queue.size,
                            memberCount = roomState.members.size,
                            hasUnreadChat = false,
                            highContrast = highContrast,
                            onSelectSection = onSelectTabSection
                        )

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                        ) {
                            when (secondaryTab) {
                                RoomTabSection.LYRICS -> RoomLyricsContainer(
                                    lyricsState = lyricsState,
                                    playerState = playerState,
                                    isHost = isHost,
                                    isRoomActive = isRoomActive,
                                    highContrast = highContrast,
                                    onSeek = onSeek,
                                    onListenerSeekBlocked = onListenerSeekBlocked,
                                    onRetryLyrics = onRetryLyrics
                                )

                                RoomTabSection.QUEUE -> RoomQueuePanel(
                                    queue = roomState.queue,
                                    currentTrack = playerState.currentSong ?: room.currentTrack,
                                    isHost = isHost,
                                    isRoomActive = isRoomActive,
                                    highContrast = highContrast,
                                    onOpenAddSongModal = onOpenAddSongModal,
                                    onPlayTrack = onHostPlayTrack,
                                    onMoveQueueItem = onHostMoveQueueItem,
                                    onRemoveQueueItem = onHostRemoveQueueItem
                                )

                                else -> RoomMembersPanel(
                                    members = roomState.members,
                                    currentUserId = currentUserId,
                                    isHost = isHost,
                                    isRoomActive = isRoomActive,
                                    highContrast = highContrast,
                                    onKickMember = onHostKickMember
                                )
                            }
                        }
                    }

                    ListeningRoomChatPanel(
                        messages = roomState.messages,
                        currentUserId = currentUserId,
                        isRoomActive = isRoomActive,
                        isLoadingMessages = roomState.isLoadingMessages,
                        isLoadingOlderMessages = roomState.isLoadingOlderMessages,
                        hasMoreMessages = roomState.hasMoreMessages,
                        isSendingMessage = roomState.isSendingMessage,
                        chatError = roomState.chatError,
                        highContrast = highContrast,
                        onSendMessage = onSendChatMessage,
                        onLoadOlderMessages = onLoadOlderChatMessages,
                        onRetryLoadMessages = onRetryChatMessages,
                        onClearChatError = onClearChatError,
                        modifier = Modifier
                            .weight(0.88f)
                            .fillMaxHeight()
                    )
                }
            } else {
                // Compact Handheld Layout: 5-Tab Segmented Switcher
                RoomSectionSwitcher(
                    sections = RoomTabSection.entries,
                    selectedSection = roomState.activeTabSection,
                    queueCount = roomState.queue.size,
                    memberCount = roomState.members.size,
                    hasUnreadChat = hasUnreadChat,
                    highContrast = highContrast,
                    onSelectSection = onSelectTabSection
                )

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    when (roomState.activeTabSection) {
                        RoomTabSection.PLAYER -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CassettePlayer(
                                    track = room.currentTrack,
                                    playerState = playerState,
                                    isHost = isHost,
                                    isRoomActive = isRoomActive,
                                    highContrast = highContrast,
                                    onPlayPause = onPlayPause,
                                    onNext = onNext,
                                    onPrevious = onPrevious,
                                    onSeek = onSeek,
                                    onPickSongClick = onOpenAddSongModal
                                )

                                ActiveLyricTeaserCard(
                                    lyricsState = lyricsState,
                                    positionMs = playerState.positionMs,
                                    highContrast = highContrast,
                                    onOpenLyricsTab = { onSelectTabSection(RoomTabSection.LYRICS) }
                                )

                                if (isHost && isRoomActive) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .liquidGlass(cornerRadius = 14.dp, highContrast = highContrast)
                                            .glassClickable { showHostCloseConfirm = true }
                                            .padding(horizontal = 14.dp, vertical = 12.dp)
                                            .testTag("host_close_room_btn"),
                                        horizontalArrangement = Arrangement.Center,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ExitToApp,
                                            contentDescription = null,
                                            tint = SoreviaTextPrimary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = "Tutup Room untuk Semua",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = SoreviaTextPrimary
                                        )
                                    }
                                }
                            }
                        }

                        RoomTabSection.LYRICS -> RoomLyricsContainer(
                            lyricsState = lyricsState,
                            playerState = playerState,
                            isHost = isHost,
                            isRoomActive = isRoomActive,
                            highContrast = highContrast,
                            onSeek = onSeek,
                            onListenerSeekBlocked = onListenerSeekBlocked,
                            onRetryLyrics = onRetryLyrics
                        )

                        RoomTabSection.QUEUE -> RoomQueuePanel(
                            queue = roomState.queue,
                            currentTrack = playerState.currentSong ?: room.currentTrack,
                            isHost = isHost,
                            isRoomActive = isRoomActive,
                            highContrast = highContrast,
                            onOpenAddSongModal = onOpenAddSongModal,
                            onPlayTrack = onHostPlayTrack,
                            onMoveQueueItem = onHostMoveQueueItem,
                            onRemoveQueueItem = onHostRemoveQueueItem
                        )

                        RoomTabSection.MEMBERS -> RoomMembersPanel(
                            members = roomState.members,
                            currentUserId = currentUserId,
                            isHost = isHost,
                            isRoomActive = isRoomActive,
                            highContrast = highContrast,
                            onKickMember = onHostKickMember
                        )

                        RoomTabSection.CHAT -> ListeningRoomChatPanel(
                            messages = roomState.messages,
                            currentUserId = currentUserId,
                            isRoomActive = isRoomActive,
                            isLoadingMessages = roomState.isLoadingMessages,
                            isLoadingOlderMessages = roomState.isLoadingOlderMessages,
                            hasMoreMessages = roomState.hasMoreMessages,
                            isSendingMessage = roomState.isSendingMessage,
                            chatError = roomState.chatError,
                            highContrast = highContrast,
                            onSendMessage = onSendChatMessage,
                            onLoadOlderMessages = onLoadOlderChatMessages,
                            onRetryLoadMessages = onRetryChatMessages,
                            onClearChatError = onClearChatError,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    if (showHostCloseConfirm) {
        GlassModal(
            title = "Tutup Room untuk Semua?",
            onDismiss = { showHostCloseConfirm = false },
            highContrast = highContrast,
            confirmLabel = "Tutup Room",
            confirmTestTag = "confirm_close_room_btn",
            onConfirm = {
                showHostCloseConfirm = false
                onHostCloseRoom()
            },
            secondaryActionLabel = "Batal",
            onSecondaryAction = { showHostCloseConfirm = false }
        ) {
            Text(
                text = "Semua anggota akan terputus, pemutaran room dihentikan, dan durasi sesi dihentikan. Lanjutkan?",
                style = MaterialTheme.typography.bodyMedium,
                color = SoreviaTextSecondary
            )
        }
    }
}

@Composable
private fun ListeningRoomHeader(
    room: ListeningRoom,
    myRole: RoomRole,
    roomDurationFormatted: String,
    onlineMemberCount: Int,
    totalMemberCount: Int,
    isRealtimeConnected: Boolean,
    isReconnectingRealtime: Boolean,
    highContrast: Boolean,
    onCopyCode: () -> Unit,
    onExitClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("listening_room_header"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onExitClick,
                modifier = Modifier
                    .size(48.dp)
                    .liquidGlass(cornerRadius = 16.dp, highContrast = highContrast)
                    .testTag("room_exit_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = if (myRole == RoomRole.HOST) "Tutup room" else "Keluar room",
                    tint = SoreviaTextPrimary
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = room.roomName,
                    style = MaterialTheme.typography.titleMedium,
                    color = SoreviaTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("room_header_name")
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(
                                if (myRole == RoomRole.HOST) SoreviaAccent else Color.White.copy(alpha = 0.14f)
                            )
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                            .testTag("room_role_badge")
                    ) {
                        Text(
                            text = myRole.label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = if (myRole == RoomRole.HOST) SoreviaBlack else SoreviaTextPrimary
                        )
                    }

                    val statusLabel = when {
                        room.isClosedOrExpired -> "DITUTUP"
                        isReconnectingRealtime -> "MENYAMBUNG..."
                        isRealtimeConnected -> "REALTIME"
                        else -> "SINKRON"
                    }
                    Text(
                        text = "$statusLabel • ${onlineMemberCount.coerceAtLeast(1)}/$totalMemberCount online",
                        style = MaterialTheme.typography.labelSmall,
                        color = SoreviaTextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Live Server-Synced Room Duration Timer
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(Color.White.copy(alpha = 0.10f))
                    .border(0.8.dp, SoreviaGlassBorder.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                    .padding(horizontal = 9.dp, vertical = 6.dp)
                    .testTag("room_duration_timer"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (room.isActive) SoreviaAccent else SoreviaTextMuted)
                )
                Text(
                    text = roomDurationFormatted,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFeatureSettings = "tnum",
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = SoreviaTextPrimary
                )
            }
        }

        // Bottom Strip inside Header: Copyable 6-character Room Code
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .liquidGlass(cornerRadius = 12.dp, highContrast = highContrast)
                    .glassClickable(onClick = onCopyCode)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
                    .testTag("room_code_copy_chip"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "KODE ROOM:",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = SoreviaTextMuted
                )
                Text(
                    text = room.roomCode,
                    style = MaterialTheme.typography.labelMedium.copy(
                        letterSpacing = 1.6.sp,
                        fontWeight = FontWeight.Bold,
                        fontFeatureSettings = "tnum"
                    ),
                    color = SoreviaAccent
                )
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Salin kode room",
                    tint = SoreviaTextSecondary,
                    modifier = Modifier.size(13.dp)
                )
            }

            Text(
                text = if (room.isActive) "Ketuk kode untuk menyalin" else "Sesi berakhir",
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaTextMuted
            )
        }
    }
}

@Composable
private fun RoomClosedBanner(
    room: ListeningRoom,
    notice: String?,
    highContrast: Boolean,
    onExitAfterEnded: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 18.dp, strong = true, highContrast = highContrast)
            .padding(14.dp)
            .testTag("room_closed_banner"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                tint = SoreviaAccent,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = notice ?: if (room.status.wireValue == "expired") {
                    "Room telah kedaluwarsa."
                } else {
                    "Room telah ditutup oleh Host."
                },
                style = MaterialTheme.typography.titleSmall,
                color = SoreviaTextPrimary
            )
        }
        Button(
            onClick = onExitAfterEnded,
            colors = ButtonDefaults.buttonColors(
                containerColor = SoreviaAccent,
                contentColor = SoreviaBlack
            ),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("room_closed_exit_btn")
        ) {
            Text("Kembali ke Dengar Bersama")
        }
    }
}

@Composable
private fun RoomSectionSwitcher(
    sections: List<RoomTabSection>,
    selectedSection: RoomTabSection,
    queueCount: Int,
    memberCount: Int,
    hasUnreadChat: Boolean,
    highContrast: Boolean,
    onSelectSection: (RoomTabSection) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 16.dp, highContrast = highContrast)
            .horizontalScroll(rememberScrollState())
            .padding(4.dp)
            .testTag("room_section_switcher"),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        sections.forEach { section ->
            val selected = section == selectedSection
            val badgeSuffix = when (section) {
                RoomTabSection.QUEUE -> if (queueCount > 0) " ($queueCount)" else ""
                RoomTabSection.MEMBERS -> if (memberCount > 0) " ($memberCount)" else ""
                else -> ""
            }
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .then(if (selected) Modifier.background(SoreviaAccent) else Modifier)
                    .glassClickable { onSelectSection(section) }
                    .padding(horizontal = 12.dp, vertical = 8.dp)
                    .testTag("room_tab_${section.name.lowercase()}"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(
                    text = "${section.label}$badgeSuffix",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = if (selected) SoreviaBlack else SoreviaTextSecondary
                )
                if (section == RoomTabSection.CHAT && hasUnreadChat && !selected) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(SoreviaAccent)
                            .testTag("room_chat_unread_dot")
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveLyricTeaserCard(
    lyricsState: LyricsState,
    positionMs: Long,
    highContrast: Boolean,
    onOpenLyricsTab: () -> Unit
) {
    val hasSynced = lyricsState.isSynced
    val posSec = positionMs / 1000.0
    val activeLine = if (hasSynced) {
        lyricsState.lines.lastOrNull { it.timeSec >= 0.0 && it.timeSec <= posSec + 0.25 }
    } else {
        lyricsState.lines.firstOrNull()
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .liquidGlass(cornerRadius = 16.dp, highContrast = highContrast)
            .glassClickable(onClick = onOpenLyricsTab)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("room_lyric_teaser_card"),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "LIRIK LAGU",
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = SoreviaTextMuted
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = when {
                    lyricsState.isLoading -> "Memuat lirik..."
                    activeLine != null -> activeLine.text
                    else -> "Ketuk untuk melihat lirik lagu"
                },
                style = MaterialTheme.typography.bodySmall,
                color = SoreviaTextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Text(
            text = "Buka",
            style = MaterialTheme.typography.labelSmall,
            color = SoreviaAccent,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun RoomLyricsContainer(
    lyricsState: LyricsState,
    playerState: PlayerState,
    isHost: Boolean,
    isRoomActive: Boolean,
    highContrast: Boolean,
    onSeek: (Long) -> Unit,
    onListenerSeekBlocked: () -> Unit,
    onRetryLyrics: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("room_lyrics_container")
    ) {
        ExpandedLyricsPanel(
            lyricsState = lyricsState,
            positionMs = playerState.positionMs,
            isPlaying = playerState.isPlaying && isRoomActive,
            highContrast = highContrast,
            onSeekToSec = { sec ->
                if (isHost && isRoomActive) {
                    onSeek((sec * 1000.0).toLong())
                } else {
                    onListenerSeekBlocked()
                }
            },
            onRetryLyrics = onRetryLyrics
        )
    }
}

@Composable
private fun RoomQueuePanel(
    queue: List<RoomQueueItem>,
    currentTrack: Song?,
    isHost: Boolean,
    isRoomActive: Boolean,
    highContrast: Boolean,
    onOpenAddSongModal: () -> Unit,
    onPlayTrack: (Song) -> Unit,
    onMoveQueueItem: (Int, Int) -> Unit,
    onRemoveQueueItem: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
            .padding(14.dp)
            .testTag("room_queue_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "Antrean Bersama (${queue.size})",
                    style = MaterialTheme.typography.titleSmall,
                    color = SoreviaTextPrimary
                )
                Text(
                    text = if (isHost) "Kelola urutan lagu room" else "Urutan lagu disinkronkan oleh Host",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary
                )
            }

            if (isHost && isRoomActive) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(SoreviaAccent)
                        .glassClickable(onClick = onOpenAddSongModal)
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("room_queue_add_btn"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = SoreviaBlack,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Tambah Lagu",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = SoreviaBlack
                    )
                }
            }
        }

        if (queue.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("room_queue_empty_state"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isHost) {
                        "Antrean room masih kosong. Ketuk 'Tambah Lagu' untuk menambahkan musik."
                    } else {
                        "Antrean room masih kosong. Menunggu Host menambahkan lagu."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("room_queue_list"),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(
                    items = queue,
                    key = { _, item -> item.id }
                ) { index, item ->
                    val isCurrent = currentTrack?.id == item.song.id
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 14.dp, strong = isCurrent, highContrast = highContrast)
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                            .testTag("room_queue_item_${item.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SongArtwork(
                            coverUrl = item.song.coverUrl,
                            title = item.song.title,
                            accentHex = item.song.accentHex,
                            modifier = Modifier.size(42.dp),
                            cornerRadius = 10.dp,
                            isPlaying = isCurrent
                        )

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.song.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (isCurrent) SoreviaAccent else SoreviaTextPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isCurrent) {
                                    "Sedang diputar • ${item.song.artistName}"
                                } else {
                                    "${item.song.artistName} • ${formatDuration(item.song.durationMs)}"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SoreviaTextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (isHost && isRoomActive) {
                            IconButton(
                                onClick = { onPlayTrack(item.song) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("room_queue_play_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Putar lagu ini",
                                    tint = SoreviaAccent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            if (index > 0) {
                                IconButton(
                                    onClick = { onMoveQueueItem(item.position, queue[index - 1].position) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("room_queue_up_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowUp,
                                        contentDescription = "Naikkan urutan",
                                        tint = SoreviaTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (index < queue.lastIndex) {
                                IconButton(
                                    onClick = { onMoveQueueItem(item.position, queue[index + 1].position) },
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("room_queue_down_${item.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.KeyboardArrowDown,
                                        contentDescription = "Turunkan urutan",
                                        tint = SoreviaTextPrimary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { onRemoveQueueItem(item.id) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("room_queue_remove_${item.id}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus dari antrean",
                                    tint = SoreviaTextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RoomMembersPanel(
    members: List<RoomMember>,
    currentUserId: String,
    isHost: Boolean,
    isRoomActive: Boolean,
    highContrast: Boolean,
    onKickMember: (String) -> Unit
) {
    val context = LocalContext.current
    val sortedMembers = remember(members) {
        members.sortedWith(
            compareByDescending<RoomMember> { it.role == RoomRole.HOST }
                .thenByDescending { it.isOnline }
                .thenBy { it.joinedAtEpochMs }
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .liquidGlass(cornerRadius = 22.dp, strong = true, highContrast = highContrast)
            .padding(14.dp)
            .testTag("room_members_panel"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "Anggota Room (${members.size})",
            style = MaterialTheme.typography.titleSmall,
            color = SoreviaTextPrimary
        )

        if (sortedMembers.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "Belum ada anggota terdaftar di room.",
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextSecondary
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("room_members_list"),
                contentPadding = PaddingValues(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = sortedMembers,
                    key = { it.userId }
                ) { member ->
                    val isSelf = currentUserId.isNotBlank() && member.userId == currentUserId
                    val canKick = isHost && isRoomActive && member.role != RoomRole.HOST && !isSelf
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .liquidGlass(cornerRadius = 14.dp, strong = member.role == RoomRole.HOST, highContrast = highContrast)
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("room_member_item_${member.userId}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.12f))
                                .border(0.8.dp, SoreviaGlassBorder, CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            if (!member.avatarUrl.isNullOrBlank()) {
                                AsyncImage(
                                    model = ImageRequest.Builder(context)
                                        .data(member.avatarUrl)
                                        .crossfade(true)
                                        .build(),
                                    contentDescription = member.displayName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = member.displayName,
                                    tint = SoreviaTextPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = if (isSelf) "${member.displayName} (Anda)" else member.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = SoreviaTextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(
                                            if (member.role == RoomRole.HOST) {
                                                SoreviaAccent
                                            } else {
                                                Color.White.copy(alpha = 0.10f)
                                            }
                                        )
                                        .padding(horizontal = 5.dp, vertical = 1.dp)
                                ) {
                                    Text(
                                        text = member.role.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                        color = if (member.role == RoomRole.HOST) SoreviaBlack else SoreviaTextSecondary
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(
                                            if (member.isOnline) SoreviaAccent else SoreviaTextMuted
                                        )
                                )
                                Text(
                                    text = if (member.isOnline) "Online" else "Offline",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (member.isOnline) SoreviaTextSecondary else SoreviaTextMuted
                                )
                            }
                        }

                        if (canKick) {
                            IconButton(
                                onClick = { onKickMember(member.userId) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("kick_member_${member.userId}")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RemoveCircleOutline,
                                    contentDescription = "Keluarkan ${member.displayName}",
                                    tint = SoreviaTextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
