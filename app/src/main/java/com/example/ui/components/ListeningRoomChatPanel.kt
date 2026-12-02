package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Forum
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.domain.ChatMessageSanitizer
import com.example.data.domain.RoomDurationFormatter
import com.example.data.model.RoomChatMessage
import com.example.data.model.RoomRole
import com.example.ui.theme.SoreviaAccent
import com.example.ui.theme.SoreviaBlack
import com.example.ui.theme.SoreviaGlassBorder
import com.example.ui.theme.SoreviaTextMuted
import com.example.ui.theme.SoreviaTextPrimary
import com.example.ui.theme.SoreviaTextSecondary
import com.example.ui.theme.glassClickable
import com.example.ui.theme.liquidGlass
import kotlinx.coroutines.launch

@Composable
fun ListeningRoomChatPanel(
    messages: List<RoomChatMessage>,
    currentUserId: String,
    isRoomActive: Boolean,
    isLoadingMessages: Boolean,
    isLoadingOlderMessages: Boolean,
    hasMoreMessages: Boolean,
    isSendingMessage: Boolean,
    chatError: String?,
    highContrast: Boolean,
    onSendMessage: (String, () -> Unit) -> Unit,
    onLoadOlderMessages: () -> Unit,
    onRetryLoadMessages: () -> Unit,
    onClearChatError: () -> Unit,
    modifier: Modifier = Modifier
) {
    var draftText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    var lastSeenCount by remember { mutableIntStateOf(0) }
    var unreadWhileScrolledUp by remember { mutableIntStateOf(0) }

    val isNearBottom by remember {
        derivedStateOf {
            val total = listState.layoutInfo.totalItemsCount
            if (total == 0) return@derivedStateOf true
            val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            lastVisible >= total - 2
        }
    }

    LaunchedEffect(isNearBottom) {
        if (isNearBottom) {
            unreadWhileScrolledUp = 0
        }
    }

    LaunchedEffect(messages.size) {
        val currentSize = messages.size
        if (currentSize == 0) {
            lastSeenCount = 0
            unreadWhileScrolledUp = 0
            return@LaunchedEffect
        }
        val latest = messages.lastOrNull()
        val addedCount = (currentSize - lastSeenCount).coerceAtLeast(0)
        if (lastSeenCount == 0 || isNearBottom || latest?.senderId == currentUserId) {
            listState.animateScrollToItem(currentSize - 1)
            unreadWhileScrolledUp = 0
        } else if (addedCount > 0) {
            unreadWhileScrolledUp += addedCount
        }
        lastSeenCount = currentSize
    }

    val trySubmit = {
        val trimmed = draftText.trim()
        if (trimmed.isNotEmpty() && isRoomActive) {
            onSendMessage(draftText) {
                draftText = ""
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .liquidGlass(cornerRadius = 24.dp, strong = true, highContrast = highContrast)
            .imePadding()
            .padding(12.dp)
            .testTag("room_chat_panel")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Live Chat Room",
                style = MaterialTheme.typography.titleSmall,
                color = SoreviaTextPrimary
            )
            Text(
                text = "${messages.size} pesan",
                style = MaterialTheme.typography.labelSmall,
                color = SoreviaTextMuted
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            when {
                isLoadingMessages && messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .testTag("room_chat_loading"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            color = SoreviaAccent,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(26.dp)
                        )
                        Text(
                            text = "Memuat percakapan room...",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary
                        )
                    }
                }

                !chatError.isNullOrBlank() && messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 16.dp)
                            .testTag("room_chat_error_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = chatError,
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .liquidGlass(cornerRadius = 12.dp, highContrast = highContrast)
                                .glassClickable(onClick = onRetryLoadMessages)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                tint = SoreviaAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Muat Ulang Chat",
                                style = MaterialTheme.typography.labelSmall,
                                color = SoreviaTextPrimary
                            )
                        }
                    }
                }

                messages.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 18.dp)
                            .testTag("room_chat_empty_state"),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .liquidGlass(cornerRadius = 15.dp, highContrast = highContrast),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Forum,
                                contentDescription = null,
                                tint = SoreviaTextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Text(
                            text = "Belum ada pesan di room ini",
                            style = MaterialTheme.typography.titleSmall,
                            color = SoreviaTextPrimary
                        )
                        Text(
                            text = "Kirim pesan untuk mengobrol sambil mendengarkan musik bersama.",
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextSecondary,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("room_chat_messages_list"),
                        contentPadding = PaddingValues(vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (hasMoreMessages) {
                            item(key = "load_older_messages") {
                                Box(
                                    modifier = Modifier.fillMaxWidth(),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isLoadingOlderMessages) {
                                        CircularProgressIndicator(
                                            color = SoreviaAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier
                                                .padding(vertical = 6.dp)
                                                .size(20.dp)
                                        )
                                    } else {
                                        Row(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(10.dp))
                                                .liquidGlass(cornerRadius = 10.dp, highContrast = highContrast)
                                                .glassClickable(onClick = onLoadOlderMessages)
                                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                                .testTag("room_chat_load_older_btn")
                                        ) {
                                            Text(
                                                text = "Muat pesan sebelumnya",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = SoreviaTextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        items(
                            items = messages,
                            key = { it.id }
                        ) { msg ->
                            val isOwn = currentUserId.isNotBlank() && msg.senderId == currentUserId
                            ChatMessageBubble(
                                message = msg,
                                isOwnMessage = isOwn,
                                highContrast = highContrast
                            )
                        }
                    }
                }
            }

            // Floating "New messages below" pill when user scrolled up
            androidx.compose.animation.AnimatedVisibility(
                visible = unreadWhileScrolledUp > 0 && !isNearBottom,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 8.dp)
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(SoreviaAccent)
                        .glassClickable {
                            unreadWhileScrolledUp = 0
                            if (messages.isNotEmpty()) {
                                coroutineScope.launch {
                                    listState.animateScrollToItem(messages.size - 1)
                                }
                            }
                        }
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                        .testTag("room_chat_jump_latest_pill"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ArrowDownward,
                        contentDescription = null,
                        tint = SoreviaBlack,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "$unreadWhileScrolledUp pesan baru",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = SoreviaBlack
                    )
                }
            }
        }

        AnimatedVisibility(visible = !chatError.isNullOrBlank() && messages.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.08f))
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = chatError.orEmpty(),
                    style = MaterialTheme.typography.bodySmall,
                    color = SoreviaTextPrimary,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = "Tutup",
                    style = MaterialTheme.typography.labelSmall,
                    color = SoreviaAccent,
                    modifier = Modifier
                        .glassClickable(onClick = onClearChatError)
                        .padding(start = 8.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Composer Bar
        val charCount = draftText.length
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .liquidGlass(cornerRadius = 16.dp, highContrast = highContrast)
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .padding(vertical = 8.dp)
                ) {
                    if (draftText.isEmpty()) {
                        Text(
                            text = if (isRoomActive) {
                                "Tulis pesan (maks. ${ChatMessageSanitizer.MAX_MESSAGE_LENGTH} karakter)..."
                            } else {
                                "Room ditutup — chat dinonaktifkan"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = SoreviaTextMuted
                        )
                    }
                    BasicTextField(
                        value = draftText,
                        onValueChange = { incoming ->
                            if (incoming.length <= ChatMessageSanitizer.MAX_MESSAGE_LENGTH) {
                                draftText = incoming
                            } else {
                                draftText = incoming.take(ChatMessageSanitizer.MAX_MESSAGE_LENGTH)
                            }
                            if (!chatError.isNullOrBlank()) onClearChatError()
                        },
                        enabled = isRoomActive,
                        maxLines = 4,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = SoreviaTextPrimary),
                        cursorBrush = SolidColor(SoreviaAccent),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { trySubmit() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .onPreviewKeyEvent { keyEvent ->
                                if (keyEvent.type == KeyEventType.KeyDown &&
                                    keyEvent.key == Key.Enter &&
                                    !keyEvent.isShiftPressed
                                ) {
                                    trySubmit()
                                    true
                                } else {
                                    false
                                }
                            }
                            .testTag("room_chat_input")
                    )
                }

                IconButton(
                    onClick = trySubmit,
                    enabled = isRoomActive && draftText.trim().isNotEmpty() && !isSendingMessage,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("room_chat_send_btn")
                ) {
                    if (isSendingMessage) {
                        CircularProgressIndicator(
                            color = SoreviaAccent,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Kirim pesan",
                            tint = if (isRoomActive && draftText.trim().isNotEmpty()) {
                                SoreviaAccent
                            } else {
                                SoreviaTextMuted
                            },
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            if (isRoomActive && charCount > 350) {
                Text(
                    text = "$charCount/${ChatMessageSanitizer.MAX_MESSAGE_LENGTH}",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (charCount >= ChatMessageSanitizer.MAX_MESSAGE_LENGTH) {
                        SoreviaAccent
                    } else {
                        SoreviaTextMuted
                    },
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 3.dp, end = 6.dp)
                )
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: RoomChatMessage,
    isOwnMessage: Boolean,
    highContrast: Boolean
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_bubble_${message.id}"),
        horizontalArrangement = if (isOwnMessage) Arrangement.End else Arrangement.Start
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 290.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = if (isOwnMessage) 14.dp else 4.dp,
                        bottomEnd = if (isOwnMessage) 4.dp else 14.dp
                    )
                )
                .background(
                    if (isOwnMessage) {
                        Color.White.copy(alpha = if (highContrast) 0.22f else 0.16f)
                    } else {
                        Color.White.copy(alpha = if (highContrast) 0.10f else 0.06f)
                    }
                )
                .border(
                    width = 0.8.dp,
                    color = SoreviaGlassBorder.copy(alpha = if (isOwnMessage) 0.45f else 0.25f),
                    shape = RoundedCornerShape(
                        topStart = 14.dp,
                        topEnd = 14.dp,
                        bottomStart = if (isOwnMessage) 14.dp else 4.dp,
                        bottomEnd = if (isOwnMessage) 4.dp else 14.dp
                    )
                )
                .padding(horizontal = 11.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = if (isOwnMessage) "Anda" else message.senderName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (isOwnMessage) SoreviaAccent else SoreviaTextSecondary
                )
                if (message.senderRole == RoomRole.HOST) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(4.dp))
                            .background(SoreviaAccent.copy(alpha = 0.16f))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = "Host",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = SoreviaAccent
                        )
                    }
                }
                Spacer(modifier = Modifier.weight(1f, fill = false))
                val timeLabel = RoomDurationFormatter.formatChatTime(message.createdAtEpochMs)
                if (timeLabel.isNotBlank()) {
                    Text(
                        text = timeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 10.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = SoreviaTextMuted
                    )
                }
            }

            Text(
                text = message.message,
                style = MaterialTheme.typography.bodyMedium,
                color = SoreviaTextPrimary
            )
        }
    }
}
